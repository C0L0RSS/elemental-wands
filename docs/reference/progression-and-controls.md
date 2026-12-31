# Progression and controls

Current code map reviewed September 17, 2026. Java paths below are relative to
`src/main/java/com/anton/elementalwands/`.

## Player behavior

H or `/ew hub` opens the native parchment hub. M opens it on the Map page, and M on the
Map closes it; both are ordinary Minecraft key bindings under Elemental Wands. Holding M
does not flip the hub open and shut: only a fresh press counts, and a map key moved to a
mouse button closes the hub too. A wand slot saved on a key that now opens the hub, such as
M from before the map key existed, moves to a free key when the game starts. A new player chooses an affinity
there and receives one starter wand. If the inventory is full, the hub says so, the
server records the wand as owed (`STARTER_WAND_ISSUED` false), and the wand arrives, with
a line above the hotbar, within two seconds of a slot coming free. A save from before
that flag has none and is never handed a wand by this check. Before an element is chosen, H and M open the
Guide, which leads to the chooser. Storing a wand in a chest and switching
elements cannot produce another. Wands carried at death return on respawn even
when the player quits on the death screen. This return is independent of starter
delivery. Each element keeps its own Flux, learned spells,
loadout, and element XP. Switching or resetting affinity preserves that progress.
Old generated lore books are retired by exact title/author, without removing ordinary
player books.

The parchment's left edge groups **Loadout** (wine), **Store** (tan), **Map** (green)
and **Controls** (blue). In shared worlds, **Party** (teal) sits directly below Controls.
**Guide** (plum) sits separately at the bottom left. All bookmarks have stitched gold edges.
They all rest at the same length, printed a shade darker than the
others. A bookmark slides out a little and brightens on hover or keyboard focus; the open
page's bookmark slides out further, to the edge of its column. Keyboard focus also draws
gold rules along the focused bookmark. Only a change of bookmark plays the page turn. While the player can learn a spell they do not own,
a small cut gold gem floats just off the Store bookmark's tip, bobbing gently over its
shadow and glinting once a bob, on every page but the Store itself.
The top of every page names the wizard's element, with **Switch** to change it, their Flux
and any free spell choices, and a level card: the level out of six, XP toward the next, a
bar, and the spell damage bonus now and at the next level. The chosen spell row and primary
buttons outside Party take the element's colour. Where the window is wide enough to keep the parchment at its size, a column to the
right shows the player's own model, which looks toward the pointer, under the element and
level that other players read over their head, drawn as two name lines with no panel. A
wand or sword in the model's hand may reach over the paper's edge rather than be cut off. A narrower window drops that column first
and then scales the parchment and tabs together. Menu lettering uses Minecraft's text renderer.
Each font pixel covers a whole number of screen pixels even when the paper shrinks between GUI
scales. Paragraphs wrap to the width of the printed type, and the bookmarks leave enough cloth
for the longest page name.

