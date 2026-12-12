package com.example.ui.components

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.MediaRecorder
import android.os.Build
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import kotlin.math.sqrt

/**
 * Lightweight microphone recorder writing short AAC/MP4 clips into app cacheDir
 * for Speech-to-Text capture (both direct microphone recording and SpeechRecognizer fallback).
 */
class AudioDictationRecorder(
    private val context: Context,
    private val scope: CoroutineScope,
    private val maxDurationSeconds: Int = DEFAULT_MAX_DURATION_SECONDS
) {
    private var recorder: MediaRecorder? = null
    private var outputFile: File? = null
    private var monitorJob: Job? = null
    private var startedAtMs: Long = 0L

    @Volatile
    var isRecording: Boolean = false
        private set

    fun hasAudioPermission(): Boolean =
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

    fun start(
        onRmsLevel: (Float) -> Unit,
        onElapsedSeconds: (Int) -> Unit,
        onMaxDurationReached: () -> Unit
    ): Result<Unit> {
        if (isRecording) return Result.success(Unit)
        if (!hasAudioPermission()) {
            return Result.failure(
                SecurityException("Microphone permission is required to record audio.")
            )
        }
        cleanupResources()
        pruneStaleCacheFiles(context.cacheDir)

        val targetFile = File(context.cacheDir, "${FILE_PREFIX}${UUID.randomUUID()}.m4a")
        val mediaRecorder = createMediaRecorder(context)

        return runCatching {
            mediaRecorder.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioChannels(1)
                setAudioSamplingRate(16_000)
                setAudioEncodingBitRate(32_000)
                setOutputFile(targetFile.absolutePath)
                prepare()
                start()
            }
            recorder = mediaRecorder
            outputFile = targetFile
            startedAtMs = System.currentTimeMillis()
            isRecording = true
            onElapsedSeconds(0)
            startMonitoring(onRmsLevel, onElapsedSeconds, onMaxDurationReached)
        }.onFailure {
            runCatching { mediaRecorder.release() }
            runCatching { targetFile.delete() }
            recorder = null
            outputFile = null
            isRecording = false
        }
    }

    suspend fun stopAndReadBytes(): Result<ByteArray> = withContext(Dispatchers.IO) {
        monitorJob?.cancel()
        monitorJob = null
        val activeRecorder = recorder
        val recordedFile = outputFile
        val elapsedMs = (System.currentTimeMillis() - startedAtMs).coerceAtLeast(0L)
        recorder = null
        outputFile = null
        isRecording = false

        try {
            if (activeRecorder != null) {
                runCatching { activeRecorder.stop() }
                runCatching { activeRecorder.reset() }
                runCatching { activeRecorder.release() }
            }
            if (recordedFile == null || !recordedFile.exists()) {
                return@withContext Result.failure(
                    IllegalStateException("Recorded audio file is missing.")
                )
            }
            if (elapsedMs < MIN_RECORDING_DURATION_MS) {
                return@withContext Result.failure(
                    IllegalStateException("Recording was too short. Tap mic and speak for at least half a second.")
                )
            }
            val bytes = recordedFile.readBytes()
            if (bytes.size < MIN_VALID_AUDIO_BYTES) {
                return@withContext Result.failure(
                    IllegalStateException("No speech detected. Hold and speak closer to the mic.")
                )
            }
            Result.success(bytes)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (err: Exception) {
            Result.failure(err)
        } finally {
            runCatching { recordedFile?.delete() }
        }
    }

    fun cancel() {
        isRecording = false
        cleanupResources()
    }

    private fun startMonitoring(
        onRmsLevel: (Float) -> Unit,
        onElapsedSeconds: (Int) -> Unit,
        onMaxDurationReached: () -> Unit
    ) {
        monitorJob?.cancel()
        monitorJob = scope.launch {
            var lastReportedSec = -1
            while (isActive && isRecording) {
                val amp = runCatching { recorder?.maxAmplitude ?: 0 }.getOrDefault(0)
                onRmsLevel(normalizeAudioAmplitude(amp))
                val elapsedSec = ((System.currentTimeMillis() - startedAtMs) / 1000L)
                    .toInt()
                    .coerceAtLeast(0)
                if (elapsedSec != lastReportedSec) {
                    lastReportedSec = elapsedSec
                    onElapsedSeconds(elapsedSec)
                }
                if (elapsedSec >= maxDurationSeconds) {
                    onMaxDurationReached()
                    break
                }
                delay(65L)
            }
        }
    }

    private fun cleanupResources() {
        monitorJob?.cancel()
        monitorJob = null
        val activeRecorder = recorder
        val fileToDelete = outputFile
        recorder = null
        outputFile = null
        if (activeRecorder != null) {
            runCatching { activeRecorder.stop() }
            runCatching { activeRecorder.reset() }
            runCatching { activeRecorder.release() }
        }
        runCatching { fileToDelete?.delete() }
    }

    companion object {
        const val DEFAULT_MAX_DURATION_SECONDS = 60
        const val AUDIO_MIME_TYPE = "audio/mp4"
        private const val FILE_PREFIX = "stt_dictation_"
        private const val MIN_VALID_AUDIO_BYTES = 256
        private const val MIN_RECORDING_DURATION_MS = 280L
        private const val STALE_FILE_MAX_AGE_MS = 3_600_000L

        internal fun pruneStaleCacheFiles(cacheDir: File, nowMs: Long = System.currentTimeMillis()) {
            runCatching {
                cacheDir.listFiles { file ->
                    file.isFile && file.name.startsWith(FILE_PREFIX) && file.name.endsWith(".m4a")
                }?.forEach { stale ->
                    if (nowMs - stale.lastModified() >= STALE_FILE_MAX_AGE_MS) {
                        stale.delete()
                    }
                }
            }
        }

        @Suppress("DEPRECATION")
        private fun createMediaRecorder(context: Context): MediaRecorder {
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                MediaRecorder()
            }
        }

        /**
         * Maps MediaRecorder.getMaxAmplitude() (0..32767) into a perceptive 0f..1f RMS meter value.
         */
        fun normalizeAudioAmplitude(amplitude: Int): Float {
            if (amplitude <= 80) return 0f
            val linear = (amplitude / 18_000f).coerceIn(0f, 1f)
            return sqrt(linear).coerceIn(0f, 1f)
        }
    }
}
