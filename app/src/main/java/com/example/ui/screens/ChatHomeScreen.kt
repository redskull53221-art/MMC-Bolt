package com.example.ui.screens

import android.Manifest
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.ThumbDown
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.ThumbDown
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material.icons.rounded.ZoomOutMap
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.material3.CircularProgressIndicator
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.data.ai.ChatImageCommand
import com.example.data.ai.DocumentParser
import com.example.data.ai.GroundingMarkdownFormatter
import com.example.data.export.ChatExporter
import com.example.domain.model.AssistantId
import com.example.domain.model.AuthDialogReason
import com.example.domain.model.ChatFolderDefaults
import com.example.domain.model.ChatMessage
import com.example.domain.model.CodeArtifact
import com.example.domain.model.Conversation
import com.example.domain.model.DeepResearchProgress
import com.example.domain.model.GroundingSource
import com.example.domain.model.PendingAttachment
import com.example.domain.model.PresetPromptLibrary
import com.example.domain.model.PromptLibraryCategory
import com.example.domain.model.ThemeMode
import com.example.ui.components.AnimatedChatMessageEntrance
import com.example.ui.components.AnimatedStreamingThinkingBlock
import com.example.ui.components.AnimatedThinkingToggleChip
import com.example.ui.components.AssistantBadgeIcon
import com.example.ui.components.AutoReadAloudTracker
import com.example.ui.components.BigAppleWorkspaceSheet
import com.example.ui.components.CodeArtifactParser
import com.example.ui.components.CodderWorkspaceSheet
import com.example.ui.components.ConversationHistorySheet
import com.example.ui.components.ConversationSearchBar
import com.example.ui.components.ConversationSearchHelper
import com.example.ui.components.ConversationSearchMode
import com.example.ui.components.DeepResearchProgressCard
import com.example.ui.components.DeepResearchToggleChip
import com.example.ui.components.GeneratingImageChatBubble
import com.example.ui.components.GroundingSourcesRow
import com.example.ui.components.ImagePreviewData
import com.example.ui.components.ImagePreviewOverlay
import com.example.ui.components.LiveVoiceConversationSheet
import com.example.ui.components.MarkdownMessageContent
import com.example.ui.components.MessageEntranceTracker
import com.example.ui.components.MmcBoltLogoMark
import com.example.ui.components.PresetPromptLibrarySheet
import com.example.ui.components.SearchMatchedSnippetsStrip
import com.example.ui.components.SpeechSynthesisManager
import com.example.ui.components.SuggestedPromptChipsRow
import com.example.ui.components.VoiceCaptureState
import com.example.ui.components.VoiceCommand
import com.example.ui.components.VoiceDictationBanner
import com.example.ui.components.VoiceInputEngine
import com.example.ui.components.VoiceInputManager
import com.example.ui.components.VoiceRecognizedOutcome
import com.example.ui.components.WebSearchToggleChip
import com.example.ui.components.assistantAccentColor
import com.example.ui.components.decodeSampledBitmapFromUri
import com.example.ui.theme.AccentAmber
import com.example.ui.theme.AccentBlue
import com.example.ui.theme.AccentEmerald
import com.example.ui.theme.AccentPurple
import com.example.ui.theme.LocalMmcColors
import com.example.ui.viewmodel.ActiveModal
import com.example.ui.viewmodel.MmcBoltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.UUID

