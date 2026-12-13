"""Mix a timed mono cue from dry instruments and short early reflections."""
from __future__ import annotations

from functools import partial

import numpy as np

from synth import SR, band, place, repitch, samples, unit
from instruments import window


def path(event):
    category, family, action = event.split('.', 2)
    return f"{category}/{family}/{action.replace('.', '_')}"


def render(rng, seconds, peak, layers, room, speed, overlap):
    parts = []
    for instrument, pitch, gain, *timing in layers:
        start = timing[0] if timing else 0
        length = timing[1] if len(timing) > 1 else seconds - start
        assert 0 <= start < seconds and 0 < length <= seconds - start + .00001
        if overlap and not timing:
            # Cut a steady section from a longer take. The instrument's own
            # release would otherwise double the fade at every retrigger.
            margin = samples(length * .52)
            audio = instrument(rng, length * 2.04, pitch)[margin:margin + samples(length)]
        else:
            audio = instrument(rng, length, pitch)
        parts.append((start, gain, unit(audio)))
    dry = place(seconds, *parts)
    if not overlap:
        dry *= window(seconds, .0015, min(.09, seconds * .2))
    if room:
        # Side walls, then a darker diffuse return. Pad the FFT to prevent wrap-around.
        length = samples(room)
        n = 1 << (length + len(dry) - 1).bit_length()
        t = np.arange(length) / SR
        ir = band(rng.standard_normal(length), 95, 2530) * np.exp(-6.5 * t / room)
        ir *= np.clip((t - .021) / .047, 0, 1)
        ir /= np.linalg.norm(ir) + 1e-12
        wet = np.fft.irfft(np.fft.rfft(dry, n) * np.fft.rfft(ir, n), n)[:len(dry)+length]
        mix = place(seconds + room, (0, 1, dry), (.043, .16, band(dry, 144, 3510)),
                    (.096, .1, band(dry, 112, 1850)), (0, min(.46, room * .34), unit(wet) * np.max(np.abs(dry))))
    else:
        mix = dry
    # Keep filter wrap outside the audible signal. Control dense textures by
    # their loudest 80 ms so they do not bury transient cues at equal peak.
    guard = samples(.08)
    mix = band(np.pad(mix, guard), 34, 12600, 3)[guard:-guard]
    if overlap:
        # Smooth local power before the equal-power fades. Bound the lift so
        # grain gaps and troughs in the flame don't become stray loud clicks.
        radius = samples(.039)
        energy = np.cumsum(np.pad(mix * mix, radius, mode='reflect'))
        power = (energy[2 * radius:] - energy[:-2 * radius]) / (2 * radius)
        mix /= np.sqrt(power + .17 * np.mean(power))
    mix = unit(np.tanh(unit(mix) * 1.45))
    rms = np.sqrt(np.mean(np.pad(mix, (0, -len(mix) % guard)).reshape(-1, guard) ** 2, axis=1)).max()
    mix *= peak * min(1, .32 / rms)
    if overlap:
        # Equal-power overlap for independently seeded, repeated textures.
        fade = samples(overlap)
        edge = np.sin(np.linspace(0, np.pi / 2, fade))
        mix[:fade] *= edge
        mix[-fade:] *= edge[::-1]
    mix *= window(len(mix) / SR, .0015, .024)
    if speed != 1:
        mix = repitch(mix, speed)
    return mix


def cue(seconds, peak, *layers, variants=1, room=.24, speed=1, overlap=0):
    """Layers are (instrument, pitch, gain[, start[, duration]]), in seconds."""
    return partial(render, seconds=seconds, peak=peak, layers=layers,
                   room=room, speed=speed, overlap=overlap), variants
