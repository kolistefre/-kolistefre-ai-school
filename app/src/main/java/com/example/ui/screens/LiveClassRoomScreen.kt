package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.NoteAdd
import androidx.compose.material.icons.filled.PlayCircleFilled
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.filled.StopCircle
import androidx.compose.material.icons.filled.VideoCall
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.ui.platform.LocalContext
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.mutableIntStateOf
import com.example.data.CloudLiveClassNote
import com.example.data.CloudLivePoll
import com.example.data.CloudLivePollVote
import com.example.model.LiveChatMessageEntity
import com.example.model.LiveSessionEntity
import com.example.model.LiveSessionStatus
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GalleryCloudUploadSection
import com.example.ui.components.InAppVideoPlayer
import com.example.ui.components.ZoomLiveClassCard
import com.example.ui.components.buildZoomMeetingUrl
import com.example.ui.components.formatDuration
import com.example.ui.components.isZoomMeetingUrl
import com.example.ui.components.validateInAppVideoUrl
import com.example.ui.theme.AmberGlow
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.IndigoDeep
import com.example.ui.theme.JetBrainsMono
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun LiveClassRoomScreen(
    session: LiveSessionEntity,
    messages: List<LiveChatMessageEntity>,
    currentSenderName: String,
    isTeacherHost: Boolean,
    onBack: () -> Unit,
    onSendMessage: (message: String, isDoubt: Boolean) -> Unit,
    onUpdateBoard: (boardNote: String, boardFormula: String) -> Unit,
    onToggleRecordingSetting: (Boolean) -> Unit,
    onEndLiveClass: (publishRecording: Boolean) -> Unit,
    onTogglePublishRecorded: (Boolean) -> Unit,
    onWatchRecorded: (() -> Unit)?,
    polls: List<CloudLivePoll> = emptyList(),
    votes: List<CloudLivePollVote> = emptyList(),
    currentUserUid: String = "",
    sessionNotes: List<CloudLiveClassNote> = emptyList(),
    isBlockedInBatch: Boolean = false,
    onCreatePoll: ((question: String, options: List<String>, correctOptionIndex: Int) -> Unit)? = null,
    onClosePoll: ((pollId: String) -> Unit)? = null,
    onVotePoll: ((poll: CloudLivePoll, optionIndex: Int) -> Unit)? = null,
    onPublishPostLiveNote: ((noteTitle: String, noteContent: String, keyTakeaways: String) -> Unit)? = null,
    onUpdateVideoUrl: ((videoUrl: String) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val isLive = LiveSessionStatus.fromRaw(session.status) == LiveSessionStatus.LIVE
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(isLive, session.id) {
        while (isLive) {
            nowMillis = System.currentTimeMillis()
            delay(1000L)
        }
    }
    val elapsedSeconds = if (isLive) {
        ((nowMillis - session.startedAtMillis) / 1000L).toInt().coerceAtLeast(0)
    } else {
        ((session.endedAtMillis - session.startedAtMillis) / 1000L).toInt().coerceAtLeast(0)
    }

    var filterDoubtsOnly by remember { mutableStateOf(false) }
    var chatInput by remember { mutableStateOf("") }
    var sendAsDoubt by remember { mutableStateOf(false) }
    var showBoardDialog by remember { mutableStateOf(false) }
    var showVideoDialog by remember { mutableStateOf(false) }
    var showPollDialog by remember { mutableStateOf(false) }
    var showAddNotesDialog by remember { mutableStateOf(false) }
    var showViewNotesDialog by remember { mutableStateOf(false) }

    val displayedMessages = remember(messages, filterDoubtsOnly) {
        if (filterDoubtsOnly) messages.filter { it.isDoubt } else messages
    }
    val listState = rememberLazyListState()
    LaunchedEffect(displayedMessages.size) {
        if (displayedMessages.isNotEmpty()) {
            listState.animateScrollToItem(displayedMessages.lastIndex)
        }
    }

    val pulseTransition = rememberInfiniteTransition(label = "live_pulse")
    val liveAlpha by pulseTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(750),
            repeatMode = RepeatMode.Reverse
        ),
        label = "live_dot_alpha"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .imePadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 840.dp)
                .fillMaxSize()
        ) {
            // Top Live Stream Classroom Stage
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(IndigoDeep, Color(0xFF141E15))
                        )
                    )
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier
                                .size(48.dp)
                                .background(Color.White.copy(alpha = 0.12f), CircleShape)
                                .testTag("live_room_back_btn")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back",
                                tint = Color.White
                            )
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                color = if (isLive) CoralAlert else Color(0xFF243025),
                                shape = RoundedCornerShape(50)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.FiberManualRecord,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier
                                            .size(10.dp)
                                            .alpha(if (isLive) liveAlpha else 1f)
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        text = if (isLive) "LIVE ${formatDuration(elapsedSeconds)}" else "ENDED",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = JetBrainsMono,
                                        color = Color.White
                                    )
                                }
                            }

                            Surface(
                                color = if (session.recordingEnabled) EmeraldSuccess.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.12f),
                                shape = RoundedCornerShape(50)
                            ) {
                                Text(
                                    text = if (session.recordingEnabled) "REC ON" else "REC OFF",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (session.recordingEnabled) AmberGlow else Color.White.copy(alpha = 0.7f),
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                                )
                            }
                        }

                        Surface(
                            color = Color.White.copy(alpha = 0.12f),
                            shape = RoundedCornerShape(50)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Visibility,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = if (isLive) "${128 + messages.size * 3}" else "Replay",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White
                                )
                            }
                        }
                    }

                    // Zoom Live Class OR In-App Video/MP3 Stage
                    if (session.videoUrl.isNotBlank()) {
                        if (isZoomMeetingUrl(session.videoUrl)) {
                            ZoomLiveClassCard(
                                zoomUrl = session.videoUrl,
                                isLive = isLive,
                                isTeacherHost = isTeacherHost,
                                title = session.title
                            )
                        } else {
                            InAppVideoPlayer(
                                videoUrl = session.videoUrl,
                                isLiveStream = isLive
                            )
                        }
                    }

                    // Digital Live Board
                    Surface(
                        color = Color(0xFF162017),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${session.batchTitle} • ${session.subject}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = AmberGlow
                                )
                                Text(
                                    text = session.teacherName,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.75f)
                                )
                            }
                            Text(
                                text = session.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Surface(
                                color = Color.White.copy(alpha = 0.08f),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = session.boardFormula,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontFamily = JetBrainsMono,
                                        color = AmberGlow
                                    )
                                    Text(
                                        text = session.boardNote,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color.White.copy(alpha = 0.85f)
                                    )
                                }
                            }
                        }
                    }

                    // Teacher Live Controls OR Watch Recorded CTA
                    if (isTeacherHost) {
                        if (isLive) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { onToggleRecordingSetting(!session.recordingEnabled) },
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("live_toggle_rec_btn")
                                ) {
                                    Text(
                                        text = if (session.recordingEnabled) "Rec: ON" else "Rec: OFF",
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                }
                                OutlinedButton(
                                    onClick = { showBoardDialog = true },
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = AmberGlow),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("live_edit_board_btn")
                                ) {
                                    Icon(Icons.Filled.EditNote, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Board", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                            if (onUpdateVideoUrl != null || onCreatePoll != null) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (onUpdateVideoUrl != null) {
                                        OutlinedButton(
                                            onClick = { showVideoDialog = true },
                                            colors = ButtonDefaults.outlinedButtonColors(
                                                contentColor = if (session.videoUrl.isNotBlank()) EmeraldSuccess else AmberGlow
                                            ),
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(48.dp)
                                                .testTag("live_set_video_btn")
                                        ) {
                                            Icon(Icons.Filled.VideoCall, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = when {
                                                    isZoomMeetingUrl(session.videoUrl) -> "Zoom ON"
                                                    session.videoUrl.isNotBlank() -> "Media ON"
                                                    else -> "Zoom / Media"
                                                },
                                                style = MaterialTheme.typography.labelMedium
                                            )
                                        }
                                    }
                                    if (onCreatePoll != null) {
                                        OutlinedButton(
                                            onClick = { showPollDialog = true },
                                            colors = ButtonDefaults.outlinedButtonColors(contentColor = AmberGlow),
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(48.dp)
                                                .testTag("live_create_poll_btn")
                                        ) {
                                            Icon(Icons.Filled.BarChart, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Poll", style = MaterialTheme.typography.labelMedium)
                                        }
                                    }
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = { onEndLiveClass(true) },
                                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldSuccess),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .weight(1.3f)
                                        .height(48.dp)
                                        .testTag("live_end_publish_btn")
                                ) {
                                    Icon(Icons.Filled.StopCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("End & Save Recorded", style = MaterialTheme.typography.labelMedium)
                                }
                                OutlinedButton(
                                    onClick = { onEndLiveClass(false) },
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = CoralAlert),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .weight(0.7f)
                                        .height(48.dp)
                                        .testTag("live_end_only_btn")
                                ) {
                                    Text("End Only", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = { onTogglePublishRecorded(!session.recordingPublished) },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (session.recordingPublished) CoralAlert else EmeraldSuccess
                                    ),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("live_toggle_publish_rec_btn")
                                ) {
                                    Text(
                                        text = if (session.recordingPublished) {
                                            "Unpublish Video"
                                        } else {
                                            "Publish Video"
                                        }
                                    )
                                }
                                if (onPublishPostLiveNote != null) {
                                    Button(
                                        onClick = { showAddNotesDialog = true },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = AmberGlow,
                                            contentColor = IndigoDeep
                                        ),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("live_add_notes_btn")
                                    ) {
                                        Icon(Icons.Filled.NoteAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Add Notes", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    } else if (isBlockedInBatch) {
                        Surface(
                            color = CoralAlert.copy(alpha = 0.25f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Filled.Block, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                                Text(
                                    text = "You are blocked from ${session.batchTitle} and cannot attend Live Classes until Master Admin or Batch Manager unblocks you.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White
                                )
                            }
                        }
                    } else if (!isLive && session.recordingPublished && onWatchRecorded != null) {
                        Button(
                            onClick = onWatchRecorded,
                            colors = ButtonDefaults.buttonColors(containerColor = AmberGlow, contentColor = IndigoDeep),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("live_watch_recorded_btn")
                        ) {
                            Icon(Icons.Filled.PlayCircleFilled, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Watch Recorded Video Replay", fontWeight = FontWeight.Bold)
                        }
                    } else if (!isLive) {
                        Surface(
                            color = Color.White.copy(alpha = 0.12f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Live class ended. Recorded replay & teacher class notes appear once published.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.85f),
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                            )
                        }
                    }

                    if (sessionNotes.isNotEmpty()) {
                        OutlinedButton(
                            onClick = { showViewNotesDialog = true },
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = AmberGlow),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("live_view_notes_btn")
                        ) {
                            Icon(Icons.Filled.Description, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Teacher Post-Class Notes (${sessionNotes.size})")
                        }
                    }
                }
            }

            // Live Chat Header + Filter
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Forum,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Live Class Chat (${messages.size})",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = !filterDoubtsOnly,
                        onClick = { filterDoubtsOnly = false },
                        label = { Text("All") }
                    )
                    FilterChip(
                        selected = filterDoubtsOnly,
                        onClick = { filterDoubtsOnly = true },
                        label = { Text("Doubts") }
                    )
                }
            }

            // Live Chat & Polls List
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (polls.isNotEmpty()) {
                    items(polls, key = { "poll_${it.id}" }) { poll ->
                        val pollVotes = votes.filter { it.pollId == poll.id }
                        LivePollCard(
                            poll = poll,
                            pollVotes = pollVotes,
                            currentUserUid = currentUserUid,
                            isTeacherHost = isTeacherHost,
                            canVote = !isBlockedInBatch && poll.active && onVotePoll != null,
                            onVote = { optionIndex -> onVotePoll?.invoke(poll, optionIndex) },
                            onClosePoll = if (isTeacherHost && poll.active && onClosePoll != null) {
                                { onClosePoll.invoke(poll.id) }
                            } else null
                        )
                    }
                }

                if (displayedMessages.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Filled.Forum,
                            title = "No messages yet",
                            subtitle = "Start the live conversation or ask a doubt below."
                        )
                    }
                } else {
                    items(displayedMessages, key = { it.id }) { msg ->
                        LiveChatBubble(msg)
                    }
                }
            }

            // Live Chat Composer Bar
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 4.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (!isTeacherHost) {
                            FilterChip(
                                selected = sendAsDoubt,
                                onClick = { sendAsDoubt = !sendAsDoubt },
                                label = { Text("Doubt") }
                            )
                        }
                        OutlinedTextField(
                            value = chatInput,
                            onValueChange = { chatInput = it },
                            enabled = !isBlockedInBatch || isTeacherHost,
                            placeholder = {
                                Text(
                                    text = when {
                                        isBlockedInBatch && !isTeacherHost -> "Blocked from this batch chat"
                                        isTeacherHost -> "Reply to students live..."
                                        else -> "Type live message or doubt..."
                                    }
                                )
                            },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("live_chat_input")
                        )
                        FilledIconButton(
                            enabled = chatInput.trim().isNotEmpty() && (!isBlockedInBatch || isTeacherHost),
                            onClick = {
                                onSendMessage(chatInput, if (isTeacherHost) false else sendAsDoubt)
                                chatInput = ""
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("live_chat_send_btn")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Send,
                                contentDescription = "Send chat message"
                            )
                        }
                    }
                }
            }
        }
    }

    if (showBoardDialog) {
        var noteText by remember(session.id, showBoardDialog) { mutableStateOf(session.boardNote) }
        var formulaText by remember(session.id, showBoardDialog) { mutableStateOf(session.boardFormula) }
        AlertDialog(
            onDismissRequest = { showBoardDialog = false },
            title = { Text("Update Live Digital Board") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = formulaText,
                        onValueChange = { formulaText = it },
                        label = { Text("Live Formula / Equation") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = noteText,
                        onValueChange = { noteText = it },
                        label = { Text("Class Board Note") },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateBoard(noteText, formulaText)
                        showBoardDialog = false
                    }
                ) {
                    Text("Push Live")
                }
            },
            dismissButton = {
                TextButton(onClick = { showBoardDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showVideoDialog && isTeacherHost && onUpdateVideoUrl != null) {
        var urlInput by remember(session.id, showVideoDialog) { mutableStateOf(session.videoUrl) }
        var isUploadingMedia by remember { mutableStateOf(false) }
        var videoError by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { if (!isUploadingMedia) showVideoDialog = false },
            title = { Text("Zoom Live Class / Upload Recording") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Paste a Zoom invite link (https://zoom.us/j/...) for live classes, or upload a recorded video / MP3 directly from your gallery (no YouTube).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = urlInput,
                        onValueChange = {
                            urlInput = it
                            videoError = null
                        },
                        label = { Text("Zoom Link or Media URL") },
                        placeholder = { Text("https://us05web.zoom.us/j/... or .mp3/.mp4") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("live_video_url_input")
                    )
                    GalleryCloudUploadSection(
                        batchId = session.batchId,
                        testTagPrefix = "live_dialog",
                        onUploadedUrl = { uploadedUrl ->
                            urlInput = uploadedUrl
                            videoError = null
                        },
                        onUseLocalPreview = { localUri ->
                            urlInput = localUri
                            videoError = null
                        },
                        onBusyChanged = { busy -> isUploadingMedia = busy }
                    )
                    if (videoError != null) {
                        Text(
                            text = videoError ?: "",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = !isUploadingMedia,
                    onClick = {
                        val trimmed = urlInput.trim()
                        val resolved = if (trimmed.isNotEmpty() && trimmed.all { it.isDigit() || it == ' ' || it == '-' }) {
                            buildZoomMeetingUrl(trimmed) ?: run {
                                videoError = "Enter a valid 9–12 digit Zoom Meeting ID or HTTPS URL."
                                return@Button
                            }
                        } else {
                            trimmed
                        }
                        val err = validateInAppVideoUrl(resolved)
                        if (err != null) {
                            videoError = err
                        } else {
                            onUpdateVideoUrl(resolved)
                            showVideoDialog = false
                        }
                    },
                    modifier = Modifier.testTag("live_video_save_btn")
                ) {
                    Text("Save & Go Live")
                }
            },
            dismissButton = {
                Row {
                    if (session.videoUrl.isNotBlank()) {
                        TextButton(
                            enabled = !isUploadingMedia,
                            onClick = {
                                onUpdateVideoUrl("")
                                showVideoDialog = false
                            }
                        ) { Text("Remove") }
                    }
                    TextButton(
                        enabled = !isUploadingMedia,
                        onClick = { showVideoDialog = false }
                    ) { Text("Cancel") }
                }
            }
        )
    }

    if (showPollDialog && isTeacherHost && onCreatePoll != null) {
        var pollQuestion by remember { mutableStateOf("") }
        var optionA by remember { mutableStateOf("") }
        var optionB by remember { mutableStateOf("") }
        var optionC by remember { mutableStateOf("") }
        var optionD by remember { mutableStateOf("") }
        var correctIdx by remember { mutableIntStateOf(-1) }
        var pollError by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { showPollDialog = false },
            title = { Text("Launch Teacher Live Poll") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = pollQuestion,
                        onValueChange = { pollQuestion = it },
                        label = { Text("Poll Question") },
                        singleLine = false,
                        minLines = 2,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("live_poll_question_input")
                    )
                    OutlinedTextField(
                        value = optionA,
                        onValueChange = { optionA = it },
                        label = { Text("Option A (required)") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("live_poll_opt_a")
                    )
                    OutlinedTextField(
                        value = optionB,
                        onValueChange = { optionB = it },
                        label = { Text("Option B (required)") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("live_poll_opt_b")
                    )
                    OutlinedTextField(
                        value = optionC,
                        onValueChange = { optionC = it },
                        label = { Text("Option C (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = optionD,
                        onValueChange = { optionD = it },
                        label = { Text("Option D (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        text = "Correct Answer (optional)",
                        style = MaterialTheme.typography.labelMedium
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(
                            selected = correctIdx == -1,
                            onClick = { correctIdx = -1 },
                            label = { Text("None") }
                        )
                        listOf("A", "B", "C", "D").forEachIndexed { idx, label ->
                            FilterChip(
                                selected = correctIdx == idx,
                                onClick = { correctIdx = idx },
                                label = { Text(label) }
                            )
                        }
                    }
                    if (pollError != null) {
                        Text(
                            text = pollError ?: "",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val opts = listOf(optionA, optionB, optionC, optionD)
                            .map { it.trim() }
                            .filter { it.isNotEmpty() }
                        when {
                            pollQuestion.trim().isEmpty() -> pollError = "Enter poll question."
                            opts.size < 2 -> pollError = "Enter at least Option A and Option B."
                            else -> {
                                val resolvedCorrect = if (correctIdx in opts.indices) correctIdx else -1
                                onCreatePoll(pollQuestion.trim(), opts, resolvedCorrect)
                                showPollDialog = false
                            }
                        }
                    },
                    modifier = Modifier.testTag("live_poll_submit_btn")
                ) {
                    Text("Launch Poll")
                }
            },
            dismissButton = {
                TextButton(onClick = { showPollDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showAddNotesDialog && isTeacherHost && !isLive && onPublishPostLiveNote != null) {
        var noteTitle by remember(session.id) { mutableStateOf("${session.title} — Class Notes") }
        var noteContent by remember { mutableStateOf("") }
        var keyTakeaways by remember { mutableStateOf(session.boardFormula) }
        var noteError by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { showAddNotesDialog = false },
            title = { Text("Teacher Post-Live Class Notes") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = noteTitle,
                        onValueChange = { noteTitle = it },
                        label = { Text("Note Title") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("live_note_title_input")
                    )
                    OutlinedTextField(
                        value = noteContent,
                        onValueChange = { noteContent = it },
                        label = { Text("Detailed Lecture Summary & Derivations") },
                        minLines = 3,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("live_note_content_input")
                    )
                    OutlinedTextField(
                        value = keyTakeaways,
                        onValueChange = { keyTakeaways = it },
                        label = { Text("Key Formulas / Takeaways") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (noteError != null) {
                        Text(
                            text = noteError ?: "",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        when {
                            noteTitle.trim().isEmpty() -> noteError = "Enter a note title."
                            noteContent.trim().isEmpty() -> noteError = "Enter note summary."
                            else -> {
                                onPublishPostLiveNote(
                                    noteTitle.trim(),
                                    noteContent.trim(),
                                    keyTakeaways.trim()
                                )
                                showAddNotesDialog = false
                            }
                        }
                    },
                    modifier = Modifier.testTag("live_note_publish_btn")
                ) {
                    Text("Share Notes")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddNotesDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showViewNotesDialog) {
        AlertDialog(
            onDismissRequest = { showViewNotesDialog = false },
            title = { Text("Post-Live Class Notes (${sessionNotes.size})") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    sessionNotes.forEach { note ->
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = note.noteTitle,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "By ${note.teacherName} • ${note.subject}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = note.noteContent,
                                    style = MaterialTheme.typography.bodySmall
                                )
                                if (note.keyTakeaways.isNotBlank()) {
                                    Text(
                                        text = "Key Takeaways: ${note.keyTakeaways}",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = { showViewNotesDialog = false }) { Text("Close") }
            }
        )
    }
}

@Composable
private fun LivePollCard(
    poll: CloudLivePoll,
    pollVotes: List<CloudLivePollVote>,
    currentUserUid: String,
    isTeacherHost: Boolean,
    canVote: Boolean,
    onVote: (Int) -> Unit,
    onClosePoll: (() -> Unit)?
) {
    val myVote = pollVotes.firstOrNull { it.voterUid == currentUserUid }
    val totalVotes = pollVotes.size

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("live_poll_card_${poll.id}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.BarChart,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = if (poll.active) "LIVE TEACHER POLL • $totalVotes votes" else "POLL CLOSED • $totalVotes votes",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (poll.active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (onClosePoll != null) {
                    TextButton(
                        onClick = onClosePoll,
                        modifier = Modifier.testTag("live_close_poll_${poll.id}")
                    ) {
                        Text("End Poll", color = CoralAlert)
                    }
                }
            }

            Text(
                text = poll.question,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )

            poll.options.forEachIndexed { idx, optLabel ->
                val count = pollVotes.count { it.selectedOptionIndex == idx }
                val fraction = if (totalVotes > 0) count.toFloat() / totalVotes.toFloat() else 0f
                val pct = (fraction * 100f).toInt()
                val isMyChoice = myVote?.selectedOptionIndex == idx
                val showCorrect = !poll.active && poll.correctOptionIndex == idx
                val isInteractive = canVote && myVote == null && !isTeacherHost

                Surface(
                    color = when {
                        showCorrect -> EmeraldSuccess.copy(alpha = 0.16f)
                        isMyChoice -> MaterialTheme.colorScheme.primaryContainer
                        else -> MaterialTheme.colorScheme.surface
                    },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clickable(enabled = isInteractive) { onVote(idx) }
                        .testTag("live_poll_opt_${poll.id}_$idx")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                if (isMyChoice || showCorrect) {
                                    Icon(
                                        imageVector = Icons.Filled.CheckCircle,
                                        contentDescription = null,
                                        tint = if (showCorrect) EmeraldSuccess else MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                Text(
                                    text = "${'A' + idx}. $optLabel",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (isMyChoice || showCorrect) FontWeight.Bold else FontWeight.Normal
                                )
                            }
                            if (myVote != null || isTeacherHost || !poll.active) {
                                Text(
                                    text = "$pct% ($count)",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = JetBrainsMono,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        if (myVote != null || isTeacherHost || !poll.active) {
                            LinearProgressIndicator(
                                progress = { fraction },
                                color = if (showCorrect) EmeraldSuccess else MaterialTheme.colorScheme.primary,
                                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }

            if (!isTeacherHost && myVote != null) {
                Text(
                    text = "Vote recorded for option ${'A' + myVote.selectedOptionIndex}",
                    style = MaterialTheme.typography.labelSmall,
                    color = EmeraldSuccess,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun LiveChatBubble(message: LiveChatMessageEntity) {
    val isTeacher = message.senderRole.equals("TEACHER", ignoreCase = true)
    val timeText = remember(message.createdAtMillis) {
        SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(message.createdAtMillis))
    }

    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isTeacher) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surface
            }
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("live_chat_msg_${message.id}")
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = message.senderName,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (isTeacher) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        }
                    )
                    Surface(
                        color = if (isTeacher) AmberGlow else MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = if (isTeacher) "TEACHER" else "STUDENT",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isTeacher) IndigoDeep else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    if (message.isDoubt) {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = "DOUBT",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Text(
                    text = timeText,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Text(
                text = message.message,
                style = MaterialTheme.typography.bodyMedium,
                color = if (isTeacher) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurface
                }
            )
        }
    }
}
