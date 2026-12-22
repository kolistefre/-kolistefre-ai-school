package com.example.data

import androidx.annotation.Keep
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
import org.json.JSONObject
import java.util.UUID
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

@Keep
@IgnoreExtraProperties
data class CloudHelplineConfig(
    @DocumentId val id: String = "",
    val phoneNumber: String = "",
    val supportHours: String = "Mon–Sat, 9 AM – 8 PM",
    val supportNote: String = "Call our official helpline or message support",
    val updatedByUid: String = "",
    val updatedByEmail: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudGatewayConfig(
    @DocumentId val id: String = "",
    val publicKeyId: String = "",
    val backendBaseUrl: String = "",
    val serverSecretNote: String = "Stored securely on backend server only",
    val updatedByUid: String = "",
    val updatedByEmail: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

enum class SupportTicketStatus(val label: String) {
    OPEN("Open"),
    REPLIED("Replied"),
    RESOLVED("Resolved");

    companion object {
        fun fromRaw(raw: String?): SupportTicketStatus =
            entries.firstOrNull { it.name == raw } ?: OPEN
    }
}

@Keep
@IgnoreExtraProperties
data class CloudSupportTicket(
    @DocumentId val id: String = "",
    val studentUid: String = "",
    val studentName: String = "",
    val studentEmail: String = "",
    val studentPhone: String = "",
    val category: String = "General Query",
    val subject: String = "",
    val message: String = "",
    val status: String = SupportTicketStatus.OPEN.name,
    val replyText: String = "",
    val repliedByName: String = "",
    val repliedByRole: String = "",
    val repliedByEmail: String = "",
    val authorizedStaffEmails: List<String> = emptyList(),
    val syncedByUid: String = "",
    val chatMessages: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class SupportChatEntry(
    val role: String,
    val senderName: String,
    val text: String,
    val timestampMillis: Long
)

fun encodeSupportChatMessage(role: String, senderName: String, text: String): String {
    val safeRole = when (role.uppercase()) {
        "ADMIN" -> "ADMIN"
        "STAFF" -> "STAFF"
        else -> "STUDENT"
    }
    val cleanName = senderName.trim().ifBlank { safeRole }.take(40)
    val cleanText = text.trim().take(440)
    return JSONObject().apply {
        put("r", safeRole)
        put("n", cleanName)
        put("t", cleanText)
        put("ts", System.currentTimeMillis())
    }.toString().take(580)
}

fun decodeSupportChatThread(ticket: CloudSupportTicket): List<SupportChatEntry> {
    val decoded = ticket.chatMessages.mapNotNull { raw ->
        runCatching {
            val obj = JSONObject(raw)
            val txt = obj.optString("t").trim()
            if (txt.isBlank()) null
            else SupportChatEntry(
                role = obj.optString("r", "STUDENT"),
                senderName = obj.optString("n", "User"),
                text = txt,
                timestampMillis = obj.optLong("ts", 0L)
            )
        }.getOrNull()
    }
    if (decoded.isNotEmpty()) return decoded
    return buildList {
        if (ticket.message.isNotBlank()) {
            add(
                SupportChatEntry(
                    role = "STUDENT",
                    senderName = ticket.studentName.ifBlank { "Student" },
                    text = ticket.message,
                    timestampMillis = (ticket.createdAt?.seconds ?: 0L) * 1000L
                )
            )
        }
        if (ticket.replyText.isNotBlank()) {
            add(
                SupportChatEntry(
                    role = if (ticket.repliedByRole.equals("Admin", ignoreCase = true)) "ADMIN" else "STAFF",
                    senderName = ticket.repliedByName.ifBlank { ticket.repliedByRole.ifBlank { "Support" } },
                    text = ticket.replyText,
                    timestampMillis = (ticket.updatedAt?.seconds ?: 0L) * 1000L
                )
            )
        }
    }
}

private suspend fun <T> Task<T>.awaitSupportTask(): T =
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

class CustomerServiceRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private val validIdRegex = Regex("^[a-zA-Z0-9_\\-]+$")

    fun observeHelplineConfig(): Flow<CloudHelplineConfig?> = flow {
        if (auth.currentUser == null) {
            emit(null)
            return@flow
        }
        db.collection("appConfig")
            .document("helpline")
            .snapshots()
            .map { snap ->
                if (snap.exists()) {
                    snap.toObject(
                        CloudHelplineConfig::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                } else {
                    null
                }
            }
            .collect { emit(it) }
    }

    suspend fun saveHelplineConfig(
        phoneNumber: String,
        supportHours: String,
        supportNote: String
    ): Result<Unit> {
        val docRef = db.collection("appConfig").document("helpline")
        return try {
            val user = auth.currentUser ?: throw IllegalStateException("Admin sign-in required.")
            check(isMasterAdminEmail(user.email, user.isEmailVerified)) {
                "Only Master Admin can update the helpline number."
            }
            val cleanPhone = phoneNumber.trim().take(24)
            val cleanHours = supportHours.trim().ifBlank { "Mon–Sat, 9 AM – 8 PM" }.take(80)
            val cleanNote = supportNote.trim()
                .ifBlank { "Call helpline or chat with Kolistefre Support" }
                .take(160)
            val mutable = mapOf<String, Any>(
                "phoneNumber" to cleanPhone,
                "supportHours" to cleanHours,
                "supportNote" to cleanNote,
                "updatedByUid" to user.uid,
                "updatedByEmail" to (user.email ?: "").trim().lowercase().take(160),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val snap = docRef.get().awaitSupportTask()
            if (snap.exists()) {
                docRef.update(mutable).awaitSupportTask()
            } else {
                val createPayload = mutable.toMutableMap().apply {
                    put("createdAt", FieldValue.serverTimestamp())
                }
                docRef.set(createPayload).awaitSupportTask()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    fun observeGatewayConfig(): Flow<CloudGatewayConfig?> = flow {
        if (auth.currentUser == null) {
            emit(null)
            return@flow
        }
        db.collection("appConfig")
            .document("gateway")
            .snapshots()
            .map { snap ->
                if (snap.exists()) {
                    snap.toObject(
                        CloudGatewayConfig::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                } else {
                    null
                }
            }
            .collect { emit(it) }
    }

    suspend fun saveGatewayConfig(
        publicKeyId: String,
        backendBaseUrl: String,
        serverSecretNote: String
    ): Result<Unit> {
        val docRef = db.collection("appConfig").document("gateway")
        return try {
            val user = auth.currentUser ?: throw IllegalStateException("Admin sign-in required.")
            check(isMasterAdminEmail(user.email, user.isEmailVerified)) {
                "Only Master Admin can update payment gateway settings."
            }
            val cleanKey = publicKeyId.trim().take(80)
            val cleanUrl = backendBaseUrl.trim().take(240)
            val cleanNote = serverSecretNote.trim()
                .ifBlank { "Stored securely on backend server only" }
                .take(160)
            val mutable = mapOf<String, Any>(
                "publicKeyId" to cleanKey,
                "backendBaseUrl" to cleanUrl,
                "serverSecretNote" to cleanNote,
                "updatedByUid" to user.uid,
                "updatedByEmail" to (user.email ?: "").trim().lowercase().take(160),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val snap = docRef.get().awaitSupportTask()
            if (snap.exists()) {
                docRef.update(mutable).awaitSupportTask()
            } else {
                val createPayload = mutable.toMutableMap().apply {
                    put("createdAt", FieldValue.serverTimestamp())
                }
                docRef.set(createPayload).awaitSupportTask()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun clearGatewayConfig(): Result<Unit> {
        val docRef = db.collection("appConfig").document("gateway")
        return try {
            val user = auth.currentUser ?: throw IllegalStateException("Admin sign-in required.")
            check(isMasterAdminEmail(user.email, user.isEmailVerified)) {
                "Only Master Admin can clear payment gateway settings."
            }
            docRef.delete().awaitSupportTask()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            Result.failure(e)
        }
    }

    fun observeMySupportTickets(): Flow<List<CloudSupportTicket>> = flow {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            emit(emptyList())
            return@flow
        }
        db.collection("supportTickets")
            .whereEqualTo("studentUid", uid)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    CloudSupportTicket::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedByDescending { it.updatedAt?.seconds ?: 0L }
            }
            .collect { emit(it) }
    }

    fun observeAllSupportTicketsForAdmin(): Flow<List<CloudSupportTicket>> = flow {
        val user = auth.currentUser ?: throw IllegalStateException("Admin sign-in required.")
        check(isMasterAdminEmail(user.email, user.isEmailVerified)) {
            "Only Master Admin can view all customer support tickets."
        }
        db.collection("supportTickets")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    CloudSupportTicket::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedWith(
                    compareBy<CloudSupportTicket> {
                        when (SupportTicketStatus.fromRaw(it.status)) {
                            SupportTicketStatus.OPEN -> 0
                            SupportTicketStatus.REPLIED -> 1
                            SupportTicketStatus.RESOLVED -> 2
                        }
                    }.thenByDescending { it.updatedAt?.seconds ?: 0L }
                )
            }
            .collect { emit(it) }
    }

    fun observeSupportTicketsForStaff(staffEmail: String): Flow<List<CloudSupportTicket>> = flow {
        val user = auth.currentUser ?: throw IllegalStateException("Staff sign-in required.")
        val cleanEmail = staffEmail.trim().lowercase()
        require(cleanEmail.isNotEmpty() && user.isEmailVerified) {
            "Verified Google email required to read support tickets."
        }
        db.collection("staffSupportTickets")
            .whereArrayContains("authorizedStaffEmails", cleanEmail)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    CloudSupportTicket::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedWith(
                    compareBy<CloudSupportTicket> {
                        when (SupportTicketStatus.fromRaw(it.status)) {
                            SupportTicketStatus.OPEN -> 0
                            SupportTicketStatus.REPLIED -> 1
                            SupportTicketStatus.RESOLVED -> 2
                        }
                    }.thenByDescending { it.updatedAt?.seconds ?: 0L }
                )
            }
            .collect { emit(it) }
    }

    suspend fun submitSupportTicket(
        studentName: String,
        studentEmail: String,
        studentPhone: String,
        category: String,
        subject: String,
        message: String
    ): Result<Unit> {
        val ticketId = "tkt_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val docRef = db.collection("supportTickets").document(ticketId)
        return try {
            val user = auth.currentUser ?: throw IllegalStateException("Sign in required.")
            val cleanSubject = subject.trim().take(120)
            val cleanMessage = message.trim().take(1500)
            require(cleanSubject.isNotEmpty() && cleanMessage.isNotEmpty()) {
                "Please enter both subject and message."
            }
            val payload = mapOf<String, Any>(
                "studentUid" to user.uid,
                "studentName" to studentName.trim().ifBlank { "Student" }.take(80),
                "studentEmail" to (user.email?.takeIf { it.isNotBlank() } ?: studentEmail)
                    .trim()
                    .lowercase()
                    .take(160),
                "studentPhone" to studentPhone.trim().take(24),
                "category" to category.trim().ifBlank { "General Query" }.take(60),
                "subject" to cleanSubject,
                "message" to cleanMessage,
                "status" to SupportTicketStatus.OPEN.name,
                "replyText" to "",
                "repliedByName" to "",
                "repliedByRole" to "",
                "repliedByEmail" to "",
                "chatMessages" to listOf(
                    encodeSupportChatMessage(
                        role = "STUDENT",
                        senderName = studentName.trim().ifBlank { "Student" },
                        text = cleanMessage
                    )
                ),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).awaitSupportTask()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun replyToSupportTicket(
        ticketId: String,
        replyText: String,
        repliedByName: String,
        repliedByRole: String,
        newStatus: SupportTicketStatus
    ): Result<Unit> {
        if (!validIdRegex.matches(ticketId)) {
            return Result.failure(IllegalArgumentException("Invalid ticket ID"))
        }
        val mainDocRef = db.collection("supportTickets").document(ticketId)
        val staffMirrorRef = db.collection("staffSupportTickets").document(ticketId)
        return try {
            val user = auth.currentUser ?: throw IllegalStateException("Sign in required.")
            val cleanReply = replyText.trim().take(1500)
            require(cleanReply.isNotEmpty()) { "Enter a reply message first." }
            val cleanRole = if (repliedByRole.equals("Admin", ignoreCase = true)) "Admin" else "Staff"
            val cleanResponderName = repliedByName.trim().ifBlank { cleanRole }.take(80)
            val existingTicket = runCatching {
                val snap = if (cleanRole == "Staff") staffMirrorRef.get().awaitSupportTask() else mainDocRef.get().awaitSupportTask()
                if (snap.exists()) snap.toObject(CloudSupportTicket::class.java) else null
            }.getOrNull()
            val baseHistory = if (existingTicket != null && existingTicket.chatMessages.isNotEmpty()) {
                existingTicket.chatMessages
            } else if (existingTicket != null && existingTicket.message.isNotBlank()) {
                listOf(
                    encodeSupportChatMessage(
                        role = "STUDENT",
                        senderName = existingTicket.studentName,
                        text = existingTicket.message
                    )
                )
            } else {
                emptyList()
            }
            val nextHistory = (baseHistory + encodeSupportChatMessage(
                role = cleanRole.uppercase(),
                senderName = cleanResponderName,
                text = cleanReply
            )).takeLast(50)

            val updateMap = mapOf<String, Any>(
                "replyText" to cleanReply,
                "repliedByName" to cleanResponderName,
                "repliedByRole" to cleanRole,
                "repliedByEmail" to (user.email ?: "").trim().lowercase().take(160),
                "status" to newStatus.name,
                "chatMessages" to nextHistory,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (cleanRole == "Staff") {
                val mirrorSnap = runCatching { staffMirrorRef.get().awaitSupportTask() }.getOrNull()
                if (mirrorSnap != null && mirrorSnap.exists()) {
                    staffMirrorRef.update(updateMap).awaitSupportTask()
                }
                mainDocRef.update(updateMap).awaitSupportTask()
            } else {
                mainDocRef.update(updateMap).awaitSupportTask()
                val mirrorSnap = runCatching { staffMirrorRef.get().awaitSupportTask() }.getOrNull()
                if (mirrorSnap != null && mirrorSnap.exists()) {
                    runCatching { staffMirrorRef.update(updateMap).awaitSupportTask() }
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, mainDocRef.path)
            Result.failure(e)
        }
    }

    suspend fun sendStudentChatFollowUp(
        ticketId: String,
        studentName: String,
        followUpText: String
    ): Result<Unit> {
        if (!validIdRegex.matches(ticketId)) {
            return Result.failure(IllegalArgumentException("Invalid ticket ID"))
        }
        val cleanText = followUpText.trim().take(440)
        if (cleanText.isEmpty()) {
            return Result.failure(IllegalArgumentException("Enter a message first."))
        }
        val docRef = db.collection("supportTickets").document(ticketId)
        return try {
            val snap = docRef.get().awaitSupportTask()
            val existingTicket = if (snap.exists()) snap.toObject(CloudSupportTicket::class.java) else null
            val baseHistory = if (existingTicket != null && existingTicket.chatMessages.isNotEmpty()) {
                existingTicket.chatMessages
            } else if (existingTicket != null && existingTicket.message.isNotBlank()) {
                buildList {
                    add(
                        encodeSupportChatMessage(
                            role = "STUDENT",
                            senderName = existingTicket.studentName,
                            text = existingTicket.message
                        )
                    )
                    if (existingTicket.replyText.isNotBlank()) {
                        add(
                            encodeSupportChatMessage(
                                role = if (existingTicket.repliedByRole.equals("Admin", ignoreCase = true)) "ADMIN" else "STAFF",
                                senderName = existingTicket.repliedByName.ifBlank { "Support" },
                                text = existingTicket.replyText
                            )
                        )
                    }
                }
            } else {
                emptyList()
            }
            val nextHistory = (baseHistory + encodeSupportChatMessage(
                role = "STUDENT",
                senderName = studentName.trim().ifBlank { existingTicket?.studentName ?: "Student" },
                text = cleanText
            )).takeLast(50)

            docRef.update(
                mapOf(
                    "status" to SupportTicketStatus.OPEN.name,
                    "chatMessages" to nextHistory,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).awaitSupportTask()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun markTicketResolvedByStudent(ticketId: String): Result<Unit> {
        if (!validIdRegex.matches(ticketId)) {
            return Result.failure(IllegalArgumentException("Invalid ticket ID"))
        }
        val docRef = db.collection("supportTickets").document(ticketId)
        return try {
            docRef.update(
                mapOf(
                    "status" to SupportTicketStatus.RESOLVED.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).awaitSupportTask()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun syncStaffSupportTickets(
        tickets: List<CloudSupportTicket>,
        authorizedStaffEmails: List<String>
    ): Result<Unit> {
        val user = auth.currentUser ?: return Result.failure(IllegalStateException("Admin sign-in required."))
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

        var lastPath = "staffSupportTickets"
        return try {
            for (ticket in tickets) {
                val tId = ticket.id
                if (!validIdRegex.matches(tId)) continue
                if (ticket.studentUid.isBlank()) continue

                val mirrorRef = db.collection("staffSupportTickets").document(tId)
                lastPath = mirrorRef.path
                val existingSnap = mirrorRef.get().awaitSupportTask()
                val existingObj = if (existingSnap.exists()) {
                    existingSnap.toObject(
                        CloudSupportTicket::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                } else {
                    null
                }

                val cleanChatList = ticket.chatMessages.map { it.take(580) }.takeLast(50)
                val unchanged = existingObj != null &&
                    existingObj.studentName == ticket.studentName.trim().ifBlank { "Student" }.take(80) &&
                    existingObj.studentEmail == ticket.studentEmail.trim().lowercase().take(160) &&
                    existingObj.studentPhone == ticket.studentPhone.trim().take(24) &&
                    existingObj.category == ticket.category.trim().ifBlank { "General Query" }.take(60) &&
                    existingObj.subject == ticket.subject.trim().take(120) &&
                    existingObj.message == ticket.message.trim().take(1500) &&
                    existingObj.status == SupportTicketStatus.fromRaw(ticket.status).name &&
                    existingObj.replyText == ticket.replyText.trim().take(1500) &&
                    existingObj.repliedByName == ticket.repliedByName.trim().take(80) &&
                    existingObj.repliedByRole == ticket.repliedByRole.trim().take(32) &&
                    existingObj.repliedByEmail == ticket.repliedByEmail.trim().lowercase().take(160) &&
                    existingObj.chatMessages == cleanChatList &&
                    existingObj.authorizedStaffEmails == cleanStaffEmails &&
                    existingObj.syncedByUid == adminUid

                if (unchanged) continue

                val mutableFields = mapOf<String, Any>(
                    "studentName" to ticket.studentName.trim().ifBlank { "Student" }.take(80),
                    "studentEmail" to ticket.studentEmail.trim().lowercase().take(160),
                    "studentPhone" to ticket.studentPhone.trim().take(24),
                    "category" to ticket.category.trim().ifBlank { "General Query" }.take(60),
                    "subject" to ticket.subject.trim().take(120),
                    "message" to ticket.message.trim().take(1500),
                    "status" to SupportTicketStatus.fromRaw(ticket.status).name,
                    "replyText" to ticket.replyText.trim().take(1500),
                    "repliedByName" to ticket.repliedByName.trim().take(80),
                    "repliedByRole" to ticket.repliedByRole.trim().take(32),
                    "repliedByEmail" to ticket.repliedByEmail.trim().lowercase().take(160),
                    "chatMessages" to cleanChatList,
                    "authorizedStaffEmails" to cleanStaffEmails,
                    "syncedByUid" to adminUid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (existingSnap.exists()) {
                    mirrorRef.update(mutableFields).awaitSupportTask()
                } else {
                    val createFields = mutableFields.toMutableMap().apply {
                        put("studentUid", ticket.studentUid.take(128))
                        put("createdAt", FieldValue.serverTimestamp())
                    }
                    mirrorRef.set(createFields).awaitSupportTask()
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
}
