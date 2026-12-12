package com.example

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.example.data.local.LocalPreferencesRepository
import com.example.domain.model.AppSettings
import com.example.domain.model.AssistantId
import com.example.domain.model.ChatFolderDefaults
import com.example.domain.model.ThemeMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class LocalPreferencesRepositoryTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun appSettings_persistAcrossSimulatedAppRestarts() = runBlocking {
        val prefsFile = File(tempFolder.root, "mmc_bolt_prefs.preferences_pb")

        // Session 1: write customized theme and app preferences
        val session1Job = SupervisorJob()
        val session1Scope = CoroutineScope(Dispatchers.IO + session1Job)
        val repo1 = LocalPreferencesRepository(
            dataStore = PreferenceDataStoreFactory.create(
                scope = session1Scope,
                produceFile = { prefsFile }
            ),
            filesDir = tempFolder.root
        )

        assertEquals(AppSettings(), repo1.appSettingsFlow.first())

        repo1.setThemeMode(ThemeMode.LIGHT)
        repo1.setDynamicColorEnabled(false)
        repo1.setLanguage("ur")
        repo1.setNotificationsEnabled(false)
        repo1.setAutoScrollEnabled(false)
        repo1.setHandsFreeVoiceSend(false)
        repo1.setVoicePreferAudioRecording(true)
        repo1.setSelectedAssistant(AssistantId.CODDER)
        repo1.setSaveChatHistoryLocally(false)
        repo1.setSaveMediaAttachmentsLocally(false)
        repo1.setLocalHistoryRetentionDays(7)
        repo1.setThinkingModeEnabled(true)
        repo1.setWebSearchEnabled(true)

        val savedInSession1 = repo1.appSettingsFlow.first()
        assertEquals(ThemeMode.LIGHT, savedInSession1.themeMode)
        assertFalse(savedInSession1.dynamicColorEnabled)
        assertEquals("ur", savedInSession1.language)
        assertFalse(savedInSession1.notificationsEnabled)
        assertFalse(savedInSession1.autoScrollEnabled)
        assertFalse(savedInSession1.handsFreeVoiceSend)
        assertTrue(savedInSession1.voicePreferAudioRecording)
        assertEquals(AssistantId.CODDER, savedInSession1.selectedAssistant)
        assertFalse(savedInSession1.saveChatHistoryLocally)
        assertFalse(savedInSession1.saveMediaAttachmentsLocally)
        assertEquals(7, savedInSession1.localHistoryRetentionDays)
        assertTrue(savedInSession1.thinkingModeEnabled)
        assertTrue(savedInSession1.webSearchEnabled)

        session1Job.cancelAndJoin()

        // Session 2: new DataStore + Repository instance reading the same persisted file
        val session2Job = SupervisorJob()
        val session2Scope = CoroutineScope(Dispatchers.IO + session2Job)
        val repo2 = LocalPreferencesRepository(
            dataStore = PreferenceDataStoreFactory.create(
                scope = session2Scope,
                produceFile = { prefsFile }
            ),
            filesDir = tempFolder.root
        )

        val restoredInSession2 = repo2.appSettingsFlow.first()
        assertEquals(ThemeMode.LIGHT, restoredInSession2.themeMode)
        assertFalse(restoredInSession2.dynamicColorEnabled)
        assertEquals("ur", restoredInSession2.language)
        assertFalse(restoredInSession2.notificationsEnabled)
        assertFalse(restoredInSession2.autoScrollEnabled)
        assertFalse(restoredInSession2.handsFreeVoiceSend)
        assertTrue(restoredInSession2.voicePreferAudioRecording)
        assertEquals(AssistantId.CODDER, restoredInSession2.selectedAssistant)
        assertFalse(restoredInSession2.saveChatHistoryLocally)
        assertFalse(restoredInSession2.saveMediaAttachmentsLocally)
        assertEquals(7, restoredInSession2.localHistoryRetentionDays)
        assertTrue(restoredInSession2.thinkingModeEnabled)
        assertTrue(restoredInSession2.webSearchEnabled)

        // Switch to SYSTEM theme and verify persistence + reset
        repo2.setThemeMode(ThemeMode.SYSTEM)
        assertEquals(ThemeMode.SYSTEM, repo2.themeModeFlow.first())

        repo2.resetSettingsToDefaults()
        val afterReset = repo2.appSettingsFlow.first()
        assertEquals(ThemeMode.DARK, afterReset.themeMode)
        assertTrue(afterReset.dynamicColorEnabled)
        assertEquals("en", afterReset.language)
        assertTrue(afterReset.notificationsEnabled)
        assertTrue(afterReset.autoScrollEnabled)
        assertTrue(afterReset.handsFreeVoiceSend)
        assertFalse(afterReset.voicePreferAudioRecording)
        assertEquals(AssistantId.FRIDAY, afterReset.selectedAssistant)
        assertTrue(afterReset.saveChatHistoryLocally)
        assertTrue(afterReset.saveMediaAttachmentsLocally)
        assertEquals(0, afterReset.localHistoryRetentionDays)
        assertFalse(afterReset.thinkingModeEnabled)
        assertFalse(afterReset.webSearchEnabled)

        session2Job.cancelAndJoin()
    }

    @Test
    fun localMediaCache_computesSizeAndClearsFiles() = runBlocking {
        val prefsFile = File(tempFolder.root, "mmc_bolt_media.preferences_pb")
        val job = SupervisorJob()
        val repo = LocalPreferencesRepository(
            dataStore = PreferenceDataStoreFactory.create(
                scope = CoroutineScope(Dispatchers.IO + job),
                produceFile = { prefsFile }
            ),
            filesDir = tempFolder.root
        )

        val attDir = File(tempFolder.root, "chat_attachments").apply { mkdirs() }
        File(attDir, "sample.jpg").writeBytes(ByteArray(2048) { 1 })
        val galleryDir = File(tempFolder.root, "bigapple_gallery").apply { mkdirs() }
        File(galleryDir, "art.png").writeBytes(ByteArray(4096) { 2 })

        assertEquals(6144L, repo.computeLocalMediaCacheBytes())

        repo.clearAllLocalMediaCache()

        assertEquals(0L, repo.computeLocalMediaCacheBytes())
        assertTrue(repo.galleryFlow.first().isEmpty())
        job.cancelAndJoin()
    }

    @Test
    fun boltPointsLedger_accumulatesDailyAndPersistsAcrossSessions() = runBlocking {
        val prefsFile = File(tempFolder.root, "mmc_bolt_bp.preferences_pb")

        val session1Job = SupervisorJob()
        val repo1 = LocalPreferencesRepository(
            dataStore = PreferenceDataStoreFactory.create(
                scope = CoroutineScope(Dispatchers.IO + session1Job),
                produceFile = { prefsFile }
            ),
            filesDir = tempFolder.root
        )

        repo1.creditBoltPointsForActiveMinute("2026-11-27", pointsPerMinute = 8)
        repo1.creditBoltPointsForActiveMinute("2026-11-28", pointsPerMinute = 8)
        repo1.creditBoltPointsForActiveMinute("2026-11-28", pointsPerMinute = 8)

        val ledger1 = repo1.boltPointsLedgerFlow.first()
        assertEquals(24, ledger1.totalPoints)
        assertEquals(3, ledger1.totalActiveMinutes)
        assertEquals(8, ledger1.dailyPoints["2026-11-27"])
        assertEquals(16, ledger1.dailyPoints["2026-11-28"])
        assertEquals(2, ledger1.dailyActiveMinutes["2026-11-28"])

        session1Job.cancelAndJoin()

        val session2Job = SupervisorJob()
        val repo2 = LocalPreferencesRepository(
            dataStore = PreferenceDataStoreFactory.create(
                scope = CoroutineScope(Dispatchers.IO + session2Job),
                produceFile = { prefsFile }
            ),
            filesDir = tempFolder.root
        )

        val restored = repo2.boltPointsLedgerFlow.first()
        assertEquals(24, restored.totalPoints)
        assertEquals(3, restored.totalActiveMinutes)
        assertEquals(16, restored.dailyPoints["2026-11-28"])

        repo2.updateBestStreakIfHigher(5)
        repo2.updateBestStreakIfHigher(2)
        assertEquals(5, repo2.bestStreakDaysFlow.first())

        session2Job.cancelAndJoin()
    }

    @Test
    fun customFolders_createRenameDeleteAndMergeAcrossSessions() = runBlocking {
        val prefsFile = File(tempFolder.root, "mmc_bolt_folders.preferences_pb")

        val session1Job = SupervisorJob()
        val repo1 = LocalPreferencesRepository(
            dataStore = PreferenceDataStoreFactory.create(
                scope = CoroutineScope(Dispatchers.IO + session1Job),
                produceFile = { prefsFile }
            ),
            filesDir = tempFolder.root
        )

        repo1.addCustomFolder("Research Notes")
        repo1.addCustomFolder("research notes") // duplicate ignored
        repo1.addCustomFolder("General Ideas") // built-in ignored cleanly
        repo1.addCustomFolder("Exam Prep")

        assertEquals(listOf("Research Notes", "Exam Prep"), repo1.customFoldersFlow.first())
        session1Job.cancelAndJoin()

        val session2Job = SupervisorJob()
        val repo2 = LocalPreferencesRepository(
            dataStore = PreferenceDataStoreFactory.create(
                scope = CoroutineScope(Dispatchers.IO + session2Job),
                produceFile = { prefsFile }
            ),
            filesDir = tempFolder.root
        )

        repo2.renameCustomFolder("Exam Prep", "Finals Prep")
        repo2.removeCustomFolder("Research Notes")

        val customAfter = repo2.customFoldersFlow.first()
        assertEquals(listOf("Finals Prep"), customAfter)

        val merged = ChatFolderDefaults.mergeOrderedFolders(
            customFolders = customAfter,
            conversationFolders = listOf("Coding", "Archive")
        )
        assertEquals(
            listOf("General", "Coding", "Homework", "General Ideas", "Images", "Finals Prep", "Archive"),
            merged
        )

        session2Job.cancelAndJoin()
    }

    @Test
    fun boltExchangeWallet_redeemsPacksPassesVouchersAndPersistsAcrossRestarts() = runBlocking {
        val prefsFile = File(tempFolder.root, "mmc_bolt_exchange.preferences_pb")

        val session1Job = SupervisorJob()
        val repo1 = LocalPreferencesRepository(
            dataStore = PreferenceDataStoreFactory.create(
                scope = CoroutineScope(Dispatchers.IO + session1Job),
                produceFile = { prefsFile }
            ),
            filesDir = tempFolder.root
        )

        // Attempt redemption with 0 BP fails cleanly
        val failResult = repo1.redeemBoltReward(
            reward = com.example.domain.model.BoltExchangeRewardId.QUESTION_PACK_50,
            nowMs = 1_000_000L
        )
        assertTrue(failResult.isFailure)
        assertEquals(0, repo1.boltPointsLedgerFlow.first().totalPoints)

        // Earn 500 BP (e.g. 50 minutes x 10 BP/min)
        repeat(50) {
            repo1.creditBoltPointsForActiveMinute("2026-12-01", pointsPerMinute = 10)
        }
        assertEquals(500, repo1.boltPointsLedgerFlow.first().totalPoints)

        // Redeem +50 Qs (50 BP), CODDER 24h (120 BP) x2 stacked, PRO Voucher Rs.250 (180 BP)
        assertTrue(repo1.redeemBoltReward(com.example.domain.model.BoltExchangeRewardId.QUESTION_PACK_50, nowMs = 1_000_000L).isSuccess)
        assertTrue(repo1.redeemBoltReward(com.example.domain.model.BoltExchangeRewardId.CODDER_PASS_24H, nowMs = 1_000_000L).isSuccess)
        assertTrue(repo1.redeemBoltReward(com.example.domain.model.BoltExchangeRewardId.CODDER_PASS_24H, nowMs = 1_000_000L).isSuccess)
        assertTrue(repo1.redeemBoltReward(com.example.domain.model.BoltExchangeRewardId.PRO_VOUCHER_250, nowMs = 1_000_000L).isSuccess)

        // Remaining BP: 500 - 50 - 120 - 120 - 180 = 30
        assertEquals(30, repo1.boltPointsLedgerFlow.first().totalPoints)

        val wallet1 = repo1.boltExchangeWalletFlow.first()
        assertEquals(50, wallet1.bonusQuestionsRemaining)
        assertEquals(1_000_000L + 2L * 86_400_000L, wallet1.codderPassExpiresAtMs)
        assertEquals(1, wallet1.activeVouchers().size)
        assertEquals(4, wallet1.redemptionHistory.size)

        // Consume and refund bonus question
        assertTrue(repo1.consumeBonusQuestion())
        assertEquals(49, repo1.boltExchangeWalletFlow.first().bonusQuestionsRemaining)
        repo1.refundBonusQuestion()
        assertEquals(50, repo1.boltExchangeWalletFlow.first().bonusQuestionsRemaining)

        // Mark voucher as used
        val voucherId = wallet1.activeVouchers().first().id
        val usedVoucher = repo1.markVoucherUsed(voucherId)
        assertTrue(usedVoucher?.used == true)
        assertEquals(0, repo1.boltExchangeWalletFlow.first().activeVouchers().size)

        session1Job.cancelAndJoin()

        // Restart and verify persisted wallet + points balance
        val session2Job = SupervisorJob()
        val repo2 = LocalPreferencesRepository(
            dataStore = PreferenceDataStoreFactory.create(
                scope = CoroutineScope(Dispatchers.IO + session2Job),
                produceFile = { prefsFile }
            ),
            filesDir = tempFolder.root
        )

        assertEquals(30, repo2.boltPointsLedgerFlow.first().totalPoints)
        val restoredWallet = repo2.boltExchangeWalletFlow.first()
        assertEquals(50, restoredWallet.bonusQuestionsRemaining)
        assertEquals(1_000_000L + 2L * 86_400_000L, restoredWallet.codderPassExpiresAtMs)
        assertEquals(1, restoredWallet.vouchers.size)
        assertTrue(restoredWallet.vouchers.first().used)
        assertEquals(4, restoredWallet.redemptionHistory.size)

        session2Job.cancelAndJoin()
    }
}
