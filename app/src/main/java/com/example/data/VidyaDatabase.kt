package com.example.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.model.BatchAccessPolicyEntity
import com.example.model.BatchAccessRequestEntity
import com.example.model.BatchEnrollment
import com.example.model.CustomBatchEntity
import com.example.model.CustomLectureEntity
import com.example.model.CustomQuizEntity
import com.example.model.GatewayConfigEntity
import com.example.model.LectureProgress
import com.example.model.LiveChatMessageEntity
import com.example.model.LiveSessionEntity
import com.example.model.PaymentTransactionEntity
import com.example.model.QuizAttempt
import com.example.model.StudentProfile
import com.example.model.StudyNote
import com.example.model.TeacherBatchAccessEntity
import com.example.model.TeamMemberEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface StudentProfileDao {
    @Query("SELECT * FROM student_profile WHERE id = 'local_student' LIMIT 1")
    fun observeProfile(): Flow<StudentProfile?>

    @Query("SELECT * FROM student_profile WHERE id = 'local_student' LIMIT 1")
    suspend fun getProfileOnce(): StudentProfile?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProfile(profile: StudentProfile)

    @Query("DELETE FROM student_profile")
    suspend fun clearProfile()
}

@Dao
interface BatchEnrollmentDao {
    @Query("SELECT * FROM batch_enrollments ORDER BY createdAtMillis DESC")
    fun observeEnrollments(): Flow<List<BatchEnrollment>>

    @Query("SELECT COUNT(*) FROM batch_enrollments")
    suspend fun getEnrollmentCount(): Int

    @Query("SELECT * FROM batch_enrollments WHERE batchId = :batchId LIMIT 1")
    suspend fun getEnrollment(batchId: String): BatchEnrollment?

    @Query("SELECT * FROM batch_enrollments ORDER BY createdAtMillis DESC")
    suspend fun getAllEnrollmentsOnce(): List<BatchEnrollment>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEnrollment(enrollment: BatchEnrollment)

    @Query("UPDATE batch_enrollments SET rollNumber = :rollNumber WHERE batchId = :batchId")
    suspend fun updateRollNumber(batchId: String, rollNumber: String)

    @Query("DELETE FROM batch_enrollments WHERE batchId = :batchId")
    suspend fun deleteByBatchId(batchId: String)

    @Query("DELETE FROM batch_enrollments")
    suspend fun clearEnrollments()
}

@Dao
interface LectureProgressDao {
    @Query("SELECT * FROM lecture_progress")
    fun observeProgress(): Flow<List<LectureProgress>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProgress(progress: LectureProgress)

    @Query("DELETE FROM lecture_progress")
    suspend fun clearProgress()
}

@Dao
interface QuizAttemptDao {
    @Query("SELECT * FROM quiz_attempts ORDER BY createdAtMillis DESC")
    fun observeAttempts(): Flow<List<QuizAttempt>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAttempt(attempt: QuizAttempt)

    @Query("DELETE FROM quiz_attempts")
    suspend fun clearAttempts()
}

@Dao
interface StudyNoteDao {
    @Query("SELECT * FROM study_notes ORDER BY updatedAtMillis DESC")
    fun observeNotes(): Flow<List<StudyNote>>

    @Query("SELECT * FROM study_notes WHERE id = :noteId LIMIT 1")
    suspend fun getNoteById(noteId: String): StudyNote?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertNote(note: StudyNote)

    @Query("DELETE FROM study_notes WHERE id = :noteId")
    suspend fun deleteNoteById(noteId: String)

    @Query("DELETE FROM study_notes")
    suspend fun clearNotes()
}

@Dao
interface BatchAccessDao {
    @Query("SELECT * FROM batch_access_policies")
    fun observePolicies(): Flow<List<BatchAccessPolicyEntity>>

    @Query("SELECT * FROM batch_access_policies WHERE batchId = :batchId LIMIT 1")
    suspend fun getPolicy(batchId: String): BatchAccessPolicyEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPolicy(policy: BatchAccessPolicyEntity)

    @Query("SELECT * FROM batch_access_requests ORDER BY createdAtMillis DESC")
    fun observeRequests(): Flow<List<BatchAccessRequestEntity>>

    @Query("SELECT * FROM batch_access_requests WHERE batchId = :batchId AND status = 'PENDING' LIMIT 1")
    suspend fun getPendingRequestForBatch(batchId: String): BatchAccessRequestEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRequest(request: BatchAccessRequestEntity)
}

@Dao
interface CustomContentDao {
    @Query("SELECT * FROM custom_batches ORDER BY createdAtMillis DESC")
    fun observeCustomBatches(): Flow<List<CustomBatchEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCustomBatch(batch: CustomBatchEntity)

    @Query("DELETE FROM custom_batches WHERE id = :batchId")
    suspend fun deleteCustomBatch(batchId: String)