The cards, spell rows and buttons have fine ink borders. Their washes follow the grain of
the sheet beneath them. Spell icons and element emblems sit in octagonal sepia stamps that
give pale Wind spells a dark backing. Empty slots show the outline of the stamp. Brackets
in the element's colour mark the chosen slot, and a tinted margin marks the chosen row.
Each spell row ends with its category's coloured letter stamp (B, T or U) and, for an
equipped spell, the key that casts it (its slot number if a rebound key's name is too long).
The detail card puts the spell's name beside its icon with the category on a brushstroke
under it, then a description of what the spell does and two short facts: how often it can be
cast and its reach or strength. A faint rule separates those from the slot or price line
and the button, which keep their places. The hub fixture holds every spell's facts to one
line and its description to four at the smallest type the hub draws. A description that
needs a key names the player's own binding (Flashover names the Spell alternate key).

Hub wording stays short. A line says what a player can do, or what a spell does for them
(its damage, healing, movement or effects, such as the Speed and Regeneration in Dragon's
Pyre's flames), and stops there. It does not explain what a player finds out by pressing a
button, and it tells no story: a place's field note is only where it is.

The Store lists five spells to a page, each row carrying what the spell costs this
player, and the Loadout four. Above the Store's list, **All** and the three category
stamps filter it; the chosen filter is bracketed and its name written beside them. Where a button would do something a player might not
expect, it says so: a spell already in another slot is moved, not copied, and the card
says which slot empties or which spell it swaps with. Hovering the free-choice count in
the header says which kinds of spell each choice covers, and the Store's bottom line says
the same while one is waiting. In combat the card says the page is locked beside its
greyed button. The element chooser names each element's strength beside it (Fire:
Damage, Wind: Speed, Stone: Defense, Nature: Healing, Space: Tricks) and says that the
player can switch later without losing progress. Its card says in a few lines how the
pointed-at element fights, not which spell it starts with, and, for a player who already
has an element, the level they hold in the one pointed at. Before anything is pointed at,
a new player's card says to point at an element.
The first element a player chooses answers "Your wand is in your inventory. Hold it to
cast.", or that the inventory is full and they should choose again; a later change says
that progress is saved. Any such line clears when the page changes.

The **Guide** is the first-join welcome and stays available as a tab. Its header names the
key that opens the hub again. Four short cards cover Level up (spell hits and heals give XP, and each level adds 10% damage),
Store (hits also earn Flux to spend on spells), Loadout (choose which key casts each
spell) and Map (open the map and choose **Show directions** to find the next challenge). It does
not teach casting, which a player finds alone. **Choose your element** is the only button
on the first welcome. In multiplayer a short note below the cards explains how to find
[Party](#parties) with the current hub key after choosing an element.
The guide and the map never name a boss or a piece of gear. The only advice
about gear is a generic “gear up” line. See
[Field map and wand bearings](#field-map-and-wand-bearings).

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
chests and the Roc's gong) and casts nothing. Grass, flowers and fire,
which have no collision, count only with solid ground behind them in reach and no mob in
front of that ground, so they do not stop a cast at a mob among them; gates, signs,
buttons and berry bushes always count. The same goes to vanilla for a villager, a horse,
donkey, llama or camel, a tamed pet, a boat or minecart and an item frame or painting.
With a gold ingot in your offhand, Sneak + Use on an unpaid
[Tithe Collector](burned-court.md) offers the ingot. Do the same with a shard on
the [counting scale](counting-house.md) to help restore the house. To empower
a spell yourself, use a [shard](shards.md) in your main hand and return to your wand.
Aimed at anything else, including a mob or a boss within reach, the press reaches the
wand slot on that key (slot 2 on right mouse by default) and casts, so with a wand in
the main hand an off-hand shield or food is used only where the press goes to vanilla.
`WandControls` follows the player's own Sneak and Use bindings, toggled Sneak included.
Slot 1 also handles
close aimed Flashover disarming and Springbloom breaking, and a fresh slot-1 press
breaks a Sentry Bloom aimed at from within three blocks. A fresh slot-2 press aimed
at the player's own Sentry Bloom from that close collects its banked health and
casts nothing. Overripe in either of those slots takes priority over the nearby
flower action so a caster can burst a bank at point-blank range. Slot 1 can
also break an enemy's Shoulder Bloom. While
Gale Daggers is prepared, a fresh slot-1 press releases its volley instead. Holding
that click does not also repeat Sky Shear. Updraft also requires a fresh press.
Gravity Well requires fresh presses to throw and collapse early. Astral Double
uses a fresh press to toss its orb and another fresh press to teleport to and
consume the formed double.

The optional [techniques](spells.md#shared-rules) use fresh presses in any
slot. Press the same slot again to light Powder Trail, drink from Shoulder
Bloom, let go of Vine Swing, surface from Earthdive, leave Shell Game or
rewind marked enemies with Déjà Vu. Jump also surfaces. Shell Game inherits
the Starlings purchase and slot. The HUD shows the available follow-up on the
spell itself. Hot Potato's BAT prompt calls for a Fireball cast. These prompts
come from the server and are cleared when the action ends. They grant no
ownership, charges or cooldown resets.

The HUD sits beside the hotbar, shows owned equipped spells with the key that casts
each on a tag above it, and hides empty slots. The tags follow rebinds at once
(`WandControls.hudKey`): mouse buttons read LMB, RMB and MMB, and long names are shortened
or shrunk to fit. It stays up whenever a wand is anywhere in the inventory,
held or not, and reads the player's synchronized cooldowns. A cooldown that was ever
longer than a second counts its seconds down to 1; a recovery of a second or less shows
no number. Flashover's three embers are three pips above the row: bright when ready to
throw, hollow while the ember is placed, red and pulsing once it is armed, dark while it
comes back. Stone's reserve bar carries the label STONE. The hub marks Basic, Technique, and Ultimate spells with
distinct colors in the spell list, selected details, and equipped slots.
Controls > Move HUD permits dragging or arrow nudging;
`config/elementalwands-hud.properties` stores the position.

Fall protection appears at the screen edges even if the rider puts the wand away.
Springbloom and Vine Swing use leaves, Updraft and Zephyr Strike use curling clouds,
and Fire Leap uses embers. Waylay Dash and Hollow Purple show gusts and stars
respectively while airborne with the spell's Slow Falling. A potion alone gives
no spell border. The edges slide in over six ticks and retreat on landing.
The new cues clear immediately if protection ends in midair. A flower or vine
rescue takes visual priority, and a change of spell never stacks two borders.
`LandingCue` reports changes from the server to `WandHudOverlay`. Nature keeps
its own flight flag for the rider and anyone watching the leaf trail.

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

A level gained is announced twice to the player who earned it. Chat says which element
reached which level and the damage bonus it now has. A small banner at the top centre of
the screen shows the element's emblem, the level and the bonus for a few seconds, inside
the wood frame the spell HUD draws around its ability icons, stretched to the line's
width. At the sixth level the banner adds that it is the highest. The banner waits while the HUD is hidden, a boss cinematic plays or a
screen is open, and several levels gained together queue. The server decides the level
and sends it in `LevelUpPayload`; `client/overlay/LevelUpBanner` only draws it.
`data/ElementStyle` holds each element's colour, emblem and name for the banner, the chat
line, the name line and the hub.

Other players see a wizard's element and level on a line above their name: the
element's emblem, then the element in its HUD colour and the level, as in
"Fire · Level 3". The line is drawn only where the vanilla name is, so, as in vanilla,
you never see your own, and it follows the name's range, invisibility, team, wall and
sneaking rules. It sits above the scoreboard's below-name line when that shows. A player
with no element has no line. The server shares the current element's level in the synced
`WIZARD_LEVEL` attachment, which `WandProgression.shareLevel` updates on every player-data
sync; clients only display it. `tools/prepare_wizard_emblems.py` draws the five emblems as
glyphs of the `wizard_emblems` font.

Loadout edits, purchases, and normal affinity changes require being outside
combat and the arena; casting/damage applies a ten-second combat lock. Hollow
Purple commitment also prevents editing.

## Admin unlocks

Operators can use `/ew admin unlockall <player>` once to teach that player every spell
for every element, even before the player chooses an element. The command keeps their
current element and equipped spells. Newly learned spells fill open slots in each
element's loadout. Running it again leaves deliberately cleared slots empty.

`/ew admin unlock secondary <player>` and `/ew admin unlock ultimate <player>` grant
only that category for the player's current element. All three commands require
permission level 2 and leave Flux, spell-book credits and element XP unchanged.

## Field map and wand bearings

Choose an affinity, then press M or use the **Map** tab in the column left of the parchment. The
chart fills the left of the page. Beside it, the **Next challenge** card says the wand can
point the way, holds **Show directions**, and ends with “Gear up first.”; **Field notes**
sits below. The page never names what waits at the end of the trail or which gear to bring:
a player learns what a place holds by arriving. **Show directions** closes the map. Once the wand has a bearing,
a fine gold line grows from the tip of the held wand and arches straight toward the next
landmark. The arch shows the exact direction and no distance.
Only that direction leaves the server; a landmark's position stays there until the player
visits it. Two readings taken apart are still enough to work the position out, which is
accepted for an arch that points straight at its destination.
Small four-point lights flutter along it, brightening to cream and fading back to gold. In open air the arch reaches about three and
a half blocks above the wand and twelve blocks outward. It flattens under a low ceiling.
Each spark takes nearly six seconds to cross the arch. The whole reading fades after
about eleven seconds. Choose **Show directions** to start the sparks on any leg, including
the first lead toward a ruined church. When a victory opens a new lead, the action bar
shows “Your wand points to a new challenge.” the first time the wand finds a destination. The map
remembers the last reading across visits, dimension changes and logins.
The first requested church reading starts with two quiet wooden ticks. The stars play
once per request. Traveling, changing course and closing other screens never restart them.

A new player who holds the wand outside for about five seconds on the church leg
gets a one-time parchment reminder in the top right. It names the bound map key.
Opening the Map with that key (M by default) or the bookmark dismisses it immediately.
Opening the Map earlier also counts. The reminder times out after five minutes and
hides behind menus, cinematics and F1. It gives no reading and adds no map arrow.
Leaves overhead count as open sky. A roof or a cave blocks the reminder. Players
who already found the church, won a fight or are within 32 blocks of the church skip it.
`BossTrail` saves the `introduced` flag and `TrailNote` draws the reminder.

If the wand is still searching or found nothing nearby, **Show directions** reports
that above the hotbar. Ask again for a fresh reading once the search finishes.
If a church is restored or a remembered portal goes out, the old arrow clears.
A replacement also waits for **Show directions**.

The trail seeks a ruined church, Hollow graveyard, mountain aerie and Burned Gate in
that order. A win at an actual entrance advances the eligible party's personal record.
The existing church, graveyard and aerie records also credit returning players. The
hall starts retaining gate victors with this version. A fight an operator starts by
command in an empty hall has no trail reward. Replacing the king by command during a
gate party's fight keeps that party's credit. Defeating a later boss early counts when
the trail reaches that step.

After the Roc, Overworld sparks point toward a previously seen active Nether portal or
a naturally generated ruined portal. No particular portal is needed, and the game says
so: the sparks on this leg are violet instead of gold, a line above the hotbar says the
trail continues in the Nether and any lit portal will do, and the map's Next challenge card
says the same. The hotbar line accompanies each requested crossing reading.
The search passes over ruined portals on the sea bed and ones
sealed underground. If it finds none, the wand says so. Entering the Nether by any
route makes the Burned Gate lead available on the map. Choose **Show directions**
in the Nether to start its sparks. After the fourth encounter the
chart remains available.

The field map fills in as you travel, including while the hub is closed. Nearby loaded
terrain appears in Minecraft's filled-map colors, with slope and water-depth shading,
painted as washes on the parchment: about half as saturated, blues turned to slate, and
partly see-through so the paper's grain shows. The map sits in an inked frame like the
other panels.
Explored areas join at their world positions. Unexplored gaps stay blank, even between
two places you have visited. Your chart carries over when you return to the world.
The explored tiles are kept in one file per player, `elementalwands/atlas/<uuid>.dat`
in the world folder, and written at a world save or when the player leaves, only after
a change. A write that fails is tried again at the next world save. Tiles that earlier
builds kept inside the player save move there the first time that player's map is used,
and leave the player save only once they are in the file. A map file that cannot be read
is renamed `<uuid>.unreadable` and a new one is started; if it cannot be renamed, that
player's map is not saved until the file is moved by hand.

Drag the map to pan. Scroll or use **+** and **-** to zoom. One zoom step takes a full
notch of scrolling, so a trackpad zooms gradually. **Here** brings the view back
to your player and follows you again. At the closest scale the view spans 512 blocks.
At the widest it spans 16,384 blocks, and you can pan farther at any scale. Once you
have explored both realms, use **Nether** or **Overworld** to switch charts. The Nether
map shows the cavern around the height you explored.

The gold arrow marks the direction of the last wand reading from the spot where you
took it. Hover over the arrow for its label. **Show directions** takes a fresh reading.
The arrow of a Nether crossing reading is violet.

Come within **27 blocks** of a landmark’s entrance to give it a permanent map stamp.
Distance includes height, and you can approach from any direction. This applies to the
ruined church, Hollow graveyard, Storm aerie, Nether crossing and Burned Gate. The
Burned Gate uses the stand on the bridge even when its crest loads first. At a
player-built Nether portal in the Overworld, approach within 27 blocks of its glowing
opening. Hover over a stamp to see its name and coordinates. Walking into a
mausoleum's veil also stamps its graveyard, because the doorway sits just outside 27
blocks of the yard's arrival point. Two Nether portals at least 16 blocks apart get
separate stamps.

**Field notes** is your discovery journal. The first church, graveyard, aerie, Nether
crossing, Burned Gate, [wild-magic spring](wild-springs.md) and [counting house](counting-house.md)
each add an entry with its stamp, realm and coordinates. Additional sites of the same kind
get their own map stamps. When a counting house reopens, its scale balances on the map.
You can find both types of new landmark while exploring. Neither diverts a boss bearing.
Carrying a [shard](shards.md) adds an item note. Finding any tier
of spell book adds an item entry that says to open the book for a free spell. Use the
arrows beside **Field notes** to browse, including when you pan away or open the map in another realm. Existing playtest maps import
their discovered stamps. A wand bearing alone does not unlock a note or a stamp.

The server sends the visible portion of the player's survey and their unlocked notes.
A reading sends the client the wand's position and the angle to the destination, never
the destination itself.
Panning reads saved terrain. The wand's separate landmark search requests one
structure-start chunk at a time and skips restored churches. One search runs at a time
for the whole server. A search that ran out of time carries on two minutes later
from where it stopped, or starts again if the player has moved more than 256 blocks. A search
that finished and found nothing runs again only after the player has travelled 1,024
blocks from where it began, and a world created without structures is not searched. A
search stopped by its owner's death or a change of realm restarts five seconds after
they are back.

Away from the Overworld and the Nether the map shows the last chart and says that
there is no trail in that realm.

## Implementation boundaries

| Owner | Responsibility |
| --- | --- |
| `data/WandSpells` | Stable IDs, catalog, categories, prices, five-slot normalization |
| `data/EWAttachments`, `data/ElementProgress` | Persisted per-player state and death copying |
| `util/WandProgression`, `util/SpellBooks`, `data/ElementLevels` | Purchases, legacy migration, credits, levels |
| `util/WandLoadouts` | Server validation, combat lock, equipment and cast dispatch |
| `client/WandControls`, input mixins | Bindings, held input, release/cancellation |
| `client/screen/WandHubScreen`, `client/screen/PaperButton`, `client/overlay/WandHudOverlay` | Presentation of synchronized state |
| `client/overlay/LevelUpBanner`, `data/ElementStyle` | The level-up banner; each element's colour, emblem and name |
| `client/WizardNameplate`, `mixin/WizardNameplateMixin` | The element and level line over other players' names |
| `network/ModNetworking` | Bounded requests and authoritative state sync |

`CastSlotPayload` sends a slot index and whether the input is a fresh press or
a held repeat, not a client-authorized spell. The server
resolves the actual loadout and validates life, held item, ownership, affinity,
arena rules, and committed actions. Fire Leap uses its dedicated aimed-release
request. Aimed releases, held channels and Flashover detonation all check
the server's boss cinematic lock.
`HubActionPayload` includes expected affinity to reject stale-screen purchases.
Call `ModNetworking.syncPlayerData(player)` after progression/loadout changes.
The respawn sync is registered in a phase after `AFTER_RESPAWN`'s default one, where
Fabric copies the saved attachments to the new player; in the default phase it can run
first and sync an unaffiliated player.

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

After choosing an element, open **Party** in the hub on a multiplayer server or in a shared LAN world.
**Invite** and **Accept** are green for every element. **Leave party** and its
confirmation are red. **Decline** and **Cancel** keep the neutral parchment colour.
Search by any part of a name in the online player list. **Invite** sends a request
for 60 seconds. Two solo players form a party when the recipient accepts. The sender
becomes leader and can invite more players. A request that nobody accepts leaves
both players free to join others. If several friends accept, they join the same party.
Gather at the same entrance to take on a fight together.

An invitation appears on a parchment slip in the top right for eight seconds.
Press **Y** to accept the invitation on screen. Rebind **Accept shown party invite**
in Minecraft's controls. With a conflicting key, use the Party page instead.
The slip waits through menus, hidden HUD and cinematics. A gold gem on the Party
bookmark marks pending requests until the player accepts, declines or the offers expire.
Open the page to answer a particular sender or check who's online and who leads.
**Leave party** asks for confirmation. When the leader leaves, leadership passes to
the first remaining member.

The client filters vanilla's listed names locally. The server checks the visible
players by UUID and validates each action again. Only the recipient gets an
invitation's token. A new offer has a new token, so an old shortcut or button
cannot accept it. The server discards offers when the party fills, disbands or
changes leaders, or a solo sender joins another party.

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

The church, mausoleum, Burned Gate and aerie reserve their group as soon as they
accept it. Another entrance can gather its own players nearby while that group
waits for a realm to load. Each player stays with the first group that accepted them.

Wherever a boss takes a group in or sends it back, it sets them down side by side, two
blocks apart across the way they face, up to eight places either side of the middle, so
nobody lands inside anyone else: into the Shattered Nave, the Hollow Crypt, the Burned Throne
Hall and onto the Storm Summit, and home before the Storm Roc's gong, the Pyre King's gate
and the crypt's court. `party/PartyLine` checks each spot is clear ground level with the
point (a floor, room for the body, no fluid, fire or powder snow, nothing in the way from the
point); a spot that isn't moves to the nearest that is, a row behind or in front if need be.
The point itself, the boss's own arrival or stand, is used as it is. At the Guardian church,
players who crossed the portal return to the courtyard. Companions who gathered farther
back return to where they stood. The summit's line is its own (see
[Storm Summit](storm-summit.md)).

### Boss health in a party

Every boss's health grows by one shared rule, `entity/BossPartyHealth`: each player after
the first adds 15% of the boss's solo health, so two players face 1.15 times a solo fight,
three 1.3 and four 1.45. Each boss's rules class holds only its solo health. Health grows
when a player joins and does not shrink when one falls or leaves.

The share used to be 60 to 71% depending on the boss. The developer's first group playtests
(four players, then three, December 1, 2026) found every boss's health massive, the Storm Roc
and the Fractured Guardian most of all: the group could not make a dent and the fights
dragged. A group deals far less than its head count times a lone player's damage, because
new players hit less often and a fallen player watches the rest of the fight. Solo health
was left alone. It became 35%, and a four-player playtest reported on December 26 still found
the final boss far too long, so it is now 15%. That is an estimate, not a measured value: neither
session was logged. Correct it from the Guardian, Necromancer or summit fight log by changing that one
constant.

See [testing](testing.md) for party commands and verification runners.
