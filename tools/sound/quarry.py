"""The Stone wand, the Fractured Guardian and the Shattered Nave.

Keep small surfaces close and dry. The wand moves gravel, sheets of shale,
and, finally, whole walls. In the nave the grain gets large enough to hear
the work of each joint, with a second, distant response across the vault.
"""
from foley import Bank, take

bank = Bank('quarry')
SOUNDS = bank.sounds


def set_of(name, count=3):
    """Different physical performances to rotate through, in recording order."""
    return tuple(f'{name}_{i}' for i in range(1, count + 1))


# A small family of tactile contacts. The wrist, heel and toe arrive separately.
pebble = set_of('pebble')
clack = set_of('clack')
flint = set_of('flint')
crush = set_of('crush', 4)
scuff = set_of('scuff', 4)
heel = set_of('heel', 4)
gravel = set_of('gravel', 4)
weight = set_of('set')
shards = set_of('sharp')
rib = set_of('rib', 4)
jaw = set_of('jaw')
rattle = set_of('rattle')
plate = set_of('gong', 4)
tread = set_of('tread', 4)
curb = set_of('curb')
bolt = set_of('bolt')
pin = set_of('pin')
tile = set_of('tile', 6)

# The little bone and rusted metal relics on the summit. The jaw recording is
# tiny teeth rattling against their sockets, played slowly to pick out each one.
bank.cue('block.bone.step', .24, .57,
         take(heel, rate=1.19, high=4100),
         take(rib, (.013, .045), .82, (.93, 1.17), low=225),
         take(jaw, .05, .23, .40, high=4200))
bank.cue('block.bone.hit', .159, .535,
         take(rib, rate=.8, low=190),
         take(jaw, .013, .59, .31, duration=.12, high=4600),
         take(curb, .006, .84, .81), room=.09)
bank.cue('block.bone.place', .34, .57,
         take(('rib_3', 'rib_4'), rate=.69, low=128),
         take(('rattle_1', 'rattle_3'), (.029, .049), .78, 1.03, low=170, release=.09),
         take(jaw, .061, .58, .27, high=3250), room=.11)
bank.cue('block.bone.fall', .51, .6,
         take(('gravel_1', 'gravel_3'), rate=.89, high=1240),
         take(rattle, .01, .84, .91, low=150),
         take(jaw, .047, .42, .37),
         take(rib, (.13, .21), .44, 1.04, low=170), room=.17)
bank.cue('block.bone.break', .64, .62,
         take(('chip_1', 'chip_4', 'chip_2'), rate=.85, high=5700),
         take(rattle, .019, 1.1, .73, low=173),
         take(jaw, (.035, .089), .53, .28),
         take(rib, (.24, .31), .32, .85, low=160),
         take(pebble, (.35, .47), .15, 1.52), room=.14)

# The gong has a wide, hollow body and a short bronze edge. A foot or hand
# mutes the rim immediately. Only a fall can really set it moving.
bank.cue('block.bronze.step', .323, .498,
         take(heel, rate=.99),
         take(plate, (.003, .016), .82, 1.24, duration=.273, high=2040, release=.134),
         take('brass', .009, .12, .64, duration=.145, release=.072))
bank.cue('block.bronze.hit', .24, .45,
         take(plate, rate=1.48, release=.119),
         take('brass', .003, .31, .476, duration=.208, release=.099),
         take(pin, .009, .28, .51, high=3150))
bank.cue('block.bronze.place', .61, .477,
         take(('gong_2', 'gong_3'), rate=.94, release=.18),
         take('stick', .048, .23, .859, release=.27),
         take(('bolt_3', 'bolt_2'), .122, .28, .59, release=.18),
         take('brass', .125, .15, .472, release=.19), room=.22)
bank.cue('block.bronze.fall', .72, .504,
         take(('stairs_1', 'stairs_3'), rate=.77),
         take(('gong_4', 'gong_3'), .011, 1.2, .88, release=.26),
         take('brass', .028, .28, .412, release=.24),
         take('stick', .093, .22, .57, release=.24), room=.31)
bank.cue('block.bronze.break', .938, .528,
         take(plate, rate=1.05, release=.33),
         take(bolt, .013, .43, .44, high=2640, release=.31),
         take('bronze', .013, .75, 1.18, attack=.055, release=.36),
         take(shards, .094, .38, .631),
         take('brass', .02, .244, .46, release=.19),
         take('stick', (.105, .165), .55, 1.31, release=.213),
         take(pin, (.267, .35), .37, .36),
         take(pebble, (.421, .46), .24, .87), room=.39)

# Iron floors are plates, with a loose pin on one side that clacks back.
bank.cue('block.iron.step', .32, .53,
         take(tread, rate=1.06, low=145, release=.127),
         take(heel, .006, .87, 1.026, high=1550),
         take(set_of('stairs', 4), .009, .36, .9, duration=.214, high=3240, release=.105),
         take(pin, (.04, .078), .23, .39, duration=.107, high=3200))
bank.cue('block.iron.hit', .182, .452,
         take(pin, rate=(.305, .428), high=3340, release=.089),
         take(weight, .001, 1.16, 1.17, high=1270),
         take('latch', .003, .82, .895, offset=.026, high=5350, duration=.145, release=.059))
bank.cue('block.iron.place', .42, .56,
         take(('stairs_1', 'stairs_4'), rate=.82, release=.148),
         take(weight, .009, 1.08, .87),
         take(('bolt_2', 'bolt_1'), (.056, .084), .39, .32, high=2560, release=.145), room=.23)
bank.cue('block.iron.fall', .51, .49,
         take(('stairs_2', 'stairs_3'), rate=.77, release=.18),
         take('stairs_heavy', .008, 1.13, .69, release=.171),
         take(pin, .023, .47, .49, release=.189),
         take('set_2', (.068, .11), .75, 1.18), room=.25)
bank.cue('block.iron.break', .84, .543,
         take(bolt, rate=.365, high=4310, release=.295),
         take('latch', .008, 1.3, .69, low=165, release=.315),
         take(('stairs_3', 'stairs_1', 'stairs_4'), .012, 1.17, .69, high=4830),
         take(pin, (.07, .17), .41, .52),
         take(weight, .183, .67, .73),
         take('pin_2', (.316, .357), .18, .42, release=.17),
         take('set_1', (.444, .486), .18, 1.37), room=.265)

# Polished runestone, from the church's socket to the crypt. Firm shoes on a
# glazed surface. When a glyph is disturbed there's a trace of the abbey bell.
bank.cue('block.rune.step', .27, .605,
         take(heel, rate=1.04),
         take(tile, .009, .56, .812, high=4900, duration=.158),
         take(curb, .037, .35, .67),
         room=.19)
bank.cue('block.rune.hit', .189, .5,
         take(tile, rate=.895, high=7700),
         take('bell', .004, .2, .84, high=880, release=.087), room=.128)
bank.cue('block.rune.place', .455, .568,
         take(('tile_5', 'tile_6'), rate=.685, high=5300),
         take(clack, .04, .74, .74),
         take('abbey', .008, .35, 1.25, high=1480, release=.21), room=.24)
bank.cue('block.rune.fall', .48, .6,
         take(('gravel_1', 'gravel_2'), rate=.85, high=980),
         take(('tile_2', 'tile_5'), .012, 1, .73, high=2950),
         take('gong_4', .013, .39, 1.21, release=.16), room=.25)
bank.cue('block.rune.break', .825, .625,
         take(tile, rate=.598, high=5480),
         take(('shale_2', 'shale_3', 'shale_4'), .037, .64, .75),
         take(shards, .041, .66, .88),
         take(flint, (.139, .235), .47, 1.23),
         take('abbey', .017, .29, .773, high=1590, release=.366),
         take('scree_1', .296, .24, 1.29), room=.45)

# Scrappy, dusty stone on conjured walls. Shorter, drier tails than the runes.
bank.cue('block.stone.step', .254, .57,
         take(crush, rate=.878, high=5470),
         take(heel, .004, .91, .98),
         take(gravel, .009, .82, .81),
         take(scuff, (.058, .075), .51, .99))
bank.cue('block.stone.hit', .178, .56,
         take(pebble, rate=.78),
         take(clack, .013, .92, 1.37),
         take(shards, .021, .49, 1.12),
         take(scuff, .027, .64, .74, high=5410), room=.1)
