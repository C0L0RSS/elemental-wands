"""The Pyre King's intro: every sound in the cinematic, built from scratch.

The scene is a dark stone hall with a king chained to his throne. Physical things (chains,
armor, stone, the greatsword) are struck-metal partials, friction and shaped noise, all
heard through the same large stone room. The magic has one voice: a low chord a fifth
apart that first sounds when the shard in his chest pulses and returns when the blade
takes fire. His voice is a formant-filtered growl with fire in its breath.

The developer rejected an earlier sword landing as "grainy" (broadband noise, heavy
saturation) and then as "a bell" (long low ring with no bite). Keep noise band-limited
and smooth, keep saturation light on noisy layers, and give metal hits a fast bright
attack that stops. Heavy blows need a low-mid body and the hall's echo (`cavern`), or they
read as "a small thud". After the title the scene is busy on screen, so the sound is not:
a few big moments over the hall's drone. The developer heard every chain, grip and ring
there as noise that took the ending's menace away."""
from __future__ import annotations

import numpy as np

from synth import (SR, band, bang, clock, crackle, curve, decay, finish, flutter, noise, place, reverb,
                   samples, svf, sweep, thump, unit, vary)


# ---------------------------------------------------------------- building blocks

def drift(rng, seconds: float, speed: float) -> np.ndarray:
    """Smooth random motion in -1..1, changing about `speed` times a second."""
    w = band(noise(rng, seconds), hi=speed, order=3)
    return w / (np.max(np.abs(w)) + 1e-9)


def resonate(x: np.ndarray, bands) -> np.ndarray:
    """Zero-phase filter through gaussian resonances given as (centre, width, gain)."""
    f = np.fft.rfftfreq(len(x), 1 / SR)
    shape = sum(g * np.exp(-0.5 * ((f - c) / w) ** 2) for c, w, g in bands)
    return np.fft.irfft(np.fft.rfft(x) * shape, len(x))


def shaped(rng, seconds: float, bands) -> np.ndarray:
    """Unit-RMS noise whose spectrum is the given gaussian bands: smooth, never gritty."""
    x = resonate(rng.standard_normal(samples(seconds)), bands)
    return x / (np.sqrt(np.mean(x ** 2)) + 1e-12)


def ring(seconds: float, partials, start: float = 0.0, attack: float = 0.0006) -> np.ndarray:
    """Struck metal: decaying sines given as (frequency, level, decay seconds), from `start`."""
    now = clock(seconds) - start
    t = np.maximum(now, 0)
    x = sum(a * np.sin(2 * np.pi * f * t) * np.exp(-t / d) for f, a, d in partials)
    return x * np.clip(now / attack, 0, 1)


def clink(rng, seconds: float, at: float, pitch: float, level: float, length: float = 1.0) -> np.ndarray:
    """One iron link knocking another."""
    partials = [(pitch * r * rng.uniform(0.985, 1.015), level * a, length * d)
                for r, a, d in zip((1.0, 1.47, 2.09, 2.83), (1.0, 0.7, 0.45, 0.3), (0.05, 0.035, 0.025, 0.018))]
    tick = band(noise(rng, seconds), lo=1800, hi=6500) * decay(seconds, 0.0003, 1400, at)
    return ring(seconds, partials, at) + 0.35 * level * tick


def chain_run(rng, seconds: float, rate_points, pitch: float, level_points, dark: float = 4200.0) -> np.ndarray:
    """A length of chain moving: semi-regular clinks over a soft slither."""
    xs, ys = zip(*rate_points)
    lx, ly = zip(*level_points)
    times, at = [], rng.uniform(0, 0.02)
    while at < seconds - 0.06:
        times.append(at)
        rate = np.interp(at, xs, ys)
        at += 0.45 / rate + rng.exponential(0.55 / rate)
    x = np.zeros(samples(seconds))
    for at in times:
        x += clink(rng, seconds, at, pitch * rng.uniform(0.75, 1.3), np.interp(at, lx, ly) * rng.uniform(0.4, 1.0),
                   rng.uniform(0.6, 1.2))
    slither = shaped(rng, seconds, [(900, 380, 1.0), (2100, 650, 0.35)]) * curve(seconds, level_points) * 0.07
    return band(x + slither, hi=dark)


def stick_slip(rng, seconds: float, rate_points, bands, jitter: float = 0.3) -> np.ndarray:
    """Friction: a jittered train of slips rung through resonances. Creaks, groans, leather."""
    rate = curve(seconds, rate_points) * (1 + jitter * drift(rng, seconds, 25))
    phase = np.cumsum(rate) / SR
    pulses = (np.diff(np.floor(phase), prepend=0) > 0) * rng.uniform(0.4, 1.0, len(phase))
    return unit(resonate(pulses, bands))


def hall(rng, x: np.ndarray, seconds: float = 2.6, mix: float = 0.3, bright: float = 2600.0) -> np.ndarray:
    """The throne hall: big, stone, dark. For small sounds; heavy blows use `cavern`."""
    return reverb(rng, x, seconds, mix, bright, predelay=0.022)


# Where a heavy blow comes back off the hall's far walls: seconds after the hit, level.
RETURNS = ((0.13, 1.0), (0.29, 0.75), (0.5, 0.52), (0.76, 0.34), (1.08, 0.2))


