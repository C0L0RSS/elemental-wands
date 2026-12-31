package com.anton.elementalwands.client;

import com.anton.elementalwands.end.EndIntroTrack;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.client.model.ModelPart;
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
    private static Path path;

    static IntroDragonPose at(EndIntroTrack.Scene scene, double t) {
        if (scene.full()) path(scene, t + 2);
        return pose(scene, t);
    }

    private static IntroDragonPose pose(EndIntroTrack.Scene scene, double t) {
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

    static void orient(MatrixStack matrices, EnderDragonEntityRenderState state) {
        // The vanilla renderer turns by the seventh frame and banks on its height history.
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-state.getLerpedFrame(7).yRot()));
        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(10 * (float) (state.getLerpedFrame(5).y() - state.getLerpedFrame(10).y())));
        matrices.translate(0, 0, 1);
        matrices.scale(-1, -1, 1);
        matrices.translate(0, -1.501f, 0);
    }

    /** The dragon and its effects use the same roll, even in an offline pose check without mixins. */
    public void foldWing(ModelPart wing, ModelPart tip, boolean rightWing) {
        float weight = rightWing ? right : left;
        wing.roll = MathHelper.lerp(weight, wing.roll, rightWing ? -.48f : .48f);
        tip.roll = MathHelper.lerp(weight, tip.roll, rightWing ? -.79f : .79f);
    }

    private static Path path(EndIntroTrack.Scene scene, double t) {
        if (path == null || path.scene != scene) path = new Path(scene);
        path.prepare(Math.max(path.start, (int) Math.floor(t) + 1));
        return path;
    }

    /** A jet remembers the exact mouth position when each part of it left the dragon. */
    public static Vec3d mouth(EndIntroTrack.Scene scene, double t) {
        Path p = path(scene, t);
        return p.at(p.lips, t);
    }

    public static Vec3d throat(EndIntroTrack.Scene scene, double t) {
        Path p = path(scene, t);
        return p.at(p.throat, t);
    }

    /** Upper face of the right leading strut, for the arm and the splash it leaves behind. */
    public static Vec3d wound(EndIntroTrack.Scene scene, double t) {
        Path p = path(scene, t);
        return p.at(p.wound, t);
    }

    /** Underside of the outer end of the same wing. */
    public static Vec3d wingtip(EndIntroTrack.Scene scene, double t) {
        Path p = path(scene, t);
        return p.at(p.tips, t);
    }

    /** Local axes at the wound. Positive distances run outward, up and back over the membrane. */
    public record Wing(Vec3d centre, Vec3d out, Vec3d up, Vec3d back) {
        public Vec3d place(double x, double y, double z) {
            return centre.add(x * out.x + y * up.x + z * back.x,
                    x * out.y + y * up.y + z * back.y, x * out.z + y * up.z + z * back.z);
        }
    }

    public static Wing wing(EndIntroTrack.Scene scene, double t) {
        Path p = path(scene, t);
        double k = p.offset(t);
        int i = (int) k;
        Wing a = p.wings[i];
        if (k == i) return a;
        Wing b = p.wings[i + 1];
        double f = k - i;
        return new Wing(a.centre.lerp(b.centre, f), a.out.lerp(b.out, f).normalize(),
                a.up.lerp(b.up, f).normalize(), a.back.lerp(b.back, f).normalize());
    }

    /** Bake a little ahead of the rendered pose. A seek or a late join can request the same
     * samples immediately. No pose depends on how many renders the client has already seen. */
    private static final class Path {
        private final EndIntroTrack.Scene scene;
        private final int start;
        private final Vec3d[] lips, throat, wound, tips;
        private final Wing[] wings;
        private Sampler sampler;
        private int count;

        private Path(EndIntroTrack.Scene scene) {
            this.scene = scene;
            start = Math.max(0, scene.beat("wound") - 32);
            int size = Math.max(scene.beat("catch") + 12, scene.beat("breath_end")) - start + 1;
            lips = new Vec3d[size];
            throat = new Vec3d[size];
            wound = new Vec3d[size];
            tips = new Vec3d[size];
            wings = new Wing[size];
        }

        private void prepare(int last) {
            if (last < start + count || count == wings.length) return;
            if (sampler == null) sampler = new Sampler(scene, start);
            while (count < wings.length && start + count <= last) {
                sampler.sample(this, count);
                count++;
            }
            if (count == wings.length) sampler = null;
        }

        private double offset(double t) {
            return MathHelper.clamp(t - start, 0, wings.length - 1);
        }

        private Vec3d at(Vec3d[] anchors, double t) {
            double k = offset(t);
            int i = (int) k;
            return k == i ? anchors[i] : anchors[i].lerp(anchors[i + 1], k - i);
        }
    }

    private static final class Sampler {
        private final DragonEntityModel model = new DragonEntityModel(DragonEntityModel.createTexturedModelData().createModel());
        private final ModelPart head = model.getRootPart().getChild("head");
        private final ModelPart body = model.getRootPart().getChild("body");
        private final ModelPart rightWing = body.getChild("right_wing");
        private final ModelPart rightTip = rightWing.getChild("right_wing_tip");
        private final EnderDragonEntityRenderState state = new EnderDragonEntityRenderState();
        private final MatrixStack matrices = new MatrixStack();
        private final org.joml.Vector3f tmp = new org.joml.Vector3f();

        Sampler(EndIntroTrack.Scene scene, int start) {
            state.tickProgress = 1;
            for (int i = start - 64; i < start; i++) {
                state.frameTracker.tick(scene.point("dragon", i).y, scene.value("d_yaw", i));
            }
        }

        private Vec3d point(Vec3d centre, float x, float y, float z) {
            matrices.peek().getPositionMatrix().transformPosition(x, y, z, tmp);
            return centre.add(tmp.x, tmp.y, tmp.z);
        }

        private Vec3d axis(float x, float y, float z) {
            matrices.peek().getPositionMatrix().transformDirection(x, y, z, tmp);
            return new Vec3d(tmp.x, tmp.y, tmp.z).normalize();
        }

        void sample(Path path, int index) {
            EndIntroTrack.Scene scene = path.scene;
            int i = index + path.start;
            Vec3d centre = scene.point("dragon", i);
            state.frameTracker.tick(centre.y, scene.value("d_yaw", i));
            state.wingPosition = scene.value("wing", i);
            model.setAngles(state);
            // This scratch state deliberately carries no render data, so apply the fold once here.
            pose(scene, i).foldWing(rightWing, rightTip, true);
            matrices.push();
            bank(matrices, scene, i);
            orient(matrices, state);
            model.getRootPart().applyTransform(matrices);

            matrices.push();
            head.applyTransform(matrices);
            float down = (4 + 6 * MathHelper.sin(scene.value("d_jaw", i))) / 16;
            path.lips[index] = point(centre, 0, down, -21f / 16);
            path.throat[index] = point(centre, 0, .276f, -.59f);
            matrices.pop();

            body.applyTransform(matrices);
            rightWing.applyTransform(matrices);
            Wing wing = new Wing(point(centre, -43f / 16, 0, 0), axis(-1, 0, 0), axis(0, -1, 0), axis(0, 0, 1));
            path.wings[index] = wing;
            path.wound[index] = wing.place(0, .24, -.08);
            rightTip.applyTransform(matrices);
            path.tips[index] = point(centre, -3.5f, .12f, 0);
            matrices.pop();
        }
    }
}
