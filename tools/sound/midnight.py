"""The First Wizard, the death of the dragon, and the ink learning to walk.

The sky's low toll returns at the boots. Distant voices and three breaths
follow the folds into the copy. Only the two End edits play at the listener.
All the fighting, including the change at half health, plays in the world.
"""
from foley import Bank, take


bank = Bank('midnight')
SOUNDS = bank.sounds


def scene(action, seconds, peak, *parts, room=1.7, low=58):
    bank.cue('cinematic.end_intro.' + action, seconds, peak, *parts,
             room=room, low=low, stereo=True)


# F sharp, G, C sharp. The close double bass is already at F sharp.
# The small cello section plays G. Keep the finger noise in both.
def string(at, rate, gain, pan, length=2.1):
    return take('gut', at, gain, rate, pan=pan, duration=length, release=.32)


def answer(at, rate, gain, pan, length=1.47):
    return take('pluck', at, gain, rate, pan=pan, duration=length, release=.23)


# The sustained section plays G4. Use separate strokes, bow positions
# and lengths. The breath of the bow comes through between voices.
def cello(at, pitch, gain, pan, seconds, *, start=0, attack=.32, release=.59):
    return take('cello', at, gain, pitch / 392, pan=pan, offset=start,
                duration=seconds, attack=attack, release=release, high=4200)


def stroke(at, pitch, gain, pan):
    return take('short', at, gain, pitch / 392, high=4300, pan=pan)


# Three pitches belong to GREED. F sharp is the floor. G beats against its
# octave, C hangs a tritone above it. Keep the double bass in the centre
# and let the voices move in from the sides as the sky learns a human shape.
def undertone(at, length, gain, *, pitch=46.25, pan=0, start=.26, attack=.82, release=1.15):
    return take('cello', at, gain, pitch/392, pan=pan, offset=start,
                duration=length, attack=attack, release=release, low=32, high=810)


def toll(at, gain, pan, rate=1):
    # The softened drum gives the glass a heavy clapper. Two ringing edges
    # slowly go out of tune with one another in the chapel.
    return (
        take('kettle', at, gain*.49, .37*rate, pan=pan*.46, high=740, attack=.051, release=1.34),
        take('glass', at+.012, gain*.22, .127*rate, pan=pan, high=1510, attack=.081, release=1.42),
        take('piano', at+.033, gain*.44, .641*rate, pan=pan*.39, high=1190, attack=.03, release=1.78),
        take('soprano', at, gain*.41, .486*rate, pan=-pan, reverse=True,
             duration=3.76, low=150, high=1960, attack=1.61, release=1.28),
        take('bow', at+.077, gain*.25, .528*rate, pan=-pan, duration=3.84,
             low=305, high=2450, attack=.57, release=1.63),
        take('gut', at+.02, gain*.53, .501*rate, pan=pan*.19, high=560, attack=.021, release=.93),
    )


def breath(at, gain, pan, rate):
    # A reverse intake and a frayed string answering on the other side.
    return (
        take('sigh', at, gain*.52, rate, pan=pan, low=330, high=4150,
             attack=.31, release=.085, reverse=True),
        take('harmonics', at+.32/rate, gain*.73, rate*.723, pan=-pan*.74,
             duration=1.89, low=208, high=2000, attack=.42, release=1.26),
    )


# Let the first note hang past the arrival shot, through the dragon's
# first growl. The wings mark the distance from the island to the camera.
scene('island', 22.42, .391,
      undertone(0, 11.18, .82, attack=1.57, release=2.68),
      undertone(.26, 8.19, .49, pitch=92.26, pan=.31, start=.75, attack=2.01, release=2.19),
      take('thunder', 0, .54, .456, low=44, high=329, attack=1.08, release=1.89),
      take('sail_d', .88, .31, .53, pan=-.24, low=139, high=1260, attack=.06),
      take('harmonics', .08, .32, .418, pan=-.49, high=1030, reverse=True, attack=2.06, release=1.81),
      *toll(1.16, .97, -.49),
      # A thin, high answer to the low toll. It never resolves down to the bass.
      take('call', 1.91, .219, .754, pan=.27, reverse=True, low=237, high=3100,
           attack=1.26, release=1.61),
      take('sail_a', 2.76, .36, .58, pan=-.16, low=128, high=1540),
      take('alto', 2.55, .32, .484, pan=-.51, high=1730, attack=1.27, release=1.19, reverse=True),
      take('sail_b', 4.49, .36, .61, pan=.25, low=100, high=1720),
      *toll(4.74, .759, .62, 1.058),
      take('soprano', 6.23, .257, .701, pan=-.18, high=2850, attack=1.66, release=1.34),
      *toll(9.95, .69, -.29, .71),
      take('soprano', 4.36, .31, .343, pan=.36, low=96, high=1810,
           attack=1.65, release=2.02, reverse=True),
      take('pool', 5.11, .13, .67, pan=.26, low=260, high=1950, attack=.81, release=1.1),
      *breath(5.35, .31, -.81, .65),
      take('roll', 6.42, .49, .396, high=487, pan=-.11, attack=1.2, release=1.31),
      undertone(7.09, 8.61, .55, pitch=65.39, pan=-.15, start=.43, attack=2.65, release=1.87),
      take('bow', 7.5, .21, .265, pan=.52, low=158, high=2140,
           duration=6.48, attack=2.35, release=2.06, reverse=True),
      take('call', 8.68, .31, .367, pan=-.26, low=120, high=1880, attack=1.94, release=2.18),
      take('groan', 10.21, .32, .482, pan=.14, low=46, high=1020, attack=.89, release=.98),
      undertone(10.63, 11.6, .48, pitch=46.07, attack=2.74, release=2.29),
      undertone(11.11, 4.2, .42, pitch=98.05, pan=-.31, attack=1.65, release=.67),
      take('piano', 11.38, .57, .931, low=67, high=610, reverse=True, attack=1.4, release=.41),
      take('sigh', 14.08, .16, .598, pan=.61, reverse=True, high=4300, attack=.49, release=.084),
      # Distant upper strings start again under the creature's last pass.
      take('harmonics', 15.06, .28, .47, pan=.33, low=125, high=2190, attack=1.87, release=1.31),
      take('alto', 17.25, .33, .465, pan=-.37, attack=1.29, release=1.05, high=1620),
      cello(18.3, 130.4, .31, .19, 3.9, start=.92, attack=1.47, release=1.32),
      take('gliss', 19.1, .22, .361, pan=.23, high=1580, attack=1.68, release=.42, duration=3.13),
      room=2.68, low=34)

scene('arrival', 8.51, .396,
      take('sheet_c', 0, .28, 1.18, pan=.4, low=139, high=2680),
      take('fold', .06, .23, .87, pan=.24, low=228, high=2100),
      take('sheet_d', 1.12, .58, 1.07, pan=-.03, low=127, high=3150),
      take('sail_c', 1.53, .25, .69, pan=-.13, low=134, high=1710),
      take('sheet_a', 2.91, .74, .854, pan=-.4, low=102),
      take('canopy', 3.11, .27, .59, pan=-.28, low=117, high=1180),
      take('leather', 3.61, .16, .77, pan=-.56, duration=.72, high=3450),
      take('sheet_b', 4.78, .89, .826, pan=-.11, low=96),
      take('fold', 5.03, .42, .617, pan=.12, low=187),
      take('sail_b', 5.21, .25, .58, pan=.27, low=121, high=1600),
      take('groan', 5.53, .21, .86, pan=.25, high=1410, release=.36),
      take('sheet_c', 6.42, .91, .744, pan=.51, low=101),
      take('sail_d', 6.94, .38, .717, pan=.31, low=156, high=3140),
      take('wing_b', 6.61, .21, .6, pan=.47, low=125, high=1440),
      room=1.96)

# Wind up on the far right. The reversed wet draw and two leather edges
# meet 28 ticks in, just above the diving dragon. The floor hit is separate.
scene('whip', 2.48, .476,
      take('groan', 0, .29, .731, offset=.33, duration=1.32, pan=.57,
           low=96, high=1750, attack=.31, release=.22),
      take('stick', .08, .48, .77, duration=1.31, reverse=True, pan=.52,
           low=110, high=2460, attack=.48, release=.087),
      take('sigh', .49, .44, .546, reverse=True, pan=.42, high=3610, attack=.37),
      take('swing', 1.038, .73, .479, pan=.24, low=130, high=4620, release=.32),
      take('whip_b', 1.314, .71, .718, pan=.19, high=7320),
      take('lash_d', 1.341, .98, .622, offset=.054, pan=.13, high=6790),
      take('sail_c', 1.363, .57, .623, pan=.09, low=74, high=1210, release=.32),
      take('swirl', 1.49, .29, .873, pan=.1, high=2540, release=.28),
      room=1.14)

scene('lash', 2.61, .526,
      take('slab_c', 0, .91, .57, offset=.012, pan=.14, low=82, high=3020),
      take('clot_c', .006, .85, .53, pan=.18, high=6200),
      take('kettle', .011, .68, .392, duration=2.12, high=580, release=1.31),
      take('deep', .021, .89, .843, pan=.1, duration=1.62, low=123, high=4370, release=.64),
      take('grind_c', .042, .51, .813, pan=.05, low=120, high=2240),
      take('pour', .063, .32, .67, pan=-.13, high=4910, release=.46),
      take('swirl', .132, .53, .71, pan=.08, low=190, high=4270, release=.42),
      take('plop', .697, .36, .744, pan=.27, low=195, high=3700),
      take('bead', 1.079, .21, .533, pan=-.21, high=4250),
      room=1.58)

# The second arm catches and holds. A thin upper voice breaks above the
# chest sound, then the membrane tears free thirteen ticks after contact.
scene('wound', 2.95, .564,
      take('lash_a', 0, .94, .732, offset=.031, pan=-.39, high=7510),
      take('joint_a', .007, .81, .53, pan=-.35, high=4590, duration=.29, release=.11),
      take('drum_a', .011, .78, .486, offset=.019, pan=-.17, high=1130),
      take('twist', .058, .47, .812, pan=-.41, low=151, high=2360, duration=.66, release=.14),
      take('lion_c', .067, .99, .79, pan=-.28, low=82, high=2730, attack=.077, release=.18),
      take('neigh', .091, .63, .483, pan=-.19, low=268, high=3170, attack=.16, release=.51),
      take('roar', .137, .67, .803, pan=-.12, low=116, high=2450, attack=.29, release=.72),
      take('swing', .18, .33, .73, pan=-.32, reverse=True, duration=.64,
           low=320, high=3160, attack=.31, release=.12),
      take('leaf_b', .585, .82, .825, offset=.015, pan=-.36, high=5830, duration=.336, release=.13),
      take('clot_b', .63, .57, .706, pan=-.33, high=5580),
      take('leap', .654, .34, .772, pan=-.47, low=236, high=3170, release=.51),
      room=1.42)

# A single cough of fire crosses from the dragon to the barb in 16 ticks.
# Keep air around it for the much longer, sustained breath on the next pass.
scene('spit', 1.24, .477,
      take('match', 0, .53, .625, offset=.008, pan=.34, high=6190, duration=.37, release=.21),
      take('blast_a', .003, .92, .894, offset=.014, pan=.28, low=102, high=3580, release=.48),
      take('grunt', .009, .74, .926, pan=.31, low=104, high=3010, attack=.07, release=.28),
      take('lion_d', .012, .59, .771, pan=.37, low=80, high=2890, duration=.71, release=.34),
      take('torch', .028, .29, .88, pan=.19, low=146, high=4020, duration=.619, release=.27),
      take('fire', .031, .31, .714, pan=.19, low=306, high=6120, duration=.73, attack=.111, release=.36),
      take('flare', .079, .51, .94, pan=-.03, low=364, high=6310, duration=.66, release=.22),
      room=.76)

