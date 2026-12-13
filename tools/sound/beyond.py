"""The travel journal, the unaligned wand and the Space school.

Recorded actions carry the timing. Sitting a chess piece on a board and
snapping a pencil stay close to their everyday scale. Stretching the time
between a marble's bounces gives a gravity well a much larger radius.
"""

from foley import Bank, take

bank = Bank('beyond')
SOUNDS = bank.sounds

# The guide. Thumb on paper, a dry wooden contact, the weight of a seal.
# The two bearing knocks are already pitched up by the map.
bank.cue('ui.wand.bearing', .222, .706,
         take('knock', rate=.88),
         take('paper', .006, .18, 1.2, duration=.067), room=.11)

bank.cue('ui.wand.select', .116, .627,
         take(('piece_a', 'piece_b', 'piece_c'), rate=(1.35, 1.5)),
         take(('tab_a', 'tab_b', 'tab_c'), .008, .66, 1.99),
         take('vellum', .013, .145, 1.3, offset=(.033, .067)), low=125)

bank.cue('ui.wand.page', .343, .611,
         take(('page_a', 'page_b', 'page_c'), rate=(1.22, 1.29)),
         take('vellum', 0, .797, 1.09, offset=(.01, .07), duration=.158),
         take('paper', (.02, .036), .42, 1.129, duration=.164),
         take('riffle', .021, .335, 1.316, offset=(.019, .344),
              duration=.21, attack=.03, release=.106, high=6210),
         low=110, high=11800)

bank.cue('ui.wand.confirm', .375, .51,
         take('stamp', rate=1.184),
         take('press', .002, .47, .987, duration=.158),
         take('book', .002, .28, 1.244, offset=.106),
         take('peel', .134, .22, 1.04), room=.168)

# Fan the pages into the sweep of a hand across grand piano strings.
# The plucked guitar lands on G, with D and E still on the swarmandal.
bank.cue('ui.wand.level_up', 2.38, .49,
         take('riffle', .004, .465, 1.25, low=114),
         take('grand', .007, .485, 1.69, low=175, duration=1.38, release=.722),
         take('drone_string', .28, .24, .939, release=.17),
         take('guitar', .49, .51, 1.174, release=.42),
         take('high_string', .72, .61, .947, release=.53), room=.69)

# Before choosing a school the beam is a single fraying thread. Hear
# the tension release, followed by the smaller pieces coming away.
SPLITS = ('splinter_a', 'splinter_b', 'splinter_c')
ELASTIC = ('elastic_a', 'elastic_b', 'elastic_c')
bank.cue('spell.none.fractured_beam.cast', .643, .594,
         take(SPLITS, rate=(.557, .671), high=8420),
         take(ELASTIC, .001, 1.063, 1.21, duration=.286, release=.134, high=5170),
         take('graphite', (.079, .113), .437, (.63, .762), high=7540),
         take('harmonics', .042, .114, .696, offset=(.866, .991),
              duration=.424, attack=.096, release=.201, high=4150),
         take('fall', .018, .113, .734, offset=(.482, .609),
              duration=.309, attack=.046, release=.171, high=3440),
         take('strain', .014, .487, (.712, 1.023), duration=.203, offset=.019, high=4290),
         take(SPLITS, .143, .371, (.883, .992), high=7850, duration=.14, release=.064),
         room=.397)

# The descending pitch on the black star is a real pressure wave in
# frozen lake ice. At contact, loose scales turn back toward the core,
# which is a pinpoint again at .45 s in BoltFx.
SNAPS = ('cup_a', 'cup_b', 'cup_c')
CHIPS = ('ice_chip', 'ice_rattle', 'ice_split')
FROST = ('ice_snap', 'ice_fold', 'ice_press')
BOUNCES = ('bounce_first', 'bounce_pair', 'bounce_stop')
bank.cue('spell.space.singularity_bolt.cast', .56, .591,
         take(('floe_arc', 'floe_skip', 'floe_fork'), .005, .88, (.841, .943),
              low=118, release=.155,
              envelope=((0, 1), (.138, 1), (.36, .21), (.47, 0))),
         take(SNAPS, .001, .867, .441, low=200, high=6400),
         take(CHIPS, .003, .512, .731, low=235, high=6710,
              duration=.283, release=.158),
         take('seal', .003, .683, 1.328, low=90, duration=.118),
         room=.23, low=86)