bank.cue('block.stone.place', .354, .57,
         take(('gravel_3', 'gravel_4'), rate=.77),
         take(('set_1', 'set_2'), .013, .8, .87),
         take(pebble, (.034, .058), .44, .84),
         take(scuff, (.091, .126), .32, 1.16), room=.115)
bank.cue('block.stone.fall', .411, .565,
         take(('gravel_1', 'gravel_2'), rate=.642),
         take(('set_1', 'set_2'), .011, .91, .875),
         take(('crush_2', 'crush_3'), .014, .67, .7),
         take('skid', .028, .47, 1.24, high=5400, release=.148), room=.174)
bank.cue('block.stone.break', .605, .62,
         take(clack, rate=.63),
         take(crush, .01, .9, .615),
         take(('scree_5', 'scree_2', 'scree_1'), .045, 1.11, 1.21, release=.15),
         take(pebble, (.119, .18), .65, 1.02),
         take(shards, (.299, .359), .32, .85), room=.2)


# Seven ways of moving the ground. Each starts with a different action.
rod = set_of('rod')
flick = set_of('flick')
scrape = set_of('drag', 4)
shovel = set_of('soil', 4)
scoop = set_of('scoop')
strike = set_of('belt')
scree = set_of('scree', 5)
fissure = set_of('fissure')
fracture = set_of('craze')
chips = set_of('chip', 4)
banked = set_of('banked')
stone_on_stone = set_of('grind')
shale = set_of('shale', 4)

# Gathered Mass pulls a fan of grit inwards. Two hard contacts lock
# each handful onto the hovering stones, then the heavy stone rolls away.
bank.cue('spell.stone.gathered_mass.gather', .487, .585,
         take(flint, .002, .35, .887),
         take(scoop, .003, .72, .88, duration=.278, reverse=True, low=230, high=4970),
         take(scree, .029, 1, 1.05, duration=.23, reverse=True, low=150),
         take(pebble, .185, .73, .84),
         take(weight, .248, 1.04, 1.34),
         take(curb, .279, .5, 1.17), room=.134)
bank.cue('spell.stone.gathered_mass.launch', .725, .626,
         take(('scree_2', 'scree_3'), rate=.773, duration=.212, release=.082),
         take(('whirl', 'snap'), .022, .78, .68, high=4230),
         take(('rod_1', 'rod_3'), .019, 1.07, .599),
         take(('bank_1', 'bank_3'), .091, .62, 1.15, release=.195),
         take(flick, .168, .26, .73), room=.225)
bank.cue('spell.stone.gathered_mass.impact', 1.27, .672,
         take(weight, rate=.72),
         take(('tile_2', 'tile_5', 'tile_6'), .002, .84, (.48, .59), high=5100, duration=.57, release=.26),
         take(gravel, .013, .76, .713),
         take('kick', .022, .845, (.94, 1.19), high=700),
         take(banked, .046, .6, .83),
         take('cliff', .089, .58, (.87, 1.27), offset=(.77, 2.38), release=.43),
         take(shards, (.251, .47), .265, .94), room=.432, low=45)

# A flat lake stone spins off a wrist, strikes an ice sheet and skims on.
# The server raises pitch on every bank. Keep the disc light at full power.
bank.cue('spell.stone.skipping_stone.throw', .497, .556,
         take(curb, rate=1.075),
         take(rod, .005, .913, 1.096),
         take(flick, .004, .449, .748, high=8300),
         take(pebble, .083, .68, 1.517),
         take(flint, (.149, .181), .41, 1.39),
         take(pebble, (.225, .246), .268, 1.128), room=.197)
bank.cue('spell.stone.skipping_stone.hit', .444, .548,
         take('skip', rate=.97, high=6490, release=.109),
         take(flint, .003, .99, 1.12),
         take(curb, .012, .8, 1.09),
         take(('bank_1', 'bank_2', 'bank_3'), .038, .58, 1.61),
         take(flick, .014, .34, .76), room=.153)

# Earthdive cuts a hole beneath the player, then the soil closes over their
# ears. Surfacing starts muffled. Half a beat later the earth rains down.
bank.cue('spell.stone.earthdive.sink', 1.066, .614,
         take('soil_1', rate=.72, high=5900),
         take('shale_2', .017, .9, .69, high=4190),
         take('gravel_4', .068, .81, .81),
         take('skid', .103, .9, .875, duration=.359, high=2240, release=.18),
         take('pestle_1', .117, .54, .59, duration=.538, high=325, release=.23),
         take('set_2', .244, .59, .731, high=562),
         take('skin', .254, .74, 1.34, high=275, release=.25),
         take('scree_2', .278, .6, .84, high=493, release=.42),
         take('crush_2', .471, .264, .47, high=318), room=.174, low=51)
bank.cue('spell.stone.earthdive.surface', 1.307, .655,
         take('grind_2', rate=1.23, offset=.64, duration=.255, low=89, high=674, reverse=True),
         take('palm_1', .016, .69, 1.29, high=485),
         take('soil_3', .061, .824, .57),
         take('scoop_2', .064, .68, .753, high=5700),
         take('shale_4', .107, .96, .886),
         take('cliff', .243, .56, 1.81, offset=1.35, high=5100, release=.362),
         take('scuff_1', .378, .422, .844),
         take('banked_3', .46, .43, 1.26),
         take('curb_3', .709, .21, 1.14),
         take('scuff_2', .872, .18, .899), room=.237)

# A hairline crack races along a frozen lake. Eruptions at alternating one
# and two tick intervals divide the outward-moving break into little shards.
bank.cue('spell.stone.faultline.cast', 1.409, .632,
         take(('belt_3', 'belt_2'), rate=.45, high=4780),
         take(('fissure_1', 'fissure_2'), .004, 1.06, .52),
         take('kick', .009, .82, .974),
         take(('craze_2', 'craze_3'), .087, 1.06, .701, low=142, high=4880, release=.621),
         take('roll', .183, .57, .85, offset=1.61, duration=.896, high=702, release=.387),
         take('cliff', .417, .274, 1.9, offset=(1.15, 2.9), release=.452), room=.438, low=49)
bank.cue('spell.stone.faultline.erupt', .348, .409,
         take(chips, rate=.923, high=5620),
         take(shards, (.012, .033), .641, .82),
         take(crush, (.031, .063), .74, 1.282),
         take(flint, (.083, .116), .266, 1.171), room=.104)

# Juggernaut acquires a second stride. A muffled hoof strikes ahead of a
# stone boot. The run and bison use the same rhythm at full tilt.
bank.cue('spell.stone.juggernaut.cast', 1.073, .64,
         take('belt_1', rate=.64),
         take('truss', .005, .54, .72, duration=.356, high=5580),
         take('tile_4', .008, .62, .51, high=2810),
         take('bellow', .013, .92, .92, duration=.722, high=1940, release=.287),
         take('gallop', .051, 1.02, 1.15, release=.257),
         take('set_3', .11, .78, .97),
         take('pin_2', .191, .41, .36, duration=.256, release=.113),
         take('crush_2', .291, .61, .86), room=.213)
bank.cue('spell.stone.juggernaut.step', .377, .489,
         take(set_of('hoof'), rate=.85),
         take(gravel, .006, .8, .87),
         take(heel, .01, .75, .68, high=1770),
         take(shards, .069, .36, .72),
         take(scuff, (.135, .18), .37, .885))
bank.cue('spell.stone.juggernaut.full_speed', .802, .638,
         take('rod_2', rate=.722, low=140),
         take('grunt', .001, .708, 1.19, release=.26),
         take('gallop', .129, .82, 1.476, offset=.289, low=96, high=2370, release=.164),
         take('banked_3', .021, .48, .93),
         take('bolt_2', .082, .30, .261, duration=.21, high=1430, release=.103),
         take('belt_2', .123, .73, .546, high=4560),
         take('shale_3', .168, .38, 1.02), room=.308)
bank.cue('spell.stone.juggernaut.impact', 1.608, .69,
         take(('palm_1', 'palm_4'), rate=1.073, low=61, high=427),
         take(('tread_3', 'tread_4'), .002, .72, .569, high=1250),
         take(('fissure_2', 'fissure_3'), .011, .81, .626),
         take(('chip_4', 'chip_2'), .028, .86, .427),
         take(('clack_1', 'clack_2'), .067, .8, .627),
         take('scatter', .093, .59, .691, offset=(.11, .86), high=2950, release=.66),
         take(('slide_3', 'slide_1'), .141, .67, 1.07, high=1780, release=.421),
         take(heel, .32, .407, .51),
         take(scuff, .418, .304, .77), room=.479, low=46)

