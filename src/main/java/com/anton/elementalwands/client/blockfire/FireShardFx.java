package com.anton.elementalwands.client.blockfire;

import static com.anton.elementalwands.client.blockfire.BlockFireKit.*;

import net.minecraft.util.math.Vec3d;

/** Small spinning chips with a white-hot point and a gold shoulder, built from the spell's existing atlas. */
final class FireShardFx {
    private FireShardFx() {}

    static void facet(BlockFireMesh m, Vec3d pos, Vec3d axis, double size, double seed) {
        if (size < .004) return;
        Vec3d[] axes = basis(axis.lengthSquared() < 1e-6 ? UP : axis, seed + m.time * 6);
        cube(m, pos, size, size * 1.28, size, YELLOW, seed, axes, 1.1, 1);
        cube(m, pos.add(axes[1].multiply(size * .78)), size * .62, size * .92, size * .62, CORE, seed + 1, axes, 1.24, 1);
        if (m.embers) cube(m, pos.subtract(axes[1].multiply(size * .8)), size * .65, size * .57, size * .65,
                ORANGE, seed + 2, axes);
    }

    static void orbit(BlockFireMesh m, Vec3d center, Vec3d axis, double radius, double size, double seed) {
        if (size < .004) return;
        Vec3d[] plane = basis(axis.lengthSquared() < 1e-6 ? UP : axis, m.time * 5.2 + seed);
        int count = m.embers ? 6 : 3;
        for (int i = 0; i < count; i++) {
            double angle = i * TAU / count;
            Vec3d radial = plane[0].multiply(Math.cos(angle)).add(plane[2].multiply(Math.sin(angle)));
            double pulse = Math.sin(seed + m.time * 8 + angle * 2);
            Vec3d p = center.add(radial.multiply(radius * (1 + .06 * pulse)));
            facet(m, p, radial.add(plane[1].multiply(.42)), size * (1 + .22 * pulse), seed + i);
        }
    }

    static void flash(BlockFireMesh m, Vec3d center, Vec3d axis, double radius, double age, double seed) {
        if (age < 0 || age > .38) return;
        double t = age / .38;
        orbit(m, center, axis, radius * (1 - .82 * (1 - t) * (1 - t)),
                .13 * Math.sin(Math.PI * Math.sqrt(t)), seed);
    }
}
