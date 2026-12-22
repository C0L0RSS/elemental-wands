package com.anton.elementalwands.client.blockink;

import static com.anton.elementalwands.client.blockfire.BlockFireKit.*;

import com.anton.elementalwands.entity.firstwizard.FirstWizardEffectEntity;
import com.anton.elementalwands.entity.firstwizard.FirstWizardEntity;
import com.anton.elementalwands.entity.firstwizard.spell.SkyShearSpell;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.Vec3d;

/** Three blades of wind. One arm draws each blade back, levels it and slings it down onto the stone. */
final class SkyShearFx {
    private static final double RELEASE_Y = SkyShearSpell.STACK + .6;

    private SkyShearFx() {}

    /** Front is the middle of the cutting edge, across can bank while the blade is in the copy's grasp. */
    private record Blade(Vec3d front, Vec3d forward, Vec3d across, double half, double sweep) {
        Vec3d point(double v) {
            return front.add(across.multiply(v * half)).subtract(forward.multiply(v * v * sweep));
        }
    }

    /** Lower the remaining blades one place as a blade leaves. Each levels at the same launch point. */
    private static Blade held(Vec3d feet, Vec3d forward, int arm, double age) {
        double queued = 0;
        for (int i = 0; i < arm; i++) queued += 1 - smoothstep((age - SkyShearSpell.leaves(i)) / 6);
        double until = SkyShearSpell.leaves(arm) - age;
        double grow = smoothstep((age - arm * 1.7) / 10);
        double throwOut = smoothstep(1 - until / 4);
        double draw = smoothstep((10 - until) / 6) * (1 - throwOut);
        double bank = (1 - arm) * (.16 * (1 - throwOut) + .12 * draw);
        Vec3d side = WindInk.side(forward);
        Vec3d across = side.multiply(Math.cos(bank)).add(0, Math.sin(bank), 0);
        double half = lerp(.25 + 1.38 * grow, SkyShearSpell.halfWidth(0), throwOut);
        double reach = lerp(.82, SkyShearSpell.START, throwOut) - .55 * draw;
        double lift = .72 * queued + .22 * draw - .34 * (1 - grow);
        double spread = (arm - 1) * ((.95 - .54 * grow) * (1 - throwOut) + .38 * draw);
        Vec3d front = feet.add(forward.multiply(reach)).add(side.multiply(spread)).add(0, RELEASE_Y + lift, 0);
        return new Blade(front, forward, across, half, lerp(.55 * half, SkyShearSpell.SWEEP, throwOut));
    }

    /** Shared by the tentacle pose and the blade. The middle arm grips from above. */
    static Vec3d grip(Vec3d feet, Vec3d forward, int arm, double age) {
        return held(feet, forward, arm, age).point((arm - 1) * .68)
                .subtract(forward.multiply(.2)).add(0, arm == 1 ? .1 : -.04, 0);
    }

    /** {@link SkyShearSpell#FORM_KIND}: the white edge runs outwards from the gripping arm. */
    static void form(InkFrame f, FirstWizardEffectEntity e) {
        float delta = f.delta();
        Entity owner = f.world().getEntityById(e.ownerId());
        Vec3d feet = owner != null ? owner.getLerpedPos(delta) : e.getLerpedPos(delta).subtract(0, SkyShearSpell.STACK, 0);
        if (!f.near(feet, 160)) return;
        Vec3d forward = owner instanceof FirstWizardEntity wizard ? WizardBody.forward(WizardBody.yaw(wizard, delta)) : Z;
        double age = e.age(delta);
        for (int arm = Math.max(0, e.stage()); arm < SkyShearSpell.COUNT; arm++) {
            double start = age - arm * 1.7;
            if (start < 0) continue;
            double colour = smoothstep((start - 2) / 10), windup = smoothstep(1 - (SkyShearSpell.leaves(arm) - age) / 8);
            Blade b = held(feet, forward, arm, age);
            edge(f, b, .1 + .13 * colour + .16 * windup, colour, (arm - 1) * .68, 0, 0,
                    e.getId() * 9.1 + arm * 31, false);
        }
    }

