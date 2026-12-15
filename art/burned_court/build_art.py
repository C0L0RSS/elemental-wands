#!/usr/bin/env python3
"""Build the Tithe Collector, the burned court's roaming courtier (entity id fire_spirit).

Everything is generated here, deterministically: the GeckoLib model, its clips, the pixel
texture and glow mask, the spawn egg, and `TitheCollectorClips.java` (clip lengths, the slam's
hit and commit ticks, the walk's stride and where the coffer lands).

Convention: the model and clips are authored in unmirrored Bedrock space, the creature facing
-Z with +X on its right, and GeckoLib's rotation signs, the same space the Hollow undead's
review viewer uses. GeckoLib mirrors X on geometry, pivots and positions and swaps each face's
U, so the installed files are pre-mirrored exactly as `art/hollow_necromancer/undead/
build_runtime.py` does, and the build re-proves that the quads GeckoLib builds equal the
authored ones in sampled poses of every clip.

A plain run installs the game files. --check compares them without writing. --review also
renders review pictures into .local-previews/world/tithe-collector/ (ignored, local only).
Requires Pillow and NumPy. Files are written with LF line endings.
"""
import argparse
import io
import json
import math
from pathlib import Path

from PIL import Image

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[1]
ASSETS = ROOT / 'src/main/resources/assets/elementalwands'
JAVA = ROOT / 'src/main/java/com/anton/elementalwands/entity/cinder/TitheCollectorClips.java'
REVIEW = ROOT / '.local-previews/world/tithe-collector'
NAME = 'tithe_collector'
TEX_W, TEX_H = 128, 128
STEP = 0.05  # one keyframe a game tick


def stable(v, digits=3):
    """Rounded so trigonometry's last digits never differ between machines; never -0.0."""
    return round(v, digits) + 0.0


# ───────────────────────────── palette ─────────────────────────────
# The Pyre King's palette (art/pyre_king/build_art.py), so the court reads as his.
PALETTES = {
    'coat': ['151719', '222428', '303236', '414044', '505052'],
    'char': ['111213', '202122', '2d2e2f', '393a38'],
    'trim': ['303433', '655b38', 'aa8c45', 'dbc274', 'fff0b0'],
    'gold': ['292c29', '6b5d35', 'b1944b', 'e6b94e', 'ffedaa'],
    'mask': ['272321', '57402a', 'a37a3e', 'c79b52', 'e0b66b'],
    'dark_iron': ['131517', '1f2225', '2e3236', '42474b'],
    'lock_iron': ['1e1a14', '3a3122', '5a4b2e', '7d6a3d'],
    'tabard': ['1d1215', '33171b', '4f1f24', '6e2a2d', '8a3a37'],
    'burnt_cloth': ['191718', '2f2022', '53292c', '793631'],
    'leather': ['1c1614', '302320', '46302a', '654036'],
    'eye': ['b8400e', 'f06a12', 'ff9a28', 'ffc457'],
    'ember': ['632511', 'a94412', 'd46c1c'],
    'void': ['111214'],
}
PALETTES = {k: [tuple(bytes.fromhex(c)) for c in v] for k, v in PALETTES.items()}
EMBER_HOT = (224, 86, 17)
EMBER_DIM = (150, 52, 16)


def hashed(x, y, seed):
    v = (x * 73856093 ^ y * 19349663 ^ seed * 83492791) & 0xffffffff
    v = ((v ^ (v >> 16)) * 0x45d9f3b) & 0xffffffff
    v = ((v ^ (v >> 16)) * 0x45d9f3b) & 0xffffffff
    return ((v ^ (v >> 16)) & 0xffff) / 65535


# ───────────────────────────── model ─────────────────────────────
# Units are model pixels (16 to a block). Sizes are whole texels so every face paints cleanly.
def cube(origin, size, mat, **decor):
    return {'origin': origin, 'size': size, 'mat': mat, 'decor': decor}


BONES = [
    # name, parent, pivot, cubes
    ('root', None, [0, 0, 0], []),
    ('left_leg', 'root', [-2, 12, 0], [
        cube([-3.5, 1, -1.5], [3, 11, 3], 'hose'),
        cube([-4, 0, -2.25], [4, 2, 4], 'boot')]),
    ('right_leg', 'root', [2, 12, 0], [
        cube([0.5, 1, -1.5], [3, 11, 3], 'hose'),
        cube([0, 0, -2.25], [4, 2, 4], 'boot')]),
    # Only the hurt clip moves this bone, so a flinch plays over any other clip.
    ('flinch', 'root', [0, 12, 0], []),
    ('body', 'flinch', [0, 12, 0], [
        cube([-4, 12, -2.5], [8, 11, 5], 'coat', hem=True),
        # The king's livery: a crimson tabard with his gold crown.
        cube([-2.5, 12.5, -3.25], [5, 8, 1], 'tabard', crown=True),
        cube([-4.5, 13, -3], [9, 1, 6], 'trim'),
        # A charred mantle with a gold edge, and the chain of office.
        cube([-5, 20.5, -3], [10, 3, 6], 'mantle'),
        cube([-2.5, 19.5, -3.5], [1, 1, 1], 'gold'),
        cube([1.5, 19.5, -3.5], [1, 1, 1], 'gold'),
        # The medallion's fire shard was taken for the king's great shard: an empty socket.
        cube([-1.5, 16.5, -3.75], [3, 3, 1], 'medallion')]),
    ('coat_tail', 'body', [0, 13, 2.75], [
        cube([-4, 4, 2.75], [8, 9, 1], 'coat', hem=True)]),
    ('head', 'body', [0, 23, 0], [
        cube([-3, 23, -3], [6, 7, 6], 'char', face=True),
        cube([-3.5, 25.5, -3.75], [7, 4, 1], 'mask', eyes=True)]),
    ('hat', 'head', [0, 30, 0], [
        cube([-4.5, 30, -4.5], [9, 1, 9], 'hat'),
        cube([-3, 31, -3], [6, 4, 6], 'hat', band=True),
        cube([-2, 35, -2], [4, 2, 4], 'hat')]),
    ('right_arm', 'body', [5.5, 22, 0], [
        cube([4.5, 12, -1.5], [3, 10, 3], 'coat'),
        cube([4, 12, -2], [4, 2, 4], 'trim'),
        cube([4.5, 9, -1.5], [3, 3, 3], 'char')]),
    ('chain', 'right_arm', [6, 9, 0], []),
    ('links', 'chain', [6, 9, 0], [
        cube([5.5, 6, -0.5], [1, 3, 1], 'chain')]),
    ('coffer', 'chain', [6, 6, 0], [
        cube([3, 1, -2.5], [6, 4, 5], 'coffer')]),
    ('lid', 'coffer', [6, 5, 3], [
        cube([2.5, 5, -3], [7, 1, 6], 'lid')]),
    ('left_arm', 'body', [-5.5, 22, 0], [
        cube([-7.5, 12, -1.5], [3, 10, 3], 'coat'),
        cube([-8, 12, -2], [4, 2, 4], 'trim')]),
    # A gilded gauntlet; its palm faces forward while the arm hangs, and up when it is held out.
    # An alms dish against the palm: it hangs at the side, and is held out flat to be paid.
    ('left_hand', 'left_arm', [-6, 12, 0], [
        cube([-7.5, 8, -1.5], [3, 4, 3], 'gauntlet'),
        cube([-9.5, 4, -2.5], [7, 7, 1], 'dish')]),
    # The ingot a player pays; shown only while the collector takes it.
    ('ingot', 'left_hand', [-6, 7.5, -3], [
        cube([-7, 6, -3.5], [2, 3, 1], 'ingot')]),
]
BONE_NAMES = [b[0] for b in BONES]
PARENT = {b[0]: b[1] for b in BONES}
PIVOT = {b[0]: b[2] for b in BONES}

