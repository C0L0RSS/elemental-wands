"""The five schools and the cracked starter focus.

Keep the element modules as secondary textures, well behind the new attacks.
The old explosion layers were already sped up, so undo that before mixing.
"""
from instruments import (air, bell, bolt, chain, chime, chip, choir, current, debris,
                         draw, flame, grit, ink, iron, lift, rift, roar, rock, rush,
                         rustle, slide, sparks, steam, tear, thunder, weight, wing, wood)
from score import cue, path
from synth import place, repitch
import fire
import nature
import space
import stone
import wind


TEXTURES = {**fire.SOUNDS, **nature.SOUNDS, **space.SOUNDS, **stone.SOUNDS, **wind.SOUNDS}
SOUNDS = {}


def spell(name, length, peak, *layers, variants=None, room=.24, speed=1, texture=.32, overlap=0):
    key = path('spell.' + name)
    if key in TEXTURES:
        original, count = TEXTURES[key]
        variants = variants or count
        if texture:
            def underlay(r, d, pitch):
                x = original(r)
                return place(d, (0, 1, repitch(x, 1 / speed) if speed != 1 else x))
            layers = (*layers, (underlay, 1, texture))
    SOUNDS[key] = cue(length, peak, *layers, variants=variants or 1, room=room, speed=speed, overlap=overlap)


spell('none.fractured_beam.cast', .34, .48, (wood, 1.34, .47), (rift, 319, .71), (bolt, 1.1, .4),
      (chime, 746, .26, .038), variants=3)

# Fire. A struck flint, a pressure front, then the slower oxygen-starved body.
spell('fire.inferno_wave.cast', .83, .63, (sparks, 1.1, .56), (weight, 1.45, .78, 0, .38),
      (flame, 1.26, 1), (rush, .9, .82, .074), (steam, .81, .19, .24))
spell('fire.inferno_wave.hit', .32, .48, (chip, 1.51, .55), (flame, 1.65, .72), (sparks, .72, .68))
spell('fire.dragons_pyre.cast', 1.64, .73, (lift, .78, .6, 0, .3), (flame, .93, 1, .12),
      (roar, 71, .67, .14, 1.12), (weight, 1, .87, .22, .72), (sparks, 1, .52, .21), room=.73)
# Eight ticks between starts. Heat increases playback speed up to 1.30.
spell('fire.flamethrower.loop', .68, .51, (flame, 1.18, 1), (air, .95, .38), (sparks, .83, .21, .12),
      room=0, overlap=.16, texture=0)
spell('fire.flamethrower.overheat', .87, .61, (iron, 351, .53), (steam, .94, 1), (steam, .68, .57, .174),
      (sparks, 1.3, .32), (wood, .7, .3, .31))
spell('fire.flashover.cast', .24, .49, (sparks, 1.16, 1), (rush, 1.64, .86), (chime, 982, .22), room=.12)
spell('fire.flashover.blast', .77, .64, (bolt, .78, .69), (weight, 1.26, .83), (flame, 1.37, 1, .03),
      (grit, 1.42, .27, .09))
spell('fire.fire_leap.launch', .87, .68, (weight, 1.02, 1), (flame, 1.14, .91), (lift, 1.7, .54, .03, .43),
      (sparks, .95, .44))
spell('fire.fire_leap.land', 1.12, .7, (rock, .85, .79), (weight, .93, 1), (flame, .84, .88, .05),
      (grit, .93, .36, .09), room=.46)
spell('fire.meteor.cast', 3.45, .7, (bell, 110, .62), (choir, 55, .56), (lift, .74, .78, .38),
      (flame, .83, .68, 1.62), (rush, 1.19, .65, 2.53), texture=.68, room=.85)
spell('fire.meteor.impact_boom', 2.84, .71, (rock, .66, .75), (bolt, .68, .63), (flame, .79, 1, 0, 1.42),
      (debris, .79, .84, .14), (grit, .85, .52, .27), room=1.14)
spell('fire.meteor.impact_blast', 3.24, .61, (weight, .87, 1, 0, 1.4), (thunder, .94, .86),
      (weight, .73, .38, .38), room=1.2, speed=.7)
