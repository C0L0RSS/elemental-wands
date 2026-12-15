#!/usr/bin/env python3
"""Render the mod's field recordings and foley, or check the sound wiring.

    python3 tools/build_sounds.py                 rebuild every generated sound
    python3 tools/build_sounds.py meteor leap     rebuild sounds whose name contains a word
    python3 tools/build_sounds.py --wav DIR ...   also write WAV copies for listening
    python3 tools/build_sounds.py --check         verify sounds.json, ModSounds and the files agree
    python3 tools/build_sounds.py --audit         also decode and meter the installed files

--check needs NumPy. --audit adds soundfile, rendering needs soundfile >=0.13 and SciPy.
Ogg stream serial numbers change on every encode. Rebuild only sounds you changed.
"""
from __future__ import annotations

import argparse
from collections import Counter
import hashlib
import json
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
ASSETS = ROOT / "src/main/resources/assets/elementalwands"
MOD_SOUNDS = ROOT / "src/main/java/com/anton/elementalwands/registry/ModSounds.java"
sys.path.insert(0, str(Path(__file__).resolve().parent / "sound"))


def recipes() -> dict:
    import beyond
    import catacombs
    import counting_house
    import grove
    import hearth
    import midnight
    import quarry
    import summit

    bank = {}
    for module in (beyond, catacombs, counting_house, grove, hearth, midnight, quarry, summit):
        repeated = bank.keys() & module.SOUNDS.keys()
        if repeated:
            raise ValueError(f"Duplicate sound recipes in {module.__name__}: {sorted(repeated)}")
        bank.update(module.SOUNDS)
    return bank


def outputs(name: str, variants: int) -> list[str]:
    return [name] if variants == 1 else [f"{name}_{i}" for i in range(1, variants + 1)]


def build(words: list[str], wav_dir: Path | None) -> None:
    import numpy as np
    from sound_io import SR, rng_for, write_ogg, write_wav

    built = 0
    for name, (recipe, variants) in recipes().items():
        if words and not any(word in name for word in words):
            continue
        for index, out in enumerate(outputs(name, variants)):
            audio = recipe(rng_for(name, index), index)
            if not 0 < np.max(np.abs(audio), initial=0.) < 1:
                raise ValueError(f"{out}: silent, invalid or clipping render")
            write_ogg(ASSETS / "sounds" / f"{out}.ogg", audio, compression_level=.20)
            if wav_dir:
                write_wav(wav_dir / f"{out.replace('/', '_')}.wav", audio)
            rms = 20 * np.log10(np.sqrt(np.mean(audio ** 2)))
            print(f"{out}: {len(audio) / SR:.2f}s rms {rms:.1f} dBFS")
            built += 1
    print(f"built {built} files")


def read_manifest(path: Path, problems: list[str]) -> dict:
    """Report keys that the JSON decoder would silently overwrite."""
    def unique(entries):
        result = {}
        for key, value in entries:
            if key in result:
                problems.append(f"Duplicate key in {path}: {key}")
            result[key] = value
        return result

    return json.loads(path.read_text(encoding="utf-8"), object_pairs_hook=unique)


