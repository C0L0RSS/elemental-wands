"""The petrified congregation (entity id `stone_zombie`): a robed parishioner turned to the
Guardian's church stone, kept still in prayer until a bell or a blow wakes it.

Authored in pixels, front at -Z, feet on Y 0. Weathered crust plates are their own bones so
they can crack away on waking; awake, they are hidden, and the eyes (a glow mask) open.
"""
import math

from rig import Clip, Model, blend_poses, span

NAME = 'stone_zombie'
TEXTURE = (128, 128)
BOUNDS = (3, 3, 1.2)
POSES = ('kneel_pray', 'stand_pray', 'kneel_plead', 'stand_weep')
WAKE_LENGTH = 1.6
ATTACK_LENGTH = 1.5
ATTACK_HIT = 0.95
CRUSTS = ('crust_hood', 'crust_back', 'crust_chest', 'crust_sh_r', 'crust_sh_l', 'crust_thigh_r', 'crust_shin_l')


def build():
    m = Model(NAME)
    m.bone('root', None, [0, 0, 0])
    m.bone('hips', 'root', [0, 12, 0])
    m.cube('hips', [-4, 10, -3], [8, 3, 6], 'robe')
    m.bone('leg_r', 'hips', [2, 12, 0])
    m.cube('leg_r', [0, 6, -3], [4, 6, 6], 'robe')
    m.bone('shin_r', 'leg_r', [2, 6, 0])
    m.cube('shin_r', [0, 0, -2], [4, 6, 4], 'robe', {'hem': True})
    m.cube('shin_r', [1, 0, -3], [3, 1, 1], 'skin')
    m.mirror_x('leg_r', 'leg_l', 'hips')
    m.mirror_x('shin_r', 'shin_l', 'leg_l')
    m.bone('torso', 'hips', [0, 13, 0])
    m.cube('torso', [-4, 13, -3], [8, 9, 6], 'robe')
    m.cube('torso', [-5, 21, -3], [10, 3, 6], 'robe')
    m.cube('torso', [-4, 13, -4], [8, 1, 1], 'robe')  # a cord at the waist
    m.bone('head', 'torso', [0, 24, 0])
    m.cube('head', [-4, 24, -4], [8, 8, 7], 'head')
    m.cube('head', [-5, 24, 0], [10, 9, 4], 'robe', {'hem': True})  # the veil behind
    m.cube('head', [-5, 31, -5], [10, 2, 5], 'robe')  # the veil's brow over the face
    m.bone('eyes', 'head', [0, 28, -4])
    m.cube('eyes', [-3, 28, -4.4], [2, 1, 1], 'glow')
    m.cube('eyes', [1, 28, -4.4], [2, 1, 1], 'glow')
    m.bone('arm_r', 'torso', [6, 23, 0])
    m.cube('arm_r', [4, 17, -2], [4, 7, 4], 'robe')
    m.bone('fore_r', 'arm_r', [6, 17, 0])
    m.cube('fore_r', [4, 12, -2], [4, 5, 4], 'robe', {'hem': True})
    m.cube('fore_r', [5, 10, -2], [2, 2, 3], 'skin')
    m.mirror_x('arm_r', 'arm_l', 'torso')
    m.mirror_x('fore_r', 'fore_l', 'arm_l')
    # Crust: each plate flies off on its own when the statue wakes.
    m.bone('crust_hood', 'head', [0, 33, 0])
    m.cube('crust_hood', [-5, 33, -5], [10, 1, 9], 'crust')
    m.bone('crust_back', 'torso', [0, 19, 3])
    m.cube('crust_back', [-4, 14, 3], [8, 8, 1], 'crust')
    m.bone('crust_chest', 'torso', [-1, 18, -3])
    m.cube('crust_chest', [-3, 15, -4], [5, 5, 1], 'crust')
    m.bone('crust_sh_r', 'arm_r', [6, 24, 0])
    m.cube('crust_sh_r', [4, 24, -2], [4, 1, 4], 'crust')
    m.cube('crust_sh_r', [8, 18, -2], [1, 5, 4], 'crust')
    m.mirror_x('crust_sh_r', 'crust_sh_l', 'arm_l')
    m.bone('crust_thigh_r', 'leg_r', [2, 9, -3])
    m.cube('crust_thigh_r', [0, 7, -4], [4, 4, 1], 'crust')
    m.bone('crust_shin_l', 'shin_l', [-2, 3, -2])
    m.cube('crust_shin_l', [-4, 1, -3], [3, 3, 1], 'crust')
    return m