bank.cue('spell.space.singularity_bolt.impact', .721, .474,
         take(FROST, rate=(.545, .648), low=155, high=7600,
              duration=.361, release=.189),
         take(BOUNCES, .016, 1.16, .62, duration=.125, high=4600, low=105),
         take(CHIPS, .036, .32, (.52, .72), duration=.405,
              high=5900, reverse=True, release=.014),
         take('harmonics', .061, .10, (.449, .57), offset=(2.1, 2.74),
              duration=.36, attack=.125, reverse=True),
         take('cork', .025, .464, .57, duration=.19),
         take(SNAPS, .439, .26, (.68, .851), duration=.084, high=5840),
         room=.338)

# A blink takes the attack away from a pane of glass and swallows
# the rest. Leave a brief hole in the middle. The wooden stop on a
# failed attempt shuts before the rift gets a chance to open.
bank.cue('spell.space.blink_rift.cast', .858, .555,
         take('seal', 0, .54, 1.09, low=75, high=3500),
         take(('plate', 'slivers'), 0, .955, (.45, .61), offset=.042,
              duration=.122, low=310, high=7700, reverse=True, attack=.104, release=.006),
         take('cork', 0, .645, 1.47, duration=.125, reverse=True, attack=.078, release=.008),
         take(SNAPS, .168, .716, .45, high=5930),
         take('skin', .164, .98, 1.77),
         take('rake', .165, .098, 1.68, offset=.37, reverse=True,
              attack=.031, release=.319, duration=.531),
         take(CHIPS, .167, .473, .549, low=485, high=6580, release=.294, duration=.493),
         take('floe_double', .181, .21, .71, duration=.338,
              low=80, reverse=True, attack=.14, release=.05),
         room=.543)

bank.cue('spell.space.blink_rift.fail', .384, .47,
         take('plate', 0, .64, .74, offset=.042, duration=.069,
              low=333, high=6720, reverse=True, attack=.036, release=.004),
         take('cork', 0, .59, 1.47, duration=.073, reverse=True, attack=.037, release=.008),
         take('knock', .079, .97, .61, high=1730, release=.13),
         take('peel', .098, .341, .71, release=.061), room=.13)

# Déjà Vu photographs a moment and winds the mechanism back to it.
# The first mark is played at .65. Successive cracks push it to 1.85.
# A real mantel clock gives the 15-tick warning. The movement returns
# to the same shutter in the last frames of ClockFx's .52 s rewind.
BEADS = ('beads_a', 'beads_b', 'beads_c')
bank.cue('spell.space.deja_vu.mark', .407, .407,
         take('shutter', 0, .70, .793),
         take('ticks', .013, .86, .888, high=5300),
         take('pocket', .055, .415, 1.15, offset=.238, duration=.28, high=7230),
         room=.258, high=8620)

bank.cue('spell.space.deja_vu.arm', .821, .484,
         take('tock', 0, .94, 1.02),
         take('mantel', 0, .819, .773, duration=.737, release=.297),
         take('ticks', .256, .443, 1.422),
         take('tock', .437, .447, 1.476),
         take('ticks', .566, .433, 1.612),
         take('tock', .652, .41, 1.83), room=.324)

bank.cue('spell.space.deja_vu.shatter', .687, .518,
         take(('mirror', 'advance', 'shutter'), 0, .82, .625, high=5920),
         take(('pane', 'slivers', 'plate'), .009, .637, .667,
              duration=.446, release=.178, high=6100),
         take(BEADS, .019, .453, .819, duration=.461, release=.138),
         take(('crown', 'pocket', 'ratchet'), .038, .436, .87,
              high=6080, duration=.446, release=.176),
         room=.299)

