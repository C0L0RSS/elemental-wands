package com.anton.elementalwands.client.renderer;

import static com.anton.elementalwands.client.blockfire.BlockFireKit.smoothstep;

import com.anton.elementalwands.entity.firstwizard.InkBloomEntity;
import com.anton.elementalwands.entity.firstwizard.spell.SentryBloomSpell;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.state.EntityRenderState;
import net.minecraft.client.render.state.CameraRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;

/**
 * The First Wizard's Sentry Bloom: the player's flower at boss size, stained with ink. Its head is the player's own
 * Sentry Bloom head mesh ({@link NatureMeshes}), about 3.4 times its size, turned toward whom it is about to shoot; its
 * stem, leaves and roots are the player's flower's square beams in the same grain and greens. Ink soaks up it from
 * the floor, with a violet meniscus at the line, and climbs it as it wilts.
 *
 * <p>Its store is read from across the arena: five sockets up the stem, each lit gold (full-bright) by a hit and
 * climbing from the roots to its place as it fills. While it delivers they leave from the top; broken, the spell's
 * drawer drops them dark.</p>
 */
public final class InkBloomRenderer extends EntityRenderer<InkBloomEntity, InkBloomRenderer.State> {
    private static final Identifier VEINS = Identifier.of("elementalwands", "textures/misc/first_wizard_bloom_grain.png");
    private static final RenderLayer GRAIN = RenderLayer.getEntityCutoutNoCull(VEINS);
    private static final RenderLayer PETALS = RenderLayer.getEntityTranslucent(VEINS);
    private static final int BEADS = SentryBloomSpell.hitsToFill();
    private static final int STEM = 0x336f22, STEM_LIGHT = 0x538a2f, LEAF = 0x75ad37, LEAF_DARK = 0x376f23;
    private static final int INK = 0x110e1b, RIM = 0x593571, GOLD = 0xffcc26, GOLD_CORE = 0xfff2a4, SOCKET = 0x20192e;
    private static final int[][][] FACES = {
            {{1,-1,1},{1,-1,-1},{1,1,-1},{1,1,1}}, {{-1,-1,-1},{-1,-1,1},{-1,1,1},{-1,1,-1}},
            {{-1,-1,1},{1,-1,1},{1,1,1},{-1,1,1}}, {{1,-1,-1},{-1,-1,-1},{-1,1,-1},{1,1,-1}},
            {{-1,1,1},{1,1,1},{1,1,-1},{-1,1,-1}}, {{-1,-1,-1},{1,-1,-1},{1,-1,1},{-1,-1,1}}};
    private static final int[][] NORMALS = {{0,1},{0,-1},{2,1},{2,-1},{1,1},{1,-1}};
    private static final float[] US = {0, 1, 1, 0}, VS = {1, 1, 0, 0};

    public static final class State extends EntityRenderState {
        Pose pose;
        float hurt, sinceStored;
        double stageAge, store;
        int stage;
    }

    public InkBloomRenderer(EntityRendererFactory.Context context) { super(context); }
    @Override public State createRenderState() { return new State(); }

    @Override public void updateRenderState(InkBloomEntity entity, State state, float delta) {
        super.updateRenderState(entity, state, delta);
        state.pose = pose(entity, delta);
        state.hurt = entity.hurtTime > 0 ? (entity.hurtTime - delta) / Math.max(1, entity.maxHurtTime) : 0;
        state.sinceStored = entity.sinceStored(delta);
        state.stageAge = entity.stageAge(delta); state.store = entity.storeShare();
        state.stage = entity.bloomStage();
    }

    /** The falling petals and the living flower use the same pose, relative to the roots. */
    public record Pose(float yaw, float tilt, float recoil, float bodyYaw, double grown, double wilt, double time) {
        private double fold() { return smoothstep((wilt - .5) / .5); }
        private double rise() { return smoothstep(grown * 1.33); }
        public double height() {
            return SentryBloomSpell.HEAD_PIVOT * (.09 + .91 * rise()) * (1 - .25 * wilt - .7 * fold());
        }
        public double size() {
            return SentryBloomSpell.HEAD_SCALE * (.41 + .59 * smoothstep((grown - .12) / .74)) * (1 - .97 * fold());
        }

        /** The stalk bows away from a shot and springs back. Leaves, sockets and head ride the same curve. */
        public Vec3d stem(double k) {
            double height = height(), reach = Math.min(1, height / 2);
            double sway = (.17 * Math.sin(k * 4.7 + time * 1.9) + .14) * Math.sin(k * Math.PI);
            double impulse = .41 * Math.sin(Math.PI * 1.54 * (1 - recoil)) * recoil;
            double bend = (wilt * .76 - impulse) * k * k;
            return new Vec3d((sway + bend * Math.sin(yaw)) * reach, height * k,
                    (.14 * Math.sin(k * Math.PI * 2) + bend * Math.cos(yaw)) * reach);
        }

