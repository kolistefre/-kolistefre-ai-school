package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.CurriculumCatalog
import com.example.model.Quiz
import com.example.model.QuizAttempt
import com.example.model.UiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorBanner
import com.example.ui.components.LoadingStateView
import com.example.ui.components.formatDuration
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.IndigoPrimary
import com.example.ui.theme.JetBrainsMono
import kotlinx.coroutines.delay

@Composable
fun TestsScreen(
    quizzes: List<Quiz>,
    enrolledBatchIds: Set<String>,
    quizAttemptsState: UiState<List<QuizAttempt>>,
    onStartQuiz: (Quiz) -> Unit,
    onEnrollBatchById: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val universalQuizzes = remember(quizzes) { quizzes.filter { it.isUniversal } }
    val batchQuizzes = remember(quizzes) { quizzes.filter { !it.isUniversal } }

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
                        text = "DPPs & Test Series",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Universal open tests for all students & batch-exclusive DPPs for enrolled batches",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (universalQuizzes.isNotEmpty()) {
                item {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Public,
                            contentDescription = null,
                            tint = EmeraldSuccess,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Universal Open Tests (All Students)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                }

                items(universalQuizzes, key = { "univ_${it.id}" }) { quiz ->
                    QuizCatalogCard(
                        quiz = quiz,
                        canAttempt = true,
                        onStart = { onStartQuiz(quiz) },
                        onUnlockBatch = {}
                    )
                }
            }

            if (batchQuizzes.isNotEmpty()) {
                item {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(top = 4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.School,
                            contentDescription = null,
                            tint = IndigoPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Batch Tests (Enrolled Students Only)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                }

                items(batchQuizzes, key = { "batch_${it.id}" }) { quiz ->
                    val canAttempt = quiz.targetBatchId.isBlank() || enrolledBatchIds.contains(quiz.targetBatchId)
                    QuizCatalogCard(
                        quiz = quiz,
                        canAttempt = canAttempt,
                        onStart = { onStartQuiz(quiz) },
                        onUnlockBatch = { onEnrollBatchById(quiz.targetBatchId) }
                    )
                }
            }

            item {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Recent Test Attempts",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            when (quizAttemptsState) {
                is UiState.Loading -> item { LoadingStateView("Loading test history...") }
                is UiState.Error -> item { ErrorBanner(quizAttemptsState.message) }
                is UiState.Success -> {
                    val attempts = quizAttemptsState.data
                    if (attempts.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Filled.EmojiEvents,
                                title = "No tests attempted yet",
                                subtitle = "Take any open or enrolled batch test above to see your score analytics saved here."
                            )
                        }
                    } else {
                        items(attempts, key = { it.id }) { attempt ->
                            QuizAttemptCard(attempt)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuizCatalogCard(
    quiz: Quiz,
    canAttempt: Boolean,
    onStart: () -> Unit,
    onUnlockBatch: () -> Unit
) {
    val scopeLabel = if (quiz.isUniversal) {
        "UNIVERSAL • ALL STUDENTS"
    } else {
        "BATCH: ${quiz.targetBatchTitle.ifBlank { "Enrolled Only" }}"
    }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("quiz_card_${quiz.id}")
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
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        color = if (quiz.isUniversal) {
                            EmeraldSuccess.copy(alpha = 0.16f)
                        } else if (canAttempt) {
                            IndigoPrimary.copy(alpha = 0.14f)
                        } else {
                            AmberAccent.copy(alpha = 0.18f)
                        },
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = scopeLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (quiz.isUniversal) {
                                EmeraldSuccess
                            } else if (canAttempt) {
                                IndigoPrimary
                            } else {
                                AmberAccent
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = quiz.subject,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(6.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Timer,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "${quiz.durationMinutes} min",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Text(
                text = quiz.title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = buildString {
                        append("${quiz.questions.size} MCQs • +${quiz.marksPerCorrect}/-${quiz.negativeMark} marking")
                        if (quiz.createdByRole.isNotBlank()) {
                            append(" • By ${quiz.createdByRole}")
                        }
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(10.dp))
                if (canAttempt) {
                    Button(
                        onClick = onStart,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("start_quiz_${quiz.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Quiz,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Attempt")
                    }
                } else {
                    OutlinedButton(
                        onClick = onUnlockBatch,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = IndigoPrimary),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("unlock_quiz_${quiz.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Lock,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Enroll Batch", maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
private fun QuizAttemptCard(attempt: QuizAttempt) {
    val pct = if (attempt.totalQuestions > 0L) {
        ((attempt.correctCount * 100L) / attempt.totalQuestions).toInt()
    } else 0
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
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
                    text = attempt.quizTitle,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "${attempt.subject} • ${attempt.correctCount}/${attempt.totalQuestions} correct • ${formatDuration(attempt.timeSpentSeconds.toInt())}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Surface(
                color = if (pct >= 60) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.secondaryContainer,
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(
                    text = "${attempt.score}/${attempt.maxScore}",
                    style = MaterialTheme.typography.titleSmall,
                    fontFamily = JetBrainsMono,
                    color = if (pct >= 60) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }
        }
    }
}

@Composable
fun QuizRunnerScreen(
    quiz: Quiz,
    onExit: () -> Unit,
    onSubmitResult: (score: Int, maxScore: Int, correctCount: Int, totalQuestions: Int, elapsedSeconds: Int) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onExit)

    var currentIndex by remember(quiz.id) { mutableIntStateOf(0) }
    val selectedAnswers = remember(quiz.id) { mutableStateMapOf<Int, Int>() }
    var elapsedSeconds by remember(quiz.id) { mutableIntStateOf(0) }
    var submitted by remember(quiz.id) { mutableStateOf(false) }

    val totalDurationSeconds = quiz.durationMinutes * 60

    LaunchedEffect(quiz.id, submitted) {
        while (!submitted && elapsedSeconds < totalDurationSeconds) {
            delay(1000L)
            elapsedSeconds += 1
        }
    }

    val currentQuestion = quiz.questions[currentIndex]

    fun submitQuiz() {
        if (submitted) return
        submitted = true
        var correct = 0
        var wrong = 0
        quiz.questions.forEachIndexed { idx, q ->
            val ans = selectedAnswers[idx]
            if (ans != null) {
                if (ans == q.correctIndex) correct += 1 else wrong += 1
            }
        }
        val score = (correct * quiz.marksPerCorrect) - (wrong * quiz.negativeMark)
        val maxScore = quiz.questions.size * quiz.marksPerCorrect
        onSubmitResult(score, maxScore, correct, quiz.questions.size, elapsedSeconds)
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        if (!submitted) {
            Column(
                modifier = Modifier
                    .widthIn(max = 840.dp)
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Header with Back & Timer
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onExit,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("quiz_exit_btn")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Exit quiz")
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = quiz.title,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "Question ${currentIndex + 1} of ${quiz.questions.size}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = formatDuration((totalDurationSeconds - elapsedSeconds).coerceAtLeast(0)),
                            style = MaterialTheme.typography.labelLarge,
                            fontFamily = JetBrainsMono,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }

                // Question Palette
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    itemsIndexed(quiz.questions) { idx, _ ->
                        val isAnswered = selectedAnswers.containsKey(idx)
                        val isCurrent = idx == currentIndex
                        Surface(
                            shape = CircleShape,
                            color = when {
                                isCurrent -> MaterialTheme.colorScheme.primary
                                isAnswered -> EmeraldSuccess
                                else -> MaterialTheme.colorScheme.surfaceVariant
                            },
                            modifier = Modifier
                                .size(40.dp)
                                .clickable { currentIndex = idx }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = "${idx + 1}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (isCurrent || isAnswered) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                // Question Card
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = currentQuestion.prompt,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(18.dp)
                            )
                        }
                    }

                    itemsIndexed(currentQuestion.options) { optIdx, optionText ->
                        val isSelected = selectedAnswers[currentIndex] == optIdx
                        val optionLetter = ('A' + optIdx).toString()
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surface
                            },
                            border = BorderStroke(
                                width = if (isSelected) 2.dp else 1.dp,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selectedAnswers[currentIndex] = optIdx }
                                .testTag("quiz_option_$optIdx")
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier.size(30.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = optionLetter,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Text(
                                    text = optionText,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }

                // Bottom Controls
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { if (currentIndex > 0) currentIndex -= 1 },
                        enabled = currentIndex > 0,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                    ) {
                        Text("Previous")
                    }

                    if (currentIndex < quiz.questions.lastIndex) {
                        Button(
                            onClick = { currentIndex += 1 },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("quiz_next_btn")
                        ) {
                            Text("Save & Next")
                        }
                    } else {
                        Button(
                            onClick = { submitQuiz() },
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldSuccess),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("quiz_submit_btn")
                        ) {
                            Text("Submit Test")
                        }
                    }
                }
            }
        } else {
            // Result & Solution Review
            val correctCount = quiz.questions.indices.count { selectedAnswers[it] == quiz.questions[it].correctIndex }
            val wrongCount = quiz.questions.indices.count {
                val sel = selectedAnswers[it]
                sel != null && sel != quiz.questions[it].correctIndex
            }
            val score = (correctCount * quiz.marksPerCorrect) - (wrongCount * quiz.negativeMark)
            val maxScore = quiz.questions.size * quiz.marksPerCorrect

            LazyColumn(
                modifier = Modifier
                    .widthIn(max = 840.dp)
                    .fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    Card(
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.EmojiEvents,
                                contentDescription = null,
                                tint = AmberAccent,
                                modifier = Modifier.size(44.dp)
                            )
                            Text(
                                text = "Test Completed!",
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = "$score / $maxScore",
                                style = MaterialTheme.typography.displaySmall,
                                fontFamily = JetBrainsMono,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Correct: $correctCount • Wrong: $wrongCount • Time: ${formatDuration(elapsedSeconds)}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Button(
                                onClick = onExit,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .padding(top = 6.dp)
                                    .height(48.dp)
                                    .testTag("quiz_done_btn")
                            ) {
                                Text("Back to Tests")
                            }
                        }
                    }
                }

                item {
                    Text(
                        text = "Detailed Solutions",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }

                itemsIndexed(quiz.questions) { idx, question ->
                    val chosen = selectedAnswers[idx]
                    val isCorrect = chosen == question.correctIndex
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = if (isCorrect) Icons.Filled.CheckCircle else Icons.Filled.Close,
                                    contentDescription = null,
                                    tint = if (isCorrect) EmeraldSuccess else CoralAlert
                                )
                                Text(
                                    text = "Q${idx + 1}. ${question.prompt}",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Text(
                                text = "Correct Answer: ${question.options[question.correctIndex]}",
                                style = MaterialTheme.typography.labelLarge,
                                color = EmeraldSuccess
                            )
                            if (chosen != null && !isCorrect) {
                                Text(
                                    text = "Your Answer: ${question.options[chosen]}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = CoralAlert
                                )
                            }
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = question.explanation,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
