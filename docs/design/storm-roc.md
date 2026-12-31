# Storm Roc design notes

The decisions behind the Wind shardbearer, with the developer's playtest feedback and the
reasons for each choice. Read this before changing the Roc's design. For what the game does
today, read [Storm Summit](../reference/storm-summit.md); for open work, [status](../STATUS.md).

Each entry is marked **decided**, **proposed** (suggested, not yet agreed) or **open**, as it
stood when it was written; a few are marked **built** for things tried in the game before
they were agreed. Where an entry differs from the reference or the code, those win.
Record new design decisions here, not in the roadmap.

## Decisions

- **Decided:** the Wind shardbearer is the Storm Roc, a giant storm bird fought above
  the clouds. Its faction is the Windcallers.
- **Decided:** the arena is a roughly round mountain summit about 110–120 blocks across:
  mostly open, weathered rock with a few low rocks, cracks and snow. Cliffs drop away at
  its edge into a sea of clouds.
- **Decided:** the rock is flat, with no one-block steps to trip a dodging player, and the
  middle is left bare. Below the rim a short sheer drop gives way to a steep, buttressed
  flank that meets the clouds about 36 blocks down. Snowy peaks and low rock needles rise
  out of the clouds in the distance.
- **Decided:** in phase one the sky is bright and clear: deep blue, a high sun and a white
  sea of clouds, so phase two's storm has the most to change.
- **Decided:** the summit carries signs of the fight: lightning scars burned into the rock,
  the remains of past challengers (bones, rusted helmets, a broken sword, the Roc's red and
  white feathers caught in the cracks) and Windcaller ruins. The ruins are a shrine on the
  west rim with a copper wind rose and a small bell, half of it fallen with the cliff, and
  pale, copper-capped standing stones with lightning rods along the rim. No nest.
- **Decided:** the Roc is drawn at 1.25 times the art study's size: a 34-block wingspan,
  11 blocks tall standing and 23 long hunched to brawl. It was first drawn at 2.5 times
  for spectacle, but in the first playtest (Oct 15) it was far too big in first person.
- **Decided:** the Roc perches on tall, thin rock spires that rise out of the clouds
  beyond the edge. They stand apart from the summit, so players can never reach their
  bases. About six spires stand in a loose ring 20–30 blocks out from the edge. Their
  tops are 25–35 blocks above the summit, at uneven heights. The tallest stands due north,
  facing the landing. Each spire is a leaning needle of dark rock ending in a capstone
  about 14 blocks across, sized for the Roc's grip. It perches on the far edge facing the
  summit, with its tail hanging over the back. The capstones are scorched black where
  lightning lands.
- **Decided:** a player who uses a movement spell to get close to a spire is met with a
  caw that deals heavy damage and knocks them back.
- **Proposed:** the caw always knocks toward the summit. The damage is the punishment,
  and a player who still falls short drops into the clouds. It only triggers near the
  spires, never on players dodging near the edge.
- **Decided:** nothing in the fight knocks players toward the edge. The Roc's attacks
  hurt but don't shove. A player who falls off the edge dies.
- **Proposed:** because the flank below the rim has ledges, falling counts once a player is
  outside the rim and more than about 4 blocks below the summit, not only on reaching the
  clouds.
- **Decided:** in the dodging stretches it uses three abilities:
  - **Small strikes:** a small circle shows on the ground for a moment before lightning
    hits it.
  - **Large strikes:** larger circles that are slightly slower but deal much more damage.
  - **Tornadoes:** one or more stay on the battlefield. They hurt anyone inside, slow
    players more the closer they get, and pull harder on players in the air.
- **Decided:** each strike hits two or three times in quick succession, so a player can't
  wait out the first bolt and then walk straight onto its circle. Every bolt deals the
  same full damage, like lightning striking the same spot again and again. Small strikes
  hit twice and large strikes three times, about half a second apart.
- **Decided:** strikes are really hard to dodge and hit really hard, rather than filling
  the screen. Against full diamond a small bolt deals about 4 hearts and a large bolt
  about 8.
- **Decided:** the strikes use custom lightning models instead of Minecraft's lightning:
  a small bolt for small strikes and a bigger one for large strikes. The repeat bolts
  look and hit the same as the first.
- **Decided:** for most of the fight the Roc flies and perches on the spires, calling
  strikes, and the players' job is to dodge and survive. Then it commits to a heavy
  attack and lands in the arena for a while, which is when players deal damage. None of
  its heavy attacks chase a player: against players who never stop moving, those are
  either impossible to dodge or trivial.
- **Decided:** most spells can't reach the spires, so the dodging stretches are pure
  survival. They are as hard as we can make them, with strikes that hit hard and a Roc
  that moves fast. This is the hardest fight so far.
- **Decided:** the heavy attack is a big dive that throws the Roc onto the battlefield.
  There it fights with melee attacks, and players deal most of their damage.
