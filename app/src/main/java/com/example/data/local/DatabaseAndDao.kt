package com.example.data.local

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Update
import com.example.data.model.CallSession
import com.example.data.model.ChatMessage
import com.example.data.model.FoodLog
import com.example.data.model.User
import kotlinx.coroutines.flow.Flow

@Dao
interface UserDao {
    @Query("SELECT * FROM users WHERE email = :email LIMIT 1")
    fun getUser(email: String): Flow<User?>

    @Query("SELECT * FROM users WHERE email = :email LIMIT 1")
    suspend fun getUserDirect(email: String): User?

    @Query("SELECT * FROM users")
    suspend fun getAllUsersDirect(): List<User>

    @Query("SELECT * FROM users WHERE role = 'DOCTOR'")
    fun getAllDoctors(): Flow<List<User>>

    @Query("SELECT * FROM users WHERE role = 'HOSPITAL'")
    fun getAllHospitals(): Flow<List<User>>

    @Query("UPDATE users SET isOnline = :isOnline WHERE email = :email")
    suspend fun updateOnlineStatus(email: String, isOnline: Boolean)


    @Query("SELECT * FROM users WHERE role = 'PATIENT'")
    fun getAllPatients(): Flow<List<User>>

    @Query("SELECT * FROM users WHERE role = 'DOCTOR'")
    suspend fun getAllDoctorsDirect(): List<User>

    @Query("SELECT * FROM users WHERE role = 'PATIENT'")
    suspend fun getAllPatientsDirect(): List<User>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertUser(user: User)

    @Update
    suspend fun updateUser(user: User)

    @Query("DELETE FROM users WHERE email = :email")
    suspend fun deleteUser(email: String)

    @Query("SELECT * FROM users WHERE role = 'ADMIN'")
    suspend fun getAllAdminsDirect(): List<User>

    @Query("DELETE FROM users WHERE role = 'ADMIN'")
    suspend fun deleteAllAdmins()

    @Query("DELETE FROM users WHERE role != 'ADMIN'")
    suspend fun deleteAllNonAdminUsers()
}

@Dao
interface FoodLogDao {
    @Query("SELECT * FROM food_logs WHERE patientEmail = :email ORDER BY timestamp DESC")
    fun getLogsForPatient(email: String): Flow<List<FoodLog>>

    @Query("SELECT * FROM food_logs WHERE patientEmail = :email ORDER BY timestamp DESC")
    suspend fun getLogsForPatientDirect(email: String): List<FoodLog>

    @Query("SELECT * FROM food_logs ORDER BY timestamp DESC")
    fun getAllLogs(): Flow<List<FoodLog>>

    @Query("SELECT * FROM food_logs")
    suspend fun getAllLogsDirect(): List<FoodLog>

    @Query("SELECT * FROM food_logs WHERE isSynced = 0 ORDER BY timestamp ASC")
    suspend fun getUnsyncedLogs(): List<FoodLog>

    @Query("UPDATE food_logs SET isSynced = 1 WHERE id = :id")
    suspend fun markLogAsSynced(id: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLog(log: FoodLog): Long

    @Query("DELETE FROM food_logs WHERE id = :id")
    suspend fun deleteLog(id: Long)

    @Query("DELETE FROM food_logs")
    suspend fun deleteAllFoodLogs()
}

@Dao
interface MessageDao {
    @Query("SELECT * FROM chat_messages WHERE (senderEmail = :user1 AND receiverEmail = :user2) OR (senderEmail = :user2 AND receiverEmail = :user1) ORDER BY timestamp ASC")
    fun getChatHistory(user1: String, user2: String): Flow<List<ChatMessage>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(message: ChatMessage)

    @Query("DELETE FROM chat_messages")
    suspend fun deleteAllChatMessages()
}

@Dao
interface CallDao {
    @Query("SELECT * FROM call_sessions")
    fun getAllCalls(): Flow<List<CallSession>>

    @Query("SELECT * FROM call_sessions WHERE doctorEmail = :email OR patientEmail = :email ORDER BY timestamp DESC")
    fun getCallSessionsForUser(email: String): Flow<List<CallSession>>

    @Query("SELECT * FROM call_sessions WHERE id = :id LIMIT 1")
    suspend fun getCallSessionDirect(id: Long): CallSession?

    @Query("SELECT * FROM call_sessions WHERE (doctorEmail = :email OR patientEmail = :email) AND status = 'ACTIVE' LIMIT 1")
    suspend fun getActiveCallForUserDirect(email: String): CallSession?

    @Query("SELECT * FROM call_sessions WHERE doctorEmail = :docEmail AND status = 'REQUESTED' AND id != :exceptId")
    suspend fun getPendingCallRequestsForDoctorDirect(docEmail: String, exceptId: Long): List<CallSession>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCallSession(session: CallSession): Long

    @Update
    suspend fun updateCallSession(session: CallSession)

    @Query("DELETE FROM call_sessions")
    suspend fun deleteAllCallSessions()
}

@Dao
interface AdminRequestDao {
    @Query("SELECT * FROM admin_requests ORDER BY timestamp DESC")
    fun getAllAdminRequests(): Flow<List<com.example.data.model.AdminRequest>>

    @Query("SELECT * FROM admin_requests")
    suspend fun getAllAdminRequestsDirect(): List<com.example.data.model.AdminRequest>

    @Query("SELECT * FROM admin_requests WHERE id = :id")
    suspend fun getAdminRequestDirect(id: Long): com.example.data.model.AdminRequest?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAdminRequest(request: com.example.data.model.AdminRequest)

