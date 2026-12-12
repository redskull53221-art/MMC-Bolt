package com.example.data.local.db

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import com.example.domain.model.ChatMessage
import com.example.domain.model.Conversation
import com.google.firebase.Timestamp
import java.util.Date

@Entity(
    tableName = "local_conversations",
    indices = [Index(value = ["ownerId", "updatedAtMs"])]
)
data class LocalConversationEntity(
    @PrimaryKey val id: String,
    val ownerId: String,
    val title: String,
    val folder: String,
    val activeAssistant: String,
    val lastMessagePreview: String,
    val messageCount: Long,
    val createdAtMs: Long,
    val updatedAtMs: Long
) {
    fun toDomain(): Conversation = Conversation(
        id = id,
        userId = ownerId,
        title = title,
        folder = folder,
        activeAssistant = activeAssistant,
        lastMessagePreview = lastMessagePreview,
        messageCount = messageCount,
        createdAt = Timestamp(Date(createdAtMs)),
        updatedAt = Timestamp(Date(updatedAtMs))
    )

    companion object {
        fun fromDomain(ownerId: String, conv: Conversation): LocalConversationEntity {
            val now = System.currentTimeMillis()
            val createdMs = conv.createdAt?.toDate()?.time ?: now
            val updatedMs = conv.updatedAt?.toDate()?.time ?: now
            return LocalConversationEntity(
                id = conv.id,
                ownerId = ownerId,
                title = conv.title,
                folder = conv.folder,
                activeAssistant = conv.activeAssistant,
                lastMessagePreview = conv.lastMessagePreview,
                messageCount = conv.messageCount,
                createdAtMs = createdMs,
                updatedAtMs = updatedMs
            )
        }
    }
}

@Entity(
    tableName = "local_messages",
    foreignKeys = [
        ForeignKey(
            entity = LocalConversationEntity::class,
            parentColumns = ["id"],
            childColumns = ["conversationId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["conversationId", "createdAtMs"]),
        Index(value = ["ownerId"])
    ]
)
data class LocalMessageEntity(
    @PrimaryKey val id: String,
    val ownerId: String,
    val conversationId: String,
    val role: String,
    val assistantId: String,
    val content: String,
    val attachmentType: String? = null,
    val attachmentName: String? = null,
    val localImagePath: String? = null,
    val feedback: String = "none",
    val edited: Boolean = false,
    val createdAtMs: Long,
    val updatedAtMs: Long
) {
    fun toDomain(): ChatMessage = ChatMessage(
        id = id,
        userId = ownerId,
        conversationId = conversationId,
        role = role,
        assistantId = assistantId,
        content = content,
        attachmentType = attachmentType,
        attachmentName = attachmentName,
        localImagePath = localImagePath,
        feedback = feedback,
        edited = edited,
        createdAt = Timestamp(Date(createdAtMs)),
        updatedAt = Timestamp(Date(updatedAtMs))
    )

    companion object {
        fun fromDomain(ownerId: String, msg: ChatMessage): LocalMessageEntity {
            val now = System.currentTimeMillis()
            val createdMs = msg.createdAt?.toDate()?.time ?: now
            val updatedMs = msg.updatedAt?.toDate()?.time ?: now
            return LocalMessageEntity(
                id = msg.id,
                ownerId = ownerId,
                conversationId = msg.conversationId,
                role = msg.role,
                assistantId = msg.assistantId,
                content = msg.content,
                attachmentType = msg.attachmentType,
                attachmentName = msg.attachmentName,
                localImagePath = msg.localImagePath,
                feedback = msg.feedback,
                edited = msg.edited,
                createdAtMs = createdMs,
                updatedAtMs = updatedMs
            )
        }
    }
}

data class ConversationWithMessages(
    @Embedded val conversation: LocalConversationEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "conversationId"
    )
    val messages: List<LocalMessageEntity>
) {
    fun toDomainPair(): Pair<Conversation, List<ChatMessage>> =
        conversation.toDomain() to messages.sortedBy { it.createdAtMs }.map { it.toDomain() }
}
