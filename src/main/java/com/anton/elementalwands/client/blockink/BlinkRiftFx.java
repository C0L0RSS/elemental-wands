package com.anton.elementalwands.client.blockink;

import static com.anton.elementalwands.client.blockfire.BlockFireKit.*;
import static com.anton.elementalwands.client.blockink.SkyMesh.*;

import com.anton.elementalwands.entity.firstwizard.FirstWizardEffectEntity;
import com.anton.elementalwands.entity.firstwizard.FirstWizardEntity;
import com.anton.elementalwands.entity.firstwizard.spell.BlinkRiftSpell;
import net.minecraft.util.math.Vec3d;

/** The arms pry open a cut in the sky. Across the room three folds close, turn inside out and drain away. */
final class BlinkRiftFx {
    private static final int STEPS = 8;

    private BlinkRiftFx() {}

    /** {@link BlinkRiftSpell#POOL_KIND}: stage 0 folding shut, 1 the arrival. */
    static void pool(InkFrame f, FirstWizardEffectEntity e) {
        float delta = f.delta();
        Vec3d c = e.getLerpedPos(delta);
        double seed = e.getId() * 11.3;
        boolean forming = e.stage() == 0;
        if (forming && f.world().getEntityById(e.ownerId()) instanceof FirstWizardEntity owner) {
            Vec3d feet = owner.getLerpedPos(delta);
            if (f.near(feet, 128) && feet.squaredDistanceTo(c) > 4)
                slit(f, e, feet, WizardBody.forward(WizardBody.yaw(owner, delta)));
        }
        if (!f.near(c, 128)) return;
        double age = forming ? 0 : Math.max(0, e.stageAge(delta));
        double formed = forming ? e.formed(delta) : 1;
        double open = smoothstep(age / 5), sink = smoothstep((age - 3) / (BlinkRiftSpell.DRAIN - 4));
        double fill = (.1 + .66 * smoothstep(formed / .38) + .24 * open) * (1 - sink);
        InkKit.pool(f, c.add(0, .01, 0), e.size(), fill, seed);
        for (int i = 0; i < 3; i++) {
            double rise = smoothstep((formed - .07 * i) / .48);
            double close = smoothstep((formed - .21) / .79);
            double angle = seed + i * TAU / 3 + close + 1.3 * open + sink;
            double r = 1.03 - .87 * close + .97 * open;
            double height = 3.1 * rise * (1 - smoothstep((age - 1 - i) / 11));
            fold(f, c, angle, r, height, e.size() * fill, close - open, seed + i);
        }
        if (!forming) {
            column(f, c, 1.75 * open * (1 - sink), .37 * (1 - sink), seed);
            if (f.embers()) spray(f, c, age, seed);
        }
    }

    /** The opening is ahead of the chest, all the way through to the face and the reaching middle arm. */
    private static void slit(InkFrame f, FirstWizardEffectEntity e, Vec3d feet, Vec3d forward) {
        double age = e.age(f.delta());
        double open = smoothstep((age - 2) / 7), length = 1.64 * smoothstep(age / 4);
        if (length < .05) return;
        Vec3d c = feet.add(forward.multiply(1.05)).add(0, 1.75, 0);
        Vec3d side = WindInk.side(forward);
        for (int sign = -1; sign <= 1; sign += 2) {
            Vec3d tip = f.tip(e, sign < 0 ? 0 : 2);
            Vec3d[] rim = new Vec3d[STEPS + 1], back = new Vec3d[STEPS + 1];
            for (int j = 0; j <= STEPS; j++) {
                double u = 2.0 * j / STEPS - 1;
                double shape = 1 - Math.abs(u);
                double gap = (.08 + .95 * open) * (1 - u * u);
                Vec3d p = c.add(side.multiply(sign * gap + .26 * u)).add(0, u * length, 0);
                if (tip != null && j == STEPS / 2)
                    p = p.lerp(tip, .77 * (1 - smoothstep((tip.distanceTo(p) - .16) / .52)));
                double w = (.24 + .27 * open) * (.06 + shape);
                rim[j] = p.subtract(f.camera());
                back[j] = rim[j].add(side.multiply(sign * w)).subtract(forward.multiply(w * (.9 + .48 * u)));
            }
            f.surfaces().add(new Fold(rim, back, f.ink().lens, f.now() * 6 + sign, open));
        }
    }

