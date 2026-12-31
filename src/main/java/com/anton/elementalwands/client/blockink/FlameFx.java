package com.anton.elementalwands.client.blockink;

import static com.anton.elementalwands.client.blockfire.BlockFireKit.*;

import com.anton.elementalwands.entity.firstwizard.FirstWizardEffectEntity;
import com.anton.elementalwands.entity.firstwizard.FirstWizardEntity;
import com.anton.elementalwands.entity.firstwizard.FirstWizardRules;
import com.anton.elementalwands.entity.firstwizard.spell.FlameSpell;
import net.minecraft.entity.AreaEffectCloudEntity;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.Vec3d;

/** Three jaws close over the striker's tip. The two side arms take turns forcing fire through them. */
final class FlameFx {
    private static final double STROKE = FirstWizardRules.FLAME_EVERY;
    private static final double HALF_ANGLE = Math.toRadians(FlameSpell.HALF_ANGLE);

    private FlameFx() {}

    static void flame(InkFrame f, FirstWizardEffectEntity e) {
        float delta = f.delta();
        if (e.stage() == 2) {
            if (f.world().getEntityById(e.breathCloud()) instanceof AreaEffectCloudEntity cloud && cloud.isAlive())
                coolBreath(f, cloud, e.stageAge(delta));
        }
        if (e.age(delta) >= FlameSpell.ends() + 9) return;
        Entity owner = f.world().getEntityById(e.ownerId());
        if (!(owner instanceof FirstWizardEntity copy)) return;
        Vec3d dir = e.dir().normalize();
        if (dir.lengthSquared() < 1e-6) return;
        Vec3d feet = e.stage() == 2 ? e.getEntityPos() : copy.getLerpedPos(delta), left = UP.crossProduct(dir);
        Vec3d mouth = TendrilMoves.flameMouth(feet, dir);
        if (!f.near(mouth, 128)) return;
        double seed = e.getId() * 3.3;
        double ticks = e.age(delta) - FlameSpell.TIMING.release();
        // The last stroke empties the throat before the spent coals finish their flight.
        // Follow the cast clock through the stage packet instead of jumping several ticks on its arrival.
        double spent = Math.max(0, ticks - FlameSpell.BREATH);
        double charge = smoothstep((e.age(delta) + 1) / FlameSpell.TIMING.aimLock());
        double active = charge * (1 - smoothstep((ticks - FlameSpell.BREATH + 2) / 5));
        nozzle(f, mouth, dir, left, active, ticks, seed);
        double feed = active * (1 - smoothstep((ticks - FlameSpell.BREATH + 3) / 3));
        if (feed > .01) for (int arm = 0; arm < 2; arm++) {
            double push = .5 + .5 * Math.cos(Math.PI * (ticks / STROKE + arm) + .57);
            FireballFx.fuel(f, f.tip(e, arm), mouth, .34, ticks, feed * push * push, seed + arm);
        }
        if (e.stage() == 0) {
            // A breath in along the two outside edges. These sparks are still travelling toward the mouth.
            for (int side = -1; side <= 1; side += 2) {
                Vec3d ray = rotate(dir, UP, side * HALF_ANGLE);
                for (int i = 0; i < 5; i++) {
                    double k = fract(i / 5.0 - ticks / 9);
                    Vec3d at = mouth.add(ray.multiply(.28 + k * 3.1)).add(0, k * (.55 - .24 * i), 0);
                    double s = charge * .115 * Math.sin(k * Math.PI) * smoothstep(-ticks / 2);
                    cube(f.fire(), at, s, s * 2.2, s, heat(4 - k * 3), seed + side * i, basis(ray));
                }
            }
            return;
        }
        // The two outer jets land at the edges of the server's sector, measured from the copy's feet.
        for (int side = -1; side <= 1; side++) {
            Vec3d ray = rotate(dir, UP, side * HALF_ANGLE);
            Vec3d end = feet.add(ray.multiply(FlameSpell.REACH));
            var jet = new Jet(mouth.subtract(f.camera()), end.subtract(f.camera()), left, side,
                    ticks, spent, seed + side * 12.4, f.ink().lens);
            f.surfaces().add(jet);
            jet.embers(f);
        }
        if (spent < 6.5) rake(f, feet, dir, seed, ticks, spent);
    }

