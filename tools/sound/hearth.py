"""Fire, the King and the Burned Throne Hall.

These are edits of field recordings. In particular the fire has three distances.
Right at the wand you hear the match touch the strip. At arm's length there
are little pockets of gas catching and going out. Far away individual logs
split and the sound has time to return from the walls.

The King has a different pair of voices. His breath is a bear, his open
mouth a big cat. Behind the mask a person growling down a tube moves with
the animal. Metal follows him, even in the last beat of his death.
"""
from functools import lru_cache

import numpy as np

from foley import Bank, definitions, edges, filter_track, levels, respeed, take
from sound_io import samples


bank = Bank('hearth')
SOUNDS = bank.sounds

# Alternate real gestures even when the events come close together.
LINKS = ('chain_letgo', 'chain_twist', 'chain_drop', 'chain_pull')
PLATES = ('knock_1', 'knock_2', 'knock_3')
ANVIL = ('steel_1', 'steel_2', 'steel_3', 'steel_4')
SPLITS = ('splinter_1', 'splinter_2', 'splinter_3', 'splinter_4')
SWIPES = ('swipe_1', 'swipe_2', 'swipe_3', 'swipe_4')
STROKES = ('stroke_1', 'stroke_2', 'stroke_3', 'stroke_4')
BOOTS = ('heel_1', 'heel_2', 'heel_3', 'heel_4')
WOOD = ('wood_1', 'wood_2', 'wood_3', 'wood_4')
PUSHES = ('push_1', 'push_2', 'push_3')
CRACKS = ('boom_1', 'boom_2', 'boom_3')
SHELLS = ('corn_1', 'corn_2', 'corn_3')
ARCS = ('weld_1', 'weld_2', 'weld_3')
GRIPS = ('grip_1', 'grip_2')
MATCHES = ('match_1', 'match_2', 'strike_match')


# THE HALL
# The intro plays at the listener. Use the measured decay of Karlskirche
# (the direct balloon pop has been cut). The two sides take slightly
# different paths to the camera. Keep the central impacts in phase.
@lru_cache(maxsize=1)
def _vault():
    tails = []
    for delay, rate in ((.042, .971), (.061, 1.022)):
        x = filter_track(respeed(bank.read('vault'), rate), 128, 5340)
        x = edges(x, .011, .36)
        tails.append(np.pad(x / np.linalg.norm(x), (samples(delay), 0)))
    return tails


def scene(name, seconds, peak, *layers, depth=.36, variants=1):
    """Leave space in the file for the decay and for a cut to the next shot."""
    event = 'cinematic.pyre_king_intro.' + name

    def render(rng, index):
        from scipy.signal import oaconvolve

        dry = bank.mix(rng, index, seconds, .8, *layers, variants=variants,
                       stereo=True, low=44, high=13700, label=event)
        centre = dry.mean(axis=1)
        wet = np.column_stack([oaconvolve(centre, tail)[:len(dry)] for tail in _vault()])
        # Don't magnify quiet, sustained material to the level of a short strike.
        dp, dr = levels(dry)
        wp, wr = levels(wet)
        dry += wet * depth * min(dp / wp, 1.18 * dr / wr)
        edges(dry, .001, min(.45, seconds / 4))
        pk, rms = levels(dry)
        return dry * (peak / max(pk, rms / .34))

    bank.custom(event, render)


# A score for the camera, including the gaps. The dome of a gong played
# without its attack hangs in the cold hall. On the cut from the suspended
# sword to the shard at 18 s it dies away. The return of that sound is the
# title hit, with the attack restored. No clattering underneath the Haul.
# Let the room decay after the title. The fire carries through the haul.
scene('hall_bed', 54.5, .81,
      take('gong', 0, .52, .263, offset=.16, attack=1.1, release=2.1, high=670),
      take('drum', .19, .28, .48, offset=.132, high=450, pan=-.15, release=.92),
      take('coupling', 2.69, .11, .43, offset=.093, low=239, high=2450, pan=.57, release=.35),
      take('bind', 5.15, .44, .65, attack=.19, release=.53, high=1730, pan=.34),
      take('chain_travel', 7.37, .24, .43, attack=.22, release=.79, high=2050, pan=-.63),
      take('roll', 9.55, .4, .86, attack=.16, release=.5, pan=.16),
      take('chest', 11.07, .38, .53, attack=.32, release=.69, high=460),
      take('bow', 13.43, .3, .32, attack=.73, release=.97, high=610, pan=-.28),
      take('spring', 14.99, .45, .48, high=980, reverse=True, duration=2.87, release=.44),
      take('grate', 25.88, .43, .63, release=.62, high=1270, pan=-.3),
      take('roll', 27.60, .77, .57, duration=2.5, release=.4),
      take('salt_2', 32.88, .24, .49, low=240, high=3700, release=.43, pan=.46),
      take('grip_1', 34.76, .36, .56, low=117, high=2500, pan=-.15),
      take('bear', 35.32, .8, .88, attack=.41, release=.58, high=810),
      take('gong', 36.54, .52, .37, offset=.32, reverse=True, duration=3.69, release=.35, high=700),
      # The loose links lift off the armrest and swing toward the pommel.
      take('chain_pull', 36.56, .249, .63, low=261, high=4380, duration=.616, release=.23, pan=-.19),
      take('chain_haul', 37.73, .19, .69, offset=.09, low=303, high=3770, duration=.493, pan=.04),
      take('groan', 45.6, .39, .54, attack=.27, release=.36, high=1060, pan=-.39),
      take('roll', 47.33, 1, .53, duration=2.55, release=.27),
      depth=.67)

scene('iron_tick', 2.66, .49,
      take(ANVIL, 0, .83, (.256, .517),
           duration=.285, high=3710, pan=(-.55, .55)),
      take(('coupling', 'shackle', 'chain_haul', 'chain_link'), (.007, .023), .34, (.48, .67),
           duration=.24, low=320, high=3120, pan=(-.3, .3)),
      take(PLATES, .005, .27, (.63, .99), duration=.44, low=110, high=1200),
      depth=.65, variants=4)
scene('chain_creak', 3.79, .53,
      take(('grate', 'groan'), 0, .58, (.52, .68), attack=.34, high=1400, pan=(-.5, .5)),
      take(('chain_haul', 'chain_pull'), .16, .6, .42, high=3600, pan=(-.35, .35)),
      take(('shackle', 'bind'), .219, .71, .68, duration=1.53, high=3700, pan=.29),
      depth=.43, variants=2)

# The beating shard. 8 ticks of anticipation, then a single paired beat.
scene('shard_pulse', 5.12, .83,
      take('cry', .012, .17, .64, duration=.368, reverse=True, high=1260, release=.045),
      take('slab_1', .067, .29, .91, offset=1.23, reverse=True, duration=.318, high=2860),
      take('hatch', .395, 1, .69, offset=.041, high=1010),
      take('push_2', .401, .79, .72, high=2890),
      take('gong', .409, .44, .51, high=3700, release=.9),
      take('drum', .599, .91, 1.29, high=890),
      take('edge', .627, .3, .63, high=1360, pan=-.14),
      take('spring', .692, .32, .49, high=2250, pan=.32),
      depth=.42)

# Several chains heat and part on the same tick. Short, differently
# voiced fractures leave room for the sword chain to break last.
scene('chain_heat', 1.59, .49,
      take(('kindle', 'fuse', 'shower', 'lit_fuse'), 0, .88, (.74, 1.22),
           duration=(.55, .91), low=510, high=8050, attack=.038, release=.18, pan=(-.73, .73)),
      take(SPLITS, (.035, .122), 1, (.54, .89), low=170, pan=(-.32, .32)),
      take('sheet', (.057, .15), .48, (.56, .8), offset=(.63, 1.37),
           duration=.34, low=480, high=3560, attack=.09, release=.104, pan=(-.5, .5)),
      depth=.3, variants=4)
scene('chain_snap', 2.37, .59,
      take(('tug', 'edge', 'knock_2', 'coupling'), 0, .88, (.47, .69),
           duration=.66, high=3510, pan=(-.43, .43)),
      take(('chain_twist', 'shackle', 'chain_letgo', 'chain_haul'), .013, .56, (.31, .54),
           duration=.57, high=4110, pan=(-.67, .67)),
      take(('strike_match', 'corn_2', 'steel_4', 'weld_2'), .001, .56, (.27, .61), high=4050),
      take(('slab_2', 'wood_1', 'glove', 'heel_3'), (.092, .37), .41, (.55, .96),
           duration=.47, low=88, high=2730, pan=(-.43, .43)),
      depth=.46, variants=4)

