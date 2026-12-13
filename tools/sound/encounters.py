"""Spatial enemy sounds. Warnings lead with a readable pitch or material.
Hits lead with contact. Keep simultaneous support layers and flight loops low.
"""
from instruments import (air, bell, bolt, bone, caw, chain, chime, chip, choir, cry, current,
                         debris, draw, flame, grit, groan, heart, ink, iron, lift, rift, roar,
                         rock, rush, rustle, slide, sparks, steam, tear, thunder, wail, weight,
                         whisper, wing, wood)
from score import cue, path

SOUNDS = {}


def actor(name, actions):
    for moment, recipe in actions.items():
        SOUNDS[path('entity.' + name + '.' + moment)] = recipe


# Nave. The giant's call is the masonry resonating in D, with no animal voice.
actor('guardian', {
    'step': cue(.59, .54, (rock, .7, .91), (weight, .97, .85), (grit, .84, .56, .075), variants=4),
    'hurt': cue(.39, .45, (chip, .79, .86), (grit, 1.19, .56), (bell, 294, .19), variants=3),
    'death': cue(3.37, .74, (rock, .57, .91), (debris, .62, .82), (weight, .82, .89),
                 (bell, 146.83, .56), (choir, 73.42, .56), (rock, .87, .53, .47), room=1.51),
    'attack.windup': cue(.74, .54, (slide, .64, 1), (lift, .83, .73), (chip, .89, .49), variants=2),
    'ground_impact': cue(1.08, .69, (rock, .57, 1), (weight, .87, .93), (chip, .73, .61, .026),
                         (debris, .96, .68, .08), variants=3, room=.69),
    'rehearsal.impact': cue(.61, .48, (rock, .87, .86), (grit, .96, .63), (weight, 1.17, .71)),
    'voice.roar': cue(1.76, .64, (slide, .42, .83), (choir, 73.42, .79), (thunder, .84, .83),
                      (bell, 146.83, .36), room=1.02),
    'beam.charge': cue(1.13, .59, (current, 146.83, .74), (draw, 179, .61), (lift, 1.27, .73), (grit, 1.16, .48)),
    'beam.launch': cue(1.11, .68, (rift, 211, .86), (bolt, .79, .71), (weight, 1.04, .93),
                       (current, 110, .64), room=.69),
    'fan.charge': cue(.72, .54, (slide, .99, .8), (iron, 440, .45), (lift, 1.19, .66)),
    'fan.launch': cue(.64, .57, (rush, 1.31, .86), (chip, 1.07, .79), (grit, 1.39, .57),
                      (rush, 1.8, .53, .073), variants=2),
    'volley.charge': cue(.96, .55, (grit, 1.08, .73), (chime, 294, .41), (chime, 440, .36, .11),
                        (lift, .97, .84)),
    'volley.launch': cue(.41, .52, (chip, .89, .71), (rush, .87, .95), (weight, 1.42, .61), variants=3),
    'leap.windup': cue(.91, .58, (rock, .68, .83), (slide, .54, .85), (lift, .68, .84)),
    'leap.launch': cue(.88, .64, (weight, .95, .91), (wing, .77, .94), (debris, 1.15, .69)),
    'leap.land_boom': cue(1.94, .73, (weight, .78, 1), (rock, .63, .89), (thunder, .86, .81),
                          (debris, .73, .75, .091), room=1.08),
    'throw.launch': cue(.61, .58, (slide, .78, .68), (rush, .66, .91), (rock, 1.07, .63), variants=2),
    'rock.impact': cue(.79, .58, (chip, .88, .93), (rock, .82, .79), (debris, 1.31, .71, .047), variants=3),
    'pulse.charge': cue(.97, .57, (bell, 220, .61), (draw, 107, .73), (air, 1, .64)),
    'pulse.loop': cue(.68, .37, (current, 110, .73), (slide, .74, .67), room=0, overlap=.16, variants=3),
    'pulse.blast_boom': cue(1.49, .63, (weight, .89, .97), (thunder, .86, .84), (debris, 1.02, .67), room=.78),
    'pulse.blast_sonic': cue(1.14, .52, (rift, 221, .82), (bell, 294, .47), (rush, 1.47, .73), room=.63),
    'shell.crack': cue(.49, .54, (chip, 1.14, .89), (tear, .73, .8), (grit, .96, .63), variants=3),
    'shell_break.windup': cue(.89, .57, (slide, .76, .8), (bell, 146.83, .59), (lift, .88, .7)),
    'shell_break.loop': cue(.58, .39, (grit, .71, .76), (current, 146.83, .68), (slide, .91, .72),
                            variants=3, overlap=.16, room=0),
    'shell_break.burst_crack': cue(.93, .56, (chip, .71, .86), (tear, .57, .81), (grit, .83, .76)),
    'shell_break.burst_boom': cue(1.89, .62, (weight, .84, .91), (debris, .74, .93), (bell, 110, .42), room=.88),
})