def cavern(rng, x: np.ndarray, mix: float = 0.45, wash: float = 1.0, low: float = 0.75,
           bright: float = 2400.0, tail: float = 5.0, returns=RETURNS) -> np.ndarray:
    """The throne hall answering a heavy blow: the hit comes back off the far walls a few
    times, each return darker and more smeared, over a long wash whose bass outlasts the
    rest. `mix` is the loudest part of the answer against the dry peak, `wash` weighs the
    long tail against the returns, and `low` is how long the bass hangs (time constant).

    The developer heard the first sword landing as "a small thud with no real echo" in a
    hall that otherwise sounded deep: big blows need this, not `hall`, whose tail is
    quiet, short and has no bass."""
    n = samples(tail)
    t = np.arange(n) / SR
    ir = np.zeros(n)
    for k, (at, g) in enumerate(returns):
        width = 0.01 + 0.008 * k
        m = samples(5 * width)
        smear = band(rng.standard_normal(m) * np.exp(-np.arange(m) / (width * SR)), lo=40, hi=bright * 0.78 ** k)
        i = samples(at)
        ir[i:i + m] += g * smear[:n - i] / np.sqrt(np.sum(smear ** 2))
    head = samples(0.5)
    lows = band(rng.standard_normal(n), lo=35, hi=240) * np.exp(-t / low)
    highs = band(rng.standard_normal(n), lo=240, hi=bright) * np.exp(-t / (0.45 * low))
    body = (lows / np.sqrt(np.mean(lows[:head] ** 2)) + 0.7 * highs / np.sqrt(np.mean(highs[:head] ** 2)))
    body *= np.clip((t - 0.05) / 0.25, 0, 1) * np.clip((tail - t) / 1.0, 0, 1)
    ir += wash * body / np.sqrt(np.sum(body ** 2))
    size = len(x) + n
    wet = np.fft.irfft(np.fft.rfft(x, size) * np.fft.rfft(ir, size), size)
    wet *= mix * np.max(np.abs(x)) / (np.max(np.abs(wet)) + 1e-12)
    return np.concatenate([x, np.zeros(n)]) + wet


def knock(rng, pitch: float, length: float = 0.05) -> np.ndarray:
    """A lump of stone landing: a short, dull knock with no ring. 0.25 s, peak 1."""
    d = 0.25
    t = clock(d)
    env = -np.expm1(-t / 0.0007) * np.exp(-t / length)
    body = shaped(rng, d, [(pitch, pitch * 0.35, 1.0), (pitch * 2.6, pitch * 0.8, 0.3)]) * env
    return unit(unit(body) + 0.6 * thump(d, pitch * 0.5, pitch * 0.3, 40, 1 / length, attack=0.001))


def rubble(rng, seconds: float, start: float, stop: float, count: int, low: float = 260, high: float = 700,
           fall: float = 2.2) -> np.ndarray:
    """Broken stone coming down after a blow: knocks that thin out, over a soft trickle."""
    out = np.zeros(samples(seconds))
    for at in np.sort(rng.uniform(start, stop, count)):
        piece = knock(rng, rng.uniform(low, high), rng.uniform(0.03, 0.07))
        i = samples(at)
        out[i:i + len(piece)] += rng.uniform(0.5, 1.0) * np.exp(-fall * (at - start)) * piece[:len(out) - i]
    trickle = shaped(rng, seconds, [(1500, 600, 1.0), (3000, 900, 0.3)])
    trickle *= curve(seconds, [(0, 0), (start, 0), (start + 0.1, 1), (stop + 0.3, 0), (seconds, 0)], 2)
    return out + 0.05 * trickle


def split(rng, seconds: float, at: float = 0.0, bright: float = 3200, level: float = 1.0) -> np.ndarray:
    """Stone cracking under a blow: a sharp crack and a second, lower one as it runs."""
    crack = bang(rng, 0.5, bright, 30, 38, floor=300)
    run = bang(rng, 0.5, bright * 0.7, 28, 30, floor=220)
    crunch = shaped(rng, 0.5, [(700, 350, 1.0), (1600, 600, 0.4)]) * decay(0.5, 0.002, 16)
    return level * place(seconds, (at, 1.0, crack), (at + 0.055, 0.55, run), (at, 0.35, unit(crunch)))


def slam(rng, seconds: float, rate: float = 14.0, pitch: float = 1.0) -> np.ndarray:
    """The body of a heavy blow, where a phone speaker hears its weight: a burst of low-mid
    stone and air, about 100-700 Hz. Peak 1."""
    bands = [(150 * pitch, 60 * pitch, 1.0), (310 * pitch, 120 * pitch, 0.75), (620 * pitch, 260 * pitch, 0.3)]
    return unit(shaped(rng, seconds, bands) * decay(seconds, 0.002, rate))


def boom(seconds: float, top: float = 78, floor: float = 29, rate: float = 1.5) -> np.ndarray:
    """The weight under a heavy blow: a long falling sub, driven for overtones a phone can play."""
    return np.tanh(1.6 * thump(seconds, top, floor, 4.5, rate, attack=0.004)) / np.tanh(1.6)