    /** Break the jets up into low, skipping tongues. Nothing stays planted once the pressure front passes. */
    private static void rake(InkFrame f, Vec3d feet, Vec3d dir, double seed, double ticks, double spent) {
        for (int i = -4; i <= 4; i++) {
            double key = seed + i * 7.3;
            double pressure = .5 + .5 * Math.cos((ticks - 7) * TAU / STROKE + i * .76);
            double cycle = ticks / 6.5 + i * .413 + seed;
            double strength = .64 + .36 * pressure;
            for (int j = 0; j < 6; j++) {
                double u = fract(cycle - j * .089);
                if (u * 6.5 < spent) continue; // no new skips once the nozzle closes
                double cooling = smoothstep(spent / (2 + 2.5 * rnd(key + j)));
                double w = (.32 + .14 * pressure) * (1 - .125 * j) * smoothstep(u * 6) * smoothstep((1 - u) * 5);
                w *= (.20 + .80 * smoothstep((ticks - .48 - u) / 2.4)) * (1 - .5 * cooling);
                Vec3d p = skid(feet, dir, i, u, strength);
                if (f.fire().lens) w *= smoothstep((p.distanceTo(f.camera()) - .94) / 1.83);
                if (w < .01) continue;
                Vec3d velocity = skid(feet, dir, i, u + .02, strength).subtract(p);
                if (u < .81 && j < 5 && cooling < .75) {
                    double h = 3.58 - 1.82 * u - .41 * j - 4 * cooling;
                    cube(f.fire(), p, w, w * 1.8, w * .79, heat(h), key + j, basis(velocity, key + u));
                } else {
                    CopyFx.bead(f, p, velocity, .38 * w, SkyMesh.INK, SkyMesh.AMETHYST);
                }
                if (f.embers() && j == 1) {
                    Vec3d spark = p.add(0, .12 + .57 * Math.sin(u * Math.PI), 0);
                    CopyFx.bead(f, spark, velocity, .134 * w, SkyMesh.mix(0xff7227, SkyMesh.TAR, cooling),
                            SkyMesh.mix(0xffdf71, SkyMesh.AMETHYST, cooling));
                }
            }
        }
    }

    private static Vec3d skid(Vec3d feet, Vec3d dir, int i, double u, double strength) {
        double offset = .68 * Math.sin(u * Math.PI) * Math.sin(i * 1.87) * (1 - Math.abs(i) * .25);
        Vec3d ray = rotate(dir, UP, HALF_ANGLE * (.25 * i + .17 * offset));
        double d = FlameSpell.REACH * (.57 + .43 * u);
        // The first bounce glances sideways at the floor and breaks up near the rim.
        double drop = 1 - smoothstep(u * 2);
        double hop = Math.sin(Math.PI * smoothstep((u - .43) / .57));
        return feet.add(ray.multiply(d)).add(0, .13 + strength * (.91 * drop + .46 * hop), 0);
    }

    /** The harmless breath beads up and floats off. The solid puddles and hot edges belong to damaging ground. */
    private static void coolBreath(InkFrame f, AreaEffectCloudEntity cloud, double age) {
        Vec3d centre = cloud.getEntityPos();
        if (!f.near(centre, 52)) return;
        double radius = cloud.getRadius();
        double fade = smoothstep(age / 6) * smoothstep((FlameSpell.CLOUD_LIFE - age) / 12);
        if (fade < .01 || radius <= 0) return;
        int n = f.embers() && f.near(centre, 25) ? 16 : 8;
        for (int i = 0; i < n; i++) {
            // Keep the first eight plumes in the same place at every particle setting.
            double seed = cloud.getId() * .49 + i * 8.78;
            double cycle = age / (21 + 14 * rnd(seed)) + rnd(seed + 1);
            double phase = cycle - Math.floor(cycle);
            double key = seed + Math.floor(cycle) * 2.81;
            double a = i * 2.39996 + .56 * rnd(key + 3);
            double distance = radius * (.22 + .69 * Math.sqrt(rnd(key + 2)));
            double size = fade * (.064 + .056 * rnd(key + 4));
            Vec3d at = centre.add(distance * Math.cos(a), .05, distance * Math.sin(a));
            double pool = size * Math.sin(Math.PI * phase);
            InkKit.spot(f, at.add(0, -.05, 0), pool * 1.58, pool, a, phase);
            double height = .47 + .51 * rnd(key + 5);
            for (int j = 0; j < 3; j++) {
                double t = (phase - j * .09) / .82;
                if (t <= 0 || t >= 1) continue;
                double turn = a + t * 4;
                double drift = t * .24;
                Vec3d p = at.add(Math.cos(turn) * drift, t * height, Math.sin(turn) * drift);
                double w = size * (1 - j * .31) * Math.sin(t * Math.PI);
                CopyFx.bead(f, p, new Vec3d(-drift * 2 * Math.sin(turn), 1, drift * 2 * Math.cos(turn)),
                        w, SkyMesh.INK, j == 0 ? 0xb29ec8 : SkyMesh.RIM);
            }
        }
    }

