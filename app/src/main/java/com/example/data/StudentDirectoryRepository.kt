package com.example.data

import android.content.Context
import androidx.annotation.Keep
import com.example.R
import com.example.model.Batch
import com.example.model.BatchEnrollment
import com.example.model.ExamGoal
import com.example.model.StaffRole
import com.example.model.encodeBatchRollEntry
import com.example.model.formatBatchRollNumber
import com.google.android.gms.tasks.Task
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.abs

private val VALID_DOC_ID_REGEX = Regex("^[a-zA-Z0-9_\\-]+$")

@Keep
@IgnoreExtraProperties
data class StudentCloudRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val email: String = "",
    val displayName: String = "Champion",
    val phoneNumber: String = "",
    val address: String = "",
    val examGoal: String = ExamGoal.IIT_JEE.name,
    val enrolledBatches: List<String> = emptyList(),
    val enrolledBatchIds: List<String> = emptyList(),
    val batchRollNumbers: List<String> = emptyList(),
    val enrolledBatchCount: Int = 0,
    val completedLectures: Int = 0,
    val totalWatchSeconds: Long = 0L,
    val testsAttempted: Int = 0,
    val latestTestTitle: String = "",
    val latestTestScore: String = "",
    val totalCorrectAnswers: Int = 0,
    val totalQuestionsAttempted: Int = 0,
    val totalStudyNotes: Int = 0,
    val authorizedStaffEmails: List<String> = emptyList(),
    val syncedByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudBatchStudentRecord(
    @DocumentId val id: String = "",
    val batchId: String = "",
    val batchTitle: String = "",
    val studentUid: String = "",
    val email: String = "",
    val displayName: String = "Champion",
    val phoneNumber: String = "",
    val address: String = "",
    val examGoal: String = ExamGoal.IIT_JEE.name,
    val rollNumber: String = "",
    val completedLectures: Int = 0,
    val totalWatchSeconds: Long = 0L,
    val testsAttempted: Int = 0,
    val latestTestTitle: String = "",
    val latestTestScore: String = "",
    val totalCorrectAnswers: Int = 0,
    val totalQuestionsAttempted: Int = 0,
    val totalStudyNotes: Int = 0,
    val batchManagerEmail: String = "",
    val authorizedViewerEmails: List<String> = emptyList(),
    val updatedByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toStudentCloudRecord(): StudentCloudRecord = StudentCloudRecord(
        id = studentUid.ifBlank { id },
        userId = studentUid,
        email = email,
        displayName = displayName,
        phoneNumber = phoneNumber,
        address = address,
        examGoal = examGoal,
        enrolledBatches = listOf(batchTitle).filter { it.isNotBlank() },
        enrolledBatchIds = listOf(batchId).filter { it.isNotBlank() },
        batchRollNumbers = listOfNotNull(
            rollNumber.takeIf { it.isNotBlank() }?.let { encodeBatchRollEntry(batchId, batchTitle, it) }
        ),
        enrolledBatchCount = 1,
        completedLectures = completedLectures,
        totalWatchSeconds = totalWatchSeconds,
        testsAttempted = testsAttempted,
        latestTestTitle = latestTestTitle,
        latestTestScore = latestTestScore,
        totalCorrectAnswers = totalCorrectAnswers,
        totalQuestionsAttempted = totalQuestionsAttempted,
        totalStudyNotes = totalStudyNotes,
        createdAt = createdAt,
        updatedAt = updatedAt
    )
}

data class StudentSyncPayload(
    val email: String,
    val displayName: String,
    val phoneNumber: String,
    val address: String,
    val examGoal: String,
    val enrolledBatches: List<String>,
    val enrolledBatchIds: List<String> = emptyList(),
    val batchRollNumbers: List<String> = emptyList(),
    val enrolledBatchCount: Int,
    val completedLectures: Int,
    val totalWatchSeconds: Long,
    val testsAttempted: Int,
    val latestTestTitle: String,
    val latestTestScore: String,
    val totalCorrectAnswers: Int,
    val totalQuestionsAttempted: Int,
    val totalStudyNotes: Int
)

private suspend fun <T> Task<T>.awaitDirectoryTask(): T =
    suspendCancellableCoroutine { cont ->
        addOnSuccessListener { result ->
            if (cont.isActive) cont.resume(result)
        }
        addOnFailureListener { error ->
            if (cont.isActive) cont.resumeWithException(error)
        }
        addOnCanceledListener {
            cont.cancel()
        }
    }

class StudentDirectoryRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun isValidDocId(raw: String): Boolean =
        raw.length in 1..128 && VALID_DOC_ID_REGEX.matches(raw)

    fun fallbackDeterministicRollNumber(batchId: String, batchTitle: String, seedUid: String): String {
        val rawSeed = "${seedUid.ifBlank { "local" }}:$batchId"
        val seq = (abs(rawSeed.hashCode()) % 8999) + 1000L
        return formatBatchRollNumber(batchTitle, seq)
    }

    suspend fun allocateBatchRollNumber(
        batchId: String,
        batchTitle: String,
        studentUidOverride: String = ""
    ): String {
        val cleanBatchId = batchId.trim().take(64)
        val uid = studentUidOverride.ifBlank { auth.currentUser?.uid.orEmpty() }
        if (!isValidDocId(cleanBatchId) || auth.currentUser == null) {
            return fallbackDeterministicRollNumber(cleanBatchId, batchTitle, uid)
        }
        val counterRef = db.collection("batchCounters").document(cleanBatchId)
        return try {
            val allocatedSeq = db.runTransaction { tx ->
                val snap = tx.get(counterRef)
                val nextSeq = if (snap.exists()) {
                    ((snap.getLong("lastRollSeq") ?: 0L) + 1L).coerceAtLeast(1L)
                } else {
                    1L
                }
                if (snap.exists()) {
                    tx.update(
                        counterRef,
                        mapOf(
                            "batchId" to cleanBatchId,
                            "lastRollSeq" to nextSeq,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                } else {
                    tx.set(
                        counterRef,
                        mapOf(
                            "batchId" to cleanBatchId,
                            "lastRollSeq" to 1L,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                nextSeq
            }.awaitDirectoryTask()
            formatBatchRollNumber(batchTitle, allocatedSeq)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, counterRef.path)
            fallbackDeterministicRollNumber(cleanBatchId, batchTitle, uid)
        }
    }

    suspend fun fetchMyStudentRecordOnce(): Result<StudentCloudRecord?> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Not signed in"))
        if (!isValidDocId(uid)) {
            return Result.failure(IllegalArgumentException("Invalid user ID"))
        }
        val docRef = db.collection("studentRecords").document(uid)
        return try {
            val snap = docRef.get().awaitDirectoryTask()
            val record = if (snap.exists()) {
                snap.toObject(
                    StudentCloudRecord::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            } else {
                null
            }
            Result.success(record)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun syncMyStudentRecord(payload: StudentSyncPayload): Result<Unit> {
        val user = auth.currentUser
            ?: return Result.failure(IllegalStateException("Google Sign-In required"))
        val uid = user.uid
        if (!isValidDocId(uid)) {
            return Result.failure(IllegalArgumentException("Invalid UID"))
        }
        val docRef = db.collection("studentRecords").document(uid)
        val cleanEmail = (user.email?.takeIf { it.isNotBlank() } ?: payload.email)
            .trim()
            .lowercase()
            .take(160)
        val cleanGoal = ExamGoal.fromRaw(payload.examGoal).name
        val cleanBatches = payload.enrolledBatches
            .map { it.trim().take(120) }
            .filter { it.isNotEmpty() }
            .take(10)
        val cleanBatchIds = payload.enrolledBatchIds
            .map { it.trim().take(64) }
            .filter { it.isNotEmpty() }
            .take(10)
        val cleanRolls = payload.batchRollNumbers
            .map { it.trim().take(180) }
            .filter { it.isNotEmpty() }
            .take(10)

        val mutableFields = mapOf<String, Any>(
            "email" to cleanEmail,
            "displayName" to payload.displayName.trim().ifBlank { "Champion" }.take(80),
            "phoneNumber" to payload.phoneNumber.trim().take(24),
            "address" to payload.address.trim().take(240),
            "examGoal" to cleanGoal,
            "enrolledBatches" to cleanBatches,
            "enrolledBatchIds" to cleanBatchIds,
            "batchRollNumbers" to cleanRolls,
            "enrolledBatchCount" to payload.enrolledBatchCount.coerceIn(0, 20),
            "completedLectures" to payload.completedLectures.coerceIn(0, 10000),
            "totalWatchSeconds" to payload.totalWatchSeconds.coerceIn(0L, 10_000_000L),
            "testsAttempted" to payload.testsAttempted.coerceIn(0, 10000),
            "latestTestTitle" to payload.latestTestTitle.trim().take(120),
            "latestTestScore" to payload.latestTestScore.trim().take(60),
            "totalCorrectAnswers" to payload.totalCorrectAnswers.coerceIn(0, 1_000_000),
            "totalQuestionsAttempted" to payload.totalQuestionsAttempted.coerceIn(0, 1_000_000),
            "totalStudyNotes" to payload.totalStudyNotes.coerceIn(0, 10000),
            "updatedAt" to FieldValue.serverTimestamp()
        )

        return try {
            val snap = docRef.get().awaitDirectoryTask()
            if (snap.exists()) {
                docRef.update(mutableFields).awaitDirectoryTask()
            } else {
                val createFields = mutableFields.toMutableMap().apply {
                    put("userId", uid)
                    put("createdAt", FieldValue.serverTimestamp())
                }
                docRef.set(createFields).awaitDirectoryTask()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun syncMyBatchStudentRecords(
        payload: StudentSyncPayload,
        enrollments: List<BatchEnrollment>,
        batchesById: Map<String, Batch>
    ): Result<Unit> {
        val user = auth.currentUser
            ?: return Result.failure(IllegalStateException("Google Sign-In required"))
        val uid = user.uid
        if (!isValidDocId(uid)) {
            return Result.failure(IllegalArgumentException("Invalid UID"))
        }
        val cleanEmail = (user.email?.takeIf { it.isNotBlank() } ?: payload.email)
            .trim()
            .lowercase()
            .take(160)
        val cleanGoal = ExamGoal.fromRaw(payload.examGoal).name
        val cleanName = payload.displayName.trim().ifBlank { "Champion" }.take(80)
        val cleanPhone = payload.phoneNumber.trim().take(24)
        val cleanAddress = payload.address.trim().take(240)
        val cleanLatestTitle = payload.latestTestTitle.trim().take(120)
        val cleanLatestScore = payload.latestTestScore.trim().take(60)
        val activeBatchIds = enrollments.map { it.batchId }.toSet()

        return try {
            // Remove stale batchStudentRecords for batches student left
            val existingOwnDocs = db.collection("batchStudentRecords")
                .whereEqualTo("studentUid", uid)
                .get()
                .awaitDirectoryTask()
                .documents
            for (doc in existingOwnDocs) {
                val docBatchId = doc.getString("batchId").orEmpty()
                if (docBatchId.isNotEmpty() && !activeBatchIds.contains(docBatchId)) {
                    runCatching { doc.reference.delete().awaitDirectoryTask() }
                }
            }

            for (enrollment in enrollments) {
                val batchId = enrollment.batchId.trim().take(64)
                if (!isValidDocId(batchId)) continue
                val recordId = "${batchId}__${uid}"
                if (!isValidDocId(recordId)) continue
                val batch = batchesById[batchId]
                val batchTitle = (batch?.title ?: enrollment.batchTitle).trim().ifBlank { batchId }.take(120)
                val rollNo = enrollment.rollNumber.trim()
                    .ifBlank { fallbackDeterministicRollNumber(batchId, batchTitle, uid) }
                    .take(40)
                val bmEmail = batch?.batchManagerEmail?.trim()?.lowercase()?.take(160).orEmpty()

                val docRef = db.collection("batchStudentRecords").document(recordId)
                val deletedMarker = runCatching {
                    db.collection("deletedStudentAccounts").document(recordId).get().awaitDirectoryTask()
                }.getOrNull()
                if (deletedMarker?.exists() == true) continue
                val snap = docRef.get().awaitDirectoryTask()
                if (snap.exists()) {
                    val existingBm = snap.getString("batchManagerEmail").orEmpty()
                    val effectiveBm = bmEmail.ifBlank { existingBm }
                    docRef.update(
                        mapOf(
                            "batchTitle" to batchTitle,
                            "email" to cleanEmail,
                            "displayName" to cleanName,
                            "phoneNumber" to cleanPhone,
                            "address" to cleanAddress,
                            "examGoal" to cleanGoal,
                            "rollNumber" to rollNo,
                            "completedLectures" to payload.completedLectures.coerceIn(0, 10000),
                            "totalWatchSeconds" to payload.totalWatchSeconds.coerceIn(0L, 10_000_000L),
                            "testsAttempted" to payload.testsAttempted.coerceIn(0, 10000),
                            "latestTestTitle" to cleanLatestTitle,
                            "latestTestScore" to cleanLatestScore,
                            "totalCorrectAnswers" to payload.totalCorrectAnswers.coerceIn(0, 1_000_000),
                            "totalQuestionsAttempted" to payload.totalQuestionsAttempted.coerceIn(0, 1_000_000),
                            "totalStudyNotes" to payload.totalStudyNotes.coerceIn(0, 10000),
                            "batchManagerEmail" to effectiveBm,
                            "updatedByUid" to uid,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).awaitDirectoryTask()
                } else {
                    val initialViewers = if (isValidAuthorizedEmail(bmEmail)) listOf(bmEmail) else emptyList()
                    docRef.set(
                        mapOf(
                            "batchId" to batchId,
                            "batchTitle" to batchTitle,
                            "studentUid" to uid,
                            "email" to cleanEmail,
                            "displayName" to cleanName,
                            "phoneNumber" to cleanPhone,
                            "address" to cleanAddress,
                            "examGoal" to cleanGoal,
                            "rollNumber" to rollNo,
                            "completedLectures" to payload.completedLectures.coerceIn(0, 10000),
                            "totalWatchSeconds" to payload.totalWatchSeconds.coerceIn(0L, 10_000_000L),
                            "testsAttempted" to payload.testsAttempted.coerceIn(0, 10000),
                            "latestTestTitle" to cleanLatestTitle,
                            "latestTestScore" to cleanLatestScore,
                            "totalCorrectAnswers" to payload.totalCorrectAnswers.coerceIn(0, 1_000_000),
                            "totalQuestionsAttempted" to payload.totalQuestionsAttempted.coerceIn(0, 1_000_000),
                            "totalStudyNotes" to payload.totalStudyNotes.coerceIn(0, 10000),
                            "batchManagerEmail" to bmEmail,
                            "authorizedViewerEmails" to initialViewers,
                            "updatedByUid" to uid,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).awaitDirectoryTask()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "batchStudentRecords")
            Result.failure(e)
        }
    }

    fun observeBatchStudentRecordsForEmail(
        viewerEmail: String,
        managedBatchId: String
    ): Flow<List<StudentCloudRecord>> = flow {
        val user = auth.currentUser
            ?: throw IllegalStateException("Google Sign-In required.")
        val cleanEmail = viewerEmail.trim().lowercase()
        val cleanBatchId = managedBatchId.trim()
        if (!user.isEmailVerified || cleanEmail.isBlank() || cleanBatchId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        db.collection("batchStudentRecords")
            .whereArrayContains("authorizedViewerEmails", cleanEmail)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    CloudBatchStudentRecord::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
                    .filter { it.batchId == cleanBatchId }
                    .map { it.toStudentCloudRecord() }
                    .sortedByDescending { it.updatedAt?.seconds ?: 0L }
            }
            .collect { emit(it) }
    }

    suspend fun syncBatchViewerEmailsForManager(
        batchId: String,
        batchTitle: String,
        managerEmail: String,
        viewerEmails: List<String>
    ): Result<Unit> {
        val user = auth.currentUser ?: return Result.success(Unit)
        val cleanBatchId = batchId.trim().take(64)
        val cleanBatchTitle = batchTitle.trim().take(120)
        val cleanBmEmail = managerEmail.trim().lowercase().take(160)
        if (!user.isEmailVerified || cleanBatchId.isEmpty() || !isValidAuthorizedEmail(cleanBmEmail)) {
            return Result.success(Unit)
        }
        val desiredViewers = (listOf(cleanBmEmail) + viewerEmails.map { it.trim().lowercase() })
            .filter { isValidAuthorizedEmail(it) && it.length <= 160 }
            .distinct()
            .take(30)

        return try {
            val snap = db.collection("batchStudentRecords")
                .whereArrayContains("authorizedViewerEmails", cleanBmEmail)
                .get()
                .awaitDirectoryTask()
            for (doc in snap.documents) {
                if (doc.getString("batchId") != cleanBatchId) continue
                val existing = doc.toObject(
                    CloudBatchStudentRecord::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ) ?: continue
                if (existing.authorizedViewerEmails == desiredViewers &&
                    existing.batchManagerEmail == cleanBmEmail &&
                    existing.batchTitle == cleanBatchTitle
                ) {
                    continue
                }
                doc.reference.update(
                    mapOf(
                        "batchTitle" to cleanBatchTitle.ifBlank { existing.batchTitle },
                        "batchManagerEmail" to cleanBmEmail,
                        "authorizedViewerEmails" to desiredViewers,
                        "updatedByUid" to user.uid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).awaitDirectoryTask()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "batchStudentRecords")
            Result.failure(e)
        }
    }

    suspend fun syncMasterAdminBatchStudentRecords(
        students: List<StudentCloudRecord>,
        batches: List<Batch>,
        grants: List<RoleGrant>
    ): Result<Unit> {
        val user = auth.currentUser ?: return Result.success(Unit)
        if (!isMasterAdminEmail(user.email, user.isEmailVerified)) return Result.success(Unit)
        val adminUid = user.uid

        val batchesById = batches.associateBy { it.id }
        val batchIdByTitleLower = batches.associate { it.title.trim().lowercase() to it.id }
        val bmByBatchId = mutableMapOf<String, String>()
        batches.forEach { b ->
            val bm = b.batchManagerEmail.trim().lowercase()
            if (isValidAuthorizedEmail(bm)) bmByBatchId[b.id] = bm
        }
        grants.filter { StaffRole.fromRaw(it.role).isBatchManager }.forEach { g ->
            val bm = g.email.trim().lowercase()
            val bid = g.managedBatchId.trim()
            if (bid.isNotEmpty() && isValidAuthorizedEmail(bm)) {
                bmByBatchId[bid] = bm
            }
        }
        val viewersByBatchId = grants
            .filter { StaffRole.fromRaw(it.role).canViewStudentDataOnly && it.managedBatchId.isNotBlank() }
            .groupBy { it.managedBatchId.trim() }
            .mapValues { (_, list) ->
                list.map { it.email.trim().lowercase() }.filter { isValidAuthorizedEmail(it) }.distinct()
            }

        return try {
            for (student in students) {
                val studentUid = student.userId.ifBlank { student.id }
                if (!isValidDocId(studentUid)) continue

                val decodedRolls = student.batchRollNumbers.mapNotNull { com.example.model.decodeBatchRollEntry(it) }
                val resolvedIdsFromTitles = student.enrolledBatches
                    .mapNotNull { title -> batchIdByTitleLower[title.trim().lowercase()] }
                val batchIdsToSync = (student.enrolledBatchIds + decodedRolls.map { it.batchId } + resolvedIdsFromTitles)
                    .map { it.trim() }
                    .filter { isValidDocId(it) }
                    .distinct()

                for (batchId in batchIdsToSync) {
                    val recordId = "${batchId}__${studentUid}"
                    if (!isValidDocId(recordId)) continue
                    val batch = batchesById[batchId]
                    val decodedRoll = decodedRolls.firstOrNull { it.batchId == batchId }
                    val batchTitle = (batch?.title ?: decodedRoll?.batchTitle ?: batchId).trim().take(120)
                    val rollNumber = decodedRoll?.rollNumber?.takeIf { it.isNotBlank() }
                        ?: fallbackDeterministicRollNumber(batchId, batchTitle, studentUid)
                    val bmEmail = bmByBatchId[batchId].orEmpty()
                    val desiredViewers = (listOfNotNull(bmEmail.takeIf { it.isNotBlank() }) +
                        viewersByBatchId[batchId].orEmpty())
                        .distinct()
                        .take(30)

                    val docRef = db.collection("batchStudentRecords").document(recordId)
                    val isBatchDeleted = runCatching {
                        db.collection("deletedStudentAccounts").document(recordId).get().awaitDirectoryTask().exists() ||
                            db.collection("deletedStudentAccounts").document("ALL__${studentUid}").get().awaitDirectoryTask().exists()
                    }.getOrDefault(false)
                    if (isBatchDeleted) continue
                    val snap = docRef.get().awaitDirectoryTask()
                    val existing = if (snap.exists()) {
                        snap.toObject(
                            CloudBatchStudentRecord::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else {
                        null
                    }
                    val cleanEmail = student.email.trim().lowercase().take(160)
                    val cleanName = student.displayName.trim().ifBlank { "Champion" }.take(80)
                    val cleanPhone = student.phoneNumber.trim().take(24)
                    val cleanAddr = student.address.trim().take(240)
                    val cleanGoal = ExamGoal.fromRaw(student.examGoal).name

                    if (existing != null &&
                        existing.batchTitle == batchTitle &&
                        existing.email == cleanEmail &&
                        existing.displayName == cleanName &&
                        existing.phoneNumber == cleanPhone &&
                        existing.address == cleanAddr &&
                        existing.examGoal == cleanGoal &&
                        existing.rollNumber == rollNumber &&
                        existing.completedLectures == student.completedLectures &&
                        existing.totalWatchSeconds == student.totalWatchSeconds &&
                        existing.testsAttempted == student.testsAttempted &&
                        existing.latestTestTitle == student.latestTestTitle &&
                        existing.latestTestScore == student.latestTestScore &&
                        existing.totalCorrectAnswers == student.totalCorrectAnswers &&
                        existing.totalQuestionsAttempted == student.totalQuestionsAttempted &&
                        existing.totalStudyNotes == student.totalStudyNotes &&
                        existing.batchManagerEmail == bmEmail &&
                        existing.authorizedViewerEmails == desiredViewers
                    ) {
                        continue
                    }

                    val mutableFields = mapOf<String, Any>(
                        "batchTitle" to batchTitle,
                        "email" to cleanEmail,
                        "displayName" to cleanName,
                        "phoneNumber" to cleanPhone,
                        "address" to cleanAddr,
                        "examGoal" to cleanGoal,
                        "rollNumber" to rollNumber,
                        "completedLectures" to student.completedLectures.coerceIn(0, 10000),
                        "totalWatchSeconds" to student.totalWatchSeconds.coerceIn(0L, 10_000_000L),
                        "testsAttempted" to student.testsAttempted.coerceIn(0, 10000),
                        "latestTestTitle" to student.latestTestTitle.trim().take(120),
                        "latestTestScore" to student.latestTestScore.trim().take(60),
                        "totalCorrectAnswers" to student.totalCorrectAnswers.coerceIn(0, 1_000_000),
                        "totalQuestionsAttempted" to student.totalQuestionsAttempted.coerceIn(0, 1_000_000),
                        "totalStudyNotes" to student.totalStudyNotes.coerceIn(0, 10000),
                        "batchManagerEmail" to bmEmail,
                        "authorizedViewerEmails" to desiredViewers,
                        "updatedByUid" to adminUid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    if (snap.exists()) {
                        docRef.update(mutableFields).awaitDirectoryTask()
                    } else {
                        val createFields = mutableFields.toMutableMap().apply {
                            put("batchId", batchId)
                            put("studentUid", studentUid)
                            put("createdAt", FieldValue.serverTimestamp())
                        }
                        docRef.set(createFields).awaitDirectoryTask()
                    }
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "batchStudentRecords")
            Result.failure(e)
        }
    }

    fun observeAllStudentRecordsForAdmin(): Flow<List<StudentCloudRecord>> = flow {
        val user = auth.currentUser
            ?: throw IllegalStateException("Master Admin sign-in required.")
        check(isMasterAdminEmail(user.email, user.isEmailVerified)) {
            "Only verified Master Admin ($MASTER_ADMIN_EMAIL) can view all student records."
        }
        db.collection("studentRecords")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    StudentCloudRecord::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedByDescending { it.updatedAt?.seconds ?: 0L }
            }
            .collect { emit(it) }
    }

    fun observeStudentRecordsForStaff(staffEmail: String): Flow<List<StudentCloudRecord>> = flow {
        val user = auth.currentUser
            ?: throw IllegalStateException("Staff sign-in required.")
        val cleanEmail = staffEmail.trim().lowercase()
        require(cleanEmail.isNotEmpty() && user.isEmailVerified) {
            "Verified Google email required to read student records."
        }
        db.collection("staffStudentRecords")
            .whereArrayContains("authorizedStaffEmails", cleanEmail)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    StudentCloudRecord::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedByDescending { it.updatedAt?.seconds ?: 0L }
            }
            .collect { emit(it) }
    }

    suspend fun syncStaffStudentRecords(
        records: List<StudentCloudRecord>,
        authorizedStaffEmails: List<String>
    ): Result<Unit> {
        val user = auth.currentUser
            ?: return Result.failure(IllegalStateException("Admin sign-in required."))
        if (!isMasterAdminEmail(user.email, user.isEmailVerified)) {
            return Result.failure(IllegalStateException("Master Admin access required."))
        }
        val adminUid = user.uid
        val cleanStaffEmails = authorizedStaffEmails
            .map { it.trim().lowercase() }
            .filter {
                it.isNotEmpty() &&
                    it.length <= 160 &&
                    !it.endsWith("@kolistefre.edu", ignoreCase = true)
            }
            .distinct()
            .take(25)

        var lastPath = "staffStudentRecords"
        return try {
            for (record in records) {
                val studentUid = record.userId.ifBlank { record.id }
                if (!isValidDocId(studentUid)) continue

                val isGlobalDeleted = runCatching {
                    db.collection("deletedStudentAccounts").document("ALL__${studentUid}").get().awaitDirectoryTask().exists()
                }.getOrDefault(false)
                if (isGlobalDeleted) continue
                val docRef = db.collection("staffStudentRecords").document(studentUid)
                lastPath = docRef.path
                val existingSnap = docRef.get().awaitDirectoryTask()
                val existingObj = if (existingSnap.exists()) {
                    existingSnap.toObject(
                        StudentCloudRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                } else {
                    null
                }

                val cleanBatches = record.enrolledBatches
                    .map { it.trim().take(120) }
                    .filter { it.isNotEmpty() }
                    .take(10)
                val cleanBatchIds = record.enrolledBatchIds
                    .map { it.trim().take(64) }
                    .filter { it.isNotEmpty() }
                    .take(10)
                val cleanRolls = record.batchRollNumbers
                    .map { it.trim().take(180) }
                    .filter { it.isNotEmpty() }
                    .take(10)
                val cleanGoal = ExamGoal.fromRaw(record.examGoal).name

                val unchanged = existingObj != null &&
                    existingObj.email == record.email.trim().lowercase().take(160) &&
                    existingObj.displayName == record.displayName.trim().ifBlank { "Champion" }.take(80) &&
                    existingObj.phoneNumber == record.phoneNumber.trim().take(24) &&
                    existingObj.address == record.address.trim().take(240) &&
                    existingObj.examGoal == cleanGoal &&
                    existingObj.enrolledBatches == cleanBatches &&
                    existingObj.enrolledBatchIds == cleanBatchIds &&
                    existingObj.batchRollNumbers == cleanRolls &&
                    existingObj.enrolledBatchCount == record.enrolledBatchCount.coerceIn(0, 20) &&
                    existingObj.completedLectures == record.completedLectures.coerceIn(0, 10000) &&
                    existingObj.totalWatchSeconds == record.totalWatchSeconds.coerceIn(0L, 10_000_000L) &&
                    existingObj.testsAttempted == record.testsAttempted.coerceIn(0, 10000) &&
                    existingObj.latestTestTitle == record.latestTestTitle.trim().take(120) &&
                    existingObj.latestTestScore == record.latestTestScore.trim().take(60) &&
                    existingObj.totalCorrectAnswers == record.totalCorrectAnswers.coerceIn(0, 1_000_000) &&
                    existingObj.totalQuestionsAttempted == record.totalQuestionsAttempted.coerceIn(0, 1_000_000) &&
                    existingObj.totalStudyNotes == record.totalStudyNotes.coerceIn(0, 10000) &&
                    existingObj.authorizedStaffEmails == cleanStaffEmails &&
                    existingObj.syncedByUid == adminUid

                if (unchanged) continue

                val mutableFields = mapOf<String, Any>(
                    "email" to record.email.trim().lowercase().take(160),
                    "displayName" to record.displayName.trim().ifBlank { "Champion" }.take(80),
                    "phoneNumber" to record.phoneNumber.trim().take(24),
                    "address" to record.address.trim().take(240),
                    "examGoal" to cleanGoal,
                    "enrolledBatches" to cleanBatches,
                    "enrolledBatchIds" to cleanBatchIds,
                    "batchRollNumbers" to cleanRolls,
                    "enrolledBatchCount" to record.enrolledBatchCount.coerceIn(0, 20),
                    "completedLectures" to record.completedLectures.coerceIn(0, 10000),
                    "totalWatchSeconds" to record.totalWatchSeconds.coerceIn(0L, 10_000_000L),
                    "testsAttempted" to record.testsAttempted.coerceIn(0, 10000),
                    "latestTestTitle" to record.latestTestTitle.trim().take(120),
                    "latestTestScore" to record.latestTestScore.trim().take(60),
                    "totalCorrectAnswers" to record.totalCorrectAnswers.coerceIn(0, 1_000_000),
                    "totalQuestionsAttempted" to record.totalQuestionsAttempted.coerceIn(0, 1_000_000),
                    "totalStudyNotes" to record.totalStudyNotes.coerceIn(0, 10000),
                    "authorizedStaffEmails" to cleanStaffEmails,
                    "syncedByUid" to adminUid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )

                if (existingSnap.exists()) {
                    docRef.update(mutableFields).awaitDirectoryTask()
                } else {
                    val createFields = mutableFields.toMutableMap().apply {
                        put("userId", studentUid)
                        put("createdAt", FieldValue.serverTimestamp())
                    }
                    docRef.set(createFields).awaitDirectoryTask()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, lastPath)
            Result.failure(e)
        }
    }

    suspend fun deleteMyCloudStudentData(): Result<Unit> {
        val user = auth.currentUser ?: return Result.success(Unit)
        val uid = user.uid
        if (!isValidDocId(uid)) return Result.success(Unit)
        return try {
            val batchRecordsSnap = db.collection("batchStudentRecords")
                .whereEqualTo("studentUid", uid)
                .get()
                .awaitDirectoryTask()
            for (doc in batchRecordsSnap.documents) {
                doc.reference.delete().awaitDirectoryTask()
            }

            val subcollections = listOf("enrollments", "lectureProgress", "quizAttempts", "studyNotes")
            for (sub in subcollections) {
                val subSnap = db.collection("users").document(uid).collection(sub)
                    .get()
                    .awaitDirectoryTask()
                for (doc in subSnap.documents) {
                    doc.reference.delete().awaitDirectoryTask()
                }
            }
            runCatching { db.collection("users").document(uid).delete().awaitDirectoryTask() }
            runCatching { db.collection("studentRecords").document(uid).delete().awaitDirectoryTask() }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "studentRecords/$uid")
            Result.failure(e)
        }
    }

    suspend fun adminDeleteFullStudentId(
        studentUid: String,
        studentName: String,
        studentEmail: String,
        reason: String
    ): Result<String> {
        val user = auth.currentUser ?: return Result.failure(IllegalStateException("Sign in required"))
        if (!isMasterAdminEmail(user.email, user.isEmailVerified)) {
            return Result.failure(IllegalStateException("Only Master Admin can permanently delete a Student ID globally."))
        }
        val cleanUid = studentUid.trim().take(128)
        if (!isValidDocId(cleanUid)) {
            return Result.failure(IllegalArgumentException("Invalid student ID"))
        }
        if (cleanUid == user.uid || isMasterAdminEmail(studentEmail, true)) {
            return Result.failure(IllegalStateException("Master Admin's own account can never be deleted."))
        }
        val cleanName = studentName.trim().ifBlank { "Student" }.take(80)
        val cleanEmail = studentEmail.trim().lowercase().take(160)
        val cleanReason = reason.trim().ifBlank { "Deleted by Master Admin" }.take(240)
        val adminEmailLower = user.email?.trim()?.lowercase().orEmpty()
        val tombstoneId = "ALL__$cleanUid"

        return try {
            val batchRecsSnap = db.collection("batchStudentRecords")
                .whereEqualTo("studentUid", cleanUid)
                .get()
                .awaitDirectoryTask()
            for (doc in batchRecsSnap.documents) {
                runCatching { doc.reference.delete().awaitDirectoryTask() }
            }

            val restrSnap = db.collection("batchStudentRestrictions")
                .whereEqualTo("studentUid", cleanUid)
                .get()
                .awaitDirectoryTask()
            for (doc in restrSnap.documents) {
                runCatching { doc.reference.delete().awaitDirectoryTask() }
            }

            val votesSnap = db.collection("livePollVotes")
                .whereEqualTo("voterUid", cleanUid)
                .get()
                .awaitDirectoryTask()
            for (doc in votesSnap.documents) {
                runCatching { doc.reference.delete().awaitDirectoryTask() }
            }

            val ticketsSnap = db.collection("supportTickets")
                .whereEqualTo("studentUid", cleanUid)
                .get()
                .awaitDirectoryTask()
            for (doc in ticketsSnap.documents) {
                runCatching { doc.reference.delete().awaitDirectoryTask() }
            }

            val staffTicketsSnap = db.collection("staffSupportTickets")
                .whereEqualTo("studentUid", cleanUid)
                .get()
                .awaitDirectoryTask()
            for (doc in staffTicketsSnap.documents) {
                runCatching { doc.reference.delete().awaitDirectoryTask() }
            }

            val subcollections = listOf("enrollments", "lectureProgress", "quizAttempts", "studyNotes")
            for (sub in subcollections) {
                val subSnap = db.collection("users").document(cleanUid).collection(sub)
                    .get()
                    .awaitDirectoryTask()
                for (doc in subSnap.documents) {
                    runCatching { doc.reference.delete().awaitDirectoryTask() }
                }
            }
            runCatching { db.collection("users").document(cleanUid).delete().awaitDirectoryTask() }
            runCatching { db.collection("staffStudentRecords").document(cleanUid).delete().awaitDirectoryTask() }
            db.collection("studentRecords").document(cleanUid).delete().awaitDirectoryTask()

            val tombstoneRef = db.collection("deletedStudentAccounts").document(tombstoneId)
            val existingTombstone = tombstoneRef.get().awaitDirectoryTask()
            if (existingTombstone.exists()) {
                tombstoneRef.update(
                    mapOf(
                        "studentName" to cleanName,
                        "studentEmail" to cleanEmail,
                        "batchTitle" to "",
                        "deletedByRole" to "Master Admin",
                        "deletedByEmail" to adminEmailLower,
                        "reason" to cleanReason,
                        "updatedByUid" to user.uid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).awaitDirectoryTask()
            } else {
                tombstoneRef.set(
                    mapOf(
                        "scope" to "GLOBAL",
                        "studentUid" to cleanUid,
                        "studentName" to cleanName,
                        "studentEmail" to cleanEmail,
                        "batchId" to "",
                        "batchTitle" to "",
                        "deletedByRole" to "Master Admin",
                        "deletedByEmail" to adminEmailLower,
                        "reason" to cleanReason,
                        "updatedByUid" to user.uid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).awaitDirectoryTask()
            }

            Result.success("$cleanName's Student ID & cloud data deleted permanently.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "studentRecords/$cleanUid")
            Result.failure(e)
        }
    }

    suspend fun deleteStudentFromBatch(
        batchId: String,
        batchTitle: String,
        studentUid: String,
        studentName: String,
        studentEmail: String,
        deletedByRole: String,
        reason: String,
        actorName: String = ""
    ): Result<String> {
        val user = auth.currentUser ?: return Result.failure(IllegalStateException("Sign in required"))
        val actorEmail = user.email?.trim()?.lowercase().orEmpty()
        if (actorEmail.isBlank() || !user.isEmailVerified) {
            return Result.failure(IllegalStateException("Verified account required"))
        }
        val cleanBatchId = batchId.trim().take(64)
        val cleanUid = studentUid.trim().take(128)
        if (!isValidDocId(cleanBatchId) || !isValidDocId(cleanUid)) {
            return Result.failure(IllegalArgumentException("Invalid batch or student ID"))
        }
        if (cleanUid == user.uid) {
            return Result.failure(IllegalStateException("You cannot delete your own ID."))
        }
        val compositeId = "${cleanBatchId}__${cleanUid}"
        if (!isValidDocId(compositeId)) {
            return Result.failure(IllegalArgumentException("Composite ID too long"))
        }
        val cleanName = studentName.trim().ifBlank { "Student" }.take(80)
        val cleanEmail = studentEmail.trim().lowercase().take(160)
        val cleanBatchTitle = batchTitle.trim().ifBlank { cleanBatchId }.take(120)
        val normalizedRole = if (deletedByRole == "Master Admin" && isMasterAdminEmail(user.email, user.isEmailVerified)) {
            "Master Admin"
        } else {
            "Batch Manager"
        }
        val cleanReason = reason.trim().ifBlank { "Student ID removed from $cleanBatchTitle by $normalizedRole" }.take(240)

        return try {
            val tombstoneRef = db.collection("deletedStudentAccounts").document(compositeId)
            val existingTombstone = tombstoneRef.get().awaitDirectoryTask()
            if (existingTombstone.exists()) {
                tombstoneRef.update(
                    mapOf(
                        "studentName" to cleanName,
                        "studentEmail" to cleanEmail,
                        "batchTitle" to cleanBatchTitle,
                        "deletedByRole" to normalizedRole,
                        "deletedByEmail" to actorEmail,
                        "reason" to cleanReason,
                        "updatedByUid" to user.uid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).awaitDirectoryTask()
            } else {
                tombstoneRef.set(
                    mapOf(
                        "scope" to "BATCH",
                        "studentUid" to cleanUid,
                        "studentName" to cleanName,
                        "studentEmail" to cleanEmail,
                        "batchId" to cleanBatchId,
                        "batchTitle" to cleanBatchTitle,
                        "deletedByRole" to normalizedRole,
                        "deletedByEmail" to actorEmail,
                        "reason" to cleanReason,
                        "updatedByUid" to user.uid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).awaitDirectoryTask()
            }

            runCatching {
                db.collection("batchStudentRecords").document(compositeId).delete().awaitDirectoryTask()
            }
            runCatching {
                db.collection("batchStudentRestrictions").document(compositeId).delete().awaitDirectoryTask()
            }
            runCatching {
                db.collection("users").document(cleanUid)
                    .collection("enrollments").document(cleanBatchId)
                    .delete().awaitDirectoryTask()
            }
            runCatching {
                val logId = "act_${java.util.UUID.randomUUID().toString().replace("-", "").take(16)}"
                db.collection("managerActivityLogs").document(logId).set(
                    mapOf(
                        "actionType" to "DELETE_STUDENT",
                        "actorRole" to normalizedRole,
                        "actorEmail" to actorEmail,
                        "actorName" to actorName.trim().ifBlank { normalizedRole }.take(80),
                        "actorUid" to user.uid,
                        "batchId" to cleanBatchId,
                        "batchTitle" to cleanBatchTitle,
                        "studentUid" to cleanUid,
                        "studentName" to cleanName,
                        "studentEmail" to cleanEmail,
                        "reason" to cleanReason,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).awaitDirectoryTask()
            }

            Result.success("$cleanName's ID deleted from $cleanBatchTitle.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "batchStudentRecords/$compositeId")
            Result.failure(e)
        }
    }

    suspend fun stripViewerEmailFromBatchRecords(emailLower: String): Result<Unit> {
        val user = auth.currentUser ?: return Result.success(Unit)
        if (!isMasterAdminEmail(user.email, user.isEmailVerified)) return Result.success(Unit)
        val cleanEmail = emailLower.trim().lowercase()
        if (!isValidAuthorizedEmail(cleanEmail)) return Result.success(Unit)
        return try {
            val snap = db.collection("batchStudentRecords")
                .whereArrayContains("authorizedViewerEmails", cleanEmail)
                .get()
                .awaitDirectoryTask()
            for (doc in snap.documents) {
                val current = doc.get("authorizedViewerEmails") as? List<*> ?: continue
                val updated = current.filterIsInstance<String>()
                    .map { it.trim().lowercase() }
                    .filter { it != cleanEmail && it.isNotBlank() }
                    .distinct()
                doc.reference.update(
                    mapOf(
                        "authorizedViewerEmails" to updated,
                        "updatedByUid" to user.uid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).awaitDirectoryTask()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "batchStudentRecords")
            Result.failure(e)
        }
    }
}
