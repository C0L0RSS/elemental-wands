package com.anton.elementalwands.client.blockink;

import static com.anton.elementalwands.client.blockfire.BlockFireKit.*;
import static com.anton.elementalwands.client.blockink.SkyMesh.*;

import com.anton.elementalwands.client.IntroDragonPose;
import com.anton.elementalwands.end.EndIntroTrack;
import net.minecraft.util.math.Vec3d;

/** The dragon's fire, the sky's answer and the pieces it eats. All motion is sampled from the
 * scene clock, including the trails, so a cut, pause or late start doesn't restart a particle. */
final class StolenBreath {
    static final int BERRY = 0x872c87, FLAME = 0xcd4bc5, HOT = 0xff95e3, CORE = 0xffe6fb;
    static final int PULSE_TICKS = 10;

    private StolenBreath() {}

    static void draw(SkyMesh m, EndIntroTrack track, EndIntroTrack.Scene scene, double t, boolean detail) {
        double travel = scene.beat("bloom") - scene.beat("breath");
        if (t > scene.beat("breath") - 10 && t < scene.beat("breath_end") + travel) {
            double lift = GreedSkyMotion.impactLift(t - scene.beat("bloom"));
            breathe(m, scene, track.bloom().add(0, lift, 0), t, travel, detail);
        }
        double back = scene.value("back", t), remains = scene.value("remains", t);
        if (back <= 0 && (remains <= 0 || remains >= 1)) return;
        Vec3d chest = scene.point("target", t);
        if (chest == null) return;
        if (back > 0) strike(m, scene, track.bloom(), chest, t, back, detail);
        double age = t - scene.beat("burst");
        if (age > -6 && age < 9) splinter(m, chest, track.bloom(), age);
        if (remains > 0 && remains < 1) scatter(m, chest, track.bloom(), remains, age, detail);
    }

    private static Vec3d radial(Vec3d[] b, double angle) {
        return b[0].multiply(Math.cos(angle)).add(b[2].multiply(Math.sin(angle)));
    }

    /** Close the root once, then share corners all the way to the pointed tip. */
    private static void extend(SkyMesh m, Joint[] last, int index, Joint next, int body, int edge) {
        if (last[index] == null) m.face(next.a(), next.d(), next.c(), next.b(), body);
        else m.join(last[index], next, body, edge);
        last[index] = next;
    }

    private static double pressure(EndIntroTrack.Scene scene, double t) {
        double age = t - scene.beat("breath");
        return scene.value("breath", t) + .7 * smoothstep(age) * smoothstep(1 - age / 4);
    }

    /** A glow grows out of the light inside the dragon's mouth. The little tongues flare
     * apart at the lip, then the jet takes over the same glowing cross-section. */
    private static Joint kindle(SkyMesh m, EndIntroTrack.Scene scene, double t, Vec3d mouth, Vec3d[] b, boolean detail) {
        double age = t - scene.beat("breath");
        double ready = smoothstep((age + 10) / 8);
        double flash = ready * smoothstep(1 - age / 2.5);
        double heat = Math.max(flash, pressure(scene, t));
        Vec3d throat = IntroDragonPose.throat(scene, t);
        Vec3d mid = throat.lerp(mouth, .63 * ready);
        Vec3d normal = b[2].negate();
        Joint root = joint(throat, b[0], normal, .1 * heat, .065 * heat);
        double width = (.16 + .024 * Math.sin(age * 1.24)) * heat;
        Joint ember = joint(mid, b[0], normal, width, width * .81);
        m.face(root.a(), root.d(), root.c(), root.b(), FLAME);
        m.join(root, ember, HOT, CORE);
        if (flash <= 0) return ember;
        Vec3d lip = throat.lerp(mouth, ready);
        if (age <= 0) m.join(ember, joint(lip, b[0], normal, 0, 0), FLAME, HOT);
        for (int i = 0; i < 3; i++) {
            double a = i * TAU / 3 + age * .43;
            double rise = .5 + .5 * Math.sin(i * 2.2 + age * .84);
            Vec3d tip = lip.add(b[1].multiply((.13 + .34 * rise) * flash))
                    .add(radial(b, a).multiply((.19 + .08 * rise) * flash));
            m.link(mid, tip, b[0], (.11 + .05 * rise) * flash, .018 * flash,
                    i == 0 ? AMETHYST : FLAME, i == 1 ? CORE : HOT);
        }
        if (detail) for (int i = 0; i < 9; i++) {
            double u = smoothstep((age + 10 - i * .45) / 7);
            Vec3d inward = radial(b, i * 2.4 + u).multiply(-1).subtract(b[1].multiply(.33));
            m.drop(lip.subtract(inward.multiply(2.25 * (1 - u))), inward,
                    .105 * Math.sin(Math.PI * u), AMETHYST, HOT);
        }
        return ember;
    }

