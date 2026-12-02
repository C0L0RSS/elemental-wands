package com.anton.elementalwands.client.renderer;

import com.anton.elementalwands.client.blockfire.BlockFireKit;
import com.anton.elementalwands.network.WandBearing;
import java.util.Arrays;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import org.joml.Vector3f;

/** One render snapshot of the private trail. The filament uses the bright center texel of the vanilla star. */
record BearingMesh(Vec3d[] launches, Vec3d forward, double archScale, double age,
                   Vec3d camera, Vec3d right, Vec3d up, boolean firstPerson, boolean crossing) {
    static final BearingMesh EMPTY = new BearingMesh(new Vec3d[0], Vec3d.ZERO, 0, 0, Vec3d.ZERO, Vec3d.ZERO, Vec3d.ZERO, false, false);
    private static final RenderLayer LIGHT = RenderLayer.getEntityTranslucentEmissive(
            Identifier.ofVanilla("textures/particle/glow.png"));
    // Minecraft paints its seven-pixel star in the upper-left seven texels of an 8x8 image.
    private static final float EDGE = 7f / 8f, CENTER = EDGE / 2;

    static BearingMesh capture(Vec3d[] launches, int newest, Vec3d forward, double archScale, double age, Camera camera,
                               boolean crossing) {
        return new BearingMesh(Arrays.copyOf(launches, newest + 1), forward, archScale, age, camera.getPos(),
                new Vec3d(new Vector3f(1, 0, 0).rotate(camera.getRotation())),
                new Vec3d(new Vector3f(0, 1, 0).rotate(camera.getRotation())), !camera.isThirdPerson(), crossing);
    }

    void draw(MatrixStack.Entry pose, VertexConsumerProvider consumers) {
        if (launches.length == 0) return;
        var out = consumers.getBuffer(LIGHT);
        Vec3d side = new Vec3d(-forward.z, 0, forward.x);
        Vec3d front = right.crossProduct(up);
        Vec3d previous = null;
        double previousVisibility = 0;
        for (int i = 0; i < launches.length; i++) {
            double elapsed = age - i * WandBearing.EMIT_EVERY_TICKS;
            double t = elapsed / WandBearing.FLIGHT_TICKS;
            if (t < 0 || t >= 1) continue;

            Vec3d center = launches[i].subtract(camera).add(forward.multiply(WandBearing.REACH * t))
                    .add(0, archScale * WandBearing.rise(t), 0);
            double visibility = (.22 + .78 * BlockFireKit.smoothstep(elapsed / 18))
                    * BlockFireKit.smoothstep((WandBearing.FLIGHT_TICKS - elapsed) / 16)
                    * SpellViewClearance.opacity(firstPerson, center.length(), .13);
            if (previous != null) {
                thread(out, pose, previous, center, Math.min(visibility, previousVisibility));
            }
            previous = center;
            previousVisibility = visibility;
            if (visibility < .008) continue;

            double phase = BlockFireKit.TAU * BlockFireKit.rnd(i + .4);
            double flutter = elapsed * (.18 + .07 * BlockFireKit.rnd(i + .7)) + phase;
            double swell = .5 + .5 * Math.cos(flutter);
            double flash = swell * swell * swell;
            double drift = .035 * Math.sin(Math.PI * t);
            Vec3d light = center.add(side.multiply(drift * Math.sin(flutter)))
                    .add(0, archScale * drift * .7 * Math.cos(flutter * .8 + phase), 0);
            double radius = (i % 4 == 0 ? .055 + .13 * flash : .026 + .065 * flash) * Math.sqrt(visibility);
            double roll = .27 * Math.sin(flutter * .55 + phase);
            Vec3d wing = right.multiply(Math.cos(roll)).add(up.multiply(Math.sin(roll)))
                    .multiply(radius * (.70 + .18 * swell));
            Vec3d tall = up.multiply(Math.cos(roll)).subtract(right.multiply(Math.sin(roll))).multiply(radius);
            Vec3d fold = front.multiply(radius * (.14 + .12 * Math.sin(flutter)));
            // A warm pixel edge survives against the sky. The inner light blooms and fades on its own beat.
            // A crossing reading is violet: it leads to a doorway, not to a fight.
            star(out, pose, light, wing, tall, fold, tint(crossing ? 0xb866ff : 0xffbb57, visibility * (.44 + .48 * flash)));
            star(out, pose, light.add(front.multiply(.003)), wing.multiply(.66), tall.multiply(.76),
                    fold, tint(crossing ? 0xf3e0ff : 0xfff5cb, visibility * (.32 + .68 * flash)));
        }
        if (consumers instanceof VertexConsumerProvider.Immediate immediate) immediate.draw(LIGHT);
    }

    private void thread(VertexConsumer out, MatrixStack.Entry pose, Vec3d a, Vec3d b, double visibility) {
        Vec3d along = b.subtract(a);
        // Leave a break if a teleport or a sudden hand change separated two births.
        if (visibility < .02 || along.lengthSquared() > .75 * .75) return;
        Vec3d across = along.crossProduct(a.add(b)).normalize().multiply(.012 * visibility);
        int gold = tint(crossing ? 0xc78bff : 0xffcf78, .48 * visibility);
        vertex(out, pose, a.subtract(across), CENTER, CENTER, gold);
        vertex(out, pose, b.subtract(across), CENTER, CENTER, gold);
        vertex(out, pose, b.add(across), CENTER, CENTER, gold);
        vertex(out, pose, a.add(across), CENTER, CENTER, gold);
    }

    /** Two slim wings share a raised spine, so each pixel glint catches the light as it flutters. */
    private static void star(VertexConsumer out, MatrixStack.Entry pose, Vec3d center, Vec3d wing, Vec3d tall,
                             Vec3d fold, int color) {
        Vec3d left = center.subtract(wing), ridge = center.add(fold), right = center.add(wing);
        Vec3d bottom = ridge.subtract(tall), top = ridge.add(tall);
        vertex(out, pose, left.subtract(tall), 0, EDGE, color);
        vertex(out, pose, bottom, CENTER, EDGE, color);
        vertex(out, pose, top, CENTER, 0, color);
        vertex(out, pose, left.add(tall), 0, 0, color);
        vertex(out, pose, bottom, CENTER, EDGE, color);
        vertex(out, pose, right.subtract(tall), EDGE, EDGE, color);
        vertex(out, pose, right.add(tall), EDGE, 0, color);
        vertex(out, pose, top, CENTER, 0, color);
    }

    private static int tint(int rgb, double alpha) {
        return (int)Math.round(255 * alpha) << 24 | rgb;
    }

    private static void vertex(VertexConsumer out, MatrixStack.Entry pose, Vec3d point, float u, float v, int color) {
        out.vertex(pose, (float)point.x, (float)point.y, (float)point.z).color(color).texture(u, v)
                .overlay(OverlayTexture.DEFAULT_UV).light(LightmapTextureManager.MAX_LIGHT_COORDINATE)
                .normal(pose, 0, 1, 0);
    }
}
