package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PlayCircleFilled
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.CloudBatchNotification
import com.example.data.CloudHelplineConfig
import com.example.data.CloudSupportTicket
import com.example.model.Batch
import com.example.model.BatchAccessMode
import com.example.model.BatchEnrollment
import com.example.model.ExamGoal
import com.example.model.Lecture
import com.example.model.LectureProgress
import com.example.model.LiveSessionEntity
import com.example.model.LiveSessionStatus
import com.example.model.MAX_BATCHES_PER_STUDENT
import com.example.model.Quiz
import com.example.model.QuizAttempt
import com.example.model.StudentProfile
import com.example.model.UiState
import com.example.model.formatBatchRollNumber
import com.example.ui.components.BatchCard
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorBanner
import com.example.ui.components.StatTile
import com.example.ui.components.StudentHomeHelplineBanner
import com.example.ui.components.formatDuration
import com.example.ui.components.isZoomMeetingUrl
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.AmberGlow
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.IndigoDeep
import com.example.ui.theme.IndigoPrimary
import com.example.ui.theme.JetBrainsMono
import kotlin.math.abs

@Composable
fun HomeScreen(
    displayName: String,
    batches: List<Batch>,
    quizzes: List<Quiz>,
    liveSessions: List<LiveSessionEntity>,
    accessPolicies: Map<String, BatchAccessMode>,
    profileState: UiState<StudentProfile?>,
    enrollmentsState: UiState<List<BatchEnrollment>>,
    lectureProgressState: UiState<List<LectureProgress>>,
    quizAttemptsState: UiState<List<QuizAttempt>>,
    helplineConfig: CloudHelplineConfig?,
    supportTicketsState: UiState<List<CloudSupportTicket>>,
    studentNotifications: List<CloudBatchNotification> = emptyList(),
    unreadNotificationCount: Int = 0,
    onSelectGoal: (ExamGoal) -> Unit,
    onOpenBatch: (Batch) -> Unit,
    onToggleEnroll: (Batch) -> Unit,
    onOpenLecture: (Lecture) -> Unit,
    onJoinLiveSession: (LiveSessionEntity) -> Unit,
    onStartQuiz: (Quiz) -> Unit,
    onExploreAllBatches: () -> Unit,
    onOpenMyBatches: () -> Unit = onExploreAllBatches,
    onOpenCustomerService: () -> Unit,
    onOpenNotifications: () -> Unit = {},
    blockedBatchIds: Set<String> = emptySet(),
    modifier: Modifier = Modifier
) {
    val selectedGoal = when (profileState) {
        is UiState.Success -> ExamGoal.fromRaw(profileState.data?.examGoal)
        else -> ExamGoal.IIT_JEE
    }
    val enrollments = (enrollmentsState as? UiState.Success)?.data.orEmpty()
    val enrolledBatchIds = enrollments.map { it.batchId }.toSet()
    val enrolledRollsByBatchId = remember(enrollments) {
        enrollments.associate { it.batchId to it.rollNumber }
    }
    val progressList = (lectureProgressState as? UiState.Success)?.data.orEmpty()
    val completedLecturesCount = progressList.count { it.completed }
    val attempts = (quizAttemptsState as? UiState.Success)?.data.orEmpty()

    var searchQuery by remember { mutableStateOf("") }
    val trimmedQuery = searchQuery.trim()
    val searchResults = remember(batches, trimmedQuery) {
        if (trimmedQuery.isEmpty()) {
            emptyList()
        } else {
            batches.filter { batch ->
                batch.title.contains(trimmedQuery, ignoreCase = true) ||
                    batch.subtitle.contains(trimmedQuery, ignoreCase = true) ||
                    batch.examGoal.label.contains(trimmedQuery, ignoreCase = true) ||
                    batch.priceTag.contains(trimmedQuery, ignoreCase = true) ||
                    batch.tagLabel.contains(trimmedQuery, ignoreCase = true) ||
                    (batch.isTrending && "trending".contains(trimmedQuery, ignoreCase = true)) ||
                    batch.subjects.any { it.contains(trimmedQuery, ignoreCase = true) } ||
                    batch.faculty.any { it.name.contains(trimmedQuery, ignoreCase = true) }
            }
        }
    }

    val trendingCourses = remember(batches) {
        batches.filter { it.isTrending }
    }
    val activeLiveSessions = liveSessions.filter {
        LiveSessionStatus.fromRaw(it.status) == LiveSessionStatus.LIVE
    }
    val enrolledBatches = batches.filter { enrolledBatchIds.contains(it.id) }
    val recommendedBatches = batches.filter { it.examGoal == selectedGoal }
        .ifEmpty { batches.take(2) }
    val enrolledBatchLectures = enrolledBatches.flatMap { it.lectures }
    val unlockedQuizzes = quizzes.filter {
        it.isUniversal || it.targetBatchId.isBlank() || enrolledBatchIds.contains(it.targetBatchId)
    }
    val featuredQuiz = unlockedQuizzes.firstOrNull { !it.isUniversal && it.examGoal == selectedGoal }
        ?: unlockedQuizzes.firstOrNull { it.isUniversal }
        ?: quizzes.first()
    val canAttemptFeatured = featuredQuiz.isUniversal ||
        featuredQuiz.targetBatchId.isBlank() ||
        enrolledBatchIds.contains(featuredQuiz.targetBatchId)

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 840.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            item {
                val firstName = displayName.substringBefore(" ").ifBlank { "Champion" }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Surface(
                            color = Color.White,
                            shape = RoundedCornerShape(12.dp),
                            shadowElevation = 2.dp,
                            modifier = Modifier.size(44.dp)
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.kolistefre_icon_emblem),
                                contentDescription = "Kolistefre AI School logo",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(4.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "Namaste, $firstName",
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = selectedGoal.tagline,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(50)
                    ) {
                        Text(
                            text = selectedGoal.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            if (enrollmentsState is UiState.Error) {
                item { ErrorBanner(enrollmentsState.message) }
            }

            if (enrollments.isNotEmpty()) {
                item {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = IndigoPrimary.copy(alpha = 0.08f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("home_my_roll_numbers_card")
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
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Badge,
                                        contentDescription = "My Batch and Roll Numbers",
                                        tint = IndigoPrimary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "My Batch (${enrollments.size})",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = IndigoPrimary
                                    )
                                }
                                TextButton(
                                    onClick = onOpenMyBatches,
                                    modifier = Modifier.testTag("home_open_my_batch_btn")
                                ) {
                                    Text("View All", fontWeight = FontWeight.Bold)
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                        contentDescription = "Open My Batch",
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(enrollments, key = { "home_roll_${it.batchId}" }) { en ->
                                    val resolvedRoll = en.rollNumber.ifBlank {
                                        val seq = (abs("${en.batchId}:${en.batchTitle}".hashCode()) % 8999) + 1000L
                                        formatBatchRollNumber(en.batchTitle, seq)
                                    }
                                    val matchingBatch = batches.firstOrNull { it.id == en.batchId }
                                    Surface(
                                        color = MaterialTheme.colorScheme.surface,
                                        shape = RoundedCornerShape(10.dp),
                                        shadowElevation = 1.dp,
                                        modifier = Modifier
                                            .clickable(enabled = matchingBatch != null) {
                                                if (matchingBatch != null) onOpenBatch(matchingBatch)
                                            }
                                            .testTag("home_roll_chip_${en.batchId}")
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                            verticalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            Text(
                                                text = en.batchTitle,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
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

            item {
                StudentHomeHelplineBanner(
                    helplineConfig = helplineConfig,
                    ticketsState = supportTicketsState,
                    onOpenCustomerService = onOpenCustomerService
                )
            }

            if (studentNotifications.isNotEmpty()) {
                item {
                    val latestNotif = studentNotifications.first()
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = IndigoPrimary.copy(alpha = 0.10f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onOpenNotifications)
                            .testTag("home_latest_batch_notif_card")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = IndigoPrimary,
                                modifier = Modifier.size(40.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Filled.NotificationsActive,
                                        contentDescription = "Batch notifications",
                                        tint = Color.White,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "Latest Batch Alert • ${latestNotif.batchTitle}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = IndigoPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    if (unreadNotificationCount > 0) {
                                        Surface(
                                            color = CoralAlert,
                                            shape = RoundedCornerShape(50)
                                        ) {
                                            Text(
                                                text = "$unreadNotificationCount New",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = Color.White,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = latestNotif.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = latestNotif.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = "Open notifications",
                                tint = IndigoPrimary
                            )
                        }
                    }
                }
            }

            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search course by name, subject, or goal to buy...") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = "Search courses") },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Filled.Clear, contentDescription = "Clear course search")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("home_course_search_input")
                )
            }

            if (trimmedQuery.isNotEmpty()) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Course Search Results (${searchResults.size})",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "Clear",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { searchQuery = "" }
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                        )
                    }
                }

                if (searchResults.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Filled.Search,
                            title = "No course found for \"$trimmedQuery\"",
                            subtitle = "Try another course title, subject (Physics, Biology), or exam goal (JEE, NEET, UPSC).",
                            actionLabel = "Show All Courses",
                            onAction = { searchQuery = "" }
                        )
                    }
                } else {
                    items(searchResults, key = { "search_${it.id}" }) { batch ->
                        val isEnrolled = enrolledBatchIds.contains(batch.id)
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

            item {
                Card(
                    shape = RoundedCornerShape(24.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(190.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_hero_learning),
                            contentDescription = "Kolistefre AI School study banner",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.horizontalGradient(
                                        colors = listOf(
                                            IndigoDeep.copy(alpha = 0.94f),
                                            IndigoDeep.copy(alpha = 0.45f)
                                        )
                                    )
                                )
                                .padding(20.dp)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth(0.78f)
                                    .align(Alignment.CenterStart),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(
                                    color = AmberGlow,
                                    shape = RoundedCornerShape(50)
                                ) {
                                    Text(
                                        text = "LEARN • BUILD • GROW",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = IndigoDeep,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                                Text(
                                    text = "Crack ${selectedGoal.label} with Structured Batches",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = Color.White
                                )
                                Button(
                                    onClick = {
                                        recommendedBatches.firstOrNull()?.let(onOpenBatch)
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Color.White,
                                        contentColor = IndigoDeep
                                    ),
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                    modifier = Modifier
                                        .height(42.dp)
                                        .testTag("hero_explore_button")
                                ) {
                                    Text(
                                        text = "Start Learning",
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Choose Your Exam Goal",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(ExamGoal.entries) { goal ->
                            val isSelected = goal == selectedGoal
                            FilterChip(
                                selected = isSelected,
                                onClick = { onSelectGoal(goal) },
                                label = { Text(goal.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                modifier = Modifier.testTag("goal_chip_${goal.name}")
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
                        label = "My Batches",
                        value = "${enrolledBatchIds.size}/$MAX_BATCHES_PER_STUDENT",
                        accentColor = IndigoPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    StatTile(
                        icon = Icons.Filled.VideoLibrary,
                        label = "Lectures Done",
                        value = "$completedLecturesCount",
                        accentColor = EmeraldSuccess,
                        modifier = Modifier.weight(1f)
                    )
                    StatTile(
                        icon = Icons.Filled.Quiz,
                        label = "DPPs Solved",
                        value = "${attempts.size}",
                        accentColor = AmberAccent,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            if (activeLiveSessions.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Live Classes Streaming Now",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            items(activeLiveSessions, key = { it.id }) { session ->
                                LiveSessionBannerCard(
                                    session = session,
                                    isEnrolledInBatch = enrolledBatchIds.contains(session.batchId),
                                    isBlockedInBatch = blockedBatchIds.contains(session.batchId),
                                    onJoin = { onJoinLiveSession(session) }
                                )
                            }
                        }
                    }
                }
            }

            if (trendingCourses.isNotEmpty()) {
                item {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.LocalFireDepartment,
                            contentDescription = null,
                            tint = CoralAlert
                        )
                        Text(
                            text = "Trending Courses",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                }

                items(trendingCourses, key = { "trending_${it.id}" }) { batch ->
                    val isEnrolled = enrolledBatchIds.contains(batch.id)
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

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Top Batches for ${selectedGoal.label}",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "View All",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onExploreAllBatches)
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                    )
                }
            }

            items(recommendedBatches, key = { it.id }) { batch ->
                val isEnrolled = enrolledBatchIds.contains(batch.id)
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

            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Your Enrolled Batch Lectures",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    if (enrolledBatchLectures.isEmpty()) {
                        EmptyStateCard(
                            icon = Icons.Filled.Lock,
                            title = "No Batch Access Yet",
                            subtitle = "Enroll in a batch first (up to $MAX_BATCHES_PER_STUDENT batches). You can only watch lectures and Live Classes of batches you have joined.",
                            actionLabel = "Browse Batches",
                            onAction = onExploreAllBatches
                        )
                    } else {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            items(enrolledBatchLectures, key = { it.id }) { lecture ->
                                val isBookmarked = progressList.any { it.lectureId == lecture.id && it.bookmarked }
                                DemoLectureCard(
                                    lecture = lecture,
                                    isBookmarked = isBookmarked,
                                    onClick = { onOpenLecture(lecture) }
                                )
                            }
                        }
                    }
                }
            }

            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onStartQuiz(featuredQuiz) }
                        .testTag("home_daily_dpp_card")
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
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = AmberGlow,
                                modifier = Modifier.size(46.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Filled.Bolt,
                                        contentDescription = null,
                                        tint = IndigoDeep
                                    )
                                }
                            }
                            Column {
                                Text(
                                    text = when {
                                        featuredQuiz.isUniversal -> "UNIVERSAL OPEN TEST"
                                        canAttemptFeatured -> "${featuredQuiz.targetBatchTitle.uppercase()} • DAILY PRACTICE"
                                        else -> "ENROLL BATCH TO UNLOCK TEST"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                                Text(
                                    text = featuredQuiz.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                                Text(
                                    text = "${featuredQuiz.questions.size} MCQs • ${featuredQuiz.durationMinutes} min • +${featuredQuiz.marksPerCorrect}/-${featuredQuiz.negativeMark}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f)
                                )
                            }
                        }
                        Icon(
                            imageVector = if (canAttemptFeatured) Icons.AutoMirrored.Filled.ArrowForward else Icons.Filled.Lock,
                            contentDescription = if (canAttemptFeatured) "Start quiz" else "Enroll batch to unlock test",
                            tint = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LiveSessionBannerCard(
    session: LiveSessionEntity,
    isEnrolledInBatch: Boolean,
    isBlockedInBatch: Boolean,
    onJoin: () -> Unit
) {
    val canJoin = isEnrolledInBatch && !isBlockedInBatch
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = IndigoDeep),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
        modifier = Modifier
            .width(280.dp)
            .clickable(onClick = onJoin)
            .testTag("home_live_card_${session.id}")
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
                val isZoomLive = remember(session.videoUrl) { isZoomMeetingUrl(session.videoUrl) }
                Surface(
                    color = if (isZoomLive && !isBlockedInBatch) Color(0xFF2D8CFF) else CoralAlert,
                    shape = RoundedCornerShape(50)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.FiberManualRecord,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(9.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = when {
                                isBlockedInBatch -> "BLOCKED"
                                isZoomLive -> "ZOOM LIVE"
                                else -> "LIVE + CHAT"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                }
                Text(
                    text = if (session.recordingEnabled) "REC ON" else "LIVE ONLY",
                    style = MaterialTheme.typography.labelSmall,
                    color = AmberGlow
                )
            }
            Text(
                text = session.title,
                style = MaterialTheme.typography.titleSmall,
                color = Color.White,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${session.batchTitle} • ${session.teacherName}",
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.78f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Button(
                onClick = onJoin,
                colors = ButtonDefaults.buttonColors(
                    containerColor = when {
                        isBlockedInBatch -> CoralAlert
                        canJoin && isZoomMeetingUrl(session.videoUrl) -> Color(0xFF2D8CFF)
                        canJoin -> AmberGlow
                        else -> Color(0xFF243025)
                    },
                    contentColor = when {
                        canJoin && isZoomMeetingUrl(session.videoUrl) -> Color.White
                        canJoin -> IndigoDeep
                        else -> Color.White
                    }
                ),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                if (!canJoin) {
                    Icon(
                        imageVector = Icons.Filled.Lock,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                }
                Text(
                    text = when {
                        isBlockedInBatch -> "Blocked from Batch"
                        canJoin && isZoomMeetingUrl(session.videoUrl) -> "Join Zoom Live Class"
                        canJoin -> "Join Live Class"
                        else -> "Enroll Batch to Join"
                    },
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun DemoLectureCard(
    lecture: Lecture,
    isBookmarked: Boolean,
    onClick: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier
            .width(250.dp)
            .clickable(onClick = onClick)
            .testTag("demo_lecture_${lecture.id}")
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
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = lecture.subject,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    if (lecture.isRecordedFromLive) {
                        Surface(
                            color = MaterialTheme.colorScheme.tertiaryContainer,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = "RECORDED",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
                if (isBookmarked) {
                    Icon(
                        imageVector = Icons.Filled.Bookmark,
                        contentDescription = "Bookmarked",
                        tint = AmberAccent,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Text(
                text = lecture.title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = lecture.instructor,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.PlayCircleFilled,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = formatDuration(lecture.durationSeconds),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}