spell('fire.forge_breath.smelt', .64, .43, (iron, 539, .68), (sparks, 1, .6), (steam, .72, .46), variants=3)
spell('fire.forge_breath.ignite', .35, .47, (chip, 1.62, .52), (sparks, 1.26, .75), (flame, 1.5, .88), variants=3)
spell('fire.hot_potato.throw', .38, .5, (wood, 1.3, .8), (rush, 1.4, 1), (flame, 1.35, .7), variants=3)
spell('fire.hot_potato.quench', .48, .48, (steam, 1, 1), (ink, 1.3, .45), (wood, .93, .37))
spell('fire.hot_potato.tick', .13, .37, (wood, 1.2, .86), (sparks, .76, .54), room=.08, variants=3)
spell('fire.hot_potato.bat', .36, .56, (wood, 1.4, 1), (iron, 665, .52), (rush, 2, .46), variants=2)
spell('fire.hot_potato.expire', .41, .43, (steam, .74, .72), (sparks, 1.24, .43), (ink, .72, .4, .09))
spell('fire.hot_potato.stick', .31, .52, (ink, 1.26, .64), (wood, .87, .92), (flame, 1, .55), variants=2)
spell('fire.hot_potato.pop', .46, .68, (weight, 1.89, 1), (sparks, 1.26, .83), (flame, 1.65, .86), variants=3)
spell('fire.powder_trail.lay', .32, .46, (grit, 1.48, .82), (rustle, .87, .51), variants=3)
spell('fire.powder_trail.spark', .34, .53, (chip, 1.73, .91), (iron, 748, .26), (sparks, 1, .72), variants=2)
spell('fire.powder_trail.fizzle', .34, .41, (steam, 1.04, 1), (sparks, .89, .57))
spell('fire.powder_trail.burn', .42, .41, (flame, 1.76, .68), (sparks, 1.34, .64), room=0, variants=3)
spell('fire.powder_trail.prime', .71, .55, (wood, .98, .7), (steam, 1.27, .77), (sparks, .94, .49))

# Wind. Broad feather wakes. The high metal only comes forward on a blade.
spell('wind.waylay_dash.cast', .48, .61, (rush, .87, 1), (wing, 1.52, .48, .047),
      (air, 1.74, .54, .13), room=.13)
spell('wind.updraft.cast', .8, .63, (weight, 1.52, .64, 0, .38), (wing, 1.23, .94),
      (lift, 1.64, .72, 0, .51), (air, 2.07, .43, .13))
spell('wind.sky_shear.cast', .5, .56, (rush, 1.56, .96, 0, .26), (rush, 1.24, .92, .063, .28),
      (rush, 1.06, .85, .14), (tear, 1.7, .28))
spell('wind.sky_shear.hit', .29, .51, (tear, 1.37, .79), (rush, 1.24, .88), (weight, 1.88, .51))
spell('wind.gale_daggers.prepare', .69, .54, (lift, 1.03, .84, 0, .41), (iron, 673, .39),
      (iron, 1010, .35, .11), (air, 1.66, .67))
spell('wind.gale_daggers.launch', .33, .53, (iron, 987, .38), (rush, 1.48, 1), (wing, 1.82, .41))
spell('wind.zephyr_strike.cast', 1.02, .68, (wing, .82, 1), (air, 1.31, .7), (weight, .97, .53, .13),
      (lift, 1.8, .41, .23), room=.48)
spell('wind.zephyr_strike.land', 1.4, .72, (weight, .92, .93), (rush, .65, 1), (rock, 1.02, .66),
      (air, 1.5, .58, .1), (grit, .79, .41, .12), room=.63, speed=.7)
spell('wind.orbiting_blades.cast', .84, .59, (air, .91, 1), (iron, 588, .37), (iron, 881, .31, .12),
      (iron, 1176, .27, .24), (wing, 1.42, .81, .1), variants=2)
spell('wind.boomerang_blade.throw', .61, .62, (wing, 1, .84), (iron, 486, .4),
      (rush, 1.4, .7, .12, .28), (rush, 1.2, .45, .27), variants=2)
spell('wind.boomerang_blade.return', .58, .52, (lift, 1.38, 1), (iron, 729, .38, .21), (rush, .89, .8, .26))
spell('wind.boomerang_blade.catch', .34, .55, (wood, 1.25, 1), (iron, 972, .36), (chime, 1458, .21, .055))
spell('wind.blades.hit', .27, .51, (iron, 782, .51), (tear, 1.32, .74), (rush, 1.15, 1), variants=3)
spell('wind.cloud_nine.cast', .83, .52, (air, .91, 1), (rush, 1.27, .6), (choir, 220, .24), variants=2)

# Stone. Face contact, then a lower shifting mass, then chips. The construction
# cues climb in register as the joints lock. Destruction reverses that order.
spell('stone.faultline.cast', 1.19, .69, (rock, .74, .98), (slide, .72, .82), (weight, 1, .87),
      (debris, .89, .72, .13), (chip, .68, .58, .31), room=.45)
