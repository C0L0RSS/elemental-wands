"""Acoustic sources shared by combat, spells and scenes. All frequencies in Hz.

Each instrument takes a seeded generator, length in seconds and pitch (usually a
speed ratio, or a fundamental in Hz for pitched instruments). Keep these dry.
The score determines perspective, level and the room around each contact.
"""
from __future__ import annotations

import numpy as np

from guardian_intro import foley
from pyre_king_intro import chain_run, drift, knock, resonate, ring, shaped, slam
from synth import SR, band, clock, curve, decay, noise, place, samples, sweep, thump, unit, vary


def window(d, attack=.01, release=.06):
    t = clock(d)
    return np.sin(np.pi / 2 * np.clip(np.minimum(t / attack, (d - t) / release), 0, 1)) ** 2


def take(rng, d, p, source, scatter=0):
    """Resample one of the project's recorded takes. Vary grains, keep hard onsets."""
    x = foley(source)
    speed = vary(rng, p, .095)
    start = rng.uniform(0, scatter) * len(x)
    y = np.interp(start + np.arange(samples(d)) * speed, np.arange(len(x)), x, right=0)
    return y * window(d, .0006, min(.09, d * .23))


def rock(r, d, p):
    return take(r, d, p, 'stone-face') + .58 * slam(r, d, 17 * p, p)


def chip(r, d, p):
    return take(r, d, p, 'stone-edge') + .22 * knock_at(r, d, p)


def knock_at(r, d, p):
    return place(d, (0, 1, knock(r, vary(r, 390 * p), .03 / p)))


def grit(r, d, p):
    return take(r, d, p, 'loose-stones', .35)


def slide(r, d, p):
    return take(r, d, p, 'stone-drag', .24)


def debris(r, d, p):
    return take(r, d, p, 'rockfall', .3)


def tear(r, d, p):
    return take(r, d, p, 'cloth-rip', .17)


def rustle(r, d, p):
    # Scatter overlapping snips of fabric, with each tip moving at its own speed.
    out = np.zeros(samples(d))
    for at in r.uniform(0, d * .77, int(14 + d * 21)):
        n = min(len(out) - samples(at), samples(r.uniform(.028, .13)))
        piece = take(r, n / SR, vary(r, p, .32), 'cloth-rip', .75)
        out[samples(at):samples(at) + n] += r.uniform(.3, 1) * piece * np.hanning(n)
    return band(out, 480, 7800) * decay(d, d * .09, 3 / d)


def bone(r, d, p):
    # Irregular, hollow pairs of short knocks with loose shards behind them.
    out = np.zeros(samples(d))
    for at in [0, r.uniform(.018, .047), *r.uniform(.04, max(.05, d * .72), int(d * 14))]:
        if at >= d:
            continue
        f = vary(r, 465 * p, .28)
        x = ring(.15, [(f, 1, .018), (f * 2.78, .8, .009), (f * 4.1, .38, .006)])
        x += .72 * knock(r, f, .013)[:len(x)]
        out += place(d, (at, np.exp(-3 * at / d), x))
    return out + .24 * unit(grit(r, d, p * 1.24))


def wood(r, d, p):
    f = vary(r, 288 * p, .12)
    modes = [(f, 1, .049), (f * 2.63, .72, .024), (f * 5.23, .37, .021)]
    return ring(d, modes) + .8 * knock_at(r, d, p) + .48 * unit(tear(r, d, p)) * decay(d, .001, 22)


def weight(r, d, p):
    """Mass with a softer, slightly late pressure wave underneath."""
    p = vary(r, p, .05)
    low = thump(d, 123 * p, 42 * p, 18, 4.6 / d)
    body = slam(r, d, 10 / d, p)
    return .7 * np.tanh(1.9 * low) + body + .35 * place(d, (.028, 1, slam(r, d, 7 / d, p * .68)))


def heart(r, d, p):
    return place(d, (0, 1, weight(r, .31, p)), (.155, .57, weight(r, .26, 1.23 * p)))


