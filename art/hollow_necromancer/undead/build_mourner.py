#!/usr/bin/env python3
"""Install the Mourner (mourner.py) as GeckoLib runtime assets, check them, or render review images.

    py -3 art/hollow_necromancer/undead/build_mourner.py            # install
    py -3 art/hollow_necromancer/undead/build_mourner.py --check    # verify the installed files
    py -3 art/hollow_necromancer/undead/build_mourner.py --review   # images in .local-previews/world/mourner/

Like `build_runtime.py`, the runtime files pre-mirror GeckoLib's X flip, and the install proves
every textured quad GeckoLib builds equals the one the source poses describe, across sampled
poses of every clip. The walk's root drift is removed (the entity's movement drives travel). It
also writes `MournerClips.java`: clip lengths, the howl's release and the shove's hit, and the
shove's palm socket. Text is written with LF endings; textures are compared by pixels, so a
different PNG encoder on another machine does not fail the check.
"""
import argparse
import io
import json
import math
import sys
from pathlib import Path

from PIL import Image, ImageDraw

import mourner
from build_runtime import mirror_geo, mirror_clip, pose, viewer_quads, gecko_quads, apply, bones_of, centroid, sample

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[2]
ASSETS = ROOT / 'src/main/resources/assets/elementalwands'
JAVA = ROOT / 'src/main/java/com/anton/elementalwands/entity/undead/MournerClips.java'
REVIEW = ROOT / '.local-previews/world/mourner'
HOLD = {'notice', 'howl', 'choke', 'kneel_down', 'death', 'kneel_death'}


def game_clips(clips):
    """Source-space clips with the runtime-only changes: no walk drift, GeckoLib loop modes."""
    out = {}
    for name, data in clips.items():
        data = json.loads(json.dumps(data))
        if name == 'walk':
            root = data['bones']['root']['position']
            drift = sorted((float(t), v) for t, v in root.items())[-1][1][2]
            for t, v in root.items():
                v[2] = round(v[2] - drift * float(t) / data['animation_length'], 4) + 0.0
        data['loop'] = True if mourner.CLIPS[name][1] else 'hold_on_last_frame' if name in HOLD else False
        out[name] = data
    return out


def verify(bones, clips, runtime_bones, runtime_clips, W, H):
    """Every textured quad GeckoLib builds must equal the one the source pose describes."""
    worst = 0
    viewer_cubes = [(b['name'], c) for b in bones for c in b.get('cubes', [])]
    gecko_cubes = [(b['name'], c) for b in runtime_bones for c in b.get('cubes', [])]
    for name in clips:
        length = clips[name]['animation_length']
        for time in [length * i / 5 for i in range(6)]:
            a, b = pose(bones, clips[name], time, False), pose(runtime_bones, runtime_clips[name], time, True)
            for (bone, vc), (_, gc) in zip(viewer_cubes, gecko_cubes):
                expected = {f: [(apply(a[bone], p), q) for p, q in zip(pts, uv)] for f, pts, uv in viewer_quads(vc, W, H)}
                for face, pts, uv in gecko_quads(gc, W, H):
                    for p, q in zip(pts, uv):
                        gp = apply(b[bone], p)
                        worst = max(worst, min(max(max(abs(i - j) for i, j in zip(gp, wp)) / 16,
                                                   max(abs(q[0] - wq[0]) * W, abs(q[1] - wq[1]) * H)) for wp, wq in expected[face]))
    if worst > 2e-3:
        raise SystemExit(f'mourner: GeckoLib pose differs from the source by {worst:.4f}')
    return worst


def transitions(clips):
    """A crossfade linearly blends Euler angles, so the end of one clip and the start of the next
    must be in the same form for every rotation channel, or a part spins on the way."""
    worst = []
    for a, b in mourner.TRANSITIONS:
        name, _, time = a.partition('@')
        end, start = clips[name], clips[b]
        for bone, channels in end['bones'].items():
            ra, rb = channels.get('rotation'), start['bones'].get(bone, {}).get('rotation')
            if not ra or not rb:
                continue
            # From the clip's end, or from the moment named after '@' (an interruption).
            last = ra[min(ra, key=lambda k: abs(float(k) - float(time)))] if time else ra[max(ra, key=float)]
            first = rb[min(rb, key=float)]
            gap = max(abs(x - y) for x, y in zip(last, first))
            if gap > 150:
                worst.append((a, b, bone, round(gap)))
    if worst:
        raise SystemExit('Crossfades would spin a part: ' + ', '.join(f'{a}->{b} {bone} {g} deg' for a, b, bone, g in worst[:12]))


