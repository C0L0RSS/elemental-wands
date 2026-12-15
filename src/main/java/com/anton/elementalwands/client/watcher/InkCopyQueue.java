package com.anton.elementalwands.client.watcher;

import java.util.List;
import net.minecraft.block.BlockState;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.block.MovingBlockRenderState;
import net.minecraft.client.render.command.ModelCommandRenderer;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.command.RenderCommandQueue;
import net.minecraft.client.render.entity.state.EntityHitboxAndView;
import net.minecraft.client.render.entity.state.EntityRenderState;
import net.minecraft.client.render.item.ItemRenderState;
import net.minecraft.client.render.model.BakedQuad;
import net.minecraft.client.render.model.BlockStateModel;
import net.minecraft.client.render.state.CameraRenderState;
import net.minecraft.client.texture.Sprite;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemDisplayContext;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;
import net.minecraft.util.math.Vec3d;
import org.joml.Quaternionf;

/** Tints the vanilla draw commands and suppresses shadows, labels, held items and other identifying details. */
final class InkCopyQueue implements OrderedRenderCommandQueue {
    private static final Tint INK = new Tint(.13f, .09f, .18f);
    private final OrderedRenderCommandQueue queue;
    private final Tint tint;

    /** Only a double gives away its identity. Looking steadily at it lets the skin emerge through the ink. */
    InkCopyQueue(OrderedRenderCommandQueue queue, boolean doubleSeen, float attention) {
        this.queue = queue;
        float reveal = attention * attention * (3 - 2 * attention);
        this.tint = doubleSeen ? new Tint(.20f + .44f * reveal, .15f + .39f * reveal, .28f + .50f * reveal) : INK;
    }

    private record Tint(float red, float green, float blue) {
        int ink(int argb) {
            int a = argb >>> 24, r = argb >> 16 & 255, g = argb >> 8 & 255, b = argb & 255;
            return a << 24 | Math.round(r * red) << 16 | Math.round(g * green) << 8 | Math.round(b * blue);
        }
    }

    @Override public RenderCommandQueue getBatchingQueue(int order) {
        return new Batch(queue.getBatchingQueue(order), tint);
    }

    // ---- What becomes ink ----------------------------------------------------------------------------

    @Override public <S> void submitModel(Model<? super S> model, S state, MatrixStack matrices, RenderLayer layer, int light, int overlay,
            int color, Sprite sprite, int outline, ModelCommandRenderer.CrumblingOverlayCommand crumbling) {
        queue.submitModel(model, state, matrices, layer, light, overlay, tint.ink(color), sprite, 0, null);
    }

    @Override public void submitModelPart(ModelPart part, MatrixStack matrices, RenderLayer layer, int light, int overlay, Sprite sprite,
            boolean sheeted, boolean glint, int color, ModelCommandRenderer.CrumblingOverlayCommand crumbling, int outline) {
        queue.submitModelPart(part, matrices, layer, light, overlay, sprite, false, false, tint.ink(color), null, 0);
    }

    @Override public void submitBlockStateModel(MatrixStack matrices, RenderLayer layer, BlockStateModel model, float r, float g, float b,
            int light, int overlay, int outline) {
        queue.submitBlockStateModel(matrices, layer, model, r * tint.red, g * tint.green, b * tint.blue, light, overlay, outline);
    }

    // ---- What is dropped -----------------------------------------------------------------------------

    @Override public void submitDebugHitbox(MatrixStack matrices, EntityRenderState state, EntityHitboxAndView hitbox) {}
    @Override public void submitShadowPieces(MatrixStack matrices, float radius, List<EntityRenderState.ShadowPiece> pieces) {}
    @Override public void submitLabel(MatrixStack matrices, Vec3d pos, int y, Text text, boolean seeThrough, int light, double distance, CameraRenderState camera) {}
    @Override public void submitText(MatrixStack matrices, float x, float y, OrderedText text, boolean shadow, TextRenderer.TextLayerType type,
            int light, int color, int background, int outline) {}
    @Override public void submitFire(MatrixStack matrices, EntityRenderState state, Quaternionf rotation) {}
    @Override public void submitLeash(MatrixStack matrices, EntityRenderState.LeashData leash) {}
    @Override public void submitBlock(MatrixStack matrices, BlockState state, int light, int overlay, int outline) {}
    @Override public void submitMovingBlock(MatrixStack matrices, MovingBlockRenderState state) {}
    @Override public void submitItem(MatrixStack matrices, ItemDisplayContext context, int light, int overlay, int outline, int[] tints,
            List<BakedQuad> quads, RenderLayer layer, ItemRenderState.Glint glint) {}
    @Override public void submitCustom(MatrixStack matrices, RenderLayer layer, Custom custom) {}
    @Override public void submitCustom(LayeredCustom custom) {}

    /** Tint the player's outer skin layers with the same ink as the base model. */
    private record Batch(RenderCommandQueue queue, Tint tint) implements RenderCommandQueue {
        @Override public <S> void submitModel(Model<? super S> model, S state, MatrixStack matrices, RenderLayer layer, int light, int overlay,
                int color, Sprite sprite, int outline, ModelCommandRenderer.CrumblingOverlayCommand crumbling) {
            queue.submitModel(model, state, matrices, layer, light, overlay, tint.ink(color), sprite, 0, null);
        }
        @Override public void submitModelPart(ModelPart part, MatrixStack matrices, RenderLayer layer, int light, int overlay, Sprite sprite,
                boolean sheeted, boolean glint, int color, ModelCommandRenderer.CrumblingOverlayCommand crumbling, int outline) {
            queue.submitModelPart(part, matrices, layer, light, overlay, sprite, false, false, tint.ink(color), null, 0);
        }
        @Override public void submitBlockStateModel(MatrixStack matrices, RenderLayer layer, BlockStateModel model, float r, float g, float b,
                int light, int overlay, int outline) {
            queue.submitBlockStateModel(matrices, layer, model, r * tint.red, g * tint.green, b * tint.blue, light, overlay, outline);
        }
        @Override public void submitDebugHitbox(MatrixStack matrices, EntityRenderState state, EntityHitboxAndView hitbox) {}
        @Override public void submitShadowPieces(MatrixStack matrices, float radius, List<EntityRenderState.ShadowPiece> pieces) {}
        @Override public void submitLabel(MatrixStack matrices, Vec3d pos, int y, Text text, boolean seeThrough, int light, double distance, CameraRenderState camera) {}
        @Override public void submitText(MatrixStack matrices, float x, float y, OrderedText text, boolean shadow, TextRenderer.TextLayerType type,
                int light, int color, int background, int outline) {}
        @Override public void submitFire(MatrixStack matrices, EntityRenderState state, Quaternionf rotation) {}
        @Override public void submitLeash(MatrixStack matrices, EntityRenderState.LeashData leash) {}
        @Override public void submitBlock(MatrixStack matrices, BlockState state, int light, int overlay, int outline) {}
        @Override public void submitMovingBlock(MatrixStack matrices, MovingBlockRenderState state) {}
        @Override public void submitItem(MatrixStack matrices, ItemDisplayContext context, int light, int overlay, int outline, int[] tints,
                List<BakedQuad> quads, RenderLayer layer, ItemRenderState.Glint glint) {}
        @Override public void submitCustom(MatrixStack matrices, RenderLayer layer, Custom custom) {}
        @Override public void submitCustom(LayeredCustom custom) {}
    }
}
