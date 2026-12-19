package com.example.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "guest_conversations")
data class GuestConversationEntity(
    @PrimaryKey val id: String,
    val title: String,
    val toolType: String,
    val preview: String,
    val messageCount: Int,
    val createdAtMillis: Long,
    val updatedAtMillis: Long
)

@Entity(tableName = "guest_messages")
data class GuestMessageEntity(
    @PrimaryKey val id: String,
    val conversationId: String,
    val role: String,
    val content: String,
    val hasAttachment: Boolean,
    val attachmentLabel: String?,
    val errorFlag: Boolean,
    val createdAtMillis: Long
)

@Dao
interface GuestHistoryDao {
    @Query("SELECT * FROM guest_conversations ORDER BY updatedAtMillis DESC")
    fun observeConversations(): Flow<List<GuestConversationEntity>>

    @Query("SELECT * FROM guest_conversations WHERE id = :id LIMIT 1")
    suspend fun getConversation(id: String): GuestConversationEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertConversation(entity: GuestConversationEntity)

    @Query("UPDATE guest_conversations SET title = :title, updatedAtMillis = :updatedAt WHERE id = :id")
    suspend fun renameConversation(id: String, title: String, updatedAt: Long)

    @Query("DELETE FROM guest_conversations WHERE id = :id")
    suspend fun deleteConversation(id: String)

    @Query("DELETE FROM guest_conversations")
    suspend fun deleteAllConversations()

    @Query("SELECT * FROM guest_messages WHERE conversationId = :conversationId ORDER BY createdAtMillis ASC")
    fun observeMessages(conversationId: String): Flow<List<GuestMessageEntity>>

    @Query("SELECT * FROM guest_messages WHERE conversationId = :conversationId ORDER BY createdAtMillis ASC")
    suspend fun getMessagesOnce(conversationId: String): List<GuestMessageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMessage(entity: GuestMessageEntity)

    @Query("DELETE FROM guest_messages WHERE conversationId = :conversationId")
    suspend fun deleteMessagesForConversation(conversationId: String)

    @Query("DELETE FROM guest_messages")
    suspend fun deleteAllMessages()
}

@Database(
    entities = [GuestConversationEntity::class, GuestMessageEntity::class],
    version = 1,
    exportSchema = false
)
abstract class GuestLocalDatabase : RoomDatabase() {
    abstract fun guestHistoryDao(): GuestHistoryDao

    companion object {
        @Volatile
        private var instance: GuestLocalDatabase? = null

        fun getInstance(context: Context): GuestLocalDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    GuestLocalDatabase::class.java,
                    "bondhu_guest_history.db"
                ).fallbackToDestructiveMigration().build().also { instance = it }
            }
        }
    }
}
