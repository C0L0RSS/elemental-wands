"""The Bellback: a hermit crab of grey church stone wearing a cracked bronze bell.

Authored in pixels, front at -Z, feet on Y 0. The bell is its own branch of the rig (not a child
of the crab's body) so the crab can pull itself up inside it when it tucks.
"""
import math

from rig import Clip, Model, blend_poses, span, smooth

NAME = 'bellback'
TEXTURE = (128, 128)
BOUNDS = (2.5, 2.5, 0.6)
BELL_TILT = -22.0  # the bell sits tipped back on the crab, mouth to the front

# Gameplay moments (seconds); written to StoneFactionClips.java for the server.
RING_LENGTH = 2.0
RING_HIT = 1.3
TUCK_LENGTH = 0.4
EMERGE_LENGTH = 0.5
LEGS = [(s, i, z) for s in (1, -1) for i, z in enumerate((-2, 1, 4))]


def leg_name(s, i):
    return f'leg_{"r" if s > 0 else "l"}{i}'


def build():
    m = Model(NAME)
    m.bone('root', None, [0, 0, 0])
    # ---- the crab
    m.bone('body', 'root', [0, 4, 0])
    m.cube('body', [-4, 2, -5], [8, 5, 9], 'shell')
    m.cube('body', [-3, 3, -6], [6, 2, 1], 'shell')
    for s, i, z in LEGS:
        name = leg_name(s, i)
        m.bone(name, 'body', [s * 4, 4, z])
        m.cube(name, [4 if s > 0 else -9, 3, z - 1], [5, 2, 2], 'leg')
        m.bone(name + '_tip', name, [s * 9, 4, z])
        m.cube(name + '_tip', [8 if s > 0 else -10, 0, z - 1], [2, 4, 2], 'leg')
    for s, side in ((1, 'r'), (-1, 'l')):
        m.bone('stalk_' + side, 'body', [s * 2, 6, -5])
        m.cube('stalk_' + side, [2 if s > 0 else -3, 6, -6], [1, 4, 1], 'shell')
        m.cube('stalk_' + side, [2 if s > 0 else -4, 10, -7], [2, 2, 2], 'eye')
    # The big claw on the authored right (the game's mirror puts it on the crab's left), a small one opposite.
    m.bone('arm_r', 'body', [3, 3, -5])
    m.cube('arm_r', [3, 2, -8], [2, 2, 3], 'shell')
    m.bone('claw_r', 'arm_r', [4, 3, -8])
    m.cube('claw_r', [2, 1, -12], [5, 4, 4], 'claw')
    m.cube('claw_r', [2, 1, -15], [3, 2, 3], 'claw', {'tip': True})
    m.bone('pincer_r', 'claw_r', [4, 5, -12])
    m.cube('pincer_r', [3, 3, -15], [3, 2, 3], 'claw', {'tip': True})
    m.bone('arm_l', 'body', [-3, 3, -5])
    m.cube('arm_l', [-5, 2, -7], [2, 2, 2], 'shell')
    m.bone('claw_l', 'arm_l', [-4, 3, -7])
    m.cube('claw_l', [-6, 2, -10], [3, 3, 3], 'claw')
    m.cube('claw_l', [-6, 2, -12], [2, 1, 2], 'claw', {'tip': True})
    m.bone('pincer_l', 'claw_l', [-5, 4, -10])
    m.cube('pincer_l', [-6, 3, -12], [2, 1, 2], 'claw', {'tip': True})
    # ---- the bell, hinged at the crab's back
    m.bone('bell', 'root', [0, 7, 6])
    # Lip (the sound bow): a hollow ring, with a chip out of the front left corner.
    m.cube('bell', [-5, 6, -5], [12, 2, 2], 'bronze', {'inner': 'south', 'crack': 'north'})
    m.cube('bell', [-7, 6, 7], [14, 2, 2], 'bronze', {'inner': 'north'})
    m.cube('bell', [-7, 6, -3], [2, 2, 10], 'bronze', {'inner': 'east'})
    m.cube('bell', [5, 6, -3], [2, 2, 10], 'bronze', {'inner': 'west'})
    # The flare, narrower, the crack running on up it.
    m.cube('bell', [-6, 8, -4], [12, 2, 2], 'bronze', {'inner': 'south', 'crack': 'north', 'crack_full': True})
    m.cube('bell', [-6, 8, 6], [12, 2, 2], 'bronze', {'inner': 'north'})
    m.cube('bell', [-6, 8, -2], [2, 2, 8], 'bronze', {'inner': 'east'})
    m.cube('bell', [4, 8, -2], [2, 2, 8], 'bronze', {'inner': 'west'})
    # A straight waist, a rounded shoulder, the crown and its hanging loop.
    m.cube('bell', [-5, 10, -3], [10, 4, 10], 'bronze', {'crack': 'north', 'crack_full': True})
    m.cube('bell', [-4, 14, -2], [8, 2, 8], 'bronze')
    m.cube('bell', [-3, 16, -1], [6, 1, 6], 'bronze')
    m.cube('bell', [-3, 17, 1], [2, 2, 2], 'bronze')
    m.cube('bell', [1, 17, 1], [2, 2, 2], 'bronze')
    m.cube('bell', [-3, 19, 1], [6, 1, 2], 'bronze')
    m.bone('clapper', 'bell', [0, 10, 2])
    m.cube('clapper', [-1, 6, 1], [2, 4, 2], 'iron')
    m.cube('clapper', [-2, 4, 0], [4, 2, 4], 'iron')
    return m

