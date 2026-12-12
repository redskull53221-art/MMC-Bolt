package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.SettingsBrightness
import androidx.compose.material3.Icon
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.ThemeMode
import com.example.ui.theme.AccentAmber
import com.example.ui.theme.AccentBlue
import com.example.ui.theme.AccentPurple
import com.example.ui.theme.LocalMmcColors

@Composable
fun CompactThemeToggleChip(
    isDark: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalMmcColors.current
    val haptic = LocalHapticFeedback.current
    val chipBg by animateColorAsState(
        targetValue = if (isDark) AccentAmber.copy(alpha = 0.14f) else AccentPurple.copy(alpha = 0.12f),
        animationSpec = tween(durationMillis = 220),
        label = "compactThemeChipBg"
    )
    val chipBorder by animateColorAsState(
        targetValue = if (isDark) AccentAmber.copy(alpha = 0.35f) else AccentPurple.copy(alpha = 0.32f),
        animationSpec = tween(durationMillis = 220),
        label = "compactThemeChipBorder"
    )
    val iconTint by animateColorAsState(
        targetValue = if (isDark) AccentAmber else AccentPurple,
        animationSpec = tween(durationMillis = 220),
        label = "compactThemeIconTint"
    )
    val stateDesc = stringResource(if (isDark) R.string.theme_state_dark else R.string.theme_state_light)
    val actionDesc = stringResource(if (isDark) R.string.theme_switch_to_light else R.string.theme_switch_to_dark)

    Surface(
        shape = RoundedCornerShape(999.dp),
        color = chipBg,
        border = BorderStroke(1.dp, chipBorder),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(999.dp))
            .clickable(role = Role.Switch) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onToggle()
            }
            .semantics { stateDescription = stateDesc }
    ) {
        AnimatedContent(
            targetState = isDark,
            label = "compactThemeToggleContent"
        ) { dark ->
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = if (dark) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                    contentDescription = actionDesc,
                    tint = iconTint,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = stringResource(
                        if (dark) R.string.theme_mode_short_light else R.string.theme_mode_short_dark
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.textPrimary,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
fun ThemeModeSegmentedToggle(
    selectedMode: ThemeMode,
    onSelectMode: (ThemeMode) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalMmcColors.current
    val haptic = LocalHapticFeedback.current
    val orderedModes = listOf(ThemeMode.LIGHT, ThemeMode.DARK, ThemeMode.SYSTEM)

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = palette.background.copy(alpha = 0.72f),
        border = BorderStroke(1.dp, palette.border),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            orderedModes.forEach { mode ->
                val selected = selectedMode == mode
                val segmentBg by animateColorAsState(
                    targetValue = if (selected) AccentBlue.copy(alpha = 0.18f) else Color.Transparent,
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                    label = "themeSegmentBg_${mode.key}"
                )
                val segmentBorder by animateColorAsState(
                    targetValue = if (selected) AccentBlue.copy(alpha = 0.55f) else Color.Transparent,
                    animationSpec = tween(durationMillis = 180),
                    label = "themeSegmentBorder_${mode.key}"
                )
                val contentTint by animateColorAsState(
                    targetValue = when {
                        selected && mode == ThemeMode.LIGHT -> AccentAmber
                        selected && mode == ThemeMode.DARK -> AccentPurple
                        selected -> AccentBlue
                        else -> palette.textSecondary
                    },
                    animationSpec = tween(durationMillis = 180),
                    label = "themeSegmentTint_${mode.key}"
                )
                val modeIcon = when (mode) {
                    ThemeMode.DARK -> Icons.Outlined.DarkMode
                    ThemeMode.LIGHT -> Icons.Outlined.LightMode
                    ThemeMode.SYSTEM -> Icons.Outlined.SettingsBrightness
                }
                val shortLabel = stringResource(
                    when (mode) {
                        ThemeMode.DARK -> R.string.theme_mode_short_dark
                        ThemeMode.LIGHT -> R.string.theme_mode_short_light
                        ThemeMode.SYSTEM -> R.string.theme_mode_short_system
                    }
                )

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = segmentBg,
                    border = BorderStroke(1.dp, segmentBorder),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(role = Role.RadioButton) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelectMode(mode)
                        }
                        .testTag("theme_chip_${mode.key}")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = modeIcon,
                            contentDescription = mode.label,
                            tint = contentTint,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.size(5.dp))
                        Text(
                            text = shortLabel,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) palette.textPrimary else palette.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ThemeAppearancePreviewCard(
    isEffectiveDark: Boolean,
    modifier: Modifier = Modifier
) {
    val palette = LocalMmcColors.current

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = palette.background,
        border = BorderStroke(1.dp, palette.border),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(if (isEffectiveDark) AccentPurple else AccentAmber)
                    )
                    Text(
                        text = stringResource(
                            if (isEffectiveDark) R.string.theme_state_dark else R.string.theme_state_light
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.textSecondary
                    )
                }
                Icon(
                    imageVector = if (isEffectiveDark) Icons.Outlined.DarkMode else Icons.Outlined.LightMode,
                    contentDescription = null,
                    tint = if (isEffectiveDark) AccentPurple else AccentAmber,
                    modifier = Modifier.size(14.dp)
                )
            }

            // Mini user prompt bubble preview
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                Surface(
                    shape = RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp, bottomStart = 12.dp, bottomEnd = 4.dp),
                    color = palette.userBubbleBg,
                    border = BorderStroke(1.dp, palette.border)
                ) {
                    Text(
                        text = stringResource(R.string.theme_preview_user),
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            // Mini assistant response bubble preview
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = palette.secondaryBg,
                border = BorderStroke(1.dp, palette.border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(18.dp)
                            .clip(CircleShape)
                            .background(AccentBlue.copy(alpha = 0.18f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(AccentBlue)
                        )
                    }
                    Text(
                        text = stringResource(R.string.theme_preview_assistant),
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
