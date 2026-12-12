package com.example.domain.model

import android.graphics.Bitmap
import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties

enum class AssistantId(
    val displayName: String,
    val shortDescription: String,
    val badgeLabel: String
) {
    MMC_BOLT(
        displayName = "MMC BOLT",
        shortDescription = "Your everyday AI assistant.",
        badgeLabel = "General"
    ),
    FRIDAY(
        displayName = "FRIDAY",
        shortDescription = "Homework, education and daily tasks.",
        badgeLabel = "Study & Tasks"
    ),
    CODDER(
        displayName = "CODDER",
        shortDescription = "Programming and development assistant.",
        badgeLabel = "Code Studio"
    ),
    BIGAPPLE(
        displayName = "BIGAPPLE",
        shortDescription = "AI image generation and editing.",
        badgeLabel = "Image Studio"
    );

    companion object {
        fun fromRaw(raw: String?): AssistantId =
            entries.firstOrNull { it.name == raw } ?: FRIDAY
    }
}

enum class PlanTier(val id: String, val displayName: String) {
    FREE("free", "Bolt Starter"),
    PRO("pro", "Bolt Pro"),
    MMC_PLUS("mmc_plus", "MMC+ Ultra");

    companion object {
        fun fromId(raw: String?): PlanTier =
            entries.firstOrNull { it.id == raw } ?: FREE
    }
}

enum class ThemeMode(val key: String, val label: String) {
    DARK("dark", "Dark Mode"),
    LIGHT("light", "Light Mode"),
    SYSTEM("system", "System Default");

    companion object {
        fun fromKey(raw: String?): ThemeMode =
            entries.firstOrNull { it.key == raw } ?: DARK

        fun resolveIsDark(mode: ThemeMode, isSystemDark: Boolean): Boolean = when (mode) {
            DARK -> true
            LIGHT -> false
            SYSTEM -> isSystemDark
        }

        fun toggledFrom(currentlyDark: Boolean): ThemeMode =
            if (currentlyDark) LIGHT else DARK
    }
}

enum class LocalHistoryRetention(val days: Int, val label: String) {
    FOREVER(0, "Keep Forever"),
    THIRTY_DAYS(30, "30 Days"),
    SEVEN_DAYS(7, "7 Days");

