package com.anton.elementalwands.client.blockink;

import static com.anton.elementalwands.client.blockfire.BlockFireKit.*;

import com.anton.elementalwands.entity.firstwizard.FirstWizardEffectEntity;
import com.anton.elementalwands.entity.firstwizard.FirstWizardEntity;
import com.anton.elementalwands.entity.firstwizard.spell.FlameSpell;
import com.anton.elementalwands.entity.firstwizard.spell.LeapSpell;
import com.anton.elementalwands.entity.firstwizard.spell.PhaseChange;
import com.anton.elementalwands.entity.firstwizard.spell.SlamSpell;
import com.anton.elementalwands.entity.firstwizard.spell.SweepSpell;
import com.anton.elementalwands.entity.firstwizard.spell.Tendrils;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

/** Ink shed where the limbs touch down, and the breath through the striker's square tip. */
final class InkMovesFx {
    private InkMovesFx() {}

    /** The hammer drives ink to either side of its shaft. Most of it collects under the heavy end. */
    static void slam(InkFrame f, FirstWizardEffectEntity e) {
        if (e.stage() < 2 || !f.near(e.getEntityPos(), 128)) return;
        double age = e.stageAge(f.delta());
        if (age < 0 || age >= 13) return;
        Vec3d start = e.getEntityPos().add(e.dir().multiply(SlamSpell.START)), end = e.auxPoint();
        double heading = Tendrils.angle(e.dir());
        double length = start.distanceTo(end);
        int count = Math.max(1, (int) Math.ceil(Math.min(length, SlamSpell.LENGTH)));
        for (int i = 0; i < count; i++) {
            double seed = e.getId() + i * 7.1;
            double along = (i + .5) / count;
            Vec3d[] axes = yawAxes(heading + .36 * (rnd(seed + .8) - .5));
            Vec3d side = axes[2].multiply(i % 2 == 0 ? 1 : -1);
            Vec3d at = start.lerp(end, along).add(side.multiply(.13 * rnd(seed + 1)));
            if (!supported(f, at)) continue;
            double weight = (1 - smoothstep((age - 2) / 9)) * (.6 + .4 * rnd(seed));
            InkKit.cube(f.ink(), at.add(0, .028, 0), length / count * weight, .05, (.21 + .45 * along) * weight,
                    InkKit.INK, seed, axes, 1);
            flick(f, at, side, age, 1, seed);
            if (f.embers()) flick(f, at, side.multiply(-1), age, .8, seed + 3);
        }
        if (supported(f, end)) impact(f, end, age, .94, e.getId());
    }

    /** Short broken scuffs follow the braid. Sample past half-ticks so the trail is independent of frame rate. */
    static void sweep(InkFrame f, FirstWizardEffectEntity e) {
        boolean opening = PhaseChange.RING_KIND.equals(e.kind());
        if (e.stage() < (opening ? 1 : 2) || !f.near(e.getEntityPos(), 128)) return;
        double age = e.stageAge(f.delta()), aim = Tendrils.angle(e.dir());
        int duration = opening ? PhaseChange.SWEEP : SweepSpell.SWING;
        for (int i = Math.max(0, (int) ((age - 9) * 2)); i < duration * 2 && i * .5 < age; i++) {
            double t = i * .5, since = age - t;
            boolean spray = f.embers() && i % 2 == 0 && since >= .5;
            if (!spray && since >= 4) continue;
            double a = sweepAngle(opening, aim, t), b = sweepAngle(opening, aim, Math.min(t + .5, age));
            Vec3d[] axes = yawAxes((a + b) * .5);
            double seed = e.getId() + i * 5.7;
            for (int band = 0; band < 2; band++) {
                if (band == 1 && since >= 2.5) continue;
                double radius = Tendrils.REACH * (band == 0 ? .94 - .02 * rnd(seed) : .5 + .16 * rnd(seed));
                double length = 2 * radius * Math.abs(Math.sin((b - a) * .5));
                if (length < .03) continue;
                Vec3d at = e.getEntityPos().add(axes[0].multiply(radius));
                if (!supported(f, at)) continue;
                double fade = 1 - smoothstep(since / (band == 0 ? 4 : 2.5));
                if (fade > .01) {
                    InkKit.cube(f.ink(), at.add(0, .026, 0), (.1 + .12 * rnd(seed + band)) * fade, .04,
                            length * (.55 + .4 * rnd(seed + 1)) * fade, since < .7 ? InkKit.GLOSS : InkKit.INK, seed, axes, 1);
                }
                if (band == 0 && spray)
                    flick(f, at, axes[2].multiply(SweepSpell.woundSide()), since - .5, .65, seed);
            }
        }
    }

