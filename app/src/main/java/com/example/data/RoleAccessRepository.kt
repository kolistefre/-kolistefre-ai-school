package com.example.data

import android.content.Context
import android.util.Log
import androidx.annotation.Keep
import com.example.R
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
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

const val MASTER_ADMIN_EMAIL = "kolistefre54@gmail.com"
private val EMAIL_REGEX = Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")

fun isValidAuthorizedEmail(raw: String): Boolean {
    val clean = raw.trim().lowercase()
    return clean.length in 5..160 && EMAIL_REGEX.matches(clean)
}

fun isMasterAdminEmail(email: String?, isEmailVerified: Boolean): Boolean {
    return isEmailVerified && email?.trim()?.lowercase() == MASTER_ADMIN_EMAIL
}

@Keep
@IgnoreExtraProperties
data class RoleGrant(
    @DocumentId val id: String = "",
    val email: String = "",
    val name: String = "",
    val subjectOrDept: String = "",
    val role: String = StaffRole.TEACHER.name,
    val grantedByUid: String = "",
    val grantedByEmail: String = "",
    val managedBatchId: String = "",
    val managedBatchTitle: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

sealed interface ResolvedAppAccess {
    data object Admin : ResolvedAppAccess
    data class BatchManagerOnly(val grant: RoleGrant) : ResolvedAppAccess
    data class StudentDataOnly(val grant: RoleGrant) : ResolvedAppAccess
    data class TeacherOnly(val grant: RoleGrant) : ResolvedAppAccess
    data class StaffOnly(val grant: RoleGrant) : ResolvedAppAccess
    data class TeacherAndStaff(val grant: RoleGrant) : ResolvedAppAccess
    data object StudentOnly : ResolvedAppAccess
}

enum class OperationType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write"),
}

fun handleFirestoreError(exception: Throwable, operationType: OperationType, path: String?): String {
    val causes = generateSequence(exception) { it.cause }
    val rootError = causes.firstOrNull { it is FirebaseFirestoreException }
        ?: causes.firstOrNull { it !is CancellationException }
        ?: exception

    val currentUser = runCatching { Firebase.auth.currentUser }.getOrNull()
    val providerInfoList = currentUser?.providerData?.map { provider ->
        JSONObject().apply {
            put("providerId", provider.providerId)
            put("email", provider.email)
        }
    } ?: emptyList()

    val authInfoJson = JSONObject().apply {
        put("userId", currentUser?.uid)
        put("email", currentUser?.email)
        put("emailVerified", currentUser?.isEmailVerified)
        put("tenantId", currentUser?.tenantId)
        put("providerInfo", JSONArray(providerInfoList))
    }

    val errorInfoJson = JSONObject().apply {
        put("error", rootError.message ?: rootError.toString())
        put("operationType", operationType.value)
        put("path", path)
        put("authInfo", authInfoJson)
    }

    val jsonString = errorInfoJson.toString()
    Log.e("FirestoreError", "Firestore Error: $jsonString")
    return jsonString
}

private suspend fun <T> Task<T>.awaitFirestore(): T =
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

class RoleAccessRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireVerifiedAdminUid(): String {
        val user = auth.currentUser
            ?: throw IllegalStateException("Sign in with Google as Master Admin first.")
        check(isMasterAdminEmail(user.email, user.isEmailVerified)) {
            "Only verified Master Admin ($MASTER_ADMIN_EMAIL) can modify Teacher/Staff login emails."
        }
        return user.uid
    }

    fun grantDocIdForEmail(email: String): String {
        val clean = email.trim().lowercase()
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(clean.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
            .take(40)
        return "rg_$digest"
    }

    fun observeMyRoleGrant(email: String): Flow<RoleGrant?> = flow {
        val user = auth.currentUser
            ?: throw IllegalStateException("Sign in with Google before reading role access.")
        val cleanEmail = email.trim().lowercase()
        require(cleanEmail.isNotEmpty() && user.isEmailVerified) {
            "Verified Google email required for role lookup."
        }
        val path = "roleGrants"
        db.collection(path)
            .whereEqualTo("email", cleanEmail)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    RoleGrant::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).firstOrNull()
            }
            .collect { emit(it) }
    }

    fun observeGrantsManagedBy(managerEmail: String): Flow<List<RoleGrant>> = flow {
        val user = auth.currentUser
        val cleanEmail = managerEmail.trim().lowercase()
        if (user == null || !user.isEmailVerified || cleanEmail.isBlank()) {
            emit(emptyList())
            return@flow
        }
        db.collection("roleGrants")
            .whereEqualTo("grantedByEmail", cleanEmail)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    RoleGrant::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedByDescending { it.updatedAt?.seconds ?: 0L }
            }
            .collect { emit(it) }
    }

    fun observeAllRoleGrants(): Flow<List<RoleGrant>> = flow {
        requireVerifiedAdminUid()
        val path = "roleGrants"
        db.collection(path)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    RoleGrant::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedByDescending { it.updatedAt?.seconds ?: 0L }
            }
            .collect { emit(it) }
    }

    suspend fun upsertRoleGrant(
        email: String,
        name: String,
        subjectOrDept: String,
        role: StaffRole,
        managedBatchId: String = "",
        managedBatchTitle: String = ""
    ): Result<Unit> {
        val cleanEmail = email.trim().lowercase()
        val cleanName = name.trim().take(80)
        val cleanDept = subjectOrDept.trim().take(80).ifBlank {
            when {
                role.isBatchManager -> "Batch Manager"
                role.canTeach -> "Faculty"
                else -> "Operations"
            }
        }
        val cleanBatchId = managedBatchId.trim().take(64)
        val cleanBatchTitle = managedBatchTitle.trim().take(120)
        var docPath = "roleGrants"
        return try {
            val adminUid = requireVerifiedAdminUid()
            val adminEmail = (auth.currentUser?.email ?: MASTER_ADMIN_EMAIL).trim().lowercase().take(160)
            require(isValidAuthorizedEmail(cleanEmail)) {
                "Enter a valid Google email (e.g. teacher@gmail.com)."
            }
            require(cleanName.isNotEmpty()) { "Enter member name first." }

            val docId = grantDocIdForEmail(cleanEmail)
            val docRef = db.collection("roleGrants").document(docId)
            docPath = docRef.path
            val existing = docRef.get().awaitFirestore()
            if (existing.exists()) {
                docRef.update(
                    mapOf(
                        "name" to cleanName,
                        "subjectOrDept" to cleanDept,
                        "role" to role.name,
                        "grantedByUid" to adminUid,
                        "grantedByEmail" to adminEmail,
                        "managedBatchId" to cleanBatchId,
                        "managedBatchTitle" to cleanBatchTitle,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).awaitFirestore()
            } else {
                docRef.set(
                    mapOf(
                        "email" to cleanEmail,
                        "name" to cleanName,
                        "subjectOrDept" to cleanDept,
                        "role" to role.name,
                        "grantedByUid" to adminUid,
                        "grantedByEmail" to adminEmail,
                        "managedBatchId" to cleanBatchId,
                        "managedBatchTitle" to cleanBatchTitle,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).awaitFirestore()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun upsertManagedEmployeeGrant(
        email: String,
        name: String,
        subjectOrDept: String,
        role: StaffRole,
        managedBatchId: String,
        managedBatchTitle: String
    ): Result<Unit> {
        val cleanEmail = email.trim().lowercase()
        val cleanName = name.trim().take(80)
        val cleanDept = subjectOrDept.trim().take(80).ifBlank {
            when {
                role.canTeach -> "Physics"
                role.canViewStudentDataOnly -> "Student Records"
                else -> "Operations"
            }
        }
        val cleanBatchId = managedBatchId.trim().take(64)
        val cleanBatchTitle = managedBatchTitle.trim().take(120)
        var docPath = "roleGrants"
        return try {
            val user = auth.currentUser
                ?: throw IllegalStateException("Sign in with Google before adding batch team members.")
            val actorEmail = (user.email ?: "").trim().lowercase().take(160)
            require(user.isEmailVerified && actorEmail.isNotEmpty()) {
                "Verified Google email required."
            }
            require(isValidAuthorizedEmail(cleanEmail)) {
                "Enter a valid Google email (e.g. teacher@gmail.com)."
            }
            require(cleanName.isNotEmpty()) { "Enter member name first." }
            require(cleanBatchId.isNotEmpty() && cleanBatchTitle.isNotEmpty()) {
                "No assigned batch found for Batch Manager."
            }
            require(
                role == StaffRole.TEACHER ||
                    role == StaffRole.STAFF ||
                    role == StaffRole.TEACHER_AND_STAFF ||
                    role == StaffRole.STUDENT_DATA_VIEWER ||
                    role == StaffRole.INACTIVE
            ) {
                "Batch Manager can hire Teacher, Staff, Teacher + Staff, or Student Data Viewer roles only."
            }

            val docId = grantDocIdForEmail(cleanEmail)
            val docRef = db.collection("roleGrants").document(docId)
            docPath = docRef.path
            val existing = runCatching { docRef.get().awaitFirestore() }.getOrNull()
            if (existing != null && existing.exists()) {
                val existingBatchId = existing.getString("managedBatchId").orEmpty()
                if (existingBatchId.isNotBlank() &&
                    existingBatchId != cleanBatchId &&
                    !isMasterAdminEmail(actorEmail, user.isEmailVerified)
                ) {
                    return Result.failure(
                        IllegalStateException("This email is already assigned to another batch.")
                    )
                }
                docRef.update(
                    mapOf(
                        "name" to cleanName,
                        "subjectOrDept" to cleanDept,
                        "role" to role.name,
                        "grantedByUid" to user.uid,
                        "grantedByEmail" to actorEmail,
                        "managedBatchTitle" to cleanBatchTitle,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).awaitFirestore()
            } else {
                docRef.set(
                    mapOf(
                        "email" to cleanEmail,
                        "name" to cleanName,
                        "subjectOrDept" to cleanDept,
                        "role" to role.name,
                        "grantedByUid" to user.uid,
                        "grantedByEmail" to actorEmail,
                        "managedBatchId" to cleanBatchId,
                        "managedBatchTitle" to cleanBatchTitle,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).awaitFirestore()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateRoleGrantRole(email: String, newRole: StaffRole): Result<Unit> {
        val cleanEmail = email.trim().lowercase()
        var docPath = "roleGrants"
        return try {
            val adminUid = requireVerifiedAdminUid()
            require(isValidAuthorizedEmail(cleanEmail)) { "Member has no valid Google email." }
            val docId = grantDocIdForEmail(cleanEmail)
            val docRef = db.collection("roleGrants").document(docId)
            docPath = docRef.path
            val existing = docRef.get().awaitFirestore()
            if (existing.exists()) {
                docRef.update(
                    mapOf(
                        "role" to newRole.name,
                        "grantedByUid" to adminUid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).awaitFirestore()
                Result.success(Unit)
            } else {
                Result.failure(IllegalStateException("Email not yet registered in cloud grants."))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteRoleGrant(email: String): Result<Unit> {
        val cleanEmail = email.trim().lowercase()
        var docPath = "roleGrants"
        return try {
            requireVerifiedAdminUid()
            if (!isValidAuthorizedEmail(cleanEmail)) return Result.success(Unit)
            val docId = grantDocIdForEmail(cleanEmail)
            val docRef = db.collection("roleGrants").document(docId)
            docPath = docRef.path
            docRef.delete().awaitFirestore()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteManagedEmployeeGrant(email: String): Result<Unit> {
        val cleanEmail = email.trim().lowercase()
        var docPath = "roleGrants"
        return try {
            val user = auth.currentUser
                ?: throw IllegalStateException("Google Sign-In required.")
            require(user.isEmailVerified) { "Verified Google Sign-In required." }
            if (!isValidAuthorizedEmail(cleanEmail)) return Result.success(Unit)
            val docId = grantDocIdForEmail(cleanEmail)
            val docRef = db.collection("roleGrants").document(docId)
            docPath = docRef.path
            docRef.delete().awaitFirestore()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }
}
