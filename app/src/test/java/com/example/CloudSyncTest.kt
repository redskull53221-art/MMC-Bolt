package com.example

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.example.data.local.LocalPreferencesRepository
import com.example.domain.model.CloudSyncUtils
import com.example.domain.model.Conversation
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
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

class CloudSyncTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun sanitizeFirestoreId_matchesFirestoreRuleRegexAndLength() {
        val firestoreIdRegex = Regex("^[a-zA-Z0-9_\\-]+$")

        val valid = CloudSyncUtils.sanitizeFirestoreId("guest_abc-123_XYZ", "conv")
        assertEquals("guest_abc-123_XYZ", valid)
        assertTrue(firestoreIdRegex.matches(valid))

        val sanitized = CloudSyncUtils.sanitizeFirestoreId("conv/with:spaces & symbols!", "conv")
        assertTrue(firestoreIdRegex.matches(sanitized))
        assertTrue(sanitized.length in 1..128)

        val blankFallback = CloudSyncUtils.sanitizeFirestoreId("   ", "msg")
        assertEquals("msg_0", blankFallback)
        assertTrue(firestoreIdRegex.matches(blankFallback))

        val tooLong = CloudSyncUtils.sanitizeFirestoreId("a".repeat(200), "conv")
        assertEquals(128, tooLong.length)
        assertTrue(firestoreIdRegex.matches(tooLong))
    }

    @Test
    fun formatLastSyncLabel_formatsRelativeDurations() {
        val now = 1_700_000_000_000L
        assertEquals("Never synced", CloudSyncUtils.formatLastSyncLabel(0L, now))
        assertEquals("Just now", CloudSyncUtils.formatLastSyncLabel(now - 15_000L, now))
        assertEquals("5m ago", CloudSyncUtils.formatLastSyncLabel(now - 5 * 60_000L, now))
        assertEquals("3h ago", CloudSyncUtils.formatLastSyncLabel(now - 3 * 3_600_000L, now))
        assertEquals("2d ago", CloudSyncUtils.formatLastSyncLabel(now - 2 * 86_400_000L, now))
    }

    @Test
    fun computeConversationSyncDiff_separatesUploadsFromRemoteDeletions() {
        val guestLocal = Conversation(id = "guest_local_1", title = "Migrated Guest Chat")
        val offlineCreated = Conversation(id = "conv_offline_2", title = "Created Offline")
        val syncedAndPresent = Conversation(id = "conv_synced_3", title = "Synced Chat")
        val deletedOnOtherDevice = Conversation(id = "conv_deleted_4", title = "Deleted Elsewhere")
        val remoteOnlyNewDevice = Conversation(id = "conv_remote_5", title = "From Web/Tablet")

        val localConvs = listOf(guestLocal, offlineCreated, syncedAndPresent, deletedOnOtherDevice)
        val cloudConvs = listOf(syncedAndPresent, remoteOnlyNewDevice)
        val previouslySyncedIds = setOf("conv_synced_3", "conv_deleted_4")

        val diff = CloudSyncUtils.computeConversationSyncDiff(
            localConversations = localConvs,
            cloudConversations = cloudConvs,
            previouslySyncedIds = previouslySyncedIds
        )

        assertEquals(
            listOf("guest_local_1", "conv_offline_2"),
            diff.localConversationsToUpload.map { it.id }
        )
        assertEquals(
            listOf("conv_deleted_4"),
            diff.removedFromCloudIdsToPrune
        )
    }

    @Test
    fun cloudSyncPreferences_persistToggleTimestampAndKnownIdsPerUser() = runBlocking {
        val prefsFile = File(tempFolder.root, "cloud_sync_prefs.preferences_pb")

        val job1 = SupervisorJob()
        val repo1 = LocalPreferencesRepository(
            dataStore = PreferenceDataStoreFactory.create(
                scope = CoroutineScope(Dispatchers.IO + job1),
                produceFile = { prefsFile }
            ),
            filesDir = tempFolder.root
        )

        assertTrue(repo1.cloudSyncEnabledFlow.first())
        assertEquals(0L, repo1.lastCloudSyncMsFlow.first())
        assertTrue(repo1.getKnownCloudConvIds("uid_alpha").isEmpty())

        repo1.setCloudSyncEnabled(false)
        repo1.setLastCloudSyncMs(1_764_500_000_000L)
        repo1.saveKnownCloudConvIds("uid_alpha", setOf("conv_1", "conv_2"))
        repo1.addKnownCloudConvId("uid_alpha", "conv_3")
        repo1.saveKnownCloudConvIds("uid_beta", setOf("conv_other"))

        assertFalse(repo1.cloudSyncEnabledFlow.first())
        assertEquals(1_764_500_000_000L, repo1.lastCloudSyncMsFlow.first())
        assertEquals(setOf("conv_1", "conv_2", "conv_3"), repo1.getKnownCloudConvIds("uid_alpha"))
        assertEquals(setOf("conv_other"), repo1.getKnownCloudConvIds("uid_beta"))

        job1.cancelAndJoin()

        val job2 = SupervisorJob()
        val repo2 = LocalPreferencesRepository(
            dataStore = PreferenceDataStoreFactory.create(
                scope = CoroutineScope(Dispatchers.IO + job2),
                produceFile = { prefsFile }
            ),
            filesDir = tempFolder.root
        )

        assertFalse(repo2.cloudSyncEnabledFlow.first())
        assertEquals(1_764_500_000_000L, repo2.lastCloudSyncMsFlow.first())
        assertEquals(setOf("conv_1", "conv_2", "conv_3"), repo2.getKnownCloudConvIds("uid_alpha"))

        repo2.resetSettingsToDefaults()
        assertTrue(repo2.cloudSyncEnabledFlow.first())

        job2.cancelAndJoin()
    }
}
