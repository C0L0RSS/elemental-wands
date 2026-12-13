"""Performed sounds for the Hollow Crypt, its master and the night mobs.

Hear the same heart three ways. At the staff it beats upright, through the
broken staff it stumbles, and when he casts Drain it runs away with itself.
Souls have voices drawn from the same flock, heard backwards on the way in.
All attacks, including the lowest register, are cuts from recordings.
"""
from foley import Bank, take

bank = Bank('catacombs')
SOUNDS = bank.sounds

SHELLS = ('shell_a', 'shell_b', 'shell_c', 'shell_d', 'shell_e')
JOINTS = ('joint_a', 'joint_b', 'joint_c', 'joint_d')
CRACKS = ('crack_a', 'crack_b', 'crack_c', 'crack_d')
MOLARS = ('molar_a', 'molar_b', 'molar_c')
TEETH = ('ivory_a', 'ivory_b', 'ivory_c')
FALLS = ('fall_a', 'fall_b', 'fall_c', 'fall_d')
KNUCKLES = ('knuckle_a', 'knuckle_b', 'knuckle_c')
EARTH = ('earth_a', 'earth_b', 'earth_c', 'earth_d')
GRAVEL = ('shuffle_a', 'shuffle_b', 'shuffle_c', 'shuffle_d')
SLEEVES = ('sleeve_a', 'sleeve_b', 'sleeve_c', 'sleeve_d')
SPLINTERS = ('splinter_a', 'splinter_b', 'splinter_c', 'splinter_d')
FLINCHES = ('flinch_a', 'flinch_b', 'flinch_c')
HEAVES = ('heave_a', 'heave_b', 'heave_c')
WHISPERS = ('hush_a', 'hush_b', 'hush_c', 'hush_d')
RAVENS = ('rook_a', 'rook_b', 'rook_c')
PACK = ('pack_a', 'pack_b', 'pack_c')
EMBERS = ('flare_a', 'flare_b', 'flare_c')
GROWLS = ('growl_a', 'growl_b', 'growl_c')
SNARLS = ('snap_a', 'snap_b', 'snap_c')
LIPS = ('lip_a', 'lip_b', 'lip_c')
SOLES = ('sole_a', 'sole_b', 'sole_c', 'sole_d')
BOOTS = ('boot_a', 'boot_b', 'boot_c', 'boot_d')
LASHES = ('lash_a', 'lash_b', 'lash_c', 'lash_d')
BITES = ('bite_a', 'bite_b', 'bite_c')
FINGERS = ('finger_a', 'finger_b', 'finger_c')
PINE = ('split_a', 'split_b', 'split_c')
GRIND = ('grate_a', 'grate_b')
WARNINGS = ('warning_a', 'warning_b', 'warning_c')


def intro(name, seconds, peak, *layers, **options):
    bank.cue('cinematic.necromancer_intro.' + name, seconds, peak, *layers, **options)


def change(name, seconds, peak, *layers, **options):
    bank.cue('cinematic.necromancer_transform.' + name, seconds, peak, *layers, **options)


def master(name, seconds, peak, *layers, **options):
    bank.cue('entity.necromancer.' + name, seconds, peak, *layers, **options)


def hollow(name, seconds, peak, *layers, **options):
    bank.cue('entity.hollow_' + name, seconds, peak, *layers, **options)


# 0–64. A foot drags behind the other. Ravens go quiet on the last stride.
# Pick the pent-up motion back up with wings on the cut to the staff,
# then the broken ends of a string chord as he lowers it. Hold for the slam.
intro('begin_mood', 13.67, .36,
      take('tower_c', 0, .32, .43, offset=.29, duration=3.15, attack=.24, release=.91, pan=.27),
      take('rook_flock', .21, .42, .91, pan=-.7, high=3600),
      take('shuffle_a', .018, .48, .92, pan=-.19),
      take('shuffle_c', .528, .73, .77, pan=.09),
      take('shuffle_d', 1.202, .58, .94, pan=-.12),
      take('fervor', 1.77, .62, 1.08, duration=.46, pan=.08),
      take('rook_c', 1.913, .21, .68, pan=.72),
      take('lost', 2.046, .46, .86, pan=-.09),
      take('shuffle_b', 2.4, .56, 1.04, pan=-.11),
      take('soil_claw', 2.886, .67, .86, duration=.444, pan=.13),
      take('sinew_a', 3.03, .58, .82, pan=-.16),
      take('flight_b', 5.384, .44, .89, attack=.062, release=.47, low=190, pan=-.47),
      take('flight_a', 6.031, .39, .94, attack=.16, release=.36, low=310, pan=.52),
      take('cello_b', 6.62, .41, .68, duration=.79, reverse=True, attack=.19, pan=.26),
      take('shell_d', 9.202, .34, .39, pan=-.37),
      take('cello_a', 9.239, .37, .50, high=900, pan=.31),
      take('knuckle_b', 10.074, .33, .73, pan=-.15),
      take('cello_c', 10.437, .26, .378, high=1100, pan=-.23),
      take('grasp', 11.09, .4, .96, duration=.65, pan=.2),
      take('sleeve_b', 13.108, .73, .84, low=151, pan=-.18),
      take('joint_b', 13.171, .5, .86, duration=.41, pan=.19),
      take('sleeve_a', 13.455, 1, 1.41, duration=.21, pan=.06),
      room=1.42, stereo=True)

intro('victim_groan', 1.47, .36,
      take(('groan_a', 'groan_b'), 0, 1, (.88, .95), low=115, release=.39, high=4020),
      take(SHELLS, .15, .13, (.39, .53), high=5100, duration=.27),
      take(LIPS, (.63, .87), .42, 1.08),
      room=.71)
# 66, 72 and 88. The body bends before the soul starts to lift.
intro('arch_cry', .94, .49,
      take('arch', 0, 1, .89, low=110),
      take('gasp_b', .035, .56, .76),
      room=.8)
intro('arch_soul', 1.18, .42,
      take('sinew_b', .0, .87, .79),
      take('growl_b', .134, .38, 1.19, reverse=True),
      take('joint_c', .28, .41, .61, high=6400),
      room=.53)
intro('pull_staff', 1.608, .56,
      take('strain', 0, .65, .94),
      take('cello_d', .01, .78, .73, reverse=True, attack=.31),
      take('hush_b', .569, .33, .72, reverse=True, high=5900),
      take('staff_break', 1.222, .31, .53),
      room=.77)
intro('pull_shriek', 1.62, .40,
      take('pack_a', 0, 1, .838, reverse=True, attack=.27, release=.135),
      take('rook_a', .611, .27, .61, reverse=True),
      room=.91)
intro('pull_cry', .895, .49,
      take('cry', 0, 1, .84, offset=.53, duration=.824, attack=.043, release=.07),
      take('swine_a', .159, .37, .82, low=112, release=.14),
      room=.53)
# 104–148. The breath stops, its voice escapes, the dry shell gives way.
intro('rip_death', .84, .49,
      take('gasp_a', 0, 1, .83),
      take('heave_b', .091, .73, .98),
      take('molar_c', .437, .45, .72),
      room=.7)
intro('rip_shriek', 2.24, .42,
      take('lament', 0, 1, .764, release=.62, high=4050),
      take('rook_b', .053, .38, .51),
      room=1.53)
intro('rip_soul', 2.22, .59,
      take('fray_b', 0, .71, .8, duration=.32),
      take('fall_a', .014, .8, 1.26),
      take('voice_fall', .048, .75, 1.21, attack=.045),
      take('chorale', .67, .64, .748, reverse=True, offset=.46, attack=.52, release=.487),
      room=1.48)
intro('crumble_rattle', 1.26, .43,
      take('shell_c', 0, 1, .78, high=9000),
      take('ivory_c', .062, .71, 1.24),
      take('shell_d', .575, .51, .84),
      room=.49)
intro('crumble_bones', 1.28, .51,
      take('molar_c', 0, .83, .74),
      take('shards', .034, .85, .47, duration=.758, high=7200),
      take('knuckle_b', .167, .87, .69),
      take('knuckle_a', .391, .73, .94),
      take('knuckle_c', .491, .53, 1.24),
      take('earth_b', .601, .41, .61, high=7500),
      room=.74)
# 148–205. A sharp catch at the socket and then an answering pulse inside.
intro('soul_arrive_flare', 1.52, .58,
      take('ivory_b', 0, .62, 1.11),
      take('cello_a', .01, .83, .64),
      take('flare_c', .093, .73, .83),
      take('flicker', .136, .64, 1.241, offset=.147, high=6590, release=.412),
      take('shell_a', .376, .412, 1.16, high=6170, reverse=True, release=.226),
      room=1.09)