        /** A point in the flower's cup after aim, squash and recoil. Radius is in authored mesh units. */
        public Vec3d cup(double angle, double radius) {
            double pitch = tilt - .17 * recoil;
            Vec3d axis = new Vec3d(Math.sin(yaw) * Math.sin(pitch), Math.cos(pitch), Math.cos(yaw) * Math.sin(pitch));
            Vec3d side = new Vec3d(Math.cos(yaw), 0, -Math.sin(yaw));
            Vec3d radial = side.multiply(Math.cos(angle)).add(axis.crossProduct(side).multiply(Math.sin(angle)));
            double size = size();
            return stem(1).add(axis.multiply(size * (.53 * (1 - .12 * recoil) - .06 * recoil)))
                    .add(radial.multiply(radius * size * (1 + .08 * recoil)));
        }
    }

    public static Pose pose(InkBloomEntity flower, float delta) {
        double wilt = flower.bloomStage() == InkBloomEntity.WILTING
                ? Math.clamp(flower.stageAge(delta) / SentryBloomSpell.WILT, 0, 1) : 0;
        return new Pose(flower.headYaw(delta), pitch(flower, delta), flower.recoil(delta),
                flower.getYaw() * (float) (Math.PI / 180), flower.grown(delta), wilt,
                (flower.getEntityWorld().getTime() + (double) delta) / 20.0);
    }

    /** Follow the target below the pivot. The entity's nod alone leaves the flower looking over the shot. */
    private static float pitch(InkBloomEntity flower, float delta) {
        float nod = flower.headTilt(delta);
        if (flower.bloomStage() == InkBloomEntity.WILTING) return nod;
        Entity target = flower.getEntityWorld().getEntityById(flower.targetId());
        double aim = 1.78;
        if (target != null) {
            Vec3d to = target.getBoundingBox().getCenter().subtract(flower.head());
            aim = Math.clamp(Math.atan2(to.horizontalLength(), to.y), 1.15, 2.05);
        }
        return (float) (nod + (aim - 1.15) * smoothstep((nod - .45) / .7));
    }

    @Override public void render(State s, MatrixStack matrices, OrderedRenderCommandQueue queue, CameraRenderState camera) {
        if (s.invisible) return;
        // Never lit below block light 9: it must read at midnight.
        int light = LightmapTextureManager.pack(Math.max(9, LightmapTextureManager.getBlockLightCoordinates(s.light)), LightmapTextureManager.getSkyLightCoordinates(s.light));
        Pose pose = s.pose;
        double g = pose.grown, wilt = pose.wilt;
        Vec3d pivot = pose.stem(1);
        queue.submitCustom(matrices, GRAIN, (entry, out) -> body(out, entry, s, light));
        // The head: the player's mesh at boss size, turned to its target, kicked back by a shot.
        double size = pose.size(), kick = pose.recoil;
        Head head = s.stage == InkBloomEntity.WILTING ? WILT : kick > .3f ? FIRED : OPEN;
        double headStain = .3 + .8 * wilt;
        matrices.push();
        matrices.translate(pivot.x, pivot.y, pivot.z);
        matrices.multiply(RotationAxis.POSITIVE_Y.rotation(pose.yaw));
        matrices.multiply(RotationAxis.POSITIVE_X.rotation((float) (pose.tilt - .17 * kick)));
        matrices.translate(0, -.06f * kick * size, 0);
        matrices.scale((float) (size * (1 + .08f * kick)), (float) (size * (1 - .12f * kick)), (float) (size * (1 + .08f * kick)));
        float hurt = s.hurt;
        queue.submitCustom(matrices, PETALS, (entry, out) -> NatureMeshes.draw(head.mesh,
                new Stain(out, headStain, hurt, head, g, kick, wilt), entry, light, 1, -1, null, false));
        matrices.pop();
        super.render(s, matrices, queue, camera);
    }

