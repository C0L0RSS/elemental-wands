#!/usr/bin/env python3
"""Export the shard item, Stone inlays and activation sparkles."""

import argparse
import struct
import zlib
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
TEXTURE = ROOT / "src/main/resources/assets/elementalwands/textures/item/shard.png"
PREVIEW = ROOT / ".local-previews/world/shards/shard-pixel-art.png"

# A chipped, glassy shard. The warm facet and cool base keep it distinct from amethyst.
SPRITE = (
    "................",
    "..........o.....",
    ".........oho....",
    "........ohwo....",
    ".......ohhhlo...",
    "......ohhhclo...",
    ".....ohwhcclo...",
    ".....ohtycclo...",
    "....ohtytclo....",
    "...ohhytcllo....",
    "...otytcllo.....",
    "..otyclloo......",
    "..otcllo........",
    "..olloo.........",
    "...oo...........",
    "................",
)

COLORS = {
    ".": (0, 0, 0, 0),
    "o": (38, 37, 54, 255),
    "l": (73, 81, 105, 255),
    "c": (103, 158, 170, 255),
    "t": (154, 200, 190, 255),
    "h": (221, 228, 190, 255),
    "y": (224, 180, 113, 255),
    "w": (255, 249, 215, 255),
}


# Side faces span half a tile. Alternate narrow bevels and broad glint faces.
# Caps use both halves together. Keep the bright inclusions chunky at spell distance.
MINERAL = {
    "s": "343047", "p": "59435a", "v": "7d5460", "c": "a35335",
    "r": "ce6636", "o": "ee8e38", "g": "ffbc4c", "y": "ffe686",
    "w": "fffade", "h": "ffffff", "b": "254461", "l": "33688c",
    "d": "358e9f", "a": "47c8c1", "m": "84f3dc", "i": "ccfff7",
    "1": "434156", "2": "59576a", "3": "706d79", "4": "8b8688",
    "5": "a8a199", "6": "c6bca7", "7": "e3d5ba",
}
ROOT_TILE = (
    "poggywwycyyyggoc",
    "poggyyygcyygogoc",
    "vcoggygocoggoorc",
    "vrcoggorvrogorcv",
    "pvcrroocpvcorrvs",
    "pvccrooovvcroovp",
    "pcorrcogywyrcvvp",
    "coygcvrrgwyrcvco",
    "gygcvsppvgrcvcyy",
    "orpvsspprrcvcogc",
    "cvpsppvrcpvrogcv",
    "vpspvcrcpsvyocvp",
    "pspvrogvpprogvpp",
    "ssppcgvppvrcvpps",
    "sspppvppppvvppss",
    "sspvspssppvppsss",
)
AMBER = (
    "ywwhhygywywwwgyg",
    "ywhyggogywwyggoo",
    "ywyggorgywyggoro",
    "ywygorryyygoorrc",
    "gwygoorgyygoorcc",
    "gyygoorywygooocg",
    "gyygoogyhwgoogyw",
    "gygoogywhhyogywy",
    "gygowwgyhwggywyc",
    "gggyygogygooygoc",
    "gywygoogygoogooc",
    "ywygoogygooorcco",
    "gyggogywgorrcpro",
    "ggoggyyogrrcpcro",
    "ogogygoorrcppcro",
    "oooggooorrccpcrr",
)
ICE = (
    "iiwhhmamiiiwhwmi",
    "mihhimamihhhhimd",
    "aimimmamiwhimmaa",
    "aimmmdamihimaadl",
    "dmimddamhimadddl",
    "dmimddamhimdldlb",
    "diimdlamiimdllda",
    "dimdlamiiimmddmi",
    "amdlaimidamdamim",
    "mdlaimmdlammimdl",
    "dlammaddlaimmddb",
    "laimmddlammdddlb",
    "limaddlammdlddlb",
    "dmaddllammdlldbb",
    "aaddlllamdlllbbb",
    "ddlllblddllbbbbb",
)
SLATE = (
    "6676655466665556",
    "5655544455444455",
    "5444344545555544",
    "4355545454433444",
    "3444334443333343",
    "3343332233222333",
    "4433322344344334",
    "4444423444344444",
    "5545434444555555",
    "55444345555g6544",
    "4443344555go4434",
    "3323445544o43333",
    "2336544333333232",
    "3255433222222233",
    "3333222223333322",
    "2222112222222112",
)
SPARK = (
    ".......ee.......",
    ".......ee.......",
    ".......tt.......",
    ".......tt.......",
    "......ette......",
    "......twwt......",
    "....etwwwwte....",
    "eetttwwwwwwtttee",
    "eetttwwwwwwtttee",
    "....etwwwwte....",
    "......twwt......",
    "......ette......",
    ".......tt.......",
    ".......tt.......",
    ".......ee.......",
    ".......ee.......",
)


