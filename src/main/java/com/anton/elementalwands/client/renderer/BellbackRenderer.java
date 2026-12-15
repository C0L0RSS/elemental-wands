package com.anton.elementalwands.client.renderer;

import com.anton.elementalwands.entity.stone.BellbackEntity;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.state.LivingEntityRenderState;
import net.minecraft.client.render.state.CameraRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import software.bernie.geckolib.constant.dataticket.DataTicket;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.base.GeoRenderState;

/** Two small golden ripples around the bell mark the sound. */
public class BellbackRenderer extends GeoEntityRenderer<BellbackEntity, BellbackRenderer.State> {
    private static final double RIPPLE_RADIUS = 1.6;
    private static final RenderLayer LIGHT = RenderLayer.getEntityTranslucentEmissive(
            Identifier.of("elementalwands", "textures/misc/roc_white.png"));

    public BellbackRenderer(EntityRendererFactory.Context context) {
        super(context, new Model());
        this.shadowRadius = .6f;
    }

    @Override
    protected Box getBoundingBox(BellbackEntity entity) {
        double r = RIPPLE_RADIUS + 1;
        return super.getBoundingBox(entity).expand(r, 1, r);
    }

    @Override
    public State createRenderState(BellbackEntity entity, Void relatedObject) { return new State(); }

    @Override
    public void updateRenderState(BellbackEntity entity, State state, float delta) {
        super.updateRenderState(entity, state, delta);
        state.ring = entity.ringProgress(delta);
    }

    @Override
    public void render(State state, MatrixStack matrices, OrderedRenderCommandQueue queue, CameraRenderState camera) {
        super.render(state, matrices, queue, camera);
        if (state.ring < 0) return;
        float f = state.ring;
        queue.submitCustom(matrices, LIGHT, (entry, v) -> ring(entry, v, f));
    }

    private static void ring(MatrixStack.Entry m, VertexConsumer v, float progress) {
        double reach = RIPPLE_RADIUS;
        for (int ring = 0; ring < 2; ring++) {
            double f = Math.clamp(progress - ring * .16, 0, 1);
            if (f <= 0 || f >= 1) continue;
            double out = 1 - Math.pow(1 - f, 2.4), r = reach * (.1 + .9 * out) * (1 - .2 * ring);
            double width = Math.clamp(reach * .07 * (1 - f) * (1 - .4 * ring), .05, .5), skirt = width * 2.5;
            float fade = (float)(1 - Math.pow(f, 2.5)) * (ring == 0 ? 1 : .55f);
            int white = alpha(0xFFFFE8AD, .76f * fade), soft = alpha(0xFFFFCB77, .32f * fade);
            double y = .6 + .15 * ring;
            int segments = Math.max(24, (int)Math.ceil(r * Math.PI * 2 / .9));
            for (int i = 0; i < segments; i++) {
                double a0 = i * Math.PI * 2 / segments, a1 = (i + 1) * Math.PI * 2 / segments;
                double c0 = Math.cos(a0), s0 = Math.sin(a0), c1 = Math.cos(a1), s1 = Math.sin(a1);
                quad(v, m, p(c0, s0, r - width, y), p(c1, s1, r - width, y), p(c1, s1, r + width, y), p(c0, s0, r + width, y), white);
                quad(v, m, p(c0, s0, r, y), p(c1, s1, r, y), p(c1, s1, r * .96, y - skirt), p(c0, s0, r * .96, y - skirt), soft);
            }
        }
    }

    private static Vec3d p(double c, double s, double r, double y) { return new Vec3d(c * r, y, s * r); }

    private static int alpha(int color, float a) { return (color & 0xFFFFFF) | (Math.max(0, Math.min(255, (int)(255 * a))) << 24); }

    private static void quad(VertexConsumer v, MatrixStack.Entry m, Vec3d a, Vec3d b, Vec3d c, Vec3d d, int color) {
        vertex(v, m, a, 0, 0, color); vertex(v, m, b, 1, 0, color); vertex(v, m, c, 1, 1, color); vertex(v, m, d, 0, 1, color);
        // Both faces, so it reads from above and below.
        vertex(v, m, d, 0, 1, color); vertex(v, m, c, 1, 1, color); vertex(v, m, b, 1, 0, color); vertex(v, m, a, 0, 0, color);
    }

    private static void vertex(VertexConsumer v, MatrixStack.Entry m, Vec3d p, float u, float t, int color) {
        v.vertex(m, (float)p.x, (float)p.y, (float)p.z).color(color).texture(u, t)
                .overlay(OverlayTexture.DEFAULT_UV).light(0xF000F0).normal(m, 0, 1, 0);
    }

    public static final class State extends LivingEntityRenderState implements GeoRenderState {
        float ring = -1;
        private final Map<DataTicket<?>, Object> data = new HashMap<>();
        @Override public <D> void addGeckolibData(DataTicket<D> ticket, D value) { data.put(ticket, value); }
        @Override public boolean hasGeckolibData(DataTicket<?> ticket) { return data.containsKey(ticket); }
        @SuppressWarnings("unchecked")
        @Override public <D> D getGeckolibData(DataTicket<D> ticket) { return (D)data.get(ticket); }
        @Override public Map<DataTicket<?>, Object> getDataMap() { return data; }
    }

    static final class Model extends GeoModel<BellbackEntity> {
        private static final Identifier MODEL = Identifier.of("elementalwands", "geckolib/models/bellback.geo.json");
        private static final Identifier TEXTURE = Identifier.of("elementalwands", "textures/entity/bellback.png");
        private static final Identifier ANIMATION = Identifier.of("elementalwands", "geckolib/animations/bellback.animation.json");
        @Override public Identifier getModelResource(GeoRenderState renderState) { return MODEL; }
        @Override public Identifier getTextureResource(GeoRenderState renderState) { return TEXTURE; }
        @Override public Identifier getAnimationResource(BellbackEntity animatable) { return ANIMATION; }
    }
}
