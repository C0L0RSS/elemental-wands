package com.anton.elementalwands.client;

import com.anton.elementalwands.greed.GreedRules;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.entity.state.LivingEntityRenderState;
import net.minecraft.client.render.entity.state.SheepEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.MathHelper;

/** A pixel skin laid directly on the animated cuboids, with raised growths, tendrils and hinged jaws. */
final class GreedInk {
    private static final int TAR = 0x110e1b, INK = 0x20192e, PLUM = 0x362547, RIM = 0x513264;
    private static final int AMETHYST = 0x9153bd, LILAC = 0xd59dff;
    private static final float LIFT = .04f; // Just clear the host's face, in model pixels.
    private final GreedPixels p;
    private final int level;
    private final float age;
    private final GreedHead.Motion motion;
    private final boolean taken;

    GreedInk(VertexConsumer vertices, int light, int overlay, GreedClient.Infection infection) {
        p = new GreedPixels(vertices, light, overlay);
        level = infection.level();
        taken = GreedRules.tentacles(level);
        age = infection.age();
        motion = infection.motion();
    }

    void draw(MatrixStack.Entry entry, ModelPart root, LivingEntityRenderState state) {
        MatrixStack pose = new MatrixStack();
        pose.peek().copy(entry);
        GreedHead split = GreedHead.find(root, pose, motion);
        boolean wool = state instanceof SheepEntityRenderState sheep && !sheep.sheared;
        root.forEachCuboid(pose, (at, path, index, cuboid) -> {
            // Skip horns, snouts, clothing and other secondary cubes. Keep the original face legible.
            if (index != 0) return;
            String name = path.substring(path.lastIndexOf('/') + 1);
            boolean head = name.equals("head") || name.equals("real_head");
            boolean body = switch (name) {
                case "body", "body1", "upper_body", "torso" -> true;
                default -> false;
            };
            boolean limb = name.endsWith("_leg") || name.endsWith("_arm");
            if (!body && !head && !(limb && level >= GreedRules.COVERED)) return;
            ModelPart part = root;
            for (int from = 1; from < path.length();) {
                int end = path.indexOf('/', from);
                part = part.getChild(end < 0 ? path.substring(from) : path.substring(from, end));
                if (!part.visible) return;
                if (end < 0) break;
                from = end + 1;
            }
            if (part.hidden) return;
            // Quadrupeds often use a vertical torso turned a quarter turn. Unwrap it into back/flank coordinates.
            boolean turned = body && Math.abs(part.getDefaultTransform().pitch() - MathHelper.HALF_PI) < .1f;
            float x = cuboid.maxX - cuboid.minX, y = cuboid.maxY - cuboid.minY, z = cuboid.maxZ - cuboid.minZ;
            if (x < 1 || y < 1 || z < 1) return;
            p.pose.peek().copy(at);
            p.pose.scale(1/16f, 1/16f, 1/16f);
            p.move(cuboid.minX + x / 2, cuboid.minY + y / 2, cuboid.minZ + z / 2);
            if (turned) p.pitch(-MathHelper.HALF_PI);
            // The fleece is a separate, dilated vanilla model, two pixels deep on the torso.
            float padding = wool && body ? 4 : wool && limb ? 1 : 0;
            float w = x + padding, h = (turned ? z : y) + padding, d = (turned ? y : z) + padding;
            if (head) {
                if (split != null && part == split.part) mouth(split, w, h, d);
                else skin(w, h, d, Region.HEAD);
            } else if (body) {
                skin(w, h, d, Region.BODY);
                if (!name.equals("upper_body") || !root.hasChild("body")) {
                    growth(w, h, d);
                    if (taken) tendrils(w, h, d, h > d * 1.35f);
                }
            } else {
                skin(w, h, d, Region.LIMB);
            }
        });
    }

    private enum Region { HEAD, BODY, LIMB }

    // Profiles of the creeping edge, expressed in whole pixels. The longer streaks split into smaller roots.
    private static final int[] EDGE = {1, 2, 1, 0, 1, 3, 6, 2, 3, 2, 1, 0, 2, 4, 3, 1};
    private static final int[] SPECKLE = {INK, TAR, INK, PLUM, TAR, INK, INK, TAR, PLUM, INK, TAR, TAR, INK};
    private static int shade(int x, int y) { return SPECKLE[Math.floorMod(x * 31 + y * 17 + x * y, SPECKLE.length)]; }

