"""Sound design for the Fractured Guardian's entrance in the Shattered Nave.

Stone impacts and a cliff fall ring through the church. The Guardian reaches in
silence. The zombie has its own footsteps and calls over a straining fabric rip. A
low organ chord follows the pointing hand into the title, where one deep stone
toll lands with the name. A dark hum in D sits under the whole scene, as the
Pyre King's hall drone does, and drops out just before the fists and the rip.

The Guardian stays voiceless. Let the room and the falling floor convey its mass. Keep noise
smooth and band-limited (an early mix was "grainy"), and give anything heard
under the title partials above 150 Hz, or a phone speaker loses it.
"""
from __future__ import annotations

import json
from functools import lru_cache
from pathlib import Path

import numpy as np

from pyre_king_intro import boom, drift, shaped, slam, stick_slip
from synth import SR, band, clock, curve, place, repitch, samples, unit

ROOT = Path(__file__).resolve().parents[2]
FOLEY = ROOT / "art/fractured_guardian/intro/foley"
TRACK = ROOT / "src/main/resources/assets/elementalwands/cinematics/guardian_intro.json"
PREFIX = "cinematic/guardian_intro/"


@lru_cache(maxsize=None)
def foley(name, speed=1.0):
    """Trim the source's leading silence so the first contact falls on the authored frame."""
    import soundfile as sf

    audio, rate = sf.read(FOLEY / (name + ".flac"), always_2d=True)
    if rate != SR:
        raise ValueError(f"{name} has unexpected sample rate {rate}")
    mono = audio.mean(axis=1)
    onset = np.flatnonzero(np.abs(mono) > .025 * np.max(np.abs(mono)))[0]
    mono = mono[max(0, onset - samples(.001)):]
    return unit(repitch(mono, 1 / speed)) if speed != 1 else unit(mono)


@lru_cache(maxsize=1)
def room_tail():
    """Stereo impulse response. Low notes linger in the nave after the brighter stone reflections."""
    rng = np.random.default_rng(7319)
    t = clock(4.2)
    onset = 1 - np.exp(-t / .070)
    tails = []
    for _ in range(3):
        noise = rng.standard_normal(len(t))
        low = band(noise, lo=60, hi=420)
        mid = band(noise, lo=360, hi=2250)
        tail = (low / low.std() * np.exp(-t / .66) + .62 * mid / mid.std() * np.exp(-t / .34)) * onset
        tails.append(tail / np.linalg.norm(tail))
    # A common return keeps the room audible on one speaker. The two independent fields open it out.
    return np.column_stack((.72 * tails[0] + .69 * tails[1], .72 * tails[0] + .69 * tails[2]))


def nave(dry, wet):
    # The direct contact stays centered. Side walls answer first, then the darker, distant vault.
    padded = np.pad(dry, (0, samples(.08)))
    early = band(padded, lo=78, hi=2600)
    far = band(padded, lo=55, hi=1050)
    ir = room_tail()
    length = len(dry) + len(ir) - 1
    fft_size = 1 << (length - 1).bit_length()
    spectrum = np.fft.rfft(dry, fft_size)[:, None] * np.fft.rfft(ir, fft_size, axis=0)
    diffuse = np.fft.irfft(spectrum, fft_size, axis=0)[:length]
    diffuse *= np.max(np.abs(dry)) / (np.max(np.abs(diffuse)) + 1e-12)
    channels = []
    for side, delays in enumerate(((.069, .207, .359, .526, .764), (.097, .184, .311, .557, .731))):
        near_wall, back_wall, vault, gallery, far_end = delays
        channels.append(place(length / SR + .21, (0, 1, dry), (near_wall, .48 * wet, early),
                              (back_wall, .62 * wet, early), (vault, .44 * wet, far),
                              (gallery, .31 * wet, far), (far_end, .18 * wet, far),
                              (.183, .76 * wet, diffuse[:, side])))
    return np.column_stack(channels)


def master(audio, peak=.82):
    # Link gain and trim across channels so mastering preserves the room's stereo image.
    stereo = audio.ndim == 2
    channels = audio.T if stereo else audio[None, :]
    guard = samples(.25)
    filtered = np.array([band(np.pad(ch, (guard, guard)), lo=28)[guard:] for ch in channels])
    limited = np.tanh(.32 * filtered / np.max(np.abs(filtered)))
    envelope = np.max(np.abs(limited), axis=0)
    release = samples(.06)
    last = np.flatnonzero(envelope > .002 * envelope.max())[-1]
    leveled = limited[:, :last + release]
    attack = samples(.002)
    leveled[:, :attack] *= np.linspace(0, 1, attack)
    leveled[:, -release:] *= np.linspace(1, 0, release)
    leveled *= peak / np.max(np.abs(leveled))
    return leveled.T / np.sqrt(2) if stereo else leveled[0]