scene('repel', 2.33, .538,
      take('lash_b', 0, .73, .68, offset=.067, pan=-.23, high=6570),
      take('ice', 0, .29, .68, offset=.16, pan=-.21, low=124, high=2380, duration=.76, release=.39),
      take('blast_c', .004, .99, .782, offset=.016, pan=-.12, low=87, high=3870, release=.62),
      take('drum_c', .012, .72, .418, high=1120),
      take('pipe', .02, .71, .82, pan=-.09, low=103, high=2380, release=.56),
      take('leap', .036, .49, .691, pan=-.24, low=88, high=3660, release=.62),
      take('clot_d', .047, .57, .752, pan=-.23, high=6130),
      take('hiss', .069, .39, .562, pan=-.2, low=586, high=4380, duration=1.32, release=.66),
      take('thunder', .093, .69, 1.03, pan=.08, low=91, high=831, duration=1.67, attack=.127, release=.98),
      take('stick', .128, .47, .611, pan=-.38, low=131, high=3340, duration=1.24, release=.73),
      take('cinder', .19, .32, .53, pan=.21, low=702, high=7120, duration=1.54, release=.89),
      room=1.31)

# The pulse travels from the injured wing toward the shoulder. The leather
# creak gives way to one stifled flap at 1.5 seconds, four ticks before the cut.
scene('strain', 2.32, .444,
      take('leather', 0, .52, .769, offset=.139, pan=-.38, high=4820, attack=.2, release=.5, duration=1.39),
      take('bow', .143, .22, .547, pan=-.36, offset=.278, low=171, high=2090,
           reverse=True, duration=1.363, attack=.72, release=.15),
      take('swirl', .254, .28, .642, pan=-.23, high=2350, reverse=True, attack=.39, release=.13, duration=1.26),
      take('groan', .365, .65, .878, offset=.232, pan=-.21, low=119, high=1410, attack=.47, release=.26),
      take('stick', .53, .49, .937, pan=-.24, duration=1.11, low=170, high=3450, attack=.21, release=.51),
      take('heart_b', .768, .53, .872, pan=-.04, high=638),
      take('jaw', 1.291, .91, .708, pan=-.065, high=4090),
      take('sail_c', 1.431, .69, .755, offset=.041, pan=-.13, high=1820, duration=.43, release=.198),
      take('grunt', 1.49, .51, .746, pan=.03, low=102, high=1710, duration=.58, release=.29),
      room=.9)

# The damaged wing drags through stone between two pairs of braking wingbeats.
# A few chips keep skipping as the dragon lifts clear.
scene('skim', 2.21, .501,
      take('stone', 0, .87, .704, offset=.013, pan=-.27, low=101, high=4410),
      take('grind_b', .009, .77, .735, pan=-.18, high=1830),
      take('quarry/skid', .012, .8, .94, offset=.04, pan=-.13, low=196, high=5210, release=.32),
      take('quarry/slide_1', .064, .58, 1.14, offset=.18, pan=.08, high=2870, release=.18),
      take('quarry/scatter', .108, .52, 1.18, pan=.21, low=146, high=5860, release=.75),
      take('grunt', .18, .52, .603, pan=-.09, low=79, high=2210, release=.44),
      take('quarry/pebble_2', .574, .27, .79, pan=-.31, high=4340),
      take('brick', .871, .21, .753, pan=.49, high=4020),
      room=.97)

# The two close growls are exchanges between different cats and bears.
# The higher note of the cry is the start of a whinny, before the trill.
scene('dragon_growl', 5.0, .535,
      take(('moan', 'tiger'), 0, .98, .645, pan=-.19, low=78, high=3420, release=.35),
      take(('growl', 'neck'), .11, .87, .695, pan=-.28, low=108, high=3770,
           duration=1.68, release=.53),
      take(('lion_a', 'lion_b'), .51, .67, .716, pan=-.1, low=115, high=1940, release=.25),
      take('neigh', .84, .26, .312, pan=-.28, low=300, high=2380, attack=.37, release=.96),
      take(('sail_b', 'sail_c'), 2.12, .19, .726, pan=-.56, low=145),
      take('sheet_a', 1.597, .55, .81, pan=-.46, low=115),
      take('sheet_d', 3.252, .46, .77, pan=-.22, low=135),
      take('wing_c', 3.73, .3, .811, pan=-.25, low=169, high=1710),
      take('roll', 1.58, .51, .84, high=1800, attack=.96, release=.72),
      cello(1.61, 139, .58, .21, 2.96, start=.76, attack=.75, release=.78),
      room=1.93)

scene('wings', 1.83, .498,
      take(('sheet_d', 'sheet_b'), 0, .89, .897, pan=-.34, low=102),
      take(('sail_a', 'sail_b'), .256, .28, .52, pan=-.14, low=103, high=1750),
      take('fold', .2, .26, .69, pan=-.07, low=231, high=4300),
      take(('sheet_a', 'sheet_c'), .674, .66, 1.02, pan=-.37, low=127),
      take(('sail_c', 'sail_d'), .984, .23, .813, pan=-.08, low=147, high=2110),
      room=1.52)

# The fire starts left at the mouth. The first response is from the sky,
# just to the right. No continuous noise bed behind the separate jets.
scene('breath', 5.14, .575,
      take('blast_b', 0, .85, .65, pan=-.2, low=72),
      take('tiger', .008, .9, .533, pan=-.3, low=91, high=3210, release=.67),
      take('torch', .035, .92, .537, pan=-.17, low=141, high=4230),
      take('fire', .327, .48, .65, pan=.035, low=280, high=7040, attack=.36, release=.48),
      take('roar', .88, .47, .79, pan=-.26, low=181, high=2390, attack=.37, release=.7),
      take('thunder', 1.12, .72, 1.06, pan=.03, high=1730, low=110, attack=.21, release=.76),
      take('hiss', 1.83, .33, .74, pan=.26, high=5600, low=700, attack=.096, release=.41),
      take('firebed', 2.15, .28, 1.18, pan=.25, low=377, high=7900, attack=.36, release=.68),
      take('pipe', 3.18, .42, .81, pan=-.21, low=185, high=2380, release=.29),
      room=1.61)

# The jaws open in three waves. Choke the chord off just before the return shot.
scene('bloom_charge', 7.43, .421,
      take('deep', 0, .81, .82, pan=.18, low=163, high=4900, release=.64),
      take('bubble', .19, .28, .553, pan=.32, high=2050, attack=.28, release=.47),
      undertone(0, 6.95, .84, attack=.51, release=.39),
      take('roll', .86, .54, .439, pan=-.15, attack=1.38, reverse=True, release=.39, high=920),
      take('bow', 1.27, .38, .265, pan=.45, attack=1.68, release=.37, duration=5.53, high=2890),
      take('piano', 2.64, .51, .763, pan=-.13, reverse=True, low=41, attack=1.31, release=.34, high=1330),
      undertone(2.61, 4.28, .57, pitch=98.3, pan=-.35, start=.53, attack=1.66, release=.38),
      take('soprano', 2.98, .52, .484, pan=-.11, duration=3.93, attack=1.79,
           release=.29, reverse=True, low=116, high=2580),
      take('call', 3.67, .43, .503, pan=.22, low=202, high=2430, duration=3.21, attack=1.36, release=.29),
      take('pool', 4.77, .43, 1.37, pan=.09, reverse=True, low=275, high=4330,
           duration=2.11, attack=.91, release=.19),
      take('sigh', 6.67, .26, .91, pan=.59, reverse=True, attack=.28, release=.09, high=3820),
      room=1.57, low=34)

scene('countershot', 2.01, .61,
      take('lash_c', 0, .89, .67, pan=-.22, high=8100),
      take('ice', 0, .64, .77, offset=.068, pan=-.09, low=102, high=3470),
      take('blast_c', .042, .73, .84, pan=-.18, low=97, high=5160),
      take('clot_a', .05, .72, .68, pan=.17, high=4810),
      take('leap', .073, .78, 1.126, pan=.09, low=181, high=4090),
      take('whip_a', .55, .52, .717, pan=.31),
      take('kettle', .84, .43, .762, pan=.08, high=1900),
      room=1.05)

scene('drain', 3.54, .445,
      take('rake', 0, .3, .744, pan=-.42, low=261, high=4240, attack=.41, release=.53),
      take('waterfall', .38, .94, .883, pan=.23, reverse=True, duration=2.41,
           low=221, high=4640, attack=.32, release=.57),
      take('gut', 1.2, .78, 1.041, pan=-.27, reverse=True, attack=.61, release=.26),
      take('sail_d', 1.56, .59, .69, pan=.44, low=141),
      room=1.13)

scene('hurt', 1.17, .485,
      take(('lash_c', 'lash_d', 'lash_b', 'lash_a'), 0, .63, .68, pan=(-.17, .17), high=6350),
      take(('drum_c', 'drum_a', 'drum_b'), .023, .51, .575, low=97, high=1510),
      take(('lion_a', 'lion_b', 'lion_c', 'lion_d'), .004, .89, (.79, .95),
           low=96, high=2490, attack=.054, release=.22),
      take(('tiger', 'shriek', 'roar', 'growl'), .036, .55, (.372, .49), low=230, high=3800,
           attack=.133, duration=.778, release=.34, pan=(-.18, .18)),
      take(('leaf_a', 'leaf_b', 'leaf_c', 'leaf_d'), .11, .25, .91, pan=(-.37, .37), high=6500),
      room=.93)

# The captive dragon's last call starts as a snarl. The long high lament
# underneath it is a real elk call. Downbeats of the roll give way to the
# fast white rays in the last shot before the burst.
scene('death', 9.57, .548,
      # Beneath the scream, the low note and the first voice from the island
      # return in reverse. Both cut out just before the burst.
      undertone(.48, 8.24, .64, pitch=46.08, attack=1.9, release=.59),
      take('call', 3.84, .43, .746, pan=-.28, reverse=True,
           low=237, high=2980, attack=1.42, release=.95),
      take('growl', 0, .91, .57, pan=.12, low=88, high=3400, release=.26),
      take('roar', .22, .5, .59, pan=-.23, low=141, high=2180, release=.49),
      take('elk', .48, 1, .71, low=88, high=3900, attack=.37, release=1.03),
      take('neck', 1.66, .42, .79, pan=.21, high=2100, release=.63),
      take('harmonics', 2.18, .33, .719, pan=-.51, attack=1.36, release=.89),
      take('moan', 3.05, .39, .656, pan=-.04, low=103, high=2050, attack=.46, release=.81),
      take('fissure', 4.13, .36, .735, pan=.36, reverse=True, low=180, high=2570, attack=.42),
      take('roll', 4.31, 1, .545, pan=.03, low=78, high=2730, reverse=True, attack=1.78, release=.28),
      take('bow', 5.52, .4, .379, pan=.44, reverse=True, duration=3.31, attack=1.64, release=.64),
      cello(4.62, 130.6, .48, -.14, 4.16, start=.63, attack=1.86),
      take('soprano', 5.896, .33, .519, pan=-.23, reverse=True, duration=2.93, attack=1.59, high=2850, release=.39),
      take('rake', 6.84, .26, 1.13, pan=-.36, reverse=True, low=340, high=6130, attack=.81, release=.39),
      room=2.15, low=37)

scene('burst', 4.03, .705,
      take('blast_a', 0, 1, .535, low=73),
      take('stone', .009, .29, .382, pan=.07, high=3320),
      take('leaf_d', .011, .61, .51, pan=-.13, high=6170, release=.83),
      take('brick', .016, .75, .428, pan=.19, high=6090),
      take('blast_c', .117, .44, .79, pan=.13, low=97, high=4990),
      take('thunder', .018, 1.14, .873, low=76, high=2770, release=1.04),
      take('deep', .117, .42, .76, pan=-.22, low=238, high=5980, release=.77),
      take('glass', .194, .17, .388, pan=.45, low=313, high=3980, release=.45),
      take('fall', .29, .49, 1.067, pan=.29, low=210, high=5700, release=.46),
      take('pool', 1.21, .32, .88, pan=-.18, reverse=True, low=148, high=3740, duration=2.46, attack=.47, release=.74),
      take('sigh', 2.05, .22, .668, pan=.16, reverse=True, low=259, high=2980, attack=.16, release=.16),
      room=2.35, low=49)