# A portcullis of stone shoots up. It seats at six ticks. The seam then
# ticks and sheds loose chips every eight ticks until the wall gives way.
bank.cue('spell.stone.stone_wall.cast', .778, .629,
         take(('palm_3', 'set_3'), gain=.85, rate=.89, high=680, duration=.41, release=.19),
         take(('slide_1', 'slide_3'), .003, 1.04, 1.69, duration=.29, high=3590,
              reverse=True, release=.04),
         take(('scree_4', 'scree_2'), .016, 1.13, 1.116, duration=.305, release=.068),
         take('clack_2', .037, .64, .61),
         take('clack_1', .094, .71, .81),
         take('clack_3', .15, .78, 1.174),
         take(weight, .221, .84, 1.37),
         take('skid', .242, .27, 1.38, release=.308), room=.288)
bank.cue('spell.stone.stone_wall.settle', .728, .592,
         take(('tile_6', 'tile_5'), rate=.389, high=1960, duration=.393, release=.181),
         take(weight, .008, 1.01, .77),
         take(('palm_1', 'palm_2'), .016, .75, 1.27, high=390, release=.305),
         take(pebble, .047, .48, .894),
         take(('bank_2', 'bank_1'), .095, .387, 1.15), room=.285, low=47)
bank.cue('spell.stone.stone_wall.stress', .387, .473,
         take(('truss', 'leather', 'squeeze'), rate=.417, duration=.221, low=157, high=3680,
              offset=(.035, .122), release=.064),
         take(curb, (.014, .067), .63, .627),
         take(flint, (.087, .137), .57, .75), room=.125)
bank.cue('spell.stone.stone_wall.shatter', 1.418, .658,
         take(('tile_1', 'tile_3'), rate=.497, high=6180, duration=.831, release=.305),
         take(('soil_3', 'soil_2'), .012, .76, .557),
         take(('scree_1', 'scree_4'), .033, .92, .692),
         take('palm_4', .042, .59, .953, high=329, release=.514),
         take(rod, (.03, .046), .754, .909),
         take(flint, .107, .54, .828),
         take(flick, .114, .352, .913),
         take(shale, .219, .47, 1.17),
         take('echo', .304, .382, .802, offset=1.14, release=.412), room=.471)
bank.cue('spell.stone.stone_wall.break_by_guardian', 2.03, .536,
         take(('shale_4', 'shale_2'), rate=.534, high=4560),
         take(('fissure_1', 'fissure_3'), .039, .83, .691),
         take('roll', .028, 1.27, .683, offset=1.207, high=3150, release=.647),
         take('scatter', .181, .82, .917, offset=(.12, .43), release=.732),
         take(shovel, .31, .511, .616),
         take(banked, .57, .491, .732),
         take(curb, .855, .27, .69), room=.793)

# Titan Dome. Pieces assemble in ribs every four ticks as the pitch rises.
# A mallet on the keystone shuts off the outside world. The collapse starts
# with a crack, then the weight of the ceiling follows about two thirds of a second later.
bank.cue('spell.stone.titan_dome.cast', 1.645, .586,
         take('bass', rate=.962, high=770, release=.446),
         take('gong_4', .003, .79, .817, low=80),
         take('tile_2', .009, .831, .672),
         take('leather', .032, .48, .753, low=321, high=3120),
         take('slide_2', .115, .62, .876, low=142, high=1840, release=.453),
         take('pin_2', .16, .414, .376, duration=.32, release=.15),
         take('pin_1', .287, .28, .441, duration=.276, release=.136),
         take('hum', .179, .397, .623, low=108, high=617, attack=.355, release=.483),
         room=.613, low=43)
bank.cue('spell.stone.titan_dome.form', .397, .469,
         take(stone_on_stone, gain=.72, rate=1.173, offset=.858, duration=.197, reverse=True),
         take(crush, .025, .81, .849),
         take(clack, .071, .78, .866),
         take(weight, .12, .802, 1.043),
         take(shards, (.139, .162), .314, .837), room=.138)
bank.cue('spell.stone.titan_dome.formed', 2.131, .657,
         take('gong_3', rate=.713, low=68, high=1460, release=.632),
         take('set_3', .01, .87, .869),
         take('bell', .014, .422, .534, high=1080, duration=1.727, release=.778),
         take('curb_3', .057, .517, .72),
         take('bolt_1', .064, .201, .354, duration=.26, high=1810, release=.115),
         take('shale_2', .103, .562, .782),
         take('scree_3', .042, .571, .708, high=1670, duration=.96, release=.411),
         take('grind_2', .222, .27, .699, offset=.66, high=2430, release=.512),
         room=.814, low=51)
bank.cue('spell.stone.titan_dome.repair', .66, .526,
         take(('banked_2', 'banked_3'), rate=1.295, reverse=True, duration=.319),
         take(('chip_2', 'chip_4'), .087, .55, .722, reverse=True, duration=.185),
         take(('set_2', 'set_3'), .244, .94, 1.42),
         take(('pin_3', 'pin_1'), .259, .193, .28, duration=.19, high=1640, release=.091),
         take(('gong_3', 'gong_4'), .251, .601, 1.09, high=1230, release=.188),
         take(scuff, .282, .423, .817), room=.237)
bank.cue('spell.stone.titan_dome.collapse_crack', .965, .562,
         take('belt_1', rate=.51), take('fissure_3', .013, 1.12, .58, high=5540),
         take('shale_1', .069, .87, 1.452, release=.21),
         take('tile_3', .142, .86, .693),
         take('chip_2', .36, .59, .745),
         take('clack_3', .479, .46, .523), room=.338)
bank.cue('spell.stone.titan_dome.collapse_boom', 2.946, .682,
         take('skin', rate=1.15, high=390),
         take('palm_3', .014, .854, .691, high=780),
         take('tile_5', .024, .848, .486),
         take('vault', .003, .89, 1.173, high=1530, release=.84),
         take('scree_2', .039, .82, .78), take('chip_3', .143, .545, .741),
         take('slide_2', .194, .54, .63, low=108, high=1940, release=.539),
         take('roll', .372, .79, 1.08, high=3130, release=.941),
         take('cliff', .63, .526, 1.919, offset=1.57, release=.954),
         take('banked_3', 1.19, .27, .538), take('pebble_2', 1.59, .147, .892),
         room=1.04, low=42)


# The Stone Zombie still has a dry human voice. Where
# their throat should be, the slabs work against each other. The closing
# jaw rattles with loose teeth. In the nave the stone drowns out the voice.
creak = ('truss', 'squeeze', 'leather')
slab = set_of('slide')
drop = set_of('palm', 4)
dragging = set_of('shuffle', 4)

bank.cue('entity.stone_zombie.step', .494, .562,
         take(scrape, rate=.923, release=.134),
         take(heel, .009, .81, .76, high=2340),
         take(scuff, .017, .74, .671),
         take(curb, .043, .63, .504),
         take(rib, (.09, .163), .4, .616),
         take(crush, (.144, .215), .346, .84), room=.156)
bank.cue('entity.stone_zombie.ambient', 2.093, .497,
         take(('wail', 'ache', 'sigh', 'groan_1'), rate=(.777, .859), low=87, high=2350, release=.262),
         take(rib, .013, .561, .637),
         take(jaw, .033, .38, .341, high=2710),
         take(stone_on_stone, .075, .443, .631, offset=.236, low=165, high=2840, release=.725),
         take(('moan', 'bellow', 'grunt', 'moan'), .101, .472, .85, high=497, release=.51),
         take(shale, (.594, .73), .312, .545, high=3500, release=.215),
         take(rattle, (1.107, 1.372), .195, .828), room=.325, low=79)
bank.cue('entity.stone_zombie.hurt', .766, .514,
         take(('yelp_1', 'cry', 'yelp_2'), rate=.695, low=106, high=3490, release=.121),
         take(clack, .001, .78, .513),
         take(chips, .014, .578, .664),
         take(creak, .032, .457, .559, offset=.083, release=.247),
         take(rib, (.093, .167), .4, .517), take(jaw, .273, .29, .477), room=.233)
