package com.anton.elementalwands.client.watcher;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.function.Predicate;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;

/** A short walk on loaded terrain. The figure never needs an entity or a navigation ticket. */
final class WatcherRetreat {
    private static final int MAX_STEPS = 7, OPEN_STEPS = 4;
    private static final int WALK_TICKS = 8, DIAGONAL_TICKS = 11, RISE_TICKS = 3;
    private static final int[][] DIRECTIONS = {{1,0}, {-1,0}, {0,1}, {0,-1}, {1,1}, {-1,1}, {1,-1}, {-1,-1}};
    private record Step(BlockPos at, Step parent, int depth) {}
    private final ArrayDeque<BlockPos> route = new ArrayDeque<>();
    private BlockPos from;
    private int ticks;

    private WatcherRetreat(Step end) {
        while (end.parent != null) {
            route.addFirst(end.at);
            end = end.parent;
        }
        from = end.at;
    }

    /** Prefer the first reachable break in sight. On an exposed plain, break sideways and away. */
    static WatcherRetreat find(ClientWorld world, Vec3d feet, Vec3d camera, Predicate<Vec3d> hidden) {
        var start = new Step(BlockPos.ofFloored(feet), null, 0);
        var queue = new ArrayDeque<Step>();
        var seen = new HashSet<BlockPos>();
        queue.add(start);
        seen.add(start.at);
        Step fallback = start;
        double best = 0;
        Vec3d away = feet.subtract(camera).multiply(1, 0, 1).normalize();
        while (!queue.isEmpty()) {
            Step current = queue.removeFirst();
            if (current.depth >= MAX_STEPS) continue;
            for (int[] d : DIRECTIONS) {
                BlockPos to = current.at.add(d[0], 0, d[1]);
                if (!world.isChunkLoaded(to) || !world.getWorldBorder().contains(to)) continue;
                if (!clear(world, to)) to = to.up();
                else if (!floor(world, to.down())) to = to.down();
                if (seen.contains(to) || !passable(world, current.at, to)) continue;
                Vec3d target = Vec3d.ofBottomCenter(to);
                Vec3d offset = target.subtract(feet);
                double outward = offset.dotProduct(away);
                if (outward < -1) continue;
                seen.add(to);
                var step = new Step(to, current, current.depth + 1);
                if (hidden.test(target)) return new WatcherRetreat(step);
                double sideways = Math.abs(offset.x * away.z - offset.z * away.x);
                double score = sideways + .6 * outward - .25 * Math.abs(offset.y);
                if (step.depth <= OPEN_STEPS && score > best) {
                    best = score;
                    fallback = step;
                }
                queue.addLast(step);
            }
        }
        return new WatcherRetreat(fallback);
    }

    /** The route only depends on footing and cover. A blocked or finished route ends the sighting. */
    Vec3d advance(ClientWorld world) {
        BlockPos to = route.peekFirst();
        if (to == null || !passable(world, from, to)) return null;
        Vec3d a = Vec3d.ofBottomCenter(from), b = Vec3d.ofBottomCenter(to);
        int duration = a.y != b.y ? WALK_TICKS + RISE_TICKS
                : a.x != b.x && a.z != b.z ? DIAGONAL_TICKS : WALK_TICKS;
        if (++ticks == duration) {
            ticks = 0;
            from = route.removeFirst();
            return b;
        }
        if (a.y == b.y) return a.lerp(b, ticks / (double) duration);
        // Clear the lip before crossing it uphill, or move off it before dropping downhill.
        int horizontal = b.y > a.y ? Math.max(0, ticks - RISE_TICKS) : Math.min(ticks, WALK_TICKS);
        double across = horizontal / (double) WALK_TICKS;
        double fall = (b.y > a.y ? Math.max(0, RISE_TICKS - ticks) : Math.max(0, ticks - WALK_TICKS))
                / (double) RISE_TICKS;
        return new Vec3d(a.x + (b.x - a.x) * across, Math.max(a.y, b.y) - fall * fall, a.z + (b.z - a.z) * across);
    }

    private static boolean passable(ClientWorld world, BlockPos from, BlockPos to) {
        if (!world.isChunkLoaded(from) || !room(world, to) || !floor(world, to.down())) return false;
        int dx = to.getX() - from.getX(), dz = to.getZ() - from.getZ();
        // The full silhouette must fit between the two columns. Never cut through the corner of a trunk.
        if (dx != 0 && dz != 0)
            return from.getY() == to.getY() && room(world, from.add(dx, 0, 0)) && room(world, from.add(0, 0, dz));
        if (from.getY() == to.getY()) return true;
        return clear(world, (from.getY() < to.getY() ? from : to).up(2));
    }

    private static boolean room(ClientWorld world, BlockPos pos) {
        return world.isChunkLoaded(pos) && clear(world, pos) && clear(world, pos.up());
    }

    private static boolean clear(ClientWorld world, BlockPos pos) {
        var state = world.getBlockState(pos);
        return state.getFluidState().isEmpty() && state.getCollisionShape(world, pos).isEmpty();
    }

    private static boolean floor(ClientWorld world, BlockPos pos) {
        var state = world.getBlockState(pos);
        return state.getFluidState().isEmpty() && !state.isIn(BlockTags.LEAVES)
                && state.isSideSolidFullSquare(world, pos, Direction.UP);
    }
}
