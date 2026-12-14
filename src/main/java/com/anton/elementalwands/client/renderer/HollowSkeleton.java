package com.anton.elementalwands.client.renderer;

import com.anton.elementalwands.client.renderer.HollowUndeadRenderer.Kind;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.command.RenderCommandQueue;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import software.bernie.geckolib.cache.object.GeoBone;

/** Fit the baked Minecraft skeleton to each Hollow's authored shoulder, wrist, knee and skull tracks. */
final class HollowSkeleton {
    static final Identifier SKIN = Identifier.ofVanilla("textures/entity/skeleton/skeleton.png");
    private final Kind kind;
    private final ModelPart chest, skull, chin, attire;
    private final Side left, right;

    private record Side(ModelPart arm, ModelPart forearm, ModelPart hand, ModelPart thigh, ModelPart shin) {
        static Side bake(ModelPart skeleton, String side) {
            ModelPart arm = skeleton.getChild(side + "_arm");
            ModelPart leg = skeleton.getChild(side + "_leg");
            return new Side(HollowJoints.section(arm, 0, .5f), HollowJoints.section(arm, .5f, 5 / 6f),
                    HollowJoints.section(arm, 5 / 6f, 1), HollowJoints.section(leg, 0, .5f),
                    HollowJoints.section(leg, .5f, 1));
        }
    }

    HollowSkeleton(Kind kind, ModelPart skeleton) {
        this.kind = kind;
        chest = skeleton.getChild("body");
        skull = HollowJoints.section(skeleton.getChild("head"), 0, .875f);
        chin = HollowJoints.section(skeleton.getChild("head"), .875f, 1);
        left = Side.bake(skeleton, "left");
        right = Side.bake(skeleton, "right");
        attire = HollowAttire.bake(kind);
    }

    record Draw(RenderCommandQueue queue, RenderLayer skin, RenderLayer cloth, int light, int overlay,
                int color, float jawPitch, HollowUndeadRenderer.State state) {
        void part(ModelPart part, MatrixStack matrices, RenderLayer layer) {
            queue.submitModelPart(part, matrices, layer, light, overlay, null, false, false, color, null, state.outlineColor);
        }
    }

    private static void offset(MatrixStack matrices, float x, float y, float z) {
        matrices.translate(x / 16, y / 16, z / 16);
    }

    private static void skin(Draw draw, MatrixStack matrices, ModelPart part, float sx, float sy, float sz) {
        matrices.push();
        matrices.scale(sx, sy, sz);
        draw.part(part, matrices, draw.skin);
        matrices.pop();
    }

    void draw(String name, GeoBone bone, MatrixStack matrices, Draw draw) {
        matrices.push();
        // Gecko's bind space has +Y up and -X to the wearer's left. Native parts face the same -Z.
        matrices.scale(-1, -1, 1);
        boolean heavy = kind == Kind.BRUTE;
        boolean low = kind == Kind.CRAWLER;
        Side side = name.startsWith("left") ? left : right;
        boolean strong = heavy && side == right;
        String patch = name;
        switch (name) {
            case "skull" -> head(bone, matrices, draw);
            case "torso" -> {
                if (low) {
                    offset(matrices, 0, -5.55f, -3.28f);
                    matrices.multiply(RotationAxis.POSITIVE_X.rotation(1.285f));
                    skin(draw, matrices, chest, 1, 1, 1);
                } else if (heavy) {
                    offset(matrices, 0, -30, -2.8f);
                    matrices.multiply(RotationAxis.POSITIVE_X.rotation(.203f));
                    skin(draw, matrices, chest, 1.49f, 1.21f, 1.53f);
                } else {
                    offset(matrices, 0, -25.8f, -.55f);
                    matrices.multiply(RotationAxis.POSITIVE_X.rotation(.055f));
                    skin(draw, matrices, chest, 1, 1, 1);
                    draw.part(attire.getChild("quiver"), matrices, draw.cloth);
                }
            }
            case "left_upper", "right_upper", "left_arm", "right_arm" -> {
                float width = strong ? 2.34f : heavy ? 2.02f : 1;
                float length = strong ? 8.3f : heavy ? 7.5f : 6;
                offset(matrices, 0, -width * .65f, 0);
                skin(draw, matrices, side.arm, width, (length + width) / 6, width);
            }
            case "left_fore", "right_fore", "left_forearm", "right_forearm" -> {
                float width = strong ? 2.15f : heavy ? 1.64f : 1;
                float length = strong ? 8 : heavy ? 7 : 5.5f;
                offset(matrices, 0, -.48f, 0);
                skin(draw, matrices, side.forearm, width, (length + .95f) / 4, width);
                if (low) patch = side == left ? "left_fore" : "right_fore";
            }
            case "left_hand", "right_hand" -> {
                if (low) {
                    offset(matrices, 0, .03f, .44f);
                    matrices.multiply(RotationAxis.POSITIVE_X.rotation(-MathHelper.HALF_PI));
                    skin(draw, matrices, side.hand, 1.04f, 1.53f, .57f);
                } else {
                    float width = strong ? 1.85f : heavy ? 1.53f : 1;
                    offset(matrices, 0, -.55f, 0);
                    skin(draw, matrices, side.hand, width, heavy ? 1.9f : 1.5f, width);
                }
            }
            case "left_thigh", "right_thigh" -> {
                float width = heavy ? 1.68f : 1;
                skin(draw, matrices, side.thigh, width, (heavy ? 8.36f : 7.28f) / 6, width);
            }
            case "left_shin", "right_shin" -> {
                float width = heavy ? 1.47f : 1;
                offset(matrices, 0, -.24f, 0);
                skin(draw, matrices, side.shin, width, (heavy ? 8.87f : 7.87f) / 6, width);
            }
        }
        if (attire.hasChild(patch)) draw.part(attire.getChild(patch), matrices, draw.cloth);
        matrices.pop();
    }

