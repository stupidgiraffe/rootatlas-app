package com.vythera.modex.ui.theme

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import com.vythera.modex.R
import kotlin.random.Random

/**
 * The wallpaper, and the reason the glass has anything to say.
 *
 * A blur has nothing to blur and a lens has nothing to bend over a flat fill, so
 * the chrome would render as a plain translucent rectangle however the effect is
 * tuned. The blobs in these two images are what the panes are actually
 * distorting — soft-edged, high-contrast against each other, and large enough
 * that a 26dp pane always has part of one behind it.
 *
 * One image per scheme, cropped to fill. They are JPEG rather than PNG: no
 * transparency is needed and the content is smooth gradient, which PNG stores
 * appallingly — the pair came to 2.9MB as PNG and 259KB at JPEG q92, with no
 * difference you can see through a scrim and a blur.
 */
@Composable
fun AmbientBackground(modifier: Modifier = Modifier) {
    val dark = LocalIsDark.current
    val still = LocalReduceMotion.current

    val base = if (dark) AmbientColors.darkBase else AmbientColors.lightBase
    val wallpaper = painterResource(
        if (dark) R.drawable.wallpaper_dark else R.drawable.wallpaper_light,
    )

    // Eight-bit gradients this wide band visibly, and JPEG adds its own blocking
    // in the smooth areas. A single tile of static noise, repeated across the
    // screen, dithers both away. Generated once and cached: it is 128x128, and
    // regenerating it per frame would be the most expensive thing in the app.
    val grain = remember { grainBrush() }

    // A slow parallax breath, not a slideshow. The image is oversized by 6% so
    // there is somewhere to drift to without exposing an edge.
    val drift by if (still) {
        remember { mutableFloatStateOf(0.5f) }
    } else {
        rememberInfiniteTransition(label = "ambient").animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(140_000, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "ambientDrift",
        )
    }

    Box(modifier.fillMaxSize()) {
        Image(
            painter = wallpaper,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = 1.06f
                    scaleY = 1.06f
                    translationY = (drift - 0.5f) * size.height * 0.04f
                    translationX = (drift - 0.5f) * size.width * 0.02f
                },
        )

        Canvas(Modifier.fillMaxSize()) {
            // The legibility scrim, and it is not optional.
            //
            // At full strength the light side of the teal blob sits at roughly
            // the same luminance as onSurfaceVariant, which puts secondary text
            // under 2:1 — unreadable. Pulling the whole image most of the way
            // back to the scheme's base keeps the structure the glass needs
            // while restoring the contrast the text needs.
            drawRect(base.copy(alpha = if (dark) 0.66f else 0.62f))

            // Vignette: seats the image, and darkens exactly the corners where
            // the mastheads and the floating chrome sit.
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(Color.Transparent, base.copy(alpha = if (dark) 0.7f else 0.5f)),
                    center = Offset(size.width / 2f, size.height * 0.45f),
                    radius = maxOf(size.width, size.height) * 0.75f,
                ),
            )

            drawRect(brush = grain, alpha = if (dark) 0.05f else 0.035f)
        }
    }
}

/**
 * A tile of static monochrome noise, repeated forever.
 *
 * Deterministically seeded: a grain pattern that reshuffled on every
 * recomposition would shimmer, which is the one thing film grain must not do.
 */
private fun grainBrush(): ShaderBrush {
    val size = 128
    val random = Random(0x4ADE6A)
    val pixels = IntArray(size * size) {
        val v = random.nextInt(256)
        // Opaque grey; the alpha this is composited at is the caller's business.
        (0xFF shl 24) or (v shl 16) or (v shl 8) or v
    }
    val bitmap = android.graphics.Bitmap.createBitmap(
        pixels,
        size,
        size,
        android.graphics.Bitmap.Config.ARGB_8888,
    )
    return ShaderBrush(
        ImageShader(
            bitmap.asImageBitmap(),
            TileMode.Repeated,
            TileMode.Repeated,
        ),
    )
}
