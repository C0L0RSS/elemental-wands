#!/usr/bin/env python3
"""Mix the Pyre King intro's installed Oggs on the scene's clock, for listening against a recording.

    python3 tools/sound/preview_pyre_king_intro.py OUT.wav [--video SILENT.mp4 --out OUT.mp4]
    python3 tools/sound/preview_pyre_king_intro.py OUT.wav --capture build/pyre-king-intro-smoke/pyre-king-intro-cues.tsv

Every cue sits on the tick the scene plays it, at the volume the game plays it: this mirrors
the schedule in client/PyreKingIntroSounds, which plays each cue at the listener, unplaced,
using the same levels. This mix cycles through the takes. The live mix chooses
random takes. Use --capture for the exact choices and video timing of a native test.
Change both schedules together.
"""
from __future__ import annotations

import argparse
import csv
import json
import sys
from pathlib import Path

import numpy as np
import soundfile as sf

from sound_io import SR, samples

ASSETS = Path(__file__).resolve().parents[2] / "src/main/resources/assets/elementalwands"
TRACK = ASSETS / "cinematics/pyre_king_intro.json"
RATE = 20


def timeline():
    """(tick, cue, variant, gain, sync seconds into the file)."""
    track = json.loads(TRACK.read_text(encoding="utf-8"))
    b = track["beats"]
    out = [(0, "hall_bed", 0, 0.17, 0.0)]
    for i, t in enumerate(range(20, b["burn"], 46)):       # iron cooling in the dark, now and then a chain shifting
        if i in (2, 5):
            out.append((t, "chain_creak", i % 2, 0.16, 0.0))
        elif abs(t - b["pulse"]) > 10:
            out.append((t, "iron_tick", i % 4, 0.25, 0.0))
    out.append((b["pulse"], "shard_pulse", 0, 0.65, 0.4))
    for i, chain in enumerate(track["chains"]):
        out.append((chain["heat"], "chain_heat", i % 4, 0.18, 0.0))
        if not chain.get("sword"):
            out.append((chain["parts"], "chain_snap", i % 4, 0.22 + 0.05 * (i % 3), 0.0))
    assert abs((b["struck"] - b["fall"]) / RATE - 1.4) < 1e-9, "sword_fall's landing is off the struck beat"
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
            out.append((t, "brazier_catch", t % 4, 0.17 + 0.36 * (t - first) / max(1, last - first), 0.0))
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


def score(assets, take, capture):
    events, _ = timeline()
    events.sort(key=lambda cue: cue[0] - round(RATE * cue[4]))
    definitions = json.loads((assets / "sounds.json").read_text(encoding="utf-8"))
    if capture is not None:
        with capture.open(encoding="utf-8", newline="") as f:
            rows = list(csv.DictReader(f, delimiter="\t"))
        if [row["event"] for row in rows] != [event[1] for event in events]:
            raise ValueError("The capture does not match the Pyre King score. Record it again.")
    previous = 0
    for i, (tick, cue, variant, gain, sync) in enumerate(events):
        sounds = definitions["cinematic.pyre_king_intro." + cue]["sounds"]
        choices = [item if isinstance(item, str) else item["name"] for item in sounds]
        if capture is None:
            yield tick - round(RATE * sync), choices[(variant + take) % len(choices)], gain
        else:
            row = rows[i]
            frame = int(row["frame"])
            if frame < previous or row["file"] not in choices or abs(float(row["volume"]) - gain) > .001:
                raise ValueError(f"Unexpected take for {cue}: {row}")
            previous = frame
            yield frame, row["file"], float(row["volume"])


def mix(seconds: float, take: int = 0, assets: Path = ASSETS, capture: Path | None = None) -> np.ndarray:
    """Use the real Vorbis files and preserve stereo cues at the listener."""
    out = np.zeros((samples(seconds), 2))
    cache = {}
    for tick, key, gain in score(assets, take, capture):
        if key not in cache:
            namespace, name = key.split(":", 1)
            if namespace != "elementalwands":
                raise ValueError(f"External sound in the Pyre King intro: {key}")
            audio, rate = sf.read(assets / "sounds" / (name + ".ogg"), always_2d=True)
            if rate != SR or audio.shape[1] not in (1, 2):
                raise ValueError(f"Invalid format for {key}")
            if audio.shape[1] == 1:
                audio /= np.sqrt(2)
            cache[key] = audio
        audio = cache[key]
        at = samples(tick / RATE)
        if at >= len(out):
            continue
        count = min(len(out) - at, len(audio))
        out[at:at + count] += gain * audio[:count]
    fade = min(len(out), samples(.4))
    out[-fade:] *= np.linspace(1, 0, fade)[:, None]
    if not 0 < np.max(np.abs(out)) < 1:
        raise ValueError("Silent or clipping mix. Check the loudest overlapping cues.")
    return out


def mux(video: Path, audio: np.ndarray, dst: Path) -> None:
    import av

    with av.open(str(video)) as src, av.open(str(dst), "w", options={"movflags": "faststart"}) as out:
        vin = src.streams.video[0]
        vout = out.add_stream_from_template(vin)
        aout = out.add_stream("aac", rate=SR, layout="stereo")
        aout.codec_context.bit_rate = 192000
        for packet in src.demux(vin):
            if packet.dts is None:
                continue
            packet.stream = vout
            out.mux(packet)
        stereo = audio.T.astype(np.float32)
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
    parser.add_argument("--video", type=Path, help="silent recording of the intro on its 20 Hz clock")
    parser.add_argument("--out", type=Path, help="the recording with this mix under it")
    source = parser.add_mutually_exclusive_group()
    source.add_argument("--take", type=int, default=0, help="offset into the alternate performances")
    source.add_argument("--capture", type=Path, help="cue log from a muted Pyre King intro recording")
    args = parser.parse_args()
    _, length = timeline()
    seconds = (length + 12) / RATE
    if args.video:
        import av
        with av.open(str(args.video)) as v:
            stream = v.streams.video[0]
            seconds = float(stream.duration * stream.time_base)
    audio = mix(seconds, args.take, capture=args.capture)
    args.wav.parent.mkdir(parents=True, exist_ok=True)
    sf.write(args.wav, audio, SR, subtype="PCM_24")
    print(f"{args.wav}: {len(audio) / SR:.2f}s peak {np.max(np.abs(audio)):.3f}")
    if args.video and args.out:
        mux(args.video, audio, args.out)
        print(f"{args.out}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
