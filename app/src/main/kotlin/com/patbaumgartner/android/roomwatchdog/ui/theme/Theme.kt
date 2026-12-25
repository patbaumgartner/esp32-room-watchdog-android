package com.patbaumgartner.android.roomwatchdog.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.sp

/** Semantic colours that Material's scheme has no slot for. */
data class WatchdogAccents(
    val presence: Color,
    val warning: Color,
    val recording: Color,
    val textMuted: Color,
    val brand: Color,
)

val LocalWatchdogAccents = staticCompositionLocalOf {
    WatchdogAccents(Coral, Amber, RecordRed, InkMuted, BrandCyanDeep)
}

private val LightScheme = lightColorScheme(
    primary = BrandCyan,
    onPrimary = OnBrandCyan,
    primaryContainer = BrandCyanLight,
    onPrimaryContainer = OnBrandCyan,
    secondary = BrandCyanDeep,
    onSecondary = OnBrandCyan,
    secondaryContainer = CyanContainer,
    onSecondaryContainer = OnBrandCyan,
    tertiaryContainer = CyanContainer,
    onTertiaryContainer = OnBrandCyan,
    outline = OutlineMuted,
    outlineVariant = OutlineFaint,
    background = Porcelain,
    onBackground = Ink,
    surface = Porcelain,
    onSurface = Ink,
    surfaceContainerHighest = SurfaceHighest,
    surfaceVariant = PorcelainRaised,
    onSurfaceVariant = InkMuted,
    error = CoralDeep,
)

private val DarkScheme = darkColorScheme(
    primary = BrandCyan,
    onPrimary = OnBrandCyan,
    primaryContainer = BrandCyanDeep,
    onPrimaryContainer = PorcelainRaised,
    secondary = BrandCyanLight,
    onSecondary = OnBrandCyan,
    secondaryContainer = CyanContainerDark,
    onSecondaryContainer = BrandCyanLight,
    tertiaryContainer = CyanContainerDark,
    onTertiaryContainer = BrandCyanLight,
    outline = OutlineMutedDark,
    outlineVariant = OutlineFaintDark,
    background = Graphite,
    onBackground = Bone,
    surface = Graphite,
    onSurface = Bone,
    surfaceContainerHighest = OutlineFaintDark, // 0xFF3B4B51 == OutlineFaintDark
    surfaceVariant = GraphiteRaised,
    onSurfaceVariant = BoneMuted,
    error = CoralLight,
)

private val Trim = LineHeightStyle(
    alignment = LineHeightStyle.Alignment.Center,
    trim = LineHeightStyle.Trim.None,
)

/**
 * The complete Manrope type scale.
 *
 * Every slot Material 3 exposes is defined on purpose: an omitted slot falls
 * back to the platform font (Roboto), which makes names, metadata and body
 * text disagree with each other. Keep this list complete when adding a screen.
 */
private fun typography(family: FontFamily) = Typography(
    displayLarge = TextStyle(
        fontFamily = family,
        fontWeight = FontWeight.Light,
        fontSize = 44.sp,
        lineHeight = 50.sp,
        letterSpacing = (-0.8).sp,
        lineHeightStyle = Trim,
    ),
    displayMedium = TextStyle(
        fontFamily = family,
        fontWeight = FontWeight.Light,
        fontSize = 40.sp,
        lineHeight = 46.sp,
        letterSpacing = (-0.6).sp,
        lineHeightStyle = Trim,
    ),
    displaySmall = TextStyle(
        fontFamily = family,
        fontWeight = FontWeight.Light,
        fontSize = 36.sp,
        lineHeight = 42.sp,
        letterSpacing = (-0.4).sp,
        lineHeightStyle = Trim,
    ),
    headlineLarge = TextStyle(
        fontFamily = family,
        fontWeight = FontWeight.Medium,
        fontSize = 26.sp,
        lineHeight = 32.sp,
        letterSpacing = (-0.3).sp,
    ),
    headlineMedium = TextStyle(
        fontFamily = family,
        fontWeight = FontWeight.Medium,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.2).sp,
    ),
    headlineSmall = TextStyle(
        fontFamily = family,
        fontWeight = FontWeight.Medium,
        fontSize = 20.sp,
        lineHeight = 26.sp,
        letterSpacing = (-0.2).sp,
    ),
    titleLarge = TextStyle(
        fontFamily = family,
        fontWeight = FontWeight.Medium,
        fontSize = 20.sp,
        lineHeight = 28.sp,
    ),
    titleMedium = TextStyle(
        fontFamily = family,
        fontWeight = FontWeight.Medium,
        fontSize = 16.sp,
        lineHeight = 22.sp,
    ),
    titleSmall = TextStyle(
        fontFamily = family,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = family,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 24.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = family,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = family,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 18.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = family,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.6.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = family,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.5.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = family,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.4.sp,
    ),
)

/** Exposed for tests so an incomplete scale cannot regress silently. */
internal val WatchdogTypography: Typography = typography(WatchdogFontFamily)

@Composable
fun RoomWatchdogTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val accents = if (darkTheme) {
        WatchdogAccents(BrandCyanLight, AmberLight, RecordRedLight, BoneMuted, BrandCyanLight)
    } else {
        WatchdogAccents(BrandCyanDeep, Amber, RecordRed, InkMuted, BrandCyanDeep)
    }
    CompositionLocalProvider(LocalWatchdogAccents provides accents) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkScheme else LightScheme,
            typography = WatchdogTypography,
            content = content,
        )
    }
}

object WatchdogTheme {
    val accents: WatchdogAccents
        @Composable @ReadOnlyComposable get() = LocalWatchdogAccents.current
}
