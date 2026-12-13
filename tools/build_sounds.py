#!/usr/bin/env python3
"""Generate the mod's synthesized sound effects, or check the sound wiring.

    python3 tools/build_sounds.py                 rebuild every generated sound
    python3 tools/build_sounds.py meteor leap     rebuild sounds whose name contains a word
    python3 tools/build_sounds.py --wav DIR ...   also write WAV copies for listening
    python3 tools/build_sounds.py --check         verify sounds.json, ModSounds and the files agree
    python3 tools/build_sounds.py --audit         also decode and meter the installed files

Building and --audit need numpy and soundfile >=0.13. Ogg files differ byte-for-byte on every
encode, so rebuild only the sounds you changed. --check uses numpy to load the recipes.
"""
from __future__ import annotations

import argparse
from collections import Counter
import json
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
ASSETS = ROOT / "src/main/resources/assets/elementalwands"
MOD_SOUNDS = ROOT / "src/main/java/com/anton/elementalwands/registry/ModSounds.java"
sys.path.insert(0, str(Path(__file__).resolve().parent / "sound"))


def recipes() -> dict:
    import cinematics
    import encounters
    import greed
    import guardian_intro
    import pyre_king_intro
    import wands
    import world

    bank = {}
    for module in (wands, encounters, greed, world, cinematics, guardian_intro, pyre_king_intro):
        repeated = bank.keys() & module.SOUNDS.keys()
        if repeated:
            raise ValueError(f"Duplicate sound recipes in {module.__name__}: {sorted(repeated)}")
        bank.update(module.SOUNDS)
    return bank


def outputs(name: str, variants: int) -> list[str]:
    return [name] if variants == 1 else [f"{name}_{i}" for i in range(1, variants + 1)]


def build(words: list[str], wav_dir: Path | None) -> None:
    import numpy as np
    from synth import SR, rng_for, write_ogg, write_wav

    built = 0
    for name, (recipe, variants) in recipes().items():
        if words and not any(word in name for word in words):
            continue
        for index, out in enumerate(outputs(name, variants)):
            audio = recipe(rng_for(name, index))
            # Keep the nave's quiet tails and short attacks at high Vorbis quality.
            compression = .24
            if name.startswith("cinematic/guardian_intro/") and "/zombie_" not in name:
                compression = .06
            elif name.startswith("cinematic/pyre_king_intro/"):
                compression = None
            write_ogg(ASSETS / "sounds" / f"{out}.ogg", audio, compression_level=compression)
            if wav_dir:
                write_wav(wav_dir / f"{out.replace('/', '_')}.wav", audio)
            rms = 20 * np.log10(np.sqrt(np.mean(audio ** 2)))
            print(f"{out}: {len(audio) / SR:.2f}s rms {rms:.1f} dBFS")
            built += 1
    print(f"built {built} files")


def audit(files: set[str]) -> list[str]:
    """Meter what a fresh decode produces, including any overshoot from Vorbis."""
    import numpy as np
    import soundfile as sf
    from synth import SR

    problems = []
    total, loudest = 0, 0.
    for name in sorted(files):
        try:
            with sf.SoundFile(ASSETS / "sounds" / f"{name}.ogg") as source:
                if (source.format, source.subtype, source.samplerate) != ("OGG", "VORBIS", SR):
                    problems.append(f"{name}: expected {SR} Hz Ogg Vorbis")
                intro = name.startswith("cinematic/") and "_intro/" in name
                if source.channels != 1 and not (source.channels == 2 and intro):
                    problems.append(f"{name}: positional sounds must be mono")
                audio = source.read(dtype="float32")
        except (OSError, sf.LibsndfileError) as error:
            problems.append(f"{name}: cannot decode ({error})")
            continue
        peak = np.max(np.abs(audio), initial=0.)
        if not 0 < peak < 1:
            problems.append(f"{name}: silent, invalid or clipping (peak {peak})")
        loudest = max(loudest, peak)
        total += len(audio)
    print(f"decoded {total / SR:.1f} seconds, highest sample peak {loudest:.4f}")
    return problems


def check(decode: bool = False) -> int:
    problems = []
    def unique(entries):
        result = {}
        for key, value in entries:
            if key in result:
                problems.append(f"Duplicate key in sounds.json: {key}")
            result[key] = value
        return result

    sounds = json.loads((ASSETS / "sounds.json").read_text(encoding="utf-8"), object_pairs_hook=unique)
    registrations = Counter(re.findall(r'register\("([^"]+)"\)', MOD_SOUNDS.read_text(encoding="utf-8")))
    registered = set(registrations)
    problems += [f"Duplicate registration: {e}" for e, n in registrations.items() if n > 1]
    problems += [f"ModSounds event without a sounds.json entry: {e}" for e in sorted(registered - set(sounds))]
    problems += [f"sounds.json entry without a ModSounds event: {e}" for e in sorted(set(sounds) - registered)]

    referenced = set()
    for event, entry in sounds.items():
        if not entry.get("sounds"):
            problems.append(f"{event} lists no sounds")
        for sound in entry.get("sounds", []):
            name = sound if isinstance(sound, str) else sound["name"]
            is_event = not isinstance(sound, str) and sound.get("type") == "event"
            if not name.startswith("elementalwands:") or is_event:
                problems.append(f"{event} must point directly to a mod audio file: {name}")
            else:
                referenced.add(name.split(":", 1)[1])
    on_disk = {p.relative_to(ASSETS / "sounds").with_suffix("").as_posix()
               for p in (ASSETS / "sounds").rglob("*.ogg")} if (ASSETS / "sounds").exists() else set()
    problems += [f"sounds.json names a missing file: sounds/{n}.ogg" for n in sorted(referenced - on_disk)]
    problems += [f"file is not used by sounds.json: sounds/{n}.ogg" for n in sorted(on_disk - referenced)]

    generated = {out for name, (_, variants) in recipes().items() for out in outputs(name, variants)}
    problems += [f"recipe output has not been built: sounds/{n}.ogg" for n in sorted(generated - on_disk)]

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
