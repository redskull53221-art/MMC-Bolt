package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ConfirmationNumber
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.LocalOffer
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.firebase.MmcBoltRepository
import com.example.domain.model.AssistantId
import com.example.domain.model.AuthDialogReason
import com.example.domain.model.BoltDiscountVoucher
import com.example.domain.model.BoltExchangeCategory
import com.example.domain.model.BoltExchangeHistoryItem
import com.example.domain.model.BoltExchangeRewardId
import com.example.domain.model.BoltExchangeWallet
import com.example.domain.model.BoltPointsLedger
import com.example.domain.model.PaymentRecord
import com.example.domain.model.PlanCatalogHelper
import com.example.domain.model.PlanTier
import com.example.domain.model.PublicSystemConfig
import com.example.domain.model.SubscriptionPlan
import com.example.domain.model.UsageDashboardState
import com.example.domain.model.UsageSummary
import com.example.ui.components.ModalStatusBanner
import com.example.ui.theme.AccentAmber
import com.example.ui.theme.AccentBlue
import com.example.ui.theme.AccentEmerald
import com.example.ui.theme.AccentPurple
import com.example.ui.theme.AccentRose
import com.example.ui.theme.LocalMmcColors
import com.example.ui.viewmodel.MmcBoltViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UpgradePlansSheet(
    viewModel: MmcBoltViewModel,
    initialTab: Int = 0,
    onDismiss: () -> Unit
) {
    val palette = LocalMmcColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val plans by viewModel.plans.collectAsStateWithLifecycle()
    val userProfile by viewModel.userProfile.collectAsStateWithLifecycle()
    val publicConfig by viewModel.publicConfig.collectAsStateWithLifecycle()
    val payments by viewModel.userPayments.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()
    val boltLedger by viewModel.boltPointsLedger.collectAsStateWithLifecycle()
    val wallet by viewModel.boltExchangeWallet.collectAsStateWithLifecycle()
    val usageSummary by viewModel.usageSummary.collectAsStateWithLifecycle()
    val dashboardState by viewModel.usageDashboardState.collectAsStateWithLifecycle()

    var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab.coerceIn(0, 1)) }
    var yearlyBilling by remember { mutableStateOf(false) }
    var selectedVoucherId by remember { mutableStateOf<String?>(null) }
    var checkoutPlanId by remember { mutableStateOf<String?>(null) }
    var selectedProvider by remember {
        mutableStateOf(publicConfig.enabledPaymentProviders.firstOrNull() ?: "stripe")
    }
    var referenceNote by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf<BoltExchangeCategory?>(null) }

    LaunchedEffect(publicConfig.enabledPaymentProviders) {
        val enabledProviders = publicConfig.enabledPaymentProviders
        if (enabledProviders.isNotEmpty() && selectedProvider !in enabledProviders) {
            selectedProvider = enabledProviders.first()
        }
    }

    val activeVouchers = wallet.activeVouchers()
    LaunchedEffect(activeVouchers) {
        if (selectedVoucherId != null && activeVouchers.none { it.id == selectedVoucherId }) {
            selectedVoucherId = null
        }
    }

    val selectedVoucher = activeVouchers.firstOrNull { it.id == selectedVoucherId }
    val currentPlanId = userProfile?.planId ?: PlanTier.FREE.id
    val isSignedIn = !viewModel.currentUserId.isNullOrBlank()
    val enabledPlans = remember(plans) {
        plans.filter { it.enabled }.map { MmcBoltRepository.normalizePlan(it) }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = palette.background
    ) {
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 680.dp)
                    .imePadding()
                    .navigationBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Sheet Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.plans_sheet_title),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = palette.textPrimary
                        )
                        Text(
                            text = stringResource(R.string.plans_sheet_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = AccentEmerald.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, AccentEmerald.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .clickable { selectedTab = 1 }
                                .testTag("plans_header_bp_pill")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Bolt,
                                    contentDescription = null,
                                    tint = AccentEmerald,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = "${boltLedger.totalPoints} BP",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = AccentEmerald
                                )
                            }
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("plans_sheet_close_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Close",
                                tint = palette.textSecondary
                            )
                        }
                    }
                }

                ModalStatusBanner(message = statusBanner, onDismiss = viewModel::clearBanner)

                // Segmented Tab Switcher
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = palette.secondaryBg,
                    border = BorderStroke(1.dp, palette.border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        SegmentedTabChip(
                            label = stringResource(R.string.plans_tab_label),
                            selected = selectedTab == 0,
                            accent = AccentBlue,
                            onClick = { selectedTab = 0 },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("plans_tab_button")
                        )
                        SegmentedTabChip(
                            label = "${stringResource(R.string.bp_exchange_tab_label)} (${boltLedger.totalPoints} BP)",
                            selected = selectedTab == 1,
                            accent = AccentEmerald,
                            onClick = { selectedTab = 1 },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("bp_exchange_tab_button")
                        )
                    }
                }

                if (selectedTab == 0) {
                    PlansTabContent(
                        enabledPlans = enabledPlans,
                        currentPlanId = currentPlanId,
                        isSignedIn = isSignedIn,
                        usageSummary = usageSummary,
                        wallet = wallet,
                        activeVouchers = activeVouchers,
                        selectedVoucher = selectedVoucher,
                        yearlyBilling = yearlyBilling,
                        checkoutPlanId = checkoutPlanId,
                        publicConfig = publicConfig,
                        selectedProvider = selectedProvider,
                        referenceNote = referenceNote,
                        payments = payments,
                        onToggleBillingYearly = { yearlyBilling = it },
                        onSelectVoucher = { selectedVoucherId = it },
                        onOpenBpExchange = { selectedTab = 1 },
                        onSignInClick = { viewModel.showAuthDialog(AuthDialogReason.GeneralSignIn) },
                        onToggleCheckout = { planId ->
                            checkoutPlanId = if (checkoutPlanId == planId) null else planId
                        },
                        onSelectProvider = { selectedProvider = it },
                        onReferenceNoteChange = { referenceNote = it.take(80) },
                        onSubmitPayment = { plan, basePrice ->
                            viewModel.submitPaymentRequest(
                                planId = plan.id,
                                billingCycle = if (yearlyBilling) "yearly" else "monthly",
                                provider = selectedProvider,
                                amountPkr = basePrice,
                                referenceNote = referenceNote,
                                voucherId = selectedVoucher?.id
                            )
                            referenceNote = ""
                            checkoutPlanId = null
                        }
                    )
                } else {
                    BoltExchangeTabContent(
                        boltLedger = boltLedger,
                        dashboardState = dashboardState,
                        wallet = wallet,
                        activeVouchers = activeVouchers,
                        selectedCategory = selectedCategory,
                        onSelectCategory = { selectedCategory = it },
                        onRedeemReward = viewModel::redeemBoltReward,
                        onApplyVoucherToPlan = { voucher ->
                            selectedVoucherId = voucher.id
                            selectedTab = 0
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun SegmentedTabChip(
    label: String,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalMmcColors.current
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (selected) accent else Color.Transparent,
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) Color.White else palette.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PlansTabContent(
    enabledPlans: List<SubscriptionPlan>,
    currentPlanId: String,
    isSignedIn: Boolean,
    usageSummary: UsageSummary,
    wallet: BoltExchangeWallet,
    activeVouchers: List<BoltDiscountVoucher>,
    selectedVoucher: BoltDiscountVoucher?,
    yearlyBilling: Boolean,
    checkoutPlanId: String?,
    publicConfig: PublicSystemConfig,
    selectedProvider: String,
    referenceNote: String,
    payments: List<PaymentRecord>,
    onToggleBillingYearly: (Boolean) -> Unit,
    onSelectVoucher: (String?) -> Unit,
    onOpenBpExchange: () -> Unit,
    onSignInClick: () -> Unit,
    onToggleCheckout: (String) -> Unit,
    onSelectProvider: (String) -> Unit,
    onReferenceNoteChange: (String) -> Unit,
    onSubmitPayment: (SubscriptionPlan, Long) -> Unit
) {
    val palette = LocalMmcColors.current
    val maxSavings = remember(enabledPlans) {
        enabledPlans.maxOfOrNull {
            PlanCatalogHelper.yearlySavingsPercent(it.monthlyPricePkr, it.yearlyPricePkr)
        } ?: 0
    }

    // Active Tier & Perks Summary Card
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = palette.secondaryBg,
        border = BorderStroke(1.dp, palette.border),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("active_plan_summary_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Current Tier: ${usageSummary.planName}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = AccentBlue
                    )
                    Text(
                        text = "Questions: ${usageSummary.questionsRemainingLabel} • Images: ${usageSummary.imagesRemainingLabel}",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                }
                TextButton(
                    onClick = onOpenBpExchange,
                    modifier = Modifier.testTag("plans_jump_bp_exchange_button")
                ) {
                    Text("Trade BP", color = AccentEmerald, fontWeight = FontWeight.SemiBold)
                }
            }
            if (wallet.hasAnyActivePassOrBoost()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (wallet.bonusQuestionsRemaining > 0) {
                        StatusMiniChip("+${wallet.bonusQuestionsRemaining} Bonus Qs", AccentBlue)
                    }
                    if (wallet.bonusImagesRemaining > 0) {
                        StatusMiniChip("+${wallet.bonusImagesRemaining} Bonus Imgs", AccentPurple)
                    }
                    if (wallet.hasActiveAllAccessPass()) {
                        StatusMiniChip(
                            "PRO Pass (${PlanCatalogHelper.formatRemainingDuration(wallet.allAccessPassExpiresAtMs)})",
                            AccentEmerald
                        )
                    } else {
                        if (wallet.hasActiveBoltPass()) {
                            StatusMiniChip(
                                "MMC BOLT (${PlanCatalogHelper.formatRemainingDuration(wallet.boltPassExpiresAtMs)})",
                                AccentBlue
                            )
                        }
                        if (wallet.hasActiveCodderPass()) {
                            StatusMiniChip(
                                "CODDER (${PlanCatalogHelper.formatRemainingDuration(wallet.codderPassExpiresAtMs)})",
                                AccentPurple
                            )
                        }
                    }
                    if (activeVouchers.isNotEmpty()) {
                        StatusMiniChip("${activeVouchers.size} Voucher(s) ready", AccentAmber)
                    }
                }
            }
        }
    }

    // Monthly / Yearly Cycle Selector
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        FilterChip(
            selected = !yearlyBilling,
            onClick = { onToggleBillingYearly(false) },
            label = { Text("Monthly Billing") },
            modifier = Modifier.testTag("billing_monthly_chip")
        )
        FilterChip(
            selected = yearlyBilling,
            onClick = { onToggleBillingYearly(true) },
            label = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text("Yearly Billing")
                    if (maxSavings > 0) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = AccentEmerald.copy(alpha = 0.18f)
                        ) {
                            Text(
                                text = "Save $maxSavings%",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = AccentEmerald,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            },
            modifier = Modifier.testTag("billing_yearly_chip")
        )
    }

    // Active Discount Voucher Selector
    if (activeVouchers.isNotEmpty()) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "Apply Bolt Points Discount Voucher",
                style = MaterialTheme.typography.labelLarge,
                color = AccentEmerald,
                fontWeight = FontWeight.SemiBold
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = selectedVoucher == null,
                        onClick = { onSelectVoucher(null) },
                        label = { Text("No Voucher") }
                    )
                }
                items(activeVouchers, key = { it.id }) { voucher ->
                    FilterChip(
                        selected = selectedVoucher?.id == voucher.id,
                        onClick = {
                            onSelectVoucher(if (selectedVoucher?.id == voucher.id) null else voucher.id)
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.LocalOffer,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = { Text("${voucher.code} (-Rs.${voucher.discountPkr})") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = AccentEmerald.copy(alpha = 0.2f),
                            selectedLabelColor = AccentEmerald,
                            selectedLeadingIconColor = AccentEmerald
                        ),
                        modifier = Modifier.testTag("voucher_chip_${voucher.id}")
                    )
                }
            }
        }
    }

    // Tier Cards
    enabledPlans.forEach { plan ->
        val isCurrent = isSignedIn && currentPlanId == plan.id
        val basePrice = if (yearlyBilling) plan.yearlyPricePkr else plan.monthlyPricePkr
        val periodLabel = if (yearlyBilling) "/ year" else "/ month"
        val discountedPrice = if (plan.id == PlanTier.FREE.id) {
            0L
        } else {
            PlanCatalogHelper.applyVoucherDiscount(basePrice, selectedVoucher)
        }
        val savingsPct = if (yearlyBilling && plan.id != PlanTier.FREE.id) {
            PlanCatalogHelper.yearlySavingsPercent(plan.monthlyPricePkr, plan.yearlyPricePkr)
        } else 0

        val accent = when (plan.id) {
            PlanTier.MMC_PLUS.id -> AccentPurple
            PlanTier.PRO.id -> AccentBlue
            else -> AccentEmerald
        }
        val spec = remember(plan) { PlanCatalogHelper.specFor(plan) }
        val isCheckoutOpen = checkoutPlanId == plan.id && isSignedIn && !isCurrent

        Surface(
            shape = RoundedCornerShape(18.dp),
            color = palette.secondaryBg,
            border = BorderStroke(
                width = if (isCurrent || plan.id == PlanTier.PRO.id) 1.5.dp else 1.dp,
                color = if (isCurrent) accent else if (plan.id == PlanTier.PRO.id) accent.copy(alpha = 0.55f) else palette.border
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("plan_card_${plan.id}")
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = plan.name,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = accent
                            )
                            StatusMiniChip(spec.badge, accent)
                            if (isCurrent) {
                                StatusMiniChip("ACTIVE", AccentEmerald)
                            }
                            if (savingsPct > 0) {
                                StatusMiniChip("SAVE $savingsPct%", AccentEmerald)
                            }
                        }
                        Text(
                            text = spec.tagline,
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Column(horizontalAlignment = Alignment.End) {
                        if (selectedVoucher != null && plan.id != PlanTier.FREE.id && discountedPrice < basePrice) {
                            Text(
                                text = "Rs. $basePrice",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    textDecoration = TextDecoration.LineThrough
                                ),
                                color = palette.textSecondary
                            )
                            Text(
                                text = "Rs. $discountedPrice",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = AccentEmerald
                            )
                        } else {
                            Text(
                                text = "Rs. $basePrice",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = palette.textPrimary
                            )
                        }
                        val effectiveMonthly = PlanCatalogHelper.effectiveMonthlyOnYearly(discountedPrice)
                        Text(
                            text = when {
                                plan.id == PlanTier.FREE.id -> "forever"
                                yearlyBilling && effectiveMonthly > 0L -> "$periodLabel (Rs. $effectiveMonthly/mo)"
                                else -> periodLabel
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textSecondary
                        )
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    StatusMiniChip(spec.bpEarnRateLabel, AccentEmerald)
                    StatusMiniChip(spec.thinkingSupportLabel, accent)
                }

                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    spec.highlights.forEach { bullet ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.CheckCircle,
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = bullet,
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textPrimary
                            )
                        }
                    }
                }

                if (plan.id != PlanTier.FREE.id) {
                    Button(
                        onClick = {
                            if (!isSignedIn) onSignInClick()
                            else onToggleCheckout(plan.id)
                        },
                        enabled = !isCurrent && publicConfig.enabledPaymentProviders.isNotEmpty(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = accent,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("select_plan_${plan.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.WorkspacePremium,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            when {
                                isCurrent -> "Current Active Plan"
                                !isSignedIn -> "Sign in to Upgrade"
                                isCheckoutOpen -> "Hide Checkout"
                                else -> "Upgrade to ${plan.name} • Rs. $discountedPrice"
                            }
                        )
                    }

                    AnimatedVisibility(
                        visible = isCheckoutOpen,
                        enter = fadeIn() + expandVertically(),
                        exit = fadeOut() + shrinkVertically()
                    ) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = palette.elevatedBg,
                            border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = "Checkout: ${plan.name} (${if (yearlyBilling) "Yearly" else "Monthly"})",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.textPrimary
                                )
                                if (selectedVoucher != null) {
                                    Text(
                                        text = "Voucher ${selectedVoucher.code} applied (-Rs. ${selectedVoucher.discountPkr}) → Total Rs. $discountedPrice",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = AccentEmerald,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                                Text(
                                    text = "Select Payment Method",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = palette.textSecondary
                                )
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(publicConfig.enabledPaymentProviders) { provider ->
                                        FilterChip(
                                            selected = selectedProvider == provider,
                                            onClick = { onSelectProvider(provider) },
                                            label = { Text(provider.replaceFirstChar { it.uppercase() }) }
                                        )
                                    }
                                }
                                OutlinedTextField(
                                    value = referenceNote,
                                    onValueChange = onReferenceNoteChange,
                                    label = { Text("Transaction ID / reference note (optional)") },
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("payment_reference_input_${plan.id}")
                                )
                                Button(
                                    onClick = { onSubmitPayment(plan, basePrice) },
                                    colors = ButtonDefaults.buttonColors(containerColor = AccentEmerald),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("confirm_payment_${plan.id}")
                                ) {
                                    Text("Submit ${selectedProvider.uppercase()} Request (Rs. $discountedPrice)")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Plan Comparison Matrix
    PlanComparisonCard(enabledPlans = enabledPlans)

    // Recent Payment Requests
    if (payments.isNotEmpty()) {
        Text(
            text = "Your Payment Requests",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = palette.textPrimary
        )
        payments.take(5).forEach { pay ->
            val statusColor = when (pay.status) {
                "verified" -> AccentEmerald
                "rejected" -> AccentRose
                else -> AccentBlue
            }
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = palette.secondaryBg,
                border = BorderStroke(1.dp, palette.border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${pay.planId.uppercase()} (${pay.billingCycle}) • ${pay.provider.uppercase()}",
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.textPrimary
                        )
                        Text(
                            text = "Rs. ${pay.amountPkr}" + (pay.referenceNote?.takeIf { it.isNotBlank() }?.let { " • $it" } ?: ""),
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    StatusMiniChip(pay.status.replace("_", " ").uppercase(), statusColor)
                }
            }
        }
    }
}

