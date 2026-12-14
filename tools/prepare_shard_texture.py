#!/usr/bin/env python3
"""Export the 16-pixel shard sprite and optionally a nearest-neighbor review sheet."""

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
    if args.check:
        if not TEXTURE.exists() or TEXTURE.read_bytes() != image:
            raise SystemExit("Shard texture differs. Run tools/prepare_shard_texture.py to regenerate it.")
    else:
        TEXTURE.parent.mkdir(parents=True, exist_ok=True)
        TEXTURE.write_bytes(image)
    if args.preview:
        review()


if __name__ == "__main__":
    main()
