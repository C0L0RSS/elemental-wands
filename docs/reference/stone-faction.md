# The Stone congregation

The congregation asked the Stone shard to let them endure. Among the ruins of the
Fractured Guardian's churches they still stand in prayer. The little hermit crabs
who once called them to service are delighted to see visitors. They have no idea
what their welcome sets in motion.

## The Bellback

A Bellback scuttles sideways on stone legs with a cracked bronze bell for a shell.
It approaches a visible visitor, stops a few steps away and rings once. Its chime
makes small gold ripples. It never attacks, hurts or pushes the visitor.

The crab remembers its home across saves. Its approach ends when the visitor leaves
the grounds, disappears from view or stays out of reach too long. A group gets one
greeting. Everyone must leave the wider area for a while before another visit.
A chime already in motion finishes where the crab stopped. See `StoneFactionRules`
for distances and timings.

Player hits ring the bell immediately and interrupt any greeting. The crab pulls
inside and emerges on its own. Tapping the closed shell can ring it again without
forcing it open. The crab takes no gameplay damage, drops no loot and awards no
experience. Administrative removal and void cleanup still work.

## The petrified congregation

Each Petrified Parishioner holds a pose in prayer, supplication or grief. You can
walk past it. A hit or a nearby bell wakes it. Stone flakes away as the eyes light
up. It hunts the visitor or bell ringer if still nearby and vulnerable, otherwise
it looks for another nearby player. It raises its clasped hands for one heavy blow,
checking sight again when the hands come down. The blow leaves terrain intact.
After half a minute without a target it settles into a fresh pose.

The entity keeps the `stone_zombie` save ID. Old Stone Zombies load awake.
New statues save their facing and pose.

## Church grounds and bells

Bellbacks spawn naturally only on ruined Guardian church grounds. The church
gradually attracts both crabs and statues, even in daylight, in unlit spots out
of sight. Away from churches a lone statue can appear as a rare monster spawn
in a dark part of the Overworld.

Both mobs follow Minecraft's normal distance-based despawning. The church checks
nearby loaded chunks and limits how many it adds. A still statue keeps movement
and targeting disabled and checks for restoration only when disturbed.

A greeting and a hit on the shell carry equally far. Placed Minecraft bells and
cracked bells have a slightly shorter reach. Both can wake a statue through a wall.
The cracked bell sits on its rim and plays two notes by hand or on a redstone pulse.

Victory stops local spawns. Awakened parishioners kneel and the bells can no longer
wake statues on restored ground. The crabs still welcome visitors. One of the two
sanctuary chests contains a cracked bell to take home.

## Art and checks

`art/stone_faction/build_art.py` generates the creatures, their spawn eggs, the
bell model, textures and `StoneFactionClips`. Use `--install` to export, `--check`
to compare and `--preview` for local pose sheets. The rigs use GeckoLib's X mirror.
Crust bones disappear during waking and a glow mask reveals the eyes.

The build runs `checkStoneFaction`. The [hosted test](testing.md#selecting-a-fixture)
checks biome spawn lists, church population limits and distance-based despawning
alongside the visitor encounter and restoration in a disposable world.