intro('soul_arrive_charge', 1.67, .43,
      take('throat_a', 0, .72, .68, low=67),
      take('chorale', .076, .84, .5, offset=1.2, attack=.17, reverse=True, release=.34),
      take('tower_high', .181, .38, .54, offset=.096, attack=.061, release=.79, high=1800),
      room=1.47)
intro('eyes_ignite', 1.52, .46,
      take('flare_b', 0, 1, 1.34),
      take('flare_a', .062, .77, .86),
      take('flicker', .228, .42, .54, duration=1.12, release=.45, high=8200),
      take('hush_c', .39, .29, .8, reverse=True, low=410, high=3820, release=.38),
      room=.92)
intro('eyes_heartbeat', 1.485, .51,
      take('beat_a', 0, 1, 1.93),
      take('fall_c', .026, .39, 1.53),
      take('beat_b', .788, .83, 1.73),
      take('molar_c', .799, .24, .41, high=470),
      room=.44, low=42)
intro('turn_robe', 1.481, .53,
      take('sleeve_c', 0, .70, .78, low=158),
      take('grasp', .096, .74, .86, high=8100),
      take('sleeve_d', .448, .69, .94),
      take('knuckle_a', .944, .32, .72),
      take('shell_d', .995, .24, 1.08, high=7600),
      room=.58)
intro('level_roar', 1.78, .53,
      take('throat_b', 0, .76, .84),
      take('roar', .07, 1, .88, low=99, high=3700, release=.285),
      take('hush_d', .54, .165, .68, reverse=True, low=433, high=3530, release=.38),
      room=1.23)
# 274–278. Wood, stone, fire, then the title. The D and C bells of
# Coupiac are pitched separately into a slow low C and G over the choir.
intro('slam_impact', 2.75, .701,
      take('knuckle_c', 0, 1, .66),
      take('fall_b', .013, .97, 1.16),
      take('staff_break', .018, .76, .48),
      take('drum', .018, 1.4, .566, high=2150, release=.45),
      take('cello_d', .043, .46, .477, high=1080),
      take('flint_a', .138, .33, .655, high=850),
      room=2.68, low=42)
intro('slam_flare', 1.295, .51,
      take('flare_a', 0, .88, .861),
      take('sleeve_c', .011, .83, .58, low=137),
      take('flicker', .057, .39, .61, release=.33, high=8300),
      room=.87)
intro('slam_fire', 1.66, .46,
      take('split_c', 0, .841, .704, high=6810),
      take('flight_b', .012, .82, .89, low=96, high=2400),
      take('lash_a', .106, .89, .618, high=4110),
      take('shards', .241, .794, .743, high=6940, release=.391),
      take('flare_b', .524, .71, .72),
      take('earth_b', .618, .474, .595, high=5260, release=.232),
      room=.91)
# One positional spark per physical brazier. Up to ten ignite together.
intro('brazier_ignite', .678, .282,
      take(EMBERS, (.001, .06), 1, (1.12, 1.29)),
      take('flicker', (.03, .095), .39, (.51, .74), offset=(.13, .81), duration=.52, high=7350, release=.26))
intro('title', 4.63, .55,
      take('tower_c', 0, .86, .249, release=1.35, pan=-.29),
      take('chorale', .316, .67, .745, attack=.46, release=1.25, pan=.04),
      take('tower_d', .691, .71, .335, release=1.61, pan=.38),
      take('cello_c', 1.318, .34, .50, pan=-.29, high=1380),
      take('tower_high', 1.91, .33, .54, high=2250, release=1.39, pan=.54),
      take('hush_b', 3.53, .105, .852, reverse=True, high=3150, release=.29, pan=-.52),
      room=2.95, stereo=True, low=59)


# From here the camera travels through positional sounds, even in the film.
# Seconds in comments refer to the animation. The game stretches most of
# the following clips 8–12%, including their decays.
#
# 0.00–2.20. His knee hits first. Leave space in the crash for the staff
# fracture a quarter second later.
change('wind_rush', 1.04, .45,
       take('flight_c', .015, .27, .89, low=192, reverse=True, attack=.11),
       take('sleeve_b', .052, .54, .82, low=131, reverse=True),
       take('sleeve_a', .382, .8, .89, reverse=True),
       take('sleeve_d', .709, 1, .96),
       room=.44)
change('crash_impact', .965, .615,
       take('boot_c', 0, .88, .75),
       take('lash_b', .005, .78, .556, high=5150),
       take('bounce', .017, .96, .913, duration=.279, release=.09),
       take('earth_c', .043, .38, .529, high=6600, release=.244),
       room=.64)
change('crash_boom', 1.85, .445,
       take('fall_c', 0, .88, 1.21),
       take('drum', .026, 1.25, .735, high=1410, release=.327),
       room=1.72, low=44)
change('staff_snaps_crack', .679, .61,
       take('staff_break', 0, 1, .747),
       take('molar_a', .014, .724, .596),
       take('splinter_c', .074, .68, .969),
       room=.56)
change('staff_snaps_splinter', 1.112, .439,
       take('splinter_a', 0, .94, .467),
       take('shards', .081, .52, .534, high=8210, duration=.57, release=.23),
       take('shaft_a', .176, .71, .835),
       take('knuckle_b', .33, .38, .92),
       take('ivory_a', .526, .33, 1.163),
       room=.712)
change('braziers_gutter_out', .78, .344,
       take('hot_coals', 0, 1, .672, offset=.392, high=5200, release=.45),
       take('flare_a', .094, .66, .908, reverse=True),
       take('sleeve_a', .283, .54, .755, low=132, release=.23),
       room=.39)
# 2.20–5.20. One short heartbeat for each camera cue, two separated halves
# clicking on the stone. The syllables run in reverse through the cracks.
change('heartbeat', .47, .526,
       take(('beat_a', 'beat_b'), 0, 1, (1.799, 1.956)),
       take(('fall_c', 'fall_a'), .025, .377, (1.4, 1.59)),
       take(('molar_b', 'molar_c'), (.16, .184), .19, .47, high=760),
       room=.42, low=43)
change('halves_rattle', 1.065, .506,
       take('shaft_c', 0, .82, .86),
       take('shaft_b', .032, .65, .54),
       take('ivory_b', .063, .83, .78),
       take('ivory_c', .146, .77, .855),
       take('shell_b', .226, .45, .713),
       take('tremble', .289, .77, 1.559, high=1480),
       take('joint_a', .511, .39, .864, high=6430),
       room=.494)
change('whispers', 1.95, .383,
       take('hush_a', 0, .98, 1.13, reverse=True, attack=.051, release=.19),
       take('hush_b', .169, .45, .892, reverse=True, attack=.047, high=6100),
       take('hush_c', .36, .69, .693, reverse=True, high=4600, release=.39),
       take('hush_d', .597, .32, .84, reverse=True, high=5800, release=.37),
       room=1.13, low=262, high=7170)
# 5.20–9.00. A single screamer becomes the storm. Timpani live under
# the flock and retreat as the camera rises. Clear a hole for his pulse.
change('souls_shriek_free_scream', 2.045, .399,
       take('voice_high', 0, .74, .836, attack=.026, release=.286),
       take('lament', .153, 1, 1.04, attack=.17, release=.42),
       room=1.48, low=132, high=4925)
change('souls_shriek_free_shrill', 2.214, .287,
       take('rook_b', 0, .42, .719),
       take('pack_b', .094, .85, .576, reverse=True, attack=.123, release=.376),
       take('pack_c', .266, .74, .836, attack=.039, release=.436),
       room=1.56, low=385, high=5110)
change('souls_shriek_free_release', 1.339, .589,
       take('splinter_d', 0, .677, .714),
       take('sleeve_d', .016, .9, .526),
       take('cello_a', .042, 1, .778),
       take('flight_a', .06, .71, 1.165, high=6000, release=.458),
       room=1.113)
change('wailing_storm_wail', 3.605, .352,
       take('stag_a', 0, .883, 1.037, attack=.39, release=.51),
       take('chorale', .191, .554, 1.169, offset=1.12, attack=.46, release=.83),
       take('pack_a', .886, .513, .926, attack=.144, release=.353),
       take('hush_c', 1.603, .354, .784, reverse=True, high=6030),
       take('rook_a', 2.214, .42, .43, reverse=True),
       room=1.804, low=149)
change('wailing_storm_mood', 3.662, .318,
       take('roll', 0, .76, .72, offset=.263, duration=2.94, attack=.596, release=.684),
       take('cello_c', .284, .623, .63, reverse=True),
       take('flight_b', .97, .332, .874, low=132, high=4000),
       take('cello_b', 1.334, .572, .528, release=.318),
       take('tower_high', 2.203, .37, .31, offset=.195, attack=.31, release=.618, high=1340),
       room=1.76)