def iron(r, d, p):
    f = vary(r, p, .016)
    modes = [(f * ratio, gain, d * length) for ratio, gain, length in (
        (1, 1, .29), (1.008, .41, .32), (1.435, .52, .21), (2.37, .64, .19),
        (3.61, .38, .14), (4.84, .27, .11), (6.22, .19, .09), (8.57, .17, .06))]
    return ring(d, modes) + .51 * unit(chip(r, d, 1.6)) * decay(d, .001, 27)


def chain(r, d, p):
    return chain_run(r, d, [(0, 37), (d, 9)], p * 1140, [(0, 1), (d * .56, .58), (d, 0)])


def bell(r, d, p):
    # A struck bell's hum, prime, minor third, fifth and nominal, split by casting asymmetry.
    modes = []
    for ratio, gain, length in ((.5, .68, .43), (1, 1, .32), (1.197, .43, .23), (1.505, .25, .24),
                                (2.01, .67, .26), (2.69, .19, .16), (3.01, .24, .13), (4.12, .18, .1)):
        for offset in (-.38, .38):
            modes.append((ratio * p + offset * ratio, gain, length * d))
    return ring(d, modes, attack=.004) + .65 * slam(r, d, 24, p / 200)


def chime(r, d, p):
    return ring(d, [(p, 1, d * .24), (p + 1.8, .65, d * .19), (p * 2.01, .46, d * .16),
                    (p * 3.98, .28, d * .11), (p * 5.17, .13, d * .06)], attack=.006)


def choir(r, d, p):
    t = clock(d)
    out = np.zeros_like(t)
    for ratio, gain in ((1, .9), (1.5, .63), (2, .56), (2.3784, .32), (3, .35), (4, .2)):
        pitch = ratio * p * (1 + .004 * drift(r, d, 3))
        pair = sum(sweep(pitch + detune, r.uniform(0, 6)) for detune in (-.48, .48))
        out += gain * pair * (1 + .26 * drift(r, d, 2))
    return np.tanh(out * .33) * window(d, .32 * d, .51 * d)


def air(r, d, p):
    # A wind bore with a broad moving throat. No exposed oscillator.
    x = shaped(r, d, [(195 * p, 68 * p, 1), (420 * p, 132 * p, .58), (1220 * p, 510 * p, .28)])
    return x * (1 + .35 * drift(r, d, 9)) * window(d, .14 * d, .56 * d)


def rush(r, d, p):
    t = clock(d) / d
    center = vary(r, .24, .22)
    broad = np.exp(-((t - center) / np.where(t < center, .145, .28)) ** 2)
    body = shaped(r, d, [(158 * p, 65 * p, 1), (376 * p, 122 * p, .56)])
    lip = shaped(r, d, [(798 * p, 263 * p, .67), (1850 * p, 850 * p, .33)])
    return (body * broad + .5 * lip * broad ** 2) * window(d, .06 * d, .22 * d)


def lift(r, d, p):
    return rush(r, d, p)[::-1]


def wing(r, d, p):
    # A series of wakes from the primary feathers after the downstroke.
    layers = [(0, 1, rush(r, d, .65 * p)), (d * .14, .45, weight(r, .62 * d, p))]
    for i in range(6):
        layers.append((d * (.19 + .058 * i), .35 - .043 * i, rush(r, d * .32, (1.1 + i * .17) * p)))
    return place(d, *layers) + .26 * unit(rustle(r, d, p * .58))


def sparks(r, d, p):
    # Flecks of different sizes rather than full-band clicks.
    out = np.zeros(samples(d))
    for at in r.uniform(0, d * .76, int(10 + d * 52)):
        n = samples(.026)
        x = r.standard_normal(n) * decay(.026, .0006, r.uniform(130, 600))
        i = samples(at)
        out[i:i + n] += r.uniform(.2, 1) ** 2 * np.exp(-3 * at / d) * x[:len(out) - i]
    return band(out, 520 * p, 5530 * p)


