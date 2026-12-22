package com.anton.elementalwands.client.blockink;

import static com.anton.elementalwands.client.blockfire.BlockFireKit.*;

import com.anton.elementalwands.client.renderer.InkBloomRenderer;
import com.anton.elementalwands.client.renderer.InkBloomRenderer.Pose;
import com.anton.elementalwands.entity.firstwizard.FirstWizardEffectEntity;
import com.anton.elementalwands.entity.firstwizard.FirstWizardEntity;
import com.anton.elementalwands.entity.firstwizard.InkBloomEntity;
import com.anton.elementalwands.entity.firstwizard.spell.SentryBloomSpell;
import com.google.common.collect.MapMaker;
import java.util.List;
import java.util.Map;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

/** The lobbed bud, petal drips, seeds, healing transfer and break. The living flower has its own renderer. */
final class SentryBloomFx {
    private SentryBloomFx() {}

    // The bud has no hitbox. Clear the floating host's face, then ease onto the lob before its apex.
    private static final double LIFT = .83;
    // The flower despawns as it breaks. Keep seven numbers on its short-lived effect, never a world or entity.
    private static final Map<FirstWizardEffectEntity, Pose> LAST_POSE = new MapMaker().weakKeys().makeMap();

    static Vec3d cradle(Vec3d feet, double age) {
        double lift = smoothstep(age / 9), lower = smoothstep((age - 9) / 4);
        double toss = smoothstep((age - 13) / (SentryBloomSpell.TIMING.release() - 13));
        double height = lerp(2.19 + 1.85 * lift - .77 * lower, SentryBloomSpell.BUD_HEIGHT + LIFT, toss);
        return feet.add(0, height, 0);
    }

    private static Vec3d flight(FirstWizardEffectEntity e, double k) {
        return SentryBloomSpell.lob(e.auxPoint(), e.dir(), k).add(0, LIFT * (1 - smoothstep(k * 5)), 0);
    }

    /** The flanks cup the seed and the middle whip launches it from below. */
    static Vec3d budGrip(Vec3d feet, Vec3d forward, int arm, double age) {
        double r = SentryBloomSpell.formingRadius(age / SentryBloomSpell.TIMING.release());
        Vec3d mid = cradle(feet, age);
        if (arm == 1) return mid.subtract(forward.multiply(.82 * r)).add(0, -.57 * r, 0);
        return mid.add(UP.crossProduct(forward).multiply((1 - arm) * .79 * r)).add(0, -.19 * r, 0);
    }

    /** {@link SentryBloomSpell#BUD_KIND}: stage 0 forming over the head, 1 lobbed. */
    static void bud(InkFrame f, FirstWizardEffectEntity e) {
        float delta = f.delta();
        double seed = e.getId() * 7.3, t = f.now();
        if (e.stage() == 0) {
            Entity owner = f.world().getEntityById(e.ownerId());
            Vec3d feet = owner != null ? owner.getLerpedPos(delta) : e.getLerpedPos(delta).subtract(0, SentryBloomSpell.BUD_HEIGHT, 0);
            double formed = e.formed(delta), r = SentryBloomSpell.formingRadius(formed);
            Vec3d c = cradle(feet, e.age(delta));
            if (!f.near(c, 160)) return;
            double open = Math.sin(formed * Math.PI);
            draw(f, c, UP, r, smoothstep((formed - .15) / .53), open, e.ownerId() * .41 + .74 * formed, seed, t);
            if (f.embers() && owner instanceof FirstWizardEntity body) {
                Vec3d forward = WizardBody.forward(WizardBody.yaw(body, delta));
                for (int arm = 0; arm < 3; arm++) {
                    Vec3d tip = f.tip(e, arm);
                    if (tip != null) NatureInk.drawSap(f, tip, budGrip(feet, forward, arm, e.age(delta)), formed, seed + arm);
                }
            }
            return;
        }
        double k = clamp(e.stageAge(delta) / SentryBloomSpell.LOB);
        Vec3d c = flight(e, k);
        if (!f.near(c, 160)) return;
        // The cup rolls into the throw, opens in the weightless part and folds for landing.
        Vec3d wind = e.dir().subtract(e.auxPoint()).multiply(1, 0, 1).normalize();
        double open = Math.sin(Math.PI * k);
        Vec3d axis = UP.add(wind.multiply(open * (.2 + k))).normalize();
        draw(f, c, axis, SentryBloomSpell.BUD_RADIUS, 1, open, e.ownerId() * .41 + .74 + 3.1 * k, seed, t);
        if (f.embers()) for (int i = 1; i <= 5; i++) {
            double back = k - i * .048;
            if (back <= 0) continue;
            Vec3d p = flight(e, back).add(0, -i * i * .019, 0);
            CopyFx.bead(f, p, c.subtract(p), .115 * (1 - i / 6.0) * smoothstep(back / .05), SkyMesh.INK, SkyMesh.RIM);
        }
    }

