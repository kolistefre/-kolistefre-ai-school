package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.media.MediaPlayer
import android.media.PlaybackParams
import android.net.Uri
import android.os.Build
import android.widget.VideoView
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.VideoCall
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.theme.AmberGlow
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.IndigoDeep
import com.example.ui.theme.JetBrainsMono
import kotlinx.coroutines.delay

/**
 * Checks whether a URL is a valid HTTPS Zoom meeting invite link.
 */
fun isZoomMeetingUrl(rawUrl: String): Boolean {
    val clean = rawUrl.trim()
    if (clean.isEmpty()) return false
    val uri = runCatching { Uri.parse(clean) }.getOrNull() ?: return false
    val scheme = uri.scheme?.lowercase() ?: return false
    val host = uri.host?.lowercase() ?: return false
    if (scheme != "https") return false
    return host == "zoom.us" ||
        host.endsWith(".zoom.us") ||
        host == "zoom.com" ||
        host.endsWith(".zoom.com")
}

/**
 * Extracts and formats a Zoom meeting ID from links like /j/81234567890 or /wc/join/81234567890.
 */
fun extractZoomMeetingId(rawUrl: String): String? {
    if (!isZoomMeetingUrl(rawUrl)) return null
    val path = runCatching { Uri.parse(rawUrl.trim()).path.orEmpty() }.getOrDefault("")
    val match = Regex("""/(?:j|wc/join)/(\d{8,12})""").find(path) ?: return null
    val digits = match.groupValues[1]
    return when (digits.length) {
        9 -> "${digits.substring(0, 3)} ${digits.substring(3, 6)} ${digits.substring(6)}"
        10 -> "${digits.substring(0, 3)} ${digits.substring(3, 6)} ${digits.substring(6)}"
        11 -> "${digits.substring(0, 3)} ${digits.substring(3, 7)} ${digits.substring(7)}"
        else -> digits.chunked(4).joinToString(" ")
    }
}

/**
 * Extracts the meeting passcode (`pwd` query param) from a Zoom URL when present.
 */
fun extractZoomPasscode(rawUrl: String): String? {
    if (!isZoomMeetingUrl(rawUrl)) return null
    val pwd = runCatching { Uri.parse(rawUrl.trim()).getQueryParameter("pwd") }.getOrNull()
    return pwd?.trim()?.takeIf { it.isNotEmpty() && it.length <= 40 }
}

/**
 * Converts either a full HTTPS Zoom link or a raw numeric Meeting ID (+ optional Passcode)
 * into a safe HTTPS Zoom join URL. Returns empty string when blank, or null if invalid.
 */
fun buildZoomMeetingUrl(meetingIdOrUrl: String, passcode: String = ""): String? {
    val clean = meetingIdOrUrl.trim()
    if (clean.isEmpty()) return ""
    if (clean.contains("://", ignoreCase = true) || clean.contains("zoom.", ignoreCase = true)) {
        val candidate = if (clean.startsWith("zoom.", ignoreCase = true)) "https://$clean" else clean
        return candidate.takeIf { isZoomMeetingUrl(it) }
    }
    val digitsOnly = clean.filter { it.isDigit() }
    if (digitsOnly.length in 9..12 && clean.all { it.isDigit() || it == ' ' || it == '-' }) {
        val cleanPwd = passcode.trim()
        return if (cleanPwd.isNotEmpty()) {
            "https://zoom.us/j/$digitsOnly?pwd=${Uri.encode(cleanPwd)}"
        } else {
            "https://zoom.us/j/$digitsOnly"
        }
    }
    return null
}

/**
 * Opens the installed Zoom app so a teacher can host/create a meeting, or opens Zoom web/browser fallback.
 */
fun openZoomAppOrWeb(context: Context): Boolean {
    val launchIntent = runCatching {
        context.packageManager.getLaunchIntentForPackage("us.zoom.videomeetings")?.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }.getOrNull()
    if (launchIntent != null && runCatching { context.startActivity(launchIntent) }.isSuccess) {
        return true
    }
    return runCatching {
        val webIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://zoom.us/start/videomeeting")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(webIntent)
    }.isSuccess
}

/**
 * Detects whether a media URL or local content URI is an MP3 / audio class stream.
 */
