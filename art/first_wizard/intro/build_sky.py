#!/usr/bin/env python3
"""Bake the First Wizard's sky material. U goes once round the throat, V runs out to the horizon.
The trim holds the copy's own ink grain for the lips, teeth, limbs and pour.
"""
import argparse
import io
import sys
from pathlib import Path

import numpy as np
from PIL import Image


HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[2]
ART = HERE / "sky.png"
GAME = ROOT / "src/main/resources/assets/elementalwands/textures/misc/first_wizard_sky.png"
WIDTH, HEIGHT, TRIM = 1024, 384, 32

sys.path.insert(0, str(HERE.parent))
from build_materials import levels

# Greed's tar, ink, plum and amethyst. Keep the throat and the distant edge dark.
PALETTE = (
    "090713", "110e1b", "171025", "20192e", "2b1e3d", "362547",
    "472959", "593571", "764398", "9153bd", "bd80ee", "d59dff",
)


def noise(x, y, cols, rows, seed):
    """Seamless value noise around the circumference. Stable from one export to the next."""
    table = np.random.RandomState(seed).uniform(-1, 1, (rows, cols))
    u, v = x * cols, y * rows
    i, j = np.floor(u).astype(int), np.floor(v).astype(int)
    f, g = u - i, v - j
    f, g = f*f*(3-2*f), g*g*(3-2*g)
    def row(k):
        a, b = table[k % rows, i % cols], table[k % rows, (i + 1) % cols]
        return a + (b - a) * f
    return row(j) * (1-g) + row(j+1) * g


def surface():
    # Wide folds with narrower currents caught against their edges. Bend the small marks
    # with the big ones so each tongue of ink reads as a single stroke at island scale.
    y, x = np.mgrid[:HEIGHT, :WIDTH]
    x, y = x / WIDTH, y / HEIGHT
    u = x + .047 * noise(x, y, 6, 4, 7) + .014 * noise(x, y, 15, 9, 6)
    v = y + .08 * noise(x, y, 10, 4, 1)
    fold = noise(u, v, 18, 5, 45)
    u += .019 * fold + .003 * noise(u, v, 42, 17, 22)
    grain = noise(u, v, 130, 40, 31) + .5 * noise(x, y, 311, 151, 19)
    streak = noise(u, v, 57, 11, 50)
    depth = fold * 1.85 + streak * 1.15 + .48 * grain + .75 * noise(u, v, 8, 3, 38)
    tone = np.clip(np.floor(3.05 + depth), 0, 6).astype(int)

    # Interrupted amethyst seams follow the edges of the long black runs. Only short
    # stretches split all the way to lilac. Other patches end in raised dark knots.
    seam = np.abs(noise(u, v, 19, 6, 89) + .16 * streak + .045 * grain)
    knots = noise(u, v, 28, 14, 43) + .27 * grain
    tone = np.where((seam < .21) & (knots > -.45), np.maximum(tone, 4), tone)
    tone = np.where((seam < .093) & (knots > -.17), 6, tone)
    tone = np.where((seam < .044) & (knots > .06), 8, tone)
    tone = np.where((seam < .025) & (knots > .32), 9, tone)
    tone = np.where((seam < .019) & (knots > .77), 10, tone)
    islands = streak + grain * .46 + knots * .55
    tone = np.where(islands > 1.42, 6, tone)
    tone = np.where(islands > 1.64, 8, tone)
    tone = np.where(islands > 1.91, 10, tone)
    # Narrow wet facets catch light on the outside of the dark curls.
    shine = np.abs(noise(u, v, 33, 10, 125) - .21*streak - .09*grain)
    wet = (shine < .083) & (grain > .19) & (fold < .17)
    tone = np.where(wet, np.maximum(tone, 5), tone)
    tone = np.where(wet & (shine < .047) & (grain > .53), np.maximum(tone, 7), tone)
    tone = np.where(wet & (shine < .031) & (grain > .8), 10, tone)
    tone = np.where((seam < .012) & (knots > .66), 11, tone)
    palette = np.array([tuple(bytes.fromhex(c)) for c in PALETTE], dtype=np.uint8)
    # Light between folds picks out the dragon's silhouette as it crosses the island.
    # Break the reflection along the existing brushwork and leave the horizon in shadow.
    backlight = np.maximum(0, 1 - ((v - .555 + .05*fold) / .41)**2)
    facets = np.clip(.75 + .30*fold + .19*streak - .18*knots, .23, 1)
    level = np.rint(6 * backlight**2 * facets).astype(int)
    return np.minimum(palette[tone] + level[:, :, None] * [6, 4, 9], 255).astype(np.uint8)


def build():
    pixels = np.full((HEIGHT + TRIM, WIDTH, 3), 255, dtype=np.uint8)
    pixels[TRIM:] = surface()
    # Same painted 16 x 16 strokes as the phase-two arms, tinted by the mesh.
    neutral = np.array([150, 177, 200, 231, 255], dtype=np.uint8)
    pixels[8:24, 8:24] = neutral[levels("ink")][:, :, None]
    result = io.BytesIO()
    Image.fromarray(pixels).save(result, format="PNG", compress_level=9)
    return result.getvalue()


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    mode = parser.add_mutually_exclusive_group()
    mode.add_argument("--check", action="store_true")
    mode.add_argument("--install", action="store_true")
    args = parser.parse_args()
    data = build()
    for path in (ART, GAME):
        if args.check:
            if not path.is_file() or path.read_bytes() != data:
                raise SystemExit(f"Stale or missing {path.relative_to(ROOT)}. Run build_sky.py --install.")
        elif path == ART or args.install:
            path.write_bytes(data)
    print(f"First Wizard sky {WIDTH} x {HEIGHT + TRIM} ({len(data)} bytes)")


if __name__ == "__main__":
    main()
