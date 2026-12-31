package com.anton.elementalwands.client.blockink;

import static com.anton.elementalwands.client.blockfire.BlockFireKit.*;
import static com.anton.elementalwands.client.blockink.SkyMesh.*;

import net.minecraft.util.math.Vec3d;

/** Three pours meet the ground, knit a player together and finally pull the wand into its grip. */
record SkyPour(Vec3d centre, Vec3d feet, int hand, double drape, double top, double formed,
               double time, double sinceTouch, boolean detail, boolean slim) {
    SkyPour(Vec3d centre, Vec3d feet, int hand, double drape, double top, double formed,
            double time, double sinceTouch, boolean detail) {
        this(centre, feet, hand, drape, top, formed, time, sinceTouch, detail, false);
    }

    void draw(SkyMesh m) {
        CopyBirth birth = new CopyBirth(sinceTouch, hand, slim);
        if (sinceTouch >= 0) pool(m, birth);
        // Screen left, right, then the central cleft, in the order the folds overhead come down.
        for (int i = 0; i < 3; i++) strand(m, birth, i, i == 2 ? 0 : 2 * i - 1);
    }

    /** Touch the wet edge of each emerging part. Follow the rear of the boots and the outside of
     * the sleeves so the skin stays readable. The central strand runs over the crown to the palm. */
    private Vec3d tip(CopyBirth b, int side) {
        int foot = side == 0 ? hand : side;
        CopyBirth.Part leg = b.leg(foot);
        Vec3d sole = leg.point(0, 12 * (1 - leg.grown()), .82);
        if (side == 0) sole = new Vec3d(0, sole.y, -.08);
        double start = foot == hand ? 0 : 8;
        Vec3d contact = v(0, .026, 0).lerp(sole, b.from(start + 2, start + 13));
        CopyBirth.Part body = b.body();
        Vec3d chest = body.point(2.65 * side, 12 * (1 - body.grown()), 1.27);
        Vec3d p = contact.lerp(chest, b.from(86, 101));
        if (side != 0) {
            CopyBirth.Part arm = b.arm(side);
            Vec3d cuff = arm.point(side * ((slim ? .5 : 1) + (slim ? 1.38 : 1.85) * arm.grown()),
                    -1.85 + 11.5 * arm.grown(), .58);
            return feet.add(p.lerp(cuff, b.from(147, 166)));
        }
        CopyBirth.Part head = b.head();
        p = p.lerp(head.point(0, -8.42 * b.crown(), 1), b.from(184, 202));
        double take = b.from(246, 285);
        double arc = Math.sin(Math.PI * take);
        return feet.add(p.lerp(b.grip(), take)).add(hand * .39 * arc, .11 * arc, -.14 * arc);
    }

    private void strand(SkyMesh m, CopyBirth b, int i, int side) {
        double draining = side == 0 ? 1 : 1 - (side == hand ? b.from(216, 241) : b.from(196, 218));
        if (draining < .002) return;
        Vec3d end = tip(b, side);
        Vec3d start = centre.lerp(end, top);
        double span = (start.y - end.y) * drape;
        if (span < .004) return;

        double strength = draining * smoothstep(span / .48);
        double fan = b.from(134 + 8 * i, 174 + 8 * i);
        double sweep = side == 0 ? b.from(192, 216) - b.from(273, 292) : 0;
        double catchWand = side == 0 ? b.from(263, 285) : 0;
        double turns = lerp(.78, 7.7, smoothstep(span / 3));
        double tension = 1 - smoothstep((top - .34) / .66);
        double twist = sinceTouch * .057;
        double phase = i * TAU / 3;
        int steps = span < 1 ? 18 : 64;
        Joint last = null;
        Vec3d prev = null;
        double prevV = 0;
        for (int j = 0; j <= steps; j++) {
            // Spend more samples near the contact, especially while the throat is still 30 blocks up.
            double f = j / (double) steps;
            double u = f * (1.84 - .84 * f);
            double h = (1 - u) * span;
            double t = lerp(top, 1, u);
            double turn = phase + turns * u - twist;
            double co = Math.cos(turn), si = Math.sin(turn);
            double surge = b.beat(CopyBirth.plunge(i) + 13 * u, 6.5);
            double pulse = Math.pow(.5 + .5 * Math.cos(19 * u - 6 * time + phase), 5);
            double arch = Math.sin(Math.PI * u);
            double spread = smoothstep(4 * t) * smoothstep(span / 7);
            double radius = (4.2 * (1 - u) * (1 - u) + 1.74 * arch) * spread;
            double x = lerp(co * radius, side * 2.66 * arch, fan);
            double z = lerp(si * radius * .72, -.85 * arch, fan);
            // Each pulse throws one loop out of the braid and runs down into the body.
            x += surge * arch * (side == 0 ? Math.sin(u * TAU) : side) * 3.5;
            z += surge * arch * (side == 0 ? 2.8 : -.61);
            double near = (1 - Math.exp(-h * 2)) * Math.exp(-h * .43);
            x += near * lerp(.29 * co, side * .73 + .13 * co, fan);
            z -= near * (.42 + .25 * si);
            // Draw the last thread clear of the eyes. A single crooked loop straightens under tension.
            x = lerp(x, tension * hand * (.83 * arch + .23 * Math.sin(2.16 * h - .13 * sinceTouch) * near), catchWand);
            z = lerp(z, tension * (.18 * arch + .12 * near * Math.cos(2.7 * h - .16 * sinceTouch)), catchWand);
            // Sweep in below the forming nameplate, then slide over the wand shoulder.
            if (sweep > 0) {
                double bend = sweep * (1 - Math.exp(-6.2 * h)) * (1 - smoothstep((h - 2.2) / 5.2));
                x += hand * bend * (1.97 + .21 * Math.sin(.095 * sinceTouch - h * 1.12));
                z += hand * bend * .23;
            }
            // Swing around the front of the wrist before disappearing into the wood.
            double cuff = catchWand * smoothstep(h / .115) * (1 - smoothstep((h - .22) / .51));
            double hook = 4.95 * h + .21 * (sinceTouch - 289);
            x = lerp(x, hand * (.136 + .107 * Math.sin(hook)), cuff);
            z = lerp(z, .184 + .062 * Math.cos(hook), cuff);
            Vec3d p = start.lerp(end, u * drape).add(x * strength, 0, z * strength);
            double cap = top * Math.exp(-u * 11);
            double width = strength * (.055 + .87 * (1 - t) * (1 - t) + .046 * cap)
                    * (1 + .31 * pulse + 1.6 * surge) * (1 - .37 * fan);
            Vec3d tangent = prev == null ? UP.multiply(-1) : p.subtract(prev).normalize();
            // Shortest rotation from straight down onto the tangent. The descending ribbon
            // can curl almost horizontally at the wrist without flipping a square joint.
            double tilt = tangent.x * co + tangent.z * si;
            double k = tilt / (1 - tangent.y);
            Vec3d across = v(co - tangent.x * k, tilt, si - tangent.z * k);
            Vec3d normal = tangent.crossProduct(across);
            Joint next = joint(p, across, normal, width * 1.39, width);
            double v = .073 + .81 * u;
            if (last == null) {
                m.face(next.a(), next.b(), next.c(), next.d(), TAR);
                if (top > 0) m.drop(p, tangent.multiply(-1), width * top * .73, INK, RIM);
            } else {
                grain(m, last, next, .31 * i, prevV, v, pulse, surge);
            }
            if (j == steps) m.face(next.a(), next.b(), next.c(), next.d(), PLUM);
            prev = p;
            prevV = v;
            last = next;
        }
        if (catchWand > 0) catchBead(m, b, end, catchWand);
    }

    private static void grain(SkyMesh m, Joint a, Joint b, double u, double y0, double y1, double pulse, double surge) {
        int tint = mix(0xa79cb8, 0xffffff, .6 * pulse + .81 * surge);
        // Catch just the two opposing edges as each fold races through the dark braid.
        double glint = surge * surge * surge * surge;
        streak(m, a.a(), a.b(), b.a(), b.b(), u, y0, y1, tint, glint);
        m.face(a.b(), a.c(), b.c(), b.b(), mix(PLUM, LILAC, .67 * surge + .31 * pulse));
        streak(m, a.c(), a.d(), b.c(), b.d(), u + .035, y0, y1, tint, glint);
        m.face(a.d(), a.a(), b.a(), b.d(), mix(TAR, RIM, .58 * pulse + surge));
    }

    private static void streak(SkyMesh m, Vec3d a, Vec3d b, Vec3d c, Vec3d d, double u, double y0, double y1,
                               int tint, double glint) {
        double line = .11 * glint;
        if (line > .001) {
            Vec3d left = a.lerp(b, line), right = c.lerp(d, line);
            m.face(a, left, right, c, mix(RIM, LILAC, glint));
            a = left;
            c = right;
        }
        m.skin(a, u + .035 * line, y0, tint);
        m.skin(b, u + .035, y0, tint);
        m.skin(d, u + .035, y1, tint);
        m.skin(c, u + .035 * line, y1, tint);
    }

    /** The free end collapses into a last knot. It winds in the same direction on either hand. */
    private void catchBead(SkyMesh m, CopyBirth b, Vec3d end, double caught) {
        double wind = caught * (1 - b.from(307, 315));
        // A bead of the same ink runs out with the rising crystal. Shed it on the wrist flick.
        if (b.age() > 296 && b.age() < 308) {
            Vec3d direction = b.wandDirection();
            Vec3d at = end.add(direction.multiply(.786 * b.wandLength()));
            double w = .067 * (1 - b.from(303, 308));
            m.link(end, at, X, w * .63, w, TAR, RIM);
            m.drop(at, direction, w * 1.11, PLUM, AMETHYST);
        }
        for (int i = 0; i < (detail ? 9 : 4); i++) {
            double u = fract(sinceTouch * .064 + .618 * i);
            double angle = hand * (i * 2.4 + 2.7 * u);
            double r = (.14 + .065 * (1 - u)) * wind;
            Vec3d at = end.add(Math.cos(angle) * r, (1 - u) * .22 * wind, Math.sin(angle) * r);
            Vec3d dir = v(-hand * Math.sin(angle), -1.1, hand * Math.cos(angle)).normalize();
            m.drop(at, dir, .025 * wind * Math.sin(Math.PI * u), PLUM, i % 3 == 0 ? LILAC : RIM);
        }
    }

    /** A pressure wave runs out from the impact. The surface hollows at each sole, then rings
     * twice as the copy takes its weight. Keep the same dark sky material all the way to the lip. */
    private void pool(SkyMesh m, CopyBirth b) {
        double age = sinceTouch / 20;
        double swell = b.from(0, 7) * (1 + .23 * Math.sin(age * 9) * Math.exp(-age * 1.45));
        double scale = swell * (1 - b.from(217, 272));
        if (scale < .001) return;
        double radius = (1.62 - .81 * formed) * scale;
        int sides = 72;
        Vec3d[] last = new Vec3d[sides + 1];
        double prevV = 0;
        for (int ring = 0; ring <= 13; ring++) {
            double u = Math.min(1, ring / 12.);
            double v = .065 + .84 * u;
            double wave = .5 + .5 * Math.cos(16 * u + age * 5.5);
            double push = b.beat(3 + u * 11, 6) * .082
                    + (b.beat(41 + u * 13, 4) + b.beat(49 + u * 13, 4)) * .064;
            Vec3d prev = null, inner = null;
            for (int i = 0; i <= sides; i++) {
                double s = i / (double) sides, a = s * TAU + .73 * u - age * .55;
                double curl = .12 * Math.sin(4*a + age*1.6) + .07 * Math.sin(7*a - age*.73) + .045 * Math.cos(13*a + age);
                double r = radius * u * (1 + u * curl);
                double rim = Math.pow(u, 9);
                double height = .013 + .042 * wave * u * u + push * (1 - .5 * u)
                        + rim * (.018 + .011 * Math.sin(6 * a + age * 4));
                Vec3d p = feet.add(r * Math.cos(a), .007 + (ring == 13 ? 0 : scale * height), .85 * r * Math.sin(a));
                if (ring > 0 && i > 0) {
                    if (ring == 13) m.face(inner, last[i], p, prev, INK);
                    else {
                        int col = mix(0x8676a9, 0xffffff, .29 + .49 * wave + .23 * rim + 3.2 * push);
                        m.skin(inner, (i - 1.) / sides, prevV, col);
                        m.skin(last[i], s, prevV, col);
                        m.skin(p, s, v, col);
                        m.skin(prev, (i - 1.) / sides, v, col);
                    }
                    if (ring == 12) {
                        double shine = Math.pow(.5 + .5 * Math.sin(5 * a + age * 3.5 + curl * 8), 3);
                        m.link(prev, p, UP, scale * (.011 + .024 * shine), scale * (.012 + .021 * shine),
                                RIM, mix(PLUM, LILAC, shine));
                    }
                }
                inner = last[i];
                last[i] = prev = p;
            }
            prevV = v;
        }
        double coat = scale * (1 - b.from(118, 170));
        if (coat > .001) rivulets(m, b, radius, coat);
    }

    /** Narrow threads reverse the flow and draw the pool up the legs. */
    private void rivulets(SkyMesh m, CopyBirth b, double radius, double coat) {
        double age = sinceTouch / 20;
        for (int i = 0; i < 3; i++) {
            Vec3d goal = tip(b, i == 2 ? 0 : 2 * i - 1);
            Joint last = null;
            double phase = i * TAU / 3 + age * 1.52;
            for (int j = 0; j <= 26; j++) {
                double u = j / 26., a = phase + 2.37 * u;
                double r = lerp(radius * .84, .34, smoothstep(u * 1.6));
                double lift = smoothstep((u - .24) / .76);
                double y = lerp(.046, goal.y - feet.y, lift);
                Vec3d p = feet.add(r * Math.cos(a), y, r * .78 * Math.sin(a)).lerp(goal, smoothstep((u - .71) / .29));
                double w = coat * (.011 + .018 * Math.sin(u * Math.PI));
                Vec3d edge = v(Math.cos(a), 0, Math.sin(a));
                Joint next = joint(p, edge, UP.lerp(edge.crossProduct(UP), lift).normalize(), w * 1.5, w);
                if (last != null) m.join(last, next, TAR, mix(RIM, AMETHYST, .51 * u));
                last = next;
            }
        }
        for (int i = 0; i < (detail ? 28 : 12); i++) {
            double u = fract(age * (.7 + .44 * rnd(i * 8.32)) + rnd(i * 5.62));
            double a = i * 2.4 + .54 * age + .88 * u;
            double r = .28 + u * radius * (.24 + .66 * rnd(i * 3.7));
            double lift = .53 + 1.13 * rnd(i * 7.1) + 1.68 * b.beat(8, 11) + .77 * (b.beat(44, 7) + b.beat(52, 7));
            Vec3d p = feet.add(Math.cos(a) * r, .043 + u * (1 - u) * lift, Math.sin(a) * r * .85);
            double w = (.015 + .031 * rnd(i * 1.77)) * Math.sin(Math.PI * u) * coat;
            m.drop(p, v(Math.cos(a), (1 - 2 * u) * lift, Math.sin(a)).normalize(), w,
                    i % 2 == 0 ? INK : TAR, i % 4 == 0 ? LILAC : AMETHYST);
        }
    }
}
