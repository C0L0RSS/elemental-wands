# Greed on mobs

Greed is the black ink the [First Wizard](first-wizard.md) is made of, loose in the world.
It infects ordinary mobs at three levels: **touched**, **covered** and **taken**. See
the [lore](../ROADMAP.md#lore) for its origin. Exact chances, timings and damage are in `greed/GreedRules`,
the one place every number lives; `GreedContractTest` (`./gradlew checkGreed`, part of the
build) checks them.

## Who carries it

- Any mob that walks paths over land: a path-aware mob that is not a water creature.
- Never players, bosses (dragon, wither, elder guardian, warden), the mod's own entities,
  tamed pets (horses, donkeys and llamas included), or mobs whose way of moving greed's behaviour cannot drive (bees, parrots,
  allays, vexes, blazes, breezes, ghasts, phantoms, bats, shulkers, golems, the creaking).
  The list is in `GreedRules.canCarry`. An infected mob that is tamed afterwards is let go
  of within a second. When greed leaves, the living mob returns its hoard at its feet.
- **Brain-driven mobs only ever get touched.** Villagers, piglins, goats, frogs and the
  like move by a brain rather than goals; greed's goals would fight it for the legs. Their
  greed works through trading and the items they walk over.

The level is saved with the mob, kept through a conversion (a zombie that drowns, a
villager struck by lightning) and shared with every client that tracks the mob. It lives in
the attachment `GreedContent.LEVEL`. The transient `GreedContent.BITE` tells clients
whether the mob is charging or has snapped, with the tick that phase began.

## How a mob catches it

Each mob that spawns **naturally or with its chunk** rolls once, as its spawn setup ends
(`mixin/GreedSpawnMixin`). Spawners, breeding, eggs, commands, patrols, raids and boss waves
never roll. Greed does not spread from mob to mob.

The chances rise with the boss wins (`world/BossTrail.wins`) of the nearest player within
128 blocks, and stay low: each level is roughly ten times rarer than the one below. Before
any boss a touched mob is a find a night or two apart and a taken one a story; after all four
trail bosses the world is visibly more infected but a covered mob is still an event. The
intended feel is written beside the numbers in `GreedRules`.

Chunk generation may run off the server thread, so the roll reads a once-a-second snapshot of
the players and leaves its result as a command tag on the new mob; the tag becomes the saved
level, on the server thread, when the mob enters the world (`greed/GreedSpread`).

## Touched

Mostly harmless and a little funny. A touched mob is never more dangerous than its kind.

- **Drawn to loot.** It walks to loose items within about ten blocks, aiming for the
  block with the drop so it can reach even the far edge. It keeps up to nine stacks.
  The Wizard's Wand is safe. A brain-driven mob takes only what it walks over.
- **Nothing a player owned can be lost.** The moment a mob takes anything it is made
  persistent, so it never despawns. It drops everything it took when it dies (whatever the
  `doMobLoot` rule), and anything that removes it for good without a death (peaceful
  difficulty, a discard) spills its hoard where it stood. A conversion carries the hoard to
  the new body. Unloading with its chunk or changing dimension keeps it.
- **Bribes.** A mob that takes an item a player threw leaves that player alone for a minute:
  it has been paid. A touched skeleton or spider can be bought off with a stack of dirt.
- **Creeper:** will not explode on its own (flint and steel still lights it) and will not
  pick a fight. It trails the nearest player at a polite distance, waiting for them to drop
  something, and grabs it.
- **Zombie:** will not fight. It snatches loot and, with something in hand, runs from any
  player who comes close.
- **Villager and wandering trader:** every trade costs half as much again (at least one
  more). Villagers still apply their usual discounts on top and clear it all when the trade
  closes, so the markup lasts only while the greed does.
- **Sheep:** will not be sheared. It refuses with a low bleat; dispensers still shear it.
- **Pig:** follows anyone holding gold (anything piglins love) or a shard, as well as carrots.
- **Chicken:** nothing of its own; with greed's pull to loot it picks up its own eggs.

## Covered

