package com.example.model

import androidx.annotation.DrawableRes
import androidx.room.Entity
import androidx.room.PrimaryKey

const val MAX_BATCHES_PER_STUDENT = 2

enum class AppPortal(val label: String) {
    STUDENT("Student"),
    TEACHER("Teacher"),
    STAFF("Staff"),
    BATCH_MANAGER("Batch Manager"),
    STUDENT_DATA("Student Data"),
    ADMIN("Admin")
}

enum class StaffRole(
    val label: String,
    val shortLabel: String,
    val canTeach: Boolean,
    val hasStaffAccess: Boolean,
    val isBatchManager: Boolean = false,
    val canViewStudentDataOnly: Boolean = false
) {
    TEACHER("Teacher", "Teacher", canTeach = true, hasStaffAccess = false),
    STAFF("Staff", "Staff", canTeach = false, hasStaffAccess = true),
    TEACHER_AND_STAFF("Teacher + Staff", "Both", canTeach = true, hasStaffAccess = true),
    BATCH_MANAGER("Batch Manager", "Manager", canTeach = false, hasStaffAccess = false, isBatchManager = true),
    STUDENT_DATA_VIEWER("Student Data Viewer", "Data Viewer", canTeach = false, hasStaffAccess = false, canViewStudentDataOnly = true),
    INACTIVE("Inactive", "Inactive", canTeach = false, hasStaffAccess = false);

    companion object {
        fun fromRaw(raw: String?): StaffRole =
            entries.firstOrNull { it.name == raw } ?: TEACHER
    }
}

enum class BatchAccessMode(val label: String) {
    OPEN("Open"),
    APPROVAL_REQUIRED("Approval Needed"),
    LOCKED("Locked");

    companion object {
        fun fromRaw(raw: String?): BatchAccessMode =
            entries.firstOrNull { it.name == raw } ?: OPEN
    }
}

enum class AccessRequestStatus(val label: String) {
    PENDING("Pending"),
    APPROVED("Approved"),
    REJECTED("Rejected");

    companion object {
        fun fromRaw(raw: String?): AccessRequestStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING
    }
}

enum class ExamGoal(val label: String, val shortLabel: String, val tagline: String) {
    IIT_JEE("IIT JEE", "JEE", "Engineering Entrance • Main & Advanced"),
    NEET("NEET UG", "NEET", "Medical Entrance • NCERT & PYQs"),
    UPSC("UPSC CSE", "UPSC", "Civil Services • Prelims & Mains"),
    BOARDS_10("Class 10 Boards", "10th", "CBSE & State Board Foundation"),
    BOARDS_12("Class 12 Boards", "12th", "Boards + CUET Complete Prep");

    companion object {
        fun fromRaw(raw: String?): ExamGoal =
            entries.firstOrNull { it.name == raw } ?: IIT_JEE
    }
}

enum class EnrollmentStatus {
    ACTIVE,
    COMPLETED;

