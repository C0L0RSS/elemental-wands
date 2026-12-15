# Block space study

This study covers the original Space scenes. The game draws them through
`client/blockspace/`. For Shell Game and Déjà Vu,
see `StarlingFx` and `ClockFx` in that package. The atlas at `textures/blockspace.png`
matches `textures/misc/blockspace.png` in the mod. See the
[asset guide](../../../docs/reference/art-and-assets.md#source-ownership).

The scene check runs from the tracked sources. The server and screenshot
commands also need the local `index.html`, which is ignored by Git. A fresh
checkout lacks the viewer page.

```sh
python3 art/space/blockspace/serve.py          # http://127.0.0.1:8349/blockspace/ (caching off)
node art/space/blockspace/check.mjs [scene ...] # geometry + piece budget check
node art/space/blockspace/shot.mjs <scene> <t> [cam] [out.png] ["dist=6&yaw=1&pitch=.3&dusk=1"]
python3 art/space/blockspace/textures/build_atlas.py --check
```

| File | Owns |
| --- | --- |
| `engine.js` | Math, noise, `Mesh.box`, WebGL renderer; glass sorts back to front and keeps texels down to a 0.1 alpha cutoff |
| `kit.js` | `piece`, `plate`, `core`, `ring`, `inflow`, `spill`, `stars`, `chase`, `slit`, `shell`, `star`, `rift`, `poof`, `boltHead`, the Astral orb and Gravity Bomb models, figures, terrain |
| `scenes/*.js` | Singularity Bolt, Blink Rift, Astral Double, Gravity Well, Hollow Purple, and the kit gallery |
| `textures/` | The painted `blockspace.png` atlas (8 bands × 4 frames), its builder and source painting |
| `placeholder/` | A generated stand-in atlas, used only if `textures/blockspace.png` is missing |
| `scenery/` | Preview-only white, grass and dirt tiles |

Scene contract, determinism and camera conventions are the Fire study's (see its README). Space-specific rules:
glass and nebula pieces are always see-through and carry their own alpha (frame and stars opaque, interior about
60%); void, rim, amethyst, blue, red and starlight are solid. Space falls inward: streams accelerate toward a core,
stretch along the fall and shrink to nothing on arrival; only bursts move outward, and briefly. Keep pieces few and
large, because hundreds of small cubes read as noise. Coronas and the Blink slit turn to face the camera so they never
go edge-on.
