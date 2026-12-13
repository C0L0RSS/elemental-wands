"""Edit field recordings on a sample timeline and print them as in-game cues.

All timing is in seconds. A pair for a numeric parameter gives its permitted
random range. A tuple of *names* alternates actual performances. Each take
is seeded independently by the asset name and its zero-based variant index.
"""
from __future__ import annotations

from dataclasses import dataclass
from fractions import Fraction
from functools import lru_cache, partial
import json
from pathlib import Path
import zlib

import numpy as np

from sound_io import SR, samples

ROOT = Path(__file__).resolve().parents[2]
FOLEY = ROOT / 'art/sound'
DEFINITIONS = ROOT / 'src/main/resources/assets/elementalwands/sounds.json'
Value = float | tuple[float, float]


@dataclass(frozen=True)
class Take:
    source: str | tuple[str, ...]
    at: Value = 0
    gain: Value = 1
    rate: Value = 1
    offset: Value = 0
    duration: Value | None = None
    attack: float = .001
    release: float = .035
    low: float | None = None
    high: float | None = None
    reverse: bool = False
    pan: Value = 0
    envelope: tuple[tuple[float, float], ...] | None = None


def take(source, at=0, gain=1, rate=1, *, offset=0, duration=None, attack=.001, release=.035,
         low=None, high=None, reverse=False, pan=0, envelope=None):
    """Cut at offset in the recording, then play up to duration seconds at rate."""
    return Take(source, at, gain, rate, offset, duration, attack, release,
                low, high, reverse, pan, envelope)


@lru_cache(maxsize=256)
def _read(path):
    import soundfile as sf

    x, sr = sf.read(FOLEY / (path + '.flac'))
    if sr != SR or x.ndim != 1 or not np.isfinite(x).all() or len(x) < 2:
        raise ValueError(f'{path}: expected a mono {SR} Hz recording')
    x.flags.writeable = False
    return x


@lru_cache(maxsize=64)
def _filter(low, high):
    from scipy.signal import butter

    band = (low, high) if low and high else low or high
    kind = 'bandpass' if low and high else 'highpass' if low else 'lowpass'
    return butter(3, band, kind, fs=SR, output='sos')


def filter_track(x, low, high):
    from scipy.signal import sosfilt

    return sosfilt(_filter(low, high), x, axis=0) if low or high else x.copy()


def respeed(x, rate):
    """Tape varispeed with a band-limited interpolator. Keep the real attack."""
    from scipy.signal import resample_poly

    if not rate > 0:
        raise ValueError('Playback speed must be positive')
    if rate == 1:
        return x.copy()
    ratio = Fraction(1. / rate).limit_denominator(512)
    return resample_poly(x, ratio.numerator, ratio.denominator, axis=0, window=('kaiser', 9.))


