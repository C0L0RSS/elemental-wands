#!/usr/bin/env python3
"""Build the First Wizard's stone: its Stone Wall's block and the stone atlas its Stone spells are drawn with.

    py -3 art/first_wizard/build_stone.py             write the art copies here (stone.png and three wall faces)
    py -3 art/first_wizard/build_stone.py --install   also write the game's copies under src/main/resources
    py -3 art/first_wizard/build_stone.py --check     write nothing; fail if any art or game copy differs

The raised wall and Faultline spikes share the player's Quarry Stone drawings.
The four hand-drawn fault cutouts share their ends so they can join in any order.
Atlas (64 x 128, the block-fire kit's layout: eight 16-pixel rows, four frames each; read by client/blockink):
  0 wall       quarry masonry
  1 veined     the same, its mortar run with ink and violet: the boss's wall
  2 spike      quarry rock
  3 spike ink  a cap of wet ink and violet
  4 stained    the spike stone with ink soaking up from below, ragged
  5 dust       pale stone dust
  6 crack      branching cuts in the floor with a broken silver seam, four static variants
  7 cooling    the stone's pattern in slate and plum as ink takes over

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

from intro.build_sky import PALETTE as SKY

ROOT = Path(__file__).resolve().parent
REPO = ROOT.parents[1]
sys.path[:0] = [str(REPO / "art/stone"), str(REPO / "tools")]
from asset_checks import matches_export
import quarry

GAME = REPO / "src/main/resources/assets/elementalwands/textures"
OUTPUTS = {
    "stone.png": GAME / "misc/first_wizard_stone.png",
    **{f"wall{suffix}.png": GAME / f"block/first_wizard_wall{suffix}.png" for suffix in ("", "_1", "_2")},
}

INK = (0x13, 0x0f, 0x1b)
VIOLET = (0x7a, 0x43, 0xd6)
WET = (0x2a, 0x1d, 0x3d)
SILVER = (0xdf, 0xe4, 0xe0)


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


def cracks():
    """Keep the split dark against End stone. Exposed slate catches light on the broken faces."""
    strokes = """
................ ................ ................ ................
................ ................ .............#.. ................
............#... ....#........... ............#... ........#.......
...........#.... .....##......... ...........#.... .......#........
...........#.... .......#..##.... ....####..##.... ...#..#.........
..##......##.... ......x####x#... ...#sSS#.#...... ....###.........
.#+s##...#x##... .....#ssSSS+##.. ..##Ss+###..###. .....x#.....###.
##sSS#...#+s+### ##...##x###s+### ###+##xs+##+ss## ##..###....#++##
##x#ss#.##SSs### ##+###...####.## ####...#sSSs+### ####s+##...#ss##
...##+s##s##.... .#ss+#......#... ........######.. ..#xsSs#.##+##..
..#..##++#...... .##x#........#.. ........#....... ..####s###s##...
.#....##........ ...#..........#. .......#........ .#...#+SSs##....
......#......... ....##.......... .....##......... ......##x#......
.......##....... ......#......... ....#........... ........##......
................ ................ ................ .........#......
................ ................ ................ ................
"""
    palette = {"#": tuple(bytes.fromhex(SKY[1])), "x": WET, "+": (95, 91, 109), "s": (157, 161, 169), "S": SILVER}
    out = np.zeros((16, 64, 4), dtype=np.uint8)
    for y, row in enumerate(strokes.strip().splitlines()):
        for i, tile in enumerate(row.split()):
            assert len(tile) == 16 and tile[0] == tile[-1] == ("#" if y in (7, 8) else ".")
            for x, pixel in enumerate(tile):
                if pixel != ".":
                    out[y, 16 * i + x] = (*palette[pixel], 255)
    assert not out[[0, -1]].any() and out[:, :, 3].any(axis=0).all()
    return out


def build():
    wall = quarry.PALETTE[quarry.WALL]
    spike = quarry.PALETTE[quarry.ROCK]
    walls = {f"wall{suffix}.png": ink_wall(tile, quarry.WALL == 1, i)
             for i, (suffix, tile) in enumerate(quarry.walls())}
    # Keep the same chips as the rock turns to ink. Only the palette changes.
    shades = (*SKY[1:6], "514064", "706280", "81778e", "948ba0")
    cooling = np.array([(*bytes.fromhex(c), 255) for c in shades], dtype=np.uint8)[quarry.ROCK]
    rows = [wall, walls["wall.png"], spike, ink_tip(spike), stained(spike, 4),
            dust(spike), cracks(), cooling]
    atlas = np.vstack([np.tile(tile, (1, 64 // tile.shape[1], 1)) for tile in rows])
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
