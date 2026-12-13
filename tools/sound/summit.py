"""The Windcaller, the bronze gong and the bird that comes for the player.

The spell hand is small and quick. A bamboo pole cuts a crescent, the line
on the end of the pole leaves a sharp trailing edge and the sleeve follows.
The Roc uses both its throat and its wings to warn the player. Keep these
calls separate even at very low volume.
"""
from __future__ import annotations

import numpy as np

from foley import Bank, levels, take
from sound_io import samples

bank = Bank('summit')
SOUNDS = bank.sounds

# Each set holds separate physical gestures from the recording session.
CUT = ('split_a', 'split_b', 'split_c')
CANE = ('cane_a', 'cane_b', 'cane_c')
REED = ('reed_a', 'reed_b', 'reed_c')
SNIP = ('snip_a', 'snip_b', 'snip_c')
SLEEVE = ('sleeve_a', 'sleeve_b', 'sleeve_c')
BEAD = ('bead_a', 'bead_b', 'bead_c')
DROP = ('drop_a', 'drop_b', 'drop_c', 'drop_d')
FEATHERS = ('pigeon_down', 'pigeon_up')
CAPE = ('cape_a', 'cape_b', 'cape_c')
SAIL = ('sail_a', 'sail_b', 'sail_c', 'sail_d')
SNOW = ('snow_a', 'snow_b', 'snow_c', 'snow_d')
SPLINTER = ('ice_a', 'ice_b')
FAN = ('fan_a', 'fan_b', 'fan_c', 'fan_d')
RIPPLE = ('ripple_a', 'ripple_b', 'ripple_c', 'ripple_d')
CUSHION = ('cushion_a', 'cushion_b')
FLUTTER = ('flutter_a', 'flutter_b')
LOFT = ('loft_a', 'loft_b', 'loft_c', 'loft_d')


# Wind wand. Short, dry casting sounds must also work in mid-flight.
# The three teeth of the fan open over 90 ms. Cutlery marks a hit.
bank.cue('spell.wind.sky_shear.cast', .74, .57,
         take(CUT, 0, 1, 1.63, low=200),
         take(REED, .024, .37, .61, high=9400),
         take(CANE, .039, .78, 1.33, low=195),
         take('bamboo', .087, .60, 1.08, low=150),
         take(FAN, .043, .45, 1.23, offset=.023),
         take('rope', .085, .33, .54, offset=.735, duration=.34, low=1670,
              high=7200, attack=.047, release=.19), room=.32)

bank.cue('spell.wind.sky_shear.hit', .53, .54,
         take(SNIP, 0, .93, .47, high=7400, offset=.032),
         take('lettuce', .015, .75, 1.15, low=119),
         take(FAN, .041, 1, .9, offset=.041),
         take(REED, .046, .34, .61, high=7800, reverse=True,
              duration=.225, release=.117), room=.21)

# A turning rope gives the chain dash its double dip. The tiny hawk glide
# is gone almost instantly. Save the long rising whistle for Updraft.
bank.cue('spell.wind.waylay_dash.cast', .88, .62,
         take(SLEEVE, 0, .76, 1.22, offset=.011),
         take('looping', .013, .94, (1.12, 1.26), offset=.05, high=4460, low=160),
         take(('loft_a', 'loft_c', 'loft_b'), .035, .89, 1.47, offset=.156, low=143),
         take(('hawk_a', 'redtail_a', 'hawk_b'), (.073, .126), .39, (.481, .622), offset=.052,
              low=593, high=4120, attack=.078, release=.31,
              envelope=((0, 0), (.114, .80), (.267, 1.17), (.473, .73), (.695, .13))),
         take(('flag_d', 'flag_c', 'flag_b'), (.112, .152), .26, 1.78, high=4100, release=.23),
         take(FLUTTER, (.229, .263), .53, 1.11, low=217, high=6400),
         take(('redtail_c', 'redtail_b', 'redtail_a'), (.14, .186), .129, (.357, .402),
              offset=.318, low=510, high=2310, attack=.113, release=.307), room=.41)

bank.cue('spell.wind.updraft.cast', 1.46, .63,
         take(('loft_b', 'loft_c'), 0, .99, 1.11, offset=.19, low=110),
         take('bamboo', .021, .64, .87, low=196),
         take(('cane_c', 'cane_b'), .154, .72, 1.22, reverse=True),
         take('ridge', .104, .64, 1.04, reverse=True, offset=.17,
              low=348, duration=1.22, attack=.23, release=.71),
         take('canopy', .216, .31, 1.54, offset=5.3, attack=.229,
              release=.77, low=357, high=3900),
         take('ridge', .534, .22, 1.36, offset=.281, low=450, high=4100, attack=.229, release=.51),
         take(FEATHERS, .299, .23, .96, low=320, high=6700),
         take(FLUTTER, .338, .49, 1.03, low=295), room=.53)

# Three hard white points above the head. The volley fires every three
# ticks, so keep the release of the string ahead of the next shot.
bank.cue('spell.wind.gale_daggers.prepare', .93, .61,
         take('draw', 0, .38, .73, offset=.077, high=4900, release=.214),
         take('bead_b', 0, .60, .75, high=6750),
         take('bead_a', .109, .77, 1.08, high=6890),
         take('bead_c', .222, .75, 1.47, duration=.115, high=7460),
         take(('glove', 'tug'), .015, .38, 1.24, high=6200),
         take('draw', .112, .33, .88, offset=.09, high=5530, release=.23),
         take('draw', .228, .28, 1.01, offset=.101, high=5970, release=.21),
         take('twang', .283, .53, .73, low=360),
         take('rope', .154, .32, .43, offset=.758, high=6490, duration=.51,
              attack=.043, release=.22), room=.47)

bank.cue('spell.wind.gale_daggers.launch', .57, .61,
         take('twang', 0, .64, (1.08, 1.3), high=7390),
         take(CUT, .007, .89, 1.99, low=240),
         take(REED, .006, .74, .72, high=7700),
         take(BEAD, .029, .23, 1.3, reverse=True, duration=.093, release=.003),
         take('cane_a', .017, .52, 1.34, low=233), room=.21)

# The first downbeat changes into whole wings on the second. Leave the
# edge of the snow wall audible after the impact. The explosion API
# repitches the stored recording by about .70 on landing.
bank.cue('spell.wind.zephyr_strike.cast', 1.83, .69,
         take(('sail_c', 'sail_b'), 0, .93, 1.13, offset=.021, low=100),
         take('pigeon_down', .021, .62, .87),
         take('rim', .045, .53, .59),
         take(('flag_d', 'flag_b'), .135, .55, 1.4, attack=.08),
         take('pigeon_up', .27, .65, .77),
         take(('gather_a', 'gather_b'), .285, .94, .96, low=120),
         take('ridge', .156, .49, 1.37, low=385, attack=.315, release=.53),
         take('canopy', .222, .31, 1.22, offset=(.94, 7.2), low=305, high=2750,
              attack=.287, release=1.04),
         take(FLUTTER, .698, .36, .61, low=173),
         take('pigeon_up', .842, .23, .73, low=360, high=4800, release=.29), room=.79)

bank.cue('spell.wind.zephyr_strike.land', 2.03, .68,
         take(('shovel_a', 'shovel_c'), 0, .97, .74),
         take('skin', .037, .62, 1.53),
         take('burst_a', .048, .76, 1.42, low=90, release=.46),
         take(('sail_b', 'sail_d'), .067, .9, .86, low=105),
         take('snow_d', .158, .53, .45),
         take('flag_a', .228, .43, .60, release=.36), speed=.7, room=.44, low=63)

