package com.example.ui.screens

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
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.HeadsetMic
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.CloudSupportTicket
import com.example.data.RoleGrant
import com.example.data.StudentCloudRecord
import com.example.data.SupportTicketStatus
import com.example.model.AccessRequestStatus
import com.example.model.Batch
import com.example.model.BatchAccessMode
import com.example.model.BatchAccessRequestEntity
import com.example.model.BatchEnrollment
import com.example.model.DraftTestQuestion
import com.example.model.ExamGoal
import com.example.model.MAX_BATCHES_PER_STUDENT
import com.example.model.Quiz
import com.example.model.StaffRole
import com.example.model.TeamMemberEntity
import com.example.model.UiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StatTile
import com.example.ui.components.courseCreatorSectionItems
import com.example.ui.components.studentDirectorySectionItems
import com.example.ui.components.supportInboxSectionItems
import com.example.ui.components.testCreatorSectionItems
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.IndigoPrimary

@Composable
fun StaffPanelScreen(
    batches: List<Batch>,
    quizzes: List<Quiz>,
    teamMembers: List<TeamMemberEntity>,
    cloudRoleGrants: List<RoleGrant> = emptyList(),
    scopedBatchId: String = "",
    enrollmentsState: UiState<List<BatchEnrollment>>,
    studentDirectoryState: UiState<List<StudentCloudRecord>>,
    accessPolicies: Map<String, BatchAccessMode>,
    accessRequests: List<BatchAccessRequestEntity>,
    onSetBatchAccessMode: (batchId: String, mode: BatchAccessMode) -> Unit,
    onApproveRequest: (BatchAccessRequestEntity) -> Unit,
    onRejectRequest: (BatchAccessRequestEntity) -> Unit,
    onGrantBatch: (Batch) -> Unit,
    onRevokeBatch: (batchId: String) -> Unit,
    onLaunchCourse: (
        title: String,
        subtitle: String,
        examGoal: ExamGoal,
        priceTag: String,
        originalPriceTag: String,
        subjectsCsv: String,
        facultyName: String,
        facultySubject: String,
        coverImageUri: String,
        isTrending: Boolean,
        tagLabel: String,
        batchManagerName: String,
        batchManagerEmail: String,
        createNewBatchManager: Boolean,
        createdByRole: String
    ) -> Unit,
    onToggleCourseTrending: (courseId: String, makeTrending: Boolean, roleLabel: String) -> Unit,
    onDeleteCourse: (courseId: String) -> Unit,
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
    supportTicketsState: UiState<List<CloudSupportTicket>>,
    onReplySupportTicket: (ticketId: String, replyText: String, roleLabel: String, status: SupportTicketStatus) -> Unit,
    modifier: Modifier = Modifier
) {
    var activeTab by remember { mutableIntStateOf(0) }
    var studentSearchQuery by remember { mutableStateOf("") }
    var supportFilter by remember { mutableStateOf<SupportTicketStatus?>(null) }
    val cloudStudentsCount = (studentDirectoryState as? UiState.Success)?.data?.size ?: 0
    val openTicketsCount = (supportTicketsState as? UiState.Success)?.data?.count {
        SupportTicketStatus.fromRaw(it.status) == SupportTicketStatus.OPEN
    } ?: 0
    val activeStaff = remember(teamMembers) {
        teamMembers.filter { StaffRole.fromRaw(it.role).hasStaffAccess }
    }
    val effectiveBatches = remember(batches, scopedBatchId) {
        if (scopedBatchId.isNotBlank()) batches.filter { it.id == scopedBatchId } else batches
    }
    val effectiveRequests = remember(accessRequests, scopedBatchId) {
        if (scopedBatchId.isNotBlank()) accessRequests.filter { it.batchId == scopedBatchId } else accessRequests
    }
    val effectiveQuizzes = remember(quizzes, scopedBatchId) {
        if (scopedBatchId.isNotBlank()) {
            quizzes.filter { it.targetBatchId == scopedBatchId || it.isUniversal }
        } else {
            quizzes
        }
    }
    val enrollments = (enrollmentsState as? UiState.Success)?.data.orEmpty()
    val enrolledIds = enrollments.map { it.batchId }.toSet()
    val pendingCount = effectiveRequests.count {
        AccessRequestStatus.fromRaw(it.status) == AccessRequestStatus.PENDING
    }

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
                        text = "Staff & Operations Panel",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Manage batch access permissions, 2-batch student cap, and launch batches",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Surface(
                        color = if (activeStaff.isNotEmpty()) {
                            MaterialTheme.colorScheme.secondaryContainer
                        } else {
                            MaterialTheme.colorScheme.errorContainer
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp)
                    ) {
                        val bannerText = when {
                            scopedBatchId.isNotBlank() -> {
                                val scopedTitle = effectiveBatches.firstOrNull()?.title ?: scopedBatchId
                                "Batch-Scoped Staff • Assigned strictly to batch: $scopedTitle"
                            }
                            activeStaff.isNotEmpty() ->
                                "Active Staff (Admin Assigned): ${activeStaff.joinToString { it.name }}"
                            else ->
                                "No active Staff role assigned. Grant Staff role in Admin Panel."
                        }
                        Text(
                            text = bannerText,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (activeStaff.isNotEmpty()) {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            } else {
                                MaterialTheme.colorScheme.onErrorContainer
                            },
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StatTile(
                        icon = Icons.Filled.People,
                        label = "Student Batches",
                        value = "${enrollments.size}/$MAX_BATCHES_PER_STUDENT",
                        accentColor = IndigoPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    StatTile(
                        icon = Icons.Filled.VerifiedUser,
                        label = "Requests",
                        value = "$pendingCount",
                        accentColor = AmberAccent,
                        modifier = Modifier.weight(1f)
                    )
                    StatTile(
                        icon = Icons.Filled.AdminPanelSettings,
                        label = if (scopedBatchId.isNotBlank()) "My Batch" else "Total Batches",
                        value = "${effectiveBatches.size}",
                        accentColor = EmeraldSuccess,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            item {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    item {
                        FilterChip(
                            selected = activeTab == 5,
                            onClick = { activeTab = 5 },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Filled.HeadsetMic,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = { Text("Support Chat ($openTicketsCount)") },
                            modifier = Modifier.testTag("staff_quick_support_chip")
                        )
                    }
                    item {
                        FilterChip(
                            selected = activeTab == 3,
                            onClick = { activeTab = 3 },
                            label = { Text("Tests & Universal") },
                            modifier = Modifier.testTag("staff_quick_tests_chip")
                        )
                    }
                    item {
                        FilterChip(
                            selected = activeTab == 2,
                            onClick = { activeTab = 2 },
                            label = { Text("Courses") },
                            modifier = Modifier.testTag("staff_quick_courses_chip")
                        )
                    }
                    item {
                        FilterChip(
                            selected = activeTab == 4,
                            onClick = { activeTab = 4 },
                            label = { Text("Students ($cloudStudentsCount)") },
                            modifier = Modifier.testTag("staff_quick_students_chip")
                        )
                    }
                }
            }

            item {
                ScrollableTabRow(
                    selectedTabIndex = activeTab,
                    edgePadding = 0.dp
                ) {
                    Tab(
                        selected = activeTab == 0,
                        onClick = { activeTab = 0 },
                        text = { Text("Access", maxLines = 1) },
                        modifier = Modifier.testTag("staff_tab_access")
                    )
                    Tab(
                        selected = activeTab == 1,
                        onClick = { activeTab = 1 },
                        text = { Text("Requests ($pendingCount)", maxLines = 1) },
                        modifier = Modifier.testTag("staff_tab_requests")
                    )
                    Tab(
                        selected = activeTab == 2,
                        onClick = { activeTab = 2 },
                        text = { Text("Courses", maxLines = 1) },
                        modifier = Modifier.testTag("staff_tab_new_batch")
                    )
                    Tab(
                        selected = activeTab == 3,
                        onClick = { activeTab = 3 },
                        text = { Text("Tests", maxLines = 1) },
                        modifier = Modifier.testTag("staff_tab_tests")
                    )
                    Tab(
                        selected = activeTab == 4,
                        onClick = { activeTab = 4 },
                        text = { Text("Students ($cloudStudentsCount)", maxLines = 1) },
                        modifier = Modifier.testTag("staff_tab_students")
                    )
                    Tab(
                        selected = activeTab == 5,
                        onClick = { activeTab = 5 },
                        text = { Text("Support ($openTicketsCount)", maxLines = 1) },
                        modifier = Modifier.testTag("staff_tab_support")
                    )
                }
            }

            when (activeTab) {
                0 -> {
                    item {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Policy Active: Each student can hold up to $MAX_BATCHES_PER_STUDENT active batches (${enrollments.size}/$MAX_BATCHES_PER_STUDENT currently active). Control batch visibility or grant/revoke student access below.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }

                    items(effectiveBatches, key = { it.id }) { batch ->
                        val mode = accessPolicies[batch.id] ?: BatchAccessMode.OPEN
                        val isEnrolled = enrolledIds.contains(batch.id)
                        StaffBatchAccessCard(
                            batch = batch,
                            mode = mode,
                            isStudentEnrolled = isEnrolled,
                            onChangeMode = { newMode -> onSetBatchAccessMode(batch.id, newMode) },
                            onGrant = { onGrantBatch(batch) },
                            onRevoke = { onRevokeBatch(batch.id) }
                        )
                    }
                }

                1 -> {
                    if (effectiveRequests.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Filled.VerifiedUser,
                                title = "No batch access requests",
                                subtitle = "Set any batch to 'Approval Needed' in Batch Access; student requests will appear here."
                            )
                        }
                    } else {
                        items(effectiveRequests, key = { it.id }) { req ->
                            AccessRequestCard(
                                request = req,
                                onApprove = { onApproveRequest(req) },
                                onReject = { onRejectRequest(req) }
                            )
                        }
                    }
                }

                2 -> {
                    if (scopedBatchId.isNotBlank()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Filled.AdminPanelSettings,
                                title = "Assigned to ${effectiveBatches.firstOrNull()?.title ?: "your batch"}",
                                subtitle = "As a Batch Manager-hired Staff member, you manage access, tests, and support for your assigned batch. Only Master Admin can create a brand new batch with a new Batch Manager."
                            )
                        }
                    } else {
                        courseCreatorSectionItems(
                            roleLabel = "Staff",
                            roleTag = "staff",
                            existingCourses = batches,
                            teamMembers = teamMembers,
                            cloudRoleGrants = cloudRoleGrants,
                            canCreateBatchManagerInline = false,
                            onPublishCourse = onLaunchCourse,
                            onToggleTrending = onToggleCourseTrending,
                            onDeleteCourse = onDeleteCourse
                        )
                    }
                }

                3 -> {
                    testCreatorSectionItems(
                        roleLabel = "Staff",
                        roleTag = "staff",
                        defaultSubject = "Physics",
                        allowUniversalToggle = scopedBatchId.isBlank(),
                        batches = effectiveBatches,
                        existingQuizzes = effectiveQuizzes,
                        onPublishTest = onPublishTest,
                        onDeleteTest = onDeleteTest
                    )
                }

                4 -> {
                    studentDirectorySectionItems(
                        roleTag = "staff",
                        studentDirectoryState = studentDirectoryState,
                        searchQuery = studentSearchQuery,
                        onSearchQueryChange = { studentSearchQuery = it }
                    )
                }

                else -> {
                    supportInboxSectionItems(
                        roleLabel = "Staff",
                        roleTag = "staff",
                        ticketsState = supportTicketsState,
                        selectedFilter = supportFilter,
                        onSelectFilter = { supportFilter = it },
                        onReplyTicket = onReplySupportTicket
                    )
                }
            }
        }
    }
}