def glows(cube, face, x, y, w, h):
    return cube.material == 'glow'

# ------------------------------------------------------------------ poses

Z3 = (0, 0, 0)
ONE = (1, 1, 1)
ZERO = (0, 0, 0)


def put(p, bone, rot=Z3, pos=Z3, scale=ONE):
    p[bone] = (tuple(rot), tuple(pos), tuple(scale))


def add(p, bone, rot=Z3, pos=Z3):
    r, q, s = p.get(bone, (Z3, Z3, ONE))
    p[bone] = (tuple(a + b for a, b in zip(r, rot)), tuple(a + b for a, b in zip(q, pos)), s)


def arms(p, upper, fore):
    """Symmetric arms: rotations given for the authored right; the left mirrors Y and Z."""
    put(p, 'arm_r', upper)
    put(p, 'fore_r', fore)
    put(p, 'arm_l', (upper[0], -upper[1], -upper[2]))
    put(p, 'fore_l', (fore[0], -fore[1], -fore[2]))


def praying_arms(p):
    arms(p, (-14, 0, 20), (-104, 0, 16))


def kneel(p, fold=1):
    # Sit back on the heels, with the thighs visible in front of the robe. Keep the lowest
    # corner of the foot on the floor as the shin swings down during the rise.
    thigh = 64 * fold
    shin = 90 * fold
    hip = 6 * math.cos(math.radians(thigh)) + 6 * math.cos(math.radians(shin)) + 3 * math.sin(math.radians(shin))
    put(p, 'root', Z3, (0, hip - 12, 3 * fold))
    for side in ('r', 'l'):
        put(p, 'leg_' + side, (-thigh, 0, 0))
        put(p, 'shin_' + side, (shin + thigh, 0, 0))


def statue(name, awake=False):
    p = {}
    for crust in CRUSTS:
        put(p, crust, Z3, Z3, ZERO if awake else ONE)
    put(p, 'eyes', Z3, Z3, ONE if awake else ZERO)
    if name == 'kneel_pray':
        kneel(p)
        put(p, 'torso', (29, 0, 0))
        put(p, 'head', (32, 0, 0))
        arms(p, (6, 0, 22), (-94, 0, 18))
    elif name == 'stand_pray':
        put(p, 'torso', (5, 0, 0))
        put(p, 'head', (28, 0, 0))
        praying_arms(p)
    elif name == 'kneel_plead':
        kneel(p)
        put(p, 'torso', (3, 0, 0))
        put(p, 'head', (-38, 0, 0))
        arms(p, (-108, 0, -22), (-24, 0, 0))
    elif name == 'stand_weep':
        put(p, 'torso', (16, 0, 0))
        put(p, 'head', (34, 0, 0))
        arms(p, (-40, 0, 16), (-112, 0, 8))
    elif name == 'awake':
        put(p, 'torso', (6, 0, 0))
        put(p, 'head', (6, 0, 0))
        praying_arms(p)
    return p


def awake_stance():
    return statue('awake', awake=True)


def hold(name):
    return lambda t: statue(name)


# Where each plate flies when it cracks off: (sideways, up, forward-back) in pixels, and spin.
FLIGHT = {
    'crust_hood': ((3, 4, 6), (40, 0, 30)),
    'crust_back': ((0, 2, 8), (-50, 0, 0)),
    'crust_chest': ((-2, 1, -7), (60, 0, 20)),
    'crust_sh_r': ((7, 3, 0), (0, 0, -70)),
    'crust_sh_l': ((-7, 3, 0), (0, 0, 70)),
    'crust_thigh_r': ((3, 0, -6), (50, 0, 0)),
    'crust_shin_l': ((-3, 0, -5), (40, 0, 0)),
}
CRACK_AT = {'crust_hood': 0.35, 'crust_back': 0.5, 'crust_chest': 0.42, 'crust_sh_r': 0.55,
            'crust_sh_l': 0.62, 'crust_thigh_r': 0.75, 'crust_shin_l': 0.82}