# Waist-high blades come round three times in a tightening spiral.
bank.cue('spell.wind.orbiting_blades.cast', 1.08, .60,
         take('looping', .041, .71, .75, low=214, high=3100, release=.145),
         take('looping', .453, .64, 1.03, low=214, high=3350, reverse=True, release=.155),
         take('rope', .02, .24, .49, duration=.85, offset=.417, high=7200, release=.22),
         take(('sleeve_c', 'sleeve_a'), 0, .96, 1.18),
         take(('sleeve_b', 'sleeve_c'), .264, .94, 1.35),
         take(('sleeve_a', 'sleeve_b'), .478, .86, 1.68),
         take('pigeon_down', .587, .39, 1.19),
         take(FEATHERS, .702, .39, 1.39, high=5200),
         take('bead_a', .168, .3, .65),
         take('bead_b', .43, .28, .87),
         take('bead_a', .629, .3, 1.1), room=.27)

# The two arms of the boomerang wobble away under the whistle, turn
# over and swell back into the catcher's glove.
bank.cue('spell.wind.boomerang_blade.throw', .85, .57,
         take('snap_a', 0, .47, .72, high=6900),
         take('whistle', .003, .7, .94, reverse=True, high=6300),
         take(('cane_a', 'cane_b'), 0, .89, 1.35),
         take(('split_b', 'split_c'), .115, .73, 1.29),
         take('cane_c', .241, .58, 1.20),
         take('bamboo', .382, .41, 1.14),
         take('split_a', .54, .26, 1.08), room=.12)

# A full 16-block cast returns to the hand in eight ticks.
bank.cue('spell.wind.boomerang_blade.return', .82, .61,
         take('whistle', .011, .71, .978, offset=.323, attack=.154, release=.093, high=5520),
         take('split_c', 0, .31, 1.28, reverse=True, offset=.023),
         take('cane_c', .029, .52, 1.17),
         take('split_b', .123, .59, 1.26),
         take('cane_b', .193, .77, 1.34),
         take('cane_a', .313, .97, 1.44), room=.29)

bank.cue('spell.wind.boomerang_blade.catch', .58, .63,
         take('glove', 0, .79, 1.13, offset=.481, high=7340, release=.092),
         take('puff', 0, .89, 1.47, offset=.025),
         take('bead_a', .011, .37, .85, high=6180),
         take('sleeve_b', .015, .43, 1.36, offset=.02),
         take('cape_a', .009, .61, 1.46, low=162),
         take('tug', .116, .26, 1.13, low=412, high=5360, release=.168),
         take('peg_c', .28, .33, .67, high=4360), room=.24)

bank.cue('spell.wind.blades.hit', .51, .56,
         take(SLEEVE, 0, .94, 1.68, offset=.01),
         take(BEAD, .005, .56, .85, high=7900),
         take(SNIP, .021, .66, .79, high=9000),
         take(SPLINTER, .068, .26, .51),
         take('lettuce', .013, .41, 1.23, high=4330), room=.15)

# Cloud Nine. Press into a cushion with a little water trapped inside.
# As it releases, we hear rain outside and drops from below the surface.
bank.cue('spell.wind.cloud_nine.cast', 1.29, .56,
         take('down', 0, .79, .98, offset=.147, low=197, high=2100, release=.31),
         take(CUSHION, .041, .46, 1.31, low=112),
         take('ripple_b', .033, .98, 1.36, low=146, high=4160),
         take('rain', .091, .42, .9, offset=(0, 1.77), high=7200, attack=.16, release=.53),
         take(('drop_b', 'drop_c'), .237, .43, .83, low=420, high=3800),
         take('drop_d', .478, .39, 1.09, low=520, high=4700),
         take(('ripple_d', 'ripple_c'), .679, .56, 1.67, low=235), room=.42)

bank.cue('block.cloud.step', .24, .40,
         take(CUSHION, 0, .86, 1.41, low=136, high=2400),
         take('down', .014, .51, 1.21, offset=(.25, .462), low=310, high=2610, release=.09),
         take(RIPPLE, .004, .62, (1.77, 2.0), low=212, high=3220, release=.073))

bank.cue('block.cloud.fall', .48, .42,
         take('puff', 0, 1, .96, offset=.039),
         take(('ripple_c', 'ripple_a'), .009, .73, 1.03, low=152, high=2700),
         take('down', .013, .55, .94, offset=.265, low=170, high=3100, release=.19),
         take('melt', .098, .19, .91, offset=(0, 1.29), low=450, high=3300, release=.14))

# Mining plays this at half speed. Rotate the cloth strikes as well as the
# water so a run of hits has different attacks even at that low pitch.
bank.cue('block.cloud.hit', .16, .39,
         take(('puff', 'cushion_a', 'cushion_b'), 0, .54, (2.02, 2.82),
              offset=.012, low=132, high=1420, release=.067),
         take(('ripple_b', 'ripple_c', 'ripple_a'), .001, .62, (1.59, 2.37),
              offset=.026, low=247, high=2130, release=.085),
         take(('rain', 'snow_b', 'melt'), .001, .57, 1.98, offset=.042,
              duration=.092, low=570, high=3540, release=.047),
         take(('drop_c', 'drop_b', 'drop_a'), (.008, .032), .45, (1.88, 2.37),
              low=613, high=4290, release=.083))

bank.cue('block.cloud.place', .38, .41,
         take('down', 0, .77, 1.39, offset=.18, reverse=True, low=190, high=2350, release=.13),
         take(('ripple_c', 'ripple_b'), .018, .89, 1.61, low=186, high=2670),
         take('puff', .045, .56, 1.22))

bank.cue('block.cloud.break', .59, .47,
         take('down', 0, .7, .95, offset=.208, low=179, high=4100, release=.166),
         take('rain', .031, .54, 1.12, offset=(.14, 1.86), low=364, high=5200, release=.24),
         take(RIPPLE, 0, .85, .96, low=173),
         take(DROP, .142, .41, .87, low=341), room=.15)

# Storm Roc. A raven articulates the bill in front of a much larger,
# open throat. Let the red-tail glide all the way down on a long cry.
GRONK = ('gronk_a', 'gronk_b', 'gronk_c', 'gronk_d')
RAVEN = ('raven_a', 'raven_b', 'raven_c', 'raven_d')
GULLET = ('throat_a', 'throat_b', 'throat_c', 'throat_d')
CREST = ('gloss_a', 'gloss_b', 'gloss_c')
WAIL = ('yelp_a', 'yelp_b', 'yelp_c')
CALL = ('corella_a', 'corella_b')
HAWK = ('hawk_a', 'hawk_b')
SNORT = ('snort_a', 'snort_b', 'snort_c')


def roc(action, seconds, peak, *layers, **kwargs):
    bank.cue('entity.storm_roc.' + action, seconds, peak, *layers, **kwargs)


roc('voice.caw', 1.85, .55,
    take(GULLET, 0, 1, (.41, .54), offset=.011, low=188, duration=1.16, release=.34),
    take(GRONK, .017, .74, .34, offset=.031, duration=.76, low=290, release=.25),
    take(WAIL, .018, .27, .575, offset=.018, low=210, duration=.78, release=.31),
    take(CREST, .028, .44, .77, offset=.142, duration=.884, release=.40, low=770),
    take(RAVEN, .044, .42, .205, offset=.019, duration=1.03, release=.418, low=118), room=1.04)

roc('voice.scream', 2.64, .57,
    take(CALL, .039, .91, .401, low=313, duration=2.08, release=.82),
    take(GULLET, .009, .59, .33, low=243, duration=1.55, release=.62),
    take(GRONK, 0, .68, .29, offset=.04, low=182, duration=1.10, release=.371),
    take(('redtail_a', 'redtail_c'), .019, .63, .71, offset=.073, duration=2.08, release=.87, low=810),
    take('throat_cry', .154, .64, .552, duration=1.93, release=.76, low=330),
    take(WAIL, .096, .47, .32, low=141, duration=1.69, release=.58), room=1.13)

