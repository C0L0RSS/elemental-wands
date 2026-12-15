package com.anton.elementalwands.client.renderer;

import com.anton.elementalwands.client.renderer.SpellCuboid.Shale;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;

/** Small beveled crystals cut into the stone. They use the same facets as the surrounding shale. */
final class ShardInlay {
    static final RenderLayer LAYER = RenderLayer.getEntityCutoutNoCull(
            Identifier.ofVanilla("textures/block/white_concrete.png"));
    private static final int LIGHT = LightmapTextureManager.MAX_LIGHT_COORDINATE;
    private static final Shale ROOT = new Shale(0, -.12, 0, .53, .55, .47, 0, .25, .13, .40, 0xFFC48038);
    private static final Shale BODY = new Shale(.05, .17, 0, .42, .61, .41, 0, .25, -.22, .31, 0xFFFFD786);
    private static final Shale EDGE = new Shale(.13, .51, 0, .24, .27, .24, 0, .25, -.21, .38, 0xFFCCFAFF);

    private ShardInlay() {}

    static void drawCrystal(MatrixStack.Entry entry, VertexConsumer out, float x, float y, float z) {
        ROOT.draw(entry, out, LIGHT, x, y, z);
        BODY.draw(entry, out, LIGHT, x, y, z);
        EDGE.draw(entry, out, LIGHT, x, y, z);
    }

    static void draw(MatrixStack matrices, OrderedRenderCommandQueue queue, float radius, float y,
                     float rotation, float size, int count) {
        if (size < .006f) return;
        matrices.push();
        matrices.translate(0, y, 0);
        matrices.scale(size, size, size);
        float offset = radius / size;
        queue.submitCustom(matrices, LAYER, (entry, out) -> {
            for (int i = 0; i < count; i++) {
                double angle = rotation + i * 2 * Math.PI / count;
                float x = offset * (float)Math.cos(angle), z = offset * (float)Math.sin(angle);
                drawCrystal(entry, out, x, 0, z);
            }
        });
        matrices.pop();
    }
}
