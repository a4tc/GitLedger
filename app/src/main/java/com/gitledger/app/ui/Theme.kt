package com.gitledger.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

data class GitHubPalette(
    val isDark: Boolean,
    val bgCanvas: Color,
    val bgSurface: Color,
    val bgSubtle: Color,
    val railBg: Color,
    val glassSurface: Color,
    val glassElevated: Color,
    val glassBorder: Color,
    val hairline: Color,
    val border: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val textDim: Color,
    val accentBlue: Color,
    val success: Color,
    val successStrong: Color,
    val danger: Color,
    val warning: Color,
    val focus: Color,
    val dotEmpty: Color,
    val dotActive: Color,
    val dotDebt: Color
)

val GitHubDarkPalette = GitHubPalette(
    isDark = true,
    bgCanvas = Color(0xFF000000),
    bgSurface = Color(0xFF0A0A0A),
    bgSubtle = Color(0xFF141414),
    railBg = Color(0xFF000000),
    glassSurface = Color(0xFF0E0E0E),
    glassElevated = Color(0xFF121212),
    glassBorder = Color(0xFF242424),
    hairline = Color(0xFF1E1E1E),
    border = Color(0xFF262626),
    textPrimary = Color(0xFFF4F4F4),
    textSecondary = Color(0xFFB3B3B3),
    textMuted = Color(0xFF787878),
    textDim = Color(0xFF4D4D4D),
    accentBlue = Color(0xFFE5E5E5),
    success = Color(0xFF4ADE80),
    successStrong = Color(0xFF22C55E),
    danger = Color(0xFFF06A6A),
    warning = Color(0xFFE3B341),
    focus = Color(0xFFFFFFFF),
    dotEmpty = Color(0xFF454545),
    dotActive = Color(0xFFF0F0F0),
    dotDebt = Color(0xFFF06A6A)
)

val GitHubLightPalette = GitHubPalette(
    isDark = false,
    bgCanvas = Color(0xFFFAFAFA),
    bgSurface = Color(0xFFFFFFFF),
    bgSubtle = Color(0xFFF1F1F1),
    railBg = Color(0xFFF4F4F4),
    glassSurface = Color(0xFFFFFFFF),
    glassElevated = Color(0xFFFFFFFF),
    glassBorder = Color(0xFFE2E2E2),
    hairline = Color(0xFFE5E5E5),
    border = Color(0xFFD4D4D4),
    textPrimary = Color(0xFF0F0F0F),
    textSecondary = Color(0xFF4A4A4A),
    textMuted = Color(0xFF6E6E6E),
    textDim = Color(0xFF9E9E9E),
    accentBlue = Color(0xFF171717),
    success = Color(0xFF15803D),
    successStrong = Color(0xFF16A34A),
    danger = Color(0xFFDC2626),
    warning = Color(0xFFB45309),
    focus = Color(0xFF0F0F0F),
    dotEmpty = Color(0xFFCCCCCC),
    dotActive = Color(0xFF171717),
    dotDebt = Color(0xFFDC2626)
)

val LocalGitHubPalette = staticCompositionLocalOf { GitHubDarkPalette }

private val LedgerTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Light,
        fontSize = 40.sp,
        letterSpacing = (-1.2).sp,
        fontFeatureSettings = "tnum"
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 15.sp,
        letterSpacing = (-0.1).sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        letterSpacing = 0.8.sp
    )
)

@Composable
fun GitLedgerTheme(darkTheme: Boolean, content: @Composable () -> Unit) {
    val palette = if (darkTheme) GitHubDarkPalette else GitHubLightPalette
    val scheme = if (darkTheme) {
        darkColorScheme(
            background = palette.bgCanvas,
            surface = palette.bgSurface,
            surfaceVariant = palette.bgSubtle,
            primary = palette.focus,
            secondary = palette.success,
            error = palette.danger,
            onBackground = palette.textPrimary,
            onSurface = palette.textPrimary,
            onSurfaceVariant = palette.textMuted,
            onPrimary = Color.Black,
            outline = palette.hairline
        )
    } else {
        lightColorScheme(
            background = palette.bgCanvas,
            surface = palette.bgSurface,
            surfaceVariant = palette.bgSubtle,
            primary = palette.focus,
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
        MaterialTheme(
            colorScheme = scheme,
            typography = LedgerTypography,
            content = content
        )
    }
}
