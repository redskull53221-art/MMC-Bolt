package com.example.ui.screens

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.domain.model.AuthDialogReason
import com.example.domain.model.LocalHistoryRetention
import com.example.domain.model.ThemeMode
import com.example.ui.components.CloudSyncSettingsCard
import com.example.ui.components.ModalStatusBanner
import com.example.ui.components.ProfileStreakCard
import com.example.ui.components.ThemeAppearancePreviewCard
import com.example.ui.components.ThemeModeSegmentedToggle
import com.example.ui.theme.AccentAmber
import com.example.ui.theme.AccentBlue
import com.example.ui.theme.AccentEmerald
import com.example.ui.theme.AccentPurple
import com.example.ui.theme.LocalMmcColors
import com.example.ui.viewmodel.ActiveModal
import com.example.ui.viewmodel.MmcBoltViewModel
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    viewModel: MmcBoltViewModel,
    onSignOut: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val palette = LocalMmcColors.current
    val haptic = LocalHapticFeedback.current
    val systemDark = isSystemInDarkTheme()

    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    val dynamicColorEnabled by viewModel.dynamicColorEnabled.collectAsStateWithLifecycle()
    val isDynamicColorSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val language by viewModel.language.collectAsStateWithLifecycle()
    val notificationsEnabled by viewModel.notificationsEnabled.collectAsStateWithLifecycle()
    val autoScrollEnabled by viewModel.autoScrollEnabled.collectAsStateWithLifecycle()
    val handsFreeVoiceSend by viewModel.handsFreeVoiceSend.collectAsStateWithLifecycle()
    val autoReadAloud by viewModel.autoReadAloud.collectAsStateWithLifecycle()
    val ttsSpeechRate by viewModel.ttsSpeechRate.collectAsStateWithLifecycle()
    val voicePreferAudioRecording by viewModel.voicePreferAudioRecording.collectAsStateWithLifecycle()
    val thinkingModeEnabled by viewModel.thinkingModeEnabled.collectAsStateWithLifecycle()

    val saveChatHistoryLocally by viewModel.saveChatHistoryLocally.collectAsStateWithLifecycle()
    val saveMediaAttachmentsLocally by viewModel.saveMediaAttachmentsLocally.collectAsStateWithLifecycle()
    val localHistoryRetentionDays by viewModel.localHistoryRetentionDays.collectAsStateWithLifecycle()
    val cloudSyncEnabled by viewModel.cloudSyncEnabled.collectAsStateWithLifecycle()
    val lastCloudSyncMs by viewModel.lastCloudSyncMs.collectAsStateWithLifecycle()
    val cloudSyncStatus by viewModel.cloudSyncStatus.collectAsStateWithLifecycle()

    val conversations by viewModel.conversations.collectAsStateWithLifecycle()
    val localMessageCount by viewModel.localMessageCount.collectAsStateWithLifecycle()
    val localMediaCacheBytes by viewModel.localMediaCacheBytes.collectAsStateWithLifecycle()
    val bigAppleGallery by viewModel.bigAppleGallery.collectAsStateWithLifecycle()

    val userProfile by viewModel.userProfile.collectAsStateWithLifecycle()
    val usageSummary by viewModel.usageSummary.collectAsStateWithLifecycle()
    val boltPointsLedger by viewModel.boltPointsLedger.collectAsStateWithLifecycle()
    val streakSummary by viewModel.streakSummary.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()

    val isSignedIn = !viewModel.currentUserId.isNullOrBlank()
    val isEffectiveDark = ThemeMode.resolveIsDark(themeMode, systemDark)
    val formattedMediaSize = remember(localMediaCacheBytes) { formatStorageBytes(localMediaCacheBytes) }

    var displayNameInput by remember(userProfile?.displayName) {
        mutableStateOf(userProfile?.displayName ?: "")
    }
    var showClearChatsConfirm by remember { mutableStateOf(false) }
    var showClearMediaConfirm by remember { mutableStateOf(false) }

    Surface(
        modifier = modifier.fillMaxSize(),
        color = palette.background
    ) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = palette.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            text = stringResource(R.string.settings_title),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.textPrimary
                        )
                    },
                    navigationIcon = {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("settings_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = stringResource(R.string.settings_back_cd),
                                tint = palette.textPrimary
                            )
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                viewModel.toggleTheme(isEffectiveDark)
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("settings_topbar_theme_toggle")
                        ) {
                            Crossfade(targetState = isEffectiveDark, label = "settingsTopThemeIcon") { dark ->
                                Icon(
                                    imageVector = if (dark) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                                    contentDescription = stringResource(
                                        if (dark) R.string.theme_switch_to_light else R.string.theme_switch_to_dark
                                    ),
                                    tint = if (dark) AccentAmber else AccentPurple
                                )
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = palette.background,
                        scrolledContainerColor = palette.secondaryBg
                    )
                )
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .imePadding(),
                contentAlignment = Alignment.TopCenter
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 680.dp)
                        .verticalScroll(rememberScrollState())
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    ModalStatusBanner(message = statusBanner, onDismiss = viewModel::clearBanner)

                    // 1. Appearance & Dark/Light Mode (DataStore)
                    SettingsSectionCard(
                        icon = Icons.Outlined.Palette,
                        iconTint = AccentPurple,
                        title = stringResource(R.string.settings_appearance_section),
                        badgeText = "DataStore"
                    ) {
                        ThemeAppearancePreviewCard(isEffectiveDark = isEffectiveDark)

                        SettingsSwitchRow(
                            title = stringResource(R.string.settings_dark_mode_title),
                            description = stringResource(
                                if (isEffectiveDark) R.string.settings_dark_mode_on_desc
                                else R.string.settings_dark_mode_off_desc
                            ),
                            checked = isEffectiveDark,
                            onCheckedChange = { wantDark ->
                                viewModel.setThemeMode(if (wantDark) ThemeMode.DARK else ThemeMode.LIGHT)
                            },
                            testTag = "settings_dark_mode_switch"
                        )

                        ThemeModeSegmentedToggle(
                            selectedMode = themeMode,
                            onSelectMode = viewModel::setThemeMode
                        )

                        HorizontalDivider(color = palette.border)

                        SettingsSwitchRow(
                            title = stringResource(R.string.dynamic_color_title),
                            description = stringResource(
                                if (isDynamicColorSupported) R.string.dynamic_color_desc_supported
                                else R.string.dynamic_color_desc_unsupported
                            ),
                            checked = dynamicColorEnabled && isDynamicColorSupported,
                            enabled = isDynamicColorSupported,
                            onCheckedChange = viewModel::setDynamicColorEnabled,
                            testTag = "dynamic_color_switch"
                        )
                    }

                    // 1b. Cloud Sync (Firestore)
                    CloudSyncSettingsCard(
                        isSignedIn = isSignedIn,
                        cloudSyncEnabled = cloudSyncEnabled,
                        status = cloudSyncStatus,
                        lastSyncedMs = lastCloudSyncMs,
                        onToggleCloudSync = viewModel::setCloudSyncEnabled,
                        onSyncNow = { viewModel.syncChatHistoryNow(showBanner = true) },
                        onSignInClick = {
                            onBack()
                            viewModel.showAuthDialog(AuthDialogReason.CloudHistorySync)
                        }
                    )

                    // 2. Data & Storage Preferences (DataStore + Room + Local Cache)
                    SettingsSectionCard(
                        icon = Icons.Outlined.Storage,
                        iconTint = AccentEmerald,
                        title = stringResource(R.string.settings_storage_section),
                        subtitle = stringResource(R.string.settings_storage_subtitle),
                        badgeText = if (saveChatHistoryLocally) "Local Active" else "Session Only"
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            StorageStatChip(
                                label = stringResource(R.string.settings_storage_chats_stat),
                                value = conversations.size.toString(),
                                modifier = Modifier.weight(1f)
                            )
                            StorageStatChip(
                                label = stringResource(R.string.settings_storage_messages_stat),
                                value = localMessageCount.toString(),
                                modifier = Modifier.weight(1f)
                            )
                            StorageStatChip(
                                label = stringResource(R.string.settings_storage_media_stat),
                                value = formattedMediaSize,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        SettingsSwitchRow(
                            title = stringResource(R.string.settings_save_history_title),
                            description = stringResource(R.string.settings_save_history_desc),
                            checked = saveChatHistoryLocally,
                            onCheckedChange = viewModel::setSaveChatHistoryLocally,
                            testTag = "save_chat_history_switch"
                        )

                        SettingsSwitchRow(
                            title = stringResource(R.string.settings_save_media_title),
                            description = stringResource(R.string.settings_save_media_desc),
                            checked = saveMediaAttachmentsLocally,
                            onCheckedChange = viewModel::setSaveMediaAttachmentsLocally,
                            testTag = "save_media_locally_switch"
                        )

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = stringResource(R.string.settings_retention_title),
                                style = MaterialTheme.typography.labelLarge,
                                color = palette.textPrimary
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                LocalHistoryRetention.entries.forEach { option ->
                                    FilterChip(
                                        selected = localHistoryRetentionDays == option.days,
                                        enabled = saveChatHistoryLocally,
                                        onClick = { viewModel.setLocalHistoryRetentionDays(option.days) },
                                        label = { Text(option.label) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = AccentEmerald.copy(alpha = 0.2f),
                                            selectedLabelColor = AccentEmerald
                                        ),
                                        modifier = Modifier.testTag("retention_chip_${option.days}")
                                    )
                                }
                            }
                        }

                        HorizontalDivider(color = palette.border)

                        FilledTonalButton(
                            onClick = { viewModel.showModal(ActiveModal.ConversationHistory) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .testTag("settings_view_saved_sessions_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.History,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.settings_view_saved_sessions, conversations.size),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        OutlinedButton(
                            onClick = { showClearChatsConfirm = true },
                            enabled = conversations.isNotEmpty() || localMessageCount > 0,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = MaterialTheme.colorScheme.error
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .testTag("clear_local_chats_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteOutline,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.settings_clear_chats_button),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        OutlinedButton(
                            onClick = { showClearMediaConfirm = true },
                            enabled = localMediaCacheBytes > 0L || bigAppleGallery.isNotEmpty(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .testTag("clear_media_cache_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.PhotoLibrary,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.settings_clear_media_button),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        OutlinedButton(
                            onClick = viewModel::resetLocalSettings,
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .testTag("reset_settings_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.RestartAlt,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.settings_reset_defaults))
                        }
                    }

                    // 3. Assistant Behavior & Language (DataStore)
                    SettingsSectionCard(
                        icon = Icons.Outlined.Tune,
                        iconTint = AccentBlue,
                        title = stringResource(R.string.settings_assistant_section)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Language",
                                style = MaterialTheme.typography.labelLarge,
                                color = palette.textPrimary
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(
                                    selected = language == "en",
                                    onClick = { viewModel.setLanguage("en") },
                                    label = { Text("English") },
                                    modifier = Modifier.testTag("language_chip_en")
                                )
                                FilterChip(
                                    selected = language == "ur",
                                    onClick = { viewModel.setLanguage("ur") },
                                    label = { Text("Urdu / Bilingual") },
                                    modifier = Modifier.testTag("language_chip_ur")
                                )
                            }
                        }

                        HorizontalDivider(color = palette.border)

                        SettingsSwitchRow(
                            title = "Notifications & Alerts",
                            description = "Quota and plan status updates",
                            checked = notificationsEnabled,
                            onCheckedChange = viewModel::setNotificationsEnabled,
                            testTag = "notifications_switch"
                        )

                        SettingsSwitchRow(
                            title = stringResource(R.string.settings_auto_scroll_title),
                            description = stringResource(R.string.settings_auto_scroll_desc),
                            checked = autoScrollEnabled,
                            onCheckedChange = viewModel::setAutoScrollEnabled,
                            testTag = "auto_scroll_switch"
                        )

                        SettingsSwitchRow(
                            title = stringResource(R.string.settings_hands_free_title),
                            description = stringResource(R.string.settings_hands_free_desc),
                            checked = handsFreeVoiceSend,
                            onCheckedChange = viewModel::setHandsFreeVoiceSend,
                            testTag = "hands_free_voice_switch"
                        )

                        SettingsSwitchRow(
                            title = stringResource(R.string.settings_prefer_audio_rec_title),
                            description = stringResource(R.string.settings_prefer_audio_rec_desc),
                            checked = voicePreferAudioRecording,
                            onCheckedChange = viewModel::setVoicePreferAudioRecording,
                            testTag = "voice_audio_recording_switch"
                        )

                        SettingsSwitchRow(
                            title = stringResource(R.string.settings_thinking_mode_title),
                            description = stringResource(R.string.settings_thinking_mode_desc),
                            checked = thinkingModeEnabled,
                            onCheckedChange = viewModel::setThinkingModeEnabled,
                            testTag = "settings_thinking_mode_switch"
                        )

                        HorizontalDivider(color = palette.border)

                        SettingsSwitchRow(
                            title = stringResource(R.string.settings_tts_auto_read_title),
                            description = stringResource(R.string.settings_tts_auto_read_desc),
                            checked = autoReadAloud,
                            onCheckedChange = viewModel::setAutoReadAloud,
                            testTag = "auto_read_aloud_switch"
                        )

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = stringResource(R.string.settings_tts_speed_title),
                                style = MaterialTheme.typography.labelLarge,
                                color = palette.textPrimary
                            )
                            val rateOptions = remember {
                                listOf(
                                    0.85f to "0.85x",
                                    1.0f to "1.0x",
                                    1.15f to "1.15x",
                                    1.35f to "1.35x"
                                )
                            }
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                rateOptions.forEach { (rate, label) ->
                                    val selected = kotlin.math.abs(ttsSpeechRate - rate) < 0.05f
                                    FilterChip(
                                        selected = selected,
                                        onClick = { viewModel.setTtsSpeechRate(rate) },
                                        label = { Text(label) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = AccentBlue.copy(alpha = 0.2f),
                                            selectedLabelColor = AccentBlue
                                        ),
                                        modifier = Modifier.testTag("tts_speed_chip_$label")
                                    )
                                }
                            }
                        }
                    }

                    // 4. Usage & Account Profile
                    SettingsSectionCard(
                        icon = Icons.Outlined.PersonOutline,
                        iconTint = AccentBlue,
                        title = "Account & Usage"
                    ) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = palette.background.copy(alpha = 0.6f),
                            border = BorderStroke(1.dp, palette.border),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "Usage Statistics • ${usageSummary.planName}",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = AccentBlue
                                )
                                Text(
                                    text = "Questions: ${usageSummary.questionsRemainingLabel}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.textPrimary
                                )
                                if (usageSummary.questionsLimit > 0) {
                                    val progress = (usageSummary.questionsUsed.toFloat() /
                                        usageSummary.questionsLimit.toFloat()).coerceIn(0f, 1f)
                                    LinearProgressIndicator(
                                        progress = { progress },
                                        modifier = Modifier.fillMaxWidth(),
                                        color = AccentBlue
                                    )
                                }
                                Text(
                                    text = "Images: ${usageSummary.imagesRemainingLabel}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.textPrimary
                                )
                                Text(
                                    text = "Bolt Points: ${boltPointsLedger.totalPoints} BP (${boltPointsLedger.totalActiveMinutes} active min)",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = AccentEmerald,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = usageSummary.resetWindowLabel,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textSecondary
                                )
                                OutlinedButton(
                                    onClick = { viewModel.showModal(ActiveModal.UsageDashboard) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .minimumInteractiveComponentSize()
                                        .testTag("settings_open_dashboard_button")
                                ) {
                                    Text(stringResource(R.string.usage_dashboard_open))
                                }
                                Button(
                                    onClick = { viewModel.showModal(ActiveModal.BoltExchange) },
                                    colors = ButtonDefaults.buttonColors(containerColor = AccentEmerald),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .minimumInteractiveComponentSize()
                                        .testTag("settings_open_bp_exchange_button")
                                ) {
                                    Text(stringResource(R.string.plans_sheet_title))
                                }
                            }
                        }

                        ProfileStreakCard(
                            streak = streakSummary,
                            onOpenDashboard = { viewModel.showModal(ActiveModal.UsageDashboard) }
                        )

                        if (isSignedIn) {
                            OutlinedTextField(
                                value = displayNameInput,
                                onValueChange = { displayNameInput = it },
                                label = { Text("Display Name") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            val trimmedDisplayName = displayNameInput.trim()
                            val nameChanged = trimmedDisplayName.isNotEmpty() &&
                                trimmedDisplayName != (userProfile?.displayName ?: "").trim()
                            Button(
                                onClick = { viewModel.updateDisplayName(trimmedDisplayName) },
                                enabled = nameChanged,
                                colors = ButtonDefaults.buttonColors(containerColor = AccentBlue),
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Text("Save Profile")
                            }

                            OutlinedButton(
                                onClick = {
                                    onBack()
                                    onSignOut()
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .testTag("settings_sign_out_button")
                            ) {
                                Text("Sign Out (${userProfile?.email ?: "Account"})")
                            }
                        } else {
                            OutlinedButton(
                                onClick = {
                                    onBack()
                                    viewModel.showAuthDialog(AuthDialogReason.GeneralSignIn)
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .testTag("settings_sign_in_button")
                            ) {
                                Text("Sign in with Google to Sync History")
                            }
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                }
            }
        }
    }

    if (showClearChatsConfirm) {
        AlertDialog(
            onDismissRequest = { showClearChatsConfirm = false },
            containerColor = palette.background,
            title = {
                Text(
                    text = stringResource(R.string.settings_clear_chats_confirm_title),
                    color = palette.textPrimary
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.settings_clear_chats_confirm_body),
                    color = palette.textSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showClearChatsConfirm = false
                        viewModel.clearLocalChatHistory()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("confirm_clear_local_chats_button")
                ) {
                    Text(stringResource(R.string.settings_confirm_clear_action))
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearChatsConfirm = false }) {
                    Text(stringResource(R.string.settings_cancel_action))
                }
            }
        )
    }

    if (showClearMediaConfirm) {
        AlertDialog(
            onDismissRequest = { showClearMediaConfirm = false },
            containerColor = palette.background,
            title = {
                Text(
                    text = stringResource(R.string.settings_clear_media_confirm_title),
                    color = palette.textPrimary
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.settings_clear_media_confirm_body, formattedMediaSize),
                    color = palette.textSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showClearMediaConfirm = false
                        viewModel.clearLocalMediaCache()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("confirm_clear_media_cache_button")
                ) {
                    Text(stringResource(R.string.settings_confirm_clear_action))
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearMediaConfirm = false }) {
                    Text(stringResource(R.string.settings_cancel_action))
                }
            }
        )
    }
}

