"""Spell icons: the picture of each spell in the HUD slots and the hub (client/SpellIcons).

They follow the element emblems over a wizard's name (tools/prepare_wizard_emblems.py):
16 by 16 pixels, a few soft tones stepped from the element's HUD accent, no dark outline
and no pure black. Each spell has its own texture, textures/gui/ability/<spell id>.png.

python3 tools/prepare_spell_icons.py                  writes the textures
python3 tools/prepare_spell_icons.py --check          verifies them
python3 tools/prepare_spell_icons.py --sheet <file>   also writes an enlarged review sheet
"""
import argparse
import sys
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parents[1]
OUT = ROOT / 'src/main/resources/assets/elementalwands/textures/gui/ability'
CELL = 16

# The first four Fire tones are the Fire emblem's: highlight, HUD accent, shade, deepest shade.
# a, b and c are warm cinder rock (the meteor and the Flashover ember); m and n are wand wood.
FIRE = {
    '1': 'FFE9A0', '2': 'F6A43E', '3': 'E0612C', '4': 'A8341F',
    'a': 'B58A76', 'b': '8C6256', 'c': '6A4840',
    'm': 'E6CC9A', 'n': 'A9805A',
}

# Wind, Stone, Nature and Space start from their emblems' four tones the same way.
WIND = {'1': 'FFFFFF', '2': 'EEEDE7', '3': 'B9D6DE', '4': '8FB4C0'}
STONE = {'1': 'E6ECEA', '2': 'BCC7C3', '3': '8E9B97', '4': '66726F'}
# 4 is bark. p and q are petal pink, v is violet, y is pollen gold and w is cream.
NATURE = {
    '1': 'C4F2A0', '2': '7FD36B', '3': '4F9E45', '4': '7A5A33',
    'p': 'F27FB2', 'q': 'FFB3D1', 'v': 'A974E0', 'y': 'FFD86B', 'w': 'FFF3C4',
}
# d and e are the void, c is cold cyan and m is magenta; b and r are Hollow Purple's blue and red.
SPACE = {
    '1': 'FFFFFF', '2': 'B29DFF', '3': '8366E8', '4': '5B43B8',
    'd': '2F2552', 'e': '453A7A', 'c': '8FE6F0', 'm': 'F291D6', 'b': '7FB2FF', 'r': 'FF8496',
}