def nave_air(rng):
    s = {beat: tick / 20 for beat, tick in json.loads(TRACK.read_text())["beats"].items()}
    d = s["title"] + 1.8
    # The window draft thins under the title music.
    air = shaped(rng, d, [(92, 24, 1), (174, 39, .46), (350, 67, .14)])
    air *= .85 + .15 * drift(rng, d, .5)
    air_gain = curve(d, [(0, 0), (.7, .59), (s["look"], .94), (s["impact"] - .35, .24),
                         (s["impact"] - .08, 0), (s["rise"], .45), (s["point"], .50), (s["title"], 0)])
    # The church's hum, in the title's key: narrow bands of noise on D and A ring like a held
    # note without an oscillator's buzz. Independent fields per side keep it wide.
    tones = [(73.42, 1.5, .75), (110.0, 2.0, .6), (146.83, 2.6, .55), (220.0, 3.6, .28), (293.66, 4.5, .12)]
    common = shaped(rng, d, tones)
    hum = [.78 * common + .62 * shaped(rng, d, tones) for _ in range(2)]
    hum = [h * (1 + .22 * drift(rng, d, .18)) for h in hum]
    # It grows as the Guardian falls and cuts out just before the fists. It returns under the
    # lift and builds through the grip, drops away for the rip, and hands over to the chord.
    hum_gain = curve(d, [(0, 0), (1.4, .07), (s["turn"] - .6, .09), (s["look"], .32), (s["fall"], .5),
                         (s["impact"] - .32, 1), (s["impact"] - .06, 0), (s["rise"] - .2, 0),
                         (s["grip"], .32), (s["show"], .52), (s["grab"], .72), (s["tear"] - .22, .9),
                         (s["tear"] + .06, .1), (s["tear"] + .6, .42), (s["hurl"], .52),
                         (s["players"] + .1, .3), (s["point"], .5), (s["title"], .48), (d, 0)])
    room = np.column_stack([band(.52 * air * air_gain + .48 * h * hum_gain, hi=1100) for h in hum])
    # A thin upper registration emerges only as the floor comes into view.
    veil = shaped(rng, d, [(440, 3, .57), (587.33, 4, .39), (880, 8, .17)])
    room += (.084 * veil * hum_gain ** 2)[:, None]
    return master(room, .71)


def overhead_rumble(rng):
    # A scrape high above the camera breaks a few pieces free.
    drag = band(foley("stone-drag", .71), lo=60, hi=920)
    chips = band(foley("loose-stones", .88), hi=1670)
    dry = place(2.15, (.018, .76, unit(drag)), (.47, .42, chips),
                (1.41, .22, band(foley("stone-edge", .87), hi=1290)))
    return master(nave(dry, .72))


def fall_gust(rng):
    b = json.loads(TRACK.read_text())["beats"]
    d = (b["impact"] - b["fall"]) / 20
    u = clock(d) / d
    air = shaped(rng, d, [(132, 55, 1), (370, 102, .59), (870, 235, .21)])
    gain = np.interp(u, [0, .24, .58, .82, .94, .978, 1], [0, .05, .20, .64, 1, 0, 0])
    # High air arrives at the sides before the low centre cuts out.
    edges = [shaped(rng, d, [(577, 168, .69), (1300, 345, .35)]) for _ in range(2)]
    return master(np.column_stack([(air + .32 * e) * gain for e in edges]))


def smash_slam(rng):
    # Each fist has its own stone contact. A slowed rock impact supplies the floor's weight.
    first = foley("stone-face", .85)
    second = foley("stone-edge", .77)
    foundation = unit(band(foley("stone-face", .52), lo=42, hi=250))
    floor = unit(band(foley("loose-stones", .63), lo=62, hi=355))
    slab = unit(band(foley("stone-drag", .71), lo=68, hi=490))[:samples(.56)]
    slab *= curve(.56, [(0, 0), (.031, 1), (.24, .81), (.43, .44), (.56, 0)])
    # The weight a fist the size of a boulder puts into the floor: a falling sub, kept under
    # 250 Hz so it thuds rather than buzzes, and a low-mid burst a phone speaker can play.
    weight = band(boom(2.4, 72, 30, 1.8), hi=250)
    body = slam(rng, .8, rate=10, pitch=.8)
    dry = place(2.4, (0, .92, first), (.012, .91, foundation), (.031, .64, second),
                (.044, .86, slab),
                (.054, .56, floor[:samples(.65)] * np.exp(-clock(.65) * 4.2)),
                (.22, .34, foley("stone-edge")), (.48, .17, foley("stone-face", 1.17)),
                (.006, .37, weight), (.004, .43, body))
    return master(nave(dry, .82), .88)


