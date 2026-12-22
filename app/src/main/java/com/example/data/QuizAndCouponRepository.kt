package com.example.data

import androidx.annotation.Keep
import com.example.model.Batch
import com.example.model.ExamGoal
import com.example.model.Quiz
import com.example.model.QuizQuestion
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
import org.json.JSONArray
import java.util.UUID
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

@Keep
@IgnoreExtraProperties
data class CloudCustomQuiz(
    @DocumentId val id: String = "",
    val title: String = "",
    val subject: String = "",
    val examGoalName: String = ExamGoal.IIT_JEE.name,
    val durationMinutes: Int = 10,
    val marksPerCorrect: Int = 4,
    val negativeMark: Int = 1,
    val difficulty: String = "Test Series",
    val createdByRole: String = "Teacher",
    val universal: Boolean = false,
    val targetBatchId: String = "",
    val targetBatchTitle: String = "",
    val questionsJson: String = "",
    val createdByUid: String = "",
    val createdByEmail: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudCoupon(
    @DocumentId val id: String = "",
    val code: String = "",
    val discountType: String = "PERCENT",
    val discountValue: Long = 10L,
    val targetBatchId: String = "",
    val targetBatchTitle: String = "",
    val active: Boolean = true,
    val createdByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

sealed interface CouponDiscountEvaluation {
    data class Applied(
        val coupon: CloudCoupon,
        val originalPaise: Long,
        val discountPaise: Long,
        val finalPaise: Long
    ) : CouponDiscountEvaluation

    data class Invalid(val reason: String) : CouponDiscountEvaluation
}

private suspend fun <T> Task<T>.awaitCloudTask(): T =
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

class QuizAndCouponRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private val validIdRegex = Regex("^[a-zA-Z0-9_\\-]+$")
    private val validCouponRegex = Regex("^[A-Z0-9_\\-]{2,24}$")

    fun observeCloudQuizzes(): Flow<List<CloudCustomQuiz>> = flow {
        if (auth.currentUser == null) {
            emit(emptyList())
            return@flow
        }
        db.collection("customQuizzes")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    CloudCustomQuiz::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedByDescending { it.updatedAt?.seconds ?: it.createdAt?.seconds ?: 0L }
            }
            .collect { emit(it) }
    }

    fun cloudQuizToDomain(cloud: CloudCustomQuiz): Quiz? {
        val parsedQuestions = runCatching {
            val arr = JSONArray(cloud.questionsJson)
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
                                id = "${cloud.id}_q${i + 1}",
                                prompt = prompt,
                                options = opts,
                                correctIndex = obj.optInt("correctIndex", 0).coerceIn(0, 3),
                                explanation = obj.optString("explanation")
                                    .ifBlank { "Solution verified by ${cloud.createdByRole.ifBlank { "Faculty" }}." }
                            )
                        )
                    }
                }
            }
        }.getOrDefault(emptyList())

        if (parsedQuestions.isEmpty()) return null
        return Quiz(
            id = cloud.id,
            title = cloud.title,
            subject = cloud.subject,
            examGoal = ExamGoal.fromRaw(cloud.examGoalName),
            durationMinutes = cloud.durationMinutes.coerceIn(2, 180),
            marksPerCorrect = cloud.marksPerCorrect.coerceIn(1, 10),
            negativeMark = cloud.negativeMark.coerceIn(0, 5),
            difficulty = cloud.difficulty.ifBlank { "Test Series" },
            questions = parsedQuestions,
            createdByRole = cloud.createdByRole.ifBlank { "Teacher" },
            isUniversal = cloud.universal,
            targetBatchId = if (cloud.universal) "" else cloud.targetBatchId,
            targetBatchTitle = if (cloud.universal) "All Students" else cloud.targetBatchTitle
        )
    }

    suspend fun upsertCloudQuiz(
        quizId: String,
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
        questionsJson: String
    ): Result<Unit> {
        if (!validIdRegex.matches(quizId)) {
            return Result.failure(IllegalArgumentException("Invalid quiz ID"))
        }
        val docRef = db.collection("customQuizzes").document(quizId)
        return try {
            val user = auth.currentUser ?: throw IllegalStateException("Google Sign-In required to publish test.")
            val cleanBatchId = if (isUniversal) "" else targetBatchId.trim().take(64)
            val cleanBatchTitle = if (isUniversal) "All Students" else targetBatchTitle.trim().take(120)
            require(isUniversal || cleanBatchId.isNotEmpty()) {
                "Select a target batch for a batch-specific test."
            }
            val payload = mapOf<String, Any>(
                "title" to title.trim().take(120),
                "subject" to subject.trim().ifBlank { "Physics" }.take(60),
                "examGoalName" to examGoal.name,
                "durationMinutes" to durationMinutes.coerceIn(2, 180),
                "marksPerCorrect" to marksPerCorrect.coerceIn(1, 10),
                "negativeMark" to negativeMark.coerceIn(0, 5),
                "difficulty" to difficulty.trim().ifBlank { "Test Series" }.take(40),
                "createdByRole" to createdByRole.trim().ifBlank { "Teacher" }.take(80),
                "universal" to isUniversal,
                "targetBatchId" to cleanBatchId,
                "targetBatchTitle" to cleanBatchTitle,
                "questionsJson" to questionsJson.take(99_000),
                "createdByUid" to user.uid,
                "createdByEmail" to (user.email ?: "").trim().lowercase().take(160),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).awaitCloudTask()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteCloudQuiz(quizId: String): Result<Unit> {
        if (!validIdRegex.matches(quizId)) return Result.success(Unit)
        val docRef = db.collection("customQuizzes").document(quizId)
        return try {
            if (auth.currentUser == null) return Result.success(Unit)
            docRef.delete().awaitCloudTask()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun syncTeacherAccessEmails(grants: List<RoleGrant>): Result<Unit> {
        val user = auth.currentUser ?: return Result.success(Unit)
        if (!isMasterAdminEmail(user.email, user.isEmailVerified)) return Result.success(Unit)
        val adminUid = user.uid

        val activeTeachers = grants
            .map { it to StaffRole.fromRaw(it.role) }
            .filter { (_, role) -> role == StaffRole.TEACHER || role == StaffRole.TEACHER_AND_STAFF }
            .associateBy { (grant, _) -> grant.email.trim().lowercase() }

        return try {
            val collection = db.collection("teacherAccessEmails")
            val existingDocs = collection.get().awaitCloudTask().documents
            val existingByEmail = existingDocs.associateBy { it.id.lowercase() }

            for ((emailLower, existingDoc) in existingByEmail) {
                if (!activeTeachers.containsKey(emailLower)) {
                    existingDoc.reference.delete().awaitCloudTask()
                }
            }

            for ((emailLower, pair) in activeTeachers) {
                if (!isValidAuthorizedEmail(emailLower)) continue
                val (grant, role) = pair
                val cleanBatchId = grant.managedBatchId.trim().take(64)
                val docRef = collection.document(emailLower)
                val snap = existingByEmail[emailLower]
                if (snap != null && snap.exists()) {
                    val currentRole = snap.getString("role")
                    val currentUid = snap.getString("syncedByUid")
                    val currentBatchId = snap.getString("managedBatchId").orEmpty()
                    if (currentRole != role.name || currentUid != adminUid || currentBatchId != cleanBatchId) {
                        docRef.update(
                            mapOf(
                                "role" to role.name,
                                "managedBatchId" to cleanBatchId,
                                "syncedByUid" to adminUid,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).awaitCloudTask()
                    }
                } else {
                    val payload = mutableMapOf<String, Any>(
                        "email" to emailLower,
                        "role" to role.name,
                        "syncedByUid" to adminUid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    if (cleanBatchId.isNotEmpty()) {
                        payload["managedBatchId"] = cleanBatchId
                    }
                    docRef.set(payload).awaitCloudTask()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "teacherAccessEmails")
            Result.failure(e)
        }
    }

    fun observeCloudCoupons(): Flow<List<CloudCoupon>> = flow {
        if (auth.currentUser == null) {
            emit(emptyList())
            return@flow
        }
        db.collection("coupons")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    CloudCoupon::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedByDescending { it.updatedAt?.seconds ?: it.createdAt?.seconds ?: 0L }
            }
            .collect { emit(it) }
    }

    suspend fun upsertCoupon(
        rawCode: String,
        discountType: String,
        discountValue: Long,
        targetBatchId: String,
        targetBatchTitle: String,
        active: Boolean = true
    ): Result<String> {
        val user = auth.currentUser ?: return Result.failure(IllegalStateException("Admin sign-in required."))
        if (!isMasterAdminEmail(user.email, user.isEmailVerified)) {
            return Result.failure(IllegalStateException("Only Master Admin can create coupons."))
        }
        val cleanCode = rawCode.trim().uppercase().replace(" ", "")
        if (!validCouponRegex.matches(cleanCode)) {
            return Result.failure(
                IllegalArgumentException("Coupon code must be 2–24 characters using A–Z, 0–9, _ or -.")
            )
        }
        val normalizedType = if (discountType == "FLAT_INR") "FLAT_INR" else "PERCENT"
        val maxLimit = if (normalizedType == "PERCENT") 100L else 100_000L
        if (discountValue < 1L || discountValue > maxLimit) {
            return Result.failure(
                IllegalArgumentException(
                    if (normalizedType == "PERCENT") "Percentage must be between 1% and 100%."
                    else "Flat discount must be between ₹1 and ₹1,00,000."
                )
            )
        }
        val cleanBatchId = targetBatchId.trim().take(64)
        val cleanBatchTitle = targetBatchTitle.trim().take(120)
        if (cleanBatchId.isEmpty() || cleanBatchTitle.isEmpty()) {
            return Result.failure(IllegalArgumentException("Select a batch (or All Batches) for this coupon."))
        }

        val couponId = "cpn_${cleanCode.lowercase()}"
        val docRef = db.collection("coupons").document(couponId)
        return try {
            val snap = docRef.get().awaitCloudTask()
            val mutable = mapOf<String, Any>(
                "code" to cleanCode,
                "discountType" to normalizedType,
                "discountValue" to discountValue,
                "targetBatchId" to cleanBatchId,
                "targetBatchTitle" to cleanBatchTitle,
                "active" to active,
                "createdByUid" to user.uid,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (snap.exists()) {
                docRef.update(mutable).awaitCloudTask()
            } else {
                val createPayload = mutable.toMutableMap().apply {
                    put("createdAt", FieldValue.serverTimestamp())
                }
                docRef.set(createPayload).awaitCloudTask()
            }
            Result.success(cleanCode)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun toggleCouponActive(coupon: CloudCoupon, active: Boolean): Result<Unit> {
        val user = auth.currentUser ?: return Result.failure(IllegalStateException("Admin sign-in required."))
        if (!isMasterAdminEmail(user.email, user.isEmailVerified)) {
            return Result.failure(IllegalStateException("Only Master Admin can update coupons."))
        }
        val docId = coupon.id.ifBlank { "cpn_${coupon.code.lowercase()}" }
        if (!validIdRegex.matches(docId)) return Result.failure(IllegalArgumentException("Invalid coupon ID"))
        val docRef = db.collection("coupons").document(docId)
        return try {
            docRef.update(
                mapOf(
                    "active" to active,
                    "createdByUid" to user.uid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).awaitCloudTask()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteCoupon(couponId: String): Result<Unit> {
        if (!validIdRegex.matches(couponId)) return Result.success(Unit)
        val user = auth.currentUser ?: return Result.failure(IllegalStateException("Admin sign-in required."))
        if (!isMasterAdminEmail(user.email, user.isEmailVerified)) {
            return Result.failure(IllegalStateException("Only Master Admin can delete coupons."))
        }
        val docRef = db.collection("coupons").document(couponId)
        return try {
            docRef.delete().awaitCloudTask()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            Result.failure(e)
        }
    }

    fun evaluateCouponForBatch(
        enteredCode: String,
        coupons: List<CloudCoupon>,
        batch: Batch,
        originalPaise: Long
    ): CouponDiscountEvaluation {
        val cleanCode = enteredCode.trim().uppercase().replace(" ", "")
        if (cleanCode.isEmpty()) {
            return CouponDiscountEvaluation.Invalid("Enter a coupon code first.")
        }
        val matched = coupons.firstOrNull { it.code.equals(cleanCode, ignoreCase = true) }
            ?: return CouponDiscountEvaluation.Invalid("Coupon '$cleanCode' not found.")

        if (!matched.active) {
            return CouponDiscountEvaluation.Invalid("Coupon '$cleanCode' is currently paused by Admin.")
        }

        val matchesBatch = matched.targetBatchId == "ALL" || matched.targetBatchId == batch.id
        if (!matchesBatch) {
            return CouponDiscountEvaluation.Invalid(
                "Coupon '$cleanCode' is valid only for ${matched.targetBatchTitle}, not for ${batch.title}."
            )
        }

        val discountPaise = if (matched.discountType == "FLAT_INR") {
            (matched.discountValue * 100L).coerceIn(0L, originalPaise)
        } else {
            ((originalPaise * matched.discountValue.coerceIn(1L, 100L)) / 100L).coerceIn(0L, originalPaise)
        }
        val finalPaise = (originalPaise - discountPaise).coerceAtLeast(0L)
        return CouponDiscountEvaluation.Applied(
            coupon = matched,
            originalPaise = originalPaise,
            discountPaise = discountPaise,
            finalPaise = finalPaise
        )
    }
}