# 9.00–14.00. Two strikes half a second apart, blackout, and then
# the whole sound of the flock pulling backwards through his face.
change('soul_strikes_bite', .518, .557,
       take(LASHES, 0, .75, (.815, .971)),
       take(MOLARS, .022, .62, (.61, .73)),
       take(FALLS, .028, 1, (1.52, 1.836)),
       take(BITES, .038, .677, .825, high=8040),
       room=.43)
change('soul_strikes_shriek', .953, .264,
       take(('lament', 'howl_a'), .006, .789, (.882, 1.029), offset=(.181, .339),
            duration=.709, attack=.047, release=.331, high=4610),
       take(('arch', 'groan_a'), .018, .493, 1.317, reverse=True, low=236, release=.239),
       take(('rook_a', 'rook_b'), .105, .297, .707, high=3150),
       room=.746)
change('eye_light_gutters', .566, .309,
       take('flare_c', 0, .78, 1.22, reverse=True),
       take('flare_b', .032, .74, 1.16, low=300, reverse=True),
       take('ivory_c', .193, .54, 1.33),
       room=.4)
change('eyes_go_dark', .533, .366,
       take('fall_a', 0, .72, 1.605),
       take('molar_a', .063, .797, .429),
       take('cello_a', .003, .69, .475, duration=.353, release=.27, high=875),
       room=.437)
change('thud', .758, .607,
       take(BOOTS, 0, .86, (.656, .773)),
       take(FALLS, .027, 1, (1.22, 1.46)),
       take(SLEEVES, .053, .638, .788, low=169),
       take(EARTH, .112, .34, .754, high=6250, release=.21),
       room=.568)
change('souls_rush_in_charge', 2.96, .416,
       take('chorale', 0, 1, .588, offset=.87, reverse=True, attack=.47, release=.462),
       take('cello_d', .053, .54, .57, reverse=True, attack=.6),
       take('flight_c', .21, .322, .691, high=4760, low=194),
       take('sleeve_a', 2.386, .562, 1.093, reverse=True),
       room=1.35)
change('souls_rush_in_soul', 3.103, .372,
       take('lament', 0, .94, .957, offset=.084, reverse=True, attack=.208, release=.334),
       take('hush_d', .165, .207, .748, reverse=True, high=3150, release=.226),
       take('pack_b', .638, .43, .577, reverse=True, attack=.259, release=.487),
       take('stag_c', .851, .579, .844, reverse=True, attack=.46, release=.51),
       take('cry', 1.497, .488, .68, reverse=True, attack=.278, release=.421),
       room=1.523, low=161, high=4670)
# 14.00–18.50. The silence makes the three finger jolts stand out.
# A body crack uses the same pool at .7 pitch and a finger crack at 1.3.
change('choking', 1.67, .477,
       take(('gasp_b', 'gasp_a'), 0, .651, .72),
       take('suck', .037, .969, (.847, .95), offset=(.023, .067), duration=.627, release=.116),
       take(('groan_a', 'lip_c'), .072, .716, .847, duration=.536, release=.166, low=132),
       take('choke', .637, .464, (.536, .697), offset=(.713, .978), duration=.467, release=.223),
       take(('snap_c', 'growl_a'), .892, .563, (.991, 1.238), reverse=True, attack=.082),
       room=.81)
change('bones_crack', .525, .567,
       take(CRACKS, 0, 1, (.585, .738)),
       take(TEETH, (.006, .024), .763, (.48, .639)),
       take(SPLINTERS, (.023, .061), .648, (.469, .619)),
       take(JOINTS, (.049, .084), .453, .843, high=7320, duration=.307),
       room=.441)
change('hiss_of_smoke', .972, .342,
       take('hot_coals', 0, .719, 1.24, offset=.533, high=7310, release=.264),
       take('draw', .044, 1, .581, low=1698, high=7040, release=.37),
       take('flare_c', .18, .492, 1.234),
       room=.563)
change('hand_jerks_up', .378, .435,
       take('grasp', 0, .83, 1.11, offset=.622),
       take('sleeve_a', .013, .87, 1.14),
       take('molar_b', .048, .43, .927),
       room=.297)
change('hand_slams_down', .778, .613,
       take('boot_d', 0, .833, .77),
       take('fall_d', .011, .945, 1.111),
       take('shaft_a', .016, .69, 1.178),
       take('joint_d', .044, .492, .672, high=6510),
       take('molar_b', .052, .62, .68),
       room=.672)
# 18.90–22.60. Repeated surges of bone at .9 s intervals. Each seam
# splits a little differently on top of that pulse.
change('bones_stretch_grind', .82, .44,
       take('split_b', 0, .82, .532, high=5847, release=.14),
       take('grate_b', .038, .677, 1.108, offset=.111, high=1650, release=.236),
       take('belt', .097, .447, 1.316, offset=.221, duration=.549, release=.16, high=5580),
       room=.561)
change('bones_stretch_crack', .737, .492,
       take('fall_b', .013, .693, 1.91),
       take('crack_b', .022, .861, .676),
       take('molar_c', .036, .727, .673),
       take('finger_a', .139, .91, .826),
       take('splinter_b', .269, .527, .698),
       room=.492)
change('cloth_tears_rip', .697, .431,
       take(('rip_b', 'rip_c', 'rip_a'), 0, 1, (.668, .804)),
       take(SPLINTERS, (.056, .095), .494, .877, high=8450),
       room=.509)
change('cloth_tears_shred', .816, .372,
       take(('fray_c', 'fray_a', 'fray_b'), .015, 1, (.871, 1.012), high=7820),
       take('belt', (.019, .061), .442, (1.16, 1.764), offset=(.071, .724), high=5690),
       room=.44)
change('robe_tears_apart_boom', 1.972, .547,
       take('fall_a', .013, .867, 1.43),
       take('roll', 0, 1.189, .64, offset=2.321, high=1650, release=.315),
       take('cello_b', .109, .549, .44, high=740, release=.46),
       room=1.953, low=44)
change('robe_tears_apart_shred', 1.035, .532,
       take('tear', 0, .89, .58),
       take('fray_a', .066, .704, .829, reverse=True, high=6710, release=.379),
       take('lash_c', .115, .936, .689, high=8290),
       room=.84)
change('robe_tears_apart_surge', 1.625, .369,
       take('flight_a', .053, .88, .845, high=4360, release=.33),
       take('stag_b', .083, 1, .807, offset=.114, high=2250, release=.53),
       take('shell_e', .356, .4, .48, high=5610, release=.181),
       room=1.38)
# The body is larger now. Keep the loose fabric much smaller than the
# sounds inside the chest. His first step contains the landing of a claw.
change('rags_slap_stone', .682, .444,
       take('sleeve_d', 0, .872, .849),
       take('sole_b', .084, .497, .793),
       take('rip_c', .17, .37, 1.24, reverse=True),
       room=.556)
change('spasm', .692, .464,
       take(BOOTS, 0, .88, (.707, .94)),
       take(SNARLS, (.029, .053), .438, .868, high=2170),
       take(FINGERS, (.053, .119), .718, .754, high=6490),
       take('suck', (.099, .161), .406, (1.113, 1.324), offset=(.425, .81), high=3380),
       room=.549)
change('sits_up', 1.19, .565,
       take('split_c', 0, .817, .801),
       take('sleeve_d', .012, .903, .713, low=125),
       take('cello_d', .04, .765, .73, offset=.18, duration=.771, release=.171, reverse=True),
       take('clatter', .17, .573, 1.52),
       take('grate_a', .171, .476, .876, duration=.776, release=.265, high=3530),
       room=.792)
change('bone_creaks', .703, .491,
       take(PINE, 0, .88, (.73, .912), high=4190),
       take(FINGERS, .076, .833, (.794, 1.029), high=6910),
       take(MOLARS, .126, .653, (.614, .749)),
       room=.56)
change('soul_fire_ignites_flare', 1.139, .522,
       take('flare_c', 0, .887, .817),
       take('flicker', .037, .649, .554, high=7460, attack=.057, release=.34),
       take('ivory_a', .085, .503, 1.24),
       room=.807)
change('soul_fire_ignites_hum', 1.875, .287,
       take('throat_b', 0, .755, .763),
       take('chorale', .057, .98, .682, offset=2.27, attack=.295, release=.552),
       take('hush_d', .145, .275, .773, reverse=True, high=4050),
       room=1.44, low=69, high=3900)
change('claw_strikes_stone', .807, .604,
       take(KNUCKLES, 0, .97, (.673, .837)),
       take(FALLS, (.016, .033), .94, (1.29, 1.54)),
       take(BOOTS, (.025, .047), .843, .67),
       take(JOINTS, (.063, .14), .505, (.614, .87), high=8010),
       room=.732)
