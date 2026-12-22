package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.outlined.Delete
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.LaunchedEffect
import com.example.model.Batch
import com.example.model.DraftTestQuestion
import com.example.model.ExamGoal
import com.example.model.Quiz
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.IndigoPrimary

fun LazyListScope.testCreatorSectionItems(
    roleLabel: String,
    roleTag: String,
    defaultSubject: String,
    allowUniversalToggle: Boolean,
    batches: List<Batch>,
    existingQuizzes: List<Quiz>,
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
    onDeleteTest: (quizId: String) -> Unit
) {
    item(key = "${roleTag}_test_creator_form") {
        TestCreatorCard(
            roleLabel = roleLabel,
            roleTag = roleTag,
            defaultSubject = defaultSubject,
            allowUniversalToggle = allowUniversalToggle,
            batches = batches,
            onPublishTest = onPublishTest
        )
    }

    val customTests = existingQuizzes.filter {
        it.id.startsWith("c_quiz_") || it.id.startsWith("t_quiz_")
    }

    item(key = "${roleTag}_custom_tests_header") {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Published Tests & DPPs (${customTests.size})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = "Visible in Student Tests",
                style = MaterialTheme.typography.labelSmall,
                color = EmeraldSuccess
            )
        }
    }

    if (customTests.isEmpty()) {
        item(key = "${roleTag}_custom_tests_empty") {
            EmptyStateCard(
                icon = Icons.Filled.Quiz,
                title = "No custom tests published yet",
                subtitle = "Create a multi-question Test or DPP above for students."
            )
        }
    } else {
        items(customTests, key = { "${roleTag}_quiz_${it.id}" }) { quiz ->
            PublishedCustomTestCard(
                quiz = quiz,
                roleTag = roleTag,
                onDelete = { onDeleteTest(quiz.id) }
            )
        }
    }
}

