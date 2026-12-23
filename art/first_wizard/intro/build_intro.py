#!/usr/bin/env python3
"""The First Wizard's intro: the scene's script, baked for the game.

The sky over the End opens to take the dragon's breath, turns it on the dragon, then folds into
a copy of the first player. The dragon dies once per world. Later attempts play only the
condensing ('short'). The same camera and ink channels drive the last shots of both edits.

This script owns the whole scene on one clock (20 ticks a second), for both versions:
  - the camera, one shot after another, with hard cuts, and the fade in;
  - the dragon (the vanilla model, drawn by each client as an actor): where it is, which way it faces,
    its extra nose pitch and roll, its wing beat, when it is struck and how far its death has run;
  - the breath into the pool, the bloom, the stream back and what is left of the dragon;
  - the sky's span and the moving centre of the pour, the pour, how far the copy has formed,
    when it raises its head, and its name.

Points are relative to the End arena's centre: +X east, +Z south, y up from the fight floor's top (so a
point (x, y, z) here is the world's (0.5 + x, 64 + y, 0.5 + z)). The players arrive at (0, 0, 42) facing
north; the copy forms at FORM, between them and the centre, under the closing sky.

  py -3 art/first_wizard/intro/build_intro.py        writes intro-track.json beside this file
  ... --install                                      also writes the game's copy
  ... --check                                        fails if either copy is stale
"""
import argparse
import json
import math
from pathlib import Path

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[2]
TRACK = HERE/'intro-track.json'
RUNTIME = ROOT/'src/main/resources/assets/elementalwands/cinematics/first_wizard_intro.json'
RATE = 20

# ---------------------------------------------------------------- where things are
ARRIVAL = (0., 0., 42.)                 # in step with EndArena.ARRIVAL
EYE = 1.62
FORM = (0., 0., 24.)                    # 18 blocks in front of the players
POOL_R = 208.                           # nominal radius of the full canopy
BLOOM = (0., 30.646, 6.)                # the cleft, where both breath and countershot meet the sky

# ---------------------------------------------------------------- the clock (ticks), the full scene
B = {
    'island': 0, 'miss': 78, 'lash': 94, 'arrive': 130, 'wound': 184, 'under': 240,
    'spit': 258, 'repel': 274, 'turn': 360, 'skim': 398,
    'hover': 440, 'breath': 450, 'breath_end': 540, 'bloom': 460, 'bloom_full': 560,
    'flee': 615, 'back': 630, 'catch': 648, 'death': 680, 'burst': 860, 'quiet': 940,
    'sag': 1030, 'touch': 1110, 'form': 1120, 'drain_end': 1410, 'grip': 1383, 'strand': 1395, 'formed': 1425,
    'raise': 1430, 'raised': 1480, 'title': 1490, 'title_end': 1590, 'return': 1590, 'length': 1650,
}
HITS = [648, 668, 692, 718, 746, 776]
CONDENSING = ('sag', 'touch', 'form', 'drain_end', 'grip', 'strand', 'formed', 'raise', 'raised', 'title', 'title_end', 'return', 'length')
SHORT_SAG = 150                             # the short scene: the pool waiting overhead, then the same condensing


def short_beats():
    shift = SHORT_SAG-B['sag']
    out = {'waiting': 0}
    for k in CONDENSING: out[k] = B[k]+shift
    return out


EASE = {'io': lambda f: f*f*(3-2*f), 'lin': lambda f: f, 'out': lambda f: 1-(1-f)**2, 'in': lambda f: f*f,
        'slow': lambda f: f*f*f*(f*(6*f-15)+10), 'in3': lambda f: f*f*f}


def key(t, rows):
    """rows: (tick, value[, ease]); the ease names how the move arrives at that row. Values are numbers or tuples."""
    def lerp(a, b, f):
        if isinstance(a, tuple): return tuple(x+(y-x)*f for x, y in zip(a, b))
        return a+(b-a)*f
    if t <= rows[0][0]: return rows[0][1]
    for a, b in zip(rows, rows[1:]):
        if t <= b[0]:
            f = (t-a[0])/(b[0]-a[0])
            return lerp(a[1], b[1], EASE[b[2] if len(b) > 2 else 'io'](f))
    return rows[-1][1]


def clamp(v, lo=0., hi=1.): return max(lo, min(hi, v))
def add(a, b): return tuple(x+y for x, y in zip(a, b))
def sub(a, b): return tuple(x-y for x, y in zip(a, b))
def mul(a, k): return tuple(x*k for x in a)
def length(a): return math.sqrt(sum(x*x for x in a))
def mix(a, b, f): return tuple(x+(y-x)*f for x, y in zip(a, b))


def spline(t, rows):
    """A rail with a continuous velocity through each mark, no overshoot at a change of direction.
    Interpolate each axis independently. The harmonic mean limits the slope when marks bunch up."""
    if t <= rows[0][0]: return rows[0][1]
    if t >= rows[-1][0]: return rows[-1][1]
    i = next(i for i in range(len(rows)-1) if t <= rows[i+1][0])
    span = rows[i+1][0]-rows[i][0]
    u = (t-rows[i][0])/span

    def component(axis):
        def val(j): return rows[j][1] if axis is None else rows[j][1][axis]
        def speed(j): return (val(j+1)-val(j))/(rows[j+1][0]-rows[j][0])
        def tangent(j):
            if j == 0: return speed(0)
            if j == len(rows)-1: return speed(j-1)
            a, b = speed(j-1), speed(j)
            return 0 if a*b <= 0 else 2*a*b/(a+b)
        return (val(i)+(val(i+1)-val(i))*EASE['io'](u)
                + span*u*(1-u)*((1-u)*tangent(i)-u*tangent(i+1)))

    if isinstance(rows[0][1], tuple): return tuple(component(j) for j in range(len(rows[0][1])))
    return component(None)


