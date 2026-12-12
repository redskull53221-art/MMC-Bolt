package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.CloudQueue
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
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
import com.example.domain.model.CloudSyncStatus
import com.example.domain.model.CloudSyncUtils
import com.example.ui.theme.AccentAmber
import com.example.ui.theme.AccentBlue
import com.example.ui.theme.AccentEmerald
import com.example.ui.theme.LocalMmcColors

@Composable
fun SidebarCloudSyncPill(
    status: CloudSyncStatus,
    onSyncNow: () -> Unit,
    onSignInClick: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalMmcColors.current
    val errorColor = MaterialTheme.colorScheme.error

    val accentColor: Color
    val titleText: String
    val subtitleText: String
    val onRowClick: () -> Unit

    when (status) {
        CloudSyncStatus.LocalOnly -> {
            accentColor = AccentBlue
            titleText = stringResource(R.string.cloud_sync_status_local_only)
            subtitleText = stringResource(R.string.cloud_sync_signin_prompt)
            onRowClick = onSignInClick
        }
        CloudSyncStatus.Paused -> {
            accentColor = AccentAmber
            titleText = stringResource(R.string.cloud_sync_status_paused)
            subtitleText = "Tap to manage sync in Settings"
            onRowClick = onOpenSettings
        }
        is CloudSyncStatus.Syncing -> {
            accentColor = AccentBlue
            titleText = stringResource(R.string.cloud_sync_syncing)
            subtitleText = status.detail
            onRowClick = {}
        }
        is CloudSyncStatus.Synced -> {
            accentColor = AccentEmerald
            titleText = stringResource(R.string.cloud_sync_status_synced)
            val countLabel = stringResource(R.string.cloud_sync_count_label, status.syncedConversationsCount)
            val timeLabel = CloudSyncUtils.formatLastSyncLabel(status.lastSyncedAtMs)
            subtitleText = "$countLabel • $timeLabel"
            onRowClick = onSyncNow
        }
        is CloudSyncStatus.Error -> {
            accentColor = errorColor
            titleText = stringResource(R.string.cloud_sync_status_error)
            subtitleText = status.message
            onRowClick = onSyncNow
        }
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = palette.secondaryBg,
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.28f)),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(
                enabled = status !is CloudSyncStatus.Syncing,
                onClick = onRowClick
            )
            .testTag("sidebar_cloud_sync_pill")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(accentColor.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                when (status) {
                    CloudSyncStatus.LocalOnly, CloudSyncStatus.Paused -> {
                        Icon(
                            imageVector = Icons.Outlined.CloudOff,
                            contentDescription = titleText,
                            tint = accentColor,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    is CloudSyncStatus.Syncing -> {
                        CircularProgressIndicator(
                            modifier = Modifier.size(15.dp),
                            strokeWidth = 2.dp,
                            color = accentColor
                        )
                    }
                    is CloudSyncStatus.Synced -> {
                        Icon(
                            imageVector = Icons.Outlined.CloudDone,
                            contentDescription = titleText,
                            tint = accentColor,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    is CloudSyncStatus.Error -> {
                        Icon(
                            imageVector = Icons.Outlined.CloudSync,
                            contentDescription = titleText,
                            tint = accentColor,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = titleText,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitleText,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (status is CloudSyncStatus.Synced || status is CloudSyncStatus.Error) {
                IconButton(
                    onClick = onSyncNow,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("sidebar_cloud_sync_now_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Sync,
                        contentDescription = stringResource(R.string.cloud_sync_now_button),
                        tint = accentColor,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun CloudSyncSettingsCard(
    isSignedIn: Boolean,
    cloudSyncEnabled: Boolean,
    status: CloudSyncStatus,
    lastSyncedMs: Long,
    onToggleCloudSync: (Boolean) -> Unit,
    onSyncNow: () -> Unit,
    onSignInClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalMmcColors.current
    val errorColor = MaterialTheme.colorScheme.error

    val badgeColor: Color
    val badgeText: String
    when {
        !isSignedIn -> {
            badgeColor = palette.textSecondary
            badgeText = "Local Only"
        }
        status is CloudSyncStatus.Syncing -> {
            badgeColor = AccentBlue
            badgeText = "Syncing"
        }
        !cloudSyncEnabled || status is CloudSyncStatus.Paused -> {
            badgeColor = AccentAmber
            badgeText = "Paused"
        }
        status is CloudSyncStatus.Error -> {
            badgeColor = errorColor
            badgeText = "Retry Needed"
        }
        else -> {
            badgeColor = AccentEmerald
            badgeText = "Firestore Active"
        }
    }

    val effectiveLastSyncMs = (status as? CloudSyncStatus.Synced)?.lastSyncedAtMs ?: lastSyncedMs
    val lastSyncFormatted = CloudSyncUtils.formatLastSyncLabel(effectiveLastSyncMs)

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = palette.secondaryBg,
        border = BorderStroke(1.dp, palette.border),
        modifier = modifier
            .fillMaxWidth()
            .testTag("settings_cloud_sync_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(AccentBlue.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isSignedIn) Icons.Outlined.CloudSync else Icons.Outlined.CloudQueue,
                        contentDescription = null,
                        tint = AccentBlue,
                        modifier = Modifier.size(19.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.cloud_sync_section_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.textPrimary
                    )
                    Text(
                        text = stringResource(R.string.cloud_sync_section_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = badgeColor.copy(alpha = 0.16f)
                ) {
                    Text(
                        text = badgeText,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = badgeColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            if (isSignedIn) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = palette.background.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, palette.border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.cloud_sync_last_synced, lastSyncFormatted),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Medium,
                                color = palette.textPrimary
                            )
                            val detailText = when (status) {
                                is CloudSyncStatus.Synced ->
                                    stringResource(R.string.cloud_sync_count_label, status.syncedConversationsCount)
                                is CloudSyncStatus.Syncing -> status.detail
                                is CloudSyncStatus.Error -> status.message
                                CloudSyncStatus.Paused -> stringResource(R.string.cloud_sync_status_paused)
                                CloudSyncStatus.LocalOnly -> stringResource(R.string.cloud_sync_status_local_only)
                            }
                            Text(
                                text = detailText,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (status is CloudSyncStatus.Error) errorColor else palette.textSecondary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (status is CloudSyncStatus.Syncing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                                color = AccentBlue
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 12.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.cloud_sync_toggle_title),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = palette.textPrimary
                        )
                        Text(
                            text = stringResource(R.string.cloud_sync_toggle_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary
                        )
                    }
                    Switch(
                        checked = cloudSyncEnabled,
                        onCheckedChange = onToggleCloudSync,
                        modifier = Modifier.testTag("settings_cloud_sync_switch")
                    )
                }

                Button(
                    onClick = onSyncNow,
                    enabled = status !is CloudSyncStatus.Syncing,
                    colors = ButtonDefaults.buttonColors(containerColor = AccentBlue),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("settings_sync_now_button")
                ) {
                    if (status is CloudSyncStatus.Syncing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = Color.White
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.cloud_sync_syncing))
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Sync,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.cloud_sync_now_button))
                    }
                }
            } else {
                Text(
                    text = stringResource(R.string.cloud_sync_signin_prompt),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
                Button(
                    onClick = onSignInClick,
                    colors = ButtonDefaults.buttonColors(containerColor = AccentBlue),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("settings_cloud_sync_signin_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CloudSync,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Sign in with Google")
                }
            }
        }
    }
}
