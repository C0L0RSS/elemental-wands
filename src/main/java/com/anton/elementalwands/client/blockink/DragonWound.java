package com.anton.elementalwands.client.blockink;

import static com.anton.elementalwands.client.blockfire.BlockFireKit.*;
import static com.anton.elementalwands.client.blockink.SkyMesh.*;

import com.anton.elementalwands.client.IntroDragonPose;
import com.anton.elementalwands.client.IntroDragonPose.Wing;
import com.anton.elementalwands.end.EndIntroTrack;
import net.minecraft.util.math.Vec3d;

/** Ink left on the right wing by the sky's second swipe. The mark turns with the strut.
 * Shed drops keep the pose at release, even on a replay or a late join. */
final class DragonWound {
    private static final double[] CRACK = {.11, -.04, .16, -.12, -.14, .09, .03, -.15, .14, -.10};

    private DragonWound() {}

    static void draw(SkyMesh m, EndIntroTrack.Scene scene, double t, boolean detail) {
        int hit = scene.beat("wound"), fire = scene.beat("breath"), end = scene.beat("breath_end");
        if (!scene.full() || hit < 0 || t < hit || t >= end) return;
        double age = t - hit;
        double hold = 1 - smoothstep((t - fire) / (end - fire));
        if (hold < .01) return;
        double shock = 1 - smoothstep(age / 15);
        double beat = .5 + .5 * Math.cos(TAU * scene.value("wing", t));
        double strain = scene.value("d_right", t);
        double untilTurn = scene.beat("turn") - t;
        double charge = smoothstep((34 - untilTurn) / 11) * smoothstep((untilTurn - 8) / 8);
        double heat = clamp(.96 * shock + .66 * strain + .21 * beat + charge);
        Wing wing = IntroDragonPose.wing(scene, t);
        double release = age - SkyLash.HOLD;
        double wet = 1 - smoothstep((t - scene.beat("repel") - 24) / 26);
        double tear = smoothstep((release + 8) / 9) * (1 - .67 * smoothstep((release - 16) / 20)) * wet;
        if (release > 0 && release < 11) peel(m, wing, SkyLash.at(scene, t, 0).tip(), release);
        bind(m, wing, (.5 + .5 * smoothstep(age / 5)) * hold, heat, charge, tear);
        double spread = smoothstep(age / 22) * hold;
        if (spread > .01) {
            stain(m, wing, spread, heat, wet, release);
            creep(m, wing, spread, charge, (17 - untilTurn) / 12);
            drip(m, wing, spread, age);
        }
        if (age < 25) splash(m, scene, t, hit, detail);
        if (age > 4) shed(m, scene, t, hit + 4, hold, detail);
    }

    /** The last thread stretches between the departing arm and the wing. It parts at
     * the thinnest point and both ends spring back. A pale edge stays on the strut. */
    private static void peel(SkyMesh m, Wing wing, Vec3d tip, double age) {
        Vec3d mark = wing.place(-.21, 0, 0);
        double stretch = smoothstep(age / 6.5), snap = smoothstep((age - 6.5) / 4.5);
        double sag = 2.65 * smoothstep(age / 4) * (1 - snap);
        double width = (1 - snap) * (.5 - .17 * stretch);
        for (int side = -1; side <= 1; side += 2) {
            Vec3d last = side < 0 ? mark : tip;
            double start = width;
            for (int i = 1; i <= 4; i++) {
                double u = .5 + side * (.5 - .125 * i * (1 - snap));
                Vec3d next = mark.lerp(tip, u).add(0, -sag * 4 * u * (1 - u), 0);
                double neck = width * (1 - .2 * i * stretch);
                double pulse = smoothstep(1 - Math.abs(u - 1 + age / 7) * 2.4);
                m.link(last, next, UP, start, neck, mix(RIM, LILAC, pulse), mix(AMETHYST, 0xffe6ed, pulse));
                last = next;
                start = neck;
            }
        }
    }

