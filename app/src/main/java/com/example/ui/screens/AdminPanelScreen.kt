package com.example.ui.screens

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ConfirmationNumber
import androidx.compose.material.icons.filled.GppGood
import androidx.compose.material.icons.filled.HeadsetMic
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Search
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
import com.example.data.CloudArchivedBatch
import com.example.data.CloudBatchStudentRestriction
import com.example.data.CloudBatchTeamAssignment
import com.example.data.CloudCoupon
import com.example.data.CloudHelplineConfig
import com.example.data.CloudManagerActivityLog
import com.example.data.CloudSupportTicket
import com.example.data.GatewayConfigStatus
import com.example.data.RoleGrant
import com.example.data.StudentCloudRecord
import com.example.data.SupportTicketStatus
import com.example.data.isValidAuthorizedEmail
import com.example.model.Batch
import com.example.model.DraftTestQuestion
import com.example.model.ExamGoal
import com.example.model.GatewayConfigEntity
import com.example.model.PaymentTransactionEntity
import com.example.model.Quiz
import com.example.model.StaffRole
import com.example.model.TeacherBatchAccessEntity
import com.example.model.TeamMemberEntity
import com.example.model.UiState
import com.example.ui.components.AdminFullStudentInspectorDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StatTile
import com.example.ui.components.adminHelplineConfigItem
import com.example.ui.components.adminManagerActivitySectionItems
import com.example.ui.components.couponManagerSectionItems
import com.example.ui.components.courseCreatorSectionItems
import com.example.ui.components.resolveDisplayRollsForStudent
import com.example.ui.components.studentDirectorySectionItems
import com.example.ui.components.supportInboxSectionItems
import com.example.ui.components.testCreatorSectionItems
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.IndigoPrimary

