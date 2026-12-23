package com.anton.elementalwands.client.blockink;

import com.anton.elementalwands.end.EndArena;
import com.anton.elementalwands.end.EndIntroTrack;
import java.util.function.IntToDoubleFunction;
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
            checkBite(track, full, waiting.gape(), detail);
            for (String beat : new String[] {"breath", "bloom_full", "back", "catch", "burst"}) {
                int tick = full.beat(beat);
                sky = new GreedSky(track, full, tick, 0, tick/20., detail);
                require(sky.centre().squaredDistanceTo(track.bloom()) < 1e-6, "The breath missed the split at " + beat);
                require(draw(sky).east > beyond, "The sky collapsed before the dragon was gone");
            }
        }
        // Idle motion used to swing the rear and western arms through the outside-wing
        // camera, then the eastern arm across the dragon's death close-up.
        for (double start : new double[] {0, 4.7, 29.3, 96.4}) {
            checkSight(track, full, start, full.beat("arrive"), -105, -86, -64, -42, -25, -9,
                    2, 10, 18, 27, 34, 43, 53, 65, 82, 94);
            checkSight(track, full, start, full.beat("turn"), -68, -59, -52, -44, -12, -4, -2);
            checkSight(track, full, start, full.beat("death"), 50, 70, 110, 148, 164);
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
                for (int age : new int[] {28, 83, 112, 124, 137, 146, 151, 168, 175, 214, 245}) {
                    t = scene.beat("form") + age;
                    var sky = new GreedSky(track, scene, t, 0, t/20, detail);
                    var cloud = new Bounds();
                    if (age >= 112 && age <= 175) {
                        cloud.eye = scene.eye(t);
                        cloud.socket = sky.centre();
                    }
                    draw(sky, cloud);
                    if (cloud.socket != null) {
                        require(cloud.bottom != null && cloud.bottom.y > 0, "A fold entered the floor at " + t);
                        require(!cloud.curtain, "A fold obscured the falling braid at " + t);
                    }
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

    private static void checkSight(EndIntroTrack track, EndIntroTrack.Scene scene, double start, int beat, int... offsets) {
        for (int offset : offsets) {
            int t = beat + offset;
            for (boolean near : new boolean[] {false, true}) {
                var shot = new Bounds();
                shot.eye = scene.eye(t, near);
                shot.sight = scene.point("dragon", t).add(0, 1.6, 0).subtract(shot.eye);
                new GreedSky(track, scene, t, 0, start + t/20., true).draw(shot.mesh());
                require(shot.clearanceSquared > 4,
                        "Ink entered the dragon sightline at " + t + " (near camera: " + near + ")");
            }
        }
    }

    /** Measure the emitted collar, so reduced particles still have an intake, a snap,
     * a narrower return jet, and a last swallow after the fragments arrive. */
    private static void checkBite(EndIntroTrack track, EndIntroTrack.Scene scene, double closed, boolean detail) {
        int contact = scene.beat("bloom"), snap = scene.beat("back"), gulp = scene.beat("quiet");
        IntToDoubleFunction width = t ->
                draw(new GreedSky(track, scene, t, 0, t/20., detail)).gape() - closed;
        double first = width.applyAsDouble(contact);
        double peak = width.applyAsDouble(contact+19);
        require(first > 1 && first < peak*.5 && peak > 10, "The jaws did not anticipate and take the breath");
        require(width.applyAsDouble(snap-12) < peak*.7 && Math.abs(width.applyAsDouble(snap)) < .01,
                "The stored breath did not compress and snap shut");
        require(width.applyAsDouble(snap+4) > 2 && width.applyAsDouble(scene.beat("catch")) < peak*.8,
                "The countershot lacks a clear, focused opening");
        require(width.applyAsDouble(gulp) > peak*.75 && Math.abs(width.applyAsDouble(gulp+18)) < .01,
                "The sky swallowed too early or left its mouth open");
        var early = new GreedSkyMotion(scene, contact+14);
        var late = new GreedSkyMotion(scene, contact+32);
        require(early.pressure(.25) > early.pressure(.75)+.5 && late.pressure(.75) > late.pressure(.25)+.5,
                "The impact should reach the inner folds first and roll out to the rim");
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
        return draw(sky, new Bounds());
    }

    private static Bounds draw(GreedSky sky, Bounds b) {
        sky.draw(b.mesh());
        require(b.count % 4 == 0, "Sky mesh ended midway through a quad");
        return b;
    }

    private static final class Bounds implements VertexConsumer {
        int count, floorSamples;
        boolean nearFloor, inFront, curtain;
        float west, east, north, south, highest, zNow, lipNorth, lipSouth;
        float northV = Float.POSITIVE_INFINITY, southV = Float.POSITIVE_INFINITY;
        Vec3d bottom, eye, sight, socket;
        double clearanceSquared = Double.POSITIVE_INFINITY;
        SkyMesh mesh() { return new SkyMesh(this, new MatrixStack().peek(), Vec3d.ZERO); }
        double gape() { return lipSouth - lipNorth; }

        @Override public VertexConsumer vertex(float x, float y, float z) {
            require(Float.isFinite(x) && Float.isFinite(y) && Float.isFinite(z), "Non-finite ink vertex");
            if (sight != null) {
                Vec3d relative = new Vec3d(x, y, z).subtract(eye);
                double u = Math.clamp(relative.dotProduct(sight) / sight.lengthSquared(), 0, 1);
                clearanceSquared = Math.min(clearanceSquared, relative.squaredDistanceTo(sight.multiply(u)));
            }
            // Project a five-block-wide window onto the lower two thirds of the braid.
            // A forward fold formerly dropped all the way across this sightline.
            if (socket != null) {
                double f = (z-eye.z)/(socket.z-eye.z);
                inFront = z > socket.z+3 && f > 0 && Math.abs(x-eye.x-f*(socket.x-eye.x)) < 2.5*f
                        && y < eye.y + f*(.67*socket.y-eye.y);
            }
            count++;
            zNow = z;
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
            // The first radial row at each quarter-turn is the outer edge of a jaw.
            if (u == .25f && v < southV) { southV = v; lipSouth = zNow; }
            if (u == .75f && v < northV) { northV = v; lipNorth = zNow; }
            if (inFront && v > .08) curtain = true;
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