bank.cue('spell.space.deja_vu.trigger', .789, .418,
         take(('turn', 'release'), 0, .653, .8,
              duration=.475, reverse=True, high=5980, release=.038),
         take('mantel', .052, .303, .867, duration=.374,
              attack=.303, reverse=True, release=.011),
         take(('advance', 'mirror'), .257, .695, .963, reverse=True, high=5620),
         take('ticks', .424, .84, .664),
         take('shutter', .416, .672, .771, high=6200), room=.335)

# The double. A tossed marble, glass pulled up to the shoulders, and
# the copy itself. There are two perspectives on the same sound at a
# swap, one played into the cut and its reflection on the other side.
CLUSTERS = ('cluster_a', 'cluster_b', 'cluster_c')
bank.cue('spell.space.astral_double.cast', .797, .561,
         take('spring', 0, .967, .585, high=2740, duration=.19, release=.073),
         take('bead_slide', .01, .774, .867, offset=.096,
              high=6450, duration=.438, release=.241),
         take('cluster_a', .017, .161, .498, offset=.319,
              attack=.038, reverse=True, duration=.544, release=.213),
         take('rake', .078, .214, .633, offset=.416,
              attack=.115, reverse=True, duration=.472, release=.193),
         take('cork', .02, .576, .654, duration=.128), room=.667)

bank.cue('spell.space.astral_double.chime', .992, .609,
         take('seal', 0, .763, 1.26),
         take(BEADS, .003, .63, .894, high=6720, release=.214, duration=.312),
         take(BEADS, .164, .337, 1.12, high=5370, reverse=True, duration=.333, attack=.226),
         take('cluster_b', 0, .181, .558, offset=.318, duration=.519,
              attack=.172, release=.072, reverse=True),
         take('chandelier', .045, .159, .346, offset=(.464, .698),
              duration=.604, attack=.311, release=.213, high=4000),
         take('harmonics', .048, .194, .621, offset=(1.103, 1.324),
              duration=.606, attack=.076, release=.277),
         take(BOUNCES, .442, .457, .51, duration=.156, high=2110),
         take('cluster_c', .433, .082, .734, offset=.219,
              duration=.414, attack=.041, release=.219), room=.683)

bank.cue('spell.space.astral_double.teleport', .888, .541,
         take('cork', 0, .521, .763, duration=.089),
         take(BEADS, .004, .637, .886, duration=.193, high=7220, reverse=True),
         take('plate', .014, .656, .644, offset=.078,
              duration=.151, attack=.072, release=.021, reverse=True),
         take(CLUSTERS, .002, .177, .58, offset=.073, duration=.251, release=.087, reverse=True),
         take(CLUSTERS, .168, .112, .441, offset=.135, duration=.489, attack=.072, release=.258),
         take('seal', .201, 1, 1.224),
         take('timpano', .166, .242, 1.1, offset=.244, duration=.507,
              attack=.106, release=.251, reverse=True),
         take(SNAPS, .182, .695, .538, high=6950),
         take('bead_scatter', .178, .503, .74, offset=(.43, .743),
              duration=.417, attack=.032, release=.29), room=.612)

# Gravity Well. The body is rubber circling a bowl, with a harder
# marble tumbling inwards. Keep its live accelerando. The same contacts
# run back out as soon as the caster collapses the well.
bank.cue('spell.space.gravity_well.cast', .752, .57,
         take('toss', 0, .678, .716, duration=.203, high=5060, release=.112),
         take('rim', .034, .081, .567, offset=.327,
              duration=.269, release=.139, reverse=True, low=190),
         take('orbit', .023, .481, .823, duration=.492, reverse=True,
              attack=.106, release=.219, high=981),
         take('timpano', 0, .718, 1.318, offset=.345, duration=.479,
              attack=.062, release=.223, reverse=True, high=935),
         take('beads_c', .042, .324, .627, reverse=True, duration=.271, attack=.111),
         take('skin', .002, .681, 1.397, high=1490),
         take('coil', .029, .72, .478, offset=.034,
              duration=.363, attack=.043, release=.154, high=5730), room=.483)

