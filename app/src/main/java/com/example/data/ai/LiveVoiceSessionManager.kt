package com.example.data.ai

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.util.Log
import androidx.core.content.ContextCompat
import com.example.domain.model.AssistantId
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.AudioTranscriptionConfig
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.LiveSession
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.SpeechConfig
import com.google.firebase.ai.type.Voice
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.liveGenerationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout

private const val TAG = "LiveVoiceSessionMgr"
private const val PRIMARY_LIVE_MODEL = "gemini-3.1-flash-live-preview"
private const val FALLBACK_LIVE_MODEL = "gemini-2.5-flash-native-audio-preview-12-2025"

enum class LiveVoiceStatus {
    IDLE,
    CONNECTING,
    ACTIVE,
    ERROR
}

data class LiveVoiceTurn(
    val id: String,
    val role: String, // "user" or "assistant"
    val text: String,
    val timestampMs: Long = System.currentTimeMillis()
)

data class LiveVoiceUiState(
    val status: LiveVoiceStatus = LiveVoiceStatus.IDLE,
    val assistant: AssistantId = AssistantId.FRIDAY,
    val userDraft: String = "",
    val assistantDraft: String = "",
    val turns: List<LiveVoiceTurn> = emptyList(),
    val errorMessage: String? = null,
    val goAwayNotice: String? = null
) {
    val hasAnyTranscript: Boolean
        get() = turns.isNotEmpty() || userDraft.isNotBlank() || assistantDraft.isNotBlank()
}

@OptIn(PublicPreviewAPI::class)
class LiveVoiceSessionManager(context: Context) {

    private val appContext: Context = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _uiState = MutableStateFlow(LiveVoiceUiState())
    val uiState: StateFlow<LiveVoiceUiState> = _uiState.asStateFlow()

    private var activeSession: LiveSession? = null
    private var sessionJob: Job? = null
    private var turnCounter = 0

    private fun hasRecordAudioPermission(): Boolean =
        ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

