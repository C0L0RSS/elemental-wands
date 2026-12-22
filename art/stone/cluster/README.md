# Gathered Mass model

Original custom 3D mesh with 18 separately animated rock fragments and 468 beveled
polygon faces. The JSON is shared with the Minecraft renderer; the OBJ is an
editable export.

`tools/build_stone_cluster_model.py` writes both the editable exports here
and `models/entity/stone_cluster.json` in the mod. `StoneClusterRenderer`
reads the mesh and the texture identifier from that JSON. The
[Quarry Stone exporter](../../../docs/reference/art-and-assets.md#stone-textures)
writes the cracked `textures/entity/gathered_mass.png` and its local copy here.
`tools/prepare_spell_icons.py` owns the Gathered Mass icon.