def motif(seconds: float, start: float, attack: float, fall: float, top: int = 4) -> np.ndarray:
    """The shard's chord: G2, D3, G3, D4, each beating gently against a detuned twin."""
    t = np.maximum(clock(seconds) - start, 0)
    tones = (98.0, 147.0, 196.0, 294.0, 392.0)[:top]
    x = sum((1.0 / (i + 1)) * (np.sin(2 * np.pi * f * t) + np.sin(2 * np.pi * (f + 0.6 + 0.2 * i) * t + 1.3))
            for i, f in enumerate(tones))
    env = np.clip(t / attack, 0, 1) ** 1.5 * np.exp(-fall * np.maximum(t - attack, 0)) * (clock(seconds) >= start)
    warm = np.tanh(1.6 * unit(x))           # light drive for overtones, on a pure tone: no grit
    return band(warm, hi=2400) * env


def fire(rng, seconds: float, top: float = 280.0, speed: float = 9.0, depth: float = 0.45) -> np.ndarray:
    """A body of flame: low roar that wavers."""
    return unit(band(noise(rng, seconds, -3), lo=40, hi=top) * flutter(rng, seconds, speed, depth))


VOWELS = {
    # A giant's vocal tract: adult formants scaled down by a quarter, with a chest resonance.
    "ah": [(150, 60, 0.5), (530, 110, 1.0), (860, 140, 0.8), (1880, 220, 0.45), (2550, 300, 0.3)],
    "oh": [(150, 60, 0.5), (360, 90, 1.0), (620, 120, 0.75), (1950, 240, 0.3), (2550, 300, 0.2)],
    "uh": [(150, 60, 0.5), (450, 100, 1.0), (760, 130, 0.7), (1900, 230, 0.35), (2550, 300, 0.22)],
}


def voice(rng, seconds: float, f0_points, level_points, vowels=("oh", "ah"), morph_points=((0, 0), (1, 1)),
          fry: float = 0.45, breath: float = 0.3, grit: float = 2.2) -> np.ndarray:
    """A throat: a raspy pulse train (with a subharmonic rattle) through vowel formants."""
    t = clock(seconds)
    f0 = curve(seconds, f0_points) * (1 + 0.03 * drift(rng, seconds, 9))
    phase = 2 * np.pi * np.cumsum(f0) / SR
    src = np.zeros_like(t)
    top = 5000.0
    for k in range(1, int(top / f0.min()) + 1):
        src += np.sin(k * phase) / k * np.clip((top - k * f0) / 500, 0, 1)
    src *= 1 - fry * (0.5 + 0.5 * np.sin(phase / 2 + 0.4))
    src *= 1 + 0.2 * drift(rng, seconds, 70)
    excite = src / np.std(src) + breath * noise(rng, seconds, -1)
    a, b = resonate(excite, VOWELS[vowels[0]]), resonate(excite, VOWELS[vowels[1]])
    mx, my = zip(*morph_points)
    m = np.interp(t / seconds, mx, my)
    v = a * (1 - m) + b * m
    return np.tanh(grit * v / (np.max(np.abs(v)) + 1e-9)) * curve(seconds, level_points)


# ---------------------------------------------------------------- the dark hall

def hall_bed(rng):
    """The whole scene's room: low air moving in a huge cold hall, the room's hum, and a
    sub drone. It swells while the web burns, drops away for the sword, and sits under the
    fire once the hall is lit. Timed to the scene: 0 s is the intro's first tick."""
    d = 64.0
    t = clock(d)
    air = shaped(rng, d, [(75, 45, 1.0), (160, 70, 0.45)]) * (1 + 0.35 * drift(rng, d, 0.3))
    room = shaped(rng, d, [(58, 2.5, 1.0), (87, 3.0, 0.7), (131, 4.0, 0.45), (196, 6.0, 0.25)])
    drone = (np.sin(2 * np.pi * 49.0 * t) + 0.6 * np.sin(2 * np.pi * 73.6 * t + 1)
             + 0.3 * np.sin(2 * np.pi * 98.3 * t + 2)) * (1 + 0.25 * np.sin(2 * np.pi * 0.07 * t))
    level = curve(d, [(0, 0), (3, 0.8), (19, 0.85), (22, 0.95), (30.3, 1.25), (30.6, 0.5), (32.2, 0.55),
                      (36, 0.85), (41.5, 0.8), (45, 0.45), (52, 0.45), (56, 0.65), (61.3, 0.65), (d, 0)])
    mix = (0.9 * air + 0.5 * room + 0.35 * drone / np.std(drone)) * level
    return band(mix, lo=30, hi=900) * 0.2


def iron_tick(rng):
    """Iron cooling somewhere in the dark: one or two small ticks, far off."""
    d = 0.5
    p = vary(rng, 2300, 0.25)
    x = ring(d, [(p, 1.0, 0.09), (p * 1.53, 0.6, 0.06), (p * 2.41, 0.35, 0.04), (p * 0.62, 0.4, 0.12)])
    x += 0.3 * band(noise(rng, d), lo=1500, hi=6000) * decay(d, 0.0005, 900)
    if rng.random() < 0.6:
        at = rng.uniform(0.12, 0.3)
        x += 0.5 * ring(d, [(p * 1.08, 1.0, 0.07), (p * 1.62, 0.5, 0.05)], at)
    return finish(hall(rng, band(x, hi=5000), 2.6, 0.6), drive=1.0, peak=0.6)


