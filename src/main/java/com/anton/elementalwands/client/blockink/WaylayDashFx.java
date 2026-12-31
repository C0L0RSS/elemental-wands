package com.anton.elementalwands.client.blockink;

import static com.anton.elementalwands.client.blockfire.BlockFireKit.*;

import com.anton.elementalwands.entity.firstwizard.FirstWizardEffectEntity;
import com.anton.elementalwands.entity.firstwizard.FirstWizardRules;
import com.anton.elementalwands.entity.firstwizard.spell.WaylayDashSpell;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.Vec3d;

/** The side arms pull two sails of air taut. They fold into the slipstream, leaving a pair of breaking crests. */
final class WaylayDashFx {
    private WaylayDashFx() {}

    /** {@link WaylayDashSpell#KIND}: use the fixed line for the whole cast, including the inhale. */
    static void draw(InkFrame f, FirstWizardEffectEntity e) {
        float delta = f.delta();
        Vec3d from = e.getLerpedPos(delta), to = e.auxPoint();
        Vec3d line = new Vec3d(to.x - from.x, 0, to.z - from.z);
        double length = line.length();
        if (length < .5 || !f.near(from.lerp(to, .5), 160)) return;
        Vec3d dir = line.multiply(1 / length), side = WindInk.side(dir);
        double seed = e.getId() * 6.1;
        Entity owner = f.world().getEntityById(e.ownerId());
        if (e.stage() == 0) {
            sails(f, e, owner != null ? owner.getLerpedPos(delta) : from, dir, side, e.formed(delta), 0, seed);
            return;
        }
        double age = Math.max(0, e.stageAge(delta)), dash = WaylayDashSpell.DASH;
        // Follow the drawn body until the strip arms. Then show the entire active length, even during a slow turn.
        Vec3d feet = owner != null ? owner.getLerpedPos(delta) : from.lerp(to, clamp(age / dash));
        double reached = age >= FirstWizardRules.GROUND_ARM ? length : clamp(feet.subtract(from).dotProduct(dir), 0, length);
        wake(f, from, dir, side, length, reached, e.size(), age, seed);
        if (age < dash + 5) sails(f, e, feet, dir, side, 1, age, seed);
        if (age < 6) gust(f, from, dir, side, age / 6, 1, seed);
        if (age >= dash && age < dash + 7) {
            // The last movement packet can arrive after the dash clock hits the end.
            // Let the bow wave fold up at the mark as the drawn prow reaches it.
            double catchUp = 1 - smoothstep((to.subtract(feet).dotProduct(dir) - .3) / 2.2);
            if (catchUp > .01) gust(f, to, dir.multiply(-1), side, (age - dash) / 7, catchUp, seed + 37);
        }
    }