    /** A nested bud. The pointed outer sepals hinge lower than the petals so the gold stays in sight. */
    private static void draw(InkFrame f, Vec3d c, Vec3d axis, double r, double colour, double open, double spin, double seed, double t) {
        if (colour > .05) {
            double g = r * smoothstep(colour);
            Vec3d side = X.subtract(axis.multiply(axis.x)).normalize();
            Vec3d radialAxis = side.crossProduct(axis);
            Vec3d[] frame = rotate(new Vec3d[]{side, axis, radialAxis}, axis, -spin);
            NatureInk.cube(f, c, .99 * g, 1.35 * g, .99 * g, NatureInk.VIOLET, seed, frame);
            NatureInk.cube(f, c.add(axis.multiply(g * .92)), .56 * g, .67 * g, .56 * g, NatureInk.GOLD, seed + 1, frame);
            NatureInk.cube(f, c.add(axis.multiply(g * 1.24)), .31 * g, .17 * g, .31 * g, NatureInk.CREAM, seed + 1, frame);
            NatureInk.cube(f, c.subtract(axis.multiply(.67 * g)), .84 * g, .43 * g, .84 * g, NatureInk.DARKLEAF, seed + 2, frame);
            for (int i = 0; i < 5; i++) {
                Vec3d radial = rotate(frame[0], axis, i * TAU / 5);
                Vec3d along = axis.add(radial.multiply(-.29 + .43 * open)).normalize();
                Vec3d at = c.add(radial.multiply(.57 * g)).add(axis.multiply(.24 * g));
                double petal = g * (1.09 + .13 * Math.cos(i * 2.5));
                NatureInk.petal(f, at, petal, NatureInk.PINK, seed + 8 + i, NatureInk.blade(along, radial));
                radial = rotate(radial, axis, Math.PI / 5);
                along = axis.add(radial.multiply(.53 + .96 * open)).normalize();
                at = c.add(radial.multiply(.38 * g)).subtract(axis.multiply(.7 * g)).add(along.multiply(.53 * g));
                NatureInk.leaf(f, at, g * 1.07, i % 2 == 0 ? NatureInk.LEAF : NatureInk.DARKLEAF,
                        seed + 3 + i, NatureInk.blade(along, radial));
            }
        }
        double coat = 1 - colour;
        if (coat > .02) {
            InkKit.blob(f.ink(), c, r * (.5 + .4 * coat), InkKit.INK, InkKit.GLOSS, seed, t);
            for (int i = 0; i < 5; i++) {
                Vec3d dir = rotate(sphereDir(i, 5), UP, t * 1.1 + seed);
                InkKit.cube(f.ink(), c.add(dir.multiply(r * .85)), r * .4 * coat, i % 2 == 0 ? InkKit.RIM : InkKit.INK, seed + i, tumble(seed + i, t, 2));
            }
        }
    }

