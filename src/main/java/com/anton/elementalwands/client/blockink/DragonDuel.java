package com.anton.elementalwands.client.blockink;

import static com.anton.elementalwands.client.blockfire.BlockFireKit.*;
import static com.anton.elementalwands.client.blockink.SkyMesh.*;
import static com.anton.elementalwands.client.blockink.StolenBreath.BERRY;
import static com.anton.elementalwands.client.blockink.StolenBreath.CORE;
import static com.anton.elementalwands.client.blockink.StolenBreath.FLAME;
import static com.anton.elementalwands.client.blockink.StolenBreath.HOT;

import com.anton.elementalwands.client.IntroDragonPose;
import com.anton.elementalwands.end.EndIntroTrack;
import net.minecraft.util.math.Vec3d;

/** The dragon has one clean shot. It breaks the barb, then barely clears the island
 * on the way back around to breathe fire at the same socket. All paths are in arena space. */
final class DragonDuel {
    static final Vec3d IMPACT = v(6, 21.9, -3.8);

    private DragonDuel() {}

    static void draw(SkyMesh m, EndIntroTrack track, EndIntroTrack.Scene scene, double t, boolean detail) {
        if (!scene.full()) return;
        double age = t - scene.beat("repel");
        if (age > -48 && age < 37) {
            barb(m, track.bloom(), age);
            if (t > scene.beat("spit")-10 && age < 4) spit(m, scene, t, detail);
            if (age >= 0) breakTip(m, age, detail);
        }
        int skim = scene.beat("skim");
        if (t > skim-2 && t < skim+24) scrape(m, scene, skim, t, detail);
    }

    /** A hooked fang on a length of ink. Pull back before stabbing, then fold away
     * from the bolt. The base stays buried in the closed seam as the sky flinches. */
    static Vec3d point(Vec3d seam, double age) {
        double draw = smoothstep((age+48)/23), jab = clamp((age+19)/19);
        double recoil = clamp(age/14);
        return seam.add(0, 4, 0).lerp(v(-5, 19, 3), draw)
                .add(-3*Math.sin(Math.PI*jab), 3*Math.sin(Math.PI*jab), 0)
                .lerp(IMPACT, jab*jab)
                .lerp(v(-7, 24.5, 1), 1-(1-recoil)*(1-recoil))
                .lerp(seam.add(0, 6, 0), smoothstep((age-10)/26));
    }

    private static void barb(SkyMesh m, Vec3d seam, double age) {
        Vec3d root = seam.add(0, 4, 0), tip = point(seam, age);
        double show = smoothstep((age+48)/18) * (1-smoothstep((age-12)/22));
        if (show <= .001) return;
        double curl = smoothstep((age+30)/25) - smoothstep(age/10);
        Vec3d pull = v(-5.4 - 2*curl, -1.7 - 1.9*curl, -3).multiply(show);
        double broken = smoothstep(age/3);
        Vec3d span = tip.subtract(root);
        Joint last = null;
        Vec3d across = Z;
        for (int i = 0; i <= 16; i++) {
            double u = i/16.;
            Vec3d p = root.lerp(tip, u).add(pull.multiply(Math.sin(Math.PI*u)));
            Vec3d dir = span.add(pull.multiply(Math.PI*Math.cos(Math.PI*u))).normalize();
            Vec3d normal = dir.crossProduct(across).normalize();
            across = normal.crossProduct(dir).normalize();
            double width = show * (2.15-1.3*u) * (i == 16 ? .09+.54*broken : i%3 == 1 ? 1.14 : .94);
            double burn = smoothstep(1-Math.abs(age-13*(1-u))/6) * smoothstep(age/2);
            int skin = mix(i%3 == 1 ? INK : TAR, FLAME, burn);
            int rim = mix(i%3 == 1 ? RIM : PLUM, HOT, burn);
            Joint next = joint(p, across, normal, width, width*.82);
            if (last != null) {
                m.join(last, next, i > 14 ? mix(0xffedd5, skin, broken) : skin, i > 14 ? mix(0xad86b9, rim, broken) : rim);
                if (i > 3 && i <= 13) {
                    m.link(last.b(), next.b(), normal, width*.15, width*.17, RIM,
                            mix(AMETHYST, CORE, burn));
                }
            }
            if (i == 9 || i == 12 || i == 14) {
                for (int side = -1; side <= 1; side += 2) {
                    double tooth = width * (1 - (i == 9 ? .13 : 1)*broken);
                    Vec3d spur = p.add(normal.multiply(side*width*.55));
                    Vec3d end = spur.add(normal.multiply(side*tooth*1.3)).subtract(dir.multiply(tooth*1.52));
                    m.link(spur, end, across, tooth*.49, tooth*.06, 0xad86b9, 0xffedd5);
                }
            }
            last = next;
        }
        m.face(last.a(), last.b(), last.c(), last.d(), mix(0xffedd5, BERRY, broken));
    }

    /** Keep the embers in the jaws until release. Once fired, the bolt belongs to
     * the position the dragon fired from, even as its head drops past the shot. */
    static Vec3d bolt(EndIntroTrack.Scene scene, double t) {
        int release = scene.beat("spit");
        if (t <= release) return IntroDragonPose.mouth(scene, t);
        double u = clamp((t-release)/(scene.beat("repel")-release));
        return IntroDragonPose.mouth(scene, release).lerp(IMPACT, u);
    }

