package com.anton.elementalwands.client.blockink;

import static com.anton.elementalwands.client.blockfire.BlockFireKit.*;

import com.anton.elementalwands.entity.firstwizard.FirstWizardEffectEntity;
import com.anton.elementalwands.entity.firstwizard.FirstWizardEntity;
import com.anton.elementalwands.entity.firstwizard.spell.ThornbiteSpell;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.Vec3d;

/**
 * The First Wizard's Thornbite: the player's stepped flytrap and braided vines (as {@code ThornbiteVisual} draws
 * them) at boss size, from Nature's atlas. It gathers out of ink over the copy's wand, takes Nature's green, lunges,
 * and snaps; a bite sends a pulse of gold back along the vines into the copy and a spiral of sap and gold round it.
 * Drawing back, the vines and then the mouth cool through purple into ink, which falls off where the player's would
 * fade.
 */
final class ThornbiteFx {
    /** The player's flytrap is authored half a block across; the boss's mouth is this many of its units per block. */
    private static final double[] ROWS = {.14, .23, .27, .23, .14};
    private static final double UNIT_WIDTH = .54;
    private static final double HINGE = .22;

    private ThornbiteFx() {}

    private static double gape(double age) {
        double lock = ThornbiteSpell.TIMING.aimLock();
        return .12 + .6 * smoothstep((age - 3) / (lock - 3)) + .28 * smoothstep((age - lock) / 2);
    }

    private static double pitchDown(double age) {
        return smoothstep((age - ThornbiteSpell.TIMING.release() + 2.25) / 2.25);
    }

    /** Wind the hinge above the host, then return to the server's exact launch point for the bite. */
    private static Vec3d raised(Vec3d feet, Vec3d forward, double age) {
        double lift = .7 * smoothstep((age - 2) / 6) * (1 - pitchDown(age));
        return feet.add(forward.multiply(ThornbiteSpell.FORM_AHEAD)).add(0, ThornbiteSpell.FORM_HEIGHT + lift, 0);
    }

    private static double brace(double age) {
        return lerp(.67, .45, pitchDown(age));
    }

    private static Vec3d hinge(Vec3d centre, Vec3d face, double radius) {
        return centre.subtract(face.multiply(HINGE * 2 * radius / UNIT_WIDTH));
    }

    /** Clearance for both leaves as a unit, before AtlasMesh would shrink the gums separately from the teeth. */
    private static double room(InkFrame f, Vec3d hinge) {
        return clamp((hinge.distanceTo(f.camera()) - 1.06) / 2.82);
    }

    /** Describe both jaw leaves in one local frame. The hinge stays attached as the bite opens. */
    private record Jaw(Vec3d hinge, Vec3d[] axes, double scale, double stretch) {
        Vec3d point(double x, double y, double z) {
            return hinge.add(axes[0].multiply(x * scale)).add(axes[1].multiply(y * scale)).add(axes[2].multiply(z * scale * stretch));
        }
    }

    private static Jaw leaf(Vec3d centre, Vec3d face, double radius, double open, int jaw, double stretch) {
        Vec3d side = UP.crossProduct(face).normalize(), up = face.crossProduct(side);
        double scale = radius * 2 / UNIT_WIDTH, angle = Math.toRadians(jaw * (7 + 32 * open));
        Vec3d hinge = hinge(centre, face, radius).add(up.multiply(jaw * .026 * scale));
        Vec3d[] axes = rotate(new Vec3d[]{side, up, face}, side, -angle);
        return new Jaw(hinge, axes, scale, stretch);
    }

    /** Two outer arms brace the lower leaf while the middle arm pulls up the roof of the mouth. */
    static Vec3d jawGrip(Vec3d feet, Vec3d forward, int arm, double age) {
        Vec3d centre = raised(feet, forward, age);
        double radius = ThornbiteSpell.MOUTH_RADIUS * ThornbiteSpell.formingScale(age / ThornbiteSpell.TIMING.release());
        Vec3d face = forward.add(0, -.3, 0).normalize();
        int jaw = arm == 1 ? 1 : -1;
        double open = gape(age) * (jaw == 1 ? 1 : brace(age));
        return leaf(centre, face, radius, open, jaw, 1).point((1 - arm) * .249, .065 * jaw, .205);
    }

