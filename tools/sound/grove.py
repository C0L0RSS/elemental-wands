"""Nature. Dry husks in flight, green stalks under load, and water for healing.

The blackcap sits close to the wearer. Save the full phrase of the blackbird
for the large wave. Tiny flower projectiles need to stay out of both calls.
"""
from foley import Bank, take

bank = Bank('grove', impulse='rooms/woodland')
SOUNDS = bank.sounds


def spell(event, *args, **kwargs):
    kwargs.setdefault('room', .42)
    bank.cue('spell.nature.' + event, *args, **kwargs)


# A winged seed. A short flick is enough for release. The little stutter as
# the wings find the air comes from the seeds loose inside a real dried pod.
GOURD = ('gourd_a', 'gourd_b', 'gourd_c')
SHELL = ('shell_a', 'shell_b', 'shell_c')
STALK = ('stalk_a', 'stalk_b', 'stalk_c')
CELERY = ('celery_a', 'celery_b', 'celery_c')
SHOOT = ('reed_a', 'reed_b', 'reed_c')
SPRIG = ('sprig_a', 'sprig_b', 'sprig_c')
SAP = ('sap_a', 'sap_b', 'sap_c')
WALNUT = ('walnut_a', 'walnut_b', 'walnut_c')
PECAN = ('pecan_a', 'pecan_b', 'pecan_c')

spell('seed.cast', .469, .606,
      take('pod_chatter', 0, .72, (1.16, 1.4), duration=.165),
      take(GOURD, .004, .61, .65), take(SHOOT, .01, .78, .89, low=232),
      take('flutter', .033, .57, (2.3, 2.77), low=274, offset=(.055, .12), duration=.214),
      take(('bush_f', 'wing', 'thin_leaf'), .044, .66, .97, duration=.242,
           low=510, high=12700, attack=.008, release=.094),
      take(('pod_tilt', 'pod_shed', 'pod_roll'), .1, .52, 1.32, duration=.251, release=.14))
spell('seed.hit_block', .51, .51,
      take(PECAN, 0, .72, .52), take(WALNUT, .01, .89, .75, duration=.21),
      take('moss', .004, .6, 1.11, offset=.092, duration=.24, high=2900),
      take(('branches', 'dried_c', 'dried_b'), .045, .71, .69, low=255, high=7840,
           duration=.322, release=.163),
      take(('gourd_c', 'gourd_a', 'gourd_b'), (.109, .142), .52, 1.04),
      take('kernel', (.204, .253), .35, .69, high=6810),
      take('pod_tip', .308, .25, .87), room=.24, high=10700)
spell('seed.hit', .52, .59,
      take(SHELL, 0, .61, .47), take(CELERY, .006, .95, .87, duration=.186),
      take(('ripe_a', 'ripe_b', 'squash'), .024, .69, (.86, 1.12)),
      take(SAP, .01, .78, 1.02),
      take('dew_b', .037, .48, 1.25, envelope=((0, 1), (.24, .6), (.36, 0))))

# Three vines unspool in three ticks. The tip closes earlier against cover.
# Keep the bite in the contact, never a second snapped jaw baked into the cast.
spell('thornbite.cast', .408, .63,
      take(('reel_a', 'reel_b', 'reel_c'), 0, 1, .83, duration=.167),
      take(('thorn_a', 'thorn_b', 'thorn_c'), .001, .45, .65, duration=.135),
      take(('bush_a', 'bush_b', 'bush_c'), .011, .96, .96, duration=.222,
           envelope=((0, 1), (.108, 1), (.189, .05))),
      take(('reed_b', 'reed_c', 'reed_a'), .038, 1, .64, duration=.163),
      take('brush', .183, .3, 1.25, reverse=True, release=.064, high=9650))
