package com.example

import com.example.data.local.db.ConversationWithMessages
import com.example.data.local.db.LocalChatDao
import com.example.data.local.db.LocalChatRepository
import com.example.data.local.db.LocalConversationEntity
import com.example.data.local.db.LocalMessageEntity
import com.example.domain.model.AssistantId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class LocalChatRepositoryTest {

    private lateinit var dao: FakeLocalChatDao
    private lateinit var repo: LocalChatRepository

    @Before
    fun setup() {
        dao = FakeLocalChatDao()
        repo = LocalChatRepository(dao)
    }

    @Test
    fun `save multiple sessions and switch between retrieved message histories`() = runTest {
        repo.saveConversation(
            id = "sess_1",
            ownerId = "guest",
            title = "Algebra Homework",
            folder = "Homework",
            assistant = AssistantId.FRIDAY,
            createdAtMs = 1000L,
            updatedAtMs = 1000L
        )
        repo.saveMessage("m1", "guest", "sess_1", "user", AssistantId.FRIDAY, "Solve 2x = 10", createdAtMs = 1001L)
        repo.saveMessage("m2", "guest", "sess_1", "assistant", AssistantId.FRIDAY, "x = 5", createdAtMs = 1002L)

        repo.saveConversation(
            id = "sess_2",
            ownerId = "guest",
            title = "Compose Tips",
            folder = "Coding",
            assistant = AssistantId.CODDER,
            createdAtMs = 2000L,
            updatedAtMs = 2000L
        )
        repo.saveMessage("m3", "guest", "sess_2", "user", AssistantId.CODDER, "How does LazyColumn key work?", createdAtMs = 2001L)

        val conversations = repo.observeConversations("guest").first()
        assertEquals(2, conversations.size)
        assertEquals("sess_2", conversations[0].id)
        assertEquals("sess_1", conversations[1].id)

        val session1Msgs = repo.observeMessages("guest", "sess_1").first()
        assertEquals(listOf("Solve 2x = 10", "x = 5"), session1Msgs.map { it.content })

        val session2Msgs = repo.observeMessages("guest", "sess_2").first()
        assertEquals(listOf("How does LazyColumn key work?"), session2Msgs.map { it.content })

        val rel = repo.getConversationWithMessages("sess_1")
        assertNotNull(rel)
        assertEquals("Algebra Homework", rel!!.first.title)
        assertEquals(listOf("Solve 2x = 10", "x = 5"), rel.second.map { it.content })
    }

    @Test
    fun `search and folder queries retrieve matching local conversations`() = runTest {
        repo.saveConversation("c1", "u1", "Kotlin Tips", "Coding", AssistantId.CODDER, updatedAtMs = 100L)
        repo.saveMessage("m1", "u1", "c1", "user", AssistantId.CODDER, "Explain coroutine structured concurrency", createdAtMs = 101L)

        repo.saveConversation("c2", "u1", "History Essay", "Homework", AssistantId.FRIDAY, updatedAtMs = 200L)
        repo.saveMessage("m2", "u1", "c2", "assistant", AssistantId.FRIDAY, "Industrial revolution overview", createdAtMs = 201L)

        assertEquals(listOf("c1"), repo.observeConversationsByFolder("u1", "coding").first().map { it.id })
        assertEquals(listOf("c1"), repo.searchConversations("u1", "structured concurrency").first().map { it.id })
        assertEquals(listOf("c2"), repo.searchConversations("u1", "History").first().map { it.id })
        assertEquals(listOf("c2"), repo.getRecentConversations("u1", limit = 1).map { it.id })
        assertEquals(2, repo.countConversations("u1").first())

        repo.clearUserHistory("u1")
        assertEquals(0, repo.countConversations("u1").first())
        assertNull(repo.getConversationWithMessages("c1"))
    }

    @Test
    fun `updating conversation metadata preserves child messages`() = runTest {
        repo.saveConversation("sess_meta", "user_1", "Draft", "General", AssistantId.MMC_BOLT)
        repo.saveMessage("msg_1", "user_1", "sess_meta", "user", AssistantId.MMC_BOLT, "Hello")
        repo.saveMessage("msg_2", "user_1", "sess_meta", "assistant", AssistantId.MMC_BOLT, "Hi there!")

        repo.updateConversationMeta(
            id = "sess_meta",
            title = "Renamed Session",
            folder = "Work",
            lastMessagePreview = "Hi there!"
        )

        val conv = repo.observeConversations("user_1").first().single()
        assertEquals("Renamed Session", conv.title)
        assertEquals("Work", conv.folder)

        val msgs = repo.observeMessages("user_1", "sess_meta").first()
        assertEquals(2, msgs.size)
    }

    @Test
    fun `deleting conversation cascades to remove its messages`() = runTest {
        repo.saveConversation("sess_del", "guest", "To Delete", "General", AssistantId.FRIDAY)
        repo.saveMessage("msg_del", "guest", "sess_del", "user", AssistantId.FRIDAY, "Bye")

        repo.deleteConversation("sess_del")

        assertTrue(repo.observeConversations("guest").first().isEmpty())
        assertTrue(repo.observeMessages("guest", "sess_del").first().isEmpty())
    }

    @Test
    fun `observeUserMessages returns only user prompts ordered chronologically`() = runTest {
        repo.saveConversation("sess_u", "u1", "Chat", "General", AssistantId.CODDER)
        repo.saveMessage("m1", "u1", "sess_u", "user", AssistantId.CODDER, "Q1", createdAtMs = 100L)
        repo.saveMessage("m2", "u1", "sess_u", "assistant", AssistantId.CODDER, "A1", createdAtMs = 150L)
        repo.saveMessage("m3", "u1", "sess_u", "user", AssistantId.FRIDAY, "Q2", createdAtMs = 200L)

        val userMsgs = repo.observeUserMessages("u1").first()
        assertEquals(listOf("Q1", "Q2"), userMsgs.map { it.content })
    }

    @Test
    fun `pruneExpiredConversations deletes only expired conversations and counts messages`() = runTest {
        val now = 1_000_000_000_000L
        val tenDaysAgo = now - 10L * 86_400_000L
        val twoDaysAgo = now - 2L * 86_400_000L
        repo.saveConversation("old_chat", "guest", "Old", "General", AssistantId.FRIDAY, updatedAtMs = tenDaysAgo)
        repo.saveMessage("old_m", "guest", "old_chat", "user", AssistantId.FRIDAY, "Old msg", createdAtMs = tenDaysAgo)
        repo.saveConversation("recent_chat", "guest", "Recent", "General", AssistantId.FRIDAY, updatedAtMs = twoDaysAgo)
        repo.saveMessage("recent_m", "guest", "recent_chat", "user", AssistantId.FRIDAY, "Recent msg", createdAtMs = twoDaysAgo)

        assertEquals(2, repo.countMessages("guest").first())

        repo.pruneExpiredConversations("guest", retentionDays = 7, nowMs = now)

        val remaining = repo.observeConversations("guest").first()
        assertEquals(listOf("recent_chat"), remaining.map { it.id })
        assertEquals(1, repo.countMessages("guest").first())
    }

    @Test
    fun `reassignFolder moves matching owner conversations to renamed or default folder`() = runTest {
        repo.saveConversation("c1", "guest", "Idea 1", "Research", AssistantId.MMC_BOLT)
        repo.saveConversation("c2", "guest", "Idea 2", "research", AssistantId.FRIDAY)
        repo.saveConversation("c3", "guest", "Code 1", "Coding", AssistantId.CODDER)

        repo.reassignFolder("guest", oldFolder = "Research", newFolder = "General Ideas")

        val all = repo.observeConversations("guest").first().associateBy { it.id }
        assertEquals("General Ideas", all.getValue("c1").folder)
        assertEquals("General Ideas", all.getValue("c2").folder)
        assertEquals("Coding", all.getValue("c3").folder)
    }

    @Test
    fun migrateGuestConversationsAndPruneCloudDeletions_workAccurately() = runTest {
        repo.saveConversation("guest_1", "guest", "Guest Idea", "General", AssistantId.FRIDAY)
        repo.saveMessage("gmsg_1", "guest", "guest_1", "user", AssistantId.FRIDAY, "Hello guest")
        repo.saveConversation("conv_stale", "uid_1", "Deleted Remote", "General", AssistantId.CODDER)

        val migrated = repo.migrateGuestConversationsToOwner("uid_1")
        assertEquals(1, migrated.size)
        assertEquals("guest_1", migrated.first().first.id)
        assertEquals(1, migrated.first().second.size)
        assertTrue(repo.getAllConversations("guest").isEmpty())

        repo.syncCloudConversations(
            ownerId = "uid_1",
            cloudConversations = emptyList(),
            pruneIds = listOf("conv_stale")
        )
        val remainingIds = repo.getAllConversations("uid_1").map { it.id }
        assertEquals(listOf("guest_1"), remainingIds)
    }

    @Test
    fun refreshConversationSummaryFromMessages_reconcilesCountAndLatestPreview() = runTest {
        repo.saveConversation("c_sync", "guest", "Room Check", "General", AssistantId.FRIDAY, messageCount = 99L)
        repo.saveMessage("m1", "guest", "c_sync", "user", AssistantId.FRIDAY, "First question", createdAtMs = 100L)
        repo.saveMessage("m2", "guest", "c_sync", "assistant", AssistantId.FRIDAY, "Detailed answer", createdAtMs = 200L)
        repo.saveMessage("m3", "guest", "c_sync", "user", AssistantId.CODDER, "Follow up code", createdAtMs = 300L)

        repo.deleteMessagesByIds(listOf("m3"))
        repo.refreshConversationSummaryFromMessages("guest", "c_sync", AssistantId.FRIDAY)

        val updated = repo.getAllConversations("guest").single { it.id == "c_sync" }
        assertEquals(2L, updated.messageCount)
        assertEquals("Detailed answer", updated.lastMessagePreview)
    }

    private class FakeLocalChatDao : LocalChatDao {
        private val conversations = MutableStateFlow<Map<String, LocalConversationEntity>>(emptyMap())
        private val messages = MutableStateFlow<Map<String, LocalMessageEntity>>(emptyMap())

        override fun observeConversations(ownerId: String): Flow<List<LocalConversationEntity>> =
            conversations.map { map ->
                map.values.filter { it.ownerId == ownerId }.sortedByDescending { it.updatedAtMs }
            }

        override fun observeConversationsByFolder(ownerId: String, folder: String): Flow<List<LocalConversationEntity>> =
            conversations.map { map ->
                map.values.filter { it.ownerId == ownerId && it.folder.equals(folder, ignoreCase = true) }
                    .sortedByDescending { it.updatedAtMs }
            }

        override fun searchConversations(ownerId: String, query: String): Flow<List<LocalConversationEntity>> =
            conversations.map { map ->
                val allMessages = messages.value.values
                map.values.filter { conv ->
                    conv.ownerId == ownerId && (
                        conv.title.contains(query, ignoreCase = true) ||
                            conv.lastMessagePreview.contains(query, ignoreCase = true) ||
                            allMessages.any { m -> m.conversationId == conv.id && m.content.contains(query, ignoreCase = true) }
                        )
                }.sortedByDescending { it.updatedAtMs }
            }

        override fun observeMessages(ownerId: String, conversationId: String): Flow<List<LocalMessageEntity>> =
            messages.map { map ->
                map.values.filter { it.ownerId == ownerId && it.conversationId == conversationId }
                    .sortedBy { it.createdAtMs }
            }

        override fun observeUserMessages(ownerId: String): Flow<List<LocalMessageEntity>> =
            messages.map { map ->
                map.values.filter { it.ownerId == ownerId && it.role == "user" }
                    .sortedBy { it.createdAtMs }
            }

        override fun observeConversationWithMessages(
            ownerId: String,
            conversationId: String
        ): Flow<ConversationWithMessages?> =
            conversations.map { convMap ->
                val conv = convMap[conversationId]?.takeIf { it.ownerId == ownerId } ?: return@map null
                val msgs = messages.value.values
                    .filter { it.ownerId == ownerId && it.conversationId == conversationId }
                    .sortedBy { it.createdAtMs }
                ConversationWithMessages(conv, msgs)
            }

        override suspend fun getConversationWithMessages(conversationId: String): ConversationWithMessages? {
            val conv = conversations.value[conversationId] ?: return null
            val msgs = messages.value.values
                .filter { it.conversationId == conversationId }
                .sortedBy { it.createdAtMs }
            return ConversationWithMessages(conv, msgs)
        }

        override suspend fun getConversationById(id: String): LocalConversationEntity? = conversations.value[id]

        override suspend fun getRecentConversations(ownerId: String, limit: Int): List<LocalConversationEntity> =
            conversations.value.values
                .filter { it.ownerId == ownerId }
                .sortedByDescending { it.updatedAtMs }
                .take(limit)

        override suspend fun getAllConversationsForOwner(ownerId: String): List<LocalConversationEntity> =
            conversations.value.values
                .filter { it.ownerId == ownerId }
                .sortedByDescending { it.updatedAtMs }

        override suspend fun getMessageById(id: String): LocalMessageEntity? = messages.value[id]

        override suspend fun getMessagesForConversation(ownerId: String, conversationId: String): List<LocalMessageEntity> =
            messages.value.values
                .filter { it.ownerId == ownerId && it.conversationId == conversationId }
                .sortedBy { it.createdAtMs }

        override fun observeRecentMessages(ownerId: String, limit: Int): Flow<List<LocalMessageEntity>> =
            messages.map { map ->
                map.values
                    .filter { it.ownerId == ownerId }
                    .sortedByDescending { it.createdAtMs }
                    .take(limit)
            }

        override fun countConversations(ownerId: String): Flow<Int> =
            conversations.map { map -> map.values.count { it.ownerId == ownerId } }

        override fun countMessages(ownerId: String): Flow<Int> =
            messages.map { map -> map.values.count { it.ownerId == ownerId } }

        override suspend fun upsertConversation(conversation: LocalConversationEntity) {
            conversations.value = conversations.value + (conversation.id to conversation)
        }

        override suspend fun upsertConversations(conversations: List<LocalConversationEntity>) {
            this.conversations.value = this.conversations.value + conversations.associateBy { it.id }
        }

        override suspend fun upsertMessage(message: LocalMessageEntity) {
            messages.value = messages.value + (message.id to message)
        }

        override suspend fun upsertMessages(messages: List<LocalMessageEntity>) {
            this.messages.value = this.messages.value + messages.associateBy { it.id }
        }

        override suspend fun deleteConversationById(conversationId: String) {
            conversations.value = conversations.value - conversationId
            messages.value = messages.value.filterValues { it.conversationId != conversationId }
        }

        override suspend fun deleteConversationsByIds(conversationIds: List<String>) {
            val idSet = conversationIds.toSet()
            conversations.value = conversations.value - idSet
            messages.value = messages.value.filterValues { it.conversationId !in idSet }
        }

        override suspend fun deleteAllConversationsForOwner(ownerId: String) {
            val removedIds = conversations.value.values.filter { it.ownerId == ownerId }.map { it.id }.toSet()
            conversations.value = conversations.value - removedIds
            messages.value = messages.value.filterValues { it.ownerId != ownerId && it.conversationId !in removedIds }
        }

        override suspend fun deleteConversationsOlderThan(ownerId: String, cutoffMs: Long) {
            val removedIds = conversations.value.values
                .filter { it.ownerId == ownerId && it.updatedAtMs < cutoffMs }
                .map { it.id }
                .toSet()
            conversations.value = conversations.value - removedIds
            messages.value = messages.value.filterValues { it.conversationId !in removedIds }
        }

        override suspend fun reassignConversationsFolder(
            ownerId: String,
            oldFolder: String,
            newFolder: String,
            updatedAtMs: Long
        ) {
            conversations.value = conversations.value.mapValues { (_, conv) ->
                if (conv.ownerId == ownerId && conv.folder.equals(oldFolder, ignoreCase = true)) {
                    conv.copy(folder = newFolder, updatedAtMs = updatedAtMs)
                } else {
                    conv
                }
            }
        }

        override suspend fun deleteMessagesByIds(messageIds: List<String>) {
            messages.value = messages.value - messageIds.toSet()
        }

        override suspend fun countMessagesForConversation(ownerId: String, conversationId: String): Int =
            messages.value.values.count { it.ownerId == ownerId && it.conversationId == conversationId }

        override suspend fun getLatestMessageForConversation(ownerId: String, conversationId: String): LocalMessageEntity? =
            messages.value.values
                .filter { it.ownerId == ownerId && it.conversationId == conversationId }
                .maxByOrNull { it.createdAtMs }
    }
}
