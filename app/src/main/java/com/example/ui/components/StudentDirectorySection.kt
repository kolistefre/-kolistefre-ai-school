package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.StudentCloudRecord
import com.example.model.BatchRollDisplay
import com.example.model.ExamGoal
import com.example.model.UiState
import com.example.model.decodeBatchRollEntry
import com.example.model.formatBatchRollNumber
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.IndigoPrimary
import com.example.ui.theme.JetBrainsMono
import kotlin.math.abs

fun formatWatchTimeReadable(totalSeconds: Long): String {
    val safe = totalSeconds.coerceAtLeast(0L)
    val hours = safe / 3600L
    val mins = (safe % 3600L) / 60L
    val secs = safe % 60L
    return when {
        hours > 0L -> "${hours}h ${mins}m"
        mins > 0L -> "${mins}m ${secs}s"
        else -> "${secs}s"
    }
}

fun resolveDisplayRollsForStudent(student: StudentCloudRecord): List<BatchRollDisplay> {
    val parsed = student.batchRollNumbers.mapNotNull(::decodeBatchRollEntry)
    val result = parsed.toMutableList()
    val seedUid = student.userId.ifBlank { student.id }.ifBlank { student.email.ifBlank { "student" } }

    if (student.enrolledBatchIds.isNotEmpty()) {
        student.enrolledBatchIds.forEachIndexed { idx, bId ->
            val cleanId = bId.trim()
            if (cleanId.isEmpty()) return@forEachIndexed
            val title = student.enrolledBatches.getOrNull(idx)?.trim().orEmpty().ifBlank { cleanId }
            val alreadyPresent = result.any {
                (it.batchId.isNotBlank() && it.batchId == cleanId) ||
                    (it.batchTitle.isNotBlank() && it.batchTitle.equals(title, ignoreCase = true))
            }
            if (!alreadyPresent) {
                val seq = (abs("$seedUid:$cleanId".hashCode()) % 8999) + 1000L
                result += BatchRollDisplay(
                    batchId = cleanId,
                    batchTitle = title,
                    rollNumber = formatBatchRollNumber(title, seq)
                )
            }
        }
    } else if (student.enrolledBatches.isNotEmpty()) {
        student.enrolledBatches.forEach { rawTitle ->
            val title = rawTitle.trim()
            if (title.isEmpty()) return@forEach
            val alreadyPresent = result.any { it.batchTitle.equals(title, ignoreCase = true) }
            if (!alreadyPresent) {
                val seq = (abs("$seedUid:$title".hashCode()) % 8999) + 1000L
                result += BatchRollDisplay(
                    batchId = "",
                    batchTitle = title,
                    rollNumber = formatBatchRollNumber(title, seq)
                )
            }
        }
    }
    return result.distinctBy { "${it.batchId}_${it.rollNumber}" }
}

