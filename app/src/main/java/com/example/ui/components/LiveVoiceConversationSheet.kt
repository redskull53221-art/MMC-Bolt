package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ai.LiveVoiceStatus
import com.example.data.ai.LiveVoiceTurn
import com.example.data.ai.LiveVoiceUiState
import com.example.ui.theme.AccentBlue
import com.example.ui.theme.AccentEmerald
import com.example.ui.theme.AccentPurple
import com.example.ui.theme.LocalMmcColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LiveVoiceConversationSheet(
    state: LiveVoiceUiState,
    onReconnect: () -> Unit,
    onStopVoice: () -> Unit,
    onSaveToChat: (List<LiveVoiceTurn>) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalMmcColors.current
    val accent = assistantAccentColor(state.assistant)
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val listState = rememberLazyListState()

    val infiniteTransition = rememberInfiniteTransition(label = "liveVoiceOrbPulse")
    val orbScale by infiniteTransition.animateFloat(
        initialValue = if (state.status == LiveVoiceStatus.ACTIVE) 0.96f else 1f,
        targetValue = if (state.status == LiveVoiceStatus.ACTIVE) 1.12f else 1.03f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1050, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "orbScale"
    )
    val ringAlpha by infiniteTransition.animateFloat(
        initialValue = 0.22f,
        targetValue = 0.58f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1050, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "ringAlpha"
    )

    val statusColor by animateColorAsState(
        targetValue = when (state.status) {
            LiveVoiceStatus.CONNECTING -> AccentBlue
            LiveVoiceStatus.ACTIVE -> AccentEmerald
            LiveVoiceStatus.ERROR -> Color(0xFFEF4444)
            LiveVoiceStatus.IDLE -> palette.textSecondary
        },
        label = "liveStatusColor"
    )

    val allTurns = state.turns + buildList {
        if (state.userDraft.isNotBlank()) {
            add(LiveVoiceTurn("draft_user", "user", state.userDraft))
        }
        if (state.assistantDraft.isNotBlank()) {
            add(LiveVoiceTurn("draft_assistant", "assistant", state.assistantDraft))
        }
    }

    LaunchedEffect(allTurns.size, state.userDraft, state.assistantDraft) {
        if (allTurns.isNotEmpty()) {
            listState.animateScrollToItem(allTurns.lastIndex)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = palette.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 680.dp)
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AssistantBadgeIcon(
                        assistant = state.assistant,
                        size = 28.dp,
                        tint = accent
                    )
                    Column {
                        Text(
                            text = stringResource(R.string.live_voice_title, state.assistant.displayName),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = palette.textPrimary
                        )
                        Text(
                            text = when (state.status) {
                                LiveVoiceStatus.CONNECTING -> stringResource(R.string.live_voice_status_connecting)
                                LiveVoiceStatus.ACTIVE -> stringResource(R.string.live_voice_status_active)
                                LiveVoiceStatus.ERROR -> stringResource(R.string.live_voice_status_error)
                                LiveVoiceStatus.IDLE -> stringResource(R.string.live_voice_status_paused)
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = statusColor,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("live_voice_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.live_voice_close_cd),
                        tint = palette.textSecondary
                    )
                }
            }

            // Animated Voice Orb
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(116.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(112.dp)
                        .scale(if (state.status == LiveVoiceStatus.ACTIVE || state.status == LiveVoiceStatus.CONNECTING) orbScale else 1f)
                        .clip(CircleShape)
                        .background(statusColor.copy(alpha = if (state.status == LiveVoiceStatus.ACTIVE) ringAlpha * 0.45f else 0.12f))
                )
                Surface(
                    shape = CircleShape,
                    color = Color.Transparent,
                    border = BorderStroke(1.5.dp, statusColor.copy(alpha = 0.7f)),
                    modifier = Modifier
                        .size(82.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    accent.copy(alpha = 0.28f),
                                    AccentPurple.copy(alpha = 0.24f)
                                )
                            )
                        )
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        when (state.status) {
                            LiveVoiceStatus.CONNECTING -> {
                                CircularProgressIndicator(
                                    color = AccentBlue,
                                    strokeWidth = 3.dp,
                                    modifier = Modifier.size(30.dp)
                                )
                            }
                            LiveVoiceStatus.ACTIVE -> {
                                Icon(
                                    imageVector = Icons.Rounded.GraphicEq,
                                    contentDescription = null,
                                    tint = AccentEmerald,
                                    modifier = Modifier.size(34.dp)
                                )
                            }
                            else -> {
                                Icon(
                                    imageVector = Icons.Rounded.Mic,
                                    contentDescription = null,
                                    tint = statusColor,
                                    modifier = Modifier.size(32.dp)
                                )
                            }
                        }
                    }
                }
            }

            Text(
                text = when {
                    !state.errorMessage.isNullOrBlank() -> state.errorMessage
                    !state.goAwayNotice.isNullOrBlank() -> state.goAwayNotice
                    state.status == LiveVoiceStatus.ACTIVE -> stringResource(R.string.live_voice_hint_active)
                    state.status == LiveVoiceStatus.CONNECTING -> stringResource(R.string.live_voice_hint_connecting)
                    else -> stringResource(R.string.live_voice_hint_idle)
                },
                style = MaterialTheme.typography.bodySmall,
                color = if (!state.errorMessage.isNullOrBlank()) Color(0xFFEF4444) else palette.textSecondary,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 8.dp)
            )

            HorizontalDivider(color = palette.border)

            // Live Transcripts Feed
            if (allTurns.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = palette.secondaryBg,
                    border = BorderStroke(1.dp, palette.border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = stringResource(R.string.live_voice_transcript_empty),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 18.dp)
                    )
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 120.dp, max = 250.dp),
                    contentPadding = PaddingValues(vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(allTurns, key = { it.id }) { turn ->
                        val isUser = turn.role == "user"
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
                        ) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (isUser) AccentBlue.copy(alpha = 0.16f) else palette.secondaryBg,
                                border = BorderStroke(
                                    1.dp,
                                    if (isUser) AccentBlue.copy(alpha = 0.45f) else palette.border
                                ),
                                modifier = Modifier.widthIn(max = 320.dp)
                            ) {
                                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                                    Text(
                                        text = if (isUser) "You" else state.assistant.displayName,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isUser) AccentBlue else accent,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = turn.text,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.textPrimary
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Bottom Action Controls
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (state.status == LiveVoiceStatus.ACTIVE || state.status == LiveVoiceStatus.CONNECTING) {
                    Button(
                        onClick = onStopVoice,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEF4444)),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("live_voice_stop_button")
                    ) {
                        Icon(Icons.Rounded.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.live_voice_end_button))
                    }
                } else {
                    OutlinedButton(
                        onClick = onReconnect,
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("live_voice_reconnect_button")
                    ) {
                        Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.live_voice_reconnect_button))
                    }
                }

                if (state.hasAnyTranscript) {
                    FilledTonalButton(
                        onClick = { onSaveToChat(allTurns) },
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("live_voice_save_chat_button")
                    ) {
                        Icon(Icons.Outlined.BookmarkAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.live_voice_save_to_chat))
                    }
                }
            }
        }
    }
}
