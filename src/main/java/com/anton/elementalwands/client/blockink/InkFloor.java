package com.anton.elementalwands.client.blockink;

import static com.anton.elementalwands.client.blockfire.BlockFireKit.*;
import static com.anton.elementalwands.client.blockink.SkyMesh.*;

import net.minecraft.util.math.Vec3d;

/** Combat ink uses the pour's radial texture and wet lip. Keep the surface low and its edge at the spell's reach. */
final class InkFloor {
    private InkFloor() {}

    /** A single splash can scatter hundreds of chips. Six facets carry the pour's grain and one wet edge. */
    record Spot(Vec3d centre, double angle, double length, double width, double fresh) implements InkFrame.Surface {
        @Override public void emit(SkyMesh m) {
            Vec3d front = new Vec3d(Math.cos(angle), 0, Math.sin(angle));
            Vec3d side = new Vec3d(-front.z, 0, front.x).multiply(width);
            Vec3d high = centre.add(0, Math.min(.045, width * .24) * (.4 + .6 * fresh), 0);
            Vec3d a = centre.add(front.multiply(length));
            Vec3d prev = a;
            for (int i = 1; i <= 6; i++) {
                double v = i / 6., u = (i - 1) / 6.;
                Vec3d p = i == 6 ? a : centre.add(front.multiply(length * Math.cos(v * TAU)))
                        .add(side.multiply(Math.sin(v * TAU) * (i == 2 || i == 5 ? .82 : 1.14)));
                int colour = i == 1 ? 0xffffff : 0xc9bede;
                m.skin(high, u, .13, colour);
                m.skin(high, v, .13, colour);
                m.skin(p, v, .94, colour);
                m.skin(prev, u, .94, colour);
                if (i == 1 && fresh > .05) {
                    m.face(prev, prev.lerp(high, .14 * fresh).add(0, .004, 0),
                            p.lerp(high, .26 * fresh).add(0, .004, 0), p, mix(RIM, AMETHYST, fresh));
                }
                prev = p;
            }
        }
    }

    /** A thin dark skirt down to the floor. Short facets catch the light where the current breaks. */
    private static void edge(SkyMesh m, Vec3d a, Vec3d b, double floor, double phase, double scale) {
        m.face(a, b, new Vec3d(b.x, floor, b.z), new Vec3d(a.x, floor, a.z), INK);
        double shine = Math.max(0, Math.sin(phase));
        if (shine < .25) return;
        double width = scale * (.006 + .014 * shine);
        m.link(a, b, UP, width, width * .7, PLUM, mix(RIM, AMETHYST, shine * shine));
    }

    /** Shallow rings spiral outwards. Share the vertices between rings, even where the lip curls. */
    record Pool(Vec3d centre, double radius, double time, boolean detail) implements InkFrame.Surface {
        @Override public void emit(SkyMesh m) {
            int sides = detail ? 32 : 18, rings = detail ? 6 : 4;
            double scale = Math.min(1, radius);
            Vec3d[] last = new Vec3d[sides + 1];
            for (int ring = 0; ring <= rings; ring++) {
                double u = ring / (double) rings, v = .06 + .84 * u;
                double wave = .5 + .5 * Math.cos(11 * u - time * 5);
                int colour = mix(0x9081ae, 0xffffff, .22 + .58 * wave);
                Vec3d prev = null, inner = null;
                for (int i = 0; i <= sides; i++) {
                    double s = i / (double) sides, a = TAU * s + .62 * u - time * .44;
                    double curl = .035 * Math.sin(4 * a + time * 1.6) + .02 * Math.sin(7 * a - time);
                    double r = radius * u * (1 + u * curl);
                    double h = .006 + scale * (.016 + .029 * wave + (ring == rings ? .013 : 0));
                    Vec3d p = centre.add(Math.cos(a) * r, h, Math.sin(a) * r);
                    if (ring > 0 && i > 0) {
                        double left = (i - 1.) / sides, inside = v - .84 / rings;
                        m.skin(inner, left, inside, colour);
                        m.skin(last[i], s, inside, colour);
                        m.skin(p, s, v, colour);
                        m.skin(prev, left, v, colour);
                        if (ring == rings) edge(m, prev, p, centre.y, 5 * a + time * 3.5 + curl * 12, scale);
                    }
                    inner = last[i];
                    last[i] = prev = p;
                }
            }
        }
    }

    /** Unroll the same sheet along the dash. Wrap the circumferential UV every twelve blocks. */
    record Wake(Vec3d from, Vec3d dir, Vec3d side, double reached, double half, double fade, double time)
            implements InkFrame.Surface {
        @Override public void emit(SkyMesh m) {
            Vec3d left = null, right = null;
            int n = (int) Math.ceil(reached * 2);
            for (int i = 0; i <= n; i++) {
                double along = Math.min(i * .5, reached);
                double phase = 2.2 * along - 4 * time;
                Vec3d mid = from.add(dir.multiply(along)).add(0, .014 + fade * (.032 + .014 * Math.cos(phase)), 0);
                Vec3d a = mid.subtract(side.multiply(half * fade * (.96 + .04 * Math.sin(phase))));
                Vec3d b = mid.add(side.multiply(half * fade * (.96 + .04 * Math.cos(phase))));
                if (i > 0) {
                    double u = (i - 1) % 24 / 24., next = u + (along - (i - 1) * .5) / 12;
                    int colour = mix(0x9081ae, 0xffffff, .54 + .28 * Math.cos(phase));
                    m.skin(left, u, .08, colour);
                    m.skin(right, u, .92, colour);
                    m.skin(b, next, .92, colour);
                    m.skin(a, next, .08, colour);
                    edge(m, left, a, from.y + .006, phase, fade);
                    edge(m, right, b, from.y + .006, phase + 2.4, fade);
                }
                left = a;
                right = b;
            }
        }
    }
}
