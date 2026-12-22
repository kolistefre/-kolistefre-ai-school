package com.example.ui.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.material.icons.filled.AddBusiness
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.RestoreFromTrash
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.CloudArchivedBatch
import com.example.data.encodePickedCoursePhotoToDataUri
import com.example.data.RoleGrant
import com.example.data.isValidAuthorizedEmail
import com.example.model.Batch
import com.example.model.ExamGoal
import com.example.model.StaffRole
import com.example.model.TeamMemberEntity
import com.example.ui.theme.AmberGlow
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.IndigoDeep
import com.example.ui.theme.JetBrainsMono
import kotlinx.coroutines.launch

private val COURSE_BADGE_OPTIONS = listOf(
    "TRENDING",
    "BESTSELLER",
    "NEW LAUNCH",
    "POPULAR",
    "COURSE"
)

data class BatchManagerCandidate(
    val name: String,
    val email: String,
    val assignedBatchTitle: String
)

fun LazyListScope.courseCreatorSectionItems(
    roleLabel: String,
    roleTag: String,
    existingCourses: List<Batch>,
    teamMembers: List<TeamMemberEntity> = emptyList(),
    cloudRoleGrants: List<RoleGrant> = emptyList(),
    canCreateBatchManagerInline: Boolean = false,
    allowRemoveAllBatches: Boolean = false,
    archivedBatches: List<CloudArchivedBatch> = emptyList(),
    onRestoreBatch: (batchId: String) -> Unit = {},
    onPublishCourse: (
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
    onToggleTrending: (courseId: String, makeTrending: Boolean, roleLabel: String) -> Unit,
    onDeleteCourse: (courseId: String) -> Unit
) {
    item(key = "${roleTag}_course_creator_form") {
        CourseCreatorCard(
            roleLabel = roleLabel,
            roleTag = roleTag,
            existingCourses = existingCourses,
            teamMembers = teamMembers,
            cloudRoleGrants = cloudRoleGrants,
            canCreateBatchManagerInline = canCreateBatchManagerInline,
            onPublishCourse = onPublishCourse
        )
    }

    if (allowRemoveAllBatches) {
        item(key = "${roleTag}_all_batches_header") {
            Column(
                modifier = Modifier.padding(top = 6.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "All Active Batches (${existingCourses.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Tap Remove to delete custom batches or hide built-in batches from students & catalog.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        items(existingCourses, key = { "${roleTag}_manage_batch_${it.id}" }) { batch ->
            val isCustom = batch.id.startsWith("course_") || batch.id.startsWith("staff_")
            PublishedCourseSummaryCard(
                course = batch,
                roleTag = roleTag,
                showTrendingToggle = isCustom,
                requireDeleteConfirmation = true,
                onToggleTrending = {
                    onToggleTrending(batch.id, !batch.isTrending, roleLabel)
                },
                onDelete = { onDeleteCourse(batch.id) }
            )
        }

        if (archivedBatches.isNotEmpty()) {
            item(key = "${roleTag}_archived_batches_card") {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Removed Built-In Batches (${archivedBatches.size})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        archivedBatches.forEach { archived ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = archived.title.ifBlank { archived.batchId },
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedButton(
                                    onClick = { onRestoreBatch(archived.batchId.ifBlank { archived.id }) },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("${roleTag}_restore_batch_${archived.batchId.ifBlank { archived.id }}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.RestoreFromTrash,
                                        contentDescription = "Restore ${archived.title.ifBlank { archived.batchId }}",
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Restore")
                                }
                            }
                        }
                    }
                }
            }
        }
    } else {
        val customCourses = existingCourses.filter {
            it.id.startsWith("course_") || it.id.startsWith("staff_")
        }
        if (customCourses.isNotEmpty()) {
            item(key = "${roleTag}_published_courses_header") {
                Text(
                    text = "Published Courses with Photos (${customCourses.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }

            items(customCourses, key = { "${roleTag}_custom_course_${it.id}" }) { course ->
                PublishedCourseSummaryCard(
                    course = course,
                    roleTag = roleTag,
                    showTrendingToggle = true,
                    requireDeleteConfirmation = true,
                    onToggleTrending = {
                        onToggleTrending(course.id, !course.isTrending, roleLabel)
                    },
                    onDelete = { onDeleteCourse(course.id) }
                )
            }
        }
    }
}

@Composable
private fun CourseCreatorCard(
    roleLabel: String,
    roleTag: String,
    existingCourses: List<Batch>,
    teamMembers: List<TeamMemberEntity>,
    cloudRoleGrants: List<RoleGrant>,
    canCreateBatchManagerInline: Boolean,
    onPublishCourse: (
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
    ) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val managerCandidates = remember(teamMembers, cloudRoleGrants, existingCourses) {
        val byEmail = linkedMapOf<String, BatchManagerCandidate>()
        cloudRoleGrants
            .filter { StaffRole.fromRaw(it.role).isBatchManager && isValidAuthorizedEmail(it.email) }
            .forEach { grant ->
                val emailLower = grant.email.trim().lowercase()
                val courseMatch = existingCourses.firstOrNull {
                    it.batchManagerEmail.equals(emailLower, ignoreCase = true)
                }
                val batchTitle = grant.managedBatchTitle.ifBlank { courseMatch?.title.orEmpty() }
                byEmail[emailLower] = BatchManagerCandidate(
                    name = grant.name,
                    email = emailLower,
                    assignedBatchTitle = batchTitle
                )
            }
        teamMembers
            .filter { StaffRole.fromRaw(it.role).isBatchManager && isValidAuthorizedEmail(it.handle) }
            .forEach { member ->
                val emailLower = member.handle.trim().lowercase()
                val courseMatch = existingCourses.firstOrNull {
                    it.batchManagerEmail.equals(emailLower, ignoreCase = true)
                }
                val existing = byEmail[emailLower]
                val batchTitle = existing?.assignedBatchTitle?.ifBlank { null }
                    ?: member.managedBatchTitle.ifBlank { courseMatch?.title.orEmpty() }
                byEmail[emailLower] = BatchManagerCandidate(
                    name = member.name,
                    email = emailLower,
                    assignedBatchTitle = batchTitle
                )
            }
        byEmail.values.toList()
    }
    val freeManagers = remember(managerCandidates) {
        managerCandidates.filter { it.assignedBatchTitle.isBlank() }
    }

    var title by remember { mutableStateOf("") }
    var subtitle by remember { mutableStateOf("") }
    var goal by remember { mutableStateOf(ExamGoal.IIT_JEE) }
    var priceTag by remember { mutableStateOf("₹2,999") }
    var originalPriceTag by remember { mutableStateOf("₹5,999") }
    var subjects by remember { mutableStateOf("Physics, Chemistry, Maths") }
    var facultyName by remember { mutableStateOf("Er. Raghav Sir") }
    var facultySubject by remember { mutableStateOf("Physics") }
    var coverImageUri by remember { mutableStateOf("") }
    var photoUrlInput by remember { mutableStateOf("") }
    var isTrending by remember { mutableStateOf(true) }
    var tagLabel by remember { mutableStateOf("TRENDING") }
    var createNewManagerMode by remember(canCreateBatchManagerInline) {
        mutableStateOf(canCreateBatchManagerInline)
    }
    var newManagerName by remember { mutableStateOf("") }
    var newManagerEmail by remember { mutableStateOf("") }
    var pickedFreeManagerEmail by remember(freeManagers) {
        mutableStateOf(freeManagers.firstOrNull()?.email.orEmpty())
    }
    var isProcessingPhoto by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            isProcessingPhoto = true
            errorMsg = null
            scope.launch {
                val res = encodePickedCoursePhotoToDataUri(context, uri)
                isProcessingPhoto = false
                res.onSuccess { encoded ->
                    coverImageUri = encoded
                    photoUrlInput = ""
                }.onFailure { err ->
                    errorMsg = err.message ?: "Could not load selected photo."
                }
            }
        }
    }

    val effectivePhoto = coverImageUri.ifBlank { photoUrlInput.trim() }
    val previewFallbackRes = when (goal) {
        ExamGoal.NEET -> R.drawable.img_batch_neet
        ExamGoal.UPSC, ExamGoal.BOARDS_10 -> R.drawable.img_batch_upsc
        else -> R.drawable.img_batch_jee
    }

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
                text = "Launch New Course ($roleLabel)",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Add Course Photo, Name, Description, Price & Trending tag. Students will see this in Trending Courses & Search Bar.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // Course Photo Selection + Live Student Card Preview
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(150.dp)
                            .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp))
                    ) {
                        CourseCoverImage(
                            coverImageUri = effectivePhoto,
                            fallbackRes = previewFallbackRes,
                            contentDescription = "Course photo preview",
                            modifier = Modifier.fillMaxSize()
                        )
                        Row(
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(10.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Surface(
                                color = if (isTrending) CoralAlert else AmberGlow,
                                shape = RoundedCornerShape(50)
                            ) {
                                Text(
                                    text = tagLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isTrending) Color.White else IndigoDeep,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                        if (isProcessingPhoto) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.45f)),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator()
                            }
                        }
                    }

                    // Preview below photo: Name, Description, Price
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = title.ifBlank { "Course Name Preview" },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = subtitle.ifBlank { "Course description will appear right here below the photo." },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = priceTag.ifBlank { "₹2,999" },
                                style = MaterialTheme.typography.titleMedium,
                                fontFamily = JetBrainsMono,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            if (originalPriceTag.isNotBlank() &&
                                originalPriceTag.trim() != priceTag.trim() &&
                                !priceTag.contains("free", ignoreCase = true)
                            ) {
                                Text(
                                    text = originalPriceTag.trim(),
                                    style = MaterialTheme.typography.bodySmall,
                                    textDecoration = TextDecoration.LineThrough,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    enabled = !isProcessingPhoto,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("${roleTag}_pick_course_photo_btn")
                ) {
                    Icon(
                        imageVector = Icons.Filled.AddPhotoAlternate,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (coverImageUri.isNotBlank()) "Change Photo" else "Pick Course Photo")
                }

                if (effectivePhoto.isNotBlank()) {
                    OutlinedButton(
                        onClick = {
                            coverImageUri = ""
                            photoUrlInput = ""
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Clear,
                            contentDescription = "Reset photo",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            OutlinedTextField(
                value = photoUrlInput,
                onValueChange = {
                    photoUrlInput = it
                    if (it.isNotBlank()) coverImageUri = ""
                },
                label = { Text("Or Paste Image HTTPS URL (optional)") },
                placeholder = { Text("https://...") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("${roleTag}_course_photo_url_input")
            )

            // Trending Toggle + Badge Chips
            Surface(
                color = if (isTrending) {
                    CoralAlert.copy(alpha = 0.10f)
                } else {
                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.LocalFireDepartment,
                                contentDescription = null,
                                tint = if (isTrending) CoralAlert else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Column {
                                Text(
                                    text = "Show in Trending Courses",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Pin this course at the top of Student Home",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(
                            checked = isTrending,
                            onCheckedChange = { checked ->
                                isTrending = checked
                                if (checked && tagLabel == "COURSE") {
                                    tagLabel = "TRENDING"
                                } else if (!checked && tagLabel == "TRENDING") {
                                    tagLabel = "COURSE"
                                }
                            },
                            modifier = Modifier.testTag("${roleTag}_course_trending_switch")
                        )
                    }

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(COURSE_BADGE_OPTIONS) { badge ->
                            FilterChip(
                                selected = tagLabel == badge,
                                onClick = {
                                    tagLabel = badge
                                    if (badge == "TRENDING") isTrending = true
                                },
                                label = { Text(badge) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                )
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

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Course Name (e.g. Prayas Fast-Track JEE)") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("${roleTag}_course_title_input")
            )

            OutlinedTextField(
                value = subtitle,
                onValueChange = { subtitle = it },
                label = { Text("Course Description (shown below photo)") },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("${roleTag}_course_desc_input")
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = priceTag,
                    onValueChange = { priceTag = it },
                    label = { Text("Course Price (₹ or Free)") },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("${roleTag}_course_price_input")
                )
                OutlinedTextField(
                    value = originalPriceTag,
                    onValueChange = { originalPriceTag = it },
                    label = { Text("MRP (optional)") },
                    singleLine = true,
                    modifier = Modifier.weight(0.9f)
                )
            }

            OutlinedTextField(
                value = subjects,
                onValueChange = { subjects = it },
                label = { Text("Subjects (comma separated)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = facultyName,
                    onValueChange = { facultyName = it },
                    label = { Text("Lead Faculty") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = facultySubject,
                    onValueChange = { facultySubject = it },
                    label = { Text("Subject") },
                    singleLine = true,
                    modifier = Modifier.weight(0.8f)
                )
            }

            // Mandatory Batch Manager Assignment ("No Batch Manager = No Batch", "1 Batch Manager = 1 Batch")
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Assign Batch Manager (Required • 1:1 Rule)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                    Text(
                        text = "No Batch Manager = No Batch. One Batch Manager can manage strictly 1 batch and hire Teachers & Staff for it.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f)
                    )

                    if (canCreateBatchManagerInline) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = createNewManagerMode,
                                onClick = { createNewManagerMode = true },
                                label = { Text("Create New Manager") },
                                modifier = Modifier.testTag("${roleTag}_bm_mode_new")
                            )
                            FilterChip(
                                selected = !createNewManagerMode,
                                onClick = { createNewManagerMode = false },
                                label = { Text("Pick Free (${freeManagers.size})") },
                                modifier = Modifier.testTag("${roleTag}_bm_mode_pick")
                            )
                        }
                    }

                    if (createNewManagerMode && canCreateBatchManagerInline) {
                        OutlinedTextField(
                            value = newManagerName,
                            onValueChange = { newManagerName = it },
                            label = { Text("Batch Manager Full Name (required)") },
                            placeholder = { Text("e.g. Vikram Manager") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("${roleTag}_bm_name_input")
                        )
                        OutlinedTextField(
                            value = newManagerEmail,
                            onValueChange = { newManagerEmail = it },
                            label = { Text("Batch Manager Google Email (required)") },
                            placeholder = { Text("manager@gmail.com") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("${roleTag}_bm_email_input")
                        )
                    } else {
                        if (freeManagers.isEmpty()) {
                            Surface(
                                color = MaterialTheme.colorScheme.errorContainer,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = if (canCreateBatchManagerInline) {
                                        "No unassigned Batch Managers free. Switch to 'Create New Manager' above."
                                    } else {
                                        "No Batch Manager free! Ask Master Admin to create an unassigned Batch Manager first."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        } else {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(freeManagers, key = { it.email }) { bm ->
                                    FilterChip(
                                        selected = pickedFreeManagerEmail == bm.email,
                                        onClick = { pickedFreeManagerEmail = bm.email },
                                        label = { Text("${bm.name} (${bm.email})") },
                                        modifier = Modifier.testTag("${roleTag}_pick_bm_${bm.email}")
                                    )
                                }
                            }
                        }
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

            val hasValidManagerSelection = if (createNewManagerMode && canCreateBatchManagerInline) {
                newManagerName.trim().isNotEmpty() && isValidAuthorizedEmail(newManagerEmail)
            } else {
                freeManagers.any { it.email == pickedFreeManagerEmail }
            }

            Button(
                onClick = {
                    val cleanTitle = title.trim()
                    val cleanDesc = subtitle.trim()
                    val cleanUrl = photoUrlInput.trim()
                    val chosenManager = if (createNewManagerMode && canCreateBatchManagerInline) {
                        BatchManagerCandidate(
                            name = newManagerName.trim(),
                            email = newManagerEmail.trim().lowercase(),
                            assignedBatchTitle = ""
                        )
                    } else {
                        freeManagers.firstOrNull { it.email == pickedFreeManagerEmail }
                    }
                    val duplicateAssigned = chosenManager?.let { cand ->
                        managerCandidates.firstOrNull {
                            it.email.equals(cand.email, ignoreCase = true) && it.assignedBatchTitle.isNotBlank()
                        }
                    }
                    when {
                        cleanTitle.isEmpty() -> errorMsg = "Enter a Course Name."
                        cleanUrl.isNotEmpty() && !cleanUrl.startsWith("https://", ignoreCase = true) ->
                            errorMsg = "Image URL must start with https://"
                        chosenManager == null || chosenManager.name.isBlank() || !isValidAuthorizedEmail(chosenManager.email) ->
                            errorMsg = "No Batch Manager, No Batch! Create or pick a valid Batch Manager."
                        duplicateAssigned != null ->
                            errorMsg = "1 Batch Manager = 1 Batch: ${chosenManager.email} already manages '${duplicateAssigned.assignedBatchTitle}'."
                        else -> {
                            errorMsg = null
                            onPublishCourse(
                                cleanTitle,
                                cleanDesc.ifBlank { "${goal.label} Complete Course • Live + DPPs + Tests" },
                                goal,
                                priceTag.trim().ifBlank { "₹2,999" },
                                if (priceTag.contains("free", ignoreCase = true)) "" else originalPriceTag.trim(),
                                subjects,
                                facultyName.ifBlank { "Senior Faculty" },
                                facultySubject.ifBlank { "Physics" },
                                effectivePhoto,
                                isTrending,
                                tagLabel,
                                chosenManager.name,
                                chosenManager.email,
                                createNewManagerMode && canCreateBatchManagerInline,
                                roleLabel
                            )
                            title = ""
                            subtitle = ""
                            coverImageUri = ""
                            photoUrlInput = ""
                            newManagerName = ""
                            newManagerEmail = ""
                        }
                    }
                },
                enabled = !isProcessingPhoto && hasValidManagerSelection,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("${roleTag}_publish_course_btn")
            ) {
                Icon(Icons.Filled.AddBusiness, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(if (isTrending) "Publish Trending Course" else "Publish Course with Photo")
            }
        }
    }
}

@Composable
private fun PublishedCourseSummaryCard(
    course: Batch,
    roleTag: String,
    showTrendingToggle: Boolean = true,
    requireDeleteConfirmation: Boolean = true,
    onToggleTrending: () -> Unit,
    onDelete: () -> Unit
) {
    var showConfirmDelete by remember(course.id) { mutableStateOf(false) }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("${roleTag}_published_course_${course.id}")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            CourseCoverImage(
                coverImageUri = course.coverImageUri,
                fallbackRes = course.bannerRes,
                contentDescription = "${course.title} cover photo",
                modifier = Modifier
                    .fillMaxWidth()
                    .height(130.dp)
            )
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Surface(
                            color = if (course.isTrending) CoralAlert.copy(alpha = 0.14f) else EmeraldSuccess.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = "${course.tagLabel} • ${course.examGoal.label}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (course.isTrending) CoralAlert else EmeraldSuccess,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                        if (showTrendingToggle) {
                            FilterChip(
                                selected = course.isTrending,
                                onClick = onToggleTrending,
                                label = { Text(if (course.isTrending) "Trending On" else "Set Trending") },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Filled.LocalFireDepartment,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                modifier = Modifier.testTag("${roleTag}_toggle_trending_${course.id}")
                            )
                        }
                    }
                    IconButton(
                        onClick = {
                            if (requireDeleteConfirmation) showConfirmDelete = true else onDelete()
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("${roleTag}_delete_course_${course.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Delete,
                            contentDescription = "Remove ${course.title}",
                            tint = CoralAlert
                        )
                    }
                }
                Text(
                    text = course.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = course.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Price: ${course.priceTag}",
                    style = MaterialTheme.typography.titleSmall,
                    fontFamily = JetBrainsMono,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                if (course.batchManagerName.isNotBlank()) {
                    Text(
                        text = "Batch Manager (1:1): ${course.batchManagerName} (${course.batchManagerEmail})",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }

    if (showConfirmDelete) {
        val isBuiltIn = !course.id.startsWith("course_") && !course.id.startsWith("staff_")
        AlertDialog(
            onDismissRequest = { showConfirmDelete = false },
            title = { Text("Remove '${course.title}'?") },
            text = {
                Text(
                    text = if (isBuiltIn) {
                        "This removes '${course.title}' from active batches for students and admins. You can restore it anytime from Removed Built-In Batches below."
                    } else {
                        "This permanently removes '${course.title}' and frees its linked Batch Manager for another batch."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showConfirmDelete = false
                        onDelete()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CoralAlert),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("${roleTag}_confirm_delete_course_${course.id}")
                ) {
                    Text("Remove Batch")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showConfirmDelete = false },
                    modifier = Modifier.height(48.dp)
                ) {
                    Text("Cancel")
                }
            }
        )
    }
}
