"""Shared sample clock, deterministic variant seeds and audio file output.

Work at 44.1 kHz in floating point. Positional effects use mono and listener
mixes can use stereo. Recipes take a seeded generator for repeatable variants.
"""
from __future__ import annotations

import zlib
from pathlib import Path

import numpy as np

SR = 44100


def rng_for(name: str, variant: int = 0) -> np.random.Generator:
    return np.random.default_rng(zlib.crc32(f"{name}#{variant}".encode()))


def samples(seconds: float) -> int:
    return int(round(SR * seconds))


def write_ogg(path: Path, x: np.ndarray, *, compression_level: float = .20) -> None:
    import soundfile as sf

    path.parent.mkdir(parents=True, exist_ok=True)
    channels = 1 if x.ndim == 1 else x.shape[1]
    with sf.SoundFile(str(path), "w", SR, channels, format="OGG", subtype="VORBIS", compression_level=compression_level) as out:
        for start in range(0, len(x), 8192):
            out.write(x[start:start + 8192].astype(np.float32))


def write_wav(path: Path, x: np.ndarray) -> None:
    import wave

    path.parent.mkdir(parents=True, exist_ok=True)
    with wave.open(str(path), "wb") as out:
        out.setnchannels(1 if x.ndim == 1 else x.shape[1])
        out.setsampwidth(2)
        out.setframerate(SR)
        out.writeframes((np.clip(x, -1, 1) * 32767).astype("<i2").tobytes())
