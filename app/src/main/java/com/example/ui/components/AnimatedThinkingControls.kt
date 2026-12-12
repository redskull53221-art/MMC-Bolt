package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.AssistantId
import com.example.ui.theme.AccentBlue
import com.example.ui.theme.AccentEmerald
import com.example.ui.theme.AccentPurple
import com.example.ui.theme.LocalMmcColors
import kotlinx.coroutines.delay

@Composable
fun AnimatedThinkingToggleChip(
    enabled: Boolean,
    isStreaming: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalMmcColors.current
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }

    val toggleLabelOn = stringResource(R.string.thinking_toggle_on)
    val toggleLabelOff = stringResource(R.string.thinking_toggle_off)
    val cdText = stringResource(
        if (enabled) R.string.thinking_toggle_cd_on else R.string.thinking_toggle_cd_off
    )

    // Spring bounce scale & 360-degree spin on toggle transitions
    var togglePulseKey by remember { mutableIntStateOf(0) }
    val chipScale by animateFloatAsState(
        targetValue = if (enabled) 1.02f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "thinkingChipScale"
    )
    val iconRotation by animateFloatAsState(
        targetValue = togglePulseKey * 360f,
        animationSpec = spring(
            dampingRatio = 0.72f,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "thinkingIconSpin"
    )

    val containerColor by animateColorAsState(
        targetValue = if (enabled) AccentPurple.copy(alpha = 0.18f) else palette.elevatedBg,
        animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing),
        label = "thinkingChipBg"
    )
    val contentColor by animateColorAsState(
        targetValue = if (enabled) AccentPurple else palette.textSecondary,
        animationSpec = tween(durationMillis = 240),
        label = "thinkingChipContent"
    )

    // Continuous subtle pulse while Thinking Mode is active (stronger during active generation)
    val infiniteTransition = rememberInfiniteTransition(label = "thinkingTogglePulse")
    val glowAlpha by infiniteTransition.animateFloat(
        initialValue = if (enabled) 0.42f else 0.15f,
        targetValue = if (enabled) (if (isStreaming) 0.95f else 0.75f) else 0.15f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (isStreaming && enabled) 850 else 1600,
                easing = FastOutSlowInEasing
            ),
            repeatMode = RepeatMode.Reverse
        ),
        label = "thinkingGlowAlpha"
    )
    val dotScale by infiniteTransition.animateFloat(
        initialValue = 0.78f,
        targetValue = 1.24f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "thinkingDotScale"
    )

    val animatedBorder = if (enabled) {
        BorderStroke(
            width = 1.2.dp,
            brush = Brush.linearGradient(
                listOf(
                    AccentPurple.copy(alpha = glowAlpha),
                    AccentBlue.copy(alpha = glowAlpha)
                )
            )
        )
    } else {
        BorderStroke(1.dp, palette.border.copy(alpha = 0.85f))
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .scale(chipScale)
            .clip(RoundedCornerShape(18.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Switch,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    togglePulseKey += 1
                    onToggle()
                }
            )
            .semantics(mergeDescendants = true) {
                contentDescription = cdText
                toggleableState = if (enabled) ToggleableState.On else ToggleableState.Off
            }
            .testTag("composer_thinking_toggle")
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = containerColor,
            border = animatedBorder
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = if (enabled) Icons.Rounded.Psychology else Icons.Outlined.Psychology,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier
                        .size(17.dp)
                        .graphicsLayer {
                            rotationZ = iconRotation
                        }
                )

                AnimatedContent(
                    targetState = enabled,
                    transitionSpec = {
                        (slideInVertically { it / 2 } + fadeIn(tween(180))) togetherWith
                            (slideOutVertically { -it / 2 } + fadeOut(tween(140)))
                    },
                    label = "thinkingLabelMorph"
                ) { isEnabled ->
                    Text(
                        text = if (isEnabled) toggleLabelOn else toggleLabelOff,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (isEnabled) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (isEnabled) palette.textPrimary else contentColor
                    )
                }

                AnimatedVisibility(
                    visible = enabled,
                    enter = fadeIn(tween(180)) + expandVertically(),
                    exit = fadeOut(tween(140)) + shrinkVertically()
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .scale(dotScale)
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(listOf(AccentPurple, AccentBlue))
                            )
                    )
                }
            }
        }
    }
}

