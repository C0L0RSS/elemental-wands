package com.anton.elementalwands.client.blockspace;

import com.anton.elementalwands.client.blockfire.BlockFireKit;
import java.util.Arrays;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.BlockRenderView;

/**
 * One frame of void glass: oriented boxes textured from the Space atlas, stored camera-relative. Mirrors the browser
 * study's Mesh.box (art/space/blockspace/engine.js). Solid pieces (cores, rims, stars) take the full baked face shade;
 * see-through glass takes a softer shade and is drawn back to front, keeping the atlas's own per-pixel alpha (bright
 * frames and stars opaque, interiors see-through). Bands mostly glow full-bright; in first person, pieces near the
 * lens shrink away like SpellViewClearance.
 */
public final class BlockSpaceMesh {
    public static final Identifier ATLAS = Identifier.of("elementalwands", "textures/misc/blockspace.png");
    static final RenderLayer SOLID = RenderLayer.getEntityCutoutNoCull(ATLAS);
    static final RenderLayer GLASS = RenderLayer.getEntityTranslucent(ATLAS);
    private static final int COLUMNS = 4, ROWS = 8;
    /** A frame never draws more than this many pieces, whatever is on screen. */
    private static final int MAX_CUBES = 6000;
    // Corner signs of each face along the cube's axes, in the browser's order and winding.
    private static final int[][][] FACES = {
            {{1,-1,1},{1,-1,-1},{1,1,-1},{1,1,1}}, {{-1,-1,-1},{-1,-1,1},{-1,1,1},{-1,1,-1}},
            {{-1,-1,1},{1,-1,1},{1,1,1},{-1,1,1}}, {{1,-1,-1},{-1,-1,-1},{-1,1,-1},{1,1,-1}},
            {{-1,1,1},{1,1,1},{1,1,-1},{-1,1,-1}}, {{-1,-1,-1},{1,-1,-1},{1,-1,1},{-1,-1,1}}};
    /** Outward normal of each face as (axis, sign). */
    private static final int[][] NORMALS = {{0,1},{0,-1},{2,1},{2,-1},{1,1},{1,-1}};

    public final Vec3d camera;
    public final boolean lens, embers;
    /** Seconds on the shared clock that drives atlas frames. */
    public final double time;
    private final BlockRenderView world;
    private final Quads solid = new Quads(), glass = new Quads();
    private int cubes;

    public BlockSpaceMesh(Vec3d camera, boolean lens, boolean embers, double time, BlockRenderView world) {
        this.camera = camera; this.lens = lens; this.embers = embers; this.time = time; this.world = world;
    }

    public boolean isEmpty() { return solid.size == 0 && glass.size == 0; }
    public int cubes() { return cubes; }
    boolean full() { return cubes >= MAX_CUBES; }

    /**
     * An oriented cuboid: axes are three orthonormal, right-handed vectors and h holds the half extents. row and frame
     * pick the atlas cell (texture "up" follows axes[1]). see makes it a sorted, blended glass piece with the given alpha.
     */
    void box(Vec3d c, double hx, double hy, double hz, Vec3d[] axes, int row, int frame, double glow, double alpha, boolean see) {
        box(c, hx, hy, hz, axes, row, frame, glow, alpha, see, 0xFFFFFF);
    }

