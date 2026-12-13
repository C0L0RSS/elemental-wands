package com.anton.elementalwands.client.blockfire;

import static com.anton.elementalwands.client.blockfire.BlockFireKit.*;

import com.anton.elementalwands.entity.HotPotatoEntity;
import com.anton.elementalwands.util.BlockFireEvents;
import java.util.List;
import net.minecraft.util.math.Vec3d;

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
            double size = .85 + .14 * pops + .055 * pulse;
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
            Vec3d rise = UP.multiply(.46).subtract(speed).normalize();
            flame(f.m(), p.add(rise.multiply(.14 * size)), rise,
                    new Flame(.145 * size, .32 * size + Math.min(.36, speed.length()), seed).sway(.052).count(5));
            return true;
        }
    }

    static void powder(List<BlockFireEffects.Fx> effects, int owner, int kind, int index, Vec3d p, double now) {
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
            if (fuse == null) BlockFireEffects.add(fuse = new Fuse(owner));
            fuse.points[index] = p;
            fuse.until[index] = now + 1.1;
        } else {
            if (fuse != null) fuse.points[index] = null;
            BlockFireEffects.add(new Flash(p, now, index, kind == BlockFireEvents.POWDER_BURN));
        }
    }

    private static final class Fuse implements BlockFireEffects.Fx {
        // One origin and 24 blocks at 3/8 block intervals. Each point is refreshed every 16 ticks.
        static final int SAMPLES = 65;
        final int owner;
        final Vec3d[] points = new Vec3d[SAMPLES];
        final double[] until = new double[SAMPLES];

        Fuse(int owner) { this.owner = owner; }

        @Override public boolean draw(BlockFireEffects.Frame f) {
            boolean live = false;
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
                cube(f.m(), mid.add(0, -.021, 0), prior == null ? .13 : .29, .035, .078, SMOKE, i, axes, .79, .94);
                double side = (rnd(i + .2) - .5) * .20;
                cube(f.m(), p.add(axes[2].multiply(side)).add(0, -.012, 0), .097, .053, .078, SMOKE, i + 5, axes, .58, .96);
            }
            return live;
        }
    }

    private record Flash(Vec3d pos, double start, int seed, boolean lit) implements BlockFireEffects.Fx {
        @Override public boolean draw(BlockFireEffects.Frame f) {
            double t = f.now() - start;
            if (t > .39) return false;
            if (!BlockFireEffects.near(f, pos, 48)) return true;
            if (lit) {
                double size = 1 - smoothstep(t / .30);
                flame(f.m(), pos, UP, new Flame(.22 * size, (.42 + .22 * rnd(seed)) * size, seed).count(5));
                cube(f.m(), pos, .27 * size, .084 * size, .24 * size, MAGMA, seed, AXES);
            }
            if (!lit || seed % 3 == 0) smoke(f.m(), pos, t, .20, seed, .45, .38);
            return true;
        }
    }
}
