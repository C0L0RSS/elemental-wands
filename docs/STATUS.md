# Current status

Open work only: what is waiting on a review, a playtest, a check or a fix. Last full
review: November 12, 2026.

Rules for this page:

- One bullet per open item, saying what to look at or decide. Delete the bullet when it is
  settled; do not mark it done.
- No test receipts. Which fixture covers what is in [testing](reference/testing.md) and
  the fixture itself.
- No playtest diaries or change history. Feedback and the decisions it led to go in the
  feature's reference or its design notes; player-facing changes go in
  [releases](releases/README.md).
- Nothing here says which build is installed in Lunar. Compare file hashes when that matters.

Most items wait on the developer playing in Lunar. Agents can clear
[checks still owed](#checks-still-owed) and [known gaps](#known-gaps) without a playtest.

## Review outside the game

Videos, browser previews and workshop clips waiting for the developer's approval.

- **Storm Roc opening summon:** the `roc_intro_client_smoke` video, which runs on through
  the summon.
- **Storm Roc intro (the snatch):** the in-game video.
- **Storm Roc landings:** the in-game video of each element's landing
  (`roc_intro_client_smoke -ProcIntroElement=<element> -ProcIntroVideo`). For Nature,
  check wand visibility during the cast and the pullback into the landing at normal speed in Lunar.
- In the **Guardian intro**, listen in Lunar for the weight of the two fists, the
  rip, the echoes of the zombie's steps and calls, smooth pitch on the flyby and
  the organ line under the title.
- **Pyre King:** review the Haul, Snare and Pyre Brand clips in the workshop.
  The floor's fire shows only in the game.
- **GREED** — Review both intros in Lunar. Does the ink fill the sky beyond
  the pillars? Check that the split catches the dragon's breath, the return
  strike reads clearly and the last strand reaches the copy's wand hand.
  Check the ripples at the boots and the timing of the three folds in the wide shot.
  Can you hear the toll return and the last breath before the title on both
  speakers and headphones? Check that the chord clears before combat.
- **Necromancer:** the remaining workshop clips, including the standalone dragged-soul
  clip, and the fireball and soul models (`.local-previews/soul-fire/`). Once approved they
  need installing and a client check.

## Solo Lunar session

Looks and balance that only a person playing can judge.

### Encounters between bosses

- Check [powered spells](reference/shards.md) in live duels. Watch for attacks that
  reach beyond their effects. Check the Stone crystal patterns in motion, the burst
  of stars from both players’ viewpoints and how easily a defender can spot Déjà Vu.
  Try a shard near a spring with the HUD moved.
- Find a spring and a counting house on foot. Judge how often monster drops help pay the
  scale. Try the [rebuild](reference/counting-house.md#watching-the-rebuild) with a friend.
  Check the tune against normal game audio and skip independently from inside the house.
- Try paying the [Collector](reference/burned-court.md) at the Gate with a wand equipped.
  Check whether the chain clack gives enough warning to sidestep.
- Judge whether the [ink figure](reference/ink-watchers.md) feels rare enough after each win
  and whether the late double is recognizable in a custom skin at dusk. Follow it in a forest
  and across open ground to judge its walking pace, eye contact and disappearance.

### Greed on ordinary mobs

- Check how well the ink reads at night, how the jaws fit unusual heads and whether
  the warning leaves time to dodge successive bites. Judge spawn rates and shard drops.

### Pyre King

- Judge the sightline through the open fire arch from the bridge in Lunar.
- Listen in Lunar for the handoff from the hall's echo and the last sword pull to
  the opening attack. Check that the fire stays behind the King's warnings.
- His health is a first guess; damage is set for plain diamond to netherite armor.
- The Pyre Brand, which replaced the Chain Scythe on November 24: whether the tell reads
  as "the floor is about to burn", whether 1.2 s is the right warning for the size of the
  fan, and what it costs.

### First Wizard and the End

- **The copy's look:** the plain skin with ink motes floating round it (tried at the
  developer's request after the first coat of ink); whether the motes read as ink and not as
  a Space spell, and are noticed at fight distance; whether it stays findable in the End's
  light. The fixtures used the default skin on a dark test floor.
- **Each of the ten spells:** whether its forming reads as a warning, its size (about two to
  three times the player's), its colours cooling to purple and ink, and how its dodge feels:
  the Fireball's sidestep, moving out of Meteor's falling cinders, jumping Sky Shear's three crescents,
  the Waylay Dash's line and wake, the Stone Wall behind you,
  Thornbite's sidestep, breaking the Sentry Bloom before it delivers, Blink Rift's
  upright ink folds, running or dashing out of the Gravity Well.
- **Faultline** — In Lunar, sprint across the cracks on the heavy beat at 10 blocks
  and at range. Check the timing with multiplayer delay and the contrast on obsidian.
- **Fight length** needs another Nature playtest after the health cut. Check both
  phases, the gaps between spells, combination frequency and damage against diamond
  to netherite armor.
- **The change's cinematic** (built Nov 19, seen only in the fixture's stills and GIFs, by
  day on a test floor): whether the arm's wrench, tear, fall and melt read with weight and
  not as slapstick; whether the swelling reads as her flank bulging under the skin (boxes of
  the torso's own skin with ink veins) rather than as an ink patch; whether the head's bend
  reads as wrong in a good way while the face stays readable in phase two; whether 17 s is
  the right length mid-fight; and how its shots frame her in the End's light with other
  players nearby. Check the timing of the arm's wet tear, the surge and the burst.
- **Phase two:** keep your distance after the change and try to outrun GREED.
  Check whether the longer Leap and the follow-up Sweep or Slam keep up pressure
  while leaving a fair opening behind Flame. Compare the pools and wake with the
  intro in End light. Check that the highlights separate the three dark limbs
  against the End sky and that players can recognize the raised
  braided Slam, low sweeping whip, launching Leap, Flame nozzle and Hollow Purple lock
  from the boss. Check whether the raised face and open arms distinguish Fireball's quick throw
  from Hollow Purple's orbit and lock. Check the clone's weight shifts and unwinding arms at the start of a
  follow-up cast, including a side view in the End.
  Try dodging at close range and from the side, with reduced particles. Flame damage,
  the finisher's reach and cooldown, and bottling the breath still need a human playtest.
- **GREED's name and nameplate** (built Dec 10): whether the name reads as GREED before it
  glitches on the title card and the boss bar, and whether the quarter-second flash over the
  copy is just about caught, as the developer wants (Dec 11); whether the glitched nameplate
  reads at fight distance and over the floating phase-two body; and whether the element
  shown during each windup is noticed in time to be a useful tell. In the fixture (720p) it
  read clearly at 9 to 14 blocks but, like any nametag, not from about 28.
- **The island:** the arena's floor, kerb and broken pillars, the arrival spot, the way
  home's basin at the centre and the four gateways after a win.
- **The portal:** arriving from a stronghold, being refused (and set beside the portal, clear
  of its lava) while another party fights, and where a fallen player wakes beside the portal.
- **An existing world's End:** a survival world with builds on the main island being held
  and then forced, the dragon egg set down beside the arrival, and a player living on the
  outer islands left alone. The fixture used a fresh world with planted blocks.

### Storm Roc

- The opening summon and the first tornado forming.
- Balance and appearance of both phases: its reach at half size, the hunting tornadoes,
  phase two's density (three big tornadoes, two attacks from the air, chain-smash damage)
  and the storm's darkness.
- The new look, including how far the talons bite into the rock (about a third of a block
  standing, up to a block while it scrabbles when stuck).
- The reworked animations: the landing, the slower 5.6 s takeoff and its banked turn onto
  a spire, the dive chain (crouch, stoop, flare warning, the stuck heaves and the rip free
  at 5 s, the chain hop), the dive that waits for a landing to settle, and whether the
  slams' last-tick drop reads as a hit or a pop.
- The phase-two "fewer perches" idea.
- **The reworked fight (built December 3, played once solo):** after
  [that playtest](design/storm-roc.md#the-reworks-first-playtest-december-3) its health
  fell from 2,400 to 1,000, the Raptor Strike's crush from ten hearts through diamond to
  about six and a half, and its head no longer flips in flight. Play it again at this
  health: whether it is still too hard, and if so whether its damage should fall too, then
  everything in the
  [rework's playtest list](design/storm-roc.md#what-to-look-for-in-the-reworks-first-playtest).
  Record the fight with `/ew summit log on`. Every number for the four attacks from the
  air and the blasts is a first guess (`StormRocRules`). The lock marks for the bite
  and the scream are plain spark particles. Check how early an unseen attack can be
  identified by its sound.
- The aerie: the gong, the call and the rewards; the gong's swing and lighting; how the
  levelled summit reads on more peaks; that stony peaks get no snow from the build; how
  readable the wand bearing feels on the climb to an aerie; whether one Ultimate book per aerie is the
  right pace.
- The intro in play, start to landing.

- Walk the full field-map trail in fresh survival with two players. Check whether both
  discover a church as they approach its entrance, recognize the gold direction arrow, browse their own field notes and follow the Nether handoff.
  Check that the arch points straight at each landmark, that no sparks appear after choosing or switching an
  element or after a boss win, that a win is followed once by "Your wand points to a new challenge." above the hotbar
  (and not during a cutscene), and that **Show directions** reports a search in progress above the hotbar.
  None of these has been seen in play. Check too that each of the four boss wins moves the trail on: the fixture credits wins
  directly and does not run the bosses' own victory code.
- On a fresh character, check the map reminder and the first requested reading in Lunar.
  Confirm the reminder clears on M and the stars stay quiet on long trips between requests.
- The violet sparks of the Nether crossing leg, its violet map arrow and its hotbar line have not been seen in
  play. Check that the violet reads against the sky, and that "Any lit portal will do" fits in the map's
  Next challenge card.

### Hollow Necromancer and the crypt

- **The smarter fight (November 16):** the first fight against the chooser, the Soul Burst,
  the led hand rings and the frenzy that replaced the flying head. What to judge is listed
  in the [design notes](design/necromancer.md#what-to-look-for-in-the-first-playtest).
- A full fight with `/ew necromancer log on` to tune health, wave sizes, rain damage, and
  the dive timing. The Hands→ambush and Hands→bite combos cost an iron-armored
  player about three quarters of their health, and the hands now lead a moving player.
- The November 4 siege tuning: horde sizes, how the faster crawl and the brute's charging
  slam look, and frame rate with a full horde; and whether the November 16 damage buff
  (crawlers 4.5, brutes 12, arrows a third more) makes the horde a threat.
- Life Drain (starts within 10 blocks, 1.5 s windup, breaks at 14).
- The transformation cinematic's length.
- Astral Double against him: the 70% echo bolt and the extra skull per visible double. Is
  the double surviving too long, and is Space's pace right?
- Crypt brightness (ambient light 0.2, lifted fog, seven soul lanterns), his body glow, the
  Life Drain glow and fog density. Do non-explosive fire spells burn the clearing's logs?
- The mausoleum in a fresh world: by day and night, beside hills and in a forest; whether
  the motes are noticeable but quiet; the veil and void animation speed; how far the dead
  woods should reach (18 blocks bare, fading out to 34).

### Stone congregation

- In Lunar, check natural churchyard arrivals and whether the Bellback's greeting
  feels friendly. Try a group visit and return after restoring the church.

### Hollow undead

- Review the Mourner’s kneel and rise in Lunar. Check whether the opening jaw and
  blue eyes give enough warning of the howl at night. Compare the other Hollows alongside it.
- Check natural graveyard spawns and the quiet after winning the local crypt.

- In Lunar, check the Crawler’s planted hands, the Archer’s scarf, quiver and bow
  draw, and the Brute’s shoulder during a slam. Review night spawn frequency and balance.

### Fractured Guardian and the nave

- Listen to the intro in Lunar at normal Hostile Creatures volume and judge the transition
  from the fading title chord into the first combat sounds.
- **The November overhaul has not been played.** Step one (the chooser, strings, the
  later-locking leap, the Airburst and the heavier damage) and step two (the Sweep and the
  Scar) are built and pass their checks, but nobody has fought them, and the two new clips have
  not been seen in a game. The design notes list what to judge in the
  [first](design/guardian.md#what-to-look-for-in-the-first-playtest) and
  [second](design/guardian.md#what-to-look-for-in-the-second-playtest) playtest. The amber
  marks and bursts are plain particles, and the spikes are drawn in code, until a playtest says
  they need drawn effects.
- **The beam is out of the fight but its code remains** (`GuardianBeamAttack` and its rules,
  visual, clip and rehearsal). Delete it once the Scar has been played and kept; put it back in
  `GuardianCombatRules.weights` if the Scar is dropped.
- A full fight with `/ew guardian log on` to tune solo health (1,400 is a starting
  estimate) and fight length, aiming at about ten tries and four minutes.
- The core pulse clip, the held slams, the pull's feel and the ring's readability. The pull
  is applied by each client, so only a real client shows it.
- The nave and intro together: fog distance, brightness (ambient light 0.3), the light
  shafts (fainter in client screenshots than in the preview), and whether the Guardian
  reads in the dark vaults during the zombie's-eye shot.
- Broader feedback on later attack pressure and how churches sit in varied terrain.
  Check new churches near hills and streams for exposed foundations or buried entrance paths.
  Check the clear approach to the statue and whether the turning portal and its lit cracks
  are easy to see from the courtyard path in Lunar.

### Heavier animation pass (October 22)

- The reworked Guardian, Necromancer and undead clips were approved in the browser and
  have not been judged in Lunar.

### Wand hub and level-ups

- **Spell icons:** the 26 redrawn icons in the HUD slots and the hub, in every element. The developer
  approved them from a review page and test-client screenshots; only Fire's HUD was seen in
  a world. Look for any that are hard to tell apart at HUD size or on cooldown.
- **Redesigned hub:** the parchment with coloured bookmarks along its left edge, the level card, the
  inked panels and buttons, the four-card Guide and the Map's Next challenge card
  still need a Lunar playtest at your own GUI scale and window size. Check whether the lettering,
  pale Wind icons, empty slots and inked selection marks read clearly, whether the bookmarks
  are easy to read and their hover and open lengths easy to tell apart, and whether a new
  player understands levels and Flux from the level card and the Guide. Check a narrow
  window too, where the wizard's column is left out. Also judge the inked map against real
  terrain (oceans, snow, deserts and the Nether, not only the fixture's sample), the
  Store's B/T/U filter stamps, and whether the element chooser's strength words and cards
  help a new player pick. Check that M opens the Map in Lunar and is not already taken by a
  Lunar keybind.
- **Your wizard beside the hub:** the model that looks toward the pointer, under the
  element and level line. Check it with your own skin and with armour on, and that a held
  wand or sword, which may now reach over the paper's edge, does not cover anything you need
  at GUI scales other than the one the fixture uses.
- **Level-up banner and chat line:** gain a level in play and judge the banner's size,
  colour and how long it stays, and whether the chat line makes the damage bonus clear.
- **Spell HUD marks:** Flashover's three ember pips (ready, placed, armed, coming back),
  the STONE label over the reserve bar and the cooldown number that now counts down to 1
  have been seen only in fixture frames. Judge in a fight whether the pips can be read at
  a glance and whether the label crowds the bar.

### Spells

- Decide whether a shield that blocks the Hollow Necromancer should be knocked aside, as it
  now is for every Fractured Guardian attack. [Playtest issue #32](https://github.com/C0L0RSS/elemental-wands/issues/32)
- Decide what players should earn or work toward after buying an element's
  spell store. [Progression suggestions in #54](https://github.com/C0L0RSS/elemental-wands/issues/54)

- **Meteor in the boss arenas:** it used to burst on the invisible barrier lid over the
  Hollow Crypt and the Burned Throne Hall (fixed November 15). Check it lands on the floor
  in the Crypt, the Hall, the Shattered Nave and the Storm Summit. Outside the arenas it is
  unchanged: roofs and trees still stop it.
- **Nature flowers:** check how both flowers sit on stairs, village paths and treetops in Lunar.
  Check the bud's arc, reach and look; the vanilla hearts over a flower
  holding health; whether a fifth of the damage, up to 8, is worth walking over for; the
  three-block collect reach; whether a caster breaks their own flower by accident when
  firing past it.
- **Nature against each boss** needs a check on the faster shots, visibility of
  the trails in a busy fight, losing an upgrade on a hit, and the value of a permanent
  shoulder slot. Check range, healing, ultimate charge and Full Bloom's duration too.
- **Nature looks:** the grown two-headed flower, the petal wave, the seed marker, the
  recoil and wilt poses, and the block-nature effects.
- **Springbloom:** the September 29 run-in launch, 8-second pad, 6-second cooldown and
  flatter arc.
- **Springbloom and Updraft fall damage:** a launch sometimes landed with full fall damage,
  seen in the Pyre King fight (fixed November 18: protection now lasts until the player has
  actually lifted off). Check in a heavy fight that no launch landing hurts, and that a later
  ordinary fall still does.
- **Thornbite:** attack feel, silhouette and balance.
- **New techniques in multiplayer:** try cutting a Powder Trail before it reaches
  a trap, dashing through a foe with Orbiting Blades, jumping out of Earthdive
  during a boss fight, steering and releasing Vine Swing under latency, and
  picking out the real Shell Game star among the trails. Check that riders can see the
  leaves against sky and foliage and tell when protection ends. Check that
  friends can follow the trail through a swing or bounce. Judge the Déjà Vu
  throw and opening speed, the faint edges on varied ground, the warning
  and afterimage escape at multiplayer latency, the Earthdive camera in tight
  spaces, fuse visibility on different ground, and the new cooldowns.
- **Summon placement:** check how long doubles and flowers survive in each fight,
  especially the Roc's tornadoes and Pyre King's fire. Check whether the hit that
  broke a summon is clear from the player's viewpoint.
- **Combos in PvP and boss fights:** compare primary fire alone with Flamethrower and
  stacked Flashover, Sky Shear after a dash or Updraft, and Faultline into Gathered Mass.
  Check the pace of Titan Dome with heavier throws and Juggernaut at full speed.
- **Space:** check Blink escapes, early Gravity Well collapses after a bolt, and how
  quickly echoes build Hollow Purple when opponents can destroy the double.
- **Wind:** Gale Daggers into Sky Shear and movement feel with Waylay Dash at 75% strength.
  Confirm the wand no longer dips while a dash recharges (fixed November 3).
- **Stone:** Faultline's steering, interruption feel, spike appearance, behavior on varied
  terrain and destruction balance. Its launch was reported as not noticeable on Hollow
  undead; check how the launch and the 1.5-block shove read, including on a struck player.
- **Hot Potato and Flashover** — Check both models and the first-person catch in Lunar.
  Try telling the opening throw apart from Fireball at close range and shooting down
  short and long passes at multiplayer latency.
- **Fire:** recent Fire Leap and Flashover changes. Dragon's Pyre now runs along the floor
  whatever the pitch (November 17): its full 40 blocks aimed up at a boss, over slopes,
  steps and pillars. Open looks from the block-fire study:
  the Pyre carpet reads like lava; Meteor's warning ring is 5.4 blocks against a 10-block
  danger; the Fireball's head size; the Leap's wall burns longer than it hurts; the
  Flamethrower thins in first person.
- **Loadouts:** free-slot combinations and progression pace.
- **Sneak + right click** (November 17): it should cast while crouched in a fight, also
  at a mob standing in grass, and still open doors and chests, strike the gong,
  trade with villagers or mount a horse when aimed at them in reach.
- **Locate links:** the teleport link from `/locate` to a church, a graveyard, an aerie
  and a Burned Gate should each land on clear ground.
- **Wand-tip cast particles:** whether casts leave the wand tip convincingly in either
  hand, in first and third person.
- **3D wand** — Check the larger held pose and cropped hotbar icon. Compare the
  five rotating cores with their spells in daylight and underground.
- Check **sound balance** in Lunar across schools, Seed hits, Vine Swing releases, rapid Wind casts,
  Sentry Bloom's throw and recovery, the Flamethrower and Hollow Purple loops,
  and the two explosions Minecraft plays slower. Check that boss warnings cut through
  overlapping spells, especially on the summit and during phase changes. Listen for
  the handoff from each title to combat and for clicks when skipping a scene.

## Co-op or two-client session

Things one player cannot show.

- Check how long other players pause during the first `/locate structure elementalwands:guardian_church`
  in unexplored terrain. If long pauses recur, revisit background searches for all mod structures.

- With [spell block protection](reference/spells.md#protecting-blocks-from-spells)
  on, check whether both players can follow Hollow Purple as it emerges from an
  intact wall and read Meteor's impact on an intact roof.

- Compare charged spell warnings and damage from both sides in a real duel. Check shared
  payment at the counting house, the Collector accepting one player's gold for the group
  and a private ink sighting while both players look at the same place.

- Check **intro sound** by skipping on one client while a second watches. The first player's score
  should fade while the second keeps hearing each cue with the camera. Check the mix
  when several players cast into the same attack.

- **GREED** — With two clients, join during the intro and try the portal
  and entry commands again after combat starts. Check the fallen player's
  view, reconnect, early exit and game mode after victory and wipe.
  Check health scaling, target changes, flower targeting and wall placement.
  During the phase change try one skip and a disconnect.

- **Other players' spell effects:** Fire, Wind, Space and Nature effects cast by someone
  else arrive over the block-fire, block-wind, block-space and block-nature events. None has
  been seen from a second client.
- **3D wand:** another player's affinity colors on their wand.
- **Name line:** how the emblem, element and level over another player's name read in Lunar
  with a real second player, at a distance and in a fight. `wizard_nameplate_client_smoke`
  covers the sync, the updates and the drawing in the plain client; Lunar's own nametag
  options have not been tried with it.
- **Pyre King** needs a co-op playtest of the view after one player falls.
- **Spells with a second player:** how Gravity Well, Astral Double, Gale Daggers and
  Thornbite feel in multiplayer, and chaining Springbloom launches between players.
- **Storm Roc:** a co-op fight, the aerie call with a party, and the intro with several
  watchers: each should land in their own place in the line, two blocks apart, and see the
  others standing there once their own scene ends.
- **Every boss with a party:** arriving (crypt, hall, nave, summit) and going home (gong,
  seal, crypt court) side by side, nobody inside anyone else, at real worldgen sites.
- **Group health (lowered December 1):** each extra player now adds 35% of a boss's solo
  health, an estimate nobody has fought. Play each boss with three or four players, with
  its fight log on where it has one (`/ew guardian log on`, `/ew necromancer log on`,
  `/ew summit log on`; the Pyre King and the First Wizard have no log), then judge the
  length and what each player dealt. Still open from the same playtest: whether the Storm
  Roc and Guardian are too long solo as well, and whether a boss should lose health when a
  player falls (it keeps the whole party's health today).
- **Necromancer:** a co-op fight with `/ew necromancer log on`, including the November 4
  siege hordes at duo size; whether two players are now pressed hard enough (likelier
  strings, shorter rests, and strings that turn on the other player); the transformation cinematic's skip with several watchers; spectating
  after death; the victory release for everyone the crypt brought in; a second party member
  walking into the veil while the slot is being laid out.
- **Guardian:** co-op pressure up to four players; every watcher's intro camera staying in
  step; the zombie staying in the Guardian's fists on a remote server; a partial skip
  waiting for the rest.
- **Parties** — Try the welcome, player search, invitation timing and quick accept
  with two Lunar players. Check allied protection and party combat in real fights.

## Weaker-machine performance

- Storm Roc: the model, cloud sea, cap cloud, storm sheets and textured tornadoes.
- Necromancer: soul light (real block light), and a full siege horde.

## Checks still owed

Automated work an agent can do without the developer.

- Exercise Greed on natural spawns, chunk reload, conversion and a bribe during pursuit.

- **Owed starter wand:** no fixture chooses a first element with a full inventory. Cover
  the hub's "Inventory full" line, delivery within two seconds of a slot coming free, and
  that a save with no `starter_wand_issued` flag is never handed a wand.
- **Pyre King:** the fight fixture's `circles-a-pillar` case can sit on its limit of four
  flanks in 30 s now that the Pyre Brand takes a share of his time (seven, four, five and
  five in its four runs). Watch it over a few more runs; if it fails without a real fault, judge the
  case by how often he strikes.
- Verify the Nature rework on a dedicated server. The local Windows runs used a
  singleplayer host.
- Run the Nave and church recovery fixtures across a dedicated-server restart. Check that
  returned players keep their game mode and that a recovered reward chest stays empty.
- The Thornbite heal buff inside Full Bloom has no fixture.
- Springbloom's recorded client check can fall outside its height or travel bounds.
  Check launch and input timing across repeated runs before using it to judge balance.
- The client fixtures do not press collect or break on a flower.
- Wand-tip cast particles have had no native-client check (right and left hand, first and
  third person, wide FOV).
- The Astral Double tuning against the Necromancer has had no client check.
- These `tools/check_assets.py` failures on Windows still need investigation.
  The November 18 run used LF line endings.
  `tools/validate_remaining_vfx_assets.py`, `tools/prepare_fire_assets.py`,
  `tools/prepare_guardian_assets.py`,
  `art/fractured_guardian/phase/build_phase.py`, `art/fractured_guardian/intro/build_intro.py`,
  `art/hollow_necromancer/v2/build_art.py`, `art/hollow_necromancer/transform/build_scene.py`,
  `art/hollow_necromancer/grasping_hands/build_preview.py` (its `--check` also rewrites its six
  candidate files with CRLF line endings), `art/storm_summit/build_layout.py`,
  `art/storm_roc_mod/build_mod.py` and `art/storm_roc/build_runtime.py`.
  Do not regenerate that art on the PC to make them pass.
  The Roc's `gale` and `swoop` clips were authored on the PC on December 3
  (`build_runtime.py --only gale swoop`), so on the Mac that script's `--check` may report
  those two as well; rebuild just those two there with the same flag if it does.
  Additional reproduction details:
  - `tools/prepare_guardian_assets.py --check` calls the four Guardian body textures stale.
    Regenerated there, their pixels match the committed files exactly, but the last seven
    bytes of the compressed data differ (Pillow 13.0.0). The committed files were kept.
  - `art/guardian_nave/build_layout.py` and `art/fractured_guardian/intro/build_intro.py`
    fail their `--check` although nothing they
    write has changed. That checkout converts line endings (`core.autocrlf=true`), and those
    checks appear to compare raw bytes.
  - `art/hollow_necromancer/v2/build_art.py --check` (November 16) calls the model and the
    animation JSON stale there even with the line endings set aside; the two generated
    Java sockets match. Nothing was regenerated, and what differs was not looked into.

## Known gaps

Accepted for now; fix when the feature is next touched.

- **Level-up banner under two boss bars:** the banner sits at a fixed height just under one
  boss bar. With two or more boss bars showing, it overlaps the second.
- **Field map and trail:** a player's map file is rewritten whole, on the server thread, at
  a world save after any change, and every tile they have explored stays in memory while
  they are online (16 KiB for each 512-block tile). The cost for a very large explored area
  has not been measured. A map arrow can keep pointing at a Nether portal that has gone out
  if another lit portal was within 27 blocks at the time. A Pyre King win is not credited to
  a fighter who runs `/ew hall leave` between his death and the gate's next check. Players
  waiting for the one landmark search take it in no fixed order. A client newer than its
  server shows "Unfolding the map..." without end.
- **The End is open to everyone.** The five-shard key (`EndGate.mayEnter`) lets every player
  through. Consumable [shards](reference/shards.md) do not act as the key. Any Survival player who enters the End
  starts the final fight.
- **Buckets in the boss realms:** the nave, crypt, hall and summit refuse a bucket through
  the block use, which a normal client also refuses, so it never pours. Unlike the End they
  have no check on the item use itself, so a modified client that sends only that could pour.
- **First Wizard:** a Gravity Well's burst does nothing to a player the Meteor of the same
  combination has just hit (the hurt cooldown swallows it). A raised shield that stops one
  of the Sentry Bloom's light seeds is knocked aside like one that stopped a heavy spell.
  The Stone Wall always goes behind its target, never between two players.

- **Pyre King:** a player who only circles a pillar is hooked off it but can run clear of
  the Overhead that follows.
- **Launch fall protection, edge cases:** an Updraft cast on a ladder, vines or scaffolding or
  in water, or a Springbloom run-in launch from water or vines at the pad's edge, can end its
  flight if the server still sees the player there at tick end, before the client applies the
  launch; that flight then lands unprotected. An Updraft cast mid-way up a Springbloom arc can
  count the arc's own rise as lift-off; if the payload arrives about nine ticks late and the
  arc lands on a ledge first, the Updraft landing is unprotected.
- **Dragon's Pyre over slabs:** its flames sit in the block above a bottom slab or deep snow,
  so over them they float half a block up.
- **Storm aerie:** an operator `/ew summit start` on a slot a gong call has reserved takes
  the called players into an operator fight with no rewards. A broken reward chest only
  comes back after the next win there. On jagged peaks an aerie can sit on a shoulder below
  taller spires that are too narrow to level.
- In the **Storm Roc intro**, lightning bolts appear only in loaded chunks. At short
  view distances the terrain in the landing shot may appear just after the cut.
  Party members all start the scene at the gong striker's spot at the aerie.
  Each sees only their own copy.
- **Storm Roc `stuck` clip:** the head shake after it rips free (about 5.4 s) has keys that
  overlap by up to 0.04 s, so a few tiny moves are skipped. Left as it is.
- **Storm Roc's turn onto a spire is never flown:** `RocApproach.turn` computes the banked
  turn's length as `r * (…) % (2 * Math.PI)`, which takes the remainder after multiplying by
  the radius, so every turn comes out under 6.3 blocks where the geometry calls for 65 to 80.
  The Roc flies nearly straight at its spire, arrives facing away from the summit and is
  turned round in one tick. Bracketing the remainder fixes it, but the takeoff then covers
  about 180 blocks in the same 4.4 seconds (it covers about 115 now) and each climb onto a
  spire after an attack from the air takes about 5.5 seconds instead of 2. Left for the
  developer to see and decide (found December 3; the bug dates from October 22).
- **Storm Roc, a win recorded as a loss:** if the only challenger left standing brings it to
  its last gate and then dies or falls before its next tick, the fight is called off before
  the defeat is resolved, and the encounter records a loss.
- **Graveyards:** ones generated before the mausoleum keep the old headstone, whose rewards
  are keyed by the skull's position, so moving that altar and winning again yields fresh
  chests and another spell book. A graveyard only partly generated before the mausoleum
  update may finish with the new, larger layout. `/place structure` needs the chunks about
  40 blocks around the yard loaded. Nothing keeps graveyards away from villages.
- **Astral Double against the Necromancer:** the extra skull counts a double that is visible
  and at least eight seconds old; it does not measure continuous time in sight.

## Not built yet

- **First Wizard:** a hint at the portal while a fight runs,
  a death animation and rewards. The full lists are in
  [First Wizard](reference/first-wizard.md).

- **Pyre King** still needs a death clip, a hit reaction and a reward.
  See [Pyre King](reference/pyre-king.md#not-built-yet) for the full list,
  including the planned moves that were left out.
- **Storm Roc:** the phase-change cinematic (a short in-engine stand-in plays) and a death
  (it vanishes).

## Parked ideas and clean-up

- **Animation ideas that need gameplay changes:** the Guardian's throws (their held-rock
  pose is sampled by the server through tick 44), the archer's 83° snap turn before it
  shoots, the Necromancer's walk playback speed, an earlier `perch_cast` trigger, his drain
  arm (needs the drain socket regenerated) and the colossus bolt origin.
- **Nature clean-up, once the kit is approved:** `EntangleTracker`'s vine stacks, the wrap
  art, the entangled HUD buds and the halved-recovery penalty have no source in play. Remove
  them or give them a use. The Overgrowth oak is kept on purpose and is not part of this.
- **Soul split leftovers:** the split is out of the fight. Its `colossus_split` and
  `colossus_collapse` clips are no longer played. Remove them or give them a use in the
  next art pass.
- **Space particles** are unused since the void-glass redesign.