change('bone_scrapes_stone', 1.303, .478,
       take(GRIND, 0, .936, (.823, .964), low=132, high=5430, release=.339),
       take(GRAVEL, .008, .752, .635),
       take(JOINTS, .152, .609, .622, high=6250),
       take('shell_d', .374, .378, .596, high=6880),
       room=.797)
# The roar starts at 31.8. Layer a real animal snarl with a performed
# howl and the much lower note of a bellowing alligator. Leave the last half second to decay.
change('howl_roar', 2.61, .54,
       take('warning_a', 0, .893, .586, low=87, release=.27),
       take('howl_a', .042, .928, .767, high=3580, release=.214),
       take('pack_a', .232, .59, .627, attack=.154, release=.48),
       take('lament', .336, .436, .744, offset=.181, attack=.28, release=.572),
       room=2.056, low=86)
change('howl_growl', 2.411, .412,
       take('croc_b', 0, .936, .904, offset=.166, attack=.081, release=.565),
       take('growl_c', .031, .638, .812),
       take('voice_fall', .19, .412, .907, offset=.063, release=.647),
       take('drum', .269, .435, .628, high=730, release=.532),
       room=1.84, low=63, high=2850)
change('braziers_flare', 1.34, .39,
       take('sleeve_a', 0, .774, .56, low=151),
       take('hot_coals', .048, .966, .919, high=6950, release=.41),
       take('flare_a', .095, .817, .706),
       take('flare_b', .271, .46, .928),
       room=1.133)


# The dead come up in groups. Offset their first movements and let their
# own idle voices speak over them. A bound body is hauled up by its soul.
hollow('undead.rise.soil', 1.337, .312,
       take(GRAVEL, (.006, .163), .46, (.65, .805), attack=.016),
       take(EARTH, (.093, .29), .83, (.648, .852), high=7980),
       take(PINE, (.216, .384), .73, (.776, .973), high=5760),
       take(FINGERS, (.372, .566), .442, (.73, .948)),
       take(SOLES, (.662, .825), .55, .892),
       room=.221)
hollow('undead.rise.soul', 1.54, .258,
       take(WHISPERS, (.006, .145), .753, (.833, 1.149), reverse=True, high=5580, attack=.123),
       take(PACK, (.075, .26), .576, (.658, 1.081), reverse=True, attack=.221, release=.59),
       take(SHELLS, (.306, .481), .638, (.7, .873), reverse=True, high=6300),
       take(TEETH, (.687, .845), .804, (.453, .673)),
       take(SLEEVES, (.713, .897), .611, .86, low=215),
       room=1.09, low=155)

# Dry as a bundle of sticks. A corvid calls through the open throat.
hollow('archer.ambient', 1.449, .284,
       take(MOLARS, (.028, .216), .473, (.806, 1.143)),
       take(RAVENS, (.155, .344), .781, (.466, .566), high=3420),
       take(HEAVES, (.164, .353), .413, (.704, .818), reverse=True, high=2100),
       take(JOINTS, (.563, .763), .498, (1.143, 1.338), high=6980),
       room=.418, low=128)
hollow('archer.step', .439, .567,
       take(SOLES, 0, .976, (1.062, 1.235)),
       take(TEETH, (.013, .058), .73, 1.1),
       take(('quiver', 'shaft_a', 'shaft_b', 'shaft_c'), (.042, .092), .473, 1.114, high=8310),
       room=.174)
hollow('archer.hurt', .664, .435,
       take(SPLINTERS, .006, .89, (.992, 1.201)),
       take(('rook_c', 'rook_b', 'arch'), (.008, .057), .783, (.633, .942), high=4540, release=.163),
       take(FLINCHES, .023, .418, (.995, 1.301), reverse=True),
       take(TEETH, (.117, .18), .639, (.775, 1.131)),
       room=.268)
hollow('archer.death', 1.722, .471,
       take(('groan_b', 'arch'), 0, .779, (.957, 1.133), duration=.834, release=.349),
       take(('rook_a', 'rook_c'), .072, .68, (.364, .462), high=2980, release=.351),
       take(SPLINTERS, (.212, .307), .793, .685),
       take('quiver', (.506, .764), .75, .953),
       take(JOINTS, (.626, .827), .75, .946),
       take(('shaft_a', 'shaft_b'), (.929, 1.126), .561, (.856, .975)),
       take(TEETH, (1.256, 1.412), .284, .764),
       room=.357)
# A 52-tick draw at 0.92 pitch. Rummage, nock, bend, hold taut.
hollow('archer.shot.windup', 2.386, .632,
       take('quiver', 0, .852, .73),
       take('draw', .103, .376, 1.107, low=1320, high=5780),
       take('shaft_b', .641, .828, .82),
       take('ivory_c', .791, .787, .94),
       take('grasp', .806, .553, .873, offset=.098),
       take('string_load', .962, .96, .822),
       take('strain', 1.433, .434, .948, release=.17),
       take('finger_c', 1.963, .379, .99),
       room=.24)
hollow('archer.shot.launch', .674, .595,
       take(('string_b', 'string_a'), 0, .93, (.687, .921)),
       take(LASHES, .009, .836, (.76, .956)),
       take(('shaft_a', 'shaft_b', 'shaft_c'), .029, .734, .846),
       take('draw', .032, .331, (1.466, 1.814), reverse=True, high=6870, attack=.016, release=.273),
       room=.379, high=9760)

# The Brute breathes through a crushed snout. Metal on stone, two
# enormous strides and a held breath before the head comes down.
hollow('brute.ambient', 1.813, .293,
       take(('swine_a', 'swine_b', 'throat_a'), (.134, .337), .824, (.605, .738), low=92),
       take(('growl_b', 'throat_b', 'hound'), (.186, .266), .694, (.596, .826), release=.391),
       take(KNUCKLES, (.681, .93), .357, (.595, .801)),
       take(('grasp', 'belt', 'strain'), (.754, .982), .369, (.926, 1.086), release=.22),
       room=.535)
hollow('brute.step', .556, .536,
       take(BOOTS, 0, .739, (.677, .859)),
       take(FALLS, .014, .824, (1.395, 1.715)),
       take(KNUCKLES, (.038, .084), .786, (.621, .755)),
       take(GRAVEL, (.064, .141), .263, .854, high=7270),
       room=.22)
hollow('brute.hurt', .844, .451,
       take(KNUCKLES, 0, .697, (.742, .914)),
       take(('throat_b', 'swine_b', 'swine_a'), .018, .826, (.821, 1.105), release=.241),
       take(('groan_a', 'heave_a', 'arch'), .032, .721, (.761, .855), duration=.643, release=.215),
       take(FINGERS, (.041, .083), .386, .54),
       room=.369)
hollow('brute.death', 2.019, .519,
       take(('swine_b', 'throat_b'), 0, .726, (.532, .631)),
       take(('groan_a', 'groan_b'), .045, .871, (.734, .87), release=.461),
       take('bounce', (.432, .643), .656, (.691, .801), release=.227),
       take(FALLS, (.83, .946), .862, (1.191, 1.416)),
       take(BOOTS, .921, .771, .596),
       take(EARTH, (.964, 1.141), .56, .684, high=7410),
       room=.54)
hollow('brute.slam.windup', 1.289, .54,
       take('swine_a', 0, .812, .716),
       take('boot_c', .16, .684, .892),
       take('fall_a', .176, .737, 1.195),
       take('boot_d', .507, .746, .852),
       take('knuckle_b', .537, .792, .631),
       take('strain', .588, .647, 1.378),
       take('throat_b', .72, .612, 1.07, reverse=True, attack=.149, release=.103),
       take('lash_b', 1.033, .578, .73, low=128),
       room=.307)
hollow('brute.slam.impact', 1.324, .617,
       take(KNUCKLES, .005, 1, (.557, .674)),
       take(('boot_a', 'boot_b'), .022, .728, .681),
       take('drum', .012, .723, (.689, .765), high=570, release=.453),
       take('trunk', .029, .958, (1.125, 1.236), low=67, high=3280, release=.341),
       take(('split_a', 'split_c'), .056, .573, .815),
       take(EARTH, .102, .393, .653),
       take(KNUCKLES, (.235, .278), .344, (.781, .867)),
       room=.677)

# The Crawler pulls itself along with its hands, testing the air
# with its teeth. The warning includes the leap at tick nine.
hollow('crawler.ambient', 1.278, .257,
       take(JOINTS, (.03, .11), .358, 1.227, high=6940, duration=.277, release=.051),
       take(SNARLS, (.121, .241), .801, (1.127, 1.314)),
       take(MOLARS, (.286, .398), .574, (.923, 1.223)),
       take(('gasp_a', 'snap_c', 'lip_b'), (.423, .58), .447, (1.274, 1.424), reverse=True),
       take('tremble', (.516, .693), .654, (1.572, 1.744), offset=(0, .26)),
       take(TEETH, (.771, .98), .421, 1.18),
       room=.297, low=102)
