# Wild-magic springs

A spring is a small stone basin where magic leaks back into the world. It generates rarely
on dry, gentle Overworld ground (plains, meadows, savanna, snowy plains, taiga and birch
forest). It keeps clear of ruined churches and skips sites within three chunks of a
possible graveyard start. Wizards of every affinity can use it.

## The site

At its heart is the wellhead, an unbreakable basin of glowing water. Pistons cannot
move it, and a wither or the dragon cannot destroy it. Players can mine and change the
paved apron, two wall posts and slabs in survival. A copper threshold and dark prismarine
ledges echo the counting house. A ripple spreads over the pool, light rises out of the
water and ripe clusters give off white sparks. Use the basin to check how many are ripe
and read the charge bonus and its range. The whole site fits inside one chunk.

## The oddity

Every spring shows one of four oddities. Its position determines which one, so the
same scene returns each visit without needing a save or network message.

- **Balloon sheep.** Two sheep, one white and one pink, float a few blocks up, each tied by
  a lead to a wall post. Their legs paddle slowly, the white one turns round on its string,
  and the pink one keeps lowering its head to graze grass it cannot reach.
  Removing a wall post frees that sheep from its tether.
- **Lost property.** Three ordinary lost things circle the basin, turning slowly. Each
  spring draws from boots, a shovel, a clock, a fishing rod, a cake, a saddle, a bucket, a book and quill
  and a carrot on a stick.
- **Cairns.** Two piles of stones build themselves. The stones hop onto the pile one at a
  time, the pebble on top wobbles and falls off, and the rest give up and scatter again.
- **Sky fish.** A little school of cod swims laps in the air over the basin, as if the pool
  were still full.

The client draws each oddity within 48 blocks of the wellhead. The figures exist only
on screen, with no server-side movement or AI. Players cannot pick them up or hurt them.

## Faster ultimate charge

Spell hits earn 50% more ultimate charge when the wizard stands within 12 blocks of
a wellhead's center, including vertically. Two one-point hits give three points. The wand
keeps a spare half-point until the next qualifying hit or until it fills. Standing still
without landing hits gives nothing. The usual wand and affinity rules still apply.

A small stone cup with a fleck rising out of it appears beside the spell row on the HUD
while the bonus applies. The server decides at the time of the hit. `SpringLocations`
indexes loaded wellheads by chunk separately on the server and the client. A hit checks
at most nine nearby columns without loading terrain or scanning unrelated block entities.
A full wand skips the search. `SpringRules` holds the reach and bonus.

## Shard clusters

Three shard clusters grow on the ledges beside the wellhead, and a new spring starts with
all three ripe. A ripe cluster drops one shard when mined, including when its ledge breaks.
An unripe one drops nothing. Neither can be picked up as a block. Harvesting starts a
three-day growth clock. A bud appears first and sprouts smaller crystals halfway through.
Breaking an immature cluster preserves its progress.

A cluster needs air above a solid ledge. A player block or fluid in its place stays
untouched. Growth catches up when the player clears that space and restores the ledge.
The wellhead saves each harvest time and uses elapsed game ticks, including time when
the chunk was unloaded. Only a spring with unfinished growth schedules a check every
two seconds. A fully ripe spring has no recurring check.

## The map

Walking up to a spring stamps it on the hub's field map, and each spring gets its own
stamp. The wand gives no bearing to springs. For operators,
`/locate structure elementalwands:wild_spring` finds one, and its teleport link puts the
player on the open south side of the apron. If a generated site is already available and
has lost its wellhead, the command reports that instead of offering a dead destination.
It never generates terrain just to check for a missing wellhead.

## Assets and checks

`art/wild_spring/build_assets.py` writes the wellhead and cluster blockstates, models and
textures and water animation. `--check` verifies them and runs in `tools/check_assets.py`. The
`checkWildSpring` contract check covers the reach, the charge bonus, growth timing and cap,
and how an oddity is chosen. The hosted `world/WildSpringSmoke` fixture uses a worldgen
seed. It locates a natural spring, checks discovery and charge, harvests and regrows the
clusters and photographs the site. It also stages all four oddities nearby for review.
To verify a restart, use `-PfixtureWorld=SpringRun -PfixturePhase=prepare` on a fresh
world, then reopen it with `-PfixtureWorld=SpringRun -PfixtureResume`. The second run
checks a partly grown cluster and a socket covered by a player block.
Use `-PfixturePhase=prepare-legacy` for the first run to simulate a prototype save that
kept its growth clocks without a scheduled check. The spring resumes on chunk load.