# The retry holds for 7.5 seconds and the full cut for 4.5. Let only
# the breathing bass and the water continue through either cut.
scene('pool', 8.66, .341,
      undertone(0, 8.23, .79, pitch=46.09, attack=1.17, release=1.36),
      take('pool', .18, .49, .649, pan=.32, low=167, high=3830, attack=1.51, release=.83),
      take('bead', .91, .27, .456, pan=.47, high=2700),
      *toll(1.16, .79, -.61),
      take('alto', .56, .44, .485, pan=.29, low=82, high=1710, attack=1.36, release=.62, reverse=True),
      take('call', 1.14, .219, .742, pan=.52, high=2310, duration=3.19, attack=1.19, release=1.37),
      *breath(3.25, .36, -.6, .535),
      take('harmonics', 3.49, .36, .484, pan=-.29, duration=4.71, high=1390, attack=1.87, release=1.68),
      take('swirl', 5.22, .31, .51, pan=.49, low=154, high=2090, attack=.16, release=.75),
      take('plop', 6.56, .25, .532, pan=-.45, low=106, high=2120),
      room=2.54, low=34)

scene('sag', 4.31, .432,
      undertone(.012, 3.87, .64, pitch=46.51, attack=.68, release=.45),
      take('leather', 0, .5, .682, pan=.37, low=365, high=4830, attack=.11),
      take('groan', .13, .72, .528, pan=-.22, low=106, high=1730, attack=.56, release=.49),
      take('bubble', .26, .24, .566, pan=.2, low=119, high=2690, reverse=True, attack=.52, release=.39),
      take('waterfall', .76, .578, .769, pan=-.06, low=214, high=3310, duration=3.05,
           offset=.98, attack=1.13, release=.37),
      take('rake', 1.28, .38, .937, pan=-.44, attack=.19, low=186, high=3270),
      take('wing_b', 3.03, .81, .618, pan=.04, reverse=True, low=107),
      take('shake', 3.16, .37, 1.39, pan=.28, low=112, high=5360, attack=.14),
      room=1.54, low=36)

scene('splash', 2.95, .615,
      take('lash_a', 0, .57, .62, high=3670),
      take('deep', .012, 1, .752, low=123, high=7670, release=.62),
      take('drum_c', .04, .46, .658, high=1830),
      take('swirl', .49, .36, .633, pan=.54, high=4070),
      take('stick', .67, .39, .771, pan=-.49, high=6170),
      room=1.37)

# Each fold whips in from a different part of the sky. Let the human
# voice through the cloth just as the surge runs down its own strand.
def fold(at, pan, rate, wing):
    return (
        take(wing, at-.43, .48, .6*rate, pan=pan, reverse=True,
             duration=.93, attack=.34, release=.21, low=105, high=2430),
        take('sigh', at-.22, .38, .53*rate, pan=pan*.83, reverse=True,
             attack=.45, release=.14, low=270, high=4200),
        take('alto', at-.27, .38, .655*rate, pan=pan*.54, high=2180,
             duration=1.83, reverse=True, attack=.71, release=.75),
        take('drum_c', at+.67, .55, .69*rate, pan=pan*.16, low=39, high=480),
        take('heart_a', at+.79, .77, 1.66*rate, low=47, high=391),
    )


# The seven 'form' calls pick different little contractions. Time the
# pulse and the three descending folds from touchdown in both edits.
scene('spread', 15.61, .461,
      take('pour', .24, .43, .779, pan=.22, low=219, high=3910, attack=.29, release=.46),
      undertone(.07, 10.15, .83, attack=.82, release=2.43),
      take('roll', .59, .43, .479, pan=-.1, attack=1.25, release=1.02, high=711),
      take('pool', 1.22, .46, .691, pan=-.34, low=199, high=4390, attack=.42, release=1.19),
      take('step_c', 2.05, .62, .81, pan=-.28, low=100),
      take('step_a', 2.47, .74, .798, pan=.24, low=106),
      *toll(2.55, .59, .52, 1.058),
      take('soprano', 2.79, .36, .341, pan=-.34, attack=1.59, release=1.67, high=2270),
      undertone(3.68, 5.32, .49, pitch=92.22, pan=.14, start=.62, attack=1.98, release=1.8),
      take('waterfall', 4.66, .42, 1.008, pan=.31, low=229, high=3550, reverse=True, attack=1, release=.71),
      take('bow', 4.7, .32, .279, pan=.45, high=2370, duration=6.35, attack=2.04, release=1.8),
      take('twist', 5.58, .36, .46, pan=-.09, low=120, high=1550, attack=.38),
      # The third note from the island returns in high harmonics as the edges split.
      take('call', 4.26, .423, .761, pan=-.52, high=3010, reverse=True, attack=1.27, release=1.68),
      take('bow', 5.23, .246, .52, pan=.24, high=2840, attack=.93, release=1.53),
      take('soprano', 6.06, .276, .731, pan=.18, reverse=True,
           low=205, high=2710, attack=1.37, release=1.02),
      *fold(6.05, -.82, 1.0, 'wing_b'),
      *fold(7.15, .82, .81, 'wing_c'),
      *fold(8.25, -.25, .714, 'wing_a'),
      # Once it fits inside the body there is no more space between the voices.
      undertone(8.18, 5.46, .69, pitch=65.31, start=.11, attack=1.54, release=.74),
      take('harmonics', 8.59, .4, .525, pan=-.31, reverse=True, high=2180,
           duration=4.75, attack=1.29, release=.74),
      take('heart_b', 9.89, .69, 1.77, low=53, high=480),
      take('soprano', 9.21, .341, .486, pan=.16, high=2400, duration=4.34, attack=1.68, release=.77),
      take('alto', 9.25, .29, .471, pan=-.4, high=2060, attack=1.22, release=.96),
      take('call', 10.27, .326, .761, pan=.32, high=2640, attack=1.42, release=.96, duration=3.48),
      take('heart_a', 10.81, .67, 1.88, low=49, high=530),
      take('gel', 11.58, .38, .968, pan=.26, high=6020, attack=.43, release=.31),
      take('heart_b', 11.65, .61, 1.86, low=46, high=571),
      take('gliss', 10.92, .36, .429, pan=-.35, high=2060, duration=2.92, attack=1.37, release=.56),
      take('heart_a', 12.38, .67, 1.88, low=51, high=610),
      take('heart_b', 13.02, .61, 1.93, low=56, high=640),
      take('sigh', 13.57, .39, .552, reverse=True, high=3570, release=.26),
      room=2.12, low=35)

scene('form', 1.84, .381,
      take(('gel', 'shake', 'stick', 'swirl'), .012, .69, (.61, .79),
           pan=(-.37, .37), low=221, high=5660, reverse=True, attack=.24, release=.27),
      take(('joint_c', 'joint_a', 'joint_b', 'joint_d'), .315, .52, (.65, .83), low=328, high=4180),
      take(('clot_a', 'clot_c', 'clot_b', 'clot_d'), .469, .57, .557, high=4380),
      take(('plop', 'step_b', 'heart_b', 'sail_a'), .535, .51, .792, pan=(-.13, .13), low=134, high=2580),
      take('pool', .582, .38, (.75, .88), offset=(.38, 2.36), low=181, high=4090,
           duration=.913, attack=.17, release=.43, pan=(-.42, .42)),
      room=1.11)

scene('strand', 1.53, .50,
      take('leather', 0, .71, 1.24, pan=-.31, low=214, high=6660, attack=.07),
      take('gliss', .014, .29, .428, offset=1.34, duration=1.353, pan=.26,
           reverse=True, attack=.49, release=.26, high=3470),
      take('pour', .21, .31, .912, reverse=True, low=131, high=4530, attack=.32, release=.17),
      take('lash_b', 1.149, .84, 1.04, pan=-.16, high=7210),
      room=.82)

scene('formed', 1.71, .534,
      take('bark_a', 0, .53, .735, pan=-.13, high=5180),
      take('heart_b', .014, 1, 1.71, low=52, high=590),
      take('drum_c', .031, .87, .591, high=470),
      take('gut', .041, .68, .501, high=547, duration=1.49, release=.96),
      take('gel', .39, .2, .798, duration=.41, pan=.45, high=2320),
      room=1.21, low=38)

# One last small sound at the player's ear. Leave the end of the shot empty.
scene('raise', 2.46, .375,
      take('sail_b', 0, .39, .759, low=201, high=2960),
      take('sigh', .079, .36, .587, reverse=True, pan=-.48, low=236, high=3650, release=.14),
      take('alto', 0, .36, .466, pan=.14, duration=1.53, high=1410, attack=.74, release=.62),
      take('heart_a', 1.013, .85, 1.68, low=52, high=712),
      take('sigh', 1.142, .255, .826, pan=.33, low=383, high=3880,
           offset=.07, attack=.093, release=.28),
      take('bow', .125, .31, .274, pan=.19, duration=1.54, low=170, high=2420,
           reverse=True, attack=.91, release=.39),
      room=.48, low=42)

# GREED. The low octave hits with the name. As each letter glitches the
# notes pull apart. Two singers drift in and out of tune across the octave.
LETTERS = ('clot_c', 'bark_c', 'clot_d', 'bark_b', 'clot_b')
scene('title', 7.58, .572,
      take('drum_c', 0, .83, .576, high=580),
      take('kettle', .009, .73, .375, high=1620),
      take('cello', .016, .51, .332, pan=-.4, offset=.58, duration=3.83, high=3100,
           attack=.062, release=2.47),
      take('soprano', .14, .322, .681, pan=.21, high=2350, reverse=True, attack=.64, release=1.76),
      take('short', .023, .51, .499, pan=.46, high=2550, attack=.048, release=1.02),
      take('piano', .031, .69, .949, low=41, high=968, release=1.12),
      take('thunder', .026, .77, .504, high=287, duration=5.6, release=2.04),
      undertone(0, 6.9, 1.03, attack=.083, release=2.53),
      undertone(.017, 4.66, .65, pitch=92.14, pan=-.31, start=.72, attack=.108, release=1.72),
      take('groan', .103, .49, .706, pan=.16, low=56, high=1470, attack=.16, release=.7),
      take('bow', .07, .43, .266, pan=.54, attack=.21, duration=4.67, high=2280, release=2.08),
      take('call', .071, .38, .369, pan=-.29, duration=5.47, high=1880, attack=1.09, release=2.19),
      take('alto', .448, .37, .484, pan=.27, high=1830, reverse=True, attack=1.06, release=1.42),
      take('rake', 1.04, .28, .574, pan=.36, low=340, high=4300,
           duration=1.64, attack=.75, release=.27, reverse=True),
      *(take(name, 2+.15*i, .43+.051*i, 1.13-i*.13, pan=-.52+i*.26,
             low=259, high=6120) for i, name in enumerate(LETTERS)),
      take('glass', 2.54, .14, .129, pan=-.47, high=1580, attack=.081, release=1.51),
      take('call', 2.26, .25, .728, pan=-.27, high=2230, reverse=True, attack=1.56, release=1.71),
      undertone(2.28, 4.44, .58, pitch=97.9, pan=.24, start=1.1, attack=1.32, release=1.87),
      take('harmonics', 2.2, .46, .486, pan=-.21, high=2200, duration=4.21,
           attack=1.12, release=1.87, reverse=True),
      take('soprano', 2.39, .34, .517, pan=.29, high=2530, duration=4.3, attack=1.39, release=1.88),
      take('sigh', 5.67, .16, .654, low=360, high=4250, pan=-.39, release=.32),
      take('heart_b', 6.25, .31, 1.61, low=46, high=623, release=.14),
      room=2.67, low=34)

