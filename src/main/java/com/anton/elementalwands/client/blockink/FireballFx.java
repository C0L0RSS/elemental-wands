package com.anton.elementalwands.client.blockink;

import static com.anton.elementalwands.client.blockfire.BlockFireKit.*;

import com.anton.elementalwands.entity.firstwizard.FirstWizardEffectEntity;
import com.anton.elementalwands.entity.firstwizard.FirstWizardEntity;
import com.anton.elementalwands.entity.firstwizard.spell.FireballSpell;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.Vec3d;

/**
 * The First Wizard's Fireball, drawn from its effect entities: the ball forming over the copy's head out of ink, in
 * flight, its burst, and the burning ground it leaves. Fire from the Fire kit, cooling into ink at every tip.
 */
final class FireballFx {
    private FireballFx() {}

    static void ball(InkFrame f, FirstWizardEffectEntity e) {
        float delta = f.delta();
        double seed = e.getId() * 13.7, age = e.age(delta);
        switch (e.stage()) {
            case 0 -> {
                Entity owner = f.world().getEntityById(e.ownerId());
                double formed = e.formed(delta), r = FireballSpell.formingRadius(formed);
                Vec3d c = owner instanceof FirstWizardEntity copy
                        ? copy.getLerpedPos(delta).add(0, FireballSpell.formingHeight(copy.torn(), formed), 0)
                        : e.getLerpedPos(delta);
                if (!f.near(c, 160)) return;
                // A little compression as all three fingers close. The ball springs back to full size at release.
                double lock = age - FireballSpell.TIMING.aimLock();
                double grip = smoothstep((lock + 3) / 3) * (1 - smoothstep(lock / 5));
                double fire = smoothstep((formed - .18) / .44);
                draw(f, c, r * (1 - .095 * grip), fire, null, age, seed);
                for (int arm = 0; arm < 3; arm++) {
                    double feed = smoothstep((age - 4 - arm) / 5) * (1 - smoothstep((lock - 2) / 3));
                    fuel(f, f.tip(e, arm), c, r, age, feed, seed + 7.3 * arm);
                }
                if (grip > 0) flare(f, c, r, grip, lock, seed);
            }
            case 1 -> {
                // The server checks for contact five times per tick. A client clock can lead the last hit by
                // multiple ticks. Follow the every-tick position packets and anchor the trail to that same point.
                Vec3d vel = e.dir(), c = e.getLerpedPos(delta);
                double flight = c.distanceTo(e.auxPoint()) / FireballSpell.SPEED;
                if (!f.near(c, 160)) return;
                draw(f, c, FireballSpell.RADIUS, 1, vel, age, seed);
                if (f.embers()) wake(f, c, vel, flight, seed);
            }
            default -> {
                Vec3d c = e.auxPoint();
                if (f.near(c, 160)) burst(f, c, e.dir(), clamp(e.stageAge(delta) / 8), seed);
            }
        }
    }

    /** Send the fire along a bowed path from the actual tip. A first-phase copy only has the stream from its wand. */
    static void fuel(InkFrame f, Vec3d tip, Vec3d c, double r, double age, double feed, double seed) {
        if (tip == null || feed <= .01) return;
        Vec3d towards = c.subtract(tip);
        double distance = towards.length() - .61 * r;
        if (distance < .1) return;
        Vec3d span = towards.normalize().multiply(distance);
        Vec3d across = span.crossProduct(UP);
        if (across.lengthSquared() < 1e-5) across = X;
        Vec3d bend = across.normalize().add(0, 1.35, 0).multiply(distance * .21);
        var stream = new Stream(tip.subtract(f.camera()), span, bend, age, feed, f.ink().lens);
        if (feed > .13) f.surfaces().add(stream);
        cube(f.fire(), tip, .29 * feed, CORE, seed, tumble(seed, age / 20, 3));
        for (int i = 0; i < 5; i++) {
            double u = fract(age / 9 + i / 5.0 + seed);
            double w = (.14 + .19 * stream.pulse(u)) * Math.sin(u * Math.PI) * feed;
            Vec3d p = stream.at(u).add(f.camera());
            cube(f.fire(), p, w, w * 1.62, w, heat(1.7 + 2.4 * u), seed + i, basis(stream.tangent(u), seed + u));
            if (f.embers()) {
                Vec3d ember = p.add(0, w * (1 + .57 * Math.sin(age * .31 + i)), 0);
                cube(f.fire(), ember, w * .41, CORE, seed + i, tumble(seed + i, age / 20, 3));
            }
        }
    }

