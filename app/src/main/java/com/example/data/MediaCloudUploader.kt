package com.example.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.google.android.gms.tasks.Task
import com.google.firebase.Firebase
import com.google.firebase.app
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.MediaType
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okio.BufferedSink
import org.json.JSONObject
import java.io.IOException
import java.net.URLEncoder
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

sealed class MediaUploadResult {
    data class Success(
        val downloadUrl: String,
        val objectPath: String,
        val fileName: String,
        val bytesUploaded: Long
    ) : MediaUploadResult()

    data class Error(
        val message: String,
        val httpCode: Int? = null
    ) : MediaUploadResult()
}

/**
 * Streams gallery-picked recorded videos and MP3/audio lectures directly to Firebase Storage
 * via the authenticated REST API (using the signed-in teacher's Firebase Auth ID token).
 *
 * Uses OkHttp streaming RequestBody so large recordings never load fully into memory, and
 * emits real byte-level progress updates for the Teacher Panel UI.
 */
object MediaCloudUploader {
    const val MAX_UPLOAD_BYTES: Long = 250L * 1024L * 1024L // 250 MB safety cap
    private const val STREAM_BUFFER_SIZE = 64 * 1024
    private const val DEFAULT_FALLBACK_BUCKET = "gen-lang-client-0994160272.firebasestorage.app"
    private val SAFE_PATH_CHAR = Regex("[^a-zA-Z0-9._\\-]")

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(5, TimeUnit.MINUTES)
            .readTimeout(2, TimeUnit.MINUTES)
            .retryOnConnectionFailure(true)
            .build()
    }

    fun resolveDisplayName(context: Context, uri: Uri, isAudio: Boolean): String {
        val queried = runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
        }.getOrNull()
        val raw = queried?.trim().orEmpty().ifBlank {
            uri.lastPathSegment?.substringAfterLast('/')?.trim().orEmpty()
        }
        val cleaned = raw.replace(SAFE_PATH_CHAR, "_").trim('_').take(80)
        val defaultExt = if (isAudio) ".mp3" else ".mp4"
        return when {
            cleaned.isBlank() -> "lecture_${System.currentTimeMillis()}$defaultExt"
            !cleaned.contains('.') -> "$cleaned$defaultExt"
            else -> cleaned
        }
    }

    fun resolveFileSize(context: Context, uri: Uri): Long {
        val queried = runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst() && !cursor.isNull(0)) cursor.getLong(0) else -1L
            }
        }.getOrNull() ?: -1L
        if (queried > 0L) return queried
        return runCatching {
            context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: -1L
        }.getOrDefault(-1L)
    }

    fun formatFileSize(bytes: Long): String {
        if (bytes <= 0L) return ""
        val kb = bytes / 1024.0
        val mb = kb / 1024.0
        return when {
            mb >= 1.0 -> String.format("%.1f MB", mb)
            kb >= 1.0 -> String.format("%.0f KB", kb)
            else -> "$bytes B"
        }
    }

    suspend fun uploadMediaFromUri(
        context: Context,
        uri: Uri,
        batchId: String,
        isAudio: Boolean,
        onProgress: (percent: Int, uploadedBytes: Long, totalBytes: Long) -> Unit
    ): MediaUploadResult = withContext(Dispatchers.IO) {
        val user = runCatching { Firebase.auth.currentUser }.getOrNull()
            ?: return@withContext MediaUploadResult.Error(
                "Please sign in with your Teacher or Admin Google account to upload recordings."
            )

        val idToken = try {
            user.getIdToken(false).awaitUploadTask().token.orEmpty()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            return@withContext MediaUploadResult.Error(
                "Authentication check failed. Please sign in again and retry upload."
            )
        }
        if (idToken.isBlank()) {
            return@withContext MediaUploadResult.Error(
                "Missing authentication token. Sign out and sign in again to upload."
            )
        }

        val bucket = runCatching { Firebase.app.options.storageBucket }
            .getOrNull()
            ?.trim()
            ?.takeIf { it.isNotBlank() }
            ?: DEFAULT_FALLBACK_BUCKET

        val fileName = resolveDisplayName(context, uri, isAudio)
        val totalBytes = resolveFileSize(context, uri)
        if (totalBytes == 0L) {
            return@withContext MediaUploadResult.Error("Selected file appears to be empty.")
        }
        if (totalBytes > MAX_UPLOAD_BYTES) {
            return@withContext MediaUploadResult.Error(
                "File is too large (${formatFileSize(totalBytes)}). Maximum allowed size is 250 MB."
            )
        }

        val mimeType = context.contentResolver.getType(uri)
            ?.takeIf { it.isNotBlank() }
            ?: if (isAudio) "audio/mpeg" else "video/mp4"
        val cleanBatchId = batchId.replace(SAFE_PATH_CHAR, "_").ifBlank { "general" }.take(64)
        val objectPath = "lectures/$cleanBatchId/${System.currentTimeMillis()}_$fileName"
        val encodedBucket = URLEncoder.encode(bucket, "UTF-8")
        val encodedPath = URLEncoder.encode(objectPath, "UTF-8")
        val uploadUrl = "https://firebasestorage.googleapis.com/v0/b/$encodedBucket/o?uploadType=media&name=$encodedPath"

        val coroutineJob = currentCoroutineContext()[Job]
        val activeContext = currentCoroutineContext()
        var uploadedBytes = 0L

        val streamingBody = object : RequestBody() {
            override fun contentType(): MediaType? = mimeType.toMediaTypeOrNull()

            override fun contentLength(): Long = if (totalBytes > 0L) totalBytes else -1L

            override fun writeTo(sink: BufferedSink) {
                val input = context.contentResolver.openInputStream(uri)
                    ?: throw IOException("Could not open selected gallery file.")
                input.use { stream ->
                    val buffer = ByteArray(STREAM_BUFFER_SIZE)
                    var read: Int
                    var lastReportedPct = -1
                    var lastReportedBytes = 0L
                    while (stream.read(buffer).also { read = it } != -1) {
                        if (!activeContext.isActive) {
                            throw CancellationException("Upload cancelled")
                        }
                        uploadedBytes += read
                        if (uploadedBytes > MAX_UPLOAD_BYTES) {
                            throw IOException("File exceeded 250 MB upload limit.")
                        }
                        sink.write(buffer, 0, read)
                        if (totalBytes > 0L) {
                            val pct = ((uploadedBytes * 100L) / totalBytes).toInt().coerceIn(0, 99)
                            if (pct != lastReportedPct) {
                                lastReportedPct = pct
                                onProgress(pct, uploadedBytes, totalBytes)
                            }
                        } else if (uploadedBytes - lastReportedBytes >= 256 * 1024L) {
                            lastReportedBytes = uploadedBytes
                            onProgress(-1, uploadedBytes, -1L)
                        }
                    }
                }
            }
        }

        val request = Request.Builder()
            .url(uploadUrl)
            .header("Authorization", "Bearer $idToken")
            .header("Content-Type", mimeType)
            .post(streamingBody)
            .build()

        val call = httpClient.newCall(request)
        val cancelHandle = coroutineJob?.invokeOnCompletion { cause ->
            if (cause != null) call.cancel()
        }

        try {
            call.execute().use { response ->
                val bodyString = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return@withContext MediaUploadResult.Error(
                        message = mapHttpError(response.code, bodyString),
                        httpCode = response.code
                    )
                }

                val json = runCatching { JSONObject(bodyString) }.getOrNull()
                val returnedName = json?.optString("name")?.takeIf { it.isNotBlank() } ?: objectPath
                val tokensRaw = json?.optString("downloadTokens").orEmpty()
                val firstToken = tokensRaw.split(",").firstOrNull()?.trim().orEmpty()
                val encodedReturnedName = URLEncoder.encode(returnedName, "UTF-8")
                val downloadUrl = if (firstToken.isNotBlank()) {
                    "https://firebasestorage.googleapis.com/v0/b/$encodedBucket/o/$encodedReturnedName?alt=media&token=${URLEncoder.encode(firstToken, "UTF-8")}"
                } else {
                    "https://firebasestorage.googleapis.com/v0/b/$encodedBucket/o/$encodedReturnedName?alt=media"
                }

                onProgress(100, uploadedBytes, if (totalBytes > 0L) totalBytes else uploadedBytes)
                MediaUploadResult.Success(
                    downloadUrl = downloadUrl,
                    objectPath = returnedName,
                    fileName = fileName,
                    bytesUploaded = uploadedBytes
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            MediaUploadResult.Error(
                message = e.message?.takeIf { it.isNotBlank() }
                    ?: "Upload failed due to a network error. Please check internet and retry."
            )
        } finally {
            cancelHandle?.dispose()
        }
    }

    private fun mapHttpError(code: Int, rawBody: String): String {
        val lower = rawBody.lowercase()
        return when (code) {
            404 -> if (lower.contains("bucket") || lower.contains("not found")) {
                "Firebase Storage is not enabled yet (404). Open Firebase Console -> Storage -> Get Started, then retry Upload."
            } else {
                "Upload endpoint not found (404). Check Firebase Storage setup in Firebase Console."
            }
            403 -> "Upload blocked by Firebase Storage Rules (403). In Firebase Console -> Storage -> Rules, allow signed-in uploads under /lectures/."
            401 -> "Authentication expired (401). Please sign out and sign in again with your Teacher/Admin Google account."
            413 -> "File is too large for upload (413). Choose a smaller video/MP3 (under 250 MB)."
            in 500..599 -> "Storage server busy (HTTP $code). Please retry in a moment."
            else -> "Upload failed (HTTP $code). Please retry or paste a direct HTTPS link."
        }
    }

    private suspend fun <T> Task<T>.awaitUploadTask(): T =
        suspendCancellableCoroutine { cont ->
            addOnSuccessListener { result ->
                if (cont.isActive) cont.resume(result)
            }
            addOnFailureListener { exc ->
                if (cont.isActive) cont.resumeWithException(exc)
            }
            addOnCanceledListener {
                if (cont.isActive) cont.cancel()
            }
        }
}