# ---------------------------------------------------------------- the dragon
HOVER = (0., 13., 21.)                      # under the pool's south side, facing north into it
CAUGHT = (17., 12., 9.)                     # intercept point, fleeing east
FLEE_V = (.75, -.1, -.35)


def flight(t):
    """The right arm overshoots. Drop inside its arc. The left one connects.
    Slip across the watcher losing height, turn to spit at the barb and falter."""
    x, z = spline(t, [
        (0, (-26., 24.)), (18, (-7., 33.)), (29, (5., 33.)), (47, (22., 22.)),
        (59, (27., 10.)), (71, (25., -2.)), (82, (18., -10.)),
        (101, (2., -15.)), (119, (-10., -13.)), (144, (-22., -5.)),
        (161, (-25., 4.)), (177, (-23., 14.)), (184, (-20., 19.)),
        (195, (-12., 26.)), (210, (0., 31.)), (222, (11., 29.)), (237, (21., 20.)),
        (249, (23., 11.)), (259, (21., 4.)), (273, (16., -5.)),
        (292, (11., -17.)), (310, (0., -22.)), (330, (-13., -18.)),
        (345, (-20., -11.)), (360, (-23., 0.))])
    y = spline(t, [
        (0, 14), (34, 10.5), (58, 15.), (66, 14.1), (82, 6.75), (92, 8.55),
        (121, 16.5), (155, 15.7), (175, 12.4), (184, 11.5), (191, 8.1),
        (203, 6.05), (211, 6.6), (238, 13.8), (258, 16.7), (268, 15.5),
        (282, 16.3), (295, 14.2), (307, 10.4), (321, 9.65), (339, 13.7),
        (347, 13.3), (360, 11.9)])
    return x, y, z


def hermite(p0, v0, p1, v1, s, span):
    h00, h10, h01, h11 = 2*s**3-3*s**2+1, s**3-2*s**2+s, -2*s**3+3*s**2, s**3-s**2
    return tuple(h00*a+h10*span*b+h01*c+h11*span*d for a, b, c, d in zip(p0, v0, p1, v1))


def hover(t):
    # Brace, exhale, get pushed back by the jet. Ease cautiously toward the fading
    # flare before it turns, then pull the head back a beat before the body flees.
    return spline(t, [
        (440, HOVER), (448, (-.24, 13.96, 20.45)), (454, (-.26, 13.79, 20.34)),
        (470, (-.1, 12.68, 21.35)), (496, (.35, 12.44, 21.9)), (525, (.4, 13., 22.6)),
        (541, (.05, 12.64, 22.83)), (577, (-.87, 13.52, 21.25)), (597, (-.66, 13.35, 20.12)),
        (608, (-.32, 13., 20.42)), (615, (.34, 13.48, 20.73))])


def strike(t, i):
    """A blow drives through the chest, rings once and dies away before the next."""
    f = (t-HITS[i])/(HITS[i+1]-HITS[i] if i+1 < len(HITS) else 33)
    if not 0 < f < 1: return 0
    return key(f, [(0., 0), (.18, 1., 'out'), (.62, -.19), (1., 0)])


def dragon_pos(t):
    if t <= B['turn']: return flight(t)
    if t <= B['hover']:
        # The damaged wing folds in. Fall nearly to the stone before the braking strokes.
        span = B['hover']-B['turn']
        s = (t-B['turn'])/span
        arc = hermite(flight(360), (0, -.1, .733), HOVER, (-.03, .12, -.085), s, span)
        y = spline(t, [(360, 11.9), (375, 9.1), (389, 5.1), (398, 3.48), (402, 3.86),
                       (411, 6.7), (421, 9.1), (440, 13.)])
        return arc[0], y, arc[2]+6.7*math.sin(s*math.pi)**2
    if t <= B['flee']: return hover(t)
    if t <= B['catch']:
        span = B['catch']-B['flee']
        s = (t-B['flee'])/span
        return add(hermite(hover(B['flee']), (.09, .05, .02), CAUGHT, FLEE_V, s, span),
                   (0, -1.6*math.sin(math.pi*s)**2, 0))

    tau = t-B['catch']
    drift = mul(FLEE_V, 7.2*(1-math.exp(-tau/7.2)))
    lift = spline(t, [(648, 0.), (663, .016), (685, .17), (740, .42),
                      (785, .53), (834, .92), (860, 1.)])
    # Each blow knocks the dragon away from the source. Between blows the jaw hauls
    # it higher, lifting the near wing first. A last contraction before the burst.
    blow = sum(strike(t, i)*k for i, k in enumerate((1.18, .87, .98, .76, 1.08, 1.35)))
    return add(add(CAUGHT, drift), add(mul((-4.5, 10.2, -.75), lift), mul((.62, -.71, .32), blow)))


def yaw_of(v):
    """The dragon faces (sin yaw, -cos yaw) on the ground plane: vanilla's head offset."""
    return math.degrees(math.atan2(v[0], -v[2]))