    /** A connected hot filament between the moving coals. */
    private record Stream(Vec3d origin, Vec3d span, Vec3d bend, double ticks, double size,
                          boolean lens) implements InkFrame.Surface {
        private Vec3d at(double u) { return origin.add(span.multiply(u)).add(bend.multiply(4 * u * (1 - u))); }
        private Vec3d tangent(double u) { return span.add(bend.multiply(4 - 8 * u)); }
        private double pulse(double u) { return .5 + .5 * Math.cos(u * TAU - ticks * .68); }

        @Override public void emit(SkyMesh mesh) {
            Vec3d across = span.crossProduct(bend).normalize();
            SkyMesh.Joint last = null;
            for (int i = 0; i <= 12; i++) {
                double u = i / 12., heat = pulse(u);
                Vec3d p = at(u);
                double w = (.069 + .061 * heat) * size;
                if (lens) w *= smoothstep((p.length() - .83) / 1.13);
                SkyMesh.Joint next = SkyMesh.joint(p, across, tangent(u).crossProduct(across).normalize(), w, w * .73);
                if (last != null) mesh.join(last, next, SkyMesh.mix(0xff7323, 0xffcd5a, heat), 0xfff6c1);
                last = next;
            }
        }
    }

    /** Three solar flares lift off the surface at aim lock and fold back under the fingers. */
    private static void flare(InkFrame f, Vec3d c, double r, double grip, double ticks, double seed) {
        for (int arm = 0; arm < 3; arm++) for (int i = 0; i < 6; i++) {
            double u = i / 5., a = arm * TAU / 3 + 1.26 * u + .11 * ticks;
            Vec3d radial = new Vec3d(Math.cos(a), 0, Math.sin(a));
            double bend = Math.sin(Math.PI * u);
            Vec3d p = c.add(radial.multiply(r * (.79 + .49 * bend * grip))).add(0, r * (u - .44) * grip, 0);
            double w = r * .17 * grip * (1 - .52 * u);
            cube(f.fire(), p, w, r * .31 * grip, w, heat(4 - u * 2.6), seed + i,
                    basis(radial.crossProduct(UP).add(0, .72 * grip, 0)));
        }
    }