    /** Number of pixels creeping down the face from this column of the back. */
    private int depth(Region region, int x, int cols, int rows, int side) {
        int root = EDGE[(x + side * 5) & 15];
        int distance = Math.abs(x - cols * 2 / 3);
        if (level == GreedRules.TOUCHED)
            return region == Region.HEAD ? (x == cols - 2 ? 2 : x >= cols - 3 ? 1 : 0)
                    : distance <= 2 ? (distance == 0 ? 4 : 3 - distance) : 0;
        if (region == Region.LIMB) return Math.min(rows - 1, (taken ? rows / 4 + root : root / 2));
        if (region == Region.HEAD) return Math.min(rows - 1, (taken ? 2 : 0) + root / 2 + (x >= cols * .6 ? 1 : 0));
        return Math.min(rows, (taken ? rows / 2 : rows / 5) + root);
    }

    private int pixel(int x, int y, int edge) {
        if (y == edge - 1) return (x & 3) == 1 ? RIM : TAR;
        if (y == edge - 2 && x % 5 == 1) return AMETHYST;
        if ((x + y * 2) % 11 == 0) return RIM;
        return shade(x, y);
    }

    private void skin(float w, float h, float d, Region region) {
        skin(w, h, d, region, 0, Math.round(h));
    }

    private void skin(float w, float h, float d, Region region, int firstRow, int limit) {
        int nx = Math.round(w), ny = Math.round(h), nz = Math.round(d);
        float dx = w / nx, dy = h / ny, dz = d / nz;
        float left = -w / 2, top = -h / 2, front = -d / 2;
        if (firstRow == 0 && region != Region.LIMB) {
            for (int z = 0; z < nz; z++) for (int x = 0; x < nx; x++) {
                if (level == GreedRules.TOUCHED && (Math.abs(z - nz * 2 / 3) > 2 || region == Region.HEAD && x < nx - 3)) continue;
                if (level == GreedRules.COVERED && x < nx / 3 && z < nz / 3) continue;
                p.xz(left + dx*x, top - LIFT, front + dz*z, dx, dz, -1, shade(x, z));
            }
        }
        for (int n = -1; n <= 1; n += 2) {
            for (int z = 0; z < nz; z++) {
                int end = depth(region, z, nz, ny, n);
                for (int y = firstRow; y < end && y < limit; y++)
                    p.yz(n * (w/2 + LIFT), top + y*dy, front + z*dz, dy, dz, n, pixel(z, y, end));
            }
            for (int x = 0; x < nx; x++) {
                if (region == Region.BODY && level == GreedRules.TOUCHED) continue;
                int end = depth(region, x, nx, ny, n + 2);
                boolean face = n < 0 && region == Region.HEAD;
                // Save the eyes, muzzle and nose. Bring a single vein down one cheek.
                if (face && x < nx - 2) end = Math.min(end, taken ? 2 : 1);
                if (face && x == nx - 1 && level > GreedRules.TOUCHED) end = Math.max(end, ny - 2);
                for (int y = firstRow; y < end && y < limit; y++)
                    p.xy(left + dx*x, top + y*dy, n * (d/2 + LIFT), dx, dy, n, pixel(x, y, end));
            }
        }
    }

    private void growth(float w, float h, float d) {
        // The raised knot overlaps both the hide and the stripe that runs down the flanks.
        float z = d / 6;
        p.box(-2, -h/2 - 1, z - 1.5f, 4, 1.2f, 3, PLUM);
        p.box(-1, -h/2 - 2, z - 1, 2, 1, 2, AMETHYST);
        p.box(-1, -h/2 - 2.02f, z - 1, 1, .1f, 1, LILAC);
        if (level == GreedRules.TOUCHED) return;
        for (int n = -1; n <= 1; n += 2) {
            float x = n < 0 ? -w/2 - 1 : w/2 - .15f;
            p.box(x, -h/2 + 1, z - 1, 1.15f, 3, 2, PLUM);
            p.yz(n * (w/2 + 1 + LIFT), -h/2 + 1, z, 1, 1, n, AMETHYST);
        }
    }

