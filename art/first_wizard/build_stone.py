#!/usr/bin/env python3
"""Build the First Wizard's stone: its Stone Wall's block and the stone atlas its Stone spells are drawn with.

    py -3 art/first_wizard/build_stone.py             write the art copies here (stone.png, wall.png)
    py -3 art/first_wizard/build_stone.py --install   also write the game's copies under src/main/resources
    py -3 art/first_wizard/build_stone.py --check     write nothing; fail if any art or game copy differs

The raised wall and Faultline spikes use the fractured-slate panel of materials/source.png.
The four hand-drawn fault cutouts share their ends so they can join in any order.
Atlas (64 x 128, the block-fire kit's layout: eight 16-pixel rows, four frames each; read by client/blockink):
  0 wall       painted slate masonry
  1 veined     the same, its mortar run with ink and violet: the boss's wall
  2 spike      split slate
  3 spike ink  the spike stone veined with ink and violet
  4 stained    the spike stone with ink soaking up from below, ragged
  5 dust       pale stone dust
  6 crack      branching cuts in the floor with a broken silver seam, four static variants
  7 cooling    the stone's pattern in slate and plum as ink takes over

Wall (16 x 16): row 1, the boss's Stone Wall block (textures/block/first_wizard_wall.png).

The stone's painted values and ink accents are sampled deterministically.
Requires Pillow and NumPy.
"""

import argparse
import io
from pathlib import Path

import numpy as np
from PIL import Image

from build_materials import levels, paint
from intro.build_sky import PALETTE as SKY

ROOT = Path(__file__).resolve().parent
REPO = ROOT.parents[1]
GAME = REPO / "src/main/resources/assets/elementalwands/textures"
OUTPUTS = {
    "stone.png": GAME / "misc/first_wizard_stone.png",
    "wall.png": GAME / "block/first_wizard_wall.png",
}

INK, VIOLET = (tuple(bytes.fromhex(SKY[i])) for i in (1, 8))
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


def veined(tile, indices):
    """Soak the fracture in charcoal. Violet only catches on a short lip of the cut."""
    out = tile.copy()
    out[indices == 0, :3] = WET
    lip = (indices == 0) & (np.roll(indices, 1, axis=1) >= 2)
    out[lip, :3] = (88, 65, 111)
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
    palette = {"#": INK, "x": WET, "+": (95, 91, 109), "s": (157, 161, 169), "S": SILVER}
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
    slate = levels("stone")
    # Two offset courses let a field of connected wall blocks read as masonry.
    courses = slate.copy()
    courses[8:] = np.roll(courses[8:], 6, axis=1)
    courses[7] = np.minimum(courses[7], 1)
    wall = paint(courses, "353641 555761 797d86 9197a0 b6bcc1")
    spike = paint(slate, "3a3744 525260 777986 9498a0 babcc2")
    boss_wall = veined(wall, courses)
    cooling = paint(slate, f"{SKY[3]} {SKY[5]} 514064 706280 948ba0")
    rows = [wall, boss_wall, spike, veined(spike, slate), stained(spike, 4), dust(spike), cracks(), cooling]
    atlas = np.vstack([np.tile(tile, (1, 64 // tile.shape[1], 1)) for tile in rows])
    return Image.fromarray(atlas, "RGBA"), Image.fromarray(boss_wall, "RGBA")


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
    atlas, wall = build()
    built = {"stone.png": png_bytes(atlas), "wall.png": png_bytes(wall)}
    failures = []
    for name, data in built.items():
        for path in (ROOT / name, OUTPUTS[name]):
            if args.check:
                if not path.is_file() or path.read_bytes() != data:
                    failures.append(str(path.relative_to(REPO)))
            elif path.parent == ROOT or args.install:
                path.parent.mkdir(parents=True, exist_ok=True)
                path.write_bytes(data)
    if failures:
        raise SystemExit("MISMATCH: " + ", ".join(failures) + "; run build_stone.py --install")
    print(("CHECK PASSED" if args.check else "INSTALLED" if args.install else "BUILT") + ": " + ", ".join(built))


if __name__ == "__main__":
    main()
