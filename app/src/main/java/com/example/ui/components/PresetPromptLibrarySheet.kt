package com.example.ui.components

import android.Manifest
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Quiz
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.domain.model.AssistantId
import com.example.domain.model.PresetPromptLibrary
import com.example.domain.model.PresetPromptTemplate
import com.example.domain.model.PresetTemplateIcon
import com.example.domain.model.PromptLibraryCategory
import com.example.ui.theme.AccentAmber
import com.example.ui.theme.AccentBlue
import com.example.ui.theme.AccentEmerald
import com.example.ui.theme.AccentPurple
import com.example.ui.theme.LocalMmcColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PresetPromptLibrarySheet(
    initialCategory: PromptLibraryCategory,
    initialCustomInput: String,
    isCodderUnlocked: Boolean,
    preferredLanguage: String = "en",
    preferAudioRecording: Boolean = false,
    onTranscribeAudio: (suspend (ByteArray, String, String) -> Result<String>)? = null,
    onStatusMessage: (String) -> Unit = {},
    isAssistantAccessible: (AssistantId) -> Boolean,
    onStartTemplate: (PresetPromptTemplate, String) -> Unit,
    onEditTemplate: (PresetPromptTemplate, String) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalMmcColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var selectedCategory by remember(initialCategory) { mutableStateOf(initialCategory) }
    var selectedTag by remember { mutableStateOf<String?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var customContext by remember(initialCustomInput) { mutableStateOf(initialCustomInput) }
    var voiceStatusHint by remember { mutableStateOf<String?>(null) }

    val voiceInputManager = remember(context, scope, onTranscribeAudio) {
        VoiceInputManager(
            context = context,
            scope = scope,
            onTranscriptUpdate = { customContext = it },
            onErrorMessage = { msg ->
                voiceStatusHint = msg
                onStatusMessage(msg)
            },
            onTranscribeAudio = onTranscribeAudio
        )
    }

    DisposableEffect(voiceInputManager) {
        onDispose { voiceInputManager.destroy() }
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            voiceStatusHint = null
            voiceInputManager.startListening(
                currentComposerText = customContext,
                preferredLanguage = preferredLanguage,
                preferAudioRecording = preferAudioRecording
            )
        } else {
            val deniedMsg = context.getString(R.string.voice_permission_denied)
            voiceStatusHint = deniedMsg
            onStatusMessage(deniedMsg)
        }
    }

    val speechActivityLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = VoiceInputManager.extractSpokenResults(result.data)
            if (spoken.isNotBlank()) {
                customContext = VoiceInputManager.mergeTranscript(customContext, spoken)
            }
        }
    }

    LaunchedEffect(selectedCategory) {
        val validTags = PresetPromptLibrary.subjectTagsFor(selectedCategory)
        if (selectedTag != null && selectedTag !in validTags) {
            selectedTag = null
        }
    }

    val availableTags = remember(selectedCategory) {
        PresetPromptLibrary.subjectTagsFor(selectedCategory)
    }

    val filteredTemplates = remember(selectedCategory, searchQuery, selectedTag) {
        PresetPromptLibrary.filterTemplates(
            category = selectedCategory,
            query = searchQuery,
            subjectTag = selectedTag
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = palette.secondaryBg,
        contentColor = palette.textPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 760.dp)
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 16.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            Brush.linearGradient(listOf(AccentEmerald.copy(alpha = 0.24f), AccentBlue.copy(alpha = 0.24f)))
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Bookmarks,
                        contentDescription = null,
                        tint = AccentBlue,
                        modifier = Modifier.size(21.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.preset_library_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = palette.textPrimary
                    )
                    Text(
                        text = stringResource(R.string.preset_library_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                        maxLines = 2
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("preset_library_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.preset_library_close_cd),
                        tint = palette.textSecondary
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            // Optional Task Input / Context injector
            OutlinedTextField(
                value = customContext,
                onValueChange = { customContext = it },
                label = { Text(stringResource(R.string.preset_library_context_label)) },
                placeholder = {
                    Text(
                        stringResource(R.string.preset_library_context_hint),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                trailingIcon = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (customContext.isNotEmpty()) {
                            IconButton(
                                onClick = { customContext = "" },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Clear task input",
                                    tint = palette.textSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        IconButton(
                            enabled = !voiceInputManager.isTranscribing,
                            onClick = {
                                voiceStatusHint = null
                                if (voiceInputManager.isListening) {
                                    voiceInputManager.stopListening()
                                } else {
                                    when (voiceInputManager.resolveAvailableEngine(preferredLanguage, preferAudioRecording)) {
                                        VoiceInputEngine.SYSTEM_SPEECH,
                                        VoiceInputEngine.GEMINI_AUDIO_FALLBACK -> {
                                            val granted = ContextCompat.checkSelfPermission(
                                                context,
                                                Manifest.permission.RECORD_AUDIO
                                            ) == PackageManager.PERMISSION_GRANTED
                                            if (granted) {
                                                voiceInputManager.startListening(
                                                    currentComposerText = customContext,
                                                    preferredLanguage = preferredLanguage,
                                                    preferAudioRecording = preferAudioRecording
                                                )
                                            } else {
                                                audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                            }
                                        }
                                        VoiceInputEngine.INTENT_ACTIVITY -> {
                                            val intent = VoiceInputManager.createRecognizeSpeechIntent(
                                                preferredLanguage = preferredLanguage,
                                                promptHint = context.getString(R.string.voice_activity_prompt),
                                                callingPackage = context.packageName
                                            )
                                            try {
                                                speechActivityLauncher.launch(intent)
                                            } catch (_: ActivityNotFoundException) {
                                                val unavail = context.getString(R.string.voice_not_available)
                                                voiceStatusHint = unavail
                                                onStatusMessage(unavail)
                                            }
                                        }
                                        VoiceInputEngine.UNAVAILABLE -> {
                                            val unavail = context.getString(R.string.voice_not_available)
                                            voiceStatusHint = unavail
                                            onStatusMessage(unavail)
                                        }
                                    }
                                }
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("preset_library_voice_button")
                        ) {
                            when {
                                voiceInputManager.isTranscribing -> CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = AccentBlue
                                )
                                voiceInputManager.isListening -> Icon(
                                    imageVector = Icons.Rounded.GraphicEq,
                                    contentDescription = stringResource(R.string.voice_input_stop),
                                    tint = AccentBlue,
                                    modifier = Modifier.size(19.dp)
                                )
                                else -> Icon(
                                    imageVector = Icons.Outlined.Mic,
                                    contentDescription = stringResource(R.string.preset_library_voice_cd),
                                    tint = palette.textSecondary,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = palette.elevatedBg,
                    unfocusedContainerColor = palette.elevatedBg,
                    focusedBorderColor = AccentEmerald,
                    unfocusedBorderColor = palette.border,
                    focusedTextColor = palette.textPrimary,
                    unfocusedTextColor = palette.textPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("preset_library_context_input")
            )

            AnimatedVisibility(visible = voiceInputManager.isBusy || !voiceStatusHint.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (voiceInputManager.isBusy) AccentBlue.copy(alpha = 0.08f) else palette.elevatedBg,
                    border = BorderStroke(
                        1.dp,
                        if (voiceInputManager.isBusy) AccentBlue.copy(alpha = 0.25f) else palette.border
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            when {
                                voiceInputManager.isTranscribing -> {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(14.dp),
                                        strokeWidth = 2.dp,
                                        color = AccentBlue
                                    )
                                    Text(
                                        text = stringResource(R.string.voice_input_transcribing),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = AccentBlue
                                    )
                                }
                                voiceInputManager.isListening -> {
                                    VoiceWaveformVisualizer(rmsLevel = voiceInputManager.rmsLevel)
                                    val label = if (voiceInputManager.captureState == VoiceCaptureState.RECORDING_AUDIO) {
                                        stringResource(R.string.voice_input_recording_fallback)
                                    } else {
                                        stringResource(R.string.voice_input_listening)
                                    }
                                    Text(
                                        text = "$label ${VoiceInputManager.formatElapsedDuration(voiceInputManager.elapsedSeconds)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = AccentBlue
                                    )
                                }
                                else -> {
                                    Text(
                                        text = voiceStatusHint.orEmpty(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.textSecondary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                        if (voiceInputManager.captureState == VoiceCaptureState.LISTENING_SYSTEM && onTranscribeAudio != null) {
                            Text(
                                text = stringResource(R.string.voice_switch_audio_clip),
                                style = MaterialTheme.typography.labelSmall,
                                color = AccentBlue,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier
                                    .clickable { voiceInputManager.switchToAudioRecording() }
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                        if (voiceInputManager.isListening) {
                            Text(
                                text = stringResource(R.string.voice_input_stop),
                                style = MaterialTheme.typography.labelSmall,
                                color = AccentBlue,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier
                                    .clickable { voiceInputManager.stopListening() }
                                    .padding(horizontal = 6.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(8.dp))

            // Search templates bar
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Outlined.Search,
                        contentDescription = null,
                        tint = palette.textSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                },
                trailingIcon = if (searchQuery.isNotEmpty()) {
                    {
                        IconButton(
                            onClick = { searchQuery = "" },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Clear template search",
                                tint = palette.textSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                } else null,
                placeholder = { Text(stringResource(R.string.preset_library_search_hint)) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = palette.background,
                    unfocusedContainerColor = palette.background,
                    focusedBorderColor = AccentBlue,
                    unfocusedBorderColor = palette.border,
                    focusedTextColor = palette.textPrimary,
                    unfocusedTextColor = palette.textPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("preset_library_search")
            )

            Spacer(Modifier.height(10.dp))

            // Primary Category Filter Row
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(PromptLibraryCategory.entries, key = { it.name }) { category ->
                    val selected = selectedCategory == category
                    val count = remember(category) {
                        PresetPromptLibrary.filterTemplates(category = category).size
                    }
                    val catAccent = categoryAccentColor(category)
                    val testTagName = when (category) {
                        PromptLibraryCategory.ALL -> "preset_category_all"
                        PromptLibraryCategory.HOMEWORK -> "preset_category_homework"
                        PromptLibraryCategory.CODING -> "preset_category_coding"
                    }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) catAccent.copy(alpha = 0.16f) else palette.elevatedBg,
                        border = BorderStroke(
                            width = if (selected) 1.3.dp else 1.dp,
                            color = if (selected) catAccent.copy(alpha = 0.7f) else palette.border
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                selectedCategory = category
                            }
                            .testTag(testTagName)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = category.label,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) palette.textPrimary else palette.textSecondary
                            )
                            Surface(
                                shape = CircleShape,
                                color = if (selected) catAccent.copy(alpha = 0.24f) else palette.secondaryBg
                            ) {
                                Text(
                                    text = count.toString(),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (selected) catAccent else palette.textSecondary,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(8.dp))

            // Subject Sub-tag chips
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                item(key = "tag_all") {
                    SubjectFilterPill(
                        label = stringResource(R.string.history_filter_all),
                        selected = selectedTag == null,
                        accent = categoryAccentColor(selectedCategory),
                        onClick = { selectedTag = null }
                    )
                }
                items(availableTags, key = { it }) { tag ->
                    SubjectFilterPill(
                        label = tag,
                        selected = selectedTag == tag,
                        accent = categoryAccentColor(selectedCategory),
                        onClick = {
                            selectedTag = if (selectedTag == tag) null else tag
                        }
                    )
                }
            }

            AnimatedVisibility(
                visible = !isCodderUnlocked && selectedCategory != PromptLibraryCategory.HOMEWORK,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = AccentPurple.copy(alpha = 0.1f),
                    border = BorderStroke(1.dp, AccentPurple.copy(alpha = 0.28f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Info,
                            contentDescription = null,
                            tint = AccentPurple,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = stringResource(R.string.preset_library_codder_fallback_hint),
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textSecondary
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            HorizontalDivider(color = palette.border.copy(alpha = 0.7f))
            Spacer(Modifier.height(10.dp))

            if (filteredTemplates.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = palette.elevatedBg,
                    border = BorderStroke(1.dp, palette.border),
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .testTag("preset_library_empty_state")
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Search,
                            contentDescription = null,
                            tint = AccentBlue,
                            modifier = Modifier.size(28.dp)
                        )
                        Text(
                            text = stringResource(R.string.preset_library_empty_title),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.textPrimary
                        )
                        Text(
                            text = stringResource(R.string.preset_library_empty_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary
                        )
                        OutlinedButton(
                            onClick = {
                                searchQuery = ""
                                selectedTag = null
                                selectedCategory = PromptLibraryCategory.ALL
                            },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Text(stringResource(R.string.history_clear_filters))
                        }
                    }
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .heightIn(max = 460.dp)
                        .testTag("preset_library_list")
                ) {
                    items(filteredTemplates, key = { it.id }) { template ->
                        val resolvedAssistant = PresetPromptLibrary.resolveAssistantForTemplate(
                            template = template,
                            isAssistantAccessible = isAssistantAccessible
                        )
                        PresetTemplateCard(
                            template = template,
                            resolvedAssistant = resolvedAssistant,
                            onStart = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onStartTemplate(template, customContext)
                            },
                            onEdit = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onEditTemplate(template, customContext)
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SubjectFilterPill(
    label: String,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit
) {
    val palette = LocalMmcColors.current
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = if (selected) accent.copy(alpha = 0.16f) else palette.background,
        border = BorderStroke(
            width = 1.dp,
            color = if (selected) accent.copy(alpha = 0.55f) else palette.border.copy(alpha = 0.8f)
        ),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(999.dp))
            .clickable(onClick = onClick)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) accent else palette.textSecondary,
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PresetTemplateCard(
    template: PresetPromptTemplate,
    resolvedAssistant: AssistantId,
    onStart: () -> Unit,
    onEdit: () -> Unit
) {
    val palette = LocalMmcColors.current
    val categoryAccent = categoryAccentColor(template.category)
    val assistantAccent = assistantAccentColor(resolvedAssistant)

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = palette.elevatedBg,
        border = BorderStroke(1.dp, categoryAccent.copy(alpha = 0.28f)),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onStart)
            .testTag("preset_card_${template.id}")
    ) {
        Column(
            modifier = Modifier
                .background(
                    Brush.horizontalGradient(
                        listOf(categoryAccent.copy(alpha = 0.08f), Color.Transparent)
                    )
                )
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(categoryAccent.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = iconForPresetTemplate(template.icon),
                        contentDescription = null,
                        tint = categoryAccent,
                        modifier = Modifier.size(18.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = template.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = palette.textPrimary
                    )
                    Text(
                        text = template.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                PresetMetaBadge(
                    label = template.subjectTag,
                    accent = categoryAccent
                )
                PresetMetaBadge(
                    label = resolvedAssistant.displayName,
                    accent = assistantAccent
                )
                if (template.recommendedThinking) {
                    PresetMetaBadge(
                        label = stringResource(R.string.preset_library_badge_think),
                        accent = AccentPurple,
                        icon = Icons.Outlined.Psychology
                    )
                }
                if (template.recommendedWebSearch) {
                    PresetMetaBadge(
                        label = stringResource(R.string.preset_library_badge_web),
                        accent = AccentBlue,
                        icon = Icons.Outlined.Public
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = palette.background.copy(alpha = 0.72f),
                border = BorderStroke(1.dp, palette.border.copy(alpha = 0.6f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = template.inputHint,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onEdit,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("preset_edit_${template.id}")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Edit,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(Modifier.size(5.dp))
                    Text(
                        text = stringResource(R.string.preset_library_edit_action),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Spacer(Modifier.size(8.dp))

                Button(
                    onClick = onStart,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = categoryAccent,
                        contentColor = Color.White
                    ),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("preset_start_${template.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.size(4.dp))
                    Text(
                        text = stringResource(R.string.preset_library_start_action),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun PresetMetaBadge(
    label: String,
    accent: Color,
    icon: ImageVector? = null
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = accent.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.3f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(12.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = accent
            )
        }
    }
}

private fun categoryAccentColor(category: PromptLibraryCategory): Color = when (category) {
    PromptLibraryCategory.ALL -> AccentBlue
    PromptLibraryCategory.HOMEWORK -> AccentEmerald
    PromptLibraryCategory.CODING -> AccentPurple
}

private fun iconForPresetTemplate(icon: PresetTemplateIcon): ImageVector = when (icon) {
    PresetTemplateIcon.MATH -> Icons.Outlined.Calculate
    PresetTemplateIcon.SCIENCE -> Icons.Outlined.Science
    PresetTemplateIcon.WRITING -> Icons.Outlined.Description
    PresetTemplateIcon.FLASHCARDS -> Icons.Outlined.Quiz
    PresetTemplateIcon.READING -> Icons.Outlined.School
    PresetTemplateIcon.TRANSLATE -> Icons.Outlined.Translate
    PresetTemplateIcon.HISTORY -> Icons.Outlined.History
    PresetTemplateIcon.SCHEDULE -> Icons.Outlined.Timer
    PresetTemplateIcon.DEBUG -> Icons.Outlined.BugReport
    PresetTemplateIcon.COMPOSE_UI -> Icons.Outlined.Tune
    PresetTemplateIcon.ARCHITECTURE -> Icons.Outlined.Build
    PresetTemplateIcon.API -> Icons.Outlined.Public
    PresetTemplateIcon.SQL -> Icons.Outlined.Storage
    PresetTemplateIcon.TEST_SUITE -> Icons.Outlined.CheckCircle
    PresetTemplateIcon.FRONTEND -> Icons.Outlined.Language
    PresetTemplateIcon.REFACTOR -> Icons.Outlined.AutoAwesome
}