def chain_creak(rng):
    """A chain of the web shifting its weight between the pillars."""
    d = 1.5
    x = stick_slip(rng, d, [(0, 16), (0.5, 30), (1.1, 20), (d, 14)],
                   [(vary(rng, 620), 90, 1.0), (vary(rng, 1150), 150, 0.7), (1900, 250, 0.35), (2800, 350, 0.15)])
    x *= curve(d, [(0, 0), (0.2, 1), (1.0, 0.6), (d, 0)])
    return finish(hall(rng, x, 2.6, 0.5), drive=1.0, peak=0.55)


def shard_pulse(rng):
    """The shard in his chest pulses once: a breath in, a deep beat, the chord. The beat
    lands 0.4 s into the file."""
    d = 4.5
    inhale = shaped(rng, d, [(180, 90, 1.0), (420, 160, 0.4)]) * curve(d, [(0, 0), (0.36, 1), (0.42, 0.15), (1.2, 0), (d, 0)], 2)
    beat = place(d, (0.4, 1.0, thump(d - 0.4, 85, 36, 7, 2.6, attack=0.012)))
    knock = place(d, (0.4, 1.0, thump(d - 0.4, 220, 110, 10, 6, attack=0.006)))
    glow = motif(d, 0.4, 0.2, 1.1)
    ember = shaped(rng, d, [(600, 250, 1.0)]) * np.roll(curve(d, [(0, 0), (0.25, 1), (2.5, 0), (d, 0)]), samples(0.4))
    mix = 0.9 * beat + 0.4 * knock + 0.55 * glow + 0.06 * ember + 0.3 * inhale
    return finish(hall(rng, mix, 3.0, 0.35), drive=1.05, peak=0.85)


# ---------------------------------------------------------------- the web burns

def chain_heat(rng):
    """Heat takes one chain: a soft rising sizzle, a warm glow, links ticking as they swell."""
    d = 1.6
    t = clock(d)
    env = curve(d, [(0, 0), (0.5, 1), (1.1, 0.7), (d, 0)], 1.5)
    sizzle = unit(svf(noise(rng, d, -1), 700 + 2000 * (t / d) ** 0.8, 1.4))
    glow = unit(band(noise(rng, d, -3), hi=220) * flutter(rng, d, 8, 0.4))
    pings = sum(ring(d, [(p, 1.0, 0.05), (p * 1.5, 0.5, 0.03)], at) * 0.4
                for at, p in zip(np.sort(rng.uniform(0.3, 1.2, 3)), rng.uniform(2500, 4200, 3)))
    mix = (0.35 * sizzle + 0.55 * glow) * env + 0.3 * pings
    return finish(hall(rng, mix, 2.4, 0.4), drive=1.0, peak=0.55)


def chain_snap(rng):
    """A burned chain parts: a link cracks, the halves jingle and the chain slaps down."""
    d = 1.5
    p = vary(rng, 1850, 0.2)
    crack = band(noise(rng, d), lo=900, hi=5000) * decay(d, 0.0004, 260)
    link = ring(d, [(p, 1.0, 0.07), (p * 1.41, 0.7, 0.05), (p * 2.13, 0.45, 0.035), (p * 0.58, 0.5, 0.09)])
    jingle = sum(clink(rng, d, at, p * rng.uniform(0.9, 1.4), 0.5 * np.exp(-3 * at))
                 for at in np.sort(rng.uniform(0.05, 0.5, rng.integers(4, 7))))
    fall = chain_run(rng, d, [(0, 28), (d, 28)], p * 0.8, [(0, 0), (0.35, 0), (0.45, 0.5), (0.75, 0.2), (0.9, 0), (d, 0)], dark=2600)
    slap = place(d, (0.42, 1.0, thump(d - 0.42, 150, 70, 25, 16)))
    mix = 0.5 * crack + 0.8 * link + 0.6 * jingle + 0.7 * fall + 0.25 * slap
    return finish(hall(rng, mix, 2.6, 0.35), drive=1.05, peak=0.8)


# ---------------------------------------------------------------- he wakes

def armor_shift(rng):
    """His armor moving: heavy plates knocking and a strap or joint creaking."""
    d = 0.9
    base = vary(rng, 250, 0.12)
    knocks = sum(lvl * ring(d, [(base * r, a, dd) for r, a, dd in ((1, 1, 0.12), (2.24, 0.7, 0.08), (3.8, 0.4, 0.05), (6.0, 0.2, 0.03))], at)
                 for at, lvl in ((0.0, 1.0), (rng.uniform(0.05, 0.09), 0.6), (rng.uniform(0.14, 0.2), 0.4)))
    creak = stick_slip(rng, d, [(0, 50), (0.3, 70), (d, 50)], [(380, 80, 1.0), (820, 140, 0.6)])
    creak *= curve(d, [(0, 0), (0.05, 0.6), (0.3, 0.3), (0.4, 0), (d, 0)])
    mix = 0.8 * unit(knocks) + 0.3 * creak + 0.6 * thump(d, 130, 55, 22, 12)
    return finish(cavern(rng, mix, 0.3, wash=1.0, low=0.5), drive=1.05, peak=0.7)


def stone_grind(rng, d: float = 1.3):
    """Stone dragged over stone: his weight shifting on the throne and the dais."""
    env = curve(d, [(0, 0), (0.12, 1), (d - 0.3, 0.8), (d, 0)])
    slip = np.clip(1 + 0.9 * drift(rng, d, 30), 0.1, None)
    grind = shaped(rng, d, [(220, 90, 1.0), (520, 200, 0.6), (1300, 500, 0.15)]) * slip
    rumble = unit(band(noise(rng, d, -3), lo=35, hi=110))
    grit = unit(crackle(rng, d, 0.05, d - 0.35, 10, 1.0, centre=1800, q=2.0))
    mix = (0.8 * unit(grind) + 0.75 * rumble + 0.12 * grit) * env
    return finish(cavern(rng, mix, 0.32, wash=1.2, low=0.6), drive=1.05, peak=0.75)