# The first few contacts are porcelain. As the marble speeds up, its
# bright ring gives way to softer, more closely spaced bounces on wood.
bank.cue('spell.space.gravity_well.land', 2.294, .586,
         take('orchestra', 0, .879, .851, duration=.557, release=.245, high=2780),
         take('spiral', .062, .317, .361, offset=.614,
              low=108, high=1425, duration=1.812, release=.715,
              envelope=((0, 1), (.46, .956), (.78, .683), (1.337, .465))),
         take('orbit', .017, .162, .69, duration=1.173, high=658, attack=.097, release=.546),
         take('timpano', .026, .352, 1.291, duration=1.313,
              offset=.395, attack=.336, release=.656),
         take('bead_scatter', .106, .24, .518, reverse=True,
              duration=.985, high=4300, release=.468),
         take('bounce_stop', .143, .292, .369, offset=.022,
              duration=1.502, release=.578, high=3520), room=.814)

# The burst follows the buildup by eight ticks. End 34 ms early.
bank.cue('spell.space.gravity_well.collapse_charge', .366, .55,
         take('spheres', 0, .672, 1.63, duration=.35, reverse=True, release=.019),
         take('floe_far', .037, .887, .926, duration=.325, reverse=True, attack=.129),
         take('spiral', 0, .269, .411, offset=.957, duration=.355, high=3500, attack=.053),
         take('slivers', .106, .558, .616, duration=.249, reverse=True, attack=.138),
         room=.068)

bank.cue('spell.space.gravity_well.collapse_burst', 1.903, .639,
         take('tube', rate=.59, high=6350, duration=.719, release=.326),
         take('skin', .022, .82, 1.292),
         take('spheres', .082, .487, .523, duration=1.02, high=3370, release=.562),
         take('chandelier', .078, .118, .222, offset=.378,
              duration=.715, high=3791, release=.489),
         take('glass_rain', .194, .216, .258, offset=.4,
              duration=.696, attack=.17, release=.342, high=3170),
         take('orbit', .049, .309, .461, duration=.887, release=.476, high=688),
         take('orchestra', .047, .514, .58, duration=.927, release=.455, high=2090),
         room=1.151, low=47)

# Shell Game. A pigeon lifting off, then four points of glass fanning
# apart. A decoy breaks on a string flick. Exiting the flock runs
# that flick backwards into the sudden stop of the contracting ring.
FLOCK = (('beads_a', .002, .436, .748),
         ('beads_b', .089, .388, .926),
         ('beads_c', .158, .371, 1.175),
         ('ice_chip', .23, .354, 1.474))
bank.cue('spell.space.starlings.cast', 1.074, .589,
         take('strain', .009, .926, .684, duration=.211),
         take('wing', .018, .803, 1.133, duration=.506, low=133, release=.121),
         take('grand', .024, .116, 1.974, offset=.73,
              attack=.084, duration=.797, release=.584),
         take('chandelier', .112, .142, .356, offset=.511, duration=.56,
              attack=.198, release=.262, high=4860),
         *(take(name, t, g, rate, duration=.157, high=6810, release=.072)
           for name, t, g, rate in FLOCK),
         take('pebbles', .052, .087, .457, offset=.082,
              duration=.565, attack=.09, release=.327, high=3920), room=.756)

bank.cue('spell.space.starlings.break', .511, .437,
         take(BEADS, 0, .831, 1.11, duration=.193),
         take(CHIPS, .003, .744, 1.036, duration=.178, reverse=True),
         take('pebbles', .012, .176, (.415, .6), offset=(.027, .15),
              duration=.225, high=4510, release=.127),
         take('chandelier', .061, .117, .253, offset=(.34, .669),
              duration=.261, attack=.065, release=.113),
         take('wing', .007, .526, 1.829, duration=.211, low=140, release=.111),
         take('coil', .097, .574, (.93, 1.22)), room=.303)

