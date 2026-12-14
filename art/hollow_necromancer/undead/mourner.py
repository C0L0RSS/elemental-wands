"""The Mourner: a gaunt, hooded Hollow undead that kneels at a grave with a white flower.

Built on the Risen Archer's skeleton and solver (`rig.py`) and the crawler's approved skull, so
it belongs with the other three. Over the bones it wears an ash-grey burial shroud: a deep hood
that shades the skull, a mantle, sleeves that flare at the wrist and a robe that falls to the
shins, leaving the bony hands and feet bare. Its left fist holds a white flower in every clip.

Every clip is a sequence of whole-body key poses (`stand()`, `kneel()` and the others below)
blended with `motion` shapes, plus small overlays (breath, sobs, the howl's tremor). A pose
names the pelvis, the torso and skull turns, and per side the hand target, elbow pole, finger
direction, palm normal and grip, the ankle and the knee pole. `Baker` (rig.py) solves the limbs.

Space: px, +X right, +Y up, -Z forward (the way it faces). Times are seconds.
"""
import base64
import io
import json
import math
from pathlib import Path
from PIL import Image

import motion
import upright
from rig import Upright, Baker
from upright import Model, add, sub, mul, dot, norm, cross, euler

HERE = Path(__file__).resolve().parent
STEM = 'mourner'
FPS = 30

upright.PALETTES.update({
    # Weathered burial linen, ash grey with a little warmth.
    'shroud': [(36, 34, 37), (55, 52, 54), (76, 72, 72), (99, 94, 91), (124, 118, 112), (148, 141, 132)],
    'rope': [(43, 33, 24), (63, 49, 34), (85, 66, 45), (108, 85, 58), (131, 104, 72), (154, 124, 86)],
    'petal': [(166, 170, 164), (192, 196, 189), (210, 214, 207), (226, 229, 222), (238, 240, 234), (249, 250, 245)],
    'stem': [(28, 46, 27), (40, 62, 35), (53, 79, 44), (67, 97, 55), (83, 115, 65), (99, 133, 77)],
    'pollen': [(148, 128, 58)] * 3 + [(201, 180, 92)] * 3,
})

HIP_Y, SHOULDER_Y, HALF = 14.3, 25, 4.2
ARMS = {'left': (7, 6.5), 'right': (7, 6.5)}   # long, gaunt arms
LEGS = (7, 7)
NECK = [0, 26, -.8]

# ---------------------------------------------------------------- gameplay moments (seconds)
# The howl's windup ends and the cry breaks here: the horde rises on this frame.
HOWL_RELEASE = 2.0
# The shove's palms meet the target here.
SHOVE_HIT = .65
CLIP_LENGTHS = {'kneel': 6.0, 'notice': 1.5, 'howl': 4.0, 'choke': 1.0, 'idle': 4.0, 'walk': .9,
                'attack': 1.5, 'kneel_down': 1.4, 'death': 2.0, 'kneel_death': 1.6}
# The choke starts from the howl's pose here, the middle of the windup.
CHOKE_FROM = 1.2
WALK_STRIDE = 22        # px per walk cycle: 22 px in 0.9 s is about 1.53 blocks/s


# ---------------------------------------------------------------- model

def crawler_skull_source():
    """The approved crawler candidate's geometry and texture, as Model.skull expects them."""
    candidate = HERE / 'candidate'
    images = {}
    for name in ('hollow_crawler.png', 'hollow_crawler_glowmask.png'):
        images[name] = 'data:image/png;base64,' + base64.b64encode((candidate / name).read_bytes()).decode()
    return {'geo': json.loads((candidate / 'hollow_crawler.geo.json').read_text()), 'images': images}


