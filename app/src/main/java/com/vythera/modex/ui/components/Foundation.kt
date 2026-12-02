@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class,
)

package com.vythera.modex.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.vythera.modex.data.model.ModuleKind
import com.vythera.modex.ui.theme.EyebrowStyle
import com.vythera.modex.ui.theme.PillShape
import com.vythera.modex.ui.theme.glassSkin

/** The horizontal margin every screen's content aligns to. */
val ScreenMargin = 24.dp

/**
 * The rule that does the work cards used to.
 *
 * With no card chrome, a hairline is the only thing separating one row from the
 * next, so it has to be visible without becoming a line you read. Alpha rather
 * than a scheme colour because it sits over the ambient ground, which is not a
 * flat fill — a solid divider colour banded visibly against the washes.
 */
@Composable
fun Hairline(modifier: Modifier = Modifier, strength: Float = 1f) {
    HorizontalDivider(
        modifier = modifier,
        thickness = 1.dp,
        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.09f * strength),
    )
}

/**
 * Wide-tracked upper-case label, for section headings and meta rows.
 *
 * Upper-casing happens here so no caller has to remember it: an eyebrow in
 * sentence case next to one in capitals is the quickest way to make a set of
 * sections look accidental.
 */
@Composable
fun Eyebrow(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
    Text(
        text = text.uppercase(),
        modifier = modifier,
        style = EyebrowStyle,
        color = color,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

/**
 * A screen's opening: an eyebrow, a large light title, an optional standfirst.
 *
 * Every top-level screen starts with one, at the same size and the same margin,
 * because the mastheads are what make four unrelated screens read as one
 * publication. The title runs at W300 — at 40sp the size alone is plenty of
 * hierarchy, and reaching for a heavier weight here is what made the previous
 * design shout.
 */
@Composable
fun Masthead(
    title: String,
    modifier: Modifier = Modifier,
    eyebrow: String? = null,
    standfirst: String? = null,
    action: (@Composable () -> Unit)? = null,
) {
    Column(modifier.fillMaxWidth()) {
        if (eyebrow != null) {
            Eyebrow(eyebrow, color = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(10.dp))
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                title,
                style = MaterialTheme.typography.displaySmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            action?.invoke()
        }
        if (standfirst != null) {
            Spacer(Modifier.height(8.dp))
            Text(
                standfirst,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Section heading inside a screen, with an optional trailing action. */
@Composable
fun SectionHeading(
    title: String,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Eyebrow(title, modifier = Modifier.weight(1f))
        action?.invoke()
    }
}

/**
 * A module's family: a filled badge under Expressive, a coloured word under
 * Glass.
 *
 * The badge puts a saturated block on every row, and forty of them down a list
 * is the loudest thing in that skin — which is the point of it. Glass needs the
 * family just as identifiable but not as loud, so the colour moves into the
 * letterforms instead of sitting behind them.
 */
@Composable
fun KindLabel(kind: ModuleKind, modifier: Modifier = Modifier, compact: Boolean = false) {
    val accent = kind.accent()

    if (glassSkin) {
        Eyebrow(kind.label, modifier = modifier, color = accent)
        return
    }

    Surface(
        modifier = modifier,
        shape = PillShape,
        color = accent.copy(alpha = 0.16f),
    ) {
        Text(
            text = kind.label,
            modifier = Modifier.padding(
                horizontal = if (compact) 8.dp else 10.dp,
                vertical = if (compact) 2.dp else 4.dp,
            ),
            style = MaterialTheme.typography.labelSmall,
            color = accent,
            fontWeight = FontWeight.W800,
            maxLines = 1,
        )
    }
}

/** Reviewed-repo marker. Absence means uncurated, not untrustworthy. */
@Composable
fun VerifiedMark(modifier: Modifier = Modifier, size: Dp = 14.dp) {
    Icon(
        imageVector = Icons.Rounded.Verified,
        contentDescription = "From a curated repository",
        modifier = modifier.size(size),
        tint = MaterialTheme.colorScheme.primary,
    )
}

/**
 * A filter, as a word with a rule under it.
 *
 * Selection is carried by the underline and the text colour rather than by a
 * filled container. In a row of six filters the filled version produced six
 * competing blocks of colour; this way the selected one is the only thing on the
 * row with any weight.
 */
@Composable
fun QuietChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accent: Color = MaterialTheme.colorScheme.primary,
    count: Int? = null,
) {
    val content by animateColorAsState(
        targetValue = if (selected) accent else MaterialTheme.colorScheme.onSurfaceVariant,
        label = "chipContent",
    )
    val rule by animateColorAsState(
        targetValue = if (selected) accent else Color.Transparent,
        label = "chipRule",
    )

    if (!glassSkin) {
        Surface(
            modifier = modifier
                .clip(PillShape)
                .clickable(onClick = onClick),
            shape = PillShape,
            color = if (selected) {
                accent.copy(alpha = 0.20f)
            } else {
                MaterialTheme.colorScheme.surfaceContainerHigh
            },
            border = if (selected) BorderStroke(1.dp, accent.copy(alpha = 0.5f)) else null,
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    label,
                    style = MaterialTheme.typography.labelLarge,
                    color = content,
                    fontWeight = if (selected) FontWeight.W800 else FontWeight.W600,
                    maxLines = 1,
                )
                if (count != null) {
                    Text(
                        count.compact(),
                        style = MaterialTheme.typography.labelSmall,
                        color = content.copy(alpha = 0.7f),
                    )
                }
            }
        }
        return
    }

    Column(
        modifier = modifier.clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 9.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                label,
                style = MaterialTheme.typography.labelLarge,
                color = content,
                maxLines = 1,
            )
            if (count != null) {
                Text(
                    count.compact(),
                    style = MaterialTheme.typography.labelSmall,
                    color = content.copy(alpha = 0.55f),
                    maxLines = 1,
                )
            }
        }
        Box(
            Modifier
                .fillMaxWidth()
                .height(2.dp)
                .background(rule),
        )
    }
}

