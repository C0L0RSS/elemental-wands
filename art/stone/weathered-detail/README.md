# Weathered stone detail revision

The earlier grain-only refinement did not look different enough to the user.
This revision authors broken stone layers, chipped slab edges, recessed crevices,
directional armor shading and blade fractures, with stronger clustered grain.

`before-after.png` compares the actual initial gray assets with this revision;
`contact-sheet.png` shows the textures at this revision. Armor is a flat
vanilla UV projection, not an in-game screenshot. The gray design's geometry,
texture sizes and alpha silhouettes are preserved.

`tools/generate_stone_vfx_assets.py` owns the Stone materials. Its
`--replace` option writes to the mod. Preserve these comparison images when
reviewing a new pass. Current icons come from `tools/prepare_spell_icons.py`.
See [Art and assets](../../../docs/reference/art-and-assets.md#source-ownership).
