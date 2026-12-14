package com.anton.elementalwands.client.renderer;

import com.anton.elementalwands.entity.undead.MournerEntity;
import net.minecraft.client.model.Dilation;
import net.minecraft.client.model.ModelData;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.model.ModelPartBuilder;
import net.minecraft.client.model.ModelTransform;
import net.minecraft.client.model.TexturedModelData;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.BipedEntityRenderer;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.render.entity.MobEntityRenderer;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.HeldItemFeatureRenderer;
import net.minecraft.client.render.entity.model.EntityModel;
import net.minecraft.client.render.entity.model.EntityModelLayers;
import net.minecraft.client.render.entity.model.SkeletonEntityModel;
import net.minecraft.client.render.entity.state.SkeletonEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemDisplayContext;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.Arm;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;

/** Minecraft supplies the skeleton, its skin and the held flower. The shroud carries the howl effects. */
public final class MournerRenderer extends MobEntityRenderer<MournerEntity, MournerRenderer.State, MournerRenderer.Body> {
    private static final Identifier SKIN = Identifier.ofVanilla("textures/entity/skeleton/skeleton.png");
    private final ItemStack lily = new ItemStack(Items.LILY_OF_THE_VALLEY);

    public MournerRenderer(EntityRendererFactory.Context context) {
        super(context, new Body(context.getPart(EntityModelLayers.SKELETON)), .45f);
        addFeature(new ShroudLayer(this));
        addFeature(new HeldItemFeatureRenderer<>(this));
    }

    static final class State extends SkeletonEntityRenderState {
        MournerPose pose;
    }

    @Override public State createRenderState() { return new State(); }
    @Override public Identifier getTexture(State state) { return SKIN; }
    @Override protected int getBlockLight(MournerEntity mob, BlockPos pos) { return Math.max(10, super.getBlockLight(mob, pos)); }
    @Override protected Box getBoundingBox(MournerEntity mob) { return super.getBoundingBox(mob).expand(1); }

    @Override public void updateRenderState(MournerEntity mob, State state, float delta) {
        super.updateRenderState(mob, state, delta);
        BipedEntityRenderer.updateBipedRenderState(mob, state, delta, itemModelResolver);
        state.pose = MournerPose.at(mob.mood(), mob.poseTicks(delta), state.age, mob.isStriking());
        // Visual only. The flower's drop chance stays in the loot table.
        itemModelResolver.updateForLivingEntity(state.leftHandItemState, lily, ItemDisplayContext.THIRD_PERSON_LEFT_HAND, mob);
    }

    static final class Body extends SkeletonEntityModel<State> {
        Body(ModelPart skeleton) { super(MournerJoints.articulate(skeleton)); }

        @Override public void setAngles(State s) {
            super.setAngles(s);
            MournerPose p = s.pose;
            float kneel = p.kneel(), drop = p.hipDrop(), bow = p.bow();
            float hipX = .38f * p.sway(), hipZ = 1.6f * kneel - .6f * p.cry();
            // Rotate around the hips so the shoulders, hood and flower follow the same arc.
            body.roll = .052f * p.sway() + .018f * p.tremble();
            body.originX += hipX + 12 * MathHelper.sin(body.roll);
            body.originY += drop + 12 * (1 - MathHelper.cos(bow) * MathHelper.cos(body.roll));
            body.originZ += hipZ - 12 * MathHelper.sin(bow);
            body.pitch = bow;
            head.setOrigin(body.originX, body.originY, body.originZ);
            head.pitch = MathHelper.lerp(kneel, head.pitch, bow + .30f)
                    + .36f * p.breath() - .44f * p.reach() - .21f * p.cry() + .037f * p.tremble();
            head.roll = body.roll + .06f * p.sway() + .028f * p.tremble();
            head.yaw *= (1 - kneel) * (1 - p.reach());
            head.getChild("jaw").pitch = .42f * p.jaw();

            for (int side = -1; side <= 1; side += 2) {
                ModelPart leg = side == 1 ? leftLeg : rightLeg;
                MournerPose.Leg bend = p.leg(side);
                leg.originX += hipX;
                leg.originY += drop;
                leg.originZ += hipZ;
                leg.pitch = leg.pitch * (1 - kneel) * (1 - p.breath()) + bend.thigh();
                leg.getChild("knee").pitch = bend.knee();
                poseArm(side == 1 ? leftArm : rightArm, side, p);
            }
        }

        private void poseArm(ModelPart arm, int side, MournerPose p) {
            boolean lily = side == 1;
            arm.originX += body.originX;
            arm.originY += body.originY + arm.originX * MathHelper.sin(body.roll);
            arm.originZ += body.originZ + 2 * MathHelper.sin(body.pitch);
            float grief = p.grief() * p.kneel();
            float pitch = lily ? -.46f + .22f * grief : MathHelper.lerp(p.kneel(), arm.pitch, -.32f);
            float elbow = lily ? -.82f + .25f * grief : -.09f - .54f * p.kneel();
            float yaw = lily ? .37f : -.15f * p.kneel();
            // Gather the hands over the chest before throwing them wide on the release.
            float open = -side * (1.76f + .49f * p.cry() + side * .075f + .061f * p.tremble());
            float raised = MathHelper.lerp(p.breath(), pitch, lily ? -.26f : -.54f);
            arm.pitch = MathHelper.lerp(p.shove(), MathHelper.lerp(p.reach(), raised, -.32f), -1.37f);
            arm.yaw = MathHelper.lerp(p.shove(), MathHelper.lerp(p.breath(), yaw, side * .58f) * (1 - p.reach()), side * .25f);
            arm.roll = MathHelper.lerp(p.reach(), arm.roll * (1 - p.kneel()) + body.roll, open) * (1 - p.shove());
            float curl = MathHelper.lerp(p.breath(), elbow, lily ? -1.03f : -1.36f);
            arm.getChild("elbow").pitch = MathHelper.lerp(p.reach(), curl, -.48f + .36f * p.cry()) * (1 - p.shove());
        }

