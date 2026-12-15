package com.anton.elementalwands.spring;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;

/**
 * Only loaded wellheads are indexed. The server and client each own a separate index.
 * In particular, hitting a crowd near a storage room never enumerates the room's chests.
 */
public final class SpringLocations {
    private final Long2ObjectOpenHashMap<Set<BlockPos>> wells = new Long2ObjectOpenHashMap<>();

    public void load(BlockEntity block, World world) {
        if (block instanceof SpringWellheadEntity && world.getRegistryKey() == World.OVERWORLD)
            remember(block.getPos());
    }

    void remember(BlockPos pos) {
        wells.computeIfAbsent(ChunkPos.toLong(pos), key -> new HashSet<>()).add(pos.toImmutable());
    }

    public void unload(BlockEntity block, World world) {
        if (!(block instanceof SpringWellheadEntity) || world.getRegistryKey() != World.OVERWORLD) return;
        long key = ChunkPos.toLong(block.getPos());
        var column = wells.get(key);
        if (column != null && column.remove(block.getPos()) && column.isEmpty()) wells.remove(key);
    }

    public void forget(long chunk) { wells.remove(chunk); }
    public void clear() { wells.clear(); }

    /** Cost is at most nine chunk keys plus any wells in those columns. Read only ready chunks. */
    public boolean inReach(World world, double x, double y, double z) {
        if (wells.isEmpty() || world.getRegistryKey() != World.OVERWORLD) return false;
        int minX = MathHelper.floor(x - SpringRules.REACH) >> 4;
        int maxX = MathHelper.floor(x + SpringRules.REACH) >> 4;
        int minZ = MathHelper.floor(z - SpringRules.REACH) >> 4;
        int maxZ = MathHelper.floor(z + SpringRules.REACH) >> 4;
        for (int cx = minX; cx <= maxX; cx++) {
            for (int cz = minZ; cz <= maxZ; cz++) {
                var column = wells.get(ChunkPos.toLong(cx, cz));
                if (column == null) continue;
                var chunk = world.getChunkManager().getWorldChunk(cx, cz);
                if (chunk == null) continue;
                for (var pos : column) {
                    if (SpringRules.inReach(x - pos.getX() - .5, y - pos.getY() - .5, z - pos.getZ() - .5)
                            && chunk.getBlockState(pos).isOf(SpringContent.WELLHEAD)) return true;
                }
            }
        }
        return false;
    }
}
