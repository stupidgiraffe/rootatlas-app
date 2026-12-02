#!/usr/bin/env python3
"""
Generates Modex launcher icons from logo.png.

The source logo is a dark squircle containing the Modex hexagon mark above a
"MODEX" wordmark. The wordmark is illegible at launcher sizes, so the adaptive
icon uses the mark alone, composited over a background layer painted the same
near-black as the logo's own interior. Legacy (pre-O) icons keep the full
squircle, which already has the right silhouette.
"""
import os
from PIL import Image, ImageDraw, ImageFilter

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
RES = os.path.join(ROOT, "app", "src", "main", "res")
SRC = os.path.join(ROOT, "logo.png")

# Hand-measured regions in the 1254x1254 source.
MARK_BOX = (345, 185, 910, 800)     # hexagon + android head
SQUIRCLE_BOX = (105, 75, 1149, 1149)  # the rounded-square badge
BG_RGB = (20, 22, 26)               # matches the logo's interior near-black

# Adaptive icons are 108dp; the launcher masks down to ~72dp and keeps content
# inside a 66dp safe zone. Everything below is expressed against a 432px
# (xxxhdpi) canvas and scaled per density.
BASE = 432
SAFE = 264                          # 66dp at xxxhdpi

DENSITIES = {"mdpi": 1, "hdpi": 1.5, "xhdpi": 2, "xxhdpi": 3, "xxxhdpi": 4}


def ensure(path):
    os.makedirs(path, exist_ok=True)
    return path


def feathered(img, radius=18):
    """Fade the rectangle's edges so it melts into the background layer."""
    mask = Image.new("L", img.size, 0)
    inset = radius
    mask.paste(255, (inset, inset, img.size[0] - inset, img.size[1] - inset))
    mask = mask.filter(ImageFilter.GaussianBlur(radius * 0.75))
    out = img.convert("RGBA")
    out.putalpha(mask)
    return out


def build_foreground():
    logo = Image.open(SRC).convert("RGB")
    mark = logo.crop(MARK_BOX)
    w, h = mark.size
    scale = SAFE / max(w, h)
    mark = mark.resize((round(w * scale), round(h * scale)), Image.LANCZOS)
    mark = feathered(mark, radius=14)

    canvas = Image.new("RGBA", (BASE, BASE), (0, 0, 0, 0))
    canvas.paste(mark, ((BASE - mark.size[0]) // 2, (BASE - mark.size[1]) // 2), mark)
    return canvas


def build_monochrome():
    """Flat white silhouette for Android 13+ themed icons.

    Keyed off the mark's green channel: the M and the android head are the only
    saturated-green elements, and they read cleanly at launcher size. The dark
    hexagon ring is deliberately dropped -- its bevels break up into speckle
    once flattened to a single colour.
    """
    logo = Image.open(SRC).convert("RGB")
    mark = logo.crop(MARK_BOX)
    px = mark.load()
    w, h = mark.size
    alpha = Image.new("L", (w, h), 0)
    ap = alpha.load()
    for y in range(h):
        for x in range(w):
            r, g, b = px[x, y]
            ap[x, y] = 255 if (g > r + 12 and g > b + 12 and g > 40) else 0
    # Morphological close, then re-threshold, to fill shading holes in the bevels.
    alpha = alpha.filter(ImageFilter.MaxFilter(9)).filter(ImageFilter.MinFilter(9))
    alpha = alpha.filter(ImageFilter.GaussianBlur(1.0)).point(lambda v: 255 if v > 128 else 0)

    silhouette = Image.new("RGBA", (w, h), (255, 255, 255, 255))
    silhouette.putalpha(alpha)

    scale = SAFE / max(w, h)
    silhouette = silhouette.resize((round(w * scale), round(h * scale)), Image.LANCZOS)
    canvas = Image.new("RGBA", (BASE, BASE), (0, 0, 0, 0))
    canvas.paste(silhouette,
                 ((BASE - silhouette.size[0]) // 2, (BASE - silhouette.size[1]) // 2),
                 silhouette)
    return canvas


def build_legacy():
    logo = Image.open(SRC).convert("RGBA")
    return logo.crop(SQUIRCLE_BOX)


def rounded(img, size):
    """Circular crop for ic_launcher_round on pre-O devices."""
    img = img.resize((size, size), Image.LANCZOS)
    mask = Image.new("L", (size * 4, size * 4), 0)
    ImageDraw.Draw(mask).ellipse((0, 0, size * 4 - 1, size * 4 - 1), fill=255)
    mask = mask.resize((size, size), Image.LANCZOS)
    out = img.convert("RGBA")
    out.putalpha(mask)
    return out


def main():
    fg = build_foreground()
    mono = build_monochrome()
    legacy = build_legacy()

    for density, factor in DENSITIES.items():
        d = ensure(os.path.join(RES, f"mipmap-{density}"))
        adaptive = round(108 * factor)
        fg.resize((adaptive, adaptive), Image.LANCZOS).save(
            os.path.join(d, "ic_launcher_foreground.png"))
        mono.resize((adaptive, adaptive), Image.LANCZOS).save(
            os.path.join(d, "ic_launcher_monochrome.png"))

        legacy_px = round(48 * factor)
        legacy.resize((legacy_px, legacy_px), Image.LANCZOS).save(
            os.path.join(d, "ic_launcher.png"))
        rounded(legacy, legacy_px).save(os.path.join(d, "ic_launcher_round.png"))

    # Notification small icon: white-on-transparent silhouette, which is the
    # only thing the status bar will render — anything with colour comes out a
    # solid white square.
    for density, factor in DENSITIES.items():
        d = ensure(os.path.join(RES, f"drawable-{density}"))
        px = round(24 * factor)
        # Crop the transparent padding off the 108dp monochrome canvas first,
        # otherwise the glyph ends up tiny inside the 24dp status-bar slot.
        bbox = mono.getbbox()
        glyph = mono.crop(bbox)
        # Status-bar icons want a little breathing room inside the 24dp slot;
        # edge-to-edge reads as a blob next to the system's own icons.
        inner = round(px * 0.84)
        gw, gh = glyph.size
        scale = inner / max(gw, gh)
        glyph = glyph.resize((max(1, round(gw * scale)), max(1, round(gh * scale))), Image.LANCZOS)
        canvas = Image.new("RGBA", (px, px), (0, 0, 0, 0))
        canvas.paste(glyph, ((px - glyph.size[0]) // 2, (px - glyph.size[1]) // 2), glyph)
        canvas.save(os.path.join(d, "ic_stat_modex.png"))

    # Full lockup for the about screen / splash branding.
    nodpi = ensure(os.path.join(RES, "drawable-nodpi"))
    legacy.resize((512, 512), Image.LANCZOS).save(os.path.join(nodpi, "modex_logo.png"))

    # Hi-res mark for the README and any store listing.
    ensure(os.path.join(ROOT, "brand"))
    legacy.resize((512, 512), Image.LANCZOS).save(
        os.path.join(ROOT, "brand", "modex_icon_512.png"))

    print(f"background color: #{BG_RGB[0]:02X}{BG_RGB[1]:02X}{BG_RGB[2]:02X}")
    print("icons written to", RES)


if __name__ == "__main__":
    main()