bank.cue('entity.stone_zombie.death', 2.54, .592,
         take('sigh', rate=.661, offset=.019, high=4610, release=.542),
         take('wail', .74, .405, .897, offset=.474, low=197, high=2530, attack=.323, release=.387),
         take('grind_1', .023, .494, .786, attack=.109, release=.53),
         take('sharp_2', .07, .53, .752),
         take('jaw_1', .615, .489, .443, high=2580),
         take('crush_4', .851, .384, .695),
         take('gravel_3', .874, .746, .611),
         take('set_3', 1.117, .82, .767),
         take('scree_3', 1.161, .79, 1.324),
         take('rattle_1', 1.273, .59, .554),
         take('bank_2', 1.542, .48, .87),
         take('rib_4', 1.993, .244, .697), room=.405)
# The fist lands on the same tick as the target block's own break sound.
bank.cue('entity.stone_zombie.punch', .623, .548,
         take(heel, rate=.56),
         take(jaw, .008, .364, .611),
         take(weight, .011, .879, .846),
         take(('belt_2', 'belt_1', 'belt_3'), .018, .64, .52, high=4390),
         take(('tread_1', 'tread_3', 'tread_4'), .052, .525, .72, high=1050),
         take(creak, .067, .266, .624, low=238, high=2240, release=.221), room=.197)

# Heavy feet displace the floor. The second contact belongs to the loose
# armour, so the step remains readable under other sounds in the room.
bank.cue('entity.guardian.step', .837, .51,
         take(gravel, rate=.47),
         take(weight, .008, .93, .75),
         take(drop, .012, .8, (1.01, 1.32), high=440, release=.32),
         take(scrape, .014, .76, .495, high=3560, release=.246),
         take(curb, .044, .716, .647),
         take(scree, (.079, .142), .534, .897, release=.195),
         take(('set_3', 'set_2', 'set_1', 'set_3'), (.101, .163), .532, .616),
         take(shale, .195, .373, .717, high=3790, release=.163), room=.379, low=49)
bank.cue('entity.guardian.hurt', .662, .518,
         take(tile, rate=.432, high=3190, duration=.309, release=.129),
         take(clack, .006, .952, .527),
         take(('chip_1', 'chip_2', 'chip_3'), .018, .79, .62),
         take(slab, .042, .484, .589, offset=(.195, .393), high=967, release=.27),
         take(('flint_2', 'flint_3', 'flint_1'), (.097, .127), .535, .74),
         take(shale, .183, .34, .837, release=.183), room=.325)
bank.cue('entity.guardian.shell.crack', .879, .536,
         take(fissure, rate=.483, high=4020, release=.273),
         take(shards, .018, .53, .863),
         take(creak, .026, .676, .469, offset=.278, low=170, high=4900, release=.223),
         take(('shale_1', 'shale_3', 'shale_4'), .044, .786, .659, release=.278),
         take(flint, (.151, .235), .49, .637),
         take('echo', .036, .258, .54, offset=.247, low=196, high=3300), room=.419)
bank.cue('entity.guardian.rehearsal.impact', 1.037, .592,
         take('set_3', rate=.644),
         take('tread_3', .012, .768, .46, high=1430),
         take('palm_2', .022, .687, .937, high=430, release=.485),
         take('gravel_1', .023, .72, .739),
         take('scree_4', .06, .73, 1.18),
         take('clack_2', .169, .38, .76), room=.434)

# The upper shell cracks first. Give the final bouncing core a quiet
# metallic overtone from the church bell once the rubble has settled.
bank.cue('entity.guardian.death', 4.957, .66,
         take('fissure_1', rate=.473, high=3920),
         take('truss', .022, .623, .456),
         take('lid', .034, .632, .564, low=165, high=2630, release=.62),
         take('moan', .01, .751, .653, high=1140, release=.745),
         take('growl', .012, .653, .543, offset=1.026, duration=1.546, low=107, high=2230, release=.419),
         take('hum', .087, .569, .642, high=776, attack=.31, release=1.278),
         take('slide_3', .516, .532, .715, high=2490),
         take('skin', .915, .68, 1.13),
         take('scree_3', .934, .672, .727, high=5230),
         take('tile_4', 1.758, .796, .421, high=3780),
         take('kick', 1.768, 1.032, .951),
         take('stairs_heavy', 1.829, .678, .535, high=1127),
         take('roll', 1.829, .924, .693, offset=1.321, high=3150),
         take('cliff', 1.883, .738, 1.412, offset=1.503, release=1.14),
         take('banked_3', 2.409, .396, .548),
         take('flint_3', 3.232, .25, .63),
         take('tile_5', 3.357, .29, .884, high=4210, release=.432),
         take('abbey', 3.366, .241, .69, high=992, release=.753), room=1.48, low=43)


# All three sounds fire at the threshold. Leave space up high for the
# Offering chime, then get out of the way of its answer at tick thirty.
# With the charge's .90 playback rate the hum and voices give A2 and E3.
bank.cue('world.guardian_arena.ritual_activate', 2.831, .473,
         take('grind_3', rate=.877, offset=.175, high=1490, release=.49),
         take('set_3', .042, .84, .863),
         take('tile_6', .067, .754, .445, high=2750, duration=.398, release=.197),
         take('slide_3', .112, .91, .893, high=1870, attack=.171, release=.437),
         take('scree_2', .2, .37, 1.018, high=2790),
         take('clack_2', .441, .428, .714),
         take('set_1', .875, .853, .834),
         take('gong_4', .884, .847, .875, high=940, release=.514),
         take('gravel_3', .986, .47, .547),
         take('bank_1', 1.192, .279, .69),
         take('flint_3', 1.727, .152, .83), room=1.047, low=50)
bank.cue('world.guardian_arena.ritual_charge', 2.903, .387,
         take('bass', .014, .84, 1.132, high=446, release=.735),
         take('skin', .013, .44, 1.147, high=234),
         take('hum', .009, .713, .7, high=660, attack=.241, release=1.269),
         take('voices', .283, .623, 1.043, offset=1.393, high=1370, attack=.598, release=1.062,
              envelope=((0, 0), (.52, 1), (.91, .72), (1.27, .47), (2.31, .32))),
         take('scree_4', .141, .33, .747, reverse=True, low=159, high=2510),
         take('pebble_1', .801, .205, .671), room=1.262, low=43)


# In the nave. First the Guardian raises both arms. The stone rubs, one
# pin seats, then the other. Even the fastest follow-up has a little air.
bank.cue('entity.guardian.attack.windup', 1.047, .587,
         take(('set_1', 'set_3'), rate=.717),
         take(('palm_2', 'palm_3'), .012, .736, 1.172, high=728, release=.413),
         take(('slide_2', 'slide_1'), .003, 1.128, .752, offset=.113, duration=.701,
              high=2940, release=.196),
         take(('truss', 'leather'), .006, .732, .826, low=133, high=4850, release=.354),
         take('lid', .089, .58, (.937, 1.15), offset=.455, low=112, high=2140),
         take(('clack_3', 'clack_1'), .327, .957, .577),
         take(curb, (.427, .459), .555, .489),
         take(('set_2', 'set_1'), .563, 1.064, .846),
         take(('scree_1', 'scree_5'), .599, .493, 1.09, release=.148), room=.461, low=49)
bank.cue('entity.guardian.throw.launch', 1.063, .61,
         take(('snap', 'toss'), rate=.519, high=3680, release=.263),
         take(('rod_2', 'rod_3'), .006, .945, .415, low=128),
         take(('clack_2', 'clack_1'), .024, .93, .609),
         take(('scree_2', 'scree_3'), .047, .66, 1.117, duration=.532, release=.18),
         take(('flick_2', 'flick_1'), .103, .41, .511, high=3800),
         take(('whirl', 'flap'), .145, .519, 1.277, high=2970),
         take(banked, (.218, .262), .376, .868), room=.443)

# One boulder or three much quieter fragments. Leave room for
# the preceding flyby, and for the hits of the other rocks in the fan.
bank.cue('entity.guardian.rock.impact', 1.073, .557,
         take(('tile_2', 'tile_4', 'tile_5'), rate=.474, high=4970, duration=.477, release=.216),
         take(('gravel_3', 'gravel_1', 'gravel_4'), .009, .93, .633),
         take(shards, .024, .836, .619),
         take(('palm_3', 'palm_4', 'palm_1'), .014, .781, .967, high=598, duration=.635, release=.29),
         take(shovel, .039, .69, .811, high=5150),
         take(scree, .091, .735, 1.045, release=.341),
         take(pebble, (.107, .212), .452, .893),
         take(clack, (.221, .293), .337, .967),
         take(banked, (.262, .412), .298, 1.129), room=.439, low=47)