bank.cue('spell.space.starlings.pulse', .738, .515,
         take(FROST, rate=.722, duration=.283, release=.149, high=5890),
         take('pebbles', .06, .078, (.453, .61), offset=(.093, .247),
              duration=.318, attack=.115, reverse=True, high=5810),
         take('cork', .001, .624, .563, duration=.215),
         take('coil', .007, 1.031, .482, high=4500, duration=.375,
              reverse=True, attack=.069, release=.011),
         take(CLUSTERS, .066, .105, .643, offset=(.135, .372), duration=.361,
              reverse=True, low=198, high=3450, attack=.125, release=.073),
         take(SNAPS, .355, .54, .751, duration=.126, high=5980),
         take('wing', .319, .693, 1.59, duration=.216, low=130, release=.115),
         room=.46)

# Hollow Purple. The stars travel in opposite directions on an upright
# piano, crossing over a tremolo on double bass and a timpano played
# with a rubber ball. The listener rises ten blocks away from the first
# strike. Let that take keep growing as the two foreground passes play.
bank.cue('spell.space.hollow_purple.charge', 3.08, .683,
         take('orchestra', 0, .236, .934, high=2410, duration=.434),
         take('slap', .002, .201, .887, high=2170, duration=.318),
         take('pane', .003, .121, .518, duration=.492, release=.223, high=4690),
         take('fall', .007, .124, .716, duration=1.312, attack=.286, release=.567, high=4020),
         take('bass_bow', .008, .438, .774, duration=2.974, offset=.326,
              attack=.157, release=.123, high=482,
              envelope=((0, .26), (.714, .465), (1, .32), (1.538, .641),
                        (2, .412), (2.535, .9), (3, 1.29))),
         take('rake', 1.052, .289, .442, duration=1.912, attack=.861, release=.163, high=3850),
         take('timpano', .195, .841, .929, offset=.175, duration=2.793,
              reverse=True, attack=.926, release=.17),
         take('floe_far', 2.711, .543, 1.231, duration=.273,
              reverse=True, attack=.121, release=.021),
         take('slivers', 2.084, .327, .521, duration=.905,
              reverse=True, attack=.435, release=.027, high=4960), room=.859)

bank.cue('spell.space.hollow_purple.charge_chime', .936, .612,
         take(('beads_c', 'beads_b'), .002, .426, .713, release=.139, high=5630, duration=.247),
         take(('cluster_b', 'cluster_c'), .006, .112, .511, offset=.13, duration=.618,
              attack=.138, release=.247, reverse=True, high=2840),
         take('bounce_rush', .008, .48, .723, duration=.339, release=.123, high=3160),
         take('high_string', .018, .129, .638, duration=.721, attack=.037, release=.331),
         take('chandelier', .042, .167, .377, duration=.519, offset=(.388, .597),
              attack=.084, release=.23, reverse=True),
         take('coil', .047, .592, .593, duration=.378, attack=.058, reverse=True, high=2950),
         take('floe_pressure', .089, .441, 1.291, duration=.477,
              attack=.155, high=3150, release=.219), room=.739)

# Hold for half a second. Pull the whole take shut before the launch.
bank.cue('spell.space.hollow_purple.charge_peak', .417, .655,
         take('floe_pressure', .034, .644, .919, duration=.319,
              attack=.095, reverse=True, release=.022, high=4490),
         take('skin', .003, .796, 1.63, duration=.347, attack=.093, release=.024, reverse=True),
         take('chandelier', .013, .104, .301, duration=.335, release=.088, high=5790),
         take('spheres', .002, .431, 1.124, duration=.337, reverse=True, release=.019),
         take('rake', .001, .241, 1.239, offset=.184, duration=.319, attack=.131, release=.027),
         take('seal', .293, .61, 1.312), room=.138)

