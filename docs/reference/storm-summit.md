# Storm Summit

The Storm Roc's realm, with a playable two-phase fight that survival players reach from an
aerie on an Overworld peak, through the Roc's intro. The phase-change cinematic and the Roc's
death remain planned; the decisions behind the fight are in its
[design notes](../design/storm-roc.md).
The realm, the aerie and the encounter lifecycle live under `summit/`; combat lives under
`entity/roc/`; the aerie's placement is `world/StormAerieStructure`.

## The realm

`elementalwands:storm_summit` is a void world (flat generator, one air layer) with
overworld sky effects, a fixed late-morning sun (time 4500), skylight and no mob spawns.
Its biome has no precipitation, so real weather never rains on a fight or douses fire spells,
and clients ignore the Overworld's weather there: only phase two's storm changes the sky. Its biome gives a deep blue sky and a pale horizon. The summit's surface is
y=100 (`StormSummit.SURFACE_Y`), so the camera never drops into the lower sky's darkness.
Vanilla clouds sit at y=54, hidden under the mod's own sea of clouds.

Each slot holds one copy of the mountaintop:

- **The summit:** a round summit of flat, weathered rock about 107–123 blocks across, with
  one narrow promontory. The middle 44 blocks are bare. Fissures, lightning scars and snow
  drifts vary the surface; low boulders and a few lip crags stand toward the rim. No boulder,
  bone or feather stands across the arrival, where a called party lands in a line and each
  player's intro films low over the rock (`LINE_CLEAR` in the layout builder).
- **The cliffs:** under the rim, a short sheer drop gives way to a buttressed flank that
  meets the clouds 36 blocks down (y=64, `StormSummit.CLOUD_Y`).
- **The spires:** six of them, 22–29 blocks off the rim at summit height. Their capstones
  are 25–35 blocks above the summit and about 14 blocks across, sized for the Roc when it was
  drawn at 2.5 times its art study. It is now drawn at 1.25 times (`StormSummitLayout.ROC_SCALE`,
  a 34-block wingspan), so they leave it room. `StormSummitLayout.PERCHES` lists where it
  stands on each, home spire (due north, 35 up) first. It faces the centre from the far edge, with its tail over
  the back.
- **Windcaller ruins:** a half-fallen shrine on the west rim, with a copper wind rose and a
  bell, plus copper-capped standing stones with lightning rods.
- **The remains:** bones, skulls, rusted helms, a broken sword and Roc feathers. They are
  walk-through, unbreakable decoration blocks (`ModBlocks.SUMMIT_RELICS`).
- **The far view:** snowy peaks and low needles rise out of the clouds up to about
  250 blocks away.

`client/SummitCloudEffects` draws the sea of clouds: an opaque, lit sheet at the cloud top
that hides everything below, and translucent wisps 3.5 blocks above it. Both are tiling
textures, one pixel per block, drifting east on the west wind and fading into the world's
fog. While a Roc fights on a summit, a thin, broken cap cloud gathers 58 blocks over it
(`StormSummit.CAP_Y`), solid out to 60 blocks from the centre and frayed away by 125, so
phase one's lightning falls from cloud rather than a clear sky. Phase two's storm replaces
it. During that storm it also draws a dark ceiling of storm cloud at y=176
(`StormSummit.STORM_CEILING`) with torn scud racing 11 blocks beneath it, darkens the sea,
and lights every layer during a lightning flash.

## The aerie

The way in is an abandoned Windcaller summoning gong, `elementalwands:storm_aerie`, that
generates on the summits of jagged, frozen and stony peaks (`random_spread` 24/12):

- **The gong:** a round bronze gong four blocks across, with a raised boss. It hangs on two
  cords from a weathered dark oak frame of blocks: two posts, knee braces, a beam broken off
  at its west end, and a slab roof with a gap. One lightning rod is left standing. A wrapped
  mallet leans on a post, and a skeleton skull, bones and Roc feathers lie on the ground.
- **How it's drawn:** the gong is a GeckoLib model on an invisible anchor block,
  `storm_gong`, at its foot. It sways a little in the wind and swings when struck; every
  strike restarts the swing (it alternates two identical strike clips, because GeckoLib won't
  restart a playing one). Invisible `storm_gong_part` blocks across its face catch the click.
  Each part's `cell` picks its outline and collision from `StormAerieLayout.GONG_CELLS`: the
  plate's own stepped edge within that cell, so the round rim is struck where it is drawn.
- **Finding one:** `/locate structure elementalwands:storm_aerie`. It reports the aerie's stand
  point, four blocks in front of the gong where the Roc also sets players back down, with a
  real height, and its click-to-teleport link goes there (`StormAerieStructure.arrival`, through
  `world/StructureArrival` like the church and graveyard links).

The template carries no ground. Worldgen levels the real summit to the template's box
(about 13 × 11 blocks) and the biome's own surface covers it: snow and ice on jagged and
frozen peaks, bare stone and calcite on stony peaks.

Placement (`world/StormAerieStructure`):

- **Finding the summit:** it surveys noise heights up to 48 blocks around the region's chunk
  and tries the highest local summits whose surface biome fits. The box is centred on one,
  with its floor at the median ground under it.
- **Limits:** the floor is at most 8 blocks below the summit's top and at most 24 above the
  lowest ground under the box, and never below y=140. Water, lava and mountainsides (ground
  nearby higher than the box) are refused.
- **Terrain:** `beard_thin` levels the box and eases the slopes into it. After placement, a
  cone of rock fills any air or fluid left under the summit, so nothing floats.

Striking the gong (`StormAerie`):

- **Confirm:** the first right-click anywhere on the gong strikes it once and names who
  would go. A second strike by the same player within 5 seconds, however quick, calls the
  Storm Roc. A held click never confirms: while the use key stays down the client sends no
  more strikes (`client/StormGongClient`), because a held key repeats as fast as a player
  clicks again and the server cannot tell the two apart.
- **Who goes:** the striker and the striker's party members within 24 blocks of the gong who
  are alive, in Survival or Adventure, and not already in a fight. Creative and spectating
  players can't strike it.