# The body gives way in the world at half health. Everything below,
# even the musical outlines, is positional. A listener up close should
# hear the tiny breaks before the big ones.
JOINTS = ('joint_a', 'joint_b', 'joint_c', 'joint_d')
LEAVES = ('leaf_d', 'leaf_a', 'leaf_c', 'leaf_b')
CLOTS = ('clot_b', 'clot_a', 'clot_d', 'clot_c')
HIDES = ('sail_a', 'sail_b', 'sail_c', 'sail_d')
LASHES = ('lash_c', 'lash_d', 'lash_b', 'lash_a')
WHIPS = ('whip_d', 'whip_c', 'whip_b', 'whip_a')
STEPS = ('step_c', 'step_b', 'step_d', 'step_a')
BARK = ('bark_a', 'bark_c', 'bark_b', 'bark_d')
DRUMS = ('drum_a', 'drum_b', 'drum_c')
GRIT = ('grind_b', 'grind_d', 'grind_a', 'grind_c')
BLOCKS = ('slab_b', 'slab_c', 'slab_a')
TWIGS = ('twig_d', 'twig_b', 'twig_c', 'twig_a')
COALS = ('coal_a', 'coal_c', 'coal_b')
SNARLS = ('lion_b', 'lion_c', 'lion_a', 'lion_d')


def change(action, seconds, peak, *parts, room=.53, low=75):
    bank.cue('cinematic.first_wizard_transform.' + action, seconds, peak, *parts,
             room=room, low=low)


# The gasp and the first break, 31 ticks before the first spasm.
change('hurt', 1.58, .512,
       take('gasp', 0, .527, .599, offset=.017, low=145, high=3240, release=.19),
       take('grunt', .026, .717, .659, high=2570, attack=.034, release=.48),
       take('moan', .09, .56, .863, duration=1.33, low=96, high=3040, attack=.126, release=.54),
       take('sigh', .66, .325, .721, low=310, high=4900, release=.24),
       room=.85)

change('wrench', 1.42, .52,
       take('twist', .011, .94, .657, offset=.048, high=2240, release=.18),
       take('leaf_b', .027, .875, .546, low=118, high=5920),
       take('leather', .127, .39, .927, high=5100, duration=1.166, release=.37),
       take('clot_b', .419, .65, .78, high=3110),
       take('step_b', .833, .37, .782, low=174, high=3200))

# Crack and strain land together four times. A dry celery snap up close,
# a little wet rattle, then a delayed sharp intake. Each joint is different.
change('crack', .612, .555,
       take(JOINTS, 0, 1, (.49, .672), high=8590),
       take(('jaw', 'chew'), .009, .69, (.58, .689), offset=.104, duration=.383, high=6430),
       take(DRUMS, .021, .47, (.506, .68), high=1170, duration=.312, release=.124),
       take(CLOTS, (.055, .108), .42, (.634, .869), high=4010),
       room=.22)

change('strain', .829, .304,
       take(('grow', 'neck', 'growl'), .036, .532, (.609, .796), low=123, high=2380,
            duration=.632, offset=(.092, .274), attack=.07, release=.221),
       take('sigh', .095, .55, (.487, .695), reverse=True, low=296,
            high=3880, attack=.08, duration=.59, release=.247),
       take('leather', (.126, .174), .61, (.71, .91), offset=(.045, .784), low=213,
            high=3750, duration=.46, attack=.11, release=.202),
       room=.29)

# The last wrench holds. Its pitch rises for 16 ticks. The snap is the
# break in tension, followed by a fraction of a second in free fall.
change('stretch', .925, .468,
       take('groan', 0, .75, .947, offset=.445, high=2680, attack=.063, release=.078),
       take('leather', .026, .79, .683, offset=.218, high=5600, attack=.142, release=.137),
       take('gliss', .091, .34, .667, offset=.91, high=2500, reverse=True, attack=.361, release=.097),
       room=.19)

change('slide', .818, .399,
       take('stick', 0, .67, 1.31, low=213, high=5710),
       take('shake', .055, .49, .819, offset=.32, reverse=True, low=245, high=5120, attack=.21),
       take('wing_a', .156, .62, .713, reverse=True, low=112, high=1880, release=.16),
       room=.18)

change('snap', .978, .643,
       take('lash_b', 0, .74, .82, high=6770),
       take('jaw', .005, 1, .475, offset=.123, high=6960),
       take('twig_c', .008, .718, .561, offset=.023, high=6240),
       take('joint_a', .01, .69, .682, high=7170),
       take('drum_c', .014, .65, .45, high=1050, duration=.432, release=.131),
       take('leaf_a', .038, .64, .683, offset=.249, low=153, high=7240),
       take('clot_c', .236, .49, .598, high=4110),
       room=.57)

change('drop', .985, .541,
       take('sail_b', 0, .91, .726, low=94, high=2480),
       take('step_d', .004, .74, .536, offset=.024, high=3960),
       take('drum_a', .028, .58, .595, high=1370),
       take('step_b', .26, .49, .762, low=168, high=2580),
       room=.44)

change('splatter', 1.607, .453,
       take('leap', .003, .86, .896, high=5870, low=196),
       take('clot_a', .1, .68, .717, high=5420),
       take('stick', .189, .51, 1.123, low=230, high=5280),
       take('bead', .97, .32, .694, high=3010),
       room=.48)

# A glint of the island's rising semitone disappears with the face. The
# first pulse of the heart starts at 9.9 seconds, naked in the silence.
change('melt', 2.317, .517,
       take('growl', 0, .61, .79, reverse=True, low=96, high=2230, attack=.125, release=.472),
       take('gel', .027, .65, .815, low=272, high=6300, attack=.197, release=.364),
       take('pool', .171, .96, 1.22, duration=1.967, offset=.487, high=6950, low=134,
            attack=.39, release=.617),
       stroke(.045, 185, .31, 0),
       stroke(.521, 196, .32, 0),
       room=.72)

change('spread', 2.227, .38,
       take('swirl', 0, .73, .654, high=4160, low=118, release=.529),
       take('clot_c', .005, .36, .689, high=4320),
       take('waterfall', .219, .83, .799, offset=1.33, high=3670, low=199, attack=.276, release=1.083),
       take('plop', .8, .43, .663, low=171, high=3370),
       take('bubble', .951, .27, .565, offset=.518, low=155, high=2240, attack=.31, release=.535),
       room=.77)

# Two real stethoscope recordings. Reinforce first and second heart
# sounds separately so the space between them survives on small speakers.
change('heartbeat', .636, .479,
       take(('heart_a', 'heart_b'), 0, 1, 1.79, low=61, high=657),
       take('drum_a', 0, .558, .742, high=418, duration=.184, attack=.016, release=.119),
       take('drum_b', .18, .456, .614, high=469, duration=.197, attack=.013, release=.145),
       take(('step_a', 'step_c'), 0, .24, .724, high=957, duration=.215, attack=.017, release=.113),
       room=.28, low=57)

change('bend', .573, .389,
       take(('leaf_b', 'joint_d'), 0, .75, (.514, .639), high=5630, release=.18),
       take(('twist', 'groan'), .025, .63, .848, offset=.274, high=1790, attack=.074, release=.141),
       take(('chew', 'jaw'), .093, .69, .718, offset=.082, low=261, high=5450, release=.12),
       room=.265)

# Four events at tick 266. Bone first, the floor and the inverted pool
# follow. The high part of the voice belongs to the human copy. The low
# parts belong to the dragon. Leave the next call a different register.
change('rupture', 1.703, .509,
       take('leaf_c', 0, .83, .544, high=6480, offset=.049),
       take('lash_d', .009, .66, .693, high=5930),
       take('bark_c', .033, .632, .72, low=197, high=6520),
       take('leaf_d', .24, .59, .825, low=153, high=6940, release=.266),
       take('clot_a', .51, .514, .62, high=4180),
       room=.707)

change('burst', 2.185, .471,
       take('blast_b', .092, .95, .592, low=83, high=2550),
       take('thunder', .106, .85, 1.141, low=112, high=2290, attack=.043, release=.655),
       take('fall', .279, .584, 1.306, low=226, high=5040, attack=.201, release=.601),
       room=.82, low=65)

change('emerge', 2.545, .37,
       take('pool', 0, .862, .763, offset=.698, low=182, high=6500, attack=.198, release=.719),
       take('leap', .061, .676, .661, low=275, high=5230, release=.557),
       take('sail_a', .397, .534, .513, low=132, high=2540),
       take('sail_d', .79, .45, .593, low=164, high=2320),
       take('stick', 1.111, .39, .902, high=5290, release=.289),
       room=.91)

change('cry', 2.606, .557,
       take('shriek', .042, .87, .5, low=219, high=4550, attack=.183, release=.665),
       take('growl', .114, .78, .537, high=2630, attack=.053, release=.587),
       take('elk', .101, .75, 1.033, offset=.337, low=121, high=4540, attack=.29, release=.683),
       take('grow', .387, .57, .679, offset=.193, high=3140, duration=1.747, release=.601),
       room=1.19)

change('roar', 1.966, .606,
       take('bite', 0, 1, .946, high=4760, low=86, release=.415),
       take('tiger', .016, .78, .657, high=4580, low=94, release=.588),
       take('roar', .011, .756, .474, high=3400, low=125, attack=.036, release=.655),
       take('cry', .021, .46, .399, offset=.018, high=3980, low=234, attack=.091, release=.659),
       room=.957, low=69)

# First threat after the camera gives control back. One sharp draw,
# one turn and three separate tendrils, eight ticks apart.
change('charge', .846, .512,
       take('bark_b', 0, .591, .69, high=4360),
       take('twig_d', 0, .678, .629, offset=.02, high=6320),
       take('clot_b', .016, .572, .554, high=3690),
       take('wing_b', 0, .86, .75, reverse=True, low=109, high=2590),
       take('shake', .022, .74, .927, offset=.43, reverse=True, high=5930, attack=.077),
       take('short', .13, .526, .678, reverse=True, offset=.67, high=2940, attack=.365, release=.079),
       room=.282)

change('sweep', 1.72, .516,
       take('whip_b', .001, .81, .457, offset=.038, low=101, high=5670),
       take('canopy', .048, .83, .688, low=131, high=3280),
       take('sail_c', .201, .645, .638, high=4990),
       take('pool', .259, .621, 1.31, offset=.39, high=4980, low=219, attack=.19, release=.46),
       take('lash_c', .617, .47, .643, high=5100),
       room=.48)

change('strike', .869, .542,
       take('step_d', 0, .814, .63, high=2960),
       take('drum_c', .006, .78, .619, offset=.012, high=2400),
       take('clot_b', .029, .643, .52, high=4680),
       take('leaf_b', .06, .417, .86, high=5780),
       room=.339)

change('lash', .639, .484,
       take(WHIPS, 0, .832, (.592, .731), high=6510),
       take(LASHES, (.015, .039), .937, (.682, .935), offset=.021, high=7850),
       take(CLOTS, (.087, .153), .571, (.594, .836), high=5840),
       take(HIDES, .083, .64, .916, low=137, high=2640, release=.14),
       room=.275)


def cast(action, seconds, peak, *parts, room=.285, low=78, overlap=0):
    bank.cue('entity.first_wizard.' + action, seconds, peak, *parts,
             room=room, low=low, overlap=overlap)


# Through the copy's boots, a trace of the pool. The skin compresses
# before the weight lands. A breath catches when it gets hit.
cast('step', .409, .447,
     take(STEPS, 0, 1, (.768, .927), high=4260),
     take(CLOTS, (.014, .034), .318, (.732, .916), low=211, high=3900),
     take(HIDES, .043, .245, (1.013, 1.206), low=190, high=2890, release=.14),
     room=.085, low=111)

