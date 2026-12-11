package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.model.ThemePreference

private val CutSyncDarkColorScheme = darkColorScheme(
    primary = TallyVermilionDark,
    onPrimary = Color.White,
    primaryContainer = TallyVermilionDark.copy(alpha = 0.14f),
    onPrimaryContainer = TallyVermilionDark,
    secondary = DarkTextPrimary,
    onSecondary = CinemaBlack,
    secondaryContainer = CinemaSurfaceAlt,
    onSecondaryContainer = DarkTextPrimary,
    tertiary = SyncGreenDark,
    onTertiary = CinemaBlack,
    background = CinemaBlack,
    onBackground = DarkTextPrimary,
    surface = CinemaSurface,
    onSurface = DarkTextPrimary,
    surfaceVariant = CinemaSurfaceAlt,
    onSurfaceVariant = DarkTextSecondary,
    surfaceContainerLowest = CinemaBlack,
    surfaceContainerLow = CinemaSurface,
    surfaceContainer = CinemaSurfaceAlt,
    surfaceContainerHigh = CinemaElevated,
    surfaceContainerHighest = CinemaHairline,
    outline = DarkTextMuted,
    outlineVariant = CinemaHairline,
    error = ErrorCrimsonDark,
    onError = Color.White,
)

private val CutSyncLightColorScheme = lightColorScheme(
    primary = TallyVermilionLight,
    onPrimary = Color.White,
    primaryContainer = TallyVermilionLight.copy(alpha = 0.10f),
    onPrimaryContainer = TallyVermilionLight,
    secondary = LightTextPrimary,
    onSecondary = Color.White,
    secondaryContainer = DaylightSurfaceAlt,
    onSecondaryContainer = LightTextPrimary,
    tertiary = SyncGreenLight,
    onTertiary = Color.White,
    background = DaylightPaper,
    onBackground = LightTextPrimary,
    surface = DaylightSurface,
    onSurface = LightTextPrimary,
    surfaceVariant = DaylightSurfaceAlt,
    onSurfaceVariant = LightTextSecondary,
    surfaceContainerLowest = DaylightSurface,
    surfaceContainerLow = DaylightPaper,
    surfaceContainer = DaylightSurfaceAlt,
    surfaceContainerHigh = DaylightElevated,
    surfaceContainerHighest = DaylightHairline,
    outline = LightTextMuted,
    outlineVariant = DaylightHairline,
    error = ErrorCrimsonLight,
    onError = Color.White,
)

private val CutSyncShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(22.dp),
)

val LocalStudioPalette = staticCompositionLocalOf { DarkStudioPalette }

object StudioTheme {
    val colors: StudioPalette
        @Composable
        @ReadOnlyComposable
        get() = LocalStudioPalette.current
}

@Composable
fun CutSyncTheme(
    themePreference: ThemePreference = ThemePreference.SYSTEM,
    content: @Composable () -> Unit,
) {
    val useDark = when (themePreference) {
        ThemePreference.SYSTEM -> isSystemInDarkTheme()
        ThemePreference.LIGHT -> false
        ThemePreference.DARK -> true
    }

    val colorScheme = if (useDark) CutSyncDarkColorScheme else CutSyncLightColorScheme
    val studioPalette = if (useDark) DarkStudioPalette else LightStudioPalette

    CompositionLocalProvider(LocalStudioPalette provides studioPalette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = CutSyncTypography,
            shapes = CutSyncShapes,
            content = content,
        )
    }
}
