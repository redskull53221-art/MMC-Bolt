package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DriveFileRenameOutline
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.AssistantId
import com.example.domain.model.ChatFolderDefaults
import com.example.domain.model.Conversation
import com.example.domain.model.ConversationHistoryHelper
import com.example.domain.model.MatchedConversationResult
import com.example.ui.screens.FolderPickerDialog
import com.example.ui.theme.AccentBlue
import com.example.ui.theme.AccentEmerald
import com.example.ui.theme.AccentPurple
import com.example.ui.theme.LocalMmcColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConversationHistorySheet(
    conversations: List<Conversation>,
    smartSearchMatches: List<MatchedConversationResult> = emptyList(),
    totalSavedConversations: Int,
    totalSavedMessages: Int,
    allFolders: List<String>,
    activeConversationId: String?,
    lastActiveConversationId: String?,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    onSelectConversation: (Conversation) -> Unit,
    onNewChat: () -> Unit,
    onRenameConversation: (String, String) -> Unit,
    onMoveFolder: (String, String) -> Unit,
    onDeleteConversation: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalMmcColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var selectedAssistantFilter by remember { mutableStateOf<AssistantId?>(null) }
    var selectedFolderFilter by remember { mutableStateOf(ChatFolderDefaults.ALL_FILTER) }
    var renameTarget by remember { mutableStateOf<Conversation?>(null) }
    var folderTarget by remember { mutableStateOf<Conversation?>(null) }
    var deleteTarget by remember { mutableStateOf<Conversation?>(null) }

    val availableFolders = remember(allFolders, conversations) {
        val merged = ChatFolderDefaults.mergeOrderedFolders(
            customFolders = allFolders.filterNot { it.equals(ChatFolderDefaults.ALL_FILTER, ignoreCase = true) },
            conversationFolders = conversations.map { it.folder }
        )
        listOf(ChatFolderDefaults.ALL_FILTER) + merged
    }

    val isSmartSearchMode = searchQuery.isNotBlank()
    val filteredSmartMatches = remember(
        smartSearchMatches,
        selectedAssistantFilter,
        selectedFolderFilter,
        isSmartSearchMode
    ) {
        if (!isSmartSearchMode) emptyList()
        else smartSearchMatches.filter { match ->
            val conv = match.conversation
            val matchesAssistant = selectedAssistantFilter == null ||
                AssistantId.fromRaw(conv.activeAssistant) == selectedAssistantFilter
            val matchesFolder = selectedFolderFilter.equals(ChatFolderDefaults.ALL_FILTER, ignoreCase = true) ||
                ChatFolderDefaults.normalize(conv.folder).equals(
                    ChatFolderDefaults.normalize(selectedFolderFilter),
                    ignoreCase = true
                )
            matchesAssistant && matchesFolder
        }
    }

    val groupedSections = remember(conversations, selectedAssistantFilter, selectedFolderFilter, isSmartSearchMode) {
        if (isSmartSearchMode) emptyList()
        else ConversationHistoryHelper.filterAndGroup(
            conversations = conversations,
            assistantFilter = selectedAssistantFilter,
            folderFilter = selectedFolderFilter
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = palette.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 760.dp)
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 18.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = AccentBlue.copy(alpha = 0.14f),
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Outlined.History,
                                contentDescription = null,
                                tint = AccentBlue,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.history_sheet_title),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = palette.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = AccentEmerald.copy(alpha = 0.14f)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Storage,
                                        contentDescription = null,
                                        tint = AccentEmerald,
                                        modifier = Modifier.size(11.dp)
                                    )
                                    Text(
                                        text = stringResource(R.string.history_badge_local_room),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = AccentEmerald,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                        Text(
                            text = stringResource(
                                R.string.history_sheet_stats,
                                totalSavedConversations,
                                totalSavedMessages
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    FilledTonalButton(
                        onClick = {
                            onNewChat()
                            onDismiss()
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("history_new_chat_button")
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.new_chat))
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("history_close_button")
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close history", tint = palette.textSecondary)
                    }
                }
            }

            // Full-text SQLite Room Search
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchQueryChange,
                placeholder = {
                    Text(
                        text = stringResource(R.string.history_search_placeholder),
                        style = MaterialTheme.typography.bodySmall
                    )
                },
                leadingIcon = {
                    Icon(Icons.Outlined.Search, contentDescription = null, tint = palette.textSecondary)
                },
                trailingIcon = if (searchQuery.isNotEmpty()) {
                    {
                        IconButton(
                            onClick = { onSearchQueryChange("") },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("history_search_clear_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.history_search_clear_cd),
                                tint = palette.textSecondary
                            )
                        }
                    }
                } else null,
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = palette.secondaryBg,
                    unfocusedContainerColor = palette.secondaryBg,
                    focusedBorderColor = AccentBlue.copy(alpha = 0.65f),
                    unfocusedBorderColor = palette.border
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("history_search_input")
            )

            // Persona Filter Chips
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                item {
                    FilterChip(
                        selected = selectedAssistantFilter == null,
                        onClick = { selectedAssistantFilter = null },
                        label = { Text(stringResource(R.string.history_filter_all)) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = AccentBlue.copy(alpha = 0.2f),
                            selectedLabelColor = AccentBlue
                        ),
                        modifier = Modifier.testTag("history_persona_chip_all")
                    )
                }
                items(AssistantId.entries) { assistant ->
                    val accent = assistantAccentColor(assistant)
                    val isSelected = selectedAssistantFilter == assistant
                    FilterChip(
                        selected = isSelected,
                        onClick = {
                            selectedAssistantFilter = if (isSelected) null else assistant
                        },
                        leadingIcon = {
                            AssistantBadgeIcon(
                                assistant = assistant,
                                size = 15.dp,
                                tint = if (isSelected) accent else palette.textSecondary
                            )
                        },
                        label = { Text(assistant.displayName, style = MaterialTheme.typography.labelSmall) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = accent.copy(alpha = 0.18f),
                            selectedLabelColor = accent
                        ),
                        modifier = Modifier.testTag("history_persona_chip_${assistant.name.lowercase()}")
                    )
                }
            }

            // Folder Filter Chips (shown if more than All + General exist or a filter is active)
            if (availableFolders.size > 1) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(availableFolders) { folder ->
                        val isSelected = selectedFolderFilter.equals(folder, ignoreCase = true)
                        FilterChip(
                            selected = isSelected,
                            onClick = { selectedFolderFilter = folder },
                            leadingIcon = if (!folder.equals(ChatFolderDefaults.ALL_FILTER, ignoreCase = true)) {
                                {
                                    Icon(
                                        imageVector = Icons.Outlined.FolderOpen,
                                        contentDescription = null,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            } else null,
                            label = { Text(folder, style = MaterialTheme.typography.labelSmall) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = AccentBlue.copy(alpha = 0.2f),
                                selectedLabelColor = AccentBlue,
                                selectedLeadingIconColor = AccentBlue
                            ),
                            modifier = Modifier.testTag(
                                "history_folder_chip_${folder.lowercase().replace(Regex("[^a-z0-9]+"), "_")}"
                            )
                        )
                    }
                }
            }

            HorizontalDivider(color = palette.border)

            // Grouped Conversations List OR Ranked Smart Search Matches
            val hasResultsToShow = if (isSmartSearchMode) filteredSmartMatches.isNotEmpty() else groupedSections.isNotEmpty()
            if (!hasResultsToShow) {
                val hasActiveFilters = searchQuery.isNotBlank() ||
                    selectedAssistantFilter != null ||
                    !selectedFolderFilter.equals(ChatFolderDefaults.ALL_FILTER, ignoreCase = true)

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 32.dp, horizontal = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.History,
                        contentDescription = null,
                        tint = palette.textSecondary.copy(alpha = 0.65f),
                        modifier = Modifier.size(40.dp)
                    )
                    Text(
                        text = stringResource(
                            if (hasActiveFilters) R.string.history_filtered_empty_title
                            else R.string.history_empty_title
                        ),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.textPrimary
                    )
                    Text(
                        text = stringResource(
                            if (hasActiveFilters) R.string.history_filtered_empty_desc
                            else R.string.history_empty_desc
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                    Spacer(Modifier.height(4.dp))
                    if (hasActiveFilters) {
                        OutlinedButton(
                            onClick = {
                                onSearchQueryChange("")
                                selectedAssistantFilter = null
                                selectedFolderFilter = ChatFolderDefaults.ALL_FILTER
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("history_clear_filters_button")
                        ) {
                            Text(stringResource(R.string.history_clear_filters))
                        }
                    } else {
                        Button(
                            onClick = {
                                onNewChat()
                                onDismiss()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = AccentBlue),
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.new_chat))
                        }
                    }
                }
            } else if (isSmartSearchMode) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.smart_search_results_header, filteredSmartMatches.size),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = AccentPurple
                    )
                    Text(
                        text = stringResource(R.string.smart_search_ranked_hint),
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary
                    )
                }
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 200.dp, max = 460.dp),
                    contentPadding = PaddingValues(bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filteredSmartMatches, key = { it.conversation.id }) { matched ->
                        SavedSessionCard(
                            conversation = matched.conversation,
                            isActive = matched.conversation.id == activeConversationId,
                            isLastOpened = matched.conversation.id != activeConversationId &&
                                matched.conversation.id == lastActiveConversationId,
                            matchPercent = matched.matchPercent,
                            matchReason = matched.matchReason,
                            matchedExcerpt = matched.matchedExcerpt,
                            onClick = {
                                onSelectConversation(matched.conversation)
                                onDismiss()
                            },
                            onRename = { renameTarget = matched.conversation },
                            onMoveFolder = { folderTarget = matched.conversation },
                            onDelete = { deleteTarget = matched.conversation }
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 200.dp, max = 460.dp),
                    contentPadding = PaddingValues(bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    groupedSections.forEach { section ->
                        item(key = "header_${section.bucket.name}") {
                            Text(
                                text = section.bucket.label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = palette.textSecondary,
                                modifier = Modifier.padding(top = 6.dp, bottom = 2.dp)
                            )
                        }
                        items(section.conversations, key = { it.id }) { conv ->
                            SavedSessionCard(
                                conversation = conv,
                                isActive = conv.id == activeConversationId,
                                isLastOpened = conv.id != activeConversationId && conv.id == lastActiveConversationId,
                                onClick = {
                                    onSelectConversation(conv)
                                    onDismiss()
                                },
                                onRename = { renameTarget = conv },
                                onMoveFolder = { folderTarget = conv },
                                onDelete = { deleteTarget = conv }
                            )
                        }
                    }
                }
            }
        }
    }

    renameTarget?.let { target ->
        var text by remember(target.id) { mutableStateOf(target.title) }
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            containerColor = palette.background,
            title = { Text("Rename Conversation", color = palette.textPrimary) },
            text = {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it.take(120) },
                    singleLine = true,
                    label = { Text("Title") }
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onRenameConversation(target.id, text)
                        renameTarget = null
                    },
                    enabled = text.isNotBlank()
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) {
                    Text(stringResource(R.string.settings_cancel_action))
                }
            }
        )
    }

    folderTarget?.let { target ->
        FolderPickerDialog(
            title = stringResource(R.string.folders_move_title),
            subtitle = target.title,
            currentFolder = target.folder,
            availableFolders = availableFolders.filterNot { it.equals(ChatFolderDefaults.ALL_FILTER, ignoreCase = true) },
            onSelectFolder = { chosen ->
                onMoveFolder(target.id, chosen)
                folderTarget = null
            },
            onDismiss = { folderTarget = null }
        )
    }

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            containerColor = palette.background,
            title = {
                Text(
                    text = stringResource(R.string.history_delete_confirm_title),
                    color = palette.textPrimary
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.history_delete_confirm_body, target.title),
                    color = palette.textSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteConversation(target.id)
                        deleteTarget = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) {
                    Text(stringResource(R.string.settings_cancel_action))
                }
            }
        )
    }
}