# Each hollow has a different register, gait and loose material.
for mob, pitch, foot, pace in [('hollow_archer', 122, wood, 1.23), ('hollow_brute', 73, rock, .81),
                               ('hollow_crawler', 171, rustle, 1.44)]:
    actor(mob, {
        'ambient': cue(1.32, .39, (groan, pitch, .88), (whisper, pace, .44), (bone, pace, .27, .14), variants=3),
        'hurt': cue(.43, .49, (cry, pitch * 1.21, 1), (bone, pace, .67), (foot, pace, .51), variants=3),
        'death': cue(1.14, .57, (groan, pitch * .88, .84), (bone, pace, .73, .29),
                     (grit, pace, .63, .38), (weight, pace, .61, .36), variants=2, room=.42),
        'step': cue(.29, .54, (foot, pace, .89), (grit, pace, .59), (bone, pace, .33, .048), variants=4, room=.08),
    })
actor('hollow_archer', {
    'shot.windup': cue(.69, .53, (wood, .71, .61), (tear, .53, .73), (lift, 1.38, .78), (current, 196, .37)),
    'shot.launch': cue(.36, .57, (wood, 1.53, .88), (rush, 1.68, .91), (chime, 587, .19), variants=3),
})
actor('hollow_brute', {
    'slam.windup': cue(.93, .56, (groan, 87, .82), (bone, .71, .61), (lift, .81, .78)),
    'slam.impact': cue(.94, .65, (weight, 1, .92), (rock, .83, .81), (bone, .82, .57), (grit, 1.15, .51), variants=2),
})
actor('hollow_crawler', {
    'rake.windup': cue(.52, .52, (cry, 159, .72), (slide, 1.35, .62), (bone, 1.44, .63), variants=2),
})
actor('hollow_undead', {
    'rise.soil': cue(.89, .51, (grit, .89, .78), (slide, .82, .69), (debris, 1.14, .67), variants=3),
    'rise.soul': cue(1.08, .39, (wail, 198, .67), (lift, 1.18, .81), (whisper, .93, .61), variants=3),
})

