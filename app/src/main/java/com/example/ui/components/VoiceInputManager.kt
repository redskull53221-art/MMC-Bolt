package com.example.ui.components

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Locale

sealed interface VoiceRecognizedOutcome {
    data class Command(val command: VoiceCommand, val restoredText: String) : VoiceRecognizedOutcome
    data class Transcript(val mergedText: String) : VoiceRecognizedOutcome
    data object Empty : VoiceRecognizedOutcome
}

enum class VoiceInputEngine {
    SYSTEM_SPEECH,
    GEMINI_AUDIO_FALLBACK,
    INTENT_ACTIVITY,
    UNAVAILABLE
}

enum class VoiceCaptureState {
    IDLE,
    LISTENING_SYSTEM,
    RECORDING_AUDIO,
    TRANSCRIBING_AUDIO
}

class VoiceSessionHapticTracker {
    private var started = false
    private var stopped = false

    fun reset() {
        started = false
        stopped = false
    }

    fun markStarted(): Boolean {
        if (started) return false
        started = true
        stopped = false
        return true
    }

    fun markStopped(): Boolean {
        if (!started || stopped) return false
        stopped = true
        return true
    }
}

class VoiceInputManager(
    private val context: Context,
    private val scope: CoroutineScope,
    private val onTranscriptUpdate: (String) -> Unit,
    private val onErrorMessage: (String) -> Unit,
    private val onFinalTranscript: (String) -> Unit = {},
    private val onCommandDetected: (VoiceCommand) -> Unit = {},
    private val onTranscribeAudio: (suspend (ByteArray, String, String) -> Result<String>)? = null,
    private val onListeningStarted: () -> Unit = {},
    private val onListeningStopped: () -> Unit = {}
) {
    var captureState by mutableStateOf(VoiceCaptureState.IDLE)
        private set

    val isListening: Boolean
        get() = captureState == VoiceCaptureState.LISTENING_SYSTEM ||
            captureState == VoiceCaptureState.RECORDING_AUDIO

    val isTranscribing: Boolean
        get() = captureState == VoiceCaptureState.TRANSCRIBING_AUDIO

    val isBusy: Boolean
        get() = captureState != VoiceCaptureState.IDLE

    var rmsLevel by mutableFloatStateOf(0f)
        private set

    var elapsedSeconds by mutableIntStateOf(0)
        private set

    val isSpeechRecognitionSupported: Boolean
        get() = SpeechRecognizer.isRecognitionAvailable(context)

    fun isIntentSpeechActivityAvailable(preferredLanguage: String = "en"): Boolean =
        createRecognizeSpeechIntent(
            preferredLanguage = preferredLanguage,
            callingPackage = context.packageName
        ).resolveActivity(context.packageManager) != null

    fun resolveAvailableEngine(
        preferredLanguage: String = "en",
        preferAudioRecording: Boolean = false
    ): VoiceInputEngine =
        resolveVoiceEngine(
            isSpeechRecognizerAvailable = isSpeechRecognitionSupported,
            isIntentActivityAvailable = isIntentSpeechActivityAvailable(preferredLanguage),
            hasAudioTranscriptionFallback = onTranscribeAudio != null,
            preferAudioRecording = preferAudioRecording
        )

    private var speechRecognizer: SpeechRecognizer? = null
    private var audioRecorder: AudioDictationRecorder? = null
    private var timerJob: Job? = null
    private var transcriptionJob: Job? = null
    private var baseTextBeforeDictation: String = ""
    private var activeLanguage: String = "en"
    private var userCancelled = false
    private var receivedPartialSpeech = false
    private var usedAudioFallbackInSession = false
    private val hapticTracker = VoiceSessionHapticTracker()

    fun startListening(
        currentComposerText: String,
        preferredLanguage: String,
        preferAudioRecording: Boolean = false
    ) {
        if (isBusy) return

        baseTextBeforeDictation = currentComposerText
        activeLanguage = preferredLanguage
        userCancelled = false
        receivedPartialSpeech = false
        usedAudioFallbackInSession = false
        rmsLevel = 0f
        elapsedSeconds = 0
        hapticTracker.reset()

        when (resolveAvailableEngine(preferredLanguage, preferAudioRecording)) {
            VoiceInputEngine.SYSTEM_SPEECH -> startSystemSpeechRecognizer(preferredLanguage)
            VoiceInputEngine.GEMINI_AUDIO_FALLBACK -> startAudioFallbackRecording()
            VoiceInputEngine.INTENT_ACTIVITY,
            VoiceInputEngine.UNAVAILABLE -> {
                onErrorMessage("Speech recognition is not available on this device.")
            }
        }
    }

    /**
     * Switches an active system speech recognition session to direct microphone audio capture
     * without discarding any pre-existing draft text. Useful for long homework explanations
     * or noisy environments where live STT cuts off prematurely.
     */
    fun switchToAudioRecording() {
        if (onTranscribeAudio == null) {
            onErrorMessage("Microphone audio recording transcription is unavailable.")
            return
        }
        if (captureState == VoiceCaptureState.RECORDING_AUDIO ||
            captureState == VoiceCaptureState.TRANSCRIBING_AUDIO
        ) {
            return
        }
        if (captureState == VoiceCaptureState.LISTENING_SYSTEM) {
            userCancelled = true
            stopTimer()
            captureState = VoiceCaptureState.IDLE
            rmsLevel = 0f
            elapsedSeconds = 0
            runCatching { speechRecognizer?.cancel() }
            onTranscriptUpdate(baseTextBeforeDictation)
            userCancelled = false
            receivedPartialSpeech = false
            hapticTracker.reset()
        }
        startAudioFallbackRecording()
    }

    private fun startSystemSpeechRecognizer(preferredLanguage: String) {
        val recognizer = speechRecognizer ?: runCatching {
            SpeechRecognizer.createSpeechRecognizer(context).also {
                it.setRecognitionListener(listener)
                speechRecognizer = it
            }
        }.getOrNull()

        if (recognizer == null) {
            if (onTranscribeAudio != null && !usedAudioFallbackInSession) {
                startAudioFallbackRecording()
            } else {
                onErrorMessage("Speech recognition service could not initialize.")
            }
            return
        }

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, resolveSpeechLocaleTag(preferredLanguage))
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }

        runCatching {
            captureState = VoiceCaptureState.LISTENING_SYSTEM
            startSystemTimer()
            recognizer.startListening(intent)
        }.onSuccess {
            if (hapticTracker.markStarted()) {
                onListeningStarted()
            }
        }.onFailure { err ->
            stopTimer()
            captureState = VoiceCaptureState.IDLE
            rmsLevel = 0f
            if (onTranscribeAudio != null && !usedAudioFallbackInSession) {
                startAudioFallbackRecording()
            } else {
                hapticTracker.reset()
                onErrorMessage(err.localizedMessage ?: "Unable to start voice recognition.")
            }
        }
    }

    private fun startAudioFallbackRecording() {
        val transcriber = onTranscribeAudio
        if (transcriber == null) {
            captureState = VoiceCaptureState.IDLE
            onErrorMessage("Speech recognition is not available on this device.")
            return
        }

        usedAudioFallbackInSession = true
        stopTimer()
        val recorder = audioRecorder ?: AudioDictationRecorder(
            context = context,
            scope = scope
        ).also { audioRecorder = it }

        val result = recorder.start(
            onRmsLevel = { level ->
                if (captureState == VoiceCaptureState.RECORDING_AUDIO) {
                    rmsLevel = level
                }
            },
            onElapsedSeconds = { sec ->
                if (captureState == VoiceCaptureState.RECORDING_AUDIO) {
                    elapsedSeconds = sec
                }
            },
            onMaxDurationReached = {
                if (captureState == VoiceCaptureState.RECORDING_AUDIO) {
                    stopListening()
                }
            }
        )

        result.onSuccess {
            captureState = VoiceCaptureState.RECORDING_AUDIO
            if (hapticTracker.markStarted()) {
                onListeningStarted()
            }
        }.onFailure { err ->
            captureState = VoiceCaptureState.IDLE
            rmsLevel = 0f
            elapsedSeconds = 0
            hapticTracker.reset()
            onErrorMessage(err.localizedMessage ?: "Unable to access microphone for voice input.")
        }
    }

    fun stopListening() {
        when (captureState) {
            VoiceCaptureState.LISTENING_SYSTEM -> {
                stopTimer()
                captureState = VoiceCaptureState.IDLE
                rmsLevel = 0f
                notifyStoppedOnce()
                runCatching { speechRecognizer?.stopListening() }
            }
            VoiceCaptureState.RECORDING_AUDIO -> {
                finishAudioRecordingAndTranscribe()
            }
            VoiceCaptureState.TRANSCRIBING_AUDIO,
            VoiceCaptureState.IDLE -> Unit
        }
    }

    private fun finishAudioRecordingAndTranscribe() {
        val transcriber = onTranscribeAudio ?: run {
            cancelListening()
            return
        }
        val recorder = audioRecorder ?: run {
            captureState = VoiceCaptureState.IDLE
            return
        }

        captureState = VoiceCaptureState.TRANSCRIBING_AUDIO
        rmsLevel = 0f
        notifyStoppedOnce()

        val languageAtCapture = activeLanguage
        val draftAtStart = baseTextBeforeDictation

        transcriptionJob?.cancel()
        transcriptionJob = scope.launch {
            try {
                val bytesResult = recorder.stopAndReadBytes()
                val audioBytes = bytesResult.getOrElse { err ->
                    if (!userCancelled) {
                        onErrorMessage(err.localizedMessage ?: "No speech captured.")
                    }
                    return@launch
                }

                val sttResult = transcriber(
                    audioBytes,
                    AudioDictationRecorder.AUDIO_MIME_TYPE,
                    languageAtCapture
                )

                sttResult.onSuccess { spoken ->
                    if (shouldDispatchFinalResult(userCancelled, spoken)) {
                        dispatchFinalSpokenText(draftAtStart, spoken)
                    } else if (!userCancelled) {
                        onErrorMessage("Didn't catch any speech. Please try speaking again.")
                    }
                }.onFailure { err ->
                    if (!userCancelled) {
                        onErrorMessage(err.localizedMessage ?: "Speech transcription failed.")
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } finally {
                if (captureState == VoiceCaptureState.TRANSCRIBING_AUDIO) {
                    captureState = VoiceCaptureState.IDLE
                }
                elapsedSeconds = 0
                rmsLevel = 0f
            }
        }
    }

    fun cancelListening() {
        val hadActiveSession = isBusy
        userCancelled = true
        stopTimer()
        transcriptionJob?.cancel()
        transcriptionJob = null
        captureState = VoiceCaptureState.IDLE
        rmsLevel = 0f
        elapsedSeconds = 0
        notifyStoppedOnce()
        runCatching { speechRecognizer?.cancel() }
        runCatching { audioRecorder?.cancel() }
        if (hadActiveSession) {
            onTranscriptUpdate(baseTextBeforeDictation)
        }
    }

    fun destroy() {
        userCancelled = true
        stopTimer()
        transcriptionJob?.cancel()
        transcriptionJob = null
        captureState = VoiceCaptureState.IDLE
        rmsLevel = 0f
        elapsedSeconds = 0
        hapticTracker.reset()
        runCatching { speechRecognizer?.destroy() }
        speechRecognizer = null
        runCatching { audioRecorder?.cancel() }
        audioRecorder = null
    }

    private fun startSystemTimer() {
        timerJob?.cancel()
        val startedMs = System.currentTimeMillis()
        timerJob = scope.launch {
            while (isActive && captureState == VoiceCaptureState.LISTENING_SYSTEM) {
                elapsedSeconds = ((System.currentTimeMillis() - startedMs) / 1000L)
                    .toInt()
                    .coerceAtLeast(0)
                delay(500L)
            }
        }
    }

    private fun stopTimer() {
        timerJob?.cancel()
        timerJob = null
    }

    private fun notifyStoppedOnce() {
        if (hapticTracker.markStopped()) {
            onListeningStopped()
        }
    }

    private fun dispatchFinalSpokenText(baseDraft: String, spoken: String) {
        when (val outcome = resolveRecognizedSpeech(baseDraft, spoken)) {
            is VoiceRecognizedOutcome.Command -> {
                onTranscriptUpdate(outcome.restoredText)
                onCommandDetected(outcome.command)
            }
            is VoiceRecognizedOutcome.Transcript -> {
                onTranscriptUpdate(outcome.mergedText)
                onFinalTranscript(outcome.mergedText)
            }
            VoiceRecognizedOutcome.Empty -> Unit
        }
    }

    private val listener = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) {
            if (!userCancelled) {
                captureState = VoiceCaptureState.LISTENING_SYSTEM
                if (hapticTracker.markStarted()) {
                    onListeningStarted()
                }
            }
        }

        override fun onBeginningOfSpeech() = Unit

        override fun onRmsChanged(rmsdB: Float) {
            if (captureState == VoiceCaptureState.LISTENING_SYSTEM) {
                rmsLevel = normalizeSpeechDb(rmsdB)
            }
        }

        override fun onBufferReceived(buffer: ByteArray?) = Unit

        override fun onEndOfSpeech() {
            rmsLevel = 0f
            notifyStoppedOnce()
        }

        override fun onError(error: Int) {
            val wasUserCancelled = userCancelled
            stopTimer()
            captureState = VoiceCaptureState.IDLE
            rmsLevel = 0f

            if (wasUserCancelled) {
                userCancelled = false
                elapsedSeconds = 0
                notifyStoppedOnce()
                onTranscriptUpdate(baseTextBeforeDictation)
                return
            }

            if (onTranscribeAudio != null &&
                !usedAudioFallbackInSession &&
                !receivedPartialSpeech &&
                isRecoverableToAudioFallback(error)
            ) {
                hapticTracker.reset()
                startAudioFallbackRecording()
                return
            }

            userCancelled = false
            elapsedSeconds = 0
            notifyStoppedOnce()
            val message = mapSpeechError(error)
            if (message != null) {
                onErrorMessage(message)
            }
        }

        override fun onResults(results: Bundle?) {
            val wasCancelled = userCancelled
            userCancelled = false
            stopTimer()
            captureState = VoiceCaptureState.IDLE
            rmsLevel = 0f
            elapsedSeconds = 0
            notifyStoppedOnce()
            val spoken = results
                ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                ?.firstOrNull()
                .orEmpty()
            if (shouldDispatchFinalResult(wasCancelled, spoken)) {
                dispatchFinalSpokenText(baseTextBeforeDictation, spoken)
            }
        }

        override fun onPartialResults(partialResults: Bundle?) {
            if (captureState != VoiceCaptureState.LISTENING_SYSTEM || userCancelled) return
            val partial = partialResults
                ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                ?.firstOrNull()
                .orEmpty()
            if (partial.isNotBlank()) {
                receivedPartialSpeech = true
                onTranscriptUpdate(mergeTranscript(baseTextBeforeDictation, partial))
            }
        }

        override fun onEvent(eventType: Int, params: Bundle?) = Unit
    }

    companion object {
        private const val ERROR_SERVER_DISCONNECTED_CODE = 11
        private const val ERROR_TOO_MANY_REQUESTS_CODE = 14

        fun resolveVoiceEngine(
            isSpeechRecognizerAvailable: Boolean,
            isIntentActivityAvailable: Boolean,
            hasAudioTranscriptionFallback: Boolean,
            preferAudioRecording: Boolean = false
        ): VoiceInputEngine = when {
            preferAudioRecording && hasAudioTranscriptionFallback -> VoiceInputEngine.GEMINI_AUDIO_FALLBACK
            isSpeechRecognizerAvailable -> VoiceInputEngine.SYSTEM_SPEECH
            hasAudioTranscriptionFallback -> VoiceInputEngine.GEMINI_AUDIO_FALLBACK
            isIntentActivityAvailable -> VoiceInputEngine.INTENT_ACTIVITY
            else -> VoiceInputEngine.UNAVAILABLE
        }

        fun isRecoverableToAudioFallback(errorCode: Int): Boolean = when (errorCode) {
            SpeechRecognizer.ERROR_CLIENT,
            SpeechRecognizer.ERROR_SERVER,
            SpeechRecognizer.ERROR_NETWORK,
            SpeechRecognizer.ERROR_NETWORK_TIMEOUT,
            SpeechRecognizer.ERROR_RECOGNIZER_BUSY,
            ERROR_SERVER_DISCONNECTED_CODE,
            ERROR_TOO_MANY_REQUESTS_CODE -> true
            else -> false
        }

        fun normalizeSpeechDb(rmsdB: Float): Float =
            ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)

        fun formatElapsedDuration(elapsedSeconds: Int): String {
            val clamped = elapsedSeconds.coerceAtLeast(0)
            val mins = clamped / 60
            val secs = clamped % 60
            return String.format(Locale.US, "%d:%02d", mins, secs)
        }

        fun languageBadgeLabel(preferredLanguage: String): String =
            if (preferredLanguage.lowercase(Locale.US).startsWith("ur")) "UR" else "EN"

        fun mergeTranscript(baseText: String, spokenText: String): String {
            val cleanSpoken = spokenText.trim()
            if (cleanSpoken.isEmpty()) return baseText
            val trimmedBase = baseText.trimEnd()
            return if (trimmedBase.isEmpty()) {
                cleanSpoken
            } else {
                "$trimmedBase $cleanSpoken"
            }
        }

        fun resolveSpeechLocaleTag(preferredLanguage: String): String {
            return when (preferredLanguage.lowercase(Locale.US)) {
                "ur" -> "ur-PK"
                "en" -> "en-US"
                else -> Locale.getDefault().toLanguageTag()
            }
        }

        fun shouldDispatchFinalResult(userCancelled: Boolean, spokenText: String): Boolean =
            !userCancelled && spokenText.isNotBlank()

        fun createRecognizeSpeechIntent(
            preferredLanguage: String,
            promptHint: String? = null,
            callingPackage: String? = null
        ): Intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            val tag = resolveSpeechLocaleTag(preferredLanguage)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, tag)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, tag)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            if (!promptHint.isNullOrBlank()) {
                putExtra(RecognizerIntent.EXTRA_PROMPT, promptHint)
            }
            if (!callingPackage.isNullOrBlank()) {
                putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, callingPackage)
            }
        }

        fun extractSpokenResults(data: Intent?): String =
            data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                ?.trim()
                .orEmpty()

        fun resolveRecognizedSpeech(baseText: String, spokenText: String): VoiceRecognizedOutcome {
            val clean = spokenText.trim()
            if (clean.isEmpty()) return VoiceRecognizedOutcome.Empty
            val detectedCommand = VoiceCommandParser.parse(clean, baseText)
            return if (detectedCommand != null) {
                val restoredText = if (detectedCommand is VoiceCommand.ClearInput) "" else baseText
                VoiceRecognizedOutcome.Command(command = detectedCommand, restoredText = restoredText)
            } else {
                VoiceRecognizedOutcome.Transcript(mergedText = mergeTranscript(baseText, clean))
            }
        }

        fun mapSpeechError(errorCode: Int): String? = when (errorCode) {
            SpeechRecognizer.ERROR_AUDIO -> "Audio recording error. Please check your microphone."
            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission is required for voice input."
            SpeechRecognizer.ERROR_NETWORK,
            SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Network error during speech recognition."
            SpeechRecognizer.ERROR_NO_MATCH -> "Didn't catch that. Please try speaking again."
            SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Speech recognizer is busy. Try again in a moment."
            SpeechRecognizer.ERROR_SERVER -> "Speech recognition service error. Please try again."
            SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No speech detected. Tap the mic and speak."
            SpeechRecognizer.ERROR_CLIENT -> null
            else -> "Voice recognition failed. Please try again."
        }
    }
}