def grip(rng):
    """A gauntlet closing hard on iron: the hilt, the chain."""
    d = 0.7
    clack = ring(d, [(vary(rng, 480), 1.0, 0.09), (1010, 0.7, 0.06), (1730, 0.45, 0.04), (2600, 0.25, 0.025)])
    squeeze = stick_slip(rng, d, [(0, 60), (d, 40)], [(450, 90, 1.0), (950, 160, 0.5)]) * curve(d, [(0, 0), (0.02, 0.5), (0.25, 0.2), (0.35, 0), (d, 0)])
    mix = 0.9 * unit(clack) + 0.3 * squeeze + 0.7 * thump(d, 150, 65, 26, 15)
    return finish(cavern(rng, mix, 0.28, wash=1.0, low=0.5), drive=1.05, peak=0.75)


# ---------------------------------------------------------------- fire

def blade_ignite(rng):
    """Fire runs up the blade from his fist, and the shard's chord answers, brighter."""
    d = 4.0
    t = clock(d)
    whump = thump(d, 110, 42, 12, 4, attack=0.006)
    run_cut = 300 + 2600 * np.clip(t / 0.55, 0, 1) ** 1.3 * np.exp(-np.maximum(t - 0.55, 0) * 2.2)
    run = unit(svf(noise(rng, d, -1), run_cut, 1.0, "low")) * curve(d, [(0, 0), (0.05, 1), (0.6, 1), (2.5, 0.35), (d, 0)])
    roar = fire(rng, d, 300, 10, 0.45) * curve(d, [(0, 0), (0.3, 1), (d, 0)])
    sing = sweep(1250 + 400 * np.clip(t / 0.6, 0, 1)) * curve(d, [(0, 0), (0.2, 1), (1.5, 0), (d, 0)])
    mix = 0.7 * whump + 0.9 * run + 0.5 * roar + 0.5 * motif(d, 0.05, 0.3, 0.7, top=5) + 0.08 * sing
    return finish(hall(rng, mix, 2.8, 0.3), drive=1.1, peak=0.85)


def brazier_catch(rng):
    """One of the hall's fires catching: a soft whump and a bloom of flame."""
    d = 1.2
    t = clock(d)
    whump = thump(d, vary(rng, 120), 48, 16, 9, attack=0.004)
    burst = unit(svf(noise(rng, d, -1), vary(rng, 2400) * np.exp(-7 * t) + 350, 0.9, "low")) * decay(d, 0.008, 4.5)
    flare = unit(band(noise(rng, d), lo=500, hi=2200) * decay(d, 0.05, 6) * flutter(rng, d, 20, 0.5))
    mix = 0.7 * whump + 1.0 * burst + 0.25 * flare
    return finish(hall(rng, mix, 2.4, 0.3), drive=1.05, peak=0.75)


def fire_bed(rng):
    """The burning blade from the moment it lights (0 s here is the ignite beat), then the
    whole hall's fires once they have caught."""
    d = 24.0
    blade = unit(shaped(rng, d, [(700, 300, 1.0), (1500, 500, 0.35)]) * flutter(rng, d, 14, 0.5))
    low = fire(rng, d, 260, 5, 0.35) * flutter(rng, d, 13, 0.2)
    body = unit(shaped(rng, d, [(450, 250, 1.0), (900, 400, 0.4)]) * flutter(rng, d, 9, 0.45))
    lick = unit(shaped(rng, d, [(2200, 900, 1.0)]) * flutter(rng, d, 17, 0.6))
    blade_level = curve(d, [(0, 0), (0.4, 0.5), (d - 2, 0.4), (d, 0)])
    hall_level = curve(d, [(0, 0), (1.6, 0), (4.6, 1), (d - 2, 1), (d, 0)])
    mix = 0.18 * blade * blade_level + (0.8 * low + 0.35 * body + 0.06 * lick) * hall_level
    return band(mix, lo=35) * 0.88


def title_boom(rng):
    """His name: one deep blow that fills the hall, with the chord low beneath it."""
    d = 6.0
    sub = thump(d, 70, 27, 1.6, 0.9, attack=0.02)
    body = thump(d, 160, 70, 5, 3, attack=0.01)
    air = unit(band(noise(rng, d, -3), hi=180)) * curve(d, [(0, 0), (0.05, 1), (2.5, 0.3), (d, 0)])
    mix = 0.8 * sub + 0.5 * body + 0.3 * air + 0.25 * band(motif(d, 0.0, 0.05, 0.5, top=3), hi=600)
    return finish(cavern(rng, mix, 0.45, wash=1.6, low=1.0, bright=1800), drive=1.1, peak=0.85)


