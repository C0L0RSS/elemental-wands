"""Build the single-piece ruin, the restored house's repair course, and the five scale models.

--install writes runtime assets; --check compares bytes; --preview draws the authored geometry.
"""
import argparse
import gzip
import json
import sys
from pathlib import Path

from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / "art/hollow_crypt"))
from build_layout import _palette_entry, _payload, DATA_VERSION

DATA = ROOT / "src/main/resources/data/elementalwands"
ASSETS = ROOT / "src/main/resources/assets/elementalwands"
PREVIEW = ROOT / ".local-previews/world/counting-house"
SIZE = (13, 10, 15)
SCALE = (6, 3, 6)
DOORSTEP = (6, 2, 13)
CASHBOX = (3, 2, 4)
AIR = "minecraft:air"


def layout(whole):
    cells = {}

    def put(x, y, z, state):
        cells[x, y, z] = state if ":" in state else "minecraft:" + state

    # A plinth of rough fieldstone, a worn brass threshold and a court just outside the door.
    for x in range(1, 12):
        for z in range(1, 14):
            if z >= 12 and not 4 <= x <= 8:
                continue
            put(x, 0, z, "cobblestone")
            put(x, 1, z, "polished_andesite" if x in (1, 11) or z in (1, 11, 13) else "spruce_planks")
    for x in (4, 8):
        put(x, 1, 12, "chiseled_stone_bricks")
    # The path to the scale is still visible after the roof has fallen in.
    for z in range(7, 13):
        for x in (5, 6, 7):
            put(x, 1, z, "dark_prismarine" if x == 6 else "dark_oak_planks")
    for x in (5, 7):
        for z in (7, 12):
            put(x, 1, z, "waxed_cut_copper")
    # Narrow pairs of windows between deep timber piers, with honey-coloured transoms.
    for x in range(1, 12):
        for z in range(1, 12):
            if x not in (1, 11) and z not in (1, 11):
                continue
            post = x in (1, 11) and z in (1, 6, 11) or z in (1, 11) and x in (4, 8)
            for y in range(2, 6):
                if z == 11 and 4 < x < 8 and y < 5:
                    continue
                window = y in (3, 4) and (x in (1, 11) and z in (3, 4, 8, 9)
                                          or z == 1 and x in (3, 5, 6, 7, 9)
                                          or z == 11 and x in (2, 10))
                broken = (x * 7 + z * 11 + y * 3) % 9 < 3 and y >= 4
                if not whole and (window or broken):
                    continue
                if post:
                    state = "chiseled_stone_bricks" if y == 2 else "dark_oak_log"
                elif window:
                    state = "orange_stained_glass" if y == 4 else "light_gray_stained_glass"
                elif y == 5:
                    state = "stripped_dark_oak_log[axis=" + ("z" if x in (1, 11) else "x") + "]"
                else:
                    state = "tuff_bricks" if y == 2 else "calcite"
                put(x, y, z, state)
    # Stepped slate gable, a copper ridge and two exposed rafters across the broken half.
    for z in (3, 8):
        for x in range(1, 12):
            put(x, 5, z, "dark_oak_log[axis=x]")
    for x in range(13):
        height = 6 + min(x, 12 - x) // 2
        for z in range(1, 13):
            if not whole and (x + z > 11 and z > 2 and (x > 3 or z > 8)):
                continue
            slab = min(x, 12 - x) % 2 == 0
            copper = x == 6 or z in (1, 12)
            put(x, height, z, ("waxed_weathered_cut_copper_slab" if slab else "waxed_weathered_cut_copper")
                if copper else ("deepslate_tile_slab" if slab else "deepslate_tiles"))
        for z in (1, 11):
            for y in range(6, height):
                if whole or z == 1:
                    put(x, y, z, "dark_prismarine" if x == 6 or y == 6 else "spruce_planks")
    # Two lanterns suspended like the dishes of a balance. The left support survives in the ruin.
    for x in (4, 8):
        if whole or x == 4:
            put(x, 2, 12, "chiseled_stone_bricks")
            put(x, 3, 12, "waxed_weathered_cut_copper_slab")
    if whole:
        for x in range(4, 9):
            put(x, 6, 12, "waxed_cut_copper")
        put(6, 7, 12, "chiseled_tuff_bricks")
        put(6, 5, 12, "waxed_weathered_cut_copper")
        for x in (4, 8):
            put(x, 5, 12, "lantern[hanging=true]")
    for x in range(3, 10):
        put(x, 2, 6, "dark_oak_planks" if x not in (3, 9) else "chiseled_stone_bricks")
    put(*SCALE, "elementalwands:counting_scale[facing=north,shards=" + ("4" if whole else "0") + "]")
    # Open iron coffers, with upright, displaced lids. One drawer under the back shelf has a loot roll.
    for x in (3, 9):
        put(x, 2, 3, "cauldron")
        put(x, 3, 2, "spruce_trapdoor[facing=north,open=true,half=bottom]")
        put(x, 2, 2, "dark_oak_planks")
    put(*CASHBOX, "barrel[facing=south]")
    put(9, 2, 4, "bookshelf")
    if whole:
        for x, z in ((3, 6), (9, 6), (9, 4)):
            put(x, 3, z, "lantern")
        put(7, 3, 6, "potted_lily_of_the_valley")
        for x in (2, 10):
            for z in (2, 5, 7, 10):
                put(x, 2, z, "bookshelf")
                put(x, 3, z, "dark_oak_slab")
    return cells


