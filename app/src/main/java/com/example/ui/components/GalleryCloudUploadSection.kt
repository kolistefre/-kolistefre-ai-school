package com.example.ui.components

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.VideoCall
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.MediaCloudUploader
import com.example.data.MediaUploadResult
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.JetBrainsMono
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Reusable zero-permission gallery uploader for recorded videos (PickVisualMedia VideoOnly)
 * and MP3/audio lectures (GetContent audio MIME filter). Streams straight to Firebase Storage
 * with real progress tracking, cancellation, retry, and an explicit local-preview fallback.
 */
@Composable
fun GalleryCloudUploadSection(
    batchId: String,
    testTagPrefix: String,
    onUploadedUrl: (String) -> Unit,
    onUseLocalPreview: (String) -> Unit,
    onBusyChanged: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var activeJob by remember { mutableStateOf<Job?>(null) }
    var isUploading by remember { mutableStateOf(false) }
    var selectedUri by remember { mutableStateOf<Uri?>(null) }
    var selectedIsAudio by remember { mutableStateOf(false) }
    var selectedFileName by remember { mutableStateOf("") }
    var selectedFileSize by remember { mutableLongStateOf(-1L) }
    var uploadPercent by remember { mutableIntStateOf(0) }
    var uploadedBytes by remember { mutableLongStateOf(0L) }
    var uploadedSuccessUrl by remember { mutableStateOf<String?>(null) }
    var uploadError by remember { mutableStateOf<String?>(null) }
    var usingLocalPreview by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        onDispose {
            activeJob?.cancel()
            onBusyChanged(false)
        }
    }

    fun startUpload(uri: Uri, isAudio: Boolean) {
        activeJob?.cancel()
        selectedUri = uri
        selectedIsAudio = isAudio
        selectedFileName = MediaCloudUploader.resolveDisplayName(context, uri, isAudio)
        selectedFileSize = MediaCloudUploader.resolveFileSize(context, uri)
        uploadPercent = 0
        uploadedBytes = 0L
        uploadedSuccessUrl = null
        uploadError = null
        usingLocalPreview = false
        isUploading = true
        onBusyChanged(true)

        activeJob = scope.launch {
            try {
                when (
                    val result = MediaCloudUploader.uploadMediaFromUri(
                        context = context,
                        uri = uri,
                        batchId = batchId,
                        isAudio = isAudio,
                        onProgress = { pct, bytes, total ->
                            uploadPercent = pct
                            uploadedBytes = bytes
                            if (total > 0L) selectedFileSize = total
                        }
                    )
                ) {
                    is MediaUploadResult.Success -> {
                        uploadedSuccessUrl = result.downloadUrl
                        uploadedBytes = result.bytesUploaded
                        uploadPercent = 100
                        isUploading = false
                        onBusyChanged(false)
                        onUploadedUrl(result.downloadUrl)
                    }
                    is MediaUploadResult.Error -> {
                        uploadError = result.message
                        isUploading = false
                        onBusyChanged(false)
                    }
                }
            } catch (_: CancellationException) {
                isUploading = false
                onBusyChanged(false)
                uploadError = "Upload cancelled."
            }
        }
    }

    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            startUpload(uri, isAudio = false)
        }
    }

    val audioPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            startUpload(uri, isAudio = true)
        }
    }

    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        shape = RoundedCornerShape(14.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.CloudUpload,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "Upload Recorded Video / MP3 from Gallery",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    enabled = !isUploading,
                    onClick = {
                        videoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                        )
                    },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("${testTagPrefix}_pick_video_btn")
                ) {
                    Icon(Icons.Filled.VideoCall, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Upload Video", maxLines = 1)
                }
                OutlinedButton(
                    enabled = !isUploading,
                    onClick = { audioPicker.launch("audio/*") },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("${testTagPrefix}_pick_audio_btn")
                ) {
                    Icon(Icons.Filled.Headphones, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Upload MP3", maxLines = 1)
                }
            }

            if (isUploading) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = selectedFileName,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (uploadPercent >= 0) "$uploadPercent%" else MediaCloudUploader.formatFileSize(uploadedBytes),
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = JetBrainsMono,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    if (uploadPercent >= 0) {
                        LinearProgressIndicator(
                            progress = { (uploadPercent / 100f).coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .testTag("${testTagPrefix}_upload_progress")
                        )
                    } else {
                        LinearProgressIndicator(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .testTag("${testTagPrefix}_upload_progress")
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val sizeText = buildString {
                            append(MediaCloudUploader.formatFileSize(uploadedBytes).ifBlank { "Starting" })
                            if (selectedFileSize > 0L) {
                                append(" / ")
                                append(MediaCloudUploader.formatFileSize(selectedFileSize))
                            }
                        }
                        Text(
                            text = "Uploading to cloud • $sizeText",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        TextButton(
                            onClick = { activeJob?.cancel() },
                            modifier = Modifier.testTag("${testTagPrefix}_cancel_upload_btn")
                        ) {
                            Text("Cancel")
                        }
                    }
                }
            }

            if (uploadedSuccessUrl != null) {
                Surface(
                    color = EmeraldSuccess.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = "Uploaded",
                            tint = EmeraldSuccess,
                            modifier = Modifier.size(18.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Uploaded to Cloud (${selectedFileName})",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Ready! Enrolled students on all devices can watch/listen inside the app.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            val errMsg = uploadError
            if (errMsg != null && !isUploading) {
                Surface(
                    color = CoralAlert.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                imageVector = Icons.Filled.ErrorOutline,
                                contentDescription = "Upload error",
                                tint = CoralAlert,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = errMsg,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        val retryUri = selectedUri
                        if (retryUri != null) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = { startUpload(retryUri, selectedIsAudio) },
                                    colors = ButtonDefaults.buttonColors(containerColor = CoralAlert),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("${testTagPrefix}_retry_upload_btn")
                                ) {
                                    Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Retry", maxLines = 1)
                                }
                                OutlinedButton(
                                    onClick = {
                                        usingLocalPreview = true
                                        uploadError = null
                                        onUseLocalPreview(retryUri.toString())
                                    },
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier
                                        .weight(1.3f)
                                        .height(48.dp)
                                        .testTag("${testTagPrefix}_use_local_btn")
                                ) {
                                    Text("This Device Only", maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }

            if (usingLocalPreview && !isUploading && uploadedSuccessUrl == null) {
                Text(
                    text = "Local preview attached ($selectedFileName) — plays only on this phone until uploaded to cloud.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}
