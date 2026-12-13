package com.anton.elementalwands.client.renderer;

import com.anton.elementalwands.entity.TimeEchoEntity;
import java.util.WeakHashMap;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.*;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.*;
import net.minecraft.client.render.entity.state.EntityRenderState;
import net.minecraft.client.render.entity.state.LivingEntityRenderState;
import net.minecraft.client.render.state.CameraRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.RotationAxis;

/** Capture the original pose once, then draw the unarmoured model in translucent lilac at the rewind point. */
public final class TimeEchoRenderer extends EntityRenderer<TimeEchoEntity,TimeEchoRenderer.State> {
    public static final class State extends EntityRenderState {
        Pose pose;
        float opacity;
    }
    private interface Pose { void emit(MatrixStack matrices, OrderedRenderCommandQueue queue, int tint); }
    private final WeakHashMap<TimeEchoEntity,Pose> snapshots = new WeakHashMap<>();

    public TimeEchoRenderer(EntityRendererFactory.Context context) { super(context); }
    @Override public State createRenderState() { return new State(); }

    @Override public void updateRenderState(TimeEchoEntity e, State s, float delta) {
        super.updateRenderState(e,s,delta);
        var mc = MinecraftClient.getInstance();
        s.pose = snapshots.computeIfAbsent(e, key -> {
            if (!(key.getEntityWorld().getEntityById(key.targetId()) instanceof LivingEntity target)) return null;
            var renderer = mc.getEntityRenderDispatcher().getRenderer(target);
            if (!(renderer instanceof LivingEntityRenderer<?,?,?> living)) return null;
            return capture(living,target,delta);
        });
        s.opacity = SpellViewClearance.opacity(mc.options.getPerspective().isFirstPerson(),
                mc.gameRenderer.getCamera().getPos().distanceTo(e.getBoundingBox().getCenter()), .72);
    }

    // The dispatcher selected this renderer for this entity. Keep its exact model/state pairing.
    @SuppressWarnings("unchecked")
    private static <T extends LivingEntity, S extends LivingEntityRenderState> Pose capture(
            LivingEntityRenderer<T,S,?> renderer, LivingEntity target, float delta) {
        S body = renderer.createRenderState();
        renderer.updateRenderState((T)target,body,delta);
        var texture = renderer.getTexture(body);
        var model = renderer.getModel();
        return (matrices,queue,tint) -> {
            matrices.push();
            matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(180 - body.bodyYaw));
            float size = body.baseScale * 1.015f;
            matrices.scale(-size,-size,size);
            matrices.translate(0,-1.501,0);
            int light = LightmapTextureManager.MAX_LIGHT_COORDINATE;
            queue.getBatchingQueue(1).submitModel(model,body,matrices,RenderLayer.getEntityTranslucent(texture),
                    light,OverlayTexture.DEFAULT_UV,tint,null,0,null);
            // A thin violet wash keeps darker skins and armourless silhouettes readable against stone.
            matrices.scale(1.012f,1.012f,1.012f);
            queue.getBatchingQueue(2).submitModel(model,body,matrices,RenderLayer.getEntityTranslucent(
                    net.minecraft.util.Identifier.of("elementalwands","textures/misc/life_drain_white.png")),
                    light,OverlayTexture.DEFAULT_UV,((tint >>> 25) << 24) | 0x9855fe,null,0,null);
            matrices.pop();
        };
    }

    @Override public void render(State state, MatrixStack matrices, OrderedRenderCommandQueue queue, CameraRenderState camera) {
        if (state.pose != null && state.opacity > .02)
            state.pose.emit(matrices,queue, (Math.round(148*state.opacity) << 24) | 0xd695ff);
    }
}
