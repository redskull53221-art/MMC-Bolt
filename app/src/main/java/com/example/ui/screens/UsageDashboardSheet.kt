package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.QuestionAnswer
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.stats.UsageStatsCalculator
import com.example.domain.model.PlanTier
import com.example.ui.components.AssistantBreakdownCard
import com.example.ui.components.BoltPointsAreaChart
import com.example.ui.components.DailyQuestionsBarChart
import com.example.ui.theme.AccentBlue
import com.example.ui.theme.AccentEmerald
import com.example.ui.theme.AccentPurple
import com.example.ui.theme.LocalMmcColors
import com.example.ui.viewmodel.ActiveModal
import com.example.ui.viewmodel.MmcBoltViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UsageDashboardSheet(
    viewModel: MmcBoltViewModel,
    onDismiss: () -> Unit
) {
    val palette = LocalMmcColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val dashboard by viewModel.usageDashboardState.collectAsStateWithLifecycle()
    val usageSummary by viewModel.usageSummary.collectAsStateWithLifecycle()
    val boltWallet by viewModel.boltExchangeWallet.collectAsStateWithLifecycle()
    val userProfile by viewModel.userProfile.collectAsStateWithLifecycle()
    val earnRatePerMin = UsageStatsCalculator.pointsPerMinuteForPlan(userProfile?.planId)
    var showCumulativeBp by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = palette.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header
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
                        shape = RoundedCornerShape(12.dp),
                        color = AccentBlue.copy(alpha = 0.16f)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Bolt,
                            contentDescription = null,
                            tint = AccentBlue,
                            modifier = Modifier
                                .padding(8.dp)
                                .size(22.dp)
                        )
                    }
                    Column {
                        Text(
                            text = stringResource(R.string.usage_dashboard_title),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = palette.textPrimary
                        )
                        Text(
                            text = stringResource(
                                R.string.usage_dashboard_earn_rate,
                                earnRatePerMin
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = AccentEmerald
                        )
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("usage_dashboard_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close",
                        tint = palette.textSecondary
                    )
                }
            }

            // Timeframe selector
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                listOf(7, 14, 30).forEach { days ->
                    FilterChip(
                        selected = dashboard.rangeDays == days,
                        onClick = { viewModel.setUsageRangeDays(days) },
                        label = { Text(stringResource(R.string.usage_range_days_label, days)) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = AccentBlue.copy(alpha = 0.2f),
                            selectedLabelColor = AccentBlue
                        ),
                        modifier = Modifier.testTag("usage_range_$days")
                    )
                }
            }

            // 2x2 KPI Summary Cards
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                DashboardKpiCard(
                    title = stringResource(R.string.usage_kpi_bolt_points),
                    value = "${dashboard.boltPointsBalance} BP",
                    subtitle = "+${dashboard.boltPointsToday} today • ${dashboard.currentActiveSecondsProgress}/60s",
                    icon = Icons.Outlined.Bolt,
                    accent = AccentEmerald,
                    progressFraction = dashboard.currentActiveSecondsProgress / 60f,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("kpi_bolt_points_card")
                )
                DashboardKpiCard(
                    title = stringResource(R.string.usage_kpi_questions_today),
                    value = dashboard.questionsToday.toString(),
                    subtitle = "${dashboard.questionsInRange} in ${dashboard.rangeDays}d",
                    icon = Icons.Outlined.QuestionAnswer,
                    accent = AccentBlue,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("kpi_questions_today_card")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                DashboardKpiCard(
                    title = stringResource(R.string.usage_kpi_total_questions),
                    value = dashboard.totalQuestionsAllTime.toString(),
                    subtitle = "${dashboard.activeDaysStreak}d streak • Best ${dashboard.bestStreak}d",
                    icon = Icons.Outlined.LocalFireDepartment,
                    accent = AccentPurple,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("kpi_total_questions_card")
                )
                DashboardKpiCard(
                    title = stringResource(R.string.usage_kpi_active_minutes),
                    value = "${dashboard.totalActiveMinutes} min",
                    subtitle = "${dashboard.activeMinutesInRange} min in ${dashboard.rangeDays}d",
                    icon = Icons.Outlined.Timer,
                    accent = Color(0xFFF59E0B),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("kpi_active_minutes_card")
                )
            }

            // Daily Questions Bar Chart
            DailyQuestionsBarChart(points = dashboard.dailySeries)

            // Bolt Points Earned Area Chart
            BoltPointsAreaChart(
                points = dashboard.dailySeries,
                showCumulative = showCumulativeBp,
                onToggleMode = { showCumulativeBp = it }
            )

            // Assistant Usage Distribution
            AssistantBreakdownCard(slices = dashboard.assistantBreakdown)

            // Current Plan & Quota Summary
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = palette.secondaryBg,
                border = BorderStroke(1.dp, palette.border),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("usage_plan_quota_card")
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${usageSummary.planName} Plan Quota",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = AccentBlue,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = usageSummary.questionsRemainingLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.textPrimary
                        )
                    }
                    if (usageSummary.questionsLimit > 0) {
                        val ratio = (usageSummary.questionsUsed.toFloat() / usageSummary.questionsLimit.toFloat())
                            .coerceIn(0f, 1f)
                        LinearProgressIndicator(
                            progress = { ratio },
                            color = AccentBlue,
                            trackColor = palette.elevatedBg,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(4.dp))
                        )
                    }
                    Text(
                        text = "Images: ${usageSummary.imagesRemainingLabel} • ${usageSummary.resetWindowLabel}",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                    if (boltWallet.hasAnyActivePassOrBoost()) {
                        val perksParts = buildList {
                            if (boltWallet.bonusQuestionsRemaining > 0) add("+${boltWallet.bonusQuestionsRemaining} Bonus Qs")
                            if (boltWallet.bonusImagesRemaining > 0) add("+${boltWallet.bonusImagesRemaining} Bonus Imgs")
                            if (boltWallet.hasActiveAllAccessPass()) add("All-Access 24h")
                            else {
                                if (boltWallet.hasActiveBoltPass()) add("MMC BOLT 24h")
                                if (boltWallet.hasActiveCodderPass()) add("CODDER 24h")
                            }
                            val voucherCount = boltWallet.activeVouchers().size
                            if (voucherCount > 0) add("$voucherCount Voucher(s)")
                        }
                        Text(
                            text = "BP Perks: ${perksParts.joinToString(" • ")}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = AccentEmerald
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { viewModel.showModal(ActiveModal.BoltExchange) },
                            colors = ButtonDefaults.buttonColors(containerColor = AccentEmerald),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("usage_exchange_bp_button")
                        ) {
                            Icon(Icons.Outlined.Bolt, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.bp_exchange_open_button), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        if (usageSummary.planName.equals("GUEST", ignoreCase = true) ||
                            usageSummary.planName.equals("FREE", ignoreCase = true) ||
                            usageSummary.planName.equals(PlanTier.FREE.displayName, ignoreCase = true)
                        ) {
                            Button(
                                onClick = { viewModel.showModal(ActiveModal.UpgradePlans) },
                                colors = ButtonDefaults.buttonColors(containerColor = AccentPurple),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("usage_upgrade_plan_button")
                            ) {
                                Icon(Icons.Outlined.WorkspacePremium, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(R.string.upgrade_plan), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        } else {
                            OutlinedButton(
                                onClick = { viewModel.showModal(ActiveModal.UpgradePlans) },
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("usage_view_plans_button")
                            ) {
                                Text(stringResource(R.string.plans_tab_label))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DashboardKpiCard(
    title: String,
    value: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    progressFraction: Float? = null,
    modifier: Modifier = Modifier
) {
    val palette = LocalMmcColors.current
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = palette.secondaryBg,
        border = BorderStroke(1.dp, palette.border),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary
                )
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(18.dp)
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = palette.textPrimary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = accent
            )
            if (progressFraction != null) {
                LinearProgressIndicator(
                    progress = { progressFraction.coerceIn(0f, 1f) },
                    color = accent,
                    trackColor = palette.elevatedBg,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(4.dp))
                )
            }
        }
    }
}