    /** The first lick reaches the roof on BLOOM. Each cross-section remembers where the moving
     * mouth was when it spat that bit of fire. The last lick keeps flying after the jaws close. */
    private static void breathe(SkyMesh m, EndIntroTrack.Scene scene, Vec3d sky, double t,
                                double travel, boolean detail) {
        double age = t - scene.beat("breath");
        Vec3d mouth = IntroDragonPose.mouth(scene, t);
        Vec3d[] b = basis(sky.subtract(mouth));
        // basis() puts forward along Y. Flip Z so the outward faces of the tube receive light.
        Vec3d normal = b[2].negate();
        Joint[] last = new Joint[4];
        if (t < scene.beat("breath_end")) last[0] = kindle(m, scene, t, mouth, b, detail);
        if (age <= 0) return;
        double tail = clamp((t - scene.beat("breath_end")) / travel), front = clamp(age / travel);
        int steps = 28;
        for (int j = (int) (steps * tail); j <= Math.ceil(steps * front); j++) {
            double u = clamp(j / (double) steps, tail, front);
            double emitted = t - travel * u, life = emitted - scene.beat("breath");
            double power = pressure(scene, emitted);
            Vec3d centre = IntroDragonPose.mouth(scene, emitted).lerp(sky, u);
            double swell = .5 + .5 * Math.cos(.96 * life + .65 * Math.sin(.51 * life));
            double width = power * (.22 + .44 * u) * (.74 + .55 * swell);
            Vec3d p = centre.add(radial(b, .61 * life).multiply(.36 * width));
            Joint core = joint(p, b[0], normal, width, width * .85);
            extend(m, last, 0, core, mix(FLAME, HOT, swell), mix(HOT, CORE, .2 + .8 * swell));
            // Broken tongues peel away from the hot centre, opening toward the cleft.
            double flare = Math.sin(Math.PI * u);
            for (int i = 1; i <= 3; i++) {
                double lick = smoothstep(.28 + .85 * Math.sin(life * (1.07 + .13 * i) + i * 2.47));
                double angle = i * TAU / 3 - .33 * life + .4 * Math.sin(.56 * life + i);
                double r = power * (.16 + 1.13 * u + .28 * flare) * (.61 + .82 * lick);
                double w = power * (.13 + .48 * u + .12 * flare) * lick;
                Joint tongue = joint(centre.add(radial(b, angle).multiply(r)), b[0], normal, w, .82 * w);
                extend(m, last, i, tongue, i == 1 ? AMETHYST : BERRY, i == 1 ? LILAC : mix(FLAME, HOT, .48 * lick));
            }
        }
        if (detail) for (int i = 0; i < 22; i++) {
            double u = fract(age * (.057 + .024 * rnd(i)) + rnd(i * 3.7));
            if (u <= tail || u >= front) continue;
            double emitted = t - travel * u, heat = scene.value("breath", emitted);
            Vec3d p = IntroDragonPose.mouth(scene, emitted).lerp(sky, u);
            Vec3d out = radial(b, i * 2.4 + u * 1.3);
            double size = (.1 + .21 * rnd(i * 7.1)) * heat * Math.sin(Math.PI * u);
            m.drop(p.add(out.multiply((.35 + 3.25 * u) * heat)), b[1], size, BERRY, i % 3 == 0 ? HOT : LILAC);
        }
        double landed = t - scene.beat("bloom");
        impact(m, sky, UP, landed, 1.2, 0, detail);
        if (landed > 0 && landed < 13) splash(m, sky, landed);
    }

