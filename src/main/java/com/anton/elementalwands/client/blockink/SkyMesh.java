package com.anton.elementalwands.client.blockink;

import static com.anton.elementalwands.client.blockfire.BlockFireKit.*;

import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;

/** One opaque draw for the sky, its limbs and the pour. Coordinates are relative to the arena,
 * as in the camera track. The ordinary entity layer gives us world depth and distance fog. */
final class SkyMesh {
    static final Identifier TEXTURE = Identifier.of("elementalwands", "textures/misc/first_wizard_sky.png");
    // The tar, plum and bright raised marks on Greed's hosts.
    static final int TAR = 0x110e1b, INK = 0x20192e, PLUM = 0x362547, RIM = 0x513264;
    static final int AMETHYST = 0x9153bd, LILAC = 0xd59dff;
    private static final float W = 1024, H = 416, TRIM = 32;

    private final VertexConsumer out;
    private final MatrixStack.Entry entry;
    private final Vec3d offset;

    SkyMesh(VertexConsumer out, MatrixStack.Entry entry, Vec3d offset) {
        this.out = out;
        this.entry = entry;
        this.offset = offset;
    }

    private void put(Vec3d p, float u, float v, int rgb) {
        out.vertex(entry, (float) (offset.x + p.x), (float) (offset.y + p.y), (float) (offset.z + p.z))
                .color(0xff000000 | rgb).texture(u, v).overlay(OverlayTexture.DEFAULT_UV)
                .light(LightmapTextureManager.MAX_LIGHT_COORDINATE).normal(entry, 0, 1, 0);
    }

    /** One sector of the continuous ink sheet. U wraps once. Leave the trim out of the radial span. */
    void skin(Vec3d p, double u, double radius, int rgb) {
        put(p, (float) u, (float) ((TRIM + .5 + (H - TRIM - 1) * radius) / H), rgb);
    }

    /** Use the small tile of neutral grain in the trim for close surfaces. */
    void face(Vec3d a, Vec3d b, Vec3d c, Vec3d d, int color) {
        put(a, 8/W, 8/H, color);
        put(b, 24/W, 8/H, color);
        put(c, 24/W, 24/H, color);
        put(d, 8/W, 24/H, color);
    }

    static int mix(int a, int b, double k) {
        int f = (int) (clamp(k) * 256);
        int rb = ((a & 0xff00ff) * (256 - f) + (b & 0xff00ff) * f) >>> 8;
        int g = ((a & 0xff00) * (256 - f) + (b & 0xff00) * f) >>> 8;
        return (rb & 0xff00ff) | (g & 0xff00);
    }

    /** A square joint. The next joint can reuse all four corners so even a tight bend stays sealed. */
    record Joint(Vec3d a, Vec3d b, Vec3d c, Vec3d d) {}

    static Joint joint(Vec3d p, Vec3d across, Vec3d normal, double w, double h) {
        Vec3d x = across.multiply(w), y = normal.multiply(h);
        return new Joint(p.subtract(x).subtract(y), p.add(x).subtract(y), p.add(x).add(y), p.subtract(x).add(y));
    }

    void join(Joint p, Joint q, int color, int edge) {
        face(p.a, p.b, q.b, q.a, color);
        face(p.b, p.c, q.c, q.b, edge);
        face(p.c, p.d, q.d, q.c, mix(color, edge, .35));
        face(p.d, p.a, q.a, q.d, mix(color, 0, .32));
    }

    /** A wet fleck in flight, tapering to a long tail and a short bright leading facet. */
    void drop(Vec3d p, Vec3d direction, double radius, int body, int edge) {
        if (radius < .001) return;
        Vec3d axis = Math.abs(direction.y) > .88 ? X : UP;
        link(p, p.subtract(direction.multiply(radius*2.65)), axis, radius, radius*.09, body, edge);
        link(p, p.add(direction.multiply(radius*.74)), axis, radius, radius*.48, edge, mix(body, edge, .57));
    }

    /** A closed link or a tapered growth. Widths are half-widths at either end. */
    void link(Vec3d a, Vec3d b, Vec3d across, double root, double tip, int color, int edge) {
        if (root < .001) return;
        Vec3d n = b.subtract(a).crossProduct(across).normalize();
        Vec3d lateral = n.crossProduct(b.subtract(a)).normalize();
        Joint p = joint(a, lateral, n, root, root), q = joint(b, lateral, n, tip, tip);
        join(p, q, color, edge);
        face(p.a, p.b, p.c, p.d, color);
        face(q.a, q.b, q.c, q.d, edge);
    }
}
