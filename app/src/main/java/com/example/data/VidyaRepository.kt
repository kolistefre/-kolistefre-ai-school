package com.example.data

import com.example.R
import com.example.model.AccessRequestStatus
import com.example.model.Batch
import com.example.model.BatchAccessMode
import com.example.model.BatchAccessPolicyEntity
import com.example.model.BatchAccessRequestEntity
import com.example.model.BatchEnrollment
import com.example.model.CustomBatchEntity
import com.example.model.CustomLectureEntity
import com.example.model.CustomQuizEntity
import com.example.model.DraftTestQuestion
import com.example.model.EnrollmentStatus
import com.example.model.ExamGoal
import com.example.model.FacultyMember
import com.example.model.GatewayConfigEntity
import com.example.model.Lecture
import com.example.model.LectureProgress
import com.example.model.LectureTimestamp
import com.example.model.LiveChatMessageEntity
import com.example.model.LiveSessionEntity
import com.example.model.LiveSessionStatus
import com.example.model.MAX_BATCHES_PER_STUDENT
import com.example.model.PaymentStatus
import com.example.model.PaymentTransactionEntity
import com.example.model.Quiz
import com.example.model.QuizAttempt
import com.example.model.QuizQuestion
import com.example.model.StaffRole
import com.example.model.StudentProfile
import com.example.model.StudyNote
import com.example.model.TeacherBatchAccessEntity
import com.example.model.TeamMemberEntity
import com.example.model.parsePriceToPaise
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

sealed interface EnrollmentActionResult {
    data class Enrolled(val batchTitle: String, val rollNumber: String = "") : EnrollmentActionResult
    data class Unenrolled(val batchTitle: String) : EnrollmentActionResult
    data class LimitReached(val message: String) : EnrollmentActionResult
    data class Locked(val message: String) : EnrollmentActionResult
    data class RequestSubmitted(val message: String) : EnrollmentActionResult
}

sealed interface CheckoutPreparationResult {
    data class Unenrolled(val batchTitle: String) : CheckoutPreparationResult
    data class FreeEnrolled(val batchTitle: String, val rollNumber: String = "") : CheckoutPreparationResult
    data class LimitReached(val message: String) : CheckoutPreparationResult
    data class Locked(val message: String) : CheckoutPreparationResult
    data class RequestSubmitted(val message: String) : CheckoutPreparationResult
    data class PaymentRequired(
        val batch: Batch,
        val amountPaise: Long
    ) : CheckoutPreparationResult
}