FACES = ('north', 'south', 'east', 'west', 'up', 'down')


def face_size(size, face):
    w, h, d = size
    return {'north': (w, h), 'south': (w, h), 'east': (d, h), 'west': (d, h), 'up': (w, d), 'down': (w, d)}[face]


# ───────────────────────────── texture ─────────────────────────────
def paint_face(mat, w, h, seed, face, decor):
    """One face's texels and glow, as lists of rows of RGBA tuples."""
    px = [[(0, 0, 0, 0)] * w for _ in range(h)]
    glow = [[(0, 0, 0, 0)] * w for _ in range(h)]
    side = face in ('north', 'south', 'east', 'west')

    def put(x, y, c, g=0):
        px[y][x] = (*c, 255)
        if g: glow[y][x] = (*c, g)

    for y in range(h):
        for x in range(w):
            q = hashed(x, y, seed)
            if mat in ('coat', 'mantle', 'hose'):
                pal = PALETTES['coat']
                v = 2 + (1 if q > .86 else -1 if q < .14 else 0)
                if y == 0 and side: v = 3
                if y == h - 1 and side: v = max(0, v - 1)
                if mat == 'hose': v = max(0, v - 1)
                c = pal[v]
                # Burnt hem: ragged dark edge with a few embers still alight.
                if decor.get('hem') and side and y >= h - 2:
                    r = hashed(x, 0, seed + 5)
                    if y == h - 1 and r < .35: c = PALETTES['char'][0]
                    elif r > .78: put(x, y, EMBER_HOT if y == h - 1 else EMBER_DIM, 170 if y == h - 1 else 110); continue
                if mat == 'mantle':
                    # Gold edge round the mantle's lower rim.
                    if side and y == h - 1: c = PALETTES['trim'][3 if (x + seed) % 4 else 2]
                    elif face == 'up' and (x in (0, w - 1) or y in (0, h - 1)): c = PALETTES['trim'][2]
                put(x, y, c)
            elif mat == 'char':
                pal = PALETTES['char']
                v = 2 + (1 if q > .8 else -1 if q < .2 else 0)
                c = pal[v]
                # A few glowing cracks in the burned skin.
                crack = side and hashed(x // 2, y // 3, seed + 9) > .9 and q > .5
                if crack: put(x, y, EMBER_DIM, 120); continue
                put(x, y, c)
            elif mat == 'mask':
                pal = PALETTES['mask']
                v = 3 if x < w * .6 else 2
                if hashed(x // 2, y // 2, seed) < .18: v = 1
                if y == 0: v = 4
                if y == h - 1: v = 1
                c = pal[v]
                if decor.get('eyes') and face == 'north' and y == 2 and x in (1, 2, w - 3, w - 2):
                    # Eye slits: the fire inside looks out.
                    e = PALETTES['eye'][2 if x in (2, w - 3) else 1]
                    put(x, y, e, 230); continue
                if decor.get('eyes') and face == 'north' and y == 3 and x == w // 2:
                    c = pal[1]
                put(x, y, c)
            elif mat == 'dish':
                # A gold alms dish: a raised rim round a worn, glinting bowl.
                pal = PALETTES['gold']
                if face in ('north', 'south'):
                    r = max(abs(x - (w - 1) / 2), abs(y - (h - 1) / 2))
                    corner = abs(x - (w - 1) / 2) + abs(y - (h - 1) / 2) > w - 2
                    if corner: px[y][x] = (0, 0, 0, 0); continue
                    v = 4 if r >= (w - 1) / 2 - .1 and (x + y) % 2 == 0 else 3 if r >= (w - 1) / 2 - .1 else 2
                    if r < 1.1: v = 1
                    if face == 'north' and (x, y) == (w // 2 - 1, h // 2 - 1): v = 4
                    put(x, y, pal[v], 115 if v == 4 else 45 if v == 3 else 0)
                else:
                    put(x, y, pal[2 if (x + y) % 2 else 3], 55)
            elif mat in ('trim', 'gold', 'gauntlet', 'ingot'):
                pal = PALETTES['gold'] if mat != 'trim' else PALETTES['trim']
                v = 3
                if x == 0 or y == 0: v = 4
                if x == w - 1 or y == h - 1: v = 2
                glint = int(w * .3 + y * .4)
                if x == glint and mat != 'ingot': v = 4
                t = hashed(x // 2, y // 2, seed)
                if mat != 'ingot':
                    if t < .12: v = 1
                    if t < .05: v = 0
                if mat == 'gauntlet' and face == 'north' and 0 < y < h - 1:
                    # Finger lines on the open palm.
                    if x in (0, w - 1) or (y >= h - 2 and x == w // 2): v = 1
                if mat == 'ingot':
                    v = 4 if (x + y) % 3 == 0 else 3
                    put(x, y, pal[v], 90); continue
                put(x, y, pal[v])
            elif mat == 'tabard':
                pal = PALETTES['tabard']
                v = 2 + (1 if (x // 2 + y // 3 + seed) % 5 == 0 else 0)
                if hashed(x // 2, y // 2, seed) < .12: v = 1
                c = pal[v]
                if face in ('north', 'south'):
                    if x in (0, w - 1): c = PALETTES['gold'][2]
                    if y == h - 1 and (x + seed) % 2 == 0: c = PALETTES['burnt_cloth'][0]
                    if decor.get('crown') and face == 'north':
                        # The king's crown, small: three points over a band.
                        cx = w // 2
                        if y == 2 and x in (cx - 2, cx, cx + 2): c = PALETTES['gold'][3]
                        if y == 3 and cx - 2 <= x <= cx + 2: c = PALETTES['gold'][3]
                        if y == 4 and cx - 2 <= x <= cx + 2: c = PALETTES['gold'][2]
                put(x, y, c)
            elif mat == 'medallion':
                pal = PALETTES['gold']
                c = pal[3] if (x + y) % 2 else pal[2]
                if face == 'north' and x == w // 2 and y == h // 2:
                    # The empty socket, with a faint ember rim.
                    put(x, y, PALETTES['void'][0]); continue
                if face == 'north' and (x == w // 2 or y == h // 2):
                    put(x, y, PALETTES['ember'][1], 140); continue
                put(x, y, c)
            elif mat == 'hat':
                pal = PALETTES['burnt_cloth']
                v = 1 + (1 if q > .7 else 0) - (1 if q < .12 else 0)
                c = pal[max(0, v)]
                if side and y == 0: c = pal[2]
                if decor.get('band') and side and y >= h - 2:
                    c = PALETTES['gold'][3 if y == h - 2 else 2]
                    if (x + seed) % 5 == 0: c = PALETTES['gold'][4]
                if face == 'up' and hashed(x, y, seed + 3) > .9:
                    put(x, y, EMBER_DIM, 100); continue
                put(x, y, c)
            elif mat == 'boot':
                pal = PALETTES['leather']
                v = 1 + (1 if q > .7 else 0)
                if y == 0 and side: v = 2
                if face == 'up': v = 0
                put(x, y, pal[v])
            elif mat == 'chain':
                pal = PALETTES['dark_iron']
                put(x, y, pal[3] if y % 2 == 0 else pal[1])
            elif mat in ('coffer', 'lid'):
                # An iron-bound strongbox: dark planks, iron bands and gold corners.
                pal = PALETTES['leather']
                v = 2 if (y + (x // 3)) % 3 else 1
                c = pal[v]
                if x in (0, w - 1) or y in (0, h - 1): c = PALETTES['lock_iron'][2 if y == 0 else 1]
                if (x in (0, w - 1)) and (y in (0, h - 1)): c = PALETTES['gold'][3]
                if mat == 'coffer' and face == 'north' and x == w // 2 and y == h // 2:
                    c = PALETTES['gold'][4]
                if mat == 'lid' and face == 'up' and y == h // 2 and w // 2 - 1 <= x <= w // 2:
                    # The coin slot, warm inside.
                    put(x, y, PALETTES['ember'][0], 90); continue
                put(x, y, c)
            else:
                raise SystemExit(f'unknown material {mat}')
    return px, glow


def layout():
    """Shelf-pack every face of every cube into the atlas. Returns per-cube face UVs."""
    placed = []
    x = y = row = 0
    uv = {}
    for bone, _, _, cubes in BONES:
        for i, c in enumerate(cubes):
            for face in FACES:
                w, h = face_size(c['size'], face)
                if x + w > TEX_W: x, y, row = 0, y + row, 0
                uv[(bone, i, face)] = (x, y, w, h)
                placed.append((bone, i, face, x, y, w, h))
                x += w
                row = max(row, h)
    if y + row > TEX_H: raise SystemExit('atlas overflow')
    return uv, placed


def textures(uv):
    tex = Image.new('RGBA', (TEX_W, TEX_H))
    glow = Image.new('RGBA', (TEX_W, TEX_H))
    seed = 0
    for bone, _, _, cubes in BONES:
        for i, c in enumerate(cubes):
            for face in FACES:
                seed += 1
                x0, y0, w, h = uv[(bone, i, face)]
                px, gl = paint_face(c['mat'], w, h, seed, face, c['decor'])
                for yy in range(h):
                    for xx in range(w):
                        tex.putpixel((x0 + xx, y0 + yy), px[yy][xx])
                        glow.putpixel((x0 + xx, y0 + yy), gl[yy][xx])
    return tex, glow


def spawn_egg():
    """A 16 x 16 egg in the court's colours: charred shell, crimson and gold flecks."""
    img = Image.new('RGBA', (16, 16))
    for y in range(16):
        for x in range(16):
            dx, dy = (x - 7.5) / 5.6, (y - 8.6) / 7.0
            if dy < 0: dx *= 1 + .18 * -dy
            if dx * dx + dy * dy > 1: continue
            edge = dx * dx + dy * dy > .72
            light = x + y < 13
            c = PALETTES['coat'][1 if edge else 3 if light else 2]
            if hashed(x // 2, y // 2, 77) > .78: c = PALETTES['tabard'][3]
            if hashed(x, y, 91) > .9: c = PALETTES['gold'][3]
            img.putpixel((x, y), (*c, 255))
    return img


def png(img):
    buf = io.BytesIO()
    img.save(buf, format='PNG', optimize=False, compress_level=9)
    return buf.getvalue()


def geometry(uv):
    bones = []
    for name, parent, pivot, cubes in BONES:
        bone = {'name': name}
        if parent: bone['parent'] = parent
        bone['pivot'] = [stable(v) for v in pivot]
        if cubes:
            bone['cubes'] = []
            for i, c in enumerate(cubes):
                faces = {}
                for face in FACES:
                    x0, y0, w, h = uv[(name, i, face)]
                    faces[face] = {'uv': [x0, y0], 'uv_size': [w, h]}
                bone['cubes'].append({'origin': [stable(v) for v in c['origin']], 'size': c['size'], 'uv': faces})
        bones.append(bone)
    return {'format_version': '1.12.0', 'minecraft:geometry': [{
        'description': {'identifier': f'geometry.{NAME}', 'texture_width': TEX_W, 'texture_height': TEX_H,
                        'visible_bounds_width': 5, 'visible_bounds_height': 4, 'visible_bounds_offset': [0, 1.5, 0]},
        'bones': bones}]}


# ───────────────────────────── clips ─────────────────────────────
def ease(f):
    return f * f * (3 - 2 * f)


def keys(*frames):
    """A track through (time, [x, y, z]) frames with eased in-and-out between them."""
    frames = sorted(frames, key=lambda k: k[0])

    def at(t):
        if t <= frames[0][0]: return list(frames[0][1])
        for (a, av), (b, bv) in zip(frames, frames[1:]):
            if t <= b:
                f = ease((t - a) / (b - a)) if b > a else 1
                return [p + (q - p) * f for p, q in zip(av, bv)]
        return list(frames[-1][1])
    return at


Z3 = [0, 0, 0]

# Gameplay moments (seconds). The slam's aim locks at COMMIT and the coffer lands at HIT.
ATTACK_COMMIT, ATTACK_HIT = 0.8, 1.3
ACCEPT_DROP = 0.8  # the ingot falls into the coffer
WALK_LENGTH = 0.9
LEG_SWING = 25


def idle(t):
    s = math.sin(2 * math.pi * t / 3)
    sway = math.sin(2 * math.pi * t / 1.5)
    return {
        'body': {'rotation': [7 + 1.2 * s, 0, 0]},
        'head': {'rotation': [-6 - 1.2 * s, 4 * math.sin(2 * math.pi * t / 3 + 1), 0]},
        'right_arm': {'rotation': [-6 - s, 0, 4]},
        'left_arm': {'rotation': [-4 + s, 0, -4]},
        'chain': {'rotation': [13 + 2 * sway, 0, -4 + 2 * s]},
        'coat_tail': {'rotation': [4 + s, 0, 0]},
    }


def walk(t):
    p = 2 * math.pi * t / WALK_LENGTH
    s, c = math.sin(p), math.cos(p)
    return {
        'root': {'position': [0, stable(0.4 * abs(c)), 0]},
        'left_leg': {'rotation': [-LEG_SWING * s, 0, 0]},
        'right_leg': {'rotation': [LEG_SWING * s, 0, 0]},
        'body': {'rotation': [9, 4 * s, 0]},
        'head': {'rotation': [-8, -4 * s, 0]},
        'right_arm': {'rotation': [-16 * s - 4, 0, 5]},
        'left_arm': {'rotation': [16 * s, 0, -4]},
        # The coffer swings a beat behind the arm that carries it.
        'chain': {'rotation': [13 + 18 * math.sin(p - 1.1), 0, -3]},
        # The coat's tail clears whichever leg is behind.
        'coat_tail': {'rotation': [16 + 10 * abs(s), 0, 0]},
    }


def demand(t):
    s = math.sin(2 * math.pi * t / 2)
    beckon = max(0, math.sin(2 * math.pi * t))
    return {
        'body': {'rotation': [16 + 2 * s, 0, 0]},
        'head': {'rotation': [-14, 6, 10 + 2 * s]},
        # The open, gilded palm held out to the player.
        'left_arm': {'rotation': [-74, 8, 0]},
        'left_hand': {'rotation': [-10 * beckon, 0, 0]},
        # The coffer lifted to the chest and given a shake.
        'right_arm': {'rotation': [-38, -14, 8]},
        'chain': {'rotation': [22 + 3 * s, 0, 6 * math.sin(2 * math.pi * t)]},
        'coat_tail': {'rotation': [6, 0, 0]},
    }


def impatient(t):
    jab = math.sin(4 * math.pi * t)
    tap = max(0, math.sin(4 * math.pi * t))
    shake = math.sin(6 * math.pi * t)
    return {
        'body': {'rotation': [12, 0, 0]},
        'head': {'rotation': [-12, 14 * math.sin(2 * math.pi * t), 0]},
        'left_arm': {'rotation': [-80 + 10 * jab, 8, 0]},
        'left_hand': {'rotation': [-6, 0, 0]},
        'right_arm': {'rotation': [-44, -14, 8]},
        'chain': {'rotation': [30 + 14 * shake, 0, 12 * shake]},
        # Tapping a foot.
        'right_leg': {'rotation': [-12 * tap, 0, 0]},
        'coat_tail': {'rotation': [6, 0, 0]},
    }


def accept(t):
    tracks = {
        'body': keys((0, [16, 0, 0]), (.45, [12, 0, 0]), (.95, [14, 0, 0]), (1.3, [42, 0, 0]), (1.6, [42, 0, 0]), (2, [7, 0, 0])),
        'head': keys((0, [-14, 6, 10]), (.45, [6, -10, 0]), (.95, [0, 0, 0]), (1.3, [10, 0, 0]), (2, [-6, 0, 0])),
        'left_arm': keys((0, [-74, 8, 0]), (.45, [-79, 15, 0]), (.7, [-80, 16, 0]), (1.0, [-68, 25, 0]),
                         (1.3, [-62, 32, 0]), (1.6, [-62, 32, 0]), (2, [-4, 0, -4])),
        'left_hand': keys((0, Z3), (.4, [-12, 0, 0]), (.65, [-3, 85, 0]), (.8, [-3, 88, 0]), (1.0, Z3)),
        'right_arm': keys((0, [-38, -14, 8]), (.45, [-63, -13, 4]), (.95, [-63, -13, 4]), (1.3, [-20, 0, 10]), (2, [-6, 0, 4])),
        'chain': keys((0, [22, 0, 0]), (.45, [49, 0, 0]), (.95, [49, 0, 0]), (1.3, [30, 0, 0]), (2, [13, 0, -4])),
        'lid': keys((0, Z3), (.35, Z3), (.55, [-100, 0, 0]), (.85, [-100, 0, 0]), (1.0, Z3)),
        'coat_tail': keys((0, [6, 0, 0]), (1.3, [-6, 0, 0]), (2, [4, 0, 0])),
        # One foot draws back for the bow.
        'right_leg': keys((0, Z3), (1.0, Z3), (1.3, [14, 0, 0]), (1.6, [14, 0, 0]), (2, Z3)),
        'left_leg': keys((0, Z3), (1.0, Z3), (1.3, [-8, 0, 0]), (1.6, [-8, 0, 0]), (2, Z3)),
    }
    out = {b: {'rotation': f(t)} for b, f in tracks.items()}
    # The upturned dish passes over the open coffer. As the wrist tips, the ingot
    # slides off the rim and accelerates into the opening, then disappears inside.
    fall = min(1.35, max(0, (t - .5) / (ACCEPT_DROP - .5)) ** 2)
    shown = 1 if t <= ACCEPT_DROP else 0
    out['ingot'] = {'position': [6.5 * fall, -2.3 * fall, -1.9 * fall], 'scale': [shown] * 3}
    return out


# The slam: the coffer is whirled overhead on a paid-out chain (two turns), the aim locks with it
# swung behind, and it comes down over the top in front, then is hauled back in.
def attack(t):
    tracks = {
        'root': ('position', keys((0, Z3), (.2, [0, -.4, 1]), (ATTACK_COMMIT, [0, -.4, 2]), (ATTACK_HIT, [0, -1, -3]),
                                  (1.9, [0, -1, -3]), (2.5, Z3))),
        'body': ('rotation', keys((0, [7, 0, 0]), (.2, [-8, 0, 0]), (ATTACK_COMMIT, [-14, 0, 0]), (ATTACK_HIT, [40, 0, 0]),
                                  (1.9, [40, 0, 0]), (2.2, [22, 0, 0]), (2.5, [7, 0, 0]))),
        'head': ('rotation', keys((0, [-6, 0, 0]), (.2, [6, 0, 0]), (ATTACK_COMMIT, [10, 0, 0]), (ATTACK_HIT, [-30, 0, 0]),
                                  (1.9, [-30, 0, 0]), (2.5, [-6, 0, 0]))),
        'right_arm': ('rotation', keys((0, [-6, 0, 4]), (.2, [-172, 0, 12]), (ATTACK_COMMIT, [-178, 0, 8]),
                                       (ATTACK_HIT, [-98, 0, 4]), (1.9, [-98, 0, 4]), (2.2, [-60, 0, 6]), (2.5, [-6, 0, 4]))),
        'left_arm': ('rotation', keys((0, [-4, 0, -4]), (.2, [-30, 0, -34]), (ATTACK_COMMIT, [-30, 0, -40]),
                                      (ATTACK_HIT, [-20, 0, -20]), (1.9, [-20, 0, -20]), (2.5, [-4, 0, -4]))),
        'left_leg': ('rotation', keys((0, Z3), (.2, [-14, 0, -6]), (ATTACK_COMMIT, [-14, 0, -6]), (ATTACK_HIT, [-32, 0, -4]),
                                      (1.9, [-32, 0, -4]), (2.5, Z3))),
        'right_leg': ('rotation', keys((0, Z3), (.2, [16, 0, 6]), (ATTACK_COMMIT, [18, 0, 6]), (ATTACK_HIT, [28, 0, 4]),
                                       (1.9, [28, 0, 4]), (2.5, Z3))),
        'coat_tail': ('rotation', keys((0, [4, 0, 0]), (.2, [20, 0, 0]), (ATTACK_HIT, [-10, 0, 0]), (1.9, [-10, 0, 0]), (2.5, [4, 0, 0]))),
        'lid': ('rotation', keys((0, Z3), (ATTACK_HIT - .05, Z3), (ATTACK_HIT + .05, [-70, 0, 0]), (1.9, [-70, 0, 0]), (2.2, Z3))),
    }
    out = {b: {kind: f(t)} for b, (kind, f) in tracks.items()}
    # The chain: swung back as the arm rises, whirled twice round overhead (a cone traced by its X and
    # Z tilts, so nothing has to unwind), laid in line for the slam, and let hang again after.
    if t <= .2:
        x, z = 13 + (-75 - 13) * ease(t / .2), 0
    elif t <= ATTACK_COMMIT:
        f = (t - .2) / (ATTACK_COMMIT - .2)
        phi = math.pi + 4 * math.pi * f * (0.6 + 0.4 * f)
        x, z = 75 * math.cos(phi), 75 * math.sin(phi)
    elif t <= ATTACK_HIT:
        x, z = -75 * (1 - ease((t - ATTACK_COMMIT) / (ATTACK_HIT - ATTACK_COMMIT))), 0
    elif t <= 1.9:
        x, z = 0, 0
    else:
        x, z = 13 * ease((t - 1.9) / .6), 0
    # Pay out just the links. The coffer and its lid move as a rigid box on the last link.
    extra = keys((0, [0]), (.2, [12]), (ATTACK_HIT, [9.6]), (1.9, [9.6]), (2.4, [0]))(t)[0]
    out['chain'] = {'rotation': [x, 0, z]}
    out['links'] = {'scale': [1, 1 + extra / 3, 1]}
    out['coffer'] = {'position': [0, -extra, 0]}
    return out


def hurt(t):
    return {'flinch': {'rotation': keys((0, Z3), (.08, [-12, 0, 6]), (.4, Z3))(t)}}


def death(t):
    tracks = {
        'root': ('position', keys((0, Z3), (.3, [0, 0, 1]), (.4, [0, 0, 1]), (.5, [0, -1.5, .5]), (.7, [0, -6, 0]), (1.3, [0, -7, -4]), (1.8, [0, -8, -5]))),
        'body': ('rotation', keys((0, [7, 0, 0]), (.3, [-14, 0, 6]), (.7, [10, 0, 2]), (1.3, [84, 0, -4]), (1.8, [88, 0, -4]))),
        'head': ('rotation', keys((0, Z3), (.3, [14, 0, 0]), (.7, [0, 10, 0]), (1.3, [-20, 30, 0]), (1.8, [-24, 30, 0]))),
        'hat': ('position', keys((0, Z3), (.7, Z3), (1.2, [2, 1, -3]), (1.8, [7, -8, -2]))),
        'left_leg': ('rotation', keys((0, Z3), (.3, [-6, 0, 0]), (.7, [80, 0, -6]), (1.8, [86, 0, -6]))),
        'right_leg': ('rotation', keys((0, Z3), (.3, [6, 0, 0]), (.7, [76, 0, 8]), (1.8, [84, 0, 8]))),
        'right_arm': ('rotation', keys((0, [-6, 0, 4]), (.3, [-30, 0, 20]), (.7, [-24, 0, 50]), (1.3, [-160, 0, 40]), (1.8, [-170, 0, 44]))),
        'left_arm': ('rotation', keys((0, [-4, 0, -4]), (.3, [-40, 0, -20]), (.7, [-24, 0, -44]), (1.0, [-90, 0, -62]), (1.3, [-150, 0, -40]), (1.8, [-166, 0, -44]))),
        'left_hand': ('rotation', keys((0, Z3), (.6, Z3), (.95, [-90, 0, 0]), (1.8, [-90, 0, 0]))),
        'chain': ('rotation', keys((0, [13, 0, 0]), (.7, [-20, 0, 0]), (1.0, [-50, 0, 0]), (1.3, [-10, 0, 0]), (1.8, [-14, 0, 0]))),
        # The coffer bursts open as it falls.
        'lid': ('rotation', keys((0, Z3), (1.1, Z3), (1.3, [-50, 0, 0]), (1.8, [-40, 0, 0]))),
        'coat_tail': ('rotation', keys((0, Z3), (.6, [45, 0, 0]), (.9, [30, 0, 0]), (1.3, [-30, 0, 0]), (1.8, [-36, 0, 0]))),
    }
    return {b: {kind: f(t)} for b, (kind, f) in tracks.items()}


CLIPS = {
    # name: (function, length in seconds, loop)
    'idle': (idle, 3.0, True),
    'walk': (walk, WALK_LENGTH, True),
    'demand': (demand, 2.0, True),
    'impatient': (impatient, 1.0, True),
    'accept': (accept, 2.0, False),
    'attack': (attack, 2.5, False),
    'hurt': (hurt, 0.4, False),
    'death': (death, 1.8, 'hold_on_last_frame'),
}


def times(length):
    n = round(length / STEP)
    return [stable(i * STEP, 4) for i in range(n + 1)]


def clip_json(name):
    fn, length, loop = CLIPS[name]
    bones = {}
    for t in times(length):
        for bone, channels in fn(t).items():
            for kind, value in channels.items():
                bones.setdefault(bone, {}).setdefault(kind, {})[t] = [stable(v) for v in value]
    if name != 'accept' and name != 'hurt':
        # The paid ingot is hidden in every other clip.
        bones['ingot'] = {'scale': {0.0: [0, 0, 0]}}
    return {'loop': loop, 'animation_length': length, 'bones': bones}


def keyed(clip):
    """JSON form: string times."""
    out = {'loop': clip['loop'], 'animation_length': clip['animation_length'], 'bones': {}}
    for bone in BONE_NAMES:
        if bone not in clip['bones']: continue
        out['bones'][bone] = {}
        for kind in ('rotation', 'position', 'scale'):
            if kind in clip['bones'][bone]:
                out['bones'][bone][kind] = {repr(float(t)): v for t, v in sorted(clip['bones'][bone][kind].items())}
    return out


# ───────────────────────────── GeckoLib math (from the Hollow undead exporter) ─────────────────────────────
def mul(a, b):
    return [[sum(a[i][k] * b[k][j] for k in range(4)) for j in range(4)] for i in range(4)]


def translate(v):
    return [[1, 0, 0, v[0]], [0, 1, 0, v[1]], [0, 0, 1, v[2]], [0, 0, 0, 1]]


def rotate(axis, angle):
    c, s = math.cos(angle), math.sin(angle)
    if axis == 0: return [[1, 0, 0, 0], [0, c, -s, 0], [0, s, c, 0], [0, 0, 0, 1]]
    if axis == 1: return [[c, 0, s, 0], [0, 1, 0, 0], [-s, 0, c, 0], [0, 0, 0, 1]]
    return [[c, -s, 0, 0], [s, c, 0, 0], [0, 0, 1, 0], [0, 0, 0, 1]]


def scale(v):
    return [[v[0], 0, 0, 0], [0, v[1], 0, 0], [0, 0, v[2], 0], [0, 0, 0, 1]]


def apply(m, p):
    return [m[i][0] * p[0] + m[i][1] * p[1] + m[i][2] * p[2] + m[i][3] for i in range(3)]


def sample(channel, time, fallback):
    if not channel: return fallback
    ks = sorted((float(t), v) for t, v in channel.items())
    if time <= ks[0][0]: return ks[0][1]
    for (a, av), (b, bv) in zip(ks, ks[1:]):
        if time <= b:
            f = (time - a) / (b - a)
            return [x + (y - x) * f for x, y in zip(av, bv)]
    return ks[-1][1]


def rotation(r):
    # GeckoLib: X and Y negated at load, applied Z, Y, X.
    return mul(mul(rotate(2, math.radians(r[2])), rotate(1, math.radians(-r[1]))), rotate(0, math.radians(-r[0])))


def pose(bones, clip, time, gecko):
    """World matrix per bone; `gecko` applies GeckoLib's pivot/position X mirror."""
    flip = -1 if gecko else 1
    out = {}
    for bone in bones:
        ch = clip['bones'].get(bone['name'], {})
        r = sample(ch.get('rotation'), time, [0, 0, 0])
        p = sample(ch.get('position'), time, [0, 0, 0])
        s = sample(ch.get('scale'), time, [1, 1, 1])
        pv = bone['pivot']
        pv = [flip * pv[0], pv[1], pv[2]]
        local = translate([flip * p[0], p[1], p[2]])
        for m in (translate(pv), rotation(r), scale(s), translate([-v for v in pv])):
            local = mul(local, m)
        out[bone['name']] = mul(out[bone['parent']], local) if 'parent' in bone else local
    return out


def viewer_quads(c, W, H):
    x, y, z = c['origin']; w, h, d = c['size']; X, Y, Z = x + w, y + h, z + d
    corners = {
        'north': [[x, y, z], [X, y, z], [X, Y, z], [x, Y, z]],
        'south': [[X, y, Z], [x, y, Z], [x, Y, Z], [X, Y, Z]],
        'east': [[X, y, z], [X, y, Z], [X, Y, Z], [X, Y, z]],
        'west': [[x, y, Z], [x, y, z], [x, Y, z], [x, Y, Z]],
        'up': [[x, Y, z], [X, Y, z], [X, Y, Z], [x, Y, Z]],
        'down': [[x, y, Z], [X, y, Z], [X, y, z], [x, y, z]]}
    for face, pts in corners.items():
        (u, v), (fw, fh) = c['uv'][face]['uv'], c['uv'][face]['uv_size']
        uvs = [(u, v + fh), (u + fw, v + fh), (u + fw, v), (u, v)]
        yield face, pts, [(a / W, b / H) for a, b in uvs]


def gecko_quads(c, W, H):
    (ox, oy, oz), (w, h, d) = c['origin'], c['size']
    ox = -(ox + w)
    blb, brb = [ox, oy, oz], [ox, oy, oz + d]
    tlb, trb = [ox, oy + h, oz], [ox, oy + h, oz + d]
    tlf, trf = [ox + w, oy + h, oz], [ox + w, oy + h, oz + d]
    blf, brf = [ox + w, oy, oz], [ox + w, oy, oz + d]
    quads = {'west': [trb, tlb, blb, brb], 'east': [tlf, trf, brf, blf], 'north': [tlb, tlf, blf, blb],
             'south': [trf, trb, brb, brf], 'up': [trb, trf, tlf, tlb], 'down': [blb, blf, brf, brb]}
    for face, pts in quads.items():
        (u, v), (us, vs) = c['uv'][face]['uv'], c['uv'][face]['uv_size']
        u0, u1, v0, v1 = (u + us) / W, u / W, v / H, (v + vs) / H
        yield face, pts, [(u0, v0), (u1, v0), (u1, v1), (u0, v1)]


def mirror_geo(geo):
    geo = json.loads(json.dumps(geo))
    for bone in geo['minecraft:geometry'][0]['bones']:
        bone['pivot'] = [stable(-bone['pivot'][0]), stable(bone['pivot'][1]), stable(bone['pivot'][2])]
        for c in bone.get('cubes', []):
            (x, y, z), (w, h, d) = c['origin'], c['size']
            c['origin'] = [stable(-(x + w)), stable(y), stable(z)]
            for face in c['uv'].values():
                (u, v), (fw, fh) = face['uv'], face['uv_size']
                face['uv'], face['uv_size'] = [u + fw, v], [-fw, fh]
    return geo


def mirror_clip(clip):
    clip = json.loads(json.dumps(clip))
    for channels in clip['bones'].values():
        for kind, ks in channels.items():
            for t, v in ks.items():
                ks[t] = [stable(-v[0]), stable(v[1]), stable(v[2])] if kind == 'position' else [stable(x) for x in v]
    return clip


def verify(geo, clips, runtime_geo, runtime_clips):
    """Every textured quad GeckoLib builds must equal the authored one."""
    bones = geo['minecraft:geometry'][0]['bones']
    rbones = runtime_geo['minecraft:geometry'][0]['bones']
    worst = 0
    vc = [(b['name'], c) for b in bones for c in b.get('cubes', [])]
    gc = [(b['name'], c) for b in rbones for c in b.get('cubes', [])]
    for name, clip in clips.items():
        length = clip['animation_length']
        for time in [length * i / 5 for i in range(6)]:
            a, b = pose(bones, clip, time, False), pose(rbones, runtime_clips[name], time, True)
            for (bone, v), (_, g) in zip(vc, gc):
                expected = {f: [(apply(a[bone], p), q) for p, q in zip(pts, uv)] for f, pts, uv in viewer_quads(v, TEX_W, TEX_H)}
                for face, pts, uv in gecko_quads(g, TEX_W, TEX_H):
                    for p, q in zip(pts, uv):
                        gp = apply(b[bone], p)
                        worst = max(worst, min(max(max(abs(i - j) for i, j in zip(gp, wp)) / 16,
                                                   max(abs(q[0] - wq[0]) * TEX_W, abs(q[1] - wq[1]) * TEX_H))
                                               for wp, wq in expected[face]))
    if worst > 2e-3: raise SystemExit(f'GeckoLib pose differs from the authored model by {worst:.4f}')
    return worst


def centroid(bones, matrices, bone_name):
    pts = []
    for bone in bones:
        if bone['name'] != bone_name: continue
        for c in bone['cubes']:
            (x, y, z), (w, h, d) = c['origin'], c['size']
            pts.append(apply(matrices[bone_name], [x + w / 2, y + h / 2, z + d / 2]))
    return [sum(p[i] for p in pts) / len(pts) for i in range(3)]


def lowest(bones, matrices, bone_name):
    low = 1e9
    for bone in bones:
        if bone['name'] != bone_name: continue
        for c in bone['cubes']:
            (x, y, z), (w, h, d) = c['origin'], c['size']
            for cx in (x, x + w):
                for cy in (y, y + h):
                    for cz in (z, z + d):
                        low = min(low, apply(matrices[bone_name], [cx, cy, cz])[1])
    return low


# ───────────────────────────── outputs ─────────────────────────────
def build():
    uv, _ = layout()
    tex, glow = textures(uv)
    geo = geometry(uv)
    clips = {name: clip_json(name) for name in CLIPS}
    runtime_geo = mirror_geo(geo)
    runtime_clips = {name: mirror_clip(c) for name, c in clips.items()}
    worst = verify(geo, clips, runtime_geo, runtime_clips)

    bones = geo['minecraft:geometry'][0]['bones']
    # Nothing sinks into the floor in any clip (the coffer may bite a little into it on the slam).
    for name, clip in clips.items():
        for t in times(clip['animation_length']):
            m = pose(bones, clip, t, False)
            if name == 'attack':
                # The last link stays on the box and the box keeps its dimensions throughout the swing.
                link = apply(m['links'], [6, 6, 0])
                box = apply(m['coffer'], [6, 6, 0])
                bottom = apply(m['coffer'], [6, 1, 0])
                if math.dist(link, box) > .003 or abs(math.dist(box, bottom) - 5) > .003:
                    raise SystemExit(f'Windup at {t}s: broken chain or stretched coffer')
            for b in bones:
                if not b.get('cubes') or b['name'] == 'ingot': continue
                low = lowest(bones, m, b['name'])
                if low < (-2.5 if b['name'] in ('coffer', 'lid') else -1.0):
                    raise SystemExit(f'{name} at {t}s: {b["name"]} sinks {-low:.2f} px into the floor')
    hit_pose = pose(bones, clips['attack'], ATTACK_HIT, False)
    coffer = centroid(bones, hit_pose, 'coffer')
    coffer_low = lowest(bones, hit_pose, 'coffer')
    offered = pose(bones, clips['demand'], 0, False)
    dish = apply(offered['left_hand'], [-6, 7.5, -3])
    drop = pose(bones, clips['accept'], ACCEPT_DROP, False)
    opening = apply(drop['coffer'], [6, 5, 0])
    if math.dist(centroid(bones, drop, 'ingot'), opening) > .25:
        raise SystemExit('The ingot misses the coffer')

    def socket(name, point):
        values = (stable(point[0] / 16), stable(point[1] / 16), stable(-point[2] / 16))
        return f'    public static final double[] {name} = {{' + ', '.join(f'{v:.3f}' for v in values) + '};\n'

    stride = 2 * 2 * 11 * math.sin(math.radians(LEG_SWING)) / 16 / WALK_LENGTH
    ticks = {name: round(length * 20) for name, (_, length, _) in CLIPS.items()}
    java = (
        'package com.anton.elementalwands.entity.cinder;\n\n'
        '/** Generated by art/burned_court/build_art.py from the installed clips; do not edit. */\n'
        'public final class TitheCollectorClips {\n'
        '    /** Clip lengths in ticks. */\n'
        f'    public static final int IDLE = {ticks["idle"]}, WALK = {ticks["walk"]}, DEMAND = {ticks["demand"]}, '
        f'IMPATIENT = {ticks["impatient"]},\n'
        f'            ACCEPT = {ticks["accept"]}, ATTACK = {ticks["attack"]}, HURT = {ticks["hurt"]}, DEATH = {ticks["death"]};\n'
        '    /** The slam: its aim locks on COMMIT and the coffer lands on HIT (attack ticks). */\n'
        f'    public static final int COMMIT = {round(ATTACK_COMMIT * 20)}, HIT = {round(ATTACK_HIT * 20)};\n'
        '    /** The accept clip\'s tick on which the paid ingot drops into the coffer. */\n'
        f'    public static final int ACCEPT_DROP = {round(ACCEPT_DROP * 20)};\n'
        '    /** Walk speed (blocks/s) at which the planted foot stays still at 1x playback. */\n'
        f'    public static final double STRIDE = {stride:.4f};\n'
        '    /** Sockets for the offered dish, falling ingot and impact (blocks: right, up, forward). */\n'
        + socket('DISH', dish) + socket('OPENING', opening) + socket('COFFER', coffer) +
        '    /** Height (blocks) of the coffer\'s lowest corner on the hit tick: it meets the ground. */\n'
        f'    public static final double COFFER_FLOOR = {stable(coffer_low / 16):.3f};\n\n'
        '    private TitheCollectorClips() {}\n'
        '}\n')

    files = {
        ASSETS / f'geckolib/models/{NAME}.geo.json': (json.dumps(runtime_geo, indent=1) + '\n').encode(),
        ASSETS / f'geckolib/animations/{NAME}.animation.json': (json.dumps({'format_version': '1.8.0', 'animations': {
            f'animation.{NAME}.{name}': keyed(c) for name, c in runtime_clips.items()}}, separators=(',', ':')) + '\n').encode(),
        ASSETS / f'textures/entity/{NAME}.png': png(tex),
        ASSETS / f'textures/entity/{NAME}_glowmask.png': png(glow),
        ASSETS / f'textures/item/{NAME}_spawn_egg.png': png(spawn_egg()),
        JAVA: java.encode(),
    }
    return files, dict(geo=geo, clips=clips, tex=tex, glow=glow, worst=worst, coffer=coffer, coffer_low=coffer_low)


# ───────────────────────────── review renders ─────────────────────────────
def render(data, clip, time, yaw, size=360, ppx=6, scale_figure=False):
    import numpy as np
    geo, tex, glow = data['geo'], data['tex'], data['glow']
    T = np.asarray(tex, dtype=np.float32)
    G = np.asarray(glow, dtype=np.float32)
    bones = geo['minecraft:geometry'][0]['bones']
    mats = pose(bones, data['clips'][clip] if clip else {'bones': {}}, time, False)
    if clip is None or clip not in ('accept',):
        mats['ingot'] = mul(mats['ingot'], scale([0, 0, 0]))
    # Orthographic camera orbiting the feet; yaw 0 looks at the creature's face from in front (-Z).
    a = math.radians(yaw)
    eye_dir = np.array([-math.sin(a), 0.35, -math.cos(a)])
    zc = eye_dir / np.linalg.norm(eye_dir)
    xc = np.cross([0, 1, 0], zc); xc /= np.linalg.norm(xc)
    yc = np.cross(zc, xc)
    centre = np.array([0, 23 if clip == 'attack' else 17, -4.0])
    img = np.zeros((size, size, 3), np.float32)
    img[:] = np.linspace([52, 30, 28], [26, 18, 20], size)[:, None, :]
    depth = np.full((size, size), -1e9, np.float32)
    light = {'up': 1.0, 'down': .5, 'north': .82, 'south': .82, 'east': .66, 'west': .66}

    def project(p):
        q = np.array(p) - centre
        return np.array([size / 2 + q @ xc * ppx, size * .55 - q @ yc * ppx, q @ zc])

    tris = []
    for bone in bones:
        for c in bone.get('cubes', []):
            for face, pts, uvs in viewer_quads(c, TEX_W, TEX_H):
                wp = [apply(mats[bone['name']], p) for p in pts]
                tris.append((face, [project(p) for p in wp], uvs))
    if scale_figure:
        # A player-sized silhouette beside it for scale (1.8 blocks).
        for o, s, col in [([-22, 0, -2], [8, 12, 4], (60, 64, 100)), ([-22, 12, -2], [8, 12, 4], (31, 123, 130)),
                          ([-22, 24, -4], [8, 8, 8], (161, 115, 82))]:
            x, y, z = o; X, Y, Z = x + s[0], y + s[1], z + s[2]
            for face, pts in [('north', [[x, y, z], [X, y, z], [X, Y, z], [x, Y, z]]), ('east', [[X, y, z], [X, y, Z], [X, Y, Z], [X, Y, z]]),
                              ('west', [[x, y, Z], [x, y, z], [x, Y, z], [x, Y, Z]]), ('up', [[x, Y, z], [X, Y, z], [X, Y, Z], [x, Y, Z]]),
                              ('south', [[X, y, Z], [x, y, Z], [x, Y, Z], [X, Y, Z]])]:
                tris.append((face, [project(p) for p in pts], col))
    for face, P, uvs in tris:
        for tri in ((0, 1, 2), (0, 2, 3)):
            A, B, C = (P[i] for i in tri)
            x0, x1 = int(max(0, min(A[0], B[0], C[0]))), int(min(size - 1, max(A[0], B[0], C[0]) + 1))
            y0, y1 = int(max(0, min(A[1], B[1], C[1]))), int(min(size - 1, max(A[1], B[1], C[1]) + 1))
            if x1 < x0 or y1 < y0: continue
            den = (B[1] - C[1]) * (A[0] - C[0]) + (C[0] - B[0]) * (A[1] - C[1])
            if abs(den) < 1e-9: continue
            xs, ys = np.meshgrid(np.arange(x0, x1 + 1) + .5, np.arange(y0, y1 + 1) + .5)
            w0 = ((B[1] - C[1]) * (xs - C[0]) + (C[0] - B[0]) * (ys - C[1])) / den
            w1 = ((C[1] - A[1]) * (xs - C[0]) + (A[0] - C[0]) * (ys - C[1])) / den
            w2 = 1 - w0 - w1
            inside = (w0 >= -1e-6) & (w1 >= -1e-6) & (w2 >= -1e-6)
            if not inside.any(): continue
            z = w0 * A[2] + w1 * B[2] + w2 * C[2]
            sub = depth[y0:y1 + 1, x0:x1 + 1]
            ok = inside & (z > sub)
            if isinstance(uvs, tuple):
                col = np.broadcast_to(np.array(uvs, np.float32) * light[face], ok.shape + (3,))
                alpha = np.full(ok.shape, 255.0); emit = np.zeros(ok.shape + (3,))
            else:
                U = [uvs[i] for i in tri]
                u = w0 * U[0][0] + w1 * U[1][0] + w2 * U[2][0]
                v = w0 * U[0][1] + w1 * U[1][1] + w2 * U[2][1]
                ti = np.clip((v * TEX_H).astype(int), 0, TEX_H - 1)
                tj = np.clip((u * TEX_W).astype(int), 0, TEX_W - 1)
                texel = T[ti, tj]
                alpha = texel[..., 3]
                g = G[ti, tj]
                col = texel[..., :3] * light[face]
                emit = g[..., :3] * (g[..., 3:4] / 255)
            ok &= alpha > 127
            col = np.minimum(255, col + emit * .9)
            sub[ok] = z[ok]
            img[y0:y1 + 1, x0:x1 + 1][ok] = col[ok]
    # Ground line.
    g = project([0, 0, 0])[1]
    if 0 < g < size: img[int(g), :, :] = np.maximum(img[int(g), :, :], 70)
    return Image.fromarray(img.astype('uint8'))


def sheet(frames, cols, label_h=0):
    w, h = frames[0].size
    rows = (len(frames) + cols - 1) // cols
    out = Image.new('RGB', (w * cols, h * rows), (20, 14, 16))
    for i, f in enumerate(frames):
        out.paste(f, ((i % cols) * w, (i // cols) * h))
    return out


def review(data):
    REVIEW.mkdir(parents=True, exist_ok=True)
    written = []
    turn = [render(data, 'idle', 0, yaw, scale_figure=(yaw == 30)) for yaw in (0, 30, 90, 150, 180, 270)]
    p = REVIEW / 'turnaround.png'; sheet(turn, 3).save(p); written.append(p)
    close = render(data, 'idle', 0, 20, size=420, ppx=10)
    p = REVIEW / 'face_closeup.png'; close.crop((60, 0, 360, 260)).resize((600, 520), Image.NEAREST).save(p); written.append(p)
    for name, (_, length, _) in CLIPS.items():
        n = 8 if length > 1 else 6
        ts = [length * i / n for i in range(n)] + ([length] if name in ('accept', 'attack', 'death', 'hurt') else [])
        if name == 'accept': ts = [0, .25, .45, .55, .65, .7, .75, .85, 1.3, 2]
        yaw = {'attack': 70, 'death': 60, 'walk': 70, 'accept': 25, 'demand': 25, 'impatient': 25}.get(name, 30)
        frames = [render(data, name, t, yaw, size=300, ppx=3.5 if name == 'attack' else 5) for t in ts]
        p = REVIEW / f'clip_{name}.png'; sheet(frames, min(len(frames), 5)).save(p); written.append(p)
    # The slam's key poses from the side, at the moments the server cares about.
    keyp = [render(data, 'attack', t, 90, size=320, ppx=4) for t in (0, .2, .5, ATTACK_COMMIT, 1.1, ATTACK_HIT, 1.9, 2.4)]
    p = REVIEW / 'slam_keyposes_side.png'; sheet(keyp, 4).save(p); written.append(p)
    tex = data['tex'].resize((TEX_W * 4, TEX_H * 4), Image.NEAREST)
    p = REVIEW / 'texture_x4.png'; tex.save(p); written.append(p)
    return written


if __name__ == '__main__':
    ap = argparse.ArgumentParser()
    ap.add_argument('--check', action='store_true', help='compare the installed files without writing')
    ap.add_argument('--review', action='store_true', help='also render review pictures (local only)')
    args = ap.parse_args()
    files, data = build()
    print(f'GeckoLib quads match the authored model (max error {data["worst"]:.5f}); '
          f'coffer on the hit tick at {[round(v / 16, 2) for v in data["coffer"]]} blocks, lowest corner {data["coffer_low"] / 16:.2f}')
    stale = []
    for path, blob in files.items():
        if args.check:
            if not path.exists() or path.read_bytes() != blob: stale.append(path)
        else:
            path.parent.mkdir(parents=True, exist_ok=True)
            path.write_bytes(blob)
    if stale: raise SystemExit('Stale Tithe Collector export: ' + ', '.join(str(p.relative_to(ROOT)) for p in stale))
    print('Tithe Collector assets ' + ('verified' if args.check else 'installed'))
    if args.review:
        for p in review(data): print('  review:', p.relative_to(ROOT))