def floor_collapse(rng):
    # A real cliff fall: a second slab, a few isolated clacks, then small stones rolling out.
    d = 2.22
    fall = foley("rockfall", .88)[:samples(d)]
    tail = curve(d, [(0, .60), (.12, .82), (.52, .66), (1.12, .51), (1.57, .29), (d, 0)])
    dry = fall * tail + place(d, (.09, .66, foley("stone-edge", .70)),
                              (.49, .37, foley("loose-stones", .86)),
                              (1.29, .14, foley("stone-face", 1.13)))
    return master(nave(dry, .49), .77)


def weight_shift(rng):
    # The rear foot plants before the throw. Stone takes the weight in two contacts.
    dry = place(.82, (0, .82, foley("stone-face", .65)),
                (.092, .35, band(foley("loose-stones", .81), hi=1530)))
    return master(nave(dry, .47))


def tear_snap(rng):
    # A single cloth rip. Reinforce its final release with 23 ms of the same recording.
    rip = foley("cloth-rip", .87)
    apex = int(np.argmax(np.abs(rip)))
    width = samples(.023)
    bite = rip[apex:apex + width] * np.hanning(2 * width)[width:]
    pop = unit(band(np.pad(bite, (0, samples(.05))), lo=150, hi=1250))
    pop[:samples(.002)] *= np.linspace(0, 1, samples(.002))
    # The developer heard the single rip as "a little flat and short". The file starts as the
    # Guardian braces (the score plays it before the tear): the cloth strains over the church's
    # hum, threads giving way faster and faster until a slowed copy of the rip starts the tear
    # thick and low. The full rip lands as the halves fly apart (TEAR + 2), a short low burst
    # puts weight under the pop, the halves swing apart, and the church throws it back.
    track = json.loads(TRACK.read_text())
    lead = track["beats"]["tear"] - next(c["tick"] for c in track["sounds"] if c["sound"] == "tear_snap")
    release = (lead + 2) / 20
    d = release + .6
    slow = foley("cloth-rip", .55)
    slow_apex = int(np.argmax(np.abs(slow))) / SR
    strain_end = release - .025 - slow_apex + .04
    # A creak that tightens from a slow flutter into a taut buzz, rung through narrow bands so
    # each slip is a soft knock rather than a click. The recording's trailing threads, slowed,
    # dulled and held at an even level, fray over it.
    creak = stick_slip(rng, strain_end, [(0, 40), (strain_end * .6, 70), (strain_end, 140)],
                       [(330, 25, 1), (700, 45, .6), (1500, 90, .25)])
    fibers = band(foley("cloth-rip", .42)[samples(.24):][:samples(strain_end)], lo=220, hi=2800)
    level = np.sqrt(np.convolve(fibers ** 2, np.hanning(samples(.06)), "same") / samples(.03))
    fibers = unit(fibers / (level + .05 * level.max()))
    strain = .75 * creak / np.sqrt(np.mean(creak ** 2)) + .3 * fibers / np.sqrt(np.mean(fibers ** 2))
    strain *= curve(strain_end, [(0, 0), (.1, .22), (strain_end * .4, .38), (strain_end * .7, .6), (strain_end - .05, 1),
                              (strain_end, 0)])
    swing = unit(shaped(rng, .4, [(230, 70, 1), (520, 140, .45)])) * curve(.4, [(0, 0), (.06, 1), (.16, .4), (.38, 0)])
    dry = place(d, (0, .09, strain),
                (release - .025 - slow_apex, .72, slow), (release - apex / SR, .92, rip),
                (release + .012, .5, pop), (release + .004, .42, slam(rng, .45, rate=18, pitch=.8)),
                (release + .006, .22, band(boom(.6, 90, 45, 7), hi=220)),
                (release + .02, .34, swing), (release + .14, .2, foley("stone-edge", 1.1)))
    return master(nave(dry, .39), .85)