# Shot 10. Follow the broken link, falling blade, iron bite and
# slower split in the stone. The edge arrives 28 ticks into this cue.
LAND = 1.4
scene('sword_fall', 6.17, .87,
      take('strike', 0, .46, .78, high=3070),
      take('chain_drop', .006, .37, .62, high=5900, pan=.18),
      take('chain_link', .072, .31, .65, pan=-.39),
      take('spring', .17, .32, .84, duration=1.215, reverse=True, high=2380, release=.091),
      take('sheet', .31, .33, .52, offset=1.37, duration=1.055, attack=.21, release=.088, pan=.25),
      take('stroke_4', 1.007, .49, .54, low=117, release=.16, pan=-.19),
      take('gate', LAND, .71, .67, offset=.017, high=7180),
      take('steel_4', LAND, .84, .31, high=5860),
      take('hatch', LAND, 1.15, .54, offset=.042, high=2330),
      take('drum', LAND + .021, .91, 1.2),
      take('quake', LAND + .063, .58, .78, offset=.026, high=3880, release=.87),
      take('latch', LAND + .131, .36, .58, high=2200, pan=-.35),
      take('slab_2', LAND + .17, .47, .97, release=.33, pan=.49),
      take('salt_1', LAND + .39, .25, .53, low=380, pan=-.28),
      depth=.51)

scene('armor_shift', 2.03, .64,
      take(PLATES, 0, 1, (.78, .92), high=3630, pan=-.17),
      take(('grip_1', 'grip_2', 'glove'), .025, .76, (.74, .96), low=137, pan=.12),
      take(('coupling', 'shackle', 'chain_haul'), (.036, .114), .62, (.42, .55),
           duration=.37, high=3760, pan=.2),
      depth=.26, variants=3)
scene('stone_grind', 3.58, .805,
      take(('slab_1', 'slab_3'), 0, 1, (.72, .87), pan=-.17),
      take(('skid', 'slab_2'), .096, .63, .66, high=2400, pan=.26),
      take('bind', .12, .32, .85, duration=1.1, high=2070, release=.19),
      take(('heel_2', 'heel_4'), .88, .3, .69, pan=.27),
      depth=.27, variants=2)
scene('grip', 2.31, .71,
      take('glove', 0, .93, (.58, .71), high=4970),
      take(('shut', 'push_3'), 0, 1, .7, high=2380),
      take(GRIPS, .023, .96, .93, low=133, high=7300),
      take(('chain_haul', 'shackle'), .093, .51, .64, duration=.46, high=3490, pan=.19),
      take('fist', .094, .44, 1.34, low=79, high=1620),
      # The coals behind the mask catch as the hand closes. Leave a
      # breath before the much larger blade ignition 25 ticks later.
      take('match_1', .017, .633, .792, low=654, high=7150, pan=-.14),
      take('flare', .078, .91, .557, low=211, high=5980, pan=-.056),
      take('kindle', .095, .58, .754, offset=.082, duration=.468,
           low=471, high=6830, release=.225, pan=-.20),
      take('coals', .172, .86, .921, offset=.19, duration=.67, low=419, high=7300,
           attack=.037, release=.206, pan=.18),
      take('log', .174, .61, .745, offset=2.472, duration=.641, low=640, high=6520,
           attack=.028, release=.19, pan=.067),
      depth=.24, variants=2)

# From his fist to the tip. First the hot joint, then a run of sparks
# across the image. Pull the fire down sharply when the roar opens.
scene('blade_ignite', 4.8, .84,
      take('steel_2', 0, .54, .32, high=5210, pan=-.24),
      take('strike_match', .011, .77, .66, pan=-.19),
      take('torch', .024, .83, .61, low=114, high=5400),
      take('fuse', .031, .79, .59, duration=.91, high=5800, pan=-.28, release=.24),
      take('flare', .107, 1, .48, high=4100),
      take('stroke_2', .011, .85, .53, low=104, pan=-.19),
      take('sheet', .195, .43, .48, offset=.77, duration=.839,
           low=350, high=4870, attack=.19, release=.36, pan=.08),
      take('boom_3', .365, .86, .46, high=2570, pan=.14),
      take('lit_fuse', .41, .81, .68, pan=.46, release=.34),
      take('quake', .419, 1.05, .83, offset=.038, duration=1.51, high=1410, release=.75),
      take('log', .68, .62, .85, low=370, high=8300, pan=.27, duration=2.71, release=.73),
      depth=.36)

# Individual split logs in a broad stereo field. On the first pass the
# camera faces the approaching wave, then cuts to the King at 45.5 s.
scene('fire_bed', 24, .62,
      take('log', 0, .74, .72, low=290, high=7500, pan=-.32, attack=.77, release=.84),
      take('cinder', .53, .39, .84, low=265, high=2380, pan=.12, attack=1.42, release=1.47),
      take('jet', 1.37, .89, 1.17, low=184, high=7310, pan=.56, attack=.68, release=1.03),
      take('kindle', 3.79, .72, .68, low=430, high=6210, pan=-.72, attack=.27, release=.39),
      take('splinter_2', 4.74, .6, .72, low=210, pan=.65),
      take('fat', 5.84, .31, .42, low=335, high=5900, pan=-.3, attack=.62, release=.91),
      take('flint', 6.08, .83, .69, low=220, high=6500, pan=.54),
      take('jet', 8.17, .77, .81, offset=1.103, low=165, high=7400, pan=-.51,
           attack=.81, release=.91),
      take('coals', 9.19, .73, .82, low=420, high=7730, pan=.39, release=.33),
      take('cinder', 9.71, .29, 1.19, low=310, high=2700, pan=.19, attack=.47, release=1.13),
      take('log', 11.14, .8, 1.12, offset=.51, low=370, high=8020, pan=.57,
           attack=.35, release=.79),
      take('flint', 13.83, .44, 1.04, low=330, high=7600, pan=-.24, attack=.23, release=.32),
      take('jet', 14.97, .66, .9, offset=.24, low=210, high=6870, pan=-.58, attack=.31, release=.85),
      take('log', 17.59, .58, .83, offset=.25, low=345, high=6410, pan=.39,
           attack=.77, release=1.59),
      take('coals', 19.77, .35, .67, low=445, high=5270, pan=-.31, release=.73),
      depth=.22)

scene('roar', 4.9, .88,
      take('bear', 0, .83, .8, offset=.25, attack=.091, release=.31, high=1580),
      take('snarl', .037, .92, .63, low=124, high=4870, attack=.063, release=.51),
      take('effort', .199, .39, .72, low=270, high=4500, attack=.051, release=.23),
      take('cry', 0, .64, .62, offset=.143, low=170, high=2710, attack=.031, release=.54),
      take('chest', .461, .74, .72, high=730, attack=.32, release=.57),
      depth=.44)
scene('brazier_catch', 1.92, .67,
      take(('flare', 'torch', 'puff', 'match_2'), 0, 1, (.68, 1.04), low=115, high=6210),
      take(SPLITS, .026, .76, (.64, .96), low=175, high=8150, pan=(-.57, .57)),
      take(('coals', 'jet', 'flint', 'kindle'), .021, .94, (.6, .92), offset=(.04, .31),
           duration=(.49, .86), low=230, high=8430, pan=(-.56, .56), release=.22),
      take(CRACKS, (.029, .077), 1.09, (.44, .54), duration=.74, high=2490, release=.32),
      depth=.49, variants=4)

# A draw from cold stone, with the snag and release in one stroke.
scene('sword_tear', 4.69, .79,
      take(('latch', 'edge'), 0, 1, .73, high=5470),
      take(('slab_1', 'skid'), .012, .79, .8, duration=.57, high=5500, release=.12, pan=-.21),
      take('sheet', .034, .79, (.41, .62), offset=1.86, duration=.47, release=.094),
      take(('knock_2', 'knock_3'), .223, .72, .69, high=2180),
      take('spring', .272, .49, (.39, .54), high=2860),
      take(('salt_3', 'salt_1'), .39, .41, (.42, .69), duration=.61,
           low=334, high=5690, release=.33, pan=.43),
      depth=.42, variants=2)

