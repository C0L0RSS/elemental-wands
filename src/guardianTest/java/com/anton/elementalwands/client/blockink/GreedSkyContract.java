package com.anton.elementalwands.client.blockink;

import com.anton.elementalwands.end.EndArena;
import com.anton.elementalwands.end.EndIntroTrack;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.Vec3d;

/** Exercise the emitted vertices of the baked scene without a window, game world or GPU. */
public final class GreedSkyContract {
    private GreedSkyContract() {}

    public static void run() {
        combatInk();
        var track = EndIntroTrack.get();
        var full = track.scene(true);
        var repeat = track.scene(false);
        for (boolean detail : new boolean[] {false, true}) {
            var sky = new GreedSky(track, null, 0, 1, 0, detail);
            Bounds waiting = draw(sky);
            double beyond = 2 * EndArena.FOOTPRINT_RADIUS;
            require(waiting.west < -beyond && waiting.east > beyond && waiting.north < -beyond && waiting.south > beyond,
                    "The ink must stretch beyond the pillars on every side");
            require(draw(new GreedSky(track, null, 0, 0, 0, detail)).count == 0, "A wiped sky should spread from nothing");
            for (String beat : new String[] {"breath", "bloom_full", "back", "catch", "burst"}) {
                int tick = full.beat(beat);
                sky = new GreedSky(track, full, tick, 0, tick/20., detail);
                require(sky.centre().squaredDistanceTo(track.bloom()) < 1e-6, "The breath missed the split at " + beat);
                require(draw(sky).east > beyond, "The sky collapsed before the dragon was gone");
            }
        }
        // The idle swing used to put the eastern arm in front of the lens in this close-up.
        // Check the corridor to the dragon at two different points in the idle cycle.
        for (double start : new double[] {0, 4.7}) {
            for (int offset : new int[] {50, 70, 110, 148, 164}) {
                int t = full.beat("death") + offset;
                var shot = new Bounds();
                shot.eye = full.eye(t);
                shot.sight = full.point("dragon", t).add(0, 1.6, 0).subtract(shot.eye);
                new GreedSky(track, full, t, 0, start + t/20., true).draw(shot.mesh());
                require(shot.clearanceSquared > 4, "Ink entered the dragon close-up at " + t);
            }
        }
        for (var scene : new EndIntroTrack.Scene[] {full, repeat}) {
            double t = scene.beat("touch");
            var pouring = new GreedSky(track, scene, t, 0, t/20, true);
            Vec3d p = pouring.centre();
            require(Math.hypot(p.x - track.form().x, p.z - track.form().z) < .001 && scene.value("drape", t) == 1,
                    "The pour must reach the copy at touchdown");
            double last = track.poolRadius();
            for (; t <= scene.beat("drain_end"); t += .5) {
                double r = scene.value("pool_r", t);
                require(r >= 0 && r <= last, "The sky grew while the copy formed");
                last = r;
            }
            for (boolean detail : new boolean[] {false, true}) {
                for (int age : new int[] {28, 83, 112, 137, 151, 175, 214, 245}) {
                    t = scene.beat("form") + age;
                    var sky = new GreedSky(track, scene, t, 0, t/20, detail);
                    var cloud = draw(sky);
                    if (age >= 112 && age <= 175)
                        require(cloud.bottom != null && cloud.bottom.y > 0, "A fold entered the floor at " + t);
                    var ink = new Bounds();
                    new SkyPour(sky.centre(), track.form(), 1, scene.value("drape", t), scene.value("top", t),
                            scene.value("formed", t), t/20, t - scene.beat("touch"), detail).draw(ink.mesh());
                    require(ink.count > 0 && ink.count % 4 == 0, "Broken pour at " + t);
                    if (age < 100)
                        require(ink.floorSamples >= 72 && ink.west < -1 && ink.east > 1,
                                "No textured ripples around the copy's feet at " + t);
                }
            }
            t = scene.beat("strand") + .5;
            var gone = new GreedSky(track, scene, t, 0, t/20, true);
            require(draw(gone).count == 0, "The last strand left ink in the sky");
            for (int hand : new int[] {-1, 1}) {
                Vec3d palm = track.form().add(.36*hand, .87, .15);
                Bounds tail = new Bounds();
                new SkyPour(gone.centre(), track.form(), hand, scene.value("drape", t),
                        scene.value("top", t), scene.value("formed", t), t/20, t-scene.beat("touch"), true).draw(tail.mesh());
                require(tail.bottom != null && tail.bottom.distanceTo(palm) < .3, "The strand missed the wand hand");
            }
        }
    }