# '.' is empty. Keys are the stable spell IDs in data/WandSpells.
ICONS = {
    # Fireball: a round ball of flame travelling up and to the right, its tail behind it.
    'inferno_wave': (FIRE, [
        '................',
        '.........3333...',
        '.......33222233.',
        '..3...3222111223',
        '..33.32221111123',
        '...3332211111123',
        '...3222211111223',
        '..33222221112223',
        '.332223222222233',
        '.3223.332222333.',
        '3223...333333...',
        '323...323.......',
        '33...323........',
        '3....33.........',
        '.....3..........',
        '................',
    ]),
    # Dragon's Pyre: a wall of flame standing on the ground it burns across.
    'dragons_pyre': (FIRE, [
        '................',
        '.......3........',
        '.......33.......',
        '..3...3223...3..',
        '..33..3223..33..',
        '.3223.32123.323.',
        '.3223322123.3223',
        '3221332112333223',
        '3221232111232123',
        '3211222111222113',
        '3211121111211113',
        '.33333333333333.',
        '4444444444444444',
        '.44.4444.444.44.',
        '................',
        '................',
    ]),
    # Meteor: a cinder rock falling down and to the right under its own fire.
    'meteor': (FIRE, [
        '3...............',
        '33...3..........',
        '.323.33.........',
        '.3223.323.......',
        '..32233223......',
        '..332222223.....',
        '...32211222333..',
        '....3221112aaa3.',
        '....32211aaaabb3',
        '.....321aaabbbb3',
        '.....32aab2bbbbc',
        '......3aabb2bbcc',
        '......3abbb12bcc',
        '.......bbbbb2ccc',
        '.......bbbcbccc.',
        '........bcccc...',
    ]),
    # Flamethrower: a widening spray of flame out of the wand's tip.
    'flamethrower': (FIRE, [
        '................',
        '..............3.',
        '..........3..33.',
        '.........33.323.',
        '......3.3233223.',
        '.....33322222223',
        '....322221112223',
        '..m3222111111223',
        'aam2211111111123',
        'bbm2211111111223',
        '..m3222211112233',
        '....33322222333.',
        '.......333333...',
        '................',
        '................',
        '................',
    ]),
    # Fire Leap: the arc of the jump, coming down into its shockwave.
    'fire_hop': (FIRE, [
        '................',
        '....33333.......',
        '..332222233.....',
        '.32221112223....',
        '.32223332223....',
        '3223.....3223...',
        '323.......323...',
        '33........323...',
        '3.........323...',
        '........3322233.',
        '.........32223..',
        '..........323...',
        '...........3....',
        '.......3.3...3.3',
        '......3322112233',
        '.......33333333.',
    ]),
    # Flashover: a sticky ember about to go off.
    'flashover': (FIRE, [
        '................',
        '...........1....',
        '..........121.3.',
        '.....aaaa3.1....',
        '...aaabbbb3.....',
        '..aabbbbbbbb....',
        '..abbbb22bbbc...',
        '.aabbb2112bbbc..',
        '.abbb211112bcc..',
        '.abbbb2112bbcc..',
        '.abbbbb22bbbcc..',
        '..bbbbbbbbbcc...',
        '..bbbbbbbbccc...',
        '...bbbccccc.....',
        '.....cccc.......',
        '................',
    ]),
    # Sky Shear: a cutting crescent with the two behind it.
    'sky_shear': (WIND, [
        '................',
        '..33222233......',
        '.....3211123....',
        '.......3211123..',
        '..3333...321123.',
        '.....332..321123',
        '.......32..32113',
        '........32.32113',
        '.444.....3..3212',
        '...44....33.3212',
        '....44....3.323.',
        '.....4....3..33.',
        '.....44......3..',
        '......4.........',
        '................',
        '................',
    ]),
    # Waylay Dash: a gust's point with its streaks behind it.
    'waylay_dash': (WIND, [
        '................',
        '................',
        '........322.....',
        '.........3122...',
        '.443333...3112..',
        '...........3112.',
        '............3112',
        '44332222221..312',
        '..443322221..312',
        '............3112',
        '...........3112.',
        '..443333..3112..',
        '.........3122...',
        '........322.....',
        '................',
        '................',
    ]),
    # Zephyr Strike: the wings, over the ring of the landing.
    'zephyr_strike': (WIND, [
        '................',
        '32............23',
        '3113........3113',
        '.31123....32113.',
        '.311112..211113.',
        '..31112..21113..',
        '..32112..21123..',
        '...3212..2123...',
        '...3.32..23.3...',
        '.....3....3.....',
        '................',
        '................',
        '.....333333.....',
        '....32....23....',
        '.....333333.....',
        '................',
    ]),
    # Gale Daggers: the three daggers, ready.
    'gale_daggers': (WIND, [
        '.......1........',
        '......312.......',
        '......312.......',
        '..1...312...1...',
        '.312..312..312..',
        '.312..312..312..',
        '.312..312..312..',
        '.312..312..312..',
        '.312..312..312..',
        '.312.43334.312..',
        '.312...4...312..',
        '43334..4..43334.',
        '..4....3....4...',
        '..4.........4...',
        '..3.........3...',
        '................',
    ]),
    # Updraft: a rising gust off a cloud.
    'updraft': (WIND, [
        '.......11.......',
        '......3112......',
        '.....311122.....',
        '....31111223....',
        '...3331122333...',
        '......3112......',
        '..3...3112...3..',
        '.32...3112...23.',
        '.32...3112...23.',
        '..3...3112...3..',
        '......3112......',
        '..222.3112.222..',
        '.21112111121112.',
        '3111111111111123',
        '.33333333333333.',
        '................',
    ]),
    # Gathered Mass: stones drawn together into one load.
    'gathered_mass': (STONE, [
        '................',
        '.....11122......',
        '....1112223.....',
        '...111222233....',
        '...112222333....',
        '...122223334....',
        '....2233344.....',
        '.112..444..112..',
        '11223.....11223.',
        '12233....112233.',
        '2233412..122334.',
        '.3344123.223344.',
        '..44.234..3444..',
        '......4.........',
        '................',
        '................',
    ]),
    # Stone Wall: courses of stone blocks.
    'stone_wall': (STONE, [
        '................',
        '................',
        '.11224112241122.',
        '.22334223342233.',
        '.44444444444444.',
        '.12411224112241.',
        '.23422334223342.',
        '.44444444444444.',
        '.11224112241122.',
        '.22334223342233.',
        '.44444444444444.',
        '.12411224112241.',
        '.23422334223342.',
        '.44444444444444.',
        '................',
        '................',
    ]),
    # Titan Dome: a dome of stone plates on the ground.
    'titan_dome': (STONE, [
        '................',
        '................',
        '................',
        '......1122......',
        '....11142223....',
        '...1112422233...',
        '..111224222333..',
        '..444444444444..',
        '.11224222422334.',
        '.12224222423334.',
        '.22224222423334.',
        '.44444444444444.',
        '.22422224223343.',
        '4444444444444444',
        '................',
        '................',
    ]),
    # Faultline: spikes breaking out of the ground, each taller than the last.
    'faultline': (STONE, [
        '................',
        '............1...',
        '...........123..',
        '...........123..',
        '...........124..',
        '......1...11234.',
        '.....123..12234.',
        '.....123..12334.',
        '.....124..12344.',
        '.1..112341122344',
        '123.122341222344',
        '124.123441223444',
        '1234223442233444',
        '4444444444444444',
        '.44.444.4444.44.',
        '................',
    ]),
    # Juggernaut: a mass of stone driving forward.
    'stone_charge': (STONE, [
        '................',
        '................',
        '.......1111.....',
        '......111122....',
        '.44...1112222...',
        '......11122222..',
        '.....1112222233.',
        '4444.11222223334',
        '.....12222233344',
        '.444.2222333344.',
        '.....222333344..',
        '..44.2333444....',
        '.....33444......',
        '................',
        '................',
        '................',
    ]),
    # Seed: the winged seed.
    'seed': (NATURE, [
        '................',
        '222..........222',
        '21122......22112',
        '.13112....21131.',
        '.213112..211312.',
        '..21312..21312..',
        '...2132..2312...',
        '....223..322....',
        '.......44.......',
        '......4yy4......',
        '.....4ywyy4.....',
        '.....4ywyy4.....',
        '.....4yyyy4.....',
        '......4yy4......',
        '.......44.......',
        '................',
    ]),
    # Thornbite: the flytrap's open jaws.
    'thorn_lash': (NATURE, [
        '................',
        '.32w........w23.',
        '322pw......wp223',
        '3212p......p2123',
        '3212pw....wp2123',
        '3221pp....pp1223',
        '.321ppw..wpp123.',
        '.3221pp..pp1223.',
        '..3221pppp1223..',
        '..33221pp12233..',
        '...3322222233...',
        '.....333333.....',
        '.......23.......',
        '..22...23...22..',
        '.3223..23..3223.',
        '.......33.......',
    ]),
    # Sentry Bloom: the flower on its stem.
    'tendril_bloom': (NATURE, [
        '......pqqp......',
        '.....pqqqqp.....',
        '..pp.pqqqqp.pp..',
        '.pqqppqyyqppqqp.',
        '.pqqqqywwyqqqqp.',
        '.pqqqqywwyqqqqp.',
        '.pqqppqyyqppqqp.',
        '..pp.pqqqqp.pp..',
        '.....pqqqqp.....',
        '......pqqp......',
        '.......23.......',
        '.......23.......',
        '.322...23...223.',
        '.32122.23.22123.',
        '..333222322333..',
        '.......33.......',
    ]),
    # Springbloom: the jump flower, and the way it sends you.
    'springbloom': (NATURE, [
        '.......11.......',
        '......1221......',
        '.....12..21.....',
        '.......11.......',
        '......1221......',
        '.....12..21.....',
        '................',
        '......yyyy......',
        '....wyyyyyyy....',
        '...yyyyyyyyyy...',
        '.qqpppppppppppq.',
        'qqpppvvppvvpppqq',
        '.vvvv.3223.vvvv.',
        '..332232232233..',
        '....33.33.33....',
        '................',
    ]),
    # Full Bloom: a flower wide open, leaves between its petals.
    'overgrowth': (NATURE, [
        '.......pp.......',
        '......pqqp......',
        '..33..pqqp..33..',
        '..323.pqqp.323..',
        '...321pqqp123...',
        '....32pyyp23....',
        '.pppppywwyppppp.',
        'pqqqqywwwwyqqqqp',
        'pqqqqywwwwyqqqqp',
        '.pppppywwyppppp.',
        '....32pyyp23....',
        '...321pqqp123...',
        '..323.pqqp.323..',
        '..33..pqqp..33..',
        '......pqqp......',
        '.......pp.......',
    ]),
    # Singularity Bolt: a black star and the streak behind it.
    'singularity_bolt': (SPACE, [
        '.........2......',
        '.........2......',
        '..c.....2d2.....',
        '........2d2.....',
        '.......2ddd2....',
        '....222ddddd222.',
        '...2ddddd1ddddd2',
        '....222ddddd222.',
        '.......2ddd2....',
        '....33..2d2.....',
        '...34...2d2.....',
        '..34.....2......',
        '.34.............',
        '34........m.....',
        '................',
        '................',
    ]),
    # Blink Rift: the slit in space you step through.
    'blink_rift': (SPACE, [
        '.......22.......',
        '.......21.......',
        '......2dd2......',
        '......2dd1......',
        '.c...2dddd2.....',
        'c1c..2dddd1.....',
        '.c..2dddddd2.m..',
        '....2dddddd1m1m.',
        '....2dddddd1.m..',
        '....2dddddd2....',
        '.....2dddd1.....',
        '..m..2dddd2..c..',
        '.m1m..2dd1..c1c.',
        '..m...2dd2...c..',
        '.......21.......',
        '.......22.......',
    ]),
    # Astral Double: you, and the double behind you.
    'astral_double': (SPACE, [
        '................',
        '...33...........',
        '..3443..........',
        '..3443....33....',
        '...33....3213...',
        '.........3223...',
        '.333333...33....',
        '34444443........',
        '3444443.333333..',
        '344444.32111123.',
        '344444.32222223.',
        '344444.32222223.',
        '344444.32222223.',
        '.34444.32222223.',
        '..3343.32222223.',
        '.......32222223.',
    ]),
    # Gravity Well: a dark core and what circles into it.
    'gravity_well': (SPACE, [
        '................',
        '....22221.......',
        '..233...........',
        '.23...4444...c..',
        '.3..44dddd44....',
        '23..4dddddd4....',
        '2..4dddeeddd4..3',
        '2..4ddeeeedd4..2',
        '2..4ddeeeedd4..2',
        '3..4dddeeddd4..2',
        '....4dddddd4..32',
        '....44dddd44..3.',
        '..m...4444...32.',
        '...........332..',
        '.......12222....',
        '................',
    ]),
    # Hollow Purple: blue and red closing into one purple sphere.
    'hollow_purple': (SPACE, [
        '................',
        '.b............r.',
        '......b33r......',
        '....bb3333rr....',
        '...bb332233rr...',
        '...b33222233r...',
        '..bb32211223rr..',
        '..bb32111123rr..',
        '..bb32111123rr..',
        '..bb32211223rr..',
        '...b33222233r...',
        '...bb332233rr...',
        '....bb3333rr....',
        '......b33r......',
        '.b............r.',
        '................',
    ]),
}