    /**
     * {@link SentryBloomSpell#GROUND_KIND}: ink
     * running off its petals; while it delivers, what it stored flowing in an arc into the copy; the heal round the
     * copy when it arrives; or the break, its petals torn off and its stored light falling dark.
     */
    static void ground(InkFrame f, FirstWizardEffectEntity e) {
        float delta = f.delta();
        Vec3d c = e.getLerpedPos(delta);
        double seed = e.getId() * 5.9, t = f.now();
        int stage = e.stage();
        double age = e.stageAge(delta);
        Entity owner = f.world().getEntityById(e.ownerId());
        if (stage == SentryBloomSpell.POOLING) {
            // The bud can be replaced by the live flower one packet before the ground turns
            // to STANDING. Keep the same five sepals around the new stalk across that handoff.
            if (age >= e.form() - 2 && f.near(c, 128) && flower(f, c) != null) {
                InkKit.pool(f, c.add(0, .01, 0), 1.07, .41, seed);
                split(f, c, 0, e.ownerId() * .41 + 3.84, seed);
            }
            return;
        }
        if (f.near(c, 128)) {
            double stain = switch (stage) {
                case SentryBloomSpell.STANDING -> .41 + .59 * smoothstep(age / 5);
                case SentryBloomSpell.BROKEN -> 1 - smoothstep((age - 11) / (SentryBloomSpell.BREAK - 11));
                case SentryBloomSpell.WILTED -> 1 - smoothstep((age - 16) / (SentryBloomSpell.WILT - 16));
                default -> 1;
            };
            InkKit.pool(f, c.add(0, .01, 0), 1.07, stain, seed);
            if (stage == SentryBloomSpell.STANDING && age < 18) {
                if (age < 8) split(f, c, age, e.ownerId() * .41 + 3.84, seed);
                if (f.embers()) InkKit.splash(f, c, c.y, age / 20, 7, 2.5, .18, seed + 34);
            }
            if (stage != SentryBloomSpell.BROKEN) {
                InkBloomEntity flower = flower(f, c);
                if (flower != null) {
                    Pose pose = InkBloomRenderer.pose(flower, delta);
                    LAST_POSE.put(e, pose);
                    if (f.embers()) drips(f, pose, c, seed, t);
                } else if (stage == SentryBloomSpell.STANDING || stage == SentryBloomSpell.DELIVERING) {
                    // Removal can arrive a tick before BROKEN. Hold the first frame of the break across that gap.
                    Pose pose = LAST_POSE.get(e);
                    if (pose != null && Math.abs(t - pose.time()) <= .1) {
                        shatter(f, c, pose, 0, e.size(), seed);
                        return;
                    }
                }
            }
        }
        if (stage == SentryBloomSpell.DELIVERING && owner != null) flow(f, e.auxPoint(), owner.getLerpedPos(delta).add(0, 1.1, 0), age, e.size(), seed);
        if (stage == SentryBloomSpell.WILTED && owner != null && e.size() > 0) ThornbiteFx.heal(f, owner.getLerpedPos(delta), age / 20, seed);
        if (stage == SentryBloomSpell.BROKEN) {
            Pose pose = LAST_POSE.get(e);
            if (pose == null || Math.abs(t - age / 20 - pose.time()) > .35) {
                // Joined after the flower was gone. Its effect still gives us the age when it broke.
                double start = SentryBloomSpell.TIMING.release() - SentryBloomSpell.TIMING.aimLock() + SentryBloomSpell.LOB;
                double grown = clamp((e.age(delta) - age - start) / SentryBloomSpell.UNFURL);
                pose = new Pose(0, .35f, 0, 0, grown, 0, t - age / 20);
            }
            shatter(f, c, pose, age / 20, e.size(), seed);
        }
    }

    /** Only the husk survives the planting. Its five sepals peel off around the single rising flower. */
    private static void split(InkFrame f, Vec3d c, double age, double spin, double seed) {
        for (int i = 0; i < 5; i++) {
            double open = smoothstep((age - i * .18) / 4), size = .82 * (1 - smoothstep((age - 4) / 4));
            Vec3d radial = rotate(X, UP, -spin + (i + .5) * TAU / 5);
            double a = .56 + open * .98;
            Vec3d along = UP.multiply(Math.cos(a)).add(radial.multiply(Math.sin(a)));
            Vec3d at = c.add(radial.multiply(.28 + .36 * open)).add(0, .13, 0).add(along.multiply(.34 * size));
            NatureInk.leaf(f, at, size, i % 2 == 0 ? NatureInk.LEAF : NatureInk.DARKLEAF,
                    seed + i, NatureInk.blade(along, radial));
        }
    }