bank.cue('entity.guardian.ground_impact', 1.749, .629,
         take(('palm_4', 'palm_3', 'palm_2'), rate=.955, high=659, release=.489),
         take(weight, .006, .978, .743),
         take(strike, .008, .831, .489, high=3920),
         take(scree, .023, .822, .571, high=4800, release=.575),
         take(('stairs_4', 'stairs_3', 'stairs_2'), .016, .653, .427, high=1140),
         take('roll', .048, .909, (.864, 1.13), offset=1.929, high=1950),
         take('cliff', .154, .634, .924, offset=(1.47, 2.81), release=.717),
         take(chips, (.214, .273), .527, .592),
         take(('bank_2', 'bank_3', 'bank_1'), (.378, .542), .422, .663),
         take('echo', .312, .298, .887, offset=.611, low=241, high=2520, release=.587),
         room=.786, low=44)

# Jump. Knees fold into their sockets, a foot pushes the whole floor
# sideways. The landing wave starts six ticks after the impact above.
bank.cue('entity.guardian.leap.windup', .789, .554,
         take('gong_3', rate=.717, high=684, release=.377),
         take('gravel_4', .003, .888, .636),
         take('squeeze', .026, .82, .713, offset=.096, high=4360, release=.217),
         take('grind_2', .047, .872, .697, offset=.732, high=2240, release=.237),
         take('skid', .088, .674, 1.174, high=2880),
         take('scree_1', .117, .67, .91, reverse=True),
         take('curb_2', .309, .562, .727),
         take('set_3', .391, .895, .628, release=.123), room=.372)
bank.cue('entity.guardian.leap.launch', 1.486, .641,
         take('kick', rate=1.17, high=849),
         take('tile_1', .007, .912, .37, high=2280, duration=.562, release=.179),
         take('fissure_2', .031, .855, .665),
         take('flap', .012, .75, .713, high=3170),
         take('whirl', .055, .651, .515, high=2660),
         take('rod_1', .058, .91, .419),
         take('flick_1', .163, .441, .61, high=4550),
         take('slide_3', .158, .526, 1.167, low=137, high=1470),
         take('banked_2', .499, .31, .838),
         take('flint_3', .69, .194, .839), room=.688, low=44)
bank.cue('entity.guardian.leap.land_boom', 3.26, .536,
         take('bass', .036, 1.13, 1.027, high=827),
         take('slide_2', .128, .68, .5, offset=.296, high=1500, release=.673),
         take('vault', .14, .971, 1.139, offset=.216, high=1630, release=.963),
         take('craze_1', .283, .543, .501, high=2360),
         take('cliff', .469, .48, 1.327, offset=2.225, high=3420, release=.783),
         take('pebble_1', .859, .235, .711),
         take('gravel_3', 1.12, .304, .531),
         take('banked_2', 1.459, .228, .67),
         take('clack_1', 1.689, .135, .79), room=1.264, low=41)

# Airburst. The three sockets are audible in order before lock at tick
# fourteen. Three narrow throws cut across each other on each release.
bank.cue('entity.guardian.fan.charge', .665, .547,
         take('bank_3', rate=.999, reverse=True, high=4740),
         take('curb_1', .022, .789, .821),
         take('clack_2', .027, .831, .83),
         take('curb_3', .099, .885, 1.071),
         take('clack_3', .126, .858, .997),
         take('curb_2', .211, .981, 1.11),
         take('clack_1', .232, .921, 1.229),
         take('shale_4', .257, .471, .973, duration=.219, high=4160),
         take('pin_3', .279, .236, .378, duration=.186, high=2590, release=.08),
         take('chip_2', .293, .674, .853), room=.262)
bank.cue('entity.guardian.fan.launch', .589, .514,
         take(('belt_1', 'belt_3'), rate=.591, high=4660),
         take(('flint_3', 'flint_1'), .008, .684, .697),
         take(('rod_3', 'rod_1'), .013, .753, 1.13),
         take(('flick_1', 'flick_2'), .024, .548, .884),
         take(('flint_1', 'flint_2'), .058, .669, .896),
         take(('rod_2', 'rod_3'), .05, .631, .766),
         take('flick_3', .064, .372, .648),
         take(pebble, .128, .588, 1.181),
         take(('bank_3', 'bank_1'), .143, .326, 1.427), room=.254)

# The volley climbs from the earth behind the player. One dry catch
# from each stone and one broad, grinding release for the whole group.
bank.cue('entity.guardian.volley.charge', .934, .568,
         take('soil_4', rate=.662),
         take('scree_3', .029, .883, 1.18, offset=.109, reverse=True, release=.252),
         take('cliff', .024, .66, 1.278, offset=2.163, reverse=True, high=2670, release=.308),
         take('lid', .066, .692, 1.56, low=101, high=2350),
         take('set_2', .097, .93, .602),
         take('set_1', .285, .913, .833),
         take('set_3', .519, .967, .951),
         take('scree_1', .526, .414, 1.173, high=2990),
         take('pebble_2', .59, .397, .809), room=.297)
bank.cue('entity.guardian.volley.launch', .813, .559,
         take(('gravel_4', 'gravel_2', 'gravel_1'), rate=.652),
         take(('snap', 'toss', 'whirl'), .008, .793, .849, high=3840),
         take(slab, .02, .916, 1.139, offset=.153, duration=.374, release=.113),
         take(rod, .041, .859, .733),
         take(('scree_4', 'scree_5', 'scree_3'), .112, .656, .892, release=.328),
         take(flint, .159, .374, .729),
         take('scatter', .163, .366, 1.068, offset=.64, release=.238), room=.336)


# Destruction of the shell. Tension comes from slowing the folds in a
# leather belt and separating the splits in a sheet of ice. The loop is
# pitched up with every strain. A pair of sounds splits the attack from
# the weight, freeing the top end for the roar eight ticks later.
bank.cue('entity.guardian.shell_break.windup', 1.308, .532,
         take('fissure_2', rate=.521, high=3790, release=.418),
         take('gong_3', .002, .756, .889, high=1530, release=.573),
         take('scree_2', .042, .645, .842, high=3240, release=.326),
         take('squeeze', .083, .681, .478, high=2430, release=.356),
         take('lid', .119, .73, .693, low=109, high=1930, release=.511),
         take('palm_4', .259, .492, .897, high=318, release=.446),
         take('grind_1', .412, .357, .685, offset=.422, release=.277), room=.63)
bank.cue('entity.guardian.shell_break.loop', .527, .382,
         take(slab, rate=.57, offset=(.197, .309), high=2190, release=.17),
         take(creak, .013, 1.027, .564, offset=.161, high=4980, release=.144),
         take(fracture, .023, .726, .514, offset=(.073, .21), release=.219),
         take(shards, (.093, .158), .684, .779),
         take(flint, (.144, .225), .494, 1.14),
         take(pin, (.163, .214), .21, .377, high=2940, duration=.168, release=.083), room=.237)
bank.cue('entity.guardian.shell_break.burst_crack', 1.249, .53,
         take('belt_3', rate=.518),
         take('chip_1', .006, .863, .567),
         take('fissure_1', .009, 1.05, .706, high=7410),
         take('tile_3', .011, .857, .597, high=5390),
         take('crush_3', .019, .791, .793),
         take('sharp_2', .048, .72, .741),
         take('craze_3', .053, .694, 1.194, offset=.491, release=.293),
         take('shale_1', .078, .577, 1.225),
         take('flint_2', .209, .51, 1.356),
         take('chip_3', .333, .492, .881),
         take('echo', .345, .276, .713, offset=.261, high=4700, release=.314), room=.572)
bank.cue('entity.guardian.shell_break.burst_boom', 2.813, .557,
         take('kick', .009, .975, 1.049, high=627),
         take('palm_3', .018, .844, .958, high=617),
         take('set_1', .032, .826, .64),
         take('roll', .044, 1.077, .576, offset=1.967, high=2300),
         take('gong_4', .156, .593, .799, high=467),
         take('cliff', .217, .785, 1.146, offset=2.664, release=.92),
         take('scree_3', .391, .544, .846, high=2440),
         take('gravel_2', .792, .392, .616),
         take('bank_3', 1.213, .354, .652), room=1.038, low=42)
