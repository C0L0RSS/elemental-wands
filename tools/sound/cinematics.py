"""Camera-clock music and foley. Stereo only for listener-relative cues.

Durations are measured against IntroScores in ticks at 20 Hz. Let air fall
away before a hard cut, give each reveal a distinct interval and leave the
last part of the hand-back clear for combat.
"""
import numpy as np

from instruments import (air, bell, bolt, bone, caw, chain, chime, chip, choir, cry, current,
                         debris, draw, flame, grit, groan, heart, ink, lift, rift, roar,
                         rock, rush, rustle, slide, sparks, steam, tear, thunder, wail, weight,
                         whisper, window, wing, wood)
from pyre_king_intro import drift, shaped
from score import cue, path
from synth import SR, clock, curve, place, samples, sweep, unit

SOUNDS = {}


def score(scene, entries):
    for moment, recipe in entries.items():
        SOUNDS[path('cinematic.' + scene + '.' + moment)] = recipe


def bowed(r, d, hz):
    """Bowed choir of three slightly out of tune strings with independent bow pressure."""
    t = clock(d)
    x = np.zeros_like(t)
    for offset in (-.46, 0, .51):
        f = (hz + offset) * (1 + .0023 * drift(r, d, 3) + .0019 * np.sin(29 * t + r.uniform(0, 6)))
        voice = sum(sweep(f * n, r.uniform(0, 6)) / n ** 1.27 for n in range(1, 8))
        x += voice * (1 + .31 * drift(r, d, 1.7))
    bow = shaped(r, d, [(hz * 2, 13, 1), (hz * 4, 24, .63), (hz * 7, 42, .43)])
    return (.8 * unit(x) + .35 * unit(bow)) * window(d, min(.58, d * .37), d * .51)


def music(d, level, root, notes, envelope, *, toll=0, wind=1):
    """Notes are (entry, length, semitones above root, gain, stereo position)."""
    def arrange(r):
        t = clock(d)
        mid = shaped(r, d, [(87*wind, 31*wind, 1), (224*wind, 73*wind, .51), (685*wind, 190*wind, .23)])
        mid *= 1 + .34 * drift(r, d, .83)
        sides = []
        for _ in range(2):
            airfield = shaped(r, d, [(root*3, 7, 1), (root*6, 12, .69), (root*9, 52, .36)])
            sides.append(.29 * unit(airfield) + .5 * unit(mid))
        bed = np.column_stack(sides)
        for at, length, step, gain, pan in notes:
            i = samples(at)
            n = min(samples(length), len(t) - i)
            note = bowed(r, n / SR, root * 2 ** (step / 12))
            bed[i:i+n] += gain * note[:, None] * np.sqrt([1 - pan, 1 + pan])
        bed *= curve(d, envelope)[:, None]
        if toll:
            hit = .65 * unit(bell(r, d, toll)) + .85 * place(d, (0, 1, weight(r, 1.5, .92)))
            bed += hit[:, None]
        bed *= window(d, .002 if toll else .29, min(1.12, d/4))[:, None]
        return level * unit(np.tanh(1.2 * unit(bed)))
    return arrange, 1


score('guardian_intro', {
    'zombie_step': cue(.28, .58, (grit, .95, .74), (rock, 1.37, .62), (rustle, .77, .47, .037), variants=4, room=0),
    'zombie_groan': cue(1.21, .59, (groan, 109, 1), (whisper, .71, .25), (tear, .43, .13), variants=3, room=0),
    'zombie_hurt': cue(.49, .72, (cry, 133, 1), (rustle, .69, .36), (weight, 1.76, .38), variants=2, room=0),
})

