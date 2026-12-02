package com.vythera.modex.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

/**
 * Two shape languages, on purpose.
 *
 * Content is nearly square — 8 to 20dp — because an editorial layout wants its
 * rules and edges to line up, and a 30dp corner on a full-width row visibly
 * breaks the column. Glass chrome keeps the generous radii below: a pane needs
 * a wide corner for the specular edge to travel around, and the contrast
 * between square content and round chrome is what makes the chrome read as
 * floating above rather than sitting in the page.
 */
val ModexShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

val PillShape = RoundedCornerShape(percent = 50)

/** Content surfaces: quiet, close to square. */
val PanelShape = RoundedCornerShape(14.dp)

/** Floating glass chrome — nav bar, search field, action bars. */
val GlassShape = RoundedCornerShape(26.dp)

val SheetShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
