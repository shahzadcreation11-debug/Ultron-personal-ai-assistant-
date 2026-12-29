package com.example.data

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "conversations")
data class ConversationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val mode: String = "chat",
    val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "messages")
data class MessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val conversationId: Long,
    val role: String,
    val text: String,
    val attachmentUri: String? = null,
    val attachmentName: String? = null,
    val isPlaceholderAi: Boolean = false,
    val detectedIntentsCsv: String = "",
    val timestamp: Long = System.currentTimeMillis(),
)

@Entity(tableName = "memories")
data class MemoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val content: String,
    val category: String = "Preference",
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "quick_contacts")
data class QuickContactEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val phone: String,
)

@Entity(tableName = "connected_apps")
data class ConnectedAppEntity(
    @PrimaryKey val id: String,
    val name: String,
    val packageName: String,
    val fallbackUrl: String,
    val category: String,
    val isConnected: Boolean,
    val isCustom: Boolean = false,
    val iconKey: String,
)

@Dao
interface UltronDao {
    @Query("SELECT * FROM conversations ORDER BY updatedAt DESC")
    fun observeConversations(): Flow<List<ConversationEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertConversation(conversation: ConversationEntity): Long

    @Query("UPDATE conversations SET title = :title, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateConversationTitle(id: Long, title: String, updatedAt: Long = System.currentTimeMillis())

    @Query("UPDATE conversations SET updatedAt = :updatedAt WHERE id = :id")
    suspend fun touchConversation(id: Long, updatedAt: Long = System.currentTimeMillis())

    @Query("DELETE FROM messages WHERE conversationId = :conversationId")
    suspend fun deleteMessagesForConversation(conversationId: Long)

    @Query("DELETE FROM conversations WHERE id = :id")
    suspend fun deleteConversation(id: Long)

    @Query("SELECT * FROM messages WHERE conversationId = :conversationId ORDER BY timestamp ASC, id ASC")
    fun observeMessages(conversationId: Long): Flow<List<MessageEntity>>

    @Query("SELECT * FROM messages WHERE conversationId = :conversationId ORDER BY timestamp ASC, id ASC")
    suspend fun getMessagesOnce(conversationId: Long): List<MessageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(message: MessageEntity): Long

    @Query("UPDATE messages SET text = :text, isPlaceholderAi = :isPlaceholder WHERE id = :id")
    suspend fun updateMessageText(id: Long, text: String, isPlaceholder: Boolean)

    @Query("SELECT * FROM memories ORDER BY createdAt DESC")
    fun observeMemories(): Flow<List<MemoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMemory(memory: MemoryEntity): Long

    @Query("DELETE FROM memories WHERE id = :id")
    suspend fun deleteMemory(id: Long)

    @Query("SELECT * FROM quick_contacts ORDER BY name ASC")
    fun observeContacts(): Flow<List<QuickContactEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertContact(contact: QuickContactEntity): Long

    @Query("DELETE FROM quick_contacts WHERE id = :id")
    suspend fun deleteContact(id: Long)

    @Query("SELECT * FROM connected_apps ORDER BY isCustom ASC, name ASC")
    fun observeApps(): Flow<List<ConnectedAppEntity>>

    @Query("SELECT COUNT(*) FROM connected_apps")
    suspend fun countApps(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertApps(apps: List<ConnectedAppEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertApp(app: ConnectedAppEntity)

    @Query("UPDATE connected_apps SET isConnected = :connected WHERE id = :id")
    suspend fun setAppConnected(id: String, connected: Boolean)

    @Query("UPDATE connected_apps SET isConnected = :connected")
    suspend fun setAllAppsConnected(connected: Boolean)

    @Query("DELETE FROM connected_apps WHERE id = :id")
    suspend fun deleteApp(id: String)
}

@Database(
    entities = [
        ConversationEntity::class,
        MessageEntity::class,
        MemoryEntity::class,
        QuickContactEntity::class,
        ConnectedAppEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class UltronDatabase : RoomDatabase() {
    abstract fun dao(): UltronDao
}