# Answer the first heartbeat with the drum, this time out in the open.
# A second, higher voice comes through the broken mask as he raises his head.
scene('title_boom', 6.8, .82,
      take('hatch', 0, 1, .637, offset=.038, high=1730),
      take('gong', .001, .89, .289, high=4310, release=2.56),
      take('strike', .031, .6, .49, high=2100),
      take('drum', .066, .96, 1.182),
      take('gate', .097, .61, .389, low=113, high=2570, pan=-.36),
      take('thunder', .201, .68, .71, offset=.203, duration=3.13,
           attack=.116, high=840, release=1.6, pan=.29),
      take('roll', .238, .45, .76, reverse=True, high=480, release=.56),
      depth=.52)
scene('roar_long', 5.89, .86,
      take('maw', 0, .79, .54, low=96, high=3410, attack=.087, release=.88),
      take('bellow', .071, 1, .63, high=4700, attack=.14, release=.63),
      take('mask', .224, .42, .88, low=99, high=2380, attack=.12, release=.43),
      take('chest', .416, .7, .57, high=1100, attack=.41, release=.48),
      take('effort', 1.174, .74, .52, low=193, high=3900, attack=.179, release=.32),
      take('bear', 1.59, .81, .575, offset=.563, duration=2.48, high=1420, attack=.25, release=.83),
      depth=.48)

# The final seven seconds are deliberately sparse. Throw across the
# picture, stick in the distance, then hear the whole man come to us.
scene('throw_swing', 2.77, .79,
      take('stroke_3', 0, 1, .64, low=107, pan=-.32),
      take('sheet', .015, .74, .53, offset=1.61, duration=.37,
           attack=.041, release=.14, low=250, high=4600, pan=-.23),
      take('swipe_2', .051, .88, .81, low=102, pan=.02),
      take('spring', .092, .51, .88, high=3520, pan=.43, release=.49),
      take('flare', .138, .82, .88, low=114, pan=.39),
      depth=.39)
scene('sword_stick', 3.52, .74,
      take('edge', 0, 1, .54, high=3350),
      take('steel_3', .001, .69, .31, high=3850),
      take('drop', .004, .79, .67, high=2360),
      take('slab_3', .08, .53, 1.23, high=2720, pan=.29, release=.44),
      depth=.56)
scene('chain_taut', 2.93, .71,
      take('tug', 0, .8, .74, low=112, high=3700),
      take('shackle', .029, .64, .57, duration=.41, high=3820, release=.19),
      take('chain_twist', .075, .53, .56, low=530, high=4510),
      take('strike', .131, 1, .49, high=2160),
      take('clasp', .154, .66, .74, attack=.053, high=1410),
      depth=.41)
scene('launch_whoosh', 2.61, .75,
      take('heel_slam', 0, .55, .69, high=2170, pan=-.34),
      take('slab_1', .014, .42, 1.33, duration=.45, release=.29, high=2400, pan=-.21),
      take('roll', .021, .93, 1.38, duration=.84, release=.127, offset=.11),
      take('log', .072, .71, 1.08, duration=.72, low=345, high=5300,
           attack=.27, release=.16, pan=.36),
      take('stroke_1', .36, .94, .71, low=106, pan=-.12),
      take('flare', .49, 1, .69, low=104, release=.14),
      depth=.32)
scene('land_slam', 5.63, .87,
      take('heel_slam', 0, .88, .54),
      take('knock_1', 0, .83, .67, high=4250),
      take('shut', .011, 1, .61),
      take('drum', .018, .93, 1.19),
      take('gate', .036, .54, .57, low=135, high=5270, pan=-.17),
      take('crack', .061, .7, .49, high=2400, pan=.12),
      take('quake', .112, .71, .62, offset=.28, duration=2.76, release=1.28, high=1620),
      take('slab_2', .196, .64, 1.16, high=2540, release=.69, pan=.34),
      depth=.49)
scene('plough_scrape', 2.91, .63,
      take('skid', 0, 1, 1.4, duration=.621, high=6120, release=.135, pan=-.29),
      take('sheet', .032, .48, .47, offset=1.27, duration=.48, high=4610, release=.158),
      take('slab_3', .079, .76, 1.19, offset=.31, duration=.52, release=.21, pan=.22),
      take('drop', .397, .67, .81, high=1300),
      take('salt_1', .421, .32, .58, low=380, high=4710, pan=.41),
      depth=.35)


def crackle(event, seconds, peak, *layers, room=0, overlap=0, high=15500):
    """Keep the bed audible when a single loud coal splits very close to the mic."""
    variants = len(definitions()[event]['sounds'])

    def render(rng, index):
        from scipy.ndimage import maximum_filter1d, uniform_filter1d

        x = bank.mix(rng, index, seconds, peak, *layers, room=room, overlap=overlap, high=high,
                     variants=variants, label=event)
        # Turn down only the tallest sparks, gliding into and out of each
        # adjustment over 3 ms on either side. Preserve the waveform.
        width = 2 * samples(.003) + 1
        local = maximum_filter1d(np.abs(x), width)
        # Allow 15 dB between a spark and the loudest 80 ms of fire.
        headroom = 10 ** (15 / 20)
        threshold = levels(x)[1] * headroom
        gain = np.clip(threshold / np.maximum(local, 1e-8), .24, 1)
        x *= uniform_filter1d(gain, width)
        pk, rms = levels(x)
        return x * (peak / max(pk, rms * headroom))

    bank.custom(event, render)


# THE FIRE WAND
# A match opens into a rush of flame. A fireball can pierce a crowd,
# so each hit is the small sound of a single coal coming apart.
bank.cue('spell.fire.inferno_wave.cast', 1.06, .71,
         take(MATCHES, 0, .74, .82, high=9200),
         take(('torch', 'puff', 'flare'), .021, 1, (.68, .83), low=118),
         take(STROKES, .016, .82, (.64, .86), low=116, high=2770),
         take('log', .045, .84, (.88, 1.05), duration=.76,
              offset=(.37, 3.87), low=343, high=9170, release=.33),
         take(CRACKS, (.091, .158), .67, (.55, .81), duration=.71, high=2810, release=.31),
         room=.29)
bank.cue('spell.fire.inferno_wave.hit', .47, .59,
         take(SPLITS, 0, .92, (.87, 1.18), low=191),
         take(WOOD, .002, .83, (.69, .83), high=3450),
         take(('lit_fuse', 'fat', 'pan'), .019, .69, (.62, .91),
              offset=(.13, .47), duration=.37, low=562, high=7380, release=.19),
         room=.125)

# Dragon's Pyre throws a wall of flame along the ground. It opens its
# mouth first. Three fronts of a rolling fire repel each other in turn.
bank.cue('spell.fire.dragons_pyre.cast', 2.76, .825,
         take(('flare', 'torch'), 0, .85, .51, low=122, high=5180),
         take(('teeth', 'call'), .013, 1.06, .73, high=4300, attack=.019, release=.69),
         take(CRACKS, .06, .82, .61, high=3130),
         take('flint', .068, .81, .72, low=353, high=8870, release=.77),
         take(('snarl', 'maw'), .09, .97, (.69, .76), duration=1.61,
              low=140, high=4700, attack=.16, release=.53),
         take('quake', .107, .97, (.92, 1.22), offset=.077, duration=1.77,
              high=1340, release=.71),
         take(('crack', 'boom_2'), .247, .81, .53, high=1730),
         take('jet', .311, 1, (.58, .83), offset=(.06, 3.2), duration=1.83,
              low=193, high=6420, attack=.127, release=.64),
         take('boom_3', (.49, .64), .77, .46, high=1610),
         take('log', .62, .75, 1.15, offset=(.3, 2.9), duration=1.7,
              low=345, high=8450, attack=.173, release=.79),
         room=.75)

# The player holds this spell down. Each piece meets the next at
# 400 ms, but heat pushes playback from 1 to 1.3 times real speed.
# Keep the body of the torch low and soften the sparks before that rise.
crackle('spell.fire.flamethrower.loop', .704, .553,
         take('snuff', 0, .42, (.51, .59), offset=(.012, .053), low=116, high=916),
         take('snuff', 0, .306, (.37, .46), offset=(.02, .11), low=172, high=1420, reverse=True),
         take('log', 0, .516, (.75, .85), offset=(.37, 3.69), low=279, high=3470),
         take('jet', 0, .68, (.87, .94), offset=(.43, 4.71), low=327, high=5860),
         take('shower', 0, .51, (.49, .55), offset=(.17, 2.13), low=356, high=3910),
         take('flint', 0, .64, (.71, .96), offset=(.05, .51), low=320, high=4520),
         take('log', 0, .61, (.79, .95), offset=(.267, 3.613), low=293, high=5270),
         overlap=.209, high=4820)