spell('thornbite.hit', .47, .7,
      take(('shears_a', 'shears_b', 'shears_c'), 0, 1, .84),
      take(('crunch_a', 'crunch_b', 'crunch_c'), .007, 1, .68),
      take(('cushion_a', 'cushion_c', 'cushion_d'), 0, .63, 1.29, offset=.053, high=2000),
      take(CELERY, .057, .53, 1.26, duration=.203),
      take(SAP, .022, .53, .84, duration=.237),
      take('drop', .103, .32, (.78, .98), high=4200), room=.25)

# A thrown bud has weight and broad folded leaves. A planted one digs into
# the soil. The little shoulder bird can't possibly make the same ground hit.
spell('sentry_bloom.throw', .53, .59,
      take(('strip_a', 'strip_b', 'strip_d'), 0, .61, (.83, 1.09)),
      take(('cord_b', 'cord_c', 'cord_a'), .002, .87, (1.08, 1.37)),
      take(('frond', 'bough', 'bush_d'), .036, .59, 1.14, offset=(.015, .073), duration=.378,
           low=265, high=11600, attack=.037, release=.16),
      take(('pop', 'pop', 'drop'), .067, .69, (.79, 1.07)),
      take('pod_tip', (.097, .125), .44, .81),
      take(('pod_tip', 'kernel', 'pod_tilt'), (.18, .227), .31, .96, duration=.149),
      take(('pod_tip', 'sprig_a', 'gourd_a'), (.272, .338), .21, 1.29))
spell('sentry_bloom.plant', .935, .62,
      take(('sand_b', 'sand_e'), 0, .92, .85),
      take(('root_a', 'root_b'), .014, .77, .77, duration=.51, low=154, high=9970),
      take('pull', .067, .86, .715, duration=.287),
      take(('strip_b', 'strip_c'), .12, .61, .65),
      take(('stalk_a', 'stalk_c'), .237, .8, .97),
      take(('bush_f', 'bush_g'), .28, .62, 1.24, release=.102),
      take(GOURD, .406, .43, 1.25), take('pod_tip', .487, .3, 1.39))
spell('shoulder_bloom.plant', 1.04, .47,
      take(('strip_d', 'strip_a'), 0, .75, 1.3, duration=.237),
      take(('celery_a', 'celery_b'), .102, .66, 1.1, duration=.151),
      take(('bush_a', 'bush_f'), .09, .55, 1.46, attack=.031),
      take('pop', .178, .64, 1.13),
      take(('blackcap', 'answer'), .224, .54, (.81, .93), low=1150), room=.55)
# A recoil from a hollow mouth. Never a full winged-seed cast. Two heads
# per plant can alternate during the blessing and two flowers can fire together.
spell('sentry_bloom.shot', .259, .49,
      take(('husk_a', 'husk_b', 'husk_c'), 0, .61, (.57, .78), duration=.083, release=.03),
      take(STALK, .002, .89, 1.34, duration=.135),
      take(('pop', 'sap_b', 'drop'), .017, .51, (1.41, 1.98), high=6570),
      take(('strip_b', 'strip_c', 'strip_a'), .001, .74, 1.41, duration=.126),
      take(('kernel', 'pod_chatter', 'pod_tip'), .046, .52, (.97, 1.49), duration=.141),
      take('dew_a', .023, .38, (1.29, 1.75), offset=.036, duration=.165), room=.133)
spell('sentry_bloom.grow', .93, .373,
      take(('log_a', 'log_b'), .002, .42, 1.31, high=2100),
      take('stretch', 0, .61, 1.24, offset=(.11, .36), duration=.356, high=6300),
      take('bubbles', .031, .74, 1.64, offset=(.1, .54), duration=.45, release=.18),
      take(('strip_a', 'strip_c'), .152, .67, 1.16),
      take(('bush_g', 'fresh'), .164, .76, .87, duration=.58, low=330, high=8330, release=.211),
      take(('crunch_a', 'stalk_c'), .136, .59, .702, duration=.376),
      take('pod_chatter', .36, .51, 1.44), take('dew_a', .417, .43, 1.35))