@Composable
private fun StaffBatchAccessCard(
    batch: Batch,
    mode: BatchAccessMode,
    isStudentEnrolled: Boolean,
    onChangeMode: (BatchAccessMode) -> Unit,
    onGrant: () -> Unit,
    onRevoke: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("staff_batch_card_${batch.id}")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = batch.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${batch.examGoal.label} • ${batch.priceTag}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    color = when (mode) {
                        BatchAccessMode.OPEN -> MaterialTheme.colorScheme.tertiaryContainer
                        BatchAccessMode.APPROVAL_REQUIRED -> MaterialTheme.colorScheme.secondaryContainer
                        BatchAccessMode.LOCKED -> MaterialTheme.colorScheme.errorContainer
                    },
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Icon(
                            imageVector = if (mode == BatchAccessMode.LOCKED) Icons.Filled.Lock else Icons.Filled.LockOpen,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = mode.label,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(BatchAccessMode.entries) { m ->
                    FilterChip(
                        selected = mode == m,
                        onClick = { onChangeMode(m) },
                        label = { Text(m.label) },
                        modifier = Modifier.testTag("staff_mode_${batch.id}_${m.name}")
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isStudentEnrolled) "Student Status: Enrolled" else "Student Status: Not Enrolled",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isStudentEnrolled) EmeraldSuccess else MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (isStudentEnrolled) {
                    OutlinedButton(
                        onClick = onRevoke,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = CoralAlert),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.testTag("staff_revoke_${batch.id}")
                    ) {
                        Text("Revoke Access")
                    }
                } else {
                    Button(
                        onClick = onGrant,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.testTag("staff_grant_${batch.id}")
                    ) {
                        Text("Grant Access")
                    }
                }
            }
        }
    }
}

@Composable
private fun AccessRequestCard(
    request: BatchAccessRequestEntity,
    onApprove: () -> Unit,
    onReject: () -> Unit
) {
    val status = AccessRequestStatus.fromRaw(request.status)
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
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = request.batchTitle,
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        text = "Student: ${request.studentName}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    color = when (status) {
                        AccessRequestStatus.APPROVED -> MaterialTheme.colorScheme.tertiaryContainer
                        AccessRequestStatus.REJECTED -> MaterialTheme.colorScheme.errorContainer
                        AccessRequestStatus.PENDING -> MaterialTheme.colorScheme.secondaryContainer
                    },
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = status.label.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            if (status == AccessRequestStatus.PENDING) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onReject,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = CoralAlert),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Reject")
                    }
                    Button(
                        onClick = onApprove,
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldSuccess),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Approve")
                    }
                }
            }
        }
    }
}
