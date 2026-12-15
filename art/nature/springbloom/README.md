# Springbloom design source

Springbloom pad and pod models, exported by
`tools/prepare_springbloom.mjs` into the runtime meshes. The browser page remains
a design viewer; use the native client/server fixtures for game verification.

`model.js` authors a stemless flower resting on the floor, a broad, shallow yellow
voxel bubble, spreading basal leaves, its compact thrown pod, and its
opening/wilt poses using the existing Nature workshop palette and
mesh primitives. One unit is one Minecraft block. The open golden landing center
is 0.6875 blocks high; low petals and leaves now sit directly on the ground.
The flower stays rigid during a bounce; a brief pollen burst marks the launch.
The flower spans roughly 2.25 blocks. Revision 03 flattens the bubble, thickens
and broadens its basal leaves, and removes bounce compression at the user's request.

The original review page lived in ignored `.local-previews/springbloom/`.
Use the [Nature reference](../../../docs/reference/spells.md#nature) and
`SpringbloomRules` for activation and timing. Players can run into the pad
from the side as well as land on it. The model viewer only demonstrates poses.

`clipped-mesh.js` partitions each authored cuboid into nine world-block columns,
with closed cut faces. The exporter includes full pad/wilt meshes and the clipped
pieces. Runtime block-state masks select exactly the same columns for rendering
and collision. A blocked neighbor removes that section; it does not reject the
whole flower. Center support and headroom remain required.