    @Query("UPDATE custom_batches SET isTrending = :isTrending, tagLabel = :tagLabel WHERE id = :batchId")
    suspend fun updateCustomBatchTrending(batchId: String, isTrending: Boolean, tagLabel: String)

    @Query("SELECT * FROM custom_lectures ORDER BY createdAtMillis DESC")
    fun observeCustomLectures(): Flow<List<CustomLectureEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCustomLecture(lecture: CustomLectureEntity)

    @Query("DELETE FROM custom_lectures WHERE id = :lectureId")
    suspend fun deleteCustomLecture(lectureId: String)

    @Query("SELECT * FROM custom_quizzes ORDER BY createdAtMillis DESC")
    fun observeCustomQuizzes(): Flow<List<CustomQuizEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCustomQuiz(quiz: CustomQuizEntity)

    @Query("DELETE FROM custom_quizzes WHERE id = :quizId")
    suspend fun deleteCustomQuiz(quizId: String)
}

@Dao
interface LiveClassroomDao {
    @Query("SELECT * FROM live_sessions ORDER BY startedAtMillis DESC")
    fun observeLiveSessions(): Flow<List<LiveSessionEntity>>

    @Query("SELECT COUNT(*) FROM live_sessions")
    suspend fun getLiveSessionCount(): Int