- **The call:** reserves a free summit slot (raising it if needed) and plays the intro for
  each player (below). If all eight slots are busy: "The Storm Roc is fighting elsewhere."
- **The fight** starts for the group once every remaining player reports landing or skipping.
  The intros run for different lengths, so early finishers wait on the summit.
- **Afterwards:** a loss, a reset or an interruption sends everyone back to stand side by
  side in front of the gong, facing it (`party/PartyLine`, recorded when the gong calls them). A win keeps them safe on the empty summit for 10 seconds, then sends
  them home. Anyone who died up there and respawned elsewhere is sent to the aerie as well.

**The intro** (`summit/StormRocIntro`, `client/StormRocIntroClient`) lasts 31 to 38 seconds,
depending on the element and excluding loading time. Hold Sneak to skip it. Each client plays
its own scene on its own clock. Teammates are hidden until they land. While it plays the server holds them still, and they
can't be hurt, cast, attack, or use items or blocks.
- At the aerie each player stands where the striker stood, facing the gong, and the scene is laid
  out from there in first person: the storm gathers, a caw, the talons, carried up spiralling,
  a look up at its face as it screams, then into the storm cloud.
- Inside the cloud the client draws an opaque storm cloud over the screen and tells the server
  (`storm_roc_intro_cloud`); only then does the server move the player into the realm, at their
  place in the arrival line, already facing where the scene ends. The client skips the vanilla loading screen for
  that one move (`mixin/StormRocIntroLoadingMixin`; vanilla still tracks the loading and
  confirms it), and the scene waits on its hold beat until the summit has loaded and drawn.
  Vanilla only builds the chunk sections its camera sees, so while the cloud covers the screen
  the camera waits in the player's eyes at their place, where vanilla's own loading and the
  scene's checks look. Once those pass, it moves to where the struggle opens for half a second,
  so that view is built too. Wind plays through the wait and fades as the camera
  moves on. The intro draws its own silent lightning props so each thunderclap
  comes from just the timed [score](sound.md#cinematic-sound).
- Then third person over the summit: wide on the Roc beating over the cloud sea, gliding in
  until the player fills the frame fighting in its talon, the wand's shock in the player's
  element's colour, the throw, and the landing. Each element lands its own way (below); a player
  with no element crashes into the snow and rolls. Most tracks look over the player's
  shoulder before a 3.2-second shot of the Roc landing. Nature follows the player longer
  and gives the Roc a wider, five-second shot. The title appears low under its feet.
  Last, the camera glides back into the player's eyes. The client reports
  `storm_roc_intro_landed` and the fight starts when everyone has.
- **The landings.** The server picks the player's element when the gong calls them and tells
  their client, which plays that element's track and clips (`StormRocIntroTrack.get(landing)`).
  The landing's effects are drawn each frame by `client/StormRocLandingEffects` and one
  `client/roclanding/<Element>Landing` per element; they only draw, as the track already moves
  the camera and both actors. Each landing uses that school's spell sounds with snow,
  fabric and skid effects. The aerie, storm and title music in `client/IntroScores` follows
  each viewer's camera while the bird's calls and wingbeats come from its position.
  - **Fire:** out of the tumble belly down, a Flamethrower jet from the wand brakes the fall
    like a thruster and swings them upright to face the spire; a few blocks up they cut it and
    land a Fire Leap: the blast, a ring of fire rolling out over the snow, a skid back.
  - **Wind:** chained Waylay Dashes zigzag them down through the air, each leaving a ring and a
    cloud wake; the last, a chained dash, comes in slow motion, flattens into a skim over the
    snow, and they pivot into a skid.
  - **Stone:** Gathered Mass tears rocks and earth out of the summit and packs them round the
    player into one big boulder, its chunks the game's own stone (stone, andesite, tuff,
    cobblestone, granite, deepslate, diorite, calcite) and dirt. Time slows as the snow breaks
    open, so the rocks are seen streaming up, each trailing snow and grit. The boulder crashes
    onto the arrival, cracks and breaks apart as they push up out of it.
  - **Nature** players pitch a Springbloom pod that opens as a single flower on bare snow.
    The wand glows for the toss, then stays clear through the top of the bounce.
    For [Vine Swing](spells.md#nature), the camera looks right over the casting
    shoulder. The wand fills the foreground as the vine shoots out and catches in
    the snow. The camera pulls back during the dive to show the boots hit the ground.
    A low thud leads into the scrape of the skid. They brace through the vine's release,
    lift their head and push back to their feet in the same shot.
    The next shot shows the Roc approaching the spire, touching down and folding its wings
    before the camera returns to the player.
    The scene uses the spell's own renderer for the braid, paired leaves and flower.
    The track moves both ends and plays the cast and release sounds without casting a spell.
  - **Space:** they fall head first without slowing; just above the snow a Blink Rift folds them
    away, their momentum blasts the snow where they would have hit, and they step out of a
    second rift a few blocks aside, walking, straightening a cuff and their collar.
- The Roc and the player are drawn straight into the world each frame (`client/StormRocIntroPuppets`,
  GeckoLib object renderers), not as entities, so they draw while the summit's chunks load. The
  player wears their own skin, wide or slim, and the armour they had on as the gong called them:
  the game's own armour models and textures (dyes, trims and glint included), each part drawn on
  its bone. They hold their wand (`client/wand/WandRenderer`, in their element's colours) laid
  along the bake's wand line, so its glass sits on the tip every spell is cast from. The scene's
  Roc stays perched until the fight's own appears.
- **A party** lands side by side, two blocks apart like the Guardian's, up to eight places either
  side of the arrival in the order the gong called them (`StormSummit.linePlace`; a bigger
  party shares the ends). The line bends about the Roc's home perch, so everyone in it faces the
  Roc. Each player's summit scene is the same scene turned about that perch to their place
  (`StormSummit.turned`, sent with the start as `summitTurn`): camera, both actors, lightning and
  landing all move with it, so nobody lands in anyone else, and the scene's Roc still ends on
  the fight's perch. The landings draw in the summit's unturned frame and are turned as they are
  emitted. Teammates stay hidden until each has landed, then stand in their places.
- A skip before the summit still goes through the cloud: the screen covers, the player is moved,
  and the view is handed back once the summit has loaded. A skip later hands back at once, with
  a glide from a shot near the player or a cut from one out over the clouds.
- A client that never reports its screen covered (20 seconds after the cloud beat) is left at
  the aerie, out of the call, and no call takes that player again for as long. Otherwise,
  withholding the report could chain the scene's protection. The server gives the party the
  length of the longest intro plus 30 seconds from the call. When that time runs out,
  the server sends home anyone who hasn't reported landing and starts the fight with the rest.

Every return point, and who a gong took up, is saved in `storm-summit.json` before anyone
moves. A record is retired only after the player has been moved and saved. So a crash, stop or
relog on the summit still ends at the aerie.

**Rewards.** The first win at an aerie places a chest at the gong's foot, filled once from a
roll seeded by the site: church treasure plus feathers, copper and perhaps a lightning rod.
Every challenger, fallen ones included, becomes a victor. Each victor may claim one personal
Ultimate spell book (a free Basic, Technique or Ultimate spell) by opening the chest, once
per aerie. If the chest is broken or its cell is blocked, a later win puts it back empty, so
victors can still claim. The Wind Shard replaces this once shards exist.

## Visiting

Operators raise and visit a slot with `/ew summit enter [slot]`.
Anyone on the summit can use `/ew summit leave`, which returns them to where they entered.
`/ew summit status` reports the generation and built slots and any fight's phase and stage.
`/ew summit log on` (operators) records fights that start from then on, for tuning: every
stage and how long it lasted, each attack from the air, each brawl attack with what the Roc
read of its target and whether it hit anybody, every hit on a player before and after armor,
and the damage each player dealt. It tells operators a summary when the fight ends and writes
`logs/storm-roc-fight-*.txt`. A slot is laid out the first
time it is used, one 48×48 tile per server tick (70 tiles), and is then reused. When the
installed tiles change, every slot moves to untouched ground. `elementalwands/storm-summit.json`
records the built slots and return points.

A player outside the rim and more than 4 blocks below the summit, or anywhere below the
clouds, has fallen (`StormSummit.fallen`). Outside a fight, the wind sets them back at the arrival
point. During a fight, a fall defeats the challenger and moves them into spectator mode. Survival players can't break the mountain
or place blocks on it. Spells and explosions destroy no blocks. Nothing drops on death: the
respawned player keeps their inventory and experience. During a fight, movement spells and
pearls may move within its slot (including toward spires), but cannot cross slots or dimensions.
The explicit leave command remains available.


## Phase one

In both phases, [player summons](spells.md#boss-attacks-and-summons) can break
inside the Roc's damaging attacks. A feather breaks summons along its flight
up to the first player it strikes. Tornado warnings and wind outside the
damaging core leave them alone.

After the slot is ready, `/ew summit start` begins a fight with the living Survival or
Adventure players on that summit. The roster seals at the start. `/ew summit reset` ends
it and permits another attempt; `/ew summit status` includes the current combat state.
Both start and reset require operator permission. For playtests, `/ew summit skip` jumps
a running fight to the phase change. These operator fights have no aerie: they give no
rewards and leave everyone on the summit when they end. Survival players start fights at an
[aerie](#the-aerie).

**The summon.** Every fight opens on the Roc's home spire, where the intro leaves it. It summons
the summit's first tornado (`summon`, 4.4 seconds):
- it draws back and rears up, wings raised;
- its head snaps up to the sky, and at 1.5 seconds it screams a bolt into the clouds;
- at 1.7 seconds the storm strikes the tornado's spot, and the funnel starts to form there;
- its head whips down onto the funnel, and it drives the wind at it with three heavy downbeats;
- it folds its wings and settles, back on its perch's first frame.

It folds its wings, and 1.7 seconds later it [dives](#the-dive). The fight opens on the rock:
nothing has to be dodged before the Roc can be fought.

**The loop.** The brawl is the fight. Each time the Roc loses an eighth of its health it leaves
the rock for a short [sky stretch](#the-sky-stretch) and dives back:

1. The summon, once.
2. The dive, then six seconds stuck with its bill in the rock.
3. The brawl, until it has lost another eighth of its total health.
4. The takeoff, to the spire nearest its challengers.
5. The sky stretch: one attack from the air (two in phase two). Then the dive again.

Nothing falls on the summit from the sky, and nothing rolls across the rock to be jumped.
The lightning calls, the aimed and random strikes, live ground and every shockwave ring were
removed after the December playtest ([why](../design/storm-roc.md#the-rework-december-3)).
Harmless bolts still fall from the cap cloud into the sea of clouds, for the storm's look.

#### The sky stretch

The Roc touches down on its spire having flared 0.8 seconds out, every move slow and heavy
for its size. It sinks deep under its weight, holds its wings high while it finds its
balance, takes one slow look aside, folds its wings and turns to glare at a challenger.
1.7 seconds after it touches down it attacks from the air.

Each attack is read by watching the bird, not the rock. Each also keeps it within spell
reach, and anything it loses in the air counts toward its next landing's gate.

| Attack | What it does | The answer |
| --- | --- | --- |
| Flyby | Flies a straight line low across the summit; lightning from its bill strikes the line ahead of it | Leave the line |
| Talon swoop | Glides down at one challenger and rakes its talons through where they are heading | Step aside after its screech |
| Wing gale | Hovers over the rim and beats the wind across the summit, shoving everyone in front of it | Sneak to brace, and mind what is downwind |
| Feather volley | Circles the summit and flings two fans of feathers | Stand between two feathers |

The flyby begins with a charged cry, the talons call twice and then screech at lock,
the gale draws a breath and the feather volley chatters. The landing blast has a separate
rush of air that follows the impact.

`StormRocBrain.skyWeights` picks among them, and `StormRocBrainContractTest` checks it in the
build:

- The fight's first attack from the air is always the flyby.
- It never makes the one it made last, and the one before that is half as likely, so all four
  come round. In phase two a second flyby may cross the first in the same stretch.
- The gale leaves it hovering with no spire under it, so it is only ever a stretch's last.
- An attack it has no room for from where it perches is passed over.

It leaves its spire for each of them the same way: it crouches and turns for 0.4 seconds,
then pushes off with one huge downbeat. Listen for a single electric cry before the
flyby, two calls before the talon swoop, an intake of air before the gale and a
chattering rattle before the feather volley. These sounds come from the spire and
carry 256 blocks. Even a challenger on the far rim can hear which direction to face.

**The flyby.**

- Crouched on its spire, it turns onto a line from the spire through one challenger (aimed
  1.5 seconds ahead of them, wherever they stand on the rock) and screams. Only a line that
  would merely clip the summit's edge is moved in to pass nearer the middle.
- The whole line is marked at once and never moves: one thin line of sparks from rim to rim,
  which brightens as the lightning nears. No circles are drawn. Its first stretch never
  warns for less than 1.5 seconds; the Roc crouches longer if it must.
- It drops from its spire to 13 blocks over the rock by the rim, then flies the line level
  at 34 blocks a second, its head down on the line. Lightning from its bill walks the line
  10 blocks ahead of it: solid white bolts with a faint gold edge, each from its open bill as
  it is drawn, where its mouth blazes with crackles, and a white flash on the rock where each
  lands. A white ring of air breaks round it as it comes in over the rim.
- Everyone within 3.5 blocks of the line as the lightning passes is hit once a flyby (about
  eight hearts through full diamond), on the rock or jumping. Leaving the line sideways is
  the answer: 3.8 blocks, which a walk covers in the first warning.
- Past the far rim it banks round onto the spire most nearly straight ahead, slowing all the
  way, and lands. The whole flyby takes about 9 seconds.

**The talon swoop.**

- It turns toward one challenger, screams and glides down at them. It gathers speed over a
  second to 25 blocks a second and turns after where they are heading, at most 50° a second.
- 1.2 seconds out (30 blocks) its aim locks. It screeches, the air breaks round it in a white
  ring, its talons swing forward crackling (`swoop`), and from there it flies dead straight.
- Its talons skim the rock for 6 blocks either side of its aim. Anyone within 3 blocks of
  them is raked once (about eight hearts through full diamond) and thrown aside, off
  whichever side of its path they stood on.
- Running on in a straight line is hit. A step aside after the screech clears it, even at a
  walk from a standstill.
- It climbs away onto the spire most nearly straight ahead.

**The wing gale.**

- It glides down off its spire over 1.8 seconds to hover 12 blocks over the rock, 4 blocks
  inside the rim, and turns slowly (30° a second) toward the middle of its challengers.
- Its hover (`gale`) beats once every 1.6 seconds: three times, and four in phase two. Each
  downstroke shoves everyone within 70° of its facing straight away from it across the
  summit, without damage and never off the edge.
- Sneaking braces against it, to about a third of the shove. A player in the air is thrown
  half as far again. A player held by a tornado is not shoved.
- Each beat throws white rings of air down across the rock, one off each wing and a wider one
  between them, with dust racing downwind.
- It hurts nobody itself. The danger is what stands downwind, and what follows: as its last
  beat ends it dives straight out of its hover, without going back to a spire.

**The feather volley.**

- It leaves its spire and circles in over 4.5 seconds, to 40 blocks from the centre and 16
  over the rock, toward the spire two round on its challengers' side.
- On each of its flight's two power strokes (1.55 and 3.6 seconds after it leaves) its wings
  fling a fan of five feathers at one challenger, a different one each fan in a party: seven
  in phase two. The middle feather flies at where they are heading and the rest land 3.2
  blocks apart either side of it. They spread from under it like a fan, so no two cross.
  A white ring of air leaves each wing with the throw.
- A feather flies straight at 20 blocks a second (23 in phase two). It hits the first
  challenger within 0.7 blocks of it (about four hearts through full diamond) and is spent;
  one that misses sticks in the rock for two seconds. Two feathers never stack on one player.
- A rock in a feather's way stops it, so a boulder is cover. One thrown past the rim flies on
  down out of sight.
- There is room to stand between two feathers, a short step from the middle one.
- It then climbs onto the spire it was circling to.

#### The dive

With no attack left to make from the air, the Roc comes down. It crouches
on its spire for 0.4 seconds with its head locked on the marker, drives off with one huge
downbeat, climbs, hangs and tips over into a tight stoop, then flares high and wide just before
it strikes: the warning from the ground. It commits to the fixed marker for three seconds.
After a wing gale it has no spire to crouch on: it beats on in its hover for those 0.4
seconds, then launches from there.

The dive's circle (radius 12) is marked where its challengers are as it commits: on the one
it is watching, or on another whose circle would catch more of them. It never moves once
marked, stays within 24 blocks of the centre and keeps clear of tornadoes, so a tornado beside
a challenger pushes the circle off them. From its middle a sprint gets out with about half a
second to spare and a walk does not. It is the one large circle drawn on the rock in phase one.

Its impact is lethal against full unenchanted diamond, inside the circle only. No ring rolls
out of it. Instead its **blast** throws everyone within 30 blocks back from it at once: hardest
beside it, unhurt, and never off the edge. White rings of air burst out from the impact and
rise, all above head height so that none lies on the rock like a ring to jump, with a cloud
of dust. Every landing has a blast in place of the ring it used to send:

| Landing | Hurts anyone within | Its blast throws back anyone within |
| --- | --- | --- |
| Dive | 12 blocks (its circle) | 30 blocks |
| Chain smash slam | 8 blocks (its circle) | 20 blocks |
| Thunderclap | 7 blocks | 16 blocks |
| Raptor Strike | 5 blocks | 14 blocks |

The Roc stays stuck for six seconds with
its bill driven into the rock and its wings splayed on the ground (harmless): stunned at first,
then a slow heave against the bill, panting, and a wrench to each side as its talons rake
(its feet hurt anyone close). From 4.4 seconds it gathers itself, crest flaring and crackling,
and at 5 seconds it rips its bill free, rocks back and folds its wings into its guard. Then it
brawls.

#### The brawl

Where its target stands, which way its body faces and what its target has just done decide
what it does ([how it chooses](#how-it-chooses-in-the-brawl)). Two rules hold for all of it:

- **Its body turns slowly:** 80° a second, resting or winding up. Its bill reaches only what
  its body can come round to before an attack's aim locks, so a player beside or behind it
  is off its bill until it has turned, and only the Thunderclap answers them.
- **Its aims run ahead of a runner.** Each aim follows where its target will be when the hit
  lands if they keep running as they are (at most 8 blocks ahead), and stops following at
  its lock, about a second before the hit. A straight line is hit; so is stopping; a sharp
  turn after the lock is the dodge. A dash or a blink is never led, only remembered. Each
  lock has a sound and a mark on the rock, for players who are running away from it.

Its attacks:

- **Head attacks** (Thunder Bite, Storm Sweep, Storm Scream) are offered only where the
  bill's authored path reaches. The reach is measured from the shipped sockets: sweeps about
  7.25–15.75 blocks ahead of its feet, the bite about 9.5–27.5 (its leap included), the scream
  from 11.75 out.
- **Thunder Bite:** it rears up slowly with its bill wide, lightning crackling at the corners
  of its mouth, its head looking down at its prey, turning after where they are heading. If
  they are heading within reach it lunges and snaps its bill shut in the air at 2.3 s, at
  player height; its aim locks at 1.3 s. If not, at 1.2 s it switches to its leap, slower as befits
  its size: it sinks into a deep crouch as its wings rise, still turning after them until its
  aim locks at 1.8 s, drives off the rock with a heavy
  downbeat at 2.15 s, sails up to 10 blocks over 0.6 s with its legs trailing then reaching and
  its wings flaring to brake, lands hard at 2.75 s and bites at 2.8 s. As the aim locks
  there is a sharp crack, and a ring of sparks marks the rock under where its bill will shut
  until it does. Crackles burst from the bill: everyone within 5 blocks of it,
  jumping or not, is hit (about eight hearts through full diamond) and thrown away from the Roc.
  Its feet don't stomp during the leap.
- **Storm Sweep:** it coils its neck far round to one side, body twisting and bill crackling,
  holds a beat, then at 1.25 s scythes its open bill across its whole front at chest height,
  trailing crackles. It aims once, as it starts, at where its target will be when it swings. Everyone within 5.5 blocks of the bill's path is hit (about five hearts
  through full diamond) and thrown hard to the side.
- **Storm Scream:** a huge, slow breath that reads apart from the bite's rear-up: it sinks low
  and draws its head back with its bill to the sky, wings spread wide and level, crackles
  gathering in its flared crest, with a deep rising inhale. Its aim locks at 0.7 s with a
  low crack, and sparks crawl along the rock under its line until it fires. Then at 1.6 s a blast straight ahead: a line 6 blocks wide and 110
  long of racing crackles, with four white rings of air racing down it. Everyone in it takes about eight hearts through full diamond and is
  shoved back along the line. It can't be jumped; beside or behind it is safe.
- **Thunderclap** (its wing wave) for players beside or behind it, or under its neck and chest: it
  sinks into a deep crouch as its wings rise, then leaps 9 blocks straight up on its legs and one
  huge downbeat (a heavy whoosh and dust blown out over the rock), hangs a moment at the top with
  its wings raised and head down, then smashes down and lands hard at 2.6 s: anyone within 7
  blocks under it is crushed (about eight hearts through full diamond), and its
  [blast](#the-dive) throws everyone within 16 blocks far away, unhurt. Its feet don't stomp
  while it is in the air.
- **Raptor Strike** (its pounce): likeliest at a target over 26 blocks away or after four
  attacks in one spot. It sinks into a low stalking crouch,
  wings half open and low, its weight rocking and its tail lashing, its head dead still on its
  prey, its body turning after where they are heading. It draws back
  and coils, talons crackling, and at 1.6 s its aim locks as it drives off with one huge downbeat (a whoosh and dust
  over the rock) and flies flat and fast at that spot on a low arc, at most 4 blocks up, with a
  swoop. Its shadow falls on the spot as it leaves the rock: a dark circle that grows and deepens
  inside a pale rim, with a second ring closing on the rim, for the second it is in the air. It screeches, flares and swings its talons forward, striking the spot at 2.6 s: anyone
  within 5 blocks is crushed (about six and a half hearts through full diamond), and its blast throws back
  everyone within 14 blocks. It then mantles over the spot to 3.4 s, a window to punish it,
  and settles by 4 s. Its feet don't stomp while it is in the air.
- **Thunder Charge** (its stampede): from 16 blocks, likeliest at a player keeping away, at
  most every eight seconds. It lowers its head and rakes the rock three times with its right
  talons, sparks flying, while it turns to its target (its aim locks at 1.8 s), then charges at
  2.2 s, bill gaping in a crackling screech and lightning cracking at each footfall. It runs at
  about 15 blocks a second for as long as the chase takes, curving after its target at up to 40°
  a second and leaning into the turn, until it is 15 blocks away (about a second out); then it
  holds its line, so a sprint sideways clears it. Anyone within 4.5 blocks of its path is
  trampled (about eight hearts through full diamond) and tossed aside. It runs on 8 blocks past
  where its target stood (less at the rim, and 4.5 s at most), then skids 5 blocks with its bill
  snapped shut and its head whips round to the player it missed: about two seconds to punish it.

#### How it chooses in the brawl

Like the Guardian and the Pyre King it is a hand-written rule system (`StormRocBrain`): where
its target stands decides what it weighs, what they have just done tilts the weights, and
chance picks among them.

| Its target is | It weighs |
| --- | --- |
| In front, 7–16 blocks | Sweep and bite, the scream from 12; the Thunderclap and the Raptor Strike as mix-ups |
| In front, 16–27 blocks | Bite (its leap) and scream; the Raptor Strike and the Thunder Charge less |
| In front, beyond 27 blocks | Scream and Raptor Strike; the Thunder Charge less |
| Under its chest, or beside or behind it within 14 blocks | The Thunderclap, almost always |
| Behind it and further out | Only the Thunder Charge, or nothing: it keeps turning |

| What its target did | What that draws |
| --- | --- |
| Eating or drinking | An attack at once, usually the scream or the sweep; in a party it also draws its eye |
| Standing still (0.75 s), usually to cast | The scream; at once if they stand in front of it at scream range. Standing still under its bill is left alone: that is the opening a close-range build fights in |
| Kept beyond 22 blocks for 5 seconds, or just hit it from there | The Thunder Charge, and the Raptor Strike |
| Just spent a dash or a blink (1.5 s) | An attack at once if they are in front of it, usually the scream or the sweep |
| In the air, more than 3.5 blocks up | The bite, whose burst reaches them; the scream, which passes under them, and the Thunderclap, which cannot crush them, far less |
| Somebody else is beside or behind it | The Thunderclap as well |
| Four attacks without moving | The Raptor Strike |

- It never makes the same attack three times running, and a repeat is less than half as
  likely. Both sweeps count as one attack.
- **Strings:** after an attack it may go straight into another, 0.2 seconds after the first
  clip's own recovery, chosen fresh from where its target has gone. Phase one strings two
  at most, about a third of the time; phase two three, about two thirds of the time. A
  Raptor Strike that has just landed usually strings (0.6, and 0.9 in phase two); the
  Thunder Charge never does, since its skid is the opening. In a party each attack of a
  string turns on a different player.
- **The opening:** after a string it rests 1.25 seconds solo (1 s with two players, 0.8 with
  three, 0.7 with four; 1.4 times that on Easy and 0.75 on Hard), turning toward whoever it
  will attack next with its head on them. Eating, a spent dash or standing still in its
  line cuts the rest short.
- **Who it attacks:** nobody goes 10 seconds unattacked. Otherwise the highest priority: recent
  damage dealt (counting half after five seconds), eating, standing still, and time since it
  last attacked them, so equal players are attacked in turn.

A moving foot, from turning, scraping or
landing, hurts players under it; the pounce's flight and the stampede's charge use their own hits.
Between attacks it holds its brawl guard: electric head twitches, uneven breathing, weight
shifts, beak clacks, talon kneads, a mantling hiss and a rouse. Its clock resumes after each blow, so each pause shows a
different beat, and a knead never moves a foot fast enough to count as a stomp.
The brawl has no timeout: the next takeoff requires another eighth of total health lost.
The takeoff lasts 5.6 seconds: it turns onto its way out and sinks into a deep crouch as its
wings open, and on its 24th tick its legs drive it off the rock as its downbeat blasts everyone
within 24 blocks back without damage, in two white rings of air. It climbs slowly at first, beats twice more as it climbs out past the side
of its next spire, then banks round over the void in one wide turn (about 190 degrees) and comes
back in to it, flaring into its landing on the way in.
Burst damage holds at each landing's gate. Reaching half health plays the takeoff, then the
phase change.

The summon calls the first tornado; a second appears at 75% total health, once the summon is
over. Every new tornado, phase two's third included, touches down rather than appearing whole,
over 2.5 seconds (`TORNADO_FORM`):
- dust stirs on the rock under a slow turn in the cloud;
- the funnel reaches down out of it as a rope and thickens as it touches down;
- its wind bands and torn-up debris come last, and its spin picks up throughout.

Until it has formed it doesn't move, pull, catch or hurt anyone; a gust marks the moment its
winds take hold. They persist through the dive and brawl, stay within 32 blocks of the centre and keep apart. They move at a quarter
of walking pace: in the sky stretch, the dive and the chain smash each turns slowly toward the
nearest challenger on the rock; in the brawl they only wander.
- **Winds:** from 1.8 times its radius they drag players inward and around it, harder the
  closer they are and much harder in the air. A walk escapes the edge of them; deep inside,
  only a sprint does. Inside its radius they also slow and chip.
- **Catch:** within 45% of its radius it catches a challenger, whirls them up the funnel to
  about 10 blocks (more for phase two's larger tornadoes) for 1.8 seconds, then throws them
  toward the summit centre. The throw's hit stands in for the fall, so the landing does no
  fall damage.

A shared three-second recatch immunity prevents juggling; an immune player is slowed but not
dragged. Dashes and teleports can escape the catch. Gusts, blasts and throws are constrained toward safe ground. Approaching a spire high above the summit triggers a damaging inward caw at any
point in the fight, so a spire is never a safe platform to shoot from.

Starting health is 1,000 solo, and each additional challenger adds 35% of that, the
[share every boss uses](progression-and-controls.md#boss-health-in-a-party): 2,050 for
four, so a landing's eighth is 125 solo (about twenty primary-fire hits) and 256 for four.
Raw attack damage uses
vanilla armor and difficulty: on Normal, a feather costs about four hearts through full
diamond, a sweep about five, the Raptor Strike six and a half, and a flyby's bolt, a talon
rake, a scream, a Thunder Bite or a Thunderclap's crush about eight. These are
initial tuning values, not human balance approval. Hard shortens its rests on the rock and
Easy lengthens them; on Easy phase two makes one attack from the air a stretch, as phase one
does. Ground recovery pressure caps at four players.
Shields don't block the Roc. Its hits skip vanilla's hurt cooldown. Within its own eight-tick
window, though, a new hit only adds its excess over the costliest recent one, so two
feathers, a crush and a foot, or a chip and a rake never stack. Costs are compared after
armor, so a smaller hit first never discounts a larger one. Values live in `StormRocRules`.

A defeated, disconnected or departed challenger cannot rejoin the current attempt. Defeated
players keep their belongings and can fly around their own summit with the Roc's health
bar visible. A wipe, reset or victory releases the group. Original game modes are journalled
before the fight and restored after an interruption, server restart or later login. Runtime bosses, hurtboxes and effects do not
save, and ending the encounter removes hazards and tornado slowdown. Temporary chunk
tickets keep the summit and all perches ticking independently of player simulation distance;
they are removed when the fight ends and are never serialized.

On clients the Roc's clips crossfade over a quarter second whenever the server changes them.
Its gaze holds dead still, then snaps its head to the player it is striking at or attacking
(the server tracks that player), or else to you: fully while perched or between brawl attacks,
intermittently at players below in flight, once it has settled from a landing (turning slowly,
1.85 seconds in), never mid-attack, except that through the Thunder Bite's windup its head
follows its prey smoothly, without snaps, until the aim locks. Every gaze turns the head round
and then up or down, so it stays upright rather than twisting about its bill. In flight it banks into its turns and pitches with its
climb, but not while it is still crouched on a spire. As a bird does in a banked turn, it holds
its head near level against the bank and turns it into the turn, toward the spire.

Every attack from the air leaves its spire in `spire_flight`: a crouch and turn on the spire,
the push-off with one huge downbeat as its legs stream back and tuck, then a slow recovery
and a second, weaker beat with held glances down over the summit. From there:

- The flyby and the swoop's approach hand over to the 7.2-second `flight` loop (two unequal
  power strokes and a long glide) 1.7 seconds after they leave the spire.
- The swoop's last 1.2 seconds and its climb away play `swoop` (2.4 seconds): its talons
  swing forward, strike on its 24th tick and trail as it pulls up into the flight loop's glide.
- The gale's hover is the `gale` loop (1.6 seconds), with its downstroke on its 20th tick.
- The volley flies the `flight` loop from the moment it leaves, so that loop's two power
  strokes are the two fans.

The landing, `land`, starts 0.8 seconds before it arrives, so it flares (body pitched up,
wings cupped, legs forward, head steady) and beats once to brake on the way in. Its legs
start reaching for the spire about 1.1 seconds before it touches down. It touches down as it
arrives and settles until its next attack. The takeoff from the
brawl ends in the same landing, cutting into its flare without a crossfade, and the half-health
takeoff flies straight on into the phase change's flight loop the same way. In flight it
briefly watches a living player below (only once its launch is over), then returns to its
authored glances; spectators and creative players don't draw its gaze. On a flyby its head
stays down on its line instead, following the next stretch its lightning will reach, and its
bill drops open as each bolt nears; the bolts start at its bill as drawn, gaze and banking
included. All of this client tracking and banking is presentation; hitboxes follow the
authored clips.

The body, head and neck share the boss's health and damage admission. The latter two
hurtboxes follow authored sockets; their client copies step their position every tick, so melee
aims where the server has them. The Roc's own position reaches clients with a one-tick blend,
so a charge is drawn where it hits. The torso includes its grounded footprint, and
authored feet test owned coals and flame floors during grounded combat. Spell
damage and fire attribution resolve to the owning Roc so hitting multiple parts does not
multiply one attack's reward.

## Phase change and phase two

The phase change is a stand-in for its planned cinematic. After the half-health takeoff the
arena goes quiet: everything but the tornadoes clears. Its
takeoff climbs straight to about 36 blocks above the centre, well under where the storm clouds
form, and it hovers there. The
storm rolls in over about three and a half seconds. A huge bolt strikes the Roc, which then
turns where it hovers and flies down past the tallest spire, banks round and lands on it. It
takes no damage during the 10.4 seconds.

Phase two keeps phase one's loop, but the storm is on its side:

- **The storm:** a charged Roc, or the storm marker it leaves at the summit's centre, makes
  each client ease the summit into a thunderstorm. The marker keeps the storm going for
  players who can't track the Roc on a far spire at low render distance.
  - The sky, light and fog darken, rain falls and storm clouds close overhead.
  - The tornadoes darken with the light and reach up into the clouds.
  - Distant bolts fall from the ceiling into the sea of clouds with thunder, flashing the sky.
  - The Roc's crackle stays charged.

  Clients ignore all of this outside the summit.
- **Tornadoes:** they swell to radius 7 and a third joins them. The core, catch height and
  spacing grow with them.
- **Longer sky stretches:** two attacks from the air before it comes down (one on Easy), and
  the second may be another flyby that crosses the first.
- **Harder attacks from the air:** the gale beats four times, a fan has seven feathers and
  they fly faster, and a flyby's bolt costs a little more.
- **Chain smash** in place of the dive: four beak slams with radius-8 circles, each turned on
  the next player in turn and fixed once marked.
  - The first crouches on the perch for 0.4 seconds, launches up, marks its player and falls
    on them two seconds after launching. Like the dive it is lethal.
  - Its next circle appears as each slam lands. It stays buried for 0.7 seconds, then tears
    free with a screech and hops, one slow wingbeat with its wings held high, at most 25
    blocks onto that circle, which lands 1.9 seconds after it appeared and costs about six
    hearts. From its middle a sprint gets out.
  - Every slam's [blast](#the-dive) throws back everyone within 20 blocks, unhurt.
  - After a wing gale the first slam launches from its hover, as the dive does.
  - Circles stay within 41 blocks of the centre (13 inside the narrowest rim) and off the
    tornadoes, close enough that the chain can always reach its last spot, within 24
    blocks of the centre, where no push reaches the edge.
  - It turns to face each circle from where it stands. Its bill reaches about 13 blocks past its feet,
    and facing the circle keeps the body's own hop no longer than the circle's. Near the rim it
    turns a little further to keep its body over the summit. Only the last slam leaves it stuck,
    then it brawls as before.

Its brawl moves, the caw and the landing gates are unchanged; it strings its attacks more
often and for longer ([how it chooses](#how-it-chooses-in-the-brawl)).
Phase two takes four more landings of an eighth of total health each. At the last gate
it is defeated. It has no death yet: it simply vanishes and the encounter ends. An aerie
fight's victors go home to its [rewards](#the-aerie) after 10 seconds.

## Authoring

`art/storm_summit/build_layout.py` authors the whole map from one seed:

- **Default run:** writes the browser preview to `.local-previews/storm-summit/` (launch entry
  `storm-summit-preview`, port 8390). The preview poses the Roc art study's model at the
  layout's scale, perched, flying and landed, with a size slider, and draws the planned sea
  of clouds.
- **`--install`:** writes the realm tiles (`structure/storm_summit/summit_i_j.nbt`), the
  generated `summit/StormSummitLayout.java` (bounds, cloud height, perches and a rim table),
  the remains' block models, block states and textures, the two cloud textures and phase
  two's storm ceiling and scud.
- **`--check`:** detects drift in all of these.

`StormSummit` holds the realm's own numbers: surface height, slot spacing, and the arrival and its line.

`art/storm_roc/intro/build_intro.py` authors the intro from one set of beats (see its docstring):

- **Default run:** bakes the Roc's clip (composed from its installed clips, with a jointed
  gripping talon the intro's copy of its model adds to its left foot), the player's clip and
  geometry (wide and slim), and the per-tick track, and writes the browser animatic to
  `.local-previews/storm-roc-intro/` (launch entry `storm-roc-intro-preview`, port 8396). The
  scene is authored at half its playing speed (`PACE`); everything the game reads is in its own ticks.
- **`--install`:** writes `geckolib/models/storm_roc_intro*.geo.json`, the two clips under
  `geckolib/animations/`, `cinematics/storm_roc_intro.json`, the cloud cover's texture and the
  landings' soft sprites (`storm_roc_intro_puff.png`, `storm_roc_intro_glow.png`).
- **`--check`:** detects drift in all of these.

Each element's landing has its own script, `art/storm_roc/intro/<element>_landing.py`, which
reuses `build_intro.py` up to the throw and authors the rest in story time (its slow motion
stretches story time against the camera's). Its browser effects are `landing_<element>.js`
(Nature's are in `animatic.js`), the source the game's `client/roclanding` classes are ported
from. Run a script alone to write its animatic to `.local-previews/storm-roc-intro-<element>/`.
`art/storm_roc/intro/install_landings.py [element…]` installs each element's track
(`cinematics/storm_roc_intro_<element>.json`, with the landing's own columns and facts) and both
clips (`storm_roc_intro{,_player}_<element>.animation.json`); `--check` detects drift. The
models are `build_intro.py`'s, shared. Java has no posed bones, so anything a landing's effects
attach to (the wand's tip, a hand) is baked as a column.

`tools/summit_client_smoke.init.gradle` is the native check. It enters a slot, photographs
seven viewpoints into `build/summit-client-smoke/screenshots/`, counts the remains, tries to
break the rock as a survival player, drops a player off the east rim to check the rescue,
and leaves. Screenshots are not a Lunar look.

`art/storm_aerie/build_layout.py` authors the aerie:

- **Default run:** writes a browser preview to `.local-previews/storm-aerie/`; serve that
  folder on port 8395. It shows the build on a generated sample peak whose top has been
  levelled, with a snowy surface (`?biome=snowy`) or a stony one (`?biome=stony`).
- **`--install`:** writes:
  - `structure/storm_aerie.nbt`: the frame, the gong's anchor and part blocks and the
    remains, in a box sized to the summit it levels;
  - the generated `summit/StormAerieLayout.java`: the box, its floor layer, the anchor, and
    the stand point and chest cell in the gong's forward/right/up frame;
  - the gong's GeckoLib model, texture sheet and its idle and strike animations. The face is
    the painted `art/storm_aerie/gong_face.png` (a worn thunderbird crest), clipped to the
    plate's outline. GeckoLib mirrors Bedrock geometry in x, so the model is written mirrored
    and the renderer turns it from south to the anchor's facing;
  - the anchor and part blocks' (empty) block states.
- **`--check`:** detects drift in all of these.

Three fixtures cover the aerie:

- `tools/aerie_server_smoke.init.gradle` places the template in all four rotations and drives
  the gong (through its anchor and its parts), the party, the call, a loss, wins, claims, busy
  slots, deaths and recovery.
- `tools/aerie_worldgen_smoke.init.gradle` locates natural aeries on a seed (`-PaerieSeed`,
  default 12345) and measures the floor, support, biome and the earthwork around them.
- `tools/aerie_client_smoke.init.gradle` photographs natural aeries and the template in all
  four rotations in a hidden, muted client, at rest and mid-swing (`-PaerieSeed`,
  `-PaerieGongs="label@x,y,z;…"` with the anchors the worldgen fixture reports).

The approved study stays under `art/storm_roc/candidate/`; its skeleton and clips drive the
game model. `art/storm_roc_mod/build_mod.py` builds that model: 307 blocks on the study's
bones, with a raised crest, wearing the bearded-vulture atlas (revision 3) from `art/storm_roc_texture_study/`
(its `--check` confirms the blocks still pack the islands that atlas was painted on). Its
`HEAD` and `FEET` pick the face and feet from `heads.py` and `feet.py`: the Demon face
(steep slim brows, glowing red slit eyes set in sockets, brow spikes) and Huge legs (thick legs
and big sickle talons on the same bones). `head_variants.py` bakes the other options for a
browser picker. `build_texture_v3.py` writes the atlas and the glow mask that lights the eyes.
`art/storm_roc/build_runtime.py` installs the model and atlas plus twenty-three combat poses
(including the spire landing, the opening summon, the chain smash's hop, the talon swoop and
the gale's hover; the lightning call's clip still ships, unused) and matching
server sockets; `--only <clip…>` rebuilds just the named clips and leaves the rest as installed; it converts the preview's coordinate basis to GeckoLib without changing the
approved shape or texture.
Run `python3 art/storm_roc_mod/build_mod.py --check`, `python3 art/storm_roc/build_runtime.py --check` and
`python3 art/storm_roc/validate_runtime.py` to check export drift, anatomy and hit-frame
agreement. `render_runtime.py` produces offline review images.

`StormRocBrainContractTest` (`checkStormRocBrain`, part of the build) checks what the Roc
chooses and whether a Minecraft player can answer it: that every place to stand has an
answer, that its bill never reaches further round than its body can turn, each read, the
strings and rests, its attacks from the air, and each attack's dodge against a walk (4.3 blocks a second), a
sprint (5.6) and a third of a second's reaction. A retimed clip or a retuned radius that
breaks a dodge fails the build.

`tools/roc_server_smoke.init.gradle` exercises real damage and encounter lifecycle in a
disposable server, through both phases, including a scream at a sprinting target (hit on a
straight line, dodged by turning back after the lock), each of the four attacks from the
air, the blasts and where the dive lands. `tools/roc_client_smoke.init.gradle` runs a hidden
native summit rehearsal and captures individual screenshots of the Roc, its attacks on the
rock and from the air, the phase change and phase two's storm. Fresh receipts and inspection are required
before claiming either passed; neither establishes human Lunar/co-op balance.
