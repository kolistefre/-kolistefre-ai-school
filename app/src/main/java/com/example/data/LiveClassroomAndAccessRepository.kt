package com.example.data

import android.content.Context
import androidx.annotation.Keep
import com.example.R
import com.example.model.LiveChatMessageEntity
import com.example.model.LiveSessionEntity
import com.example.model.LiveSessionStatus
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
import java.util.UUID
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

private val SAFE_ID_CHAR_REGEX = Regex("[^a-zA-Z0-9_\\-]")

@Keep
@IgnoreExtraProperties
data class CloudBatchStudentRestriction(
    @DocumentId val id: String = "",
    val batchId: String = "",
    val batchTitle: String = "",
    val studentUid: String = "",
    val studentName: String = "",
    val studentEmail: String = "",
    val rollNumber: String = "",
    val batchManagerEmail: String = "",
    val adminApprovedRemoval: Boolean = false,
    val adminDirectiveNote: String = "",
    val blocked: Boolean = false,
    val blockedByRole: String = "",
    val blockedByEmail: String = "",
    val updatedByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudLiveSession(
    @DocumentId val id: String = "",
    val batchId: String = "",
    val batchTitle: String = "",
    val teacherId: String = "",
    val teacherName: String = "",
    val teacherEmail: String = "",
    val title: String = "",
    val subject: String = "",
    val boardNote: String = "",
    val boardFormula: String = "",
    val status: String = LiveSessionStatus.LIVE.name,
    val recordingEnabled: Boolean = true,
    val recordingPublished: Boolean = false,
    val startedAtMillis: Long = 0L,
    val endedAtMillis: Long = 0L,
    val videoUrl: String = "",
    val updatedByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toEntity(): LiveSessionEntity = LiveSessionEntity(
        id = id,
        batchId = batchId,
        batchTitle = batchTitle,
        title = title,
        subject = subject,
        teacherId = teacherId,
        teacherName = teacherName,
        boardNote = boardNote,
        boardFormula = boardFormula,
        isDemoFree = false,
        recordingEnabled = recordingEnabled,
        recordingPublished = recordingPublished,
        recordedLectureId = if (recordingPublished) "rec_$id" else "",
        status = status,
        startedAtMillis = startedAtMillis,
        endedAtMillis = endedAtMillis,
        videoUrl = videoUrl
    )
}

@Keep
@IgnoreExtraProperties
data class CloudLiveChatMessage(
    @DocumentId val id: String = "",
    val sessionId: String = "",
    val batchId: String = "",
    val senderUid: String = "",
    val senderName: String = "",
    val senderRole: String = "STUDENT",
    val message: String = "",
    val doubt: Boolean = false,
    val createdAtMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toEntity(): LiveChatMessageEntity = LiveChatMessageEntity(
        id = id,
        sessionId = sessionId,
        senderName = senderName,
        senderRole = senderRole,
        message = message,
        isDoubt = doubt,
        createdAtMillis = createdAtMillis
    )
}

@Keep
@IgnoreExtraProperties
data class CloudLivePoll(
    @DocumentId val id: String = "",
    val sessionId: String = "",
    val batchId: String = "",
    val batchTitle: String = "",
    val question: String = "",
    val options: List<String> = emptyList(),
    val correctOptionIndex: Int = -1,
    val active: Boolean = true,
    val createdByUid: String = "",
    val createdByEmail: String = "",
    val createdByName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudLivePollVote(
    @DocumentId val id: String = "",
    val pollId: String = "",
    val sessionId: String = "",
    val batchId: String = "",
    val voterUid: String = "",
    val voterName: String = "",
    val selectedOptionIndex: Int = 0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudLiveClassNote(
    @DocumentId val id: String = "",
    val sessionId: String = "",
    val batchId: String = "",
    val batchTitle: String = "",
    val sessionTitle: String = "",
    val subject: String = "",
    val noteTitle: String = "",
    val noteContent: String = "",
    val keyTakeaways: String = "",
    val teacherId: String = "",
    val teacherName: String = "",
    val teacherEmail: String = "",
    val createdByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudDeletedStudentAccount(
    @DocumentId val id: String = "",
    val scope: String = "BATCH",
    val studentUid: String = "",
    val studentName: String = "",
    val studentEmail: String = "",
    val batchId: String = "",
    val batchTitle: String = "",
    val deletedByRole: String = "",
    val deletedByEmail: String = "",
    val reason: String = "",
    val updatedByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudManagerActivityLog(
    @DocumentId val id: String = "",
    val actionType: String = "",
    val actorRole: String = "",
    val actorEmail: String = "",
    val actorName: String = "",
    val actorUid: String = "",
    val batchId: String = "",
    val batchTitle: String = "",
    val studentUid: String = "",
    val studentName: String = "",
    val studentEmail: String = "",
    val reason: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

private suspend fun <T> Task<T>.awaitLiveTask(): T =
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

class LiveClassroomAndAccessRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun cleanDocId(raw: String, maxLen: Int = 64): String =
        raw.trim().replace(SAFE_ID_CHAR_REGEX, "_").take(maxLen)

    fun restrictionDocId(batchId: String, studentUid: String): String =
        "${cleanDocId(batchId, 60)}__${cleanDocId(studentUid, 60)}"

    // -------------------- Batch Student Restrictions (Admin Approval -> BM Remove/Block -> Admin/BM Unblock) --------------------

    fun observeMyRestrictions(): Flow<List<CloudBatchStudentRestriction>> {
        val uid = auth.currentUser?.uid.orEmpty()
        if (uid.isBlank()) return flow { emit(emptyList()) }
        return db.collection("batchStudentRestrictions")
            .whereEqualTo("studentUid", uid)
            .snapshots()
            .map { snapshot ->
                snapshot.documents.mapNotNull { doc ->
                    doc.toObject(
                        CloudBatchStudentRestriction::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }.sortedByDescending { it.updatedAt?.seconds ?: 0L }
            }
    }

    fun observeAllRestrictionsForAdmin(): Flow<List<CloudBatchStudentRestriction>> {
        val user = auth.currentUser ?: return flow { emit(emptyList()) }
        if (!isMasterAdminEmail(user.email, user.isEmailVerified)) return flow { emit(emptyList()) }
        return db.collection("batchStudentRestrictions")
            .snapshots()
            .map { snapshot ->
                snapshot.documents.mapNotNull { doc ->
                    doc.toObject(
                        CloudBatchStudentRestriction::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }.sortedByDescending { it.updatedAt?.seconds ?: 0L }
            }
    }

    fun observeRestrictionsForBatchManager(managerEmail: String): Flow<List<CloudBatchStudentRestriction>> {
        val cleanEmail = managerEmail.trim().lowercase()
        val user = auth.currentUser ?: return flow { emit(emptyList()) }
        if (cleanEmail.isBlank() || !user.isEmailVerified) return flow { emit(emptyList()) }
        return db.collection("batchStudentRestrictions")
            .whereEqualTo("batchManagerEmail", cleanEmail)
            .snapshots()
            .map { snapshot ->
                snapshot.documents.mapNotNull { doc ->
                    doc.toObject(
                        CloudBatchStudentRestriction::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }.sortedByDescending { it.updatedAt?.seconds ?: 0L }
            }
    }

    suspend fun adminSetRemovalDirective(
        batchId: String,
        batchTitle: String,
        studentUid: String,
        studentName: String,
        studentEmail: String,
        rollNumber: String,
        batchManagerEmail: String,
        approveRemoval: Boolean,
        directiveNote: String,
        blockNow: Boolean? = null
    ): Result<String> {
        val user = auth.currentUser ?: return Result.failure(IllegalStateException("Sign in required"))
        if (!isMasterAdminEmail(user.email, user.isEmailVerified)) {
            return Result.failure(IllegalStateException("Only Master Admin can authorize or block directly here."))
        }
        val cleanBatchId = cleanDocId(batchId, 64)
        val cleanStudentUid = studentUid.trim().take(128)
        val cleanBmEmail = batchManagerEmail.trim().lowercase().take(160)
        val cleanNote = directiveNote.trim().take(240)
        if (cleanBatchId.isBlank() || cleanStudentUid.isBlank()) {
            return Result.failure(IllegalArgumentException("Invalid batch or student ID"))
        }
        val docId = restrictionDocId(cleanBatchId, cleanStudentUid)
        val docRef = db.collection("batchStudentRestrictions").document(docId)
        val adminEmailLower = user.email?.trim()?.lowercase().orEmpty()
        return try {
            val snap = docRef.get().awaitLiveTask()
            val existing = snap.toObject(
                CloudBatchStudentRestriction::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            )
            val nextBlocked = blockNow ?: (existing?.blocked ?: false)
            val nextRole = when {
                nextBlocked -> "Master Admin"
                blockNow == false -> "Master Admin"
                else -> existing?.blockedByRole.orEmpty()
            }
            val nextByEmail = when {
                nextBlocked -> adminEmailLower
                blockNow == false -> adminEmailLower
                else -> existing?.blockedByEmail.orEmpty()
            }
            if (snap.exists()) {
                docRef.update(
                    mapOf(
                        "batchTitle" to batchTitle.trim().ifBlank { cleanBatchId }.take(120),
                        "studentName" to studentName.trim().ifBlank { "Student" }.take(80),
                        "studentEmail" to studentEmail.trim().lowercase().take(160),
                        "rollNumber" to rollNumber.trim().take(32),
                        "batchManagerEmail" to cleanBmEmail,
                        "adminApprovedRemoval" to approveRemoval,
                        "adminDirectiveNote" to cleanNote,
                        "blocked" to nextBlocked,
                        "blockedByRole" to nextRole,
                        "blockedByEmail" to nextByEmail,
                        "updatedByUid" to user.uid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).awaitLiveTask()
            } else {
                docRef.set(
                    mapOf(
                        "batchId" to cleanBatchId,
                        "batchTitle" to batchTitle.trim().ifBlank { cleanBatchId }.take(120),
                        "studentUid" to cleanStudentUid,
                        "studentName" to studentName.trim().ifBlank { "Student" }.take(80),
                        "studentEmail" to studentEmail.trim().lowercase().take(160),
                        "rollNumber" to rollNumber.trim().take(32),
                        "batchManagerEmail" to cleanBmEmail,
                        "adminApprovedRemoval" to approveRemoval,
                        "adminDirectiveNote" to cleanNote,
                        "blocked" to nextBlocked,
                        "blockedByRole" to nextRole,
                        "blockedByEmail" to nextByEmail,
                        "updatedByUid" to user.uid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).awaitLiveTask()
            }
            val label = when {
                blockNow == true -> "$studentName removed & blocked from $batchTitle (Live classes locked)."
                blockNow == false -> "$studentName unblocked & restored in $batchTitle!"
                approveRemoval -> "Authorized Batch Manager to remove $studentName from $batchTitle."
                else -> "Cancelled Batch Manager removal authorization for $studentName."
            }
            if (blockNow != null) {
                logManagerActivity(
                    actionType = if (blockNow) "BLOCK_STUDENT" else "UNBLOCK_STUDENT",
                    actorRole = "Master Admin",
                    actorName = "Master Admin",
                    batchId = cleanBatchId,
                    batchTitle = batchTitle.trim().ifBlank { cleanBatchId },
                    studentUid = cleanStudentUid,
                    studentName = studentName,
                    studentEmail = studentEmail,
                    reason = cleanNote
                )
            }
            Result.success(label)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "batchStudentRestrictions/$docId")
            Result.failure(e)
        }
    }

    suspend fun batchManagerSetBlockState(
        batchId: String,
        studentUid: String,
        studentName: String,
        block: Boolean,
        actorName: String = "",
        reason: String = ""
    ): Result<String> {
        val user = auth.currentUser ?: return Result.failure(IllegalStateException("Sign in required"))
        val managerEmail = user.email?.trim()?.lowercase().orEmpty()
        if (managerEmail.isBlank() || !user.isEmailVerified) {
            return Result.failure(IllegalStateException("Verified Batch Manager account required"))
        }
        val docId = restrictionDocId(batchId, studentUid)
        val docRef = db.collection("batchStudentRestrictions").document(docId)
        return try {
            val snap = docRef.get().awaitLiveTask()
            if (!snap.exists()) {
                return Result.failure(
                    IllegalStateException("Master Admin approval is required before Batch Manager can remove this student.")
                )
            }
            val current = snap.toObject(CloudBatchStudentRestriction::class.java)
            if (block && current?.adminApprovedRemoval != true) {
                return Result.failure(
                    IllegalStateException("Ask Master Admin to authorize removal of $studentName first.")
                )
            }
            docRef.update(
                mapOf(
                    "blocked" to block,
                    "blockedByRole" to "Batch Manager",
                    "blockedByEmail" to managerEmail,
                    "updatedByUid" to user.uid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).awaitLiveTask()
            if (block) {
                // Also clean the batchStudentRecords entry if permissible so BM directory reflects removal
                runCatching {
                    db.collection("batchStudentRecords").document(docId).delete().awaitLiveTask()
                }
            }
            logManagerActivity(
                actionType = if (block) "BLOCK_STUDENT" else "UNBLOCK_STUDENT",
                actorRole = "Batch Manager",
                actorName = actorName.trim().ifBlank { user.displayName ?: "Batch Manager" },
                batchId = current?.batchId?.ifBlank { batchId } ?: batchId,
                batchTitle = current?.batchTitle?.ifBlank { batchId } ?: batchId,
                studentUid = studentUid,
                studentName = studentName.ifBlank { current?.studentName.orEmpty() },
                studentEmail = current?.studentEmail.orEmpty(),
                reason = reason.ifBlank { current?.adminDirectiveNote.orEmpty() }
            )
            val msg = if (block) {
                "$studentName removed & blocked from batch (Live classes locked)."
            } else {
                "$studentName unblocked & restored to batch!"
            }
            Result.success(msg)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "batchStudentRestrictions/$docId")
            Result.failure(e)
        }
    }

    // -------------------- Cloud Live Sessions & Chat --------------------

    fun observeCloudLiveSessions(): Flow<List<CloudLiveSession>> {
        if (auth.currentUser == null) return flow { emit(emptyList()) }
        return db.collection("liveSessions")
            .snapshots()
            .map { snapshot ->
                snapshot.documents.mapNotNull { doc ->
                    doc.toObject(
                        CloudLiveSession::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }.sortedByDescending { it.startedAtMillis }
            }
    }

    suspend fun upsertCloudLiveSession(session: LiveSessionEntity, isNew: Boolean): Result<Unit> {
        val user = auth.currentUser ?: return Result.failure(IllegalStateException("Sign in required"))
        val cleanId = cleanDocId(session.id, 128)
        val docRef = db.collection("liveSessions").document(cleanId)
        val cloudVideoUrl = session.videoUrl.trim()
            .takeIf { it.startsWith("https://", ignoreCase = true) }
            .orEmpty()
            .take(1000)
        return try {
            if (isNew) {
                val payload = mutableMapOf<String, Any>(
                    "batchId" to session.batchId.take(64),
                    "batchTitle" to session.batchTitle.take(120),
                    "teacherId" to session.teacherId.take(128),
                    "teacherName" to session.teacherName.take(80),
                    "teacherEmail" to user.email?.trim()?.lowercase().orEmpty().take(160),
                    "title" to session.title.take(140),
                    "subject" to session.subject.take(60),
                    "boardNote" to session.boardNote.take(1500),
                    "boardFormula" to session.boardFormula.take(300),
                    "status" to session.status,
                    "recordingEnabled" to session.recordingEnabled,
                    "recordingPublished" to session.recordingPublished,
                    "startedAtMillis" to session.startedAtMillis,
                    "endedAtMillis" to session.endedAtMillis,
                    "updatedByUid" to user.uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (cloudVideoUrl.isNotEmpty()) {
                    payload["videoUrl"] = cloudVideoUrl
                }
                docRef.set(payload).awaitLiveTask()
            } else {
                val snap = docRef.get().awaitLiveTask()
                if (snap.exists()) {
                    val updatePayload = mutableMapOf<String, Any>(
                        "boardNote" to session.boardNote.take(1500),
                        "boardFormula" to session.boardFormula.take(300),
                        "status" to session.status,
                        "recordingEnabled" to session.recordingEnabled,
                        "recordingPublished" to session.recordingPublished,
                        "endedAtMillis" to session.endedAtMillis,
                        "videoUrl" to cloudVideoUrl,
                        "updatedByUid" to user.uid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    docRef.update(updatePayload).awaitLiveTask()
                } else {
                    upsertCloudLiveSession(session, isNew = true)
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "liveSessions/$cleanId")
            Result.failure(e)
        }
    }

    fun observeCloudLiveChatMessages(): Flow<List<CloudLiveChatMessage>> {
        if (auth.currentUser == null) return flow { emit(emptyList()) }
        return db.collection("liveChatMessages")
            .snapshots()
            .map { snapshot ->
                snapshot.documents.mapNotNull { doc ->
                    doc.toObject(
                        CloudLiveChatMessage::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }.sortedBy { it.createdAtMillis }
            }
    }

    suspend fun sendCloudLiveChatMessage(
        messageId: String,
        sessionId: String,
        batchId: String,
        senderName: String,
        senderRole: String,
        message: String,
        doubt: Boolean,
        createdAtMillis: Long
    ): Result<Unit> {
        val user = auth.currentUser ?: return Result.failure(IllegalStateException("Sign in required"))
        val cleanId = cleanDocId(messageId, 128)
        val cleanText = message.trim().take(800)
        if (cleanText.isEmpty()) return Result.success(Unit)
        return try {
            db.collection("liveChatMessages").document(cleanId).set(
                mapOf(
                    "sessionId" to cleanDocId(sessionId, 128),
                    "batchId" to batchId.trim().take(64),
                    "senderUid" to user.uid,
                    "senderName" to senderName.trim().ifBlank { "Student" }.take(80),
                    "senderRole" to if (senderRole.equals("TEACHER", ignoreCase = true)) "TEACHER" else "STUDENT",
                    "message" to cleanText,
                    "doubt" to doubt,
                    "createdAtMillis" to createdAtMillis,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).awaitLiveTask()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "liveChatMessages/$cleanId")
            Result.failure(e)
        }
    }

    // -------------------- Teacher-Only Live Polls & Student Poll Votes --------------------

    fun observePollsForSession(sessionId: String): Flow<List<CloudLivePoll>> {
        val cleanSessionId = cleanDocId(sessionId, 128)
        if (auth.currentUser == null || cleanSessionId.isBlank()) return flow { emit(emptyList()) }
        return db.collection("livePolls")
            .whereEqualTo("sessionId", cleanSessionId)
            .snapshots()
            .map { snapshot ->
                snapshot.documents.mapNotNull { doc ->
                    doc.toObject(
                        CloudLivePoll::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }.sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
    }

    fun observeVotesForSession(sessionId: String): Flow<List<CloudLivePollVote>> {
        val cleanSessionId = cleanDocId(sessionId, 128)
        if (auth.currentUser == null || cleanSessionId.isBlank()) return flow { emit(emptyList()) }
        return db.collection("livePollVotes")
            .whereEqualTo("sessionId", cleanSessionId)
            .snapshots()
            .map { snapshot ->
                snapshot.documents.mapNotNull { doc ->
                    doc.toObject(
                        CloudLivePollVote::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
            }
    }

    suspend fun createTeacherLivePoll(
        session: LiveSessionEntity,
        question: String,
        options: List<String>,
        correctOptionIndex: Int,
        teacherDisplayName: String
    ): Result<String> {
        val user = auth.currentUser ?: return Result.failure(IllegalStateException("Sign in required"))
        val cleanQuestion = question.trim().take(240)
        val cleanOptions = options.map { it.trim().take(100) }.filter { it.isNotEmpty() }.take(4)
        if (cleanQuestion.isEmpty() || cleanOptions.size < 2) {
            return Result.failure(IllegalArgumentException("Enter a poll question and at least 2 options."))
        }
        val cleanCorrect = if (correctOptionIndex in cleanOptions.indices) correctOptionIndex else -1
        val pollId = "poll_${UUID.randomUUID().toString().replace("-", "").take(12)}"
        return try {
            db.collection("livePolls").document(pollId).set(
                mapOf(
                    "sessionId" to cleanDocId(session.id, 128),
                    "batchId" to session.batchId.trim().take(64),
                    "batchTitle" to session.batchTitle.trim().take(120),
                    "question" to cleanQuestion,
                    "options" to cleanOptions,
                    "correctOptionIndex" to cleanCorrect,
                    "active" to true,
                    "createdByUid" to user.uid,
                    "createdByEmail" to user.email?.trim()?.lowercase().orEmpty().take(160),
                    "createdByName" to teacherDisplayName.trim().ifBlank { session.teacherName }.take(80),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).awaitLiveTask()
            Result.success(pollId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "livePolls/$pollId")
            Result.failure(e)
        }
    }

    suspend fun closeTeacherLivePoll(pollId: String): Result<Unit> {
        val cleanId = cleanDocId(pollId, 128)
        if (auth.currentUser == null || cleanId.isBlank()) {
            return Result.failure(IllegalStateException("Sign in required"))
        }
        return try {
            db.collection("livePolls").document(cleanId).update(
                mapOf(
                    "active" to false,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).awaitLiveTask()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "livePolls/$cleanId")
            Result.failure(e)
        }
    }

    suspend fun castLivePollVote(
        poll: CloudLivePoll,
        optionIndex: Int,
        voterName: String
    ): Result<Unit> {
        val user = auth.currentUser ?: return Result.failure(IllegalStateException("Sign in required"))
        if (!poll.active) {
            return Result.failure(IllegalStateException("This poll is already closed."))
        }
        if (optionIndex !in poll.options.indices) {
            return Result.failure(IllegalArgumentException("Invalid option selected."))
        }
        val cleanPollId = cleanDocId(poll.id, 128)
        val voteId = "${cleanPollId}__${user.uid}"
        return try {
            db.collection("livePollVotes").document(voteId).set(
                mapOf(
                    "pollId" to cleanPollId,
                    "sessionId" to poll.sessionId,
                    "batchId" to poll.batchId,
                    "voterUid" to user.uid,
                    "voterName" to voterName.trim().ifBlank { "Student" }.take(80),
                    "selectedOptionIndex" to optionIndex,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).awaitLiveTask()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "livePollVotes/$voteId")
            Result.failure(e)
        }
    }

    // -------------------- Post-Live Class Notes (Teacher Publishes After Live Class) --------------------

    fun observeAllLiveClassNotes(): Flow<List<CloudLiveClassNote>> {
        if (auth.currentUser == null) return flow { emit(emptyList()) }
        return db.collection("liveClassNotes")
            .snapshots()
            .map { snapshot ->
                snapshot.documents.mapNotNull { doc ->
                    doc.toObject(
                        CloudLiveClassNote::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }.sortedByDescending { it.updatedAt?.seconds ?: it.createdAt?.seconds ?: 0L }
            }
    }

    suspend fun publishLiveClassNote(
        session: LiveSessionEntity,
        noteTitle: String,
        noteContent: String,
        keyTakeaways: String
    ): Result<String> {
        val user = auth.currentUser ?: return Result.failure(IllegalStateException("Sign in required"))
        val cleanTitle = noteTitle.trim().take(140)
        val cleanContent = noteContent.trim().take(4000)
        if (cleanTitle.isEmpty() || cleanContent.isEmpty()) {
            return Result.failure(IllegalArgumentException("Enter note title and class summary content."))
        }
        val noteId = "note_${UUID.randomUUID().toString().replace("-", "").take(12)}"
        return try {
            db.collection("liveClassNotes").document(noteId).set(
                mapOf(
                    "sessionId" to cleanDocId(session.id, 128),
                    "batchId" to session.batchId.trim().take(64),
                    "batchTitle" to session.batchTitle.trim().take(120),
                    "sessionTitle" to session.title.trim().take(140),
                    "subject" to session.subject.trim().take(60),
                    "noteTitle" to cleanTitle,
                    "noteContent" to cleanContent,
                    "keyTakeaways" to keyTakeaways.trim().take(1500),
                    "teacherId" to session.teacherId.ifBlank { user.uid }.take(128),
                    "teacherName" to session.teacherName.ifBlank { "Faculty" }.take(80),
                    "teacherEmail" to user.email?.trim()?.lowercase().orEmpty().take(160),
                    "createdByUid" to user.uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).awaitLiveTask()
            Result.success(noteId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "liveClassNotes/$noteId")
            Result.failure(e)
        }
    }

    suspend fun deleteLiveClassNote(noteId: String): Result<Unit> {
        val cleanId = cleanDocId(noteId, 128)
        if (auth.currentUser == null || cleanId.isBlank()) {
            return Result.failure(IllegalStateException("Sign in required"))
        }
        return try {
            db.collection("liveClassNotes").document(cleanId).delete().awaitLiveTask()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "liveClassNotes/$cleanId")
            Result.failure(e)
        }
    }

    // -------------------- Student ID Deletions (Master Admin Global & Batch Manager Scoped) --------------------

    fun observeMyStudentDeletions(): Flow<List<CloudDeletedStudentAccount>> {
        val uid = auth.currentUser?.uid.orEmpty()
        if (uid.isBlank()) return flow { emit(emptyList()) }
        return db.collection("deletedStudentAccounts")
            .whereEqualTo("studentUid", uid)
            .snapshots()
            .map { snapshot ->
                snapshot.documents.mapNotNull { doc ->
                    doc.toObject(
                        CloudDeletedStudentAccount::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }.sortedByDescending { it.updatedAt?.seconds ?: 0L }
            }
    }

    suspend fun fetchMyStudentDeletionsOnce(): Result<List<CloudDeletedStudentAccount>> {
        val uid = auth.currentUser?.uid.orEmpty()
        if (uid.isBlank()) return Result.success(emptyList())
        return try {
            val snap = db.collection("deletedStudentAccounts")
                .whereEqualTo("studentUid", uid)
                .get()
                .awaitLiveTask()
            val list = snap.documents.mapNotNull { doc ->
                doc.toObject(
                    CloudDeletedStudentAccount::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }
            Result.success(list)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "deletedStudentAccounts")
            Result.failure(e)
        }
    }

    fun observeAllStudentDeletionsForAdmin(): Flow<List<CloudDeletedStudentAccount>> {
        val user = auth.currentUser ?: return flow { emit(emptyList()) }
        if (!isMasterAdminEmail(user.email, user.isEmailVerified)) return flow { emit(emptyList()) }
        return db.collection("deletedStudentAccounts")
            .snapshots()
            .map { snapshot ->
                snapshot.documents.mapNotNull { doc ->
                    doc.toObject(
                        CloudDeletedStudentAccount::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
            }
    }

    suspend fun acknowledgeStudentDeletion(deletionId: String): Result<Unit> {
        val cleanId = cleanDocId(deletionId, 128)
        if (auth.currentUser == null || cleanId.isBlank()) return Result.success(Unit)
        return try {
            db.collection("deletedStudentAccounts").document(cleanId).delete().awaitLiveTask()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "deletedStudentAccounts/$cleanId")
            Result.failure(e)
        }
    }

    // -------------------- Manager Activity Audit Logs (Blocks, Unblocks & Deletions) --------------------

    fun observeManagerActivityLogsForAdmin(): Flow<List<CloudManagerActivityLog>> {
        val user = auth.currentUser ?: return flow { emit(emptyList()) }
        if (!isMasterAdminEmail(user.email, user.isEmailVerified)) return flow { emit(emptyList()) }
        return db.collection("managerActivityLogs")
            .snapshots()
            .map { snapshot ->
                snapshot.documents.mapNotNull { doc ->
                    doc.toObject(
                        CloudManagerActivityLog::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }.sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
    }

    suspend fun logManagerActivity(
        actionType: String,
        actorRole: String,
        actorName: String,
        batchId: String,
        batchTitle: String,
        studentUid: String,
        studentName: String,
        studentEmail: String,
        reason: String
    ) {
        val user = auth.currentUser ?: return
        val actorEmailLower = user.email?.trim()?.lowercase().orEmpty()
        if (actorEmailLower.isBlank() || !user.isEmailVerified) return
        val cleanBatchId = batchId.trim().take(64)
        val cleanStudentUid = studentUid.trim().take(128)
        if (cleanBatchId.isBlank() || cleanStudentUid.isBlank()) return
        val logId = "act_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val normalizedRole = if (actorRole == "Master Admin" && isMasterAdminEmail(user.email, user.isEmailVerified)) {
            "Master Admin"
        } else {
            "Batch Manager"
        }
        runCatching {
            db.collection("managerActivityLogs").document(logId).set(
                mapOf(
                    "actionType" to actionType,
                    "actorRole" to normalizedRole,
                    "actorEmail" to actorEmailLower,
                    "actorName" to actorName.trim().ifBlank { normalizedRole }.take(80),
                    "actorUid" to user.uid,
                    "batchId" to cleanBatchId,
                    "batchTitle" to batchTitle.trim().ifBlank { cleanBatchId }.take(120),
                    "studentUid" to cleanStudentUid,
                    "studentName" to studentName.trim().ifBlank { "Student" }.take(80),
                    "studentEmail" to studentEmail.trim().lowercase().take(160),
                    "reason" to reason.trim().take(240),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).awaitLiveTask()
        }
    }
}
