# Elemental Wands

A Fabric mod for Minecraft **1.21.10** built around elemental combat, learnable
spells, and customizable wand loadouts. Choose **Fire, Wind, Stone, Nature, or
Space**, unlock abilities, and arrange them across five spell slots.

The **Wizard's Wand** changes with your active affinity, including its animated
3D elemental core. Each element keeps its own learned spells, loadout, Flux, and
level progress when you switch affinities.

**Current version:** `2.2.0`

## Getting started

1. Press **H** or run **`/ew hub`** to open the wand hub.
2. Choose an elemental affinity. The server grants your first wand. If your
   inventory is full, free a slot and it will arrive automatically.
3. Use your starting Basic spell, earn elemental Flux through combat, and unlock
   more spells in the store.
4. Equip your learned spells in the hub and arrange your loadout to suit your playstyle.

The hub includes a Guide, Store, Loadout, Map and Controls. Press **M** to
open the Map and choose **Show directions** to follow the wand trail.
Change your affinity, buy spells and edit your loadout outside combat and
the arena.

## Five slots for every element

Each elemental loadout has **five freely assignable slots**. Any learned spell
from that element can occupy any slot, including ultimates. A spell can appear
only once in a loadout; unused slots may remain empty.

Basic, Technique, and Ultimate describe spell categories in the store. Any
category can go in any slot. Fire, Wind and Nature each offer eight spells,
Stone and Space each offer seven.

New purchases fill available empty slots without replacing your selected spells.
Switching elements restores that element's saved loadout. Moving a spell between
slots does not reset its cooldown or ultimate charge.

### Default controls

Change spell bindings in the hub's Controls page. The hub and map keys are
in Minecraft's key bindings under Elemental Wands. Saved bindings may differ.

| Action | Default input |
| --- | --- |
| Cast slot 1 | Left mouse button |
| Cast slot 2 | Right mouse button |
| Cast slot 3 | X |
| Cast slot 4 | Z |
| Cast slot 5 | V |
| Spell alternate, such as detonating Flashover embers | R |
| Open wand hub | H or `/ew hub` |
| Open or close the field map | M |
| Use a reachable block or interactable creature | Sneak + Use (right mouse by default) |

Sneak + Use still casts when aimed into open space or at a combat target.

Some spells use held inputs: hold Flamethrower to channel it, or hold Fire Leap
to aim and release to leap. The HUD beside the hotbar shows your equipped spells
and their readiness; empty slots are hidden. Use **Controls > Move HUD** to
reposition it.

## Spell catalog

Unlock spells to build your own combination. Ultimates use a shared charge
reservoir and require full charge to cast.

| Element | Basic spells | Techniques | Ultimate |
| --- | --- | --- | --- |
| Fire | Fireball, Flamethrower | Dragon's Pyre, Fire Leap, Flashover, Powder Trail, Hot Potato | Meteor |
| Wind | Sky Shear | Waylay Dash, Gale Daggers, Updraft, Orbiting Blades, Boomerang Blade, Cloud Nine | Zephyr Strike |
| Stone | Gathered Mass | Stone Wall, Faultline, Juggernaut, Skipping Stone, Earthdive | Titan Dome |
| Nature | Seed, Thornbite | Sentry Bloom, Springbloom, Shoulder Bloom, Overripe, Vine Swing | Full Bloom |
| Space | Singularity Bolt | Blink Rift, Astral Double, Gravity Well, Shell Game, Déjà Vu | Hollow Purple |

### Fire

Launch a **Fireball** or channel **Flamethrower**, managing its heat as
damage builds. **Dragon's Pyre** sends a ground-following wall of fire.
**Fire Leap** lets you aim a leap and land with a shockwave, while **Flashover**
plants sticky embers on enemies or surfaces for alternate-input detonation.
**Meteor** calls down a huge burning impact.
Run a **Powder Trail** past Flashover embers and light it behind you. Bat a
returning **Hot Potato** with Fireball. Flamethrower's **Forge Breath** cooks
food, smelts ore and lights campfires.

### Wind

**Sky Shear** releases three cutting crescents in a narrow fan up to 20 blocks,
with stronger hits up close. **Waylay Dash**
provides two independently recovering dash charges. **Zephyr Strike** temporarily
grants wings, launches you into the air, and delivers a landing impact.
**Gale Daggers** readies three aimed shots. **Updraft** launches you from the ground
or midair and protects the landing.
Dash into a foe with **Orbiting Blades**, or steer **Boomerang Blade** on its
return. **Cloud Nine** gives everyone a temporary platform in midair.

