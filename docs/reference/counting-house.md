# Counting house

A ruined trading post stands on dry, nearly level Overworld ground in plains, meadows, birch forests,
savannas and taigas. A strip of dark prismarine leads from its copper threshold to a tipped scale.
Two iron coffers stand open under a collapsed slate roof.

The barrel behind the counter holds *Unclaimed Effects*, six entries from the keeper’s ledger, and
occasionally an overlooked [shard](shards.md). The first page explains the scale. The remaining pages
hint at strange sights along the trail, ending with a [pig with ink on its snout](greed.md).
The barrel rolls its loot once, when opened.

The whole building fits inside one chunk in every orientation. During terrain generation, trees are
trimmed clear of the porch and roof inside the footprint. Trees planted later stay in place, even
when the house is restored. Its structure set keeps it clear of villages.
`CountingHouseStructure` checks the possible starting chunks of churches, graveyards
and [wild-magic springs](wild-springs.md) before selecting a site. A locate link leads to the doorstep.
Approaching it stamps a tipped scale on the field map. The wand gives no bearing to counting houses.

## Mending the house

Use a shard on the scale. If you have a wand in your main hand and shards in your offhand, press
**Sneak + Use** on the scale to contribute. Missing the scale leaves the shard in hand. Each shard makes a chime and lowers the high pan.
An empty hand reads the balance. Any number of players can contribute across visits and restarts.
The fourth shard levels the beam. Further uses leave the player’s shards alone.

The house mends itself from the floor up. Amber windows fill the timber frame, slate covers the
rafters, and a pair of lanterns hang like scale pans from a new copper beam. When the last repairs
are done, a bell rings and the Keeper of Accounts opens for business. Everyone who has already
discovered the house sees its stamp and field note change to a balanced scale. Unexplored sites
stay hidden.

## Watching the rebuild

When the fourth shard lands, everyone standing inside the walls gets a short third-person
view. The camera looks across the porch as two trails of gold and green sparks climb
the gable. The last chord lands as the hanging lanterns light. A short cut back inside
shows the player and keeper at the counter if the shop is open and the view is clear.
Players outside can watch from their own position. The [tune](sound.md) uses the Music slider.

Move or jump to return to your own view early. Taking damage also returns you to play.
A player can skip independently without affecting repairs or anyone else's view.
The camera tries another angle if a tree or a build blocks its path. If every shot is
blocked, you keep your own view. The camera never moves your character.

Repairs can take longer than the tune if someone blocks the work. The camera always
returns after at most nine and a half seconds. Reloading a partial repair resumes
the work without playing the scene again.

## The keeper

Use **Sneak + Use** to talk to the keeper while holding a wand. The keeper opens the usual trading
screen, refuses emeralds and has a remark for anyone trying to hurt them. Only one shopper trades
at a time. Walking away returns any unused payment before the next shopper takes the counter.

The keeper sells a Counting House Compass, name tags, golden carrots and a globe banner pattern.
All four offers cost shards. `CountingHouseRules.STOCK` defines their prices and quantities.

The compass points back to the shop that sold it. Its vanilla lodestone component holds the keeper’s
position with tracking disabled, so no lodestone needs to be placed. It spins in other dimensions.

The keeper stays behind the counter, ignores dropped items, and resists damage, leashes, vehicles,
pistons, fluids, portals and lightning. Its movement AI is off. While the house is active, a periodic
check uses the same identity for that counter, waits for saved entities to load and replaces a missing
keeper. If the desk is blocked, the keeper uses a clear nearby spot and returns when the desk is free
and the current trade has ended. Saved keepers reload the current stock.

## Safety rules

- Only the original scale in a generated house accepts payment. A copied scale cannot trigger repairs
  over a player’s build. The scale resists survival mining, explosives, pistons and withers. Once funded,
  only the house can change it. The rest of the building remains editable.
- Each funded house has a small record in `elementalwands/counting-houses/`. Paying writes just that
  house before removing the shard from the player’s hand. If the write fails, the player keeps
  the shard. Earlier worlds keep their original `elementalwands/counting-houses.json` balances.
  A newer record for the same house takes precedence. Keep both when moving an old world. A scale
  with more paid shards or repair progress than its records support closes to further payments.
- Inventory and container changes use Minecraft’s normal saves. A sudden stop after payment but
  before the next save can return the shards while keeping the house funded. The scale favors the
  player in this case. It never takes a replacement shard on login or saves a player separately
  from their other transactions.
- Each repair pass has a limit on cells inspected and blocks placed. It fills air or clears ordinary
  grass, ferns and snow layers. Containers, fluids, decorations, temporary spell terrain and other
  occupied blocks stay in place. If a required support is missing, its decoration stays out.
- The builders wait for a player to move. A mob, armor stand, hanging decoration, boat or
  minecart in the way gets half a minute, after which its cell stays open. The doorway remains clear.
- The next cell to repair is saved with the house’s chunk. Reloading a partially mended building
  resumes from that point, so mining a repaired block does not generate another one. The completed
  marker also belongs to the chunk. The ledger publishes completion in memory immediately and on disk
  after a flushed world save, including normal shutdown. A crash before that save leaves the last
  saved chunk in charge of resuming or confirming completion.
- Unloading the chunk removes the house from active work. A repair never loads its surroundings,
  forces a save or runs again after the building is complete.

## Files

`art/counting_house/build_layout.py` generates the ruin, repair order and five scale models.
Run it with `--check` to compare the installed assets or `--install` to regenerate them.
`--preview` renders both buildings and the scale positions into `.local-previews/world/counting-house/`
using block textures from the Loom cache.

`./gradlew checkCountingHouse` covers the price, phases, occupied cells, stock and repair order.
For the live shot use `counting.CountingHouseSceneSmoke` with `-PfixtureReceipt=COUNTING_SCENE`
and `-PfixtureWorldgenSeed=12345` in a fresh world. It checks real payments, the exterior
and counter views, hand-back, the outside listener, a skip and damage. Add
`-PfixturePhase=film` to save frames of the real client in its screenshots directory.

Run `counting.CountingHouseSmoke` with the [hosted runner](testing.md#server-fixtures-on-a-machine-with-no-accepted-eula)
with the same disposable world across all three launches. Seed 12345 puts a savanna acacia at the
edge of the ruin, so this seed also tests whether the porch and gable stay clear.

1. `-PfixtureReceipt=COUNTING_PREP` finds a natural ruin, checks the roof and book, and tests
   crouched payments with either hand, full scales and a second player paying with a wand
   equipped. It also checks legacy balances, failed writes and independent saves. It stops while
   a player is standing in a window.
2. `-PfixtureResume -PfixtureReceipt=COUNTING_RESUME` checks the interrupted rebuild, a pet in
   the way, player edits, the map, a returned payment, a real trade and replacement at a blocked desk.
3. `-PfixtureResume -PfixtureReceipt=COUNTING_SAVED` revisits the shop after shutdown to check
   the saved keeper, compass destination, map, scale and player changes.
