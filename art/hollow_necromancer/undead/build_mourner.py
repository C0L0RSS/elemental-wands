"""Author the Mourner's shroud and howl effects. Minecraft supplies the body, skin and lily.

Run without arguments to install the cloth atlas or with --check to verify it.
The rectangles below are the unfolded *clothing* parts in MournerRenderer.Shroud.
"""
import argparse
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parents[3]
CLOTH = ROOT / "src/main/resources/assets/elementalwands/textures/entity/mourner_shroud.png"
LINEN = ["#25272c", "#39373c", "#4a464c", "#5c5658", "#6c6563", "#817771"]
THREAD = dict(zip("012345", LINEN))
THREAD.update(s="#57756c", g="#8ca790", p="#ecedd4", q="#c5d5ba", b="#6b4b32", t="#a87845")


def weave():
    cloth = Image.new("RGBA", (64, 32))

    def panel(x, y, width, height, tone):
        for v in range(height):
            for u in range(width):
                fleck = ((x + u) * 17 + (y + v) * 7 + u // 2 * 3) % 23
                level = tone + (1 if fleck < 2 else -1 if fleck < 5 else 0)
                cloth.paste(LINEN[level], (x + u, y + v, x + u + 1, y + v + 1))

    def stitch(x, y, rows):
        for v, row in enumerate(rows):
            for u, token in enumerate(row):
                if token == " ":
                    continue
                cloth.paste(THREAD[token] if token != "." else (0, 0, 0, 0),
                            (x + u, y + v, x + u + 1, y + v + 1))

    # Frame the face without painting over the skull or eyes.
    panel(8, 0, 8, 8, 4)
    panel(0, 8, 32, 8, 3)
    stitch(8, 8, ["32212223", "2......2", "1......2", "1......1",
                  "1......1", "2......1", "2......2", "1......2"])
    for x in (0, 16, 24):
        stitch(x, 8, ["22  2  2", "        ", "        ", "        ",
                      "        ", "       2", "2  22   ", "12212121"])

    # Open front and rope belt. The back carries the lily seen on approach.
    panel(4, 16, 8, 4, 2)
    panel(0, 20, 24, 12, 3)
    stitch(4, 20, ["22111122", "  1..1  ", " 1....1 ", " 1....1 ", "31....13", " 1....1 ",
                   "  1..1  ", "  1..1  ", "  2112  ", "  2  2  ", "bbbttbbb", "  bt  22"])
    stitch(16, 20, ["11221122", "  sgg   ", " s   g  ", " s  ppp ", " s   q  ", " sgp    ",
                    " sppp   ", "gs    s ", " gssgg  ", " s      ", "bbbbbbbb", "221  122"])
    for x in (0, 12):
        stitch(x, 30, ["bbbt", "2122"])
    for x, h in ((24, 7), (32, 6)):
        panel(x + 2, 16, 4, 2, 3)
        panel(x, 18, 8, h, 3 if x == 24 else 2)
        stitch(x, 16 + h, ["12122212", " 1.11 12" if x == 32 else "34343343"])
    # A recessed lining behind the chin, shaded toward the corners of the mouth.
    cloth.paste("#1c1925", (40, 16, 64, 24))
    cloth.paste("#0d0b18", (45, 20, 51, 23))
    cloth.paste("#18223a", (47, 21, 49, 22))
    # One emissive sprite for each eye. Keep the blue halo translucent over the socket.
    cloth.paste((20, 125, 255, 94), (42, 25, 52, 31))
    cloth.paste("#15baff", (43, 26, 51, 30))
    cloth.paste("#a9ffff", (45, 27, 49, 29))
    return cloth


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--check", action="store_true")
    args = parser.parse_args()
    cloth = weave()
    if args.check:
        with Image.open(CLOTH) as installed:
            if installed.size != cloth.size or installed.convert("RGBA").tobytes() != cloth.tobytes():
                raise SystemExit(f"Stale Mourner shroud: {CLOTH}")
        print("Mourner shroud verified")
    else:
        cloth.save(CLOTH)
        print(f"Installed {CLOTH}")
