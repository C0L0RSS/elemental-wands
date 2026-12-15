"""Shared pieces of the Stone faction's art: a small GeckoLib model builder, a pixel painter,
clip sampling, and a software renderer that draws what GeckoLib draws.

Convention: these files are written the way hand-authored GeckoLib files are, NOT pre-mirrored
like the Hollow undead's. GeckoLib mirrors X on geometry, pivots and positions and swaps each
face's U, so the game shows the mirror image of the authored X axis. The renderer here applies
that same mirror (see `gecko_quads` and `pose`), so review pictures show what the game draws.

Rotation signs as GeckoLib applies them: +X tips a bone's top toward the front (-Z), so an arm
hanging down swings backward; a forward reach is negative X.
"""
import json
import math

# ---------------------------------------------------------------- hashing (stable everywhere)

def hash_u32(*values):
    h = 0x811C9DC5
    for v in values:
        v = int(v) & 0xFFFFFFFF
        for shift in (0, 8, 16, 24):
            h ^= (v >> shift) & 0xFF
            h = (h * 0x01000193) & 0xFFFFFFFF
    h ^= h >> 15
    h = (h * 0x2C1B3C6D) & 0xFFFFFFFF
    h ^= h >> 12
    h = (h * 0x297A2D39) & 0xFFFFFFFF
    h ^= h >> 15
    return h


def noise(*values):
    """A stable value in [0, 1)."""
    return hash_u32(*values) / 4294967296.0


def hexrgb(text):
    text = text.lstrip('#')
    return tuple(int(text[i:i + 2], 16) for i in (0, 2, 4))


def r4(value):
    """Rounded for files: the same digits on every machine, and never -0.0."""
    return round(value, 4) + 0.0

# ---------------------------------------------------------------- model

FACES = ('north', 'south', 'east', 'west', 'up', 'down')


class Cube:
    def __init__(self, origin, size, material, detail=None, faces=FACES):
        self.origin = list(origin)
        self.size = list(size)
        self.material = material
        self.detail = detail or {}
        self.faces = faces
        self.uv = {}


class Bone:
    def __init__(self, name, parent, pivot):
        self.name, self.parent, self.pivot = name, parent, list(pivot)
        self.cubes = []


class Model:
    def __init__(self, name):
        self.name = name
        self.bones = []
        self.by_name = {}

    def bone(self, name, parent, pivot):
        b = Bone(name, parent, pivot)
        assert name not in self.by_name, name
        if parent is not None:
            assert parent in self.by_name, parent
        self.bones.append(b)
        self.by_name[name] = b
        return b

    def cube(self, bone, origin, size, material, detail=None, faces=FACES):
        c = Cube(origin, size, material, detail, faces)
        c.seed = hash_u32(len(self.bones), sum(len(b.cubes) for b in self.bones), *self.name.encode())
        for s in size:
            assert s > 0 and abs(s - round(s)) < 1e-9, (bone, size)
        self.by_name[bone].cubes.append(c)
        return c

    def mirror_x(self, src, dst, parent):
        """Copies bone `src` (and its cubes) to `dst` across X = 0, in authored space."""
        b = self.by_name[src]
        n = self.bone(dst, parent, [-b.pivot[0], b.pivot[1], b.pivot[2]])
        for c in b.cubes:
            (x, y, z), (w, h, d) = c.origin, c.size
            detail = dict(c.detail)
            detail['mirrored'] = True
            self.cube(dst, [-(x + w), y, z], [w, h, d], c.material, detail, c.faces)
        return n


def face_size(cube, face):
    w, h, d = (int(round(v)) for v in cube.size)
    return {'north': (w, h), 'south': (w, h), 'east': (d, h), 'west': (d, h),
            'up': (w, d), 'down': (w, d)}[face]


def pack(model, width, height):
    """Shelf-packs every face into the atlas, in model order (stable)."""
    items = []
    for bi, bone in enumerate(model.bones):
        for ci, cube in enumerate(bone.cubes):
            for face in cube.faces:
                fw, fh = face_size(cube, face)
                items.append((fh, fw, bi, ci, face, cube))
    # Tallest first keeps shelves tight; ties keep model order.
    items.sort(key=lambda it: (-it[0], -it[1], it[2], it[3], FACES.index(it[4])))
    x = y = shelf = 0
    for fh, fw, bi, ci, face, cube in items:
        if x + fw > width:
            x, y, shelf = 0, y + shelf + 1, 0
        if y + fh > height:
            raise ValueError(f'{model.name}: atlas {width}x{height} too small')
        cube.uv[face] = (x, y, fw, fh)
        x += fw + 1
        shelf = max(shelf, fh)