    companion object {
        fun fromRaw(raw: String?): EnrollmentStatus =
            entries.firstOrNull { it.name == raw } ?: ACTIVE
    }
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

@Entity(tableName = "student_profile")
data class StudentProfile(
    @PrimaryKey val id: String = "local_student",
    val displayName: String = "Champion",
    val phoneNumber: String = "",
    val address: String = "",
    val examGoal: String = ExamGoal.IIT_JEE.name,
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "batch_enrollments")
data class BatchEnrollment(
    @PrimaryKey val batchId: String,
    val batchTitle: String,
    val examCategory: String,
    val status: String = EnrollmentStatus.ACTIVE.name,
    val rollNumber: String = "",
    val createdAtMillis: Long = System.currentTimeMillis()
)

fun batchPrefixCode(batchTitle: String): String {
    val letters = batchTitle.uppercase().filter { it.isLetterOrDigit() }
    return letters.take(3).padEnd(3, 'X')
}

fun formatBatchRollNumber(batchTitle: String, sequence: Long): String {
    val seq = sequence.coerceAtLeast(1L)
    return "KS-${batchPrefixCode(batchTitle)}-${seq.toString().padStart(4, '0')}"
}

fun encodeBatchRollEntry(batchId: String, batchTitle: String, rollNumber: String): String {
    val cleanId = batchId.replace("|", " ").trim().take(48)
    val cleanTitle = batchTitle.replace("|", " ").trim().take(80)
    val cleanRoll = rollNumber.replace("|", " ").trim().take(36)
    return "$cleanId|$cleanTitle|$cleanRoll"
}

data class BatchRollDisplay(
    val batchId: String,
    val batchTitle: String,
    val rollNumber: String
)

fun decodeBatchRollEntry(raw: String): BatchRollDisplay? {
    val parts = raw.split("|")
    return when {
        parts.size >= 3 -> BatchRollDisplay(
            batchId = parts[0].trim(),
            batchTitle = parts[1].trim(),
            rollNumber = parts[2].trim()
        ).takeIf { it.rollNumber.isNotEmpty() }
        parts.size == 2 -> BatchRollDisplay(
            batchId = "",
            batchTitle = parts[0].trim(),
            rollNumber = parts[1].trim()
        ).takeIf { it.rollNumber.isNotEmpty() }
        raw.isNotBlank() -> BatchRollDisplay("", "", raw.trim())
        else -> null
    }
}

@Entity(tableName = "lecture_progress")
data class LectureProgress(
    @PrimaryKey val lectureId: String,
    val batchId: String,
    val completed: Boolean = false,
    val bookmarked: Boolean = false,
    val watchedSeconds: Long = 0L,
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "quiz_attempts")
data class QuizAttempt(
    @PrimaryKey val id: String,
    val quizId: String,
    val quizTitle: String,
    val subject: String,
    val score: Long,
    val maxScore: Long,
    val correctCount: Long,
    val totalQuestions: Long,
    val timeSpentSeconds: Long,
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "study_notes")
data class StudyNote(
    @PrimaryKey val id: String,
    val title: String,
    val content: String,
    val subject: String = "Physics",
    val resolved: Boolean = false,
    val teacherReply: String = "",
    val answeredBy: String = "",
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "batch_access_policies")
data class BatchAccessPolicyEntity(
    @PrimaryKey val batchId: String,
    val accessMode: String = BatchAccessMode.OPEN.name,
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "batch_access_requests")
data class BatchAccessRequestEntity(
    @PrimaryKey val id: String,
    val batchId: String,
    val batchTitle: String,
    val studentName: String,
    val status: String = AccessRequestStatus.PENDING.name,
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "custom_batches")
data class CustomBatchEntity(
    @PrimaryKey val id: String,
    val title: String,
    val subtitle: String,
    val examGoalName: String,
    val startDate: String,
    val priceTag: String,
    val subjectsCsv: String,
    val facultyName: String,
    val facultySubject: String,
    val coverImageUri: String = "",
    val isTrending: Boolean = false,
    val tagLabel: String = "COURSE",
    val batchManagerName: String = "",
    val batchManagerEmail: String = "",
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "custom_lectures")
data class CustomLectureEntity(
    @PrimaryKey val id: String,
    val batchId: String,
    val title: String,
    val subject: String,
    val instructor: String,
    val durationMinutes: Int,
    val isDemoFree: Boolean,
    val summary: String,
    val formula: String,
    val isRecordedFromLive: Boolean = false,
    val sourceLiveSessionId: String = "",
    val videoUrl: String = "",
    val createdAtMillis: Long = System.currentTimeMillis()
)

enum class LiveSessionStatus(val label: String) {
    LIVE("LIVE"),
    ENDED("ENDED");

    companion object {
        fun fromRaw(raw: String?): LiveSessionStatus =
            entries.firstOrNull { it.name == raw } ?: LIVE
    }
}

@Entity(tableName = "live_sessions")
data class LiveSessionEntity(
    @PrimaryKey val id: String,
    val batchId: String,
    val batchTitle: String,
    val title: String,
    val subject: String,
    val teacherId: String,
    val teacherName: String,
    val boardNote: String,
    val boardFormula: String,
    val isDemoFree: Boolean = true,
    val recordingEnabled: Boolean = true,
    val recordingPublished: Boolean = false,
    val recordedLectureId: String = "",
    val status: String = LiveSessionStatus.LIVE.name,
    val startedAtMillis: Long = System.currentTimeMillis(),
    val endedAtMillis: Long = 0L,
    val videoUrl: String = ""
)

@Entity(tableName = "live_chat_messages")
data class LiveChatMessageEntity(
    @PrimaryKey val id: String,
    val sessionId: String,
    val senderName: String,
    val senderRole: String,
    val message: String,
    val isDoubt: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis()
)

enum class PaymentStatus(val label: String) {
    CREATED("Order Created"),
    VERIFICATION_PENDING("Verifying"),
    SUCCESS("Paid"),
    FAILED("Failed");