@Composable
fun ChatHomeScreen(
    viewModel: MmcBoltViewModel,
    pendingSharedLink: String? = null,
    onConsumeSharedLink: () -> Unit = {},
    onSignOut: () -> Unit
) {
    val palette = LocalMmcColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val publicConfig by viewModel.publicConfig.collectAsStateWithLifecycle()
    val conversations by viewModel.conversations.collectAsStateWithLifecycle()
    val searchedConversations by viewModel.searchedConversations.collectAsStateWithLifecycle()
    val conversationSearchQuery by viewModel.conversationSearchQuery.collectAsStateWithLifecycle()
    val historyFilteredConversations by viewModel.historyFilteredConversations.collectAsStateWithLifecycle()
    val historySmartMatches by viewModel.historySmartMatches.collectAsStateWithLifecycle()
    val historySearchQuery by viewModel.historySearchQuery.collectAsStateWithLifecycle()
    val localMessageCount by viewModel.localMessageCount.collectAsStateWithLifecycle()
    val availableFolders by viewModel.availableFolders.collectAsStateWithLifecycle()
    val selectedFolderFilter by viewModel.selectedFolderFilter.collectAsStateWithLifecycle()
    val newChatFolder by viewModel.newChatFolder.collectAsStateWithLifecycle()
    val activeConvId by viewModel.activeConversationId.collectAsStateWithLifecycle()
    val lastActiveConvId by viewModel.lastActiveConversationId.collectAsStateWithLifecycle()
    val messages by viewModel.activeMessages.collectAsStateWithLifecycle()
    val selectedAssistant by viewModel.selectedAssistant.collectAsStateWithLifecycle()
    val composerText by viewModel.composerText.collectAsStateWithLifecycle()
    val pendingAttachments by viewModel.pendingAttachments.collectAsStateWithLifecycle()
    val isStreaming by viewModel.isStreaming.collectAsStateWithLifecycle()
    val streamingContent by viewModel.streamingContent.collectAsStateWithLifecycle()
    val streamingThoughtSummary by viewModel.streamingThoughtSummary.collectAsStateWithLifecycle()
    val deepResearchModeEnabled by viewModel.deepResearchModeEnabled.collectAsStateWithLifecycle()
    val deepResearchProgress by viewModel.deepResearchProgress.collectAsStateWithLifecycle()
    val streamingGroundingSources by viewModel.streamingGroundingSources.collectAsStateWithLifecycle()
    val liveVoiceState by viewModel.liveVoiceState.collectAsStateWithLifecycle()
    val editingMessageId by viewModel.editingMessageId.collectAsStateWithLifecycle()
    val userProfile by viewModel.userProfile.collectAsStateWithLifecycle()
    val isAdmin by viewModel.isAdmin.collectAsStateWithLifecycle()
    val usageSummary by viewModel.usageSummary.collectAsStateWithLifecycle()
    val activeModal by viewModel.activeModal.collectAsStateWithLifecycle()
    val authDialogReason by viewModel.authDialogReason.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()
    val aiErrorMessage by viewModel.aiErrorMessage.collectAsStateWithLifecycle()
    val bigAppleState by viewModel.bigAppleState.collectAsStateWithLifecycle()
    val bigAppleGallery by viewModel.bigAppleGallery.collectAsStateWithLifecycle()
    val isGeneratingImageInChat by viewModel.isGeneratingImageInChat.collectAsStateWithLifecycle()
    val generatingImageRequest by viewModel.generatingImageRequest.collectAsStateWithLifecycle()
    val shareState by viewModel.shareState.collectAsStateWithLifecycle()
    val sharedViewerState by viewModel.sharedViewerState.collectAsStateWithLifecycle()
    val language by viewModel.language.collectAsStateWithLifecycle()
    val autoScrollPrefEnabled by viewModel.autoScrollEnabled.collectAsStateWithLifecycle()
    val handsFreeVoiceSend by viewModel.handsFreeVoiceSend.collectAsStateWithLifecycle()
    val autoReadAloud by viewModel.autoReadAloud.collectAsStateWithLifecycle()
    val ttsSpeechRate by viewModel.ttsSpeechRate.collectAsStateWithLifecycle()
    val voicePreferAudioRecording by viewModel.voicePreferAudioRecording.collectAsStateWithLifecycle()
    val boltPointsLedger by viewModel.boltPointsLedger.collectAsStateWithLifecycle()
    val streakSummary by viewModel.streakSummary.collectAsStateWithLifecycle()
    val cloudSyncStatus by viewModel.cloudSyncStatus.collectAsStateWithLifecycle()
    val thinkingModeEnabled by viewModel.thinkingModeEnabled.collectAsStateWithLifecycle()
    val webSearchEnabled by viewModel.webSearchEnabled.collectAsStateWithLifecycle()
    val latestHandsFreeVoiceSend by rememberUpdatedState(handsFreeVoiceSend)
    val latestVoicePreferAudioRecording by rememberUpdatedState(voicePreferAudioRecording)
    val isChatBusy = isStreaming || isGeneratingImageInChat
    val latestIsStreaming by rememberUpdatedState(isChatBusy)

    LaunchedEffect(pendingSharedLink) {
        pendingSharedLink?.let { link ->
            viewModel.openSharedLinkViewer(link)
            onConsumeSharedLink()
        }
    }

    val isSignedIn = !viewModel.currentUserId.isNullOrBlank()
    val latestIsSignedIn by rememberUpdatedState(isSignedIn)
    val hapticFeedback = LocalHapticFeedback.current
    val latestHapticFeedback by rememberUpdatedState(hapticFeedback)
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    var desktopSidebarOpen by remember { mutableStateOf(true) }
    var expandedImagePreview by remember { mutableStateOf<ImagePreviewData?>(null) }

    val ttsManager = remember(context) {
        SpeechSynthesisManager(
            context = context,
            onErrorMessage = { err -> viewModel.notifyStatus(err) }
        )
    }

    val liveVoicePermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.openLiveVoiceModal()
        } else {
            viewModel.notifyStatus(context.getString(R.string.voice_permission_denied))
        }
    }

    val handleVoiceCommand: (VoiceCommand) -> Unit = remember(viewModel, context, scope, ttsManager, liveVoicePermissionLauncher) {
        { command ->
            when (command) {
                VoiceCommand.NewChat -> {
                    viewModel.startNewChat()
                    viewModel.notifyStatus(context.getString(R.string.voice_cmd_new_chat))
                }
                is VoiceCommand.SwitchAssistant -> {
                    viewModel.selectAssistant(command.assistant)
                    if (viewModel.isAssistantAccessible(command.assistant)) {
                        viewModel.notifyStatus(
                            context.getString(
                                R.string.voice_cmd_switched_assistant,
                                command.assistant.displayName
                            )
                        )
                    }
                }
                is VoiceCommand.SetTheme -> {
                    viewModel.setThemeMode(command.themeMode)
                    val msgRes = when (command.themeMode) {
                        ThemeMode.DARK -> R.string.voice_cmd_theme_dark
                        ThemeMode.LIGHT -> R.string.voice_cmd_theme_light
                        ThemeMode.SYSTEM -> R.string.voice_cmd_theme_system
                    }
                    viewModel.notifyStatus(context.getString(msgRes))
                }
                VoiceCommand.OpenSettings -> viewModel.showModal(ActiveModal.Settings)
                VoiceCommand.OpenUsageDashboard -> viewModel.showModal(ActiveModal.UsageDashboard)
                VoiceCommand.OpenImageStudio -> {
                    if (!viewModel.isAssistantAccessible(AssistantId.BIGAPPLE)) {
                        viewModel.showModal(ActiveModal.UpgradePlans)
                    } else {
                        viewModel.showModal(ActiveModal.BigAppleStudio())
                    }
                }
                VoiceCommand.OpenSidebar -> {
                    desktopSidebarOpen = true
                    scope.launch { drawerState.open() }
                }
                is VoiceCommand.OpenPresetLibrary -> {
                    viewModel.openPresetLibrary(command.category)
                }
                is VoiceCommand.ToggleReadAloud -> {
                    viewModel.setAutoReadAloud(command.enabled)
                    if (!command.enabled) {
                        ttsManager.stop()
                    }
                    viewModel.notifyStatus(
                        context.getString(
                            if (command.enabled) R.string.voice_cmd_read_aloud_on
                            else R.string.voice_cmd_read_aloud_off
                        )
                    )
                }
                VoiceCommand.StartLiveVoice -> {
                    val hasPermission = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.RECORD_AUDIO
                    ) == PackageManager.PERMISSION_GRANTED
                    if (hasPermission) {
                        viewModel.openLiveVoiceModal()
                    } else {
                        liveVoicePermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    }
                }
                is VoiceCommand.AskAssistantQuery -> {
                    val target = if (viewModel.isAssistantAccessible(command.assistant)) {
                        command.assistant
                    } else {
                        AssistantId.FRIDAY
                    }
                    viewModel.selectAssistant(target)
                    viewModel.updateComposerText(command.query)
                    if (latestHandsFreeVoiceSend && !latestIsStreaming) {
                        viewModel.sendMessage(command.query)
                    } else {
                        viewModel.notifyStatus(
                            context.getString(R.string.voice_cmd_homework_routed, target.displayName)
                        )
                    }
                }
                VoiceCommand.ClearInput -> {
                    viewModel.updateComposerText("")
                    viewModel.notifyStatus(context.getString(R.string.voice_cmd_cleared))
                }
                VoiceCommand.SendExisting -> {
                    if (!latestIsStreaming) {
                        viewModel.sendMessage()
                    }
                }
            }
        }
    }

    val voiceInputManager = remember(context, scope, viewModel) {
        VoiceInputManager(
            context = context,
            scope = scope,
            onTranscriptUpdate = { updated -> viewModel.updateComposerText(updated) },
            onErrorMessage = { err -> viewModel.notifyStatus(err) },
            onFinalTranscript = { finalPrompt ->
                if (latestHandsFreeVoiceSend && !latestIsStreaming && finalPrompt.isNotBlank()) {
                    viewModel.sendMessage(finalPrompt)
                }
            },
            onCommandDetected = handleVoiceCommand,
            onTranscribeAudio = { audioBytes, mimeType, preferredLang ->
                viewModel.transcribeVoiceAudio(audioBytes, mimeType, preferredLang)
            },
            onListeningStarted = {
                latestHapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
            },
            onListeningStopped = {
                latestHapticFeedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
        )
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    var isForegroundResumed by remember {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
    }
    DisposableEffect(lifecycleOwner, voiceInputManager, ttsManager) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> isForegroundResumed = true
                Lifecycle.Event.ON_PAUSE -> {
                    isForegroundResumed = false
                    if (voiceInputManager.isBusy) {
                        voiceInputManager.cancelListening()
                    }
                    viewModel.stopLiveVoice()
                    ttsManager.stop()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            voiceInputManager.destroy()
            ttsManager.destroy()
        }
    }

    LaunchedEffect(activeConvId) {
        ttsManager.stop()
    }

    var chatSearchQuery by remember(activeConvId) { mutableStateOf("") }
    var chatSearchMode by remember(activeConvId) { mutableStateOf(ConversationSearchMode.FIND) }
    var activeSearchMatchIndex by remember(activeConvId) { mutableStateOf(0) }

    val matchingMessageIds = remember(messages, chatSearchQuery) {
        ConversationSearchHelper.findMatchingMessageIds(messages, chatSearchQuery)
    }
    val safeMatchIndex = if (matchingMessageIds.isEmpty()) {
        0
    } else {
        activeSearchMatchIndex.coerceIn(0, matchingMessageIds.lastIndex)
    }
    val activeMatchMessageId = if (chatSearchMode == ConversationSearchMode.FIND) {
        matchingMessageIds.getOrNull(safeMatchIndex)
    } else {
        null
    }
    val displayedMessages = remember(messages, chatSearchQuery, chatSearchMode) {
        if (chatSearchMode == ConversationSearchMode.FILTER && chatSearchQuery.isNotBlank()) {
            ConversationSearchHelper.filterMessages(messages, chatSearchQuery)
        } else {
            messages
        }
    }

    val autoReadTracker = remember(activeConvId) { AutoReadAloudTracker() }
    val latestAssistantId = messages.lastOrNull { it.role == "assistant" }?.id
    LaunchedEffect(activeConvId, latestAssistantId, isStreaming, isGeneratingImageInChat, autoReadAloud) {
        val isGenerating = isStreaming || isGeneratingImageInChat
        val messageToSpeak = autoReadTracker.onStateChanged(
            autoReadAloud = autoReadAloud,
            isGenerating = isGenerating,
            messages = messages
        )
        if (messageToSpeak != null) {
            ttsManager.speakMessage(
                messageId = messageToSpeak.id,
                rawMarkdown = messageToSpeak.content,
                preferredLanguage = language,
                speechRate = ttsSpeechRate
            )
        } else if (!isGenerating && autoReadTracker.isAwaitingReply) {
            delay(1_500L)
            autoReadTracker.expirePendingReply(messages)
        }
    }

    LaunchedEffect(isForegroundResumed) {
        while (isForegroundResumed) {
            delay(1_000L)
            viewModel.onActiveEngagementTick()
        }
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            voiceInputManager.startListening(
                currentComposerText = composerText,
                preferredLanguage = language,
                preferAudioRecording = latestVoicePreferAudioRecording
            )
        } else {
            viewModel.notifyStatus(context.getString(R.string.voice_permission_denied))
        }
    }

    val speechActivityLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { activityResult ->
        latestHapticFeedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        if (activityResult.resultCode != Activity.RESULT_OK) return@rememberLauncherForActivityResult
        val spoken = VoiceInputManager.extractSpokenResults(activityResult.data)
        when (val outcome = VoiceInputManager.resolveRecognizedSpeech(composerText, spoken)) {
            is VoiceRecognizedOutcome.Command -> {
                viewModel.updateComposerText(outcome.restoredText)
                handleVoiceCommand(outcome.command)
            }
            is VoiceRecognizedOutcome.Transcript -> {
                viewModel.updateComposerText(outcome.mergedText)
                if (latestHandsFreeVoiceSend && !latestIsStreaming && outcome.mergedText.isNotBlank()) {
                    viewModel.sendMessage(outcome.mergedText)
                }
            }
            VoiceRecognizedOutcome.Empty -> Unit
        }
    }

    LaunchedEffect(statusBanner, activeModal) {
        if (activeModal == ActiveModal.None) {
            statusBanner?.let { msg ->
                snackbarHostState.showSnackbar(msg)
                viewModel.clearBanner()
            }
        }
    }

    if (activeModal !is ActiveModal.None) {
        BackHandler { viewModel.dismissModal() }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val res = runCatching {
                    withContext(Dispatchers.IO) {
                        val name = queryDisplayName(context, uri) ?: "photo.jpg"
                        val bmp = decodeSampledBitmapFromUri(context, uri)
                        name to bmp
                    }
                }
                res.onSuccess { (name, bmp) ->
                    if (bmp != null) {
                        viewModel.addAttachment(
                            PendingAttachment(
                                id = UUID.randomUUID().toString(),
                                type = "image",
                                name = name,
                                bitmap = bmp
                            )
                        )
                    } else {
                        viewModel.notifyStatus("Unable to read selected image.")
                    }
                }.onFailure { err ->
                    viewModel.notifyStatus(err.localizedMessage ?: "Failed to attach image.")
                }
            }
        }
    }

    val documentPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val res = runCatching {
                    withContext(Dispatchers.IO) {
                        val name = queryDisplayName(context, uri) ?: "document.txt"
                        val resolverMime = context.contentResolver.getType(uri)
                        val bytes = context.contentResolver.openInputStream(uri)?.use { stream ->
                            DocumentParser.readStreamBounded(stream)
                        } ?: error("Unable to open selected document.")
                        DocumentParser.parseBytes(name, resolverMime, bytes).getOrThrow()
                    }
                }
                res.onSuccess { parsed ->
                    viewModel.addAttachment(
                        PendingAttachment(
                            id = UUID.randomUUID().toString(),
                            type = "document",
                            name = parsed.fileName,
                            documentText = parsed.extractedText,
                            mimeType = parsed.mimeType,
                            fileBytes = parsed.rawBytes,
                            fileSizeBytes = parsed.fileSizeBytes,
                            summaryLabel = parsed.summaryLabel
                        )
                    )
                    viewModel.notifyStatus("Attached ${parsed.fileName} (${parsed.summaryLabel})")
                }.onFailure { err ->
                    viewModel.notifyStatus(err.localizedMessage ?: "Failed to attach document.")
                }
            }
        }
    }

    val activeConversation = remember(conversations, activeConvId) {
        conversations.firstOrNull { it.id == activeConvId }
    }
    val currentChatFolder = remember(activeConversation, newChatFolder, selectedFolderFilter, selectedAssistant) {
        activeConversation?.folder
            ?: newChatFolder
            ?: selectedFolderFilter.takeUnless { it.equals(ChatFolderDefaults.ALL_FILTER, ignoreCase = true) }
            ?: when (selectedAssistant) {
                AssistantId.FRIDAY -> "Homework"
                AssistantId.CODDER -> "Coding"
                AssistantId.BIGAPPLE -> "Images"
                AssistantId.MMC_BOLT -> ChatFolderDefaults.DEFAULT_FOLDER
            }
    }
    var showTopBarFolderPicker by remember { mutableStateOf(false) }
    val exportTitle = activeConversation?.title
        ?: messages.firstOrNull()?.content?.take(48)
        ?: "MMC BOLT Conversation"
    val exportFolder = activeConversation?.folder ?: currentChatFolder

    val exportTextLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain")
    ) { uri: Uri? ->
        if (uri != null) {
            val snapshotMessages = messages.toList()
            scope.launch {
                val result = runCatching {
                    withContext(Dispatchers.IO) {
                        val content = ChatExporter.formatAsText(exportTitle, exportFolder, snapshotMessages)
                        context.contentResolver.openOutputStream(uri)?.use { stream ->
                            stream.write(content.toByteArray(Charsets.UTF_8))
                        } ?: error("Unable to open destination file.")
                    }
                }
                result.onSuccess {
                    viewModel.notifyStatus(context.getString(R.string.export_saved_text))
                }.onFailure { err ->
                    viewModel.notifyStatus(err.localizedMessage ?: context.getString(R.string.export_failed_text))
                }
            }
        }
    }

    val exportPdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri: Uri? ->
        if (uri != null) {
            val snapshotMessages = messages.toList()
            scope.launch {
                val result = runCatching {
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use { stream ->
                            ChatExporter.writePdfToStream(stream, exportTitle, exportFolder, snapshotMessages)
                        } ?: error("Unable to open destination PDF file.")
                    }
                }
                result.onSuccess {
                    viewModel.notifyStatus(context.getString(R.string.export_saved_pdf))
                }.onFailure { err ->
                    viewModel.notifyStatus(err.localizedMessage ?: context.getString(R.string.export_failed_pdf))
                }
            }
        }
    }

    var isExportingFile by remember { mutableStateOf(false) }

    fun shareExportedFile(
        mimeType: String,
        chooserTitle: String,
        fallbackError: String,
        writer: (List<ChatMessage>) -> File
    ) {
        if (isExportingFile) return
        val snapshotMessages = messages.toList()
        isExportingFile = true
        scope.launch {
            val result = runCatching {
                val exportedFile = withContext(Dispatchers.IO) { writer(snapshotMessages) }
                val contentUri = FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    exportedFile
                )
                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                    type = mimeType
                    putExtra(Intent.EXTRA_STREAM, contentUri)
                    putExtra(Intent.EXTRA_SUBJECT, exportTitle)
                    putExtra(Intent.EXTRA_TITLE, exportedFile.name)
                    clipData = ClipData.newRawUri(exportedFile.name, contentUri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                val chooser = Intent.createChooser(sendIntent, chooserTitle)
                context.startActivity(chooser)
            }
            isExportingFile = false
            result.onFailure { err ->
                val message = if (err is ActivityNotFoundException) {
                    context.getString(R.string.export_no_share_app)
                } else {
                    err.localizedMessage ?: fallbackError
                }
                viewModel.notifyStatus(message)
            }
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize().background(palette.background)) {
        val isWideScreen = maxWidth >= 840.dp

        val sidebarBlock: @Composable () -> Unit = {
            SidebarContent(
                platformName = publicConfig.platformName,
                tagline = publicConfig.tagline,
                conversations = searchedConversations,
                allFolders = availableFolders,
                selectedFolder = selectedFolderFilter,
                searchQuery = conversationSearchQuery,
                onSearchQueryChange = viewModel::updateConversationSearchQuery,
                onSelectFolder = viewModel::selectFolderFilter,
                onCreateFolder = viewModel::createFolder,
                onRenameFolder = viewModel::renameFolder,
                onDeleteFolder = viewModel::deleteFolder,
                activeConversationId = activeConvId,
                userProfile = userProfile,
                isSignedIn = isSignedIn,
                isAdmin = isAdmin,
                isDark = palette.isDark,
                usageSummary = usageSummary,
                boltPointsBalance = boltPointsLedger.totalPoints,
                streakSummary = streakSummary,
                cloudSyncStatus = cloudSyncStatus,
                onSyncNow = { viewModel.syncChatHistoryNow(showBanner = true) },
                onToggleTheme = { viewModel.toggleTheme(palette.isDark) },
                onNewChat = {
                    viewModel.startNewChat()
                    if (!isWideScreen) scope.launch { drawerState.close() }
                },
                onSelectConversation = { conv ->
                    viewModel.openConversation(conv)
                    if (!isWideScreen) scope.launch { drawerState.close() }
                },
                onRenameConversation = viewModel::renameConversation,
                onMoveFolder = viewModel::moveConversationToFolder,
                onDeleteConversation = viewModel::deleteConversation,
                onOpenUsageDashboard = {
                    viewModel.showModal(ActiveModal.UsageDashboard)
                    if (!isWideScreen) scope.launch { drawerState.close() }
                },
                onOpenUpgrade = {
                    viewModel.showModal(ActiveModal.UpgradePlans)
                    if (!isWideScreen) scope.launch { drawerState.close() }
                },
                onOpenBoltExchange = {
                    viewModel.showModal(ActiveModal.BoltExchange)
                    if (!isWideScreen) scope.launch { drawerState.close() }
                },
                onOpenSettings = {
                    viewModel.showModal(ActiveModal.Settings)
                    if (!isWideScreen) scope.launch { drawerState.close() }
                },
                onOpenSharedLink = {
                    viewModel.openSharedLinkViewer()
                    if (!isWideScreen) scope.launch { drawerState.close() }
                },
                onOpenAdmin = {
                    viewModel.showModal(ActiveModal.AdminDashboard)
                    if (!isWideScreen) scope.launch { drawerState.close() }
                },
                onSignInClick = {
                    viewModel.showAuthDialog(AuthDialogReason.GeneralSignIn)
                    if (!isWideScreen) scope.launch { drawerState.close() }
                },
                onCloseSidebar = {
                    if (isWideScreen) desktopSidebarOpen = false
                    else scope.launch { drawerState.close() }
                }
            )
        }

        val chatSurface: @Composable () -> Unit = {
            Scaffold(
                containerColor = palette.background,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                topBar = {
                    ChatTopBar(
                        platformName = publicConfig.platformName,
                        activeSessionTitle = activeConversation?.title,
                        activeFolder = currentChatFolder,
                        selectedAssistant = selectedAssistant,
                        isDark = palette.isDark,
                        canExport = messages.isNotEmpty(),
                        isExporting = isExportingFile,
                        onToggleSidebar = {
                            if (isWideScreen) desktopSidebarOpen = !desktopSidebarOpen
                            else scope.launch { drawerState.open() }
                        },
                        onSelectFolderChip = { showTopBarFolderPicker = true },
                        onToggleTheme = { viewModel.toggleTheme(palette.isDark) },
                        onOpenHistory = { viewModel.showModal(ActiveModal.ConversationHistory) },
                        onOpenUsageDashboard = { viewModel.showModal(ActiveModal.UsageDashboard) },
                        onNewChat = viewModel::startNewChat,
                        onShareChat = viewModel::openShareChatModal,
                        onExportPdf = {
                            exportPdfLauncher.launch(ChatExporter.suggestedFilename(exportTitle, "pdf"))
                        },
                        onExportText = {
                            exportTextLauncher.launch(ChatExporter.suggestedFilename(exportTitle, "txt"))
                        },
                        onSharePdf = {
                            shareExportedFile(
                                mimeType = "application/pdf",
                                chooserTitle = context.getString(R.string.export_share_chooser_pdf),
                                fallbackError = context.getString(R.string.export_failed_pdf)
                            ) { snapshot ->
                                ChatExporter.writePdfExportFile(
                                    cacheDir = context.cacheDir,
                                    title = exportTitle,
                                    folder = exportFolder,
                                    messages = snapshot
                                )
                            }
                        },
                        onShareText = {
                            shareExportedFile(
                                mimeType = "text/plain",
                                chooserTitle = context.getString(R.string.export_share_chooser_text),
                                fallbackError = context.getString(R.string.export_failed_text)
                            ) { snapshot ->
                                ChatExporter.writeTextExportFile(
                                    cacheDir = context.cacheDir,
                                    title = exportTitle,
                                    folder = exportFolder,
                                    messages = snapshot
                                )
                            }
                        },
                        onOpenCodderStudio = {
                            val latestArtifacts = messages
                                .asReversed()
                                .firstNotNullOfOrNull { msg ->
                                    CodeArtifactParser.extractArtifacts(msg.content).takeIf { it.isNotEmpty() }
                                }
                                .orEmpty()
                            viewModel.showModal(ActiveModal.CodderWorkspace(latestArtifacts))
                        },
                        onOpenBigAppleStudio = {
                            if (!viewModel.isAssistantAccessible(AssistantId.BIGAPPLE)) viewModel.showModal(ActiveModal.UpgradePlans)
                            else viewModel.showModal(ActiveModal.BigAppleStudio())
                        }
                    )
                }
            ) { innerPadding ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .imePadding(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Optional Admin Announcement / Maintenance Banner
                    if (publicConfig.maintenanceMode) {
                        Surface(
                            color = Color(0xFFEF4444).copy(alpha = 0.14f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Scheduled maintenance in progress. Standard requests may be paused.",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color(0xFFEF4444),
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                            )
                        }
                    } else if (publicConfig.announcementBanner.isNotBlank()) {
                        Surface(
                            color = AccentBlue.copy(alpha = 0.14f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = publicConfig.announcementBanner,
                                style = MaterialTheme.typography.labelMedium,
                                color = AccentBlue,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                            )
                        }
                    }

                    // Main Chat Feed or Centered Welcome
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .widthIn(max = 820.dp)
                    ) {
                        if (messages.isNotEmpty()) {
                            ConversationSearchBar(
                                query = chatSearchQuery,
                                searchMode = chatSearchMode,
                                totalMatches = matchingMessageIds.size,
                                activeMatchIndex = safeMatchIndex,
                                onQueryChange = { newQuery ->
                                    chatSearchQuery = newQuery
                                    activeSearchMatchIndex = 0
                                },
                                onToggleMode = {
                                    chatSearchMode = if (chatSearchMode == ConversationSearchMode.FIND) {
                                        ConversationSearchMode.FILTER
                                    } else {
                                        ConversationSearchMode.FIND
                                    }
                                    activeSearchMatchIndex = 0
                                },
                                onPreviousMatch = {
                                    if (matchingMessageIds.isNotEmpty()) {
                                        activeSearchMatchIndex = if (safeMatchIndex <= 0) {
                                            matchingMessageIds.lastIndex
                                        } else {
                                            safeMatchIndex - 1
                                        }
                                    }
                                },
                                onNextMatch = {
                                    if (matchingMessageIds.isNotEmpty()) {
                                        activeSearchMatchIndex = (safeMatchIndex + 1) % matchingMessageIds.size
                                    }
                                },
                                onClear = {
                                    chatSearchQuery = ""
                                    activeSearchMatchIndex = 0
                                },
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                            )
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            if (messages.isEmpty() && !isStreaming && !isGeneratingImageInChat) {
                                WelcomeEmptyState(
                                    selectedAssistant = selectedAssistant,
                                    recentConversations = conversations.take(4),
                                    lastActiveConversationId = lastActiveConvId,
                                    onSelectStarter = { prompt ->
                                        viewModel.sendMessage(prompt)
                                    },
                                    onOpenPresetLibrary = { category ->
                                        viewModel.openPresetLibrary(category)
                                    },
                                    onResumeConversation = viewModel::openConversation,
                                    onBrowseAllHistory = {
                                        viewModel.showModal(ActiveModal.ConversationHistory)
                                    }
                                )
                            } else {
                                ChatMessageList(
                                    conversationId = activeConvId,
                                    messages = displayedMessages,
                                    searchQuery = chatSearchQuery,
                                    matchingMessageIds = matchingMessageIds.toSet(),
                                    activeMatchMessageId = activeMatchMessageId,
                                    onClearSearch = {
                                        chatSearchQuery = ""
                                        activeSearchMatchIndex = 0
                                    },
                                    isStreaming = isStreaming,
                                    streamingContent = streamingContent,
                                    streamingThoughtSummary = streamingThoughtSummary,
                                    deepResearchProgress = deepResearchProgress,
                                    streamingGroundingSources = streamingGroundingSources,
                                    thinkingModeEnabled = thinkingModeEnabled,
                                    isGeneratingImageInChat = isGeneratingImageInChat,
                                    generatingImageRequest = generatingImageRequest,
                                    selectedAssistant = selectedAssistant,
                                    autoScrollPrefEnabled = autoScrollPrefEnabled,
                                    speakingMessageId = if (ttsManager.isSpeaking) ttsManager.activeMessageId else null,
                                    onToggleSpeak = { msg ->
                                        ttsManager.toggleSpeakMessage(
                                            messageId = msg.id,
                                            rawMarkdown = msg.content,
                                            preferredLanguage = language,
                                            speechRate = ttsSpeechRate
                                        )
                                    },
                                    onCopy = {
                                        viewModel.notifyStatus(context.getString(R.string.copied_to_clipboard_toast))
                                    },
                                    onEdit = viewModel::beginEditMessage,
                                    onRegenerate = viewModel::regenerateLastResponse,
                                    onFeedback = viewModel::submitFeedback,
                                    onOpenCodderWorkspace = { artifacts ->
                                        viewModel.showModal(ActiveModal.CodderWorkspace(artifacts))
                                    },
                                    onOpenBigAppleStudio = {
                                        if (!viewModel.isAssistantAccessible(AssistantId.BIGAPPLE)) viewModel.showModal(ActiveModal.UpgradePlans)
                                        else viewModel.showModal(ActiveModal.BigAppleStudio())
                                    },
                                    onPreviewImage = { preview ->
                                        expandedImagePreview = preview
                                    }
                                )
                            }
                        }
                    }

                    // Inline AI Error Banner with Retry
                    AnimatedVisibility(visible = !aiErrorMessage.isNullOrBlank() && !isStreaming && !isGeneratingImageInChat) {
                        aiErrorMessage?.let { errMsg ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = Color(0xFFEF4444).copy(alpha = 0.12f),
                                border = BorderStroke(1.dp, Color(0xFFEF4444).copy(alpha = 0.45f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .widthIn(max = 820.dp)
                                    .padding(horizontal = 12.dp, vertical = 4.dp)
                                    .testTag("ai_error_banner")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.ErrorOutline,
                                        contentDescription = "AI Error",
                                        tint = Color(0xFFEF4444),
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = errMsg,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.textPrimary,
                                        modifier = Modifier.weight(1f)
                                    )
                                    TextButton(
                                        onClick = viewModel::retryLastAiRequest,
                                        modifier = Modifier.testTag("ai_error_retry_button")
                                    ) {
                                        Text("Retry", color = AccentBlue, fontWeight = FontWeight.SemiBold)
                                    }
                                    IconButton(
                                        onClick = viewModel::dismissAiError,
                                        modifier = Modifier.size(48.dp).testTag("ai_error_dismiss_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Dismiss error",
                                            tint = palette.textSecondary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Horizontal Suggested Prompt Chips + Bottom Rounded Composer
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 820.dp)
                            .navigationBarsPadding()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AnimatedVisibility(
                            visible = composerText.isBlank() &&
                                !isChatBusy &&
                                !voiceInputManager.isBusy &&
                                editingMessageId == null &&
                                pendingAttachments.isEmpty(),
                            enter = fadeIn(tween(durationMillis = 180)) + expandVertically(),
                            exit = fadeOut(tween(durationMillis = 140)) + shrinkVertically()
                        ) {
                            SuggestedPromptChipsRow(
                                selectedAssistant = selectedAssistant,
                                isAssistantAccessible = viewModel::isAssistantAccessible,
                                onSelectPrompt = { item ->
                                    hapticFeedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    if (viewModel.isAssistantAccessible(item.targetAssistant)) {
                                        if (selectedAssistant != item.targetAssistant) {
                                            viewModel.selectAssistant(item.targetAssistant)
                                        }
                                        val cleanPrompt = when {
                                            item.prompt.startsWith("/research ", ignoreCase = true) -> {
                                                viewModel.setDeepResearchModeEnabled(true)
                                                item.prompt.substring(10).trim()
                                            }
                                            item.prompt.startsWith("/search ", ignoreCase = true) -> {
                                                viewModel.setWebSearchEnabled(true)
                                                item.prompt.substring(8).trim()
                                            }
                                            else -> item.prompt
                                        }
                                        viewModel.updateComposerText(cleanPrompt)
                                        viewModel.notifyStatus(
                                            context.getString(
                                                R.string.suggested_prompt_applied,
                                                item.targetAssistant.displayName
                                            )
                                        )
                                    } else {
                                        viewModel.selectAssistant(item.targetAssistant)
                                    }
                                },
                                onOpenPresetLibrary = {
                                    viewModel.openPresetLibrary()
                                }
                            )
                        }

                        ChatComposer(
                            text = composerText,
                            selectedAssistant = selectedAssistant,
                            pendingAttachments = pendingAttachments,
                            isStreaming = isChatBusy,
                            isEditing = editingMessageId != null,
                            voiceCaptureState = voiceInputManager.captureState,
                            voiceRmsLevel = voiceInputManager.rmsLevel,
                            voiceElapsedSeconds = voiceInputManager.elapsedSeconds,
                            preferredLanguage = language,
                            handsFreeAutoSend = handsFreeVoiceSend,
                            autoReadAloud = autoReadAloud,
                            canSwitchToAudioRecording = true,
                            thinkingModeEnabled = thinkingModeEnabled,
                            webSearchEnabled = webSearchEnabled,
                            deepResearchEnabled = deepResearchModeEnabled,
                            isAssistantAccessible = viewModel::isAssistantAccessible,
                            onTextChange = viewModel::updateComposerText,
                            onToggleThinkingMode = viewModel::toggleThinkingMode,
                            onToggleWebSearch = viewModel::toggleWebSearch,
                            onToggleDeepResearch = viewModel::toggleDeepResearchMode,
                            onSend = {
                                if (voiceInputManager.isBusy) {
                                    voiceInputManager.cancelListening()
                                }
                                viewModel.sendMessage()
                            },
                            onStop = viewModel::stopGeneration,
                            onStartLiveVoice = {
                                if (voiceInputManager.isBusy) {
                                    voiceInputManager.cancelListening()
                                }
                                ttsManager.stop()
                                val hasPermission = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.RECORD_AUDIO
                                ) == PackageManager.PERMISSION_GRANTED
                                if (hasPermission) {
                                    viewModel.openLiveVoiceModal()
                                } else {
                                    liveVoicePermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            },
                            onToggleVoiceInput = {
                                if (voiceInputManager.isListening) {
                                    voiceInputManager.stopListening()
                                } else if (voiceInputManager.isTranscribing) {
                                    // Wait for active transcription or let user tap Cancel
                                } else {
                                    when (voiceInputManager.resolveAvailableEngine(language, voicePreferAudioRecording)) {
                                        VoiceInputEngine.SYSTEM_SPEECH,
                                        VoiceInputEngine.GEMINI_AUDIO_FALLBACK -> {
                                            ttsManager.stop()
                                            val hasPermission = ContextCompat.checkSelfPermission(
                                                context,
                                                Manifest.permission.RECORD_AUDIO
                                            ) == PackageManager.PERMISSION_GRANTED
                                            if (hasPermission) {
                                                voiceInputManager.startListening(
                                                    currentComposerText = composerText,
                                                    preferredLanguage = language,
                                                    preferAudioRecording = voicePreferAudioRecording
                                                )
                                            } else {
                                                audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                            }
                                        }
                                        VoiceInputEngine.INTENT_ACTIVITY -> {
                                            ttsManager.stop()
                                            latestHapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
                                            val speechIntent = VoiceInputManager.createRecognizeSpeechIntent(
                                                preferredLanguage = language,
                                                promptHint = context.getString(R.string.voice_activity_prompt),
                                                callingPackage = context.packageName
                                            )
                                            try {
                                                speechActivityLauncher.launch(speechIntent)
                                            } catch (_: ActivityNotFoundException) {
                                                viewModel.notifyStatus(context.getString(R.string.voice_not_available))
                                            }
                                        }
                                        VoiceInputEngine.UNAVAILABLE -> {
                                            viewModel.notifyStatus(context.getString(R.string.voice_not_available))
                                        }
                                    }
                                }
                            },
                            onSwitchToAudioRecording = {
                                voiceInputManager.switchToAudioRecording()
                            },
                            onCancelVoiceInput = {
                                voiceInputManager.cancelListening()
                            },
                            onToggleHandsFreeAutoSend = {
                                viewModel.setHandsFreeVoiceSend(!handsFreeVoiceSend)
                            },
                            onToggleAutoReadAloud = {
                                val next = !autoReadAloud
                                viewModel.setAutoReadAloud(next)
                                if (!next) ttsManager.stop()
                            },
                            onCancelEdit = viewModel::cancelEditMessage,
                            onSelectAssistant = viewModel::selectAssistant,
                            onRemoveAttachment = viewModel::removeAttachment,
                            onPickPhoto = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            onPickDocument = {
                                documentPickerLauncher.launch(DocumentParser.SUPPORTED_PICKER_MIMES)
                            },
                            onOpenPresetLibrary = {
                                viewModel.openPresetLibrary()
                            },
                            onOpenBigAppleShortcut = {
                                if (!viewModel.isAssistantAccessible(AssistantId.BIGAPPLE)) {
                                    viewModel.showModal(ActiveModal.UpgradePlans)
                                } else {
                                    viewModel.showModal(ActiveModal.BigAppleStudio(composerText))
                                }
                            }
                        )
                    }
                }
            }
        }

        if (isWideScreen) {
            Row(modifier = Modifier.fillMaxSize()) {
                AnimatedVisibility(visible = desktopSidebarOpen) {
                    sidebarBlock()
                }
                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    chatSurface()
                }
            }
        } else {
            ModalNavigationDrawer(
                drawerState = drawerState,
                drawerContent = {
                    ModalDrawerSheet(drawerContainerColor = palette.sidebar) {
                        sidebarBlock()
                    }
                }
            ) {
                chatSurface()
            }
        }
    }

    // Active Overlays & Modals
    when (val modal = activeModal) {
        ActiveModal.None -> Unit
        ActiveModal.UpgradePlans -> {
            UpgradePlansSheet(
                viewModel = viewModel,
                initialTab = 0,
                onDismiss = viewModel::dismissModal
            )
        }
        ActiveModal.BoltExchange -> {
            UpgradePlansSheet(
                viewModel = viewModel,
                initialTab = 1,
                onDismiss = viewModel::dismissModal
            )
        }
        ActiveModal.Settings -> {
            SettingsScreen(
                viewModel = viewModel,
                onSignOut = onSignOut,
                onBack = viewModel::dismissModal
            )
        }
        ActiveModal.AdminDashboard -> {
            AdminDashboardSheet(
                viewModel = viewModel,
                onDismiss = viewModel::dismissModal
            )
        }
        ActiveModal.UsageDashboard -> {
            UsageDashboardSheet(
                viewModel = viewModel,
                onDismiss = viewModel::dismissModal
            )
        }
        ActiveModal.ConversationHistory -> {
            ConversationHistorySheet(
                conversations = historyFilteredConversations,
                smartSearchMatches = historySmartMatches,
                totalSavedConversations = conversations.size,
                totalSavedMessages = localMessageCount,
                allFolders = availableFolders,
                activeConversationId = activeConvId,
                lastActiveConversationId = lastActiveConvId,
                searchQuery = historySearchQuery,
                onSearchQueryChange = viewModel::updateHistorySearchQuery,
                onSelectConversation = viewModel::openConversation,
                onNewChat = viewModel::startNewChat,
                onRenameConversation = viewModel::renameConversation,
                onMoveFolder = viewModel::moveConversationToFolder,
                onDeleteConversation = viewModel::deleteConversation,
                onDismiss = viewModel::dismissModal
            )
        }
        ActiveModal.LiveVoice -> {
            LiveVoiceConversationSheet(
                state = liveVoiceState,
                onReconnect = viewModel::reconnectLiveVoice,
                onStopVoice = viewModel::stopLiveVoice,
                onSaveToChat = viewModel::saveLiveVoiceTranscriptToChat,
                onDismiss = viewModel::dismissModal
            )
        }
        is ActiveModal.PresetLibrary -> {
            PresetPromptLibrarySheet(
                initialCategory = modal.initialCategory,
                initialCustomInput = composerText,
                isCodderUnlocked = viewModel.isAssistantAccessible(AssistantId.CODDER),
                preferredLanguage = language,
                preferAudioRecording = voicePreferAudioRecording,
                onTranscribeAudio = { audioBytes, mimeType, preferredLang ->
                    viewModel.transcribeVoiceAudio(audioBytes, mimeType, preferredLang)
                },
                onStatusMessage = viewModel::notifyStatus,
                isAssistantAccessible = viewModel::isAssistantAccessible,
                onStartTemplate = { template, customInput ->
                    viewModel.applyPresetTemplate(
                        template = template,
                        customInput = customInput,
                        sendImmediately = true
                    )
                },
                onEditTemplate = { template, customInput ->
                    viewModel.applyPresetTemplate(
                        template = template,
                        customInput = customInput,
                        sendImmediately = false
                    )
                },
                onDismiss = viewModel::dismissModal
            )
        }
        is ActiveModal.CodderWorkspace -> {
            CodderWorkspaceSheet(
                artifacts = modal.artifacts,
                statusBanner = statusBanner,
                onDismissBanner = viewModel::clearBanner,
                onStatusMessage = viewModel::notifyStatus,
                onDismiss = viewModel::dismissModal,
                onAskCodder = { prompt ->
                    viewModel.selectAssistant(AssistantId.CODDER)
                    viewModel.sendMessage(prompt)
                }
            )
        }
        is ActiveModal.BigAppleStudio -> {
            BigAppleWorkspaceSheet(
                state = bigAppleState,
                gallery = bigAppleGallery,
                initialPrompt = modal.initialPrompt,
                preferredLanguage = language,
                statusBanner = statusBanner,
                onDismissBanner = viewModel::clearBanner,
                onStatusMessage = viewModel::notifyStatus,
                onTranscribeAudio = { audioBytes, mimeType, preferredLang ->
                    viewModel.transcribeVoiceAudio(audioBytes, mimeType, preferredLang)
                },
                onGenerate = viewModel::generateBigAppleImage,
                onSendGalleryItemToChat = viewModel::postStudioImageToChat,
                onDeleteGalleryItem = viewModel::deleteGalleryItem,
                onDismiss = viewModel::dismissModal
            )
        }
        ActiveModal.ShareChat -> {
            ShareChatSheet(
                conversationTitle = exportTitle,
                assistant = selectedAssistant,
                messageCount = messages.size,
                isSignedIn = isSignedIn,
                shareState = shareState,
                statusBanner = statusBanner,
                onDismissBanner = viewModel::clearBanner,
                onCreateOrUpdateLink = viewModel::generateOrRefreshShareLink,
                onRevokeLink = viewModel::revokeShareLink,
                onPreviewLink = { shareId -> viewModel.openSharedLinkViewer(shareId) },
                onSignInClick = {
                    viewModel.dismissModal()
                    viewModel.showAuthDialog(AuthDialogReason.ShareRequiresAccount)
                },
                onExportTextFallback = {
                    exportTextLauncher.launch(ChatExporter.suggestedFilename(exportTitle, "txt"))
                },
                onNotifyCopied = {
                    viewModel.notifyStatus("Public share link copied to clipboard.")
                },
                onDismiss = viewModel::dismissModal
            )
        }
        is ActiveModal.SharedLinkViewer -> {
            SharedConversationViewerSheet(
                initialInput = modal.initialShareId,
                viewerState = sharedViewerState,
                onLoadShare = viewModel::loadSharedConversation,
                onContinueInChat = viewModel::continueFromSharedConversation,
                onDismiss = viewModel::dismissModal
            )
        }
    }

    authDialogReason?.let { reason ->
        AuthRequiredDialog(
            reason = reason,
            onDismiss = viewModel::dismissAuthDialog,
            onAuthSuccess = { viewModel.dismissAuthDialog() }
        )
    }

    if (showTopBarFolderPicker) {
        val counts = remember(conversations) {
            val map = mutableMapOf<String, Int>()
            conversations.forEach { conv ->
                val key = ChatFolderDefaults.normalize(conv.folder).lowercase()
                map[key] = (map[key] ?: 0) + 1
            }
            map
        }
        FolderPickerDialog(
            title = stringResource(R.string.folders_move_title),
            subtitle = activeConversation?.title ?: "Folder for this chat",
            currentFolder = currentChatFolder,
            availableFolders = availableFolders.filterNot { it.equals(ChatFolderDefaults.ALL_FILTER, ignoreCase = true) },
            folderCounts = counts,
            onSelectFolder = { chosen ->
                val convId = activeConvId
                if (!convId.isNullOrBlank()) {
                    viewModel.moveConversationToFolder(convId, chosen)
                } else {
                    viewModel.setNewChatFolder(chosen)
                    viewModel.notifyStatus("New chat will be saved in \"$chosen\".")
                }
                showTopBarFolderPicker = false
            },
            onDismiss = { showTopBarFolderPicker = false }
        )
    }

    expandedImagePreview?.let { preview ->
        ImagePreviewOverlay(
            preview = preview,
            onDismiss = { expandedImagePreview = null },
            onStatusMessage = viewModel::notifyStatus,
            onOpenStudio = if (preview.showStudioShortcut) {
                {
                    if (!viewModel.isAssistantAccessible(AssistantId.BIGAPPLE)) viewModel.showModal(ActiveModal.UpgradePlans)
                    else viewModel.showModal(ActiveModal.BigAppleStudio(preview.prompt.orEmpty()))
                }
            } else {
                null
            }
        )
    }
}

@Composable
private fun ChatTopBar(
    platformName: String,
    activeSessionTitle: String?,
    activeFolder: String,
    selectedAssistant: AssistantId,
    isDark: Boolean,
    canExport: Boolean,
    isExporting: Boolean,
    onToggleSidebar: () -> Unit,
    onSelectFolderChip: () -> Unit,
    onToggleTheme: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenUsageDashboard: () -> Unit,
    onNewChat: () -> Unit,
    onShareChat: () -> Unit,
    onExportPdf: () -> Unit,
    onExportText: () -> Unit,
    onSharePdf: () -> Unit,
    onShareText: () -> Unit,
    onOpenCodderStudio: () -> Unit,
    onOpenBigAppleStudio: () -> Unit
) {
    val palette = LocalMmcColors.current
    val haptic = LocalHapticFeedback.current
    var exportMenuExpanded by remember { mutableStateOf(false) }
    var overflowMenuExpanded by remember { mutableStateOf(false) }
    Surface(
        color = palette.background,
        modifier = Modifier.fillMaxWidth().statusBarsPadding()
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val isCompactBar = maxWidth < 600.dp
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    IconButton(
                        onClick = onToggleSidebar,
                        modifier = Modifier.testTag("topbar_menu_button")
                    ) {
                        Icon(Icons.Outlined.Menu, contentDescription = "Toggle sidebar", tint = palette.textPrimary)
                    }
                    MmcBoltLogoMark(size = 28.dp)
                    Spacer(Modifier.width(4.dp))
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = platformName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = AccentBlue.copy(alpha = 0.14f),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable(onClick = onSelectFolderChip)
                                    .testTag("topbar_folder_chip")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.FolderOpen,
                                        contentDescription = stringResource(R.string.folders_change_cd),
                                        tint = AccentBlue,
                                        modifier = Modifier.size(11.dp)
                                    )
                                    Text(
                                        text = activeFolder,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = AccentBlue,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            if (!activeSessionTitle.isNullOrBlank()) {
                                Text(
                                    text = activeSessionTitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                            }
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    if (selectedAssistant == AssistantId.CODDER) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = AccentPurple.copy(alpha = 0.16f),
                            modifier = Modifier
                                .clickable(onClick = onOpenCodderStudio)
                                .testTag("topbar_codder_studio_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Outlined.Code, null, tint = AccentPurple, modifier = Modifier.size(16.dp))
                                Text("Workspace", style = MaterialTheme.typography.labelMedium, color = AccentPurple)
                            }
                        }
                    } else if (selectedAssistant == AssistantId.BIGAPPLE) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color(0xFFEC4899).copy(alpha = 0.16f),
                            modifier = Modifier
                                .clickable(onClick = onOpenBigAppleStudio)
                                .testTag("topbar_bigapple_studio_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Outlined.Image, null, tint = Color(0xFFEC4899), modifier = Modifier.size(16.dp))
                                Text("Studio", style = MaterialTheme.typography.labelMedium, color = Color(0xFFEC4899))
                            }
                        }
                    }

                    if (!isCompactBar) {
                        if (canExport) {
                            IconButton(
                                onClick = onShareChat,
                                modifier = Modifier.testTag("topbar_share_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Share,
                                    contentDescription = stringResource(R.string.share_chat),
                                    tint = palette.textSecondary
                                )
                            }

                            Box {
                                IconButton(
                                    onClick = { if (!isExporting) exportMenuExpanded = true },
                                    enabled = !isExporting,
                                    modifier = Modifier.testTag("topbar_export_button")
                                ) {
                                    if (isExporting) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            strokeWidth = 2.dp,
                                            color = AccentBlue
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Outlined.Download,
                                            contentDescription = stringResource(R.string.export_chat_history),
                                            tint = palette.textSecondary
                                        )
                                    }
                                }
                                DropdownMenu(
                                    expanded = exportMenuExpanded,
                                    onDismissRequest = { exportMenuExpanded = false }
                                ) {
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.export_save_pdf)) },
                                        leadingIcon = { Icon(Icons.Outlined.PictureAsPdf, contentDescription = null, tint = AccentBlue) },
                                        onClick = {
                                            exportMenuExpanded = false
                                            onExportPdf()
                                        },
                                        modifier = Modifier.testTag("export_pdf_option")
                                    )
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.export_save_text)) },
                                        leadingIcon = { Icon(Icons.Outlined.Description, contentDescription = null, tint = AccentPurple) },
                                        onClick = {
                                            exportMenuExpanded = false
                                            onExportText()
                                        },
                                        modifier = Modifier.testTag("export_text_option")
                                    )
                                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.export_share_pdf)) },
                                        leadingIcon = { Icon(Icons.Outlined.Share, contentDescription = null, tint = AccentBlue) },
                                        onClick = {
                                            exportMenuExpanded = false
                                            onSharePdf()
                                        },
                                        modifier = Modifier.testTag("export_share_pdf_option")
                                    )
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.export_share_text)) },
                                        leadingIcon = { Icon(Icons.Outlined.Share, contentDescription = null, tint = AccentPurple) },
                                        onClick = {
                                            exportMenuExpanded = false
                                            onShareText()
                                        },
                                        modifier = Modifier.testTag("export_share_text_option")
                                    )
                                }
                            }
                        }

                        IconButton(
                            onClick = onOpenHistory,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("topbar_history_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.History,
                                contentDescription = stringResource(R.string.history_open_cd),
                                tint = palette.textPrimary
                            )
                        }

                        IconButton(
                            onClick = onOpenUsageDashboard,
                            modifier = Modifier.testTag("topbar_usage_dashboard_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.BarChart,
                                contentDescription = stringResource(R.string.usage_dashboard_open),
                                tint = palette.textPrimary
                            )
                        }

                        val themeStateDesc = stringResource(
                            if (isDark) R.string.theme_state_dark else R.string.theme_state_light
                        )
                        IconButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onToggleTheme()
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("topbar_theme_toggle")
                                .semantics { stateDescription = themeStateDesc }
                        ) {
                            Crossfade(targetState = isDark, label = "topbarThemeIcon") { dark ->
                                Icon(
                                    imageVector = if (dark) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                                    contentDescription = stringResource(
                                        if (dark) R.string.theme_switch_to_light else R.string.theme_switch_to_dark
                                    ),
                                    tint = if (dark) AccentAmber else AccentPurple
                                )
                            }
                        }
                    }

                    IconButton(
                        onClick = onNewChat,
                        modifier = Modifier.testTag("topbar_new_chat_button")
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = stringResource(R.string.new_chat), tint = palette.textPrimary)
                    }

                    if (isCompactBar) {
                        Box {
                            IconButton(
                                onClick = { overflowMenuExpanded = true },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("topbar_more_button")
                            ) {
                                if (isExporting) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = AccentBlue
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Outlined.MoreVert,
                                        contentDescription = "More options",
                                        tint = palette.textPrimary
                                    )
                                }
                            }
                            DropdownMenu(
                                expanded = overflowMenuExpanded,
                                onDismissRequest = { overflowMenuExpanded = false }
                            ) {
                                if (canExport) {
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.share_chat)) },
                                        leadingIcon = { Icon(Icons.Outlined.Share, contentDescription = null, tint = AccentBlue) },
                                        onClick = {
                                            overflowMenuExpanded = false
                                            onShareChat()
                                        },
                                        modifier = Modifier.testTag("topbar_share_button")
                                    )
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.export_save_pdf)) },
                                        leadingIcon = { Icon(Icons.Outlined.PictureAsPdf, contentDescription = null, tint = AccentBlue) },
                                        enabled = !isExporting,
                                        onClick = {
                                            overflowMenuExpanded = false
                                            onExportPdf()
                                        },
                                        modifier = Modifier.testTag("export_pdf_option")
                                    )
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.export_save_text)) },
                                        leadingIcon = { Icon(Icons.Outlined.Description, contentDescription = null, tint = AccentPurple) },
                                        enabled = !isExporting,
                                        onClick = {
                                            overflowMenuExpanded = false
                                            onExportText()
                                        },
                                        modifier = Modifier.testTag("export_text_option")
                                    )
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.export_share_pdf)) },
                                        leadingIcon = { Icon(Icons.Outlined.Download, contentDescription = null, tint = AccentBlue) },
                                        enabled = !isExporting,
                                        onClick = {
                                            overflowMenuExpanded = false
                                            onSharePdf()
                                        },
                                        modifier = Modifier.testTag("export_share_pdf_option")
                                    )
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.export_share_text)) },
                                        leadingIcon = { Icon(Icons.Outlined.Download, contentDescription = null, tint = AccentPurple) },
                                        enabled = !isExporting,
                                        onClick = {
                                            overflowMenuExpanded = false
                                            onShareText()
                                        },
                                        modifier = Modifier.testTag("export_share_text_option")
                                    )
                                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                                }
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.history_sheet_title)) },
                                    leadingIcon = { Icon(Icons.Outlined.History, contentDescription = null, tint = palette.textPrimary) },
                                    onClick = {
                                        overflowMenuExpanded = false
                                        onOpenHistory()
                                    },
                                    modifier = Modifier.testTag("topbar_history_button")
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.usage_dashboard_title)) },
                                    leadingIcon = { Icon(Icons.Outlined.BarChart, contentDescription = null, tint = palette.textPrimary) },
                                    onClick = {
                                        overflowMenuExpanded = false
                                        onOpenUsageDashboard()
                                    },
                                    modifier = Modifier.testTag("topbar_usage_dashboard_button")
                                )
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            stringResource(
                                                if (isDark) R.string.theme_switch_to_light else R.string.theme_switch_to_dark
                                            )
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = if (isDark) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                                            contentDescription = null,
                                            tint = if (isDark) AccentAmber else AccentPurple
                                        )
                                    },
                                    onClick = {
                                        overflowMenuExpanded = false
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onToggleTheme()
                                    },
                                    modifier = Modifier.testTag("topbar_theme_toggle")
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WelcomeEmptyState(
    selectedAssistant: AssistantId,
    recentConversations: List<Conversation> = emptyList(),
    lastActiveConversationId: String? = null,
    onSelectStarter: (String) -> Unit,
    onOpenPresetLibrary: (PromptLibraryCategory) -> Unit = {},
    onResumeConversation: (Conversation) -> Unit = {},
    onBrowseAllHistory: () -> Unit = {}
) {
    val palette = LocalMmcColors.current
    val starterChips = remember(selectedAssistant) {
        when (selectedAssistant) {
            AssistantId.FRIDAY -> listOf(
                "Solve a quadratic equation step by step",
                "Help me plan today's study schedule",
                "Translate an English paragraph to Urdu"
            )
            AssistantId.CODDER -> listOf(
                "Build a modern responsive landing page in HTML/CSS",
                "Write a REST API endpoint with validation",
                "Debug a Kotlin coroutine Flow issue"
            )
            AssistantId.BIGAPPLE -> listOf(
                "Minimalist glowing cybernetic lightning emblem",
                "Editorial studio photo of smart glasses on dark stone"
            )
            AssistantId.MMC_BOLT -> listOf(
                "Summarize a complex topic clearly",
                "Draft a concise executive proposal",
                "Brainstorm product launch ideas"
            )
        }
    }
    val dateFormatter = remember { SimpleDateFormat("MMM d", Locale.US) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        MmcBoltLogoMark(size = 84.dp)
        Spacer(Modifier.height(18.dp))
        Text(
            text = "What can I help you with today?",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = palette.textPrimary,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "Ask anything. Your intelligence starts here.",
            style = MaterialTheme.typography.bodyMedium,
            color = palette.textSecondary,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(24.dp))
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(horizontal = 4.dp)
        ) {
            items(starterChips) { prompt ->
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = palette.secondaryBg,
                    border = BorderStroke(1.dp, palette.border),
                    modifier = Modifier.clickable { onSelectStarter(prompt) }
                ) {
                    Text(
                        text = prompt,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textPrimary,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
                    )
                }
            }
        }

        Spacer(Modifier.height(22.dp))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 580.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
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
                    Icon(
                        imageVector = Icons.Outlined.Bookmarks,
                        contentDescription = null,
                        tint = AccentBlue,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = stringResource(R.string.preset_library_title),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.textPrimary
                    )
                }
                Text(
                    text = stringResource(
                        R.string.preset_library_browse_all,
                        PresetPromptLibrary.allTemplates.size
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    color = AccentBlue,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onOpenPresetLibrary(PromptLibraryCategory.ALL) }
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                        .testTag("empty_state_open_library")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = palette.secondaryBg,
                    border = BorderStroke(1.dp, AccentEmerald.copy(alpha = 0.4f)),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onOpenPresetLibrary(PromptLibraryCategory.HOMEWORK) }
                        .testTag("empty_state_homework_library")
                ) {
                    Column(
                        modifier = Modifier
                            .background(
                                Brush.verticalGradient(
                                    listOf(AccentEmerald.copy(alpha = 0.14f), Color.Transparent)
                                )
                            )
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.preset_library_homework_card_title),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = palette.textPrimary
                        )
                        Text(
                            text = stringResource(R.string.preset_library_homework_card_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = palette.secondaryBg,
                    border = BorderStroke(1.dp, AccentPurple.copy(alpha = 0.4f)),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onOpenPresetLibrary(PromptLibraryCategory.CODING) }
                        .testTag("empty_state_coding_library")
                ) {
                    Column(
                        modifier = Modifier
                            .background(
                                Brush.verticalGradient(
                                    listOf(AccentPurple.copy(alpha = 0.14f), Color.Transparent)
                                )
                            )
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.preset_library_coding_card_title),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = palette.textPrimary
                        )
                        Text(
                            text = stringResource(R.string.preset_library_coding_card_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        if (recentConversations.isNotEmpty()) {
            Spacer(Modifier.height(28.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 580.dp),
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
                        Icon(
                            imageVector = Icons.Outlined.History,
                            contentDescription = null,
                            tint = palette.textSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = stringResource(R.string.recent_conversations_title),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.textPrimary
                        )
                    }
                    Text(
                        text = stringResource(R.string.recent_conversations_view_all),
                        style = MaterialTheme.typography.labelMedium,
                        color = AccentBlue,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onBrowseAllHistory)
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                            .testTag("recent_conversations_view_all")
                    )
                }

                recentConversations.forEach { conv ->
                    val convAssistant = AssistantId.fromRaw(conv.activeAssistant)
                    val convAccent = assistantAccentColor(convAssistant)
                    val updatedDate = conv.updatedAt?.toDate()?.let { dateFormatter.format(it) }.orEmpty()
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = palette.secondaryBg,
                        border = BorderStroke(1.dp, palette.border),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onResumeConversation(conv) }
                            .testTag("recent_conversation_card_${conv.id}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = if (convAssistant == AssistantId.MMC_BOLT) Color(0xFF030304) else convAccent.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, convAccent.copy(alpha = 0.35f)),
                                modifier = Modifier.size(34.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    AssistantBadgeIcon(
                                        assistant = convAssistant,
                                        size = if (convAssistant == AssistantId.MMC_BOLT) 34.dp else 17.dp,
                                        tint = convAccent
                                    )
                                }
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = conv.title.ifBlank { "New Chat" },
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = palette.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    if (conv.id == lastActiveConversationId) {
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = AccentBlue.copy(alpha = 0.16f)
                                        ) {
                                            Text(
                                                text = stringResource(R.string.history_badge_last_opened),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = AccentBlue,
                                                fontWeight = FontWeight.SemiBold,
                                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                            )
                                        }
                                    }
                                }
                                if (conv.lastMessagePreview.isNotBlank()) {
                                    Text(
                                        text = conv.lastMessagePreview,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.textSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Column(
                                horizontalAlignment = Alignment.End,
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = palette.elevatedBg
                                ) {
                                    Text(
                                        text = ChatFolderDefaults.normalize(conv.folder),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.textSecondary,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                                if (updatedDate.isNotEmpty() || conv.messageCount > 0L) {
                                    val meta = buildString {
                                        if (conv.messageCount > 0L) {
                                            append(stringResource(R.string.recent_conversations_messages_count, conv.messageCount.toInt()))
                                        }
                                        if (updatedDate.isNotEmpty()) {
                                            if (isNotEmpty()) append(" · ")
                                            append(updatedDate)
                                        }
                                    }
                                    Text(
                                        text = meta,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.textSecondary.copy(alpha = 0.78f)
                                    )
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
private fun ChatMessageList(
    conversationId: String?,
    messages: List<ChatMessage>,
    searchQuery: String = "",
    matchingMessageIds: Set<String> = emptySet(),
    activeMatchMessageId: String? = null,
    onClearSearch: () -> Unit = {},
    isStreaming: Boolean,
    streamingContent: String,
    streamingThoughtSummary: String,
    deepResearchProgress: DeepResearchProgress? = null,
    streamingGroundingSources: List<GroundingSource> = emptyList(),
    thinkingModeEnabled: Boolean,
    isGeneratingImageInChat: Boolean,
    generatingImageRequest: ChatImageCommand?,
    selectedAssistant: AssistantId,
    autoScrollPrefEnabled: Boolean,
    speakingMessageId: String?,
    onToggleSpeak: (ChatMessage) -> Unit,
    onCopy: (String) -> Unit,
    onEdit: (ChatMessage) -> Unit,
    onRegenerate: () -> Unit,
    onFeedback: (String, AssistantId, String) -> Unit,
    onOpenCodderWorkspace: (List<CodeArtifact>) -> Unit,
    onOpenBigAppleStudio: () -> Unit,
    onPreviewImage: (ImagePreviewData) -> Unit
) {
    val palette = LocalMmcColors.current
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    var autoScrollEnabled by remember(conversationId, autoScrollPrefEnabled) {
        mutableStateOf(autoScrollPrefEnabled)
    }
    var isProgrammaticScroll by remember(conversationId) { mutableStateOf(false) }

    val seenMessageIds = remember(conversationId) { mutableSetOf<String>() }
    var historySeeded by remember(conversationId) { mutableStateOf(false) }
    if (!historySeeded && messages.isNotEmpty()) {
        MessageEntranceTracker.seedExistingConversationHistory(
            messageIds = messages.map { it.id },
            seenIds = seenMessageIds
        )
        historySeeded = true
    }

    val anchorIndex by remember(messages.size, isStreaming, isGeneratingImageInChat) {
        derivedStateOf {
            messages.size +
                (if (isStreaming) 1 else 0) +
                (if (isGeneratingImageInChat) 1 else 0)
        }
    }
    val currentAnchorIndex by rememberUpdatedState(anchorIndex)
    val currentStreamingLength by rememberUpdatedState(streamingContent.length)

    val isAtBottom by remember {
        derivedStateOf {
            val layoutInfo = listState.layoutInfo
            val totalCount = layoutInfo.totalItemsCount
            if (totalCount == 0) {
                true
            } else {
                val lastVisible = layoutInfo.visibleItemsInfo.lastOrNull()
                lastVisible != null &&
                    lastVisible.index >= totalCount - 2 &&
                    (lastVisible.index == totalCount - 1 ||
                        (lastVisible.offset + lastVisible.size) <= layoutInfo.viewportEndOffset + 48)
            }
        }
    }

    // Detect manual drag gestures so scrolling up pauses forced auto-scroll without jitter.
    LaunchedEffect(listState, conversationId) {
        listState.interactionSource.interactions.collect { interaction ->
            if (interaction is DragInteraction.Start && !isProgrammaticScroll) {
                autoScrollEnabled = false
            }
        }
    }

    // Also pause auto-scroll if a non-drag scroll (e.g. fling/wheel) moves away from bottom.
    LaunchedEffect(listState.isScrollInProgress, isAtBottom, autoScrollPrefEnabled) {
        if (listState.isScrollInProgress && !isProgrammaticScroll && !isAtBottom) {
            autoScrollEnabled = false
        } else if (isAtBottom && autoScrollPrefEnabled) {
            autoScrollEnabled = true
        }
    }

    // Snap cleanly to the latest message when switching conversations.
    LaunchedEffect(conversationId, autoScrollPrefEnabled) {
        autoScrollEnabled = autoScrollPrefEnabled
        if (autoScrollPrefEnabled && currentAnchorIndex > 0) {
            isProgrammaticScroll = true
            try {
                listState.scrollToItem(currentAnchorIndex)
            } finally {
                isProgrammaticScroll = false
            }
        }
    }

    // Scroll cleanly to the active search hit in Find mode.
    LaunchedEffect(activeMatchMessageId, messages) {
        val targetId = activeMatchMessageId ?: return@LaunchedEffect
        val targetIdx = messages.indexOfFirst { it.id == targetId }
        if (targetIdx >= 0) {
            isProgrammaticScroll = true
            try {
                listState.animateScrollToItem(targetIdx)
            } finally {
                isProgrammaticScroll = false
            }
        }
    }

    // Re-engage auto-scroll whenever a new message is added, image synthesis starts, or streaming updates.
    LaunchedEffect(messages.size, isStreaming, isGeneratingImageInChat, autoScrollPrefEnabled, searchQuery) {
        if (searchQuery.isNotBlank()) return@LaunchedEffect
        val lastIsUser = messages.lastOrNull()?.role == "user"
        if (autoScrollPrefEnabled && (lastIsUser || isStreaming || isGeneratingImageInChat)) {
            autoScrollEnabled = true
        }
        if (autoScrollPrefEnabled && autoScrollEnabled && currentAnchorIndex > 0) {
            isProgrammaticScroll = true
            try {
                listState.animateScrollToItem(currentAnchorIndex)
            } finally {
                isProgrammaticScroll = false
            }
        }
    }

    // Continuously follow the bottom of the growing AI bubble during streaming using conflation.
    LaunchedEffect(isStreaming, autoScrollEnabled, autoScrollPrefEnabled, searchQuery) {
        if (!autoScrollPrefEnabled || !isStreaming || !autoScrollEnabled || searchQuery.isNotBlank()) return@LaunchedEffect
        snapshotFlow {
            val streamingItemHeight = listState.layoutInfo.visibleItemsInfo
                .firstOrNull { it.key == "streaming_bubble" }
                ?.size ?: 0
            currentStreamingLength to streamingItemHeight
        }
            .conflate()
            .collect {
                if (autoScrollPrefEnabled && autoScrollEnabled && searchQuery.isBlank() && currentAnchorIndex > 0) {
                    isProgrammaticScroll = true
                    try {
                        listState.animateScrollToItem(currentAnchorIndex)
                    } finally {
                        isProgrammaticScroll = false
                    }
                }
            }
    }

    val lastAssistantId = remember(messages) {
        messages.lastOrNull { it.role == "assistant" }?.id
    }

    Box(modifier = Modifier.fillMaxSize()) {
        if (messages.isEmpty() && searchQuery.isNotBlank() && !isStreaming && !isGeneratingImageInChat) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = palette.secondaryBg,
                border = BorderStroke(1.dp, palette.border),
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(24.dp)
                    .widthIn(max = 420.dp)
                    .testTag("chat_search_empty_state")
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = AccentBlue.copy(alpha = 0.14f),
                        modifier = Modifier.size(48.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Outlined.Search,
                                contentDescription = null,
                                tint = AccentBlue,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                    Text(
                        text = stringResource(R.string.chat_search_no_matches_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.textPrimary,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = stringResource(R.string.chat_search_no_matches_desc, searchQuery.trim()),
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textSecondary,
                        textAlign = TextAlign.Center
                    )
                    OutlinedButton(
                        onClick = onClearSearch,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("chat_search_empty_clear_button")
                    ) {
                        Text(stringResource(R.string.chat_search_clear_filter))
                    }
                }
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                itemsIndexed(messages, key = { _, m -> m.id }) { _, message ->
                    val isUserMessage = message.role == "user"
                    val isSearchMatch = searchQuery.isNotBlank() && message.id in matchingMessageIds
                    val isActiveSearchMatch = message.id == activeMatchMessageId
                    val shouldAnimateEntrance = remember(message.id, searchQuery) {
                        searchQuery.isBlank() && message.id !in seenMessageIds
                    }
                    AnimatedChatMessageEntrance(
                        messageId = message.id,
                        isUser = isUserMessage,
                        shouldAnimate = shouldAnimateEntrance,
                        onAnimationStarted = {
                            MessageEntranceTracker.consumeAnimationEligibility(message.id, seenMessageIds)
                        },
                        modifier = Modifier.animateItem(
                            fadeInSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing),
                            placementSpec = spring(
                                dampingRatio = 0.9f,
                                stiffness = Spring.StiffnessMediumLow
                            )
                        )
                    ) {
                        if (isUserMessage) {
                            UserMessageBubble(
                                message = message,
                                searchQuery = searchQuery,
                                isSearchMatch = isSearchMatch,
                                isActiveSearchMatch = isActiveSearchMatch,
                                onEdit = { onEdit(message) },
                                onPreviewImage = onPreviewImage
                            )
                        } else {
                            AssistantMessageItem(
                                message = message,
                                isLastAssistant = message.id == lastAssistantId && !isStreaming && !isGeneratingImageInChat,
                                isSpeaking = speakingMessageId == message.id,
                                searchQuery = searchQuery,
                                isSearchMatch = isSearchMatch,
                                isActiveSearchMatch = isActiveSearchMatch,
                                onToggleSpeak = { onToggleSpeak(message) },
                                onCopy = onCopy,
                                onRegenerate = onRegenerate,
                                onFeedback = onFeedback,
                                onOpenCodderWorkspace = onOpenCodderWorkspace,
                                onPreviewImage = onPreviewImage
                            )
                        }
                    }
                }

            if (isGeneratingImageInChat) {
                item(key = "image_generating_bubble") {
                    GeneratingImageChatBubble(
                        prompt = generatingImageRequest?.prompt ?: "Synthesizing artwork…",
                        style = generatingImageRequest?.style ?: com.example.domain.model.BigAppleStyle.REALISTIC,
                        aspectRatio = generatingImageRequest?.aspectRatio ?: com.example.domain.model.BigAppleAspectRatio.SQUARE_1_1,
                        modifier = Modifier.animateItem(
                            fadeInSpec = tween(durationMillis = 200),
                            placementSpec = spring(
                                dampingRatio = 0.9f,
                                stiffness = Spring.StiffnessMediumLow
                            )
                        )
                    )
                }
            }

            if (isStreaming) {
                item(key = "streaming_bubble") {
                    StreamingAssistantBubble(
                        assistant = selectedAssistant,
                        content = streamingContent,
                        thoughtSummary = streamingThoughtSummary,
                        deepResearchProgress = deepResearchProgress,
                        streamingGroundingSources = streamingGroundingSources,
                        thinkingModeEnabled = thinkingModeEnabled
                    )
                }
            }

                // Bottom anchor keeps tall streaming responses scrolled all the way to the newest line.
                item(key = "chat_bottom_anchor") {
                    Spacer(modifier = Modifier.height(1.dp))
                }
            }
        }

        AnimatedVisibility(
            visible = !isAtBottom && (messages.isNotEmpty() || isStreaming || isGeneratingImageInChat),
            enter = fadeIn() + scaleIn(initialScale = 0.85f),
            exit = fadeOut() + scaleOut(targetScale = 0.85f),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 16.dp, bottom = 12.dp)
        ) {
            SmallFloatingActionButton(
                onClick = {
                    autoScrollEnabled = true
                    scope.launch {
                        isProgrammaticScroll = true
                        try {
                            val maxIdx = (listState.layoutInfo.totalItemsCount - 1).coerceAtLeast(0)
                            listState.animateScrollToItem(anchorIndex.coerceIn(0, maxIdx))
                        } finally {
                            isProgrammaticScroll = false
                        }
                    }
                },
                shape = CircleShape,
                containerColor = palette.elevatedBg,
                contentColor = palette.textPrimary,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("scroll_to_bottom_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = "Scroll to latest message"
                )
            }
        }
    }
}

@Composable
private fun UserMessageBubble(
    message: ChatMessage,
    searchQuery: String = "",
    isSearchMatch: Boolean = false,
    isActiveSearchMatch: Boolean = false,
    onEdit: () -> Unit,
    onPreviewImage: (ImagePreviewData) -> Unit
) {
    val palette = LocalMmcColors.current
    val imageFileExists by produceState(initialValue = false, key1 = message.localImagePath) {
        val path = message.localImagePath
        value = withContext(Dispatchers.IO) { !path.isNullOrBlank() && File(path).exists() }
    }
    val bubbleBorderColor = when {
        isActiveSearchMatch -> AccentBlue
        isSearchMatch -> AccentPurple.copy(alpha = 0.65f)
        else -> palette.border
    }
    val bubbleBorderWidth = if (isActiveSearchMatch || isSearchMatch) 1.5.dp else 1.dp
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.End
    ) {
        Surface(
            shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomStart = 18.dp, bottomEnd = 6.dp),
            color = palette.userBubbleBg,
            border = BorderStroke(bubbleBorderWidth, bubbleBorderColor),
            modifier = Modifier.widthIn(max = 560.dp)
        ) {
            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                if (imageFileExists && !message.localImagePath.isNullOrBlank()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(160.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                onPreviewImage(
                                    ImagePreviewData(
                                        model = File(message.localImagePath),
                                        title = message.attachmentName ?: "Attached Image",
                                        prompt = message.content.takeIf { it.isNotBlank() },
                                        localFilePath = message.localImagePath
                                    )
                                )
                            }
                            .testTag("user_message_image_preview")
                    ) {
                        AsyncImage(
                            model = File(message.localImagePath),
                            contentDescription = message.attachmentName ?: "Attached image",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                } else if (!message.attachmentName.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = AccentBlue.copy(alpha = 0.14f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Outlined.Description, null, tint = AccentBlue, modifier = Modifier.size(14.dp))
                            Text(message.attachmentName, style = MaterialTheme.typography.labelSmall, color = AccentBlue)
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                }

                val highlightedContent = remember(message.content, searchQuery, isSearchMatch, palette.textPrimary) {
                    if (isSearchMatch && searchQuery.isNotBlank()) {
                        ConversationSearchHelper.buildHighlightedText(
                            text = message.content,
                            rawQuery = searchQuery,
                            highlightBg = AccentBlue.copy(alpha = 0.34f),
                            highlightTextColor = palette.textPrimary
                        )
                    } else {
                        AnnotatedString(message.content)
                    }
                }
                Text(
                    text = highlightedContent,
                    style = MaterialTheme.typography.bodyLarge,
                    color = palette.textPrimary
                )
                if (message.edited) {
                    Text(
                        text = "(edited)",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary
                    )
                }
            }
        }
        Row(
            modifier = Modifier.padding(top = 2.dp),
            horizontalArrangement = Arrangement.End
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onEdit)
                    .padding(horizontal = 6.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Icon(Icons.Outlined.Edit, contentDescription = "Edit message", tint = palette.textSecondary, modifier = Modifier.size(13.dp))
                Text("Edit", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AssistantMessageItem(
    message: ChatMessage,
    isLastAssistant: Boolean,
    isSpeaking: Boolean,
    searchQuery: String = "",
    isSearchMatch: Boolean = false,
    isActiveSearchMatch: Boolean = false,
    onToggleSpeak: () -> Unit,
    onCopy: (String) -> Unit,
    onRegenerate: () -> Unit,
    onFeedback: (String, AssistantId, String) -> Unit,
    onOpenCodderWorkspace: (List<CodeArtifact>) -> Unit,
    onPreviewImage: (ImagePreviewData) -> Unit
) {
    val palette = LocalMmcColors.current
    val clipboard = LocalClipboardManager.current
    val haptic = LocalHapticFeedback.current
    val uriHandler = LocalUriHandler.current
    val assistant = AssistantId.fromRaw(message.assistantId)
    val accent = assistantAccentColor(assistant)
    var copied by remember(message.id) { mutableStateOf(false) }
    val imageFileExists by produceState(initialValue = false, key1 = message.localImagePath) {
        val path = message.localImagePath
        value = withContext(Dispatchers.IO) { !path.isNullOrBlank() && File(path).exists() }
    }

    LaunchedEffect(copied) {
        if (copied) {
            delay(2_000L)
            copied = false
        }
    }

    val copyButtonBg by animateColorAsState(
        targetValue = if (copied) AccentEmerald.copy(alpha = 0.16f) else palette.elevatedBg.copy(alpha = 0.72f),
        animationSpec = tween(durationMillis = 180),
        label = "copyButtonBg"
    )
    val copyButtonBorder by animateColorAsState(
        targetValue = if (copied) AccentEmerald.copy(alpha = 0.5f) else palette.border,
        animationSpec = tween(durationMillis = 180),
        label = "copyButtonBorder"
    )
    val copyButtonTint by animateColorAsState(
        targetValue = if (copied) AccentEmerald else palette.textPrimary,
        animationSpec = tween(durationMillis = 180),
        label = "copyButtonTint"
    )
    val speakButtonBg by animateColorAsState(
        targetValue = if (isSpeaking) AccentBlue.copy(alpha = 0.18f) else palette.elevatedBg.copy(alpha = 0.65f),
        animationSpec = tween(durationMillis = 180),
        label = "speakButtonBg"
    )
    val speakButtonBorder by animateColorAsState(
        targetValue = if (isSpeaking) AccentBlue.copy(alpha = 0.6f) else palette.border,
        animationSpec = tween(durationMillis = 180),
        label = "speakButtonBorder"
    )
    val speakButtonTint by animateColorAsState(
        targetValue = if (isSpeaking) AccentBlue else palette.textSecondary,
        animationSpec = tween(durationMillis = 180),
        label = "speakButtonTint"
    )
    val speakLabel = if (isSpeaking) {
        stringResource(R.string.tts_stop)
    } else {
        stringResource(R.string.tts_listen)
    }
    val speakContentDesc = if (isSpeaking) {
        stringResource(R.string.tts_stop_cd)
    } else {
        stringResource(R.string.tts_listen_cd)
    }
    val canSpeak = message.content.isNotBlank()

    val cardBorderColor = when {
        isActiveSearchMatch -> AccentBlue
        isSearchMatch -> AccentPurple.copy(alpha = 0.65f)
        else -> palette.border.copy(alpha = 0.85f)
    }
    val cardBorderWidth = if (isActiveSearchMatch || isSearchMatch) 1.5.dp else 1.dp

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = palette.secondaryBg.copy(alpha = 0.52f),
        border = BorderStroke(cardBorderWidth, cardBorderColor),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("assistant_response_card_${message.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Card Header: Assistant Badge + Name + Listen / Stop TTS Control
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = if (assistant == AssistantId.MMC_BOLT) Color(0xFF030304) else accent.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.4f)),
                        modifier = Modifier.size(28.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            AssistantBadgeIcon(
                                assistant = assistant,
                                size = if (assistant == AssistantId.MMC_BOLT) 28.dp else 15.dp,
                                tint = accent
                            )
                        }
                    }
                    Text(
                        text = assistant.displayName,
                        style = MaterialTheme.typography.labelMedium,
                        color = accent,
                        fontWeight = FontWeight.Bold
                    )
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = speakButtonBg,
                    border = BorderStroke(1.dp, speakButtonBorder),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(enabled = canSpeak) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onToggleSpeak()
                        }
                        .testTag("tts_speak_button_${message.id}")
                        .semantics { stateDescription = speakContentDesc }
                ) {
                    AnimatedContent(
                        targetState = isSpeaking,
                        label = "ttsButtonState"
                    ) { active ->
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = if (active) Icons.Rounded.Stop else Icons.AutoMirrored.Rounded.VolumeUp,
                                contentDescription = speakContentDesc,
                                tint = speakButtonTint,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = speakLabel,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = speakButtonTint,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            val matchedSnippets = remember(message.content, searchQuery, isSearchMatch) {
                if (isSearchMatch && searchQuery.isNotBlank()) {
                    ConversationSearchHelper.extractMatchSnippets(
                        content = message.content,
                        rawQuery = searchQuery
                    )
                } else {
                    emptyList()
                }
            }
            SearchMatchedSnippetsStrip(
                snippets = matchedSnippets,
                query = searchQuery,
                isActiveMatch = isActiveSearchMatch
            )

            if (imageFileExists && !message.localImagePath.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = palette.secondaryBg,
                    border = BorderStroke(1.dp, palette.border),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable {
                            onPreviewImage(
                                ImagePreviewData(
                                    model = File(message.localImagePath),
                                    title = if (assistant == AssistantId.BIGAPPLE) "AI Image Studio Artwork" else "${assistant.displayName} Artwork",
                                    prompt = message.content,
                                    subtitle = message.attachmentName ?: "AI Generated Image",
                                    localFilePath = message.localImagePath,
                                    showStudioShortcut = true
                                )
                            )
                        }
                        .testTag("assistant_generated_image_card")
                ) {
                    Box(modifier = Modifier.fillMaxWidth().height(260.dp)) {
                        AsyncImage(
                            model = File(message.localImagePath),
                            contentDescription = message.content,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                        if (!message.attachmentName.isNullOrBlank()) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = Color.Black.copy(alpha = 0.65f),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(10.dp)
                            ) {
                                Text(
                                    text = message.attachmentName,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color.Black.copy(alpha = 0.68f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f)),
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ZoomOutMap,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = stringResource(R.string.image_preview_expand_badge),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White
                                )
                            }
                        }
                    }
                }
            }

            val extractedSources = remember(message.content) {
                GroundingMarkdownFormatter.extractSourcesFromMarkdown(message.content)
            }
            val renderedContent = remember(message.content, extractedSources) {
                if (extractedSources.isNotEmpty()) {
                    GroundingMarkdownFormatter.stripSourcesFooter(message.content)
                } else {
                    message.content
                }
            }
            MarkdownMessageContent(
                content = renderedContent,
                onOpenInCodderWorkspace = onOpenCodderWorkspace
            )

            if (extractedSources.isNotEmpty()) {
                GroundingSourcesRow(
                    sources = extractedSources,
                    onOpenUrl = { url ->
                        runCatching { uriHandler.openUri(url) }
                    }
                )
            }

            HorizontalDivider(color = palette.border.copy(alpha = 0.55f))

            // Action row: Copy to Clipboard button + feedback & regenerate controls
            val isUpSelected = message.feedback == "up"
            val isDownSelected = message.feedback == "down"
            val upScale by animateFloatAsState(
                targetValue = if (isUpSelected) 1.12f else 1f,
                animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
                label = "thumbUpScale"
            )
            val downScale by animateFloatAsState(
                targetValue = if (isDownSelected) 1.12f else 1f,
                animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
                label = "thumbDownScale"
            )
            val upLabel = if (isUpSelected) {
                stringResource(R.string.feedback_helpful_selected)
            } else {
                stringResource(R.string.feedback_helpful)
            }
            val downLabel = if (isDownSelected) {
                stringResource(R.string.feedback_not_helpful_selected)
            } else {
                stringResource(R.string.feedback_not_helpful)
            }
            val copyLabel = if (copied) {
                stringResource(R.string.copied_to_clipboard)
            } else {
                stringResource(R.string.copy_to_clipboard)
            }
            val canCopyText = message.content.isNotBlank()

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = copyButtonBg,
                    border = BorderStroke(1.dp, copyButtonBorder),
                    modifier = Modifier
                        .align(Alignment.CenterVertically)
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(enabled = canCopyText) {
                            val textToCopy = message.content.trim()
                            clipboard.setText(AnnotatedString(textToCopy))
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            copied = true
                            onCopy(textToCopy)
                        }
                        .testTag("copy_response_button_${message.id}")
                        .semantics { stateDescription = copyLabel }
                ) {
                    AnimatedContent(
                        targetState = copied,
                        label = "copyResponseButtonState"
                    ) { isCopied ->
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = if (isCopied) Icons.Rounded.Check else Icons.Outlined.ContentCopy,
                                contentDescription = copyLabel,
                                tint = copyButtonTint,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = stringResource(
                                    if (isCopied) R.string.copied_to_clipboard else R.string.copy_to_clipboard
                                ),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = copyButtonTint,
                                maxLines = 1
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.align(Alignment.CenterVertically),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { onFeedback(message.id, assistant, "up") },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("feedback_up_button_${message.id}")
                            .semantics { stateDescription = upLabel }
                    ) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isUpSelected) AccentBlue.copy(alpha = 0.16f) else Color.Transparent
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isUpSelected) Icons.Rounded.ThumbUp else Icons.Outlined.ThumbUp,
                                contentDescription = upLabel,
                                tint = if (isUpSelected) AccentBlue else palette.textSecondary,
                                modifier = Modifier
                                    .size(16.dp)
                                    .scale(upScale)
                            )
                        }
                    }

                    IconButton(
                        onClick = { onFeedback(message.id, assistant, "down") },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("feedback_down_button_${message.id}")
                            .semantics { stateDescription = downLabel }
                    ) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isDownSelected) Color(0xFFEF4444).copy(alpha = 0.16f) else Color.Transparent
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isDownSelected) Icons.Rounded.ThumbDown else Icons.Outlined.ThumbDown,
                                contentDescription = downLabel,
                                tint = if (isDownSelected) Color(0xFFEF4444) else palette.textSecondary,
                                modifier = Modifier
                                    .size(16.dp)
                                    .scale(downScale)
                            )
                        }
                    }

                    if (isLastAssistant) {
                        IconButton(
                            onClick = onRegenerate,
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Refresh,
                                contentDescription = "Regenerate response",
                                tint = palette.textSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }

                    AnimatedVisibility(
                        visible = isUpSelected || isDownSelected,
                        enter = fadeIn(),
                        exit = fadeOut()
                    ) {
                        val pillAccent = if (isUpSelected) AccentBlue else Color(0xFFEF4444)
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = pillAccent.copy(alpha = 0.12f),
                            border = BorderStroke(1.dp, pillAccent.copy(alpha = 0.3f)),
                            modifier = Modifier.padding(start = 4.dp)
                        ) {
                            Text(
                                text = if (isUpSelected) {
                                    stringResource(R.string.feedback_badge_up)
                                } else {
                                    stringResource(R.string.feedback_badge_down)
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = pillAccent,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StreamingAssistantBubble(
    assistant: AssistantId,
    content: String,
    thoughtSummary: String,
    deepResearchProgress: DeepResearchProgress? = null,
    streamingGroundingSources: List<GroundingSource> = emptyList(),
    thinkingModeEnabled: Boolean
) {
    val accent = assistantAccentColor(assistant)
    val uriHandler = LocalUriHandler.current
    val density = LocalDensity.current.density
    val alpha = remember { Animatable(0f) }
    val offsetY = remember { Animatable(12f) }

    LaunchedEffect(Unit) {
        launch {
            alpha.animateTo(1f, tween(durationMillis = 200, easing = FastOutSlowInEasing))
        }
        launch {
            offsetY.animateTo(
                0f,
                spring(dampingRatio = 0.88f, stiffness = Spring.StiffnessMediumLow)
            )
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                this.alpha = alpha.value
                this.translationY = offsetY.value * density
            },
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Top
    ) {
        Surface(
            shape = CircleShape,
            color = if (assistant == AssistantId.MMC_BOLT) Color(0xFF030304) else accent.copy(alpha = 0.16f),
            border = BorderStroke(1.dp, accent.copy(alpha = 0.4f)),
            modifier = Modifier.size(30.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                AssistantBadgeIcon(
                    assistant = assistant,
                    size = if (assistant == AssistantId.MMC_BOLT) 30.dp else 16.dp,
                    tint = accent
                )
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (deepResearchProgress != null) {
                DeepResearchProgressCard(progress = deepResearchProgress)
            }

            AnimatedStreamingThinkingBlock(
                assistant = assistant,
                content = content,
                deepThinkingEnabled = thinkingModeEnabled,
                thoughtSummary = thoughtSummary,
                modifier = Modifier.fillMaxWidth()
            )

            if (streamingGroundingSources.isNotEmpty()) {
                GroundingSourcesRow(
                    sources = streamingGroundingSources,
                    onOpenUrl = { url ->
                        runCatching { uriHandler.openUri(url) }
                    }
                )
            }
        }
    }
}

@Composable
private fun ChatComposer(
    text: String,
    selectedAssistant: AssistantId,
    pendingAttachments: List<PendingAttachment>,
    isStreaming: Boolean,
    isEditing: Boolean,
    voiceCaptureState: VoiceCaptureState,
    voiceRmsLevel: Float,
    voiceElapsedSeconds: Int,
    preferredLanguage: String,
    handsFreeAutoSend: Boolean,
    autoReadAloud: Boolean = false,
    canSwitchToAudioRecording: Boolean = false,
    thinkingModeEnabled: Boolean,
    webSearchEnabled: Boolean = false,
    deepResearchEnabled: Boolean = false,
    isAssistantAccessible: (AssistantId) -> Boolean,
    onTextChange: (String) -> Unit,
    onToggleThinkingMode: () -> Unit,
    onToggleWebSearch: () -> Unit = {},
    onToggleDeepResearch: () -> Unit = {},
    onSend: () -> Unit,
    onStop: () -> Unit,
    onStartLiveVoice: () -> Unit = {},
    onToggleVoiceInput: () -> Unit,
    onSwitchToAudioRecording: () -> Unit = {},
    onCancelVoiceInput: () -> Unit,
    onToggleHandsFreeAutoSend: () -> Unit,
    onToggleAutoReadAloud: () -> Unit = {},
    onCancelEdit: () -> Unit,
    onSelectAssistant: (AssistantId) -> Unit,
    onRemoveAttachment: (String) -> Unit,
    onPickPhoto: () -> Unit,
    onPickDocument: () -> Unit,
    onOpenPresetLibrary: () -> Unit = {},
    onOpenBigAppleShortcut: () -> Unit
) {
    val palette = LocalMmcColors.current
    var agentMenuExpanded by remember { mutableStateOf(false) }
    var attachMenuExpanded by remember { mutableStateOf(false) }
    val isListening = voiceCaptureState == VoiceCaptureState.LISTENING_SYSTEM ||
        voiceCaptureState == VoiceCaptureState.RECORDING_AUDIO
    val isTranscribingVoice = voiceCaptureState == VoiceCaptureState.TRANSCRIBING_AUDIO
    val isVoiceActive = voiceCaptureState != VoiceCaptureState.IDLE
    val micPulseScale by animateFloatAsState(
        targetValue = if (isListening) 1f + (voiceRmsLevel * 0.16f) else 1f,
        label = "micPulseScale"
    )

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = palette.secondaryBg,
        border = BorderStroke(
            width = 1.dp,
            color = if (isVoiceActive) AccentBlue.copy(alpha = 0.75f) else palette.border
        ),
        shadowElevation = 4.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
            AnimatedVisibility(
                visible = isVoiceActive,
                enter = fadeIn(tween(150)) + expandVertically(),
                exit = fadeOut(tween(120)) + shrinkVertically()
            ) {
                VoiceDictationBanner(
                    captureState = voiceCaptureState,
                    rmsLevel = voiceRmsLevel,
                    elapsedSeconds = voiceElapsedSeconds,
                    preferredLanguage = preferredLanguage,
                    hasExistingDraft = text.isNotBlank(),
                    handsFreeAutoSend = handsFreeAutoSend,
                    onToggleHandsFreeAutoSend = onToggleHandsFreeAutoSend,
                    autoReadAloud = autoReadAloud,
                    onToggleAutoReadAloud = onToggleAutoReadAloud,
                    canSwitchToAudioRecording = canSwitchToAudioRecording,
                    onSwitchToAudioRecording = onSwitchToAudioRecording,
                    onCancel = onCancelVoiceInput,
                    onDoneOrSend = onToggleVoiceInput,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
            }

            if (isEditing) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Editing previous message",
                        style = MaterialTheme.typography.labelSmall,
                        color = AccentBlue
                    )
                    Text(
                        text = "Cancel",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary,
                        modifier = Modifier.clickable(onClick = onCancelEdit)
                    )
                }
            }

            if (pendingAttachments.isNotEmpty()) {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(bottom = 8.dp)
                ) {
                    items(pendingAttachments, key = { it.id }) { att ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = palette.elevatedBg,
                            border = BorderStroke(1.dp, palette.border)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (att.bitmap != null) {
                                    Image(
                                        bitmap = att.bitmap.asImageBitmap(),
                                        contentDescription = att.name,
                                        modifier = Modifier.size(26.dp).clip(RoundedCornerShape(6.dp)),
                                        contentScale = ContentScale.Crop
                                    )
                                } else {
                                    Icon(Icons.Outlined.Description, null, tint = AccentBlue, modifier = Modifier.size(16.dp))
                                }
                                Column(modifier = Modifier.widthIn(max = 140.dp)) {
                                    Text(
                                        text = att.name,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val summary = att.summaryLabel
                                    if (!summary.isNullOrBlank()) {
                                        Text(
                                            text = summary,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = AccentBlue,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Remove attachment",
                                    tint = palette.textSecondary,
                                    modifier = Modifier.size(15.dp).clickable { onRemoveAttachment(att.id) }
                                )
                            }
                        }
                    }
                }
            }

            // Text Input
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
            ) {
                if (text.isEmpty()) {
                    Text(
                        text = when {
                            selectedAssistant == AssistantId.BIGAPPLE ->
                                "Describe an image to generate with Gemini…"
                            deepResearchEnabled ->
                                stringResource(R.string.composer_placeholder_research)
                            else ->
                                "Message ${selectedAssistant.displayName}… (or /image …)"
                        },
                        style = MaterialTheme.typography.bodyLarge,
                        color = palette.textSecondary
                    )
                }
                BasicTextField(
                    value = text,
                    onValueChange = onTextChange,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = palette.textPrimary),
                    cursorBrush = SolidColor(AccentBlue),
                    maxLines = 6,
                    modifier = Modifier
                        .fillMaxWidth()
                        .onPreviewKeyEvent { keyEvent ->
                            if (keyEvent.key == Key.Enter && keyEvent.type == KeyEventType.KeyDown && !keyEvent.isShiftPressed) {
                                onSend()
                                true
                            } else {
                                false
                            }
                        }
                        .testTag("composer_text_input")
                )
            }

            Spacer(Modifier.height(6.dp))

            // Composer Bottom Controls: Attachment + In-Composer Agent Dropdown + Animated Thinking Toggle + Image Shortcut + Send/Stop
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    // Attachment Menu
                    Box {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .clickable { attachMenuExpanded = true }
                                .testTag("composer_attach_button")
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = palette.elevatedBg,
                                modifier = Modifier.size(38.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Outlined.AttachFile, contentDescription = "Attach file", tint = palette.textPrimary, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                        DropdownMenu(
                            expanded = attachMenuExpanded,
                            onDismissRequest = { attachMenuExpanded = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Photo or Homework Image") },
                                leadingIcon = { Icon(Icons.Outlined.PhotoLibrary, null) },
                                onClick = { attachMenuExpanded = false; onPickPhoto() }
                            )
                            DropdownMenuItem(
                                text = { Text("Document or Code File") },
                                leadingIcon = { Icon(Icons.Outlined.Description, null) },
                                onClick = { attachMenuExpanded = false; onPickDocument() }
                            )
                        }
                    }

                    // IN-COMPOSER AGENT DROPDOWN (CRITICAL REQUIREMENT)
                    Box {
                        val accent = assistantAccentColor(selectedAssistant)
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = accent.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .clickable { agentMenuExpanded = true }
                                .testTag("composer_agent_dropdown")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                AssistantBadgeIcon(
                                    assistant = selectedAssistant,
                                    size = 18.dp,
                                    tint = accent
                                )
                                Text(
                                    text = selectedAssistant.displayName,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = palette.textPrimary
                                )
                                Icon(
                                    imageVector = Icons.Rounded.ArrowDropDown,
                                    contentDescription = "Switch assistant",
                                    tint = palette.textSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        DropdownMenu(
                            expanded = agentMenuExpanded,
                            onDismissRequest = { agentMenuExpanded = false },
                            modifier = Modifier.width(290.dp)
                        ) {
                            AssistantId.entries.forEachIndexed { idx, assistant ->
                                val accessible = isAssistantAccessible(assistant)
                                val itemAccent = assistantAccentColor(assistant)
                                DropdownMenuItem(
                                    text = {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    Text(
                                                        text = assistant.displayName,
                                                        style = MaterialTheme.typography.labelLarge,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                    if (selectedAssistant == assistant) {
                                                        Icon(Icons.Rounded.Check, null, tint = itemAccent, modifier = Modifier.size(14.dp))
                                                    }
                                                }
                                                Text(
                                                    text = assistant.shortDescription,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = palette.textSecondary
                                                )
                                            }
                                            if (!accessible) {
                                                Surface(
                                                    shape = RoundedCornerShape(8.dp),
                                                    color = AccentPurple.copy(alpha = 0.14f)
                                                ) {
                                                    Row(
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                                                    ) {
                                                        Icon(Icons.Outlined.Lock, contentDescription = "Locked", tint = AccentPurple, modifier = Modifier.size(12.dp))
                                                        Text("Upgrade", style = MaterialTheme.typography.labelSmall, color = AccentPurple)
                                                    }
                                                }
                                            }
                                        }
                                    },
                                    leadingIcon = {
                                        AssistantBadgeIcon(
                                            assistant = assistant,
                                            size = 24.dp,
                                            tint = itemAccent
                                        )
                                    },
                                    onClick = {
                                        agentMenuExpanded = false
                                        onSelectAssistant(assistant)
                                    },
                                    modifier = Modifier.testTag("agent_option_${assistant.name.lowercase()}")
                                )
                                if (idx < AssistantId.entries.lastIndex) {
                                    HorizontalDivider(color = palette.border.copy(alpha = 0.5f))
                                }
                            }
                        }
                    }

                    // Animated Thinking Mode Toggle
                    AnimatedThinkingToggleChip(
                        enabled = thinkingModeEnabled,
                        isStreaming = isStreaming,
                        onToggle = onToggleThinkingMode
                    )

                    if (selectedAssistant != AssistantId.BIGAPPLE) {
                        WebSearchToggleChip(
                            enabled = webSearchEnabled,
                            onToggle = onToggleWebSearch
                        )
                        DeepResearchToggleChip(
                            enabled = deepResearchEnabled,
                            onToggle = onToggleDeepResearch
                        )
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = palette.elevatedBg,
                            border = BorderStroke(1.dp, AccentBlue.copy(alpha = 0.35f)),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(18.dp))
                                .clickable(enabled = !isStreaming, onClick = onOpenPresetLibrary)
                                .testTag("composer_presets_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Bookmarks,
                                    contentDescription = stringResource(R.string.preset_library_button_cd),
                                    tint = AccentBlue,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = stringResource(R.string.preset_library_button_label),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = palette.textPrimary
                                )
                            }
                        }
                    }

                    // Image Studio Shortcut
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onOpenBigAppleShortcut)
                            .testTag("composer_image_shortcut")
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = palette.elevatedBg,
                            modifier = Modifier.size(38.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Outlined.Image, contentDescription = "Open BIGAPPLE image studio", tint = palette.textSecondary, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }

                // Live Voice Conversation + Dictation Mic + Send/Stop Controls
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    if (selectedAssistant != AssistantId.BIGAPPLE) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .clickable(enabled = !isStreaming, onClick = onStartLiveVoice)
                                .testTag("composer_live_voice_button")
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = AccentPurple.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, AccentPurple.copy(alpha = 0.35f)),
                                modifier = Modifier.size(40.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Outlined.RecordVoiceOver,
                                        contentDescription = stringResource(R.string.live_voice_button_cd),
                                        tint = AccentPurple,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                            }
                        }
                    }

                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable(
                                enabled = !isStreaming && !isTranscribingVoice,
                                onClick = onToggleVoiceInput
                            )
                            .testTag("composer_voice_button")
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = if (isVoiceActive) AccentBlue.copy(alpha = 0.2f) else palette.elevatedBg,
                            border = if (isVoiceActive) BorderStroke(1.dp, AccentBlue) else null,
                            modifier = Modifier
                                .size(40.dp)
                                .scale(micPulseScale)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                if (isTranscribingVoice) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = AccentBlue
                                    )
                                } else {
                                    Icon(
                                        imageVector = if (isListening) Icons.Rounded.GraphicEq else Icons.Outlined.Mic,
                                        contentDescription = stringResource(
                                            if (isListening) R.string.voice_input_stop else R.string.voice_input_start
                                        ),
                                        tint = if (isListening) AccentBlue else palette.textSecondary,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                            }
                        }
                    }

                    if (isStreaming) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .clickable(onClick = onStop)
                                .testTag("composer_stop_button")
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = Color(0xFFEF4444),
                                modifier = Modifier.size(40.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Rounded.Stop, contentDescription = "Stop generation", tint = Color.White, modifier = Modifier.size(20.dp))
                                }
                            }
                        }
                    } else {
                        val canSend = text.isNotBlank()
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .clickable(enabled = canSend, onClick = onSend)
                                .testTag("composer_send_button")
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = Color.Transparent,
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (canSend) Brush.linearGradient(listOf(AccentBlue, AccentPurple))
                                        else Brush.linearGradient(listOf(palette.elevatedBg, palette.elevatedBg))
                                    )
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.Send,
                                        contentDescription = "Send message",
                                        tint = if (canSend) Color.White else palette.textSecondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun queryDisplayName(context: android.content.Context, uri: Uri): String? {
    return runCatching {
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (index >= 0 && cursor.moveToFirst()) cursor.getString(index) else null
        }
    }.getOrNull()
}