def geo_json(model, width, height, bounds):
    bones = []
    for bone in model.bones:
        out = {'name': bone.name}
        if bone.parent:
            out['parent'] = bone.parent
        out['pivot'] = [r4(v) for v in bone.pivot]
        cubes = []
        for c in bone.cubes:
            uv = {}
            for face in c.faces:
                u, v, fw, fh = c.uv[face]
                uv[face] = {'uv': [u, v], 'uv_size': [fw, fh]}
            cubes.append({'origin': [r4(v) for v in c.origin], 'size': [r4(v) for v in c.size], 'uv': uv})
        if cubes:
            out['cubes'] = cubes
        bones.append(out)
    return {
        'format_version': '1.12.0',
        'minecraft:geometry': [{
            'description': {
                'identifier': 'geometry.' + model.name,
                'texture_width': width, 'texture_height': height,
                'visible_bounds_width': bounds[0], 'visible_bounds_height': bounds[1],
                'visible_bounds_offset': [0, bounds[2], 0]},
            'bones': bones}]}


def dumps(data):
    """Compact but diffable JSON with LF endings."""
    return (json.dumps(data, indent=1, separators=(',', ': ')) + '\n').encode('utf-8')

# ---------------------------------------------------------------- painting

def paint(model, width, height, painters, glow=None):
    """Returns RGBA rows. `painters[material](cube, face, x, y, w, h)` gives an RGB or RGBA."""
    pixels = [[(0, 0, 0, 0)] * width for _ in range(height)]
    glow_pixels = [[(0, 0, 0, 0)] * width for _ in range(height)] if glow is not None else None
    for bone in model.bones:
        for cube in bone.cubes:
            for face in cube.faces:
                u, v, fw, fh = cube.uv[face]
                fn = painters[cube.material]
                for y in range(fh):
                    for x in range(fw):
                        c = fn(cube, face, x, y, fw, fh)
                        if len(c) == 3:
                            c = (c[0], c[1], c[2], 255)
                        pixels[v + y][u + x] = c
                        if glow is not None:
                            g = glow(cube, face, x, y, fw, fh)
                            if g:
                                glow_pixels[v + y][u + x] = c
    return pixels, glow_pixels


def png_bytes(pixels):
    """A PNG written by hand so the bytes never depend on the Pillow version."""
    import struct
    import zlib
    height, width = len(pixels), len(pixels[0])
    raw = bytearray()
    for row in pixels:
        raw.append(0)
        for c in row:
            raw.extend(bytes(c))

    def chunk(kind, data):
        body = kind + data
        return struct.pack('>I', len(data)) + body + struct.pack('>I', zlib.crc32(body) & 0xFFFFFFFF)

    header = struct.pack('>IIBBBBB', width, height, 8, 6, 0, 0, 0)
    return (b'\x89PNG\r\n\x1a\n' + chunk(b'IHDR', header)
            + chunk(b'IDAT', zlib.compress(bytes(raw), 9)) + chunk(b'IEND', b''))


def ramp(colors, t):
    t = min(max(t, 0.0), 0.9999)
    return colors[int(t * len(colors))]

# ---------------------------------------------------------------- clips

class Clip:
    """A clip sampled from `fn(t) -> {bone: (rot, pos, scale)}` at 20 keys a second."""

    def __init__(self, name, length, loop, fn, step=0.05):
        self.name, self.length, self.loop, self.fn, self.step = name, length, loop, fn, step

    def times(self):
        if self.length <= 0:
            return [0.0]
        n = int(round(self.length / self.step))
        return [r4(i * self.length / n) for i in range(n + 1)]

    def to_json(self, prefix, bones):
        out = {}
        frames = [(t, self.fn(t)) for t in self.times()]
        for bone in bones:
            chans = {}
            for kind, idx, rest in (('rotation', 0, (0, 0, 0)), ('position', 1, (0, 0, 0)), ('scale', 2, (1, 1, 1))):
                keys = {}
                for t, pose in frames:
                    val = pose.get(bone, ((0, 0, 0), (0, 0, 0), (1, 1, 1)))[idx]
                    keys[repr(t) if t != int(t) else f'{t:.1f}'] = [r4(v) for v in val]
                values = list(keys.values())
                if all(v == list(rest) for v in values):
                    continue
                if all(v == values[0] for v in values):
                    keys = {'0.0': values[0]}
                chans[kind] = keys
            if chans:
                out[bone] = chans
        data = {'loop': self.loop, 'animation_length': r4(max(self.length, 0.05)), 'bones': out}
        return f'animation.{prefix}.{self.name}', data


def animation_json(prefix, clips, bones):
    anims = {}
    for clip in clips:
        key, data = clip.to_json(prefix, bones)
        anims[key] = data
    return {'format_version': '1.8.0', 'animations': anims}

