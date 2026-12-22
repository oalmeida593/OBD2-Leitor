package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class DiagnosticColors(
    val success: Color,
    val successContainer: Color,
    val onSuccessContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val onWarningContainer: Color,
    val border: Color,
    val divider: Color,
    val terminalBg: Color,
    val terminalBorder: Color,
    val tx: Color,
    val rx: Color,
    val logInfo: Color,
    val logWarn: Color,
    val logError: Color,
    val catChassis: Color,
    val catChassisBg: Color,
    val catBody: Color,
    val catBodyBg: Color,
    val catNetwork: Color,
    val catNetworkBg: Color,
)

private val DarkDiagnosticColors = DiagnosticColors(
    success = ReadyEmerald,
    successContainer = ReadyEmeraldDim,
    onSuccessContainer = ReadyEmeraldOnContainer,
    warning = IgnitionAmber,
    warningContainer = IgnitionAmberDim,
    onWarningContainer = IgnitionAmberOnContainer,
    border = SlateBorder,
    divider = SlateDivider,
    terminalBg = TerminalBackground,
    terminalBorder = TerminalBorder,
    tx = TerminalTx,
    rx = TerminalRx,
    logInfo = TerminalInfo,
    logWarn = TerminalWarn,
    logError = TerminalError,
    catChassis = DiagnosticCyan,
    catChassisBg = DiagnosticCyanDim,
    catBody = BodyViolet,
    catBodyBg = BodyVioletDim,
    catNetwork = NetworkCoral,
    catNetworkBg = NetworkCoralDim,
)

private val LightDiagnosticColors = DiagnosticColors(
    success = LightEmerald,
    successContainer = LightEmeraldContainer,
    onSuccessContainer = LightEmerald,
    warning = LightAmber,
    warningContainer = LightAmberContainer,
    onWarningContainer = LightAmber,
    border = LightBorder,
    divider = LightBorder,
    terminalBg = TerminalBackground,
    terminalBorder = SlateBorder,
    tx = TerminalTx,
    rx = TerminalRx,
    logInfo = TerminalInfo,
    logWarn = TerminalWarn,
    logError = TerminalError,
    catChassis = LightCyanPrimary,
    catChassisBg = LightCyanContainer,
    catBody = Color(0xFF6D28D9),
    catBodyBg = Color(0xFFEDE9FE),
    catNetwork = Color(0xFFBE123C),
    catNetworkBg = Color(0xFFFFE4E6),
)

val LocalDiagnosticColors = staticCompositionLocalOf { DarkDiagnosticColors }

private val ObsidianColorScheme = darkColorScheme(
    primary = DiagnosticCyan,
    onPrimary = Color(0xFF042030),
    primaryContainer = DiagnosticCyanDim,
    onPrimaryContainer = DiagnosticCyanOnContainer,
    secondary = IgnitionAmber,
    onSecondary = Color(0xFF281A00),
    secondaryContainer = IgnitionAmberDim,
    onSecondaryContainer = IgnitionAmberOnContainer,
    tertiary = ReadyEmerald,
    onTertiary = Color(0xFF052412),
    tertiaryContainer = ReadyEmeraldDim,
    onTertiaryContainer = ReadyEmeraldOnContainer,
    background = SlateObsidian,
    onBackground = InkPrimary,
    surface = SlateSurface,
    onSurface = InkPrimary,
    surfaceVariant = SlateCard,
    onSurfaceVariant = InkSecondary,
    surfaceContainerLowest = TerminalBackground,
    surfaceContainerLow = SlateSurface,
    surfaceContainer = SlateCard,
    surfaceContainerHigh = SlateCardElevated,
    surfaceContainerHighest = Color(0xFF293645),
    outline = SlateBorder,
    outlineVariant = SlateDivider,
    error = FaultCrimson,
    onError = Color(0xFF2F0505),
    errorContainer = FaultCrimsonDim,
    onErrorContainer = FaultCrimsonOnContainer,
)

private val DaylightColorScheme = lightColorScheme(
    primary = LightCyanPrimary,
    onPrimary = Color.White,
    primaryContainer = LightCyanContainer,
    onPrimaryContainer = Color(0xFF0C4A6E),
    secondary = LightAmber,
    onSecondary = Color.White,
    secondaryContainer = LightAmberContainer,
    onSecondaryContainer = Color(0xFF78350F),
    tertiary = LightEmerald,
    onTertiary = Color.White,
    tertiaryContainer = LightEmeraldContainer,
    onTertiaryContainer = Color(0xFF14532D),
    background = LightCanvas,
    onBackground = LightInk,
    surface = LightSurface,
    onSurface = LightInk,
    surfaceVariant = LightCard,
    onSurfaceVariant = LightInkSecondary,
    outline = LightBorder,
    outlineVariant = LightBorder,
    error = LightCrimson,
    onError = Color.White,
    errorContainer = LightCrimsonContainer,
    onErrorContainer = LightCrimson,
)

val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp),
)

@Composable
fun Obd2LeitorTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) ObsidianColorScheme else DaylightColorScheme
    val diagnosticColors = if (darkTheme) DarkDiagnosticColors else LightDiagnosticColors

    CompositionLocalProvider(LocalDiagnosticColors provides diagnosticColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            shapes = AppShapes,
            content = content,
        )
    }
}

object Obd2Theme {
    val diagnostic: DiagnosticColors
        @Composable get() = LocalDiagnosticColors.current
}
