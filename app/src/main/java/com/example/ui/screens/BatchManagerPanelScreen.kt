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
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.RemoveCircle
import androidx.compose.material.icons.filled.SupervisedUserCircle
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.BatchNotificationCategory
import com.example.data.CloudBatchNotification
import com.example.data.CloudBatchStudentRestriction
import com.example.data.CloudBatchTeamAssignment
import com.example.data.RoleGrant
import com.example.data.StudentCloudRecord
import com.example.data.isValidAuthorizedEmail
import com.example.model.AccessRequestStatus
import com.example.model.Batch
import com.example.model.BatchAccessMode
import com.example.model.BatchAccessRequestEntity
import com.example.model.StaffRole
import com.example.model.TeamMemberEntity
import com.example.model.UiState
import com.example.model.decodeBatchRollEntry
import com.example.model.encodeBatchRollEntry
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StatTile
import com.example.ui.components.studentDirectorySectionItems
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.IndigoPrimary
import com.example.ui.theme.JetBrainsMono
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val MANAGER_HIREABLE_ROLES = listOf(
    StaffRole.TEACHER,
    StaffRole.STAFF,
    StaffRole.TEACHER_AND_STAFF,
    StaffRole.STUDENT_DATA_VIEWER
)

@Composable
fun BatchManagerPanelScreen(
    batches: List<Batch>,
    lockedBatchId: String?,
    lockedManagerGrant: RoleGrant?,
    teamMembers: List<TeamMemberEntity>,
    hiredGrants: List<RoleGrant>,
    batchTeamAssignments: List<CloudBatchTeamAssignment>,
    sentNotifications: List<CloudBatchNotification>,
    accessPolicies: Map<String, BatchAccessMode>,
    accessRequests: List<BatchAccessRequestEntity>,
    batchScopedStudentsState: UiState<List<StudentCloudRecord>>,
    isMasterAdminPreview: Boolean,
    onHireOrUpdateMember: (
        batchId: String,
        batchTitle: String,
        name: String,
        email: String,
        subjectOrDept: String,
        role: StaffRole
    ) -> Unit,
    onRemoveMember: (batchId: String, email: String, memberId: String) -> Unit,
    onSendNotification: (
        batchId: String,
        batchTitle: String,
        title: String,
        message: String,
        category: BatchNotificationCategory
    ) -> Unit,
    onDeleteNotification: (notificationId: String) -> Unit,
    onSetBatchAccessMode: (batchId: String, mode: BatchAccessMode) -> Unit,
    onApproveRequest: (BatchAccessRequestEntity) -> Unit,
    onRejectRequest: (BatchAccessRequestEntity) -> Unit,
    batchRestrictions: List<CloudBatchStudentRestriction> = emptyList(),
    batchDeletedStudentIds: Set<String> = emptySet(),
    onBlockApprovedStudent: (batchId: String, studentUid: String, studentName: String) -> Unit = { _, _, _ -> },
    onUnblockStudent: (batchId: String, studentUid: String, studentName: String) -> Unit = { _, _, _ -> },
    onDeleteStudentFromBatch: (
        batchId: String,
        batchTitle: String,
        studentUid: String,
        studentName: String,
        studentEmail: String,
        reason: String
    ) -> Unit = { _, _, _, _, _, _ -> },
    modifier: Modifier = Modifier
) {
    var activeTab by remember { mutableIntStateOf(0) }
    var showHireDialog by remember { mutableStateOf(false) }
    var deleteStudentTarget by remember { mutableStateOf<StudentCloudRecord?>(null) }

    val availableBatches = remember(batches, lockedBatchId, isMasterAdminPreview) {
        if (!lockedBatchId.isNullOrBlank()) {
            batches.filter { it.id == lockedBatchId }
        } else if (isMasterAdminPreview) {
            batches
        } else {
            emptyList()
        }
    }

    var selectedBatchId by remember(lockedBatchId, availableBatches) {
        mutableStateOf(
            lockedBatchId?.takeIf { it.isNotBlank() }
                ?: availableBatches.firstOrNull()?.id.orEmpty()
        )
    }
    LaunchedEffect(availableBatches, lockedBatchId) {
        if (!lockedBatchId.isNullOrBlank()) {
            selectedBatchId = lockedBatchId
        } else if (availableBatches.none { it.id == selectedBatchId }) {
            selectedBatchId = availableBatches.firstOrNull()?.id.orEmpty()
        }
    }

    val activeBatch = availableBatches.firstOrNull { it.id == selectedBatchId }
    val resolvedBatchTitle = activeBatch?.title
        ?: lockedManagerGrant?.managedBatchTitle?.takeIf { it.isNotBlank() }
        ?: "Assigned Batch"
    val effectiveBatchId = activeBatch?.id ?: lockedBatchId.orEmpty()

    // Strictly scoped employees & notifications for THIS 1 batch only
    val scopedEmployees = remember(effectiveBatchId, batchTeamAssignments, hiredGrants, teamMembers) {
        if (effectiveBatchId.isBlank()) {
            emptyList()
        } else {
            val fromAssignments = batchTeamAssignments
                .filter { it.batchId == effectiveBatchId }
                .map { assign ->
                    ScopedBatchMemberRow(
                        memberId = assign.memberId.ifBlank { "bm_m_${assign.memberEmail.hashCode()}" },
                        name = assign.memberName,
                        email = assign.memberEmail.trim().lowercase(),
                        subjectOrDept = assign.assignedSubject,
                        role = StaffRole.fromRaw(assign.memberRole)
                    )
                }
            val byEmail = fromAssignments.associateBy { it.email }.toMutableMap()
            hiredGrants
                .filter { it.managedBatchId == effectiveBatchId && !StaffRole.fromRaw(it.role).isBatchManager }
                .forEach { grant ->
                    val emailLower = grant.email.trim().lowercase()
                    if (!byEmail.containsKey(emailLower)) {
                        byEmail[emailLower] = ScopedBatchMemberRow(
                            memberId = grant.id,
                            name = grant.name,
                            email = emailLower,
                            subjectOrDept = grant.subjectOrDept,
                            role = StaffRole.fromRaw(grant.role)
                        )
                    }
                }
            teamMembers
                .filter { it.managedBatchId == effectiveBatchId && !StaffRole.fromRaw(it.role).isBatchManager }
                .forEach { local ->
                    val emailLower = local.handle.trim().lowercase()
                    if (!byEmail.containsKey(emailLower)) {
                        byEmail[emailLower] = ScopedBatchMemberRow(
                            memberId = local.id,
                            name = local.name,
                            email = emailLower,
                            subjectOrDept = local.subjectOrDept,
                            role = StaffRole.fromRaw(local.role)
                        )
                    }
                }
            byEmail.values.filter { it.role != StaffRole.INACTIVE }.sortedBy { it.name }
        }
    }

    val scopedNotifications = remember(effectiveBatchId, sentNotifications) {
        if (effectiveBatchId.isBlank()) emptyList()
        else sentNotifications.filter { it.batchId == effectiveBatchId }
    }

    val scopedRequests = remember(effectiveBatchId, accessRequests) {
        if (effectiveBatchId.isBlank()) emptyList()
        else accessRequests.filter { it.batchId == effectiveBatchId }
    }
    val pendingCount = scopedRequests.count {
        AccessRequestStatus.fromRaw(it.status) == AccessRequestStatus.PENDING
    }

    var studentSearchQuery by remember(effectiveBatchId) { mutableStateOf("") }
    val scopedRestrictions = remember(batchRestrictions, effectiveBatchId) {
        if (effectiveBatchId.isBlank()) emptyList()
        else batchRestrictions.filter { it.batchId == effectiveBatchId }
    }
    val restrictionsByUid = remember(scopedRestrictions) {
        scopedRestrictions.associateBy { it.studentUid }
    }
    val scopedStudentsState = remember(
        batchScopedStudentsState,
        scopedRestrictions,
        batchDeletedStudentIds,
        effectiveBatchId,
        resolvedBatchTitle,
        isMasterAdminPreview
    ) {
        if (effectiveBatchId.isBlank()) {
            UiState.Success(emptyList())
        } else {
            val baseList = if (isMasterAdminPreview && batchScopedStudentsState is UiState.Success) {
                batchScopedStudentsState.data.filter { student ->
                    val sUid = student.userId.ifBlank { student.id }
                    !batchDeletedStudentIds.contains("${effectiveBatchId}__${sUid}") &&
                        (student.enrolledBatchIds.contains(effectiveBatchId) ||
                            student.batchRollNumbers.any { raw ->
                                decodeBatchRollEntry(raw)?.batchId == effectiveBatchId
                            })
                }
            } else {
                (batchScopedStudentsState as? UiState.Success)?.data
            }
            if (baseList != null) {
                val existingUids = baseList.map { it.userId.ifBlank { it.id } }.toSet()
                val blockedMissingRecords = scopedRestrictions
                    .filter { it.studentUid !in existingUids && (it.blocked || it.adminApprovedRemoval) }
                    .map { r ->
                        val rollEntry = if (r.rollNumber.isNotBlank()) {
                            listOf(encodeBatchRollEntry(r.batchId, r.batchTitle.ifBlank { resolvedBatchTitle }, r.rollNumber))
                        } else emptyList()
                        StudentCloudRecord(
                            id = "${r.batchId}__${r.studentUid}",
                            userId = r.studentUid,
                            email = r.studentEmail,
                            displayName = r.studentName,
                            enrolledBatches = if (r.blocked) emptyList() else listOf(r.batchTitle.ifBlank { resolvedBatchTitle }),
                            enrolledBatchIds = if (r.blocked) emptyList() else listOf(r.batchId),
                            batchRollNumbers = rollEntry,
                            enrolledBatchCount = if (r.blocked) 0 else 1
                        )
                    }
                UiState.Success(baseList + blockedMissingRecords)
            } else {
                batchScopedStudentsState
            }
        }
    }
    val scopedStudentCount = (scopedStudentsState as? UiState.Success)?.data?.size ?: 0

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
                        text = "Batch Manager Panel",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "1 Batch Manager = 1 Batch • Send batch alerts and manage Teachers & Staff strictly for your batch",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (effectiveBatchId.isBlank()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Filled.Lock,
                        title = "No batch assigned to your account",
                        subtitle = "Ask Master Admin to assign 1 batch to your Batch Manager email before adding Teachers/Staff or sending notifications."
                    )
                }
            } else {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.SupervisedUserCircle,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Text(
                                    text = if (isMasterAdminPreview) {
                                        "Master Admin View • Batch: $resolvedBatchTitle"
                                    } else {
                                        "${lockedManagerGrant?.name ?: "Batch Manager"} • Assigned Batch (1:1)"
                                    },
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                            Text(
                                text = "Managing: $resolvedBatchTitle",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            val managerLabel = activeBatch?.batchManagerName?.ifBlank { null }
                                ?: lockedManagerGrant?.name
                            if (!managerLabel.isNullOrBlank()) {
                                Text(
                                    text = "Batch Manager: $managerLabel",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                                )
                            }
                        }
                    }
                }

                if (isMasterAdminPreview && availableBatches.size > 1) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Select Batch to Manage",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(availableBatches, key = { it.id }) { batch ->
                                    FilterChip(
                                        selected = batch.id == effectiveBatchId,
                                        onClick = { selectedBatchId = batch.id },
                                        label = { Text(batch.title) }
                                    )
                                }
                            }
                        }
                    }
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        StatTile(
                            icon = Icons.Filled.Groups,
                            label = "Batch Team",
                            value = "${scopedEmployees.size}",
                            accentColor = IndigoPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        StatTile(
                            icon = Icons.Filled.NotificationsActive,
                            label = "Sent Alerts",
                            value = "${scopedNotifications.size}",
                            accentColor = EmeraldSuccess,
                            modifier = Modifier.weight(1f)
                        )
                        StatTile(
                            icon = Icons.Filled.Badge,
                            label = "Requests",
                            value = "$pendingCount",
                            accentColor = AmberAccent,
                            modifier = Modifier.weight(1f)
                        )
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
                            text = { Text("Notify Batch", maxLines = 1) },
                            modifier = Modifier.testTag("bm_tab_notify")
                        )
                        Tab(
                            selected = activeTab == 1,
                            onClick = { activeTab = 1 },
                            text = { Text("Team (${scopedEmployees.size})", maxLines = 1) },
                            modifier = Modifier.testTag("bm_tab_team")
                        )
                        Tab(
                            selected = activeTab == 2,
                            onClick = { activeTab = 2 },
                            text = { Text("Students ($scopedStudentCount)", maxLines = 1) },
                            modifier = Modifier.testTag("bm_tab_students")
                        )
                        Tab(
                            selected = activeTab == 3,
                            onClick = { activeTab = 3 },
                            text = { Text("Access ($pendingCount)", maxLines = 1) },
                            modifier = Modifier.testTag("bm_tab_access")
                        )
                    }
                }

                when (activeTab) {
                    0 -> {
                        item {
                            BatchNotificationComposerCard(
                                batchId = effectiveBatchId,
                                batchTitle = resolvedBatchTitle,
                                onSend = { title, message, category ->
                                    onSendNotification(
                                        effectiveBatchId,
                                        resolvedBatchTitle,
                                        title,
                                        message,
                                        category
                                    )
                                }
                            )
                        }

                        item {
                            Text(
                                text = "Sent Notifications for $resolvedBatchTitle (${scopedNotifications.size})",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                        }

                        if (scopedNotifications.isEmpty()) {
                            item {
                                EmptyStateCard(
                                    icon = Icons.Filled.Campaign,
                                    title = "No notifications sent to this batch yet",
                                    subtitle = "Compose an alert above. Only students enrolled in $resolvedBatchTitle will receive it."
                                )
                            }
                        } else {
                            items(scopedNotifications, key = { it.id }) { notif ->
                                SentBatchNotificationCard(
                                    notification = notif,
                                    onDelete = { onDeleteNotification(notif.id) }
                                )
                            }
                        }
                    }

                    1 -> {
                        item {
                            Surface(
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "Batch Isolation Active: Teachers & Staff added here work ONLY in $resolvedBatchTitle and cannot access any other batch.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }

                        item {
                            Button(
                                onClick = { showHireDialog = true },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("bm_add_team_btn")
                            ) {
                                Icon(Icons.Filled.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Add Teacher / Staff to $resolvedBatchTitle")
                            }
                        }

                        if (scopedEmployees.isEmpty()) {
                            item {
                                EmptyStateCard(
                                    icon = Icons.Filled.Groups,
                                    title = "No Teachers or Staff in $resolvedBatchTitle yet",
                                    subtitle = "Tap above to appoint Teachers and Staff exclusively for $resolvedBatchTitle."
                                )
                            }
                        } else {
                            items(scopedEmployees, key = { it.email }) { member ->
                                ScopedBatchEmployeeCard(
                                    member = member,
                                    batchTitle = resolvedBatchTitle,
                                    onChangeRole = { newRole ->
                                        onHireOrUpdateMember(
                                            effectiveBatchId,
                                            resolvedBatchTitle,
                                            member.name,
                                            member.email,
                                            member.subjectOrDept,
                                            newRole
                                        )
                                    },
                                    onRemove = {
                                        onRemoveMember(effectiveBatchId, member.email, member.memberId)
                                    }
                                )
                            }
                        }
                    }

                    2 -> {
                        item {
                            Surface(
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "Batch Student Directory for $resolvedBatchTitle: Search by Roll No., name, or email. You can directly delete any student's ID in $resolvedBatchTitle, or manage blocked students.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }

                        studentDirectorySectionItems(
                            roleTag = "bm",
                            studentDirectoryState = scopedStudentsState,
                            searchQuery = studentSearchQuery,
                            onSearchQueryChange = { studentSearchQuery = it },
                            batchRestrictionContent = { student ->
                                val uid = student.userId.ifBlank { student.id }
                                val restriction = restrictionsByUid[uid]
                                val studentName = student.displayName.ifBlank { "Student" }
                                val resolvedRolls = com.example.ui.components.resolveDisplayRollsForStudent(student)
                                val batchRollNo = resolvedRolls.firstOrNull {
                                    it.batchId == effectiveBatchId ||
                                        it.batchTitle.equals(resolvedBatchTitle, ignoreCase = true)
                                }?.rollNumber ?: resolvedRolls.firstOrNull()?.rollNumber.orEmpty()
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (batchRollNo.isNotBlank()) {
                                        Surface(
                                            color = IndigoPrimary.copy(alpha = 0.10f),
                                            shape = RoundedCornerShape(8.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text(
                                                text = "Batch Roll No: $batchRollNo",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontFamily = JetBrainsMono,
                                                fontWeight = FontWeight.Bold,
                                                color = IndigoPrimary,
                                                modifier = Modifier
                                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                                                    .testTag("bm_student_roll_badge_${uid}")
                                            )
                                        }
                                    }
                                    when {
                                        restriction?.blocked == true -> {
                                            Surface(
                                                color = CoralAlert.copy(alpha = 0.10f),
                                                shape = RoundedCornerShape(12.dp),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Column(
                                                    modifier = Modifier.padding(10.dp),
                                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Filled.Block,
                                                            contentDescription = null,
                                                            tint = CoralAlert,
                                                            modifier = Modifier.size(16.dp)
                                                        )
                                                        Text(
                                                            text = "BLOCKED (${restriction.blockedByRole}) — Live Classes Locked",
                                                            style = MaterialTheme.typography.labelMedium,
                                                            fontWeight = FontWeight.Bold,
                                                            color = CoralAlert
                                                        )
                                                    }
                                                    if (restriction.adminDirectiveNote.isNotBlank()) {
                                                        Text(
                                                            text = "Note: ${restriction.adminDirectiveNote}",
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                    }
                                                    Button(
                                                        onClick = { onUnblockStudent(effectiveBatchId, uid, studentName) },
                                                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldSuccess),
                                                        shape = RoundedCornerShape(10.dp),
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .height(48.dp)
                                                            .testTag("bm_unblock_${uid}")
                                                    ) {
                                                        Icon(Icons.Filled.LockOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                                                        Spacer(modifier = Modifier.width(6.dp))
                                                        Text("Unblock Student & Restore Access")
                                                    }
                                                }
                                            }
                                        }

                                        restriction?.adminApprovedRemoval == true -> {
                                            Surface(
                                                color = AmberAccent.copy(alpha = 0.14f),
                                                shape = RoundedCornerShape(12.dp),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Column(
                                                    modifier = Modifier.padding(10.dp),
                                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    Text(
                                                        text = "MASTER ADMIN APPROVED REMOVAL",
                                                        style = MaterialTheme.typography.labelMedium,
                                                        fontWeight = FontWeight.Bold,
                                                        color = AmberAccent
                                                    )
                                                    if (restriction.adminDirectiveNote.isNotBlank()) {
                                                        Text(
                                                            text = "Admin Note: ${restriction.adminDirectiveNote}",
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = MaterialTheme.colorScheme.onSurface
                                                        )
                                                    }
                                                    Button(
                                                        onClick = { onBlockApprovedStudent(effectiveBatchId, uid, studentName) },
                                                        colors = ButtonDefaults.buttonColors(containerColor = CoralAlert),
                                                        shape = RoundedCornerShape(10.dp),
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .height(48.dp)
                                                            .testTag("bm_remove_block_${uid}")
                                                    ) {
                                                        Icon(Icons.Filled.RemoveCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                                        Spacer(modifier = Modifier.width(6.dp))
                                                        Text("Remove & Block Student")
                                                    }
                                                }
                                            }
                                        }

                                        else -> {
                                            Text(
                                                text = "Active in $resolvedBatchTitle",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = EmeraldSuccess,
                                                fontWeight = FontWeight.Medium
                                            )
                                        }
                                    }

                                    OutlinedButton(
                                        onClick = { deleteStudentTarget = student },
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = CoralAlert),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                            .testTag("bm_delete_student_${uid}")
                                    ) {
                                        Icon(Icons.Outlined.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Delete Student ID from Batch")
                                    }
                                }
                            }
                        )
                    }

                    else -> {
                        val mode = accessPolicies[effectiveBatchId] ?: BatchAccessMode.OPEN
                        item {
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
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = resolvedBatchTitle,
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = "Control enrollment mode for your batch",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Icon(
                                            imageVector = if (mode == BatchAccessMode.LOCKED) Icons.Filled.Lock else Icons.Filled.LockOpen,
                                            contentDescription = null,
                                            tint = if (mode == BatchAccessMode.LOCKED) CoralAlert else EmeraldSuccess
                                        )
                                    }
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        items(BatchAccessMode.entries) { m ->
                                            FilterChip(
                                                selected = mode == m,
                                                onClick = { onSetBatchAccessMode(effectiveBatchId, m) },
                                                label = { Text(m.label) }
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (scopedRequests.isEmpty()) {
                            item {
                                EmptyStateCard(
                                    icon = Icons.Filled.Check,
                                    title = "No student approval requests for $resolvedBatchTitle",
                                    subtitle = "Set mode to 'Approval Needed' if students must request permission before joining."
                                )
                            }
                        } else {
                            items(scopedRequests, key = { it.id }) { req ->
                                val status = AccessRequestStatus.fromRaw(req.status)
                                Card(
                                    shape = RoundedCornerShape(16.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = "Student: ${req.studentName}",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "Status: ${status.label}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        if (status == AccessRequestStatus.PENDING) {
                                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                                OutlinedButton(
                                                    onClick = { onRejectRequest(req) },
                                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = CoralAlert),
                                                    modifier = Modifier.weight(1f)
                                                ) {
                                                    Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Text("Reject")
                                                }
                                                Button(
                                                    onClick = { onApproveRequest(req) },
                                                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldSuccess),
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
                        }
                    }
                }
            }
        }
    }

    if (showHireDialog && effectiveBatchId.isNotBlank()) {
        BatchManagerHireMemberDialog(
            batchTitle = resolvedBatchTitle,
            onDismiss = { showHireDialog = false },
            onConfirm = { name, email, subjectOrDept, role ->
                onHireOrUpdateMember(
                    effectiveBatchId,
                    resolvedBatchTitle,
                    name,
                    email,
                    subjectOrDept,
                    role
                )
                showHireDialog = false
            }
        )
    }

    val targetForDeletion = deleteStudentTarget
    if (targetForDeletion != null && effectiveBatchId.isNotBlank()) {
        val targetUid = targetForDeletion.userId.ifBlank { targetForDeletion.id }
        val targetName = targetForDeletion.displayName.ifBlank { "Student" }
        val targetRolls = com.example.ui.components.resolveDisplayRollsForStudent(targetForDeletion)
        val targetRoll = targetRolls.firstOrNull {
            it.batchId == effectiveBatchId || it.batchTitle.equals(resolvedBatchTitle, ignoreCase = true)
        }?.rollNumber ?: targetRolls.firstOrNull()?.rollNumber.orEmpty()
        var reasonText by remember(targetForDeletion, effectiveBatchId) {
            mutableStateOf("Removed from $resolvedBatchTitle by Batch Manager")
        }
        AlertDialog(
            onDismissRequest = { deleteStudentTarget = null },
            title = { Text("Delete Student ID from $resolvedBatchTitle?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    val rollSuffix = if (targetRoll.isNotBlank()) " • Roll No: $targetRoll" else ""
                    Text(
                        text = "This deletes $targetName$rollSuffix (${targetForDeletion.email.ifBlank { targetUid }}) from $resolvedBatchTitle and cancels their enrollment in this batch only. Other batches remain unaffected.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = reasonText,
                        onValueChange = { reasonText = it },
                        label = { Text("Reason (shown to student)") },
                        singleLine = false,
                        minLines = 2,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("bm_delete_student_reason_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteStudentFromBatch(
                            effectiveBatchId,
                            resolvedBatchTitle,
                            targetUid,
                            targetName,
                            targetForDeletion.email,
                            reasonText
                        )
                        deleteStudentTarget = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CoralAlert),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("bm_confirm_delete_student_btn")
                ) {
                    Text("Delete from Batch")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { deleteStudentTarget = null },
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("bm_cancel_delete_student_btn")
                ) {
                    Text("Cancel")
                }
            }
        )
    }
}

private data class ScopedBatchMemberRow(
    val memberId: String,
    val name: String,
    val email: String,
    val subjectOrDept: String,
    val role: StaffRole
)

@Composable
private fun BatchNotificationComposerCard(
    batchId: String,
    batchTitle: String,
    onSend: (title: String, message: String, category: BatchNotificationCategory) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(BatchNotificationCategory.CLASS_UPDATE) }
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
                text = "Send Batch Notification",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )

            Surface(
                color = IndigoPrimary.copy(alpha = 0.12f),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.NotificationsActive,
                        contentDescription = null,
                        tint = IndigoPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Target Batch: $batchTitle (Visible ONLY to enrolled students)",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = IndigoPrimary
                    )
                }
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(BatchNotificationCategory.entries) { cat ->
                    FilterChip(
                        selected = category == cat,
                        onClick = { category = cat },
                        label = { Text(cat.label) },
                        modifier = Modifier.testTag("bm_notif_cat_${cat.name}")
                    )
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Notification Title (e.g. Today's 6 PM Extra Doubt Class)") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("bm_notif_title_input")
            )

            OutlinedTextField(
                value = message,
                onValueChange = { message = it },
                label = { Text("Message for $batchTitle Students") },
                minLines = 3,
                maxLines = 5,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("bm_notif_msg_input")
            )

            if (errorMsg != null) {
                Text(
                    text = errorMsg ?: "",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Button(
                enabled = batchId.isNotBlank(),
                onClick = {
                    val cleanTitle = title.trim()
                    val cleanMsg = message.trim()
                    when {
                        cleanTitle.isEmpty() -> errorMsg = "Enter a notification title."
                        cleanMsg.isEmpty() -> errorMsg = "Enter the notification message."
                        else -> {
                            errorMsg = null
                            onSend(cleanTitle, cleanMsg, category)
                            title = ""
                            message = ""
                        }
                    }
                },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("bm_send_notification_btn")
            ) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Send Notification to $batchTitle")
            }
        }
    }
}

@Composable
private fun SentBatchNotificationCard(
    notification: CloudBatchNotification,
    onDelete: () -> Unit
) {
    val category = BatchNotificationCategory.fromRaw(notification.category)
    val timeText = remember(notification.updatedAt, notification.createdAt) {
        val ts = notification.updatedAt ?: notification.createdAt
        if (ts != null) {
            SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()).format(Date(ts.toDate().time))
        } else {
            "Just now"
        }
    }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("bm_sent_notif_${notification.id}")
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
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(
                        color = IndigoPrimary.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = category.label.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = IndigoPrimary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    Surface(
                        color = EmeraldSuccess.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = notification.batchTitle,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = EmeraldSuccess,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.testTag("bm_delete_notif_${notification.id}")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Delete,
                        contentDescription = "Delete notification",
                        tint = CoralAlert
                    )
                }
            }
            Text(
                text = notification.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = notification.message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "By ${notification.senderName} (${notification.senderRole}) • $timeText",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ScopedBatchEmployeeCard(
    member: ScopedBatchMemberRow,
    batchTitle: String,
    onChangeRole: (StaffRole) -> Unit,
    onRemove: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("bm_member_card_${member.email}")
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
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = member.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${member.subjectOrDept} • ${member.email}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = member.role.label.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Text(
                text = "Role in $batchTitle only",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    items(MANAGER_HIREABLE_ROLES) { r ->
                        FilterChip(
                            selected = member.role == r,
                            onClick = { onChangeRole(r) },
                            label = { Text(r.shortLabel) }
                        )
                    }
                }
                IconButton(
                    onClick = onRemove,
                    modifier = Modifier.testTag("bm_remove_member_${member.email}")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Delete,
                        contentDescription = "Remove ${member.name}",
                        tint = CoralAlert
                    )
                }
            }
        }
    }
}