    /** A sharp prow below the face. The shoulders of the gust roll back over the gripping arms. */
    private static void sails(InkFrame f, FirstWizardEffectEntity e, Vec3d feet, Vec3d dir, Vec3d side,
                              double formed, double age, double seed) {
        double tension = smoothstep(formed), fold = smoothstep(age / 4);
        double brake = smoothstep((age - WaylayDashSpell.DASH) / 5);
        double strength = smoothstep(formed * 3) * (1 - brake);
        if (strength < .02) return;
        Vec3d prow = feet.add(dir.multiply(.9 + .3 * fold)).add(0, 1.05, 0);
        for (int sign = -1; sign <= 1; sign += 2) {
            Vec3d out = side.multiply(sign);
            Vec3d grip = feet.add(out.multiply(2.3 - .6 * tension))
                    .subtract(dir.multiply(2.25 - tension + 1.15 * fold))
                    .add(0, 1.4 + .32 * (1 - tension) - sign * .36 * fold, 0);
            Vec3d tip = f.tip(e, sign < 0 ? 0 : 2);
            // Only bend a sail to meet a nearby limb. A late pose or a missing arm cannot change the heading.
            if (tip != null) {
                double contact = 1 - smoothstep((tip.distanceTo(grip) - .3) / .9);
                grip = grip.lerp(tip, contact * tension * (1 - brake));
            }
            Vec3d prev = prow, prevUnder = prow;
            for (int j = 1; j <= 12; j++) {
                double u = j / 12.0, canopy = 0;
                Vec3d p;
                if (j <= 5) {
                    double a = j / 5.0;
                    p = prow.lerp(grip, a).add(out.multiply(Math.sin(a * Math.PI) * (.23 - .16 * fold)))
                            .add(0, -.14 * Math.sin(a * Math.PI), 0);
                } else {
                    // Open above the shoulders on the inhale. On release the high tips fold down and whip back.
                    double a = (j - 5) / 7.0;
                    double hook = Math.sin(a * Math.PI);
                    canopy = hook * tension * (1 - fold);
                    double rise = lerp(1.25 + 1.82 * tension + .27 * sign, .83, fold);
                    p = grip.add(out.multiply((1.38 - 1.04 * fold) * hook - .36 * a * a))
                            .subtract(dir.multiply((2.7 + 1.35 * fold) * a + .5 * canopy))
                            .add(0, rise * Math.sin(a * 2.28) - .68 * fold * a, 0);
                }
                double shape = strength * (1 - u * u * .94);
                double charge = smoothstep((formed - .7 * (1 - u)) * 4);
                double width = (.12 + .11 * charge + .16 * canopy) * shape;
                WindInk.stroke(f, prev, p, width, width, charge > .55 ? WindInk.GALE : WindInk.STREAK,
                        seed + j, (.54 + .46 * charge) * (1 - brake));
                // A hollow curl with a translucent underside, thicker at the wrist and tapering at both ends.
                double deep = (.06 + .35 * Math.sin(Math.PI * u) + .47 * canopy) * strength;
                Vec3d under = p.subtract(out.multiply(deep * .31)).add(dir.multiply(.36 * canopy)).add(0, -.6 * deep, 0);
                WindInk.stroke(f, prevUnder, under, deep, .7 * deep, WindInk.STREAK,
                        seed + j + 16, .47 * strength);
                prev = p;
                prevUnder = under;
            }
            if (f.embers()) intake(f, feet, dir, out, tension, fold, strength, seed + sign * 15);
        }
        Vec3d point = f.tip(e, 1);
        if (point != null) {
            double s = strength * tension * (1 - .74 * fold)
                    * smoothstep((point.subtract(feet).dotProduct(dir) - 1.2) / .6);
            WindInk.stroke(f, point.add(dir.multiply(.08)), point.subtract(dir.multiply(.46 * s)),
                    .1 * s, .1 * s, WindInk.GALE, seed + 48, s);
        }
    }

    /** The inhale runs in from behind. On release these same wisps get pulled backwards. */
    private static void intake(InkFrame f, Vec3d feet, Vec3d dir, Vec3d out, double tension, double fold,
                               double strength, double seed) {
        Vec3d[] axes = WindInk.flat(dir);
        for (int i = 0; i < 5; i++) {
            double k = seed + i * 3.1;
            double u = fract(f.now() * (1.4 + .5 * rnd(k)) + i * .2);
            double travel = lerp(1 - u, u, fold);
            double size = Math.sin(Math.PI * u) * strength;
            Vec3d p = feet.add(out.multiply(.42 + rnd(k + 1) * .47 + travel * (1.7 - 1.25 * fold)))
                    .subtract(dir.multiply(.5 + travel * (2.8 + 1.4 * fold))).add(0, .42 + 1.45 * rnd(k + 2), 0);
            if (f.wind().lens) size *= smoothstep((p.distanceTo(f.camera()) - .6) / 2.6);
            double length = (.64 + .75 * tension + .56 * fold) * size;
            WindInk.air(f.wind(), p, length, .07 * size, .14 * size, WindInk.CLOUD, k, axes, .88 * size);
            InkKit.cube(f.ink(), p.subtract(dir.multiply(.5 * length)), .22 * size, .095 * size, .12 * size,
                    InkKit.cool(.3 + .7 * travel), k, axes, 1);
        }
    }