    /** The breath flattens against the closed seam and runs along it. Pull the
     * sides of the flare into the opening as the sky parts. */
    private static void splash(SkyMesh m, Vec3d centre, double age) {
        double spread = smoothstep(age/7), pull = smoothstep((age-7)/6);
        double strength = smoothstep(age/2) * (1-pull);
        for (int i = 0; i < 8; i++) {
            double side = i%2 == 0 ? 1 : -1;
            double reach = (6 + 4.5*rnd(i*2.21)) * spread * (1-.82*pull);
            double lean = .9*(i/2-1.5) + .45*side;
            Vec3d root = centre.add(0, -.45, .42);
            Vec3d turn = root.add(side*reach*.39, -1.1*spread, lean*spread);
            Vec3d tip = root.add(side*reach, -(2.5 + 3*rnd(i+.57))*spread, (1.4 + lean*2.5)*spread);
            double size = (.53+.41*rnd(i+.42))*strength;
            m.link(root, turn, Z, size, size*.86, CORE, HOT);
            m.link(turn, tip, Z, size*.89, size*.05, i < 4 ? HOT : FLAME, i%3 == 1 ? AMETHYST : BERRY);
        }
    }

    /** The return is a narrow barb wrapped in three dark folds. After the initial shot each
     * subsequent blow travels down the tether, swelling it just ahead of the dragon's recoil. */
    private static void strike(SkyMesh m, EndIntroTrack.Scene scene, Vec3d sky, Vec3d chest,
                               double t, double back, boolean detail) {
        Vec3d[] b = basis(chest.subtract(sky));
        Vec3d normal = b[2].negate();
        // Give the vanilla death rays more room as they grow around the dragon.
        double death = smoothstep(scene.value("death", t) / 95);
        boolean recoil = t >= scene.beat("burst");
        double front = recoil ? 1 - Math.sqrt(1 - back) : back;
        double size = (1 - .39 * death) * (recoil ? front : smoothstep(front / .1));
        if (size < .001) return;
        double crest = t < scene.beat("catch") ? front : -1;
        for (int hit : scene.hits()) {
            double age = t - hit;
            if (age >= -PULSE_TICKS && age < 3 && t >= scene.beat("catch")) crest = 1 + age / PULSE_TICKS;
            if (age >= 0 && age < 13) {
                double strength = hit == scene.beat("catch") ? 1.25 : 1 - .48 * death;
                impact(m, chest.subtract(b[1].multiply(1.25)), b[1], age, strength, hit, detail);
            }
        }
        double age = t - scene.beat("back");
        Joint[] last = new Joint[4];
        int steps = 34;
        for (int j = 0; j <= Math.ceil(steps * front); j++) {
            double u = Math.min(front, j / (double) steps);
            Vec3d p = sky.lerp(chest, u);
            double pulse = smoothstep(1 - Math.abs(crest - u) / (u > crest ? .11 : .26));
            double wave = .5 + .5 * Math.cos(u * 15 - age * .39);
            double tip = clamp((front - u) / .06);
            double w = size * (.19 + .08 * wave + .56 * pulse) * tip;
            Joint core = joint(p, b[0], normal, w, w);
            extend(m, last, 0, core, mix(FLAME, HOT, pulse), mix(HOT, CORE, pulse));
            for (int i = 1; i <= 3; i++) {
                double angle = TAU * i / 3 + 6.1 * u - .2 * age + .39 * Math.sin(i + u * 8 - age * .23);
                double flange = smoothstep(.47 + .64 * Math.sin(13 * u - .48 * age + i * 2.1));
                double r = size * (.38 + .24 * flange + .82 * pulse) * tip;
                double half = size * (.14 + .1 * flange + .17 * pulse) * tip;
                Joint fold = joint(p.add(radial(b, angle).multiply(r)), b[0], normal, half, half);
                extend(m, last, i, fold, mix(TAR, PLUM, pulse), mix(RIM, AMETHYST, pulse));
            }
        }
    }

    /** Broken, tapering chips clear the impact point before the next strike. */
    private static void impact(SkyMesh m, Vec3d origin, Vec3d axis, double age, double scale, int seed, boolean detail) {
        if (age < 0 || age >= 13) return;
        Vec3d[] b = basis(axis);
        int count = detail ? 14 : 8;
        for (int i = 0; i < count; i++) {
            double k = clamp(age / (8 + 5 * rnd(i + seed)));
            if (k >= 1) continue;
            Vec3d dir = radial(b, TAU * i / count + seed + .27 * rnd(i * 4.3));
            dir = dir.subtract(axis.multiply(1.4 * rnd(i * 7.1) - .27));
            double d = (1.56 + (3.3 + 3.8 * rnd(i * 2.1)) * k * (2 - k)) * scale;
            double length = (1.28 + 1.13 * Math.sin(Math.PI * k)) * (1 - k) * scale;
            Vec3d tip = origin.add(dir.multiply(d)).add(0, -1.75 * k * k, 0);
            double w = (.18 + .24 * rnd(i * 1.7)) * scale * (1 - k);
            m.link(tip.subtract(dir.multiply(length)), tip, axis, w, .29 * w,
                    mix(CORE, FLAME, k), mix(CORE, AMETHYST, k * 1.5));
        }
    }

