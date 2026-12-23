package com.anton.elementalwands.client.blockink;

import static com.anton.elementalwands.client.blockfire.BlockFireKit.*;

import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** One opaque draw for the sky, its limbs and the pour. Coordinates are relative to the arena,
 * as in the camera track. The ordinary entity layer gives us world depth and distance fog. */
final class SkyMesh {
    static final Identifier TEXTURE = Identifier.of("elementalwands", "textures/misc/first_wizard_sky.png");
    // The tar, plum and bright raised marks on Greed's hosts.
    static final int TAR = 0x110e1b, INK = 0x20192e, PLUM = 0x362547, RIM = 0x513264;
    static final int AMETHYST = 0x9153bd, LILAC = 0xd59dff;
    private static final float W = 1024, H = 416, TRIM = 32;

    private final VertexConsumer out;
    private final Matrix4f matrix;
    private final Cap from = new Cap(), to = new Cap();
    private final Vector3f normal;
    private final Vec3d offset;

    SkyMesh(VertexConsumer out, MatrixStack.Entry entry, Vec3d offset) {
        this.out = out;
        matrix = entry.getPositionMatrix();
        normal = entry.transformNormal(0, 1, 0, new Vector3f());
        this.offset = offset;
    }

    private Vector3f project(Vec3d p, Vector3f target) {
        return project(p.x, p.y, p.z, target);
    }

    Vector3f project(double x, double y, double z, Vector3f target) {
        return matrix.transformPosition((float) (offset.x + x), (float) (offset.y + y), (float) (offset.z + z), target);
    }

    private void put(Vector3f point, float u, float v, int rgb) {
        out.vertex(point.x, point.y, point.z, 0xff000000 | rgb, u, v, OverlayTexture.DEFAULT_UV,
                LightmapTextureManager.MAX_LIGHT_COORDINATE, normal.x, normal.y, normal.z);
    }

    /** One sector of the continuous ink sheet. U wraps once. Leave the trim out of the radial span. */
    void skin(Vec3d p, double u, double radius, int rgb) {
        skin(project(p, from.a), u, radius, rgb);
    }

    void skin(Vector3f p, double u, double radius, int rgb) {
        put(p, (float) u, (float) ((TRIM + .5 + (H - TRIM - 1) * radius) / H), rgb);
    }

    /** Use the small tile of neutral grain in the trim for close surfaces. */
    void face(Vec3d a, Vec3d b, Vec3d c, Vec3d d, int color) {
        face(project(a, from.a), project(b, from.b), project(c, from.c), project(d, from.d), color);
    }

    private void face(Vector3f a, Vector3f b, Vector3f c, Vector3f d, int color) {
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
        Vec3d left = p.subtract(x), right = p.add(x);
        return new Joint(left.subtract(y), right.subtract(y), right.add(y), left.add(y));
    }

    void join(Joint p, Joint q, int color, int edge) {
        from.set(p);
        to.set(q);
        sides(color, edge);
    }

    // A corner feeds two side faces and sometimes a cap. Transform it once per link.
    private final class Cap {
        final Vector3f a = new Vector3f(), b = new Vector3f(), c = new Vector3f(), d = new Vector3f();

        void set(Joint joint) {
            project(joint.a, a);
            project(joint.b, b);
            project(joint.c, c);
            project(joint.d, d);
        }
    }

    private void sides(int color, int edge) {
        face(from.a, from.b, to.b, to.a, color);
        face(from.b, from.c, to.c, to.b, edge);
        face(from.c, from.d, to.d, to.c, mix(color, edge, .35));
        face(from.d, from.a, to.a, to.d, mix(color, 0, .32));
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
        Vec3d span = b.subtract(a);
        Vec3d n = span.crossProduct(across).normalize();
        Vec3d lateral = n.crossProduct(span).normalize();
        join(joint(a, lateral, n, root, root), joint(b, lateral, n, tip, tip), color, edge);
        face(from.a, from.b, from.c, from.d, color);
        face(to.a, to.b, to.c, to.d, edge);
    }
}