def effects():
    textures = TEXTURE.parents[1]
    for tile in (ROOT_TILE, AMBER, ICE, SLATE, SPARK):
        assert len(tile) == 16 and all(len(row) == 16 for row in tile)
    palette = {key: bytes.fromhex(rgb + "ff") for key, rgb in MINERAL.items()}
    atlas = [a + b for row in ((ROOT_TILE, AMBER), (ICE, SLATE)) for a, b in zip(*row)]
    yield textures / "misc/shard_inlay.png", png([b"".join(palette[p] for p in line) for line in atlas], 32)
    for name, rim, light in (("amber", "ffac43", "ffe780"), ("ice", "45c3ce", "adfff3")):
        colors = {".": bytes(4), "e": bytes.fromhex(rim + "cf"),
                  "t": bytes.fromhex(light + "ff"), "w": bytes.fromhex("ffffffff")}
        yield textures / "particle/shard" / (name + ".png"), png(
            [b"".join(colors[p] for p in line) for line in SPARK], 16)


def chunk(kind, data):
    return struct.pack(">I", len(data)) + kind + data + struct.pack(">I", zlib.crc32(kind + data))


def png(rows, width):
    height = len(rows)
    scanlines = b"".join(b"\0" + row for row in rows)
    # Stored deflate blocks make the runtime texture byte-stable across zlib versions.
    return (b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", width, height, 8, 6, 0, 0, 0))
            + chunk(b"IDAT", zlib.compress(scanlines, level=0)) + chunk(b"IEND", b""))


def review():
    panels = ((42, 39, 47, 255), (144, 132, 115, 255), (208, 202, 181, 255))
    size = 128
    rows = []
    for y in range(size):
        row = bytearray()
        for background in panels:
            for x in range(size):
                sx, sy = (x - 16) // 6, (y - 16) // 6
                texel = SPRITE[sy][sx] if 0 <= sx < 16 and 0 <= sy < 16 else "."
                color = COLORS[texel] if texel != "." else background
                row.extend(color)
        rows.append(bytes(row))
    PREVIEW.parent.mkdir(parents=True, exist_ok=True)
    PREVIEW.write_bytes(png(rows, size * len(panels)))
    print(PREVIEW)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--check", action="store_true")
    parser.add_argument("--preview", action="store_true")
    args = parser.parse_args()
    assert len(SPRITE) == 16 and all(len(row) == 16 for row in SPRITE)
    image = png([bytes(channel for pixel in row for channel in COLORS[pixel]) for row in SPRITE], 16)
    for path, expected in [(TEXTURE, image), *effects()]:
        if args.check:
            if not path.exists() or path.read_bytes() != expected:
                raise SystemExit(f"{path.name} differs. Run tools/prepare_shard_texture.py to regenerate it.")
        else:
            path.parent.mkdir(parents=True, exist_ok=True)
            path.write_bytes(expected)
    if args.preview:
        review()


if __name__ == "__main__":
    main()
