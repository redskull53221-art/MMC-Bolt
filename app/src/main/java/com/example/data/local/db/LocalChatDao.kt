package com.example.data.local.db

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface LocalChatDao {

    @Query("SELECT * FROM local_conversations WHERE ownerId = :ownerId ORDER BY updatedAtMs DESC")
    fun observeConversations(ownerId: String): Flow<List<LocalConversationEntity>>

    @Query("SELECT * FROM local_conversations WHERE ownerId = :ownerId AND LOWER(folder) = LOWER(:folder) ORDER BY updatedAtMs DESC")
    fun observeConversationsByFolder(ownerId: String, folder: String): Flow<List<LocalConversationEntity>>

    @Query(
        """
        SELECT * FROM local_conversations
        WHERE ownerId = :ownerId
          AND (
              title LIKE '%' || :query || '%' ESCAPE '\'
              OR lastMessagePreview LIKE '%' || :query || '%' ESCAPE '\'
              OR EXISTS (
                  SELECT 1 FROM local_messages m
                  WHERE m.conversationId = local_conversations.id
                    AND m.ownerId = local_conversations.ownerId
                    AND m.content LIKE '%' || :query || '%' ESCAPE '\'
              )
          )
        ORDER BY updatedAtMs DESC
        """
    )
    fun searchConversations(ownerId: String, query: String): Flow<List<LocalConversationEntity>>

    @Query("SELECT * FROM local_messages WHERE ownerId = :ownerId AND conversationId = :conversationId ORDER BY createdAtMs ASC")
    fun observeMessages(ownerId: String, conversationId: String): Flow<List<LocalMessageEntity>>

    @Query("SELECT * FROM local_messages WHERE ownerId = :ownerId AND role = 'user' ORDER BY createdAtMs ASC")
    fun observeUserMessages(ownerId: String): Flow<List<LocalMessageEntity>>

    @Query("SELECT * FROM local_messages WHERE ownerId = :ownerId ORDER BY createdAtMs DESC LIMIT :limit")
    fun observeRecentMessages(ownerId: String, limit: Int = 600): Flow<List<LocalMessageEntity>>

    @Transaction
    @Query("SELECT * FROM local_conversations WHERE ownerId = :ownerId AND id = :conversationId LIMIT 1")
    fun observeConversationWithMessages(ownerId: String, conversationId: String): Flow<ConversationWithMessages?>

    @Transaction
    @Query("SELECT * FROM local_conversations WHERE id = :conversationId LIMIT 1")
    suspend fun getConversationWithMessages(conversationId: String): ConversationWithMessages?

    @Query("SELECT * FROM local_conversations WHERE id = :id LIMIT 1")
    suspend fun getConversationById(id: String): LocalConversationEntity?

    @Query("SELECT * FROM local_conversations WHERE ownerId = :ownerId ORDER BY updatedAtMs DESC LIMIT :limit")
    suspend fun getRecentConversations(ownerId: String, limit: Int): List<LocalConversationEntity>

    @Query("SELECT * FROM local_messages WHERE id = :id LIMIT 1")
    suspend fun getMessageById(id: String): LocalMessageEntity?

    @Query("SELECT * FROM local_messages WHERE ownerId = :ownerId AND conversationId = :conversationId ORDER BY createdAtMs ASC")
    suspend fun getMessagesForConversation(ownerId: String, conversationId: String): List<LocalMessageEntity>

    @Query("SELECT COUNT(*) FROM local_conversations WHERE ownerId = :ownerId")
    fun countConversations(ownerId: String): Flow<Int>

    @Query("SELECT COUNT(*) FROM local_messages WHERE ownerId = :ownerId")
    fun countMessages(ownerId: String): Flow<Int>

    @Upsert
    suspend fun upsertConversation(conversation: LocalConversationEntity)

    @Upsert
    suspend fun upsertConversations(conversations: List<LocalConversationEntity>)

    @Upsert
    suspend fun upsertMessage(message: LocalMessageEntity)

    @Upsert
    suspend fun upsertMessages(messages: List<LocalMessageEntity>)

    @Query("DELETE FROM local_conversations WHERE id = :conversationId")
    suspend fun deleteConversationById(conversationId: String)

    @Query("DELETE FROM local_conversations WHERE ownerId = :ownerId")
    suspend fun deleteAllConversationsForOwner(ownerId: String)

    @Query("DELETE FROM local_conversations WHERE ownerId = :ownerId AND updatedAtMs < :cutoffMs")
    suspend fun deleteConversationsOlderThan(ownerId: String, cutoffMs: Long)

    @Query("UPDATE local_conversations SET folder = :newFolder, updatedAtMs = :updatedAtMs WHERE ownerId = :ownerId AND LOWER(folder) = LOWER(:oldFolder)")
    suspend fun reassignConversationsFolder(ownerId: String, oldFolder: String, newFolder: String, updatedAtMs: Long)

    @Query("SELECT * FROM local_conversations WHERE ownerId = :ownerId ORDER BY updatedAtMs DESC")
    suspend fun getAllConversationsForOwner(ownerId: String): List<LocalConversationEntity>

    @Query("DELETE FROM local_conversations WHERE id IN (:conversationIds)")
    suspend fun deleteConversationsByIds(conversationIds: List<String>)

    @Query("DELETE FROM local_messages WHERE id IN (:messageIds)")
    suspend fun deleteMessagesByIds(messageIds: List<String>)

    @Query("SELECT COUNT(*) FROM local_messages WHERE ownerId = :ownerId AND conversationId = :conversationId")
    suspend fun countMessagesForConversation(ownerId: String, conversationId: String): Int

    @Query("SELECT * FROM local_messages WHERE ownerId = :ownerId AND conversationId = :conversationId ORDER BY createdAtMs DESC LIMIT 1")
    suspend fun getLatestMessageForConversation(ownerId: String, conversationId: String): LocalMessageEntity?
}