    private static void draw(InkFrame f, Vec3d c, double r, double fire, Vec3d vel, double age, double seed) {
        // Keep the shell's rotation continuous across release.
        double spin = (age - FireballSpell.TIMING.release()) * .074;
        Vec3d[] axes = rotate(yawAxes(.48 + spin), X, .59 + .32 * spin);
        double body = r * (.64 + .36 * fire);
        if (fire < .98) {
            InkKit.blob(f.ink(), c, body * (.84 - fire * .65), InkKit.INK, InkKit.GLOSS, seed, f.now());
            // Eight dark corners separate, thinning to expose the light through the cracks.
            for (int i = 0; i < 8; i++) {
                Vec3d p = c;
                for (int axis = 0; axis < 3; axis++) {
                    double sign = (i & (1 << axis)) == 0 ? -1 : 1;
                    p = p.add(axes[axis].multiply(sign * body * (.37 + fire * .19)));
                }
                double w = body * .76 * (1 - fire);
                InkKit.cube(f.ink(), p, w, i % 3 == 1 ? InkKit.DEEP : InkKit.INK, seed + i, axes);
            }
        }
        if (fire <= .01) return;
        double core = body * Math.sqrt(fire);
        Vec3d back = flightBack(vel);
        double stretch = back == null ? 0 : smoothstep((age - FireballSpell.TIMING.release()) / 5);
        double split = clearance(f, c);
        heart(f, c, axes, core, back, age, seed, split);
        for (int i = 0; i < 14; i++) {
            Vec3d radial = tongueRadial(i, 14, back, spin);
            Vec3d dir = tongueDir(radial, back);
            Vec3d root = tongueRoot(c, radial, r);
            Vec3d curl = radial.crossProduct(back == null ? UP : back);
            double key = seed + i * 7.3;
            double length = core * (.79 + .36 * noise(age * .15 + key)) * (1 + 1.94 * stretch);
            int steps = back == null ? 6 : 9;
            for (int j = 0; j < steps; j++) {
                double u = fract(age / 9 + j / (double) steps + rnd(key));
                Vec3d path = back == null ? dir : dir.lerp(back, smoothstep(u));
                double hook = Math.sin(u * Math.PI);
                double bend = .42 + .28 * stretch * Math.sin(key + 3.13 * u);
                Vec3d p = root.add(path.multiply(length * u)).add(curl.multiply(hook * core * bend));
                if (back != null) p = p.add(radial.multiply(hook * core * .17 * stretch));
                double w = core * (.31 + .19 * rnd(key + .7)) * Math.pow(1 - u, .63) * (1 - .65 * split);
                double h = w * (1 + (.65 + .36 * rnd(key + j)) * stretch);
                Vec3d[] flow = basis(path, u + key + .54 * stretch * rnd(key + j * .7));
                if (u < .71) cube(f.fire(), p, w, h, w, heat(3.27 - 3.9 * u), key + j, flow);
                else InkKit.cube(f.ink(), p, w, h, w, InkKit.cool((u - .71) / .29), key + j, flow, 1);
            }
        }
    }

    /** Keep the oncoming outline, but let air between the coals in the last two blocks before contact. */
    private static double clearance(InkFrame f, Vec3d c) {
        return f.fire().lens ? 1 - smoothstep((c.distanceTo(f.camera()) - FireballSpell.RADIUS) / 2.15) : 0;
    }

    /** Six faces made of four coals each. The hottest pieces turn toward the oncoming air. */
    private static void heart(InkFrame f, Vec3d c, Vec3d[] axes, double r, Vec3d back, double age, double seed,
                              double split) {
        cube(f.fire(), c, r * .94 * (1 - split), YELLOW, seed, axes);
        Vec3d eye = f.camera().subtract(c).normalize();
        for (int face = 0; face < 6; face++) {
            Vec3d normal = axes[face % 3].multiply(face < 3 ? 1 : -1);
            Vec3d across = axes[(face + 1) % 3], up = normal.crossProduct(across);
            double front = back == null ? .26 : -normal.dotProduct(back);
            for (int i = 0; i < 4; i++) {
                double key = seed + face * 4.1 + i;
                double glow = noise(key + age * .12);
                Vec3d p = c.add(normal.multiply(r * (.52 + .08 * glow)))
                        .add(across.multiply((i % 2 == 0 ? 1 : -1) * r * .232))
                        .add(up.multiply((i < 2 ? 1 : -1) * r * .232));
                double w = r * (.45 + .12 * rnd(key)) * (1 - split * (.49 + .32 * Math.abs(normal.dotProduct(eye))));
                if (split > 0) p = c.lerp(p, 1 + split * .29);
                cube(f.fire(), p, w, heat(2.26 + .93 * front + 1.82 * glow), key,
                        rotate(axes, normal, .53 * Math.sin(key + age * .17)));
            }
        }
    }