@Composable
private fun SavedSessionCard(
    conversation: Conversation,
    isActive: Boolean,
    isLastOpened: Boolean,
    matchPercent: Int? = null,
    matchReason: String? = null,
    matchedExcerpt: String? = null,
    onClick: () -> Unit,
    onRename: () -> Unit,
    onMoveFolder: () -> Unit,
    onDelete: () -> Unit
) {
    val palette = LocalMmcColors.current
    val assistant = AssistantId.fromRaw(conversation.activeAssistant)
    val accent = assistantAccentColor(assistant)
    val timestampLabel = remember(conversation.updatedAt, conversation.createdAt) {
        ConversationHistoryHelper.formatSessionTimestamp(
            ConversationHistoryHelper.conversationTimestampMs(conversation)
        )
    }
    var menuExpanded by remember { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (isActive) accent.copy(alpha = 0.08f) else palette.secondaryBg,
        border = BorderStroke(
            width = if (isActive) 1.5.dp else 1.dp,
            color = if (isActive) accent.copy(alpha = 0.55f) else palette.border
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag("history_session_card_${conversation.id}")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = if (assistant == AssistantId.MMC_BOLT) Color(0xFF030304) else accent.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
                modifier = Modifier.size(38.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    AssistantBadgeIcon(
                        assistant = assistant,
                        size = if (assistant == AssistantId.MMC_BOLT) 38.dp else 19.dp,
                        tint = accent
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = conversation.title.ifBlank { stringResource(R.string.new_chat) },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (matchPercent != null && matchPercent > 0) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = AccentPurple.copy(alpha = 0.16f)
                        ) {
                            Text(
                                text = "$matchPercent% match",
                                style = MaterialTheme.typography.labelSmall,
                                color = AccentPurple,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    if (isActive) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = accent.copy(alpha = 0.18f)
                        ) {
                            Text(
                                text = stringResource(R.string.history_badge_active),
                                style = MaterialTheme.typography.labelSmall,
                                color = accent,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    } else if (isLastOpened) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = AccentBlue.copy(alpha = 0.16f)
                        ) {
                            Text(
                                text = stringResource(R.string.history_badge_last_opened),
                                style = MaterialTheme.typography.labelSmall,
                                color = AccentBlue,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                if (!matchedExcerpt.isNullOrBlank()) {
                    Text(
                        text = if (!matchReason.isNullOrBlank()) "$matchReason • $matchedExcerpt" else matchedExcerpt,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textPrimary.copy(alpha = 0.85f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                } else if (!matchReason.isNullOrBlank()) {
                    Text(
                        text = matchReason,
                        style = MaterialTheme.typography.labelSmall,
                        color = AccentPurple,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                } else if (conversation.lastMessagePreview.isNotBlank()) {
                    Text(
                        text = conversation.lastMessagePreview,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = assistant.displayName,
                        style = MaterialTheme.typography.labelSmall,
                        color = accent,
                        fontWeight = FontWeight.SemiBold
                    )
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = palette.elevatedBg
                    ) {
                        Text(
                            text = ChatFolderDefaults.normalize(conversation.folder),
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textSecondary,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                        )
                    }
                    if (conversation.messageCount > 0L) {
                        Text(
                            text = stringResource(
                                R.string.recent_conversations_messages_count,
                                conversation.messageCount.toInt()
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textSecondary
                        )
                    }
                    if (timestampLabel.isNotBlank()) {
                        Text(
                            text = timestampLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textSecondary.copy(alpha = 0.8f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Box {
                IconButton(
                    onClick = { menuExpanded = true },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("history_session_more_${conversation.id}")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.MoreVert,
                        contentDescription = "Session actions",
                        tint = palette.textSecondary
                    )
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("Open session") },
                        leadingIcon = { Icon(Icons.Outlined.PlayArrow, null) },
                        onClick = { menuExpanded = false; onClick() }
                    )
                    DropdownMenuItem(
                        text = { Text("Rename") },
                        leadingIcon = { Icon(Icons.Outlined.DriveFileRenameOutline, null) },
                        onClick = { menuExpanded = false; onRename() }
                    )
                    DropdownMenuItem(
                        text = { Text("Move to folder") },
                        leadingIcon = { Icon(Icons.Outlined.FolderOpen, null) },
                        onClick = { menuExpanded = false; onMoveFolder() }
                    )
                    DropdownMenuItem(
                        text = { Text("Delete") },
                        leadingIcon = { Icon(Icons.Outlined.DeleteOutline, null) },
                        onClick = { menuExpanded = false; onDelete() }
                    )
                }
            }
        }
    }
}
