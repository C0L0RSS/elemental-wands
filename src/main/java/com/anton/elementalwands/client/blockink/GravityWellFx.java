package com.anton.elementalwands.client.blockink;

import static com.anton.elementalwands.client.blockfire.BlockFireKit.*;

import com.anton.elementalwands.client.blockspace.BlockSpaceKit;
import com.anton.elementalwands.entity.firstwizard.FirstWizardEffectEntity;
import com.anton.elementalwands.entity.firstwizard.spell.GravityWellSpell;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.Vec3d;

/** A dark glass heart holds together through the lob. Three streams of debris wind in, then break outwards. */
final class GravityWellFx {
    /** Held clear of the hovering host's face, shared by the three grips. */
    static final double HOLD = GravityWellSpell.HEIGHT + .72;

    private GravityWellFx() {}

    /** {@link GravityWellSpell#KIND}: stage 0 forming over the head, 1 in flight. */
    static void orb(InkFrame f, FirstWizardEffectEntity e) {
        float delta = f.delta();
        double seed = e.getId() * 12.1;
        if (e.stage() == 0) {
            Entity owner = f.world().getEntityById(e.ownerId());
            Vec3d c = owner != null ? owner.getLerpedPos(delta).add(0, HOLD, 0)
                    : e.getLerpedPos(delta).add(0, HOLD - GravityWellSpell.HEIGHT, 0);
            if (!f.near(c, 160)) return;
            double formed = e.formed(delta), r = GravityWellSpell.formingRadius(formed);
            double colour = smoothstep((formed - .18) / .6);
            core(f, c, r, colour, 0, seed);
            if (f.embers()) for (int arm = 0; arm < 3; arm++) {
                Vec3d tip = f.tip(e, arm);
                if (tip == null) continue;
                double gap = tip.distanceTo(c) - r;
                if (gap < -.25 || gap > .92) continue;
                Vec3d dir = tip.subtract(c).normalize();
                double width = .15 * colour * (1 - smoothstep(gap / .92));
                facet(f, c.add(dir.multiply(.81 * r)), tip, width, width, BlockSpaceKit.BLUE, .95);
            }
            return;
        }
        double u = clamp(e.stageAge(delta) / GravityWellSpell.FLIGHT);
        Vec3d launch = e.auxPoint(), landing = launch.add(e.dir());
        Vec3d c = toss(launch, landing, u);
        if (!f.near(c, 160)) return;
        core(f, c, GravityWellSpell.ORB_RADIUS, 1, 0, seed);
        if (!f.embers()) return;
        // The two lips of the orbit pull thin trails off the moving shell. Sample the real arc behind them.
        for (int sign = -1; sign <= 1; sign += 2) {
            Vec3d prev = c;
            for (int j = 0; j < 7; j++) {
                double back = u - j / (double) GravityWellSpell.FLIGHT;
                if (back < 0) break;
                double a = f.now() - j / 20.0;
                Vec3d p = toss(launch, landing, back).add(orbit(a, a * 3.3).multiply(.93 * sign))
                        .add(0, -.022 * j * j, 0);
                double s = .2 * (1 - j / 7.0);
                if (j > 0 && j < 5) facet(f, prev, p, s, s, sign < 0 ? BlockSpaceKit.BLUE : BlockSpaceKit.GLASS, .7 - .1 * j);
                if (j >= 4) InkKit.cube(f.ink(), p, s * 1.7, InkKit.cool(j / 6.0), seed + j, tumble(seed + j, a, 4));
                prev = p;
            }
        }
    }

    /** Pass smoothly from the raised grips to the unmodified lob during the first five ticks. */
    private static Vec3d toss(Vec3d launch, Vec3d landing, double u) {
        double lift = (HOLD - GravityWellSpell.HEIGHT) * (1 - smoothstep(u * GravityWellSpell.FLIGHT / 5.0));
        return GravityWellSpell.arc(launch, landing, u).add(0, lift, 0);
    }

    /** A tilted orbital plane that precesses slowly around the void. */
    private static Vec3d orbit(double time, double angle) {
        double y = Math.sin(angle);
        return rotate(new Vec3d(Math.cos(angle), .6 * y, .8 * y), UP, time * .54);
    }

