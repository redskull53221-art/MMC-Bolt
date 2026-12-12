package com.example.ui.viewmodel

import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.ai.AiImageStudioCommandParser
import com.example.data.ai.AiImageStudioEngine
import com.example.data.ai.AiService
import com.example.data.ai.ChatImageCommand
import com.example.data.ai.LiveVoiceSessionManager
import com.example.data.ai.LiveVoiceTurn
import com.example.data.ai.LiveVoiceUiState
import com.example.data.firebase.MmcBoltRepository
import com.example.data.firebase.QuotaExceededLocalException
import com.example.data.local.LocalPreferencesRepository
import com.example.data.local.db.LocalChatRepository
import com.example.domain.model.AdminAiConfig
import com.example.domain.model.AdminAuditLog
import com.example.domain.model.AppSettings
import com.example.domain.model.AssistantId
import com.example.domain.model.AuthDialogReason
import com.example.domain.model.BigAppleAspectRatio
import com.example.domain.model.BigAppleGalleryItem
import com.example.domain.model.BigAppleStyle
import com.example.domain.model.ChatFolderDefaults
import com.example.domain.model.ChatMessage
import com.example.domain.model.CloudSyncStatus
import com.example.domain.model.CloudSyncUtils
import com.example.domain.model.CodeArtifact
import com.example.domain.model.Conversation
import com.example.domain.model.DeepResearchProgress
import com.example.domain.model.FeedbackItem
import com.example.domain.model.GroundingSource
import com.example.domain.model.MatchedConversationResult
import com.example.domain.model.PaymentRecord
import com.example.domain.model.PendingAttachment
import com.example.data.share.ShareLinkHelper
import com.example.data.stats.UsageStatsCalculator
import com.example.domain.model.BoltExchangeRewardId
import com.example.domain.model.BoltExchangeWallet
import com.example.domain.model.BoltPointsLedger
import com.example.domain.model.PlanCatalogHelper
import com.example.domain.model.PlanTier
import com.example.domain.model.PresetPromptLibrary
import com.example.domain.model.PresetPromptTemplate
import com.example.domain.model.PromptLibraryCategory
import com.example.domain.model.PublicSystemConfig
import com.example.domain.model.SharedConversation
import com.example.domain.model.SmartConversationMatcher
import com.example.domain.model.StreakSummary
import com.example.domain.model.SubscriptionPlan
import com.example.domain.model.ThemeMode
import com.example.domain.model.UsageCounter
import com.example.domain.model.UsageDashboardState
import com.example.domain.model.UsageLog
import com.example.domain.model.UsageSummary
import com.example.domain.model.UserProfile
import com.example.ui.components.BigAppleUiState
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Collections
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.util.concurrent.atomic.AtomicLong

private const val TAG = "MmcBoltVM"

sealed interface ActiveModal {
    data object None : ActiveModal
    data object UpgradePlans : ActiveModal
    data object BoltExchange : ActiveModal
    data object Settings : ActiveModal
    data object AdminDashboard : ActiveModal
    data object UsageDashboard : ActiveModal
    data object ConversationHistory : ActiveModal
    data object LiveVoice : ActiveModal
    data class PresetLibrary(val initialCategory: PromptLibraryCategory = PromptLibraryCategory.ALL) : ActiveModal
    data object ShareChat : ActiveModal
    data class SharedLinkViewer(val initialShareId: String? = null) : ActiveModal
    data class CodderWorkspace(val artifacts: List<CodeArtifact>) : ActiveModal
    data class BigAppleStudio(val initialPrompt: String = "") : ActiveModal
}

sealed interface ShareUiState {
    data object Idle : ShareUiState
    data object Loading : ShareUiState
    data class Ready(val shareId: String, val shareUrl: String, val lastMessageCount: Long) : ShareUiState
    data class Error(val message: String) : ShareUiState
}

sealed interface SharedViewerUiState {
    data object Idle : SharedViewerUiState
    data object Loading : SharedViewerUiState
    data class Loaded(val shared: SharedConversation) : SharedViewerUiState
    data class Error(val message: String) : SharedViewerUiState
}