    private void head(GeoBone bone, MatrixStack matrices, Draw draw) {
        // The archer leans away from the draw hand as the head turns. The crawler leads with its chin.
        float turn = kind == Kind.ARCHER ? MathHelper.sin(bone.getRotY()) : 0;
        float drop = switch (kind) {
            case CRAWLER -> 2.45f;
            case ARCHER -> .72f - .9f * Math.abs(turn);
            case BRUTE -> 1.61f;
        };
        float scale = kind == Kind.BRUTE ? 1.12f : 1;
        offset(matrices, -bone.getPivotX() + 1.25f * turn, -bone.getPivotY() + drop,
                bone.getPivotZ() - (kind == Kind.CRAWLER ? 2.62f : .53f));
        matrices.scale(scale, scale, scale);
        matrices.push();
        offset(matrices, 0, -8, 0);
        draw.part(skull, matrices, draw.skin);
        matrices.pop();

        // Drive the native chin from the existing jaw track. Keep the sockets on the upper skull.
        float gape = MathHelper.clamp(-draw.jawPitch - .11f, 0, .42f);
        matrices.push();
        offset(matrices, 0, -1, 1);
        matrices.multiply(RotationAxis.POSITIVE_X.rotation(gape));
        offset(matrices, 0, 0, -1);
        draw.part(chin, matrices, draw.skin);
        matrices.pop();
        if (gape > .001f) {
            matrices.push();
            offset(matrices, 0, -1.04f, 0);
            matrices.scale(1, 2.38f * MathHelper.sin(gape), 1);
            draw.part(attire.getChild("mouth"), matrices, draw.cloth);
            matrices.pop();
        }
        if (!draw.state.invisible && draw.state.deathTime < 7) {
            eyes(draw.queue, matrices, 1.25f, 1 - draw.state.deathTime / 7f);
        }
    }

    /** Every Hollow uses the same blue light from the Mourner's shroud, in native skull coordinates. */
    static void eyes(RenderCommandQueue queue, MatrixStack matrices, float halfWidth, float glow) {
        // The additive eye layer ignores face lighting. Scale RGB so the howl and death fades still work.
        int tint = 0xff000000 | Math.round(255 * glow) * 0x010101;
        queue.submitCustom(matrices, RenderLayer.getEyes(HollowAttire.SHROUD),
                (pose, out) -> {
                    for (int x = -2; x <= 2; x += 4) {
                        eye(pose, out, x - halfWidth, -2.75f, 42, 31, tint);
                        eye(pose, out, x + halfWidth, -2.75f, 52, 31, tint);
                        eye(pose, out, x + halfWidth, -4.25f, 52, 25, tint);
                        eye(pose, out, x - halfWidth, -4.25f, 42, 25, tint);
                    }
                });
    }

    private static void eye(MatrixStack.Entry pose, VertexConsumer out, float x, float y, int u, int v, int color) {
        out.vertex(pose, x / 16, y / 16, -4.025f / 16).color(color).texture(u / 64f, v / 32f)
                .overlay(OverlayTexture.DEFAULT_UV).light(LightmapTextureManager.MAX_LIGHT_COORDINATE).normal(pose, 0, 0, -1);
    }
}
