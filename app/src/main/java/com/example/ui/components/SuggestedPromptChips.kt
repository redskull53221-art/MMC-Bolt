package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material.icons.outlined.TravelExplore
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.AssistantId
import com.example.domain.model.SuggestedPromptCatalog
import com.example.domain.model.SuggestedPromptIcon
import com.example.domain.model.SuggestedPromptItem
import com.example.ui.theme.LocalMmcColors

@Composable
fun SuggestedPromptChipsRow(
    selectedAssistant: AssistantId,
    isAssistantAccessible: (AssistantId) -> Boolean,
    onSelectPrompt: (SuggestedPromptItem) -> Unit,
    onOpenPresetLibrary: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val orderedPrompts = remember(selectedAssistant, isAssistantAccessible(AssistantId.CODDER), isAssistantAccessible(AssistantId.BIGAPPLE), isAssistantAccessible(AssistantId.MMC_BOLT), isAssistantAccessible(AssistantId.FRIDAY)) {
        SuggestedPromptCatalog.buildOrderedPrompts(selectedAssistant, isAssistantAccessible)
    }
    val rowCd = stringResource(R.string.suggested_prompts_cd)
    val palette = LocalMmcColors.current

    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp),
        modifier = modifier
            .fillMaxWidth()
            .semantics { contentDescription = rowCd }
            .testTag("suggested_prompts_row")
    ) {
        if (onOpenPresetLibrary != null) {
            item(key = "open_preset_library_chip") {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = com.example.ui.theme.AccentBlue.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, com.example.ui.theme.AccentBlue.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .clickable(onClick = onOpenPresetLibrary)
                        .testTag("suggested_prompts_library_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Bookmarks,
                            contentDescription = stringResource(R.string.preset_library_button_cd),
                            tint = com.example.ui.theme.AccentBlue,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = stringResource(R.string.preset_library_title),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = palette.textPrimary,
                            maxLines = 1
                        )
                    }
                }
            }
        }
        items(orderedPrompts, key = { it.id }) { item ->
            val accessible = isAssistantAccessible(item.targetAssistant)
            SuggestedPromptChipCard(
                item = item,
                isActivePersona = item.targetAssistant == selectedAssistant,
                isAccessible = accessible,
                onClick = { onSelectPrompt(item) }
            )
        }
    }
}

@Composable
private fun SuggestedPromptChipCard(
    item: SuggestedPromptItem,
    isActivePersona: Boolean,
    isAccessible: Boolean,
    onClick: () -> Unit
) {
    val palette = LocalMmcColors.current
    val accent = assistantAccentColor(item.targetAssistant)
    val lockedDescription = if (!isAccessible) {
        stringResource(R.string.suggested_prompt_locked_cd, item.targetAssistant.displayName)
    } else {
        "${item.title} (${item.targetAssistant.displayName})"
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = palette.secondaryBg,
        border = BorderStroke(
            width = 1.dp,
            color = if (isActivePersona && isAccessible) accent.copy(alpha = 0.5f) else palette.border
        ),
        tonalElevation = if (isActivePersona) 2.dp else 0.dp,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .semantics { contentDescription = lockedDescription }
            .testTag("suggested_prompt_chip_${item.id}")
    ) {
        Row(
            modifier = Modifier
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            accent.copy(alpha = if (isActivePersona) 0.14f else 0.08f),
                            palette.secondaryBg
                        )
                    )
                )
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = iconForPromptType(item.iconType),
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(15.dp)
                )
            }

            Text(
                text = item.title,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = if (isAccessible) palette.textPrimary else palette.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Surface(
                shape = RoundedCornerShape(999.dp),
                color = accent.copy(alpha = 0.14f)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    if (!isAccessible) {
                        Icon(
                            imageVector = Icons.Outlined.Lock,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(10.dp)
                        )
                    }
                    Text(
                        text = item.targetAssistant.displayName,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Medium,
                        color = accent,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

private fun iconForPromptType(iconType: SuggestedPromptIcon): ImageVector = when (iconType) {
    SuggestedPromptIcon.STUDY -> Icons.Outlined.School
    SuggestedPromptIcon.TRANSLATE -> Icons.Outlined.Translate
    SuggestedPromptIcon.CODE -> Icons.Outlined.Code
    SuggestedPromptIcon.DEBUG -> Icons.Outlined.BugReport
    SuggestedPromptIcon.IMAGE -> Icons.Outlined.Image
    SuggestedPromptIcon.BRAINSTORM -> Icons.Outlined.Lightbulb
    SuggestedPromptIcon.SUMMARIZE -> Icons.Outlined.AutoAwesome
    SuggestedPromptIcon.WEB_SEARCH -> Icons.Outlined.Public
    SuggestedPromptIcon.RESEARCH -> Icons.Outlined.TravelExplore
}
