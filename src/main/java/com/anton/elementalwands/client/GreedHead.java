package com.anton.elementalwands.client;

import com.anton.elementalwands.greed.GreedRules;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.model.ModelPart.Cuboid;
import net.minecraft.client.model.ModelPart.Vertex;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** One posed head, cut along a texture row. Both the native skin and the ink use these same hinges. */
final class GreedHead {
    record Motion(float open, float snap, boolean taken) {
        static Motion at(int level, boolean snapped, float tick) {
            if (!GreedRules.wild(level)) return null;
            boolean taken = level == GreedRules.TAKEN;
            // Stay open for as long as pursuit takes. On contact, close immediately and ease out of the nod.
            if (!snapped) return new Motion(ease((tick + 1) / GreedRules.bite(level).openTicks()), 0, taken);
            return tick >= 7 ? null : new Motion(0, 1 - ease(tick / 7), taken);
        }

        private static float ease(float v) {
            v = MathHelper.clamp(v, 0, 1);
            return v * v * (3 - 2 * v);
        }
    }

    final Motion motion;
    final MatrixStack upper = new MatrixStack(), lower = new MatrixStack();
    final List<Cuboid> boxes = new ArrayList<>();
    private final Map<String, ModelPart> children = new LinkedHashMap<>();
    private String path;
    ModelPart part;
    float cut;

    private GreedHead(Motion motion) { this.motion = motion; }

    static GreedHead find(ModelPart root, MatrixStack pose, Motion motion) {
        if (motion == null) return null;
        GreedHead head = new GreedHead(motion);
        root.forEachCuboid(pose, (at, path, index, box) -> {
            if (head.part == null) {
                if (index != 0 || !(path.endsWith("/head") || path.endsWith("/real_head"))
                        || box.maxY - box.minY < 3 || box.maxX - box.minX < 2 || box.maxZ - box.minZ < 2) return;
                ModelPart candidate = root;
                if (!root.visible) return;
                for (String name : path.substring(1).split("/")) {
                    candidate = candidate.getChild(name);
                    if (!candidate.visible) return;
                }
                if (candidate.hidden) return;
                head.part = candidate;
                head.path = path;
                head.cut = box.minY + Math.round((box.maxY - box.minY) * .70f);
                head.hinge(head.upper, at, box, true);
                head.hinge(head.lower, at, box, false);
            }
            if (path.equals(head.path)) head.boxes.add(box);
            else if (path.startsWith(head.path + "/")) {
                // Carry child parts (ears, beak, hat, etc.) with their own transforms, once per subtree.
                String name = path.substring(head.path.length() + 1).split("/", 2)[0];
                head.children.computeIfAbsent(name, head.part::getChild);
            }
        });
        return head.part == null ? null : head;
    }

    private void hinge(MatrixStack pose, MatrixStack.Entry at, Cuboid box, boolean top) {
        pose.peek().copy(at);
        float angle = top ? (motion.taken ? -.65f : -.45f) : (motion.taken ? .49f : .39f);
        // The back edge stays planted even at impact. Sliding a short head forward can detach it.
        float nod = motion.snap * (motion.taken ? .16f : .11f);
        pose.translate(0, cut / 16, box.maxZ / 16);
        pose.multiply(RotationAxis.POSITIVE_X.rotation(angle * motion.open + nod));
        pose.translate(0, -cut / 16, -box.maxZ / 16);
    }

    void render(VertexConsumer out, int light, int overlay, int color) {
        for (Cuboid box : boxes) {
            // Horns and other boxes on one side of the seam need no clipping.
            if (box.maxY <= cut || motion.open == 0) box.renderCuboid(upper.peek(), out, light, overlay, color);
            else if (box.minY >= cut) box.renderCuboid(lower.peek(), out, light, overlay, color);
            else for (ModelPart.Quad face : box.sides) {
                float low = Float.POSITIVE_INFINITY, high = Float.NEGATIVE_INFINITY;
                for (Vertex v : face.vertices()) {
                    low = Math.min(low, v.y());
                    high = Math.max(high, v.y());
                }
                if (low < cut) emit(face, upper.peek(), true, out, light, overlay, color);
                if (high > cut) emit(face, lower.peek(), false, out, light, overlay, color);
            }
        }
        children.forEach((name, child) ->
                child.render(name.equals("red_thing") ? lower : upper, out, light, overlay, color));
    }

    /** An axis-aligned cube face has either zero or two vertical edges crossing the split.
     * Interpolate along those edges, including their UVs, preserving mirrored skins and winding. */
    private void emit(ModelPart.Quad face, MatrixStack.Entry at, boolean top,
                      VertexConsumer out, int light, int overlay, int color) {
        Vertex[] corners = face.vertices();
        var normal = face.direction();
        for (int i = 0; i < 4; i++) {
            Vertex v = corners[i];
            float y = v.y(), u = v.u(), t = v.v();
            if (top ? y > cut : y < cut) {
                Vertex other = corners[(i + 1) % 4];
                if (other.y() == y) other = corners[(i + 3) % 4];
                float fraction = (cut - y) / (other.y() - y);
                u = MathHelper.lerp(fraction, u, other.u());
                t = MathHelper.lerp(fraction, t, other.v());
                y = cut;
            }
            out.vertex(at, v.worldX(), y / 16, v.worldZ()).color(color).texture(u, t)
                    .overlay(overlay).light(light).normal(at, normal.x(), normal.y(), normal.z());
        }
    }
}