The mob goes wild, whatever its kind: it hunts players, runs faster, swerves and hops on the
way in, and bites somewhat harder than its kind (a mob with no attack of its own, such as a
cow, bites as if it had a small one). A covered creeper charges and bites rather than
exploding. Covered mobs do not hoard.

## Taken

A Taken mob grows three slow-moving tentacles on its back. They are cosmetic.
Its head opens wider and its bite hits harder than a Covered mob’s. It needs more time between bites.

## Dodging a bite

The open mouth is the warning. Covered and Taken mobs run with their jaws open
and snap as soon as they reach their target. Dodge during the approach, break
line of sight or get behind the mob. If the chase starts within reach, a ready
mob can bite immediately.

`GreedGoals.WildCharge` steers toward one target. After movement, `GreedMobs`
checks for contact every server tick. The target must still be visible, in front
and in reach. The bite uses the gap between the two hitboxes, including corners.
The snap and damage happen together.

After each bite the mob pauses briefly, reopens its jaws and chases the same
player while its cooldown finishes. It slows near the player and stops within
biting distance. If the player backs away, the mob follows. As soon as the
bite is ready and the player is in reach, the mob snaps again. This repeats
as long as the mob has a target.
`GreedRules.Bite` sets the opening speed, reach, recovery and cooldown.

## Drops

With mob loot enabled, killing an infected mob gives a player a chance at a bonus shard.
The chances are 5% for Touched, 20% for Covered and 60% for Taken. After a successful roll,
that player waits an hour of play for another Greed shard (`GreedRules.SHARD_REST_TICKS`).
The timer resets on server restart and leaves [other encounters](shards.md#finding-shards)
alone. A hoard always drops, however the mob died.

The [shard](shards.md) attracts touched pigs when held. Spend it on a cast or at a
[counting house](counting-house.md). Its sprite comes from
`tools/prepare_shard_texture.py`.

## The look

`GreedRenderStateMixin` reads the synchronized level and bite phase. `client/GreedClient`
draws a model layer on visible infected creatures within 96 blocks. `GreedInk` uses the
posed head, torso and limbs. `GreedPixels` paints in model pixels, with the host's
lighting and hurt flash. The markings leave the underlying mob texture intact.

- **Touched** mobs have a short ink streak, a mark on the brow and a raised violet knot.
- **Covered** mobs have dark patches down the flanks and limbs and raised growths.
- **Taken** mobs have deeper ink coverage and three jointed tendrils rooted in the back.
  Each sways slowly even during a bite. There is no ground pool.

Covered and Taken mobs keep their normal head shape until they start chasing.
As they run, the face splits below the eyes. The crown lifts and the chin drops to expose
the dark palate and teeth. The head snaps shut on the hit tick and settles back into
place. Touched mobs never open this way.

`GreedHeadMixin` draws the split in the posed model’s own texture pass. `GreedHead`
cuts the head cuboids and their texture coordinates along the same row, including
projecting snouts. The ink follows both halves. Models without a usable `head` or
`real_head` keep their normal pose and any supported body markings.

## Operator commands

`/ew greed set <none|touched|covered|taken>` sets the level of the mob you are looking at
(within 32 blocks, not through walls); a brain-driven mob stops at touched, and a mob that
cannot carry greed is refused. `/ew greed get` reports a mob's level, hoard size and how far
it can go. Owned by `command/GreedCommands`.

## Verification

- `GreedContractTest` checks the chances by boss wins, who can carry greed, what each level
  changes, the shard chances, the markup, and both bites' timing, reach, aim and approach speed.
- `GreedSmoke` (hosted: `-PfixtureMain=com.anton.elementalwands.greed.GreedSmoke
  -PfixtureReceipt=GREED`, see [testing](testing.md#server-fixtures-on-a-machine-with-no-accepted-eula))
  plays the touched, covered and taken behaviour against a simulated player. It checks a
  drop on the edge of a block, persistence after pickup, the return of a tamed
  horse’s hoard, open jaws before contact, damage on the first tick in reach,
  a second bite after the player retreats, cooldowns and a barrier of iron bars.
  It saves the three levels on six mobs, cow and
  zombie bite sequences, and open bites on a creeper, spider, sheep and pig to
  `build/integrated-fixture-host/screenshots/greed/`.