score('necromancer_intro', {
    # At 3.6 s the staff takes over. Duck under the extraction at 5.2 and die before the slam.
    'begin_mood': music(13.58, .36, 65.41, [(0, 5, 0, .7, 0), (1.4, 4, 7, .41, -.35),
        (3, 3.1, 13, .35, .48), (5.3, 7, 0, .68, 0), (7.4, 5, 12, .42, .28),
        (9.8, 3.67, 18, .43, -.49), (11, 2.5, 19, .38, .51)],
        [(0, .34), (3, .74), (4.92, 1), (5.17, .04), (7, .62), (9, .47), (12.92, 1), (13.58, 0)]),
    'victim_groan': cue(1.06, .49, (groan, 124, 1), (rustle, .58, .29), room=.72, variants=2),
    'arch_cry': cue(.54, .53, (cry, 151, 1), (tear, .68, .36), room=.65),
    'arch_soul': cue(.89, .44, (draw, 196, .62), (whisper, 1.2, .9), room=.63),
    'pull_staff': cue(1.52, .61, (wood, .78, .65), (draw, 111, .77), (current, 98, .6), (chain, .7, .26)),
    'pull_cry': cue(.74, .58, (groan, 164, .93), (cry, 117, .48), room=.55),
    'pull_shriek': cue(1.45, .49, (wail, 326, .8), (lift, 1.8, .67), room=.48),
    'rip_death': cue(.81, .57, (cry, 122, .87), (tear, .69, .78), (weight, .99, .81)),
    'rip_shriek': cue(1.43, .41, (wail, 253, 1), (whisper, 1.2, .58), room=1.2),
    'rip_soul': cue(2.14, .62, (rift, 196, .83), (air, 1.31, .67), (draw, 132, .69, .66), room=.76),
    'crumble_rattle': cue(.78, .46, (bone, .87, 1), (bone, 1.25, .7, .13), room=.61),
    'crumble_bones': cue(1.23, .47, (grit, .94, .69), (bone, .59, .88, .21), (debris, 1.34, .41, .1)),
    'soul_arrive_flare': cue(1.18, .61, (weight, .96, .87), (flame, 1.21, .81), (sparks, 1.1, .45), room=1.1),
    'soul_arrive_charge': cue(1.29, .49, (chime, 392, .61), (current, 98, .74), (lift, .71, .67), room=.83),
    'eyes_ignite': cue(1.38, .53, (flame, .86, .96), (choir, 65.41, .63), (chime, 523, .33), room=.86),
    'eyes_heartbeat': cue(1.33, .67, (heart, .94, 1), (heart, .83, .68, .71), room=.58),
    'turn_robe': cue(.96, .53, (rustle, .49, .88), (rush, .74, .91), (bone, .8, .31, .12)),
    'level_roar': cue(1.58, .65, (roar, 77, 1), (wail, 169, .38), (thunder, .88, .43), room=.78),
    'slam_impact': cue(1.54, .78, (wood, .54, .74), (rock, .79, .87), (weight, .86, 1), (debris, .82, .48, .11), room=1.38),
    'slam_flare': cue(.81, .49, (bolt, .64, .58), (rush, 1, .75), (sparks, 1.28, .47)),
    'slam_fire': cue(1.19, .45, (flame, .87, 1), (air, .7, .72), (whisper, .82, .47)),
    'brazier_ignite': cue(.48, .27, (flame, 1.42, 1), (sparks, 1.28, .6), variants=3),
    'title': music(4.44, .49, 65.41, [(0, 4.4, 0, 1, 0), (0, 3.9, 7, .68, -.41),
        (.28, 3.96, 15, .66, .36), (.37, 1.81, 25, .39, -.48), (1.73, 2.49, 24, .43, .37)],
        [(0, .28), (.89, .78), (2.01, 1), (4.44, 0)], toll=130.81),
})

def cloud_wind(r):
    """Free-running air while the camera clock waits for the summit to load."""
    # FFT-filtered noise and modulation are periodic. Move the seam to a
    # quiet zero crossing in both channels before the Vorbis encode.
    d = 12
    low = shaped(r, d, [(74, 17, .54), (156, 44, 1), (362, 81, .37)])
    low *= 1 + .31 * drift(r, d, .64)
    gale = shaped(r, d, [(247, 8, 1), (491, 16, .58), (759, 36, .31)])
    gale *= .21 + .14 * drift(r, d, .37)
    sides = []
    for _ in range(2):
        spray = shaped(r, d, [(526, 136, 1), (1120, 285, .59), (2620, 470, .18)])
        sides.append(low + gale + (.42 + .23 * drift(r, d, 1.5)) * spray)
    wind = .33 * unit(np.tanh(.29 * np.column_stack(sides)))
    seam = np.argmin(np.sum(wind ** 2 + np.roll(wind, 1, axis=0) ** 2, axis=1))
    return np.roll(wind, -seam, axis=0)


