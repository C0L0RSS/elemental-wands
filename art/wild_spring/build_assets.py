"""Build the wellhead and three cluster stages from native-grid colors and cuboids."""

import argparse
import json
import struct
import zlib
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
ASSETS = ROOT / "src/main/resources/assets/elementalwands"
STONE = "minecraft:block/polished_andesite"
BRICK = "minecraft:block/chiseled_stone_bricks"
GILT = "elementalwands:block/spring_gilt"
WATER = "elementalwands:block/spring_light"
CRYSTAL = "elementalwands:block/spring_crystal"


def png(rows, palette):
    assert len(rows) and len(rows) % 16 == 0 and all(len(row) == 16 for row in rows)

    def chunk(kind, data):
        return struct.pack(">I", len(data)) + kind + data + struct.pack(">I", zlib.crc32(kind + data))

    pixels = b"".join(b"\x00" + b"".join(bytes.fromhex(palette[pixel]) for pixel in row) for row in rows)
    return (b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", 16, len(rows), 8, 2, 0, 0, 0))
            + chunk(b"IDAT", zlib.compress(pixels, level=0)) + chunk(b"IEND", b""))


def ripples(water):
    """One soft ring spreads out from the upwelling, then the surface rests."""
    frames = []
    glint = dict(zip("TSML", "SMAH"))
    for radius in range(12):
        for z, row in enumerate(water):
            frame = list(row)
            for x, pixel in enumerate(row):
                distance2 = (2 * x - 15) ** 2 + (2 * z - 15) ** 2
                if (2 * radius - 1) ** 2 <= distance2 < (2 * radius + 1) ** 2:
                    frame[x] = glint[pixel]
            frames.append("".join(frame))
    return frames


def box(lower, upper, material, *, top=None, light=0):
    x0, y0, z0 = lower
    x1, y1, z1 = upper
    faces = {
        "north": [x0, 16 - y1, x1, 16 - y0],
        "south": [x0, 16 - y1, x1, 16 - y0],
        "west": [z0, 16 - y1, z1, 16 - y0],
        "east": [z0, 16 - y1, z1, 16 - y0],
        "up": [x0, z0, x1, z1],
        "down": [x0, z0, x1, z1],
    }
    return {"from": lower, "to": upper, "light_emission": light, "faces": {
        side: {"uv": uv, "texture": "#" + material} for side, uv in faces.items()
    } | ({"up": {"uv": [0, 0, 16, 16], "texture": "#" + top}} if top else {})}


def wellhead():
    elements = [
        box([0, 0, 0], [16, 2, 16], "stone"),
        box([1, 2, 1], [15, 6, 15], "brick"),
        box([0, 6, 0], [16, 8, 16], "stone"),
        box([3, 8, 3], [13, 9, 13], "light", top="light", light=6),
        box([0, 8, 0], [16, 11, 3], "stone"),
        box([0, 8, 13], [16, 11, 16], "stone"),
        box([0, 8, 3], [3, 11, 13], "stone"),
        box([13, 8, 3], [16, 11, 13], "stone"),
        box([6, 7, -.125], [10, 11.125, 1], "gilt"),
        box([6, 7, 15], [10, 11.125, 16.125], "gilt"),
        box([-.125, 7, 6], [1, 11.125, 10], "gilt"),
        box([15, 7, 6], [16.125, 11.125, 10], "gilt"),
    ]
    return {"textures": {"particle": STONE, "stone": STONE, "brick": BRICK, "gilt": GILT, "light": WATER},
            "elements": elements}


def cluster(stage):
    # The sprout gains side crystals, then three small stepped facets catch light at different heights.
    width = 3 if stage == 2 else 2
    height = (2, 6, 10)[stage]
    radius = stage + 3
    elements = [
        box([8 - radius, 0, 8 - radius], [8 + radius, 1, 8 + radius], "stone"),
        box([8 - width, 1, 8 - width], [8 + width, height - 1 if stage else height, 8 + width], "crystal"),
    ]
    if stage:
        elements.extend([
            box([9 - width, height - 1, 9 - width], [7 + width, height, 7 + width], "crystal", light=2),
            box([4, 1, 8], [6, height - 3, 11], "crystal"),
            box([10, 1, 6], [12, height - 2, 8], "crystal"),
        ])
    if stage == 2:
        elements.extend([
            box([3, 1, 5], [5, 4, 7], "crystal"),
            box([8, 1, 10], [11, 5, 13], "crystal"),
            box([9, 5, 11], [10, 6, 12], "crystal", light=1),
        ])
    return {"textures": {"particle": CRYSTAL, "crystal": CRYSTAL, "stone": STONE}, "elements": elements}