def check_sources(decode: bool) -> list[str]:
    """Each editable excerpt must have a recording credit and a cut range."""
    from foley import FOLEY
    from sound_io import SR

    problems = []
    expected = set()
    credits = {}
    for path in sorted(FOLEY.glob("*/sources.json")):
        data = read_manifest(path, problems)
        if data.get("license") != "CC0-1.0":
            problems.append(f"Check the source license in {path}")
        for key, source in data["recordings"].items():
            if credits.setdefault(key, source) != source:
                problems.append(f"{path}: inconsistent credit for recording {key}")
            if not (key.isdecimal() and source.get("artist") and source.get("title")
                    and re.fullmatch(rf"https://freesound\.org/people/[^/]+/sounds/{key}/", source.get("url", ""))):
                problems.append(f"{path}: incomplete credit for recording {key}")
        used = set()
        for name, (key, start, end) in data["excerpts"].items():
            if not re.fullmatch(r"[a-z0-9_]+", name):
                problems.append(f"{path}: invalid excerpt name {name!r}")
                continue
            clip = path.parent / (name + ".flac")
            expected.add(clip)
            used.add(str(key))
            if str(key) not in data["recordings"] or not 0 <= start < end:
                problems.append(f"{clip}: missing credit or invalid cut range")
            if decode and clip.is_file():
                import soundfile as sf
                try:
                    with sf.SoundFile(clip) as f:
                        if (f.format, f.samplerate, f.channels) != ("FLAC", SR, 1) or abs(len(f) / SR - (end - start)) > .08:
                            problems.append(f"{clip}: expected a mono {SR} Hz FLAC matching the credited cut")
                        frames = f.read()
                        if len(frames) != len(f) or not frames.any():
                            problems.append(f"{clip}: incomplete or silent excerpt")
                except (OSError, sf.LibsndfileError) as error:
                    problems.append(f"{clip}: cannot decode ({error})")
        for key in data["recordings"].keys() - used:
            problems.append(f"{path}: recording {key} has no excerpts")
    found = set(FOLEY.rglob("*.flac"))
    if not expected:
        problems.append(f"No source excerpts in {FOLEY}")
    problems += [f"Missing recording excerpt: {p}" for p in sorted(expected - found)]
    problems += [f"Uncredited recording excerpt: {p}" for p in sorted(found - expected)]
    return problems


def audit(files: set[str]) -> list[str]:
    """Meter what a fresh decode produces, including any overshoot from Vorbis."""
    import numpy as np
    import soundfile as sf
    from sound_io import SR

    problems = []
    total, loudest = 0, 0.
    recordings = {}
    for name in sorted(files):
        try:
            with sf.SoundFile(ASSETS / "sounds" / f"{name}.ogg") as source:
                if (source.format, source.subtype, source.samplerate) != ("OGG", "VORBIS", SR):
                    problems.append(f"{name}: expected {SR} Hz Ogg Vorbis")
                intro = name.startswith("cinematic/") and "_intro/" in name
                if source.channels != 1 and not (source.channels == 2 and intro):
                    problems.append(f"{name}: positional sounds must be mono")
                audio = source.read(dtype="float32")
                if len(audio) != len(source):
                    problems.append(f"{name}: truncated decode")
        except (OSError, sf.LibsndfileError) as error:
            problems.append(f"{name}: cannot decode ({error})")
            continue
        peak = np.max(np.abs(audio), initial=0.)
        if not 0 < peak < 1:
            problems.append(f"{name}: silent, invalid or clipping (peak {peak})")
        # The Vorbis stream serial changes across builds, even for identical takes.
        digest = hashlib.sha256(audio).digest()
        if digest in recordings:
            problems.append(f"{name}: identical decoded audio to {recordings[digest]}")
        recordings[digest] = name
        loudest = max(loudest, peak)
        total += len(audio)
    print(f"decoded {total / SR:.1f} seconds, highest sample peak {loudest:.4f}")
    return problems


