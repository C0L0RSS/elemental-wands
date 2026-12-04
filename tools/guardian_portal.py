"""The fractured stone doorway in the Guardian church and the light inside it."""
import io
import json
import math
from PIL import Image, ImageDraw

BLOCK = 'elementalwands:guardian_portal'
COLS, ROWS = 5, 6
Z = 11


def piece(x, y):
    # Layout y is relative to the socket. The church faces north, so +x is the viewer's left.
    return (y + 1) * COLS + COLS // 2 - x


def build(put):
    # A continuous stone surround set half a block in front of the veil. The outer
    # shoulders meet the surviving church wall, with just a raised course above the lintel.
    for x in range(-3, 4):
        for z in (Z - 1, Z, Z + 1):
            put(x, 0, z, 'smooth_stone' if z == Z else 'polished_andesite')
        for y in range(1, ROWS + 1):
            if abs(x) < 3:
                put(x, y, Z, BLOCK)
            else:
                face = 'stone_bricks' if y in (1, 5, 6) else 'stone'
                if (x, y) in ((-3, 2), (3, 4)):
                    face = 'cracked_stone_bricks'
                put(x, y, Z, face)
                put(x, y, Z + 1, 'stone_bricks')
        put(x, ROWS + 1, Z, 'chiseled_stone_bricks' if x == 0 else 'stone_bricks')
        put(x, ROWS + 1, Z + 1, 'stone')
        if abs(x) <= 2:
            put(x, ROWS + 2, Z, 'stone_brick_slab')
    for x in (-4, 4):
        put(x, 1, Z, 'stone_bricks')
        put(x, ROWS + 1, Z, 'stone_brick_slab')


def texture():
    """A turning three-armed eye with angular faults lit in sequence along its rim."""
    width, height, frames = 16 * COLS, 16 * ROWS, 40
    palette = [(7, 13, 19), (14, 25, 34), (24, 42, 52), (36, 61, 72), (52, 86, 96),
               (72, 115, 125), (101, 149, 154), (140, 181, 181), (182, 212, 204), (220, 237, 224)]
    # Polar coordinates and the radial falloff are shared by all frames. The
    # logarithmic arms follow the Hollow Crypt veil's motion, at this doorway's scale.
    field = []
    for y in range(height):
        for x in range(width):
            dx, dy = x + .5 - width / 2, (y + .5 - height / 2) * .85
            r = math.hypot(dx, dy)
            a = math.atan2(dy, dx)
            inner = min(1, (r / 6) ** 2)
            band = math.exp(-((r - 19) / 20) ** 2) * inner
            rim = math.exp(-min(x, y, width - 1 - x, height - 1 - y) / 2.3)
            field.append((3 * a + 4.9 * math.log(r), a, r, band, .09 * inner + .09 * rim))
    # The narrow faults begin at different edges. Light travels inwards past their forks.
    faults = [
        (0.00, [(79, 8), (66, 18), (68, 24), (58, 29), (59, 33), (53, 38)]),
        (0.32, [(68, 24), (74, 26), (78, 24)]),
        (0.46, [(0, 42), (10, 46), (13, 44), (17, 53), (24, 55), (27, 60)]),
        (0.69, [(17, 53), (14, 60), (8, 63)]),
        (0.77, [(57, 95), (55, 84), (60, 79), (51, 75), (51, 69), (46, 65)]),
        (0.96, [(51, 75), (44, 80), (39, 78)]),
    ]
    sheet = Image.new('RGBA', (width, height * frames))
    for frame in range(frames):
        phase = math.tau * frame / frames
        pixels = []
        for angle, a, r, band, base in field:
            twist = angle + 3 * phase + .18 * math.sin(5 * a - phase + r * .15)
            arm = (.5 + .5 * math.sin(twist)) ** 3
            trailing = (.5 + .5 * math.sin(twist - 1.25)) ** 12
            light = base + band * (.88 * arm + .2 * trailing)
            pixels.append(palette[min(len(palette) - 1, int(light * len(palette)))] + (255,))
        img = Image.new('RGBA', (width, height))
        img.putdata(pixels)
        draw = ImageDraw.Draw(img)
        for offset, points in faults:
            draw.line(points, fill=palette[0], width=2)
            distance = 0
            for p, q in zip(points, points[1:]):
                steps = max(abs(q[0] - p[0]), abs(q[1] - p[1]))
                for i in range(steps + 1):
                    glow = (.5 + .5 * math.cos(phase - math.tau * (offset + (distance + i) / 52))) ** 3
                    x = round(p[0] + (q[0] - p[0]) * i / steps)
                    y = round(p[1] + (q[1] - p[1]) * i / steps)
                    draw.point((x, y), fill=palette[3 + round(6 * glow)])
                distance += steps
        sheet.paste(img, (0, frame * height))
    png = io.BytesIO()
    sheet.save(png, format='PNG')
    return png.getvalue()


def assets():
    def data(obj):
        return (json.dumps(obj, separators=(',', ':')) + '\n').encode()

    root = 'src/main/resources/assets/elementalwands/'
    name = 'block/guardian_portal'
    tex = 'elementalwands:' + name
    files = {root + 'textures/' + name + '.png': texture(),
             root + 'textures/' + name + '.png.mcmeta': data({'animation': {'frametime': 2, 'width': 16 * COLS, 'height': 16 * ROWS}})}
    variants = {}
    for tile in range(COLS * ROWS):
        col, row = tile % COLS, tile // COLS
        left, right = [round(16 * i / COLS, 5) for i in (col, col + 1)]
        top, bottom = [round(16 * i / ROWS, 5) for i in (ROWS - row - 1, ROWS - row)]
        faces = {'north': {'texture': '#rift', 'uv': [left, top, right, bottom]},
                 'south': {'texture': '#rift', 'uv': [right, top, left, bottom]}}
        model = {'textures': {'particle': tex, 'rift': tex},
                 'elements': [{'from': [0, 0, 7], 'to': [16, 16, 9], 'shade': False, 'light_emission': 10, 'faces': faces}]}
        files[root + f'models/{name}/{tile}.json'] = data(model)
        for turn, facing in enumerate(('north', 'east', 'south', 'west')):
            variants[f'facing={facing},piece={tile}'] = {'model': f'{tex}/{tile}', 'y': turn * 90}
    files[root + 'blockstates/guardian_portal.json'] = data({'variants': variants})
    return files