def rgba(hex_colour):
    return (int(hex_colour[0:2], 16), int(hex_colour[2:4], 16), int(hex_colour[4:6], 16), 255)


def build(spell_id):
    palette, rows = ICONS[spell_id]
    assert len(rows) == CELL and all(len(row) == CELL for row in rows), spell_id
    image = Image.new('RGBA', (CELL, CELL), (0, 0, 0, 0))
    for y, row in enumerate(rows):
        for x, mark in enumerate(row):
            if mark != '.':
                image.putpixel((x, y), rgba(palette[mark]))
    return image


def sheet(path, zoom=12, gap=8, ground='8A6A45'):
    """The icons enlarged on the hub's plate colour, an element to a row, for looking at, not for the game."""
    rows = {}
    for spell_id, (palette, _) in ICONS.items():
        rows.setdefault(id(palette), []).append(build(spell_id))
    side = CELL * zoom
    image = Image.new('RGBA', (gap + max(map(len, rows.values())) * (side + gap), gap + len(rows) * (side + gap)), rgba(ground))
    for row, icons in enumerate(rows.values()):
        for column, icon in enumerate(icons):
            image.alpha_composite(icon.resize((side, side), Image.Resampling.NEAREST),
                                  (gap + column * (side + gap), gap + row * (side + gap)))
    path = Path(path)
    path.parent.mkdir(parents=True, exist_ok=True)
    image.save(path)
    print(f'Wrote {path}')


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('--check', action='store_true')
    parser.add_argument('--sheet')
    args = parser.parse_args()
    if args.check:
        wrong = [spell_id for spell_id in ICONS
                 if not (OUT / f'{spell_id}.png').exists()
                 or Image.open(OUT / f'{spell_id}.png').convert('RGBA').tobytes() != build(spell_id).tobytes()]
        if wrong:
            sys.exit('Spell icons differ from tools/prepare_spell_icons.py: ' + ', '.join(wrong))
        print(f'{len(ICONS)} spell icons verified')
        return
    OUT.mkdir(parents=True, exist_ok=True)
    for spell_id in ICONS:
        build(spell_id).save(OUT / f'{spell_id}.png')
    print(f'Wrote {len(ICONS)} spell icons to {OUT.relative_to(ROOT)}')
    if args.sheet:
        sheet(args.sheet)


if __name__ == '__main__':
    main()
