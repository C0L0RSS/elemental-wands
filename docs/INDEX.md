# Feature index

Look a feature up here before searching the source. Each row names the files that own
the feature and the reference that explains its rules.

How to read it:

- Java names are relative to `src/main/java/com/anton/elementalwands/`. A name with a
  package, such as `hall/PyreGate`, is the file `hall/PyreGate.java`. A bare name, such as
  `PyreKingRules`, is in the package named earlier in the same cell.
- Other paths (`art/`, `tools/`, `src/`) start at the repository root.
- Spells are listed by their player-facing name, followed by the saved ID in brackets
  where the two differ. The ID is what the code and saved worlds use.
- "Reference" is the page under [reference/](reference/) to read for behavior and
  constraints. Read only the section you need.

Keeping it true: every name in backticks on this page must exist. `./gradlew checkDocs`
(part of `./gradlew build`) fails when one does not, or when a source package is
missing from the package table. When you add, rename, move or retire a feature, update
its row in the same task. Use backticks here only for files, folders and classes.

## Packages

| Package | What lives there |
| --- | --- |
| `ElementalWandsMod`, `ElementalWandsClient` | Common and client start-up: registration and ticking managers |
| `item/` | The wand item and one ability handler per element |
| `data/` | Player attachments, affinities, the spell catalog, levels |
| `util/` | Spell managers and rules, progression, loadouts, temporary blocks, visual event channels |
| `entity/` | Spell projectiles and the Guardian; `entity/stone/`, `entity/necromancer/`, `entity/undead/`, `entity/roc/`, `entity/pyreking/`, `entity/firstwizard/` (with its spells in `entity/firstwizard/spell/`) hold the other bosses and mobs |
| `block/` | Temporary spell blocks and boss blocks |
| `client/` | Controls, HUD, screens, intro cameras; `client/renderer/`, `client/model/`, `client/particle/`, `client/overlay/`, `client/screen/`, `client/wand/`, `client/roclanding/` (the Storm Roc intro's element landings), and one 3D effects package per element: `client/blockfire/`, `client/blockwind/`, `client/blocknature/`, `client/blockspace/`, and the First Wizard's ink in `client/blockink/` |
| `network/` | Client requests and server state sync |
| `party/` | Parties, ally protection, and where a party is set down together |
| `command/` | The operator and party commands |
| `arena/` | Guardian fight lifecycle and the Shattered Nave realm |
| `church/` | Guardian church: placement, ritual, loot, recovery |
| `crypt/` | Hollow Crypt realm, mausoleum and rewards |
| `summit/` | Storm Summit realm, aerie, gong, Roc encounter and intro |
| `hall/` | Burned Throne Hall realm and the Burned Gate |
| `end/` | The End takeover: no dragon fight, the main island as the First Wizard's arena, its portal rules and encounter |
| `greed/` | Greed infection on ordinary mobs |
| `entity/cinder/` | Burned Court and Tithe Collector |
| `shard/` | Raw shards, loot and cast power |
| `spring/` | Wild-magic springs, recharge and regrowth |
| `counting/` | Counting house, restoration, ledger and keeper |
| `watcher/`, `client/watcher/` | Private ink sightings, placement and rendering |
| `world/` | World generation structures and locate arrival points |
| `registry/` | Item, block, entity, particle and sound registration |
| `mixin/` | Minecraft hooks, named after the feature they serve |

## Wand, progression and interface

| Feature | Owners | Reference |
| --- | --- | --- |
| Cast dispatch: which code a slot press runs | `util/WandLoadouts` (its cast method sends many spells straight to their manager and the rest to the element handler) | [Progression](reference/progression-and-controls.md#implementation-boundaries) |
| Wand item, player cooldowns, ultimate charge and the fractured beam (no affinity) | `item/UniversalWandItem`, `item/AbstractWandItem`, `util/WandCooldowns` | [Spells](reference/spells.md#shared-rules) |
| Spell catalog: names, saved IDs, prices, categories, and the cooldown and reach text the hub shows (written by hand there, so change it with the spell) | `data/WandSpells` | [Progression](reference/progression-and-controls.md) |
| Affinity and saved player state | `data/WizardAffinity`, `data/EWAttachments`, `data/ElementProgress` | [Progression](reference/progression-and-controls.md) |
| Loadouts, clearing a slot, combat and cinematic cast locks | `util/WandLoadouts`, `data/WandSpells` | [Progression](reference/progression-and-controls.md) |
| Flux, purchases, levels, XP, spell books | `util/WandProgression`, `data/ElementLevels`, `util/SpellBooks`, `item/SpellBookItem` | [Progression](reference/progression-and-controls.md) |
| Operator commands to unlock one spell category or all elements | `ElementalWandsMod`, `util/WandProgression`, `util/WandLoadouts` | [Admin unlocks](reference/progression-and-controls.md#admin-unlocks) |
| Damage attribution, independent hits, Flux, charge and XP | `util/SpellCombat`, `mixin/LivingHurtWindowAccessor` | [Spells](reference/spells.md#shared-rules) |
| Server game rules for spell block damage and temporary Pyre coals | `util/SpellBlockProtection`, `util/TemporaryBlockManager`, `entity/HollowPurpleOrbEntity`, `util/MeteorManager`, `util/StoneChargeManager`, `util/PowderTrail`, `util/PowderTnt` | [Protecting blocks](reference/spells.md#protecting-blocks-from-spells) |
| Shards, chest and encounter drops, activation sparkles, per-cast power and timer | `shard/ShardItem`, `ShardLoot`, `ShardContent`, `ShardRules`, `util/SpellCombat`, `client/ShardClient`, `client/particle/ModParticleFactories`, `client/overlay/WandHudOverlay` | [Shards](reference/shards.md) |
| Larger attacks and their warnings | Each spell below, `shard/StoneGlints`, `world/ReadyTerrain`, `client/renderer/ShardInlay`, `SpellCuboid`, `StoneShardEffects`, `tools/prepare_shard_texture.py`, `client/blockfire/FireShardFx` | [Boosted spells](reference/shards.md#boosted-spells) |
| Spells lighting and putting out fires, ringing bells and growing crops | `util/VanillaSpellReactions`, `CloudNine`, `ForgeBreath`, `FullBloomManager`, `world/ReadyTerrain`, `entity/stone/CrackedBellBlock` | [Spell contacts](reference/spells.md#interacting-with-the-world) |
| Optional technique checks, HUD hints and spell contacts | `util/TrickCombat`, `data/EWAttachments`, `client/overlay/WandHudOverlay`, `util/WandLoadouts` | [Spells](reference/spells.md#shared-rules) |
| Boss hits on Astral Double and Sentry Bloom, including repeated contacts and flower downgrades | `util/BossSummons`, `util/AstralDoubleManager`, `util/FlowerTurretManager`, `util/FullBloomManager`, `shard/ShardContent`, `entity/firstwizard/spell/Cast`, `MeteorSpell` | [Spells](reference/spells.md#boss-attacks-and-summons) |
| Key bindings and held input | `client/WandControls`, `mixin/WandKeyboardMixin`, `mixin/WandMouseMixin` | [Progression](reference/progression-and-controls.md) |
| Wand hub screen (loadout, store, map, controls, multiplayer party and bottom-left guide), cloth bookmarks and page turns, inked panels and buttons, Minecraft lettering, and the first-join welcome | `client/screen/WandHubScreen`, `client/screen/PaperButton`, `client/screen/PaperInk`, `client/screen/PaperText`, `tools/wand_hub_ink_art.py`, `tools/wand_hub_bookmark_art.py`, `client/WandWelcome` | [Progression](reference/progression-and-controls.md) |
| Spell HUD, its key tags and position editor | `ElementalWandsClient`, `client/overlay/WandHudOverlay`, `client/WandControls`, `client/WandHudLayout`, `client/screen/WandHudEditScreen` | [Progression](reference/progression-and-controls.md) |
| Fall protection vignettes and trails | `util/LandingCue`, `data/EWAttachments`, `client/overlay/WandHudOverlay`, `client/blockwind/BlockWindEffects`, `client/blockwind/UpdraftFx`, `client/blocknature/BlockNatureEffects`, `tools/prepare_flight_vignettes.py`, `tools/generate_nature_vfx_assets.py` | [Player behavior](reference/progression-and-controls.md#player-behavior) |
| Spell icons in the HUD and the hub | `client/SpellIcons`, `data/WandSpells`, `tools/prepare_spell_icons.py` | [Art](reference/art-and-assets.md#shared-direction) |
| Continuous field map, discovery journal, entrance discovery, boss wins, first map hint and requested wand bearings | `world/BossTrail`, `world/TrailSite`, `world/TravelAtlas`, `world/FieldDiscovery`, `world/LandmarkEntrances`, `world/AtlasWindow`, `world/AtlasStore`, `world/SpreadSearch`, `network/AtlasSheet`, `network/ModNetworking`, `network/WandBearing`, `client/screen/TrailMap`, `client/screen/TrailNote`, `client/renderer/WandBearingVisual`, `client/renderer/BearingMesh`, `client/wand/WandSocket` | [Field map](reference/progression-and-controls.md#field-map-and-wand-bearings) |
| Level-up banner and chat line | `client/overlay/LevelUpBanner`, `util/WandProgression`, `data/ElementStyle` | [Progression](reference/progression-and-controls.md) |
| Client copy of synced player data | `client/ClientPlayerData` | [Progression](reference/progression-and-controls.md) |
| Element, level and emblem over a player's name; each element's colour, emblem and name | `client/WizardNameplate`, `mixin/WizardNameplateMixin`, `data/ElementStyle`, `data/EWAttachments`, `tools/prepare_wizard_emblems.py` | [Progression](reference/progression-and-controls.md) |
| Packets and state sync | `network/ModNetworking` | [Progression](reference/progression-and-controls.md#implementation-boundaries) |
| Party search, invitations, quick accept, membership and ally protection | `client/screen/PartyPage`, `client/screen/PartyInvites`, `client/WandControls`, `network/PartyPackets`, `party/PartyManager`, `PartyStore`, `WandAllies`, `WandExplosionBehavior`, `command/PartyCommands` | [Progression](reference/progression-and-controls.md#parties) |
| Boss entrance reservations and where the party stands on arrival and return | `party/BossAdmission`, `party/PartyLine`, `crypt/HollowCryptManager`, `hall/PyreGate`, `hall/PyreHallManager`, `summit/StormAerie`, `summit/StormSummit`, `arena/GuardianArenaManager` | [Progression](reference/progression-and-controls.md#parties) |
| 3D wand model, elemental core palettes and motes inside the glass | `client/wand/WandMesh`, `WandRenderer`, `WandItemModel`, `art/wand/design.json`, `tools/prepare_wand_assets.py` | [Wand rendering](reference/wand-rendering.md) |
| Temporary blocks, chunk ownership and restart recovery | `util/TemporaryBlockManager`, `util/TemporaryTerrain`, `mixin/TemporaryTerrainChunkMixin` | [Spells](reference/spells.md#shared-rules) |
| Cast effects from the wand tip; first-person fade | `util/SpellCastVisuals`, `client/renderer/SpellViewClearance` | [Spells](reference/spells.md#shared-rules) |
| Aim raycasts, beam particles, and boss-realm terrain checks shared by spells | `util/WandUtils` | [Spells](reference/spells.md#shared-rules) |
| Spell regeneration, burn damage credit, fire from wand explosions | `util/SpellBuffs`, `mixin/SpellRegenerationMixin`, `mixin/SpellBurnDamageMixin`, `mixin/WandExplosionFireMixin` | [Spells](reference/spells.md#shared-rules) |
| Particle types and their factories | `registry/ModParticles`, `client/particle/ModParticleFactories`, `ElementalBillboardParticle`, `ElementalParticleFactory` and one factory class per element | [Art](reference/art-and-assets.md) |
| Retiring the old guide books from inventories | `util/WandGuide` | [Progression](reference/progression-and-controls.md) |
| Borrowed equipment and wands kept on death | `ElementalWandsMod`, `util/EquipmentReceipt`, `mixin/PlayerEntityMixin`, `mixin/BossRealmDeathMixin`, `data/EWAttachments` | [Spells](reference/spells.md#shared-rules) |
| Sound events, recordings, warning ranges and cinematic playback | `registry/ModSounds`, `art/sound/`, `tools/build_sounds.py`, `tools/sound/foley.py`, `client/IntroSoundPlayer`, `client/IntroScores`, `tools/audio_client_smoke.init.gradle`, `client/AudioClientSmoke`, `client/screen/WandButtonAudioCheck`, `client/IntroAudioProbe`, `client/SpellAudioProbe`, `client/FirstWizardAudioProbe`, `tools/sound/preview_scenes.py` | [Sound](reference/sound.md) |
| Registration | `registry/ModItems`, `ModBlocks`, `ModSpellBlocks`, `ModEntities`, `ModParticles` | — |

## Spells

A slot press reaches `util/WandLoadouts` first. It sends some spells straight to their
manager and the rest to the element's handler in `item/`, which also holds that element's
basic cooldowns and cast gating. If a change to a spell's cooldown or cast conditions is
not in its manager, look in the handler and in `util/WandLoadouts`.

### Fire

| Spell | Owners | Reference |
| --- | --- | --- |
| Fireball (inferno_wave) | `item/FireAbilityHandler`, `entity/InfernoWaveEntity`, `block/InfernoFlameBlock`, `client/blockfire/InfernoFx` | [Spells](reference/spells.md#fire) |
| Dragon's Pyre (dragons_pyre) | `item/FireAbilityHandler`, `util/PyreWaveRules` (the ground path, shared with the client), `entity/PyreFrontEntity`, `block/PyreFlameBlock`, `block/PyreCoalsBlock`, `client/blockfire/PyreFx` | [Spells](reference/spells.md#fire) |
| Meteor | `util/MeteorManager`, `client/renderer/FireMeteorRenderer`, `client/blockfire/MeteorFx` | [Spells](reference/spells.md#fire) |
| Flamethrower (channel, damage ramp, heat and overheat) | `util/FireBuildManager`, `FireBuildRules`, `util/WandLoadouts`, `item/FireAbilityHandler`, `util/FireTricks`, `client/blockfire/FlameFx` | [Spells](reference/spells.md#fire) |
| Fire Leap (fire_hop) | `util/FireLeapManager`, `FireLeapRules`, `client/WandControls`, `client/FireLeapClient`, `client/FireLeapPreview`, `mixin/FireLeapTerrainMixin`, `mixin/FireLeapFallMixin`, `mixin/FireLeapMotionMixin`, `client/blockfire/LeapFx` | [Spells](reference/spells.md#fire) |
| Flashover (sticky magma rocks and detonation sequences) | `util/FlashoverManager`, `FlashoverRules`, `entity/FlashoverEmberEntity`, `client/blockfire/EmberFx` | [Spells](reference/spells.md#fire) |
| Forge Breath (Flamethrower interaction) | `util/FireBuildManager`, `util/ForgeBreath`, `mixin/ForgeDropAccessor` | [Spells](reference/spells.md#fire) |
| Powder Trail | `util/FireTricks`, `util/PowderTrail`, `client/blockfire/FireTrickFx`, `util/BlockFireEvents`, `util/PowderTnt`, `util/FlashoverManager`, `mixin/PowderTntMixin`, `mixin/PowderChainMixin` | [Spells](reference/spells.md#fire) |
| Hot Potato (corkscrew throw, distance-based passes, interception and first-person catch) | `util/FireTricks`, `util/HotPotato`, `util/TrickCombat`, `entity/HotPotatoEntity`, `client/blockfire/HotPotatoFx`, `client/blockfire/BlockFireMesh`, `client/blockfire/InfernoFx`, `item/FireAbilityHandler` | [Spells](reference/spells.md#fire) |
| Block-fire visuals shared by all Fire spells | `client/blockfire/BlockFireEffects`, `BlockFireKit`, `BlockFireMesh`, `util/BlockFireEvents`; study in `art/fire/blockfire/` | [Spells](reference/spells.md#fire), [Art](reference/art-and-assets.md) |

### Wind

| Spell | Owners | Reference |
| --- | --- | --- |
| Sky Shear (range and movement bonus) | `item/WindAbilityHandler`, `util/UpdraftManager`, `entity/VacuumBladeEntity`, `entity/WindFanRules`, `client/blockwind/ShearFx` | [Spells](reference/spells.md#wind) |
| Waylay Dash | `item/WindAbilityHandler`, `util/UpdraftManager`, `client/blockwind/DashFx` | [Spells](reference/spells.md#wind) |
| Zephyr Strike | `item/WindAbilityHandler`, `util/ZephyrStrikeManager`, `item/ZephyrWingsItem`, `mixin/ScreenHandlerMixin` (keeps the borrowed wings out of chests), `client/blockwind/ZephyrFx` | [Spells](reference/spells.md#wind) |
| Gale Daggers | `item/WindAbilityHandler`, `util/GaleDaggers`, `entity/GaleDaggerEntity`, `util/SpellCombat`, `client/renderer/GaleDaggerRenderer`, `client/blockwind/DaggerFx` | [Spells](reference/spells.md#wind) |
| Updraft | `util/UpdraftManager`, `mixin/UpdraftFallMixin`, `util/LaunchLiftoff`, `mixin/LaunchLiftoffMixin`, `client/blockwind/UpdraftFx` | [Spells](reference/spells.md#wind) |
| Orbiting Blades | `util/WindTricks`, `item/WindAbilityHandler`, `client/blockwind/WindTrickFx`, `util/BlockWindEvents` | [Spells](reference/spells.md#wind) |
| Boomerang Blade | `util/WindTricks`, `client/blockwind/WindTrickFx` | [Spells](reference/spells.md#wind) |
| Cloud Nine | `util/WindTricks`, `util/CloudNine`, `block/CloudNineBlock`, `registry/ModSpellBlocks`, `client/blockwind/WindTrickFx` | [Spells](reference/spells.md#wind) |
| Block-wind visuals shared by all Wind spells | `client/blockwind/BlockWindEffects`, `BlockWindKit`, `BlockWindMesh`, `util/BlockWindEvents`; study in `art/wind/blockwind/` | [Spells](reference/spells.md#wind), [Art](reference/art-and-assets.md) |

### Stone

| Spell | Owners | Reference |
| --- | --- | --- |
| Gathered Mass (mass, charge and crack bonus) | `item/StoneAbilityHandler`, `util/StoneClusterManager`, `StoneClusterRules`, `util/FaultlineManager`, `entity/StoneClusterEntity`, `client/renderer/StoneClusterRenderer`, `art/stone/quarry.py` | [Spells](reference/spells.md#stone), [Texture](reference/art-and-assets.md#stone-textures) |
| Stone Wall | `item/StoneAbilityHandler`, `block/StoneWallBlock` | [Spells](reference/spells.md#stone) |
| Titan Dome and its loaned equipment | `item/StoneAbilityHandler`, `util/TitanDomeManager`, `mixin/ScreenHandlerMixin`, `mixin/TitanGearDropMixin` | [Spells](reference/spells.md#stone) |
| Faultline (wave and cracks) | `util/FaultlineManager`, `entity/StoneClusterEntity`, `entity/FaultlineSpikeEntity`, `client/renderer/FaultlineSpikeRenderer` | [Spells](reference/spells.md#stone) |
| Skipping Stone | `util/StoneTricks`, `item/StoneAbilityHandler`, `entity/StoneAspectEntity`, `client/renderer/TechniqueRenderer`, `client/renderer/SpellCuboid` | [Spells](reference/spells.md#stone) |
| Earthdive | `util/StoneTricks`, `entity/StoneAspectEntity`, `client/renderer/TechniqueRenderer`, `client/renderer/SpellCuboid`, `mixin/EarthdiveTargetMixin`, `mixin/EarthdiveProjectileMixin`, `mixin/EarthdiveCameraMixin`, `mixin/EarthdiveDistanceMixin`, `mixin/EarthdiveVisibilityMixin`, `mixin/EarthdiveHandMixin` | [Spells](reference/spells.md#stone) |
| Juggernaut (stone_charge, impact scaling) | `util/StoneChargeManager`, `StoneTechniqueRules`, `mixin/StoneMotionMixin`, `mixin/StoneStaggerMixin`, `mixin/StoneDamageMixin` | [Spells](reference/spells.md#stone) |
| Quarry Stone materials for the player and the First Wizard | `tools/generate_stone_vfx_assets.py`, `tools/prepare_wand_assets.py`, `art/first_wizard/build_stone.py`, `art/stone/quarry.py` | [Art](reference/art-and-assets.md#stone-textures) |

### Nature

| Spell | Owners | Reference |
| --- | --- | --- |
| Seed and the mark it leaves | `item/NatureAbilityHandler`, `entity/SeedProjectileEntity`, `util/NatureCombat`, `client/renderer/NatureSeedRenderer`, `client/SeedMarkClientEffects` | [Spells](reference/spells.md#nature) |
| Thornbite (thorn_lash) | `item/NatureAbilityHandler`, `entity/ThornLashEntity`, `util/ThornLashRules`, `client/renderer/ThornLashRenderer`, `ThornbiteVisual`, `mixin/ThornbiteTrackingMixin` | [Spells](reference/spells.md#nature) |
| Sentry Bloom flowers (tendril_bloom), seed trails, collection and breakage | `item/NatureAbilityHandler`, `util/FlowerTurretManager`, `util/BloomGround`, `util/BossSummons`, `util/WandLoadouts` (routes the break and collect clicks), `entity/SentryBloomEntity`, `entity/SentryBloomPodEntity`, `entity/SeedProjectileEntity`, `block/NatureSeedlingBlock`, `registry/ModSpellBlocks` (the stem block's settings), `client/renderer/SentryBloomRenderer`, `SentryBloomPodRenderer`, `client/blocknature/NatureFx` | [Spells](reference/spells.md#nature) |
| Springbloom | `util/SpringbloomManager`, `util/BloomGround`, `SpringbloomRules`, `SpringbloomFootprint`, `registry/ModSpellBlocks`, `entity/SpringbloomEntity`, `block/SpringbloomBlock`, `mixin/SpringbloomFallMixin`, `mixin/SpringbloomMovementMixin`, `util/LaunchLiftoff`, `mixin/LaunchLiftoffMixin`, `client/renderer/SpringbloomRenderer`, `data/EWAttachments`, `client/blocknature/BlockNatureEffects`, `client/overlay/WandHudOverlay` | [Spells](reference/spells.md#nature) |
| Full Bloom (overgrowth, spell boosts and twin heads) | `item/NatureAbilityHandler`, `util/FullBloomManager`, `util/FlowerTurretManager` | [Spells](reference/spells.md#nature) |
| Shoulder Bloom, wearer, healing and dismissal | `util/NatureTricks`, `util/FlowerTurretManager`, `entity/SentryBloomEntity`, `entity/SeedProjectileEntity`, `client/renderer/SentryBloomRenderer`, `client/blocknature/NatureFx` | [Spells](reference/spells.md#nature) |
| Overripe | `util/NatureTricks`, `util/FlowerTurretManager`, `client/blocknature/NatureFx` | [Spells](reference/spells.md#nature) |
| Vine Swing | `util/NatureTricks`, `util/SpringbloomManager`, `data/EWAttachments`, `client/overlay/WandHudOverlay`, `util/BlockNatureEvents`, `client/blocknature/BlockNatureEffects`, `client/blocknature/NatureFx`, `client/blocknature/BlockNatureKit` | [Spells](reference/spells.md#nature) |
| Block-nature visuals shared by all Nature spells | `client/blocknature/BlockNatureEffects`, `BlockNatureKit`, `BlockNatureMesh`, `NatureFx`, `util/BlockNatureEvents`, `client/renderer/NatureMeshes`; study in `art/nature/blocknature/` | [Spells](reference/spells.md#nature), [Art](reference/art-and-assets.md) |

### Space

| Spell | Owners | Reference |
| --- | --- | --- |
| Singularity Bolt (first-person view, impact and echoes) | `item/SpaceAbilityHandler`, `entity/SingularityBoltEntity`, `client/blockspace/BoltFx` | [Spells](reference/spells.md#space) |
| Blink Rift | `item/SpaceAbilityHandler`, `client/blockspace/BlinkFx` | [Spells](reference/spells.md#space) |
| Astral Double | `util/AstralDoubleManager`, `util/BossSummons`, `entity/AstralOrbEntity`, `entity/AstralDoubleEntity`, `entity/SingularityBoltEntity`, `client/renderer/AstralDoubleRenderer`, `client/blockspace/AstralFx` | [Spells](reference/spells.md#space) |
| Gravity Well | `util/GravityWellManager`, `entity/GravityBombEntity`, `util/SpellCombat`, `client/blockspace/WellFx` | [Spells](reference/spells.md#space) |
| Hollow Purple | `util/HollowPurpleChargeManager`, `entity/HollowPurpleOrbEntity`, `client/blockspace/PurpleFx` | [Spells](reference/spells.md#space) |
| Shell Game (saved as starlings) | `util/Starlings`, `entity/StarlingEntity`, `client/blockspace/StarlingFx`, `client/blockspace/Track`, `util/BossSummons`, `mixin/EarthdiveCameraMixin`, `mixin/EarthdiveDistanceMixin`, `mixin/EarthdiveTargetMixin`, `mixin/EarthdiveProjectileMixin`, `mixin/EarthdiveVisibilityMixin`, `mixin/EarthdiveHandMixin` | [Spells](reference/spells.md#space) |
| Déjà Vu (hourglass, four or six crystals and rewind) | `util/DejaVu`, `entity/TimeCrystalEntity`, `entity/TimeEchoEntity`, `util/SpellCombat`, `client/blockspace/ClockFx`, `client/blockspace/BlockSpaceEffects`, `client/renderer/TimeEchoRenderer`, `util/BlockSpaceEvents` | [Spells](reference/spells.md#space) |
| Void-glass visuals shared by all Space spells | `client/blockspace/BlockSpaceEffects`, `BlockSpaceKit`, `BlockSpaceMesh`, `util/BlockSpaceEvents`; study in `art/space/blockspace/` | [Spells](reference/spells.md#space), [Art](reference/art-and-assets.md) |

## Bosses, mobs and their realms

Shared by every boss: `entity/WandBoss` (how spells treat a boss), `entity/BossFightLog`
(the operator fight log), `entity/BossHealthBar` (health for fighters and fallen spectators),
`entity/BossPartyHealth` (how much health each extra player adds, for every boss; see
[progression](reference/progression-and-controls.md#boss-health-in-a-party)),
`mixin/BossRealmDeathMixin` (nothing drops in a realm), and the
cinematic plumbing: `client/BossIntroCamera`, `client/IntroClip`, and the hooks that give a
scene the camera, HUD, input, fog and light, `mixin/IntroCameraMixin`, `IntroGameRendererMixin`,
`IntroHudMixin`, `IntroOptionsMixin`, `IntroInputMixin`, `IntroLookMixin`, `IntroFogMixin`, `IntroLightmapMixin`.

### Fractured Guardian (Stone)

| Feature | Owners | Reference |
| --- | --- | --- |
| Fight loop and state | `entity/FracturedGuardianEntity`, `entity/GuardianBossCombat`, `util/BossSummons` | [Guardian combat](reference/guardian-combat.md) |
| The chooser, strings, tuning and rules | `entity/GuardianCombatRules`, `GuardianPhaseRules`, `GuardianShellRules` | [Guardian combat](reference/guardian-combat.md#how-it-chooses); why, in the [design notes](design/guardian.md) |
| Airburst (cast and co-op back stones) | `entity/GuardianAirburstRules`, `GuardianFanRules`, `GuardianVolleyRules`, `GuardianRockEntity`, `client/renderer/GuardianFanVisual` | [Guardian combat](reference/guardian-combat.md#the-slam-the-leap-and-the-airburst) |
| Sweep, shield blocks and Scar (spike walls) | `entity/GuardianSweepRules`, `GuardianBossCombat`, `FracturedGuardianEntity`, `GuardianScarRules`, `GuardianSpikeEntity`, `client/renderer/GuardianSpikeRenderer` | [Guardian combat](reference/guardian-combat.md#the-sweep-and-the-scar) |
| Beam (rehearsal only), leap, thrown rock, slam fists, ground waves, shields and cover | `entity/GuardianBeamAttack`, `GuardianBeamGeometry`, `GuardianBeamTiming`, `GuardianLeapAttack`, `GuardianLeapRules`, `GuardianRockEntity`, `GuardianThrowSocket`, `FracturedGuardianEntity`, `GuardianBossCombat`, `GuardianWaveSurface`, `GuardianWallImpact`, `mixin/GuardianShieldBreakMixin` (blocked stones break guard) | [Guardian combat](reference/guardian-combat.md) |
| Intro cinematic and sound | `entity/GuardianIntro`, `GuardianIntroTrack`, `GuardianIntroZombieEntity`, `client/GuardianIntroClient`. Cues, zombie echo timing and the thrown half's flyby groan in `art/fractured_guardian/intro/build_intro.py`, shaped-cue playback in `client/IntroSoundPlayer`, zombie takes, stone, fabric, hall acoustics and title music in `tools/sound/quarry.py`, listening mix in `tools/sound/preview_guardian_intro.py` | [Church and arena](reference/church-and-arena.md#the-intro-the-zombie), [Sound](reference/sound.md#cinematic-sound) |
| Core pulse: its timing and pull strength, and the pull as each player's client applies it | `entity/GuardianPulseRules`, `client/GuardianPullClient` | [Guardian combat](reference/guardian-combat.md#the-core-pulse) |
| Model and drawn attacks | `client/model/FracturedGuardianModel`, `client/renderer/FracturedGuardianRenderer`, `GuardianBeamVisual`, `GuardianWaveVisual`, `GuardianFanVisual`, `GuardianLeapVisual`, `GuardianBurnVisual`, `GuardianUnstableVisual`, `GuardianHeldRockLayer`, `GuardianRockRenderer` | [Guardian combat](reference/guardian-combat.md#code-and-art-ownership) |
| Fight admission, wipe, victory, recovery, and keeping players in the fight | `arena/GuardianArenaManager`, `GuardianArenaRules`, `GuardianArenaJournal`, `mixin/GuardianArenaPlayerMixin`, `mixin/GuardianArenaWorldMixin` | [Church and arena](reference/church-and-arena.md) |
| Shattered Nave realm and preparation | `arena/GuardianArenaManager`, `church/GuardianChurchManager`, `arena/ShatteredNave`, `ShatteredNaveShafts`, `client/NaveShaftEffects`, `mixin/NaveFogMixin` (fog here and in the Burned Throne Hall), `command/NaveCommands`; layout `art/guardian_nave/build_layout.py` | [Church and arena](reference/church-and-arena.md#the-shattered-nave) |
| Church placement, courtyard upgrades, portal discovery and entry, loot and explosion protection | `church/GuardianChurchManager`, `GuardianChurchPlacement`, `GuardianChurchTerrain`, `GuardianChurchLocator`, `GuardianChurchLoot`, `GuardianRitualBlock`, `GuardianSocketEntity`, `GuardianSocketBlock`, `GuardianPortalBlock`, `ChurchLayout`, `block/BossPortalBlock`, `client/BossPortalHint`, `mixin/GuardianChurchExplosionMixin`, `mixin/GuardianChurchPistonMixin`, `mixin/GuardianChurchPlacementMixin`; layout `tools/build_guardian_church.py`, doorway `tools/guardian_portal.py` | [Church and arena](reference/church-and-arena.md#discovery-and-ritual) |
| Operator commands and fight log | `command/GuardianCommands`, `entity/GuardianFightLog` | [Guardian combat](reference/guardian-combat.md#rehearsal-and-verification) |
| Art sources and exporter | `art/fractured_guardian/`, `tools/prepare_guardian_assets.py` | [Guardian combat](reference/guardian-combat.md#code-and-art-ownership) |

### The Stone congregation

| Feature | Owners | Reference |
| --- | --- | --- |
| Friendly greeting, shell and chime | `entity/stone/BellbackEntity`, `StoneFactionRules`, `StoneFactionClips`, `client/StoneFactionClient`, `client/renderer/BellbackRenderer` | [Bellback](reference/stone-faction.md#the-bellback) |
| Petrified Parishioner, waking and hunting | `entity/StoneZombieEntity`, `client/renderer/StoneZombieRenderer`, `client/model/StoneZombieModel`, `art/stone_faction/build_art.py` | [Congregation](reference/stone-faction.md#the-petrified-congregation) |
| Bells, church-only Bellbacks, rare wilderness statues and restoration | `entity/stone/StoneFactionContent`, `CrackedBellBlock`, `mixin/BellBlockMixin`, `entity/stone/StoneFactionQuiet`, `world/FactionGrounds`, `church/GuardianChurchLoot` | [Church grounds and bells](reference/stone-faction.md#church-grounds-and-bells) |

### Hollow Necromancer (Nature)

| Feature | Owners | Reference |
| --- | --- | --- |
| Fight loop, state and tuning | `entity/necromancer/NecromancerEntity`, `NecromancerCombat`, `NecromancerRules`, `util/BossSummons` | [Necromancer combat](reference/necromancer-combat.md) |
| The chooser, what it reads, strings and the frenzy | `entity/necromancer/NecromancerRules`, `NecromancerCombat` | [Necromancer combat](reference/necromancer-combat.md#how-it-chooses); why, in the [design notes](design/necromancer.md) |
| His spells' entities, models and renderers | `entity/necromancer/SoulBoltEntity`, `SoulFireballEntity`, `GraspingHandEntity`, `HarvestSoulEntity`; `client/model/SoulBoltModel`, `SoulFireballModel`, `GraspingHandModel`, `HarvestSoulModel`; `client/renderer/SoulBoltRenderer`, `SoulFireballRenderer`, `GraspingHandRenderer`, `HarvestSoulRenderer` | [Necromancer combat](reference/necromancer-combat.md) |
| Siege minions | `entity/necromancer/NecromancerMinion` | [Necromancer combat](reference/necromancer-combat.md#sieges) |
| Intro cinematic | `entity/necromancer/NecromancerIntro`, `IntroSoulEntity`, `IntroZombieEntity`, `client/NecromancerIntroClient`, `client/IntroScores` | [Necromancer combat](reference/necromancer-combat.md#intro-cinematic) |
| Transformation cinematic | `entity/necromancer/NecromancerTransformScene`, `NecromancerTransformTrack`, `TransformSoulEntity`, `client/NecromancerTransformClient`; scene `art/hollow_necromancer/transform/build_scene.py` | [Necromancer combat](reference/necromancer-combat.md#phase-two-the-colossus) |
| Life Drain visuals | `client/NecromancerDrainEffects`, `client/NecromancerDrainSocket`, `client/overlay/NecromancerDrainOverlay` | [Necromancer combat](reference/necromancer-combat.md#art-and-verification) |
| Soul light | `util/SoulGlow`, `block/SoulGlowBlock`, `client/renderer/SoulLightPool`; texture `tools/prepare_soul_light.py` | [Necromancer combat](reference/necromancer-combat.md#soul-light) |
| Model and renderer | `client/model/NecromancerModel`, `client/renderer/NecromancerRenderer` | [Necromancer combat](reference/necromancer-combat.md#art-and-verification) |
| Hollow Crypt realm, fight flow and rewards | `crypt/HollowCryptManager`, `HollowCryptRealm`, `HollowCryptPerches`, `HollowCryptRewards`, `util/SpellBooks` (personal book claims shared with churches); layout `art/hollow_crypt/build_layout.py` | [Church and arena](reference/church-and-arena.md#hollow-crypt-realm) |
| Graveyard and mausoleum entry | `world/HollowGraveyardStructure`, `world/GraveyardBlight`, `crypt/MausoleumArchBlock`, `MausoleumVeilBlock`, `MausoleumWindowBlock`, `MausoleumModel`, `client/BossPortalHint` | [Church and arena](reference/church-and-arena.md#hollow-crypt-realm) |
| Operator commands and fight log | `command/NecromancerCommands`, `command/CryptCommands`, `entity/necromancer/NecromancerFightLog` | [Necromancer combat](reference/necromancer-combat.md#art-and-verification) |
| Art source and exporter | `art/hollow_necromancer/v2/build_art.py` | [Necromancer combat](reference/necromancer-combat.md#art-and-verification) |

### Hollow undead (night mobs and siege waves)

| Feature | Owners | Reference |
| --- | --- | --- |
| Crawler, archer and brute | `entity/undead/HollowUndeadEntity`, `HollowCrawlerEntity`, `HollowArcherEntity`, `HollowBruteEntity` | [Hollow undead](reference/hollow-undead.md) |
| The Mourner, its howl and the horde | `entity/undead/MournerContent`, `MournerEntity`, `MournerRules`, `MournerClips`, `client/MournerClient`, `client/renderer/MournerRenderer`, `client/renderer/HollowJoints`, `client/renderer/FacedCuboid`, `client/renderer/MournerPose`, `art/hollow_necromancer/undead/build_mourner.py` | [Hollow undead](reference/hollow-undead.md#the-mourner) |
| Graveyard spawns and release after victory | `world/FactionGrounds`, `FactionGroundRules`, `crypt/HollowCryptManager` | [Hollow undead](reference/hollow-undead.md#faction-grounds) |
| Night spawning | `entity/undead/HollowUndeadSpawns` | [Hollow undead](reference/hollow-undead.md#spawning-and-daylight) |
| Clip timings (generated) and exporter | `entity/undead/HollowUndeadClips`, `art/hollow_necromancer/undead/build_runtime.py` | [Hollow undead](reference/hollow-undead.md#assets) |
| Crawler, archer and brute renderer | `client/renderer/HollowUndeadRenderer`, `client/renderer/HollowSkeleton`, `client/renderer/HollowArcherItems`, `client/renderer/HollowAttire`, `client/renderer/HollowJoints`, `art/hollow_necromancer/undead/archer.py`, `art/hollow_necromancer/undead/build_hollow_attire.py` | [Hollow undead](reference/hollow-undead.md) |

### Storm Roc (Wind)

| Feature | Owners | Reference |
| --- | --- | --- |
| Fight loop, state, aerial warnings and tuning | `entity/roc/StormRocEntity`, `StormRocCombat`, `StormRocRules`, `util/BossSummons` | [Storm Summit](reference/storm-summit.md#phase-one) |
| What it chooses: brawl attacks, strings, targets and its attacks from the air | `entity/roc/StormRocBrain`; checked by `StormRocBrainContractTest` | [Storm Summit](reference/storm-summit.md#how-it-chooses-in-the-brawl) |
| Fight log for tuning (`/ew summit log on`) | `entity/roc/StormRocFightLog`, `entity/BossFightLog` | [Storm Summit](reference/storm-summit.md#visiting) |
| Poses, hurtboxes, flight path | `entity/roc/StormRocPose`, `RocBodyPartEntity`, `RocApproach` | [Storm Summit](reference/storm-summit.md#phase-one) |
| How tornadoes, lightning, the flyby's line, feathers, air rings and the dive's circle are drawn | `client/renderer/RocEffectRenderer`, `entity/roc/RocEffectEntity` (what the server sends; damage stays in the fight loop); tornado texture `art/roc_effects/build_tornado_texture.py` | [Storm Summit](reference/storm-summit.md#phase-one) |
| Fight roster, spectating and release | `summit/StormRocEncounter` | [Storm Summit](reference/storm-summit.md) |
| Storm Summit realm | `summit/StormSummit`, `StormSummitManager`, `StormSummitLayout` (generated), `SummitRelicBlock`; layout `art/storm_summit/build_layout.py` | [Storm Summit](reference/storm-summit.md#the-realm) |
| Aerie and gong: who is called and which fight slot they get | `summit/StormAerie`, `StormAerieLayout` (generated), `StormGongBlock`, `StormGongBlockEntity`, `world/StormAerieStructure`, `client/renderer/StormGongRenderer`, `client/StormGongClient` (a held click sends no strike); layout `art/storm_aerie/build_layout.py` | [Storm Summit](reference/storm-summit.md#the-aerie) |
| Where called players land on the summit | `summit/StormSummit` (the arrival and the party's line), `summit/StormRocIntro` (carries them up) | [Storm Summit](reference/storm-summit.md#the-realm) |
| Intro cinematic (the snatch), in place of the loading screen | `summit/StormRocIntro`, `StormRocIntroTrack`, `client/StormRocIntroClient`, `client/IntroScores`, `client/StormRocIntroPuppets`, `mixin/StormRocIntroLoadingMixin`, `mixin/StormRocIntroHideMixin`; scene `art/storm_roc/intro/build_intro.py` | [Storm Summit](reference/storm-summit.md) |
| Intro landings, one per element | `client/StormRocLandingEffects` and `client/roclanding/`. Nature's Springbloom and Vine Swing use `NatureLanding`, `LandingMesh`, `client/blocknature/BlockNatureKit` and `BlockNatureMesh`. `art/storm_roc/intro/nature_landing.py` directs the close shot over the wand shoulder, pullback for impact, recovery and Roc landing. `art/storm_roc/intro/install_landings.py` installs each `<element>_landing.py` scene for `client/StormRocIntroPuppets` | [Storm Summit](reference/storm-summit.md) |
| The Roc's model, renderer, crackle and gaze | `client/model/StormRocModel`, `client/renderer/StormRocRenderer`, `StormRocCrackleLayer`, `client/StormRocMotion` | [Storm Summit](reference/storm-summit.md#authoring) |
| Cloud sea and phase-two storm sky and rain | `client/SummitCloudEffects`, `client/SummitStormClient`, `mixin/SummitStormRainMixin`, `mixin/SummitStormWeatherMixin` | [Storm Summit](reference/storm-summit.md#phase-change-and-phase-two) |
| Operator commands | `command/SummitCommands` | [Storm Summit](reference/storm-summit.md#visiting) |
| Art sources and exporters | `art/storm_roc_mod/build_mod.py`, `art/storm_roc/build_runtime.py` | [Storm Summit](reference/storm-summit.md#authoring) |

### Pyre King (Fire)

| Feature | Owners | Reference |
| --- | --- | --- |
| Fight loop and hits | `entity/pyreking/PyreKingCombat`, `PyreKingEntity`, `util/BossSummons` | [Pyre King](reference/pyre-king.md#the-fight) |
| Moves, chooser, tuning, clip tempo | `entity/pyreking/PyreKingRules` | [Pyre King](reference/pyre-king.md#the-fight) |
| Weapon tracks and thrown-sword aim | `entity/pyreking/PyreKingTracks`, `PyreKingAim`, `PyreKingClips` (generated) | [Pyre King](reference/pyre-king.md#ownership) |
| Floor fire, ember volume and Unbound ignitions | `block/PyreKingFireBlock`, `entity/pyreking/PyreKingCombat`, `client/PyreKingFightSmoke` | [Pyre King](reference/pyre-king.md#the-fight) |
| Pyre Brand (the sword in the floor and its fan of fire) | `entity/pyreking/PyreKingRules`, `PyreKingCombat`; the blade's fire `client/renderer/PyreKingEffectsLayer`; clip and moments `art/pyre_king/clips.py`, `art/pyre_king/build_art.py` | [Pyre King](reference/pyre-king.md#the-pyre-brand) |
| Intro cinematic | `entity/pyreking/PyreKingIntro`, `PyreKingIntroTrack`, `client/PyreKingIntroClient`, `PyreKingIntroSounds`; scene `art/pyre_king/intro/build_intro.py`; sound `tools/sound/hearth.py`, `tools/sound/preview_pyre_king_intro.py` | [Pyre King](reference/pyre-king.md#the-intro) |
| Model, recessed eye fire, floating embers, blade fire and chains | `client/model/PyreKingModel`, `client/renderer/PyreKingRenderer`, `PyreKingRenderState`, `PyreKingEffectsLayer`, `client/blockfire/BlockFireKit`, wrist links in `art/pyre_king/rig.py` | [Pyre King](reference/pyre-king.md#ownership) |
| Burned Gate walk-through portal, fight roster, spectating and return | `hall/PyreGate`, `PyreHallManager`, `PyreSealBlock`, `PyreGateVeilBlock`, `PyreGateLayout` (generated), `block/BossPortalBlock`, `client/BossPortalHint`, `world/PyreGateStructure`; layout `art/pyre_gate/build_layout.py` | [Pyre King](reference/pyre-king.md#the-burned-gate) |
| Burned Throne Hall realm and command-started fights | `hall/PyreHall`, `PyreHallManager`, `PyreGate`, `client/PyreSeaHaze`, `mixin/PyreSeaFogColorMixin`, `mixin/NaveFogMixin`, `command/HallCommands`; layout `art/pyre_hall/build_layout.py` | [Pyre King](reference/pyre-king.md#the-burned-throne-hall) |
| Operator commands | `command/PyreKingCommands` | [Pyre King](reference/pyre-king.md#commands) |
| Body, greatsword, arm animation and art exporter | `art/pyre_king/geometry.py`, `art/pyre_king/clips.py`, `art/pyre_king/arm_clearance.json`, `art/pyre_king/build_art.py` | [Pyre King](reference/pyre-king.md#ownership) |

### The First Wizard (final boss) and the End

| Feature | Owners | Reference |
| --- | --- | --- |
| Fight loop, state, moves, chooser and health scaling | `entity/firstwizard/FirstWizardEntity`, `FirstWizardCombat`, `FirstWizardRules`, `Arena`, `entity/BossPartyHealth`, `util/BossSummons` | [First Wizard](reference/first-wizard.md#the-fight) |
| The spell framework: how a boss spell is written and registered | `entity/firstwizard/spell/BossSpell` (the recipe is in its Javadoc), `Cast`, `Casting`, `Lingering`, `Timing`, `GroundZone`, `BossSpells` | [First Wizard](reference/first-wizard.md#the-fight) |
| Fire: Fireball, Meteor | `entity/firstwizard/spell/FireballSpell`, `CastLevitation`, `MeteorSpell`, `client/blockink/FireballFx`, `MeteorFx` | [First Wizard](reference/first-wizard.md#the-fight) |
| Wind: Sky Shear, Waylay Dash | `entity/firstwizard/spell/SkyShearSpell`, `WaylayDashSpell`, `client/blockink/SkyShearFx`, `WaylayDashFx`, `WindInk` | [First Wizard](reference/first-wizard.md#the-fight) |
| Stone Wall and Faultline's tracking cracks, cover, wave and safe landing | `entity/firstwizard/spell/StoneWallSpell`, `FaultlineSpell`, `entity/firstwizard/FirstWizardEffectEntity`, `block/FirstWizardWallBlock`, `client/blockink/StoneFx`, `art/first_wizard/build_stone.py` | [First Wizard](reference/first-wizard.md#the-fight) |
| Nature: Thornbite, Sentry Bloom and its flower | `entity/firstwizard/spell/ThornbiteSpell`, `SentryBloomSpell`, `entity/firstwizard/InkBloomEntity`, `client/blockink/ThornbiteFx`, `SentryBloomFx`, `NatureInk`, `client/renderer/InkBloomRenderer` | [First Wizard](reference/first-wizard.md#the-fight) |
| Space: Blink Rift, Gravity Well | `entity/firstwizard/spell/BlinkRiftSpell`, `GravityWellSpell`, `client/blockink/BlinkRiftFx`, `GravityWellFx` | [First Wizard](reference/first-wizard.md#the-fight) |
| Phase two, pursuit, target switches and follow-ups after Leap and Blink Rift | `entity/firstwizard/FirstWizardRules`, `FirstWizardCombat`, `entity/firstwizard/spell/PhaseChange`, `SlamSpell`, `SweepSpell`, `LeapSpell`, `FlameSpell`, `HollowPurpleSpell`, `Tendrils` | [First Wizard](reference/first-wizard.md#phase-two) |
| The change's cinematic at half health: the arm falling off, the swelling, the bent head, the burst; its camera, watchers and skip | `entity/firstwizard/spell/PhaseChange`, `entity/firstwizard/FirstWizardChangeScene`, `FirstWizardChangeTrack`, `client/FirstWizardChangeClient`, `client/BossIntroCamera`, `mixin/IntroCameraMixin`, `client/blockink/ChangeFx`, `WizardBody`, `client/renderer/FirstWizardRenderer`; script `art/first_wizard/change/build_change.py`; veins layer `art/first_wizard/build_ink.py` | [First Wizard](reference/first-wizard.md#phase-two) |
| Cast poses, three eight-link tentacles, spell grips, braided strikes, recovery and death | `client/blockink/WizardCastPose`, `WizardBody`, `TendrilFx`, `TendrilRest`, `TendrilMoves`, `ElementalGestures`, `TendrilSkin`, `TendrilTrail`, `TendrilRecovery`, `TendrilFall`, `InkMovesFx`, `FlameFx`, `HollowPurpleFx`, `client/renderer/FirstWizardRenderer`; wound layers `art/first_wizard/build_ink.py` | [First Wizard](reference/first-wizard.md#phase-two) |
| Dragon's breath from the flame's cloud | `entity/firstwizard/spell/FlameSpell`, `mixin/InkBreathBottleMixin` | [First Wizard](reference/first-wizard.md#phase-two) |
| What the server sends for clients to draw | `entity/firstwizard/FirstWizardEffectEntity`, `client/blockink/InkDrawers` (one drawer per effect kind), `InkDrawer` | [First Wizard](reference/first-wizard.md#the-fight) |
| The copy's look: the plain skin and the ink motes round it | `client/renderer/FirstWizardRenderer`, `client/blockink/CopyFx` | [First Wizard](reference/first-wizard.md#the-fight) |
| GREED on the card, boss bar and in chat, the glitched nameplate and close-range element tell | `entity/firstwizard/GreedName`, `client/GreedTitle`, `client/GreedNameplate`, `client/renderer/FirstWizardRenderer`, `client/FirstWizardIntroClient`, `entity/firstwizard/FirstWizardCombat` (the bar) | [First Wizard](reference/first-wizard.md#its-name-and-nameplate) |
| Boss spell materials, ink splashes, pools and dash wake | `client/blockink/InkEffects`, `InkFrame`, `AtlasMesh`, `InkKit`, `InkFloor`, `SkyMesh`; source `art/first_wizard/materials/source.png`, exporters `art/first_wizard/build_materials.py`, `art/first_wizard/build_ink.py`, `art/first_wizard/build_stone.py`, `art/first_wizard/intro/build_sky.py` | [First Wizard](reference/first-wizard.md#the-fight), [Art](reference/art-and-assets.md) |
| No dragon fight; the End's spikes, crystals and purple flashes removed | `end/EndTakeover`, `mixin/EndDragonFightMixin`, `mixin/EndLightFlashMixin` | [First Wizard](reference/first-wizard.md#the-end) |
| The arena on the main island: geometry, laying out, protection, way home and gateways | `end/EndArena`, `EndArenaManager`, `mixin/EndArenaExplosionMixin`, `mixin/EndArenaSpawnMixin`; layout `art/end_island/build_layout.py` | [First Wizard](reference/first-wizard.md#the-end) |
| Portal rules: the shard key, arrival, the stronghold shortcut, ways back | `end/EndGate`, `EndPortalTravel`, `mixin/EndPortalArrivalMixin` | [First Wizard](reference/first-wizard.md#the-end) |
| Encounter roster, fallen spectators, wipe, victory and recovery | `end/EndEncounter`, `EndArenaManager`, `end/EndFighter` (what it needs from the boss) | [First Wizard](reference/first-wizard.md#the-end) |
| GREED's two intros, the watchers, skip, playback, lighting and camera | `end/EndIntro`, `EndIntroTrack`, `EndSky`, `client/FirstWizardIntroClient`, `FirstWizardIntroClock`, `GreedTitle`, `BossIntroCamera`, `IntroScores`, `IntroSoundPlayer`, `mixin/IntroLightmapMixin`. Camera and actor track in `art/first_wizard/intro/build_intro.py`, scores in `tools/sound/midnight.py` | [First Wizard](reference/first-wizard.md#the-intro), [Testing](reference/testing.md#first-wizard-captures) |
| The living sky, dragon duel, stolen breath and copy forming | `client/FirstWizardIntroDragon`, `IntroDragonPose`, `mixin/IntroDragonPoseMixin`, `client/blockink/EndSkyFx`, `GreedSky`, `GreedSkyMotion`, `SkyLash`, `DragonWound`, `DragonDuel`, `DragonLight`, `SkyMesh`, `StolenBreath`, `SkyPour`, `CopyBirth`, `CopyForming`, `client/renderer/FirstWizardRenderer`. Sky material in `art/first_wizard/intro/build_sky.py` | [First Wizard](reference/first-wizard.md#the-intro) |
| Operator commands | `command/FirstWizardCommands`, `command/EndCommands` | [First Wizard](reference/first-wizard.md) |

### Greed on ordinary mobs

| Feature | Owners | Reference |
| --- | --- | --- |
| Greed on ordinary mobs: its levels, who catches it, the charge and bite on contact, hoards and drops | `greed/GreedContent` (the saved level), `GreedRules` (every chance and number), `GreedSpread`, `GreedMobs`, `GreedGoals`, `GreedHoard`, `GreedQuirks`; `mixin/GreedSpawnMixin`, `mixin/GreedGoalsAccessor` | [Greed](reference/greed.md) |
| Greed on a mob’s skin, raised growths, tentacles and the head opening on the run | `mixin/GreedRenderStateMixin`, `mixin/GreedHeadMixin`, `client/GreedClient`, `GreedHead`, `GreedInk`, `GreedPixels` | [Greed](reference/greed.md#the-look) |
| Greed's operator command and checks | `command/GreedCommands`; `greed/GreedContractTest` and the hosted `greed/GreedSmoke` (test sources) | [Greed](reference/greed.md#operator-commands) |

### Encounters between bosses

| Feature | Owners | Reference |
| --- | --- | --- |
| Burned Court, Gate patrols, gold and coffer slam | `entity/cinder/CinderContent`, `TitheCollectorEntity`, `TitheRules`, `TitheCollectorClips`, `world/FactionGrounds`, `client/WandControls` | [Burned Court](reference/burned-court.md) |
| Wild-magic spring, bonus charge, crystals and oddities | `spring/SpringContent`, `SpringLocations`, `SpringRules`, `SpringWellheadBlock`, `SpringWellheadEntity`, `SpringClusterBlock`, `item/AbstractWandItem`, `client/SpringClient`, `SpringOddityRenderer` | [Springs](reference/wild-springs.md) |
| Counting house, four payments, live rebuild, music and keeper | `counting/CountingHouseContent`, `CountingHouseLayout`, `CountingHouseManager`, `CountingHouseRules`, `CountingScale`, `CountingLedger`, `CountingKeeper`, `CountingHouseScene`, `client/CountingHouseClient`, `client/BossIntroCamera`, `tools/sound/counting_house.py` | [Counting house](reference/counting-house.md) |
| Private ink figure, late player double and gaze while walking to cover | `watcher/WatcherContent`, `WatcherRules`, `WatcherSpots`, `WatcherPayload`, `client/WatcherClient`, `client/watcher/InkWatchers`, `WatcherFigure`, `WatcherRetreat`, `InkCopyQueue` | [Ink watchers](reference/ink-watchers.md) |

## World generation

| Feature | Owners | Reference |
| --- | --- | --- |
| Structure registration | `world/ModWorldGen` | [Church and arena](reference/church-and-arena.md) |
| Spring and counting house placement and arrival | `spring/WildSpringStructure`, `counting/CountingHouseStructure`, `world/StructureArrival`, `world/LandmarkEntrances` | [Springs](reference/wild-springs.md) and [counting houses](reference/counting-house.md) |
| Vanilla locate results and teleport destinations | `mixin/LocateArrivalMixin`, `world/StructureArrival`, `world/HollowGraveyardStructure`, `world/StormAerieStructure`, `world/PyreGateStructure`, `church/ChurchLayout` | [Church and arena](reference/church-and-arena.md#discovery-and-ritual) |

## Tests and checks

| What | Where | Reference |
| --- | --- | --- |
| Contract checks run by the build | `GuardianBeamContractTest`, `NecromancerContractTest`, `PyreKingContractTest`, `FirstWizardContractTest`, `PartyStoreTest`, `StormRocGazeContractTest`, `StormRocBrainContractTest`, `GreedContractTest`, `StoneFactionContractTest`, `TitheCollectorContractTest`, `WildSpringContractTest`, `CountingHouseContract`, `ShardContractTest`, `VanillaSpellReactionsContractTest`, `WatcherContractTest`, wired in `build.gradle` | [Testing](reference/testing.md) |
| Server and client fixtures | Helper classes under `src/guardianTest/java/`; runners in `tools/` named after the area and ending in smoke.init.gradle | [Testing](reference/testing.md#selecting-a-fixture) |
| Asset and export checks | `tools/check_assets.py` | [Art](reference/art-and-assets.md) |
| This index and the docs' links | `gradle/docs-check.gradle` | [Documentation rules](README.md) |

## Retired code still in the source

The current wand kits do not summon or cast these.

| What | Files | Note |
| --- | --- | --- |
| Overgrowth oak, Nature's former ultimate | `util/OvergrowthManager`, `OvergrowthThrowRules`, `NatureTreeLayout`, `entity/OvergrowthSeedEntity`, `entity/AwakenedTreeEntity`, `block/NatureOakBlock`, `NatureOakLogBlock`, `NatureOakTrunkBlock`, `NatureGrowthBlock` | Kept at the developer's request for possible later use |
| Entangle vines and root knots | `util/EntangleTracker`, `client/EntangleClientEffects`, `client/overlay/EntangleHudOverlay`, `block/NatureRootKnotBlock` | No spell applies them; see [status](STATUS.md) |