spell('stone.faultline.erupt', .49, .49, (chip, 1, 1), (grit, 1.38, .65, .04), (weight, 1.38, .66))
spell('stone.gathered_mass.gather', .37, .46, (grit, 1.38, 1), (lift, 1.03, .63), (chip, 1.13, .52, .16), room=.1)
spell('stone.gathered_mass.launch', .45, .59, (rock, 1.2, .7), (rush, .77, 1), (grit, 1.74, .46))
spell('stone.gathered_mass.impact', .88, .68, (rock, .81, .88), (weight, 1.04, .95),
      (chip, .94, .61, .033), (debris, 1.37, .51, .083), room=.37)
spell('stone.juggernaut.cast', .92, .65, (slide, .95, .68), (rock, .8, .86, .07), (iron, 206, .47, .12),
      (weight, 1.08, .87, .11), (grit, .92, .43, .2))
spell('stone.juggernaut.step', .28, .46, (rock, 1.11, .79), (grit, 1.34, .58), (weight, 1.51, .73), room=.09)
spell('stone.juggernaut.full_speed', .51, .58, (wing, .86, 1), (iron, 309, .35), (slide, 1.25, .53))
spell('stone.juggernaut.impact', .96, .72, (rock, .68, 1), (weight, .98, .97), (iron, 157, .4),
      (debris, 1.08, .78, .059), room=.52)
spell('stone.stone_wall.cast', .91, .64, (slide, .7, .8), (grit, 1.16, .65), (rock, .91, .87, .11),
      (rock, .73, .73, .22), (weight, .91, .62, .22))
spell('stone.stone_wall.settle', .59, .49, (chip, .93, .8), (rock, .81, .76, .074), (grit, 1.23, .69, .13))
spell('stone.stone_wall.stress', .43, .47, (slide, 1.37, .58), (chip, 1.28, .75), (tear, .71, .51))
spell('stone.stone_wall.shatter', 1.04, .65, (chip, .92, .85), (tear, .61, .57), (debris, 1.04, .98, .04),
      (weight, 1.32, .79), room=.45)
spell('stone.stone_wall.break_by_guardian', 1.43, .71, (rock, .56, .85), (weight, .87, 1), (grit, .89, .58),
      (debris, .77, .83, .09), (bell, 146.83, .18), variants=2, room=.7)
spell('stone.titan_dome.cast', 1.03, .69, (weight, .91, .94), (slide, .55, .85), (lift, .7, .59),
      (bell, 123.47, .39), room=.56)
spell('stone.titan_dome.form', .48, .43, (grit, 1.03, .81), (rock, 1.03, .88, .064), (slide, .87, .57), room=.15)
spell('stone.titan_dome.formed', 1.45, .65, (rock, .71, .92), (bell, 185, .58), (weight, .93, .85),
      (choir, 61.74, .43), room=.83)
spell('stone.titan_dome.repair', .53, .51, (grit, 1.43, .71), (chip, 1.11, .8, .078), (iron, 370, .32, .078))
spell('stone.titan_dome.collapse_crack', .79, .61, (tear, .64, .75), (chip, .84, .92),
      (slide, .79, .64, .04), (chip, .66, .53, .14))
spell('stone.titan_dome.collapse_boom', 2.28, .73, (weight, .83, 1), (rock, .63, .92),
      (debris, .76, .98, .095), (thunder, .91, .54), (grit, .95, .43, .51), room=.91)
spell('stone.earthdive.sink', .7, .63, (slide, .86, 1), (grit, 1.47, .72), (rush, .77, .8), (rock, .66, .71, .17))
spell('stone.earthdive.surface', .76, .68, (weight, 1.21, .97), (chip, .82, .83), (lift, 1, .64, 0, .36),
      (debris, 1.42, .82, .06))
spell('stone.skipping_stone.throw', .34, .56, (chip, 1.41, .64), (rush, 1.31, .97), (slide, 1.74, .33), variants=3)
spell('stone.skipping_stone.hit', .31, .62, (chip, 1.28, .88), (weight, 1.68, .71),
      (grit, 1.82, .52, .039), variants=3, room=.13)

