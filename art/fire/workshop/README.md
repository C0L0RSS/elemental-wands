# Fire workshop 05 — retained sprite sources

The current Fire spells use [block fire](../blockfire/README.md). For a
meteor change, start at `client/blockfire/MeteorFx`. The workshop's curved
flame strips and exported meteor mesh belong to the earlier design.

## What still depends on this folder

`tools/prepare_fire_assets.py` reads `custom-art.json`, its original atlases
and `meteor-model.json`. It writes particle frames and definitions, entity
sheets, fire blocks and the old mesh. Breaking a Flashover ember still uses
the ember frames. Keep the inputs even when an output has no live renderer.

Use `python3 tools/prepare_fire_assets.py --check` to compare the exports.
Running the script without `--check` replaces files and can remove frames.
For the shared atlas and each spell's current visual owner, see
[Art and assets](../../../docs/reference/art-and-assets.md#source-ownership).

## Export inputs

Keep `textures/custom/fire-atlas-v2.png` and
`textures/custom/meteor-wall-atlas-v3.png` with the two JSON inputs.
The retired browser demo and comparison frames are archived separately.
