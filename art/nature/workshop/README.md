# Nature workshop — model sources and earlier studies

## Inputs used by the game

- `models.js` supplies the winged seed. `sentryBloom.js` supplies the normal
  and grown stems and the loaded, fired and wilting heads of Sentry Bloom.
- `engine.js` supplies mesh helpers shared with [Springbloom](../springbloom/README.md).
  Keep the seed and flower models aligned with their sockets in the game.
- `node tools/prepare_nature_models.mjs --check` compares the exports, including
  the shared `nature/meshes.json`. The exporter still includes Entangle wraps
  and the old tree layout.

Use [block nature](../blocknature/README.md) for petals, leaves and pollen.
The [Nature spell reference](../../../docs/reference/spells.md#nature)
describes the current kit. Full Bloom is the ultimate. Its saved ID is
`overgrowth`.

## Earlier studies

The September workshop showed Entangle on a player, spider and Guardian,
climbing vines, roots and a healing oak. The oak study used full blocks,
heartwood and flowering leaves. The approved silhouette was nine blocks high
with branches reaching four blocks in each direction, staggered crowns and
an eleven-block spread. Keep `TREE_BLOCKS` for the retained oak and its test.
The current wand does not cast it.

`guardian.json` is a scale reference for the workshop. Use the
[Guardian export pipeline](../../../docs/reference/guardian-combat.md#code-and-art-ownership)
for the boss.