roc('voice.snort', .82, .46,
    take(SNORT, .004, .95, .84, offset=.031, low=145, high=5800, release=.18),
    take(RAVEN, .159, .51, .44, offset=.014, duration=.51, release=.217),
    take(CUT, .019, .33, .81, low=164), room=.21)

roc('voice.inhale', 1.17, .51,
    take('snap_c', .009, .31, .59),
    take('strap', .017, .51, .77, offset=.41, high=3200, release=.33),
    take('snort_b', .104, .86, .58, reverse=True, low=149, high=3300, attack=.19, release=.233),
    take('throat_short', .207, .72, .57, low=250, reverse=True, attack=.317, release=.245),
    take('ridge', .013, .31, .93, reverse=True, offset=.052, low=290, attack=.287, release=.213),
    room=.28)

roc('hurt', .73, .42,
    take(GRONK, 0, .8, .81, offset=.031, duration=.365, release=.153),
    take(RAVEN, .006, .68, .43, offset=.012, duration=.58, release=.28),
    take(CREST, .028, .65, .88, low=720, offset=.131, duration=.51, release=.278),
    take(FLUTTER, .012, .55, 1.35, low=214), room=.36)

roc('voice.death', 4.84, .62,
    take('corella_b', 0, .84, .48, low=222, offset=.028, release=.64),
    take('redtail_c', .037, .75, .59, low=561, offset=.05, release=.936),
    take('throat_cry', .082, .98, .345, low=165, release=1.17),
    take('yelp_c', .28, .51, .225, low=122, release=.782),
    take('gronk_a', .982, .49, .247, low=129, offset=.04, release=.89),
    take('raven_c', 1.337, .42, .19, offset=.017, release=1.04),
    take('loft_b', 1.084, .48, .56, low=92),
    take('flag_b', 1.52, .37, .47, low=140, release=1.05),
    take('peal', 1.79, .31, 1.13, attack=.45, release=1.26),
    take('tam', 1.661, .23, .525, offset=.25, high=2140, attack=.38, release=1.61),
    room=1.95)

roc('spire_caw.hit', 1.12, .51,
    take('fan_c', 0, .78, .61, offset=.039),
    take(GRONK, .007, .96, .48, offset=.054, duration=.665, release=.177),
    take(HAWK, .028, .37, .51, offset=.045, low=801, duration=.71, release=.385),
    take('rim', .044, .49, .69), room=.58)

# The four approaches. One charged call. Two calls and a later lock.
# A long reverse breath. A rattle climbing out to the ends of the feathers.
ARC = ('arc_a', 'arc_b', 'arc_c', 'arc_d')
PEG = ('peg_a', 'peg_b', 'peg_c')
SCRAPE = ('grit_a', 'grit_b', 'grit_c', 'grit_d')
PEBBLE = ('chip_a', 'chip_b', 'chip_c')
BOOT = ('boot_a', 'boot_b', 'boot_c', 'boot_d')
SPADE = ('shovel_a', 'shovel_b', 'shovel_c', 'shovel_d')
HEEL = ('thud_a', 'thud_b')
STONES = ('scree_a', 'scree_b', 'scree_c')

roc('flyby.warn', 1.77, .59,
    take(HAWK, .001, .72, .46, offset=.043, low=790, duration=.92, release=.366),
    take(CALL, .025, .59, .72, low=440, duration=1.15, release=.34),
    take(GRONK, .008, .92, .35, offset=.05, low=164, duration=.84, release=.352),
    take('arc_c', .019, .42, .43, high=7210),
    take('arc_chain', .271, .57, .87, low=1270, high=7140, attack=.12, release=.29),
    take('ice_a', .416, .39, .38), room=.66)

roc('talons.approach', 1.36, .61,
    take(('raven_a', 'raven_b'), 0, .89, .54, offset=.026, duration=.368, release=.183),
    take(('throat_b', 'throat_short'), .007, .78, 1.16, low=308, duration=.318, release=.123),
    take('gronk_c', .413, .92, .38, offset=.046, low=242, duration=.73, release=.294),
    take(('throat_a', 'throat_d'), .409, .91, .76, offset=.033, duration=.596, release=.185),
    take(('crane_a', 'crane_b'), .436, .38, .57, duration=.488, release=.146),
    room=.51)

roc('talons.lock', 1.29, .62,
    take(HAWK, 0, .48, .56, offset=.029, low=890, duration=.693, release=.27),
    take(CALL, .029, .94, .58, offset=.157, duration=.826, release=.415, low=510),
    take('throat_short', .044, .85, .5, low=169, duration=.697, release=.214),
    take(PEG, .002, .58, .38, high=4500), room=.59)

roc('talons.rake', 1.03, .61,
    take(SPADE, .005, .9, .73, offset=.009),
    take('claw_scrape', .028, .66, .69, offset=(0, 1.61), low=118, high=835, release=.334),
    take(SCRAPE, .093, .82, 1.06, low=175),
    take(PEBBLE, .142, .66, .77),
    take(('scree_b', 'scree_a', 'scree_c'), .076, .52, 1.12,
         offset=.28, low=253, high=5370, release=.367), room=.36)

roc('gale.warn', 1.79, .61,
    take(('gather_a', 'gather_b'), 0, .73, .71, low=146, reverse=True),
    take(SNORT, .021, .49, .64, low=227, reverse=True, attack=.126, release=.263),
    take(('loft_b', 'loft_c'), .167, .81, .65, low=115, reverse=True),
    take('ridge', .097, .77, 1.1, low=347, high=3900, reverse=True, attack=.31, release=.504),
    take('throat_c', .301, .91, .48, low=215, reverse=True, attack=.62, release=.316),
    take(('flag_a', 'flag_c'), .498, .58, .9, low=157, release=.18),
    take(FLUTTER, .013, .37, .61, low=147, high=4200), room=.42)

roc('gale.beat', 1.67, .64,
    take(SAIL, 0, .91, .78, offset=.052, low=112),
    take(LOFT, .019, .84, .64, offset=.103, low=79),
    take('canopy', .083, .53, (.84, 1.07), offset=(1.4, 8.9), low=238, high=3420,
         attack=.157, release=.92),
    take(FLUTTER, .133, .55, .53, low=169),
    take(('flag_c', 'flag_b', 'flag_d', 'flag_a'), .18, .56, .61, low=141, release=.468),
    take('skin', .047, .54, 1.52), room=.48, low=62)

roc('volley.warn', 1.36, .60,
    take('rattle', 0, 1, 1.63, offset=.038, low=319, release=.132),
    take(('flag_a', 'flag_c'), .026, .43, .94, low=221),
    take('strap', .036, .64, 1.18, offset=.084, low=318, high=5820, release=.194),
    take(RAVEN, .011, .73, .64, duration=.296, release=.151),
    take(('gronk_c', 'gronk_a'), (.21, .254), .7, .77, offset=.036, duration=.268, release=.107),
    take(('gronk_b', 'gronk_d'), (.458, .507), .66, .92, offset=.041, duration=.301, release=.083),
    take(('throat_short', 'throat_b'), (.69, .77), .63, 1.23, offset=.011), room=.36)

roc('volley.fan', 1.22, .62,
    take(FAN, 0, 1, .52, offset=.033),
    take('pigeon_up', .058, .56, .63, high=6600),
    take(CAPE, .014, .88, .78, low=129),
    take(REED, .073, .54, .46, high=7240),
    take('flight', .077, .71, 1.27, offset=.13, reverse=True),
    take(CUT, .072, .45, 1.4),
    take('bamboo', .132, .36, 1.26),
    take(CANE, .197, .31, 1.09),
    take(FLUTTER, .233, .45, .58, low=207), room=.31)