@Composable
private fun PlanComparisonCard(enabledPlans: List<SubscriptionPlan>) {
    val palette = LocalMmcColors.current
    val freePlan = enabledPlans.firstOrNull { it.id == PlanTier.FREE.id }
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = palette.secondaryBg,
        border = BorderStroke(1.dp, palette.border),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("plans_comparison_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = stringResource(R.string.plans_compare_title),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = palette.textPrimary
            )
            ComparisonRow("Feature", "Starter", "Pro", "MMC+ Ultra", isHeader = true)
            HorizontalDivider(color = palette.border)
            ComparisonRow("Assistants", "FRIDAY", "All 4", "All 4")
            ComparisonRow(
                "Questions",
                freePlan?.let { if (it.questionLimit < 0) "Unlimited" else "${it.questionLimit}/hr" } ?: "100/hr",
                "Unlimited",
                "Unlimited"
            )
            ComparisonRow(
                "BIGAPPLE Art",
                freePlan?.let { if (it.freeImagesEnabled) "${it.imageLimit}/hr" else "Locked" } ?: "1/hr",
                "Unlimited",
                "Unlimited"
            )
            ComparisonRow("BP Rate", "8/min", "10/min", "16/min")
            ComparisonRow("Routing", "Standard", "Fast", "Priority")
        }
    }
}

