# Block Nature study

The browser scenes study the shapes and materials in
`client/blocknature/`. Copy `textures/blocknature.png` unchanged to
`textures/misc/blocknature.png`. The [Nature reference](../../../docs/reference/spells.md#nature)
describes the shipped effects. Check `BlockNatureEvents`, `BlockNatureEffects`
and `NatureFx` for the current triggers, including Overripe and Vine Swing.

## Open and reproduce

```powershell
py -3 art/nature/blocknature/make_page.py
py -3 art/nature/blocknature/serve.py
# http://127.0.0.1:8351/blocknature/
py -3 art/nature/blocknature/textures/build_atlas.py --check
node art/nature/blocknature/check.mjs
node art/nature/blocknature/shot.mjs flower .96 caster .local-previews/blocknature/flower-caster.png
node art/nature/blocknature/shot.mjs full-bloom .48 orbit .local-previews/blocknature/bloom-close.png "dist=8"
```

`index.html` is locally usable but ignored/untracked by `art/**/*.html`. `.gitignore` is unchanged. `make_page.py` reconstructs it from tracked `page-template.txt`. Take headless shots one at a time. `shot.mjs` detects Windows Chrome at `C:/Program Files/Google/Chrome/Application/chrome.exe`, then the existing macOS paths.

## Files and scene contract

The Wind engine is copied with atlas keys renamed. `engine.js` owns math, deterministic hash, oriented cuboids, face shade, camera clearance and WebGL; `shared.js` retains its figures and terrain. `kit.js` owns only Nature materials and pieces. `stage.js` assembles terrain, context and effects. `app.js` supplies play/pause, quarter speed, scrubbing, orbit drag/zoom, caster/target cameras and dusk. `check.mjs` samples all three cameras including event boundaries, checks finite vertices, texture keys, repeated-frame determinism and atlas cuboid budgets. Counts exclude context meshes and terrain.

Every scene exports `id, name, slot, duration, summary, notes, phases, area, budget, cameras, draw(m,t,ctx)`. World units are blocks, y is up, seconds are 20 ticks each. The caster faces +x. Draw output is a pure function of time and fixed seeds, with no accumulated simulation or random frame state. Piece orientation is world-relative; no billboards. All Nature pieces are opaque, lit and disappear by shrinking. `ctx.embers=false` removes optional Full Bloom gold kernels while preserving its wave. Near-eye clearance is inherited from Wind.

## Material and shape kit

Atlas: 64 x 128 RGBA, eight rows x four columns of 16 x 16 tiles. Nearest filtering, discrete value steps, clustered veins/folds/grain; no photographic noise or gradients. Foliage/bark/pink/violet/gold follow the approved mesh palette. Gold and sap shift selected highlights at 8 fps; structural materials hold steady.

| Row | Band | Role |
|---|---|---|
| 0 | leaf | Fresh leaf blades |
| 1 | darkleaf | Leaf undersides, removal, pad context |
| 2 | pink | Main petals, wave, impact |
| 3 | violet | Sparse petal variation |
| 4 | gold | Pollen kernels, mouth shot and launch |
| 5 | bark | Stem/ribbon material, available in gallery |
| 6 | sap | Shared healing leaves |
| 7 | cream | Pale spent petals / wilt |

Pieces: **petal** (two thick stepped slabs), **leaf** (three cuboids: blade, tip, raised vein), **pollen** (one kernel), **ribbon** (four bent-chain cuboids; gallery only), and raw **cube** material samples. Petals and leaves tumble with bounded deterministic orientation; no flat flash card. Healing uses six sap leaves spiralling up around the body with four gold kernels climbing between them, the face left open. Visual lifetimes (typically .3-.8 seconds) are design proposals; gameplay event times and reach come from the current Java.

## Study scenes and budgets

Budgets count atlas cuboids per displayed instance. Game timing and effect
counts come from Java. The study still shows a trail on the caster's Seed.
In the game only flower shots leave a trail.

| Scene | Cap | What to inspect |
| --- | ---: | --- |
| full-bloom | 260 | Low petal wave and drifting petals. The blessing takes effect at cast. |
| flower | 72 | Planting, head pivots, shots and wilt. Live heads shed pale petals as they wilt. |
| seed | 50 | Pod and impacts. The sample target fixes flight time for the viewer. |
| heals | 30 | Sap leaves and gold kernels around a player who regains health |
| springbloom | 70 | Launch, flight and removal. Use the orbit view for the full arc. |
| kit | 100 | Material and shape gallery, including the study ribbon |

## Approved models and scope

`context-data.js` contains a verbatim snapshot of approved `seed` and `sentry_head*` vertex arrays and `nature_seedling_*` block cuboids. `context.js` presents these without editing their source. Block context uses its face tint on a neutral material rather than reproducing the vanilla concrete-powder texture. Flower pose/stage presentation is illustrative. Springbloom's pad is a labeled stand-in matching its 1.5-wide/.6875-high collision envelope. The approved Thornbite flytrap and floating mark are not displayed or changed. Effects do not replace any of these models.

For the mesh sources, see the [Nature workshop](../workshop/README.md).
Regenerate the browser page locally. Its checks cover geometry, determinism
and camera views. Check appearance and performance in Minecraft.