bank.cue('entity.guardian.voice.roar', 3.047, .614,
         take('growl', rate=.72, duration=2.399, high=3640, release=.46),
         take('moan', .038, .867, .774, high=1540, release=.596),
         take('hum', .061, .392, .595, high=450, attack=.195, release=1.204),
         take('lid', .048, .394, .603, low=122, high=1160, release=.372),
         take('slide_1', .236, .46, .594, low=141, high=2480),
         take('bellow', .693, .625, .793, high=1220, attack=.473, release=.51),
         take('truss', .864, .262, .58, low=131, high=2510),
         take('grind_3', 1.432, .342, .669, offset=.731, release=.51),
         take('scree_5', 1.925, .24, .583, high=2420), room=1.579, low=48)


# The uncovered core draws everything in, like a pair of heart sounds
# played backwards. Every half second the grit reaches the heart, then
# the wall of sound reverses direction with one burst through lake ice.
bank.cue('entity.guardian.pulse.charge', 1.283, .561,
         take('gong_2', rate=.873, low=62, high=1120, release=.522),
         take('gravel_1', .017, .773, .69),
         take('palm_3', .022, .769, .843, high=694, release=.537),
         take('lid', .122, .675, .693, reverse=True, low=186, high=2380, release=.451),
         take('scree_2', .119, .687, 1.169, reverse=True, high=3340, release=.277),
         take('voices', .003, .472, .622, offset=2.206, low=108, high=1530,
              attack=.248, release=.596), room=.616, low=47)
bank.cue('entity.guardian.pulse.loop', .648, .438,
         take('skin', rate=1.347, high=243, duration=.339, release=.16),
         take(weight, .009, .727, .725, high=1830),
         take(('gong_1', 'gong_3', 'gong_2'), .016, .612, .979, high=960, duration=.274, release=.116),
         take(shale, .016, .53, .762, high=3860, duration=.173),
         take('kick', .126, .806, 1.268, high=503, release=.218),
         take(scree, .132, .657, 1.094, duration=.321, reverse=True, high=3590),
         take(banked, .168, .443, .792, reverse=True, duration=.287),
         take(rod, .198, .348, .833, reverse=True, duration=.245), room=.281, low=42)
bank.cue('entity.guardian.pulse.blast_boom', 2.497, .558,
         take('bass', .013, 1.158, 1.119, high=816),
         take('skin', .019, .827, 1.057, high=240),
         take('stairs_heavy', .034, .643, .616, high=1420),
         take('gravel_4', .072, .643, .519),
         take('vault', .207, .73, 1.274, offset=.996, high=1130, release=.616),
         take('slide_3', .254, .494, .693, high=1260),
         take('echo', .466, .311, .503, offset=.244, high=1960, release=.531), room=1.267, low=43)
bank.cue('entity.guardian.pulse.blast_sonic', 1.871, .536,
         take('burst', rate=.905, low=116),
         take('belt_2', .001, .778, .623, high=5960),
         take('snap', .009, .52, .812, high=3570),
         take('bronze', .038, .414, .824, low=181, high=1470),
         take('shale_4', .043, .582, .628, high=4270),
         take('flint_1', .083, .487, .933),
         take('voices', .082, .388, .904, offset=3.115, low=158, high=1640,
              attack=.083, release=.742),
         take('cliff', .258, .464, 1.152, offset=1.014, low=263, high=3140, release=.693),
         take('scree_4', .474, .367, .895),
         take('bank_3', .793, .274, .768), room=.915, low=91)

# The ray has a human overtone as it tracks. The iris closes on the
# target at tick 24, with a split second of stillness before firing.
# The falling pitch is a natural travelling crack across the lake.
bank.cue('entity.guardian.beam.charge', 1.502, .59,
         take('tile_5', rate=.657, high=3360, duration=.322, release=.157),
         take('clack_1', .008, .81, .986),
         take('hum', .019, .694, .745, high=643, attack=.145, release=.561),
         take('voices', .119, .601, 1.123, offset=1.638, low=162, high=1570, attack=.571, release=.521),
         take('shale_1', .012, .645, 1.117, high=4510, reverse=True, release=.257),
         take('bolt_2', .845, .194, .254, high=1730, reverse=True, duration=.295, release=.063),
         take('grind_1', .654, .517, 1.041, offset=.429, high=3120, duration=.468, reverse=True),
         take('curb_3', 1.11, .6, 1.126),
         take('set_1', 1.158, .993, .862),
         take('chip_2', 1.184, .825, .978), room=.34)
bank.cue('entity.guardian.beam.launch', 1.826, .654,
         take('arc', rate=1.131, low=118, high=7480, release=.167),
         take('gong_1', .004, .798, .872, high=1080),
         take('strain', .012, .652, .561, high=4430),
         take('echo', .008, .62, .674, offset=.263, high=4370, release=.58),
         take('flick_2', .024, .43, .741),
         take('voices', .081, .371, .783, offset=1.37, low=223, high=1790,
              duration=1.131, attack=.165, release=.509),
         take('sharp_1', .164, .49, .719),
         take('flint_2', .247, .367, 1.119),
         take('scatter', .228, .414, 1.314, offset=.374, low=164, high=3280, release=.621),
         take('clack_2', .623, .31, .828),
         take('bank_2', .662, .279, .745), room=.914, low=57)


# The Shattered Nave. Follow guardian_intro.json at twenty ticks per
# second. The step, groan and cry are mono. The camera replays the
# very same takes at +4 and +11 ticks, and bends the last groan in flight.
bank.cue('cinematic.guardian_intro.zombie_step', .449, .641,
         take(set_of('sole', 4), rate=.956),
         take(dragging, .041, .395, .913, low=291, high=4790, release=.109),
         take(scrape, .059, .43, 1.137, low=226, high=4870, release=.132),
         take(curb, .047, .294, .834, high=3980),
         take(pebble, (.176, .237), .148, 1.078, high=4520), room=.419)
bank.cue('cinematic.guardian_intro.zombie_groan', 1.404, .547,
         take(('groan_2', 'groan_3', 'groan_1'), rate=.798, low=81, high=3740, release=.182),
         take(jaw, .066, .154, .357, low=245, high=2230),
         take(('leather', 'squeeze', 'truss'), .17, .143, .814, low=186, high=2680),
         room=.806)
bank.cue('cinematic.guardian_intro.zombie_hurt', .767, .566,
         take(('yelp_1', 'yelp_2'), rate=.794, high=4460, release=.119),
         take(rib, .013, .369, .858),
         take(jaw, .047, .194, .485, high=2940),
         take(('squeeze', 'truss'), .091, .267, 1.191, low=187, high=3610), room=.567)

