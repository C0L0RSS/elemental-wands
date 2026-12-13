"""Relics, ritual spaces, temporary blocks and the wand journal."""
from instruments import (air, bell, bone, chain, chime, chip, choir, current, debris,
                         draw, flame, grit, ink, iron, lift, rock, rush, rustle, slide,
                         sparks, tear, thunder, wail, weight, whisper, wood)
from score import cue, path

EVENTS = {
    'ui.wand.select': cue(.14, .39, (wood, 1.37, .88), (rustle, 1.28, .57), variants=3, room=0),
    'ui.wand.page': cue(.32, .41, (rustle, 1.21, .91), (rush, 1.87, .64), (wood, .93, .41, .122), variants=3, room=0),
    'ui.wand.confirm': cue(.39, .43, (wood, .96, .83), (chime, 587, .35), (rustle, 1, .49), room=.11),
    'ui.wand.bearing': cue(.18, .62, (wood, .94, .81), (chime, 440, .32), (chip, 1.23, .26), room=.07),
    'ui.wand.level_up': cue(1.42, .54, (wood, .87, .58), (chime, 440, .54), (chime, 659, .43, .105),
                            (chime, 880, .37, .21), (chime, 1109, .25, .37), (air, 1.28, .52), room=.61),
    'world.church.offering_chime': cue(1.16, .57, (chime, 587, .68), (chime, 880, .43, .1), (rock, 1.07, .51), room=.91),
    'world.church.offering_resonate': cue(1.96, .49, (choir, 73.42, .74), (bell, 220, .58), (air, 1, .69), room=.94),
    'world.church.restored_bell': cue(4.73, .67, (bell, 146.83, .94), (weight, 1.06, .57, 0, .82),
                                      (choir, 73.42, .51), (chain, .87, .26, 0, .76), room=1.78),
    'world.guardian_arena.ritual_charge': cue(2.21, .57, (slide, .64, .71), (draw, 110, .71), (choir, 73.42, .57),
                                              (lift, .83, .79), room=.77),
    'world.guardian_arena.ritual_activate': cue(2.04, .68, (rock, .69, .91), (weight, .88, .93), (bell, 146.83, .59),
                                                (debris, .94, .51), room=1.09),
    'world.crypt.ritual_rumble': cue(2.19, .59, (thunder, .78, .92), (slide, .57, .73), (bell, 131, .44), room=.97),
    'world.crypt.ritual_souls': cue(2.48, .45, (wail, 196, .71), (whisper, .93, .73), (choir, 65.41, .63), room=.98),
    'world.storm_aerie.toll_strike': cue(1.91, .67, (iron, 165, .73), (weight, .91, 1), (chain, .63, .49, 0, .71),
                                         (thunder, .9, .49), room=.95),
    'world.storm_aerie.toll_resonate': cue(4.68, .53, (bell, 164.81, 1), (choir, 82.41, .54), (air, .74, .73), room=1.47),
    'world.pyre_gate.ignite': cue(1.89, .62, (chain, .71, .76), (flame, .91, .92), (iron, 196, .44),
                                  (sparks, 1.12, .57), room=.87),
    'world.pyre_gate.open': cue(2.42, .69, (weight, .83, .97), (bell, 98, .56), (flame, .84, .83),
                                (slide, .49, .68), room=1.18),
    'world.pyre_gate.veil': cue(1.47, .32, (flame, .73, .88), (current, 98, .43), (sparks, .77, .38), variants=3),
    'world.pyre_hall.embers': cue(1.07, .27, (flame, 1.03, .81), (sparks, .93, .58), variants=4, room=.13),
}

# Dry contacts stay small. The step uses less of the resonant material to
# avoid playing a bell on every stride over a runed floor.
for name, contact, pitch, texture, speed in [
    ('rune', rock, .98, chip, .88), ('stone', rock, .83, grit, .91), ('ash', grit, .78, sparks, .67),
    ('iron', iron, 327, chain, .91), ('bronze', iron, 213, chip, 1.09), ('bloom', rustle, 1.09, ink, 1.27),
    ('bark', wood, .88, tear, .94), ('cloud', air, 1.31, rustle, .88), ('bone', bone, 1.14, grit, 1.26),
]:
    prefix = 'block.' + name + '.'
    EVENTS[prefix + 'step'] = cue(.24, .49, (contact, pitch, .49), (texture, speed, .51),
                                  (weight, 2.1, .59), room=0, variants=4)
    EVENTS[prefix + 'fall'] = cue(.37, .51, (weight, 1.62, .84), (contact, pitch * .81, .71),
                                  (texture, speed, .64, .032), room=.11, variants=2)
    EVENTS[prefix + 'hit'] = cue(.16, .41, (contact, pitch * 1.21, .78), (texture, speed * 1.21, .55),
                                 room=0, variants=3)
    EVENTS[prefix + 'break'] = cue(.47, .56, (texture, speed, .79), (contact, pitch, .83),
                                   (texture, speed * .74, .69, .057), room=.12, variants=3)
    EVENTS[prefix + 'place'] = cue(.29, .51, (contact, pitch, .81), (weight, 1.71, .68),
                                   (texture, speed * 1.19, .54, .041), room=.09, variants=2)

SOUNDS = {path(k): v for k, v in EVENTS.items()}