cast('hurt', .629, .492,
     take(CLOTS, 0, .745, (.619, .814), high=5050),
     take(STEPS, .007, .637, (.614, .782), high=3820),
     take(('grunt', 'lion_d', 'grow', 'lion_c'), .008, .612, (.738, .918), low=131, high=3140,
          attack=.018, duration=.386, release=.191),
     take('sigh', .012, .384, (.659, .917), low=249, high=4180, duration=.427, release=.254),
     take(('chew', 'stick', 'gel', 'shake'), .042, .488, (.748, .87), duration=.374,
          low=225, high=5340, attack=.047, release=.117),
     room=.238, low=105)

cast('engage', 1.507, .52,
     take('step_c', 0, .73, .61, offset=.021, high=2780),
     take('stick', .025, .554, .886, offset=.08, high=4650, reverse=True, release=.33),
     take('grow', .082, .64, .796, offset=.31, high=3060, release=.412),
     take('heart_a', .171, .914, 1.91, high=617, low=67),
     stroke(.048, 185, .58, 0),
     stroke(.238, 196, .521, 0),
     room=.584)

# Return the voice, the reverse of the intro's plucked phrase, and
# finally the drops. Nothing left behind after the last ripple.
cast('death', 4.309, .633,
     take('chew', 0, .711, .59, offset=.123, high=5620),
     take('grunt', .009, .71, .546, low=111, high=2790, release=.333),
     take('leap', .043, .83, .863, low=178, high=5700),
     take('elk', .089, .57, .768, offset=2.623, high=3440, attack=.195, release=1.034),
     string(.157, .75, .591, 0),
     take('leaf_d', .393, .58, .716, low=227, high=5140),
     take('pool', .571, .66, 1.094, high=4750, low=159, attack=.358, release=.977),
     answer(.799, 1, .55, 0),
     cello(.794, 196, .43, 0, 1.82, start=.371, attack=.469),
     take('shake', 1.201, .373, .62, high=3870, attack=.244, release=.677),
     string(1.534, 1, .612, 0),
     cello(1.532, 185, .56, 0, 2.176, start=1.31, attack=.238, release=1.061),
     take('clot_b', 2.217, .481, .53, high=4290),
     take('plop', 2.763, .396, .686, high=3280),
     take('bead', 3.193, .24, .477, high=2400),
     room=1.23, low=62)


# Embers. A ball strikes like a match, revolves and flies like a sling.
# The separate flare comes out of the wet shell at the impact point.
cast('fireball.kindle', 1.207, .532,
     take('match', 0, .816, (.634, .787), low=193, high=8210),
     take(('clot_c', 'clot_b'), .031, .439, .584, high=4680),
     take(('sail_c', 'sail_b'), .046, .571, .697, low=164, high=3430),
     take('fire', .075, .78, (.759, .963), offset=(.516, .818), low=320, high=8470,
          attack=.049, release=.171),
     take('pipe', .161, .42, (.608, .802), offset=.139, low=219, high=2880,
          reverse=True, attack=.247, release=.179),
     take('cinder', .192, .729, (.614, .857), offset=(.09, 1.12), high=7460),
     take(COALS, (.464, .554), .626, (.667, .893), high=7770),
     take(COALS, (.754, .852), .55, (.841, 1.118), high=7620),
     room=.211)

cast('fireball.cast', .842, .546,
     take(('lash_b', 'lash_c'), .002, .758, .768, high=6320),
     take(('whip_d', 'whip_b'), .005, .62, (.456, .595), low=173, high=5370),
     take('torch', .016, .634, (.84, .983), offset=.221, low=142, high=4510, release=.264),
     take('flare', .032, .766, (.819, 1.077), offset=.158, low=185, high=5870, attack=.024,
          duration=.564, release=.407),
     take(COALS, (.065, .147), .612, (.618, .783), high=7100),
     take('firebed', .104, .56, 1.058, offset=(.644, 1.486), low=392, high=7700, release=.245),
     room=.3)

cast('fireball.burst', 1.371, .57,
     take(('blast_c', 'blast_a', 'blast_b'), 0, 1, (.536, .689), low=81, high=3510),
     take(CLOTS, .043, .43, (.476, .617), high=4390),
     take(('leaf_b', 'leaf_c', 'leaf_a'), .038, .647, (.667, .834), low=155, high=6450),
     take('thunder', .018, .897, (.913, 1.109), offset=(.35, .46),
          low=93, high=2780, attack=.032, release=.627),
     room=.527)

cast('fireball.flare', 1.766, .416,
     take('flare', .074, .782, (.704, .84), offset=.185, low=156, high=5380,
          duration=.919, attack=.025, release=.656),
     take('fire', (.097, .135), .877, (.692, .825), offset=(.217, .671), low=288, high=7540,
          attack=.065, release=.492),
     take(COALS, (.187, .289), .75, (.457, .785), high=6800),
     take(COALS, (.334, .507), .628, (.68, 1.054), high=7390),
     take(COALS, (.654, .805), .493, (.869, 1.181), high=7220),
     take('cinder', .326, .651, (.771, .957), offset=(.12, .79), high=7740, low=332, attack=.141, release=.433),
     room=.363)


# Flame is the stolen breath. The first jet shares its downbeat with
# the jaws opening. Fresh takes meet every twelve ticks. Keep these
# bursts short and textured so the last tongue can go out with a hiss.
cast('flame.draw', .556, .447,
     take(('grunt', 'lion_c'), .006, .64, .799, low=146, high=2420, duration=.441, release=.161),
     take('sigh', 0, .917, .918, offset=.112, high=4550, low=288, reverse=True, attack=.046),
     take(('sail_b', 'sail_d'), .046, .645, .967, high=2260, low=115, reverse=True),
     room=.193)

cast('flame.kindle', .612, .414,
     take('coal_c', .009, .73, .738, high=7830),
     take('clot_a', .023, .5, .662, high=4590),
     take('fire', .047, .92, .897, offset=1.135, low=313, high=7110, attack=.064),
     take('torch', .091, .64, 1.131, offset=.174, low=236, high=4640, attack=.23, release=.096),
     room=.217)

cast('flame.release', 1.237, .548,
     take('blast_c', 0, .85, .813, low=101, high=3750),
     take('tiger', .008, .72, .831, low=125, high=3370, release=.53),
     take('torch', .017, 1, .792, low=186, high=4860, release=.33),
     take('coal_b', .08, .73, .608, high=7640),
     take('firebed', .114, .642, .938, offset=.044, low=277, high=7280, release=.483),
     room=.441)

cast('flame.jet', .82, .442,
     take(('firebed', 'fire', 'firebed'), 0, .973, (.678, 1.132), offset=(.34, 1.109),
          high=7360, low=312),
     take('thunder', 0, .721, (1.276, 1.617), offset=(.27, 1.41), high=1740, low=146),
     take('flare', 0, .564, (.687, .952), offset=(.036, .473), low=219, high=3950),
     take('cinder', .014, .638, (.604, .995), offset=(.133, 1.413), low=417, high=8000),
     take(COALS, (.136, .27), .538, (.676, .879), high=7560),
     take(COALS, (.365, .529), .646, (.771, 1.103), high=7260),
     overlap=.22, room=.12, low=116)

cast('flame.end', 1.024, .418,
     take('sail_a', 0, .49, .89, high=2890),
     take('gasp', .043, .183, .493, low=232, high=2780, reverse=True, attack=.17, release=.194),
     take('hiss', .125, .61, .873, high=4930, low=542, attack=.114, release=.549),
     take('coal_a', .295, .612, .597, high=6870),
     take('stick', .311, .431, .846, offset=.676, low=328, high=5040, release=.233),
     room=.273)


# Meteor. Bits of masonry rise into the flame and strike overhead.
# The player hears three seconds of falling weight. The last second
# brings the ignition down close, then a shower of falling stone.
cast('meteor.kindle', 1.112, .546,
     take(('grind_b', 'grind_d'), 0, .624, .643, low=176, high=3880),
     take('brick', .008, .761, (.43, .567), high=3920),
     take(('blast_b', 'blast_a'), .019, .646, .911, low=109, high=2710),
     take('firebed', .057, .694, .804, offset=(.758, 1.484), high=6980, low=328, attack=.098),
     take('rubble', .12, .717, (1.021, 1.162), reverse=True, low=135, high=6170, attack=.267),
     take('roll', .136, .641, .887, offset=1.378, high=2210, attack=.392, release=.247),
     take(COALS, .374, .57, .736, high=6870),
     room=.34)

cast('meteor.cast', 1.014, .564,
     take('lash_d', 0, .83, .63, high=5530),
     take('kettle', .022, .778, .716, high=2470, release=.366),
     take('slab_b', .061, .638, .611, low=113, high=3570),
     take('sheet_c', .079, .94, 1.228, high=3180, low=116),
     take('coal_c', .33, .613, .759, high=7000),
     room=.684)

cast('meteor.fall', 3.006, .607,
     take('fall', .002, .73, .775, reverse=True, low=184, high=5630, attack=.063, release=.343),
     take('rubble', .004, .446, .88, low=186, high=4980, duration=.648, release=.421),
     take('thunder', .034, .892, .927, low=141, high=2710, attack=.591, release=.181),
     take('kettle', .1, .673, .562, reverse=True, high=1930, attack=.379),
     take('rubble', .562, .568, .733, reverse=True, high=5210, low=214, attack=.768, release=.279),
     cello(.459, 185, .487, 0, 1.704, attack=.66),
     cello(1.346, 139, .491, 0, 1.677, start=1.21, attack=.47, release=.222),
     take('swing', 1.805, .673, .493, high=4110, low=143, attack=.147),
     take('blast_b', 1.95, .611, .988, reverse=True, low=121, high=4720, attack=.175),
     room=.591, low=92)

cast('meteor.burn', 1.152, .446,
     take('fire', 0, .881, .634, offset=1.176, low=288, high=7100, attack=.136, release=.21),
     take('pipe', .058, .472, .707, low=201, high=3280, release=.163),
     take('flare', .007, .848, 1.136, low=228, high=4550, attack=.072, release=.216),
     take('coal_c', .127, .632, .561, high=6530),
     take('coal_b', .384, .521, .727, high=7110),
     take('cinder', .459, .671, .84, low=537, high=7000, release=.19),
     room=.292)

# Impact can coincide with the pull of Gravity Well. Leave space for
# that call and put the weight in a second wave under the loose scree.
cast('meteor.impact', 2.336, .536,
     take('blast_b', .022, 1, .588, low=76, high=3440),
     take('brick', .013, .714, .467, high=3620),
     take('stone', .044, .282, .358, high=3090, low=123),
     take('slab_c', .051, .667, .632, low=81, high=2580),
     take('blast_a', .092, .66, .781, low=106, high=4370),
     take('thunder', .104, 1, .828, offset=.157, low=91, high=2710, attack=.042, release=.907),
     take('rubble', .287, .694, .637, low=166, high=5430, attack=.156, release=.517),
     room=.819, low=64)

cast('meteor.wake', 2.585, .379,
     take('leaf_c', .012, .634, .762, offset=.039, low=158, high=6880),
     take('firebed', .096, .783, .835, offset=.647, low=392, high=7220, attack=.134, release=.911),
     take('fall', .113, .792, .929, high=6190, low=193, release=.48),
     take('grind_d', .341, .417, .707, low=197, high=3630),
     take('coal_b', .59, .64, .517, high=6210),
     take('coal_a', .878, .493, .78, high=7220),
     take('cinder', .688, .653, .877, offset=.342, low=524, high=6750, attack=.208, release=.832),
     room=.677)


# Sky Shear is playable by ear. Trace three pale arcs, then release
# three blades fourteen ticks apart. Each starts on the same consonant.
# The travelling sound can change take and pitch independently of it.
cast('sky_shear.charge', .928, .525,
     take(('sail_a', 'sail_c'), 0, .76, .937, low=141, high=3780),
     take('short', .013, .531, .696, high=3640, duration=.431, release=.163),
     take(('whip_b', 'whip_c'), .024, .52, .717, high=5500),
     take(('sail_b', 'sail_d'), .271, .686, 1.108, low=165, high=4420),
     take('short', .243, .491, .894, high=4250, duration=.411, release=.19),
     take(('whip_c', 'whip_a'), .274, .564, .803, high=5930),
     take('fold', .471, .69, 1.231, offset=.365, low=298, high=5860),
     take('short', .512, .48, 1.052, high=4600, duration=.404, release=.194),
     take(('whip_a', 'whip_d'), .532, .637, .889, high=6420),
     take(CLOTS, .605, .395, .823, high=4130),
     room=.153)

