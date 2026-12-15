"""The cracked bell block from the sanctuary and both spawn eggs: textures and the block model."""
from materials import BRONZE, CRACK, MOSS, STONE, STONE_DARK, VERDIGRIS
from rig import Cube, Model, dumps, noise, png_bytes, ramp, render

# Bell tiers in block pixels: (inset from the block edge, bottom, top).
TIERS = [(2, 0, 2), (3, 2, 7), (4, 7, 10), (5, 10, 11)]
CANON = [((6, 11, 7), (7, 13, 9)), ((9, 11, 7), (10, 13, 9)), ((6, 13, 7), (10, 14, 9))]


def side_texture():
    px = [[(0, 0, 0, 0)] * 16 for _ in range(16)]
    for y in range(16):
        for x in range(16):
            v = 0.5 * noise(901, x // 2, y) + 0.5 * noise(902, x, y)
            band = next((i for i, (_, lo, hi) in enumerate(TIERS) if 16 - hi <= y < 16 - lo), None)
            if band is not None:
                lo_row, hi_row = 16 - TIERS[band][2], 16 - TIERS[band][1] - 1
                if y == lo_row:
                    v += 0.3
                if y == hi_row:
                    v -= 0.25
            c = ramp(BRONZE[1:], v)
            drip = noise(903, x)
            if drip > 0.7 and y < 4 + int((drip - 0.7) * 30):
                c = ramp(VERDIGRIS, 0.2 + 0.6 * noise(904, x, y))
            px[y][x] = c + (255,)
    # The crack climbs from the lip up the middle of the front.
    x = 8
    for y in range(15, 6, -1):
        px[y][x] = CRACK + (255,)
        px[y][x + 1] = BRONZE[6] + (255,)
        if noise(905, y) < 0.3:
            x -= 1
        elif noise(905, y) > 0.75:
            x += 1
    return px


def top_texture():
    px = [[(0, 0, 0, 0)] * 16 for _ in range(16)]
    for y in range(16):
        for x in range(16):
            v = 0.15 + 0.5 * noise(911, x // 2, y // 2) + 0.4 * noise(912, x, y)
            c = ramp(BRONZE[1:], v)
            if noise(913, x // 2, y // 2) < 0.4:
                c = ramp(VERDIGRIS, noise(914, x, y))
            px[y][x] = c + (255,)
    return px


def bottom_texture():
    px = [[(0, 0, 0, 0)] * 16 for _ in range(16)]
    for y in range(16):
        for x in range(16):
            edge = min(x, y, 15 - x, 15 - y)
            c = ramp(BRONZE[2:5], noise(921, x, y)) if edge < 2 else ramp(BRONZE[:2], noise(922, x, y))
            px[y][x] = c + (255,)
    return px


def block_model():
    elements = []
    for inset, lo, hi in TIERS:
        a, b = inset, 16 - inset
        side = {'uv': [a, 16 - hi, b, 16 - lo], 'texture': '#side'}
        elements.append({'from': [a, lo, a], 'to': [b, hi, b], 'faces': {
            'north': side, 'south': side, 'east': side, 'west': side,
            'up': {'uv': [a, a, b, b], 'texture': '#top'},
            'down': {'uv': [a, a, b, b], 'texture': '#bottom'}}})
    for frm, to in CANON:
        faces = {f: {'uv': [frm[0], 16 - to[1], to[0], 16 - frm[1]], 'texture': '#top'}
                 for f in ('north', 'south', 'east', 'west', 'up', 'down')}
        elements.append({'from': list(frm), 'to': list(to), 'faces': faces})
    return {'parent': 'minecraft:block/block',
            'textures': {'particle': 'elementalwands:block/cracked_bell_side',
                         'side': 'elementalwands:block/cracked_bell_side',
                         'top': 'elementalwands:block/cracked_bell_top',
                         'bottom': 'elementalwands:block/cracked_bell_bottom'},
            'elements': elements}


def egg(base, spot, seed):
    """A spawn egg in the vanilla silhouette: a body colour with spots."""
    px = [[(0, 0, 0, 0)] * 16 for _ in range(16)]
    rows = [(6, 9), (5, 10), (4, 11), (4, 11), (3, 12), (3, 12), (3, 12), (2, 13), (2, 13), (2, 13), (2, 13),
            (2, 13), (3, 12), (3, 12), (4, 11), (6, 9)]
    for y, (a, b) in enumerate(rows):
        for x in range(a, b + 1):
            edge = x in (a, b) or y in (0, 15)
            light = (x - a) < 2 and y < 8
            c = ramp(base, 0.55 + 0.25 * noise(seed, x, y) + (0.2 if light else 0) - (0.35 if edge else 0))
            if not edge and noise(seed + 1, x // 2, y // 2) < 0.3:
                c = ramp(spot, noise(seed + 2, x, y))
            px[y][x] = c + (255,)
    return px


def assets():
    return {
        'textures/block/cracked_bell_side.png': png_bytes(side_texture()),
        'textures/block/cracked_bell_top.png': png_bytes(top_texture()),
        'textures/block/cracked_bell_bottom.png': png_bytes(bottom_texture()),
        'models/block/cracked_bell.json': dumps(block_model()),
        'textures/item/bellback_spawn_egg.png': png_bytes(egg(STONE_DARK, BRONZE[3:], 931)),
        'textures/item/stone_zombie_spawn_egg.png': png_bytes(egg(STONE, MOSS, 941)),
    }


def data():
    return {}


def previews(folder):
    """The block from two angles, drawn with its real textures."""
    from PIL import Image
    import numpy as np
    side, top, bottom = side_texture(), top_texture(), bottom_texture()
    atlas = [side[y] + top[y] + bottom[y] for y in range(16)]
    model = Model('cracked_bell')
    model.bone('root', None, [0, 0, 0])
    offset = {'#side': 0, '#top': 16, '#bottom': 32}
    for el in block_model()['elements']:
        frm, to = el['from'], el['to']
        c = model.cube('root', [frm[0] - 8, frm[1], frm[2] - 8], [to[i] - frm[i] for i in range(3)], 'bronze')
        for face, spec in el['faces'].items():
            u0, v0, u1, v1 = spec['uv']
            c.uv[face] = (offset[spec['texture']] + u0, v0, max(1, u1 - u0), max(1, v1 - v0))
    paths = []
    for name, yaw in (('front', 20), ('back', 200)):
        img = Image.fromarray(render(model, {}, atlas, 240, 240, yaw=yaw, pitch=25, scale=240 / 24, centre=(0, 7)))
        path = folder / f'cracked_bell_{name}.png'
        img.save(path)
        paths.append(path)
    eggs = [egg(STONE_DARK, BRONZE[3:], 931), egg(STONE, MOSS, 941)]
    sheet = Image.new('RGBA', (16 * 2 * 8 + 8, 16 * 8), (38, 40, 46, 255))
    for i, e in enumerate(eggs):
        sheet.paste(Image.fromarray(np.array(e, dtype='uint8'), 'RGBA').resize((128, 128), Image.NEAREST), (i * 136, 0))
    path = folder / 'spawn_eggs.png'
    sheet.save(path)
    paths.append(path)
    return paths