def png(image):
    buffer = io.BytesIO(); image.save(buffer, format='PNG'); return buffer.getvalue()


def exports():
    geo, skin, glow, clips, warnings = mourner.build()
    for name, logged in warnings.items():
        print(f'  note: {name}: limb targets pulled within reach: ' + '; '.join(f'{k} x{len(v)}' for k, v in logged.items()))
    W = geo['minecraft:geometry'][0]['description']['texture_width']
    H = geo['minecraft:geometry'][0]['description']['texture_height']
    game = game_clips(clips)
    transitions(game)
    runtime_geo = mirror_geo(geo)
    runtime = {name: mirror_clip(data) for name, data in game.items()}
    worst = verify(bones_of(geo), game, bones_of(runtime_geo), runtime, W, H)
    print(f'  mourner: GeckoLib quads match the source poses (max error {worst:.5f})')

    files = {
        ASSETS / 'geckolib/models/mourner.geo.json': (json.dumps(runtime_geo, indent=1) + '\n').encode(),
        ASSETS / 'geckolib/animations/mourner.animation.json': (json.dumps({'format_version': '1.8.0', 'animations': {
            f'animation.mourner.{name}': data for name, data in runtime.items()}}, separators=(',', ':')) + '\n').encode(),
        ASSETS / 'textures/entity/mourner.png': skin,
        ASSETS / 'textures/entity/mourner_glowmask.png': glow,
    }
    ticks = {name: round(mourner.CLIP_LENGTHS[name] * 20) for name in mourner.CLIPS}
    # The shove's reach: midway between the palms on its hit frame (source space: +X right, -Z forward, px).
    at = pose(bones_of(geo), game['attack'], mourner.SHOVE_HIT, False)
    palms = [centroid(bones_of(geo), at, hand, None) for hand in ('left_hand', 'right_hand')]
    socket = [(palms[0][i] + palms[1][i]) / 2 for i in range(3)]
    stride = mourner.WALK_STRIDE / 16 / mourner.CLIP_LENGTHS['walk']
    names = ', '.join(f'{name.upper()} = {ticks[name]}' for name in mourner.CLIPS)
    files[JAVA] = ('package com.anton.elementalwands.entity.undead;\n\n'
                   '/** Generated by art/hollow_necromancer/undead/build_mourner.py from the installed clips; do not edit. */\n'
                   'public final class MournerClips {\n'
                   '    /** Clip lengths in ticks. */\n'
                   f'    public static final int {names};\n'
                   '    /** The howl breaks (the horde rises) and the shove lands on these clip ticks. */\n'
                   f'    public static final int HOWL_RELEASE = {round(mourner.HOWL_RELEASE * 20)}, ATTACK_HIT = {round(mourner.SHOVE_HIT * 20)};\n'
                   '    /** 1x walk speed in blocks/s, and the shove\'s palms on the hit frame (blocks: right, up, forward). */\n'
                   f'    public static final double STRIDE = {stride:.4f};\n'
                   f'    public static final double[] SHOVE_SOCKET = {{{socket[0] / 16:.3f}, {socket[1] / 16:.3f}, {-socket[2] / 16:.3f}}};\n\n'
                   '    private MournerClips() {}\n}\n').encode()
    return files, (geo, skin, glow, game)


def same(path, data):
    if not path.exists():
        return False
    if isinstance(data, Image.Image):
        return Image.open(path).convert('RGBA').tobytes() == data.convert('RGBA').tobytes() and Image.open(path).size == data.size
    return path.read_bytes() == data


# ---------------------------------------------------------------- review renders

