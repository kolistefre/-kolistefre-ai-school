package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.data.BatchManagerAndNotificationRepository
import com.example.data.BatchNotificationCategory
import com.example.data.CheckoutPreparationResult
import com.example.data.CloudArchivedBatch
import com.example.data.CloudBatchNotification
import com.example.data.CloudBatchStudentRestriction
import com.example.data.CloudBatchTeamAssignment
import com.example.data.CloudCoupon
import com.example.data.CloudCourse
import com.example.data.CloudCustomQuiz
import com.example.data.CloudDeletedStudentAccount
import com.example.data.CloudHelplineConfig
import com.example.data.CloudLiveClassNote
import com.example.data.CloudLivePoll
import com.example.data.CloudLivePollVote
import com.example.data.CloudManagerActivityLog
import com.example.data.CloudSupportTicket
import com.example.data.CouponDiscountEvaluation
import com.example.data.CourseCatalogRepository
import com.example.data.CustomerServiceRepository
import com.example.data.CurriculumCatalog
import com.example.data.GatewayConfigStatus
import com.example.data.LiveClassroomAndAccessRepository
import com.example.data.OrderCreationResult
import com.example.data.PaymentVerificationResult
import com.example.data.QuizAndCouponRepository
import com.example.data.ResolvedAppAccess
import com.example.data.RoleAccessRepository
import com.example.data.RoleGrant
import com.example.data.StudentCloudRecord
import com.example.data.StudentDirectoryRepository
import com.example.data.StudentSyncPayload
import com.example.data.SupportTicketStatus
import com.example.data.VidyaRepository
import com.example.data.isMasterAdminEmail
import com.example.data.isValidAuthorizedEmail
import com.example.model.Batch
import com.example.model.BatchAccessMode
import com.example.model.BatchAccessRequestEntity
import com.example.model.BatchEnrollment
import com.example.model.CustomLectureEntity
import com.example.model.DraftTestQuestion
import com.example.model.ExamGoal
import com.example.model.FacultyMember
import com.example.model.GatewayConfigEntity
import com.example.model.Lecture
import com.example.model.LectureProgress
import com.example.model.LectureTimestamp
import com.example.model.LiveChatMessageEntity
import com.example.model.LiveSessionEntity
import com.example.model.LiveSessionStatus
import com.example.model.PaymentTransactionEntity
import com.example.model.Quiz
import com.example.model.QuizAttempt
import com.example.model.StaffRole
import com.example.model.StudentProfile
import com.example.model.StudyNote
import com.example.model.TeacherBatchAccessEntity
import com.example.model.TeamMemberEntity
import com.example.model.UiState
import com.example.model.encodeBatchRollEntry
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

import com.example.data.EnrollmentActionResult

data class CheckoutSessionState(
    val batch: Batch,
    val originalAmountPaise: Long,
    val amountPaise: Long,
    val appliedCouponCode: String? = null,
    val discountPaise: Long = 0L
)

data class RazorpayLaunchRequest(
    val keyId: String,
    val orderId: String,
    val amountPaise: Long,
    val currency: String,
    val batchTitle: String,
    val studentName: String
)

