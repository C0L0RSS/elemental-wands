# Progression and controls

Current code map reviewed September 17, 2026. Java paths below are relative to
`src/main/java/com/anton/elementalwands/`.

## Player behavior

H or `/ew hub` opens the native parchment hub. A new player chooses an affinity
there and receives one starter wand. A later affinity choice can deliver a pending
first grant if the inventory was full. Storing a wand in a chest and switching
elements cannot produce another. Each element keeps its own Flux, learned spells,
loadout, and element XP. Switching or resetting affinity preserves that progress.
The short Getting Started guide covers the basics; old generated lore books are
retired by exact title/author, without removing ordinary player books.

Loadouts have five free numbered slots. Any owned spell, including an ultimate,
can occupy any slot; the same spell cannot occupy two slots. Categories remain
store metadata, pricing, and spell-book eligibility, not slot restrictions.
Select an equipped spell and its slot in the hub to clear the slot. The gap
survives reopening the hub, switching elements and reconnecting. A newly learned
spell fills the first available gap. Five is
the minimum development target per element, not a cap on the learnable catalog.

Default slot inputs are left mouse, right mouse, X, Z, V; Spell alternate is R.
An empty slot passes its input to Minecraft unless it targets one of the
close-range wand interactions below or releases prepared Gale Daggers.
The alternate binding passes through when Flashover is unequipped.
Bindings are editable in Controls and saved in
`config/elementalwands-controls.properties`. Existing saved bindings can differ.
Sneak + Use aimed at a block within reach performs ordinary block interaction (doors,
chests, ritual sockets, the gong, the seal) and casts nothing. Grass, flowers and fire,
which have no collision, count only with solid ground behind them in reach and no mob in
front of that ground, so they do not stop a cast at a mob among them; gates, signs,
buttons and berry bushes always count. The same goes to vanilla for a villager, a horse,
donkey, llama or camel, a tamed pet, a boat or minecart and an item frame or painting.
Aimed at anything else, including a mob or a boss within reach, the press reaches the
wand slot on that key (slot 2 on right mouse by default) and casts, so with a wand in
the main hand an off-hand shield or food is used only where the press goes to vanilla.
`WandControls` follows the player's own Sneak and Use bindings, toggled Sneak included.
Slot 1 also handles
close aimed Flashover disarming and Springbloom breaking, and a fresh slot-1 press
breaks a Sentry Bloom aimed at from within three blocks. A fresh slot-2 press aimed
at the player's own Sentry Bloom from that close collects its banked health and
casts nothing. While
Gale Daggers is prepared, a fresh slot-1 press releases its volley instead. Holding
that click does not also repeat Sky Shear. Updraft also requires a fresh press.
Gravity Well requires fresh presses to throw and collapse early. Astral Double
uses a fresh press to toss its orb and another fresh press to teleport to and
consume the formed double.

The HUD sits beside the hotbar, shows owned equipped spells without key labels,
and hides empty slots. It stays up whenever a wand is anywhere in the inventory,
held or not, and reads the player's synchronized cooldowns. The hub marks Basic, Technique, and Ultimate spells with
distinct colors in the spell list, selected details, and equipped slots.
Controls > Move HUD permits dragging or arrow nudging;
`config/elementalwands-hud.properties` stores the position.

Purchases spend elemental Flux, not vanilla XP levels. Default Basics are free;
additional Basics and Techniques cost 500 Flux, ultimates 1,500. Spell books grant
credits for a free choice: Basic, Basic/Technique, or any category. The store uses
the lowest eligible credit before Flux. Credits and church claim receipts survive
death. A Guardian reward book is claimed once per eligible player/site, with
inventory space required before recording the claim.

Element XP is separate from spendable Flux and vanilla experience. Levels 1–6
increase spell damage by 10% per level above 1. `ElementLevels` owns thresholds;
`SpellCombat` awards XP from actual health damage/healing with target weighting.
Do not replace this with nominal damage accounting or credit a different element
when a delayed spell lands after an affinity change.

Loadout edits, purchases, and normal affinity changes require being outside
combat and the arena; casting/damage applies a ten-second combat lock. Hollow
Purple commitment also prevents editing. Admin unlock commands require operator
permission and must remain separate from normal progression.

## Implementation boundaries