def unwrap(prev, cur):
    while cur-prev > 180: cur -= 360
    while cur-prev < -180: cur += 360
    return cur


def dragon_turn(t, prev_yaw):
    """Yaw, extra nose pitch (degrees, up), roll (degrees, right wing down).
    Lead with the head. The vanilla neck and tail also follow the last few turns."""
    if t < 393:
        yaw = yaw_of(sub(dragon_pos(t+4), dragon_pos(t-2)))
        # Turn across the flight path to meet the descending barb, then peel away.
        yaw += spline(t, [(0, 0), (178, 0), (189, 9), (203, -4), (227, 0),
                          (240, -6), (252, -38), (260, -45), (268, -26), (285, 0),
                          (313, 4), (333, 0), (360, 0)])
    elif t <= B['catch']:
        yaw = spline(t, [(392, 136.), (400, 113.), (412, 64.), (428, 11.), (441, 1.), (462, -1.2),
                         (490, -2.6), (538, -1.), (560, 5.), (590, 3.), (606, -1.5),
                         (620, 32.), (636, 58.), (648, yaw_of(FLEE_V))])
    else:
        yaw = spline(t, [(648, yaw_of(FLEE_V)), (681, 80.), (710, 52.), (750, 77.),
                         (786, 63.), (830, 21.), (860, 16.)])
    pitch = spline(t, [
        (0, -4.), (32, -1.), (55, 4.), (71, -13.), (90, 10.), (119, 1.), (151, -3.),
        (183, -1.), (188, -16.), (204, 4.), (226, 7.), (240, 1.), (259, 13.),
        (264, 9.), (286, 3.), (300, -13.), (311, -7.), (321, 8.), (341, 2.),
        (352, 2.), (361, -10.), (371, -5.), (383, -7.), (396, 5.), (405, 11.), (416, 8.), (430, 18.),
        (439, 27.), (448, 46.), (454, 40.), (468, 38.), (494, 41.), (532, 38.),
        (540, 40.), (554, 26.), (583, 17.), (600, 22.), (612, 12.), (625, -8.),
        (638, -3.), (648, 6.), (664, 17.), (685, 9.), (711, 27.), (738, 6.),
        (765, 26.), (783, 4.), (822, -24.), (849, -33.), (860, -30.)])
    roll = spline(t, [
        (0, -14.), (46, -23.), (57, -10.), (75, -58.), (98, -9.), (133, -14.),
        (161, -21.), (182, -13.), (190, 22.), (205, -15.), (223, -29.),
        (244, -11.), (257, -3.), (268, 10.), (288, -20.), (303, 23.),
        (324, -27.), (342, -11.), (352, -7.), (363, 18.), (380, -12.), (398, 38.),
        (411, -25.), (426, -16.), (440, -3.),
        (457, 2.), (494, -3.), (535, 1.), (573, -5.), (601, -2.), (621, 27.),
        (640, 12.), (648, 3.), (682, -12.), (709, 21.), (734, -19.), (760, 8.),
        (782, -21.), (813, -46.), (848, -58.), (860, -52.)])
    if t >= B['catch']:
        for i, twist in enumerate((-1, 1, -1, 1, -1, 1)):
            hit = strike(t, i)
            yaw += twist*hit*10
            pitch += hit*(18 if i < 5 else 25)
            roll += twist*hit*(20 if i < 4 else 26)
    return unwrap(prev_yaw, yaw), pitch, roll


def wing(t):
    """Vanilla wing position, in cycles. Glide between strokes, flare to brake, lose power after the last blow."""
    return spline(t, [(0, 0.), (52, 1.7), (74, 2.18), (93, 2.43), (120, 3.63),
                      (164, 4.94), (184, 5.38), (201, 5.57), (228, 7.02), (246, 7.51),
                      (268, 7.92), (292, 8.82), (310, 9.12), (334, 10.13), (357, 10.5),
                      (376, 10.84), (390, 11.38), (399, 11.71), (406, 12.21),
                      (420, 13.77), (434, 14.77), (448, 15.77), (542, 22.55),
                      (588, 25.13), (614, 26.8), (636, 28.45), (648, 28.85),
                      (660, 30.05), (683, 32.02), (708, 33.85), (745, 36.62),
                      (770, 38.48), (790, 39.52), (816, 39.9), (860, 40.04)])


def hurt(t):
    """vanilla hurtTime: 10 when struck, falling a tick at a time (the red flash)."""
    return max([0]+[10-(t-h) for h in [B['wound'], *HITS] if 0 <= t-h < 10])


def death(t):
    """vanilla ticksSinceDeath: the rays and the dissolve, 0 to 200, run over the time it is held."""
    if t < B['death']: return 0.
    # Leave the silhouette visible through the last blow. The rays open as the wings go slack.
    return spline(t, [(B['death'], 0.), (745, 2.5), (782, 6.), (796, 33.), (816, 77.),
                      (843, 124.), (B['burst'], DEATH_MAX)])


DEATH_MAX = 150.                            # of vanilla's 200: its rays at full length would fill the sky