@Composable
private fun ComparisonRow(
    feature: String,
    freeVal: String,
    proVal: String,
    plusVal: String,
    isHeader: Boolean = false
) {
    val palette = LocalMmcColors.current
    val weight = if (isHeader) FontWeight.Bold else FontWeight.Medium
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = feature,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = weight,
            color = if (isHeader) palette.textSecondary else palette.textPrimary,
            modifier = Modifier.weight(1.3f)
        )
        Text(
            text = freeVal,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = weight,
            color = if (isHeader) AccentEmerald else palette.textSecondary,
            modifier = Modifier.weight(0.9f)
        )
        Text(
            text = proVal,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = weight,
            color = if (isHeader) AccentBlue else palette.textPrimary,
            modifier = Modifier.weight(0.9f)
        )
        Text(
            text = plusVal,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = weight,
            color = if (isHeader) AccentPurple else AccentPurple,
            modifier = Modifier.weight(0.9f)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BoltExchangeTabContent(
    boltLedger: BoltPointsLedger,
    dashboardState: UsageDashboardState,
    wallet: BoltExchangeWallet,
    activeVouchers: List<BoltDiscountVoucher>,
    selectedCategory: BoltExchangeCategory?,
    onSelectCategory: (BoltExchangeCategory?) -> Unit,
    onRedeemReward: (BoltExchangeRewardId) -> Unit,
    onApplyVoucherToPlan: (BoltDiscountVoucher) -> Unit
) {
    val palette = LocalMmcColors.current
    val filteredRewards = remember(selectedCategory) {
        if (selectedCategory == null) BoltExchangeRewardId.entries
        else BoltExchangeRewardId.entries.filter { it.category == selectedCategory }
    }

    // Wallet Hero Card
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = Color.Transparent,
        border = BorderStroke(1.dp, AccentEmerald.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(
                Brush.horizontalGradient(
                    listOf(
                        AccentEmerald.copy(alpha = 0.16f),
                        AccentBlue.copy(alpha = 0.14f)
                    )
                )
            )
            .testTag("bp_exchange_wallet_hero")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.bp_exchange_title),
                        style = MaterialTheme.typography.labelLarge,
                        color = AccentEmerald,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "${boltLedger.totalPoints} BP",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = palette.textPrimary
                    )
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = palette.background.copy(alpha = 0.72f)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalAlignment = Alignment.End
                    ) {
                        Text(
                            text = "+${dashboardState.boltPointsToday} BP today",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = AccentEmerald
                        )
                        Text(
                            text = "${dashboardState.currentActiveSecondsProgress}/60s next min",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textSecondary
                        )
                    }
                }
            }
            LinearProgressIndicator(
                progress = { (dashboardState.currentActiveSecondsProgress / 60f).coerceIn(0f, 1f) },
                color = AccentEmerald,
                trackColor = palette.elevatedBg,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(RoundedCornerShape(4.dp))
            )
            Text(
                text = stringResource(R.string.bp_exchange_earn_hint),
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                StatusMiniChip("Bonus Qs: ${wallet.bonusQuestionsRemaining}", AccentBlue)
                StatusMiniChip("Bonus Images: ${wallet.bonusImagesRemaining}", AccentPurple)
                StatusMiniChip("Active Vouchers: ${activeVouchers.size}", AccentAmber)
            }
        }
    }

    // Active Perks & Unused Vouchers
    if (wallet.hasAnyActivePassOrBoost()) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = palette.secondaryBg,
            border = BorderStroke(1.dp, palette.border),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("bp_active_perks_card")
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = stringResource(R.string.bp_exchange_wallet_perks_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = palette.textPrimary
                )
                if (wallet.hasActiveAllAccessPass()) {
                    ActivePerkRow(
                        title = "PRO All-Access 24h Pass",
                        detail = PlanCatalogHelper.formatRemainingDuration(wallet.allAccessPassExpiresAtMs),
                        accent = AccentEmerald
                    )
                }
                if (wallet.boltPassExpiresAtMs > System.currentTimeMillis()) {
                    ActivePerkRow(
                        title = "MMC BOLT 24h Pass",
                        detail = PlanCatalogHelper.formatRemainingDuration(wallet.boltPassExpiresAtMs),
                        accent = AccentBlue
                    )
                }
                if (wallet.codderPassExpiresAtMs > System.currentTimeMillis()) {
                    ActivePerkRow(
                        title = "CODDER Studio 24h Pass",
                        detail = PlanCatalogHelper.formatRemainingDuration(wallet.codderPassExpiresAtMs),
                        accent = AccentPurple
                    )
                }
                activeVouchers.forEach { voucher ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.ConfirmationNumber,
                                contentDescription = null,
                                tint = AccentAmber,
                                modifier = Modifier.size(18.dp)
                            )
                            Column {
                                Text(
                                    text = voucher.code,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = palette.textPrimary
                                )
                                Text(
                                    text = "Rs. ${voucher.discountPkr} OFF plan upgrade",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = AccentEmerald
                                )
                            }
                        }
                        TextButton(
                            onClick = { onApplyVoucherToPlan(voucher) },
                            modifier = Modifier.testTag("apply_voucher_${voucher.id}")
                        ) {
                            Text("Apply to Plan", color = AccentBlue, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }

    // Category Filter Chips
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            FilterChip(
                selected = selectedCategory == null,
                onClick = { onSelectCategory(null) },
                label = { Text("All Rewards") },
                modifier = Modifier.testTag("bp_category_all")
            )
        }
        items(BoltExchangeCategory.entries) { category ->
            FilterChip(
                selected = selectedCategory == category,
                onClick = {
                    onSelectCategory(if (selectedCategory == category) null else category)
                },
                label = { Text(category.label) },
                modifier = Modifier.testTag("bp_category_${category.name.lowercase()}")
            )
        }
    }

    // Reward Catalog Cards
    filteredRewards.forEach { reward ->
        val canAfford = boltLedger.totalPoints >= reward.costBp
        val isPassActive = when (reward) {
            BoltExchangeRewardId.MMC_BOLT_PASS_24H -> wallet.hasActiveBoltPass()
            BoltExchangeRewardId.CODDER_PASS_24H -> wallet.hasActiveCodderPass()
            BoltExchangeRewardId.ALL_ACCESS_PASS_24H -> wallet.hasActiveAllAccessPass()
            else -> false
        }
        val accent = when (reward.category) {
            BoltExchangeCategory.BOOST -> AccentBlue
            BoltExchangeCategory.IMAGE_PACK -> AccentPurple
            BoltExchangeCategory.TRIAL_PASS -> AccentEmerald
            BoltExchangeCategory.VOUCHER -> AccentAmber
        }
        val icon = when (reward.category) {
            BoltExchangeCategory.BOOST -> Icons.Outlined.AutoAwesome
            BoltExchangeCategory.IMAGE_PACK -> Icons.Outlined.Image
            BoltExchangeCategory.TRIAL_PASS -> Icons.Outlined.Timer
            BoltExchangeCategory.VOUCHER -> Icons.Outlined.ConfirmationNumber
        }

        Surface(
            shape = RoundedCornerShape(16.dp),
            color = palette.secondaryBg,
            border = BorderStroke(
                width = 1.dp,
                color = if (isPassActive) AccentEmerald.copy(alpha = 0.6f) else palette.border
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("bp_reward_card_${reward.id}")
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top,
                        modifier = Modifier.weight(1f)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = accent.copy(alpha = 0.16f)
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier
                                    .padding(9.dp)
                                    .size(20.dp)
                            )
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                StatusMiniChip(reward.category.label, accent)
                                if (reward.badgeText.isNotBlank()) {
                                    StatusMiniChip(reward.badgeText, AccentEmerald)
                                }
                                if (isPassActive) {
                                    StatusMiniChip("ACTIVE", AccentEmerald)
                                }
                            }
                            Text(
                                text = reward.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = palette.textPrimary
                            )
                            Text(
                                text = reward.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${reward.costBp} BP",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (canAfford) AccentEmerald else palette.textSecondary
                    )
                    Button(
                        onClick = { onRedeemReward(reward) },
                        enabled = canAfford,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = accent,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .minimumInteractiveComponentSize()
                            .testTag("bp_redeem_${reward.id}")
                    ) {
                        Text(
                            text = if (canAfford) {
                                stringResource(R.string.bp_exchange_redeem_action)
                            } else {
                                stringResource(
                                    R.string.bp_exchange_need_more,
                                    (reward.costBp - boltLedger.totalPoints).coerceAtLeast(1)
                                )
                            }
                        )
                    }
                }
            }
        }
    }

    // Recent Exchanges History
    if (wallet.redemptionHistory.isNotEmpty()) {
        Text(
            text = stringResource(R.string.bp_exchange_history_title),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = palette.textPrimary
        )
        val dateFmt = remember { SimpleDateFormat("MMM d, h:mm a", Locale.getDefault()) }
        wallet.redemptionHistory.take(10).forEach { entry ->
            RedemptionHistoryRow(entry = entry, dateFmt = dateFmt)
        }
    }
}

@Composable
private fun ActivePerkRow(title: String, detail: String, accent: Color) {
    val palette = LocalMmcColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            color = palette.textPrimary
        )
        StatusMiniChip(detail, accent)
    }
}

@Composable
private fun RedemptionHistoryRow(entry: BoltExchangeHistoryItem, dateFmt: SimpleDateFormat) {
    val palette = LocalMmcColors.current
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = palette.secondaryBg,
        border = BorderStroke(1.dp, palette.border),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = entry.title,
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.textPrimary
                )
                Text(
                    text = "${entry.detail} • ${dateFmt.format(Date(entry.redeemedAtMs))}",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
            }
            Spacer(Modifier.width(8.dp))
            Text(
                text = "-${entry.costBp} BP",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = AccentEmerald
            )
        }
    }
}

@Composable
private fun StatusMiniChip(text: String, accent: Color) {
    Surface(
        shape = RoundedCornerShape(7.dp),
        color = accent.copy(alpha = 0.16f)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = accent,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
        )
    }
}