# Nature. Dry stalks, sap and a soft A-major pentatonic. The seed is a
# single knock, the bud tumbles, the spring opens in two stages.
spell('nature.seed.cast', .32, .48, (wood, 1.52, .8), (rush, 1.48, .72), (rustle, 1.27, .42), room=.11)
spell('nature.seed.hit_block', .23, .42, (wood, 1.89, .77), (grit, 1.76, .46), (ink, 1.26, .31), room=.09)
spell('nature.thornbite.cast', .47, .55, (rustle, 1.05, .7), (rush, 1.39, .84), (tear, 1.32, .72))
spell('nature.thornbite.hit', .31, .56, (wood, 1.16, .96), (tear, 1.39, .77), (ink, .96, .44, .024))
spell('nature.sentry_bloom.throw', .53, .55, (rush, 1.04, .84), (rustle, 1.24, .7),
      (wood, 1.12, .44), (wood, 1.48, .35, .09), (rustle, 1.64, .55, .155), variants=3)
spell('nature.sentry_bloom.plant', .51, .55, (grit, 1.13, .63), (wood, .96, .88), (ink, .84, .58),
      (rustle, .76, .62, .08))
spell('nature.shoulder_bloom.plant', .51, .49, (rustle, .83, .88), (wood, 1.38, .66),
      (chime, 659, .26, .09), variants=2)
spell('nature.sentry_bloom.grow', .69, .5, (rustle, .96, .86), (ink, 1.03, .47), (wood, 1.41, .56, .15),
      (chime, 554, .29, .15))
spell('nature.sentry_bloom.shot', .22, .47, (wood, 1.81, .75), (ink, 1.29, .59), (rush, 1.56, .55), room=.08)
spell('nature.sentry_bloom.wilt', .59, .4, (rustle, .71, .97), (wood, .8, .51, .08), (grit, 1.4, .37, .16))
spell('nature.sentry_bloom.collect', 1.13, .54, (ink, 1.41, .54), (chime, 440, .48), (chime, 659, .46, .085),
      (chime, 880, .34, .194), (air, 1.38, .37), (rustle, .93, .43), room=.49)
spell('nature.springbloom.cast', .48, .52, (rustle, .98, .84), (wood, .93, .76), (wood, 1.4, .64, .073),
      (air, 1.56, .45), variants=2)
spell('nature.springbloom.launch', .64, .61, (weight, 1.57, .76), (rustle, .91, .7), (wing, 1.18, .82),
      (chime, 659, .27, .11))
spell('nature.springbloom.land', .73, .55, (wood, .73, .71), (weight, 1.31, .8), (rustle, .82, .88),
      (ink, 1.06, .53, .056))
spell('nature.full_bloom.cast', 2.31, .67, (wood, .71, .55), (rustle, .88, .82), (wing, .89, .62),
      (chime, 330, .42), (chime, 440, .39, .13), (chime, 554, .32, .24), (chime, 659, .26, .41),
      (chime, 880, .21, .61), (air, 1.34, .48, .19), room=.88, texture=.49)
spell('nature.overgrowth.cast', .61, .55, (wood, .72, .78), (rustle, .79, .81), (grit, .88, .48),
      (chime, 330, .31), variants=2)
spell('nature.overgrowth.awaken', 1.81, .65, (wood, .58, .85), (slide, .68, .73), (tear, .48, .81),
      (rustle, .81, .74, .28), (bell, 220, .29), room=.73)
spell('nature.overgrowth.grow_stage', .74, .48, (wood, .73, .69), (tear, .66, .82), (rustle, .83, .78, .11))
spell('nature.overgrowth.grow_canopy', 1.29, .57, (wood, .81, .7), (rustle, .71, 1),
      (rustle, 1.19, .87, .21), (air, 1.27, .6), (chime, 440, .29))
spell('nature.overgrowth.empower', 1.13, .54, (ink, .87, .51), (rustle, .92, .61), (chime, 330, .47),
      (chime, 554, .4, .105), (chime, 880, .23, .245))
spell('nature.overgrowth.break', 1.73, .68, (wood, .62, .93), (tear, .53, .83), (rustle, .71, .83),
      (weight, .94, .92, .28), (debris, .81, .65, .31), room=.61)
spell('nature.overgrowth.end', 1.23, .47, (rustle, .82, .89), (chime, 554, .27), (chime, 330, .36, .21),
      (wood, .82, .57, .18))
spell('nature.overripe.burst', .73, .64, (ink, .84, .85), (wood, .96, .68), (weight, 1.51, .76),
      (rustle, 1.18, .81), (ink, 1.54, .45, .09), variants=2)
spell('nature.vine_swing.cast', .67, .58, (tear, .88, .74), (wing, 1.41, .93), (rustle, 1.26, .69),
      (wood, 1.16, .56, .17), variants=2)