@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
class VidyaViewModel(
    private val repository: VidyaRepository,
    private val roleAccessRepository: RoleAccessRepository,
    private val studentDirectoryRepository: StudentDirectoryRepository,
    private val courseCatalogRepository: CourseCatalogRepository,
    private val customerServiceRepository: CustomerServiceRepository,
    private val quizAndCouponRepository: QuizAndCouponRepository,
    private val batchManagerRepository: BatchManagerAndNotificationRepository,
    private val liveClassroomRepository: LiveClassroomAndAccessRepository,
    private val signedInUid: String,
    private val signedInEmail: String,
    private val isEmailVerified: Boolean
) : ViewModel() {

    val isMasterAdmin: Boolean = isMasterAdminEmail(signedInEmail, isEmailVerified)
    private val roleRetryTrigger = MutableStateFlow(0)
    private val manuallyLeftBatchIds = mutableSetOf<String>()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _enrollmentAlert = MutableStateFlow<String?>(null)
    val enrollmentAlert: StateFlow<String?> = _enrollmentAlert.asStateFlow()

    private val _forcedSignOutNotice = MutableStateFlow<String?>(null)
    val forcedSignOutNotice: StateFlow<String?> = _forcedSignOutNotice.asStateFlow()

    private val _initialDeletionCheckDone = MutableStateFlow(isMasterAdmin || signedInUid.isBlank())
    private val _globalAccountDeleted = MutableStateFlow(false)

    private val _selectedTeacherId = MutableStateFlow("teacher_raghav")
    val selectedTeacherId: StateFlow<String> = _selectedTeacherId.asStateFlow()

    private val _openedLiveSessionId = MutableStateFlow<String?>(null)
    val openedLiveSessionId: StateFlow<String?> = _openedLiveSessionId.asStateFlow()

    private val _observedLiveSessionId = MutableStateFlow<String?>(null)

    private val _checkoutSession = MutableStateFlow<CheckoutSessionState?>(null)
    val checkoutSession: StateFlow<CheckoutSessionState?> = _checkoutSession.asStateFlow()

    private val _isPaymentBusy = MutableStateFlow(false)
    val isPaymentBusy: StateFlow<Boolean> = _isPaymentBusy.asStateFlow()

    private val _checkoutErrorMessage = MutableStateFlow<String?>(null)
    val checkoutErrorMessage: StateFlow<String?> = _checkoutErrorMessage.asStateFlow()

    private val _razorpayLaunchRequest = MutableStateFlow<RazorpayLaunchRequest?>(null)
    val razorpayLaunchRequest: StateFlow<RazorpayLaunchRequest?> = _razorpayLaunchRequest.asStateFlow()

    private val _unlockedBatchToOpen = MutableStateFlow<String?>(null)
    val unlockedBatchToOpen: StateFlow<String?> = _unlockedBatchToOpen.asStateFlow()

    private val cloudGatewayConfigFlow = customerServiceRepository.observeGatewayConfig()
        .catch { emit(null) }

    val gatewayConfigEntity: StateFlow<GatewayConfigEntity?> =
        combine(
            repository.observeGatewayConfig(),
            cloudGatewayConfigFlow
        ) { localCfg, cloudCfg ->
            val cloudMapped = cloudCfg?.takeIf { it.publicKeyId.isNotBlank() }?.let { cloud ->
                GatewayConfigEntity(
                    id = "master_gateway",
                    publicKeyId = cloud.publicKeyId,
                    backendBaseUrl = cloud.backendBaseUrl,
                    serverSecretNote = cloud.serverSecretNote,
                    updatedBy = "Master Admin (Cloud)",
                    updatedAtMillis = (cloud.updatedAt?.seconds ?: 0L) * 1000L
                )
            }
            cloudMapped ?: localCfg
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = null
        )

    val gatewayConfigStatus: StateFlow<GatewayConfigStatus> =
        gatewayConfigEntity.map { cfg ->
            repository.computeGatewayStatus(
                overrideKeyId = cfg?.publicKeyId,
                overrideBackendUrl = cfg?.backendBaseUrl
            )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = repository.getGatewayConfigStatusSnapshot()
        )

    private var activeOrderBatch: Batch? = null
    private var activeOrderAmountPaise: Long = 0L
    private var activeOrderId: String = ""

    val profileState: StateFlow<UiState<StudentProfile?>> =
        repository.observeProfile()
            .toUiStateFlow("Failed to load student profile")

    val enrollmentsState: StateFlow<UiState<List<BatchEnrollment>>> =
        repository.observeEnrollments()
            .toUiStateFlow("Failed to load enrolled batches")

    val lectureProgressState: StateFlow<UiState<List<LectureProgress>>> =
        repository.observeLectureProgress()
            .toUiStateFlow("Failed to load lecture progress")

    val quizAttemptsState: StateFlow<UiState<List<QuizAttempt>>> =
        repository.observeQuizAttempts()
            .toUiStateFlow("Failed to load test history")

    val studyNotesState: StateFlow<UiState<List<StudyNote>>> =
        repository.observeStudyNotes()
            .toUiStateFlow("Failed to load study notes")

    private val cloudCoursesFlow: Flow<List<CloudCourse>> =
        courseCatalogRepository.observeCloudCourses()
            .catch { emit(emptyList()) }

    private val archivedBatchesFlow: Flow<List<CloudArchivedBatch>> =
        courseCatalogRepository.observeArchivedBatches()
            .catch { emit(emptyList()) }

    val archivedBatchesState: StateFlow<List<CloudArchivedBatch>> =
        archivedBatchesFlow.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = emptyList()
        )

    private val _locallyRemovedBatchIds = MutableStateFlow<Set<String>>(emptySet())

    private val cloudLiveSessionsFlow = liveClassroomRepository.observeCloudLiveSessions()
        .catch { emit(emptyList()) }

    val allBatches: StateFlow<List<Batch>> =
        combine(
            combine(
                repository.observeAllBatches(),
                cloudCoursesFlow,
                repository.observeCustomLectures(),
                cloudLiveSessionsFlow
            ) { localAndCatalog, cloudCourses, customLectures, cloudLiveSessions ->
                val recordedFromCloud = cloudLiveSessions
                    .filter { it.status == LiveSessionStatus.ENDED.name && it.recordingPublished }
                    .map { session ->
                        val mins = if (session.endedAtMillis > session.startedAtMillis) {
                            (((session.endedAtMillis - session.startedAtMillis) / 60_000L).toInt()).coerceIn(15, 180)
                        } else 35
                        val totalSecs = mins * 60
                        val isUploadedLecture = session.id.startsWith("up_")
                        Lecture(
                            id = "rec_${session.id}",
                            batchId = session.batchId,
                            title = if (isUploadedLecture) session.title else "Recorded Live: ${session.title}",
                            subject = session.subject,
                            instructor = session.teacherName,
                            durationSeconds = totalSecs,
                            isDemoFree = false,
                            summaryPoints = session.boardNote.split("\n").map { it.trim() }.filter { it.isNotEmpty() }
                                .ifEmpty {
                                    listOf(
                                        if (isUploadedLecture) "Uploaded lecture by ${session.teacherName}"
                                        else "Live class recording by ${session.teacherName}"
                                    )
                                },
                            keyFormulas = session.boardFormula.split("\n").map { it.trim() }.filter { it.isNotEmpty() }
                                .ifEmpty { listOf(if (isUploadedLecture) "Published by ${session.teacherName}" else "Live Board Notes") },
                            timestamps = listOf(
                                LectureTimestamp(if (isUploadedLecture) "00:00 Introduction" else "00:00 Live Intro", 0),
                                LectureTimestamp("10:00 Core Concept", (totalSecs / 3).coerceAtLeast(60))
                            ),
                            isRecordedFromLive = !isUploadedLecture,
                            sourceLiveSessionId = if (isUploadedLecture) null else session.id,
                            videoUrl = session.videoUrl
                        )
                    }

                val lecturesByBatch = customLectures.groupBy { it.batchId }
                val cloudMapped = cloudCourses.map { cloud ->
                    val goal = ExamGoal.fromRaw(cloud.examGoalName)
                    val bannerRes = when (goal) {
                        ExamGoal.NEET -> R.drawable.img_batch_neet
                        ExamGoal.UPSC, ExamGoal.BOARDS_10 -> R.drawable.img_batch_upsc
                        else -> R.drawable.img_batch_jee
                    }
                    val subjects = cloud.subjectsCsv.split(",")
                        .map { it.trim() }
                        .filter { it.isNotEmpty() }
                        .ifEmpty { listOf("General") }
                    val localBatchLectures = lecturesByBatch[cloud.id].orEmpty().map { ent ->
                        val totalSecs = (ent.durationMinutes.coerceIn(5, 180)) * 60
                        Lecture(
                            id = ent.id,
                            batchId = ent.batchId,
                            title = ent.title,
                            subject = ent.subject,
                            instructor = ent.instructor,
                            durationSeconds = totalSecs,
                            isDemoFree = ent.isDemoFree,
                            summaryPoints = ent.summary.split("\n").map { it.trim() }.filter { it.isNotEmpty() }
                                .ifEmpty { listOf(ent.summary) },
                            keyFormulas = ent.formula.split("\n").map { it.trim() }.filter { it.isNotEmpty() }
                                .ifEmpty { listOf("Published by ${ent.instructor}") },
                            timestamps = listOf(
                                LectureTimestamp("00:00 Introduction", 0),
                                LectureTimestamp("10:00 Core Concept", (totalSecs / 3).coerceAtLeast(60))
                            ),
                            isRecordedFromLive = ent.isRecordedFromLive,
                            sourceLiveSessionId = ent.sourceLiveSessionId.ifBlank { null },
                            videoUrl = ent.videoUrl
                        )
                    }
                    val cloudRecs = recordedFromCloud.filter { it.batchId == cloud.id }
                    val batchLectures = (localBatchLectures + cloudRecs).distinctBy { it.id }
                    val creatorTag = cloud.tagLabel.ifBlank {
                        if (cloud.isTrending) "TRENDING"
                        else if (cloud.createdByRole.equals("Admin", ignoreCase = true)) "ADMIN COURSE"
                        else "STAFF COURSE"
                    }
                    Batch(
                        id = cloud.id,
                        title = cloud.title,
                        subtitle = cloud.subtitle,
                        examGoal = goal,
                        startDate = cloud.startDate,
                        priceTag = cloud.priceTag,
                        originalPriceTag = cloud.originalPriceTag,
                        tagLabel = creatorTag,
                        bannerRes = bannerRes,
                        faculty = listOf(
                            FacultyMember(
                                name = cloud.facultyName.ifBlank { "Senior Faculty" },
                                subject = cloud.facultySubject.ifBlank { "General" },
                                experience = "Faculty"
                            )
                        ),
                        subjects = subjects,
                        totalLecturesLabel = "${batchLectures.size} Lectures • ${cloud.createdByRole} Published",
                        lectures = batchLectures,
                        coverImageUri = cloud.coverImageUri,
                        isTrending = cloud.isTrending,
                        batchManagerName = cloud.batchManagerName,
                        batchManagerEmail = cloud.batchManagerEmail
                    )
                }
                val mergedStatic = localAndCatalog.map { batch ->
                    val cloudRecs = recordedFromCloud.filter { it.batchId == batch.id }
                    if (cloudRecs.isEmpty()) batch
                    else batch.copy(lectures = (batch.lectures + cloudRecs).distinctBy { it.id })
                }
                (cloudMapped + mergedStatic).distinctBy { it.id }
            },
            archivedBatchesFlow,
            _locallyRemovedBatchIds
        ) { mergedBatches, archivedCloud, removedLocalIds ->
            val excludedIds = archivedCloud.map { it.batchId.ifBlank { it.id } }.toSet() + removedLocalIds
            mergedBatches.filter { it.id !in excludedIds }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = CurriculumCatalog.batches
        )

    private val cloudQuizzesFlow: Flow<List<CloudCustomQuiz>> =
        quizAndCouponRepository.observeCloudQuizzes()
            .catch { emit(emptyList()) }

    val allQuizzes: StateFlow<List<Quiz>> =
        combine(
            repository.observeAllQuizzes(),
            cloudQuizzesFlow
        ) { localQuizzes, cloudQuizzes ->
            val cloudMapped = cloudQuizzes.mapNotNull { quizAndCouponRepository.cloudQuizToDomain(it) }
            (cloudMapped + localQuizzes).distinctBy { it.id }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = CurriculumCatalog.quizzes
        )

    val cloudCouponsState: StateFlow<List<CloudCoupon>> =
        quizAndCouponRepository.observeCloudCoupons()
            .catch { emit(emptyList()) }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = emptyList()
            )

    val accessPolicies: StateFlow<Map<String, BatchAccessMode>> =
        repository.observeAccessPolicies()
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = emptyMap()
            )

    val accessRequests: StateFlow<List<BatchAccessRequestEntity>> =
        repository.observeAccessRequests()
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = emptyList()
            )

    val teamMembers: StateFlow<List<TeamMemberEntity>> =
        repository.observeTeamMembers()
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = emptyList()
            )

    val teacherBatchAccess: StateFlow<List<TeacherBatchAccessEntity>> =
        repository.observeTeacherBatchAccess()
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = emptyList()
            )

    val liveSessions: StateFlow<List<LiveSessionEntity>> =
        combine(
            repository.observeLiveSessions(),
            cloudLiveSessionsFlow
        ) { localSessions, cloudSessions ->
            val cloudMapped = cloudSessions.map { it.toEntity() }
            val byId = LinkedHashMap<String, LiveSessionEntity>()
            localSessions.forEach { byId[it.id] = it }
            cloudMapped.forEach { cloud ->
                val local = byId[cloud.id]
                byId[cloud.id] = when {
                    local == null -> cloud
                    cloud.status == LiveSessionStatus.ENDED.name && local.status != LiveSessionStatus.ENDED.name ->
                        cloud.copy(
                            isDemoFree = local.isDemoFree,
                            recordedLectureId = if (cloud.recordingPublished) local.recordedLectureId.ifBlank { "rec_${cloud.id}" } else ""
                        )
                    local.endedAtMillis > cloud.endedAtMillis -> local
                    else -> cloud.copy(isDemoFree = local.isDemoFree)
                }
            }
            byId.values.sortedByDescending { it.startedAtMillis }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = emptyList()
        )

    private val cloudLiveChatFlow = liveClassroomRepository.observeCloudLiveChatMessages()
        .catch { emit(emptyList()) }

    val liveChatMessages: StateFlow<List<LiveChatMessageEntity>> =
        combine(
            repository.observeAllLiveChat(),
            cloudLiveChatFlow
        ) { localMessages, cloudMessages ->
            val cloudMapped = cloudMessages.map { it.toEntity() }
            (cloudMapped + localMessages)
                .distinctBy { it.id }
                .sortedBy { it.createdAtMillis }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = emptyList()
        )

    val myRestrictionsState: StateFlow<List<CloudBatchStudentRestriction>> =
        liveClassroomRepository.observeMyRestrictions()
            .catch { emit(emptyList()) }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = emptyList()
            )

    val blockedBatchIds: StateFlow<Set<String>> =
        myRestrictionsState.map { list ->
            list.filter { it.blocked }.map { it.batchId }.toSet()
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = emptySet()
        )

    val myStudentDeletionsState: StateFlow<List<CloudDeletedStudentAccount>> =
        liveClassroomRepository.observeMyStudentDeletions()
            .catch { emit(emptyList()) }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = emptyList()
            )

    val adminStudentDeletionsState: StateFlow<List<CloudDeletedStudentAccount>> =
        if (isMasterAdmin) {
            liveClassroomRepository.observeAllStudentDeletionsForAdmin()
                .catch { emit(emptyList()) }
                .stateIn(
                    scope = viewModelScope,
                    started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                    initialValue = emptyList()
                )
        } else {
            MutableStateFlow<List<CloudDeletedStudentAccount>>(emptyList()).asStateFlow()
        }

    val activeSessionPolls: StateFlow<List<CloudLivePoll>> =
        _observedLiveSessionId.flatMapLatest { sid ->
            if (sid.isNullOrBlank()) {
                flowOf(emptyList())
            } else {
                liveClassroomRepository.observePollsForSession(sid).catch { emit(emptyList()) }
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = emptyList()
        )

    val activeSessionVotes: StateFlow<List<CloudLivePollVote>> =
        _observedLiveSessionId.flatMapLatest { sid ->
            if (sid.isNullOrBlank()) {
                flowOf(emptyList())
            } else {
                liveClassroomRepository.observeVotesForSession(sid).catch { emit(emptyList()) }
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = emptyList()
        )

    val allLiveClassNotes: StateFlow<List<CloudLiveClassNote>> =
        liveClassroomRepository.observeAllLiveClassNotes()
            .catch { emit(emptyList()) }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = emptyList()
            )

    val paymentTransactions: StateFlow<List<PaymentTransactionEntity>> =
        repository.observePaymentTransactions()
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = emptyList()
            )

    val myPaymentTransactions: StateFlow<List<PaymentTransactionEntity>> =
        repository.observeMyPaymentTransactions(signedInUid)
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = emptyList()
            )

    val appAccessState: StateFlow<UiState<ResolvedAppAccess>> =
        if (isMasterAdmin) {
            MutableStateFlow<UiState<ResolvedAppAccess>>(UiState.Success(ResolvedAppAccess.Admin)).asStateFlow()
        } else if (signedInEmail.isBlank() || !isEmailVerified) {
            MutableStateFlow<UiState<ResolvedAppAccess>>(UiState.Success(ResolvedAppAccess.StudentOnly)).asStateFlow()
        } else {
            roleRetryTrigger.flatMapLatest {
                roleAccessRepository.observeMyRoleGrant(signedInEmail)
                    .map<RoleGrant?, UiState<ResolvedAppAccess>> { grant ->
                        if (grant == null) {
                            UiState.Success(ResolvedAppAccess.StudentOnly)
                        } else {
                            when (StaffRole.fromRaw(grant.role)) {
                                StaffRole.TEACHER -> {
                                    val teacherId = repository.ensureSignedInTeamMember(
                                        grant = grant,
                                        fallbackDocId = roleAccessRepository.grantDocIdForEmail(grant.email)
                                    )
                                    _selectedTeacherId.value = teacherId
                                    UiState.Success(ResolvedAppAccess.TeacherOnly(grant))
                                }
                                StaffRole.STAFF -> {
                                    repository.ensureSignedInTeamMember(
                                        grant = grant,
                                        fallbackDocId = roleAccessRepository.grantDocIdForEmail(grant.email)
                                    )
                                    UiState.Success(ResolvedAppAccess.StaffOnly(grant))
                                }
                                StaffRole.TEACHER_AND_STAFF -> {
                                    val teacherId = repository.ensureSignedInTeamMember(
                                        grant = grant,
                                        fallbackDocId = roleAccessRepository.grantDocIdForEmail(grant.email)
                                    )
                                    _selectedTeacherId.value = teacherId
                                    UiState.Success(ResolvedAppAccess.TeacherAndStaff(grant))
                                }
                                StaffRole.BATCH_MANAGER -> {
                                    repository.ensureSignedInTeamMember(
                                        grant = grant,
                                        fallbackDocId = roleAccessRepository.grantDocIdForEmail(grant.email)
                                    )
                                    UiState.Success(ResolvedAppAccess.BatchManagerOnly(grant))
                                }
                                StaffRole.STUDENT_DATA_VIEWER -> {
                                    repository.ensureSignedInTeamMember(
                                        grant = grant,
                                        fallbackDocId = roleAccessRepository.grantDocIdForEmail(grant.email)
                                    )
                                    UiState.Success(ResolvedAppAccess.StudentDataOnly(grant))
                                }
                                StaffRole.INACTIVE -> UiState.Success(ResolvedAppAccess.StudentOnly)
                            }
                        }
                    }
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        val rootError = firestoreError ?: error
                        emit(UiState.Error(rootError.message ?: "Failed to verify role permissions"))
                    }
            }.stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )
        }

    val cloudRoleGrantsState: StateFlow<UiState<List<RoleGrant>>> =
        if (!isMasterAdmin) {
            MutableStateFlow<UiState<List<RoleGrant>>>(UiState.Success(emptyList())).asStateFlow()
        } else {
            roleAccessRepository.observeAllRoleGrants()
                .onEach { grants ->
                    repository.syncTeamMembersFromCloudGrants(
                        grants = grants,
                        docIdForEmail = { email -> roleAccessRepository.grantDocIdForEmail(email) },
                        removeStaleCloudMembers = true
                    )
                    courseCatalogRepository.syncStaffAccessEmails(grants)
                    quizAndCouponRepository.syncTeacherAccessEmails(grants)
                    batchManagerRepository.syncBatchManagerEmails(grants)
                }
                .map<List<RoleGrant>, UiState<List<RoleGrant>>> { UiState.Success(it) }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val rootError = firestoreError ?: error
                    emit(UiState.Error(rootError.message ?: "Failed to sync authorized emails"))
                }
                .stateIn(
                    scope = viewModelScope,
                    started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                    initialValue = UiState.Loading
                )
        }

    val batchManagerHiredGrantsState: StateFlow<List<RoleGrant>> =
        appAccessState.flatMapLatest { accessState ->
            when {
                isMasterAdmin -> cloudRoleGrantsState.map { (it as? UiState.Success)?.data.orEmpty() }
                accessState is UiState.Success && accessState.data is ResolvedAppAccess.BatchManagerOnly -> {
                    roleAccessRepository.observeGrantsManagedBy(signedInEmail)
                        .onEach { hired ->
                            repository.syncTeamMembersFromCloudGrants(
                                grants = hired,
                                docIdForEmail = { email -> roleAccessRepository.grantDocIdForEmail(email) }
                            )
                        }
                }
                else -> flowOf(emptyList())
            }.catch { emit(emptyList()) }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = emptyList()
        )

    val batchTeamAssignmentsState: StateFlow<List<CloudBatchTeamAssignment>> =
        appAccessState.flatMapLatest { accessState ->
            when {
                isMasterAdmin || (accessState is UiState.Success && accessState.data is ResolvedAppAccess.BatchManagerOnly) -> {
                    batchManagerRepository.observeAssignmentsForManager(signedInEmail)
                }
                accessState is UiState.Success && (
                    accessState.data is ResolvedAppAccess.TeacherOnly ||
                        accessState.data is ResolvedAppAccess.StaffOnly ||
                        accessState.data is ResolvedAppAccess.TeacherAndStaff ||
                        accessState.data is ResolvedAppAccess.StudentDataOnly
                    ) -> {
                    batchManagerRepository.observeAssignmentsForMember(signedInEmail)
                }
                else -> flowOf(emptyList())
            }.catch { emit(emptyList()) }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = emptyList()
        )

    val batchScopedStudentsState: StateFlow<UiState<List<StudentCloudRecord>>> =
        appAccessState.flatMapLatest { accessState ->
            when {
                isMasterAdmin -> studentDirectoryState
                accessState is UiState.Success && accessState.data is ResolvedAppAccess.BatchManagerOnly -> {
                    studentDirectoryRepository.observeBatchStudentRecordsForEmail(
                        viewerEmail = signedInEmail,
                        managedBatchId = accessState.data.grant.managedBatchId
                    )
                        .map<List<StudentCloudRecord>, UiState<List<StudentCloudRecord>>> { UiState.Success(it) }
                }
                accessState is UiState.Success && accessState.data is ResolvedAppAccess.StudentDataOnly -> {
                    studentDirectoryRepository.observeBatchStudentRecordsForEmail(
                        viewerEmail = signedInEmail,
                        managedBatchId = accessState.data.grant.managedBatchId
                    )
                        .map<List<StudentCloudRecord>, UiState<List<StudentCloudRecord>>> { UiState.Success(it) }
                }
                else -> flowOf<UiState<List<StudentCloudRecord>>>(UiState.Success(emptyList()))
            }.catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                emit(UiState.Error(rootError.message ?: "Failed to load batch student records"))
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    private val _readNotificationIds = MutableStateFlow<Set<String>>(emptySet())
    val readNotificationIds: StateFlow<Set<String>> = _readNotificationIds.asStateFlow()

    val studentBatchNotificationsState: StateFlow<List<CloudBatchNotification>> =
        enrollmentsState.flatMapLatest { state ->
            val enrolledBatchIds = (state as? UiState.Success)
                ?.data
                ?.map { it.batchId }
                ?.distinct()
                .orEmpty()
            batchManagerRepository.observeNotificationsForBatches(enrolledBatchIds)
                .catch { emit(emptyList()) }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = emptyList()
        )

    val managerNotificationsState: StateFlow<List<CloudBatchNotification>> =
        appAccessState.flatMapLatest { accessState ->
            when {
                isMasterAdmin -> batchManagerRepository.observeAllNotificationsForAdmin()
                accessState is UiState.Success && accessState.data is ResolvedAppAccess.BatchManagerOnly -> {
                    batchManagerRepository.observeNotificationsForBatch(accessState.data.grant.managedBatchId)
                }
                else -> flowOf(emptyList())
            }.catch { emit(emptyList()) }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = emptyList()
        )

    val managedRestrictionsState: StateFlow<List<CloudBatchStudentRestriction>> =
        appAccessState.flatMapLatest { accessState ->
            when {
                isMasterAdmin -> liveClassroomRepository.observeAllRestrictionsForAdmin()
                accessState is UiState.Success && accessState.data is ResolvedAppAccess.BatchManagerOnly -> {
                    liveClassroomRepository.observeRestrictionsForBatchManager(signedInEmail)
                }
                else -> flowOf(emptyList())
            }.catch { emit(emptyList()) }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = emptyList()
        )

    val managerActivityLogsState: StateFlow<List<CloudManagerActivityLog>> =
        if (!isMasterAdmin) {
            MutableStateFlow<List<CloudManagerActivityLog>>(emptyList()).asStateFlow()
        } else {
            liveClassroomRepository.observeManagerActivityLogsForAdmin()
                .catch { emit(emptyList()) }
                .stateIn(
                    scope = viewModelScope,
                    started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                    initialValue = emptyList()
                )
        }

    val studentDirectoryState: StateFlow<UiState<List<StudentCloudRecord>>> =
        appAccessState.flatMapLatest { accessState ->
            when {
                isMasterAdmin -> studentDirectoryRepository.observeAllStudentRecordsForAdmin()
                accessState is UiState.Success && (
                    accessState.data is ResolvedAppAccess.StaffOnly ||
                        accessState.data is ResolvedAppAccess.TeacherAndStaff
                    ) -> studentDirectoryRepository.observeStudentRecordsForStaff(signedInEmail)
                else -> flowOf(emptyList())
            }
                .map<List<StudentCloudRecord>, UiState<List<StudentCloudRecord>>> { UiState.Success(it) }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val rootError = firestoreError ?: error
                    emit(UiState.Error(rootError.message ?: "Failed to load student directory"))
                }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val helplineConfigState: StateFlow<CloudHelplineConfig?> =
        customerServiceRepository.observeHelplineConfig()
            .catch { emit(null) }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = null
            )

    val supportTicketsState: StateFlow<UiState<List<CloudSupportTicket>>> =
        appAccessState.flatMapLatest { accessState ->
            when {
                isMasterAdmin -> customerServiceRepository.observeAllSupportTicketsForAdmin()
                accessState is UiState.Success && (
                    accessState.data is ResolvedAppAccess.StaffOnly ||
                        accessState.data is ResolvedAppAccess.TeacherAndStaff
                    ) -> customerServiceRepository.observeSupportTicketsForStaff(signedInEmail)
                else -> customerServiceRepository.observeMySupportTickets()
            }
                .map<List<CloudSupportTicket>, UiState<List<CloudSupportTicket>>> { UiState.Success(it) }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val rootError = firestoreError ?: error
                    emit(UiState.Error(rootError.message ?: "Failed to load customer service tickets"))
                }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    init {
        viewModelScope.launch {
            if (!isMasterAdmin && signedInUid.isNotBlank()) {
                val initialDeletions = liveClassroomRepository.fetchMyStudentDeletionsOnce()
                    .getOrNull()
                    .orEmpty()
                if (initialDeletions.isNotEmpty()) {
                    processStudentDeletions(initialDeletions)
                }
                if (!_globalAccountDeleted.value) {
                    repository.ensureProfile()
                    repository.backfillMissingRollNumbers()
                    studentDirectoryRepository.fetchMyStudentRecordOnce().getOrNull()?.let { cloudRecord ->
                        repository.hydrateContactFromCloudIfBlank(
                            cloudName = cloudRecord.displayName,
                            cloudPhone = cloudRecord.phoneNumber,
                            cloudAddress = cloudRecord.address
                        )
                        val batchesMap = allBatches.value.associateBy { it.id }
                        repository.hydrateEnrollmentsFromCloudIfEmpty(
                            cloudRecord = cloudRecord,
                            batchesById = batchesMap
                        )
                    }
                }
                _initialDeletionCheckDone.value = true
            } else {
                repository.ensureProfile()
                repository.backfillMissingRollNumbers()
            }
        }

        // Sync authenticated student's contact details, watch time, batches, roll numbers, and test results to Firestore
        if (!isMasterAdmin && signedInUid.isNotBlank()) {
            viewModelScope.launch {
                val baseLearningFlow = combine(
                    profileState,
                    enrollmentsState,
                    lectureProgressState,
                    quizAttemptsState,
                    studyNotesState
                ) { pState, eState, lState, qState, nState ->
                    val profile = (pState as? UiState.Success)?.data
                    val enrollments = (eState as? UiState.Success)?.data
                    val progress = (lState as? UiState.Success)?.data
                    val attempts = (qState as? UiState.Success)?.data
                    val notes = (nState as? UiState.Success)?.data
                    if (profile != null && enrollments != null && progress != null && attempts != null && notes != null) {
                        val latestAttempt = attempts.maxByOrNull { it.createdAtMillis }
                        val latestTitle = latestAttempt?.quizTitle.orEmpty().take(120)
                        val latestScoreText = if (latestAttempt != null) {
                            val pct = if (latestAttempt.maxScore > 0L) {
                                ((latestAttempt.score.coerceAtLeast(0L) * 100L) / latestAttempt.maxScore)
                                    .coerceIn(0L, 100L)
                            } else {
                                0L
                            }
                            "${latestAttempt.score}/${latestAttempt.maxScore} ($pct%)"
                        } else {
                            ""
                        }
                        val payload = StudentSyncPayload(
                            email = signedInEmail,
                            displayName = profile.displayName,
                            phoneNumber = profile.phoneNumber,
                            address = profile.address,
                            examGoal = profile.examGoal,
                            enrolledBatches = enrollments.map { it.batchTitle }.take(10),
                            enrolledBatchIds = enrollments.map { it.batchId }.take(10),
                            batchRollNumbers = enrollments.map { en ->
                                val resolvedRoll = en.rollNumber.ifBlank {
                                    studentDirectoryRepository.fallbackDeterministicRollNumber(
                                        batchId = en.batchId,
                                        batchTitle = en.batchTitle,
                                        seedUid = signedInUid
                                    )
                                }
                                encodeBatchRollEntry(en.batchId, en.batchTitle, resolvedRoll)
                            }.take(10),
                            enrolledBatchCount = enrollments.size,
                            completedLectures = progress.count { it.completed },
                            totalWatchSeconds = progress.sumOf { it.watchedSeconds.coerceAtLeast(0L) },
                            testsAttempted = attempts.size,
                            latestTestTitle = latestTitle,
                            latestTestScore = latestScoreText,
                            totalCorrectAnswers = attempts.sumOf { it.correctCount.coerceAtLeast(0L) }.toInt(),
                            totalQuestionsAttempted = attempts.sumOf { it.totalQuestions.coerceAtLeast(0L) }.toInt(),
                            totalStudyNotes = notes.size
                        )
                        payload to enrollments
                    } else {
                        null
                    }
                }

                combine(
                    appAccessState,
                    baseLearningFlow,
                    allBatches,
                    _initialDeletionCheckDone,
                    _globalAccountDeleted
                ) { accessState, pair, batches, deletionCheckDone, globalDeleted ->
                    val isStudentPortal = accessState is UiState.Success &&
                        accessState.data is ResolvedAppAccess.StudentOnly
                    if (deletionCheckDone && !globalDeleted && isStudentPortal && pair != null) {
                        Triple(pair.first, pair.second, batches.associateBy { it.id })
                    } else {
                        null
                    }
                }
                    .distinctUntilChanged()
                    .debounce(750L)
                    .collect { triple ->
                        if (triple != null && !_globalAccountDeleted.value) {
                            studentDirectoryRepository.syncMyStudentRecord(triple.first)
                            studentDirectoryRepository.syncMyBatchStudentRecords(
                                payload = triple.first,
                                enrollments = triple.second,
                                batchesById = triple.third
                            )
                        }
                    }
            }

            // Enforce real-time Student ID deletions (Global by Master Admin or Batch-scoped by Batch Manager)
            viewModelScope.launch {
                combine(appAccessState, myStudentDeletionsState) { accessState, deletions ->
                    val isStudentPortal = accessState is UiState.Success &&
                        accessState.data is ResolvedAppAccess.StudentOnly
                    if (isStudentPortal) deletions else emptyList()
                }.collect { deletions ->
                    if (deletions.isNotEmpty()) {
                        processStudentDeletions(deletions)
                    }
                }
            }

            // Enforce Batch Removal / Block / Unblock for Student Portal
            viewModelScope.launch {
                val handledUnblockTokens = mutableSetOf<String>()
                combine(appAccessState, myRestrictionsState, profileState) { accessState, restrictions, pState ->
                    val isStudentPortal = accessState is UiState.Success &&
                        accessState.data is ResolvedAppAccess.StudentOnly
                    val examGoal = (pState as? UiState.Success)?.data?.examGoal ?: ExamGoal.IIT_JEE.name
                    if (isStudentPortal) restrictions to examGoal else null
                }.collect { pair ->
                    if (pair != null) {
                        val (restrictions, examGoal) = pair
                        restrictions.forEach { r ->
                            if (r.blocked) {
                                manuallyLeftBatchIds.remove(r.batchId)
                                val removed = repository.suspendEnrollmentForBlock(r.batchId)
                                if (removed) {
                                    _statusMessage.value = "Removed & blocked from ${r.batchTitle} (${r.blockedByRole.ifBlank { "Admin" }})."
                                }
                            } else if (r.blockedByRole.isNotBlank() && !manuallyLeftBatchIds.contains(r.batchId)) {
                                val token = "${r.batchId}:${r.updatedAt?.seconds ?: 0L}"
                                if (handledUnblockTokens.add(token)) {
                                    val restored = repository.restoreEnrollmentOnUnblock(
                                        batchId = r.batchId,
                                        batchTitle = r.batchTitle,
                                        examGoalRaw = examGoal,
                                        preservedRollNumber = r.rollNumber
                                    )
                                    if (restored) {
                                        _statusMessage.value = "Unblocked! ${r.batchTitle} & live classes restored."
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Keep Batch Manager's hired STUDENT_DATA_VIEWER permissions synced on /batchStudentRecords
            viewModelScope.launch {
                combine(appAccessState, batchManagerHiredGrantsState, allBatches) { accessState, hired, batches ->
                    val bmGrant = (accessState as? UiState.Success)?.data as? ResolvedAppAccess.BatchManagerOnly
                    if (bmGrant != null) {
                        val batchId = bmGrant.grant.managedBatchId
                        val batchTitle = batches.firstOrNull { it.id == batchId }?.title
                            ?: bmGrant.grant.managedBatchTitle
                        val viewerEmails = hired
                            .filter {
                                StaffRole.fromRaw(it.role).canViewStudentDataOnly &&
                                    it.managedBatchId == batchId
                            }
                            .map { it.email }
                        Triple(batchId, batchTitle, viewerEmails)
                    } else {
                        null
                    }
                }
                    .distinctUntilChanged()
                    .debounce(600L)
                    .collect { triple ->
                        if (triple != null && triple.first.isNotBlank()) {
                            studentDirectoryRepository.syncBatchViewerEmailsForManager(
                                batchId = triple.first,
                                batchTitle = triple.second,
                                managerEmail = signedInEmail,
                                viewerEmails = triple.third
                            )
                        }
                    }
            }
        }

        // Mirror all student records into staff-scoped and batch-scoped directories when Master Admin is active
        if (isMasterAdmin) {
            viewModelScope.launch {
                combine(studentDirectoryState, cloudRoleGrantsState, allBatches) { studentsState, grantsState, batches ->
                    val students = (studentsState as? UiState.Success)?.data
                    val grants = (grantsState as? UiState.Success)?.data
                    if (students != null && grants != null) {
                        Triple(students, grants, batches)
                    } else {
                        null
                    }
                }
                    .distinctUntilChanged()
                    .debounce(500L)
                    .collect { triple ->
                        if (triple != null && triple.first.isNotEmpty()) {
                            val activeStaffEmails = triple.second
                                .filter { StaffRole.fromRaw(it.role).hasStaffAccess }
                                .map { it.email.trim().lowercase() }
                                .distinct()
                            studentDirectoryRepository.syncStaffStudentRecords(
                                records = triple.first,
                                authorizedStaffEmails = activeStaffEmails
                            )
                            studentDirectoryRepository.syncMasterAdminBatchStudentRecords(
                                students = triple.first,
                                batches = triple.third,
                                grants = triple.second
                            )
                        }
                    }
            }

            // Mirror all customer support tickets into staff-scoped inbox for active Staff
            viewModelScope.launch {
                combine(supportTicketsState, cloudRoleGrantsState) { ticketsState, grantsState ->
                    val tickets = (ticketsState as? UiState.Success)?.data
                    val grants = (grantsState as? UiState.Success)?.data
                    if (tickets != null && grants != null) {
                        val activeStaffEmails = grants
                            .filter { StaffRole.fromRaw(it.role).hasStaffAccess }
                            .map { it.email.trim().lowercase() }
                            .distinct()
                        tickets to activeStaffEmails
                    } else {
                        null
                    }
                }
                    .distinctUntilChanged()
                    .debounce(500L)
                    .collect { pair ->
                        if (pair != null && pair.first.isNotEmpty()) {
                            customerServiceRepository.syncStaffSupportTickets(
                                tickets = pair.first,
                                authorizedStaffEmails = pair.second
                            )
                        }
                    }
            }
        }
    }

    fun retryRoleVerification() {
        roleRetryTrigger.value += 1
    }

    private fun <T> Flow<T>.toUiStateFlow(fallbackError: String): StateFlow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error -> emit(UiState.Error(error.message ?: fallbackError)) }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    fun clearEnrollmentAlert() {
        _enrollmentAlert.value = null
    }

    fun showEnrollmentAlert(message: String) {
        _enrollmentAlert.value = message
    }

    fun clearForcedSignOutNotice() {
        _forcedSignOutNotice.value = null
    }

    private suspend fun processStudentDeletions(deletions: List<CloudDeletedStudentAccount>) {
        if (deletions.isEmpty() || _globalAccountDeleted.value) return
        val globalDel = deletions.firstOrNull { it.scope == "GLOBAL" }
        if (globalDel != null) {
            _globalAccountDeleted.value = true
            repository.clearPersonalStudentData()
            runCatching { studentDirectoryRepository.deleteMyCloudStudentData() }
            runCatching { liveClassroomRepository.acknowledgeStudentDeletion(globalDel.id) }
            runCatching {
                val currentAuthUser = Firebase.auth.currentUser
                if (currentAuthUser != null) {
                    suspendCancellableCoroutine<Unit> { cont ->
                        currentAuthUser.delete()
                            .addOnSuccessListener { if (cont.isActive) cont.resume(Unit) }
                            .addOnFailureListener { if (cont.isActive) cont.resume(Unit) }
                    }
                }
            }
            val reasonText = globalDel.reason.trim().takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()
            _forcedSignOutNotice.value = "Your Student ID was deleted by Master Admin$reasonText."
            return
        }

        deletions.filter { it.scope == "BATCH" && it.batchId.isNotBlank() }.forEach { batchDel ->
            manuallyLeftBatchIds.remove(batchDel.batchId)
            val removed = repository.suspendEnrollmentForBlock(batchDel.batchId)
            runCatching { liveClassroomRepository.acknowledgeStudentDeletion(batchDel.id) }
            if (removed) {
                val batchLabel = batchDel.batchTitle.ifBlank { batchDel.batchId }
                val actor = batchDel.deletedByRole.ifBlank { "Batch Manager" }
                val reasonText = batchDel.reason.trim().takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()
                _enrollmentAlert.value = "Your Student ID in $batchLabel was deleted by $actor$reasonText."
            }
        }
    }

    fun updateDisplayName(name: String) {
        viewModelScope.launch {
            repository.updateDisplayName(name)
            _statusMessage.value = "Name updated"
        }
    }

    fun updateStudentDetails(displayName: String, phoneNumber: String, address: String) {
        viewModelScope.launch {
            repository.updateStudentDetails(
                displayName = displayName,
                phoneNumber = phoneNumber,
                address = address
            )
            _statusMessage.value = "Contact details saved & synced"
        }
    }

    fun selectExamGoal(goal: ExamGoal) {
        viewModelScope.launch {
            repository.updateExamGoal(goal)
            _statusMessage.value = "Goal updated to ${goal.label}"
        }
    }

    fun toggleBatchEnrollment(batch: Batch) {
        viewModelScope.launch {
            if (blockedBatchIds.value.contains(batch.id)) {
                _enrollmentAlert.value = "You are blocked from ${batch.title}. Live classes & enrollment are locked until Master Admin or Batch Manager unblocks you."
                return@launch
            }
            when (val result = repository.prepareBatchCheckout(batch)) {
                is CheckoutPreparationResult.Unenrolled -> {
                    manuallyLeftBatchIds.add(batch.id)
                    _statusMessage.value = "Left ${result.batchTitle}"
                }
                is CheckoutPreparationResult.FreeEnrolled -> {
                    manuallyLeftBatchIds.remove(batch.id)
                    val rollText = result.rollNumber.takeIf { it.isNotBlank() }?.let { " • Roll No: $it" }.orEmpty()
                    _statusMessage.value = "Enrolled in ${result.batchTitle}!$rollText"
                }
                is CheckoutPreparationResult.LimitReached -> {
                    _enrollmentAlert.value = result.message
                }
                is CheckoutPreparationResult.Locked -> {
                    _enrollmentAlert.value = result.message
                }
                is CheckoutPreparationResult.RequestSubmitted -> {
                    _statusMessage.value = result.message
                }
                is CheckoutPreparationResult.PaymentRequired -> {
                    _checkoutErrorMessage.value = null
                    _checkoutSession.value = CheckoutSessionState(
                        batch = result.batch,
                        originalAmountPaise = result.amountPaise,
                        amountPaise = result.amountPaise
                    )
                }
            }
        }
    }

    fun applyCheckoutCoupon(rawCode: String) {
        val session = _checkoutSession.value ?: return
        val evaluation = quizAndCouponRepository.evaluateCouponForBatch(
            enteredCode = rawCode,
            coupons = cloudCouponsState.value,
            batch = session.batch,
            originalPaise = session.originalAmountPaise
        )
        when (evaluation) {
            is CouponDiscountEvaluation.Invalid -> {
                _checkoutErrorMessage.value = evaluation.reason
            }
            is CouponDiscountEvaluation.Applied -> {
                _checkoutErrorMessage.value = null
                _checkoutSession.value = session.copy(
                    amountPaise = evaluation.finalPaise,
                    appliedCouponCode = evaluation.coupon.code,
                    discountPaise = evaluation.discountPaise
                )
            }
        }
    }

    fun removeCheckoutCoupon() {
        val session = _checkoutSession.value ?: return
        _checkoutErrorMessage.value = null
        _checkoutSession.value = session.copy(
            amountPaise = session.originalAmountPaise,
            appliedCouponCode = null,
            discountPaise = 0L
        )
    }

    fun dismissCheckout() {
        if (_isPaymentBusy.value) return
        _checkoutSession.value = null
        _checkoutErrorMessage.value = null
    }

    fun startRazorpayPayment() {
        val session = _checkoutSession.value ?: return
        if (_isPaymentBusy.value) return
        if (blockedBatchIds.value.contains(session.batch.id)) {
            _checkoutSession.value = null
            _enrollmentAlert.value = "You are blocked from ${session.batch.title}. Live classes & enrollment are locked until Master Admin or Batch Manager unblocks you."
            return
        }
        viewModelScope.launch {
            _isPaymentBusy.value = true
            _checkoutErrorMessage.value = null
            if (session.amountPaise <= 0L && !session.appliedCouponCode.isNullOrBlank()) {
                val freeResult = repository.enrollAfterFreeCoupon(session.batch, session.appliedCouponCode)
                _isPaymentBusy.value = false
                when (freeResult) {
                    is EnrollmentActionResult.Enrolled -> {
                        _checkoutSession.value = null
                        _unlockedBatchToOpen.value = session.batch.id
                        val rollText = freeResult.rollNumber.takeIf { it.isNotBlank() }?.let { " • Roll No: $it" }.orEmpty()
                        _statusMessage.value = "Enrolled FREE in ${freeResult.batchTitle} with coupon ${session.appliedCouponCode}!$rollText"
                    }
                    is EnrollmentActionResult.LimitReached -> _checkoutErrorMessage.value = freeResult.message
                    is EnrollmentActionResult.Locked -> _checkoutErrorMessage.value = freeResult.message
                    is EnrollmentActionResult.RequestSubmitted -> _statusMessage.value = freeResult.message
                    is EnrollmentActionResult.Unenrolled -> Unit
                }
                return@launch
            }
            val activeGateway = gatewayConfigEntity.value
            when (
                val orderResult = repository.initiatePaymentOrder(
                    batch = session.batch,
                    amountPaise = session.amountPaise,
                    overrideKeyId = activeGateway?.publicKeyId,
                    overrideBackendUrl = activeGateway?.backendBaseUrl
                )
            ) {
                is OrderCreationResult.Ready -> {
                    val studentName = (profileState.value as? UiState.Success)?.data?.displayName ?: "Champion"
                    activeOrderBatch = session.batch
                    activeOrderAmountPaise = orderResult.amountPaise
                    activeOrderId = orderResult.orderId
                    _isPaymentBusy.value = false
                    _razorpayLaunchRequest.value = RazorpayLaunchRequest(
                        keyId = orderResult.keyId,
                        orderId = orderResult.orderId,
                        amountPaise = orderResult.amountPaise,
                        currency = orderResult.currency,
                        batchTitle = session.batch.title,
                        studentName = studentName
                    )
                }
                is OrderCreationResult.NotConfigured -> {
                    _isPaymentBusy.value = false
                    _checkoutErrorMessage.value = orderResult.reason
                }
                is OrderCreationResult.Error -> {
                    _isPaymentBusy.value = false
                    _checkoutErrorMessage.value = orderResult.message
                }
            }
        }
    }

    fun clearRazorpayLaunchRequest() {
        _razorpayLaunchRequest.value = null
    }

    fun clearUnlockedBatchToOpen() {
        _unlockedBatchToOpen.value = null
    }

    fun onRazorpayPaymentSuccess(orderId: String?, paymentId: String?, signature: String?) {
        val incomingOrderId = orderId?.takeIf { it.isNotBlank() }.orEmpty()
        val finalOrderId = incomingOrderId.ifBlank { activeOrderId }
        val finalPaymentId = paymentId.orEmpty()
        val finalSignature = signature.orEmpty()
        val inMemoryBatch = activeOrderBatch ?: _checkoutSession.value?.batch
        val inMemoryAmount = if (activeOrderAmountPaise > 0L) {
            activeOrderAmountPaise
        } else {
            _checkoutSession.value?.amountPaise ?: 0L
        }

        viewModelScope.launch {
            _isPaymentBusy.value = true
            _checkoutErrorMessage.value = null
            val pendingTx = if (inMemoryBatch == null) {
                repository.resolvePendingPaymentTx(finalOrderId)
            } else null
            val batch = inMemoryBatch
                ?: pendingTx?.let { tx -> allBatches.value.firstOrNull { it.id == tx.batchId } }
            if (batch == null) {
                _isPaymentBusy.value = false
                _checkoutErrorMessage.value = "Payment received ($finalPaymentId), please tap Refresh Batches to view enrollment."
                return@launch
            }
            val amount = if (inMemoryAmount > 0L) inMemoryAmount else pendingTx?.amountPaise ?: 0L
            val activeGateway = gatewayConfigEntity.value
            when (
                val verification = repository.verifyAndCompletePayment(
                    batch = batch,
                    amountPaise = amount,
                    orderId = finalOrderId.ifBlank { pendingTx?.orderId.orEmpty() },
                    paymentId = finalPaymentId,
                    signature = finalSignature,
                    overrideKeyId = activeGateway?.publicKeyId,
                    overrideBackendUrl = activeGateway?.backendBaseUrl
                )
            ) {
                is PaymentVerificationResult.Verified -> {
                    val assignedRoll = repository.getRollNumberForBatch(batch.id)
                    _isPaymentBusy.value = false
                    _checkoutSession.value = null
                    activeOrderBatch = null
                    activeOrderAmountPaise = 0L
                    activeOrderId = ""
                    _unlockedBatchToOpen.value = batch.id
                    val rollSuffix = assignedRoll.takeIf { it.isNotBlank() }?.let { " • Roll No: $it" }.orEmpty()
                    _statusMessage.value = "${verification.message} (Receipt #${verification.receiptNumber}$rollSuffix)"
                }
                is PaymentVerificationResult.Failed -> {
                    _isPaymentBusy.value = false
                    _checkoutErrorMessage.value = verification.message
                }
                is PaymentVerificationResult.BackendUnavailable,
                is PaymentVerificationResult.RejectedByServer -> {
                    _isPaymentBusy.value = false
                }
            }
        }
    }

    fun onRazorpayPaymentError(code: Int, response: String?, orderId: String?) {
        val batch = activeOrderBatch ?: _checkoutSession.value?.batch
        val amount = if (activeOrderAmountPaise > 0L) {
            activeOrderAmountPaise
        } else {
            _checkoutSession.value?.amountPaise ?: 0L
        }
        val finalOrderId = orderId?.takeIf { it.isNotBlank() } ?: activeOrderId
        val readable = parseRazorpayErrorText(response, code)

        viewModelScope.launch {
            if (batch != null) {
                repository.recordPaymentFailure(
                    batch = batch,
                    amountPaise = amount,
                    orderId = finalOrderId,
                    code = code,
                    message = readable
                )
            }
            _isPaymentBusy.value = false
            _checkoutErrorMessage.value = readable
        }
    }

    private fun parseRazorpayErrorText(raw: String?, code: Int): String {
        if (raw.isNullOrBlank()) return "Payment cancelled or failed (Code $code)."
        return runCatching {
            val trimmed = raw.trim()
            if (trimmed.startsWith("{")) {
                val json = org.json.JSONObject(trimmed)
                val errObj = json.optJSONObject("error")
                errObj?.optString("description")?.takeIf { it.isNotBlank() }
                    ?: json.optString("message").takeIf { it.isNotBlank() }
                    ?: trimmed
            } else {
                trimmed
            }
        }.getOrDefault(raw)
    }

    fun saveLectureState(
        lectureId: String,
        batchId: String,
        completed: Boolean,
        bookmarked: Boolean,
        watchedSeconds: Long
    ) {
        viewModelScope.launch {
            repository.upsertLectureProgress(
                lectureId = lectureId,
                batchId = batchId,
                completed = completed,
                bookmarked = bookmarked,
                watchedSeconds = watchedSeconds
            )
        }
    }

    fun recordQuizAttempt(
        quiz: Quiz,
        score: Int,
        maxScore: Int,
        correctCount: Int,
        totalQuestions: Int,
        timeSpentSeconds: Int
    ) {
        viewModelScope.launch {
            repository.saveQuizAttempt(
                quiz = quiz,
                score = score,
                maxScore = maxScore,
                correctCount = correctCount,
                totalQuestions = totalQuestions,
                timeSpentSeconds = timeSpentSeconds
            )
            _statusMessage.value = "Score saved: $score / $maxScore"
        }
    }

    fun addStudyNote(title: String, content: String, subject: String) {
        viewModelScope.launch {
            repository.createStudyNote(title, content, subject)
            _statusMessage.value = "Saved to your Study Vault"
        }
    }

    fun updateStudyNote(
        noteId: String,
        title: String,
        content: String,
        subject: String,
        resolved: Boolean
    ) {
        viewModelScope.launch {
            repository.updateStudyNote(noteId, title, content, subject, resolved)
            _statusMessage.value = "Note updated"
        }
    }

    fun deleteStudyNote(noteId: String) {
        viewModelScope.launch {
            repository.deleteStudyNote(noteId)
            _statusMessage.value = "Note deleted"
        }
    }

    private val _isDeletingAccount = MutableStateFlow(false)
    val isDeletingAccount: StateFlow<Boolean> = _isDeletingAccount.asStateFlow()

    fun deleteMyAccountAndData(onDeleted: () -> Unit) {
        if (isMasterAdmin) {
            _statusMessage.value = "Master Admin account cannot be deleted from Student Profile."
            return
        }
        if (_isDeletingAccount.value) return
        viewModelScope.launch {
            _isDeletingAccount.value = true
            try {
                studentDirectoryRepository.deleteMyCloudStudentData()
                repository.clearPersonalStudentData()
                val currentAuthUser = Firebase.auth.currentUser
                if (currentAuthUser != null) {
                    suspendCancellableCoroutine { cont ->
                        currentAuthUser.delete()
                            .addOnSuccessListener { if (cont.isActive) cont.resume(Unit) }
                            .addOnFailureListener { e -> if (cont.isActive) cont.resumeWithException(e) }
                    }
                }
                _statusMessage.value = "Account and personal data deleted."
                onDeleted()
            } catch (_: FirebaseAuthRecentLoginRequiredException) {
                _statusMessage.value =
                    "Personal data cleared. Please Sign Out and Sign In once again, then tap Delete Account to finalize login removal."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _statusMessage.value = "Personal data cleared. Auth removal error: ${e.message ?: "Retry after sign-in"}"
            } finally {
                _isDeletingAccount.value = false
            }
        }
    }

    fun selectActiveTeacher(teacherId: String) {
        _selectedTeacherId.value = teacherId
    }

    // Teacher Panel Actions
    fun publishLecture(
        teacherId: String,
        batchId: String,
        title: String,
        subject: String,
        instructor: String,
        durationMinutes: Int,
        isDemoFree: Boolean,
        summary: String,
        formula: String,
        videoUrl: String = ""
    ) {
        viewModelScope.launch {
            val cleanUrl = videoUrl.trim().take(1000)
            val isCloudUrl = cleanUrl.startsWith("https://", ignoreCase = true)
            val uploadSessionId = "up_${java.util.UUID.randomUUID().toString().take(8)}"
            val localLectureId = if (isCloudUrl) "rec_$uploadSessionId" else ""
            val msg = repository.publishLectureFromTeacher(
                teacherId = teacherId,
                batchId = batchId,
                title = title,
                subject = subject,
                instructor = instructor,
                durationMinutes = durationMinutes,
                isDemoFree = isDemoFree,
                summary = summary,
                formula = formula,
                videoUrl = cleanUrl,
                customLectureId = localLectureId
            )
            if (isCloudUrl && msg.contains("published", ignoreCase = true)) {
                val now = System.currentTimeMillis()
                val durMillis = (durationMinutes.coerceIn(5, 180)) * 60_000L
                val batchTitle = allBatches.value.firstOrNull { it.id == batchId }?.title ?: batchId
                val cloudEntity = LiveSessionEntity(
                    id = uploadSessionId,
                    batchId = batchId,
                    batchTitle = batchTitle,
                    title = title.trim().ifBlank { "$subject Lecture" },
                    subject = subject.trim().ifBlank { "General" },
                    teacherId = teacherId,
                    teacherName = instructor.trim().ifBlank { "Faculty" },
                    boardNote = summary.trim().ifBlank { "Core concepts and problem solving session." },
                    boardFormula = formula.trim().ifBlank { "Key derivations covered in class" },
                    isDemoFree = isDemoFree,
                    recordingEnabled = true,
                    recordingPublished = true,
                    recordedLectureId = localLectureId,
                    status = LiveSessionStatus.ENDED.name,
                    startedAtMillis = now - durMillis,
                    endedAtMillis = now,
                    videoUrl = cleanUrl
                )
                val syncResult = liveClassroomRepository.upsertCloudLiveSession(cloudEntity, isNew = true)
                _statusMessage.value = if (syncResult.isSuccess) {
                    "Lecture published & synced to all students in $batchTitle!"
                } else {
                    "Saved on this device, but cloud sync failed. Check connection & sign-in."
                }
            } else {
                _statusMessage.value = msg
            }
        }
    }

    fun publishCustomTest(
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
    ) {
        if (questions.isEmpty()) return
        viewModelScope.launch {
            val saved = repository.publishCustomTest(
                title = title,
                subject = subject,
                examGoal = examGoal,
                durationMinutes = durationMinutes,
                marksPerCorrect = marksPerCorrect,
                negativeMark = negativeMark,
                difficulty = difficulty,
                createdByRole = createdByRole,
                isUniversal = isUniversal,
                targetBatchId = targetBatchId,
                targetBatchTitle = targetBatchTitle,
                questions = questions
            ) ?: return@launch
            val cloudRes = quizAndCouponRepository.upsertCloudQuiz(
                quizId = saved.id,
                title = saved.title,
                subject = saved.subject,
                examGoal = examGoal,
                durationMinutes = saved.durationMinutes,
                marksPerCorrect = saved.marksPerCorrect,
                negativeMark = saved.negativeMark,
                difficulty = saved.difficulty,
                createdByRole = saved.createdByRole,
                isUniversal = saved.isUniversal,
                targetBatchId = saved.targetBatchId,
                targetBatchTitle = saved.targetBatchTitle,
                questionsJson = saved.questionsJson
            )
            val scopeText = if (isUniversal) "Universal Open (All Students)" else "Batch: $targetBatchTitle"
            _statusMessage.value = cloudRes.fold(
                onSuccess = { "Test '${saved.title}' published ($scopeText)!" },
                onFailure = { err -> "Saved locally; cloud sync error: ${err.message ?: "permission"}" }
            )
        }
    }

    fun deleteCustomTest(quizId: String) {
        viewModelScope.launch {
            repository.deleteCustomTest(quizId)
            val cloudRes = quizAndCouponRepository.deleteCloudQuiz(quizId)
            _statusMessage.value = cloudRes.fold(
                onSuccess = { "Test removed for all students" },
                onFailure = { "Test removed locally" }
            )
        }
    }

    fun createCoupon(
        rawCode: String,
        discountType: String,
        discountValue: Long,
        targetBatchId: String,
        targetBatchTitle: String
    ) {
        viewModelScope.launch {
            val res = quizAndCouponRepository.upsertCoupon(
                rawCode = rawCode,
                discountType = discountType,
                discountValue = discountValue,
                targetBatchId = targetBatchId,
                targetBatchTitle = targetBatchTitle,
                active = true
            )
            _statusMessage.value = res.fold(
                onSuccess = { code -> "Coupon '$code' created for $targetBatchTitle!" },
                onFailure = { err -> err.message ?: "Could not create coupon" }
            )
        }
    }

    fun toggleCouponActive(coupon: CloudCoupon, active: Boolean) {
        viewModelScope.launch {
            val res = quizAndCouponRepository.toggleCouponActive(coupon, active)
            _statusMessage.value = res.fold(
                onSuccess = {
                    if (active) "Coupon '${coupon.code}' activated" else "Coupon '${coupon.code}' paused"
                },
                onFailure = { err -> err.message ?: "Failed to update coupon" }
            )
        }
    }

    fun deleteCoupon(couponId: String) {
        viewModelScope.launch {
            val res = quizAndCouponRepository.deleteCoupon(couponId)
            _statusMessage.value = res.fold(
                onSuccess = { "Coupon deleted" },
                onFailure = { err -> err.message ?: "Could not delete coupon" }
            )
        }
    }

    fun publishQuiz(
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
        explanation: String
    ) {
        viewModelScope.launch {
            repository.publishQuizFromTeacher(
                title = title,
                subject = subject,
                examGoal = examGoal,
                durationMinutes = durationMinutes,
                questionPrompt = questionPrompt,
                optionA = optionA,
                optionB = optionB,
                optionC = optionC,
                optionD = optionD,
                correctIndex = correctIndex,
                explanation = explanation
            )
            _statusMessage.value = "DPP Quiz published to Student Tests!"
        }
    }

    fun replyToDoubt(noteId: String, replyText: String, teacherName: String) {
        viewModelScope.launch {
            repository.replyToStudentDoubt(noteId, replyText, teacherName)
            _statusMessage.value = "Doubt reply sent to student"
        }
    }

    // Staff Panel Actions
    fun setBatchAccessMode(batchId: String, mode: BatchAccessMode) {
        viewModelScope.launch {
            repository.setBatchAccessMode(batchId, mode)
            _statusMessage.value = "Batch access set to ${mode.label}"
        }
    }

    fun approveRequest(request: BatchAccessRequestEntity) {
        viewModelScope.launch {
            val batch = allBatches.value.firstOrNull { it.id == request.batchId }
            val msg = repository.approveAccessRequest(request, batch)
            _statusMessage.value = msg
        }
    }

    fun rejectRequest(request: BatchAccessRequestEntity) {
        viewModelScope.launch {
            repository.rejectAccessRequest(request)
            _statusMessage.value = "Rejected access request for ${request.batchTitle}"
        }
    }

    fun staffGrantBatch(batch: Batch) {
        viewModelScope.launch {
            _statusMessage.value = repository.staffGrantBatchEnrollment(batch)
        }
    }

    fun staffRevokeBatch(batchId: String) {
        viewModelScope.launch {
            repository.staffRevokeBatchEnrollment(batchId)
            _statusMessage.value = "Batch access revoked"
        }
    }

    fun launchNewCourse(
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
    ) {
        viewModelScope.launch {
            val cleanManagerEmail = batchManagerEmail.trim().lowercase()
            val cleanManagerName = batchManagerName.trim().take(80)
            if (cleanManagerName.isEmpty() || !isValidAuthorizedEmail(cleanManagerEmail)) {
                _statusMessage.value = "No Batch Manager, No Batch! Create or select a valid Batch Manager first."
                return@launch
            }
            if (cleanManagerEmail == signedInEmail.trim().lowercase() && isMasterAdmin) {
                _statusMessage.value = "Assign a separate verified Google email for the Batch Manager (not Master Admin email)."
                return@launch
            }

            // Enforce 1 Batch Manager = Strictly 1 Batch
            val cloudGrants = (cloudRoleGrantsState.value as? UiState.Success)?.data.orEmpty()
            val existingGrant = cloudGrants.firstOrNull { it.email.equals(cleanManagerEmail, ignoreCase = true) }
            val existingLocal = teamMembers.value.firstOrNull { it.handle.equals(cleanManagerEmail, ignoreCase = true) }
            val alreadyManagingBatchId = existingGrant?.managedBatchId?.ifBlank { null }
                ?: existingLocal?.managedBatchId?.ifBlank { null }
            val alreadyManagingInCourses = allBatches.value.firstOrNull {
                it.batchManagerEmail.equals(cleanManagerEmail, ignoreCase = true)
            }
            if (alreadyManagingBatchId != null || alreadyManagingInCourses != null) {
                val existingTitle = existingGrant?.managedBatchTitle?.ifBlank { null }
                    ?: existingLocal?.managedBatchTitle?.ifBlank { null }
                    ?: alreadyManagingInCourses?.title
                    ?: "another batch"
                _statusMessage.value = "1 Batch Manager = 1 Batch: $cleanManagerEmail is already managing '$existingTitle'."
                return@launch
            }

            val saved = repository.createCustomCourse(
                title = title,
                subtitle = subtitle,
                examGoal = examGoal,
                priceTag = priceTag,
                subjectsCsv = subjectsCsv,
                facultyName = facultyName,
                facultySubject = facultySubject,
                coverImageUri = coverImageUri,
                isTrending = isTrending,
                tagLabel = tagLabel,
                batchManagerName = cleanManagerName,
                batchManagerEmail = cleanManagerEmail
            )
            val cloudRes = courseCatalogRepository.upsertCloudCourse(
                courseId = saved.id,
                title = saved.title,
                subtitle = saved.subtitle,
                examGoal = examGoal,
                startDate = saved.startDate,
                priceTag = saved.priceTag,
                originalPriceTag = originalPriceTag.trim().ifBlank {
                    if (saved.priceTag.contains("free", ignoreCase = true)) "" else "₹5,999"
                },
                subjectsCsv = saved.subjectsCsv,
                facultyName = saved.facultyName,
                facultySubject = saved.facultySubject,
                coverImageUri = saved.coverImageUri,
                isTrending = isTrending,
                tagLabel = saved.tagLabel,
                batchManagerName = cleanManagerName,
                batchManagerEmail = cleanManagerEmail,
                createdByRole = createdByRole
            )

            // Link Batch Manager 1:1 to this newly created batch
            repository.addTeamMember(
                name = cleanManagerName,
                handle = cleanManagerEmail,
                subjectOrDept = "Batch Manager",
                role = StaffRole.BATCH_MANAGER,
                managedBatchId = saved.id,
                managedBatchTitle = saved.title
            )
            if (isMasterAdmin) {
                val bmGrantRes = roleAccessRepository.upsertRoleGrant(
                    email = cleanManagerEmail,
                    name = cleanManagerName,
                    subjectOrDept = "Batch Manager",
                    role = StaffRole.BATCH_MANAGER,
                    managedBatchId = saved.id,
                    managedBatchTitle = saved.title
                )
                if (bmGrantRes.isFailure) {
                    _statusMessage.value = "Batch saved, but Batch Manager cloud grant failed: ${bmGrantRes.exceptionOrNull()?.message}"
                    return@launch
                }
            }

            _statusMessage.value = cloudRes.fold(
                onSuccess = {
                    val badgeMsg = if (isTrending) " (Trending)" else ""
                    val bmPrefix = if (createNewBatchManager) "New Batch Manager $cleanManagerName created & linked" else "Batch Manager $cleanManagerName linked"
                    "Course '${saved.title}'$badgeMsg launched • $bmPrefix (1:1)!"
                },
                onFailure = { err ->
                    "Saved on device (cloud sync skipped: ${err.message ?: "permission"})"
                }
            )
        }
    }

    fun toggleCourseTrending(courseId: String, makeTrending: Boolean, roleLabel: String) {
        viewModelScope.launch {
            val nextTag = if (makeTrending) "TRENDING" else "COURSE"
            repository.setCustomBatchTrending(courseId, makeTrending, nextTag)
            val cloudRes = courseCatalogRepository.setCloudCourseTrending(
                courseId = courseId,
                isTrending = makeTrending,
                tagLabel = nextTag,
                updatedByRole = roleLabel
            )
            _statusMessage.value = cloudRes.fold(
                onSuccess = {
                    if (makeTrending) "Marked as Trending Course!" else "Removed from Trending"
                },
                onFailure = { "Updated locally" }
            )
        }
    }

    fun deleteCustomCourse(courseId: String) {
        viewModelScope.launch {
            val targetBatch = allBatches.value.firstOrNull { it.id == courseId }
            val batchTitle = targetBatch?.title ?: courseId
            val isBuiltInCatalog = CurriculumCatalog.batches.any { it.id == courseId }

            _locallyRemovedBatchIds.value = _locallyRemovedBatchIds.value + courseId
            repository.deleteCustomBatch(courseId)

            val cloudRes = if (isBuiltInCatalog) {
                courseCatalogRepository.archiveBatch(courseId, batchTitle)
            } else {
                courseCatalogRepository.deleteCloudCourse(courseId)
            }

            // Free any Batch Manager linked 1:1 to this removed batch so they aren't stuck managing a deleted batch
            if (isMasterAdmin) {
                val linkedManagers = teamMembers.value.filter {
                    StaffRole.fromRaw(it.role).isBatchManager && it.managedBatchId == courseId
                }
                val grantManagers = (cloudRoleGrantsState.value as? UiState.Success)?.data.orEmpty().filter {
                    StaffRole.fromRaw(it.role).isBatchManager && it.managedBatchId == courseId
                }
                val emailsToFree = (linkedManagers.map { it.handle } + grantManagers.map { it.email })
                    .map { it.trim().lowercase() }
                    .filter { isValidAuthorizedEmail(it) }
                    .distinct()
                linkedManagers.forEach { m ->
                    repository.updateTeamMemberManagedBatch(m.id, "", "")
                }
                emailsToFree.forEach { bmEmail ->
                    val localMatch = linkedManagers.firstOrNull { it.handle.equals(bmEmail, ignoreCase = true) }
                    val grantMatch = grantManagers.firstOrNull { it.email.equals(bmEmail, ignoreCase = true) }
                    roleAccessRepository.upsertRoleGrant(
                        email = bmEmail,
                        name = grantMatch?.name ?: localMatch?.name ?: "Batch Manager",
                        subjectOrDept = grantMatch?.subjectOrDept ?: localMatch?.subjectOrDept ?: "Batch Manager",
                        role = StaffRole.BATCH_MANAGER,
                        managedBatchId = "",
                        managedBatchTitle = ""
                    )
                }
            }

            _statusMessage.value = cloudRes.fold(
                onSuccess = {
                    if (isBuiltInCatalog) "Batch '$batchTitle' removed from active catalog"
                    else "Batch '$batchTitle' removed"
                },
                onFailure = { "Batch '$batchTitle' removed locally" }
            )
        }
    }

    fun restoreArchivedBatch(batchId: String) {
        viewModelScope.launch {
            _locallyRemovedBatchIds.value = _locallyRemovedBatchIds.value - batchId
            val res = courseCatalogRepository.unarchiveBatch(batchId)
            _statusMessage.value = res.fold(
                onSuccess = { "Batch restored to catalog" },
                onFailure = { err -> err.message ?: "Could not restore batch" }
            )
        }
    }

    // Admin Panel Actions
    fun addTeamMember(
        name: String,
        handle: String,
        subjectOrDept: String,
        role: StaffRole,
        managedBatchId: String = "",
        managedBatchTitle: String = ""
    ) {
        viewModelScope.launch {
            val cleanEmail = handle.trim().lowercase()
            if (!isValidAuthorizedEmail(cleanEmail)) {
                _statusMessage.value = "Enter a valid Google email (e.g. teacher@gmail.com)"
                return@launch
            }
            if (role == StaffRole.BATCH_MANAGER) {
                if (managedBatchId.isBlank() || managedBatchTitle.isBlank()) {
                    _statusMessage.value = "Select 1 batch for the Batch Manager (1 Batch Manager = 1 Batch)."
                    return@launch
                }
                val conflictManager = teamMembers.value.firstOrNull {
                    StaffRole.fromRaw(it.role).isBatchManager &&
                        it.managedBatchId == managedBatchId &&
                        !it.handle.equals(cleanEmail, ignoreCase = true)
                }
                if (conflictManager != null) {
                    _statusMessage.value = "$managedBatchTitle is already managed by ${conflictManager.name}."
                    return@launch
                }
            }
            if (role == StaffRole.STUDENT_DATA_VIEWER &&
                (managedBatchId.isBlank() || managedBatchTitle.isBlank())
            ) {
                _statusMessage.value = "Select 1 batch for the Student Data Viewer."
                return@launch
            }
            repository.addTeamMember(
                name = name,
                handle = cleanEmail,
                subjectOrDept = subjectOrDept,
                role = role,
                managedBatchId = managedBatchId,
                managedBatchTitle = managedBatchTitle
            )
            if (isMasterAdmin) {
                val res = roleAccessRepository.upsertRoleGrant(
                    email = cleanEmail,
                    name = name,
                    subjectOrDept = subjectOrDept,
                    role = role,
                    managedBatchId = managedBatchId,
                    managedBatchTitle = managedBatchTitle
                )
                _statusMessage.value = res.fold(
                    onSuccess = {
                        if (role == StaffRole.BATCH_MANAGER) {
                            "Batch Manager $cleanEmail assigned 1:1 to $managedBatchTitle!"
                        } else {
                            "Authorized $cleanEmail as ${role.label} (Google Login Active)"
                        }
                    },
                    onFailure = { err -> "Saved locally, cloud sync failed: ${err.message}" }
                )
            } else {
                _statusMessage.value = "Added $name as ${role.label}"
            }
        }
    }

    fun assignBatchManagerToBatch(memberId: String, batch: Batch) {
        viewModelScope.launch {
            val member = repository.getTeamMember(memberId) ?: run {
                _statusMessage.value = "Batch Manager not found."
                return@launch
            }
            val otherManager = teamMembers.value.firstOrNull {
                it.id != memberId &&
                    StaffRole.fromRaw(it.role).isBatchManager &&
                    it.managedBatchId == batch.id
            }
            if (otherManager != null) {
                _statusMessage.value = "${batch.title} already has a Batch Manager (${otherManager.name})."
                return@launch
            }
            repository.updateTeamMemberRole(memberId, StaffRole.BATCH_MANAGER)
            val updated = repository.updateTeamMemberManagedBatch(
                memberId = memberId,
                managedBatchId = batch.id,
                managedBatchTitle = batch.title
            )
            if (isMasterAdmin && updated != null && isValidAuthorizedEmail(updated.handle)) {
                val res = roleAccessRepository.upsertRoleGrant(
                    email = updated.handle,
                    name = updated.name,
                    subjectOrDept = updated.subjectOrDept,
                    role = StaffRole.BATCH_MANAGER,
                    managedBatchId = batch.id,
                    managedBatchTitle = batch.title
                )
                _statusMessage.value = res.fold(
                    onSuccess = { "${updated.name} now manages ${batch.title} (1:1)" },
                    onFailure = { err -> "Failed to sync Batch Manager: ${err.message}" }
                )
            }
        }
    }

    fun authorizeMemberEmail(memberId: String, email: String) {
        viewModelScope.launch {
            val cleanEmail = email.trim().lowercase()
            if (!isValidAuthorizedEmail(cleanEmail)) {
                _statusMessage.value = "Enter a valid Google email (e.g. member@gmail.com)"
                return@launch
            }
            val updated = repository.updateTeamMemberEmail(memberId, cleanEmail)
            if (updated == null) {
                _statusMessage.value = "Member not found."
                return@launch
            }
            if (isMasterAdmin) {
                val res = roleAccessRepository.upsertRoleGrant(
                    email = cleanEmail,
                    name = updated.name,
                    subjectOrDept = updated.subjectOrDept,
                    role = StaffRole.fromRaw(updated.role),
                    managedBatchId = updated.managedBatchId,
                    managedBatchTitle = updated.managedBatchTitle
                )
                _statusMessage.value = res.fold(
                    onSuccess = { "${updated.name} can now sign in with $cleanEmail" },
                    onFailure = { err -> "Cloud authorization failed: ${err.message}" }
                )
            }
        }
    }

    fun updateMemberRole(memberId: String, newRole: StaffRole) {
        viewModelScope.launch {
            val member = repository.getTeamMember(memberId)
            if (member == null) {
                _statusMessage.value = "Member not found."
                return@launch
            }
            val nextBatchId = if (newRole == StaffRole.BATCH_MANAGER) member.managedBatchId else member.managedBatchId
            val nextBatchTitle = if (newRole == StaffRole.BATCH_MANAGER) member.managedBatchTitle else member.managedBatchTitle
            if ((newRole == StaffRole.BATCH_MANAGER || newRole == StaffRole.STUDENT_DATA_VIEWER) &&
                nextBatchId.isBlank()
            ) {
                _statusMessage.value = "Assign 1 batch when setting ${member.name} to ${newRole.label}."
                return@launch
            }
            val msg = repository.updateTeamMemberRole(memberId, newRole)
            if (isMasterAdmin && isValidAuthorizedEmail(member.handle) &&
                !member.handle.endsWith("@kolistefre.edu", ignoreCase = true)
            ) {
                val res = roleAccessRepository.upsertRoleGrant(
                    email = member.handle,
                    name = member.name,
                    subjectOrDept = member.subjectOrDept,
                    role = newRole,
                    managedBatchId = nextBatchId,
                    managedBatchTitle = nextBatchTitle
                )
                _statusMessage.value = res.fold(
                    onSuccess = { "$msg (Cloud Login Synced)" },
                    onFailure = { err -> "$msg • Cloud error: ${err.message}" }
                )
            } else {
                _statusMessage.value = msg
            }
        }
    }

    fun setTeacherBatchAccess(
        teacherId: String,
        batch: Batch,
        assignedSubject: String,
        grant: Boolean
    ) {
        viewModelScope.launch {
            _statusMessage.value = repository.setTeacherBatchAccess(
                teacherId = teacherId,
                batch = batch,
                assignedSubject = assignedSubject,
                grant = grant
            )
        }
    }

    fun removeTeamMember(memberId: String) {
        viewModelScope.launch {
            val local = repository.getTeamMember(memberId)
            val email = local?.handle.orEmpty().trim().lowercase()
            adminRemoveStaffEverywhere(
                email = email,
                memberId = memberId,
                batchId = null
            )
        }
    }

    fun adminRemoveStaffEverywhere(
        email: String,
        memberId: String = "",
        batchId: String? = null
    ) {
        viewModelScope.launch {
            val cleanEmail = email.trim().lowercase()
            val cleanBatch = batchId?.trim()?.takeIf { it.isNotBlank() }
            if (cleanBatch == null) {
                repository.removeTeamMemberByEmailOrId(memberId, cleanEmail)
            } else {
                val existing = repository.getTeamMember(memberId)
                if (existing != null && existing.managedBatchId == cleanBatch) {
                    repository.removeTeamMemberByEmailOrId(existing.id, cleanEmail)
                }
            }
            if (isMasterAdmin && isValidAuthorizedEmail(cleanEmail)) {
                if (cleanBatch == null) {
                    roleAccessRepository.deleteRoleGrant(cleanEmail)
                } else {
                    val grant = (cloudRoleGrantsState.value as? UiState.Success)?.data
                        ?.firstOrNull { it.email.equals(cleanEmail, ignoreCase = true) }
                    if (grant == null || grant.managedBatchId == cleanBatch) {
                        roleAccessRepository.deleteRoleGrant(cleanEmail)
                    }
                }
                batchManagerRepository.adminPurgeEmployeeCloudAccess(
                    memberEmail = cleanEmail,
                    batchIdFilter = cleanBatch
                )
                studentDirectoryRepository.stripViewerEmailFromBatchRecords(cleanEmail)
            }
            _statusMessage.value = if (cleanBatch != null) {
                "Removed ${cleanEmail.ifBlank { "staff member" }} from batch"
            } else {
                "Staff / Team member removed everywhere"
            }
        }
    }

    // Batch Manager Actions (Hire Teacher/Staff/Student Data Viewer strictly for their 1 Batch + Send Batch Notifications)
    fun batchManagerHireOrUpdateMember(
        batchId: String,
        batchTitle: String,
        name: String,
        email: String,
        subjectOrDept: String,
        role: StaffRole
    ) {
        viewModelScope.launch {
            val cleanBatchId = batchId.trim().take(64)
            val cleanBatchTitle = batchTitle.trim().take(120)
            val cleanEmail = email.trim().lowercase()
            val cleanName = name.trim().take(80)
            val cleanDept = subjectOrDept.trim().ifBlank {
                when {
                    role.canTeach -> "Physics"
                    role.canViewStudentDataOnly -> "Student Records"
                    else -> "Operations"
                }
            }.take(80)
            if (cleanBatchId.isEmpty() || cleanBatchTitle.isEmpty()) {
                _statusMessage.value = "No assigned batch found. Master Admin must assign you 1 batch."
                return@launch
            }
            if (cleanName.isEmpty() || !isValidAuthorizedEmail(cleanEmail)) {
                _statusMessage.value = "Enter valid full name & Google email (e.g. faculty@gmail.com)."
                return@launch
            }
            if (role != StaffRole.TEACHER &&
                role != StaffRole.STAFF &&
                role != StaffRole.TEACHER_AND_STAFF &&
                role != StaffRole.STUDENT_DATA_VIEWER
            ) {
                _statusMessage.value = "Batch Manager can hire Teacher, Staff, Both, or Student Data Viewer only."
                return@launch
            }
            if (cleanEmail == signedInEmail.trim().lowercase()) {
                _statusMessage.value = "Enter the employee's own Google email, not yours."
                return@launch
            }

            val managerEmail = if (isMasterAdmin) {
                teamMembers.value.firstOrNull {
                    StaffRole.fromRaw(it.role).isBatchManager && it.managedBatchId == cleanBatchId
                }?.handle?.takeIf { isValidAuthorizedEmail(it) } ?: signedInEmail.trim().lowercase()
            } else {
                signedInEmail.trim().lowercase()
            }

            val savedMember = repository.addTeamMember(
                name = cleanName,
                handle = cleanEmail,
                subjectOrDept = cleanDept,
                role = role,
                managedBatchId = cleanBatchId,
                managedBatchTitle = cleanBatchTitle
            ) ?: return@launch

            val grantResult = if (isMasterAdmin) {
                roleAccessRepository.upsertRoleGrant(
                    email = cleanEmail,
                    name = cleanName,
                    subjectOrDept = cleanDept,
                    role = role,
                    managedBatchId = cleanBatchId,
                    managedBatchTitle = cleanBatchTitle
                )
            } else {
                roleAccessRepository.upsertManagedEmployeeGrant(
                    email = cleanEmail,
                    name = cleanName,
                    subjectOrDept = cleanDept,
                    role = role,
                    managedBatchId = cleanBatchId,
                    managedBatchTitle = cleanBatchTitle
                )
            }
            if (grantResult.isFailure) {
                _statusMessage.value = grantResult.exceptionOrNull()?.message ?: "Could not authorize member for batch."
                return@launch
            }

            batchManagerRepository.syncScopedEmployeeAccessCollections(
                memberEmail = cleanEmail,
                role = role,
                managedBatchId = cleanBatchId
            )
            val assignResult = batchManagerRepository.upsertBatchTeamAssignment(
                batchId = cleanBatchId,
                batchTitle = cleanBatchTitle,
                memberId = savedMember.id,
                memberName = cleanName,
                memberEmail = cleanEmail,
                role = role,
                assignedSubject = cleanDept,
                managerEmail = managerEmail
            )
            if (!isMasterAdmin) {
                val updatedViewers = (batchManagerHiredGrantsState.value
                    .filter { StaffRole.fromRaw(it.role).canViewStudentDataOnly && it.managedBatchId == cleanBatchId }
                    .map { it.email.trim().lowercase() } +
                    listOfNotNull(cleanEmail.takeIf { role.canViewStudentDataOnly }))
                    .filter { it != cleanEmail || role.canViewStudentDataOnly }
                    .distinct()
                studentDirectoryRepository.syncBatchViewerEmailsForManager(
                    batchId = cleanBatchId,
                    batchTitle = cleanBatchTitle,
                    managerEmail = signedInEmail,
                    viewerEmails = updatedViewers
                )
            }
            _statusMessage.value = assignResult.fold(
                onSuccess = { "$cleanName added as ${role.label} for $cleanBatchTitle!" },
                onFailure = { err -> "Role saved, assignment sync warning: ${err.message}" }
            )
        }
    }

    fun batchManagerRemoveMember(batchId: String, memberEmail: String, memberId: String) {
        viewModelScope.launch {
            val cleanEmail = memberEmail.trim().lowercase()
            repository.removeTeamMember(memberId)
            batchManagerRepository.deleteBatchTeamAssignment(batchId, cleanEmail)
            batchManagerRepository.syncScopedEmployeeAccessCollections(cleanEmail, StaffRole.INACTIVE, batchId)
            if (isMasterAdmin) {
                roleAccessRepository.deleteRoleGrant(cleanEmail)
            } else {
                roleAccessRepository.deleteManagedEmployeeGrant(cleanEmail)
                val remainingViewers = batchManagerHiredGrantsState.value
                    .filter {
                        StaffRole.fromRaw(it.role).canViewStudentDataOnly &&
                            it.managedBatchId == batchId &&
                            !it.email.equals(cleanEmail, ignoreCase = true)
                    }
                    .map { it.email }
                val batchTitle = allBatches.value.firstOrNull { it.id == batchId }?.title.orEmpty()
                studentDirectoryRepository.syncBatchViewerEmailsForManager(
                    batchId = batchId,
                    batchTitle = batchTitle,
                    managerEmail = signedInEmail,
                    viewerEmails = remainingViewers
                )
            }
            _statusMessage.value = "Removed team member from this batch"
        }
    }

    fun sendBatchNotification(
        batchId: String,
        batchTitle: String,
        title: String,
        message: String,
        category: BatchNotificationCategory
    ) {
        viewModelScope.launch {
            val access = (appAccessState.value as? UiState.Success)?.data
            val senderName = when (access) {
                is ResolvedAppAccess.BatchManagerOnly -> access.grant.name
                ResolvedAppAccess.Admin -> "Master Admin"
                else -> "Batch Manager"
            }
            val senderRole = if (isMasterAdmin) "Master Admin" else "Batch Manager"
            val res = batchManagerRepository.sendBatchNotification(
                batchId = batchId,
                batchTitle = batchTitle,
                title = title,
                message = message,
                category = category,
                senderName = senderName,
                senderRole = senderRole
            )
            _statusMessage.value = res.fold(
                onSuccess = { "Notification sent to students enrolled in $batchTitle!" },
                onFailure = { err -> err.message ?: "Failed to send batch notification" }
            )
        }
    }

    fun deleteBatchNotification(notificationId: String) {
        viewModelScope.launch {
            val res = batchManagerRepository.deleteBatchNotification(notificationId)
            _statusMessage.value = res.fold(
                onSuccess = { "Notification deleted" },
                onFailure = { err -> err.message ?: "Could not delete notification" }
            )
        }
    }

    fun markNotificationRead(notificationId: String) {
        _readNotificationIds.value = _readNotificationIds.value + notificationId
    }

    fun markAllNotificationsRead(notificationIds: List<String>) {
        _readNotificationIds.value = _readNotificationIds.value + notificationIds
    }

    fun saveMasterAdminGatewayConfig(
        publicKeyId: String,
        backendBaseUrl: String,
        serverSecretNote: String
    ) {
        viewModelScope.launch {
            val localMsg = repository.saveAdminGatewayConfig(
                publicKeyId = publicKeyId,
                backendBaseUrl = backendBaseUrl,
                serverSecretNote = serverSecretNote
            )
            val cleanKey = publicKeyId.trim()
            val cleanUrl = backendBaseUrl.trim()
            val isValidSave = cleanKey.isNotEmpty() &&
                !cleanKey.contains("secret", ignoreCase = true) &&
                (cleanUrl.isEmpty() || cleanUrl.startsWith("https://", ignoreCase = true))
            val cloudResult = if (cleanKey.isEmpty() && cleanUrl.isEmpty()) {
                customerServiceRepository.clearGatewayConfig()
            } else if (isValidSave) {
                customerServiceRepository.saveGatewayConfig(
                    publicKeyId = cleanKey,
                    backendBaseUrl = cleanUrl,
                    serverSecretNote = serverSecretNote
                )
            } else null

            _statusMessage.value = cloudResult?.fold(
                onSuccess = { localMsg },
                onFailure = { err -> "$localMsg (Cloud sync warning: ${err.message})" }
            ) ?: localMsg
        }
    }

    fun resetMasterAdminGatewayConfig() {
        viewModelScope.launch {
            val localMsg = repository.clearAdminGatewayConfig()
            val cloudResult = customerServiceRepository.clearGatewayConfig()
            _statusMessage.value = cloudResult.fold(
                onSuccess = { localMsg },
                onFailure = { err -> "$localMsg (Cloud sync warning: ${err.message})" }
            )
        }
    }

    // Live Class, Polls, Notes & Student Restriction Actions
    fun clearOpenedLiveSessionId() {
        _openedLiveSessionId.value = null
    }

    fun setObservedLiveSession(sessionId: String?) {
        _observedLiveSessionId.value = sessionId
    }

    private fun canCallerActAsTeacherOrAdmin(): Boolean {
        if (isMasterAdmin) return true
        val access = (appAccessState.value as? UiState.Success)?.data
        return access is ResolvedAppAccess.TeacherOnly || access is ResolvedAppAccess.TeacherAndStaff
    }

    fun adminAuthorizeStudentRemoval(
        batchId: String,
        batchTitle: String,
        student: StudentCloudRecord,
        rollNumber: String,
        approveRemoval: Boolean,
        directiveNote: String
    ) {
        viewModelScope.launch {
            val bmEmail = allBatches.value.firstOrNull { it.id == batchId }?.batchManagerEmail
                ?.trim()?.lowercase()
                ?: teamMembers.value.firstOrNull {
                    StaffRole.fromRaw(it.role).isBatchManager && it.managedBatchId == batchId
                }?.handle?.trim()?.lowercase()
                ?: ""
            val res = liveClassroomRepository.adminSetRemovalDirective(
                batchId = batchId,
                batchTitle = batchTitle,
                studentUid = student.userId.ifBlank { student.id },
                studentName = student.displayName,
                studentEmail = student.email,
                rollNumber = rollNumber,
                batchManagerEmail = bmEmail,
                approveRemoval = approveRemoval,
                directiveNote = directiveNote,
                blockNow = null
            )
            _statusMessage.value = res.fold(
                onSuccess = { it },
                onFailure = { err -> err.message ?: "Could not update removal directive" }
            )
        }
    }

    fun adminBlockOrUnblockStudent(
        batchId: String,
        batchTitle: String,
        studentUid: String,
        studentName: String,
        studentEmail: String,
        rollNumber: String,
        block: Boolean,
        directiveNote: String = ""
    ) {
        viewModelScope.launch {
            val bmEmail = allBatches.value.firstOrNull { it.id == batchId }?.batchManagerEmail
                ?.trim()?.lowercase()
                ?: teamMembers.value.firstOrNull {
                    StaffRole.fromRaw(it.role).isBatchManager && it.managedBatchId == batchId
                }?.handle?.trim()?.lowercase()
                ?: ""
            val res = liveClassroomRepository.adminSetRemovalDirective(
                batchId = batchId,
                batchTitle = batchTitle,
                studentUid = studentUid,
                studentName = studentName,
                studentEmail = studentEmail,
                rollNumber = rollNumber,
                batchManagerEmail = bmEmail,
                approveRemoval = block,
                directiveNote = if (block) directiveNote else "",
                blockNow = block
            )
            _statusMessage.value = res.fold(
                onSuccess = { it },
                onFailure = { err -> err.message ?: "Failed to update student block state" }
            )
        }
    }

    fun batchManagerBlockApprovedStudent(
        batchId: String,
        studentUid: String,
        studentName: String
    ) {
        viewModelScope.launch {
            val actorName = ((appAccessState.value as? UiState.Success)?.data as? ResolvedAppAccess.BatchManagerOnly)
                ?.grant?.name.orEmpty().ifBlank { "Batch Manager" }
            val res = liveClassroomRepository.batchManagerSetBlockState(
                batchId = batchId,
                studentUid = studentUid,
                studentName = studentName,
                block = true,
                actorName = actorName
            )
            _statusMessage.value = res.fold(
                onSuccess = { it },
                onFailure = { err -> err.message ?: "Master Admin authorization required first." }
            )
        }
    }

    fun batchManagerUnblockStudent(
        batchId: String,
        studentUid: String,
        studentName: String
    ) {
        viewModelScope.launch {
            val actorName = ((appAccessState.value as? UiState.Success)?.data as? ResolvedAppAccess.BatchManagerOnly)
                ?.grant?.name.orEmpty().ifBlank { "Batch Manager" }
            val res = liveClassroomRepository.batchManagerSetBlockState(
                batchId = batchId,
                studentUid = studentUid,
                studentName = studentName,
                block = false,
                actorName = actorName
            )
            _statusMessage.value = res.fold(
                onSuccess = { it },
                onFailure = { err -> err.message ?: "Could not unblock student" }
            )
        }
    }

    fun adminDeleteStudentId(student: StudentCloudRecord, reason: String) {
        if (!isMasterAdmin) {
            _statusMessage.value = "Only Master Admin can delete a Student ID globally."
            return
        }
        viewModelScope.launch {
            val studentUid = student.userId.ifBlank { student.id }
            val res = studentDirectoryRepository.adminDeleteFullStudentId(
                studentUid = studentUid,
                studentName = student.displayName,
                studentEmail = student.email,
                reason = reason
            )
            _statusMessage.value = res.fold(
                onSuccess = { it },
                onFailure = { err -> err.message ?: "Could not delete Student ID" }
            )
        }
    }

    fun batchManagerDeleteStudentId(
        batchId: String,
        batchTitle: String,
        studentUid: String,
        studentName: String,
        studentEmail: String,
        reason: String
    ) {
        val access = (appAccessState.value as? UiState.Success)?.data
        val isAllowedBm = access is ResolvedAppAccess.BatchManagerOnly &&
            access.grant.managedBatchId == batchId
        if (!isMasterAdmin && !isAllowedBm) {
            _statusMessage.value = "Only this batch's Batch Manager or Master Admin can delete a student ID here."
            return
        }
        val actorName = when {
            isMasterAdmin -> "Master Admin"
            access is ResolvedAppAccess.BatchManagerOnly -> access.grant.name.ifBlank { "Batch Manager" }
            else -> "Batch Manager"
        }
        viewModelScope.launch {
            val res = studentDirectoryRepository.deleteStudentFromBatch(
                batchId = batchId,
                batchTitle = batchTitle,
                studentUid = studentUid,
                studentName = studentName,
                studentEmail = studentEmail,
                deletedByRole = if (isMasterAdmin) "Master Admin" else "Batch Manager",
                reason = reason,
                actorName = actorName
            )
            _statusMessage.value = res.fold(
                onSuccess = { it },
                onFailure = { err -> err.message ?: "Could not delete Student ID from batch" }
            )
        }
    }

    fun startLiveClass(
        teacherId: String,
        batch: Batch,
        title: String,
        subject: String,
        boardNote: String,
        boardFormula: String,
        isDemoFree: Boolean,
        recordingEnabled: Boolean,
        videoUrl: String = ""
    ) {
        viewModelScope.launch {
            val (msg, sessionId) = repository.startLiveClass(
                teacherId = teacherId,
                batch = batch,
                title = title,
                subject = subject,
                boardNote = boardNote,
                boardFormula = boardFormula,
                isDemoFree = isDemoFree,
                recordingEnabled = recordingEnabled,
                videoUrl = videoUrl
            )
            _statusMessage.value = msg
            if (sessionId != null) {
                repository.getLiveSessionOnce(sessionId)?.let { created ->
                    liveClassroomRepository.upsertCloudLiveSession(created, isNew = true)
                    liveClassroomRepository.sendCloudLiveChatMessage(
                        messageId = "chat_start_$sessionId",
                        sessionId = sessionId,
                        batchId = created.batchId,
                        senderName = created.teacherName,
                        senderRole = "TEACHER",
                        message = "Live class started for ${created.batchTitle}! Ask your doubts or answer live polls.",
                        doubt = false,
                        createdAtMillis = created.startedAtMillis
                    )
                }
                _openedLiveSessionId.value = sessionId
            }
        }
    }

    fun updateLiveBoard(sessionId: String, boardNote: String, boardFormula: String) {
        viewModelScope.launch {
            val local = liveSessions.value.firstOrNull { it.id == sessionId }
            if (local != null && repository.getLiveSessionOnce(sessionId) == null) {
                repository.upsertLiveSessionLocal(local)
            }
            _statusMessage.value = repository.updateLiveBoard(sessionId, boardNote, boardFormula)
            repository.getLiveSessionOnce(sessionId)?.let { updated ->
                liveClassroomRepository.upsertCloudLiveSession(updated, isNew = false)
            }
        }
    }

    fun updateLiveVideoUrl(sessionId: String, videoUrl: String) {
        viewModelScope.launch {
            val local = liveSessions.value.firstOrNull { it.id == sessionId }
            if (local != null && repository.getLiveSessionOnce(sessionId) == null) {
                repository.upsertLiveSessionLocal(local)
            }
            val msg = repository.updateLiveVideoUrl(sessionId, videoUrl)
            _statusMessage.value = msg
            repository.getLiveSessionOnce(sessionId)?.let { updated ->
                if (updated.videoUrl.isBlank() || updated.videoUrl.startsWith("https://", ignoreCase = true)) {
                    liveClassroomRepository.upsertCloudLiveSession(updated, isNew = false)
                }
            }
        }
    }

    fun toggleLiveRecording(sessionId: String, enabled: Boolean) {
        viewModelScope.launch {
            val local = liveSessions.value.firstOrNull { it.id == sessionId }
            if (local != null && repository.getLiveSessionOnce(sessionId) == null) {
                repository.upsertLiveSessionLocal(local)
            }
            _statusMessage.value = repository.toggleLiveRecordingSetting(sessionId, enabled)
            repository.getLiveSessionOnce(sessionId)?.let { updated ->
                liveClassroomRepository.upsertCloudLiveSession(updated, isNew = false)
            }
        }
    }

    fun endLiveClass(sessionId: String, publishRecording: Boolean) {
        viewModelScope.launch {
            val local = liveSessions.value.firstOrNull { it.id == sessionId }
            if (local != null && repository.getLiveSessionOnce(sessionId) == null) {
                repository.upsertLiveSessionLocal(local)
            }
            _statusMessage.value = repository.endLiveClass(sessionId, publishRecording)
            repository.getLiveSessionOnce(sessionId)?.let { ended ->
                liveClassroomRepository.upsertCloudLiveSession(ended, isNew = false)
            }
        }
    }

    fun setRecordedLiveAvailability(sessionId: String, makeAvailable: Boolean) {
        viewModelScope.launch {
            val local = liveSessions.value.firstOrNull { it.id == sessionId }
            if (local != null && repository.getLiveSessionOnce(sessionId) == null) {
                repository.upsertLiveSessionLocal(local)
            }
            _statusMessage.value = repository.setRecordedLiveAvailability(sessionId, makeAvailable)
            repository.getLiveSessionOnce(sessionId)?.let { updated ->
                liveClassroomRepository.upsertCloudLiveSession(updated, isNew = false)
            }
        }
    }

    fun sendLiveChatMessage(
        sessionId: String,
        senderName: String,
        senderRole: String,
        message: String,
        isDoubt: Boolean
    ) {
        viewModelScope.launch {
            val session = liveSessions.value.firstOrNull { it.id == sessionId }
                ?: repository.getLiveSessionOnce(sessionId)
            val isTeacherSender = senderRole.equals("TEACHER", ignoreCase = true)
            if (!isTeacherSender && session != null && blockedBatchIds.value.contains(session.batchId)) {
                _enrollmentAlert.value = "You are blocked from ${session.batchTitle} and cannot send live messages."
                return@launch
            }
            val saved = repository.sendLiveChatMessage(
                sessionId = sessionId,
                senderName = senderName,
                senderRole = senderRole,
                message = message,
                isDoubt = isDoubt
            )
            if (saved != null && session != null) {
                liveClassroomRepository.sendCloudLiveChatMessage(
                    messageId = saved.id,
                    sessionId = sessionId,
                    batchId = session.batchId,
                    senderName = saved.senderName,
                    senderRole = saved.senderRole,
                    message = saved.message,
                    doubt = saved.isDoubt,
                    createdAtMillis = saved.createdAtMillis
                )
            }
        }
    }

    fun createTeacherLivePoll(
        session: LiveSessionEntity,
        question: String,
        options: List<String>,
        correctOptionIndex: Int
    ) {
        if (!canCallerActAsTeacherOrAdmin()) {
            _statusMessage.value = "Only Teacher can launch live polls."
            return
        }
        viewModelScope.launch {
            val access = (appAccessState.value as? UiState.Success)?.data
            val teacherDisplayName = when (access) {
                is ResolvedAppAccess.TeacherOnly -> access.grant.name
                is ResolvedAppAccess.TeacherAndStaff -> access.grant.name
                ResolvedAppAccess.Admin -> session.teacherName.ifBlank { "Master Admin" }
                else -> session.teacherName
            }
            val res = liveClassroomRepository.createTeacherLivePoll(
                session = session,
                question = question,
                options = options,
                correctOptionIndex = correctOptionIndex,
                teacherDisplayName = teacherDisplayName
            )
            _statusMessage.value = res.fold(
                onSuccess = { "Live Poll launched for all students!" },
                onFailure = { err -> err.message ?: "Failed to create live poll" }
            )
        }
    }

    fun closeTeacherLivePoll(pollId: String) {
        if (!canCallerActAsTeacherOrAdmin()) {
            _statusMessage.value = "Only Teacher can close live polls."
            return
        }
        viewModelScope.launch {
            val res = liveClassroomRepository.closeTeacherLivePoll(pollId)
            _statusMessage.value = res.fold(
                onSuccess = { "Poll closed" },
                onFailure = { err -> err.message ?: "Could not close poll" }
            )
        }
    }

    fun voteInLivePoll(poll: CloudLivePoll, optionIndex: Int) {
        viewModelScope.launch {
            if (!canCallerActAsTeacherOrAdmin() && blockedBatchIds.value.contains(poll.batchId)) {
                _enrollmentAlert.value = "You are blocked from ${poll.batchTitle} and cannot vote in live polls."
                return@launch
            }
            val profileName = (profileState.value as? UiState.Success)?.data?.displayName ?: "Student"
            val res = liveClassroomRepository.castLivePollVote(
                poll = poll,
                optionIndex = optionIndex,
                voterName = profileName
            )
            res.onFailure { err ->
                _statusMessage.value = err.message ?: "Could not submit vote"
            }
        }
    }

    fun publishPostLiveNote(
        session: LiveSessionEntity,
        noteTitle: String,
        noteContent: String,
        keyTakeaways: String
    ) {
        if (!canCallerActAsTeacherOrAdmin()) {
            _statusMessage.value = "Only Teacher can share post-live class notes."
            return
        }
        if (LiveSessionStatus.fromRaw(session.status) != LiveSessionStatus.ENDED) {
            _statusMessage.value = "End the live class first. Teacher gives class notes after the class ends."
            return
        }
        viewModelScope.launch {
            val res = liveClassroomRepository.publishLiveClassNote(
                session = session,
                noteTitle = noteTitle,
                noteContent = noteContent,
                keyTakeaways = keyTakeaways
            )
            _statusMessage.value = res.fold(
                onSuccess = { "Class notes published to ${session.batchTitle}!" },
                onFailure = { err -> err.message ?: "Failed to publish class notes" }
            )
        }
    }

    fun deletePostLiveNote(noteId: String) {
        if (!canCallerActAsTeacherOrAdmin()) {
            _statusMessage.value = "Only Teacher can delete class notes."
            return
        }
        viewModelScope.launch {
            val res = liveClassroomRepository.deleteLiveClassNote(noteId)
            _statusMessage.value = res.fold(
                onSuccess = { "Class note deleted" },
                onFailure = { err -> err.message ?: "Could not delete class note" }
            )
        }
    }

    // Customer Service & Helpline Actions
    fun saveHelplineConfig(phoneNumber: String, supportHours: String, supportNote: String) {
        viewModelScope.launch {
            val res = customerServiceRepository.saveHelplineConfig(
                phoneNumber = phoneNumber,
                supportHours = supportHours,
                supportNote = supportNote
            )
            _statusMessage.value = res.fold(
                onSuccess = {
                    if (phoneNumber.isBlank()) {
                        "Helpline number cleared"
                    } else {
                        "Helpline number updated on Student Home!"
                    }
                },
                onFailure = { err -> "Failed to save helpline: ${err.message ?: "permission error"}" }
            )
        }
    }

    fun submitSupportTicket(
        category: String,
        subject: String,
        message: String,
        phoneOverride: String
    ) {
        viewModelScope.launch {
            val profile = (profileState.value as? UiState.Success)?.data
            val studentName = profile?.displayName?.ifBlank { "Student" } ?: "Student"
            val phone = phoneOverride.trim().ifBlank { profile?.phoneNumber.orEmpty() }
            if (phone.isNotBlank() && profile != null && profile.phoneNumber.isBlank()) {
                repository.updateStudentDetails(
                    displayName = studentName,
                    phoneNumber = phone,
                    address = profile.address
                )
            }
            val res = customerServiceRepository.submitSupportTicket(
                studentName = studentName,
                studentEmail = signedInEmail,
                studentPhone = phone,
                category = category,
                subject = subject,
                message = message
            )
            _statusMessage.value = res.fold(
                onSuccess = { "Support ticket sent! Staff & Admin will reply shortly." },
                onFailure = { err -> "Could not send ticket: ${err.message ?: "try again"}" }
            )
        }
    }

    fun replyToSupportTicket(
        ticketId: String,
        replyText: String,
        roleLabel: String,
        newStatus: SupportTicketStatus
    ) {
        viewModelScope.launch {
            val access = (appAccessState.value as? UiState.Success)?.data
            val senderName = when (access) {
                is ResolvedAppAccess.StaffOnly -> access.grant.name
                is ResolvedAppAccess.TeacherAndStaff -> access.grant.name
                ResolvedAppAccess.Admin -> "Master Admin"
                else -> roleLabel
            }
            val res = customerServiceRepository.replyToSupportTicket(
                ticketId = ticketId,
                replyText = replyText,
                repliedByName = senderName,
                repliedByRole = roleLabel,
                newStatus = newStatus
            )
            _statusMessage.value = res.fold(
                onSuccess = { "Customer service reply sent to student!" },
                onFailure = { err -> "Reply failed: ${err.message ?: "permission error"}" }
            )
        }
    }

    fun markMySupportTicketResolved(ticketId: String) {
        viewModelScope.launch {
            val res = customerServiceRepository.markTicketResolvedByStudent(ticketId)
            _statusMessage.value = res.fold(
                onSuccess = { "Ticket marked resolved" },
                onFailure = { err -> "Update failed: ${err.message ?: "try again"}" }
            )
        }
    }

    fun sendStudentSupportFollowUp(ticketId: String, followUpText: String) {
        viewModelScope.launch {
            val studentName = (profileState.value as? UiState.Success)?.data?.displayName
                ?.ifBlank { "Student" } ?: "Student"
            val res = customerServiceRepository.sendStudentChatFollowUp(
                ticketId = ticketId,
                studentName = studentName,
                followUpText = followUpText
            )
            _statusMessage.value = res.fold(
                onSuccess = { "Chat message sent to Support!" },
                onFailure = { err -> "Send failed: ${err.message ?: "try again"}" }
            )
        }
    }

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