    /** The orbit is broken into opposing hooks with a cold leading facet and a thin trailing edge. */
    private static void core(InkFrame f, Vec3d c, double r, double colour, double build, double seed) {
        double t = f.now();
        // From inside the calm centre, leave the pull and its closing fragments visible around the player.
        if (f.space().lens) r *= smoothstep((c.distanceTo(f.camera()) - .35) / 2.05);
        if (r < .03) return;
        double coat = 1 - colour;
        if (coat > .02) InkKit.blob(f.ink(), c, r * (.56 + .33 * coat), InkKit.INK, InkKit.RIM, seed, t);
        if (colour < .03) return;
        double v = r * colour;
        Vec3d[] axes = rotate(yawAxes(t * 1.1 + build * build), Z, .35);
        // Overlapping stepped faces leave dark corners visible through the rotating glass.
        for (int i = 0; i < 3; i++) {
            f.space().box(c, (i == 0 ? .78 : .5) * v, (i == 1 ? .78 : .5) * v, (i == 2 ? .78 : .5) * v,
                    axes, BlockSpaceKit.VOID, i, 1, 1);
        }
        f.space().box(c, .64 * v, .64 * v, .64 * v, rotate(axes, UP, .65 - t * .9),
                BlockSpaceKit.GLASS, 0, 1, .76);
        double spin = t * 3.3 + build * build * 3.6;
        for (int sign = -1; sign <= 1; sign += 2) {
            Vec3d prev = c.add(orbit(t, spin).multiply(v * sign * 1.04));
            for (int j = 1; j <= 8; j++) {
                double u = j / 8.0;
                Vec3d p = c.add(orbit(t, spin - 2.6 * u).multiply(sign * v * (1.04 + .24 * u)))
                        .add(0, sign * .14 * v * Math.sin(u * Math.PI), 0);
                double width = v * (.28 + .13 * build) * (1.13 - u);
                int row = j == 1 || u < build * .9 ? BlockSpaceKit.STARLIGHT
                        : sign < 0 ? BlockSpaceKit.BLUE : BlockSpaceKit.RIM;
                facet(f, prev, p, width, width * .68, row, 1);
                prev = p;
            }
        }
    }

    /** A short bevel of Space glass from a to b. */
    private static void facet(InkFrame f, Vec3d a, Vec3d b, double width, double depth, int row, double alpha) {
        Vec3d span = b.subtract(a);
        double length = span.length();
        if (length < .01 || width < .01) return;
        f.space().box(a.lerp(b, .5), .5 * width, length * .55, .5 * depth, basis(span), row, 0, 1, alpha);
    }

    /** A player caught in the well still needs to see the copy preparing its next cast. */
    private static double clearance(InkFrame f, Vec3d p) {
        return f.ink().lens ? .17 + .83 * smoothstep((p.distanceTo(f.camera()) - .62) / 4.25) : 1;
    }

    /** {@link GravityWellSpell#WELL_KIND}: stage 0 pulling, 1 tightening, 2 the burst. */
    static void well(InkFrame f, FirstWizardEffectEntity e) {
        float delta = f.delta();
        Vec3d c = e.getLerpedPos(delta);
        if (!f.near(c, 160)) return;
        double seed = e.getId() * 6.7, age = Math.max(0, e.age(delta)) / 20;
        if (e.stage() == 2) {
            burst(f, c, Math.max(0, e.stageAge(delta)) / GravityWellSpell.FADE, seed);
            return;
        }
        double build = e.stage() == 1 ? clamp(e.stageAge(delta) / GravityWellSpell.BUILDUP) : 0;
        double open = smoothstep(age / .43), bounce = smoothstep(age / .26);
        double height = .27 + 1.38 * bounce + .23 * Math.sin(Math.PI * open) + .75 * smoothstep(build);
        double radius = 1.06 - .31 * open + .54 * smoothstep(build);
        core(f, c.add(0, height, 0), radius, 1, build, seed);
        // The orb rebounds off a patch of the sky. The continuing pull is entirely airborne.
        if (open < 1) InkKit.pool(f, c.add(0, .01, 0), 1.4, 1 - open, seed);
        double reach = lerp(e.size(), GravityWellSpell.BURST, smoothstep(build * 1.35)) * open;
        if (reach <= radius) return;
        for (int arm = 0; arm < 3; arm++) {
            double start = seed + arm * TAU / 3 + .23 * age + .64 * build * build;
            Current stream = new Current(c, reach, radius, height, start);
            stream.draw(f, age, open, build, seed + arm * 42);
        }
    }

