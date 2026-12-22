package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.model.Batch
import com.example.model.BatchAccessMode
import com.example.model.BatchEnrollment
import com.example.model.ExamGoal
import com.example.model.LectureProgress
import com.example.model.MAX_BATCHES_PER_STUDENT
import com.example.model.UiState
import com.example.ui.components.BatchCard
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorBanner
import com.example.ui.components.LoadingStateView
import com.example.ui.theme.JetBrainsMono

private enum class BatchFilter(val label: String) {
    ALL("All"),
    IIT_JEE("IIT JEE"),
    NEET("NEET"),
    UPSC("UPSC"),
    BOARDS("Boards")
}

@Composable
fun BatchesScreen(
    batches: List<Batch>,
    accessPolicies: Map<String, BatchAccessMode>,
    enrollmentsState: UiState<List<BatchEnrollment>>,
    lectureProgressState: UiState<List<LectureProgress>>,
    onOpenBatch: (Batch) -> Unit,
    onToggleEnroll: (Batch) -> Unit,
    initialMyBatchOnly: Boolean = false,
    myBatchRequestId: Int = 0,
    modifier: Modifier = Modifier
) {
    var query by remember { mutableStateOf("") }
    var showMyBatchOnly by remember { mutableStateOf(initialMyBatchOnly) }
    var activeFilter by remember { mutableStateOf(BatchFilter.ALL) }

    LaunchedEffect(initialMyBatchOnly, myBatchRequestId) {
        showMyBatchOnly = initialMyBatchOnly
    }

    val enrollments = (enrollmentsState as? UiState.Success)?.data.orEmpty()
    val enrolledIds = enrollments.map { it.batchId }.toSet()
    val enrolledRollsByBatchId = remember(enrollments) {
        enrollments.associate { it.batchId to it.rollNumber }
    }
    val progressList = (lectureProgressState as? UiState.Success)?.data.orEmpty()

    val filteredBatches = remember(batches, query, activeFilter, enrolledIds, showMyBatchOnly) {
        batches.filter { batch ->
            val matchesScope = !showMyBatchOnly || enrolledIds.contains(batch.id)
            val matchesFilter = if (showMyBatchOnly) {
                true
            } else {
                when (activeFilter) {
                    BatchFilter.ALL -> true
                    BatchFilter.IIT_JEE -> batch.examGoal == ExamGoal.IIT_JEE
                    BatchFilter.NEET -> batch.examGoal == ExamGoal.NEET
                    BatchFilter.UPSC -> batch.examGoal == ExamGoal.UPSC
                    BatchFilter.BOARDS -> batch.examGoal == ExamGoal.BOARDS_10 || batch.examGoal == ExamGoal.BOARDS_12
                }
            }
            val q = query.trim()
            val matchesQuery = q.isEmpty() ||
                batch.title.contains(q, ignoreCase = true) ||
                batch.subtitle.contains(q, ignoreCase = true) ||
                batch.examGoal.label.contains(q, ignoreCase = true) ||
                batch.priceTag.contains(q, ignoreCase = true) ||
                batch.subjects.any { it.contains(q, ignoreCase = true) } ||
                batch.faculty.any { it.name.contains(q, ignoreCase = true) }
            matchesScope && matchesFilter && matchesQuery
        }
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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = if (showMyBatchOnly) "My Batch" else "Study Batches",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "Max $MAX_BATCHES_PER_STUDENT active batches allowed at a time",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Surface(
                        color = if (enrolledIds.size >= MAX_BATCHES_PER_STUDENT) {
                            MaterialTheme.colorScheme.secondaryContainer
                        } else {
                            MaterialTheme.colorScheme.primaryContainer
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("batch_quota_pill")
                    ) {
                        Text(
                            text = "${enrolledIds.size}/$MAX_BATCHES_PER_STUDENT Active",
                            style = MaterialTheme.typography.labelLarge,
                            fontFamily = JetBrainsMono,
                            color = if (enrolledIds.size >= MAX_BATCHES_PER_STUDENT) {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            } else {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            },
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }
            }

            item {
                TabRow(selectedTabIndex = if (showMyBatchOnly) 1 else 0) {
                    Tab(
                        selected = !showMyBatchOnly,
                        onClick = { showMyBatchOnly = false },
                        text = { Text("All Batches", maxLines = 1) },
                        modifier = Modifier.testTag("batches_tab_all")
                    )
                    Tab(
                        selected = showMyBatchOnly,
                        onClick = { showMyBatchOnly = true },
                        text = { Text("My Batch (${enrolledIds.size})", maxLines = 1) },
                        modifier = Modifier.testTag("batches_tab_my_batch")
                    )
                }
            }

            item {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = {
                        Text(
                            if (showMyBatchOnly) "Search your purchased batches..."
                            else "Search Lakshya, Yakeen, Physics, UPSC..."
                        )
                    },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { query = "" }) {
                                Icon(Icons.Filled.Clear, contentDescription = "Clear search")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("batch_search_input")
                )
            }

            if (!showMyBatchOnly) {
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(BatchFilter.entries) { filter ->
                            FilterChip(
                                selected = activeFilter == filter,
                                onClick = { activeFilter = filter },
                                label = { Text(filter.label) },
                                modifier = Modifier.testTag("batch_filter_${filter.name}")
                            )
                        }
                    }
                }
            }

            when (enrollmentsState) {
                is UiState.Loading -> item { LoadingStateView("Syncing your batches...") }
                is UiState.Error -> item { ErrorBanner(enrollmentsState.message) }
                is UiState.Success -> {
                    if (filteredBatches.isEmpty()) {
                        item {
                            EmptyStateCard(
                                title = if (showMyBatchOnly) {
                                    "No purchased batches yet"
                                } else {
                                    "No matching batches found"
                                },
                                subtitle = if (showMyBatchOnly) {
                                    "Purchase or enroll in a batch to see it inside My Batch with your Roll No. and classes."
                                } else {
                                    "Try clearing your search or switching category filters."
                                },
                                actionLabel = "Browse All Batches",
                                onAction = {
                                    query = ""
                                    showMyBatchOnly = false
                                    activeFilter = BatchFilter.ALL
                                }
                            )
                        }
                    } else {
                        items(filteredBatches, key = { it.id }) { batch ->
                            val isEnrolled = enrolledIds.contains(batch.id)
                            val accessMode = accessPolicies[batch.id] ?: BatchAccessMode.OPEN
                            val completedInBatch = progressList.count { it.batchId == batch.id && it.completed }
                            BatchCard(
                                batch = batch,
                                isEnrolled = isEnrolled,
                                accessMode = accessMode,
                                completedCount = completedInBatch,
                                onOpenBatch = { onOpenBatch(batch) },
                                onToggleEnroll = {
                                    if (isEnrolled) onOpenBatch(batch) else onToggleEnroll(batch)
                                },
                                rollNumber = enrolledRollsByBatchId[batch.id].orEmpty()
                            )
                        }
                    }
                }
            }
        }
    }
}