    private static void nozzle(InkFrame f, Vec3d mouth, Vec3d dir, Vec3d left, double size, double ticks, double seed) {
        if (size < .01) return;
        double beat = Math.PI * Math.max(0, ticks) / STROKE;
        double open = smoothstep((ticks + 2) / 2);
        double pressure = open * (.5 + .5 * Math.cos(2 * beat));
        double throat = (.29 + .1 * open + .12 * pressure) * size;
        cube(f.fire(), mouth.add(dir.multiply(.19)), throat, .55 * size, throat, heat(2 + size + pressure),
                seed, basis(dir, .78 + .3 * Math.sin(beat)));
        for (int arm = 0; arm < 3; arm++) {
            double angle = (arm + 1) * TAU / 3;
            Vec3d spoke = left.multiply(Math.sin(angle)).add(UP.multiply(Math.cos(angle)));
            double pump = arm == 2 ? pressure : open * (.5 + .5 * Math.cos(beat + arm * Math.PI));
            Vec3d joint = mouth.add(dir.multiply(.14)).add(spoke.multiply(size * (.4 + .07 * pump)));
            Vec3d tip = mouth.add(dir.multiply(.58 - .11 * pump)).add(spoke.multiply(size * (.19 + open * .16 + .18 * pump)));
            Vec3d[] collar = {spoke.crossProduct(dir), spoke, dir};
            InkKit.cube(f.ink(), joint, .46 * size, .23 * size, .48 * size, InkKit.GLOSS, seed + arm, collar, 1);
            Vec3d link = tip.subtract(joint);
            Vec3d[] axes = {collar[0], link.normalize(), collar[0].crossProduct(link.normalize())};
            InkKit.cube(f.ink(), joint.lerp(tip, .5), .31 * size, link.length() * size, .19 * size,
                    InkKit.INK, seed + arm, axes, 1);
            InkKit.cube(f.ink(), tip, .28 * size, .1 * size, .17 * size,
                    pump > .7 ? InkKit.VIOLET : InkKit.AMETHYST, seed + arm, axes, 1);
            cube(f.fire(), tip.subtract(spoke.multiply(.12 * size)), .18 * size, .13 * size, .11 * size,
                    heat(2 + 2 * pump), seed + arm, axes);
        }
    }