# The falling sweep answers the rise. The first sound across the tunnel
# is the crack of a glacier, the second the echoes underneath a lake.
bank.cue('spell.space.hollow_purple.launch', 2.799, .719,
         take('glacier_echo', .001, .846, .693, high=6680),
         take('slap', .002, .598, .587, low=74, high=3540),
         take('plate', .008, .412, .512, duration=.747, release=.371, high=6150),
         take('orchestra', .012, .892, 1.126, high=3640),
         take('floe_far', .016, .946, .533, offset=.154, high=5160, release=.654),
         take('glacier_calve', .098, .428, .931, offset=.831,
              duration=.993, attack=.053, release=.583, high=1090),
         take('timpano', .009, .824, .961, offset=.206, duration=1.741, attack=.096, release=.79),
         take('fall', .011, .182, .26, offset=.157,
              duration=1.633, attack=.1, release=.766, high=3410),
         take('ice_fold', .182, .314, .396, duration=1.174, release=.621),
         take('slivers', .155, .274, .316, duration=1.428, attack=.192, release=.689, high=4930),
         room=1.891, low=43)

# The orb moves thirteen blocks between sounds. Overlap two opposing
# cascades of broken ice by .336 s, with loose glass passing the listener
# at different points in each take. The launch carries the low note.
bank.cue('spell.space.hollow_purple.loop', .836, .61,
         take(('ice_press', 'ice_snap'), 0, .485, .354,
              offset=.113, low=108, high=4120, reverse=True),
         take(('ice_fold', 'ice_press'), .012, .432, .433,
              offset=(.086, .147), low=96, high=4370),
         take('floe_far', 0, .287, (.61, .82), offset=(.26, .42), high=1260, release=.138),
         take(('ice_chip', 'ice_rattle'), (.001, .32), .328, (.317, .438),
              offset=.042, duration=.493, high=5380, release=.129),
         take('bead_slide', 0, .456, (.486, .715), offset=(.066, .82), low=118, high=4350),
         take(('slivers', 'tube'), (.005, .134), .177, (.319, .441), offset=(.314, .498),
              high=3630, attack=.107, release=.077, reverse=True),
         take('bead_scatter', 0, .382, .535, offset=(.142, 1.169), high=3580, reverse=True),
         take(('bounce_first', 'spring'), .022, .203, (.382, .526),
              offset=(.056, .195), high=1220),
         take(('ice_split', 'ice_chip'), (.272, .544), .533, (.438, .719),
              offset=.031, high=4830, release=.091, duration=.327, reverse=True),
         room=.752, low=93, overlap=.336)

# The core reaches a point in .25 s. The lens expands at .35 s.
bank.cue('spell.space.hollow_purple.collapse_implode', .294, .611,
         take('floe_pressure', 0, .619, 1.12, duration=.256,
              attack=.068, reverse=True, release=.013, high=6120),
         take('skin', 0, 1.13, 1.262, duration=.26, attack=.087, reverse=True, release=.019),
         take('plate', .009, .744, .519, duration=.264,
              attack=.106, reverse=True, release=.013, high=6320),
         take('rake', .004, .251, 1.925, offset=.366,
              duration=.26, attack=.065, reverse=True, release=.04), room=.083)

bank.cue('spell.space.hollow_purple.collapse_boom', 2.971, .739,
         take('tube', 0, .768, .483, duration=.927, release=.418, high=6220),
         take('slivers', .021, .479, .763, duration=.971, release=.477, high=7110),
         take('floe_pressure', .012, .923, .833, offset=.168, high=4580),
         take('skin', .008, .918, 1.586, high=3290),
         take('glacier_echo', .117, .548, .415, high=4120, release=.919),
         take('orchestra', .188, .594, .617, high=2310),
         take('glacier_calve', .282, .467, .742, offset=.398,
              duration=1.486, attack=.446, release=.661, high=1430),
         take('timpano', .109, .427, .554, offset=.195,
              duration=1.726, attack=.21, release=.823),
         take('rake', .167, .298, .352, offset=.305,
              duration=1.748, attack=.317, release=.868, high=3550),
         take('bead_scatter', .451, .337, .492, offset=.421,
              duration=1.716, attack=.192, release=.791, high=4670),
         room=1.986, low=41)