    /** {@link ThornbiteSpell#KIND}. */
    static void draw(InkFrame f, FirstWizardEffectEntity e) {
        float delta = f.delta();
        double seed = e.getId() * 9.1, t = f.now();
        Entity owner = f.world().getEntityById(e.ownerId());
        Vec3d raw = e.dir(), d = new Vec3d(raw.x, 0, raw.z);
        d = d.lengthSquared() < 1e-6 ? new Vec3d(0, 0, 1) : d.normalize();
        int stage = e.stage();
        if (stage == ThornbiteSpell.FORMING) {
            if (!(owner instanceof FirstWizardEntity copy)) return;
            Vec3d feet = owner.getLerpedPos(delta);
            Vec3d mouth = raised(feet, d, e.age(delta));
            if (!f.near(mouth, 160)) return;
            double formed = e.formed(delta), colour = smoothstep((formed - .13) / .58);
            double radius = ThornbiteSpell.MOUTH_RADIUS * ThornbiteSpell.formingScale(formed);
            Vec3d hand = WizardBody.hand(copy, delta);
            Vec3d face = d.add(0, -.3, 0).normalize();
            vines(f, hand, hinge(mouth, face, radius), d, radius / ThornbiteSpell.MOUTH_RADIUS,
                    colour, 0, -1, seed, t);
            jaws(f, mouth, face, radius, gape(e.age(delta)), brace(e.age(delta)), 1, colour, 0, seed);
            // The ink it gathers from: a coat that thins as the colour takes it, dripping to the floor.
            if (colour < .98) InkKit.blob(f.ink(), mouth, radius * .55 * (1 - colour) + .08, InkKit.INK, InkKit.GLOSS, seed, t);
            if (f.embers()) {
                drips(f, mouth, feet.y, radius, seed, t);
                for (int arm = 0; arm < 3; arm++) {
                    Vec3d tip = f.tip(e, arm);
                    if (tip == null) continue;
                    NatureInk.drawSap(f, tip, jawGrip(feet, d, arm, e.age(delta)), formed, seed + arm);
                }
            }
            return;
        }
        Vec3d launch = e.auxPoint();
        double floor = launch.y - ThornbiteSpell.FORM_HEIGHT, total = Math.hypot(raw.x, raw.z), drop = raw.y;
        double age = e.stageAge(delta), s, open = 1, cool = 0, shrink = 1, pulse = -1;
        int hold = ThornbiteSpell.HOLD, retract = ThornbiteSpell.RETRACT;
        if (stage == ThornbiteSpell.LUNGING) s = Math.min(total, ThornbiteSpell.SPEED * e.stageAge(delta));
        else {
            double k = clamp((age - hold) / retract);
            s = total * (1 - smoothstep(k));
            open = 1 - smoothstep(age / 1.65) + .08 * Math.sin(Math.PI * clamp((age - 1.7) / 1.9));
            cool = smoothstep((age - hold * .4) / (hold + retract * .9));
            shrink = 1 - smoothstep((k - .5) / .5);
            if (stage == ThornbiteSpell.BIT) pulse = age / ThornbiteSpell.PULSE;
        }
        Vec3d feet = owner != null ? owner.getLerpedPos(delta) : new Vec3d(launch.x, floor, launch.z).subtract(d.multiply(ThornbiteSpell.FORM_AHEAD));
        Vec3d root = owner instanceof FirstWizardEntity copy ? WizardBody.hand(copy, delta) : feet.add(0, 1.35, 0);
        double gone = hold + retract;
        if (age < gone || stage == ThornbiteSpell.LUNGING) {
            Vec3d mouth = ThornbiteSpell.mouth(launch, d, s, drop, floor);
            Vec3d ahead = ThornbiteSpell.mouth(launch, d, s + .4, drop, floor);
            double slope = lerp(-.3, Math.max(-.6, (ahead.y - mouth.y) / .4), smoothstep(s / 1.25));
            Vec3d face = d.add(0, slope, 0).normalize();
            double radius = ThornbiteSpell.MOUTH_RADIUS * shrink;
            if (f.near(mouth, 160) || f.near(root, 160)) {
                Vec3d hinge = hinge(mouth, face, radius);
                double limit = f.nature().lens ? room(f, hinge) : 1;
                // Ease the fitted mouth out of the lens on the return so it never enlarges while drawing back.
                if (f.nature().lens && stage != ThornbiteSpell.LUNGING && age > hold) {
                    Vec3d at = ThornbiteSpell.mouth(launch, d, total, drop, floor);
                    double caught = room(f, hinge(at, face, ThornbiteSpell.MOUTH_RADIUS));
                    limit = Math.min(limit, caught + .13 * (total - s));
                }
                double fit = shrink <= .001 ? 1 : Math.min(1, limit / shrink);
                vines(f, root, hinge, d, shrink * lerp(.67, 1, fit), 1, cool, pulse, seed, t);
                // As the mouth dives the lower leaf levels out. Keep the hinge and upper leaf over the true bite.
                double lower = Math.min(lerp(.45, 1, smoothstep(s / 2)), clamp((mouth.y - floor - .81) / 1.55));
                boolean bit = stage == ThornbiteSpell.BIT;
                // The lip follows through only on a confirmed hit, then springs back before retraction.
                double press = bit ? smoothstep(age / 1.2) * (1 - smoothstep((age - 1.4) / 3.6)) : 0;
                jaws(f, hinge.lerp(mouth, fit), face, radius * fit, open, lower, 1 + .19 * press * fit, 1, cool, seed);
                // The snap: petals off its lips; a bite throws gold.
                if (stage != ThornbiteSpell.LUNGING && age >= 1 && age < 9)
                    snap(f, ThornbiteSpell.mouth(launch, d, total, drop, floor), d, (age - 1) / 20, bit, seed);
            }
        }
        // Drawn back into the wand: what is left falls off as ink.
        if (stage != ThornbiteSpell.LUNGING && age >= gone - 2 && age < gone + 16 && f.near(root, 160))
            InkKit.splash(f, root, floor, (age - gone + 2) / 20, 8, 2.2, .2, seed + 30);
        // The heal: once the pulse reaches the copy, sap and gold spiral up round it and cool into ink.
        if (stage == ThornbiteSpell.BIT && pulse >= 1 && owner != null) heal(f, feet, (age - ThornbiteSpell.PULSE) / 20, seed);
    }

