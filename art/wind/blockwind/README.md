# Block wind study

This study covers the original Wind scenes. The game draws them through
`client/blockwind/`. For Orbiting Blades, Boomerang Blade and Cloud Nine,
see `WindTrickFx` in that package. The atlas at `textures/blockwind.png`
matches `textures/misc/blockwind.png` in the mod. See the
[asset guide](../../../docs/reference/art-and-assets.md#source-ownership).

The scene check runs from the tracked sources. The server and screenshot
commands also need the local `index.html`, which is ignored by Git. A fresh
checkout lacks the viewer page.

```sh
python3 art/wind/blockwind/serve.py          # http://127.0.0.1:8348/blockwind/ (caching off)
node art/wind/blockwind/check.mjs [scene ...] # geometry + cube budget check
node art/wind/blockwind/shot.mjs <scene> <t> [cam] [out.png] ["dist=6&yaw=1&pitch=.3&dusk=1"]
```

| File | Owns |
| --- | --- |
| `engine.js` | Math, noise, `Mesh.box`, WebGL renderer; see-through air cubes sort back to front |
| `kit.js` | `cube`, `streak`, `puff`, `blade`, `ring`, `wisp`, `spiral`, `motes`, the `dagger` and `wings` models, figures, terrain |
| `scenes/*.js` | Sky Shear, Waylay Dash, Updraft, Gale Daggers, Zephyr Strike, and the kit gallery |
| `textures/` | The painted `blockwind.png` atlas (8 bands × 4 frames), its builder and source painting |
| `placeholder/` | Flat stand-in atlas, used only if `textures/blockwind.png` is missing |

Scene contract, determinism and camera conventions are the Fire study's (see its README). Wind-specific
rules: air is see-through and fades by shrinking and thinning; only blade rims and dagger metal are solid.
Fast air is stretched streaks, slow air is puffy clusters. Thin streaks under about 0.1 block read as wires
and loose solid cubes read as debris, so trails use chunky streaks or fainter echoes of the shape itself.
