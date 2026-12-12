package com.example.ui.theme

import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

@Immutable
data class MmcBoltColors(
    val isDark: Boolean,
    val background: Color,
    val sidebar: Color,
    val secondaryBg: Color,
    val elevatedBg: Color,
    val border: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val accentBlue: Color,
    val accentPurple: Color,
    val codeBackground: Color,
    val userBubbleBg: Color
)

val LocalMmcColors = staticCompositionLocalOf {
    MmcBoltColors(
        isDark = true,
        background = BrandBackgroundDark,
        sidebar = BrandSidebarDark,
        secondaryBg = BrandSecondaryDark,
        elevatedBg = BrandSurfaceElevatedDark,
        border = BrandBorderDark,
        textPrimary = BrandTextPrimaryDark,
        textSecondary = BrandTextSecondaryDark,
        accentBlue = AccentBlue,
        accentPurple = AccentPurple,
        codeBackground = CodeBgDark,
        userBubbleBg = BrandSecondaryDark
    )
}

private val MmcShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

private val BrandDarkColorScheme = darkColorScheme(
    primary = AccentBlue,
    onPrimary = Color.White,
    primaryContainer = AccentBlue.copy(alpha = 0.22f),
    onPrimaryContainer = Color.White,
    secondary = AccentPurple,
    onSecondary = Color.White,
    secondaryContainer = AccentPurple.copy(alpha = 0.22f),
    onSecondaryContainer = Color.White,
    tertiary = AccentEmerald,
    background = BrandBackgroundDark,
    onBackground = BrandTextPrimaryDark,
    surface = BrandSecondaryDark,
    onSurface = BrandTextPrimaryDark,
    surfaceVariant = BrandSurfaceElevatedDark,
    onSurfaceVariant = BrandTextSecondaryDark,
    surfaceContainerLowest = BrandBackgroundDark,
    surfaceContainerLow = BrandSidebarDark,
    surfaceContainer = BrandSecondaryDark,
    surfaceContainerHigh = BrandSurfaceElevatedDark,
    surfaceContainerHighest = Color(0xFF2D2D34),
    outline = BrandBorderDark,
    outlineVariant = BrandBorderDark,
    error = AccentRose,
    onError = Color.White
)

private val BrandLightColorScheme = lightColorScheme(
    primary = AccentBlue,
    onPrimary = Color.White,
    primaryContainer = AccentBlue.copy(alpha = 0.14f),
    onPrimaryContainer = BrandTextPrimaryLight,
    secondary = AccentPurple,
    onSecondary = Color.White,
    secondaryContainer = AccentPurple.copy(alpha = 0.14f),
    onSecondaryContainer = BrandTextPrimaryLight,
    tertiary = AccentEmerald,
    background = BrandBackgroundLight,
    onBackground = BrandTextPrimaryLight,
    surface = BrandSecondaryLight,
    onSurface = BrandTextPrimaryLight,
    surfaceVariant = BrandSurfaceElevatedLight,
    onSurfaceVariant = BrandTextSecondaryLight,
    surfaceContainerLowest = BrandBackgroundLight,
    surfaceContainerLow = BrandSidebarLight,
    surfaceContainer = BrandSecondaryLight,
    surfaceContainerHigh = BrandSurfaceElevatedLight,
    surfaceContainerHighest = Color(0xFFE1E5EE),
    outline = BrandBorderLight,
    outlineVariant = BrandBorderLight,
    error = AccentRose,
    onError = Color.White
)