    /** Two low sheets kick apart at the launch and fold the other way as the copy brakes. */
    private static void gust(InkFrame f, Vec3d feet, Vec3d dir, Vec3d side, double k, double load, double seed) {
        double spread = load * (1 - (1 - k) * (1 - k)), strength = load * (1 - smoothstep(k));
        for (int sign = -1; sign <= 1; sign += 2) {
            Vec3d prev = feet.add(side.multiply(sign * (.32 + spread))).add(0, .13, 0);
            for (int i = 1; i <= 5; i++) {
                double u = i / 5.0;
                Vec3d p = feet.add(side.multiply(sign * (.32 + spread + .82 * Math.sin(u * 2.6))))
                        .subtract(dir.multiply((.4 + .95 * spread) * u)).add(0, .13 + u * (1 + spread), 0);
                double width = (.32 - .24 * u) * strength;
                WindInk.stroke(f, prev, p, width, 1.4 * width, WindInk.GALE, seed + i, .95 * strength);
                prev = p;
            }
        }
    }

    /** A dark sheet at the true width. Pairs of crests roll out of it and collapse as the wind cools to ink. */
    private static void wake(InkFrame f, Vec3d from, Vec3d dir, Vec3d side, double length, double reached, double half,
                             double age, double seed) {
        double remain = WaylayDashSpell.WAKE_LIFE - age;
        if (reached < .1 || remain <= 0) return;
        Vec3d at = from.subtract(f.camera());
        double time = f.now() + rnd(seed) * TAU;
        if (!f.ink().lens || Math.abs(at.y) >= .2)
            f.surfaces().add(new InkFloor.Wake(at, dir, side, reached, half, smoothstep(remain / 2), time));
        double pulse = 1 - smoothstep(Math.abs(age - FirstWizardRules.GROUND_ARM) / 4);
        double step = f.embers() ? .81 : 1.12;
        Vec3d[] axes = WindInk.flat(dir);
        for (int sign = -1; sign <= 1; sign += 2) {
            Vec3d prev = from.add(side.multiply(.56 * sign * half)).add(0, .1, 0);
            for (int i = 0; i * step < reached; i++) {
                double s = Math.min((i + 1) * step, reached);
                double since = Math.max(0, age - s / length * WaylayDashSpell.DASH);
                double rise = smoothstep(since / 3) * smoothstep(remain / 9);
                double phase = s * (1.34 + .14 * sign) - time * 5.9 + sign * 1.3;
                phase += .75 * Math.sin(.72 * phase + .37 * s + sign);
                double crest = .5 + .5 * Math.sin(phase);
                double heat = 1 - smoothstep(since / 55);
                double h = rise * (.075 + (.18 + .24 * heat + .17 * pulse) * crest * crest);
                double lane = sign * half * (.56 + .19 * Math.cos(phase));
                Vec3d p = from.add(dir.multiply(s)).add(side.multiply(lane)).add(0, .065 + h, 0);
                double w = (.08 + .12 * crest + .1 * pulse) * rise;
                double k = seed + i * 7.1 + sign;
                WindInk.stroke(f, prev, p, w, .23 * rise, pulse > .5 ? WindInk.GALE : WindInk.STREAK,
                        k, (.24 + .57 * heat + .35 * pulse) * rise * (.14 + .86 * crest));
                if (f.embers() && i % 2 == 0 && h > .08) {
                    InkKit.cube(f.ink(), p.add(0, -.46 * h, 0), .38 * rise, .84 * h, .2 * rise,
                            InkKit.cool(.85 - .6 * heat), k, axes, 1);
                }
                prev = p;
            }
        }
    }
}