    companion object {
        fun fromDays(days: Int?): LocalHistoryRetention =
            entries.firstOrNull { it.days == days } ?: FOREVER
    }
}

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val dynamicColorEnabled: Boolean = true,
    val language: String = "en",
    val notificationsEnabled: Boolean = true,
    val autoScrollEnabled: Boolean = true,
    val handsFreeVoiceSend: Boolean = true,
    val autoReadAloud: Boolean = false,
    val ttsSpeechRate: Float = 1.0f,
    val voicePreferAudioRecording: Boolean = false,
    val selectedAssistant: AssistantId = AssistantId.FRIDAY,
    val saveChatHistoryLocally: Boolean = true,
    val saveMediaAttachmentsLocally: Boolean = true,
    val localHistoryRetentionDays: Int = 0,
    val thinkingModeEnabled: Boolean = false,
    val webSearchEnabled: Boolean = false
)

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "User",
    val email: String? = null,
    val photoUrl: String? = null,
    val planId: String = "free",
    val banned: Boolean = false,
    val preferredTheme: String = "dark",
    val preferredLanguage: String = "en",
    val notificationsEnabled: Boolean = true,
    val subscriptionExpiresAt: Timestamp? = null,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UsageCounter(
    @DocumentId val id: String = "",
    val userId: String = "",
    val hourlyQuestionsCount: Long = 0L,
    val hourlyWindowStartMs: Long = 0L,
    val hourlyImagesCount: Long = 0L,
    val dailyQuestionsCount: Long = 0L,
    val dailyDateKey: String = "",
    val dailyImagesCount: Long = 0L,
    val totalQuestions: Long = 0L,
    val totalImages: Long = 0L,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Conversation(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "New Chat",
    val folder: String = "General",
    val activeAssistant: String = AssistantId.FRIDAY.name,
    val lastMessagePreview: String = "",
    val messageCount: Long = 0L,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val userId: String = "",
    val conversationId: String = "",
    val role: String = "user",
    val assistantId: String = AssistantId.FRIDAY.name,
    val content: String = "",
    val attachmentType: String? = null,
    val attachmentName: String? = null,
    val localImagePath: String? = null,
    val feedback: String = "none",
    val edited: Boolean = false,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SubscriptionPlan(
    @DocumentId val id: String = "",
    val name: String = "FREE",
    val monthlyPricePkr: Long = 0L,
    val yearlyPricePkr: Long = 0L,
    val questionLimit: Long = 100L,
    val questionWindow: String = "rolling_hour",
    val imageLimit: Long = 1L,
    val imageWindow: String = "rolling_hour",
    val allowedAssistants: List<String> = listOf(AssistantId.FRIDAY.name),
    val freeImagesEnabled: Boolean = false,
    val enabled: Boolean = true,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PublicSystemConfig(
    @DocumentId val id: String = "",
    val platformName: String = "MMC BOLT",
    val tagline: String = "Your Intelligence. Your Power.",
    val announcementBanner: String = "",
    val maintenanceMode: Boolean = false,
    val enabledAssistants: List<String> = AssistantId.entries.map { it.name },
    val enabledPaymentProviders: List<String> = listOf("stripe", "paypal", "jazzcash", "easypaisa"),
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AdminAiConfig(
    @DocumentId val id: String = "",
    val generalModelId: String = "gemini-4-hydrogen",
    val fridayModelId: String = "gemini-4-hydrogen",
    val codderModelId: String = "gemini-4-argon",
    val imageModelId: String = "gemini-nano-banana-2.1",
    val fallbackModelId: String = "gemini-3.5-flash-lite",
    val totalApiRequests: Long = 0L,
    val totalImageRequests: Long = 0L,
    val totalErrors: Long = 0L,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UsageLog(
    @DocumentId val id: String = "",
    val userId: String = "",
    val assistantId: String = AssistantId.FRIDAY.name,
    val requestType: String = "chat",
    val status: String = "reserved",
    val estimatedTokens: Long = 0L,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FeedbackItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val conversationId: String = "",
    val messageId: String = "",
    val assistantId: String = AssistantId.FRIDAY.name,
    val rating: String = "up",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PaymentRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val planId: String = "pro",
    val billingCycle: String = "monthly",
    val provider: String = "stripe",
    val amountPkr: Long = 0L,
    val status: String = "pending_verification",
    val referenceNote: String? = null,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AdminAuditLog(
    @DocumentId val id: String = "",
    val adminUid: String = "",
    val adminEmail: String = "",
    val action: String = "",
    val targetId: String = "",
    val details: String = "",
    val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SharedMessageItem(
    val role: String = "user",
    val assistantId: String = AssistantId.FRIDAY.name,
    val content: String = "",
    val createdAtMs: Long = 0L
)

@Keep
@IgnoreExtraProperties
data class SharedConversation(
    @DocumentId val id: String = "",
    val userId: String = "",
    val conversationId: String = "",
    val title: String = "Shared Conversation",
    val folder: String = "General",
    val activeAssistant: String = AssistantId.FRIDAY.name,
    val authorDisplayName: String = "MMC BOLT User",
    val messageCount: Long = 0L,
    val messages: List<SharedMessageItem> = emptyList(),
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

data class PendingAttachment(
    val id: String,
    val type: String, // "image" or "document"
    val name: String,
    val bitmap: Bitmap? = null,
    val documentText: String? = null,
    val mimeType: String? = null,
    val fileBytes: ByteArray? = null,
    val fileSizeBytes: Long = 0L,
    val summaryLabel: String? = null
)

data class GroundingSource(
    val title: String,
    val uri: String,
    val domain: String = ""
)

enum class DeepResearchStage(val label: String) {
    PLANNING("Planning research angles"),
    SEARCHING("Searching live web sources"),
    SYNTHESIZING("Synthesizing cited report"),
    COMPLETE("Research complete")
}

data class DeepResearchProgress(
    val stage: DeepResearchStage,
    val queries: List<String> = emptyList(),
    val sources: List<GroundingSource> = emptyList(),
    val draftReport: String = ""
)

data class MatchedConversationResult(
    val conversation: Conversation,
    val score: Float,
    val matchPercent: Int,
    val matchedExcerpt: String? = null,
    val matchReason: String = ""
)

data class CodeArtifact(
    val id: String,
    val filename: String,
    val language: String,
    val code: String
)

enum class BigAppleAspectRatio(val label: String) {
    SQUARE_1_1("1:1"),
    LANDSCAPE_16_9("16:9"),
    PORTRAIT_9_16("9:16"),
    CLASSIC_4_3("4:3"),
    PORTRAIT_3_4("3:4")
}

enum class BigAppleStyle(val label: String, val promptDirective: String) {
    REALISTIC("Realistic Photo", "photorealistic, ultra-detailed editorial photography, natural lighting, 85mm lens"),
    ANIME("Anime", "high-detail modern anime illustration, expressive lighting, crisp cel shading"),
    THREE_D("3D Render", "studio 3D octane render, tactile materials, global illumination, clean depth of field"),
    LOGO("Logo Design", "minimalist vector brand logo design, balanced geometry, crisp high-contrast silhouette"),
    POSTER("Poster Art", "bold graphic poster composition, dramatic typography-ready framing, rich contrast"),
    THUMBNAIL("Thumbnail", "high-impact vibrant YouTube thumbnail visual, clear focal subject, dramatic rim light"),
    PRODUCT("Product Shot", "commercial luxury product studio shot on sleek pedestal, softbox reflections")
}

data class BigAppleGalleryItem(
    val id: String,
    val prompt: String,
    val styleLabel: String,
    val aspectRatioLabel: String,
    val localFilePath: String,
    val createdAtMs: Long
)

data class UsageSummary(
    val planName: String = "FREE",
    val questionsRemainingLabel: String = "100 / hr left",
    val imagesRemainingLabel: String = "Locked on Free",
    val resetWindowLabel: String = "Rolling 60-minute window",
    val questionsUsed: Long = 0L,
    val questionsLimit: Long = 100L,
    val imagesUsed: Long = 0L,
    val imagesLimit: Long = 0L,
    val isQuestionLimitReached: Boolean = false,
    val isImageLimitReached: Boolean = false
)

data class BoltPointsLedger(
    val totalPoints: Int = 0,
    val totalActiveMinutes: Int = 0,
    val dailyPoints: Map<String, Int> = emptyMap(),
    val dailyActiveMinutes: Map<String, Int> = emptyMap()
)

data class DailyUsagePoint(
    val dateKey: String,
    val shortLabel: String,
    val fullLabel: String,
    val questionsCount: Int,
    val boltPointsEarned: Int,
    val cumulativeBoltPoints: Int,
    val activeMinutes: Int,
    val assistantCounts: Map<AssistantId, Int> = emptyMap()
)

data class AssistantUsageSlice(
    val assistant: AssistantId,
    val count: Int,
    val shareFraction: Float
)

data class StreakDayStatus(
    val dateKey: String,
    val shortLabel: String,
    val isActive: Boolean,
    val isToday: Boolean
)

data class StreakSummary(
    val currentStreak: Int = 0,
    val bestStreak: Int = 0,
    val isActiveToday: Boolean = false,
    val nextMilestoneDays: Int = 3,
    val recentSevenDays: List<StreakDayStatus> = emptyList()
)

data class UsageDashboardState(
    val rangeDays: Int = 7,
    val dailySeries: List<DailyUsagePoint> = emptyList(),
    val totalQuestionsAllTime: Int = 0,
    val questionsInRange: Int = 0,
    val questionsToday: Int = 0,
    val boltPointsBalance: Int = 0,
    val boltPointsInRange: Int = 0,
    val boltPointsToday: Int = 0,
    val totalActiveMinutes: Int = 0,
    val activeMinutesInRange: Int = 0,
    val currentActiveSecondsProgress: Int = 0,
    val activeDaysStreak: Int = 0,
    val bestStreak: Int = 0,
    val streakSummary: StreakSummary = StreakSummary(),
    val assistantBreakdown: List<AssistantUsageSlice> = emptyList()
)

sealed interface AuthDialogReason {
    data object GeneralSignIn : AuthDialogReason
    data object BigAppleRequiresAccount : AuthDialogReason
    data class LockedAssistant(val assistant: AssistantId) : AuthDialogReason
    data object CloudHistorySync : AuthDialogReason
    data object ShareRequiresAccount : AuthDialogReason
}

object ChatFolderDefaults {
    const val ALL_FILTER = "All"
    const val DEFAULT_FOLDER = "General"

    val BUILT_IN_FOLDERS: List<String> = listOf(
        "General",
        "Coding",
        "Homework",
        "General Ideas",
        "Images"
    )

    fun normalize(raw: String?): String {
        val cleaned = raw
            .orEmpty()
            .trim()
            .replace(Regex("\\s+"), " ")
            .take(40)
            .trim()
        return if (cleaned.isBlank() || cleaned.equals(ALL_FILTER, ignoreCase = true)) {
            DEFAULT_FOLDER
        } else {
            cleaned
        }
    }

    fun isProtectedFolder(folder: String): Boolean =
        folder.equals(ALL_FILTER, ignoreCase = true) ||
            BUILT_IN_FOLDERS.any { it.equals(folder.trim(), ignoreCase = true) }

    fun mergeOrderedFolders(
        customFolders: List<String>,
        conversationFolders: List<String>
    ): List<String> {
        val seenLower = mutableSetOf<String>()
        val result = mutableListOf<String>()
        fun addIfUnique(candidate: String) {
            val normalized = normalize(candidate)
            val key = normalized.lowercase()
            if (seenLower.add(key)) {
                result.add(normalized)
            }
        }
        BUILT_IN_FOLDERS.forEach(::addIfUnique)
        customFolders.forEach(::addIfUnique)
        conversationFolders.forEach { raw ->
            if (raw.isNotBlank()) addIfUnique(raw)
        }
        return result
    }
}

sealed interface CloudSyncStatus {
    data object LocalOnly : CloudSyncStatus
    data object Paused : CloudSyncStatus
    data class Syncing(val detail: String = "Syncing conversations…") : CloudSyncStatus
    data class Synced(
        val lastSyncedAtMs: Long,
        val syncedConversationsCount: Int
    ) : CloudSyncStatus
    data class Error(val message: String) : CloudSyncStatus
}

object CloudSyncUtils {
    fun sanitizeFirestoreId(rawId: String?, prefix: String): String {
        val cleaned = rawId
            .orEmpty()
            .trim()
            .replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
            .take(128)
        return if (cleaned.isNotBlank()) cleaned else "${prefix}_0"
    }

    fun formatLastSyncLabel(lastSyncedAtMs: Long, nowMs: Long = System.currentTimeMillis()): String {
        if (lastSyncedAtMs <= 0L) return "Never synced"
        val elapsedMs = (nowMs - lastSyncedAtMs).coerceAtLeast(0L)
        return when {
            elapsedMs < 60_000L -> "Just now"
            elapsedMs < 3_600_000L -> "${elapsedMs / 60_000L}m ago"
            elapsedMs < 86_400_000L -> "${elapsedMs / 3_600_000L}h ago"
            else -> "${elapsedMs / 86_400_000L}d ago"
        }
    }

    fun computeConversationSyncDiff(
        localConversations: List<Conversation>,
        cloudConversations: List<Conversation>,
        previouslySyncedIds: Set<String>
    ): ConversationSyncDiff {
        val cloudIds = cloudConversations.map { it.id }.toSet()
        val toUpload = localConversations.filter { local ->
            local.id !in cloudIds && local.id !in previouslySyncedIds
        }
        val toPruneLocally = localConversations
            .filter { local -> local.id !in cloudIds && local.id in previouslySyncedIds }
            .map { it.id }
        return ConversationSyncDiff(
            localConversationsToUpload = toUpload,
            removedFromCloudIdsToPrune = toPruneLocally
        )
    }
}

enum class BoltExchangeCategory(val label: String) {
    BOOST("Quota Boost"),
    IMAGE_PACK("Image Pack"),
    TRIAL_PASS("24h Pass"),
    VOUCHER("Plan Voucher")
}

enum class BoltExchangeRewardId(
    val id: String,
    val title: String,
    val subtitle: String,
    val costBp: Int,
    val category: BoltExchangeCategory,
    val bonusQuestions: Int = 0,
    val bonusImages: Int = 0,
    val durationMs: Long = 0L,
    val discountPkr: Long = 0L,
    val badgeText: String = ""
) {
    QUESTION_PACK_50(
        id = "question_pack_50",
        title = "+50 Bonus Questions",
        subtitle = "Extra question credits used automatically whenever your hourly cap runs out.",
        costBp = 50,
        category = BoltExchangeCategory.BOOST,
        bonusQuestions = 50,
        badgeText = "+50 Qs"
    ),
    IMAGE_PACK_5(
        id = "image_pack_5",
        title = "BIGAPPLE +5 Image Pack",
        subtitle = "Unlocks BIGAPPLE Image Studio and adds 5 AI image generations & edits.",
        costBp = 80,
        category = BoltExchangeCategory.IMAGE_PACK,
        bonusImages = 5,
        badgeText = "+5 Images"
    ),
    MMC_BOLT_PASS_24H(
        id = "mmc_bolt_pass_24h",
        title = "MMC BOLT 24h Pass",
        subtitle = "Unlock the flagship MMC BOLT general assistant on Bolt Starter or Guest mode for 24 hours.",
        costBp = 100,
        category = BoltExchangeCategory.TRIAL_PASS,
        durationMs = 86_400_000L,
        badgeText = "24h Unlock"
    ),
    CODDER_PASS_24H(
        id = "codder_pass_24h",
        title = "CODDER Studio 24h Pass",
        subtitle = "Unlock CODDER & live multi-file Code Studio workspace for 24 hours.",
        costBp = 120,
        category = BoltExchangeCategory.TRIAL_PASS,
        durationMs = 86_400_000L,
        badgeText = "24h Code"
    ),
    PRO_VOUCHER_250(
        id = "pro_voucher_250",
        title = "Rs. 250 Plan Voucher",
        subtitle = "Instant Rs. 250 discount voucher applied toward Bolt Pro or MMC+ Ultra upgrades.",
        costBp = 180,
        category = BoltExchangeCategory.VOUCHER,
        discountPkr = 250L,
        badgeText = "Rs. 250 OFF"
    ),
    ALL_ACCESS_PASS_24H(
        id = "all_access_pass_24h",
        title = "Bolt Pro All-Access 24h",
        subtitle = "Full Bolt Pro access: all 4 assistants, unlimited questions, plus +15 image credits for 24h.",
        costBp = 240,
        category = BoltExchangeCategory.TRIAL_PASS,
        bonusImages = 15,
        durationMs = 86_400_000L,
        badgeText = "BEST VALUE"
    ),
    MMC_PLUS_VOUCHER_600(
        id = "mmc_plus_voucher_600",
        title = "Rs. 600 Plan Voucher",
        subtitle = "High-value Rs. 600 discount voucher for monthly or yearly Bolt Pro / MMC+ Ultra upgrades.",
        costBp = 360,
        category = BoltExchangeCategory.VOUCHER,
        discountPkr = 600L,
        badgeText = "Rs. 600 OFF"
    );

    companion object {
        fun fromId(raw: String?): BoltExchangeRewardId? =
            entries.firstOrNull { it.id == raw }
    }
}

data class BoltDiscountVoucher(
    val id: String,
    val code: String,
    val discountPkr: Long,
    val createdAtMs: Long,
    val used: Boolean = false
)

data class BoltExchangeHistoryItem(
    val id: String,
    val rewardId: String,
    val title: String,
    val costBp: Int,
    val redeemedAtMs: Long,
    val detail: String
)

data class BoltExchangeWallet(
    val bonusQuestionsRemaining: Int = 0,
    val bonusImagesRemaining: Int = 0,
    val boltPassExpiresAtMs: Long = 0L,
    val codderPassExpiresAtMs: Long = 0L,
    val allAccessPassExpiresAtMs: Long = 0L,
    val vouchers: List<BoltDiscountVoucher> = emptyList(),
    val redemptionHistory: List<BoltExchangeHistoryItem> = emptyList()
) {
    fun hasActiveBoltPass(nowMs: Long = System.currentTimeMillis()): Boolean =
        boltPassExpiresAtMs > nowMs || allAccessPassExpiresAtMs > nowMs

    fun hasActiveCodderPass(nowMs: Long = System.currentTimeMillis()): Boolean =
        codderPassExpiresAtMs > nowMs || allAccessPassExpiresAtMs > nowMs

    fun hasActiveAllAccessPass(nowMs: Long = System.currentTimeMillis()): Boolean =
        allAccessPassExpiresAtMs > nowMs

    fun activeVouchers(): List<BoltDiscountVoucher> = vouchers.filterNot { it.used }

    fun hasAnyActivePassOrBoost(nowMs: Long = System.currentTimeMillis()): Boolean =
        bonusQuestionsRemaining > 0 ||
            bonusImagesRemaining > 0 ||
            hasActiveBoltPass(nowMs) ||
            hasActiveCodderPass(nowMs) ||
            hasActiveAllAccessPass(nowMs) ||
            vouchers.any { !it.used }
}

data class PlanFeatureSpec(
    val tierId: String,
    val badge: String,
    val tagline: String,
    val bpEarnRateLabel: String,
    val thinkingSupportLabel: String,
    val syncAndShareLabel: String,
    val highlights: List<String>
)

object PlanCatalogHelper {
    fun specFor(plan: SubscriptionPlan): PlanFeatureSpec = when (plan.id) {
        PlanTier.PRO.id -> PlanFeatureSpec(
            tierId = plan.id,
            badge = "BEST VALUE",
            tagline = "Unlimited power across all 4 specialized assistants",
            bpEarnRateLabel = "10 BP / min (1.25x)",
            thinkingSupportLabel = "Deep Thinking Unlocked",
            syncAndShareLabel = "Firestore Sync + Public Share Links",
            highlights = listOf(
                "Unlimited questions — no hourly or daily caps",
                "Unlimited BIGAPPLE AI image creation & editing",
                "Full access to MMC BOLT, FRIDAY, CODDER & BIGAPPLE",
                "1.25x Bolt Points earn rate (10 BP/min active usage)",
                "Interactive Code Studio, Deep Thinking & PDF/TXT export"
            )
        )
        PlanTier.MMC_PLUS.id -> PlanFeatureSpec(
            tierId = plan.id,
            badge = "2x BP • ULTRA",
            tagline = "Priority flagship routing, studio speed & double BP rewards",
            bpEarnRateLabel = "16 BP / min (2x BP)",
            thinkingSupportLabel = "Priority Deep Thinking",
            syncAndShareLabel = "Priority Sync + Fast-Track Support",
            highlights = listOf(
                "Everything in Bolt Pro with priority flagship AI routing",
                "2x Bolt Points earn rate (16 BP/min active usage)",
                "Unlimited multi-file Code Studio & Image Studio turns",
                "Priority verification for upgrades & feedback queue",
                "Public conversation sharing, PDF export & all tools"
            )
        )
        else -> PlanFeatureSpec(
            tierId = plan.id,
            badge = "FREE FOREVER",
            tagline = "Everyday study, homework & smart exploration",
            bpEarnRateLabel = "8 BP / min",
            thinkingSupportLabel = "Standard + Deep Thinking",
            syncAndShareLabel = "Room Offline + Firestore Sync",
            highlights = listOf(
                "${if (plan.questionLimit < 0) "Unlimited" else "${plan.questionLimit}/hr"} FRIDAY study & task conversations",
                if (plan.freeImagesEnabled) "Includes ${plan.imageLimit}/hr BIGAPPLE image starter" else "Unlock BIGAPPLE & CODDER anytime via BP Exchange",
                "Local Room history, folders, search & PDF/TXT export",
                "Earn 8 BP every active minute to claim free passes"
            )
        )
    }

    fun yearlySavingsPercent(monthlyPricePkr: Long, yearlyPricePkr: Long): Int {
        if (monthlyPricePkr <= 0L || yearlyPricePkr <= 0L) return 0
        val annualized = monthlyPricePkr * 12L
        if (yearlyPricePkr >= annualized) return 0
        return (((annualized - yearlyPricePkr) * 100.0) / annualized).toInt().coerceIn(1, 90)
    }

    fun effectiveMonthlyOnYearly(yearlyPricePkr: Long): Long {
        if (yearlyPricePkr <= 0L) return 0L
        return kotlin.math.round(yearlyPricePkr / 12.0).toLong()
    }

    fun applyVoucherDiscount(basePricePkr: Long, voucher: BoltDiscountVoucher?): Long {
        if (basePricePkr <= 0L) return 0L
        if (voucher == null || voucher.used || voucher.discountPkr <= 0L) return basePricePkr
        return (basePricePkr - voucher.discountPkr).coerceAtLeast(100L)
    }

    fun buildPaymentReferenceNote(userNote: String, voucher: BoltDiscountVoucher?): String? {
        val cleanUser = userNote.trim().take(80)
        val voucherTag = voucher?.takeIf { !it.used && it.discountPkr > 0L }?.let {
            "BP Voucher ${it.code} (-Rs.${it.discountPkr})"
        }
        val combined = when {
            voucherTag != null && cleanUser.isNotBlank() -> "$voucherTag | $cleanUser"
            voucherTag != null -> voucherTag
            cleanUser.isNotBlank() -> cleanUser
            else -> return null
        }
        return combined.take(120)
    }

    fun formatRemainingDuration(expiresAtMs: Long, nowMs: Long = System.currentTimeMillis()): String {
        val diff = expiresAtMs - nowMs
        if (diff <= 0L) return "Expired"
        val totalMinutes = (diff / 60_000L).coerceAtLeast(1L)
        val hours = totalMinutes / 60L
        val mins = totalMinutes % 60L
        return if (hours > 0L) "${hours}h ${mins}m left" else "${mins}m left"
    }
}

data class ConversationSyncDiff(
    val localConversationsToUpload: List<Conversation>,
    val removedFromCloudIdsToPrune: List<String>
)

