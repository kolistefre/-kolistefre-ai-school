package com.example.data

import androidx.annotation.Keep
import com.example.model.StaffRole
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
import java.security.MessageDigest
import java.util.UUID
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

enum class BatchNotificationCategory(val label: String) {
    CLASS_UPDATE("Class Update"),
    TEST_ALERT("Test Alert"),
    SCHEDULE_CHANGE("Schedule Change"),
    ANNOUNCEMENT("Important");

    companion object {
        fun fromRaw(raw: String?): BatchNotificationCategory =
            entries.firstOrNull { it.name == raw } ?: ANNOUNCEMENT
    }
}

@Keep
@IgnoreExtraProperties
data class CloudBatchTeamAssignment(
    @DocumentId val id: String = "",
    val batchId: String = "",
    val batchTitle: String = "",
    val memberId: String = "",
    val memberName: String = "",
    val memberEmail: String = "",
    val memberRole: String = StaffRole.TEACHER.name,
    val assignedSubject: String = "",
    val managerEmail: String = "",
    val updatedByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudBatchNotification(
    @DocumentId val id: String = "",
    val batchId: String = "",
    val batchTitle: String = "",
    val title: String = "",
    val message: String = "",
    val category: String = BatchNotificationCategory.ANNOUNCEMENT.name,
    val senderUid: String = "",
    val senderName: String = "",
    val senderEmail: String = "",
    val senderRole: String = "Batch Manager",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

private suspend fun <T> Task<T>.awaitBmTask(): T =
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

class BatchManagerAndNotificationRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private val validIdRegex = Regex("^[a-zA-Z0-9_\\-]+$")

    private fun emailHash(emailLower: String): String =
        MessageDigest.getInstance("SHA-256")
            .digest(emailLower.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
            .take(24)

    fun assignmentDocId(batchId: String, memberEmail: String): String {
        val cleanBatch = batchId.trim().replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(48)
        val cleanEmail = memberEmail.trim().lowercase()
        return "${cleanBatch}__${emailHash(cleanEmail)}"
    }

    suspend fun syncBatchManagerEmails(grants: List<RoleGrant>): Result<Unit> {
        val user = auth.currentUser ?: return Result.success(Unit)
        if (!isMasterAdminEmail(user.email, user.isEmailVerified)) return Result.success(Unit)
        val adminUid = user.uid

        val activeManagers = grants
            .filter { StaffRole.fromRaw(it.role).isBatchManager }
            .associateBy { it.email.trim().lowercase() }

        return try {
            val collection = db.collection("batchManagerEmails")
            val existingDocs = collection.get().awaitBmTask().documents
            val existingByEmail = existingDocs.associateBy { it.id.trim().lowercase() }

            for ((emailLower, existingDoc) in existingByEmail) {
                if (!activeManagers.containsKey(emailLower)) {
                    existingDoc.reference.delete().awaitBmTask()
                }
            }

            for ((emailLower, grant) in activeManagers) {
                if (!isValidAuthorizedEmail(emailLower)) continue
                val docRef = collection.document(emailLower)
                val snap = existingByEmail[emailLower]
                val cleanName = grant.name.trim().ifBlank { "Batch Manager" }.take(80)
                val cleanBatchId = grant.managedBatchId.trim().take(64)
                val cleanBatchTitle = grant.managedBatchTitle.trim().take(120)
                if (snap != null && snap.exists()) {
                    docRef.update(
                        mapOf(
                            "name" to cleanName,
                            "managedBatchId" to cleanBatchId,
                            "managedBatchTitle" to cleanBatchTitle,
                            "syncedByUid" to adminUid,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).awaitBmTask()
                } else {
                    docRef.set(
                        mapOf(
                            "email" to emailLower,
                            "name" to cleanName,
                            "managedBatchId" to cleanBatchId,
                            "managedBatchTitle" to cleanBatchTitle,
                            "syncedByUid" to adminUid,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).awaitBmTask()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "batchManagerEmails")
            Result.failure(e)
        }
    }

    fun observeAssignmentsForManager(managerEmail: String): Flow<List<CloudBatchTeamAssignment>> = flow {
        val user = auth.currentUser
        if (user == null || !user.isEmailVerified) {
            emit(emptyList())
            return@flow
        }
        val cleanEmail = managerEmail.trim().lowercase()
        val query = if (isMasterAdminEmail(user.email, user.isEmailVerified)) {
            db.collection("batchTeamAssignments")
        } else {
            if (cleanEmail.isBlank()) {
                emit(emptyList())
                return@flow
            }
            db.collection("batchTeamAssignments")
                .whereEqualTo("managerEmail", cleanEmail)
        }
        query.snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    CloudBatchTeamAssignment::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedByDescending { it.updatedAt?.seconds ?: it.createdAt?.seconds ?: 0L }
            }
            .collect { emit(it) }
    }

    fun observeAssignmentsForMember(memberEmail: String): Flow<List<CloudBatchTeamAssignment>> = flow {
        val user = auth.currentUser
        val cleanEmail = memberEmail.trim().lowercase()
        if (user == null || !user.isEmailVerified || cleanEmail.isBlank()) {
            emit(emptyList())
            return@flow
        }
        db.collection("batchTeamAssignments")
            .whereEqualTo("memberEmail", cleanEmail)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    CloudBatchTeamAssignment::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedByDescending { it.updatedAt?.seconds ?: it.createdAt?.seconds ?: 0L }
            }
            .collect { emit(it) }
    }

    suspend fun syncScopedEmployeeAccessCollections(
        memberEmail: String,
        role: StaffRole,
        managedBatchId: String
    ): Result<Unit> {
        val user = auth.currentUser ?: return Result.failure(IllegalStateException("Google Sign-In required."))
        val cleanEmail = memberEmail.trim().lowercase()
        val cleanBatchId = managedBatchId.trim().take(64)
        if (!isValidAuthorizedEmail(cleanEmail) || cleanBatchId.isBlank()) {
            return Result.success(Unit)
        }
        return try {
            val staffDocRef = db.collection("staffAccessEmails").document(cleanEmail)
            if (role.hasStaffAccess) {
                val snap = runCatching { staffDocRef.get().awaitBmTask() }.getOrNull()
                if (snap != null && snap.exists()) {
                    staffDocRef.update(
                        mapOf(
                            "role" to role.name,
                            "syncedByUid" to user.uid,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).awaitBmTask()
                } else {
                    staffDocRef.set(
                        mapOf(
                            "email" to cleanEmail,
                            "role" to role.name,
                            "managedBatchId" to cleanBatchId,
                            "syncedByUid" to user.uid,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).awaitBmTask()
                }
            } else {
                runCatching {
                    val snap = staffDocRef.get().awaitBmTask()
                    if (snap.exists() && snap.getString("managedBatchId") == cleanBatchId) {
                        staffDocRef.delete().awaitBmTask()
                    }
                }
            }

            val teacherDocRef = db.collection("teacherAccessEmails").document(cleanEmail)
            if (role.canTeach) {
                val snap = runCatching { teacherDocRef.get().awaitBmTask() }.getOrNull()
                if (snap != null && snap.exists()) {
                    teacherDocRef.update(
                        mapOf(
                            "role" to role.name,
                            "syncedByUid" to user.uid,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).awaitBmTask()
                } else {
                    teacherDocRef.set(
                        mapOf(
                            "email" to cleanEmail,
                            "role" to role.name,
                            "managedBatchId" to cleanBatchId,
                            "syncedByUid" to user.uid,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).awaitBmTask()
                }
            } else {
                runCatching {
                    val snap = teacherDocRef.get().awaitBmTask()
                    if (snap.exists() && snap.getString("managedBatchId") == cleanBatchId) {
                        teacherDocRef.delete().awaitBmTask()
                    }
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "scopedAccessEmails")
            Result.failure(e)
        }
    }

    suspend fun upsertBatchTeamAssignment(
        batchId: String,
        batchTitle: String,
        memberId: String,
        memberName: String,
        memberEmail: String,
        role: StaffRole,
        assignedSubject: String,
        managerEmail: String
    ): Result<Unit> {
        val cleanBatchId = batchId.trim().take(64)
        val cleanBatchTitle = batchTitle.trim().take(120)
        val cleanMemberEmail = memberEmail.trim().lowercase()
        val cleanManagerEmail = managerEmail.trim().lowercase()
        val docId = assignmentDocId(cleanBatchId, cleanMemberEmail)
        if (!validIdRegex.matches(docId)) {
            return Result.failure(IllegalArgumentException("Invalid assignment ID"))
        }
        val docRef = db.collection("batchTeamAssignments").document(docId)
        return try {
            val user = auth.currentUser ?: throw IllegalStateException("Google Sign-In required.")
            require(cleanBatchId.isNotEmpty() && cleanBatchTitle.isNotEmpty()) {
                "Assigned batch missing."
            }
            require(isValidAuthorizedEmail(cleanMemberEmail)) {
                "Enter a valid Google email for the Teacher/Staff member."
            }
            require(isValidAuthorizedEmail(cleanManagerEmail)) {
                "Valid Batch Manager email required."
            }
            require(
                role == StaffRole.TEACHER ||
                    role == StaffRole.STAFF ||
                    role == StaffRole.TEACHER_AND_STAFF ||
                    role == StaffRole.STUDENT_DATA_VIEWER
            ) {
                "Batch Manager can only hire Teacher, Staff, Teacher + Staff, or Student Data Viewer."
            }
            val cleanName = memberName.trim().ifBlank { cleanMemberEmail.substringBefore("@") }.take(80)
            val cleanSubject = assignedSubject.trim().ifBlank {
                when {
                    role.canTeach -> "Physics"
                    role.canViewStudentDataOnly -> "Student Records"
                    else -> "Batch Support"
                }
            }.take(80)

            val snap = runCatching { docRef.get().awaitBmTask() }.getOrNull()
            if (snap != null && snap.exists()) {
                docRef.update(
                    mapOf(
                        "batchTitle" to cleanBatchTitle,
                        "memberId" to memberId.trim().take(128),
                        "memberName" to cleanName,
                        "memberRole" to role.name,
                        "assignedSubject" to cleanSubject,
                        "managerEmail" to cleanManagerEmail,
                        "updatedByUid" to user.uid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).awaitBmTask()
            } else {
                docRef.set(
                    mapOf(
                        "batchId" to cleanBatchId,
                        "batchTitle" to cleanBatchTitle,
                        "memberId" to memberId.trim().take(128),
                        "memberName" to cleanName,
                        "memberEmail" to cleanMemberEmail,
                        "memberRole" to role.name,
                        "assignedSubject" to cleanSubject,
                        "managerEmail" to cleanManagerEmail,
                        "updatedByUid" to user.uid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).awaitBmTask()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteBatchTeamAssignment(batchId: String, memberEmail: String): Result<Unit> {
        val docId = assignmentDocId(batchId, memberEmail)
        if (!validIdRegex.matches(docId)) return Result.success(Unit)
        val docRef = db.collection("batchTeamAssignments").document(docId)
        return try {
            if (auth.currentUser == null) return Result.success(Unit)
            docRef.delete().awaitBmTask()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun adminPurgeEmployeeCloudAccess(
        memberEmail: String,
        batchIdFilter: String? = null
    ): Result<Unit> {
        val user = auth.currentUser ?: return Result.success(Unit)
        if (!isMasterAdminEmail(user.email, user.isEmailVerified)) return Result.success(Unit)
        val cleanEmail = memberEmail.trim().lowercase()
        if (!isValidAuthorizedEmail(cleanEmail)) return Result.success(Unit)
        return try {
            val cleanBatch = batchIdFilter?.trim()?.takeIf { it.isNotBlank() }
            if (cleanBatch != null) {
                runCatching { deleteBatchTeamAssignment(cleanBatch, cleanEmail) }
                runCatching {
                    val staffSnap = db.collection("staffAccessEmails").document(cleanEmail).get().awaitBmTask()
                    if (staffSnap.exists() && staffSnap.getString("managedBatchId") == cleanBatch) {
                        staffSnap.reference.delete().awaitBmTask()
                    }
                }
                runCatching {
                    val teacherSnap = db.collection("teacherAccessEmails").document(cleanEmail).get().awaitBmTask()
                    if (teacherSnap.exists() && teacherSnap.getString("managedBatchId") == cleanBatch) {
                        teacherSnap.reference.delete().awaitBmTask()
                    }
                }
            } else {
                val assignSnap = db.collection("batchTeamAssignments")
                    .whereEqualTo("memberEmail", cleanEmail)
                    .get()
                    .awaitBmTask()
                for (doc in assignSnap.documents) {
                    runCatching { doc.reference.delete().awaitBmTask() }
                }
                runCatching { db.collection("staffAccessEmails").document(cleanEmail).delete().awaitBmTask() }
                runCatching { db.collection("teacherAccessEmails").document(cleanEmail).delete().awaitBmTask() }
                runCatching { db.collection("batchManagerEmails").document(cleanEmail).delete().awaitBmTask() }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "batchTeamAssignments")
            Result.failure(e)
        }
    }

    fun observeNotificationsForBatches(batchIds: List<String>): Flow<List<CloudBatchNotification>> = flow {
        val cleanIds = batchIds.map { it.trim() }.filter { it.isNotEmpty() }.distinct().take(10)
        if (auth.currentUser == null || cleanIds.isEmpty()) {
            emit(emptyList())
            return@flow
        }
        db.collection("batchNotifications")
            .whereIn("batchId", cleanIds)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    CloudBatchNotification::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
                    .filter { cleanIds.contains(it.batchId) }
                    .sortedByDescending { it.updatedAt?.seconds ?: it.createdAt?.seconds ?: 0L }
            }
            .collect { emit(it) }
    }

    fun observeNotificationsForBatch(batchId: String): Flow<List<CloudBatchNotification>> = flow {
        val cleanId = batchId.trim()
        if (auth.currentUser == null || cleanId.isEmpty()) {
            emit(emptyList())
            return@flow
        }
        db.collection("batchNotifications")
            .whereEqualTo("batchId", cleanId)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    CloudBatchNotification::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedByDescending { it.updatedAt?.seconds ?: it.createdAt?.seconds ?: 0L }
            }
            .collect { emit(it) }
    }

    fun observeAllNotificationsForAdmin(): Flow<List<CloudBatchNotification>> = flow {
        val user = auth.currentUser
        if (user == null || !isMasterAdminEmail(user.email, user.isEmailVerified)) {
            emit(emptyList())
            return@flow
        }
        db.collection("batchNotifications")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    CloudBatchNotification::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedByDescending { it.updatedAt?.seconds ?: it.createdAt?.seconds ?: 0L }
            }
            .collect { emit(it) }
    }

    suspend fun sendBatchNotification(
        batchId: String,
        batchTitle: String,
        title: String,
        message: String,
        category: BatchNotificationCategory,
        senderName: String,
        senderRole: String
    ): Result<String> {
        val notifId = "notif_${UUID.randomUUID().toString().replace("-", "").take(12)}"
        val docRef = db.collection("batchNotifications").document(notifId)
        return try {
            val user = auth.currentUser ?: throw IllegalStateException("Google Sign-In required.")
            val cleanBatchId = batchId.trim().take(64)
            val cleanBatchTitle = batchTitle.trim().take(120)
            val cleanTitle = title.trim().take(120)
            val cleanMsg = message.trim().take(1000)
            require(cleanBatchId.isNotEmpty() && cleanBatchTitle.isNotEmpty()) {
                "Select your assigned batch first."
            }
            require(cleanTitle.isNotEmpty()) { "Enter notification title." }
            require(cleanMsg.isNotEmpty()) { "Enter notification message." }
            val normalizedSenderRole = if (senderRole == "Master Admin") "Master Admin" else "Batch Manager"
            docRef.set(
                mapOf(
                    "batchId" to cleanBatchId,
                    "batchTitle" to cleanBatchTitle,
                    "title" to cleanTitle,
                    "message" to cleanMsg,
                    "category" to category.name,
                    "senderUid" to user.uid,
                    "senderName" to senderName.trim().ifBlank { normalizedSenderRole }.take(80),
                    "senderEmail" to (user.email ?: "").trim().lowercase().take(160),
                    "senderRole" to normalizedSenderRole,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).awaitBmTask()
            Result.success(notifId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteBatchNotification(notificationId: String): Result<Unit> {
        if (!validIdRegex.matches(notificationId)) return Result.success(Unit)
        val docRef = db.collection("batchNotifications").document(notificationId)
        return try {
            if (auth.currentUser == null) return Result.success(Unit)
            docRef.delete().awaitBmTask()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            Result.failure(e)
        }
    }
}