def roar(rng):
    """His first cry, as the blade catches."""
    d = 2.4
    v = voice(rng, d, [(0, 48), (0.25, 62), (1.2, 58), (2.0, 44), (d, 40)],
              [(0, 0), (0.18, 1), (1.5, 0.85), (2.2, 0), (d, 0)], ("oh", "ah"), ((0, 0), (0.3, 1), (1, 0.4)))
    breath = fire(rng, d, 500, 14, 0.5) * curve(d, [(0, 0), (0.2, 1), (2.0, 0.3), (d, 0)])
    mix = v + 0.35 * breath + 0.5 * thump(d, 90, 45, 6, 3, attack=0.03)
    return finish(hall(rng, mix, 3.0, 0.35), drive=1.1, peak=0.85)


def roar_long(rng):
    """His great roar, with his name on screen."""
    d = 3.6
    v = voice(rng, d, [(0, 52), (0.3, 70), (1.8, 64), (3.0, 46), (d, 42)],
              [(0, 0), (0.25, 1), (2.6, 0.8), (3.4, 0), (d, 0)], ("oh", "ah"), ((0, 0), (0.2, 1), (0.8, 1), (1, 0.5)), fry=0.5)
    breath = fire(rng, d, 520, 14, 0.5) * curve(d, [(0, 0), (0.25, 1), (3.0, 0.3), (d, 0)])
    mix = v + 0.4 * breath + 0.6 * thump(d, 85, 40, 5, 2.2, attack=0.04)
    return finish(hall(rng, mix, 3.4, 0.38), drive=1.1, peak=0.9)


# ---------------------------------------------------------------- the sword

def bite(rng):
    """The point bites the stone with a short bright shing, drives in and stops under its
    weight: the landing of the reviewed fall (v3 bite and wedge, v4 shing), dry, peak 1.
    The weight and the hall's echo are added by whatever uses it."""
    d = 1.2
    t = clock(d)

    def env(tt, rise, fall):
        return -np.expm1(-tt / rise) * np.exp(-tt / fall) * np.clip((tt[-1] - tt) / 0.004, 0, 1)

    out = np.zeros(samples(d))

    def put(at, x):
        i = samples(at)
        out[i:i + len(x)] += x[:len(out) - i]

    tb = clock(0.042)
    put(0, 0.52 * shaped(rng, 0.042, [(1600, 630, 0.62), (3000, 880, 1.0), (4700, 680, 0.24)]) * env(tb, 0.00045, 0.0064))
    put(0.002, 0.24 * np.sin(2 * np.pi * (2460 * tb - 52000 * tb * tb)) * env(tb, 0.0004, 0.0038))
    tg = clock(0.115)
    pressure = sum(g * np.exp(-0.5 * ((tg - at) / w) ** 2) for at, g, w in
                   ((0.006, 0.38, 0.006), (0.027, 0.71, 0.009), (0.044, 0.88, 0.008), (0.060, 1.0, 0.007), (0.073, 0.76, 0.006), (0.082, 0.64, 0.004)))
    edge = np.sin(2 * np.pi * (1810 * tg - 4650 * tg * tg + 0.12 * np.sin(2 * np.pi * 38 * tg)))
    put(0.006, pressure * (0.22 * shaped(rng, 0.115, [(750, 290, 0.42), (1620, 410, 1.0), (2850, 550, 0.4)]) + 0.075 * edge))
    for at, weight, pitch in ((0.013, 0.50, 805), (0.035, 0.56, 610), (0.059, 0.41, 880), (0.084, 0.72, 540)):
        put(at, weight * shaped(rng, 0.07, [(pitch, pitch * 0.45, 1.0), (1900, 760, 0.4)]) * env(clock(0.07), 0.0008, 0.009))
    tw = clock(0.29)
    body = np.sin(2 * np.pi * (52 * tw + 1.7 * (1 - np.exp(-tw / 0.024))))
    slab = shaped(rng, 0.29, [(190, 65, 0.9), (440, 145, 0.46), (930, 200, 0.12)])
    put(0.011, 0.39 * body * env(tw, 0.004, 0.065))
    put(0.078, (0.95 * body + 0.52 * slab) * env(tw, 0.002, 0.044))
    for at, level, pitch in ((0.154, 0.17, 1400), (0.212, 0.088, 920), (0.296, 0.046, 1120)):
        put(at, level * shaped(rng, 0.052, [(pitch, pitch * 0.26, 1.0), (2950, 610, 0.27)]) * env(clock(0.052), 0.0006, 0.0056))
    # The shing: friction into fixed blade resonances, damped as the point sinks in.
    ts = clock(0.39)
    friction = 0.091 * shaped(rng, 0.39, [(3400, 740, 1.0), (2050, 410, 0.34)]) * -np.expm1(-ts / 0.005) * np.exp(-ts / 0.028)
    steel = sum(g * np.sin(2 * np.pi * (f * ts - s * 0.037 * -np.expm1(-ts / 0.037)) + ph) * -np.expm1(-ts / r) * np.exp(-ts / dk)
                for f, s, g, r, dk, ph in ((1460, 470, 0.20, 0.012, 0.115, 0.18), (2390, 790, 0.158, 0.020, 0.129, 1.1),
                                           (3250, 620, 0.080, 0.023, 0.104, 2.3), (4440, 880, 0.040, 0.017, 0.079, 0.4)))
    put(0, (steel * np.exp(-np.maximum(ts - 0.110, 0) / 0.028) + friction) * np.minimum(1, (ts[-1] - ts) / 0.008))
    return out / np.max(np.abs(out))


LAND = 1.4  # the track's `struck` minus `fall` beat: the chain parts at 0 s, the point lands here


