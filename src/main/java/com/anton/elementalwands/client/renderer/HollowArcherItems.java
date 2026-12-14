package com.anton.elementalwands.client.renderer;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.model.ModelPart.Cuboid;
import net.minecraft.client.model.ModelPart.Vertex;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.model.EntityModelLayers;
import net.minecraft.client.texture.Sprite;
import net.minecraft.client.texture.SpriteAtlasTexture;
import net.minecraft.client.util.SpriteIdentifier;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.util.RenderUtil;

/** The Risen Archer's clip supplies the motion, Minecraft supplies the bow sprite and projectile model. */
final class HollowArcherItems {
    static final Identifier ATLAS = SpriteAtlasTexture.BLOCK_ATLAS_TEXTURE;
    private static final SpriteIdentifier BOW = new SpriteIdentifier(ATLAS, Identifier.ofVanilla("item/bow"));
    // Clip coordinates in model pixels, measured from the bow joint in archer.py.
    private static final float CLIP_REST_Z = 1.2f;
    private static final float CLIP_DRAW_Z = 11.6f;
    private static final float GRIP_Z = -.9f;
    private static final float REST_DEPTH = .7f;
    private static final float TIP_DEPTH = 6 / MathHelper.SQUARE_ROOT_OF_TWO;
    private static final float REST_Z = GRIP_Z + TIP_DEPTH * REST_DEPTH;
    private final ModelPart arrow;
    private final ModelPart stave;
    private final ModelPart string;

    HollowArcherItems(EntityRendererFactory.Context context) {
        arrow = context.getPart(EntityModelLayers.ARROW);
        Sprite sprite = context.getSpriteHolder().getSprite(BOW);
        stave = body(sprite);
        string = new ModelPart(List.of(box(sprite, 8, 9, -.18f, 0, -.18f, .36f, 1, .36f)), Map.of());
    }

    void submit(MatrixStack matrices, HollowSkeleton.Draw draw, BakedGeoModel baked, GeoBone bow,
                RenderLayer bowLayer, RenderLayer arrowLayer) {
        // All three tracks are siblings. Sample them in bow space before another Archer can pose the rig.
        Matrix4f inverse = pose(bow).invert();
        Matrix4f top = pose(baked.getBone("string_top").orElseThrow()).mulLocal(inverse);
        Vector3f center = top.transformPosition(0, -1 / 16f, 0, new Vector3f()).mul(16);
        float pull = MathHelper.clamp((center.z - CLIP_REST_Z) / (CLIP_DRAW_Z - CLIP_REST_Z), 0, 1);

        // Keep the arrow beside the blocky hand and clear of the scarf. Ease the idle sprite's deeper
        // curve into the authored draw without losing the string's small rebound on release.
        float slack = (REST_Z - CLIP_REST_Z) * MathHelper.clamp(1 - (center.z - CLIP_REST_Z) / 3, 0, 1);
        Vector3f offset = new Vector3f(1.65f * pull, .84f * pull, slack);
        GeoBone shaft = baked.getBone("arrow").orElseThrow();
        // The clip keys scale as a visibility flag. Interpolation would leave a tiny second arrow at release.
        if (!shaft.isHidden() && shaft.getScaleY() >= .999f) {
            Matrix4f arrowPose = pose(shaft).mulLocal(inverse);
            float distance = arrowPose.getTranslation(new Vector3f()).mul(16).distance(center);
            float contact = MathHelper.clamp(1 - distance / 4, 0, 1);
            matrices.push();
            matrices.translate(offset.x * contact / 16, offset.y * contact / 16, offset.z * contact / 16);
            matrices.multiplyPositionMatrix(arrowPose);
            // The track starts at the tail and points down local Y. The projectile points along +X.
            matrices.multiply(RotationAxis.POSITIVE_Z.rotation(-MathHelper.HALF_PI));
            matrices.scale(1.32f, 1, 1);
            matrices.translate(9.9f / 16, 0, 0);
            draw.part(arrow, matrices, arrowLayer);
            matrices.pop();
        }

        float height = .84f - .04f * pull;
        float depth = REST_DEPTH + .23f * pull;
        matrices.push();
        matrices.translate(0, -1 / 16f, GRIP_Z / 16);
        matrices.scale(.9f, height, depth);
        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(45));
        draw.part(stave, matrices, bowLayer);
        matrices.pop();

        float tipY = 13 * height / MathHelper.SQUARE_ROOT_OF_TWO;
        float tipZ = GRIP_Z + TIP_DEPTH * depth;
        center.add(offset);
        half(matrices, draw, bowLayer, center, -1 + tipY, tipZ);
        half(matrices, draw, bowLayer, center, -1 - tipY, tipZ);
    }

    private static Matrix4f pose(GeoBone bone) {
        MatrixStack local = new MatrixStack();
        RenderUtil.prepMatrixForBone(local, bone);
        return local.peek().getPositionMatrix();
    }

    private void half(MatrixStack matrices, HollowSkeleton.Draw draw, RenderLayer layer, Vector3f center,
                      float y, float z) {
        Vector3f delta = new Vector3f(center).sub(0, y, z);
        matrices.push();
        matrices.translate(0, y / 16, z / 16);
        matrices.multiply(new Quaternionf().rotationTo(0, 1, 0, delta.x, delta.y, delta.z));
        matrices.scale(1, delta.length(), 1);
        draw.part(string, matrices, layer);
        matrices.pop();
    }

    // The idle item sits diagonally in a 16 by 16 sprite. Extrude the visible cells once per reload,
    // omitting the diagonal between the two tips. The animated halves sample that strip of the atlas.
    private static ModelPart body(Sprite sprite) {
        var pixels = sprite.getContents();
        List<Cuboid> body = new ArrayList<>();
        for (int x = 0; x < 16; x++) {
            for (int y = 0; y < 16; y++) {
                if (x + y == 17 && Math.abs(x - y) < 13) continue;
                int u = (2 * x + 1) * pixels.getWidth() / 32;
                int v = (2 * y + 1) * pixels.getHeight() / 32;
                if (!pixels.isPixelTransparent(0, u, v)) {
                    body.add(box(sprite, x, y, -.5f, x - 6, y - 6, 1, 1, 1));
                }
            }
        }
        return new ModelPart(body, Map.of());
    }

    private static Cuboid box(Sprite sprite, int u, int v, float x, float y, float z, float w, float h, float d) {
        Cuboid box = new Cuboid(0, 0, x, y, z, w, h, d, 0, 0, 0, false, 1, 1, EnumSet.allOf(Direction.class));
        float atlasU = sprite.getFrameU((u + .5f) / 16);
        float atlasV = sprite.getFrameV((v + .5f) / 16);
        for (var face : box.sides) {
            Vertex[] vertices = face.vertices();
            for (int j = 0; j < vertices.length; j++) {
                vertices[j] = vertices[j].remap(atlasU, atlasV);
            }
        }
        return box;
    }
}
