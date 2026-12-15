"""Pixel painters for the Stone faction: the Guardian's warm church stone with olive moss,
a bronze bell gone green in streaks, and the congregation's carved faces.

Every painter is `fn(cube, face, x, y, w, h)` for one texel of one face; `y` 0 is the face's
top row on side faces. Noise is hashed from the cube's stable seed, so output never varies.
"""
from rig import hexrgb, noise, ramp

STONE = [hexrgb(c) for c in ('#4a4744', '#57534f', '#635f5a', '#6f6a65', '#7b7671', '#87827c', '#9a958e')]
STONE_DARK = [hexrgb(c) for c in ('#2f2d2b', '#393634', '#43403d', '#4d4a47', '#5a5652', '#67625d')]
MOSS = [hexrgb(c) for c in ('#3c3e20', '#474925', '#585c2e', '#6b7038')]
LICHEN = [hexrgb(c) for c in ('#8f8e74', '#a7a589')]
BRONZE = [hexrgb(c) for c in ('#2e1f10', '#3f2c15', '#52391b', '#654722', '#79572b', '#926b37', '#bf9550')]
VERDIGRIS = [hexrgb(c) for c in ('#35574b', '#467565', '#5b917d', '#78ad97')]
IRON = [hexrgb(c) for c in ('#2b2b2e', '#3a3a3f', '#4a4a50', '#6a5a4a')]
CRACK = hexrgb('#1c130b')
GLOW = [hexrgb(c) for c in ('#a9cdf2', '#d8ecff')]
FACE_SIDES = {'north': 0, 'south': 1, 'east': 2, 'west': 3, 'up': 4, 'down': 5}


def fid(face):
    return FACE_SIDES[face]


