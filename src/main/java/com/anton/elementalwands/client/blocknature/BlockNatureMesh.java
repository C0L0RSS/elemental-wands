package com.anton.elementalwands.client.blocknature;

import com.anton.elementalwands.client.blockfire.BlockFireKit;
import java.util.Arrays;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.BlockRenderView;

/**
 * One frame of block nature: opaque oriented cubes textured from the Nature atlas, stored camera-relative. Mirrors
 * the browser study's Mesh.box (art/nature/blocknature/engine.js). Every Nature piece is solid, so there is no
 * see-through pass. Cubes take the baked face shade and the world's light, raised a little per band so petals and
 * pollen stay readable at night. In first person, cubes near the lens shrink away like SpellViewClearance.
 */
public final class BlockNatureMesh {
    public static final Identifier ATLAS = Identifier.of("elementalwands", "textures/misc/blocknature.png");
    static final RenderLayer SOLID = RenderLayer.getEntityCutoutNoCull(ATLAS);
    private static final int COLUMNS = 4, ROWS = 8;
    /** A frame never draws more than this many cubes, whatever is on screen. */
    private static final int MAX_CUBES = 4000;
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
    private float[] data = new float[5 * 24 * 64];
    private int[] ints = new int[2 * 24 * 64];
    private int size, count, cubes;

    public BlockNatureMesh(Vec3d camera, boolean lens, boolean embers, double time, BlockRenderView world) {
        this.camera = camera; this.lens = lens; this.embers = embers; this.time = time; this.world = world;
    }

    public boolean isEmpty() { return size == 0; }
    public int cubes() { return cubes; }

    /** An oriented cuboid: axes are three orthonormal, right-handed vectors and h holds the half extents. */
    void box(Vec3d c, double hx, double hy, double hz, Vec3d[] axes, int row, int frame, double glow) {
        if (cubes >= MAX_CUBES) return;
        if (lens) {
            double d = c.distanceTo(camera), h = Math.max(hx, Math.max(hy, hz));
            double hidden = .35 + h * .9, visible = hidden + Math.max(.75, h * .85);
            double s = BlockFireKit.smoothstep((d - hidden) / (visible - hidden));
            if (s <= 0) return;
            hx *= s; hy *= s; hz *= s;
        }
        if (!(hx > 1e-4 && hy > 1e-4 && hz > 1e-4)) return;
        cubes++;
        double[] half = {hx, hy, hz};
        double ox = c.x - camera.x, oy = c.y - camera.y, oz = c.z - camera.z;
        float u0 = frame / (float) COLUMNS, v0 = row / (float) ROWS, u1 = u0 + 1f / COLUMNS, v1 = v0 + 1f / ROWS;
        float[] us = {u0, u1, u1, u0}, vs = {v1, v1, v0, v0};
        int light = light(c, glow);
        for (int f = 0; f < 6; f++) {
            Vec3d n = axes[NORMALS[f][0]];
            double sign = NORMALS[f][1];
            double tone = .80 + .20 * n.y * sign + .07 * n.z * sign + .03 * n.x * sign;
            int g = (int) Math.round(Math.clamp(tone, 0, 1) * 255);
            int color = 0xFF000000 | (g << 16) | (g << 8) | g;
            for (int i = 0; i < 4; i++) {
                int[] k = FACES[f][i];
                double x = ox, y = oy, z = oz;
                for (int j = 0; j < 3; j++) {
                    double s = k[j] * half[j];
                    x += axes[j].x * s; y += axes[j].y * s; z += axes[j].z * s;
                }
                add((float) x, (float) y, (float) z, us[i], vs[i], color, light);
            }
        }
    }

    private int light(Vec3d c, double glow) {
        if (glow >= 1 || world == null) return LightmapTextureManager.MAX_LIGHT_COORDINATE;
        int packed = WorldRenderer.getLightmapCoordinates(world, BlockPos.ofFloored(c));
        int block = Math.max(LightmapTextureManager.getBlockLightCoordinates(packed), (int) Math.round(glow * 15));
        return LightmapTextureManager.pack(block, LightmapTextureManager.getSkyLightCoordinates(packed));
    }

    private void add(float x, float y, float z, float u, float v, int color, int light) {
        if (size + 5 > data.length) { data = Arrays.copyOf(data, data.length * 2); ints = Arrays.copyOf(ints, ints.length * 2); }
        data[size++] = x; data[size++] = y; data[size++] = z; data[size++] = u; data[size++] = v;
        ints[count++] = color; ints[count++] = light;
    }

    /** Submit the Nature atlas pass for either a spell or a cinematic. */
    public void emit(VertexConsumerProvider consumers, MatrixStack.Entry entry) {
        if (isEmpty()) return;
        emit(consumers.getBuffer(SOLID), entry);
        if (consumers instanceof VertexConsumerProvider.Immediate immediate) immediate.draw(SOLID);
    }

    /** Draws the frame; positions are camera-relative, so entry must carry only the camera's rotation. */
    public void emit(VertexConsumer out, MatrixStack.Entry entry) {
        for (int i = 0, j = 0; i < size; i += 5, j += 2)
            out.vertex(entry, data[i], data[i + 1], data[i + 2]).color(ints[j]).texture(data[i + 3], data[i + 4])
                    .overlay(OverlayTexture.DEFAULT_UV).light(ints[j + 1]).normal(entry, 0, 1, 0);
    }
}