    private static double sweepAngle(boolean opening, double aim, double t) {
        return opening ? PhaseChange.angleAt(PhaseChange.SWEEP_FROM + t, aim, SweepSpell.woundSide())
                : SweepSpell.angleAt(SweepSpell.TIMING.release() + t, aim, SweepSpell.woundSide());
    }

    /** Three small prints at push-off. On landing the claws catch with a heavier ripple under the body. */
    static void leap(InkFrame f, FirstWizardEffectEntity e) {
        if (e.stage() < 1) return;
        boolean landing = e.stage() == 3;
        Vec3d at = landing ? e.getEntityPos() : e.auxPoint();
        double age = landing ? e.stageAge(f.delta()) : e.age(f.delta()) - LeapSpell.TIMING.release();
        if (!f.near(at, 128) || (landing ? age < 0 || age >= 13 : age < -4 || age > 10)) return;
        Vec3d forward = TendrilMoves.leapForward(e);
        if (landing && supported(f, at)) impact(f, at, age, 1.35, e.getId());
        for (int arm = 0; arm < 3; arm++) {
            Vec3d ray = TendrilMoves.leapRay(forward, arm);
            Vec3d tip = at.add(ray.multiply(landing ? LeapSpell.RADIUS : TendrilMoves.plantRadius(arm)));
            if (!supported(f, tip)) continue;
            double seed = e.getId() + arm * 13.7;
            double fill = smoothstep((age + (landing ? 1 : 4 - arm * .5)) / 4) * (1 - smoothstep((age - 2) / 7));
            InkKit.pool(f, tip.add(0, .01, 0), landing ? .5 : .34, fill, seed);
            if (age >= 0) flick(f, tip, landing ? ray : forward.multiply(-1), age, landing ? 1.05 : .7, seed);
        }
    }

    private static void impact(InkFrame f, Vec3d at, double age, double radius, double seed) {
        double fill = smoothstep((age + 1) / 5) * (1 - smoothstep((age - 4) / 9));
        InkKit.pool(f, at.add(0, .01, 0), radius, fill, seed);
        for (int i = 0; i < (f.embers() ? 12 : 5); i++)
            flick(f, at, Tendrils.dir(i * 2.4 + seed), age, 1.25, seed + i);
    }

    /** A drop thrown in the direction of the stroke. Stretch it along its velocity, then let it soak in. */
    private static void flick(InkFrame f, Vec3d at, Vec3d dir, double age, double force, double seed) {
        double flight = (5 + 3 * rnd(seed)) * force;
        double u = age / flight, distance = force * (.8 + 1.15 * rnd(seed + .6));
        double size = (.08 + .07 * rnd(seed + 1.1)) * force;
        if (u < 1) {
            double rise = .036 * flight * flight;
            Vec3d p = at.add(dir.multiply(distance * u)).add(0, size + rise * u * (1 - u), 0);
            Vec3d velocity = dir.multiply(distance).add(0, rise * (1 - 2 * u), 0);
            CopyFx.bead(f, p, velocity, size * .48, SkyMesh.TAR, rnd(seed + 2) < .18 ? SkyMesh.AMETHYST : SkyMesh.RIM);
        } else if (age < flight + 3) {
            Vec3d p = at.add(dir.multiply(distance));
            if (!supported(f, p)) return;
            double w = size * (1 - smoothstep((age - flight) / 3));
            InkKit.cube(f.ink(), p.add(0, .021, 0), w * 2.4, .04, w * 1.4, InkKit.INK, seed, yawAxes(Tendrils.angle(dir)), 1);
        }
    }