    /**
     * Three vines braided from the root to the mouth's base on a slight arc, with leaves and thorns. colour 0 is all ink
     * (just gathered), 1 all Nature; cool 0 is green, 1 all ink, cooling from the root outward. pulse, from 0 to 1, is
     * a bite's gold running back from the mouth to the root (negative for none).
     */
    private static void vines(InkFrame f, Vec3d root, Vec3d end, Vec3d forward, double scale, double colour, double cool,
                              double pulse, double seed, double t) {
        Vec3d along = end.subtract(root);
        double length = along.length();
        if (length < .04 || scale < .01) return;
        Vec3d axis = along.multiply(1 / length);
        Vec3d side = UP.crossProduct(forward);
        // Before the throw the braid curves around the host's cheek on the wand side, including a lefty copy.
        double curl = smoothstep(length / 1.4) * (1 - smoothstep((length - 2.3) / 2.6));
        double offset = Math.clamp(-along.dotProduct(side) * 1.6, -.56, .56);
        Vec3d bow = UP.multiply(Math.min(.95, length * .13)).add(side.multiply(offset * curl));
        Vec3d up = axis.crossProduct(side);
        up = up.lengthSquared() < 1e-5 ? UP : up.normalize();
        side = up.crossProduct(axis).normalize();
        Vec3d[] previous = new Vec3d[3];
        // Fixed pitch in blocks keeps every strand and leaf rooted while the jaw pays out new vine.
        double spacing = .37;
        int n = (int) Math.ceil(length / spacing);
        for (int i = 0; i <= n; i++) {
            double distance = Math.min(length, i * spacing), u = distance / length;
            Vec3d c = point(root, along, bow, u);
            double local = clamp(cool * 1.55 - u * .55);
            double w = (.235 - .055 * u) * scale;
            double back = pulse >= 0 && pulse <= 1 ? Math.abs(u - (1 - pulse)) : 1;
            for (int j = 0; j < 3; j++) {
                double phase = distance * 1.75 + j * TAU / 3 + t * .8;
                double r = scale * (.10 + .05 * Math.sin(Math.PI * u));
                Vec3d p = c.add(side.multiply(Math.cos(phase) * r)).add(up.multiply(Math.sin(phase) * r));
                Vec3d a = previous[j];
                previous[j] = p;
                if (a == null) continue;
                Vec3d centre = a.lerp(p, .5), tangent = p.subtract(a);
                Vec3d[] axes = basis(tangent, phase);
                double k = seed + i * 3.7 + j * 1.3;
                int row = j == 1 ? NatureInk.LEAF : NatureInk.DARKLEAF;
                if (back < .13) {
                    double swell = w * (1 + .95 * smoothstep(1 - back / .13));
                    NatureInk.cube(f, centre, swell, tangent.length() + .09, swell, back < .07 ? NatureInk.GOLD : NatureInk.SAP, k, axes);
                } else piece(f, centre, w, tangent.length() + .08, w, row, k, axes, colour, local);
            }
            if (i == 0 || i == n) continue;
            double size = scale * smoothstep((length - distance) / .52) * (1 - .8 * curl);
            if (i % 5 == 2) {
                Vec3d out = side.multiply(i % 10 == 2 ? 1 : -1).add(up.multiply(.32 + .17 * Math.sin(t * 7 + i)))
                        .subtract(axis.multiply(.62)).normalize();
                Vec3d leafAt = c.add(out.multiply(.43 * size));
                if (colour > rnd(seed + i) || local > .1)
                    leafPiece(f, leafAt, .83 * size, seed + i, NatureInk.blade(out, up), local);
            } else if (i % 3 == 0) {
                Vec3d out = up.multiply(i % 2 == 0 ? 1 : -1).subtract(axis.multiply(.6)).normalize();
                piece(f, c.add(out.multiply(.27 * size)), .12 * size, .34 * size, .12 * size,
                        NatureInk.CREAM, seed + i * 5.3, basis(out), colour, local);
            }
        }
    }

