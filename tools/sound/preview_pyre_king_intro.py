#!/usr/bin/env python3
"""Mix the Pyre King intro's sounds on the scene's clock, for listening against a recording.

    py -3 tools/sound/preview_pyre_king_intro.py OUT.wav [--video SILENT.mp4 --out OUT.mp4]

Every cue sits on the tick the scene plays it, at the volume the game plays it: this mirrors
the schedule in client/PyreKingIntroSounds, which plays each cue at the listener, unplaced,
so the game hears this mix (bar the limiter, which only catches the loudest overlaps).
Change both together.
"""
from __future__ import annotations

import argparse
import json
import sys
from pathlib import Path

import numpy as np

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[1]
sys.path.insert(0, str(HERE))
import pyre_king_intro as cues  # noqa: E402
from synth import SR, rng_for  # noqa: E402

TRACK = ROOT / "src/main/resources/assets/elementalwands/cinematics/pyre_king_intro.json"
RATE = 20


def timeline():
    """(tick, cue, variant, gain, sync seconds into the file)."""
    track = json.loads(TRACK.read_text(encoding="utf-8"))
    b = track["beats"]
    out = [(0, "hall_bed", 0, 0.17, 0.0)]
    for i, t in enumerate(range(20, b["burn"], 46)):       # iron cooling in the dark, now and then a chain shifting
        if t in (112, 250):
            out.append((t, "chain_creak", i % 2, 0.16, 0.0))
        elif abs(t - b["pulse"]) > 10:
            out.append((t, "iron_tick", i % 4, 0.25, 0.0))
    out.append((b["pulse"], "shard_pulse", 0, 0.65, 0.4))
    for i, chain in enumerate(track["chains"]):
        out.append((chain["heat"], "chain_heat", i % 4, 0.18, 0.0))
        if not chain.get("sword"):
            out.append((chain["parts"], "chain_snap", i % 4, 0.22 + 0.05 * (i % 3), 0.0))
    assert abs((b["struck"] - b["fall"]) / RATE - cues.LAND) < 1e-9, "sword_fall's landing is off the struck beat"
    out.append((b["fall"], "sword_fall", 0, 0.95, 0.0))
    aw = b["awaken"]
    out += [(aw + 90, "armor_shift", 0, 0.26, 0.0), (aw + 102, "armor_shift", 1, 0.22, 0.0),
            (aw + 130, "stone_grind", 0, 0.33, 0.0), (aw + 130, "armor_shift", 2, 0.25, 0.0),
            (b["grasp"], "grip", 0, 0.33, 0.0),
            (b["ignite"], "blade_ignite", 0, 0.75, 0.0), (b["ignite"], "fire_bed", 0, 0.35, 0.0),
            (b["ignite"] + 14, "roar", 0, 0.62, 0.0)]
    fires = sorted(f[3] for f in track["fires"])
    first, last = fires[0], fires[-1]
    for t in sorted(set(fires)):
        if t % 3 == 0:                                       # PyreKingIntro sounds a catch on every third tick that lights one
            out.append((t, "brazier_catch", t % 4, 0.17 + 0.36 * (t - first) / (last - first), 0.0))
    out += [(b["rise"] + 8, "stone_grind", 1, 0.33, 0.0), (b["rise"] + 8, "armor_shift", 0, 0.22, 0.0),
            (aw + 386, "sword_tear", 0, 0.6, 0.0),
            (b["title"], "title_boom", 0, 0.8, 0.0),
            (aw + 412, "roar_long", 0, 0.78, 0.0),
            # The haul: a few big moments, no small chain, grip or armor cues.
            (b["throw"], "throw_swing", 0, 0.5, 0.0),
            (b["stuck"], "sword_stick", 0, 0.42, 0.0),
            (b["strain"] - 3, "chain_taut", 0, 0.45, 0.0),
            (b["launch"], "launch_whoosh", 0, 0.55, 0.0),
            (b["landed"], "land_slam", 0, 0.85, 0.0), (b["landed"] + 1, "plough_scrape", 0, 0.3, 0.0),
            (b["tear"], "sword_tear", 1, 0.5, 0.0)]
    return out, b["length"]


def limit(x: np.ndarray, ceiling: float = 0.89, block: int = 128, release: float = 0.15) -> np.ndarray:
    """Smooth peak limiter: per-block gain that drops at once and recovers slowly."""
    n = -(-len(x) // block)
    peaks = np.abs(np.pad(x, (0, n * block - len(x)))).reshape(n, block).max(axis=1)
    peaks = np.maximum(peaks, np.roll(peaks, -1))          # one block of lookahead
    want = np.minimum(1.0, ceiling / np.maximum(peaks, 1e-9))
    gain, g = np.empty(n), 1.0
    step = np.exp(-block / (release * SR))
    for i, w in enumerate(want):
        g = w if w < g else w + (g - w) * step
        gain[i] = g
    return x * np.interp(np.arange(len(x)), np.arange(n) * block + block / 2, gain)


def mix(seconds: float) -> np.ndarray:
    events, _ = timeline()
    out = np.zeros(int(seconds * SR))
    cache = {}
    for tick, cue, variant, gain, sync in events:
        if (cue, variant) not in cache:
            name = cues.PREFIX + cue
            cache[cue, variant] = cues.SOUNDS[name][0](rng_for(name, variant))
        audio = cache[cue, variant]
        at = int(round((tick / RATE - sync) * SR))
        end = min(len(out), at + len(audio))
        out[at:end] += gain * audio[:end - at]
    fade = int(0.4 * SR)
    out[-fade:] *= np.linspace(1, 0, fade)
    return limit(out)


def mux(video: Path, audio: np.ndarray, dst: Path) -> None:
    import av

    with av.open(str(video)) as src, av.open(str(dst), "w", options={"movflags": "faststart"}) as out:
        vin = src.streams.video[0]
        vout = out.add_stream_from_template(vin)
        aout = out.add_stream("aac", rate=SR, layout="stereo")
        aout.bit_rate = 192000
        for packet in src.demux(vin):
            if packet.dts is None:
                continue
            packet.stream = vout
            out.mux(packet)
        stereo = np.repeat(audio[None, :], 2, axis=0) if audio.ndim == 1 else audio.T
        stereo = stereo.astype(np.float32)
        chunk = 1024
        for i in range(0, stereo.shape[1], chunk):
            frame = av.AudioFrame.from_ndarray(np.ascontiguousarray(stereo[:, i:i + chunk]), format="fltp", layout="stereo")
            frame.sample_rate, frame.pts = SR, i
            for packet in aout.encode(frame):
                out.mux(packet)
        for packet in aout.encode(None):
            out.mux(packet)


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    parser.add_argument("wav", type=Path)
    parser.add_argument("--video", type=Path, help="silent recording of the intro, frame n at tick n")
    parser.add_argument("--out", type=Path, help="the recording with this mix under it")
    args = parser.parse_args()
    _, length = timeline()
    seconds = (length + 12) / RATE
    if args.video:
        import av
        with av.open(str(args.video)) as v:
            seconds = float(v.streams.video[0].frames) / RATE
    audio = mix(seconds)
    import soundfile as sf
    args.wav.parent.mkdir(parents=True, exist_ok=True)
    sf.write(args.wav, audio, SR, subtype="PCM_24")
    print(f"{args.wav}: {len(audio) / SR:.2f}s peak {np.max(np.abs(audio)):.3f}")
    if args.video and args.out:
        mux(args.video, audio, args.out)
        print(f"{args.out}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
