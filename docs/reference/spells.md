# Elemental spells

Use this guide for intent and ownership. Read the current handler/rules classes
for exact tuning; archived reports record values at their original release.
Java paths below are relative to `src/main/java/com/anton/elementalwands/`.

## Shared rules

The twelve additional techniques each cost 500 Flux and use a fresh button
press. All follow the existing five-slot rules. `TrickCombat` checks eligibility,
updates temporary HUD prompts and resolves contact with enemy Powder Trails
and airborne Hot Potato passes along participating spells' paths. Damage, cover,
party protection and recasts are resolved on the server.

`UniversalWandItem` dispatches affinity behavior to `item/*AbilityHandler`.
`data/WandSpells` owns stable spell IDs; category names do not identify slots.
`util/WandLoadouts`, `AbstractWandItem`, `SpellCombat`, and `party/WandAllies`
provide validation, cooldown/charge, attributed damage/XP, and allied protection.
Preserve all four when adding a spell. See [progression](progression-and-controls.md).

Gale Daggers, Faultline, Gravity Well's collapse, flower seeds and damaging
techniques in this expansion have independent hits. Their damage types use
both `minecraft:bypasses_cooldown` and
`elementalwands:no_hurt_window`. `SpellCombat` restores the previous hurt timer
and damage amount, and bosses leave their per-attacker records alone. A primary
can land immediately before or after those hits. Ordinary attacks still share
their usual protection. Armor, shields, encounter rules and allies still apply.