    private void body(VertexConsumer out, MatrixStack.Entry e, State s, int light) {
        Pose pose = s.pose;
        double hurt = s.hurt, t = pose.time, wilt = pose.wilt;
        double height = pose.height(), grow = pose.rise() * (1 - pose.fold());
        double stain = height * (.2 + .8 * wilt) + .08 * Math.sin(t * 1.7);
        // Roots in a bulb of ink, and four broad leaves round them, stained from the root.
        box(out, e, new Vec3d(0, .095, 0), AXES, .31, .11, .31, tint(INK, hurt), light);
        for (int i = 0; i < 4; i++) {
            double a = pose.bodyYaw + i * Math.PI / 2 + .4;
            double sprout = smoothstep((pose.grown - i * .025) / .42) * (1 - pose.fold());
            leaf(out, e, new Vec3d(0, .2, 0), a, .42 + .12 * Math.sin(t * 1.3 + i) + .47 * (1 - sprout),
                    2.52 * sprout, 1.04 * sprout, .35, hurt, light, wilt);
        }
        // The stem in square beams, green above the ink line.
        int n = 12;
        for (int i = 0; i < n; i++) {
            Vec3d a = pose.stem(i / (double) n), b = pose.stem((i + 1.) / n);
            Vec3d mid = a.add(b).multiply(.5), along = b.subtract(a);
            double w = .47 - .14 * i / n;
            int colour = mid.y < stain - .12 ? INK : mid.y < stain + .1 ? RIM : i % 2 == 0 ? STEM : STEM_LIGHT;
            box(out, e, mid, axesAlong(along), w * .5, along.length() * .5 + .02, w * .5, tint(colour, hurt), light);
        }
        // Two leaves up the stem.
        for (int i = 0; i < 2; i++) {
            Vec3d at = pose.stem(.37 + .28 * i);
            double unfold = smoothstep((pose.grown - .19 - .11 * i) / .36);
            double arc = .68 + .71 * (1 - unfold) - .24 * wilt + .14 * Math.sin(t * 2.7 + i) - .32 * pose.recoil;
            leaf(out, e, at, pose.bodyYaw + i * Math.PI + 1.2, arc,
                    1.73 * grow * unfold, .8 * grow * unfold, at.y < stain ? 1 : .15, hurt, light, wilt);
        }
        // The store: five sockets up the stem, lit gold as it fills; the newest light climbs from the roots.
        int lit = (int) Math.round(s.store * BEADS);
        if (s.stage == InkBloomEntity.DELIVERING) lit = (int) Math.ceil(lit * (1 - Math.clamp(s.stageAge / SentryBloomSpell.DELIVER, 0, 1)));
        if (s.stage == InkBloomEntity.WILTING) lit = 0;
        for (int i = 0; i < BEADS; i++) {
            double u = .3 + .14 * i;
            Vec3d at = pose.stem(u);
            Vec3d[] axes = yawed(Math.PI / 4 + pose.bodyYaw);
            boolean on = i < lit;
            if (on && i == lit - 1 && s.sinceStored < 12) {
                double k = s.sinceStored / 12.0;
                k = k * k * (3 - 2 * k);
                at = pose.stem(.2 / height * (1 - k) + u * k);
            }
            double show = smoothstep((pose.grown - .31 - i * .075) / .19) * (1 - smoothstep((wilt - .3) / .52));
            if (show < .01) continue;
            if (on) {
                double pulse = show * (1 + .08 * Math.sin(t * 6 + i));
                box(out, e, at, axes, .34 * pulse, .2 * pulse, .34 * pulse, GOLD, LightmapTextureManager.MAX_LIGHT_COORDINATE);
                box(out, e, at, axes, .24 * pulse, .247 * pulse, .24 * pulse, GOLD_CORE, LightmapTextureManager.MAX_LIGHT_COORDINATE);
            } else {
                // An empty socket: a dark nub in the stem and a thin violet ring round it.
                box(out, e, at, axes, .24 * show, .14 * show, .24 * show, tint(SOCKET, hurt), light);
                box(out, e, at, axes, .28 * show, .035 * show, .28 * show, RIM, LightmapTextureManager.MAX_LIGHT_COORDINATE);
            }
        }
    }

    private static final double[] BLADE = {.47, .87, 1, .76, .39};

    /** Five hinged blocks flatten into the leaf, ending in a raised tip. The ink travels out from the root. */
    private static void leaf(VertexConsumer out, MatrixStack.Entry e, Vec3d root, double yaw, double lift, double length, double width,
                             double inked, double hurt, int light, double wilt) {
        if (length < .05) return;
        Vec3d radial = new Vec3d(Math.cos(yaw), 0, Math.sin(yaw));
        Vec3d side = new Vec3d(-Math.sin(yaw), 0, Math.cos(yaw));
        Vec3d at = root;
        double step = length / BLADE.length;
        for (int i = 0; i < BLADE.length; i++) {
            double u = (i + .5) / BLADE.length;
            double pitch = lift + .38 - .71 * u + (i == 4 ? .21 : 0) - wilt * (.66 + .45 * u);
            if (root.y < .3) pitch = Math.max(-.03, pitch);
            Vec3d along = radial.multiply(Math.cos(pitch)).add(0, Math.sin(pitch), 0);
            Vec3d normal = side.crossProduct(along);
            Vec3d[] axes = {side.multiply(-1), normal, along};
            Vec3d c = at.add(along.multiply(step * .5));
            int top = u < inked + wilt ? INK : LEAF;
            int rib = top == INK ? RIM : LEAF_DARK;
            box(out, e, c, axes, width * .5 * BLADE[i], .068, step * .51 + .015, tint(top, hurt), light);
            box(out, e, c.add(normal.multiply(.069)), axes, width * .078, .052, step * .52, tint(rib, hurt), light);
            at = at.add(along.multiply(step));
        }
    }

