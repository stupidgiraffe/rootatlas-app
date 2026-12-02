package com.vythera.modex.ui.theme

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy

/**
 * The layer every pane of glass samples.
 *
 * Captured once by the shell, above the ambient background and the scrolling
 * content but below the chrome, and provided down — a pane cannot capture the
 * thing it is drawn on top of, so this has to come from an ancestor rather than
 * being remembered locally.
 *
 * Null means no glass: either the device is below API 31, where the underlying
 * RenderEffect does not exist, or the user has turned the effect off. Every
 * helper here degrades to a plain tinted fill in that case, so callers never
 * need to branch.
 */
val LocalGlassBackdrop = compositionLocalOf<LayerBackdrop?> { null }

/** Blur radius in dp. Tunable in Settings; 0 disables the blur but keeps the tint. */
val LocalGlassBlur = compositionLocalOf { 24f }

/** Lens strength. 0 is a flat blur, 1 bends the backdrop at the pane's edges. */
val LocalGlassRefraction = compositionLocalOf { 1f }

/** Drives the specular strip and the rim together. 0 leaves the pane edgeless. */
val LocalGlassEdge = compositionLocalOf { 1f }

/** True on API 31+, where RenderEffect — and therefore real glass — exists. */
val glassSupported: Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

/** Material You landed in the same release, so it is the same test. */
val dynamicColorSupported: Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

/**
 * Fills a surface with glass: the captured backdrop, blurred and refracted, under
 * a tint, a specular top edge and a hairline rim.
 *
 * Reserved for chrome that floats *over* content: the navigation bar, the search
 * field and the detail action bar. Content itself stays flat, and that
 * separation is the whole design — glass has to be scarce to read as glass,
 * and a screen where every row is a pane is just a screen with a blurry
 * background.
 *
 * The children are clipped to [shape] on every path, so this is a drop-in
 * replacement for `clip(shape).background(colour)` including for surfaces that
 * ripple.
 *
 * @param shape the pane's outline; also the shape the backdrop is sampled through.
 * @param strong raises the tint for chrome that has to stay legible over
 *   arbitrary scrolling content — the nav bar, where labels sit directly on the
 *   pane, rather than a search field the eye passes through.
 * @param vibrant lifts saturation in the sampled layer before blurring. Worth it
 *   for the nav bar, where the accent shows through; too much for large panes,
 *   which start to look tinted rather than clear.
 */
@Composable
fun Modifier.glass(
    shape: Shape,
    strong: Boolean = false,
    vibrant: Boolean = false,
): Modifier {
    val dark = LocalIsDark.current
    val tint = when {
        dark && strong -> GlassTokens.darkFillStrong
        dark -> GlassTokens.darkFill
        strong -> GlassTokens.lightFillStrong
        else -> GlassTokens.lightFill
    }
    val rimColor = if (dark) GlassTokens.darkRim else GlassTokens.lightRim
    val specularColor = if (dark) GlassTokens.darkSpecular else GlassTokens.lightSpecular

    val edge = LocalGlassEdge.current.coerceIn(0f, 2f)
    val backdrop = LocalGlassBackdrop.current
    val density = LocalDensity.current

    // No backdrop: fall back to an opaque-enough fill. The tints above are tuned
    // to sit over a blur, and at 0.42 alpha over raw content the chrome would be
    // unreadable, so the fallback composites them onto the scheme's own ground
    // rather than reusing them directly.
    if (backdrop == null) {
        val solid = if (dark) ModexBrand.inkLift else Color.White
        return this
            .clip(shape)
            .background(solid.copy(alpha = if (strong) 0.97f else 0.92f))
            .border(1.dp, rimColor.copy(alpha = rimColor.alpha * edge * 0.6f), shape)
    }

    val blurDp = LocalGlassBlur.current.coerceIn(0f, 60f)
    val refraction = LocalGlassRefraction.current.coerceIn(0f, 2f)

    // The specular strip along the top inside edge is what reads as a lit pane
    // rather than a blurred hole, and it is the only thing the edge control
    // drives besides the rim.
    val specBrush = remember(specularColor, edge, density) {
        with(density) {
            Brush.verticalGradient(
                listOf(
                    specularColor.copy(alpha = (specularColor.alpha * edge).coerceIn(0f, 0.8f)),
                    Color.Transparent,
                ),
                0f,
                3.dp.toPx(),
            )
        }
    }

    return this
        .drawBackdrop(
            backdrop = backdrop,
            shape = { shape },
            highlight = null,
            shadow = null,
            effects = {
                if (vibrant) vibrancy()
                if (blurDp > 0f) blur(with(density) { blurDp.dp.toPx() })
                if (refraction > 0f) {
                    lens(
                        with(density) { 10.dp.toPx() } * refraction,
                        with(density) { 22.dp.toPx() } * refraction,
                        chromaticAberration = dark,
                    )
                }
            },
            onDrawSurface = {
                drawRect(tint)
                if (edge > 0f) {
                    drawRect(brush = specBrush, size = Size(size.width, 3.dp.toPx()))
                }
            },
        )
        .border(1.dp, rimColor.copy(alpha = (rimColor.alpha * edge).coerceIn(0f, 1f)), shape)
        .clip(shape)
}