bank.cue('spell.fire.flamethrower.overheat', 1.16, .66,
         take('grip_2', 0, .82, 1.42, low=184, high=3900),
         take('flint', 0, .74, 1.15, low=391, duration=.19, release=.043),
         take('snuff', .062, .36, .61, duration=.39, low=854, high=5480, release=.21),
         take('fat', .017, .97, .81, offset=.657, duration=.72, release=.198, high=7410),
         take('valve', .36, .84, .48),
         take('grip_1', .394, .78, .99, low=130, high=2770),
         take('pan', .411, .68, .71, offset=.286, duration=.58, high=7340, release=.4),
         take('glove', .361, .78, .87),
         room=.246)

# High, quick and close. Flashover has a tiny ember at the hand and
# a very different, sharp report further away.
bank.cue('spell.fire.flashover.cast', .403, .62,
         take(ARCS, 0, .87, (1.03, 1.24), high=7900),
         take(SWIPES, 0, 1, (1.08, 1.27), low=159),
         take('kindle', .038, .83, 1.09, offset=(.18, .96), duration=.33,
              low=415, high=8380, release=.18),
         room=.1)
bank.cue('spell.fire.flashover.blast', 1.19, .712,
         take(CRACKS, 0, .92, (.78, 1.08)),
         take('crack', (.009, .041), .91, (.71, 1.19), high=5110),
         take(PUSHES, .012, .74, .69, high=1920),
         take(('lit_fuse', 'fuse', 'shower'), .024, .79, (.63, .84),
              duration=.651, low=380, high=5880, release=.41),
         take('jet', (.093, .173), .71, (.82, 1.13), offset=(.41, 4.88),
              duration=.81, low=207, high=6410, release=.47),
         room=.58)

# At the forge, stoking a new fire and finishing a piece of metal.
bank.cue('spell.fire.forge_breath.ignite', .867, .573,
         take(MATCHES, 0, .75, (.74, .91), high=7610),
         take(('igniter', 'glove', 'knock_1'), .018, .56, (.68, .83),
              duration=.257, high=3760, release=.114),
         take(('pan', 'fat', 'kindle'), .041, .78, (.69, .91),
              offset=(.18, .73), duration=.541, low=431, high=7830, release=.308),
         take('lit_fuse', .057, .69, (.77, .94), offset=(.04, .19),
              duration=.579, low=375, high=4610, attack=.037, release=.263),
         take('log', .067, .72, (.73, .89), offset=(.35, 3.61),
              duration=.673, low=212, high=6110, attack=.037, release=.329),
         room=.231)
bank.cue('spell.fire.forge_breath.smelt', .981, .585,
         take(ANVIL, 0, .83, (.54, .76), duration=.411, high=5730, release=.21),
         take(PLATES, .007, .87, (.89, 1.13), high=3280),
         take(('pan', 'fat', 'lit_fuse'), .026, .84, (.67, 1.07),
              offset=(.014, .24), duration=.67, low=460, high=8490, release=.299),
         take('pan', (.088, .13), .82, .58, offset=1.587, release=.114, high=6780),
         room=.28)

# Launch off the heel. The arc opens upwards and comes back as a heavy
# footfall and a circle of splitting wood on the ground.
bank.cue('spell.fire.fire_leap.launch', 1.25, .739,
         take(BOOTS, 0, .92, .93),
         take(('boom_3', 'boom_1'), .031, .87, .57),
         take(('torch', 'flare'), .036, .85, .54, low=114, high=5250),
         take(STROKES, .097, 1, (.54, .66), low=108),
         take('fuse', .067, .68, .91, offset=(.03, .65), duration=.771,
              low=386, high=7200, release=.442),
         take(('swipe_2', 'swipe_4'), .27, .93, .92, low=129),
         take('sheet', .106, .78, 1.12, offset=1.17, duration=.57, high=2670,
              reverse=True, attack=.18, release=.27),
         take('jet', .188, .78, 1.22, offset=(.08, 4.69), low=218,
              duration=.79, high=7960, release=.347),
         room=.31)
bank.cue('spell.fire.fire_leap.land', 1.71, .747,
         take(('shut', 'drop'), 0, 1, .86),
         take('heel_slam', .007, .92, .75),
         take('drum', .019, .84, 1.31, high=920),
         take(('splinter_2', 'splinter_1'), .034, .69, .77, low=196),
         take(('skid', 'slab_3'), .047, .76, 1.24, duration=.43, release=.204),
         take(('splinter_4', 'splinter_3'), (.081, .16), .81, .69, low=164),
         take('jet', .035, .93, (.87, .99), offset=(.41, 3.51), duration=1.24,
              low=311, high=7380, release=.58),
         room=.65)

# Meteor has a warning and a fall. Both cuts start with the same crack,
# well before the drums crest on a long drop.
# On landing, the explosion event and the local boom play together. One
# carries the first break in the rock, the other the returning thunder.
bank.cue('spell.fire.meteor.cast', 3.94, .606,
         take('thunder', 0, .84, 1.11, duration=3.67, high=1620, release=1.14),
         take('crack', .003, .83, .53, high=3400),
         take('bow', .013, .74, .48, offset=.032, duration=1.21, low=114,
              high=2400, attack=.029, release=.42),
         take('flint', .072, .57, .87, low=335, high=6920, release=.71),
         take('roll', .123, .9, .634, high=1740, release=1.31),
         take('bellow', .214, .89, .89, low=141, high=2800, attack=1.09, release=.94),
         take('sheet', .740, .59, .86, offset=.715, low=491, high=4100,
              duration=1.52, attack=.97, release=.36),
         take('log', 1.104, .79, .78, offset=1.13, duration=1.49,
              low=325, high=6610, attack=.68, release=.49),
         take('stroke_4', 1.39, .84, .51, low=117),
         take('flare', 1.615, .83, .56, low=113),
         room=.93)

# Under a ceiling the meteor can hit almost immediately. Keep the
# familiar first crack and the hiss of hot stone. Let them fall away
# even when the impact arrives on the very next tick.
bank.cue('spell.fire.meteor.cast_low', 1.217, .468,
         take('thunder', 0, .73, 1.11, duration=1.051, high=1620, release=.499),
         take('crack', .001, 1.46, .53, duration=.833, high=3400, release=.436),
         take('bow', .013, .67, .48, offset=.032, duration=.702, low=114,
              high=2400, attack=.029, release=.327),
         take('flint', .081, .56, .87, duration=.713, low=335, high=6110, release=.352),
         take('stroke_4', .029, .41, .71, low=117),
         take('log', .107, .47, .91, offset=3.681, duration=.927, low=325,
              high=5380, attack=.07, release=.51),
         room=.772)

bank.cue('spell.fire.meteor.impact_boom', 3.98, .56,
         take(('crack', 'gate'), 0, .71, (.57, .73), high=3850),
         take(('shut', 'drop'), .009, .91, .62),
         take('quake', .031, 1.17, (.77, 1.02), high=5370, release=1.36),
         take('drum', .046, .85, .93),
         take(('slab_2', 'skid'), .092, .74, (.71, .87), high=4220, release=.61),
         take(SPLITS, .136, .72, .74, low=177),
         take(('slab_1', 'slab_3'), (.28, .37), .69, 1.16, release=.41),
         take('jet', .425, .69, (.64, .76), offset=(.47, 3.24), duration=2.18,
              low=213, high=6720, release=.86),
         low=42, room=.97)
bank.cue('spell.fire.meteor.impact_blast', 4.21, .483,
         take(CRACKS, 0, .74, .69, high=2790),
         take('thunder', .094, .92, (.79, .92), offset=.13, duration=3.97,
              high=1630, release=1.67),
         take(('boom_3', 'boom_1'), (.146, .211), .73, .44, high=1980),
         take(('log', 'jet'), .151, .81, (.71, .97), offset=(.28, 1.47),
              duration=2.34, low=257, high=7360, release=1.08),
         take('gong', .203, .64, (.38, .49), offset=.24, high=790,
              attack=.11, release=1.38),
         low=43, room=1.04, speed=.7)

# Powder leaves the bag, a match grazes it and a moving spark races back
# at two samples a tick. Every six samples the sound changes position.
bank.cue('spell.fire.powder_trail.lay', .674, .54,
         take(GRIPS, 0, .49, 1.22, duration=.28, low=174, high=3450),
         take(('salt_1', 'salt_2', 'salt_3'), .038, .91, (.69, .91),
              duration=.483, low=392, high=7610, attack=.029, release=.21),
         take('jet', .091, 1, 1.48, offset=(.39, 4.37), duration=.47,
              low=507, high=9900, release=.23))
