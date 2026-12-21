#!/usr/bin/env python3
"""Build the First Wizard's stone: its Stone Wall's block and the stone atlas its Stone spells are drawn with.

    py -3 art/first_wizard/build_stone.py             write the art copies here (stone.png and three wall faces)
    py -3 art/first_wizard/build_stone.py --install   also write the game's copies under src/main/resources
    py -3 art/first_wizard/build_stone.py --check     write nothing; fail if any art or game copy differs

The raised wall and Faultline spikes share the player's Quarry Stone drawings.
The flat fault cutout follows the player's fault mask. Ink settles into the painted fracture.
Atlas (64 x 128, the block-fire kit's layout: eight 16-pixel rows, four identical frames each, since stone does not
move; read by client/blockink):
  0 wall       quarry masonry
  1 veined     the same, its mortar run with ink and violet: the boss's wall
  2 spike      quarry rock
  3 spike ink  a cap of wet ink and violet
  4 stained    the spike stone with ink soaking up from below, ragged
  5 dust       pale stone dust
  6 crack      the player's fault crack, its core violet in black ink (transparent round it, drawn as a cutout)
  7 cooling    the stone's own pattern in violet greys: where stone starts to cool into purple

Wall (16 x 16): row 1 is the first of three block variants.

The stone's painted values and ink accents are sampled deterministically.
Requires Pillow and NumPy.
"""

import argparse
import io
import sys
from pathlib import Path

import numpy as np
from PIL import Image


ROOT = Path(__file__).resolve().parent
REPO = ROOT.parents[1]
sys.path[:0] = [str(REPO / "art/stone"), str(REPO / "tools")]
from asset_checks import matches_export
import quarry

GAME = REPO / "src/main/resources/assets/elementalwands/textures"
FAULT = GAME / "block/stone_fault.png"
OUTPUTS = {
    "stone.png": GAME / "misc/first_wizard_stone.png",
    **{f"wall{suffix}.png": GAME / f"block/first_wizard_wall{suffix}.png" for suffix in ("", "_1", "_2")},
}

INK = (0x13, 0x0f, 0x1b)
WET = (0x2a, 0x1d, 0x3d)
VIOLET = (0x7a, 0x43, 0xd6)
LILAC = (0xa2, 0x73, 0xf2)


def rnd(*values):
    """A fixed integer hash in 0..65535 (the same as build_ink.py's)."""
    h = 2166136261
    for v in values:
        h = ((h ^ (v & 0xFFFFFFFF)) * 16777619) & 0xFFFFFFFF
        h ^= h >> 13
        h = (h * 1274126177) & 0xFFFFFFFF
    return (h ^ (h >> 16)) & 0xFFFF


def luminance(tile):
    return (tile[:, :, 0].astype(int) + tile[:, :, 1].astype(int) + tile[:, :, 2].astype(int)) // 3


def ink_wall(tile, joints, phase):
    # Each dab starts inside an existing joint, then seeps into the stone.
    out = tile.copy()
    out[joints, :3] = WET
    for x, y in ((2, 7), (6, 13), (12, 4)):
        x = (x + phase * 5) % 15
        y = min(np.flatnonzero(joints[:, x]), key=lambda v: abs(v - y))
        out[y, x, :3] = VIOLET
        out[y, x+1, :3] = (91, 57, 139)
        if y < 15:
            out[y+1, x, :3] = WET
    return out


def ink_tip(spike):
    # A cap of wet ink runs over the shoulder of the Wizard's topmost tooth.
    out = spike.copy()
    for x, depth in enumerate((2, 3, 2, 2, 3, 5, 7, 4, 3, 2, 2, 3, 4, 3, 2, 2)):
        out[:depth, x, :3] = WET
        out[depth - 1, x, :3] = VIOLET if x in (4, 5, 7, 12) else (81, 58, 112)
    out[7:10, 5, :3] = WET
    out[10, 4, :3] = VIOLET
    return out


def stained(tile, seed):
    """Ink soaking up from the bottom edge, ragged, with a violet line where it stops."""
    out = tile.copy()
    for x in range(16):
        length = 4 + rnd(seed, x, 41) % 7
        out[16 - length:, x, :3] = INK
        out[16 - length, x, :3] = VIOLET
        if rnd(seed, x, 42) % 3 == 0:
            out[17 - length, x, :3] = WET
    return out


def dust(tile):
    """The stone's pattern, lifted to a pale dust."""
    out = tile.copy()
    lum = luminance(tile)
    for c, base in enumerate((0xc4, 0xc8, 0xc2)):
        out[:, :, c] = np.clip(base + (lum - 140) // 4, 0, 255).astype(np.uint8)
    out[:, :, 3] = 255
    return out


def crack(tile):
    """The fault crack: its dark walls in ink, its light core violet; clear round it."""
    out = np.zeros_like(tile)
    lum = luminance(tile)
    for y in range(16):
        for x in range(16):
            if tile[y, x, 3] == 0:
                continue
            out[y, x, :3] = LILAC if lum[y, x] >= 180 else VIOLET if lum[y, x] >= 100 else INK
            out[y, x, 3] = 255
    return out


def cooling(tile):
    """The stone's pattern in violet greys."""
    out = tile.copy()
    lum = luminance(tile)
    for c, (scale, add) in enumerate(((0x60, 0x30), (0x48, 0x1c), (0x88, 0x40))):
        out[:, :, c] = np.clip(add + lum * scale // 200, 0, 255).astype(np.uint8)
    out[:, :, 3] = 255
    return out


def build():
    wall = quarry.PALETTE[quarry.WALL]
    spike = quarry.PALETTE[quarry.ROCK]
    walls = {f"wall{suffix}.png": ink_wall(tile, quarry.WALL == 1, i)
             for i, (suffix, tile) in enumerate(quarry.walls())}
    with Image.open(FAULT) as source:
        fault = np.array(source.convert("RGBA"), dtype=np.uint8)
    rows = [wall, walls["wall.png"], spike, ink_tip(spike), stained(spike, 4),
            dust(spike), crack(fault), cooling(spike)]
    atlas = np.tile(np.vstack(rows), (1, 4, 1))
    return {"stone.png": atlas, **walls}


def png_bytes(image):
    stream = io.BytesIO()
    image.save(stream, format="PNG", optimize=False, compress_level=9)
    return stream.getvalue()


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    group = parser.add_mutually_exclusive_group()
    group.add_argument("--install", action="store_true", help="also write the game's copies")
    group.add_argument("--check", action="store_true", help="write nothing; fail if any copy differs")
    args = parser.parse_args()
    built = {name: png_bytes(Image.fromarray(pixels)) for name, pixels in build().items()}
    failures = []
    for name, data in built.items():
        for path in (ROOT / name, OUTPUTS[name]):
            if args.check:
                if not matches_export(path, data):
                    failures.append(str(path.relative_to(REPO)))
            elif path.parent == ROOT or args.install:
                path.parent.mkdir(parents=True, exist_ok=True)
                path.write_bytes(data)
    if failures:
        raise SystemExit("MISMATCH: " + ", ".join(failures) + "; run build_stone.py --install")
    print(("CHECK PASSED" if args.check else "INSTALLED" if args.install else "BUILT") + ": " + ", ".join(built))


if __name__ == "__main__":
    main()
