# Hollow Necromancer combat

The Hollow Necromancer is a second cooperative boss in progress, fought in the Hollow
Crypt realm after walking into the veil of the overworld graveyard's mausoleum (see
[Church and arena](church-and-arena.md#hollow-crypt-realm)). Operators also test it with
`/summon` or `/ew crypt`.
Java owners are under `src/main/java/com/anton/elementalwands/entity/necromancer/`.

## Intro cinematic

A crypt fight opens with a 18.9-second scene (`NecromancerIntro`, 378 ticks) that replaces the old
pop-in rise. The Necromancer is already standing in the circle but stays out of frame until the
reveal, and his skeleton never shows, so the transformation stays a surprise:

| Ticks | Shot |
| --- | --- |
| 0–64 | Low in front of a zombie shuffling between the graves west of the circle; the circle is behind the camera |
| 64–108 | The zombie is lifted and arched back as its soul is torn out toward the lens; the body crumbles to bone dust |
| 108–150 | The camera pans after the soul and follows it in, revealing him hauling it into his raised staff |
| 150–220 | Low hero angle: the staff flares, his eyes light, he lowers the staff |
| 220–378 | From the players’ side, drawing back as the ring spreads: he turns on the players, levels the staff and slams it; a dense crest of soul fire, trailing souls and pale sparks lights the rim braziers; the title slides up on a padded black card, then the camera returns to the player |

The server runs the timeline (`NecromancerIntro`, ticked by the boss). It turns him to face the
zombie while he hauls and to the players over ticks 205–235. During the scene, the renderer follows
the synchronized entity yaw directly so the stationary mob’s usual body-turn delay cannot leave
him facing away during the staff slam. The server holds every watcher in place: they
cannot move, cast or take damage (except `/kill` and the void), and the boss is passive and
untouchable. A watcher caught mid-jump builds no fall distance while held. A watcher who disconnects
is let go at once; one who dies or changes dimension is let go with its camera handed back and no
longer counts toward the skip. A boss that unloads, changes dimension or is removed mid-scene releases
everyone. Operator `fight`, `stop`, `intro` and the one-shot rehearsals (casts, `wave`, `rain`)
end a running scene on the spot: its watchers go free and it never starts the fight later. The
scene itself never saves: a boss saved mid-scene reloads fighting, as the scene would have
ended, rather than passive, frozen and stuck at its first gate. The zombie (`IntroZombieEntity`) and its soul (`IntroSoulEntity`, drawn with the Soul
Harvest model and its `dragged` loop) never save; the soul's path is a function of world time,
so it stays in step with the camera and lands in the raised staff's flame (`STAFF_RAISED`, from
the intro clip's pose). Each client (`NecromancerIntroClient` with the `Intro*Mixin` classes) flies
the camera through the shots on the server's clock. It plays the [score](sound.md#cinematic-sound)
on the same clock, with the brazier ignitions out in the arena. It letterboxes the view, hides the HUD, hand and
block outline, and narrows the lens. Holding Sneak skips: the camera hands back at once, and the
fight starts early only when every watcher has skipped (never before tick 20). A skip lands on
the finished scene with the braziers lit. The rim braziers are authored unlit, and in the crypt
the scene lights every soul campfire in its ring's reach, putting out any lit ones on its first
frame. Elsewhere it only borrows soul campfires that are burning and relights just those, and a
cancelled scene relights what it put out, so a replay outside the crypt leaves them as it found
them. The boss clip `animation.hollow_necromancer.intro`
shares the timeline. In the crypt cinematic, ambient fill falls from 0.2 to 0.025 and the fog
colour dims to 22% of normal while the soul effects and lantern pools remain visible. The slam’s
expanding fire front restores both to their normal level over ticks 274–294, as the braziers
ignite in larger bursts. This is a client cinematic effect: a skip, cancellation or dimension
change restores normal lighting, and other dimensions keep their existing lighting.
After the soul arrives at tick 148, his staff lowering and turn take 50% longer than the
original clip. He holds the levelled staff from ticks 242–262 before hoisting and slamming it
at tick 274. The name card is visible from ticks 278–354 (3.8 seconds, with half-second entrance
and exit fades), and the camera returns over ticks 354–378. The fire front keeps its one-second
expansion, so the blast remains forceful even with the caster’s slower movements.
`/ew necromancer intro` replays it for players within 64 blocks.

## Encounter intent

Skulls, soul bursts, swipes, grave dives, grasping hands and fire rain can
destroy [player summons](spells.md#boss-attacks-and-summons) in their path.
The extra homing skull still singles out only a visible Astral Double.

A tall, lean, hooded caster that is hard to pin down. The robed fight alternates
**duels**, where it fights alone, with **sieges**, where it retreats out of reach and
raises escalating waves of Hollow undead. `NecromancerCombat` owns one committed cast at
a time, who it turns on, movement and the siege; no vanilla goals compete with it.
Creative/Spectator players are excluded and Peaceful stops the fight. Rules and tuning
live in `NecromancerRules`, which the contract checks exercise without a world. Why it is
built this way is in the [design notes](../design/necromancer.md).

```
ROBED     Duel A (100→75%) → Siege 1 (waves 1–2) → crash, exposed → Duel B (75→50%)
          → Siege 2 (waves 3–4) → crash → transformation
COLOSSUS  swipe / grab / rush / grave dive / soul harvest and its larger spells; no army
          → at 25% it howls into a frenzy: faster, shorter rests, no more feeding
```

Health is 800 alone and each extra participant adds 35% of that, the
[share every boss uses](progression-and-controls.md#boss-health-in-a-party): 1,640 for
four. It grows when players join and never shrinks mid-fight. Each duel holds at its gate (75%, then half health), so burst damage
cannot skip a siege or the second phase; reaching the gate interrupts the current cast
and starts the siege. The stage (`NecromancerRules.Stage`) and the encounter's home
save with the boss; a siege saved mid-way restarts from its first wave.
If the robed fight resets while a transformation is pending, the next challenger
starts at Duel A with both sieges ahead.

### How it chooses

Like the Pyre King and the Guardian it is a hand-written rule system. Where a player
stands decides which casts it weighs, what that player is doing tilts the weights, and
chance picks among them (`robedWeights` and `colossusWeights` in `NecromancerRules`). The
tables under [duels](#duels) and [the colossus](#phase-two-the-colossus) list what each
form reads. Two answers are memories, not rolls, so a player can learn them: the robed
caster's blink or burst, and the colossus's hand after a jumped swipe.

- **Who it turns on.** Whoever it has left alone longest, nearest first. A player eating,
  drinking or standing still moves up the order. Once it has not attacked a player for
  ten seconds, the one it has left longest has the next cast it can reach them with,
  ahead of everyone else and of every answer below (a long cast already under way still
  runs its length first). Otherwise the cast after a blink or a shift goes to the player
  he moved for. Bolts, the drain, the grab and the rush need sight; hands, the ambush and
  the dive do not.
- **Strings.** A string is casts with no rest between them. In the first duel a cast goes
  straight into another a quarter of the time (two casts at most); in the second duel a
  little over half the time (three at most); the colossus 30% (two), and in its frenzy 75%
  (three). In a party a string turns on someone other than the player it just attacked.
- **Rests.** 0.9 seconds between strings solo, a little less in the second duel and about
  half in the frenzy. Eating or drinking cuts a rest short.
- **A party is pressed harder.** Each player beyond the first adds 15% to the chance of
  a string and shortens the rest (to three quarters with two players, half with four).
- **Openings.** The ambush, the burst, the drain, the dive and the harvest never go
  straight into another cast: those are the players' turn.
- **Never the same cast three times running** while it has another to use, and seldom twice.

### Duels

Every attack has its own tell, then commits; heavy hits are sized to hurt through iron
armor. The caster keeps 6–15 blocks from the nearest player while walking (within 16
of home). Inside that band he does not stand still: he circles the nearest player at a
slow walk, turning back where the way is blocked or would cost him his sight of them.
His blinks, shifts and ambushes reach 30 blocks from home.

| The player | He answers with |
| --- | --- |
| Comes within 4.5 blocks | A blink away. If he blinked or burst at that player in the last ten seconds, the Soul Burst instead, once they are inside its 3.5-block ring; while they hang just outside it he neither flees again nor slams, and fights them as he would anyone at that range. Each falls back on the other while it cools down. This comes before anyone's turn except a player left alone for ten seconds and the cast that follows a blink or a shift |
| Stands still, or eats, 6 or more blocks away | The ambush, most often |
| Is out of his sight | Hands or the ambush. After 1.5 seconds hidden, also a shift to where he can see them |
| Stands within 6 blocks of another player | Hands, most often |
| Hangs more than 3 blocks above the floor for a second | Bolts, and the drain if they are close: nothing from the ground reaches them |
| Is within 10 blocks while he is wounded | The drain, most often. Wounded means he has lost 8% of his health since he last drained; otherwise the drain is rare |
| Is anywhere else | Bolts most often at range; hands, the ambush, and up close the drain |

| Spell | Behavior |
| --- | --- |
| Soul bolt | Three slow homing skulls, 0.4 seconds apart, with glowing eyes and chomping jaws. They turn a little each tick, so cover and a late sidestep both beat them. Every skull that bites deals its 5 damage: the damage type bypasses hit immunity. When a player's Astral Double is at least eight seconds old and currently visible within bolt range, the volley ends with one more skull that homes on the nearest such double while the double hums; one bite destroys it. |
| Grasping hands | About twelve articulated skeletal claws rise around a 4-block ring for each of up to three players. Under a player standing still the ring is centred on them. For a moving player it rises where they are heading, a second ahead and at most 5 blocks, so a player walking or sprinting starts just outside it: turning away is safe, and running on carries them in before it closes. A player moving slower than a walk starts inside it and has to leave it. It closes after 1.6 seconds for 10 damage and a 2-second root. A caught player is followed at once by an ambush behind them, whatever its cooldown. Overlapping rings punish players who stand together. |
| Life drain | Only starts on a player within 10 blocks. The hand rises, a heartbeat sounds and motes gather at the focus for 1.5 seconds before the first pulse, and it stands still while it channels, so walking out to 14 blocks (or behind cover) breaks it. Otherwise two braided soul strands flow from the target into a focus above the mage’s animated hand (the colossus uses its jaw focus): six pulses of 2 damage, half a second apart, healing it by twice the damage up to 3% of its maximum health per channel. The drained player sees smooth mist and curling wisps in first person. |
| Blink | It teleports 8–14 blocks away from a player who got within 4.5 blocks and leaves a Slowness/Wither curse patch. A soul-fire flare marks where it lands. It casts again at once from there. |
| Soul Burst | He stands his ground: the staff comes up, a soul ring reaching 3.5 blocks from him marks the floor, and 0.7 seconds later he slams it for 14 plus knockback. It is the ambush's slam without the vanishing, and tighter, so a player beside him can sprint out. He then stands still for a second. |
| Shift | A teleport with a reason: a player who has stayed hidden or is beyond 24 blocks, heavy fire (6% of his health within about three seconds), or, less often, four casts from one spot. It lands 10–20 blocks from the player it is for and at least 8 from everyone, at the spot furthest round their back among those with sight of them; if it finds no spot that can see them he does not shift. A flare and sound mark the spot 0.6 seconds early. It casts again at once from there and never shifts twice running; he blinks from there only if a player is already on top of him. It cannot repeat for ten seconds. |
| Ambush | A whisper and a flare follow the target’s back for 0.6 seconds, then it appears behind them. After a 0.7-second windup (a soul ring at its feet) a burst deals 14 plus knockback within 4.5 blocks. A player who keeps moving escapes; one standing still to cast is caught. It then stands still for a second. Teammate damage during the windup (the grab-escape amount) interrupts and staggers it. |

### Sieges

1. A flare marks its perch, then it blinks there, loses gravity and channels. In the
   crypt the perch is the free bough nearest the party (never the previous siege's):
   eight bough tops above the barrier lid, exported by the layout builder as
   `crypt/HollowCryptPerches`. Players see it but cannot reach it. Elsewhere it hovers
   ten blocks above home. A soul-fire ward and a column of soul fire down to the floor
   lead the eye to it through the fog. (A vanilla glowing outline does not render: the
   GeckoLib 5.3 alpha renderer has no outline support.) It is immune; hits flash the ward
   and a shield sound.
2. Waves claw out of the floor 8–32 blocks from home and at least 6 from every player,
   staggered over about two seconds (one every 3 ticks for a big horde), each with a soul
   stream from the staff. Waves are hordes and grow:

   | Wave | Two players | One player |
   | --- | --- | --- |
   | 1 | 14 crawlers | 10 crawlers |
   | 2 | 14 crawlers, 3 archers | 10 crawlers, 2 archers |
   | 3 | 15 crawlers, 3 archers, 2 brutes | 11 crawlers, 2 archers, 1 brute |
   | 4 | 17 crawlers, 4 archers, 3 brutes | 13 crawlers, 3 archers, 2 brutes |

   Each player beyond two adds 40% (at most 6 archers and 4 brutes), and no more than 32
   bodies stand at once. While a wave still stands, a reinforcement crawler claws out
   8–14 blocks from a random player every four seconds (four per wave solo, one more per
   extra player, at most eight). A cleared wave rests 1.5 seconds; a wave that survives
   30 seconds is joined by the next.
   Siege bodies are quickened by the caster's soul fire (a speed attribute bonus; mob
   speed grows with its square): crawlers +68%, about 4.4 blocks a second, so a walking
   player (4.3) cannot leave them behind but a sprint (5.6) can; brutes +15% (about 2.2)
   and archers +10% (about 2.3). They also hit harder (an attack-damage bonus): a
   crawler's claws 3 → 4.5, a brute's slam 10 → 12, and an archer's arrow about a third
   more. Wild night spawns keep their pace and their damage.
3. **Soul Fire Rain.** Three seconds after it perches, and then every four seconds (three
   in the second siege), it drives its staff down and lobs a volley of blue fireballs:
   one marker on every player plus one spare (two in the second siege) 3–6 blocks from a
   random player. Each marker is a soul-fire ring the size of the blast with an inner
   ring that fills it; the fireball leaves the staff with the marker and lands exactly as
   it fills, 1.5 seconds later, along a scripted lob that passes the crypt's lid and
   boughs. The blast deals 10 within 2.5 blocks with knockback and leaves a patch of
   soul fire for two seconds that sets anyone inside alight. It hits the caster's own
   army too, so crawlers can be led under a marker.
4. Crawlers and brutes cannot reach a hovering player, so archers prefer anyone more
   than four blocks above the floor, and after three seconds of hovering the perch
   fires a soul bolt (formed just below the crypt's lid).
5. When the last wave dies a flare marks the landing near home and it drops from the
   perch. After the first siege it lies **exposed** for six seconds: no casting and
   ×1.5 damage taken. After the second, the crash leads straight into the
   transformation; the landing is chosen with room for the colossus.

While a siege runs, the encounter and the army's leash are measured from home, not
from the perched caster.

Raised bodies are the same Hollow Crawler, Risen Archer and Hunched Brute that spawn
at night (see [Hollow undead](hollow-undead.md)). Once bound by `NecromancerMinion`
they do not burn, drop loot or experience, or save, are on the caster's side for
targeting and spell protection, cannot damage it, and dissolve when it stops or is
gone. Each plays its own rise clip standing on the floor and cannot act until it ends.

Player spells treat the boss as a `WandBoss`, the shared interface that also
covers the Guardian: no roots, knockback, stagger or interrupts from wand spells.

## Phase two: the colossus

The second siege's crash starts the transformation once the boss stands on ground
with headroom for the colossus. Under a low ceiling it blinks to open ground first,
and after ten seconds it transforms in place regardless. The operator `transform`
command skips any remaining siege.

The transformation is a 34.6-second cinematic (`NecromancerTransformScene`, 692 ticks) in
which he grows into the colossus. Everyone within the encounter range watches it; it plays
around his landing spot, turned to face the party:

| Ticks | Shot |
| --- | --- |
| 0–40 | Low on the floor as he drops out of the dark onto one knee; the staff he lands on snaps and the braziers gutter out |
| 40–148 | His point of view (his hood hidden): the broken halves rattle, souls seep out of the cracks and shriek free into a storm |
| 148–208 | Overhead: two ghosts lunge into his mask and floor him |
| 208–280 | At floor level from the side as the storm pours into his face |
| 280–322 | Overhead: he convulses, smoke rising from his face |
| 322–370 | Close to his face as his hand jerks up and three jolts stretch his fingers into claws, then a hold on them |
| 370–452 | Overhead: four growth spurts (to 2.1 times his height), each ripping the robe further |
| 452–512 | Low at its side: inside a burst of smoke and a flash he is the giant, arched on its back in the rags |
| 512–560 | Low before its feet: it sits bolt upright, its skull snaps round to the party and its eyes ignite |
| 560–692 | Low before it: it lunges into a spider crouch and crawls at the party, then sits back on its haunches and howls as the camera swings to a three-quarter view; the braziers flare back, and the camera returns over the last second |

The server holds every watcher in place, unhurt and unable to cast; the boss is
invulnerable, and any bodies still standing freeze. From the swap at tick 452 it is the
colossus (hitbox and speed). The storm puts out every lit soul campfire within 44 blocks
at tick 29, and the howl relights them at tick 638; in the crypt the client dims the
ambient fill and fog while they are out. Each of the 40 ghosts is a non-saving
`TransformSoulEntity` drawn with the Soul Harvest model; its flight is baked into the
scene's track, so it stays in step with the camera. Holding Sneak skips: the camera hands
back at once, and the scene ends early only when every watcher has skipped (never before
tick 20), on the finished colossus with the braziers lit. A watcher who disconnects is let
go at once; an operator stop or an unloading boss releases everyone, and the transformation
then finishes without its camera. When it ends, players standing in the colossus are
pushed clear. A save during the transformation reloads as the finished colossus. The
colossus keeps its phase if everyone leaves.

The colossus moves on all fours in a low diagonal crawl (steering, not pathfinding) at
about 4.4 blocks a second, just faster than a walking player, never blinks and raises
no army. Between attacks it crawls at where the nearest player is heading, half a second
on, not at where they stand. Its separate knuckles and three-part fingers form spread,
curled claws. One hand plants while the other reaches ahead and the opposite hind
leg pushes; even at rest the hands bear weight. It rears for its spells, the rush windup or a grab, then
returns to the crawl. Its rush accelerates that four-limbed gait, then a contact
grab pulls the victim to its jaws for a bite and forward throw.

| The player | It answers with |
| --- | --- |
| Is within its arms (6.5 blocks) | The swipe most often, the grab, sometimes hands |
| Jumped its last swipe, within ten seconds | The grab, when the hand is ready and has not held them in the last 15 seconds |
| Is 6.5–14 blocks away | The rush most often; hands, bolts, the drain, and sometimes the dive |
| Is beyond 14 blocks | The dive most often, when nobody stands within its arms; the rush, bolts, hands |
| Is backing straight away from it | The rush, more surely |
| Stands still, eats or is out of its sight, with nobody within its arms | The dive, more surely |
| Hangs more than 3 blocks above the floor for a second | Bolts, or the grab where it reaches. It never swings at the air |

It feeds when it is wounded, not on a clock: the Soul Harvest joins these once it has
lost a tenth of its health since it last fed, and the drain is rare until then.

| Attack | Behavior |
| --- | --- |
| Swipe | A marked frontal arc for 13 damage; stepping out or jumping clears it. |
| Grab | An articulated hand lifts one player, then slams them for 45% of their health (at most 14). The server follows a wrist socket sampled from the animation and holds the player without mounting, so the camera stays free. Team damage breaks the grip and staggers it. The same player is not grabbed again for 15 seconds. |
| Rush | Only its body tells the charge: no lane and no roar until it goes. It sinks its chest and coils its hind legs, then rocks its weight from side to side while each forefoot digs into the dirt and its skull stays fixed on the target. The rocking lasts a random 1.2–2 seconds in total, so it cannot be counted. For the last 0.3 seconds it goes still with its jaws clamped as the aim locks, then roars and runs, steering 1.2° a tick. Contact grabs one player, bites once for 14 damage after 0.9 seconds, throws them forward at 1.4 seconds, and recovers by 2.2 seconds. Walls stop the run; sidestepping after the lock makes it miss. Teammate damage does not interrupt this sequence. |
| Grave Dive | Used when nobody stands within its arms (6.5 blocks) and its target is at least 9 blocks off; it needs no sight. It rears and plunges head first into the ground (shielded from 0.8 seconds, gone by 1.2), then tunnels toward its target at 7.2 blocks a second, faster than a sprint, leaving cracked earth and soul fire along the surface. Beneath the target, or after four seconds, it stops: the ground cracks in a 3.5-block ring for one second, then it bursts out jaws first for 16 damage and throws everyone in the ring into the air. A player who keeps moving through the warning leaves the ring. If nobody is caught it is stuck half out of the ground for 3.5 seconds, taking ×1.5 damage, before it hauls itself free. While underground it cannot be hit or targeted. |
| Soul Harvest | Once it has lost a tenth of its health since it last fed, at most every 20 seconds or so and never in its frenzy, it kneels up, draws a breath and at 0.8 seconds screams at the sky, arms swept behind its back (a sculk shriek, a ghast scream and a warden roar; a sonic boom above its skull and a ring of souls rolling out over the ground). The spots it calls, 16–28 blocks away and at least 6 from every player (three souls solo, one more per extra player, at most six), glow with a ring and a low column of soul fire for one second and crack; then the souls claw out of them and drift toward its ribcage at 1.8 blocks a second. Each one that arrives heals 3% of its maximum health. Any hit destroys a soul; interrupting the call raises none. |
| Spells | Four-skull bolt volleys (it rears onto its haunches, jaws kindling first, plus the extra skull for a noticed Astral Double), 5-block hands (both claws strike the floor; led 1.25 seconds ahead of a moving player, at most 6 blocks) and the drain (it rears with a sniff and a heartbeat and reaches a claw at its victim; the same 10-block range and 1.5-second windup). When Hands catches a player, the skeleton rushes the nearest caught player after a 0.5-second windup, then uses the same bite and throw. Only one victim is pursued per cast. Escape the ring before it closes to avoid the combo. |

In full iron armor (15 points) the Hands + bite combo costs about 15.5 of 20 health.

### The frenzy

Once, when the colossus is first at or below a quarter of its health, it finishes what it
is doing, rears upright with its arms wide and howls for two seconds (the `colossus_roar`
clip). The howl throws back anyone within 7 blocks and does no damage, and it can be hit
throughout. From then on it is frenzied, and soul fire pours off its ribcage so the
frenzy is always in sight:

- it crawls at about 5.0 blocks a second, still short of a sprint;
- it rests about half as long and strings up to three attacks, three times in four;
- each attack's cooldown is cut to 70%, so it still has something to string at arm's
  length, where it has only the swipe, the grab and the hands;
- it no longer feeds: no drain and no Soul Harvest, and harvested souls still drifting
  toward it go out as the howl starts.

Nothing holds its health at the quarter. Burst damage can carry it straight through, and
the frenzy starts from wherever its health then is. It lasts until the colossus dies. The
frenzy is not saved: a colossus reloaded, or fought again after a wipe, below a quarter
howls again.

It replaced the soul split, in which the Necromancer's soul flew out of the ribcage and
had to be shot down while the body swung blindly. The developer cut that on November 16;
see the [design notes](../design/necromancer.md).

One entity and one combined model carry both forms, so health, the boss bar and saving
stay continuous; the model hides whichever body is inactive. So the boss stays findable in the
dark crypt, both forms render with at least block light 9, and the glow mask lights the hood
eyes, staff skull and soul vial, the rune hems around the whole robe, the colossus eye
sockets and broken soul seams along its four long limb bones. Vanilla's burning overlay is
sized to the hitbox and would hide the colossus, so that form skips it; while burning (it
still takes fire damage) it shows small flames and smoke along its frame instead.

The transformed colossus is the fight's only elite; the sieges use the ordinary
[Hollow undead](hollow-undead.md), where the Hunched Brute is the heavy.

Each tell has its own clip. Most clips were reworked in the October 2026 animation pass.
They are authored in `v2/robed.py` and `v2/colossus.py` with the tools in `v2/motion.py`:
shaped keys, spring follow-through for the robe, loop-safe drift, and contact solving that
keeps soles, the staff's butt and planted claws in place. Every reworked robed clip starts and
ends on the idle's first frame. Every colossus clip does the same on the crawl's rest pose
(the colossus idle's first frame). The controller's three-tick crossfades therefore land on
matching poses.

Robed clips:

- `idle`, `walk`.
- `cast_bolt`: a staff thrust for each skull at 0.6, 1.0 and 1.4 seconds.
- `cast_hands`: the fist is wrenched shut as the rings close at 1.6 seconds.
- `drain`: only the parts that hang off the raised arm are new. The drain socket fixes the
  arm.
- `blink`: he is drawn up into a thread of shadow for the 0.35-second teleport.
- `ambush_burst`: the staff is driven into the floor at the 0.7-second burst. The Soul
  Burst plays the same clip.
- `perch_channel` (looping) and `perch_cast`. The cast releases on its first frame and is
  chained back into the channel.
- `crash`: he stays down on one knee through the exposed window.

Colossus clips:

- `colossus_idle`.
- `colossus_swipe`: a held cock, then the blow crosses the front of the arc at 0.86–0.9
  seconds.
- `colossus_cast_bolt` and `colossus_cast_drain`: it rears onto its haunches. The drain claw
  clenches on the six pulses.
- `colossus_cast_hands`: the claws strike the floor at 0.25 seconds and are wrenched shut as
  the rings close.
- The charge: `colossus_rush_crouch`, the looping `colossus_rush_coil` (each claw rakes as its
  dirt flies) and the held `colossus_rush_set`.
- `colossus_dive` and `colossus_harvest`.

`colossus_grab`, `colossus_bite_throw`, `colossus_split` and `colossus_collapse` keep their
older bodies, but their hind feet are now planted; the grab and bite sockets are unchanged.

Still authored in `v2/animations.py`:

- `colossus_walk` and the `colossus_rush` run derived from it;
- `colossus_erupt`, the looping `colossus_stuck` and `colossus_haul`;
- the older bodies of the four clips above;
- `colossus_roar`, the frenzy's howl. It predates the animation pass: its hind feet are
  not solved to the floor;
- `raise` and `colossus_lunge`, which are not used in combat, and `colossus_split` and
  `colossus_collapse`, which belonged to the retired soul split and are not played.

`build_art.py` checks that no rotation key turns 100 degrees or more from its neighbour, which
would be an Euler flip. It also checks that the reworked clips meet their rest poses and
chained neighbours.

The Soul Fire Rain fireball and the harvested souls are GeckoLib models from
`art/hollow_necromancer/soul_fire/build_art.py`. The fireball is a white-hot core inside a
cloud of flickering flame blocks with tongues streaming behind; it flies nose first along its
arc, fully lit. The soul is a rounded, hollow-eyed head with side wisps and a waving tail; it
swells out of the ground (`rise`), then drifts (`drift`) slightly see-through toward the
ribcage. The script writes an orbitable review page served by the Soul Bolt server at
`/.local-previews/soul-fire/`; `--install` and `--check` as elsewhere.

### Soul light

The soul spells light the crypt around them in two layers, since Minecraft light has no
colour:

- **Real light (server).** `SoulGlow.light` places `elementalwands:soul_glow`, an invisible,
  replaceable, collisionless block with no item or drops, at the spell each tick: fireball 14,
  its rain marker 6 → 9 → 12 → 15 in four steps as the ball closes in, a 15 flash for eight
  ticks at impact, Soul Bolt skulls 11 and harvested souls 9
  (`NecromancerRules.GLOW_*`, `rainGlow`). It only takes `air` or `cave_air` (else the block
  above), never water or any other block, and does nothing in unloaded chunks. A refresh
  that changes nothing writes nothing; two spells on one block keep the brighter level. Each
  glow goes dark three ticks after its last refresh: placing one schedules a block tick that
  clears it unless an in-memory expiry says it is still wanted. Scheduled ticks save with the
  chunk and the expiry map starts empty, so a glow left by a crash, reload or `/setblock`
  clears on its first check; a random tick is the fallback.
- **Blue colour (client).** `SoulLightPool` draws a stepped soul-cyan pool on the block tops
  under each glowing spell (and under a fireball's marker, stepping with its light). Each
  patch sits 0.02 above its own surface, so it follows steps and graves; it is translucent,
  emissive and does not write depth, so walls hide it. It fades with height (none beyond
  seven blocks, none for a light buried in the ground) and is weaker in daylight.
  `tools/prepare_soul_light.py` writes its texture; `--check` verifies it.

Every light change makes clients rebuild nearby chunk sections. A fireball crosses about
one block every two ticks, so an eight-ball volley costs roughly ten light changes a tick
for a second and a half; keep new glowing spells to this pattern and modest counts.

## Art and verification

Both forms use the authored V2 model generated by
`art/hollow_necromancer/v2/build_art.py`. `geometry.py` owns the layered mage and
open skeletal anatomy; `animations.py` assembles the clips, the reworked ones from `robed.py`
and `colossus.py`. `rig.py` bakes hand contacts and the server grab socket from the same
transforms. The exporter requires Pillow and NumPy. Default invocation writes the workshop
candidate; `--install` writes mod resources and the Java grab and rush sockets; `--check`
compares all six runtime outputs. Neither option installs a JAR into Lunar. The workshop
(`art/hollow_necromancer/workshop/serve.py`, port 8350) previews the candidate. It flags the
clips of the latest rework pass from `workshop/rework.json`.

The transformation clip is authored in `v2/transform.py` (the fall through the
convulsions) and `v2/growth.py` (the growth, the giant and the howl), whose `BEATS` own the
timeline. `art/hollow_necromancer/transform/build_scene.py` samples that clip into the
cinematic's track: per tick the camera, flashes, fade, crypt light, braziers, his point
of view and the souls' glow, plus the sound cues, smoke, stone chips, embers and every
ghost's flight. It also builds the browser animatic (launch entry
`necromancer-transform-preview`). `--install` writes
`cinematics/necromancer_transform.json`; `--check` compares it. The cinematic's parts
(snapped staff, claws, rags, chest panels, smoke) are hidden in every other clip, using the
list in the track. `NecromancerRules`' transformation clock must match the track's beats;
`checkNecromancer` verifies it.

The earlier V0/V1 generators are historical sources and must not overwrite V2
runtime assets. Minion art is owned by the Hollow undead exporter.

Soul bolts use the authored skull from `art/hollow_necromancer/soul_bolt/build_preview.py`.
Its default invocation builds the local review page; `--install` exports the model,
texture, glow mask, animations and prepared wisp/shard particles into mod resources;
`--check` verifies their agreement with the source assets. `SoulBoltRenderer` faces the skull along its flight, including vertical aim.
The jaw chomps every 0.8 seconds while flying. Contact deals damage once, stops the
projectile and synchronizes a final bite; the harmless skull disappears within
eight ticks. Cover, homing, damage and volley sizes retain their existing rules.

Life Drain rendering is owned by `NecromancerDrainEffects` and
`NecromancerDrainOverlay`. The server tracks the victim and cast start tick; the
client follows the 1.5-second windup (`Action.DRAIN.impact`) and 0.5-second pulse spacing.
The robed drain's raised arm was authored for the earlier 0.7-second windup, so the hand holds
for a moment before the first pulse; its fingers clench on each pulse, as the colossus's
reaching claw does. The braid is
full-bright soul cyan with a soft additive halo, so it reads in the dark crypt; a
bright bead travels victim → focus each pulse and both ends flare as it lands.
Full-bright soul wisps gather at the focus during the windup, then flow along the
braid, burst from the victim on each pulse and rise from the focus as the pulse
lands. In first person, stream fragments fade only by distance from the camera
(`SpellViewClearance`), while observers see the full braid. Cover, range failure
or normal completion starts a 0.75-second visual fade; removal, death and world
changes clear the effect. The victim's HUD mist tints the screen edges soul cyan
and brightens on each pulse without darkening the view; it is restricted to the
living local victim in first person, including when several bosses cast.
`art/hollow_necromancer/life_drain/build_runtime.py` exports the smooth HUD
textures (edge glow, fog, wisp) and sampled mage hand socket; `--check` verifies
them. The browser preview remains an approximate art reference with the older
darker palette, not native gameplay evidence.

Operator commands: `/summon elementalwands:hollow_necromancer`, then
`/ew necromancer fight|intro|stop|status|transform|siege`, one-shot robed
`bolt|hands|drain|blink|shift|ambush|burst`, `wave <1-4>`, `rain` (one Soul Fire Rain volley at
the nearby party) and, after transforming, colossus `swipe|grab|rush|dive|harvest` (spells
also work) and `frenzy`. One-shot casts, volleys and waves leave the boss passive; `siege`
and `frenzy` start the fight and then the current duel's siege, or the howl once its current
action ends, whatever its health. Each of these commands, `fight` and `stop` ends a running
intro first; `stop` stays passive after a reload. A one-shot cast is aimed at where the
player stands: the hands' lead needs a running fight.

`/ew necromancer log on|off` is a tuning aid. Fights that start while it is on record
every cast, stage and wave, each hit on a player from the boss or its army (before and
after armor, or lost to hit immunity) and the damage each player deals. At the end the
operators see a summary and the full record is written to
`logs/necromancer-fight-<time>.txt` in the server directory. See [testing](testing.md)
for the fixtures.
