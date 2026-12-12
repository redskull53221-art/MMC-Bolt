package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.AccentBlue
import com.example.ui.theme.AccentEmerald
import com.example.ui.theme.LocalMmcColors

@Composable
fun VoiceDictationBanner(
    captureState: VoiceCaptureState,
    rmsLevel: Float,
    elapsedSeconds: Int,
    preferredLanguage: String,
    hasExistingDraft: Boolean,
    handsFreeAutoSend: Boolean,
    onToggleHandsFreeAutoSend: () -> Unit,
    autoReadAloud: Boolean = false,
    onToggleAutoReadAloud: () -> Unit = {},
    canSwitchToAudioRecording: Boolean = false,
    onSwitchToAudioRecording: () -> Unit = {},
    onCancel: () -> Unit,
    onDoneOrSend: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalMmcColors.current
    val isTranscribing = captureState == VoiceCaptureState.TRANSCRIBING_AUDIO
    val isRecordingFallback = captureState == VoiceCaptureState.RECORDING_AUDIO
    val isListeningSystem = captureState == VoiceCaptureState.LISTENING_SYSTEM

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = AccentBlue.copy(alpha = 0.08f),
        border = BorderStroke(1.dp, AccentBlue.copy(alpha = 0.28f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("voice_dictation_banner")
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (isTranscribing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = AccentBlue
                        )
                    } else {
                        VoiceWaveformVisualizer(
                            rmsLevel = rmsLevel,
                            color = AccentBlue
                        )
                    }

                    val statusText = when (captureState) {
                        VoiceCaptureState.TRANSCRIBING_AUDIO ->
                            stringResource(R.string.voice_input_transcribing)
                        VoiceCaptureState.RECORDING_AUDIO ->
                            stringResource(R.string.voice_input_recording_fallback)
                        else ->
                            stringResource(R.string.voice_input_listening)
                    }

                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.labelMedium,
                        color = AccentBlue,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    if (!isTranscribing) {
                        Text(
                            text = VoiceInputManager.formatElapsedDuration(elapsedSeconds),
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textSecondary,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = palette.elevatedBg,
                        border = BorderStroke(1.dp, palette.border)
                    ) {
                        Text(
                            text = VoiceInputManager.languageBadgeLabel(preferredLanguage),
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textSecondary,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (handsFreeAutoSend) AccentEmerald.copy(alpha = 0.16f) else palette.elevatedBg,
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (handsFreeAutoSend) AccentEmerald.copy(alpha = 0.45f) else palette.border
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(onClick = onToggleHandsFreeAutoSend)
                            .testTag("voice_auto_send_chip")
                    ) {
                        Text(
                            text = stringResource(
                                if (handsFreeAutoSend) R.string.voice_auto_send_on else R.string.voice_auto_send_off
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Medium,
                            color = if (handsFreeAutoSend) AccentEmerald else palette.textSecondary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (autoReadAloud) AccentBlue.copy(alpha = 0.16f) else palette.elevatedBg,
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (autoReadAloud) AccentBlue.copy(alpha = 0.45f) else palette.border
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(onClick = onToggleAutoReadAloud)
                            .testTag("voice_auto_read_chip")
                    ) {
                        Text(
                            text = stringResource(
                                if (autoReadAloud) R.string.voice_read_aloud_on else R.string.voice_read_aloud_off
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Medium,
                            color = if (autoReadAloud) AccentBlue else palette.textSecondary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }

                    if (isListeningSystem && canSwitchToAudioRecording) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = palette.elevatedBg,
                            border = BorderStroke(1.dp, AccentBlue.copy(alpha = 0.35f)),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable(onClick = onSwitchToAudioRecording)
                                .testTag("voice_switch_audio_rec_chip")
                        ) {
                            Text(
                                text = stringResource(R.string.voice_switch_audio_clip),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Medium,
                                color = AccentBlue,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = palette.elevatedBg,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(onClick = onCancel)
                            .testTag("voice_input_cancel")
                    ) {
                        Text(
                            text = stringResource(R.string.voice_input_cancel),
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textSecondary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }

                    if (!isTranscribing) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = AccentBlue,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable(onClick = onDoneOrSend)
                                .testTag("voice_input_stop")
                        ) {
                            Text(
                                text = stringResource(
                                    if (handsFreeAutoSend) R.string.voice_input_send else R.string.voice_input_stop
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }

            val hintText = when {
                isTranscribing -> stringResource(R.string.voice_transcribing_hint)
                hasExistingDraft -> stringResource(R.string.voice_listening_hint_draft)
                isRecordingFallback -> stringResource(R.string.voice_recording_fallback_hint)
                else -> stringResource(R.string.voice_listening_hint)
            }
            Text(
                text = hintText,
                style = MaterialTheme.typography.labelSmall,
                color = palette.textSecondary.copy(alpha = 0.85f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun VoiceWaveformVisualizer(
    rmsLevel: Float,
    color: Color = AccentBlue,
    barCount: Int = 7,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "voiceWaveformIdlePulse")
    val idleWave by infiniteTransition.animateFloat(
        initialValue = 0.25f,
        targetValue = 0.72f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 680, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "idleWave"
    )
    val smoothRms by animateFloatAsState(
        targetValue = rmsLevel.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 85),
        label = "smoothRms"
    )

    val shapeProfile = listOf(0.42f, 0.72f, 0.96f, 1.0f, 0.92f, 0.68f, 0.45f)

    Row(
        modifier = modifier.height(18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.5.dp)
    ) {
        for (i in 0 until barCount) {
            val weight = shapeProfile[i % shapeProfile.size]
            val idleOffset = ((i % 3) * 0.14f)
            val energy = maxOf(smoothRms, idleWave * 0.35f + idleOffset * 0.25f)
            val barHeightDp = (4f + (13f * energy * weight)).coerceIn(4f, 17f)
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(barHeightDp.dp)
                    .clip(CircleShape)
                    .background(color)
            )
            if (i < barCount - 1) {
                Spacer(Modifier.width(0.dp))
            }
        }
    }
}