    /** Fragments pick up across a wide arc, accelerate inwards and whip up around the heart on their final turn. */
    private record Current(Vec3d centre, double reach, double radius, double height, double start) {
        private Vec3d point(double u, double spread, double lift) {
            double cube = u * u * u;
            double r = lerp(reach, radius * .8, u * (.44 + .56 * u));
            double a = start + spread * (1 - u) + u * (.1 + .73 * u) + 2.72 * cube * cube;
            double y = lerp(.13, height, cube * u) + lift * Math.sin(Math.PI * u);
            return centre.add(r * Math.cos(a), y, r * Math.sin(a));
        }

        void draw(InkFrame f, double age, double open, double build, double seed) {
            int count = f.embers() ? 12 : 8;
            double time = age + .25 * build * build;
            // Three tightening beats over the final sixteen ticks. Keep the last glint through the break.
            double warning = smoothstep(build * 8);
            double beat = .5 - .5 * Math.cos(TAU * (.1 + 2.15 * build + .85 * build * build));
            double flash = warning * Math.max(beat, smoothstep((build - .81) / .19));
            for (int i = 0; i < count; i++) {
                double key = seed + i * 2.7;
                // Each piece falls in at its own speed. Slightly offset each new pickup between laps.
                double travel = time * (.43 + .28 * rnd(key + 1)) + (i + .86 * rnd(key + 3)) / count;
                double u = fract(travel), lap = key + 11 * Math.floor(travel);
                double spread = (rnd(lap + 4) - .5) * 1.74;
                double lift = .11 + .92 * rnd(lap + 2) + .33 * build + .13 * flash;
                Vec3d p = point(u, spread, lift);
                double scale = open * clearance(f, p) * smoothstep(u / .08) * smoothstep((1 - u) / .15);
                if (scale < .02) continue;
                // Shorten the streak with the shard, especially on the fast turn just in front of the camera.
                Vec3d tail = point(Math.max(0, u - .046 * scale), spread, lift);
                Vec3d flow = p.subtract(tail).normalize();
                double w = (.17 + .23 * rnd(lap)) * scale;
                int row = flash > .42 + .22 * rnd(key) ? BlockSpaceKit.STARLIGHT : BlockSpaceKit.BLUE;
                if (i % 3 == 0) {
                    // A blue facet breaks away from a tumbling lump and races ahead into the current.
                    Vec3d[] axes = tumble(lap, time, 2.8 + 3.9 * rnd(key + 6));
                    double split = smoothstep((u - .29 - .24 * rnd(lap + 5)) / .17);
                    InkKit.cube(f.ink(), p, w, .73 * w, w * 1.19, InkKit.RIM, key, axes, 1);
                    Vec3d chip = p.add(axes[0].multiply(.48 * w)).add(flow.multiply(split * 1.35 * w));
                    double shine = w * (1 + .72 * flash);
                    f.space().box(chip, shine * .26, shine * .35, shine * .19, axes, row, 0, 1, 1);
                } else {
                    CopyFx.bead(f, p, flow, .47 * w, SkyMesh.TAR, SkyMesh.RIM);
                    double glow = w * ((i % 3 == 1 ? .32 : 0) + .18 * warning + .29 * flash);
                    facet(f, tail, p, glow, glow * .62, row, .62 + .35 * flash);
                }
            }
            coil(f, time, open, build, warning, flash, seed);
        }

