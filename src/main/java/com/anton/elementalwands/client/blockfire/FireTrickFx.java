package com.anton.elementalwands.client.blockfire;

import static com.anton.elementalwands.client.blockfire.BlockFireKit.*;

import com.anton.elementalwands.entity.HotPotatoEntity;
import com.anton.elementalwands.shard.ShardContent;
import com.anton.elementalwands.shard.ShardRules;
import com.anton.elementalwands.util.BlockFireEvents;
import com.anton.elementalwands.util.FireBuildRules;
import java.util.List;
import net.minecraft.block.ShapeContext;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

/** The coal shares Flashover's split shell. The fuse uses low flakes of ash in the smoke atlas's greys. */
final class FireTrickFx {
    private FireTrickFx() {}

    record Coal(HotPotatoEntity ember) implements BlockFireEffects.Fx {
        @Override public boolean draw(BlockFireEffects.Frame f) {
            if (ember.isRemoved()) return false;
            Vec3d p = ember.getLerpedPos(f.delta());
            if (!BlockFireEffects.near(f, p, 64)) return true;
            int pops = ember.pops();
            double seed = ember.getId() % 37, t = f.now(), pulse = .5 + .5 * Math.sin(t * (11 + 4 * pops));
            double size = (.85 + .14 * pops + .055 * pulse) * ShardContent.visualScale(ember);
            var axes = tumble(seed, t, 3 + pops);
            EmberFx.lump(f.m(), p, axes, seed, 2.4 + .45 * pops, .90, .28 + .12 * pops + .14 * pulse, size);
            // An extra glowing seam opens at every bounce.
            for (int i = 0; i <= pops; i++) {
                double a = i * TAU / 4;
                Vec3d edge = axes[0].multiply(Math.cos(a)).add(axes[2].multiply(Math.sin(a)));
                var at = p.add(edge.multiply(.213 * size));
                cube(f.m(), at, .065 * size, .21 * size, .057 * size, MAGMA, seed + i, axes);
            }
            Vec3d speed = ember.getLerpedPos(1).subtract(ember.getLerpedPos(0));
            if (ShardContent.powered(ember)) FireShardFx.orbit(f.m(), p, speed, .335 * size, .049 * size, seed);
            Vec3d rise = UP.multiply(.46).subtract(speed).normalize();
            flame(f.m(), p.add(rise.multiply(.14 * size)), rise,
                    new Flame(.145 * size, .32 * size + Math.min(.36, speed.length()), seed).sway(.052).count(5));
            return true;
        }
    }

    static void powder(List<BlockFireEffects.Fx> effects, int owner, int kind, int index, Vec3d p, double now, boolean powered) {
        Fuse fuse = null;
        for (var fx : effects) {
            if (fx instanceof Fuse line && line.owner == owner) { fuse = line; break; }
        }
        if (index < 0) {
            if (fuse != null) effects.remove(fuse);
            return;
        }
        if (index >= Fuse.SAMPLES) return;
        if (kind == BlockFireEvents.POWDER) {
            if (fuse != null && fuse.powered != powered) {
                effects.remove(fuse);
                fuse = null;
            }
            if (fuse == null) BlockFireEffects.add(fuse = new Fuse(owner, powered));
            fuse.points[index] = p;
            fuse.until[index] = now + 1.1;
        } else {
            if (fuse != null) fuse.points[index] = null;
            BlockFireEffects.add(new Flash(p, now, index, kind == BlockFireEvents.POWDER_BURN, powered));
        }
    }

    // Probe only the footprint of a live sample. Keep the whole chip clear of walls and reject
    // covered ground, fluids and drops. For a high ember, intersect its sphere with the floor.
    static Vec3d groundMark(BlockFireEffects.Frame f, Vec3d origin, Vec3d outward, double radius, boolean sphere) {
        var world = f.world();
        Vec3d edge = origin.add(outward.multiply(radius));
        Vec3d mark = floorMark(f, edge, sphere ? radius : .6);
        if (mark == null) return null;
        if (sphere) {
            double dy = mark.y - origin.y;
            double reach = Math.sqrt(Math.max(0, radius * radius - dy * dy));
            if (reach < .5) return null;
            if (radius - reach > .04) {
                Vec3d closer = floorMark(f, origin.add(outward.multiply(reach)), radius);
                if (closer == null || Math.abs(closer.y - mark.y) > .04) return null;
                mark = closer;
            }
        }
        if (!world.isBlockSpaceEmpty(null, Box.of(mark.add(0, .04, 0), .4, .18, .4))) return null;
        var hit = world.raycast(new RaycastContext(origin, mark, RaycastContext.ShapeType.COLLIDER,
                RaycastContext.FluidHandling.NONE, ShapeContext.absent()));
        return hit.getType() == HitResult.Type.MISS ? mark : null;
    }

    private static Vec3d floorMark(BlockFireEffects.Frame f, Vec3d top, double depth) {
        var world = f.world();
        if (!world.isChunkLoaded(BlockPos.ofFloored(top))) return null;
        var hit = world.raycast(new RaycastContext(top, top.add(0, -depth, 0), RaycastContext.ShapeType.COLLIDER,
                RaycastContext.FluidHandling.ANY, ShapeContext.absent()));
        if (hit.getType() == HitResult.Type.MISS || hit.isInsideBlock() || hit.getSide() != Direction.UP
                || !world.getFluidState(hit.getBlockPos()).isEmpty()) return null;
        return hit.getPos().add(0, .06, 0);
    }

