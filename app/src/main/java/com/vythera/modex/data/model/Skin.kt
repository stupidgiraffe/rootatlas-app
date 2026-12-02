package com.vythera.modex.data.model

import kotlinx.serialization.Serializable

/**
 * Which design language the app wears.
 *
 * Not a colour preset — the two skins disagree about what a list row is. Under
 * [EXPRESSIVE] a module is a card with a filled badge, sync is a wavy track and
 * the palette comes off the wallpaper; under [GLASS] a module is a ruled row,
 * sync is a hairline and the palette is fixed so the panes stay legible against
 * it. Layout and information architecture are shared; everything about how they
 * are drawn is not.
 */
@Serializable
enum class Skin(val label: String, val blurb: String) {
    GLASS(
        "Liquid Glass",
        "Editorial layout on a wallpaper, with floating panes of real glass. " +
            "Fixed palette, because glass needs a known ground to bend.",
    ),
    EXPRESSIVE(
        "Material 3 Expressive",
        "Cards, filled badges, springs and the wavy sync track, with the palette " +
            "taken from your wallpaper on Android 12 and newer.",
    ),
    ;

    val isGlass: Boolean get() = this == GLASS
}