    private static Vec3d point(Vec3d root, Vec3d along, Vec3d bow, double u) {
        return root.add(along.multiply(u)).add(bow.multiply(4 * u * (1 - u)));
    }

    private static void leafPiece(InkFrame f, Vec3d p, double size, double seed, Vec3d[] axes, double cool) {
        if (cool <= .2 + .5 * rnd(seed * 1.31 + .4)) NatureInk.leaf(f, p, size, NatureInk.LEAF, seed, axes);
        else {
            // A leaf gone to ink keeps the blade and its tip.
            int row = InkKit.cool(cool);
            InkKit.cube(f.ink(), p, size * .65, size * .18, size, row, seed, axes, 1);
            InkKit.cube(f.ink(), p.add(axes[2].multiply(size * .58)), size * .38, size * .18, size * .3, row, seed + 1, axes, 1);
        }
    }

    /**
     * The mouth: two stepped jaws hinged behind its centre, green outside, pink and violet inside, gold teeth. open 0
     * is shut, 1 gaping. radius is half its width.
     */
    private static void jaws(InkFrame f, Vec3d centre, Vec3d face, double radius, double open,
                             double lower, double stretch, double colour, double cool, double seed) {
        if (radius < .05) return;
        double k = radius * 2 / UNIT_WIDTH;
        Vec3d side = UP.crossProduct(face).normalize(), up = face.crossProduct(side);
        Vec3d hinge = hinge(centre, face, radius);
        Vec3d[] base = {side, up, face};
        // A dark calyx braces the hinge. Its two barbs fan backwards under tension.
        piece(f, hinge.subtract(face.multiply(.04 * k)), .15 * k, .14 * k, .20 * k,
                NatureInk.DARKLEAF, seed + 90, base, colour, cool);
        for (int jaw = -1; jaw <= 1; jaw += 2) {
            Vec3d out = side.multiply(jaw * (.62 + .47 * open)).subtract(face).add(up.multiply(.32)).normalize();
            if (colour > .32) leafPiece(f, hinge.add(out.multiply(.085 * k)), .17 * k, seed + jaw, NatureInk.blade(out, up), cool);
            Jaw pose = leaf(centre, face, radius, jaw == -1 ? open * lower : open, jaw, stretch);
            Vec3d[] axes = pose.axes;
            for (int row = 0; row < ROWS.length; row++) {
                double z = .045 + row * .077, half = ROWS[row], rs = seed + jaw * 31 + row * 7;
                double sap = clamp(colour * 1.6 - row * .15);
                // A continuous lip and spine. Colour travels from the hinge out to the fangs.
                piece(f, pose.point(0, jaw * .034, z), half * 2 * k, .065 * k, .078 * k * stretch,
                        row % 2 == 0 ? NatureInk.LEAF : NatureInk.DARKLEAF, rs, axes, sap, cool);
                piece(f, pose.point(0, jaw * .067, z), (.096 - .013 * row) * k, .04 * k, .079 * k * stretch,
                        NatureInk.DARKLEAF, rs + 2, axes, sap, cool);
                piece(f, pose.point(0, -jaw * .007, z), (half * 2 - .035) * k, .021 * k, .077 * k * stretch,
                        row < 2 ? NatureInk.VIOLET : NatureInk.PINK, rs + 1, axes, sap, cool);
                if (row == 0) continue;
                for (int sign = -1; sign <= 1; sign += 2)
                    fang(f, pose, jaw, sign * (half - .022), z - jaw * .021, open, sap, cool, rs + sign * 3);
            }
            int edge = jaw > 0 ? 2 : 1;
            for (int tooth = -edge; tooth <= edge; tooth += 2)
                fang(f, pose, jaw, tooth * .04, .382, open, clamp(colour * 2 - 1), cool,
                        seed + jaw * 13 + tooth);
        }
    }