    /** {@link SkyShearSpell#KIND}: the leading shadow touches down at once, even under the diving blade. */
    static void flight(InkFrame f, FirstWizardEffectEntity e) {
        float delta = f.delta();
        Vec3d origin = e.auxPoint(), velocity = e.dir();
        if (velocity.lengthSquared() < 1e-8) return;
        Vec3d dir = velocity.normalize(), side = WindInk.side(dir);
        double length = e.size(), age = Math.max(0, e.age(delta)), travelled = age * SkyShearSpell.SPEED;
        double d = Math.min(length, travelled), half = SkyShearSpell.halfWidth(d);
        Vec3d front = origin.add(dir.multiply(d));
        if (!f.near(front, 160)) return;
        double seed = e.getId() * 4.3, spent = Math.max(0, age - length / SkyShearSpell.SPEED);
        double fade = clamp(spent / SkyShearSpell.DISSOLVE);
        double dive = 1 - smoothstep(age / 2.7);
        if (fade < 1) {
            double height = lerp(SkyShearSpell.HEIGHT, .39, dive) * (1 - fade);
            Vec3d centre = front.add(0, lerp(.43 * height, RELEASE_Y, dive), 0);
            Blade blade = new Blade(centre, dir, side, half, SkyShearSpell.SWEEP);
            edge(f, blade, height, 1, 0, fade, front.y, seed, true);
            if (age > 2) wake(f, blade, front.y, smoothstep((age - 2) / 2) * (1 - fade), seed);
        }
        if (!f.embers()) return;
        // Fix drops in world space as the edge passes them.
        for (int j = 0; j < 12; j++) {
            double s = (Math.floor(d / 1.5) - j) * 1.5;
            if (s < 2) break;
            double since = (age - s / SkyShearSpell.SPEED) / 20;
            for (int n = 0; n < 2; n++) {
                double ks = seed + s * 3.1 + n * 7.7, width = SkyShearSpell.halfWidth(s);
                double lane = (rnd(ks) - .5) * 1.8 * width;
                Vec3d p = origin.add(dir.multiply(s - SkyShearSpell.lag(lane, width))).add(side.multiply(lane));
                InkKit.drip(f, p.add(0, .14 + .1 * rnd(ks + 1), 0), origin.y, since, .9, .16 + .08 * rnd(ks + 2), ks);
            }
        }
        if (spent > 0) for (int n = -2; n <= 2; n++) {
            double v = n * half * .4;
            Vec3d p = front.add(side.multiply(v)).subtract(dir.multiply(SkyShearSpell.lag(v, half))).add(0, .4, 0);
            InkKit.splash(f, p, front.y, spent / 20, 4, 2.2, .2, seed + n * 13);
        }
    }