def check(decode: bool = False) -> int:
    from foley import key_for

    problems = check_sources(decode)
    sounds = read_manifest(ASSETS / "sounds.json", problems)
    registrations = Counter(re.findall(r'register\("([^"]+)"\)', MOD_SOUNDS.read_text(encoding="utf-8")))
    registered = set(registrations)
    problems += [f"Duplicate registration: {e}" for e, n in registrations.items() if n > 1]
    problems += [f"ModSounds event without a sounds.json entry: {e}" for e in sorted(registered - set(sounds))]
    problems += [f"sounds.json entry without a ModSounds event: {e}" for e in sorted(set(sounds) - registered)]

    referenced = set()
    bank = recipes()
    for event, entry in sounds.items():
        base = key_for(event)
        ordered = []
        if not entry.get("sounds"):
            problems.append(f"{event} lists no sounds")
        for sound in entry.get("sounds", []):
            name = sound if isinstance(sound, str) else sound["name"]
            is_event = not isinstance(sound, str) and sound.get("type") == "event"
            if not name.startswith("elementalwands:") or is_event:
                problems.append(f"{event} must point directly to a mod audio file: {name}")
            else:
                ordered.append(name.split(":", 1)[1])
        referenced.update(ordered)
        if base not in bank:
            problems.append(f"Missing recipe for {event}")
        elif ordered != outputs(base, bank[base][1]):
            problems.append(f"{event}: wrong sound paths or take order: {ordered}")
    on_disk = {p.relative_to(ASSETS / "sounds").with_suffix("").as_posix()
               for p in (ASSETS / "sounds").rglob("*.ogg")} if (ASSETS / "sounds").exists() else set()
    problems += [f"sounds.json names a missing file: sounds/{n}.ogg" for n in sorted(referenced - on_disk)]
    problems += [f"file is not used by sounds.json: sounds/{n}.ogg" for n in sorted(on_disk - referenced)]

    generated = {out for name, (_, variants) in bank.items() for out in outputs(name, variants)}
    problems += [f"recipe output has not been built: sounds/{n}.ogg" for n in sorted(generated - on_disk)]
    problems += [f"file has no recipe: sounds/{n}.ogg" for n in sorted(on_disk - generated)]

    track = json.loads((ASSETS / "cinematics/guardian_intro.json").read_text(encoding="utf-8"))
    intro = "cinematic.guardian_intro."
    scored = {intro + cue["sound"] for cue in track["sounds"]}
    defined = {event for event in sounds if event.startswith(intro)}
    problems += [f"Guardian cue has no sound event: {e}" for e in sorted(scored - defined)]
    problems += [f"Guardian intro event has no cue: {e}" for e in sorted(defined - scored)]
    previous = -1
    direct = {}
    for cue in track["sounds"]:
        if not (0 <= cue["tick"] < track["beats"]["length"] and previous <= cue["tick"] and 0 < cue["volume"] <= 1):
            problems.append(f"Invalid Guardian sound cue: {cue}")
        previous = cue["tick"]
        if "gain" in cue or "pitch" in cue:
            gain, pitch = cue.get("gain", []), cue.get("pitch", [])
            # The game clamps pitch to 0.5-2 and volume to 1.
            if not (gain and len(gain) == len(pitch) and all(0 <= g <= 1 for g in gain)
                    and all(.5 <= f <= 2 for f in pitch)):
                problems.append(f"Guardian cue has a bad gain or pitch shape: {cue}")
        if "echo_of" in cue:
            source_volume = direct.get((cue["sound"], cue["echo_of"]), 0)
            if cue["echo_of"] >= cue["tick"] or cue["volume"] >= source_volume:
                problems.append(f"Guardian echo needs an earlier, louder take of the same sound: {cue}")
        else:
            direct[cue["sound"], cue["tick"]] = cue["volume"]

    lang = json.loads((ASSETS / "lang/en_us.json").read_text(encoding="utf-8"))
    for event, entry in sounds.items():
        key = entry.get("subtitle", "")
        if not key.startswith("subtitles.elementalwands.") or not lang.get(key, "").strip():
            problems.append(f"{event} subtitle has no en_us text: {key}")

    if decode:
        problems.extend(audit(on_disk))
    for problem in problems:
        print(problem)
    print(f"sound check: {len(sounds)} events, {len(on_disk)} files, {len(problems)} problems")
    return 1 if problems else 0


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    parser.add_argument("words", nargs="*", help="only build sounds whose name contains one of these")
    parser.add_argument("--wav", type=Path, help="also write WAV copies into this folder")
    parser.add_argument("--check", action="store_true", help="verify the wiring instead of building")
    parser.add_argument("--audit", action="store_true", help="check wiring plus decoded format and peaks")
    args = parser.parse_args()
    if args.check or args.audit:
        return check(args.audit)
    build(args.words, args.wav)
    return 0


if __name__ == "__main__":
    sys.exit(main())