# Summit. Warnings arc upward, lightning returns with a short multi-stroke
# crack. The long weather rumble leaves room for the next attack.
actor('storm_roc', {
    'hurt': cue(.49, .48, (caw, 301, .94), (rustle, .67, .58), (bolt, .81, .28), variants=3),
    'voice.caw': cue(.96, .56, (caw, 263, 1), (wing, .92, .39), variants=4, room=.76),
    'voice.scream': cue(1.51, .61, (caw, 367, .92), (roar, 107, .57), (air, 1.12, .61), variants=2, room=.91),
    'voice.inhale': cue(.82, .52, (lift, .97, .94), (whisper, .81, .56), (rustle, .83, .44)),
    'voice.snort': cue(.51, .47, (steam, .57, .76), (groan, 119, .68), (rush, .88, .84), variants=3),
    'voice.death': cue(3.41, .71, (caw, 227, .94), (wail, 163, .43), (thunder, .76, .67),
                       (wing, .63, .57, .31), (choir, 82.41, .41), room=1.43),
    'wing.flap': cue(.94, .52, (wing, .88, .95), (rustle, .68, .47), (air, .7, .53), variants=4),
    'wing.swoop': cue(1.13, .57, (lift, 1.46, .74, 0, .49), (wing, .67, .93, .27), (air, .98, .62), variants=3),
    'charge.bolt': cue(.79, .55, (draw, 184, .69), (bolt, 1.23, .64, .05), (lift, 1.24, .68)),
    'lightning.warn': cue(.52, .54, (chime, 659, .41), (lift, 1.74, .74), (bolt, 1.42, .6, .08), variants=2),
    'lightning.impact': cue(1.04, .67, (bolt, .88, .91), (weight, 1.14, .86), (thunder, 1.18, .75), variants=3, room=.52),
    'storm.thunder': cue(3.49, .46, (thunder, .76, .91), (bolt, .46, .48), (thunder, 1.11, .64, .38), variants=4, room=1.07),
    'thunderclap.impact': cue(1.89, .71, (bolt, .74, .82), (weight, .88, 1), (thunder, 1, .94), (wing, .76, .61), room=.87),
    'bite.impact_crack': cue(.39, .5, (wood, .83, .78), (chip, 1.18, .88), (tear, 1, .62), variants=3),
    'bite.impact_boom': cue(.69, .54, (weight, 1.13, .91), (wing, .81, .73), variants=2),
    'dive.impact': cue(1.38, .68, (weight, .91, .94), (wing, .77, .82), (rock, .79, .77), (debris, 1, .62), room=.68),
    'pounce.impact': cue(.79, .61, (weight, 1.17, .83), (grit, .89, .79), (wing, 1.17, .73), variants=2),
    'smash.impact': cue(1.13, .67, (rock, .67, .89), (weight, .96, .93), (bolt, .86, .57), (grit, .91, .67)),
    'spire_caw.hit': cue(.83, .54, (caw, 338, .77), (rift, 175, .56), (bolt, 1.21, .63), variants=2),
    'stampede.skid': cue(.81, .5, (slide, .95, .77), (grit, 1.14, .82), (rustle, .81, .64), variants=3),
    'stampede.step': cue(.36, .46, (rock, .91, .84), (weight, 1.24, .88), (grit, 1.32, .67), variants=4, room=.13),
    'stampede.windup': cue(.98, .55, (slide, .81, .69), (wing, .83, .74), (lift, .71, .78), (caw, 181, .47)),
    'tornado.catch': cue(.61, .54, (wing, .91, .83), (weight, 1.29, .79), (rustle, 1, .57)),
    'tornado.fling': cue(.78, .57, (rush, .81, .91), (wing, 1.47, .72), (lift, 1.84, .56)),
    'tornado.land': cue(.81, .59, (weight, 1.16, .89), (grit, 1.24, .79), (air, .91, .64)),
    'tornado.loop': cue(1.99, .4, (air, .78, .91), (air, 1.47, .64), (wing, .74, .51, .37),
                        variants=3, room=0, overlap=.29),
    'tornado.warn': cue(1.03, .56, (lift, 1.47, .84), (current, 123.47, .57), (wing, .79, .71)),
})