| Owner | Responsibility |
| --- | --- |
| `data/WandSpells` | Stable IDs, catalog, categories, prices, five-slot normalization |
| `data/EWAttachments`, `data/ElementProgress` | Persisted per-player state and death copying |
| `util/WandProgression`, `util/SpellBooks`, `data/ElementLevels` | Purchases, legacy migration, credits, levels |
| `util/WandLoadouts` | Server validation, combat lock, equipment and cast dispatch |
| `client/WandControls`, input mixins | Bindings, held input, release/cancellation |
| `client/screen/WandHubScreen`, `client/overlay/WandHudOverlay` | Presentation of synchronized state |
| `network/ModNetworking` | Bounded requests and authoritative state sync |

`CastSlotPayload` sends a slot index and whether the input is a fresh press or
a held repeat, not a client-authorized spell. The server
resolves the actual loadout and validates life, held item, ownership, affinity,
arena rules, and committed actions. Fire Leap uses its dedicated aimed-release
request. Aimed releases, held channels and Flashover detonation all check
the server's boss cinematic lock.
`HubActionPayload` includes expected affinity to reject stale-screen purchases.
Call `ModNetworking.syncPlayerData(player)` after progression/loadout changes.

Spell cooldowns, Basic recovery, the global tap and Waylay Dash recharge belong
to the player and survive death, reconnecting and switching wands. When loading
old saves, the server imports active timers from carried wands. The
`AbstractWandItem.beginCast`/`endCast` context preserves identity through handlers
that dispatch by ability category. Keep the six-tick global tap and ten-tick
shared Basic recovery as well as individual timers. Entangle slows recovery.
Gale Daggers also persists its last launch on the player, with synchronized
remaining recovery and a transient prepared count for input/HUD feedback.
Updraft likewise persists and synchronizes its last cast on the player.
Swapping slots does not erase cooldowns or the shared 100-point ultimate reservoir.
`SpellCombat` measures the health a rewarded hit removes after mitigation.
A fully absorbed or rejected hit earns no Flux or hit-based ultimate charge.
Delayed damage credits its source element. Nature has explicit charge windows.

## Parties

`/party` and `/ew party` provide create, invite, accept, decline, list, leave,
kick, transfer, and disband. Membership persists by UUID per world, including
players with Floodgate names. Kick and transfer also accept a member's UUID when
their name is unavailable. Invitations expire and are kept only for the current
session. Parties are independent of vanilla scoreboard teams.

`party/WandAllies` protects the caster, party members, vanilla teammates, their
pets, and Nature trees from harmful wand contacts. Delayed effects retain owner
identity and resolve current allies. Respect PvP-disabled rules too. Ordinary
sword/bow PvP and physical terrain obstruction remain Minecraft behavior.
`PartyStore` writes membership atomically before publishing changes; failed writes
leave live membership intact. A damaged save disables parties for that session.
The server logs the file path and preserves the file for repair. Restart after
repairing it to reload membership.

Wherever a boss takes a group in or sends it back, it sets them down side by side, two
blocks apart across the way they face, up to eight places either side of the middle, so
nobody lands inside anyone else: into the Shattered Nave, the Hollow Crypt, the Burned Throne
Hall and onto the Storm Summit, and home before the Storm Roc's gong, the Pyre King's seal
and the crypt's court. `party/PartyLine` checks each spot is clear ground level with the
point (a floor, room for the body, no fluid, fire or powder snow, nothing in the way from the
point); a spot that isn't moves to the nearest that is, a row behind or in front if need be.
The point itself, the boss's own arrival or stand, is used as it is. The Guardian's group goes
home to where each of them stood at the church, and the summit's line is its own (see
[Storm Summit](storm-summit.md)).

### Boss health in a party

Every boss's health grows by one shared rule, `entity/BossPartyHealth`: each player after
the first adds 35% of the boss's solo health, so two players face 1.35 times a solo fight,
three 1.7 and four 2.05. Each boss's rules class holds only its solo health. Health grows
when a player joins and does not shrink when one falls or leaves.

The share used to be 60 to 71% depending on the boss. The developer's first group playtests
(four players, then three, December 1, 2026) found every boss's health massive, the Storm Roc
and the Fractured Guardian most of all: the group could not make a dent and the fights
dragged. A group deals far less than its head count times a lone player's damage, because
new players hit less often and a fallen player watches the rest of the fight. Solo health
was left alone. The 35% is an estimate, not a measured value: no fight in that session was
logged. Correct it from the Guardian, Necromancer or summit fight log by changing that one
constant.

For commands and historical verification, see the
[party report](../archive/reports/parties-2026-09-12.md). For applicable runners,
see [testing](testing.md).