def expression(t):
    """Gape in radians and the collapse of each wing (0 = flying). Keep the teeth open
    through the whole jet, independent of the vanilla upstroke and downstroke."""
    jaw = spline(t, [(0, .09), (54, .03), (76, .27), (111, .06), (182, .04),
                     (188, .52), (207, .22), (226, .07), (245, .1), (258, .57),
                     (264, .53), (273, .12), (289, .13), (301, .49), (313, .55),
                     (343, .08), (386, .16), (398, .32), (414, .07), (436, .18),
                     (449, .59), (463, .52), (503, .56), (532, .51), (541, .43),
                     (550, .07), (561, .14), (572, .08), (598, .16), (616, .48),
                     (641, .11), (648, .19), (656, .56), (706, .21), (739, .42),
                     (774, .16), (783, .58), (834, .11), (860, .16)])
    near = spline(t, [(0, 0.), (55, 0.), (76, .55), (92, 0.), (184, 0.),
                       (197, .18), (206, 0.), (256, .13), (270, 0.), (648, 0.), (658, .33), (683, .04), (734, 0.),
                       (752, .34), (773, .12), (789, .85), (819, 1.), (860, 1.)])
    far = spline(t, [(0, 0.), (59, 0.), (75, .83), (95, 0.), (184, 0.),
                      (190, .92), (213, .47), (233, .2), (255, .36), (283, .19),
                      (303, .92), (316, .74), (328, .17), (343, .33), (352, .37), (361, .97),
                      (380, .38), (398, .82), (413, .25), (440, .09), (502, .06), (540, 0.),
                      (667, 0.), (677, .37), (709, .05), (729, .28),
                      (747, 0.), (776, .35), (786, .12), (814, .76), (842, 1.), (860, 1.)])
    return jaw, near, far


# ---------------------------------------------------------------- the pool and the condensing (any scene, by its own beats)
def condensing(t, b):
    """Move the cleft over the player's double before the pour. Let the outside of the sky
    recede first, leaving a smaller, fast-turning knot for the last pull into the wand."""
    drain = EASE['io'](clamp((t-b['form'])/(b['drain_end']-b['form'])))
    r = POOL_R*(1-drain)**2.35
    cz = key(t, [(b['sag']-42, BLOOM[2]), (b['touch'], FORM[2], 'slow')])
    drape = EASE['in3'](clamp((t-b['sag'])/(b['touch']-b['sag'])))
    flow = 0. if t < b['touch'] else float(key(t, [(b['touch'], 1.), (b['strand'], 1.), (b['formed'], 0., 'lin')]))
    top = EASE['io'](clamp((t-b['strand'])/(b['formed']-b['strand'])))
    s = b['form']
    formed = float(key(t, [(s, 0.), (s+80, .3, 'io'), (s+150, .55, 'io'), (s+220, .75, 'io'), (s+270, .95, 'io'), (b['formed'], 1., 'lin')]))
    raise_ = EASE['io'](clamp((t-b['raise'])/(b['raised']-b['raise'])))
    return r, cz, drape, flow, top, formed, raise_


# ---------------------------------------------------------------- the camera
def look_at(eye, target):
    d = sub(target, eye)
    return math.degrees(math.atan2(-d[0], d[2])), -math.degrees(math.atan2(d[1], math.hypot(d[0], d[2])))


def pursuit(t):
    """Ride just ahead of the outside wing, looking down across the head and the pale floor."""
    dragon = dragon_pos(t)
    angle = math.radians(yaw_of(sub(dragon_pos(t+7), dragon_pos(t-7))))
    forward = (math.sin(angle), 0, -math.cos(angle))
    out = (-forward[2], 0., forward[0])
    lead, side, up = spline(t, [(290, (18, 8, 7)), (316, (13.5, 7.8, 7.2)), (361, (7, 16, 5.5))])
    up += .65*(dragon_pos(t-6)[1] - dragon[1])
    eye = add(add(dragon, mul(forward, lead)), add(mul(out, side), (0, up, 0)))
    # Keep the drooping jaw and the wounded wing in the same shot. Follow the
    # ink toward the shoulder as the wing strains on the last upstroke.
    reach, offset, lift = spline(t, [(290, (3., .2, 1.35)), (306, (4.1, 1.2, .65)),
                                   (320, (4.5, 1.45, 2.36)), (335, (4.2, .8, 3.97)),
                                   (344, (3.6, .45, 3.46)), (361, (1.8, .1, 1.69))])
    look = add(add(dragon, mul(forward, reach)), add(mul(out, offset), (0, lift, 0)))
    return eye, look


