package com.example.data.local.db

import android.content.Context
import com.example.domain.model.AssistantId
import com.example.domain.model.ChatMessage
import com.example.domain.model.Conversation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class LocalChatRepository(private val dao: LocalChatDao) {

    constructor(context: Context) : this(AppDatabase.getInstance(context).localChatDao())

    fun observeConversations(ownerId: String): Flow<List<Conversation>> =
        dao.observeConversations(ownerId).map { entities ->
            entities.map { it.toDomain() }
        }

    fun observeConversationsByFolder(ownerId: String, folder: String): Flow<List<Conversation>> =
        dao.observeConversationsByFolder(ownerId, folder).map { entities ->
            entities.map { it.toDomain() }
        }

    fun searchConversations(ownerId: String, query: String): Flow<List<Conversation>> {
        val trimmed = query.trim()
        val source = if (trimmed.isEmpty()) {
            dao.observeConversations(ownerId)
        } else {
            dao.searchConversations(ownerId, escapeLikeQuery(trimmed))
        }
        return source.map { entities -> entities.map { it.toDomain() } }
    }

    fun observeMessages(ownerId: String, conversationId: String): Flow<List<ChatMessage>> =
        dao.observeMessages(ownerId, conversationId).map { entities ->
            entities.map { it.toDomain() }
        }

    fun observeUserMessages(ownerId: String): Flow<List<ChatMessage>> =
        dao.observeUserMessages(ownerId).map { entities ->
            entities.map { it.toDomain() }
        }

    fun observeRecentMessages(ownerId: String, limit: Int = 600): Flow<List<ChatMessage>> =
        dao.observeRecentMessages(ownerId, limit).map { entities ->
            entities.map { it.toDomain() }
        }

    fun observeConversationWithMessages(
        ownerId: String,
        conversationId: String
    ): Flow<Pair<Conversation, List<ChatMessage>>?> =
        dao.observeConversationWithMessages(ownerId, conversationId).map { rel ->
            rel?.toDomainPair()
        }

    suspend fun getConversationWithMessages(conversationId: String): Pair<Conversation, List<ChatMessage>>? =
        dao.getConversationWithMessages(conversationId)?.toDomainPair()

    suspend fun getRecentConversations(ownerId: String, limit: Int = 20): List<Conversation> =
        dao.getRecentConversations(ownerId, limit).map { it.toDomain() }

    suspend fun getMessagesForConversation(ownerId: String, conversationId: String): List<ChatMessage> =
        dao.getMessagesForConversation(ownerId, conversationId).map { it.toDomain() }

    fun countConversations(ownerId: String): Flow<Int> = dao.countConversations(ownerId)

    fun countMessages(ownerId: String): Flow<Int> = dao.countMessages(ownerId)

    suspend fun clearUserHistory(ownerId: String) {
        dao.deleteAllConversationsForOwner(ownerId)
    }

    suspend fun pruneExpiredConversations(ownerId: String, retentionDays: Int, nowMs: Long = System.currentTimeMillis()) {
        if (retentionDays <= 0) return
        val cutoffMs = nowMs - retentionDays.toLong() * 86_400_000L
        dao.deleteConversationsOlderThan(ownerId, cutoffMs)
    }

    suspend fun saveConversation(
        id: String,
        ownerId: String,
        title: String,
        folder: String,
        assistant: AssistantId,
        lastMessagePreview: String = "",
        messageCount: Long = 0L,
        createdAtMs: Long = System.currentTimeMillis(),
        updatedAtMs: Long = createdAtMs
    ) {
        dao.upsertConversation(
            LocalConversationEntity(
                id = id,
                ownerId = ownerId,
                title = title.trim().ifBlank { "New Chat" }.take(120),
                folder = folder.trim().ifBlank { "General" }.take(40),
                activeAssistant = assistant.name,
                lastMessagePreview = lastMessagePreview.take(300),
                messageCount = messageCount,
                createdAtMs = createdAtMs,
                updatedAtMs = updatedAtMs
            )
        )
    }

    suspend fun updateConversationMeta(
        id: String,
        title: String? = null,
        folder: String? = null,
        activeAssistant: AssistantId? = null,
        lastMessagePreview: String? = null,
        messageCount: Long? = null
    ) {
        val existing = dao.getConversationById(id) ?: return
        dao.upsertConversation(
            existing.copy(
                title = title?.trim()?.ifBlank { existing.title }?.take(120) ?: existing.title,
                folder = folder?.trim()?.ifBlank { existing.folder }?.take(40) ?: existing.folder,
                activeAssistant = activeAssistant?.name ?: existing.activeAssistant,
                lastMessagePreview = lastMessagePreview?.take(300) ?: existing.lastMessagePreview,
                messageCount = messageCount ?: existing.messageCount,
                updatedAtMs = System.currentTimeMillis()
            )
        )
    }

    suspend fun deleteConversation(conversationId: String) {
        dao.deleteConversationById(conversationId)
    }

    suspend fun reassignFolder(ownerId: String, oldFolder: String, newFolder: String) {
        val cleanOld = oldFolder.trim()
        val cleanNew = com.example.domain.model.ChatFolderDefaults.normalize(newFolder)
        if (cleanOld.isBlank()) return
        dao.reassignConversationsFolder(ownerId, cleanOld, cleanNew, System.currentTimeMillis())
    }

    suspend fun saveMessage(
        id: String,
        ownerId: String,
        conversationId: String,
        role: String,
        assistant: AssistantId,
        content: String,
        attachmentType: String? = null,
        attachmentName: String? = null,
        localImagePath: String? = null,
        edited: Boolean = false,
        createdAtMs: Long = System.currentTimeMillis()
    ) {
        dao.upsertMessage(
            LocalMessageEntity(
                id = id,
                ownerId = ownerId,
                conversationId = conversationId,
                role = role,
                assistantId = assistant.name,
                content = content,
                attachmentType = attachmentType,
                attachmentName = attachmentName,
                localImagePath = localImagePath,
                feedback = "none",
                edited = edited,
                createdAtMs = createdAtMs,
                updatedAtMs = createdAtMs
            )
        )
    }

    suspend fun updateMessage(
        messageId: String,
        content: String? = null,
        feedback: String? = null,
        edited: Boolean? = null
    ) {
        val existing = dao.getMessageById(messageId) ?: return
        dao.upsertMessage(
            existing.copy(
                content = content ?: existing.content,
                feedback = feedback ?: existing.feedback,
                edited = edited ?: existing.edited,
                updatedAtMs = System.currentTimeMillis()
            )
        )
    }

    suspend fun deleteMessagesByIds(ids: List<String>) {
        if (ids.isNotEmpty()) {
            dao.deleteMessagesByIds(ids)
        }
    }

    suspend fun refreshConversationSummaryFromMessages(
        ownerId: String,
        conversationId: String,
        activeAssistant: AssistantId? = null
    ) {
        val existing = dao.getConversationById(conversationId) ?: return
        val exactCount = dao.countMessagesForConversation(ownerId, conversationId).toLong()
        val latestMsg = dao.getLatestMessageForConversation(ownerId, conversationId)
        val preview = latestMsg?.let { msg ->
            if (msg.attachmentType == "generated_image") {
                msg.content.ifBlank { "Generated image" }.take(140)
            } else {
                msg.content.take(140)
            }
        } ?: ""
        dao.upsertConversation(
            existing.copy(
                activeAssistant = activeAssistant?.name ?: existing.activeAssistant,
                lastMessagePreview = preview,
                messageCount = exactCount,
                updatedAtMs = latestMsg?.updatedAtMs ?: System.currentTimeMillis()
            )
        )
    }

    suspend fun getAllConversations(ownerId: String): List<Conversation> =
        dao.getAllConversationsForOwner(ownerId).map { it.toDomain() }

    suspend fun pruneConversationsByIds(ids: List<String>) {
        if (ids.isNotEmpty()) {
            ids.chunked(400).forEach { chunk ->
                dao.deleteConversationsByIds(chunk)
            }
        }
    }

    suspend fun migrateGuestConversationsToOwner(targetOwnerId: String): List<Pair<Conversation, List<ChatMessage>>> {
        if (targetOwnerId.isBlank() || targetOwnerId == "guest") return emptyList()
        val guestConvs = dao.getAllConversationsForOwner("guest")
        if (guestConvs.isEmpty()) return emptyList()

        val migrated = mutableListOf<Pair<Conversation, List<ChatMessage>>>()
        guestConvs.forEach { convEntity ->
            val guestMsgs = dao.getMessagesForConversation("guest", convEntity.id)
            val reassignedConv = convEntity.copy(ownerId = targetOwnerId)
            val reassignedMsgs = guestMsgs.map { it.copy(ownerId = targetOwnerId) }
            dao.upsertConversation(reassignedConv)
            if (reassignedMsgs.isNotEmpty()) {
                dao.upsertMessages(reassignedMsgs)
            }
            migrated.add(reassignedConv.toDomain() to reassignedMsgs.map { it.toDomain() })
        }
        dao.deleteAllConversationsForOwner("guest")
        return migrated
    }

    suspend fun syncCloudConversations(
        ownerId: String,
        cloudConversations: List<Conversation>,
        pruneIds: List<String> = emptyList()
    ) {
        if (cloudConversations.isNotEmpty()) {
            dao.upsertConversations(cloudConversations.map { LocalConversationEntity.fromDomain(ownerId, it) })
        }
        if (pruneIds.isNotEmpty()) {
            pruneConversationsByIds(pruneIds)
        }
    }

    suspend fun syncCloudMessages(
        ownerId: String,
        conversationId: String,
        cloudMessages: List<ChatMessage>,
        fallbackConversation: Conversation? = null,
        pruneRemoteDeleted: Boolean = false,
        protectedMessageIds: Set<String> = emptySet()
    ) {
        if (cloudMessages.isEmpty()) {
            if (pruneRemoteDeleted) {
                val localIds = dao.getMessagesForConversation(ownerId, conversationId)
                    .map { it.id }
                    .filter { it !in protectedMessageIds }
                if (localIds.isNotEmpty()) {
                    dao.deleteMessagesByIds(localIds)
                }
            }
            return
        }
        if (dao.getConversationById(conversationId) == null) {
            if (fallbackConversation != null) {
                dao.upsertConversation(LocalConversationEntity.fromDomain(ownerId, fallbackConversation))
            } else {
                val first = cloudMessages.first()
                val now = System.currentTimeMillis()
                dao.upsertConversation(
                    LocalConversationEntity(
                        id = conversationId,
                        ownerId = ownerId,
                        title = first.content.take(48).ifBlank { "New Chat" },
                        folder = "General",
                        activeAssistant = first.assistantId,
                        lastMessagePreview = cloudMessages.last().content.take(140),
                        messageCount = cloudMessages.size.toLong(),
                        createdAtMs = first.createdAt?.toDate()?.time ?: now,
                        updatedAtMs = cloudMessages.last().updatedAt?.toDate()?.time ?: now
                    )
                )
            }
        }
        dao.upsertMessages(cloudMessages.map { LocalMessageEntity.fromDomain(ownerId, it) })
        if (pruneRemoteDeleted) {
            val cloudMsgIds = cloudMessages.map { it.id }.toSet()
            val staleLocalIds = dao.getMessagesForConversation(ownerId, conversationId)
                .map { it.id }
                .filter { it !in cloudMsgIds && it !in protectedMessageIds }
            if (staleLocalIds.isNotEmpty()) {
                dao.deleteMessagesByIds(staleLocalIds)
            }
        }
    }

    companion object {
        fun escapeLikeQuery(raw: String): String =
            raw.replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_")
    }
}
