package com.anton.elementalwands.client.blockink;

import static com.anton.elementalwands.client.blockfire.BlockFireKit.*;
import static com.anton.elementalwands.client.blockink.SkyMesh.*;

import com.anton.elementalwands.client.FirstWizardIntroClient;
import com.anton.elementalwands.entity.firstwizard.FirstWizardEntity;
import com.anton.elementalwands.entity.firstwizard.FirstWizardRules.Move;
import com.anton.elementalwands.entity.firstwizard.spell.FireballSpell;
import com.anton.elementalwands.entity.firstwizard.spell.HollowPurpleSpell;
import com.anton.elementalwands.entity.firstwizard.spell.MeteorSpell;
import com.anton.elementalwands.entity.firstwizard.spell.SkyShearSpell;
import net.minecraft.util.Arm;
import net.minecraft.util.math.Vec3d;

/**
 * Sparse drops of the intro's ink identify the otherwise unchanged player skin. During a cast, a smaller
 * current runs from the wand grip into the forming spell. The wound and its limbs live in {@link TendrilFx}.
 */
final class CopyFx {
    private CopyFx() {}

    /** Motes at a time (with full particles; a third of them when particles are reduced). */
    private static final int MOTES = 18;

    /** Camera-relative samples for the same mesh as the sky. Keep the first-person lens clear. */
    private record Bead(Vec3d position, Vec3d direction, double radius, int base, int edge) implements InkFrame.Surface {
        @Override public void emit(SkyMesh mesh) { mesh.drop(position, direction, radius, base, edge); }
    }

    static void bead(InkFrame f, Vec3d at, Vec3d velocity, double radius, int base, int edge) {
        Vec3d pos = at.subtract(f.camera());
        if (f.ink().lens) radius *= smoothstep((pos.length()-.4)/.8);
        if (radius > .001) f.surfaces().add(new Bead(pos, velocity.normalize(), radius, base, edge));
    }

    static void draw(InkFrame f, FirstWizardEntity copy) {
        float delta = f.delta();
        Vec3d feet = copy.getLerpedPos(delta);
        if (!f.near(feet, 96) || copy.isRemoved()) return;
        double t = f.now();
        // Keep the face clear on the lift. The first wisps rise around the body on the title card.
        double show = 1, free = 1;
        if (FirstWizardIntroClient.sceneCopy() == copy.getId()) {
            var scene = FirstWizardIntroClient.scene();
            t = FirstWizardIntroClient.skyTime(delta);
            double tick = FirstWizardIntroClient.sceneTime(delta);
            show = smoothstep((tick - scene.beat("title")) / 18);
            free = smoothstep((tick - scene.beat("return")) / 30);
            if (show == 0) return;
        }
        double seed = copy.getId() * 3.1;
        double age = copy.castAge(delta);
        double lift = WizardBody.lift(copy, delta);
        Vec3d body = feet.add(0, lift, 0);

        // Motes: each rises from somewhere on the body, drifting outward and slowly round it, and shrinks away above it.
        int motes = f.embers() ? MOTES : MOTES / 3;
        for (int i = 0; i < motes; i++) {
            double life = 2.6 + rnd(seed + i * 4.3) * 1.4, phase = t / life + rnd(seed + i * 6.1), u = fract(phase);
            double k = seed + i * 7.7 + Math.floor(phase) * 13.1;      // a new path each time round
            double turn = (.25 + .2 * rnd(k + 1)) * (i % 2 == 0 ? 1 : -1);
            double a = rnd(k) * TAU + t * turn;
            double r = .36 + .22 * rnd(k + 2) + .35 * u;
            double y = .15 + 1.6 * rnd(k + 3) + .9 * u;
            Vec3d p = body.add(Math.cos(a) * r, y, Math.sin(a) * r);
            double size = (.07 + .06 * rnd(k + 4)) * Math.sin(Math.PI * Math.min(1, u * 1.15));
            if (free < 1) size *= show * lerp(.72 * (1 - smoothstep((y - 1.22) / .28)), 1, free);
            double pick = rnd(k + 5);
            double tangent = r * turn * life;
            Vec3d velocity = v(.35*Math.cos(a) - tangent*Math.sin(a), .9, .35*Math.sin(a) + tangent*Math.cos(a));
            bead(f, p, velocity, size*.39, pick < .14 ? PLUM : TAR,
                    pick < .14 ? LILAC : pick < .33 ? AMETHYST : pick < .58 ? RIM : INK);
        }
        if (age >= 0 && copy.focus() != null) feed(f, copy, feet, age);
        // The change's ink (the seam, the strands, the socket, the melting arm, the swelling), then phase two's tentacles.
        ChangeFx.draw(f, copy);
        TendrilFx.draw(f, copy);
    }