# Seven quills can land at once. Keep misses short and quiet.
roc('volley.stick', .38, .24,
    take(('bead_b', 'peg_b', 'peg_c', 'bead_a', 'peg_a'), 0, .68, .66, high=7600),
    take(PEBBLE, 0, .73, 1.19),
    take(BOOT, .008, .6, 1.02, low=197),
    take('twang', .032, .35, (1.13, 1.45)), room=.13)

roc('volley.hit', .46, .49,
    take('lettuce', .004, .83, 1.25),
    take(SNIP, .012, .61, .59, high=7910),
    take(FAN, .016, .9, 1.33, offset=.019),
    take('strap', .031, .51, 1.17, offset=(.173, .687), high=5920, release=.14), room=.19)

# Wings on the summit. Separate the leading shoulder movement from the
# feathered ends. The launch tears gravel loose from the lip of the spire.
FLAGS = ('flag_a', 'flag_b', 'flag_c', 'flag_d')
CLAPS = ('burst_a', 'burst_b', 'burst_c')

roc('wing.flap', 1.25, .54,
    take(LOFT, 0, 1, .81, low=98, offset=.089),
    take(FAN, .066, .65, .49, high=4320),
    take(FEATHERS, .095, .59, .54, low=318, high=6100),
    take(FLAGS, .258, .42, .76, low=196, release=.293),
    take(FLUTTER, .425, .49, .46, low=173, high=4900), room=.37)

roc('wing.swoop', 1.43, .54,
    take('flight', .02, .45, .97, attack=.123, release=.113),
    take(CANE, .272, .61, .57, low=154),
    take('ridge', 0, .47, 1.19, offset=.211, duration=1.13, attack=.192, release=.42, low=291),
    take(LOFT, .136, .91, .64, low=102),
    take(SLEEVE, .371, .69, .66, high=5110),
    take(FEATHERS, .426, .39, .74, high=4800), room=.44)

roc('wing.takeoff', 1.93, .61,
    take(('boot_a', 'boot_c'), 0, .78, .57, low=118),
    take(SPADE, .018, .62, .64, high=4560),
    take(('loft_c', 'loft_a'), .025, .95, .57, offset=.151, low=91),
    take(('flag_a', 'flag_b'), .076, .52, .66, low=172, release=.381),
    take(('scree_a', 'scree_b'), .104, .51, 1.21),
    take('skin', .072, .55, 1.28),
    take(FEATHERS, .347, .54, .56, high=6400),
    take(('sail_c', 'sail_b'), .578, .72, .67, low=137), room=.53)

# The bill pierces the rock. A different call sounds over the fixed mark
# for each type of landing. Their shared shock wave sounds after contact.
roc('dive.warn', 2.13, .61,
    take('ice_b', 0, .38, .43),
    take(('raven_c', 'raven_d'), .004, .77, .46, low=185, duration=.67, release=.25),
    take(('redtail_a', 'redtail_c'), .013, .74, .81, offset=.094, low=863, duration=1.68, release=.671),
    take(('yelp_a', 'yelp_c'), .031, .52, .53, duration=1, release=.344),
    take(('loft_a', 'loft_b'), .336, .78, .66, low=134, reverse=True),
    take('flag_b', .696, .45, 1.11, low=241, attack=.231, release=.482), room=.81)

roc('dive.impact', 2.25, .69,
    take('thud_b', 0, 1, .48),
    take('shovel_b', 0, .78, .68),
    take('scree_b', .004, .69, 1.07, high=7800),
    take('burst_b', .016, .88, 1.19, offset=.07, low=86, release=.84),
    take('skin', .047, .67, 1.45),
    take('claw_scrape', .15, .318, .91, offset=.74, duration=1.45, high=1260, release=.547),
    take('chip_b', .705, .28, .42), room=.72)

roc('smash.warn', 1.19, .56,
    take(PEG, 0, .71, .41, low=180),
    take('strap', .009, .43, .65, duration=.57, offset=.787, low=430, high=4910, release=.165),
    take(GRONK, .092, .87, .54, offset=.038, low=240, release=.249),
    take(GULLET, .129, .74, .65, duration=.738, release=.28),
    take(SPADE, .315, .39, .49, high=3840), room=.41)

roc('smash.impact', 1.37, .66,
    take('thud_a', 0, .88, .69),
    take('snap_b', 0, .78, .42),
    take('boot_c', .015, .86, .54, low=86),
    take('scree_a', .032, .74, 1.02, offset=.313, high=7350),
    take('grit_c', .046, .69, .77),
    take('sail_a', .055, .69, .83, low=121), room=.51)

roc('pounce.impact', 1.18, .58,
    take(HEEL, 0, .92, .48),
    take(('boot_b', 'boot_d'), .017, .86, .63, low=112),
    take(SPADE, .072, .83, .67, duration=.413, high=5100, release=.122),
    take(SCRAPE, .094, .71, 1.05),
    take(FEATHERS, .13, .45, .58, high=5700), room=.44)

roc('landing.blast', 1.32, .38,
    take(CAPE, .043, .88, .74, low=117),
    take(CUT, .092, .61, .45, low=149),
    take(FLAGS, .124, .71, .71, low=165, release=.42),
    take('canopy', .081, .52, 1.7, offset=(1.4, 7.7), low=276, high=3680, attack=.185, release=.63),
    take(SNOW, .236, .41, .6, high=4700), room=.45)

roc('stampede.windup', 1.25, .58,
    take('boot_a', 0, .87, .72, low=106),
    take('grit_b', .087, .89, .78, reverse=True),
    take('gronk_a', .077, .69, .38, offset=.033, duration=.74, release=.215),
    take('snort_a', .163, .63, .69, release=.21),
    take('loft_d', .216, .78, .8, low=136, reverse=True),
    take('chip_a', .359, .51, .76), room=.43)

roc('stampede.step', .49, .45,
    take(BOOT, .005, 1, .68, low=113, high=6900),
    take(HEEL, .021, .67, .73),
    take(PEBBLE, .078, .4, .93),
    take('skin', .029, .54, 1.84, release=.183), room=.144)

# Also used by the fast skids and slides at the base of the spire.
roc('stampede.skid', 1.05, .52,
    take(SPADE, 0, .81, .81, high=7660),
    take(SCRAPE, .017, .96, .81, offset=.037, release=.213),
    take(SNOW, .059, .51, .59, high=5730),
    take('snow_b', .183, .59, .49, low=216, high=4610),
    take('sail_d', .162, .51, .78, low=119),
    take('canopy', .057, .37, 1.14, offset=(3.11, 7.45), low=274, high=2960,
         attack=.176, release=.611), room=.26)

# Distinguish the sideways sweep from the hard double click of a bite.
roc('sweep.warn', .51, .5,
    take(('gather_a', 'gather_b'), 0, .77, 1.3, reverse=True, low=157),
    take(CANE, .014, .86, .85, reverse=True),
    take(('crane_a', 'crane_c'), .032, .53, .84, duration=.332, release=.142),
    take(SNIP, .074, .59, .46, high=5180), room=.17)

roc('sweep.slash', .89, .58,
    take(CUT, 0, .99, .77, low=127),
    take(SLEEVE, .017, .86, .91),
    take(REED, .044, .57, .39, high=7240),
    take(FAN, .031, .84, .71, offset=.035),
    take('flight', .128, .41, 1.17, reverse=True, low=301, high=5290, release=.23), room=.215)

roc('bite.lock', .46, .54,
    take(('peg_a', 'peg_c'), 0, .89, .57),
    take('peg_b', .085, .83, .44),
    take(RAVEN, .033, .59, .64, duration=.333, offset=.02, release=.141),
    take(HEEL, .081, .82, .97), room=.156)