# ------------------------------------------------------------------ poses

Z3 = (0, 0, 0)
ONE = (1, 1, 1)


def put(p, bone, rot=Z3, pos=Z3, scale=ONE):
    p[bone] = (tuple(rot), tuple(pos), tuple(scale))


def add(p, bone, rot=Z3, pos=Z3):
    r, q, s = p.get(bone, (Z3, Z3, ONE))
    p[bone] = (tuple(a + b for a, b in zip(r, rot)), tuple(a + b for a, b in zip(q, pos)), s)


def raise_leg(s, angle):
    """Rotation that lifts a leg's foot by `angle` degrees, for either side."""
    return (0, 0, -s * angle)


def stance():
    p = {}
    put(p, 'bell', (BELL_TILT, 0, 0))
    for s, i, z in LEGS:
        put(p, leg_name(s, i), raise_leg(s, 8))
        put(p, leg_name(s, i) + '_tip', raise_leg(s, -8))
    put(p, 'arm_r', (-10, 8, 0))
    put(p, 'arm_l', (-10, -8, 0))
    return p


def tucked():
    p = stance()
    put(p, 'bell', (0, 0, 0), (0, -6, 0))
    put(p, 'body', (0, 0, 0), (0, -2.5, 0), (0.85, 0.85, 0.85))
    for s, i, z in LEGS:
        put(p, leg_name(s, i), raise_leg(s, 70), (-s * 2, 0, 0), (0.4, 0.4, 0.4))
        put(p, leg_name(s, i) + '_tip', raise_leg(s, 60))
    put(p, 'arm_r', (70, 0, 0), (0, 0, 3), (0.5, 0.5, 0.5))
    put(p, 'arm_l', (70, 0, 0), (0, 0, 3), (0.5, 0.5, 0.5))
    put(p, 'stalk_r', (60, 0, 0), (0, -2, 0), (0, 0, 0))
    put(p, 'stalk_l', (60, 0, 0), (0, -2, 0), (0, 0, 0))
    return p


def idle(t):
    p = stance()
    w = 2 * math.pi * t / 2.0
    add(p, 'body', pos=(0, 0.25 * math.sin(w), 0))
    add(p, 'bell', rot=(1.5 * math.sin(w), 0, 0), pos=(0, 0.25 * math.sin(w), 0))
    add(p, 'stalk_r', rot=(0, 0, 6 * math.sin(w * 2 + 0.6)))
    add(p, 'stalk_l', rot=(0, 0, -6 * math.sin(w * 2)))
    snap = max(0.0, math.sin(w * 2)) ** 6
    add(p, 'pincer_r', rot=(-25 * snap, 0, 0))
    add(p, 'pincer_l', rot=(-20 * max(0.0, math.sin(w * 2 + 2)) ** 6, 0, 0))
    return p


