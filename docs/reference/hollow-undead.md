# Hollow undead

Three skeletal night mobs that also form the Hollow Necromancer's siege waves, and
the [Mourner](#the-mourner), which calls them out of the ground. Around Hollow
graveyards the family is common: see [faction grounds](#faction-grounds).
Code lives in `entity/undead/`; the Necromancer's binding rules are in
[Necromancer combat](necromancer-combat.md).

| Mob | Role | Health / damage | Night spawn (weight, group) | Drops |
| --- | --- | --- | --- | --- |
| Hollow Crawler | Legless fodder; drags itself along, rears and rakes with a claw | 14 / 3 | 45, 2–4 | Rotten flesh 0–2, bone 0–1 |
| Risen Archer | Holds at about 12 blocks and fires a real arrow | 18 / arrow | 25, 1–2 | Bone 0–2, arrow 0–2 |
| Hunched Brute | Rare heavy with a spiked maul; a charging slam: strides in heaving it overhead, then bounds and slams | 40 / 10, armor 4 | 8, 1 | Bone 1–3, iron nugget 0–3, rare iron ingot |
| Mourner | Kneels at a grave; if it sees you it howls up a horde, then shoves | 24 / 3 and a throw | 2, 1 (open sky only) | Bone 0–2, lily of the valley (half the time) |

Drops scale with Looting. Wild mobs give normal experience (the brute gives 10).

## Spawning and daylight

They join the Overworld monster pool wherever vanilla zombies spawn, under the
standard darkness rule, so they share the monster cap rather than adding to it.
Like zombies, that includes dark caves. Wild bodies burn in daylight; Necromancer-bound
bodies do not. All three are tagged `#minecraft:undead` and `#minecraft:skeletons`
(Smite, inverted healing/harm, wolves).

## Clips and combat timing

Each mob has `idle`, `walk`, `rise`, `attack` and `death` clips. A rise plays when a
body spawns (except chunk generation) or rises in a Necromancer siege wave: it claws
its way out of the ground and ends standing in its idle pose. The body
stands on the floor and cannot act until the clip ends. Goal controls are disabled
rather than NoAI, so a body saved mid-rise reloads active.

The attack goal chases, then plants and plays the attack clip. The effect lands on
the clip's hit frame, taken from `HollowUndeadClips`:

- Crawler: tick 12, when the rake meets the target, with a small hop forward (tick 9).
  The clip shoves off into the hop and its claws rake back through the dirt while the
  hop slides the body, so they stay put.
- Archer: tick 52, when the string releases. At rest and on the move, the Archer
  carries the bow facing forward beside its left hip. The bow arm turns as the
  body brings its left shoulder forward. The Archer pulls an arrow from the
  quiver and extends its bow arm with a slight bend at the elbow as it draws
  to the jaw. The held arrow disappears as the server spawns the projectile
  at the bow hand. The Archer turns back to face its target as the bow lowers
  between ticks 60 and 70.
- Brute: tick 28 (1.4 s), a charging slam that starts within 4.5 blocks of its target.
  It stomps in on two strides while heaving the maul overhead and turning to track the
  target (ticks 0–15, about 1.2 blocks), crouches and commits on tick 15, then bounds and
  lands on tick 25 with the maul coming down. The bound is stretched or shortened (up to
  3 blocks) so the maul head lands where the target stood at the commit, so a late
  sidestep or step back beats it; the strides never carry the maul head past the target.
  The blow passes the hit point on tick 28 and buries the maul head in the ground just
  after. It stays hunched over the maul, its opening, and can act again on tick 55.
  Everything near the maul head is hit. The clip's travel is stripped at install and
  exported per tick (`BRUTE_CARRY`), which the server replays, so the feet stay planted.
  It only starts the slam with floor under the way (at most a one-block drop) and room
  for its body (a normal step up); otherwise it keeps walking. A hit, push or spell that
  moves it during the charge knocks it out of the charge, and the maul comes down
  wherever it ends up.

The death clip holds the corpse until it settles, instead of vanilla's one-second
sideways tip: the crawler scrabbles and goes limp, the archer crumples and drops its bow,
the brute falls forward like a tree. Hurt feedback is the standard red flash.

Bodies the Necromancer raises in a siege are quickened (a speed modifier added when
they are bound): crawlers +68% (about 4.4 blocks a second), brutes +15%, archers +10%.
The walk still plays at travel speed, inside the playback clamp; a siege crawler's crawl
runs at about 2.9x.

Walk clips are authored at about chase speed (crawler 1.5, archer 1.8, brute
1.67 blocks/s; `*_STRIDE` in `HollowUndeadClips`). The controller plays the walk at
travel speed divided by that stride, clamped to 0.2–3×. A wander plays at about 0.65×,
so planted feet and claws stay put at both speeds. It accumulates time per frame, so
speed changes never make the pose jump.

## The Mourner

The Mourner is a hooded skeleton kneeling at a grave with a lily of the valley.
`MournerEntity` owns its behaviour. `MournerRules` holds the rules the contract checks.

**Where it kneels.** When it spawns it looks within 6 blocks for a free grave (one of
the Hollow graveyard's marker stones with open ground two blocks in front of it) and
kneels there facing the stone, with its back to the path; with no grave it kneels where
it spawned, facing the way it was turned. It remembers that spot as its home. Mourners
are found kneeling at graves in Hollow graveyards, through the graveyard's
[faction ground](#faction-grounds), and rarely alone at night under the open sky
anywhere zombies spawn (weight 2 against the crawler's 45).

**What it notices.** Only sight: a player within 12 blocks (6 above or below), in a cone
60° either side of where it faces, in line of sight, not invisible and not in creative
or spectator. It looks every 4 ticks while kneeling. Behind its shoulders it is blind
and it does not hear, so a careful player can walk up behind it. A hit also wakes it,
and it turns on whoever hit it.

**The howl.** On noticing it rises from its knees (1.5 s), then howls: it draws breath,
throws its head back and spreads its arms. The windup lasts 2 s (`HOWL_RELEASE`,
tick 40). Two trails of soul fire spiral up to its throat as the horde is called.
The white flower in its hand matches the lily stitched on the back of its shroud.
The sounds are vanilla ghast warning (pitch 0.5) for the windup and a ghast scream (pitch
0.55) with a soul escape at the release. When the windup completes, the horde rises.
It howls only at a player: a golem or wolf that hits it gets a fight and no horde.

**Stopping the howl.** Kill the Mourner before the soul fire reaches its throat.
A nonlethal opening hit alerts it, even from behind. Heavy hits and spell staggers
during the windup leave the call running. Saving during the windup preserves the
elapsed ticks. Killing the Mourner after release leaves the summoned horde in play.

**The horde.** 3 bodies, plus 2 for each other player within 24 blocks, at most 8. Each
body is a brute 8% of the time (at most one per horde), an archer 30%, otherwise a
crawler. They claw out of the ground 2.5–7 blocks around it with the family's rise clip,
facing the player it saw, and go straight for that player. Walls and torches keep them
out as they keep other monsters out: a body rises only where the Mourner has a clear line
to the spot, never inside a lit building or overlapping a living creature. None rise
at all with `doMobSpawning` off.
Bodies that answered a howl
drop nothing and give no experience (`HollowUndeadEntity.isAnswered`, saved with the
body), so the horde cannot be farmed. It cannot howl again for 5 minutes after it
starts a howl, whether or not the howl completed; until then, noticing a player makes
it rise and fight without howling.

**After the howl.** It is a weak fighter: within 1.2 blocks it plants and shoves with
both palms (clip tick 13 of 30): 3 damage and a strong throw back and up, with a white
ring of air thrown from its palms and a breeze wind burst. With no target for 2 seconds
it walks back to its grave (20 s at most, else it adopts the spot it reached), kneels down
and mourns again. A body pushed more than 1.5 blocks from its grave while
kneeling gets up. It reloads standing if it was saved mid-fight.

**Daylight.** Mourners are night creatures like the rest of the family: they burn in
daylight, the howl only happens where one survives (at night or in shade), and the
horde burns too. Nothing about the howl is exempt from the sun.

**Poses.** `HollowJoints` adds knee, elbow and jaw pivots to the skeleton layer
baked for `MournerRenderer`. It preserves the skeleton's skin and leaves other mobs
alone. The Mourner folds its shins under its robe and bows over the lily in a
six-second loop. As it rises, one knee leads. It draws its hands in, then throws its
arms wide. Blue light fills its eyes and its jaw opens fully as the horde rises.
`MournerPose` samples the server's pose start time for the rise, howl and shove.
A saved windup resumes from its elapsed time, even for a client joining mid-howl.
While kneeling its hitbox is 0.8 × 1.25 and it cannot be pushed.

## Assets

`HollowSkeleton` uses the baked `EntityModelLayers.SKELETON` and the current
Minecraft skeleton skin. `HollowJoints` splits the native parts for the animated
knees, elbows and jaw. Its pieces and the Archer's bow are `FacedCuboid`s, which draw
their own faces: Sodium ignores faces edited after a `Cuboid` is made and drew them as
see-through static. Check changes to them [with Sodium loaded](testing.md#with-sodium). `HollowUndeadRenderer` poses them on the existing GeckoLib
tracks. Only the Brute's club still uses the original prop mesh. `HollowAttire`
adds grave moss, a scarf and quiver or a shoulder plate and bracers. Run
`art/hollow_necromancer/undead/build_hollow_attire.py --check` to verify the
clothing. The Crawler, Archer and Brute share the Mourner's blue eye glow
from the shroud texture. Their eyes fade as they die. The Mourner's eyes
brighten during its howl.

`HollowArcherItems` uses Minecraft's bow sprite and `EntityModelLayers.ARROW`.
The bow expects the vanilla diagonal sprite layout. The string halves follow
the animated center through the draw and rebound. The arrow uses the clip's
visibility and orientation from pickup through release. The Archer renderer
uses the server's facing angle so the torso turns with the wrist even when
the Archer is standing still.

`art/hollow_necromancer/undead/build_runtime.py` installs the animation rigs,
equipment and timing data. GeckoLib mirrors X on geometry and positions and swaps each face's U;
the exporter pre-mirrors both so the game draws exactly what the review viewer showed.
`--check` re-proves that by comparing every textured quad across sampled poses of
every clip. The same script removes walk root drift and generates the timing and
socket constants in `HollowUndeadClips.java`.

The Mourner uses `EntityModelLayers.SKELETON`, `SkeletonEntityModel` and Minecraft's
skeleton texture. Its flower is the normal lily item rendered in its left hand.
`art/hollow_necromancer/undead/build_mourner.py` generates the shroud atlas,
including swatches for the mouth and glowing eyes. Run it with `--check` to verify the atlas.
`MournerClips` holds the timings shared with the server.

## Faction grounds

`world/FactionGrounds` makes a boss's faction common around that boss's entrance. A
faction registers one `Ground` per mob: a structure path, the mob, a radius, a cap
alive inside it, a weight, whether it is night-only, and a `when` test that says whether
the site is still a ground. The mob's own thin spawning elsewhere is unchanged. The pure
rules are in `world/FactionGroundRules`.

Every 2 seconds each player's surroundings are visited (staggered by player, at most 4
players a tick). Loaded structure starts near the player whose path names a ground are
found the way `LandmarkEntrances` finds landmarks; a ground counts while the player is
within its radius plus 32 blocks of the structure's centre. Each such structure has a
50% chance of one spawn per visit, for one ground chosen by weight among those still
open and below their cap (mobs of that type alive within the radius count, whoever
spawned them). The spot is a random point within the radius on the mob's own spawn
surface, with room for its body and no fluid, at least 24 blocks from every player,
outside every player's line of sight within 64 blocks, not in a lit building (under a
roof with any block light), not in torch light under the sky either, and dark by the
monster rule for a night-only ground. Up to
4 spots are tried. Nothing spawns on peaceful, with `doMobSpawning` off, or while 40
monsters are already within 48 blocks of the visiting player. Spawned mobs are tagged
`elementalwands.faction_ground` and initialised as natural spawns, so Hollow bodies rise
out of the ground (out of sight) and Mourners settle at a grave.

When a site's `when` turns false, its tagged mobs that are not fighting a player are
released: a puff of souls and they are gone, at most 3 per ground per visit.

The Hollow graveyard (`hollow_graveyard`) is the Hollow faction's ground, radius 36,
night only, while its Necromancer is unbeaten (`HollowCryptManager.wonNear`: no won
crypt site within 48 blocks):

| Mob | Cap | Weight |
| --- | --- | --- |
| Mourner | 2 | 2 |
| Hollow Crawler | 6 | 6 |
| Risen Archer | 3 | 3 |
| Hunched Brute | 1 | 1 |

Once that graveyard's Necromancer is beaten the graveyard stops being a ground and its
followers are released.