spell('sentry_bloom.collect', 1.55, .61,
      take('strip_b', 0, .48, 1.34), take('bush_d', .012, .66, 1.26, reverse=True, duration=.325),
      take('pour', .044, .82, 1.33, offset=.058, duration=1.08, attack=.033, release=.27),
      take('inside', .009, .72, 1.5, low=157, reverse=True, duration=.668, release=.28),
      take('drop', .232, .7, 1.01), take('dew_b', .356, .49, 1.26),
      take('answer', .442, .37, .819, low=1350), room=.76)
spell('sentry_bloom.wilt', 1.14, .45,
      take(('strip_c', 'strip_d'), 0, 1, .77),
      take(('dried_a', 'dried_c'), .028, .76, .64, duration=.73, high=8800,
           envelope=((0, .26), (.17, .97), (.53, .73), (.72, 0))),
      take(('sprig_a', 'sprig_b'), .204, .43, .95),
      take(('pod_shed', 'pod_roll'), .455, .39, .85, release=.23),
      take('kernel', .826, .24, .61))

# Stored energy ruptures the berry, then the casing throws its thorns.
spell('overripe.burst', 1.225, .7,
      take(('shell_a', 'shell_c'), 0, .8, .48),
      take('squash', 0, 1, .6, high=2800),
      take(('sand_a', 'sand_b'), .009, .96, .58, high=3300),
      take(('ripe_b', 'ripe_a'), .012, .93, .62, high=8900),
      take('snap', .017, .66, 1.36, offset=.28, duration=.317, high=7400),
      take(('splash', 'scoop'), .021, .89, .55, duration=.553, high=6600, release=.195),
      take('sap_a', .069, .75, .63),
      take(('bush_b', 'bush_d'), .061, .65, .62, low=220),
      take('crunch_b', .086, .47, .93), take('reel_a', .078, .31, .83),
      take('reel_c', .152, .27, .95), take(SPRIG, .244, .4, .79),
      take('branches', .187, .59, .7, high=8760, duration=.61, release=.27),
      take('gourd_a', .472, .29, .61), take('gourd_c', .614, .21, .87), room=.56, high=12600)

# A heavy seed case. Open three broad petals in quick succession. For the
# launch, let the stems bend under the rider, snap back and scatter pollen.
spell('springbloom.cast', .583, .65,
      take(('gourd_a', 'gourd_c'), 0, .66, .49), take(('pluck_b', 'pluck_a'), 0, .85, 1.13),
      take('whip', .021, .79, .83), take('lilt', .078, .64, 1.61),
      take('lashed', .016, .77, 1.31, offset=(.032, .141), duration=.4,
           low=400, attack=.022, release=.17), take('pod_chatter', .179, .37, 1.34))
spell('springbloom.land', .876, .65,
      take('sand_c', 0, .97, .71), take('cushion_a', 0, .92, .88, offset=.062),
      take('bush_a', .049, .67, 1.55), take('bush_b', .09, .71, 1.31),
      take('bush_f', .12, .77, .89),
      take('celery_b', .178, .91, 1.32, duration=.239),
      take('gourd_c', .226, .44, .62), take('skip', .316, .62, 1.215, duration=.45), room=.44)
spell('springbloom.launch', .974, .68,
      take(('cushion_b', 'cushion_d'), 0, .84, (.64, .72), offset=.042),
      take(('stalk_b', 'stalk_a'), .005, .75, .82, duration=.147),
      take('bounce', 0, .51, 1.04, duration=.235, low=72, high=1680),
      take('string', .038, .67, 1.15), take('tension', .029, .72, (.93, 1.13), reverse=True, duration=.32),
      take('wingbeats', .069, .7, 1.6, duration=.51, low=113),
      take(('bush_g', 'bush_e'), .077, .84, .782, low=296, high=10100),
      take('pod_shed', .083, .62, 1.58, offset=.3, duration=.348),
      take('dew_b', .269, .37, 1.42), take('takeoff', .192, .46, .778, low=1570), room=.61)

