"""Balance Due. Four bars at 140 bpm, then both porch lights come on together."""
import numpy as np
from sound_io import SR, samples


def restore(rng, index):
    # A short original game score. All timbres are synthesized here.
    beat = 60 / 140
    mix = np.zeros(samples(9.46))

    def play(at, midi, beats, gain, voice):
        start = samples(at * beat)
        n = min(samples(beats * beat), len(mix) - start)
        t = np.arange(n) / SR
        phase = 2 * np.pi * 440 * 2 ** ((midi - 69) / 12) * t
        if voice == "mallet":
            wave = np.sin(phase) + .28 * np.sin(phase * 2.005) + .18 * np.sin(phase * 4.07) * np.exp(-18*t)
            wave *= np.exp(-4.6 * t / max(.78, beats))
        elif voice == "chip":
            # A rounded pulse, band limited even at the highest note.
            wave = sum(np.sin(phase*k) / k for k in (1, 3, 5, 7)) + .22*np.sin(phase*2)
            wave *= .48 + .52 * np.exp(-12*t)
        elif voice == "bass":
            wave = (np.sin(phase) + .3 * np.sin(phase*2) + .11 * np.sin(phase*3)) * np.exp(-3.5*t)
        elif voice == "kick":
            wave = np.sin(2*np.pi*(64*t + 2.9*(1-np.exp(-52*t)))) * np.exp(-21*t)
        else:
            wave = np.diff(rng.standard_normal(n+1)) * np.exp(-55*t)
        envelope = np.minimum(1, t/.004) * np.minimum(1, (n/SR-t)/.032)
        mix[start:start+n] += gain * envelope * wave

    # D, B minor, G major 7, A suspended resolving to A. Offbeat plucks echo the top line.
    harmony = [(38, [62, 66, 69, 74]), (35, [59, 62, 66, 71]),
               (31, [59, 62, 66, 67]), (33, [57, 62, 64, 69])]
    for bar, (root, chord) in enumerate(harmony):
        t = bar*4
        for offset, interval in ((0, 0), (1.5, 7), (2, 12), (3.5, 7)):
            play(t+offset, root+interval, .68 if offset % 1 == 0 else .37, .26, "bass")
        for step in range(16):
            if bar == 3 and step == 8:
                chord[1] = 61
            pitch = chord[(0, 2, 1, 3, 2, 1, 3, 1)[step % 8]]
            play(t + step/4, pitch, .46, .095 if step % 2 else .07, "chip")
            if step % 2 == 0:
                play(t + step/4, 0, .22, .055 if step % 4 == 2 else .025, "tick")
        for step in (0, 2, 3.5):
            play(t+step, 0, .52, .19, "kick")
        for step in (1, 3):
            play(t+step, 81, .22, .14, "mallet")
            play(t+step, 0, .3, .09, "tick")

    melody = [(0,74), (.5,78), (1,81), (1.75,78), (2.5,76), (3,74), (3.5,73),
              (4,71), (4.5,74), (5,78), (5.75,81), (6.5,83), (7.5,81),
              (8,79), (8.5,83), (9,86), (9.75,83), (10.5,81), (11,79), (11.5,78),
              (12,76), (12.5,74), (13,76), (13.5,81), (14.5,73), (15,76), (15.5,81)]
    for (at, pitch), (later, _) in zip(melody, melody[1:] + [(16, 86)]):
        play(at, pitch, later-at+.32, .31, "mallet")
        play(at, pitch-12, (later-at)*.83, .12, "chip")
    play(16, 38, 2.5, .35, "bass")
    play(16, 0, .55, .26, "kick")
    for i, pitch in enumerate((62, 69, 74, 78, 81, 86, 90)):
        play(16 + i*.09, pitch, 2.55-i*.08, .27 if i < 6 else .16, "mallet")

    # A two-note answer as the keeper returns to the counter.
    play(18, 81, 1.38, .19, "mallet")
    play(18.5, 86, 2.65, .22, "mallet")
    play(18.5, 74, 2.55, .18, "mallet")
    for offset, amount in ((.75, .13), (1.5, .065)):
        delay = samples(offset*beat)
        mix[delay:] += amount * mix[:-delay].copy()
    mix[-samples(.22):] *= np.linspace(1, 0, samples(.22))
    return .78 * np.tanh(mix * 1.1)


SOUNDS = {"world/counting_house/restore": (restore, 1)}
