@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class,
)

package com.vythera.modex.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.vythera.modex.data.model.Skin
import com.vythera.modex.data.model.ThemeMode

/** Screens and glass panes read this to pick washes that suit the scheme. */
val LocalIsDark = staticCompositionLocalOf { true }

/** True when the user has asked for calmer motion; the ambient drift stops too. */
val LocalReduceMotion = staticCompositionLocalOf { false }

/**
 * The design language currently in force.
 *
 * Components read this where the two skins genuinely disagree about what a thing
 * *is* — a card or a ruled row, a badge or a word, a wavy track or a hairline.
 * Anything the colour scheme, typography or shape scale can express is handled
 * by the tokens instead and needs no branch.
 */
val LocalSkin = staticCompositionLocalOf { Skin.GLASS }

/** Shorthand for the common branch. */
val glassSkin: Boolean
    @Composable get() = LocalSkin.current.isGlass

/**
 * The Liquid Glass palette: one set of colours, both schemes, no Material You.
 *
 * Neutrals carry almost everything; the green appears only where something is
 * actionable or new. The Expressive skin has its own schemes and its own
 * relationship with dynamic colour, in ExpressiveSkin.kt.
 */
private val DarkScheme = darkColorScheme(
    primary = ModexBrand.green,
    onPrimary = Color(0xFF06120A),
    primaryContainer = Color(0xFF16301F),
    onPrimaryContainer = ModexBrand.greenBright,
    secondary = Color(0xFFA9B4AC),
    onSecondary = Color(0xFF161A17),
    secondaryContainer = Color(0xFF232825),
    onSecondaryContainer = Color(0xFFDCE2DC),
    tertiary = Color(0xFF9BBDCC),
    onTertiary = Color(0xFF08181F),
    tertiaryContainer = Color(0xFF1B2C33),
    onTertiaryContainer = Color(0xFFC6E3EF),
    background = AmbientColors.darkBase,
    onBackground = Color(0xFFE9ECE7),
    surface = AmbientColors.darkBase,
    onSurface = Color(0xFFE9ECE7),
    surfaceVariant = Color(0xFF272C29),
    onSurfaceVariant = Color(0xFF9AA39C),
    surfaceContainerLowest = Color(0xFF070908),
    surfaceContainerLow = Color(0xFF101312),
    surfaceContainer = Color(0xFF14171A),
    surfaceContainerHigh = Color(0xFF1B1F1D),
    surfaceContainerHighest = Color(0xFF232724),
    outline = Color(0xFF6E756F),
    outlineVariant = Color(0xFF2A2F2C),
    error = Color(0xFFE49A93),
    onError = Color(0xFF3A0906),
    errorContainer = Color(0xFF4E1512),
    onErrorContainer = Color(0xFFF7D9D5),
    inverseSurface = Color(0xFFE9ECE7),
    inverseOnSurface = Color(0xFF1B1F1D),
    inversePrimary = ModexBrand.greenDeep,
    scrim = Color(0xFF000000),
)

private val LightScheme = lightColorScheme(
    primary = ModexBrand.greenDeep,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFCDEFD6),
    onPrimaryContainer = Color(0xFF06240F),
    secondary = Color(0xFF54605A),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE2E8E2),
    onSecondaryContainer = Color(0xFF141A16),
    tertiary = Color(0xFF3A6070),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFD3E7F0),
    onTertiaryContainer = Color(0xFF06202B),
    background = AmbientColors.lightBase,
    onBackground = Color(0xFF14171A),
    surface = AmbientColors.lightBase,
    onSurface = Color(0xFF14171A),
    surfaceVariant = Color(0xFFE4E3DD),
    onSurfaceVariant = Color(0xFF5C625E),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFFBFAF7),
    surfaceContainer = Color(0xFFF2F1EC),
    surfaceContainerHigh = Color(0xFFECEBE5),
    surfaceContainerHighest = Color(0xFFE5E4DE),
    outline = Color(0xFF7C827E),
    outlineVariant = Color(0xFFD8D7D0),
    error = Color(0xFF9F3A32),
    onError = Color.White,
    errorContainer = Color(0xFFF9DEDA),
    onErrorContainer = Color(0xFF330906),
    inverseSurface = Color(0xFF1B1F1D),
    inverseOnSurface = Color(0xFFF2F1EC),
    inversePrimary = ModexBrand.green,
    scrim = Color(0xFF000000),
)

@Composable
fun ModexTheme(
    skin: Skin = Skin.GLASS,
    mode: ThemeMode = ThemeMode.SYSTEM,
    dynamicColor: Boolean = true,
    reduceMotion: Boolean = false,
    content: @Composable () -> Unit,
) {
    val dark = when (mode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val context = LocalContext.current

    // Material You belongs to the Expressive skin and only to it. Glass fixes
    // its palette on purpose: a wallpaper-derived scheme can put an almost white
    // surface behind an almost white pane, at which point the blur, the specular
    // edge and the rim all vanish and the navigation bar looks broken.
    val scheme = when {
        skin.isGlass -> if (dark) DarkScheme else LightScheme
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        dark -> ExpressiveDark
        else -> ExpressiveLight
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !dark
                isAppearanceLightNavigationBars = !dark
            }
        }
    }

    CompositionLocalProvider(
        LocalIsDark provides dark,
        LocalReduceMotion provides reduceMotion,
        LocalSkin provides skin,
    ) {
        // Motion is part of the skin, not a separate preference. Expressive puts
        // every component on an overshooting spring, which is the whole point of
        // it; Glass uses standard easing, because a calm layout whose panels
        // bounce reads as unresolved rather than lively. Reduced motion pins
        // both to standard. MaterialExpressiveTheme is the entry point either
        // way — the Material 3 1.5 component set requires it.
        MaterialExpressiveTheme(
            colorScheme = scheme,
            motionScheme = if (skin.isGlass || reduceMotion) {
                MotionScheme.standard()
            } else {
                MotionScheme.expressive()
            },
            shapes = if (skin.isGlass) ModexShapes else ExpressiveShapes,
            typography = if (skin.isGlass) ModexTypography else ExpressiveTypography,
            content = content,
        )
    }
}

/** Shorthand so screens can read the scheme without importing MaterialTheme. */
val colors
    @Composable get() = MaterialTheme.colorScheme