# Distance comes from answering surfaces, with long gaps between the
# glints of stone. A bell dies away on the far side of the building.
# The little movements after the smash stay under the camera cuts.
bank.cue('cinematic.guardian_intro.nave_air', 20.94, .435,
         take('abbey', gain=.527, rate=.643, offset=.537, high=981,
              pan=.561, attack=.17, release=1.386),
         take('hum', .009, .514, .628, high=672, pan=-.248,
              attack=.528, release=1.614),
         take('echo', .035, .312, .763, offset=.862, low=278, high=3560,
              pan=-.749, attack=.319, release=1.437),
         take('pebble_3', .366, .256, .908, high=3130, pan=.69),
         take('cliff', .673, .253, 1.093, offset=.422, high=1750,
              pan=.393, attack=.471, release=1.719),
         take('bank_1', 1.886, .196, .71, high=2180, pan=-.704),
         take('clack_3', 2.378, .396, .513, high=2730, pan=.316),
         take('fissure_3', 2.721, .314, .428, high=2520, pan=-.619),
         take('voices', 3.204, .457, .621, offset=1.256, duration=3.709,
              high=970, attack=1.341, release=1.697, pan=.294),
         take('hum', 3.829, .409, .844, high=640, pan=-.438, attack=.964, release=1.197),
         take('banked_3', 4.473, .269, .788, high=3370, pan=-.626),
         take('scree_1', 5.213, .207, .613, high=3240, pan=.632),
         take('clack_1', 6.191, .493, .594, pan=-.783),
         take('scree_4', 6.653, .36, .887, high=2480, pan=.713),
         take('echo', 8.456, .416, .819, offset=.748, high=2970, pan=-.675),
         take('flint_2', 9.469, .321, .783, pan=.699),
         take('pebble_2', 9.793, .193, .93, pan=.487),
         # The grip at 208. Both heels settle at 228, the shot changes at
         # 232 and the opposite fist closes around the boots at 260.
         take('hum', 9.758, .535, .625, high=590, pan=.27, attack=1.03, release=1.444),
         take('grind_1', 9.812, .467, .826, offset=.341, duration=.79, high=2390, pan=-.304,
              attack=.18, release=.213),
         take('set_2', 10.346, .769, .787, high=2630, pan=-.113),
         take('scree_3', 10.597, .491, 1.145, high=1960, pan=.356, release=.44),
         take('leather', 10.812, .383, .702, high=2930, pan=-.24),
         take('palm_1', 11.377, .689, .825, high=378, pan=.193),
         take('gravel_4', 11.41, .831, .633, high=3280, pan=-.14),
         take('pebble_2', 11.586, .263, .957, pan=-.723),
         take('voices', 11.599, .536, .825, offset=.739, high=1080, pan=-.331,
              duration=2.796, attack=1.257, release=.76),
         take('clack_2', 12.195, .388, .625, high=1730, pan=-.201),
         take('hum', 12.316, .44, .629, high=640, pan=.392, attack=.671, release=1.647),
         take('toss', 12.737, .488, .716, high=1580, pan=.093),
         take('set_3', 12.976, .805, .811, pan=.133),
         take('heel_2', 13.027, .681, .607, pan=.165),
         take('truss', 13.073, .397, .967, high=2490, pan=.174),
         take('cliff', 13.866, .236, .841, offset=1.475, high=1670, pan=.599,
              attack=.679, release=1.149),
         take('pebble_3', 15.367, .323, .837, pan=-.476),
         take('bank_3', 16.021, .327, .719, high=2530, pan=.758),
         take('bell', 17.633, .344, .489, offset=.331, high=619, pan=-.337,
              attack=.628, release=.952),
         take('echo', 18.643, .249, .818, offset=1.222, high=3520, pan=.679,
              attack=.379, release=1.036), stereo=True, room=2.043, low=51)

# A foot shifts overhead. The zombie stops, turns, looks up. Let the
# back of the room answer the nearer fall of grit on the opposite side.
bank.cue('cinematic.guardian_intro.overhead_rumble', 3.461, .61,
         take('clack_3', .004, .719, .461, high=2560, pan=-.491),
         take('palm_3', .017, .643, .756, high=664, pan=-.243, release=.414),
         take('lid', .021, .615, .783, low=106, high=1370, pan=.102),
         take('vault', .051, .895, .825, offset=.201, high=1230, pan=.208, release=1.396),
         take('echo', .106, .428, .791, offset=.259, high=2710, pan=.593, release=.953),
         take('cliff', .117, .693, .778, offset=1.791, high=2480, pan=-.455, release=1.323),
         take('grind_3', .21, .399, .696, high=1860, pan=.536, release=1.019),
         take('scree_1', .45, .449, .717, pan=-.39),
         take('pebble_2', .822, .438, .767, pan=.785),
         take('flint_3', 1.166, .322, .921, high=3690, pan=.638),
         take('banked_2', 1.231, .327, .829, pan=.732),
         take('sharp_2', 1.724, .239, .729, pan=-.456),
         take('clack_1', 1.905, .213, .672, high=1330, pan=-.291),
         stereo=True, room=1.78, low=43)

# From the zombie's point of view at +16 ticks. A sliding slab gathers
# speed overhead, loose pieces overtake it, the wrists swing through in
# the last three ticks. The entire descent stops at the cut to impact.
bank.cue('cinematic.guardian_intro.fall_gust', 2.8, .685,
         take('scree_3', .002, .25, .691, offset=.39, high=1790, pan=.463,
              attack=.06, release=.655),
         take('cliff', .04, .372, 1.227, offset=.558, high=2420, pan=-.377,
              attack=.66, release=.29),
         take('slide_1', .286, .281, .417, low=82, high=1170, pan=.177,
              attack=.479, release=.398),
         take('roll', .582, .539, .882, offset=.148, high=1080,
              pan=.247, attack=.498, release=.083),
         take('vault', .699, .868, .874, offset=.287, reverse=True, high=987,
              attack=.318, release=.07),
         take('hum', .762, .343, .839, high=621, pan=-.213, attack=.891, release=.443),
         take('scree_2', .828, .257, .881, high=3690, pan=.683),
         take('bank_1', 1.239, .287, .687, pan=-.729),
         take('snap', 1.452, .336, .442, high=1280, pan=-.417, reverse=True),
         take('whirl', 1.66, .493, .479, high=1970, pan=.437, reverse=True),
         take('slide_3', 1.788, .438, .782, offset=.332, high=2380, pan=-.237,
              attack=.331, release=.061),
         take('flick_3', 1.978, .269, .459, high=2640, pan=.687),
         take('rod_1', 2.152, .427, .627, pan=-.548),
         take('rod_3', 2.301, .513, .492, pan=.613),
         take('toss', 2.392, .424, .794, high=3240, pan=-.315),
         take('flap', 2.519, .625, .753, high=2170, pan=.311),
         take('rod_2', 2.537, .814, .439),
         take('flick_1', 2.589, .356, .578, high=4290, pan=.134),
         stereo=True, room=.753, low=48)

# Tick 156. The fists land together, the right one driving a little
# deeper a moment later. The vault answers twice. The jaw opens between
# ticks 164 and 178 and closes again by 190, just before the reach.
bank.cue('cinematic.guardian_intro.smash_slam', 4.134, .71,
         take('kick', rate=1.171, high=1030),
         take('bass', .006, 1.284, .987, high=746),
         take('set_1', .002, .984, .653, pan=-.381),
         take('palm_4', .004, .797, .897, high=492, pan=-.184),
         take('belt_2', .003, .766, .39, high=4380, pan=-.246),
         take('tile_6', .006, 1.033, .418, high=3740, duration=.551, release=.202, pan=-.39),
         take('fissure_1', .014, .819, .593, high=4280, pan=.147),
         take('tread_3', .03, .843, .443, high=1620, pan=.444),
         take('palm_3', .051, .937, .859, high=717, pan=.216),
         take('set_3', .056, .979, .682, pan=.471),
         take('belt_3', .053, .716, .36, high=3460, pan=.327),
         take('tile_1', .063, .768, .547, high=3600, pan=.319),
         take('roll', .071, 1.127, .628, offset=1.959, high=1940, pan=.064),
         take('vault', .084, .769, 1.041, offset=.241, high=1240, pan=-.169, release=1.067),
         take('echo', .192, .671, .472, offset=.2, high=3490, pan=.793, release=1.759),
         take('palm_1', .353, .568, .759, high=576, pan=-.676),
         take('set_2', .427, .479, .631, high=1330, pan=-.684),
         take('echo', .538, .311, .547, offset=.244, high=2730, pan=-.736, release=1.487),
         take('growl', .539, .886, .724, offset=.054, duration=1.301, high=2170,
              attack=.189, release=.438, pan=-.094),
         take('bellow', .528, .76, .792, duration=1.289, high=1150, attack=.219, release=.44),
         take('moan', .574, .46, .587, offset=.689, duration=1.43, high=632,
              attack=.369, release=.566, pan=.228), stereo=True, room=1.924, low=41)
bank.cue('cinematic.guardian_intro.floor_collapse', 3.973, .509,
         take('gravel_4', rate=.553, pan=-.34),
         take('scree_4', .003, .84, .577, pan=.612),
         take('chip_4', .019, .727, .748, pan=-.312),
         take('cliff', .024, .93, 1.069, offset=1.77, high=4600, pan=-.152,
              envelope=((0, 1), (.469, .89), (1.563, .293), (2.967, .136)), release=1.276),
         take('slide_2', .047, .831, .563, high=1970, pan=.275, release=.893),
         take('tile_2', .051, .789, .416, high=4320, pan=-.569),
         take('shale_3', .172, .544, .523, pan=.736),
         take('bank_1', .327, .633, .683, pan=-.683),
         take('scree_2', .464, .517, .749, high=2200, pan=-.335),
         take('chip_2', .503, .485, .627, pan=.419),
         take('scatter', .537, .434, 1.343, high=4180, pan=.571, release=.612),
         take('clack_2', .848, .436, .711, pan=.764),
         take('curb_3', 1.095, .353, .839, pan=.794),
         take('pebble_1', 1.406, .224, .992, pan=.665),
         take('banked_1', 1.472, .292, .887, pan=-.761),
         take('clack_3', 1.78, .251, .657, pan=-.706),
         take('pebble_2', 2.103, .143, .657, pan=.357),
         take('flint_1', 2.732, .083, .814, pan=-.808), stereo=True, room=1.438, low=56)