### Stone

Aim toward nearby ground with **Gathered Mass** to build a stone reserve, then
throw it outward. **Stone Wall** raises cover that can be recast nearby to shatter
forward. **Titan Dome** creates a temporary stone enclosure with its own combat
and equipment effects.
**Faultline** sends a wave of spikes that launches enemies. Hold **Juggernaut** to
build speed for a charge or a running leap.
Bank **Skipping Stone** off your own wall for extra damage. **Earthdive**
switches to a rear view while you steer the mound. Jump to burst out and return to your usual view.

### Nature

**Seed** strikes an enemy and turns your flowers on it; **Thornbite** bites one
enemy, does the same and restores health from the damage dealt. **Sentry Bloom**
plants a flower that turns to face your marked enemy, or the nearest monster,
spits seeds at it and stores healing as they land. **Springbloom** throws a jump pad.
Carry **Shoulder Bloom** on yourself or an ally. Recast to heal the wearer or
use **Overripe** to spend the healing on thorns. **Vine Swing** grabs a block
or pulls a sneaking party member to safety.
**Full Bloom** sends out a wave of petals: you and nearby allies regenerate and gain a
shield, your spells quicken and each of your flowers grows a second head.

### Space

**Singularity Bolt** launches a black star with limited aim assistance.
**Blink Rift** teleports you a short distance along your aim.
**Astral Double** creates a copy that echoes your shots and can swap places with you.
**Shell Game** hides you among four sparkling white stars. Steer with normal movement and recast to burst out.
**Déjà Vu** sets a diamond trap between four purple crystals. Mix spells to build fractures, then recast to rewind caught foes and shatter their marks.
**Gravity Well** pulls enemies together and can be collapsed early for damage.
**Hollow Purple** commits you to a charged release: you can keep aiming while
charging, but cannot move or use other items.

See the [spell reference](docs/reference/spells.md) for detailed behavior and
implementation owners.

## Progression and parties

- **Flux** — Each element has its own spendable currency. Its starting Basic is
  free; additional Basics and Techniques cost 500 Flux, and ultimates cost 1,500.
- **Spell books** — Books grant credits for a free eligible spell choice. The store uses
  eligible credits before spending Flux.
- **Element levels** — Level progress is separate from Flux and vanilla XP. Levels 1–6 increase spell
  damage by 10% per level above level 1.
- **Wand trail** — Follow the map to a ruined church, a graveyard, a mountain
  aerie and the Burned Gate in the Nether. Each has a boss encounter. The
  End has its own final encounter.
- **Parties** — Use `/party` or `/ew party` to group up. Allied protection applies
  to harmful wand effects.

For more, see [progression and controls](docs/reference/progression-and-controls.md)
and [churches and arenas](docs/reference/church-and-arena.md).

## Requirements and installation

- Minecraft `1.21.10`
- Fabric Loader `0.17.2` or newer
- Fabric API for Minecraft `1.21.10` (built against `0.138.4+1.21.10`)
- Java `21`

Place `elementalwands-2.2.0.jar` and the compatible Fabric API JAR in your
Minecraft instance's `mods` folder. Launcher-managed profiles may use their own
instance folder. GeckoLib is bundled with the mod.

## Development

Run the Gradle wrapper from the project root with Java 17 or newer on your path
or in `JAVA_HOME`. The wrapper selects a **JDK 21** for Loom and compilation,
and downloads one on first use if needed. First-time provisioning requires internet access.

```sh
./gradlew build
./gradlew runClient
```

The installable build is `build/libs/elementalwands-2.2.0.jar`.
Dependency and release versions are maintained in `gradle.properties` and
`build.gradle`.

Start with [AGENTS.md](AGENTS.md) for repository working rules, required checks, and
local installation guidance. It links to the [feature index](docs/INDEX.md), the
current system references, [outstanding work](docs/STATUS.md), and
[release summaries](docs/releases/README.md). For art changes, [find the live
asset](docs/reference/art-and-assets.md#find-the-live-asset) before using a
workshop example.

## License

MIT — see [LICENSE](LICENSE).