# The moving fibre and the tensioned rope separate in time. The release
# plays at the rider when the vine actually lets go, even on a short ride.
spell('vine_swing.cast', 1.039, .656,
      take(('strip_a', 'strip_c'), 0, .87, 1.15),
      take(('twist_a', 'twist_b'), .011, .95, .657, low=130),
      take('frond', .062, .66, .78, offset=(.23, .33), duration=.442, low=360, release=.14),
      take(('cord_a', 'cord_c'), .129, .87, .89),
      take(('rope_a', 'rope_b'), .176, .78, .58),
      take('bamboo', .211, .4, 1.17, offset=.131, low=210, high=8200, attack=.047, release=.134),
      take('stretch', .257, .58, .86, offset=(.16, .41), duration=.28, high=6600, release=.094),
      take('moss', .329, .52, .92, offset=.053, duration=.52, release=.183), room=.58)
spell('vine_swing.release', .599, .54,
      take(('sprig_a', 'sprig_c'), .004, .9, 1.27),
      take(('pluck_b', 'pluck_a'), .003, 1, 1.75),
      take('reel_c', .041, .64, .81, reverse=True), take('pull', .012, .56, 1.42, reverse=True),
      take(('dried_a', 'dried_b'), .055, .54, 1.41, low=490, duration=.325, release=.149))

# The ripple reaches the outermost grass in twelve ticks. Follow it with
# a little flight from the tree line. Nothing sustained for the 12 s buff.
spell('full_bloom.cast', 3.95, .725,
      take('pine_split', 0, .65, 1.4, duration=.51, high=6400, release=.173),
      take('tree_thud', 0, .95, .86, offset=.091, high=2600),
      take('cushion_c', .012, .81, .78, offset=.053),
      take('ripe_a', .024, .66, .78),
      take('fresh', .033, .91, .68, low=307, duration=.84, release=.29),
      take('splash', .09, .72, .74, low=155, high=6470),
      take('bush_a', .115, .81, .826), take('dew_a', .16, .48, .96),
      take('bush_d', .195, .75, .721), take('pod_roll', .228, .54, .81),
      take('wingbeats', .25, .54, 1.26, low=117),
      take('pour', .201, .67, .925, duration=1.31, release=.45),
      take('flutter', .448, .55, 1.55, low=153),
      take('inside', .164, .47, .94, reverse=True, low=130, release=.37),
      take('spring', .27, .365, .86, low=442, high=7400, duration=3.14, attack=.21, release=1.63),
      take('woods', .25, .39, .81, low=1280, high=7940, attack=.23, release=1.2),
      take('blackbird', .515, .37, .901, low=1230, high=7260, attack=.037,
           envelope=((0, .84), (.86, 1), (2.51, .59), (3.06, 0))),
      take('dried_c', .763, .239, .58, high=7330, release=.45),
      take('wing', 1.217, .27, .73), take('kernel', 1.638, .19, .89),
      take('bush_e', 1.771, .227, .735, reverse=True, attack=.217, release=.194),
      take('stream', 2.081, .28, 1.015, low=510, high=8140, release=.53),
      take('dew_b', 2.495, .245, 1.13), room=.975, low=48)


# The old oak still has a summon path in the fixtures. The Roc landing also
# uses the heart and release. Give the crown a woodpecker living in its branches.
spell('overgrowth.cast', .784, .56,
      take(('husk_b', 'husk_c'), .001, .54, .38, low=100, high=2450),
      take(('shell_a', 'shell_b'), .01, .71, .79),
      take(('scrape', 'pull'), .02, .82, (1.05, 1.2), high=5390),
      take(('root_b', 'branches'), .054, .66, .92, duration=.428, release=.193),
      take(('pod_roll', 'pod_shed'), (.151, .21), .68, (1.24, 1.4), release=.156))