cast('sky_shear.slash', .38, .473,
     take('lash_c', 0, .853, 1.047, high=7820),
     take('short', .006, .552, 1.046, high=3920, duration=.308, release=.186),
     take('whip_d', .018, .728, .858, high=6050),
     room=.146, low=134)

cast('sky_shear.release', .619, .522,
     take(WHIPS, .004, .69, (.448, .528), offset=.052, high=6340),
     take(('wing_a', 'wing_c', 'canopy'), .024, .922, (.833, 1.126), low=125, high=3940, release=.166),
     take(HIDES, .12, .626, (.85, .977), low=221, high=4760, release=.167),
     take('leap', .147, .453, 1.342, offset=(.315, .445), low=366, high=5310, attack=.052, release=.198),
     room=.165, low=121)

# The air gathers behind the copy. A sleeve whips up and the whole
# robe snaps taut before the dash. Save the drawn breath for Flame.
cast('waylay_dash.inhale', .53, .538,
     take(('joint_d', 'joint_b'), 0, .437, .867, offset=.019, high=5840),
     take(('sheet_b', 'sheet_c'), .001, .76, 1.33, offset=.23, high=3510, low=113, reverse=True),
     take(('whip_c', 'whip_a'), .017, .682, .674, low=154, high=5150, reverse=True),
     take(('wing_a', 'wing_c'), .031, .753, 1.194, low=121, high=3740),
     take('fold', .084, .611, 1.218, offset=.26, low=236, high=4710, attack=.051, release=.13),
     take('swing', .18, .863, .931, offset=.098, low=163, high=6530, release=.114),
     room=.187)

cast('waylay_dash.dash', .898, .581,
     take('sail_a', 0, .743, .82, low=131, high=2700),
     take('whip_b', .01, .479, .61, high=4830),
     take('sheet_d', .018, .786, 1.331, offset=.324, low=116, high=3160, release=.243),
     take('lash_a', .026, .63, .731, high=6430),
     take('fold', .041, .736, 1.443, low=239, high=5410),
     take('swirl', .147, .342, 1.429, low=218, high=3760, attack=.076, release=.492),
     take('sail_d', .104, .385, .917, low=146, high=3630),
     room=.388)

cast('waylay_dash.land', 1.086, .505,
     take('step_c', .006, .883, .641, offset=.024, high=3120),
     take('loam', .012, .613, .779, low=173, high=6110, release=.294),
     take('sheet_a', .028, .632, 1.221, offset=.386, high=2840),
     take('step_a', .23, .53, .846, low=157, high=4560),
     take('pool', .249, .52, 1.26, offset=1.713, low=249, high=3970, release=.28),
     room=.282)


# The warning plays where the upright fold of ink is *going*. A string
# swallowed at the old position appears a semitone higher at the new one.
cast('blink_rift.warn', .519, .55,
     take(('bead', 'clot_a'), 0, .48, .642, high=4470),
     take('leap', .009, .84, (.79, .89), offset=(.052, .223), reverse=True,
          low=166, high=5380, attack=.088, release=.075),
     take('pluck', .026, .819, .944, reverse=True, attack=.153, release=.082),
     take(('sail_c', 'sail_d'), .043, .453, 1.19, high=2470, reverse=True),
     room=.156)

cast('blink_rift.depart', .678, .467,
     take('gut', 0, .78, 1, low=96, high=2910, duration=.449, release=.204),
     take(('sail_a', 'sail_b'), .015, .711, 1.091, reverse=True, high=3570),
     take(('stick', 'shake'), .033, .678, .938, offset=(.094, .311), low=237, high=4360,
          reverse=True, attack=.078, release=.163),
     take(CLOTS, .058, .615, .719, high=4520),
     room=.193)

cast('blink_rift.arrive', .993, .523,
     take('step_b', 0, .834, .731, low=112, high=3760),
     take('deep', .031, .716, 1.492, offset=.175, high=5130, low=191, release=.306),
     take('pluck', .044, .776, 1, high=3910, release=.391),
     take('sail_a', .073, .572, .728, high=3720),
     take('gel', .183, .396, .994, offset=.135, high=5020, release=.332),
     room=.49)


# Gravity Well pulls pitch and perspective inwards. Piano strings bunch
# up at the rim and release into the lower notes of the End phrase.
cast('gravity_well.charge', .921, .551,
     take('piano', 0, .674, 1.171, high=2340, duration=.759, release=.445),
     take(('clot_b', 'clot_d'), .024, .627, .61, high=3880),
     take('rake', .026, .547, (.422, .491), offset=1.34, low=181, high=2930,
          reverse=True, attack=.117, release=.119),
     take('shake', .075, .525, .891, offset=(.068, .378), high=4940, reverse=True),
     take(('wing_a', 'wing_c'), .116, .761, .811, low=126, high=2540, reverse=True),
     room=.228, low=72)

cast('gravity_well.cast', 1.013, .54,
     take('kettle', 0, .619, .813, high=2490, release=.428),
     take('sail_b', .012, .83, .592, high=2250),
     take('swing', .02, .664, .671, high=5140),
     take('clot_a', .062, .65, .544, high=4100),
     take('ice', .009, .463, .568, offset=.075, low=173, high=2670, attack=.014, release=.185),
     take('harmonics', .152, .561, .822, high=2710, attack=.127, release=.416),
     room=.346)

cast('gravity_well.open', 2.1, .562,
     take('deep', 0, .687, .971, offset=.211, high=4420, low=121, release=.66),
     take('drum_c', .005, .812, .472, high=2200),
     take('piano', .022, .93, .972, high=2130, low=82, release=.88),
     take('groan', .113, .631, .633, reverse=True, low=132, high=2090, attack=.171, release=.854),
     take('fissure', .162, .337, .437, low=236, high=2360, attack=.183, release=.887),
     take('rake', .258, .315, .57, offset=.362, low=213, high=2750, attack=.477, release=.793),
     cello(.141, 139, .563, 0, 1.704, start=.272, attack=.127, release=.834),
     room=.721, low=63)

# Audible close to the centre only, for four seconds.
cast('gravity_well.shimmer', 4.099, .341,
     take('harmonics', .022, .663, .737, attack=.298, release=1.268, high=2430),
     take('rake', .191, .308, .509, low=354, high=2690, reverse=True, attack=.917, release=.978),
     take('pool', .453, .578, .924, low=251, high=3120, reverse=True, attack=.493, release=.836),
     take('bubble', 1.161, .172, .475, low=177, high=1810, attack=.43, release=.704),
     take('roll', 1.849, .542, .937, low=114, high=2030, attack=.84, release=.625),
     room=.858, low=103)

cast('gravity_well.close', .847, .486,
     take(('joint_a', 'joint_b'), .014, .724, .668, low=191, high=7290),
     take('gut', .019, .626, 1.484, high=2700, release=.379),
     take(('sheet_c', 'sheet_b'), .056, .629, 1.159, offset=.067, reverse=True, low=128, high=2830),
     take('rake', .109, .451, .781, offset=.671, reverse=True, high=3610, attack=.134, release=.137),
     take('roll', .097, .722, .903, offset=.847, high=2410, attack=.258, release=.123),
     take('leap', .132, .592, .913, offset=.139, reverse=True, high=4380, low=183, attack=.172),
     room=.184, low=109)

cast('gravity_well.collapse', 1.821, .553,
     take('kettle', 0, .763, .582, high=2070, release=.547),
     take('whip_c', .005, .7, .501, high=4850),
     take('blast_c', .023, .81, .643, low=78, high=2630),
     take('piano', .074, .79, 1.113, low=112, high=1640, attack=.083, release=.86),
     take('pool', .172, .514, 1.181, offset=.548, high=3890, low=216, release=.577),
     room=.819, low=63)

cast('gravity_well.fold', 1.263, .422,
     take('sail_d', 0, .79, .698, low=134, high=2990),
     take('clot_c', .053, .716, .584, high=4480),
     take('fissure', .103, .439, .491, offset=.276, low=193, high=2420, release=.534),
     take('sigh', .122, .321, .656, low=336, high=4010, reverse=True, release=.352),
     take('gel', .217, .392, 1.26, high=5040, release=.378),
     room=.479)


# Stone Wall. Little pieces fly overhead. Five different courses come
# up a tick apart. The lock is a separate call at that same position.
cast('stone_wall.charge', 1.072, .551,
     take('rubble', 0, .864, (.671, .784), offset=.047, low=123, high=5690, release=.233),
     take('drum_b', .006, .583, .565, low=85, high=1610),
     take(('grind_a', 'grind_b'), .039, .63, .547, low=167, high=5290, release=.214),
     take('brick', .249, .579, .578, high=3620, reverse=True),
     take('fall', .362, .712, 1.186, offset=(.192, .434), low=191, high=6300, reverse=True, attack=.27),
     take(('clot_b', 'clot_a'), .486, .47, .59, high=4140),
     take(('grind_c', 'grind_d'), .665, .462, .673, low=268, high=5190),
     room=.263)

COURSES = (
    ('brick', .417),
    ('slab_c', .613),
    ('rubble', .687),
    ('slab_b', .738),
    ('grind_a', .658),
)
cast('stone_wall.rise', 1.453, .559,
     *(take(piece, i * .05, .73, rate, low=132, high=4710, duration=.5, release=.197)
       for i, (piece, rate) in enumerate(COURSES)),
     take('thunder', .024, .923, .906, offset=.397, high=2280, low=94, release=.795),
     take('groan', .108, .646, .787, offset=.289, low=105, high=1560, release=.514),
     take('fall', .193, .609, 1.165, offset=.34, low=202, high=5100, release=.506),
     room=.43, low=67)

cast('stone_wall.lock', .989, .463,
     take('grind_a', 0, .517, .738, low=287, high=3850, reverse=True, duration=.308),
     take('blast_a', .216, .911, .754, low=104, high=2360),
     take('brick', .237, .79, .632, high=4190),
     take('slab_a', .299, .693, .68, low=126, high=3240, release=.097),
     room=.34)

cast('stone_wall.shatter', 1.933, .575,
     take('stone', .002, .392, .401, low=154, high=3240, release=.517),
     take('slab_c', .017, .759, .752, low=118, high=3340),
     take('blast_b', .015, .791, .716, low=81, high=2560),
     take('rubble', .041, .948, .893, low=113, high=6510, release=.407),
     take('fall', .098, .817, 1.267, low=166, high=6230, release=.349),
     take('brick', .23, .666, .473, high=4450),
     take('grind_c', .394, .54, .776, low=194, high=5020, release=.292),
     take('leap', .415, .666, .869, low=227, high=5530, attack=.128, release=.491),
     take('clot_b', .836, .494, .651, high=4950),
     room=.611)


# FaultlineSpell pitches this charge so the brick and drum at 0.55 s
# mark the aim lock. The final strike follows the wave,
# so its attack has to read even right up against the launch.
cast('faultline.charge', .935, .549,
     take('groan', 0, .69, .924, offset=.498, low=136, high=2570, release=.24),
     take(('grind_d', 'grind_b'), 0, .581, (.43, .536), low=228, high=4260),
     take(('bark_a', 'bark_c'), .033, .69, .546, high=5240),
     take('grind_c', .298, .615, .595, low=141, high=5210, reverse=True, duration=.313),
     take(('slab_b', 'slab_a'), .242, .621, .684, high=3240),
     take('ice', .497, .481, .712, offset=.047, low=108, high=2450, release=.23),
     take('brick', .545, .93, .547, high=5740, release=.168),
     take('drum_c', .555, .644, .552, high=2190, release=.151),
     room=.174)