roc('bite.impact_crack', .63, .55,
    take(PEG, 0, 1, .36, offset=.006),
    take(SPLINTER, 0, .73, .61),
    take(SPADE, .009, .67, .89),
    take('lettuce', .029, .81, 1.16), room=.21)

roc('bite.impact_boom', .93, .47,
    take(HEEL, .025, .76, .55),
    take(('sail_a', 'sail_d'), .035, .81, .72, low=124),
    take('skin', .03, .77, 1.83),
    take('throat_short', .077, .46, .58, high=2590, release=.23), room=.33)

# Small sparks give way to a real dry storm. A flight line can strike
# repeatedly, so the individual forks have less body than a thunderclap.
roc('lightning.warn', .83, .54,
    take(ARC, 0, .63, .463, high=5980),
    take('arc_chain', .019, .45, .785, offset=.142, low=935, high=4850, attack=.027, release=.21),
    take(HAWK, .026, .31, .57, offset=.049, duration=.515, low=810, high=1960,
         attack=.024, release=.27),
    take(CREST, .061, .39, .47, low=575, high=1830, reverse=True, duration=.643, release=.268),
    take(SPLINTER, .2, .47, .38, high=5560),
    take(('gronk_c', 'gronk_b'), .009, .6, .551, low=148, high=1720, duration=.54, release=.261),
    take(('fan_b', 'fan_d'), .007, .49, .64, offset=.035, low=143, high=2970), room=.28)

roc('lightning.impact', 1.39, .53,
    take(('snap_d', 'snap_c', 'snap_a'), 0, .79, .47, high=7450),
    take(ARC, 0, .69, .57, high=9670),
    take(SPLINTER, .029, .42, .37),
    take(CLAPS, .024, .88, 1.65, offset=.035, low=128, high=5440, duration=.938, release=.539),
    take(SPADE, .051, .69, 1.09, high=6750), room=.51)

roc('thunderclap.impact', 2.93, .70,
    take('snap_a', 0, .85, .39, low=341),
    take('snap_c', .037, .72, .71, low=640),
    take('burst_a', .007, 1, .94, offset=.034, low=64, release=.67),
    take('burst_b', .09, .63, 1.09, low=68, release=.81),
    take('arc_b', .028, .66, .27, high=6540),
    take('loft_a', .211, .66, .55, low=98),
    take('ice_b', .197, .24, .39), room=.87, low=54)

roc('charge.bolt', 1.13, .53,
    take('ice_a', 0, .65, .72),
    take('arc_chain', .003, .52, .91, low=1200, high=7900, release=.193),
    take('raven_c', .019, .65, .53),
    take('gloss_a', .036, .77, .97, offset=.23, low=710, release=.419),
    take('cane_a', .088, .51, .47, low=181, reverse=True), room=.34)

roc('charge.arrive', 4.10, .64,
    take('snap_c', 0, .77, .48),
    take('burst_b', 0, .98, 1.05, low=74, release=.839),
    take('arc_d', .023, .62, .56, low=440),
    take('arc_b', .07, .55, .44),
    take('corella_b', .153, .85, .42, low=367, duration=1.84, release=.565),
    take('throat_c', .231, .64, .38, low=219, release=.43),
    take('yelp_a', .302, .43, .31, low=162, release=.436),
    take('scree_c', .048, .68, 1.13),
    take('roll', .712, .33, 1.19, low=107, high=1250, attack=.4, release=1.13), room=1.68)

roc('storm.thunder', 4.56, .355,
    take(('burst_b', 'burst_d', 'burst_c', 'burst_a'), .003, .91, (1.09, 1.29),
         low=119, high=3120, release=.93),
    take(('peal', 'roll', 'burst_a', 'burst_b'), (.22, .71), .43, (1.04, 1.15),
         low=127, high=1610, attack=.264, release=1.55), room=1.89, low=103)

# The funnel. Every 30 ticks at .91 speed, the next gust begins around
# the moving core. Hide the join in moving branches and a tunnel whistle.
roc('tornado.loop', 1.84, .285,
    take('canopy', 0, .74, (.75, .93), offset=(1.17, 9.11), low=210, high=3480),
    take('ridge', 0, .71, (.73, .84), low=262, high=2480, offset=(0, .061)),
    take('canopy', 0, .34, (1.26, 1.41), offset=(1.19, 7.66), low=437, high=3100, reverse=True),
    take(('flag_c', 'flag_a', 'flag_b'), (.062, .22), .56, (.42, .50), low=273,
         high=2260, attack=.171, release=.42),
    take('looping', (.21, .69), .61, (.48, .64), low=197, high=1910,
         attack=.194, release=.386, reverse=True),
    take(SCRAPE, (.13, .838), .36, (.83, 1.22), low=625, high=4120, attack=.11, release=.29),
    overlap=.475, low=175)

roc('tornado.warn', 1.46, .54,
    take('throat_short', 0, .76, .52, offset=.027, release=.227),
    take('looping', .003, .84, .61, low=162, high=3710),
    take('canopy', .081, .57, .97, offset=4.812, low=235, attack=.286, release=.483),
    take('ridge', .117, .71, 1.26, low=325, attack=.249, release=.373, reverse=True),
    take('grit_d', .362, .57, .95, low=189), room=.33)

roc('tornado.catch', .91, .52,
    take('bamboo', 0, .84, .57, low=124),
    take('loft_b', .012, .93, 1.04, offset=.106, low=111),
    take('tug', .089, .62, .85, low=270, high=5820, release=.211),
    take('glove', .129, .51, 1.29, high=6220, release=.15), room=.27)

roc('tornado.fling', 1.19, .57,
    take('fan_c', 0, .76, .83, offset=.041),
    take('flight', .014, .77, 1.33, low=203, reverse=True),
    take('flag_d', .014, .36, .86, low=240, high=3730),
    take('loft_c', .04, .95, .94, offset=.189, low=97),
    take('ridge', .057, .46, 1.36, low=376, attack=.115, release=.53), room=.39)

roc('tornado.land', 1.11, .58,
    take('grit_a', 0, .82, .87, offset=.069),
    take('boot_d', .008, .94, .64, low=87),
    take('sail_c', .014, .97, .73, low=114),
    take('snow_b', .087, .69, .43, high=6100),
    take('puff', .194, .58, .84), room=.36)

# The gong is one stroke with two ranges of audibility. Both halves
# play at .90 speed. In the overlap the plate opens out to G2 and D3.
bank.cue('world.storm_aerie.toll_strike', 2.86, .49,
         take('bell', 0, 1, .85, duration=1.53, high=5000, release=.89),
         take('tam', .002, .69, .614, high=3970, release=1.34),
         take('skin', .004, .71, 1.45),
         take('thud_b', .024, .48, .95), room=1.36)

bank.cue('world.storm_aerie.toll_resonate', 6.15, .35,
         take('gong', .012, .80, .758, attack=.083, release=2.08),
         take('tam', .038, .79, .452, attack=.24, high=2100, release=2.72),
         take('gong', .061, .48, 1.137, attack=.36, release=1.94),
         take('roll', .53, .16, 1.4, attack=.75, low=118, high=650, release=1.43), room=1.9)


def intro(action, seconds, peak, *layers, **kwargs):
    bank.cue('cinematic.storm_roc_intro.' + action, seconds, peak, *layers, **kwargs)


# Spoken by the bird. Leave space for the ascent, then keep the shriek
# unbroken over the first flash into the cloud and the later retaliation.
intro('caw', 2.48, .54,
      take('throat_c', 0, .85, .39, offset=.021, low=153, duration=1.52, release=.513),
      take('raven_b', .014, .77, .263, offset=.028, low=143, duration=1.21, release=.44),
      take('hawk_b', .05, .37, .43, offset=.048, low=530, duration=.94, release=.434),
      take('corella_a', .009, .74, .658, offset=.053, duration=1.14, release=.474, low=387),
      take('gronk_c', .032, .57, .351, offset=.036, low=168, release=.54),
      take('corella_b', .494, .23, .57, low=438, high=2660, attack=.256, release=.75),
      room=1.74)

