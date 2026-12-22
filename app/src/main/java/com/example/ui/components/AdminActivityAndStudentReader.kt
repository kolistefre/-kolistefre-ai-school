package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.SupervisedUserCircle
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.CloudBatchStudentRestriction
import com.example.data.CloudBatchTeamAssignment
import com.example.data.CloudManagerActivityLog
import com.example.data.RoleGrant
import com.example.data.StudentCloudRecord
import com.example.data.isValidAuthorizedEmail
import com.example.model.Batch
import com.example.model.ExamGoal
import com.example.model.StaffRole
import com.example.model.TeamMemberEntity
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.IndigoPrimary
import com.example.ui.theme.JetBrainsMono
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class ManagerHiredStaffItem(
    val memberId: String,
    val name: String,
    val email: String,
    val roleLabel: String,
    val subjectOrDept: String,
    val batchId: String,
    val batchTitle: String
)

private data class BatchManagerActivitySummary(
    val managerName: String,
    val managerEmail: String,
    val batchId: String,
    val batchTitle: String,
    val hiredStaff: List<ManagerHiredStaffItem>,
    val blockedCount: Int,
    val deletedCount: Int,
    val unblockedCount: Int
)

fun LazyListScope.adminManagerActivitySectionItems(
    batches: List<Batch>,
    teamMembers: List<TeamMemberEntity>,
    cloudRoleGrants: List<RoleGrant>,
    batchTeamAssignments: List<CloudBatchTeamAssignment>,
    managerActivityLogs: List<CloudManagerActivityLog>,
    activityFilter: String,
    onSelectActivityFilter: (String) -> Unit,
    onRemoveStaffEverywhere: (email: String, memberId: String, batchId: String?) -> Unit
) {
    val batchesById = batches.associateBy { it.id }

    // Discover all Batch Managers across Room, cloud grants, and active batches
    val managersByEmail = linkedMapOf<String, Triple<String, String, String>>() // email -> (name, batchId, batchTitle)
    cloudRoleGrants
        .filter { StaffRole.fromRaw(it.role).isBatchManager && isValidAuthorizedEmail(it.email) }
        .forEach { g ->
            val e = g.email.trim().lowercase()
            managersByEmail[e] = Triple(
                g.name.ifBlank { "Batch Manager" },
                g.managedBatchId,
                g.managedBatchTitle.ifBlank { batchesById[g.managedBatchId]?.title.orEmpty() }
            )
        }
    teamMembers
        .filter { StaffRole.fromRaw(it.role).isBatchManager && isValidAuthorizedEmail(it.handle) }
        .forEach { m ->
            val e = m.handle.trim().lowercase()
            val prev = managersByEmail[e]
            val bId = m.managedBatchId.ifBlank { prev?.second.orEmpty() }
            val bTitle = m.managedBatchTitle.ifBlank { prev?.third.orEmpty() }
                .ifBlank { batchesById[bId]?.title.orEmpty() }
            managersByEmail[e] = Triple(
                m.name.ifBlank { prev?.first ?: "Batch Manager" },
                bId,
                bTitle
            )
        }
    batches
        .filter { isValidAuthorizedEmail(it.batchManagerEmail) }
        .forEach { b ->
            val e = b.batchManagerEmail.trim().lowercase()
            if (!managersByEmail.containsKey(e)) {
                managersByEmail[e] = Triple(
                    b.batchManagerName.ifBlank { "Batch Manager" },
                    b.id,
                    b.title
                )
            }
        }

    // Build non-BM staff map across cloud batch assignments, role grants, and Room
    val allHiredStaffItems = linkedMapOf<String, ManagerHiredStaffItem>()
    batchTeamAssignments.forEach { a ->
        val e = a.memberEmail.trim().lowercase()
        val role = StaffRole.fromRaw(a.memberRole)
        if (isValidAuthorizedEmail(e) && !role.isBatchManager) {
            val key = "${e}__${a.batchId}"
            allHiredStaffItems[key] = ManagerHiredStaffItem(
                memberId = a.memberId,
                name = a.memberName.ifBlank { e },
                email = e,
                roleLabel = role.label,
                subjectOrDept = a.assignedSubject,
                batchId = a.batchId,
                batchTitle = a.batchTitle.ifBlank { batchesById[a.batchId]?.title ?: a.batchId }
            )
        }
    }
    cloudRoleGrants.forEach { g ->
        val e = g.email.trim().lowercase()
        val role = StaffRole.fromRaw(g.role)
        if (isValidAuthorizedEmail(e) && !role.isBatchManager && role != StaffRole.INACTIVE && g.managedBatchId.isNotBlank()) {
            val key = "${e}__${g.managedBatchId}"
            if (!allHiredStaffItems.containsKey(key)) {
                allHiredStaffItems[key] = ManagerHiredStaffItem(
                    memberId = "",
                    name = g.name.ifBlank { e },
                    email = e,
                    roleLabel = role.label,
                    subjectOrDept = g.subjectOrDept,
                    batchId = g.managedBatchId,
                    batchTitle = g.managedBatchTitle.ifBlank { batchesById[g.managedBatchId]?.title ?: g.managedBatchId }
                )
            }
        }
    }
    teamMembers.forEach { m ->
        val e = m.handle.trim().lowercase()
        val role = StaffRole.fromRaw(m.role)
        if (isValidAuthorizedEmail(e) && !role.isBatchManager && role != StaffRole.INACTIVE && m.managedBatchId.isNotBlank()) {
            val key = "${e}__${m.managedBatchId}"
            val existing = allHiredStaffItems[key]
            allHiredStaffItems[key] = ManagerHiredStaffItem(
                memberId = m.id,
                name = existing?.name ?: m.name,
                email = e,
                roleLabel = role.label,
                subjectOrDept = existing?.subjectOrDept?.ifBlank { m.subjectOrDept } ?: m.subjectOrDept,
                batchId = m.managedBatchId,
                batchTitle = existing?.batchTitle?.ifBlank { m.managedBatchTitle } ?: m.managedBatchTitle
            )
        }
    }

    val bmSummaries = managersByEmail.entries.map { (bmEmail, triple) ->
        val (bmName, bId, bTitle) = triple
        val hiredForBm = allHiredStaffItems.values.filter { item ->
            val matchingAssignment = batchTeamAssignments.firstOrNull {
                it.memberEmail.equals(item.email, ignoreCase = true) && it.batchId == item.batchId
            }
            (matchingAssignment != null && matchingAssignment.managerEmail.equals(bmEmail, ignoreCase = true)) ||
                (bId.isNotBlank() && item.batchId == bId)
        }.distinctBy { "${it.email}_${it.batchId}" }

        val bmLogs = managerActivityLogs.filter { log ->
            log.actorRole == "Batch Manager" && (
                log.actorEmail.equals(bmEmail, ignoreCase = true) ||
                    (bId.isNotBlank() && log.batchId == bId)
                )
        }

        BatchManagerActivitySummary(
            managerName = bmName,
            managerEmail = bmEmail,
            batchId = bId,
            batchTitle = bTitle,
            hiredStaff = hiredForBm,
            blockedCount = bmLogs.count { it.actionType == "BLOCK_STUDENT" },
            deletedCount = bmLogs.count { it.actionType == "DELETE_STUDENT" },
            unblockedCount = bmLogs.count { it.actionType == "UNBLOCK_STUDENT" }
        )
    }.sortedBy { it.managerName.lowercase() }

    val assignedStaffKeysToBm = bmSummaries.flatMap { s -> s.hiredStaff.map { "${it.email}_${it.batchId}" } }.toSet()
    val orphanBatchStaff = allHiredStaffItems.values
        .filter { !assignedStaffKeysToBm.contains("${it.email}_${it.batchId}") }
        .distinctBy { "${it.email}_${it.batchId}" }

    val totalBlockedByBm = managerActivityLogs.count { it.actorRole == "Batch Manager" && it.actionType == "BLOCK_STUDENT" }
    val totalDeletedByBm = managerActivityLogs.count { it.actorRole == "Batch Manager" && it.actionType == "DELETE_STUDENT" }
    val totalStaffHiredByBm = bmSummaries.sumOf { it.hiredStaff.size } + orphanBatchStaff.size

    item(key = "bm_activity_kpis_row1") {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            StatTile(
                icon = Icons.Filled.SupervisedUserCircle,
                label = "Managers",
                value = "${bmSummaries.size}",
                accentColor = IndigoPrimary,
                modifier = Modifier.weight(1f)
            )
            StatTile(
                icon = Icons.Filled.Groups,
                label = "Staff Hired",
                value = "$totalStaffHiredByBm",
                accentColor = EmeraldSuccess,
                modifier = Modifier.weight(1f)
            )
        }
    }

    item(key = "bm_activity_kpis_row2") {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            StatTile(
                icon = Icons.Filled.Block,
                label = "BM Blocked",
                value = "$totalBlockedByBm",
                accentColor = AmberAccent,
                modifier = Modifier.weight(1f)
            )
            StatTile(
                icon = Icons.Filled.DeleteForever,
                label = "BM Deleted",
                value = "$totalDeletedByBm",
                accentColor = CoralAlert,
                modifier = Modifier.weight(1f)
            )
        }
    }

    item(key = "bm_summary_header") {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = "Batch Manager Report (${bmSummaries.size})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = "See every Batch Manager's hired staff count (including 0), blocked students, and deleted IDs. Admin can remove any staff member below.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }

    if (bmSummaries.isEmpty()) {
        item(key = "bm_summary_empty") {
            EmptyStateCard(
                icon = Icons.Filled.SupervisedUserCircle,
                title = "No Batch Managers configured yet",
                subtitle = "Assign a Batch Manager in Roles or Batches tab to monitor their hiring and moderation actions."
            )
        }
    } else {
        items(bmSummaries, key = { "bm_summary_${it.managerEmail}" }) { summary ->
            BatchManagerSummaryCard(
                summary = summary,
                onRemoveStaff = { staff ->
                    onRemoveStaffEverywhere(staff.email, staff.memberId, staff.batchId)
                }
            )
        }
    }

    if (orphanBatchStaff.isNotEmpty()) {
        item(key = "bm_orphan_staff_card") {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Other Batch-Scoped Staff (${orphanBatchStaff.size})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    orphanBatchStaff.forEach { staff ->
                        HiredStaffRemovalRow(
                            staff = staff,
                            onRemove = {
                                onRemoveStaffEverywhere(staff.email, staff.memberId, staff.batchId)
                            }
                        )
                    }
                }
            }
        }
    }

    item(key = "bm_logs_header") {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "Block & Delete Audit Log (${managerActivityLogs.size})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val filters = listOf(
                    "ALL" to "All (${managerActivityLogs.size})",
                    "BLOCK_STUDENT" to "Blocked (${managerActivityLogs.count { it.actionType == "BLOCK_STUDENT" }})",
                    "DELETE_STUDENT" to "Deleted (${managerActivityLogs.count { it.actionType == "DELETE_STUDENT" }})",
                    "UNBLOCK_STUDENT" to "Unblocked (${managerActivityLogs.count { it.actionType == "UNBLOCK_STUDENT" }})"
                )
                items(filters, key = { it.first }) { (key, label) ->
                    FilterChip(
                        selected = activityFilter == key,
                        onClick = { onSelectActivityFilter(key) },
                        label = { Text(label) },
                        modifier = Modifier.testTag("admin_activity_filter_$key")
                    )
                }
            }
        }
    }

    val filteredLogs = if (activityFilter == "ALL") {
        managerActivityLogs
    } else {
        managerActivityLogs.filter { it.actionType == activityFilter }
    }

    if (filteredLogs.isEmpty()) {
        item(key = "bm_logs_empty") {
            EmptyStateCard(
                icon = Icons.Filled.History,
                title = "No matching activity logs yet",
                subtitle = "Whenever a Batch Manager or Admin blocks, unblocks, or deletes a student, the timestamped audit record appears here."
            )
        }
    } else {
        items(filteredLogs, key = { "bm_log_${it.id}" }) { log ->
            ManagerActivityLogCard(log = log)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BatchManagerSummaryCard(
    summary: BatchManagerActivitySummary,
    onRemoveStaff: (ManagerHiredStaffItem) -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("admin_bm_summary_${summary.managerEmail}")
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
                        text = summary.managerName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = summary.managerEmail,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = if (summary.batchTitle.isNotBlank()) {
                            "Manages: ${summary.batchTitle}"
                        } else {
                            "Batch: Unassigned (Free)"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = IndigoPrimary
                    )
                }
                Surface(
                    color = if (summary.hiredStaff.isEmpty()) {
                        MaterialTheme.colorScheme.surfaceVariant
                    } else {
                        EmeraldSuccess.copy(alpha = 0.14f)
                    },
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = if (summary.hiredStaff.isEmpty()) {
                            "0 Staff Added (None yet)"
                        } else {
                            "${summary.hiredStaff.size} Staff Added"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (summary.hiredStaff.isEmpty()) {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        } else {
                            EmeraldSuccess
                        },
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                    )
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ActivityCountPill(
                    label = "Blocked: ${summary.blockedCount}",
                    color = if (summary.blockedCount > 0) AmberAccent else MaterialTheme.colorScheme.onSurfaceVariant
                )
                ActivityCountPill(
                    label = "Deleted: ${summary.deletedCount}",
                    color = if (summary.deletedCount > 0) CoralAlert else MaterialTheme.colorScheme.onSurfaceVariant
                )
                ActivityCountPill(
                    label = "Unblocked: ${summary.unblockedCount}",
                    color = if (summary.unblockedCount > 0) EmeraldSuccess else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (summary.hiredStaff.isNotEmpty()) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                Text(
                    text = "Staff Added by ${summary.managerName}:",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                summary.hiredStaff.forEach { staff ->
                    HiredStaffRemovalRow(
                        staff = staff,
                        onRemove = { onRemoveStaff(staff) }
                    )
                }
            }
        }
    }
}

@Composable
private fun ActivityCountPill(label: String, color: androidx.compose.ui.graphics.Color) {
    Surface(
        color = color.copy(alpha = 0.12f),
        shape = RoundedCornerShape(8.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontFamily = JetBrainsMono,
            fontWeight = FontWeight.Bold,
            color = color,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun HiredStaffRemovalRow(
    staff: ManagerHiredStaffItem,
    onRemove: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${staff.name} • ${staff.roleLabel}",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "${staff.email} • ${staff.batchTitle}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(
                onClick = onRemove,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("admin_bm_remove_staff_${staff.email}")
            ) {
                Icon(
                    imageVector = Icons.Outlined.Delete,
                    contentDescription = "Remove staff ${staff.name}",
                    tint = CoralAlert
                )
            }
        }
    }
}

@Composable
private fun ManagerActivityLogCard(log: CloudManagerActivityLog) {
    val actionLabel = when (log.actionType) {
        "BLOCK_STUDENT" -> "BLOCKED"
        "DELETE_STUDENT" -> "DELETED"
        "UNBLOCK_STUDENT" -> "UNBLOCKED"
        else -> log.actionType
    }
    val actionColor = when (log.actionType) {
        "BLOCK_STUDENT" -> AmberAccent
        "DELETE_STUDENT" -> CoralAlert
        "UNBLOCK_STUDENT" -> EmeraldSuccess
        else -> IndigoPrimary
    }
    val timeText = remember(log.createdAt) {
        val ts = log.createdAt
        if (ts != null) {
            SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()).format(Date(ts.toDate().time))
        } else {
            "Just now"
        }
    }

    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("admin_activity_log_${log.id}")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = actionColor.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = "$actionLabel • ${log.actorRole}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = actionColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
                Text(
                    text = timeText,
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = JetBrainsMono,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = "Student: ${log.studentName.ifBlank { "Student" }} (${log.studentEmail.ifBlank { log.studentUid }})",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Batch: ${log.batchTitle.ifBlank { log.batchId }} • By: ${log.actorName} (${log.actorEmail})",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (log.reason.isNotBlank()) {
                Text(
                    text = "Reason: ${log.reason}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
fun AdminFullStudentInspectorDialog(
    student: StudentCloudRecord,
    allBatches: List<Batch>,
    restrictions: List<CloudBatchStudentRestriction>,
    onDismiss: () -> Unit,
    onDeleteStudentId: () -> Unit
) {
    val uid = student.userId.ifBlank { student.id }
    val displayRolls = remember(student) { resolveDisplayRollsForStudent(student) }
    val goalLabel = ExamGoal.fromRaw(student.examGoal).label
    val accuracyText = if (student.totalQuestionsAttempted > 0) {
        val pct = ((student.totalCorrectAnswers * 100) / student.totalQuestionsAttempted).coerceIn(0, 100)
        "$pct% (${student.totalCorrectAnswers}/${student.totalQuestionsAttempted} correct)"
    } else {
        "No questions answered yet"
    }
    val studentRestrictions = restrictions.filter { it.studentUid == uid }
    val isAnyBlocked = studentRestrictions.any { it.blocked }
    val scrollState = rememberScrollState()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Person,
                    contentDescription = "Student inspector",
                    tint = IndigoPrimary
                )
                Column {
                    Text(
                        text = student.displayName.ifBlank { "Student" },
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Full Student App, Settings & Records",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(scrollState),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Account & Student Settings
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Student Settings & Profile",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = IndigoPrimary
                        )
                        InspectorLine("Name", student.displayName.ifBlank { "Champion" })
                        InspectorLine("Email", student.email.ifBlank { "Unavailable" })
                        InspectorLine("Student UID", uid.ifBlank { "Unavailable" })
                        InspectorLine("Exam Target Setting", goalLabel)
                        InspectorLine("Phone Setting", student.phoneNumber.ifBlank { "Not added by student" })
                        InspectorLine("Address Setting", student.address.ifBlank { "Not added by student" })
                        InspectorLine(
                            "Account Status",
                            if (isAnyBlocked) "RESTRICTED / BLOCKED in ${studentRestrictions.count { it.blocked }} batch(es)" else "Active & Good Standing"
                        )
                    }
                }

                // Enrolled Batches & Roll Numbers
                Surface(
                    color = IndigoPrimary.copy(alpha = 0.08f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Enrolled Batches & Roll Numbers (${displayRolls.size})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = IndigoPrimary
                        )
                        if (displayRolls.isEmpty()) {
                            Text(
                                text = "Not enrolled in any batch yet.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            displayRolls.forEach { rollEntry ->
                                val resolvedTitle = rollEntry.batchTitle.ifBlank {
                                    allBatches.firstOrNull { it.id == rollEntry.batchId }?.title ?: rollEntry.batchId
                                }
                                val restr = studentRestrictions.firstOrNull {
                                    (rollEntry.batchId.isNotBlank() && it.batchId == rollEntry.batchId) ||
                                        it.batchTitle.equals(resolvedTitle, ignoreCase = true)
                                }
                                Surface(
                                    color = MaterialTheme.colorScheme.surface,
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(8.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = resolvedTitle,
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.SemiBold,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Text(
                                                text = rollEntry.rollNumber,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontFamily = JetBrainsMono,
                                                fontWeight = FontWeight.Bold,
                                                color = IndigoPrimary
                                            )
                                        }
                                        val statusLabel = when {
                                            restr?.blocked == true -> "Blocked (${restr.blockedByRole}): ${restr.adminDirectiveNote}"
                                            restr?.adminApprovedRemoval == true -> "BM Removal Approved"
                                            else -> "Active Enrollment"
                                        }
                                        Text(
                                            text = statusLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (restr?.blocked == true) CoralAlert else EmeraldSuccess
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Full App Learning & Activity Things
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Learning, Tests & Study Progress",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        InspectorLine("Total Watch Time", formatWatchTimeReadable(student.totalWatchSeconds))
                        InspectorLine("Completed Lectures", "${student.completedLectures}")
                        InspectorLine("Tests Attempted", "${student.testsAttempted}")
                        InspectorLine("Accuracy", accuracyText)
                        InspectorLine(
                            "Latest Test",
                            if (student.latestTestTitle.isNotBlank()) {
                                "${student.latestTestTitle} (${student.latestTestScore})"
                            } else {
                                "No test submitted yet"
                            }
                        )
                        InspectorLine("Study Notes & Doubts", "${student.totalStudyNotes} saved")
                    }
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = onDeleteStudentId,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = CoralAlert),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("admin_inspector_delete_student_btn")
                ) {
                    Icon(Icons.Outlined.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Delete ID")
                }
                Button(
                    onClick = onDismiss,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("admin_close_student_inspector")
                ) {
                    Text("Close")
                }
            }
        }
    )
}

@Composable
private fun InspectorLine(label: String, value: String) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = "$label:",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