    /** The same wet edge swings out and around the copy as it steps through at the other end. */
    private static void fold(InkFrame f, Vec3d c, double angle, double radius, double height, double wet, double flash, double seed) {
        if (height < .05) return;
        Vec3d[] rim = new Vec3d[STEPS + 1], back = new Vec3d[STEPS + 1];
        for (int j = 0; j <= STEPS; j++) {
            double u = j / (double) STEPS;
            double bow = Math.sin(u * Math.PI);
            double a = angle + u * 1.36 - .62 * bow;
            double r = radius * (.64 + .35 * bow) + .17 * u;
            double w = (.19 + .36 * bow - .16 * u) * smoothstep(height);
            // Bury both corners under the moving pool, even as its rim retreats beneath the last fold.
            double stem = smoothstep(u / .31);
            r = lerp(Math.min(r, .72 * wet), r, stem);
            w = lerp(Math.min(w, .41 * wet), w, stem);
            Vec3d radial = new Vec3d(Math.cos(a), 0, Math.sin(a));
            rim[j] = c.subtract(f.camera()).add(radial.multiply(r)).add(0, .012 + u * height, 0);
            back[j] = rim[j].add(WindInk.side(radial).multiply(w)).subtract(radial.multiply(w * .34));
        }
        f.surfaces().add(new Fold(rim, back, f.ink().lens, f.now() * 7 + seed, flash));
    }

    /** Camera-relative ribbons cut directly from the intro painting. Keep the opening clear near the lens. */
    private record Fold(Vec3d[] rim, Vec3d[] back, boolean lens, double time, double flash) implements InkFrame.Surface {
        @Override public void emit(SkyMesh m) {
            for (int j = 0; j < STEPS; j++) {
                Vec3d a = rim[j], b = rim[j + 1];
                if (lens && Math.min(a.lengthSquared(), b.lengthSquared()) < 1.5) continue;
                double u = j / (double) STEPS, v = .06 + .84 * u;
                double wave = .5 + .5 * Math.cos(u * TAU - time);
                int tint = mix(0x9f91bf, 0xffffff, wave);
                m.skin(a, .07, v, 0xffffff);
                m.skin(b, .07, v + .84 / STEPS, 0xffffff);
                m.skin(back[j + 1], .23, v + .84 / STEPS, tint);
                m.skin(back[j], .23, v, tint);
                double w = .013 + .036 * Math.sin((u + .5 / STEPS) * Math.PI);
                int shine = mix(AMETHYST, LILAC, flash * wave);
                m.link(a, b, X, w, w * .87, mix(PLUM, AMETHYST, flash * .8), shine);
            }
        }
    }

    /** {@link BlinkRiftSpell#DEPART_KIND}: the abandoned silhouette buckles into its pool. */
    static void depart(InkFrame f, FirstWizardEffectEntity e) {
        float delta = f.delta();
        Vec3d c = e.getLerpedPos(delta);
        if (!f.near(c, 128)) return;
        double seed = e.getId() * 5.7, age = Math.max(0, e.age(delta));
        double down = smoothstep(age / 8);
        column(f, c, 2.6 * (1 - down), .45 - .17 * down, seed);
        double fill = (.4 + .6 * smoothstep(age / 5)) * (1 - smoothstep((age - 7) / (e.life() - 7.0)));
        InkKit.pool(f, c.add(0, .01, 0), e.size(), fill, seed);
        if (f.embers()) spray(f, c, age, seed);
    }

    private static void column(InkFrame f, Vec3d c, double height, double radius, double seed) {
        if (height < .06) return;
        for (int j = 0; j < 5; j++) {
            double u = (j + .5) / 5;
            double yaw = f.now() * 4 + seed + u * 2.5;
            double r = radius * (.95 - .39 * u);
            Vec3d p = c.add(.1 * Math.cos(yaw), u * height, .1 * Math.sin(yaw));
            InkKit.cube(f.ink(), p, r * 2, height * .24, r * 1.72, j == 4 ? InkKit.RIM : InkKit.GLOSS,
                    seed + j * 3, yawAxes(yaw), 1);
        }
    }

    /** Small tapered drops kicked off the lip. The last one falls back before the pool drains. */
    private static void spray(InkFrame f, Vec3d c, double age, double seed) {
        for (int i = 0; i < 8; i++) {
            double key = seed + i * 3.1;
            double u = age / (8 + 6 * rnd(key));
            if (u >= 1) continue;
            double a = key * 2.1, h = (.53 + .63 * rnd(key + 1));
            Vec3d side = new Vec3d(Math.cos(a), 0, Math.sin(a));
            Vec3d p = c.add(side.multiply(.24 + .93 * u)).add(0, .07 + 4 * u * (1 - u) * h, 0);
            Vec3d velocity = side.multiply(.93).add(0, 4 * h * (1 - 2 * u), 0);
            CopyFx.bead(f, p, velocity, (.05 + .06 * rnd(key + 2)) * Math.sin(Math.PI * u), TAR, RIM);
        }
    }
}