intro('scream', 2.96, .57,
      take(('redtail_b', 'redtail_c'), .136, .66, .665, offset=.076, low=810, attack=.178, release=.78),
      take(('throat_c', 'throat_d'), .022, .57, .34, low=320, duration=1.55, release=.54),
      take(CALL, .058, .93, .371, low=364, duration=2.27, release=.738),
      take(('gronk_a', 'gronk_b'), .008, .71, .255, offset=.045, low=156, duration=1.36, release=.493),
      take('throat_cry', .072, .95, .47, duration=2.37, release=.791, low=247),
      take(('yelp_c', 'yelp_a'), .07, .41, .291, low=149, duration=1.89, release=.68),
      take(('raven_d', 'raven_a'), 1.032, .39, .24, low=146, attack=.13, release=.38),
      room=1.54)

intro('wingbeat', 1.49, .53,
      take(('loft_a', 'loft_b', 'loft_c'), 0, .94, .596, low=88, offset=.177, release=.38),
      take(('sail_a', 'sail_c', 'sail_d'), .014, .87, .74, low=99, offset=.054),
      take(FAN, .047, .61, .481, offset=.042, high=5900),
      take('pigeon_down', .084, .39, .582, low=320),
      take(('flag_d', 'flag_b', 'flag_c'), .114, .43, .656, low=178, release=.41),
      take(FLUTTER, (.333, .441), .59, .431, low=164), room=.48)

# Rope catches the gust, then whistling air pulls the streamer taut. This
# also plays in slow motion as the falling player turns to face the summit.
intro('wind', 2.22, .38,
      take('canopy', 0, .61, (1.08, 1.26), offset=(1.36, 7.74), low=268, high=4380,
           attack=.228, release=1.04),
      take(('ridge', 'ridge', 'gully'), .037, .77, (1.05, 1.23), low=365, high=2290, attack=.19, release=.84),
      take('looping', (.075, .39), .66, .567, low=195, high=2950, attack=.125, release=.323),
      take(('flag_d', 'flag_b', 'flag_a'), (.114, .363), .43, .653, low=223,
           high=3500, attack=.133, release=.42),
      take(('ridge', 'gully'), (.464, .638), .31, 1.53, reverse=True, low=469, high=5120,
           attack=.43, release=.461),
      take(('loft_a', 'loft_c', 'loft_b'), (.533, .879), .49, .59, low=157, high=2410,
           attack=.118, release=.483), room=.58, low=149)

# Three flashes fill the cut into the summit, then their echoes alternate
# around the climbing pair. Keep the distant weather behind the close sparks.
intro('thunder', 3.13, .333,
      take(('burst_b', 'burst_c', 'burst_a', 'burst_d'), .001, .96, (.96, 1.23),
           low=86, release=1.06),
      take(('burst_a', 'burst_b', 'burst_d', 'burst_d'), .003, .54, 1.43, low=420, high=5860,
           duration=.79, release=.46),
      take(('burst_a', 'peal', 'burst_b', 'roll'), (.177, .48), .53, 1.18,
           low=113, high=2370, attack=.17, release=1.19),
      take('roll', (.41, .68), .37, 1.44, offset=(0, .62), low=114, high=1200,
           attack=.32, release=.83), room=1.17)

intro('crackle', .63, .50,
      take(ARC, 0, 1, .693, low=487),
      take(SPLINTER, .012, .55, 1.26, low=182),
      take('arc_chain', (.031, .092), .61, (.86, 1.27), offset=(.03, .634),
           duration=(.13, .21), low=1360, high=7410, attack=.014, release=.072),
      take(('arc_b', 'arc_a', 'arc_c', 'arc_d'), (.137, .226), .64, .84, low=480),
      take(ARC, (.241, .317), .39, 1.34, low=823, high=8930), room=.27)

# The first grip is at 5.3 seconds. A double knuckle over a yielding coat
# should read even with two wingbeats and the rising wind on either side.
intro('snatch', 1.02, .62,
      take('fan_d', .002, .91, .67, offset=.027),
      take('peg_a', .017, .59, .38),
      take('jacket', 0, .72, .89, offset=.421, low=231, high=5450, release=.306),
      take('sail_a', .009, 1.05, .86, offset=.086, low=88),
      take('fan_b', .081, .62, .43, offset=.037, high=4730),
      take('strap', .093, .79, .89, offset=.653, high=5730, release=.259),
      take('tug', .178, .42, 1.19, low=339, high=5400),
      take('gather_b', .226, .69, 1.14, low=119), room=.39)

# The right arm breaks free, reaches up and strikes the toe.
intro('struggle', 1.15, .55,
      take('tug', 0, .86, 1.33, low=261, high=5920),
      take('strap', .003, .84, 1.17, offset=.243, high=5930, release=.24),
      take('cape_a', .012, .63, .97, low=136),
      take('sleeve_c', .248, .77, 1.13),
      take('jacket', .285, .71, 1.26, offset=.324, high=6300, release=.237),
      take('sleeve_b', .585, .67, 1.16, release=.131),
      take('reed_c', .72, .42, .85, reverse=True, high=4950), room=.23)

intro('wand_strike', 1.18, .65,
      take('peg_c', 0, 1, .34),
      take('fan_b', .004, .83, .78, offset=.031),
      take('skin', .006, .85, 1.39),
      take('thud_a', .009, .76, .69),
      take('ice_a', .013, .61, .78),
      take('arc_c', .04, .64, .76, high=8020),
      take('bead_c', .067, .27, .36, high=4450),
      take('tam', .017, .45, .626, low=577, high=3840, release=.74), room=.57)

intro('fling', 1.07, .58,
      take('peg_b', .004, .61, .46),
      take('fan_a', .023, .77, .83, offset=.041),
      take('sleeve_a', .019, .86, .72, offset=.02),
      take('tug', .031, .64, .83, low=273, high=4700, release=.212),
      take('loft_c', .026, .97, 1.13, offset=.136, low=125),
      take('looping', .143, .74, .91, reverse=True, low=187, high=5730),
      take('flag_c', .254, .47, 1.46, low=242), room=.34)

# A roll through snow without a wand. The second shoulder and the boots
# come round in just over a second, already cutting away to the perch.
intro('crash', 1.78, .63,
      take('boot_b', 0, .72, .56, low=90),
      take('shovel_a', .003, .98, .61),
      take('snow_c', .008, .91, .69),
      take('sail_c', .016, .97, .59, offset=.063, low=91),
      take('down', .066, .67, .86, offset=.114, low=183, high=4700, release=.412),
      take('snow_a', .19, .69, .69, low=183),
      take('shovel_d', .331, .76, .91),
      take('puff', .392, .74, 1.15),
      take('snow_b', .568, .72, .86),
      take('jacket', .431, .62, 1.32, offset=.241, high=6350, release=.231),
      take('snow_d', .957, .47, .82),
      take('boot_c', 1.054, .55, .89), room=.44)

# The Space landing leaves time to brush down the coat. Two short tugs
# in each animation, separated by three story ticks at half speed.
intro('snow_step', .39, .46,
      take(SNOW, 0, .95, .98, release=.052),
      take(BOOT, .002, .79, .84, low=129, high=2400),
      take('puff', .003, .33, 1.32, low=101, high=2090))

intro('cuff_tug', .56, .54,
      take('tug', 0, .84, 1.23, duration=.212, low=330, high=6800, release=.086),
      take('sleeve_a', .008, .47, 1.61, duration=.214, release=.087),
      take('glove', .017, .54, 1.51, offset=.413, duration=.173, high=6200, release=.06),
      take('tug', .289, .82, 1.34, offset=.25, low=326, high=6430, release=.091),
      take('sleeve_c', .29, .38, 1.56, release=.079))

