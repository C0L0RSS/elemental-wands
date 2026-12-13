# Pyre King

The Fire shardbearer: a swordsman with a chained sword. His design and the reasons behind
it are in his [design notes](../design/pyre-king.md). This page covers what is in the
game: his fight, his body, and his arena, the
[Burned Throne Hall](#the-burned-throne-hall).

Since November 10, 2026 he has a first-pass fight. It has been tested by fixtures and read
by three reviewing models, whose findings were fixed the same day. The developer fought
him three times in Lunar on November 11; what they said is in his
[design notes](../design/pyre-king.md). Its damage is set for diamond to netherite armor;
his health and timings are first guesses.

## Commands

Summon him with `/summon elementalwands:pyre_king`, or in his hall with `/ew hall summon`.
He engages within 34 blocks. In a party encounter, he fights the players admitted at the
start. A standalone summon can fight any nearby Survival or Adventure player.

| Command (operators only) | Effect |
| --- | --- |
| `/ew pyreking fight` | The nearest Pyre King within 48 blocks fights. This is his default. |
| `/ew pyreking calm` | He stands passive in his guard. |
| `/ew pyreking move <name>` | He uses that one move on you, then stands passive. It only hurts in Survival or Adventure. |
| `/ew pyreking unbound` | The phase change starts as soon as his move in hand allows. He must be fighting. |
| `/ew pyreking status` | His phase, move, health and fires. |
| `/ew pyreking intro` | In his hall only. Replaces any Pyre King there with one on his throne and plays [his intro](#the-intro) for everyone in the hall. The fight follows. |
| `/ew pyreking <clip>` | He plays that clip from the start and stands passive. `walk` and `run` loop. |
| `/ew pyreking stop` | He returns to his guard. |

The moves are `royal_cut`, `royal_cut_three`, `thrust`, `turning_cut`, `overhead`,
`brand`, `cast`, `zip`, `hook`, `lunge`, `haul`, `snare`, `drag_down` and `unbound`. The clips are `idle`, `walk`, `run` and one per move; the
[art README](../../art/pyre_king/README.md#clips) describes each.

## The fight

His active sword and chain swings, Pyre Brand and burning ground can break
[player summons](spells.md#boss-attacks-and-summons). Pillar cover applies to
them too. A flower standing in a fire lane cannot block its ignition.

Listen for an iron ring before the blade swings, moving links before a chain
attack and a rising roar before the Pyre Brand. Server particles mark the
attacks. The fire blocks on the floor (`block/PyreKingFireBlock`) crackle softly.
During Unbound all six lanes catch together. Each has a quiet ignition at its
source so the central blast carries over them, even right next to the King.

He is a hand-written rule system, as souls-like bosses are. `PyreKingRules` holds a table
of moves and a chooser; `PyreKingCombat` runs one move at a time.

**Hits come from the animation.** `art/pyre_king/build_art.py` samples every attack clip
120 times a second and writes where his wrist, the sword's pommel and its tip are
(`pyre_king_tracks.json`, read by `PyreKingTracks`). Each tick the server sweeps the blade,
or the chain and blade, between those samples and strikes whoever the sweep crosses. So a
blow lands where and when it is drawn.

- Each move names the moments its weapon can hit (its windows), how thick the weapon is, and
  a height rule:
  - a **cut** reaches down to the floor under the blade, and no deeper;
  - a **low sweep** misses feet 0.6 or more above his floor (jump it). Only Unbound's chains
    sweep low;
  - a **thrown sword** hits only where it really is.
- **One mistake, one hit.** A combo is a run of blows less than 1.2 s apart. A player takes
  at most one heavy hit (24 or more) per combo.
- **Shields.** A raised shield stops one blow and is knocked aside for 5 s, as by an axe.
  The next blow of the string can still land. Fire on the floor, the Pyre Brand's
  included, ignores shields.
- **Stone stops him** (the developer's choice, Nov 11). A pillar between him and a player
  shelters them from his blade in hand, the Cast's pull-back, the Hook and the Snare.
  Unbound's chains and his fire on the floor stop at stone too.

**Pace.** The clips are baked art, and each is played at its own tempo: a table in
`PyreKingRules` says how fast each part of a clip runs. The server sweeps his blade by that
table and every client draws him by it, so a blow still lands where it is drawn. Changing
the pace of the fight is a change to that table; the clips are not baked again.

- The developer's first playtest (Nov 11) found him slow: at range he only threw his sword,
  the throw was easy to dash, the pause before the spinning cut was easy to walk out of, and
  he took too long between attacks. The tempo table is the answer to that.
- Sword strings play 12% faster, and the return to his guard after the last blow 60% faster.
- The Cast's wind-up plays 40% faster. He stood 2.2 s with the sword out; now 0.44 s.
- The Zip and the Lunge cut 0.1 s after he lands (it was 0.22 s), and the wait before the
  chain takes him is cut.
- The Haul, the Snare, the Pyre Brand, Drag Down, Unbound and the intro's clips play as they
  were made.

**Moves.** Times are seconds from the start of the move, as it plays. "Free" is when he may
act again.

| Move | Warning | Can hit | Free | Notes |
| --- | --- | --- | --- | --- |
| Royal Cut | 0.49, 1.23 | 0.79–1.04, 1.54–1.85 | 2.4 | Tracks until 0.67, steps in up to 1.5; the backhand may turn 45° toward the dodge |
| Royal Cut (three) | + 2.01 | + 2.32–2.5 | 3.03 | Phase two. If an earlier blow landed he calls the third off; it leaves a 12-block line of fire |
| Thrust | 0.31 | 0.71–0.87 | 1.42 | Aim freezes at 0.31; he drives 2.4 forward, so it reaches about 8 |
| Turning Cut | 0.22 | 0.61–0.77 | 1.32 | Cuts the half behind him and ends turned about |
| Overhead | 0.22 | 0.62–0.78 | 1.33 | Aim freezes at 0.45; a line straight ahead, about 7.5 long |
| Pyre Brand | 0.1 | 1.7–3.5 (the floor burns) | 4.1 | Aim freezes at 0.5 and the floor shows. No blade strikes: a fan of floor from 2.6 to 12.6 out burns; see [below](#the-pyre-brand) |
| Cast | 0.34 | 0.62–0.93 (throw), 1.43–1.7 (pull-back) | 2.0 | Aim freezes at 0.51 and leads a moving target, so the sword lands 0.42 s later. Two separate tests |
| Zip | ring | 0.65–1.02 | 1.59 | Follows a Cast: the chain hauls him to the sword (he lands at 0.58) and he spins into a cut |
| Hook | 0.44 | 0.74–1.06 | 2.19 | Aim freezes at 0.61. Catches and drags; the Overhead follows a catch |
| Lunge | 0.35 | 1.13–1.49 | 2.06 | Aim freezes at 0.45. He slings the sword short, lands at 1.03 and spins into the cut |
| Haul | 0.05, ring | none | 0.85 | Only round a pillar. A low sling at 0.3 s; the chain sets him down at 0.8 s, 10 to 28 blocks away. The Snare follows |
| Snare | 0.05 | 0.4–0.77 | 2.3 | Only after a Haul. The Hook with a 0.4 s tell: catches and drags; the Overhead follows a catch. A miss frees him at 1.2 |
| Drag Down | 0.2 | 0.8–1.07 | 1.75 | For a player overhead. Aim freezes at 0.7 and leads a moving target; yanks them to the floor at his feet |
| Unbound | 1.2 | 1.62–1.95 | 4.3 | The phase change |

- **Damage** (raw, Normal; armor and Protection reduce it): sword in hand 21, chain and
  thrown sword 16, floor fire 8, the Pyre Brand's floor 16 as it catches, Unbound's sweep 19, Drag
  Down's yank 5, the Hook's tug 4.
  - It is tuned for plain diamond to netherite armor (the developer's target, Nov 11).
    There a sword blow costs 8.6 or 7.7 of 20 health, so two leave a player alive and the
    third kills. The chain costs 5.8 or 5.2, and a second in his fire about 2.
  - An unarmored player dies to one sword blow. The contract check holds the armored sums.
- **Openings are tight** (the developer's choice, Nov 10, and tighter since their playtest
  of Nov 11): he is free about 0.55 s after his last blow. The contract check holds every
  move but the Cast, Hook, Snare and Haul to 0.3–0.7 s.
- **No stagger** (the developer's choice, Nov 10): nothing interrupts him.

**How he chooses.** While free he runs at his target (5.3 blocks/s, 5.5 in phase two: a
little slower than a sprint, the developer's rule), turning at most 9° a tick, and holds at
3.4 blocks. When his gap runs out he weighs the
moves for where the target stands and picks one by chance, so the same spot does not
always draw the same move.

| Target is | He weighs |
| --- | --- |
| More than 3 blocks up for 1.5 s | Drag Down, once within 18 blocks; until then he closes in |
| Within 6.5 | Royal Cut (most), Overhead, Thrust: his sword in hand and nothing else |
| 6.5–11.5 | Pyre Brand (most), Lunge, Thrust and Overhead where they reach |
| 11.5–14 | Lunge, Cast |
| 14–26 | Cast (most, a little under half), Lunge, Hook |
| Beyond 26 | Hook (most), Lunge, Cast |

A player who keeps their distance is brought to sword range (the developer's playtest,
Nov 11: against a ranged wand he "wasn't really doing any melee attacks"). The Lunge and
the Hook weigh more at range than they did, most Casts end in a Zip, and a Zip or a Lunge
is followed by his next move at once.

What the target just did tilts the weights:

- **Behind him** for 0.4 s: the Turning Cut, heavily.
- **Backed straight away** from his last sword string: the Thrust.
- **Eating or drinking** more than 5 blocks away: he stops waiting out his gap, and the
  Cast and Lunge are weighted up (the developer's choice, Nov 10).
- **Out of sight** behind a pillar: he starts no move at them. He runs round it.
- **Hiding** (out of his sight for 1.5 s): he flanks. He gets round the pillar himself; the
  hall never helps him, and nothing of his passes through the stone (the developer's
  choices, Nov 11). He picks one of two by chance, from those he has a clear flight for:
  - **The Haul, then the Snare** (most often). He slings his sword out to open ground 8 to
    16 blocks from his target and the chain sets him down there 0.8 s after he starts, a
    flight of 10 blocks or more. Of the spots he can fly straight to, he takes the one
    that leaves them furthest from cover. The line he flew burns for 4 s (the developer's
    choice, Nov 11): past a pillar, that is a wall across the way round it. If he can see
    them he whips round and throws the Snare 0.55 s after landing. A catch is dragged to
    his feet under the Overhead.
  - The Snare leads its target by what they did in the last 0.2 s, and its point goes 2.5
    blocks past where they will be. Thrown only as far as them, it fell a block short of
    a player running away from him, every time.
  - **A Lunge round the pillar.** He lands 3 to 5.5 blocks from them with nothing between,
    and spins into its cut. It is open to him only when they are near the pillar's edge.
  - A Cast and a Zip were the first flank (Nov 11) and were dropped the same day: they
    cost him 4 s, which a player circling the pillar outlasts. The Haul replaced them.
  - A Haul or a Lunge is drawn from where it began, so he first turns onto the line of
    his throw, up to 30° a tick.
  - The Snare wastes no time on a target who is behind the stone again. If he loses
    sight of them before the sword leaves his hand he keeps it, and is free 0.3 s later.
    A throw that catches nobody is whipped straight back: he is free 1.2 s in, not 2.3.
  - A target still unseen when a flank ends draws the next after 0.3 s, not 1.5.
  - With no flight open he keeps running round and looks again every 0.5 s.
- **Eating or drinking while hidden:** he flanks after 0.4 s, and the Lunge is the likely
  one, because it lands a blow soonest.
- He never uses a move three times running, and seldom twice. Drag Down is the exception:
  it is all he has for a player overhead.

**Combos.**

- After a sword string he often goes straight into another with no gap: a 50% chance
  and at most three strings in phase one, 75% and four in phase two.
- After a Zip or a Lunge he picks his next move at once: the chain brought him to them.
- After the Royal Cut's first blow he breaks off into the Turning Cut if his target is
  behind him, or often the Thrust if it has backed out to 6.5–9.5 blocks.
- A Cast ends in a Zip when the target is more than 12 blocks from him as the sword lands,
  and 35% of the time otherwise (60% in phase two). In phase two a second Cast follows a
  pull-back.
- Otherwise his gap between strings is 0.15 to 0.4 s in phase one and under 0.2 s in two.
- A move called off part-way (the third cut, a Drag Down whose target has landed) eases him
  back to his guard, so the clip does not go on to show a blow that cannot hit.

### The Pyre Brand

Fire on the floor. It is the developer's idea (Nov 24): he sticks his sword in the ground
and "there's a bunch of fire on their ground", an area to keep out of that cannot be
jumped over. It replaced the Chain Scythe, which they found janky, and a jet of fire that
was built in the Scythe's place and never played; the reasons are in his
[design notes](../design/pyre-king.md#the-chain-scythe-goes-nov-24). It is a first pass
that nobody has played.

- **It is his middle-range move** (the developer, Nov 24: "more of a mid ranged attack since
  close range I want the boss to focus on the real sword swings"). He uses it on a target
  more than 6.5 and up to 11.5 blocks away, and never nearer.
- **The tell.** He steps back and lowers the point of the sword to the floor in front of
  him, the hilt drawn back to his belt, and rears back over it, looking at the floor. His
  aim freezes 0.5 s in. From then every block of floor that will burn shows low flames.
- **The plant.** At 1.52 s he lunges in and drops his weight onto the sword. The blade
  meets the floor at 1.58 s, about 4.1 blocks in front of him, and the fire on it drains
  into the stone.
- **The floor catches** at 1.7 s, 1.2 s after it first showed, and burns for 1.8 s.
  - It is a fan. Its point is 1.5 blocks behind the sword, toward him, so the sword stands
    in its own fire. It opens 35° to either side of the way he faces, 40° in phase two,
    and runs 10 blocks from its point: from about 2.6 to 12.6 blocks in front of him.
  - It burns as blocks of his fire two blocks tall, on every block of floor whose middle
    is in the fan. A jump does not clear it.
  - From the worst place to stand in it, the nearest way out is about 4.5 blocks (4.7 in
    phase two): out through the nearer edge, or on past its end. That is 0.8 s at a
    sprint and just over a second at a walk.
- **What it costs.** 16 as it catches, to whoever is still on it. After that it is his
  floor fire like any other: 8 on contact and once a second. Standing there to the end is
  24, about a sword blow in diamond or netherite armor. A shield and Fire Resistance do
  not stop it. The catch is the only thing that hurts on the tick the floor lights, so
  armor sees one blow of 16 and not two of 8.
- **Stone stops it.** A block of floor the sword cannot see does not burn, so the far side
  of a pillar is safe, and its shadow shows in the warning too. The floor is judged again
  as it catches, so a wall raised across it during the warning shadows what lies behind.
- **He does not spend it on stone.** Once his aim has frozen, a target out of his sight for
  0.4 s, counted from the freeze, ends it: the fire dies, he is free 0.3 s later, and he
  goes round the pillar as he would for any hiding player. A rehearsed move
  (`/ew pyreking move brand`) plays in full.
- **The fire lasts only while the sword is in the floor.** If the move is dropped because
  the last player has left or fallen, its floor goes out with it, caught or not.
- **No blade strikes.** The sword hits nobody on its way into the floor, and a player
  within about 2.5 blocks of him, or beside or behind him, is not on the fan.
- **He kneels behind the hilt** for as long as it burns, and is free 0.6 s after he
  begins to tear the sword out: whoever is off the fan has 1.8 s of him.

**Throws are aimed.** The clips throw the sword at one authored point. At the aim freeze
the server picks the real one and syncs the difference. `PyreKingAim` says how much of that
difference the sword, and for Zip and Lunge his body, has taken at each moment of the clip.
The server's sweep and the client's drawn sword (`PyreKingModel`) read the same numbers.

- A Cast lands where a moving target will be, short of any pillar in the way.
- A Lunge lands him about 3.6 blocks short of that point. Should something still stand in
  his way, he stops against it. A Haul with nothing to get round does the same.
- A hooked player comes in on the sword's hilt and stops 4 blocks in front of him. Moving
  3.5 blocks off the chain (a movement spell) or a pillar in the way snaps it. A pillar
  between him and the player stops the Hook outright.
- Drag Down pulls its catch off a pillar's top sideways, then down: round stone, never
  through it.
- He stands still while the sword is out. The walk during the Cast's wait, planned in his
  design notes, is not built.

**Zip, Lunge, Haul and the Turning Cut move or turn him inside the clip.** The server makes that
real as it happens, so his hitbox is where he is. Clients draw those clips from where the
clip began, so the two do not add up: `PyreKingRenderer` faces him as he faced then and
hands the model's root the shift back to where he stood. His shadow stays under his real
place.

**He is drawn where he is swept.** Three things keep a client's picture on the server's
blade:

- His facing is synced exactly and drawn from that (`PyreKingEntity.facing`). Vanilla would
  let each client swing his body round up to 75° behind his head.
- His position eases over one tick, not vanilla's three, so a fast step is not drawn a
  block behind.
- A clip's time is set from the tick the server named (see below), not from when the
  client first drew it.

**Fire.** Both phases leave fire (the developer's choice, Nov 10). It shows as low licks of
flame for 0.5 s, then burns on contact and once a second. It uses his own damage type, so
Fire Resistance does not stop it. A burn within 1 s of a weapon hit deals only what exceeds it.

- **It is vanilla fire to look at** (the developer's choice, Nov 11: the flat pictures of
  flame it used before "don't really fit in that well in a 3D environment"). Once it
  catches it is blocks of `pyre_king_fire`, which use vanilla fire's own models, textures,
  light, crackle and smoke.
- **It is his own to burn by.** The block does not spread, sets nothing alight, does no
  damage itself and cannot be aimed at or broken. `PyreKingCombat` places the blocks, burns
  whoever touches one, and takes them away when the fire ends.
- A line of fire is the floor cells whose centres lie within 0.6 of it; a tall fire is two
  blocks high. A block goes only into open air over a floor, so it never replaces anything
  in the hall.
- A fire block nobody takes away (he was removed, the server stopped) puts itself out
  after 10 s.

A line of fire stops at a pillar.

| Fire | Height | Lasts |
| --- | --- | --- |
| Where a Cast lands | 1 block | 3 s |
| The Pyre Brand's fan | 2 blocks | 1.8 s, while the sword is in the floor |
| The line a Haul flew | 1 block, 2 in phase two | 4 s |
| The third Royal Cut's line (phase two) | 1 block | 3 s |
| A Cast's pull-back path and a Zip's line (phase two) | 2 blocks | 4 s |
| Unbound's six lines | 2 blocks | 4 s |

**Unbound.** At half health he holds there until the move in hand ends, then plays Unbound
and cannot be hurt. Six burning chains sweep the floor to 12 blocks (jump; a pillar between
you and him shelters you). At 2.7 s six lines of fire are lit where the chains lay. Phase
two starts when the clip ends, or at once if the clip is cut short. A reload while he is
held at half health starts Unbound again.

**Warnings.** Each blow has a sound and a ring of embers at his feet. A throw's line is
marked on the floor from the aim freeze, and a ring marks where a Zip or Lunge will land.
The Pyre Brand shows every block of floor it will burn, as low flames, from its aim freeze.
These are particles sent by the server.

The swing itself has three sounds. Listen for the quick cut across his front,
the lower rush of an overhead blow and the chain paying out behind a thrown
blade. The third blow of a Royal Cut uses the overhead sound. A miss still
makes a swing sound. The strike only plays on contact.

**Around the fight.**

- A boss bar shows his health. Health is 600, plus 35% for each player after the first, the
  [share every boss uses](progression-and-controls.md#boss-health-in-a-party).
- A Sentry Bloom seed leaves its owner's next hit available. Ordinary hits still
  use the per-attacker recovery window.
- In co-op he does not pick the same player twice running, and a flame marks his new target.
  A target he has chased for 6 s without starting a move loses its turn.
- With nobody eligible nearby for 10 s he resets: full health, phase one, back on his mark.
- He stays within 36 blocks of where he started.
- When he dies he burns away where he stands. He has no death clip and gives no reward.
- Ten seconds after he dies, the hall sends the party and visitors with a recorded entry
  point home. A party member who teleported directly into the hall returns to world spawn.
  An observer who teleported in stays there.

## The intro

A 61-second cinematic opens his fight. The idea is the developer's (Nov 11): he sits slumped
on his throne like a statue, bound by a web of chains strung through the dark hall, with his
greatsword hanging point down on a chain high above and just in front of him. The chains
burn through, the sword falls and drives into the dais, his hand closes on the hilt, the
blade and then the hall take fire, and he rises. The developer asked for it to be long and
unhurried, with no time limit. Having seen the first pass, they liked it overall but found his
arms wacky (Nov 12), so his acting was reworked for natural weight and arm movement. They
liked that, but the pull to the centre that ended the scene was the fight's quick Haul
stretched to 26 blocks, and at that length he looked weightless. The scene now ends with its
own clip, `intro_haul`, which shows him take the chain before he pulls and gives him weight.
The developer approved the whole scene from the in-game video on Nov 12.

Players start it by crossing the fire at [the Burned Gate](#the-burned-gate). Operators can also start it with `/ew pyreking intro`.

| Seconds | Beat |
| --- | --- |
| 0–5 | Arrival: in through the south gate. The hall is dark; every fire is out. |
| 5–11 | The web: a drift along the chains between the pillars. |
| 11–18 | The king on his throne, then the sword hanging 34 blocks above the dais. |
| 18–22 | The shard in his chest pulses once. A link by the gate begins to glow. |
| 22–30.5 | The web burns from the gate to the throne. What binds him goes last, from his feet up. |
| 30.5–33.5 | The sword's chain parts; it falls for 1.4 s and drives into the dais. |
| 33.5–40 | His wrist stirs twice. He lifts his head and reaches forward, the chain dangling from his wrist. His eyes ignite as he takes the hilt (38.8 s). |
| 40–45.5 | Fire runs up the blade from his fist; the hall's fires catch in a wave from the throne. |
| 45.5–53.5 | He pushes up on his knee and the sword, tears it out of the dais and raises it in both hands. His name shows from 50 s. |
| 53.5–56.5 | A cut puts him 26 blocks up the hall, seen close from his sword side. He slings the sword down the hall (54.6 s); it drives in by his mark. He winds the chain round his forearm, takes it in both fists, sinks back against it and heaves (56.2 s). |
| 56.5–61 | From beside his mark, as the chain drags him off his feet: he lands 3 blocks short (57.3 s), ploughs to a stop on his heels and his left fist, stays down, wrenches the sword out (58.8 s) and rises. The line he flew burns. |

- **Three clips are his acting.** `throned` is the statue (a 10 s loop in which only the
  hanging sword turns) and `awaken` is everything from the fall to his guard (23.5 s). Both
  are played with him standing half a block in front of the seat. `intro_haul` (7 s) is the
  pull to his mark, played from 26 blocks up the hall. The sword is his own sword bone
  throughout.
- **`intro_haul` is made for exactly its distance.** Unlike the fight's Haul it is never
  aimed or stretched, so it has no entry in `PyreKingAim`. Its travel is keyed as speed, so
  he gathers way and loses it: nothing moves him for 2.75 s, he reaches 27 blocks a second
  in the air, and the last 3 blocks are a skid. `PyreKingIntro` moves him along that travel
  each tick, as the fight does for a Haul.
- **`art/pyre_king/intro/build_intro.py` owns the rest,** on the same clock: 17 camera
  shots with hard cuts, the 25 chains (each one's two ends, when heat starts along it, when
  it parts and when it is ash), every fire and light block in the hall with the tick it
  catches, and per tick how dark the hall is, how much of his own glow shows and how far
  the blade burns. It writes `cinematics/pyre_king_intro.json`, which the server and
  every client read (`PyreKingIntroTrack`). `--install` writes it; `--check` detects drift.
- **The server** (`PyreKingIntro`, ticked by him) runs the timeline. It holds every watcher
  where they stand, unhurt and unable to cast; puts out the hall's 293 fires and 92 light
  blocks and lights them again on their ticks; and plays `intro_haul`, moving him as the clip does and throwing up stone and sparks where
  he lands. When the scene ends he is on his mark and the fight starts.
- **Each client** (`PyreKingIntroClient`) flies its camera along the track, letterboxes the
  screen, dims the hall's ambient light, shows his name and plays the scene's sound. `BossIntroCamera` shares the
  camera, HUD and input hooks with the other bosses' scenes.
- **The chains are drawn, not built.** They are not blocks or entities: his effects layer
  draws them with him from the track, so nothing is left on the fight floor. While the scene
  plays he is drawn wherever the camera looks, since the web runs the length of the hall.
- **The statue is cold.** Until the track says otherwise his eyes, shard and hot blade do
  not glow, he is tinted grey, the blade has no fire, and the chain from his wrist to his
  sword is not drawn.
- **Sound follows the camera.** Each client plays the score from `PyreKingIntroSounds`
  at the listener. The [recording mix](sound.md#cinematic-sound) in
  `tools/sound/hearth.py` uses a measured church echo. The gong in the dark hall
  returns under the title. The wrist chain shifts as it lifts off the armrest.
  The coals crackle in the grip cue at the moment the eyes light, 25 ticks before
  the larger blade ignition. The sword's chain parting, fall and landing share
  one file. Keep the haul clear of smaller chain, grip and armor sounds so the
  throw, catch, landing and final pull stand out. Moving a beat means checking
  the sound against the picture again.
- **Skipping.** Held Sneak skips it for that player and fades its sound. It ends early only once every watcher
  has skipped; then the hall is lit at once and he is stood on his mark.
- **If it is cut short** (an operator command, his removal, the server stopping) the hall
  is lit again and everyone is let go. A world saved in mid-scene loads with him wherever
  the scene had him, passive; `/ew pyreking intro` or `/ew hall summon` puts that right.

## What a rehearsed clip does not do

`/ew pyreking <clip>` plays the clip as authored. Nothing is aimed, nothing hits, and Zip,
Lunge and the Turning Cut leave him back where he stood when the clip ends.

## Ownership

| Concern | Owner |
| --- | --- |
| Model, texture, glow mask, clips, effect numbers, weapon tracks | `art/pyre_king/build_art.py` (`--install` writes the game's copies; `--check` verifies them) |
| Moves, chooser, tuning | `entity/pyreking/PyreKingRules` |
| The fight loop, hits, fire, warnings | `entity/pyreking/PyreKingCombat` |
| State, synced clip, damage rules | `entity/pyreking/PyreKingEntity` |
| Weapon tracks and thrown-sword aim | `entity/pyreking/PyreKingTracks`, `PyreKingAim` |
| Clip table | `entity/pyreking/PyreKingClips` (generated) |
| Command | `command/PyreKingCommands` |
| The pace of each clip | `PyreKingRules.tempo` |
| His fire on the floor (the block) | `block/PyreKingFireBlock`, `registry/ModSpellBlocks.PYRE_KING_FIRE` |
| The intro's script (camera, chains, fires, light) | `art/pyre_king/intro/build_intro.py` |
| The intro: track, server scene, client camera | `entity/pyreking/PyreKingIntroTrack`, `PyreKingIntro`, `client/PyreKingIntroClient` |
| The Burned Gate: its look and template | `art/pyre_gate/build_layout.py` |
| The Burned Gate, its portal and its parties | `hall/PyreGate`, `hall/PyreSealBlock`, `hall/PyreGateVeilBlock` |
| The Burned Gate: where it generates | `world/PyreGateStructure`, `worldgen/structure/pyre_gate.json` and its set, pool and tag |
| Model and renderer | `client/model/PyreKingModel`, `client/renderer/PyreKingRenderer`, `PyreKingRenderState` |
| Eye embers, blade fire and chains | `client/renderer/PyreKingEffectsLayer` |

The [body and greatsword](../../art/pyre_king/README.md#the-design) share the 53-bone
rig in `art/pyre_king/geometry.py`. Coals sit low inside the black sockets, behind the
gold rim. `PyreKingEffectsLayer` draws narrow flames that rise from the coals and
curl forward, cooling through the shared block-fire colors as they fade over the brow.
The sloped shoulder plates and short ash beard frame the breastplate and Fire shard. The greatsword's
crown-shaped guard surrounds a matching shard. Its blade tapers in steps, and the same
dimensions place the flames along it. The pommel and tip remain 4.5 blocks apart.

The intro uses this same model for `throned`, `awaken` and `intro_haul`. While he sleeps,
the wrist chain drapes over the armrest. Its five links hang straight down as he lifts
his hand, then swing to the pommel. The sockets stay black through the chest shard's
first pulse. The coals light on the `grasp` beat, 8.8 seconds into `awaken`, and fresh
embers start rising from them. The blade catches fire later.
To update the installed files, `PyreKingClips.java` and
`pyre_king_tracks.json`, change the art sources and run
`py -3 art/pyre_king/build_art.py --install`.

**How clients follow his clip.** The server names the clip in synced data
(`PyreKingEntity.play`), and every client starts it when that arrives.

- A clip may start with a blend of a few ticks; the clip's first frame then plays after the
  blend, and the server counts from there.
- Once a one-shot clip is running, its time is set from the tick the server said its first
  frame plays on. A client that was looking away, or has only just come near, joins the
  clip where the server is.
- A finished clip holds its last frame, his guard, until the next is named.
- Some clips end a whole turn round, three end with him moved or turned, and two end with a
  hand on the far spelling of its angles. Before a blend, `PyreKingEntity.rebase` takes
  that out of the pose being blended from. Without it the blend would unwind the turn,
  slide him back, or spin the hand.
- A clip that carries him, cut off before its travel or turn was made real, starts the next
  with no blend.

## Blade fire and chains

`PyreKingEffectsLayer` is the game's copy of the workshop's `effects.js`, which the
developer approved in the workshop. It draws four things in the world each frame, from
his posed bones:

- **Blade fire.** Upright flames along the blade. They lie back along the path the blade
  just swung and leave a fading wake behind a fast blow.
- **The sword's chain,** from his wrist shackle to the pommel while the sword is out of
  his hand. It bows while the sword is swung on it.
- **Unbound's six chains,** from his chest to each marker bone the clip has moved. They
  burn, every third link glows, each ends in a barbed hook, and they bow with their swing.
- **The Pyre Brand's blade,** only while its clip plays. As he drives the sword into the
  floor its fire drains down the blade and is gone; as he tears it free the fire runs back
  up from the point. The developer has not seen it. The fire on the floor is not drawn by
  this layer: it is the server's blocks of fire.

Both copies read the same numbers. The workshop reads them from the candidate's
`manifest.json`; the game reads `pyre_king_effects.json`, which the installer writes from
that manifest. **A change to how the effects are built must be made in both
`effects.js` and `PyreKingEffectsLayer`.**

The two differ in two ways. The workshop re-poses the clip to learn where the blade was a
moment ago. The game remembers where it really was, for up to 1.15 seconds per king. So in
the game the fire also leans when he is moved or turned, and it starts from rest when he
first comes into view.

The moments the Pyre Brand's blade drains and catches are in the same file under `brand`,
with the two between which the floor burns. `PyreKingRules` names those two again for the
server, and `checkPyreKing` fails if they differ.

The layer poses the model itself before reading any bone, because GeckoLib 5 poses the
mesh later, in a deferred callback.

## Verification

- `py -3 art/pyre_king/build_art.py --check` verifies the candidate, the workshop and the
  installed files, including `PyreKingClips.java` and `pyre_king_tracks.json`.
- `./gradlew build` runs `checkPyreKing` (`PyreKingContractTest`): every move fits its clip
  and warns before it lands, the openings are tight, the thrown sword's aim, the chooser's
  reads, the sweep's geometry, and the Pyre Brand: the shape of its fan, that the clip
  puts the sword in the floor when the rules say, that the fan can be left in time from
  its worst spot, what it costs in armor, and that the renderer's moments match.
- `pyre_king_fight_smoke.init.gradle` runs a hidden, muted client against a Survival player.
  - Thirty cases check each move: its damage, its reach, a sidestep after the aim
    freezes, the jump, a raised shield, where a thrown sword lands, the drags, the Haul,
    Unbound, and a pillar in the way of a Cast, a Hook, the Pyre Brand and Unbound's chains.
  - Eight of them are the Pyre Brand's. Standing on its floor costs 24, and the same behind
    a raised shield, in mid-jump, and near its end 12 blocks out. A sprint out sideways a
    quarter of a second after the floor shows, a player at his feet, one 14 blocks out and
    one behind a pillar are not burned. The first also checks the floor itself: in the last
    run (Nov 24) 62 blocks burned, out to 12 blocks from him, none outside the fan, and
    none were left once he had torn the sword free.
  - Three of them are for hiding, behind a round pillar 7 across like the hall's.
    - A player standing behind it draws a flank within 3 s, is seen within 3 s more, and
      is struck. In the last run (Nov 24) he Hauled 22.8 blocks, then Snare, then Overhead.
    - A player who sprints round it for 30 s, acting on where he was a quarter of a second
      ago, and eats for the second half (which slows them to a crawl, as the game does),
      must be flanked four times and struck twice, and never go unseen for 6 s. In the
      last run: five flanks, struck nine times (eight of them while eating), not burned,
      154 raw in all.
    - A player who circles perfectly, with no reaction time, must be flanked three times
      in 15 s. In the last run: four Hauls and a Lunge, struck once and burned four times,
      36 raw in all.
    - The 30 s case can sit on its limit of four flanks. The four runs with the Pyre Brand
      on Nov 24 had seven, four, five and five.
  - Five cases compare the rendered sword with the server's positions at rest.
    `PyreKingFightSmoke` allows 0.35 blocks at the pommel and 0.5 at the tip.
    These checks do not measure a blow in mid-swing.
  - In Unbound the player behind a pillar receives six local ignitions and
    one central blast. At 22 blocks only the blast should reach them.
    The sound manager also checks the volume of the individual embers
    during the fight, including those under the Pyre Brand.
  - A free fight then runs through Unbound to his death. The player stands, backs away,
    circles and jumps, runs far off, eats, climbs out of reach and gets behind him.
  - `-PpyreFightRecord` also saves a frame of the free fight every other tick, and
    `-PpyreFightRecordCase=<name>[,<name>]` a frame of those cases.
- `pyre_king_intro_smoke.init.gradle` runs a hidden, muted client. A Survival player enters
  the hall and `/ew pyreking intro` plays the whole scene through its own camera. It checks
  that the braziers are dark at the start and burning after, that he ends on his mark and
  fights, and that a second run, skipped, ends at once with the hall lit. It saves a still
  at each beat, and with `-PpyreIntroVideo` a frame every other tick (`-PpyreIntroEvery=1`
  saves every tick, for judging a fast move). Video runs also log the selected files,
  levels and ticks in `pyre-king-intro-cues.tsv` for the listening preview.
- `pyre_king_client_smoke.init.gradle` runs a hidden, muted client. It checks that he uses
  his GeckoLib renderer and that every clip in `PyreKingClips` is in the baked animation
  file. It captures 20 ticks of the mask up close to show the rising embers and
  53 views of the guard and rehearsed clips in `build/pyre-king-client-smoke/screenshots/`.
- The screenshots show how he draws in the fixture; they are not a Lunar look.

## The Burned Gate

From a Nether lava shore, a Nether-brick bridge runs 32 blocks out to a round pier.
A broken blackstone arch stands at its end over the lake. The king's crest and
the remaining chain ends hang high above the opening. Two fire bowls mark the
shore end of the bridge.

- **Crossing the fire.** Walk into the animated fire from the bridge in Survival or
  Adventure. The gate reserves a hall for the player and nearby living Survival or
  Adventure players within 16 blocks of the threshold. The fire brightens and the
  party travels as soon as the hall is ready. Players who leave the surrounding
  24 blocks before departure stay behind.
- **Entry limits.** Peaceful, a full hall, an encounter already using that gate,
  and enrollment in another encounter prevent entry. A refused Survival or Adventure
  player lands back on dry footing on the bridge. If the pier has been destroyed
  and no safe landing remains there, the gate sends them to world spawn. Looking
  at the fire or its crest shows the boss and the gathering distance.
- **The fire.** One animated vortex fills the arch. Jagged flames reach in from the
  stone around a dark eye. Its dim embers brighten and turn twice as fast when a
  party crosses. Older gates move the low seal overhead and clear the crossing chains
  when their chunks load.

- **Falling in a gate fight.** Respawn while a teammate is still standing to watch from
  above the hall floor. You keep your inventory and XP, see the King's health bar, and can
  fly around your party's slot. Disconnecting also counts as falling. Rejoining during the
  fight lets you watch. Use `/ew hall leave` to return to the gate early.
- **Returning to the gate.** When the last fighter falls, the King vanishes, his fires go
  out and the gate releases the party. On victory, fighters and spectators return together
  after ten seconds, side by side before the gate (`party/PartyLine`, recorded when the
  portal is crossed). Each gets their original game mode back. Anyone still offline or on the
  death screen returns on login or respawn. The hall saves the gate and each player's game
  mode before departure so it can also bring them back after a server restart.
- The fire and crest stay bright until their party wins or wipes. The bottom-centre
  portal tile checks the reservation and resets the light after an interrupted fight.
- **Where it generates.** In every Nether biome, about as often as a bastion is tried for
  (a spot every 24 chunks; many have no fitting shore). `PyreGateStructure` looks round the
  spot for a shore beside open lava and turns the gate to fit:
  - the bridge's head must be solid ground at about one height, 3 to 13 blocks above the
    lava, with 14 blocks of open air over it;
  - everything under the bridge and the gate, and 14 blocks behind the gate, must be the
    open lava sea.
  - The template carries its own piers down into the lava and its own open air, so the land
    is not reshaped. It is placed in the last feature step, over whatever grew there.
- `/locate structure elementalwands:pyre_gate` finds one and its link stands the player on
  the gate's platform. `/place structure` works only where a shore fits.
- **Not protected:** the seal, the fire and nothing else is unbreakable. The gate's stone and
  the bridge can be mined like any other structure. Ghasts cannot break the blackstone.
- Chains rattle as the gate lights, and the veil crackles while it burns. Gate rewards remain planned.

`art/pyre_gate/build_layout.py` authors it: the template, the seal's and the fire's block
states, models and textures, and `hall/PyreGateLayout.java`. `--install` writes them and
`--check` detects drift. Its default run writes two rough pictures to
`.local-previews/pyre-gate/`.

## The Burned Throne Hall

His arena is its own dimension, `elementalwands:pyre_hall`: the throne hall he set alight,
on a crag in a lava sea. It is a first pass (November 10, 2026). The developer liked it from
screenshots and the preview, and approved it the same day once the braziers were in. Survival
players reach it by [the Burned Gate](#the-burned-gate); operators also by `/ew hall enter`.

**The hall.** Offsets are from the centre block; the fight floor is y=0.

- **Fight floor:** round, flat, 81 blocks across (every cell within 40.5 of the centre). It
  is patterned in blackstone and nether brick, charred at the centre where the pyre stood,
  with hardened runs of melted gold and long cold cracks. Nothing on the floor does damage:
  the developer ruled out magma (Nov 10), and the builder refuses any inside the wall.
- **Pillars:** six broken columns 20 blocks from the centre, at azimuths 0, 60, ... 300
  degrees (east, then clockwise through south), so none stands between the gate and the
  throne. They are about 7 across and 5, 8, 12, 17, 24 and 34 blocks tall. They are the
  only things on the floor.
- **Edge:** a one-block kerb carries an invisible barrier wall, with a barrier lid 33 up.
  Beyond it a raised gallery holds the rubble, fallen drums and fires.
- **Great braziers:** twelve torch-pillars stand on the gallery about 45.5 from the centre,
  roughly every 30 degrees, with a pair each side of the gate and of the throne. Each is a
  shaft 3 across under a bowl 7 across, its rim 15 above the floor, heaped with fire. Eleven
  burn; the one beside the east breach is snapped and cold. Block light only reaches 15
  blocks, so each lit brazier also has seven invisible `light` blocks outside the fight
  volume that carry its glow to the floor's rim (level 10 at most there, none by 30 from
  the centre).
- **Wall:** a round drum about 30 high with sixteen bays, pointed windows and three siege
  breaches. The roof is gone; its ribs still arc toward a broken ring 62 up, hung with
  chains and lanterns.
- **Gate and throne:** players arrive at (0, 1, 33), just inside the south gate, facing
  north; a party arrives side by side there (`party/PartyLine`). The king stands at the centre facing them. Behind him, in an apse in the north
  wall, a gold-edged throne stands on a dais under a broken round window. Its seat is one
  block high, three wide and two deep between arms one block higher, so that he can sit in
  it for his intro (resized Nov 11; it was five wide and two high). Two braziers and
  two hanging lanterns flank it, and fifteen invisible `light` blocks just in front of its
  back light it from top to bottom. The builder refuses a light block inside the fight
  volume.
- **Outside:** a causeway runs south from the gate over the lava; two more leave the crag
  lower down. Basalt spires stand in the sea. The dimension's flat generator supplies the
  lava; the layout has none.

The dimension borrows the Nether's thick fog and has no sky. `NaveFogMixin` ends the haze
170 blocks out (sooner with a short render distance). Ambient light is 0.4, raised from
0.25 with the braziers so the middle of the floor, which no block light reaches, stays
readable. The fog is a dark red, and ash drifts.

Minecraft's fog is linear and stops abruptly at its end, which showed as a hard line where
the bright sea met the sky. `client/PyreSeaHaze` hides it: each frame it draws a ring of
fog-coloured haze just above the lava around the camera, clear out to 30% of the fog's end
and opaque from 90%. Spires and the crag rise through it. It uses the frame's own fog
colour (`PyreSeaFogColorMixin`) and the render distance the server allows, so it also
covers the sea where far chunks are missing.

**Commands.**

| Command | Who | Effect |
| --- | --- | --- |
| `/ew hall enter [slot]` | Operators | Lays the slot out if needed, records where the player stood, and puts them at the arrival |
| `/ew hall summon` | Operators | Replaces any Pyre King in the slot with a new one at the centre. He fights Survival and Adventure players |
| `/ew hall reset` | Operators | Clears the slot's entities and lays it out again |
| `/ew hall status` | Operators | Layout generation, built slots, return points held |
| `/ew hall leave` | Anyone in the hall | Returns them to where they entered |

**Rules in the hall.** They reuse the other realms' hooks.

- Survival players can't break or place blocks; mining one never even starts. Explosions and
  Hollow Purple destroy nothing and start no fires.
- A restart during the ten-second victory wait returns party members on login. Other
  visitors can use `/ew hall leave`.
- Starting the King with `/ew hall summon` or `/ew pyreking intro` takes the Survival
  and Adventure players already in that hall as the party. Fallen members spectate just
  as they do in a gate fight. Late arrivals can watch from the hall. The King targets
  the standing party members. An operator in a command-started
  party can switch to Creative to step out and inspect the hall. A slot reserved by an
  arriving gate party or still releasing its victors refuses either start command.
- A Survival player who leaves the walled floor is set back at the arrival. Teleports can't
  cross into or out of the hall, and must land on the floor.
- The pillars are scenery (the developer's choice, Nov 11). A Survival player who lands on
  one slides off it, away from its middle, and the drop does not hurt. Updraft and
  Springbloom would otherwise put a player on the shorter ones with one cast.
- Nothing drops on death; inventory and experience carry over to the respawn.
- The nave's per-block protection (spell blocks can't open the floor) is not applied yet.

**Slots and storage.** There are eight slots, 1024 blocks apart. A slot is laid out one
48x48 tile per server tick the first time it is used, then reused. When the installed
tiles change, every slot moves to untouched ground. `elementalwands/pyre-hall.json` holds
the generation, the built slots and each player's return point, saved before anyone moves.
Owners are `hall/PyreHall` (constants and geometry), `hall/PyreHallManager` and
`command/HallCommands`.

**Authoring.** `art/pyre_hall/build_layout.py` authors the hall from one seed.

- The default run writes the browser preview to `.local-previews/pyre-hall/`; `--serve`
  serves it on port 8420. The preview draws the king in his guard for scale, takes
  `?view=`, `&look=` and `&bare=1`, and is laid out for a phone.
- `--install` writes 22 structure tiles to `structure/pyre_hall/`; `--check` detects drift.
- The builder refuses a layout whose fight floor is not flat and empty apart from the
  pillars, or that contains lava, gravity blocks or anything outside the tile grid. It also
  requires twelve braziers with at least ten burning and the gate and throne pairs whole.
- The floor radius, ceiling, arrival, king's mark, lava height, tile grid and the pillars'
  ring (20 out, every 60 degrees) are duplicated in `PyreHall` and must stay in step.

**Verification.** `pyre_hall_client_smoke.init.gradle` runs a hidden, muted client. It
enters by command, checks the floor, the barrier, the lava's height and the summoned king,
counts the braziers' flames, checks there is no magma inside the wall, measures the light
on the floor, saves fifteen screenshots to `build/pyre-hall-client-smoke/screenshots/`, and
leaves. Four show the sea at render distances of 8, 12 and 16 chunks, and at 16 capped to 8
as a server would; each waits until the client has built its terrain. Nobody has walked the
hall in Lunar.

**Known weak spots.** Where the sea gives way to haze is now a soft ramp, but a sharp eye
can still find it, most easily from the low causeway. The throne's lanterns are small from
across the hall; the invisible lights do most of the work. The braziers' pools of light on
the floor's rim are faint: most of the hall's brightness is the ambient light.

## Not built yet

- **Tuning.** Damage is set for plain diamond to netherite armor. His health (600), his
  speeds and every timing are first guesses, untested against real players.
- **Art:** a death, a hit reaction, the mask cracking away, and the Double Cast as its own
  clip. Phase two's run plays the 4.5 blocks/s clip at 5.2.
- **From the plan in his [design notes](../design/pyre-king.md):** walking during the Cast's wait, a sword that sticks in a
  pillar (he does not throw at a target behind one), pull-backs that bow toward the dodge
  or run through a player, the memory of a reversal, a Cast answering a movement spell,
  and Stone Wall as cover.
- **Open to play:** the Pyre Brand. The fan's size, its 1.2 s of warning, its damage and
  its 1.8 s are first guesses. Between 11.5 and 14 blocks he now has only the Lunge and
  the Cast.
- **Open to play:** a player who stays in the air (a hover, a string of launches) draws
  only Drag Down. Nobody can stand on a pillar in the hall.
- **Open to play:** a player who only sprints round a pillar is now hooked off it on about
  every second Haul, but in the fixture they run clear of the Overhead that follows, so it
  costs them little health. Eating, hesitating or standing still costs far more. Nobody
  has tried this in the hall or against a person.
- **The Snare's turn and its recall are the game's, not the clips'.** He turns on his
  target up to 36° a tick while the clip plays straight ahead, and a throw that catches
  nobody is blended back to his guard in a quarter of a second.
- The hall still needs a reward and per-block floor protection.