    private static final Vec3d[] AXES = {new Vec3d(1, 0, 0), new Vec3d(0, 1, 0), new Vec3d(0, 0, 1)};

    private static Vec3d[] yawed(double yaw) {
        Vec3d x = new Vec3d(Math.cos(yaw), 0, Math.sin(yaw));
        return new Vec3d[]{x, new Vec3d(0, 1, 0), x.crossProduct(new Vec3d(0, 1, 0))};
    }

    /** A right-handed basis whose second axis runs along a direction. */
    private static Vec3d[] axesAlong(Vec3d dir) {
        Vec3d y = dir.lengthSquared() < 1e-8 ? new Vec3d(0, 1, 0) : dir.normalize();
        Vec3d ref = Math.abs(y.y) > .92 ? new Vec3d(1, 0, 0) : new Vec3d(0, 1, 0);
        Vec3d x = y.crossProduct(ref).normalize(), z = x.crossProduct(y);
        return new Vec3d[]{x, y, z};
    }

    /** A hurt flash: a moment of red over its colour. */
    private static int tint(int rgb, double hurt) {
        if (hurt <= 0) return rgb;
        double k = .45 * hurt;
        int r = (int) Math.round(((rgb >> 16) & 255) * (1 - k) + 255 * k), g = (int) Math.round(((rgb >> 8) & 255) * (1 - k) + 50 * k), b = (int) Math.round((rgb & 255) * (1 - k) + 50 * k);
        return r << 16 | g << 8 | b;
    }

    /** One oriented box in the entity's frame, with the kits' face shading. */
    private static void box(VertexConsumer out, MatrixStack.Entry e, Vec3d c, Vec3d[] axes, double hx, double hy, double hz, int rgb, int light) {
        double[] half = {hx, hy, hz};
        for (int f = 0; f < 6; f++) {
            Vec3d n = axes[NORMALS[f][0]].multiply(NORMALS[f][1]);
            double tone = .80 + .20 * n.y + .07 * n.z + .03 * n.x;
            int r = (int) Math.round(((rgb >> 16) & 255) * tone), g = (int) Math.round(((rgb >> 8) & 255) * tone), b = (int) Math.round((rgb & 255) * tone);
            int color = 0xFF000000 | Math.min(255, r) << 16 | Math.min(255, g) << 8 | Math.min(255, b);
            for (int i = 0; i < 4; i++) {
                int[] k = FACES[f][i];
                double x = c.x, y = c.y, z = c.z;
                for (int j = 0; j < 3; j++) {
                    double sgn = k[j] * half[j];
                    x += axes[j].x * sgn; y += axes[j].y * sgn; z += axes[j].z * sgn;
                }
                out.vertex(e, (float) x, (float) y, (float) z).color(color).texture(US[i], VS[i])
                        .overlay(OverlayTexture.DEFAULT_UV).light(light).normal(e, (float) n.x, (float) n.y, (float) n.z);
            }
        }
    }

    /**
     * The three approved heads all consist of boxes. Identify the eight petal hinges from box centres so the
     * stepped tips stay rigidly attached to the matching lower petal. The central cup and gold stay put.
     * NatureMeshes expands each source triangle (3 vertices of 10 floats) to four output vertices.
     */
    private record Head(String mesh, Vec3d[] hinges) {
        private static final int BOX_FLOATS = 12 * 3 * 10;
        private static final int BOX_VERTICES = 12 * 4;

        static Head load(String name) {
            float[] data = NatureMeshes.mesh(name);
            if (data.length % BOX_FLOATS != 0) return new Head(name, new Vec3d[0]);
            Vec3d[] hinges = new Vec3d[data.length / BOX_FLOATS];
            for (int box = 0; box < hinges.length; box++) {
                double x = 0, z = 0;
                for (int i = box * BOX_FLOATS; i < (box + 1) * BOX_FLOATS; i += 10) {
                    x += data[i];
                    z += data[i + 2];
                }
                double radius = Math.hypot(x, z);
                if (radius > .15 * 36) hinges[box] = new Vec3d(x / radius, 0, z / radius);
            }
            return new Head(name, hinges);
        }
    }

