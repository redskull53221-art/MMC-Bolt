package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.rounded.Close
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.AssistantId
import com.example.domain.model.SharedConversation
import com.example.ui.components.AssistantBadgeIcon
import com.example.ui.components.MarkdownMessageContent
import com.example.ui.components.ModalStatusBanner
import com.example.ui.components.assistantAccentColor
import com.example.ui.theme.AccentBlue
import com.example.ui.theme.AccentEmerald
import com.example.ui.theme.AccentRose
import com.example.ui.theme.LocalMmcColors
import com.example.ui.viewmodel.ShareUiState
import com.example.ui.viewmodel.SharedViewerUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShareChatSheet(
    conversationTitle: String,
    assistant: AssistantId,
    messageCount: Int,
    isSignedIn: Boolean,
    shareState: ShareUiState,
    statusBanner: String? = null,
    onDismissBanner: () -> Unit = {},
    onCreateOrUpdateLink: () -> Unit,
    onRevokeLink: (String) -> Unit,
    onPreviewLink: (String) -> Unit,
    onSignInClick: () -> Unit,
    onExportTextFallback: () -> Unit,
    onNotifyCopied: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalMmcColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Outlined.Public, contentDescription = null, tint = AccentBlue)
                    Text("Share Public Link", style = MaterialTheme.typography.titleLarge, color = palette.textPrimary)
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close", tint = palette.textSecondary)
                }
            }

            ModalStatusBanner(message = statusBanner, onDismiss = onDismissBanner)

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = palette.secondaryBg,
                border = BorderStroke(1.dp, palette.border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AssistantBadgeIcon(assistant = assistant, size = 18.dp, tint = assistantAccentColor(assistant))
                        Text(
                            text = conversationTitle.ifBlank { "New Chat" },
                            style = MaterialTheme.typography.titleSmall,
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Text(
                        text = "$messageCount messages • Read-only public link snapshot",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                    Text(
                        text = "Your email address and private chats stay hidden. Anyone with the generated URL can view this snapshot.",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary
                    )
                }
            }

            if (!isSignedIn) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = AccentBlue.copy(alpha = 0.1f),
                    border = BorderStroke(1.dp, AccentBlue.copy(alpha = 0.3f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Sign in with Google to host and manage public share links in the cloud.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textPrimary
                        )
                        Button(
                            onClick = onSignInClick,
                            colors = ButtonDefaults.buttonColors(containerColor = AccentBlue),
                            modifier = Modifier.fillMaxWidth().testTag("share_signin_button")
                        ) {
                            Text("Sign in with Google")
                        }
                        OutlinedButton(
                            onClick = {
                                onDismiss()
                                onExportTextFallback()
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Export as Text File Instead")
                        }
                    }
                }
            } else {
                when (shareState) {
                    ShareUiState.Idle -> {
                        Button(
                            onClick = onCreateOrUpdateLink,
                            colors = ButtonDefaults.buttonColors(containerColor = AccentBlue),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("create_share_link_button")
                        ) {
                            Icon(Icons.Outlined.Link, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Create Public Link")
                        }
                    }

                    ShareUiState.Loading -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 18.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp, color = AccentBlue)
                            Spacer(Modifier.width(10.dp))
                            Text("Generating public link…", style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)
                        }
                    }

                    is ShareUiState.Error -> {
                        Text(
                            text = shareState.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                        Button(
                            onClick = onCreateOrUpdateLink,
                            colors = ButtonDefaults.buttonColors(containerColor = AccentBlue),
                            modifier = Modifier.fillMaxWidth().testTag("retry_share_link_button")
                        ) {
                            Text("Try Again")
                        }
                    }

                    is ShareUiState.Ready -> {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = palette.elevatedBg,
                            border = BorderStroke(1.dp, AccentEmerald.copy(alpha = 0.4f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Public link is active",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = AccentEmerald
                                )
                                Text(
                                    text = shareState.shareUrl,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textPrimary,
                                    modifier = Modifier.testTag("generated_share_url_text")
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    clipboard.setText(AnnotatedString(shareState.shareUrl))
                                    onNotifyCopied()
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("copy_share_link_button")
                            ) {
                                Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(R.string.share_copy_link))
                            }

                            Button(
                                onClick = {
                                    val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_SUBJECT, "MMC BOLT: $conversationTitle")
                                        putExtra(
                                            Intent.EXTRA_TEXT,
                                            "Check out this MMC BOLT conversation (${conversationTitle.ifBlank { "Chat" }}):\n${shareState.shareUrl}"
                                        )
                                    }
                                    context.startActivity(Intent.createChooser(sendIntent, "Share conversation link"))
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = AccentBlue),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("system_share_link_button")
                            ) {
                                Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(R.string.share_system_button))
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = onCreateOrUpdateLink,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("refresh_share_link_button")
                            ) {
                                Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Update Link")
                            }
                            OutlinedButton(
                                onClick = { onPreviewLink(shareState.shareId) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("preview_share_link_button")
                            ) {
                                Icon(Icons.Outlined.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Preview")
                            }
                        }

                        TextButton(
                            onClick = { onRevokeLink(shareState.shareId) },
                            colors = ButtonDefaults.textButtonColors(contentColor = AccentRose),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("revoke_share_link_button")
                        ) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.share_revoke_link))
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SharedConversationViewerSheet(
    initialInput: String?,
    viewerState: SharedViewerUiState,
    onLoadShare: (String) -> Unit,
    onContinueInChat: (SharedConversation) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalMmcColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var linkInput by remember(initialInput) { mutableStateOf(initialInput.orEmpty()) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = palette.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.85f)
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Outlined.Link, contentDescription = null, tint = AccentBlue)
                    Text("Shared Conversation", style = MaterialTheme.typography.titleLarge, color = palette.textPrimary)
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close", tint = palette.textSecondary)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = linkInput,
                    onValueChange = { linkInput = it },
                    placeholder = { Text("Paste share URL or ID (shr_...)") },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("shared_link_input")
                )
                Button(
                    onClick = { onLoadShare(linkInput) },
                    enabled = linkInput.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = AccentBlue),
                    modifier = Modifier.height(52.dp).testTag("load_shared_link_button")
                ) {
                    Text("Open")
                }
            }

            HorizontalDivider(color = palette.border)

            when (viewerState) {
                SharedViewerUiState.Idle -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Paste any public MMC BOLT share link or ID to read the conversation and continue it in your own workspace.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textSecondary
                        )
                    }
                }

                SharedViewerUiState.Loading -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = AccentBlue)
                    }
                }

                is SharedViewerUiState.Error -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = viewerState.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }

                is SharedViewerUiState.Loaded -> {
                    val shared = viewerState.shared
                    val assistant = AssistantId.fromRaw(shared.activeAssistant)

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = palette.secondaryBg,
                        border = BorderStroke(1.dp, palette.border),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = shared.title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = palette.textPrimary
                            )
                            Text(
                                text = "Shared by ${shared.authorDisplayName} • ${assistant.displayName} • ${shared.messages.size} messages",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textSecondary
                            )
                        }
                    }

                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(shared.messages) { msg ->
                            val isUser = msg.role == "user"
                            val msgAssistant = AssistantId.fromRaw(msg.assistantId)
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (isUser) palette.userBubbleBg else palette.secondaryBg,
                                border = BorderStroke(1.dp, palette.border),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        if (isUser) {
                                            Text(
                                                text = shared.authorDisplayName,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                color = AccentBlue
                                            )
                                        } else {
                                            AssistantBadgeIcon(
                                                assistant = msgAssistant,
                                                size = 16.dp,
                                                tint = assistantAccentColor(msgAssistant)
                                            )
                                            Text(
                                                text = msgAssistant.displayName,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                color = assistantAccentColor(msgAssistant)
                                            )
                                        }
                                    }
                                    if (isUser) {
                                        Text(
                                            text = msg.content,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = palette.textPrimary
                                        )
                                    } else {
                                        MarkdownMessageContent(content = msg.content)
                                    }
                                }
                            }
                        }
                    }

                    Button(
                        onClick = { onContinueInChat(shared) },
                        colors = ButtonDefaults.buttonColors(containerColor = AccentBlue),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("continue_shared_chat_button")
                    ) {
                        Text("Continue in My Chat")
                    }
                }
            }
        }
    }
}