fun isAudioClassUrl(rawUrl: String, context: Context? = null): Boolean {
    val clean = rawUrl.trim()
    if (clean.isEmpty()) return false
    val withoutQuery = clean.substringBefore('?').substringBefore('#').lowercase()
    val audioExtensions = listOf(".mp3", ".m4a", ".aac", ".wav", ".ogg", ".opus", ".flac")
    if (audioExtensions.any { withoutQuery.endsWith(it) }) {
        return true
    }
    if (context != null && withoutQuery.startsWith("content://")) {
        val mime = runCatching { context.contentResolver.getType(Uri.parse(clean)) }.getOrNull()
        if (mime?.lowercase()?.startsWith("audio/") == true) {
            return true
        }
    }
    return false
}

/**
 * Validates that a class media source is either a safe HTTPS Zoom link, a direct HTTPS
 * video/audio URL (.mp4, .m3u8, .mp3, etc.), or a local content:// device media URI.
 * YouTube URLs are explicitly blocked.
 */
fun validateInAppVideoUrl(rawUrl: String): String? {
    val clean = rawUrl.trim()
    if (clean.isEmpty()) return null
    val lower = clean.lowercase()
    if (lower.contains("youtube.com") || lower.contains("youtu.be") || lower.contains("youtube-nocookie.com")) {
        return "YouTube links are disabled. Use a Zoom meeting link (https://zoom.us/j/...), direct HTTPS .mp4 / .m3u8 / .mp3 link, or pick a video/MP3 from your device."
    }
    if ((lower.contains("zoom.us") || lower.contains("zoom.com")) && !isZoomMeetingUrl(clean)) {
        return "Zoom link must start with https:// (e.g. https://us05web.zoom.us/j/...)."
    }
    if (!lower.startsWith("https://") && !lower.startsWith("content://")) {
        return "Link must start with https:// (Zoom, .mp4, .m3u8, or .mp3) or be picked from your device."
    }
    if (clean.length > 1000) {
        return "URL is too long (max 1000 characters)."
    }
    return null
}

fun isLocalDeviceVideoUri(rawUrl: String): Boolean =
    rawUrl.trim().lowercase().startsWith("content://")

@Composable
fun ZoomLiveClassCard(
    zoomUrl: String,
    isLive: Boolean,
    isTeacherHost: Boolean,
    title: String,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val cleanUrl = zoomUrl.trim()
    val isValidZoom = remember(cleanUrl) { isZoomMeetingUrl(cleanUrl) }
    val meetingId = remember(cleanUrl) { extractZoomMeetingId(cleanUrl) }
    val passcode = remember(cleanUrl) { extractZoomPasscode(cleanUrl) }
    var statusMessage by remember(cleanUrl) { mutableStateOf<String?>(null) }

    val pulseTransition = rememberInfiniteTransition(label = "zoom_pulse")
    val dotAlpha by pulseTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(750),
            repeatMode = RepeatMode.Reverse
        ),
        label = "zoom_dot_alpha"
    )

    val zoomAccent = Color(0xFF2D8CFF)

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color(0xFF0E1D33),
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, zoomAccent.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
            .testTag("zoom_live_class_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xFF142A4A), Color(0xFF0B1626))
                    )
                )
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = if (isLive) CoralAlert else zoomAccent.copy(alpha = 0.25f),
                    shape = RoundedCornerShape(50)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Icon(
                            imageVector = if (isLive) Icons.Filled.FiberManualRecord else Icons.Filled.VideoCall,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier
                                .size(if (isLive) 9.dp else 13.dp)
                                .alpha(if (isLive) dotAlpha else 1f)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = if (isLive) "ZOOM LIVE CLASS" else "ZOOM MEETING LINK",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                }
                if (meetingId != null || passcode != null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (meetingId != null) {
                            Surface(
                                color = Color.White.copy(alpha = 0.12f),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = "ID: $meetingId",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = JetBrainsMono,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                        if (passcode != null) {
                            Surface(
                                color = Color.White.copy(alpha = 0.12f),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = "PWD: $passcode",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = JetBrainsMono,
                                    color = AmberGlow,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (isTeacherHost) {
                        "Launch Zoom to host this live class with camera, mic, and screen share (no YouTube)."
                    } else {
                        "Tap below to join the teacher's live video class directly in Zoom (opens Zoom app or browser)."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.8f)
                )
            }

            if (isValidZoom) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            val opened = runCatching {
                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(cleanUrl)).apply {
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                }
                                context.startActivity(intent)
                            }.isSuccess
                            statusMessage = if (opened) {
                                "Opening Zoom meeting..."
                            } else {
                                "Could not open Zoom. Please install Zoom app or open the copied link in a browser."
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = zoomAccent,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1.45f)
                            .height(48.dp)
                            .testTag("zoom_join_meeting_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.OpenInNew,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isTeacherHost) "Open Zoom Host" else "Join Zoom Class",
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            val copied = runCatching {
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                clipboard?.setPrimaryClip(ClipData.newPlainText("Zoom Meeting Link", cleanUrl))
                                clipboard != null
                            }.getOrDefault(false)
                            statusMessage = if (copied) "Zoom link copied!" else "Unable to copy link."
                        },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(0.85f)
                            .height(48.dp)
                            .testTag("zoom_copy_link_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ContentCopy,
                            contentDescription = "Copy Zoom link",
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Copy", maxLines = 1)
                    }
                }
            } else {
                Text(
                    text = "Invalid Zoom meeting link. Use an HTTPS link from zoom.us or zoom.com.",
                    style = MaterialTheme.typography.bodySmall,
                    color = CoralAlert
                )
            }

            if (statusMessage != null) {
                Text(
                    text = statusMessage ?: "",
                    style = MaterialTheme.typography.labelSmall,
                    color = AmberGlow
                )
            }
        }
    }
}

