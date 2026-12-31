package com.gitledger.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

data class GitHubPalette(
    val isDark: Boolean,
    val bgCanvas: Color,
    val bgSurface: Color,
    val bgSubtle: Color,
    val glassSurface: Color,
    val glassElevated: Color,
    val glassBorder: Color,
    val border: Color,
    val textPrimary: Color,
    val textMuted: Color,
    val accentBlue: Color,
    val success: Color,
    val successStrong: Color,
    val danger: Color,
    val warning: Color,
    val glowPrimary: Color,
    val glowSecondary: Color,
    val cellEmpty: Color,
    val cellBorder: Color,
    val pos1: Color,
    val pos2: Color,
    val pos3: Color,
    val pos4: Color,
    val neg1: Color,
    val neg2: Color,
    val neg3: Color,
    val neg4: Color
)

val GitHubDarkPalette = GitHubPalette(
    isDark = true,
    bgCanvas = Color(0xFF000000),
    bgSurface = Color(0xFF161616),
    bgSubtle = Color(0xFF1E1E1E),
    glassSurface = Color(0xFF161616),
    glassElevated = Color(0xFF1C1C1C),
    glassBorder = Color(0x26FFFFFF),
    border = Color(0x1FFFFFFF),
    textPrimary = Color(0xFFF5F7FA),
    textMuted = Color(0xFF8E95A2),
    accentBlue = Color(0xFFFFFFFF),
    success = Color(0xFF39D353),
    successStrong = Color(0xFF238636),
    danger = Color(0xFFFF5C5C),
    warning = Color(0xFFE3B341),
    glowPrimary = Color(0x00000000),
    glowSecondary = Color(0x00000000),
    cellEmpty = Color(0xFF111318),
    cellBorder = Color(0x1AFFFFFF),
    pos1 = Color(0xFF0E4429),
    pos2 = Color(0xFF006D32),
    pos3 = Color(0xFF26A641),
    pos4 = Color(0xFF39D353),
    neg1 = Color(0xFF490202),
    neg2 = Color(0xFF6E0E0E),
    neg3 = Color(0xFFB62324),
    neg4 = Color(0xFFF85149)
)

val GitHubLightPalette = GitHubPalette(
    isDark = false,
    bgCanvas = Color(0xFFF6F8FA),
    bgSurface = Color(0xFFFFFFFF),
    bgSubtle = Color(0xFFEFF1F3),
    glassSurface = Color(0xCCFFFFFF),
    glassElevated = Color(0xEBFFFFFF),
    glassBorder = Color(0x241B1F23),
    border = Color(0xFFD0D7DE),
    textPrimary = Color(0xFF1F2328),
    textMuted = Color(0xFF656D76),
    accentBlue = Color(0xFF0969DA),
    success = Color(0xFF116329),
    successStrong = Color(0xFF1F883D),
    danger = Color(0xFFA40E26),
    warning = Color(0xFF7D4E00),
    glowPrimary = Color(0x1A40C463),
    glowSecondary = Color(0x140969DA),
    cellEmpty = Color(0xFFEBEDF0),
    cellBorder = Color(0x0F1B1F23),
    pos1 = Color(0xFF9BE9A8),
    pos2 = Color(0xFF40C463),
    pos3 = Color(0xFF30A14E),
    pos4 = Color(0xFF216E39),
    neg1 = Color(0xFFFFCECB),
    neg2 = Color(0xFFFF8182),
    neg3 = Color(0xFFCF222E),
    neg4 = Color(0xFF82071E)
)

val LocalGitHubPalette = staticCompositionLocalOf { GitHubDarkPalette }

@Composable
fun GitLedgerTheme(darkTheme: Boolean, content: @Composable () -> Unit) {
    val palette = if (darkTheme) GitHubDarkPalette else GitHubLightPalette
    val scheme = if (darkTheme) {
        darkColorScheme(
            background = palette.bgCanvas,
            surface = palette.bgSurface,
            surfaceVariant = palette.bgSubtle,
            primary = palette.successStrong,
            secondary = palette.success,
            error = palette.danger,
            onBackground = palette.textPrimary,
            onSurface = palette.textPrimary,
            onSurfaceVariant = palette.textMuted,
            onPrimary = Color.White,
            outline = palette.glassBorder
        )
    } else {
        lightColorScheme(
            background = palette.bgCanvas,
            surface = palette.bgSurface,
            surfaceVariant = palette.bgSubtle,
            primary = palette.successStrong,
            secondary = palette.success,
            error = palette.danger,
            onBackground = palette.textPrimary,
            onSurface = palette.textPrimary,
            onSurfaceVariant = palette.textMuted,
            onPrimary = Color.White,
            outline = palette.border
        )
    }
    CompositionLocalProvider(LocalGitHubPalette provides palette) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}