@Composable
fun MmcBoltTheme(
    darkTheme: Boolean = true,
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val useDynamic = dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    val targetScheme: ColorScheme = when {
        useDynamic && darkTheme -> dynamicDarkColorScheme(context)
        useDynamic && !darkTheme -> dynamicLightColorScheme(context)
        darkTheme -> BrandDarkColorScheme
        else -> BrandLightColorScheme
    }

    val animSpec = tween<Color>(durationMillis = 260)

    val primary by animateColorAsState(targetScheme.primary, animSpec, label = "primary")
    val onPrimary by animateColorAsState(targetScheme.onPrimary, animSpec, label = "onPrimary")
    val primaryContainer by animateColorAsState(targetScheme.primaryContainer, animSpec, label = "primaryContainer")
    val onPrimaryContainer by animateColorAsState(targetScheme.onPrimaryContainer, animSpec, label = "onPrimaryContainer")
    val secondary by animateColorAsState(targetScheme.secondary, animSpec, label = "secondary")
    val onSecondary by animateColorAsState(targetScheme.onSecondary, animSpec, label = "onSecondary")
    val secondaryContainer by animateColorAsState(targetScheme.secondaryContainer, animSpec, label = "secondaryContainer")
    val onSecondaryContainer by animateColorAsState(targetScheme.onSecondaryContainer, animSpec, label = "onSecondaryContainer")
    val tertiary by animateColorAsState(targetScheme.tertiary, animSpec, label = "tertiary")
    val bg by animateColorAsState(targetScheme.background, animSpec, label = "bg")
    val onBg by animateColorAsState(targetScheme.onBackground, animSpec, label = "onBg")
    val surface by animateColorAsState(targetScheme.surface, animSpec, label = "surface")
    val onSurface by animateColorAsState(targetScheme.onSurface, animSpec, label = "onSurface")
    val surfaceVariant by animateColorAsState(targetScheme.surfaceVariant, animSpec, label = "surfaceVariant")
    val onSurfaceVariant by animateColorAsState(targetScheme.onSurfaceVariant, animSpec, label = "onSurfaceVariant")
    val containerLowest by animateColorAsState(targetScheme.surfaceContainerLowest, animSpec, label = "containerLowest")
    val containerLow by animateColorAsState(targetScheme.surfaceContainerLow, animSpec, label = "containerLow")
    val container by animateColorAsState(targetScheme.surfaceContainer, animSpec, label = "container")
    val containerHigh by animateColorAsState(targetScheme.surfaceContainerHigh, animSpec, label = "containerHigh")
    val containerHighest by animateColorAsState(targetScheme.surfaceContainerHighest, animSpec, label = "containerHighest")
    val outline by animateColorAsState(targetScheme.outline, animSpec, label = "outline")
    val outlineVariant by animateColorAsState(targetScheme.outlineVariant, animSpec, label = "outlineVariant")

    val brandSidebar by animateColorAsState(
        targetValue = if (darkTheme) BrandSidebarDark else BrandSidebarLight,
        animationSpec = animSpec,
        label = "brandSidebar"
    )
    val brandSecondary by animateColorAsState(
        targetValue = if (darkTheme) BrandSecondaryDark else BrandSecondaryLight,
        animationSpec = animSpec,
        label = "brandSecondary"
    )
    val brandElevated by animateColorAsState(
        targetValue = if (darkTheme) BrandSurfaceElevatedDark else BrandSurfaceElevatedLight,
        animationSpec = animSpec,
        label = "brandElevated"
    )
    val brandCodeBg by animateColorAsState(
        targetValue = if (darkTheme) CodeBgDark else CodeBgLight,
        animationSpec = animSpec,
        label = "brandCodeBg"
    )

    val sidebarColor = if (useDynamic) containerLow else brandSidebar
    val secondarySurfaceColor = if (useDynamic) container else brandSecondary
    val elevatedColor = if (useDynamic) containerHigh else brandElevated
    val codeBg = if (useDynamic) {
        if (darkTheme) containerLowest else containerLow
    } else {
        brandCodeBg
    }

    val palette = MmcBoltColors(
        isDark = darkTheme,
        background = bg,
        sidebar = sidebarColor,
        secondaryBg = secondarySurfaceColor,
        elevatedBg = elevatedColor,
        border = outlineVariant,
        textPrimary = onBg,
        textSecondary = onSurfaceVariant,
        accentBlue = primary,
        accentPurple = if (useDynamic) tertiary else secondary,
        codeBackground = codeBg,
        userBubbleBg = if (useDynamic) containerHigh else secondarySurfaceColor
    )

    val animatedColorScheme = targetScheme.copy(
        primary = primary,
        onPrimary = onPrimary,
        primaryContainer = primaryContainer,
        onPrimaryContainer = onPrimaryContainer,
        secondary = secondary,
        onSecondary = onSecondary,
        secondaryContainer = secondaryContainer,
        onSecondaryContainer = onSecondaryContainer,
        tertiary = tertiary,
        background = bg,
        onBackground = onBg,
        surface = surface,
        onSurface = onSurface,
        surfaceVariant = surfaceVariant,
        onSurfaceVariant = onSurfaceVariant,
        surfaceContainerLowest = containerLowest,
        surfaceContainerLow = containerLow,
        surfaceContainer = container,
        surfaceContainerHigh = containerHigh,
        surfaceContainerHighest = containerHighest,
        outline = outline,
        outlineVariant = outlineVariant
    )

    CompositionLocalProvider(LocalMmcColors provides palette) {
        MaterialTheme(
            colorScheme = animatedColorScheme,
            typography = Typography,
            shapes = MmcShapes,
            content = content
        )
    }
}
