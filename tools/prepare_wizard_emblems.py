"""Wizard emblems: the small element badge at the end of the line over a wizard's name
(client/WizardNameplate). Each emblem is one glyph of the elementalwands:wizard_emblems
font, 8 by 8 pixels, drawn in its element's own colours so the text style leaves it
untinted. The base colour of each is the element's HUD accent.

python3 tools/prepare_wizard_emblems.py          writes the font texture
python3 tools/prepare_wizard_emblems.py --check  verifies it
"""
import argparse
import sys
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parents[1]
OUT = ROOT / 'src/main/resources/assets/elementalwands/textures/font/wizard_emblems.png'
CELL = 8

# In font order: the glyphs are U+E000 to U+E004 in assets/elementalwands/font/wizard_emblems.json.
# '.' is empty; 1 is the highlight, 2 the element's accent, 3 its shade, 4 its deepest shade.
EMBLEMS = [
    ('fire', ('FFE9A0', 'F6A43E', 'E0612C', 'A8341F'), [
        '...3....',
        '..32....',
        '..322.3.',
        '.32123..',
        '3211223.',
        '3211123.',
        '3211123.',
        '.33333..',
    ]),
    ('wind', ('FFFFFF', 'EEEDE7', 'B9D6DE', '8FB4C0'), [
        '....22..',
        '...2..3.',
        '......3.',
        '111112..',
        '........',
        '1111112.',
        '.......3',
        '.....33.',
    ]),
    ('stone', ('E6ECEA', 'BCC7C3', '8E9B97', '66726F'), [
        '........',
        '..1122..',
        '.112223.',
        '1122333.',
        '1222334.',
        '2223344.',
        '.233444.',
        '..4444..',
    ]),
    ('nature', ('C4F2A0', '7FD36B', '4F9E45', '7A5A33'), [
        '.....222',
        '...22112',
        '..21131.',
        '.211312.',
        '.21312..',
        '.2312...',
        '.322....',
        '4.......',
    ]),
    ('space', ('FFFFFF', 'B29DFF', '8366E8', '5B43B8'), [
        '...2....',
        '...2..1.',
        '..212...',
        '2211122.',
        '..212...',
        '...2....',
        '...2....',
        '........',
    ]),
]


def build():
    image = Image.new('RGBA', (CELL * len(EMBLEMS), CELL), (0, 0, 0, 0))
    for index, (_, palette, rows) in enumerate(EMBLEMS):
        assert len(rows) == CELL and all(len(row) == CELL for row in rows)
        for y, row in enumerate(rows):
            for x, mark in enumerate(row):
                if mark == '.':
                    continue
                rgb = palette[int(mark) - 1]
                image.putpixel((index * CELL + x, y), (int(rgb[0:2], 16), int(rgb[2:4], 16), int(rgb[4:6], 16), 255))
    return image


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('--check', action='store_true')
    args = parser.parse_args()
    image = build()
    if args.check:
        if not OUT.exists() or Image.open(OUT).convert('RGBA').tobytes() != image.tobytes():
            sys.exit(f'{OUT.relative_to(ROOT)} differs from tools/prepare_wizard_emblems.py')
        print('Wizard emblems verified')
        return
    OUT.parent.mkdir(parents=True, exist_ok=True)
    image.save(OUT)
    print(f'Wrote {OUT.relative_to(ROOT)}')


if __name__ == '__main__':
    main()
