"""Shared 16-pixel Quarry Stone drawings for the player and the First Wizard."""

import json
from pathlib import Path

import numpy as np


# Share the core's palette. 0-1 are cuts and mortar, 2-6 stone, 7-8 highlights.
DESIGN = Path(__file__).resolve().parents[1] / "wand/design.json"
COLORS = json.loads(DESIGN.read_text(encoding="utf-8"))["elements"]["STONE"]["palette"]
PALETTE = np.array([(*bytes.fromhex(c[1:]), 255) for c in COLORS], dtype=np.uint8)


def grid(rows):
    tile = np.array([[int(c) for c in row] for row in rows.split()], dtype=int)
    assert tile.shape == (16, 16) and tile.max() <= 8
    return tile


# Quiet faces for small stones and spikes.
ROCK = grid("""
    4455566544443455
    5544455443334555
    5544444454556655
    5444334555544444
    4442335444543344
    4555444455433334
    5654456655444433
    4444554443345554
    3344444433245665
    5333444555555544
    5444555544444443
    4566544433345333
    4554444434455444
    4443355544566554
    5543344444554445
    5544444455444444
    """)

# Mortar aligns across all three variants.
WALL = grid("""
    6655556556655525
    5444455444444315
    4433444444433315
    4444554444344425
    4544443344444414
    4433444334443315
    3323333333233213
    1111121111111111
    5555526566555566
    4444315544444444
    4344415444554433
    3344414444444443
    4443315443344554
    4444315433444444
    2333213333332333
    1111111111211111
    """)

# A pale chipped lip on just one side keeps the deeper cuts legible in shade.
MASS = grid("""
    3444556655234455
    3443355552175444
    4332115651755443
    2117766651644455
    7754555662175554
    3345665554166544
    3456654432145443
    4645322117644334
    3452177751544344
    4331256652144555
    3334755544135554
    4422116555423443
    2177766555432112
    7654556552117765
    4335665547765455
    3344556544445544
    """)


def walls():
    """Yield the same courses with different surface chips, in blockstate order."""
    yield "", PALETTE[WALL]
    for suffix, shift, delta in (("_1", (3, 5), 1), ("_2", (6, 10), -1)):
        face = WALL.copy()
        chips = (np.roll(ROCK, shift, axis=(0, 1)) >= 5) & (WALL >= 3)
        face[chips] = np.clip(face[chips] + delta, 2, 6)
        yield suffix, PALETTE[face]