    /** A wet fold wraps over the leading edge and underneath it. Both ends sink into the
     * square strut. The crooked raised seam shines hardest when the wing buckles. */
    private static void bind(SkyMesh m, Wing wing, double grip, double heat, double charge, double tear) {
        Joint a = joint(wing.place(-1.32 * grip, 0, 0), wing.up(), wing.back(), .22, .22);
        Joint b = joint(wing.place(-.77 * grip, 0, .06 * grip), wing.up(), wing.back(), .22 + .14 * grip, .22 + .18 * grip);
        Joint c = joint(wing.place(-.21 * grip, 0, 0), wing.up(), wing.back(), .22 + .26 * grip, .22 + .31 * grip);
        Joint d = joint(wing.place(.23 * grip, -.04 * grip, 0), wing.up(), wing.back(), .22 + .2 * grip, .22 + .2 * grip);
        Joint e = joint(wing.place(.65 * grip, 0, 0), wing.up(), wing.back(), .22, .22);
        m.join(a, b, TAR, PLUM);
        m.join(b, c, mix(INK, RIM, tear), mix(RIM, AMETHYST, tear));
        m.join(c, d, mix(PLUM, LILAC, tear), mix(mix(RIM, AMETHYST, .55 * heat), LILAC, tear));
        m.join(d, e, TAR, PLUM);
        Vec3d p = wing.place(-.4 * grip, .22 + .24 * grip, .24 * grip);
        Vec3d q = wing.place(-.25 * grip, .22 + .27 * grip, -.22 - .3 * grip);
        Vec3d r = wing.place(.07 * grip, .13 * grip, -.22 - .26 * grip);
        Vec3d s = wing.place(-.15 * grip, -.22 - .25 * grip, -.22 - .29 * grip);
        Vec3d v = wing.place(.16 * grip, -.22 - .24 * grip, .21 * grip);
        double gleam = Math.max(tear, charge);
        int light = mix(mix(AMETHYST, LILAC, heat), 0xffe6ed, gleam);
        int rim = mix(AMETHYST, LILAC, gleam);
        double split = grip * (1 + .52 * charge + 1.15 * tear);
        m.link(p, q, wing.out(), .035 * grip, .092 * grip, AMETHYST, light);
        m.link(q, r, wing.out(), .092 * split, .061 * split, mix(RIM, rim, gleam), light);
        m.link(r, s, wing.out(), .061 * split, .11 * split, rim, light);
        m.link(s, v, wing.out(), .11 * split, .019 * grip, mix(RIM, LILAC, tear), light);
    }

    /** As the dragon tries to lift, a bright front of ink forces its way in along the
     * leading edge. It reaches the shoulder five ticks before the dive, leaving tar behind. */
    private static void creep(SkyMesh m, Wing wing, double spread, double charge, double travel) {
        Vec3d front = wing.back().negate(), down = wing.up().negate();
        double reach = .52 + .48 * smoothstep(travel);
        Joint tar = null, gleam = null;
        int steps = CRACK.length - 1;
        for (int i = 0; i <= steps; i++) {
            double u = Math.min(reach, i / (double) steps);
            double y = i == 0 ? CRACK[0] : lerp(CRACK[i - 1], CRACK[i], 1 + steps * u - i);
            double pulse = smoothstep(1 - Math.abs(travel - u) / .42);
            double energy = Math.max(pulse, charge * smoothstep(1 - 2 * u));
            double depth = .24 + spread * .19 * smoothstep(1 - u * 2.8);
            Vec3d p = wing.place(-2.76 * u * spread, y * spread, -depth);
            double taper = .13 + .87 * smoothstep(6 * (reach - u));
            double r = spread * (taper * (.12 + .07 * rnd(i)) + .22 * pulse + .06 * energy);
            Joint next = joint(p, front, down, r, r * 1.15);
            Joint seam = joint(p.add(front.multiply(r)), front, down, r * .21, r * .32);
            if (tar != null) {
                m.join(tar, next, INK, mix(PLUM, AMETHYST, energy));
                m.join(gleam, seam, mix(RIM, LILAC, energy), mix(RIM, 0xffebed, energy));
            }
            tar = next;
            gleam = seam;
            if (u == reach) break;
        }
        m.face(tar.a(), tar.b(), tar.c(), tar.d(), TAR);
        m.face(gleam.a(), gleam.b(), gleam.c(), gleam.d(), AMETHYST);
    }

    /** Heavy drops pull away from the rim before the slipstream tears them loose. */
    private static void drip(SkyMesh m, Wing wing, double spread, double age) {
        for (int i = 0; i < 2; i++) {
            double stretch = spread * (.5 + .18 * Math.sin(.46 * age + 4 * i)) * (i == 0 ? 1 : .58);
            Vec3d start = wing.place((i == 0 ? -.61 : .24) * spread, -.23 - .1 * spread, -.12);
            Vec3d tip = start.add(wing.back().multiply(.76 * stretch)).add(0, -stretch, 0);
            double r = spread * (i == 0 ? .16 : .11);
            m.link(start, tip, wing.out(), r, .29 * r, TAR, PLUM);
            m.drop(tip, tip.subtract(start).normalize(), .51 * r, INK, RIM);
        }
    }