def template(cells):
    palette, states, entries = [], {}, []
    for y in range(SIZE[1]):
        for z in range(SIZE[2]):
            for x in range(SIZE[0]):
                pos = (x, y, z)
                # Clear the interior, sky over the doorstep and roof envelope. Leave the verge intact.
                if pos not in cells and not (1 <= x <= 11 and 1 <= z <= 11 and y >= 2
                                             or 4 <= x <= 8 and 12 <= z <= 13 and y >= 2):
                    continue
                state = cells.get(pos, AIR)
                if state not in states:
                    states[state] = len(palette)
                    palette.append(_palette_entry(state))
                entry = {"pos": (9, (3, pos)), "state": (3, states[state])}
                if pos == CASHBOX:
                    entry["nbt"] = (10, {"id": (8, "minecraft:barrel"),
                                         "LootTable": (8, "elementalwands:chests/counting_house")})
                entries.append(entry)
    root = {"DataVersion": (3, DATA_VERSION), "size": (9, (3, SIZE)), "palette": (9, (10, palette)),
            "blocks": (9, (10, entries)), "entities": (9, (10, []))}
    data = bytearray(gzip.compress(b"\x0a\0\0" + _payload(10, root), compresslevel=9, mtime=0))
    data[9] = 255
    return bytes(data)


def scale_model(n):
    # A bronze post, stepped brass beam, suspended dishes and four turquoise splinters.
    boxes = []

    def box(a, b, material):
        boxes.append({"from": a, "to": b, "faces": {face: {"texture": "#" + material}
                      for face in ("up", "down", "north", "south", "east", "west")}})

    box([4, 0, 4], [12, 1, 12], "base")
    box([6, 1, 6], [10, 2, 10], "brass")
    box([7, 2, 7], [9, 13, 9], "post")
    box([7, 12, 7], [9, 14, 9], "brass")
    for left in (True, False):
        x = 3.5 if left else 12.5
        level = 11 + (4 - n) * (0.5 if left else -0.5)
        for step in range(3):
            start = (x if left else 8) + step * 1.5
            y = 11 + (level - 11) * ((2 - step if left else step) / 2)
            box([start, y, 7.5], [start + 1.5, y + 1, 8.5], "brass")
        bottom = level - 6
        for z in (5.5, 10):
            box([x - .35, bottom + 1, z], [x + .35, level, z + .5], "post")
        box([x - .5, level - .5, 5.5], [x + .5, level + .5, 10.5], "brass")
        box([x - 3, bottom, 5], [x + 3, bottom + .75, 11], "brass")
        for z in (5, 10.5):
            box([x - 3, bottom + .75, z], [x + 3, bottom + 1.25, z + .5], "post")
        if left:
            for j in range(n):
                sx, sz = x - 1.7 + (j % 2) * 2, 6.6 + (j // 2) * 2.1
                box([sx, bottom + .75, sz], [sx + 1.3, bottom + 2.4, sz + 1.2], "shard")
                box([sx + .3, bottom + 2.4, sz + .3], [sx + 1, bottom + 2.9, sz + .9], "glint")
        else:
            box([x - 1.1, bottom + .75, 7], [x + 1.1, bottom + 2.5, 9], "base")
    return {"textures": {"particle": "minecraft:block/cut_copper", "post": "minecraft:block/cut_copper",
                         "brass": "minecraft:block/gold_block", "base": "minecraft:block/polished_deepslate",
                         "shard": "minecraft:block/prismarine", "glint": "minecraft:block/diamond_block"},
            "elements": boxes}


def json_bytes(value):
    return (json.dumps(value, separators=(",", ":")) + "\n").encode()


def files():
    ruin, whole = layout(False), layout(True)
    assert all(whole[p] == s for p, s in ruin.items() if p != SCALE)
    assert all((DOORSTEP[0], y, DOORSTEP[2]) not in whole for y in range(2, SIZE[1]))
    # Hang the porch lamps only after their copper beam is in place. The scale keeps its own state.
    def course(row):
        (x, y, z), state = row
        return (state == "minecraft:lantern[hanging=true]", y, z, x)

    repairs = [[x, y, z, state] for (x, y, z), state in sorted(whole.items(), key=course) if (x, y, z) != SCALE]
    # Every orientation must stay inside the start chunk. Progress is saved together with that chunk.
    assert all(abs(x - 6) <= 7 and abs(z - 7) <= 7 for x, y, z, _ in repairs)
    assert all(whole[x, y + 1, z] == "minecraft:waxed_cut_copper"
               for x, y, z, state in repairs if state == "minecraft:lantern[hanging=true]")
    result = {DATA / "structure/counting_house.nbt": template(ruin),
              DATA / "counting/repairs.json": json_bytes(repairs)}
    variants = {}
    for n in range(5):
        name = f"counting_scale_{n}"
        result[ASSETS / f"models/block/{name}.json"] = json_bytes(scale_model(n))
        for turn, direction in enumerate(("north", "east", "south", "west")):
            variants[f"facing={direction},shards={n}"] = {"model": "elementalwands:block/" + name, "y": turn * 90}
    result[ASSETS / "blockstates/counting_scale.json"] = json_bytes({"variants": variants})
    return result


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    for name in ("install", "check", "preview"):
        parser.add_argument("--" + name, action="store_true")
    args = parser.parse_args()
    for path, data in files().items():
        if args.check and (not path.exists() or path.read_bytes() != data):
            raise SystemExit(f"Stale counting house asset: {path}")
        if args.install:
            path.parent.mkdir(parents=True, exist_ok=True)
            path.write_bytes(data)
    if args.preview:
        from review import render
        render(layout, scale_model, PREVIEW)
    print("Counting house layout and scale verified.")


if __name__ == "__main__":
    main()
