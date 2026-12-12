package com.example

import android.speech.SpeechRecognizer
import com.example.data.ai.AiService
import com.example.domain.model.AssistantId
import com.example.domain.model.PromptLibraryCategory
import com.example.domain.model.ThemeMode
import com.example.ui.components.AudioDictationRecorder
import com.example.ui.components.VoiceCommand
import com.example.ui.components.VoiceCommandParser
import com.example.ui.components.VoiceInputEngine
import com.example.ui.components.VoiceInputManager
import com.example.ui.components.VoiceRecognizedOutcome
import com.example.ui.components.VoiceSessionHapticTracker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class VoiceInputManagerTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `mergeTranscript handles empty and existing composer text`() {
        assertEquals("Explain black holes", VoiceInputManager.mergeTranscript("", "  Explain black holes "))
        assertEquals(
            "Summarize this: quantum tunneling",
            VoiceInputManager.mergeTranscript("Summarize this: ", "quantum tunneling")
        )
        assertEquals("Keep existing", VoiceInputManager.mergeTranscript("Keep existing", "   "))
    }

    @Test
    fun `resolveSpeechLocaleTag maps app languages`() {
        assertEquals("en-US", VoiceInputManager.resolveSpeechLocaleTag("en"))
        assertEquals("ur-PK", VoiceInputManager.resolveSpeechLocaleTag("ur"))
    }

    @Test
    fun `mapSpeechError returns user friendly messages and ignores client cancel`() {
        assertTrue(VoiceInputManager.mapSpeechError(SpeechRecognizer.ERROR_NO_MATCH)!!.contains("try speaking"))
        assertTrue(VoiceInputManager.mapSpeechError(SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS)!!.contains("permission"))
        assertNull(VoiceInputManager.mapSpeechError(SpeechRecognizer.ERROR_CLIENT))
    }

    @Test
    fun `shouldDispatchFinalResult ignores cancelled or blank speech results`() {
        assertTrue(VoiceInputManager.shouldDispatchFinalResult(userCancelled = false, spokenText = "Hello Friday"))
        assertFalse(VoiceInputManager.shouldDispatchFinalResult(userCancelled = true, spokenText = "Hello Friday"))
        assertFalse(VoiceInputManager.shouldDispatchFinalResult(userCancelled = false, spokenText = "   "))
    }

    @Test
    fun `resolveVoiceEngine selects system speech, Gemini audio fallback, intent activity, or unavailable`() {
        assertEquals(
            VoiceInputEngine.SYSTEM_SPEECH,
            VoiceInputManager.resolveVoiceEngine(
                isSpeechRecognizerAvailable = true,
                isIntentActivityAvailable = true,
                hasAudioTranscriptionFallback = true
            )
        )
        assertEquals(
            VoiceInputEngine.GEMINI_AUDIO_FALLBACK,
            VoiceInputManager.resolveVoiceEngine(
                isSpeechRecognizerAvailable = false,
                isIntentActivityAvailable = true,
                hasAudioTranscriptionFallback = true
            )
        )
        assertEquals(
            VoiceInputEngine.INTENT_ACTIVITY,
            VoiceInputManager.resolveVoiceEngine(
                isSpeechRecognizerAvailable = false,
                isIntentActivityAvailable = true,
                hasAudioTranscriptionFallback = false
            )
        )
        assertEquals(
            VoiceInputEngine.UNAVAILABLE,
            VoiceInputManager.resolveVoiceEngine(
                isSpeechRecognizerAvailable = false,
                isIntentActivityAvailable = false,
                hasAudioTranscriptionFallback = false
            )
        )
        assertEquals(
            VoiceInputEngine.GEMINI_AUDIO_FALLBACK,
            VoiceInputManager.resolveVoiceEngine(
                isSpeechRecognizerAvailable = true,
                isIntentActivityAvailable = true,
                hasAudioTranscriptionFallback = true,
                preferAudioRecording = true
            )
        )
        assertEquals(
            VoiceInputEngine.SYSTEM_SPEECH,
            VoiceInputManager.resolveVoiceEngine(
                isSpeechRecognizerAvailable = true,
                isIntentActivityAvailable = true,
                hasAudioTranscriptionFallback = false,
                preferAudioRecording = true
            )
        )
    }

    @Test
    fun `isRecoverableToAudioFallback distinguishes service failures from silence or permissions`() {
        assertTrue(VoiceInputManager.isRecoverableToAudioFallback(SpeechRecognizer.ERROR_SERVER))
        assertTrue(VoiceInputManager.isRecoverableToAudioFallback(SpeechRecognizer.ERROR_CLIENT))
        assertTrue(VoiceInputManager.isRecoverableToAudioFallback(SpeechRecognizer.ERROR_NETWORK_TIMEOUT))
        assertFalse(VoiceInputManager.isRecoverableToAudioFallback(SpeechRecognizer.ERROR_NO_MATCH))
        assertFalse(VoiceInputManager.isRecoverableToAudioFallback(SpeechRecognizer.ERROR_SPEECH_TIMEOUT))
        assertFalse(VoiceInputManager.isRecoverableToAudioFallback(SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS))
    }

    @Test
    fun `normalizeAudioAmplitude and formatting helpers clamp ranges cleanly`() {
        assertEquals(0f, AudioDictationRecorder.normalizeAudioAmplitude(0), 0.001f)
        assertEquals(0f, AudioDictationRecorder.normalizeAudioAmplitude(80), 0.001f)
        val midLevel = AudioDictationRecorder.normalizeAudioAmplitude(4_500)
        assertTrue(midLevel in 0.4f..0.6f)
        assertEquals(1f, AudioDictationRecorder.normalizeAudioAmplitude(32_767), 0.001f)

        assertEquals("0:00", VoiceInputManager.formatElapsedDuration(-5))
        assertEquals("0:09", VoiceInputManager.formatElapsedDuration(9))
        assertEquals("1:05", VoiceInputManager.formatElapsedDuration(65))
        assertEquals("UR", VoiceInputManager.languageBadgeLabel("ur"))
        assertEquals("EN", VoiceInputManager.languageBadgeLabel("en"))
    }

    @Test
    fun `cleanTranscriptResponse strips quotes markdown wrappers and silence markers`() {
        assertEquals(
            "Write a binary search function in Kotlin.",
            AiService.cleanTranscriptResponse("  \"Write a binary search function in Kotlin.\"  ")
        )
        assertEquals(
            "Explain photosynthesis step by step",
            AiService.cleanTranscriptResponse("```Explain photosynthesis\nstep by step```")
        )
        assertEquals("", AiService.cleanTranscriptResponse("[silence]"))
        assertEquals("", AiService.cleanTranscriptResponse("  (no speech) "))
    }

    @Test
    fun `voice command parser recognizes chat navigation and control commands`() {
        assertEquals(VoiceCommand.NewChat, VoiceCommandParser.parse("New chat!"))
        assertEquals(VoiceCommand.NewChat, VoiceCommandParser.parse("Hey Bolt start new chat."))
        assertEquals(VoiceCommand.OpenSettings, VoiceCommandParser.parse("open settings"))
        assertEquals(VoiceCommand.OpenUsageDashboard, VoiceCommandParser.parse("Show usage"))
        assertEquals(VoiceCommand.OpenSidebar, VoiceCommandParser.parse("Open history"))
        assertEquals(VoiceCommand.OpenImageStudio, VoiceCommandParser.parse("Open Big Apple"))
        assertEquals(VoiceCommand.SetTheme(ThemeMode.DARK), VoiceCommandParser.parse("Enable dark mode"))
        assertEquals(VoiceCommand.SetTheme(ThemeMode.LIGHT), VoiceCommandParser.parse("Switch to light mode"))
        assertEquals(VoiceCommand.SwitchAssistant(AssistantId.CODDER), VoiceCommandParser.parse("Switch to coder"))
        assertEquals(VoiceCommand.SwitchAssistant(AssistantId.FRIDAY), VoiceCommandParser.parse("Use Friday"))
        assertEquals(VoiceCommand.SwitchAssistant(AssistantId.MMC_BOLT), VoiceCommandParser.parse("Switch to MMC Bolt"))
    }

    @Test
    fun `voice command parser preserves dictation prompts and guards existing drafts`() {
        assertNull(VoiceCommandParser.parse("Write a Kotlin coroutine example"))
        assertNull(VoiceCommandParser.parse("Explain dark mode contrast ratios in Material 3"))
        assertNull(VoiceCommandParser.parse("How do I open settings in Android 15?"))

        // When draft already has text, only draft-level commands match; navigation phrases stay dictation
        assertEquals(VoiceCommand.ClearInput, VoiceCommandParser.parse("Clear input", "existing draft"))
        assertEquals(VoiceCommand.SendExisting, VoiceCommandParser.parse("Send message", "existing draft"))
        assertNull(VoiceCommandParser.parse("New chat", "existing draft"))
        assertNull(VoiceCommandParser.parse("open settings", "existing draft"))
    }

    @Test
    fun `voice session haptic tracker fires once on start and once on stop per session`() {
        val tracker = VoiceSessionHapticTracker()

        // Stop before session start should not fire haptic
        assertFalse(tracker.markStopped())

        // Start fires once; redundant onReadyForSpeech does not re-fire
        assertTrue(tracker.markStarted())
        assertFalse(tracker.markStarted())

        // Stop fires once; redundant end/results callbacks do not double-fire
        assertTrue(tracker.markStopped())
        assertFalse(tracker.markStopped())

        // Resetting for next listening session allows clean start and stop haptics again
        tracker.reset()
        assertTrue(tracker.markStarted())
        assertTrue(tracker.markStopped())
    }

    @Test
    fun `resolveRecognizedSpeech routes commands and merges spoken prompts consistently`() {
        assertEquals(VoiceRecognizedOutcome.Empty, VoiceInputManager.resolveRecognizedSpeech("draft", "   "))

        val commandOutcome = VoiceInputManager.resolveRecognizedSpeech("", "Switch to Codder")
        assertEquals(
            VoiceRecognizedOutcome.Command(
                command = VoiceCommand.SwitchAssistant(AssistantId.CODDER),
                restoredText = ""
            ),
            commandOutcome
        )

        val clearOutcome = VoiceInputManager.resolveRecognizedSpeech("old prompt", "Clear input")
        assertEquals(
            VoiceRecognizedOutcome.Command(
                command = VoiceCommand.ClearInput,
                restoredText = ""
            ),
            clearOutcome
        )

        val transcriptOutcome = VoiceInputManager.resolveRecognizedSpeech(
            baseText = "Explain",
            spokenText = "dependency injection in Android"
        )
        assertEquals(
            VoiceRecognizedOutcome.Transcript("Explain dependency injection in Android"),
            transcriptOutcome
        )
    }

    @Test
    fun `voice command parser handles homework routing, preset library, read aloud, and live voice`() {
        assertEquals(
            VoiceCommand.OpenPresetLibrary(PromptLibraryCategory.HOMEWORK),
            VoiceCommandParser.parse("Homework help!")
        )
        assertEquals(
            VoiceCommand.OpenPresetLibrary(PromptLibraryCategory.CODING),
            VoiceCommandParser.parse("coding templates")
        )
        assertEquals(
            VoiceCommand.OpenPresetLibrary(PromptLibraryCategory.ALL),
            VoiceCommandParser.parse("open templates")
        )
        assertEquals(VoiceCommand.ToggleReadAloud(true), VoiceCommandParser.parse("Read aloud on"))
        assertEquals(VoiceCommand.ToggleReadAloud(false), VoiceCommandParser.parse("Mute replies"))
        assertEquals(VoiceCommand.StartLiveVoice, VoiceCommandParser.parse("Start live voice"))

        assertEquals(
            VoiceCommand.AskAssistantQuery(AssistantId.FRIDAY, "solve x^2 + 5x + 6 = 0"),
            VoiceCommandParser.parse("Ask Friday: solve x^2 + 5x + 6 = 0")
        )
        assertEquals(
            VoiceCommand.AskAssistantQuery(AssistantId.FRIDAY, "what is cellular respiration?"),
            VoiceCommandParser.parse("Hey Bolt homework help what is cellular respiration?")
        )
        assertEquals(
            VoiceCommand.AskAssistantQuery(AssistantId.CODDER, "write a merge sort in Kotlin"),
            VoiceCommandParser.parse("Ask Codder write a merge sort in Kotlin")
        )

        // When draft already exists, ask prefixes do not hijack dictation
        assertNull(VoiceCommandParser.parse("Ask Friday solve 2 + 2", baseTextBeforeDictation = "Question 1:"))
    }

    @Test
    fun `isTransientAiFailure distinguishes network errors from auth or validation errors`() {
        assertTrue(AiService.isTransientAiFailure(IllegalStateException("Socket timeout")))
        assertTrue(AiService.isTransientAiFailure(IllegalStateException("HTTP 503 service unavailable")))
        assertFalse(AiService.isTransientAiFailure(IllegalStateException("HTTP 403 App Check token invalid")))
        assertFalse(AiService.isTransientAiFailure(IllegalStateException("HTTP 400 invalid argument")))
        assertFalse(AiService.isTransientAiFailure(IllegalStateException("Permission denied")))
    }

    @Test
    fun `pruneStaleCacheFiles deletes old stt clips and retains fresh or unrelated files`() {
        val dir = tempFolder.root
        val nowMs = 10_000_000L

        val staleAudio = File(dir, "stt_dictation_old.m4a").apply {
            writeBytes(byteArrayOf(1, 2, 3))
            setLastModified(nowMs - 4_000_000L)
        }
        val freshAudio = File(dir, "stt_dictation_fresh.m4a").apply {
            writeBytes(byteArrayOf(4, 5, 6))
            setLastModified(nowMs - 60_000L)
        }
        val unrelatedOld = File(dir, "other_file.txt").apply {
            writeText("keep")
            setLastModified(nowMs - 5_000_000L)
        }

        AudioDictationRecorder.pruneStaleCacheFiles(dir, nowMs = nowMs)

        assertFalse(staleAudio.exists())
        assertTrue(freshAudio.exists())
        assertTrue(unrelatedOld.exists())
    }
}