intro('collar_snap', .52, .56,
      take('jacket', 0, .86, 1.44, offset=.411, duration=.206, high=7140, release=.09),
      take('fan_d', .008, .74, 1.43, offset=.036),
      take('snap_a', .023, .42, 1.37, high=7030),
      take('sleeve_b', .273, .59, 1.52, offset=.037, release=.081),
      take('jacket', .284, .67, 1.71, offset=.657, high=6420, release=.113),
      take('snap_d', .298, .51, 1.29, low=570), room=.113)

# Weight hits the stone just before the name appears. Follow the sliding
# claws into the wing folds underneath the title, leaving the last word
# to the bronze.
intro('roc_lands', 2.68, .62,
      take('thud_b', 0, .88, .44),
      take('sail_d', .003, .95, .57, offset=.08, low=92),
      take('shovel_b', .004, .84, .55, low=172, high=4640),
      take('skin', .009, .97, 1.25),
      take('boot_d', .011, .73, .56, low=110),
      take('chip_b', .048, .63, .54),
      take('claw_scrape', .066, .54, .81, offset=.476, duration=.84, low=149, high=891, release=.344),
      take('scree_b', .109, .66, .98, high=5720, release=.64),
      take('loft_b', .364, .67, .54, low=97),
      take('flag_b', .45, .48, .72, low=222, release=.45),
      take('flutter_a', .866, .42, .39, low=161),
      take('gather_a', 1.129, .63, .72, low=135),
      take('pigeon_up', 1.285, .42, .49, high=4100, release=.33), room=.81)


def inside_cloud(rng, index):
    """A listener loop for an arbitrarily long pause between the two skies."""
    # The trees run in opposite directions. Slower gusts cross above them.
    # Let rain patter against one shoulder at a time.
    wind = bank.mix(
        rng, index, 15, .29,
        take('canopy', 0, .52, .72, offset=.18, low=245, high=3720, pan=-.76,
             envelope=((0, .87), (4.4, 1.02), (6.6, .32), (9.21, .91), (12.33, .38), (15, .97))),
        take('canopy', 0, .53, .69, reverse=True, low=213, high=4160, pan=.74,
             envelope=((0, .64), (4.1, 1.19), (6.7, .36), (10.31, .93), (12.52, .41), (15, .93))),
        take('ridge', .15, .61, .81, low=293, high=3200, pan=.36, attack=.69, release=.94),
        take('ridge', 1.17, .43, .633, low=234, high=2910, pan=-.55, attack=1.05, release=.83, reverse=True),
        take('roll', 1.33, .48, 1.12, low=145, high=1310, pan=.18, attack=.87, release=1.53),
        take('rain', 2.49, .42, .86, low=436, high=5760, pan=-.71, attack=1.36, release=1.57),
        take('gully', 3.13, .40, .67, low=333, high=3720, pan=.63, attack=.89, release=1.08),
        take('flag_b', 4.72, .42, .57, low=259, high=2370, pan=-.12, attack=.68, release=.86),
        take('rain', 5.09, .58, .83, low=431, high=7290, pan=.67, attack=1.15, release=1.79),
        take('peal', 5.48, .27, .91, low=163, high=1640, pan=-.41, attack=1.21, release=1.39),
        take('ridge', 6.71, .41, .743, low=278, high=2650, pan=-.58, attack=.93, release=.83),
        take('ridge', 7.3, .51, .96, low=341, high=3170, pan=.37, attack=.68, release=.61, reverse=True),
        take('flag_c', 8.51, .36, .53, low=218, high=2740, pan=.28, attack=.53, release=.71),
        take('roll', 8.9, .36, .97, offset=.47, low=147, high=970, pan=.23, attack=1.24, release=1.65),
        take('gully', 9.32, .26, .633, low=295, high=2960, pan=-.41, attack=1.16, release=1.21),
        take('rain', 10.48, .51, .86, low=559, high=6210, pan=-.52, attack=1.34, release=1.41),
        take('peal', 11.93, .23, .95, low=184, high=1640, pan=-.35, attack=.98, release=1.34),
        take('flag_a', 12.56, .38, .47, low=241, high=2130, pan=.61, attack=.52, release=.73),
        take('melt', 5.67, .37, 1.07, low=435, high=6290, pan=-.32, attack=.56, release=.87),
        take('ripple_c', 6.082, .25, 1.53, low=267, high=2590, pan=-.68),
        take('ripple_d', 6.23, .23, 1.73, low=341, high=3610, pan=.29),
        take('ripple_b', 11.807, .22, 1.19, low=322, high=3120, pan=.81),
        take('melt', 11.23, .37, .91, low=423, high=6690, pan=.62, attack=.69, release=1.21),
        stereo=True, low=117)

    # Fold three seconds from beyond the head back into the take, then put
    # the file boundary at a quiet joint in *both* channels for Vorbis.
    n = samples(12)
    k = len(wind) - n
    fade = np.sin(np.linspace(0, np.pi / 2, k))[:, None]
    wind[:k] = wind[:k] * fade + wind[n:] * fade[::-1]
    wind = wind[:n]
    power = (wind * wind).sum(axis=1)
    seam = np.argmin(power + np.roll(power, 1))
    peak, rms = levels(wind)
    return np.roll(wind, -seam, axis=0) * min(.32 / peak, .081 / rms)


bank.custom('cinematic.storm_roc_intro.cloud_wind', inside_cloud)

# A falling flute call over hand drums, answered by the bird. The
# overblown start of a note is part of the call, as is the player's
# slight pitch bend down through it. The frame drums quicken as the
# player is lifted and drop out to leave room for the close shrieks.
def drums(*strokes):
    for at, level, speed, pan in strokes:
        yield take('skin', at, level, speed, pan=pan)


def rims(*strokes):
    for at, level, speed, pan in strokes:
        yield take('rim', at, level, speed, low=156, high=5070, pan=pan)