def stone_value(cube, face, x, y, w, h, lift=0.0):
    s = cube.seed
    v = 0.2 + 0.42 * noise(s, fid(face), x // 2, y // 2, 1) + 0.22 * noise(s, fid(face), x, y, 2)
    if face == 'up':
        v += 0.12
    elif face == 'down':
        v -= 0.22
    elif h > 2:
        v += 0.08 * (1 - y / (h - 1)) - 0.04
    return v + lift


def crack_path(cube, face, w, h, salt=7):
    """A jagged line of texels down a face, or nothing; cached per face."""
    key = ('crack', salt, face)
    cache = cube.__dict__.setdefault('_cache', {})
    if key in cache:
        return cache[key]
    path = set()
    if w >= 3 and h >= 3 and noise(cube.seed, fid(face), salt) > 0.55:
        x = 1 + int(noise(cube.seed, fid(face), salt, 1) * (w - 2))
        length = 2 + int(noise(cube.seed, fid(face), salt, 2) * (h - 1))
        for y in range(min(h, length)):
            path.add((x, y))
            step = noise(cube.seed, fid(face), salt, y + 3)
            if step < 0.3 and x > 0:
                x -= 1
                path.add((x, y))
            elif step > 0.7 and x < w - 1:
                x += 1
                path.add((x, y))
    cache[key] = path
    return path


def moss_at(cube, face, x, y, w, h, amount):
    s = cube.seed
    if face == 'up':
        return noise(s, 4, x // 2, y // 2, 9) < amount * 0.8
    if face == 'down':
        return False
    creep = amount * (0.9 - y * 0.45)
    return y < 2 and noise(s, fid(face), x, y // 2, 9) < creep


def stone(cube, face, x, y, w, h, palette=STONE, moss=0.32, lift=0.0):
    if (x, y) in crack_path(cube, face, w, h):
        return palette[0][0] - 14, palette[0][1] - 14, palette[0][2] - 14
    if (x - 1, y) in crack_path(cube, face, w, h):
        return palette[-1]
    if moss_at(cube, face, x, y, w, h, moss):
        return ramp(MOSS, noise(cube.seed, fid(face), x, y, 11))
    if noise(cube.seed, fid(face), x, y, 13) < 0.025:
        return ramp(LICHEN, noise(cube.seed, x, y, 14))
    return ramp(palette, stone_value(cube, face, x, y, w, h, lift) * 0.95)


def shell(cube, face, x, y, w, h):
    return stone(cube, face, x, y, w, h, STONE_DARK, moss=0.12, lift=0.05)


def leg(cube, face, x, y, w, h):
    if face not in ('up', 'down') and y >= h - 1:
        return STONE[5]
    return stone(cube, face, x, y, w, h, STONE_DARK, moss=0.0, lift=0.1)


def claw(cube, face, x, y, w, h):
    tip = cube.detail.get('tip')
    v = stone_value(cube, face, x, y, w, h, 0.15)
    if tip and face == 'north':
        v += 0.25
    return ramp(STONE, v * 0.95)


def eye(cube, face, x, y, w, h):
    if face in ('north', 'up') and x == 0 and y == 0:
        return (226, 226, 214)
    return (18, 17, 16)


def bronze(cube, face, x, y, w, h):
    s = cube.seed
    crack = cube.detail.get('crack')
    if crack and face == crack:
        cx = int(w * 0.4)
        # The famous crack: up from the lip, wandering, with a lit edge.
        line = cx + int(round((noise(s, 31, y // 2) - 0.5) * 2))
        reach = h if cube.detail.get('crack_full') else max(1, h - 1)
        if y >= h - reach and x == line:
            return CRACK
        if y >= h - reach and x == line + 1:
            return BRONZE[6]
    if cube.detail.get('inner') == face or face == 'down':
        return ramp(BRONZE[:3], 0.3 + 0.7 * noise(s, fid(face), x, y, 3))
    v = 0.30 + 0.12 * noise(s, fid(face), x // 2, y // 2, 1) + 0.08 * noise(s, fid(face), x, y, 2)
    if face == 'up':
        v += 0.12
    elif h > 1:
        if y == 0:
            v += 0.32  # a raised ring catches the light
        if y == h - 1:
            v -= 0.18
        if w > 3 and x == max(1, w // 3):
            v += 0.22  # the polished sheen down one side
    # Verdigris runs down from the top in streaks and gathers on upward faces.
    drip = noise(s, fid(face), x, 21)
    if face == 'up' and noise(s, 4, x // 2, y // 2, 22) < 0.3:
        return ramp(VERDIGRIS, noise(s, x, y, 23))
    if face not in ('up', 'down') and drip > 0.8 and y < 1 + int((drip - 0.8) * 25):
        return ramp(VERDIGRIS, 0.2 + 0.6 * noise(s, x, y, 24))
    return ramp(BRONZE[1:], v)


def bell_in(cube, face, x, y, w, h):
    return ramp(BRONZE[:3], 0.2 + 0.6 * noise(cube.seed, fid(face), x, y, 3))


def iron(cube, face, x, y, w, h):
    if noise(cube.seed, fid(face), x, y, 5) < 0.18:
        return IRON[3]
    return ramp(IRON[:3], noise(cube.seed, fid(face), x // 2, y, 6))


def robe(cube, face, x, y, w, h):
    """Carved cloth: stone with fold grooves running down the hanging faces."""
    if face in ('north', 'south', 'east', 'west') and (x + cube.seed) % 3 == 0 and y > 0:
        base = stone_value(cube, face, x, y, w, h, -0.18)
        return ramp(STONE, base)
    if face not in ('up', 'down') and y == h - 1 and cube.detail.get('hem'):
        return STONE[1]
    return stone(cube, face, x, y, w, h, STONE, moss=0.18)


def skin(cube, face, x, y, w, h):
    return ramp(STONE, stone_value(cube, face, x, y, w, h, 0.18) * 0.9)


def head(cube, face, x, y, w, h):
    """A worn, carved face with closed eyes; the other sides are plain stone and a veil."""
    if face != 'north':
        return stone(cube, face, x, y, w, h, STONE, moss=0.4, lift=0.05)
    base = ramp(STONE, stone_value(cube, face, x, y, w, h, 0.2) * 0.85)
    mid = w // 2
    left, right = (mid - 3, mid - 2), (mid + 1, mid + 2)
    if y == 2 and 0 < x < w - 1:
        return STONE[2]  # brow shadow
    if y == 3 and (x in left or x in right):
        return STONE[0]  # closed eyes
    if 3 <= y <= 4 and x in (mid - 1, mid):
        return STONE[5] if x == mid - 1 else STONE[3]  # nose
    if y == 5 and x in (mid - 1, mid):
        return STONE[1]  # mouth
    if y == 0:
        return STONE[2]
    return base


def crust(cube, face, x, y, w, h):
    """Weathered outer stone that cracks away on waking: darker, mossier, lichened."""
    s = cube.seed
    if noise(s, fid(face), x, y, 41) < 0.12:
        return ramp(LICHEN, noise(s, x, y, 42))
    if moss_at(cube, face, x, y, w, h, 0.55) or noise(s, fid(face), x // 2, y // 2, 43) < 0.18:
        return ramp(MOSS, noise(s, fid(face), x, y, 44))
    return ramp(STONE[:5], stone_value(cube, face, x, y, w, h, -0.05))


def glow(cube, face, x, y, w, h):
    return GLOW[1] if face == 'north' else GLOW[0]


PAINTERS = {
    'stone': stone, 'shell': shell, 'leg': leg, 'claw': claw, 'eye': eye,
    'bronze': bronze, 'bell_in': bell_in, 'iron': iron,
    'robe': robe, 'skin': skin, 'head': head, 'crust': crust, 'glow': glow,
}