        /** The lower end reaches the burst limit as the heart rises. Its pulse stays below the player's eyeline. */
        private void coil(InkFrame f, double time, double open, double build, double warning, double flash, double seed) {
            Vec3d prev = null;
            int spans = f.embers() ? 7 : 5;
            double root = Math.min(reach, 2.34 + .28 * build), base = .14 + .58 * warning;
            // Feed the underside as it grows. Winding up its sides would sweep across the trapped player's aim.
            double underside = Math.min(1.42, height * .8);
            // Negative indices add the incoming stroke at five blocks, even with reduced particles.
            for (int j = warning > 0 ? -4 : 0; j <= spans; j++) {
                double u = j < 0 ? j / 4.0 : j / (double) spans;
                double a = start + 1.1 + time * 1.62 + (u < 0 ? 1.46 : 2.06) * u;
                double r = u < 0 ? lerp(root, GravityWellSpell.BURST, -u) : lerp(root, radius * .56, u);
                double y = u < 0 ? lerp(base, .27, -u) : lerp(base, underside, u);
                Vec3d p = centre.add(r * Math.cos(a), y, r * Math.sin(a));
                if (prev != null) {
                    double light = .5 + .5 * Math.cos(time * 9 - u * TAU + seed);
                    double idle = j <= 0 ? 0 : (.045 + .14 * light) * Math.sin(Math.PI * (u - .5 / spans));
                    double active = (.17 + .15 * flash) * (1 - .7 * Math.abs(u));
                    double w = lerp(idle, active, warning) * open * clearance(f, p);
                    int row = warning < .5 && light < .44 ? BlockSpaceKit.GLASS
                            : flash > .52 ? BlockSpaceKit.STARLIGHT : BlockSpaceKit.BLUE;
                    facet(f, prev, p, w, w * .78, row, lerp(.42 + .48 * light, .78 + .2 * flash, warning));
                }
                prev = p;
            }
        }
    }

    /** The three coils shear apart. Short fans of glass break over the five-block limit and drain into the sky. */
    private static void burst(InkFrame f, Vec3d c, double k, double seed) {
        if (k >= 1) return;
        double flash = 1 - smoothstep(k * 4.5);
        // Fold the same orbit down into the shattering core over the first few frames.
        if (flash > .02) core(f, c.add(0, 1.1 + 1.3 * flash, 0), 1.18 * flash, 1, 1, seed);
        double spread = 1 - Math.pow(1 - clamp(k / .46), 3);
        int count = f.embers() ? 11 : 8;
        for (int arm = 0; arm < 3; arm++) {
            for (int i = 0; i < count; i++) {
                double u = i / (double) count, key = seed + arm * 31.7 + i;
                double keep = 1 - smoothstep((k - .22 - .16 * rnd(key)) / .6);
                double a = seed + (arm + .85 * u) * TAU / 3 + .46 * spread;
                double r = (GravityWellSpell.BURST - .44) * (.26 + .74 * spread) * (1 - .4 * u * u);
                double h = (.12 + .32 * rnd(key + 1)) * keep;
                double y = .055 + .5 * h + .55 * flash + Math.sin(Math.PI * spread) * (.15 + .76 * rnd(key));
                Vec3d p = c.add(r * Math.cos(a), y, r * Math.sin(a));
                double clear = clearance(f, p);
                h *= clear;
                keep *= clear;
                Vec3d[] axes = yawAxes(a - .72 + .4 * (rnd(key + 3) - .5));
                double length = (.6 + .52 * (1 - u)) * keep * (.7 + .3 * spread);
                double hot = 1 - smoothstep((k - .12 - .16 * u) / .2);
                if (hot > .02) {
                    int row = i % 3 == 0 ? BlockSpaceKit.STARLIGHT : BlockSpaceKit.BLUE;
                    f.space().box(p, .5 * length * hot, .55 * h * hot, .18 * hot * clear, axes, row, 0, 1, 1);
                }
                InkKit.cube(f.ink(), p.add(0, -.29 * h, 0).subtract(axes[0].multiply(.19 * length)),
                        1.12 * length, .64 * h, .3 * keep, InkKit.cool(.24 + .85 * k), key + 70, axes, 1);
            }
        }
        InkKit.pool(f, c.add(0, .01, 0), 2.2, (.38 + .62 * spread) * (1 - smoothstep(k)), seed);
        if (f.embers()) InkKit.splash(f, c.add(0, .55, 0), c.y, k * GravityWellSpell.FADE / 20, 10, 5, .23, seed + 7);
    }
}
