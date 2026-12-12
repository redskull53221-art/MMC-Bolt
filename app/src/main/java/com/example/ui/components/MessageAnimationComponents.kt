package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.model.AssistantId
import com.example.domain.model.BigAppleAspectRatio
import com.example.domain.model.BigAppleStyle
import com.example.ui.theme.AccentBlue
import com.example.ui.theme.AccentPurple
import com.example.ui.theme.LocalMmcColors
import kotlinx.coroutines.launch

object MessageEntranceTracker {
    fun seedExistingConversationHistory(
        messageIds: List<String>,
        seenIds: MutableSet<String>
    ): Boolean {
        if (messageIds.size <= 1) return false
        seenIds.addAll(messageIds)
        return true
    }

    fun consumeAnimationEligibility(
        messageId: String,
        seenIds: MutableSet<String>
    ): Boolean = seenIds.add(messageId)
}

@Composable
fun AnimatedChatMessageEntrance(
    messageId: String,
    isUser: Boolean,
    shouldAnimate: Boolean,
    onAnimationStarted: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val density = LocalDensity.current.density
    val initialAlpha = if (shouldAnimate) 0f else 1f
    val initialOffsetDp = if (shouldAnimate) (if (isUser) 16f else 14f) else 0f
    val initialScale = if (shouldAnimate) 0.975f else 1f

    val alpha = remember(messageId) { Animatable(initialAlpha) }
    val offsetY = remember(messageId) { Animatable(initialOffsetDp) }
    val scale = remember(messageId) { Animatable(initialScale) }

    LaunchedEffect(messageId, shouldAnimate) {
        if (shouldAnimate && alpha.value < 1f) {
            onAnimationStarted()
            launch {
                alpha.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing)
                )
            }
            launch {
                offsetY.animateTo(
                    targetValue = 0f,
                    animationSpec = spring(
                        dampingRatio = 0.88f,
                        stiffness = Spring.StiffnessMediumLow
                    )
                )
            }
            launch {
                scale.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing)
                )
            }
        }
    }

    Box(
        modifier = modifier.graphicsLayer {
            this.alpha = alpha.value
            this.translationY = offsetY.value * density
            this.scaleX = scale.value
            this.scaleY = scale.value
        }
    ) {
        content()
    }
}

@Composable
fun ImageSynthesisShimmerBox(
    prompt: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    val palette = LocalMmcColors.current
    val transition = rememberInfiniteTransition(label = "imageSynthesisShimmer")
    val shimmerShift by transition.animateFloat(
        initialValue = -350f,
        targetValue = 1250f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmerOffset"
    )

    val shimmerBrush = Brush.linearGradient(
        colors = listOf(
            palette.secondaryBg,
            AccentPurple.copy(alpha = 0.16f),
            AccentBlue.copy(alpha = 0.22f),
            palette.secondaryBg
        ),
        start = Offset(shimmerShift, shimmerShift * 0.45f),
        end = Offset(shimmerShift + 420f, (shimmerShift + 420f) * 0.45f)
    )

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = palette.secondaryBg,
        border = BorderStroke(1.dp, AccentPurple.copy(alpha = 0.4f)),
        modifier = modifier
            .fillMaxWidth()
            .height(220.dp)
            .clip(RoundedCornerShape(16.dp))
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(shimmerBrush),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = palette.elevatedBg.copy(alpha = 0.9f),
                    border = BorderStroke(1.dp, AccentPurple.copy(alpha = 0.45f))
                ) {
                    Box(
                        modifier = Modifier.size(48.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(
                            color = AccentPurple,
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.size(34.dp)
                        )
                        Icon(
                            imageVector = Icons.Outlined.AutoAwesome,
                            contentDescription = null,
                            tint = AccentBlue,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.textPrimary
                )
                Text(
                    text = prompt,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun GeneratingImageChatBubble(
    prompt: String,
    style: BigAppleStyle,
    aspectRatio: BigAppleAspectRatio,
    modifier: Modifier = Modifier
) {
    val accent = assistantAccentColor(AssistantId.BIGAPPLE)
    val density = LocalDensity.current.density
    val alpha = remember { Animatable(0f) }
    val offsetY = remember { Animatable(14f) }

    LaunchedEffect(Unit) {
        launch { alpha.animateTo(1f, tween(220, easing = FastOutSlowInEasing)) }
        launch { offsetY.animateTo(0f, spring(dampingRatio = 0.88f, stiffness = Spring.StiffnessMediumLow)) }
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                this.alpha = alpha.value
                this.translationY = offsetY.value * density
            }
            .testTag("chat_image_generating_bubble"),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Top
    ) {
        Surface(
            shape = CircleShape,
            color = accent.copy(alpha = 0.16f),
            border = BorderStroke(1.dp, accent.copy(alpha = 0.4f)),
            modifier = Modifier.size(30.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                AssistantBadgeIcon(
                    assistant = AssistantId.BIGAPPLE,
                    size = 16.dp,
                    tint = accent
                )
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "AI Image Studio",
                    style = MaterialTheme.typography.labelMedium,
                    color = accent,
                    fontWeight = FontWeight.Bold
                )
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = accent.copy(alpha = 0.12f)
                ) {
                    Text(
                        text = "${style.label} · ${aspectRatio.label}",
                        style = MaterialTheme.typography.labelSmall,
                        color = accent,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }

            ImageSynthesisShimmerBox(
                prompt = "“$prompt”",
                subtitle = "Synthesizing with Gemini (20–50s)…"
            )
            Spacer(Modifier.height(2.dp))
        }
    }
}
