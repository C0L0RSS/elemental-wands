package com.anton.elementalwands.client.blockink;

import com.anton.elementalwands.client.IntroDragonPose;
import com.anton.elementalwands.end.EndIntroTrack;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.Vec3d;

/** Measure the emitted quads against the mouth, roof and chest in the actual camera track. */
public final class StolenBreathContract {
    private StolenBreathContract() {}

    public static void run() {
        var scene = EndIntroTrack.get().scene(true);
        int fire = scene.beat("breath"), contact = scene.beat("bloom"), stop = scene.beat("breath_end");
        int launch = scene.beat("back"), caught = scene.beat("catch");
        int burst = scene.beat("burst"), quiet = scene.beat("quiet");
        for (boolean detail : new boolean[] {false, true}) {
            require(shot(fire - 2, detail).startSquared < .04, "The charge must start at the lit throat");
            Shot flame = shot((fire + contact) * .5, detail);
            require(flame.startSquared < 1 && flame.reach > .3 && flame.reach < .75,
                    "Fire must travel out of the mouth before reaching the cleft");
            require(shot(contact, detail).endSquared < .01, "Fire missed the first contact beat");
            Shot pushed = shot(contact + 6, detail);
            require(pushed.reach > .91 && pushed.spraySquared > 42, "Fire did not spread along the pinned jaw");
            Shot tail = shot(stop + (contact - fire) * .5, detail);
            require(tail.startSquared > 4 && tail.endSquared < 1, "The last tongue must fly free of the dragon");
            require(shot(stop + contact - fire, detail).count == 0, "Fire remained after the swallow");
            Shot barb = shot((launch + caught) * .5, detail);
            require(barb.startSquared < 1 && barb.reach > .1 && barb.reach < .85,
                    "The reversed shot must cross open air before hitting the dragon");
            // Isolate the tubes before impact, without any loose embers. Inside-out faces still
            // show through the no-cull layer, but the game lights their backs and the fire goes grey.
            if (!detail) require(flame.signedVolume > 0 && barb.signedVolume > 0,
                    "Both streams must wind their lit faces outward");
            for (int hit : scene.hits()) {
                Shot strike = shot(hit, detail);
                require(strike.endSquared < .01, "Shot missed the chest at " + hit);
                if (hit > caught) {
                    Shot incoming = shot(hit - .5 * StolenBreath.PULSE_TICKS, detail);
                    require(incoming.midWidthSquared > 1.35 * strike.midWidthSquared,
                            "No travelling pulse before the strike at " + hit);
                }
                require(shot(hit + 2.5, detail).spraySquared > 2.25, "No impact spray at " + hit);
            }
            require(shot(burst + 4, detail).count > 0, "The burst left no fragments");
            Shot pieces = shot(burst + .375 * (quiet - burst), detail);
            Shot returnFlow = shot(burst + .85 * (quiet - burst), detail);
            require(pieces.count > 0 && returnFlow.count > 0 &&
                            returnFlow.sum / returnFlow.count > pieces.sum / pieces.count + .35,
                    "The dragon's remains must be drawn toward the sky");
            require(shot(quiet, detail).count == 0, "The return left debris in the quiet shot");
        }
    }

    private static Shot shot(double t, boolean detail) {
        var track = EndIntroTrack.get();
        var scene = track.scene(true);
        Vec3d sky = track.bloom();
        Shot sample;
        if (t < scene.beat("back")) {
            Vec3d source = t < scene.beat("breath") ? IntroDragonPose.throat(scene, t) : IntroDragonPose.mouth(scene, t);
            sample = new Shot(source, sky.add(0, GreedSkyMotion.impactLift(t - scene.beat("bloom")), 0));
        } else {
            Vec3d chest = scene.point("target", t);
            sample = t < scene.beat("burst") ? new Shot(sky, chest) : new Shot(chest, sky);
        }
        StolenBreath.draw(new SkyMesh(sample, new MatrixStack().peek(), Vec3d.ZERO), track, scene, t, detail);
        require(sample.count % 4 == 0 && sample.count < 5000, "Invalid breath mesh or excess vertices at " + t);
        return sample;
    }

    private static final class Shot implements VertexConsumer {
        final Vec3d start, span;
        Vec3d first, previous;
        int count;
        double reach, sum, midWidthSquared, spraySquared, signedVolume;
        double startSquared = Double.POSITIVE_INFINITY, endSquared = Double.POSITIVE_INFINITY;

        Shot(Vec3d start, Vec3d end) {
            this.start = start;
            span = end.subtract(start);
        }

        @Override public VertexConsumer vertex(float x, float y, float z) {
            require(Float.isFinite(x) && Float.isFinite(y) && Float.isFinite(z), "Non-finite breath vertex");
            Vec3d p = new Vec3d(x, y, z).subtract(start);
            double u = p.dotProduct(span) / span.lengthSquared();
            double widthSquared = p.lengthSquared() - u * u * span.lengthSquared();
            // Triangulate each quad as ABC and ACD, each with the shot origin as fourth point.
            if (count % 4 == 0) first = p;
            if (count % 4 >= 2) signedVolume += first.dotProduct(previous.crossProduct(p)) / 6;
            previous = p;
            count++;
            sum += u;
            reach = Math.max(reach, u);
            startSquared = Math.min(startSquared, p.lengthSquared());
            endSquared = Math.min(endSquared, p.squaredDistanceTo(span));
            if (u > .4 && u < .6) midWidthSquared = Math.max(midWidthSquared, widthSquared);
            if (u > .7) spraySquared = Math.max(spraySquared, widthSquared);
            return this;
        }

        @Override public VertexConsumer texture(float u, float v) { return this; }
        @Override public VertexConsumer color(int r, int g, int b, int a) { return this; }
        @Override public VertexConsumer overlay(int u, int v) { return this; }
        @Override public VertexConsumer light(int u, int v) { return this; }
        @Override public VertexConsumer normal(float x, float y, float z) { return this; }
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
