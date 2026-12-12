package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.firebase.MmcBoltRepository
import com.example.data.firebase.onGoogleSignInClicked
import com.example.domain.model.AuthDialogReason
import com.example.domain.model.PlanTier
import com.example.domain.model.SubscriptionPlan
import com.example.ui.components.MmcBoltLogoMark
import com.example.ui.components.ModalStatusBanner
import com.example.ui.theme.AccentBlue
import com.example.ui.theme.AccentPurple
import com.example.ui.theme.LocalMmcColors
import com.example.ui.viewmodel.MmcBoltViewModel

@Composable
fun AuthRequiredDialog(
    reason: AuthDialogReason,
    onDismiss: () -> Unit,
    onAuthSuccess: () -> Unit
) {
    val palette = LocalMmcColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    var isLoading by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }

    val title = when (reason) {
        AuthDialogReason.BigAppleRequiresAccount -> "Sign in for BIGAPPLE Image Studio"
        is AuthDialogReason.LockedAssistant -> "Sign in to unlock ${reason.assistant.displayName}"
        AuthDialogReason.CloudHistorySync -> "Sync your conversations"
        AuthDialogReason.ShareRequiresAccount -> "Sign in to share public links"
        AuthDialogReason.GeneralSignIn -> "Sign in to MMC BOLT"
    }

    val description = when (reason) {
        AuthDialogReason.BigAppleRequiresAccount ->
            "AI image creation and editing with BIGAPPLE requires a registered MMC BOLT account. Sign in with Google to save your creations and access subscription plans."
        is AuthDialogReason.LockedAssistant ->
            "Sign in with Google to sync your conversations and upgrade to PRO or MMC+ to access ${reason.assistant.displayName}."
        AuthDialogReason.ShareRequiresAccount ->
            "Sign in with Google to generate, manage, and revoke public conversation share links."
        else ->
            "Sign in with Google to save cloud conversation history, manage subscriptions, and unlock all MMC BOLT assistants."
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.background,
        icon = { MmcBoltLogoMark(size = 44.dp) },
        title = {
            Text(title, style = MaterialTheme.typography.titleLarge, color = palette.textPrimary)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(description, style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)
                errorText?.let { err ->
                    Text(err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    isLoading = true
                    errorText = null
                    onGoogleSignInClicked(
                        context = context,
                        credentialManager = credentialManager,
                        onAuthSuccess = {
                            isLoading = false
                            onAuthSuccess()
                        },
                        onAuthError = { msg ->
                            isLoading = false
                            errorText = msg
                        },
                        scope = scope,
                        onAuthCancelled = { isLoading = false }
                    )
                },
                enabled = !isLoading,
                colors = ButtonDefaults.buttonColors(containerColor = AccentBlue),
                modifier = Modifier.testTag("google_sign_in_button")
            ) {
                if (isLoading) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White)
                    Spacer(Modifier.width(8.dp))
                }
                Text("Sign in with Google")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Continue as Guest")
            }
        }
    )
}