cast('faultline.launch', 1.107, .579,
     take('blast_b', 0, .92, .703, low=86, high=2960),
     take('leaf_a', .005, .742, .592, offset=.304, low=166, high=6270),
     take('rubble', .021, .814, 1.062, low=127, high=5480, release=.196),
     take('fissure', .054, .634, .712, low=141, high=3180, release=.471),
     take('thunder', .076, .628, 1.056, offset=.304, low=108, high=2650, release=.417),
     take('slab_a', .151, .583, .528, high=3160),
     room=.354, low=71)

cast('faultline.erupt', .833, .509,
     take('brick', .002, .66, (.398, .731), high=4580),
     take(GRIT, .008, .724, (.552, .767), high=5180, low=195, release=.279),
     take(DRUMS, .01, .837, (.448, .658), high=2450, release=.3),
     take('rubble', .067, .699, (.713, 1.241), offset=(.13, .545), low=122, high=4950, release=.318),
     take(BLOCKS, (.054, .093), .703, (.547, .744), low=98, high=5530, release=.167),
     room=.273)


# The flytrap makes one heavy coil of vines, a short snarl, then
# snaps shut. A miss still makes the dry snap. Wet crunch and a pulse
# coming back through the vine are specific to a successful bite.
cast('thornbite.coil', .855, .523,
     take(('bark_d', 'bark_b'), 0, .66, .645, high=6370),
     take(('twig_b', 'twig_c'), .001, .614, .681, offset=.016, high=6470),
     take('twigs', .006, .648, .957, high=7130, reverse=True),
     take('leather', .016, .586, .847, offset=(.162, .468), low=199, high=4540, release=.121),
     take(('leaf_d', 'leaf_c'), .038, .874, .741, low=126, high=6810),
     take('grow', .063, .483, .711, offset=.651, high=2640, attack=.093, release=.145),
     take('pods', .237, .542, .724, offset=(.392, .857), low=251, high=6710, attack=.169, release=.077),
     take('jaw', .459, .62, .647, offset=.112, high=5390),
     room=.203)

cast('thornbite.bite', .49, .453,
     take(('bark_b', 'bark_c', 'bark_d'), 0, .61, (.681, .848), high=7180),
     take(('grunt', 'lion_d', 'neck'), .008, .542, (.661, .883), low=145,
          high=2910, attack=.023, release=.237),
     take(('leaf_a', 'leaf_c', 'leaf_b'), .013, .752, (.715, .898), low=168, high=6580, release=.219),
     take(TWIGS, .033, .683, (.458, .616), high=6530),
     room=.196)

cast('thornbite.recoil', .711, .321,
     take('twist', 0, .608, .936, offset=.157, low=121, high=1870, reverse=True, release=.24),
     take('dig', .016, .568, .753, offset=.312, low=173, high=5470, reverse=True, attack=.136, release=.236),
     take('pods', .068, .487, .659, offset=1.045, low=321, high=4970, release=.252),
     room=.179)

cast('thornbite.snap', .573, .481,
     take(JOINTS, 0, .864, (.599, .786), high=7210, release=.127),
     take('jaw', 0, .878, (.487, .661), offset=.129, high=6570),
     take(DRUMS, .014, .635, (.529, .672), high=1680, release=.257),
     take(BARK, .039, .662, (.632, .827), high=6340),
     take(TWIGS, .008, .756, (.395, .542), high=6340),
     room=.196)

cast('thornbite.hit', .738, .427,
     take(CLOTS, 0, .711, .593, high=4650),
     take('chew', .014, .877, (.478, .712), offset=.104, high=6460, release=.241),
     take(STEPS, .03, .638, .557, high=2710),
     take(('stick', 'shake', 'gel'), .116, .528, .931, offset=(.18, .406), low=246,
          high=5320, release=.297),
     room=.269)

cast('thornbite.pulse', 1.147, .456,
     take('stick', 0, .616, 1.119, high=4630, reverse=True, release=.326),
     take('pods', .014, .538, 1.082, offset=.471, low=229, high=5090, attack=.11, release=.444),
     take('heart_b', .131, .957, 1.747, low=67, high=630),
     take('heart_a', .351, .602, 1.618, low=75, high=541),
     answer(.155, 1, .656, 0, .868),
     take('leaf_b', .234, .539, .623, high=4880),
     room=.428, low=67)


# Sentry Bloom. A dry seedpod is always in the bud and in each shot.
# The base heaves out of the soil first. Then the crown opens in
# three folds across the 30 ticks before the plant starts shooting.
cast('sentry_bloom.bud', .844, .497,
     take(('bark_a', 'bark_b'), 0, .636, .837, high=7030),
     take(('clot_c', 'clot_d'), .006, .583, .686, high=5180),
     take('pods', 0, .887, (.621, .713), offset=(.153, .793), low=193, high=7220,
          attack=.039, release=.138),
     take('gel', .098, .527, .912, offset=(.247, .437), low=258, high=5510, reverse=True),
     take(('loam', 'dig'), .158, .613, .813, low=165, high=5130, attack=.17, release=.142),
     take('twigs', .303, .718, .898, offset=.133, high=6860, release=.099),
     room=.181)

cast('sentry_bloom.throw', .875, .503,
     take('sail_a', 0, .788, .691, low=113, high=3030),
     take('joint_b', .013, .63, .773, high=6970),
     take('pods', .039, .733, .78, offset=.653, low=147, high=6330, release=.312),
     take('dig', .046, .591, 1.219, low=192, high=5810, release=.31),
     take('swing', .065, .485, .836, low=201, high=4640),
     room=.319)

cast('sentry_bloom.grow', 1.538, .529,
     take('drum_a', 0, .739, .555, high=1730),
     take('loam', .028, .772, .571, low=134, high=5900),
     take('groan', .041, .61, .76, high=1860, attack=.127, release=.435),
     take('dig', .102, .681, .723, low=153, high=5410, release=.363),
     take('deep', .114, .588, 1.177, offset=.103, low=196, high=4190, release=.579),
     take('twist', .421, .441, .776, offset=.139, high=2470),
     room=.409)

cast('sentry_bloom.open', 1.622, .435,
     take('leaf_d', 0, .827, .749, high=6290, low=145, release=.326),
     take('bark_b', .291, .556, .74, high=5340),
     take('leaf_b', .335, .725, .71, low=179, high=5890),
     take('bark_c', .614, .57, .862, high=6220),
     take('leaf_c', .656, .675, .793, low=177, high=6370),
     take('bark_d', .971, .612, .986, high=6770),
     take('pods', .895, .642, .875, offset=1.108, low=192, high=7450, release=.259),
     take('twigs', .784, .612, .721, offset=.172, high=6350),
     room=.363)

cast('sentry_bloom.shot', .519, .516,
     take(BARK, 0, .84, (.731, .962), high=6810),
     take(CLOTS, .011, .744, (.692, .894), high=5370),
     take(TWIGS, .023, .557, (.619, .811), high=6840),
     take(DRUMS, .019, .634, (.711, .925), low=156, high=2730, release=.223),
     take('pods', .033, .691, (1.031, 1.166), offset=(.212, 1.514), low=281, high=7810, release=.217),
     take(HIDES, .049, .523, (1.106, 1.235), low=223, high=4390, release=.177),
     room=.163, low=125)

# The seed bursts elsewhere. The flower bends on delivery of the
# stored healing, while a lower pulse arrives at the Wizard's chest.
cast('sentry_bloom.scatter', .635, .381,
     take(('joint_d', 'joint_c'), 0, .686, .881, high=6810),
     take(('clot_b', 'clot_a'), .009, .62, .751, high=4680),
     take('pods', .016, .793, (1.053, 1.23), offset=(.181, 1.078), low=213, high=7130, release=.249),
     take(('loam', 'dig'), .081, .467, 1.337, low=184, high=5910, release=.212),
     room=.194, low=154)

cast('sentry_bloom.charge', 1.03, .513,
     take('pods', 0, .821, (.644, .802), offset=(.15, .801), low=219, high=7230, release=.186),
     take(('leaf_a', 'leaf_c'), .051, .633, .681, low=238, high=5890, reverse=True),
     take('twist', .095, .536, .838, low=118, high=1580, reverse=True),
     take('pluck', .211, .663, 1.433, reverse=True, high=2960, attack=.312),
     take(('gel', 'stick'), .347, .546, 1.214, low=196, high=4910, attack=.225, release=.175),
     room=.243)

cast('sentry_bloom.pulse', 1.365, .49,
     take('heart_a', 0, .93, 1.832, low=69, high=692),
     take('clot_c', 0, .61, .58, low=145, high=4590),
     take('heart_b', .236, .627, 1.661, low=72, high=581),
     take('pods', .015, .617, .813, offset=.418, low=253, high=5920, release=.713),
     string(.014, 1, .69, 0, 1.21),
     answer(.224, 1, .587, 0, .983),
     take('gel', .238, .396, 1.167, low=266, high=4680, release=.489),
     room=.547, low=69)

cast('sentry_bloom.bend', .964, .438,
     take(('leaf_b', 'leaf_d'), .003, .756, .599, high=4980, release=.343),
     take('twist', .021, .826, (.599, .737), high=2480, release=.374),
     take(('bark_c', 'bark_d'), .204, .518, .698, high=6550),
     take('dig', .238, .684, 1.137, offset=(.128, .272), low=133, high=5560, release=.321),
     room=.282)

cast('sentry_bloom.break', 1.295, .532,
     take('joint_a', 0, .82, .474, high=5920),
     take('bark_d', .028, .75, .536, high=5730),
     take('leaf_a', .037, .87, .57, offset=.178, low=129, high=6630),
     take('drum_b', .07, .61, .483, high=1890),
     take('loam', .241, .77, .748, low=159, high=5880),
     take('pods', .249, .712, .857, offset=.391, low=176, high=6990, release=.526),
     room=.392)

cast('sentry_bloom.wilt', 1.588, .441,
     take('groan', .002, .589, .951, high=1990, reverse=True, release=.518),
     take('dig', .055, .722, .733, low=176, high=5230, release=.36),
     take('leaf_d', .108, .596, .867, low=187, high=6240),
     take('swirl', .336, .667, .879, low=154, high=4590, release=.436),
     take('clot_c', .684, .524, .694, high=4990),
     room=.424)

bank.cue('entity.ink_bloom.hurt', .598, .453,
         take(JOINTS, .002, .632, (.661, .748), high=6740),
         take(CLOTS, .008, .761, (.714, .926), high=5390),
         take(('twist', 'groan', 'leather'), .019, .586, .864, offset=(.12, .319),
              low=167, high=2610, attack=.037, release=.264),
         take(LEAVES, .051, .709, (.812, .979), low=183, high=5780, release=.217),
         room=.202, low=137)

bank.cue('entity.ink_bloom.death', 1.193, .459,
         take(('clot_a', 'clot_c'), 0, .738, .547, high=4690),
         take(('leaf_d', 'leaf_b'), .026, .608, .633, low=158, high=6510, release=.406),
         take('leap', .055, .885, (.864, 1.026), low=145, high=5100, release=.407),
         take(('chew', 'stick'), .118, .539, .617, low=252, high=5910, release=.416),
         take('pods', .179, .495, 1.107, offset=(.57, .946), high=6250, release=.524),
         room=.367, low=105)


# Three ways to move the new limbs. The hammer winds up with a low
# growl and locks with a hard clap eight ticks before the hit. The
# quake rolls away from the point where all three tendrils land.
cast('slam.cry', 1.136, .538,
     take('growl', 0, .827, .711, offset=.473, low=134, high=3530, release=.295),
     take('tiger', .009, .706, .772, offset=.274, low=123, high=3830, release=.394),
     take('bite', .024, .682, 1.137, offset=.297, high=3880, release=.456),
     take('shriek', .076, .399, .359, high=3190, low=229, attack=.121, release=.437),
     take('clot_a', .007, .573, .676, high=4530),
     take('clot_d', .122, .48, .598, high=4580),
     take('clot_b', .258, .446, .516, high=4830),
     room=.39)

