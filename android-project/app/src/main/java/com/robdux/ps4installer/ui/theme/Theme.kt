package com.robdux.ps4installer.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object RobduxColors {
    val Background = Color(0xFF111622)
    val Surface = Color(0xFF182032)
    val SurfaceRaised = Color(0xFF1E2940)
    val InputBg = Color(0xFF0F1522)
    val LogBg = Color(0xFF0B0F19)
    val Border = Color(0xFF28354F)

    val CyanAccent = Color(0xFF66E0FF)
    val TextPrimary = Color(0xFFE2E8F0)
    val TextSecondary = Color(0xFF9FB3C8)
    val LogText = Color(0xFFD6E4F0)

    val ProvisionBlue = Color(0xFF1F6FEB)
    val PkgGreen = Color(0xFF238636)
    val BridgePurple = Color(0xFF8957E5)
    val FullSetupAmber = Color(0xFFD29922)
    val ErrorRed = Color(0xFFF85149)
    val SuccessGreen = Color(0xFF3FB950)
    val WarnAmber = Color(0xFFE3B341)
}

private val RobduxDarkColorScheme = darkColorScheme(
    primary = RobduxColors.CyanAccent,
    onPrimary = RobduxColors.Background,
    secondary = RobduxColors.ProvisionBlue,
    onSecondary = Color.White,
    tertiary = RobduxColors.BridgePurple,
    background = RobduxColors.Background,
    onBackground = RobduxColors.TextPrimary,
    surface = RobduxColors.Surface,
    onSurface = RobduxColors.TextPrimary,
    surfaceVariant = RobduxColors.SurfaceRaised,
    onSurfaceVariant = RobduxColors.TextSecondary,
    outline = RobduxColors.Border,
    error = RobduxColors.ErrorRed,
    onError = Color.White
)

@Composable
fun RobduxTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = RobduxDarkColorScheme,
        content = content
    )
}
