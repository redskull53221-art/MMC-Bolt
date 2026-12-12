package com.example.ui.screens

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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DriveFileRenameOutline
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.domain.model.AssistantId
import com.example.domain.model.ChatFolderDefaults
import com.example.domain.model.CloudSyncStatus
import com.example.domain.model.Conversation
import com.example.domain.model.StreakSummary
import com.example.domain.model.UsageSummary
import com.example.domain.model.UserProfile
import com.example.ui.components.AssistantBadgeIcon
import com.example.ui.components.CompactStreakBadge
import com.example.ui.components.CompactThemeToggleChip
import com.example.ui.components.MmcBoltLogoMark
import com.example.ui.components.SidebarCloudSyncPill
import com.example.ui.components.assistantAccentColor
import com.example.ui.theme.AccentBlue
import com.example.ui.theme.AccentEmerald
import com.example.ui.theme.AccentPurple
import com.example.ui.theme.LocalMmcColors

@Composable
fun SidebarContent(
    platformName: String,
    tagline: String,
    conversations: List<Conversation>,
    allFolders: List<String>,
    selectedFolder: String,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    onSelectFolder: (String) -> Unit,
    onCreateFolder: (String, Boolean) -> Unit,
    onRenameFolder: (String, String) -> Unit,
    onDeleteFolder: (String) -> Unit,
    activeConversationId: String?,
    userProfile: UserProfile?,
    isSignedIn: Boolean,
    isAdmin: Boolean,
    isDark: Boolean,
    usageSummary: UsageSummary,
    boltPointsBalance: Int = 0,
    streakSummary: StreakSummary = StreakSummary(),
    cloudSyncStatus: CloudSyncStatus = CloudSyncStatus.LocalOnly,
    onSyncNow: () -> Unit = {},
    onToggleTheme: () -> Unit,
    onNewChat: () -> Unit,
    onSelectConversation: (Conversation) -> Unit,
    onRenameConversation: (String, String) -> Unit,
    onMoveFolder: (String, String) -> Unit,
    onDeleteConversation: (String) -> Unit,
    onOpenUsageDashboard: () -> Unit = {},
    onOpenUpgrade: () -> Unit,
    onOpenBoltExchange: () -> Unit = onOpenUpgrade,
    onOpenSettings: () -> Unit,
    onOpenSharedLink: () -> Unit,
    onOpenAdmin: () -> Unit,
    onSignInClick: () -> Unit,
    onCloseSidebar: (() -> Unit)? = null
) {
    val palette = LocalMmcColors.current
    var renameTarget by remember { mutableStateOf<Conversation?>(null) }
    var folderTarget by remember { mutableStateOf<Conversation?>(null) }
    var showCreateFolderDialog by remember { mutableStateOf(false) }
    var showManageFoldersDialog by remember { mutableStateOf(false) }

    val availableFolders = remember(allFolders, conversations) {
        val merged = ChatFolderDefaults.mergeOrderedFolders(
            customFolders = allFolders.filterNot { it.equals(ChatFolderDefaults.ALL_FILTER, ignoreCase = true) },
            conversationFolders = conversations.map { it.folder }
        )
        listOf(ChatFolderDefaults.ALL_FILTER) + merged
    }

    val folderCounts = remember(conversations) {
        val counts = mutableMapOf<String, Int>()
        conversations.forEach { conv ->
            val key = ChatFolderDefaults.normalize(conv.folder).lowercase()
            counts[key] = (counts[key] ?: 0) + 1
        }
        counts
    }

    val filteredConversations = remember(conversations, selectedFolder) {
        conversations.filter { conv ->
            selectedFolder.equals(ChatFolderDefaults.ALL_FILTER, ignoreCase = true) ||
                conv.folder.equals(selectedFolder, ignoreCase = true)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxHeight()
            .width(308.dp)
            .background(palette.sidebar)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        // Brand Header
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
                MmcBoltLogoMark(size = 34.dp)
                Column {
                    Text(
                        text = platformName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = palette.textPrimary
                    )
                    Text(
                        text = tagline,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                CompactThemeToggleChip(
                    isDark = isDark,
                    onToggle = onToggleTheme,
                    modifier = Modifier.testTag("sidebar_theme_toggle")
                )
                if (onCloseSidebar != null) {
                    IconButton(onClick = onCloseSidebar) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close sidebar", tint = palette.textSecondary)
                    }
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        // New Chat Button
        Button(
            onClick = onNewChat,
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = palette.secondaryBg, contentColor = palette.textPrimary),
            border = BorderStroke(1.dp, palette.border),
            modifier = Modifier
                .fillMaxWidth()
                .height(46.dp)
                .testTag("sidebar_new_chat_button")
        ) {
            Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp), tint = AccentBlue)
            Spacer(Modifier.width(8.dp))
            Text("New Chat", style = MaterialTheme.typography.labelLarge)
        }

        Spacer(Modifier.height(10.dp))

        // Search Conversations
        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchQueryChange,
            placeholder = { Text("Search messages & chats", style = MaterialTheme.typography.bodySmall) },
            leadingIcon = { Icon(Icons.Outlined.Search, null, modifier = Modifier.size(18.dp), tint = palette.textSecondary) },
            trailingIcon = if (searchQuery.isNotEmpty()) {
                {
                    IconButton(
                        onClick = { onSearchQueryChange("") },
                        modifier = Modifier.testTag("sidebar_search_clear_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Clear search",
                            tint = palette.textSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            } else null,
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = palette.secondaryBg,
                unfocusedContainerColor = palette.secondaryBg,
                focusedBorderColor = AccentBlue.copy(alpha = 0.6f),
                unfocusedBorderColor = palette.border
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("sidebar_search_input")
        )

        Spacer(Modifier.height(8.dp))

        // Folder Header & Quick Actions
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.folders_section_label),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = palette.textSecondary
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = { showCreateFolderDialog = true },
                    modifier = Modifier.testTag("sidebar_create_folder_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CreateNewFolder,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp),
                        tint = AccentBlue
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.folders_new_button),
                        style = MaterialTheme.typography.labelSmall,
                        color = AccentBlue
                    )
                }
                IconButton(
                    onClick = { showManageFoldersDialog = true },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("sidebar_manage_folders_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Tune,
                        contentDescription = stringResource(R.string.folders_manage_button),
                        tint = palette.textSecondary,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }
        }

        // Folder Filter Row
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(availableFolders) { folder ->
                val selected = selectedFolder.equals(folder, ignoreCase = true)
                val count = if (folder.equals(ChatFolderDefaults.ALL_FILTER, ignoreCase = true)) {
                    conversations.size
                } else {
                    folderCounts[folder.lowercase()] ?: 0
                }
                val labelText = if (count > 0 || folder.equals(ChatFolderDefaults.ALL_FILTER, ignoreCase = true)) {
                    "$folder ($count)"
                } else {
                    folder
                }
                FilterChip(
                    selected = selected,
                    onClick = { onSelectFolder(folder) },
                    label = { Text(labelText, style = MaterialTheme.typography.labelSmall) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = AccentBlue.copy(alpha = 0.2f),
                        selectedLabelColor = AccentBlue
                    ),
                    modifier = Modifier.testTag(
                        "folder_filter_chip_${folder.lowercase().replace(Regex("[^a-z0-9]+"), "_")}"
                    )
                )
            }
        }

        Spacer(Modifier.height(6.dp))

        SidebarCloudSyncPill(
            status = cloudSyncStatus,
            onSyncNow = onSyncNow,
            onSignInClick = onSignInClick,
            onOpenSettings = onOpenSettings
        )

        Spacer(Modifier.height(6.dp))

        // Conversation List
        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (filteredConversations.isEmpty()) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 24.dp, horizontal = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = when {
                                searchQuery.isNotBlank() -> "No chats or messages match \"$searchQuery\"."
                                !selectedFolder.equals(ChatFolderDefaults.ALL_FILTER, ignoreCase = true) ->
                                    "No conversations in \"$selectedFolder\" yet."
                                isSignedIn -> "No saved conversations yet."
                                else -> "No local conversations yet. Start chatting to save sessions."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary
                        )
                        if (searchQuery.isBlank() && !selectedFolder.equals(ChatFolderDefaults.ALL_FILTER, ignoreCase = true)) {
                            TextButton(
                                onClick = onNewChat,
                                modifier = Modifier.testTag("empty_folder_new_chat_button")
                            ) {
                                Text("Start chat in $selectedFolder", color = AccentBlue)
                            }
                        }
                    }
                }
            } else {
                items(filteredConversations, key = { it.id }) { conv ->
                    ConversationRow(
                        conversation = conv,
                        isSelected = conv.id == activeConversationId,
                        onClick = { onSelectConversation(conv) },
                        onRename = { renameTarget = conv },
                        onMoveFolder = { folderTarget = conv },
                        onDelete = { onDeleteConversation(conv.id) }
                    )
                }
            }
        }

        HorizontalDivider(color = palette.border, modifier = Modifier.padding(vertical = 8.dp))

        // Quota & Usage Stats Pill
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = palette.secondaryBg,
            border = BorderStroke(1.dp, palette.border),
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .clickable(onClick = onOpenUsageDashboard)
                .testTag("sidebar_usage_card")
        ) {
            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${usageSummary.planName} PLAN",
                        style = MaterialTheme.typography.labelSmall,
                        color = AccentBlue,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "$boltPointsBalance BP",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF10B981),
                        fontWeight = FontWeight.Bold
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = usageSummary.questionsRemainingLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary
                    )
                    Text(
                        text = "View stats →",
                        style = MaterialTheme.typography.labelSmall,
                        color = AccentBlue
                    )
                }
                Text(
                    text = "Images: ${usageSummary.imagesRemainingLabel}",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        // Upgrade Plan & BP Exchange Card
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = Color.Transparent,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(Brush.horizontalGradient(listOf(AccentBlue.copy(alpha = 0.2f), AccentPurple.copy(alpha = 0.2f))))
                .clickable(onClick = onOpenUpgrade)
                .testTag("sidebar_upgrade_button")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(Icons.Outlined.WorkspacePremium, null, tint = AccentPurple, modifier = Modifier.size(20.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (usageSummary.planName in listOf(
                                "PRO",
                                "MMC+",
                                com.example.domain.model.PlanTier.PRO.displayName,
                                com.example.domain.model.PlanTier.MMC_PLUS.displayName
                            )
                        ) {
                            "${usageSummary.planName} & BP Exchange"
                        } else {
                            "Plans & BP Exchange"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.textPrimary
                    )
                    Text(
                        text = "Compare tiers or redeem $boltPointsBalance BP",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = AccentEmerald.copy(alpha = 0.18f),
                    border = BorderStroke(1.dp, AccentEmerald.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .clickable(onClick = onOpenBoltExchange)
                        .testTag("sidebar_bp_exchange_chip")
                ) {
                    Text(
                        text = "Trade BP",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = AccentEmerald,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                    )
                }
            }
        }

        Spacer(Modifier.height(6.dp))

        // Settings & Admin Actions
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = palette.secondaryBg,
                modifier = Modifier
                    .weight(1f)
                    .clickable(onClick = onOpenSettings)
                    .testTag("sidebar_settings_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Outlined.Settings, null, tint = palette.textSecondary, modifier = Modifier.size(18.dp))
                    Text("Settings", style = MaterialTheme.typography.labelMedium, color = palette.textPrimary)
                }
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = palette.secondaryBg,
                modifier = Modifier
                    .weight(1f)
                    .clickable(onClick = onOpenSharedLink)
                    .testTag("sidebar_open_shared_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Outlined.Link, null, tint = AccentBlue, modifier = Modifier.size(18.dp))
                    Text("Shared Link", style = MaterialTheme.typography.labelMedium, color = palette.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }

            if (isAdmin) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = AccentPurple.copy(alpha = 0.16f),
                    modifier = Modifier
                        .clickable(onClick = onOpenAdmin)
                        .testTag("sidebar_admin_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Outlined.AdminPanelSettings, null, tint = AccentPurple, modifier = Modifier.size(18.dp))
                        Text("Admin", style = MaterialTheme.typography.labelMedium, color = AccentPurple)
                    }
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        // User Profile / Guest Sign In Card with Daily Streak Counter
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = palette.secondaryBg,
            border = BorderStroke(1.dp, palette.border),
            modifier = Modifier
                .fillMaxWidth()
                .clickable { if (isSignedIn) onOpenSettings() else onSignInClick() }
                .testTag("sidebar_profile_card")
        ) {
            Column(
                modifier = Modifier.padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val photoUrl = userProfile?.photoUrl
                    if (!photoUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = photoUrl,
                            contentDescription = "Profile photo",
                            modifier = Modifier.size(34.dp).clip(CircleShape),
                            contentScale = ContentScale.Crop
                        )
                    } else {
                        MmcBoltLogoMark(size = 34.dp)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isSignedIn) (userProfile?.displayName ?: "MMC BOLT Member") else "Guest Mode",
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (isSignedIn) (userProfile?.email ?: "Synced account") else "Tap to sign in with Google",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isSignedIn) palette.textSecondary else AccentBlue,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    CompactStreakBadge(
                        streak = streakSummary,
                        onClick = onOpenUsageDashboard,
                        modifier = Modifier.testTag("sidebar_profile_streak_badge")
                    )
                }
                if (streakSummary.recentSevenDays.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (streakSummary.isActiveToday) "Active today" else "Check in today",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (streakSummary.isActiveToday) Color(0xFF10B981) else palette.textSecondary
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            streakSummary.recentSevenDays.forEach { day ->
                                val dotColor = when {
                                    day.isActive -> Color(0xFFF97316)
                                    day.isToday -> AccentBlue.copy(alpha = 0.55f)
                                    else -> palette.elevatedBg
                                }
                                Box(
                                    modifier = Modifier
                                        .size(width = 12.dp, height = 5.dp)
                                        .clip(RoundedCornerShape(3.dp))
                                        .background(dotColor)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Rename Dialog
    renameTarget?.let { target ->
        var text by remember(target.id) { mutableStateOf(target.title) }
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text("Rename Conversation") },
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
                    enabled = text.isNotBlank(),
                    onClick = {
                        onRenameConversation(target.id, text.trim())
                        renameTarget = null
                    }
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) { Text("Cancel") }
            }
        )
    }

    // Folder Move / Categorize Dialog
    folderTarget?.let { target ->
        FolderPickerDialog(
            title = stringResource(R.string.folders_move_title),
            subtitle = target.title,
            currentFolder = target.folder,
            availableFolders = availableFolders.filterNot { it.equals(ChatFolderDefaults.ALL_FILTER, ignoreCase = true) },
            folderCounts = folderCounts,
            onSelectFolder = { chosen ->
                onMoveFolder(target.id, chosen)
                folderTarget = null
            },
            onDismiss = { folderTarget = null }
        )
    }

    if (showCreateFolderDialog) {
        CreateFolderDialog(
            hasActiveConversation = !activeConversationId.isNullOrBlank(),
            onConfirm = { name, moveActive ->
                onCreateFolder(name, moveActive)
                showCreateFolderDialog = false
            },
            onDismiss = { showCreateFolderDialog = false }
        )
    }

    if (showManageFoldersDialog) {
        ManageFoldersDialog(
            folders = availableFolders.filterNot { it.equals(ChatFolderDefaults.ALL_FILTER, ignoreCase = true) },
            folderCounts = folderCounts,
            onCreateFolder = { name -> onCreateFolder(name, false) },
            onRenameFolder = onRenameFolder,
            onDeleteFolder = onDeleteFolder,
            onDismiss = { showManageFoldersDialog = false }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FolderPickerDialog(
    title: String,
    subtitle: String? = null,
    currentFolder: String,
    availableFolders: List<String>,
    folderCounts: Map<String, Int> = emptyMap(),
    onSelectFolder: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalMmcColors.current
    var newFolderInput by remember { mutableStateOf("") }
    var selectedFolder by remember(currentFolder) { mutableStateOf(ChatFolderDefaults.normalize(currentFolder)) }

    val mergedOptions = remember(availableFolders, selectedFolder) {
        ChatFolderDefaults.mergeOrderedFolders(
            customFolders = availableFolders + listOf(selectedFolder),
            conversationFolders = emptyList()
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.background,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, color = palette.textPrimary)
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    mergedOptions.forEach { folder ->
                        val count = folderCounts[folder.lowercase()] ?: 0
                        val label = if (count > 0) "$folder ($count)" else folder
                        val isSelected = selectedFolder.equals(folder, ignoreCase = true)
                        FilterChip(
                            selected = isSelected,
                            onClick = { selectedFolder = folder },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Outlined.FolderOpen,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp)
                                )
                            },
                            label = { Text(label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = AccentBlue.copy(alpha = 0.2f),
                                selectedLabelColor = AccentBlue,
                                selectedLeadingIconColor = AccentBlue
                            ),
                            modifier = Modifier.testTag(
                                "picker_folder_chip_${folder.lowercase().replace(Regex("[^a-z0-9]+"), "_")}"
                            )
                        )
                    }
                }

                HorizontalDivider(color = palette.border)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = newFolderInput,
                        onValueChange = { newFolderInput = it.take(40) },
                        singleLine = true,
                        label = { Text(stringResource(R.string.folders_create_title)) },
                        placeholder = { Text(stringResource(R.string.folders_create_hint)) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("picker_new_folder_input")
                    )
                    Button(
                        onClick = {
                            val normalized = ChatFolderDefaults.normalize(newFolderInput)
                            selectedFolder = normalized
                            newFolderInput = ""
                        },
                        enabled = newFolderInput.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(containerColor = AccentBlue),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("picker_add_folder_button")
                    ) {
                        Text(stringResource(R.string.folders_create_action))
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val targetFolder = if (newFolderInput.isNotBlank()) {
                        ChatFolderDefaults.normalize(newFolderInput)
                    } else {
                        selectedFolder
                    }
                    onSelectFolder(targetFolder)
                },
                colors = ButtonDefaults.buttonColors(containerColor = AccentBlue),
                modifier = Modifier.testTag("picker_confirm_folder_button")
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.settings_cancel_action))
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CreateFolderDialog(
    hasActiveConversation: Boolean,
    onConfirm: (String, Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalMmcColors.current
    var nameInput by remember { mutableStateOf("") }
    var assignActive by remember { mutableStateOf(hasActiveConversation) }
    val quickSuggestions = listOf("General Ideas", "Coding", "Homework", "Research", "Work")

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.background,
        title = { Text(stringResource(R.string.folders_create_title), color = palette.textPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { nameInput = it.take(40) },
                    singleLine = true,
                    label = { Text("Folder name") },
                    placeholder = { Text(stringResource(R.string.folders_create_hint)) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("create_folder_name_input")
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    quickSuggestions.forEach { suggestion ->
                        FilterChip(
                            selected = nameInput.equals(suggestion, ignoreCase = true),
                            onClick = { nameInput = suggestion },
                            label = { Text(suggestion, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
                if (hasActiveConversation) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = assignActive,
                            onCheckedChange = { assignActive = it }
                        )
                        Text(
                            text = stringResource(R.string.folders_move_current_chat),
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textPrimary
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(nameInput, assignActive) },
                enabled = nameInput.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = AccentBlue),
                modifier = Modifier.testTag("confirm_create_folder_button")
            ) {
                Text(stringResource(R.string.folders_create_action))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.settings_cancel_action))
            }
        }
    )
}

@Composable
private fun ManageFoldersDialog(
    folders: List<String>,
    folderCounts: Map<String, Int>,
    onCreateFolder: (String) -> Unit,
    onRenameFolder: (String, String) -> Unit,
    onDeleteFolder: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalMmcColors.current
    var newName by remember { mutableStateOf("") }
    var renameTarget by remember { mutableStateOf<String?>(null) }
    var deleteTarget by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.background,
        title = { Text(stringResource(R.string.folders_manage_title), color = palette.textPrimary) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = newName,
                        onValueChange = { newName = it.take(40) },
                        singleLine = true,
                        label = { Text(stringResource(R.string.folders_new_button)) },
                        placeholder = { Text(stringResource(R.string.folders_create_hint)) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("manage_new_folder_input")
                    )
                    Button(
                        onClick = {
                            onCreateFolder(newName)
                            newName = ""
                        },
                        enabled = newName.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(containerColor = AccentBlue),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("manage_add_folder_button")
                    ) {
                        Text(stringResource(R.string.folders_create_action))
                    }
                }

                HorizontalDivider(color = palette.border)

                folders.forEach { folder ->
                    val count = folderCounts[folder.lowercase()] ?: 0
                    val isProtected = ChatFolderDefaults.isProtectedFolder(folder)
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = palette.secondaryBg,
                        border = BorderStroke(1.dp, palette.border),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.FolderOpen,
                                    contentDescription = null,
                                    tint = if (isProtected) AccentEmerald else AccentBlue,
                                    modifier = Modifier.size(18.dp)
                                )
                                Column {
                                    Text(
                                        text = folder,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                        color = palette.textPrimary
                                    )
                                    Text(
                                        text = if (count == 1) "1 chat" else "$count chats",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.textSecondary
                                    )
                                }
                            }
                            if (!isProtected) {
                                Row {
                                    IconButton(
                                        onClick = { renameTarget = folder },
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.DriveFileRenameOutline,
                                            contentDescription = "Rename $folder",
                                            tint = palette.textSecondary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = { deleteTarget = folder },
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.DeleteOutline,
                                            contentDescription = "Delete $folder",
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Done")
            }
        }
    )

    renameTarget?.let { oldFolder ->
        var updated by remember(oldFolder) { mutableStateOf(oldFolder) }
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            containerColor = palette.background,
            title = { Text(stringResource(R.string.folders_rename_title), color = palette.textPrimary) },
            text = {
                OutlinedTextField(
                    value = updated,
                    onValueChange = { updated = it.take(40) },
                    singleLine = true,
                    label = { Text("Folder name") },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onRenameFolder(oldFolder, updated)
                        renameTarget = null
                    },
                    enabled = updated.isNotBlank() && !updated.equals(oldFolder, ignoreCase = false),
                    colors = ButtonDefaults.buttonColors(containerColor = AccentBlue)
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) {
                    Text(stringResource(R.string.settings_cancel_action))
                }
            }
        )
    }

    deleteTarget?.let { folderToDelete ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            containerColor = palette.background,
            title = {
                Text(
                    text = stringResource(R.string.folders_delete_confirm_title, folderToDelete),
                    color = palette.textPrimary
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.folders_delete_confirm_body),
                    color = palette.textSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteFolder(folderToDelete)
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
private fun ConversationRow(
    conversation: Conversation,
    isSelected: Boolean,
    onClick: () -> Unit,
    onRename: () -> Unit,
    onMoveFolder: () -> Unit,
    onDelete: () -> Unit
) {
    val palette = LocalMmcColors.current
    val assistant = AssistantId.fromRaw(conversation.activeAssistant)
    var menuExpanded by remember { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (isSelected) palette.elevatedBg else Color.Transparent,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("conversation_row_${conversation.id}")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AssistantBadgeIcon(
                assistant = assistant,
                size = 18.dp,
                tint = assistantAccentColor(assistant)
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = conversation.title,
                    style = MaterialTheme.typography.bodyMedium,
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
                            .clickable(onClick = onMoveFolder)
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
                                text = conversation.folder,
                                style = MaterialTheme.typography.labelSmall,
                                color = AccentBlue,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    if (conversation.messageCount > 0L) {
                        Text(
                            text = "${conversation.messageCount} msgs",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textSecondary,
                            maxLines = 1
                        )
                    }
                }
                if (conversation.lastMessagePreview.isNotBlank()) {
                    Text(
                        text = conversation.lastMessagePreview,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary.copy(alpha = 0.78f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Box {
                IconButton(
                    onClick = { menuExpanded = true },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(Icons.Outlined.MoreVert, contentDescription = "Conversation actions", tint = palette.textSecondary, modifier = Modifier.size(18.dp))
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false }
                ) {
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