def walk(t):
    """A sideways skitter: alternating tripods, body swaying across the step."""
    p = stance()
    w = 2 * math.pi * t / 0.5
    for s, i, z in LEGS:
        group = (i + (0 if s > 0 else 1)) % 2
        ph = w + group * math.pi
        lift = max(0.0, math.sin(ph))
        add(p, leg_name(s, i), rot=raise_leg(s, 28 * lift))
        add(p, leg_name(s, i), rot=(0, 18 * math.cos(ph), 0))
        add(p, leg_name(s, i) + '_tip', rot=raise_leg(s, -14 * lift))
    add(p, 'body', rot=(0, 0, 4 * math.sin(w)), pos=(0.6 * math.sin(w), 0.3 * abs(math.cos(w)), 0))
    add(p, 'bell', rot=(0, 0, 3 * math.sin(w - 0.4)), pos=(0.6 * math.sin(w - 0.3), 0.3 * abs(math.cos(w)), 0))
    add(p, 'stalk_r', rot=(0, 0, 8 * math.sin(w + 1)))
    add(p, 'stalk_l', rot=(0, 0, 8 * math.sin(w + 1)))
    return p


def ring(t):
    """Rear and haul the bell back (a long, shaking windup), swing it down, ring, settle."""
    p = stance()
    rear = span(t, 0.0, 0.9) * (1 - span(t, RING_HIT - 0.1, RING_HIT))
    swing = span(t, RING_HIT - 0.1, RING_HIT)
    settle = span(t, 1.55, RING_LENGTH)
    shake = span(t, 0.8, 1.0) * (1 - swing)
    lift = 2.2 * rear
    add(p, 'body', rot=(-28 * rear + 10 * swing * (1 - settle), 0, 0), pos=(0, lift, 0))
    add(p, 'bell', rot=(-26 * rear + 30 * swing * (1 - settle) + 3 * shake * math.sin(t * 70), 0,
                        2.5 * shake * math.sin(t * 90)), pos=(0, lift + 1.5 * rear, 0))
    for s, i, z in LEGS:
        front = 1 if i == 0 else 0
        add(p, leg_name(s, i), rot=raise_leg(s, (35 * front - 6 * (1 - front)) * rear))
        add(p, leg_name(s, i) + '_tip', rot=raise_leg(s, -20 * (1 - front) * rear))
    add(p, 'arm_r', rot=(-55 * rear + 30 * swing * (1 - settle), 0, -15 * rear))
    add(p, 'arm_l', rot=(-55 * rear + 30 * swing * (1 - settle), 0, 15 * rear))
    add(p, 'pincer_r', rot=(-35 * rear, 0, 0))
    add(p, 'pincer_l', rot=(-35 * rear, 0, 0))
    add(p, 'stalk_r', rot=(-20 * rear, 0, -10 * rear))
    add(p, 'stalk_l', rot=(-20 * rear, 0, 10 * rear))
    if t >= RING_HIT:
        k = t - RING_HIT
        decay = math.exp(-k * 4.5) * (1 - settle)
        add(p, 'bell', rot=(0, 0, 7 * math.sin(2 * math.pi * 11 * k) * decay))
        add(p, 'clapper', rot=(28 * math.sin(2 * math.pi * 5 * k) * decay, 0, 0))
        add(p, 'stalk_r', rot=(0, 0, 25 * math.sin(2 * math.pi * 8 * k) * decay))
        add(p, 'stalk_l', rot=(0, 0, -25 * math.sin(2 * math.pi * 8 * k) * decay))
    return p


def tuck(t):
    return blend_poses(stance(), tucked(), span(t, 0.0, TUCK_LENGTH - 0.05))


def tucked_loop(t):
    p = tucked()
    shiver = span(t, 1.5, 1.6) * (1 - span(t, 1.7, 1.8))
    add(p, 'bell', rot=(0, 0, 1.5 * shiver * math.sin(t * 120)))
    return p


def emerge(t):
    f = span(t, 0.0, EMERGE_LENGTH - 0.1)
    p = blend_poses(tucked(), stance(), f)
    pop = math.sin(math.pi * f) * (1 - f)
    add(p, 'body', pos=(0, 1.5 * pop, 0))
    add(p, 'bell', pos=(0, 1.5 * pop, 0))
    return p


def clips():
    return [
        Clip('idle', 2.0, True, idle),
        Clip('walk', 0.5, True, walk),
        Clip('ring', RING_LENGTH, False, ring),
        Clip('tuck', TUCK_LENGTH, 'hold_on_last_frame', tuck),
        Clip('tucked', 2.0, True, tucked_loop),
        Clip('emerge', EMERGE_LENGTH, False, emerge),
    ]


REVIEW = [('idle', 0.0), ('ring', 0.85), ('ring', RING_HIT), ('ring', 1.45), ('tucked', 0.0), ('emerge', 0.30), ('walk', 0.12)]