    private static void wake(InkFrame f, Vec3d c, Vec3d velocity, double age, double seed) {
        Vec3d[] axes = basis(velocity);
        for (int i = 0; i < 12; i++) {
            double k = fract((age + i) / 12), back = k * 12;
            if (back > age) continue;
            double a = seed + i * 2.4;
            Vec3d offset = axes[0].multiply(Math.cos(a)).add(axes[2].multiply(Math.sin(a)));
            Vec3d p = c.subtract(velocity.multiply(back)).add(offset.multiply(.82 + .49 * k)).add(0, -2.52 * k * k, 0);
            double s = .28 * (1 - k);
            InkKit.cube(f.ink(), p, s, s * 1.94, s, InkKit.cool(k), seed + i, basis(velocity.add(0, -.44 * k, 0)), 1);
        }
    }

    /** The burst has eight ticks. Start with a crushed heart, send the hot front out first, let the ink follow it down. */
    private static void burst(InkFrame f, Vec3d c, Vec3d velocity, double k, double seed) {
        if (k >= 1) return;
        double flash = 1 - smoothstep(k * 2), split = clearance(f, c);
        if (flash > 0) {
            heart(f, c, rotate(yawAxes(k), X, .42), 1.4 * flash, null, k * 10, seed, split);
            scatter(f, c, velocity, k * 8, seed, split);
        }
        for (int i = 0; i < 18; i++) {
            double key = seed + i * 7.3;
            Vec3d dir = rotate(sphereDir(i, 18), UP, seed + k * .19 + .56 * rnd(key + .07));
            double delay = .19 * rnd(key + .5);
            double distance = FireballSpell.BURST * (.73 + .27 * rnd(key + .73));
            double size = (.26 + .32 * rnd(key)) * (1 - split * .58);
            // Coals peel off in staggered, short arcs. Leave the dark centre visible as the ground ignites.
            for (int j = 0; j < 3; j++) {
                double u = (k - delay - .07 * j) / (1 - delay - .07 * j);
                if (u <= 0 || u >= 1) continue;
                double reach = distance * (1 - Math.pow(1 - u, 3));
                double lift = 1.91 + 1.64 * rnd(key + 1), hop = lift * u * (1 - u);
                Vec3d p = c.add(dir.multiply(reach)).add(0, hop - u * u, 0);
                Vec3d path = dir.multiply(3 * distance * (1 - u) * (1 - u)).add(0, lift * (1 - 2 * u) - 2 * u, 0);
                double s = size * (1 - j * .28) * (1 - u) * smoothstep(u * 10);
                double cool = u + .091 * j;
                if (cool < .53) cube(f.fire(), p, s, s * (1.68 - u), s, heat(4.3 - 6.4 * cool), key + j,
                        basis(path, key + u));
                else CopyFx.bead(f, p, path, s * .47, SkyMesh.INK, SkyMesh.AMETHYST);
            }
        }
    }

    /** The shell stops at contact. The incoming tail takes another three ticks to roll around its sides. */
    private static void scatter(InkFrame f, Vec3d c, Vec3d velocity, double ticks, double seed, double split) {
        Vec3d back = flightBack(velocity);
        if (back == null) return;
        Vec3d[] plane = basis(back);
        double bloom = smoothstep(ticks / 3.4);
        double fade = (1 - smoothstep((ticks - 1.3) / 2.7)) * (1 - .64 * split);
        for (int arm = 0; arm < 3; arm++) {
            Vec3d prior = null;
            for (int j = 0; j <= 7; j++) {
                double u = j / 7., key = seed + arm * 4.3 + j;
                double angle = arm * TAU / 3 + .48 * Math.sin(seed) + 1.28 * u + .91 * bloom;
                Vec3d ray = plane[0].multiply(Math.cos(angle)).add(plane[2].multiply(Math.sin(angle)));
                double hook = Math.sin(u * Math.PI);
                double reach = FireballSpell.RADIUS * (.46 + .42 * hook) + .94 * bloom;
                Vec3d p = c.add(back.multiply(.21 + 3 * u * (1 - .57 * bloom) - .92 * bloom))
                        .add(ray.multiply(reach)).add(0, .66 * bloom + .39 * hook, 0);
                if (prior != null) {
                    Vec3d at = p.lerp(prior, .5), path = prior.subtract(p);
                    double w = (.48 + .17 * rnd(key)) * (1 - u * .59) * fade;
                    double h = path.length() * 1.11 * fade;
                    double cool = .78 * u + .45 * bloom;
                    if (cool < .77) cube(f.fire(), at, w, h, w, heat(4.48 - 4.86 * cool), key, basis(path, key));
                    else CopyFx.bead(f, at, path, w * .52, SkyMesh.INK, SkyMesh.AMETHYST);
                }
                prior = p;
            }
        }
    }