def model():
    m = Model(STEM)
    m.bone('root', None)
    m.bone('torso')
    hy, sy, half = HIP_Y, SHOULDER_Y, HALF
    # A narrow rib cage and spine, mostly under the shroud.
    for i in range(8):
        m.cube('torso', [0, hy + i * 1.4, 1.1 - (i / 7) ** 2 * 1.7], [1.2, 1.15, 1.6])
    for i in range(5):
        y = sy - 1.5 - i * 1.55; w = (half - .6) * (1 - i * .065)
        for side in (-1, 1):
            m.cube('torso', [side * w * .52, y, .85], [w, .85, 1.0])
            m.cube('torso', [side * w, y - .2, -.25], [.85, 1.1, 2.7])
            m.cube('torso', [side * w * .62, y - .45, -1.75], [w * .9, .75, .85])
    m.cube('torso', [0, sy - 4, -2.2], [1.1, 6, .9])
    for side in (-1, 1):
        m.cube('torso', [side * 2.1, hy, 0], [2.9, 2.2, 2.5])
        m.cube('torso', [side * 2.3, hy - 1.3, -.3], [1, 1.1, 2])
        m.cube('torso', [side * half * .55, sy, -.3], [half, 1, 1.2])
    # The soul heart shows through the shroud's open front.
    m.cube('torso', [0, sy - 4, -1], [.55, 1.7, .55], 'soul')
    m.skull(crawler_skull_source(), NECK, 1)

    # ---- Shroud: back, sides and a front split down the middle over the sternum ----
    m.cube('torso', [0, 20.3, 2.1], [8.6, 10.6, .8], 'mantle')
    for side in (-1, 1):
        m.cube('torso', [side * 4.5, 20.3, .1], [.8, 10.6, 4.4], 'shroud')
        m.cube('torso', [side * 2.65, 20.3, -2.05], [3.4, 10.6, .7], 'shroud')
        m.cube('torso', [side * 2.4, 12.4, -2.3], [3.7, 4.8, .7], 'shroud')
        m.cube('torso', [side * 4.25, 12.4, 0], [.7, 4.8, 4.3], 'shroud')
    m.cube('torso', [0, 12.4, 2.25], [8.2, 4.8, .7], 'shroud')
    # Mantle over the shoulders, and the hood's drape behind the neck.
    m.cube('torso', [0, 25.4, -.1], [9.8, 1.2, 4.8], 'shroud')
    m.cube('torso', [0, 24.4, -.1], [10.4, 1.0, 5.2], 'shroud')
    m.cube('torso', [0, 26.3, 1.4], [7.2, 1.8, 1.8], 'shroud')
    # A knotted rope at the waist.
    m.cube('torso', [0, 15.4, 0], [9.0, .7, 4.8], 'rope')
    m.cube('torso', [-1.6, 14.2, -2.65], [.6, 2.4, .5], 'rope')
    m.cube('torso', [-1.6, 12.8, -2.65], [.9, .6, .6], 'rope')

    # ---- Hood: deep, with an overhanging brim that shades the skull ----
    for side in (-1, 1):
        m.cube('skull', [side * 3.25, 28.0, -1.6], [.7, 5.0, 6.2], 'shroud')
        m.cube('skull', [side * 3.3, 28.4, -4.6], [.8, 2.8, .8], 'shroud')
    m.cube('skull', [0, 30.6, -1.6], [7.2, .8, 6.6], 'shroud')
    m.cube('skull', [0, 28.0, 1.7], [6.4, 5.6, .8], 'shroud')
    m.cube('skull', [0, 30.05, -4.9], [7.2, 1.0, .8], 'shroud')
    m.cube('skull', [0, 31.2, -1.2], [5.6, .6, 5.2], 'shroud')

    for side, label in ((-1, 'left'), (1, 'right')):
        upper, lower = ARMS[label]
        m.bone(label + '_upper')
        m.cube(label + '_upper', [0, -upper / 2, 0], [1.0, upper, 1.0])
        m.cube(label + '_upper', [0, -upper + .3, 0], [1.3, 1.2, 1.3])
        m.cube(label + '_upper', [0, -upper / 2 + .3, 0], [2.3, upper - .4, 2.3], 'shroud')
        m.bone(label + '_fore')
        for x in (-.3, .3):
            m.cube(label + '_fore', [x, -lower / 2, 0], [.42, lower, .65])
        # The sleeve flares into a wide cuff above the bare wrist.
        m.cube(label + '_fore', [0, -lower * .4, 0], [2.5, lower * .8, 2.5], 'shroud')
        m.cube(label + '_fore', [0, -lower * .8 - .25, 0], [3.2, 1.0, 3.2], 'shroud')
        m.bone(label + '_hand')
        # Palm forward at rest: thumb and index on the outer side, mirrored per side.
        for f in range(4):
            x = side * (1.5 - f) * .53
            m.cube(label + '_hand', [x, -.6, 0], [.4, 1.2, .6])
            y = -1.1; parent = label + '_hand'
            length = (1.8, 2.15, 2.0, 1.5)[f]          # long, thin fingers
            for joint, fraction in enumerate((.44, .33, .23)):
                name = label + '_finger_' + str(f) + '_' + str(joint)
                m.bone(name, parent, (x, y, 0)); seg = length * fraction
                m.cube(name, [x, y - seg / 2, 0], [.34, seg, .48])
                m.cube(name, [x, y - .07, 0], [.42, .35, .58])
                y -= seg; parent = name
        m.bone(label + '_thumb_0', label + '_hand', (side * .9, -.4, 0))
        m.cube(label + '_thumb_0', [side * 1.05, -.85, -.2], [.5, .9, .55])
        m.bone(label + '_thumb_1', label + '_thumb_0', (side * 1.05, -1.2, -.2))
        m.cube(label + '_thumb_1', [side * 1.05, -1.55, -.2], [.45, .7, .55])
        # Legs: bare bone under a robe that falls to the shins.
        m.bone(label + '_thigh')
        m.cube(label + '_thigh', [0, -LEGS[0] / 2, 0], [1.35, LEGS[0], 1.5])
        m.cube(label + '_thigh', [0, -LEGS[0] + .3, -.2], [1.5, 1.2, 1.7])
        m.cube(label + '_thigh', [0, -3.4, .1], [3.7, 7.2, 3.7], 'shroud')
        m.bone(label + '_shin')
        for x in (-.35, .35):
            m.cube(label + '_shin', [x, -LEGS[1] / 2, 0], [.45, LEGS[1], .8])
        m.cube(label + '_shin', [0, -2.5, 0], [3.5, 5.0, 3.5], 'shroud')
        m.cube(label + '_shin', [0, -5.2, 0], [3.9, .8, 3.9], 'shroud')
        m.bone(label + '_foot')
        m.cube(label + '_foot', [0, .05, -1], [1.8, 1, 3])
        for i in range(3):
            m.cube(label + '_foot', [(i - 1) * .6, -.08, -2.7], [.45, .7, 1])

    # The flower: a small posy whose stem runs through the left fist (along the hand's local X),
    # three white blooms fanning out on the thumb side.
    m.bone('flower', 'left_hand', (0, -1.2, -.7))
    m.cube('flower', [-1.7, -1.2, -.7], [5.8, .35, .35], 'stem')
    m.cube('flower', [-2.6, -1.2, -.2], [1.6, .2, 1.0], 'stem')
    m.cube('flower', [-3.6, -1.2, -1.3], [1.4, .2, .9], 'stem')
    for (x, y, z), lean in (([-5.9, -1.2, -.7], 0), ([-5.2, -2.6, -.3], 1), ([-5.3, .1, -1.3], -1)):
        if lean:
            m.cube('flower', [x + .7, (y - 1.2) / 2, (z - .7) / 2], [1.6, .3, .3], 'stem')
        m.cube('flower', [x, y, z], [.8, 1.0, 1.0], 'petal')
        m.cube('flower', [x + .1, y, z], [.5, 2.1, .7], 'petal')
        m.cube('flower', [x + .1, y, z], [.5, .7, 2.1], 'petal')
        m.cube('flower', [x - .45, y, z], [.3, .5, .5], 'pollen')
    return m