# Crypt. Brittle close foley for bones. Breath, high voices and a C/G
# resonance for the souls. The two warning loops repeat every five ticks.
actor('necromancer', {
    'step': cue(.54, .48, (bone, .63, .83), (weight, 1.09, .88), (grit, .93, .64), variants=4),
    'robe.step': cue(.38, .46, (rustle, .69, .87), (wood, .88, .66), (bone, 1.2, .32), variants=4),
    'hurt': cue(.47, .46, (bone, .86, .76), (groan, 97, .85), (whisper, .84, .41), variants=3),
    'death': cue(3.71, .71, (roar, 68, .76, 0, 1.74), (bone, .76, .71, .22), (weight, .86, .91, .36),
                 (debris, .82, .78, .37), (wail, 196, .63), (choir, 65.41, .52), room=1.47),
    'engage.call': cue(1.8, .6, (groan, 76, .79), (choir, 65.41, .74), (wood, .72, .68), room=.87),
    'voice.rattle': cue(.68, .51, (bone, .72, .86), (groan, 83, .6), (bone, 1.2, .48, .11), variants=3),
    'voice.growl': cue(.97, .54, (groan, 67, .86), (whisper, .81, .57), (bone, .68, .38), variants=3, room=.48),
    'voice.roar': cue(1.39, .57, (roar, 83, .93), (wail, 181, .37), (air, .8, .53), variants=2, room=.79),
    'voice.snarl': cue(.57, .53, (cry, 117, .89), (tear, .66, .51), (bone, .86, .43), variants=3),
    'swipe.swing': cue(.51, .52, (rush, .89, .94), (rustle, .76, .61), (bone, .78, .57), variants=3),
    'deflect.hit': cue(.48, .53, (bone, 1.23, .69), (iron, 492, .57), (sparks, 1.12, .61), variants=3),
    'stagger.hit': cue(.68, .56, (bone, .69, .91), (weight, 1.07, .83), (cry, 96, .47), variants=2),
    'blink.warn': cue(.43, .51, (whisper, 1.29, .77), (chime, 784, .44), (lift, 1.47, .79)),
    'shift.warn': cue(.59, .54, (whisper, .91, .81), (chime, 392, .53), (draw, 121, .71), room=.12),
    'teleport.depart': cue(.56, .49, (rush, 1.07, .84), (rift, 134, .72), (rustle, .66, .69), variants=2),
    'teleport.arrive': cue(.62, .53, (weight, 1.33, .78), (bone, .85, .71), (whisper, 1, .67), variants=2),
    'ambush.warn': cue(.64, .55, (bone, 1.16, .65), (lift, 1.21, .82), (chime, 587, .43)),
    'ambush.windup': cue(.91, .56, (groan, 91, .78), (draw, 131, .69), (slide, 1.11, .48)),
    'ambush.impact': cue(.93, .64, (weight, .96, .91), (rock, .81, .76), (bone, .64, .73), (flame, .94, .56)),
    'dive.sink': cue(.84, .56, (slide, .67, .86), (debris, 1.14, .77), (rift, 91, .53)),
    'dive.tunnel_loop': cue(.34, .36, (grit, .74, .87), (slide, .58, .81), (air, .69, .71), room=0, overlap=.09, variants=4),
    'dive.warn_loop': cue(.36, .39, (bone, .78, .83), (current, 131, .71), (grit, .92, .54), room=0, overlap=.1, variants=3),
    'dive.warn': cue(.63, .55, (wail, 201, .67), (lift, .93, .74), (chime, 523, .46)),
    'dive.impact_boom': cue(1.25, .61, (rock, .69, .78), (weight, .91, 1), (debris, .82, .81), room=.61),
    'dive.impact_emerge': cue(.91, .49, (bone, .71, .83), (roar, 87, .76), (wing, 1.16, .58)),
    'drain.windup': cue(1.49, .57, (heart, .87, .96), (heart, 1.09, .71, .69),
                        (current, 98, .59), (chime, 392, .34)),
    'drain.windup_inhale': cue(1.44, .41, (lift, .76, .83), (whisper, .88, .72), (draw, 91, .49)),
    'drain.end': cue(.75, .51, (groan, 81, .63), (rift, 97, .68), (steam, .72, .76)),
    'grab.hit': cue(.42, .55, (bone, .83, .87), (weight, 1.34, .82), (tear, .87, .65), variants=2),
    'grab.impact': cue(.96, .65, (rock, .77, .85), (weight, .89, 1), (bone, .73, .66), (grit, 1, .53)),
    'grab.miss': cue(.47, .47, (rush, 1.14, .96), (bone, 1.07, .64)),
    'hands.windup': cue(.87, .54, (bone, .88, .69), (draw, 116, .63), (whisper, 1.13, .72)),
    'hands.claw_impact': cue(.52, .46, (chip, .94, .81), (bone, 1.07, .71), (grit, 1.23, .63), variants=4),
    'hands.impact': cue(.71, .56, (weight, 1.17, .96), (grit, .84, .77), (rush, 1.13, .71), variants=3),
    'harvest.absorb': cue(.78, .49, (draw, 151, .77), (wail, 213, .49), (heart, 1.21, .74, .18), variants=2),
    'harvest.raise': cue(.89, .46, (grit, .91, .61), (lift, 1.19, .73), (whisper, 1.11, .64), variants=3),
    'harvest.scream_roar': cue(1.84, .52, (roar, 78, .94), (thunder, .71, .62), room=.71),
    'harvest.scream_shriek': cue(1.3, .34, (cry, 247, .77), (whisper, 1.27, .58), room=.92),
    'harvest.scream_wail': cue(2.1, .36, (wail, 164, .82), (choir, 98, .54), room=.98),
    'harvest.soul_destroyed': cue(.83, .51, (chime, 784, .41), (wail, 295, .68), (sparks, 1.23, .72), variants=3),
    'harvest.spot_warn': cue(.69, .48, (chime, 392, .57), (whisper, 1.18, .78), (lift, .92, .65), variants=2),
    'rain.impact_boom': cue(.77, .49, (weight, 1.15, .89), (flame, 1.09, .86), (chip, .99, .52), variants=3),
    'rain.impact_souls': cue(.87, .37, (cry, 229, .63), (whisper, 1.36, .71), (sparks, .97, .52), variants=3),
    'rain.launch': cue(1.22, .59, (wing, .91, .82), (wail, 196, .61), (flame, .84, .72), (lift, 1.4, .58)),
    'rush.bite': cue(.49, .57, (bone, .73, .83), (tear, 1.1, .74), (weight, 1.48, .79), variants=3),
    'rush.launch': cue(.74, .57, (wing, .91, .84), (bone, .71, .72), (weight, 1.17, .81)),
    'rush.step': cue(.27, .39, (rock, 1.12, .75), (bone, .77, .83), (grit, 1, .57), variants=4, room=.1),
    'rush.throw': cue(.59, .56, (rush, .81, .88), (tear, .79, .71), (groan, 91, .63)),
    'rush.windup_claws': cue(.86, .54, (slide, 1.19, .77), (bone, .78, .76), (lift, 1.23, .74)),
    'siege.begin_call': cue(2.27, .64, (bell, 131, .61), (groan, 69, .8), (choir, 65.41, .7), room=1.12),
    'siege.wave_call': cue(1.49, .57, (bell, 196, .57), (wail, 177, .62), (bone, .77, .57), room=.88, variants=2),
    'siege.perch_warn': cue(.86, .55, (chime, 523, .41), (draw, 98, .71), (air, 1.36, .72)),
    'siege.landing_warn': cue(.71, .54, (chime, 349, .44), (slide, .71, .67), (lift, .78, .87)),
    'siege.crash_impact': cue(1.72, .65, (rock, .62, .93), (weight, .84, 1), (debris, .78, .82), room=.91),
    'siege.crash_souls': cue(1.39, .43, (wail, 232, .76), (flame, 1.08, .72), (whisper, .94, .56), room=.78),
    'soul_bolt.double_marked': cue(.67, .53, (chime, 523, .58), (chime, 784, .47, .131), (whisper, 1.26, .69)),
    'soul_bolt.windup': cue(.76, .52, (draw, 154, .73), (whisper, .94, .69), (wood, .94, .63), variants=2),
    'soul_bolt.windup_kindle': cue(.56, .4, (flame, .86, .69), (sparks, 1.17, .73), variants=3),
    'soul_bolt.launch': cue(.59, .54, (rift, 159, .74), (rush, 1.31, .78), (bone, 1.21, .54), variants=3),
    'soul_bolt.impact': cue(.69, .56, (weight, 1.28, .89), (flame, 1.03, .73), (cry, 216, .44), variants=3),
    'frenzy.charge': cue(1.37, .56, (heart, .81, .86), (lift, .73, .72), (draw, 93, .71), (bone, .71, .64)),
    'frenzy.release_shriek': cue(1.89, .47, (wail, 294, .58), (bone, .87, .62), (thunder, .88, .81), room=.91),
})