    /** A hot core that splits into embers partway through. The centre receives both strokes. */
    private record Jet(Vec3d start, Vec3d end, Vec3d left, int flank, double ticks, double spent,
                       double seed, boolean lens) implements InkFrame.Surface {
        private double pulse(double u) {
            double phase = (ticks - 8 * u) * Math.PI / STROKE;
            double pump = flank == 0 ? Math.cos(2 * phase) : flank * Math.cos(phase);
            return .25 * (1 + pump) * (1 + pump);
        }

        /** Push the central jet across the floor. Its sides spiral away with the alternating strokes. */
        private Vec3d at(double u, double pressure) {
            double wave = u * 11.6 - ticks * .56 + seed;
            double arc = Math.sin(u * Math.PI);
            double twist = flank == 0 ? .17 : .34;
            double y = u * .21 + arc * (.31 * pressure + twist * Math.sin(wave) - .28 * Math.abs(flank));
            return start.lerp(end, u).add(left.multiply(arc * twist * Math.cos(wave))).add(0, y + .09 * spent, 0);
        }

        private double width(Vec3d p, double u, double pressure) {
            double w = (flank == 0 ? .169 : .083) + .136 * pressure + .046 * Math.sin(Math.PI * u);
            // A thin flash traces all three rays on the first damaging tick. The fire
            // behind it swells from the mouth out before the coals skip off the floor.
            w *= .30 + .70 * smoothstep((ticks - u) / 2.3);
            double churn = Math.cos(u * 24 - ticks * 1.33 + seed);
            w *= (.89 + .25 * churn) * smoothstep((.91 + .08 * pressure - u) * 5);
            if (spent > 0) {
                w *= (1 - smoothstep(spent / 9)) * smoothstep((u + .20 - spent * .14) * 5);
                w *= lerp(1, smoothstep((.83 + churn - .19 * spent) * 1.5), smoothstep(spent / 1.7));
            }
            return lens ? w * smoothstep((p.length() - 1.17) / 1.46) : w;
        }

        // Seen along its length, a continuous jet occupies most of the frame. Let it break into
        // individual coals closer to the nozzle as the viewer approaches the fire.
        private double foreground(Vec3d p) {
            return lens ? smoothstep((6.4 - p.length()) / 2.6) : 0;
        }

        @Override public void emit(SkyMesh mesh) {
            SkyMesh.Joint last = null;
            boolean linked = false;
            Vec3d across = UP.crossProduct(end.subtract(start)).normalize();
            double reach = .73 - .43 * foreground(start);
            for (int i = 0; i <= 24; i++) {
                double u = .73 * i / 24.0, pressure = pulse(u);
                Vec3d p = at(u, pressure);
                double w = width(p, u, pressure);
                double close = foreground(p);
                double fracture = smoothstep((u - .31 + .22 * close) / (.30 - .11 * close));
                double pocket = smoothstep(.57 + .79 * Math.cos(31 * u - ticks * 1.4 + seed));
                w *= (1 - fracture * pocket) * smoothstep((reach - u) * 6);
                double k = u - .068 * pressure + .066 * Math.abs(flank);
                double quench = smoothstep((spent + .35 - 1.6 * u) / 1.85);
                double warmth = smoothstep((k - .10) / .42);
                int fire = SkyMesh.mix(0xffe989, 0xff5318, warmth);
                int edge = SkyMesh.mix(0xfffdd4, 0xff9c23, smoothstep((k - .16) / .42));
                double cool = Math.max(quench, smoothstep((k - .77) / .14));
                int tip = SkyMesh.mix(SkyMesh.AMETHYST, SkyMesh.INK, smoothstep((k - .87) / .13));
                int color = SkyMesh.mix(fire, tip, cool);
                if (w < .012 + .022 * close) {
                    if (linked) mesh.face(last.a(), last.b(), last.c(), last.d(), color);
                    linked = false;
                    last = null;
                    if (u >= reach) break;
                    continue;
                }
                SkyMesh.Joint next = SkyMesh.joint(p, across, UP, w, w * .76);
                if (last != null) {
                    // Wait for two rings before capping so an isolated ring never draws two coplanar faces.
                    if (!linked) mesh.face(last.d(), last.c(), last.b(), last.a(), color);
                    mesh.join(last, next, color, SkyMesh.mix(edge, SkyMesh.mix(tip, SkyMesh.RIM, .3), cool));
                    linked = true;
                }
                last = next;
            }
        }

        /** Textured coals ride the crest and break free as the moving flame changes direction. */
        private void embers(InkFrame f) {
            for (int i = 0; i < 12; i++) {
                double u = fract(ticks / 8.5 + i / 12.0 + seed);
                if (u * 8.5 < spent) continue;
                double pressure = pulse(u);
                Vec3d p = at(u, pressure);
                double w = width(p, u, pressure);
                if (w < .01) continue;
                Vec3d delta = at(u + .02, pressure).subtract(p);
                double close = foreground(p);
                double scatter = smoothstep((u - .29 + .22 * close) / (.52 - .21 * close));
                Vec3d pos = p.add(f.camera()).add(0, w * .48 + .32 * scatter * Math.sin(i * 2.38), 0)
                        .add(left.multiply(.39 * scatter * Math.cos(i * 1.81)));
                Vec3d[] axes = basis(delta, .74 * Math.sin(i + ticks * .21));
                double cool = u - .061 * pressure + .17 * spent;
                if (cool < .79) {
                    cube(f.fire(), pos, w * 1.64, w * 2.22, w * 1.4, heat(4.1 - 3.52 * cool), seed + i, axes);
                    double chip = close * scatter * w * .58 * smoothstep((.62 - u) * 6);
                    if (chip > .012) {
                        Vec3d off = p.add(f.camera()).add(0, .24 * scatter * Math.sin(i * 1.31), 0)
                                .subtract(left.multiply(.31 * scatter * Math.cos(i * 1.81)));
                        cube(f.fire(), off, chip, chip * 1.45, chip, ORANGE, seed - i, axes);
                    }
                } else {
                    InkKit.cube(f.ink(), pos, w * 1.4, w * 2.2, w * 1.23,
                            InkKit.cool((cool - .79) / .19), seed + i, axes, 1);
                }
                if (flank != 0 && i % 3 == 0 && spent < 3) {
                    // Peel away from the main jet in short hot curls, with air between successive bursts.
                    Vec3d at = pos.subtract(left.multiply(flank * u * 1.65));
                    Vec3d lean = delta.normalize().add(0, .34 + .9 * u, 0);
                    double fade = smoothstep((ticks - u) / 2.3) * (1 - smoothstep(spent / 3));
                    double size = Math.sin(u * Math.PI) * (.16 + w) * fade;
                    InkKit.coolingFlame(f, at, lean, size, 3.5 * size, seed + i, 1.05, .54 * fade);
                }
                if (f.embers() && i % 2 == 1) {
                    double rise = Math.sin(u * Math.PI);
                    Vec3d tip = pos.add(0, w + rise * (.22 + .63 * pressure), 0);
                    double s = w * rise * .56;
                    if (cool < .61) cube(f.fire(), tip, s, s * 2, s, ORANGE, seed + i, axes);
                    else InkKit.cube(f.ink(), tip, s, InkKit.GLOSS, seed + i, axes);
                }
            }
        }
    }
}
