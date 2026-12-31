# Testing and native Minecraft previews

## What the checks establish

| Check | Establishes | Does not establish |
| --- | --- | --- |
| Build and contract suites | Compilation, packaging, covered math/state contracts | A live world or approved appearance |
| Asset/export checks | References, dimensions, inventory and generated-source agreement | Gameplay feel |
| Dedicated-server fixture | Real server entities, damage, lifecycle and persistence under scripted cases | Actual client appearance or network feel |
| Native client fixture | Minecraft model/input/render behavior in the fixture | Human balance approval or all hardware/client combinations |
| Human Lunar/multiplayer playtest | Real player feedback in that configuration | Exhaustive correctness |

Report which checks actually ran and which remain pending. Archived passing logs
only establish results for that historical run. Screenshots and browser prototypes
must be labeled according to where they were produced.

## How the fixtures work

The project has one production mod and separate test helper entrypoints under
`src/guardianTest/java/`. A matching runner, `tools/<name>.init.gradle`, packages test
metadata and loads the helper beside the production mod in a development run. The helper
can create a disposable world, equip players, move the camera, exercise inputs, capture
native screenshots, write a pass/fail receipt, and exit. Helpers share the test source
set and never enter the released JAR.

Each runner defines its own directory under `build/` and clears its previous receipts
during setup. Fresh runs create or preserve previous disposable worlds; recovery options
deliberately reuse the prior fixture state. Read the runner's setup before launching.
Server fixtures bind localhost on an ephemeral port and require existing EULA acceptance
in `run/eula.txt`; do not silently accept terms or point a fixture at the user's real world.

**What a fixture asserts is written in its helper class, not here.** The runner names the
class (`fixtureMain` or the entrypoint it packages). Read it when behavior changes instead
of trusting a name or an old description.

## Required checks

