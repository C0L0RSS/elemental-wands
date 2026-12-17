# Shards

A shard stores one cast of raw magic for the element you have equipped. Put it in
your main hand and press **Use**, then switch back to the wand. A chime and a brief
burst of gold and icy blue stars tell nearby players you have armed a shard. You have
ten seconds. A diamond beside the spells drains towards its tip and flashes in the
last two seconds. The wand sheds sparks in your color. A flash at the wand marks
the cast that takes the power.

Each of the 27 attack spells below grows and deals **twice its base damage**. This
includes attacks against other players. Normal defenses, level scaling, party rules
and encounter protections still apply. An area attack with a larger footprint shows
its new boundary to opponents. Decoration can extend past the hit area. The Fireball
trail and Dragon's Pyre coals also deal double contact damage.
Ordinary burning after contact, a lit campfire and TNT keep their normal damage.
The shard does not buy skills, bypass recovery or grant extra uses of an ultimate.

## Spending a shard

- Choose an element first. A cast lock also prevents arming a shard. Using one starts
  a shared 16-second cooldown across stacks. Survival spends the item immediately.
- A failed cast leaves the power waiting. After a successful cast, the power belongs
  to that attack until it ends, even if you miss, cancel it or cast something else.
  A spell already in flight cannot borrow a new shard. A projectile still in flight
  after you leave keeps its damage bonus and cannot hurt your party.
- Death, logout, changing dimensions or changing elements clears the pending cast.
  Any cooldown left on the item survives these transitions.
- To contribute to a [counting house](counting-house.md), use the shard on its scale.
  With a wand in your main hand and shards in the other, sneak while pressing Use.
  A miss with that combination leaves the shard in hand.
- Utility spells and ultimates leave the shard alone. This includes Waylay Dash,
  Updraft, Cloud Nine, Springbloom, Vine Swing, Blink Rift, Meteor, Zephyr Strike,
  Titan Dome, Full Bloom and Hollow Purple. Fractured Beam has no element.
- Flux and healing that depend on health taken still need real hits. Charge and XP
  follow the usual [spell rules](spells.md#shared-rules).

## Boosted spells

The typical projectile grows to 1.6 times its usual size. A radius that uses
the shared area bonus grows by a quarter. Fire Leap keeps the hot center at 1.5
blocks, and Juggernaut keeps its usual falloff inside the old front. The extended
edge deals twice the original edge damage. Sparks on the ground trace the extra
reach of Flashover and Powder Trail while they wait to ignite.

| Fire | What spends the shard |
| --- | --- |
| Fireball | Launch a larger fireball with a wider grazing hit and a brighter impact. The flame trail stays narrow. |
| Dragon's Pyre | Launch the wider front. The caster regenerates more often in the flames. The extra lanes leave terrain alone. |
| Flamethrower | Start a channel. The wider cone and stronger pulses last for that channel. |
| Fire Leap | Commit to a valid jump. The landing wave grows, and its aiming circle shows the new edge. |
| Flashover | Throw an ember. Only that ember grows and contributes boosted damage to the chain. Detonating costs no shard. |
| Powder Trail | Start a wider fuse. The charge follows the powder through ignition. |
| Hot Potato | Throw the potato. Its pops keep the boost and it can hop farther. Enemies can still shoot it down during a hop. |

| Wind | What spends the shard |
| --- | --- |
| Sky Shear | Launch the whole fan. Its larger blades still share one hit per enemy. |
| Gale Daggers | Fire the volley. Readying the daggers leaves power waiting. |
| Orbiting Blades | Summon the spinning guard. The larger blades reach farther as they circle you. |
| Boomerang Blade | Throw the blade. Both the outbound and return passes carry the same charge. |

Boosted Stone spells share a crystal with a copper base, amber veins and an icy
blue tip. The same pattern appears on flying stones, shoulder plates and the
fragments that mark the edge of an impact.

| Stone | What spends the shard |
| --- | --- |
| Gathered Mass | Throw the gathered rock. Its mass still sets the strength of the hit. Gathering is free of shard cost. |
| Stone Wall | Shatter the wall into a wider blast. Raising the cover leaves power waiting. |
| Faultline | Start the wave of taller, crystal-studded spikes across a wider front. |
| Juggernaut | Start the run. Stone plates form over the shoulders. A charged impact has a wider shock front with the usual terrain limits. |
| Skipping Stone | Throw the larger stone. Each bounce retains its bonus. |
| Earthdive | Burrow into a bigger mound. A broader ring of stone erupts on surfacing. |

| Nature | What spends the shard |
| --- | --- |
| Seed | Fire the larger seed. It marks the target as usual. |
| Thornbite | Launch the larger bite. The healing ceiling doubles, still limited by the damage dealt. |
| Sentry Bloom | Throw the bud. Its larger flower fires empowered seeds and can store twice as much healing. A [boss attack](spells.md#boss-attacks-and-summons) strips the boost and any second head together. |
| Shoulder Bloom | Perch the flower. Its shots stay powered until the flower is spent or dismissed. Attacks cannot strip its power. |
| Overripe | Spend a living flower's stored healing to release a wider thorn burst. A boosted flower and a boosted burst cannot stack past double base damage. |

| Space | What spends the shard |
| --- | --- |
| Singularity Bolt | Launch the larger bolt. Only the extra splash between 3 and 3.75 blocks requires a clear path. Echoes follow the copy’s power. |
| Astral Double | Throw the orb. The copy echoes larger bolts. Swapping places leaves a new shard alone. |
| Gravity Well | Throw the bomb. The wider well pulls and collapses over its marked area. Early collapse keeps that power. |
| Shell Game | Hide among the four stars. The stars and the burst on exit grow. |
| Déjà Vu | Plant the crystal. Six crystals mark a larger diamond. Its edges stay as faint as usual until someone trips it. The rewind keeps the boost. |

## Finding shards

Check newly filled reward chests at churches, cleared graveyards and aeries.
You can also find a shard in a [counting house](counting-house.md), harvest a ripe
cluster at a [spring](wild-springs.md) or earn one from an [infected mob](greed.md#drops).
With mob loot enabled, each player kill of a wild Hollow (including a Mourner),
a Stone Zombie, an unpaid Tithe Collector or one of the five bosses has a 3% chance
to drop one shard. Summoned Hollows, spell creatures, Bellbacks and keepers are excluded.
Greed has its own chances and rest period. The rolls never stack.

The first shard you carry adds an entry to **Field notes**. Four shards on a
counting house scale restore the shop. The keeper also trades for them.

Unopened dungeon, mineshaft, desert and jungle temple, stronghold, ancient city,
bastion, fortress, mansion, End city, wreck and ruined portal chests can roll one
extra shard. A data pack that replaces a loot table controls that table. Previously
filled chests keep their contents. These consumables are separate from the proposed
boss key for [the End](first-wizard.md#the-end).

`shard/ShardRules` owns eligibility, timing and multipliers. `ShardLoot` owns chest
and encounter rates. `ShardContent` tracks a player's waiting power and snapshots it onto committed
attacks. `util/SpellCombat` reads a projectile's snapshot, while managed attacks apply
their own cast snapshot exactly once. See [testing](testing.md#selecting-a-fixture)
for the damage comparisons and the two-launch cooldown check.