    /** The pour's texture stays underfoot in combat, including on reduced particles and across UV wraps. */
    private static void combatInk() {
        for (boolean detail : new boolean[] {false, true}) {
            for (double radius : new double[] {.34, 1.35, 4}) {
                Bounds pool = new Bounds();
                new InkFloor.Pool(new Vec3d(0, .01, 0), radius, 1.3, detail).emit(pool.mesh());
                require(pool.floorSamples >= 72 && pool.count % 4 == 0, "Missing sky material in combat ink");
                require(pool.bottom.y > 0 && pool.highest < .11, "Pool floats above or clips through the floor");
                require(pool.east >= radius * .9 && pool.east <= radius * 1.09
                        && pool.west <= -radius * .9 && pool.west >= -radius * 1.09, "Pool lost its footprint");
            }
        }
        Bounds wake = new Bounds();
        new InkFloor.Wake(Vec3d.ZERO, new Vec3d(1, 0, 0), new Vec3d(0, 0, 1), 28.25, 1, 1, 2.7).emit(wake.mesh());
        require(wake.count % 4 == 0 && wake.floorSamples >= 220 && wake.bottom.y > 0 && wake.highest < .11,
                "Dash wake lost the sky material or left the floor");
        require(Math.abs(wake.east - 28.25) < .03 && wake.north <= -.96 && wake.south >= .96,
                "Dash wake lost the width or end of the lane");
    }

    private static Bounds draw(GreedSky sky) {
        var b = new Bounds();
        sky.draw(b.mesh());
        require(b.count % 4 == 0, "Sky mesh ended midway through a quad");
        return b;
    }

    private static final class Bounds implements VertexConsumer {
        int count, floorSamples;
        boolean nearFloor;
        float west, east, north, south, highest;
        Vec3d bottom, eye, sight;
        double clearanceSquared = Double.POSITIVE_INFINITY;
        SkyMesh mesh() { return new SkyMesh(this, new MatrixStack().peek(), Vec3d.ZERO); }

        @Override public VertexConsumer vertex(float x, float y, float z) {
            require(Float.isFinite(x) && Float.isFinite(y) && Float.isFinite(z), "Non-finite ink vertex");
            if (eye != null) {
                Vec3d relative = new Vec3d(x, y, z).subtract(eye);
                double u = Math.clamp(relative.dotProduct(sight) / sight.lengthSquared(), 0, 1);
                clearanceSquared = Math.min(clearanceSquared, relative.squaredDistanceTo(sight.multiply(u)));
            }
            count++;
            highest = Math.max(highest, y);
            nearFloor = y > 0 && y < .15;
            west = Math.min(west, x);
            east = Math.max(east, x);
            north = Math.min(north, z);
            south = Math.max(south, z);
            if (bottom == null || bottom.y > y) bottom = new Vec3d(x, y, z);
            return this;
        }

        @Override public VertexConsumer texture(float u, float v) {
            if (nearFloor && v > .08) floorSamples++;
            require(u >= 0 && u <= 1 && v >= 0 && v <= 1, "Ink sampled outside the texture");
            return this;
        }

        @Override public VertexConsumer color(int r, int g, int b, int a) { return this; }
        @Override public VertexConsumer overlay(int u, int v) { return this; }
        @Override public VertexConsumer light(int u, int v) { return this; }
        @Override public VertexConsumer normal(float x, float y, float z) { return this; }
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