score('storm_roc_intro', {
    'aerie': music(13.08, .37, 82.41, [(0, 5, 7, .42, -.39), (1.19, 6.81, 0, .66, 0),
        (5, 5.96, 14, .37, .43), (8, 5, 7, .66, -.46), (10, 3, 19, .47, .3)],
        [(0, .4), (3.58, 1), (4.17, .38), (8.42, .71), (10.94, .36), (12.6, 1), (13.08, 0)], wind=1.65),
    'storm_bed': music(12.06, .36, 82.41, [(0, 6, 0, .67, 0), (0, 8, 7, .44, .32),
        (2, 5, 14, .57, -.49), (6, 6, 0, .73, 0), (7, 4.8, 12, .51, .48)],
        [(0, .9), (4, .58), (6.14, .37), (8.4, 1), (11, .68), (12.06, 0)], wind=1.34),
    'cloud_wind': (cloud_wind, 1),
    'wind': cue(1.76, .45, (air, 1.36, 1), (lift, .8, .78), (rustle, .54, .18), variants=3, room=.46),
    'caw': cue(1.34, .65, (caw, 264, 1), (air, .93, .53), (weight, 1.3, .29), room=1.14),
    'wingbeat': cue(1.02, .59, (wing, .8, 1), (rustle, .49, .4), (air, .76, .67, .089), variants=3, room=.47),
    'snatch': cue(.78, .69, (weight, 1.19, .89), (wood, .73, .64), (tear, .68, .66), (wing, 1.21, .75)),
    'scream': cue(1.73, .64, (caw, 381, .95), (roar, 97, .54), (bolt, .92, .26, .12), variants=2, room=1.23),
    'thunder': cue(2.31, .44, (bolt, .61, .62), (thunder, .84, 1), (weight, .9, .59, .052),
                   (thunder, .71, .44, .46), room=.82, variants=4),
    'crackle': cue(.39, .43, (bolt, 1.24, .91), (sparks, 1, .62), variants=4),
    'struggle': cue(.91, .48, (rustle, .63, .8), (tear, .77, .5), (wood, .91, .45, .18), (rush, 1, .67)),
    'wand_strike': cue(.94, .71, (wood, .84, .81), (bolt, 1, .63), (weight, 1.19, .92), (chime, 659, .32)),
    'fling': cue(.83, .61, (wing, .89, .94), (rush, 1.61, .78, .13), (tear, .87, .39)),
    'crash': cue(1.3, .63, (weight, 1.12, .93), (grit, .78, .77), (rustle, .79, .81), (slide, .88, .57), room=.48),
    'roc_lands': cue(1.73, .69, (rock, .69, .84), (weight, .87, 1), (wing, .72, .72, .074),
                     (grit, .88, .68, .13), room=.95),
    'snow_step': cue(.31, .46, (grit, .89, .54), (rustle, .79, .73), (weight, 1.86, .46), variants=4, room=.08),
    'cuff_tug': cue(.32, .51, (rustle, .63, .73), (tear, .68, .53), (chain, .77, .22)),
    'collar_snap': cue(.28, .54, (wood, 1.67, .76), (tear, 1.25, .72), (rustle, 1.12, .52)),
    'title': music(3.28, .54, 82.41, [(0, 3.21, 0, .83, 0), (0, 3.2, 7, .74, .41),
        (.17, 1.39, 14, .62, -.36), (1.14, 2.1, 15, .66, -.24), (.78, 2.39, 19, .41, .57)],
        [(0, .32), (.89, .91), (1.65, 1), (3.28, 0)], toll=164.81, wind=1.62),
})