    private static InkBloomEntity flower(InkFrame f, Vec3d c) {
        List<InkBloomEntity> found = f.world().getEntitiesByClass(InkBloomEntity.class, new Box(c, c).expand(1, 2, 1), x -> !x.isRemoved());
        return found.isEmpty() ? null : found.getFirst();
    }

    /** Ink running off the flower's petals to the floor. */
    private static void drips(InkFrame f, Pose pose, Vec3d c, double seed, double t) {
        if (pose.grown() < .6 || pose.wilt() > .55) return;
        int count = pose.wilt() > 0 ? 5 : 3;
        for (int i = 0; i < count; i++) {
            double life = 1.2 + rnd(seed + i * 1.7) * .6, u = (t + rnd(seed + i) * life) % life;
            double a = rnd(seed + i * 3.3 + Math.floor((t + rnd(seed + i) * life) / life)) * TAU;
            Vec3d p = c.add(pose.cup(a, .24));
            InkKit.drip(f, p, c.y, u, life, .14 * (1 - pose.wilt()), seed + i * 5);
        }
    }

    /**
     * What it stored, flowing from its head to the copy in an arc: gold off the flower, sap on the way, purple and then
     * ink as it sinks into the copy. share is how much it held (0 to 1); an empty flower sends a thin trickle of ink.
     */
    private static void flow(InkFrame f, Vec3d from, Vec3d to, double age, double share, double seed) {
        int beads = Math.max(3, (int) Math.round(18 * share));
        double span = SentryBloomSpell.DELIVER, travel = 12, apart = from.distanceTo(to);
        for (int i = 0; i < beads; i++) {
            double k = (age - i * (span - travel) / (beads - 1)) / travel;
            if (k < 0 || k > 1) continue;
            Vec3d p = from.lerp(to, k).add(0, 4 * k * (1 - k) * (1.5 + apart * .08), 0);
            if (!f.near(p, 160)) continue;
            double size = (share > 0 ? .42 : .2) * (1 - .3 * k);
            Vec3d[] axes = tumble(seed + i, age / 20, 4);
            if (share <= 0) InkKit.cube(f.ink(), p, size, InkKit.INK, seed + i, axes);
            else if (k < .45) NatureInk.cube(f, p, size, NatureInk.GOLD, seed + i, axes);
            else if (k < .7) NatureInk.cube(f, p, size, NatureInk.SAP, seed + i, axes);
            else InkKit.cube(f.ink(), p, size, InkKit.cool((k - .7) / .3), seed + i, axes);
        }
    }