    /** Staggered teeth hook inward as the trap opens. They fold back into the lip before touching the other leaf. */
    private static void fang(InkFrame f, Jaw pose, int jaw, double x, double z, double open, double colour,
                             double cool, double seed) {
        double k = pose.scale, length = k * lerp(.02 + .205 * z, .058 + .18 * z, open);
        Vec3d from = pose.point(x, -.011 * jaw, z);
        Vec3d[] axes = rotate(pose.axes, pose.axes[0], jaw * .46 * open);
        Vec3d fang = axes[1].multiply(-jaw * length);
        piece(f, from.add(fang.multiply(.34)), .035 * k, .69 * length, .031 * k, NatureInk.GOLD, seed, axes, colour, cool);
        piece(f, from.add(fang.multiply(.835)), .019 * k, .34 * length, .019 * k, NatureInk.CREAM, seed + 2, axes, colour, cool);
    }

    /**
     * One cube of the spell: ink while the colour has not reached it (it is still gathering), Nature's row once it has,
     * and cooling back into ink by {@code cool}.
     */
    private static void piece(InkFrame f, Vec3d p, double sx, double sy, double sz, int row, double seed, Vec3d[] axes, double colour, double cool) {
        if (colour < .999 && colour <= rnd(seed * 2.17 + .3)) {
            InkKit.cube(f.ink(), p, sx, sy, sz, rnd(seed + .9) < .2 ? InkKit.RIM : rnd(seed + 1.7) < .3 ? InkKit.GLOSS : InkKit.INK, seed, axes, 1);
            return;
        }
        NatureInk.cooling(f, p, sx, sy, sz, row, seed, axes, cool);
    }