def full_shots():
    # Cut on the wing, the breath, and the return stroke. Angles are vertical FOV and roll.
    # Keep the creature on the right of the cleft when the sky fires back.
    return [
        # Read the first crossing against pale stone, then let the cleft fill the frame.
        (0, 'the island',
         [(0, (-18, 26, 57)), (32, (-11, 23.5, 54)), (74, (-3, 21.8, 43)), (130, (4, 15, 37))],
         [(0, (-10, 10, 21)), (25, (0, 12, 29)), (42, (11, 14, 21)), (60, (18, 17, 9)), (77, (17, 13, 1)),
          (95, (10, 8, 0)), (109, (3, 10, 1)), (130, (-5, 17, 2))],
         [(0, 54), (46, 57), (73, 53), (95, 54), (130, 60)], [(0, 0), (68, 0), (88, 1.15), (108, 0)]),
        # The floor and a player's shoulder give scale to the approaching silhouette.
        (130, 'the arrival',
         [(130, (-1.72, 1.32, 46.7)), (190, (-1.36, 1.08, 45.3)), (240, (-.77, .87, 44.5))],
         [(130, (-3, 5.3, 16)), (162, (-8, 7.8, 17)), (181, (-9., 8.9, 21)),
          (193, (-7.9, 6.85, 21)), (210, (1., 8.4, 24)), (240, (15.5, 19, 16))],
         [(130, 61), (181, 63), (191, 68), (223, 73), (240, 74)],
         [(130, 0), (183, 0), (189, -1.8), (198, .46), (221, -2.1), (240, -1.)]),
        (240, 'under the pool',
         [(240, (6, 2, 24)), (292, (2, 1.25, 16))],
         [(240, (13, 21, 6)), (260, (12, 20, 3)), (275, (8, 22, 1)), (292, (4, 18, -3))],
         [(240, 77), (274, 69), (292, 71)], [(240, -1.), (273, .5), (280, 1.8), (292, 1.2)]),
        (292, 'the outside wing', lambda t: pursuit(t)[0], lambda t: pursuit(t)[1],
         [(292, 51), (321, 51.5), (340, 49), (360, 52)], [(292, 1.2), (318, 3.1), (360, .4)]),
        (360, 'it turns',
         [(360, (-9, 5.9, 37)), (391, (-1.5, 3.6, 40)), (416, (5, 5.4, 38))],
         [(360, (-17, 12, 6)), (380, (-13, 8.6, 15)), (398, (-10, 4.4, 24)),
          (404, (-8, 5.2, 25)), (416, (-3, 11.7, 23))],
         [(360, 46), (399, 53.5), (416, 56)], [(360, 0), (397, -2.1), (402, -.2), (416, -.7)]),
        # Catch the raised neck in profile. Follow the first breath up, then cut to its destination.
        (416, 'the intake',
         [(416, (13, 13.4, 9)), (443, (9.5, 20.9, 10)), (457, (8.2, 22.2, 11))],
         [(416, (-.8, 12.8, 21)), (433, (.74, 16.9, 17.1)), (446, (.21, 20.72, 15.8)), (457, (0, 20.6, 15.4))],
         [(416, 46), (445, 39), (457, 42)]),
        (457, 'the breath',
         [(457, (28, 12, 35)), (494, (26, 10.2, 33)), (548, (21, 6.75, 34))],
         [(457, (0, 24, 13.5)), (490, (0, 24, 14)), (548, (0, 24.6, 12))],
         [(457, 58), (510, 58.5), (548, 61)], [(457, -.6), (486, 0.), (548, .85)]),
        # The little pink light is now inside a mouth. Give the jaw a moment entirely to itself.
        (548, 'the bloom',
         [(548, (13.5, 2.5, 13.5)), (583, (12, 3.5, 12)), (608, (11, 4, 11))],
         [(548, (0, 30.6, 6)), (608, (0, 30.6, 6))], [(548, 64), (583, 65), (608, 67)]),
        (608, 'the breath comes back',
         [(608, (-7, 4.2, 45)), (645, (-3.5, 3, 44)), (684, (.5, 4.3, 43)), (728, (4, 6, 41))],
         [(608, (1.2, 22.6, 13)), (630, (6, 22., 12)), (654, (12, 22., 10)),
          (684, (13, 22.7, 8)), (728, (13, 24, 7))],
         [(608, 58), (632, 57), (648, 60), (668, 57), (728, 55)],
         [(608, 0), (632, -.8), (651, 1.85), (675, .2), (728, 0)]),
        (728, 'caught',
         [(728, (34, 11, 26.5)), (791, (32, 13, 26)), (846, (28, 9, 26))],
         [(728, (22.6, 17.5, 6.4)), (763, (21.3, 18.4, 6)), (798, (20, 20.1, 6)), (846, (18, 22, 6))],
         [(728, 41), (765, 38), (782, 42), (846, 55)], [(728, 0), (784, -2.), (846, 0.)]),
        (846, 'it is gone',
         [(846, (1.9, 1.24, 40)), (866, (1.8, 1.18, 40.5)), (940, (1.1, 1.39, 38.8))],
         [(846, (15, 24.5, 6)), (864, (14, 24.5, 6)), (903, (5.8, 28, 6)), (940, (0, 29.5, 6))],
         [(846, 57), (860, 57), (867, 61), (940, 51)]),
        (940, 'quiet',
         [(940, (2.14, .93, 45.4)), (986, (1.86, 1.14, 45.6)), (1030, (1.36, 1.25, 45.85))],
         [(940, (0, 20., 8)), (986, (0, 16., 9)), (1030, (0, 22., 13))],
         [(940, 70), (1030, 67)]),
    ]+condensing_shots(B)


