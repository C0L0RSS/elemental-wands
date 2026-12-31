package com.anton.elementalwands.client.blockink;

import static com.anton.elementalwands.client.blockfire.BlockFireKit.*;
import static com.anton.elementalwands.client.blockink.SkyMesh.*;

import com.anton.elementalwands.client.FirstWizardIntroClient;
import com.anton.elementalwands.client.renderer.FirstWizardRenderer;
import com.anton.elementalwands.end.EndIntroTrack;
import com.anton.elementalwands.entity.firstwizard.FirstWizardEntity;
import com.anton.elementalwands.entity.firstwizard.GreedName;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.player.PlayerSkinType;
import net.minecraft.util.Arm;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;

/**
 * The ink uncovers the actual player's skin one row at a time. Only parts crossing
 * the liquid edge need the feature pass. Completed parts use the regular player renderer.
 */
public final class CopyForming extends FeatureRenderer<PlayerEntityRenderState, PlayerEntityModel> {
    private static final RenderStateDataKey<CopyBirth> LOOK = RenderStateDataKey.create(() -> "First Wizard forming");
    private static final CopyBirth WHOLE = new CopyBirth(515, -1, false);

    public CopyForming(FeatureRendererContext<PlayerEntityRenderState, PlayerEntityModel> context) {
        super(context);
    }

    public static float formed(FirstWizardEntity copy, float delta) {
        double scene = FirstWizardIntroClient.formed(copy.getId(), delta);
        return scene >= 0 ? (float) scene : copy.formed();
    }

    /** If the entity arrived before the scene packet, recover the pose from the server's progress.
     * The short and long cuts share the entire formation. */
    private static double age(FirstWizardEntity copy, float delta, float formed) {
        if (FirstWizardIntroClient.sceneCopy() == copy.getId()) {
            return FirstWizardIntroClient.sceneTime(delta) - FirstWizardIntroClient.scene().beat("touch");
        }
        if (formed <= 0) return 0;
        EndIntroTrack.Scene scene = EndIntroTrack.get().scene(false);
        int lo = scene.beat("form"), hi = scene.beat("formed");
        while (lo < hi) {
            int mid = (lo + hi) / 2;
            if (scene.value("formed", mid) < formed) lo = mid + 1;
            else hi = mid;
        }
        return lo - scene.beat("touch");
    }

    public static void capture(FirstWizardEntity copy, FirstWizardRenderer.State state, float delta) {
        float formed = formed(copy, delta);
        double raised = FirstWizardIntroClient.raised(copy.getId(), delta);
        PlayerEntityRenderState skin = state.appearance;
        double age = formed >= 1 && raised < 0 ? WHOLE.age() : age(copy, delta, formed);
        if (age >= WHOLE.age()) {
            skin.setData(LOOK, WHOLE);
            return;
        }
        CopyBirth birth = new CopyBirth(age, copy.getMainArm() == Arm.LEFT ? 1 : -1,
                skin.skinTextures.model() == PlayerSkinType.SLIM);
        skin.setData(LOOK, birth);
        if (formed < .25f) state.invisible = true; // only suppress the outer shadow
        if (birth.age() <= 296) {
            skin.rightHandItemState.clear();
            skin.leftHandItemState.clear();
        }
        if (formed <= 0) MinecraftClient.getInstance().getPlayerSkinCache().getFuture(copy.profile());
    }