def sword_fall(rng):
    """The sword's chain parts, the greatsword drops point first and drives into the dais:
    the shing, a deep blow, the stone splitting, rubble, and the hall echoing it back.
    0 s is the `fall` beat."""
    d = LAND + 4.0
    t = clock(d)
    # The chain parts: a crack, the heavy link ringing out, the cut end whipping and jingling.
    p = vary(rng, 1250, 0.05)
    part = (0.5 * band(noise(rng, d), lo=900, hi=5000) * decay(d, 0.0004, 220)
            + 0.9 * ring(d, [(p, 1.0, 0.16), (p * 1.41, 0.7, 0.11), (p * 2.13, 0.45, 0.07), (p * 0.58, 0.5, 0.2)])
            + 0.5 * sum(clink(rng, d, at, p * rng.uniform(1.0, 1.5), 0.6 * np.exp(-4 * at)) for at in np.sort(rng.uniform(0.04, 0.4, 5)))
            + 0.45 * chain_run(rng, d, [(0, 30), (1.0, 12), (d, 10)], p * 0.9, [(0, 0.8), (0.4, 0.45), (1.1, 0), (d, 0)], dark=3200)
            + 0.3 * thump(d, 170, 80, 25, 14))
    # The drop: the broad blade pushing air harder and higher as it falls, cut by the hit.
    u = np.clip(t / LAND, 0, 1)
    whoosh = unit(svf(noise(rng, d, -2), 200 + 1100 * u ** 2.5, 1.3)) * u ** 3
    hum = sweep(46 + 54 * u ** 2) * u ** 3
    drop = (0.5 * whoosh + 0.22 * hum) * (t < LAND - 0.004)
    # The landing: the reviewed bite and shing on top of real weight.
    hit = place(d, (LAND, 1.0, bite(rng)), (LAND, 0.5, boom(d - LAND)),
                (LAND, 0.6, thump(d - LAND, 200, 72, 16, 6.5, attack=0.002)), (LAND, 0.8, slam(rng, d - LAND)),
                (LAND + 0.004, 0.5, split(rng, d - LAND)),
                (LAND, 0.25, unit(band(noise(rng, 1.0, -2), lo=60, hi=400)) * decay(1.0, 0.01, 5)),
                (LAND, 0.7, rubble(rng, d - LAND, 0.1, 1.4, 8)))
    mix = 0.3 * unit(part) + drop + hit
    return finish(cavern(rng, mix, 0.5, wash=1.4, low=0.8), drive=1.05, peak=0.9)


def sword_stick(rng):
    """The slung sword driving into the floor by his mark, heard from up the hall."""
    d = 3.0
    near = place(d, (0, 0.8, band(bite(rng), hi=3500)), (0, 0.35, boom(d, 84, 32, 2.4)),
                 (0, 0.35, thump(d, 190, 70, 18, 8, attack=0.002)), (0, 0.55, slam(rng, d, 16)),
                 (0.004, 0.3, split(rng, d, bright=2600)),
                 (0, 0.4, rubble(rng, d, 0.08, 0.8, 5, fall=3)))
    return finish(cavern(rng, near, 0.6, wash=1.6, low=0.7), drive=1.0, peak=0.8)


def sword_tear(rng):
    """The sword torn out of stone: the stone gives with a deep crack, the blade grinds free
    and broken stone falls back. No metal ring: the developer heard the old one's ring as a
    "ding" that cluttered the ending."""
    d = 3.0
    slip = np.clip(1 + 0.8 * drift(rng, d, 35), 0.1, None)
    drag = unit(shaped(rng, d, [(240, 90, 1.0), (600, 220, 0.6), (1300, 450, 0.15)]) * slip)
    drag *= curve(d, [(0, 0), (0.03, 1), (0.3, 0.7), (0.42, 0), (d, 0)])
    mix = (0.45 * split(rng, d, bright=2600) + 0.5 * drag + 0.45 * boom(d, 72, 30, 2.2)
           + 0.45 * thump(d, 160, 62, 14, 7, attack=0.004) + 0.65 * slam(rng, d, 12)
           + 0.45 * rubble(rng, d, 0.25, 1.0, 5))
    return finish(cavern(rng, mix, 0.4, wash=1.2, low=0.7), drive=1.05, peak=0.88)


def throw_swing(rng):
    """The greatsword slung down the hall: one heavy, low whoosh."""
    d = 1.0
    t = clock(d)
    env = curve(d, [(0, 0), (0.18, 1), (0.32, 0.6), (0.6, 0), (d, 0)], 1.5)
    centre = 200 + 600 * np.exp(-((t - 0.22) / 0.12) ** 2)
    whoosh = unit(svf(noise(rng, d, -2), centre, 1.6)) * env
    hum = sweep(55 + 40 * np.exp(-((t - 0.22) / 0.1) ** 2)) * env
    return finish(cavern(rng, whoosh + 0.45 * hum, 0.3, wash=1.2, low=0.5), drive=1.05, peak=0.8)


# ---------------------------------------------------------------- the chain and the haul

