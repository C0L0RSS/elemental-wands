package com.anton.elementalwands.client.blockink;

import static com.anton.elementalwands.client.blockfire.BlockFireKit.*;
import static com.anton.elementalwands.client.blockink.SkyMesh.mix;

import com.anton.elementalwands.end.EndIntroTrack;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.DragonEntityModel;
import net.minecraft.client.render.entity.state.EnderDragonEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;

/** Broken reflections on the actor's scales. With the sky behind it the unlit black neck
 * disappears even at full block light. The fire in the throat runs from breast to muzzle. */
public final class DragonLight {
    private static final DragonEntityModel MODEL = new DragonEntityModel(DragonEntityModel.createTexturedModelData().createModel());
    private static final ModelPart ROOT = MODEL.getRootPart();
    private static final ModelPart HEAD = ROOT.getChild("head"), BODY = ROOT.getChild("body");
    private static final ModelPart[] NECK = parts("neck", 5), TAIL = parts("tail", 12);

    private DragonLight() {}

    private static ModelPart[] parts(String name, int count) {
        ModelPart[] parts = new ModelPart[count];
        for (int i = 0; i < count; i++) parts[i] = ROOT.getChild(name + i);
        return parts;
    }

    public static void submit(OrderedRenderCommandQueue queue, MatrixStack matrices, EnderDragonEntityRenderState state,
                              EndIntroTrack.Scene scene, double t, double distance) {
        int alpha = (int) Math.round(255 * smoothstep((scene.beat("death") - t)/44));
        if (alpha == 0) return;
        // A one-pixel glint covers less of a screen pixel on the wide passes.
        double fill = (.51 + .48*smoothstep((distance-15)/27)) * (.94 + .06*Math.cos(.075*t));
        double spit = t - scene.beat("spit"), breath = t - scene.beat("breath");
        double fire = scene.value("breath", t);
        queue.submitCustom(matrices, RenderLayer.getEyes(SkyMesh.TEXTURE), (entry, vertices) -> {
            MODEL.setAngles(state);
            MatrixStack m = new MatrixStack();
            m.multiplyPositionMatrix(entry.getPositionMatrix());
            ROOT.applyTransform(m);
            var light = new Reflection(m, vertices, alpha, fill, spit, breath, fire);
            light.head();
            light.chest();
            for (int i = 0; i < NECK.length; i++) light.scale(NECK[i], i, 1);
            for (int i = 0; i < TAIL.length; i++) light.scale(TAIL[i], -1, .75-.035*i);
        });
    }

    private record Reflection(MatrixStack matrices, VertexConsumer out, int alpha, double fill, double spit, double breath, double fire) {
        /** The two charges pass the same plates. The second lasts until the jet cuts off. */
        double heat(double u) {
            double first = .67*smoothstep(1-Math.abs(spit+14-14*u)/6);
            double second = smoothstep(1-Math.abs(breath+34-32*u)/10);
            return Math.max(first, Math.max(second, fire*(.47+.39*u)));
        }

        void head() {
            matrices.push();
            HEAD.applyTransform(matrices);
            double warm = heat(1);
            int brow = mix(mix(0, 0x858ca8, fill), 0x935687, warm);
            int lip = mix(mix(0, 0x484e62, fill), 0xff80d5, warm);
            for (int side = -1; side <= 1; side += 2) {
                side(side*8.04f, -8, -6, -10, 3, brow);
                side(side*8.04f, -6, -4, -10, -7, brow);
                side(side*6.04f, -1, .5f, -24, -12, mix(0, brow, .76));
                side(side*6.04f, 2.7f, 4, -24, -11, lip);
            }
            top(-8.04f, -8, 8, -10, -8, brow);
            top(-1.04f, -6, 6, -24, -22, mix(0, brow, .83));
            top(4.04f, 6, -6, -24, -11, lip);
            HEAD.getChild("jaw").applyTransform(matrices);
            top(-.04f, -6, 6, -16, -1, lip);
            for (int side = -1; side <= 1; side += 2) {
                side(side*6.04f, 0, 1.2f, -16, -3, lip);
            }
            matrices.pop();
        }

        void scale(ModelPart part, int index, double strength) {
            matrices.push();
            part.applyTransform(matrices);
            double charge = index < 0 ? 0 : heat(.18+.15*index);
            int ridge = mix(mix(0, 0x777e99, fill*strength), 0xad457f, charge);
            int gullet = mix(mix(0, 0x38384d, fill*strength), 0xff86cf, charge);
            for (int side = -1; side <= 1; side += 2) {
                side(side*5.04f, -5, -3.4f, -5, 4, ridge);
                side(side*5.04f, 3, 5, -4, 2, gullet);
            }
            top(-5.04f, -5, 5, -5, -3, ridge);
            top(5.04f, 5, -5, -4, 2, gullet);
            matrices.pop();
        }

        void chest() {
            matrices.push();
            BODY.applyTransform(matrices);
            for (int side = -1; side <= 1; side += 2) {
                int shoulder = mix(0, 0x484e68, fill);
                side(side*12.04f, 1, 3, -16, 32, shoulder);
                top(.96f, side < 0 ? -12 : 10, side < 0 ? -10 : 12, -16, 33, shoulder);
                for (int i = 0; i < 3; i++) {
                    int color = mix(mix(0, 0x343246, fill), 0xa4397b, heat(.1-.12*i));
                    side(side*12.04f, 21-i, 25-i, -14+i*6, -10+i*6, color);
                }
            }
            matrices.pop();
        }

        private void side(float x, float a, float b, float c, float d, int color) {
            // The emissive layer culls back faces. Reverse the opposite flank.
            if (x > 0) {
                float tmp = c;
                c = d;
                d = tmp;
            }
            point(x, a, c, color, 8, 8); point(x, a, d, color, 8, 24);
            point(x, b, d, color, 24, 24); point(x, b, c, color, 24, 8);
        }

        /** Reverse the x interval on the underside of the throat and the upper jaw. */
        private void top(float y, float a, float b, float c, float d, int color) {
            point(a, y, c, color, 8, 8); point(b, y, c, color, 24, 8);
            point(b, y, d, color, 24, 24); point(a, y, d, color, 8, 24);
        }

        private void point(float x, float y, float z, int color, int u, int v) {
            var pose = matrices.peek();
            out.vertex(pose, x/16, y/16, z/16).color((alpha << 24) | color).texture(u/1024f, v/416f)
                    .overlay(OverlayTexture.DEFAULT_UV).light(LightmapTextureManager.MAX_LIGHT_COORDINATE)
                    .normal(pose, 0, -1, 0);
        }
    }
}