spell('overgrowth.awaken', 1.85, .586,
      take('sand_d', 0, .72, .66), take('logs', .012, 1, .55, duration=.85, release=.32),
      take('pine_split', .026, .86, .72, duration=1.35, release=.37),
      take('dig', .039, .46, .61), take('log_a', .165, .6, .59),
      take('root_a', .204, .51, .64), take('strip_b', .239, .49, .37),
      take('twig_rain', .422, .37, 1.27), take('log_c', .589, .55, .56),
      room=.73, low=43)
spell('overgrowth.grow_stage', .734, .461,
      take(('log_b', 'log_d'), 0, .81, .74), take(('strip_a', 'strip_d'), .016, .69, .55),
      take('snap', .027, .71, 1.17, offset=(.042, .4), duration=.486, release=.186),
      take(('root_a', 'root_b'), .054, .58, .85, offset=.08, duration=.56, release=.211),
      take('pecan_a', .126, .36, .5), take('pecan_c', .179, .2, .72))
spell('overgrowth.grow_canopy', 2.29, .55,
      take('tree_crash', 0, .64, 1.35, offset=.29, low=69, high=4120),
      take('shrubs', .024, .74, .858, low=232, high=8150, duration=1.034, release=.45),
      take('bough', .062, .71, .9, reverse=True, low=315),
      take('crown', .088, .47, .717, low=184, high=5620,
           envelope=((0, 0), (.186, .9), (.6, .61), (1.6, 0))),
      take('pecker', .43, .48, .965, low=710), take('takeoff', .993, .35, .81, low=1200),
      take('wingbeats', .991, .43, 1.34, low=150), room=.83)
spell('overgrowth.empower', 1.366, .597,
      take('hollow_a', .003, .93, .74, high=620),
      take('inside', .036, .54, 1.18, duration=.773, release=.31),
      take('hollow_b', .177, .77, .891, high=870),
      take('sap_b', .22, .72, .75),
      take('lilt', .272, .58, 1.06),
      take('dew_a', .484, .52, 1.31), take('strip_d', .704, .26, 1.17), room=.66)
spell('overgrowth.break', 2.616, .69,
      take('splinters', 0, 1, .892, duration=1.43, release=.312),
      take('log_c', .003, .79, .553), take('scrape', .053, .43, .581),
      take('fir', .086, .67, .956, low=181, high=8700),
      take('tree_crash', .558, .98, .864, low=42), take('tree_thud', 1.061, .93, .751),
      take('log_d', 1.316, .56, .615), take('logs', 1.585, .33, 1.04),
      take('branches', 1.647, .29, .83), room=.86, low=42)
spell('overgrowth.end', 1.689, .479,
      take('strip_a', 0, .64, .73), take('pull', .019, .74, .62, reverse=True),
      take('twig_rain', .078, .6, 1.27),
      take('dried_a', .072, .59, .73, low=370, high=7620, release=.32),
      take('dried_c', .28, .421, .78, low=410, high=5950, reverse=True, release=.37),
      take('kernel', .529, .38, .748), take('pod_tip', .681, .341, .96),
      take('gourd_a', 1.052, .18, .63), room=.73)


# Footfalls are deliberately close and short. The four takes for each surface
# alternate real left and right contacts. Leave the air free between them.
SOLE = ('sole_a', 'sole_b', 'sole_c', 'sole_d')
CRUST = ('clinker_a', 'clinker_b', 'clinker_c')

bank.cue('block.bark.step', .353, .526,
         take(SOLE, 0, 1, .91), take(('strip_a', 'strip_b', 'strip_c', 'strip_d'), .011, .28, .79),
         take('dried_b', .041, .16, .74, offset=(0, .29), duration=.173, release=.072),
         room=.14, high=9600)
bank.cue('block.bark.hit', .256, .523,
         take(PECAN, 0, .9, .72), take(('strip_a', 'strip_c', 'strip_b'), .013, .83, 1.21),
         take('log_a', .001, .46, 1.11, high=980))