@Composable
fun InAppVideoPlayer(
    videoUrl: String,
    isLiveStream: Boolean,
    initialPositionSeconds: Int = 0,
    speedMultiplier: Float = 1f,
    onProgressTick: ((currentSeconds: Int, durationSeconds: Int, isPlaying: Boolean) -> Unit)? = null,
    onCompleted: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val cleanUrl = videoUrl.trim()
    var isFullscreen by remember { mutableStateOf(false) }

    if (isFullscreen) {
        Dialog(
            onDismissRequest = { isFullscreen = false },
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false
            )
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black),
                contentAlignment = Alignment.Center
            ) {
                InAppVideoSurface(
                    videoUrl = cleanUrl,
                    isLiveStream = isLiveStream,
                    initialPositionSeconds = initialPositionSeconds,
                    speedMultiplier = speedMultiplier,
                    isFullscreen = true,
                    onToggleFullscreen = { isFullscreen = false },
                    onProgressTick = onProgressTick,
                    onCompleted = onCompleted,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    } else {
        InAppVideoSurface(
            videoUrl = cleanUrl,
            isLiveStream = isLiveStream,
            initialPositionSeconds = initialPositionSeconds,
            speedMultiplier = speedMultiplier,
            isFullscreen = false,
            onToggleFullscreen = { isFullscreen = true },
            onProgressTick = onProgressTick,
            onCompleted = onCompleted,
            modifier = modifier
                .fillMaxWidth()
                .height(220.dp)
                .clip(RoundedCornerShape(16.dp))
        )
    }
}

