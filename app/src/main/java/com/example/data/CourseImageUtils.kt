package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

/**
 * Compresses an Android Photo Picker content URI into a compact JPEG data URI
 * so course cover photos sync reliably across devices via Firestore (< 180 KB).
 */
suspend fun encodePickedCoursePhotoToDataUri(
    context: Context,
    uri: Uri
): Result<String> = withContext(Dispatchers.IO) {
    runCatching {
        val resolver = context.applicationContext.contentResolver
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, boundsOpts)
        } ?: error("Unable to read selected image")

        val maxDim = 560
        var inSampleSize = 1
        val origW = boundsOpts.outWidth.coerceAtLeast(1)
        val origH = boundsOpts.outHeight.coerceAtLeast(1)
        while ((origW / inSampleSize) > maxDim * 2 || (origH / inSampleSize) > maxDim * 2) {
            inSampleSize *= 2
        }

        val decodeOpts = BitmapFactory.Options().apply {
            this.inSampleSize = inSampleSize
        }
        val decoded = resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOpts)
        } ?: error("Failed to decode selected image")

        val scale = minOf(
            maxDim.toFloat() / decoded.width.coerceAtLeast(1),
            maxDim.toFloat() / decoded.height.coerceAtLeast(1),
            1f
        )
        val scaledBitmap = if (scale < 0.99f) {
            val targetW = (decoded.width * scale).toInt().coerceAtLeast(1)
            val targetH = (decoded.height * scale).toInt().coerceAtLeast(1)
            Bitmap.createScaledBitmap(decoded, targetW, targetH, true).also {
                if (it !== decoded) decoded.recycle()
            }
        } else {
            decoded
        }

        val stream = ByteArrayOutputStream()
        var quality = 76
        var encodedBase64 = ""
        try {
            while (quality >= 36) {
                stream.reset()
                scaledBitmap.compress(Bitmap.CompressFormat.JPEG, quality, stream)
                val b64 = Base64.encodeToString(stream.toByteArray(), Base64.NO_WRAP)
                if (b64.length <= 165_000 || quality <= 36) {
                    encodedBase64 = b64
                    break
                }
                quality -= 10
            }
        } finally {
            scaledBitmap.recycle()
        }

        require(encodedBase64.isNotBlank()) { "Could not compress selected image." }
        val dataUri = "data:image/jpeg;base64,$encodedBase64"
        require(dataUri.length <= 245_000) {
            "Photo is too large even after compression. Pick a smaller image."
        }
        dataUri
    }
}

fun decodeDataImageBytes(coverImageUri: String): ByteArray? {
    if (!coverImageUri.startsWith("data:image/", ignoreCase = true)) return null
    val commaIdx = coverImageUri.indexOf(',')
    if (commaIdx <= 0 || commaIdx >= coverImageUri.length - 1) return null
    val payload = coverImageUri.substring(commaIdx + 1)
    return runCatching { Base64.decode(payload, Base64.DEFAULT) }.getOrNull()
}