    private static final Head OPEN = Head.load("sentry_head"), FIRED = Head.load("sentry_head_fired"),
            WILT = Head.load("sentry_head_wilt");

    /**
     * Fold the petals in pairs, kick them out on firing, and stain the player's head mesh with ink. It soaks
     * up from its base to {@code level} of its height (the mesh runs
     * from y -0.11 to 0.64), a violet line at the front, and the rest a little darkened. Vertices are stained by where
     * they sit in the mesh, before the pose moves them.
     */
    private static final class Stain implements VertexConsumer {
        private final VertexConsumer out;
        private final double level, hurt, grown, kick, wilt;
        private final Head head;
        private double y, cos, sin;
        private int corner;
        private Vec3d radial;
        private boolean kernel;

        Stain(VertexConsumer out, double level, double hurt, Head head, double grown, double kick, double wilt) {
            this.out = out; this.level = level; this.hurt = hurt; this.head = head;
            this.grown = grown; this.kick = kick; this.wilt = wilt;
        }

        private void hinge(int box) {
            radial = box < head.hinges.length ? head.hinges[box] : null;
            if (radial == null) return;
            double lag = Math.abs(radial.x * radial.z) * .16;
            double open = smoothstep((grown - .42 - lag) / .41);
            double angle = -.5 * (1 - open) + .105 * Math.sin(Math.PI * open)
                    + .21 * kick + .32 * smoothstep(wilt * 1.7);
            if (Math.abs(angle) < .0001) { radial = null; return; }
            cos = Math.cos(angle);
            sin = Math.sin(angle);
        }

        @Override public VertexConsumer vertex(MatrixStack.Entry entry, float x, float y, float z) {
            this.y = (y + .11) / .75;
            // The two central gold steps on the loaded head are the seed. They vanish in the fired mesh.
            kernel = head == OPEN && y > .50 && x * x + z * z < .013;
            if (kernel && kick > 0) {
                float load = (float) (1 - smoothstep(kick / .31));
                x *= load;
                y = .487f + (y - .487f) * load;
                z *= load;
            }
            if (corner % Head.BOX_VERTICES == 0) hinge(corner / Head.BOX_VERTICES);
            corner++;
            if (radial != null) {
                double r = x * radial.x + z * radial.z - .145, h = y - .40;
                double outwards = r * (cos - 1) + h * sin;
                x += (float) (radial.x * outwards);
                z += (float) (radial.z * outwards);
                y = (float) (.40 + h * cos - r * sin);
            }
            out.vertex(entry, x, y, z);
            return this;
        }
        @Override public VertexConsumer vertex(float x, float y, float z) { out.vertex(x, y, z); return this; }
        @Override public VertexConsumer color(int r, int g, int b, int a) {
            double soak = Math.clamp((level - y) / .12, 0, 1), front = Math.clamp(1 - Math.abs(level - y) / .05, 0, 1) * (1 - soak);
            double dark = .1 + .82 * soak;
            out.color(dye(r, 16, dark, front), dye(g, 8, dark, front), dye(b, 0, dark, front), a);
            return this;
        }
        private int dye(int value, int shift, double dark, double front) {
            double stained = value * (1 - dark) + ((INK >> shift) & 255) * dark;
            double edge = stained * (1 - front) + ((RIM >> shift) & 255) * front;
            double flash = .45 * hurt;
            return (int) Math.round(edge * (1 - flash) + (shift == 16 ? 255 : 50) * flash);
        }
        @Override public VertexConsumer texture(float u, float v) { out.texture(u, v); return this; }
        @Override public VertexConsumer overlay(int u, int v) { out.overlay(u, v); return this; }
        @Override public VertexConsumer light(int u, int v) {
            if (kernel) out.light(LightmapTextureManager.MAX_LIGHT_COORDINATE);
            else out.light(u, v);
            return this;
        }
        @Override public VertexConsumer normal(float x, float y, float z) { out.normal(x, y, z); return this; }
        @Override public VertexConsumer normal(MatrixStack.Entry entry, float x, float y, float z) {
            if (radial != null) {
                double r = x * radial.x + z * radial.z;
                double outwards = r * (cos - 1) + y * sin;
                x += (float) (radial.x * outwards);
                z += (float) (radial.z * outwards);
                y = (float) (y * cos - r * sin);
            }
            out.normal(entry, x, y, z);
            return this;
        }
    }
}