@Composable
fun AdminPanelScreen(
    batches: List<Batch>,
    quizzes: List<Quiz>,
    teamMembers: List<TeamMemberEntity>,
    cloudRoleGrants: List<RoleGrant>,
    teacherBatchAccess: List<TeacherBatchAccessEntity>,
    gatewayStatus: GatewayConfigStatus,
    gatewayConfigEntity: GatewayConfigEntity?,
    paymentTransactions: List<PaymentTransactionEntity>,
    studentDirectoryState: UiState<List<StudentCloudRecord>>,
    helplineConfig: CloudHelplineConfig?,
    supportTicketsState: UiState<List<CloudSupportTicket>>,
    coupons: List<CloudCoupon>,
    onAddTeamMember: (
        name: String,
        handle: String,
        subjectOrDept: String,
        role: StaffRole,
        managedBatchId: String,
        managedBatchTitle: String
    ) -> Unit,
    onAuthorizeMemberEmail: (memberId: String, email: String) -> Unit,
    onUpdateMemberRole: (memberId: String, newRole: StaffRole) -> Unit,
    onAssignBatchManagerToBatch: (memberId: String, batch: Batch) -> Unit,
    onSetTeacherBatchAccess: (teacherId: String, batch: Batch, assignedSubject: String, grant: Boolean) -> Unit,
    onRemoveTeamMember: (memberId: String) -> Unit,
    onSaveGatewayConfig: (publicKeyId: String, backendUrl: String, serverSecretNote: String) -> Unit,
    onResetGatewayConfig: () -> Unit,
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
    onSaveHelplineConfig: (phoneNumber: String, supportHours: String, supportNote: String) -> Unit,
    onReplySupportTicket: (ticketId: String, replyText: String, roleLabel: String, status: SupportTicketStatus) -> Unit,
    onCreateCoupon: (
        rawCode: String,
        discountType: String,
        discountValue: Long,
        targetBatchId: String,
        targetBatchTitle: String
    ) -> Unit,
    onToggleCouponActive: (CloudCoupon, Boolean) -> Unit,
    onDeleteCoupon: (String) -> Unit,
    studentRestrictions: List<CloudBatchStudentRestriction> = emptyList(),
    onAuthorizeStudentRemoval: (
        batchId: String,
        batchTitle: String,
        student: StudentCloudRecord,
        rollNumber: String,
        approveRemoval: Boolean,
        directiveNote: String
    ) -> Unit = { _, _, _, _, _, _ -> },
    onBlockOrUnblockStudent: (
        batchId: String,
        batchTitle: String,
        studentUid: String,
        studentName: String,
        studentEmail: String,
        rollNumber: String,
        block: Boolean,
        directiveNote: String
    ) -> Unit = { _, _, _, _, _, _, _, _ -> },
    onDeleteStudentId: (student: StudentCloudRecord, reason: String) -> Unit = { _, _ -> },
    batchTeamAssignments: List<CloudBatchTeamAssignment> = emptyList(),
    managerActivityLogs: List<CloudManagerActivityLog> = emptyList(),
    archivedBatches: List<CloudArchivedBatch> = emptyList(),
    onRestoreArchivedBatch: (batchId: String) -> Unit = {},
    onRemoveStaffEverywhere: (email: String, memberId: String, batchId: String?) -> Unit = { _, _, _ -> },
    modifier: Modifier = Modifier
) {
    var activeTab by remember { mutableIntStateOf(0) }
    var showAddDialog by remember { mutableStateOf(false) }
    var emailDialogMember by remember { mutableStateOf<TeamMemberEntity?>(null) }
    var assignBatchDialogMember by remember { mutableStateOf<TeamMemberEntity?>(null) }
    var directiveTarget by remember { mutableStateOf<AdminDirectiveDialogTarget?>(null) }
    var deleteStudentTarget by remember { mutableStateOf<StudentCloudRecord?>(null) }
    var inspectStudentTarget by remember { mutableStateOf<StudentCloudRecord?>(null) }
    var staffRemovalTarget by remember { mutableStateOf<AdminStaffRemovalTarget?>(null) }
    var activityFilter by remember { mutableStateOf("ALL") }
    var studentSearchQuery by remember { mutableStateOf("") }
    var supportFilter by remember { mutableStateOf<SupportTicketStatus?>(null) }
    val cloudStudentsCount = (studentDirectoryState as? UiState.Success)?.data?.size ?: 0
    val openTicketsCount = (supportTicketsState as? UiState.Success)?.data?.count {
        SupportTicketStatus.fromRaw(it.status) == SupportTicketStatus.OPEN
    } ?: 0

    val cloudGrantsByEmail = remember(cloudRoleGrants) {
        cloudRoleGrants.associateBy { it.email.trim().lowercase() }
    }
    val mergedTeamMembers = remember(teamMembers, batchTeamAssignments, cloudRoleGrants) {
        val list = teamMembers.toMutableList()
        val existingEmails = list.map { it.handle.trim().lowercase() }.toMutableSet()
        batchTeamAssignments.forEach { a ->
            val e = a.memberEmail.trim().lowercase()
            if (isValidAuthorizedEmail(e) && existingEmails.add(e)) {
                list += TeamMemberEntity(
                    id = a.memberId.ifBlank { "cloud_assign_$e" },
                    name = a.memberName.ifBlank { e },
                    handle = e,
                    subjectOrDept = a.assignedSubject,
                    role = a.memberRole,
                    managedBatchId = a.batchId,
                    managedBatchTitle = a.batchTitle
                )
            }
        }
        cloudRoleGrants.forEach { g ->
            val e = g.email.trim().lowercase()
            if (isValidAuthorizedEmail(e) &&
                StaffRole.fromRaw(g.role) != StaffRole.INACTIVE &&
                existingEmails.add(e)
            ) {
                list += TeamMemberEntity(
                    id = "cloud_grant_$e",
                    name = g.name.ifBlank { e },
                    handle = e,
                    subjectOrDept = g.subjectOrDept,
                    role = g.role,
                    managedBatchId = g.managedBatchId,
                    managedBatchTitle = g.managedBatchTitle
                )
            }
        }
        list
    }
    val teachers = remember(mergedTeamMembers) {
        mergedTeamMembers.filter { StaffRole.fromRaw(it.role).canTeach }
    }
    val batchManagers = remember(mergedTeamMembers) {
        mergedTeamMembers.filter { StaffRole.fromRaw(it.role).isBatchManager }
    }
    val staffCount = remember(mergedTeamMembers) {
        mergedTeamMembers.count { StaffRole.fromRaw(it.role).hasStaffAccess }
    }
    val managedBatchIdsByOther = remember(teamMembers, cloudRoleGrants) {
        val map = mutableMapOf<String, String>()
        teamMembers
            .filter { StaffRole.fromRaw(it.role).isBatchManager && it.managedBatchId.isNotBlank() }
            .forEach { map[it.managedBatchId] = it.id }
        map
    }

    var selectedTeacherId by remember { mutableStateOf(teachers.firstOrNull()?.id ?: "") }
    var teacherBatchSearch by remember { mutableStateOf("") }
    LaunchedEffect(teachers) {
        if (teachers.none { it.id == selectedTeacherId }) {
            selectedTeacherId = teachers.firstOrNull()?.id ?: ""
        }
    }
    val selectedTeacher = teachers.firstOrNull { it.id == selectedTeacherId }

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
                        text = "Master Admin Panel",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Manage roles, teacher batch access, and attach your payment gateway",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StatTile(
                        icon = Icons.Filled.School,
                        label = "Teachers",
                        value = "${teachers.size}",
                        accentColor = IndigoPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    StatTile(
                        icon = Icons.Filled.SupervisedUserCircle,
                        label = "Managers",
                        value = "${batchManagers.size}",
                        accentColor = EmeraldSuccess,
                        modifier = Modifier.weight(1f)
                    )
                    StatTile(
                        icon = Icons.Filled.Badge,
                        label = "Staff",
                        value = "$staffCount",
                        accentColor = AmberAccent,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            if (activeTab == 0 || activeTab == 1) {
                item {
                    Surface(
                        color = if (gatewayStatus.isReady) {
                            EmeraldSuccess.copy(alpha = 0.12f)
                        } else {
                            AmberAccent.copy(alpha = 0.14f)
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = if (gatewayStatus.isReady) {
                                        "Payment Gateway Active (${gatewayStatus.sourceLabel})"
                                    } else {
                                        "Payment Gateway Not Attached Yet"
                                    },
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (gatewayStatus.isReady) {
                                        "Razorpay Key ID & HTTPS backend are live for batch checkout."
                                    } else {
                                        "Attach Razorpay Key ID & HTTPS server URL right here in Admin Panel."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Button(
                                onClick = { activeTab = 2 },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.testTag("admin_quick_gateway_btn")
                            ) {
                                Text(if (gatewayStatus.isReady) "Manage" else "Attach")
                            }
                        }
                    }
                }
            }

            item {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    item {
                        FilterChip(
                            selected = activeTab == 8,
                            onClick = { activeTab = 8 },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Filled.History,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = { Text("BM Activity (${managerActivityLogs.size})") },
                            modifier = Modifier.testTag("admin_quick_bm_activity_chip")
                        )
                    }
                    item {
                        FilterChip(
                            selected = activeTab == 5,
                            onClick = { activeTab = 5 },
                            label = { Text("Add/Remove Batches (${batches.size})") },
                            modifier = Modifier.testTag("admin_quick_courses_chip")
                        )
                    }
                    item {
                        FilterChip(
                            selected = activeTab == 4,
                            onClick = { activeTab = 4 },
                            label = { Text("Students ($cloudStudentsCount)") },
                            modifier = Modifier.testTag("admin_quick_students_chip")
                        )
                    }
                    item {
                        FilterChip(
                            selected = activeTab == 7,
                            onClick = { activeTab = 7 },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Filled.HeadsetMic,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = { Text("Support & Helpline ($openTicketsCount)") },
                            modifier = Modifier.testTag("admin_quick_support_chip")
                        )
                    }
                    item {
                        FilterChip(
                            selected = activeTab == 6,
                            onClick = { activeTab = 6 },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Filled.ConfirmationNumber,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = { Text("Coupons (${coupons.size})") },
                            modifier = Modifier.testTag("admin_quick_coupons_chip")
                        )
                    }
                    item {
                        FilterChip(
                            selected = activeTab == 3,
                            onClick = { activeTab = 3 },
                            label = { Text("Tests & Universal") },
                            modifier = Modifier.testTag("admin_quick_tests_chip")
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
                        text = { Text("Teacher Access", maxLines = 1) },
                        modifier = Modifier.testTag("admin_tab_teacher_batches")
                    )
                    Tab(
                        selected = activeTab == 1,
                        onClick = { activeTab = 1 },
                        text = { Text("Roles (${mergedTeamMembers.size})", maxLines = 1) },
                        modifier = Modifier.testTag("admin_tab_roles")
                    )
                    Tab(
                        selected = activeTab == 2,
                        onClick = { activeTab = 2 },
                        text = {
                            Text(if (gatewayStatus.isReady) "Gateway ✓" else "Gateway", maxLines = 1)
                        },
                        modifier = Modifier.testTag("admin_tab_gateway")
                    )
                    Tab(
                        selected = activeTab == 3,
                        onClick = { activeTab = 3 },
                        text = { Text("Tests", maxLines = 1) },
                        modifier = Modifier.testTag("admin_tab_tests")
                    )
                    Tab(
                        selected = activeTab == 4,
                        onClick = { activeTab = 4 },
                        text = { Text("Students ($cloudStudentsCount)", maxLines = 1) },
                        modifier = Modifier.testTag("admin_tab_students")
                    )
                    Tab(
                        selected = activeTab == 5,
                        onClick = { activeTab = 5 },
                        text = { Text("Batches (${batches.size})", maxLines = 1) },
                        modifier = Modifier.testTag("admin_tab_courses")
                    )
                    Tab(
                        selected = activeTab == 6,
                        onClick = { activeTab = 6 },
                        text = { Text("Coupons (${coupons.size})", maxLines = 1) },
                        modifier = Modifier.testTag("admin_tab_coupons")
                    )
                    Tab(
                        selected = activeTab == 7,
                        onClick = { activeTab = 7 },
                        text = { Text("Support ($openTicketsCount)", maxLines = 1) },
                        modifier = Modifier.testTag("admin_tab_support")
                    )
                    Tab(
                        selected = activeTab == 8,
                        onClick = { activeTab = 8 },
                        text = { Text("Manager Activity", maxLines = 1) },
                        modifier = Modifier.testTag("admin_tab_bm_activity")
                    )
                }
            }

            when (activeTab) {
                0 -> {
                    if (teachers.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Filled.AdminPanelSettings,
                                title = "No active teachers found",
                                subtitle = "Switch to Roles & Team to assign the Teacher role to a faculty member first."
                            )
                        }
                    } else {
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = "1. Select Teacher to Grant Batch Access",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(teachers, key = { it.id }) { teacher ->
                                        val count = teacherBatchAccess.count { it.teacherId == teacher.id }
                                        FilterChip(
                                            selected = selectedTeacher?.id == teacher.id,
                                            onClick = { selectedTeacherId = teacher.id },
                                            label = { Text("${teacher.name} ($count)") },
                                            modifier = Modifier.testTag("admin_pick_teacher_${teacher.id}")
                                        )
                                    }
                                }
                            }
                        }

                        if (selectedTeacher != null) {
                            val assignedForTeacher = teacherBatchAccess
                                .filter { it.teacherId == selectedTeacher.id }
                                .associateBy { it.batchId }

                            item {
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(14.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Text(
                                                text = "${selectedTeacher.name} • ${selectedTeacher.subjectOrDept}",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer
                                            )
                                            Text(
                                                text = "Authorized to teach in ${assignedForTeacher.size} of ${batches.size} batches. Toggle batch access below:",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(8.dp))
                                        IconButton(
                                            onClick = {
                                                staffRemovalTarget = AdminStaffRemovalTarget(
                                                    displayName = selectedTeacher.name,
                                                    email = selectedTeacher.handle,
                                                    memberId = selectedTeacher.id,
                                                    batchId = null
                                                )
                                            },
                                            modifier = Modifier
                                                .size(48.dp)
                                                .testTag("admin_tab0_remove_staff_${selectedTeacher.id}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.Delete,
                                                contentDescription = "Remove ${selectedTeacher.name} everywhere",
                                                tint = CoralAlert
                                            )
                                        }
                                    }
                                }
                            }

                            val filteredTeacherBatches = filterBatchesByQuery(batches, teacherBatchSearch)
                            item {
                                AdminBatchSearchField(
                                    query = teacherBatchSearch,
                                    onQueryChange = { teacherBatchSearch = it },
                                    placeholder = "Search batch by name, exam, subject, or ID...",
                                    testTag = "admin_teacher_batch_search"
                                )
                            }

                            if (filteredTeacherBatches.isEmpty()) {
                                item {
                                    EmptyStateCard(
                                        icon = Icons.Filled.Search,
                                        title = "No matching batches",
                                        subtitle = "No batch matches \"${teacherBatchSearch.trim()}\". Try another keyword or clear search."
                                    )
                                }
                            } else {
                                items(filteredTeacherBatches, key = { it.id }) { batch ->
                                    val assignment = assignedForTeacher[batch.id]
                                    val isAssigned = assignment != null
                                    AdminBatchAssignmentCard(
                                        batch = batch,
                                        teacher = selectedTeacher,
                                        assignedSubject = assignment?.assignedSubject ?: selectedTeacher.subjectOrDept,
                                        isAssigned = isAssigned,
                                        onToggleGrant = { grant, subj ->
                                            onSetTeacherBatchAccess(
                                                selectedTeacher.id,
                                                batch,
                                                subj,
                                                grant
                                            )
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                1 -> {
                    item {
                        Button(
                            onClick = { showAddDialog = true },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("admin_add_member_btn")
                        ) {
                            Icon(Icons.Filled.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Add Batch Manager / Teacher / Staff")
                        }
                    }

                    if (mergedTeamMembers.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Filled.Badge,
                                title = "No team members yet",
                                subtitle = "Add batch managers, teachers, or staff with their Google email to grant panel login access."
                            )
                        }
                    } else {
                        items(mergedTeamMembers, key = { "${it.id}_${it.handle}" }) { member ->
                            val assignedCount = teacherBatchAccess.count { it.teacherId == member.id }
                            val cloudGrant = cloudGrantsByEmail[member.handle.trim().lowercase()]
                            val hiredAssignment = batchTeamAssignments.firstOrNull {
                                it.memberEmail.equals(member.handle.trim(), ignoreCase = true)
                            }
                            TeamMemberRoleCard(
                                member = member,
                                cloudGrant = cloudGrant,
                                assignedBatchCount = assignedCount,
                                hiredByManagerEmail = hiredAssignment?.managerEmail.orEmpty(),
                                onAuthorizeEmail = { emailDialogMember = member },
                                onSelectRole = { role ->
                                    if (role == StaffRole.BATCH_MANAGER && member.managedBatchId.isBlank()) {
                                        assignBatchDialogMember = member
                                    } else {
                                        onUpdateMemberRole(member.id, role)
                                    }
                                },
                                onAssignBatch = { assignBatchDialogMember = member },
                                onManageBatches = {
                                    selectedTeacherId = member.id
                                    activeTab = 0
                                },
                                onRemove = {
                                    staffRemovalTarget = AdminStaffRemovalTarget(
                                        displayName = member.name,
                                        email = member.handle,
                                        memberId = member.id,
                                        batchId = null
                                    )
                                }
                            )
                        }
                    }
                }

                2 -> {
                    adminGatewaySectionItems(
                        gatewayStatus = gatewayStatus,
                        gatewayConfigEntity = gatewayConfigEntity,
                        paymentTransactions = paymentTransactions,
                        onSaveGatewayConfig = onSaveGatewayConfig,
                        onResetGatewayConfig = onResetGatewayConfig
                    )
                }

                3 -> {
                    testCreatorSectionItems(
                        roleLabel = "Master Admin",
                        roleTag = "admin",
                        defaultSubject = "Physics",
                        allowUniversalToggle = true,
                        batches = batches,
                        existingQuizzes = quizzes,
                        onPublishTest = onPublishTest,
                        onDeleteTest = onDeleteTest
                    )
                }

                4 -> {
                    val restrictionsByBatchAndUid = studentRestrictions.associateBy { "${it.batchId}__${it.studentUid}" }
                    if (studentRestrictions.isNotEmpty()) {
                        item(key = "admin_restrictions_header") {
                            Surface(
                                color = CoralAlert.copy(alpha = 0.08f),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "Removal Approvals & Blocked Students (${studentRestrictions.size})",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Students blocked by Admin or Batch Manager lose Live Class access until unblocked.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    studentRestrictions.forEach { restriction ->
                                        AdminRestrictionRow(
                                            restriction = restriction,
                                            onRevokeApproval = {
                                                onBlockOrUnblockStudent(
                                                    restriction.batchId,
                                                    restriction.batchTitle,
                                                    restriction.studentUid,
                                                    restriction.studentName,
                                                    restriction.studentEmail,
                                                    restriction.rollNumber,
                                                    false,
                                                    ""
                                                )
                                            },
                                            onUnblock = {
                                                onBlockOrUnblockStudent(
                                                    restriction.batchId,
                                                    restriction.batchTitle,
                                                    restriction.studentUid,
                                                    restriction.studentName,
                                                    restriction.studentEmail,
                                                    restriction.rollNumber,
                                                    false,
                                                    ""
                                                )
                                            },
                                            onBlockNow = {
                                                onBlockOrUnblockStudent(
                                                    restriction.batchId,
                                                    restriction.batchTitle,
                                                    restriction.studentUid,
                                                    restriction.studentName,
                                                    restriction.studentEmail,
                                                    restriction.rollNumber,
                                                    true,
                                                    restriction.adminDirectiveNote.ifBlank { "Blocked by Master Admin" }
                                                )
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    studentDirectorySectionItems(
                        roleTag = "admin",
                        studentDirectoryState = studentDirectoryState,
                        searchQuery = studentSearchQuery,
                        onSearchQueryChange = { studentSearchQuery = it },
                        onInspectStudent = { student -> inspectStudentTarget = student },
                        batchRestrictionContent = { student ->
                            AdminStudentBatchRestrictionControls(
                                student = student,
                                allBatches = batches,
                                restrictionsByBatchAndUid = restrictionsByBatchAndUid,
                                onOpenAuthorizeDialog = { target -> directiveTarget = target },
                                onBlockOrUnblock = { batchId, batchTitle, rollNo, block, note ->
                                    onBlockOrUnblockStudent(
                                        batchId,
                                        batchTitle,
                                        student.userId.ifBlank { student.id },
                                        student.displayName.ifBlank { "Student" },
                                        student.email,
                                        rollNo,
                                        block,
                                        note
                                    )
                                },
                                onDeleteStudentId = { deleteStudentTarget = student }
                            )
                        }
                    )
                }

                5 -> {
                    courseCreatorSectionItems(
                        roleLabel = "Admin",
                        roleTag = "admin",
                        existingCourses = batches,
                        teamMembers = teamMembers,
                        cloudRoleGrants = cloudRoleGrants,
                        canCreateBatchManagerInline = true,
                        allowRemoveAllBatches = true,
                        archivedBatches = archivedBatches,
                        onRestoreBatch = onRestoreArchivedBatch,
                        onPublishCourse = onLaunchCourse,
                        onToggleTrending = onToggleCourseTrending,
                        onDeleteCourse = onDeleteCourse
                    )
                }

                6 -> {
                    couponManagerSectionItems(
                        batches = batches,
                        coupons = coupons,
                        onCreateCoupon = onCreateCoupon,
                        onToggleCouponActive = onToggleCouponActive,
                        onDeleteCoupon = onDeleteCoupon
                    )
                }

                7 -> {
                    adminHelplineConfigItem(
                        helplineConfig = helplineConfig,
                        onSaveHelplineConfig = onSaveHelplineConfig
                    )
                    supportInboxSectionItems(
                        roleLabel = "Admin",
                        roleTag = "admin",
                        ticketsState = supportTicketsState,
                        selectedFilter = supportFilter,
                        onSelectFilter = { supportFilter = it },
                        onReplyTicket = onReplySupportTicket
                    )
                }

                else -> {
                    adminManagerActivitySectionItems(
                        batches = batches,
                        teamMembers = teamMembers,
                        cloudRoleGrants = cloudRoleGrants,
                        batchTeamAssignments = batchTeamAssignments,
                        managerActivityLogs = managerActivityLogs,
                        activityFilter = activityFilter,
                        onSelectActivityFilter = { activityFilter = it },
                        onRemoveStaffEverywhere = { email, memberId, batchId ->
                            staffRemovalTarget = AdminStaffRemovalTarget(
                                displayName = email,
                                email = email,
                                memberId = memberId,
                                batchId = batchId
                            )
                        }
                    )
                }
            }
        }
    }

    if (showAddDialog) {
        AddTeamMemberDialog(
            batches = batches,
            managedBatchIdsByOther = managedBatchIdsByOther,
            onDismiss = { showAddDialog = false },
            onAdd = { name, handle, dept, role, batchId, batchTitle ->
                onAddTeamMember(name, handle, dept, role, batchId, batchTitle)
                showAddDialog = false
            }
        )
    }

    val editingEmailMember = emailDialogMember
    if (editingEmailMember != null) {
        AuthorizeMemberEmailDialog(
            member = editingEmailMember,
            onDismiss = { emailDialogMember = null },
            onConfirm = { newEmail ->
                onAuthorizeMemberEmail(editingEmailMember.id, newEmail)
                emailDialogMember = null
            }
        )
    }

    val assigningMember = assignBatchDialogMember
    if (assigningMember != null) {
        val availableFreeBatches = batches.filter { b ->
            val holder = managedBatchIdsByOther[b.id]
            holder == null || holder == assigningMember.id
        }
        AssignBatchToManagerDialog(
            member = assigningMember,
            availableBatches = availableFreeBatches,
            onDismiss = { assignBatchDialogMember = null },
            onConfirm = { pickedBatch ->
                onAssignBatchManagerToBatch(assigningMember.id, pickedBatch)
                assignBatchDialogMember = null
            }
        )
    }

    val targetForDirective = directiveTarget
    if (targetForDirective != null) {
        var noteText by remember(targetForDirective) {
            mutableStateOf(targetForDirective.existingNote.ifBlank { "Irregular attendance / policy violation" })
        }
        AlertDialog(
            onDismissRequest = { directiveTarget = null },
            title = { Text("Authorize BM Student Removal") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Allow the Batch Manager of ${targetForDirective.batchTitle} to remove & block ${targetForDirective.student.displayName} (${targetForDirective.rollNumber.ifBlank { "Enrolled" }}).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = noteText,
                        onValueChange = { noteText = it },
                        label = { Text("Directive Note for Batch Manager") },
                        singleLine = false,
                        minLines = 2,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_removal_note_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onAuthorizeStudentRemoval(
                            targetForDirective.batchId,
                            targetForDirective.batchTitle,
                            targetForDirective.student,
                            targetForDirective.rollNumber,
                            true,
                            noteText
                        )
                        directiveTarget = null
                    },
                    modifier = Modifier.testTag("admin_confirm_removal_approval_btn")
                ) {
                    Text("Approve BM Removal")
                }
            },
            dismissButton = {
                TextButton(onClick = { directiveTarget = null }) { Text("Cancel") }
            }
        )
    }

    val targetForDeletion = deleteStudentTarget
    if (targetForDeletion != null) {
        var reasonText by remember(targetForDeletion) {
            mutableStateOf("Account deleted by Master Admin")
        }
        AlertDialog(
            onDismissRequest = { deleteStudentTarget = null },
            title = { Text("Delete Student ID Permanently?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "This permanently deletes ${targetForDeletion.displayName.ifBlank { "this student" }} (${targetForDeletion.email.ifBlank { targetForDeletion.userId }}) from all batches, test history, notes, and student directory records across the app.",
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
                            .testTag("admin_delete_student_reason_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteStudentId(targetForDeletion, reasonText)
                        deleteStudentTarget = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CoralAlert),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("admin_confirm_delete_student_btn")
                ) {
                    Text("Delete Student ID")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { deleteStudentTarget = null },
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("admin_cancel_delete_student_btn")
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    val inspectingStudent = inspectStudentTarget
    if (inspectingStudent != null) {
        AdminFullStudentInspectorDialog(
            student = inspectingStudent,
            allBatches = batches,
            restrictions = studentRestrictions,
            onDismiss = { inspectStudentTarget = null },
            onDeleteStudentId = {
                deleteStudentTarget = inspectingStudent
                inspectStudentTarget = null
            }
        )
    }

    val removingStaff = staffRemovalTarget
    if (removingStaff != null) {
        AlertDialog(
            onDismissRequest = { staffRemovalTarget = null },
            title = { Text("Remove ${removingStaff.displayName}?") },
            text = {
                Text(
                    text = if (removingStaff.batchId != null) {
                        "This removes ${removingStaff.email} from this batch and revokes their Teacher/Staff/Viewer access."
                    } else {
                        "This removes ${removingStaff.email.ifBlank { removingStaff.displayName }} from all staff rosters, batch assignments, and login access across the app."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onRemoveStaffEverywhere(
                            removingStaff.email,
                            removingStaff.memberId,
                            removingStaff.batchId
                        )
                        staffRemovalTarget = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CoralAlert),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("admin_confirm_remove_staff_btn")
                ) {
                    Text("Remove Staff")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { staffRemovalTarget = null },
                    modifier = Modifier.height(48.dp)
                ) {
                    Text("Cancel")
                }
            }
        )
    }
}

private data class AdminStaffRemovalTarget(
    val displayName: String,
    val email: String,
    val memberId: String,
    val batchId: String?
)

private data class AdminDirectiveDialogTarget(
    val batchId: String,
    val batchTitle: String,
    val student: StudentCloudRecord,
    val rollNumber: String,
    val existingNote: String
)

@Composable
private fun AdminRestrictionRow(
    restriction: CloudBatchStudentRestriction,
    onRevokeApproval: () -> Unit,
    onUnblock: () -> Unit,
    onBlockNow: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(12.dp),
        tonalElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("admin_restriction_row_${restriction.id}")
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${restriction.studentName} • ${restriction.batchTitle}",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = buildString {
                            if (restriction.rollNumber.isNotBlank()) append("Roll: ${restriction.rollNumber} • ")
                            append(restriction.studentEmail.ifBlank { restriction.studentUid })
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    color = if (restriction.blocked) {
                        CoralAlert.copy(alpha = 0.14f)
                    } else if (restriction.adminApprovedRemoval) {
                        AmberAccent.copy(alpha = 0.16f)
                    } else {
                        EmeraldSuccess.copy(alpha = 0.14f)
                    },
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = when {
                            restriction.blocked -> "BLOCKED"
                            restriction.adminApprovedRemoval -> "BM APPROVED"
                            else -> "ACTIVE"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = when {
                            restriction.blocked -> CoralAlert
                            restriction.adminApprovedRemoval -> AmberAccent
                            else -> EmeraldSuccess
                        },
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
            if (restriction.adminDirectiveNote.isNotBlank()) {
                Text(
                    text = "Directive: ${restriction.adminDirectiveNote}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (restriction.blocked) {
                    Button(
                        onClick = onUnblock,
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldSuccess),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("admin_unblock_${restriction.id}")
                    ) {
                        Icon(Icons.Filled.LockOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Unblock Student")
                    }
                } else {
                    if (restriction.adminApprovedRemoval) {
                        OutlinedButton(
                            onClick = onRevokeApproval,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            Text("Cancel Approval")
                        }
                    }
                    Button(
                        onClick = onBlockNow,
                        colors = ButtonDefaults.buttonColors(containerColor = CoralAlert),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Icon(Icons.Filled.Block, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Block Now")
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminStudentBatchRestrictionControls(
    student: StudentCloudRecord,
    allBatches: List<Batch>,
    restrictionsByBatchAndUid: Map<String, CloudBatchStudentRestriction>,
    onOpenAuthorizeDialog: (AdminDirectiveDialogTarget) -> Unit,
    onBlockOrUnblock: (batchId: String, batchTitle: String, rollNumber: String, block: Boolean, directiveNote: String) -> Unit,
    onDeleteStudentId: () -> Unit
) {
    val uid = student.userId.ifBlank { student.id }
    val rollEntries = remember(student, allBatches) {
        resolveDisplayRollsForStudent(student).map { entry ->
            val resolvedId = entry.batchId.ifBlank {
                allBatches.firstOrNull { it.title.equals(entry.batchTitle, ignoreCase = true) }?.id.orEmpty()
            }.ifBlank { entry.batchTitle }
            val resolvedTitle = entry.batchTitle.ifBlank {
                allBatches.firstOrNull { it.id == resolvedId }?.title ?: resolvedId
            }
            Triple(resolvedId, resolvedTitle, entry.rollNumber)
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (rollEntries.isNotEmpty()) {
            Text(
                text = "Batch Removal & Block Controls",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            rollEntries.forEach { (batchId, batchTitle, rollNo) ->
                val restriction = restrictionsByBatchAndUid["${batchId}__${uid}"]
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = batchTitle,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = when {
                                restriction?.blocked == true -> "Blocked (${restriction.blockedByRole})"
                                restriction?.adminApprovedRemoval == true -> "BM Removal Approved"
                                else -> if (rollNo.isNotBlank()) "Roll: $rollNo • Active" else "Active Enrollment"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = when {
                                restriction?.blocked == true -> CoralAlert
                                restriction?.adminApprovedRemoval == true -> AmberAccent
                                else -> EmeraldSuccess
                            }
                        )
                    }
                    if (restriction?.blocked == true) {
                        Button(
                            onClick = { onBlockOrUnblock(batchId, batchTitle, rollNo, false, "") },
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldSuccess),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("admin_dir_unblock_${batchId}_${uid}")
                        ) {
                            Text("Unblock")
                        }
                    } else {
                        if (restriction?.adminApprovedRemoval == true) {
                            OutlinedButton(
                                onClick = { onBlockOrUnblock(batchId, batchTitle, rollNo, false, "") },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.height(48.dp)
                            ) {
                                Text("Revoke BM")
                            }
                        } else {
                            OutlinedButton(
                                onClick = {
                                    onOpenAuthorizeDialog(
                                        AdminDirectiveDialogTarget(
                                            batchId = batchId,
                                            batchTitle = batchTitle,
                                            student = student,
                                            rollNumber = rollNo,
                                            existingNote = restriction?.adminDirectiveNote.orEmpty()
                                        )
                                    )
                                },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("admin_authorize_bm_${batchId}_${uid}")
                            ) {
                                Icon(Icons.Filled.GppGood, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Allow BM Remove")
                            }
                        }
                        Button(
                            onClick = { onBlockOrUnblock(batchId, batchTitle, rollNo, true, "Blocked by Master Admin") },
                            colors = ButtonDefaults.buttonColors(containerColor = CoralAlert),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("admin_dir_block_${batchId}_${uid}")
                        ) {
                            Text("Block")
                        }
                    }
                }
            }
        }

        OutlinedButton(
            onClick = onDeleteStudentId,
            colors = ButtonDefaults.outlinedButtonColors(contentColor = CoralAlert),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("admin_delete_student_${uid}")
        ) {
            Icon(Icons.Outlined.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Delete Student ID (Full Account)")
        }
    }
}

@Composable
private fun AdminBatchAssignmentCard(
    batch: Batch,
    teacher: TeamMemberEntity,
    assignedSubject: String,
    isAssigned: Boolean,
    onToggleGrant: (grant: Boolean, subject: String) -> Unit
) {
    var subjectText by remember(teacher.id, batch.id, assignedSubject) {
        mutableStateOf(assignedSubject)
    }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("admin_batch_card_${batch.id}")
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
                        text = "${batch.examGoal.label} • ${batch.subjects.joinToString(", ")}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    color = if (isAssigned) {
                        MaterialTheme.colorScheme.tertiaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    },
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        if (isAssigned) {
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = null,
                                tint = EmeraldSuccess,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                        }
                        Text(
                            text = if (isAssigned) "TEACHING ACCESS" else "NO ACCESS",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isAssigned) {
                                MaterialTheme.colorScheme.onTertiaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = subjectText,
                    onValueChange = { subjectText = it },
                    label = { Text("Subject in this batch") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )

                if (isAssigned) {
                    OutlinedButton(
                        onClick = { onToggleGrant(false, subjectText) },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = CoralAlert),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("admin_revoke_teach_${teacher.id}_${batch.id}")
                    ) {
                        Text("Remove")
                    }
                } else {
                    Button(
                        onClick = { onToggleGrant(true, subjectText) },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("admin_grant_teach_${teacher.id}_${batch.id}")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Allow Teach")
                    }
                }
            }
        }
    }
}

@Composable
private fun TeamMemberRoleCard(
    member: TeamMemberEntity,
    cloudGrant: RoleGrant?,
    assignedBatchCount: Int,
    hiredByManagerEmail: String = "",
    onAuthorizeEmail: () -> Unit,
    onSelectRole: (StaffRole) -> Unit,
    onAssignBatch: () -> Unit,
    onManageBatches: () -> Unit,
    onRemove: () -> Unit
) {
    val currentRole = StaffRole.fromRaw(member.role)
    val hasCloudGrant = cloudGrant != null && StaffRole.fromRaw(cloudGrant.role) != StaffRole.INACTIVE

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("admin_member_card_${member.id}")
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
                        text = member.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${member.subjectOrDept} • ${member.handle}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (hiredByManagerEmail.isNotBlank()) {
                        Text(
                            text = "Hired by Batch Manager: $hiredByManagerEmail",
                            style = MaterialTheme.typography.labelSmall,
                            color = IndigoPrimary
                        )
                    }
                }

                Surface(
                    color = when (currentRole) {
                        StaffRole.TEACHER -> MaterialTheme.colorScheme.primaryContainer
                        StaffRole.STAFF -> MaterialTheme.colorScheme.secondaryContainer
                        StaffRole.TEACHER_AND_STAFF -> MaterialTheme.colorScheme.tertiaryContainer
                        StaffRole.BATCH_MANAGER -> EmeraldSuccess.copy(alpha = 0.16f)
                        StaffRole.STUDENT_DATA_VIEWER -> AmberAccent.copy(alpha = 0.18f)
                        StaffRole.INACTIVE -> MaterialTheme.colorScheme.errorContainer
                    },
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = currentRole.label.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = if (hasCloudGrant) {
                        EmeraldSuccess.copy(alpha = 0.14f)
                    } else {
                        AmberAccent.copy(alpha = 0.14f)
                    },
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = when {
                            hasCloudGrant -> "Google Login Active"
                            cloudGrant != null -> "Cloud Access Suspended"
                            else -> "Demo Only — Set Google Email"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = if (hasCloudGrant) EmeraldSuccess else AmberAccent,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }

                TextButton(
                    onClick = onAuthorizeEmail,
                    modifier = Modifier.testTag("admin_set_email_${member.id}")
                ) {
                    Text(if (hasCloudGrant) "Change Email" else "Authorize Email")
                }
            }

            Text(
                text = "Assign Role",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(StaffRole.entries) { roleOption ->
                    FilterChip(
                        selected = currentRole == roleOption,
                        onClick = { onSelectRole(roleOption) },
                        label = { Text(roleOption.shortLabel) },
                        modifier = Modifier.testTag("admin_role_${member.id}_${roleOption.name}")
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                when {
                    currentRole.isBatchManager -> {
                        TextButton(
                            onClick = onAssignBatch,
                            modifier = Modifier.testTag("admin_assign_bm_batch_${member.id}")
                        ) {
                            Text(
                                text = "Manages (1:1): ${member.managedBatchTitle.ifBlank { "Unassigned • Pick Batch" }}"
                            )
                        }
                    }
                    currentRole.canTeach -> {
                        TextButton(
                            onClick = onManageBatches,
                            modifier = Modifier.testTag("admin_manage_batches_${member.id}")
                        ) {
                            val scopeSuffix = if (member.managedBatchTitle.isNotBlank()) " (${member.managedBatchTitle})" else ""
                            Text("Assigned Batches: $assignedBatchCount$scopeSuffix • Edit")
                        }
                    }
                    else -> {
                        Text(
                            text = when {
                                currentRole.canViewStudentDataOnly ->
                                    "Student Data Only: ${member.managedBatchTitle.ifBlank { "Assigned Batch" }}"
                                currentRole.hasStaffAccess && member.managedBatchTitle.isNotBlank() ->
                                    "Staff for ${member.managedBatchTitle} only"
                                currentRole.hasStaffAccess ->
                                    "Operations & Batch Desk Access"
                                else ->
                                    "Account Suspended"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                IconButton(
                    onClick = onRemove,
                    modifier = Modifier.testTag("admin_delete_member_${member.id}")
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
private fun AddTeamMemberDialog(
    batches: List<Batch>,
    managedBatchIdsByOther: Map<String, String>,
    onDismiss: () -> Unit,
    onAdd: (
        name: String,
        handle: String,
        subjectOrDept: String,
        role: StaffRole,
        managedBatchId: String,
        managedBatchTitle: String
    ) -> Unit
) {
    val freeBatches = remember(batches, managedBatchIdsByOther) {
        batches.filter { !managedBatchIdsByOther.containsKey(it.id) }
    }
    var name by remember { mutableStateOf("") }
    var handle by remember { mutableStateOf("") }
    var subjectOrDept by remember { mutableStateOf("") }
    var selectedRole by remember { mutableStateOf(StaffRole.TEACHER) }
    var selectedBatchId by remember(freeBatches) { mutableStateOf(freeBatches.firstOrNull()?.id.orEmpty()) }
    var selectedViewerBatchId by remember(batches) { mutableStateOf(batches.firstOrNull()?.id.orEmpty()) }
    var batchSearchQuery by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val filteredFreeBatches = remember(freeBatches, batchSearchQuery) {
        filterBatchesByQuery(freeBatches, batchSearchQuery)
    }
    val filteredAllBatches = remember(batches, batchSearchQuery) {
        filterBatchesByQuery(batches, batchSearchQuery)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Authorize Employee / Manager") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Only the verified Google email you enter below can log into their assigned app.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Full Name (e.g. Vikram Sir)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_new_member_name")
                )
                OutlinedTextField(
                    value = handle,
                    onValueChange = { handle = it },
                    label = { Text("Authorized Google Email (required)") },
                    placeholder = { Text("employee@gmail.com") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_new_member_email")
                )
                OutlinedTextField(
                    value = subjectOrDept,
                    onValueChange = { subjectOrDept = it },
                    label = { Text("Subject / Department (e.g. Batch Manager / Physics)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Select Role", style = MaterialTheme.typography.labelLarge)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(
                        listOf(
                            StaffRole.BATCH_MANAGER,
                            StaffRole.TEACHER,
                            StaffRole.STAFF,
                            StaffRole.TEACHER_AND_STAFF,
                            StaffRole.STUDENT_DATA_VIEWER
                        )
                    ) { r ->
                        FilterChip(
                            selected = selectedRole == r,
                            onClick = {
                                selectedRole = r
                                batchSearchQuery = ""
                            },
                            label = { Text(r.shortLabel) }
                        )
                    }
                }
                if (selectedRole == StaffRole.BATCH_MANAGER) {
                    Text(
                        text = "Assign 1 Batch (1 Batch Manager = 1 Batch)",
                        style = MaterialTheme.typography.labelLarge
                    )
                    if (freeBatches.isEmpty()) {
                        Text(
                            text = "All batches already have a Batch Manager. Launch a new batch in Courses tab or reassign one.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    } else {
                        AdminBatchSearchField(
                            query = batchSearchQuery,
                            onQueryChange = { batchSearchQuery = it },
                            placeholder = "Search batch name, exam, or ID...",
                            testTag = "admin_add_member_batch_search"
                        )
                        AdminSearchableBatchPickerList(
                            batches = filteredFreeBatches,
                            selectedBatchId = selectedBatchId,
                            emptyMessage = "No free batch matches \"${batchSearchQuery.trim()}\".",
                            itemTagPrefix = "admin_add_bm_batch_item",
                            maxHeightDp = 170,
                            onSelect = { selectedBatchId = it.id }
                        )
                        val pickedLabel = freeBatches.firstOrNull { it.id == selectedBatchId }?.title
                        if (!pickedLabel.isNullOrBlank()) {
                            Text(
                                text = "Selected: $pickedLabel",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                } else if (selectedRole == StaffRole.STUDENT_DATA_VIEWER) {
                    Text(
                        text = "Assign 1 Batch for Read-Only Student Data View",
                        style = MaterialTheme.typography.labelLarge
                    )
                    if (batches.isEmpty()) {
                        Text(
                            text = "Launch a batch first before adding a Student Data Viewer.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    } else {
                        AdminBatchSearchField(
                            query = batchSearchQuery,
                            onQueryChange = { batchSearchQuery = it },
                            placeholder = "Search batch name, exam, or ID...",
                            testTag = "admin_add_viewer_batch_search"
                        )
                        AdminSearchableBatchPickerList(
                            batches = filteredAllBatches,
                            selectedBatchId = selectedViewerBatchId,
                            emptyMessage = "No batch matches \"${batchSearchQuery.trim()}\".",
                            itemTagPrefix = "admin_add_viewer_batch_item",
                            maxHeightDp = 170,
                            onSelect = { selectedViewerBatchId = it.id }
                        )
                        val pickedLabel = batches.firstOrNull { it.id == selectedViewerBatchId }?.title
                        if (!pickedLabel.isNullOrBlank()) {
                            Text(
                                text = "Selected: $pickedLabel",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
                if (error != null) {
                    Text(
                        text = error ?: "",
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
                    val cleanEmail = handle.trim().lowercase()
                    val pickedBatch = when (selectedRole) {
                        StaffRole.BATCH_MANAGER -> freeBatches.firstOrNull { it.id == selectedBatchId }
                        StaffRole.STUDENT_DATA_VIEWER -> batches.firstOrNull { it.id == selectedViewerBatchId }
                        else -> null
                    }
                    when {
                        cleanName.isEmpty() -> error = "Enter a name first."
                        !isValidAuthorizedEmail(cleanEmail) ->
                            error = "Enter a valid Google email (e.g. employee@gmail.com)."
                        selectedRole == StaffRole.BATCH_MANAGER && pickedBatch == null ->
                            error = "Select 1 unassigned batch for this Batch Manager."
                        selectedRole == StaffRole.STUDENT_DATA_VIEWER && pickedBatch == null ->
                            error = "Select 1 batch for this Student Data Viewer."
                        else -> onAdd(
                            cleanName,
                            cleanEmail,
                            subjectOrDept,
                            selectedRole,
                            pickedBatch?.id.orEmpty(),
                            pickedBatch?.title.orEmpty()
                        )
                    }
                },
                modifier = Modifier.testTag("admin_confirm_add_member")
            ) {
                Text("Authorize & Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun AssignBatchToManagerDialog(
    member: TeamMemberEntity,
    availableBatches: List<Batch>,
    onDismiss: () -> Unit,
    onConfirm: (Batch) -> Unit
) {
    var selectedId by remember(member.id, availableBatches) {
        mutableStateOf(
            member.managedBatchId.takeIf { id -> availableBatches.any { it.id == id } }
                ?: availableBatches.firstOrNull()?.id.orEmpty()
        )
    }
    var searchQuery by remember(member.id) { mutableStateOf("") }
    val filteredBatches = remember(availableBatches, searchQuery) {
        filterBatchesByQuery(availableBatches, searchQuery)
    }
    val picked = availableBatches.firstOrNull { it.id == selectedId }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Assign 1 Batch to ${member.name}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "1 Batch Manager = 1 Batch. ${member.name} will hire Teachers/Staff and send notifications only for this batch.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (availableBatches.isEmpty()) {
                    Text(
                        text = "No free batch available. Every existing batch already has a Batch Manager.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                } else {
                    AdminBatchSearchField(
                        query = searchQuery,
                        onQueryChange = { searchQuery = it },
                        placeholder = "Search batch name, exam, or ID...",
                        testTag = "admin_assign_bm_batch_search"
                    )
                    Text(
                        text = "Showing ${filteredBatches.size} of ${availableBatches.size} available batches",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    AdminSearchableBatchPickerList(
                        batches = filteredBatches,
                        selectedBatchId = selectedId,
                        emptyMessage = "No batch matches \"${searchQuery.trim()}\".",
                        itemTagPrefix = "admin_assign_bm_batch_item",
                        maxHeightDp = 220,
                        onSelect = { selectedId = it.id }
                    )
                    if (picked != null) {
                        Text(
                            text = "Selected: ${picked.title}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = picked != null,
                onClick = { if (picked != null) onConfirm(picked) },
                modifier = Modifier.testTag("admin_assign_bm_confirm_btn")
            ) {
                Text("Assign Batch")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

private fun filterBatchesByQuery(batches: List<Batch>, query: String): List<Batch> {
    val clean = query.trim().lowercase()
    if (clean.isEmpty()) return batches
    return batches.filter { batch ->
        batch.title.lowercase().contains(clean) ||
            batch.subtitle.lowercase().contains(clean) ||
            batch.id.lowercase().contains(clean) ||
            batch.examGoal.label.lowercase().contains(clean) ||
            batch.tagLabel.lowercase().contains(clean) ||
            batch.subjects.any { it.lowercase().contains(clean) }
    }
}

@Composable
private fun AdminBatchSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    testTag: String
) {
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        placeholder = { Text(placeholder) },
        leadingIcon = {
            Icon(
                imageVector = Icons.Filled.Search,
                contentDescription = "Search batches"
            )
        },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(onClick = { onQueryChange("") }) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Clear batch search"
                    )
                }
            }
        },
        singleLine = true,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag)
    )
}

@Composable
private fun AdminSearchableBatchPickerList(
    batches: List<Batch>,
    selectedBatchId: String,
    emptyMessage: String,
    itemTagPrefix: String,
    maxHeightDp: Int,
    onSelect: (Batch) -> Unit
) {
    if (batches.isEmpty()) {
        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = emptyMessage,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(12.dp)
            )
        }
    } else {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = maxHeightDp.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items(batches, key = { it.id }) { batch ->
                val isSelected = selectedBatchId == batch.id
                Surface(
                    color = if (isSelected) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                    },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clickable { onSelect(batch) }
                        .testTag("${itemTagPrefix}_${batch.id}")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = batch.title,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                }
                            )
                            Text(
                                text = "${batch.examGoal.label} • ${batch.priceTag}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                        if (isSelected) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = "Selected batch",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AuthorizeMemberEmailDialog(
    member: TeamMemberEntity,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var email by remember(member.id) {
        mutableStateOf(
            if (member.handle.endsWith("@kolistefre.edu", ignoreCase = true)) "" else member.handle
        )
    }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Authorize Google Email") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Set the exact Google email for ${member.name} to access their ${StaffRole.fromRaw(member.role).label} panel.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text("Google Email") },
                    placeholder = { Text("faculty@gmail.com") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (error != null) {
                    Text(
                        text = error ?: "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val clean = email.trim().lowercase()
                    if (!isValidAuthorizedEmail(clean)) {
                        error = "Enter a valid Google email (e.g. faculty@gmail.com)."
                    } else {
                        onConfirm(clean)
                    }
                }
            ) {
                Text("Authorize Email")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