def rasterize(geo, skin, glow, clip, time, yaw, pitch, size=360, scale=8.5, centre=(0, 15, 0), props=True):
    import numpy as np
    bones = bones_of(geo)
    W, H = skin.size
    tex = np.asarray(skin.convert('RGBA'), dtype=np.float32)
    gl = np.asarray(glow.convert('RGBA'), dtype=np.float32)
    mats = pose(bones, clip, time, False)
    cy, sy = math.cos(math.radians(yaw)), math.sin(math.radians(yaw))
    cp, sp = math.cos(math.radians(pitch)), math.sin(math.radians(pitch))

    def view(p):
        x, y, z = p[0] - centre[0], p[1] - centre[1], p[2] - centre[2]
        x, z = x * cy - z * sy, x * sy + z * cy
        y, z = y * cp + z * sp, -y * sp + z * cp
        return np.array([size / 2 - x * scale, size * .56 - y * scale, z])

    colour = np.zeros((size, size, 3), np.float32); colour[:] = (24, 27, 35)
    for row in range(size):
        colour[row, :, :] += row / size * 10
    depth = np.full((size, size), np.inf, np.float32)
    light = np.array([.45, .8, -.4]); light /= np.linalg.norm(light)
    normals = {'north': (0, 0, -1), 'south': (0, 0, 1), 'east': (1, 0, 0), 'west': (-1, 0, 0), 'up': (0, 1, 0), 'down': (0, -1, 0)}
    ys, xs = np.mgrid[0:size, 0:size].astype(np.float32) + .5

    def triangle(v, uv, shade, solid=None, emissive=False):
        x0, x1 = max(0, int(min(p[0] for p in v))), min(size - 1, int(max(p[0] for p in v)) + 1)
        y0, y1 = max(0, int(min(p[1] for p in v))), min(size - 1, int(max(p[1] for p in v)) + 1)
        if x1 < x0 or y1 < y0:
            return
        (ax, ay, az), (bx, by, bz), (cx, cy_, cz) = v
        den = (by - cy_) * (ax - cx) + (cx - bx) * (ay - cy_)
        if abs(den) < 1e-9:
            return
        px, py = xs[y0:y1 + 1, x0:x1 + 1], ys[y0:y1 + 1, x0:x1 + 1]
        w0 = ((by - cy_) * (px - cx) + (cx - bx) * (py - cy_)) / den
        w1 = ((cy_ - ay) * (px - cx) + (ax - cx) * (py - cy_)) / den
        w2 = 1 - w0 - w1
        inside = (w0 >= -1e-4) & (w1 >= -1e-4) & (w2 >= -1e-4)
        z = w0 * az + w1 * bz + w2 * cz
        region = depth[y0:y1 + 1, x0:x1 + 1]
        hit = inside & (z < region)
        if not hit.any():
            return
        if solid is not None:
            rgb = np.broadcast_to(np.array(solid, np.float32) * shade, hit.shape + (3,))
            alpha = np.ones(hit.shape, bool)
        else:
            u = w0 * uv[0][0] + w1 * uv[1][0] + w2 * uv[2][0]
            t = w0 * uv[0][1] + w1 * uv[1][1] + w2 * uv[2][1]
            ui = np.clip((u * W).astype(int), 0, W - 1); ti = np.clip((t * H).astype(int), 0, H - 1)
            texel = tex[ti, ui]; lit = gl[ti, ui]
            alpha = texel[..., 3] > 127
            rgb = texel[..., :3] * shade
            rgb = np.where((lit[..., 3] > 127)[..., None], lit[..., :3], rgb)
        hit &= alpha
        region[hit] = z[hit]
        colour[y0:y1 + 1, x0:x1 + 1][hit] = rgb[hit]

    def quad(points, uvs, normal, solid=None):
        v = [view(p) for p in points]
        n = np.array(normal, np.float32)
        shade = .5 + .5 * max(0., float(n @ light))
        triangle([v[0], v[1], v[2]], [uvs[0], uvs[1], uvs[2]], shade, solid)
        triangle([v[0], v[2], v[3]], [uvs[0], uvs[2], uvs[3]], shade, solid)

    if props:
        # Ground, the grave's mound in front of it and its marker stone, for scale and context.
        def box(lo, hi, rgb):
            (x, y, z), (X, Y, Z) = lo, hi
            faces = {'up': ([[x, Y, z], [X, Y, z], [X, Y, Z], [x, Y, Z]], (0, 1, 0)),
                     'north': ([[x, y, z], [X, y, z], [X, Y, z], [x, Y, z]], (0, 0, -1)),
                     'south': ([[x, y, Z], [X, y, Z], [X, Y, Z], [x, Y, Z]], (0, 0, 1)),
                     'east': ([[X, y, z], [X, y, Z], [X, Y, Z], [X, Y, z]], (1, 0, 0)),
                     'west': ([[x, y, z], [x, y, Z], [x, Y, Z], [x, Y, z]], (-1, 0, 0))}
            for pts, n in faces.values():
                quad(pts, [(0, 0)] * 4, n, rgb)
        box([-40, -2, -48], [40, 0, 40], (52, 66, 44))
        box([-8, -1.5, -24], [8, .4, -8], (70, 52, 36))
        box([-4, 0, -40], [4, 16, -32], (96, 98, 92))
    for bone in bones:
        m = mats[bone['name']]
        rot = [[m[i][j] for j in range(3)] for i in range(3)]
        for cube in bone.get('cubes', []):
            for face, pts, uv in viewer_quads(cube, W, H):
                n = normals[face]
                normal = [sum(rot[i][j] * n[j] for j in range(3)) for i in range(3)]
                quad([apply(m, p) for p in pts], uv, normal)
    return Image.fromarray(colour.clip(0, 255).astype('uint8'))