# The King keeps his hall's G/D bells and link sizes. An isolated ring
# telegraphs the blade, running links the chain, a rising furnace the brand.
actor('pyre_king', {
    'hurt': cue(.51, .48, (iron, 196, .67), (rock, .74, .81), (flame, 1.32, .63), variants=3),
    'deflect': cue(.55, .49, (iron, 784, .77), (chain, 1.14, .59), (sparks, .89, .66), variants=3),
    'step': cue(.61, .53, (rock, .66, .83), (chain, .61, .47), (weight, 1, .83), variants=4),
    'death': cue(3.61, .68, (roar, 62, .91, 0, 2.08), (bell, 98, .59), (chain, .58, .68, .29),
                 (weight, .81, .91, .47), (choir, 49, .51), room=1.53),
    'extinguish': cue(2.38, .41, (steam, .51, .77), (flame, .61, .84), (sparks, .74, .43), room=.89),
    'awaken.roar': cue(1.91, .6, (roar, 67, .92), (thunder, .69, .66), (bell, 147, .42), room=1.16),
    'awaken.flare': cue(1.41, .46, (flame, .78, .89), (sparks, 1.13, .67), (wing, .76, .54)),
    'mark': cue(.67, .53, (iron, 588, .59), (flame, 1.24, .78), (sparks, 1.18, .72), variants=2),
    'ignite.roar': cue(1.52, .61, (roar, 82, .94), (flame, .87, .73), (chain, .74, .54), room=.81),
    'blade.warn': cue(.61, .55, (iron, 392, .79), (lift, 1.13, .73), (sparks, .89, .48), variants=3),
    'chain.warn': cue(.64, .56, (chain, .89, 1), (lift, .93, .69), (iron, 294, .33), variants=3),
    'brand.warn': cue(1.12, .58, (flame, .81, .74), (lift, .71, .81), (draw, 98, .57), (bell, 147, .41)),
    'arm.swing': cue(.57, .54, (rush, .76, .91), (chain, .63, .67), (wing, 1.24, .51), variants=3),
    'blade.swing': cue(.68, .58, (iron, 271, .58), (rush, .83, .94), (rush, 1.51, .63, .07), variants=3),
    'swing.fire': cue(.61, .37, (flame, 1.11, .85), (sparks, 1, .63), variants=3),
    'strike': cue(.71, .63, (iron, 182, .54), (rock, .74, .89), (weight, 1.08, .93), (sparks, .86, .57), variants=3),
    'carry.hit': cue(.56, .54, (weight, 1.27, .86), (chain, .73, .73), (rock, .97, .69), variants=2),
    'royal_cut.land': cue(1.2, .66, (weight, .92, .94), (iron, 147, .53), (rock, .71, .91),
                          (flame, .96, .63), (debris, .92, .64, .11), room=.71),
    'cast.throw': cue(.93, .61, (iron, 329, .54), (rush, .78, .91), (chain, .84, .75), (flame, .94, .61)),
    'cast.embed': cue(1.32, .66, (iron, 196, .72), (rock, .67, .87), (weight, .91, .91), (grit, .88, .54), room=.83),
    'cast.return': cue(.96, .58, (lift, 1.04, .81), (chain, 1.1, .73), (iron, 392, .47, .34), (rush, .91, .69, .43)),
    'brand.strike': cue(1.07, .68, (rock, .66, .87), (weight, .87, .97), (iron, 147, .5), (flame, .89, .72), room=.73),
    'brand.loop': cue(.57, .41, (flame, .79, .88), (air, .94, .59), (sparks, .76, .37, .09), room=0, overlap=.17, variants=3),
    'brand.quench': cue(.76, .5, (steam, .71, .88), (iron, 284, .41), (sparks, .89, .51)),
    'brand.burst': cue(1.2, .64, (weight, .94, .93), (thunder, 1, .76), (bolt, .77, .58), room=.63),
    'brand.flare': cue(.96, .46, (flame, .93, .91), (wing, .92, .67), (sparks, 1.24, .58)),
    'zip.throw': cue(.61, .56, (rush, 1.17, .91), (chain, 1.12, .77), (iron, 438, .37)),
    'zip.snap': cue(.49, .58, (chain, .86, .86), (iron, 247, .56), (weight, 1.48, .73)),
    'lunge.launch': cue(.72, .59, (wing, .73, .92), (rock, .87, .67), (flame, 1, .69)),
    'haul.throw': cue(.97, .61, (chain, .74, .91), (wing, .84, .76), (iron, 221, .43)),
    'hook.throw': cue(.73, .58, (chain, 1, .86), (rush, .96, .91), (iron, 552, .34), variants=2),
    'chain.catch': cue(.57, .57, (chain, .86, .87), (iron, 311, .54), (rock, 1.13, .76), variants=2),
    'drag.rattle': cue(.38, .39, (chain, 1.09, .87), (slide, 1.13, .59), variants=4, room=.14),
    'drag_down.slam': cue(1.38, .68, (weight, .81, .96), (rock, .61, .89), (chain, .64, .74), (debris, .84, .72), room=.79),
    'unbound.snap': cue(1.24, .59, (chain, .72, .87), (iron, 294, .62), (bolt, .76, .74), (weight, 1.12, .86)),
    'unbound.roar': cue(2.23, .61, (roar, 71, .97), (choir, 49, .53), (thunder, .91, .62), room=1.19),
    'unbound.blast': cue(1.61, .64, (weight, .89, .94), (flame, .76, .92), (debris, .88, .61), (bell, 98, .42), room=.84),
    'floor.ignite': cue(.68, .44, (rush, .87, .73), (flame, 1.09, .91), (sparks, 1.28, .57), variants=3),
})