    /** Opposite unit flight direction, or null when stationary/forming (including near-zero velocity). */
    static Vec3d flightBack(Vec3d vel) {
        return vel == null || vel.lengthSquared() < 1e-6 ? null : vel.normalize().multiply(-1);
    }

    /** Radial anchor on the ball; turns round the flight axis in flight so the tail stays behind the ball. */
    static Vec3d tongueRadial(int i, int count, Vec3d back, double spin) {
        return rotate(sphereDir(i, count), back != null ? back : UP, spin);
    }

    /** Flame direction for a tongue: outward while forming, swept back along {@code back} in flight. */
    static Vec3d tongueDir(Vec3d radial, Vec3d back) {
        return back != null ? radial.add(back.multiply(1.6)).normalize() : radial;
    }

    /** Where a flame tongue is rooted on the ball's 0.35*r shell. */
    static Vec3d tongueRoot(Vec3d center, Vec3d radial, double radius) {
        return center.add(radial.multiply(radius * .35));
    }

    /** Both burning discs keep their full outline until damage actually ends. Height indicates when the fire arms. */
    static void ground(InkFrame f, FirstWizardEffectEntity e) {
        float delta = f.delta();
        Vec3d c = e.getLerpedPos(delta);
        if (!f.near(c, 128)) return;
        double age = e.age(delta), radius = e.size(), seed = e.getId() * 7.9;
        double grow = smoothstep(age / Math.max(1, e.form() * .67));
        double lit = smoothstep((age - e.form() + 2) / 2);
        double remaining = e.life() - age;
        InkKit.pool(f, c.add(0, .01, 0), radius, grow, seed);
        int rim = (int) Math.ceil(radius * 3.7), inside = (int) Math.ceil(radius * radius * .94);
        for (int i = 0; i < rim + inside; i++) {
            double key = seed + i * 5.1;
            double a = i < rim ? (i + .42 * rnd(key)) * TAU / rim : i * 2.4;
            double d = i < rim ? .846 + .066 * rnd(key + 1) : .73 * Math.sqrt((i - rim + .25) / inside);
            Vec3d radial = new Vec3d(Math.cos(a), 0, Math.sin(a));
            Vec3d root = c.add(radial.multiply(radius * d)).add(0, .066, 0);
            double wake = smoothstep((grow - .75 * d) * 4);
            // Three crests chase one another across the folds. The roots stay planted inside the true disc.
            double wave = seed + 3 * a + 2.21 * d - .154 * age;
            double crest = .5 + .5 * Math.cos(wave);
            // Coals in the centre gutter out first. Keep hot teeth around the full
            // damage radius until the server removes the hazard.
            double dying = i < rim ? .42 + .58 * smoothstep(remaining / 10)
                    : smoothstep((remaining - 1 - 4 * rnd(key + 5)) / 8);
            double size = (.28 + .145 * rnd(key + 2) + .132 * crest) * wake * (.24 + .76 * dying);
            double height = (.43 + .24 * rnd(key + 3) + .59 * crest * crest) * (.25 + .75 * lit) * dying;
            double twist = .29 + .36 * Math.sin(wave) + .13 * Math.sin(key + age * .34);
            Vec3d lean = UP.add(radial.crossProduct(UP).multiply(twist)).subtract(radial.multiply(.36 * d * crest));
            double heat = .71 + lit * (.23 + .23 * crest);
            InkKit.coolingFlame(f, root, lean, size * (.6 + .4 * lit), height, key, heat, .51 + .16 * crest);
        }
    }
}