# Easing helpers for clip functions.

def clamp01(x):
    return min(max(x, 0.0), 1.0)


def smooth(x):
    x = clamp01(x)
    return x * x * (3 - 2 * x)


def span(t, a, b):
    """0 before a, 1 after b, smooth between."""
    return smooth((t - a) / (b - a)) if b > a else (1.0 if t >= b else 0.0)


def lerp(a, b, f):
    return [x + (y - x) * f for x, y in zip(a, b)]


def blend_poses(a, b, f):
    out = {}
    for k in set(a) | set(b):
        pa = a.get(k, ((0, 0, 0), (0, 0, 0), (1, 1, 1)))
        pb = b.get(k, ((0, 0, 0), (0, 0, 0), (1, 1, 1)))
        out[k] = tuple(tuple(lerp(pa[i], pb[i], f)) for i in range(3))
    return out

# ---------------------------------------------------------------- GeckoLib maths (for review renders)

def mat_mul(a, b):
    return [[sum(a[i][k] * b[k][j] for k in range(4)) for j in range(4)] for i in range(4)]


def translate(v):
    return [[1, 0, 0, v[0]], [0, 1, 0, v[1]], [0, 0, 1, v[2]], [0, 0, 0, 1]]


def scale_m(s):
    return [[s[0], 0, 0, 0], [0, s[1], 0, 0], [0, 0, s[2], 0], [0, 0, 0, 1]]


def rot_axis(axis, a):
    c, s = math.cos(a), math.sin(a)
    if axis == 0:
        return [[1, 0, 0, 0], [0, c, -s, 0], [0, s, c, 0], [0, 0, 0, 1]]
    if axis == 1:
        return [[c, 0, s, 0], [0, 1, 0, 0], [-s, 0, c, 0], [0, 0, 0, 1]]
    return [[c, -s, 0, 0], [s, c, 0, 0], [0, 0, 1, 0], [0, 0, 0, 1]]


def rotation(r):
    # GeckoLib: X and Y negated at load, applied Z, Y, X.
    return mat_mul(mat_mul(rot_axis(2, math.radians(r[2])), rot_axis(1, math.radians(-r[1]))),
                   rot_axis(0, math.radians(-r[0])))


def apply(m, p):
    return [m[i][0] * p[0] + m[i][1] * p[1] + m[i][2] * p[2] + m[i][3] for i in range(3)]


def pose(model, frame):
    """World matrix per bone as GeckoLib builds it (pivots and positions mirrored on X)."""
    out = {}
    for bone in model.bones:
        r, p, s = frame.get(bone.name, ((0, 0, 0), (0, 0, 0), (1, 1, 1)))
        pv = [-bone.pivot[0], bone.pivot[1], bone.pivot[2]]
        local = translate([-p[0], p[1], p[2]])
        for m in (translate(pv), rotation(r), scale_m(s), translate([-v for v in pv])):
            local = mat_mul(local, m)
        out[bone.name] = mat_mul(out[bone.parent], local) if bone.parent else local
    return out


def gecko_quads(cube):
    (ox, oy, oz), (w, h, d) = cube.origin, cube.size
    ox = -(ox + w)
    blb, brb = [ox, oy, oz], [ox, oy, oz + d]
    tlb, trb = [ox, oy + h, oz], [ox, oy + h, oz + d]
    tlf, trf = [ox + w, oy + h, oz], [ox + w, oy + h, oz + d]
    blf, brf = [ox + w, oy, oz], [ox + w, oy, oz + d]
    quads = {'west': [trb, tlb, blb, brb], 'east': [tlf, trf, brf, blf], 'north': [tlb, tlf, blf, blb],
             'south': [trf, trb, brb, brf], 'up': [trb, trf, tlf, tlb], 'down': [blb, blf, brf, brb]}
    for face in cube.faces:
        u, v, us, vs = cube.uv[face]
        # GeoQuad.build for an unmirrored face with no UV rotation, in texels.
        u0, u1, v0, v1 = u + us, u, v, v + vs
        yield face, quads[face], [(u0, v0), (u1, v0), (u1, v1), (u0, v1)]


