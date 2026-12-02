package com.vythera.modex.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * The Modex mark's own palette, sampled from logo.png.
 *
 * The green is the app's single accent. Everything else in the scheme is a
 * neutral, so the accent only ever appears where something is genuinely
 * actionable or genuinely new — which is what makes a calm layout readable.
 */
object ModexBrand {
    val green = Color(0xFF4ADE6A)
    val greenBright = Color(0xFF7BF08C)
    val greenDeep = Color(0xFF16A34A)
    /** Muted for large fills, where the full-strength green is too loud. */
    val greenMuted = Color(0xFF3FA85C)
    val ink = Color(0xFF0B0D0C)
    val inkLift = Color(0xFF14171A)
    val paper = Color(0xFFF7F6F2)
}

/**
 * Per-kind accents.
 *
 * Magisk green, Zygisk violet, LSPosed amber, KernelSU cyan. Deliberately
 * desaturated from the source palette: in the editorial layout these appear as
 * small text labels rather than filled badges, and at label size the saturated
 * originals vibrated against the ground.
 */
object KindColors {
    val magisk = Color(0xFF56C878)
    val zygisk = Color(0xFF9B8BD8)
    val lsposed = Color(0xFFD9A63C)
    val kernelsu = Color(0xFF4FA3CC)
    val other = Color(0xFF8B9299)

    /**
     * The same five families, darkened for the light scheme.
     *
     * The values above are tuned to sit on near-black. As soon as the family
     * moved out of a filled badge and into the letterforms, that stopped being
     * safe on paper: amber at 11sp on a white ground measures under 2:1, which
     * is illegible rather than merely quiet. These are the same hues taken down
     * far enough to clear 4.5:1 against the light base.
     */
    val magiskOnLight = Color(0xFF2A7047)
    val zygiskOnLight = Color(0xFF574496)
    val lsposedOnLight = Color(0xFF7A5610)
    val kernelsuOnLight = Color(0xFF1C6183)
    val otherOnLight = Color(0xFF565C63)
}

/**
 * Colours the glass chrome is built from, per scheme.
 *
 * A pane of glass is four things stacked: the blurred backdrop, a tint over it,
 * a specular strip along the top inside edge, and a hairline rim. The tint has
 * to stay under ~0.5 alpha or the blur it sits on stops being visible and the
 * pane reads as a solid card — that ceiling is the whole reason these are
 * tokens rather than inline values.
 */
object GlassTokens {
    // Dark scheme.
    val darkFill = Color(0xFF14171A).copy(alpha = 0.42f)
    val darkFillStrong = Color(0xFF14171A).copy(alpha = 0.62f)
    val darkRim = Color(0xFFFFFFFF).copy(alpha = 0.10f)
    val darkSpecular = Color(0xFFFFFFFF).copy(alpha = 0.22f)

    // Light scheme.
    val lightFill = Color(0xFFFFFFFF).copy(alpha = 0.52f)
    val lightFillStrong = Color(0xFFFFFFFF).copy(alpha = 0.72f)
    val lightRim = Color(0xFFFFFFFF).copy(alpha = 0.55f)
    val lightSpecular = Color(0xFFFFFFFF).copy(alpha = 0.65f)
}

/**
 * The ambient ground the glass has something to refract.
 *
 * Glass over a flat fill is indistinguishable from a translucent rectangle —
 * there has to be structure underneath for a blur and a lens to bend. These are
 * the three washes [com.vythera.modex.ui.theme.AmbientBackground] paints, kept
 * very close in value to the base so the ground still reads as calm rather than
 * as a gradient wallpaper.
 */
object AmbientColors {
    /** Sampled from the darkest field of `wallpaper_dark`, so the scrim over it is a tint. */
    val darkBase = Color(0xFF0B0D0C)

    /** Sampled from the lightest field of `wallpaper_light`. */
    val lightBase = Color(0xFFF7F6F2)
}