class VidyaRepository(
    private val db: VidyaDatabase,
    private val paymentGateway: PaymentGatewayService = PaymentGatewayService(),
    private val studentDirectoryRepository: StudentDirectoryRepository? = null
) {

    private suspend fun allocateRollNumber(batchId: String, batchTitle: String): String {
        val dirRepo = studentDirectoryRepository
        if (dirRepo != null) {
            return dirRepo.allocateBatchRollNumber(batchId = batchId, batchTitle = batchTitle)
        }
        val seq = (kotlin.math.abs(batchId.hashCode()) % 8999) + 1000L
        return com.example.model.formatBatchRollNumber(batchTitle, seq)
    }

    suspend fun backfillMissingRollNumbers() {
        val all = db.enrollmentDao().getAllEnrollmentsOnce()
        for (enrollment in all) {
            if (enrollment.rollNumber.isBlank()) {
                val assigned = allocateRollNumber(enrollment.batchId, enrollment.batchTitle)
                db.enrollmentDao().updateRollNumber(enrollment.batchId, assigned)
            }
        }
    }

    suspend fun getRollNumberForBatch(batchId: String): String =
        db.enrollmentDao().getEnrollment(batchId)?.rollNumber.orEmpty()

    fun observeProfile(): Flow<StudentProfile?> = db.profileDao().observeProfile()

    fun observeEnrollments(): Flow<List<BatchEnrollment>> = db.enrollmentDao().observeEnrollments()

    fun observeLectureProgress(): Flow<List<LectureProgress>> = db.lectureProgressDao().observeProgress()

    fun observeQuizAttempts(): Flow<List<QuizAttempt>> = db.quizAttemptDao().observeAttempts()

    fun observeStudyNotes(): Flow<List<StudyNote>> = db.studyNoteDao().observeNotes()

    fun observeAccessPolicies(): Flow<Map<String, BatchAccessMode>> =
        combine(
            db.batchAccessDao().observePolicies(),
            db.customContentDao().observeCustomBatches()
        ) { policies, _ ->
            policies.associate { it.batchId to BatchAccessMode.fromRaw(it.accessMode) }
        }

    fun observeAccessRequests(): Flow<List<BatchAccessRequestEntity>> =
        db.batchAccessDao().observeRequests()

    fun observeTeamMembers(): Flow<List<TeamMemberEntity>> =
        db.teamAccessDao().observeTeamMembers()

    fun observeTeacherBatchAccess(): Flow<List<TeacherBatchAccessEntity>> =
        db.teamAccessDao().observeTeacherBatchAccess()

    fun observeLiveSessions(): Flow<List<LiveSessionEntity>> =
        db.liveClassroomDao().observeLiveSessions()

    fun observeAllLiveChat(): Flow<List<LiveChatMessageEntity>> =
        db.liveClassroomDao().observeAllChatMessages()

    fun observePaymentTransactions(): Flow<List<PaymentTransactionEntity>> =
        db.paymentTransactionDao().observeTransactions()

    fun observeMyPaymentTransactions(userUid: String): Flow<List<PaymentTransactionEntity>> =
        if (userUid.isBlank()) flowOf(emptyList())
        else db.paymentTransactionDao().observeTransactionsForUser(userUid)

    private fun currentUserUidOrEmpty(): String =
        runCatching { Firebase.auth.currentUser?.uid.orEmpty() }.getOrDefault("")

    fun observeGatewayConfig(): Flow<GatewayConfigEntity?> =
        db.gatewayConfigDao().observeConfig()

    fun observeGatewayConfigStatus(): Flow<GatewayConfigStatus> =
        db.gatewayConfigDao().observeConfig().map { cfg ->
            paymentGateway.getConfigStatus(
                overrideKeyId = cfg?.publicKeyId,
                overrideBackendUrl = cfg?.backendBaseUrl
            )
        }

    fun getGatewayConfigStatusSnapshot(): GatewayConfigStatus =
        paymentGateway.getConfigStatus()

    fun computeGatewayStatus(
        overrideKeyId: String?,
        overrideBackendUrl: String?
    ): GatewayConfigStatus =
        paymentGateway.getConfigStatus(
            overrideKeyId = overrideKeyId,
            overrideBackendUrl = overrideBackendUrl
        )

    fun observeCustomLectures(): Flow<List<CustomLectureEntity>> =
        db.customContentDao().observeCustomLectures()

    fun observeAllBatches(): Flow<List<Batch>> =
        combine(
            db.customContentDao().observeCustomBatches(),
            db.customContentDao().observeCustomLectures()
        ) { customBatches, customLectures ->
            val lecturesByBatch = customLectures.groupBy { it.batchId }
            val baseMerged = CurriculumCatalog.batches.map { base ->
                val extra = lecturesByBatch[base.id].orEmpty().map { it.toDomainLecture() }
                if (extra.isEmpty()) base
                else base.copy(lectures = extra + base.lectures)
            }
            val addedBatches = customBatches.map { entity ->
                val goal = ExamGoal.fromRaw(entity.examGoalName)
                val bannerRes = when (goal) {
                    ExamGoal.NEET -> R.drawable.img_batch_neet
                    ExamGoal.UPSC, ExamGoal.BOARDS_10 -> R.drawable.img_batch_upsc
                    else -> R.drawable.img_batch_jee
                }
                val subjects = entity.subjectsCsv.split(",")
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                    .ifEmpty { listOf("General") }
                val batchLectures = lecturesByBatch[entity.id].orEmpty().map { it.toDomainLecture() }
                Batch(
                    id = entity.id,
                    title = entity.title,
                    subtitle = entity.subtitle,
                    examGoal = goal,
                    startDate = entity.startDate,
                    priceTag = entity.priceTag,
                    originalPriceTag = if (entity.priceTag.contains("free", ignoreCase = true)) "" else "₹5,999",
                    tagLabel = entity.tagLabel.ifBlank { if (entity.isTrending) "TRENDING" else "COURSE" },
                    bannerRes = bannerRes,
                    faculty = listOf(
                        FacultyMember(
                            name = entity.facultyName,
                            subject = entity.facultySubject,
                            experience = "Senior Faculty"
                        )
                    ),
                    subjects = subjects,
                    totalLecturesLabel = "${batchLectures.size} Lectures • Live + Recorded",
                    lectures = batchLectures,
                    coverImageUri = entity.coverImageUri,
                    isTrending = entity.isTrending,
                    batchManagerName = entity.batchManagerName,
                    batchManagerEmail = entity.batchManagerEmail
                )
            }
            addedBatches + baseMerged
        }

    fun observeAllQuizzes(): Flow<List<Quiz>> =
        db.customContentDao().observeCustomQuizzes().combine(observeProfile()) { customQuizzes, _ ->
            val mapped = customQuizzes.map { entity ->
                val parsedQuestions = decodeQuizQuestions(entity)
                Quiz(
                    id = entity.id,
                    title = entity.title,
                    subject = entity.subject,
                    examGoal = ExamGoal.fromRaw(entity.examGoalName),
                    durationMinutes = entity.durationMinutes,
                    marksPerCorrect = entity.marksPerCorrect.coerceIn(1, 10),
                    negativeMark = entity.negativeMark.coerceIn(0, 5),
                    difficulty = entity.difficulty.ifBlank { "Test Series" },
                    questions = parsedQuestions,
                    createdByRole = entity.createdByRole.ifBlank { "Teacher" },
                    isUniversal = entity.isUniversal,
                    targetBatchId = if (entity.isUniversal) "" else entity.targetBatchId,
                    targetBatchTitle = if (entity.isUniversal) "All Students" else entity.targetBatchTitle
                )
            }
            mapped + CurriculumCatalog.quizzes
        }

    private fun decodeQuizQuestions(entity: CustomQuizEntity): List<QuizQuestion> {
        if (entity.questionsJson.isNotBlank()) {
            val decoded = runCatching {
                val arr = JSONArray(entity.questionsJson)
                buildList {
                    for (i in 0 until arr.length()) {
                        val obj = arr.getJSONObject(i)
                        val optsArr = obj.optJSONArray("options")
                        val opts = if (optsArr != null && optsArr.length() == 4) {
                            List(4) { idx -> optsArr.optString(idx) }
                        } else {
                            listOf(
                                obj.optString("optionA"),
                                obj.optString("optionB"),
                                obj.optString("optionC"),
                                obj.optString("optionD")
                            )
                        }
                        val prompt = obj.optString("prompt").trim()
                        if (prompt.isNotEmpty() && opts.all { it.isNotBlank() }) {
                            add(
                                QuizQuestion(
                                    id = "${entity.id}_q${i + 1}",
                                    prompt = prompt,
                                    options = opts,
                                    correctIndex = obj.optInt("correctIndex", 0).coerceIn(0, 3),
                                    explanation = obj.optString("explanation")
                                        .ifBlank { "Detailed solution provided by ${entity.createdByRole.ifBlank { "Faculty" }}." }
                                )
                            )
                        }
                    }
                }
            }.getOrDefault(emptyList())
            if (decoded.isNotEmpty()) return decoded
        }
        return listOf(
            QuizQuestion(
                id = "${entity.id}_q1",
                prompt = entity.questionPrompt,
                options = listOf(entity.optionA, entity.optionB, entity.optionC, entity.optionD),
                correctIndex = entity.correctIndex.coerceIn(0, 3),
                explanation = entity.explanation
            )
        )
    }

    private fun CustomLectureEntity.toDomainLecture(): Lecture {
        val totalSecs = (durationMinutes.coerceIn(5, 180)) * 60
        return Lecture(
            id = id,
            batchId = batchId,
            title = title,
            subject = subject,
            instructor = instructor,
            durationSeconds = totalSecs,
            isDemoFree = isDemoFree,
            summaryPoints = summary.split("\n").map { it.trim() }.filter { it.isNotEmpty() }
                .ifEmpty { listOf(summary) },
            keyFormulas = formula.split("\n").map { it.trim() }.filter { it.isNotEmpty() }
                .ifEmpty { listOf("Published by $instructor") },
            timestamps = listOf(
                LectureTimestamp("00:00 Introduction", 0),
                LectureTimestamp("10:00 Core Concept", (totalSecs / 3).coerceAtLeast(60))
            ),
            isRecordedFromLive = isRecordedFromLive,
            sourceLiveSessionId = sourceLiveSessionId.ifBlank { null },
            videoUrl = videoUrl
        )
    }

    suspend fun ensureProfile() {
        val existing = db.profileDao().getProfileOnce()
        if (existing == null) {
            db.profileDao().upsertProfile(
                StudentProfile(
                    id = "local_student",
                    displayName = "Champion",
                    examGoal = ExamGoal.IIT_JEE.name,
                    updatedAtMillis = System.currentTimeMillis()
                )
            )
        }
        ensureDefaultTeamAndAccess()
        ensureDefaultLiveSessions()
    }

    private suspend fun ensureDefaultTeamAndAccess() {
        if (db.teamAccessDao().getTeamMemberCount() > 0) return
        val now = System.currentTimeMillis()
        val initialMembers = listOf(
            TeamMemberEntity(
                id = "teacher_raghav",
                name = "Er. Raghav Sir",
                handle = "raghav.physics@kolistefre.edu",
                subjectOrDept = "Physics",
                role = StaffRole.TEACHER.name,
                updatedAtMillis = now
            ),
            TeamMemberEntity(
                id = "teacher_meera",
                name = "Dr. Meera Ma'am",
                handle = "meera.chem@kolistefre.edu",
                subjectOrDept = "Chemistry",
                role = StaffRole.TEACHER.name,
                updatedAtMillis = now - 1000
            ),
            TeamMemberEntity(
                id = "teacher_siddharth",
                name = "Prof. Siddharth Sir",
                handle = "siddharth.math@kolistefre.edu",
                subjectOrDept = "Mathematics",
                role = StaffRole.TEACHER.name,
                updatedAtMillis = now - 2000
            ),
            TeamMemberEntity(
                id = "staff_anita",
                name = "Anita Verma",
                handle = "anita.ops@kolistefre.edu",
                subjectOrDept = "Batch Operations",
                role = StaffRole.STAFF.name,
                updatedAtMillis = now - 3000
            ),
            TeamMemberEntity(
                id = "staff_vikram",
                name = "Vikram Rathore",
                handle = "vikram.academic@kolistefre.edu",
                subjectOrDept = "Polity & Admissions",
                role = StaffRole.TEACHER_AND_STAFF.name,
                updatedAtMillis = now - 4000
            )
        )
        db.teamAccessDao().upsertTeamMembers(initialMembers)

        val initialAssignments = listOf(
            TeacherBatchAccessEntity(
                id = "teacher_raghav__lakshya_jee_2027",
                teacherId = "teacher_raghav",
                batchId = "lakshya_jee_2027",
                assignedSubject = "Physics",
                createdAtMillis = now
            ),
            TeacherBatchAccessEntity(
                id = "teacher_raghav__arjuna_jee_2028",
                teacherId = "teacher_raghav",
                batchId = "arjuna_jee_2028",
                assignedSubject = "Physics",
                createdAtMillis = now - 500
            ),
            TeacherBatchAccessEntity(
                id = "teacher_meera__lakshya_jee_2027",
                teacherId = "teacher_meera",
                batchId = "lakshya_jee_2027",
                assignedSubject = "Chemistry",
                createdAtMillis = now - 1000
            ),
            TeacherBatchAccessEntity(
                id = "teacher_meera__parishram_class12_2027",
                teacherId = "teacher_meera",
                batchId = "parishram_class12_2027",
                assignedSubject = "Chemistry",
                createdAtMillis = now - 1500
            ),
            TeacherBatchAccessEntity(
                id = "teacher_siddharth__lakshya_jee_2027",
                teacherId = "teacher_siddharth",
                batchId = "lakshya_jee_2027",
                assignedSubject = "Mathematics",
                createdAtMillis = now - 2000
            ),
            TeacherBatchAccessEntity(
                id = "staff_vikram__sankalp_upsc_2027",
                teacherId = "staff_vikram",
                batchId = "sankalp_upsc_2027",
                assignedSubject = "Polity",
                createdAtMillis = now - 2500
            )
        )
        db.teamAccessDao().upsertTeacherBatchAccessList(initialAssignments)
    }

    private suspend fun ensureDefaultLiveSessions() {
        if (db.liveClassroomDao().getLiveSessionCount() > 0) return
        val now = System.currentTimeMillis()
        val liveSessionId = "live_lakshya_phy_01"
        val endedSessionId = "live_parishram_chem_01"
        val recordedLecId = "rec_parishram_chem_01"

        db.liveClassroomDao().upsertLiveSessions(
            listOf(
                LiveSessionEntity(
                    id = liveSessionId,
                    batchId = "lakshya_jee_2027",
                    batchTitle = "Lakshya JEE 2027",
                    title = "Electrostatics & Gauss Law: Live Ranker Session",
                    subject = "Physics",
                    teacherId = "teacher_raghav",
                    teacherName = "Er. Raghav Sir",
                    boardNote = "Solving JEE Advanced cavity electric field and symmetric flux numericals live with students.",
                    boardFormula = "Φ = ∮ E · dA = q_in / ε₀  |  E_cavity = ρ a / 3ε₀",
                    isDemoFree = false,
                    recordingEnabled = true,
                    recordingPublished = false,
                    recordedLectureId = "",
                    status = LiveSessionStatus.LIVE.name,
                    startedAtMillis = now - 720_000L,
                    endedAtMillis = 0L
                ),
                LiveSessionEntity(
                    id = endedSessionId,
                    batchId = "parishram_class12_2027",
                    batchTitle = "Parishram Class 12",
                    title = "SN1 vs SN2 Named Reactions Live Replay",
                    subject = "Chemistry",
                    teacherId = "teacher_meera",
                    teacherName = "Dr. Meera Ma'am",
                    boardNote = "Recorded live session covering stereochemistry of inversion vs racemization and Board PYQs.",
                    boardFormula = "SN2: Rate = k[RX][Nu⁻]  |  SN1: Rate = k[RX]",
                    isDemoFree = false,
                    recordingEnabled = true,
                    recordingPublished = true,
                    recordedLectureId = recordedLecId,
                    status = LiveSessionStatus.ENDED.name,
                    startedAtMillis = now - 7_200_000L,
                    endedAtMillis = now - 4_500_000L
                )
            )
        )

        db.customContentDao().insertCustomLecture(
            CustomLectureEntity(
                id = recordedLecId,
                batchId = "parishram_class12_2027",
                title = "Recorded Live: SN1 vs SN2 Named Reactions",
                subject = "Chemistry",
                instructor = "Dr. Meera Ma'am",
                durationMinutes = 45,
                isDemoFree = false,
                summary = "Recorded live class covering stereochemistry of inversion vs racemization and Board PYQs.",
                formula = "SN2: Rate = k[RX][Nu⁻]  |  SN1: Rate = k[RX]",
                isRecordedFromLive = true,
                sourceLiveSessionId = endedSessionId,
                createdAtMillis = now - 4_500_000L
            )
        )

        db.liveClassroomDao().insertChatMessages(
            listOf(
                LiveChatMessageEntity(
                    id = "chat_seed_1",
                    sessionId = liveSessionId,
                    senderName = "Er. Raghav Sir",
                    senderRole = "TEACHER",
                    message = "Welcome Champions! Today we solve 5 high-yield Gauss Law cavity problems. Drop doubts here!",
                    isDoubt = false,
                    createdAtMillis = now - 600_000L
                ),
                LiveChatMessageEntity(
                    id = "chat_seed_2",
                    sessionId = liveSessionId,
                    senderName = "Aarav Sharma",
                    senderRole = "STUDENT",
                    message = "Sir, is the field inside an off-center spherical cavity always uniform?",
                    isDoubt = true,
                    createdAtMillis = now - 420_000L
                ),
                LiveChatMessageEntity(
                    id = "chat_seed_3",
                    sessionId = liveSessionId,
                    senderName = "Er. Raghav Sir",
                    senderRole = "TEACHER",
                    message = "Yes Aarav! Vector superposition gives E = ρ·a / (3ε₀) pointing from sphere center to cavity center.",
                    isDoubt = false,
                    createdAtMillis = now - 300_000L
                ),
                LiveChatMessageEntity(
                    id = "chat_seed_4",
                    sessionId = endedSessionId,
                    senderName = "Dr. Meera Ma'am",
                    senderRole = "TEACHER",
                    message = "This live class recording is now available in Parishram Class 12 for revision!",
                    isDoubt = false,
                    createdAtMillis = now - 4_400_000L
                )
            )
        )
    }

    suspend fun updateDisplayName(displayName: String) {
        val cleanName = displayName.trim().ifBlank { "Champion" }.take(80)
        val existing = db.profileDao().getProfileOnce() ?: StudentProfile()
        db.profileDao().upsertProfile(
            existing.copy(
                displayName = cleanName,
                updatedAtMillis = System.currentTimeMillis()
            )
        )
    }

    suspend fun updateStudentDetails(
        displayName: String,
        phoneNumber: String,
        address: String
    ) {
        val cleanName = displayName.trim().ifBlank { "Champion" }.take(80)
        val cleanPhone = phoneNumber.trim().take(24)
        val cleanAddress = address.trim().take(240)
        val existing = db.profileDao().getProfileOnce() ?: StudentProfile()
        db.profileDao().upsertProfile(
            existing.copy(
                displayName = cleanName,
                phoneNumber = cleanPhone,
                address = cleanAddress,
                updatedAtMillis = System.currentTimeMillis()
            )
        )
    }

    suspend fun hydrateContactFromCloudIfBlank(
        cloudName: String,
        cloudPhone: String,
        cloudAddress: String
    ) {
        val existing = db.profileDao().getProfileOnce() ?: StudentProfile()
        val nextName = if (existing.displayName == "Champion" && cloudName.isNotBlank()) {
            cloudName.trim().take(80)
        } else {
            existing.displayName
        }
        val nextPhone = existing.phoneNumber.ifBlank { cloudPhone.trim().take(24) }
        val nextAddress = existing.address.ifBlank { cloudAddress.trim().take(240) }
        if (nextName != existing.displayName ||
            nextPhone != existing.phoneNumber ||
            nextAddress != existing.address
        ) {
            db.profileDao().upsertProfile(
                existing.copy(
                    displayName = nextName,
                    phoneNumber = nextPhone,
                    address = nextAddress,
                    updatedAtMillis = System.currentTimeMillis()
                )
            )
        }
    }

    suspend fun hydrateEnrollmentsFromCloudIfEmpty(
        cloudRecord: StudentCloudRecord,
        batchesById: Map<String, Batch>
    ) {
        val existing = db.enrollmentDao().getAllEnrollmentsOnce()
        val decodedRolls = cloudRecord.batchRollNumbers
            .mapNotNull { com.example.model.decodeBatchRollEntry(it) }
            .associateBy { it.batchId }
        val existingByBatchId = existing.associateBy { it.batchId }

        // 1) Backfill blank local roll numbers from cloud if available
        existing.forEach { local ->
            if (local.rollNumber.isBlank()) {
                val cloudRoll = decodedRolls[local.batchId]?.rollNumber?.takeIf { it.isNotBlank() }
                    ?: allocateRollNumber(local.batchId, local.batchTitle)
                db.enrollmentDao().updateRollNumber(local.batchId, cloudRoll)
            }
        }

        // 2) If local DB was empty (e.g. reinstall / second device), restore up to MAX_BATCHES_PER_STUDENT from cloud
        if (existing.isEmpty()) {
            val batchIdByTitleLower = batchesById.values.associate { it.title.trim().lowercase() to it.id }
            val candidateIds = (
                cloudRecord.enrolledBatchIds +
                    decodedRolls.keys +
                    cloudRecord.enrolledBatches.mapNotNull { batchIdByTitleLower[it.trim().lowercase()] }
                )
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .distinct()
                .take(MAX_BATCHES_PER_STUDENT)

            candidateIds.forEach { batchId ->
                if (!existingByBatchId.containsKey(batchId)) {
                    val batch = batchesById[batchId]
                    val rollEntry = decodedRolls[batchId]
                    val resolvedTitle = batch?.title
                        ?: rollEntry?.batchTitle?.takeIf { it.isNotBlank() }
                        ?: batchId
                    val resolvedRoll = rollEntry?.rollNumber?.takeIf { it.isNotBlank() }
                        ?: allocateRollNumber(batchId, resolvedTitle)
                    db.enrollmentDao().insertEnrollment(
                        BatchEnrollment(
                            batchId = batchId,
                            batchTitle = resolvedTitle,
                            examCategory = batch?.examGoal?.name ?: cloudRecord.examGoal,
                            status = EnrollmentStatus.ACTIVE.name,
                            rollNumber = resolvedRoll,
                            createdAtMillis = System.currentTimeMillis()
                        )
                    )
                }
            }
        }
    }

    suspend fun updateExamGoal(examGoal: ExamGoal) {
        val existing = db.profileDao().getProfileOnce() ?: StudentProfile()
        db.profileDao().upsertProfile(
            existing.copy(
                examGoal = examGoal.name,
                updatedAtMillis = System.currentTimeMillis()
            )
        )
    }

    suspend fun suspendEnrollmentForBlock(batchId: String): Boolean {
        val existing = db.enrollmentDao().getEnrollment(batchId) ?: return false
        db.enrollmentDao().deleteByBatchId(batchId)
        return true
    }

    suspend fun restoreEnrollmentOnUnblock(
        batchId: String,
        batchTitle: String,
        examGoalRaw: String,
        preservedRollNumber: String
    ): Boolean {
        val existing = db.enrollmentDao().getEnrollment(batchId)
        if (existing != null) return false
        val count = db.enrollmentDao().getEnrollmentCount()
        if (count >= MAX_BATCHES_PER_STUDENT) return false
        val cleanRoll = preservedRollNumber.trim().ifBlank {
            allocateRollNumber(batchId, batchTitle)
        }
        db.enrollmentDao().insertEnrollment(
            BatchEnrollment(
                batchId = batchId,
                batchTitle = batchTitle.ifBlank { batchId },
                examCategory = ExamGoal.fromRaw(examGoalRaw).name,
                status = EnrollmentStatus.ACTIVE.name,
                rollNumber = cleanRoll,
                createdAtMillis = System.currentTimeMillis()
            )
        )
        return true
    }

    suspend fun attemptEnrollOrLeaveBatch(batch: Batch): EnrollmentActionResult {
        val existing = db.enrollmentDao().getEnrollment(batch.id)
        if (existing != null) {
            db.enrollmentDao().deleteByBatchId(batch.id)
            return EnrollmentActionResult.Unenrolled(batch.title)
        }

        val accessMode = BatchAccessMode.fromRaw(db.batchAccessDao().getPolicy(batch.id)?.accessMode)
        if (accessMode == BatchAccessMode.LOCKED) {
            return EnrollmentActionResult.Locked("${batch.title} is currently locked by Staff.")
        }

        val currentCount = db.enrollmentDao().getEnrollmentCount()
        if (currentCount >= MAX_BATCHES_PER_STUDENT) {
            return EnrollmentActionResult.LimitReached(
                "Limit reached: A student can enroll in at most $MAX_BATCHES_PER_STUDENT batches at a time. Leave a batch first."
            )
        }

        if (accessMode == BatchAccessMode.APPROVAL_REQUIRED) {
            val pending = db.batchAccessDao().getPendingRequestForBatch(batch.id)
            if (pending != null) {
                return EnrollmentActionResult.RequestSubmitted("Access request for ${batch.title} is already pending Staff approval.")
            }
            val studentName = db.profileDao().getProfileOnce()?.displayName ?: "Champion"
            db.batchAccessDao().upsertRequest(
                BatchAccessRequestEntity(
                    id = UUID.randomUUID().toString(),
                    batchId = batch.id,
                    batchTitle = batch.title,
                    studentName = studentName,
                    status = AccessRequestStatus.PENDING.name,
                    createdAtMillis = System.currentTimeMillis()
                )
            )
            return EnrollmentActionResult.RequestSubmitted("Access request sent to Staff for ${batch.title}.")
        }

        val assignedRoll = allocateRollNumber(batch.id, batch.title)
        db.enrollmentDao().insertEnrollment(
            BatchEnrollment(
                batchId = batch.id,
                batchTitle = batch.title,
                examCategory = batch.examGoal.name,
                status = EnrollmentStatus.ACTIVE.name,
                rollNumber = assignedRoll,
                createdAtMillis = System.currentTimeMillis()
            )
        )
        return EnrollmentActionResult.Enrolled(batch.title, assignedRoll)
    }

    suspend fun prepareBatchCheckout(batch: Batch): CheckoutPreparationResult {
        val existing = db.enrollmentDao().getEnrollment(batch.id)
        if (existing != null) {
            db.enrollmentDao().deleteByBatchId(batch.id)
            return CheckoutPreparationResult.Unenrolled(batch.title)
        }

        val accessMode = BatchAccessMode.fromRaw(db.batchAccessDao().getPolicy(batch.id)?.accessMode)
        if (accessMode == BatchAccessMode.LOCKED) {
            return CheckoutPreparationResult.Locked("${batch.title} is currently locked by Staff.")
        }

        val currentCount = db.enrollmentDao().getEnrollmentCount()
        if (currentCount >= MAX_BATCHES_PER_STUDENT) {
            return CheckoutPreparationResult.LimitReached(
                "Limit reached: A student can enroll in at most $MAX_BATCHES_PER_STUDENT batches at a time. Leave a batch first."
            )
        }

        if (accessMode == BatchAccessMode.APPROVAL_REQUIRED) {
            val pending = db.batchAccessDao().getPendingRequestForBatch(batch.id)
            if (pending != null) {
                return CheckoutPreparationResult.RequestSubmitted(
                    "Access request for ${batch.title} is already pending Staff approval."
                )
            }
            val studentName = db.profileDao().getProfileOnce()?.displayName ?: "Champion"
            db.batchAccessDao().upsertRequest(
                BatchAccessRequestEntity(
                    id = UUID.randomUUID().toString(),
                    batchId = batch.id,
                    batchTitle = batch.title,
                    studentName = studentName,
                    status = AccessRequestStatus.PENDING.name,
                    createdAtMillis = System.currentTimeMillis()
                )
            )
            return CheckoutPreparationResult.RequestSubmitted(
                "Access request sent to Staff for ${batch.title}."
            )
        }

        val amountPaise = parsePriceToPaise(batch.priceTag)
        if (amountPaise <= 0L) {
            val assignedRoll = allocateRollNumber(batch.id, batch.title)
            db.enrollmentDao().insertEnrollment(
                BatchEnrollment(
                    batchId = batch.id,
                    batchTitle = batch.title,
                    examCategory = batch.examGoal.name,
                    status = EnrollmentStatus.ACTIVE.name,
                    rollNumber = assignedRoll,
                    createdAtMillis = System.currentTimeMillis()
                )
            )
            return CheckoutPreparationResult.FreeEnrolled(batch.title, assignedRoll)
        }

        return CheckoutPreparationResult.PaymentRequired(
            batch = batch,
            amountPaise = amountPaise
        )
    }

    suspend fun enrollAfterFreeCoupon(batch: Batch, couponCode: String): EnrollmentActionResult {
        val existing = db.enrollmentDao().getEnrollment(batch.id)
        if (existing != null) {
            return EnrollmentActionResult.Enrolled(batch.title, existing.rollNumber)
        }
        val count = db.enrollmentDao().getEnrollmentCount()
        if (count >= MAX_BATCHES_PER_STUDENT) {
            return EnrollmentActionResult.LimitReached(
                "Limit reached: Max $MAX_BATCHES_PER_STUDENT batches allowed per student. Leave an active batch first."
            )
        }
        val assignedRoll = allocateRollNumber(batch.id, batch.title)
        db.enrollmentDao().insertEnrollment(
            BatchEnrollment(
                batchId = batch.id,
                batchTitle = batch.title,
                examCategory = batch.examGoal.name,
                status = EnrollmentStatus.ACTIVE.name,
                rollNumber = assignedRoll,
                createdAtMillis = System.currentTimeMillis()
            )
        )
        db.paymentTransactionDao().upsertTransaction(
            PaymentTransactionEntity(
                id = "cpn_${UUID.randomUUID().toString().take(8)}",
                batchId = batch.id,
                batchTitle = batch.title,
                amountPaise = 0L,
                currency = "INR",
                orderId = "COUPON_$couponCode",
                paymentId = couponCode,
                status = PaymentStatus.SUCCESS.name,
                message = "100% Free Enrollment with Coupon $couponCode",
                createdAtMillis = System.currentTimeMillis(),
                userUid = currentUserUidOrEmpty()
            )
        )
        return EnrollmentActionResult.Enrolled(batch.title, assignedRoll)
    }

    suspend fun initiatePaymentOrder(
        batch: Batch,
        amountPaise: Long,
        overrideKeyId: String? = null,
        overrideBackendUrl: String? = null
    ): OrderCreationResult {
        val currentCount = db.enrollmentDao().getEnrollmentCount()
        if (db.enrollmentDao().getEnrollment(batch.id) == null && currentCount >= MAX_BATCHES_PER_STUDENT) {
            return OrderCreationResult.Error(
                "Max $MAX_BATCHES_PER_STUDENT batches allowed per student. Leave an active batch before purchasing another."
            )
        }
        val studentName = db.profileDao().getProfileOnce()?.displayName ?: "Champion"
        val cfg = db.gatewayConfigDao().getConfigOnce()
        val effectiveKey = overrideKeyId?.takeIf { it.isNotBlank() } ?: cfg?.publicKeyId
        val effectiveUrl = overrideBackendUrl?.takeIf { it.isNotBlank() } ?: cfg?.backendBaseUrl
        val result = paymentGateway.createOrder(
            batchId = batch.id,
            batchTitle = batch.title,
            amountPaise = amountPaise,
            studentName = studentName,
            overrideKeyId = effectiveKey,
            overrideBackendUrl = effectiveUrl
        )
        when (result) {
            is OrderCreationResult.Ready -> {
                db.paymentTransactionDao().upsertTransaction(
                    PaymentTransactionEntity(
                        id = result.orderId.ifBlank { "pending_${batch.id}_${System.currentTimeMillis()}" },
                        batchId = batch.id,
                        batchTitle = batch.title,
                        amountPaise = result.amountPaise,
                        currency = result.currency,
                        orderId = result.orderId,
                        paymentId = "",
                        status = PaymentStatus.CREATED.name,
                        message = if (result.orderId.isNotBlank()) {
                            "Order created via Razorpay backend"
                        } else {
                            "Instant Razorpay checkout initiated"
                        },
                        createdAtMillis = System.currentTimeMillis(),
                        userUid = currentUserUidOrEmpty()
                    )
                )
            }
            is OrderCreationResult.Error -> {
                db.paymentTransactionDao().upsertTransaction(
                    PaymentTransactionEntity(
                        id = "err_${UUID.randomUUID().toString().take(8)}",
                        batchId = batch.id,
                        batchTitle = batch.title,
                        amountPaise = amountPaise,
                        currency = "INR",
                        orderId = "",
                        paymentId = "",
                        status = PaymentStatus.FAILED.name,
                        message = result.message,
                        createdAtMillis = System.currentTimeMillis(),
                        userUid = currentUserUidOrEmpty()
                    )
                )
            }
            is OrderCreationResult.NotConfigured -> Unit
        }
        return result
    }

    suspend fun resolvePendingPaymentTx(orderId: String): PaymentTransactionEntity? {
        if (orderId.isNotBlank()) {
            db.paymentTransactionDao().getTransactionByOrderId(orderId)?.let { return it }
        }
        return db.paymentTransactionDao().getLatestCreatedTransaction()
    }

    suspend fun verifyAndCompletePayment(
        batch: Batch,
        amountPaise: Long,
        orderId: String,
        paymentId: String,
        signature: String,
        overrideKeyId: String? = null,
        overrideBackendUrl: String? = null
    ): PaymentVerificationResult {
        if (paymentId.isBlank()) {
            return PaymentVerificationResult.Failed("Missing Razorpay payment reference.")
        }
        val txId = orderId.ifBlank { paymentId.ifBlank { UUID.randomUUID().toString() } }
        db.paymentTransactionDao().upsertTransaction(
            PaymentTransactionEntity(
                id = txId,
                batchId = batch.id,
                batchTitle = batch.title,
                amountPaise = amountPaise,
                currency = "INR",
                orderId = orderId,
                paymentId = paymentId,
                status = PaymentStatus.VERIFICATION_PENDING.name,
                message = "Completing enrollment for payment $paymentId...",
                createdAtMillis = System.currentTimeMillis(),
                userUid = currentUserUidOrEmpty()
            )
        )

        val cfg = db.gatewayConfigDao().getConfigOnce()
        val effectiveKey = overrideKeyId?.takeIf { it.isNotBlank() } ?: cfg?.publicKeyId
        val effectiveUrl = overrideBackendUrl?.takeIf { it.isNotBlank() } ?: cfg?.backendBaseUrl
        val verification = paymentGateway.verifyPayment(
            batchId = batch.id,
            orderId = orderId,
            paymentId = paymentId,
            signature = signature,
            overrideKeyId = effectiveKey,
            overrideBackendUrl = effectiveUrl
        )

        return when (verification) {
            is PaymentVerificationResult.RejectedByServer -> {
                db.paymentTransactionDao().upsertTransaction(
                    PaymentTransactionEntity(
                        id = txId,
                        batchId = batch.id,
                        batchTitle = batch.title,
                        amountPaise = amountPaise,
                        currency = "INR",
                        orderId = orderId,
                        paymentId = paymentId,
                        status = PaymentStatus.FAILED.name,
                        message = verification.message,
                        createdAtMillis = System.currentTimeMillis(),
                        userUid = currentUserUidOrEmpty()
                    )
                )
                PaymentVerificationResult.Failed(verification.message)
            }
            is PaymentVerificationResult.Failed -> {
                db.paymentTransactionDao().upsertTransaction(
                    PaymentTransactionEntity(
                        id = txId,
                        batchId = batch.id,
                        batchTitle = batch.title,
                        amountPaise = amountPaise,
                        currency = "INR",
                        orderId = orderId,
                        paymentId = paymentId,
                        status = PaymentStatus.FAILED.name,
                        message = verification.message,
                        createdAtMillis = System.currentTimeMillis(),
                        userUid = currentUserUidOrEmpty()
                    )
                )
                verification
            }
            is PaymentVerificationResult.Verified,
            is PaymentVerificationResult.BackendUnavailable -> {
                val receipt = (verification as? PaymentVerificationResult.Verified)?.receiptNumber ?: paymentId
                val existing = db.enrollmentDao().getEnrollment(batch.id)
                val count = db.enrollmentDao().getEnrollmentCount()
                if (existing == null && count >= MAX_BATCHES_PER_STUDENT) {
                    val limitMsg = "Payment captured ($paymentId), but $MAX_BATCHES_PER_STUDENT-batch limit was reached. Contact Staff support for batch slot swap."
                    db.paymentTransactionDao().upsertTransaction(
                        PaymentTransactionEntity(
                            id = txId,
                            batchId = batch.id,
                            batchTitle = batch.title,
                            amountPaise = amountPaise,
                            currency = "INR",
                            orderId = orderId,
                            paymentId = paymentId,
                            status = PaymentStatus.FAILED.name,
                            message = limitMsg,
                            createdAtMillis = System.currentTimeMillis(),
                            userUid = currentUserUidOrEmpty()
                        )
                    )
                    PaymentVerificationResult.Failed(limitMsg)
                } else {
                    if (existing == null) {
                        val assignedRoll = allocateRollNumber(batch.id, batch.title)
                        db.enrollmentDao().insertEnrollment(
                            BatchEnrollment(
                                batchId = batch.id,
                                batchTitle = batch.title,
                                examCategory = batch.examGoal.name,
                                status = EnrollmentStatus.ACTIVE.name,
                                rollNumber = assignedRoll,
                                createdAtMillis = System.currentTimeMillis()
                            )
                        )
                    }
                    val successSummary = if (verification is PaymentVerificationResult.Verified) {
                        "Verified • Receipt #$receipt"
                    } else {
                        "Payment Captured • Instant Unlock #$receipt"
                    }
                    db.paymentTransactionDao().upsertTransaction(
                        PaymentTransactionEntity(
                            id = txId,
                            batchId = batch.id,
                            batchTitle = batch.title,
                            amountPaise = amountPaise,
                            currency = "INR",
                            orderId = orderId,
                            paymentId = paymentId,
                            status = PaymentStatus.SUCCESS.name,
                            message = successSummary,
                            createdAtMillis = System.currentTimeMillis(),
                            userUid = currentUserUidOrEmpty()
                        )
                    )
                    PaymentVerificationResult.Verified(
                        receiptNumber = receipt,
                        message = "Payment successful! ${batch.title} unlocked immediately."
                    )
                }
            }
        }
    }

    suspend fun saveAdminGatewayConfig(
        publicKeyId: String,
        backendBaseUrl: String,
        serverSecretNote: String
    ): String {
        val cleanKey = publicKeyId.trim()
        val cleanUrl = backendBaseUrl.trim()
        val cleanNote = serverSecretNote.trim().ifBlank { "Stored securely on backend server only" }.take(120)

        if (cleanKey.isEmpty() && cleanUrl.isEmpty()) {
            db.gatewayConfigDao().clearConfig()
            return "Cleared Admin gateway configuration."
        }
        if (cleanKey.isEmpty() || !paymentGateway.isValidPublicKey(cleanKey)) {
            return "Enter a valid public Razorpay Key ID (e.g. rzp_test_... or rzp_live_...). Never put secret keys here."
        }
        if (cleanUrl.isNotEmpty() && !paymentGateway.isValidHttpsBackendUrl(cleanUrl)) {
            return "Backend URL must be a valid public HTTPS URL (e.g. https://pay.yourdomain.com/)."
        }

        db.gatewayConfigDao().upsertConfig(
            GatewayConfigEntity(
                id = "master_gateway",
                publicKeyId = cleanKey,
                backendBaseUrl = cleanUrl,
                serverSecretNote = cleanNote,
                updatedBy = "Master Admin",
                updatedAtMillis = System.currentTimeMillis()
            )
        )
        return if (cleanUrl.isNotEmpty()) {
            "Payment gateway & verification server activated for all students!"
        } else {
            "Razorpay Key ID activated for instant student batch checkout!"
        }
    }

    suspend fun clearAdminGatewayConfig(): String {
        db.gatewayConfigDao().clearConfig()
        return "Cleared Admin gateway settings."
    }

    suspend fun recordPaymentFailure(
        batch: Batch,
        amountPaise: Long,
        orderId: String,
        code: Int,
        message: String
    ) {
        val txId = orderId.ifBlank { "fail_${UUID.randomUUID().toString().take(8)}" }
        db.paymentTransactionDao().upsertTransaction(
            PaymentTransactionEntity(
                id = txId,
                batchId = batch.id,
                batchTitle = batch.title,
                amountPaise = amountPaise,
                currency = "INR",
                orderId = orderId,
                paymentId = "",
                status = PaymentStatus.FAILED.name,
                message = "Payment cancelled/failed ($code): ${message.take(140)}",
                createdAtMillis = System.currentTimeMillis(),
                userUid = currentUserUidOrEmpty()
            )
        )
    }

    suspend fun setBatchAccessMode(batchId: String, mode: BatchAccessMode) {
        db.batchAccessDao().upsertPolicy(
            BatchAccessPolicyEntity(
                batchId = batchId,
                accessMode = mode.name,
                updatedAtMillis = System.currentTimeMillis()
            )
        )
    }

    suspend fun approveAccessRequest(request: BatchAccessRequestEntity, batch: Batch?): String {
        val existing = db.enrollmentDao().getEnrollment(request.batchId)
        var rollText = existing?.rollNumber.orEmpty()
        if (existing == null) {
            val count = db.enrollmentDao().getEnrollmentCount()
            if (count >= MAX_BATCHES_PER_STUDENT) {
                return "Cannot approve: student already has $MAX_BATCHES_PER_STUDENT active batches. Revoke one batch first."
            }
            rollText = allocateRollNumber(request.batchId, request.batchTitle)
            db.enrollmentDao().insertEnrollment(
                BatchEnrollment(
                    batchId = request.batchId,
                    batchTitle = request.batchTitle,
                    examCategory = batch?.examGoal?.name ?: ExamGoal.IIT_JEE.name,
                    status = EnrollmentStatus.ACTIVE.name,
                    rollNumber = rollText,
                    createdAtMillis = System.currentTimeMillis()
                )
            )
        }
        db.batchAccessDao().upsertRequest(
            request.copy(status = AccessRequestStatus.APPROVED.name)
        )
        return "Approved batch access for ${request.batchTitle} (Roll No: $rollText)"
    }

    suspend fun rejectAccessRequest(request: BatchAccessRequestEntity) {
        db.batchAccessDao().upsertRequest(
            request.copy(status = AccessRequestStatus.REJECTED.name)
        )
    }

    suspend fun staffGrantBatchEnrollment(batch: Batch): String {
        val existing = db.enrollmentDao().getEnrollment(batch.id)
        if (existing != null) {
            return "Student is already enrolled in ${batch.title} (Roll No: ${existing.rollNumber})"
        }
        val count = db.enrollmentDao().getEnrollmentCount()
        if (count >= MAX_BATCHES_PER_STUDENT) {
            return "Max $MAX_BATCHES_PER_STUDENT batches allowed per student. Revoke one active batch first."
        }
        val assignedRoll = allocateRollNumber(batch.id, batch.title)
        db.enrollmentDao().insertEnrollment(
            BatchEnrollment(
                batchId = batch.id,
                batchTitle = batch.title,
                examCategory = batch.examGoal.name,
                status = EnrollmentStatus.ACTIVE.name,
                rollNumber = assignedRoll,
                createdAtMillis = System.currentTimeMillis()
            )
        )
        return "Granted access to ${batch.title} (Roll No: $assignedRoll)"
    }

    suspend fun staffRevokeBatchEnrollment(batchId: String) {
        db.enrollmentDao().deleteByBatchId(batchId)
    }

    suspend fun createCustomCourse(
        title: String,
        subtitle: String,
        examGoal: ExamGoal,
        priceTag: String,
        subjectsCsv: String,
        facultyName: String,
        facultySubject: String,
        coverImageUri: String,
        isTrending: Boolean,
        tagLabel: String,
        batchManagerName: String,
        batchManagerEmail: String
    ): CustomBatchEntity {
        val slug = title.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').take(24)
            .ifBlank { "batch" }
        val id = "course_${slug}_${UUID.randomUUID().toString().take(6)}"
        val cleanPrice = priceTag.trim().ifBlank { "₹3,499" }.take(40)
        val cleanTag = tagLabel.trim().uppercase().ifBlank {
            if (isTrending) "TRENDING" else "COURSE"
        }.take(32)
        val entity = CustomBatchEntity(
            id = id,
            title = title.trim().take(120),
            subtitle = subtitle.trim().take(600),
            examGoalName = examGoal.name,
            startDate = "Launched Today • Live + Recorded",
            priceTag = cleanPrice,
            subjectsCsv = subjectsCsv.trim().ifBlank { facultySubject }.take(200),
            facultyName = facultyName.trim().ifBlank { "Senior Faculty" }.take(80),
            facultySubject = facultySubject.trim().ifBlank { "Physics" }.take(60),
            coverImageUri = coverImageUri.trim().take(245_000),
            isTrending = isTrending,
            tagLabel = cleanTag,
            batchManagerName = batchManagerName.trim().take(80),
            batchManagerEmail = batchManagerEmail.trim().lowercase().take(160),
            createdAtMillis = System.currentTimeMillis()
        )
        db.customContentDao().insertCustomBatch(entity)
        return entity
    }

    suspend fun deleteCustomBatch(batchId: String) {
        db.customContentDao().deleteCustomBatch(batchId)
    }

    suspend fun setCustomBatchTrending(batchId: String, isTrending: Boolean, tagLabel: String) {
        db.customContentDao().updateCustomBatchTrending(batchId, isTrending, tagLabel)
    }

    suspend fun getTeamMember(memberId: String): TeamMemberEntity? {
        return db.teamAccessDao().getTeamMember(memberId)
    }

    suspend fun addTeamMember(
        name: String,
        handle: String,
        subjectOrDept: String,
        role: StaffRole,
        managedBatchId: String = "",
        managedBatchTitle: String = ""
    ): TeamMemberEntity? {
        val cleanName = name.trim().take(80)
        if (cleanName.isEmpty()) return null
        val cleanHandle = handle.trim().lowercase()
        val slug = cleanName.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').take(20)
        val existingByEmail = db.teamAccessDao().observeTeamMembers().first()
            .firstOrNull { it.handle.trim().equals(cleanHandle, ignoreCase = true) }
        val id = existingByEmail?.id ?: "tm_${slug}_${UUID.randomUUID().toString().take(5)}"
        val cleanSubject = subjectOrDept.trim().ifBlank {
            when {
                role.isBatchManager -> "Batch Manager"
                role.canTeach -> "Physics"
                else -> "Operations"
            }
        }
        val member = TeamMemberEntity(
            id = id,
            name = cleanName,
            handle = cleanHandle.ifBlank { "${slug.ifBlank { "member" }}@kolistefre.edu" },
            subjectOrDept = cleanSubject,
            role = role.name,
            managedBatchId = managedBatchId.trim().take(64),
            managedBatchTitle = managedBatchTitle.trim().take(120),
            updatedAtMillis = System.currentTimeMillis()
        )
        db.teamAccessDao().upsertTeamMember(member)
        if (role.canTeach && member.managedBatchId.isNotBlank()) {
            db.teamAccessDao().deleteAllAccessForTeacher(member.id)
            db.teamAccessDao().upsertTeacherBatchAccess(
                TeacherBatchAccessEntity(
                    id = "${member.id}__${member.managedBatchId}",
                    teacherId = member.id,
                    batchId = member.managedBatchId,
                    assignedSubject = member.subjectOrDept,
                    assignedBy = "Batch Manager",
                    createdAtMillis = System.currentTimeMillis()
                )
            )
        }
        return member
    }

    suspend fun updateTeamMemberEmail(memberId: String, email: String): TeamMemberEntity? {
        val existing = db.teamAccessDao().getTeamMember(memberId) ?: return null
        val updated = existing.copy(
            handle = email.trim().lowercase(),
            updatedAtMillis = System.currentTimeMillis()
        )
        db.teamAccessDao().upsertTeamMember(updated)
        return updated
    }

    suspend fun syncTeamMembersFromCloudGrants(
        grants: List<RoleGrant>,
        docIdForEmail: (String) -> String,
        removeStaleCloudMembers: Boolean = false
    ) {
        val existing = db.teamAccessDao().observeTeamMembers().first()
        val grantEmails = grants.map { it.email.trim().lowercase() }.filter { it.isNotBlank() }.toSet()
        if (removeStaleCloudMembers) {
            existing.forEach { local ->
                val emailLower = local.handle.trim().lowercase()
                if (emailLower.isNotBlank() &&
                    !emailLower.endsWith("@kolistefre.edu") &&
                    emailLower !in grantEmails
                ) {
                    db.teamAccessDao().deleteAllAccessForTeacher(local.id)
                    db.teamAccessDao().deleteTeamMember(local.id)
                }
            }
        }
        if (grants.isEmpty()) return
        val now = System.currentTimeMillis()
        grants.forEach { grant ->
            val emailLower = grant.email.trim().lowercase()
            if (emailLower.isBlank()) return@forEach
            val matched = existing.firstOrNull {
                it.handle.trim().equals(emailLower, ignoreCase = true)
            }
            val targetId = matched?.id ?: docIdForEmail(emailLower)
            val role = StaffRole.fromRaw(grant.role)
            val cleanBatchId = grant.managedBatchId.trim().take(64)
            val cleanBatchTitle = grant.managedBatchTitle.trim().take(120)
            val subject = grant.subjectOrDept.ifBlank { matched?.subjectOrDept ?: "Faculty" }
            db.teamAccessDao().upsertTeamMember(
                TeamMemberEntity(
                    id = targetId,
                    name = grant.name.ifBlank { matched?.name ?: emailLower.substringBefore("@") },
                    handle = emailLower,
                    subjectOrDept = subject,
                    role = role.name,
                    managedBatchId = cleanBatchId,
                    managedBatchTitle = cleanBatchTitle,
                    updatedAtMillis = now
                )
            )
            if (role.canTeach && cleanBatchId.isNotBlank()) {
                db.teamAccessDao().deleteAllAccessForTeacher(targetId)
                db.teamAccessDao().upsertTeacherBatchAccess(
                    TeacherBatchAccessEntity(
                        id = "${targetId}__${cleanBatchId}",
                        teacherId = targetId,
                        batchId = cleanBatchId,
                        assignedSubject = subject,
                        assignedBy = "Batch Manager",
                        createdAtMillis = now
                    )
                )
            }
        }
    }

    suspend fun ensureSignedInTeamMember(grant: RoleGrant, fallbackDocId: String): String {
        val emailLower = grant.email.trim().lowercase()
        val existing = db.teamAccessDao().observeTeamMembers().first()
            .firstOrNull { it.handle.trim().equals(emailLower, ignoreCase = true) }
        val targetId = existing?.id ?: fallbackDocId
        val role = StaffRole.fromRaw(grant.role)
        val cleanBatchId = grant.managedBatchId.trim().take(64)
        val cleanBatchTitle = grant.managedBatchTitle.trim().take(120)
        val subject = grant.subjectOrDept.ifBlank { existing?.subjectOrDept ?: "Faculty" }
        db.teamAccessDao().upsertTeamMember(
            TeamMemberEntity(
                id = targetId,
                name = grant.name.ifBlank { existing?.name ?: emailLower.substringBefore("@") },
                handle = emailLower,
                subjectOrDept = subject,
                role = role.name,
                managedBatchId = cleanBatchId,
                managedBatchTitle = cleanBatchTitle,
                updatedAtMillis = System.currentTimeMillis()
            )
        )
        if (role.canTeach && cleanBatchId.isNotBlank()) {
            db.teamAccessDao().deleteAllAccessForTeacher(targetId)
            db.teamAccessDao().upsertTeacherBatchAccess(
                TeacherBatchAccessEntity(
                    id = "${targetId}__${cleanBatchId}",
                    teacherId = targetId,
                    batchId = cleanBatchId,
                    assignedSubject = subject,
                    assignedBy = "Batch Manager",
                    createdAtMillis = System.currentTimeMillis()
                )
            )
        }
        return targetId
    }

    suspend fun updateTeamMemberManagedBatch(
        memberId: String,
        managedBatchId: String,
        managedBatchTitle: String
    ): TeamMemberEntity? {
        val existing = db.teamAccessDao().getTeamMember(memberId) ?: return null
        val updated = existing.copy(
            managedBatchId = managedBatchId.trim().take(64),
            managedBatchTitle = managedBatchTitle.trim().take(120),
            updatedAtMillis = System.currentTimeMillis()
        )
        db.teamAccessDao().upsertTeamMember(updated)
        return updated
    }

    suspend fun updateTeamMemberRole(memberId: String, newRole: StaffRole): String {
        val existing = db.teamAccessDao().getTeamMember(memberId) ?: return "Member not found."
        db.teamAccessDao().upsertTeamMember(
            existing.copy(
                role = newRole.name,
                updatedAtMillis = System.currentTimeMillis()
            )
        )
        return "${existing.name} role updated to ${newRole.label}"
    }

    suspend fun removeTeamMember(memberId: String): TeamMemberEntity? {
        val existing = db.teamAccessDao().getTeamMember(memberId)
        db.teamAccessDao().deleteAllAccessForTeacher(memberId)
        db.teamAccessDao().deleteTeamMember(memberId)
        return existing
    }

    suspend fun removeTeamMemberByEmailOrId(memberId: String, emailLower: String): TeamMemberEntity? {
        val cleanEmail = emailLower.trim().lowercase()
        val all = db.teamAccessDao().observeTeamMembers().first()
        val targets = all.filter {
            (memberId.isNotBlank() && it.id == memberId) ||
                (cleanEmail.isNotBlank() && it.handle.trim().equals(cleanEmail, ignoreCase = true))
        }
        targets.forEach { t ->
            db.teamAccessDao().deleteAllAccessForTeacher(t.id)
            db.teamAccessDao().deleteTeamMember(t.id)
        }
        return targets.firstOrNull()
    }

    suspend fun setTeacherBatchAccess(
        teacherId: String,
        batch: Batch,
        assignedSubject: String,
        grant: Boolean
    ): String {
        val member = db.teamAccessDao().getTeamMember(teacherId) ?: return "Teacher not found."
        val role = StaffRole.fromRaw(member.role)
        if (grant && !role.canTeach) {
            return "Assign Teacher role to ${member.name} before granting batch teaching access."
        }
        return if (grant) {
            db.teamAccessDao().upsertTeacherBatchAccess(
                TeacherBatchAccessEntity(
                    id = "${teacherId}__${batch.id}",
                    teacherId = teacherId,
                    batchId = batch.id,
                    assignedSubject = assignedSubject.trim().ifBlank { member.subjectOrDept },
                    assignedBy = "Admin",
                    createdAtMillis = System.currentTimeMillis()
                )
            )
            "${member.name} can now teach in ${batch.title}"
        } else {
            db.teamAccessDao().deleteTeacherBatchAccess(teacherId, batch.id)
            "Removed ${member.name}'s teaching access for ${batch.title}"
        }
    }

    suspend fun publishLectureFromTeacher(
        teacherId: String,
        batchId: String,
        title: String,
        subject: String,
        instructor: String,
        durationMinutes: Int,
        isDemoFree: Boolean,
        summary: String,
        formula: String,
        videoUrl: String = "",
        customLectureId: String = ""
    ): String {
        val teacher = db.teamAccessDao().getTeamMember(teacherId)
            ?: return "Select an active Teacher profile first."
        val role = StaffRole.fromRaw(teacher.role)
        if (!role.canTeach) {
            return "${teacher.name} does not have an active Teacher role."
        }
        val assigned = db.teamAccessDao().getTeacherBatchAccess(teacherId, batchId)
            ?: return "Access denied: Admin has not assigned this batch to ${teacher.name}."

        db.customContentDao().insertCustomLecture(
            CustomLectureEntity(
                id = customLectureId.trim().ifBlank { "t_lec_${UUID.randomUUID().toString().take(8)}" },
                batchId = batchId,
                title = title.trim(),
                subject = subject.trim().ifBlank { assigned.assignedSubject },
                instructor = instructor.trim().ifBlank { teacher.name },
                durationMinutes = durationMinutes.coerceIn(5, 180),
                isDemoFree = isDemoFree,
                summary = summary.trim(),
                formula = formula.trim(),
                videoUrl = videoUrl.trim().take(1000),
                createdAtMillis = System.currentTimeMillis()
            )
        )
        return "Lecture published to batch!"
    }

    suspend fun startLiveClass(
        teacherId: String,
        batch: Batch,
        title: String,
        subject: String,
        boardNote: String,
        boardFormula: String,
        isDemoFree: Boolean,
        recordingEnabled: Boolean,
        videoUrl: String = ""
    ): Pair<String, String?> {
        val teacher = db.teamAccessDao().getTeamMember(teacherId)
            ?: return "Select an active Teacher profile first." to null
        val role = StaffRole.fromRaw(teacher.role)
        if (!role.canTeach) {
            return "${teacher.name} does not have an active Teacher role." to null
        }
        val assigned = db.teamAccessDao().getTeacherBatchAccess(teacherId, batch.id)
            ?: return "Access denied: Admin has not assigned ${batch.title} to ${teacher.name}." to null

        val cleanTitle = title.trim().ifBlank { "${assigned.assignedSubject} Live Class" }
        val sessionId = "live_${UUID.randomUUID().toString().take(8)}"
        val now = System.currentTimeMillis()
        val session = LiveSessionEntity(
            id = sessionId,
            batchId = batch.id,
            batchTitle = batch.title,
            title = cleanTitle,
            subject = subject.trim().ifBlank { assigned.assignedSubject },
            teacherId = teacher.id,
            teacherName = teacher.name,
            boardNote = boardNote.trim().ifBlank { "Live interactive class & doubt solving in ${batch.title}." },
            boardFormula = boardFormula.trim().ifBlank { "Live Board Notes • ${batch.title}" },
            isDemoFree = isDemoFree,
            recordingEnabled = recordingEnabled,
            recordingPublished = false,
            recordedLectureId = "",
            status = LiveSessionStatus.LIVE.name,
            startedAtMillis = now,
            endedAtMillis = 0L,
            videoUrl = videoUrl.trim().take(1000)
        )
        db.liveClassroomDao().upsertLiveSession(session)
        db.liveClassroomDao().insertChatMessage(
            LiveChatMessageEntity(
                id = "chat_${UUID.randomUUID().toString().take(8)}",
                sessionId = sessionId,
                senderName = teacher.name,
                senderRole = "TEACHER",
                message = "Live class started for ${batch.title}! ${if (recordingEnabled) "Recording is ON." else "Live only mode."} Ask your doubts below.",
                isDoubt = false,
                createdAtMillis = now
            )
        )
        return "Live Class started for ${batch.title}!" to sessionId
    }

    suspend fun updateLiveBoard(sessionId: String, boardNote: String, boardFormula: String): String {
        val existing = db.liveClassroomDao().getLiveSession(sessionId) ?: return "Live session not found."
        db.liveClassroomDao().upsertLiveSession(
            existing.copy(
                boardNote = boardNote.trim().ifBlank { existing.boardNote },
                boardFormula = boardFormula.trim().ifBlank { existing.boardFormula }
            )
        )
        return "Live board updated for all students"
    }

    suspend fun updateLiveVideoUrl(sessionId: String, videoUrl: String): String {
        val existing = db.liveClassroomDao().getLiveSession(sessionId) ?: return "Live session not found."
        val cleanUrl = videoUrl.trim().take(1000)
        db.liveClassroomDao().upsertLiveSession(existing.copy(videoUrl = cleanUrl))
        return if (cleanUrl.isNotEmpty()) {
            "In-app video stream updated for all students!"
        } else {
            "Video stream removed (switched to board mode)."
        }
    }

    suspend fun toggleLiveRecordingSetting(sessionId: String, enabled: Boolean): String {
        val existing = db.liveClassroomDao().getLiveSession(sessionId) ?: return "Session not found."
        db.liveClassroomDao().upsertLiveSession(existing.copy(recordingEnabled = enabled))
        return if (enabled) "Live recording enabled" else "Live recording paused"
    }

    suspend fun endLiveClass(sessionId: String, publishRecording: Boolean): String {
        val existing = db.liveClassroomDao().getLiveSession(sessionId) ?: return "Live session not found."
        val now = System.currentTimeMillis()
        val elapsedMins = (((now - existing.startedAtMillis) / 60_000L).toInt()).coerceIn(15, 180)
        val lectureId = existing.recordedLectureId.ifBlank { "rec_${existing.id}" }

        if (publishRecording) {
            db.customContentDao().insertCustomLecture(
                CustomLectureEntity(
                    id = lectureId,
                    batchId = existing.batchId,
                    title = "Recorded Live: ${existing.title}",
                    subject = existing.subject,
                    instructor = existing.teacherName,
                    durationMinutes = elapsedMins,
                    isDemoFree = existing.isDemoFree,
                    summary = existing.boardNote,
                    formula = existing.boardFormula,
                    isRecordedFromLive = true,
                    sourceLiveSessionId = existing.id,
                    videoUrl = existing.videoUrl,
                    createdAtMillis = now
                )
            )
        }

        db.liveClassroomDao().upsertLiveSession(
            existing.copy(
                status = LiveSessionStatus.ENDED.name,
                endedAtMillis = now,
                recordingPublished = publishRecording,
                recordedLectureId = if (publishRecording) lectureId else existing.recordedLectureId
            )
        )

        db.liveClassroomDao().insertChatMessage(
            LiveChatMessageEntity(
                id = "chat_${UUID.randomUUID().toString().take(8)}",
                sessionId = existing.id,
                senderName = existing.teacherName,
                senderRole = "TEACHER",
                message = if (publishRecording) {
                    "Class ended. Recorded video is now available in ${existing.batchTitle}!"
                } else {
                    "Live class ended."
                },
                isDoubt = false,
                createdAtMillis = now
            )
        )
        return if (publishRecording) {
            "Live ended & recorded video published to ${existing.batchTitle}!"
        } else {
            "Live class ended (recording not published yet)."
        }
    }

    suspend fun setRecordedLiveAvailability(sessionId: String, makeAvailable: Boolean): String {
        val existing = db.liveClassroomDao().getLiveSession(sessionId) ?: return "Session not found."
        val lectureId = existing.recordedLectureId.ifBlank { "rec_${existing.id}" }
        val elapsedMins = if (existing.endedAtMillis > existing.startedAtMillis) {
            (((existing.endedAtMillis - existing.startedAtMillis) / 60_000L).toInt()).coerceIn(15, 180)
        } else {
            35
        }
        return if (makeAvailable) {
            db.customContentDao().insertCustomLecture(
                CustomLectureEntity(
                    id = lectureId,
                    batchId = existing.batchId,
                    title = "Recorded Live: ${existing.title}",
                    subject = existing.subject,
                    instructor = existing.teacherName,
                    durationMinutes = elapsedMins,
                    isDemoFree = existing.isDemoFree,
                    summary = existing.boardNote,
                    formula = existing.boardFormula,
                    isRecordedFromLive = true,
                    sourceLiveSessionId = existing.id,
                    videoUrl = existing.videoUrl,
                    createdAtMillis = System.currentTimeMillis()
                )
            )
            db.liveClassroomDao().upsertLiveSession(
                existing.copy(
                    recordingEnabled = true,
                    recordingPublished = true,
                    recordedLectureId = lectureId
                )
            )
            "Recorded video is now available in ${existing.batchTitle}!"
        } else {
            if (existing.recordedLectureId.isNotBlank()) {
                db.customContentDao().deleteCustomLecture(existing.recordedLectureId)
            }
            db.liveClassroomDao().upsertLiveSession(
                existing.copy(recordingPublished = false)
            )
            "Recorded video hidden from ${existing.batchTitle}"
        }
    }

    suspend fun getLiveSessionOnce(sessionId: String): LiveSessionEntity? =
        db.liveClassroomDao().getLiveSession(sessionId)

    suspend fun upsertLiveSessionLocal(session: LiveSessionEntity) {
        db.liveClassroomDao().upsertLiveSession(session)
    }

    suspend fun sendLiveChatMessage(
        sessionId: String,
        senderName: String,
        senderRole: String,
        message: String,
        isDoubt: Boolean
    ): LiveChatMessageEntity? {
        val clean = message.trim().take(400)
        if (clean.isEmpty()) return null
        val entity = LiveChatMessageEntity(
            id = "chat_${UUID.randomUUID().toString().take(8)}",
            sessionId = sessionId,
            senderName = senderName.trim().ifBlank { "Student" },
            senderRole = senderRole,
            message = clean,
            isDoubt = isDoubt,
            createdAtMillis = System.currentTimeMillis()
        )
        db.liveClassroomDao().insertChatMessage(entity)
        return entity
    }

    suspend fun publishCustomTest(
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
    ): CustomQuizEntity? {
        val validQuestions = questions.filter {
            it.prompt.isNotBlank() &&
                it.optionA.isNotBlank() &&
                it.optionB.isNotBlank() &&
                it.optionC.isNotBlank() &&
                it.optionD.isNotBlank()
        }
        val first = validQuestions.firstOrNull() ?: return null
        val roleLabel = createdByRole.trim().ifBlank { "Teacher" }
        val jsonArray = JSONArray().apply {
            validQuestions.forEach { q ->
                put(
                    JSONObject().apply {
                        put("prompt", q.prompt.trim())
                        put("optionA", q.optionA.trim())
                        put("optionB", q.optionB.trim())
                        put("optionC", q.optionC.trim())
                        put("optionD", q.optionD.trim())
                        put("correctIndex", q.correctIndex.coerceIn(0, 3))
                        put(
                            "explanation",
                            q.explanation.trim().ifBlank { "Solution verified by $roleLabel." }
                        )
                    }
                )
            }
        }
        val entity = CustomQuizEntity(
            id = "c_quiz_${UUID.randomUUID().toString().take(8)}",
            title = title.trim(),
            subject = subject.trim().ifBlank { "Physics" },
            examGoalName = examGoal.name,
            durationMinutes = durationMinutes.coerceIn(2, 180),
            questionPrompt = first.prompt.trim(),
            optionA = first.optionA.trim(),
            optionB = first.optionB.trim(),
            optionC = first.optionC.trim(),
            optionD = first.optionD.trim(),
            correctIndex = first.correctIndex.coerceIn(0, 3),
            explanation = first.explanation.trim().ifBlank { "Solution verified by $roleLabel." },
            createdAtMillis = System.currentTimeMillis(),
            questionsJson = jsonArray.toString(),
            marksPerCorrect = marksPerCorrect.coerceIn(1, 10),
            negativeMark = negativeMark.coerceIn(0, 5),
            difficulty = difficulty.trim().ifBlank { "Test Series" },
            createdByRole = roleLabel,
            isUniversal = isUniversal,
            targetBatchId = if (isUniversal) "" else targetBatchId.trim().take(64),
            targetBatchTitle = if (isUniversal) "All Students" else targetBatchTitle.trim().take(120)
        )
        db.customContentDao().insertCustomQuiz(entity)
        return entity
    }

    suspend fun deleteCustomTest(quizId: String) {
        db.customContentDao().deleteCustomQuiz(quizId)
    }

    suspend fun publishQuizFromTeacher(
        title: String,
        subject: String,
        examGoal: ExamGoal,
        durationMinutes: Int,
        questionPrompt: String,
        optionA: String,
        optionB: String,
        optionC: String,
        optionD: String,
        correctIndex: Int,
        explanation: String,
        targetBatchId: String = "",
        targetBatchTitle: String = ""
    ) {
        publishCustomTest(
            title = title,
            subject = subject,
            examGoal = examGoal,
            durationMinutes = durationMinutes,
            marksPerCorrect = 4,
            negativeMark = 1,
            difficulty = "Teacher DPP",
            createdByRole = "Teacher",
            isUniversal = false,
            targetBatchId = targetBatchId,
            targetBatchTitle = targetBatchTitle,
            questions = listOf(
                DraftTestQuestion(
                    prompt = questionPrompt,
                    optionA = optionA,
                    optionB = optionB,
                    optionC = optionC,
                    optionD = optionD,
                    correctIndex = correctIndex,
                    explanation = explanation
                )
            )
        )
    }

    suspend fun replyToStudentDoubt(noteId: String, replyText: String, teacherName: String) {
        val existing = db.studyNoteDao().getNoteById(noteId) ?: return
        db.studyNoteDao().upsertNote(
            existing.copy(
                teacherReply = replyText.trim(),
                answeredBy = teacherName.trim().ifBlank { "Faculty" },
                resolved = true,
                updatedAtMillis = System.currentTimeMillis()
            )
        )
    }

    suspend fun upsertLectureProgress(
        lectureId: String,
        batchId: String,
        completed: Boolean,
        bookmarked: Boolean,
        watchedSeconds: Long
    ) {
        db.lectureProgressDao().upsertProgress(
            LectureProgress(
                lectureId = lectureId,
                batchId = batchId,
                completed = completed,
                bookmarked = bookmarked,
                watchedSeconds = watchedSeconds.coerceAtLeast(0L),
                updatedAtMillis = System.currentTimeMillis()
            )
        )
    }

    suspend fun saveQuizAttempt(
        quiz: Quiz,
        score: Int,
        maxScore: Int,
        correctCount: Int,
        totalQuestions: Int,
        timeSpentSeconds: Int
    ) {
        db.quizAttemptDao().insertAttempt(
            QuizAttempt(
                id = UUID.randomUUID().toString(),
                quizId = quiz.id,
                quizTitle = quiz.title,
                subject = quiz.subject,
                score = score.toLong(),
                maxScore = maxScore.toLong(),
                correctCount = correctCount.toLong(),
                totalQuestions = totalQuestions.toLong(),
                timeSpentSeconds = timeSpentSeconds.toLong(),
                createdAtMillis = System.currentTimeMillis()
            )
        )
    }

    suspend fun createStudyNote(title: String, content: String, subject: String) {
        val now = System.currentTimeMillis()
        db.studyNoteDao().upsertNote(
            StudyNote(
                id = UUID.randomUUID().toString(),
                title = title.trim().take(120),
                content = content.trim().take(2000),
                subject = subject.trim().ifBlank { "Physics" }.take(40),
                resolved = false,
                teacherReply = "",
                answeredBy = "",
                createdAtMillis = now,
                updatedAtMillis = now
            )
        )
    }

    suspend fun updateStudyNote(
        noteId: String,
        title: String,
        content: String,
        subject: String,
        resolved: Boolean
    ) {
        val existing = db.studyNoteDao().getNoteById(noteId)
        val now = System.currentTimeMillis()
        db.studyNoteDao().upsertNote(
            StudyNote(
                id = noteId,
                title = title.trim().take(120),
                content = content.trim().take(2000),
                subject = subject.trim().ifBlank { "Physics" }.take(40),
                resolved = resolved,
                teacherReply = existing?.teacherReply ?: "",
                answeredBy = existing?.answeredBy ?: "",
                createdAtMillis = existing?.createdAtMillis ?: now,
                updatedAtMillis = now
            )
        )
    }

    suspend fun deleteStudyNote(noteId: String) {
        db.studyNoteDao().deleteNoteById(noteId)
    }

    suspend fun clearPersonalStudentData() {
        db.enrollmentDao().clearEnrollments()
        db.lectureProgressDao().clearProgress()
        db.quizAttemptDao().clearAttempts()
        db.studyNoteDao().clearNotes()
        db.paymentTransactionDao().clearTransactions()
        db.profileDao().clearProfile()
    }
}
