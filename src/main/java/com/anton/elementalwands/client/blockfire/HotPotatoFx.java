package com.anton.elementalwands.client.blockfire;

import static com.anton.elementalwands.client.blockfire.BlockFireKit.*;

import com.anton.elementalwands.entity.HotPotatoEntity;
import com.anton.elementalwands.shard.ShardContent;
import net.minecraft.util.math.Vec3d;

/** The first throw corkscrews, then the little fireball bounces between targets. */
final class HotPotatoFx implements BlockFireEffects.Fx {
    private static final double UNIT = .042;
    private static final double SPIN_PER_BLOCK = TAU / 6.25;
    private final HotPotatoEntity potato;
    private final Vec3d launch;
    private final Vec3d[] path = new Vec3d[5];
    private int samples, lastTick;
    private Vec3d heading = UP;

    HotPotatoFx(HotPotatoEntity potato) {
        this.potato = potato;
        launch = potato.getLerpedPos(0);
    }

    // The skin stays still on the model. Only the filling and flames cycle through atlas frames.
    private record Part(double x, double y, double z, double w, double h, double d, int band, double tint) {}
    private static final Part[] SKIN = {
        new Part(-.5, -3.5, 0, 8, 1, 5, DEEP, .73),
        new Part(0, -2.5, 0, 11, 1, 7, ORANGE, .62),
        new Part(0, -.5, 0, 12, 3, 8, ORANGE, .83),
        new Part(-.5, -.5, 4.5, 9, 3, 1, YELLOW, .66),
        new Part(-.5, -.5, -4.5, 9, 3, 1, YELLOW, .66),
        new Part(-6.5, -.5, 0, 1, 3, 5, ORANGE, .73),
        new Part(6.5, 0, 0, 1, 2, 5, YELLOW, .61),
        new Part(0, 1.5, 0, 11, 1, 8, YELLOW, .77),
        new Part(-.5, 2.5, -2.5, 9, 1, 2, YELLOW, .79),
        new Part(.5, 2.5, 2.5, 9, 1, 2, YELLOW, .82),
        new Part(-4.75, 2.5, 0, 1.5, 1, 3, ORANGE, .93),
        new Part(4.75, 2.5, 0, 1.5, 1, 3, YELLOW, .71),
        // Scorch marks on the broad faces and the tapered ends.
        new Part(-3.1, .3, 5, 1.5, 1, .2, EMBER, .93),
        new Part(2, -.9, 5, 1, .8, .2, DEEP, .78),
        new Part(-2, -1, -5, .9, .8, .2, EMBER, 1),
        new Part(2.7, .2, -5, 1.5, 1, .2, DEEP, .66),
        new Part(7, 0, 1, .2, .8, 1, EMBER, 1),
        new Part(-7, -.7, -.8, .2, 1, 1, DEEP, .76)
    };

    @Override public boolean draw(BlockFireEffects.Frame f) {
        if (potato.isRemoved()) return false;
        Vec3d p = potato.getLerpedPos(f.delta());
        if (!BlockFireEffects.near(f, p, 64)) return true;
        BlockFireMesh m = f.m();
        double seed = potato.getId() % 37, t = f.now();
        int pops = potato.pops();
        double pulse = .5 + .5 * Math.sin(t * (11 + 4 * pops));
        double scale = (.93 + pops * .08 + .035 * pulse) * ShardContent.visualScale(potato);
        if (potato.flying()) {
            Vec3d velocity = potato.getLerpedPos(1).subtract(potato.getLerpedPos(0));
            if (velocity.lengthSquared() > 1e-6) heading = velocity.normalize();
            if (pops == 0) {
                openingThrow(f, p, scale, seed);
            } else {
                trail(f, scale, seed);
                InfernoFx.fireball(m, p, heading, t, .41 * scale, Math.min(2.7, samples - 1 + f.delta()));
            }
            if (ShardContent.powered(potato)) FireShardFx.orbit(m, p, heading, .38 * scale, .05 * scale, seed);
            return true;
        }
        samples = 0;
        // Shrink toward the flame base, near the center of the full silhouette, to clear the hotbar.
        // Keep the reference size fixed so an empowered catch stays visible at the same distance.
        m.model(p.add(0, 4 * UNIT, 0), 7 * UNIT, () -> baked(m, p, seed, t, pops, scale));
        return true;
    }