@Composable
private fun InAppVideoSurface(
    videoUrl: String,
    isLiveStream: Boolean,
    initialPositionSeconds: Int,
    speedMultiplier: Float,
    isFullscreen: Boolean,
    onToggleFullscreen: () -> Unit,
    onProgressTick: ((currentSeconds: Int, durationSeconds: Int, isPlaying: Boolean) -> Unit)?,
    onCompleted: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val isAudioMode = remember(videoUrl, context) { isAudioClassUrl(videoUrl, context) }
    var videoViewRef by remember(videoUrl) { mutableStateOf<VideoView?>(null) }
    var mediaPlayerRef by remember(videoUrl) { mutableStateOf<MediaPlayer?>(null) }
    var isPreparing by remember(videoUrl) { mutableStateOf(true) }
    var isPlaying by remember(videoUrl) { mutableStateOf(false) }
    var isMuted by remember { mutableStateOf(false) }
    var hasError by remember(videoUrl) { mutableStateOf<String?>(null) }
    var currentMillis by remember(videoUrl) { mutableIntStateOf(0) }
    var durationMillis by remember(videoUrl) { mutableIntStateOf(0) }
    var seekSliderValue by remember(videoUrl) { mutableFloatStateOf(0f) }
    var isUserSeeking by remember { mutableStateOf(false) }
    var controlsVisible by remember { mutableStateOf(true) }
    var retryToken by remember(videoUrl) { mutableIntStateOf(0) }
    var didApplyInitialSeek by remember(videoUrl, retryToken) { mutableStateOf(false) }

    val latestSpeed by rememberUpdatedState(speedMultiplier)
    val latestMuted by rememberUpdatedState(isMuted)
    val latestOnTick by rememberUpdatedState(onProgressTick)
    val latestOnCompleted by rememberUpdatedState(onCompleted)

    fun applyAudioAndSpeed(mp: MediaPlayer?) {
        mp ?: return
        runCatching {
            val vol = if (latestMuted) 0f else 1f
            mp.setVolume(vol, vol)
        }
        if (!isLiveStream && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            runCatching {
                val params: PlaybackParams = mp.playbackParams ?: PlaybackParams()
                params.speed = latestSpeed.coerceIn(0.5f, 2.0f)
                mp.playbackParams = params
            }
        }
    }

    LaunchedEffect(isMuted, speedMultiplier, mediaPlayerRef) {
        applyAudioAndSpeed(mediaPlayerRef)
    }

    LaunchedEffect(isPlaying, videoUrl, retryToken) {
        while (true) {
            val vv = videoViewRef
            if (vv != null && hasError == null && !isPreparing) {
                runCatching {
                    val pos = vv.currentPosition.coerceAtLeast(0)
                    val dur = vv.duration.coerceAtLeast(0)
                    currentMillis = pos
                    if (dur > 0) durationMillis = dur
                    if (!isUserSeeking && dur > 0) {
                        seekSliderValue = pos.toFloat().coerceIn(0f, dur.toFloat())
                    }
                    latestOnTick?.invoke(pos / 1000, dur / 1000, vv.isPlaying)
                }
            }
            delay(500L)
        }
    }

    LaunchedEffect(controlsVisible, isPlaying, isAudioMode) {
        if (!isAudioMode && controlsVisible && isPlaying && hasError == null) {
            delay(4000L)
            controlsVisible = false
        }
    }

    DisposableEffect(videoUrl, retryToken) {
        onDispose {
            runCatching { videoViewRef?.stopPlayback() }
            mediaPlayerRef = null
        }
    }

    Box(
        modifier = modifier
            .background(Color(0xFF0A0F0B))
            .clickable { if (!isAudioMode) controlsVisible = !controlsVisible }
            .testTag("in_app_video_player_surface")
    ) {
        val urlValidationError = remember(videoUrl) { validateInAppVideoUrl(videoUrl) }
        if (urlValidationError != null) {
            VideoErrorOverlay(
                message = urlValidationError,
                showRetry = false,
                onRetry = {}
            )
        } else {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    VideoView(ctx).apply {
                        videoViewRef = this
                        setOnPreparedListener { mp ->
                            mediaPlayerRef = mp
                            isPreparing = false
                            hasError = null
                            durationMillis = mp.duration.coerceAtLeast(0)
                            applyAudioAndSpeed(mp)
                            mp.setOnInfoListener { _, what, _ ->
                                when (what) {
                                    MediaPlayer.MEDIA_INFO_BUFFERING_START -> isPreparing = true
                                    MediaPlayer.MEDIA_INFO_BUFFERING_END -> isPreparing = false
                                }
                                false
                            }
                            if (!didApplyInitialSeek && !isLiveStream && initialPositionSeconds > 0 && mp.duration > 0) {
                                didApplyInitialSeek = true
                                val target = (initialPositionSeconds * 1000).coerceIn(0, mp.duration - 1000)
                                seekTo(target)
                            }
                            start()
                            isPlaying = true
                        }
                        setOnCompletionListener {
                            isPlaying = false
                            controlsVisible = true
                            if (!isLiveStream) {
                                latestOnCompleted?.invoke()
                            }
                        }
                        setOnErrorListener { _, what, extra ->
                            isPreparing = false
                            isPlaying = false
                            controlsVisible = true
                            hasError = when {
                                isLocalDeviceVideoUri(videoUrl) && isAudioMode ->
                                    "Could not read local MP3 / audio file on this device. Re-pick the audio or paste an HTTPS .mp3 link."
                                isLocalDeviceVideoUri(videoUrl) ->
                                    "Could not read local video file on this device. Re-pick the video or attach an HTTPS link."
                                what == MediaPlayer.MEDIA_ERROR_IO ->
                                    "Network error while loading media (code $extra). Check internet or link."
                                isAudioMode ->
                                    "Unable to play MP3 / audio inside app. Ensure the URL is a direct HTTPS .mp3 / .m4a / .aac link."
                                else ->
                                    "Unable to play video inside app. Ensure the URL is a direct HTTPS .mp4, .m3u8, or .mp3 link."
                            }
                            true
                        }
                        tag = "$videoUrl#$retryToken"
                        runCatching {
                            setVideoURI(Uri.parse(videoUrl))
                        }.onFailure { err ->
                            isPreparing = false
                            hasError = err.message ?: "Invalid media stream URL."
                        }
                    }
                },
                update = { vv ->
                    videoViewRef = vv
                    val tagKey = "$videoUrl#$retryToken"
                    if (vv.tag != tagKey && urlValidationError == null) {
                        vv.tag = tagKey
                        isPreparing = true
                        hasError = null
                        didApplyInitialSeek = false
                        runCatching {
                            vv.setVideoURI(Uri.parse(videoUrl))
                        }.onFailure { err ->
                            isPreparing = false
                            hasError = err.message ?: "Invalid media stream URL."
                        }
                    }
                }
            )

            // Styled MP3 / Audio Class Stage overlay (prevents blank black screen for audio streams)
            if (isAudioMode && hasError == null) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color(0xFF1A2838), IndigoDeep, Color(0xFF0D1418))
                            )
                        )
                        .testTag("in_app_audio_stage"),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(bottom = 36.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .background(
                                    color = if (isPlaying) AmberGlow.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.1f),
                                    shape = CircleShape
                                )
                                .border(
                                    width = 1.5.dp,
                                    color = if (isPlaying) AmberGlow else Color.White.copy(alpha = 0.25f),
                                    shape = CircleShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Filled.GraphicEq else Icons.Filled.Headphones,
                                contentDescription = "Audio class",
                                tint = AmberGlow,
                                modifier = Modifier.size(32.dp)
                            )
                        }
                        if (!isPreparing) {
                            Text(
                                text = when {
                                    isLiveStream && isPlaying -> "AUDIO CLASS LIVE"
                                    isPlaying -> "PLAYING MP3 AUDIO CLASS"
                                    else -> "MP3 AUDIO PAUSED"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            val fileNameHint = remember(videoUrl) {
                                videoUrl.substringBefore('?').substringAfterLast('/').takeIf {
                                    it.isNotBlank() && !it.startsWith("content:") && it.length <= 42
                                }
                            }
                            if (fileNameHint != null) {
                                Text(
                                    text = fileNameHint,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = JetBrainsMono,
                                    color = Color.White.copy(alpha = 0.7f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            // Top badge bar
            if (isAudioMode || controlsVisible || isPreparing || hasError != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Black.copy(alpha = 0.68f), Color.Transparent)
                            )
                        )
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                        .align(Alignment.TopCenter),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = when {
                            isLiveStream -> CoralAlert
                            isAudioMode -> Color(0xFF2D8CFF)
                            else -> EmeraldSuccess.copy(alpha = 0.9f)
                        },
                        shape = RoundedCornerShape(50)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            if (isLiveStream) {
                                Icon(
                                    imageVector = Icons.Filled.FiberManualRecord,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(8.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                            }
                            Text(
                                text = when {
                                    isLiveStream && isAudioMode -> "IN-APP LIVE AUDIO"
                                    isLiveStream -> "IN-APP LIVE VIDEO"
                                    isLocalDeviceVideoUri(videoUrl) && isAudioMode -> "LOCAL MP3 / AUDIO"
                                    isAudioMode -> "IN-APP MP3 / AUDIO"
                                    isLocalDeviceVideoUri(videoUrl) -> "LOCAL DEVICE VIDEO"
                                    else -> "IN-APP HD PLAYER"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }

                    if (!isAudioMode) {
                        IconButton(
                            onClick = onToggleFullscreen,
                            modifier = Modifier
                                .background(Color.Black.copy(alpha = 0.45f), CircleShape)
                                .testTag("in_app_video_fullscreen_btn")
                        ) {
                            Icon(
                                imageVector = if (isFullscreen) Icons.Filled.FullscreenExit else Icons.Filled.Fullscreen,
                                contentDescription = if (isFullscreen) "Exit fullscreen" else "Fullscreen",
                                tint = Color.White
                            )
                        }
                    }
                }
            }

            // Buffering indicator
            if (isPreparing && hasError == null) {
                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CircularProgressIndicator(
                        color = AmberGlow,
                        strokeWidth = 3.dp,
                        modifier = Modifier.size(36.dp)
                    )
                    Text(
                        text = when {
                            isLiveStream && isAudioMode -> "Connecting live audio..."
                            isAudioMode -> "Loading MP3 audio..."
                            isLiveStream -> "Connecting live video..."
                            else -> "Loading video..."
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White
                    )
                }
            }

            // Error overlay
            val errMsg = hasError
            if (errMsg != null) {
                VideoErrorOverlay(
                    message = errMsg,
                    showRetry = true,
                    onRetry = {
                        hasError = null
                        isPreparing = true
                        retryToken += 1
                    }
                )
            }

            // Bottom playback controls
            if ((isAudioMode || controlsVisible) && !isPreparing && hasError == null) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, Color.Black.copy(alpha = 0.78f))
                            )
                        )
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                        .align(Alignment.BottomCenter)
                ) {
                    if (!isLiveStream && durationMillis > 0) {
                        Slider(
                            value = seekSliderValue.coerceIn(0f, durationMillis.toFloat()),
                            onValueChange = {
                                isUserSeeking = true
                                seekSliderValue = it
                            },
                            onValueChangeFinished = {
                                isUserSeeking = false
                                runCatching {
                                    videoViewRef?.seekTo(seekSliderValue.toInt())
                                    currentMillis = seekSliderValue.toInt()
                                }
                            },
                            valueRange = 0f..durationMillis.toFloat().coerceAtLeast(1f),
                            colors = SliderDefaults.colors(
                                thumbColor = AmberGlow,
                                activeTrackColor = AmberGlow,
                                inactiveTrackColor = Color.White.copy(alpha = 0.3f)
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = {
                                    val vv = videoViewRef ?: return@IconButton
                                    if (vv.isPlaying) {
                                        vv.pause()
                                        isPlaying = false
                                    } else {
                                        vv.start()
                                        isPlaying = true
                                    }
                                },
                                modifier = Modifier.testTag("in_app_video_play_pause_btn")
                            ) {
                                Icon(
                                    imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                    contentDescription = if (isPlaying) "Pause" else "Play",
                                    tint = AmberGlow
                                )
                            }
                            Text(
                                text = if (isLiveStream || durationMillis <= 0) {
                                    if (isPlaying) "LIVE" else "PAUSED"
                                } else {
                                    "${formatDuration(currentMillis / 1000)} / ${formatDuration(durationMillis / 1000)}"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = JetBrainsMono,
                                color = Color.White
                            )
                        }
                        IconButton(
                            onClick = { isMuted = !isMuted },
                            modifier = Modifier.testTag("in_app_video_mute_btn")
                        ) {
                            Icon(
                                imageVector = if (isMuted) Icons.Filled.VolumeOff else Icons.Filled.VolumeUp,
                                contentDescription = if (isMuted) "Unmute" else "Mute",
                                tint = Color.White
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VideoErrorOverlay(
    message: String,
    showRetry: Boolean,
    onRetry: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(IndigoDeep.copy(alpha = 0.94f))
            .padding(16.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.ErrorOutline,
                contentDescription = "Video playback error",
                tint = CoralAlert,
                modifier = Modifier.size(32.dp)
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = Color.White,
                textAlign = TextAlign.Center
            )
            if (showRetry) {
                Button(
                    onClick = onRetry,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AmberGlow,
                        contentColor = IndigoDeep
                    ),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.testTag("in_app_video_retry_btn")
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Retry", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
