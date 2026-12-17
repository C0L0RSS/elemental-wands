package com.anton.elementalwands.world;

import com.anton.elementalwands.church.ChurchLayout;
import com.anton.elementalwands.church.GuardianChurchManager;
import com.anton.elementalwands.registry.ModBlocks;
import com.anton.elementalwands.hall.PyreGateLayout;
import com.anton.elementalwands.hall.PyreSealBlock;
import com.anton.elementalwands.spring.WildSpringStructure;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.structure.StructureStart;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.chunk.WorldChunk;

/** The map and journal share one three-dimensional discovery radius, measured in blocks. */
final class LandmarkEntrances {
    private static final int RADIUS = 27;

    static BlockPos entrance(GuardianChurchManager.Site church) {
        return ChurchLayout.at(church.anchor(), church.rotation, ChurchLayout.ARRIVAL);
    }

    static void discover(ServerPlayerEntity player, boolean nether) {
        var world = player.getEntityWorld();
        var here = player.getBlockPos();
        var chunks = new ArrayList<WorldChunk>();
        var starts = new HashMap<StructureStart, FieldDiscovery>();
        var churches = new HashSet<GuardianChurchManager.Site>();
        var registry = world.getRegistryManager().getOrThrow(RegistryKeys.STRUCTURE);
        for (int x = (here.getX() - RADIUS) >> 4; x <= (here.getX() + RADIUS) >> 4; x++) {
            for (int z = (here.getZ() - RADIUS) >> 4; z <= (here.getZ() + RADIUS) >> 4; z++) {
                var chunk = world.getChunkManager().getWorldChunk(x, z);
                if (chunk == null) continue;
                chunks.add(chunk);
                if (!nether) churches.addAll(GuardianChurchManager.sitesInChunk(x, z));
                for (var ref : chunk.getStructureReferences().entrySet()) {
                    var id = registry.getId(ref.getKey());
                    if (id == null) continue;
                    for (var place : FieldDiscovery.PLACES) {
                        if ((place.source == FieldDiscovery.Source.NETHER) != nether || !place.matches(id)) continue;
                        for (long origin : ref.getValue()) {
                            var source = world.getChunkManager().getWorldChunk(ChunkPos.getPackedX(origin), ChunkPos.getPackedZ(origin));
                            if (source == null) continue;
                            var start = source.getStructureStart(ref.getKey());
                            if (start != null && start.hasChildren()) starts.put(start, place);
                        }
                    }
                }
            }
        }

        for (var church : churches) {
            if (church.phase != GuardianChurchManager.Phase.BUILDING)
                discoverWithinReach(player, FieldDiscovery.CHURCH, entrance(church));
        }
        starts.forEach((start, place) -> {
            if (place == FieldDiscovery.WILD_SPRING && !WildSpringStructure.hasWellhead(world, start)) return;
            var at = StructureArrival.template(registry.getEntry(start.getStructure()), start);
            discoverWithinReach(player, place, at != null ? at : start.getBoundingBox().getCenter());
        });

        // Unregistered ritual builds and active player portals have no structure start.
        var markers = new EnumMap<FieldDiscovery, List<BlockPos>>(FieldDiscovery.class);
        for (var chunk : chunks) collectMarkers(chunk, nether, here, markers);
        markers.forEach((place, positions) -> {
            positions.sort(Comparator.comparingDouble(here::getSquaredDistance));
            if (place == FieldDiscovery.CROSSING)
                TravelAtlas.data(player).putLong("portal", positions.getFirst().asLong());
            var standalone = new ArrayList<BlockPos>();
            for (var pos : positions) {
                // A ritual block inside a generated landmark must not create a second discovery radius.
                if (starts.entrySet().stream().anyMatch(entry -> entry.getValue() == place
                        && entry.getKey().getBoundingBox().contains(pos))) continue;
                if (standalone.stream().anyMatch(other -> other.isWithinDistance(pos, place.mergeRadius()))) continue;
                standalone.add(pos);
                // The crest can load before its structure start. Measure from the bridge in both paths.
                if (place == FieldDiscovery.GATE) {
                    var facing = world.getBlockState(pos).get(PyreSealBlock.FACING);
                    var stand = pos.offset(facing, PyreGateLayout.STAND[2] - PyreGateLayout.SEAL[2])
                            .up(PyreGateLayout.STAND[1] - PyreGateLayout.SEAL[1]);
                    discoverWithinReach(player, place, stand);
                } else BossTrail.seen(player, place, pos);
            }
        });
    }

    private static void discoverWithinReach(ServerPlayerEntity player, FieldDiscovery place, BlockPos entrance) {
        if (entrance.getSquaredDistance(player.getBlockPos()) <= RADIUS * RADIUS)
            BossTrail.seen(player, place, entrance);
    }

    private static FieldDiscovery marker(Block block, boolean nether) {
        if (nether) return block == ModBlocks.PYRE_SEAL ? FieldDiscovery.GATE : null;
        if (block == Blocks.NETHER_PORTAL) return FieldDiscovery.CROSSING;
        if (block == ModBlocks.MAUSOLEUM_VEIL) return FieldDiscovery.GRAVEYARD;
        if (block == ModBlocks.STORM_GONG) return FieldDiscovery.AERIE;
        // The portal threshold registers the rotated church entrance with GuardianChurchManager.
        return null;
    }

    private static void collectMarkers(WorldChunk chunk, boolean nether, BlockPos here,
            Map<FieldDiscovery, List<BlockPos>> markers) {
        var column = chunk.getPos();
        var sections = chunk.getSectionArray();
        int first = Math.max(0, chunk.getSectionIndex(here.getY() - RADIUS));
        int last = Math.min(sections.length - 1, chunk.getSectionIndex(here.getY() + RADIUS));
        for (int i = first; i <= last; i++) {
            var section = sections[i];
            if (section.isEmpty() || !section.hasAny(s -> marker(s.getBlock(), nether) != null)) continue;
            int baseY = chunk.sectionIndexToCoord(i) << 4;
            for (int y = 0; y < 16; y++) for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
                var place = marker(section.getBlockState(x, y, z).getBlock(), nether);
                if (place == null) continue;
                var pos = new BlockPos(column.getStartX() + x, baseY + y, column.getStartZ() + z);
                if (pos.getSquaredDistance(here) <= RADIUS * RADIUS)
                    markers.computeIfAbsent(place, unused -> new ArrayList<>()).add(pos);
            }
        }
    }
}
