# Fractured Guardian animation study 03

The [version 4 builder](../v4-expressive/README.md) imports this study's
`build_animations.py` and `preview_motion.py`. Keep both. The version 3
animation JSON and Blockbench project are earlier examples. The game
exporter reads the later merged clips. The beam is a rehearsal move.

After generating the local viewer, open `preview.html` to orbit, switch clips, pause, replay, and scrub their timeline.
`animation-review.png` is a pose sheet from the actual mesh; `motion-validation.json`
records floor-clearance samples. These previews are separate from Lunar testing.

Run `python3 build_animations.py` to regenerate animation data and the Blockbench
project. Run `python3 preview_motion.py` to verify motion and regenerate previews.
The Blockbench keyframe signs match the installed GeckoLib plugin's JSON importer.

See [Guardian combat](../../../docs/reference/guardian-combat.md#code-and-art-ownership) for the export order.