    /** The item coalesces about the very same point the strand reaches, then dips as the wrist catches it. */
    public static void wand(PlayerEntityRenderState state, Arm arm, MatrixStack m) {
        CopyBirth b = state.getDataOrDefault(LOOK, WHOLE);
        if (b == WHOLE) return;
        Vec3d grip = WizardBody.grip(arm).multiply(1. / 16);
        m.translate(grip.x, grip.y, grip.z);
        // The wood snaps up, dips under its weight and settles clear of the body during the title.
        double present = b.from(320, 358) - b.from(480, WHOLE.age());
        m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees((float) (-b.hand() * 57 * present)));
        m.multiply(RotationAxis.POSITIVE_X.rotationDegrees((float) (b.flick() + 11 * present + 9 * b.drop())));
        float length = (float) b.wandLength();
        m.scale(length, length, length);
        m.translate(-grip.x, -grip.y, -grip.z);
    }

    /** PlayerEntityModel resets visibility on its limbs and torso each frame, but leaves the head alone. */
    public static void shape(PlayerEntityModel model, PlayerEntityRenderState state) {
        CopyBirth b = state.getDataOrDefault(LOOK, WHOLE);
        model.head.visible = true;
        if (b.age() >= 370) {
            if (b != WHOLE) recognition(model, b);
            return;
        }
        double idle = b.from(337, 370);
        pose(model.rightLeg, b.leg(-1), idle);
        pose(model.leftLeg, b.leg(1), idle);
        pose(model.body, b.body(), idle);
        pose(model.rightArm, b.arm(-1), idle);
        pose(model.leftArm, b.arm(1), idle);
        pose(model.head, b.head(), idle);
    }

    /** Hold eye contact. On the first flicker the head tips the same way it will in phase two.
     * The break catches in the left shoulder. The weight reaches the wand a moment later. */
    static void recognition(PlayerEntityModel model, CopyBirth birth) {
        double first = CopyBirth.TITLE + GreedName.CARD.hold();
        double cant = birth.from(first - GreedName.FLICKER_BEFORE, first + 2) - birth.from(first + 36, first + 73);
        double hitch = birth.beat(first + 4, 6) - .34 * birth.beat(first + 11, 7);
        double low = birth.drop();
        model.head.roll -= .165f * cant + .029f * hitch;
        model.head.pitch += .068f * low - .031f * hitch;
        model.head.originX -= .17f * cant;
        model.leftArm.originY -= .66f * hitch;
        model.leftArm.roll -= .098f * hitch;
        model.leftArm.pitch += .07f * hitch;
        ModelPart wand = birth.hand() == 1 ? model.leftArm : model.rightArm;
        wand.pitch += .105f * low;
        wand.roll -= birth.hand() * .08f * low;
        wand.originY += .26f * low;
    }

    private static void pose(ModelPart part, CopyBirth.Part p, double idle) {
        part.visible = p.grown() >= 1;
        part.originX = (float) lerp(p.pivot().x, part.originX, idle);
        part.originY = (float) lerp(p.pivot().y, part.originY, idle);
        part.originZ = (float) lerp(p.pivot().z, part.originZ, idle);
        part.pitch = (float) lerp(p.pitch(), part.pitch, idle);
        part.yaw = (float) lerp(p.yaw(), part.yaw, idle);
        part.roll = (float) lerp(p.roll(), part.roll, idle);
    }

    @Override public void render(MatrixStack m, OrderedRenderCommandQueue q, int light, PlayerEntityRenderState s,
                                 float limbAngle, float limbDistance) {
        CopyBirth b = s.getDataOrDefault(LOOK, WHOLE);
        if (b == WHOLE || b.age() <= 10 || b.head().grown() >= 1 || s.invisible) return;
        PlayerEntityModel model = getContextModel();
        RenderLayer skin = model.getLayer(s.skinTextures.body().texturePath());
        m.push();
        model.getRootPart().applyTransform(m);
        reveal(m, q, skin, light, model.leftLeg, b.leg(1), false, b.age());
        reveal(m, q, skin, light, model.rightLeg, b.leg(-1), false, b.age());
        reveal(m, q, skin, light, model.body, b.body(), false, b.age());
        reveal(m, q, skin, light, model.leftArm, b.arm(1), true, b.age());
        reveal(m, q, skin, light, model.rightArm, b.arm(-1), true, b.age());
        reveal(m, q, skin, light, model.head, b.head(), false, b.age());
        if (b.crown() > 0) {
            model.head.applyTransform(m);
            m.scale(1 / 16f, 1 / 16f, 1 / 16f);
            q.submitCustom(m, RenderLayer.getEntityCutoutNoCull(TEXTURE), (pose, out) ->
                    hood(new SkyMesh(out, pose, Vec3d.ZERO), b));
        }
        m.pop();
    }

    /** Take both layers straight from the baked skin. This also preserves slim arms, mirrored UVs
     * and the dilation of the hat/sleeves. The queue captures the posed matrix and immutable cuboid. */
    private static void reveal(MatrixStack m, OrderedRenderCommandQueue q, RenderLayer skin, int light,
                               ModelPart part, CopyBirth.Part p, boolean down, double age) {
        if (p.grown() <= 0 || p.grown() >= 1) return;
        part.forEachCuboid(m, (entry, path, index, cube) -> {
            if (path.startsWith("/bulge_")) return;
            m.push();
            m.scale(1 / 16f, 1 / 16f, 1 / 16f);
            q.submitCustom(m, skin, (pose, out) -> slice(pose, out, light, cube, p.grown(), down));
            if (path.isEmpty() && cube.maxZ - cube.minZ <= 4) {
                q.submitCustom(m, RenderLayer.getEntityCutoutNoCull(TEXTURE), (pose, out) ->
                        edge(new SkyMesh(out, pose, Vec3d.ZERO), cube, p.grown(), down, age));
            }
            m.pop();
        });
    }

    /** A dark silhouette is already present as the camera comes in. Uncover the face from the
     * chin, leaving the last of the hood to curl away at the crown as the strand slips sideways. */
    private static void hood(SkyMesh m, CopyBirth birth) {
        double k = birth.head().grown(), filled = birth.crown(), drain = 1 - birth.from(262, 276);
        double size = 4.64 * smoothstep(filled * 1.18) * drain;
        double rim = (.38 - 8.3 * k) * filled;
        double high = -8.66 * filled;
        double middle = lerp(rim, high, .74);
        double peel = birth.hand() * (1 - drain) * 3.96;
        Joint hem = joint(v(peel, rim, 0), X, Z, size, size);
        Joint upper = joint(v(peel, middle, 0), X, Z, size, size);
        Joint crown = joint(v(peel, high, 0), X, Z, size * .83, size * .83);
        double u = .22 + .013 * Math.cos(birth.age() * .13);
        m.skin(crown.a(), u, .27, 0xffffff);
        m.skin(crown.b(), u + .09, .27, 0xffffff);
        m.skin(crown.c(), u + .09, .47, 0xffffff);
        m.skin(crown.d(), u, .47, 0xffffff);
        m.join(crown, upper, RIM, PLUM);
        m.join(upper, hem, INK, PLUM);
        if (k == 0) m.face(hem.a(), hem.b(), hem.c(), hem.d(), INK);
        // Separate rivulets around all four sides leave the hat and its transparent pixels intact.
        Vec3d[] corners = {hem.a(), hem.b(), hem.c(), hem.d(), hem.a()};
        for (int side = 0; side < 4; side++) {
            for (int i = 0; i < 8; i++) {
                double wave = .5 + .5 * Math.sin(i * 2.13 + side * 3.34 + birth.age() * .26);
                Vec3d a = corners[side].lerp(corners[side + 1], i / 8.);
                Vec3d b = corners[side].lerp(corners[side + 1], (i + 1.) / 8);
                double length = (.37 + .92 * wave * wave) * filled * drain;
                m.face(a, b, b.add(0, length, 0), a.add(0, length, 0), mix(PLUM, AMETHYST, wave * .64));
            }
        }
    }

    /** Move the advancing end of each vertical face and its UV by exactly the same fraction.
     * The end face itself rides just under the moving ink and is already textured as the ink recedes. */
    private static void slice(MatrixStack.Entry pose, VertexConsumer out, int light, ModelPart.Cuboid cube,
                              double progress, boolean down) {
        float lo = cube.minY, hi = cube.maxY;
        for (ModelPart.Quad face : cube.sides) {
            if (face.direction().y() < 0) lo = face.vertices()[0].y();
            if (face.direction().y() > 0) hi = face.vertices()[0].y();
        }
        float cut = (float) lerp(lo, hi, down ? progress : 1 - progress);
        for (ModelPart.Quad face : cube.sides) {
            var n = face.direction();
            var corners = face.vertices();
            for (int i = 0; i < 4; i++) {
                var v = corners[i];
                float y = v.y(), texV = v.v();
                if (down ? y > cut : y < cut) {
                    if (n.y() == 0) {
                        var opposite = corners[(i + 1) % 4];
                        if (y == opposite.y()) opposite = corners[(i + 3) % 4];
                        texV = (float) lerp(opposite.v(), texV, progress);
                    }
                    y = cut;
                }
                out.vertex(pose, v.x(), y, v.z()).color(-1).texture(v.u(), texV)
                        .overlay(OverlayTexture.DEFAULT_UV).light(light).normal(pose, n.x(), n.y(), n.z());
            }
        }
    }

    /** A narrow, broken lip of ink holds the advancing rows together, then draws into the centre. */
    private static void edge(SkyMesh m, ModelPart.Cuboid cube, double k, boolean down, double age) {
        double rim = .32;
        double width = 1 - smoothstep((k - .88) / .12);
        double y = lerp(cube.minY - rim, cube.maxY + rim, down ? k : 1 - k);
        double sign = down ? 1 : -1;
        Vec3d p = new Vec3d((cube.minX + cube.maxX) * .5, y + sign * .52 * width, 0);
        double w = (.5 * (cube.maxX - cube.minX) + rim) * width;
        double h = (.5 * (cube.maxZ - cube.minZ) + rim) * width;
        Joint cap = joint(p, X, Z, w, h);
        Joint base = joint(p.add(0, -sign * .89 * width, 0), X, Z, w, h);
        m.join(base, cap, PLUM, RIM);
        m.face(cap.a(), cap.b(), cap.c(), cap.d(), INK);
        int cells = (int) (cube.maxX - cube.minX);
        for (int i = 0; i < cells; i++) {
            double wave = .5 + .5 * Math.sin(i * 2.45 + .22 * age);
            Vec3d a = cap.a().lerp(cap.b(), i / (double) cells).add(0, 0, -.044);
            Vec3d b = a.add(2 * w / cells, 0, 0);
            Vec3d drip = new Vec3d(0, -sign * (.67 + wave * wave * 1.14) * width, 0);
            Vec3d glint = drip.multiply(.17);
            m.face(a.add(glint), b.add(glint), b.add(drip), a.add(drip), mix(INK, RIM, wave));
            m.face(a, b, b.add(glint), a.add(glint), mix(PLUM, LILAC, (wave - .55) * 1.5));
        }
    }
}
