# Roadmap

Long-term direction, first set September 30, 2026. This page describes plans, not
current behavior. See the [references](../AGENTS.md#where-to-read-next) for what the mod
does today and [status](STATUS.md) for open work. Each item is marked **decided**,
**proposed** (suggested, not yet agreed) or **open**.

Keep this page to what is still ahead. Once a boss or system is being built, its design
decisions move to `docs/design/` or its reference, and playtest feedback goes with them.

## Vision

Minecraft survival stays intact. Players still explore, build, settle and fight mobs
in the open world. What the mod adds is an Elden Ring-style layer of objectives:
bosses hidden across the world. Each one moves a light story forward and makes the
player's magic stronger. Beating the final boss is the mod's version of beating the
End, and afterwards players keep living on their SMP as fully powered wizards.

Pillars:

- **The open world stays the game.** Bosses are objectives within survival, not a
  separate mode.
- **Bosses unlock power.** Magical progression runs through boss victories.
- **PvP happens in the real world.** There is no duel mode. Wands are for fighting
  other players the way vanilla weapons are, so SMPs can have factions and wars.
- **Lore is optional.** Players who look find deep lore. Players who only want to
  fight lose nothing.
- **The mod is meant to be public.** The goal is a release on Modrinth.

## Progression: Wand Shards

Boss victories currently advance the [wand trail](reference/progression-and-controls.md#field-map-and-wand-bearings).
Shard rewards and power progression belong to a future session. In the story, a shard
amplifies elemental magic. How players obtain one, whether it is consumed, how it
affects levels or spells, and how the five-shard End key works remain design questions.
The current encounters keep their existing rewards and portal rules.

### Boss order

- **Decided:** any player may attempt any boss, but there is an obvious intended order.
- **Proposed:** power sets the order instead of locked doors. Each boss is tuned for a
  certain number of shards, so an early attempt is possible but hard.
- **Proposed:** each boss entrance states its suggested shard count and how many shards
  the player carries, as a warning rather than a lock.
- **Proposed:** early losses stay cheap. The arenas already keep belongings and reset
  on a wipe.
- **Proposed:** placement reinforces the order. Later bosses live farther away or in
  harsher places (the Nether, the End), so vanilla progression lines up with boss
  progression.

## Boss roster

- **Decided:** five shardbearers, plus a sixth, final boss.
- **Proposed:** each shardbearer holds one element's shard (listed below).
- **Proposed:** each new boss brings its own mob faction that also roams the open
  world, as the Hollow undead do for the Necromancer.

| Shard | Boss | Where | Shards expected | State |
| --- | --- | --- | --- | --- |
| Stone | Fractured Guardian | Ruined churches, Shattered Nave | 0 | Built |
| Nature (life turned to death) | Hollow Necromancer | Graveyards, Hollow Crypt | 1 | Built |
| Wind | Storm Roc | Mountain peaks, a sky realm above the clouds | 2 | Built with its aerie and intro; phase cinematic and death to come |
| Fire | Pyre King | The Nether, behind the Burned Gate | 3 | Built with his hall, gate and intro; death, reward and his own sounds to come |
| Space | New | The deep dark (proposed; the End now belongs to the final boss) | 4 | Open |
| — | Final: the entity born of greed | The End, opened by all five shards | 5 | Being built: the End takeover and both phases; the intro to come. [Design notes](design/first-wizard.md) |

Tuning and playtests still owed for the built bosses are in [status](STATUS.md), not in this table.

Early seeds for the Space boss (none chosen): a creature that exists in two places at
once, or an arena collapsing into a singularity.

### Boss design rules

These come from the Guardian and Necromancer playtests:

- Attacks have a real, readable windup, and landing them hurts. Chip damage means
  nothing against armor and golden apples.
- Use a telegraph → commit → punish structure rather than attacks chosen by cooldowns.
- Traps and zones need a consequence. Players are always moving.
- Summoned waves are separate sections, not mixed into the duel.
- Keep the boss findable. Darkness must not cost readability.
- Every mechanic is solvable solo. A teammate makes it easier but is never required.

### Difficulty and co-op

- **Decided:** bosses are meant to be hard, like Elden Ring. The Guardian, the first wall,
  should take a new duo about ten tries. Retries stay cheap (belongings are kept, the intro can
  be skipped).
- **Decided:** the world's difficulty (Easy / Normal / Hard) is the intensity setting. Normal is
  the intended fight. Easy and Hard change vanilla damage scaling and the boss's pace.
- **Decided:** boss damage is sized against the vanilla armor expected at that point in the
  order. Better armor makes a boss easier, as with the Wither or the dragon. The Guardian is
  tuned against full iron.
- **Decided:** fight length grows with the order. The Guardian aims at about four minutes for a
  winning run; later bosses run longer.
- **Decided:** co-op pressure, not only health, grows with the party: shorter rests, faster
  cooldowns, attacks on the players the boss isn't facing, and targeting that follows threat.
  Pressure stops growing at four players; larger parties add only health.
- **Decided:** a boss's big set piece happens once, at the phase change. The Guardian's
  repeating guard break became its shell bursting open at half health.

### Bosses that are built

The design decisions for a built boss live with that boss, not here:

- Fractured Guardian: [design notes](design/guardian.md) and [Guardian combat](reference/guardian-combat.md).
- Hollow Necromancer: [design notes](design/necromancer.md) and [Necromancer combat](reference/necromancer-combat.md).
- Storm Roc: [design notes](design/storm-roc.md) and [Storm Summit](reference/storm-summit.md).
- Pyre King: [design notes](design/pyre-king.md) and [Pyre King](reference/pyre-king.md).

When a planned boss starts being built, move its section out of this page into
`docs/design/`, and keep only its row in the roster above.

## Hub map page

The playable [field map and wand bearings](reference/progression-and-controls.md#field-map-and-wand-bearings)
lead through the four existing shardbearers. Extending the trail to the Space encounter
and the End depends on their progression design. A walk-through arch at the ruined
church is a future entrance redesign. The current church ritual uses its heart.

## Element crystals

- **Decided:** crystals are found, one-time-use items, like golden apples. Using one
  affects a single spell. This is a new design; the retired crystal ores and
  crafting stay removed.
- **Proposed:** crystals are loot only (structures, boss chests, rare drops). Crystals
  share a cooldown, like ender pearls, so they can't be chained in PvP.
- **Open:** what a crystal does. The options so far:

| Option | Effect | Cost |
| --- | --- | --- |
| Combo spells | Every crystal/wand pairing casts its own hand-made spell (e.g. Fire crystal + Stone wand throws a molten rock in a big arc) | 20–25 new spells |
| Empower | The next non-ultimate spell is twice as strong, with bigger effects | One mechanic, plus visual scaling |
| **Infusion (proposed)** | A crystal of your own element empowers. Another element's crystal adds its trait to your next spell | Six effects |

Proposed infusion traits:

| Crystal | Trait added to the next spell |
| --- | --- |
| Fire | Sets targets alight and leaves burning ground |
| Wind | Heavy knockback, faster travel |
| Stone | Staggering impact |
| Nature | Heals the caster for part of the damage |
| Space | Pulls targets in or casts a second time |

With infusion, a standout pairing can still become a hand-made signature spell later.

## PvP and servers

- **Decided:** PvP is open-world, with no duel mode.
- **Proposed:** add a server config to disable spell block damage or respect land
  claims, so public servers can install the mod.
- **Proposed:** add a separate PvP damage multiplier, so boss tuning and PvP tuning
  don't fight each other.
- **Proposed, later:** grow parties, which already have allied protection, into
  factions with names and colors.

## Lore

Magic was once abundant enough to take physical form. Small elemental shards amplified
the spells and abilities of those who held them. People traded them, hoarded them and
fought for them. When magic began fading, each shardbearer found a different way to
hold on to the power they feared losing. In the player's time, magic is slowly returning.

The Pyre King gathered the little Fire shards across his kingdom into one great shard.
He chose to burn his hall and lose his kingdom before allowing anyone else to take it.
Each other bearer needs its own history. Their origins remain open.

The dark entity in the End is greed made living. Choices like the king's gave it life.
It seeks unfamiliar magic, copies its wielder and takes what it wants. This connects
its interest in the dragon to its decision to wear the player's face. A former mage's
connection to it is an open possibility. “First Wizard” remains the current in-game name.

Players should be able to infer this history from buildings, objects and behavior.
The main journey is readable without a lore book or a story explanation during an intro.

## Public release

- **Decided:** publish on Modrinth, or a similar platform, once the mod is at a good
  point.
- **Proposed:** release a public beta early, after the core loop is in place, rather
  than waiting for the final boss.
- Before release:
  - Players must install the exact GeckoLib alpha the mod requires.
  - Write the mod page and choose the public version numbering (local builds are 2.2.0).
  - Add server config (see above) and check dedicated-server behavior.
  - Keep developer commands operator-only.
  - Test performance on weaker machines.

## Phases

| Phase | Goal |
| --- | --- |
| 0 | Clear the playtest backlog in [status](STATUS.md) with a long co-op and PvP session |
| 1 | Core loop: shards, power cap and final-boss gate; future shard rewards, entrance guidance and server configuration |
| 2 | Public beta |
| 3–5 | Finish the Wind and Fire bosses (deaths, rewards, factions) and build the Space boss with its faction. Crystals can land once the core loop exists |
| 6 | Final boss, then the 1.0 release |

## Open questions

- A boss concept for the Space slot.
- Whether one element per shardbearer is the right frame.
- What crystals do.
- The exact level cap per shard.
- How faction mobs are split between boss waves and the open world for each new boss.