def review(geo, skin, glow, game):
    REVIEW.mkdir(parents=True, exist_ok=True)
    written = []
    # The model from several angles, standing and kneeling.
    for name, clip in (('stand', game['idle']), ('kneel', game['kneel'])):
        views = [(0, 8, 'front'), (35, 12, 'three-quarter'), (90, 8, 'side'), (150, 14, 'back three-quarter'), (180, 8, 'back')]
        sheet = Image.new('RGB', (360 * len(views), 390), (16, 18, 24))
        draw = ImageDraw.Draw(sheet)
        for i, (yaw, pitch, label) in enumerate(views):
            sheet.paste(rasterize(geo, skin, glow, clip, 0, yaw, pitch, props=name == 'kneel'), (i * 360, 30))
            draw.text((i * 360 + 10, 8), f'{name}: {label}', fill=(220, 220, 210))
        path = REVIEW / f'model_{name}.png'; sheet.save(path); written.append(path)
    # A close-up of the hooded head and the flower.
    head = rasterize(geo, skin, glow, game['idle'], 0, 25, 6, size=360, scale=22, centre=(0, 23, -2), props=False)
    path = REVIEW / 'model_closeup.png'; head.save(path); written.append(path)
    # Key poses of each clip.
    angles = {'walk': (60, 8), 'attack': (70, 8), 'howl': (20, 6), 'death': (60, 14), 'kneel_death': (60, 14)}
    for name, times in mourner.REVIEW.items():
        yaw, pitch = angles.get(name, (35, 10))
        low = name in ('kneel', 'notice', 'kneel_down', 'kneel_death', 'death')
        sheet = Image.new('RGB', (300 * len(times), 330), (16, 18, 24))
        draw = ImageDraw.Draw(sheet)
        for i, t in enumerate(times):
            frame = rasterize(geo, skin, glow, game[name], t, yaw, pitch, size=300, scale=9 if low else 7.2,
                              centre=(0, 9, -4) if low else (0, 15, 0))
            sheet.paste(frame, (i * 300, 30))
            draw.text((i * 300 + 10, 8), f'{name} {t:.2f} s', fill=(220, 220, 210))
        path = REVIEW / f'clip_{name}.png'; sheet.save(path); written.append(path)
    for path in written:
        print('  wrote', path)


if __name__ == '__main__':
    parser = argparse.ArgumentParser()
    parser.add_argument('--check', action='store_true')
    parser.add_argument('--review', action='store_true')
    args = parser.parse_args()
    files, source = exports()
    if args.review:
        review(*source)
    if args.check:
        for path, data in files.items():
            if not same(path, data):
                raise SystemExit(f'Stale Mourner export: {path}')
        print('Mourner runtime assets verified')
    elif not args.review:
        for path, data in files.items():
            path.parent.mkdir(parents=True, exist_ok=True)
            if isinstance(data, Image.Image):
                data.save(path)
            else:
                path.write_bytes(data)
        print('Mourner runtime assets installed')