    private static void spit(SkyMesh m, EndIntroTrack.Scene scene, double t, boolean detail) {
        double age = t - scene.beat("spit"), hit = t - scene.beat("repel");
        Vec3d p = bolt(scene, t);
        Vec3d dir = IMPACT.subtract(IntroDragonPose.mouth(scene, scene.beat("spit"))).normalize();
        Vec3d[] axes = basis(dir, t*.29);
        double kindle = smoothstep((age+10)/9), jet = smoothstep(age/4);
        double r = (.47*kindle + .72*jet + .75*smoothstep(hit+1)) * (1-smoothstep(hit/4));
        if (age < 3) {
            m.link(IntroDragonPose.throat(scene, t), p, axes[0], .17*kindle, .3*kindle, FLAME, CORE);
        }
        Vec3d front = p.add(dir.multiply(r*.68));
        m.link(p.subtract(dir.multiply(r)), p, axes[0], r*.57, r, FLAME, HOT);
        m.link(p, front, axes[0], r, .71*r, HOT, CORE);
        m.link(front, p.add(dir.multiply(r*1.1)), axes[0], .71*r, .36*r, CORE, HOT);
        for (int i = 0; i < 5; i++) {
            double a = TAU*i/5;
            Vec3d out = axes[0].multiply(Math.cos(a)).add(axes[2].multiply(Math.sin(a)));
            Vec3d lobe = p.add(out.multiply(.94*r));
            double length = Math.min(Math.max(0, age)*.7, 3.7+Math.sin(i*2.3+t*.62));
            Vec3d tail = p.subtract(dir.multiply(length+.61*r)).add(out.multiply(r*1.2));
            m.link(lobe, tail, out, r*.43, r*.05, i%2 == 0 ? HOT : FLAME, BERRY);
        }
        if (detail) for (int i = 0; i < 15; i++) {
            double k = Math.min(age+10, 6*rnd(i*5.1));
            double a = i*2.4+t*.27;
            Vec3d off = axes[0].multiply(Math.cos(a)).add(axes[2].multiply(Math.sin(a)));
            m.drop(bolt(scene, t-k).add(off.multiply(r*(1.15+.25*k))), dir, r*.14, FLAME, HOT);
        }
    }

    private static void breakTip(SkyMesh m, double age, boolean detail) {
        // The short flash breaks into a few square-edged slivers moving with the blast.
        if (age > 0 && age < 9) for (int i = 0; i < 9; i++) {
            double u = age/9;
            Vec3d out = sphereDir(i, 9);
            Vec3d p = IMPACT.add(out.multiply(4.4*u));
            Vec3d q = p.add(out.multiply((2.7+2.9*rnd(i)) * Math.sin(Math.PI*u)));
            m.link(p, q, UP, .66*(1-u), .12*(1-u), mix(CORE, FLAME, u), HOT);
        }
        for (int i = 0; i < (detail ? 48 : 21); i++) {
            double u = age/(13+23*rnd(i+.42));
            if (u >= 1) continue;
            Vec3d axis = sphereDir(i*17%49, 49);
            Vec3d v = axis.multiply(5+9*rnd(i*1.4)).add(-4, 3, 0);
            Vec3d p = IMPACT.add(v.multiply(u)).add(0, -8*u*u, 0);
            double r = (.24+.44*rnd(i+.2))*(1-u);
            if (i%3 == 1) {
                m.link(p, p.add(axis.multiply(2*r)), UP, r, r*.54, INK, i%2 == 0 ? PLUM : 0xffedd5);
            } else {
                m.drop(p, v.add(0, -16*u, 0).normalize(), r, mix(HOT, BERRY, u), mix(CORE, HOT, u));
            }
        }
    }

    /** Throw chips from the wing's path along the stone. The ink under the damaged tip
     * and the chips are strictly visual. No block or particle state survives the cut. */
    private static void scrape(SkyMesh m, EndIntroTrack.Scene scene, int skim, double t, boolean detail) {
        for (int i = 0; i < (detail ? 47 : 22); i++) {
            double sample = skim - 2 + 4*rnd(i+.47);
            double u = (t-sample)/(9+13*rnd(i+.19));
            if (u <= 0 || u >= 1) continue;
            Vec3d tip = IntroDragonPose.wingtip(scene, sample);
            Vec3d velocity = v(6*rnd(i+2.8)-5, 3+11*rnd(i*2.3), 9*rnd(i+1.3)-3);
            Vec3d p = v(tip.x, .04, tip.z).add(velocity.multiply(u)).add(0, -velocity.y*u*u, 0);
            double r = (.11+.23*rnd(i*5.46))*(1-u*u);
            if (i%4 == 1) {
                m.drop(p, velocity.add(0, -2*velocity.y*u, 0).normalize(), r, TAR, RIM);
            } else {
                Vec3d[] b = tumble(i*8.1, u, 4.7);
                m.link(p, p.add(b[1].multiply(r*1.64)), b[0], r, r*.83, 0xa19d77, 0xf0eebb);
            }
        }
    }
}