bank.cue('spell.fire.powder_trail.spark', .56, .568,
         take(('match_2', 'match_1'), 0, 1, (.93, 1.11), high=9130),
         take('igniter', .022, .54, .81, high=7500),
         take('lit_fuse', .05, .83, 1.07, offset=(.18, .32),
              low=441, high=8400, duration=.411, release=.167),
         room=.14)
crackle('spell.fire.powder_trail.burn', .284, .422,
         take('fuse', 0, 1, (.7, 1.05), offset=(.06, 1.07), low=433, high=6280),
         take('kindle', 0, .92, (.88, 1.21), offset=(.24, 1.29), low=360, high=8350),
         take(ARCS, (.032, .074), .49, (1.19, 1.36), high=6760),
         take('shower', 0, .56, (.54, .67), offset=(.18, 2.29), low=385, high=5950),
         overlap=.126)
bank.cue('spell.fire.powder_trail.fizzle', .567, .521,
         take('shower', 0, .69, 1.17, low=330, high=8100, duration=.28, release=.17),
         take('fat', .018, 1, 1.23, offset=.513, duration=.469, low=384, high=7350, release=.32),
         take('valve', .054, .61, .93, high=5420))
bank.cue('spell.fire.powder_trail.prime', 1.042, .608,
         take('wood_1', 0, .83, .72),
         take('splinter_3', .017, .71, .85, low=221),
         take('torch', .038, .86, .78, low=157),
         take('lit_fuse', .081, 1, .74, duration=.839, low=389, high=7110, release=.45),
         take('weld_2', .187, .72, .87, high=7470),
         room=.22)

# Hot Potato. The first little pop is still in the pan. The stitches
# that hold it together tick twice and the next pop is out in the air.
# Leave headroom for the rising playback rate on each successive pass.
bank.cue('spell.fire.hot_potato.throw', .592, .623,
         take(SHELLS, 0, .62, .71, high=6190),
         take(('cork_2', 'cork_1', 'jar'), .014, .73, (.61, .83), high=5100),
         take(SWIPES, .016, .93, (.81, .94), low=114),
         take('pan', .052, .78, (.83, 1.09), offset=(.14, 1.22),
              duration=.417, low=410, high=7250, release=.26),
         room=.17)
bank.cue('spell.fire.hot_potato.stick', .464, .58,
         take(PUSHES, 0, 1, 1.25),
         take(('valve', 'jar'), .021, .92, 1.17),
         take('fat', .034, .81, 1.36, offset=(.8, 1.34),
              duration=.34, high=7820, release=.185),
         room=.13)
bank.cue('spell.fire.hot_potato.tick', .223, .43,
         take(SHELLS, 0, 1, (.56, .73), high=5240),
         take('fat', .004, .87, .82, offset=(.177, 1.64),
              duration=.151, low=524, high=6200, release=.096))
bank.cue('spell.fire.hot_potato.bat', .59, .694,
         take(('wood_3', 'wood_4'), 0, 1, (.73, .81)),
         take(PUSHES, .006, .91, .76),
         take(('cork_1', 'cork_2'), .011, .74, .58),
         take(STROKES, .019, .84, .94, offset=.121, low=113),
         room=.265)
bank.cue('spell.fire.hot_potato.pop', .737, .646,
         take(CRACKS, 0, 1, (.79, .91)),
         take(PUSHES, .001, .77, .71),
         take(SHELLS, (.018, .034), .72, (.74, .92), high=5520),
         take('kernels', .064, .94, (.71, .98), offset=(0, .24),
              duration=.543, high=6240, release=.21),
         take('pan', .011, .79, (.61, .73), offset=(.14, 1.07),
              duration=.52, high=6330, release=.29),
         room=.29)
bank.cue('spell.fire.hot_potato.expire', .775, .544,
         take('jar', 0, .93, .62),
         take('corn_1', .091, .76, .56, high=6320),
         take('coals', .087, .74, .69, duration=.48, low=331, high=5270, release=.27),
         take('glove', .378, .64, .46, high=3200),
         room=.13)
bank.cue('spell.fire.hot_potato.quench', .818, .583,
         take('cork_2', 0, .82, .48, high=3490),
         take('fat', 0, 1, .74, offset=.464, duration=.671, high=7310, release=.33),
         take('pan', .021, .87, .81, offset=.52, duration=.473, low=620, high=7930, release=.27),
         take('salt_2', .096, .56, .87, duration=.42, low=730, high=6270, release=.274),
         room=.15)


# FIRE SPIRIT
# A very small mouth in a bright ball of coals. The tumbling, closed
# call of a guinea pig and a cat chattering at a bird.
PURRS = ('purr_1', 'purr_2', 'purr_3', 'purr_4')
CHIRPS = ('chirp_1', 'chirp_2', 'chirp_3')
bank.cue('entity.fire_spirit.ambient', 1.42, .451,
         take(('flint', 'kindle', 'jet', 'coals'), 0, 1, (1.09, 1.24),
              low=356, high=8360, attack=.053, release=.23),
         take(PURRS, (.031, .148), .61, (.94, 1.19),
              low=178, high=3190, attack=.071, release=.14),
         take(SPLITS, (.273, .56), .51, (1.24, 1.52), low=361, high=7850),
         room=.16)
bank.cue('entity.fire_spirit.hurt', .65, .548,
         take(SPLITS, 0, .84, (1.12, 1.54), low=250),
         take(CHIRPS, .014, 1, (.71, .94), low=213, high=2990),
         take('flint', .021, .82, 1.19, offset=(.19, .56), duration=.48,
              low=392, high=7970, release=.23),
         room=.24)
bank.cue('entity.fire_spirit.scorch', .71, .595,
         take(ARCS, 0, .71, .95, high=8100),
         take(('flare', 'torch', 'puff'), .023, .83, (1.17, 1.37), low=138),
         take(PURRS, .017, .63, (1.36, 1.69), offset=.22, duration=.29,
              low=227, high=4230, attack=.017, release=.096),
         take('log', .048, 1, 1.15, offset=(.41, 4.12), duration=.52,
              low=481, high=8320, release=.21),
         room=.176)
bank.cue('entity.fire_spirit.death', 1.97, .589,
         take('splinter_1', 0, .78, 1.05, low=210),
         take('trill', .021, .92, 1.03, low=142, high=4510),
         take('log', .026, 1, 1.22, offset=.58, duration=.93,
              low=319, high=7750, release=.43),
         take('purr_3', .239, .59, .78, offset=.153, low=186, high=3360, release=.44),
         take('shower', .421, .61, .67, offset=.52, duration=.679,
              high=6840, attack=.069, release=.264),
         take('coals', .747, .78, 1.46, low=435, high=6940, release=.423),
         room=.46)


# THE BURNED GATE
# The gate can send the player across the moment it opens. Keep both
# the catch of the fire and the bolt coming free right at the front.
bank.cue('world.pyre_gate.ignite', 2.61, .648,
         take('latch', 0, .86, .71, high=2300),
         take('torch', .007, 1, .46, low=134),
         take('boom_3', .049, .86, .58),
         take('log', .092, .96, .74, offset=1.47, duration=1.96,
              low=351, high=8140, release=.69),
         take('slab_2', .121, .63, 1.34, release=.53),
         take('flare', .172, 1, .5, low=131),
         take('tug', .206, .51, .42, high=3390),
         take('jet', .375, .87, .81, offset=.173, duration=1.84,
              low=231, high=6810, release=.77),
         room=.85)
bank.cue('world.pyre_gate.open', 3.64, .69,
         take('gate', 0, 1, .68, offset=.019, high=3890),
         take('hatch', 0, .83, .589, offset=.041, high=1470),
         take('chain_haul', .043, .82, .42, high=3260),
         take('gong', .076, .78, .437, low=83, high=1840, release=1.24),
         take('slab_1', .136, .79, .74, release=.761),
         take('grate', .218, .49, .64, high=1930, release=.64),
         take('skid', .457, .66, .83, high=2980, release=.72),
         room=1.19)
