package com.prabh.attendance_and_progress_tracker.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class AppStatusColors(
    val safe: Color,
    val onSafe: Color,
    val warning: Color,
    val danger: Color,
    val locked: Color
)

private val DarkStatusColors = AppStatusColors(
    safe = SafeGreen,
    onSafe = OnSafeGreen,
    warning = WarningAmber,
    danger = DangerRed,
    locked = LockedSlate
)

private val LightStatusColors = AppStatusColors(
    safe = SafeGreenLight,
    onSafe = Color.White,
    warning = WarningAmberLight,
    danger = DangerRedLight,
    locked = LockedSlateLight
)

val LocalAppStatusColors = staticCompositionLocalOf { DarkStatusColors }

private val AppDarkColorScheme = darkColorScheme(
    primary = AccentPrimary,
    onPrimary = Color(0xFF081933),
    secondary = SafeGreen,
    onSecondary = OnSafeGreen,
    background = BackgroundDark,
    onBackground = TextPrimaryDark,
    surface = SurfaceDark,
    onSurface = TextPrimaryDark,
    surfaceVariant = SurfaceElevatedDark,
    onSurfaceVariant = TextSecondaryDark,
    error = DangerRed,
    onError = Color.White,
    outline = BorderSubtleDark
)

private val AppLightColorScheme = lightColorScheme(
    primary = AccentPrimaryLight,
    onPrimary = Color.White,
    secondary = SafeGreenLight,
    onSecondary = Color.White,
    background = BackgroundLight,
    onBackground = TextPrimaryLight,
    surface = SurfaceLight,
    onSurface = TextPrimaryLight,
    surfaceVariant = SurfaceElevatedLight,
    onSurfaceVariant = TextSecondaryLight,
    error = DangerRedLight,
    onError = Color.White,
    outline = BorderSubtleLight
)

object AppTheme {
    val status: AppStatusColors
        @Composable get() = LocalAppStatusColors.current
}

@Composable
fun AttendanceAndProgressTrackerTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) AppDarkColorScheme else AppLightColorScheme
    val statusColors = if (darkTheme) DarkStatusColors else LightStatusColors

    CompositionLocalProvider(LocalAppStatusColors provides statusColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            content = content
        )
    }
}