hollow('crawler.step', .343, .573,
       take(GRAVEL, 0, .963, (1.289, 1.654)),
       take(FINGERS, .036, .468, 1.173),
       take(MOLARS, (.069, .115), .589, 1.058),
       room=.122)
hollow('crawler.hurt', .551, .445,
       take(MOLARS, .004, .924, (.934, 1.263)),
       take(CRACKS, .021, .763, (.982, 1.127)),
       take(('snap_b', 'lip_b', 'lip_a'), .016, .769, (1.256, 1.534)),
       take(('arch', 'gasp_b', 'cry'), .047, .417, (1.252, 1.484), duration=.339, release=.121),
       take(FINGERS, (.112, .177), .484, .99),
       room=.235)
hollow('crawler.death', 1.37, .466,
       take(('growl_c', 'growl_b'), 0, .785, (1.12, 1.275)),
       take(('arch', 'groan_a'), .056, .651, (1.092, 1.274)),
       take(BITES, .294, .54, .928),
       take(GRAVEL, (.529, .675), .742, .716),
       take(TEETH, (.633, .803), .713, .839),
       take(MOLARS, (.859, 1.062), .508, .719),
       room=.279)
hollow('crawler.rake.windup', .932, .524,
       take(('grate_b', 'grate_a'), 0, .763, 1.357, duration=.411, high=6890, release=.115),
       take(('warning_a', 'warning_b'), .027, .847, (1.19, 1.313)),
       take(TEETH, .136, .527, 1.098),
       take(TEETH, .219, .622, .868),
       take(LASHES, .43, .941, 1.253),
       take(CRACKS, .612, .776, 1.279),
       take(EARTH, .626, .513, 1.31, release=.094),
       room=.216)


# At the ruined church, two distant mouths of the same bell answer
# the offering. Only after restoration does the whole belfry sound,
# with the birds from the original outdoor recording audible again.
bank.cue('world.church.offering_chime', 2.075, .478,
         take('knuckle_a', 0, .48, 1.08),
         take('tower_d', .032, 1, .692, duration=1.872, high=1430, release=.728),
         take('chorale', .254, .379, .767, offset=.73, attack=.714, release=.738),
         room=1.546, low=136)
bank.cue('world.church.offering_resonate', 2.374, .397,
         take('tower_high', 0, .876, .529, high=1340, release=.737),
         take('cello_b', .048, .68, .98),
         take('chorale', .137, .567, .921, offset=3.94, attack=.441, release=.382),
         take('tower_d', .467, .481, .553, high=1040, release=.798),
         room=1.778)
bank.cue('world.church.restored_bell', 7.24, .462,
         take('tower_c', 0, .941, .521, high=2580, release=2.21),
         take('tower_d', .776, .884, .701, high=2750, release=1.739),
         take('tower_high', 1.554, .601, .564, high=3450, release=.761),
         take('cello_d', 1.631, .324, 1.043, high=1410),
         take('chorale', 1.863, .526, .778, offset=2.116, attack=1.145, release=1.238),
         take('tower_c', 2.332, .858, 1.038, attack=.026, release=1.082),
         take('tower_d', 3.108, .647, .468, high=1670, release=2.062),
         room=1.949, low=83)

# Descent into the crypt. Stone, a hand dragging across a grave slab,
# and the first hint of the flock that escapes in the transformation.
bank.cue('world.crypt.ritual_rumble', 2.868, .471,
         take('trunk', 0, .818, .886, high=1560),
         take('tower_d', .029, .738, .357, high=865, release=1.177),
         take('grate_b', .097, .723, .711, high=2530),
         take('split_a', .144, .728, .742),
         take('tremble', .467, .421, .648, high=836),
         take('grate_a', .759, .457, .567, high=845, release=.578),
         take('fall_c', 1.318, .641, 1.419),
         take('earth_c', 1.416, .515, .611),
         room=1.471, low=49)
bank.cue('world.crypt.ritual_souls', 2.937, .329,
         take('flight_c', 0, .531, .727, low=229, high=5280),
         take('hush_b', .014, .542, .918, reverse=True, high=4690),
         take('hush_d', .208, .319, .742, reverse=True, high=4220),
         take('pack_a', .263, .856, .847, attack=.363, reverse=True),
         take('voice_fall', .491, .649, 1.113, attack=.177, release=.773),
         take('rook_c', .721, .465, .458, reverse=True),
         take('lost', 1.19, .719, .733),
         room=1.926, low=115)


# The robed master. He walks unevenly, one dry tap of the staff
# catching up with the little sliding steps. His shadow answers him.
master('robe.step', .507, .492,
       take(('sole_a', 'boot_c', 'sole_b', 'boot_d'), 0, .781, (.74, .82), high=2850),
       take(('shaft_a', 'shaft_b', 'shaft_c', 'molar_a'), (.04, .087), .617, (.681, .78)),
       take(SLEEVES, .007, .48, (.94, 1.18), low=303, high=5680),
       take(('fray_a', 'belt', 'fray_c', 'fray_b'), (.031, .066), .36, (.825, .91),
            low=412, high=7910, attack=.045, duration=.265, release=.112),
       room=.213)
master('engage.call', 1.91, .539,
       take('groan_b', 0, .878, .917, release=.473),
       take('throat_a', .041, .874, .698),
       take('hush_d', .129, .566, .829, reverse=True, high=4750),
       take('rook_a', .531, .504, .434),
       take('hush_c', .749, .311, .925, reverse=True, high=4420),
       room=1.512)
master('hurt', .678, .473,
       take(('arch', 'voice_high', 'howl_a'), .018, .833, (.829, 1.038), duration=.481, release=.217),
       take(('lip_b', 'snap_a', 'snap_b'), 0, .676, (.811, 1.137), release=.219),
       take(FINGERS, .024, .838, .876),
       take(SHELLS, (.021, .057), .428, 1.295, high=6420, release=.229),
       room=.291)
master('stagger.hit', 1.113, .593,
       take(('roar', 'voice_rise'), .009, .917, (.726, .913), duration=.907, release=.233),
       take(('warning_b', 'lip_b'), .038, .492, .945, release=.258),
       take(('fall_a', 'fall_c'), .011, .946, 1.43),
       take(FINGERS, .056, .695, .67),
       take(('joint_c', 'joint_a'), (.096, .217), .718, .81, high=6910),
       room=.654)
master('deflect.hit', .776, .542,
       take(KNUCKLES, 0, 1, (1.084, 1.329)),
       take(TEETH, .027, .768, .707),
       take(('flint_a', 'flint_b', 'flint_a'), .021, .476, (.873, 1.152),
            duration=.332, high=5770, release=.142),
       take(EMBERS, .083, .621, (.901, 1.216), high=7380),
       take(SHELLS, (.048, .109), .474, (1.058, 1.247), high=6500),
       room=.586, low=129)

# A swivel of the head, then a row of skulls. The attack has to read
# either at 1.11 or at 0.84, and launches can follow every six ticks.
master('soul_bolt.windup', .704, .553,
       take(('joint_a', 'joint_c'), 0, .617, (.947, 1.162), reverse=True, high=6380),
       take(('cry', 'hush_b'), .016, .717, (1.273, 1.547), reverse=True, high=4730),
       take(('pack_a', 'pack_b'), .04, .563, (.734, .884), offset=.071, reverse=True,
            attack=.116, release=.18, high=2060),
       take(('ivory_b', 'ivory_a'), .263, .569, .618),
       take(('molar_b', 'molar_c'), .419, .759, .83),
       take(('cello_d', 'cello_c'), .107, .698, (.721, .844), reverse=True, high=1160, release=.136),
       room=.58, low=118)
master('soul_bolt.windup_kindle', .681, .443,
       take(LIPS, .006, .842, (.635, .798), release=.251),
       take(CRACKS, .024, .534, .817),
       take('hot_coals', .019, .697, (.9, 1.11), offset=(.033, .637), release=.24),
       take(EMBERS, (.166, .241), .635, 1.11, release=.18),
       room=.264, high=7740)
master('soul_bolt.launch', .508, .574,
       take(MOLARS, .003, .724, (.657, .798)),
       take(LASHES, .015, .937, (.939, 1.15)),
       take(('hush_d', 'hush_b', 'hush_c'), .011, .446, (1.12, 1.437), offset=.105,
            duration=.264, reverse=True, high=4330, release=.104),
       take(('rook_b', 'pack_a', 'rook_c'), .021, .326, (.622, .872), reverse=True, high=2920, release=.175),
       room=.373)