@OptIn(ExperimentalCoroutinesApi::class)
class MmcBoltViewModel(
    private val repository: MmcBoltRepository,
    private val localPrefs: LocalPreferencesRepository,
    private val localChatRepo: LocalChatRepository,
    private val aiService: AiService,
    private val liveVoiceManager: LiveVoiceSessionManager,
    val currentUserId: String?
) : ViewModel() {

    private val isSignedIn: Boolean = !currentUserId.isNullOrBlank()
    private val ownerId: String = currentUserId?.takeIf { it.isNotBlank() } ?: "guest"

    val appSettings: StateFlow<AppSettings?> = localPrefs.appSettingsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val themeMode: StateFlow<ThemeMode> = localPrefs.themeModeFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, ThemeMode.DARK)

    val dynamicColorEnabled: StateFlow<Boolean> = localPrefs.dynamicColorEnabledFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, true)

    val language: StateFlow<String> = localPrefs.languageFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, "en")

    val notificationsEnabled: StateFlow<Boolean> = localPrefs.notificationsEnabledFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, true)

    val autoScrollEnabled: StateFlow<Boolean> = localPrefs.autoScrollEnabledFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, true)

    val handsFreeVoiceSend: StateFlow<Boolean> = localPrefs.handsFreeVoiceSendFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, true)

    val autoReadAloud: StateFlow<Boolean> = localPrefs.autoReadAloudFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    val ttsSpeechRate: StateFlow<Float> = localPrefs.ttsSpeechRateFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, 1.0f)

    val voicePreferAudioRecording: StateFlow<Boolean> = localPrefs.voicePreferAudioRecordingFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    val saveChatHistoryLocally: StateFlow<Boolean> = localPrefs.saveChatHistoryLocallyFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, true)

    val saveMediaAttachmentsLocally: StateFlow<Boolean> = localPrefs.saveMediaAttachmentsLocallyFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, true)

    val localHistoryRetentionDays: StateFlow<Int> = localPrefs.localHistoryRetentionDaysFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, 0)

    val cloudSyncEnabled: StateFlow<Boolean> = localPrefs.cloudSyncEnabledFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, true)

    val lastCloudSyncMs: StateFlow<Long> = localPrefs.lastCloudSyncMsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, 0L)

    val thinkingModeEnabled: StateFlow<Boolean> = localPrefs.thinkingModeEnabledFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    val webSearchEnabled: StateFlow<Boolean> = localPrefs.webSearchEnabledFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    val publicConfig: StateFlow<PublicSystemConfig> = repository.observePublicConfig()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), MmcBoltRepository.defaultPublicConfig())

    val plans: StateFlow<List<SubscriptionPlan>> = repository.observePlans()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), MmcBoltRepository.defaultPlans())

    val userProfile: StateFlow<UserProfile?> = if (isSignedIn && currentUserId != null) {
        repository.observeUserProfile(currentUserId)
            .catch { emit(null) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
    } else {
        MutableStateFlow<UserProfile?>(null).asStateFlow()
    }

    val usageCounter: StateFlow<UsageCounter?> = if (isSignedIn && currentUserId != null) {
        repository.observeUsageCounter(currentUserId)
            .catch { emit(null) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
    } else {
        MutableStateFlow<UsageCounter?>(null).asStateFlow()
    }

    val userPayments: StateFlow<List<PaymentRecord>> = if (isSignedIn && currentUserId != null) {
        repository.observeUserPayments(currentUserId)
            .catch { emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    } else {
        MutableStateFlow<List<PaymentRecord>>(emptyList()).asStateFlow()
    }

    private val _isAdmin = MutableStateFlow(false)
    val isAdmin: StateFlow<Boolean> = _isAdmin.asStateFlow()

    // Admin data streams (collected only when isAdmin is true)
    val adminUsers: StateFlow<List<UserProfile>> = _isAdmin
        .flatMapLatest { admin ->
            if (admin) repository.observeAllUsersForAdmin() else flowOf(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val adminPayments: StateFlow<List<PaymentRecord>> = _isAdmin
        .flatMapLatest { admin ->
            if (admin) repository.observeAllPaymentsForAdmin() else flowOf(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val adminUsageLogs: StateFlow<List<UsageLog>> = _isAdmin
        .flatMapLatest { admin ->
            if (admin) repository.observeRecentUsageLogsForAdmin() else flowOf(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val adminAiConfig: StateFlow<AdminAiConfig> = _isAdmin
        .flatMapLatest { admin ->
            if (admin) repository.observeAiAdminConfig() else flowOf(AdminAiConfig())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AdminAiConfig())

    val adminAuditLogs: StateFlow<List<AdminAuditLog>> = _isAdmin
        .flatMapLatest { admin ->
            if (admin) repository.observeAuditLogsForAdmin() else flowOf(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val adminFeedback: StateFlow<List<FeedbackItem>> = _isAdmin
        .flatMapLatest { admin ->
            if (admin) repository.observeRecentFeedbackForAdmin() else flowOf(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Conversations & Messages (Persisted locally in Room for all users; synced with Firestore when signed in)
    private val _activeConversationId = MutableStateFlow<String?>(null)
    val activeConversationId: StateFlow<String?> = _activeConversationId.asStateFlow()

    val lastActiveConversationId: StateFlow<String?> = localPrefs.lastActiveConversationIdFlow(ownerId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    private val _conversationSearchQuery = MutableStateFlow("")
    val conversationSearchQuery: StateFlow<String> = _conversationSearchQuery.asStateFlow()

    private val _historySearchQuery = MutableStateFlow("")
    val historySearchQuery: StateFlow<String> = _historySearchQuery.asStateFlow()

    private val _selectedFolderFilter = MutableStateFlow(ChatFolderDefaults.ALL_FILTER)
    val selectedFolderFilter: StateFlow<String> = _selectedFolderFilter.asStateFlow()

    private val _newChatFolder = MutableStateFlow<String?>(null)
    val newChatFolder: StateFlow<String?> = _newChatFolder.asStateFlow()

    val customFolders: StateFlow<List<String>> = localPrefs.customFoldersFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _cloudConversations = MutableStateFlow<List<Conversation>>(emptyList())
    private val _cloudSyncStatus = MutableStateFlow<CloudSyncStatus>(
        if (isSignedIn) CloudSyncStatus.Syncing("Connecting…") else CloudSyncStatus.LocalOnly
    )
    val cloudSyncStatus: StateFlow<CloudSyncStatus> = _cloudSyncStatus.asStateFlow()
    private val cloudSyncMutex = Mutex()

    val conversations: StateFlow<List<Conversation>> = combine(
        localChatRepo.observeConversations(ownerId).catch { emit(emptyList()) },
        _cloudConversations,
        saveChatHistoryLocally,
        cloudSyncEnabled
    ) { localList, cloudList, saveLocal, syncEnabled ->
        when {
            !isSignedIn || !syncEnabled -> localList
            !saveLocal -> cloudList
            else -> {
                val merged = LinkedHashMap<String, Conversation>()
                localList.forEach { merged[it.id] = it }
                cloudList.forEach { cloud ->
                    val existing = merged[cloud.id]
                    val cloudUpdated = cloud.updatedAt?.toDate()?.time ?: 0L
                    val localUpdated = existing?.updatedAt?.toDate()?.time ?: 0L
                    if (existing == null || cloudUpdated >= localUpdated) {
                        merged[cloud.id] = cloud
                    }
                }
                merged.values.sortedByDescending {
                    it.updatedAt?.toDate()?.time ?: it.createdAt?.toDate()?.time ?: 0L
                }
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val availableFolders: StateFlow<List<String>> = combine(
        customFolders,
        conversations
    ) { custom, convs ->
        listOf(ChatFolderDefaults.ALL_FILTER) + ChatFolderDefaults.mergeOrderedFolders(
            customFolders = custom,
            conversationFolders = convs.map { it.folder }
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        listOf(ChatFolderDefaults.ALL_FILTER) + ChatFolderDefaults.BUILT_IN_FOLDERS
    )

    val searchedConversations: StateFlow<List<Conversation>> = combine(
        _conversationSearchQuery,
        saveChatHistoryLocally,
        cloudSyncEnabled
    ) { query, saveLocal, syncEnabled ->
        Triple(query, saveLocal, syncEnabled)
    }.flatMapLatest { (query, saveLocal, syncEnabled) ->
        if (query.isBlank()) {
            conversations
        } else if (!saveLocal && isSignedIn && syncEnabled) {
            conversations.map { list ->
                val q = query.trim().lowercase()
                list.filter {
                    it.title.lowercase().contains(q) ||
                        it.lastMessagePreview.lowercase().contains(q) ||
                        it.folder.lowercase().contains(q)
                }
            }
        } else {
            localChatRepo.searchConversations(ownerId, query).catch { emit(emptyList()) }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val historyFilteredConversations: StateFlow<List<Conversation>> = combine(
        _historySearchQuery,
        saveChatHistoryLocally,
        cloudSyncEnabled
    ) { query, saveLocal, syncEnabled ->
        Triple(query, saveLocal, syncEnabled)
    }.flatMapLatest { (query, saveLocal, syncEnabled) ->
        if (query.isBlank()) {
            conversations
        } else if (!saveLocal && isSignedIn && syncEnabled) {
            conversations.map { list ->
                val q = query.trim().lowercase()
                list.filter {
                    it.title.lowercase().contains(q) ||
                        it.lastMessagePreview.lowercase().contains(q) ||
                        it.folder.lowercase().contains(q)
                }
            }
        } else {
            localChatRepo.searchConversations(ownerId, query).catch { emit(emptyList()) }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val historySmartMatches: StateFlow<List<MatchedConversationResult>> = combine(
        _historySearchQuery,
        conversations,
        localChatRepo.observeRecentMessages(ownerId, 600).catch { emit(emptyList()) }
    ) { query, convList, recentMsgs ->
        if (query.isBlank()) {
            emptyList()
        } else {
            SmartConversationMatcher.rankConversations(
                query = query,
                conversations = convList,
                messagesByConversation = recentMsgs.groupBy { it.conversationId }
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun updateConversationSearchQuery(query: String) {
        _conversationSearchQuery.value = query
    }

    fun updateHistorySearchQuery(query: String) {
        _historySearchQuery.value = query
    }

    fun selectFolderFilter(folder: String) {
        _selectedFolderFilter.value = folder.ifBlank { ChatFolderDefaults.ALL_FILTER }
    }

    fun setNewChatFolder(folder: String?) {
        val cleaned = folder?.takeIf { it.isNotBlank() && !it.equals(ChatFolderDefaults.ALL_FILTER, ignoreCase = true) }
            ?.let { ChatFolderDefaults.normalize(it) }
        _newChatFolder.value = cleaned
        if (cleaned != null) {
            viewModelScope.launch { localPrefs.addCustomFolder(cleaned) }
        }
    }

    val activeMessages: StateFlow<List<ChatMessage>> = combine(
        _activeConversationId,
        saveChatHistoryLocally,
        cloudSyncEnabled
    ) { convId, saveLocal, syncEnabled ->
        Triple(convId, saveLocal, syncEnabled)
    }.flatMapLatest { (convId, saveLocal, syncEnabled) ->
        if (convId.isNullOrBlank()) {
            flowOf(emptyList())
        } else if (!saveLocal && isSignedIn && currentUserId != null && syncEnabled) {
            repository.observeMessages(currentUserId, convId).catch { emit(emptyList()) }
        } else if (isSignedIn && currentUserId != null && syncEnabled) {
            localChatRepo.observeMessages(ownerId, convId)
                .catch { emit(emptyList()) }
                .flatMapLatest { localMsgs ->
                    if (localMsgs.isNotEmpty()) {
                        flowOf(localMsgs)
                    } else {
                        repository.observeMessages(currentUserId, convId).catch { emit(emptyList()) }
                    }
                }
        } else {
            localChatRepo.observeMessages(ownerId, convId).catch { emit(emptyList()) }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val localMessageCount: StateFlow<Int> = localChatRepo.countMessages(ownerId)
        .catch { emit(0) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    private val _localMediaCacheBytes = MutableStateFlow(0L)
    val localMediaCacheBytes: StateFlow<Long> = _localMediaCacheBytes.asStateFlow()

    val bigAppleGallery: StateFlow<List<BigAppleGalleryItem>> = localPrefs.galleryFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val guestUsage: StateFlow<Pair<Int, Long>> = localPrefs.guestUsageFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0 to 0L)

    val boltPointsLedger: StateFlow<BoltPointsLedger> = localPrefs.boltPointsLedgerFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), BoltPointsLedger())

    val boltExchangeWallet: StateFlow<BoltExchangeWallet> = localPrefs.boltExchangeWalletFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, BoltExchangeWallet())

    private val _usageRangeDays = MutableStateFlow(7)
    val usageRangeDays: StateFlow<Int> = _usageRangeDays.asStateFlow()

    private val _activeSecondProgress = MutableStateFlow(0)
    val activeSecondProgress: StateFlow<Int> = _activeSecondProgress.asStateFlow()

    private var lastUserActivityMs: Long = System.currentTimeMillis()

    val bestStreakDays: StateFlow<Int> = localPrefs.bestStreakDaysFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val usageDashboardState: StateFlow<UsageDashboardState> = combine(
        localChatRepo.observeUserMessages(ownerId).catch { emit(emptyList()) },
        boltPointsLedger,
        _usageRangeDays,
        _activeSecondProgress,
        bestStreakDays
    ) { userMsgs, ledger, rangeDays, activeSec, persistedBest ->
        UsageStatsCalculator.buildDashboardState(
            userMessages = userMsgs,
            ledger = ledger,
            rangeDays = rangeDays,
            currentActiveSecondsProgress = activeSec,
            persistedBestStreak = persistedBest
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UsageDashboardState())

    val streakSummary: StateFlow<StreakSummary> = usageDashboardState
        .map { it.streakSummary }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), StreakSummary())

    val usageSummary: StateFlow<UsageSummary> = combine(
        userProfile,
        usageCounter,
        plans,
        guestUsage,
        boltExchangeWallet
    ) { profile, counter, planList, guestPair, wallet ->
        val now = System.currentTimeMillis()
        if (!isSignedIn) {
            val validCount = if (guestPair.second == 0L || now - guestPair.second >= 3_600_000L) 0 else guestPair.first
            computeGuestUsageSummary(validCount, wallet, now)
        } else {
            val tierId = profile?.planId ?: PlanTier.FREE.id
            val plan = MmcBoltRepository.normalizePlan(
                planList.firstOrNull { it.id == tierId } ?: MmcBoltRepository.defaultPlans().first()
            )
            val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
            val allAccessActive = wallet.hasActiveAllAccessPass(now)

            val qUsed = when (plan.questionWindow) {
                "rolling_hour" -> {
                    val start = counter?.hourlyWindowStartMs ?: 0L
                    if (start == 0L || now - start >= 3_600_000L) 0L else (counter?.hourlyQuestionsCount ?: 0L)
                }
                "daily" -> if (counter?.dailyDateKey == today) counter.dailyQuestionsCount else 0L
                else -> counter?.totalQuestions ?: 0L
            }

            val iUsed = when (plan.imageWindow) {
                "rolling_hour" -> {
                    val start = counter?.hourlyWindowStartMs ?: 0L
                    if (start == 0L || now - start >= 3_600_000L) 0L else (counter?.hourlyImagesCount ?: 0L)
                }
                "daily" -> if (counter?.dailyDateKey == today) counter.dailyImagesCount else 0L
                else -> counter?.totalImages ?: 0L
            }

            val qLabel = when {
                plan.questionWindow == "unlimited" || plan.questionLimit < 0 -> "Unlimited questions"
                allAccessActive -> "Unlimited (All-Access 24h)"
                else -> {
                    val rem = (plan.questionLimit - qUsed).coerceAtLeast(0L)
                    if (wallet.bonusQuestionsRemaining > 0) {
                        "$rem/${plan.questionLimit} + ${wallet.bonusQuestionsRemaining} BP"
                    } else {
                        "$rem / ${plan.questionLimit} left"
                    }
                }
            }

            val bigAppleAccessible = allAccessActive ||
                AssistantId.BIGAPPLE.name in plan.allowedAssistants ||
                (plan.id == PlanTier.FREE.id && plan.freeImagesEnabled) ||
                wallet.bonusImagesRemaining > 0

            val iLabel = when {
                !bigAppleAccessible -> "Locked on ${plan.name}"
                plan.imageWindow == "unlimited" || plan.imageLimit < 0 -> "Unlimited images"
                else -> {
                    val remPlan = if (AssistantId.BIGAPPLE.name in plan.allowedAssistants || (plan.id == PlanTier.FREE.id && plan.freeImagesEnabled)) {
                        (plan.imageLimit - iUsed).coerceAtLeast(0L)
                    } else {
                        0L
                    }
                    when {
                        wallet.bonusImagesRemaining > 0 && remPlan > 0L -> "$remPlan/${plan.imageLimit} + ${wallet.bonusImagesRemaining} BP"
                        wallet.bonusImagesRemaining > 0 -> "${wallet.bonusImagesRemaining} BP credits left"
                        else -> "$remPlan / ${plan.imageLimit} left"
                    }
                }
            }

            val resetLabel = when {
                allAccessActive -> "All-Access Pass: ${PlanCatalogHelper.formatRemainingDuration(wallet.allAccessPassExpiresAtMs, now)}"
                plan.questionWindow == "rolling_hour" -> "Resets on rolling 60-minute window"
                plan.questionWindow == "daily" -> "Resets daily at midnight"
                else -> "Unlimited application-level tier"
            }

            val baseQLimitReached = !allAccessActive &&
                plan.questionWindow != "unlimited" &&
                plan.questionLimit >= 0 &&
                qUsed >= plan.questionLimit
            val baseILimitReached = !bigAppleAccessible ||
                (plan.imageWindow != "unlimited" &&
                    plan.imageLimit >= 0 &&
                    (AssistantId.BIGAPPLE.name !in plan.allowedAssistants && !(plan.id == PlanTier.FREE.id && plan.freeImagesEnabled) || iUsed >= plan.imageLimit))

            UsageSummary(
                planName = plan.name,
                questionsRemainingLabel = qLabel,
                imagesRemainingLabel = iLabel,
                resetWindowLabel = resetLabel,
                questionsUsed = qUsed,
                questionsLimit = plan.questionLimit,
                imagesUsed = iUsed,
                imagesLimit = plan.imageLimit,
                isQuestionLimitReached = baseQLimitReached && wallet.bonusQuestionsRemaining <= 0,
                isImageLimitReached = !bigAppleAccessible || (baseILimitReached && wallet.bonusImagesRemaining <= 0)
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UsageSummary())

    // Composer & UI State
    private val _selectedAssistant = MutableStateFlow(AssistantId.FRIDAY)
    val selectedAssistant: StateFlow<AssistantId> = _selectedAssistant.asStateFlow()

    private val _composerText = MutableStateFlow("")
    val composerText: StateFlow<String> = _composerText.asStateFlow()

    private val _pendingAttachments = MutableStateFlow<List<PendingAttachment>>(emptyList())
    val pendingAttachments: StateFlow<List<PendingAttachment>> = _pendingAttachments.asStateFlow()

    private val _isStreaming = MutableStateFlow(false)
    val isStreaming: StateFlow<Boolean> = _isStreaming.asStateFlow()

    private val _streamingContent = MutableStateFlow("")
    val streamingContent: StateFlow<String> = _streamingContent.asStateFlow()

    private val _streamingThoughtSummary = MutableStateFlow("")
    val streamingThoughtSummary: StateFlow<String> = _streamingThoughtSummary.asStateFlow()

    private val _editingMessageId = MutableStateFlow<String?>(null)
    val editingMessageId: StateFlow<String?> = _editingMessageId.asStateFlow()

    private val _activeModal = MutableStateFlow<ActiveModal>(ActiveModal.None)
    val activeModal: StateFlow<ActiveModal> = _activeModal.asStateFlow()

    private val _authDialogReason = MutableStateFlow<AuthDialogReason?>(null)
    val authDialogReason: StateFlow<AuthDialogReason?> = _authDialogReason.asStateFlow()

    private val _bigAppleState = MutableStateFlow<BigAppleUiState>(BigAppleUiState.Idle)
    val bigAppleState: StateFlow<BigAppleUiState> = _bigAppleState.asStateFlow()

    private val _shareState = MutableStateFlow<ShareUiState>(ShareUiState.Idle)
    val shareState: StateFlow<ShareUiState> = _shareState.asStateFlow()

    private val _sharedViewerState = MutableStateFlow<SharedViewerUiState>(SharedViewerUiState.Idle)
    val sharedViewerState: StateFlow<SharedViewerUiState> = _sharedViewerState.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _aiErrorMessage = MutableStateFlow<String?>(null)
    val aiErrorMessage: StateFlow<String?> = _aiErrorMessage.asStateFlow()

    private val _isGeneratingImageInChat = MutableStateFlow(false)
    val isGeneratingImageInChat: StateFlow<Boolean> = _isGeneratingImageInChat.asStateFlow()

    private val _generatingImageRequest = MutableStateFlow<ChatImageCommand?>(null)
    val generatingImageRequest: StateFlow<ChatImageCommand?> = _generatingImageRequest.asStateFlow()

    private val _deepResearchModeEnabled = MutableStateFlow(false)
    val deepResearchModeEnabled: StateFlow<Boolean> = _deepResearchModeEnabled.asStateFlow()

    private val _deepResearchProgress = MutableStateFlow<DeepResearchProgress?>(null)
    val deepResearchProgress: StateFlow<DeepResearchProgress?> = _deepResearchProgress.asStateFlow()

    private val _streamingGroundingSources = MutableStateFlow<List<GroundingSource>>(emptyList())
    val streamingGroundingSources: StateFlow<List<GroundingSource>> = _streamingGroundingSources.asStateFlow()

    val liveVoiceState: StateFlow<LiveVoiceUiState> = liveVoiceManager.uiState

    private val aiImageStudioEngine = AiImageStudioEngine(aiService)
    private var activeGenerationJob: Job? = null
    private val generationTokenCounter = AtomicLong(0L)
    private val inMemoryPendingCloudMsgIds: MutableSet<String> = Collections.synchronizedSet(mutableSetOf())
    private var hasManuallySelectedAssistant = false

    init {
        viewModelScope.launch {
            val savedAssistant = localPrefs.selectedAssistantFlow.first()
            if (savedAssistant != AssistantId.BIGAPPLE &&
                _activeConversationId.value == null &&
                !hasManuallySelectedAssistant
            ) {
                if (isAssistantAccessible(savedAssistant)) {
                    _selectedAssistant.value = savedAssistant
                } else if (isSignedIn) {
                    userProfile.first { it != null }
                    if (_activeConversationId.value == null &&
                        !hasManuallySelectedAssistant &&
                        isAssistantAccessible(savedAssistant)
                    ) {
                        _selectedAssistant.value = savedAssistant
                    }
                }
            }
        }

        viewModelScope.launch {
            usageDashboardState.collect { state ->
                if (state.activeDaysStreak > bestStreakDays.value) {
                    localPrefs.updateBestStreakIfHigher(state.activeDaysStreak)
                }
            }
        }

        viewModelScope.launch {
            val persistLocal = localPrefs.saveChatHistoryLocallyFlow.first()
            if (!persistLocal) {
                localChatRepo.clearUserHistory(ownerId)
            } else {
                val retentionDays = localPrefs.localHistoryRetentionDaysFlow.first()
                if (retentionDays > 0) {
                    localChatRepo.pruneExpiredConversations(ownerId, retentionDays)
                }
            }
            _localMediaCacheBytes.value = localPrefs.computeLocalMediaCacheBytes()
        }

        if (isSignedIn && currentUserId != null) {
            val firebaseUser = Firebase.auth.currentUser
            viewModelScope.launch {
                if (firebaseUser != null) {
                    repository.ensureUserProfile(firebaseUser)
                    _isAdmin.value = repository.checkIsAdmin(
                        uid = firebaseUser.uid,
                        email = firebaseUser.email,
                        emailVerified = firebaseUser.isEmailVerified
                    )
                }
            }
            viewModelScope.launch {
                cloudSyncEnabled.flatMapLatest { syncEnabled ->
                    if (!syncEnabled) {
                        _cloudConversations.value = emptyList()
                        _cloudSyncStatus.value = CloudSyncStatus.Paused
                        flowOf<List<Conversation>?>(null)
                    } else {
                        performCloudSync(reason = "listener_start", hydrateMessages = true, showBanner = false)
                        repository.observeConversations(currentUserId)
                            .map<List<Conversation>, List<Conversation>?> { it }
                            .catch { e ->
                                Log.w(TAG, "Cloud conversations sync warning", e)
                                _cloudSyncStatus.value = CloudSyncStatus.Error(
                                    e.localizedMessage ?: "Cloud sync unavailable"
                                )
                                emit(null)
                            }
                    }
                }.collect { cloudConvs ->
                    if (cloudConvs != null) {
                        _cloudConversations.value = cloudConvs
                        val localConvs = localChatRepo.getAllConversations(currentUserId)
                        val knownIds = localPrefs.getKnownCloudConvIds(currentUserId)
                        val diff = CloudSyncUtils.computeConversationSyncDiff(
                            localConversations = localConvs,
                            cloudConversations = cloudConvs,
                            previouslySyncedIds = knownIds
                        )
                        if (saveChatHistoryLocally.value) {
                            localChatRepo.syncCloudConversations(
                                ownerId = currentUserId,
                                cloudConversations = cloudConvs,
                                pruneIds = diff.removedFromCloudIdsToPrune
                            )
                        }
                        val updatedKnown = (knownIds - diff.removedFromCloudIdsToPrune.toSet()) +
                            cloudConvs.map { it.id }
                        localPrefs.saveKnownCloudConvIds(currentUserId, updatedKnown)
                        val syncedAt = System.currentTimeMillis()
                        localPrefs.setLastCloudSyncMs(syncedAt)
                        _cloudSyncStatus.value = CloudSyncStatus.Synced(syncedAt, cloudConvs.size)
                    }
                }
            }
            viewModelScope.launch {
                combine(_activeConversationId, cloudSyncEnabled) { convId, syncEnabled ->
                    if (syncEnabled) convId else null
                }.flatMapLatest { convId ->
                    if (convId.isNullOrBlank()) {
                        flowOf<Pair<String?, List<ChatMessage>>>(null to emptyList())
                    } else {
                        repository.observeMessages(currentUserId, convId)
                            .map<List<ChatMessage>, Pair<String?, List<ChatMessage>>> { convId to it }
                            .catch { emit(convId to emptyList()) }
                    }
                }.collect { (convId, cloudMsgs) ->
                    if (!convId.isNullOrBlank() && saveChatHistoryLocally.value) {
                        val isKnownInCloud = _cloudConversations.value.any { it.id == convId }
                        if (cloudMsgs.isNotEmpty() || isKnownInCloud) {
                            val cloudIds = cloudMsgs.map { it.id }.toSet()
                            if (cloudIds.isNotEmpty()) {
                                inMemoryPendingCloudMsgIds.removeAll(cloudIds)
                                localPrefs.clearPendingCloudMessageIds(currentUserId, cloudIds)
                            }
                            val protectedIds = inMemoryPendingCloudMsgIds.toSet() +
                                localPrefs.getPendingCloudMessageIds(currentUserId)
                            val parentConv = conversations.value.firstOrNull { it.id == convId }
                            localChatRepo.syncCloudMessages(
                                ownerId = currentUserId,
                                conversationId = convId,
                                cloudMessages = cloudMsgs,
                                fallbackConversation = parentConv,
                                pruneRemoteDeleted = isKnownInCloud &&
                                    cloudMsgs.isNotEmpty() &&
                                    !_isStreaming.value &&
                                    !_isGeneratingImageInChat.value,
                                protectedMessageIds = protectedIds
                            )
                        }
                    }
                }
            }
        } else {
            _cloudSyncStatus.value = CloudSyncStatus.LocalOnly
        }
    }

    fun isAssistantAccessible(assistant: AssistantId): Boolean {
        val sysEnabled = assistant.name in publicConfig.value.enabledAssistants
        if (!sysEnabled && !_isAdmin.value) return false
        val wallet = boltExchangeWallet.value
        val now = System.currentTimeMillis()
        if (wallet.hasActiveAllAccessPass(now)) return true
        when (assistant) {
            AssistantId.MMC_BOLT -> if (wallet.hasActiveBoltPass(now)) return true
            AssistantId.CODDER -> if (wallet.hasActiveCodderPass(now)) return true
            AssistantId.BIGAPPLE -> if (wallet.bonusImagesRemaining > 0) return true
            AssistantId.FRIDAY -> Unit
        }
        if (!isSignedIn) {
            return assistant == AssistantId.FRIDAY || assistant == AssistantId.BIGAPPLE
        }
        val profile = userProfile.value
        val planId = profile?.planId ?: PlanTier.FREE.id
        val plan = MmcBoltRepository.normalizePlan(
            plans.value.firstOrNull { it.id == planId } ?: MmcBoltRepository.defaultPlans().first()
        )
        if (assistant == AssistantId.BIGAPPLE && plan.id == PlanTier.FREE.id && plan.freeImagesEnabled) {
            return true
        }
        return assistant.name in plan.allowedAssistants
    }

    fun setUsageRangeDays(days: Int) {
        _usageRangeDays.value = days.coerceIn(7, 30)
    }

    fun recordUserActivity(nowMs: Long = System.currentTimeMillis()) {
        lastUserActivityMs = nowMs
    }

    fun onActiveEngagementTick(nowMs: Long = System.currentTimeMillis()) {
        val isActivelyEngaged = _isStreaming.value || (nowMs - lastUserActivityMs) <= 60_000L
        if (!isActivelyEngaged) return
        val nextSec = _activeSecondProgress.value + 1
        if (nextSec >= 60) {
            _activeSecondProgress.value = 0
            val todayKey = UsageStatsCalculator.dateKeyForMs(nowMs)
            val pointsForMinute = UsageStatsCalculator.pointsPerMinuteForPlan(userProfile.value?.planId)
            viewModelScope.launch {
                localPrefs.creditBoltPointsForActiveMinute(
                    dateKey = todayKey,
                    pointsPerMinute = pointsForMinute
                )
            }
        } else {
            _activeSecondProgress.value = nextSec
        }
    }

    fun redeemBoltReward(reward: BoltExchangeRewardId) {
        recordUserActivity()
        viewModelScope.launch {
            localPrefs.redeemBoltReward(reward)
                .onSuccess { item ->
                    _statusBanner.value = "Redeemed ${item.title}: ${item.detail}"
                }
                .onFailure { err ->
                    _statusBanner.value = err.localizedMessage ?: "Not enough Bolt Points."
                }
        }
    }

    fun updateComposerText(text: String) {
        if (text != _composerText.value) {
            recordUserActivity()
        }
        _composerText.value = text
    }

    fun addAttachment(attachment: PendingAttachment) {
        _pendingAttachments.value = (_pendingAttachments.value + attachment).take(4)
    }

    fun removeAttachment(id: String) {
        _pendingAttachments.value = _pendingAttachments.value.filterNot { it.id == id }
    }

    fun notifyStatus(message: String) {
        _statusBanner.value = message
    }

    fun clearBanner() {
        _statusBanner.value = null
    }

    fun dismissAiError() {
        _aiErrorMessage.value = null
    }

    fun retryLastAiRequest() {
        _aiErrorMessage.value = null
        val msgs = activeMessages.value
        if (msgs.any { it.role == "user" } && _activeConversationId.value != null) {
            regenerateLastResponse()
        } else if (_composerText.value.isNotBlank()) {
            sendMessage()
        }
    }

    fun showModal(modal: ActiveModal) {
        _activeModal.value = modal
        if (modal == ActiveModal.Settings) {
            refreshLocalStorageStats()
        }
    }

    fun dismissModal() {
        if (_activeModal.value == ActiveModal.LiveVoice) {
            liveVoiceManager.stop()
        }
        _activeModal.value = ActiveModal.None
    }

    fun openLiveVoiceModal() {
        recordUserActivity()
        val assistant = _selectedAssistant.value
        if (!isAssistantAccessible(assistant)) {
            if (!isSignedIn) _authDialogReason.value = AuthDialogReason.LockedAssistant(assistant)
            else _activeModal.value = ActiveModal.UpgradePlans
            return
        }
        stopGeneration()
        _activeModal.value = ActiveModal.LiveVoice
        liveVoiceManager.start(assistant = assistant, preferredLanguage = language.value)
    }

    fun reconnectLiveVoice() {
        recordUserActivity()
        liveVoiceManager.start(assistant = _selectedAssistant.value, preferredLanguage = language.value)
    }

    fun stopLiveVoice() {
        liveVoiceManager.stop()
    }

    suspend fun transcribeVoiceAudio(
        audioBytes: ByteArray,
        mimeType: String = "audio/mp4",
        preferredLanguage: String = language.value
    ): Result<String> {
        recordUserActivity()
        return aiService.transcribeSpeechAudio(
            audioBytes = audioBytes,
            mimeType = mimeType,
            preferredLanguage = preferredLanguage
        )
    }

    fun saveLiveVoiceTranscriptToChat(turns: List<LiveVoiceTurn>) {
        val cleanTurns = turns.filter { it.text.isNotBlank() }
        if (cleanTurns.isEmpty()) {
            dismissModal()
            return
        }
        recordUserActivity()
        liveVoiceManager.stop()
        _activeModal.value = ActiveModal.None

        viewModelScope.launch {
            val uid = currentUserId
            val activeOwnerId = if (isSignedIn && uid != null) uid else ownerId
            val syncToCloud = isSignedIn && uid != null && cloudSyncEnabled.value
            val assistant = if (_selectedAssistant.value == AssistantId.BIGAPPLE) {
                AssistantId.MMC_BOLT
            } else {
                _selectedAssistant.value
            }
            var convId = _activeConversationId.value
            val existingCount = activeMessages.value.size

            val firstUserText = cleanTurns.firstOrNull { it.role == "user" }?.text
                ?: cleanTurns.first().text
            val titleSnippet = "Voice: ${firstUserText.take(40)}"

            if (convId == null) {
                val targetFolder = resolveFolderForNewChat(assistant)
                convId = if (syncToCloud && uid != null) {
                    val genId = "conv_${UUID.randomUUID().toString().replace("-", "").take(20)}"
                    val created = repository.createConversation(
                        uid = uid,
                        title = titleSnippet,
                        folder = targetFolder,
                        assistant = assistant,
                        conversationId = genId
                    )
                    if (created.isSuccess) {
                        recordCloudSyncWriteSuccess(uid, genId)
                    }
                    created.getOrElse { genId }
                } else if (isSignedIn && uid != null) {
                    "conv_${UUID.randomUUID().toString().replace("-", "").take(20)}"
                } else {
                    "guest_${UUID.randomUUID().toString().replace("-", "").take(16)}"
                }

                localChatRepo.saveConversation(
                    id = convId,
                    ownerId = activeOwnerId,
                    title = titleSnippet,
                    folder = targetFolder,
                    assistant = assistant,
                    lastMessagePreview = cleanTurns.last().text.take(140),
                    messageCount = cleanTurns.size.toLong()
                )
                _activeConversationId.value = convId
                _newChatFolder.value = null
                localPrefs.setLastActiveConversationId(ownerId, convId)
            }

            cleanTurns.forEachIndexed { idx, turn ->
                val role = if (turn.role == "assistant") "assistant" else "user"
                val genMsgId = if (isSignedIn) {
                    "msg_${UUID.randomUUID().toString().replace("-", "").take(20)}"
                } else {
                    "gmsg_${UUID.randomUUID().toString().replace("-", "").take(16)}"
                }
                val savedId = if (syncToCloud && uid != null) {
                    repository.saveMessage(
                        uid = uid,
                        conversationId = convId,
                        role = role,
                        assistant = assistant,
                        content = turn.text,
                        messageId = genMsgId
                    ).getOrElse { genMsgId }
                } else {
                    genMsgId
                }
                localChatRepo.saveMessage(
                    id = savedId,
                    ownerId = activeOwnerId,
                    conversationId = convId,
                    role = role,
                    assistant = assistant,
                    content = turn.text,
                    createdAtMs = turn.timestampMs + idx
                )
            }

            val totalCount = (existingCount + cleanTurns.size).toLong()
            val preview = cleanTurns.last().text.take(140)
            localChatRepo.updateConversationMeta(
                id = convId,
                activeAssistant = assistant,
                lastMessagePreview = preview,
                messageCount = totalCount
            )
            if (syncToCloud && uid != null) {
                repository.updateConversationMeta(
                    uid = uid,
                    conversationId = convId,
                    activeAssistant = assistant,
                    lastMessagePreview = preview,
                    exactMessageCount = totalCount
                ).onSuccess {
                    recordCloudSyncWriteSuccess(uid, convId)
                }
            }
            _statusBanner.value = "Saved ${cleanTurns.size} live voice message(s) to chat."
        }
    }

    override fun onCleared() {
        liveVoiceManager.destroy()
        super.onCleared()
    }

    fun showAuthDialog(reason: AuthDialogReason) {
        _authDialogReason.value = reason
    }

    fun dismissAuthDialog() {
        _authDialogReason.value = null
    }

    fun toggleTheme(currentlyDark: Boolean = themeMode.value != ThemeMode.LIGHT) {
        viewModelScope.launch {
            val next = ThemeMode.toggledFrom(currentlyDark)
            localPrefs.setThemeMode(next)
            if (isSignedIn && currentUserId != null) {
                repository.updateUserPreferences(currentUserId, preferredTheme = next.key)
            }
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            localPrefs.setThemeMode(mode)
            if (isSignedIn && currentUserId != null) {
                repository.updateUserPreferences(currentUserId, preferredTheme = mode.key)
            }
        }
    }

    fun setDynamicColorEnabled(enabled: Boolean) {
        viewModelScope.launch {
            localPrefs.setDynamicColorEnabled(enabled)
        }
    }

    fun setLanguage(lang: String) {
        viewModelScope.launch {
            localPrefs.setLanguage(lang)
            if (isSignedIn && currentUserId != null) {
                repository.updateUserPreferences(currentUserId, preferredLanguage = lang)
            }
        }
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            localPrefs.setNotificationsEnabled(enabled)
            if (isSignedIn && currentUserId != null) {
                repository.updateUserPreferences(currentUserId, notificationsEnabled = enabled)
            }
        }
    }

    fun setHandsFreeVoiceSend(enabled: Boolean) {
        viewModelScope.launch {
            localPrefs.setHandsFreeVoiceSend(enabled)
        }
    }

    fun setAutoReadAloud(enabled: Boolean) {
        viewModelScope.launch {
            localPrefs.setAutoReadAloud(enabled)
        }
    }

    fun setTtsSpeechRate(rate: Float) {
        viewModelScope.launch {
            localPrefs.setTtsSpeechRate(rate)
        }
    }

    fun setVoicePreferAudioRecording(enabled: Boolean) {
        viewModelScope.launch {
            localPrefs.setVoicePreferAudioRecording(enabled)
        }
    }

    fun setAutoScrollEnabled(enabled: Boolean) {
        viewModelScope.launch {
            localPrefs.setAutoScrollEnabled(enabled)
        }
    }

    fun toggleThinkingMode() {
        setThinkingModeEnabled(!thinkingModeEnabled.value)
    }

    fun setThinkingModeEnabled(enabled: Boolean) {
        recordUserActivity()
        viewModelScope.launch {
            localPrefs.setThinkingModeEnabled(enabled)
            _statusBanner.value = if (enabled) {
                "Deep Thinking mode enabled for step-by-step reasoning."
            } else {
                "Standard fast response mode enabled."
            }
        }
    }

    fun toggleWebSearch() {
        setWebSearchEnabled(!webSearchEnabled.value)
    }

    fun setWebSearchEnabled(enabled: Boolean) {
        recordUserActivity()
        viewModelScope.launch {
            localPrefs.setWebSearchEnabled(enabled)
            _statusBanner.value = if (enabled) {
                "Google Search grounding enabled for live web facts & citations."
            } else {
                "Google Search grounding disabled."
            }
        }
    }

    fun toggleDeepResearchMode() {
        recordUserActivity()
        val next = !_deepResearchModeEnabled.value
        _deepResearchModeEnabled.value = next
        _statusBanner.value = if (next) {
            "Deep Research mode enabled: multi-step web search + cited synthesis."
        } else {
            "Deep Research mode turned off."
        }
    }

    fun setDeepResearchModeEnabled(enabled: Boolean) {
        _deepResearchModeEnabled.value = enabled
    }

    fun openPresetLibrary(category: PromptLibraryCategory = PromptLibraryCategory.ALL) {
        recordUserActivity()
        _activeModal.value = ActiveModal.PresetLibrary(initialCategory = category)
    }

    fun applyPresetTemplate(
        template: PresetPromptTemplate,
        customInput: String = "",
        sendImmediately: Boolean
    ) {
        recordUserActivity()
        val resolvedAssistant = PresetPromptLibrary.resolveAssistantForTemplate(
            template = template,
            isAssistantAccessible = ::isAssistantAccessible
        )
        if (!isAssistantAccessible(resolvedAssistant)) {
            if (!isSignedIn) _authDialogReason.value = AuthDialogReason.LockedAssistant(resolvedAssistant)
            else _activeModal.value = ActiveModal.UpgradePlans
            return
        }

        hasManuallySelectedAssistant = true
        _selectedAssistant.value = resolvedAssistant
        viewModelScope.launch {
            localPrefs.setSelectedAssistant(resolvedAssistant)
        }

        if (_activeConversationId.value == null && _newChatFolder.value == null) {
            _newChatFolder.value = template.category.folderName
        }

        val composed = PresetPromptLibrary.composeFinalPrompt(
            template = template,
            customInput = customInput
        )
        _activeModal.value = ActiveModal.None

        if (sendImmediately) {
            sendMessage(
                overridePrompt = composed,
                forceThinking = template.recommendedThinking,
                forceWebSearch = template.recommendedWebSearch
            )
        } else {
            _composerText.value = composed
            if (template.recommendedWebSearch && !webSearchEnabled.value) {
                viewModelScope.launch { localPrefs.setWebSearchEnabled(true) }
            }
            if (template.recommendedThinking && !thinkingModeEnabled.value) {
                viewModelScope.launch { localPrefs.setThinkingModeEnabled(true) }
            }
            _statusBanner.value = "Loaded \"${template.title}\" for ${resolvedAssistant.displayName}."
        }
    }

    fun setSaveChatHistoryLocally(enabled: Boolean) {
        viewModelScope.launch {
            localPrefs.setSaveChatHistoryLocally(enabled)
            _statusBanner.value = if (enabled) {
                "Local chat history saving enabled."
            } else {
                "Local chat persistence disabled for future sessions."
            }
        }
    }

    fun setSaveMediaAttachmentsLocally(enabled: Boolean) {
        viewModelScope.launch {
            localPrefs.setSaveMediaAttachmentsLocally(enabled)
            _statusBanner.value = if (enabled) {
                "Local media & attachment caching enabled."
            } else {
                "Local media caching paused."
            }
        }
    }

    fun setLocalHistoryRetentionDays(days: Int) {
        viewModelScope.launch {
            localPrefs.setLocalHistoryRetentionDays(days)
            if (days > 0) {
                localChatRepo.pruneExpiredConversations(ownerId, days)
            }
            _statusBanner.value = if (days == 0) {
                "Local chat retention set to keep forever."
            } else {
                "Local chat retention set to $days days."
            }
        }
    }

    fun clearLocalChatHistory() {
        viewModelScope.launch {
            localChatRepo.clearUserHistory(ownerId)
            localPrefs.setLastActiveConversationId(ownerId, null)
            _activeConversationId.value = null
            _conversationSearchQuery.value = ""
            _historySearchQuery.value = ""
            _statusBanner.value = "Local chat history cleared."
        }
    }

    fun clearLocalMediaCache() {
        viewModelScope.launch {
            localPrefs.clearAllLocalMediaCache()
            _localMediaCacheBytes.value = 0L
            _statusBanner.value = "Cached images & attachments cleared."
        }
    }

    fun refreshLocalStorageStats() {
        viewModelScope.launch {
            _localMediaCacheBytes.value = localPrefs.computeLocalMediaCacheBytes()
        }
    }

    fun setCloudSyncEnabled(enabled: Boolean) {
        viewModelScope.launch {
            localPrefs.setCloudSyncEnabled(enabled)
            if (!isSignedIn || currentUserId == null) {
                _cloudSyncStatus.value = CloudSyncStatus.LocalOnly
                _statusBanner.value = if (enabled) {
                    "Cloud sync will start automatically once you sign in with Google."
                } else {
                    "Cloud sync paused."
                }
                return@launch
            }
            if (enabled) {
                _statusBanner.value = "Firestore cloud sync enabled."
                performCloudSync(reason = "toggle_enabled", hydrateMessages = true, showBanner = true)
            } else {
                _cloudSyncStatus.value = CloudSyncStatus.Paused
                _statusBanner.value = "Firestore cloud sync paused. Chats stay on this device."
            }
        }
    }

    fun syncChatHistoryNow(showBanner: Boolean = true) {
        if (!isSignedIn || currentUserId == null) {
            _cloudSyncStatus.value = CloudSyncStatus.LocalOnly
            if (showBanner) {
                _authDialogReason.value = AuthDialogReason.CloudHistorySync
            }
            return
        }
        viewModelScope.launch {
            if (!cloudSyncEnabled.value) {
                localPrefs.setCloudSyncEnabled(true)
            }
            performCloudSync(reason = "manual", hydrateMessages = true, showBanner = showBanner)
        }
    }

    private suspend fun performCloudSync(
        reason: String,
        hydrateMessages: Boolean,
        showBanner: Boolean
    ) {
        val uid = currentUserId?.takeIf { isSignedIn && it.isNotBlank() } ?: run {
            _cloudSyncStatus.value = CloudSyncStatus.LocalOnly
            return
        }
        if (!localPrefs.cloudSyncEnabledFlow.first()) {
            _cloudSyncStatus.value = CloudSyncStatus.Paused
            return
        }

        cloudSyncMutex.withLock {
            _cloudSyncStatus.value = CloudSyncStatus.Syncing("Syncing conversations…")
            try {
                // 1. Migrate any prior Guest Mode conversations to this Google account
                localChatRepo.migrateGuestConversationsToOwner(uid)

                // 2. Fetch cloud conversations & compute bidirectional diff
                val remoteConvs = repository.fetchConversations(uid).getOrThrow()
                val localConvs = localChatRepo.getAllConversations(uid)
                val knownIds = localPrefs.getKnownCloudConvIds(uid)
                val diff = CloudSyncUtils.computeConversationSyncDiff(
                    localConversations = localConvs,
                    cloudConversations = remoteConvs,
                    previouslySyncedIds = knownIds
                )

                val uploadedIds = mutableSetOf<String>()
                // 3. Push migrated guest or offline-created local conversations to Firestore
                diff.localConversationsToUpload.forEach { localConv ->
                    val msgs = localChatRepo.getMessagesForConversation(uid, localConv.id)
                    repository.pushConversationBundleToCloud(uid, localConv, msgs).getOrThrow()
                    uploadedIds.add(localConv.id)
                }

                // 4. Push any un-synced messages in conversations that exist both locally and remotely
                val remoteById = remoteConvs.associateBy { it.id }
                val pendingCloudIds = inMemoryPendingCloudMsgIds.toSet() +
                    localPrefs.getPendingCloudMessageIds(uid)
                localConvs.filter { it.id in remoteById }.forEach { localConv ->
                    val remoteConv = remoteById.getValue(localConv.id)
                    val localMsgs = localChatRepo.getMessagesForConversation(uid, localConv.id)
                    val hasPending = localMsgs.any { it.id in pendingCloudIds }
                    if (localMsgs.size > remoteConv.messageCount || hasPending) {
                        val remoteMsgs = repository.fetchMessages(uid, localConv.id).getOrNull()
                        val remoteIds = remoteMsgs?.map { it.id }?.toSet().orEmpty()
                        val needsUpload = remoteMsgs == null || localMsgs.any { it.id !in remoteIds }
                        if (needsUpload) {
                            repository.pushConversationBundleToCloud(uid, localConv, localMsgs)
                                .onSuccess {
                                    val pushedIds = localMsgs.map { it.id }
                                    inMemoryPendingCloudMsgIds.removeAll(pushedIds.toSet())
                                    localPrefs.clearPendingCloudMessageIds(uid, pushedIds)
                                }
                        } else if (hasPending) {
                            val alreadySynced = localMsgs.map { it.id }.filter { it in remoteIds }
                            if (alreadySynced.isNotEmpty()) {
                                inMemoryPendingCloudMsgIds.removeAll(alreadySynced.toSet())
                                localPrefs.clearPendingCloudMessageIds(uid, alreadySynced)
                            }
                        }
                    }
                }

                // 5. Refresh cloud snapshot if we uploaded new conversations
                val finalCloudConvs = if (uploadedIds.isNotEmpty()) {
                    repository.fetchConversations(uid).getOrElse { remoteConvs }
                } else {
                    remoteConvs
                }
                _cloudConversations.value = finalCloudConvs

                if (saveChatHistoryLocally.value) {
                    localChatRepo.syncCloudConversations(
                        ownerId = uid,
                        cloudConversations = finalCloudConvs,
                        pruneIds = diff.removedFromCloudIdsToPrune
                    )
                    if (hydrateMessages) {
                        val currentPendingIds = inMemoryPendingCloudMsgIds.toSet() +
                            localPrefs.getPendingCloudMessageIds(uid)
                        // Hydrate recent / uncached threads so switching devices has full messages ready offline
                        finalCloudConvs.take(25).forEach { cloudConv ->
                            val cachedMsgs = localChatRepo.getMessagesForConversation(uid, cloudConv.id)
                            if (cachedMsgs.size < cloudConv.messageCount) {
                                val remoteMsgs = repository.fetchMessages(uid, cloudConv.id).getOrNull()
                                if (remoteMsgs != null) {
                                    val syncedIds = remoteMsgs.map { it.id }.toSet()
                                    if (syncedIds.isNotEmpty()) {
                                        inMemoryPendingCloudMsgIds.removeAll(syncedIds)
                                        localPrefs.clearPendingCloudMessageIds(uid, syncedIds)
                                    }
                                    localChatRepo.syncCloudMessages(
                                        ownerId = uid,
                                        conversationId = cloudConv.id,
                                        cloudMessages = remoteMsgs,
                                        fallbackConversation = cloudConv,
                                        pruneRemoteDeleted = remoteMsgs.isNotEmpty(),
                                        protectedMessageIds = currentPendingIds
                                    )
                                }
                            }
                        }
                    }
                }

                val updatedKnown = ((knownIds - diff.removedFromCloudIdsToPrune.toSet()) +
                    finalCloudConvs.map { it.id } + uploadedIds).toSet()
                localPrefs.saveKnownCloudConvIds(uid, updatedKnown)

                val syncedAt = System.currentTimeMillis()
                localPrefs.setLastCloudSyncMs(syncedAt)
                _cloudSyncStatus.value = CloudSyncStatus.Synced(syncedAt, finalCloudConvs.size)
                if (showBanner) {
                    _statusBanner.value = "Synced ${finalCloudConvs.size} conversation(s) with Firestore."
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Cloud sync ($reason) failed", e)
                val msg = e.localizedMessage ?: "Cloud sync failed"
                _cloudSyncStatus.value = CloudSyncStatus.Error(msg)
                if (showBanner) {
                    _statusBanner.value = "Cloud sync failed: $msg"
                }
            }
        }
    }

    fun resetLocalSettings() {
        viewModelScope.launch {
            localPrefs.resetSettingsToDefaults()
            hasManuallySelectedAssistant = false
            _selectedAssistant.value = AssistantId.FRIDAY
            if (isSignedIn && currentUserId != null) {
                repository.updateUserPreferences(
                    uid = currentUserId,
                    preferredTheme = ThemeMode.DARK.key,
                    preferredLanguage = "en",
                    notificationsEnabled = true
                )
                performCloudSync(reason = "settings_reset", hydrateMessages = false, showBanner = false)
            }
            _statusBanner.value = "Local preferences reset to defaults."
        }
    }

    fun updateDisplayName(name: String) {
        if (!isSignedIn || currentUserId == null) return
        viewModelScope.launch {
            repository.updateUserPreferences(currentUserId, displayName = name)
                .onSuccess { _statusBanner.value = "Profile updated." }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Failed to update profile." }
        }
    }

    private fun isCloudConversationSyncActive(): Boolean =
        isSignedIn && currentUserId != null && cloudSyncEnabled.value

    private suspend fun markPendingCloudMessage(uid: String, messageId: String) {
        if (uid.isBlank() || messageId.isBlank()) return
        inMemoryPendingCloudMsgIds.add(messageId)
        localPrefs.markPendingCloudMessageId(uid, messageId)
    }

    private suspend fun recordCloudSyncWriteSuccess(uid: String, convId: String? = null) {
        if (convId != null) {
            localPrefs.addKnownCloudConvId(uid, convId)
        }
        val now = System.currentTimeMillis()
        localPrefs.setLastCloudSyncMs(now)
        _cloudSyncStatus.value = CloudSyncStatus.Synced(now, conversations.value.size.coerceAtLeast(1))
    }

    fun selectAssistant(assistant: AssistantId) {
        recordUserActivity()
        if (!isAssistantAccessible(assistant)) {
            if (!isSignedIn) {
                _authDialogReason.value = AuthDialogReason.LockedAssistant(assistant)
            } else {
                _statusBanner.value = "${assistant.displayName} is available on ${PlanTier.PRO.displayName} and ${PlanTier.MMC_PLUS.displayName} plans."
                _activeModal.value = ActiveModal.UpgradePlans
            }
            return
        }
        hasManuallySelectedAssistant = true
        _selectedAssistant.value = assistant
        if (assistant != AssistantId.BIGAPPLE) {
            viewModelScope.launch {
                localPrefs.setSelectedAssistant(assistant)
            }
        }
        val convId = _activeConversationId.value
        if (!convId.isNullOrBlank()) {
            viewModelScope.launch {
                localChatRepo.updateConversationMeta(convId, activeAssistant = assistant)
                if (isCloudConversationSyncActive() && currentUserId != null) {
                    repository.updateConversationMeta(currentUserId, convId, activeAssistant = assistant)
                }
            }
        }
    }

    fun startNewChat() {
        recordUserActivity()
        stopGeneration()
        _activeConversationId.value = null
        _editingMessageId.value = null
        _pendingAttachments.value = emptyList()
        _aiErrorMessage.value = null
        val filter = _selectedFolderFilter.value
        _newChatFolder.value = if (!filter.equals(ChatFolderDefaults.ALL_FILTER, ignoreCase = true)) {
            filter
        } else {
            null
        }
    }

    fun openConversation(conversation: Conversation) {
        recordUserActivity()
        stopGeneration()
        _activeConversationId.value = conversation.id
        _newChatFolder.value = null
        val parsed = AssistantId.fromRaw(conversation.activeAssistant)
        _selectedAssistant.value = if (isAssistantAccessible(parsed)) parsed else AssistantId.FRIDAY
        _editingMessageId.value = null
        _aiErrorMessage.value = null
        viewModelScope.launch {
            localPrefs.setLastActiveConversationId(ownerId, conversation.id)
        }
    }

    fun renameConversation(conversationId: String, newTitle: String) {
        if (newTitle.isBlank()) return
        viewModelScope.launch {
            localChatRepo.updateConversationMeta(conversationId, title = newTitle)
            if (isCloudConversationSyncActive() && currentUserId != null) {
                repository.updateConversationMeta(currentUserId, conversationId, title = newTitle)
                    .onSuccess { recordCloudSyncWriteSuccess(currentUserId) }
            }
        }
    }

    fun moveConversationToFolder(conversationId: String, folder: String) {
        val cleanFolder = ChatFolderDefaults.normalize(folder)
        viewModelScope.launch {
            localPrefs.addCustomFolder(cleanFolder)
            localChatRepo.updateConversationMeta(conversationId, folder = cleanFolder)
            if (isCloudConversationSyncActive() && currentUserId != null) {
                repository.updateConversationMeta(currentUserId, conversationId, folder = cleanFolder)
                    .onSuccess { recordCloudSyncWriteSuccess(currentUserId) }
            }
            _statusBanner.value = "Moved conversation to \"$cleanFolder\"."
        }
    }

    fun createFolder(rawName: String, assignToActiveChat: Boolean = false) {
        val trimmed = rawName.trim()
        if (trimmed.isBlank()) {
            _statusBanner.value = "Enter a folder name."
            return
        }
        viewModelScope.launch {
            val clean = localPrefs.addCustomFolder(trimmed)
            val activeId = _activeConversationId.value
            if (assignToActiveChat) {
                if (!activeId.isNullOrBlank()) {
                    localChatRepo.updateConversationMeta(activeId, folder = clean)
                    if (isCloudConversationSyncActive() && currentUserId != null) {
                        repository.updateConversationMeta(currentUserId, activeId, folder = clean)
                    }
                    _statusBanner.value = "Folder \"$clean\" created and chat organized."
                } else {
                    _newChatFolder.value = clean
                    _statusBanner.value = "Folder \"$clean\" created for your next chat."
                }
            } else {
                _selectedFolderFilter.value = clean
                _statusBanner.value = "Folder \"$clean\" created."
            }
        }
    }

    fun renameFolder(oldName: String, newRawName: String) {
        if (ChatFolderDefaults.isProtectedFolder(oldName)) {
            _statusBanner.value = "Default \"$oldName\" folder cannot be renamed."
            return
        }
        val trimmed = newRawName.trim()
        if (trimmed.isBlank()) {
            _statusBanner.value = "Enter a valid folder name."
            return
        }
        viewModelScope.launch {
            val cleanNew = localPrefs.renameCustomFolder(oldName, trimmed)
            val affected = conversations.value.filter { it.folder.equals(oldName, ignoreCase = true) }
            localChatRepo.reassignFolder(ownerId, oldName, cleanNew)
            if (isCloudConversationSyncActive() && currentUserId != null) {
                affected.forEach { conv ->
                    repository.updateConversationMeta(currentUserId, conv.id, folder = cleanNew)
                }
            }
            if (_selectedFolderFilter.value.equals(oldName, ignoreCase = true)) {
                _selectedFolderFilter.value = cleanNew
            }
            if (_newChatFolder.value?.equals(oldName, ignoreCase = true) == true) {
                _newChatFolder.value = cleanNew
            }
            _statusBanner.value = "Renamed folder to \"$cleanNew\"."
        }
    }

    fun deleteFolder(folderName: String) {
        if (ChatFolderDefaults.isProtectedFolder(folderName)) {
            _statusBanner.value = "Default \"$folderName\" folder cannot be deleted."
            return
        }
        viewModelScope.launch {
            localPrefs.removeCustomFolder(folderName)
            val affected = conversations.value.filter { it.folder.equals(folderName, ignoreCase = true) }
            localChatRepo.reassignFolder(ownerId, folderName, ChatFolderDefaults.DEFAULT_FOLDER)
            if (isCloudConversationSyncActive() && currentUserId != null) {
                affected.forEach { conv ->
                    repository.updateConversationMeta(
                        currentUserId,
                        conv.id,
                        folder = ChatFolderDefaults.DEFAULT_FOLDER
                    )
                }
            }
            if (_selectedFolderFilter.value.equals(folderName, ignoreCase = true)) {
                _selectedFolderFilter.value = ChatFolderDefaults.ALL_FILTER
            }
            if (_newChatFolder.value?.equals(folderName, ignoreCase = true) == true) {
                _newChatFolder.value = null
            }
            _statusBanner.value = "Folder \"$folderName\" removed. Chats moved to ${ChatFolderDefaults.DEFAULT_FOLDER}."
        }
    }

    private fun resolveFolderForNewChat(assistant: AssistantId): String {
        val explicit = _newChatFolder.value?.takeIf {
            it.isNotBlank() && !it.equals(ChatFolderDefaults.ALL_FILTER, ignoreCase = true)
        }
        if (explicit != null) return ChatFolderDefaults.normalize(explicit)
        val selectedFilter = _selectedFolderFilter.value.takeIf {
            it.isNotBlank() && !it.equals(ChatFolderDefaults.ALL_FILTER, ignoreCase = true)
        }
        if (selectedFilter != null) return ChatFolderDefaults.normalize(selectedFilter)
        return when (assistant) {
            AssistantId.FRIDAY -> "Homework"
            AssistantId.CODDER -> "Coding"
            AssistantId.BIGAPPLE -> "Images"
            AssistantId.MMC_BOLT -> ChatFolderDefaults.DEFAULT_FOLDER
        }
    }

    fun deleteConversation(conversationId: String) {
        if (_activeConversationId.value == conversationId) {
            _activeConversationId.value = null
        }
        viewModelScope.launch {
            if (lastActiveConversationId.value == conversationId) {
                localPrefs.setLastActiveConversationId(ownerId, null)
            }
            localChatRepo.deleteConversation(conversationId)
            if (isCloudConversationSyncActive() && currentUserId != null) {
                repository.deleteConversation(currentUserId, conversationId)
                    .onSuccess { recordCloudSyncWriteSuccess(currentUserId) }
            }
        }
    }

    fun beginEditMessage(message: ChatMessage) {
        _editingMessageId.value = message.id
        _composerText.value = message.content
    }

    fun cancelEditMessage() {
        _editingMessageId.value = null
        _composerText.value = ""
    }

    fun sendMessage(
        overridePrompt: String? = null,
        forceThinking: Boolean = false,
        forceWebSearch: Boolean = false
    ) {
        recordUserActivity()
        val rawPrompt = (overridePrompt ?: _composerText.value).trim()
        if (rawPrompt.isEmpty() || _isStreaming.value || _isGeneratingImageInChat.value) return

        if (publicConfig.value.maintenanceMode && !_isAdmin.value) {
            _statusBanner.value = "MMC BOLT is currently undergoing scheduled maintenance. Please check back shortly."
            return
        }

        if (userProfile.value?.banned == true) {
            _statusBanner.value = "Your account has been suspended. Please contact support."
            return
        }

        val assistant = _selectedAssistant.value
        if (AiImageStudioCommandParser.isIncompleteSlashImagePrefix(rawPrompt)) {
            if (overridePrompt == null || _composerText.value.trim() == rawPrompt) {
                _composerText.value = ""
            }
            _activeModal.value = ActiveModal.BigAppleStudio()
            return
        }

        val imageCommand = AiImageStudioCommandParser.extractChatImageCommand(rawPrompt, assistant)
        if (imageCommand != null) {
            val targetAssistant = if (assistant == AssistantId.BIGAPPLE) AssistantId.BIGAPPLE else assistant
            if (isSignedIn && !isAssistantAccessible(AssistantId.BIGAPPLE)) {
                _activeModal.value = ActiveModal.UpgradePlans
                return
            }
            val attachments = _pendingAttachments.value
            val restoredDraftOnAbort = overridePrompt == null || _composerText.value.trim() == rawPrompt
            if (restoredDraftOnAbort) {
                _composerText.value = ""
            }
            _pendingAttachments.value = emptyList()
            _editingMessageId.value = null
            _aiErrorMessage.value = null
            val genToken = generationTokenCounter.incrementAndGet()
            activeGenerationJob?.cancel()
            activeGenerationJob = viewModelScope.launch {
                generateImageDirectlyInChat(
                    command = imageCommand,
                    displayPrompt = rawPrompt,
                    attachments = attachments,
                    assistantForMessage = targetAssistant,
                    restoredDraftOnAbort = restoredDraftOnAbort,
                    genToken = genToken
                )
            }
            return
        }

        if (!isAssistantAccessible(assistant)) {
            if (!isSignedIn) _authDialogReason.value = AuthDialogReason.LockedAssistant(assistant)
            else _activeModal.value = ActiveModal.UpgradePlans
            return
        }

        val isSlashResearch = rawPrompt.startsWith("/research ", ignoreCase = true)
        val isSlashSearch = rawPrompt.startsWith("/search ", ignoreCase = true)
        val effectivePrompt = when {
            isSlashResearch -> rawPrompt.substring(10).trim()
            isSlashSearch -> rawPrompt.substring(8).trim()
            else -> rawPrompt
        }
        if (effectivePrompt.isEmpty()) {
            _statusBanner.value = "Enter a topic or question after the command."
            return
        }
        val useDeepResearchForTurn = (_deepResearchModeEnabled.value || isSlashResearch) &&
            assistant != AssistantId.BIGAPPLE
        val useWebSearchForTurn = webSearchEnabled.value || isSlashSearch || forceWebSearch
        val useThinkingForTurn = thinkingModeEnabled.value || forceThinking

        val attachments = _pendingAttachments.value
        val editingId = _editingMessageId.value
        val restoredDraftOnAbort = overridePrompt == null || _composerText.value.trim() == rawPrompt
        if (restoredDraftOnAbort) {
            _composerText.value = ""
        }
        _pendingAttachments.value = emptyList()
        _editingMessageId.value = null
        _aiErrorMessage.value = null

        val genToken = generationTokenCounter.incrementAndGet()
        activeGenerationJob?.cancel()
        activeGenerationJob = viewModelScope.launch {
            if (!isSignedIn || currentUserId == null) {
                executeGuestChatTurn(
                    assistant = assistant,
                    prompt = effectivePrompt,
                    attachments = attachments,
                    editingMessageId = editingId,
                    restoredDraftOnAbort = restoredDraftOnAbort,
                    useThinking = useThinkingForTurn,
                    useWebSearch = useWebSearchForTurn,
                    useDeepResearch = useDeepResearchForTurn,
                    genToken = genToken
                )
            } else {
                executeCloudChatTurn(
                    uid = currentUserId,
                    assistant = assistant,
                    prompt = effectivePrompt,
                    attachments = attachments,
                    editingMessageId = editingId,
                    restoredDraftOnAbort = restoredDraftOnAbort,
                    useThinking = useThinkingForTurn,
                    useWebSearch = useWebSearchForTurn,
                    useDeepResearch = useDeepResearchForTurn,
                    genToken = genToken
                )
            }
        }
    }

    private enum class QuotaReservationSource {
        PLAN,
        GUEST_POOL,
        ALL_ACCESS_PASS,
        BONUS_QUESTION,
        BONUS_IMAGE
    }

    private data class QuotaReservationHandle(
        val cloudLogId: String? = null,
        val source: QuotaReservationSource
    )

    private suspend fun reserveChatTurnQuota(
        uid: String?,
        assistant: AssistantId
    ): Result<QuotaReservationHandle> {
        val now = System.currentTimeMillis()
        val hasAllAccess = boltExchangeWallet.value.hasActiveAllAccessPass(now)

        if (!isSignedIn || uid == null) {
            if (hasAllAccess) {
                return Result.success(QuotaReservationHandle(source = QuotaReservationSource.ALL_ACCESS_PASS))
            }
            if (localPrefs.reserveGuestQuestion(100)) {
                return Result.success(QuotaReservationHandle(source = QuotaReservationSource.GUEST_POOL))
            }
            if (localPrefs.consumeBonusQuestion()) {
                return Result.success(QuotaReservationHandle(source = QuotaReservationSource.BONUS_QUESTION))
            }
            return Result.failure(
                QuotaExceededLocalException(
                    "Guest limit of 100 requests/hour reached. Sign in with Google or redeem +50 Bonus Questions with Bolt Points."
                )
            )
        }

        val planId = userProfile.value?.planId ?: PlanTier.FREE.id
        val plan = MmcBoltRepository.normalizePlan(
            plans.value.firstOrNull { it.id == planId } ?: MmcBoltRepository.defaultPlans().first()
        )
        if (hasAllAccess) {
            val res = repository.reserveQuota(uid, plan, isImageRequest = false, assistantId = assistant, allowBonusQuestionBypass = true)
            return res.map { logId -> QuotaReservationHandle(cloudLogId = logId, source = QuotaReservationSource.ALL_ACCESS_PASS) }
        }

        val baseReserve = repository.reserveQuota(uid, plan, isImageRequest = false, assistantId = assistant)
        if (baseReserve.isSuccess) {
            return Result.success(QuotaReservationHandle(cloudLogId = baseReserve.getOrThrow(), source = QuotaReservationSource.PLAN))
        }
        val err = baseReserve.exceptionOrNull()
        if (err is QuotaExceededLocalException && localPrefs.consumeBonusQuestion()) {
            val bonusReserve = repository.reserveQuota(
                uid = uid,
                plan = plan,
                isImageRequest = false,
                assistantId = assistant,
                allowBonusQuestionBypass = true
            )
            if (bonusReserve.isSuccess) {
                return Result.success(
                    QuotaReservationHandle(
                        cloudLogId = bonusReserve.getOrThrow(),
                        source = QuotaReservationSource.BONUS_QUESTION
                    )
                )
            } else {
                localPrefs.refundBonusQuestion()
                return Result.failure(bonusReserve.exceptionOrNull() ?: err)
            }
        }
        return Result.failure(err ?: IllegalStateException("Usage limit reached."))
    }

    private suspend fun reserveImageTurnQuota(uid: String?): Result<QuotaReservationHandle> {
        val now = System.currentTimeMillis()
        val hasAllAccess = boltExchangeWallet.value.hasActiveAllAccessPass(now)

        if (!isSignedIn || uid == null) {
            if (localPrefs.consumeBonusImage()) {
                return Result.success(QuotaReservationHandle(source = QuotaReservationSource.BONUS_IMAGE))
            }
            if (hasAllAccess || localPrefs.reserveGuestQuestion(100)) {
                return Result.success(
                    QuotaReservationHandle(
                        source = if (hasAllAccess) QuotaReservationSource.ALL_ACCESS_PASS else QuotaReservationSource.GUEST_POOL
                    )
                )
            }
            return Result.failure(
                QuotaExceededLocalException(
                    "Guest limit of 100 requests/hour reached. Sign in or redeem a BIGAPPLE +5 Image Pack with BP points."
                )
            )
        }

        val planId = userProfile.value?.planId ?: PlanTier.FREE.id
        val plan = MmcBoltRepository.normalizePlan(
            plans.value.firstOrNull { it.id == planId } ?: MmcBoltRepository.defaultPlans().first()
        )
        val planAllowsBigApple = AssistantId.BIGAPPLE.name in plan.allowedAssistants ||
            (plan.id == PlanTier.FREE.id && plan.freeImagesEnabled)

        if (planAllowsBigApple) {
            val baseReserve = repository.reserveQuota(uid, plan, isImageRequest = true, assistantId = AssistantId.BIGAPPLE)
            if (baseReserve.isSuccess) {
                return Result.success(QuotaReservationHandle(cloudLogId = baseReserve.getOrThrow(), source = QuotaReservationSource.PLAN))
            }
            val err = baseReserve.exceptionOrNull()
            if (err is QuotaExceededLocalException && localPrefs.consumeBonusImage()) {
                val bonusReserve = repository.reserveQuota(
                    uid = uid,
                    plan = plan,
                    isImageRequest = true,
                    assistantId = AssistantId.BIGAPPLE,
                    allowBonusImageBypass = true
                )
                if (bonusReserve.isSuccess) {
                    return Result.success(QuotaReservationHandle(cloudLogId = bonusReserve.getOrThrow(), source = QuotaReservationSource.BONUS_IMAGE))
                } else {
                    localPrefs.refundBonusImage()
                    return Result.failure(bonusReserve.exceptionOrNull() ?: err)
                }
            }
            return Result.failure(err ?: IllegalStateException("Image limit reached."))
        } else {
            if (localPrefs.consumeBonusImage()) {
                val bonusReserve = repository.reserveQuota(
                    uid = uid,
                    plan = plan,
                    isImageRequest = true,
                    assistantId = AssistantId.BIGAPPLE,
                    allowBonusImageBypass = true
                )
                if (bonusReserve.isSuccess) {
                    return Result.success(QuotaReservationHandle(cloudLogId = bonusReserve.getOrThrow(), source = QuotaReservationSource.BONUS_IMAGE))
                } else {
                    localPrefs.refundBonusImage()
                    return Result.failure(bonusReserve.exceptionOrNull() ?: IllegalStateException("Image limit reached."))
                }
            }
            if (hasAllAccess) {
                val passReserve = repository.reserveQuota(
                    uid = uid,
                    plan = plan,
                    isImageRequest = true,
                    assistantId = AssistantId.BIGAPPLE,
                    allowBonusImageBypass = true
                )
                return passReserve.map { QuotaReservationHandle(cloudLogId = it, source = QuotaReservationSource.ALL_ACCESS_PASS) }
            }
            return Result.failure(
                QuotaExceededLocalException("BIGAPPLE image credits exhausted. Upgrade your plan or redeem an Image Pack in BP Exchange.")
            )
        }
    }

    private suspend fun finalizeTurnQuota(
        uid: String?,
        handle: QuotaReservationHandle,
        isImageRequest: Boolean,
        succeeded: Boolean,
        estTokens: Long = 0L
    ) = withContext(NonCancellable) {
        if (uid != null && handle.cloudLogId != null) {
            repository.finalizeOrRefundQuota(
                uid = uid,
                logId = handle.cloudLogId,
                isImageRequest = isImageRequest,
                succeeded = succeeded,
                estimatedTokens = if (succeeded) estTokens else 0L
            )
        }
        if (!succeeded) {
            when (handle.source) {
                QuotaReservationSource.GUEST_POOL -> localPrefs.refundGuestQuestion()
                QuotaReservationSource.BONUS_QUESTION -> localPrefs.refundBonusQuestion()
                QuotaReservationSource.BONUS_IMAGE -> localPrefs.refundBonusImage()
                QuotaReservationSource.PLAN,
                QuotaReservationSource.ALL_ACCESS_PASS -> Unit
            }
        }
    }

    private suspend fun executeGuestChatTurn(
        assistant: AssistantId,
        prompt: String,
        attachments: List<PendingAttachment>,
        editingMessageId: String?,
        restoredDraftOnAbort: Boolean,
        useThinking: Boolean = thinkingModeEnabled.value,
        useWebSearch: Boolean = false,
        useDeepResearch: Boolean = false,
        genToken: Long
    ) {
        val reservation = reserveChatTurnQuota(uid = null, assistant = assistant)
        val quotaHandle = reservation.getOrElse { err ->
            val msg = err.localizedMessage ?: "Guest limit reached."
            if (restoredDraftOnAbort && _composerText.value.isBlank() && generationTokenCounter.get() == genToken) {
                _composerText.value = prompt
            }
            _statusBanner.value = msg
            _aiErrorMessage.value = msg
            _authDialogReason.value = AuthDialogReason.GeneralSignIn
            return
        }

        var convId = _activeConversationId.value
        if (convId == null) {
            convId = "guest_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            val defaultFolder = resolveFolderForNewChat(assistant)
            localChatRepo.saveConversation(
                id = convId,
                ownerId = ownerId,
                title = prompt.take(48),
                folder = defaultFolder,
                assistant = assistant,
                lastMessagePreview = prompt.take(100),
                messageCount = 1L
            )
            _activeConversationId.value = convId
            _newChatFolder.value = null
            localPrefs.setLastActiveConversationId(ownerId, convId)
        }

        val currentMsgs = activeMessages.value
        val historyForModel = if (editingMessageId != null) {
            val idx = currentMsgs.indexOfFirst { it.id == editingMessageId }
            if (idx >= 0) {
                val toDelete = currentMsgs.drop(idx + 1).map { it.id }
                localChatRepo.deleteMessagesByIds(toDelete)
                localChatRepo.updateMessage(editingMessageId, content = prompt, edited = true)
                localChatRepo.refreshConversationSummaryFromMessages(ownerId, convId, assistant)
                currentMsgs.take(idx)
            } else {
                currentMsgs
            }
        } else {
            val firstAtt = attachments.firstOrNull()
            val savedPath = if (saveMediaAttachmentsLocally.value) {
                firstAtt?.bitmap?.let {
                    localPrefs.saveAttachmentBitmap(it).also {
                        _localMediaCacheBytes.value = localPrefs.computeLocalMediaCacheBytes()
                    }
                }
            } else {
                null
            }
            val userMsgId = "gmsg_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            localChatRepo.saveMessage(
                id = userMsgId,
                ownerId = ownerId,
                conversationId = convId,
                role = "user",
                assistant = assistant,
                content = prompt,
                attachmentType = firstAtt?.type,
                attachmentName = firstAtt?.name,
                localImagePath = savedPath,
                edited = false
            )
            localChatRepo.refreshConversationSummaryFromMessages(ownerId, convId, assistant)
            currentMsgs
        }

        if (generationTokenCounter.get() == genToken) {
            _isStreaming.value = true
            _streamingContent.value = ""
            _streamingThoughtSummary.value = ""
            _deepResearchProgress.value = null
            _streamingGroundingSources.value = emptyList()
        }
        var succeeded = false
        var localStreamedText = ""
        try {
            if (useDeepResearch) {
                aiService.streamDeepResearch(
                    topic = prompt,
                    assistant = assistant,
                    attachments = attachments,
                    preferredLanguage = language.value
                ).collect { progress ->
                    val queryHint = if (progress.queries.isNotEmpty()) {
                        " • ${progress.queries.joinToString(" · ")}"
                    } else {
                        ""
                    }
                    if (progress.draftReport.isNotBlank()) {
                        localStreamedText = progress.draftReport
                    }
                    if (generationTokenCounter.get() == genToken) {
                        _deepResearchProgress.value = progress
                        _streamingGroundingSources.value = progress.sources
                        _streamingThoughtSummary.value = "${progress.stage.label}$queryHint"
                        if (progress.draftReport.isNotBlank()) {
                            _streamingContent.value = progress.draftReport
                        }
                    }
                }
            } else {
                aiService.streamAssistantReply(
                    assistant = assistant,
                    userPrompt = prompt,
                    history = historyForModel,
                    attachments = attachments,
                    preferredLanguage = language.value,
                    thinkingEnabled = useThinking,
                    useGoogleSearch = useWebSearch
                ).collect { update ->
                    localStreamedText = update.text
                    if (generationTokenCounter.get() == genToken) {
                        _streamingContent.value = update.text
                        if (update.groundingSources.isNotEmpty()) {
                            _streamingGroundingSources.value = update.groundingSources
                        }
                        if (update.thoughtSummary.isNotBlank()) {
                            _streamingThoughtSummary.value = update.thoughtSummary
                        } else if (update.searchQueries.isNotEmpty()) {
                            _streamingThoughtSummary.value = "Google Search: ${update.searchQueries.joinToString(" · ")}"
                        }
                    }
                }
            }
            val finalReply = localStreamedText
            val replyMsgId = "gmsg_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            localChatRepo.saveMessage(
                id = replyMsgId,
                ownerId = ownerId,
                conversationId = convId,
                role = "assistant",
                assistant = assistant,
                content = finalReply
            )
            localChatRepo.updateConversationMeta(
                id = convId,
                activeAssistant = assistant,
                lastMessagePreview = finalReply.take(140),
                messageCount = (historyForModel.size + 2).toLong()
            )
            succeeded = true
        } catch (e: CancellationException) {
            val partial = localStreamedText
            if (partial.isNotBlank()) {
                val stopped = "$partial\n\n*(Stopped)*"
                withContext(NonCancellable) {
                    localChatRepo.saveMessage(
                        id = "gmsg_${UUID.randomUUID().toString().replace("-", "").take(16)}",
                        ownerId = ownerId,
                        conversationId = convId,
                        role = "assistant",
                        assistant = assistant,
                        content = stopped
                    )
                    localChatRepo.updateConversationMeta(
                        id = convId,
                        activeAssistant = assistant,
                        lastMessagePreview = stopped.take(140),
                        messageCount = (historyForModel.size + 2).toLong()
                    )
                }
                succeeded = true
            }
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Guest chat failed", e)
            val errMsg = e.localizedMessage ?: "Assistant is temporarily unavailable."
            _statusBanner.value = errMsg
            _aiErrorMessage.value = errMsg
        } finally {
            if (generationTokenCounter.get() == genToken) {
                _isStreaming.value = false
                _streamingContent.value = ""
                _streamingThoughtSummary.value = ""
                _deepResearchProgress.value = null
                _streamingGroundingSources.value = emptyList()
            }
            finalizeTurnQuota(uid = null, handle = quotaHandle, isImageRequest = false, succeeded = succeeded)
        }
    }

    private suspend fun executeCloudChatTurn(
        uid: String,
        assistant: AssistantId,
        prompt: String,
        attachments: List<PendingAttachment>,
        editingMessageId: String?,
        restoredDraftOnAbort: Boolean,
        useThinking: Boolean = thinkingModeEnabled.value,
        useWebSearch: Boolean = false,
        useDeepResearch: Boolean = false,
        genToken: Long
    ) {
        val reservation = reserveChatTurnQuota(uid = uid, assistant = assistant)
        val quotaHandle = reservation.getOrElse { err ->
            val errMsg = err.localizedMessage ?: "Usage limit reached."
            if (restoredDraftOnAbort && _composerText.value.isBlank() && generationTokenCounter.get() == genToken) {
                _composerText.value = prompt
            }
            _statusBanner.value = errMsg
            _aiErrorMessage.value = errMsg
            if (err is QuotaExceededLocalException) {
                _activeModal.value = ActiveModal.UpgradePlans
            }
            return
        }

        val syncToCloud = cloudSyncEnabled.value
        var convId = _activeConversationId.value
        if (convId == null) {
            val defaultFolder = resolveFolderForNewChat(assistant)
            val generatedConvId = "conv_${UUID.randomUUID().toString().replace("-", "").take(20)}"
            if (syncToCloud) {
                val created = repository.createConversation(
                    uid = uid,
                    title = prompt.take(48),
                    folder = defaultFolder,
                    assistant = assistant,
                    conversationId = generatedConvId
                )
                convId = created.getOrElse { generatedConvId }
                if (created.isSuccess) {
                    recordCloudSyncWriteSuccess(uid, convId)
                }
            } else {
                convId = generatedConvId
            }
            localChatRepo.saveConversation(
                id = convId,
                ownerId = uid,
                title = prompt.take(48),
                folder = defaultFolder,
                assistant = assistant,
                lastMessagePreview = prompt.take(100),
                messageCount = 1L
            )
            _activeConversationId.value = convId
            _newChatFolder.value = null
            localPrefs.setLastActiveConversationId(ownerId, convId)
        }

        val existingMessages = activeMessages.value
        val historyForModel = if (editingMessageId != null) {
            val idx = existingMessages.indexOfFirst { it.id == editingMessageId }
            if (idx >= 0) {
                val toDelete = existingMessages.drop(idx + 1).map { it.id }
                localChatRepo.deleteMessagesByIds(toDelete)
                localChatRepo.updateMessage(editingMessageId, content = prompt, edited = true)
                localChatRepo.refreshConversationSummaryFromMessages(uid, convId, assistant)
                if (syncToCloud) {
                    repository.deleteMessagesAfter(uid, convId, toDelete)
                    repository.updateMessage(uid, convId, editingMessageId, content = prompt, edited = true)
                }
                existingMessages.take(idx)
            } else {
                existingMessages
            }
        } else {
            val firstAtt = attachments.firstOrNull()
            val savedPath = if (saveMediaAttachmentsLocally.value) {
                firstAtt?.bitmap?.let {
                    localPrefs.saveAttachmentBitmap(it).also {
                        _localMediaCacheBytes.value = localPrefs.computeLocalMediaCacheBytes()
                    }
                }
            } else {
                null
            }
            val generatedUserMsgId = "msg_${UUID.randomUUID().toString().replace("-", "").take(20)}"
            val userMsgId = if (syncToCloud) {
                val saveRes = repository.saveMessage(
                    uid = uid,
                    conversationId = convId,
                    role = "user",
                    assistant = assistant,
                    content = prompt,
                    attachmentType = firstAtt?.type,
                    attachmentName = firstAtt?.name,
                    localImagePath = savedPath,
                    messageId = generatedUserMsgId
                )
                if (saveRes.isFailure) {
                    markPendingCloudMessage(uid, generatedUserMsgId)
                }
                saveRes.getOrElse { generatedUserMsgId }
            } else {
                markPendingCloudMessage(uid, generatedUserMsgId)
                generatedUserMsgId
            }
            localChatRepo.saveMessage(
                id = userMsgId,
                ownerId = uid,
                conversationId = convId,
                role = "user",
                assistant = assistant,
                content = prompt,
                attachmentType = firstAtt?.type,
                attachmentName = firstAtt?.name,
                localImagePath = savedPath
            )
            localChatRepo.refreshConversationSummaryFromMessages(uid, convId, assistant)
            existingMessages
        }

        if (generationTokenCounter.get() == genToken) {
            _isStreaming.value = true
            _streamingContent.value = ""
            _streamingThoughtSummary.value = ""
            _deepResearchProgress.value = null
            _streamingGroundingSources.value = emptyList()
        }
        var succeeded = false
        var finalReply = ""

        try {
            if (useDeepResearch) {
                aiService.streamDeepResearch(
                    topic = prompt,
                    assistant = assistant,
                    attachments = attachments,
                    preferredLanguage = language.value
                ).collect { progress ->
                    val queryHint = if (progress.queries.isNotEmpty()) {
                        " • ${progress.queries.joinToString(" · ")}"
                    } else {
                        ""
                    }
                    if (progress.draftReport.isNotBlank()) {
                        finalReply = progress.draftReport
                    }
                    if (generationTokenCounter.get() == genToken) {
                        _deepResearchProgress.value = progress
                        _streamingGroundingSources.value = progress.sources
                        _streamingThoughtSummary.value = "${progress.stage.label}$queryHint"
                        if (progress.draftReport.isNotBlank()) {
                            _streamingContent.value = progress.draftReport
                        }
                    }
                }
            } else {
                aiService.streamAssistantReply(
                    assistant = assistant,
                    userPrompt = prompt,
                    history = historyForModel,
                    attachments = attachments,
                    preferredLanguage = language.value,
                    thinkingEnabled = useThinking,
                    useGoogleSearch = useWebSearch
                ).collect { update ->
                    finalReply = update.text
                    if (generationTokenCounter.get() == genToken) {
                        _streamingContent.value = update.text
                        if (update.groundingSources.isNotEmpty()) {
                            _streamingGroundingSources.value = update.groundingSources
                        }
                        if (update.thoughtSummary.isNotBlank()) {
                            _streamingThoughtSummary.value = update.thoughtSummary
                        } else if (update.searchQueries.isNotEmpty()) {
                            _streamingThoughtSummary.value = "Google Search: ${update.searchQueries.joinToString(" · ")}"
                        }
                    }
                }
            }

            val generatedAssistantMsgId = "msg_${UUID.randomUUID().toString().replace("-", "").take(20)}"
            val assistantMsgId = if (syncToCloud) {
                val saveRes = repository.saveMessage(
                    uid = uid,
                    conversationId = convId,
                    role = "assistant",
                    assistant = assistantIdOrFallback(assistant),
                    content = finalReply,
                    messageId = generatedAssistantMsgId
                )
                if (saveRes.isFailure) {
                    markPendingCloudMessage(uid, generatedAssistantMsgId)
                }
                saveRes.getOrElse { generatedAssistantMsgId }
            } else {
                markPendingCloudMessage(uid, generatedAssistantMsgId)
                generatedAssistantMsgId
            }
            localChatRepo.saveMessage(
                id = assistantMsgId,
                ownerId = uid,
                conversationId = convId,
                role = "assistant",
                assistant = assistant,
                content = finalReply
            )
            localChatRepo.updateConversationMeta(
                id = convId,
                activeAssistant = assistant,
                lastMessagePreview = finalReply.take(140),
                messageCount = (historyForModel.size + 2).toLong()
            )
            if (syncToCloud) {
                repository.updateConversationMeta(
                    uid = uid,
                    conversationId = convId,
                    activeAssistant = assistant,
                    lastMessagePreview = finalReply.take(140),
                    exactMessageCount = (historyForModel.size + 2).toLong()
                ).onSuccess {
                    recordCloudSyncWriteSuccess(uid, convId)
                }
            }
            succeeded = true
        } catch (e: CancellationException) {
            val partial = finalReply
            if (partial.isNotBlank()) {
                val stopped = "$partial\n\n*(Stopped)*"
                withContext(NonCancellable) {
                    val genStoppedId = "msg_${UUID.randomUUID().toString().replace("-", "").take(20)}"
                    val stoppedId = if (syncToCloud) {
                        val saveRes = repository.saveMessage(uid, convId, "assistant", assistant, stopped, messageId = genStoppedId)
                        if (saveRes.isFailure) {
                            markPendingCloudMessage(uid, genStoppedId)
                        }
                        saveRes.getOrElse { genStoppedId }
                    } else {
                        markPendingCloudMessage(uid, genStoppedId)
                        genStoppedId
                    }
                    localChatRepo.saveMessage(
                        id = stoppedId,
                        ownerId = uid,
                        conversationId = convId,
                        role = "assistant",
                        assistant = assistant,
                        content = stopped
                    )
                    localChatRepo.updateConversationMeta(
                        id = convId,
                        activeAssistant = assistant,
                        lastMessagePreview = stopped.take(140),
                        messageCount = (historyForModel.size + 2).toLong()
                    )
                    if (syncToCloud) {
                        repository.updateConversationMeta(
                            uid = uid,
                            conversationId = convId,
                            activeAssistant = assistant,
                            lastMessagePreview = stopped.take(140),
                            exactMessageCount = (historyForModel.size + 2).toLong()
                        ).onSuccess {
                            recordCloudSyncWriteSuccess(uid, convId)
                        }
                    }
                }
                succeeded = true
            }
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Cloud chat failed", e)
            val errMsg = e.localizedMessage ?: "Assistant failed to respond."
            _statusBanner.value = errMsg
            _aiErrorMessage.value = errMsg
        } finally {
            if (generationTokenCounter.get() == genToken) {
                _isStreaming.value = false
                _streamingContent.value = ""
                _streamingThoughtSummary.value = ""
                _deepResearchProgress.value = null
                _streamingGroundingSources.value = emptyList()
            }
            val estTokens = ((prompt.length + finalReply.length) / 4L).coerceAtLeast(1L)
            finalizeTurnQuota(
                uid = uid,
                handle = quotaHandle,
                isImageRequest = false,
                succeeded = succeeded,
                estTokens = estTokens
            )
        }
    }

    private fun assistantIdOrFallback(assistant: AssistantId): AssistantId = assistant

    fun stopGeneration() {
        generationTokenCounter.incrementAndGet()
        activeGenerationJob?.cancel()
        activeGenerationJob = null
        _isStreaming.value = false
        _streamingContent.value = ""
        _streamingThoughtSummary.value = ""
        _isGeneratingImageInChat.value = false
        _generatingImageRequest.value = null
        _deepResearchProgress.value = null
        _streamingGroundingSources.value = emptyList()
        if (_bigAppleState.value is BigAppleUiState.Loading) {
            _bigAppleState.value = BigAppleUiState.Idle
        }
    }

    fun regenerateLastResponse() {
        recordUserActivity()
        if (_isStreaming.value || _isGeneratingImageInChat.value) return
        val msgs = activeMessages.value
        val lastUserIdx = msgs.indexOfLast { it.role == "user" }
        if (lastUserIdx < 0) return
        val lastUser = msgs[lastUserIdx]
        val trailingIdsToDelete = msgs.drop(lastUserIdx + 1).map { it.id }
        val convId = _activeConversationId.value ?: return
        val postRegenCount = (lastUserIdx + 2).toLong()
        _aiErrorMessage.value = null

        val genToken = generationTokenCounter.incrementAndGet()
        activeGenerationJob?.cancel()
        activeGenerationJob = viewModelScope.launch {
            if (!isSignedIn || currentUserId == null) {
                val assistant = AssistantId.fromRaw(lastUser.assistantId)
                val quotaHandle = reserveChatTurnQuota(uid = null, assistant = assistant).getOrElse { err ->
                    val errMsg = err.localizedMessage ?: "Guest limit reached."
                    _statusBanner.value = errMsg
                    _aiErrorMessage.value = errMsg
                    _authDialogReason.value = AuthDialogReason.GeneralSignIn
                    return@launch
                }
                if (trailingIdsToDelete.isNotEmpty()) {
                    localChatRepo.deleteMessagesByIds(trailingIdsToDelete)
                }
                val history = msgs.take(lastUserIdx)
                if (generationTokenCounter.get() == genToken) {
                    _isStreaming.value = true
                    _streamingContent.value = ""
                    _streamingThoughtSummary.value = ""
                    _deepResearchProgress.value = null
                    _streamingGroundingSources.value = emptyList()
                }
                var succeeded = false
                var localStreamedText = ""
                try {
                    aiService.streamAssistantReply(
                        assistant = assistant,
                        userPrompt = lastUser.content,
                        history = history,
                        attachments = emptyList(),
                        preferredLanguage = language.value,
                        thinkingEnabled = thinkingModeEnabled.value,
                        useGoogleSearch = webSearchEnabled.value
                    )
                        .collect { update ->
                            localStreamedText = update.text
                            if (generationTokenCounter.get() == genToken) {
                                _streamingContent.value = update.text
                                if (update.groundingSources.isNotEmpty()) {
                                    _streamingGroundingSources.value = update.groundingSources
                                }
                                if (update.thoughtSummary.isNotBlank()) {
                                    _streamingThoughtSummary.value = update.thoughtSummary
                                }
                            }
                        }
                    val finalReply = localStreamedText
                    localChatRepo.saveMessage(
                        id = "gmsg_${UUID.randomUUID().toString().replace("-", "").take(16)}",
                        ownerId = ownerId,
                        conversationId = convId,
                        role = "assistant",
                        assistant = assistant,
                        content = finalReply
                    )
                    localChatRepo.updateConversationMeta(
                        id = convId,
                        lastMessagePreview = finalReply.take(140),
                        messageCount = postRegenCount
                    )
                    succeeded = true
                } catch (e: CancellationException) {
                    val partial = localStreamedText
                    if (partial.isNotBlank()) {
                        val stopped = "$partial\n\n*(Stopped)*"
                        withContext(NonCancellable) {
                            localChatRepo.saveMessage(
                                id = "gmsg_${UUID.randomUUID().toString().replace("-", "").take(16)}",
                                ownerId = ownerId,
                                conversationId = convId,
                                role = "assistant",
                                assistant = assistant,
                                content = stopped
                            )
                            localChatRepo.updateConversationMeta(
                                id = convId,
                                lastMessagePreview = stopped.take(140),
                                messageCount = postRegenCount
                            )
                        }
                        succeeded = true
                    }
                    throw e
                } catch (e: Exception) {
                    Log.e(TAG, "Guest regenerate failed", e)
                    val errMsg = e.localizedMessage ?: "Regeneration failed."
                    _statusBanner.value = errMsg
                    _aiErrorMessage.value = errMsg
                } finally {
                    if (generationTokenCounter.get() == genToken) {
                        _isStreaming.value = false
                        _streamingContent.value = ""
                        _streamingThoughtSummary.value = ""
                        _deepResearchProgress.value = null
                        _streamingGroundingSources.value = emptyList()
                    }
                    finalizeTurnQuota(uid = null, handle = quotaHandle, isImageRequest = false, succeeded = succeeded)
                }
            } else {
                val assistant = AssistantId.fromRaw(lastUser.assistantId)
                val quotaHandle = reserveChatTurnQuota(uid = currentUserId, assistant = assistant).getOrElse {
                    val errMsg = it.localizedMessage ?: "Limit reached."
                    _statusBanner.value = errMsg
                    _aiErrorMessage.value = errMsg
                    if (it is QuotaExceededLocalException) {
                        _activeModal.value = ActiveModal.UpgradePlans
                    }
                    return@launch
                }
                val syncToCloud = cloudSyncEnabled.value
                if (trailingIdsToDelete.isNotEmpty()) {
                    localChatRepo.deleteMessagesByIds(trailingIdsToDelete)
                    if (syncToCloud) {
                        repository.deleteMessagesAfter(currentUserId, convId, trailingIdsToDelete)
                    }
                }
                val history = msgs.take(lastUserIdx)
                if (generationTokenCounter.get() == genToken) {
                    _isStreaming.value = true
                    _streamingContent.value = ""
                    _streamingThoughtSummary.value = ""
                    _deepResearchProgress.value = null
                    _streamingGroundingSources.value = emptyList()
                }
                var ok = false
                var finalReply = ""
                try {
                    aiService.streamAssistantReply(
                        assistant = assistant,
                        userPrompt = lastUser.content,
                        history = history,
                        attachments = emptyList(),
                        preferredLanguage = language.value,
                        thinkingEnabled = thinkingModeEnabled.value,
                        useGoogleSearch = webSearchEnabled.value
                    )
                        .collect { update ->
                            finalReply = update.text
                            if (generationTokenCounter.get() == genToken) {
                                _streamingContent.value = update.text
                                if (update.groundingSources.isNotEmpty()) {
                                    _streamingGroundingSources.value = update.groundingSources
                                }
                                if (update.thoughtSummary.isNotBlank()) {
                                    _streamingThoughtSummary.value = update.thoughtSummary
                                }
                            }
                        }
                    val genSavedId = "msg_${UUID.randomUUID().toString().replace("-", "").take(20)}"
                    val savedId = if (syncToCloud) {
                        val saveRes = repository.saveMessage(currentUserId, convId, "assistant", assistant, finalReply, messageId = genSavedId)
                        if (saveRes.isFailure) {
                            markPendingCloudMessage(currentUserId, genSavedId)
                        }
                        saveRes.getOrElse { genSavedId }
                    } else {
                        markPendingCloudMessage(currentUserId, genSavedId)
                        genSavedId
                    }
                    localChatRepo.saveMessage(
                        id = savedId,
                        ownerId = currentUserId,
                        conversationId = convId,
                        role = "assistant",
                        assistant = assistant,
                        content = finalReply
                    )
                    localChatRepo.updateConversationMeta(
                        id = convId,
                        lastMessagePreview = finalReply.take(140),
                        messageCount = postRegenCount
                    )
                    if (syncToCloud) {
                        repository.updateConversationMeta(
                            uid = currentUserId,
                            conversationId = convId,
                            lastMessagePreview = finalReply.take(140),
                            exactMessageCount = postRegenCount
                        ).onSuccess {
                            recordCloudSyncWriteSuccess(currentUserId, convId)
                        }
                    }
                    ok = true
                } catch (e: CancellationException) {
                    val partial = finalReply
                    if (partial.isNotBlank()) {
                        val stopped = "$partial\n\n*(Stopped)*"
                        withContext(NonCancellable) {
                            val genStoppedId = "msg_${UUID.randomUUID().toString().replace("-", "").take(20)}"
                            val stoppedId = if (syncToCloud) {
                                val saveRes = repository.saveMessage(currentUserId, convId, "assistant", assistant, stopped, messageId = genStoppedId)
                                if (saveRes.isFailure) {
                                    markPendingCloudMessage(currentUserId, genStoppedId)
                                }
                                saveRes.getOrElse { genStoppedId }
                            } else {
                                markPendingCloudMessage(currentUserId, genStoppedId)
                                genStoppedId
                            }
                            localChatRepo.saveMessage(
                                id = stoppedId,
                                ownerId = currentUserId,
                                conversationId = convId,
                                role = "assistant",
                                assistant = assistant,
                                content = stopped
                            )
                            localChatRepo.updateConversationMeta(
                                id = convId,
                                lastMessagePreview = stopped.take(140),
                                messageCount = postRegenCount
                            )
                            if (syncToCloud) {
                                repository.updateConversationMeta(
                                    uid = currentUserId,
                                    conversationId = convId,
                                    lastMessagePreview = stopped.take(140),
                                    exactMessageCount = postRegenCount
                                ).onSuccess {
                                    recordCloudSyncWriteSuccess(currentUserId, convId)
                                }
                            }
                        }
                        ok = true
                    }
                    throw e
                } catch (e: Exception) {
                    Log.e(TAG, "Cloud regenerate failed", e)
                    val errMsg = e.localizedMessage ?: "Regeneration failed."
                    _statusBanner.value = errMsg
                    _aiErrorMessage.value = errMsg
                } finally {
                    if (generationTokenCounter.get() == genToken) {
                        _isStreaming.value = false
                        _streamingContent.value = ""
                        _streamingThoughtSummary.value = ""
                        _deepResearchProgress.value = null
                        _streamingGroundingSources.value = emptyList()
                    }
                    finalizeTurnQuota(
                        uid = currentUserId,
                        handle = quotaHandle,
                        isImageRequest = false,
                        succeeded = ok,
                        estTokens = (finalReply.length / 4L).coerceAtLeast(1L)
                    )
                }
            }
        }
    }

    fun submitFeedback(messageId: String, assistant: AssistantId, rating: String) {
        val convId = _activeConversationId.value ?: return
        if (rating !in setOf("up", "down", "none")) return
        val previousFeedback = activeMessages.value.firstOrNull { it.id == messageId }?.feedback ?: "none"
        val nextRating = MmcBoltRepository.resolveNextFeedbackRating(previousFeedback, rating)
        if (nextRating == previousFeedback) return

        recordUserActivity()
        viewModelScope.launch {
            localChatRepo.updateMessage(messageId, feedback = nextRating)
            if (isSignedIn && currentUserId != null) {
                repository.submitFeedback(currentUserId, convId, messageId, assistant, nextRating)
                    .onSuccess {
                        _statusBanner.value = when (nextRating) {
                            "up" -> "Thanks! Marked response as helpful."
                            "down" -> "Thanks! Feedback recorded."
                            else -> "Feedback removed."
                        }
                    }
                    .onFailure {
                        localChatRepo.updateMessage(messageId, feedback = previousFeedback)
                        _statusBanner.value = "Could not save feedback. Please try again."
                    }
            } else {
                _statusBanner.value = if (nextRating == "none") {
                    "Feedback removed."
                } else {
                    "Saved locally. Sign in with Google to store feedback in Firestore."
                }
            }
        }
    }

    private suspend fun generateImageDirectlyInChat(
        command: ChatImageCommand,
        displayPrompt: String,
        attachments: List<PendingAttachment>,
        assistantForMessage: AssistantId,
        restoredDraftOnAbort: Boolean,
        genToken: Long
    ) {
        val referenceBitmap = attachments.firstOrNull { it.bitmap != null }?.bitmap
        val uid = currentUserId
        val quotaHandle = reserveImageTurnQuota(uid).getOrElse { err ->
            val errMsg = err.localizedMessage ?: "Image limit reached."
            if (restoredDraftOnAbort && _composerText.value.isBlank() && generationTokenCounter.get() == genToken) {
                _composerText.value = displayPrompt
            }
            _statusBanner.value = errMsg
            _aiErrorMessage.value = errMsg
            if (isSignedIn) {
                if (err is QuotaExceededLocalException) {
                    _activeModal.value = ActiveModal.UpgradePlans
                }
            } else {
                _authDialogReason.value = AuthDialogReason.GeneralSignIn
            }
            return
        }

        val activeOwnerId = if (isSignedIn && uid != null) uid else ownerId
        val syncToCloud = isSignedIn && uid != null && cloudSyncEnabled.value
        var convId = _activeConversationId.value
        val existingMsgs = activeMessages.value
        val targetFolder = resolveFolderForNewChat(AssistantId.BIGAPPLE)

        if (convId == null) {
            convId = if (syncToCloud && uid != null) {
                val genConvId = "conv_${UUID.randomUUID().toString().replace("-", "").take(20)}"
                val created = repository.createConversation(
                    uid = uid,
                    title = command.prompt.take(44),
                    folder = targetFolder,
                    assistant = assistantForMessage,
                    conversationId = genConvId
                )
                if (created.isSuccess) {
                    recordCloudSyncWriteSuccess(uid, genConvId)
                }
                created.getOrElse { genConvId }
            } else if (isSignedIn && uid != null) {
                "conv_${UUID.randomUUID().toString().replace("-", "").take(20)}"
            } else {
                "guest_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            }
            localChatRepo.saveConversation(
                id = convId,
                ownerId = activeOwnerId,
                title = command.prompt.take(44),
                folder = targetFolder,
                assistant = assistantForMessage,
                lastMessagePreview = displayPrompt.take(100),
                messageCount = 1L
            )
            _activeConversationId.value = convId
            _newChatFolder.value = null
            localPrefs.setLastActiveConversationId(ownerId, convId)
        }

        val savedRefPath = if (saveMediaAttachmentsLocally.value) {
            referenceBitmap?.let {
                localPrefs.saveAttachmentBitmap(it).also {
                    _localMediaCacheBytes.value = localPrefs.computeLocalMediaCacheBytes()
                }
            }
        } else null

        val userMsgId = if (syncToCloud && uid != null) {
            val genMsgId = "msg_${UUID.randomUUID().toString().replace("-", "").take(20)}"
            val saveRes = repository.saveMessage(
                uid = uid,
                conversationId = convId,
                role = "user",
                assistant = assistantForMessage,
                content = displayPrompt,
                attachmentType = if (savedRefPath != null) "image" else null,
                attachmentName = attachments.firstOrNull()?.name,
                localImagePath = savedRefPath,
                messageId = genMsgId
            )
            if (saveRes.isFailure) {
                markPendingCloudMessage(uid, genMsgId)
            }
            saveRes.getOrElse { genMsgId }
        } else if (isSignedIn && uid != null) {
            val genMsgId = "msg_${UUID.randomUUID().toString().replace("-", "").take(20)}"
            markPendingCloudMessage(uid, genMsgId)
            genMsgId
        } else {
            "gmsg_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        }
        localChatRepo.saveMessage(
            id = userMsgId,
            ownerId = activeOwnerId,
            conversationId = convId,
            role = "user",
            assistant = assistantForMessage,
            content = displayPrompt,
            attachmentType = if (savedRefPath != null) "image" else null,
            attachmentName = attachments.firstOrNull()?.name,
            localImagePath = savedRefPath
        )

        if (generationTokenCounter.get() == genToken) {
            _isGeneratingImageInChat.value = true
            _generatingImageRequest.value = command
            _bigAppleState.value = BigAppleUiState.Loading
        }
        var succeeded = false

        try {
            val bitmap = aiImageStudioEngine.synthesizeImage(
                prompt = command.prompt,
                style = command.style,
                aspectRatio = command.aspectRatio,
                referenceBitmap = referenceBitmap
            ).getOrThrow()

            val savedItem = localPrefs.saveGeneratedBitmap(
                bitmap = bitmap,
                prompt = command.prompt,
                styleLabel = command.style.label,
                aspectRatioLabel = command.aspectRatio.label
            )
            _localMediaCacheBytes.value = localPrefs.computeLocalMediaCacheBytes()
            if (generationTokenCounter.get() == genToken) {
                _bigAppleState.value = BigAppleUiState.Success(savedItem, bitmap)
            }

            val replyText = AiImageStudioCommandParser.formatAssistantImageCaption(
                prompt = command.prompt,
                styleLabel = command.style.label,
                aspectRatioLabel = command.aspectRatio.label,
                isEdited = referenceBitmap != null
            )

            val assistantMsgId = if (syncToCloud && uid != null) {
                val genMsgId = "msg_${UUID.randomUUID().toString().replace("-", "").take(20)}"
                val saveRes = repository.saveMessage(
                    uid = uid,
                    conversationId = convId,
                    role = "assistant",
                    assistant = AssistantId.BIGAPPLE,
                    content = replyText,
                    attachmentType = "generated_image",
                    attachmentName = "${command.style.label} • ${command.aspectRatio.label}",
                    localImagePath = savedItem.localFilePath,
                    messageId = genMsgId
                )
                if (saveRes.isFailure) {
                    markPendingCloudMessage(uid, genMsgId)
                }
                saveRes.getOrElse { genMsgId }
            } else if (isSignedIn && uid != null) {
                val genMsgId = "msg_${UUID.randomUUID().toString().replace("-", "").take(20)}"
                markPendingCloudMessage(uid, genMsgId)
                genMsgId
            } else {
                "gmsg_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            }

            localChatRepo.saveMessage(
                id = assistantMsgId,
                ownerId = activeOwnerId,
                conversationId = convId,
                role = "assistant",
                assistant = AssistantId.BIGAPPLE,
                content = replyText,
                attachmentType = "generated_image",
                attachmentName = "${command.style.label} • ${command.aspectRatio.label}",
                localImagePath = savedItem.localFilePath
            )

            val totalCount = (existingMsgs.size + 2).toLong()
            val preview = "Generated image: ${command.prompt.take(80)}"
            localChatRepo.updateConversationMeta(
                id = convId,
                activeAssistant = assistantForMessage,
                lastMessagePreview = preview,
                messageCount = totalCount
            )
            if (syncToCloud && uid != null) {
                repository.updateConversationMeta(
                    uid = uid,
                    conversationId = convId,
                    activeAssistant = assistantForMessage,
                    lastMessagePreview = preview,
                    exactMessageCount = totalCount
                ).onSuccess {
                    recordCloudSyncWriteSuccess(uid, convId)
                }
            }
            succeeded = true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "In-chat image generation failed", e)
            val errMsg = e.localizedMessage ?: "Image generation failed."
            if (generationTokenCounter.get() == genToken) {
                _bigAppleState.value = BigAppleUiState.Error(errMsg)
            }
            _statusBanner.value = errMsg
            _aiErrorMessage.value = errMsg
        } finally {
            if (generationTokenCounter.get() == genToken) {
                _isGeneratingImageInChat.value = false
                _generatingImageRequest.value = null
            }
            finalizeTurnQuota(uid = uid, handle = quotaHandle, isImageRequest = true, succeeded = succeeded)
        }
    }

    fun generateBigAppleImage(
        prompt: String,
        style: BigAppleStyle,
        aspectRatio: BigAppleAspectRatio,
        referenceBitmap: Bitmap?,
        postToChat: Boolean = true
    ) {
        recordUserActivity()
        if (isSignedIn && !isAssistantAccessible(AssistantId.BIGAPPLE)) {
            _activeModal.value = ActiveModal.UpgradePlans
            return
        }
        viewModelScope.launch {
            val uid = currentUserId
            val quotaHandle = reserveImageTurnQuota(uid).getOrElse { err ->
                _bigAppleState.value = BigAppleUiState.Error(err.localizedMessage ?: "Image limit reached.")
                return@launch
            }

            _bigAppleState.value = BigAppleUiState.Loading
            var succeeded = false
            try {
                val bitmap = aiImageStudioEngine.synthesizeImage(prompt, style, aspectRatio, referenceBitmap).getOrThrow()
                val savedItem = localPrefs.saveGeneratedBitmap(bitmap, prompt, style.label, aspectRatio.label)
                _localMediaCacheBytes.value = localPrefs.computeLocalMediaCacheBytes()
                _bigAppleState.value = BigAppleUiState.Success(savedItem, bitmap)

                if (postToChat) {
                    appendStudioImageToChat(
                        item = savedItem,
                        isEdited = referenceBitmap != null
                    )
                }
                succeeded = true
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI Image Studio generation failed", e)
                _bigAppleState.value = BigAppleUiState.Error(e.localizedMessage ?: "Image generation failed.")
            } finally {
                finalizeTurnQuota(uid = uid, handle = quotaHandle, isImageRequest = true, succeeded = succeeded)
            }
        }
    }

    fun postStudioImageToChat(item: BigAppleGalleryItem) {
        recordUserActivity()
        viewModelScope.launch {
            appendStudioImageToChat(item = item, isEdited = false)
            _statusBanner.value = "Image added to conversation."
        }
    }

    private suspend fun appendStudioImageToChat(
        item: BigAppleGalleryItem,
        isEdited: Boolean
    ) {
        val uid = currentUserId
        val activeOwnerId = if (isSignedIn && uid != null) uid else ownerId
        val syncToCloud = isSignedIn && uid != null && cloudSyncEnabled.value
        var convId = _activeConversationId.value
        val existingCount = activeMessages.value.size

        if (convId == null) {
            convId = if (syncToCloud && uid != null) {
                val genConvId = "conv_${UUID.randomUUID().toString().replace("-", "").take(20)}"
                val created = repository.createConversation(
                    uid = uid,
                    title = item.prompt.take(44),
                    folder = "Images",
                    assistant = AssistantId.BIGAPPLE,
                    conversationId = genConvId
                )
                if (created.isSuccess) {
                    recordCloudSyncWriteSuccess(uid, genConvId)
                }
                created.getOrElse { genConvId }
            } else if (isSignedIn && uid != null) {
                "conv_${UUID.randomUUID().toString().replace("-", "").take(20)}"
            } else {
                "guest_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            }
            localChatRepo.saveConversation(
                id = convId,
                ownerId = activeOwnerId,
                title = item.prompt.take(44),
                folder = "Images",
                assistant = AssistantId.BIGAPPLE
            )
            _activeConversationId.value = convId
            localPrefs.setLastActiveConversationId(ownerId, convId)
        }

        val userMsgId = if (syncToCloud && uid != null) {
            val genMsgId = "msg_${UUID.randomUUID().toString().replace("-", "").take(20)}"
            repository.saveMessage(uid, convId, "user", AssistantId.BIGAPPLE, item.prompt, messageId = genMsgId)
                .getOrElse { genMsgId }
        } else if (isSignedIn && uid != null) {
            "msg_${UUID.randomUUID().toString().replace("-", "").take(20)}"
        } else {
            "gmsg_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        }
        localChatRepo.saveMessage(userMsgId, activeOwnerId, convId, "user", AssistantId.BIGAPPLE, item.prompt)

        val replyText = AiImageStudioCommandParser.formatAssistantImageCaption(
            prompt = item.prompt,
            styleLabel = item.styleLabel,
            aspectRatioLabel = item.aspectRatioLabel,
            isEdited = isEdited
        )
        val assistantMsgId = if (syncToCloud && uid != null) {
            val genMsgId = "msg_${UUID.randomUUID().toString().replace("-", "").take(20)}"
            repository.saveMessage(
                uid = uid,
                conversationId = convId,
                role = "assistant",
                assistant = AssistantId.BIGAPPLE,
                content = replyText,
                attachmentType = "generated_image",
                attachmentName = "${item.styleLabel} • ${item.aspectRatioLabel}",
                localImagePath = item.localFilePath,
                messageId = genMsgId
            ).getOrElse { genMsgId }
        } else if (isSignedIn && uid != null) {
            "msg_${UUID.randomUUID().toString().replace("-", "").take(20)}"
        } else {
            "gmsg_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        }
        localChatRepo.saveMessage(
            id = assistantMsgId,
            ownerId = activeOwnerId,
            conversationId = convId,
            role = "assistant",
            assistant = AssistantId.BIGAPPLE,
            content = replyText,
            attachmentType = "generated_image",
            attachmentName = "${item.styleLabel} • ${item.aspectRatioLabel}",
            localImagePath = item.localFilePath
        )

        val totalCount = (existingCount + 2).toLong()
        val preview = "Generated image: ${item.prompt.take(80)}"
        localChatRepo.updateConversationMeta(
            id = convId,
            activeAssistant = AssistantId.BIGAPPLE,
            lastMessagePreview = preview,
            messageCount = totalCount
        )
        if (syncToCloud && uid != null) {
            repository.updateConversationMeta(
                uid = uid,
                conversationId = convId,
                activeAssistant = AssistantId.BIGAPPLE,
                lastMessagePreview = preview,
                exactMessageCount = totalCount
            ).onSuccess {
                recordCloudSyncWriteSuccess(uid, convId)
            }
        }
    }

    fun deleteGalleryItem(id: String) {
        viewModelScope.launch {
            localPrefs.deleteGalleryItem(id)
            _localMediaCacheBytes.value = localPrefs.computeLocalMediaCacheBytes()
        }
    }

    // --- PUBLIC CONVERSATION SHARING ---

    fun openShareChatModal() {
        val msgs = activeMessages.value
        if (msgs.isEmpty()) {
            _statusBanner.value = "Start a conversation before sharing a link."
            return
        }
        val convId = _activeConversationId.value
        _activeModal.value = ActiveModal.ShareChat
        if (!isSignedIn || currentUserId == null || convId.isNullOrBlank()) {
            _shareState.value = ShareUiState.Idle
            return
        }
        _shareState.value = ShareUiState.Loading
        viewModelScope.launch {
            val existing = repository.findExistingShareForConversation(currentUserId, convId)
            _shareState.value = if (existing != null) {
                ShareUiState.Ready(
                    shareId = existing.id,
                    shareUrl = ShareLinkHelper.buildPublicUrl(existing.id),
                    lastMessageCount = existing.messageCount
                )
            } else {
                ShareUiState.Idle
            }
        }
    }

    fun generateOrRefreshShareLink() {
        if (!isSignedIn || currentUserId == null) {
            _authDialogReason.value = AuthDialogReason.ShareRequiresAccount
            return
        }
        val convId = _activeConversationId.value ?: return
        val msgs = activeMessages.value
        if (msgs.isEmpty()) {
            _shareState.value = ShareUiState.Error("Cannot share an empty conversation.")
            return
        }
        val activeConv = conversations.value.firstOrNull { it.id == convId }
        val title = activeConv?.title ?: msgs.first().content.take(48).ifBlank { "Shared Conversation" }
        val folder = activeConv?.folder ?: "General"
        val assistant = activeConv?.activeAssistant?.let { AssistantId.fromRaw(it) } ?: _selectedAssistant.value
        val authorName = userProfile.value?.displayName?.takeIf { it.isNotBlank() } ?: "MMC BOLT Member"
        val existingShareId = (_shareState.value as? ShareUiState.Ready)?.shareId

        _shareState.value = ShareUiState.Loading
        viewModelScope.launch {
            repository.createOrUpdateShareLink(
                uid = currentUserId,
                conversationId = convId,
                title = title,
                folder = folder,
                assistant = assistant,
                authorDisplayName = authorName,
                messages = msgs,
                existingShareId = existingShareId
            ).onSuccess { shareId ->
                _shareState.value = ShareUiState.Ready(
                    shareId = shareId,
                    shareUrl = ShareLinkHelper.buildPublicUrl(shareId),
                    lastMessageCount = msgs.size.toLong()
                )
            }.onFailure { err ->
                _shareState.value = ShareUiState.Error(err.localizedMessage ?: "Unable to generate share link.")
            }
        }
    }

    fun revokeShareLink(shareId: String) {
        if (!isSignedIn || currentUserId == null) return
        _shareState.value = ShareUiState.Loading
        viewModelScope.launch {
            repository.revokeShareLink(currentUserId, shareId)
                .onSuccess {
                    _shareState.value = ShareUiState.Idle
                    _statusBanner.value = "Public link revoked."
                }
                .onFailure { err ->
                    _shareState.value = ShareUiState.Error(err.localizedMessage ?: "Failed to revoke share link.")
                }
        }
    }

    fun openSharedLinkViewer(rawLinkOrId: String? = null) {
        if (rawLinkOrId.isNullOrBlank()) {
            _sharedViewerState.value = SharedViewerUiState.Idle
            _activeModal.value = ActiveModal.SharedLinkViewer(null)
            return
        }
        val shareId = ShareLinkHelper.extractShareId(rawLinkOrId)
        _activeModal.value = ActiveModal.SharedLinkViewer(rawLinkOrId)
        if (shareId == null) {
            _sharedViewerState.value = SharedViewerUiState.Error("Invalid share link or ID.")
            return
        }
        loadSharedConversation(shareId)
    }

    fun loadSharedConversation(linkOrId: String) {
        val shareId = ShareLinkHelper.extractShareId(linkOrId)
        if (shareId == null) {
            _sharedViewerState.value = SharedViewerUiState.Error("Enter a valid MMC BOLT share link or ID.")
            return
        }
        _sharedViewerState.value = SharedViewerUiState.Loading
        viewModelScope.launch {
            repository.getSharedConversation(shareId)
                .onSuccess { shared ->
                    _sharedViewerState.value = SharedViewerUiState.Loaded(shared)
                }
                .onFailure { err ->
                    _sharedViewerState.value = SharedViewerUiState.Error(
                        err.localizedMessage ?: "Shared conversation not found or revoked."
                    )
                }
        }
    }

    fun continueFromSharedConversation(shared: SharedConversation) {
        if (shared.messages.isEmpty()) return
        val requestedAssistant = AssistantId.fromRaw(shared.activeAssistant)
        val usableAssistant = if (isAssistantAccessible(requestedAssistant) && requestedAssistant != AssistantId.BIGAPPLE) {
            requestedAssistant
        } else {
            AssistantId.FRIDAY
        }
        _selectedAssistant.value = usableAssistant
        _activeModal.value = ActiveModal.None

        viewModelScope.launch {
            val title = shared.title.take(120).ifBlank { "Shared Chat" }
            val folder = shared.folder.take(40).ifBlank { "General" }
            val syncToCloud = isCloudConversationSyncActive()
            val createdCloudId = if (syncToCloud && currentUserId != null) {
                repository.createConversation(currentUserId, title, folder, usableAssistant).getOrNull()
            } else {
                null
            }
            val cloudCreated = createdCloudId != null
            val newConvId = createdCloudId
                ?: if (isSignedIn) {
                    "conv_${UUID.randomUUID().toString().replace("-", "").take(20)}"
                } else {
                    "guest_${UUID.randomUUID().toString().replace("-", "").take(16)}"
                }

            localChatRepo.saveConversation(
                id = newConvId,
                ownerId = ownerId,
                title = title,
                folder = folder,
                assistant = usableAssistant,
                lastMessagePreview = shared.messages.last().content.take(140),
                messageCount = shared.messages.size.toLong()
            )

            shared.messages.forEachIndexed { idx, item ->
                val itemAssistant = AssistantId.fromRaw(item.assistantId)
                val role = if (item.role == "assistant") "assistant" else "user"
                val msgId = if (cloudCreated && currentUserId != null) {
                    repository.saveMessage(
                        uid = currentUserId,
                        conversationId = newConvId,
                        role = role,
                        assistant = itemAssistant,
                        content = item.content
                    ).getOrElse { "msg_${UUID.randomUUID().toString().replace("-", "").take(20)}" }
                } else if (isSignedIn) {
                    "msg_${UUID.randomUUID().toString().replace("-", "").take(20)}"
                } else {
                    "gmsg_${UUID.randomUUID().toString().replace("-", "").take(16)}"
                }
                localChatRepo.saveMessage(
                    id = msgId,
                    ownerId = ownerId,
                    conversationId = newConvId,
                    role = role,
                    assistant = itemAssistant,
                    content = item.content,
                    createdAtMs = System.currentTimeMillis() + idx
                )
            }

            if (cloudCreated && currentUserId != null) {
                repository.updateConversationMeta(
                    uid = currentUserId,
                    conversationId = newConvId,
                    activeAssistant = usableAssistant,
                    lastMessagePreview = shared.messages.last().content.take(140),
                    exactMessageCount = shared.messages.size.toLong()
                ).onSuccess {
                    recordCloudSyncWriteSuccess(currentUserId, newConvId)
                }
            }

            _activeConversationId.value = newConvId
            _statusBanner.value = "Loaded shared conversation into your chat."
        }
    }

    fun submitPaymentRequest(
        planId: String,
        billingCycle: String,
        provider: String,
        amountPkr: Long,
        referenceNote: String,
        voucherId: String? = null
    ) {
        if (!isSignedIn || currentUserId == null) {
            _authDialogReason.value = AuthDialogReason.GeneralSignIn
            return
        }
        viewModelScope.launch {
            val activeVoucher = voucherId?.let { id ->
                boltExchangeWallet.value.activeVouchers().firstOrNull { it.id == id }
            }
            val finalAmountPkr = PlanCatalogHelper.applyVoucherDiscount(amountPkr, activeVoucher)
            val combinedNote = PlanCatalogHelper.buildPaymentReferenceNote(referenceNote, activeVoucher).orEmpty()

            repository.createPaymentRequest(currentUserId, planId, billingCycle, provider, finalAmountPkr, combinedNote)
                .onSuccess {
                    if (activeVoucher != null) {
                        localPrefs.markVoucherUsed(activeVoucher.id)
                    }
                    _statusBanner.value = if (activeVoucher != null) {
                        "Payment request (Rs. $finalAmountPkr with ${activeVoucher.code}) submitted for verification."
                    } else {
                        "Payment request submitted for server/admin verification. Subscriptions activate once payment is verified."
                    }
                }
                .onFailure {
                    _statusBanner.value = it.localizedMessage ?: "Failed to create payment request."
                }
        }
    }

    // --- ADMIN ACTIONS ---

    fun adminUpdateUser(targetUid: String, planId: String?, banned: Boolean?) {
        if (!_isAdmin.value) return
        viewModelScope.launch {
            repository.adminUpdateUser(targetUid, planId, banned)
                .onSuccess { _statusBanner.value = "User account updated." }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Admin update failed." }
        }
    }

    fun adminSavePlan(plan: SubscriptionPlan) {
        if (!_isAdmin.value) return
        viewModelScope.launch {
            repository.adminSavePlan(plan)
                .onSuccess { _statusBanner.value = "${plan.name} plan configuration saved." }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Failed to save plan." }
        }
    }

    fun adminSavePublicConfig(config: PublicSystemConfig) {
        if (!_isAdmin.value) return
        viewModelScope.launch {
            repository.adminSavePublicConfig(config)
                .onSuccess { _statusBanner.value = "Platform settings updated." }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Failed to save platform settings." }
        }
    }

    fun adminSaveAiConfig(config: AdminAiConfig) {
        if (!_isAdmin.value) return
        viewModelScope.launch {
            repository.adminSaveAiConfig(config)
                .onSuccess { _statusBanner.value = "Assistant routing updated." }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Failed to save AI routing." }
        }
    }

    fun adminVerifyPayment(payment: PaymentRecord, newStatus: String) {
        if (!_isAdmin.value) return
        viewModelScope.launch {
            repository.adminVerifyPayment(payment, newStatus)
                .onSuccess { _statusBanner.value = "Payment marked $newStatus." }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Payment update failed." }
        }
    }

    companion object {
        const val GUEST_HOURLY_POOL_LIMIT = 100L

        fun computeGuestUsageSummary(
            validCount: Int,
            wallet: BoltExchangeWallet = BoltExchangeWallet(),
            nowMs: Long = System.currentTimeMillis()
        ): UsageSummary {
            val safeUsed = validCount.coerceIn(0, GUEST_HOURLY_POOL_LIMIT.toInt())
            val remaining = (GUEST_HOURLY_POOL_LIMIT - safeUsed).coerceAtLeast(0L)
            val allAccess = wallet.hasActiveAllAccessPass(nowMs)
            val bonusQ = wallet.bonusQuestionsRemaining
            val bonusImg = wallet.bonusImagesRemaining

            val qLabel = when {
                allAccess -> "Unlimited (All-Access 24h)"
                bonusQ > 0 -> "$remaining/$GUEST_HOURLY_POOL_LIMIT + $bonusQ BP"
                else -> "$remaining / $GUEST_HOURLY_POOL_LIMIT hr left"
            }
            val iLabel = when {
                allAccess && bonusImg > 0 -> "$bonusImg BP + $remaining pool left"
                bonusImg > 0 -> "$bonusImg BP + $remaining/$GUEST_HOURLY_POOL_LIMIT"
                else -> "$remaining / $GUEST_HOURLY_POOL_LIMIT hr left"
            }
            val resetLabel = if (allAccess) {
                "All-Access Pass: ${PlanCatalogHelper.formatRemainingDuration(wallet.allAccessPassExpiresAtMs, nowMs)}"
            } else {
                "Rolling 60-minute guest limit"
            }

            return UsageSummary(
                planName = "GUEST",
                questionsRemainingLabel = qLabel,
                imagesRemainingLabel = iLabel,
                resetWindowLabel = resetLabel,
                questionsUsed = safeUsed.toLong(),
                questionsLimit = GUEST_HOURLY_POOL_LIMIT,
                imagesUsed = safeUsed.toLong(),
                imagesLimit = GUEST_HOURLY_POOL_LIMIT,
                isQuestionLimitReached = !allAccess && remaining == 0L && bonusQ <= 0,
                isImageLimitReached = !allAccess && remaining == 0L && bonusImg <= 0
            )
        }

        fun provideFactory(currentUserId: String?): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                MmcBoltViewModel(
                    repository = MmcBoltRepository(app),
                    localPrefs = LocalPreferencesRepository(app),
                    localChatRepo = LocalChatRepository(app),
                    aiService = AiService(),
                    liveVoiceManager = LiveVoiceSessionManager(app),
                    currentUserId = currentUserId
                )
            }
        }
    }
}
