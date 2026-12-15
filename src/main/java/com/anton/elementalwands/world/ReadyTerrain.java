package com.anton.elementalwands.world;

import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.WorldView;

/** A server loading ticket can arrive before a chunk finishes generating. Never wait on it for an effect. */
public final class ReadyTerrain {
    private ReadyTerrain() {}

    public static boolean at(WorldView world, BlockPos pos) {
        return world instanceof ServerWorld server
                ? server.getChunkManager().getWorldChunk(pos.getX() >> 4, pos.getZ() >> 4) != null
                : world.isChunkLoaded(pos);
    }

    /** Inclusive rectangle of block coordinates, for bounded patrol, sight and spell checks. */
    public static boolean covers(ServerWorld world, int x0, int z0, int x1, int z1) {
        var chunks = world.getChunkManager();
        int lastX = Math.max(x0, x1) >> 4, lastZ = Math.max(z0, z1) >> 4;
        for (int cx = Math.min(x0, x1) >> 4; cx <= lastX; cx++)
            for (int cz = Math.min(z0, z1) >> 4; cz <= lastZ; cz++)
                if (chunks.getWorldChunk(cx, cz) == null) return false;
        return true;
    }

    /** Include the slight extension past each endpoint used by the block raycast. */
    public static boolean along(ServerWorld world, Vec3d from, Vec3d to) {
        return along(world, from, to, 0);
    }

    public static boolean along(ServerWorld world, Vec3d from, Vec3d to, double margin) {
        double x = Math.abs(to.x - from.x) * 1.0e-7 + margin;
        double z = Math.abs(to.z - from.z) * 1.0e-7 + margin;
        return covers(world, MathHelper.floor(Math.min(from.x, to.x) - x), MathHelper.floor(Math.min(from.z, to.z) - z),
                MathHelper.floor(Math.max(from.x, to.x) + x), MathHelper.floor(Math.max(from.z, to.z) + z));
    }
}