    companion object {
        fun fromRaw(raw: String?): PaymentStatus =
            entries.firstOrNull { it.name == raw } ?: CREATED
    }
}

@Entity(tableName = "payment_transactions")
data class PaymentTransactionEntity(
    @PrimaryKey val id: String,
    val batchId: String,
    val batchTitle: String,
    val amountPaise: Long,
    val currency: String = "INR",
    val orderId: String,
    val paymentId: String,
    val status: String,
    val message: String,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val userUid: String = ""
)

fun parsePriceToPaise(priceTag: String): Long {
    if (priceTag.contains("free", ignoreCase = true)) return 0L
    val digits = priceTag.filter { it.isDigit() }
    val rupees = digits.toLongOrNull() ?: 0L
    return (rupees * 100L).coerceAtLeast(0L)
}

@Entity(tableName = "gateway_config")
data class GatewayConfigEntity(
    @PrimaryKey val id: String = "master_gateway",
    val publicKeyId: String = "",
    val backendBaseUrl: String = "",
    val webhookEndpointHint: String = "/api/payments/verify",
    val serverSecretNote: String = "Stored securely on backend server only",
    val updatedBy: String = "Master Admin",
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "custom_quizzes")
data class CustomQuizEntity(
    @PrimaryKey val id: String,
    val title: String,
    val subject: String,
    val examGoalName: String,
    val durationMinutes: Int,
    val questionPrompt: String,
    val optionA: String,
    val optionB: String,
    val optionC: String,
    val optionD: String,
    val correctIndex: Int,
    val explanation: String,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val questionsJson: String = "",
    val marksPerCorrect: Int = 4,
    val negativeMark: Int = 1,
    val difficulty: String = "Test Series",
    val createdByRole: String = "Teacher",
    val isUniversal: Boolean = false,
    val targetBatchId: String = "",
    val targetBatchTitle: String = ""
)

@Entity(tableName = "team_members")
data class TeamMemberEntity(
    @PrimaryKey val id: String,
    val name: String,
    val handle: String,
    val subjectOrDept: String,
    val role: String = StaffRole.TEACHER.name,
    val managedBatchId: String = "",
    val managedBatchTitle: String = "",
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "teacher_batch_access")
data class TeacherBatchAccessEntity(
    @PrimaryKey val id: String,
    val teacherId: String,
    val batchId: String,
    val assignedSubject: String,
    val assignedBy: String = "Admin",
    val createdAtMillis: Long = System.currentTimeMillis()
)

data class FacultyMember(
    val name: String,
    val subject: String,
    val experience: String
)

data class LectureTimestamp(
    val label: String,
    val seconds: Int
)

data class Lecture(
    val id: String,
    val batchId: String,
    val title: String,
    val subject: String,
    val instructor: String,
    val durationSeconds: Int,
    val isDemoFree: Boolean,
    val summaryPoints: List<String>,
    val keyFormulas: List<String>,
    val timestamps: List<LectureTimestamp>,
    val isRecordedFromLive: Boolean = false,
    val sourceLiveSessionId: String? = null,
    val videoUrl: String = ""
)

data class Batch(
    val id: String,
    val title: String,
    val subtitle: String,
    val examGoal: ExamGoal,
    val startDate: String,
    val priceTag: String,
    val originalPriceTag: String,
    val tagLabel: String,
    @DrawableRes val bannerRes: Int,
    val faculty: List<FacultyMember>,
    val subjects: List<String>,
    val totalLecturesLabel: String,
    val lectures: List<Lecture>,
    val coverImageUri: String = "",
    val isTrending: Boolean = false,
    val batchManagerName: String = "",
    val batchManagerEmail: String = ""
)

data class QuizQuestion(
    val id: String,
    val prompt: String,
    val options: List<String>,
    val correctIndex: Int,
    val explanation: String
)

data class DraftTestQuestion(
    val prompt: String,
    val optionA: String,
    val optionB: String,
    val optionC: String,
    val optionD: String,
    val correctIndex: Int,
    val explanation: String
)

data class Quiz(
    val id: String,
    val title: String,
    val subject: String,
    val examGoal: ExamGoal,
    val durationMinutes: Int,
    val marksPerCorrect: Int,
    val negativeMark: Int,
    val difficulty: String,
    val questions: List<QuizQuestion>,
    val createdByRole: String = "",
    val isUniversal: Boolean = false,
    val targetBatchId: String = "",
    val targetBatchTitle: String = ""
)
