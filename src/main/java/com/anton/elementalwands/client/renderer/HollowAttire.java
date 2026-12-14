package com.anton.elementalwands.client.renderer;

import net.minecraft.client.model.ModelData;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.model.ModelPartBuilder;
import net.minecraft.client.model.ModelTransform;
import net.minecraft.client.model.TexturedModelData;
import net.minecraft.util.Identifier;

import static com.anton.elementalwands.client.renderer.HollowAttire.Fabric.*;

/** Equipment in local joint coordinates. Only clothing, the quiver and grave debris use this atlas. */
final class HollowAttire {
    static final Identifier ATLAS = Identifier.of("elementalwands", "textures/entity/hollow_attire.png");

    static final Identifier SHROUD = Identifier.of("elementalwands", "textures/entity/mourner_shroud.png");

    enum Fabric {
        IRON, EDGE, BRASS, HIDE, RUST, OXBLOOD, PLUM, SHADE, LILAC, LEATHER, MOSS, LICHEN, IVORY, SOOT, MOUTH
    }

    private final ModelData data = new ModelData();

    static ModelPart bake(HollowUndeadRenderer.Kind kind) {
        HollowAttire outfit = new HollowAttire();
        switch (kind) {
            case CRAWLER -> outfit.crawler();
            case ARCHER -> outfit.archer();
            case BRUTE -> outfit.brute();
        }
        outfit.attach("mouth", box(MOUTH, -3.91f, 0, -3.7f, 7.82f, 2, 4));
        return TexturedModelData.of(outfit.data, 256, 128).createModel();
    }

    private static final class Patch {
        final ModelPartBuilder shape = ModelPartBuilder.create();

        Patch add(Fabric fabric, float x, float y, float z, float width, int height, int depth) {
            int n = fabric.ordinal();
            shape.uv(n % 4 * 48, n / 4 * 20).cuboid(x, y, z, width, height, depth);
            return this;
        }
    }

    private static Patch box(Fabric fabric, float x, float y, float z, float width, int height, int depth) {
        return new Patch().add(fabric, x, y, z, width, height, depth);
    }

    private void attach(String bone, Patch patch) {
        data.getRoot().addChild(bone, patch.shape, ModelTransform.NONE);
    }

    private void crawler() {
        // A scrap of sod still hangs off one temple. Keep the jaw, sockets and rib cage exposed.
        attach("skull", box(MOSS, -4.14f, -8.35f, -4.12f, 4, 1, 5)
                .add(LICHEN, -3.12f, -8.58f, -3, 2, 1, 3)
                .add(MOSS, -4.18f, -7.42f, -4.16f, 2, 1, 1)
                .add(MOSS, -4.21f, -7.45f, -3, 1, 4, 2)
                .add(LICHEN, -4.28f, -6.8f, -1, 1, 2, 1)
                .add(MOSS, -4.12f, -7.7f, 0, 2, 2, 3));
        attach("torso", box(HIDE, -4.5f, 9, -2.34f, 9, 1, 5)
                .add(MOSS, 1, 8, 1.58f, 3, 3, 1)
                .add(LICHEN, 3, 9.2f, 1.66f, 1, 3, 1));
        attach("left_fore", box(HIDE, -1.5f, 3.2f, -1.5f, 3, 1, 3));
    }

    private void archer() {
        // Offset the knot and the split ends away from the drawing shoulder.
        Patch sash = box(SHADE, -4.5f, -.35f, -3, 9, 3, 6)
                .add(PLUM, -5, -.8f, -3.5f, 10, 2, 7)
                .add(PLUM, -3.5f, 1.1f, -3.22f, 7, 1, 1)
                .add(PLUM, -2, 2.06f, -3.08f, 4, 1, 1)
                .add(LILAC, 2.54f, -.36f, -3.7f, 2, 1, 1)
                .add(BRASS, 3.04f, .15f, -3.75f, 1, 1, 1)
                .add(PLUM, 2.3f, 1, -2.82f, 2, 5, 1)
                .add(SHADE, 2.24f, 5.94f, -2.76f, 1, 2, 1)
                .add(HIDE, -4.5f, 10.1f, -2.5f, 9, 2, 5)
                .add(BRASS, -2.3f, 10.1f, -2.7f, 2, 2, 1);
        for (int i = 0; i < 5; i++) sash.add(LEATHER, -4 + i, 2 + 1.6f * i, -2.4f - i * .03f, 2, 2, 1);
        attach("torso", sash);
        Patch quiver = box(HIDE, -2, -6, -1.5f, 4, 12, 3)
                .add(LEATHER, -2.5f, -6.5f, -2, 5, 2, 4)
                .add(LEATHER, -2.5f, 4.5f, -2, 5, 1, 4);
        for (int i = 0; i < 3; i++) {
            int tip = -10 - i % 2 * 2;
            quiver.add(LEATHER, i - 1.5f, tip, i % 2 - 1, 1, 5, 1)
                    .add(i == 1 ? LILAC : IVORY, i - 1.5f, tip, i % 2 - 1.5f, 1, 2, 2);
        }
        data.getRoot().addChild("quiver", quiver.shape, ModelTransform.of(-1.6f, 5, 3.65f, 0, 0, -.53f));
        attach("left_fore", box(HIDE, -1.5f, 1.6f, -1.5f, 3, 3, 3)
                .add(LEATHER, -1.56f, 3.5f, -1.56f, 3, 1, 3));
    }

    private void brute() {
        // A broad iron shoulder opposite the heavier bare arm and its banded gauntlet.
        attach("left_upper", box(IRON, -3.5f, -1.85f, -3.5f, 7, 5, 7)
                .add(EDGE, -3, -2.45f, -3, 6, 1, 6)
                .add(SOOT, -3.56f, 2.86f, -3.56f, 7, 1, 7)
                .add(EDGE, -3, 3.8f, -3, 6, 1, 6)
                .add(BRASS, 1.8f, .7f, -3.76f, 1, 1, 1)
                .add(BRASS, -2.7f, .7f, -3.76f, 1, 1, 1));
        attach("right_upper", box(OXBLOOD, -2.5f, 4.44f, -2.5f, 5, 2, 5)
                .add(RUST, -2.57f, 5.51f, -2.57f, 5, 1, 5));
        attach("right_fore", box(IRON, -2.5f, 1, -2.5f, 5, 6, 5)
                .add(EDGE, -3, .7f, -3, 6, 1, 6)
                .add(EDGE, -3, 6.2f, -3, 6, 1, 6)
                .add(BRASS, -1, 2.9f, -2.75f, 2, 2, 1));
        attach("left_fore", box(HIDE, -2, 3.65f, -2, 4, 2, 4));
        Patch harness = box(HIDE, -6.5f, 11.55f, -3.5f, 13, 3, 7)
                .add(BRASS, -2, 11.6f, -3.9f, 4, 3, 1)
                .add(IRON, -1, 12.55f, -4, 2, 1, 1)
                .add(OXBLOOD, -3, 14.35f, -3, 6, 4, 1)
                .add(RUST, -2, 14.45f, -3.16f, 4, 5, 1)
                .add(RUST, -2, 19.4f, -3.1f, 2, 1, 1);
        for (int i = 0; i < 5; i++) harness.add(HIDE, 3 - 2 * i, 1 + 2 * i, -3.41f - i * .025f, 3, 3, 1);
        attach("torso", harness);
    }
}