Use a [shard](shards.md) to make one attack spell larger and double its base
damage, including in PvP. The [spell table](shards.md#boosted-spells) explains
which press takes the power. A [wild-magic spring](wild-springs.md) increases
the ultimate charge from successful hits while the caster stands within its reach.

### Protecting blocks from spells

In **Game Rules → Elemental Wands**, enable **Protect blocks from all spells**
when creating a world. In an existing world, an operator can run
`/gamerule ewProtectBlocks true` or use the server console without the slash.
The change applies immediately to everyone, including spells in flight, and
saves with the world. Use `/gamerule ewProtectBlocks false` to return to the
individual settings. All five rules default to `false`.

To protect blocks from just one spell, leave the global rule off and run
the corresponding command. Omit the final value to check any rule.

| Command | What changes |
| --- | --- |
| `/gamerule ewProtectBlocksFromHollowPurple true` | The orb passes through walls and hits targets on the other side without digging a tunnel. |
| `/gamerule ewProtectBlocksFromMeteor true` | The blast leaves no crater. Damage, cover, knockback and temporary flames still apply. |
| `/gamerule ewProtectBlocksFromJuggernaut true` | The charge still stops on impact and hits enemies. The wall stays intact. |
| `/gamerule ewProtectBlocksFromPowderTrail true` | The fuse burns enemies and lights Flashover but leaves TNT in place. TNT already lit by the trail cannot break more blocks. |

`util/SpellBlockProtection` gates destruction by wand spells. With global protection
on, temporary Pyre coals cannot be mined while they cover a block. Once the coals
cool, the original block can be mined normally. Other temporary spell blocks still
restore as usual. Ordinary TNT, mining and the spell contacts below keep their own rules.
Turning protection off preserves existing
permissions, arena protections and vanilla game rules.

### Interacting with the world

- Fireball and the traveling Dragon's Pyre can light dry campfires, candles and
  candle cakes. Flashover checks its anchor. Flamethrower reaches campfires with
  its cone and candles along the center. Meteor checks the point of impact.
- Sky Shear, Gale Daggers and Boomerang Blade can blow out exposed fire,
  campfires and candles. Cloud Nine drizzles onto exposed flames and farmland.
- Those three Wind blades, Gathered Mass and Skipping Stone can ring a bell on
  contact. Either kind of bell can [wake the congregation](stone-faction.md).
  A fan hitting it together produces one double note.
- A player's Seed can fertilize wheat, carrots, potatoes, beets, cocoa and
  sweet berry bushes. Flowers' shots skip crops. Full Bloom tends a limited
  number of crops as its wave reaches them. The usual growth action determines
  how far each crop advances.

`util/VanillaSpellReactions` checks the caster, loaded terrain, world border,
build permissions, protected arenas, church wards and tracked temporary blocks.
A new reaction cannot expand the spell's terrain footprint when boosted.
The direct contacts above use the center path even when a wider cast grazes an enemy.

### Boss attacks and summons

An active attack from any of the five bosses breaks an Astral Double or an
ordinary planted Sentry Bloom in one hit. The server checks the damaging part of the attack,
including its timing, range and cover rules. A warning, pull or cosmetic trail
alone leaves summons standing. The attacks still aim at players. The Hollow
Necromancer keeps its existing extra skull against an exposed double.

`BossSummons` checks the owner's encounter eligibility. A planted flower empowered
by a shard, its owner's Full Bloom or both survives one attack. Either head can
take the hit. The flower immediately loses both bonuses, keeps up to its ordinary
healing cap and resumes aging. That same Full Bloom cannot regrow it. Other
flowers and the blessing continue as usual. Repeated contacts from the same
cast, including the First Wizard's burning ground, count once. A separate attack
can break the remaining flower. A later Full Bloom can grow it again.

A broken flower loses its stored healing and restores the block it replaced through
the temporary placement system. A broken Double starts its normal recovery.
Shoulder Blooms and buds and orbs in flight are outside these checks.

Timed effects live in owning managers registered at common initialization.
Temporary terrain uses `TemporaryBlockManager`. Each affected chunk saves the
original and placed block states together with the placement ID. On restart,
chunks restore abandoned placements as they load. A replacement spell inherits the
underlying terrain, and later edits release the cell from restoration. Equipment loans must restore the
original item across death/reload without losing it or duplicating it.
On an ordinary death the server saves the actual wands, including their item
components, on the dead player until respawn. The return survives a disconnect.
When the whole inventory is kept, the wands stay in their existing slots.

Cast particles leave the wand, not the caster's face. `util/SpellCastVisuals`
estimates the held wand tip on the casting-hand side; cast bursts bloom just past
it, the fractured beam is drawn from it, and the Flamethrower stream and
projectile wakes (Fireball, Vacuum Blade, Singularity Bolt, seeds) bend from
it onto the true path over the first three blocks. Aim, collision, damage and
travel distance still use the authoritative eye-line path. Client renderers additionally fade spell sprites and
meshes near the first-person camera through `client/renderer/SpellViewClearance`.

## Fire

**Forge Breath** is part of Flamethrower. Spray exposed dropped food, raw
ores or an unlit campfire. Plain food uses smoker recipes and ores use blasting
recipes. Reserved drops are protected. A stack keeps its owner and item count.

**Powder Trail** (`powder_trail`) draws a faint grey fuse behind you for up to
six seconds or 24 blocks. Press again within 12 seconds of the first cast to
ignite the newest end. The flame races back down the path, dealing 6 damage
once per foe and two seconds of burn. The fuse is a low line of textured ash flakes. A gap stops the flame. An enemy can cut
the unburnt line with an intersecting spell such as a Waylay Dash, Boomerang
Blade, Faultline or Cloud Nine's rain. Allies cannot cut it. The dust leaves
no blocks. It can ignite your armed Flashover embers and permitted TNT.
The caster's identity follows the TNT chain for party and terrain protection.
Recovery is 12 seconds from the first press.

**Hot Potato** (`hot_potato`) throws a flaming baked potato up to 20 blocks.
On the opening throw, the small fireball spins around the aim line and leaves
a corkscrew of flame. Aim directly at the target. The server checks first
contact along the straight line through the crosshair.
After a pop it arcs high to the nearest eligible foe within seven blocks of the
potato (8.75 with a shard). Passes up to four blocks take one second. Each
additional block adds 0.1 seconds, rounded to the nearest tick. The server
measures from the potato to the next target's center at each launch. The arc
follows that target without changing the arrival time. In flight it looks like
a small Fireball with short flame trails. The split potato reappears on contact.
Ceilings and water stop the pass. An enemy wand shot through it during that
hop ends the chain without another pop or a cooldown refund. The caster and
allies cannot break it. `FireTricks.intercept` checks the paths of wand shots
and the contacts reported by `TrickCombat.sweep` against the server position.

With no other target it returns to the caster. In first person, the potato
and its flames shrink together near the wand. Cast Fireball during the
1.2-second BAT prompt to send it back. Opening throws, attachments, returns
and batted throws stay safe from interception. Each pop widens the bright split.
Up to four pops deal 4, 5, 6 and 7 damage. Recovery is 12 seconds.

Fireball is the traveling primary, with a 20-block configured range. It retains
the stable `inferno_wave` ID for saved loadouts. It hits each enemy once, including
several in a single step, and stops at the first solid block. It passes through the
caster's own Flashover embers. A close aimed click can still disarm one.

Dragon's Pyre sends a five-wide wall
40 blocks along the ground in the direction the caster faces; looking up or down does not
change its path. It starts on the block the caster stands on, even from the lip of a ledge.
Each half-block lane keeps its own footing: it follows the floor down drops of up to three
blocks through open air and up one-block steps, crosses deeper holes unseen, and ends at
anything taller, at fences and walls, and at water or lava level with the ground or below it,
waterlogged slabs and stairs included.
The path is read a block at a time as the front reaches it, so ground that changes while the
wall runs counts as it is then. Damage goes by the block column a target stands in: lit fire
there, at any height, hits; a pillar shields only what is behind it. It leaves low lingering
flames. Standing in them gives Speed and Regeneration. The wall leaves the soil under
plants in place, and its server marker cannot catch a thrown ember. The server and each client trace the
same path (`PyreWaveRules`), checked over made-up terrain by `checkPyreWave`. Meteor calls the large stepped fire sphere with
bounded distance/cover-aware explosion damage. It starts at the highest air cell up to
35 blocks above the target, so a roof or a tree shelters what is under it; this is
deliberate. The boss arenas (Hollow Crypt, Shattered Nave, Storm Summit, Burned Throne
Hall) are the exception: each has an invisible barrier lid with open air above it, so
there the height is measured upward from the target and stops under the first solid
block, and a wall or ceiling hit is moved into the open, so it always falls onto the
fight. Its spawn must not delete the block it starts in, and falling-block contact must
not add unintended damage.
Spell ground fire is owned and temporary so it cannot bypass allied protection.

Flamethrower sprays a six-block cone. Damage rises from 1 to 3.5 over two seconds,
with a hit every ten ticks. Holding the spray for four seconds overheats it.
Release or a missing input heartbeat stops the stream. A rejected cast, such as
Meteor without enough charge, lets the stream continue. Its visual stream stores
a bounded history of aim samples.

Fire Leap is hold-to-aim/release-to-commit, with
terrain targeting, a validated full-body flight arc, and a jumpable landing wave.
Charge updates to the held wand preserve the aim. Changing the selected slot
or putting the wand away cancels it.
The client reuses grounded ring segments until their target, surface or viewing
conditions change. Sparks animate between those updates.
Targeting accepts horizon aim and reachable ledge tops within a 22-block
horizontal cap. When the aimed arc is blocked, it pulls the landing back along
the aim to the farthest clear leap. It keeps the elevation, cover, fluid, chunk
and arena safety checks. The arc is a true parabola at constant horizontal speed.
Its peak is 2.5–6.5 blocks above the higher end and grows with distance.
Flight time comes from a fixed gravity, about 0.8 s for short hops and 1.2 s at
full range. The server validates the arc, spends the cooldown and owns fall
protection and the wave. The ember border starts on commitment, never during aim.
The caster's client flies the committed arc with real
collision, so there is no carrier entity and no seated pose. The wave fires only
when the server sees the caster land on footing within 1.5 blocks of the mark.
Leaving the arc, hitting something midair or never arriving ends the leap
without a wave. Landing keeps a short skid. Keep the stable `fire_hop` ID for
saved purchases.

Flashover throws sticky magma rocks onto surfaces or enemies and detonates
them with Spell alternate. Once armed, the rock pulses, the cracks glow and
two small flames flicker on top. The crust swells just before the blast.
Bomb slots recover independently after blast or loss. Pending
staggered blasts remain disarmable. A target caught by one, two or three blasts
in the same sequence takes 10, 20 or 27 total base damage. Each new detonation
starts its own count. Never add terrain destruction or unowned spreading fire.

Fire spells use block fire, drawn on the client as emissive cubes from
one atlas that rise, tumble, cool through heat bands and shrink away, ported from
the approved browser study in `art/fire/blockfire/`. The server sends spell
moments (cast, hit, break, landing, pop, impact, fuse samples, cuts, ignition and flamethrower heat) as
`BlockFireEvents`; spell entities supply the rest. Visuals never decide a hit.
Burning targets keep vanilla's on-fire look. Sparks and smoke follow the
particle setting; near-lens cubes shrink in first person. The Pyre's
`PYRE_FLAME` block draws nothing itself; the client draws its carpet.

Owners: `FireAbilityHandler`, `FireBuildManager`/`FireBuildRules`,
`FireLeapManager`/`FireLeapRules`/`client/FireLeapClient`, `FlashoverManager`/
`FlashoverRules`/`FlashoverEmberEntity`, `MeteorManager`; visuals in
`client/blockfire/` (`BlockFireEffects`, `BlockFireKit`, one class per spell).

## Wind

**Orbiting Blades** (`orbiting_blades`) circles three blades around your
waist for eight seconds. Each has one swept pearl edge and a row of feathers. Each nearby foe spends one, takes 4 damage and is
pushed away. Travel into a foe with Waylay Dash to spend every remaining blade
on that hit. A boss takes damage and keeps its footing. Recovery is 14 seconds.

**Boomerang Blade** (`boomerang_blade`) flies 16 blocks or to cover, hangs
for a quarter second, then returns toward your current position.
Two feathered arms spin around a silver hub. Each foe can
take 6 damage once on each pass. Move to redirect the return. Catching the blade
halves the ten-second recovery. Cover can stop it on its way home.

**Cloud Nine** (`cloud_nine`) forms a temporary platform in open air under
your feet, up to three blocks square. Anyone can land on it from above.
For five seconds it drizzles down to the first surface within 12 blocks,
hydrating farmland and extinguishing fires. Recovery is 14 seconds.

Sky Shear fires a three-crescent fan centered on the crosshair, with a strict
20-block range limit and one hit per enemy per cast. Base damage falls linearly
from 7 up close to 4 at maximum range (5.5 at ten blocks). For two seconds after
a successful Waylay Dash or Updraft, every fan cast deals 7 at any distance in
range, even if the bonus expires in flight. Another movement cast refreshes
the time. Jumping alone gives no bonus. Solid cover stops the blades.
Waylay Dash has two separately
recovering charges (five seconds per charge). Its base and chained movement
impulses are 75% of their former strength: 1.5 base and 1.875 for the second
chained dash. Existing momentum, aim, collisions and terrain still affect total
travel. Each dash grants two seconds of Slow Falling. Zephyr Strike temporarily
equips wings, launches the player, and creates a landing impact before restoring
their chest equipment. Both share Updraft's [cloud border](progression-and-controls.md#player-behavior).
Dash protection can expire before landing. Zephyr's ends with the strike.

Updraft (`updraft`, 500 Flux) applies a single vertical launch (~10 blocks of rise
in clear space), retaining current horizontal momentum and vanilla air control.
It can launch from the ground or midair. One charge recovers in eight seconds
from activation, with per-player recovery preserved across wand changes, death
and reconnects, plus the shared spell cooldown/Entangle rules. It requires a
fresh press, so holding its input does not automatically launch again.

The caster remains free to attack, fire prepared daggers and use Waylay Dash.
Updraft grants fall protection only until the first landing, without slowing the
fall or reducing combat damage. It follows Springbloom's lift-off rule: ground contact
is a landing only after the launch has lifted the caster, a protected hit before lift-off
is absorbed without ending the flight, and a launch that cannot lift ends on the ground or
at its next landing. Walls and ceilings retain normal collision.
Water/lava contact, climbing, mounting, flight/gliding, death, affinity/world exit,
disconnect and encounter exclusion end its transient flight state. Putting away
the wand does not remove the current jump's safe landing. Twenty cloud puffs
roll out from the launch point near the floor (or at the feet for midair casts)
while a double coil winds up the launch column. Small clouds trail the protected
rider through descent and a soft puff marks the landing. The cloud border follows
the flight even after a dash's Slow Falling runs out. Owners: `UpdraftManager`,
`UpdraftFallMixin`, `LaunchLiftoff` with `LaunchLiftoffMixin`, and the vertical-only
`UpdraftLaunchPayload`; the owning client preserves its live X/Z velocity rather than receiving stale server components.

Gale Daggers (`gale_daggers`, 500 Flux) prepares three pearl-white daggers above
and beside the head, with the center higher and all tips facing forward. Press
its slot again or press primary fire (slot 1) to launch the complete volley.
Primary fire replaces its usual spell while prepared; holding that launch click
does not add Sky Shear. Preparation has no spell cooldown. The first launch starts
a 12-second recovery on both the retained wand and the player; changing wands,
death, and reconnects cannot clear it. The shared global tap still applies.

Shots launch three ticks (0.15 seconds) apart, each using the current crosshair
rotation and converging on its raycast target. After release, each projectile flies
straight at three blocks per tick for at most 40 blocks, leaving crisp cloud rings
every 1.2 blocks that quickly expand and fade. Each deals 5 base damage
without range falloff; all three can damage one target for 15 before armor and
level scaling. The spell-specific damage type bypasses the ordinary hit cooldown,
but preserves armor, shields, invulnerability, party/team/PvP protection and Wind
XP/charge attribution. Solid cover stops shots, including cover between the eyes
and the overhead launch point. No terrain edits or homing occur.

Movement and dashing remain available. Putting the casting wand away, changing
affinity/loadout/world, death, disconnect, or encounter restrictions cancels any
unthrown daggers. Prepared entities are transient and never saved. Canceling an
unfired preparation costs no recovery; an interrupted fired volley keeps its
cooldown. Fired projectiles stop on owner death, exit or encounter exclusion.
Owners: `GaleDaggers`, `GaleDaggerEntity`, and `GaleDaggerRenderer`.

Zephyr Strike equips the transient wings in the chest slot and must restore the
original equipment through lifecycle interruptions. The wings keep the vanilla
glider component but name no equipment model, so the flat Elytra never draws:
clients draw 3D feathered wings on anyone wearing them instead.

Wind spells use block wind, drawn on the client as see-through cloud
cubes, chunky streaks and stepped crescent blades from one atlas
(`textures/misc/blockwind.png`), ported from the approved browser study in
`art/wind/blockwind/`. Sky Shear blades face the caster and target and trail two
fainter echoes; Waylay Dash leaves a widening cloud wake with curled swooshes, and
a chained dash doubles its ring and tints the outer cloud pale blue; Zephyr Strike
streams off the wings, tightens rings in a dive and lands in a dome and a rolling
cloud wall out to its visual radius. Clients draw blades and daggers from the spell
entities; the server sends `BlockWindEvents` for dashes, Updraft, the Zephyr launch
and landing, and blade/dagger hits. Visuals never decide a hit. Motes and curls
follow the particle setting; near-lens cubes shrink in first person.

Owners: `WindAbilityHandler`, `VacuumBladeEntity`, and the Zephyr lifecycle code;
visuals in `client/blockwind/` (`BlockWindEffects`, `BlockWindKit`, one class per
spell). Calamity Tornado is retired.

## Stone

**Skipping Stone** (`skipping_stone`) ricochets up to five times from the
floor, walls and foes. Damage starts at 5, rising by 2 per prior bounce up
to 15. Your own Stone Wall adds two steps of power for one contact. A stone
must bank again before it can hit the same foe twice. Recovery is eight seconds.

**Earthdive** (`earthdive`) starts on firm ground. Steer the visible mound
with normal movement for up to five seconds. The rear third-person camera pulls
back to keep the mound above the hotbar and moves closer near walls. Surfacing
restores the selected viewpoint. The disc and the mound's
moving shale plates use the same stone grain as Faultline. [Gathered Mass](art-and-assets.md#stone-textures)
uses a separate cracked face.
The player's real position follows the surface, preserving collisions and arena
boundaries without editing terrain. Melee blows and projectiles pass over you.
Ground attacks, slams, hazards and area damage can still hit. Attacks, item
use and other spell casts are locked while buried. Jump or recast to surface.
Water, a drop or the time limit also ends the dive. Surfacing launches the
caster, deals 4 damage within 2.5 blocks and knocks back ordinary foes.
Bosses stay put. Recovery lasts 16 seconds from surfacing.

Gathered Mass collects reserve while aiming at nearby ground and throws it when
aiming outward. Gathering does not alter terrain. Reserve affects weight and
charged-shot strength. Damage can chip reserve while retaining its final point.
An empty throw deals 5 base damage and a full throw deals 32. A damaging hit
grants 5, 7, 9, 12 or 15 ultimate charge at 0, 25, 50, 75 or 100 mass.
Chipped shots use the highest threshold they still meet.
Low vegetation should not behave like solid projectile cover.

Stone Wall provides cover and can be recast nearby to shatter forward. A Guardian
hit consumes the wall after it absorbs that hit; shared beam/wave/volley cover
must protect against that same attack without shielding later attacks. Titan Dome
owns temporary terrain, confinement, and equipment effects through its lifecycle.
The dome lends you marked armor and a sword. Inventory clicks and the drop key
keep them with you, and loose copies disappear. When the loan ends you get your
original equipment back with its item data intact. The wand replaces the borrowed
sword in its slot, leaving a newly selected hotbar item alone.
The retired primary spike attack and Titan Aegis wall path remain retired.
Faultline is a separately purchased Technique, not a replacement for Gathered Mass.

Faultline (`faultline`, 500 Flux) sends a twenty-block widening wave after a 0.1-second
warning. It advances two one-block rows per tick (40 blocks per second), reaching
its end about 0.6 seconds after casting. Its far-end width remains eight blocks.
The custom non-solid spikes rise and immediately crumble. Each target
can take one 4-damage hit per cast. Health loss cracks that target for three
seconds, including bosses. The same caster's next Gathered Mass hit that takes
health consumes the crack for 4 extra base damage before level scaling.
Other players cannot spend it. Non-boss enemies lose their own horizontal
momentum, receive an upward launch of roughly 1.4 blocks on open ground, are shoved
about 1.5 blocks along the wave's direction, and have movement interrupted for
twelve ticks (0.6 seconds). The shove replaces the hit's ordinary knockback and is
shortened by knockback resistance (a Hollow brute travels about 0.6 blocks); the
launch height is not. They can still aim and cast; this is
a movement interruption rather than an action lock. Forty ticks of interrupt
immunity prevent repeated Faultlines from maintaining a movement lock.
The wave follows nearby solid/leaf/water surfaces; tall cover or a gap stops that
lane. It never edits terrain. Recovery is nine seconds.

Juggernaut (`stone_charge`, 500 Flux) is held to run and released to brake. Grounded
forward motion ramps from a shoulder bump to full strength over approximately
2.5 seconds, with a five-second run limit and eight-second recovery after ending.
Steering is gradual and becomes tighter at speed; looking remains free. Vanilla
jump height, gravity and fall damage remain intact. At full speed, the running
jump covers about ten blocks on level ground. Airborne movement cannot build
charge. Landing has no attack and allows the run to continue; water ends it.
A voluntary grounded release gives a short non-damaging slide; airborne release
hands control back to normal movement.

The first body collision ends the run. Impact damage rises from 4 to 16 before
level scaling. Stronger impacts include a forward cone with weaker secondary
hits. A bounded block budget favors dirt/leaves/glass, then wood, with ordinary
stone costing much more and breaking only close to a full-speed impact. Intact
hard cover shields blocks behind it. No containers, ores, protected structures,
tracked temporary blocks, or floor excavation are allowed; normal block drops
apply. Server block-break vetoes are respected. Ordinary damage does not cancel
a run; ordinary knockback is heavily reduced and ignored at full speed.
Slowness reduces speed/power, while Faultline and hard roots interrupt the run.
Other spells cannot be cast during the run or its braking slide.

Owners: `StoneAbilityHandler`, `StoneClusterManager`/`StoneClusterEntity`,
`FaultlineManager`/`FaultlineSpikeEntity`/`FaultlineSpikeRenderer`,
`StoneChargeManager`/`StoneTechniqueRules`/`StoneMotionMixin`, `TitanDomeManager`,
and shared temporary-block ownership.

## Nature

**Shoulder Bloom** (`shoulder_bloom`) rides on you or a party member you
aim at within 16 blocks. It takes one of your three flower slots, shoots only
your marked target and banks healing. Both heads are indestructible and never
shield the wearer. Full Bloom adds the second head on the other shoulder.
Cast again to spend the flower and heal the wearer, or sneak and recast to
dismiss it even with an empty bank or at full health. It has no timer. It
pauses during cinematics and ends if you unequip the spell, either player dies
or leaves the world, or the party link ends. Recovery is eight seconds from planting.

**Overripe** (`overripe`) bursts a flower with stored healing into thorns.
Aim at your planted flower within 16 blocks or use your Shoulder Bloom.
This consumes the flower and bank. Foes in sight within four blocks take
3 damage plus 1.5 per stored health point, up to 15. Recovery is six seconds.

**Vine Swing** (`vine_swing`) catches a block within 22 blocks for up to
three seconds. A flower marks the anchor of the braided vine.
The vine reels in and redirects momentum. Steer with movement
keys and press again to release. A cast aimed at a sneaking party member
pulls them toward you for up to a second. Breaking the anchor or getting
cover between the endpoints cuts the connection. Recovery is eight seconds.
The rider (including a rescued ally) gets Springbloom's landing protection. Releasing
the vine in midair keeps the leaves and protection through the fall.

Nature trades individual hit strength for healing, marked targets and sustained
fire from its flowers. Two rules shape how it supports the party.

- **Nature leaves nothing in the way.** Its flowers have no collision, it
  plants no brambles or root knots, and its ultimate places no block in a fight. Nothing can
  be lifted, tripped, blocked, shielded or trapped by Nature growth, and no mob targets a
  flower. A player can aim at a flower's stem and break it (see Sentry Bloom). Springbloom (a
  jump pad the caster places on purpose) is the only Nature block that can be stood on.
- **A boss is an ordinary target.** Every Nature spell deals a boss the same damage as anything
  else. The one difference is the rule every wand shares: a boss is never slowed, rooted or
  moved. No boss has behaviour written for Nature.

Seed is a winged pod that deals 4 on a direct hit; a pod that lands on the ground only scatters
pollen. A Seed or Thornbite hit that deals damage **marks** its target for the caster's flowers
for five seconds (see Sentry Bloom). It winds no vine and slows nothing. Thornbite
(stable saved ID `thorn_lash`) is a separate Basic: a Venus flytrap on three
braided vines extends immediately with a slight upward arc and snaps at the first
non-allied target. Aim and damage origin commit on press; turning or moving does
not sweep the attack. Only the mouth deals damage, at most once per cast, and
solid cover stops it. An invulnerable first target also consumes the bite.
Base damage is 4, range 4.5 blocks, cooldown one second,
and healing is 75% of actual health damage, capped at one and a half hearts. Extension takes
three ticks, closure one tick, and retraction four ticks; an early contact shortens
the cast. Both the decorative mouth and stem use the held wand's actual render
transform: the flytrap grows out along the casting-hand side and retracts into
the moving wand tip. This includes left-handed and third-person poses and does
not change the committed damage origin or add hits along the visual side curve.

Sentry Bloom and Springbloom can both grow on either tread of a stair, village
dirt paths, farmland and leaf blocks. `BloomGround` checks the support. Each flower
occupies the space above the block it hit, leaving the terrain intact. Leaves
overhead still count against Springbloom's headroom. Waterlogged stairs and
leaves cannot support either flower.

Sentry Bloom (stable saved ID `tendril_bloom`) throws a bud, and a flower takes root where it
lands. The bud is lobbed as Gravity Well's bomb is: along the aim at 1.05 blocks a tick with
0.22 of lift, then falling (a level throw lands about twelve blocks out, a raised one
farther). It plants on the ground it comes down on; striking a wall or ceiling it takes the
ground in front of or below that point, and striking an enemy (anything a flower would shoot
unprompted) it takes the ground at that enemy's feet. It passes through everything else, is
harmless, and is lost after three seconds in the air. The cooldown, six seconds, starts at the
throw: a bud that finds no ground within twelve blocks below, lands in water or lava, or comes
down where something already grows shows a message and is not refunded, as a missed Springbloom
pod is not. A caster keeps three flowers. A fourth replaces the oldest rooted flower.
Each planted flower lasts 24 seconds
(the last two wilting, with no more seeds) and ends early if its owner dies, leaves the world
or its block is removed. The bud is a `SentryBloomPodEntity`, drawn as the flower's own head at
half size, tumbling (`SentryBloomPodRenderer`); it leaves no trail.

A flower unfurls for about half a second, then spits a small seed every 1.6 seconds at one
enemy within 16 blocks that it has a clear line to: the owner's **marked** target if there is
one, otherwise the nearest monster. Unprompted it shoots monsters and bosses only. It leaves
animals, players and neutral monsters that have not picked a fight alone, and never shoots an
ally, their pet or their oak even when marked. A flower's seed deals 2.5 (scaled by Nature
level like every spell, 10% a level), flies straight, leads a moving target, and passes
through anything that is neither its target nor a monster. A hit that takes
health gives 1 ultimate charge outside Full Bloom and never moves the mark.

