package com.anton.elementalwands.watcher;

import com.anton.elementalwands.world.ReadyTerrain;
import net.minecraft.block.BlockState;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.Heightmap;
import net.minecraft.world.RaycastContext;

/**
 * Finds where a watcher stands: candidates on a ring round the player, each read from the world (ground, room, sight
 * line, sky, trees) and judged by {@link WatcherRules#score}. Reading only: it places nothing and loads no chunk.
 */
final class WatcherSpots {
    /** Candidates tried per search. */
    private static final int TRIES = 40;

    private WatcherSpots() {}

    /** A chosen place: where its feet go, the way its body faces (toward the player), and what it scored. */
    record Found(Vec3d feet, float yaw, double score) {}

    static Found find(ServerPlayerEntity player, boolean ahead, Random random) {
        ServerWorld world = player.getEntityWorld();
        Vec3d feet = player.getEntityPos(), eye = player.getEyePos();
        double look = Math.toRadians(player.getYaw());
        // Minecraft's yaw 0 faces +Z; its forward is (-sin, cos).
        double lookX = -Math.sin(look), lookZ = Math.cos(look);
        Found best = null;
        for (int i = 0; i < TRIES; i++) {
            double off = ahead ? (random.nextDouble() * 2 - 1) * WatcherRules.AHEAD
                    : (WatcherRules.MIN_OFF + random.nextDouble() * (WatcherRules.MAX_OFF - WatcherRules.MIN_OFF)) * (random.nextBoolean() ? 1 : -1);
            double distance = WatcherRules.NEAR + random.nextDouble() * (WatcherRules.FAR - WatcherRules.NEAR);
            double a = Math.toRadians(off);
            double dx = lookX * Math.cos(a) - lookZ * Math.sin(a), dz = lookX * Math.sin(a) + lookZ * Math.cos(a);
            int x = MathHelper.floor(feet.x + dx * distance), z = MathHelper.floor(feet.z + dz * distance);
            if (world.getChunkManager().getWorldChunk(x >> 4, z >> 4) == null) continue;
            BlockPos stand = ground(world, x, z, feet.y);
            if (stand == null || !world.getWorldBorder().contains(stand)) continue;
            Vec3d at = new Vec3d(x + .5, stand.getY(), z + .5);
            double flatX = at.x - feet.x, flatZ = at.z - feet.z, flat = Math.hypot(flatX, flatZ);
            double offNow = Math.toDegrees(Math.acos(Math.clamp((flatX * lookX + flatZ * lookZ) / Math.max(1e-6, flat), -1, 1)));
            BlockState under = world.getBlockState(stand.down());
            boolean ground = under.isSideSolidFullSquare(world, stand.down(), Direction.UP) && !under.isIn(BlockTags.LEAVES)
                    && under.getFluidState().isEmpty();
            boolean room = clear(world, stand) && clear(world, stand.up());
            if (!ground || !room || !seen(world, player, eye, at)) continue;
            var spot = new WatcherRules.Spot(flat, offNow, at.y - feet.y, true, true, true,
                    world.isSkyVisible(stand.up()), trees(world, stand));
            double score = WatcherRules.score(spot, ahead);
            if (score <= 0) continue;
            // A little chance in the choice, so the same field does not always give the same spot.
            score += random.nextDouble() * .2;
            if (best == null || score > best.score) {
                float yaw = (float) Math.toDegrees(Math.atan2(feet.z - at.z, feet.x - at.x)) - 90;
                best = new Found(at, yaw, score);
            }
        }
        return best;
    }

    /**
     * The block a figure would stand in at a column: on the surface under open sky where that is near the player's
     * height (trees ignored, so it stands among them rather than on them); otherwise the highest standing place near the
     * player's height (under a ceiling, in the Nether or a cave).
     */
    private static BlockPos ground(ServerWorld world, int x, int z, double feetY) {
        int top = world.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, x, z);
        if (!world.getDimension().hasCeiling() && top - feetY >= WatcherRules.LOWEST && top - feetY <= WatcherRules.HIGHEST)
            return new BlockPos(x, top, z);
        int from = MathHelper.floor(feetY + WatcherRules.HIGHEST), to = MathHelper.floor(feetY + WatcherRules.LOWEST);
        var pos = new BlockPos.Mutable(x, from, z);
        for (int y = from; y >= to; y--) {
            pos.setY(y);
            if (clear(world, pos) && clear(world, pos.up()) && !world.getBlockState(pos.down()).getCollisionShape(world, pos.down()).isEmpty())
                return pos.toImmutable();
        }
        return null;
    }

    private static boolean clear(ServerWorld world, BlockPos pos) {
        BlockState state = world.getBlockState(pos);
        return state.getCollisionShape(world, pos).isEmpty() && state.getFluidState().isEmpty();
    }

    /** Whether the player's eyes can see its head or its chest. Leaves and glass are what the eye stops at, as drawn. */
    private static boolean seen(ServerWorld world, ServerPlayerEntity player, Vec3d eye, Vec3d feet) {
        // Both endpoints may be loaded across a gap. A sighting never requests terrain to trace a ray.
        if (!ReadyTerrain.along(world, eye, feet)) return false;
        for (double h : new double[]{WatcherRules.EYES, WatcherRules.CHEST}) {
            Vec3d to = feet.add(0, h, 0);
            var hit = world.raycast(new RaycastContext(eye, to, RaycastContext.ShapeType.VISUAL, RaycastContext.FluidHandling.NONE, player));
            if (hit.getType() == HitResult.Type.MISS || hit.getPos().squaredDistanceTo(to) < .25) return true;
        }
        return false;
    }

    /** Trunks or leaves at its side: the edge of a wood. */
    private static boolean trees(ServerWorld world, BlockPos stand) {
        var pos = new BlockPos.Mutable();
        for (int dx = -3; dx <= 3; dx += 3) for (int dz = -3; dz <= 3; dz += 3) for (int dy = 0; dy <= 4; dy += 2) {
            if (dx == 0 && dz == 0) continue;
            pos.set(stand.getX() + dx, stand.getY() + dy, stand.getZ() + dz);
            var chunk = world.getChunkManager().getWorldChunk(pos.getX() >> 4, pos.getZ() >> 4);
            if (chunk == null) continue;
            BlockState state = chunk.getBlockState(pos);
            if (state.isIn(BlockTags.LOGS) || state.isIn(BlockTags.LEAVES)) return true;
        }
        return false;
    }
}
