package com.anton.elementalwands.client.renderer;

import java.util.EnumSet;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.Direction;
import org.joml.Vector3f;

/**
 * A model box whose faces are edited after it is made. Sodium replaces {@link ModelPart.Cuboid#renderCuboid} with a copy
 * it builds from the constructor's box and UV origin, so it never sees edited faces: the clipped skeletons and the
 * Archer's bow came out as see-through static on every client that has it. This draws its own faces with or without it.
 */
final class FacedCuboid extends ModelPart.Cuboid {
    FacedCuboid(float x, float y, float z, float width, float height, float depth) {
        super(0, 0, x, y, z, width, height, depth, 0, 0, 0, false, 1, 1, EnumSet.allOf(Direction.class));
    }

    @Override public void renderCuboid(MatrixStack.Entry entry, VertexConsumer out, int light, int overlay, int color) {
        Vector3f normal = new Vector3f(), at = new Vector3f();
        for (ModelPart.Quad face : sides) {
            entry.transformNormal(face.direction(), normal);
            for (ModelPart.Vertex v : face.vertices()) {
                entry.getPositionMatrix().transformPosition(v.x() / 16, v.y() / 16, v.z() / 16, at);
                out.vertex(at.x, at.y, at.z, color, v.u(), v.v(), overlay, light, normal.x, normal.y, normal.z);
            }
        }
    }
}
