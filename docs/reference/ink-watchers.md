# Ink watchers

The same human figure stands at the edge of your view, black as wet ink. Its head
turns as you move. Watch too long or close in and it walks for cover, still watching you. Once you lose
sight of it, looking back reveals an empty spot. Late in the trail it can wear your skin, a hint that the
[First Wizard](first-wizard.md) has been studying you.

Sightings work in single-player, on LAN and on modded servers. Only the watched player
sees the figure and its retreat. The watcher creates no entity, changes no blocks, drops
nothing and leaves no saved state. Nearby mobs and other players see nothing.

## When one comes

The server (`watcher/WatcherContent` and `WatcherRules`) chooses the time, the place and the form.

- No watcher appears before your first trail boss victory. Each distinct victory
  counts once. The server rolls once a minute, with a chance of 1 in 300 after
  one win, 1 in 150 after two, 1 in 85 after three and 1 in 50 after four.
  A sighting starts a fifteen-minute rest. Even with four wins that leaves about
  an hour on average between sightings in suitable terrain. An encounter is
  silent throughout.
- A won roll waits up to three minutes, looking every five seconds, for a moment when nothing stops it and for a place
  to stand. Then it lapses.
- Nothing comes to a player who is dead, spectating, asleep, underwater, in a boss realm (the Shattered Nave, the
  Hollow Crypt, the Storm Summit, the Burned Throne Hall, or the End, where the last fight is), on a Guardian fight's
  roster, watching any boss cinematic, within the ten-second combat lock (`util/WandLoadouts`), or who already has a
  watcher out. The server reserves the full stay plus a short margin, even if the player loses sight of it early.
- The server sends the one player a `WatcherPayload`, only if their client has the mod. Nothing is kept beyond the
  timers above, which are forgotten on disconnect and server stop.

### What it copies

Every sighting has a human outline. Through the first three trail victories the watcher
always looks like the same stranger (`SHAPE`). After the fourth victory, half the sightings
show the stranger and half show the viewer's double (`SELF`). Biome spawn lists play no part.

The stranger has a broad, faceless silhouette. `WatcherFigure` uses the classic player model
with the ink-streaked surface of the First Wizard's wall. Only the double has a face and
clothing, drawn from the viewer's own skin including its outer layers. If you stare at
the double, the ink thins just long enough to recognize yourself before it vanishes.

The packet carries no name, profile or UUID. It keeps the original form IDs and model field for compatibility.
The client ignores that field and treats retired or unknown form IDs as the stranger.

### Where it stands

`watcher/WatcherSpots` tries forty places on a ring 24 to 48 blocks away (measured flat) and keeps the best one by
`WatcherRules.score`. A place must be off to one side of where the player looks (30 to 140 degrees), with room for a
body on dry, solid ground. The server rejects leaves, a drop of more than 12 blocks or a rise of more than 24.
The player must have a clear view of the head or chest, so intervening leaves can hide it. Under open sky it stands on the surface beneath any trees; under a ceiling (the
Nether, caves) on the highest standing place near the player's height. Higher ground than the player (a hilltop), trees
at its side (a treeline), open sky, the middle of the distance band and the side of the view all count for a place.
The search skips any spot or sight line crossing a chunk that is still generating.
It changes nothing. The figure faces the player.

## The figure

Everything here is client-side, in `client/watcher/`.

- **The model.** `WatcherFigure` feeds a standalone state to the vanilla player renderer.
  The figure has no collision, AI or sound. The crosshair cannot target it.
- **The ink.** `InkCopyQueue` tints the vanilla model and its clothing nearly black with a trace of violet.
  The stranger has a minimum block light of four. The double rises from four to nine as you stare. It casts no shadow and carries
  no nameplate, flame, leash or equipment. Neither form emits particles, even during a stare or retreat.
- **Its movement.** At first only the head turns to follow the player's eyes. During
  the walk, the shoulders turn into the step while the head stays trained on the player.
  The figure can step sideways or walk backwards. `WatcherFigure` poses the body after
  each step, so following a moving player's eyes cannot steer it off the route.

### What sends it away

A watcher placed outside the screen waits for its first sighting. Once the figure enters the
camera's field of view and its head or chest is visible, the sighting has begun. A tree, wall
or corner that hides both points ends it, as does turning far enough for the whole body to leave
the screen. Looking back shows the empty spot. There is no puddle, splash or lingering sound.

`InkWatchers` makes this decision while preparing the frame, using the actual camera and the
world's visual block shapes. The server receives no information about what the player saw.

Hold your gaze within seven degrees of the figure for about three and a half
seconds and it starts walking, even if you're watching through a spyglass.
Easing your aim away lets the count fall slowly, but six seconds on screen is enough
on its own. Closing five blocks from the first sighting or getting within sixteen
blocks also starts the retreat. Once it starts, changing your aim cannot stop it.

`WatcherRetreat` searches nearby loaded terrain once. It looks for a short route
to a spot where the camera loses both head and chest. A straight four-block walk
takes about 1.6 seconds. The figure can step up or down
one block, checks for dry footing and headroom, and avoids cutting through corners.
On open ground it backs away and vanishes after a few strides. A trapped figure
vanishes where it stands. Even if the player follows, the figure disappears when
the path ends or becomes blocked.

Coming within ten blocks, swinging or using another item toward the watcher ends the sighting immediately.
The watcher expires after 40 to 80 seconds even if unseen. Pausing single-player freezes
the encounter, including the stare timer. Death, a world change or disconnect clears it.

## Review and checks

In a world with commands enabled, operators can use `/ew watcher shape ahead` for the stranger and `/ew watcher self ahead`
for their own double. Both bypass the trail and timer rules for review and still need a valid place.
Omit `ahead` to put the figure off to one side. `/ew watcher status` shows your wins, the
odds per roll, the average wait and what stops a sighting now.

- `WatcherContractTest` (`checkInkWatchers`, part of the build) checks the odds and restrictions,
  both human forms, the fourth-win split, packet IDs, placement, retreat triggers and permanent disappearance.
- `WatcherTrailSmoke` uses a winning roll and advances the live schedule through a first win,
  a duplicate win, the rest interval, a spectator delay and the fourth victory. A second,
  scripted player stands nearby to check private delivery and independent progress.
- `InkWatcherSmoke` (`tools/ink_watcher_smoke.init.gradle`) opens a hidden, muted client in a
  disposable flat world. It verifies that a legacy mob packet resolves to the stranger, sends both
  human forms and checks that neither world gains an entity. It tests approach, a spyglass stare,
  pausing mid-stare, walking behind a wall and turning away. Both loss-of-sight tests return to the original position
  and verify that the figure stays gone. The retreat tests measure walking speed and gaze
  through both forms' walks behind an oak, a raised path and open ground. They also
  block a route mid-walk and trap a figure on a single block. Stills land in
  `build/ink-watcher-smoke/screenshots/`. Add `-PwatcherRecord` for both oak sequences
  at 20 fps, from `walk-0000.png` through `walk-0239.png`.