@Composable
private fun TestCreatorCard(
    roleLabel: String,
    roleTag: String,
    defaultSubject: String,
    allowUniversalToggle: Boolean,
    batches: List<Batch>,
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
    ) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var subject by remember(defaultSubject) { mutableStateOf(defaultSubject.ifBlank { "Physics" }) }
    var goal by remember { mutableStateOf(ExamGoal.IIT_JEE) }
    var difficulty by remember { mutableStateOf("Test Series") }
    var isUniversal by remember(allowUniversalToggle) { mutableStateOf(false) }
    var selectedBatchId by remember { mutableStateOf(batches.firstOrNull()?.id.orEmpty()) }
    LaunchedEffect(batches) {
        if (batches.none { it.id == selectedBatchId }) {
            selectedBatchId = batches.firstOrNull()?.id.orEmpty()
        }
    }
    var durationStr by remember { mutableStateOf("30") }
    var marksStr by remember { mutableStateOf("4") }
    var negativeStr by remember { mutableStateOf("1") }

    val stagedQuestions = remember { mutableStateListOf<DraftTestQuestion>() }

    var prompt by remember { mutableStateOf("") }
    var optA by remember { mutableStateOf("") }
    var optB by remember { mutableStateOf("") }
    var optC by remember { mutableStateOf("") }
    var optD by remember { mutableStateOf("") }
    var correctIdx by remember { mutableIntStateOf(0) }
    var explanation by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    fun hasPartialOrCompleteQuestion(): Boolean {
        return prompt.isNotBlank() || optA.isNotBlank() || optB.isNotBlank() ||
            optC.isNotBlank() || optD.isNotBlank()
    }

    fun isCurrentQuestionComplete(): Boolean {
        return prompt.isNotBlank() && optA.isNotBlank() && optB.isNotBlank() &&
            optC.isNotBlank() && optD.isNotBlank()
    }

    fun clearQuestionFields() {
        prompt = ""
        optA = ""
        optB = ""
        optC = ""
        optD = ""
        correctIdx = 0
        explanation = ""
    }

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
                text = "Create Test / DPP ($roleLabel)",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Add MCQs, pick Universal (all app users) or a specific Batch (enrolled students only), and publish.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Text(
                text = "Test Audience",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold
            )

            if (allowUniversalToggle) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !isUniversal,
                        onClick = { isUniversal = false },
                        label = { Text("Batch Test (Enrolled Only)") },
                        modifier = Modifier.testTag("${roleTag}_test_mode_batch")
                    )
                    FilterChip(
                        selected = isUniversal,
                        onClick = { isUniversal = true },
                        label = { Text("Universal Test (Everyone)") },
                        modifier = Modifier.testTag("${roleTag}_test_mode_universal")
                    )
                }
            } else {
                Surface(
                    color = IndigoPrimary.copy(alpha = 0.1f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Batch-Only Test • Only students enrolled in the selected batch below can attempt it.",
                        style = MaterialTheme.typography.labelMedium,
                        color = IndigoPrimary,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }

            if (isUniversal) {
                Surface(
                    color = EmeraldSuccess.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Universal Mode: Every user who has the Kolistefre AI School app can attempt this test (even without joining a batch).",
                        style = MaterialTheme.typography.bodySmall,
                        color = EmeraldSuccess,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            } else {
                Text(
                    text = "Select Target Batch (Students must be enrolled in this batch):",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (batches.isEmpty()) {
                    Text(
                        text = "No batch available to assign.",
                        style = MaterialTheme.typography.bodySmall,
                        color = CoralAlert
                    )
                } else {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(batches, key = { "test_pick_${it.id}" }) { batch ->
                            FilterChip(
                                selected = selectedBatchId == batch.id,
                                onClick = {
                                    selectedBatchId = batch.id
                                    goal = batch.examGoal
                                },
                                label = { Text(batch.title) },
                                modifier = Modifier.testTag("${roleTag}_test_batch_${batch.id}")
                            )
                        }
                    }
                }
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(ExamGoal.entries) { g ->
                    FilterChip(
                        selected = goal == g,
                        onClick = { goal = g },
                        label = { Text(g.label) }
                    )
                }
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(listOf("Test Series", "Mock Test", "DPP", "Weekly Quiz")) { typeLabel ->
                    FilterChip(
                        selected = difficulty == typeLabel,
                        onClick = { difficulty = typeLabel },
                        label = { Text(typeLabel) }
                    )
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Test Title (e.g. Full Syllabus Mock Test 1)") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("${roleTag}_test_title_input")
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = subject,
                    onValueChange = { subject = it },
                    label = { Text("Subject") },
                    singleLine = true,
                    modifier = Modifier.weight(1.3f)
                )
                OutlinedTextField(
                    value = durationStr,
                    onValueChange = { durationStr = it.filter { c -> c.isDigit() }.take(3) },
                    label = { Text("Mins") },
                    singleLine = true,
                    modifier = Modifier.weight(0.7f)
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = marksStr,
                    onValueChange = { marksStr = it.filter { c -> c.isDigit() }.take(2) },
                    label = { Text("+ Marks") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = negativeStr,
                    onValueChange = { negativeStr = it.filter { c -> c.isDigit() }.take(1) },
                    label = { Text("- Negative") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            if (stagedQuestions.isNotEmpty()) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Questions Added to This Test (${stagedQuestions.size})",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        stagedQuestions.forEachIndexed { idx, q ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Q${idx + 1}. ${q.prompt.take(55)}${if (q.prompt.length > 55) "…" else ""} (${('A' + q.correctIndex)})",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = { stagedQuestions.removeAt(idx) },
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Delete,
                                        contentDescription = "Remove question ${idx + 1}",
                                        tint = CoralAlert,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Question ${stagedQuestions.size + 1}",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    OutlinedTextField(
                        value = prompt,
                        onValueChange = { prompt = it },
                        label = { Text("Question Statement") },
                        minLines = 2,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("${roleTag}_test_question_input")
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = optA,
                            onValueChange = { optA = it },
                            label = { Text("Option A") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = optB,
                            onValueChange = { optB = it },
                            label = { Text("Option B") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = optC,
                            onValueChange = { optC = it },
                            label = { Text("Option C") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = optD,
                            onValueChange = { optD = it },
                            label = { Text("Option D") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("Correct:", style = MaterialTheme.typography.labelLarge)
                        listOf("A", "B", "C", "D").forEachIndexed { index, label ->
                            FilterChip(
                                selected = correctIdx == index,
                                onClick = { correctIdx = index },
                                label = { Text(label) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = explanation,
                        onValueChange = { explanation = it },
                        label = { Text("Solution Explanation (optional)") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedButton(
                        onClick = {
                            if (!isCurrentQuestionComplete()) {
                                errorMsg = "Fill question statement and all 4 options before adding."
                            } else {
                                errorMsg = null
                                stagedQuestions.add(
                                    DraftTestQuestion(
                                        prompt = prompt.trim(),
                                        optionA = optA.trim(),
                                        optionB = optB.trim(),
                                        optionC = optC.trim(),
                                        optionD = optD.trim(),
                                        correctIndex = correctIdx,
                                        explanation = explanation.trim()
                                    )
                                )
                                clearQuestionFields()
                            }
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("${roleTag}_add_question_btn")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Add Question & Add Another")
                    }
                }
            }

            if (errorMsg != null) {
                Text(
                    text = errorMsg ?: "",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Button(
                onClick = {
                    val allQuestions = stagedQuestions.toMutableList()
                    if (hasPartialOrCompleteQuestion()) {
                        if (!isCurrentQuestionComplete()) {
                            errorMsg = "Finish the current question & all 4 options, or clear it."
                            return@Button
                        }
                        allQuestions.add(
                            DraftTestQuestion(
                                prompt = prompt.trim(),
                                optionA = optA.trim(),
                                optionB = optB.trim(),
                                optionC = optC.trim(),
                                optionD = optD.trim(),
                                correctIndex = correctIdx,
                                explanation = explanation.trim()
                            )
                        )
                    }
                    val targetBatch = if (isUniversal) null else batches.firstOrNull { it.id == selectedBatchId }
                    when {
                        title.trim().isEmpty() -> errorMsg = "Enter a Test title."
                        !isUniversal && targetBatch == null -> errorMsg = "Select which Batch this test belongs to."
                        allQuestions.isEmpty() -> errorMsg = "Add at least 1 MCQ question."
                        else -> {
                            errorMsg = null
                            onPublishTest(
                                title.trim(),
                                subject.trim().ifBlank { "Physics" },
                                goal,
                                (durationStr.toIntOrNull() ?: 30).coerceIn(2, 180),
                                (marksStr.toIntOrNull() ?: 4).coerceIn(1, 10),
                                (negativeStr.toIntOrNull() ?: 1).coerceIn(0, 5),
                                difficulty,
                                roleLabel,
                                isUniversal,
                                targetBatch?.id.orEmpty(),
                                targetBatch?.title ?: "All Students",
                                allQuestions
                            )
                            title = ""
                            stagedQuestions.clear()
                            clearQuestionFields()
                        }
                    }
                },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("${roleTag}_publish_test_btn")
            ) {
                Icon(Icons.Filled.Quiz, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                val totalQ = stagedQuestions.size + if (isCurrentQuestionComplete()) 1 else 0
                Text(
                    if (totalQ > 1) "Publish Test ($totalQ MCQs) to Students"
                    else "Publish Test to Students"
                )
            }
        }
    }
}

@Composable
private fun PublishedCustomTestCard(
    quiz: Quiz,
    roleTag: String,
    onDelete: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("${roleTag}_published_quiz_${quiz.id}")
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
                    text = quiz.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Surface(
                    color = if (quiz.isUniversal) EmeraldSuccess.copy(alpha = 0.14f) else IndigoPrimary.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = if (quiz.isUniversal) {
                            "UNIVERSAL • ALL STUDENTS"
                        } else {
                            "BATCH ONLY • ${quiz.targetBatchTitle.ifBlank { quiz.targetBatchId }}"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (quiz.isUniversal) EmeraldSuccess else IndigoPrimary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
                Text(
                    text = "${quiz.examGoal.label} • ${quiz.subject} • ${quiz.questions.size} MCQs • ${quiz.durationMinutes} min",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "${quiz.difficulty} • Added by ${quiz.createdByRole.ifBlank { "Faculty" }}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            IconButton(
                onClick = onDelete,
                modifier = Modifier.testTag("${roleTag}_delete_quiz_${quiz.id}")
            ) {
                Icon(
                    imageVector = Icons.Outlined.Delete,
                    contentDescription = "Delete ${quiz.title}",
                    tint = CoralAlert
                )
            }
        }
    }
}