intro('aerie', 13.08, .447,
      # Look around the stand. The world gong may already be fading out.
      take('gong', 0, .46, .683, pan=-.17, attack=.27, release=2.26),
      take('tam', .06, .33, .547, pan=.39, offset=.202, duration=4.1,
           low=139, high=2450, attack=.68, release=1.64),
      take('canopy', 0, .19, .885, pan=-.76, low=274, high=4130, attack=.34, release=2.22),
      take('canopy', 0, .18, .878, pan=.83, reverse=True, low=291, high=3840, attack=.52, release=1.21),
      take('flute_skip', .437, .79, .46, pan=.32, low=226, high=3900, attack=.195, release=.448),
      take('pipe', 1.706, .57, .996, pan=-.41, duration=1.68, attack=.132, release=.81),
      take('flute_rise', 2.292, .43, .522, pan=-.16, offset=.175, low=212,
           duration=1.65, attack=.331, release=.882),
      take('peal', 2.06, .36, 1.24, pan=.46, low=136, high=1920, attack=.62, release=.64),
      *drums((1.43, .45, 1.28, .06), (2.92, .53, 1.27, -.19), (3.276, .34, 1.72, .25)),
      *rims((3.474, .27, .53, -.34), (3.674, .22, .481, .41)),
      # The dive and the grip, followed by the climbing spiral.
      take('bell', 4.16, .38, .768, offset=.071, pan=.18, attack=.28, release=1.59),
      take('loft_c', 4.288, .42, .687, offset=.061, duration=1.08, low=119, high=2640,
           reverse=True, pan=-.61, attack=.48, release=.17),
      take('gong', 5.305, .47, 1.027, pan=.24, attack=.048, release=1.67),
      take('rain', 5.592, .25, .71, low=350, high=4940, pan=-.66, attack=.87, release=1.1),
      take('flute_call', 6.307, .64, .348, low=169, high=2690, pan=.32, attack=.25, release=1.48),
      take('flute_skip', 7.887, .65, .393, pan=-.52, low=185, attack=.146, release=.617),
      take('pipe', 9.136, .52, .747, pan=-.27, duration=1.45, attack=.156, release=.627),
      *drums((5.33, .89, 1.24, 0), (5.981, .39, 1.53, -.18), (6.352, .41, 1.65, .22),
             (6.832, .78, 1.25, .03), (7.47, .61, 1.35, -.1), (7.98, .87, 1.26, .13),
             (8.461, .42, 1.65, .23), (8.934, .86, 1.24, -.08), (9.37, .48, 1.68, .22),
             (9.785, .59, 1.56, -.14), (10.158, .72, 1.32, .14), (10.45, .97, 1.19, -.04)),
      *rims((5.816, .29, .463, .54), (6.194, .23, .482, -.53), (7.133, .34, .434, .48),
            (7.731, .36, .498, -.58), (8.247, .34, .543, .61), (8.696, .38, .542, -.37),
            (9.17, .33, .477, .51), (9.572, .43, .521, -.38), (9.976, .44, .53, .47),
            (10.331, .49, .61, -.37)),
      take('gully', 8.86, .31, .71, pan=.58, low=346, high=2860, attack=1.02, release=.97),
      # The eye contact, then the white flash.
      take('tam', 10.45, .41, .524, low=155, high=2520, pan=.22, attack=.044, release=1.25),
      take('roll', 10.775, .37, 1.32, low=116, high=1330, pan=-.46, attack=.75, release=.62),
      take('bell', 11.24, .46, .751, offset=.027, reverse=True, low=117,
           high=2680, pan=.37, duration=1.34, attack=.58, release=.096),
      take('tam', 11.641, .46, .773, reverse=True, low=244, high=3520, pan=-.47,
           duration=.951, attack=.45, release=.064),
      room=1.78, stereo=True, low=58)

# Open sky. Carry the flight rhythm across a pause of unknown length.
# The first line belongs to the Roc, the answering line to its passenger.
intro('storm_bed', 17.70, .441,
      take('canopy', 0, .24, .87, offset=.57, pan=.77, low=236, high=3220,
           attack=.36, duration=12.06, release=2.19),
      take('canopy', .014, .25, .926, pan=-.84, reverse=True, low=274, high=3110,
           attack=.24, duration=12.03, release=1.73),
      take('gong', .017, .49, .681, pan=-.18, attack=.071, release=2.32),
      take('flute_rise', .709, .82, .349, pan=-.38, low=143, high=3140, attack=.224, release=1.64),
      take('flute_stop', 1.972, .62, .341, pan=.52, low=188, high=3790, attack=.277, release=.671),
      take('pipe', 3.008, .55, 1.118, pan=.33, duration=1.48, attack=.235, release=.693),
      take('rain', 2.416, .28, .84, pan=-.75, low=446, high=5460, attack=.83, release=1.28),
      *drums((.093, .84, 1.32, .04), (.727, .48, 1.69, .21), (1.167, .72, 1.24, -.15),
             (1.794, .64, 1.61, .15), (2.091, .42, 1.71, -.31), (2.569, .98, 1.29, .08),
             (3.24, .47, 1.46, .19), (3.76, .84, 1.25, -.15), (4.286, .77, 1.32, .19),
             (4.827, .51, 1.54, -.18), (5.326, .64, 1.72, .09), (5.631, .39, 1.39, -.22)),
      *rims((.481, .28, .46, .41), (1.342, .33, .489, -.47), (2.278, .31, .54, .58),
            (2.928, .43, .484, -.46), (3.474, .46, .49, .45), (3.989, .53, .54, -.43),
            (4.558, .37, .593, .44), (5.1, .47, .456, -.51), (5.475, .43, .52, .46)),
      take('tam', 4.401, .36, .723, pan=-.57, reverse=True, duration=1.493,
           low=246, high=3120, attack=.54, release=.082),
      # The strike cuts the drums off. Free fall starts with a flam.
      take('bell', 5.941, .37, 1.147, offset=.065, pan=.19, high=2510, attack=.146, release=.91),
      take('roll', 6.39, .42, 1.23, low=142, high=1230, pan=-.17, attack=.838, release=1.38),
      take('rain', 6.926, .33, 1.23, low=417, high=5840, pan=.67, attack=.81, release=.92),
      take('tam', 7.551, .44, .656, pan=.28, low=129, high=3100, attack=.048, duration=4.46, release=2.26),
      take('flute_skip', 7.881, .75, .461, pan=.45, low=147, attack=.204, release=.45),
      take('pipe', 8.958, .54, .991, duration=1.51, pan=-.35, attack=.168, release=.814),
      take('flute_call', 9.223, .33, .514, offset=.252, pan=-.37, low=207, attack=.32, duration=2.75, release=1.49),
      take('gong', 9.177, .37, 1.014, pan=.08, low=114, attack=.29, duration=2.85, release=1.76),
      *drums((7.484, .67, 1.73, -.27), (7.547, .98, 1.23, .05), (8.128, .77, 1.31, -.09),
             (8.455, .51, 1.66, .29), (8.971, .95, 1.29, 0), (9.459, .48, 1.41, -.17),
             (10.03, .46, 1.24, .11)),
      *rims((7.811, .42, .57, -.47), (8.323, .29, .539, .45), (8.723, .36, .454, -.32),
            (9.211, .33, .434, .28)),
      # Only weather carries on under the landings. Their close-ups run
      # to different lengths. Even the shortest cut finishes after this.
      take('canopy', 10.32, .20, .771, offset=3.14, pan=-.71,
           low=247, high=3540, attack=1.46, release=1.72),
      take('canopy', 10.31, .19, .926, offset=.246, reverse=True, pan=.77,
           low=226, high=3700, attack=1.12, release=1.45),
      take('rain', 11.15, .15, .762, pan=-.52, low=491, high=4480, attack=1.39, release=1.58),
      take('roll', 12.73, .23, .91, pan=.27, low=125, high=1150, attack=1.64, release=1.89),
      take('ridge', 14.148, .24, .701, low=261, high=2610, reverse=True,
           pan=-.28, attack=.99, release=1.08),
      take('gully', 15.22, .17, .645, low=290, high=3420, pan=.45, attack=.89, release=1.14),
      room=1.87, stereo=True, low=57)

intro('title', 3.28, .505,
      take('tam', 0, .92, .543, high=4920, pan=.11, release=1.46),
      take('bell', .004, .96, .771, high=3970, pan=-.06, release=1.44),
      take('skin', .007, .88, 1.24),
      take('gong', .038, .71, .675, pan=-.35, attack=.082, release=1.42),
      take('gong', .061, .43, 1.022, pan=.66, attack=.251, release=1.25),
      take('flute_skip', .109, .797, .465, pan=-.44, low=204, high=4670, attack=.136, release=.421),
      take('pipe', 1.083, .61, .996, pan=.31, duration=1.83, attack=.261, release=.96),
      take('flute_rise', .938, .71, .522, pan=.18, offset=.053, low=208, attack=.207, release=1.13),
      take('tam', .914, .53, .644, offset=.086, low=126, high=3490, pan=-.67, attack=.25, release=1.64),
      take('flute_call', .789, .33, .347, offset=.331, pan=-.39, low=167, attack=.58, release=1.33),
      *drums((.446, .64, 1.75, .17), (.759, .59, 1.46, -.22), (.964, .97, 1.29, 0)),
      *rims((.682, .31, .47, .52), (.891, .43, .58, -.48)),
      room=1.83, stereo=True, low=55)
