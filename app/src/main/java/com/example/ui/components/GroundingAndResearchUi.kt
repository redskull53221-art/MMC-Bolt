package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.TravelExplore
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.TravelExplore
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.DeepResearchProgress
import com.example.domain.model.DeepResearchStage
import com.example.domain.model.GroundingSource
import com.example.ui.theme.AccentBlue
import com.example.ui.theme.AccentEmerald
import com.example.ui.theme.AccentPurple
import com.example.ui.theme.LocalMmcColors

@Composable
fun WebSearchToggleChip(
    enabled: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalMmcColors.current
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }

    val chipScale by animateFloatAsState(
        targetValue = if (enabled) 1.02f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "webSearchChipScale"
    )
    val bgColor by animateColorAsState(
        targetValue = if (enabled) AccentBlue.copy(alpha = 0.16f) else palette.elevatedBg,
        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
        label = "webSearchChipBg"
    )
    val tintColor by animateColorAsState(
        targetValue = if (enabled) AccentBlue else palette.textSecondary,
        animationSpec = tween(durationMillis = 220),
        label = "webSearchChipTint"
    )

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = bgColor,
        border = BorderStroke(
            width = if (enabled) 1.2.dp else 1.dp,
            color = if (enabled) AccentBlue.copy(alpha = 0.65f) else palette.border.copy(alpha = 0.85f)
        ),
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
                    onToggle()
                }
            )
            .semantics(mergeDescendants = true) {
                toggleableState = if (enabled) ToggleableState.On else ToggleableState.Off
            }
            .testTag("composer_search_toggle")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = if (enabled) Icons.Rounded.Public else Icons.Outlined.Public,
                contentDescription = null,
                tint = tintColor,
                modifier = Modifier.size(16.dp)
            )
            AnimatedContent(
                targetState = enabled,
                transitionSpec = {
                    (slideInVertically { it / 2 } + fadeIn(tween(180))) togetherWith
                        (slideOutVertically { -it / 2 } + fadeOut(tween(140)))
                },
                label = "webSearchLabel"
            ) { isEnabled ->
                Text(
                    text = stringResource(if (isEnabled) R.string.web_search_toggle_on else R.string.web_search_toggle_off),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (isEnabled) FontWeight.SemiBold else FontWeight.Medium,
                    color = if (isEnabled) palette.textPrimary else tintColor
                )
            }
        }
    }
}

@Composable
fun DeepResearchToggleChip(
    enabled: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalMmcColors.current
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }

    val chipScale by animateFloatAsState(
        targetValue = if (enabled) 1.02f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "researchChipScale"
    )
    val bgColor by animateColorAsState(
        targetValue = if (enabled) AccentEmerald.copy(alpha = 0.16f) else palette.elevatedBg,
        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
        label = "researchChipBg"
    )
    val tintColor by animateColorAsState(
        targetValue = if (enabled) AccentEmerald else palette.textSecondary,
        animationSpec = tween(durationMillis = 220),
        label = "researchChipTint"
    )

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = bgColor,
        border = BorderStroke(
            width = if (enabled) 1.2.dp else 1.dp,
            color = if (enabled) AccentEmerald.copy(alpha = 0.65f) else palette.border.copy(alpha = 0.85f)
        ),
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
                    onToggle()
                }
            )
            .semantics(mergeDescendants = true) {
                toggleableState = if (enabled) ToggleableState.On else ToggleableState.Off
            }
            .testTag("composer_research_toggle")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = if (enabled) Icons.Rounded.TravelExplore else Icons.Outlined.TravelExplore,
                contentDescription = null,
                tint = tintColor,
                modifier = Modifier.size(16.dp)
            )
            AnimatedContent(
                targetState = enabled,
                transitionSpec = {
                    (slideInVertically { it / 2 } + fadeIn(tween(180))) togetherWith
                        (slideOutVertically { -it / 2 } + fadeOut(tween(140)))
                },
                label = "researchLabel"
            ) { isEnabled ->
                Text(
                    text = stringResource(if (isEnabled) R.string.deep_research_toggle_on else R.string.deep_research_toggle_off),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (isEnabled) FontWeight.SemiBold else FontWeight.Medium,
                    color = if (isEnabled) palette.textPrimary else tintColor
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DeepResearchProgressCard(
    progress: DeepResearchProgress,
    modifier: Modifier = Modifier
) {
    val palette = LocalMmcColors.current
    val stageIndex = progress.stage.ordinal
    val orderedStages = listOf(
        DeepResearchStage.PLANNING,
        DeepResearchStage.SEARCHING,
        DeepResearchStage.SYNTHESIZING
    )

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = AccentEmerald.copy(alpha = 0.08f),
        border = BorderStroke(1.dp, AccentEmerald.copy(alpha = 0.35f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("deep_research_progress_card")
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.TravelExplore,
                    contentDescription = null,
                    tint = AccentEmerald,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = progress.stage.label,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = AccentEmerald,
                    modifier = Modifier.weight(1f)
                )
                if (progress.sources.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = AccentBlue.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = "${progress.sources.size} sources",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = AccentBlue,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                orderedStages.forEach { stage ->
                    val completed = stageIndex > stage.ordinal
                    val active = stageIndex == stage.ordinal
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        when {
                            completed -> Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = AccentEmerald,
                                modifier = Modifier.size(14.dp)
                            )
                            active -> CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                color = AccentBlue,
                                modifier = Modifier.size(14.dp)
                            )
                            else -> Icon(
                                imageVector = Icons.Outlined.Public,
                                contentDescription = null,
                                tint = palette.textSecondary.copy(alpha = 0.45f),
                                modifier = Modifier.size(14.dp)
                            )
                        }
                        Text(
                            text = stage.label,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (active || completed) palette.textPrimary else palette.textSecondary.copy(alpha = 0.7f)
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = progress.queries.isNotEmpty(),
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    progress.queries.take(3).forEach { query ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = palette.secondaryBg,
                            border = BorderStroke(1.dp, palette.border)
                        ) {
                            Text(
                                text = query,
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .widthIn(max = 240.dp)
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GroundingSourcesRow(
    sources: List<GroundingSource>,
    onOpenUrl: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    if (sources.isEmpty()) return
    val palette = LocalMmcColors.current

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("grounding_sources_section"),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.Public,
                contentDescription = null,
                tint = AccentBlue,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = stringResource(R.string.sources_section_label),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = AccentBlue
            )
        }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            sources.take(6).forEachIndexed { idx, source ->
                val label = source.domain.ifBlank { source.title }.take(28)
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = palette.elevatedBg,
                    border = BorderStroke(1.dp, AccentBlue.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onOpenUrl(source.uri) }
                        .testTag("grounding_source_chip_$idx")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(
                            text = "${idx + 1}. $label",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Medium,
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.widthIn(max = 180.dp)
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                            contentDescription = "Open ${source.title}",
                            tint = AccentPurple,
                            modifier = Modifier.size(12.dp)
                        )
                    }
                }
            }
        }
    }
}
