package com.anton.elementalwands.client.blockink;

import com.anton.elementalwands.end.EndIntroTrack;
import net.minecraft.client.model.Dilation;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** Follow the actual cap quads down to the first sole and into the held item on both cuts. */
public final class CopyBirthContract {
    private CopyBirthContract() {}

    public static void run() {
        var track = EndIntroTrack.get();
        for (boolean full : new boolean[] {true, false}) {
            var scene = track.scene(full);
            require(scene.beat("title") - scene.beat("touch") == CopyBirth.TITLE, "Shoulder hitch misses the title");
            for (int hand : new int[] {-1, 1}) {
                for (boolean slim : new boolean[] {true, false}) {
                    title(hand, slim);
                    double boot = scene.beat("form") + 4;
                    var birth = new CopyBirth(boot - scene.beat("touch"), hand, slim);
                    var leg = birth.leg(hand);
                    Vec3d sole = leg.point(0, 12 * (1 - leg.grown()), .82);
                    require(sole.y > .1 && birth.leg(-hand).grown() == 0, "The first boot must clear the pool alone");
                    contact(scene, boot, birth, sole);
                    for (double t = scene.beat("strand") + .5; t < scene.beat("formed"); t += 2.5) {
                        var b = new CopyBirth(t - scene.beat("touch"), hand, slim);
                        require(b.head().grown() == 1 && b.arm(hand).grown() == 1, "The wand arrived before its owner");
                        contact(scene, t, b, held(b));
                    }
                }
            }
        }
    }

    private static void title(int hand, boolean slim) {
        var model = new PlayerEntityModel(PlayerEntityModel.getTexturedModelData(Dilation.NONE, slim)
                .getRoot().createPart(64, 64), slim);
        var wand = hand == 1 ? model.leftArm : model.rightArm;
        float initial = model.leftArm.originY;
        CopyForming.recognition(model, new CopyBirth(CopyBirth.TITLE + 29, hand, slim));
        require(model.head.roll == 0 && model.leftArm.originY == initial, "The copy reacted before the flicker");
        CopyForming.recognition(model, new CopyBirth(CopyBirth.TITLE + 44, hand, slim));
        require(model.head.roll < -.1f && model.leftArm.originY < initial - .5, "The left shoulder missed its cue");
        model.resetTransforms();
        CopyForming.recognition(model, new CopyBirth(CopyBirth.TITLE + 66, hand, slim));
        require(wand.pitch > .09f, "The wand stayed up after the hitch");
        model.resetTransforms();
        CopyForming.recognition(model, new CopyBirth(515, hand, slim));
        require(model.head.roll == 0 && wand.pitch == 0 && model.leftArm.originY == initial,
                "The reaction carried into combat");
    }

    /** Reconstruct the player renderer's rotation, including its slim-arm offset before applying the grip. */
    private static Vec3d held(CopyBirth birth) {
        var arm = birth.arm(birth.hand());
        Vec3d pivot = arm.pivot().add(birth.slim() ? -.5 * birth.hand() : 0, 0, 0);
        Vector3f p = new Matrix4f().translation((float) pivot.x, (float) pivot.y, (float) pivot.z)
                .rotateZYX((float) arm.roll(), (float) arm.yaw(), (float) arm.pitch())
                .transformPosition(new Vector3f(birth.hand(), 7.44f, 0));
        return WizardBody.frameOf(p.x, p.y, p.z);
    }

    private static void contact(EndIntroTrack.Scene scene, double t, CopyBirth b, Vec3d local) {
        var track = EndIntroTrack.get();
        var sky = new GreedSky(track, scene, t, 0, t / 20, scene.full());
        var out = new Contact(track.form().add(local));
        new SkyPour(sky.centre(), track.form(), b.hand(), scene.value("drape", t), scene.value("top", t),
                scene.value("formed", t), t / 20, b.age(), scene.full(), b.slim())
                .draw(new SkyMesh(out, new MatrixStack().peek(), Vec3d.ZERO));
        require(out.found && out.count % 4 == 0, "No wet contact at " + t + " for " + b);
    }

    private static final class Contact implements VertexConsumer {
        final Vec3d goal;
        int count;
        double sx, sy, sz;
        boolean found;

        Contact(Vec3d goal) { this.goal = goal; }

        @Override public VertexConsumer vertex(float x, float y, float z) {
            sx += x; sy += y; sz += z;
            if (++count % 4 == 0) {
                if (goal.squaredDistanceTo(.25 * sx, .25 * sy, .25 * sz) < 1e-8) found = true;
                sx = sy = sz = 0;
            }
            return this;
        }
        @Override public VertexConsumer texture(float u, float v) { return this; }
        @Override public VertexConsumer color(int r, int g, int b, int a) { return this; }
        @Override public VertexConsumer overlay(int u, int v) { return this; }
        @Override public VertexConsumer light(int u, int v) { return this; }
        @Override public VertexConsumer normal(float x, float y, float z) { return this; }
    }

    private static void require(boolean ok, String reason) {
        if (!ok) throw new AssertionError(reason);
    }
}