# Space. Reversed attacks into a hollow, beating fifth. Mirror images answer
# a little late. The orb's energy compresses over its 60-tick ascent.
spell('space.singularity_bolt.cast', .49, .55, (draw, 226, .55, 0, .104), (rift, 183, .86, .046),
      (weight, 1.67, .59, .061), (chime, 913, .23, .087))
spell('space.singularity_bolt.impact', .67, .57, (weight, 1.18, .88), (bolt, .73, .53),
      (current, 110, .71), (chime, 684, .27), room=.38)
spell('space.blink_rift.cast', .69, .61, (draw, 183, .79, 0, .23), (rift, 137, .91, .17),
      (chime, 549, .35, .215), (rush, 1.36, .6, .18), room=.43)
spell('space.blink_rift.fail', .33, .43, (rift, 99, .71), (wood, .86, .69), (wood, .64, .52, .092), room=.14)
spell('space.astral_double.cast', .89, .56, (draw, 137, .79, 0, .32), (chime, 549, .41),
      (chime, 552, .4, .126), (air, 1.25, .61), (current, 137, .64, .12), room=.49)
spell('space.astral_double.chime', .66, .43, (chime, 823, .61), (chime, 1098, .39, .082), (air, 1.87, .48))
spell('space.astral_double.teleport', .56, .55, (rift, 205, .83), (draw, 205, .69, .063),
      (chime, 823, .36, .17), variants=2)
spell('space.gravity_well.cast', .71, .61, (draw, 102, .73, 0, .29), (weight, 1.24, .69, .1),
      (current, 82.4, .71), (rush, .87, .68, .15))
spell('space.gravity_well.land', 1.69, .65, (weight, .92, .87), (rift, 91, .73), (current, 68.6, .81),
      (choir, 68.6, .41), room=.74)
spell('space.gravity_well.collapse_charge', .39, .58, (lift, .78, .79), (draw, 138, .82), room=0)
spell('space.gravity_well.collapse_burst', 1.65, .71, (bolt, .69, .61), (weight, .87, .93),
      (rift, 117, .71), (thunder, .77, .59), (chime, 411, .27, .12), room=.82)
spell('space.hollow_purple.charge', 3.04, .64, (current, 68.6, .61), (choir, 102.9, .52),
      (draw, 129, .69, 1.14), (lift, 1.29, .68, 1.98), texture=.81, room=.26)
spell('space.hollow_purple.charge_chime', .89, .45, (chime, 411, .54), (chime, 617, .43, .045),
      (current, 137, .36), variants=2, room=.48)
spell('space.hollow_purple.charge_peak', 1.27, .58, (chime, 274, .41), (draw, 171, .78),
      (current, 102.9, .86), (bolt, .84, .41), room=.47)
spell('space.hollow_purple.launch', 2.04, .74, (weight, .87, 1), (rift, 111, .81), (bolt, .68, .69),
      (thunder, .85, .67), (current, 55, .62), (choir, 82.4, .43), room=.93)
spell('space.hollow_purple.loop', .71, .42, (current, 82.4, .74), (air, .73, .7), (current, 123.5, .41),
      texture=0, room=0, overlap=.21)
spell('space.hollow_purple.collapse_implode', .36, .61, (draw, 163, .87), (lift, 1.42, .78), room=0)
spell('space.hollow_purple.collapse_boom', 3.04, .76, (weight, .83, 1, 0, 1.61), (rift, 91, .72),
      (thunder, .83, .86), (choir, 55, .59, .17), (bell, 137, .34), room=1.22)
spell('space.starlings.cast', .98, .53, (draw, 226, .68, 0, .28), (chime, 549, .49),
      (chime, 823, .42, .082), (chime, 1098, .31, .173), (air, 1.28, .59))
spell('space.starlings.pulse', .32, .53, (weight, 1.7, .78), (rift, 213, .62), (chime, 823, .37), variants=3)
spell('space.starlings.break', .44, .48, (bolt, .97, .69), (chime, 987, .44), (sparks, 1.34, .57), variants=3)
spell('space.deja_vu.mark', .47, .46, (chime, 549, .56), (wood, 1.1, .77), (chime, 546, .28, .129))
spell('space.deja_vu.arm', .83, .52, (bell, 274, .67), (draw, 137, .58, 0, .3), (chime, 823, .28, .14))
spell('space.deja_vu.shatter', .41, .5, (chime, 617, .51), (bolt, 1.17, .8), (chip, 1.87, .44), variants=3)
spell('space.deja_vu.trigger', .77, .63, (rift, 163, .84), (weight, 1.32, .77), (chime, 549, .32),
      (rift, 164, .48, .142, .42), (rift, 165, .27, .284, .42), variants=2)