    /** Catch the collapsing death rays in one white-hot shard. It splits in three
     * along the same paths as the scales, revealing the dark centre between them. */
    private static void splinter(SkyMesh m, Vec3d centre, Vec3d into, double age) {
        Vec3d[] b = basis(into.subtract(centre));
        double split = clamp(age / 9);
        double size = 1.23 * smoothstep((age + 6) / 5) * (1 - split * split);
        double distance = .3 + 7 * split * (2 - split);
        for (int i = 0; i < 3; ++i) {
            Vec3d out = radial(b, TAU * i / 3 + .3 * split);
            Vec3d p = centre.add(out.multiply(distance)).add(b[1].multiply(2 * split * split));
            m.drop(p, out, size, mix(CORE, FLAME, split), mix(0xffffff, LILAC, split));
        }
    }

    /** The flash breaks into tumbling scales. Three currents gather them, each piece leaving
     * its ballistic arc at a slightly different time, stretching into ink as it accelerates. */
    private static void scatter(SkyMesh m, Vec3d from, Vec3d into, double k, double age, boolean detail) {
        Vec3d[] b = basis(into.subtract(from));
        impact(m, from, UP, age, 1.85, 1, detail);
        int count = detail ? 48 : 30;
        for (int i = 0; i < count; i++) {
            double start = .036 * rnd(i * 1.3);
            double turn = .17 + .15 * rnd(i * 2.3);
            double end = .63 + .37 * rnd(i * 3.9);
            if (k <= start || k >= end) continue;
            Vec3d out = sphereDir(i, count).multiply(8 + 6 * rnd(i * 3.3));
            double angle = (i % 3) * TAU / 3 + .18 * rnd(i);
            Vec3d p = flight(from, into, b, out, angle, k, start, turn, end);
            Vec3d prev = flight(from, into, b, out, angle, k - .046, start, turn, end);
            double pull = clamp((k - turn) / (end - turn));
            double width = (.25 + .41 * rnd(i * 7.1)) * smoothstep((k - start) / .022)
                    * smoothstep((end - k) / .06);
            double cool = smoothstep(k * 2.8) * .66 + .34 * pull;
            // Catch the light on the leading edge as the fragment turns toward the palate.
            double glint = smoothstep((pull - .25) / .45);
            int body = mix(HOT, mix(PLUM, AMETHYST, .45 * glint), cool);
            int edge = mix(CORE, LILAC, cool * (1 - .72 * glint));
            Vec3d spin = radial(b, i + k * (8 + 14 * rnd(i * 5.1)));
            Vec3d dir = spin.lerp(p.subtract(prev).normalize(), smoothstep(pull * 2.5)).normalize();
            m.link(p.subtract(dir.multiply(width)), p.add(dir.multiply(width * 1.5)),
                    Math.abs(dir.y) > .9 ? X : UP, width, width * .48, body, edge);
            if (i % 2 == 0) {
                double trail = width * .6 * smoothstep(p.distanceTo(prev) - .5 * width);
                m.link(p, prev, b[0], trail, .1 * trail, mix(FLAME, AMETHYST, cool), mix(HOT, LILAC, cool));
            }
        }
    }

    private static Vec3d flight(Vec3d from, Vec3d into, Vec3d[] b, Vec3d out, double angle,
                                double k, double start, double turn, double end) {
        double launch = clamp((k - start) / (turn - start));
        double pull = clamp((k - turn) / (end - turn));
        double u = pull * pull;
        double spread = launch * (2 - launch) * (1 - u) * (1 - u) * (1 - u);
        double height = 2 * launch - 5 * k * k;
        return from.lerp(into, u).add(out.multiply(spread)).add(0, height * (1 - u), 0)
                .add(radial(b, angle + 3.4 * u).multiply(4.5 * Math.sin(Math.PI * u)));
    }
}
