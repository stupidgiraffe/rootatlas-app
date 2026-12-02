@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.vythera.modex.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vythera.modex.data.model.ModuleKind
import com.vythera.modex.ui.theme.KindColors
import com.vythera.modex.ui.theme.LocalIsDark
import com.vythera.modex.ui.theme.glassSkin
import kotlin.math.cos
import kotlin.math.sin

/**
 * Every module gets a tile, and none of them are downloaded.
 *
 * Module repos ship icons inconsistently at best — most entries have none, and
 * the ones that do point at arbitrary hosts at arbitrary sizes. Rather than a
 * list pocked with grey placeholders, each tile is generated: the corner motif
 * and the tint fall out of a hash of the module id, so a given module looks the
 * same on every launch and no two neighbours look alike. The catalogue renders
 * instantly and offline, with no image loader in the dependency list at all.
 *
 * The tile is drawn twice over, once per skin. Expressive fills a Material
 * polygon with a gradient off the family accent and sets the monogram in white:
 * loud, and meant to be the thing you scan for. Glass, which has no card behind
 * the row, would have forty of those as the loudest column on the screen, so it
 * uses a wash of the same accent at a tenth of the strength, a hairline and the
 * monogram in the accent — enough to identify a row, not enough to compete with
 * the name beside it.
 */
@Composable
fun ModuleArt(
    moduleId: String,
    kind: ModuleKind,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    label: String? = null,
) {
    val seed = remember(moduleId) { stableHash(moduleId) }
    val accent = kind.accent()

    if (!glassSkin) {
        ExpressiveModuleArt(seed, accent, modifier, size, label ?: monogram(moduleId))
        return
    }

    val shape = RoundedCornerShape(size / 4)

    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(accent.copy(alpha = 0.12f))
            .border(1.dp, accent.copy(alpha = 0.20f), shape),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            // One faint motif per tile, picked by hash. Kept under 10% alpha:
            // its whole job is to stop a column of tiles looking rubber-stamped,
            // not to be looked at.
            val ink = accent.copy(alpha = 0.16f)
            val radius = this.size.minDimension / 2f
            val centre = Offset(this.size.width / 2f, this.size.height / 2f)

            when ((seed shr 7) % 3) {
                0 -> drawCircle(
                    color = ink,
                    radius = radius * 0.88f,
                    center = centre,
                    style = Stroke(width = radius * 0.05f),
                )

                1 -> {
                    val spokes = 3
                    val phase = (seed % 30).toFloat()
                    repeat(spokes) { i ->
                        val a = (i.toFloat() / spokes) * 2f * Math.PI.toFloat() + phase
                        drawLine(
                            color = ink,
                            start = centre + Offset(cos(a) * radius * 0.5f, sin(a) * radius * 0.5f),
                            end = centre + Offset(cos(a) * radius * 0.95f, sin(a) * radius * 0.95f),
                            strokeWidth = radius * 0.06f,
                            cap = StrokeCap.Round,
                        )
                    }
                }

                else -> drawLine(
                    color = ink,
                    start = Offset(0f, this.size.height * 0.82f),
                    end = Offset(this.size.width, this.size.height * 0.18f),
                    strokeWidth = radius * 0.10f,
                )
            }
        }

        Text(
            text = label ?: monogram(moduleId),
            color = accent,
            fontWeight = FontWeight.W600,
            // Scales with the tile, so one component serves a 32dp list glyph
            // and a 72dp detail header.
            fontSize = (size.value * 0.34f).sp,
            style = MaterialTheme.typography.labelLarge,
        )
    }
}

/**
 * The family's colour for the current scheme.
 *
 * Composable because it has to be: the family accents now carry text rather than
 * sitting behind it, and one fixed value per family cannot be legible on both a
 * near-black and a paper ground.
 */
@Composable
fun ModuleKind.accent(): Color = if (LocalIsDark.current) {
    when (this) {
        ModuleKind.MAGISK -> KindColors.magisk
        ModuleKind.ZYGISK -> KindColors.zygisk
        ModuleKind.LSPOSED -> KindColors.lsposed
        ModuleKind.KERNELSU -> KindColors.kernelsu
        ModuleKind.OTHER -> KindColors.other
    }
} else {
    when (this) {
        ModuleKind.MAGISK -> KindColors.magiskOnLight
        ModuleKind.ZYGISK -> KindColors.zygiskOnLight
        ModuleKind.LSPOSED -> KindColors.lsposedOnLight
        ModuleKind.KERNELSU -> KindColors.kernelsuOnLight
        ModuleKind.OTHER -> KindColors.otherOnLight
    }
}

