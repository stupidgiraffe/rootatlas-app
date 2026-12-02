@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class,
)

package com.vythera.modex.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ButtonGroup
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.vythera.modex.ui.theme.PanelShape
import com.vythera.modex.ui.theme.glassSkin

/**
 * Sync progress, in whichever language the skin speaks.
 *
 * Under Glass this is a 2dp rule: a squiggle animating across a calm page is
 * exactly the decoration that design removes, and sync is background work.
 * Under Expressive it is Material's own wavy track, with the amplitude driven
 * *down* as it fills so the squiggle flattens into a line — that behaviour is
 * the tell of the real component and reads, correctly, as the work settling
 * down. It is the single most recognisable thing in that skin.
 */
@Composable
fun ThinProgress(
    progress: Float,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
) {
    val animated by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        label = "syncProgress",
    )

    if (!glassSkin) {
        LinearWavyProgressIndicator(
            progress = { animated },
            modifier = modifier
                .fillMaxWidth()
                .height(18.dp),
            color = color,
            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            amplitude = { fraction -> (1f - fraction).coerceIn(0f, 1f) },
        )
        return
    }

    Box(
        modifier
            .fillMaxWidth()
            .height(2.dp)
            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)),
    ) {
        Box(
            Modifier
                .fillMaxWidth(animated)
                .height(2.dp)
                .background(color),
        )
    }
}

/** Small indeterminate spinner, for inline waits. */
@Composable
fun QuietLoader(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
) {
    CircularProgressIndicator(
        modifier = modifier.size(18.dp),
        color = color,
        strokeWidth = 2.dp,
    )
}

/** Full-screen wait: a spinner and a word, centred, nothing else. */
@Composable
fun QuietLoaderBlock(label: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        QuietLoader()
        Eyebrow(label)
    }
}

/**
 * A choice between a handful of options — the schedule, the theme, the skin.
 *
 * Under Expressive this is Material's connected ButtonGroup: pressing a cell
 * widens it while its neighbours compress to make room, then everything springs
 * back. It is the most recognisably expressive control in that skin, which is
 * why filters, sort order and update frequency all use it.
 *
 * Under Glass it is a row of words with a rule under the chosen one. The choice
 * is identical; it just stops announcing itself, because a screen carrying three
 * of the button-group version reads as a control panel. The haptic tick is kept
 * either way — that part was always useful.
 */
@Composable
fun <T> SegmentedControl(
    options: List<T>,
    selected: T,
    onSelect: (T) -> Unit,
    label: (T) -> String,
    modifier: Modifier = Modifier,
    accent: Color = MaterialTheme.colorScheme.primary,
) {
    val haptics = LocalHapticFeedback.current

    if (!glassSkin) {
        ExpressiveButtonGroup(options, selected, onSelect, label, modifier, accent)
        return
    }

    Column(modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth()) {
            options.forEach { option ->
                val active = option == selected
                val content by animateColorAsState(
                    targetValue = if (active) {
                        accent
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    label = "segmentContent",
                )
                val rule by animateColorAsState(
                    targetValue = if (active) accent else Color.Transparent,
                    label = "segmentRule",
                )

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clickable {
                            haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                            onSelect(option)
                        },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = label(option),
                        modifier = Modifier.padding(vertical = 12.dp),
                        style = MaterialTheme.typography.labelLarge,
                        color = content,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                    )
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(2.dp)
                            .background(rule),
                    )
                }
            }
        }
        Hairline(strength = 0.6f)
    }
}

/**
 * The one filled button in the app.
 *
 * Kept scarce on purpose: with cards gone, a filled rectangle is the heaviest
 * thing that can appear on a screen, so it is reserved for the single action a
 * screen exists to perform — install, check, save. Everything else is
 * [ModexOutlineAction] or plain text.
 */
@Composable
fun ModexButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    loading: Boolean = false,
    container: Color = MaterialTheme.colorScheme.primary,
    content: Color = MaterialTheme.colorScheme.onPrimary,
) {
    val alpha = if (enabled) 1f else 0.4f
    Row(
        modifier = modifier
            .height(52.dp)
            .clip(PanelShape)
            .background(container.copy(alpha = container.alpha * alpha))
            .clickable(enabled = enabled && !loading, onClick = onClick)
            .padding(horizontal = 20.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (loading) {
            QuietLoader(color = content)
            Spacer(Modifier.width(10.dp))
        } else if (icon != null) {
            Icon(icon, null, Modifier.size(18.dp), tint = content.copy(alpha = alpha))
            Spacer(Modifier.width(10.dp))
        }
        Text(
            label,
            style = MaterialTheme.typography.labelLarge,
            color = content.copy(alpha = alpha),
            maxLines = 1,
        )
    }
}

/** Secondary action: a hairline box with a word in it. */
@Composable
fun ModexOutlineAction(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    tint: Color = MaterialTheme.colorScheme.onSurface,
) {
    val alpha = if (enabled) 1f else 0.4f
    Row(
        modifier = modifier
            .height(52.dp)
            .clip(PanelShape)
            .border(
                1.dp,
                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f * alpha),
                PanelShape,
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 20.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, null, Modifier.size(18.dp), tint = tint.copy(alpha = alpha))
            Spacer(Modifier.width(10.dp))
        }
        Text(
            label,
            style = MaterialTheme.typography.labelLarge,
            color = tint.copy(alpha = alpha),
            maxLines = 1,
        )
    }
}

/** Tertiary action: a word, in the accent, with nothing around it. */
@Composable
fun TextAction(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    icon: ImageVector? = null,
) {
    Row(
        modifier = modifier
            .clip(PanelShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = color, maxLines = 1)
        if (icon != null) Icon(icon, null, Modifier.size(16.dp), tint = color)
    }
}

/** Vertical rhythm between blocks within a screen. */
@Composable
fun Gap(size: Dp) = Spacer(Modifier.height(size))

/**
 * Material's connected button group, restored for the Expressive skin.
 *
 * `animateWidth` wired to the interaction source is what produces the
 * widen-and-compress behaviour, and the shape swap — round when idle, square
 * when selected — is the expressive idiom of letting the shape itself report
 * state.
 */
@Composable
private fun <T> ExpressiveButtonGroup(
    options: List<T>,
    selected: T,
    onSelect: (T) -> Unit,
    label: (T) -> String,
    modifier: Modifier,
    accent: Color,
    height: Dp = 56.dp,
) {
    val haptics = LocalHapticFeedback.current
    val interactions = remember(options) { options.map { MutableInteractionSource() } }

    ButtonGroup(
        overflowIndicator = {},
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
    ) {
        options.forEachIndexed { index, option ->
            val active = option == selected
            customItem(
                buttonGroupContent = {
                    ToggleButton(
                        checked = active,
                        onCheckedChange = {
                            haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                            onSelect(option)
                        },
                        modifier = Modifier
                            .weight(if (active) 1.3f else 1f)
                            .height(height)
                            .animateWidth(interactions[index]),
                        shapes = ToggleButtonDefaults.shapes(
                            shape = ToggleButtonDefaults.roundShape,
                            pressedShape = ToggleButtonDefaults.pressedShape,
                            checkedShape = ToggleButtonDefaults.squareShape,
                        ),
                        colors = ToggleButtonDefaults.toggleButtonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            checkedContainerColor = accent,
                            checkedContentColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                        interactionSource = interactions[index],
                        contentPadding = PaddingValues(horizontal = 6.dp),
                    ) {
                        Text(
                            text = label(option),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (active) FontWeight.W800 else FontWeight.W600,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                        )
                    }
                },
                menuContent = {},
            )
        }
    }
}