def write_assets(check):
    outputs = {}

    def model(path, data):
        if "elements" in data:
            header = json.dumps(data["textures"])
            parts = ",\n".join("    " + json.dumps(element) for element in data["elements"])
            text = '{\n  "textures": ' + header + ',\n  "elements": [\n' + parts + '\n  ]\n}'
        else:
            text = json.dumps(data, indent=2)
        outputs[path + ".json"] = (text + "\n").encode()

    model("blockstates/spring_wellhead", {"variants": {"": {"model": "elementalwands:block/spring_wellhead"}}})
    model("models/block/spring_wellhead", wellhead())
    model("blockstates/spring_shard_cluster", {"variants": {
        f"stage={stage}": {"model": f"elementalwands:block/spring_shard_cluster_{stage}"} for stage in range(3)
    }})
    for stage in range(3):
        model(f"models/block/spring_shard_cluster_{stage}", cluster(stage))

    outputs["textures/block/spring_light.png.mcmeta"] = b'{"animation":{"frametime":4,"interpolate":true}}\n'
    outputs["textures/block/spring_light.png"] = png(ripples("""
TTSSTTTTTSTTTSTT
TSSTTSSSTTTSSSTT
TTTTTSTTTTSSTTTT
STTTTTTMMMMTTTTS
TTTTMMMMTLLLMTTT
TTTMMTTLLMTMMTTT
TTMMLTMMTLLTMMTT
TMMMLMLLLLTMMMTS
TTMMTMLLLMMLMTTT
TTTMMLTMMTLLMTTS
STTTMMMLLLMLMTTT
TSTTTTMMMMMMTTTS
TTTTSTTTTTTTTSTT
TTSSSTTSSSTTSTTT
TSTTTTSTTTTTTTSS
TTTSTTTTSTTTTTST
""".split()), {"T": "447c76", "S": "55918a", "M": "74afa0", "A": "92c8b0", "L": "c2dbb3", "H": "dfecc9"})
    outputs["textures/block/spring_crystal.png"] = png("""
LLLMMMGGGMMMLLLM
LLMMMGGGGMMMMLLL
LLMMGGGMMMMMMMLL
LMMGGGMMMLLMMMLL
MMGGGMMMLLLMMMLL
MMGGMMMMLLMMMMLM
MGGMMMMLLLMMMGMM
GGMMMMLLMMMMGGMM
GMMMMLLLMMMGGGMM
MMMMMLLMMMGGGMMM
MMMMLLMMMGGGMMML
MMMLLMMMGGGMMMLL
MMMLMMMGGGMMMLLL
MMLMMMGGGMMMLLLM
MLMMMGGGMMMLLLMM
MMMMGGGMMMLLLMMM
""".split(), {"G": "538c88", "M": "88bab0", "L": "cee2cb"})
    outputs["textures/block/spring_gilt.png"] = png("""
DDDDDDDDDDDDDDDD
DGMMGMMGMMGMMGGD
DMMGMMGMMGMMGMLD
DMMMGMMGMMGMMMLD
DMGMMGMMGMMGMMGD
DMMGMMGMMGMMGMLD
DMMMGMGGMMGMMGLD
DMGMLMLLGMMGMMGD
DMMGMLLMGGMMGMLD
DMMMGMGGMMGMMGLD
DMGMMGMMGMMGMMGD
DMMGMMGMMGMMGMLD
DMMMGMMGMMGMMMLD
DMGMMGMMGMMGMMGD
DGMLLMLLMLLMLLGD
DDDDDDDDDDDDDDDD
""".split(), {"D": "554941", "G": "806c4f", "M": "ad9369", "L": "ccb18a"})
    for name, data in outputs.items():
        path = ASSETS / name
        if check:
            if not path.is_file() or path.read_bytes() != data:
                raise SystemExit(f"Asset differs from source: {name}")
        else:
            path.parent.mkdir(parents=True, exist_ok=True)
            path.write_bytes(data)
    print(f"Wild-magic spring assets {'match' if check else 'written'} ({len(outputs)} files)")


if __name__ == "__main__":
    args = argparse.ArgumentParser()
    args.add_argument("--check", action="store_true")
    write_assets(args.parse_args().check)