def render(model, frame, texture, width=360, height=360, yaw=200, pitch=18, scale=None, centre=None,
           background=(38, 40, 46)):
    """Orthographic picture of one pose. `texture` is RGBA rows. Returns RGB rows."""
    import numpy as np
    tex = np.array(texture, dtype=np.uint8)
    th, tw = tex.shape[0], tex.shape[1]
    mats = pose(model, frame)
    tris = []
    ya, pa = math.radians(yaw), math.radians(pitch)
    cy, sy, cp, sp = math.cos(ya), math.sin(ya), math.cos(pa), math.sin(pa)
    light = (0.35, 0.85, -0.4)
    ln = math.sqrt(sum(v * v for v in light))
    light = [v / ln for v in light]

    def view(p):
        x, y, z = p
        # Yaw 0 stands in front of the model (at -Z) looking toward +Z, so the screen's right is
        # world -X; the camera then rises by `pitch` and looks down. Smaller depth is nearer.
        x1, z1 = cy * x - sy * z, sy * x + cy * z
        y2, z2 = cp * y + sp * z1, cp * z1 - sp * y
        return [-x1, y2, z2]

    for bone in model.bones:
        m = mats[bone.name]
        for cube in bone.cubes:
            for face, pts, uvs in gecko_quads(cube):
                wp = [apply(m, p) for p in pts]
                a, b, c = wp[0], wp[1], wp[2]
                n = [(b[1] - a[1]) * (c[2] - a[2]) - (b[2] - a[2]) * (c[1] - a[1]),
                     (b[2] - a[2]) * (c[0] - a[0]) - (b[0] - a[0]) * (c[2] - a[2]),
                     (b[0] - a[0]) * (c[1] - a[1]) - (b[1] - a[1]) * (c[0] - a[0])]
                nl = math.sqrt(sum(v * v for v in n)) or 1
                n = [v / nl for v in n]
                shade = 0.55 + 0.45 * max(0.0, abs(sum(n[i] * light[i] for i in range(3))))
                if abs(n[1]) > 0.7:
                    shade = 0.62 + 0.38 * max(0.0, n[1]) if n[1] > 0 else 0.5
                vp = [view(p) for p in wp]
                tris.append((vp[0], vp[1], vp[2], uvs[0], uvs[1], uvs[2], shade))
                tris.append((vp[0], vp[2], vp[3], uvs[0], uvs[2], uvs[3], shade))
    if not tris:
        return [[background] * width for _ in range(height)]
    allp = [p for t in tris for p in t[:3]]
    if scale is None:
        xs = [p[0] for p in allp]
        ys = [p[1] for p in allp]
        span_ = max(max(xs) - min(xs), max(ys) - min(ys), 1)
        scale = min(width, height) * 0.8 / span_
    if centre is None:
        xs = [p[0] for p in allp]
        ys = [p[1] for p in allp]
        centre = ((max(xs) + min(xs)) / 2, (max(ys) + min(ys)) / 2)
    img = np.zeros((height, width, 3), dtype=np.float32)
    img[:] = background
    depth = np.full((height, width), np.inf, dtype=np.float32)
    ys_, xs_ = np.mgrid[0:height, 0:width]
    for p0, p1, p2, t0, t1, t2, shade in tris:
        P = [((p[0] - centre[0]) * scale + width / 2, height / 2 - (p[1] - centre[1]) * scale, p[2]) for p in (p0, p1, p2)]
        minx, maxx = int(max(0, math.floor(min(q[0] for q in P)))), int(min(width - 1, math.ceil(max(q[0] for q in P))))
        miny, maxy = int(max(0, math.floor(min(q[1] for q in P)))), int(min(height - 1, math.ceil(max(q[1] for q in P))))
        if minx > maxx or miny > maxy:
            continue
        (x0, y0, z0), (x1, y1, z1), (x2, y2, z2) = P
        den = (y1 - y2) * (x0 - x2) + (x2 - x1) * (y0 - y2)
        if abs(den) < 1e-9:
            continue
        X = xs_[miny:maxy + 1, minx:maxx + 1] + 0.5
        Y = ys_[miny:maxy + 1, minx:maxx + 1] + 0.5
        w0 = ((y1 - y2) * (X - x2) + (x2 - x1) * (Y - y2)) / den
        w1 = ((y2 - y0) * (X - x2) + (x0 - x2) * (Y - y2)) / den
        w2 = 1 - w0 - w1
        inside = (w0 >= -1e-4) & (w1 >= -1e-4) & (w2 >= -1e-4)
        if not inside.any():
            continue
        z = w0 * z0 + w1 * z1 + w2 * z2
        u = w0 * t0[0] + w1 * t1[0] + w2 * t2[0]
        v = w0 * t0[1] + w1 * t1[1] + w2 * t2[1]
        ui = np.clip(np.floor(u).astype(int), 0, tw - 1)
        vi = np.clip(np.floor(v).astype(int), 0, th - 1)
        texel = tex[vi, ui]
        dsub = depth[miny:maxy + 1, minx:maxx + 1]
        ok = inside & (z < dsub) & (texel[..., 3] > 8)
        dsub[ok] = z[ok]
        isub = img[miny:maxy + 1, minx:maxx + 1]
        isub[ok] = texel[..., :3][ok] * shade
    return np.clip(img, 0, 255).astype(np.uint8)