@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AdminDashboardSheet(
    viewModel: MmcBoltViewModel,
    onDismiss: () -> Unit
) {
    val palette = LocalMmcColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val users by viewModel.adminUsers.collectAsStateWithLifecycle()
    val plans by viewModel.plans.collectAsStateWithLifecycle()
    val payments by viewModel.adminPayments.collectAsStateWithLifecycle()
    val usageLogs by viewModel.adminUsageLogs.collectAsStateWithLifecycle()
    val aiConfig by viewModel.adminAiConfig.collectAsStateWithLifecycle()
    val publicConfig by viewModel.publicConfig.collectAsStateWithLifecycle()
    val auditLogs by viewModel.adminAuditLogs.collectAsStateWithLifecycle()
    val feedbackItems by viewModel.adminFeedback.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("Overview", "Users", "Plans", "AI Routing", "Platform", "Audit")

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = palette.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.88f)
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("MMC BOLT Admin Console", style = MaterialTheme.typography.titleLarge, color = AccentPurple)
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close admin", tint = palette.textSecondary)
                }
            }

            ModalStatusBanner(message = statusBanner, onDismiss = viewModel::clearBanner)

            ScrollableTabRow(
                selectedTabIndex = selectedTab,
                containerColor = palette.secondaryBg,
                contentColor = AccentPurple,
                edgePadding = 4.dp
            ) {
                tabs.forEachIndexed { idx, label ->
                    Tab(
                        selected = selectedTab == idx,
                        onClick = { selectedTab = idx },
                        text = { Text(label) }
                    )
                }
            }

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when (selectedTab) {
                0 -> { // Overview
                    val freeCount = users.count { it.planId == PlanTier.FREE.id }
                    val proCount = users.count { it.planId == PlanTier.PRO.id }
                    val plusCount = users.count { it.planId == PlanTier.MMC_PLUS.id }
                    val totalQ = usageLogs.count { it.requestType == "chat" && it.status == "completed" }
                    val totalImg = usageLogs.count { it.requestType == "image" && it.status == "completed" }
                    val verifiedRevenue = payments.filter { it.status == "verified" }.sumOf { it.amountPkr }
                    val thumbsUpCount = feedbackItems.count { it.rating == "up" }
                    val thumbsDownCount = feedbackItems.count { it.rating == "down" }

                    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        item {
                            AdminStatCard("Total Users", "${users.size} (Free: $freeCount • PRO: $proCount • MMC+: $plusCount)")
                        }
                        item {
                            AdminStatCard("Recent Completed Usage", "Questions: $totalQ • Images: $totalImg")
                        }
                        item {
                            AdminStatCard("Response Feedback", "Thumbs Up: $thumbsUpCount • Thumbs Down: $thumbsDownCount")
                        }
                        item {
                            AdminStatCard("Verified Revenue", "Rs. $verifiedRevenue (${payments.count { it.status == "pending_verification" }} pending)")
                        }
                        items(usageLogs.take(10), key = { it.id }) { log ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = palette.secondaryBg,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("${log.assistantId} (${log.requestType})", style = MaterialTheme.typography.bodySmall, color = palette.textPrimary)
                                    Text(log.status.uppercase(), style = MaterialTheme.typography.labelSmall, color = AccentBlue)
                                }
                            }
                        }
                    }
                }

                1 -> { // Users
                    var userQuery by remember { mutableStateOf("") }
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = userQuery,
                            onValueChange = { userQuery = it },
                            label = { Text("Search users by name or email") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            val filtered = users.filter {
                                userQuery.isBlank() ||
                                    it.displayName.contains(userQuery, true) ||
                                    (it.email ?: "").contains(userQuery, true)
                            }
                            items(filtered, key = { it.userId }) { user ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = palette.secondaryBg,
                                    border = BorderStroke(1.dp, palette.border),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text("${user.displayName} (${user.email ?: "No email"})", style = MaterialTheme.typography.titleSmall, color = palette.textPrimary)
                                        Text("Plan: ${user.planId.uppercase()} • Banned: ${user.banned}", style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            PlanTier.entries.forEach { tier ->
                                                FilterChip(
                                                    selected = user.planId == tier.id,
                                                    onClick = { viewModel.adminUpdateUser(user.userId, tier.id, null) },
                                                    label = { Text(tier.displayName) }
                                                )
                                            }
                                            OutlinedButton(
                                                onClick = { viewModel.adminUpdateUser(user.userId, null, !user.banned) }
                                            ) {
                                                Text(if (user.banned) "Unban" else "Ban")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                2 -> { // Plans & Pricing
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(plans, key = { it.id }) { plan ->
                            EditablePlanCard(plan = plan, onSave = viewModel::adminSavePlan)
                        }
                    }
                }

                3 -> { // AI Routing
                    var gen by remember(aiConfig.generalModelId) { mutableStateOf(aiConfig.generalModelId) }
                    var fri by remember(aiConfig.fridayModelId) { mutableStateOf(aiConfig.fridayModelId) }
                    var cod by remember(aiConfig.codderModelId) { mutableStateOf(aiConfig.codderModelId) }
                    var img by remember(aiConfig.imageModelId) { mutableStateOf(aiConfig.imageModelId) }
                    var fb by remember(aiConfig.fallbackModelId) { mutableStateOf(aiConfig.fallbackModelId) }

                    Column(
                        modifier = Modifier.verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Internal Assistant Model Routing (Admin-Only)", style = MaterialTheme.typography.titleSmall, color = palette.textPrimary)
                        OutlinedTextField(value = gen, onValueChange = { gen = it }, label = { Text("MMC BOLT Model ID") }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = fri, onValueChange = { fri = it }, label = { Text("FRIDAY Model ID") }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = cod, onValueChange = { cod = it }, label = { Text("CODDER Model ID") }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = img, onValueChange = { img = it }, label = { Text("BIGAPPLE Image Model ID") }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = fb, onValueChange = { fb = it }, label = { Text("Fallback Model ID") }, modifier = Modifier.fillMaxWidth())
                        Button(
                            onClick = {
                                viewModel.adminSaveAiConfig(
                                    aiConfig.copy(
                                        generalModelId = gen,
                                        fridayModelId = fri,
                                        codderModelId = cod,
                                        imageModelId = img,
                                        fallbackModelId = fb
                                    )
                                )
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = AccentPurple),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Save AI Routing")
                        }
                    }
                }

                4 -> { // Platform & Payments
                    var siteName by remember(publicConfig.platformName) { mutableStateOf(publicConfig.platformName) }
                    var tagline by remember(publicConfig.tagline) { mutableStateOf(publicConfig.tagline) }
                    var banner by remember(publicConfig.announcementBanner) { mutableStateOf(publicConfig.announcementBanner) }
                    var maintenance by remember(publicConfig.maintenanceMode) { mutableStateOf(publicConfig.maintenanceMode) }

                    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        item {
                            OutlinedTextField(value = siteName, onValueChange = { siteName = it }, label = { Text("Platform Name") }, modifier = Modifier.fillMaxWidth())
                        }
                        item {
                            OutlinedTextField(value = tagline, onValueChange = { tagline = it }, label = { Text("Tagline") }, modifier = Modifier.fillMaxWidth())
                        }
                        item {
                            OutlinedTextField(value = banner, onValueChange = { banner = it }, label = { Text("Announcement Banner") }, modifier = Modifier.fillMaxWidth())
                        }
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Maintenance Mode", color = palette.textPrimary)
                                Switch(checked = maintenance, onCheckedChange = { maintenance = it })
                            }
                        }
                        item {
                            Button(
                                onClick = {
                                    viewModel.adminSavePublicConfig(
                                        publicConfig.copy(
                                            platformName = siteName,
                                            tagline = tagline,
                                            announcementBanner = banner,
                                            maintenanceMode = maintenance
                                        )
                                    )
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Save Platform Settings")
                            }
                        }
                        item {
                            Text("Pending & Recent Payments", style = MaterialTheme.typography.titleSmall, color = palette.textPrimary)
                        }
                        items(payments, key = { it.id }) { pay ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = palette.secondaryBg,
                                border = BorderStroke(1.dp, palette.border),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text("${pay.planId.uppercase()} • ${pay.provider.uppercase()} • Rs. ${pay.amountPkr}", style = MaterialTheme.typography.labelLarge, color = palette.textPrimary)
                                    Text("Status: ${pay.status} • Ref: ${pay.referenceNote ?: "None"}", style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
                                    if (pay.status == "pending_verification") {
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Button(onClick = { viewModel.adminVerifyPayment(pay, "verified") }) {
                                                Text("Verify & Activate")
                                            }
                                            OutlinedButton(onClick = { viewModel.adminVerifyPayment(pay, "rejected") }) {
                                                Text("Reject")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                else -> { // Audit Logs
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(auditLogs, key = { it.id }) { log ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = palette.secondaryBg,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text("${log.action} -> ${log.targetId}", style = MaterialTheme.typography.labelLarge, color = palette.textPrimary)
                                    Text("${log.adminEmail}: ${log.details}", style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
                                }
                            }
                        }
                    }
                }
            }
            }
        }
    }
}

@Composable
private fun AdminStatCard(label: String, value: String) {
    val palette = LocalMmcColors.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = palette.secondaryBg,
        border = BorderStroke(1.dp, palette.border),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
            Spacer(Modifier.height(4.dp))
            Text(value, style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
        }
    }
}