def edges(x, attack, release):
    """Quiet cut points without compressing the body of a sound."""
    a, b = min(len(x) // 2, samples(attack)), min(len(x) // 2, samples(release))
    shape = (-1,) + (1,) * (x.ndim - 1)
    if a:
        x[:a] *= (np.sin(np.linspace(0, np.pi / 2, a)) ** 2).reshape(shape)
    if b:
        x[-b:] *= (np.cos(np.linspace(0, np.pi / 2, b)) ** 2).reshape(shape)
    return x


def levels(x):
    """Highest sample and loudest 80 ms in either channel, 10 ms stride."""
    block = samples(.01)
    y = x.reshape(len(x), -1)
    power = np.add.reduceat(y * y, np.arange(0, len(y), block), axis=0) / block
    sums = np.pad(power.cumsum(axis=0), ((1, 0), (0, 0)))
    n = min(8, len(power))
    return np.abs(y).max(), np.sqrt(np.max(sums[n:] - sums[:-n]) / n)


def _draw(rng, value):
    return rng.uniform(*value) if isinstance(value, tuple) else value


@lru_cache(maxsize=1)
def definitions():
    return json.loads(DEFINITIONS.read_text(encoding='utf-8'))


def key_for(event):
    family, group, action = event.split('.', 2)
    return f"{family}/{group}/{action.replace('.', '_')}"


class Bank:
    """A group of gestures sharing a directory of real, dry performances."""

    def __init__(self, section, impulse="rooms/chapel"):
        self.section = section
        self.impulse = impulse
        self.sounds = {}
        self.layers = {}

    def read(self, name):
        return _read(name if '/' in name else self.section + '/' + name)

    def custom(self, event, function):
        """Register a callable taking (seeded generator, variant index)."""
        key = key_for(event)
        variants = len(definitions()[event]['sounds'])
        if key in self.sounds:
            raise ValueError(f'Duplicate performance for {event}')
        self.sounds[key] = (function, variants)

    def cue(self, event, seconds, peak, *layers, room=0, speed=1, overlap=0,
            stereo=False, low=55, high=15500):
        """Score a complete effect including its release in seconds."""
        variants = len(definitions()[event]['sounds'])
        self.layers[event] = layers
        self.custom(event, partial(self.mix, seconds=seconds, peak=peak, layers=layers,
                                   room=room, speed=speed, overlap=overlap, stereo=stereo,
                                   low=low, high=high, variants=variants, label=event))

    def _slice(self, rng, index, part, limit, choices, salt):
        source = part.source
        if not isinstance(source, str):
            first = zlib.crc32(salt.encode('utf-8')) % len(source)
            source = source[(first + index) % len(source)]
        rate = _draw(rng, part.rate)
        if choices > 1 and not isinstance(part.rate, tuple):
            rate *= rng.uniform(.975, 1.025)
        original = self.read(source)
        start = samples(_draw(rng, part.offset))
        if part.duration is not None:
            limit = min(limit, samples(_draw(rng, part.duration)))
        end = start + max(1, int(np.ceil(limit * rate)))
        if start < 0 or start >= len(original) or limit <= 0:
            raise ValueError(f'Empty region of {source} in {salt}, starting at {start / SR:.3f}')
        audio = original[start:end]
        x = respeed(audio[::-1] if part.reverse else audio, rate)[:limit]
        if part.low or part.high:
            x = filter_track(x, part.low, part.high)
        edges(x, part.attack, part.release)
        pk, rms = levels(x)
        if pk <= 1e-9:
            raise ValueError(f'Silent region of {source} in {salt}')
        # Give attacks room. Don't let long, dense recordings mask short accents.
        x *= _draw(rng, part.gain) / max(pk, 3.7 * rms)
        if part.envelope is not None:
            when, gain = zip(*part.envelope)
            x *= np.interp(np.arange(len(x)) / SR, when, gain)
        return x

    def mix(self, rng, index, seconds, peak, *parts, room=0, speed=1, overlap=0,
            stereo=False, low=55, high=15500, variants=1, layers=None, label=''):
        """Mix ordered layers. speed is the in-game playback speed to compensate."""
        n = samples(seconds)
        dry = np.zeros((n, 2) if stereo else n)
        for i, part in enumerate(parts if layers is None else layers):
            start = samples(_draw(rng, part.at))
            if not 0 <= start < n:
                raise ValueError(f'Layer {i} outside {label or self.section} ({start / SR:g} s)')
            x = self._slice(rng, index, part, n - start, variants, f'{label}/{i}')
            if stereo:
                pan = np.clip(_draw(rng, part.pan), -1, 1)
                x = x[:, None] * np.sqrt([(1 - pan) / 2, (1 + pan) / 2])
            dry[start:start + len(x)] += x
        if room:
            dry += reflections(dry, room, self.impulse)
        out = filter_track(dry, low, high)
        if overlap:
            k = samples(overlap)
            if 2 * k > n:
                raise ValueError(f'Overlap greater than half the duration of {label}')
            fade = np.sin(np.linspace(0, np.pi / 2, k))
            if stereo:
                fade = fade[:, None]
            out[:k] *= fade
            out[-k:] *= fade[::-1]
        if speed != 1:
            out = respeed(out, 1. / speed)
        edges(out, .0007, .012)
        pk, rms = levels(out)
        if not 0 < pk < np.inf or not 0 < peak < 1:
            raise ValueError(f'Invalid signal for {label}')
        return out * (peak / max(pk, rms / .32))


@lru_cache(maxsize=128)
def _return(room, source):
    """The recorded decay of the space, minus the original direct sound."""
    recorded = _read(source)
    short = recorded[:max(samples(.045), samples(room))]
    impulse = filter_track(short, 135, 6550)
    t = np.arange(len(impulse)) / SR
    impulse *= np.clip((t - .012) / .01, 0, 1) * np.exp(-max(0, 5.7 / room - 2.2) * t)
    edges(impulse, 0, min(.08, room * .15))
    return impulse / np.linalg.norm(impulse)


def reflections(dry, room, source="rooms/chapel"):
    """Convolve behind the dry take, keeping words and attacks at the front."""
    from scipy.signal import oaconvolve

    impulse = _return(room, source)
    if dry.ndim > 1:
        impulse = impulse[:, None]
    wet = oaconvolve(dry, impulse, axes=0)[:len(dry)]
    dp, de = levels(dry)
    wp, we = levels(wet)
    depth = min(.31, .06 + room * .27)
    wet *= depth * min(dp / max(wp, 1e-9), 1.45 * de / max(we, 1e-9))
    return edges(wet, 0, min(.145, len(wet) / SR * .28))