@Composable
fun AnimatedStreamingThinkingBlock(
    assistant: AssistantId,
    content: String,
    deepThinkingEnabled: Boolean,
    thoughtSummary: String = "",
    modifier: Modifier = Modifier
) {
    val palette = LocalMmcColors.current
    val accent = assistantAccentColor(assistant)
    val haptic = LocalHapticFeedback.current
    var expanded by rememberSaveable(deepThinkingEnabled) { mutableStateOf(deepThinkingEnabled) }
    var elapsedSeconds by remember { mutableIntStateOf(0) }

    LaunchedEffect(Unit) {
        elapsedSeconds = 0
        while (true) {
            delay(1000L)
            elapsedSeconds += 1
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "streamingThinkingAnim")
    val shimmerOffset by infiniteTransition.animateFloat(
        initialValue = -250f,
        targetValue = 950f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1250, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "thinkingShimmerOffset"
    )
    val dot1Offset by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = -4.5f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 480, delayMillis = 0, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "dot1"
    )
    val dot2Offset by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = -4.5f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 480, delayMillis = 140, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "dot2"
    )
    val dot3Offset by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = -4.5f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 480, delayMillis = 280, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "dot3"
    )
    val iconPulse by infiniteTransition.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.12f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "thinkingHeaderIconPulse"
    )
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "thinkingChevronRotation"
    )

    val statusTint = if (deepThinkingEnabled) AccentPurple else accent
    val statusText = stringResource(
        if (deepThinkingEnabled) R.string.thinking_status_deep else R.string.thinking_status_standard
    )
    val toggleCd = stringResource(
        if (expanded) R.string.thinking_details_collapse_cd else R.string.thinking_details_expand_cd
    )

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = statusTint.copy(alpha = 0.11f),
            border = BorderStroke(1.dp, statusTint.copy(alpha = 0.34f)),
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(14.dp))
                .clickable {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    expanded = !expanded
                }
                .semantics {
                    contentDescription = toggleCd
                }
                .testTag("streaming_thinking_toggle")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = if (deepThinkingEnabled) Icons.Rounded.Psychology else Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = statusTint,
                    modifier = Modifier
                        .size(16.dp)
                        .scale(iconPulse)
                )

                Text(
                    text = "${assistant.displayName} • $statusText",
                    style = MaterialTheme.typography.labelMedium,
                    color = statusTint,
                    fontWeight = FontWeight.Bold
                )

                // Animated bouncing wave dots
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    listOf(dot1Offset, dot2Offset, dot3Offset).forEach { yOffset ->
                        Box(
                            modifier = Modifier
                                .size(4.5.dp)
                                .offset(y = yOffset.dp)
                                .clip(CircleShape)
                                .background(statusTint)
                        )
                    }
                }

                Text(
                    text = "${elapsedSeconds}s",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary
                )

                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = toggleCd,
                    tint = statusTint,
                    modifier = Modifier
                        .size(18.dp)
                        .rotate(chevronRotation)
                )
            }
        }

        AnimatedVisibility(
            visible = expanded,
            enter = fadeIn(tween(200)) + expandVertically(spring(dampingRatio = 0.85f)),
            exit = fadeOut(tween(150)) + shrinkVertically()
        ) {
            val isReceivingTokens = content.isNotBlank()
            val stageAnalyzeDone = elapsedSeconds >= 1 || isReceivingTokens
            val stageReasonDone = elapsedSeconds >= 2 || isReceivingTokens

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = palette.secondaryBg,
                border = BorderStroke(1.dp, statusTint.copy(alpha = 0.24f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("streaming_thinking_details")
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ThinkingStageRow(
                        label = stringResource(R.string.thinking_stage_analyze),
                        completed = stageAnalyzeDone,
                        active = !stageAnalyzeDone,
                        accent = statusTint
                    )
                    if (deepThinkingEnabled) {
                        ThinkingStageRow(
                            label = stringResource(R.string.thinking_stage_reason),
                            completed = stageReasonDone,
                            active = stageAnalyzeDone && !stageReasonDone,
                            accent = AccentPurple
                        )
                        ThinkingStageRow(
                            label = stringResource(R.string.thinking_stage_verify),
                            completed = isReceivingTokens,
                            active = stageReasonDone && !isReceivingTokens,
                            accent = AccentBlue
                        )
                    }
                    ThinkingStageRow(
                        label = stringResource(R.string.thinking_stage_compose),
                        completed = false,
                        active = isReceivingTokens || (!deepThinkingEnabled && stageAnalyzeDone),
                        accent = AccentEmerald
                    )
                    if (thoughtSummary.isNotBlank()) {
                        Text(
                            text = thoughtSummary.trim(),
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                }
            }
        }

        AnimatedContent(
            targetState = content.isBlank(),
            transitionSpec = {
                fadeIn(tween(180)) togetherWith fadeOut(tween(140))
            },
            label = "thinkingContentCrossfade"
        ) { waitingForFirstToken ->
            if (waitingForFirstToken) {
                val shimmerBrush = Brush.linearGradient(
                    colors = listOf(
                        palette.secondaryBg,
                        statusTint.copy(alpha = 0.45f),
                        AccentBlue.copy(alpha = 0.65f),
                        palette.secondaryBg
                    ),
                    start = Offset(shimmerOffset, 0f),
                    end = Offset(shimmerOffset + 260f, 0f)
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.68f)
                        .height(6.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(palette.secondaryBg)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(shimmerBrush)
                    )
                }
            } else {
                MarkdownMessageContent(content = content)
            }
        }
    }
}

@Composable
private fun ThinkingStageRow(
    label: String,
    completed: Boolean,
    active: Boolean,
    accent: Color
) {
    val palette = LocalMmcColors.current
    val textColor by animateColorAsState(
        targetValue = when {
            completed || active -> palette.textPrimary
            else -> palette.textSecondary.copy(alpha = 0.65f)
        },
        animationSpec = tween(220),
        label = "stageTextColor"
    )
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (completed) {
            Icon(
                imageVector = Icons.Rounded.CheckCircle,
                contentDescription = null,
                tint = AccentEmerald,
                modifier = Modifier.size(14.dp)
            )
        } else {
            val dotColor by animateColorAsState(
                targetValue = if (active) accent else palette.textSecondary.copy(alpha = 0.35f),
                animationSpec = tween(220),
                label = "stageDotColor"
            )
            Box(
                modifier = Modifier
                    .size(if (active) 8.dp else 6.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = textColor,
            fontWeight = if (active) FontWeight.Medium else FontWeight.Normal
        )
    }
}