/** Full-width message for an empty list, with an optional call to action. */
@Composable
fun EmptyState(
    icon: ImageVector,
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = ScreenMargin, vertical = 56.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icon(
            icon,
            null,
            Modifier.size(26.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
        )
        Text(
            title,
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            body,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        action?.invoke()
    }
}

/**
 * Label-and-value row, ruled rather than boxed.
 *
 * The label column is fixed so a run of these forms a proper table, and the
 * value is left-aligned against it rather than pushed to the right edge —
 * ragged right-aligned values across a dozen rows read as a receipt.
 */
@Composable
fun InfoRow(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(vertical = 13.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Eyebrow(label, modifier = Modifier.width(118.dp))
            Spacer(Modifier.width(16.dp))
            Text(
                value,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
                overflow = TextOverflow.Ellipsis,
                maxLines = 4,
            )
        }
        Hairline(strength = 0.7f)
    }
}

/**
 * The fade a floating pane needs at the screen edge.
 *
 * Chrome that content scrolls underneath leaves a strip the pane does not cover
 * — above a pinned search field, around a detached navigation bar — and rows
 * sliding through that strip, half into the status bar, read as a rendering
 * fault rather than as depth. Fading the ground to opaque at the very edge gives
 * the content somewhere to disappear to.
 *
 * Deliberately not part of the glass: it is drawn under the pane, and the pane
 * samples its backdrop from a layer that does not include this.
 */
@Composable
fun EdgeScrim(height: Dp, fromTop: Boolean, modifier: Modifier = Modifier) {
    val ground = MaterialTheme.colorScheme.background
    // The band nearest the edge is fully opaque, not merely near-opaque. At 0.88
    // the text underneath was still legible — a 12% ghost of a module name in
    // the status bar reads as a bug, and there is no alpha between "faint" and
    // "gone" that looks deliberate.
    val stops = if (fromTop) {
        arrayOf(0f to ground, 0.62f to ground, 1f to Color.Transparent)
    } else {
        arrayOf(0f to Color.Transparent, 0.38f to ground, 1f to ground)
    }
    Box(
        modifier
            .fillMaxWidth()
            .height(height)
            .background(Brush.verticalGradient(colorStops = stops)),
    )
}

/**
 * The scrim every scrolling screen needs at its top.
 *
 * This design has no top app bar anywhere — the mastheads scroll away with the
 * content, which is the point of them. Without a bar there is nothing between a
 * module name and the system clock, and the two collide the moment you scroll.
 * Every screen puts one of these over its list.
 */
@Composable
fun StatusBarScrim(modifier: Modifier = Modifier, extra: Dp = 14.dp) {
    val inset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    EdgeScrim(height = inset + extra, fromTop = true, modifier = modifier)
}

/** Centred, quiet caption. Used for version stamps and end-of-list notes. */
@Composable
fun FooterNote(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = ScreenMargin),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
        textAlign = TextAlign.Center,
    )
}