# The hands brace at tick 274. At 288 the seam gives, the arms spread,
# and the two sounds of the rip move with them.
bank.cue('cinematic.guardian_intro.tear_snap', 2.635, .58,
         take('truss', rate=.783, gain=.387, high=4170, pan=.147),
         take('leather', .018, .513, .879, low=149, high=4960, pan=-.177),
         take('squeeze', .139, .394, .936, low=224, high=4830, pan=.053),
         take('slide_1', .039, .437, .863, offset=.3, duration=.653, high=1460,
              attack=.152, release=.119, pan=.168),
         take('skin', .011, .393, 1.084, high=316, duration=.651, reverse=True),
         take('strain', .37, .436, .643, high=5810, pan=-.216),
         take('rip', .647, 1.07, .562, duration=.583, high=6730, release=.135, pan=.236),
         take('belt_1', .699, 1.048, .552, high=5980),
         take('palm_1', .694, 1.069, 1.101, high=582),
         take('set_2', .694, .883, .807, pan=.083),
         take('kick', .707, .827, 1.323, high=514),
         take('thread', .689, .799, .912, high=6490, pan=-.327),
         take('flap', .714, .67, .604, high=3130, pan=-.435),
         take('toss', .773, .653, .852, high=3430, pan=.574),
         take('rib_3', .812, .474, .716, pan=.373),
         take('rattle_1', .85, .357, .753, pan=-.451),
         take('heel_2', .974, .294, .619, pan=.654),
         take('echo', .929, .398, .613, offset=.247, high=2910, pan=-.638, release=.731),
         take('pin_2', 1.174, .107, .289, high=1460, pan=.517, release=.426),
         stereo=True, room=1.248, low=49)

# The boots leave screen right. The Guardian rocks onto its back foot,
# then steps into the throw at tick 341, three ticks before release.
bank.cue('cinematic.guardian_intro.toss_swing', 1.498, .647,
         take('grind_2', rate=.744, offset=.304, duration=.346, high=2470, pan=.267),
         take('toss', .001, .976, .846, high=4110, pan=.374),
         take('clack_3', .023, .682, .655, high=2630, pan=.381),
         take('rod_2', .034, .844, .818, pan=.462),
         take('heel_4', .064, .721, .678, pan=.527),
         take('whirl', .114, .647, .781, high=4430, pan=.671),
         take('flick_2', .151, .498, .835, high=5150, pan=.777),
         take('flap', .274, .529, .621, high=2270, pan=.847),
         take('rib_2', .299, .329, .723, pan=.858),
         take('heel_3', .401, .377, .713, high=2580, pan=.824),
         take('echo', .342, .252, .639, offset=.252, high=2190, pan=-.693, release=.479),
         stereo=True, room=.949)
bank.cue('cinematic.guardian_intro.weight_shift', 1.768, .643,
         take('set_1', rate=.748, pan=-.284),
         take('gravel_2', .004, .986, .594, pan=-.292),
         take('palm_2', .014, .819, 1.048, high=527, pan=-.108, release=.673),
         take('drag_3', .009, .828, .561, high=3180, pan=-.228),
         take('clack_2', .086, .668, .679, pan=.261),
         take('slide_1', .103, .714, .835, offset=.179, high=2210, pan=.253, release=.513),
         take('scree_1', .219, .52, .806, pan=.341),
         take('kick', .532, .956, 1.194, high=613),
         take('tread_2', .543, .875, .558, high=1630, pan=.237),
         take('gravel_1', .557, .967, .537, pan=.413),
         take('set_3', .573, .821, .683, pan=.321),
         take('pebble_2', .673, .413, .666, pan=.419),
         take('cliff', .748, .337, 1.129, offset=3.388, high=2510, pan=-.398, release=.38),
         stereo=True, room=.946, low=44)

# The camera jumps to the players four ticks into the hurl. A fast
# sleeve races from left to right, followed by the slower, closer body
# of cloth above the lens. The zombie's voice crosses centre at 17.7 s.
bank.cue('cinematic.guardian_intro.hurl_swing', 1.516, .631,
         take('snap', rate=.531, high=2880, pan=-.386),
         take('grind_3', .003, .721, .747, offset=.535, duration=.326,
              high=2490, pan=-.307, release=.141),
         take('curb_1', .005, .652, .539, pan=-.258),
         take('rod_3', .004, .868, .611, pan=-.118),
         take('flap', .026, .716, .813, pan=.149),
         take('flick_3', .047, .578, .781, high=4930, pan=.366),
         take('clack_2', .089, .548, .679, pan=.361),
         take('scree_4', .083, .447, .788, high=2610, pan=.424),
         take('echo', .247, .293, .774, offset=.238, high=2230, pan=-.596, release=.449),
         stereo=True, room=.878)
bank.cue('cinematic.guardian_intro.flyby_gust', 1.046, .646,
         take('whirl', rate=.953, high=3520, pan=-.244),
         take('flick_2', .014, .674, .714, high=5220, pan=-.108),
         take('rod_1', .018, .891, .692, pan=.218),
         take('snap', .093, .895, .673, high=2630, pan=.396),
         take('rod_2', .103, .827, .562, pan=.558),
         take('rib_3', .107, .463, .975, pan=.498),
         take('toss', .147, .744, .649, high=2370, pan=.715),
         take('flap', .26, .459, .582, high=1870, pan=.837),
         take('heel_1', .324, .297, .583, high=1130, pan=.883),
         stereo=True, room=.543)

# The name. The hum at the doorway returns as the index finger extends.
# Starting from a crowd singing F, place a bass D and A under the voices,
# let E resolve up to F, and pass the last vowel across the nave. The
# name and the mallet arrive together, sixteen ticks into this cue.
bank.cue('cinematic.guardian_intro.title_chord', 5.434, .669,
         take('hum', rate=.632, gain=.826, high=890, pan=-.257,
              duration=2.173, attack=.209, release=.917),
         take('hum', .071, .587, .949, offset=.427, high=1270, pan=.43,
              duration=1.365, attack=.397, release=.665),
         take('grind_2', .013, .372, .779, offset=.631, high=2240, pan=.168, release=.383),
         take('clack_1', .226, .416, .562, high=2340, pan=.128),
         take('bell', .075, .415, .743, offset=.417, duration=.718, reverse=True,
              high=994, pan=.518, attack=.326, release=.042),
         take('skin', .104, .513, 1.057, high=321, duration=.672, reverse=True),
         take('palm_4', .799, .663, .893, high=464),
         take('bass', .802, 1.047, 1.005, high=797),
         take('set_3', .803, .686, .656, pan=-.162),
         take('gravel_1', .811, .45, .654, high=2960, pan=.248),
         take('gong_4', .815, .56, .829, high=1170, pan=.089),
         take('bell', .798, .664, .497, high=1540, pan=-.246, release=1.231),
         take('abbey', .796, .746, .861, high=1870, pan=.39, release=1.605),
         take('cliff', .843, .346, 1.279, offset=1.438, low=146, high=2910,
              pan=-.494, release=1.243),
         take('hum', .801, .752, .422, offset=.127, low=66, high=743,
              attack=.185, release=1.76, pan=.083),
         take('voices', .734, .762, .835, offset=.577, low=123, high=2470,
              attack=.276, release=1.75, pan=-.51,
              envelope=((0, .7), (.801, .96), (1.442, .764), (2.472, 1.08), (3.713, .586))),
         take('voices', .916, .649, .625, offset=2.525, high=1840,
              attack=.337, release=1.751, pan=.53),
         take('voices', .8, .376, .939, offset=3.628, high=1950, pan=-.685,
              duration=1.078, attack=.177, release=.547),
         take('voices', 1.463, .638, .996, offset=.91, low=168, high=2840,
              attack=.422, release=1.912, pan=.752),
         take('voices', 2.135, .376, 1.251, offset=2.673, low=246, high=2310,
              duration=2.421, attack=.732, release=1.2, pan=-.746),
         take('abbey', 2.463, .251, .43, high=918, pan=-.737, attack=.052, release=1.441),
         stereo=True, room=2.01, low=43)
