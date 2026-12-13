#!/usr/bin/env python3
"""Render the crypt, summit and End scores exported by the muted client.

    ./gradlew -I tools/audio_client_smoke.init.gradle runClient
    python3 tools/sound/preview_scenes.py .local-previews/audio
    python3 tools/sound/preview_scenes.py .local-previews/audio --scene summitwind --take 1

A stereo listening approximation. Use the camera position at the start of
a summit cue and the middle of its pitch range. A world may add ambience,
loading delays, the gong tail or the crypt's individual brazier ignitions.
"""
from __future__ import annotations

import argparse
import csv
import json
from collections import Counter
from pathlib import Path

import numpy as np
import soundfile as sf

from sound_io import SR, samples

ROOT = Path(__file__).resolve().parents[2]
ASSETS = ROOT / 'src/main/resources/assets/elementalwands'
SHEETS = ROOT / 'build/audio-client-smoke'
SCENES = ('crypt', 'end', 'end-short', 'summit', 'summitfire', 'summitwind',
          'summitnature', 'summitstone', 'summitspace')


def sheet(name: str) -> list[dict]:
    with (SHEETS / f'{name}.tsv').open(encoding='utf-8', newline='') as f:
        return list(csv.DictReader(f, delimiter='\t'))


def render(name: str, events: dict, take: int) -> np.ndarray:
    cues = sheet(name)
    mix = np.zeros((samples(int(cues[0]['length']) / 20), 2))
    if name.startswith('summit'):
        cues.extend(sheet(name + '-spatial'))
    counts = Counter()
    for cue in sorted(cues, key=lambda row: int(row['tick'])):
        event = cue['event']
        choices = events[event]['sounds']
        item = choices[(take + counts[event]) % len(choices)]
        counts[event] += 1
        key = item if isinstance(item, str) else item['name']
        path = ASSETS / 'sounds' / (key.removeprefix('elementalwands:') + '.ogg')
        audio, rate = sf.read(path, always_2d=True)
        if rate != SR:
            raise ValueError(f'Unexpected sample rate for {path}')
        if audio.shape[1] == 1:
            pitch = float(cue.get('pitch', 1))
            mono = audio[:, 0]
            if pitch != 1:
                mono = np.interp(np.arange(0, len(mono), pitch), np.arange(len(mono)), mono)
            pan = np.clip(float(cue.get('pan', 0)), -1, 1)
            audio = mono[:, None] * np.sqrt(np.array([1 - pan, 1 + pan]) / 2)
        start = samples(int(cue['tick']) / 20)
        n = min(len(mix) - start, len(audio))
        mix[start:start + n] += float(cue['volume']) * audio[:n]
    peak = np.max(np.abs(mix))
    if not 0 < peak < 1:
        raise ValueError(f'{name} is silent or clips at {peak:.3f}. Check the overlapping cues.')
    print(f'{name}: {len(cues)} cues, {len(mix) / SR:.2f} s, peak {20 * np.log10(peak):.1f} dBFS')
    return mix


def main():
    parser = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    parser.add_argument('directory', type=Path)
    parser.add_argument('--scene', choices=SCENES, help='render just this edit')
    parser.add_argument('--take', type=int, default=0, help='first variant index, wrapping on repeats')
    args = parser.parse_args()
    if not (SHEETS / 'AUDIO_PASSED.txt').exists():
        parser.error('Run the audio_client_smoke fixture to export the current cue sheets first.')
    events = json.loads((ASSETS / 'sounds.json').read_text(encoding='utf-8'))
    args.directory.mkdir(exist_ok=True, parents=True)
    for name in ([args.scene] if args.scene else SCENES):
        sf.write(args.directory / f'{name}.wav', render(name, events, args.take), SR, subtype='PCM_24')


if __name__ == '__main__':
    main()
