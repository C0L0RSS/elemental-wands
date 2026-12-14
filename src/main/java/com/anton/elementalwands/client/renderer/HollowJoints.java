package com.anton.elementalwands.client.renderer;

import net.minecraft.client.model.ModelPart;
import net.minecraft.client.model.ModelPart.Cuboid;
import net.minecraft.client.model.ModelPart.Quad;
import net.minecraft.client.model.ModelPart.Vertex;
import net.minecraft.client.model.ModelTransform;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Add local pivots to the baked skeleton once, when its renderer is created.
 * Work from the actual layer's boxes and UVs, including the mirrored limbs.
 * Other skeletons and the resource pack's texture are untouched.
 */
final class HollowJoints {
    private HollowJoints() {}

    static ModelPart articulate(ModelPart skeleton) {
        Map<String, ModelPart> parts = new HashMap<>();
        parts.put("body", skeleton.getChild("body"));
        parts.put("head", split(skeleton.getChild("head"), "jaw", .875f, 1));
        for (String side : List.of("left", "right")) {
            parts.put(side + "_leg", split(skeleton.getChild(side + "_leg"), "knee", .5f, 0));
            parts.put(side + "_arm", split(skeleton.getChild(side + "_arm"), "elbow", .5f, 0));
        }
        return part(List.of(), parts, skeleton.getDefaultTransform());
    }

    private static ModelPart part(List<Cuboid> boxes, Map<String, ModelPart> children, ModelTransform rest) {
        ModelPart result = new ModelPart(boxes, children);
        result.setDefaultTransform(rest);
        result.resetTransform();
        return result;
    }

    private static ModelPart split(ModelPart original, String joint, float fraction, float hingeZ) {
        // Vanilla uses one cuboid for each of these parts. Leave any extra decorations on the parent.
        List<Cuboid> upper = new ArrayList<>();
        original.forEachCuboid(new MatrixStack(), (pose, path, index, box) -> {
            if (path.isEmpty()) upper.add(box);
        });
        Cuboid box = upper.getFirst();
        float cut = MathHelper.lerp(fraction, box.minY, box.maxY);
        upper.set(0, slice(box, box.minY, cut, 0, 0));
        Cuboid lower = slice(box, cut, box.maxY, cut, hingeZ);
        Map<String, ModelPart> children = new HashMap<>();
        if (original.hasChild("hat")) children.put("hat", original.getChild("hat"));
        children.put(joint, part(List.of(lower), Map.of(), ModelTransform.origin(0, cut, hingeZ)));
        return part(upper, children, original.getDefaultTransform());
    }

    /** Clip a native part for a joint whose pose comes from its own animation track. */
    static ModelPart section(ModelPart original, float start, float end) {
        List<Cuboid> section = new ArrayList<>();
        original.forEachCuboid(new MatrixStack(), (pose, path, index, box) -> {
            if (!path.isEmpty()) return;
            float from = MathHelper.lerp(start, box.minY, box.maxY);
            float to = MathHelper.lerp(end, box.minY, box.maxY);
            section.add(slice(box, from, to, from, 0));
        });
        return part(section, Map.of(), ModelTransform.NONE);
    }

    /** Preserve the cap faces. Clip the four long faces at the joint, interpolating their texture coordinates. */
    private static Cuboid slice(Cuboid box, float minY, float maxY, float pivotY, float pivotZ) {
        Cuboid result = new Cuboid(0, 0, box.minX, minY - pivotY, box.minZ - pivotZ,
                box.maxX - box.minX, maxY - minY, box.maxZ - box.minZ, 0, 0, 0, false, 1, 1,
                EnumSet.allOf(Direction.class));
        for (int i = 0; i < box.sides.length; i++) {
            Quad face = box.sides[i];
            Vertex[] vertices = face.vertices();
            Vertex[] clipped = new Vertex[4];
            for (int j = 0; j < 4; j++) {
                Vertex v = vertices[j];
                float y = MathHelper.clamp(v.y(), minY, maxY);
                Vertex other = vertices[(j + 1) % 4];
                if (other.y() == v.y()) other = vertices[(j + 3) % 4];
                float f = other.y() == v.y() ? 0 : (y - v.y()) / (other.y() - v.y());
                clipped[j] = new Vertex(v.x(), y - pivotY, v.z() - pivotZ,
                        MathHelper.lerp(f, v.u(), other.u()), MathHelper.lerp(f, v.v(), other.v()));
            }
            result.sides[i] = new Quad(clipped, face.direction());
        }
        return result;
    }
}