    fun start(
        assistant: AssistantId,
        preferredLanguage: String = "en"
    ) {
        stopSessionOnly()

        val effectiveAssistant = if (assistant == AssistantId.BIGAPPLE) AssistantId.MMC_BOLT else assistant
        if (!hasRecordAudioPermission()) {
            _uiState.value = LiveVoiceUiState(
                status = LiveVoiceStatus.ERROR,
                assistant = effectiveAssistant,
                errorMessage = "Microphone permission is required for Live Voice conversation."
            )
            return
        }

        _uiState.value = LiveVoiceUiState(
            status = LiveVoiceStatus.CONNECTING,
            assistant = effectiveAssistant
        )

        sessionJob = scope.launch {
            try {
                val session = connectWithFallback(effectiveAssistant, preferredLanguage)
                activeSession = session

                if (!hasRecordAudioPermission()) {
                    stopSessionOnly()
                    _uiState.update {
                        it.copy(
                            status = LiveVoiceStatus.ERROR,
                            errorMessage = "Microphone permission is required for Live Voice conversation."
                        )
                    }
                    return@launch
                }

                _uiState.update {
                    it.copy(
                        status = LiveVoiceStatus.ACTIVE,
                        errorMessage = null
                    )
                }

                session.startAudioConversation(
                    functionCallHandler = null,
                    transcriptHandler = { input, output ->
                        val userText = input?.text?.trim().orEmpty()
                        val modelText = output?.text?.trim().orEmpty()
                        handleTranscriptDelta(userText = userText, modelText = modelText)
                    },
                    goAwayHandler = { goAway ->
                        Log.w(TAG, "Live session GoAway received: $goAway")
                        _uiState.update {
                            it.copy(goAwayNotice = "Voice session time limit reached; tap Reconnect to continue.")
                        }
                    },
                    enableInterruptions = true
                )
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (sec: SecurityException) {
                Log.e(TAG, "Live voice permission denied at runtime", sec)
                _uiState.update {
                    it.copy(
                        status = LiveVoiceStatus.ERROR,
                        errorMessage = "Microphone permission is required for Live Voice conversation."
                    )
                }
            } catch (error: Exception) {
                Log.e(TAG, "Live voice conversation error", error)
                val friendly = AiService.formatFriendlyError(error)
                _uiState.update {
                    it.copy(
                        status = LiveVoiceStatus.ERROR,
                        errorMessage = friendly
                    )
                }
            }
        }
    }

    private suspend fun connectWithFallback(
        assistant: AssistantId,
        preferredLanguage: String
    ): LiveSession {
        val aiBackend = Firebase.ai(backend = GenerativeBackend.googleAI())
        val voiceConfig = liveGenerationConfig {
            responseModality = ResponseModality.AUDIO
            speechConfig = SpeechConfig(voice = Voice("Aoede"))
            inputAudioTranscription = AudioTranscriptionConfig()
            outputAudioTranscription = AudioTranscriptionConfig()
        }
        val sysContent = content {
            text(
                AssistantPrompts.systemPromptFor(
                    assistant = assistant,
                    preferredLanguage = preferredLanguage,
                    thinkingEnabled = false
                ) + "\nYou are in a real-time spoken voice conversation. Keep replies natural, conversational, concise, and clear."
            )
        }

        return try {
            val primaryModel = aiBackend.liveModel(
                modelName = PRIMARY_LIVE_MODEL,
                generationConfig = voiceConfig,
                systemInstruction = sysContent
            )
            withTimeout(15_000L) { primaryModel.connect() }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (primaryErr: Exception) {
            Log.w(TAG, "Primary Live model $PRIMARY_LIVE_MODEL unavailable, trying $FALLBACK_LIVE_MODEL", primaryErr)
            val fallbackModel = aiBackend.liveModel(
                modelName = FALLBACK_LIVE_MODEL,
                generationConfig = voiceConfig,
                systemInstruction = sysContent
            )
            withTimeout(15_000L) { fallbackModel.connect() }
        }
    }

    private fun handleTranscriptDelta(userText: String, modelText: String) {
        if (userText.isBlank() && modelText.isBlank()) return

        _uiState.update { current ->
            val nextTurns = current.turns.toMutableList()
            var nextUserDraft = current.userDraft
            var nextAssistantDraft = current.assistantDraft

            if (userText.isNotBlank()) {
                if (nextAssistantDraft.isNotBlank()) {
                    nextTurns.add(
                        LiveVoiceTurn(
                            id = "lv_${++turnCounter}",
                            role = "assistant",
                            text = nextAssistantDraft.trim()
                        )
                    )
                    nextAssistantDraft = ""
                }
                nextUserDraft = mergeTranscriptText(nextUserDraft, userText)
            }

            if (modelText.isNotBlank()) {
                if (nextUserDraft.isNotBlank()) {
                    nextTurns.add(
                        LiveVoiceTurn(
                            id = "lv_${++turnCounter}",
                            role = "user",
                            text = nextUserDraft.trim()
                        )
                    )
                    nextUserDraft = ""
                }
                nextAssistantDraft = mergeTranscriptText(nextAssistantDraft, modelText)
            }

            current.copy(
                turns = nextTurns.takeLast(60),
                userDraft = nextUserDraft,
                assistantDraft = nextAssistantDraft
            )
        }
    }

    fun sendTextFollowUp(text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        val session = activeSession ?: return

        scope.launch {
            try {
                handleTranscriptDelta(userText = clean, modelText = "")
                session.send(clean, turnComplete = true)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Log.w(TAG, "Failed sending live text follow-up", error)
                _uiState.update {
                    it.copy(errorMessage = AiService.formatFriendlyError(error))
                }
            }
        }
    }

    fun snapshotAllTurns(): List<LiveVoiceTurn> {
        val state = _uiState.value
        val result = state.turns.toMutableList()
        if (state.userDraft.isNotBlank()) {
            result.add(LiveVoiceTurn(id = "lv_draft_u", role = "user", text = state.userDraft.trim()))
        }
        if (state.assistantDraft.isNotBlank()) {
            result.add(LiveVoiceTurn(id = "lv_draft_a", role = "assistant", text = state.assistantDraft.trim()))
        }
        return result
    }

    fun stop() {
        stopSessionOnly()
        _uiState.update { current ->
            val finalized = snapshotAllTurns()
            current.copy(
                status = LiveVoiceStatus.IDLE,
                turns = finalized,
                userDraft = "",
                assistantDraft = ""
            )
        }
    }

    fun reset() {
        stopSessionOnly()
        _uiState.value = LiveVoiceUiState()
    }

    private fun stopSessionOnly() {
        val prevSession = activeSession
        activeSession = null
        sessionJob?.cancel()
        sessionJob = null
        if (prevSession != null) {
            runCatching { prevSession.stopAudioConversation() }
            scope.launch {
                runCatching { prevSession.close() }
            }
        }
    }

    fun destroy() {
        stopSessionOnly()
        scope.cancel()
    }

    companion object {
        internal fun mergeTranscriptText(existing: String, incoming: String): String {
            val cleanIncoming = incoming.trim()
            if (cleanIncoming.isEmpty()) return existing
            val cleanExisting = existing.trim()
            if (cleanExisting.isEmpty()) return cleanIncoming
            if (cleanIncoming.startsWith(cleanExisting)) return cleanIncoming
            if (cleanExisting.endsWith(cleanIncoming)) return cleanExisting
            val needsSpace = !cleanExisting.endsWith(" ") &&
                !cleanIncoming.startsWith(".") &&
                !cleanIncoming.startsWith(",") &&
                !cleanIncoming.startsWith("?") &&
                !cleanIncoming.startsWith("!") &&
                !cleanIncoming.startsWith("'")
            return if (needsSpace) "$cleanExisting $cleanIncoming" else "$cleanExisting$cleanIncoming"
        }
    }
}