    /** Rooted a pixel inside the back. Each joint starts exactly at its parent's tip, even on a running animal. */
    private void tendrils(float w, float h, float d, boolean upright) {
        float span = MathHelper.clamp(w / 9, .65f, 1.22f);
        for (int arm = -1; arm <= 1; arm++) {
            p.pose.push();
            p.move(arm * w * .29f, upright ? -h * .28f : -h/2 + 1, upright ? d/2 - .5f : d * (arm == 0 ? .29f : .12f));
            float time = age * .042f + arm * 1.9f;
            p.roll(arm * .55f + .08f * MathHelper.sin(time));
            p.pitch(upright ? -1.08f : -.46f);
            for (int i = 0; i < 6; i++) {
                float side = i == 0 ? 3 : i < 4 ? 2 : 1;
                float len = (i < 3 ? 3 : 2) * span;
                if (i != 0) {
                    p.pitch((i == 1 && upright ? .74f : i < 4 ? .21f : -.32f) + .105f * MathHelper.sin(time - i * .7f));
                    p.roll(arm * (i < 3 ? .14f : -.33f) + .11f * MathHelper.cos(time - i * .86f));
                }
                float edge = -side/2;
                p.box(edge, -len, edge, side, len + .55f, side, i == 5 ? AMETHYST : i % 2 == 0 ? TAR : INK);
                if (i < 4) {
                    p.box(edge, -len + .3f, edge - .04f, 1, 1, .1f, i == 2 ? AMETHYST : RIM);
                    p.box(arm < 0 ? edge - .04f : -edge - .06f, -len, edge, .1f, 1, 1, PLUM);
                }
                p.move(0, -len, 0);
            }
            p.pose.pop();
        }
    }

    /** The cut surfaces face into the mouth. Everything here stays inside the head's footprint. */
    private void mouth(GreedHead head, float w, float h, float d) {
        var skull = head.boxes.getFirst();
        int row = Math.round(head.cut - skull.minY);
        float open = head.motion.open();
        for (int half = 0; half < 2; half++) {
            boolean upper = half == 0;
            p.pose.peek().copy((upper ? head.upper : head.lower).peek());
            p.pose.scale(1/16f, 1/16f, 1/16f);
            p.move(skull.minX + w/2, skull.minY + h/2, skull.minZ + d/2);
            skin(w, h, d, Region.HEAD, upper ? 0 : row, upper ? row : Math.round(h));
            if (open == 0) continue;

            // Local origin at the front of the split. Positive Y always points into the opening.
            p.move(0, head.cut - skull.minY - h/2, -d/2);
            if (!upper) p.pose.scale(1, -1, 1);
            p.xz(-w/2, 0, 0, w, d, 1, TAR);
            // Cover a projecting muzzle as well, following the exact width of the second cube.
            for (int i = 1; i < head.boxes.size(); i++) {
                var snout = head.boxes.get(i);
                if (snout.minY < head.cut && snout.maxY > head.cut && snout.minZ < skull.minZ) {
                    p.xz(snout.minX - skull.minX - w/2, 0, snout.minZ - skull.minZ,
                            snout.maxX - snout.minX, skull.minZ - snout.minZ, 1, INK);
                }
            }

            // Stepped bands of violet recede to almost black behind the staggered tooth rows.
            float unit = Math.min(1, Math.min(w / 5, d / 5));
            float relief = unit * open;
            p.box(-w/2 + .25f*unit, -.04f, .15f*unit, w - .5f*unit, .36f*relief + .04f, d*.65f, INK);
            p.box(-w/2 + unit, .30f*relief, unit, w - 2*unit, .2f*relief, d*.38f, upper ? 0x411c42 : 0x672650);
            if (!upper) {
                p.box(-w*.23f, .46f*relief, 1.25f*unit, w*.46f, .27f*relief, d*.27f, 0x9d416e);
                p.box(-w*.18f, .71f*relief, 1.45f*unit, .85f*unit, .07f*relief, .85f*unit, 0xc0678f);
            }
            int count = Math.max(4, Math.round(w / unit));
            float step = w / count;
            for (int i = upper ? 0 : 1; i < count; i += 2) {
                boolean fang = upper && (i == 0 || i >= count - 2);
                float length = fang ? (taken ? 2.05f : 1.55f) : (i % 4 < 2 ? 1.15f : .87f);
                float x = -w/2 + (i + .1f)*step;
                tooth(x, .24f*unit, .82f*step, unit, relief, length, upper);
            }
            for (int side : new int[]{-1, 1}) {
                float x = side < 0 ? -w/2 + .13f*unit : w/2 - .94f*unit;
                for (float z = (upper ? 2.2f : 1.4f)*unit; z < d*.63f; z += 1.8f*unit) {
                    tooth(x, z, .81f*unit, unit, relief, 1.38f - z/d, upper);
                }
            }
        }
    }

    private void tooth(float x, float z, float width, float unit, float relief, float length, boolean upper) {
        p.box(x, .29f*relief, z, width, length*relief, .84f*unit, upper ? 0xffedd2 : 0xe1d2c0);
        if (length > 1.5f)
            p.box(x + width*.17f, (length + .28f)*relief, z + unit*.13f,
                    width*.66f, .47f*relief, .58f*unit, 0xfff6dd);
    }
}