def flame(r, d, p):
    roar = shaped(r, d, [(104 * p, 49 * p, 1), (259 * p, 108 * p, .7), (711 * p, 360 * p, .43)])
    fringe = shaped(r, d, [(1680 * p, 605 * p, 1), (3150 * p, 850 * p, .22)])
    tongues = (1 + .76 * drift(r, d, 15)) * (1 + .38 * drift(r, d, 33))
    return (roar + .28 * fringe * tongues) * tongues * window(d, .033 * d, .53 * d)


def steam(r, d, p):
    hiss = shaped(r, d, [(1610 * p, 630 * p, 1), (4400 * p, 1520 * p, .49)])
    return hiss * decay(d, .021, 4.3 / d) * (1 + .34 * drift(r, d, 29))


def bolt(r, d, p):
    """Branching discharge. Each return stroke has its own frequency and width."""
    out = np.zeros(samples(d))
    for at in [0, .018, .054, *r.uniform(0, .65 * d, int(26 * d))]:
        if at >= d:
            continue
        n = samples(.063)
        s = r.standard_normal(n) * decay(.063, .00042, r.uniform(70, 350))
        s += thump(.063, r.uniform(1150, 3750) * p, 277 * p, 128, 120, .0004)
        i = samples(at)
        out[i:i + n] += s[:len(out) - i] * np.exp(-3.7 * at / d)
    return band(out, 205, 6250 * p)


def thunder(r, d, p):
    t = clock(d)
    x = shaped(r, d, [(66 * p, 28 * p, 1), (153 * p, 61 * p, .79), (334 * p, 117 * p, .37)])
    ridges = sum(r.uniform(.4, 1) * np.exp(-((t - at) / r.uniform(.06, .23)) ** 2)
                 for at in r.uniform(0, .8 * d, 9))
    return x * (.5 + ridges) * decay(d, .014, 2.25 / d) * window(d, .01, .34 * d)


def ink(r, d, p):
    # Viscous drops. Small bubbles accelerate as they reach the surface.
    out = np.zeros(samples(d))
    for at in [0, *r.uniform(0, .73 * d, int(8 + d * 24))]:
        f = r.uniform(175, 1050) * p
        t = clock(.108)
        bubble = sweep(f * (1 + r.uniform(.19, .91) * (1 - np.exp(-51 * t))))
        x = bubble * decay(.108, .002, 46 + f / 25) * (250 / f) ** .57
        i = samples(at)
        out[i:i + len(x)] += x[:len(out) - i] * np.exp(-2 * at / d)
    return out + .55 * unit(band(tear(r, d, .52 * p), 150, 1350))


def current(r, d, p):
    """An unstable resonant field, darkening at the end."""
    t = clock(d) / d
    f = p * (1 + .025 * drift(r, d, 6))
    body = sum(sweep(f * k, r.uniform(0, 6)) / k ** .7 for k in (1, 1.502, 2, 3.01, 4.016, 6.05))
    dust = shaped(r, d, [(p * 2, 26, 1), (p * 4, 55, .62), (p * 8, 94, .3)])
    return (body + .72 * dust) * (1 + .32 * np.sin(2 * np.pi * t * (3 + t))) * window(d, d * .14, d * .38)


def rift(r, d, p):
    t = clock(d) / d
    contour = p * (1.56 - 1.22 * np.tanh(5 * (t - .27)))
    field = sum(sweep(contour * k + drift(r, d, 11) * 9) / k ** .61 for k in (1, 2.01, 3, 4.1, 6))
    return (field + 1.6 * rush(r, d, 1.42)) * window(d, d * .1, d * .63)


def draw(r, d, p):
    return rift(r, d, p)[::-1]


