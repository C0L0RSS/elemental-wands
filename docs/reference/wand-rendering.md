# Wand rendering

The wand has coarse-pixel twisted wood, a tapered joined bottom and a compact
glass cube. A patterned core rotates inside the stationary glass with eight
drifting motes. Keep the stepped silhouette and jagged wrapping branch.

Held views use the enlarged pose approved during iteration. The hotbar/inventory
shows the upper wand and glass at a readable size, with animation. Dropped items
and item frames have independent display transforms. Do not solve GUI cropping
by changing the actual held mesh or shortening the wand.

## Core colors

Match the core to the materials in the [live spells](art-and-assets.md#find-the-live-asset).
Fire has a pale hot center and orange flame tips. Wind curls pearl white over
pale blue. Stone uses the chipped gray courses of [Quarry Stone](art-and-assets.md#stone-textures).
Nature has a pink bloom among green leaves with gold pollen. Space has a dark
eclipse, a violet and magenta rim and cold starlight.

Each element in `art/wand/design.json` paints two 8×8 tiles in one column of
`textures/wand/cores.png`. The X faces use `sideRows` so the pattern continues
around the corners as the core turns. Other faces use `rows`. Unbound quartz
reuses one tile. The motes sample the white lower-right texel and take their
tint from `particleColor`.

The elemental cores and motes use the opaque beacon render layer. It keeps
the painted face shading visible as the wand turns and writes depth before
the glass blends. The quartz core keeps its directional shading.

## Sources and owners

- `art/wand/design.json`: reusable geometry, material and palette source.
- `tools/prepare_wand_assets.py`: exports the wood meshes and three textures;
  `--check` verifies generated assets without replacing them.
- `client/wand/WandMesh`: mesh loading, full/GUI transforms, bounds and face output.
- `client/wand/WandRenderer`: core rotation, contained motes and glass submission.
- `client/wand/WandItemModel`: affinity selection and Fabric model registration.
- `models/item/fractured_wand.json`: display poses and legacy sprite fallback.

Java paths are relative to `src/main/java/com/anton/elementalwands/`; model and
texture paths are inside `src/main/resources/assets/elementalwands/`.

## Constraints worth preserving

The exporter unions intersecting wood boxes into an exterior shell to avoid
coplanar face flicker. The GUI mesh is clipped and capped separately. Keep shell
winding, bounds, and volume verification when changing geometry.

Glass uses one outward-facing shell, drawn after its contents. Do not add
coincident transparent shells to simulate reflections. Keep the animated core
and motes entirely inside the glass across their full movement range.

Thornbite uses the existing Nature workshop palette: bright leaf/root greens,
pink petals with violet at the jaw base, and golden teeth/healing accents, over
the same neutral pixel-grain material as the seed and flower models. Its icon
matches that palette.

Thornbite submits its flytrap and braided stem together from the actual held-wand
tip transform. The smaller mouth grows out from that socket, takes a curve on the
casting-hand side toward the committed contact, then shrinks back into the current
wand tip. Turning or moving cannot leave the returning jaw at the player's eye.
The client-only projection adapter matches first-person hand and world FOVs;
GUI, dropped, and offhand wands must not emit the main-hand spell. Third-person
geometry uses world depth; the first-person hand pass explicitly clips covered
stem segments and mouths. Near-camera scaling keeps the mouth out of the lens.
The owning player's culling bounds include the bite so it remains visible when
the hand is just outside the view. Server hit tests keep their committed aim.

Held wands use the holder's affinity. The affinity attachment synchronizes to
tracking clients; do not color every remote wand using the local player's state.
Unheld world items are neutral quartz. GUI holder fallback and per-draw immutable
state must not leak colors between successive items.

Wand stacks carry ultimate charge in custom data. Spell cooldowns and Waylay
Dash recharge are synchronized from the holder. `AbstractWandItem` suppresses
Fabric's component-update equip animation so a charge update keeps the held
wand steady.

The old flat wand sprite remains a particle/fallback asset. The three new wand
textures are separate from the established spell/HUD PNG count contract.

Run the exporter check and the native wand fixture in [testing](testing.md).
Native screenshots are stronger evidence than the browser concept, but simulated
remote holders do not replace an actual two-client appearance test.