The standard build and asset commands are in [AGENTS.md](../../AGENTS.md#build-and-required-checks).
`./gradlew build` includes `checkGuardianBeam`, `checkNecromancer`, `checkPyreKing`,
`checkPyreWave`, `checkParties`, `checkStormRocGaze`, `checkStormRocBrain`, `checkGreed`, `checkMourner`,
`checkStoneFaction`, `checkTitheCollector`, `checkCountingHouse`, `checkWildSpring`,
`checkShardEmpowerment`, `checkVanillaSpellReactions`, `checkInkWatchers` and
`checkDocs`. Run the native fixtures separately.
Use `--offline` only when dependencies and assets are already cached.

## Selecting a fixture

Each name below is a runner: `tools/<name>.init.gradle`. Server runners use `runServer`,
client runners use `runClient`. Run only the suites relevant to the change.

For [spell audio](sound.md#generated-sounds), `fire_expansion_client_smoke`,
`gale_daggers_client_smoke`, `stone_technique_client_smoke`,
`nature_expansion_client_smoke` and `gravity_well_client_smoke` check
positional events as part of the same cast and impact tests. Each runs muted.
The Fire test compares a full Meteor drop with one caught by a roof. The
Wind test expects a return whistle on a full throw and a catch alone against
a nearby wall. The Space test marks two targets on opposite tips of one
Déjà Vu diamond and requires a single rewind sound.

For Juggernaut, use a frame rate the client can sustain. A stall can bunch
movement updates into a single server tick and cost the charge momentum.
On the cloud software renderer, 40 fps and a three-chunk view worked.

The Roc intro check listens for the cloud wind and checks that it stops both
on a full playthrough and with `-ProcIntroSkipAt=hold`.

| Area | Server runner | Client runner | Flags and notes |
| --- | --- | --- | --- |
| Wand mesh, affinities, GUI | — | `wand_model_client_smoke` | |
| Boss trail, the one-time map hint, its dismissal and manual readings, terrain, 27-block entrance boundaries, field notes, zoom and map controls | Hosted `arena.BossTrailSmoke` with a worldgen seed | `wand_hub_client_smoke` | Receipt prefix `BOSS_TRAIL` |
| Element and level line over players' names, the level-up banner, the wizard beside the hub | — | `wizard_nameplate_client_smoke` | Six scripted players; screenshots in `build/wizard-nameplate-client-smoke/screenshots/` |
| A new player's first join: the welcome, choosing an element, every hub page, the map key from the world (not while recording), first casts and the first level | — | `first_join_client_smoke` | Fresh survival world; the pointer is scripted. `-PfirstJoinRecord` records it |
| Hub, loadouts | `wand_hub_server_smoke` | `wand_hub_client_smoke` | The ordinary run checks the rendered spell title against Minecraft's font bitmap at the starting window size and at 1080p. `-PhubBookmarkRecord` records a pointer over the page bookmarks |
| Purchases, progression | `progression_server_smoke` | `progression_client_smoke`, `progression_input_client_smoke` | |
| Fire heat and movement | `fire_build_server_smoke`, `fire_tuning_server_smoke` | `fire_leap_client_smoke` | |
| Spell combos, hurt protection and charge | Hosted `arena.SpellComboServerSmoke` | — | Receipt `COMBO` |
| [Spell block protection](spells.md#protecting-blocks-from-spells) | Hosted `util.SpellBlockProtectionSmoke` | — | Receipt `SPELL_BLOCKS`. Use a fresh `-PfixtureWorld=<name>`, then repeat with the same name and `-PfixtureResume` for saved settings. |
| Forge Breath, fuse cuts, TNT, Flashover and Hot Potato | Hosted `arena.FireTricksSmoke` | — | Receipt `FIRE_TRICKS` |
| Orbit contacts, dash, returning blade and rain cloud | Hosted `arena.WindTricksSmoke` | — | Receipt `WIND_TRICKS` |
| Shoulder banks, thorns, ally rescue and swing | Hosted `util.NatureTricksSmoke` | — | Receipt `NATURE_TRICKS` |
| Stone banks, Earthdive, Shell Game, cover and rewards | Hosted `arena.StoneSpaceTricksSmoke` | — | Receipt `STONE_SPACE` |
| Moving mound, rear camera distance, wall collision and perspective restoration, Shell Game visibility and exit, shoulder and vine movement, the leaves sliding in and out and Déjà Vu flight | — | Hosted `client.TechniqueClientSmoke` | Receipt `TECHNIQUE_CLIENT`. Uses the local player in the disposable host. Add `-PfixturePhase=record` for Vine Swing and Déjà Vu (122 frames at 20 fps, directory in `build/integrated-fixture-host/TECHNIQUE_RECORDING_DIR.txt`). Use `-PfixturePhase=recordRider` for the swing in first person. |
| Shell Game decoys and burst, Déjà Vu flight, landing, diamond edges, dodge, escape, combos, cover and Guardian | Hosted `arena.SpaceTricksSmoke` | — | Receipt `SPACE_TRICKS` |
| Sound bank, block groups, menu clicks and intro schedules | — | `audio_client_smoke` | Muted title screen, no world. Writes cue sheets under `build/audio-client-smoke/`. See [Sound](sound.md#generated-sounds) |
| Boss attacks against deployed doubles and flowers | Hosted `arena.BossSummonsSmoke` | — | Receipt `SUMMONS` |
| Fire block-fire visuals | — | `fire_blockfire_client_smoke` | Use `-PfirePass` for Flashover and Hot Potato close-ups, mob-to-mob passes and `first-person-catch.png`. Frames in `build/blockfire-client-smoke/screenshots/` at 20 fps. |
| Flashover | `flashover_server_smoke`, `sticky_flashover_server_smoke` | `fire_expansion_client_smoke`, `sticky_flashover_client_smoke` | |
| Wind | `wind_pressure_smoke` | `wind_visual_client_smoke` | The client runner is a guided visual review and leaves its disposable world open |
| Wind block-wind visuals | — | `wind_blockwind_client_smoke` | |
| Wind Updraft, dash combos | `updraft_server_smoke` | `updraft_client_smoke` | `-PupdraftRecord` |
| Fall protection cues for Waylay Dash, Zephyr Strike and Hollow Purple | — | Hosted `client.LandingCueSmoke` | Receipt `LANDING_CUE`. See also the Updraft, Fire Leap and Vine Swing clients. |
| Keys over the spell HUD, a rebind, no End flashes while the island is held | — | Hosted `client.WandHudKeysSmoke` | Receipt `HUD_KEYS` |
| Wind Gale Daggers | `gale_daggers_server_smoke` | `gale_daggers_client_smoke` | |
| Stone | `stone_cluster_smoke`, `stone_technique_smoke` | `stone_technique_client_smoke` | The Guardian floor client also checks the Stone cluster mesh |
| Nature Springbloom | `springbloom_server_smoke` | `springbloom_client_smoke` | Add `-PspringbloomRecord` to capture the repeat bounce (`bounce-0000.png` through `bounce-0074.png`) and the running launch through landing (`landing-0000.png` through `landing-0069.png`) at 20 fps in `build/springbloom-client-smoke/screenshots/`. |
| Nature Seed, Thornbite, Sentry Bloom, Full Bloom | `nature_expansion_server_smoke`, `full_bloom_server_smoke` | `nature_expansion_client_smoke`, `nature_overgrowth_client_smoke` | `nature_overgrowth_client_smoke` also covers the block-nature effects |
| Retired Overgrowth oak | `overgrowth_throw_server_smoke` | — | Runs the oak through its kept entry point |
| Space void-glass visuals | — | `space_blockspace_client_smoke` | |
| Space Gravity Well | `gravity_well_server_smoke` | `gravity_well_client_smoke` | `-PgravityRecord` |
| Space Astral Double | `astral_double_server_smoke` | `astral_double_client_smoke` | `-PastralRecord` |
| Guardian combat | `guardian_combat_smoke`, `guardian_scar_smoke`, `guardian_shell_smoke`, `guardian_phase_smoke` | `guardian_floor_client_smoke` | The floor client takes `-PfloorClientAssets` and the visual switches `-PguardianPedestalVisual`, `-PguardianBurnVisual`, `-PnatureVisual` |
| Guardian cover, Nature, walls | `guardian_cover_smoke`, `guardian_nature_smoke`, `guardian_wall_smoke` | — | `guardian_nature_smoke -PnatureBalance` runs the Nature damage, mark and flower fixture on a flat world |
| Church, Shattered Nave | `guardian_church_smoke`, `guardian_nave_smoke` | `nave_client_smoke` | Recovery pairs: `-PchurchRecovery`, `-PnaveRecovery`. `-PintroVideo` records the Guardian intro |
| Hollow Necromancer | `necromancer_server_smoke` (robed fight, sieges), `necromancer_phase_smoke` (phase two) | `necromancer_client_smoke` | All flags are for the client runner: `-PnecroMechanics` for the phase-two mechanics against a scripted player; recording flags `-PnecroRecord`, `-PrushRecord`, `-PdrainRecord`, `-PsoulBoltRecord` |
| [Stone congregation](stone-faction.md) | — | `integrated_fixture_host` | `-PfixtureMain=com.anton.elementalwands.entity.stone.StoneFactionSmokeMod -PfixtureReceipt=STONE_FACTION` |
| Mourner | — | `integrated_fixture_host` | `-PfixtureMain=com.anton.elementalwands.entity.undead.MournerSmoke -PfixtureReceipt=MOURNER`. See [Hollow undead](hollow-undead.md#the-mourner) |
| Hollow undead | `hollow_undead_server_smoke` | `hollow_undead_client_smoke` | |
| Hollow Crypt realm | — | `crypt_client_smoke` | Also photographs the siege perch views. `-PintroVideo` records his intro; `-PtransformVideo` records the transformation and skips the other crypt checks |
| Storm Roc | `roc_server_smoke` | `roc_client_smoke` | Run the server fixture first. The client saves screenshots, not video |
| Storm Summit realm | — | `summit_client_smoke` | |
| Storm aerie and intro | `aerie_server_smoke` | `aerie_client_smoke`, `roc_intro_client_smoke` | `-PaerieSeed` (default 12345), `-PaerieGongs="label@x,y,z;…"`; for the intro `-ProcIntroGong=x,y,z` (or `locate`, the nearest aerie to spawn), `-ProcIntroElement=<element>` (its landing; default none), `-ProcIntroPlace=<n>` (the lone player takes place n in the arrival line, as a party member would; the scene must end at their own view), `-ProcIntroArmour=true` (a mixed armour set for the scene's player to wear), `-ProcIntroVideo`, `-ProcIntroEvery`, `-ProcIntroViewDistance`, `-ProcIntroSkipAt=<beat>` |
| Pyre King | `checkPyreKing` (in the build) | `pyre_king_client_smoke`, `pyre_king_fight_smoke`, `pyre_king_intro_smoke` | `-PpyreFightRecord`, `-PpyreFightRecordCase=<name>[,<name>]`, `-PpyreIntroVideo`, `-PpyreIntroEvery=<ticks>`. See [Pyre King](pyre-king.md#verification) |
| Burned Gate | — | `pyre_gate_smoke` | Uses a fresh normal world |
| First Wizard | `checkFirstWizard` (in the build) | `first_wizard_fight_smoke` | See [First Wizard captures](#first-wizard-captures) for cases, camera and recording options, and [the fight](first-wizard.md#the-fight) for mechanics. |
| Burned Throne Hall | — | `pyre_hall_client_smoke` | |
| First Wizard intro | `checkFirstWizard` | `first_wizard_intro_smoke` | About four minutes for the [two edits](first-wizard.md#the-intro), skips and cleanup. See [capture settings](#first-wizard-captures). |
| The End takeover | — | `integrated_fixture_host` | `-PfixtureMain=com.anton.elementalwands.end.EndTakeoverSmoke -PfixtureReceipt=END`; it has no dedicated runner. See [the End](first-wizard.md#the-end) |
| [Burned Court](burned-court.md) | `checkTitheCollector` | `integrated_fixture_host` | `-PfixtureMain=com.anton.elementalwands.entity.cinder.TitheCollectorSmoke -PfixtureReceipt=TITHE_COLLECTOR` |
| [Rebuild cinematic](counting-house.md#watching-the-rebuild) | `checkCountingHouse` | `integrated_fixture_host` | `-PfixtureMain=com.anton.elementalwands.counting.CountingHouseSceneSmoke -PfixtureWorldgenSeed=12345 -PfixtureReceipt=COUNTING_SCENE` in a fresh world. Add `-PfixturePhase=film` for frames. |
| [Counting house](counting-house.md) | `checkCountingHouse` | `integrated_fixture_host` | `-PfixtureMain=com.anton.elementalwands.counting.CountingHouseSmoke -PfixtureWorldgenSeed=12345 -PfixtureWorld=Shop`. Use `COUNTING_PREP`, then `COUNTING_RESUME` and `COUNTING_SAVED` with `-PfixtureResume` |
| [Wild-magic spring](wild-springs.md) | `checkWildSpring` | `integrated_fixture_host` | `-PfixtureMain=com.anton.elementalwands.world.WildSpringSmoke -PfixtureWorldgenSeed=12345 -PfixtureWorld=Spring -PfixtureReceipt=WILD_SPRING -PfixturePhase=prepare`. Reopen with `-PfixtureResume -PfixtureReceipt=WILD_SPRING_RESTART` and no phase |
| [Shards](shards.md) and activation feedback for both players | `checkShardEmpowerment` | `integrated_fixture_host` | `-PfixtureMain=com.anton.elementalwands.shard.ShardServerSmoke -PfixtureReceipt=SHARDS`. For death and relog use `com.anton.elementalwands.arena.ShardLifecycleSmoke` with `-PfixtureWorld=Cooldown -PfixtureReceipt=SHARD_SAVE`, then reopen the same world with `-PfixtureResume -PfixtureReceipt=SHARD_REJOIN` |
| [Paired casts](shards.md#boosted-spells) | — | `integrated_fixture_host` | Select a main and matching receipt. Use the `com.anton.elementalwands.` prefix before `arena.FireShardSmoke` (`FIRE_SHARD`), `arena.ShardDuelSmoke` (`SHARD_DUELS`, Wind and Stone), `util.NatureShardSmoke` (`NATURE_SHARDS`) or `arena.SpaceShardSmoke` (`SPACE_SHARDS`) |
| [Vanilla interactions](spells.md#interacting-with-the-world) | `checkVanillaSpellReactions` | `integrated_fixture_host` | `-PfixtureMain=com.anton.elementalwands.util.VanillaSpellReactionsSmoke -PfixtureReceipt=VANILLA_REACTIONS` |
| [Ink watchers](ink-watchers.md) | `checkInkWatchers` | `ink_watcher_smoke` and `integrated_fixture_host` | For the trail gate, use `-PfixtureMain=com.anton.elementalwands.watcher.WatcherTrailSmoke -PfixtureReceipt=WATCHER_TRAIL`. The client runner uses the review commands |
| Greed on ordinary mobs | — | `integrated_fixture_host` | `-PfixtureMain=com.anton.elementalwands.greed.GreedSmoke -PfixtureReceipt=GREED`. See [Greed](greed.md#verification) |
| Worldgen, locate | `guardian_church_worldgen_smoke`, `guardian_church_locate_smoke`, `aerie_worldgen_smoke` | — | `guardian_church_locate_smoke` also checks where the locate teleport links land at a church, a graveyard and an aerie. `-PaerieSeed` for the aerie runner. Terrain fit still needs a human look |
| Parties, audit regressions | `party_server_smoke`, `audit_fixes_smoke` | `integrated_fixture_host`, `first_join_client_smoke -PfirstJoinParty` | The first-join variant exercises the Party page and HUD with scripted players. Dedicated restart uses `-PpartyResume`. The hosted pair is below. |

Not every client fixture hides its window or mutes itself: about half of the helpers
set the volume. Before launching one, read its runner and helper, and make sure the test
client is muted as [AGENTS.md](../../AGENTS.md#working-rules) requires. Any new fixture must
mute its client before loading a world.

### First Wizard captures

The intro and fight reels use `FirstWizardCapture` in the test client.
It takes the native frame on the render thread and prepares the directory
and writes the PNG on an I/O worker. A full queue leaves a gap in the
recording. A submitted frame that fails to save fails the check.

**Intro.** Run `first_wizard_intro_smoke.init.gradle` with
`-PwizardIntroRun=<name>` for a fresh `build/first-wizard-intro-smoke-<name>/`.
The hidden client starts muted and saves stills at story beats. Use
`-PwizardIntroHud` to include the glitched nameplate. The letterbox and
title appear with either HUD setting. By default, the client visits with
`/ew end enter` in Survival and checks that the camera stays free on the
arrival block before starting the fight with `/ew end begin`. The fixture
turns off natural spawns during that wait so an Enderman cannot kill the
stationary visitor. It restores spawns before the fight and checks that
the watcher stays alive. The portal test skips this wait.

- `-PwizardIntroPortal` enters the fight directly from the Overworld through
  the Survival portal. It checks the opening sound and watches for
  exposed HUD frames between the loading screen and the first shot. A zero
  count is normal when Minecraft keeps the loading screen up until the cut.
- `-PwizardIntroParty` adds a scripted server teammate. It checks late
  entry, a shared arrival during the shoulder shot and after one vote to
  skip, and two separate silhouettes on a retry. Only the local player
  has a camera.
- `-PwizardIntroPerspective=first|back|front` sets the view to return to.
  Add `-PwizardIntroLeft`, `-PwizardIntroGear` or `-PwizardIntroMinimal` for
  the other casting hand, equipment or fewer particles. Window and draw
  settings include `-PwizardIntroSize=960x720`, `-PwizardIntroGuiScale=3`
  and `-PwizardIntroViewDistance=5`.
- Choose one recording mode. `-PwizardIntroVideo` takes the original
  every-other-tick stills. `-PwizardIntroReel=full|short|both` films after
  the HUD at up to `-PwizardIntroFps=60` (1–60). Keep missed slots in
  `FIRST_WIZARD_INTRO_REEL.tsv` on the scene clock. The two
  `intro-*-cues.tsv` files list the sounds the muted listener received.
  `-PwizardIntroFrameTimes` instead writes the actual camera, tick and frame
  times to `FIRST_WIZARD_INTRO_FRAMES.tsv` without taking screenshots.

**Combat.**

Use a fresh `-PwizardRun=<name>` to keep the report, receipts and screenshots
in `build/first-wizard-fight-smoke-<name>/`. The client starts muted. Leave
`-PwizardCases` out for all cases plus the free fight. A comma-separated list
selects case prefixes. Include `free` for the fight, `change` for the cinematic
cases, or use `-PwizardCases=shear,faultline,sweep,phase-change,phase-jump,gravity-dash`
for the [sound and jump checks](sound.md#generated-sounds).

- **Scene.** `-PwizardView=arena` uses the End's lighting and floor in a
  disposable world with a camera framed for each cast. `target` looks from the
  player's eye height, following the caster or turning to see a wall or rift
  appear behind the player. `showcase` provides a daylight comparison.
  For the phase-two poses use `left`, `behind`, `right`, `front`, `front-left`
  or `behind-left`. `-PwizardOrbit=<blocks>` sets the distance in `phase-drift`.
- **Player and boss.** `-PwizardTornCasts` rehearses the elemental cases with
  the phase-two body. `-PwizardLeft` starts with a left-handed copy.
  `-PwizardPerspective=back` or `front` checks a third-person return from the
  cinematic with the target view. `-PwizardMinimal` reduces particles.
  `-PwizardHud` keeps the nameplate, HUD and free fight bar in screenshots.
- **Target switches.** `-PwizardCases=coop-switch` uses a scripted second
  server player alongside the connected test player. It exercises the live
  chooser after a Leap, tracking, aim lock and launch of Hollow Purple.
  Use two connected clients to check multiplayer latency and the partner's view.
- **Changing cover.** In `faultline-pillar` a single block cuts the centre lane
  after aim lock. The client sees the two adjacent lanes stay open and the
  original cut persist after the block disappears during the wave.
- **Landing after victory.** In `faultline-victory` a lethal hit during the throw
  clears the wave. The player lands safely, then takes ordinary fall damage from
  an eight-block drop before the throw's protection would have timed out.
- **Interrupted attacks.** `calm-cracks` and `calm-bud` check that calming the copy
  clears the warning and the bud's planting spot before release. `calm-wave`
  checks that an already launched Faultline still reaches the player.
- **Tick snapshots.** `-PwizardRecord=case[:every],...` uses exact names.
  Look for `screenshots/rec-<case>-<tick>.png`. For example, `-PwizardRecord=leap-hit,free:2`
  records every tick of the leap and every other tick of the free fight.
  `tools/frames_to_gif.py` can turn a sequence into a GIF.
- **Motion.** `-PwizardReel=case,...` takes exact case names and records
  the world before the HUD at up to 60 frames per second. Use
  `FIRST_WIZARD_REEL.tsv` for elapsed time, frame slots and cast ages. Hold the
  last frame across missed slots to preserve real time. `FIRST_WIZARD_CUES.tsv`
  records mod sounds and pitch on the same clock for a separate mix. The
  muted client records no audio.
- **Timing.** Use `-PwizardFrameTimes` in a separate run without either
  recording flag. It disables screenshots and reports frame intervals with a
  120 FPS cap and VSync off. These timings describe the local test client.

### Running them

Examples from the repository root, in the Mac's form. On the Windows PC translate the
Gradle command, `$HOME` and the assets folder with the table under
[two machines](../../AGENTS.md#two-machines).

```sh
./gradlew -I tools/progression_server_smoke.init.gradle runServer --args nogui
./gradlew -I tools/wand_model_client_smoke.init.gradle runClient -PhubClientAssets="$HOME/.lunarclient/shared/assets" --offline
./gradlew -I tools/guardian_floor_client_smoke.init.gradle runClient -PfloorClientAssets="$HOME/.lunarclient/shared/assets" -PguardianPedestalVisual --offline
```

- Client runners take `-PhubClientAssets` to reuse the local Lunar asset cache; add
  `-x downloadAssets` so Loom does not also fetch its own copy. The floor runner uses
  `-PfloorClientAssets` instead.
- The first client or server run on a machine needs one online run to fetch Loom's
  launcher libraries.
- A fresh run directory's first-launch accessibility screen turns the narrator on; set
  `narrator:0` in that runner's `options.txt` (the crypt runner switches it off itself).
- Each runner writes a `*_PASSED.txt` or `*_FAILED.txt` receipt under its `build/`
  directory. A process exiting successfully is not a pass: require a fresh passed receipt
  and no failed one. The runner file names its receipt, its `build/` directory and the
  asset index it needs.

Recovery pairs must run in sequence against their intended saved fixture:

```sh
./gradlew -I tools/guardian_nave_smoke.init.gradle runServer --args nogui
./gradlew -I tools/guardian_nave_smoke.init.gradle -PnaveRecovery runServer --args nogui
./gradlew -I tools/guardian_church_smoke.init.gradle runServer --args nogui
./gradlew -I tools/guardian_church_smoke.init.gradle -PchurchRecovery runServer --args nogui
./gradlew -I tools/party_server_smoke.init.gradle runServer --args nogui
./gradlew -I tools/party_server_smoke.init.gradle -PpartyResume runServer --args nogui
```

### Writing fixtures: traps that pass silently

- Simulated players moved into a realm (the crypt or the nave) must call
  `onTeleportationDone()` afterwards, as a client's confirmation would. Until then they
  cannot be hurt, which silently passes damage checks.
- A boss intro teleports its watchers too, so confirm again once it ends. Fixtures that
  are not about the intro skip it with `GuardianIntro.skip` for each watcher.
- Simulated players drop every packet and declare no channels.
  `GuardianNaveSmokeMod.listen` declares one as a client would and records the payloads
  sent on it.
- Casts aim with the head, so set the head yaw as well as the yaw before an aimed cast.
- Fixtures that need realm entities to tick force-load the slot's chunks, as they do in
  the Overworld.

### Server fixtures on a machine with no accepted EULA

A dedicated-server runner refuses to start without `run/eula.txt`. Where none is on file,
`integrated_fixture_host.init.gradle` loads the same fixture class beside a singleplayer
world instead, started muted, with the real player parked far away as a spectator:

```sh
./gradlew -I tools/integrated_fixture_host.init.gradle runClient -x downloadAssets \
  -PfixtureMain=com.anton.elementalwands.entity.NatureBalanceSmokeMod -PfixtureReceipt=NATURE \
  -PhubClientAssets="$HOME/.lunarclient/shared/assets"
```

`fixtureReceipt` is the prefix of the fixture's `*_PASSED.txt`; receipts land in
`build/integrated-fixture-host/`. By default it creates a fresh flat Survival world
and clears the air around y=100 where flat-world fixtures stage their scenes.
Use a dedicated runner for dedicated-server settings. A fixture hosted this way must not
query the world for entities in the same tick it force-loads their chunk.
The runner turns off the client's pause on lost focus: a singleplayer world that pauses stops
ticking, and the fixture then ends with no receipt at all.

For a world-generation fixture, pass `-PfixtureWorldgenSeed=12345` to generate
normal terrain and structures at that seed and preserve the surface around spawn.

For the Blink Rift and party command regression, use
`com.anton.elementalwands.arena.PlaytestSystemsSmoke` with receipt `PLAYTEST_SYSTEMS`.
Use a fresh named fixture world and `-PfixturePhase=prepareDamaged`, then reopen
it with `-PfixtureResume -PfixturePhase=damaged` to check startup with a damaged party save.
For party consent, friendly fire, pets, PvP settings, lingering fire and ownership after
reconnecting, run `com.anton.elementalwands.party.PartyServerSmoke` on a new hosted world
with `-PfixtureWorld=Friends -PfixturePhase=party-save -PfixtureReceipt=PARTY_SAVE`.
Reopen it with `-PfixtureWorld=Friends -PfixtureResume -PfixturePhase=party-rejoin -PfixtureReceipt=PARTY`.

For interrupted payments, use `com.anton.elementalwands.counting.CountingPaymentSmoke` with
`-PfixtureReceipt=COUNTING_PAYMENT -PfixtureWorld=Payment1 -PfixtureWorldgenSeed=12345`.
Choose a fresh name beginning with `Payment`. Run `-PfixturePhase=interrupt`, then
`recover` and `verify` with `-PfixtureResume`. The first launch stops its disposable client
immediately after the fourth contribution. The next two confirm the balance survived, an unrelated barrel transfer rolled back with
the inventory, and no replacement items were taken on login.

For temporary terrain recovery, use `com.anton.elementalwands.util.TemporaryTerrainSmoke`
with receipt `TEMP_TERRAIN`. Pick a fresh disposable world with `-PfixtureWorld=<name>`
and run `-PfixturePhase=prepare`. Launch again with the same world and `-PfixtureResume`
for each of `interrupt`, `recover` and `verify`, in order. The fixture deliberately ends
the disposable JVM before normal shutdown in its interruption phases.

## Verifying tests and recordings

Run checks in the checkout containing the changes. Keep production code and
fixtures stable during verification. Avoid overlapping builds, `clean`, or
Minecraft clients that share generated files.

Check fresh test receipts and inspect the MP4 duration, frame rate, and a few
frames. Report failures and any limitations. Link the video, distinguish scripted
tests from human Lunar playtests, and state whether the build was installed.

## Recording gameplay

Recording modes capture the actual game framebuffer in a hidden window and send scripted
cast packets, so they need no keyboard or mouse focus; the ordinary fixture mode is what
verifies real input. If a feature lacks a recording mode, add or adapt one
in its fixture before recording.

### The recipe

Shown for Updraft. Other modes follow the same steps with the values from the table
below: the frame file pattern, the frame count and the rate differ. Run from the
repository root, after the build and checks for the change:

```sh
./gradlew -I tools/updraft_server_smoke.init.gradle runServer --args nogui --offline
./gradlew -I tools/updraft_client_smoke.init.gradle runClient -PupdraftRecord \
  -PhubClientAssets="$HOME/.lunarclient/shared/assets" --offline
```

Require fresh passed receipts from both runs and no failed ones; a video by itself is not
a passing test. Verify every frame exists, then encode with the installed `ffmpeg` and
`ffprobe`:

```sh
recording_frames="$(cat build/updraft-client-smoke/RECORDING_DIR.txt)"
recording_output=".local-previews/updraft/updraft-gameplay.mp4"
mkdir -p .local-previews/updraft
ffmpeg -hide_banner -loglevel error -y -framerate 20 \
  -i "$recording_frames/frame-%04d.png" -frames:v 200 \
  -vf 'scale=1280:720:flags=neighbor' -c:v libx264 -preset fast -crf 19 \
  -pix_fmt yuv420p -movflags +faststart "$recording_output"
ffprobe -v error -show_entries \
  stream=codec_name,width,height,avg_frame_rate,nb_frames:format=duration,size \
  -of json "$recording_output"
ffmpeg -v error -i "$recording_output" -f null -
```

For another mode, change three things in the `ffmpeg` line:

- `-i`: the frame files from the table. If the first frame is not numbered 0, add
  `-start_number <n>` before `-i` (the Guardian intro starts at 001).
- `-framerate`: 20 for a frame every tick. Modes that save a frame every other tick play
  at real speed at 10; at 20 the video runs double speed.
- `-frames:v`: the frame count, or leave it out to encode every frame present.

On a machine without `ffmpeg` (the PC), `tools/encode_recording.py` does the same encode
and decodes the result to check it. It needs the PyAV and Pillow packages:

```sh
py -3 tools/encode_recording.py "$recording_frames" "$recording_output" --count 200 --size 1280x720
```

`--pattern`, `--start` and `--rate` stand for the three changes above; leave `--count` out
to encode every frame present.

Run each step only after the preceding one succeeds. Confirm H.264, 1280×720, the frame
rate, the frame count, the duration and successful decoding. Inspect frames near each key
moment for missing content, pause menus or unwanted desktop capture. Save the MP4 under
ignored `.local-previews/<feature>/` before any later `clean`; do not overwrite a useful
earlier clip. Raw frames need not be kept once the video is verified.

### Recording modes

| Client runner and flag | Frames, rate | Frame files | Passed receipt |
| --- | --- | --- | --- |
| `updraft_client_smoke -PupdraftRecord` | 200 at 20 fps (10 s) | `frame-%04d.png` in the directory named by `build/updraft-client-smoke/RECORDING_DIR.txt` | `build/updraft-client-smoke/HUB_PASSED.txt`, server `build/updraft-smoke-run/PRESSURE_PASSED.txt` |
| `astral_double_client_smoke -PastralRecord` | 300 at 20 fps (15 s) | `frame-%04d.png` in `build/astral-double-client-smoke/RECORDING_DIR.txt`'s directory | `build/astral-double-client-smoke/HUB_PASSED.txt`, server `build/astral-double-smoke-run/PRESSURE_PASSED.txt` |
| `gravity_well_client_smoke -PgravityRecord` | 240 at 20 fps (12 s) | `frame-%04d.png` in `build/gravity-well-client-smoke/RECORDING_DIR.txt`'s directory | `build/gravity-well-client-smoke/HUB_PASSED.txt`, server `build/gravity-well-smoke-run/PRESSURE_PASSED.txt` |
| `first_join_client_smoke -PfirstJoinRecord` (first join and a walk through the hub) | 1659 at 20 fps (83 s); the receipt gives the count. The window is 960×540, so encode at 1920×1080 | `frame-%04d.png` in `build/first-join-client-smoke/RECORDING_DIR.txt`'s directory | `build/first-join-client-smoke/FIRST_JOIN_PASSED.txt` |
| `necromancer_client_smoke -PnecroRecord` (colossus, swipe, casting, rush, walking) | 450 at 20 fps (22.5 s) | the directory named by `build/necromancer-client-smoke/RECORDING_DIR.txt` | `build/necromancer-client-smoke/NECRO_PASSED.txt` |
| `necromancer_client_smoke -PrushRecord` (rush and Grasping Hands) | 300 at 20 fps (15 s) | same | same |
| `necromancer_client_smoke -PdrainRecord` (Life Drain) | 300 at 20 fps (15 s) | same | same |
| `necromancer_client_smoke -PsoulBoltRecord` (one slowed skull) | 160 at 20 fps (8 s) | same | same |
| `nave_client_smoke -PintroVideo` (Guardian intro) | 482 at 20 fps (24.1 s) | `build/nave-client-smoke/screenshots/nave-intro-video-%03d.png`, from 001. The same run writes `guardian-intro-cues.tsv` for the [audio mix](sound.md#cinematic-sound). | `build/nave-client-smoke/NAVE_CLIENT_PASSED.txt` |
| `guardian_floor_client_smoke -PguardianPortalRecord` (church portal) | 40 at 10 fps (4 s) | `build/guardian-floor-client-smoke/screenshots/guardian-portal-<run>/frame-%04d.png` | `build/guardian-floor-client-smoke/GUARDIAN_PEDESTAL_WORLD_PASSED.txt` gives the frame directory |
| `crypt_client_smoke -PintroVideo` (Necromancer intro) | 383 at 20 fps (19.15 s) | `build/crypt-client-smoke/screenshots/intro-video-%03d.png`, from 000 | `build/crypt-client-smoke/CRYPT_PASSED.txt` |
| `crypt_client_smoke -PtransformVideo` (transformation) | about 692 at 20 fps; the receipt gives the count | `build/crypt-client-smoke/screenshots/transform-video-%03d.png`, from 000 | `build/crypt-client-smoke/CRYPT_PASSED.txt` |
| `roc_intro_client_smoke -ProcIntroVideo` (Roc intro and opening summon) | one frame every `-ProcIntroEvery` ticks (default 2, so 10 fps) | `build/roc-intro-client-smoke/screenshots/roc-intro-video-%04d.png` | `build/roc-intro-client-smoke/ROC_INTRO_CLIENT_PASSED.txt` |
| `pyre_king_intro_smoke -PpyreIntroVideo` | one frame every other tick (10 fps); every tick (20 fps) with `-PpyreIntroEvery=1` | `build/pyre-king-intro-smoke/screenshots/intro-%05d.png`, from 00000. The same run writes `pyre-king-intro-cues.tsv` for the [audio mix](sound.md#cinematic-sound). | `build/pyre-king-intro-smoke/PYRE_KING_INTRO_PASSED.txt` |
| `pyre_king_fight_smoke -PpyreFightRecord` | one frame every other tick of the free fight (10 fps) | `build/pyre-king-fight-smoke/screenshots/record-%05d.png`; check the first number | `build/pyre-king-fight-smoke/PYRE_KING_FIGHT_PASSED.txt` |
| `pyre_king_fight_smoke -PpyreFightRecordCase=<name>[,<name>]` | one frame every other tick of those cases (10 fps) | `build/pyre-king-fight-smoke/screenshots/case-<name>-%05d.png` | same |
| `wand_hub_client_smoke -PhubBookmarkRecord` (a pointer over the hub's page bookmarks, after the ordinary checks) | 817 at 60 fps (13.6 s), 1920×1080 (3840×2160 on a 2× display: encode at 1920×1080); the receipt gives the count. The fixture steps the game's clock a sixtieth of a second for each frame, so encode with `--rate 60` | `frame-%04d.png` in `build/wand-hub-client-smoke/RECORDING_DIR.txt`'s directory | `build/wand-hub-client-smoke/HUB_PASSED.txt` |

Output names used so far, to keep clips findable: `.local-previews/updraft/updraft-gameplay.mp4`,
`.local-previews/astral-double/astral-double-gameplay.mp4`,
`.local-previews/gravity-well/gravity-well-gameplay.mp4`,
`.local-previews/grasping-hands/necromancer-rush-gameplay.mp4`,
`.local-previews/life-drain/life-drain-gameplay.mp4`,
`.local-previews/first-join/first-join-walkthrough.mp4`, `.local-previews/hub-bookmarks/bookmark-hover.mp4`.

Limits that apply to every recording: the player is scripted, so nothing here verifies
human input, multiplayer latency, balance or what is installed in Lunar. The Necromancer
recordings show appearance only; run the Necromancer server fixtures for real damage,
healing caps and cover rules. The rush recording's victim has iron-armor points so the
combo is survivable, and the soul-bolt recording slows the projectile on purpose.

### With Sodium

Players run Sodium through Lunar, and it replaces how Minecraft draws entity models. The
fixtures run without it unless you add `tools/with_sodium.init.gradle` beside a fixture's
own script, with the JAR from the Lunar mods folder. Do this for any change to a model
built from edited vanilla parts:

```sh
./gradlew -I tools/hollow_undead_client_smoke.init.gradle -I tools/with_sodium.init.gradle runClient \
  -PsodiumJar="<Lunar mods folder>/sodium-fabric-<version>.jar" \
  -PhubClientAssets="$HOME/.lunarclient/shared/assets" --offline
```

### Storm Roc screenshots

Run `roc_server_smoke`, then `roc_client_smoke` with `-PhubClientAssets`. Require
`build/roc-smoke-run/ROC_SERVER_PASSED.txt` and `build/roc-client-smoke/ROC_CLIENT_PASSED.txt`.
The client runs a scripted rehearsal in the authored summit and saves individual
screenshots under `build/roc-client-smoke/screenshots/`; it records no video. Inspect the
perch and landing for rock contact, then the dive warning and impact with its rings of
air, the stuck opening, every ground move and the takeoff, then the four attacks from the
air (the flyby's line and its lightning, the talon swoop, the gale's hover and the
feathers in flight and stuck in the rock), then phase two: the charge bolt, the storm, the
tornadoes and the chain smash, and the Raptor Strike's shadow. On a machine with no accepted
EULA run the server fixture through the
[hosted runner](#server-fixtures-on-a-machine-with-no-accepted-eula) with receipt `ROC_SERVER`;
its receipt is then `build/integrated-fixture-host/ROC_SERVER_PASSED.txt`. The camera and challenger are scripted.
The muted client checks that all four aerial warnings, the spire call and the phase-two
landing arrive as directional sounds with the range to cross the summit. The
`checkStormRocBrain` contract checks this range against the authored perches and rim.
The client turns the Roc's
fight log on, so `build/roc-client-smoke/logs/storm-roc-fight-*.txt` records what it chose.

## Evidence retention

Keep useful final native views, a concise result and limitation summary, and critical
reproduction steps. Raw successful build and client logs are regenerable and usually
need not be retained in docs. Keep failure evidence when it explains an unresolved
or subtle regression. Historical receipts may include checksums but do not define
the current installation. Verify source and installed JARs when that matters.

Do not delete `art/` sources, runtime assets, test fixtures, or the only explanation
of a recovery edge case while pruning screenshots. Check links and generator
references first. Git history preserves earlier evidence. The folders
`.local-previews/` and `build/` hold local outputs.