def chain_taut(rng):
    """The chain snaps tight and takes his weight: one deep iron clank, then iron groaning.
    The only chain sound in the haul; the developer found the ending crowded with them."""
    d = 1.3
    links = sum(clink(rng, d, at, rng.uniform(600, 850), 1.0, 1.0) for at in np.sort(rng.uniform(0, 0.02, 3)))
    clank = ring(d, [(330, 1.0, 0.14), (720, 0.7, 0.1), (1210, 0.4, 0.06)])
    groan = stick_slip(rng, d, [(0, 40), (0.5, 30), (d, 22)], [(260, 60, 1.0), (540, 110, 0.7), (980, 180, 0.35)])
    groan *= curve(d, [(0, 0), (0.1, 0), (0.25, 1), (0.9, 0.6), (d, 0)])
    mix = 0.35 * unit(links) + 0.8 * unit(clank) + 0.4 * groan + 0.65 * thump(d, 140, 58, 22, 10)
    return finish(cavern(rng, mix, 0.35, wash=1.1, low=0.6), drive=1.05, peak=0.8)


def launch_whoosh(rng):
    """Torn off his feet by his own chain: a big low rush and a kick of dust."""
    d = 1.3
    t = clock(d)
    env = curve(d, [(0, 0), (0.06, 1), (0.5, 0.8), (0.85, 0), (d, 0)], 1.3)
    centre = 180 + 500 * np.exp(-((t - 0.25) / 0.2) ** 2)
    rush = unit(svf(noise(rng, d, -2), centre, 1.3)) * env
    kick = unit(band(noise(rng, d, -2), lo=60, hi=500)) * decay(d, 0.004, 10)
    mix = rush + 0.5 * kick + 0.6 * thump(d, 110, 48, 16, 7)
    return finish(cavern(rng, mix, 0.25, wash=1.2, low=0.6), drive=1.05, peak=0.8)


def land_slam(rng):
    """He comes down three blocks short of his mark: stone breaks, his armor clatters,
    and the line he flew catches fire."""
    d = 3.5
    t = clock(d)
    sub = thump(d, 95, 30, 7, 3.2, attack=0.003)
    mid = thump(d, 240, 90, 18, 9, attack=0.002)
    crack = bang(rng, d, 4200, 28, 26, floor=350)
    crunch = shaped(rng, d, [(700, 350, 1.0), (1800, 700, 0.4)]) * decay(d, 0.002, 14) * np.clip(1 + drift(rng, d, 60), 0, None)
    clatter = sum(lvl * ring(d, [(b, 1.0, 0.1), (b * 2.3, 0.6, 0.07), (b * 3.9, 0.3, 0.04)], at)
                  for at, b, lvl in zip(np.sort(rng.uniform(0, 0.18, 5)), rng.uniform(300, 600, 5), (1, 0.8, 0.6, 0.5, 0.4)))
    debris = rubble(rng, d, 0.12, 1.2, 9)
    scorch = unit(svf(noise(rng, d, -1), 2200 * np.exp(-3 * t) + 300, 0.9, "low")) * curve(d, [(0, 0), (0.1, 0), (0.3, 1), (1.6, 0.3), (d, 0)])
    mix = (0.5 * boom(d, 90, 30, 1.6) + 0.6 * mid + 0.75 * slam(rng, d, 11) + 0.4 * split(rng, d, bright=3600)
           + 0.3 * unit(crunch) + 0.35 * unit(clatter) + 0.5 * debris + 0.35 * scorch + 0.2 * sub)
    return finish(cavern(rng, mix, 0.5, wash=1.4, low=0.8), drive=1.1, peak=0.95)


def plough_scrape(rng):
    """Ploughing to a stop on his heels and a fist: stone gouged, slowing."""
    d = 0.9
    env = curve(d, [(0, 1), (0.45, 0.6), (0.55, 0), (d, 0)])
    slip = np.clip(1 + 0.9 * drift(rng, d, 40), 0.1, None)
    gouge = unit(shaped(rng, d, [(300, 120, 1.0), (800, 300, 0.6), (1700, 600, 0.2)]) * slip)
    grit = unit(crackle(rng, d, 0.0, 0.45, 14, 2.0, centre=1500, q=1.8))
    mix = (0.8 * gouge + 0.15 * grit + 0.55 * unit(band(noise(rng, d, -3), lo=35, hi=150))) * env
    return finish(cavern(rng, mix, 0.3, wash=1.2, low=0.6), drive=1.05, peak=0.8)


PREFIX = "cinematic/pyre_king_intro/"
SOUNDS = {PREFIX + name: (recipe, variants) for name, recipe, variants in (
    ("hall_bed", hall_bed, 1),
    ("iron_tick", iron_tick, 4),
    ("chain_creak", chain_creak, 2),
    ("shard_pulse", shard_pulse, 1),
    ("chain_heat", chain_heat, 4),
    ("chain_snap", chain_snap, 4),
    ("armor_shift", armor_shift, 3),
    ("stone_grind", stone_grind, 2),
    ("grip", grip, 2),
    ("blade_ignite", blade_ignite, 1),
    ("roar", roar, 1),
    ("brazier_catch", brazier_catch, 4),
    ("fire_bed", fire_bed, 1),
    ("title_boom", title_boom, 1),
    ("roar_long", roar_long, 1),
    ("sword_fall", sword_fall, 1),
    ("sword_stick", sword_stick, 1),
    ("sword_tear", sword_tear, 2),
    ("throw_swing", throw_swing, 1),
    ("chain_taut", chain_taut, 1),
    ("launch_whoosh", launch_whoosh, 1),
    ("land_slam", land_slam, 1),
    ("plough_scrape", plough_scrape, 1),
)}
