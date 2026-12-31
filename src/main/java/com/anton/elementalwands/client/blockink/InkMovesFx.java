package com.anton.elementalwands.client.blockink;

import static com.anton.elementalwands.client.blockfire.BlockFireKit.*;
import static com.anton.elementalwands.client.blockink.SkyMesh.*;

import com.anton.elementalwands.entity.firstwizard.FirstWizardEffectEntity;
import com.anton.elementalwands.entity.firstwizard.spell.LeapSpell;
import com.anton.elementalwands.entity.firstwizard.spell.PhaseChange;
import com.anton.elementalwands.entity.firstwizard.spell.SlamSpell;
import com.anton.elementalwands.entity.firstwizard.spell.SweepSpell;
import com.anton.elementalwands.entity.firstwizard.spell.Tendrils;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

/** Ink thrown by a moving weapon. The cut always trails the strike, never paints the next hit on the floor. */
final class InkMovesFx {
    private InkMovesFx() {}

    /** Pressure runs back down the split from the hammer head. */
    static void slam(InkFrame f, FirstWizardEffectEntity e) {
        if (e.stage() < 1 || !f.near(e.getEntityPos(), 128)) return;
        // The server has sent the locked shaft. Strike and spit on the very same
        // cast frame as the hammer, even if the impact packet is a tick behind.
        double age = e.age(f.delta()) - SlamSpell.TIMING.release();
        if (age < 0 || age >= 13) return;
        Vec3d start = e.getEntityPos().add(e.dir().multiply(SlamSpell.START)), end = e.auxPoint();
        double reach = start.distanceTo(end);
        Vec3d along = e.dir(), side = new Vec3d(along.z, 0, -along.x);
        double drain = 1 - smoothstep((age - 3) / 9);
        if (drain > .01 && reach > .1 && supported(f, start)) {
            f.surfaces().add(new InkFloor.Wake(start.subtract(f.camera()), along, side, reach,
                    .47, drain, f.now()));
        }
        int n = Math.max(3, (int) Math.ceil(reach * 1.34));
        for (int i = 0; i < n; i++) {
            double seed = e.getId() + i * 7.1;
            double u = (i + .72 * rnd(seed)) / n;
            Vec3d ray = side.multiply(i % 2 == 0 ? 1 : -1).add(along.multiply(.61 * rnd(seed + 7) - .35)).normalize();
            Vec3d at = start.lerp(end, u).add(ray.multiply(.23));
            if (!supported(f, at)) continue;
            double t = age - (1 - u) * 1.42;
            if (t < 0) continue;
            double force = .58 + .41 * u;
            spray(f, at, ray, t, force, seed);
            if (f.embers()) flick(f, at, ray, t, 1.26 * force, seed + .87);
            // A pair of high spits from the inner shaft, visible when the tip is already behind the viewer.
            if (i == n / 4 || i == n / 2) flick(f, at, ray, t, 1.53, seed + 2.33);
        }
        if (supported(f, end)) impact(f, end, age, 1.5, e.getId());
    }

    static void sweep(InkFrame f, FirstWizardEffectEntity e) {
        boolean opening = PhaseChange.RING_KIND.equals(e.kind());
        if (e.stage() < (opening ? 1 : 2) || !f.near(e.getEntityPos(), 128)) return;
        double age = e.stageAge(f.delta()), aim = Tendrils.angle(e.dir());
        int duration = opening ? PhaseChange.SWEEP : SweepSpell.SWING;
        if (age <= 0 || age > duration + 13) return;
        if (age < duration + 3) {
            Vec3d pivot = e.getEntityPos().subtract(f.camera());
            f.surfaces().add(new SweepCut(pivot, opening, aim, age, duration));
        }
        // The spray leaves tangentially, continuing on after the weapon has gone.
        for (int i = Math.max(0, (int) (age - 13)); i < duration && i < age; i++) {
            boolean inner = i % 3 == 1;
            if (!inner && !f.embers()) continue;
            double seed = e.getId() + i * 5.7;
            Vec3d ray = Tendrils.dir(sweepAngle(opening, aim, i));
            Vec3d velocity = new Vec3d(-ray.z, 0, ray.x).multiply(SweepSpell.woundSide());
            double radius = (inner ? .33 : .65) + .3 * rnd(seed);
            Vec3d at = e.getEntityPos().add(ray.multiply(Tendrils.REACH * radius));
            if (supported(f, at)) flick(f, at, velocity, age - i, inner ? 1.16 : .8, seed);
        }
    }