def condensing_shots(b):
    s, touch, form, raise_, title = (b[k] for k in ('sag', 'touch', 'form', 'raise', 'title'))
    return [
        # A still point after the burst. Drift back past the watcher as the cleft moves overhead.
        (s, 'the edge comes down',
         [(s, (10, 2.1, 50)), (s+55, (8, 1.45, 48)), (touch, (6, 1.3, 46))],
         [(s, (0, 27, 12)), (s+40, (0, 24, 19)), (s+63, (0, 15, 23)), (touch, (0, 3, 24))],
         [(s, 62), (s+39, 65), (touch, 53)]),
        # Down at the surface just before impact. Rise with the first rows of skin.
        (touch-4, 'boots',
         [(touch-4, (2.3, .54, 27.8)), (form+32, (1.5, .45, 27.3)), (form+95, (-.38, .65, 26.69))],
         [(touch-4, (0, .45, 24)), (form+30, (0, .35, 24)), (form+95, (0, .62, 24))],
         [(touch-4, 44), (form+32, 42), (form+95, 38)]),
        # All three folds strike in frame. Close the distance with the last one.
        (form+95, 'the sky drains',
         [(form+95, (-5, 5.2, 66)), (form+130, (-4.7, 4.55, 64.6)),
          (form+160, (-4.5, 3.1, 59)), (form+200, (-2.4, 1.2, 47.3))],
         [(form+95, (0, 16, 22)), (form+127, (0, 15, 22)), (form+159, (0, 11.3, 23)),
          (form+177, (0, 7, 24)), (form+200, (0, 5.1, 24))],
         [(form+95, 72), (form+127, 71.5), (form+161, 61), (form+200, 44)]),
        (form+200, 'the double',
         [(form+200, (-3.1, 1.23, 29.4)), (form+263, (-2.65, .92, 28.72))],
         [(form+200, (0, 1.27, 24)), (form+263, (0, 1.27, 24))],
         [(form+200, 41), (form+263, 43)]),
        # This insert is mirrored for a copy that carries the wand in its left hand.
        (b['grip'], 'the last strand',
         [(form+263, (-1.84, 1.31, 26.42)), (raise_, (-1.33, 1.02, 26.2))],
         [(form+263, (-.31, 1.14, 24.28)), (raise_-15, (-.394, 1.065, 24.33)), (raise_, (-.41, 1., 24.43))],
         [(form+263, 39), (raise_, 34)]),
        # Face fills the frame for the breath. Land almost dead still before the name.
        (raise_, 'its face',
         [(raise_, (-.48, 1.38, 26.29)), (raise_+32, (-.18, 1.57, 26.05)),
          (raise_+47, (-.063, 1.62, 25.96)), (title, (-.054, 1.62, 25.95))],
         [(raise_, (0, 1.494, 24.12)), (raise_+38, (0, 1.654, 24.14)), (title, (0, 1.66, 24.14))],
         [(raise_, 35), (raise_+49, 33.5), (title, 33.5)]),
        # Leave the empty sky beside it for the title. The hand and the feet stay visible.
        (title, 'the empty sky',
         [(title, (-1.58, .55, 28.39)), (title+65, (-.8, .56, 28.5)), (b['return'], (-.48, .59, 28.67))],
         [(title, (1.4, 1.44, 24)), (title+71, (1.35, 1.42, 24)), (b['return'], (1.25, 1.39, 24))],
         [(title, 48), (b['return'], 47)]),
    ]


def short_shots():
    return [
        (0, 'waiting', [(0, (-2, .8, 46.2)), (74, (-1.14, 1.02, 45)), (150, (.95, 1.66, 42.8))],
         [(0, (0, 4., 19)), (52, (0, 13, 13)), (121, (0, 29., 7)), (150, (0, 30., 9))],
         [(0, 65), (78, 70), (150, 58)]),
    ]+condensing_shots(short_beats())


def short_range(shots, beats):
    """Two to four chunks. Put the flight against the roof instead of the missing
    floor. Stand inside the fog line as the three folds touch the new body."""
    def wing(t):
        eye, look = pursuit(t)
        # Draw level with its eyes as the wing comes past.
        y = dragon_pos(t)[1] + spline(t, [(292, -5.8), (310, -2.4), (336, -2.25), (360, -4.5)])
        return (eye[0], y, eye[2]), add(look, (0, -1.1, 0))

    close = []
    f = beats['form']
    for shot in shots:
        start, name = shot[:2]
        if name == 'the island':
            # Keep the dragon and the contact patch on the stone inside two chunks of fog.
            shot = (start, name,
                    [(0, (-20, 3.8, 51)), (26, (-6, 3.3, 53)), (45, (4, 3.6, 39)),
                     (62, (11, 3.1, 24)), (79, (10.2, 2.75, 13.9)), (103, (4.6, 2.1, 10.3)), (130, (-5, 3.4, 8))],
                    [(0, (-8, 15.7, 24)), (20, (-4.8, 13.6, 33)), (44, (19.4, 14.6, 23)),
                     (61, (27.8, 17.8, 6)), (76, (23.2, 12.3, -4.5)), (94, (12, 5.2, -6)),
                     (104, (6.1, 5.75, -6)), (118, (-4, 12.9, -9)), (130, (-14, 18, -10))],
                    [(0, 61), (45, 65), (76, 65), (97, 74), (130, 62)])
        elif name == 'the outside wing':
            shot = (start, name, lambda t: wing(t)[0], lambda t: wing(t)[1], shot[4], shot[5])
        elif name == 'the sky drains':
            shot = (start, name,
                    [(f+95, (-6.4, 3.9, 51.6)), (f+130, (-5.4, 3.5, 51.1)),
                     (f+160, (-4.3, 2.2, 50)), (f+200, (-2.4, 1.2, 47.3))],
                    [(f+95, (0, 13, 22)), (f+127, (0, 12.7, 22)), (f+159, (0, 9.4, 23)),
                     (f+177, (0, 6.5, 24)), (f+200, (0, 5.1, 24))],
                    [(f+95, 83), (f+127, 80), (f+161, 64), (f+200, 44)])
        close.append(shot)
    return close


def camera(t, shots):
    shot = next(s for s in reversed(shots) if s[0] <= t)
    eye, target = (rail(t) if callable(rail) else spline(t, rail) for rail in shot[2:4])
    yaw, pitch = look_at(eye, target)
    roll = spline(t, shot[5]) if len(shot) > 5 else 0.
    return eye, yaw, pitch, spline(t, shot[4]), roll