score('end_intro', {
    # The long cut opens on the island. Both versions arrive at the same
    # hanging pool, but the short cut waits three seconds longer before it sags.
    'island': music(15, .34, 55, [(0, 11, 0, .91, 0), (1.3, 10, 19, .33, -.48),
        (3.1, 11.9, 13, .39, .51), (6, 9, 7, .66, -.29), (9, 6, 12, .52, .34)],
        [(0, .23), (5.9, .91), (7, .43), (12, 1), (15, 0)], wind=.78),
    'arrival': cue(4.7, .59, (thunder, .67, .71), (wing, .73, .94, .12, 1.65),
                   (wing, .64, .6, 2.08, 1.64), (choir, 55, .44), room=1.56),
    'dragon_growl': cue(2.79, .66, (roar, 63, 1), (groan, 93, .49, .12), (thunder, .76, .49), variants=2, room=1.36),
    'wings': cue(1.59, .61, (wing, .66, 1), (tear, .44, .39), (air, .77, .54, .14), variants=2, room=.91),
    'breath': cue(4.55, .64, (weight, .92, .87, 0, .88), (roar, 89, .68, 0, 1.72),
                  (flame, .91, 1), (steam, .61, .57, .14), (current, 82.4, .46), room=.94),
    'bloom_charge': cue(6.94, .55, (ink, .69, .46, 0, 1.7), (choir, 58.27, .74),
                        (current, 82.4, .64), (draw, 119, .65, 3.48), (whisper, .69, .38), room=1.31),
    'countershot': cue(1.51, .71, (bolt, .71, .64), (weight, .93, .89), (rift, 136, .78),
                       (ink, .89, .66), (rush, .77, .76), room=1.23),
    'drain': cue(2.44, .57, (draw, 121, .78), (wail, 239, .49), (ink, .57, .54), room=.86),
    'hurt': cue(.57, .54, (cry, 91, 1), (tear, .57, .57), (weight, 1.15, .76), variants=4, room=.64),
    'death': cue(8.94, .72, (roar, 82, 1, 0, 3.17), (cry, 109, .67, 1, 3.7),
                 (wail, 191, .51, 2.1, 5.43), (choir, 55, .74), (thunder, .74, .69),
                 (draw, 87, .59, 4.89), (lift, .79, .85, 6.59), room=.79),
    'burst': cue(3.48, .77, (weight, .84, 1, 0, 1.71), (thunder, .89, .96), (bolt, .64, .74),
                 (debris, .61, .61, .14), (bell, 110, .36), room=1.14),
    'pool': music(10.9, .34, 55, [(0, 10.8, 0, .96, 0), (.46, 8, 13, .49, -.51),
        (2.2, 8.6, 7, .53, .41), (4.46, 6.3, 19, .37, .54)],
        [(0, 0), (3.9, .81), (7.1, 1), (10.9, 0)], wind=.71),
    'sag': cue(3.97, .53, (ink, .56, .67), (slide, .41, .4), (groan, 66, .36),
               (lift, .68, .89), (draw, 91, .62, 1.69), room=.51),
    'splash': cue(1.54, .69, (ink, .67, .92), (weight, .96, 1), (rustle, .54, .78),
                  (ink, 1.23, .51, .13), room=.84),
    'spread': cue(2.76, .53, (ink, .51, .79), (whisper, .74, .47), (current, 58.27, .61), room=.91),
    'form': cue(1.97, .52, (ink, .84, .75), (groan, 83, .42), (draw, 92, .49),
                (whisper, 1.07, .61), variants=4, room=.79),
    'strand': cue(1.44, .58, (tear, .47, .71), (ink, .73, .69), (lift, .82, .81), (draw, 122, .56)),
    'formed': cue(1.62, .62, (heart, 1, .8), (chime, 440, .44), (choir, 55, .68), (ink, .71, .57), room=1.17),
    'raise': cue(2.43, .54, (draw, 98, .76), (lift, .79, .71), (whisper, .9, .49), (choir, 82.4, .51), room=.57),
    'title': music(5.91, .59, 55, [(0, 5.8, 0, 1, 0), (.18, 5.4, 7, .83, -.29),
        (.09, 2.67, 13, .62, .44), (2.2, 3.5, 12, .65, .41), (1.44, 4.25, 15, .48, -.44),
        (2.51, 3.2, 24, .31, .48)], [(0, .12), (1.43, .93), (2.78, 1), (5.91, 0)], toll=110),
})