    void box(Vec3d c, double hx, double hy, double hz, Vec3d[] axes, int row, int frame, double glow, double alpha,
             boolean see, int tint) {
        if (full()) return;
        if (lens) {
            double d = c.distanceTo(camera), h = Math.max(hx, Math.max(hy, hz));
            double hidden = .35 + h * .9, visible = hidden + Math.max(.75, h * .85);
            double s = BlockFireKit.smoothstep((d - hidden) / (visible - hidden));
            if (s <= 0) return;
            hx *= s; hy *= s; hz *= s;
        }
        if (!(hx > 1e-4 && hy > 1e-4 && hz > 1e-4)) return;
        cubes++;
        Quads out = see ? glass : solid;
        double[] half = {hx, hy, hz};
        double ox = c.x - camera.x, oy = c.y - camera.y, oz = c.z - camera.z;
        float u0 = frame / (float) COLUMNS, v0 = row / (float) ROWS, u1 = u0 + 1f / COLUMNS, v1 = v0 + 1f / ROWS;
        float[] us = {u0, u1, u1, u0}, vs = {v1, v1, v0, v0};
        int light = light(c, glow);
        int a = (int) Math.round(Math.clamp(alpha, 0, 1) * 255);
        out.begin(ox * ox + oy * oy + oz * oz);
        for (int f = 0; f < 6; f++) {
            Vec3d n = axes[NORMALS[f][0]];
            double sign = NORMALS[f][1];
            double tone = .80 + .20 * n.y * sign + .07 * n.z * sign + .03 * n.x * sign;
            if (see) tone = 1 - (1 - tone) * .4;
            int g = (int) Math.round(Math.clamp(tone, 0, 1) * 255);
            int color = (a << 24) | (g * (tint >> 16 & 255) / 255 << 16)
                    | (g * (tint >> 8 & 255) / 255 << 8) | g * (tint & 255) / 255;
            for (int i = 0; i < 4; i++) {
                int[] k = FACES[f][i];
                double x = ox, y = oy, z = oz;
                for (int j = 0; j < 3; j++) {
                    double s = k[j] * half[j];
                    x += axes[j].x * s; y += axes[j].y * s; z += axes[j].z * s;
                }
                out.add((float) x, (float) y, (float) z, us[i], vs[i], color, light);
            }
        }
    }

    private int light(Vec3d c, double glow) {
        if (glow >= 1 || world == null) return LightmapTextureManager.MAX_LIGHT_COORDINATE;
        int packed = WorldRenderer.getLightmapCoordinates(world, BlockPos.ofFloored(c));
        int block = Math.max(LightmapTextureManager.getBlockLightCoordinates(packed), (int) Math.round(glow * 15));
        return LightmapTextureManager.pack(block, LightmapTextureManager.getSkyLightCoordinates(packed));
    }

    /** Draws the frame; positions are camera-relative, so entry must carry only the camera's rotation. */
    public void emitSolid(VertexConsumer out, MatrixStack.Entry entry) { solid.emit(out, entry, false); }
    public void emitGlass(VertexConsumer out, MatrixStack.Entry entry) { glass.emit(out, entry, true); }
    public boolean hasSolid() { return solid.size > 0; }
    public boolean hasGlass() { return glass.size > 0; }

    /** Packed vertices (x, y, z, u, v as floats; colour and light as ints), grouped per cube for sorting. */
    private static final class Quads {
        private static final int FLOATS = 5 * 24, INTS = 2 * 24;
        float[] data = new float[FLOATS * 64];
        int[] ints = new int[INTS * 64];
        double[] depth = new double[64];
        int size, count, boxes;
        void begin(double distance) {
            if (boxes == depth.length) depth = Arrays.copyOf(depth, boxes * 2);
            depth[boxes++] = distance;
        }
        void add(float x, float y, float z, float u, float v, int color, int light) {
            if (size + 5 > data.length) { data = Arrays.copyOf(data, data.length * 2); ints = Arrays.copyOf(ints, ints.length * 2); }
            data[size++] = x; data[size++] = y; data[size++] = z; data[size++] = u; data[size++] = v;
            ints[count++] = color; ints[count++] = light;
        }
        void emit(VertexConsumer out, MatrixStack.Entry entry, boolean sorted) {
            if (!sorted) { for (int b = 0; b < boxes; b++) emitBox(out, entry, b); return; }
            Integer[] order = new Integer[boxes];
            for (int b = 0; b < boxes; b++) order[b] = b;
            Arrays.sort(order, (p, q) -> Double.compare(depth[q], depth[p]));
            for (int b : order) emitBox(out, entry, b);
        }
        private void emitBox(VertexConsumer out, MatrixStack.Entry entry, int b) {
            for (int i = b * FLOATS, j = b * INTS, end = i + FLOATS; i < end; i += 5, j += 2)
                out.vertex(entry, data[i], data[i + 1], data[i + 2]).color(ints[j]).texture(data[i + 3], data[i + 4])
                        .overlay(OverlayTexture.DEFAULT_UV).light(ints[j + 1]).normal(entry, 0, 1, 0);
        }
    }
}