# The first view is often from behind. A sprig of bells stitched into the burial linen
# echoes the lily in the left fist. The cloth shows through between individual stitches.
LILY = (
    '    sss  ',
    '   s   s ',
    '  s    p ',
    '  s   ppp',
    '  sss    ',
    '  s p    ',
    '  sppp   ',
    '  s      ',
    '  s    l ',
    'l s   ll ',
    'lls  ll  ',
    ' lsll    ',
    '  s      ',
)


def pack(m):
    """Texture atlas and Bedrock geometry; the same layout and shading as `Model.export`, in memory."""
    width = 512; x = y = row = 0; regions = []
    for n, (c, mat_, patches) in enumerate(m.parts):
        w, h, d = [max(1, math.ceil(v * 2)) for v in c['size']]; c['uv'] = {}
        for face, (fw, fh) in {'west': (d, h), 'east': (d, h), 'north': (w, h), 'south': (w, h), 'up': (w, d), 'down': (w, d)}.items():
            if patches:
                fw, fh = patches[face][0].size
            if x + fw + 2 > width:
                x = 0; y += row; row = 0
            c['uv'][face] = {'uv': [x + 1, y + 1], 'uv_size': [fw, fh]}
            regions.append((n, mat_, face, x + 1, y + 1, fw, fh, patches)); x += fw + 2; row = max(row, fh + 2)
    height = 64
    while height < y + row:
        height *= 2
    skin = Image.new('RGBA', (width, height)); glow = Image.new('RGBA', (width, height))
    for n, mat_, face, x, y, w, h, patches in regions:
        if patches:
            skin.paste(patches[face][0], (x, y)); glow.paste(patches[face][1], (x, y))
        else:
            mantle = mat_ == 'mantle' and face == 'south'
            if mat_ == 'mantle':
                mat_ = 'shroud'
            palette = upright.PALETTES[mat_]
            for v in range(h):
                for u in range(w):
                    base = 4 if face == 'up' else 2 if face in ('down', 'west') else 3
                    cluster = (u // 3 * 11 + v // 3 * 17 + n * 7) % 29
                    tone = max(0, min(5, base + (1 if cluster == 2 else -1 if cluster == 10 else 0)))
                    if mat_ == 'shroud' and v % 5 == 0 and u % 3:
                        tone = max(0, tone - 1)     # the weave
                    if mat_ == 'shroud' and (u * 7 + v * 13 + n * 5) % 47 == 0:
                        tone = max(0, tone - 1)     # stains and darns
                    color = (*palette[tone], 255); skin.putpixel((x + u, y + v), color)
                    if mantle and 4 <= u < 13 and 5 <= v < 18:
                        stitch = LILY[v - 5][u - 4]
                        if stitch != ' ':
                            thread = {'p': (214, 226, 204), 's': (120, 162, 147), 'l': (87, 133, 117)}[stitch]
                            skin.putpixel((x + u, y + v), (*thread, 255))
                            if stitch == 'p':
                                glow.putpixel((x + u, y + v), (*thread, 100))
                    if mat_ == 'petal' and face != 'down':
                        glow.putpixel((x + u, y + v), (*color[:3], 120))
                    if mat_ == 'soul':
                        glow.putpixel((x + u, y + v), color)
        for im in (skin, glow):
            for v in range(-1, h + 1):
                for u in range(-1, w + 1):
                    if not (0 <= u < w and 0 <= v < h):
                        im.putpixel((x + u, y + v), im.getpixel((x + max(0, min(w - 1, u)), y + max(0, min(h - 1, v)))))
    geo = {'format_version': '1.12.0', 'minecraft:geometry': [{'description': {
        'identifier': 'geometry.' + STEM, 'texture_width': width, 'texture_height': height,
        'visible_bounds_width': 5, 'visible_bounds_height': 5, 'visible_bounds_offset': [0, 1.5, 0]},
        'bones': m.bones}]}
    return geo, skin, glow


# ---------------------------------------------------------------- poses

def rig():
    r = Upright(False, HIP_Y, SHOULDER_Y, HALF, ARMS, LEGS)
    r.refs = {}                      # every segment uses the plain frame; all clips are solved here
    return r


def knee_pole(hip, knee, ankle):
    """The bend direction that puts the knee at `knee` for a chain from `hip` to `ankle`."""
    d = norm(sub(ankle, hip)); v = sub(knee, hip)
    return sub(v, mul(d, dot(v, d)))


def hip_joint(hips, body, side):
    """Where a hip joint sits for a pelvis position and torso turn."""
    return add(hips, upright.apply(upright.mat(body), [side * 2, 0, 0]))


def side_pose(hand, pole, f, n, grip, ankle, knee, foot=(0, 0, 0), spread=0.):
    return {'hand': list(hand), 'pole': list(pole), 'f': list(f), 'n': list(n), 'grip': grip,
            'ankle': list(ankle), 'knee': list(knee), 'foot': list(foot), 'spread': spread}


def stand():
    """At rest, standing: stooped, head bowed, the flower clutched to its breastbone."""
    return {'hips': [0, 14.0, 0], 'body': [5, 0, 0], 'skull': [14, 0, 0], 'jaw': 3.,
            'left': side_pose([-1.4, 17.8, -4.9], [-1, -.6, .5], [1, .35, -.25], [0, .2, 1], 1,
                              [-2.3, .7, .2], [-.1, 0, -1]),
            'right': side_pose([5.0, 12.8, -1.2], [1, .2, 1], [0, -1, -.15], [-.35, 0, 1], .25,
                               [2.3, .7, -.2], [.1, 0, -1])}


KNEE_L, KNEE_R = [-2.2, 1.0, -2.6], [2.2, 1.0, -2.6]
ANKLE_L, ANKLE_R = [-2.4, .9, 4.4], [2.4, .9, 4.4]
FOOT_KNEEL = [95, 0, 0]


def kneel_legs(P, hips=None):
    """Both knees on the ground, shins back along it, feet turned over behind."""
    hips = hips or P['hips']
    for side, label, knee, ankle in ((-1, 'left', KNEE_L, ANKLE_L), (1, 'right', KNEE_R, ANKLE_R)):
        P[label]['ankle'] = list(ankle)
        P[label]['knee'] = knee_pole(hip_joint(hips, P['body'], side), knee, ankle)
        P[label]['foot'] = list(FOOT_KNEEL)
    return P


def kneel():
    """Kneeling at the grave, bowed over it; the flower held before its chest, the right hand on its thigh."""
    P = {'hips': [0, 6.7, 1.4], 'body': [32, 0, 0], 'skull': [26, 0, 0], 'jaw': 4.,
         'left': side_pose([-1.2, 10.8, -6.2], [-1, -.3, .4], [1, .25, -.35], [0, .35, 1], 1, ANKLE_L, [0, 0, -1]),
         'right': side_pose([2.7, 5.9, -2.6], [1, .3, 1], [0, -.35, -1], [0, -1, .1], .3, ANKLE_R, [0, 0, -1])}
    return kneel_legs(P)


def kneel_reach():
    """Bowed low over the mound, the right hand flat on the earth."""
    P = {'hips': [0, 6.9, 1.2], 'body': [56, 0, 0], 'skull': [16, 0, 0], 'jaw': 5.,
         'left': side_pose([-1.6, 7.6, -7.6], [-1, -.2, .5], [1, .1, -.5], [0, .6, .8], 1, ANKLE_L, [0, 0, -1]),
         'right': side_pose([2.6, .9, -11.2], [1, .6, .3], [-.25, 0, -1], [0, -1, 0], 0, ANKLE_R, [0, 0, -1])}
    return kneel_legs(P)


def kneel_lay():
    """Bowed low, the flower laid on the mound beside the smoothing hand."""
    P = kneel_reach()
    P['left'] = side_pose([-1.4, 1.9, -10.4], [-1, .4, .3], [.5, -.2, -.6], [0, -.3, 1], 1, ANKLE_L, [0, 0, -1])
    P['right']['hand'] = [3.4, .9, -10.4]
    P['skull'] = [22, -6, 4]
    return kneel_legs(P)


def half_kneel():
    """Rising: the right foot planted forward, pushing up on its knee; the left knee still down."""
    P = {'hips': [0, 9.6, 1.6], 'body': [22, 0, 0], 'skull': [-6, 0, 0], 'jaw': 6.,
         'left': side_pose([-1.6, 15.6, -5.2], [-1, -.5, .5], [1, .3, -.3], [0, .25, 1], 1, ANKLE_L, [0, 0, -1]),
         'right': side_pose([2.6, 9.6, -4.6], [1, .5, .8], [0, -.5, -1], [0, -1, .2], .4, [2.4, .7, -3.6], [.1, .2, -1])}
    knee_left = [-2.2, 1.0, -1.0]
    P['left']['knee'] = knee_pole(hip_joint(P['hips'], P['body'], -1), knee_left, [-2.4, .9, 5.9])
    P['left']['ankle'] = [-2.4, .9, 5.9]
    P['left']['foot'] = list(FOOT_KNEEL)
    return P


def breath_in():
    """The howl gathers: stooped over, both hands drawn to the chest, head down."""
    P = stand()
    P.update({'hips': [0, 13.4, .3], 'body': [16, 0, 0], 'skull': [24, 0, 0], 'jaw': 1.})
    P['left'] = side_pose([-1.0, 18.0, -4.9], [-1, -.7, .4], [1, .4, -.2], [0, .2, 1], 1, [-2.4, .7, .2], [-.1, 0, -1])
    P['right'] = side_pose([1.2, 17.6, -5.2], [1, -.6, .5], [-1, .3, -.2], [0, .2, 1], .7, [2.4, .7, -.2], [.1, 0, -1])
    return P


def howl_spread():
    """The windup's peak: arched back, skull thrown back, arms spread wide and high, jaw open."""
    P = stand()
    P.update({'hips': [0, 14.1, -.5], 'body': [-16, 0, 0], 'skull': [-40, 0, 0], 'jaw': 26.})
    # Palms turned back, so the hands open out from the chest without flipping over.
    P['left'] = side_pose([-13.6, 28.2, -1.0], [-.2, -.3, 1], [-1, .5, 0], [0, .15, 1], 1, [-2.5, .7, .4], [-.1, 0, -1])
    P['right'] = side_pose([13.6, 28.2, -1.0], [.2, -.3, 1], [1, .5, 0], [0, .15, 1], 0, [2.5, .7, -.3], [.1, 0, -1],
                           spread=1.)
    return P


def howl_cry():
    """The cry itself: flung back further, arms up, the jaw wide."""
    P = howl_spread()
    P.update({'body': [-22, 0, 0], 'skull': [-52, 0, 0], 'jaw': 36.})
    P['left']['hand'] = [-12.6, 30.2, -.4]
    P['right']['hand'] = [12.6, 30.2, -.4]
    return P


def choke():
    """The cry cut off: hunched forward, both hands at its throat."""
    P = stand()
    P.update({'hips': [0, 13.0, .9], 'body': [30, 0, 0], 'skull': [30, 0, -6], 'jaw': 0.})
    P['left'] = side_pose([-1.2, 17.2, -6.3], [-1, -.6, .4], [1, .45, -.1], [0, .2, 1], 1, [-2.4, .7, .6], [-.1, 0, -1])
    P['right'] = side_pose([1.0, 18.6, -5.6], [1, -.5, .5], [-1, .5, -.1], [0, .1, 1], .8, [2.4, .7, 2.1], [.1, 0, -1])
    return P


def shove_gather():
    """Before the shove: leaning back, both hands drawn in to the chest, palms out."""
    P = stand()
    P.update({'hips': [0, 13.6, .9], 'body': [-8, 0, 0], 'skull': [4, 0, 0], 'jaw': 2.})
    P['left'] = side_pose([-2.2, 19.4, -3.6], [-1, -.6, .4], [0, 1, -.2], [0, .1, -1], 1, [-2.3, .7, -.6], [-.1, 0, -1])
    P['right'] = side_pose([2.2, 19.4, -3.6], [1, -.6, .4], [0, 1, -.2], [0, .1, -1], .15, [2.3, .7, 2.6], [.1, 0, -1])
    return P


def shove_push():
    """The shove: lunging forward onto the left foot, both palms thrust out at chest height."""
    P = stand()
    P.update({'hips': [0, 13.3, -2.6], 'body': [14, 0, 0], 'skull': [6, 0, 0], 'jaw': 14.})
    P['left'] = side_pose([-2.4, 18.6, -14.4], [-1, -.5, .3], [0, 1, -.15], [0, .1, -1], 1, [-2.3, .7, -5.2], [-.1, 0, -1])
    P['right'] = side_pose([2.4, 18.6, -14.4], [1, -.5, .3], [0, 1, -.15], [0, .1, -1], 0, [2.3, .7, 1.6], [.1, 0, -1],
                           spread=.6)
    return P


def fallen():
    """Dead: face down over its folded knees, arms limp before it, the fist opened beside the flower."""
    P = {'hips': [0, 4.6, 3.6], 'body': [84, 0, 6], 'skull': [6, 30, 16], 'jaw': 18.,
         'left': side_pose([-4.0, .9, -11.6], [-1, .6, .2], [-.2, -.1, -1], [0, -1, 0], .1, ANKLE_L, [0, 0, -1]),
         'right': side_pose([4.6, .9, -10.0], [1, .6, .2], [.3, -.1, -1], [0, -1, 0], .2, ANKLE_R, [0, 0, -1])}
    return kneel_legs(P, P['hips'])


# ---------------------------------------------------------------- blending and timing

def blend(a, b, f):
    if isinstance(a, dict):
        return {k: blend(a[k], b[k], f) for k in a}
    if isinstance(a, (list, tuple)):
        return [blend(x, y, f) for x, y in zip(a, b)]
    return a + (b - a) * f


def track(t, points):
    """A whole-body pose at clip time t from keyed poses: (time, pose, shape-into-this-key)."""
    if t <= points[0][0]:
        return blend(points[0][1], points[0][1], 0)
    for (a, pa, _), (b, pb, shape) in zip(points, points[1:]):
        if t <= b:
            f = motion.SHAPES[shape](min(1., max(0., (t - a) / (b - a)))) if b > a else 1.
            return blend(pa, pb, f)
    return blend(points[-1][1], points[-1][1], 0)


def nudge(P, **parts):
    """Add offsets: hips/body/skull vectors, jaw, or `left_hand`/`right_hand` positions."""
    for key, value in parts.items():
        if key in ('left_hand', 'right_hand'):
            side = P[key.split('_')[0]]
            side['hand'] = add(side['hand'], value)
        elif key == 'jaw':
            P['jaw'] += value
        else:
            P[key] = add(P[key], value)
    return P


def hand_rot(f, n):
    """Hand rotation for fingers pointing along f with the palm facing n (rest: fingers down, palm forward)."""
    y = norm(mul(f, -1))
    n = norm(sub(n, mul(y, dot(n, y))))
    z = mul(n, -1)
    return euler(cross(y, z), y)


def digits(side, grip, spread):
    curls = [[-10 - 52 * grip + 8 * spread, -12 - 64 * grip + 10 * spread, -8 - 35 * grip + 6 * spread] for _ in range(4)]
    splay = [side * (1.5 - f) * (6 * (1 - grip) + 2 * grip + 8 * spread) for f in range(4)]
    thumb = ([-20 - 25 * grip, -side * (30 + 15 * spread), -side * 35], [-25 - 30 * grip + 15 * spread, 0, 0])
    return curls, splay, thumb


def to_baker(Q):
    P = {'hips': Q['hips'], 'body': Q['body'], 'skull': Q['skull'], 'jaw': [Q['jaw'], 0, 0], 'w': 1,
         'root': Q.get('root', [0, 0, 0])}
    for side, label in ((-1, 'left'), (1, 'right')):
        S = Q[label]
        curls, splay, thumb = digits(side, S['grip'], S['spread'])
        P[label] = {'hand': S['hand'], 'pole': S['pole'], 'wrist': hand_rot(S['f'], S['n']), 'curls': curls,
                    'splay': splay, 'thumb': thumb, 'ankle': S['ankle'], 'knee': S['knee'], 'foot': S['foot']}
    return P


# ---------------------------------------------------------------- clips

def clip_kneel(t):
    """Kneeling idle, 6 s loop: it smooths the earth of the grave, lays the flower on it, cannot
    leave it there, takes it back to its chest and straightens; a sob shakes it before the loop."""
    K, R, L = kneel(), kneel_reach(), kneel_lay()
    stroke_a = nudge(kneel_reach(), right_hand=[-3.6, 0, .4])
    stroke_b = nudge(kneel_reach(), right_hand=[.4, 0, -.3])
    P = track(t, [(0, K, 'slow'), (1.0, K, 'slow'), (1.7, R, 'ease'), (2.15, stroke_a, 'ease'), (2.6, stroke_b, 'ease'),
                  (3.05, stroke_a, 'ease'), (3.6, L, 'ease'), (4.4, L, 'slow'), (5.0, R, 'ease'),
                  (5.6, K, 'slow'), (6.0, K, 'slow')])
    # The smoothing hand lifts a little between strokes.
    for a, b in ((2.15, 2.6), (2.6, 3.05)):
        if a < t < b:
            P['right']['hand'][1] += .6 * math.sin(math.pi * (t - a) / (b - a))
    # Hesitating over the laid flower: the fist trembles, the skull tilts.
    hold = motion.envelope(t, 3.6, .2, .45, .25)
    P['left']['hand'] = add(P['left']['hand'], [motion.tremor(t, 7) * .12 * hold, 0, motion.tremor(t, 6, 1.3) * .1 * hold])
    # Breath, and a sob at 5.3 s that shudders through the shoulders.
    breath = math.sin(math.tau * t / 3)
    sob = motion.shake(t, 5.3, .55, 6, 2.5)
    P['body'] = add(P['body'], [1.2 * breath + 4 * sob, 0, 0])
    P['skull'] = add(P['skull'], [2 * sob, 0, 1.5 * sob])
    P['jaw'] += 3 * abs(sob)
    return P


def clip_notice(t):
    """Hears or sees: it freezes, its skull jerks up, the fist tightens, it pushes up off its
    right knee and stands to face what it saw (the server turns the body meanwhile)."""
    K, H, S = kneel(), half_kneel(), stand()
    alert = nudge(kneel(), skull=[-34, 0, 0], body=[-6, 0, 0], jaw=6)
    P = track(t, [(0, K, 'slow'), (.15, K, 'slow'), (.35, alert, 'snap'), (.6, alert, 'ease'),
                  (1.05, H, 'ease'), (1.4, S, 'ease'), (1.5, S, 'slow')])
    return P


def clip_howl(t):
    """The howl. Windup (0-2 s): it draws a long breath, stooped, hands to its chest; then it unfolds,
    arching back with its arms spreading wide and its skull tipping back while the jaw opens and the
    body trembles harder. At 2 s the cry breaks: flung back, arms up, jaw wide, shaking. At 3.35 s it
    folds back in over the flower, hugging itself, and straightens into its stoop."""
    S, B, W, C = stand(), breath_in(), howl_spread(), howl_cry()
    P = track(t, [(0, S, 'slow'), (.55, B, 'ease'), (.8, B, 'slow'), (1.9, W, 'in'), (HOWL_RELEASE, W, 'linear'),
                  (2.12, C, 'snap'), (3.35, C, 'linear'), (3.75, B, 'ease'), (4.0, S, 'ease')])
    strain = motion.shaped(t, .9, HOWL_RELEASE) * (1 - motion.shaped(t, 3.35, 3.7))
    cry = motion.shaped(t, HOWL_RELEASE, 2.1) * (1 - motion.shaped(t, 3.35, 3.7))
    shake = strain * .5 + cry * .9
    P['skull'] = add(P['skull'], [motion.tremor(t, 11) * 2.4 * shake, motion.tremor(t, 9, 2) * 1.6 * shake, 0])
    P['jaw'] += motion.tremor(t, 13, 1) * 3 * shake
    for label, seed in (('left', 0.), ('right', 2.7)):
        P[label]['hand'] = add(P[label]['hand'], [0, motion.tremor(t, 10, seed) * .35 * shake, motion.tremor(t, 8, seed + 1) * .3 * shake])
    # A big chest heave as the breath is drawn in.
    P['body'] = add(P['body'], [0, 0, 0])
    return P


def clip_choke(t):
    """The howl broken (staggered or hit hard): the cry chokes off, it hunches with both hands at its
    throat, stumbles back a step, and straightens."""
    mid = clip_howl(CHOKE_FROM)
    C, S = choke(), stand()
    P = track(t, [(0, mid, 'slow'), (.12, C, 'snap'), (.45, C, 'slow'), (1.0, S, 'ease')])
    P['skull'] = add(P['skull'], [motion.shake(t, .1, .4, 9, 2) * 6, 0, 0])
    lift = motion.envelope(t, .15, .1, 0, .15, 'out', 'in')
    P['right']['ankle'][1] += lift * 1.5
    return P


def clip_idle(t):
    """Standing, 4 s loop: it breathes, its head hangs, and twice its shoulders heave with a sob;
    the free hand twitches toward the flower."""
    P = stand()
    breath = math.sin(math.tau * t / 4)
    sob = motion.shake(t, 1.1, .6, 5, 2.2) + motion.shake(t, 2.7, .5, 5, 2.5)
    P['hips'] = add(P['hips'], [0, -.15 * (1 - math.cos(math.tau * t / 4)) / 2, 0])
    P['body'] = add(P['body'], [1.5 * breath + 4 * sob, 0, 0])
    P['skull'] = add(P['skull'], [2 * math.sin(math.tau * t / 4 + .7) + 3 * sob, 4 * math.sin(math.tau * t / 4), 0])
    P['jaw'] += 4 * abs(sob)
    reach = motion.envelope(t, 3.0, .35, .2, .45, 'ease', 'ease')
    P['right']['hand'] = add(P['right']['hand'], [-.8 * reach, 1.2 * reach, -.8 * reach])
    P['right']['grip'] += .3 * reach
    return P


def clip_walk(t):
    """A slow shamble at about 1.5 blocks/s, bowed over the flower; the free arm hangs and swings."""
    P = stand()
    length = CLIP_LENGTHS['walk']; p = t / length; wave = math.sin(p * math.tau)
    P['root'] = [0, 0, -WALK_STRIDE * p]
    bob = -.9 - .45 * (1 + math.cos(2 * p * math.tau)) / 2
    P['hips'] = [.2 * wave, 14.0 + bob, 0]
    P['body'] = [8 + 1.5 * math.cos(2 * p * math.tau), 3 * wave, -1.5 * wave]
    P['skull'] = [12 - 2 * math.sin(2 * p * math.tau), -3 * wave, 1.5 * wave]
    P['right']['hand'] = add(P['right']['hand'], [0, 0, -2.2 * math.cos(p * math.tau)])
    P['left']['hand'] = add(P['left']['hand'], [0, .3 * math.sin(2 * p * math.tau), 0])
    for side, label in ((-1, 'left'), (1, 'right')):
        offset = 0 if side < 0 else .5
        n = math.floor(p + offset); ph = p + offset - n
        contact = n - offset
        old = -WALK_STRIDE * contact - (WALK_STRIDE * .31 + .4); new = old - WALK_STRIDE
        z = old + WALK_STRIDE * p if ph < .62 else old + (new - old) * upright.ease((ph - .62) / .38) + WALK_STRIDE * p
        y = .7 + (1.6 * math.sin((ph - .62) / .38 * math.pi) if ph >= .62 else 0)
        P[label]['ankle'] = [side * 2.3, y, z]
        P[label]['knee'] = [side * .1, 0, -1]
    return P


def clip_attack(t):
    """The shove: it gathers both hands to its chest and leans back, then lunges and thrusts both
    palms out (the hit at 0.65 s), holds, and draws back to its stoop."""
    S, G, X = stand(), shove_gather(), shove_push()
    return track(t, [(0, S, 'slow'), (.45, G, 'ease'), (.55, G, 'slow'), (SHOVE_HIT, X, 'whip'), (.95, X, 'slow'),
                     (1.5, S, 'ease')])


def clip_kneel_down(t):
    """Back at the grave: it bows its head, sinks onto its right knee, then the left, and settles."""
    S, H, K = stand(), half_kneel(), kneel()
    bowed = nudge(stand(), skull=[14, 0, 0], body=[6, 0, 0])
    lowering = blend(H, K, .35)
    return track(t, [(0, S, 'slow'), (.35, bowed, 'ease'), (.85, H, 'ease'), (1.15, lowering, 'ease'),
                     (1.4, K, 'ease')])


def clip_death(t):
    """Struck down standing: jolted back, it drops to its knees, sways over them, and folds forward
    onto its face with its arms out before it; the fist loosens beside the flower."""
    S, K, F = stand(), kneel(), fallen()
    jolt = nudge(stand(), body=[-10, 0, 0], skull=[-24, 0, 0], jaw=14)
    sway = nudge(kneel(), body=[-12, 0, 6], skull=[-14, 8, 0])
    P = track(t, [(0, S, 'slow'), (.12, jolt, 'snap'), (.5, K, 'in'), (.58, nudge(kneel(), hips=[0, -.3, 0]), 'out'),
                  (.95, sway, 'ease'), (1.4, F, 'in'), (1.48, nudge(fallen(), hips=[0, .4, 0], body=[-3, 0, 0]), 'out'),
                  (1.6, F, 'in'), (2.0, F, 'slow')])
    return P


def clip_kneel_death(t):
    """Struck down at the grave: it jerks upright on its knees, then slumps forward over the mound."""
    K, F = kneel(), fallen()
    jolt = nudge(kneel(), body=[-26, 0, 0], skull=[-30, 0, 0], jaw=16)
    return track(t, [(0, K, 'slow'), (.14, jolt, 'snap'), (.4, jolt, 'slow'), (1.0, F, 'in'),
                     (1.08, nudge(fallen(), hips=[0, .4, 0], body=[-3, 0, 0]), 'out'), (1.2, F, 'in'), (1.6, F, 'slow')])


CLIPS = {
    'kneel': (clip_kneel, True), 'notice': (clip_notice, False), 'howl': (clip_howl, False),
    'choke': (clip_choke, False), 'idle': (clip_idle, True), 'walk': (clip_walk, True),
    'attack': (clip_attack, False), 'kneel_down': (clip_kneel_down, False), 'death': (clip_death, False),
    'kneel_death': (clip_kneel_death, False),
}
# Which clips crossfade into which: the end of the first and the start of the second must agree.
TRANSITIONS = [('kneel', 'kneel'), ('kneel', 'notice'), ('notice', 'howl'), ('howl', 'idle'), ('howl', 'walk'),
               ('howl@1.2', 'choke'), ('howl@0.6', 'choke'), ('howl@1.9', 'choke'), ('choke', 'idle'), ('choke', 'walk'), ('idle', 'walk'), ('walk', 'idle'),
               ('idle', 'attack'), ('walk', 'attack'), ('attack', 'idle'), ('attack', 'walk'), ('walk', 'kneel_down'),
               ('idle', 'kneel_down'), ('kneel_down', 'kneel'), ('idle', 'death'), ('walk', 'death'),
               ('kneel', 'kneel_death'), ('idle', 'idle'), ('walk', 'walk')]
REVIEW = {
    'kneel': [0, 1.0, 1.7, 2.15, 2.6, 3.6, 4.4, 5.3],
    'notice': [0, .35, .6, .85, 1.05, 1.5],
    'howl': [0, .55, 1.2, 1.6, 1.9, 2.12, 2.8, 3.6],
    'choke': [0, .12, .45, 1.0],
    'idle': [0, 1.15, 3.2],
    'walk': [0, .225, .45, .675],
    'attack': [0, .45, .6, .65, .95, 1.5],
    'kneel_down': [0, .35, .85, 1.15, 1.4],
    'death': [0, .12, .5, .95, 1.4, 2.0],
    'kneel_death': [0, .14, .7, 1.6],
}


def at(clip, time):
    """Every bone's rotation key nearest a clip time."""
    return {bone: ch['rotation'][min(ch['rotation'], key=lambda k: abs(float(k) - time))]
            for bone, ch in clip['bones'].items() if 'rotation' in ch}


def build():
    """Model, texture and every clip (viewer space, unmirrored) plus solver warnings."""
    m = model()
    geo, skin, glow = pack(m)
    r = rig()
    clips, warnings = {}, {}
    # Every clip's rotation keys are kept continuous; each starts and ends in the Euler forms of
    # the standing idle's first frame, so a crossfade between any two never spins a part.
    reference = {}
    for name in ['idle'] + [n for n in CLIPS if n != 'idle']:
        sampler, loop = CLIPS[name]
        length = CLIP_LENGTHS[name]
        baker = Baker(r, length, loop, align='start')
        # The choke cuts the howl's windup short, so it starts in the windup's forms.
        r.reference = at(clips['howl'], CHOKE_FROM) if name == 'choke' else reference
        if name == 'choke':
            # Carry each limb's hinge sense from the howl, so the choke picks up where it broke off.
            seed = Baker(r, CHOKE_FROM, False)
            for t in seed.times:
                seed.emit(t, to_baker(clip_howl(t)))
            baker.twist = dict(seed.twist)
        data = baker.bake(lambda t, s=sampler: to_baker(s(t)))
        if name == 'idle':
            reference = {bone: ch['rotation'][min(ch['rotation'], key=float)]
                         for bone, ch in data['bones'].items() if 'rotation' in ch}
            r.reference = reference
            baker = Baker(r, length, loop, align='start')
            data = baker.bake(lambda t, s=sampler: to_baker(s(t)))
        for bone, channels in data['bones'].items():
            for kind, keys in channels.items():
                for key in keys:
                    keys[key] = [round(v, 4) + 0.0 for v in keys[key]]
        clips[name] = data
        if baker.clamped:
            warnings[name] = baker.clamped
    return geo, skin, glow, clips, warnings