        @Override public void setArmAngle(SkeletonEntityRenderState state, Arm arm, MatrixStack matrices) {
            super.setArmAngle(state, arm, matrices);
            ModelPart elbow = (arm == Arm.LEFT ? leftArm : rightArm).getChild("elbow");
            elbow.applyTransform(matrices);
            matrices.translate(0, -elbow.originY / 16, 0);
        }
    }

    private static final class ShroudLayer extends FeatureRenderer<State, Body> {
        private static final Identifier CLOTH = Identifier.of("elementalwands", "textures/entity/mourner_shroud.png");
        private final Shroud shroud;

        ShroudLayer(MournerRenderer renderer) {
            super(renderer);
            shroud = new Shroud(renderer.getModel());
        }

        @Override public void render(MatrixStack matrices, OrderedRenderCommandQueue queue, int light, State s,
                                     float limbAngle, float limbDistance) {
            if (s.invisible) return;
            queue.getBatchingQueue(1).submitModel(shroud, s, matrices, RenderLayer.getEntityCutoutNoCull(CLOTH),
                    light, LivingEntityRenderer.getOverlay(s, 0), -1, null, s.outlineColor, null);
            float glow = s.pose.eyes();
            if (glow <= 0 || s.deathTime > 0) return;
            Body body = getContextModel();
            matrices.push();
            body.getRootPart().applyTransform(matrices);
            body.head.applyTransform(matrices);
            int tint = 0xffffff | Math.round(255 * glow) << 24;
            // A single sprite per socket keeps the bright center and its halo in the same draw order.
            queue.getBatchingQueue(2).submitCustom(matrices, RenderLayer.getEntityTranslucentEmissive(CLOTH),
                    (at, out) -> {
                        float width = .68f + .57f * glow;
                        for (int x = -2; x <= 2; x += 4) {
                            point(at, out, x - width, -2.75f, 42, 31, tint);
                            point(at, out, x + width, -2.75f, 52, 31, tint);
                            point(at, out, x + width, -4.25f, 52, 25, tint);
                            point(at, out, x - width, -4.25f, 42, 25, tint);
                        }
                    });
            matrices.pop();
        }

        private static void point(MatrixStack.Entry at, VertexConsumer out, float x, float y, float u, float v, int color) {
            out.vertex(at, x / 16, y / 16, -4.025f / 16).color(color).texture(u / 64, v / 32)
                    .overlay(OverlayTexture.DEFAULT_UV).light(LightmapTextureManager.MAX_LIGHT_COORDINATE).normal(at, 0, 0, -1);
        }
    }

    /** An open hood, a split robe and short sleeves. No skull, face, ribs or limbs live in this layer. */
    private static final class Shroud extends EntityModel<State> {
        private final Body wearer;

        private static ModelPart clothing() {
            ModelData data = new ModelData();
            var root = data.getRoot();
            var hood = root.addChild("hood", ModelPartBuilder.create().uv(0, 0)
                    .cuboid(-4, -8, -4.62f, 8, 8, 8, new Dilation(.76f)), ModelTransform.NONE);
            hood.addChild("throat", ModelPartBuilder.create().uv(40, 16)
                    .cuboid(-4, 0, -3.85f, 8, 3, 4, new Dilation(-.075f)), ModelTransform.origin(0, -1.04f, 0));
            root.addChild("robe", ModelPartBuilder.create().uv(0, 16)
                    .cuboid(-4, 0, -2, 8, 12, 4, new Dilation(.35f)), ModelTransform.NONE);
            for (String side : new String[]{"left", "right"}) {
                root.addChild(side + "_sleeve", ModelPartBuilder.create().uv(24, 16)
                        .cuboid(-1, -2, -1, 2, 7, 2, new Dilation(.52f)), ModelTransform.NONE);
                root.addChild(side + "_hem", ModelPartBuilder.create().uv(32, 16)
                        .cuboid(-1, 0, -1, 2, 6, 2, new Dilation(.81f)), ModelTransform.NONE);
            }
            return TexturedModelData.of(data, 64, 32).createModel();
        }

        Shroud(Body wearer) {
            super(clothing());
            this.wearer = wearer;
        }

        @Override public void setAngles(State state) {
            // Draw commands are batched. Reapply this entity's pose before reading the shared renderer.
            wearer.setAngles(state);
            ModelPart root = getRootPart();
            root.getChild("hood").setTransform(wearer.head.getTransform());
            ModelPart throat = root.getChild("hood").getChild("throat");
            throat.visible = state.pose.jaw() > .001f;
            throat.yScale = .69f * state.pose.jaw();
            root.getChild("robe").setTransform(wearer.body.getTransform());
            root.getChild("left_sleeve").setTransform(wearer.leftArm.getTransform());
            root.getChild("right_sleeve").setTransform(wearer.rightArm.getTransform());
            root.getChild("left_hem").setTransform(wearer.leftLeg.getTransform());
            root.getChild("right_hem").setTransform(wearer.rightLeg.getTransform());
        }
    }
}
