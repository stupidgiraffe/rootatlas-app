package com.vythera.modex.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.sp

private val Sans = FontFamily.SansSerif

private val trim = LineHeightStyle(
    alignment = LineHeightStyle.Alignment.Center,
    trim = LineHeightStyle.Trim.None,
)

private fun style(
    size: Int,
    line: Int,
    weight: FontWeight,
    tracking: Double = 0.0,
    family: FontFamily = Sans,
) = TextStyle(
    fontFamily = family,
    fontSize = size.sp,
    lineHeight = line.sp,
    fontWeight = weight,
    letterSpacing = tracking.sp,
    lineHeightStyle = trim,
)

/**
 * An editorial scale: large and light, rather than large and heavy.
 *
 * The previous scale ran displays at W800 with -1.5sp tracking, which made every
 * heading shout and forced the body copy to shout back to stay legible. Here the
 * displays are *bigger* and much lighter — size carries the hierarchy, weight
 * does not have to. Body text gets a generous 1.55 line height because these
 * screens are now mostly prose and lists rather than tiles.
 *
 * Labels are the exception and run heavy with wide positive tracking: at 11-12sp
 * a light weight disappears, and the wide tracking gives section headings and
 * meta rows the small-caps feel that carries the editorial look.
 */
val ModexTypography = Typography(
    displayLarge = style(64, 68, FontWeight.W300, -2.0),
    displayMedium = style(52, 58, FontWeight.W300, -1.4),
    displaySmall = style(40, 48, FontWeight.W300, -1.0),
    headlineLarge = style(33, 42, FontWeight.W300, -0.6),
    headlineMedium = style(27, 36, FontWeight.W400, -0.4),
    headlineSmall = style(23, 31, FontWeight.W400, -0.2),
    titleLarge = style(20, 28, FontWeight.W500, -0.1),
    titleMedium = style(17, 24, FontWeight.W500, 0.0),
    titleSmall = style(15, 22, FontWeight.W500, 0.05),
    bodyLarge = style(16, 25, FontWeight.W400, 0.1),
    bodyMedium = style(14, 22, FontWeight.W400, 0.15),
    bodySmall = style(13, 20, FontWeight.W400, 0.2),
    labelLarge = style(14, 18, FontWeight.W600, 0.3),
    labelMedium = style(12, 16, FontWeight.W600, 0.6),
    labelSmall = style(11, 14, FontWeight.W600, 0.8),
)

/** Version strings line up in a list only if their digits are the same width. */
val VersionStyle = TextStyle(
    fontFamily = FontFamily.Monospace,
    fontSize = 12.sp,
    lineHeight = 16.sp,
    fontWeight = FontWeight.W500,
    letterSpacing = 0.2.sp,
)

/**
 * Section headings and meta rows: wide-tracked, upper-cased at the call site.
 *
 * Kept as its own style rather than a labelSmall override because the tracking
 * has to grow with the capitals — at 1.6sp it reads as deliberate spacing, at
 * labelSmall's 0.8 it just looks like a rendering fault.
 */
val EyebrowStyle = TextStyle(
    fontFamily = Sans,
    fontSize = 11.sp,
    lineHeight = 16.sp,
    fontWeight = FontWeight.W600,
    letterSpacing = 1.6.sp,
)