def throat(r, d, p, notes, vowels, rasp):
    """Uneven glottal pulses, subharmonics, aspirated consonants and moving formants.

    The rattle follows the throat's pitch. A fabric recording modulates its
    breath so quieter syllables still contain friction and movement.
    """
    t = clock(d)
    f = vary(r, p) * np.interp(t / d, *zip(*notes))
    f *= 1 + .051 * drift(r, d, 13) + .036 * drift(r, d, 87)
    phase = np.cumsum(f) / SR
    cycle = phase % 1
    opening = np.sin(np.pi * np.minimum(1, cycle / .59)) ** 1.7
    stream = np.diff(opening, prepend=0) * SR / f
    stream *= 1 + .44 * np.sin(np.pi * phase) + .28 * drift(r, d, 49)
    cloth = unit(band(tear(r, d, .54), 130, 4200))
    breath = noise(r, d, -2) * (1 + .66 * drift(r, d, 22)) + 4 * cloth
    excitation = stream * (1 + .37 * drift(r, d, 8)) + rasp * breath
    a, b = [resonate(excitation, [(f1, .18*f1, 1), (f2, .13*f2, .86),
                                 (f3, .14*f3, .42), (f3*1.51, .12*f3, .18)])
            for f1, f2, f3 in vowels]
    vowel = np.interp(t / d, [0, .12, .39, .62, .94], [0, .25, 1, .88, 0])
    chest = resonate(excitation, [(p * 1.8, .8 * p, 1)])
    x = .42 * chest + a * (1 - vowel) + b * vowel
    env = curve(d, [(0, 0), (.065*d, .8), (.21*d, 1), (.43*d, .76),
                    (.57*d, .89), (.82*d, .45), (d, 0)])
    return np.tanh(unit(x) * 2.3) * env * (1 + .27 * drift(r, d, 9))


def groan(r, d, p):
    return throat(r, d, p, [(0, .73), (.26, 1.11), (.65, .91), (1, .62)],
                  [(320, 810, 2020), (525, 1050, 2380)], 1.14)


def roar(r, d, p):
    return throat(r, d, p, [(0, .72), (.14, 1.36), (.52, 1), (.74, 1.11), (1, .57)],
                  [(255, 571, 1450), (564, 880, 1820)], 1.7)


def cry(r, d, p):
    return throat(r, d, p, [(0, .67), (.13, 1.46), (.37, 1.21), (.73, .84), (1, .54)],
                  [(440, 1010, 2130), (774, 1430, 2800)], .86)


def caw(r, d, p):
    """A double syrinx. The two whistles separate at the top of the call."""
    t = clock(d) / d
    arc = np.interp(t, [0, .09, .26, .69, .83, 1], [.62, 1.1, 1.42, .93, .89, .54])
    f = vary(r, p) * arc * (1 + .037 * drift(r, d, 39))
    v = sum(sweep(f * ratio) / ratio ** .65 for ratio in (1, 2, 3, 4, 5, 6))
    answer = f * (1.51 - .31 * t)
    v += .65 * sweep(answer) + .46 * sweep(answer * 2)
    v *= 1 + .27 * sweep(f * .22)
    wind = shaped(r, d, [(990, 385, 1), (2590, 610, .66)])
    v = np.tanh(.88 * v + .42 * wind) + .48 * unit(cry(r, d, p * .47))
    return v * window(d, .076*d, .42*d) * (1 + .28 * drift(r, d, 16))


def wail(r, d, p):
    # Several voices do not reach the pitch or leave it at the same time.
    x = sum(cry(r, d, p * ratio) * gain for ratio, gain in ((1, 1), (1.02, .6), (1.498, .47)))
    return band(x, 225, 3050) * window(d, .25*d, .46*d)


def whisper(r, d, p):
    x = noise(r, d, -1)
    a = resonate(x, [(630*p, 100, 1), (1190*p, 120, 1), (3100*p, 470, .66)])
    b = resonate(x, [(355*p, 70, 1), (1980*p, 200, .71), (3900*p, 640, .4)])
    murmur = .5 + .5 * drift(r, d, 5)
    return (a * murmur + b * (1 - murmur)) * murmur ** 2 * window(d, .2*d, .3*d)
