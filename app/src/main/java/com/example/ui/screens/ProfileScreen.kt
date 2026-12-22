package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.PlayCircleFilled
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.School
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.GatewayConfigStatus
import com.example.model.Batch
import com.example.model.BatchEnrollment
import com.example.model.ExamGoal
import com.example.model.Lecture
import com.example.model.LectureProgress
import com.example.model.PaymentStatus
import com.example.model.PaymentTransactionEntity
import com.example.model.QuizAttempt
import com.example.model.StudentProfile
import com.example.model.StudyNote
import com.example.model.UiState
import com.example.model.formatBatchRollNumber
import com.example.ui.components.StatTile
import com.example.ui.components.formatWatchTimeReadable
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.IndigoPrimary
import com.example.ui.theme.JetBrainsMono
import kotlin.math.abs

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileScreen(
    accountEmail: String,
    batches: List<Batch>,
    profileState: UiState<StudentProfile?>,
    enrollmentsState: UiState<List<BatchEnrollment>>,
    lectureProgressState: UiState<List<LectureProgress>>,
    quizAttemptsState: UiState<List<QuizAttempt>>,
    studyNotesState: UiState<List<StudyNote>>,
    paymentTransactions: List<PaymentTransactionEntity>,
    gatewayConfigStatus: GatewayConfigStatus,
    onUpdateStudentDetails: (displayName: String, phoneNumber: String, address: String) -> Unit,
    onSelectGoal: (ExamGoal) -> Unit,
    onOpenLecture: (Lecture) -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier,
    onDeleteAccount: (() -> Unit)? = null,
    isDeletingAccount: Boolean = false
) {
    val profile = (profileState as? UiState.Success)?.data
    val displayName = profile?.displayName ?: "Champion"
    val phoneNumber = profile?.phoneNumber.orEmpty()
    val address = profile?.address.orEmpty()
    val selectedGoal = ExamGoal.fromRaw(profile?.examGoal)

    val enrollments = (enrollmentsState as? UiState.Success)?.data.orEmpty()
    val progressList = (lectureProgressState as? UiState.Success)?.data.orEmpty()
    val attempts = (quizAttemptsState as? UiState.Success)?.data.orEmpty()
    val notes = (studyNotesState as? UiState.Success)?.data.orEmpty()
    val totalWatchSeconds = progressList.sumOf { it.watchedSeconds.coerceAtLeast(0L) }

    var showEditNameDialog by remember { mutableStateOf(false) }
    var showDeleteAccountDialog by remember { mutableStateOf(false) }

    val allLecturesById = remember(batches) { batches.flatMap { it.lectures }.associateBy { it.id } }
    val bookmarkedLectures = progressList
        .filter { it.bookmarked }
        .mapNotNull { allLecturesById[it.lectureId] }

    val avgAccuracy = if (attempts.isEmpty()) {
        "—"
    } else {
        val totalCorrect = attempts.sumOf { it.correctCount }
        val totalQ = attempts.sumOf { it.totalQuestions }.coerceAtLeast(1L)
        "${((totalCorrect * 100L) / totalQ)}%"
    }

    val initials = displayName
        .split(" ")
        .filter { it.isNotBlank() }
        .take(2)
        .joinToString("") { it.first().uppercaseChar().toString() }
        .ifBlank { "KS" }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 840.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            item {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(58.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = initials,
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                }
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(
                                    text = displayName,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Text(
                                    text = "Target: ${selectedGoal.label}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = if (accountEmail.isNotBlank()) accountEmail else "Google Signed-In Student",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f)
                                )
                                if (enrollments.isNotEmpty()) {
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.padding(top = 4.dp)
                                    ) {
                                        enrollments.forEach { en ->
                                            val resolvedRoll = en.rollNumber.ifBlank {
                                                val seq = (abs("${en.batchId}:${en.batchTitle}".hashCode()) % 8999) + 1000L
                                                formatBatchRollNumber(en.batchTitle, seq)
                                            }
                                            Surface(
                                                color = IndigoPrimary.copy(alpha = 0.16f),
                                                shape = RoundedCornerShape(8.dp)
                                            ) {
                                                Text(
                                                    text = "Roll No: $resolvedRoll",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontFamily = JetBrainsMono,
                                                    fontWeight = FontWeight.Bold,
                                                    color = IndigoPrimary,
                                                    modifier = Modifier
                                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                                        .testTag("profile_header_roll_${en.batchId}")
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        IconButton(
                            onClick = { showEditNameDialog = true },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("edit_profile_name_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Edit,
                                contentDescription = "Edit name",
                                tint = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Exam Target Preference",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(ExamGoal.entries) { goal ->
                            FilterChip(
                                selected = goal == selectedGoal,
                                onClick = { onSelectGoal(goal) },
                                label = { Text(goal.label) }
                            )
                        }
                    }
                }
            }

            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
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
                            Text(
                                text = "Student Contact & Watch Time",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            TextButton(
                                onClick = { showEditNameDialog = true },
                                modifier = Modifier.testTag("edit_contact_details_btn")
                            ) {
                                Text(
                                    if (phoneNumber.isBlank() || address.isBlank()) "Complete Details"
                                    else "Edit"
                                )
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Phone,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = phoneNumber.ifBlank { "Add your Phone / WhatsApp number" },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (phoneNumber.isBlank()) {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                }
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.LocationOn,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = address.ifBlank { "Add your City / Address" },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (address.isBlank()) {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                }
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Schedule,
                                contentDescription = null,
                                tint = EmeraldSuccess,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Total Watch Time: ${formatWatchTimeReadable(totalWatchSeconds)} • Synced to School Records",
                                style = MaterialTheme.typography.labelMedium,
                                color = EmeraldSuccess
                            )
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
                        icon = Icons.Filled.School,
                        label = "Batches",
                        value = "${enrollments.size}",
                        accentColor = IndigoPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    StatTile(
                        icon = Icons.Filled.EmojiEvents,
                        label = "Accuracy",
                        value = avgAccuracy,
                        accentColor = EmeraldSuccess,
                        modifier = Modifier.weight(1f)
                    )
                    StatTile(
                        icon = Icons.Filled.Bookmark,
                        label = "Notes",
                        value = "${notes.size}",
                        accentColor = AmberAccent,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            if (enrollments.isNotEmpty()) {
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
                            Text(
                                text = "My Enrolled Batches & Roll Numbers",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            enrollments.forEach { enrollment ->
                                Surface(
                                    color = IndigoPrimary.copy(alpha = 0.08f),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("profile_roll_${enrollment.batchId}")
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = enrollment.batchTitle,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = "Active Student • ${enrollment.examCategory}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Surface(
                                            color = IndigoPrimary.copy(alpha = 0.14f),
                                            shape = RoundedCornerShape(8.dp)
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.Badge,
                                                    contentDescription = "Batch Roll Number",
                                                    tint = IndigoPrimary,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                                val resolvedRoll = enrollment.rollNumber.ifBlank {
                                                    val seq = (abs("${enrollment.batchId}:${enrollment.batchTitle}".hashCode()) % 8999) + 1000L
                                                    formatBatchRollNumber(enrollment.batchTitle, seq)
                                                }
                                                Text(
                                                    text = resolvedRoll,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontFamily = JetBrainsMono,
                                                    fontWeight = FontWeight.Bold,
                                                    color = IndigoPrimary
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (bookmarkedLectures.isNotEmpty()) {
                item {
                    Text(
                        text = "Saved Lectures",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
                items(bookmarkedLectures, key = { it.id }) { lecture ->
                    val isEnrolledInBatch = enrollments.any { it.batchId == lecture.batchId }
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenLecture(lecture) }
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = if (isEnrolledInBatch) {
                                    Icons.Filled.PlayCircleFilled
                                } else {
                                    Icons.Filled.Lock
                                },
                                contentDescription = null,
                                tint = if (isEnrolledInBatch) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = lecture.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (isEnrolledInBatch) {
                                        "${lecture.subject} • ${lecture.instructor}"
                                    } else {
                                        "${lecture.subject} • Enroll in batch to watch"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "My Payment Receipts",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Surface(
                            color = IndigoPrimary.copy(alpha = 0.12f),
                            shape = RoundedCornerShape(50)
                        ) {
                            Text(
                                text = "Private to You",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = IndigoPrimary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    if (paymentTransactions.isEmpty()) {
                        Card(
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.ReceiptLong,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Column {
                                    Text(
                                        text = "No receipts for this account yet",
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    Text(
                                        text = "Your own batch purchase receipts will appear here securely. Other students' transactions are never visible.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (paymentTransactions.isNotEmpty()) {
                items(paymentTransactions, key = { it.id }) { tx ->
                    val status = PaymentStatus.fromRaw(tx.status)
                    val statusColor = when (status) {
                        PaymentStatus.SUCCESS -> EmeraldSuccess
                        PaymentStatus.FAILED -> CoralAlert
                        PaymentStatus.VERIFICATION_PENDING, PaymentStatus.CREATED -> AmberAccent
                    }
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = if (status == PaymentStatus.SUCCESS) {
                                        Icons.Filled.CheckCircle
                                    } else {
                                        Icons.Filled.ErrorOutline
                                    },
                                    contentDescription = null,
                                    tint = statusColor
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = tx.batchTitle,
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    Text(
                                        text = tx.message,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (tx.orderId.isNotBlank()) {
                                        Text(
                                            text = "Order: ${tx.orderId}",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontFamily = JetBrainsMono,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "₹${tx.amountPaise / 100L}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontFamily = JetBrainsMono,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = status.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = statusColor
                                )
                            }
                        }
                    }
                }
            }

            item {
                OutlinedButton(
                    onClick = onSignOut,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("sign_out_btn")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Logout,
                        contentDescription = "Sign out of Google account",
                        tint = CoralAlert,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Sign Out from Kolistefre AI School",
                        color = CoralAlert,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            if (onDeleteAccount != null) {
                item {
                    OutlinedButton(
                        enabled = !isDeletingAccount,
                        onClick = { showDeleteAccountDialog = true },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("delete_account_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.DeleteForever,
                            contentDescription = "Delete account and personal data",
                            tint = CoralAlert,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isDeletingAccount) "Deleting Account & Data..." else "Delete Account & Data",
                            color = CoralAlert,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }

    if (showDeleteAccountDialog && onDeleteAccount != null) {
        AlertDialog(
            onDismissRequest = { if (!isDeletingAccount) showDeleteAccountDialog = false },
            title = { Text("Delete Account & Data?") },
            text = {
                Text(
                    text = "This permanently deletes your Kolistefre AI School profile, contact details, enrolled batch records & Roll Numbers, lecture progress, notes, and test attempts from this device and cloud.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    enabled = !isDeletingAccount,
                    onClick = {
                        showDeleteAccountDialog = false
                        onDeleteAccount()
                    },
                    modifier = Modifier.testTag("confirm_delete_account_btn")
                ) {
                    Text("Delete Permanently")
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !isDeletingAccount,
                    onClick = { showDeleteAccountDialog = false }
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showEditNameDialog) {
        var nameInput by remember(displayName) { mutableStateOf(displayName) }
        var phoneInput by remember(phoneNumber) { mutableStateOf(phoneNumber) }
        var addressInput by remember(address) { mutableStateOf(address) }
        AlertDialog(
            onDismissRequest = { showEditNameDialog = false },
            title = { Text("Student Profile & Contact") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { if (it.length <= 80) nameInput = it },
                        label = { Text("Full Name") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("student_name_input")
                    )
                    OutlinedTextField(
                        value = phoneInput,
                        onValueChange = { if (it.length <= 24) phoneInput = it },
                        label = { Text("Phone / WhatsApp Number") },
                        placeholder = { Text("+91 9876543210") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("student_phone_input")
                    )
                    OutlinedTextField(
                        value = addressInput,
                        onValueChange = { if (it.length <= 240) addressInput = it },
                        label = { Text("City / Full Address") },
                        placeholder = { Text("House/Street, City, State") },
                        minLines = 2,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("student_address_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateStudentDetails(nameInput, phoneInput, addressInput)
                        showEditNameDialog = false
                    },
                    modifier = Modifier.testTag("save_student_details_btn")
                ) {
                    Text("Save & Sync")
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditNameDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}
