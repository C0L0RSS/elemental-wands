package com.anton.elementalwands.client.watcher;

import static com.anton.elementalwands.client.blockfire.BlockFireKit.*;

import com.anton.elementalwands.client.blockink.AtlasMesh;
import com.anton.elementalwands.client.blockink.InkKit;
import net.minecraft.util.math.Vec3d;

/** Motes and highlights belong to the figure's current frame. No mark is ever drawn on the ground. */
final class WatcherInk {
    private WatcherInk() {}

    static void draw(AtlasMesh m, WatcherFigure f, boolean full) {
        double t = m.time, seed = f.seed * .013;
        double w = WatcherFigure.WIDTH, h = WatcherFigure.HEIGHT;
        Vec3d base = f.feet;
        // A few flecks curl upward as it returns the player's stare.
        double attention = smoothstep(f.attention());
        if (attention > 0) {
            int count = full ? 9 : 5;
            for (int i = 0; i < count; i++) {
                double u = fract(t * .65 + i / (double) count);
                double a = seed + u * TAU + t;
                double r = w * .55 + .36 * (1 - u);
                Vec3d p = base.add(Math.cos(a) * r, u * h * .87, Math.sin(a) * r);
                double size = .115 * attention * Math.sin(Math.PI * u);
                InkKit.cube(m, p, size, size * 1.6, size, i % 3 == 0 ? InkKit.VIOLET : InkKit.PURPLE, seed + i, yawAxes(a), 1);
            }
        }
        int motes = full ? 7 : 3;
        for (int i = 0; i < motes; i++) {
            double life = 2.8 + rnd(seed + i * 4.3) * 1.6, phase = t / life + rnd(seed + i * 6.1), u = fract(phase);
            double k = seed + i * 7.7 + Math.floor(phase) * 13.1;
            double a = rnd(k) * TAU + t * .3 * (i % 2 == 0 ? 1 : -1);
            double r = w * .45 + .1 * rnd(k + 2) + .25 * u;
            Vec3d p = base.add(Math.cos(a) * r, h * (.2 + .7 * rnd(k + 3)) + .7 * u, Math.sin(a) * r);
            double size = (.05 + .04 * rnd(k + 4)) * Math.sin(Math.PI * Math.min(1, u * 1.15));
            double pick = rnd(k + 5);
            int row = pick < .18 ? InkKit.VIOLET : pick < .34 ? InkKit.RIM : pick < .5 ? InkKit.GLOSS : InkKit.INK;
            InkKit.cube(m, p, size, row, seed + i, tumble(k, t, 1.2));
        }
        // Wet beads sliding down its sides, catching the light as they go.
        for (int i = 0; i < 4; i++) {
            double life = 2.4 + rnd(seed + i * 3.3) * 1.8, u = fract(t / life + rnd(seed + i * 8.1));
            double a = rnd(seed + i * 9.7) * TAU;
            double y = h * (.9 - .85 * u * u);
            Vec3d p = base.add(Math.cos(a) * w * .52, y, Math.sin(a) * w * .52);
            InkKit.cube(m, p, .035, .06 + .05 * u, .035, InkKit.GLOSS, seed + i + 20, yawAxes(a), 1);
        }
    }
}
