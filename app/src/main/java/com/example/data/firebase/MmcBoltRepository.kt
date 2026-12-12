package com.example.data.firebase

import android.content.Context
import com.example.R
import com.example.domain.model.AdminAiConfig
import com.example.domain.model.AdminAuditLog
import com.example.domain.model.AssistantId
import com.example.domain.model.ChatMessage
import com.example.domain.model.CloudSyncUtils
import com.example.domain.model.Conversation
import com.example.domain.model.FeedbackItem
import com.example.domain.model.PaymentRecord
import com.example.domain.model.PlanTier
import com.example.domain.model.PublicSystemConfig
import com.example.domain.model.SharedConversation
import com.example.domain.model.SubscriptionPlan
import com.example.domain.model.UsageCounter
import com.example.domain.model.UsageLog
import com.example.domain.model.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

class MmcBoltRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String {
        return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Please sign in with Google to access cloud features.")
    }

    private fun todayDateKey(): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    // --- PUBLIC CATALOG OBSERVERS (Safe for both Guest & Signed-in) ---

    fun observePublicConfig(): Flow<PublicSystemConfig> =
        db.collection("systemConfig").document("public")
            .snapshots()
            .map { snap ->
                if (snap.exists()) {
                    snap.toObject(PublicSystemConfig::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        ?: defaultPublicConfig()
                } else {
                    defaultPublicConfig()
                }
            }
            .catch { error ->
                val fsError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                if (fsError == null && error is CancellationException) throw error
                handleFirestoreError(fsError ?: error, OperationType.GET, "systemConfig/public")
                emit(defaultPublicConfig())
            }

    fun observePlans(): Flow<List<SubscriptionPlan>> =
        db.collection("plans")
            .snapshots()
            .map { snap ->
                val list = snap.toObjects(
                    SubscriptionPlan::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
                if (list.isEmpty()) defaultPlans() else mergeWithDefaultPlans(list)
            }
            .catch { error ->
                val fsError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                if (fsError == null && error is CancellationException) throw error
                handleFirestoreError(fsError ?: error, OperationType.LIST, "plans")
                emit(defaultPlans())
            }

    // --- AUTHENTICATED USER PROFILE & USAGE ---

    suspend fun ensureUserProfile(user: FirebaseUser): Result<Unit> {
        val path = "users/${user.uid}"
        return try {
            val docRef = db.collection("users").document(user.uid)
            val existing = docRef.get().await()
            if (!existing.exists()) {
                val displayName = user.displayName?.trim()?.takeIf { it.isNotBlank() }?.take(80)
                    ?: user.email?.substringBefore("@")?.take(80)
                    ?: "MMC BOLT User"
                val payload = mapOf(
                    "userId" to user.uid,
                    "displayName" to displayName,
                    "email" to user.email?.take(160),
                    "photoUrl" to user.photoUrl?.toString()?.take(500),
                    "planId" to PlanTier.FREE.id,
                    "banned" to false,
                    "preferredTheme" to "dark",
                    "preferredLanguage" to "en",
                    "notificationsEnabled" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(payload).await()
            }
            val usageRef = docRef.collection("usage").document("current")
            val usageSnap = usageRef.get().await()
            if (!usageSnap.exists()) {
                val usagePayload = mapOf(
                    "userId" to user.uid,
                    "hourlyQuestionsCount" to 0L,
                    "hourlyWindowStartMs" to System.currentTimeMillis(),
                    "hourlyImagesCount" to 0L,
                    "dailyQuestionsCount" to 0L,
                    "dailyDateKey" to todayDateKey(),
                    "dailyImagesCount" to 0L,
                    "totalQuestions" to 0L,
                    "totalImages" to 0L,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                usageRef.set(usagePayload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun checkIsAdmin(uid: String, email: String?, emailVerified: Boolean): Boolean {
        if (uid.isBlank()) return false
        if (email == "redskull53221@gmail.com" && emailVerified) return true
        return try {
            db.collection("admins").document(uid).get().await().exists()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "admins/$uid")
            false
        }
    }

    fun observeUserProfile(uid: String): Flow<UserProfile?> = flow {
        if (uid.isBlank()) {
            emit(null)
            return@flow
        }
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { it.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsError ?: error, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeUsageCounter(uid: String): Flow<UsageCounter?> = flow {
        if (uid.isBlank()) {
            emit(null)
            return@flow
        }
        val path = "users/$uid/usage/current"
        emitAll(
            db.collection("users").document(uid).collection("usage").document("current")
                .snapshots()
                .map { it.toObject(UsageCounter::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsError ?: error, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun updateUserPreferences(
        uid: String,
        displayName: String? = null,
        preferredTheme: String? = null,
        preferredLanguage: String? = null,
        notificationsEnabled: Boolean? = null
    ): Result<Unit> {
        val path = "users/$uid"
        return try {
            val currentUid = requireUserId()
            check(currentUid == uid) { "Session mismatch." }
            val updates = mutableMapOf<String, Any>(
                "updatedAt" to FieldValue.serverTimestamp()
            )
            displayName?.trim()?.takeIf { it.isNotBlank() }?.let { updates["displayName"] = it.take(80) }
            preferredTheme?.let { updates["preferredTheme"] = it }
            preferredLanguage?.let { updates["preferredLanguage"] = it.take(20) }
            notificationsEnabled?.let { updates["notificationsEnabled"] = it }
            db.collection("users").document(uid).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- ATOMIC QUOTA RESERVATION & REFUND ---

    suspend fun reserveQuota(
        uid: String,
        plan: SubscriptionPlan,
        isImageRequest: Boolean,
        assistantId: AssistantId,
        allowBonusQuestionBypass: Boolean = false,
        allowBonusImageBypass: Boolean = false
    ): Result<String> {
        val effectivePlan = normalizePlan(plan)
        val usageRef = db.collection("users").document(uid).collection("usage").document("current")
        val logId = "log_${UUID.randomUUID().toString().replace("-", "").take(20)}"
        val logRef = db.collection("usageLogs").document(logId)

        return try {
            val currentUid = requireUserId()
            check(currentUid == uid)
            val nowMs = System.currentTimeMillis()
            val today = todayDateKey()

            db.runTransaction { tx ->
                val snap = tx.get(usageRef)
                val prevHourlyStart = snap.getLong("hourlyWindowStartMs") ?: 0L
                val hourExpired = prevHourlyStart == 0L || (nowMs - prevHourlyStart) >= 3_600_000L
                val newHourlyStart = if (hourExpired) nowMs else prevHourlyStart

                var hourlyQuestions = if (hourExpired) 0L else (snap.getLong("hourlyQuestionsCount") ?: 0L)
                var hourlyImages = if (hourExpired) 0L else (snap.getLong("hourlyImagesCount") ?: 0L)

                val prevDay = snap.getString("dailyDateKey") ?: ""
                val dayReset = prevDay != today
                var dailyQuestions = if (dayReset) 0L else (snap.getLong("dailyQuestionsCount") ?: 0L)
                var dailyImages = if (dayReset) 0L else (snap.getLong("dailyImagesCount") ?: 0L)

                var totalQuestions = snap.getLong("totalQuestions") ?: 0L
                var totalImages = snap.getLong("totalImages") ?: 0L

                if (isImageRequest) {
                    val limit = effectivePlan.imageLimit
                    val used = when (effectivePlan.imageWindow) {
                        "rolling_hour" -> hourlyImages
                        "daily" -> dailyImages
                        else -> 0L
                    }
                    if (effectivePlan.imageWindow != "unlimited" && limit >= 0 && used >= limit && !allowBonusImageBypass) {
                        throw QuotaExceededLocalException(
                            "Image limit reached ($used/$limit for ${effectivePlan.name}). Upgrade your plan or redeem BP image packs."
                        )
                    }
                    hourlyImages += 1
                    dailyImages += 1
                    totalImages += 1
                } else {
                    val limit = effectivePlan.questionLimit
                    val used = when (effectivePlan.questionWindow) {
                        "rolling_hour" -> hourlyQuestions
                        "daily" -> dailyQuestions
                        else -> 0L
                    }
                    if (effectivePlan.questionWindow != "unlimited" && limit >= 0 && used >= limit && !allowBonusQuestionBypass) {
                        throw QuotaExceededLocalException(
                            "Question limit reached ($used/$limit for ${effectivePlan.name}). Upgrade your plan or redeem BP question packs."
                        )
                    }
                    hourlyQuestions += 1
                    dailyQuestions += 1
                    totalQuestions += 1
                }

                val usagePayload = mapOf(
                    "userId" to uid,
                    "hourlyQuestionsCount" to hourlyQuestions,
                    "hourlyWindowStartMs" to newHourlyStart,
                    "hourlyImagesCount" to hourlyImages,
                    "dailyQuestionsCount" to dailyQuestions,
                    "dailyDateKey" to today,
                    "dailyImagesCount" to dailyImages,
                    "totalQuestions" to totalQuestions,
                    "totalImages" to totalImages,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                tx.set(usageRef, usagePayload)

                val logPayload = mapOf(
                    "userId" to uid,
                    "assistantId" to assistantId.name,
                    "requestType" to if (isImageRequest) "image" else "chat",
                    "status" to "reserved",
                    "estimatedTokens" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                tx.set(logRef, logPayload)
                null
            }.await()

            Result.success(logId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: QuotaExceededLocalException) {
            Result.failure(e)
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, usageRef.path)
            Result.failure(e)
        }
    }

    suspend fun finalizeOrRefundQuota(
        uid: String,
        logId: String,
        isImageRequest: Boolean,
        succeeded: Boolean,
        estimatedTokens: Long = 0L
    ) = withContext(NonCancellable) {
        if (uid.isBlank() || logId.isBlank()) return@withContext
        val usageRef = db.collection("users").document(uid).collection("usage").document("current")
        val logRef = db.collection("usageLogs").document(logId)
        try {
            db.runTransaction { tx ->
                if (!succeeded) {
                    val snap = tx.get(usageRef)
                    if (snap.exists()) {
                        val hq = snap.getLong("hourlyQuestionsCount") ?: 0L
                        val dq = snap.getLong("dailyQuestionsCount") ?: 0L
                        val tq = snap.getLong("totalQuestions") ?: 0L
                        val hi = snap.getLong("hourlyImagesCount") ?: 0L
                        val di = snap.getLong("dailyImagesCount") ?: 0L
                        val ti = snap.getLong("totalImages") ?: 0L
                        val updates = if (isImageRequest) {
                            mapOf(
                                "hourlyImagesCount" to (hi - 1).coerceAtLeast(0L),
                                "dailyImagesCount" to (di - 1).coerceAtLeast(0L),
                                "totalImages" to (ti - 1).coerceAtLeast(0L),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        } else {
                            mapOf(
                                "hourlyQuestionsCount" to (hq - 1).coerceAtLeast(0L),
                                "dailyQuestionsCount" to (dq - 1).coerceAtLeast(0L),
                                "totalQuestions" to (tq - 1).coerceAtLeast(0L),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        }
                        tx.update(usageRef, updates)
                    }
                }
                tx.update(
                    logRef,
                    mapOf(
                        "status" to if (succeeded) "completed" else "refunded",
                        "estimatedTokens" to estimatedTokens.coerceAtLeast(0L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                null
            }.await()
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, logRef.path)
        }
    }

    // --- CONVERSATIONS & MESSAGES ---

    fun observeConversations(uid: String): Flow<List<Conversation>> = flow {
        if (uid.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "users/$uid/conversations"
        emitAll(
            db.collection("users").document(uid).collection("conversations")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Conversation::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeMessages(uid: String, conversationId: String): Flow<List<ChatMessage>> = flow {
        if (uid.isBlank() || conversationId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val safeConvId = CloudSyncUtils.sanitizeFirestoreId(conversationId, "conv")
        val path = "users/$uid/conversations/$safeConvId/messages"
        emitAll(
            db.collection("users").document(uid)
                .collection("conversations").document(safeConvId)
                .collection("messages")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun fetchConversations(uid: String): Result<List<Conversation>> {
        if (uid.isBlank()) return Result.success(emptyList())
        val path = "users/$uid/conversations"
        return try {
            check(requireUserId() == uid)
            val snap = db.collection("users").document(uid).collection("conversations")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .get()
                .await()
            val list = snap.toObjects(
                Conversation::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            )
            Result.success(list)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun fetchMessages(uid: String, conversationId: String): Result<List<ChatMessage>> {
        if (uid.isBlank() || conversationId.isBlank()) return Result.success(emptyList())
        val safeConvId = CloudSyncUtils.sanitizeFirestoreId(conversationId, "conv")
        val path = "users/$uid/conversations/$safeConvId/messages"
        return try {
            check(requireUserId() == uid)
            val snap = db.collection("users").document(uid)
                .collection("conversations").document(safeConvId)
                .collection("messages")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .get()
                .await()
            val list = snap.toObjects(
                ChatMessage::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            )
            Result.success(list)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun createConversation(
        uid: String,
        title: String,
        folder: String,
        assistant: AssistantId,
        conversationId: String? = null
    ): Result<String> {
        val convId = conversationId?.takeIf { it.isNotBlank() }
            ?.let { CloudSyncUtils.sanitizeFirestoreId(it, "conv") }
            ?: "conv_${UUID.randomUUID().toString().replace("-", "").take(20)}"
        val docRef = db.collection("users").document(uid).collection("conversations").document(convId)
        return try {
            check(requireUserId() == uid)
            val payload = mapOf(
                "userId" to uid,
                "title" to title.trim().ifBlank { "New Chat" }.take(120),
                "folder" to folder.trim().ifBlank { "General" }.take(40),
                "activeAssistant" to assistant.name,
                "lastMessagePreview" to "",
                "messageCount" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(convId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun upsertConversation(uid: String, conversation: Conversation): Result<String> {
        val convId = CloudSyncUtils.sanitizeFirestoreId(conversation.id, "conv")
        val docRef = db.collection("users").document(uid).collection("conversations").document(convId)
        return try {
            check(requireUserId() == uid)
            val cleanTitle = conversation.title.trim().ifBlank { "New Chat" }.take(120)
            val cleanFolder = conversation.folder.trim().ifBlank { "General" }.take(40)
            val cleanAssistant = AssistantId.fromRaw(conversation.activeAssistant).name
            val cleanPreview = conversation.lastMessagePreview.take(300)
            val cleanCount = conversation.messageCount.coerceAtLeast(0L)

            val snap = docRef.get().await()
            if (!snap.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "title" to cleanTitle,
                    "folder" to cleanFolder,
                    "activeAssistant" to cleanAssistant,
                    "lastMessagePreview" to cleanPreview,
                    "messageCount" to cleanCount,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            } else {
                val updates = mapOf(
                    "title" to cleanTitle,
                    "folder" to cleanFolder,
                    "activeAssistant" to cleanAssistant,
                    "lastMessagePreview" to cleanPreview,
                    "messageCount" to cleanCount,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(updates).await()
            }
            Result.success(convId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun updateConversationMeta(
        uid: String,
        conversationId: String,
        title: String? = null,
        folder: String? = null,
        activeAssistant: AssistantId? = null,
        lastMessagePreview: String? = null,
        messageCountDelta: Long = 0L,
        exactMessageCount: Long? = null
    ): Result<Unit> {
        val safeConvId = CloudSyncUtils.sanitizeFirestoreId(conversationId, "conv")
        val docRef = db.collection("users").document(uid).collection("conversations").document(safeConvId)
        return try {
            check(requireUserId() == uid)
            val updates = mutableMapOf<String, Any>("updatedAt" to FieldValue.serverTimestamp())
            title?.let { updates["title"] = it.trim().ifBlank { "New Chat" }.take(120) }
            folder?.let { updates["folder"] = it.trim().ifBlank { "General" }.take(40) }
            activeAssistant?.let { updates["activeAssistant"] = it.name }
            lastMessagePreview?.let { updates["lastMessagePreview"] = it.take(300) }
            if (exactMessageCount != null) {
                updates["messageCount"] = exactMessageCount.coerceAtLeast(0L)
            } else if (messageCountDelta != 0L) {
                updates["messageCount"] = FieldValue.increment(messageCountDelta)
            }
            docRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteConversation(uid: String, conversationId: String): Result<Unit> {
        val safeConvId = CloudSyncUtils.sanitizeFirestoreId(conversationId, "conv")
        val convRef = db.collection("users").document(uid).collection("conversations").document(safeConvId)
        return try {
            check(requireUserId() == uid)
            val msgs = convRef.collection("messages").get().await()
            msgs.documents.chunked(450).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { batch.delete(it.reference) }
                batch.commit().await()
            }
            convRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, convRef.path)
            Result.failure(e)
        }
    }

    suspend fun saveMessage(
        uid: String,
        conversationId: String,
        role: String,
        assistant: AssistantId,
        content: String,
        attachmentType: String? = null,
        attachmentName: String? = null,
        localImagePath: String? = null,
        messageId: String? = null
    ): Result<String> {
        val safeConvId = CloudSyncUtils.sanitizeFirestoreId(conversationId, "conv")
        val msgId = messageId?.takeIf { it.isNotBlank() }
            ?.let { CloudSyncUtils.sanitizeFirestoreId(it, "msg") }
            ?: "msg_${UUID.randomUUID().toString().replace("-", "").take(20)}"
        val msgRef = db.collection("users").document(uid)
            .collection("conversations").document(safeConvId)
            .collection("messages").document(msgId)
        return try {
            check(requireUserId() == uid)
            val safeRole = if (role == "assistant") "assistant" else "user"
            val payload = mapOf(
                "userId" to uid,
                "conversationId" to safeConvId,
                "role" to safeRole,
                "assistantId" to assistant.name,
                "content" to content.take(50000),
                "attachmentType" to attachmentType?.take(40),
                "attachmentName" to attachmentName?.take(200),
                "localImagePath" to localImagePath?.take(500),
                "feedback" to "none",
                "edited" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            msgRef.set(payload).await()
            Result.success(msgId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, msgRef.path)
            Result.failure(e)
        }
    }

    suspend fun upsertMessage(
        uid: String,
        conversationId: String,
        message: ChatMessage
    ): Result<String> {
        val safeConvId = CloudSyncUtils.sanitizeFirestoreId(conversationId, "conv")
        val msgId = CloudSyncUtils.sanitizeFirestoreId(message.id, "msg")
        val msgRef = db.collection("users").document(uid)
            .collection("conversations").document(safeConvId)
            .collection("messages").document(msgId)
        return try {
            check(requireUserId() == uid)
            val safeRole = if (message.role == "assistant") "assistant" else "user"
            val safeAssistant = AssistantId.fromRaw(message.assistantId).name
            val safeFeedback = if (message.feedback in setOf("none", "up", "down")) message.feedback else "none"
            val safeContent = message.content.take(50000)

            val snap = msgRef.get().await()
            if (!snap.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "conversationId" to safeConvId,
                    "role" to safeRole,
                    "assistantId" to safeAssistant,
                    "content" to safeContent,
                    "attachmentType" to message.attachmentType?.take(40),
                    "attachmentName" to message.attachmentName?.take(200),
                    "localImagePath" to message.localImagePath?.take(500),
                    "feedback" to safeFeedback,
                    "edited" to message.edited,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                msgRef.set(payload).await()
            } else {
                val updates = mutableMapOf<String, Any>(
                    "content" to safeContent,
                    "feedback" to safeFeedback,
                    "edited" to message.edited,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                message.localImagePath?.takeIf { it.isNotBlank() }?.let {
                    updates["localImagePath"] = it.take(500)
                }
                msgRef.update(updates).await()
            }
            Result.success(msgId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, msgRef.path)
            Result.failure(e)
        }
    }

    suspend fun pushConversationBundleToCloud(
        uid: String,
        conversation: Conversation,
        messages: List<ChatMessage>
    ): Result<Unit> {
        return try {
            check(requireUserId() == uid)
            val convWithCount = conversation.copy(
                messageCount = maxOf(conversation.messageCount, messages.size.toLong())
            )
            upsertConversation(uid, convWithCount).getOrThrow()
            messages.forEach { msg ->
                upsertMessage(uid, convWithCount.id, msg).getOrThrow()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/$uid/conversations/${conversation.id}")
            Result.failure(e)
        }
    }

    suspend fun updateMessage(
        uid: String,
        conversationId: String,
        messageId: String,
        content: String? = null,
        feedback: String? = null,
        edited: Boolean? = null
    ): Result<Unit> {
        val safeConvId = CloudSyncUtils.sanitizeFirestoreId(conversationId, "conv")
        val safeMsgId = CloudSyncUtils.sanitizeFirestoreId(messageId, "msg")
        val msgRef = db.collection("users").document(uid)
            .collection("conversations").document(safeConvId)
            .collection("messages").document(safeMsgId)
        return try {
            check(requireUserId() == uid)
            val updates = mutableMapOf<String, Any>("updatedAt" to FieldValue.serverTimestamp())
            content?.let { updates["content"] = it.take(50000) }
            feedback?.let {
                if (!isValidFeedbackRating(it)) {
                    return Result.failure(IllegalArgumentException("Invalid feedback value."))
                }
                updates["feedback"] = it
            }
            edited?.let { updates["edited"] = it }
            msgRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, msgRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteMessagesAfter(uid: String, conversationId: String, messageIds: List<String>): Result<Unit> {
        val safeConvId = CloudSyncUtils.sanitizeFirestoreId(conversationId, "conv")
        val convRef = db.collection("users").document(uid).collection("conversations").document(safeConvId)
        return try {
            check(requireUserId() == uid)
            val safeIds = messageIds
                .filter { it.isNotBlank() }
                .map { CloudSyncUtils.sanitizeFirestoreId(it, "msg") }
                .distinct()
            if (safeIds.isEmpty()) return Result.success(Unit)
            safeIds.chunked(450).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { safeMsgId ->
                    batch.delete(convRef.collection("messages").document(safeMsgId))
                }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, convRef.path)
            Result.failure(e)
        }
    }

    suspend fun submitFeedback(
        uid: String,
        conversationId: String,
        messageId: String,
        assistant: AssistantId,
        rating: String
    ): Result<Unit> {
        if (!isValidFeedbackRating(rating) || conversationId.isBlank() || messageId.isBlank()) {
            return Result.failure(IllegalArgumentException("Invalid feedback rating or target message."))
        }
        val safeConvId = CloudSyncUtils.sanitizeFirestoreId(conversationId, "conv")
        val safeMsgId = CloudSyncUtils.sanitizeFirestoreId(messageId, "msg")
        val fbId = feedbackDocId(uid, safeConvId, safeMsgId)
        val fbRef = db.collection("feedback").document(fbId)
        val msgRef = db.collection("users").document(uid)
            .collection("conversations").document(safeConvId)
            .collection("messages").document(safeMsgId)
        return try {
            check(requireUserId() == uid)
            db.runTransaction { tx ->
                val fbSnap = tx.get(fbRef)
                val msgSnap = tx.get(msgRef)

                if (rating == "none") {
                    if (fbSnap.exists()) {
                        tx.delete(fbRef)
                    }
                    if (msgSnap.exists()) {
                        tx.update(
                            msgRef,
                            mapOf(
                                "feedback" to "none",
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                } else {
                    if (fbSnap.exists()) {
                        tx.update(
                            fbRef,
                            mapOf(
                                "assistantId" to assistant.name,
                                "rating" to rating,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    } else {
                        tx.set(
                            fbRef,
                            mapOf(
                                "userId" to uid,
                                "conversationId" to safeConvId,
                                "messageId" to safeMsgId,
                                "assistantId" to assistant.name,
                                "rating" to rating,
                                "createdAt" to FieldValue.serverTimestamp(),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                    if (msgSnap.exists()) {
                        tx.update(
                            msgRef,
                            mapOf(
                                "feedback" to rating,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                }
                null
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, fbRef.path)
            Result.failure(e)
        }
    }

    // --- PUBLIC CONVERSATION SHARING ---

    suspend fun findExistingShareForConversation(uid: String, conversationId: String): SharedConversation? {
        val safeConvId = CloudSyncUtils.sanitizeFirestoreId(conversationId, "conv")
        return try {
            check(requireUserId() == uid)
            val snap = db.collection("sharedConversations")
                .whereEqualTo("userId", uid)
                .get()
                .await()
            snap.documents
                .mapNotNull { it.toObject(SharedConversation::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .firstOrNull { it.conversationId == safeConvId || it.conversationId == conversationId }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "sharedConversations")
            null
        }
    }

    suspend fun createOrUpdateShareLink(
        uid: String,
        conversationId: String,
        title: String,
        folder: String,
        assistant: AssistantId,
        authorDisplayName: String,
        messages: List<ChatMessage>,
        existingShareId: String? = null
    ): Result<String> {
        val trimmedMessages = messages.takeLast(100).map { msg ->
            val safeAssistant = AssistantId.entries.firstOrNull { it.name == msg.assistantId }?.name ?: assistant.name
            mapOf(
                "role" to (if (msg.role == "assistant") "assistant" else "user"),
                "assistantId" to safeAssistant,
                "content" to msg.content.ifBlank { "[Shared message]" }.take(8000),
                "createdAtMs" to (msg.createdAt?.toDate()?.time ?: System.currentTimeMillis())
            )
        }
        if (trimmedMessages.isEmpty()) {
            return Result.failure(IllegalArgumentException("Cannot share an empty conversation."))
        }
        val safeConvId = CloudSyncUtils.sanitizeFirestoreId(conversationId, "conv")
        val cleanTitle = title.trim().ifBlank { "Shared Conversation" }.take(120)
        val cleanFolder = folder.trim().ifBlank { "General" }.take(40)
        val cleanAuthor = authorDisplayName.trim().ifBlank { "MMC BOLT User" }.take(80)

        return try {
            check(requireUserId() == uid)
            val shareId = existingShareId?.takeIf { isValidFirestoreId(it) }
                ?: findExistingShareForConversation(uid, safeConvId)?.id?.takeIf { isValidFirestoreId(it) }

            if (shareId != null) {
                val docRef = db.collection("sharedConversations").document(shareId)
                val updates = mapOf(
                    "title" to cleanTitle,
                    "folder" to cleanFolder,
                    "activeAssistant" to assistant.name,
                    "authorDisplayName" to cleanAuthor,
                    "messageCount" to trimmedMessages.size.toLong(),
                    "messages" to trimmedMessages,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(updates).await()
                Result.success(shareId)
            } else {
                val newId = "shr_${UUID.randomUUID().toString().replace("-", "").take(20)}"
                val docRef = db.collection("sharedConversations").document(newId)
                val payload = mapOf(
                    "userId" to uid,
                    "conversationId" to safeConvId,
                    "title" to cleanTitle,
                    "folder" to cleanFolder,
                    "activeAssistant" to assistant.name,
                    "authorDisplayName" to cleanAuthor,
                    "messageCount" to trimmedMessages.size.toLong(),
                    "messages" to trimmedMessages,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
                Result.success(newId)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "sharedConversations")
            Result.failure(e)
        }
    }

    suspend fun getSharedConversation(shareId: String): Result<SharedConversation> {
        if (!isValidFirestoreId(shareId)) {
            return Result.failure(IllegalArgumentException("This shared conversation link is invalid."))
        }
        val docRef = db.collection("sharedConversations").document(shareId)
        return try {
            val snap = docRef.get().await()
            if (!snap.exists()) {
                Result.failure(IllegalStateException("This shared conversation link is invalid or has been revoked."))
            } else {
                val parsed = snap.toObject(SharedConversation::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                if (parsed == null) {
                    Result.failure(IllegalStateException("Unable to load shared conversation."))
                } else {
                    Result.success(parsed)
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun revokeShareLink(uid: String, shareId: String): Result<Unit> {
        if (!isValidFirestoreId(shareId)) {
            return Result.failure(IllegalArgumentException("Invalid shared conversation ID."))
        }
        val docRef = db.collection("sharedConversations").document(shareId)
        return try {
            check(requireUserId() == uid)
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            Result.failure(e)
        }
    }

    // --- PAYMENTS (Always created as pending_verification; never fake verified!) ---

    suspend fun createPaymentRequest(
        uid: String,
        planId: String,
        billingCycle: String,
        provider: String,
        amountPkr: Long,
        referenceNote: String?
    ): Result<String> {
        val payId = "pay_${UUID.randomUUID().toString().replace("-", "").take(20)}"
        val payRef = db.collection("payments").document(payId)
        return try {
            check(requireUserId() == uid)
            val payload = mapOf(
                "userId" to uid,
                "planId" to planId,
                "billingCycle" to billingCycle,
                "provider" to provider,
                "amountPkr" to amountPkr,
                "status" to "pending_verification",
                "referenceNote" to referenceNote?.trim()?.take(120),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            payRef.set(payload).await()
            Result.success(payId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, payRef.path)
            Result.failure(e)
        }
    }

    fun observeUserPayments(uid: String): Flow<List<PaymentRecord>> = flow {
        if (uid.isBlank()) {
            emit(emptyList())
            return@flow
        }
        emitAll(
            db.collection("payments")
                .whereEqualTo("userId", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(PaymentRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsError ?: error, OperationType.LIST, "payments")
                    }
                    throw error
                }
        )
    }

    // --- ADMIN OPERATIONS ---

    fun observeAllUsersForAdmin(): Flow<List<UserProfile>> =
        db.collection("users")
            .snapshots()
            .map { it.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .catch { error ->
                val fsError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                if (fsError == null && error is CancellationException) throw error
                handleFirestoreError(fsError ?: error, OperationType.LIST, "users")
                emit(emptyList())
            }

    fun observeAllPaymentsForAdmin(): Flow<List<PaymentRecord>> =
        db.collection("payments")
            .snapshots()
            .map { snap ->
                snap.toObjects(PaymentRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .catch { error ->
                val fsError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                if (fsError == null && error is CancellationException) throw error
                handleFirestoreError(fsError ?: error, OperationType.LIST, "payments")
                emit(emptyList())
            }

    fun observeRecentUsageLogsForAdmin(): Flow<List<UsageLog>> =
        db.collection("usageLogs")
            .limit(80)
            .snapshots()
            .map { snap ->
                snap.toObjects(UsageLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .catch { error ->
                val fsError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                if (fsError == null && error is CancellationException) throw error
                handleFirestoreError(fsError ?: error, OperationType.LIST, "usageLogs")
                emit(emptyList())
            }

    fun observeAiAdminConfig(): Flow<AdminAiConfig> =
        db.collection("systemConfig").document("ai_admin")
            .snapshots()
            .map { snap ->
                if (snap.exists()) {
                    snap.toObject(AdminAiConfig::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        ?: AdminAiConfig()
                } else {
                    AdminAiConfig()
                }
            }
            .catch { error ->
                val fsError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                if (fsError == null && error is CancellationException) throw error
                handleFirestoreError(fsError ?: error, OperationType.GET, "systemConfig/ai_admin")
                emit(AdminAiConfig())
            }

    fun observeAuditLogsForAdmin(): Flow<List<AdminAuditLog>> =
        db.collection("adminAuditLogs")
            .limit(60)
            .snapshots()
            .map { snap ->
                snap.toObjects(AdminAuditLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .catch { error ->
                val fsError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                if (fsError == null && error is CancellationException) throw error
                handleFirestoreError(fsError ?: error, OperationType.LIST, "adminAuditLogs")
                emit(emptyList())
            }

    fun observeRecentFeedbackForAdmin(): Flow<List<FeedbackItem>> =
        db.collection("feedback")
            .limit(100)
            .snapshots()
            .map { snap ->
                snap.toObjects(FeedbackItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.updatedAt?.seconds ?: it.createdAt?.seconds ?: 0L }
            }
            .catch { error ->
                val fsError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                if (fsError == null && error is CancellationException) throw error
                handleFirestoreError(fsError ?: error, OperationType.LIST, "feedback")
                emit(emptyList())
            }

    suspend fun adminUpdateUser(
        targetUserId: String,
        newPlanId: String? = null,
        banned: Boolean? = null
    ): Result<Unit> {
        if (!isValidFirestoreId(targetUserId)) {
            return Result.failure(IllegalArgumentException("Invalid target user ID."))
        }
        val docRef = db.collection("users").document(targetUserId)
        return try {
            requireUserId()
            val updates = mutableMapOf<String, Any>("updatedAt" to FieldValue.serverTimestamp())
            newPlanId?.let { updates["planId"] = it }
            banned?.let { updates["banned"] = it }
            docRef.update(updates).await()
            recordAuditLog(
                action = "UPDATE_USER",
                targetId = targetUserId,
                details = "plan=${newPlanId ?: "unchanged"}, banned=${banned ?: "unchanged"}"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun adminSavePlan(plan: SubscriptionPlan): Result<Unit> {
        val normalizedPlan = normalizePlan(plan)
        val planId = normalizedPlan.id.ifBlank { PlanTier.FREE.id }
        if (!isValidFirestoreId(planId)) {
            return Result.failure(IllegalArgumentException("Invalid plan ID."))
        }
        val docRef = db.collection("plans").document(planId)
        return try {
            requireUserId()
            val payload = mapOf(
                "name" to normalizedPlan.name.take(30),
                "monthlyPricePkr" to normalizedPlan.monthlyPricePkr.coerceAtLeast(0L),
                "yearlyPricePkr" to normalizedPlan.yearlyPricePkr.coerceAtLeast(0L),
                "questionLimit" to normalizedPlan.questionLimit,
                "questionWindow" to normalizedPlan.questionWindow,
                "imageLimit" to normalizedPlan.imageLimit,
                "imageWindow" to normalizedPlan.imageWindow,
                "allowedAssistants" to normalizedPlan.allowedAssistants.take(4),
                "freeImagesEnabled" to normalizedPlan.freeImagesEnabled,
                "enabled" to normalizedPlan.enabled,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            recordAuditLog("UPDATE_PLAN", planId, "monthly=${normalizedPlan.monthlyPricePkr}, yearly=${normalizedPlan.yearlyPricePkr}")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun adminSavePublicConfig(config: PublicSystemConfig): Result<Unit> {
        val docRef = db.collection("systemConfig").document("public")
        return try {
            requireUserId()
            val payload = mapOf(
                "platformName" to config.platformName.ifBlank { "MMC BOLT" }.take(40),
                "tagline" to config.tagline.take(120),
                "announcementBanner" to config.announcementBanner.take(300),
                "maintenanceMode" to config.maintenanceMode,
                "enabledAssistants" to config.enabledAssistants.take(4),
                "enabledPaymentProviders" to config.enabledPaymentProviders.take(6),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            recordAuditLog("UPDATE_PUBLIC_CONFIG", "public", "maintenance=${config.maintenanceMode}")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun adminSaveAiConfig(config: AdminAiConfig): Result<Unit> {
        val docRef = db.collection("systemConfig").document("ai_admin")
        return try {
            requireUserId()
            val payload = mapOf(
                "generalModelId" to config.generalModelId.ifBlank { "gemini-4-hydrogen" }.take(80),
                "fridayModelId" to config.fridayModelId.ifBlank { "gemini-4-hydrogen" }.take(80),
                "codderModelId" to config.codderModelId.ifBlank { "gemini-4-argon" }.take(80),
                "imageModelId" to config.imageModelId.ifBlank { "gemini-nano-banana-2.1" }.take(80),
                "fallbackModelId" to config.fallbackModelId.ifBlank { "gemini-3.5-flash-lite" }.take(80),
                "totalApiRequests" to config.totalApiRequests.coerceAtLeast(0L),
                "totalImageRequests" to config.totalImageRequests.coerceAtLeast(0L),
                "totalErrors" to config.totalErrors.coerceAtLeast(0L),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            recordAuditLog("UPDATE_AI_CONFIG", "ai_admin", "Updated assistant routing models")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun adminVerifyPayment(payment: PaymentRecord, newStatus: String): Result<Unit> {
        if (payment.status != "pending_verification") {
            return Result.failure(IllegalStateException("Payment has already been ${payment.status}."))
        }
        if (newStatus !in setOf("verified", "rejected")) {
            return Result.failure(IllegalArgumentException("Unsupported payment verification status."))
        }
        if (!isValidFirestoreId(payment.id) || !isValidFirestoreId(payment.userId)) {
            return Result.failure(IllegalArgumentException("Invalid payment or user identifier."))
        }
        val payRef = db.collection("payments").document(payment.id)
        return try {
            requireUserId()
            val batch = db.batch()
            batch.update(
                payRef,
                mapOf(
                    "status" to newStatus,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            if (newStatus == "verified") {
                batch.update(
                    db.collection("users").document(payment.userId),
                    mapOf(
                        "planId" to payment.planId,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            recordAuditLog("PAYMENT_$newStatus", payment.id, "user=${payment.userId}, plan=${payment.planId}")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, payRef.path)
            Result.failure(e)
        }
    }

    private suspend fun recordAuditLog(action: String, targetId: String, details: String) {
        val user = auth.currentUser ?: return
        val logId = "audit_${UUID.randomUUID().toString().replace("-", "").take(20)}"
        val payload = mapOf(
            "adminUid" to user.uid,
            "adminEmail" to (user.email ?: "admin").take(160),
            "action" to action.take(120),
            "targetId" to targetId.take(128),
            "details" to details.take(400),
            "createdAt" to FieldValue.serverTimestamp()
        )
        runCatching {
            db.collection("adminAuditLogs").document(logId).set(payload).await()
        }
    }

    companion object {
        private val FIRESTORE_ID_REGEX = Regex("^[a-zA-Z0-9_\\-]+$")

        fun isValidFirestoreId(id: String?): Boolean =
            !id.isNullOrBlank() && id.length <= 128 && FIRESTORE_ID_REGEX.matches(id)

        fun isValidFeedbackRating(rating: String?): Boolean =
            rating in setOf("none", "up", "down")

        fun feedbackDocId(uid: String, conversationId: String, messageId: String): String {
            val safeConvId = CloudSyncUtils.sanitizeFirestoreId(conversationId, "conv")
            val safeMsgId = CloudSyncUtils.sanitizeFirestoreId(messageId, "msg")
            val digest = MessageDigest.getInstance("SHA-256")
                .digest("$uid:$safeConvId:$safeMsgId".toByteArray(Charsets.UTF_8))
            val hex = digest.joinToString("") { "%02x".format(it) }.take(32)
            return "fb_$hex"
        }

        fun resolveNextFeedbackRating(currentFeedback: String?, selectedRating: String): String {
            if (selectedRating !in setOf("up", "down", "none")) return currentFeedback ?: "none"
            if (selectedRating == "none") return "none"
            return if (currentFeedback == selectedRating) "none" else selectedRating
        }

        fun defaultPublicConfig() = PublicSystemConfig(
            id = "public",
            platformName = "MMC BOLT",
            tagline = "Your Intelligence. Your Power.",
            announcementBanner = "",
            maintenanceMode = false,
            enabledAssistants = AssistantId.entries.map { it.name },
            enabledPaymentProviders = listOf("stripe", "paypal", "jazzcash", "easypaisa")
        )

        fun defaultPlans(): List<SubscriptionPlan> = listOf(
            SubscriptionPlan(
                id = PlanTier.FREE.id,
                name = PlanTier.FREE.displayName,
                monthlyPricePkr = 0L,
                yearlyPricePkr = 0L,
                questionLimit = 100L,
                questionWindow = "rolling_hour",
                imageLimit = 1L,
                imageWindow = "rolling_hour",
                allowedAssistants = listOf(AssistantId.FRIDAY.name),
                freeImagesEnabled = false,
                enabled = true
            ),
            SubscriptionPlan(
                id = PlanTier.PRO.id,
                name = PlanTier.PRO.displayName,
                monthlyPricePkr = 990L,
                yearlyPricePkr = 8900L,
                questionLimit = -1L,
                questionWindow = "unlimited",
                imageLimit = -1L,
                imageWindow = "unlimited",
                allowedAssistants = AssistantId.entries.map { it.name },
                freeImagesEnabled = true,
                enabled = true
            ),
            SubscriptionPlan(
                id = PlanTier.MMC_PLUS.id,
                name = PlanTier.MMC_PLUS.displayName,
                monthlyPricePkr = 1990L,
                yearlyPricePkr = 16900L,
                questionLimit = -1L,
                questionWindow = "unlimited",
                imageLimit = -1L,
                imageWindow = "unlimited",
                allowedAssistants = AssistantId.entries.map { it.name },
                freeImagesEnabled = true,
                enabled = true
            )
        )

        fun normalizePlan(plan: SubscriptionPlan): SubscriptionPlan {
            val allAssistants = AssistantId.entries.map { it.name }
            val upgradedName = when {
                plan.id == PlanTier.FREE.id && (plan.name.isBlank() || plan.name == "FREE") -> PlanTier.FREE.displayName
                plan.id == PlanTier.PRO.id && (plan.name.isBlank() || plan.name == "PRO") -> PlanTier.PRO.displayName
                plan.id == PlanTier.MMC_PLUS.id && (plan.name.isBlank() || plan.name == "MMC+") -> PlanTier.MMC_PLUS.displayName
                else -> plan.name
            }
            return when (plan.id) {
                PlanTier.PRO.id -> plan.copy(
                    name = upgradedName,
                    questionLimit = -1L,
                    questionWindow = "unlimited",
                    imageLimit = -1L,
                    imageWindow = "unlimited",
                    allowedAssistants = allAssistants,
                    freeImagesEnabled = true
                )
                else -> plan.copy(
                    name = upgradedName,
                    questionWindow = if (plan.questionLimit < 0) "unlimited" else plan.questionWindow,
                    imageWindow = if (plan.imageLimit < 0) "unlimited" else plan.imageWindow
                )
            }
        }

        fun mergeWithDefaultPlans(existing: List<SubscriptionPlan>): List<SubscriptionPlan> {
            val byId = existing.associateBy { it.id }
            return defaultPlans().map { def -> normalizePlan(byId[def.id] ?: def) }
        }
    }
}

class QuotaExceededLocalException(message: String) : IllegalStateException(message)