# Transformations are spatial. Keep the rapid secondary layers quieter than
# the silhouette changes, particularly the crack clusters and the second howl.
score('necromancer_transform', {
    'wind_rush': cue(1.04, .54, (lift, .79, .92), (wing, .91, .73)),
    'crash_impact': cue(1.21, .65, (rock, .64, .92), (debris, .94, .81), (bone, .61, .71), room=.78),
    'crash_boom': cue(1.63, .51, (weight, .86, 1), (thunder, .71, .68), room=.81),
    'staff_snaps_crack': cue(.46, .58, (wood, .74, 1), (tear, .83, .8), (chip, 1.21, .59)),
    'staff_snaps_splinter': cue(.84, .45, (bone, 1.22, .79), (grit, 1.35, .62), (wood, 1.21, .39, .13)),
    'braziers_gutter_out': cue(1.2, .42, (steam, .71, .78), (flame, .71, .68), (rift, 96, .52)),
    'heartbeat': cue(.61, .53, (heart, .87, 1), (current, 73, .27), variants=2, room=.42),
    'halves_rattle': cue(.96, .47, (wood, .71, .71), (bone, .81, .91), (wood, .91, .63, .21)),
    'whispers': cue(1.91, .39, (whisper, .89, .84), (whisper, 1.26, .76, .16), (air, 1.14, .43), room=1.18),
    'souls_shriek_free_scream': cue(1.34, .41, (cry, 198, .82), (wail, 241, .72), room=1.1),
    'souls_shriek_free_shrill': cue(1.79, .29, (wail, 364, .8), (air, 2.1, .65), room=1.21),
    'souls_shriek_free_release': cue(1.14, .54, (weight, 1, .9), (rift, 143, .68), (flame, .96, .72)),
    'wailing_storm_mood': cue(3.41, .36, (air, .84, .79), (choir, 65.4, .71), (thunder, .73, .62), room=1.13),
    'wailing_storm_wail': cue(2.67, .38, (wail, 198, .77), (whisper, .94, .77), room=1.24),
    'soul_strikes_bite': cue(.45, .53, (bone, 1.08, .82), (weight, 1.34, .8), (tear, .91, .53), variants=3),
    'soul_strikes_shriek': cue(.69, .34, (cry, 241, .73), (rift, 176, .57), variants=2, room=.58),
    'thud': cue(.57, .59, (rock, .89, .84), (weight, 1, .94), (rustle, .61, .56), variants=2),
    'souls_rush_in_charge': cue(2.23, .48, (draw, 117, .68), (lift, .93, .86), (current, 98, .62)),
    'souls_rush_in_soul': cue(1.97, .39, (wail, 229, .67), (whisper, .79, .71), (air, 1.59, .46)),
    'eye_light_gutters': cue(.56, .37, (sparks, .91, .62), (flame, 1.12, .72), (ink, .76, .38)),
    'eyes_go_dark': cue(.66, .45, (rift, 88, .66), (steam, .58, .71)),
    'choking': cue(.87, .49, (groan, 131, .84), (tear, .6, .45), (ink, .66, .33), variants=2),
    'bones_crack': cue(.31, .47, (bone, .94, .88), (tear, .94, .54), (wood, 1.31, .77), variants=4, room=.14),
    'hiss_of_smoke': cue(.84, .36, (steam, .79, .73), (air, 1.64, .64)),
    'hand_jerks_up': cue(.39, .46, (bone, .77, .68), (rush, 1.32, .88), (rustle, .72, .62)),
    'hand_slams_down': cue(.74, .63, (rock, .74, .89), (bone, .61, .62), (weight, 1.06, .91), room=.54),
    'bones_stretch_grind': cue(1.08, .44, (slide, .67, .73), (groan, 94, .37), (tear, .49, .78)),
    'bones_stretch_crack': cue(.69, .48, (bone, .74, .78), (chip, .88, .66), (bone, 1.22, .56, .14)),
    'cloth_tears_rip': cue(.64, .49, (tear, .77, .93), (rustle, .61, .56), variants=3),
    'cloth_tears_shred': cue(.53, .34, (tear, 1.26, .77), (tear, 1.72, .58, .078), variants=3),
    'robe_tears_apart_boom': cue(1.47, .56, (weight, .91, .96), (thunder, 1, .73), room=.94),
    'robe_tears_apart_shred': cue(.84, .48, (tear, .52, 1), (rustle, .95, .66), (tear, 1.07, .58, .086)),
    'robe_tears_apart_surge': cue(1.52, .43, (rift, 119, .72), (wing, .78, .84), (wail, 174, .38)),
    'spasm': cue(.39, .46, (bone, .83, .71), (groan, 88, .57), (weight, 1.47, .66), variants=3),
    'rags_slap_stone': cue(.48, .43, (rustle, .68, .86), (rock, 1.33, .49), (rush, .88, .61)),
    'sits_up': cue(.98, .51, (slide, .58, .73), (bone, .59, .69), (groan, 69, .56)),
    'bone_creaks': cue(.46, .4, (wood, .71, .66), (slide, 1.44, .57), (bone, .93, .68), variants=3),
    'soul_fire_ignites_flare': cue(.96, .52, (flame, .98, .87), (weight, 1.21, .71), (sparks, .8, .54)),
    'soul_fire_ignites_hum': cue(1.68, .39, (choir, 65.41, .82), (current, 98, .53), room=.81),
    'claw_strikes_stone': cue(.51, .54, (chip, .79, .94), (bone, .73, .7), (grit, 1.16, .56), variants=3),
    'bone_scrapes_stone': cue(.78, .45, (slide, .86, .9), (bone, .87, .59), (grit, 1.31, .51), variants=2),
    'howl_growl': cue(1.89, .5, (groan, 62, .91), (thunder, .86, .57), room=.89),
    'howl_roar': cue(2, .57, (roar, 94, .94), (wail, 231, .53), room=1.08),
    'braziers_flare': cue(.84, .41, (flame, .84, .86), (rush, 1.34, .67), (sparks, .93, .51)),
})