master('soul_bolt.impact', .581, .458,
       take(TEETH, 0, .771, (.566, .722)),
       take(CRACKS, .014, .791, (.878, 1.084)),
       take(BITES, .029, .724, (.771, 1.163), high=6590),
       take(SHELLS, .033, .546, 1.277, high=7130, release=.179),
       room=.369)
master('soul_bolt.double_marked', .873, .401,
       take('molar_b', .006, .889, .563),
       take('molar_c', .181, .853, .872),
       take('tower_high', .023, .519, .358, offset=.173, reverse=True,
            high=1080, attack=.073, release=.429),
       take('flight_c', .027, .676, 1.287, reverse=True, low=241, high=4460, release=.36),
       take('shell_c', .161, .561, 1.213, high=2690),
       take('cello_c', .156, .736, .817, offset=.242, attack=.083, release=.296, high=2710),
       room=.739, low=153)

# Wriggling fingers. Palm, index, middle, ring, little. Leave enough
# space for the visual tell, then break the surface at the victim.
master('hands.windup', 1.555, .622,
       take('soil_claw', 0, .746, .844),
       take('finger_c', .068, .844, .551),
       take('finger_a', .282, .726, .648),
       take('finger_b', .45, .714, .773),
       take('crack_b', .604, .612, .878),
       take('crack_c', .731, .538, .973),
       take('grate_b', .652, .592, 1.39, reverse=True, low=121, high=2630, release=.168),
       take('shards', .724, .677, .977, high=7310),
       take('arch', .833, .515, .629, reverse=True, attack=.18, release=.184),
       room=.368)
master('hands.impact', .834, .392,
       take(EARTH, (.004, .049), .821, (.714, .917), high=7190),
       take(BOOTS, (.012, .042), .759, (.827, .916)),
       take(PINE, (.03, .089), .766, (.943, 1.161), high=6630),
       take(FINGERS, (.093, .164), .856, .891),
       take(MOLARS, (.227, .339), .629, .663),
       room=.35, high=8610)
master('hands.claw_impact', .773, .556,
       take(BOOTS, 0, .802, .738),
       take(FALLS, .012, .923, (1.18, 1.541)),
       take(CRACKS, .027, .693, (.631, .798)),
       take(FINGERS, (.032, .09), .752, .747),
       take(SPLINTERS, (.091, .157), .631, .693),
       take(EARTH, (.144, .203), .333, .825, high=6230),
       room=.396)

# The near and far mouths of a passage. Cloth and wings fold together
# at the departure, leaving the dry sound of a landing at the other end.
master('blink.warn', .351, .506,
       take('rook_c', 0, .744, 1.134, reverse=True, release=.104),
       take('hush_a', .006, .672, 1.713, reverse=True, high=5530, release=.099),
       take('ivory_c', .17, .632, 1.236),
       room=.201, low=219)
master('shift.warn', .605, .57,
       take('flight_c', 0, .715, 1.643, reverse=True, low=254, high=5510),
       take('tower_high', .017, .698, .46, offset=.116, reverse=True,
            attack=.118, release=.156, high=1350),
       take('hush_d', .033, .757, 1.327, reverse=True, high=4230),
       take('shell_e', .17, .453, 1.487, reverse=True, high=6310),
       room=.406)
master('ambush.warn', .583, .55,
       take('molar_c', .002, .627, .671),
       take('hush_c', 0, .801, 1.456, reverse=True, high=4960),
       take('hush_b', .044, .614, .842, reverse=True, high=4010),
       take('lip_a', .143, .544, .774, reverse=True, attack=.143, release=.153),
       take('tremble', .164, .61, 1.766, high=2050),
       room=.269, low=169)
master('teleport.depart', .677, .458,
       take(('flight_c', 'flight_a'), .009, .885, (1.47, 1.739), reverse=True, low=284, release=.211),
       take(('sleeve_d', 'sleeve_c'), .014, .489, 1.073, low=206, reverse=True),
       take(('rip_c', 'rip_a'), .031, .472, (.721, .958), high=6910),
       take(('hush_b', 'hush_a'), .053, .642, .943, reverse=True, high=4410, release=.26),
       room=.597, high=8360)
master('teleport.arrive', .705, .518,
       take(SOLES, .011, .908, (.792, .827)),
       take(('flight_c', 'flight_a'), .019, .584, (1.254, 1.569), low=207, release=.248),
       take(SHELLS, .071, .567, (.886, .996), high=5820, release=.171),
       take(MOLARS, (.092, .163), .697, .676),
       room=.516)
master('ambush.windup', .696, .456,
       take('cello_c', 0, .854, .842, reverse=True, attack=.086, high=1410),
       take('groan_a', .038, .735, .923, offset=.132, duration=.562, attack=.04, release=.106),
       take('sleeve_d', .239, .541, .967, reverse=True, low=158),
       take('shaft_b', .391, .58, .825, reverse=True),
       room=.416)
master('ambush.impact', 1.189, .628,
       take('shaft_a', 0, .713, .573),
       take('sod', .007, .819, .814),
       take('cello_a', .008, .984, .642, high=2060),
       take('fall_b', .013, 1, 1.52),
       take('shell_d', .057, .787, .719, high=6490),
       take('flight_a', .095, .554, 1.491, low=158),
       room=.982)

# Drain. Four heartbeats get closer together and then stop short.
# In the second phase the ribcage draws a voice in backwards.
master('drain.windup', 1.492, .648,
       take('beat_a', .006, .843, 1.539),
       take('beat_b', .474, .908, 1.765),
       take('beat_a', .846, .982, 1.938),
       take('beat_b', 1.167, 1.078, 2.173),
       take('molar_a', .012, .687, .426, high=514),
       take('molar_c', .478, .749, .449, high=649),
       take('molar_b', .857, .795, .463, high=697),
       take('molar_a', 1.173, .851, .518, high=848),
       take('lost', .049, .189, .751, reverse=True, low=156, attack=.099),
       take('chorale', .153, .369, .624, offset=3.865, attack=.329, release=.128, reverse=True,
            envelope=((0, 0), (.21, .619), (.34, .142), (.527, .93), (.729, .255), (.9, 1),
                      (1.033, .319), (1.23, 1))),
       take('hush_b', .761, .184, 1.054, reverse=True, high=4260),
       room=.504, low=46)
master('drain.windup_inhale', 1.403, .355,
       take('grasp', .008, .532, .731, high=3610),
       take('croc_b', .01, .666, .953, offset=.327, reverse=True, attack=.137, release=.257),
       take('voice_fall', .156, .706, .815, offset=.456, reverse=True, attack=.32, release=.212),
       take('suck', .618, .488, 1.469, high=5260, reverse=True),
       room=.604, low=106)
master('drain.end', 1.088, .527,
       take('beat_b', .006, .975, 1.625, duration=.118, release=.036),
       take('tear', .021, .656, .844),
       take('ivory_c', .078, .691, .476),
       take('lost', .088, .349, .834, release=.449),
       take('chorale', .053, .672, .721, offset=4.984, release=.246),
       room=.845)


# Siege. A roosting place cracks open high above the floor. The waves
# below it answer the bell with two joined voices and a scrape of earth.
master('siege.begin_call', 1.565, .501,
       take('cello_b', 0, .884, .612, high=1960),
       take('voice_rise', .014, .813, 1.368, release=.318),
       take('rook_b', .078, .493, .452, high=2730),
       take('flight_b', .286, .647, 1.256, low=192, release=.521),
       room=1.142)
master('siege.perch_warn', 1.952, .501,
       take('split_c', .005, .744, .729),
       take('strain', .039, .465, .861),
       take('tower_d', .07, .888, .362, high=1150, release=.917),
       take('hot_coals', .198, .545, 1.146, high=6130),
       take('chorale', .237, .491, .608, offset=2.16, reverse=True, attack=.227, release=.731),
       room=1.133)
master('siege.wave_call', 2.185, .514,
       take(('tower_c', 'tower_high'), 0, .851, (.319, .407), high=1180, release=1.12),
       take(('rook_b', 'rook_c'), .018, .564, .511),
       take(('howl_a', 'voice_high'), .027, .799, (.792, .898), attack=.019, release=.513),
       take(('groan_a', 'groan_b'), (.278, .441), .608, (.773, .894), release=.58),
       take(('fervor', 'soil_claw'), (.346, .672), .672, (.759, .856), high=5280),
       take(('flight_a', 'flight_b'), (.618, .811), .446, 1.195, low=211),
       room=1.558)
master('siege.landing_warn', 1.162, .522,
       take('split_b', .007, .861, .719, high=6410),
       take('rook_c', .092, .691, .528, reverse=True),
       take('cello_b', .107, .671, .773, reverse=True, high=1610),
       take('roll', .184, .719, .924, offset=1.274, attack=.238, release=.216),
       take('rip_c', .547, .617, .776, high=6270),
       room=.617)
