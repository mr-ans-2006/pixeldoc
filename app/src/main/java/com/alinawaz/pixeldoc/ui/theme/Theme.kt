package com.alinawaz.pixeldoc.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/** Extra retro tokens Material3 has no slot for. */
data class RetroTokens(
    val isDarkChrome: Boolean,
    val border: Color,
    val borderActive: Color,
    val offsetShadow: Color,
    val accentFill: Color,
    val onAccentFill: Color,
    val alert: Color
)

val LocalRetro = staticCompositionLocalOf {
    RetroTokens(
        isDarkChrome = false,
        border = BorderLight,
        borderActive = InkDark,
        offsetShadow = InkDark,
        accentFill = TerminalGreen,
        onAccentFill = InkDark,
        alert = AlertYellow
    )
}

private val LightScheme = lightColorScheme(
    primary = TerminalGreen,
    onPrimary = InkDark,
    background = PaperBg,
    onBackground = InkDark,
    surface = PaperSurface,
    onSurface = InkDark,
    surfaceVariant = PaperSurface,
    onSurfaceVariant = TextSecondaryLight,
    outline = BorderLight
)

private val DarkScheme = darkColorScheme(
    // Dark Chrome rule: green is NEVER a solid fill on charcoal.
    // It appears only as 1dp borders / focus rings / active text.
    primary = TerminalGreen,
    onPrimary = CharcoalBg,
    background = CharcoalBg,
    onBackground = TextPrimaryDark,
    surface = CharcoalSurface,
    onSurface = TextPrimaryDark,
    surfaceVariant = CharcoalSurface,
    onSurfaceVariant = TextSecondaryDark,
    outline = BorderDark
)

@Composable
fun PixelDocTheme(darkChrome: Boolean, content: @Composable () -> Unit) {
    val tokens = if (darkChrome) {
        RetroTokens(
            isDarkChrome = true,
            border = BorderDark,
            borderActive = TerminalGreen,
            offsetShadow = OffsetBlack,
            accentFill = CharcoalSurface,
            onAccentFill = TerminalGreen,
            alert = AlertYellow
        )
    } else {
        RetroTokens(
            isDarkChrome = false,
            border = BorderLight,
            borderActive = InkDark,
            offsetShadow = InkDark,
            accentFill = TerminalGreen,
            onAccentFill = InkDark,
            alert = AlertYellow
        )
    }
    CompositionLocalProvider(LocalRetro provides tokens) {
        MaterialTheme(
            colorScheme = if (darkChrome) DarkScheme else LightScheme,
            typography = PixelDocTypography,
            content = content
        )
    }
}