    /**
     * The break: petals and leaves torn off its head, falling and going to ink where they land; the light it stored
     * falling from its stem and going dark; ink splashing from the wound. age in seconds.
     */
    private static void shatter(InkFrame f, Vec3d base, Pose pose, double age, double share, double seed) {
        if (!f.near(base, 160)) return;
        double floor = base.y;
        Vec3d cup = pose.cup(0, 0), head = base.add(cup);
        double growth = pose.size() / SentryBloomSpell.HEAD_SCALE;
        Vec3d facing = cup.subtract(pose.stem(1)).normalize();
        Vec3d hinge = facing.crossProduct(UP);
        hinge = hinge.lengthSquared() > 1e-6 ? hinge.normalize() : X;
        double pitch = Math.acos(Math.clamp(facing.y, -1, 1));
        // Split the gold centre in its own plane. The pieces drop straight down and darken
        // in place, keeping the outbound seed and the gold healing stream distinct.
        if (age < .5) {
            Vec3d[] centre = NatureInk.blade(pose.cup(0, .1).subtract(cup).normalize(), facing);
            for (int i = 0; i < 4; i++) {
                double k = seed + 77 + i;
                double reach = .064 + age * (.22 + .17 * rnd(k));
                Vec3d p = base.add(pose.cup((i + .5) * TAU / 4, reach)).add(0, -7 * age * age * growth, 0);
                double size = .31 * growth * (1 - smoothstep((age - .18) / .32));
                Vec3d[] axes = rotate(centre, centre[i % 2 == 0 ? 0 : 2], age * (i < 2 ? 6 : -6));
                NatureInk.cooling(f, p, size, .8 * size, size, NatureInk.GOLD, k, axes, smoothstep(age / .29));
            }
        }
        // Break the stalk where it stood. Each section tumbles from its own height before it liquefies.
        for (int i = 0; i < 8; i++) {
            double u = (i + .5) / 8, k = seed + i * 3.8;
            double a = k + .33, spread = 1.2 + 1.3 * rnd(k);
            Vec3d at = pose.stem(u);
            double up = .5 + 1.8 * rnd(k + 2);
            double land = (up + Math.sqrt(up * up + 28 * Math.max(0, at.y - .15))) / 14;
            double t = Math.min(land, Math.max(0, age - (1 - u) * .12));
            Vec3d p = base.add(at).add(Math.cos(a) * spread * t, up * t - 7 * t * t, Math.sin(a) * spread * t);
            if (age > land + (1 - u) * .12) {
                InkKit.drip(f, p, floor, age - land - (1 - u) * .12, .49, .31, k);
            } else {
                double size = .42 - .1 * t / land;
                Vec3d[] axes = rotate(yawAxes(a), new Vec3d(Math.cos(a), 0, Math.sin(a)), t * 6);
                NatureInk.cooling(f, p, size, pose.height() * .133, size, NatureInk.DARKLEAF, k, axes, t / land);
            }
        }
        // The eight petals and the four broad leaves fall on distinct arcs and settle flat without a final flip.
        for (int i = 0; i < 12; i++) {
            boolean leaf = i >= 8;
            double a = leaf ? pose.bodyYaw() + .4 + (i - 8) * TAU / 4 : i * TAU / 8;
            Vec3d at = leaf ? new Vec3d(Math.cos(a) * .85, .5, Math.sin(a) * .85).multiply(growth)
                    : pose.cup(a, i % 2 == 0 ? .23 : .29);
            if (!leaf) a = Math.atan2(at.z - cup.z, at.x - cup.x);
            double out = 1.1 + 1.6 * rnd(seed + i), up = 1.7 + 2.4 * rnd(seed + i * 1.3);
            if (!leaf) up += (at.y - cup.y) * 1.2;
            double land = (up + Math.sqrt(up * up + 28 * Math.max(0, at.y - .1))) / 14;
            double t = Math.min(land, age), fall = t / land;
            double r = growth * out * (1 - Math.exp(-3 * t));
            Vec3d p = base.add(at).add(Math.cos(a) * r, up * t - 7 * t * t, Math.sin(a) * r);
            double cool = smoothstep((fall - .42) / .58);
            double keep = growth * (1 - smoothstep((age - land) / .36));
            double tilt = .5 + .65 * rnd(seed + i * 4) + t * 3;
            double spin = a + t * 3;
            if (age >= land) {
                InkKit.spot(f, new Vec3d(p.x, floor, p.z), .49 * keep, .32 * keep, spin, age - land);
                continue;
            }
            Vec3d[] axes;
            if (leaf) axes = rotate(yawAxes(spin), X, tilt * (1 - cool));
            else {
                // Preserve the head's actual yaw, nod and recoil on the first frame.
                axes = NatureInk.blade(at.subtract(cup).normalize(), facing);
                axes = rotate(axes, hinge, pitch * smoothstep(fall * 1.4));
                axes = rotate(axes, UP, (i % 2 == 0 ? 3 : -3) * t);
                axes = rotate(axes, axes[0], tilt * Math.sin(Math.PI * fall) * (1 - cool));
            }
            if (cool < .47 + .38 * rnd(seed + i * 2.2)) {
                if (leaf) NatureInk.leaf(f, p, 1.17 * keep, NatureInk.LEAF, seed + i, axes);
                else NatureInk.petal(f, p, 1.02 * keep, i % 3 == 0 ? NatureInk.VIOLET : NatureInk.PINK, seed + i, axes);
            } else InkKit.cube(f.ink(), p, .64 * keep, .15 * keep, .91 * keep, InkKit.cool(cool), seed + i, axes, 1);
        }
        // The light it held, wasted: its beads fall from the stem and go dark.
        int beads = (int) Math.round(share * SentryBloomSpell.hitsToFill());
        for (int i = 0; i < beads; i++) {
            Vec3d socket = pose.stem(.3 + i * .14);
            double land = Math.sqrt(Math.max(0, socket.y - .2) / 7), t = Math.min(age, land);
            double a = seed + i * 2.4, reach = t * (1.2 + rnd(seed + i * 4.1));
            Vec3d p = base.add(socket).add(Math.cos(a) * reach, -7 * t * t, Math.sin(a) * reach);
            double dark = smoothstep(t / .55);
            if (age >= land) InkKit.drip(f, p, floor, age - land, .6, .39, seed + i);
            else if (dark < .4) NatureInk.cube(f, p, .5, NatureInk.GOLD, seed + i, tumble(seed + i, age, 3));
            else InkKit.cube(f.ink(), p, .45, InkKit.cool(dark), seed + i, tumble(seed + i, age, 3));
        }
        InkKit.splash(f, head, floor, age, 14, 3.5 * growth, .3 * growth, seed + 40);
    }