    /** Follow the visible grips, including the staggered blade releases. Thornbite has its own braided vines. */
    private static void feed(InkFrame f, FirstWizardEntity copy, Vec3d feet, double age) {
        Move move = Move.byId(copy.castMove());
        if (move == null) return;
        double start = 0, end = copy.castRelease();
        Vec3d to;
        float delta = f.delta();
        double yaw = WizardBody.yaw(copy, delta);
        switch (move) {
            case FIREBALL -> to = feet.add(0, FireballSpell.formingHeight(copy.torn(), age / end), 0);
            case METEOR -> {
                end = MeteorSpell.TIMING.aimLock(); // the knot leaves before the meteor starts falling
                to = feet.add(0, MeteorSpell.KNOT, 0);
            }
            case GRAVITY_WELL -> to = feet.add(0, GravityWellFx.HOLD, 0);
            case SENTRY_BLOOM -> to = SentryBloomFx.cradle(feet, age);
            case SKY_SHEAR -> {
                int blade = 0;
                while (blade < SkyShearSpell.COUNT && age >= SkyShearSpell.leaves(blade)) blade++;
                if (blade == SkyShearSpell.COUNT) return;
                if (blade > 0) start = SkyShearSpell.leaves(blade - 1);
                end = SkyShearSpell.leaves(blade);
                to = SkyShearFx.grip(feet, WizardBody.forward(yaw), blade, age);
            }
            case HOLLOW_PURPLE -> {
                var orb = f.current(copy.getId(), HollowPurpleSpell.KIND, age);
                if (orb == null || orb.stage() != 0) return;
                Vec3d dir = orb.dir().normalize();
                Vec3d center = HollowPurpleSpell.formingCenter(feet, orb.auxPoint().y, dir, age);
                to = HollowPurpleFx.starPosition(center, dir, age, 1);
            }
            default -> { return; }
        }
        double strength = smoothstep((age - start) / 4) * smoothstep((end - age) / 3);
        if (strength <= .001) return;
        Vec3d hand = WizardBody.hand(copy, delta);
        Vec3d side = WizardBody.left(yaw).multiply(copy.getMainArm() == Arm.LEFT ? 1 : -1);
        Vec3d along = to.subtract(hand);
        double length = along.length();
        if (length < .15 || length > 8) return;

        // Bend around the head. Two pulses travel up the same curve and run into the spell before release.
        Vec3d bow = side.multiply(Math.min(.72, .24 * length)).add(0, .13, 0);
        int count = Math.clamp((int) (length * 4), 6, 18);
        for (int i = 0; i < count; i++) {
            double u = (i + .5) / count;
            double pulse = Math.pow(.5 + .5 * Math.cos(TAU * (u * 2 - (age - start) / 5)), 3);
            Vec3d pos = hand.lerp(to, u).add(bow.multiply(4 * u * (1 - u)));
            Vec3d dir = along.add(bow.multiply(4 - 8 * u));
            double width = (.044 + .049 * pulse) * strength;
            bead(f, pos, dir, width, mix(TAR, PLUM, pulse), mix(RIM, LILAC, pulse));
        }
    }
}
