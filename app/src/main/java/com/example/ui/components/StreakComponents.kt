package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.StreakDayStatus
import com.example.domain.model.StreakSummary
import com.example.ui.theme.AccentBlue
import com.example.ui.theme.AccentEmerald
import com.example.ui.theme.LocalMmcColors

private val StreakFlameOrange = Color(0xFFF97316)
private val StreakFlameAmber = Color(0xFFF59E0B)

@Composable
fun CompactStreakBadge(
    streak: StreakSummary,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    val isLit = streak.currentStreak > 0 && streak.isActiveToday
    val accent = when {
        isLit -> StreakFlameOrange
        streak.currentStreak > 0 -> StreakFlameAmber
        else -> LocalMmcColors.current.textSecondary
    }
    val bgColor = if (streak.currentStreak > 0) accent.copy(alpha = 0.16f) else LocalMmcColors.current.elevatedBg

    val badgeModifier = if (onClick != null) {
        modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
    } else {
        modifier
    }

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = bgColor,
        border = BorderStroke(1.dp, accent.copy(alpha = if (streak.currentStreak > 0) 0.4f else 0.25f)),
        modifier = badgeModifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.LocalFireDepartment,
                contentDescription = stringResource(R.string.streak_counter_cd, streak.currentStreak),
                tint = accent,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = "${streak.currentStreak}d",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = accent
            )
        }
    }
}

@Composable
fun ProfileStreakCard(
    streak: StreakSummary,
    modifier: Modifier = Modifier,
    onOpenDashboard: (() -> Unit)? = null
) {
    val palette = LocalMmcColors.current
    val isLit = streak.currentStreak > 0 && streak.isActiveToday
    val accent = when {
        isLit -> StreakFlameOrange
        streak.currentStreak > 0 -> StreakFlameAmber
        else -> AccentBlue
    }

    val pulseTransition = rememberInfiniteTransition(label = "streakFlamePulse")
    val flameScale by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = if (isLit) 1.09f else 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "flameScale"
    )

    val milestoneTarget = streak.nextMilestoneDays.coerceAtLeast(1)
    val milestoneProgress = (streak.currentStreak.toFloat() / milestoneTarget.toFloat()).coerceIn(0f, 1f)
    val daysRemaining = (milestoneTarget - streak.currentStreak).coerceAtLeast(0)

    val cardModifier = if (onOpenDashboard != null) {
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onOpenDashboard)
    } else {
        modifier.fillMaxWidth()
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = palette.secondaryBg,
        border = BorderStroke(1.dp, accent.copy(alpha = if (streak.currentStreak > 0) 0.42f else 0.25f)),
        modifier = cardModifier.testTag("profile_streak_card")
    ) {
        Column(
            modifier = Modifier
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            accent.copy(alpha = 0.12f),
                            Color.Transparent
                        )
                    )
                )
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = accent.copy(alpha = 0.18f),
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.4f)),
                        modifier = Modifier
                            .size(44.dp)
                            .scale(flameScale)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Outlined.LocalFireDepartment,
                                contentDescription = stringResource(R.string.streak_counter_cd, streak.currentStreak),
                                tint = accent,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }

                    Column {
                        Text(
                            text = stringResource(R.string.streak_days_headline, streak.currentStreak),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = palette.textPrimary,
                            modifier = Modifier.testTag("profile_streak_count_text")
                        )
                        Text(
                            text = when {
                                streak.isActiveToday -> stringResource(R.string.streak_status_active_today)
                                streak.currentStreak > 0 -> stringResource(R.string.streak_status_at_risk)
                                else -> stringResource(R.string.streak_status_start)
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (streak.isActiveToday) AccentEmerald else accent
                        )
                    }
                }

                // Best Streak Trophy Pill
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = palette.elevatedBg,
                    border = BorderStroke(1.dp, palette.border)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.EmojiEvents,
                            contentDescription = null,
                            tint = StreakFlameAmber,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = stringResource(R.string.streak_best_short, streak.bestStreak),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.textPrimary,
                            modifier = Modifier.testTag("profile_best_streak_text")
                        )
                    }
                }
            }

            // 7-Day Activity Strip
            if (streak.recentSevenDays.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    streak.recentSevenDays.forEach { day ->
                        StreakDayDot(day = day, accent = accent)
                    }
                }
            }

            // Next Milestone Progress
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.streak_next_milestone, milestoneTarget),
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary
                    )
                    Text(
                        text = stringResource(R.string.streak_days_to_go, daysRemaining),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = accent
                    )
                }
                LinearProgressIndicator(
                    progress = { milestoneProgress },
                    color = accent,
                    trackColor = palette.elevatedBg,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(4.dp))
                )
            }
        }
    }
}

@Composable
private fun StreakDayDot(
    day: StreakDayStatus,
    accent: Color
) {
    val palette = LocalMmcColors.current
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(
                    when {
                        day.isActive -> accent
                        day.isToday -> accent.copy(alpha = 0.14f)
                        else -> palette.elevatedBg
                    }
                )
                .border(
                    width = if (day.isToday && !day.isActive) 1.5.dp else 1.dp,
                    color = when {
                        day.isActive -> accent
                        day.isToday -> accent
                        else -> palette.border
                    },
                    shape = CircleShape
                )
        ) {
            if (day.isActive) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = day.dateKey,
                    tint = Color.White,
                    modifier = Modifier.size(15.dp)
                )
            } else {
                Spacer(modifier = Modifier.size(4.dp))
            }
        }
        Text(
            text = day.shortLabel,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (day.isToday) FontWeight.Bold else FontWeight.Normal,
            color = if (day.isToday) accent else palette.textSecondary
        )
    }
}