def light(t, b):
    """Use the End's own light colour. One slow swell in the canopy as the fire changes
    hands, then a final lift in the dying light. Leave the face in quiet, steady fill."""
    if b is B and t < b['quiet']:
        return spline(t, [(0, .03), (62, .07), (81, .155), (95, .31), (119, .07),
                          (167, .12), (186, .28), (202, .12), (240, .09), (259, .22),
                          (270, .14), (275, .47), (292, .13), (339, .07), (357, .22), (374, .06), (398, .17),
                          (440, .08), (458, .36), (505, .32), (562, .19), (612, .055),
                          (631, .045), (651, .36), (724, .19), (778, .26), (812, .33),
                          (850, .58), (861, .72), (887, .23), (940, .045)])
    return spline(t-b['touch'], [(-230, .035), (-170, .045), (-90, .08), (-8, .12),
                                 (5, .35), (63, .185), (113, .13), (174, .25), (217, .12),
                                 (281, .10), (310, .33), (333, .17), (370, .2), (401, .23),
                                 (476, .17), (540, .06)])


def watcher(t, b):
    """The silhouette in the foreground. Only its rendered head and shoulders turn.
    Look up after the wing passes and follow the last strand back to the floor."""
    if b is B and t < b['quiet']:
        def follow(at):
            return look_at((0, EYE, ARRIVAL[2]), add(dragon_pos(at), (0, 1.5, 0)))
        yaw, pitch = follow(min(t - 2, b['burst']))
        body = .44 * unwrap(0, follow(min(t - 8, b['burst']))[0] - 180)
        return body, unwrap(0, yaw - 180) - body, pitch
    s = b['sag']
    return spline(t-s, [
        (-150, (-9, 2, -2)), (-116, (-7, 6, -8)), (-90, (8, -5, -35)),
        (-65, (6, -8, -39)), (-40, (-1, 0, -35)), (1, (-5, 7, -44)),
        (50, (-4, 5, -47)), (83, (-2, 1, 2)), (115, (-3, 1, 4)),
        (178, (-6, 5, -24)), (219, (-8, 6, -32)), (245, (-5, 4, -21)),
        (283, (-4, 3, 1)), (412, (-1, 1, 0)), (530, (0, 0, 0))])


# ---------------------------------------------------------------- baking
def r3(v): return round(float(v), 3)
def r2(v): return round(float(v), 2)
def v3(p): return [r3(x) for x in p]


def bake_full():
    shots = full_shots()
    n = B['length']
    ticks = {k: [] for k in ('eye', 'yaw', 'pitch', 'fov', 'roll', 'light', 'watcher', 'black', 'title', 'dragon', 'd_yaw', 'd_pitch', 'd_roll', 'wing', 'hurt',
                             'death', 'shown', 'd_jaw', 'd_left', 'd_right', 'breath', 'bloom', 'back', 'target', 'remains',
                             'pool_r', 'pool_cz', 'drape', 'flow', 'top', 'formed', 'raise')}
    d_yaw = 0.
    last_yaw = None
    for t in range(n+1):
        eye, yaw, pitch, fov, roll = camera(t, shots)
        if last_yaw is not None: yaw = unwrap(last_yaw, yaw)
        last_yaw = yaw
        ticks['eye'].append(v3(eye)); ticks['yaw'].append(r2(yaw)); ticks['pitch'].append(r2(pitch)); ticks['fov'].append(r2(fov))
        ticks['roll'].append(r2(roll))
        ticks['light'].append(r3(light(t, B)))
        ticks['watcher'].append(v3(watcher(t, B)))
        # The End is still building its first visible sections when the camera arrives.
        # Open the seam over the first crossing, after the chunks under the dragon.
        ticks['black'].append(r3(key(t, [(16, 1.), (37, 0.)])))
        ticks['title'].append(r3(title(t, B)))
        shown = t <= B['burst']+1
        at = dragon_pos(min(t, B['burst']))
        d_yaw, dp, dr = dragon_turn(min(t, B['burst']), d_yaw)
        ticks['dragon'].append(v3(at)); ticks['d_yaw'].append(r2(d_yaw)); ticks['d_pitch'].append(r2(dp)); ticks['d_roll'].append(r2(dr))
        ticks['wing'].append(r3(wing(t))); ticks['hurt'].append(hurt(t)); ticks['death'].append(r2(death(t))); ticks['shown'].append(1 if shown else 0)
        for channel, value in zip(('d_jaw', 'd_left', 'd_right'), expression(t)):
            ticks[channel].append(r3(value))
        ticks['breath'].append(r3(key(t, [(B['breath'], 0.), (B['breath']+12, 1., 'out'), (B['breath_end']-14, 1.), (B['breath_end'], 0., 'lin')])))
        ticks['bloom'].append(r3(key(t, [(B['bloom'], 0.), (B['bloom_full'], 1., 'out'), (B['back'], 1.), (B['back']+10, 1.25, 'out'), (B['burst'], 1.15),
                                         (B['burst']+30, 1.4, 'out'), (B['quiet']+40, 0., 'io')])))
        ticks['back'].append(r3(key(t, [(B['back'], 0.), (B['catch'], 1., 'in'), (B['burst'], 1.), (B['burst']+26, 0., 'in')])))
        chest = dragon_pos(min(max(t, B['catch']), B['burst']))
        ticks['target'].append(v3(add(chest, (0, 1.2, 0))))
        ticks['remains'].append(r3(clamp((t-B['burst'])/80) if t >= B['burst'] else 0.))
        r, cz, drape, flow, top, formed, raise_ = condensing(t, B)
        ticks['pool_r'].append(r3(r)); ticks['pool_cz'].append(r3(cz)); ticks['drape'].append(r3(drape)); ticks['flow'].append(r3(flow))
        ticks['top'].append(r3(top)); ticks['formed'].append(r3(formed)); ticks['raise'].append(r3(raise_))
    return scene(B, shots, ticks, HITS)