# The veil plays at half to four fifths speed. In the hall many small
# embers can sparkle on adjacent blocks. Keep them short and light.
crackle('world.pyre_gate.veil', 1.19, .36,
         take(('flint', 'kindle', 'coals'), 0, .93, (1.21, 1.46),
              low=420, high=9350, attack=.084, release=.38),
         take('shackle', (.018, .135), .22, (.51, .67),
              offset=(.04, .51), duration=.71, low=537, high=3790,
              attack=.21, release=.37),
         take(SPLITS, (.12, .41), .56, (1.38, 1.74), low=721),
         room=.53)
crackle('world.pyre_hall.embers', .918, .314,
         take(('flint', 'log', 'kindle', 'jet'), 0, .79, (.89, 1.21),
              offset=(.012, .29), duration=(.68, .88),
              low=385, high=7660, attack=.047, release=.356),
         take('log', 0, .92, (.93, 1.11), offset=(1.57, 4.08),
              low=519, high=8350, attack=.083, release=.483),
         take(SPLITS, (.046, .321), .43, (1.02, 1.38), low=873, high=9030))


# THE KING ON FOOT
# A boot lands before his weight, then the chains settle. Players often
# stand very close to these sounds. Keep the back of the step small.
bank.cue('entity.pyre_king.step', .819, .53,
         take(BOOTS, 0, .94, (.62, .73), high=3980),
         take(WOOD, .013, .71, (.58, .76), high=1450),
         take(PUSHES, .021, 1, (.49, .61), high=1910),
         take(('shackle', 'tug', 'coupling', 'chain_haul'), (.048, .093), .37, (.51, .73),
              duration=.315, low=189, high=2880, release=.14),
         take(LINKS, (.082, .163), .159, (.31, .48),
              duration=.219, low=479, high=3050, release=.124),
         room=.49)
bank.cue('entity.pyre_king.hurt', .982, .491,
         take(PLATES, 0, .69, (.73, .92), duration=.41, high=3150),
         take(('cry', 'snarl', 'teeth'), .018, 1, (.73, .89),
              offset=(.052, .12), duration=.668, low=103, high=4120, release=.276),
         take(('mask', 'effort', 'bear'), .037, .81, (.92, 1.09),
              duration=.54, low=137, high=3180, release=.23),
         room=.473)
# A deflection can happen every five ticks. The sharp reply comes off
# the links. A successful hit has the much heavier sound of torn plate.
bank.cue('entity.pyre_king.deflect', .581, .463,
         take(ANVIL, 0, .71, (.42, .66), duration=.254, high=4790, release=.141),
         take(LINKS, .019, .66, (.51, .76), duration=.278, high=4690, release=.119),
         take(PLATES, .008, .79, 1.23, duration=.309, high=3370, release=.178),
         take(ARCS, .023, .81, (.77, .92), high=7170),
         room=.315)
bank.cue('entity.pyre_king.strike', .863, .585,
         take(PUSHES, 0, 1, (.79, .92)),
         take(('edge', 'strike', 'latch'), .012, .83, (.64, .83), duration=.496, high=3670),
         take(SPLITS, .019, .66, (.69, .83), low=158),
         take(('grip_1', 'grip_2', 'glove'), .024, .541, .94, low=152, high=5890),
         room=.41)

# Tells must read on the very first ticks. On a Royal Cut there are only
# 330 ms from each warning to the corresponding sweep. Steel catches
# and holds a note. The chain comes up in several bright, loose bites.
bank.cue('entity.pyre_king.blade.warn', .774, .554,
         take(ANVIL, 0, .82, (.27, .47), duration=.541, high=4910, release=.319),
         take(('edge', 'knock_1', 'latch'), .005, .71, (.84, .94),
              duration=.189, high=3220, release=.119),
         take('sheet', .014, .73, (.52, .79), offset=(.29, 1.85),
              duration=.287, low=397, high=4570, release=.108),
         take(('grip_1', 'grip_2', 'glove'), .053, .62, (.79, .91),
              duration=.254, low=118, high=4230, release=.14),
         room=.386)
bank.cue('entity.pyre_king.chain.warn', .815, .567,
         take(('chain_haul', 'tug', 'coupling'), 0, 1, (.61, .8), duration=.39, high=3820),
         take(LINKS, .002, .82, (.28, .42), duration=.37, high=4190, release=.15),
         take('shackle', (.042, .068), .87, (.61, .78), offset=(.12, .28),
              duration=.307, low=184, high=4620, release=.149),
         take(PLATES, (.158, .196), .53, .89, duration=.34, high=1940, release=.19),
         room=.314)

# The fire plays along with either swing, including misses. Use the
# short whistle of a stick crossing the microphone for the passing edge.
bank.cue('entity.pyre_king.blade.swing', .806, .582,
         take(STROKES, 0, 1.24, (.59, .77), offset=.021, low=91),
         take(SWIPES, .011, .84, (.69, .88), low=124),
         take('sheet', .033, .67, (.44, .71), offset=(1.24, 2.01), duration=.36,
              low=261, high=3880, attack=.069, release=.156),
         take('spring', .089, .32, (.71, .99), offset=.31, duration=.46,
              attack=.026, high=3160, release=.23),
         room=.52)

# A sling lets the chain run out past the player. Keep the run lower
# and longer than the sharp rattle that warns of the throw.
bank.cue('entity.pyre_king.blade.chained', .976, .493,
         take(('stroke_3', 'stroke_2'), 0, 1.2, (.63, .76), offset=.053, low=104),
         take(('swipe_3', 'swipe_1'), .012, .68, .91, low=156, high=4710),
         take(('shackle', 'tug'), .018, .71, (.74, .89), offset=.074,
              duration=.267, high=3520, attack=.016, release=.103),
         take(('chain_travel', 'chain_drop'), .062, .63, (.62, .76), offset=.154,
              duration=.251, low=391, high=5180, attack=.037, release=.092),
         take('shackle', (.089, .161), .84, (.59, .76), offset=(.008, .046),
              duration=.412, high=3680, attack=.023, release=.14),
         take('chain_travel', (.139, .216), .48, (.49, .57), offset=.576,
              duration=.283, low=273, high=4590, attack=.044, release=.131),
         take(('chain_haul', 'tug'), .239, .55, (.71, .98), offset=.033,
              duration=.316, high=3370, attack=.041, release=.163),
         take(('winch', 'chain_haul'), .153, .57, .76, offset=(.033, .12),
              duration=.43, high=2910, attack=.034, release=.177),
         room=.419)

# A raised sword drops through the air. The blow may miss, so the
# weight of the movement comes from his effort and the passing blade.
bank.cue('entity.pyre_king.blade.overhead', .921, .543,
         take(('cry', 'snarl'), 0, .73, (.71, .77), offset=.146,
              duration=.392, low=127, high=2510, attack=.033, release=.201),
         take(('stroke_1', 'stroke_2'), 0, 1.13, (.43, .49), offset=.063, low=86),
         take(('swipe_1', 'swipe_3'), .021, .73, (.73, .82), reverse=True,
              low=151, high=5120, attack=.048, release=.137),
         take(('stroke_4', 'stroke_3'), .059, .82, .63, low=99),
         take('effort', .002, .42, .56, offset=.074,
              duration=.341, high=2040, release=.173),
         room=.537)

bank.cue('entity.pyre_king.arm.swing', .751, .538,
         take(SWIPES, 0, 1, (.68, .87), low=98),
         take(PUSHES, .024, .74, (.57, .73), high=1480),
         take(STROKES, .038, 1.17, (.69, .84), low=94),
         take('chain_travel', .027, .68, (.43, .61),
              offset=(.19, .98), duration=.417, high=4070, release=.194),
         take(('tug', 'shackle', 'winch'), .091, .57, .74, duration=.37, high=2630, release=.161),
         room=.417)
bank.cue('entity.pyre_king.swing.fire', .788, .361,
         take(('flare', 'puff', 'torch'), .012, .83, (.67, .89), low=134, high=5530),
         take(('flint', 'coals', 'log'), .015, 1, (.73, .99), offset=(.06, .31),
              duration=.628, low=354, high=7710, attack=.03, release=.281),
         take('lit_fuse', (.041, .112), .53, .76, offset=(.09, .38),
              duration=.43, low=441, high=7180, release=.276),
         room=.223)
bank.cue('entity.pyre_king.royal_cut.land', 1.71, .626,
         take('strike', 0, 1, .68, high=4830),
         take('drum', .009, .89, 1.23),
         take('steel_2', .019, .63, .315, high=4280, duration=.59, release=.37),
         take('boom_2', .022, .77, .64, high=2720),
         take('slab_2', .052, .82, 1.28, duration=.71, high=3680, release=.37),
         take('splinter_3', .099, .61, .64, low=198),
         take('jet', .163, .57, .79, offset=.44, duration=.91,
              low=251, high=7320, release=.52),
         room=.79)


