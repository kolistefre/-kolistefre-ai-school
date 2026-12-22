package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NoteAdd
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.PlayCircleFilled
import androidx.compose.material.icons.filled.QuestionAnswer
import androidx.compose.material.icons.filled.VideoCall
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.IconButton
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.CloudLiveClassNote
import com.example.model.Batch
import com.example.model.DraftTestQuestion
import com.example.model.ExamGoal
import com.example.model.LiveSessionEntity
import com.example.model.LiveSessionStatus
import com.example.model.Quiz
import com.example.model.StaffRole
import com.example.model.StudyNote
import com.example.model.TeacherBatchAccessEntity
import com.example.model.TeamMemberEntity
import com.example.model.UiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GalleryCloudUploadSection
import com.example.ui.components.StatTile
import com.example.ui.components.buildZoomMeetingUrl
import com.example.ui.components.isAudioClassUrl
import com.example.ui.components.isZoomMeetingUrl
import com.example.ui.components.openZoomAppOrWeb
import com.example.ui.components.testCreatorSectionItems
import com.example.ui.components.validateInAppVideoUrl
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.IndigoPrimary

@Composable
fun TeacherPanelScreen(
    batches: List<Batch>,
    quizzes: List<Quiz>,
    teamMembers: List<TeamMemberEntity>,
    teacherBatchAccess: List<TeacherBatchAccessEntity>,
    liveSessions: List<LiveSessionEntity>,
    selectedTeacherId: String,
    onSelectTeacher: (String) -> Unit,
    studyNotesState: UiState<List<StudyNote>>,
    onStartLiveClass: (
        teacherId: String,
        batch: Batch,
        title: String,
        subject: String,
        boardNote: String,
        boardFormula: String,
        isDemoFree: Boolean,
        recordingEnabled: Boolean,
        videoUrl: String
    ) -> Unit,
    onOpenLiveStudio: (sessionId: String) -> Unit,
    onEndLiveClass: (sessionId: String, publishRecording: Boolean) -> Unit,
    onSetRecordedAvailability: (sessionId: String, makeAvailable: Boolean) -> Unit,
    onPublishLecture: (
        teacherId: String,
        batchId: String,
        title: String,
        subject: String,
        instructor: String,
        durationMinutes: Int,
        isDemoFree: Boolean,
        summary: String,
        formula: String,
        videoUrl: String
    ) -> Unit,
    onPublishTest: (
        title: String,
        subject: String,
        examGoal: ExamGoal,
        durationMinutes: Int,
        marksPerCorrect: Int,
        negativeMark: Int,
        difficulty: String,
        createdByRole: String,
        isUniversal: Boolean,
        targetBatchId: String,
        targetBatchTitle: String,
        questions: List<DraftTestQuestion>
    ) -> Unit,
    onDeleteTest: (quizId: String) -> Unit,
    onReplyToDoubt: (noteId: String, replyText: String, teacherName: String) -> Unit,
    lockedTeacherEmail: String? = null,
    liveClassNotes: List<CloudLiveClassNote> = emptyList(),
    onPublishLiveClassNote: (session: LiveSessionEntity, noteTitle: String, noteContent: String, keyTakeaways: String) -> Unit = { _, _, _, _ -> },
    onDeleteLiveClassNote: (noteId: String) -> Unit = {},
    onUpdateLiveVideoUrl: (sessionId: String, videoUrl: String) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    var activeTab by remember { mutableIntStateOf(0) }
    val activeTeachers = remember(teamMembers) {
        teamMembers.filter { StaffRole.fromRaw(it.role).canTeach }
    }
    val activeTeacher = activeTeachers.firstOrNull { it.id == selectedTeacherId }
        ?: activeTeachers.firstOrNull()

    val teacherAccessMap = remember(teacherBatchAccess, activeTeacher) {
        teacherBatchAccess
            .filter { it.teacherId == activeTeacher?.id }
            .associateBy { it.batchId }
    }
    val assignedBatches = remember(batches, teacherAccessMap) {
        batches.filter { teacherAccessMap.containsKey(it.id) }
    }

    val notes = (studyNotesState as? UiState.Success)?.data.orEmpty()
    val openDoubts = notes.count { !it.resolved }
    val totalLectures = assignedBatches.sumOf { it.lectures.size }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 840.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Teacher Panel",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Publish live lectures, create DPPs, and resolve student doubts",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (lockedTeacherEmail != null && activeTeacher != null) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = "${activeTeacher.name} • ${activeTeacher.subjectOrDept}",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Text(
                                    text = "Verified Teacher Account ($lockedTeacherEmail)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                )
                            }
                        }
                    } else {
                        Text(
                            text = "Active Faculty Account (Managed by Admin)",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (activeTeachers.isEmpty()) {
                            EmptyStateCard(
                                icon = Icons.Filled.Lock,
                                title = "No active Teacher roles assigned",
                                subtitle = "Open the Admin Panel and assign the Teacher role to a faculty member first."
                            )
                        } else {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(activeTeachers, key = { it.id }) { t ->
                                    FilterChip(
                                        selected = activeTeacher?.id == t.id,
                                        onClick = { onSelectTeacher(t.id) },
                                        label = { Text("${t.name} (${t.subjectOrDept})") },
                                        modifier = Modifier.testTag("teacher_switch_${t.id}")
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (activeTeacher != null) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        StatTile(
                            icon = Icons.Filled.VideoCall,
                            label = "Batch Lectures",
                            value = "$totalLectures",
                            accentColor = IndigoPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        StatTile(
                            icon = Icons.Filled.QuestionAnswer,
                            label = "Open Doubts",
                            value = "$openDoubts",
                            accentColor = AmberAccent,
                            modifier = Modifier.weight(1f)
                        )
                        StatTile(
                            icon = Icons.Filled.CheckCircle,
                            label = "Assigned Batches",
                            value = "${assignedBatches.size}",
                            accentColor = EmeraldSuccess,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                item {
                    TabRow(selectedTabIndex = activeTab) {
                        Tab(
                            selected = activeTab == 0,
                            onClick = { activeTab = 0 },
                            text = { Text("Go Live", maxLines = 1) },
                            modifier = Modifier.testTag("teacher_tab_live")
                        )
                        Tab(
                            selected = activeTab == 1,
                            onClick = { activeTab = 1 },
                            text = { Text("Lecture", maxLines = 1) },
                            modifier = Modifier.testTag("teacher_tab_lecture")
                        )
                        Tab(
                            selected = activeTab == 2,
                            onClick = { activeTab = 2 },
                            text = { Text("Doubts ($openDoubts)", maxLines = 1) },
                            modifier = Modifier.testTag("teacher_tab_doubts")
                        )
                        Tab(
                            selected = activeTab == 3,
                            onClick = { activeTab = 3 },
                            text = { Text("Tests", maxLines = 1) },
                            modifier = Modifier.testTag("teacher_tab_dpp")
                        )
                    }
                }

                when (activeTab) {
                    0 -> {
                        item {
                            StartLiveClassForm(
                                teacher = activeTeacher,
                                assignedBatches = assignedBatches,
                                assignedSubjectsByBatch = teacherAccessMap.mapValues { it.value.assignedSubject },
                                onStartLive = { batch, title, subject, note, formula, free, rec, vidUrl ->
                                    onStartLiveClass(
                                        activeTeacher.id,
                                        batch,
                                        title,
                                        subject,
                                        note,
                                        formula,
                                        free,
                                        rec,
                                        vidUrl
                                    )
                                }
                            )
                        }
                        val teacherSessions = liveSessions.filter { it.teacherId == activeTeacher.id }
                        if (teacherSessions.isNotEmpty()) {
                            item {
                                Text(
                                    text = "Your Live Streams & Recorded Videos",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                            }
                            items(teacherSessions, key = { it.id }) { session ->
                                val sessionNotes = liveClassNotes.filter { it.sessionId == session.id }
                                TeacherLiveSessionCard(
                                    session = session,
                                    sessionNotes = sessionNotes,
                                    onOpenStudio = { onOpenLiveStudio(session.id) },
                                    onEndAndPublish = { onEndLiveClass(session.id, true) },
                                    onToggleRecorded = { makeAvailable ->
                                        onSetRecordedAvailability(session.id, makeAvailable)
                                    },
                                    onPublishNote = { nTitle, nContent, takeaways ->
                                        onPublishLiveClassNote(session, nTitle, nContent, takeaways)
                                    },
                                    onDeleteNote = onDeleteLiveClassNote,
                                    onUpdateVideoUrl = { newUrl ->
                                        onUpdateLiveVideoUrl(session.id, newUrl)
                                    }
                                )
                            }
                        }
                    }

                    1 -> item {
                        PublishLectureForm(
                            teacher = activeTeacher,
                            assignedBatches = assignedBatches,
                            assignedSubjectsByBatch = teacherAccessMap.mapValues { it.value.assignedSubject },
                            onPublish = { batchId, title, subject, instructor, dur, free, sum, form, vidUrl ->
                                onPublishLecture(
                                    activeTeacher.id,
                                    batchId,
                                    title,
                                    subject,
                                    instructor,
                                    dur,
                                    free,
                                    sum,
                                    form,
                                    vidUrl
                                )
                            }
                        )
                    }

                    2 -> {
                        if (notes.isEmpty()) {
                            item {
                                EmptyStateCard(
                                    icon = Icons.Filled.QuestionAnswer,
                                    title = "No student doubts right now",
                                    subtitle = "Doubts posted by students in their Notes Vault appear here for faculty answers."
                                )
                            }
                        } else {
                            items(notes, key = { it.id }) { note ->
                                TeacherDoubtCard(
                                    note = note,
                                    defaultTeacherName = activeTeacher.name,
                                    onReply = { reply, teacher ->
                                        onReplyToDoubt(note.id, reply, teacher)
                                    }
                                )
                            }
                        }
                    }

                    else -> {
                        testCreatorSectionItems(
                            roleLabel = "Teacher (${activeTeacher.name})",
                            roleTag = "teacher",
                            defaultSubject = activeTeacher.subjectOrDept,
                            allowUniversalToggle = false,
                            batches = assignedBatches.ifEmpty { batches },
                            existingQuizzes = quizzes,
                            onPublishTest = onPublishTest,
                            onDeleteTest = onDeleteTest
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StartLiveClassForm(
    teacher: TeamMemberEntity,
    assignedBatches: List<Batch>,
    assignedSubjectsByBatch: Map<String, String>,
    onStartLive: (
        batch: Batch,
        title: String,
        subject: String,
        boardNote: String,
        boardFormula: String,
        isDemoFree: Boolean,
        recordingEnabled: Boolean,
        videoUrl: String
    ) -> Unit
) {
    val context = LocalContext.current
    var selectedBatchId by remember(teacher.id, assignedBatches) {
        mutableStateOf(assignedBatches.firstOrNull()?.id ?: "")
    }
    var title by remember { mutableStateOf("") }
    var subject by remember(teacher.id, selectedBatchId) {
        mutableStateOf(assignedSubjectsByBatch[selectedBatchId] ?: teacher.subjectOrDept)
    }
    var boardNote by remember { mutableStateOf("") }
    var boardFormula by remember { mutableStateOf("") }
    var useZoomMode by remember { mutableStateOf(true) }
    var zoomInput by remember { mutableStateOf("") }
    var zoomPasscode by remember { mutableStateOf("") }
    var videoUrl by remember { mutableStateOf("") }
    var isUploadingMedia by remember { mutableStateOf(false) }
    var uploadResetKey by remember { mutableIntStateOf(0) }
    var recordLive by remember { mutableStateOf(true) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var zoomLaunchHint by remember { mutableStateOf<String?>(null) }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Start Live Class (${teacher.name})",
                style = MaterialTheme.typography.titleMedium
            )
            if (assignedBatches.isEmpty()) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "No batch assigned to ${teacher.name}. Ask Admin to grant batch teaching access first.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            } else {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(assignedBatches, key = { it.id }) { batch ->
                        FilterChip(
                            selected = selectedBatchId == batch.id,
                            onClick = {
                                selectedBatchId = batch.id
                                subject = assignedSubjectsByBatch[batch.id] ?: teacher.subjectOrDept
                            },
                            label = { Text(batch.title) }
                        )
                    }
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Live Class Topic (e.g. Gauss Law Live Numericals)") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("teacher_live_title_input")
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = subject,
                    onValueChange = { subject = it },
                    label = { Text("Subject") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = boardFormula,
                    onValueChange = { boardFormula = it },
                    label = { Text("Live Formula") },
                    singleLine = true,
                    modifier = Modifier.weight(1.3f)
                )
            }
            OutlinedTextField(
                value = boardNote,
                onValueChange = { boardNote = it },
                label = { Text("Live Board Notes") },
                minLines = 2,
                modifier = Modifier.fillMaxWidth()
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = useZoomMode,
                    onClick = {
                        useZoomMode = true
                        errorMsg = null
                    },
                    label = { Text("Zoom Live (Recommended)") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.VideoCall,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    modifier = Modifier.testTag("teacher_mode_zoom_chip")
                )
                FilterChip(
                    selected = !useZoomMode,
                    onClick = {
                        useZoomMode = false
                        errorMsg = null
                    },
                    label = { Text("Video / MP3") },
                    modifier = Modifier.testTag("teacher_mode_media_chip")
                )
            }

            if (useZoomMode) {
                Surface(
                    color = Color(0xFF2D8CFF).copy(alpha = 0.12f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Zoom Live Class Setup",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            OutlinedButton(
                                onClick = {
                                    val opened = openZoomAppOrWeb(context)
                                    zoomLaunchHint = if (opened) {
                                        "Zoom opened! Start/schedule meeting and paste ID or link below."
                                    } else {
                                        "Could not open Zoom. Install Zoom app or open zoom.us in browser."
                                    }
                                },
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("teacher_open_zoom_app_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.OpenInNew,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Open Zoom", maxLines = 1)
                            }
                        }
                        OutlinedTextField(
                            value = zoomInput,
                            onValueChange = {
                                zoomInput = it
                                errorMsg = null
                            },
                            label = { Text("Zoom Meeting ID or Invite Link") },
                            placeholder = { Text("812 3456 7890 or https://zoom.us/j/...") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("teacher_live_video_url_input")
                        )
                        if (!zoomInput.contains("://")) {
                            OutlinedTextField(
                                value = zoomPasscode,
                                onValueChange = { zoomPasscode = it },
                                label = { Text("Zoom Passcode (Optional)") },
                                placeholder = { Text("e.g. 123456") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("teacher_zoom_passcode_input")
                            )
                        }
                        val previewZoomUrl = remember(zoomInput, zoomPasscode) {
                            buildZoomMeetingUrl(zoomInput, zoomPasscode)
                        }
                        if (!previewZoomUrl.isNullOrBlank()) {
                            Text(
                                text = "Ready: $previewZoomUrl",
                                style = MaterialTheme.typography.labelSmall,
                                color = EmeraldSuccess
                            )
                        }
                        if (zoomLaunchHint != null) {
                            Text(
                                text = zoomLaunchHint ?: "",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Text(
                            text = "Students join straight in Zoom with one tap (no YouTube). Board notes & live chat still work inside the app.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                key(uploadResetKey) {
                    GalleryCloudUploadSection(
                        batchId = selectedBatchId.ifBlank { "general" },
                        testTagPrefix = "teacher_live",
                        onUploadedUrl = { uploadedUrl ->
                            videoUrl = uploadedUrl
                            errorMsg = null
                        },
                        onUseLocalPreview = { localUri ->
                            videoUrl = localUri
                            errorMsg = null
                        },
                        onBusyChanged = { busy -> isUploadingMedia = busy }
                    )
                }
                OutlinedTextField(
                    value = videoUrl,
                    onValueChange = {
                        videoUrl = it
                        errorMsg = null
                    },
                    label = { Text("Direct Video / MP3 URL (HTTPS)") },
                    placeholder = { Text("https://.../lecture.mp4 or .m3u8 or .mp3") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("teacher_live_media_url_input")
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = recordLive, onCheckedChange = { recordLive = it })
                Text("Record Live Class for Batch Replay", style = MaterialTheme.typography.bodyMedium)
            }
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Enrolled Batch Access Only • Only students enrolled in this batch can join Live Class & Chat.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }
            if (errorMsg != null) {
                Text(
                    text = errorMsg ?: "",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
            Button(
                enabled = assignedBatches.isNotEmpty() && !isUploadingMedia,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (useZoomMode) Color(0xFF2D8CFF) else CoralAlert
                ),
                onClick = {
                    val targetBatch = assignedBatches.firstOrNull { it.id == selectedBatchId }
                    val resolvedUrl = if (useZoomMode) {
                        val built = buildZoomMeetingUrl(zoomInput, zoomPasscode)
                        if (built == null) {
                            errorMsg = "Enter a valid 9–12 digit Zoom Meeting ID or https://zoom.us/j/... link."
                            return@Button
                        }
                        built
                    } else {
                        videoUrl.trim()
                    }
                    val urlError = validateInAppVideoUrl(resolvedUrl)
                    when {
                        targetBatch == null -> errorMsg = "Select an assigned batch."
                        title.trim().isEmpty() -> errorMsg = "Enter a live class topic."
                        urlError != null -> errorMsg = urlError
                        else -> {
                            errorMsg = null
                            onStartLive(
                                targetBatch,
                                title,
                                subject.ifBlank { teacher.subjectOrDept },
                                boardNote,
                                boardFormula,
                                false,
                                recordLive,
                                resolvedUrl
                            )
                            title = ""
                            boardNote = ""
                            boardFormula = ""
                            zoomInput = ""
                            zoomPasscode = ""
                            videoUrl = ""
                            uploadResetKey += 1
                        }
                    }
                },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("teacher_go_live_btn")
            ) {
                Icon(Icons.Filled.FiberManualRecord, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(if (useZoomMode) "Go Live on Zoom & Open Chat" else "Go Live Now & Open Chat")
            }
        }
    }
}

@Composable
private fun TeacherLiveSessionCard(
    session: LiveSessionEntity,
    sessionNotes: List<CloudLiveClassNote>,
    onOpenStudio: () -> Unit,
    onEndAndPublish: () -> Unit,
    onToggleRecorded: (Boolean) -> Unit,
    onPublishNote: (noteTitle: String, noteContent: String, keyTakeaways: String) -> Unit,
    onDeleteNote: (String) -> Unit,
    onUpdateVideoUrl: (String) -> Unit
) {
    val context = LocalContext.current
    val isLive = LiveSessionStatus.fromRaw(session.status) == LiveSessionStatus.LIVE
    val isZoomSession = remember(session.videoUrl) { isZoomMeetingUrl(session.videoUrl) }
    val isAudioSession = remember(session.videoUrl, context) { isAudioClassUrl(session.videoUrl, context) }
    var showNoteDialog by remember(session.id) { mutableStateOf(false) }
    var showUploadRecDialog by remember(session.id) { mutableStateOf(false) }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("teacher_live_card_${session.id}")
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
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = if (isLive) CoralAlert else if (session.recordingPublished) EmeraldSuccess else MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = when {
                                isLive -> "LIVE NOW"
                                session.recordingPublished -> "RECORDED AVAILABLE"
                                else -> "ENDED • RECORDING HIDDEN"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isLive || session.recordingPublished) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    if (isZoomSession || isAudioSession) {
                        Surface(
                            color = Color(0xFF2D8CFF),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = if (isZoomSession) "ZOOM LIVE" else "MP3 AUDIO",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
                Text(
                    text = session.batchTitle,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Text(
                text = session.title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onOpenStudio,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Text(if (isLive) "Live Studio & Polls" else "Open Classroom")
                }
                if (isLive) {
                    Button(
                        onClick = onEndAndPublish,
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldSuccess),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Text("End & Save Video")
                    }
                } else {
                    Button(
                        onClick = { onToggleRecorded(!session.recordingPublished) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (session.recordingPublished) CoralAlert else EmeraldSuccess
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Icon(Icons.Filled.PlayCircleFilled, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (session.recordingPublished) "Hide Video" else "Publish Video")
                    }
                }
            }

            if (!isLive) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { showUploadRecDialog = true },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("teacher_upload_rec_${session.id}")
                    ) {
                        Icon(Icons.Filled.CloudUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Upload Rec", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = { showNoteDialog = true },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("teacher_add_class_notes_${session.id}")
                    ) {
                        Icon(Icons.Filled.NoteAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Notes (${sessionNotes.size})", maxLines = 1)
                    }
                }
            } else {
                Text(
                    text = "Post-class notes & gallery recording upload unlock after you end this live class.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            sessionNotes.forEach { note ->
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = note.noteTitle,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = note.noteContent,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2
                            )
                        }
                        IconButton(
                            onClick = { onDeleteNote(note.id) },
                            modifier = Modifier.testTag("teacher_delete_note_${note.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Delete,
                                contentDescription = "Delete note",
                                tint = CoralAlert
                            )
                        }
                    }
                }
            }
        }
    }

    if (showNoteDialog && !isLive) {
        var noteTitle by remember(session.id) { mutableStateOf("${session.title} — Class Notes") }
        var noteContent by remember { mutableStateOf("") }
        var takeaways by remember { mutableStateOf(session.boardFormula) }
        var noteError by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { showNoteDialog = false },
            title = { Text("Share Post-Live Class Notes") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = noteTitle,
                        onValueChange = { noteTitle = it },
                        label = { Text("Note Title") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("teacher_note_title_input")
                    )
                    OutlinedTextField(
                        value = noteContent,
                        onValueChange = { noteContent = it },
                        label = { Text("Detailed Notes & Problem Steps") },
                        minLines = 3,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("teacher_note_content_input")
                    )
                    OutlinedTextField(
                        value = takeaways,
                        onValueChange = { takeaways = it },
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
                            noteContent.trim().isEmpty() -> noteError = "Enter class notes content."
                            else -> {
                                onPublishNote(noteTitle.trim(), noteContent.trim(), takeaways.trim())
                                showNoteDialog = false
                            }
                        }
                    },
                    modifier = Modifier.testTag("teacher_confirm_note_btn")
                ) {
                    Text("Publish Notes")
                }
            },
            dismissButton = {
                TextButton(onClick = { showNoteDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showUploadRecDialog && !isLive) {
        var uploadedRecUrl by remember(session.id, showUploadRecDialog) { mutableStateOf(session.videoUrl) }
        var isBusyUploading by remember { mutableStateOf(false) }
        var recError by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { if (!isBusyUploading) showUploadRecDialog = false },
            title = { Text("Upload Recording from Gallery") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Pick the recorded video or MP3 for \"${session.title}\" from your gallery. It uploads to cloud so students on all devices can watch it.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    GalleryCloudUploadSection(
                        batchId = session.batchId,
                        testTagPrefix = "session_rec",
                        onUploadedUrl = { url ->
                            uploadedRecUrl = url
                            recError = null
                        },
                        onUseLocalPreview = { localUri ->
                            uploadedRecUrl = localUri
                            recError = null
                        },
                        onBusyChanged = { busy -> isBusyUploading = busy }
                    )
                    OutlinedTextField(
                        value = uploadedRecUrl,
                        onValueChange = {
                            uploadedRecUrl = it
                            recError = null
                        },
                        label = { Text("Recording Video / MP3 URL") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (recError != null) {
                        Text(
                            text = recError ?: "",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = !isBusyUploading,
                    onClick = {
                        val err = validateInAppVideoUrl(uploadedRecUrl)
                        if (err != null) {
                            recError = err
                        } else {
                            onUpdateVideoUrl(uploadedRecUrl.trim())
                            showUploadRecDialog = false
                        }
                    },
                    modifier = Modifier.testTag("session_rec_save_btn")
                ) {
                    Text("Save Recording")
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !isBusyUploading,
                    onClick = { showUploadRecDialog = false }
                ) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun PublishLectureForm(
    teacher: TeamMemberEntity,
    assignedBatches: List<Batch>,
    assignedSubjectsByBatch: Map<String, String>,
    onPublish: (
        batchId: String,
        title: String,
        subject: String,
        instructor: String,
        durationMinutes: Int,
        isDemoFree: Boolean,
        summary: String,
        formula: String,
        videoUrl: String
    ) -> Unit
) {
    val context = LocalContext.current
    var selectedBatchId by remember(teacher.id, assignedBatches) {
        mutableStateOf(assignedBatches.firstOrNull()?.id ?: "")
    }
    var title by remember { mutableStateOf("") }
    var subject by remember(teacher.id, selectedBatchId) {
        mutableStateOf(assignedSubjectsByBatch[selectedBatchId] ?: teacher.subjectOrDept)
    }
    var instructor by remember(teacher.id) { mutableStateOf(teacher.name) }
    var durationStr by remember { mutableStateOf("45") }
    var summary by remember { mutableStateOf("") }
    var formula by remember { mutableStateOf("") }
    var videoUrl by remember { mutableStateOf("") }
    var isUploadingMedia by remember { mutableStateOf(false) }
    var uploadResetKey by remember { mutableIntStateOf(0) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Assigned Batches for ${teacher.name}",
                style = MaterialTheme.typography.titleSmall
            )
            if (assignedBatches.isEmpty()) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "No teaching batch assigned yet. Go to Admin -> Teacher Batches to allow ${teacher.name} to teach a batch.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
            } else {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(assignedBatches, key = { it.id }) { batch ->
                        FilterChip(
                            selected = selectedBatchId == batch.id,
                            onClick = {
                                selectedBatchId = batch.id
                                subject = assignedSubjectsByBatch[batch.id] ?: teacher.subjectOrDept
                            },
                            label = { Text(batch.title) },
                            modifier = Modifier.testTag("teacher_assigned_batch_${batch.id}")
                        )
                    }
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Lecture Title (e.g. Rotational Motion L1)") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("teacher_lecture_title_input")
            )

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = subject,
                    onValueChange = { subject = it },
                    label = { Text("Subject") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = durationStr,
                    onValueChange = { durationStr = it.filter { c -> c.isDigit() }.take(3) },
                    label = { Text("Minutes") },
                    singleLine = true,
                    modifier = Modifier.weight(0.6f)
                )
            }

            OutlinedTextField(
                value = instructor,
                onValueChange = { instructor = it },
                label = { Text("Faculty Name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = summary,
                onValueChange = { summary = it },
                label = { Text("Key Concept Notes") },
                minLines = 2,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = formula,
                onValueChange = { formula = it },
                label = { Text("Board Formula (e.g. τ = I · α)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            key(uploadResetKey) {
                GalleryCloudUploadSection(
                    batchId = selectedBatchId.ifBlank { "general" },
                    testTagPrefix = "teacher_lecture",
                    onUploadedUrl = { uploadedUrl ->
                        videoUrl = uploadedUrl
                        errorMsg = null
                    },
                    onUseLocalPreview = { localUri ->
                        videoUrl = localUri
                        errorMsg = null
                    },
                    onBusyChanged = { busy -> isUploadingMedia = busy }
                )
            }

            OutlinedTextField(
                value = videoUrl,
                onValueChange = {
                    videoUrl = it
                    errorMsg = null
                },
                label = { Text("Uploaded / Direct Media URL (Optional)") },
                placeholder = { Text("Auto-filled on upload, or paste .mp4 / .mp3 / zoom.us/j/...") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("teacher_lecture_video_url_input")
            )

            Surface(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Enrolled Batch Students Only • Uploaded cloud recordings & MP3s sync automatically so all batch students can watch inside the app (no YouTube).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }

            if (errorMsg != null) {
                Text(
                    text = errorMsg ?: "",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Button(
                enabled = assignedBatches.isNotEmpty() && !isUploadingMedia,
                onClick = {
                    val urlError = validateInAppVideoUrl(videoUrl)
                    when {
                        selectedBatchId.isBlank() -> errorMsg = "No assigned batch selected."
                        title.trim().isEmpty() -> errorMsg = "Enter a lecture title."
                        instructor.trim().isEmpty() -> errorMsg = "Enter faculty name."
                        urlError != null -> errorMsg = urlError
                        else -> {
                            errorMsg = null
                            onPublish(
                                selectedBatchId,
                                title,
                                subject.ifBlank { teacher.subjectOrDept },
                                instructor,
                                durationStr.toIntOrNull() ?: 45,
                                false,
                                summary.ifBlank { "Core concepts and problem solving session." },
                                formula.ifBlank { "Key derivations covered in class" },
                                videoUrl.trim()
                            )
                            title = ""
                            summary = ""
                            formula = ""
                            videoUrl = ""
                            uploadResetKey += 1
                        }
                    }
                },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("teacher_publish_lecture_btn")
            ) {
                Icon(Icons.Filled.AddCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Publish Lecture to Batch")
            }
        }
    }
}

@Composable
private fun TeacherDoubtCard(
    note: StudyNote,
    defaultTeacherName: String,
    onReply: (replyText: String, teacherName: String) -> Unit
) {
    var showReplyDialog by remember { mutableStateOf(false) }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = note.subject,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                Surface(
                    color = if (note.resolved) {
                        MaterialTheme.colorScheme.tertiaryContainer
                    } else {
                        MaterialTheme.colorScheme.secondaryContainer
                    },
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = if (note.resolved) "RESOLVED" else "NEEDS REPLY",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (note.resolved) {
                            MaterialTheme.colorScheme.onTertiaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        },
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Text(
                text = note.title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = note.content,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (note.teacherReply.isNotBlank()) {
                Surface(
                    color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.6f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text(
                            text = "Answer by ${note.answeredBy.ifBlank { "Faculty" }}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                        Text(
                            text = note.teacherReply,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                    }
                }
            }

            Button(
                onClick = { showReplyDialog = true },
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.align(Alignment.End)
            ) {
                Text(if (note.teacherReply.isBlank()) "Answer Doubt" else "Update Answer")
            }
        }
    }

    if (showReplyDialog) {
        var reply by remember(note.id) { mutableStateOf(note.teacherReply) }
        var teacher by remember(note.id, defaultTeacherName) {
            mutableStateOf(note.answeredBy.ifBlank { defaultTeacherName })
        }
        AlertDialog(
            onDismissRequest = { showReplyDialog = false },
            title = { Text("Reply to Student Doubt") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = teacher,
                        onValueChange = { teacher = it },
                        label = { Text("Faculty Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = reply,
                        onValueChange = { reply = it },
                        label = { Text("Solution / Explanation") },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (reply.trim().isNotEmpty()) {
                            onReply(reply, teacher)
                            showReplyDialog = false
                        }
                    }
                ) {
                    Text("Send & Resolve")
                }
            },
            dismissButton = {
                TextButton(onClick = { showReplyDialog = false }) { Text("Cancel") }
            }
        )
    }
}
