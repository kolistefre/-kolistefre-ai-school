package com.example.data

import androidx.annotation.Keep
import com.example.model.ExamGoal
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
import com.google.firebase.firestore.FirebaseFirestoreException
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

@Keep
@IgnoreExtraProperties
data class CloudCourse(
    @DocumentId val id: String = "",
    val title: String = "",
    val subtitle: String = "",
    val examGoalName: String = ExamGoal.IIT_JEE.name,
    val startDate: String = "Launched Today • Live + Recorded",
    val priceTag: String = "₹3,499",
    val originalPriceTag: String = "₹5,999",
    val subjectsCsv: String = "Physics, Chemistry, Maths",
    val facultyName: String = "Senior Faculty",
    val facultySubject: String = "Physics",
    val coverImageUri: String = "",
    val isTrending: Boolean = false,
    val tagLabel: String = "COURSE",
    val batchManagerName: String = "",
    val batchManagerEmail: String = "",
    val createdByRole: String = "Admin",
    val createdByUid: String = "",
    val createdByEmail: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudArchivedBatch(
    @DocumentId val id: String = "",
    val batchId: String = "",
    val title: String = "",
    val archivedByUid: String = "",
    val archivedByEmail: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

private suspend fun <T> Task<T>.awaitCourseFirestore(): T =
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

class CourseCatalogRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    fun observeCloudCourses(): Flow<List<CloudCourse>> = flow {
        val user = auth.currentUser
        if (user == null) {
            emit(emptyList())
            return@flow
        }
        db.collection("courses")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    CloudCourse::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedByDescending { it.updatedAt?.seconds ?: 0L }
            }
            .collect { emit(it) }
    }

    suspend fun upsertCloudCourse(
        courseId: String,
        title: String,
        subtitle: String,
        examGoal: ExamGoal,
        startDate: String,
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
        createdByRole: String
    ): Result<Unit> {
        var path = "courses"
        return try {
            val user = auth.currentUser ?: throw IllegalStateException("Sign in first.")
            val cleanRole = if (createdByRole.equals("Admin", ignoreCase = true)) "Admin" else "Staff"
            val cleanManagerName = batchManagerName.trim().take(80)
            val cleanManagerEmail = batchManagerEmail.trim().lowercase().take(160)
            require(cleanManagerName.isNotEmpty() && isValidAuthorizedEmail(cleanManagerEmail)) {
                "No Batch Manager = No Batch: Assign a valid Batch Manager before publishing."
            }
            val cleanTag = tagLabel.trim().uppercase().ifBlank {
                if (isTrending) "TRENDING" else "COURSE"
            }.take(32)
            val docRef = db.collection("courses").document(courseId)
            path = docRef.path
            val existing = docRef.get().awaitCourseFirestore()
            val payload = hashMapOf<String, Any>(
                "title" to title.trim().take(120),
                "subtitle" to subtitle.trim().take(600),
                "examGoalName" to examGoal.name,
                "startDate" to startDate.trim().ifBlank { "Launched Today • Live + Recorded" }.take(80),
                "priceTag" to priceTag.trim().ifBlank { "₹3,499" }.take(40),
                "originalPriceTag" to originalPriceTag.trim().take(40),
                "subjectsCsv" to subjectsCsv.trim().ifBlank { facultySubject }.take(200),
                "facultyName" to facultyName.trim().ifBlank { "Senior Faculty" }.take(80),
                "facultySubject" to facultySubject.trim().ifBlank { "Physics" }.take(60),
                "coverImageUri" to coverImageUri.trim().take(245_000),
                "isTrending" to isTrending,
                "tagLabel" to cleanTag,
                "batchManagerName" to cleanManagerName,
                "batchManagerEmail" to cleanManagerEmail,
                "createdByRole" to cleanRole,
                "createdByUid" to user.uid,
                "createdByEmail" to (user.email ?: "").trim().lowercase().take(160),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (existing.exists()) {
                docRef.update(payload).awaitCourseFirestore()
            } else {
                payload["createdAt"] = FieldValue.serverTimestamp()
                docRef.set(payload).awaitCourseFirestore()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun setCloudCourseTrending(
        courseId: String,
        isTrending: Boolean,
        tagLabel: String,
        updatedByRole: String
    ): Result<Unit> {
        val docRef = db.collection("courses").document(courseId)
        return try {
            val user = auth.currentUser ?: throw IllegalStateException("Sign in first.")
            val existing = docRef.get().awaitCourseFirestore()
            if (!existing.exists()) return Result.success(Unit)
            val cleanRole = if (updatedByRole.equals("Admin", ignoreCase = true)) "Admin" else "Staff"
            val cleanTag = tagLabel.trim().uppercase().ifBlank {
                if (isTrending) "TRENDING" else "COURSE"
            }.take(32)
            docRef.update(
                mapOf(
                    "isTrending" to isTrending,
                    "tagLabel" to cleanTag,
                    "createdByRole" to cleanRole,
                    "createdByUid" to user.uid,
                    "createdByEmail" to (user.email ?: "").trim().lowercase().take(160),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).awaitCourseFirestore()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteCloudCourse(courseId: String): Result<Unit> {
        val docRef = db.collection("courses").document(courseId)
        return try {
            docRef.delete().awaitCourseFirestore()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            Result.failure(e)
        }
    }

    fun observeArchivedBatches(): Flow<List<CloudArchivedBatch>> = flow {
        val user = auth.currentUser
        if (user == null) {
            emit(emptyList())
            return@flow
        }
        db.collection("archivedBatches")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    CloudArchivedBatch::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedByDescending { it.updatedAt?.seconds ?: 0L }
            }
            .collect { emit(it) }
    }

    suspend fun archiveBatch(batchId: String, title: String): Result<Unit> {
        val cleanId = batchId.trim().take(64)
        if (cleanId.isBlank()) return Result.failure(IllegalArgumentException("Invalid batch ID"))
        val docRef = db.collection("archivedBatches").document(cleanId)
        return try {
            val user = auth.currentUser ?: throw IllegalStateException("Sign in required.")
            val cleanTitle = title.trim().ifBlank { cleanId }.take(120)
            val cleanEmail = (user.email ?: "").trim().lowercase().take(160)
            val snap = docRef.get().awaitCourseFirestore()
            if (snap.exists()) {
                docRef.update(
                    mapOf(
                        "title" to cleanTitle,
                        "archivedByUid" to user.uid,
                        "archivedByEmail" to cleanEmail,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).awaitCourseFirestore()
            } else {
                docRef.set(
                    mapOf(
                        "batchId" to cleanId,
                        "title" to cleanTitle,
                        "archivedByUid" to user.uid,
                        "archivedByEmail" to cleanEmail,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).awaitCourseFirestore()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun unarchiveBatch(batchId: String): Result<Unit> {
        val cleanId = batchId.trim().take(64)
        if (cleanId.isBlank()) return Result.success(Unit)
        val docRef = db.collection("archivedBatches").document(cleanId)
        return try {
            docRef.delete().awaitCourseFirestore()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun syncStaffAccessEmails(grants: List<RoleGrant>): Result<Unit> {
        return try {
            val user = auth.currentUser ?: return Result.success(Unit)
            if (!isMasterAdminEmail(user.email, user.isEmailVerified)) return Result.success(Unit)

            val activeStaffGrants = grants
                .filter { StaffRole.fromRaw(it.role).hasStaffAccess }
                .associateBy { it.email.trim().lowercase() }

            val existingSnap = db.collection("staffAccessEmails").get().awaitCourseFirestore()
            val existingDocs = existingSnap.documents.associateBy { it.id.trim().lowercase() }

            // Remove revoked/inactive emails
            existingDocs.keys.forEach { emailLower ->
                if (!activeStaffGrants.containsKey(emailLower)) {
                    db.collection("staffAccessEmails").document(emailLower).delete().awaitCourseFirestore()
                }
            }

            // Upsert active staff emails (preserving managedBatchId for batch-scoped staff)
            activeStaffGrants.forEach { (emailLower, grant) ->
                if (!isValidAuthorizedEmail(emailLower)) return@forEach
                val docRef = db.collection("staffAccessEmails").document(emailLower)
                val roleName = StaffRole.fromRaw(grant.role).name
                val cleanBatchId = grant.managedBatchId.trim().take(64)
                val existingDoc = existingDocs[emailLower]
                if (existingDoc != null && existingDoc.exists()) {
                    docRef.update(
                        mapOf(
                            "role" to roleName,
                            "managedBatchId" to cleanBatchId,
                            "syncedByUid" to user.uid,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).awaitCourseFirestore()
                } else {
                    val payload = mutableMapOf<String, Any>(
                        "email" to emailLower,
                        "role" to roleName,
                        "syncedByUid" to user.uid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    if (cleanBatchId.isNotEmpty()) {
                        payload["managedBatchId"] = cleanBatchId
                    }
                    docRef.set(payload).awaitCourseFirestore()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseFirestoreException) {
            handleFirestoreError(e, OperationType.WRITE, "staffAccessEmails")
            Result.failure(e)
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "staffAccessEmails")
            Result.failure(e)
        }
    }
}