    private static double sweepAngle(boolean opening, double aim, double t) {
        return opening ? PhaseChange.angleAt(PhaseChange.SWEEP_FROM + t, aim, SweepSpell.woundSide())
                : SweepSpell.angleAt(SweepSpell.TIMING.release() + t, aim, SweepSpell.woundSide());
    }

    /** Two short cuts of ink. Sample the server curve in continuous time so a low frame rate cannot leave gaps. */
    private record SweepCut(Vec3d pivot, boolean opening, double aim, double age, int duration) implements InkFrame.Surface {
        @Override public void emit(SkyMesh mesh) {
            double stop = Math.min(age, duration);
            double head = sweepAngle(opening, aim, stop);
            double tail = sweepAngle(opening, aim, Math.max(0, age - 3));
            if (Math.abs(head - tail) < .008) return;
            double strength = smoothstep(Math.abs(head - tail) / .46) * (1 - smoothstep((age - duration) / 3));
            for (int band = 0; band < 2; band++) {
                Vec3d outside = null, inside = null;
                int steps = 16;
                for (int i = 0; i <= steps; i++) {
                    double v = i / (double) steps, fade = 1 - v;
                    double a = lerp(head, tail, v * (band == 0 ? 1 : .57));
                    Vec3d ray = Tendrils.dir(a);
                    double r = band == 0 ? Tendrils.REACH - .09 - v * .6 : 5.84 - v * 1.6;
                    double width = (band == 0 ? 1.85 : 1.25) * strength * fade * fade;
                    double lift = .23 + .17 * Math.sin(v * Math.PI) + .065 * Math.sin(a * 5);
                    Vec3d edge = pivot.add(ray.multiply(r)).add(0, lift, 0);
                    Vec3d fold = pivot.add(ray.multiply(r - width)).add(0, .12 + .08 * v, 0);
                    if (outside != null) {
                        double u = v - 1. / steps;
                        mesh.skin(outside, u * .5, .80, 0xffffff);
                        mesh.skin(inside, u * .5, .13, 0xa89bc0);
                        mesh.skin(fold, v * .5, .13, 0xa89bc0);
                        mesh.skin(edge, v * .5, .80, 0xffffff);
                        double w = (band == 0 ? .085 : .047) * strength;
                        mesh.link(outside, edge, UP, w * (fade + 1. / steps), w * fade, mix(RIM, AMETHYST, fade),
                                mix(AMETHYST, 0xf3deff, fade));
                    }
                    inside = fold;
                    outside = edge;
                }
            }
        }
    }

    /** Each planted claw loads its own print, kicks free, then catches the landing on a different bearing. */
    static void leap(InkFrame f, FirstWizardEffectEntity e) {
        if (e.stage() < 1) return;
        double tick = e.age(f.delta());
        boolean landing = e.stage() >= 2 && tick >= LeapSpell.lands();
        Vec3d at = landing ? e.getEntityPos() : e.auxPoint();
        double age = tick - (landing ? LeapSpell.lands() : LeapSpell.TIMING.release());
        if (!f.near(at, 128) || (landing ? age < 0 || age >= 13 : age < -6 || age > 10)) return;
        Vec3d forward = TendrilMoves.leapForward(e);
        if (landing && supported(f, at)) impact(f, at, age, 2.07, e.getId());
        for (int arm = 0; arm < 3; arm++) {
            Vec3d ray = TendrilMoves.leapRay(forward, arm);
            Vec3d tip = at.add(ray.multiply(landing ? LeapSpell.RADIUS : TendrilMoves.plantRadius(arm)));
            if (!supported(f, tip)) continue;
            double seed = e.getId() + arm * 13.7;
            double fill = smoothstep((age + (landing ? 2 : 5.5 - arm)) / 3) * (1 - smoothstep((age - 2) / 7));
            InkKit.pool(f, tip.add(0, .015, 0), landing ? .62 : .43, fill, seed);
            if (age < 0) continue;
            Vec3d dir = landing ? ray : forward.negate();
            Vec3d side = new Vec3d(dir.z, 0, -dir.x);
            for (int i = -1; i <= 1; i++) {
                Vec3d out = dir.add(side.multiply(.86 * i)).normalize();
                double force = (landing ? 1.13 : .92) * (i == 0 ? 1.15 : .75);
                spray(f, tip, out, age, force, seed + 3.2 * i);
            }
            if (f.embers()) flick(f, tip, dir, age, landing ? 1.28 : .9, seed);
        }
    }