A flower's hits heal nobody at once. The flower **banks** a fifth of the health each of its
seeds takes (`BANK_SHARE`), up to 8 (`BANK_CAP`), and puffs hearts every second and a half
while it holds any, more as it fills. Its owner collects by aiming at the flower from within
three blocks (`CLICK_REACH`) and pressing slot 2 (right mouse by default) with a wand, or by
using its block with anything else in hand: they are healed by what it holds and the flower is
used up. Nothing is taken, and the flower stays, when it holds nothing or its owner is at full
health; either way that press casts nothing. Only the owner can collect. Wilting, being
replaced as the oldest, being broken and the owner's death all waste what a flower holds.

A planted flower can always be broken by hand. Its block has no collision but has an outline around its stem and
head (not the spread of its leaves), so a player can aim at it. A fresh slot-1 press (left
mouse by default) with a wand, aimed at any flower from within three blocks, breaks it and
casts nothing; a held repeat does not. Without a wand an ordinary punch breaks it at once
where blocks can be broken. Either works on anyone's flower, the owner's included.
Mobs never target a flower, though [boss attacks](#boss-attacks-and-summons) can
break it in passing. Seeds (the caster's and other flowers') fly through one.

A flower's seed (`flower_seed`) uses the [independent hit rules](#shared-rules).
It can land alongside the caster's Seed without reducing either hit.

The mark shows to the flowers' owner only, as one winged seed turning above the marked
enemy (`SeedMarkClientEffects`). Everyone sees where a flower is looking: its head turns to
follow its target between shots (re-chosen four times a second), kicks back when it fires and
hangs down while it wilts.

A flower is kept together by `FlowerTurretManager`. Its base (roots, leaves, stem)
is the `nature_seedling` block: no collision, an outline around the stem only, tracked by
`TemporaryBlockManager` so the ground under it is restored. Its head is a `SentryBloomEntity`
that nothing can hit, push or damage and that is never saved; it carries only the target, the
shot count, the wilting flag and where it is mounted (the stem top, or the main stem or
branch of a grown flower, with that head's size), and each client eases the head toward the target itself
(`SentryBloomRenderer`, head meshes authored mouth-up with the pivot at the stem top). Sight
lines are measured from that pivot and seeds leave from the mouth of the turned head.

Full Bloom is the ultimate (stable saved ID `overgrowth`). A wave of petals rolls out from the
caster to ten blocks in about half a second. The caster and every ally within ten blocks at
the cast are blessed for the bloom's twelve seconds, wherever they go afterwards:
Regeneration II (about twelve health with its last lingering seconds, as the oak used to
heal) and two hearts of Absorption. For the same twelve seconds the caster's own spells are
stronger. Seed recovers in 0.7 seconds (normally one). Thornbite heals all the damage it deals, up to
two and a half hearts. Sentry Bloom recovers in three seconds (normally six). Every flower the
caster owns is **grown**. A grown flower has a bigger leaf base, a taller main stem with its head, and a side branch
with a smaller second head. Each head fires at the single
head's pace, half a beat after the other, so the flower spits twice as many seeds, and the
second head takes a second enemy when one is in sight (the marked enemy always goes to the
first head). A grown flower does not age, and a flower planted mid-bloom unfurls and then
grows too. A [boss hit](#boss-attacks-and-summons) can strip this growth from a planted
flower early. When the bloom ends each flower is one head again.

The wave is harmless: Full Bloom is a blessing for the party, and Nature's damage comes from
its flowers and its other spells. Outside boss realms the wave leaves short grass and wild
flowers on grass blocks where the caster has permission to build. The blessing and petal
wave still work in protected areas. Flower seeds give no ultimate charge while their owner blooms.
`FullBloomManager` owns it.

The earlier ultimate, Overgrowth (a thrown acorn that grows a healing oak with a solid trunk
and walk-through leaves), is archived: no spell casts it, but the developer wants it kept for possible
later use. Its code, blocks, art and fixtures (`OvergrowthManager`, `OvergrowthSeedEntity`,
`AwakenedTreeEntity`, `NatureAbilityHandler.castOvergrowth`) stay in the project and its
fixture keeps running through that kept entry point; do not delete them in a clean-up. Invalid
landings of that acorn restore
charge to the retained casting wand.

Nature has no passive. Verdant Step (lily-pad rafts that let the holder walk on water) was
removed on November 11 at the developer's request: walking on water did not fit the kit. Its
raft block, models and fixture went with it.

Springbloom is Nature's second Technique and fifth spell. It throws a harmless
pod that opens immediately on supported ground into the approved stemless
flower. Grass, ferns, leaf litter and other soft plants do not block placement;
nearby foliage stays in place. Plants covered by the center are restored on expiry,
including both halves of tall plants. The center needs support and clear headroom;
blocked neighboring columns trim the flower instead of rejecting it. A nine-cell
mask controls both the capped visual mesh and the smaller collision/landing area,
and updates when adjacent blocks change. Obstacles, fluids and other spell growth
are left intact; no launch or catch exists on a clipped section. Its shallow yellow cushion is 0.6875 blocks high, with thick basal leaves;
the cushion stays rigid on launch and emits pollen. The cushion is too tall to step
onto, so a grounded player who walks or runs into its side (any movement key held, not
sneaking, within 0.08 blocks of its collision edge) is launched along their facing, at
full strength when sprinting and about three quarters when walking. A player landing from
above is caught without incoming fall damage and launched upward, including hostile
players and last-second pod catches; incoming horizontal movement chooses that direction
and scales the launch up to its cap. The launch is 1.7 up and at most 1.9 across (blocks a
tick). During the flight, movement input steers with ordinary vanilla air control,
as in any fall; normal gravity and collision still apply. On level ground, flights
rise roughly 15 blocks, and a full-speed launch coasts about 21 blocks forward without
steering (the earlier 2.0/1.35 launch rose 20 and coasted 15). A drop to lower terrain can extend the travel.

Each pad is reusable, breakable in one hit, and lasts 160 ticks from opening. Slot 1
can also break an aimed pad with a wand. The 120-tick throw cooldown is keyed to the
player as well as the casting wand, survives death/reconnects, and is not refunded
for failed placement. Each caster can have one active pad. There is no caster-order
or ground-touch chain restriction. Fall protection ends after the next actual
landing after lift-off. Vanilla handles a move packet's position before its ground flag, so
the packet that sets off a launch marks the rider grounded again, and so does every later
packet until the client applies the launch. Lift-off is therefore read only from accepted
move packets (`LaunchLiftoffMixin`, after vanilla's `setMovement`): one that reports the
rider airborne and higher than a vanilla jump from their last footing can reach
(`LaunchLiftoff`), measured from the lowest point instead while they fall. Steps, a single
ordinary jump, server-side moves and rejected moves do not count; Jump Boost can. A
protected hit before lift-off is absorbed without ending the flight. A launch that has not
lifted after `LaunchLiftoff.WAIT` ticks, as under a low ceiling, ends while the player is
on the ground, or else at their next landing. Once lifted, the server still tolerates the client ground flag arriving
before landing damage. A Springbloom launch replaces a pending Updraft's protection.
During a protected bounce or swing, nearby players see falling leaves. Large translucent
leaves slide in from the edges of the rider's screen over six ticks, even without a wand.
They stay through release. When the server clears `SPRINGBLOOM_FLIGHT`, the leaves
slide and fade back out over the same six ticks. Only the animation continues.
Another launch reverses the motion from the current position.
Death, disconnect, world changes, flight,
vehicles, fluids and climbing end the flight state. Pad expiry, breaking, support
loss and owner exit restore only that pad's tracked placement. Scheduled checks
remove orphan pads after reload; transient visual entities are not saved.
Owners: `SpringbloomManager`, `SpringbloomRules`, `SpringbloomEntity`,
`SpringbloomBlock`, the Springbloom movement/fall mixins and `SpringbloomRenderer`.

`NatureCombat` sets the mark and owns the per-caster charge window: a Seed or Thornbite hit
gives 3 ultimate charge at most once a second across both, on whichever wand is held.
Flower seeds earn charge separately outside Full Bloom. Owners: `NatureAbilityHandler`, `SeedProjectileEntity` (the
caster's Seed and the flowers' smaller one), `SentryBloomPodEntity`, `FlowerTurretManager`,
`FullBloomManager`, `ThornLashEntity`/`ThornLashRules`, `NatureCombat`.
Nature's spells are drawn client-side as "block nature": opaque, lit petals (two stepped slabs),
leaves (three boxes) and pollen kernels from one atlas (`textures/misc/blocknature.png`), ported
from the browser study in `art/nature/blocknature/`. Pieces face the world, not the camera, tumble a
little and vanish by shrinking. Planting throws leaves; a flower's shot puffs pollen and a petal
from the mouth; growth and shrinking shed petals; a wilting head drops pale petals and removal a
last fall of pink ones. Flower seeds trace their path with short, tapering gold dashes
and flecks of green. Empowered shots add crystals. The caster's ordinary Seed flies
clean and a shard-powered Seed sheds grains. Hits open into petals and block hits
into pollen and leaves. Thornbite's bite puffs pollen. One heal
cue (six sap leaves spiralling up with four gold kernels between them) plays on a player only when
their health rose: Thornbite lifesteal, collecting a flower's banked health, and each player Full
Bloom blesses. The hearts over a flower that holds health are vanilla heart particles, as the
first banking flower used.
Full Bloom bursts petals at the caster, rolls a low ring of 48 petals with leaves to its radius in
its twelve wave ticks (the gold kernels follow the particle setting), then drops three petals off the
caster every 0.4 seconds while it lasts. Springbloom bursts pollen and leaves at launch
and drops dark leaves when the pad goes. Both it and Vine Swing shed a leaf pair every
four ticks while the rider has fall protection. Clients draw these leaves, flower seed
trails and wilting from the entities. The server sends `BlockNatureEvents` for the
rest. Visuals never decide a hit or a heal; near-lens pieces shrink in first person. Visuals:
`client/blocknature/` (`BlockNatureEffects`, `BlockNatureKit`, `NatureFx`). The old Nature particles
are still registered for the retired oak and `EntangleTracker`, but no live spell spawns them.

`EntangleTracker` still holds the vine-stack rules (slow, root at five, and an entangled
caster's halved spell recovery) and the wrap art, but no spell winds vines now; its live user
is the retired Overgrowth root. The bramble and root-knot blocks and their art remain registered but
no spell places them; a knot left in a world by an older version removes itself.

## Space

**Shell Game** keeps the `starlings` purchase and slot. You disappear into
one of four matching stars for up to four seconds. Normal movement steers yours
in a rear view while the other three scatter and turn off walls. You cannot
attack, interact or cast another spell while hidden. Recast or let time run out
to reappear with a 4-damage burst within 2.75 blocks, blocked by solid cover.
A hostile hit breaks a star. If it was yours, you reappear without a burst.
Overlapping boss attacks can also shatter stars. Recovery lasts 14 seconds
from the first cast.

**Déjà Vu** (`deja_vu`) throws a small hourglass in an arc. It travels up to 12 blocks
horizontally, drops against walls and opens on dry ground. Fluids spoil the throw.
Cooldown starts on the throw. The crystal deals no impact damage and cannot be
recast in flight. The trap's timers begin when it lands.
The diamond spans seven blocks from tip to opposite tip. It arms after one second
and expires eight seconds after placement if nobody trips it. When an enemy
trips it, the edges brighten and a bell gives enemies 0.75 seconds to get clear.
The server checks the same diamond twice: a body touching any part of the area
can trigger it, but only those still touching it at the end of the warning leave
purple afterimages. A marked player can strike their own afterimage in melee to
break their link.

Recast within five seconds to return each linked foe to its own afterimage
and deal 3, 5, 7 or 10 damage at zero, one, two or three fractures. Each
caster's Singularity Bolt, Gravity Well, Shell Game burst and Hollow Purple
can add one fracture per victim if they deal damage. Repeats and Astral
Double echoes add none. Bosses and targets whose return spot is unsafe take
the damage in place. A mark expires harmlessly if its target gets more than
32 blocks away or the caster misses the window. The initial cooldown is
16 seconds.

Singularity Bolt is a black star with limited initial aim assistance. It cannot
retarget or U-turn and loses guidance through cover or invalid angles. Impact
deals 7 direct damage or 2.5 splash per other target. Each bolt can hit the
same boss only once, even across several body parts. When a step starts inside
the growing projectile margin, a direct body crossing before cover still counts.
Blink Rift teleports up to 10 blocks along the caster's aim to the farthest safe
spot reachable by the caster's entire body on a straight path. A low obstacle or
narrow opening can shorten the blink. A blocked cast spends no cooldown. A
successful cast starts a 10-second cooldown and leaves no return point. The aim's pitch counts, by
choice: it reaches up onto ledges, and aimed at the floor it lands only a block or two
ahead.

Astral Double (`astral_double`, 500 Flux) tosses a harmless, visible orb in a short
arc (about seven blocks on level ground). A supported landing with clear standing
room creates one stationary copy of the caster, using their skin and arm model,
holding a Space wand with violet motes around it. Wall contacts drop the orb to
the floor. Invalid, fluid, unloaded or unsupported landings fizzle and begin a
three-second recovery. A fresh press is required; holding the input cannot
consume the newly formed double.

The double lasts 45 seconds from landing. Every successful Singularity Bolt cast
also launches an echo bolt from the double toward the caster's crosshair hit point,
dealing 70% of the cast bolt's direct and splash damage. A hit that takes health
earns 5 ultimate charge for the caster's bolt and 3 for an echo. Each projectile retains its
own ordinary range, cover collision and limited guidance. The paired damage type lets
both bolts deal damage even on the same tick, while preserving armor, shields, party
protection and Space attribution. It does not copy Hollow Purple or fire autonomously.
The Hollow Necromancer sends an extra skull at a currently visible double at least
eight seconds old (see [Necromancer combat](necromancer-combat.md)).

Recasting within 64 blocks teleports to the double and consumes it. Walls between
the two positions do not prevent a return to a safe destination; arena containment
still applies. Blinking does not remove the double, and the double's return does
not touch Blink's cooldown, so the two can be chained.

A single hostile damaging hit, including [attacks from all five bosses](#boss-attacks-and-summons),
destroys the double in a magical poof. Owner/allied attacks are protected.
Guardian projectiles destroy it without treating it as defensive cover. Destruction,
teleport consumption and expiry start 15 seconds of recovery; the orb's flight and
the live double do not start that timer. The player retains recovery across wand
replacement, death and reconnects. Putting away the wand keeps the beacon, while
death, affinity/loadout/world exit, disconnect, encounter exclusion, loss of safe
support and server shutdown remove it with recovery. The entities are transient;
a saved active marker recovers safely after an interrupted server run.
Owners: `AstralDoubleManager`, `AstralOrbEntity`, `AstralDoubleEntity`, and the
shared Singularity Bolt and Guardian collision paths.

Gravity Well (`gravity_well`, 500 Flux) throws a violet gravity bomb in an arc,
traveling about 12 blocks on a level throw. The first hostile living-entity,
solid-surface or fluid impact creates a stationary well; it neither bounces nor
follows a struck enemy. One bomb/well may exist per caster. A fresh press is
required for both throwing and early collapse; held repeats do neither.

The well lasts four seconds and pulls eligible living targets within four blocks
of its center. Solid cover blocks both pull and burst. It deals no ticking damage.
Recast to collapse early, or let the full duration expire: either begins a
0.4-second buildup with accelerating inward particles, then deals 8 base damage
with a stronger inward impulse. Each target that loses health gives Space XP,
Flux and 5 ultimate charge. The visual burst
explodes outward for 0.6 seconds; that debris is cosmetic and deals no extra hits.
Pull continues during buildup. Repeated recasts cannot restart or duplicate it.
Early collapse trades sustained control time for an earlier burst; it does not
amplify damage.
The caster, allies, owned summons and protected pets are unaffected. Knockback
resistance reduces pull, and bosses take damage without displacement.
Movement, primary fire, Astral Double and Blink Rift remain independent; Hollow
Purple's existing charge lock still prevents manual casts during its commitment.

Recovery begins on impact and lasts 16 seconds, including time spent pulling;
collapse never restarts that timer. The live HUD shows TOSS / PULL plus time,
BURST during buildup, then remaining recovery. Recovery is retained on both the original wand and a
persistent player attachment, preventing replacement-wand resets. Losing a
flying bomb to timeout, unloaded terrain or cancellation costs full recovery.
Death, disconnect, affinity/loadout/world exit, encounter exclusion and server
stop remove the effect without a damaging collapse. Rejoin clears stale active
state and retains recovery; transient bombs are never saved. Putting away the
wand does not cancel a valid well. No blocks are modified.
Owners: `GravityWellManager`, `GravityBombEntity`.

Hollow Purple commits for its complete charge. The player can aim but cannot
walk, blink, or use items; switching/dropping the wand does not cancel or refund
it. Death, world exit, and encounter teardown clean it up without a refund.
Releasing the orb grants four seconds of Slow Falling. Violet stars frame the
caster's view during the protected descent.
The orb can damage each eligible living target once. Dropped items, minecarts and
other nonliving entities survive direct contact. The orb always travels through
walls. With [block protection](#protecting-blocks-from-spells) off, it tunnels
through breakable terrain outside the boss realms where the caster can build. Spawn protection,
world borders and Fabric block-break vetoes apply to each block.
`HollowPurpleChargeManager` owns the charge and `HollowPurpleOrbEntity` handles impact.

Space spells use void glass, drawn on the client as dark see-through glass pieces
with a bright frame and stars inside, opaque void cores ringed by a corona that faces the
viewer, and streams that fall inward, from one atlas (`textures/misc/blockspace.png`), ported
from the approved browser study in `art/space/blockspace/`. Clients draw bolts, Hollow Purple
orbs, Shell Game stars, Gravity Bombs and the Astral orb and double from the entities (the bomb's tracked phase
clocks drive the field, buildup and burst); the server sends `BlockSpaceEvents` for bolt hits,
both ends of a blink or swap, a failed blink, poofs, Hollow Purple's charge (and its early end)
and its collapse, star breaks, the Shell Game burst, the trap and the rewind.
Each Shell Game star has a white core and four tapered rays. On full particles,
short trails of twinkling starlight follow the actual paths of all four stars.
Déjà Vu flies as a folded hourglass. On landing, four purple crystals sweep outward
in a quarter second, leaving faint lines between them. A shard adds two smaller
crystals halfway along opposite edges of the enlarged diamond. The lines stay
equally faint until the warning. The center stays empty even during the warning.
Once caught, each target gets a translucent echo, an hourglass and three fracture
lights. Large bosses get an hourglass above the capture point.
In first person, Singularity Bolt's core, orbit and impact scale down close to
the viewer so a cast doesn't fill the screen.
Visuals never decide a hit or a teleport. The server moves bolts and Hollow Purple orbs with
`setPosition` once a tick and they have no interpolator, so clients glide the drawn head between
updates (`Glide`) rather than drawing the raw, uneven positions. Stars and spilled shards follow the
particle setting; near-lens pieces shrink in first person. The Astral Double keeps its owner's
skin under a void-glass shell drawn by `AstralDoubleRenderer`. Visuals live in
`client/blockspace/` (`BlockSpaceEffects`, `BlockSpaceKit`, one class per spell); asset ownership
is described in [art and assets](art-and-assets.md).
Targeted test runners are listed in [testing](testing.md).

The Fractured Guardian, Hollow Necromancer, Storm Roc, Pyre King and First Wizard
implement `WandBoss`. Wand spells do not slow, root, knock back, stagger or
interrupt them. They still take damage when the encounter admits the caster.
