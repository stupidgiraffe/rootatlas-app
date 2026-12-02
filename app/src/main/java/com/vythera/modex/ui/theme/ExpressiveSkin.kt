package com.vythera.modex.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/*
 * The Material 3 Expressive skin, kept whole.
 *
 * This is the design the Liquid Glass skin replaced, preserved rather than
 * reimplemented so the toggle switches between two real design languages rather
 * than between one language and a memory of another. Every value here is the
 * original: the pill-leaning shape scale, the heavy tight type, the green
 * fallback schemes for devices without Material You.
 */

private val Sans = FontFamily.SansSerif

private val trim = LineHeightStyle(
    alignment = LineHeightStyle.Alignment.Center,
    trim = LineHeightStyle.Trim.None,
)

private fun style(size: Int, line: Int, weight: FontWeight, tracking: Double = 0.0) = TextStyle(
    fontFamily = Sans,
    fontSize = size.sp,
    lineHeight = line.sp,
    fontWeight = weight,
    letterSpacing = tracking.sp,
    lineHeightStyle = trim,
)

/**
 * Expressive type: displays are tighter and heavier than stock M3 so a module
 * count or a version number reads as a headline rather than a caption.
 */
val ExpressiveTypography = Typography(
    displayLarge = style(58, 62, FontWeight.W800, -1.5),
    displayMedium = style(45, 51, FontWeight.W800, -1.0),
    displaySmall = style(35, 41, FontWeight.W700, -0.6),
    headlineLarge = style(31, 37, FontWeight.W800, -0.5),
    headlineMedium = style(25, 31, FontWeight.W700, -0.3),
    headlineSmall = style(21, 27, FontWeight.W700, -0.2),
    titleLarge = style(20, 26, FontWeight.W700, -0.1),
    titleMedium = style(16, 22, FontWeight.W700, 0.1),
    titleSmall = style(14, 20, FontWeight.W600, 0.1),
    bodyLarge = style(16, 24, FontWeight.W400, 0.15),
    bodyMedium = style(14, 20, FontWeight.W400, 0.2),
    bodySmall = style(12, 17, FontWeight.W400, 0.25),
    labelLarge = style(14, 18, FontWeight.W700, 0.3),
    labelMedium = style(12, 16, FontWeight.W700, 0.5),
    labelSmall = style(11, 14, FontWeight.W700, 0.6),
)

/** Expressive shape scale — generous, pill-leaning corners throughout. */
val ExpressiveShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(16.dp),
    medium = RoundedCornerShape(22.dp),
    large = RoundedCornerShape(30.dp),
    extraLarge = RoundedCornerShape(40.dp),
)

/** The card corner the expressive catalogue is built on. */
val ExpressiveCardShape = RoundedCornerShape(26.dp)

/**
 * Fallback schemes for devices without Material You, built around the mark's
 * green rather than a neutral, because a wallpaper-less device should still look
 * like the app on the icon.
 */
val ExpressiveDark = darkColorScheme(
    primary = Color(0xFF7BE894),
    onPrimary = Color(0xFF00391A),
    primaryContainer = Color(0xFF1B5130),
    onPrimaryContainer = Color(0xFF9BFFB0),
    secondary = Color(0xFFB6CCB9),
    onSecondary = Color(0xFF223527),
    secondaryContainer = Color(0xFF384B3C),
    onSecondaryContainer = Color(0xFFD2E8D5),
    tertiary = Color(0xFFA5CDDC),
    onTertiary = Color(0xFF063542),
    tertiaryContainer = Color(0xFF244C59),
    onTertiaryContainer = Color(0xFFC1E9F9),
    background = Color(0xFF0E1210),
    onBackground = Color(0xFFDFE4DE),
    surface = Color(0xFF0E1210),
    onSurface = Color(0xFFDFE4DE),
    surfaceVariant = Color(0xFF3F4A42),
    onSurfaceVariant = Color(0xFFBFCABF),
    surfaceContainerLowest = Color(0xFF090C0A),
    surfaceContainerLow = Color(0xFF161B18),
    surfaceContainer = Color(0xFF1A201C),
    surfaceContainerHigh = Color(0xFF242A26),
    surfaceContainerHighest = Color(0xFF2F3531),
    outline = Color(0xFF89948B),
    outlineVariant = Color(0xFF3F4A42),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    inverseSurface = Color(0xFFDFE4DE),
    inverseOnSurface = Color(0xFF2C322E),
    inversePrimary = Color(0xFF1F6B41),
    scrim = Color(0xFF000000),
)

val ExpressiveLight = lightColorScheme(
    primary = Color(0xFF1F6B41),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFA6F4BC),
    onPrimaryContainer = Color(0xFF00210E),
    secondary = Color(0xFF506353),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD2E8D5),
    onSecondaryContainer = Color(0xFF0E1F13),
    tertiary = Color(0xFF3B6472),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFBFE9F9),
    onTertiaryContainer = Color(0xFF001F28),
    background = Color(0xFFF6FBF4),
    onBackground = Color(0xFF181D19),
    surface = Color(0xFFF6FBF4),
    onSurface = Color(0xFF181D19),
    surfaceVariant = Color(0xFFDCE5DB),
    onSurfaceVariant = Color(0xFF414942),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF0F5EE),
    surfaceContainer = Color(0xFFEAEFE8),
    surfaceContainerHigh = Color(0xFFE5EAE3),
    surfaceContainerHighest = Color(0xFFDFE4DD),
    outline = Color(0xFF717971),
    outlineVariant = Color(0xFFC0C9BF),
    error = Color(0xFFBA1A1A),
    onError = Color.White,
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
    inverseSurface = Color(0xFF2C322E),
    inverseOnSurface = Color(0xFFEDF2EA),
    inversePrimary = Color(0xFF7BE894),
    scrim = Color(0xFF000000),
)