master('siege.crash_impact', 1.628, .614,
       take('boot_c', 0, .878, .597),
       take('fall_c', .009, .971, 1.14),
       take('trunk', .026, 1, .86, high=3290),
       take('shaft_b', .065, .708, .558),
       take('bounce', .155, .683, .692, high=4220, release=.395),
       take('soil_claw', .213, .571, .733),
       room=.943, low=52)
master('siege.crash_souls', 1.897, .408,
       take('flight_a', .036, .632, .847, low=198),
       take('chorale', .047, .89, .774, offset=4.391, release=.593),
       take('pack_b', .098, .437, .652, reverse=True),
       take('hush_d', .128, .578, .812, reverse=True, high=4130),
       take('rook_b', .478, .429, .569),
       room=1.538, low=149)

# Soul fire above the players. One ignition and a long arc over
# thirty ticks, then a *pair* of impacts for every single marker.
# Scatter their attacks and reserve headroom for overlapping flames.
master('rain.launch', 1.575, .574,
       take('lash_d', 0, .815, .719),
       take('flicker', .021, .871, 1.254, high=7170),
       take('flare_b', .039, .743, .76),
       take('flight_b', .096, .529, 1.231, low=188),
       take('rook_a', .161, .644, .541, reverse=True, attack=.066, release=.212),
       take('hot_coals', .283, .657, 1.177, offset=.118, high=6690),
       take('lament', .313, .582, .598, offset=.668, reverse=True, attack=.19, release=.41),
       take('hush_a', .739, .443, .969, reverse=True, high=4670, release=.208),
       room=.797)
master('rain.impact_boom', 1.121, .194,
       take(EMBERS, (.003, .068), .886, (.637, .942)),
       take(BOOTS, (.005, .088), .839, (.679, .821)),
       take('trunk', (.059, .155), .457, (1.012, 1.347), high=786, release=.387),
       take(FALLS, (.016, .163), .913, (1.13, 1.556)),
       room=.458, low=48, high=7820)
master('rain.impact_souls', 1.339, .157,
       take('hot_coals', (.029, .108), .674, (1.034, 1.272), offset=(0, .164), high=6340),
       take(('voice_high', 'cry', 'voice_fall'), (.066, .217), .646, (.938, 1.251),
            offset=(.086, .195), attack=.103, release=.447),
       take(WHISPERS, (.129, .284), .546, (.893, 1.342), reverse=True, high=5320),
       room=1.008, low=215)


# A different body for the same voice. A little of the actor who
# played the robed master lives under the alligator and the hounds.
# Each call begins a different fight gesture, so keep the attacks apart.
master('step', .747, .493,
       take(BOOTS, 0, .954, (.615, .711)),
       take(FALLS, .016, .872, (1.268, 1.573)),
       take(PINE, (.034, .097), .588, (.886, 1.137), high=4400),
       take(TEETH, (.108, .174), .656, (.397, .512)),
       take(SHELLS, (.143, .22), .38, 1.141, high=5410),
       room=.373, low=49)
master('voice.snarl', .883, .502,
       take(WARNINGS, 0, .931, (.764, .931), release=.241),
       take(('arch', 'voice_rise', 'groan_a'), .026, .627, (.699, .853),
            offset=(.049, .17), duration=.709, release=.264),
       take(SNARLS, (.046, .101), .651, (.593, .742), release=.259),
       take(FINGERS, (.409, .528), .431, .791, high=4260, release=.167),
       room=.503, low=83)
master('voice.rattle', .833, .567,
       take(JOINTS, .003, .737, (.719, .873), high=7410, release=.195),
       take('clatter', (.01, .064), .776, (1.217, 1.466)),
       take(TEETH, (.05, .126), .739, (.451, .59)),
       take(SHELLS, (.116, .212), .686, (1.072, 1.269), high=6030),
       take(('hound', 'growl_b', 'warning_c'), (.068, .176), .642, .751,
            offset=(.07, .175), attack=.107, release=.244),
       room=.411, low=92)
master('voice.roar', 1.824, .479,
       take(('growl_b', 'hound'), 0, .687, (.633, .715), release=.392),
       take(('roar', 'groan_b'), .043, .982, (.723, .842), release=.411),
       take(('croc_b', 'croc_a'), .056, .813, .974, offset=(.062, .419), release=.479),
       take(('voice_high', 'howl_a'), .203, .489, .887, release=.527),
       take(('warning_c', 'warning_a'), .309, .553, .569, release=.595),
       room=1.284, low=67, high=5770)
master('voice.growl', .994, .479,
       take(('croc_a', 'croc_b', 'hound'), .006, .887, (.873, 1.064), offset=(.146, .473), release=.281),
       take(GROWLS, .023, .737, (.708, .844), release=.301),
       take(('groan_a', 'groan_b', 'voice_rise'), .076, .571, .719,
            offset=(.139, .291), reverse=True, attack=.27, release=.267),
       room=.517, low=64, high=3280)

# Reach, grab and throw. Empty fingers which miss should close on air
# with a hollow clack. On a hit the leather creaks all the way up.
master('swipe.swing', .87, .569,
       take(LASHES, .009, .938, (.616, .764)),
       take(('fray_a', 'fray_b', 'fray_c'), .021, .681, (1.051, 1.216), high=7430),
       take('draw', .073, .427, (1.267, 1.417), high=4870, low=342, reverse=True, release=.292),
       take(SNARLS, (.089, .158), .517, (.625, .921), release=.261),
       take(FINGERS, (.097, .188), .636, (.634, .781)),
       room=.431)
master('grab.hit', 1.287, .553,
       take(('sod', 'boot_d'), .006, .744, .725),
       take(BITES, .015, .809, .68),
       take(FINGERS, (.046, .102), .836, .74),
       take(('strain', 'grasp'), .094, .798, (.973, 1.105)),
       take(('throat_b', 'warning_b'), .142, .704, .572),
       take(('sinew_b', 'sinew_d'), (.679, .79), .419, 1.257, high=4470, release=.182),
       room=.512)
master('grab.miss', .695, .539,
       take('sleeve_a', 0, .688, .734, low=191),
       take('molar_c', .048, .846, .417),
       take('ivory_a', .062, .836, .683),
       take('joint_c', .091, .658, 1.159, high=6980),
       take('shell_d', .114, .474, 1.148, high=6710),
       room=.439)
master('grab.impact', 1.462, .624,
       take('lash_a', 0, .741, .549),
       take('sod', .006, .817, .621),
       take('fall_a', .009, .964, 1.136),
       take('crack_c', .021, .704, .514),
       take('trunk', .042, .997, .981, high=2660),
       take('earth_c', .051, .695, .71),
       take('grate_b', .137, .476, 1.13, high=2480, release=.364),
       room=.861, low=51)

# The claws rake the dirt every eight ticks while he sights the line,
# then we hear five-tick gallops under the roar. Don't let the first
# footfall obliterate the launch, or the next one cover the bite.
master('rush.windup_claws', .381, .41,
       take('soil_claw', 0, .827, 1.694, high=6470),
       take('molar_a', .008, .712, .683),
       take('finger_b', .061, .778, 1.189),
       take('earth_a', .088, .472, 1.213, high=6810),
       room=.155)
master('rush.launch', 1.095, .516,
       take('fall_b', 0, .851, 1.334),
       take('boot_b', .013, .793, .623),
       take('split_c', .016, .743, .718, high=5730),
       take('fervor', .019, .558, 1.257),
       take('sleeve_c', .044, .574, .708, low=176),
       take('fray_a', .08, .566, .974, high=6450),
       room=.712)
master('rush.step', .362, .412,
       take(BOOTS, .002, .81, (1.094, 1.249)),
       take(FALLS, .013, .983, (1.482, 1.787)),
       take(CRACKS, (.047, .069), .374, .872, high=5420),
       take(MOLARS, (.097, .119), .688, .567),
       room=.206, low=47, high=9980)
master('rush.bite', .793, .57,
       take(TEETH, 0, .849, (.341, .464)),
       take(MOLARS, .011, .658, (.456, .578)),
       take(BITES, .04, .959, (.642, .713), high=7490),
       take(CRACKS, (.024, .058), .958, (.538, .617)),
       take(('growl_b', 'growl_a', 'lip_b'), (.049, .074), .562, (.853, .974), release=.266),
       take(FINGERS, (.115, .177), .661, .895),
       room=.379)
master('rush.throw', .949, .578,
       take('sleeve_b', 0, .782, .579, low=158),
       take('lash_b', .016, .871, .657),
       take('growl_a', .019, .719, .871),
       take('joint_a', .056, .468, .743, high=6310),
       take('gasp_b', .148, .42, .677, reverse=True),
       room=.674)