    /** Roll around the aim line. Only the cooling flame curls wide, keeping the shot inside the hot head. */
    private void openingThrow(BlockFireEffects.Frame f, Vec3d p, double scale, double seed) {
        double distance = Math.max(0, p.subtract(launch).dotProduct(heading));
        double windup = smoothstep(distance / 2);
        Vec3d[] spin = basis(heading, distance * SPIN_PER_BLOCK);
        Vec3d head = p.add(spin[0].multiply(.2 * scale * windup));
        Vec3d facing = heading.add(spin[2].multiply(.24)).normalize();
        double size = (.12 + .29 * windup) * scale;
        f.m().model(head, .3 * scale,
                () -> InfernoFx.fireball(f.m(), head, facing, f.now(), size, Math.min(1.4, distance)));

        // Distance keeps the curl stable across frame rates. Taper the end closest to the wand.
        for (int i = 1; i <= 24; i++) {
            double back = .16 * i;
            if (back >= distance) break;
            double u = i / 24.0, angle = back * SPIN_PER_BLOCK;
            Vec3d radial = spin[0].multiply(Math.cos(angle)).subtract(spin[2].multiply(Math.sin(angle)));
            double radius = (.2 + .36 * smoothstep(u * 2)) * scale;
            Vec3d c = p.subtract(heading.multiply(back)).add(radial.multiply(radius));
            double width = (.23 - .16 * u) * scale * smoothstep((distance - back) / 2);
            cube(f.m(), c, width, heat(4 - 3.4 * u), seed + i, tumble(seed + i, f.now(), 4));
        }
    }

    private void baked(BlockFireMesh m, Vec3d p, double seed, double t, int pops, double scale) {
        double u = UNIT * scale;
        var axes = yawAxes(seed + t * .92);
        axes = rotate(axes, axes[2], .16 * Math.sin(t * 5 + seed));
        Vec3d x = axes[0].multiply(u), y = axes[1].multiply(u), z = axes[2].multiply(u);
        for (var part : SKIN) {
            Vec3d c = p.add(x.multiply(part.x)).add(y.multiply(part.y)).add(z.multiply(part.z));
            m.box(c, part.w * u / 2, part.h * u / 2, part.d * u / 2, axes, part.band, 0, part.tint, 1, false);
        }
        // The bright split widens and climbs out of the skin with successive pops.
        cube(m, p.add(y.multiply(2.65)), 8*u, 1.5*u, 3*u, YELLOW, seed, axes);
        Vec3d top = p.add(y.multiply(3.6 + .21 * pops));
        cube(m, top, (5 + pops)*u, (1.35 + .4 * pops)*u, 2.4*u, CORE, seed + 1, axes);
        flame(m, top, UP, new Flame(.106 * scale, (.23 + .09 * pops) * scale, seed).sway(.045).count(4));
        if (ShardContent.powered(potato)) FireShardFx.orbit(m, p, UP, .38 * scale, .05 * scale, seed);
    }

    /** Sample once per tick so the embers describe the curve even as the potato slows at the apex. */
    private void trail(BlockFireEffects.Frame f, double scale, double seed) {
        if (samples == 0 || lastTick != potato.age) {
            lastTick = potato.age;
            System.arraycopy(path, 0, path, 1, path.length - 1);
            path[0] = potato.getLerpedPos(0);
            samples = Math.min(samples + 1, path.length);
        }
        for (int i = 1; i < samples; i++) {
            Vec3d c = path[i].lerp(path[i - 1], f.delta());
            cube(f.m(), c, (.18 - .03 * i) * scale, heat(4 - .8 * i), seed + i, tumble(seed + i, f.now(), 5));
        }
    }
}
