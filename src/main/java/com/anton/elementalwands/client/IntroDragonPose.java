package com.anton.elementalwands.client;

import com.anton.elementalwands.end.EndIntroTrack;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.client.render.entity.DragonEntityModel;
import net.minecraft.client.render.entity.state.EnderDragonEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;
import org.joml.Quaternionf;

/**
 * Additional motion for the intro actor only. The jaw opens on the growl and the breath, independently
 * of the wing cycle. After the last hit the two wings give out one after the other.
 */
public record IntroDragonPose(float jaw, float left, float right) {
    public static final RenderStateDataKey<IntroDragonPose> POSE = RenderStateDataKey.create(() -> "First Wizard dragon");
    private static LipPath path;

    static IntroDragonPose at(EndIntroTrack.Scene scene, double t) {
        return new IntroDragonPose(scene.value("d_jaw", t), scene.value("d_left", t), scene.value("d_right", t));
    }

    /** Pitch about the dragon's right side, roll about its forward axis, pivoting at the ribcage. */
    static void bank(MatrixStack matrices, EndIntroTrack.Scene scene, double t) {
        double yaw = Math.toRadians(scene.value("d_yaw", t));
        float pitch = (float) Math.toRadians(scene.value("d_pitch", t)), roll = (float) Math.toRadians(scene.value("d_roll", t));
        float fx = (float) Math.sin(yaw), fz = (float) -Math.cos(yaw);
        matrices.translate(0, 1.5, 0);
        matrices.multiply(new Quaternionf().rotateAxis(roll, fx, 0, fz).rotateAxis(pitch, -fz, 0, fx));
        matrices.translate(0, -1.5, 0);
    }

    /**
     * Sample the actual vanilla head in flight. Each ring of fire was breathed at a different moment.
     * Cache just those positions, independent of the frame rate or when this watcher arrived.
     */
    public static Vec3d mouth(EndIntroTrack.Scene scene, double t) {
        if (path == null || path.scene != scene) path = new LipPath(scene);
        return path.at(path.lips, t);
    }

    /** In the back of the same opening, in line with the light inside the vanilla mouth. */
    public static Vec3d throat(EndIntroTrack.Scene scene, double t) {
        if (path == null || path.scene != scene) path = new LipPath(scene);
        return path.at(path.throat, t);
    }

    private static final class LipPath {
        private final EndIntroTrack.Scene scene;
        private final int start;
        private final Vec3d[] lips, throat;

        private LipPath(EndIntroTrack.Scene scene) {
            this.scene = scene;
            start = scene.beat("breath") - 10;
            int last = scene.beat("breath_end");
            lips = new Vec3d[last - start + 1];
            throat = new Vec3d[lips.length];
            var model = new DragonEntityModel(DragonEntityModel.createTexturedModelData().createModel());
            var state = new EnderDragonEntityRenderState();
            state.tickProgress = 1;
            MatrixStack matrices = new MatrixStack();
            for (int i = start - 64; i <= last; i++) {
                Vec3d centre = scene.point("dragon", i);
                state.frameTracker.tick(centre.y, scene.value("d_yaw", i));
                if (i < start) continue;
                state.wingPosition = scene.value("wing", i);
                model.setAngles(state);
                matrices.push();
                bank(matrices, scene, i);
                // The vanilla renderer turns by the seventh frame and banks on its height history.
                matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-state.getLerpedFrame(7).yRot()));
                matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(10 * (float) (state.getLerpedFrame(5).y() - state.getLerpedFrame(10).y())));
                matrices.translate(0, 0, 1);
                matrices.scale(-1, -1, 1);
                matrices.translate(0, -1.501f, 0);
                model.getRootPart().applyTransform(matrices);
                model.getRootPart().getChild("head").applyTransform(matrices);
                // Inside the lip, half way down the opening toward the rotated lower jaw.
                float down = (4 + 6 * MathHelper.sin(scene.value("d_jaw", i))) / 16;
                var tip = matrices.peek().getPositionMatrix().transformPosition(0, down, -21f / 16, new org.joml.Vector3f());
                lips[i - start] = centre.add(tip.x, tip.y, tip.z);
                matrices.peek().getPositionMatrix().transformPosition(0, .276f, -.59f, tip);
                throat[i - start] = centre.add(tip.x, tip.y, tip.z);
                matrices.pop();
            }
        }

        Vec3d at(Vec3d[] anchors, double t) {
            double offset = MathHelper.clamp(t - start, 0, anchors.length - 1);
            int i = (int) offset;
            return i == anchors.length - 1 ? anchors[i] : anchors[i].lerp(anchors[i + 1], offset - i);
        }
    }
}
