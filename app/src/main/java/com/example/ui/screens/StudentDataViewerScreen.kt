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
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.RoleGrant
import com.example.data.StudentCloudRecord
import com.example.model.Batch
import com.example.model.UiState
import com.example.model.decodeBatchRollEntry
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.studentDirectorySectionItems

@Composable
fun StudentDataViewerScreen(
    batches: List<Batch>,
    lockedBatchId: String?,
    lockedGrant: RoleGrant?,
    batchScopedStudentsState: UiState<List<StudentCloudRecord>>,
    isMasterAdminPreview: Boolean,
    modifier: Modifier = Modifier
) {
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
    val effectiveBatchId = activeBatch?.id ?: lockedBatchId.orEmpty()
    val resolvedBatchTitle = activeBatch?.title
        ?: lockedGrant?.managedBatchTitle?.takeIf { it.isNotBlank() }
        ?: "Assigned Batch"

    var searchQuery by remember(effectiveBatchId) { mutableStateOf("") }

    val scopedStudentsState = remember(batchScopedStudentsState, effectiveBatchId, isMasterAdminPreview) {
        if (effectiveBatchId.isBlank()) {
            UiState.Success(emptyList())
        } else if (isMasterAdminPreview && batchScopedStudentsState is UiState.Success) {
            val filtered = batchScopedStudentsState.data.filter { student ->
                student.enrolledBatchIds.contains(effectiveBatchId) ||
                    student.batchRollNumbers.any { raw ->
                        decodeBatchRollEntry(raw)?.batchId == effectiveBatchId
                    }
            }
            UiState.Success(filtered)
        } else {
            batchScopedStudentsState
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
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Student Data Viewer",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Read-Only Batch Student Directory • View Roll Numbers, Contact Info, Watch Time & Test Scores",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (effectiveBatchId.isBlank()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Filled.Lock,
                        title = "No batch assigned to your viewer account",
                        subtitle = "Ask your Batch Manager or Master Admin to assign 1 batch to your email before viewing student records."
                    )
                }
            } else {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("viewer_scope_banner")
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Visibility,
                                contentDescription = "Read-only scope",
                                tint = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = if (isMasterAdminPreview) {
                                        "Master Admin Preview • Read-Only Student Data ($resolvedBatchTitle)"
                                    } else {
                                        "${lockedGrant?.name ?: "Data Viewer"} • Read-Only Student Data for $resolvedBatchTitle"
                                    },
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Text(
                                    text = "View-only access: You can inspect student records and search by Roll No. strictly for $resolvedBatchTitle.",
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
                                text = "Preview Batch Scope",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(availableBatches, key = { it.id }) { batch ->
                                    FilterChip(
                                        selected = batch.id == effectiveBatchId,
                                        onClick = { selectedBatchId = batch.id },
                                        label = { Text(batch.title) },
                                        modifier = Modifier.testTag("viewer_batch_chip_${batch.id}")
                                    )
                                }
                            }
                        }
                    }
                }

                studentDirectorySectionItems(
                    roleTag = "viewer",
                    studentDirectoryState = scopedStudentsState,
                    searchQuery = searchQuery,
                    onSearchQueryChange = { searchQuery = it }
                )
            }
        }
    }
}
