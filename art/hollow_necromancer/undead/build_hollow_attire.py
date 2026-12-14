"""Weave the Hollows' clothing swatches. The shared eye glow lives on the Mourner shroud. Minecraft provides the bones."""
import argparse
from pathlib import Path
from PIL import Image

OUT = Path(__file__).resolve().parents[3] / 'src/main/resources/assets/elementalwands/textures/entity/hollow_attire.png'

# Four columns of 48 x 20 patches, in the same order as HollowAttire.Fabric.
SWATCHES = (
    ('25252b', '313139', '393842', '46464c'),  # tarnished iron
    ('464650', '55545a', '626065', '767274'),
    ('734328', '9c6037', 'b97e48', 'd69e5e'),  # buckles
    ('291e20', '412d29', '55382d', '674635'),  # worn hide
    ('532425', '782d24', '933f2c', 'ac5433'),  # rust sash
    ('341d25', '4d2425', '662822', '7e3629'),
    ('45295f', '603e81', '75518e', '9068a7'),  # archer scarf
    ('231c30', '30243f', '3d2b51', '4d3763'),
    ('775990', '8868a3', '9979b0', 'b391c0'),
    ('624737', '765a44', '8b694b', 'a8835c'),
    ('263023', '39482b', '536338', '647742'),  # burial moss
    ('465831', '657835', '849647', 'a4aa5e'),
    ('aea596', 'c7bcab', 'd6cebd', 'ede1c9'),
    ('252027', '2f2529', '372c30', '3c3135'),
    ('0b0a12', '0e0c14', '0e0c14', '15121d'),
)


def paint():
    atlas = Image.new('RGBA', (256, 128))
    for i, colors in enumerate(SWATCHES):
        for y in range(20):
            for x in range(48):
                u, v = i % 4 * 48 + x, i // 4 * 20 + y
                fleck = (x * 37 + y * 13 + x * y * 5 + i * 3 + (x // 2) * 7) % 29
                tone = 0 if fleck < 3 else 1 if fleck < 14 else 2 if fleck < 26 else 3
                atlas.putpixel((u, v), (*bytes.fromhex(colors[tone]), 255))
    return atlas


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--check', action='store_true')
    if parser.parse_args().check:
        with Image.open(OUT) as stored:
            atlas = paint()
            if stored.size != atlas.size or stored.convert('RGBA').tobytes() != atlas.tobytes():
                raise SystemExit(f'Stale Hollow clothing in {OUT}')
        print('Hollow clothing verified')
    else:
        paint().save(OUT)