# ON THE CHAIN
# The sword leaves the King's hand at .87, sticks at 1.26 and comes
# straight back at 3.5. Reverse its flight, keeping a real catch at the end.
bank.cue('entity.pyre_king.cast.throw', .947, .519,
         take('glove', 0, .91, .53),
         take('shackle', .007, .83, .78, offset=.21, duration=.49, high=3850, release=.247),
         take('stroke_1', .024, 1, .76, low=103),
         take('chain_travel', .047, 1, 1.08, offset=.641, duration=.415,
              low=407, high=5620, attack=.083, release=.161),
         take('spring', .06, .74, 1.41, duration=.523, high=2940, release=.174),
         room=.389)
bank.cue('entity.pyre_king.cast.embed', 1.989, .66,
         take('gate', 0, .88, .73, offset=.02, high=4150),
         take('edge', .002, 1, .59),
         take('drop', .013, .86, .71),
         take('steel_4', .014, .78, .378, high=4310),
         take('slab_1', .024, .85, .96, duration=.76, release=.387),
         take('chain_drop', .088, .39, .36, high=3920),
         take('salt_2', .114, .27, .76, low=410, high=5980, duration=.69, release=.409),
         room=.884)
bank.cue('entity.pyre_king.cast.return', 1.184, .595,
         take('latch', 0, .82, .88, duration=.211, high=4910, release=.089),
         take('chain_travel', 0, .71, .763, offset=.61, reverse=True,
              duration=.363, high=4370, release=.049),
         take('spring', .008, .69, .83, offset=.109, reverse=True,
              duration=.277, high=3390, release=.081),
         take('stroke_1', .017, 1, .83, low=112, reverse=True),
         take('shut', .294, .86, .76),
         take('glove', .306, 1, .63, high=5490),
         take('grip_1', .329, .67, 1.19, low=140),
         room=.447)

# Hook. The hook flies high and whistles. Its catch is a snapping clasp
# right next to the player. Freeing yourself sends loose links away.
bank.cue('entity.pyre_king.hook.throw', 1.013, .57,
         take(('grip_1', 'grip_2'), 0, .69, 1.17, duration=.309, low=139),
         take(STROKES, .007, 1.21, (.69, .87), low=99),
         take(('knock_1', 'edge'), .067, .71, .87, duration=.26, high=1830, release=.159),
         take(('chain_link', 'chain_pull'), .017, .74, .47, duration=.392,
              low=273, high=4850, release=.137),
         take('sheet', .056, .77, (.82, .97), offset=(.11, .73),
              duration=.43, high=4250, attack=.096, release=.176),
         take('chain_travel', .093, .69, (.54, .71), offset=(.41, .89),
              duration=.476, high=4490, release=.196),
         room=.44)
bank.cue('entity.pyre_king.chain.catch', .857, .49,
         take(('coupling', 'chain_haul'), 0, .89, (.72, .79), high=5110),
         take(PUSHES, .012, 1, .62),
         take(LINKS, .018, .56, .48, duration=.323, high=4480, release=.131),
         take(('shackle', 'tug'), .089, .71, .86, duration=.381, high=3510, release=.172),
         room=.31)
bank.cue('entity.pyre_king.drag.rattle', .613, .48,
         take(LINKS, 0, .74, (.49, .75), duration=.365, high=5180, release=.178),
         take(('coupling', 'shackle', 'chain_haul', 'winch'), .016, 1, (.67, .92),
              duration=.294, high=3510, release=.13),
         take(ARCS, (.022, .06), .5, .83, high=6300),
         room=.256)
bank.cue('entity.pyre_king.drag_down.slam', 1.94, .624,
         take('heel_slam', 0, .85, .56),
         take('hatch', .006, 1, .71, offset=.041, high=1750),
         take('knock_1', .017, .92, .66, high=3840),
         take('tug', .028, .79, .63, high=3410),
         take('boom_1', .033, .81, .64),
         take('skid', .071, .74, 1.06, high=4280, release=.54),
         take('shackle', .135, .69, .68, duration=.72, high=3830, release=.418),
         room=.91)
bank.cue('entity.pyre_king.carry.hit', .833, .553,
         take(('shut', 'drop'), 0, 1, .91),
         take(('knock_3', 'knock_1'), .008, .81, .77, duration=.287, high=2040),
         take(PUSHES, .017, .93, (.68, .83)),
         take(GRIPS, .041, .65, 1.07, duration=.414, low=135, release=.17),
         room=.324)

# Three ways of closing the distance. A short twist and a violent stop,
# a low accelerating sweep, and the full weight of a winch coming free.
bank.cue('entity.pyre_king.zip.throw', .804, .57,
         take('chain_link', 0, .8, .46, high=4200),
         take('tug', .012, .91, .78, duration=.32, high=3190, release=.139),
         take('stroke_4', .043, 1, .86, low=122),
         take('chain_travel', .057, .74, 1.18, offset=.093, duration=.36,
              low=340, high=5030, release=.178),
         room=.376)
bank.cue('entity.pyre_king.zip.snap', .828, .59,
         take('coupling', 0, .91, .75),
         take('knock_2', .003, 1, .78, high=3300),
         take('push_3', .019, .86, .61, high=1600),
         take('chain_twist', .024, .72, .52, duration=.39, high=4280, release=.154),
         take('clasp', .051, .38, .81, duration=.23, high=1730, release=.13),
         room=.397)
bank.cue('entity.pyre_king.lunge.launch', 1.07, .591,
         take('heel_4', 0, .91, .71),
         take('slab_3', .012, .78, 1.26, duration=.571, high=3610, release=.292),
         take('winch', .021, .67, 1.18, offset=.046, high=2960, release=.283),
         take('stroke_2', .061, 1, .57, low=94),
         take('flare', .105, .83, .81, low=126),
         take('swipe_3', .239, .69, .69, low=121),
         room=.48)
bank.cue('entity.pyre_king.haul.throw', 1.127, .594,
         take('winch', 0, 1, .83, high=3210, duration=.735, release=.289),
         take('chain_haul', .018, .82, .56, high=4330),
         take('stroke_3', .036, 1, .61, low=98),
         take('shackle', .084, .78, 1.14, offset=.17, high=4100, release=.29),
         take('grind', .117, .69, .77, duration=.44, high=2610, release=.177),
         take('shut', .249, .76, .79, high=1690),
         room=.45)
bank.cue('entity.pyre_king.mark', .897, .484,
         take(('glove', 'igniter'), 0, .8, .49, high=4800),
         take(('chain_link', 'chain_drop'), .012, .79, .31, duration=.29,
              high=4170, release=.154),
         take(('flare', 'torch'), .034, .92, .91, low=125),
         take(('kindle', 'coals'), .087, .86, .97, offset=(.03, .49),
              duration=.527, low=379, high=7130, release=.377),
         room=.33)


# PYRE BRAND
# At 0.1 he gives the warning. Fire gathers at the sword for 1.5 s.
# A blow at 1.6, then the front splits in two at 1.7. The last loop at
# 3.3 crosses into the hiss as the brand goes out at 3.5.
bank.cue('entity.pyre_king.brand.warn', 1.572, .538,
         take('steel_3', 0, .61, .24, duration=.62, high=4080, release=.43),
         take('strike_match', .008, .74, .57),
         take('lit_fuse', .019, .81, .81, low=448, high=6600, release=.39),
         take('flare', .033, .83, .61, low=137),
         take('bear', .071, .84, .93, offset=.57, low=102, high=1680,
              duration=1.24, attack=.14, release=.43),
         take('roll', .123, 1, 1.05, duration=1.383, high=1810, release=.126),
         take('log', .191, .96, .88, offset=2.23, low=321, high=7480,
              attack=.46, duration=1.28, release=.119),
         take('sheet', .417, .71, .71, offset=1.51, high=3380,
              attack=.681, duration=1.073, release=.113),
         room=.396)
bank.cue('entity.pyre_king.brand.strike', 1.416, .552,
         take('latch', 0, 1, .61, high=4750),
         take('knock_1', .007, .72, .81, high=2460),
         take('steel_1', .011, .78, .32, duration=.51, high=4330, release=.317),
         take('hatch', .022, .93, .68, offset=.041, high=1190),
         take('slab_1', .04, .67, 1.12, duration=.533, high=3780, release=.23),
         room=.592)