bank.cue('block.bark.break', .7, .624,
         take(('log_d', 'log_c', 'log_b'), 0, .7, .872),
         take(('sprig_a', 'sprig_b', 'sprig_c'), .017, 1, .619),
         take('snap', .049, .77, .974, offset=(.05, .581), duration=.42, release=.13),
         take(('strip_d', 'strip_a', 'strip_b'), .145, .48, .784),
         take('detritus', .194, .36, .95), room=.26)
bank.cue('block.bark.place', .484, .578,
         take(('log_a', 'log_b'), 0, .87, .736), take(('hollow_b', 'hollow_a'), .001, .91, 1.14),
         take('scrape', .019, .42, 1.12, duration=.244, release=.104), room=.221)
bank.cue('block.bark.fall', .58, .588,
         take(('hollow_a', 'hollow_b'), 0, 1, .785), take(('log_c', 'log_d'), .012, .58, .881),
         take(('strip_c', 'strip_b'), .054, .52, .799), take('branches', .078, .24, 1.23),
         room=.224)
bank.cue('block.bloom.step', .373, .495,
         take(('boot_a', 'boot_b', 'boot_c', 'boot_d'), 0, 1, (.84, 1.071)),
         take(('dried_b', 'dried_c', 'dried_a', 'moss'), .01, .35, (.76, 1.14),
              offset=(.013, .16), duration=.239, release=.086),
         high=10300)
bank.cue('block.bloom.hit', .26, .443,
         take(CELERY, 0, .78, 1.02, duration=.156), take(('brush', 'thin_leaf', 'wing'), .008, .72, 1.08),
         take('moss', 0, .56, 1.34, high=3700, offset=.126))
bank.cue('block.bloom.break', .549, .533,
         take('pull', 0, 1, (.854, 1.207)), take(STALK, .038, .84, .773),
         take(('bush_b', 'bush_a', 'bush_c'), .029, .81, .87, release=.149),
         take(SPRIG, .079, .47, 1.22), room=.22)
bank.cue('block.bloom.place', .489, .512,
         take(('moss_step_b', 'moss_step_a'), .003, .93, .943),
         take(('strip_d', 'strip_a'), .013, .76, .854),
         take(('dig', 'root_a'), .025, .67, 1.181, duration=.341, release=.114))
bank.cue('block.bloom.fall', .565, .547,
         take(('cushion_a', 'cushion_d'), 0, 1, .773, offset=.037),
         take(('bush_f', 'bush_d'), .008, .61, .791, release=.194),
         take('stalk_c', .039, .49, .926, high=6500))
bank.cue('block.ash.step', .407, .487,
         take(('flour_a', 'flour_b', 'flour_c', 'flour_d'), 0, 1, (.877, 1.099)),
         take(CRUST, .02, .269, .834), take('bed', .033, .414, 1.13,
                                            offset=(.011, .976), duration=.265, release=.103),
         high=8800)
bank.cue('block.ash.hit', .239, .434,
         take(CRUST, .006, .91, 1.23), take(('sand_d', 'sand_e', 'sand_c'), 0, .64, .919),
         take('coal', .037, .32, .67, duration=.183))
bank.cue('block.ash.place', .47, .557,
         take(('sand_a', 'sand_b'), 0, 1, .823),
         take(('clinker_b', 'clinker_c'), .02, .564, .914),
         take('bed', .003, .62, 1.09, offset=(.151, .627), release=.193))
bank.cue('block.ash.fall', .576, .56,
         take(('sand_c', 'sand_e'), 0, .96, .712),
         take('slag', .019, .64, (.76, 1.12), offset=(.005, .341), release=.177),
         take('dust', .07, .28, .894, duration=.405, release=.164))
bank.cue('block.ash.break', .637, .595,
         take(CRUST, 0, .84, .744), take(('sand_a', 'sand_e', 'sand_d'), .009, .82, .834),
         take('slag', .042, .78, 1.19, offset=(.073, .844), release=.196),
         take('coal', .098, .423, .728, release=.24), room=.182, high=10900)
