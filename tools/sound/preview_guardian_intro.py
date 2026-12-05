#!/usr/bin/env python3
"""Render the Guardian intro from its installed Oggs, Minecraft assets, and camera score.

    python3 tools/sound/preview_guardian_intro.py OUT.wav
    python3 tools/sound/preview_guardian_intro.py OUT.wav --capture build/nave-client-smoke/guardian-intro-cues.tsv
    python3 tools/sound/preview_guardian_intro.py OUT.wav --capture CUES.tsv --video NAVE.mp4 --out OUT.mp4

The plain mix cycles through the game's variants. A native recording's cue log
supplies the actual selected resources and the frames where Minecraft played them.
A shaped cue (the thrown zombie's flyby) follows its per-tick gain and pitch as the game does.
"""
import argparse
import csv
import json
from collections import Counter
from pathlib import Path

import numpy as np
import soundfile as sf

from synth import SR, samples

ASSETS = Path(__file__).resolve().parents[2] / "src/main/resources/assets/elementalwands"
DEFAULT_CACHE = Path.home() / ".lunarclient/shared/assets"


def score(track, minecraft_events):
    definitions = json.loads((ASSETS / "sounds.json").read_text())
    counts = Counter()
    takes = {}
    for cue in track["sounds"]:
        name = cue["sound"]
        if "echo_of" in cue:
            yield cue["tick"], takes[name, cue["echo_of"]], cue["volume"], cue
            continue
        choices = definitions["cinematic.guardian_intro." + name]["sounds"]
        entry = choices[counts[name] % len(choices)]
        if isinstance(entry, dict) and entry.get("type") == "event":
            event = entry["name"].removeprefix("minecraft:")
            variants = minecraft_events[event]["sounds"]
            entry = variants[counts[name] % len(variants)]
        counts[name] += 1
        sound = entry if isinstance(entry, str) else entry["name"]
        sound = sound if ":" in sound else "minecraft:" + sound
        takes[name, cue["tick"]] = sound
        yield cue["tick"], sound, cue["volume"], cue


def shaped(audio, cue):
    """A take as the game plays a shaped cue: the pitch steps each tick (resampling, so the take
    also speeds up and slows down) and the gain glides from tick to tick, holding its last value."""
    tick = samples(1 / 20)
    pitch, gain = np.asarray(cue["pitch"]), np.asarray(cue["gain"])
    longest = int(len(audio) / pitch.min()) + 1
    rate = pitch[np.minimum(np.arange(longest) // tick, len(pitch) - 1)]
    position = np.concatenate([[0], np.cumsum(rate)[:-1]])
    position = position[position < len(audio) - 1]
    out = np.column_stack([np.interp(position, np.arange(len(audio)), ch) for ch in audio.T])
    return out * np.interp(np.arange(len(out)) / tick, np.arange(len(gain)), gain)[:, None]


def main():
    parser = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    parser.add_argument("wav", type=Path)
    parser.add_argument("--capture", type=Path, help="cue log from the nave client recording")
    parser.add_argument("--video", type=Path, help="20 fps game recording to put this mix under")
    parser.add_argument("--out", type=Path, help="finished MP4 with stereo audio")
    parser.add_argument("--minecraft-assets", type=Path, default=DEFAULT_CACHE,
                        help="Minecraft 1.21.10 assets folder with indexes/27.json and objects/")
    args = parser.parse_args()
    if bool(args.video) != bool(args.out):
        parser.error("--video and --out must be used together")
    index_path = args.minecraft_assets / "indexes/27.json"
    if not index_path.is_file():
        parser.error(f"Missing {index_path}. Point --minecraft-assets at your Minecraft 1.21.10 assets folder.")
    index = json.loads(index_path.read_text())["objects"]

    def minecraft_file(key):
        digest = index[key]["hash"]
        return args.minecraft_assets / "objects" / digest[:2] / digest

    track = json.loads((ASSETS / "cinematics/guardian_intro.json").read_text())
    if args.capture:
        with args.capture.open(encoding="utf-8", newline="") as f:
            rows = list(csv.DictReader(f, delimiter="\t"))
        if [row["event"] for row in rows] != [cue["sound"] for cue in track["sounds"]]:
            parser.error("The cue log does not follow the current score; record it again.")
        cues = [(int(row["frame"]) - 1, row["file"], float(row["volume"]), cue) for row, cue in zip(rows, track["sounds"])]
    else:
        minecraft_events = json.loads(minecraft_file("minecraft/sounds.json").read_text())
        cues = list(score(track, minecraft_events))

    end = cues[0][0] + track["beats"]["length"]
    release = 10 if args.capture else 0
    duration = (end + release) / 20
    if args.video:
        import av
        with av.open(str(args.video)) as video:
            stream = video.streams.video[0]
            if stream.average_rate != 20:
                parser.error(f"Expected one video frame per game tick (20 fps), got {stream.average_rate}")
            duration = float(stream.duration * stream.time_base)
    mix = np.zeros((samples(duration), 2))
    for tick, sound, volume, cue in cues:
        namespace, name = sound.split(":", 1)
        if namespace == "minecraft":
            path = minecraft_file(f"minecraft/sounds/{name}.ogg")
        elif namespace == "elementalwands":
            path = ASSETS / "sounds" / (name + ".ogg")
        else:
            raise ValueError(f"Unknown sound namespace in {sound}")
        audio, rate = sf.read(path, always_2d=True)
        if audio.shape[1] not in (1, 2) or rate != SR:
            raise ValueError(f"{sound} must be mono or stereo at {SR} Hz")
        if audio.shape[1] == 1:
            audio /= np.sqrt(2)  # A mono listener-relative sound is centered between the speakers.
        if "gain" in cue:
            audio, volume = shaped(audio, cue), cue["volume"]  # a logged volume is only its first tick's
        start = samples(tick / 20)
        if not 0 <= start < len(mix):
            raise ValueError(f"{sound} at tick {tick} falls outside the recording")
        count = min(len(audio), len(mix) - start)
        mix[start:start + count] += volume * audio[:count]
    fade = samples(release / 20 if release else .025)
    mix[-fade:] *= np.linspace(1, 0, fade)[:, None]
    peak = np.max(np.abs(mix))
    if peak >= 1:
        raise ValueError(f"Mix clips at {peak:.3f}. Lower the overlapping cues in the scene score.")
    args.wav.parent.mkdir(parents=True, exist_ok=True)
    sf.write(args.wav, mix, SR, subtype="PCM_24")
    print(f"{args.wav}: {len(cues)} cues, {len(mix) / SR:.2f} s, peak {20 * np.log10(peak):.1f} dBFS")
    if args.video:
        from preview_pyre_king_intro import mux
        args.out.parent.mkdir(parents=True, exist_ok=True)
        mux(args.video, mix, args.out)
        print(args.out)


if __name__ == "__main__":
    main()
