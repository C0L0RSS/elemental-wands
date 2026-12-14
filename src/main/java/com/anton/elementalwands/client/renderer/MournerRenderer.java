package com.anton.elementalwands.client.renderer;

import com.anton.elementalwands.entity.undead.MournerClips;
import com.anton.elementalwands.entity.undead.MournerEntity;
import net.minecraft.client.model.Dilation;
import net.minecraft.client.model.ModelData;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.model.ModelPartBuilder;
import net.minecraft.client.model.ModelTransform;
import net.minecraft.client.model.TexturedModelData;
import net.minecraft.client.render.RenderLayer;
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
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;

/** Minecraft supplies the skeleton, its skin and the held flower. Only the funeral clothes are custom geometry. */
public final class MournerRenderer extends MobEntityRenderer<MournerEntity, MournerRenderer.State, MournerRenderer.Body> {
    private static final Identifier SKIN = Identifier.ofVanilla("textures/entity/skeleton/skeleton.png");
    private final ItemStack lily = new ItemStack(Items.LILY_OF_THE_VALLEY);

    public MournerRenderer(EntityRendererFactory.Context context) {
        super(context, new Body(context.getPart(EntityModelLayers.SKELETON)), .45f);
        addFeature(new ShroudLayer(this));
        addFeature(new HeldItemFeatureRenderer<>(this));
    }

    static final class State extends SkeletonEntityRenderState {
        byte mood;
        float ticks;
        boolean shoving;
    }

    @Override public State createRenderState() { return new State(); }
    @Override public Identifier getTexture(State state) { return SKIN; }
    @Override protected int getBlockLight(MournerEntity mob, BlockPos pos) { return Math.max(10, super.getBlockLight(mob, pos)); }
    @Override protected Box getBoundingBox(MournerEntity mob) { return super.getBoundingBox(mob).expand(1); }

    @Override public void updateRenderState(MournerEntity mob, State state, float delta) {
        super.updateRenderState(mob, state, delta);
        BipedEntityRenderer.updateBipedRenderState(mob, state, delta, itemModelResolver);
        state.mood = mob.mood();
        state.ticks = mob.poseTicks(delta);
        state.shoving = mob.isStriking();
        // Visual only. The flower's drop chance stays in the loot table.
        itemModelResolver.updateForLivingEntity(state.leftHandItemState, lily, ItemDisplayContext.THIRD_PERSON_LEFT_HAND, mob);
    }

    static final class Body extends SkeletonEntityModel<State> {
        Body(ModelPart skeleton) { super(skeleton); }

        private static float ease(float t, float start, float end) {
            float f = MathHelper.clamp((t - start) / (end - start), 0, 1);
            return f * f * (3 - 2 * f);
        }

        @Override public void setAngles(State s) {
            super.setAngles(s);
            float t = s.ticks;
            float kneel = switch (s.mood) {
                case MournerEntity.KNEEL -> 1;
                case MournerEntity.KNEEL_DOWN -> ease(t, 0, MournerClips.KNEEL_DOWN);
                case MournerEntity.NOTICE -> 1 - ease(t, 1, MournerClips.NOTICE);
                default -> 0;
            };
            float release = MournerClips.HOWL_RELEASE;
            float howl = s.mood == MournerEntity.HOWL ? ease(t, 0, release) * (1 - ease(t, release + 9, MournerClips.HOWL)) : 0;
            float hit = MournerClips.ATTACK_HIT;
            float shove = s.shoving ? ease(t, hit - 6, hit) * (1 - ease(t, hit + 3, MournerClips.ATTACK)) : 0;
            float grief = .5f - .5f * MathHelper.cos(s.age * MathHelper.TAU / MournerClips.KNEEL);
            float bow = kneel * (.28f + .25f * grief) - .17f * howl + .12f * shove;
            // Fold the two rigid legs rearward, lowering the hips as the feet come off the ground.
            float fold = 1.45f * kneel, drop = 11.6f * (1 - MathHelper.cos(fold));
            leftLeg.originY += drop;
            rightLeg.originY += drop;
            leftLeg.pitch = MathHelper.lerp(kneel, leftLeg.pitch, fold);
            rightLeg.pitch = MathHelper.lerp(kneel, rightLeg.pitch, fold);
            // Rotate around the hips, retaining the skeleton layer's shoulder width and limb lengths.
            body.originY += drop + 12 * (1 - MathHelper.cos(bow));
            body.originZ -= 12 * MathHelper.sin(bow);
            body.pitch = bow;
            head.setOrigin(body.originX, body.originY, body.originZ);
            head.pitch = MathHelper.lerp(kneel, head.pitch, bow + .30f) - howl * (.95f + .04f * MathHelper.sin(t * 2));
            head.yaw *= (1 - kneel) * (1 - howl);
            hat.setTransform(head.getTransform());
            for (int sign = -1; sign <= 1; sign += 2) {
                ModelPart arm = sign == 1 ? leftArm : rightArm;
                arm.originY += body.originY;
                arm.originZ += body.originZ;
                float rest = sign == 1 ? -1.05f - .10f * grief : arm.pitch;
                float pitch = MathHelper.lerp(kneel, rest, sign == 1 ? -.94f + .49f * grief : -.28f);
                // A slow opening followed by a short tremor as the soul fire reaches the throat.
                arm.pitch = MathHelper.lerp(shove, MathHelper.lerp(howl, pitch, -.35f), -1.37f);
                arm.yaw = MathHelper.lerp(shove, sign == 1 ? .31f * (1 - howl) : 0, sign * .25f);
                float open = -sign * (1.92f + .045f * MathHelper.sin(2 * t));
                arm.roll = MathHelper.lerp(shove, MathHelper.lerp(howl, arm.roll, open), 0);
            }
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
        }
    }

    /** An open hood, a split robe and short sleeves. No skull, face, ribs or limbs live in this layer. */
    private static final class Shroud extends EntityModel<State> {
        private final Body wearer;

        private static ModelPart clothing() {
            ModelData data = new ModelData();
            var root = data.getRoot();
            root.addChild("hood", ModelPartBuilder.create().uv(0, 0)
                    .cuboid(-4, -8, -4.62f, 8, 8, 8, new Dilation(.76f)), ModelTransform.NONE);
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
            root.getChild("robe").setTransform(wearer.body.getTransform());
            root.getChild("left_sleeve").setTransform(wearer.leftArm.getTransform());
            root.getChild("right_sleeve").setTransform(wearer.rightArm.getTransform());
            root.getChild("left_hem").setTransform(wearer.leftLeg.getTransform());
            root.getChild("right_hem").setTransform(wearer.rightLeg.getTransform());
        }
    }
}
