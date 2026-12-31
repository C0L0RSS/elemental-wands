# The First Wizard (final boss): design notes

The final boss is a dark entity born of the old world’s greed for magic. It appears as
a pool of living ink over the End that learns, copies and takes magic. This page records what the
developer decided during the design and visual reviews, and why. What is in the game is described in the
[reference](../reference/first-wizard.md); what is still open is in [status](../STATUS.md).

"First Wizard" is the working name, kept in code and these documents. Players know it as
**GREED** (the developer, Dec 10): the name shows clearly for a moment and then glitches into
Minecraft's scrambling text for good (over the copy's head only a flash players just about
see, Dec 11), and the copy wears a player's nameplate whose level and
element are scrambled too, except that it shows the element of the spell it is about to cast.

During a Nature playtest, the developer found the fight took too long even with
the flowers firing. The requested 15% health cut shortens both phases and keeps
the timing of the attacks intact.

## The idea

- **A monster obsessed with learning, copying and taking magic** (the developer, Nov 17).
  It fills the sky over the End island and fights as a clone of the player.
- **The pool and the clone are one thing.** The developer wants that to be clear all
  through the fight: the pool condenses into the copy in the intro, every spell leaves
  black and purple behind, and in phase two the copy fights with the ink itself.
- **Its origin is collective greed.** The [frame story](../ROADMAP.md#lore) connects it
  to the shardbearers' choices as magic faded. Its hunger gives it a reason to take
  the dragon's magic and the player's likeness. A connection to a former mage is open.
- **It kills the Ender Dragon to show what it is.** GREED wounds the dragon,
  steals its breath and kills it with its own magic.

## The End belongs to this boss

Decided November 18.

- **There is no vanilla dragon fight.** Two final bosses in one world "will be weird" (the
  developer). The End is rewritten: no dragon, no healing crystals, no vanilla exit portal
  or gateways. The dragon appears only as an actor in the intro, using the vanilla model.
- **Why not a separate dimension.** A lookalike realm was considered and dropped: owning
  the real End means there is no fake copy of the island and no "dragon already dead"
  state to fake afterwards. Mods that rework the End's main island or the dragon fight
  will clash; that is accepted and belongs on the mod page. The arena is a stamped
  layout, so it could move to its own dimension later without redesigning the boss.
- **Future End key.** The earlier plan used all five shards to open the End. The
  November 29 progression pass leaves shard acquisition and that key for a later session.
  Current portal admission follows the [End reference](../reference/first-wizard.md#the-end).
- **One fight at a time.** Allies can catch up during the opening scene.
  Combat closes the roster. Fallen fighters can still follow the fight from
  above until their party wins, wipes or they choose to leave.
- **The island keeps belongings and resets**, like the other boss realms.
- **After the win** the way home and the gateways to the outer islands open, so the outer
  End is what the victory gives. Rewards beyond that are parked with the other bosses'.
- **Endermen** are kept out of the arena during a fight only. The biome is not changed,
  so enderman farms off the island still work.
- **Dragon's breath** needs a new source, since no dragon can be fought: players bottle
  the cloud left by the boss's phase-two flame (below).

## The copy

- **It wears the skin of the first player to enter** (the developer, Nov 17), for the
  whole fight and for everyone in the party, with effects around it that show it is a copy.
- **Ink, not void glass.** Space magic is already black and purple (Hollow Purple) and
  already makes a player-skin copy with violet motes (Astral Double). The boss must not
  read as a Space spell: its darkness is liquid, matte black with a violet rim, and it
  drips and pools. Space is hard glass with stars inside.
- **The sky comes down with the copy.** In the December 21 playtest the old purple
  outlines on the floor and in motion stood out against the darker intro. Carry the
  sky's actual texture into the pools and wake. Keep the brightest glints for the
  instant a strike commits so they remain legible against dark ink.
- **The skin is left alone** (the developer, Nov 18, on seeing the first stills: "I dont
  really like the extra stuff on the skin"). The first pass drew a coat of ink over the
  skin, with a violet rim, drips and a pool at its feet. The developer asked to try a
  regular skin with floating particles around it instead. Ink on the body is kept only
  where phase two needs it: over the wound.
- **It is the player's size in phase one.** Every other boss is a large monster; this one
  is a wizard duel. Its power shows in the size of its spells.

## Its spells

- **All five elements, not the player's own kit** (the developer, Nov 17): a boss that
  only copied would have one spell against a player who spams one. It opens with a spell
  from the first player's element, then shows the rest.
- **Bigger than the player's, about two to three times** (the developer, Nov 18). Five
  times was considered and rejected: "big ahh fire balls flying at you" would be too much
  without a clear warning.
- **Bigger means wider and slower, never faster**, so that size buys a longer warning.
- **Every spell forms in the open before release.** The rising ink over the wand gives
  the player a place to look from the beginning of the windup. The November 24 direction
  carries this through both phases. Players should recognize an attack and its heading
  by watching the wizard. Local effects such as falling cinders can locate a danger that
  persists after the caster has moved on.
- **Faultline commits before it erupts.** In the December 21 playtest the spikes
  seemed to appear on contact. The player wanted to keep the blow and the throw.
  Let the ground fracture as the teeth turn, then set the cracks on an audible
  beat. That gives a player time to choose a side while the wave stays fast enough
  to catch anyone waiting for the launch.
- **Every spell cools into ink.** It starts in its element's colour and cools to purple,
  then black, where the player's version turns to smoke or fades. For fire this was the
  developer's suggestion (Nov 18): "a custom fire where the tips of the fire is purple".
  Vanilla dragon breath is only purple particles and was not used.
- **Scaling up changes what a spell is for.** The player's versions are precise tools; the
  boss's are area attacks that decide where a player may stand.

| Spell | The player's | The boss's |
| --- | --- | --- |
| Fireball | A shot with 20 blocks of range | A slow fireball several blocks across that leaves burning ground |
| Meteor | One marked blast | Falling cinders under a long meteor fall give time to leave the area |
| Sky Shear | Three crescents in a fan | Wide crescents at ground height: jump them |
| Waylay Dash | A short burst of movement | A dash across the arena that leaves a damaging wake |
| Stone Wall | A small piece of cover | A tall wall across the arena that cuts off a way out and crumbles after a few seconds |
| Faultline | A 20-block wave with almost no warning | A long wave with a real warning that throws a player high enough to be hit again |
| Thornbite | A 4.5-block bite that heals the caster | A giant flytrap that lunges far and heals the boss if it bites |
| Sentry Bloom | Small flowers that shoot and store healing | One towering flower that stores healing for the boss until it is broken |
| Blink Rift | 10 blocks | Anywhere on the arena, with ink folding upright at the arrival point |
| Gravity Well | A 4-block pull | A pull over a large part of the arena: run or dash out |

Three combinations to start with: Stone Wall then Fireball down the open lane; Gravity Well
with a Meteor already falling on it; Blink Rift behind the player then Thornbite.

Hollow Purple is kept out of phase one. It is phase two's finisher.

The boss rules from the [roadmap](../ROADMAP.md#boss-design-rules) apply: a readable
windup, telegraph then commit then punish, zones with a consequence, a boss that stays
findable, and nothing that needs a second player.

## Phase two

The developer's idea (Nov 18), "kind of scary": an arm and part of the body are cut off,
and two or three long tendrils of the ink come out where they were, like octopus or spider
legs. It uses them to move and as melee weapons.

- **The hit that starts phase two takes the arm off.** The off-hand arm and that side of
  the torso go; three tendrils grow from the wound. The wand arm and the face stay human,
  so the human side casts and the ink side moves and strikes.
- **It stops walking.** Two tendrils carry the body; the third is the weapon.
- **The tendrils are gangly spider legs** (the developer, Nov 18, on seeing the first
  stills). The first pass drew them thick and curved, ending in flat pads, and they read
  as tails. The developer asked for them longer and thinner, "like gangly spider legs with
  sharp points instead of feet at the end".
- **It floats, and the tentacles move like snakes** (the developer, Nov 18, on seeing the
  spider legs). They liked the thinness and asked to keep it, but "a little more octopus
  like": the copy floats instead of walking, and the three tentacles "wrap and move around
  her like snakes". So they no longer plant on the floor and carry the body; they are
  supple, wind slowly round the floating copy, and uncoil to strike.
- **The tentacles are huge and come from the left side** (the developer, Nov 19, on seeing
  the floating clips): "a lot bigger … huge", and "obviously from the left side of the
  body". The copy loses its left arm whichever hand the skin's owner uses, so the wand is
  always in the right hand from the change on.
- **Spread out, not jumbled** (the developer, Nov 19, on seeing the huge tentacles and the
  cinematic: "I like this one a lot"). The three should be "a little more spread out
  though instead of jumbled together", with one bent upward and/or downward, and "a little
  bit thinner". The developer asked for several variations from different agents and left
  the choice of a favourite, and its iteration, to the lead agent.
- **The change is a cinematic** (the developer, Nov 19): the arm falls off, a bulge swells
  on the left side, and the tentacles burst out of it. The bulge bends the head the other
  way, away from the tentacles, "to give a more uncanny vibe", and the head stays bent
  through phase two.
- **The tentacles are part of the spells.** The developer first asked on Nov 20 for every
  arm to participate. On Nov 24 they asked for a new animation pass and a more cubic
  Minecraft silhouette. Keep the copy, wound and three spread arms. Give the limbs
  discrete square links and poses with a recognizable action, such as lifting, sweeping,
  throwing, shutting a jaw, or opening around an overhead spell. Keep the arms slender beside
  the copied player and black along their length. A narrow violet flash at the joints
  carries the cast timing. The developer wanted all three arms involved in the melee
  strikes and a smoother return from each cast. In Slam and Sweep, the arms wind round
  each other to make one weapon. Let the tips finish the stroke before they drift apart.
  In the next pass the developer wanted the copied player to act with the ink. The
  shoulders commit to the swing, the legs counter its weight, and the head can keep
  following the player as the body turns. The developer liked the braided Slam and Sweep.
  Each other spell gets its own relationship between the body and three limbs. For Fireball
  and Hollow Purple, leave open sky around the forming orb so the player can see the clone
  looking up at it. Fireball rises quickly into a throw. The finisher hangs on the fusion.
- **Keep the eight square links.** The developer preferred the original
  blocky silhouette on December 23. Each tentacle can coil around a spell or
  whip straight on contact. Keep the flat ends and stepped cuffs visible
  even at speed. Put the force into the change of direction and the way the
  rest of the body follows it.
- **Each spell should look like it needs those arms.** The December 22 feedback was
  that the swing, jump and ranged casts should feel specific to a monster with
  three tentacles. A tip that grips a jaw, stone or blade should carry it until
  release. Use the other arms to push off, brace or pull in the opposite direction.
  Keep a clear view of the copied face between them. The body follows the force of
  a stroke and the last tip keeps moving as the next spell begins.
- **Textures at fight distance.** The developer asked for a cleaner look across the spells. Give each
  material a broad pixel shape that survives on a moving cube. Keep the strongest colour on the
  charged tip or the spell, so the clone's silhouette stays readable beneath it.
- **Watch the boss to dodge.** The developer asked to remove the floor indicators on
  Nov 24. Show where an attack is going in the set of the arm and the direction of release.
  Players can jump a low sweep, sidestep a raised slam, or move across the trajectory
  of a leap. Fire and other lingering hazards still show where they are active.
- **Bring the tentacles to ranged players.** The December 21 playtest found that
  backing away made the second half feel like the first. Give the copy a way back
  into melee after a pair of spells. A long leap should lead naturally into the
  next attack. Let the feet and shoulder carry the turn and let the claws brace
  against the ground, so the player can see when to move and when to jump.
- **The developer's combo:** the leap lands for heavy damage, then it roots itself and
  turns a flame on anyone still close. While it breathes it cannot move, which is the
  player's opening.
- **The flame is the boss's own fire**, orange at the base with purple tips, cooling to
  ink. The cloud it leaves can be bottled as dragon's breath.
- **Hollow Purple is the finisher.** Its two colours meet above the clone's upturned face while the three arms hold open.

## The intro

One scene (the developer, Nov 18: the kill and the transformation belong in the same
intro). Boss intros are long and unhurried.

The old pool looked too small and too square. The developer wanted the moment
you realise the sky itself is alive, and a way to recognise the same creature
in the sky, in an infected mob and in the copy (Dec 15). Keep the great folds
continuous. Save the square joints, glints of amethyst and black motes for
details you can recognise again at the scale of a mob.

1. Start far enough out to see the island. Come down behind one player, then
   look up past the dragon. The ink carries on past the pillars.
2. Let the dragon win an exchange. It ducks one arm and takes a hit from the
   next. A short blast breaks a barb growing from the seam. When the ink
   buckles its wing, the dragon risks a bigger shot at the same spot. That
   is when the seam opens like an infected head and steals the fire.
3. Follow the ink down to a rippling pool. Let it climb the boots, then
   pull back to see three folds curl and spill into the copy one by one.
   The final thread runs into the wand hand. Keep the skin bare for the reveal.
4. Leave the sky empty when the fight starts.

The dragon dies once per world. On later attempts the living sky is already
waiting. Only the transformation plays, with the same skip as the first visit.

## Build order

1. The End takeover: no dragon fight, the rebuilt island, the portal rules.
2. The copy in phase one: the first player's skin, the forming animation, the ten spells.
3. Phase two with the tendrils.
4. The intro with the dragon.

On defeat the last gesture collapses back into the ink. Reward design is still open.
