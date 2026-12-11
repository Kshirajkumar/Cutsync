package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

// Cinema Dark Neutral Ramp (Neutral Carbon & Ink — no blue-purple AI tint)
val CinemaBlack = Color(0xFF0B0B0C)
val CinemaSurface = Color(0xFF141416)
val CinemaSurfaceAlt = Color(0xFF1C1C1F)
val CinemaElevated = Color(0xFF252529)
val CinemaHairline = Color(0xFF2C2C31)

// Daylight Editorial Neutral Ramp (Warm Archival Paper & Stone)
val DaylightPaper = Color(0xFFF6F5F2)
val DaylightSurface = Color(0xFFFFFFFF)
val DaylightSurfaceAlt = Color(0xFFECEAE4)
val DaylightElevated = Color(0xFFE2DFD7)
val DaylightHairline = Color(0xFFDAD6CC)

// Single Disciplined Brand Signal Accent: Cinema Tally Vermilion + Quiet Neutral Ink CTA
val TallyVermilionDark = Color(0xFFFF5232)
val TallyVermilionLight = Color(0xFFD9381B)

// Functional Semantic Accents (Strict Status Usage Only)
val SyncGreenDark = Color(0xFF2DD477)
val SyncGreenLight = Color(0xFF15803D)
val AmberNoticeDark = Color(0xFFF5A524)
val AmberNoticeLight = Color(0xFFB45309)
val ErrorCrimsonDark = Color(0xFFFF4D4F)
val ErrorCrimsonLight = Color(0xFFDC2626)

// Neutral Text Ramps
val DarkTextPrimary = Color(0xFFF4F4F2)
val DarkTextSecondary = Color(0xFFA0A0A6)
val DarkTextMuted = Color(0xFF6B6B73)

val LightTextPrimary = Color(0xFF141416)
val LightTextSecondary = Color(0xFF57575E)
val LightTextMuted = Color(0xFF8A8A94)

@Immutable
data class StudioPalette(
    val isDark: Boolean,
    val background: Color,
    val surface: Color,
    val surfaceAlt: Color,
    val elevated: Color,
    val hairline: Color,
    // Monochrome high-contrast ink button tokens
    val inkButton: Color,
    val onInkButton: Color,
    // Restrained single brand accent (Cinema Tally Vermilion)
    val primaryAccent: Color,
    val onPrimaryAccent: Color,
    // Functional status only
    val secondaryAccent: Color,
    val successAccent: Color,
    val warningAccent: Color,
    val errorAccent: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val shimmerBase: Color,
    val shimmerHighlight: Color,
)

val DarkStudioPalette = StudioPalette(
    isDark = true,
    background = CinemaBlack,
    surface = CinemaSurface,
    surfaceAlt = CinemaSurfaceAlt,
    elevated = CinemaElevated,
    hairline = CinemaHairline,
    inkButton = DarkTextPrimary,
    onInkButton = CinemaBlack,
    primaryAccent = TallyVermilionDark,
    onPrimaryAccent = Color.White,
    secondaryAccent = TallyVermilionDark,
    successAccent = SyncGreenDark,
    warningAccent = AmberNoticeDark,
    errorAccent = ErrorCrimsonDark,
    textPrimary = DarkTextPrimary,
    textSecondary = DarkTextSecondary,
    textMuted = DarkTextMuted,
    shimmerBase = CinemaSurfaceAlt,
    shimmerHighlight = CinemaElevated,
)

val LightStudioPalette = StudioPalette(
    isDark = false,
    background = DaylightPaper,
    surface = DaylightSurface,
    surfaceAlt = DaylightSurfaceAlt,
    elevated = DaylightElevated,
    hairline = DaylightHairline,
    inkButton = LightTextPrimary,
    onInkButton = Color.White,
    primaryAccent = TallyVermilionLight,
    onPrimaryAccent = Color.White,
    secondaryAccent = TallyVermilionLight,
    successAccent = SyncGreenLight,
    warningAccent = AmberNoticeLight,
    errorAccent = ErrorCrimsonLight,
    textPrimary = LightTextPrimary,
    textSecondary = LightTextSecondary,
    textMuted = LightTextMuted,
    shimmerBase = DaylightSurfaceAlt,
    shimmerHighlight = DaylightSurface,
)
