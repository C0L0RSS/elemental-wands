# Gathered Mass model

Original custom 3D mesh with 18 separately animated rock fragments and 468 beveled
polygon faces. The JSON is shared with the Minecraft renderer; the OBJ is an
editable export. The preview uses the exact mesh and a local copy of the approved
Stone texture, with charge controls and rotation. It is not gameplay footage.

`tools/build_stone_cluster_model.py` writes both the editable exports here
and `models/entity/stone_cluster.json` in the resource pack. `StoneClusterRenderer`
reads that resource and `textures/block/stone_spike.png`. The local texture
is a preview copy. `tools/prepare_spell_icons.py` owns the Gathered Mass icon.
See [Art and assets](../../../docs/reference/art-and-assets.md#source-ownership).
