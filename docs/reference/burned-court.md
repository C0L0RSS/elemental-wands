# Burned Court

The [Pyre King](pyre-king.md) gathered his kingdom’s little Fire shards into one great shard.
When he burned his hall, the court died at work. His Tithe Collectors still make their rounds.
With the shards gone, they will take gold.

## The Tithe Collector

A stooped figure with a gold half-mask and ember eyes carries an alms dish in one hand
and an iron-bound coffer on a chain in the other. Look for the king’s crown on the
crimson tabard and an empty socket on the medallion where a Fire shard once sat.

The Collector replaces the Fire Spirit. Existing worlds and spawn eggs keep the same
identifiers, `elementalwands:fire_spirit` and `elementalwands:fire_spirit_spawn_egg`.
A saved flying Spirit returns to the ground as a Collector. Newly summoned Collectors
can still use the vanilla `NoGravity` setting.

### Asking, paying, refusing

A Collector walks up to a nearby Survival or Adventure player in sight, holds out the
dish and waits. The dish glints and the coffer clinks every two seconds. Holding a gold
ingot in either hand pauses both the clock and the clinks. The player has to be close
enough to pay and in sight for time to count. Stepping out of range for five seconds
or leaving the area ends the request. The Collector gives visitors a break before asking again.

Use **one gold ingot** on the Collector to pay. Anyone can pay for the group. With a
wand in your main hand, put the ingot in your offhand, aim at the Collector and press
**Sneak + Use**. With an empty offhand the same input still casts your spell.

The Collector takes only the offered ingot, pours it into the coffer, bows, walks off and eventually crumbles
to ash. A paid Collector stays paid across saves. It never picks up dropped items or
takes gold from an inventory on its own.

After six seconds of waiting, it taps its foot and jabs the dish forward. At ten seconds
it takes silence for an answer and attacks. Striking the Collector also starts a fight.
A late payment can still make peace between swings. Once paid, it will defend itself
if struck again. An angry Collector breaks off pursuit after losing sight of the player
for five seconds or falling more than 32 blocks behind.

### The coffer slam

The Collector plants its feet and whirls the coffer overhead twice. It turns with its
target until a sharp chain clack. A ring of sparks marks the landing spot. Half a second
later, the coffer strikes the ground.

Step two blocks aside after the clack, get behind cover, or raise a shield facing the
Collector. The circle stays where it appeared. Knocking the Collector too far from its
mark spoils the swing. It has to recover before swinging again.

The blow can catch other nearby players in sight. It shoves and briefly burns anyone
it hurts. It leaves terrain and builds alone. Normal armour and difficulty scaling apply.
On Normal difficulty the initial hit costs about three and a half hearts through iron or
two through diamond.

### Body

Fireproof, with modest armour and knockback resistance. Its smolder, hurt, death and
scorch sounds come from the [Hearth sound bank](sound.md). It asks, accepts and
refuses in a low villager voice. The chain and coffer have separate cues for the swing,
lock and impact. Nearby clients draw occasional smoke and embers.

A defeated Collector can drop charcoal. Killing one as a player also earns gold nuggets.
Breaking a paid Collector’s coffer returns the ingot it took. A Creative offer costs no
gold and adds none to its loot. A Collector that walks off with the payment takes it along.

## Where it is found

Most visitors meet the court near the [Burned Gate](pyre-king.md#the-burned-gate),
where the normal faction rules limit the number on duty to three at a time. Elsewhere
in the Nether they are rare. Look for singles or pairs in the Nether wastes, soul sand
valleys and basalt deltas, and an occasional lone Collector in a crimson forest.
In a soul sand valley, Collectors share the local spawn limit with skeletons.

`entity/cinder/CinderContent` registers the grounds and natural biome spawns. Warped
forests and the Overworld have no natural Collector spawn. Collectors use ordinary
monster despawning rules.

## Clips and art

`art/burned_court/build_art.py` exports the model, clips, texture, glow mask, spawn egg
texture and `TitheCollectorClips`. Its `--check` compares installed files, verifies the
textured poses after GeckoLib’s coordinate conversion, checks the ingot enters the
coffer and checks that the chain pays out without stretching the box. Use `--review`
for offline pose sheets in `.local-previews/world/tithe-collector/`.

The server uses the exported clip times, transition duration and contact points for
the offer, payment and slam. `TitheRules` owns the balance values and `TitheCollectorEntity`
runs the encounter. `client/renderer/FireSpiritRenderer` keeps the old registry name and
leaves the death pose to the animation.

## Checks

Run `./gradlew checkTitheCollector` for the rule and clip contracts.
The hosted [TitheCollectorSmoke](testing.md#selecting-a-fixture) exercises the survival encounter.