    private static boolean supported(InkFrame f, Vec3d at) {
        return !f.world().getBlockState(BlockPos.ofFloored(at.x, at.y - .04, at.z)).isAir();
    }

    static void flame(InkFrame f, FirstWizardEffectEntity e) {
        float delta = f.delta();
        Entity owner = f.world().getEntityById(e.ownerId());
        if (!(owner instanceof FirstWizardEntity copy)) return;
        double t = f.now(), seed = e.getId() * 3.3;
        Vec3d dir = e.dir();
        if (dir.lengthSquared() < 1e-6) return;
        dir = dir.normalize();
        Vec3d mouth = TendrilMoves.flameMouth(copy.getLerpedPos(delta), dir);
        if (!f.near(mouth, 128)) return;
        Vec3d down = dir.add(0, -.12, 0).normalize();
        if (e.stage() == 0) {
            double formed = e.formed(delta);
            for (int i = 0; i < 5; i++) {
                Vec3d d = rotate(sphereDir(i, 5), UP, t * 2 + seed);
                InkKit.coolingFlame(f, mouth, d.add(dir).normalize(), .18 + .2 * formed, .3 + .4 * formed, seed + i, 1, .55);
            }
            return;
        }
        double age = e.stageAge(delta);
        double on = e.stage() == 1 ? smoothstep(age / 3) : 1 - smoothstep(age / 8);
        if (on <= .02) return;
        double reach = (FlameSpell.REACH - .8) * on, half = Math.toRadians(FlameSpell.HALF_ANGLE);
        Vec3d side = new Vec3d(-dir.z, 0, dir.x);
        // Tongues fanned across the cone, each one the block-fire flame cooling to purple tips and ink.
        int tongues = 11;
        for (int i = 0; i < tongues; i++) {
            double k = (i + .5) / tongues - .5, spread = k * 2 * half * (.85 + .15 * Math.sin(t * 6 + i));
            Vec3d d = down.multiply(Math.cos(spread)).add(side.multiply(Math.sin(spread))).normalize().add(0, .05 * Math.sin(t * 5 + i * 2), 0);
            double len = reach * (.75 + .25 * noise(t * 3 + i * 1.7 + seed));
            InkKit.coolingFlame(f, mouth.add(d.multiply(.25)), d, .5 + .15 * Math.abs(k) * 4, len * .55, seed + i * 7, 1, .45);
            InkKit.coolingFlame(f, mouth.add(d.multiply(len * .45)), d.add(0, .08, 0).normalize(), .9, len * .55, seed + i * 7 + 3, .8, .3);
        }
        // Where it licks the floor: low flame and scorched ink along the cone.
        for (int i = 0; i < 6; i++) {
            double k = (i + .5) / 6, spread = (rnd(seed + i) - .5) * 2 * half;
            Vec3d at = new Vec3d(mouth.x, copy.getY() + .05, mouth.z).add(dir.multiply(Math.cos(spread) * reach * (.35 + .6 * k))).add(side.multiply(Math.sin(spread) * reach * (.35 + .6 * k)));
            InkKit.coolingFlame(f, at, UP, .35, .55 * on, seed + i * 13, .8, .4);
        }
        if (e.stage() == 2) {
            // Spent: the cooled breath hangs as ink and purple where the cone was (the cloud a bottle collects).
            for (int i = 0; i < 6; i++) {
                double u = fract(age / 20 + i / 6.0);
                Vec3d p = mouth.add(dir.multiply(2 + i * 1.1)).add(0, u * 1.2, 0);
                InkKit.cube(f.ink(), p, .35 * (1 - u), i % 2 == 0 ? InkKit.PURPLE : InkKit.INK, seed + i, tumble(seed + i, t, 1.5));
            }
        }
    }
}