score('first_wizard_transform', {
    'charge': cue(1.32, .56, (draw, 111, .71), (whisper, .71, .64), (current, 55, .74)),
    'sweep': cue(.89, .57, (wing, .68, .91), (ink, .66, .62), (rift, 124, .55)),
    'strike': cue(.72, .58, (weight, .91, 1), (rock, .81, .78), (ink, .84, .65)),
    'lash': cue(.41, .42, (rush, 1.23, .88), (tear, 1.06, .71), (ink, .82, .61), variants=3),
    'hurt': cue(.73, .51, (cry, 119, .94), (whisper, .77, .47)),
    'wrench': cue(.43, .46, (weight, 1.48, .81), (bone, .97, .79), (tear, .78, .72)),
    'crack': cue(.36, .46, (bone, .91, .87), (wood, 1.12, .65), (tear, .88, .58), variants=4),
    'strain': cue(.41, .35, (ink, 1.08, .79), (groan, 83, .54), variants=3),
    'stretch': cue(.81, .41, (tear, .51, .82), (ink, .71, .73), (draw, 99, .39)),
    'slide': cue(1.04, .36, (slide, .57, .68), (ink, .59, .76)),
    'snap': cue(.54, .61, (tear, .86, .86), (wood, .86, .77), (weight, 1.41, .85), (ink, 1.31, .69)),
    'drop': cue(.61, .52, (weight, 1.16, .84), (ink, .59, .73), (grit, .91, .43)),
    'splatter': cue(.77, .37, (ink, 1.41, .81), (rustle, 1.27, .61)),
    'melt': cue(1.67, .44, (ink, .67, .81), (groan, 67, .46), (rift, 91, .58)),
    'spread': cue(1.39, .41, (ink, .94, .74), (whisper, .81, .59), (air, .92, .58)),
    'heartbeat': cue(.54, .51, (heart, .91, .93), (ink, .52, .33), variants=2),
    'bend': cue(.41, .46, (bone, .73, .84), (groan, 96, .54), variants=2),
    'cry': cue(1.09, .48, (cry, 109, .82), (wail, 218, .52), room=.76),
    'rupture': cue(.77, .43, (tear, .64, .79), (ink, .77, .82), (ink, 1.36, .57, .084)),
    'burst': cue(1.26, .54, (weight, .87, 1), (thunder, 1, .71), (bolt, .79, .43), room=.72),
    'emerge': cue(1.21, .41, (draw, 123, .66), (lift, .79, .71), (whisper, .69, .52)),
    'roar': cue(1.76, .62, (roar, 78, 1), (current, 55, .52), (wail, 171, .49), room=1.18),
})