/**
 * One or two letters that actually identify the module.
 *
 * Ids come as `AdGuardDNS4Magisk`, `com.example.thing` and `owner/repo`, so the
 * last meaningful segment is taken first, then its internal capitals — which
 * turns `AdGuardDNS4Magisk` into "AG" rather than "AD".
 */
private fun monogram(id: String): String {
    val tail = id.substringAfterLast('/').substringAfterLast('.')
    val capitals = tail.filter { it.isUpperCase() }
    return when {
        capitals.length >= 2 -> capitals.take(2)
        tail.length >= 2 -> tail.take(2).replaceFirstChar { it.uppercase() }
        tail.isNotEmpty() -> tail.uppercase()
        else -> "?"
    }
}

/**
 * String.hashCode is not contractually stable across JVMs, and tile art that
 * reshuffles between devices would look like a bug. This one is fixed forever.
 */
private fun stableHash(value: String): Int {
    var h = 2166136261u
    value.forEach { ch ->
        h = h xor ch.code.toUInt()
        h *= 16777619u
    }
    // Mask rather than abs: abs(Int.MIN_VALUE) is still negative, and a
    // negative seed makes every `% n` below pick a nonexistent branch.
    return h.toInt() and 0x7FFFFFFF
}

/**
 * The Expressive tile: a Material polygon filled with a gradient off the family
 * accent, with a motif and a white monogram.
 *
 * Five shapes picked by hash, and the gradient tilted around the accent so tiles
 * of the same family still differ without any of them drifting off-brand. Loud
 * by design — under that skin the tile is meant to be the thing you scan for.
 */
@Composable
private fun ExpressiveModuleArt(
    seed: Int,
    accent: Color,
    modifier: Modifier,
    size: Dp,
    label: String,
) {
    val shape: Shape = when (seed % 5) {
        0 -> MaterialShapes.Cookie9Sided.toShape()
        1 -> MaterialShapes.Clover4Leaf.toShape()
        2 -> MaterialShapes.Sunny.toShape()
        3 -> MaterialShapes.Gem.toShape()
        else -> MaterialShapes.Cookie4Sided.toShape()
    }

    val tilt = ((seed shr 3) % 40).toFloat() / 100f
    val top = lerp(accent, Color.White, 0.12f + tilt * 0.3f)
    val bottom = lerp(accent, Color.Black, 0.28f + tilt * 0.35f)

    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(Brush.linearGradient(listOf(top, bottom))),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val motif = (seed shr 7) % 3
            val ink = Color.White.copy(alpha = 0.16f)
            val radius = this.size.minDimension / 2f
            val centre = Offset(this.size.width / 2f, this.size.height / 2f)

            when (motif) {
                0 -> repeat(3) { ring ->
                    drawCircle(
                        color = ink,
                        radius = radius * (0.42f + ring * 0.22f),
                        center = centre,
                        style = Stroke(width = radius * 0.06f),
                    )
                }

                1 -> {
                    val spokes = 6
                    val phase = (seed % 30).toFloat()
                    repeat(spokes) { i ->
                        val a = (i.toFloat() / spokes) * 2f * Math.PI.toFloat() + phase
                        drawLine(
                            color = ink,
                            start = centre + Offset(cos(a) * radius * 0.3f, sin(a) * radius * 0.3f),
                            end = centre + Offset(cos(a) * radius * 0.88f, sin(a) * radius * 0.88f),
                            strokeWidth = radius * 0.08f,
                            cap = StrokeCap.Round,
                        )
                    }
                }

                else -> drawLine(
                    color = ink,
                    start = Offset(0f, this.size.height * 0.72f),
                    end = Offset(this.size.width, this.size.height * 0.12f),
                    strokeWidth = radius * 0.34f,
                )
            }
        }

        Text(
            text = label,
            color = Color.White,
            fontWeight = FontWeight.W800,
            fontSize = (size.value * 0.36f).sp,
        )
    }
}
