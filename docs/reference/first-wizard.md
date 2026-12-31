# The First Wizard and the End

The final boss fills the sky over the End and fights as a copy of the first player
to enter. Players know it as **GREED**, a name that glitches as they read it
([its name](#its-name-and-nameplate)); "First Wizard" stays its name in code and in these
documents. Its design and the reasons behind it are in its
[design notes](../design/first-wizard.md). This page covers what is in the game.

It is being built in the order given in the design notes. What is not built yet is listed
at the end of each section and in [status](../STATUS.md).

## The End

The End belongs to this boss (the developer's decision, Nov 18; reasons in the
[design notes](../design/first-wizard.md#the-end-belongs-to-this-boss)). Built November 18,
2026, and checked by a hosted fixture only: nobody has walked it in Lunar.

**No dragon fight.** The End's server world drops the `EnderDragonFight` it makes
(`EndDragonFightMixin`), so there is no dragon, boss bar, crystal logic, vanilla exit
portal or gateway. Vanilla only ticks and saves a fight that exists, so the dragon-fight
data in level.dat is left as it was, and every other vanilla use of the fight already
allows for none. A dragon saved in an old world's chunks is discarded as it loads. New
worlds do not generate the main island's spikes: the `end_spike` feature is removed from
`minecraft:the_end` through Fabric's biome API. The biome's mob spawns are untouched, so
enderman farms off the island keep working.

**No End flashes.** Since 1.21.9 Minecraft tints the whole End purple for 5 to 19 seconds
in every 30 (the End flash). `EndLightFlashMixin` holds it off on each client while the
server says the island is held; the flashes return after the win.

**The arena.** The main island is rebuilt round the End's origin. Offsets are from the
centre block (0, 63, 0).

- **Fight floor:** every cell within 44.5 of the centre, flat at y=63, so players stand at
  y=64. End stone, patterned with end stone brick spokes and rings, purpur where they
  cross, an obsidian line near the edge and an obsidian centre. Nothing stands on it and
  nothing on it does damage. These numbers are the boss's contract (`EndFighter`).
- **Outside it:** a flush kerb of brick with a broken one-block wall (open to the south),
  a skirt that falls away into the natural island, and ten broken obsidian pillars 52 out,
  none due south, with their fallen pieces. No crystals, no cages.
- **Arrival:** (0, 64, 42), just inside the south edge, facing north.

`art/end_island/build_layout.py` authors it from fixed noise, not a seed. `--install`
writes nine 48x48 tiles and the way home's basin to `structure/end_island/`; `--check`
detects drift; the default run writes a rough top-down and side picture to
`.local-previews/end-island/`. It refuses anything on the floor, a hole in it, blocks
outside its palette, and a way home that a reset could not cover again.

**Laying it out** (`EndArenaManager`). It starts when the server starts, if the boss is
undefeated and the arena is not laid out with the installed tiles (a new world, or changed
tiles on an undefeated arena that has never been opened to players), so the first entry
does not wait. On a **pre-existing world** whose End already has main-island region data
on disk or a saved vanilla dragon fight before `elementalwands/end.json` exists — or after
a win followed by `/ew end reset` if the installed tiles later change — startup holds the
layout instead of rewriting the island automatically, so ordinary-block bridges, platforms
or redstone builds are never cleared without operator approval; operators are notified on
join, in the log, in `/ew end status` and on portal refusal, and must run `/ew end layout`
(which still checks for block entities first) or `/ew end layout force`. In a new world
the whole run takes about fifteen seconds.

1. **The check**, one chunk column per tick, over everything the layout changes: the tiles'
   square (144 blocks across) from their bottom (y=39) up to the floor, and above the floor
   up to y=128 within 64 of the centre. It looks for block entities (chests, barrels,
   shulker boxes, furnaces, signs, hoppers, beds and the rest; vanilla's end portal and
   gateway blocks are not counted) and dragon eggs. It does not judge by block palette:
   endermen carry blocks onto the island.
2. **Held.** If any block entity is found, nothing is changed. The positions go to the log,
   to operators in chat (when they join, and each time someone is refused for it) and to
   `/ew end status` (twelve listed, then a count). The portal is shut until an operator
   clears them and runs `/ew end layout`, or runs `/ew end layout force`. Nothing checks
   again by itself; a restart does.
3. **Forced**, every block entity found is broken as a player breaks it: its drops fall,
   containers spill their contents, and a shulker box drops as one item holding its
   contents. Anything that appears during the clear is broken the same way. Nothing is
   deleted outright, and items already lying on the island are left alone.
4. **Dragon eggs** never hold the layout. Each is lifted out (the count is saved first, so a
   crash cannot lose one) and, when the layout ends, set down on the kerb just off the
   floor's south edge beside the arrival, side by side eastward from (2, 64, 45)
   (`EndArena.EGG_SPOT`). While the boss is undefeated that spot is protected, so a
   Survival player cannot take or teleport an egg until the win.
5. **The clear.** Tiles hold only built blocks, so what vanilla put there is cleared by
   code: one chunk column per tick, every block that is not air above the floor within 64
   of the centre; below the floor, the spikes' obsidian becomes end stone where the island
   round it is solid and air where it is not, and the bedrock fountain becomes end stone.
   End crystals are discarded, never detonated, and so is any that loads later while the
   boss is undefeated. Vanilla's twenty old gateways are removed.
6. **The tiles** go down, one per tick.

It never runs by itself after the win: from then the island is the players', and
`/ew end layout` refuses without `force`.

**Protection.** While the boss is undefeated, the footprint (72 from the centre) is held
like the other realms: Survival and Adventure players cannot break or place there, pour or
fill a bucket, light fire, use bone meal, or touch a dragon egg, and explosions and Hollow
Purple destroy nothing there. The server tells each client whether the island is held
(`EndArenaManager.GuardPayload`), so the client refuses the same block and bucket uses and
nothing flickers; a bucket is also refused through the item path, by its aim, for a player
standing in the footprint or aiming into it. Spells' temporary blocks work on the floor as
anywhere. Outside the footprint the End is ordinary, and after the win so is the island.

**The portal** (`EndGate`, through `EndPortalArrivalMixin`). Every trip into the End goes
by these rules; trips out of it, and the credits, are vanilla's.

- `EndGate.mayEnter` is the one place the five-shard key will live. The portal stays open.
  [Consumable shards](shards.md) have no effect on entry.
- Before anyone moves, their way back is saved: a standing spot beside the portal they
  used, two blocks clear of every portal block, facing it. With no safe spot near, the way
  back is world spawn.
- Players arrive at the arrival spot. Vanilla's obsidian platform is never made.
- **Nobody is left in a portal.** The End portal has no collision and a stronghold's has
  lava under it, so a refused player is moved in the same tick to the spot beside the
  portal their way back would have been (world spawn if there is none) and told why. A
  refusal saves nothing; an admission saves the way back once.
- Refusals: the record is unreadable; the five-shard key; Peaceful before the win (the
  boss does not wake on it, as at the Burned Gate); a fight of another party; having
  fallen in the running fight (until it ends); the arena not laid out yet ("try again in a
  moment"; the layout is started if it was not running); the layout held by block entities
  (the message says an operator must clear the island or force the layout).
- Allies can enter through the portal until combat begins. They see the current
  point in the intro and join the roster. Once combat begins the roster stays
  closed, even during an intro replay. The gate refuses late arrivals before
  moving them or recording a new return point.
- **Not players.** A mount or vehicle carrying a player never goes through: its riders are
  taken off and refused as above, and the mount is set beside the portal with them. A
  thrown ender pearl is lost in the portal, so it never carries its thrower across. Other
  entities go through only when no fight runs and the arena is laid out.
- Creative and Spectator players cannot enter an active encounter. Outside
  an encounter they can visit a ready island without starting a fight.

**The encounter** (`EndEncounter`; record in `elementalwands/end.json`).

- A Survival or Adventure player who arrives while the boss is undefeated and no fight
  runs starts one. The boss comes from the factory the boss registers
  (`EndEncounter.setBossFactory`), is placed once the floor's chunks tick, and wears that
  player's skin. The First Wizard then plays [its intro](#the-intro) and starts the fight
  when the scene ends, with whoever stands in it as the roster; a boss with no intro starts
  at once. Party members already on the island join; anyone else on it is sent back. With no factory, or if the
  boss cannot be made or placed, the player is told so and sent back.
- On death, a fighter keeps inventory and XP. If a teammate is still standing,
  respawning puts the fallen player above the arena in Spectator mode with the
  boss bar. They can fly over the floor or use `/ew end leave` to go home.
  Leaving or disconnecting as a fighter gives up the slot for this attempt.
- Spectators regain their previous game mode on departure. A wipe or reset sends
  them home. Victory places them on the island at the arrival spot. A spectator
  who reconnects during the same fight can keep watching. The End record stores
  the original mode so a server stop cannot strand a spectator.
- A fighter beyond the floor's edge (with a little slack) or below its surface is set back
  on the nearest edge, facing in, the fall forgiven. Their teleports must end on the floor;
  nobody else may teleport into the arena while the fight runs.
- During a fight, vanilla mobs (endermen and the rest) are removed from the footprint and
  cannot spawn into it, and the arena's chunks stay loaded. A mob that is persistent,
  named, leashed, carrying a passenger, riding something or tamed is never removed, and
  neither are entities tagged `elementalwands.end_actor` (`EndEncounter.ACTOR_TAG`), for any
  server-side actor a scene may need. (The intro's dragon is drawn only on clients.)
- **Peaceful.** A fight running when the difficulty becomes Peaceful ends without a result
  and its fighters go to their ways back. The boss itself, if it went passive for
  Peaceful, engages again when the difficulty rises, and a kill while it is passive for
  Peaceful is not the roster's win.
- **A wipe** (nobody left standing): the boss is stopped, which clears what it left, and
  removed. The portal opens again.
- **A win** (`fightComplete`): `defeated` and a pending-exits flag are saved first, then a
  basin of vanilla end portal blocks opens at the floor's centre (vanilla's own trip home
  and credits) and vanilla's gateway feature opens four gateways 96 out at the compass
  points, which find their own exits; the pending flag clears once they are open, so an
  abrupt stop mid-win retries exit creation on the next startup. Ten seconds later a boss
  still standing is stopped and removed. From then entering starts no fight and players
  arrive at the arrival spot.
- **A stop, crash or reload** ends a fight without a result. A reload sends its
  fighters back at once; after a stop or crash they go on their next login. A boss left in
  the chunks by a crash is removed when the next fight places a new one.
- **Nobody on the island without the fight.** While the boss is undefeated, a Survival or
  Adventure player inside the footprint whom no fight holds is sent to their way back, or
  to world spawn if none is recorded: at login, and otherwise within a second (the check
  runs every 20 ticks). That covers a player who stayed after a stop and one who came by
  another way than the portal, such as an old return gateway from the outer islands or a
  command; they start no fight and need not have the key. Players elsewhere in the End,
  on the outer islands or the main island beyond 72 blocks, are left alone. An operator
  taken there by `/ew end enter` may stay until they leave, log out or a fight
  begins. During the fight the server checks the island every tick in every game
  mode. Only registered fighters and their fallen teammates can stay.

**Commands** (`/ew end`).

| Command | Who | Effect |
| --- | --- | --- |
| `status` | Operators | Layout (with what holds it, if anything), defeated or not, whether the intro's dragon is dead, the way home and gateways, the fight (and how far its intro has got), ways back held |
| `portal` | Operators | Also `/tp endportal`. Face the intact frame in the nearest Overworld stronghold, even before it has eyes. Checks all twelve frames and room to stand. Leaves the caller in place on failure. Fighters and fallen spectators cannot use it to leave the fight. |
| `enter` | Operators | Inspect the island while no encounter is running. Records the return point and teleports you to the arrival spot. |
| `begin` | Operators | Starts an idle encounter in Survival or Adventure above Peaceful. Refused during an intro or fight. |
| `intro` | Operators | Starts the short intro. During a running encounter only an operator on the standing roster may restart the scene. |
| `intro full` | Operators | The same with the full scene, the dragon included, whatever the saved state |
| `reset` | Operators | Ends any fight, makes the boss undefeated, closes the way home and the gateways the mod opened |
| `layout` | Operators | Checks the island and lays the arena out again; stops if block entities stand in the way. Not during a fight; after the win it refuses and says what `force` would do |
| `layout force` | Operators | Lays it out regardless, breaking block entities as a player would (contents drop); after the win the way home stays open |
| `leave` | Anyone in the End | Takes you to your way back |

**Owners.**

| Concern | Owner |
| --- | --- |
| Floor, skirt, pillars, way home basin | `art/end_island/build_layout.py` |
| Geometry (in step with the builder) | `end/EndArena` |
| No dragon fight, no spikes, start-up | `end/EndTakeover`, `mixin/EndDragonFightMixin` |
| Laying out, protection, way home, gateways, record, moving players | `end/EndArenaManager` |
| The client's copy of the protection | `EndArenaManager.GuardPayload`, received in `ElementalWandsClient` |
| Portal rules, stronghold shortcut and ways back | `end/EndGate`, `end/EndPortalTravel`, `mixin/EndPortalArrivalMixin` |
| Roster, fight lifecycle, recovery, mobs | `end/EndEncounter`, `mixin/EndArenaSpawnMixin` |
| Explosions | `mixin/EndArenaExplosionMixin` |
| The seam with the boss | `end/EndFighter` |
| Commands | `command/EndCommands` |

**Verification.** `py -3 art/end_island/build_layout.py --check` verifies the tiles. The
fixture `end/EndTakeoverSmoke` (in the test source set) runs through
`integrated_fixture_host.init.gradle` with `-PfixtureMain=com.anton.elementalwands.end.EndTakeoverSmoke
-PfixtureReceipt=END`. Simulated players first face a stand-in boss to test
portal refusals, arena protection, the spectator boundary, retained items and
XP, and game mode recovery on a wipe, victory or interruption. They then face
GREED. An ally enters mid-intro, both skip, a late ally is turned away and a
fallen spectator leaves early. The test checks the real boss's eligibility
rules before and after that death. Add `-PfixtureWorldgenSeed=813` for a generated stronghold and a
landing beside a real frame. The flat world checks that a missing stronghold
leaves the caller in place. It checks the client's copy of the protection flag only on the
integrated host. It shows the rules in a fresh hosted world, not how the island looks.

**Not built.**

- The five-shard key (`EndGate.mayEnter` lets everyone through).
- Rewards and a hint at the portal while a fight runs.
- The fallen pillars' look and the floor's pattern have only been seen in the builder's
  rough picture, not in the game.
- Mods that rework the main island or the dragon fight will clash; that is accepted
  (design notes) and belongs on the mod page.

## The fight

Damaging spells in both phases can break [player summons](spells.md#boss-attacks-and-summons)
on contact. The copy still aims at players. Breaking a summon never feeds its
Sentry Bloom or heals its Thornbite. Gravity Well breaks summons only at the burst.

Phase one has ten spells. At half health the copy changes to its floating body with
tentacles and gains five ink moves.

**Summoning.** `/summon elementalwands:first_wizard` makes a copy that fights on a round
floor as wide as the End's, centred where it was summoned, against any Survival or
Adventure player within 34 blocks, and wears the nearest one's skin. In the End the
encounter makes it (`EndEncounter.setBossFactory`, registered in `ElementalWandsMod`)
and starts it with `startFight`.

| Command (operators only) | Effect |
| --- | --- |
| `/ew wizard fight` | The nearest copy within 64 blocks fights whoever is nearby |
| `/ew wizard calm` | It stands passive and drops the spell in hand; what it already cast burns out |
| `/ew wizard move <name>` | It casts that one move at you, then stands passive. It only hurts in Survival or Adventure; a move that is not built is refused, and so is an ink move before phase two. A rehearsed Hollow Purple ignores its health and wait |
| `/ew wizard phase two` | It is brought down to half health and the change to phase two starts as soon as the move in hand allows, fighting or passive (a passive copy plays it, then stands passive in phase two); its cinematic takes the camera of every player in the fight |
| `/ew wizard status` | Its phase, move in hand, health, lingering effects, roster and the moves built |
| `/ew wizard stop` | It stands passive and everything it left is cleared |

The names are `fireball`, `meteor`, `sky_shear`, `waylay_dash`, `stone_wall`, `faultline`,
`thornbite`, `sentry_bloom`, `blink_rift` and `gravity_well`, and phase two's `slam`,
`sweep`, `leap`, `flame` and `hollow_purple`.

**The copy.** It is the player's size (the design's wizard duel) and holds the Wizard's
Wand in the skin owner's main hand.

- **The skin is carried, not looked up.** The copy holds the owner's profile in synced
  data, as the vanilla mannequin does, and clients resolve it through the game's skin
  cache. It keeps the skin for the whole fight, slim arms and outer layers included, when
  its owner dies or logs off.
- **A plain skin with ink floating round it** (`FirstWizardRenderer`, `client/blockink/CopyFx`;
  the developer asked for the skin left alone, Nov 18). The skin is drawn as the player's
  own, with nothing over it. Once the wand appears, droplets of the same sky ink drift up
  from the body. About one in seven catches the violet light. During a cast,
  pulses of ink take a curved path from the wand hand to the gathering spell.
  Both the limbs and the spell sample the same hand and tip positions each frame.
- **It stays findable.** The skin is never lit below block light 10, so the copy reads at
  midnight, and the violet motes are drawn full-bright.
- **Spell materials.** The boss uses 16-pixel textures. Orange hooks travel up Fire,
  pale streaks travel across Wind and leaf veins hold still on moving Nature pieces.
  Ink seeps into the joints of the player's [Quarry Stone](art-and-assets.md#stone-textures)
  masonry and caps the spikes. The linked arms, wound and fading spells use the intro's charcoal and plum shades.
  `InkFloor` draws the same textured folds as the sky under Blink Rift, the dash wake,
  melting arm and landing splashes. Small amethyst highlights break along their edges.
  Charged joints, active spells and Space's glass keep their brighter accents.
- **Cast poses.** The grounded copy shifts its weight before it throws. It tips back as it
  lobs a Meteor, steps into Faultline and turns a shoulder through each Sky Shear cut.
  The feet counterbalance the stroke and the gaze stays close to the target. The stance
  mirrors with the owner's casting hand until the left arm tears away. In the air
  the hips bank into a turn and the boots and wand follow the shoulder. The copy
  moves out of view when the first-person camera is inside it after a direct Leap.

**Free between spells** (`FirstWizardCombat`). It holds a middle distance from its target
(7 to 15 blocks): it walks in when further, backs off when nearer, and strafes between,
changing sides every two to four seconds and at the floor's edge. It steers straight, with
no pathfinding, turning at most 12° a tick. A sprinting player outruns it. It stands still
while a spell forms. Nothing staggers or interrupts it (the `WandBoss` rule).

**It never leaves its floor.** It keeps itself 1.5 blocks inside the edge and is set
straight back if anything puts it outside; every spot a spell picks is clamped inside too.

**How it chooses** (`FirstWizardRules`). When its gap runs out it weighs every built spell
whose range holds its target's distance, tilted by what the target just did, and picks one
by chance. It never casts a spell three times running, and seldom twice. Nothing fits
(only spells out of range are built): it moves and looks again a quarter of a second later.

| Spell | Element | Meant for (blocks) | Weight | Built |
| --- | --- | --- | --- | --- |
| Fireball | Fire | 6–34 | 5 | yes |
| Meteor | Fire | 8–40 | 3 | yes |
| Sky Shear | Wind | 4–22 | 4 | yes |
| Waylay Dash | Wind | 8–30 | 3 | yes |
| Stone Wall | Stone | 6–30 | 2 | yes |
| Faultline | Stone | 10–26 | 4 | yes |
| Thornbite | Nature | 0–14 | 4 | yes |
| Sentry Bloom | Nature | 6–40 | 2 | yes |
| Blink Rift | Space | anywhere | 1 | yes |
| Gravity Well | Space | 6–28 | 3 | yes |

What the target just did tilts the weights:

- **Crowding it** (anyone within 4.5) favours Thornbite and, in phase one, strongly favours Blink Rift.
- **Running at it:** Faultline, Sky Shear, Stone Wall. **Running away:** Fireball, Waylay
  Dash, Gravity Well.
- **Standing still** for 1.5 s: Meteor, Faultline. **In the air:** Fireball up, Sky Shear
  down (they would jump it). **Eating or drinking:** Fireball, Meteor, Waylay Dash.

**The opener** is the skin owner's element's: Fireball for Fire (and for no element), Sky
Shear for Wind, Faultline for Stone, Thornbite for Nature, Gravity Well for Space. While
that spell is not built it opens with the nearest built attack: the same element's other
attack first, then the nearest in the table. Blink Rift only moves the copy and never
opens the duel.

**Combinations.** The design's three are scripted follow-ups, cast 0.15 s after the first
when it is built: Stone Wall then the Fireball (75%), a Gravity Well then a Meteor
centred on the well, landing while it still pulls (50%), Blink Rift then Thornbite in
phase one (70%). Faultline can lead into a Fireball (50%). In [phase two](#phase-two),
the copy reads the distance again after Blink Rift or Leap.

**Gaps** between spells are 0.45 to 0.9 s alone. Each player after the first shortens them
by 15%, up to four players (the roadmap's co-op pressure).

**Targets in co-op.** It keeps its target through a spell and its scripted follow-up, and
through a Blink Rift to whatever it casts next, so it attacks the player it blinked to or
leapt at (`FirstWizardRules.keepsTarget`). Otherwise it picks again when the spell ends,
never the player it just cast at; nearer players are likelier. A puff of ink over a
player's head marks a new target.

**A spell's parts.** A cast forms in the open for at least half a second before release.
Its aim can lock at any point during that windup. A sidestep after the lock can dodge
a narrow strike like Thornbite. Sprint clear of Faultline's three cracks and jump
the low blades of Sky Shear. Projectiles, burning ground, falling meteors, flowers
and wells can outlast the cast. If the copy loses its targets or is calmed during
a windup, the warnings for that spell disappear. A wave already in motion still
travels to the end of its path. All hazards clear when the fight ends, the copy
dies or is removed, or the server stops.

**Damage** is decided on the server, by the spell, and only to players the encounter
admits. It is sized like the Pyre King's for plain diamond to netherite armor: a heavy hit
(21 raw) costs about 8 of 20 health there, a medium one (16) about 5.5, and a second on
lingering ground (8) about 2. Spell hits use `first_wizard_spell`, which a raised shield
stops (and is knocked aside for 3 s); lingering ground uses `first_wizard_ground`, which
ignores shields. Neither is fire damage, so Fire Resistance does not help.

**Fireball** (`entity/firstwizard/spell/FireballSpell`). The copy rises and looks up as ink gathers above its head.
In phase two, two arms lift the shell and a third sweeps over it to throw. The ball
swells to 3 blocks across in 1.2 s, taking fire's colour from a fifth of the way in. Its aim locks a quarter of a second before the throw, leading a moving target
by where they will be when it arrives. It flies at 16 blocks a second toward their feet and
on past to the floor if they have stepped aside. The body it touches takes a heavy hit;
anyone else within 2.5 of the burst a medium one. The burst leaves burning ground 5 blocks
across for 5 s: low licks of flame for its first half second, then flames that burn on
contact and once a second. The flames are the copy's own, drawn by its client drawer from
the Fire kit's cubes with violet tips. The curling tails shed ink and part near the
camera. The shell and its burst follow the projectile's interpolated position. The
burning ground uses no real fire blocks, so nothing spreads or catches fire.

**Meteor** (`entity/firstwizard/spell/MeteorSpell`, drawn by `client/blockink/MeteorFx`). The
copy throws a knot of fire skyward. After the change two tentacles plant wide and the third
slings the knot up as the clone snaps back. Watch where it throws, then
move out of the falling cinders. They drift through the air around the locked impact point
while the full meteor is still high overhead. The meteor is 16 blocks across and takes three
seconds to fall. A Gravity Well combination puts it over the well. Impact deals a heavy
hit within 4.5 blocks and a medium hit out to 9, then the inner area burns for 4 seconds.
A sprint from the centre clears the blast. Hot seams split the tumbling crust into
plates. At impact the plates buckle and scatter. Debris near the crosshair shrinks
in first person so the well's last pulses stay visible underneath.

**Sky Shear** (`entity/firstwizard/spell/SkyShearSpell`, drawn by `client/blockink/SkyShearFx`).
Three crescents fan out over the copy for 0.9 s, turning from ink to Wind's pale
colour. The copy cuts across, down and back, releasing them 0.7 s apart. The pitch rises with each release. Each blade aims at
where its target stands as it leaves. It drops to the floor in front of the copy,
widens to 14 blocks across over its first few blocks and runs along the floor at
20 blocks a second for 40 blocks or to the floor's edge,
then falls apart into ink. Each has a solid pale rim at its front, see-through air behind,
a band of ink behind that over a flat ink shadow, and echoes trailing it that cool through
purple to ink and splat on the floor. A crescent strikes a player whose feet are less than
0.6 over the floor as it passes, a medium hit once per crescent; nobody shelters anyone.
**Jump it**: a jump started 1 to 6 ticks (up to 0.3 s) before a crescent reaches you clears
it; earlier or later does not. The same timing clears all three, and a player who jumped one
too late lands with a tenth of a second to spare for the next. Sidestepping does not work:
they are as wide as a third of the floor. The gap is longer than the "under half a second"
first asked for, because a vanilla jump lasts 0.6 s: closer crescents could not each be
jumped, one late jump would doom the next, and the hurt cooldown would swallow a hit.

**Waylay Dash** (`entity/firstwizard/spell/WaylayDashSpell`, drawn by
`client/blockink/WaylayDashFx`). Its line is fixed as it begins: through its target and 10
blocks past, 12 to 26 blocks long, ending inside the floor and short of anything solid. For
half a second wind folds inward behind the copy along the fixed heading. Its wand draws back,
then it crosses that distance in 0.4 s and ends facing back toward its target. Two
sails of wind fold in for the rush and flare on either side as it brakes.
Anyone it passes through takes a medium hit, once. Its path stays a low wall of churning
wind and ink two blocks wide over a pool of ink, pale where it has just passed and cooling
to black; it arms half a second after the dash starts and burns like lingering ground for
3 s more (a `GroundZone` strip). **Sidestep as the wind gathers**, then leave the wake
sideways: one step leaves it. It is also how the copy closes on a player who runs away.

**Blink Rift** (`entity/firstwizard/spell/BlinkRiftSpell`). The copy pulls an opening
in the ink in front of its chest. Three upright folds close over the arrival pool in
half a second. The folds peel outward as the copy appears and drain into the pool. When crowded the copy goes to the spot furthest from
everyone. Otherwise it can blink 5 to 7 blocks behind its target to set up Thornbite
in phase one or a tentacle strike in phase two. The blink itself does no damage.
Clients snap it to the arrival rather than sliding it across the floor.

**Gravity Well** (`entity/firstwizard/spell/GravityWellSpell`, drawn by
`client/blockink/GravityWellFx`). A dark orb of Space's colour forms out of ink over the
copy's head for 0.9 s and is lobbed in a one-second arc to where its target stood as it was
thrown. At the landing, fragments spiral through the air toward a hovering ink core from as far as
11 blocks away. For 4 s it pulls everyone within reach. Over the next 0.8 s the core
rises and three blue-white pulses run through the tightening spirals. The burst
deals a heavy hit within 5 blocks. A queued Meteor lands just before the first
pulse. A recent hit from its burning ground can reduce the damage from the burst. Run or dash away from the core while it pulls. The pull
is added on each player's own client to their movement, through the Guardian's pull
payload, so input still counts: walking outward loses ground, sprinting outward gains a
little, and a dash, blink or leap gets out easily. One well at a time.

**Stone Wall** (`entity/firstwizard/spell/StoneWallSpell`, drawn by `client/blockink/StoneFx`;
its block `block/FirstWizardWallBlock`). A lintel of five stones assembles over the
caster. They fan out high over the target and sink into the first row behind them
as the one-second windup ends. The wall rises a row a tick, 5 tall and 2 thick. The three Quarry Stone block variants have seams of ink and violet. They stop players,
their spells and the copy's own (its Fireball bursts on it). It fills only air, so the
floor and anything a player placed are never replaced. A player on the line as it rises
takes a medium hit and is set down on the nearer side. It stands 6 s, ink running down its
faces, then crumbles from the top into stone that cools to ink as it falls and splats.
Players cannot mine or blow it up anywhere. Stopping the fight, the copy's death or removal
and the server stopping take it down at once; after a crash each block clears itself, by a
block tick saved with its chunk (a running wall holds its blocks in memory, so a newer wall
on the same cells is never taken down by an older one's tick). Pass the airborne stones
or go around an end before the wall rises. Its follow-up Fireball travels down the open lane.

**Faultline** (`entity/firstwizard/spell/FaultlineSpell`, drawn by `client/blockink/StoneFx`).
Three stone teeth rise and two cracks follow the aim for 0.4 s. On the heavy beat the
teeth flash, chips lift and the floor splits down the middle. The three tips
hook the teeth and drive them down together. **Sprint sideways when the
cracks stop turning.** The line holds for 0.8 s before the teeth punch down. Waiting
for the wave is too late up close. A normal jump still gets caught.

The spikes run at 30 blocks a second, widening from 5 blocks across at the copy to
12 at 50 blocks out. Stone Wall and other solid cover stop the lanes they block.
The server sends the reach of all eleven lanes as cover changes, even after
the aim locks. The cracks trace the exposed edges, including gaps behind
narrow obstacles. The warning stays visible on reduced particles. At launch
the server freezes those distances for both the spikes and the hit test.
A hit deals 16 raw damage once and throws the player high into the air.
The player lands safely even if a teammate kills GREED during the throw.
Protection ends on that landing, after five seconds, or if the player dies,
changes worlds or disconnects. The copy recovers 0.2 s after launch and can
follow with a Fireball while the spikes are still travelling.

**Thornbite** (`entity/firstwizard/spell/ThornbiteSpell`, drawn by `client/blockink/ThornbiteFx`).
The player's stepped flytrap and braided vines at boss size, in the boss's painted leaf and petal colours
(`NatureInk`, the frame's `nature` mesh). For 0.8 s it gathers out of ink over the copy's wand,
just above and ahead of its head, and takes Nature's green as it grows into a mouth 3 blocks
across, turning with the copy toward its target. Its aim locks 0.2 s before the lunge, on the
line to where the target stands then. After the change two arms pull the jaws apart
and one feeds the vine forward. It lunges up to 16 blocks along that line in about a
third of a second, dropping to body height by the target's distance, and snaps on the first
player within reach: a heavy hit. A bite sends a pulse of gold back along the vines, and when
it reaches the copy it is healed by 4% of its maximum health, with sap leaves and gold spiralling
up round it. A miss, a shield or a wall heals nothing. It holds shut a moment and draws back,
the vines and then the mouth cooling through purple into ink. **Step off the line after the
lock**: from 5 blocks a walk is enough, from 3 a sprint. After Blink Rift lands behind a
player it is the follow-up: the bite then comes from 5 to 7 blocks behind them, with the
same 0.8 s of forming to turn and move.

**Sentry Bloom** (`entity/firstwizard/spell/SentryBloomSpell`; the flower
`entity/firstwizard/InkBloomEntity`, drawn by `client/renderer/InkBloomRenderer`; the rest by
`client/blockink/SentryBloomFx`). A bud forms for 0.8 s. In phase two a low hook
scoops it up between two spreading petals. Its spot is fixed at 0.5 s and the bud is
lobbed there in a high arc: 9 to 13 blocks from the copy, off to one side of its target and as
far from every player as the floor allows. A flower about 6 blocks tall unfurls there over
1.5 s: the player's Sentry Bloom head mesh at about 3.4 times its size on a tall stem of the
player's square beams, stained with ink from the floor up behind a violet line. It then spits a
seed every 1.5 s at a player it has a clear line to, taking turns in co-op, its head nodding
toward whom it will shoot. Seeds fly straight at 12 blocks a second and lead a moving target;
a sidestep dodges them. A seed that hits is a light blow (the lingering ground's 8) and stores
2% of the copy's maximum health in the flower, up to 10%: five sockets up its stem light gold
one per hit, the light climbing from the roots, so how full it is reads from across the arena.
**Break it.** The golden centre splits, and the petals tumble from the last
angle of the flower's head. It is a hostile mob to the players' spells, weapons and their own Sentry Bloom
flowers, with 50 health (30 more for each player after the first), and only the fight's
players can hurt it; it cannot be moved. Broken, its petals tear off, its light falls dark and
everything it stored is wasted. 12 s after it opens a flower still standing delivers: what it
stored flows in an arc of gold into the copy and heals it (breaking it while it flows still
wastes it), and it wilts into ink. One flower at a time, and not again for 20 s after one ends;
that wait is one of the fight's leftovers, so stopping the fight clears it.

**Around the fight.**

- A purple boss bar shows its health under its glitching name ([below](#its-name-and-nameplate)).
  `FirstWizardRules.health` sets solo health to 850, plus 15% for each player after the first, the
  [share every boss uses](progression-and-controls.md#boss-health-in-a-party).
- **In the End** it fights its roster only, and only they can hurt it.
  The starting roster determines its health for that attempt.
  `fightComplete` is true once it has died fighting. `stopFight` stands it passive and
  clears everything it left.
- **Summoned**, it grows to however many players are near, and with nobody near for 10 s
  it resets to full health and waits.
- A saved copy keeps its skin and floor. One that fought for the End loads passive and
  waits for its encounter.
- A death sound plays when the copy dies. In [phase two](#phase-two)
  the three tentacles recoil and the body sinks into ink.
- Phase two is below.

### Its name and nameplate

The developer named it GREED on December 10, 2026, and asked for the name to glitch.

- **The name glitches.** Where it first shows it reads GREED, then its letters turn one by
  one into Minecraft's obfuscated text, which changes every frame, and it stays that way
  (`GreedName.Reveal`). On the boss bar it holds 1.5 s and the intro's title card, which fades
  in, holds 2 s; both scramble once first and lose a letter every 3 ticks, the card wholly
  glitched 2.6 s in. Over the copy's head it only flashes, so players just about see it (the
  developer, Dec 11): a quarter of a second readable, then a letter a tick, gone within half
  a second. The bar starts over each time it appears to someone after nobody saw it; the
  nameplate, the first time each client shows that copy (in the intro, as the card starts:
  below). In chat (death messages, the End encounter's messages, portal refusals) it is
  glitched from the start. Operator command replies keep "First Wizard".
- **A player's nameplate, glitched** (`client/GreedNameplate`). Over the copy's head, in the
  form of a player's: the name, and above it "[emblem] Element · Level N" (as in
  [progression](progression-and-controls.md)). Only "Level" can be read. The name is pale
  violet; the element and the number scramble in ink violet; the emblem is the emblem font's
  glyphs scrambled, so it flickers between emblems of the same width.
- **The tell.** From the moment a spell starts forming until a quarter of a second after its
  release, the upper line shows that spell's element clearly, with its own emblem and colour,
  as a player's does: Fire before a Fireball or Meteor, Wind before Sky Shear or Waylay Dash,
  and so on, including Blink Rift (Space). A follow-up shows its own element as it forms. Phase
  two's ink moves have no element and keep it glitched.
- **It forms in the intro** (the developer, Dec 10). As the pour builds the copy's arms and
  head (from 70% formed, about 66 s into the full scene), both scrambled lines fade in.
  The letters of "Level" settle one at a time. The close-ups of the catch and the face
  leave the plate out of frame. On the cut to the title it flashes GREED for five ticks,
  then fades as the larger letters take over beside the copy. It returns scrambled as
  the camera pulls away. The boss bar gets its own reveal when combat begins.
- **When it shows.** As a player's nameplate: within 64 blocks, not with the HUD hidden (F1)
  and not while invisible. Not during the change at half health or another boss's cinematic.
  It sits over the copy's box, which in phase two covers the floating body.
  In combat the letters stop growing at HUD size. As the plate approaches the
  boss bar, the scrambled rows fade. If only one row fits, an active element
  warning takes that space. The intro keeps the full two-line reveal.
- **Drawn over the ink, full-bright.** Unlike a player's, it is drawn just after the boss's
  ink effects (in the same stage, `BEFORE_TRANSLUCENT`, registered after `InkEffects`) without
  depth, and is never dimmed by the dark. Drawn as a normal label, the spells forming over the
  copy's head (the Fireball, the Gravity Well) and its tentacles hid the very line that tells
  what is coming, and at midnight the text was dim. So it also shows through walls at full
  strength. Loose particles drawn later can still cross it.
- **Owners:** the name's timing, its glitched text and the tell's window are
  `entity/firstwizard/GreedName` (common, so the server builds the bar's name with it); the
  nameplate is `client/GreedNameplate`, drawn by `client/renderer/FirstWizardRenderer`; the
  card is `client/FirstWizardIntroClient`; chat goes through `GreedName.inline` in
  `end/EndEncounter` and `end/EndGate`, and the entity's own name is glitched in
  `FirstWizardEntity.getDefaultName`.

### Phase two

At half health its left arm falls off, its left flank swells and bursts, and three tentacles
come out of it (the developer's idea; reasons in the
[design notes](../design/first-wizard.md#phase-two)). The face and the wand arm stay human:
the wand and the ink limbs cast together. The wound is always her left and the wand is in
her right hand from the change on, whichever hand the skin's owner uses (the developer, Nov 19).

**The change** (`spell/PhaseChange`) starts when the fight reaches half health.
`FirstWizardCombat` controls when the current spell can give way to the cinematic.

- In phase one its health never goes below half, however hard the blow (a `/kill` excepted):
  it is held there until the change begins, which is when the spell in hand has finished.
  Nothing hurts it while the change plays, cinematic, tell and sweep alike.
- **The fight pauses.** As it begins, everything phase one left is cleared at once (burning
  ground, a falling meteor, a well, a wall, a flower, a follow-up that was coming), so nobody
  is hit by it when control returns. Everyone in the fight watches a cinematic
  (`FirstWizardChangeScene`): their camera is the scene's, the HUD gives way to a letterbox,
  their body is held where it stood and turned toward the copy (a player caught in the air
  sinks to the floor, and none of it is a fall), they cannot be hurt (only `/kill` and the
  void reach them), and they cannot hit, cast or use anything. The copy turns to face the
  players' middle and holds still.
- **The cinematic,** 17 seconds (`PhaseChange.CINEMATIC`), in eight shots: the blow throws it
  back; its left arm is wrenched back and out and jerks in twitches while ink beads out of the
  seam at the shoulder; the arm comes away from the socket on strands of ink that stretch and
  snap, drops, tumbles and lands by her feet (a real arm in the skin, sleeve included), lies
  there a moment, darkens through a bruise of violet into ink and melts into a pool that
  soaks into the floor. Then her left flank swells in five slow surges on a heartbeat, lumps
  of her own shirt pushing out of her side with veins of ink under them and ink oozing
  through; as it swells her head bends slowly to her right, away from it, further than a neck
  goes (a 68° peak), the camera holding on her face. The wound splits with a spray
  of ink. The camera pulls back as three tentacles unfurl in succession, then drops
  low as the body lifts. Player models stay out of these close shots. During the
  last second the view arcs around the copy and returns to the watcher's own
  camera, including their chosen third-person perspective.
- **Skipping.** Hold Sneak for 0.8 s. The view glides back over 0.4 s before
  that client's vote goes to the server. The watcher stays held while anyone
  else is still watching. If all watchers skip, the clock advances to the end
  of the cinematic and the full windup of the opening Sweep follows.
- **Who watches.** The End party is fixed at the start of combat. A player
  approaching a summoned copy mid-scene watches from the current beat.
  One who leaves the fight (logs out, dies, goes to another world, stops being a fighter) is
  let go at once and never rejoins held; with nobody left fighting the copy is in phase two at
  once.
- **Then the fight resumes.** A fifth of a second after control returns, the three arms wind
  into a whip on the copy's left and extend to full reach. The whip sweeps a full circle in a second
  and a half, 9 blocks out, starting on its left. Feet below 0.6 as it passes take a medium
  hit: **jump it**. Under its arch (within 1.5) is safe, as under the Pyre King's chain. Each player can be hit once by the sweep.
- Phase two begins when the sweep is done, 20 seconds after the change began. Cut short (the
  fight stopped or calmed, the copy removed, everyone gone, the server stopping) the
  cinematic lets everyone go first and the copy is in phase two at once, never between. A copy
  saved during the change loads in phase two; one saved while held at half health loads held,
  and changes when it next fights. A summoned copy that resets goes back to phase one.
- The phase change has a crack at each big twitch, a wet tear and snap, a thud as
  the arm lands, a heartbeat under each surge, the neck cracking, and the burst.

**The body.** Drawn by `client/renderer/FirstWizardRenderer` (the model, the torn arm, the
swelling, the head, the wound's ink), `client/blockink/ChangeFx` (the ink at the shoulder, the
strands, the melting arm's pool, the ink oozing from the swelling) and
`client/blockink/TendrilFx` (the tentacles and the wound, with `TendrilRest` for the floating pose,
`TendrilMoves` and `ElementalGestures` for casts and `TendrilRecovery` for the movement between them), from `client/blockink/WizardBody`.
During the change everything comes from the baked track
(`FirstWizardChangeTrack`), on the change's synced clock, so everyone near sees the same body
whether or not their camera is in the cinematic.

- **The arm** is drawn on its own from the snap, the skin's arm and sleeve in the skin, where
  the track has it; as it melts it is tinted dark and flattened into the floor.
- **The swelling** is three boxes of the torso's own skin (they take the texture of its left
  half, so the shirt itself stretches) pushing out of its left side, the torso widening toward
  them, under a veins layer (`art/first_wizard/build_ink.py`, `first_wizard_veins.png`) that
  darkens in as it swells.
- **The head** stays bent to her right through phase two, at about 46 degrees (a little less
  than the cinematic's peak, the face still readable), the neck slipped toward that side, and
  twitches now and then (every eight to eleven seconds).
- **The wound.** From the burst her left arm is gone, the torso narrowed toward the wand arm,
  and its left side covered in ink with a ragged violet edge (the wound layers from
  `art/first_wizard/build_ink.py`, one per arm width). The rest of the skin stays plain; the
  motes float round it as in phase one.
- **It floats** (the developer, Nov 18). Nothing carries it: it hovers 0.9 off the floor with
  a slow bob, its legs hanging relaxed. Its box grows to 0.8 wide and 2.7 tall to cover
  the floating body. Leap, Fireball and Hollow Purple raise the attackable entity itself. It drifts rather than walks: the
  server eases it into and out of each move, at up to 5 blocks a second (its walk was 4.3),
  and it holds 3.5 to 8 from its target (7 to 15 in phase one). A sprint still outruns it.
- **The three ink limbs** grow out of the left flank. Each arm has eight
  square blocks that narrow in steps, with a raised cuff near the end of each
  block. The ink runs from the dark wound through a plum elbow to a thin
  wet edge on the last three blocks, visible against the End sky.
  `TendrilSkin` keeps the same faces on the outside through each bend,
  even on a vertical strike. At rest one arm hangs forward and low, another
  curls behind the shoulder and the third arcs above the head. Their elbows
  lead and their tips curl back on separate beats.
- **Casting.** A glint runs outward along the joints and holds at the tip on release.
  Facets facing a held flame, star or blade catch its colour. Hollow Purple's
  two outer arms carry separate colours until the stars meet.
  The floating copy can lean further than the grounded player. It draws up a leg under a
  heavy windup and trails its feet through the release. The skin and the tentacles'
  attachment share the same hip pivot, including during the change's full revolution.
  The shoulder draws in first. A tip reversing its grip winds around the
  outside of the bend. The wrists flex even when a tip holds a spell in place.
  Sky Shear sends three blades on separate beats with
  a crosscut, a downward cut and a backhand. Waylay Dash pushes off on two limbs and
  flares them to brake. Stone Wall hooks a lintel and shoves it away. Faultline
  begins with a raised boot and ends in a three-point strike. Blink Rift pulls
  a seam apart and threads the third limb through. Gravity Well winds two arms past one another at different heights as the
  clone counter-turns, then its third arm drives the core forward.
- **Timing and direction.** The client samples the joints from the current cast age,
  including the partial tick. After a landing, the floating hips follow the
  server's turn as the next windup begins. Aimed strikes use the cast direction or locked
  endpoint. The opening sweep and the combat Sweep follow the same angle at contact that
  the server uses to test a jump. The outlines, movement and lit joints draw at every
  particle setting.
- **Recovery.** After contact, the shoulder begins to unwind while the tips carry their
  momentum. `TendrilTrail` draws up to five small ink flecks in the last two
  blocks of a fast stroke. It clears
  its history on a cut or teleport. The arms settle over roughly a second. A
  follow-up picks them up mid-motion. The client keeps the outgoing pose relative to the wound so
  it follows the boss through turns and teleports.
- **Defeat.** During the existing death animation, the limbs recoil from their last
  visible positions, shed drops and drain back toward the socket. The copy sinks
  into the same folded ink as the intro. Only the client draws this final pool.
  The server clears the casts and hazards at death and opens the way home on victory.

**How it chooses in phase two.** After the full turn, the copy raises a Slam against
a nearby player, leaps at one 9 to 28 blocks away or flanks a more distant player
with Blink Rift. The same pursuit takes priority at range after two elemental casts.
It avoids forcing a flank when someone is crowding it or it just blinked.
The copy checks the range to the current player even during the short gap
in a combination. A ready Hollow Purple in range takes first choice,
then pursuit, then the queued follow-up. Two other moves must pass between Leaps.

The copy keeps all ten spells. Within 9 blocks they start at 30% of their normal
weight and crowding it no longer adds weight to Blink Rift. Its gaps are 0.65 of
phase one's. Leap (75%) and Blink Rift (70%) can lead into a quick follow-up.
The copy checks its current target again, including after a target switch in co-op.

- Stay close to the landing or slip behind it within 7 blocks and it uses Flame.
  The slow turn gives a player behind it time to strike back.
- Step to the side and watch for a low Sweep. It can also swing after a flank.
  An airborne player or one beyond the whip can draw a Slam instead.
- Outside 11 blocks it returns to the usual chooser. Each follow-up has its full windup.

| Move | Meant for (blocks) | Weight | Notes |
| --- | --- | --- | --- |
| Slam | 0–11 | 6 | More when the target is in the air |
| Sweep | 1.5–8.5 | 6 | More when the target runs at it or crowds it, less in the air |
| Leap | 5–28 | 5 | Extra weight at range, especially against a fleeing target |
| Flame | 0–7 | 2 | Mostly as the Leap's follow-up |
| Hollow Purple | 6–60 | — | Only at or below a quarter of its health, and not within 25 s of the last. It is not weighed: once it may come and its target is in range, it is the next move |

**Slam** (`spell/SlamSpell`). The clone arches back and lifts one leg as all three arms
twist overhead into a hammer. The arms turn with the chest until the aim locks,
then line up with the strike. **Step sideways** when it stops turning. The clone folds
forward into the blow. The elbow leads
the downswing, then the bound tips strike together along the locked heading, up to 12
blocks out. The tips hold at ground level for a beat while sheets of ink kick out
on either side. The hammer recoils along that line and the strands peel apart.

**Sweep** (`spell/SweepSpell`). The clone winds its shoulders toward the wound while the
arms tighten into a low whip. Its hips turn through the stroke and the legs swing across
as counterweights. Listen for the charge as the aim locks. **Jump the moving braid**
as it crosses you. The swing locks to the direction the copy has actually turned.
A short crescent traces the angles the braid has just crossed. The strands lift and
curl behind the shoulder on the follow-through.
The normal swing covers 200 degrees over half a second. The change's opening swing travels the full
circle. Both reach 9 blocks and pass above anyone within the 1.5-block inner arch.

**Leap** (`spell/LeapSpell`). All three tips plant around the copy as its body sinks. They
push off, spread into two high arcs and a trailing curl, then open into a
three-pronged claw as it descends.
The copy leads a moving target, fixes the landing 0.3 s before takeoff and spends 0.8 s
in flight. Longer jumps rise higher. **Move across its path as it commits.** The three
tips land at the edge of the 3.5-block impact, each leaving a ripple. The landing deals
a heavy hit, including to a jumping player.

**Flame** (`spell/FlameSpell`, drawn by `client/blockink/FlameFx`). The upper
limb bends its lit tip forward to form a nozzle. The other two pump alternately,
in time with the sound and each half-second pulse of damage. Three jets open
into a 9-block cone, breaking into orange coals and cooling to violet. The copy stays rooted and turns
at most two degrees a tick. **Circle behind its shoulder** while it breathes. The cone
deals 8 damage every half second for 2.5 s and ignores shields.

**Dragon's breath.** When the breath ends it leaves a cloud of cooled breath 5 blocks out along
the cone. This is a vanilla area effect cloud owned by the copy, radius 3, for 15 s.
Small plumes of ink with silver tips rise through grey-violet dust. They stay visible
with minimal particles. The cloud is harmless. A glass bottle used in it gives dragon's
breath and shrinks it. The spent Flame points to the real cloud by entity ID so the plumes
follow its changing radius, including when a player takes a bottle. Vanilla bottles a cloud whose
owner is the Ender Dragon, and `mixin/InkBreathBottleMixin` lets one owned by the First
Wizard pass too. It carries `EndEncounter.ACTOR_TAG`, so the End's encounter keeps it, and is
cleared with everything else the copy left (`Cast.adopt`).

**Hollow Purple, the finisher** (`spell/HollowPurpleSpell`, drawn by
`client/blockink/HollowPurpleFx`). Only at or below a quarter of its health, and not within
25 s of the last. The copy rises slowly and turns its face up. Two arms carry
red and blue stars into orbit. A cross of light marks their fusion. The third
limb sweeps the merged orb forward and down. Red and blue rings turn around a
stepped shell of the same dark ink as the sky. A final glint contracts with the
shell at the far end of the lane.
**Move across its aim as the stars meet.** The heading turns at most 0.6 degrees a tick
and locks 0.65 s before release. The orb rolls out in front of the copy at a third of
its full size and opens to 12 blocks across over its first 10 blocks
(its heart twice the player's, its shell above the player's) and rolls down the lane at 14
blocks a second (the player's flies at 26): 28 to every body it touches, once, a jump not
clearing it (about 12 to 13 of 20 in diamond or netherite). It breaks no blocks, and collapses
at the end of the lane. **Leave the lane**: far out, a sprint aside after the lock; close in,
by circling out while it forms, which the lane is too slow to follow.

The server resolves hits through `Cast.hit` using the damage in `FirstWizardRules`.
The same co-op targeting and health scaling apply throughout phase two. Stopping the
fight, killing the copy, or stopping the server clears its lingering spells.

**Adding a spell.** The `BossSpell` interface's Javadoc says what a spell must do and how
to add one: a class under `entity/firstwizard/spell/` with one line in `BossSpells`, a
drawer under `client/blockink/` with one line per effect kind in `InkDrawers`, and its
timings in the contract check and a case in the fight fixture. Its row in the move table
is already there. The Fireball is the example of a thrown spell; Blink Rift of one that
forms where it appears. `GroundZone` is lingering damaging ground, a disc or a strip, ready
for reuse.

**Owners.**

| Concern | Owner |
| --- | --- |
| Move table, chooser, opener, follow-ups, gaps, tuning | `entity/firstwizard/FirstWizardRules` |
| The fight loop, targets, steps, what spells leave | `entity/firstwizard/FirstWizardCombat` |
| State, skin, damage rules, the End's seam | `entity/firstwizard/FirstWizardEntity` |
| The floor's geometry | `entity/firstwizard/Arena` |
| What clients draw of a spell | `entity/firstwizard/FirstWizardEffectEntity` |
| The spell interface and registry | `entity/firstwizard/spell/BossSpell`, `Cast`, `Casting`, `Lingering`, `Timing`, `BossSpells` |
| Fireball, cast levitation, Blink Rift, lingering ground | `entity/firstwizard/spell/FireballSpell`, `CastLevitation`, `BlinkRiftSpell`, `GroundZone` |
| The copy's model and the wound's ink | `client/renderer/FirstWizardRenderer` |
| Ink effects, pools and dash wake | `client/blockink/InkEffects`, `AtlasMesh`, `InkKit`, `InkFloor`, `SkyMesh`, `InkDrawers`, `CopyFx`, `FireballFx`, `BlinkRiftFx`, `WaylayDashFx` |
| Painted elemental atlases and Sentry Bloom's grain | `art/first_wizard/materials/source.png`, `art/first_wizard/build_materials.py` (`--install`, `--check`) |
| Ink atlas, the swelling's veins and the wound's textures | `art/first_wizard/build_ink.py` (`--install` writes the game's copies; `--check` verifies them) |
| Stone Wall, Faultline; their drawer, block and stone atlas | `entity/firstwizard/spell/StoneWallSpell`, `FaultlineSpell`; `client/blockink/StoneFx`; `block/FirstWizardWallBlock`; `art/first_wizard/build_stone.py` (`--install`, `--check`) |
| Thornbite, Sentry Bloom; the flower; their drawers and Nature's colours | `entity/firstwizard/spell/ThornbiteSpell`, `SentryBloomSpell`; `entity/firstwizard/InkBloomEntity`; `client/renderer/InkBloomRenderer`; `client/blockink/ThornbiteFx`, `SentryBloomFx`, `NatureInk` (the frame's `nature` mesh with the boss's leaf texture) |
| Sky Shear, Waylay Dash; their drawers and Wind's colours | `entity/firstwizard/spell/SkyShearSpell`, `WaylayDashSpell`; `client/blockink/SkyShearFx`, `WaylayDashFx`, `WindInk` (the frame's `wind` mesh with the boss's wind texture) |
| The phase change, the ink moves and their geometry | `entity/firstwizard/spell/PhaseChange`, `SlamSpell`, `SweepSpell`, `LeapSpell`, `FlameSpell`, `HollowPurpleSpell`, `Tendrils` |
| The change's cinematic: its script (camera and body), its watchers, the camera on each client | `art/first_wizard/change/build_change.py` (`--install` writes `cinematics/first_wizard_change.json`; `--check` detects drift); `entity/firstwizard/FirstWizardChangeTrack`, `FirstWizardChangeScene`; `client/FirstWizardChangeClient`, `client/BossIntroCamera`, `mixin/IntroCameraMixin` |
| The changing and torn body, tentacles and wound; impact debris, breath and orb | `client/renderer/FirstWizardRenderer`; `client/blockink/WizardCastPose`, `WizardBody`, `ChangeFx`, `TendrilFx`, `TendrilRest`, `TendrilMoves`, `ElementalGestures`, `TendrilSkin`, `TendrilTrail`, `TendrilRecovery`, `TendrilFall`, `InkMovesFx`, `FlameFx`, `HollowPurpleFx`; veins and wound layers `art/first_wizard/build_ink.py` |
| Bottling the flame's cloud | `mixin/InkBreathBottleMixin` |
| Commands | `command/FirstWizardCommands` |

**Verification.**

- `./gradlew build` runs `checkFirstWizard` (`FirstWizardContractTest`): GREED's timing
  (readable first, a letter at a time, never back; the card and bar flicker once and hold at
  least a second; the nameplate's flash is gone within half a second) and that the tell shows every
  spell's element from its forming to just after its release and never an ink move's; every built spell's
  timings are in order and it forms in the open for at least half a second, the armored
  damage sums, the move table, the chooser (never three running, never a spell that is not
  built, never outside a spell's range), the openers, the follow-ups, the gaps, and that
  every aim point and blink spot is on the floor. `WindSpellsContract` holds Sky Shear to
  vanilla's jump (the window that clears a crescent, early and late jumps struck, three in
  step) and Waylay Dash's line, hit and wake to the floor. `NatureSpellsContract` holds
  Thornbite's warning, reach, bite and heal and that a sidestep after the lock clears it, and
  Sentry Bloom's seeds, store, health, cooldown and spot (on the floor, away from the player).
  `InkMovesContract` holds phase two: the change's beats (in order, with room, 12 to 18 s of
  cinematic, the tell only after control returns, the wound on the left), the baked track in
  step with them (its beats, the swelling surging on the server's heartbeat, the torn arm on
  the floor clear of her feet before it melts, the head's peak and phase two's bend, the
  camera above the floor and near her), its full sweep jumped at every bearing, each ink move's warning, dodge and armored damage, the Sweep held to vanilla's
  jump, the Flame's turn against a player behind it, Hollow Purple's lane against a sprint at
  every distance, its rarity (never above a quarter health or within 25 s), phase two's pace,
  pursuit, distance-based follow-ups and every line, circle and lane on the floor.
  `StoneSpellsContract` checks the sprint from rest after the lock, partial
  cover and the lane limits seen by a player joining during the wave.
  `TendrilRecoveryContract` samples the casts, contact with the ground and moving hit
  lines, the transition between poses even with a late update, the three grips,
  the skin's frame of reference and the history of a tip at different frame rates.
- The [fight fixture](testing.md#first-wizard-captures) exercises individual attacks,
  counters, the change and a free fight through both phases, including cleanup.
  In `coop-switch` GREED leaps at one player and aims Hollow Purple at a
  second moving player. The client checks the lock and launch against the server.
  The `flame-bottle` case checks the radius the client sees as a player bottles
  the breath. `phase-death` checks that the client sees the dying copy and that
  the copy, its spells and the cloud all clear. `leap-death` interrupts a long
  Leap at its apex and checks that nobody takes the landing hit.
  Test each spell with both the original and torn body. Compare the hand and tip
  positions from the side and the tells at the player's eye height. The stage uses
  a disposable world, a test skin and a Survival target with extra health.
- In the [sound and jump cases](sound.md#generated-sounds), the client moves on
  the recorded sound, including the Faultline dodge from rest at minimum range.
  `faultline-fireball` turns back after the second lock. `gravity-meteor` and
  `wall-fireball` use the fight's own delay between spells. Delaying Meteor
  until the well is open changes how the hurt cooldown overlaps the burst.
- `py -3 art/first_wizard/build_ink.py --check` (also in `tools/check_assets.py`).
- `py -3 art/first_wizard/build_stone.py --check` (also in `tools/check_assets.py`).
- `py -3 art/first_wizard/change/build_change.py --check` (also in `tools/check_assets.py`);
  the builder itself refuses a scene whose arm does not land and lie clear of her feet, whose
  swelling does not reach the burst, or whose head does not settle at phase two's bend.

**Not built.**

- Drops and rewards (parked).

## The intro

GREED first appears as the sky over the End. A low score follows the dragon,
the stolen breath and the reveal of the copy. See the
[design notes](../design/first-wizard.md#the-intro) for the staging.

**The living sky.** Before the first fight and after a wipe, a continuous sheet
of matte ink folds over the island. It spans roughly 416 blocks at full size.
Three jointed tendrils hang from the folds. Raised amethyst knots flank a dark
scar about 31 blocks above the floor. The scar is where the dragon's breath
lands, the countershot begins and the three strands descend to form the copy.
The ink spreads in ripples under the boots and flicks back up the forming legs.
Three folds peel away in succession, twist around the downpour and run into the
copy. The last strand reaches the wand hand. The sky stays clear during combat
and after a win.

`end/EndSky` tells each client in the End what the sky holds on arrival and
on changes. The waiting sky spreads back over three seconds after a wipe.
Within 400 blocks of the island centre, `client/blockink/EndSkyFx` draws
the sky in world space. The surface shares its inner row with the lip of the
opening. The camera can move under it while the lip parts. The scene clock
drives the bite and the folds, so an ally joining the intro sees the current pose.
The eastern arm strikes the stone, the western arm catches the wing and
the rear arm curls behind the dragon's tail. As the breath turns back,
the eastern arm recoils to clear the dragon close-up. Drops linger at the edges and dissolve higher over the flight
path. Reduced particles thin the drops and keep all three tendrils.
Below twelve chunks, only the sky mesh uses the twelve-chunk fog range.
The game still loads and draws terrain at the player's view distance.
Both edits start on the small mark that returns under GREED's name.
It opens from the centre after 16 ticks to cover the first pieces of
the island loading in. The camera and sound run from tick zero.
On the way through the portal, a fresh Survival or Adventure arrival
can see black for up to 16 ticks before the camera starts if Minecraft
dismisses the loading screen early. The server marks admitted fighters in
the waiting sky message. Visitors on the same block and wipes skip that cover.
At two to four chunks the camera follows the opening dive from below.
The dragon and the first lash on the island stay inside the fog limit.
The camera also moves in for the three folds to keep the copy in view.
Both camera paths use the same cuts. The client selects one at the start.

**The full scene** plays the first time in a world, while the dragon is alive.

| Seconds | Beat |
| --- | --- |
| 0–6.5 | The dragon folds its wings and dives under a whip. The arm hits the island at 4.7 s and sprays ink across the stone. |
| 6.5–12 | The second arm grips the right wing at 9.2 s. The dragon tears free over the player. A strand of ink snaps and leaves three streaks on the wing. |
| 12–14.6 | A barb uncoils from the closed seam. The dragon spits fire at 12.9 s and breaks the tip at 13.7 s. The sky recoils. |
| 14.6–18 | Ink travels from the wound to the shoulder. The wing buckles. |
| 18–22.5 | The wingtip scrapes the stone at 19.9 s. The dragon pulls up and draws fire into its throat. |
| 22.5–27 | Fire hits the closed seam at 23 s. It buckles under the blast for seven ticks, then opens its jaws around the stream. |
| 27–31.5 | The last fire reaches the opening. The dragon hesitates and tries to flee. |
| 31.5–32.4 | The jaws snap and the breath flies back wrapped in ink. |
| 32.4–39 | Six pulses travel down the jet. The dragon recoils on each hit, then loses one wingbeat after the other. |
| 39–43 | The death rays flare, contract around the chest and break into three streams of shards. |
| 43–47 | The sky draws the remains into the opening. |
| 47–51.5 | From behind the player, watch the seam close and bow toward the island. |
| 51.5–55.5 | Three strands twist down to the floor 18 blocks in front of the players. |
| 55.5–60.75 | Ink splashes and climbs the boots. One foot plants before the other. |
| 60.75–66 | Three folds fall on successive drum beats as the camera moves in behind the watcher. |
| 66–69.15 | The hood peels back to reveal a bowed head. A scrambled nameplate forms overhead. |
| 69.15–71.5 | The last strand runs into the open hand. The copy catches the wand and dips with its weight. |
| 71.5–74.5 | The copy looks up from its hand into the camera, wearing the first player's face. |
| 74.5–79.5 | GREED flashes above the copy and appears beside it. Its head tilts and its shoulder twitches as the letters break apart. |
| 79.5–82.5 | The camera returns to the player's current view and the fight starts. |

**The short scene** lasts 38.5 s on later attempts. Look up at the waiting
sky for 7.5 s, then watch the same transformation from the first downward
motion to the start of the fight.

**The dragon** uses the vanilla model and renderer on each client. It never
enters the server world, deals damage, breaks blocks or drops anything. A late
joiner gets the preceding flight path so the neck and tail already follow the
turn. Each wing can fold independently of the jaw and the other wing.
`DragonLight` follows the plates along the jaw and spine. A band of heat
moves up the throat before each blast. These highlights fade before
the vanilla death rays begin.
`IntroDragonPose` samples the right wing to attach the arm, the ink it
leaves behind and the spray of stone. It also samples the head to find
the throat and lips at each emission. Fire in flight keeps the positions
it left from. The short shot and the sustained jet both aim for the
source of the attack. The teeth stay hidden until the sustained jet lands.

The server saves the death at 34 s, during the strikes. The strongest rays
wait for the last recoil and reach three quarters of vanilla's death sequence.
A world whose vanilla dragon died before the takeover already counts as a
retry. The saved flag is `dragonDead` in `elementalwands/end.json`.

**What the server does** (`end/EndIntro`, owned by `EndEncounter`). It runs the clock;
holds every watcher where they stand, facing the forming spot, unhurt and unable to cast,
hit or use anything; keeps the copy on its spot (0.5, 64, 24.5), passive, wearing the first
player's skin from the scene's start, and impossible to hurt (only `/kill` reaches it); sets
how far it has formed (`FirstWizardEntity.formed`, synced) and saves the
dragon's death. When it ends the copy is whole and the encounter starts the fight with
everyone standing.

**Playback.** The server sets the start and end. Each client plays the camera,
sky, actor and score on the same fractional tick. The client absorbs one-tick
world clock corrections during a pan and seeks to the current pose on a large
jump. Camera cuts hold the last pose to the boundary. Inside the scene, the
End's light follows the breath, the burst and the wand catch when lightning
flashes are enabled. The ordinary End glow comes back with the player’s view.

The foreground player turns toward the dragon, then follows the descending
ink. If two arrivals share one spot, each sees their own figure there, even
while waiting after a skip. Players standing apart remain visible. The final glide ends at the game’s
camera, including third-person distance, direction and collision. In rear
view it clears the helmet. In front view at the portal it swings wide enough
to see the player and the copy together.

**The copy.** The renderer requests the player's skin before the first boot.
Each new row reveals both layers of that skin at their normal scale. Ink caps
the growing limbs and wraps the head until the face emerges. Both arm widths
and either casting hand use the same grip as the last strand. A left-handed
catch mirrors the close-up. By the return to play the copy has settled into
its ordinary stance.

**Skipping.** Hold Sneak for 16 ticks. The score fades and the camera dips
through black for eight ticks before the vote reaches the server. A player who
skips alone can look from their own view while the others watch. The server
keeps everyone held until all have voted or the scene ends. The copy then
forms completely and combat starts.

**Joining during the intro.** An ally who arrives through the portal before
combat watches from the current beat. The roster closes when combat starts.

**Cut short.** An operator reset, a reload, the server stopping, the copy removed or killed,
or nobody left watching (logged out, dead, gone) ends the fight as a wipe does, and the scene
lets everyone go first. An operator starting the copy's fight (`/ew wizard fight`) mid-scene
ends the scene and starts the fight properly. A copy left by a crash is removed when the next
fight places a new one.

**Owners.**

| Concern | Owner |
| --- | --- |
| The scene's script: camera, dragon, breath, pool, pour, forming, both versions | `art/first_wizard/intro/build_intro.py` (`--install` writes `cinematics/first_wizard_intro.json`; `--check` detects drift) |
| The track as server and clients read it | `end/EndIntroTrack` |
| The server scene, holding, the dragon's death saved | `end/EndIntro`, `EndArenaManager.dragonDead` |
| What each client's sky holds; the skip | `end/EndSky` |
| Starting it, late members, cutting it short, `/ew end intro` | `end/EndEncounter`, `command/EndCommands` |
| Camera, playback, lighting, title and skip | `client/FirstWizardIntroClient`, `FirstWizardIntroClock`, `BossIntroCamera`, `GreedTitle`, `GreedNameplate`, `mixin/IntroLightmapMixin` |
| Full and short sound cues | `client/IntroScores`, `client/IntroSoundPlayer`, [score and recordings](sound.md#cinematic-sound) in `tools/sound/midnight.py` |
| Dragon, wound and counterattack | `client/FirstWizardIntroDragon`, `IntroDragonPose`, `mixin/IntroDragonPoseMixin`, `client/blockink/DragonLight`, `DragonWound`, `DragonDuel` |
| Sky, tendrils, breath and transformation | `client/blockink/EndSkyFx`, `GreedSky`, `GreedSkyMotion`, `SkyLash`, `StolenBreath`, `SkyMesh`, `SkyPour` |
| Sky material | `art/first_wizard/intro/build_sky.py` exports `textures/misc/first_wizard_sky.png` |
| The copy forming | `client/blockink/CopyBirth`, `CopyForming`, `client/renderer/FirstWizardRenderer`, `FirstWizardEntity.formed` |

**Verification.** `py -3 tools/check_assets.py --only first_wizard/intro` checks
the baked track and sky material. `checkFirstWizard` checks the two edits,
camera cuts, flight and timing. Its mesh checks cover both particle settings,
wing contact, the barb breaking, the scrape, the jaw opening, the return
shot, the first boot and both grips.
The [Minecraft fixture](testing.md#first-wizard-captures) can record the full
scene, retry, skip and return to play. Its optional second player covers
joining in progress and voting. Use two clients to check each person's view
and network timing.