@Composable
private fun BatchManagerHireMemberDialog(
    batchTitle: String,
    onDismiss: () -> Unit,
    onConfirm: (name: String, email: String, subjectOrDept: String, role: StaffRole) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var subjectOrDept by remember { mutableStateOf("") }
    var role by remember { mutableStateOf(StaffRole.TEACHER) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Teacher / Staff") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "This employee will be restricted exclusively to '$batchTitle'.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Full Name") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("bm_hire_name_input")
                )
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text("Verified Google Email") },
                    placeholder = { Text("teacher@gmail.com") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("bm_hire_email_input")
                )
                OutlinedTextField(
                    value = subjectOrDept,
                    onValueChange = { subjectOrDept = it },
                    label = { Text("Subject / Department") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Select Role (Batch Only)", style = MaterialTheme.typography.labelLarge)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(MANAGER_HIREABLE_ROLES) { r ->
                        FilterChip(
                            selected = role == r,
                            onClick = { role = r },
                            label = { Text(r.shortLabel) },
                            modifier = Modifier.testTag("bm_hire_role_${r.name}")
                        )
                    }
                }
                if (role == StaffRole.STUDENT_DATA_VIEWER) {
                    Text(
                        text = "Data Viewer can ONLY inspect student data (Roll No., contact info, watch time & test scores) for '$batchTitle'.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                if (errorMsg != null) {
                    Text(
                        text = errorMsg ?: "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanName = name.trim()
                    val cleanEmail = email.trim().lowercase()
                    when {
                        cleanName.isEmpty() -> errorMsg = "Enter member name."
                        !isValidAuthorizedEmail(cleanEmail) ->
                            errorMsg = "Enter a valid Google email (e.g. faculty@gmail.com)."
                        else -> onConfirm(cleanName, cleanEmail, subjectOrDept, role)
                    }
                },
                modifier = Modifier.testTag("bm_hire_confirm_btn")
            ) {
                Text("Add to Batch")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