    private static void impact(InkFrame f, Vec3d at, double age, double radius, double seed) {
        double fill = smoothstep((age + 2) / 5) * (1 - smoothstep((age - 4) / 9));
        InkKit.pool(f, at.add(0, .018, 0), radius, fill, seed);
        for (int i = 0; i < 8; i++) {
            Vec3d ray = Tendrils.dir((i + rnd(seed + i) * .47) * TAU / 8 + seed);
            Vec3d rim = at.add(ray.multiply(radius * .38));
            spray(f, rim, ray, age, .83 + .54 * rnd(seed + i), seed + 3.8 * i);
            if (f.embers()) flick(f, rim, ray, age, 1.34, seed + i);
        }
    }

    /** A short, curling sheet pulled out of the floor. Its crest follows a falling droplet. */
    private static void spray(InkFrame f, Vec3d at, Vec3d dir, double age, double force, double seed) {
        double u = age / (force * (6 + 2.4 * rnd(seed)));
        if (u >= 1) return;
        double reach = force * (1.08 + rnd(seed + 2.7));
        double height = force * (.68 + .78 * rnd(seed + 1.1));
        double h = height * 4 * (.15 + .85 * u) * (.85 - .85 * u);
        Vec3d side = new Vec3d(dir.z, 0, -dir.x);
        Vec3d root = at.subtract(f.camera()).add(0, .035, 0);
        Vec3d a = root.add(dir.multiply(reach * u * u * .65));
        Vec3d b = root.add(dir.multiply(reach * u * .44)).add(0, h * .85, 0);
        Vec3d c = root.add(dir.multiply(reach * (.32 + u * .68))).add(0, h, 0)
                .add(side.multiply((rnd(seed + 5.5) - .5) * reach * .74));
        double w = force * (.19 + .17 * rnd(seed + .35)) * (1 - u);
        if (f.ink().lens) w *= smoothstep((c.length() - .45) / 1.25);
        if (w > .01) f.surfaces().add(new Sheet(a, b, c, side, w, u));
    }

    private record Sheet(Vec3d root, Vec3d bend, Vec3d crest, Vec3d side, double width, double age) implements InkFrame.Surface {
        @Override public void emit(SkyMesh mesh) {
            SkyMesh.Joint last = null;
            for (int i = 0; i <= 5; i++) {
                double k = i / 5., w = width * (1 - k * k);
                Vec3d a = root.lerp(bend, k), b = bend.lerp(crest, k);
                Vec3d normal = b.subtract(a).crossProduct(side).normalize();
                Joint joint = joint(a.lerp(b, k), side, normal, w, .44 * w);
                if (last != null) {
                    double hot = k * (1 - age);
                    mesh.join(last, joint, mix(TAR, PLUM, k), mix(RIM, LILAC, hot * hot));
                }
                last = joint;
            }
        }
    }

    /** A drop thrown in the direction of the stroke. Stretch it along its velocity, then let it soak in. */
    private static void flick(InkFrame f, Vec3d at, Vec3d dir, double age, double force, double seed) {
        double flight = (5 + 3 * rnd(seed)) * force;
        double u = age / flight, distance = force * (.8 + 1.15 * rnd(seed + .6));
        double size = (.08 + .07 * rnd(seed + 1.1)) * force;
        if (u < 1) {
            double rise = .053 * flight * flight;
            Vec3d p = at.add(dir.multiply(distance * u)).add(0, size + rise * u * (1 - u), 0);
            Vec3d velocity = dir.multiply(distance).add(0, rise * (1 - 2 * u), 0);
            CopyFx.bead(f, p, velocity, size * .48, SkyMesh.TAR, rnd(seed + 2) < .18 ? SkyMesh.AMETHYST : SkyMesh.RIM);
        } else if (age < flight + 3) {
            Vec3d p = at.add(dir.multiply(distance));
            if (!supported(f, p)) return;
            double soak = (age - flight) / 3;
            double w = size * (1 - smoothstep(soak));
            InkKit.spot(f, p, w * 1.2, w * .7, Tendrils.angle(dir), soak);
        }
    }

    private static boolean supported(InkFrame f, Vec3d at) {
        return !f.world().getBlockState(BlockPos.ofFloored(at.x, at.y - .04, at.z)).isAir();
    }
}