# Grave Dive, 24 ticks under, 80 tunnelling, 20 warning. The tunnel
# tiles meet at .225 s with 199 ms of equal-power overlap. The warning
# tiles meet at .245 s under a single, rising creak in the earth.
master('dive.sink', 1.427, .587,
       take('boot_c', .005, .817, .693),
       take('sod', .014, .857, .741),
       take('suck', .036, .749, 1.198, high=4240),
       take('growl_b', .041, .617, .848, release=.512),
       take('split_a', .168, .633, .737, high=5830),
       take('grate_b', .34, .632, .934, high=1760, release=.324),
       take('fervor', .358, .671, 1.131, high=3140, release=.264),
       room=.5)
master('dive.tunnel_loop', .424, .301,
       take('roll', 0, .444, (.623, .756), offset=(.31, 1.731), high=525),
       take('grate_b', 0, .762, (.667, .888), offset=(.012, .561), high=1110),
       take(('fervor', 'grate_a', 'shuffle_c', 'soil_claw'), 0, .533, (.477, .643),
            offset=(0, .1), high=2630),
       take(PINE, (.004, .061), .654, (.653, .866), offset=(.05, .162), high=4180),
       take(EARTH, (.061, .257), .597, (.637, .854), high=3740),
       room=.241, overlap=.199, low=62)
master('dive.warn', 1.013, .505,
       take('grate_a', .005, .871, 1.107, high=2030, release=.138),
       take('croc_b', .016, .827, .826, offset=.042, high=1760, release=.176),
       take('roll', .048, .579, .844, offset=1.41, attack=.213, release=.199),
       take('shards', .163, .738, .939, high=7450),
       take('growl_c', .266, .614, .926, offset=.243, reverse=True, attack=.143, release=.173),
       room=.496)
master('dive.warn_loop', .369, .376,
       take('clatter', 0, .839, (.675, .908), offset=(.02, .463)),
       take(FINGERS, .011, .647, (.618, .866)),
       take(EARTH, (.033, .074), .826, (.866, 1.083)),
       room=.208, overlap=.124, low=155, high=7060)
master('dive.impact_emerge', 1.727, .527,
       take('warning_c', .011, .88, .794, release=.433),
       take('roar', .044, .819, .83, release=.346),
       take('earth_b', .064, .757, .673),
       take('split_c', .115, .739, .693),
       take('earth_c', .224, .692, .729),
       take('flight_a', .27, .439, 1.147, low=169),
       room=1.138, low=118)
master('dive.impact_boom', 1.748, .588,
       take('sod', 0, .746, .662),
       take('trunk', .006, .991, .711, high=3370),
       take('fall_b', .021, .836, 1.43),
       take('drum', .022, .713, .593, release=.719, high=730),
       take('grate_b', .14, .588, .743, high=2420, release=.371),
       take('boot_d', .507, .477, .774),
       room=1.076, low=48)


# At a quarter of his health the fire bursts straight out of his
# ribs. Tick eight is the release, concurrent with one of his roars.
master('frenzy.charge', .827, .553,
       take('beat_b', .001, .742, 2.047),
       take('suck', .007, .872, 1.378, offset=.186, duration=.369, reverse=True),
       take('roll', .009, .673, 1.337, offset=1.827, duration=.356),
       take('flare_a', .016, .684, 1.093, reverse=True),
       take('finger_c', .186, .712, .743),
       take('hot_coals', .272, .561, 1.279, offset=.219, release=.303),
       room=.391, low=51)
master('frenzy.release_shriek', 2.217, .489,
       take('staff_break', 0, .866, .542),
       take('cello_b', .024, .889, .688, high=1380),
       take('flicker', .071, .687, .977, high=6900),
       take('lament', .121, .899, .958, attack=.119, release=.515),
       take('pack_b', .371, .513, .68, reverse=True, attack=.198),
       take('rook_b', .602, .447, .586, reverse=True),
       room=1.624, low=109, high=6840)

# Harvest. Three simultaneous parts to the scream. The animal starts
# it, the man loses control of it, and the trapped choir carries it.
master('harvest.scream_roar', 2.073, .424,
       take('warning_a', 0, .968, .671, high=3370),
       take('croc_a', .018, .836, 1.066, offset=.471, release=.611),
       take('groan_b', .153, .784, .836, high=2860, release=.479),
       take('drum', .198, .473, .516, release=.683),
       room=1.292, low=56, high=4110)
master('harvest.scream_shriek', 2.089, .339,
       take('howl_a', .074, .846, 1.038, attack=.091, release=.434),
       take('cry', .161, .713, 1.276, attack=.078, release=.414),
       take('rook_c', .275, .497, .468),
       take('pack_a', .39, .669, .79, reverse=True, attack=.148, release=.657),
       room=1.533, low=243, high=5290)
master('harvest.scream_wail', 2.698, .309,
       take('voice_fall', .174, .76, 1.074, attack=.104, release=.478),
       take('chorale', .297, .682, .638, offset=3.958, attack=.619, release=.715),
       take('stag_b', .413, .572, .886, attack=.271, release=.681),
       take('hush_b', 1.056, .382, .843, reverse=True, high=4260),
       room=1.781, low=131)
master('harvest.spot_warn', .97, .333,
       take(('flicker', 'hush_d'), .012, .764, (.918, 1.177), reverse=True, high=4710),
       take(EMBERS, (.009, .084), .773, (.851, 1.073)),
       take(('voice_high', 'arch'), (.071, .141), .536, 1.267, reverse=True, attack=.178, release=.24),
       take(EARTH, (.529, .688), .766, .908, high=7190, release=.109),
       room=.479)
master('harvest.raise', 1.34, .356,
       take(GRAVEL, (.006, .081), .72, (.668, .815)),
       take(('flare_c', 'flare_a', 'flare_b'), (.029, .114), .558, .643, reverse=True),
       take(('gasp_a', 'lost', 'gasp_b'), (.081, .273), .547, .715, reverse=True),
       take(SHELLS, (.112, .292), .627, .867, reverse=True, high=6320),
       take('chorale', (.173, .27), .629, (.848, 1.092), offset=(.152, 2.043),
            attack=.197, release=.487),
       room=.914)
master('harvest.absorb', 1.082, .411,
       take(('suck', 'grasp'), 0, .732, 1.348, reverse=True, high=5420),
       take(('hush_b', 'flare_c'), .026, .733, 1.219, reverse=True, high=4510),
       take(('pack_a', 'cry'), .04, .578, .853, reverse=True, attack=.168, release=.357),
       take(MOLARS, .372, .858, .581),
       take(('beat_b', 'beat_a'), .418, .873, 1.711),
       room=.706, low=57)
master('harvest.soul_hurt', .637, .374,
       take(('cry', 'voice_high', 'voice_fall'), .008, .638, (1.197, 1.395), offset=.163,
            duration=.444, release=.183, reverse=True),
       take(SHELLS, .019, .745, 1.197, high=7130, release=.161),
       take(WHISPERS, .032, .485, (1.337, 1.633), reverse=True, high=4240, release=.18),
       room=.456, low=213)
master('harvest.soul_destroyed', 1.476, .473,
       take(JOINTS, 0, .898, (.864, 1.11), high=7680),
       take(SHELLS, .034, .781, (.738, .893), high=7160),
       take(('arch', 'cry', 'voice_high'), .023, .592, (1.196, 1.423),
            duration=.928, reverse=True, release=.361),
       take('chorale', .072, .543, (1.081, 1.233), offset=(4.191, 4.516), attack=.097, release=.427),
       take(EMBERS, .143, .442, 1.126),
       room=1.156, low=176)

# The man outlives the beast by a second. His last heartbeat catches
# against the staff, and the opening bells return in reverse order,
# now a register higher. Leave the birds in the final decay.
master('death', 5.863, .604,
       take('howl_b', .001, .828, .789, release=.474),
       take('warning_c', .014, .719, .838, release=.638),
       take('croc_b', .027, .536, .904, offset=.422, duration=1.312, release=.493),
       take('staff_break', .061, .79, .619),
       take('shards', .177, .647, .677),
       take('voice_fall', .296, .75, 1.137, release=.657),
       take('trunk', .781, .789, 1.051, high=3240),
       take('shell_b', .837, .582, .604, high=6250),
       take('beat_a', 1.421, .847, 1.77),
       take('molar_b', 1.437, .437, .572, high=1200),
       take('shaft_a', 1.643, .394, .739),
       take('tower_d', 2.12, .637, .67, high=2540, release=1.794),
       take('chorale', 2.163, .718, .937, offset=2.458, attack=.688, release=1.397),
       take('flight_a', 2.63, .297, .876, low=247, attack=.179, release=.409),
       take('tower_c', 2.882, .554, .997, high=4360, release=1.475),
       room=1.956, low=49)
