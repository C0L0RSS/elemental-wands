package com.anton.elementalwands.client.blockink;

import static com.anton.elementalwands.client.blockfire.BlockFireKit.smoothstep;
import static com.anton.elementalwands.client.blockink.SkyMesh.*;

import net.minecraft.util.math.Vec3d;

/**
 * One square, articulated limb of the same material as the sky. Four raised scales break up the
 * silhouette. The much smaller steps under the scales share corners all the way through a bend.
 * All points are camera-relative by the time extraction hands this to the draw pass.
 */
final class TendrilSkin implements InkFrame.Surface {
    record Glint(Vec3d point, int colour, double strength) {}
    private static final double[] SIDE = {0, .707, 1, .707, 0, -.707, -1, -.707};
    private static final double[] UPWARD = {-1, -.707, 0, .707, 1, .707, 0, -.707};
    private final Glint glow;
    private final Vec3d[] points = new Vec3d[TendrilFx.LINKS + 1];
    private final double[] radii = new double[points.length], power = new double[points.length];
    private final Vec3d out, front;
    private final double roll;

    TendrilSkin(InkFrame f, TendrilFx.Frame frame, double width, double roll, Glint light) {
        out = frame.out();
        front = frame.fwd();
        this.roll = roll;
        glow = light == null || light.strength < .005 ? null
                : new Glint(light.point.subtract(f.camera()), light.colour, light.strength);
        set(f, 0, frame.wound(), width, 0);
    }

    void set(InkFrame f, int index, Vec3d position, double width, double charge) {
        Vec3d at = position.subtract(f.camera());
        points[index] = at;
        double lens = f.ink().lens ? smoothstep((at.length() - .16) / .64) : 1;
        radii[index] = width * .5 * lens;
        power[index] = charge;
    }

    /** Carry a square's first axis around the bend by the minimum rotation. A vertical shot never swaps faces. */
    static Vec3d transport(Vec3d side, Vec3d before, Vec3d after) {
        double dot = 1 + before.dotProduct(after);
        if (dot < 1e-6) return side.subtract(after.multiply(side.dotProduct(after))).normalize();
        return side.subtract(before.add(after).multiply(side.dotProduct(after) / dot)).normalize();
    }

    @Override public void emit(SkyMesh mesh) {
        Vec3d axis = out, side = front.multiply(Math.cos(roll)).add(front.crossProduct(out).multiply(Math.sin(roll)));
        Vec3d[] last = null;
        for (int i = 0; i < points.length; i++) {
            Vec3d at = points[i];
            // Bisect directions, not distances. A short link shares a flat end with a much longer one.
            Vec3d in = i == 0 ? Vec3d.ZERO : at.subtract(points[i - 1]).normalize();
            Vec3d next = i == points.length - 1 ? Vec3d.ZERO : points[i + 1].subtract(at).normalize();
            Vec3d bend = in.add(next);
            if (bend.lengthSquared() > .001) {
                Vec3d tangent = bend.normalize();
                side = transport(side, axis, tangent);
                axis = tangent;
            }
            // side × up must point down the limb. The cutout layer darkens a back-facing bevel.
            Vec3d up = axis.crossProduct(side);
            double light = power[i], radius = radii[i];
            Joint ring = joint(at, side, up, radius, radius);
            Vec3d[] corners = bevel(ring);
            if (last != null && (radius > .002 || radii[i - 1] > .002)) {
                boolean point = i >= points.length - 2;
                int rim = mix(0x9e8caf, 0xf5e8ff, light * light);
                int edge = mix(0x342642, 0x725285, .14 + .76 * light);
                int top = mix(INK, RIM, i % 4 == 1 ? .66 : .38);
                Vec3d ray = glow == null ? Vec3d.ZERO : glow.point.subtract(at);
                double d = ray.length();
                double reflection = glow == null ? 0 : glow.strength * smoothstep((4.5 - d) / 3.4);
                double across = ray.dotProduct(side) / Math.max(.14, d);
                double above = ray.dotProduct(up) / Math.max(.14, d);
                for (int facet = 0; facet < 8; facet++) {
                    int paint = switch (facet) {
                        case 0 -> top;
                        case 2 -> point ? mix(edge, LILAC, light * light) : edge;
                        case 4 -> TAR;
                        case 6 -> INK;
                        case 1, 5 -> mix(0x80698e, LILAC, light);
                        default -> rim;
                    };
                    if (reflection > 0) {
                        double hit = Math.max(0, across * SIDE[facet] + above * UPWARD[facet]);
                        double amount = (facet & 1) == 1 ? .28 + .70 * hit : .04 + .47 * hit;
                        paint = mix(paint, glow.colour, amount * reflection);
                    }
                    int j = (facet + 1) % 8;
                    mesh.face(last[facet], last[j], corners[j], corners[facet], paint);
                }
                if (i % 4 == 0 && i < points.length - 1 && radius > .01) {
                    scale(mesh, at, axis, side, up, radius, light, i);
                }
            }
            last = corners;
        }
        if (last != null && radii[points.length - 1] > .002) {
            for (int i = 1; i < 7; i += 2) mesh.face(last[0], last[i], last[i + 1], last[i + 2], RIM);
        }
    }

    // Narrow bevels pick up the sky light from either side. Against the End a black face can vanish entirely.
    private static Vec3d[] bevel(Joint q) {
        double b = .185;
        return new Vec3d[] {q.a().lerp(q.b(), b), q.b().lerp(q.a(), b), q.b().lerp(q.c(), b), q.c().lerp(q.b(), b),
                q.c().lerp(q.d(), b), q.d().lerp(q.c(), b), q.d().lerp(q.a(), b), q.a().lerp(q.d(), b)};
    }

    /** Stepped scale, undercut at the wrist. A narrow wet edge catches the travelling charge. */
    private static void scale(SkyMesh mesh, Vec3d at, Vec3d axis, Vec3d side, Vec3d up,
                              double r, double light, int i) {
        double crest = r * (1.18 + .19 * light);
        Joint rear = joint(at.subtract(axis.multiply(r * 1.32)), side, up, r * .96, r * .96);
        Joint lip = joint(at, side, up, crest, crest);
        Joint point = joint(at.add(axis.multiply(r * .56)), side, up, r * .94, r * .94);
        mesh.join(rear, lip, INK, mix(PLUM, RIM, .34));
        // The sky's arms carry one bright facet on every other raised joint.
        double pulse = Math.max(light, i % 8 == 0 ? .54 : .08);
        mesh.join(lip, point, mix(RIM, LILAC, pulse), mix(AMETHYST, 0xf4e3ff, pulse));
        if (i < TendrilFx.LINKS / 2) return;
        // One swept-back, finely pointed spur on alternate edges, not an extra strand or a flat end pad.
        Vec3d flank = i % 8 == 0 ? side : up.negate();
        Vec3d spur = at.add(flank.multiply(r * .83)).subtract(axis.multiply(r * .86));
        mesh.link(spur, spur.add(flank.multiply(r * (1.05 + .54 * light))).subtract(axis.multiply(r * 1.82)),
                flank, r * .48, r * .035, TAR, mix(RIM, AMETHYST, light));
    }
}
