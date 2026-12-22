package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.CloudLiveClassNote
import com.example.model.Lecture
import com.example.model.LectureProgress
import com.example.model.LiveChatMessageEntity
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.InAppVideoPlayer
import com.example.ui.components.ZoomLiveClassCard
import com.example.ui.components.formatDuration
import com.example.ui.components.isZoomMeetingUrl
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.AmberGlow
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.IndigoDeep
import com.example.ui.theme.JetBrainsMono
import kotlinx.coroutines.delay

@Composable
fun LecturePlayerScreen(
    lecture: Lecture,
    progress: LectureProgress?,
    archivedLiveChat: List<LiveChatMessageEntity> = emptyList(),
    classNotes: List<CloudLiveClassNote> = emptyList(),
    onBack: () -> Unit,
    onSaveProgress: (completed: Boolean, bookmarked: Boolean, watchedSeconds: Long) -> Unit,
    modifier: Modifier = Modifier
) {
    var isPlaying by remember { mutableStateOf(false) }
    var currentSeconds by remember(lecture.id) {
        mutableIntStateOf((progress?.watchedSeconds ?: 0L).toInt().coerceIn(0, lecture.durationSeconds))
    }
    var speedMultiplier by remember { mutableFloatStateOf(1f) }
    var isCompleted by remember(lecture.id, progress?.completed) {
        mutableStateOf(progress?.completed ?: false)
    }
    var isBookmarked by remember(lecture.id, progress?.bookmarked) {
        mutableStateOf(progress?.bookmarked ?: false)
    }
    var selectedTab by remember { mutableIntStateOf(0) }

    val latestCompleted by rememberUpdatedState(isCompleted)
    val latestBookmarked by rememberUpdatedState(isBookmarked)
    val latestSeconds by rememberUpdatedState(currentSeconds)
    val latestOnSave by rememberUpdatedState(onSaveProgress)

    DisposableEffect(lecture.id) {
        onDispose {
            latestOnSave(latestCompleted, latestBookmarked, latestSeconds.toLong())
        }
    }

    BackHandler {
        onSaveProgress(isCompleted, isBookmarked, currentSeconds.toLong())
        onBack()
    }

    val hasVideoStream = lecture.videoUrl.isNotBlank()
    val isZoomLecture = remember(lecture.videoUrl) { isZoomMeetingUrl(lecture.videoUrl) }
    var lastSavedVideoSecond by remember(lecture.id) { mutableIntStateOf(currentSeconds) }

    LaunchedEffect(isPlaying, speedMultiplier, lecture.id, hasVideoStream, isZoomLecture) {
        if (hasVideoStream && !isZoomLecture) return@LaunchedEffect
        var ticksSinceSave = 0
        while (isPlaying && currentSeconds < lecture.durationSeconds) {
            delay((1000f / speedMultiplier).toLong().coerceAtLeast(250L))
            currentSeconds = (currentSeconds + 1).coerceAtMost(lecture.durationSeconds)
            ticksSinceSave += 1
            if (currentSeconds >= lecture.durationSeconds) {
                isPlaying = false
                isCompleted = true
                onSaveProgress(true, isBookmarked, currentSeconds.toLong())
            } else if (ticksSinceSave >= 10) {
                ticksSinceSave = 0
                onSaveProgress(isCompleted, isBookmarked, currentSeconds.toLong())
            }
        }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 840.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Classroom Video Board Player
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(IndigoDeep, Color(0xFF141E15))
                            )
                        )
                        .statusBarsPadding()
                        .padding(16.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = {
                                    onSaveProgress(isCompleted, isBookmarked, currentSeconds.toLong())
                                    onBack()
                                },
                                modifier = Modifier
                                    .size(48.dp)
                                    .background(Color.White.copy(alpha = 0.12f), CircleShape)
                                    .testTag("lecture_back_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Back",
                                    tint = Color.White
                                )
                            }

                            Surface(
                                color = AmberGlow,
                                shape = RoundedCornerShape(50)
                            ) {
                                Text(
                                    text = if (lecture.isRecordedFromLive) {
                                        "RECORDED LIVE • ${lecture.subject.uppercase()}"
                                    } else {
                                        "${lecture.subject.uppercase()} CLASSROOM"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = IndigoDeep,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }

                            Surface(
                                color = Color.White.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .clickable {
                                        speedMultiplier = when (speedMultiplier) {
                                            1f -> 1.25f
                                            1.25f -> 1.5f
                                            1.5f -> 2f
                                            else -> 1f
                                        }
                                    }
                                    .testTag("speed_toggle_btn")
                            ) {
                                Text(
                                    text = "${speedMultiplier}x",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontFamily = JetBrainsMono,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }

                        if (hasVideoStream && isZoomLecture) {
                            ZoomLiveClassCard(
                                zoomUrl = lecture.videoUrl,
                                isLive = false,
                                isTeacherHost = false,
                                title = lecture.title
                            )
                        } else if (hasVideoStream) {
                            InAppVideoPlayer(
                                videoUrl = lecture.videoUrl,
                                isLiveStream = false,
                                initialPositionSeconds = currentSeconds,
                                speedMultiplier = speedMultiplier,
                                onProgressTick = { posSec, _, playing ->
                                    currentSeconds = posSec
                                    isPlaying = playing
                                    if (kotlin.math.abs(posSec - lastSavedVideoSecond) >= 10) {
                                        lastSavedVideoSecond = posSec
                                        onSaveProgress(isCompleted, isBookmarked, posSec.toLong())
                                    }
                                },
                                onCompleted = {
                                    isPlaying = false
                                    isCompleted = true
                                    onSaveProgress(true, isBookmarked, currentSeconds.toLong())
                                }
                            )
                        } else {
                            // Digital Blackboard Preview Area (shown when no video URL is attached)
                            Surface(
                                color = Color(0xFF162017),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(165.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(16.dp)
                                ) {
                                    Column(
                                        modifier = Modifier.align(Alignment.TopStart),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = lecture.keyFormulas.firstOrNull() ?: lecture.title,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontFamily = JetBrainsMono,
                                            color = AmberGlow
                                        )
                                        Text(
                                            text = lecture.summaryPoints.firstOrNull() ?: "",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Color.White.copy(alpha = 0.85f)
                                        )
                                    }

                                    IconButton(
                                        onClick = {
                                            val nextPlaying = !isPlaying
                                            if (!nextPlaying) {
                                                onSaveProgress(isCompleted, isBookmarked, currentSeconds.toLong())
                                            }
                                            isPlaying = nextPlaying
                                        },
                                        modifier = Modifier
                                            .align(Alignment.Center)
                                            .size(56.dp)
                                            .background(AmberGlow, CircleShape)
                                            .testTag("lecture_play_pause_btn")
                                    ) {
                                        Icon(
                                            imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                            contentDescription = if (isPlaying) "Pause" else "Play",
                                            tint = IndigoDeep,
                                            modifier = Modifier.size(30.dp)
                                        )
                                    }

                                    Text(
                                        text = if (isPlaying) "BOARD TIMER PLAYING" else "BOARD ONLY • NO VIDEO LINK",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isPlaying) EmeraldSuccess else Color.White.copy(alpha = 0.7f),
                                        modifier = Modifier.align(Alignment.BottomEnd)
                                    )
                                }
                            }

                            // Timeline Scrubber (board-only mode)
                            Column {
                                Slider(
                                    value = currentSeconds.toFloat(),
                                    onValueChange = { currentSeconds = it.toInt() },
                                    valueRange = 0f..lecture.durationSeconds.toFloat().coerceAtLeast(1f),
                                    colors = SliderDefaults.colors(
                                        thumbColor = AmberGlow,
                                        activeTrackColor = AmberGlow,
                                        inactiveTrackColor = Color.White.copy(alpha = 0.25f)
                                    )
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = formatDuration(currentSeconds),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White
                                    )
                                    Text(
                                        text = formatDuration(lecture.durationSeconds),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White.copy(alpha = 0.75f)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Lecture Title & Completion/Bookmark Actions
            item {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = lecture.title,
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Faculty: ${lecture.instructor}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                val nextCompleted = !isCompleted
                                isCompleted = nextCompleted
                                onSaveProgress(nextCompleted, isBookmarked, currentSeconds.toLong())
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isCompleted) EmeraldSuccess else MaterialTheme.colorScheme.primary
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("mark_lecture_complete_btn")
                        ) {
                            Icon(
                                imageVector = if (isCompleted) Icons.Filled.CheckCircle else Icons.Outlined.CheckCircle,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (isCompleted) "Completed" else "Mark Complete")
                        }

                        FilledTonalButton(
                            onClick = {
                                val nextBookmark = !isBookmarked
                                isBookmarked = nextBookmark
                                onSaveProgress(isCompleted, nextBookmark, currentSeconds.toLong())
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("bookmark_lecture_btn")
                        ) {
                            Icon(
                                imageVector = if (isBookmarked) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                                contentDescription = "Bookmark",
                                tint = if (isBookmarked) AmberAccent else MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (isBookmarked) "Saved" else "Save")
                        }
                    }
                }
            }

            // Tabs: Concepts | Formulas | Chapters (| Live Chat for recorded live classes)
            item {
                TabRow(
                    selectedTabIndex = selectedTab,
                    modifier = Modifier.padding(horizontal = 16.dp)
                ) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        text = { Text("Concepts", maxLines = 1) }
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        text = { Text("Formulas", maxLines = 1) }
                    )
                    Tab(
                        selected = selectedTab == 2,
                        onClick = { selectedTab = 2 },
                        text = { Text("Chapters", maxLines = 1) }
                    )
                    val showLiveChatTab = lecture.isRecordedFromLive || archivedLiveChat.isNotEmpty()
                    val showNotesTab = lecture.isRecordedFromLive || classNotes.isNotEmpty()
                    if (showLiveChatTab) {
                        Tab(
                            selected = selectedTab == 3,
                            onClick = { selectedTab = 3 },
                            text = { Text("Live Chat", maxLines = 1) }
                        )
                    }
                    if (showNotesTab) {
                        val notesTabIdx = if (showLiveChatTab) 4 else 3
                        Tab(
                            selected = selectedTab == notesTabIdx,
                            onClick = { selectedTab = notesTabIdx },
                            text = { Text("Notes (${classNotes.size})", maxLines = 1) }
                        )
                    }
                }
            }

            when (selectedTab) {
                0 -> items(lecture.summaryPoints) { point ->
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                    ) {
                        Text(
                            text = "• $point",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }

                1 -> items(lecture.keyFormulas) { formula ->
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                    ) {
                        Text(
                            text = formula,
                            style = MaterialTheme.typography.titleSmall,
                            fontFamily = JetBrainsMono,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }

                2 -> items(lecture.timestamps) { stamp ->
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .clickable {
                                currentSeconds = stamp.seconds.coerceIn(0, lecture.durationSeconds)
                                isPlaying = true
                            }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stamp.label,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Jump",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                3 -> {
                    val showLiveChatTab = lecture.isRecordedFromLive || archivedLiveChat.isNotEmpty()
                    if (showLiveChatTab) {
                        if (archivedLiveChat.isEmpty()) {
                            item {
                                Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                                    EmptyStateCard(
                                        title = "No live chat history",
                                        subtitle = "Chat messages from the live session appear here during recorded replay."
                                    )
                                }
                            }
                        } else {
                            items(archivedLiveChat, key = { it.id }) { msg ->
                                Card(
                                    shape = RoundedCornerShape(14.dp),
                                    colors = CardDefaults.cardColors(
                                        containerColor = if (msg.senderRole == "TEACHER") {
                                            MaterialTheme.colorScheme.primaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.surface
                                        }
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = "${msg.senderName} (${msg.senderRole})",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = msg.message,
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        if (classNotes.isEmpty()) {
                            item {
                                Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                                    EmptyStateCard(
                                        title = "No class notes uploaded yet",
                                        subtitle = "Teacher post-live notes appear here once uploaded."
                                    )
                                }
                            }
                        } else {
                            items(classNotes, key = { it.id }) { note ->
                                TeacherNoteCard(note)
                            }
                        }
                    }
                }

                else -> {
                    if (classNotes.isEmpty()) {
                        item {
                            Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                                EmptyStateCard(
                                    title = "No class notes uploaded yet",
                                    subtitle = "Teacher post-live notes appear here once uploaded after the live class."
                                )
                            }
                        }
                    } else {
                        items(classNotes, key = { it.id }) { note ->
                            TeacherNoteCard(note)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TeacherNoteCard(note: CloudLiveClassNote) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "${note.subject.uppercase()} • ${note.teacherName}",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = EmeraldSuccess
            )
            Text(
                text = note.noteTitle,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = note.noteContent,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (note.keyTakeaways.isNotBlank()) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Key Formulas / Takeaways: ${note.keyTakeaways}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(8.dp)
                    )
                }
            }
        }
    }
}