- **Decided:** the dive ends with its beak stuck in the floor. It is stunned for a moment
  and can't attack, which gives players free hits. Once it pulls free it attacks freely.
  It takes no extra damage on the ground; it is simply in reach. Tornadoes stay on the
  battlefield while it is down.
- **Decided:** the dive comes while the storm keeps going. Strikes and tornadoes stay
  active as the Roc leaves its perch and climbs high above the summit with a scream, and
  its shadow grows over the spot where it will land.
- **Decided:** it lands on a large marked area, not on one player, and players escape by
  running out of it while the strikes still falling block some routes. A direct hit
  kills a full-health player in full diamond: the dive is the biggest hit in the fight.
- **Decided:** the impact releases lightning and a shockwave. The shockwave is a visible
  ring that rolls out along the ground in a cloud of smoke, with the lightning arcing
  inside it, and players jump over it.
- **Decided:** it stays stuck for about 6 seconds, since players need 2–3 of them just to
  run back from outside the marked area.
- **Decided:** while stuck it panics, screeching and scrambling with its feet and talons
  to get up. The legs hurt anyone who gets too close, so players aim for the neck and
  head. The wings splay out and beat weakly against the rock, and they are harmless.
- **Proposed:** in phase one the strikes stop on impact while the tornadoes stay. About a
  second before it rips free the scrambling changes and its neck heaves, so players
  know to back off.
- **Decided:** strikes are few and aimed, not a screen full. Half land on a player and
  half where the player is running, so running in a straight line doesn't dodge them.
  Starting numbers, to tune in playtests:

  | | Small strike | Large strike |
  |---|---|---|
  | Circle radius | 2.5 blocks | 5 blocks |
  | Warning | 1.0 s | 1.5 s |
  | Escape from the centre (0.3 s reaction, sprinting) | 0.8 s | 1.25 s |
  | How often, per player | about every 2 s | about every 6 s |
  | Bolts | 2 × 4 hearts | 3 × 8 hearts |

- **Decided:** circles can partly overlap but never stack on the same spot, since every
  bolt does so much. No circle's centre lands inside another live circle; a strike aimed
  there moves to that circle's edge instead.
- **Decided:** random strikes also fall around the summit for atmosphere. They are real,
  so a player who uses an ability to escape has a small chance of landing in one. Both
  sizes fall at random and hit exactly like aimed strikes.
- **Proposed:** about one random strike every 1.5 seconds across the whole summit, one in
  four of them large. A blind dash then lands in a live circle roughly once in 200.
- **Decided:** distant bolts also hit the cloud sea and the spires around the summit. They
  only look and sound like a storm and can't hurt anyone.
- **Proposed:** distant bolts are rare in phase one's clear sky and come often in phase
  two's storm.
- **Proposed:** a slowed player near a tornado can still escape a small circle, but not a
  large one. Tornadoes keep away from the edge, so their pull never drags anyone off.
  Their stronger pull on players in the air punishes constant jumping.
- **Decided:** one tornado at the start of phase one, a second once the Roc has lost half
  of phase one's health, and a third in phase two. This may be too strong; tune it after
  playtests.
- **Decided:** tornadoes are permanent once they spawn. They stay through the dive, the
  stuck window and the brawl.
- **Decided:** a player caught in a tornado's core is lifted, spun and thrown out with a
  few hearts of damage, always toward the middle of the summit.
- **Decided:** tornadoes can't be destroyed; they are just wind. Movement abilities such
  as dashes, blinks and walls help players get out of them.
- **Decided:** tornadoes drift slower than walking and keep apart from each other and from
  the edge. The dive's marked area never lands on one. They were meant never to chase
  anyone; the second-playtest build tries a slow creep toward players (see below).
- **Decided:** a player who was just thrown can't be caught again for a couple of seconds,
  so tornadoes can't juggle anyone between them.
- **Decided:** the tornado count is the same in co-op. The aimed strikes already scale,
  since each player draws their own.
- **Proposed:** the strike circles are white-gold and crackle as they form, so players can
  hear one forming behind them. They come quick and hard, unlike the Necromancer's slow
  lobbed fireballs.