    private static final class Fuse implements BlockFireEffects.Fx {
        // One origin and 24 blocks at 3/8 block intervals. Each point is refreshed every 16 ticks.
        static final int SAMPLES = 65;
        final int owner;
        final boolean powered;
        final Vec3d[] points = new Vec3d[SAMPLES];
        final double[] until = new double[SAMPLES];

        private final Vec3d[] edges;
        private long edgeTick = Long.MIN_VALUE;

        Fuse(int owner, boolean powered) {
            this.owner = owner;
            this.powered = powered;
            edges = powered ? new Vec3d[SAMPLES * 2] : null;
        }

        @Override public boolean draw(BlockFireEffects.Frame f) {
            boolean live = false;
            double size = ShardRules.visualScale(powered);
            boolean refresh = powered && edgeTick != f.world().getTime();
            if (refresh) edgeTick = f.world().getTime();
            for (int i = 0; i < points.length; i++) {
                Vec3d p = points[i];
                if (p == null || until[i] < f.now()) continue;
                live = true;
                if (!BlockFireEffects.near(f, p, 44)) continue;
                var prior = i > 0 && until[i - 1] >= f.now() ? points[i - 1] : null;
                Vec3d dir = prior == null ? X : p.subtract(prior);
                var axes = yawAxes(Math.atan2(dir.z, dir.x));
                // Never bridge a cut or suspend a strip across a change of floor height.
                Vec3d mid = prior != null && Math.abs(dir.y) < .08 ? p.lerp(prior, .42) : p;
                cube(f.m(), mid.add(0, -.021, 0), prior == null ? .13 : .29, .035 * size, .078 * size, SMOKE, i, axes, .79, .94);
                double side = (rnd(i + .2) - .5) * .20 * size;
                if (powered) {
                    double pulse = .5 + .5 * Math.cos(f.t() * 5.3 + i * .54);
                    inlay(f.m(), p, axes, i, pulse);
                    if (i % 3 == 0 && BlockFireEffects.near(f, p, 32)) {
                        // The first grain has no incoming heading. Read its live neighbour without spanning a cut.
                        var next = i + 1 < SAMPLES && until[i + 1] >= f.now() ? points[i + 1] : null;
                        var along = prior == null && next != null ? yawAxes(Math.atan2(next.z - p.z, next.x - p.x)) : axes;
                        flanks(f, p, along, i, pulse, refresh);
                    }
                }
                cube(f.m(), p.add(axes[2].multiply(side)).add(0, -.012, 0), .097 * size, .053 * size, .078 * size, SMOKE, i + 5, axes, .58, .96);
            }
            return live;
        }

        // Paired flecks follow the same travelling pulse as the centre links, leaving the fuse itself easy to cut.
        private void flanks(BlockFireEffects.Frame f, Vec3d p, Vec3d[] axes, int i, double pulse, boolean refresh) {
            for (int side = 0; side < 2; side++) {
                int slot = 2 * i + side;
                if (refresh) edges[slot] = groundMark(f, p.add(0, .4, 0), axes[2].multiply(side == 0 ? -1 : 1),
                        FireBuildRules.powderRadius(true), false);
                Vec3d at = edges[slot];
                if (at != null) cube(f.m(), at, .18 + .12 * pulse, .055, .096, pulse > .82 ? YELLOW : ORANGE,
                        slot + 83, axes, .72 + .28 * pulse, 1);
            }
        }

        // The light runs toward the oldest end, the direction the fuse burns.
        // Each gold link sits on one sample so a cut leaves a visible gap.
        private static void inlay(BlockFireMesh m, Vec3d p, Vec3d[] axes, int i, double pulse) {
            cube(m, p.add(0, .026, 0), .27, .052, .112, pulse > .73 ? CORE : YELLOW,
                    i + 503, axes, .92 + .23 * pulse, 1);
            if (i % 3 != 0) return;
            FireShardFx.facet(m, p.add(0, .108 + .035 * pulse, 0), UP, .111 + .027 * pulse, i + 47);
            if (!m.embers) return;
            for (int side = -1; side <= 1; side += 2) {
                Vec3d axis = UP.add(axes[2].multiply(side * .78)).subtract(axes[0].multiply(.36));
                Vec3d foot = p.add(axes[2].multiply(side * .112)).add(0, .052, 0);
                FireShardFx.facet(m, foot, axis, .067 + .018 * pulse, i + side * 31);
            }
        }
    }

    private record Flash(Vec3d pos, double start, int seed, boolean lit, boolean powered) implements BlockFireEffects.Fx {
        @Override public boolean draw(BlockFireEffects.Frame f) {
            double t = f.now() - start;
            if (t > .39) return false;
            if (!BlockFireEffects.near(f, pos, 48)) return true;
            if (lit) {
                double size = (1 - smoothstep(t / .30)) * ShardRules.visualScale(powered);
                if (powered && seed % 2 == 0) FireShardFx.flash(f.m(), pos.add(0, .24, 0), UP, .64, t, seed);
                flame(f.m(), pos, UP, new Flame(.22 * size, (.42 + .22 * rnd(seed)) * size, seed).count(5));
                cube(f.m(), pos, .27 * size, .084 * size, .24 * size, MAGMA, seed, AXES);
            }
            if (!lit || seed % 3 == 0) smoke(f.m(), pos, t, .20, seed, .45, .38);
            return true;
        }
    }
}