    @Query("UPDATE admin_requests SET status = :status WHERE id = :id")
    suspend fun updateRequestStatus(id: Long, status: String)

    @Query("DELETE FROM admin_requests WHERE id = :id")
    suspend fun deleteAdminRequest(id: Long)

    @Query("DELETE FROM admin_requests")
    suspend fun deleteAllAdminRequests()
}

@Dao
interface ActivitySessionDao {
    @Query("SELECT * FROM activity_sessions")
    fun getAllActivitySessions(): kotlinx.coroutines.flow.Flow<List<com.example.data.model.ActivitySession>>
    @Query("SELECT * FROM activity_sessions ORDER BY timestamp DESC")
    suspend fun getAllActivitySessionsDirect(): List<com.example.data.model.ActivitySession>

    @Query("SELECT * FROM activity_sessions WHERE patientEmail = :email ORDER BY timestamp DESC")
    suspend fun getActivitySessionsForPatientDirect(email: String): List<com.example.data.model.ActivitySession>

    @Query("SELECT * FROM activity_sessions WHERE patientEmail = :email ORDER BY timestamp DESC")
    fun getActivitySessionsForPatient(email: String): Flow<List<com.example.data.model.ActivitySession>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertActivitySession(session: com.example.data.model.ActivitySession)

    @Query("DELETE FROM activity_sessions WHERE patientEmail = :email")
    suspend fun deleteActivitySessionsForPatient(email: String)
}

@Dao
interface ReminderDao {
    @Query("SELECT * FROM reminders WHERE patientEmail = :email ORDER BY timestamp DESC")
    fun getRemindersForPatient(email: String): kotlinx.coroutines.flow.Flow<List<com.example.data.model.Reminder>>

    @Query("SELECT * FROM reminders WHERE doctorEmail = :email ORDER BY timestamp DESC")
    fun getRemindersForDoctor(email: String): kotlinx.coroutines.flow.Flow<List<com.example.data.model.Reminder>>

    @Query("SELECT * FROM reminders WHERE id = :id LIMIT 1")
    suspend fun getReminderDirect(id: Long): com.example.data.model.Reminder?

    @Query("SELECT * FROM reminders ORDER BY timestamp DESC")
    suspend fun getAllRemindersDirect(): List<com.example.data.model.Reminder>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReminder(reminder: com.example.data.model.Reminder): Long

    @Query("DELETE FROM reminders")
    suspend fun deleteAllReminders()
}

@Dao
interface NutritionDao {
    @Query("SELECT * FROM nutrition_db")
    fun getAllItems(): Flow<List<com.example.data.model.NutritionItem>>
    @Query("SELECT * FROM nutrition_db")
    suspend fun getAllItemsDirect(): List<com.example.data.model.NutritionItem>
    @Query("SELECT * FROM nutrition_db WHERE name = :name LIMIT 1")
    suspend fun getItemDirect(name: String): com.example.data.model.NutritionItem?
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertItem(item: com.example.data.model.NutritionItem)
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertItems(items: List<com.example.data.model.NutritionItem>)
    @Query("DELETE FROM nutrition_db")
    suspend fun deleteAllItems()
}

@Dao
interface HealthMetricDao {
    @Query("SELECT * FROM health_metrics WHERE patientEmail = :email ORDER BY date DESC")
    fun getMetricsForPatient(email: String): Flow<List<com.example.data.model.HealthMetric>>
    @Query("SELECT * FROM health_metrics WHERE patientEmail = :email ORDER BY date DESC")
    suspend fun getMetricsForPatientDirect(email: String): List<com.example.data.model.HealthMetric>
    @Query("SELECT * FROM health_metrics ORDER BY date DESC")
    suspend fun getAllMetricsDirect(): List<com.example.data.model.HealthMetric>
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMetric(metric: com.example.data.model.HealthMetric): Long
}

@Dao
interface BloodSugarDao {
    @Query("SELECT * FROM blood_sugar_logs WHERE patientEmail = :email ORDER BY timestamp DESC")
    fun getLogsForPatient(email: String): Flow<List<com.example.data.model.BloodSugarLog>>

    @Query("SELECT * FROM blood_sugar_logs WHERE patientEmail = :email ORDER BY timestamp ASC")
    suspend fun getLogsForPatientDirect(email: String): List<com.example.data.model.BloodSugarLog>

    @Query("SELECT * FROM blood_sugar_logs ORDER BY timestamp DESC")
    fun getAllLogs(): Flow<List<com.example.data.model.BloodSugarLog>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLog(log: com.example.data.model.BloodSugarLog): Long

    @Delete
    suspend fun deleteLog(log: com.example.data.model.BloodSugarLog)
}

@Database(entities = [User::class, FoodLog::class, ChatMessage::class, CallSession::class, com.example.data.model.AdminRequest::class, com.example.data.model.ActivitySession::class, com.example.data.model.Reminder::class, com.example.data.model.NutritionItem::class, com.example.data.model.HealthMetric::class, com.example.data.model.BloodSugarLog::class], version = 15, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun userDao(): UserDao
    abstract fun foodLogDao(): FoodLogDao
    abstract fun messageDao(): MessageDao
    abstract fun callDao(): CallDao
    abstract fun adminRequestDao(): AdminRequestDao
    abstract fun activitySessionDao(): ActivitySessionDao
    abstract fun reminderDao(): ReminderDao
    abstract fun nutritionDao(): NutritionDao
    abstract fun healthMetricDao(): HealthMetricDao
    abstract fun bloodSugarDao(): BloodSugarDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: android.content.Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = androidx.room.Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "nutrimonitor_db"
                )
                .fallbackToDestructiveMigration()
                .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