- **Decided:** once free, it fights on the ground with three kinds of attack:
  - **Scream blast:** it tucks in and takes a heavy breath, then screams a blast of air,
    sound and lightning in a straight horizontal line ahead. Everyone in the line is hit,
    so players lined up behind each other are all caught.
  - **Beak swings and the Thunder Bite**, its melee. (Decided 2026-10-19: the small peck
    became the Thunder Bite, a big area attack, because a giant shouldn't nip one player.)
  - **Wing wave:** a big wave from its wings that pushes players away.
- **Decided:** every place to stand has an answer, so the brawl is about reading where
  its head points. Long windups and heavy hits, with starting numbers against full
  diamond:

  | Attack | Where it hits | Warning | Damage |
  |---|---|---|---|
  | Storm Scream | A line ahead, 6 blocks wide, across the summit, in racing crackles | A huge breath ~1.5 s while turning to a player; aim locks 0.3 s before | ~8 hearts, shoved back along the line |
  | Thunder Bite | Everyone within 5 blocks of its bill as it snaps shut in the air where its prey stood; it leaps up to 10 blocks to get there | Rears up slowly and holds, crackling, ~2 s; aim locks 1 s before | ~8 hearts, big push away |
  | Storm Sweep | Its whole front at chest height, then a crescent of crackles rolling out to 22 blocks | Neck coils far to one side ~1.25 s, bill crackling | ~5 hearts and thrown hard sideways; the wave ~3 hearts unless jumped |
  | Thunderclap | Players hugging it or behind it: a crush under it, then a ring rolling out to 16 blocks | Deep crouch, then leaps 9 blocks up with a whoosh and dust blowing out, hangs at the top | ~8 hearts crushed, ~3 and a big push from the ring; jump the ring |

- **Proposed:** the scream is too wide to sidestep casually. It can't be jumped, and
  behind the Roc is safe from it.
- **Decided:** it hurts a player it steps on as it shifts its feet or moves, but it never
  attacks with its talons.
- **Decided:** it mostly stays where it landed, but it has a movement ability in the brawl
  so it can't be pinned against the edge or kited from range.
- **Decided:** the brawl lasts 10–20 seconds. Damage thresholds decide when it takes off
  and when phase two starts. It takes off with a huge wing spread whose gust blasts
  everyone away from it without damage, then flies up.
- **Decided:** damage alone decides when it takes off, with no timer: a team that deals
  less damage simply brawls longer. Phase two starts at half health. If its health
  crosses that line during a brawl, the takeoff gust leads straight into the cinematic.
- **Proposed:** each landing ends once it has lost about an eighth of its health, sized so
  a typical team needs 10–20 seconds. Phase one then takes at least four landings.
- **Decided:** the brawl's movement abilities are scary with a hint of cartoon:
  - **Pounce**, its normal way to move, reworked 2026-10-19 as the **Raptor Strike**: it
    stalks low with its tail lashing and its head locked on its prey, coils, then flies
    flat and fast at them and strikes talons first, with no floor circle. Anyone under it
    is crushed, and the landing sends out a jumpable ring like the dive's. It mantles over
    the spot before settling. It doesn't get stuck.
  - **Stampede**, its answer to a player hitting it from range: it scrapes the rock like
    a bull and thunders across the summit at that player. It can't stop in time, so it
    skids for blocks, feet scrabbling and sparks flying, then whips its head around.
- **Proposed:** starting numbers for the movement abilities:
  - Pounce: about 1.6 s of stalk and coil (aim locks at 1.2 s), then 1 s in the air at
    most 4 blocks up. No circle. About 10 hearts to anyone within 5 blocks of its landing
    and 3 from the ring. It mantles for about 0.8 s and settles by 4 s.
  - Stampede: two scrapes over about 1.2 s while it turns to the ranged player, then a
    straight run about 6 blocks wide. About 8 hearts to anyone trampled, who is tossed
    aside. The skid leaves about 1.5 s of opening. It always stops well short of the
    edge, and it waits at least 8 seconds before stampeding again.
- **Proposed:** the dive always lands far enough from the edge that neither the wing wave
  nor the takeoff gust can push anyone off, so the no-edge rule holds. Being pushed into
  a tornado is a deliberate danger.
- **Proposed:** it dives on a steady rhythm, not by chance.
  Starting guesses: about 15–20 seconds in the air, 3 for the dive, 6 stuck and 10–20 of
  brawling.
- **Proposed:** no ward while it perches. A long-range spell that reaches it still
  counts, but the fight is balanced as if nothing can.
- **Decided:** the phase change is the one big set piece: a cinematic in which the sky
  turns dark and stormy.
- **Decided:** in phase two its tornadoes are larger, and its lightning strikes are larger
  and hit harder.
- **Decided:** phase two's identity is "the storm is on its side". Nowhere is safe, the
  ground is always live, and the Roc comes down to the players more often.
- **Decided:** phase two keeps phase one's loop: the air stretch, a heavy attack, the stuck
  window, then the brawl. What changes is the attacks it uses, not the loop.
- **Decided:** phase two adds a chain smash. Like the dive, it slams its beak into the
  ground, but several times in quick succession in different places, aimed at players.
- **Decided:** the first smash lands on a spot picked at a player. Each later smash is also
  aimed at a player, but it can only move a limited distance from the previous landing.
  It never seems to teleport, yet the whole chain still covers a lot of ground. The hop
  distance is a sweet spot to find in playtests.
- **Decided:** starting numbers from the chain smash sandbox: each hop moves at most 25
  blocks. The rest are the sandbox's defaults until playtests: 4 smashes, circles of
  radius 8, a 2 s warning before the first and 1.2 s before each later one, and a 0.4 s
  pause after each smash.
- **Built for the first playtest (Oct 14), not yet decided:** phase two with these starting
  picks, chosen to test in game rather than in a sandbox:
  - random strikes only during the brawl;
  - live ground after each large strike, 2.5 s at half a heart every half second;
  - strikes of radius 3.5 and 7 (5 and 9 hearts), and tornadoes of radius 7 with a third one;
  - a 15-second air stretch;
  - a lethal first smash like the dive, about 6 hearts from each later one, and a jumpable
    ring from every smash.

  The cinematic is a short in-engine stand-in, the summit keeps all its spires, and the
  defeat simply ends the fight.
- **Decided (first playtest, Oct 15):** the user played phase one and asked for:
  - half the size (see above);
  - eagle eyes set forward under a heavy brow, so its eyes, not just its beak, look at you;
  - a revamp of every animation, flight included: it mostly seemed to sit still while
    damage happened anyway. Its head moves like a bird's on the perch, snapping round to
    look at players;
  - a tornado that does something, with textured cubes instead of plain grey ones;
  - a thin layer of cloud over the summit for phase one's lightning to fall from, instead of
    a clear blue sky.
- **Built for the second playtest (Oct 15), not yet decided:**
  - **Spires:** on each one it lands, rears up and calls a large volley down, a strike for
    each challenger (up to four), with a bolt from its raised bill into the clouds, glares,
    then flies on. It dives only from a
    spire, after its call.
  - **Its gaze:** it holds still, then snaps its head to the player it strikes at or attacks,
    or to you. It banks into its turns in flight.
  - **Tornadoes:** they catch anyone within 45% of their radius, whirl them about 10 blocks up
    for 1.8 s, then throw them toward the centre with no fall damage. Their winds drag
    players in and around from 1.8 times their radius. In the air stretch they creep toward
    the nearest player at a quarter of walking pace; in the brawl they only wander.
  - **Cap cloud:** phase one's cap cloud is a broken grey deck about 58 blocks over the summit
    that frays out about 125 blocks from the centre. It gathers while a Roc fights there, and
    phase two's storm replaces it.
- **Proposed:** in the cinematic it climbs into the clouds and the arena goes quiet. The
  sky darkens and thunder rolls in. A huge bolt strikes it and it starts to glow
  white-gold. It dives back through the clouds as bolts shatter several spires, then
  lands on the tallest one left with its wings spread. Its body doesn't change; the
  weather does.
- **Proposed:** each smash marks a large circle where a player is, and the circle stays
  put once marked. In co-op each smash turns to a different player, like the Guardian's
  triple slams. It rips free at once between smashes, and only the last one leaves it
  stuck. Smash circles keep away from the edge, and the last always lands where the wing
  wave can't push anyone off.
- **Proposed:** in phase two the chain smash replaces the single dive. The sky strikes on
  its own, there are fewer perches, and strikes keep falling while it brawls.
- **Decided (Oct 16–19):** it is built from solid, chunky blocks with a detailed pixel
  texture, like a big modded boss, and looks like a bearded vulture: a rust neck, breast and
  crest, slate wings and back, rust feathered legs and a long wedge tail. Its face is a
  demon's, with steep spiked brows over glowing red slit eyes set deep in a dark mask. The
  crest flares when it screams, calls or winds up and lies flat in flight. Huge black
  sickle talons grip the rock and the spires. Its long hooked beak is still its main weapon
  and reads from a distance. Lightning crackles around its head; its body has no lightning
  marks.
- **Proposed:** its lightning is white-gold, unlike the Guardian's cyan core and the
  Necromancer's soul-blue fire. Once the storm charges it in phase two, the crackle never
  settles.
- **Decided:** the entrance is an aerie at the top of a mountain in the Overworld.
  Ringing a big storm bell there calls the Roc. It attacks, snatches the player and throws
  them onto the arena.
- **Built (Oct 27):** the aerie is an abandoned Windcaller summoning gong on a levelled peak
  summit whose ground comes from the biome. Striking it twice takes the striker and their nearby
  party up through the intro below. Until shards exist, a win fills reward chests at the aerie and each
  victor claims one Ultimate spell book there, once per aerie. Like the other bosses, it has
  no death yet; deaths come with the polish pass.
- **Decided:** every player sees their own version of the intro, with their own skin as
  the one snatched. Only that player appears in it; teammates meet them on the summit.
  It plays on every attempt and can be skipped.
- **Decided:** high in the air, the player struggles in the Roc's talon in a chaotic
  fight before it throws them at the summit. How they survive the landing depends on
  their wand's element.
- **Decided (Oct 27):** the intro is about 15 seconds, held Sneak skips it, and it plays in
  ten shots. Shots 1–6 are first person, then it cuts to third person for the struggle, the
  throw and the landing:
  1. **Quiet (0–2 s):** the last toll fades; wind, sideways snow, the light dims. The sky is
     empty, because the Roc stays unseen until the snatch.
  2. **The caw (2–2.5 s):** a loud caw from above and behind.
  3. **The snatch (2.5–3 s):** black talons snap into the edges of the screen, a jolt, and the
     ground falls away.
  4. **Carried off (3–5 s):** looking down between the talons as the peak shrinks; its wing
     shadows sweep over with each beat, and each beat lurches the view.
  5. **The reveal (5–6.5 s):** you look up and see it for the first time. It screams down at
     you, head bent, red eyes, lightning round its head.
  6. **Storm clouds (6.5–8.5 s):** cloud fills the view and lightning lights it from inside;
     the Roc is a black shape between flashes. This shot hides the move into the sky realm, so
     it replaces the loading screen and stretches while the summit loads, with a short minimum.
  7. **The struggle (8.5–12 s), close third person:** above the sea of clouds, the camera cuts
     beside the talon. The player, in their own skin, is clamped in its claws, kicking and
     pulling at its toes. Its head looms above, glancing down and snapping. The camera is
     shaky and circling, lit by flashes. The player frees their wand arm and strikes the talon
     in a flash of their element's colour.
  8. **The throw (12–13 s):** it shrieks and flings them; the camera follows behind them as
     they tumble toward the summit.
  9. **The landing (13–14.5 s):** they crash into the snow, roll and push up to their feet
     facing the home spire, as the Roc sweeps overhead and lands on it.
  10. **Hand back (14.5–15.5 s):** the camera glides into the player's eyes, the letterbox
      bars slide away, and the fight begins.
- **Decided (Oct 27):** the Roc is a near-black silhouette with glowing red eyes in the
  clouds and against the sky; lightning flashes rim-light it for a moment. Above the clouds it
  is dark but readable. The camera moves a lot: wingbeat lurches, shake, tilts and whip pans,
  with cloud layers and wisps across the view.
- **Decided (Oct 27):** build it breadth first: one shared landing for everyone now, with
  the element only colouring the wand strike's flash. The six element landings below come in
  the polish pass. A custom Roc voice comes later; for now its existing screech.
- **Decided (Oct 27):** each player sees only their own scene. Teammates are hidden on that
  client until control returns, and the fight starts once everyone has landed or skipped. A
  player who skips waits on the summit.
- **Built (Oct 27):** a first version of the intro, played at half the speed first sketched
  (about 30 seconds), after an animatic was reviewed in the browser. It plays in place of the
  loading screen: the server moves the player into the sky realm while the storm cloud covers
  their view, and the cloud shot holds until the summit has loaded and drawn. The Roc and the
  player are drawn as GeckoLib puppets on the scene's own clock, with the player's own skin,
  and the talon has its own jointed toes for the grip. Sounds are vanilla stand-ins and the
  wand isn't drawn in the puppet's hand yet.
- **Built (Oct 28), after the user's review of the in-game video:**
  - The landing insert holds 2 seconds longer on the perched Roc.
  - Its name moved below its feet so it no longer covers its head.
  - The fight now opens with the Roc summoning the first tornado from its spire, and every
    tornado touches down from the cloud over 2.5 seconds instead of appearing whole.
- **Decided:** the landings go bigger than the spells can in normal play.
- **Proposed:** every landing takes the same time, about 3.5 seconds from the throw to
  control, and ends in the same standing pose facing the Roc's spire. Their effects fade
  within a few seconds, so the arena starts clean.
- **Proposed:** a first pass at the six landings:
  - **No element:** the wand sputters a beam straight down that barely slows the fall.
    They crash, roll and stagger up.
  - **Fire:** they fall wrapped in flame like a small Meteor and land in a crouch as a
    ring of fire bursts across the rock.
  - **Wind:** Zephyr Strike wings unfurl mid-fall. They glide a curve past the Roc's
    spire and land in a gust that blows the snow outward. (Alternative: an Updraft just
    before impact.)
  - **Stone:** rock gathers around them as they fall until they are a boulder. They
    crater into the summit, and the shell crumbles off as they rise.
  - **Nature:** a Springbloom flower thrown below them launches them in one high, gentle
    arc, and they land in a burst of petals.
  - **Space:** they throw their Astral Double down ahead of them. It hits the rock and
    cracks, and they swap into its place as it shatters. (Alternative: a Blink just
    before impact.)
- **Proposed:** Windcallers are masked cultists who roam the mountain peaks. They dash,
  throw daggers and glide like wand players.
- **Proposed:** players of every element can fight it. Its damage window is on the
  ground, and no part of the fight relies on Wind's mobility spells.
- **Decided:** build it in the same order as the other bosses: the map first, then the
  fight, then the cinematics.
- **Open:** whether Windcallers appear in the fight; the intro's exact shots and timings,
  and the details of each landing; fight length and the gear it is tuned against.

## The brain (November 17)

The developer liked the choosers built for the Pyre King and the Guardian and asked for the
Roc's: "I think the Big Bird is going to be one of the hardest to fight, because it's not
going to be like any other mob. It's just so large, so we can really plan out and fine-tune
this fight. We also need to take into account that this is Minecraft, so players aren't
going to move like Elden Ring or Souls-like players."

What the old fight did, measured against a player who walks at 4.3 blocks a second while
watching it, sprints at 5.6 (facing away from it) and has no roll and no hit immunity:

| Part of the fight | Problem |
| --- | --- |
| Storm Scream | Its aim followed its target until 0.3 s before a line 6 blocks wide. On foot it always hit. |
| Raptor Strike, Thunder Bite | Their aims locked 1.1 to 1.6 s before a 5-block hit. They never landed on anyone who kept moving. |
| Dive | Its landing was chosen from the tornadoes, as near the centre as they allowed. Anyone away from the middle was never under it. |
| Chain smash hops | 1.2 s to leave an 8-block circle placed on the player. On foot every hop hit. |
| Choosing in the brawl | At random from whatever reached, never the last attack again. It read nothing about its target and never strung attacks. |
| Choosing in the air | Nothing: spires in a fixed order, the same call every visit, the dive on a timer. |
| Turning | 300 degrees a second, so standing beside a 23-block bird meant nothing. |

### Identity

- **Decided:** the Roc is a raptor. It watches, the storm herds, and it commits on whoever is
  predictable. The Guardian takes ground away and the Pyre King closes distance; the Roc
  punishes straight lines and habits.

### Rules for every attack

These follow from Minecraft movement, and the developer agreed them with the plan.

- **Decided:** a hit is either an area to leave or a strike aimed ahead of a runner. Nothing
  locks on, and nothing needs a movement spell to survive.
- **Decided:** every warning has a sound and a mark on the rock, because a sprinting player
  is facing away from the Roc and cannot read its pose.
- **Decided:** jumping is a habit, so ground rings alone do not threaten. What a jump does not
  clear (the chest-high sweep, the scream) answers players who jump everything.
- **Carried over from the other bosses:** eating is punished at once; openings are tight
  (1.25 s solo after a string); attacks must hurt; weighted chance, not fixed thresholds.

### What the developer decided

1. **Slow body, fast head: agreed.** Its body turns 80 degrees a second; its head stays on
   its prey. Getting beside it takes its bill away until it has turned, and the Thunderclap
   is its answer.
2. **A lethal dive aimed at the players: left to the agent's judgment.** It now lands where
   they are, so its circle went from 14 blocks to 12. From its middle a sprint gets out with
   about half a second to spare (it had under 0.2 s at 14) and a walk still does not, the
   same rule as the Guardian's leap. Aimed strikes stop while it falls, so nothing is aimed
   at a player who is running out of a lethal circle. The earlier rule still holds in the
   part that mattered: the circle is fixed the moment it is marked and never chases.
3. **The low pass: wanted,** "like plane flybys in video games where he shoots a line of
   electricity on the ground in a line and the players avoid the line of fire but can also
   shoot back." This changes the earlier decision that the air stretch is pure survival:
   during a pass the Roc is in spell reach and can be hurt.
4. **The Raptor Strike's marker: agreed.** The October 19 decision (no floor circle) is
   replaced: with its aim locking as it launches, its shadow falls on the landing spot.

### What was built (November 17, not yet played)

See [Storm Summit](../reference/storm-summit.md#phase-one) for exactly what it does. Each of
these is a first guess for the playtest to correct.

- **Leads.** Each aim follows where its target will be when the hit lands and locks about a
  second before it: the scream 0.9 s, the bite, its leap and the Raptor Strike 1 s. With the
  lead at full strength a straight sprint is hit dead centre, a walker who merely stops is
  still hit, and turning back after the lock clears a sprinter by more than a block. A
  half-strength lead was worked through on paper and hit everything, a reversal included.
  The server fixture runs both cases against the scream: a straight sprint is hit, and
  turning back six ticks after the lock is not.
- **Lock tells.** A crack at each lock; a ring of sparks under the bite; sparks along the
  scream's line; the Raptor Strike's shadow. The spark marks are vanilla particles until a
  playtest says whether they are seen at all.
- **The chooser's weights, the strings and the rest** are in
  [the reference](../reference/storm-summit.md#how-it-chooses-in-the-brawl). The rest was
  0.9 s after every attack; it is now 1.25 s after a string and 0.2 s inside one, which
  averages about the same in phase one and tighter in phase two.
- **"Standing still" is punished only in front of it at scream range.** Under its bill it is
  what a close-range build does in the opening, as with the Guardian.
- **A dash is punished, not led.** The lead ignores a dash or a blink; the Roc remembers it
  for 1.5 s and cuts its rest short, on the reasoning that the player's movement spell is
  then on cooldown.
- **Three calls.** The volley (keep moving), the fork (turn aside) and the cage (hold still)
  ask for three different answers from the same circles. The cage is the one that punishes
  the habit the rest of the fight builds: it hits whoever runs. Each call has its own pitch
  of caw so it can be told apart by ear; whether that is enough is for the playtest.
- **When it dives.** After two calls or three on Normal (it was always three), sooner on a
  good read. Phase two may dive after one.
- **Chain smash hops** show their circle as the last slam lands and wait 0.3 s longer in the
  rock, so a hop's circle warns for 1.9 s where it warned for 1.2 s. The hop itself is
  unchanged.
- **The low pass** flies in the spire hop's clip and the flight loop, with its head turned
  down onto its lane by the gaze. It has no clip of its own. Its lane is a row of strike
  circles rather than a drawn strip, so it reads in the lightning's existing language. It
  does about eight hearts once, to anyone in the lane, jumping or not.
- **The spire it hops to** is the neighbour nearer the players, which keeps it in their view.
- **Solo health is unchanged** (2,400) until a logged fight says otherwise (it was lowered to
  1,000 after the [rework's first playtest](#the-reworks-first-playtest-december-3)). Each extra player
  added 1,600 until the December 1 group playtest, where four players could not dent its
  7,200 and the fight dragged; that became 35%, and 15% after December 26, as for
  [every boss](../reference/progression-and-controls.md#boss-health-in-a-party). Being hit
  during a pass shortens the next brawl.

### What to look for in the first playtest

- Whether a lock can be told (the crack, the sparks) by a player who is running away, and
  whether one second is enough to act on it.
- Whether turning back to dodge feels fair or fiddly, and whether circling it (the commonest
  Minecraft movement) is hit as intended.
- Whether the slow body makes it feel heavy or merely slow to respond, and whether getting
  beside it is worth doing.
- Whether the dive on the players is escaped with a sprint often enough, with tornadoes about.
- Whether the three calls can be told apart in time, and whether the cage feels like a trick
  or like a read.
- Whether the low pass reads as the Roc shooting the lane, whether it can be hit as it
  crosses, and whether it runs too long.
- Whether the air stretch still drags, now that it varies.
- Whether strings read as strings, and whether 1.25 s is an opening a close-range build can use.
- In co-op, whether its attacks rotate fairly and whether the Thunderclap answers a second
  player beside it.

## The rework (December 3)

The developer played the November brain and asked for the fight to be reworked:

- "The wave design where the fight starts out where you can't fight and you just dodge the
  lightning was very hard, confusing, and not very fun." They asked for a fight that is
  "more on actually fighting the Roc", with "some dodging-esque abilities, like when it goes
  into the air sometimes and does those flyby attacks shooting a line of lightning."
- "A big part of the fight is looking at rings on the floor to dodge the lightning and
  waves. I think we really need to focus more away from that style of fighting because it is
  really boring and tedious looking at the ground the whole fight."
- On the look of force: the ranged lightning "seems really soft and see-through". When the
  dive lands on a player it should do a lot of damage, "but instead of having a ring that
  represents a shockwave, I want it to be a physical shockwave that pushes the players back
  a bit. That way, even if it won't do much damage, it'll still feel like there's a lot of
  force there." And: "air rings, like in those anime fights, to represent air or force.
  They would be kind of like white rings. We can do something similar for the wing beat
  attacks."

This replaces the earlier decisions that the Roc spends most of the fight on its spires
calling lightning, that the dodging stretches are pure survival, that strikes of two or
three bolts are the fight's main threat, that landings release a jumpable shockwave, and
that every warning has a mark on the rock. The three calls, the cage and the fork, the
aimed and random strikes, live ground and every ring are gone from the game.

### What the developer decided

1. **Brawl with sky stretches.** After the opening summon it dives at once, and the brawl is
   the fight. Every eighth of its health it takes off, attacks from the air where it can be
   shot, and dives back. (The other options offered were a brawl with no perching at all,
   and keeping the waves but shortening them.)
2. **Every ring removed.** No attack sends a ring across the floor to be jumped. The
   Thunderclap only crushes under it and blows players back; the dive hits only its circle.
3. **All three new attacks from the air, beside the flyby:** the talon swoop, the wing gale
   and the feather volley.
4. **Thin line and one dive circle.** The flyby draws one thin spark line and the lightning
   itself; the dive and the chain smash keep a single large circle each.
5. **Force is shown by a shove and white rings of air,** not by a ring on the floor that
   deals damage. Lightning is drawn solid.

### What was built (December 3, not yet played)

See [Storm Summit](../reference/storm-summit.md#phase-one) for exactly what it does. Each of
these is a first guess for the playtest to correct.

- **Each attack from the air is read off the bird.** The flyby's line is where its body
  points; the swoop is aimed by its body and locked with a screech; the gale blows the way
  it faces; the feathers leave its wings. Only the flyby marks the rock, with its one line.
- **Each has a different answer,** so the stretch does not repeat itself: leave a line, step
  aside late, brace, stand in a gap. All four keep it in spell reach, and damage dealt there
  shortens the next brawl, as the low pass did.
- **One attack from the air a stretch, two in phase two.** From the takeoff to the dive's
  impact a phase-one stretch is about 20 seconds, of which the takeoff and its landing are
  seven; the old air stretch ran half a minute or more. Whether that is still too long away
  from the brawl is for the playtest.
- **The swoop's dodge is easier than the brawl's leads:** a walk aside after the lock clears
  it, where the scream and the bite need a turn back at a sprint. The developer found the
  old fight very hard, and a diving bird is harder to judge than one standing on the rock.
- **The gale deals no damage.** It is the fight's push: it sets players up for the dive that
  follows it and moves them toward the tornadoes. Sneaking braces against it, which gives a
  player something to do other than run.
- **The gale is only ever a stretch's last attack,** because it ends in a hover with no
  spire under it. The Roc dives out of the hover.
- **Feathers are slower and weaker than lightning** (about four hearts, 20 blocks a second)
  and come in a fan with gaps, so the answer is a small step, made while looking up at them.
- **Blasts.** A landing's shove is strongest beside it and falls to two fifths at its edge,
  reaches at least twice as far as what the landing hurts, and never pushes off the rim.
- **The "jumped its rings" read is gone** from the brawl's chooser with the rings.
- **What still marks the rock:** the dive's and each chain-smash slam's circle, the Raptor
  Strike's shadow, the flyby's line, and the spark marks under the bite's and the scream's
  lock. The last two are small and brief; they stay until a playtest says whether they are
  looked at.

### What to look for in the rework's first playtest

- Whether the fight now feels like fighting the Roc, and whether a sky stretch is a welcome
  change of pace or an interruption.
- Whether each attack from the air can be read by looking up, and whether any of them sends
  the eyes back to the floor.
- Whether the flyby's thin line is seen in time without its circles.
- Whether the swoop's screech is enough to time the sidestep, and whether its talons hit
  where they appear to.
- Whether the gale's shove is felt as force, whether sneaking is discovered, and whether a
  dive straight out of the hover is fair.
- Whether the feather fans leave a gap that can be found in time, with seven in phase two.
- Whether the blasts feel like force without damage, and whether the white rings of air read
  as air rather than as something to jump.
- Whether the lightning now looks solid.
- Whether any of the remaining marks on the rock should go as well.
- From the November list, still unplayed: whether a lock can be told by a player running
  away, whether turning back to dodge feels fair, whether the slow body feels heavy or
  merely slow, whether strings read as strings, and how its attacks rotate in co-op.

### The rework's first playtest (December 3)

The developer played it solo with a new element and died nine times, the longest try
about four and a half minutes. They said:

- "It is really over-tuned in terms of health, just because most of the time players will
  be using their primary fire. The [Roc] has a ton of health, and it's a very tough fight."
- "Its flying animation is messed up, where its head is upside down."
- Earlier, from a screenshot: "The lightning doesn't really seem to be coming out of the
  [Roc's] mouth."
- "The ability where it does the full leap, that one does too much damage. It insta-kills at
  full armor. I think I would like it to do maybe 6 or 7 hearts of damage at full diamond
  armor." On Normal (their world's difficulty) that is the Raptor Strike, whose crush took
  ten hearts through full diamond, all of a full-health player's.
- On the gong: "Pressing it once works, but after that it is very inconsistent if pressing
  again will trigger the intro. It often takes multiple tries to get the boss fight started."

What changed:

- **Health is set by primary fire.** Every primary fires once a second for 6 to 7 before
  levels, so 2,400 was more than 320 perfect hits, and a brawl's eighth alone was over 40.
  Solo health is now 1,000: an eighth is 125, about twenty hits, so a brawl runs about half a
  minute with the dodging. Its other damage is unchanged until a playtest at this health
  says whether the fight is still too hard.
- **The Raptor Strike crushes for about six and a half hearts** through full diamond on
  Normal, the middle of the developer's six or seven: 27.4 raw where it was 35.9.
- **The gong counts every fresh second strike.** To ignore a held right-click, the server
  swallowed any strike within half a second of the last one, and each swallowed strike
  restarted that half second, so quick or repeated clicking never confirmed. A held key
  repeats every four ticks, as fast as a player clicks again, so only the client can tell
  them apart: it now sends no strikes while the key stays down, and the server confirms any
  second strike within five seconds.
- **The upside-down head was a bug,** not the clip: since October 22 the code that levels its
  head in a banked turn built its turn with JOML's `Quaterniond.rotationX`, which in
  Minecraft's JOML (1.10.8) returns a half turn about the wrong axis. Every bank or look into
  a turn flipped the head. The rework flies it far more often, so it showed. The gaze
  contract now checks banked turns in the world.
- **The flyby's bolts leave its open bill** where the head is drawn, not where the clip's bill
  is; its beak drops open and its mouth blazes with crackles while they fire.