    /** Ink dropping off the underside of the mouth to the floor. */
    private static void drips(InkFrame f, Vec3d mouth, double floor, double radius, double seed, double t) {
        for (int i = 0; i < 3; i++) {
            double life = .9 + rnd(seed + i * 1.7) * .5, u = (t + rnd(seed + i) * life) % life;
            double a = rnd(seed + i * 3.3 + Math.floor((t + rnd(seed + i) * life) / life)) * TAU;
            Vec3d from = mouth.add(Math.cos(a) * radius * .5, -radius * .45, Math.sin(a) * radius * .5);
            InkKit.drip(f, from, floor, u, life, .14, seed + i * 5);
        }
    }

    /** Petals torn off its lips as it snaps; a bite also throws gold kernels. age in seconds. */
    private static void snap(InkFrame f, Vec3d c, Vec3d forward, double age, boolean bit, double seed) {
        double space = f.nature().lens ? smoothstep((c.distanceTo(f.camera()) - .85) / 2.3) : 1;
        double keep = (1 - smoothstep((age - .15) / .25)) * (.38 + .62 * space);
        Vec3d side = UP.crossProduct(forward);
        for (int i = 0; i < (space < .3 || !f.embers() ? 4 : 9); i++) {
            double k = seed + i * 3.7;
            double spread = .34 + age * (2.6 + 1.8 * rnd(k));
            double up = (rnd(k + 1) - .45) * .8 + (2.1 + 3.7 * rnd(k + 2)) * age - 8 * age * age;
            Vec3d p = c.add(side.multiply(i % 2 == 0 ? spread : -spread)).add(0, up, 0)
                    .add(forward.multiply((bit ? .91 : .53) * space + (rnd(k + 3) - .68) * age * 3));
            Vec3d[] axes = tumble(seed + i, age, 6);
            if (bit && i % 3 == 0) NatureInk.cube(f, p, .26 * keep, NatureInk.GOLD, seed + i, axes);
            else NatureInk.petal(f, p, .5 * keep, i % 2 == 0 ? NatureInk.PINK : NatureInk.VIOLET, seed + i, axes);
        }
    }

    /** Two kernels lead streams of sap and leaves up to the host's chest, each thinning into ink. Age in seconds. */
    static void heal(InkFrame f, Vec3d feet, double age, double seed) {
        if (age < 0 || age >= 1.1 || !f.near(feet, 160)) return;
        int count = f.embers() ? 6 : 3;
        for (int strand = 0; strand < 2; strand++) for (int i = 0; i < count; i++) {
            double u = (age - strand * .047 - i * .058) / .76;
            if (u <= 0 || u >= 1) continue;
            double show = smoothstep(u / .12) * (1 - smoothstep((u - .61) / .39)) * (1 - i * .085);
            double angle = seed + Math.PI * strand + 4.86 * u, r = .53 + .58 * Math.sin(Math.PI * u);
            Vec3d out = new Vec3d(Math.cos(angle), 0, Math.sin(angle));
            Vec3d p = feet.add(out.multiply(r)).add(0, .24 + 1.98 * u, 0);
            Vec3d along = new Vec3d(-out.z * r * 4.86, 1.98, out.x * r * 4.86)
                    .add(out.multiply(.58 * Math.PI * Math.cos(Math.PI * u))).normalize();
            double k = seed + strand * 17 + i, cool = smoothstep((u - .48) / .44);
            if (cool > .26 + .52 * rnd(k)) {
                CopyFx.bead(f, p, along, .1 * show, SkyMesh.TAR, SkyMesh.RIM);
            } else if (i % 2 == 0) {
                double s = (i == 0 ? .26 : .18) * show;
                NatureInk.cube(f, p, s, s * 1.52, s, NatureInk.GOLD, k, basis(along, angle));
            } else {
                Vec3d[] axes = NatureInk.blade(along, rotate(out, along, .61 * Math.sin(9 * u + i)));
                NatureInk.leaf(f, p, .45 * show, NatureInk.SAP, k, axes);
            }
        }
    }

}
