package com.anton.elementalwands.client;

import com.anton.elementalwands.greed.GreedContent;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.model.EntityModel;
import net.minecraft.client.render.entity.state.LivingEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.Identifier;

/** An ordinary living-model feature, sharing the host's pose, lighting, hurt flash and baby scaling. */
public final class GreedClient<S extends LivingEntityRenderState> extends FeatureRenderer<S, EntityModel<S>> {
    private static final RenderLayer SKIN = RenderLayer.getEntityCutoutNoCull(
            Identifier.of("elementalwands", "textures/misc/roc_white.png"));
    record Infection(int level, float age, GreedHead.Motion motion) {}
    private static final RenderStateDataKey<Infection> INFECTION = RenderStateDataKey.create(() -> "Greed");

    public static void init() {
        LivingEntityFeatureRendererRegistrationCallback.EVENT.register((type, renderer, features, context) ->
                features.register(new GreedClient<>(renderer)));
    }

    // The renderer can switch between adult and baby models. Its model always accepts this renderer's S.
    @SuppressWarnings("unchecked")
    private GreedClient(FeatureRendererContext<S, ?> context) {
        super(() -> (EntityModel<S>) context.getModel());
    }

    public static void extract(LivingEntity mob, LivingEntityRenderState state, float delta) {
        Integer level = mob.getAttached(GreedContent.LEVEL);
        if (level == null || level <= 0 || mob.isInvisible() || !mob.isAlive() || state.squaredDistanceToCamera > 96 * 96) {
            if (state.getData(INFECTION) != null) state.setData(INFECTION, null);
            return;
        }
        var bite = mob.getAttached(GreedContent.BITE);
        GreedHead.Motion motion = bite == null ? null : GreedHead.Motion.at(level, bite.snapped(),
                (mob.getEntityWorld().getTime() - bite.since()) + delta);
        // Offset idle movement only. Mobs spawned together should not sway in unison.
        float phase = mob.age + delta + (mob.getUuid().getLeastSignificantBits() & 127);
        state.setData(INFECTION, new Infection(level, phase, motion));
    }

    /** Return the visible part replaced for this draw only. Idle and Touched mobs stay entirely vanilla here. */
    public static ModelPart renderHead(Object state, Model<?> model, MatrixStack pose, VertexConsumer out,
                                       int light, int overlay, int color) {
        if (!(state instanceof LivingEntityRenderState living)) return null;
        Infection ink = living.getData(INFECTION);
        if (ink == null || ink.motion() == null) return null;
        GreedHead head = GreedHead.find(model.getRootPart(), pose, ink.motion());
        if (head == null) return null;
        head.render(out, light, overlay, color);
        return head.part;
    }

    @Override
    public void render(MatrixStack matrices, OrderedRenderCommandQueue queue, int light, S state, float yaw, float pitch) {
        Infection ink = state.getData(INFECTION);
        if (ink == null) return;
        EntityModel<S> model = getContextModel();
        int overlay = LivingEntityRenderer.getOverlay(state, 0);
        queue.submitCustom(matrices, SKIN, (entry, vertices) -> {
            // Render commands are batched. Pose the shared model for this exact render state before visiting parts.
            model.setAngles(state);
            new GreedInk(vertices, light, overlay, ink).draw(entry, model.getRootPart(), state);
        });
    }
}
