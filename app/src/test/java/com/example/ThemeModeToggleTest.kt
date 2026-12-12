package com.example

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.example.data.local.LocalPreferencesRepository
import com.example.domain.model.ThemeMode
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

class ThemeModeToggleTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun resolveIsDark_handlesExplicitAndSystemModes() {
        assertTrue(ThemeMode.resolveIsDark(ThemeMode.DARK, isSystemDark = false))
        assertTrue(ThemeMode.resolveIsDark(ThemeMode.DARK, isSystemDark = true))

        assertFalse(ThemeMode.resolveIsDark(ThemeMode.LIGHT, isSystemDark = false))
        assertFalse(ThemeMode.resolveIsDark(ThemeMode.LIGHT, isSystemDark = true))

        assertFalse(ThemeMode.resolveIsDark(ThemeMode.SYSTEM, isSystemDark = false))
        assertTrue(ThemeMode.resolveIsDark(ThemeMode.SYSTEM, isSystemDark = true))
    }

    @Test
    fun toggledFrom_flipsDarkToLightAndLightToDark() {
        assertEquals(ThemeMode.LIGHT, ThemeMode.toggledFrom(currentlyDark = true))
        assertEquals(ThemeMode.DARK, ThemeMode.toggledFrom(currentlyDark = false))
    }

    @Test
    fun themePreference_togglesAndPersistsInDataStoreAcrossRestarts() = runBlocking {
        val prefsFile = File(tempFolder.root, "theme_toggle_test.preferences_pb")

        val job1 = SupervisorJob()
        val repo1 = LocalPreferencesRepository(
            dataStore = PreferenceDataStoreFactory.create(
                scope = CoroutineScope(Dispatchers.IO + job1),
                produceFile = { prefsFile }
            ),
            filesDir = tempFolder.root
        )

        // Default starts in dark mode
        assertEquals(ThemeMode.DARK, repo1.themeModeFlow.first())

        // Toggle dark -> light and verify DataStore emission
        val firstToggle = ThemeMode.toggledFrom(currentlyDark = true)
        repo1.setThemeMode(firstToggle)
        assertEquals(ThemeMode.LIGHT, repo1.themeModeFlow.first())
        assertEquals(ThemeMode.LIGHT, repo1.appSettingsFlow.first().themeMode)

        job1.cancelAndJoin()

        // Reopen DataStore in a new repository instance and confirm Light Mode persisted
        val job2 = SupervisorJob()
        val repo2 = LocalPreferencesRepository(
            dataStore = PreferenceDataStoreFactory.create(
                scope = CoroutineScope(Dispatchers.IO + job2),
                produceFile = { prefsFile }
            ),
            filesDir = tempFolder.root
        )

        assertEquals(ThemeMode.LIGHT, repo2.themeModeFlow.first())

        // Toggle light -> dark and verify persistence again
        val secondToggle = ThemeMode.toggledFrom(currentlyDark = false)
        repo2.setThemeMode(secondToggle)
        assertEquals(ThemeMode.DARK, repo2.themeModeFlow.first())

        job2.cancelAndJoin()
    }
}