def bake_short():
    b = short_beats()
    shots = short_shots()
    n = b['length']
    ticks = {k: [] for k in ('eye', 'yaw', 'pitch', 'fov', 'roll', 'light', 'watcher', 'black', 'title', 'pool_r', 'pool_cz', 'drape', 'flow', 'top', 'formed', 'raise')}
    last_yaw = None
    for t in range(n+1):
        eye, yaw, pitch, fov, roll = camera(t, shots)
        if last_yaw is not None: yaw = unwrap(last_yaw, yaw)
        last_yaw = yaw
        ticks['eye'].append(v3(eye)); ticks['yaw'].append(r2(yaw)); ticks['pitch'].append(r2(pitch)); ticks['fov'].append(r2(fov))
        ticks['roll'].append(r2(roll))
        ticks['light'].append(r3(light(t, b)))
        ticks['watcher'].append(v3(watcher(t, b)))
        ticks['black'].append(r3(key(t, [(16, 1.), (37, 0.)])))
        ticks['title'].append(r3(title(t, b)))
        r, cz, drape, flow, top, formed, raise_ = condensing(t, b)
        ticks['pool_r'].append(r3(r)); ticks['pool_cz'].append(r3(cz)); ticks['drape'].append(r3(drape)); ticks['flow'].append(r3(flow))
        ticks['top'].append(r3(top)); ticks['formed'].append(r3(formed)); ticks['raise'].append(r3(raise_))
    return scene(b, shots, ticks, [])


def title(t, b):
    return clamp((t-b['title'])/14)*(1-clamp((t-(b['title_end']-14))/14))


def scene(beats, shots, ticks, hits):
    # Both lenses cut on the same frames, with the same roll, light and acting.
    # Unwrap each yaw against its own previous frame, including at the seam.
    close = short_range(shots, beats)
    ticks.update(near_eye=[], near_yaw=[], near_pitch=[], near_fov=[])
    last = None
    for t in range(beats['length']+1):
        eye, yaw, pitch, fov, _ = camera(t, close)
        last = yaw if last is None else unwrap(last, yaw)
        ticks['near_eye'].append(v3(eye)); ticks['near_yaw'].append(r2(last))
        ticks['near_pitch'].append(r2(pitch)); ticks['near_fov'].append(r2(fov))
    cuts = sorted({s[0] for s in shots if s[0] > 0})
    return {'beats': beats, 'cuts': cuts, 'shots': {s[1]: s[0] for s in shots}, 'hits': hits, 'ticks': ticks}


def bake():
    return {
        'frame': 'relative to the End arena centre: +X east, +Z south, y up from the floor top; world = (0.5 + x, 64 + y, 0.5 + z)',
        'form': list(FORM), 'arrival': list(ARRIVAL), 'bloom': list(BLOOM),
        'pool': {'radius': POOL_R},
        'full': bake_full(), 'short': bake_short(),
    }


def packed(track):
    def scene_rows(s):
        head = ',\n'.join('    %s: %s' % (json.dumps(k), json.dumps(v, separators=(',', ':'))) for k, v in s.items() if k != 'ticks')
        ticks = ',\n'.join('      %s: %s' % (json.dumps(k), json.dumps(v, separators=(',', ':'))) for k, v in s['ticks'].items())
        return '{\n'+head+',\n    "ticks": {\n'+ticks+'\n    }\n  }'
    rows = []
    for k, v in track.items():
        rows.append('  %s: %s' % (json.dumps(k), scene_rows(v) if k in ('full', 'short') else json.dumps(v, separators=(',', ':'))))
    return ('{\n'+',\n'.join(rows)+'\n}\n').encode()


def main():
    ap = argparse.ArgumentParser(description=__doc__)
    ap.add_argument('--install', action='store_true'); ap.add_argument('--check', action='store_true')
    args = ap.parse_args()
    track = bake(); data = packed(track)
    targets = [TRACK]+([RUNTIME] if args.install or args.check else [])
    if args.check:
        stale = [str(p.relative_to(ROOT)) for p in targets if not p.exists() or p.read_bytes() != data]
        if stale: raise SystemExit('Stale or missing: '+', '.join(stale))
    else:
        for p in targets: p.parent.mkdir(parents=True, exist_ok=True); p.write_bytes(data)
    full, short = track['full'], track['short']
    print(('CHECK OK' if args.check else 'INSTALLED' if args.install else 'BUILT')
          + f": full {full['beats']['length']} ticks ({full['beats']['length']/RATE:.1f} s, {len(full['cuts'])+1} shots),"
          + f" short {short['beats']['length']} ticks ({short['beats']['length']/RATE:.1f} s, {len(short['cuts'])+1} shots)")


if __name__ == '__main__':
    main()