    /** A thin cutting edge, transparent scooped back and a dark underside. Taper the blade in all three axes. */
    private static void edge(InkFrame f, Blade b, double height, double colour, double grip, double fade, double floor,
                             double seed, boolean flying) {
        Vec3d up = b.across.crossProduct(b.forward);
        int count = flying ? 17 : 9;
        for (int i = 0; i < count; i++) {
            double v = (i + .5) / count * 2 - 1, curve = 1 - v * v;
            double keep = 1 - smoothstep(fade * 1.7 - .7 * curve);
            if (keep < .02) continue;
            Vec3d p = b.point(v);
            Vec3d tangent = b.across.multiply(b.half).subtract(b.forward.multiply(2 * b.sweep * v));
            double span = tangent.length() * 2.16 / count;
            tangent = tangent.normalize();
            Vec3d back = tangent.crossProduct(up);
            Vec3d[] axes = {tangent, up, back};
            double h = height * (.22 + .78 * curve) * keep, depth = (.25 + .75 * curve) * keep;
            boolean white = colour > Math.abs(v - grip) / (1 + Math.abs(grip)) && fade < .12;
            Vec3d underside = p.add(back.multiply((flying ? .56 : .22) * depth)).subtract(up.multiply(h * .26));
            InkKit.cube(f.ink(), underside, span, h * .31, (flying ? .42 : .28) * depth,
                    white ? InkKit.DEEP : InkKit.GLOSS, seed + i, axes, 1);
            if (white) {
                WindInk.air(f.wind(), p, span, h * .72, .18 * depth, WindInk.GALE, seed + i, axes, 1);
                Vec3d body = p.add(back.multiply((flying ? .33 : .16) * depth)).subtract(up.multiply(h * .08));
                WindInk.air(f.wind(), body, span, h * .84, (flying ? .53 : .22) * depth,
                        WindInk.STREAK, seed + i + 40, axes, .52 * keep);
            } else {
                InkKit.cube(f.ink(), p, span, h * .72, .22 * depth, InkKit.cool(fade), seed + i, axes, 1);
            }
            if (!flying) continue;
            Vec3d shadow = new Vec3d(p.x, floor + .022, p.z).subtract(b.forward.multiply(SkyShearSpell.THICK * .5));
            double thickness = SkyShearSpell.THICK * Math.abs(tangent.dotProduct(b.across));
            InkKit.cube(f.ink(), shadow, span * 1.05, .03, thickness * keep,
                    InkKit.INK, seed + i + 80, axes, 1);
        }
    }

    /** Air rolls up behind each wingtip. Short brush marks torn off the underside skid to a stop on the stone. */
    private static void wake(InkFrame f, Blade b, double floor, double strength, double seed) {
        for (int sign = -1; sign <= 1; sign += 2) {
            Vec3d prev = b.point(.74 * sign);
            for (int j = 1; j <= 6; j++) {
                double u = j / 6.0, a = u * 4.85;
                double lane = sign * (.74 + .07 * Math.sin(a) + .13 * u);
                Vec3d p = b.point(lane).subtract(b.forward.multiply(u * 2.1));
                p = new Vec3d(p.x, floor + .12 + (.46 - .25 * u) * (.5 + .5 * Math.cos(a)), p.z);
                double s = (.23 - .18 * u) * strength;
                WindInk.stroke(f, prev, p, s, s * 1.5, j < 3 ? WindInk.GALE : WindInk.CLOUD,
                        seed + j, (.92 - .48 * u) * strength);
                prev = p;
            }
        }
        if (!f.embers()) return;
        // Four short scythes shear away obliquely. Curl their tips back toward the body of the blade.
        for (int i = 0; i < 4; i++) {
            int sign = i < 2 ? -1 : 1;
            double key = seed + 3.7 * i, phase = f.now() * 7 + key;
            double root = .08 + .31 * (i % 2) + .06 * Math.sin(phase);
            double tail = .92 + .64 * rnd(key) + .17 * Math.cos(phase);
            Vec3d anchor = b.point(sign * root).subtract(b.forward.multiply(.44)), prev = anchor;
            for (int j = 1; j <= 5; j++) {
                double u = j / 5.0;
                double lane = sign * b.half * (.18 * Math.sin(u * Math.PI) + .11 * u);
                Vec3d p = anchor.add(b.across.multiply(lane)).subtract(b.forward.multiply(tail * u));
                p = new Vec3d(p.x, floor + .06 + .33 * Math.pow(1 - u, 2), p.z);
                double size = strength * (1.15 - u) * (.86 + .14 * Math.sin(phase - j));
                if (j <= 3) {
                    WindInk.stroke(f, prev, p, .21 * size, .31 * size, WindInk.STREAK, key + j, (.83 - .55 * u) * strength);
                } else {
                    Vec3d span = p.subtract(prev);
                    InkKit.cube(f.ink(), prev.lerp(p, .5), .31 * size, span.length() + .04,
                            .17 * size, InkKit.cool(u), key + j, basis(span), 1);
                }
                prev = p;
            }
        }
    }
}