    @Query("SELECT * FROM live_sessions WHERE id = :sessionId LIMIT 1")
    suspend fun getLiveSession(sessionId: String): LiveSessionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLiveSession(session: LiveSessionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLiveSessions(sessions: List<LiveSessionEntity>)

    @Query("SELECT * FROM live_chat_messages WHERE sessionId = :sessionId ORDER BY createdAtMillis ASC")
    fun observeChatForSession(sessionId: String): Flow<List<LiveChatMessageEntity>>

    @Query("SELECT * FROM live_chat_messages ORDER BY createdAtMillis ASC")
    fun observeAllChatMessages(): Flow<List<LiveChatMessageEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertChatMessage(message: LiveChatMessageEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertChatMessages(messages: List<LiveChatMessageEntity>)
}

@Dao
interface TeamAccessDao {
    @Query("SELECT * FROM team_members ORDER BY updatedAtMillis DESC")
    fun observeTeamMembers(): Flow<List<TeamMemberEntity>>

    @Query("SELECT COUNT(*) FROM team_members")
    suspend fun getTeamMemberCount(): Int

    @Query("SELECT * FROM team_members WHERE id = :id LIMIT 1")
    suspend fun getTeamMember(id: String): TeamMemberEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTeamMember(member: TeamMemberEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTeamMembers(members: List<TeamMemberEntity>)

    @Query("DELETE FROM team_members WHERE id = :id")
    suspend fun deleteTeamMember(id: String)

    @Query("SELECT * FROM teacher_batch_access ORDER BY createdAtMillis DESC")
    fun observeTeacherBatchAccess(): Flow<List<TeacherBatchAccessEntity>>

    @Query("SELECT * FROM teacher_batch_access WHERE teacherId = :teacherId AND batchId = :batchId LIMIT 1")
    suspend fun getTeacherBatchAccess(teacherId: String, batchId: String): TeacherBatchAccessEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTeacherBatchAccess(access: TeacherBatchAccessEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTeacherBatchAccessList(list: List<TeacherBatchAccessEntity>)

    @Query("DELETE FROM teacher_batch_access WHERE teacherId = :teacherId AND batchId = :batchId")
    suspend fun deleteTeacherBatchAccess(teacherId: String, batchId: String)

    @Query("DELETE FROM teacher_batch_access WHERE teacherId = :teacherId")
    suspend fun deleteAllAccessForTeacher(teacherId: String)
}

@Dao
interface PaymentTransactionDao {
    @Query("SELECT * FROM payment_transactions ORDER BY createdAtMillis DESC")
    fun observeTransactions(): Flow<List<PaymentTransactionEntity>>

    @Query("SELECT * FROM payment_transactions WHERE userUid = :userUid ORDER BY createdAtMillis DESC")
    fun observeTransactionsForUser(userUid: String): Flow<List<PaymentTransactionEntity>>

    @Query("SELECT * FROM payment_transactions WHERE orderId = :orderId ORDER BY createdAtMillis DESC LIMIT 1")
    suspend fun getTransactionByOrderId(orderId: String): PaymentTransactionEntity?

    @Query("SELECT * FROM payment_transactions WHERE status = 'CREATED' ORDER BY createdAtMillis DESC LIMIT 1")
    suspend fun getLatestCreatedTransaction(): PaymentTransactionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTransaction(tx: PaymentTransactionEntity)

    @Query("DELETE FROM payment_transactions")
    suspend fun clearTransactions()
}

@Dao
interface GatewayConfigDao {
    @Query("SELECT * FROM gateway_config WHERE id = 'master_gateway' LIMIT 1")
    fun observeConfig(): Flow<GatewayConfigEntity?>

    @Query("SELECT * FROM gateway_config WHERE id = 'master_gateway' LIMIT 1")
    suspend fun getConfigOnce(): GatewayConfigEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertConfig(config: GatewayConfigEntity)

    @Query("DELETE FROM gateway_config WHERE id = 'master_gateway'")
    suspend fun clearConfig()
}

@Database(
    entities = [
        StudentProfile::class,
        BatchEnrollment::class,
        LectureProgress::class,
        QuizAttempt::class,
        StudyNote::class,
        BatchAccessPolicyEntity::class,
        BatchAccessRequestEntity::class,
        CustomBatchEntity::class,
        CustomLectureEntity::class,
        CustomQuizEntity::class,
        TeamMemberEntity::class,
        TeacherBatchAccessEntity::class,
        LiveSessionEntity::class,
        LiveChatMessageEntity::class,
        PaymentTransactionEntity::class,
        GatewayConfigEntity::class
    ],
    version = 15,
    exportSchema = false
)
abstract class VidyaDatabase : RoomDatabase() {
    abstract fun profileDao(): StudentProfileDao
    abstract fun enrollmentDao(): BatchEnrollmentDao
    abstract fun lectureProgressDao(): LectureProgressDao
    abstract fun quizAttemptDao(): QuizAttemptDao
    abstract fun studyNoteDao(): StudyNoteDao
    abstract fun batchAccessDao(): BatchAccessDao
    abstract fun customContentDao(): CustomContentDao
    abstract fun teamAccessDao(): TeamAccessDao
    abstract fun liveClassroomDao(): LiveClassroomDao
    abstract fun paymentTransactionDao(): PaymentTransactionDao
    abstract fun gatewayConfigDao(): GatewayConfigDao

    companion object {
        @Volatile
        private var INSTANCE: VidyaDatabase? = null

        private val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE custom_quizzes ADD COLUMN questionsJson TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE custom_quizzes ADD COLUMN marksPerCorrect INTEGER NOT NULL DEFAULT 4")
                db.execSQL("ALTER TABLE custom_quizzes ADD COLUMN negativeMark INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE custom_quizzes ADD COLUMN difficulty TEXT NOT NULL DEFAULT 'Test Series'")
                db.execSQL("ALTER TABLE custom_quizzes ADD COLUMN createdByRole TEXT NOT NULL DEFAULT 'Teacher'")
            }
        }

        private val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE student_profile ADD COLUMN phoneNumber TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE student_profile ADD COLUMN address TEXT NOT NULL DEFAULT ''")
            }
        }

        private val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE custom_batches ADD COLUMN coverImageUri TEXT NOT NULL DEFAULT ''")
            }
        }

        private val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE custom_batches ADD COLUMN isTrending INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE custom_batches ADD COLUMN tagLabel TEXT NOT NULL DEFAULT 'COURSE'")
            }
        }

        private val MIGRATION_10_11 = object : Migration(10, 11) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE custom_quizzes ADD COLUMN isUniversal INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE custom_quizzes ADD COLUMN targetBatchId TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE custom_quizzes ADD COLUMN targetBatchTitle TEXT NOT NULL DEFAULT ''")
            }
        }

        private val MIGRATION_11_12 = object : Migration(11, 12) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE custom_batches ADD COLUMN batchManagerName TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE custom_batches ADD COLUMN batchManagerEmail TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE team_members ADD COLUMN managedBatchId TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE team_members ADD COLUMN managedBatchTitle TEXT NOT NULL DEFAULT ''")
            }
        }

        private val MIGRATION_12_13 = object : Migration(12, 13) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE batch_enrollments ADD COLUMN rollNumber TEXT NOT NULL DEFAULT ''")
            }
        }

        private val MIGRATION_13_14 = object : Migration(13, 14) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE custom_lectures ADD COLUMN videoUrl TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE live_sessions ADD COLUMN videoUrl TEXT NOT NULL DEFAULT ''")
            }
        }

        private val MIGRATION_14_15 = object : Migration(14, 15) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE payment_transactions ADD COLUMN userUid TEXT NOT NULL DEFAULT ''")
            }
        }

        fun getInstance(context: Context): VidyaDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    VidyaDatabase::class.java,
                    "vidyawallah_local.db"
                )
                    .addMigrations(
                        MIGRATION_6_7,
                        MIGRATION_7_8,
                        MIGRATION_8_9,
                        MIGRATION_9_10,
                        MIGRATION_10_11,
                        MIGRATION_11_12,
                        MIGRATION_12_13,
                        MIGRATION_13_14,
                        MIGRATION_14_15
                    )
                    .fallbackToDestructiveMigration(true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