    /** {@link SentryBloomSpell#SEED_KIND}: stage 0 in flight, 1 burst. */
    static void seed(InkFrame f, FirstWizardEffectEntity e) {
        float delta = f.delta();
        double seed = e.getId() * 3.3, r = SentryBloomSpell.SEED_RADIUS;
        if (e.stage() == 0) {
            double age = e.age(delta);
            Vec3d vel = e.dir(), c = e.auxPoint().add(vel.multiply(age));
            if (!f.near(c, 160)) return;
            Vec3d[] axes = basis(vel.lengthSquared() < 1e-6 ? UP : vel, seed + age * .16);
            // A gold kernel with swept-back husks. The tail only appears once it clears the muzzle.
            NatureInk.cube(f, c, r * 1.48, r * 1.64, r * 1.48, NatureInk.GOLD, seed, axes);
            NatureInk.cube(f, c.add(axes[1].multiply(r * .78)), r * .96, r * .71, r * .96, NatureInk.CREAM, seed + 1, axes);
            NatureInk.cube(f, c.subtract(axes[1].multiply(r * .74)), r * 1.62, r * .7, r * 1.62, NatureInk.DARKLEAF, seed + 2, axes);
            for (int sign = -1; sign <= 1; sign += 2) {
                Vec3d out = axes[0].multiply(sign);
                Vec3d blade = out.multiply(.55).subtract(axes[1]).normalize();
                Vec3d root = c.add(out.multiply(r * .79)).subtract(axes[1].multiply(r * .82));
                NatureInk.leaf(f, root, r * 1.18, NatureInk.LEAF, seed + sign, NatureInk.blade(blade, out));
            }
            for (int i = 1; i <= 4; i++) {
                double since = age - i * .82;
                if (since <= 0) continue;
                Vec3d p = c.subtract(vel.multiply(i * .82)).add(0, -i * i * .016, 0);
                CopyFx.bead(f, p, axes[1], r * (.48 - i * .089) * smoothstep(since), SkyMesh.INK, SkyMesh.RIM);
            }
            return;
        }
        double age = e.stageAge(delta) / 20;
        Vec3d c = e.auxPoint();
        if (!f.near(c, 160)) return;
        double keep = 1 - smoothstep(age / .4);
        for (int i = 0; i < 7; i++) {
            Vec3d dir = sphereDir(i, 7);
            NatureInk.cube(f, c.add(dir.multiply(.25 + age * 3)), .22 * keep, i % 2 == 0 ? NatureInk.GOLD : NatureInk.SAP, seed + i, tumble(seed + i, age, 6));
        }
        InkKit.splash(f, c, InkKit.floorBelow(f.world(), c), age, 6, 2, .14, seed + 9);
    }
}