cast('slam.charge', .515, .563,
     take(('lash_c', 'lash_d'), 0, .817, .842, offset=.029, high=6470),
     take(('step_c', 'step_d'), .008, .613, .582, high=3410, release=.189),
     take('twist', .018, .632, .914, offset=.284, low=109, high=2140, reverse=True),
     take(('wing_c', 'wing_b'), .025, .697, 1.142, high=3460),
     take('shake', .074, .581, .876, offset=(.311, .447), low=233, high=5740, reverse=True),
     room=.157)

cast('slam.impact', 1.266, .587,
     take('slab_c', 0, .934, .542, high=2870),
     take('lash_a', .006, .799, .624, high=6070),
     take('blast_a', .022, .836, .537, low=83, high=3420),
     take('slab_a', .054, .599, .61, high=3640),
     take('leaf_b', .065, .653, .628, low=171, high=6310),
     take('slab_b', .099, .58, .719, high=3910),
     take('rubble', .139, .757, 1.057, low=148, high=5270, release=.429),
     take('stick', .285, .614, .861, offset=.078, high=4700, release=.336),
     room=.432, low=63)

cast('slam.boom', 1.981, .45,
     take('kettle', .061, .811, .558, high=1870, release=.714),
     take('thunder', .064, .927, 1.072, offset=.815, low=86, high=2340, attack=.081, release=.83),
     take('grind_a', .129, .716, .583, low=126, high=3910),
     take('twist', .211, .519, .513, offset=.156, low=116, high=1830, release=.393),
     take('fall', .271, .436, .811, offset=.248, low=229, high=3830, release=.656),
     room=.683, low=64)


# The low sweep shares the short bow of Sky Shear, the other attack
# that calls for a jump. Four ticks after the warning it begins a
# half-second pass. The folded whip hits three times further along it.
cast('sweep.plant', .81, .488,
     take('step_c', 0, .837, .527, high=3090),
     take('clot_b', .015, .691, .61, high=4330),
     take('slab_a', .028, .566, .864, high=2330),
     take('loam', .055, .637, .857, low=149, high=5130, release=.253),
     take('leather', .128, .513, 1.057, offset=.362, low=196, high=3920, reverse=True),
     stroke(.238, 277, .389, 0),
     room=.243)

cast('sweep.charge', .362, .558,
     take(('twig_c', 'twig_b'), 0, .73, .656, high=6960),
     take('short', .002, .421, 1.018, high=4190, duration=.31, release=.162),
     take(('whip_a', 'whip_c'), .005, .72, .786, high=6580),
     take(('clot_c', 'clot_b'), .006, .644, .792, high=4880),
     room=.134)

cast('sweep.swing', .912, .552,
     take('sail_d', 0, .751, .82, offset=.145, low=115, high=2970),
     take('swing', .001, .794, .768, offset=.109, high=5680),
     take('whip_a', .011, .653, .546, offset=.05, high=5170),
     take('wing_c', .115, .68, .914, low=167, high=3240),
     take('fold', .198, .557, 1.423, low=227, high=5200, release=.278),
     take('shake', .224, .578, 1.151, offset=.181, low=275, high=5500, release=.291),
     room=.34)

cast('sweep.impact', .931, .472,
     take('lash_d', .021, .74, .724, offset=.017, high=5900),
     take('step_a', .061, .672, .716, high=3370),
     take('lash_b', .181, .814, .822, high=6610),
     take('drum_b', .199, .537, .599, high=1780),
     take('clot_b', .222, .579, .686, high=4150),
     take('lash_c', .338, .741, .964, high=6810),
     take('stick', .378, .608, .942, offset=.216, low=178, high=5370, release=.271),
     room=.302)


# Leap. Tendrils strike the ground and uncurl. Put a crack and a
# descending bow at the landing site while the voice takes flight
# at the origin. The heavy three-point landing throws up a wet ring.
cast('leap.push', .895, .526,
     take('twist', 0, .81, .96, low=124, high=2370, release=.236),
     take('step_d', .021, .728, .737, high=3670),
     take('step_c', .116, .68, .779, low=173, high=4020),
     take('step_a', .214, .625, .876, low=172, high=4290),
     take('clot_d', .28, .592, .691, high=4870),
     take('canopy', .308, .602, 1.207, reverse=True, low=126, high=2950),
     room=.262)

cast('leap.charge', 1.132, .553,
     take(('lash_b', 'lash_d'), 0, .769, .656, high=5750),
     take('short', .002, .682, .762, high=3920, release=.372),
     take(('wing_a', 'wing_b'), .055, .711, .662, high=2730, low=147, reverse=True),
     take('roll', .154, .59, .862, offset=(.74, 1.116), low=97, high=1980, attack=.414),
     cello(.173, 185, .453, 0, .879, attack=.147, release=.257),
     take(('stick', 'gel'), .367, .527, 1.212, offset=.145, high=4640, reverse=True, attack=.175),
     room=.281)

cast('leap.cry', .972, .499,
     take('tiger', 0, .726, 1.144, high=4160, low=137, release=.384),
     take('cry', .022, .551, .443, offset=.032, low=213, high=3860, attack=.111, release=.411),
     take('growl', .043, .626, 1.116, high=3170, attack=.023, release=.35),
     take('sheet_a', .064, .754, 1.13, offset=.105, high=2810, low=126),
     room=.411)

cast('leap.land', 1.516, .584,
     take('step_d', 0, .781, .463, offset=.018, high=3260),
     take('blast_c', .017, .951, .509, high=3240, low=87),
     take('drum_a', .046, .72, .627, high=2330),
     take('step_b', .052, .625, .547, high=3210),
     take('brick', .074, .722, .542, high=4830),
     take('step_a', .135, .596, .591, high=3540),
     take('rubble', .142, .74, .871, low=187, high=5190, release=.458),
     take('gel', .236, .569, .792, high=5740, low=202, release=.432),
     room=.484, low=66)

cast('leap.shock', 1.42, .445,
     take('deep', .023, .897, .946, offset=.137, high=5820, low=135, release=.607),
     take('thunder', .039, .716, 1.137, offset=.414, low=111, high=2190, attack=.053, release=.582),
     take('sheet_d', .105, .716, .954, low=125, high=2890, release=.368),
     take('clot_c', .134, .682, .551, high=4220),
     take('clot_a', .258, .639, .639, high=4680),
     take('clot_b', .433, .517, .754, high=4770),
     room=.531)


# Hollow Purple. The opening phrase comes back in full, this time with
# the copy conducting. The two stars orbit in contrary motion. One is
# the bow from the island and the other the stolen voice of the dragon.
# The accents live on the fixed timeline. Let the pitch of the loop
# rise independently with the three in-game calls at ticks 0, 20, 40.
cast('hollow_purple.awaken', 2.583, .545,
     take('kettle', .001, .778, .645, high=2570),
     string(.017, 1, .86, 0),
     cello(.013, 185, .681, 0, 1.637, attack=.078),
     take('alto', .116, .347, .923, high=2940, attack=.33, release=.597),
     take('heart_a', .162, .726, 1.858, high=676, low=66),
     answer(.744, 1, .811, 0),
     cello(.749, 196, .691, 0, 1.274, attack=.138, release=.486),
     string(1.468, .75, .883, 0, 1.081),
     cello(1.435, 277, .718, 0, 1.092, start=.437, attack=.24, release=.389),
     take('soprano', 1.523, .303, .742, high=2510, attack=.268, release=.398),
     room=.858, low=63)

cast('hollow_purple.draw', 1.854, .335,
     take(('sail_a', 'sail_b'), 0, .733, .626, high=3140, low=134),
     take('piano', .025, .601, 1.339, reverse=True, low=149, high=1840, attack=.318, release=.819),
     take('pool', .042, .463, .797, offset=(.217, .516), low=281, high=3640, attack=.251, release=.491),
     take(('stick', 'shake'), .062, .542, .681, low=212, high=4910, release=.481),
     take('sigh', .224, .47, .476, high=3640, reverse=True, attack=.21, release=.382),
     take('heart_b', .647, .576, 1.76, high=621, low=69),
     take('heart_a', 1.063, .487, 1.837, high=588, low=89),
     room=.465)

cast('hollow_purple.loop', 1.22, .318,
     take('harmonics', 0, .548, (.716, .886), offset=(.239, .926),
          low=199, high=2710, reverse=True, attack=.197, release=.248),
     take('elk', .033, .457, (.629, .717), offset=(.526, 3.181), low=156, high=2510,
          attack=.226, release=.413),
     take('roll', 0, .741, (.857, .959), offset=(.319, 1.126), high=2460, low=101),
     take('pool', .025, .561, (1.032, 1.374), offset=(.292, 1.125), reverse=True, low=231, high=4610),
     take(HIDES, (.153, .298), .52, (.694, .825), low=165, high=2910),
     take('leather', .311, .275, (.654, .908), offset=(.197, .563), low=396, high=4870),
     overlap=.283, room=.24, low=98)

# The release warning can coincide with a meteor and the gravity
# warning. Lead with the sharp string, then let the choir swell into
# the 13-tick interval before the throw.
cast('hollow_purple.peak', .711, .451,
     take(('twig_a', 'twig_c'), 0, .618, .61, high=6230),
     take('short', .017, .57, .707, high=3640, duration=.469, release=.224),
     take('call', .046, .545, .718, offset=(.139, .489), high=2730, attack=.122, release=.19),
     take('bow', .063, .38, .398, offset=.235, reverse=True, high=3140, attack=.128, release=.144),
     take(('wing_c', 'canopy'), .116, .672, 1.183, reverse=True, low=136, high=2390, release=.174),
     take('kettle', .119, .667, .977, offset=.028, reverse=True, high=2890, attack=.182, release=.116),
     room=.243, low=142)

cast('hollow_purple.launch', 2.883, .602,
     take('lash_c', 0, .927, .71, offset=.092, high=6270),
     take('slab_b', .009, .742, .617, high=2700),
     take('blast_a', .026, .881, .662, low=84, high=3520),
     take('ice', .067, .673, .461, offset=.074, high=3390, low=166),
     take('roar', .071, .453, .685, high=3680, low=187, attack=.156, release=.82),
     take('tiger', .081, .626, .611, high=3870, low=137, attack=.146, release=.616),
     take('elk', .193, .613, .836, offset=2.792, high=4200, low=214, attack=.187, release=.994),
     take('thunder', .266, .856, .921, low=125, high=2890, attack=.246, release=.947),
     take('leap', .341, .528, .719, high=4920, low=225, attack=.134, release=.519),
     take('bow', .343, .389, .397, low=241, high=2680, attack=.516, release=1.033),
     take('soprano', .376, .259, .741, offset=.116, high=3410, attack=.277, release=.887),
     cello(.601, 139, .524, 0, 1.953, start=.994, attack=.327, release=.996),
     take('fall', .657, .527, 1.104, low=241, high=4580, release=.773),
     room=.996, low=66)

cast('hollow_purple.collapse', 2.855, .575,
     take('blast_b', 0, .941, .507, low=86, high=3120),
     take('piano', .019, .719, 1.173, low=84, high=1870, release=1.121),
     take('leaf_d', .035, .518, .614, high=5930),
     take('thunder', .054, .739, .937, offset=.363, low=102, high=2320, release=1.126),
     take('deep', .098, .633, 1.209, offset=.118, low=239, high=5120, release=.627),
     take('rubble', .179, .552, .683, offset=.128, low=213, high=4890, release=.514),
     take('fall', .234, .689, 1.013, low=146, high=5310, release=.607),
     take('growl', .342, .498, .643, high=3310, low=139, reverse=True, attack=.271, release=.896),
     take('harmonics', .448, .51, .633, high=3090, attack=.271, release=1.121),
     room=1.138, low=62)