fun LazyListScope.studentDirectorySectionItems(
    roleTag: String,
    studentDirectoryState: UiState<List<StudentCloudRecord>>,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    batchRestrictionContent: (@Composable (StudentCloudRecord) -> Unit)? = null,
    onInspectStudent: ((StudentCloudRecord) -> Unit)? = null
) {
    when (studentDirectoryState) {
        is UiState.Loading -> {
            item(key = "${roleTag}_students_loading") {
                LoadingStateView(message = "Syncing live student records from cloud...")
            }
        }

        is UiState.Error -> {
            item(key = "${roleTag}_students_error") {
                ErrorBanner(message = studentDirectoryState.message)
            }
        }

        is UiState.Success -> {
            val allStudents = studentDirectoryState.data
            val totalWatchSeconds = allStudents.sumOf { it.totalWatchSeconds.coerceAtLeast(0L) }
            val totalTests = allStudents.sumOf { it.testsAttempted.coerceAtLeast(0) }
            val cleanQuery = searchQuery.trim().lowercase()
            val normalizedRollQuery = cleanQuery.replace("-", "").replace(" ", "")
            val filtered = if (cleanQuery.isEmpty()) {
                allStudents
            } else {
                allStudents.filter { s ->
                    val resolvedRolls = resolveDisplayRollsForStudent(s)
                    s.displayName.lowercase().contains(cleanQuery) ||
                        s.email.lowercase().contains(cleanQuery) ||
                        s.phoneNumber.lowercase().contains(cleanQuery) ||
                        s.address.lowercase().contains(cleanQuery) ||
                        s.enrolledBatches.any { it.lowercase().contains(cleanQuery) } ||
                        s.batchRollNumbers.any { it.lowercase().contains(cleanQuery) } ||
                        resolvedRolls.any { entry ->
                            entry.rollNumber.lowercase().contains(cleanQuery) ||
                                (normalizedRollQuery.isNotEmpty() &&
                                    entry.rollNumber.lowercase().replace("-", "").contains(normalizedRollQuery)) ||
                                entry.batchTitle.lowercase().contains(cleanQuery)
                        }
                }
            }

            item(key = "${roleTag}_students_kpis") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StatTile(
                        icon = Icons.Filled.People,
                        label = "Students",
                        value = "${allStudents.size}",
                        accentColor = IndigoPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    StatTile(
                        icon = Icons.Filled.Schedule,
                        label = "Watch Time",
                        value = formatWatchTimeReadable(totalWatchSeconds),
                        accentColor = EmeraldSuccess,
                        modifier = Modifier.weight(1f)
                    )
                    StatTile(
                        icon = Icons.Filled.Quiz,
                        label = "Tests Taken",
                        value = "$totalTests",
                        accentColor = AmberAccent,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            item(key = "${roleTag}_students_search") {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchQueryChange,
                    leadingIcon = {
                        Icon(imageVector = Icons.Filled.Search, contentDescription = null)
                    },
                    label = { Text("Search Roll No., name, email, phone, or batch") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("${roleTag}_student_search_input")
                )
            }

            if (filtered.isEmpty()) {
                item(key = "${roleTag}_students_empty") {
                    EmptyStateCard(
                        icon = Icons.Filled.People,
                        title = if (allStudents.isEmpty()) {
                            "No cloud student records synced yet"
                        } else {
                            "No matching students"
                        },
                        subtitle = if (allStudents.isEmpty()) {
                            "When students enroll in a batch, update their phone/address, watch lectures, or take tests, their Roll No. and records appear here automatically."
                        } else {
                            "Try searching with a different Roll No. (e.g. KS-LAK-0001), student name, email, phone, or batch."
                        }
                    )
                }
            } else {
                items(
                    items = filtered,
                    key = { "${roleTag}_student_${it.userId.ifBlank { it.id }}" }
                ) { student ->
                    StudentCloudRecordCard(
                        student = student,
                        roleTag = roleTag,
                        restrictionContent = batchRestrictionContent,
                        onInspectStudent = onInspectStudent
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StudentCloudRecordCard(
    student: StudentCloudRecord,
    roleTag: String,
    restrictionContent: (@Composable (StudentCloudRecord) -> Unit)? = null,
    onInspectStudent: ((StudentCloudRecord) -> Unit)? = null
) {
    val goalLabel = ExamGoal.fromRaw(student.examGoal).label
    val displayRolls = resolveDisplayRollsForStudent(student)
    val accuracyText = if (student.totalQuestionsAttempted > 0) {
        val pct = ((student.totalCorrectAnswers * 100) / student.totalQuestionsAttempted).coerceIn(0, 100)
        "$pct%"
    } else {
        "—"
    }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("${roleTag}_student_card_${student.userId.ifBlank { student.id }}")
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
                        text = student.displayName.ifBlank { "Student" },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Goal: $goalLabel • ${student.enrolledBatchCount} active batch(es)",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Surface(
                    color = EmeraldSuccess.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(50)
                ) {
                    Text(
                        text = formatWatchTimeReadable(student.totalWatchSeconds),
                        style = MaterialTheme.typography.labelMedium,
                        fontFamily = JetBrainsMono,
                        fontWeight = FontWeight.Bold,
                        color = EmeraldSuccess,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            if (displayRolls.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.testTag("${roleTag}_student_roll_${student.userId.ifBlank { student.id }}")
                ) {
                    displayRolls.forEach { rollEntry ->
                        Surface(
                            color = IndigoPrimary.copy(alpha = 0.12f),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Badge,
                                    contentDescription = "Batch Roll Number",
                                    tint = IndigoPrimary,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = if (rollEntry.batchTitle.isNotBlank()) {
                                        "${rollEntry.batchTitle}: ${rollEntry.rollNumber}"
                                    } else {
                                        "Roll No: ${rollEntry.rollNumber}"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = JetBrainsMono,
                                    fontWeight = FontWeight.Bold,
                                    color = IndigoPrimary
                                )
                            }
                        }
                    }
                }
            } else {
                Text(
                    text = "Roll No: Pending batch enrollment",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                StudentContactLine(
                    icon = Icons.Filled.Email,
                    text = student.email.ifBlank { "Email unavailable" },
                    isMuted = student.email.isBlank()
                )
                StudentContactLine(
                    icon = Icons.Filled.Phone,
                    text = student.phoneNumber.ifBlank { "Phone not added by student yet" },
                    isMuted = student.phoneNumber.isBlank()
                )
                StudentContactLine(
                    icon = Icons.Filled.LocationOn,
                    text = student.address.ifBlank { "Address not added by student yet" },
                    isMuted = student.address.isBlank()
                )
            }

            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = if (student.enrolledBatches.isEmpty()) {
                            "Batches: Not enrolled yet"
                        } else {
                            "Batches: ${student.enrolledBatches.joinToString(", ")}"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Watch: ${formatWatchTimeReadable(student.totalWatchSeconds)} • ${student.completedLectures} lectures",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = JetBrainsMono,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Accuracy: $accuracyText",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = JetBrainsMono,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    Text(
                        text = if (student.testsAttempted > 0) {
                            "Tests (${student.testsAttempted}): Latest ${student.latestTestTitle} — ${student.latestTestScore}"
                        } else {
                            "Tests: No test submitted yet • ${student.totalStudyNotes} notes"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (onInspectStudent != null) {
                OutlinedButton(
                    onClick = { onInspectStudent(student) },
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = IndigoPrimary),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("${roleTag}_inspect_student_${student.userId.ifBlank { student.id }}")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Visibility,
                        contentDescription = "Read full student app and settings",
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Read Full Student App & Settings")
                }
            }

            if (restrictionContent != null) {
                restrictionContent(student)
            }
        }
    }
}

@Composable
private fun StudentContactLine(
    icon: ImageVector,
    text: String,
    isMuted: Boolean
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (isMuted) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = if (isMuted) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}
