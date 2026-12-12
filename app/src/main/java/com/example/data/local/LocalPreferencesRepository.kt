package com.example.data.local

import android.content.Context
import android.graphics.Bitmap
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.model.AppSettings
import com.example.domain.model.AssistantId
import com.example.domain.model.BigAppleGalleryItem
import com.example.domain.model.BoltDiscountVoucher
import com.example.domain.model.BoltExchangeHistoryItem
import com.example.domain.model.BoltExchangeRewardId
import com.example.domain.model.BoltExchangeWallet
import com.example.domain.model.BoltPointsLedger
import com.example.domain.model.ChatFolderDefaults
import com.example.domain.model.ThemeMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.UUID

private val Context.mmcBoltDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "mmc_bolt_prefs",
    corruptionHandler = ReplaceFileCorruptionHandler(
        produceNewData = { emptyPreferences() }
    )
)

class LocalPreferencesRepository internal constructor(
    private val dataStore: DataStore<Preferences>,
    private val filesDir: File
) {

    constructor(context: Context) : this(
        dataStore = context.applicationContext.mmcBoltDataStore,
        filesDir = context.applicationContext.filesDir
    )

    private val themeKey = stringPreferencesKey("theme_mode")
    private val dynamicColorKey = booleanPreferencesKey("dynamic_color_enabled")
    private val languageKey = stringPreferencesKey("language_code")
    private val notificationsKey = booleanPreferencesKey("notifications_enabled")
    private val autoScrollKey = booleanPreferencesKey("auto_scroll_enabled")
    private val handsFreeVoiceSendKey = booleanPreferencesKey("hands_free_voice_send")
    private val autoReadAloudKey = booleanPreferencesKey("auto_read_aloud")
    private val ttsSpeechRateKey = floatPreferencesKey("tts_speech_rate")
    private val voicePreferAudioRecordingKey = booleanPreferencesKey("voice_prefer_audio_recording")
    private val selectedAssistantKey = stringPreferencesKey("selected_assistant")
    private val saveChatHistoryLocallyKey = booleanPreferencesKey("save_chat_history_locally")
    private val saveMediaLocallyKey = booleanPreferencesKey("save_media_locally")
    private val localHistoryRetentionDaysKey = intPreferencesKey("local_history_retention_days")
    private val guestQuestionCountKey = intPreferencesKey("guest_question_count")
    private val guestWindowStartMsKey = longPreferencesKey("guest_window_start_ms")
    private val galleryJsonKey = stringPreferencesKey("bigapple_gallery_json")
    private val boltPointsBalanceKey = intPreferencesKey("bolt_points_balance")
    private val totalActiveMinutesKey = intPreferencesKey("total_active_minutes")
    private val dailyBoltPointsJsonKey = stringPreferencesKey("daily_bolt_points_json")
    private val dailyActiveMinutesJsonKey = stringPreferencesKey("daily_active_minutes_json")
    private val bestStreakDaysKey = intPreferencesKey("best_streak_days")
    private val customFoldersJsonKey = stringPreferencesKey("custom_chat_folders_json")
    private val cloudSyncEnabledKey = booleanPreferencesKey("cloud_sync_enabled")
    private val lastCloudSyncMsKey = longPreferencesKey("last_cloud_sync_ms")
    private val thinkingModeEnabledKey = booleanPreferencesKey("thinking_mode_enabled")
    private val webSearchEnabledKey = booleanPreferencesKey("web_search_enabled")
    private val bonusQuestionsRemainingKey = intPreferencesKey("bonus_questions_remaining")
    private val bonusImagesRemainingKey = intPreferencesKey("bonus_images_remaining")
    private val boltPassExpiresAtMsKey = longPreferencesKey("bolt_pass_expires_at_ms")
    private val codderPassExpiresAtMsKey = longPreferencesKey("codder_pass_expires_at_ms")
    private val allAccessPassExpiresAtMsKey = longPreferencesKey("all_access_pass_expires_at_ms")
    private val bpVouchersDataKey = stringPreferencesKey("bp_vouchers_data")
    private val bpRedemptionHistoryDataKey = stringPreferencesKey("bp_redemption_history_data")

    private fun knownCloudIdsKey(uid: String) =
        stringSetPreferencesKey("known_cloud_conv_ids_${uid.take(64)}")

    private fun pendingCloudMsgIdsKey(uid: String) =
        stringSetPreferencesKey("pending_cloud_msg_ids_${uid.take(64)}")

    private fun lastActiveConvIdKey(ownerId: String) =
        stringPreferencesKey("last_active_conv_id_${ownerId.ifBlank { "guest" }.take(64)}")

    private val safeDataFlow: Flow<Preferences> = dataStore.data.catch { error ->
        if (error is IOException) emit(emptyPreferences()) else throw error
    }

    val appSettingsFlow: Flow<AppSettings> = safeDataFlow.map { prefs ->
        AppSettings(
            themeMode = ThemeMode.fromKey(prefs[themeKey]),
            dynamicColorEnabled = prefs[dynamicColorKey] ?: true,
            language = prefs[languageKey] ?: "en",
            notificationsEnabled = prefs[notificationsKey] ?: true,
            autoScrollEnabled = prefs[autoScrollKey] ?: true,
            handsFreeVoiceSend = prefs[handsFreeVoiceSendKey] ?: true,
            autoReadAloud = prefs[autoReadAloudKey] ?: false,
            ttsSpeechRate = (prefs[ttsSpeechRateKey] ?: 1.0f).coerceIn(0.75f, 1.5f),
            voicePreferAudioRecording = prefs[voicePreferAudioRecordingKey] ?: false,
            selectedAssistant = AssistantId.fromRaw(prefs[selectedAssistantKey]),
            saveChatHistoryLocally = prefs[saveChatHistoryLocallyKey] ?: true,
            saveMediaAttachmentsLocally = prefs[saveMediaLocallyKey] ?: true,
            localHistoryRetentionDays = prefs[localHistoryRetentionDaysKey] ?: 0,
            thinkingModeEnabled = prefs[thinkingModeEnabledKey] ?: false,
            webSearchEnabled = prefs[webSearchEnabledKey] ?: false
        )
    }

    val themeModeFlow: Flow<ThemeMode> = safeDataFlow.map { prefs ->
        ThemeMode.fromKey(prefs[themeKey])
    }

    val dynamicColorEnabledFlow: Flow<Boolean> = safeDataFlow.map { prefs ->
        prefs[dynamicColorKey] ?: true
    }

    val languageFlow: Flow<String> = safeDataFlow.map { prefs ->
        prefs[languageKey] ?: "en"
    }

    val notificationsEnabledFlow: Flow<Boolean> = safeDataFlow.map { prefs ->
        prefs[notificationsKey] ?: true
    }

    val autoScrollEnabledFlow: Flow<Boolean> = safeDataFlow.map { prefs ->
        prefs[autoScrollKey] ?: true
    }

    val handsFreeVoiceSendFlow: Flow<Boolean> = safeDataFlow.map { prefs ->
        prefs[handsFreeVoiceSendKey] ?: true
    }

    val autoReadAloudFlow: Flow<Boolean> = safeDataFlow.map { prefs ->
        prefs[autoReadAloudKey] ?: false
    }

    val ttsSpeechRateFlow: Flow<Float> = safeDataFlow.map { prefs ->
        (prefs[ttsSpeechRateKey] ?: 1.0f).coerceIn(0.75f, 1.5f)
    }

    val voicePreferAudioRecordingFlow: Flow<Boolean> = safeDataFlow.map { prefs ->
        prefs[voicePreferAudioRecordingKey] ?: false
    }

    val selectedAssistantFlow: Flow<AssistantId> = safeDataFlow.map { prefs ->
        AssistantId.fromRaw(prefs[selectedAssistantKey])
    }

    val saveChatHistoryLocallyFlow: Flow<Boolean> = safeDataFlow.map { prefs ->
        prefs[saveChatHistoryLocallyKey] ?: true
    }

    val saveMediaAttachmentsLocallyFlow: Flow<Boolean> = safeDataFlow.map { prefs ->
        prefs[saveMediaLocallyKey] ?: true
    }

    val localHistoryRetentionDaysFlow: Flow<Int> = safeDataFlow.map { prefs ->
        prefs[localHistoryRetentionDaysKey] ?: 0
    }

    val guestUsageFlow: Flow<Pair<Int, Long>> = safeDataFlow.map { prefs ->
        val count = prefs[guestQuestionCountKey] ?: 0
        val start = prefs[guestWindowStartMsKey] ?: 0L
        count to start
    }

    val galleryFlow: Flow<List<BigAppleGalleryItem>> = safeDataFlow.map { prefs ->
        parseGalleryJson(prefs[galleryJsonKey] ?: "[]")
    }

    val boltPointsLedgerFlow: Flow<BoltPointsLedger> = safeDataFlow.map { prefs ->
        BoltPointsLedger(
            totalPoints = prefs[boltPointsBalanceKey] ?: 0,
            totalActiveMinutes = prefs[totalActiveMinutesKey] ?: 0,
            dailyPoints = parseDailyIntMap(prefs[dailyBoltPointsJsonKey] ?: "{}"),
            dailyActiveMinutes = parseDailyIntMap(prefs[dailyActiveMinutesJsonKey] ?: "{}")
        )
    }

    val bestStreakDaysFlow: Flow<Int> = safeDataFlow.map { prefs ->
        prefs[bestStreakDaysKey] ?: 0
    }

    val customFoldersFlow: Flow<List<String>> = safeDataFlow.map { prefs ->
        parseStringListJson(prefs[customFoldersJsonKey] ?: "")
    }

    val cloudSyncEnabledFlow: Flow<Boolean> = safeDataFlow.map { prefs ->
        prefs[cloudSyncEnabledKey] ?: true
    }

    val lastCloudSyncMsFlow: Flow<Long> = safeDataFlow.map { prefs ->
        prefs[lastCloudSyncMsKey] ?: 0L
    }

    val thinkingModeEnabledFlow: Flow<Boolean> = safeDataFlow.map { prefs ->
        prefs[thinkingModeEnabledKey] ?: false
    }

    val webSearchEnabledFlow: Flow<Boolean> = safeDataFlow.map { prefs ->
        prefs[webSearchEnabledKey] ?: false
    }

    val boltExchangeWalletFlow: Flow<BoltExchangeWallet> = safeDataFlow.map { prefs ->
        BoltExchangeWallet(
            bonusQuestionsRemaining = (prefs[bonusQuestionsRemainingKey] ?: 0).coerceAtLeast(0),
            bonusImagesRemaining = (prefs[bonusImagesRemainingKey] ?: 0).coerceAtLeast(0),
            boltPassExpiresAtMs = (prefs[boltPassExpiresAtMsKey] ?: 0L).coerceAtLeast(0L),
            codderPassExpiresAtMs = (prefs[codderPassExpiresAtMsKey] ?: 0L).coerceAtLeast(0L),
            allAccessPassExpiresAtMs = (prefs[allAccessPassExpiresAtMsKey] ?: 0L).coerceAtLeast(0L),
            vouchers = parseVouchers(prefs[bpVouchersDataKey].orEmpty()),
            redemptionHistory = parseRedemptionHistory(prefs[bpRedemptionHistoryDataKey].orEmpty())
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        dataStore.edit { prefs ->
            prefs[themeKey] = mode.key
        }
    }

    suspend fun setDynamicColorEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[dynamicColorKey] = enabled
        }
    }

    suspend fun setLanguage(lang: String) {
        dataStore.edit { prefs ->
            prefs[languageKey] = lang
        }
    }

    suspend fun setNotificationsEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[notificationsKey] = enabled
        }
    }

    suspend fun setAutoScrollEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[autoScrollKey] = enabled
        }
    }

    suspend fun setHandsFreeVoiceSend(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[handsFreeVoiceSendKey] = enabled
        }
    }

    suspend fun setAutoReadAloud(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[autoReadAloudKey] = enabled
        }
    }

    suspend fun setTtsSpeechRate(rate: Float) {
        val clamped = rate.coerceIn(0.75f, 1.5f)
        dataStore.edit { prefs ->
            prefs[ttsSpeechRateKey] = clamped
        }
    }

    suspend fun setVoicePreferAudioRecording(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[voicePreferAudioRecordingKey] = enabled
        }
    }

    suspend fun setSelectedAssistant(assistant: AssistantId) {
        dataStore.edit { prefs ->
            prefs[selectedAssistantKey] = assistant.name
        }
    }

    suspend fun setSaveChatHistoryLocally(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[saveChatHistoryLocallyKey] = enabled
        }
    }

    suspend fun setSaveMediaAttachmentsLocally(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[saveMediaLocallyKey] = enabled
        }
    }

    suspend fun setLocalHistoryRetentionDays(days: Int) {
        val sanitized = days.coerceAtLeast(0)
        dataStore.edit { prefs ->
            prefs[localHistoryRetentionDaysKey] = sanitized
        }
    }

    suspend fun setCloudSyncEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[cloudSyncEnabledKey] = enabled
        }
    }

    suspend fun setLastCloudSyncMs(timestampMs: Long) {
        dataStore.edit { prefs ->
            prefs[lastCloudSyncMsKey] = timestampMs.coerceAtLeast(0L)
        }
    }

    suspend fun setThinkingModeEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[thinkingModeEnabledKey] = enabled
        }
    }

    suspend fun setWebSearchEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[webSearchEnabledKey] = enabled
        }
    }

    suspend fun getKnownCloudConvIds(uid: String): Set<String> {
        if (uid.isBlank()) return emptySet()
        return safeDataFlow.first()[knownCloudIdsKey(uid)] ?: emptySet()
    }

    suspend fun saveKnownCloudConvIds(uid: String, ids: Set<String>) {
        if (uid.isBlank()) return
        dataStore.edit { prefs ->
            prefs[knownCloudIdsKey(uid)] = ids.take(500).toSet()
        }
    }

    suspend fun addKnownCloudConvId(uid: String, convId: String) {
        if (uid.isBlank() || convId.isBlank()) return
        dataStore.edit { prefs ->
            val key = knownCloudIdsKey(uid)
            val current = prefs[key] ?: emptySet()
            prefs[key] = (current + convId).take(500).toSet()
        }
    }

    suspend fun getPendingCloudMessageIds(uid: String): Set<String> {
        if (uid.isBlank()) return emptySet()
        return safeDataFlow.first()[pendingCloudMsgIdsKey(uid)] ?: emptySet()
    }

    suspend fun markPendingCloudMessageId(uid: String, messageId: String) {
        if (uid.isBlank() || messageId.isBlank()) return
        dataStore.edit { prefs ->
            val key = pendingCloudMsgIdsKey(uid)
            val current = prefs[key] ?: emptySet()
            prefs[key] = (current + messageId).take(500).toSet()
        }
    }

    suspend fun clearPendingCloudMessageIds(uid: String, messageIds: Collection<String>) {
        if (uid.isBlank() || messageIds.isEmpty()) return
        val toRemove = messageIds.toSet()
        dataStore.edit { prefs ->
            val key = pendingCloudMsgIdsKey(uid)
            val current = prefs[key] ?: emptySet()
            val updated = current - toRemove
            if (updated.isEmpty()) {
                prefs.remove(key)
            } else {
                prefs[key] = updated
            }
        }
    }

    fun lastActiveConversationIdFlow(ownerId: String): Flow<String?> =
        safeDataFlow.map { prefs ->
            prefs[lastActiveConvIdKey(ownerId)]?.takeIf { it.isNotBlank() }
        }

    suspend fun setLastActiveConversationId(ownerId: String, conversationId: String?) {
        dataStore.edit { prefs ->
            val key = lastActiveConvIdKey(ownerId)
            if (conversationId.isNullOrBlank()) {
                prefs.remove(key)
            } else {
                prefs[key] = conversationId
            }
        }
    }

    suspend fun resetSettingsToDefaults() {
        dataStore.edit { prefs ->
            prefs.remove(themeKey)
            prefs.remove(dynamicColorKey)
            prefs.remove(languageKey)
            prefs.remove(notificationsKey)
            prefs.remove(autoScrollKey)
            prefs.remove(handsFreeVoiceSendKey)
            prefs.remove(autoReadAloudKey)
            prefs.remove(ttsSpeechRateKey)
            prefs.remove(voicePreferAudioRecordingKey)
            prefs.remove(selectedAssistantKey)
            prefs.remove(saveChatHistoryLocallyKey)
            prefs.remove(saveMediaLocallyKey)
            prefs.remove(localHistoryRetentionDaysKey)
            prefs.remove(cloudSyncEnabledKey)
            prefs.remove(thinkingModeEnabledKey)
            prefs.remove(webSearchEnabledKey)
        }
    }

    suspend fun reserveGuestQuestion(limitPerHour: Int = 100): Boolean {
        val now = System.currentTimeMillis()
        var allowed = false
        dataStore.edit { prefs ->
            val start = prefs[guestWindowStartMsKey] ?: 0L
            val count = prefs[guestQuestionCountKey] ?: 0
            if (start == 0L || now - start >= 3_600_000L) {
                prefs[guestWindowStartMsKey] = now
                prefs[guestQuestionCountKey] = 1
                allowed = true
            } else if (count < limitPerHour) {
                prefs[guestQuestionCountKey] = count + 1
                allowed = true
            } else {
                allowed = false
            }
        }
        return allowed
    }

    suspend fun refundGuestQuestion() {
        dataStore.edit { prefs ->
            val count = prefs[guestQuestionCountKey] ?: 0
            if (count > 0) {
                prefs[guestQuestionCountKey] = count - 1
            }
        }
    }

    suspend fun creditBoltPointsForActiveMinute(dateKey: String, pointsPerMinute: Int = 8) {
        if (dateKey.isBlank() || pointsPerMinute <= 0) return
        dataStore.edit { prefs ->
            val updatedTotalPoints = (prefs[boltPointsBalanceKey] ?: 0) + pointsPerMinute
            val updatedTotalMinutes = (prefs[totalActiveMinutesKey] ?: 0) + 1
            prefs[boltPointsBalanceKey] = updatedTotalPoints
            prefs[totalActiveMinutesKey] = updatedTotalMinutes

            val pointsMap = parseDailyIntMap(prefs[dailyBoltPointsJsonKey] ?: "{}").toMutableMap()
            pointsMap[dateKey] = (pointsMap[dateKey] ?: 0) + pointsPerMinute
            prefs[dailyBoltPointsJsonKey] = serializeDailyIntMap(pointsMap)

            val minutesMap = parseDailyIntMap(prefs[dailyActiveMinutesJsonKey] ?: "{}").toMutableMap()
            minutesMap[dateKey] = (minutesMap[dateKey] ?: 0) + 1
            prefs[dailyActiveMinutesJsonKey] = serializeDailyIntMap(minutesMap)
        }
    }

    suspend fun updateBestStreakIfHigher(streak: Int) {
        if (streak <= 0) return
        dataStore.edit { prefs ->
            val current = prefs[bestStreakDaysKey] ?: 0
            if (streak > current) {
                prefs[bestStreakDaysKey] = streak
            }
        }
    }

    suspend fun redeemBoltReward(
        reward: BoltExchangeRewardId,
        nowMs: Long = System.currentTimeMillis()
    ): Result<BoltExchangeHistoryItem> {
        var errorMsg: String? = null
        var recordedItem: BoltExchangeHistoryItem? = null

        dataStore.edit { prefs ->
            val currentBalance = (prefs[boltPointsBalanceKey] ?: 0).coerceAtLeast(0)
            if (currentBalance < reward.costBp) {
                errorMsg = "Need ${reward.costBp} BP to redeem ${reward.title} (current balance: $currentBalance BP)."
                return@edit
            }

            prefs[boltPointsBalanceKey] = currentBalance - reward.costBp

            val detail = when (reward) {
                BoltExchangeRewardId.QUESTION_PACK_50 -> {
                    val updated = (prefs[bonusQuestionsRemainingKey] ?: 0) + reward.bonusQuestions
                    prefs[bonusQuestionsRemainingKey] = updated
                    "Added +${reward.bonusQuestions} bonus questions (total: $updated)."
                }
                BoltExchangeRewardId.IMAGE_PACK_5 -> {
                    val updated = (prefs[bonusImagesRemainingKey] ?: 0) + reward.bonusImages
                    prefs[bonusImagesRemainingKey] = updated
                    "Added +${reward.bonusImages} BIGAPPLE images (total: $updated)."
                }
                BoltExchangeRewardId.MMC_BOLT_PASS_24H -> {
                    val currentExpiry = prefs[boltPassExpiresAtMsKey] ?: 0L
                    val nextExpiry = maxOf(nowMs, currentExpiry) + reward.durationMs
                    prefs[boltPassExpiresAtMsKey] = nextExpiry
                    "MMC BOLT unlocked for 24 hours."
                }
                BoltExchangeRewardId.CODDER_PASS_24H -> {
                    val currentExpiry = prefs[codderPassExpiresAtMsKey] ?: 0L
                    val nextExpiry = maxOf(nowMs, currentExpiry) + reward.durationMs
                    prefs[codderPassExpiresAtMsKey] = nextExpiry
                    "CODDER & Code Studio unlocked for 24 hours."
                }
                BoltExchangeRewardId.ALL_ACCESS_PASS_24H -> {
                    val currentExpiry = prefs[allAccessPassExpiresAtMsKey] ?: 0L
                    val nextExpiry = maxOf(nowMs, currentExpiry) + reward.durationMs
                    prefs[allAccessPassExpiresAtMsKey] = nextExpiry
                    val updatedImgs = (prefs[bonusImagesRemainingKey] ?: 0) + reward.bonusImages
                    prefs[bonusImagesRemainingKey] = updatedImgs
                    "All assistants, unlimited questions & +${reward.bonusImages} images active for 24h."
                }
                BoltExchangeRewardId.PRO_VOUCHER_250,
                BoltExchangeRewardId.MMC_PLUS_VOUCHER_600 -> {
                    val existing = parseVouchers(prefs[bpVouchersDataKey].orEmpty()).toMutableList()
                    val code = "BP${reward.discountPkr}-${UUID.randomUUID().toString().replace("-", "").take(6).uppercase()}"
                    val voucher = BoltDiscountVoucher(
                        id = "vch_${UUID.randomUUID().toString().replace("-", "").take(12)}",
                        code = code,
                        discountPkr = reward.discountPkr,
                        createdAtMs = nowMs,
                        used = false
                    )
                    existing.add(0, voucher)
                    prefs[bpVouchersDataKey] = serializeVouchers(existing.take(25))
                    "Voucher $code (Rs. ${reward.discountPkr} OFF) added to wallet."
                }
            }

            val historyItem = BoltExchangeHistoryItem(
                id = "bpx_${UUID.randomUUID().toString().replace("-", "").take(12)}",
                rewardId = reward.id,
                title = reward.title,
                costBp = reward.costBp,
                redeemedAtMs = nowMs,
                detail = detail
            )
            val history = parseRedemptionHistory(prefs[bpRedemptionHistoryDataKey].orEmpty()).toMutableList()
            history.add(0, historyItem)
            prefs[bpRedemptionHistoryDataKey] = serializeRedemptionHistory(history.take(40))
            recordedItem = historyItem
        }

        val err = errorMsg
        val item = recordedItem
        return if (err != null || item == null) {
            Result.failure(IllegalStateException(err ?: "Unable to redeem Bolt Points."))
        } else {
            Result.success(item)
        }
    }

    suspend fun consumeBonusQuestion(): Boolean {
        var consumed = false
        dataStore.edit { prefs ->
            val current = prefs[bonusQuestionsRemainingKey] ?: 0
            if (current > 0) {
                prefs[bonusQuestionsRemainingKey] = current - 1
                consumed = true
            }
        }
        return consumed
    }

    suspend fun refundBonusQuestion() {
        dataStore.edit { prefs ->
            val current = (prefs[bonusQuestionsRemainingKey] ?: 0).coerceAtLeast(0)
            prefs[bonusQuestionsRemainingKey] = current + 1
        }
    }

    suspend fun consumeBonusImage(): Boolean {
        var consumed = false
        dataStore.edit { prefs ->
            val current = prefs[bonusImagesRemainingKey] ?: 0
            if (current > 0) {
                prefs[bonusImagesRemainingKey] = current - 1
                consumed = true
            }
        }
        return consumed
    }

    suspend fun refundBonusImage() {
        dataStore.edit { prefs ->
            val current = (prefs[bonusImagesRemainingKey] ?: 0).coerceAtLeast(0)
            prefs[bonusImagesRemainingKey] = current + 1
        }
    }

    suspend fun markVoucherUsed(voucherId: String): BoltDiscountVoucher? {
        if (voucherId.isBlank()) return null
        var matched: BoltDiscountVoucher? = null
        dataStore.edit { prefs ->
            val current = parseVouchers(prefs[bpVouchersDataKey].orEmpty())
            val updated = current.map { item ->
                if (item.id == voucherId && !item.used) {
                    val usedItem = item.copy(used = true)
                    matched = usedItem
                    usedItem
                } else {
                    item
                }
            }
            if (matched != null) {
                prefs[bpVouchersDataKey] = serializeVouchers(updated)
            }
        }
        return matched
    }

    suspend fun saveGeneratedBitmap(
        bitmap: Bitmap,
        prompt: String,
        styleLabel: String,
        aspectRatioLabel: String
    ): BigAppleGalleryItem = withContext(Dispatchers.IO) {
        val dir = File(filesDir, "bigapple_gallery")
        if (!dir.exists()) dir.mkdirs()
        val id = UUID.randomUUID().toString()
        val file = File(dir, "bigapple_$id.png")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 95, out)
        }
        val item = BigAppleGalleryItem(
            id = id,
            prompt = prompt,
            styleLabel = styleLabel,
            aspectRatioLabel = aspectRatioLabel,
            localFilePath = file.absolutePath,
            createdAtMs = System.currentTimeMillis()
        )
        dataStore.edit { prefs ->
            val current = parseGalleryJson(prefs[galleryJsonKey] ?: "[]").toMutableList()
            current.add(0, item)
            prefs[galleryJsonKey] = serializeGalleryJson(current.take(60))
        }
        item
    }

    suspend fun saveAttachmentBitmap(bitmap: Bitmap): String = withContext(Dispatchers.IO) {
        val dir = File(filesDir, "chat_attachments")
        if (!dir.exists()) dir.mkdirs()
        val file = File(dir, "att_${UUID.randomUUID()}.jpg")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, 88, out)
        }
        file.absolutePath
    }

    suspend fun deleteGalleryItem(id: String) {
        var deletedFilePath: String? = null
        dataStore.edit { prefs ->
            val current = parseGalleryJson(prefs[galleryJsonKey] ?: "[]")
            val target = current.firstOrNull { it.id == id }
            if (target != null) {
                deletedFilePath = target.localFilePath
                val remaining = current.filterNot { it.id == id }
                prefs[galleryJsonKey] = serializeGalleryJson(remaining)
            }
        }
        val path = deletedFilePath
        if (!path.isNullOrBlank()) {
            withContext(Dispatchers.IO) {
                runCatching { File(path).delete() }
            }
        }
    }

    suspend fun computeLocalMediaCacheBytes(): Long = withContext(Dispatchers.IO) {
        val galleryBytes = File(filesDir, "bigapple_gallery")
            .takeIf { it.exists() }
            ?.walkTopDown()
            ?.filter { it.isFile }
            ?.sumOf { it.length() }
            ?: 0L
        val attachmentBytes = File(filesDir, "chat_attachments")
            .takeIf { it.exists() }
            ?.walkTopDown()
            ?.filter { it.isFile }
            ?.sumOf { it.length() }
            ?: 0L
        galleryBytes + attachmentBytes
    }

    suspend fun clearAllLocalMediaCache() {
        dataStore.edit { prefs ->
            prefs.remove(galleryJsonKey)
        }
        withContext(Dispatchers.IO) {
            runCatching { File(filesDir, "bigapple_gallery").deleteRecursively() }
            runCatching { File(filesDir, "chat_attachments").deleteRecursively() }
        }
    }

    suspend fun addCustomFolder(rawName: String): String {
        val normalized = ChatFolderDefaults.normalize(rawName)
        dataStore.edit { prefs ->
            val current = parseStringListJson(prefs[customFoldersJsonKey] ?: "").toMutableList()
            val exists = ChatFolderDefaults.BUILT_IN_FOLDERS.any { it.equals(normalized, ignoreCase = true) } ||
                current.any { it.equals(normalized, ignoreCase = true) }
            if (!exists) {
                current.add(normalized)
                prefs[customFoldersJsonKey] = serializeStringListJson(current.take(40))
            }
        }
        return normalized
    }

    suspend fun renameCustomFolder(oldName: String, newRawName: String): String {
        val normalizedNew = ChatFolderDefaults.normalize(newRawName)
        dataStore.edit { prefs ->
            val current = parseStringListJson(prefs[customFoldersJsonKey] ?: "")
            val updated = mutableListOf<String>()
            val seen = mutableSetOf<String>()
            var replaced = false
            current.forEach { item ->
                val candidate = if (item.equals(oldName.trim(), ignoreCase = true)) {
                    replaced = true
                    normalizedNew
                } else {
                    item
                }
                if (!ChatFolderDefaults.BUILT_IN_FOLDERS.any { it.equals(candidate, ignoreCase = true) } &&
                    seen.add(candidate.lowercase())
                ) {
                    updated.add(candidate)
                }
            }
            if (!replaced &&
                !ChatFolderDefaults.BUILT_IN_FOLDERS.any { it.equals(normalizedNew, ignoreCase = true) } &&
                seen.add(normalizedNew.lowercase())
            ) {
                updated.add(normalizedNew)
            }
            prefs[customFoldersJsonKey] = serializeStringListJson(updated.take(40))
        }
        return normalizedNew
    }

    suspend fun removeCustomFolder(folderName: String) {
        dataStore.edit { prefs ->
            val current = parseStringListJson(prefs[customFoldersJsonKey] ?: "")
            val remaining = current.filterNot { it.equals(folderName.trim(), ignoreCase = true) }
            prefs[customFoldersJsonKey] = serializeStringListJson(remaining)
        }
    }

    private fun parseStringListJson(raw: String): List<String> {
        if (raw.isBlank()) return emptyList()
        val seen = mutableSetOf<String>()
        return raw.split('\n').mapNotNull { entry ->
            val trimmed = entry.trim()
            if (trimmed.isBlank()) return@mapNotNull null
            val normalized = ChatFolderDefaults.normalize(trimmed)
            if (seen.add(normalized.lowercase())) normalized else null
        }
    }

    private fun serializeStringListJson(items: List<String>): String {
        return items.joinToString(separator = "\n") { ChatFolderDefaults.normalize(it) }
    }

    private fun parseGalleryJson(json: String): List<BigAppleGalleryItem> {
        return try {
            val array = JSONArray(json)
            (0 until array.length()).mapNotNull { idx ->
                val obj = array.optJSONObject(idx) ?: return@mapNotNull null
                val path = obj.optString("localFilePath")
                if (path.isBlank() || !File(path).exists()) return@mapNotNull null
                BigAppleGalleryItem(
                    id = obj.optString("id"),
                    prompt = obj.optString("prompt"),
                    styleLabel = obj.optString("styleLabel"),
                    aspectRatioLabel = obj.optString("aspectRatioLabel"),
                    localFilePath = path,
                    createdAtMs = obj.optLong("createdAtMs")
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun serializeGalleryJson(items: List<BigAppleGalleryItem>): String {
        val array = JSONArray()
        items.forEach { item ->
            array.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("prompt", item.prompt)
                    put("styleLabel", item.styleLabel)
                    put("aspectRatioLabel", item.aspectRatioLabel)
                    put("localFilePath", item.localFilePath)
                    put("createdAtMs", item.createdAtMs)
                }
            )
        }
        return array.toString()
    }

    private fun parseDailyIntMap(raw: String): Map<String, Int> {
        if (raw.isBlank() || raw == "{}") return emptyMap()
        val result = linkedMapOf<String, Int>()
        raw.split('|').forEach { entry ->
            val sep = entry.indexOf('=')
            if (sep > 0 && sep < entry.lastIndex) {
                val key = entry.substring(0, sep).trim()
                val value = entry.substring(sep + 1).trim().toIntOrNull() ?: 0
                if (key.isNotBlank() && value > 0) {
                    result[key] = value
                }
            }
        }
        return result
    }

    private fun serializeDailyIntMap(map: Map<String, Int>): String {
        return map.entries
            .filter { it.key.isNotBlank() && it.value > 0 }
            .sortedByDescending { it.key }
            .take(90)
            .sortedBy { it.key }
            .joinToString(separator = "|") { (key, value) ->
                val safeKey = key.replace("|", "").replace("=", "").trim()
                "$safeKey=$value"
            }
    }

    private fun parseVouchers(raw: String): List<BoltDiscountVoucher> {
        if (raw.isBlank()) return emptyList()
        return raw.lineSequence().mapNotNull { line ->
            if (line.isBlank()) return@mapNotNull null
            val parts = line.split('\t')
            if (parts.size < 5) return@mapNotNull null
            val discount = parts[2].toLongOrNull() ?: return@mapNotNull null
            val created = parts[3].toLongOrNull() ?: 0L
            val used = parts[4].toBooleanStrictOrNull() ?: false
            BoltDiscountVoucher(
                id = parts[0],
                code = parts[1],
                discountPkr = discount,
                createdAtMs = created,
                used = used
            )
        }.toList()
    }

    private fun serializeVouchers(items: List<BoltDiscountVoucher>): String {
        return items.joinToString("\n") { v ->
            listOf(
                sanitizeToken(v.id),
                sanitizeToken(v.code),
                v.discountPkr.toString(),
                v.createdAtMs.toString(),
                v.used.toString()
            ).joinToString("\t")
        }
    }

    private fun parseRedemptionHistory(raw: String): List<BoltExchangeHistoryItem> {
        if (raw.isBlank()) return emptyList()
        return raw.lineSequence().mapNotNull { line ->
            if (line.isBlank()) return@mapNotNull null
            val parts = line.split('\t')
            if (parts.size < 6) return@mapNotNull null
            val cost = parts[3].toIntOrNull() ?: 0
            val ts = parts[4].toLongOrNull() ?: 0L
            BoltExchangeHistoryItem(
                id = parts[0],
                rewardId = parts[1],
                title = parts[2],
                costBp = cost,
                redeemedAtMs = ts,
                detail = parts[5]
            )
        }.toList()
    }

    private fun serializeRedemptionHistory(items: List<BoltExchangeHistoryItem>): String {
        return items.joinToString("\n") { item ->
            listOf(
                sanitizeToken(item.id),
                sanitizeToken(item.rewardId),
                sanitizeToken(item.title),
                item.costBp.toString(),
                item.redeemedAtMs.toString(),
                sanitizeToken(item.detail)
            ).joinToString("\t")
        }
    }

    private fun sanitizeToken(raw: String): String =
        raw.replace('\t', ' ').replace('\n', ' ').replace('\r', ' ').trim()
}