@Composable
private fun SettingsSectionCard(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String? = null,
    badgeText: String? = null,
    content: @Composable () -> Unit
) {
    val palette = LocalMmcColors.current
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = palette.secondaryBg,
        border = BorderStroke(1.dp, palette.border),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        iconTint.copy(alpha = 0.22f),
                                        iconTint.copy(alpha = 0.08f)
                                    )
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = iconTint,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Column {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.textPrimary
                        )
                        if (!subtitle.isNullOrBlank()) {
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary
                            )
                        }
                    }
                }
                if (!badgeText.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = iconTint.copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = badgeText,
                            style = MaterialTheme.typography.labelSmall,
                            color = iconTint,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }
            content()
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String,
    enabled: Boolean = true
) {
    val palette = LocalMmcColors.current
    val haptic = LocalHapticFeedback.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(12.dp))
            .clickable(enabled = enabled) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onCheckedChange(!checked)
            }
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = if (enabled) palette.textPrimary else palette.textSecondary
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary
            )
        }
        Switch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = { newValue ->
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onCheckedChange(newValue)
            },
            modifier = Modifier.testTag(testTag)
        )
    }
}

@Composable
private fun StorageStatChip(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    val palette = LocalMmcColors.current
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = palette.background.copy(alpha = 0.65f),
        border = BorderStroke(1.dp, palette.border),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = palette.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun formatStorageBytes(bytes: Long): String {
    if (bytes <= 0L) return "0 KB"
    val kb = bytes / 1024.0
    if (kb < 1024.0) {
        return String.format(Locale.US, "%.0f KB", kb.coerceAtLeast(1.0))
    }
    val mb = kb / 1024.0
    return String.format(Locale.US, "%.1f MB", mb)
}