def toss_swing(rng):
    d = .40
    air = shaped(rng, d, [(460, 128, 1), (970, 225, .38)])
    shape = curve(d, [(0, 0), (.052, .38), (.090, 1), (.155, .46), (.30, 0)])
    return master(nave((air + .38 * shaped(rng, d, [(198, 72, 1)])) * shape, .24))


def hurl_swing(rng):
    d = .52
    air = shaped(rng, d, [(240, 69, 1), (590, 133, .50)])
    motion = unit(air) * curve(d, [(0, 0), (.059, .47), (.126, 1), (.27, .45), (.41, 0)])
    return master(nave(motion + place(d, (0, .30, foley("stone-edge", .92))), .34))


def flyby_gust(rng):
    d = .73
    # Air catches the leading edge at closest approach and the low wake follows it.
    near = curve(d, [(0, 0), (.10, .10), (.17, .68), (.20, 1), (.26, .48), (.44, .08), (.68, 0)])
    far = curve(d, [(0, 0), (.15, .15), (.23, 1), (.34, .71), (.56, .16), (d, 0)])
    air = unit(shaped(rng, d, [(625, 170, 1), (1390, 285, .44)]))
    wake = unit(shaped(rng, d, [(173, 56, 1), (340, 84, .41)]))
    room = nave(air * near + .71 * wake * far, .30)
    pan = curve(d, [(0, .22), (.13, .29), (.25, .76), (.5, .72), (d, .5)])
    room[:len(pan)] *= np.sqrt(2 * np.column_stack((1 - pan, pan)))
    return master(room)


def title_chord(rng):
    beats = json.loads(TRACK.read_text())["beats"]
    d = (beats["length"] - beats["point"]) / 20
    name = (beats["title"] - beats["point"]) / 20
    hand_back = (beats["ret"] - beats["point"]) / 20
    t = clock(d)

    def pipe(hz):
        # A principal's upper partials let small speakers hear the pitch of the low notes.
        phase = 2 * np.pi * hz * t
        return sum(a * np.sin(k * phase) for k, a in ((1, 1), (2, .34), (3, .2), (4, .11), (5, .06), (6, .035)))

    # A quiet open fifth under the pointing hand. E-flat hangs above it until the name appears.
    fifth = .37 * pipe(146.83) + .25 * pipe(220.00)
    swell = curve(d, [(0, 0), (name * .45, .17), (name, .72), (name + .65, 1), (hand_back, .18), (d, 0)])
    suspension = pipe(311.13) * curve(d, [(0, 0), (name, .13), (name + .7, .03), (name + 1.3, 0)])
    # D minor arrives under the name. The octave and third carry it on small speakers.
    pedal = .62 * pipe(73.416) + .27 * pipe(174.61) + .16 * pipe(146.83)
    bloom = curve(d, [(name, 0), (name + .5, .45), (name + 1.3, 1), (name + 1.9, .8), (hand_back - .6, .28), (d, 0)])
    # The name lands as one deep stone toll that fills the nave, as the Pyre King's does.
    # The chord gives way to the blow and rises out of its echo.
    toll = place(d, (name, .55, band(boom(3.4, 64, 27, 1.4), hi=240)),
                 (name, .7, slam(rng, 1.6, rate=6, pitch=.75)),
                 (name + .004, .75, band(foley("stone-face", .6), lo=40, hi=1600)))
    duck = curve(d, [(0, 1), (name - .04, 1), (name + .03, .35), (name + .45, .45), (name + 1.3, 1), (d, 1)])
    # The high stop answers the suspension with a falling F–E–D.
    answer = sum(pipe(hz) * curve(d, [(at, 0), (at + .26, 1), (at + .92, .51), (at + 1.51, 0)])
                 for hz, at in ((349.23, name + .41), (329.63, name + 1.37), (293.66, name + 2.29)))
    dry = .34 * duck * (fifth * swell + suspension + pedal * bloom + .13 * answer) + toll
    room = nave(dry, .55)[:len(t)]
    fade = curve(d, [(0, 1), (hand_back - .70, 1), (hand_back, .45), (d, 0)], power=1.4)
    return master(room * fade[:, None], .82)


SOUNDS = {PREFIX + recipe.__name__: (recipe, variants) for recipe, variants in (
    (nave_air, 1), (overhead_rumble, 1), (fall_gust, 1), (smash_slam, 1), (floor_collapse, 1),
    (weight_shift, 1), (tear_snap, 1), (toss_swing, 1), (hurl_swing, 1), (flyby_gust, 1), (title_chord, 1),
)}
