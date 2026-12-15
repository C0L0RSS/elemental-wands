# Fractured Guardian — texture study 02

The approved 132-cube, 38-bone model with its first material pass. Geometry,
pivots, bone hierarchy, and dimensions are preserved exactly from `../v1`.

## Review artifacts

- `preview.html`: offline WebGL view of the actual textured model. Front, side,
  back, orbit, zoom, turntable, and a clay comparison toggle are available.
- `model-review.png`: four actual model views rendered from the same UV data.
- `fractured_guardian.bbmodel`: editable GeckoLib project with embedded texture.
- `fractured_guardian.geo.json`: matching geometry export with per-face UVs.
- `fractured_guardian.png`: original imagegen texture atlas, copied unchanged.
- `materials.json`: per-face material/UV assignments and intended magic regions.
- `imagegen-prompt.txt`: exact prompt used with the built-in imagegen tool and
  `../v1/approved-concept.png` as the material reference.
- `validation.json`: geometry preservation, UV, and texture verification results.

## Material direction

Gray mineral stone with varied clustered values; darker recesses and undersides;
muted olive moss on selected upper ledges and sheltered edges; worn spiral,
angular, and broken carvings on a few shoulder/forearm/back plates; pale magical
eye slits and two branching chest fractures. The 16 atlas tiles are reusable
material swatches. Most faces take different padded samples at a similar texel
density. Carvings and eye details use deliberate dedicated UV regions.

The atlas was made with the built-in imagegen tool. The original PNG is retained
without raster editing. The requested 1024×1024 atlas was returned at 1254×1254
RGB, so the project and geometry dimensions match the actual returned image.
## Runtime source

`tools/prepare_guardian_assets.py` reads this geometry and atlas. It creates
1024 × 1024 RGBA copies, rescales UVs, extracts a glow mask and generates
crack textures. Preserve the original 1254 × 1254 editing project.
The review shader approximates emissive pixels. For the animation inputs and
runtime renderer, see [Guardian combat](../../../docs/reference/guardian-combat.md#code-and-art-ownership).

## Regeneration

```sh
python3 texture-model.py
python3 render_preview.py
```

Requires Python, Pillow, and NumPy. The first script changes model UV/material
data only; it does not regenerate/edit the atlas or geometry. Both scripts
overwrite outputs in this directory, so preserve manual source edits first.

## Checks

All 792 faces have nondegenerate UVs padded inside their assigned material tile.
Embedded PNG bytes match the atlas file; model/export dimensions match the PNG;
the approved geometry and hierarchy are unchanged. The actual textured model
was visually reviewed in the depth-buffered renders and WebGL preview.
Blockbench 5.1.3 with GeckoLib recognized the textured project, 132 cubes,
and the embedded 1254×1254 atlas after a temporary UI timeout.