def wake(name):
    def fn(t):
        start, end = statue(name), awake_stance()
        rise = span(t, 0.55, 1.4)
        p = blend_poses(start, end, rise)
        if name.startswith('kneel_'):
            kneel(p, 1 - rise)
        # A shudder through the stone before it gives.
        shudder = span(t, 0.0, 0.15) * (1 - span(t, 0.5, 0.75))
        add(p, 'torso', rot=(1.8 * shudder * math.sin(t * 95), 0, 1.5 * shudder * math.sin(t * 77)))
        add(p, 'head', rot=(0, 2.5 * shudder * math.sin(t * 60), 0))
        # A heavy shrug once the shell is breaking.
        shrug = math.sin(math.pi * span(t, 0.6, 1.2))
        add(p, 'arm_r', rot=(0, 0, 10 * shrug))
        add(p, 'arm_l', rot=(0, 0, -10 * shrug))
        add(p, 'torso', rot=(-6 * shrug, 0, 0))
        for crust in CRUSTS:
            at = CRACK_AT[crust]
            k = max(0.0, t - at)
            if t < at:
                jig = span(t, at - 0.25, at)
                put(p, crust, (1.5 * jig * math.sin(t * 140), 0, 0), Z3, ONE)
                continue
            (dx, dy, dz), (rx, ry, rz) = FLIGHT[crust]
            fly = min(1.0, k / 0.55)
            fall = 30 * k * k
            size = max(0.0, 1 - span(k, 0.25, 0.55))
            put(p, crust, (rx * fly, ry * fly, rz * fly), (dx * fly, dy * fly - fall, dz * fly), (size, size, size))
        open_eyes = span(t, 1.0, 1.25)
        put(p, 'eyes', Z3, Z3, (open_eyes, open_eyes, open_eyes))
        return p
    return fn


def idle(t):
    p = awake_stance()
    w = 2 * math.pi * t / 3.0
    add(p, 'torso', rot=(1.2 * math.sin(w), 0, 1.0 * math.sin(w * 0.5)))
    add(p, 'head', rot=(2 * math.sin(w + 1), 4 * math.sin(w * 0.5), 0))
    return p


def walk(t):
    """A heavy trudge, hands still clasped."""
    p = awake_stance()
    w = 2 * math.pi * t / 1.2
    s = math.sin(w)
    add(p, 'leg_r', rot=(-22 * s, 0, 0))
    add(p, 'leg_l', rot=(22 * s, 0, 0))
    add(p, 'shin_r', rot=(16 * max(0.0, math.sin(w + 1.6)), 0, 0))
    add(p, 'shin_l', rot=(16 * max(0.0, -math.sin(w + 1.6)), 0, 0))
    add(p, 'hips', rot=(0, 6 * s, 3 * s), pos=(0, -0.6 * abs(math.cos(w)), 0))
    add(p, 'torso', rot=(2, -5 * s, -3 * s))
    add(p, 'head', rot=(0, 3 * s, 0))
    return p


def attack(t):
    """Clasped hands hauled overhead (the windup), brought down like a hammer, then a slow recovery."""
    p = awake_stance()
    hit = ATTACK_HIT
    raise_ = span(t, 0.0, 0.75) * (1 - span(t, hit - 0.08, hit))
    slam = span(t, hit - 0.08, hit) * (1 - span(t, 1.15, ATTACK_LENGTH))
    tremble = span(t, 0.6, 0.75) * (1 - span(t, hit - 0.08, hit))
    up = blend_poses(awake_stance(), {}, 0)
    arms(up, (-172, 0, 12), (-24, 0, 6))
    put(up, 'torso', (-14, 0, 0))
    put(up, 'head', (-10, 0, 0))
    down = blend_poses(awake_stance(), {}, 0)
    arms(down, (-62, 0, 14), (-12, 0, 6))
    put(down, 'torso', (34, 0, 0))
    put(down, 'head', (18, 0, 0))
    put(down, 'hips', (0, 0, 0), (0, -1.5, 0))
    p = blend_poses(blend_poses(p, up, raise_), down, slam)
    add(p, 'torso', rot=(1.5 * tremble * math.sin(t * 110), 0, 1.5 * tremble * math.sin(t * 90)))
    for crust in CRUSTS:
        put(p, crust, Z3, Z3, ZERO)
    put(p, 'eyes', Z3, Z3, ONE)
    return p


def clips():
    out = []
    for i, name in enumerate(POSES):
        out.append(Clip(f'statue_{i}', 0.0, 'hold_on_last_frame', hold(name)))
    for i, name in enumerate(POSES):
        out.append(Clip(f'wake_{i}', WAKE_LENGTH, 'hold_on_last_frame', wake(name)))
    out += [Clip('idle', 3.0, True, idle), Clip('walk', 1.2, True, walk), Clip('attack', ATTACK_LENGTH, False, attack)]
    return out


REVIEW = [('statue_0', 0), ('statue_1', 0), ('statue_2', 0), ('statue_3', 0), ('wake_0', 0.7), ('wake_0', 1.6),
          ('attack', 0.75), ('attack', ATTACK_HIT), ('walk', 0.3)]