@Composable
private fun EditablePlanCard(
    plan: SubscriptionPlan,
    onSave: (SubscriptionPlan) -> Unit
) {
    val palette = LocalMmcColors.current
    var monthly by remember(plan.monthlyPricePkr) { mutableStateOf(plan.monthlyPricePkr.toString()) }
    var yearly by remember(plan.yearlyPricePkr) { mutableStateOf(plan.yearlyPricePkr.toString()) }
    var qLimit by remember(plan.questionLimit) { mutableStateOf(plan.questionLimit.toString()) }
    var iLimit by remember(plan.imageLimit) { mutableStateOf(plan.imageLimit.toString()) }
    var freeImg by remember(plan.freeImagesEnabled) { mutableStateOf(plan.freeImagesEnabled) }
    var enabled by remember(plan.enabled) { mutableStateOf(plan.enabled) }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = palette.secondaryBg,
        border = BorderStroke(1.dp, palette.border),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(plan.name, style = MaterialTheme.typography.titleMedium, color = AccentBlue)
                Switch(checked = enabled, onCheckedChange = { enabled = it })
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = monthly,
                    onValueChange = { monthly = it },
                    label = { Text("Monthly PKR") },
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = yearly,
                    onValueChange = { yearly = it },
                    label = { Text("Yearly PKR") },
                    modifier = Modifier.weight(1f)
                )
            }
            val isUnlimitedPro = plan.id == PlanTier.PRO.id
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = if (isUnlimitedPro) "-1 (Unlimited)" else qLimit,
                    onValueChange = { qLimit = it },
                    readOnly = isUnlimitedPro,
                    label = { Text("Q Limit (-1 unlim)") },
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = if (isUnlimitedPro) "-1 (Unlimited)" else iLimit,
                    onValueChange = { iLimit = it },
                    readOnly = isUnlimitedPro,
                    label = { Text("Img Limit (-1 unlim)") },
                    modifier = Modifier.weight(1f)
                )
            }
            if (isUnlimitedPro) {
                Text(
                    "PRO plan has all limits removed (Everything Unlimited).",
                    style = MaterialTheme.typography.bodySmall,
                    color = AccentBlue
                )
            }
            if (plan.id == PlanTier.FREE.id) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Enable Free Image Allowance (1/hr)", style = MaterialTheme.typography.bodySmall, color = palette.textPrimary)
                    Switch(checked = freeImg, onCheckedChange = { freeImg = it })
                }
            }
            Button(
                onClick = {
                    val parsedQ = (qLimit.toLongOrNull() ?: plan.questionLimit).coerceAtLeast(-1L)
                    val parsedI = (iLimit.toLongOrNull() ?: plan.imageLimit).coerceAtLeast(-1L)
                    val parsedMonthly = (monthly.toLongOrNull() ?: plan.monthlyPricePkr).coerceAtLeast(0L)
                    val parsedYearly = (yearly.toLongOrNull() ?: plan.yearlyPricePkr).coerceAtLeast(0L)
                    onSave(
                        MmcBoltRepository.normalizePlan(
                            plan.copy(
                                monthlyPricePkr = parsedMonthly,
                                yearlyPricePkr = parsedYearly,
                                questionLimit = parsedQ,
                                questionWindow = if (parsedQ < 0) "unlimited" else if (plan.questionWindow == "unlimited") "daily" else plan.questionWindow,
                                imageLimit = parsedI,
                                imageWindow = if (parsedI < 0) "unlimited" else if (plan.imageWindow == "unlimited") "daily" else plan.imageWindow,
                                freeImagesEnabled = freeImg,
                                enabled = enabled
                            )
                        )
                    )
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Save ${plan.name}")
            }
        }
    }
}