bank.cue('entity.pyre_king.brand.burst', 1.868, .529,
         take('crack', 0, .91, .71, high=4900),
         take('quake', .016, 1, 1.16, duration=1.494, high=3120, release=.722),
         take('boom_1', .069, .71, .54),
         take('slab_2', .134, .79, 1.28, high=3170, release=.71),
         room=.726)
bank.cue('entity.pyre_king.brand.flare', 1.361, .449,
         take('torch', .017, .88, .61, low=124),
         take('splinter_3', .026, .73, .71, low=208),
         take('jet', .034, 1, .73, offset=2.046, low=235, high=7750, release=.577),
         take('flare', .069, .87, .52, low=129),
         take('shower', .101, .78, .59, offset=1.24, duration=.817,
              low=356, high=6090, release=.329),
         take('splinter_1', .182, .71, .6, low=212),
         room=.423)
# Through the floor the fire has a weightier, slower sound.
crackle('entity.pyre_king.brand.loop', .578, .443,
         take('quake', 0, .31, (.74, .94), offset=(1.48, 2.89), low=121, high=780),
         take('flint', 0, .69, (.61, .83), offset=(.15, .72), low=229, high=3610),
         take('coals', 0, .65, (.65, .91), offset=(.18, .76), low=342, high=6530),
         take('log', 0, .68, (.68, .82), offset=(.71, 3.61), low=334, high=6520),
         take('fuse', 0, .62, (.61, .76), offset=(.17, .91), low=431, high=4520),
         take('jet', 0, .83, (.67, .78), offset=(.14, 4.74), low=233, high=5760),
         take('cinder', 0, .093, (.67, .81), offset=(.21, 3.18), low=144, high=733),
         overlap=.178, high=4870)
bank.cue('entity.pyre_king.brand.quench', 1.177, .526,
         take('grip_2', 0, .87, .93, low=161),
         take('shower', 0, .91, .59, offset=.617, duration=.743,
              low=361, high=7160, release=.428),
         take('pan', .012, 1, 1.05, offset=.81, duration=.856,
              high=8730, release=.491),
         take('snuff', .017, .42, .56, duration=.41, high=5900, release=.248),
         take('edge', .219, .76, .82, duration=.39, high=2690, release=.164),
         take('coals', .296, .49, 1.38, low=464, high=7240, release=.368),
         room=.34)


# THE MASK
# The first challenge, a shorter intake when he catches fire, then the
# open cry of Unbound. The chain releases at 1.2, the six walls at 2.7.
bank.cue('entity.pyre_king.awaken.roar', 2.97, .595,
         take('mask', 0, .83, .79, low=132, high=2680,
              duration=1.48, attack=.031, release=.529),
         take('call', .039, 1, .72, offset=.88, high=4310, release=.39),
         take('bear', .121, .81, .77, offset=.48, duration=1.938,
              high=1430, attack=.119, release=.44),
         take('effort', .597, .57, .7, low=246, high=3640, attack=.123, release=.26),
         room=.91)
bank.cue('entity.pyre_king.awaken.flare', 1.744, .507,
         take('chain_pull', 0, .64, .63, duration=.437, high=4230, release=.172),
         take('glove', 0, .78, .66),
         take('match_2', .036, .68, .76, high=7710),
         take('flare', .057, 1, .51, low=139),
         take('flint', .073, .93, .74, low=347, high=7480, release=.792),
         take('slab_3', .122, .69, 1.14, high=2510, release=.514),
         take('boom_3', .163, .79, .47),
         room=.61)
bank.cue('entity.pyre_king.ignite.roar', 1.861, .544,
         take('bear', 0, 1, 1.01, offset=.587, duration=1.211, high=1820, release=.43),
         take('cry', .011, .81, .81, offset=.136, low=151, high=3640, release=.31),
         take('teeth', .037, .76, .88, duration=.75, high=3910, release=.257),
         take('mask', .203, .51, 1.18, duration=.717, low=134, high=2390, release=.221),
         room=.683)
bank.cue('entity.pyre_king.unbound.snap', 1.542, .494,
         take('tug', 0, .88, .61, high=3240),
         take('strike', .011, 1, .57, high=3500),
         take('chain_twist', .012, .72, .41, high=4160, duration=.639, release=.37),
         take('steel_2', .026, .62, .27, duration=.73, high=3760, release=.301),
         take('coupling', .062, .78, .56, high=3910),
         take('chain_travel', .084, .81, .56, offset=.29, duration=.853,
              low=283, high=4710, release=.419),
         room=.784)
bank.cue('entity.pyre_king.unbound.roar', 3.591, .619,
         take('chest', 0, .71, .77, high=1360, attack=.065, release=.472),
         take('snarl', .036, .79, .61, low=129, high=4010, attack=.079, release=.531),
         take('maw', .084, 1, .69, low=113, high=3780, attack=.083, release=.791),
         take('effort', .192, .63, .68, low=191, high=4120, attack=.072, release=.294),
         take('bellow', .243, .91, .91, high=4780, attack=.237, release=.57),
         take('bear', .892, .68, .76, offset=.57, high=1370,
              duration=1.89, attack=.26, release=.71),
         room=1.03)
bank.cue('entity.pyre_king.unbound.blast', 2.678, .554,
         take('boom_3', 0, .82, .49),
         take('gate', .009, .84, .57, offset=.019, high=2620),
         take('drum', .02, .94, .91),
         take('quake', .039, 1, .84, duration=2.216, high=3610, release=1.16),
         take('crack', .081, .77, .43, high=2630),
         take('slab_3', .133, .81, 1.19, high=2830, release=.54),
         take('thunder', .178, .75, .95, offset=1.27, duration=2.46,
              high=950, attack=.147, release=1.47),
         room=1.04)
# For Unbound all six walls share one server tick. Let each performance
# catch at a slightly different point in its first two ticks.
bank.cue('entity.pyre_king.floor.ignite', .988, .293,
         take(SPLITS, (.014, .079), .71, (.67, .79), low=211),
         take(CRACKS, (.039, .089), .84, (.52, .81),
              duration=.658, high=1910, release=.39),
         take('shower', (.007, .021), .66, (.52, .68), offset=(.23, 2.01),
              duration=.741, low=472, high=6370, attack=.134, release=.373),
         take('log', (.061, .168), .85, (.62, .77), offset=(.26, 3.97),
              duration=.76, low=322, high=6510, release=.43),
         room=.33)

# A breath and its answer, the break of the mask, and the little links
# falling one by one. The last audible sound is metal touching stone.
bank.cue('entity.pyre_king.death', 5.29, .67,
         take('last', 0, 1, .71, high=4170, duration=2.24, release=.517),
         take('effort', .034, .72, .61, low=187, high=4130, release=.461),
         take('bear', .081, .79, .68, offset=.34, high=1530,
              duration=2.49, attack=.153, release=.59),
         take('knock_2', .492, .79, .49, high=3240),
         take('drop', .608, .71, .73, high=1490),
         take('chain_letgo', .701, .47, .48, high=3970),
         take('slab_1', .714, .75, .98, high=2940, release=.66),
         take('hatch', .912, 1, .54, offset=.041, high=1610),
         take('strike', .937, .88, .62, high=3980),
         take('gong', .955, .59, .341, high=1360, release=1.88),
         take('teeth', 1.341, .41, .76, duration=1.151, low=111, high=2170, release=.586),
         take('tug', 1.97, .53, .62, high=3310),
         take('shackle', 2.316, .56, .64, high=3690, release=.684),
         take('chain_link', 3.089, .39, .41, high=3910),
         take('coupling', 3.514, .26, .79, high=3290),
         room=1.47)
bank.cue('entity.pyre_king.extinguish', 3.374, .467,
         take('splinter_4', 0, .84, .66, low=241),
         take('log', .017, 1, .81, offset=.921, duration=1.814,
              low=375, high=6680, release=.91),
         take('shower', .033, .84, .64, offset=.18, duration=1.47,
              low=446, high=6570, release=.726),
         take('jet', .062, .93, .94, offset=1.69, duration=2.817,
              low=313, high=7460, release=1.371),
         take('snuff', .164, .39, .69, high=4900, duration=.469, release=.196),
         take('fat', .297, .77, .71, high=5910, duration=1.728, release=1.08),
         take('coals', 1.497, .68, .92, low=443, high=6100, release=.71),
         room=.746)