    /** Three uneven runs of tar on the membrane. The ridges straddle the thin skin so
     * they read from below as well as during the close pass above the injured wing. */
    private static void stain(SkyMesh m, Wing wing, double spread, double heat, double wet, double release) {
        for (int i = 0; i < 3; i++) {
            double reach = spread * (i == 0 ? 1.67 : i == 1 ? 2.81 : 1.04);
            double x = (i - 1) * .52 - .31;
            double run = (release - 5 - 4 * i) / (i == 1 ? 16 : 10);
            Joint last = null;
            for (int j = 0; j <= 5; j++) {
                double u = j / 5.;
                double shift = (i - 1) * .19 * u + .24 * (rnd(i * 5.6 + j) - .5);
                Vec3d p = wing.place((x + shift) * spread, 0, .15 + reach * u);
                double width = spread * (i == 1 ? .39 : .27) * (1 - .88 * u);
                double depth = spread * (.14 - .10 * u);
                Joint next = joint(p, wing.out(), wing.up(), width, depth);
                if (last != null) {
                    // A cold reflection runs down the three streaks as they open out under the wing.
                    double front = smoothstep(1 - Math.abs(run - u) / .49);
                    double gloss = wet * smoothstep((run - u + .35) / .6);
                    int ink = mix(j == 2 ? PLUM : INK, i == 1 ? AMETHYST : RIM, gloss);
                    int edge = mix(RIM, AMETHYST, Math.max(heat, gloss));
                    m.join(last, next, mix(ink, LILAC, front), mix(edge, 0xffe6ed, front));
                }
                last = next;
            }
            m.face(last.a(), last.b(), last.c(), last.d(), RIM);
        }
    }

    /** The leading spatters kick out while the arm is still in contact. The rest pull
     * free of the banking wing a few ticks later and arc back down toward the stone. */
    private static void splash(SkyMesh m, EndIntroTrack.Scene scene, double t, int hit, boolean detail) {
        int count = detail ? 26 : 14;
        for (int i = 0; i < count; i++) {
            double born = hit + (i < 8 ? 0 : 3.4 * rnd(i));
            double age = t - born, u = age / (11 + 10 * rnd(i * 1.7));
            if (u < 0 || u >= 1) continue;
            Vec3d out = sphereDir(i * 11 % count, count).add(-.18, -.28, .09);
            Vec3d origin = IntroDragonPose.wound(scene, born);
            double reach = (3.2 + 3.7 * rnd(i * 4.3)) * u * (2 - u);
            Vec3d p = origin.add(out.multiply(.7 + reach)).add(0, -.014 * age * age, 0);
            if (p.y <= 0) continue;
            double w = (.21 + .27 * rnd(i * 3.1)) * (1 - u);
            Vec3d dir = out.add(0, -.039 * age, 0).normalize();
            double flash = i % 3 == 0 ? 1 - smoothstep(age / 5) : 0;
            int edge = mix(i % 3 == 0 ? LILAC : AMETHYST, PLUM, u);
            m.drop(p, dir, w, mix(TAR, LILAC, flash), mix(edge, 0xffe6ed, flash));
        }
    }

    private static void shed(SkyMesh m, EndIntroTrack.Scene scene, double t, int start, double hold, boolean detail) {
        Vec3d now = IntroDragonPose.wound(scene, t);
        int last = (int) ((t - start) / 2);
        for (int i = last; i >= Math.max(0, last - 12); i--) {
            if (!detail && i % 2 == 1) continue;
            double born = start + i * 2 + .9 * rnd(i * 5.7);
            double age = t - born, u = age / (15 + 9 * rnd(i * .73));
            if (u <= 0 || u >= 1) continue;
            Wing wing = IntroDragonPose.wing(scene, born);
            Vec3d root = wing.place(.57 * rnd(i) - .59, -.33, .36);
            Vec3d velocity = scene.point("dragon", born + 1).subtract(scene.point("dragon", born));
            Vec3d drift = velocity.multiply(.28).add(wing.out().multiply(.31 * (rnd(i * 1.19) - .5)));
            Vec3d p = root.add(drift.multiply(7 * (1 - Math.exp(-age / 7)))).add(0, -.013 * age * age, 0);
            double size = hold * smoothstep(age / 1.5) * (1 - smoothstep(u));
            Vec3d trail = p.subtract(now).normalize();
            if (p.y > 0) m.drop(p, trail, (.19 + .26 * rnd(i * 2.21)) * size, TAR, mix(RIM, PLUM, u));
            if (!detail) continue;
            Vec3d glint = p.add(wing.out().multiply(.8 * u)).add(0, .14 * age, 0);
            if (glint.y > 0) m.drop(glint, trail, .135 * size, AMETHYST, mix(LILAC, PLUM, u));
        }
    }
}
