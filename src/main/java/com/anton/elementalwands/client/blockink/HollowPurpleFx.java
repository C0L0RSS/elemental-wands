package com.anton.elementalwands.client.blockink;

import static com.anton.elementalwands.client.blockfire.BlockFireKit.*;

import com.anton.elementalwands.client.blockspace.BlockSpaceKit;
import com.anton.elementalwands.entity.firstwizard.FirstWizardEffectEntity;
import com.anton.elementalwands.entity.firstwizard.FirstWizardEntity;
import com.anton.elementalwands.entity.firstwizard.spell.HollowPurpleSpell;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.Vec3d;

/** The two stars come together at aim lock. Their trails stay in orbit round a piece of the living sky. */
final class HollowPurpleFx {
    private static final int LOCK = HollowPurpleSpell.TIMING.aimLock();

    private HollowPurpleFx() {}

    /** The outer tendrils carry these points. Keep the two hands on their own sides as the stars wind up. */
    static Vec3d starPosition(Vec3d c, Vec3d forward, double age, int arm) {
        double lift = smoothstep(age / 17);
        double arc = smoothstep((age - 9) / 34) * Math.PI * 1.35;
        double pull = clamp(1 + (age - LOCK) / 10);
        double side = (arm == 0 ? 1 : -1) * (1 - pull * pull);
        Vec3d left = new Vec3d(forward.z, 0, -forward.x);
        return c.add(left.multiply(side * (1.7 + 1.05 * lift + .48 * Math.sin(arc))))
                .add(forward.multiply(side * 1.2 * Math.sin(arc) + .6 * (1 - lift)))
                .add(0, -3.2 * (1 - lift) - side * 1.12 * Math.cos(arc) * lift, 0);
    }

    /** Turning red and blue cores, their brightest facets flaring toward the viewer. */
    private static void star(InkFrame f, Vec3d c, Vec3d dir, double age, int arm) {
        int row = arm == 0 ? BlockSpaceKit.BLUE : BlockSpaceKit.RED;
        double side = arm == 0 ? 1 : -1;
        double r = (.17 + .48 * smoothstep(age / 14) + .16 * smoothstep((age - 15) / 18))
                * (1 - .22 * smoothstep((age - LOCK + 9) / 7)) * smoothstep((LOCK - age) / 1.6);
        Vec3d p = starPosition(c, dir, age, arm);
        Vec3d[] axes = rotate(yawAxes(side * age * .063), dir, side * (.4 + .04 * age));
        int frame = (int) (age * .3 + arm) & 3;
        if (r > .01) {
            double w = r * .52;
            f.space().box(p, r * .85, w, w, axes, row, frame, 1, 1);
            f.space().box(p, w, r * .85, w, axes, row, frame, 1, 1);
            f.space().box(p, w, w, r * .85, axes, row, frame, 1, 1);
            double pulse = 1.36 + .19 * Math.sin(age * .52);
            glint(f, p, r, r * pulse, r * .96, side * .28, arm == 0 ? 0x73dbff : 0xff8879);
            if (f.embers()) for (int i = 0; i < 4; i++) {
                double a = i * TAU / 4 + .135 * age;
                Vec3d ray = axes[0].multiply(Math.cos(a)).add(axes[1].multiply(Math.sin(a)));
                double h = r * (.067 + .038 * Math.cos(2 * a + side));
                f.space().box(p.add(ray.multiply(r * 1.27)), h, h, h, axes, row, frame, 1, 1);
            }
        }
        // When the hands release, the colour tears off along the last few positions and follows them in.
        if (!f.embers() || age < LOCK - 9) return;
        for (int i = 1; i <= 5; i++) {
            double sample = age - .86 * i;
            double w = .18 * (1 - i * .15) * smoothstep((sample - LOCK + 9) / 4) * smoothstep(LOCK - sample);
            f.space().box(starPosition(c, dir, sample, arm), w, w, w, axes, row, frame, 1, 1);
        }
    }

    /** Keep the optical highlight on the near face of its solid core, clear of the lens. */
    private static void glint(InkFrame f, Vec3d p, double depth, double width, double height, double angle, int hue) {
        Vec3d at = p.subtract(f.camera());
        if (width < .015 || at.length() < depth + (f.ink().lens ? 1.3 : .05)) return;
        Vec3d eye = at.normalize().negate();
        Vec3d side = rotate((Math.abs(eye.y) < .93 ? UP : X).crossProduct(eye).normalize(), eye, angle);
        f.surfaces().add(new Glint(at.add(eye.multiply(depth)), side.multiply(width),
                eye.crossProduct(side).multiply(height), hue));
    }

    private record Glint(Vec3d c, Vec3d across, Vec3d up, int hue) implements InkFrame.Surface {
        @Override public void emit(SkyMesh mesh) {
            for (int sign = -1; sign <= 1; sign += 2) {
                Vec3d x = across.multiply(sign), y = up.multiply(sign);
                Vec3d horizontal = c.add(x.multiply(.24)), vertical = c.add(y.multiply(.29));
                mesh.face(c, horizontal.subtract(y.multiply(.066)), c.add(x), horizontal.add(y.multiply(.066)), hue);
                mesh.face(c, vertical.add(x.multiply(.042)), c.add(y), vertical.subtract(x.multiply(.042)), hue);
                Vec3d spark = c.add(x.multiply(.37)).add(y.multiply(.41));
                Vec3d a = x.multiply(.04), b = y.multiply(.061);
                mesh.face(spark.add(a), spark.add(b), spark.subtract(a), spark.subtract(b), 0xffffff);
            }
            // The white centre sits slightly proud of the coloured points.
            Vec3d mid = c.add(across.crossProduct(up).normalize().multiply(.012));
            Vec3d a = across.multiply(.18), b = up.multiply(.23);
            mesh.face(mid.add(a), mid.add(b), mid.subtract(a), mid.subtract(b), 0xffffff);
        }
    }

    static void orb(InkFrame f, FirstWizardEffectEntity e) {
        float delta = f.delta();
        double age = e.age(delta), seed = e.getId() * 7.1;
        if (e.stage() == 0) {
            Entity owner = f.world().getEntityById(e.ownerId());
            if (!(owner instanceof FirstWizardEntity copy)) return;
            Vec3d dir = e.dir().normalize();
            Vec3d c = HollowPurpleSpell.formingCenter(copy.getLerpedPos(delta), e.auxPoint().y, dir, age);
            if (!f.near(c, 160)) return;
            double ticks = age - LOCK;
            if (ticks < 5) {
                star(f, c, dir, age, 0);
                star(f, c, dir, age, 1);
            }
            double merge = smoothstep((ticks + 2) / 5);
            double heart = .25 * smoothstep((age - 6) / 32);
            double r = e.size() / 3 * (lerp(heart, 1, merge) + .09 * Math.sin(merge * Math.PI));
            draw(f, c, dir, age, r, 0, merge);
            // The two lights become a single starburst as the heading freezes.
            double flash = smoothstep((ticks + .7) / 1.4) * (1 - smoothstep((ticks - .7) / 4));
            glint(f, c, r * 1.12, flash * 4.3, flash * 2.2, .12, 0xe0acff);
            return;
        }
        Vec3d c = e.getLerpedPos(delta);
        if (!f.near(c, 180)) return;
        Vec3d velocity = e.dir();
        Vec3d dir = velocity.lengthSquared() < 1e-6 ? Z : velocity.normalize();
        double travelled = c.subtract(e.auxPoint()).horizontalLength();
        double r = HollowPurpleSpell.radius(travelled);
        double collapse = e.stage() == 2 ? clamp(e.stageAge(delta) / HollowPurpleSpell.COLLAPSE) : 0;
        double core = r * (1 - smoothstep(collapse));
        draw(f, c, dir, age, core, travelled, 1);
        if (collapse > .46) {
            // The fusion star closes inside the shrinking shell, falling to a point before the final tick.
            double glimmer = smoothstep((collapse - .46) / .17) * (1 - smoothstep((collapse - .61) / .29));
            double width = Math.min(core, 1.52) * glimmer;
            if (f.ink().lens) width *= smoothstep((c.distanceTo(f.camera()) - 2) / 5);
            glint(f, c, core * 1.12, width, width * .52, .12, 0xeac8ff);
        }
        if (collapse == 0) gather(f, c, dir, travelled, r, seed);
        wake(f, c, dir, travelled, seed, 1 - smoothstep(collapse * 1.5));
        if (collapse > 0 && collapse < 1 && f.embers()) {
            // The last pieces turn back into the centre, leaving the lane empty.
            for (int i = 0; i < 20; i++) {
                Vec3d ray = rotate(sphereDir(i, 20), UP, collapse * 1.3);
                Vec3d p = c.add(ray.multiply(r * (1 - collapse * collapse)));
                double s = r * .08 * Math.sin(Math.PI * collapse);
                InkKit.cube(f.ink(), p, s, s * 2.5, s, InkKit.cool(collapse), seed + i, basis(ray), 1);
            }
        }
    }

    private static void draw(InkFrame f, Vec3d c, Vec3d dir, double age, double r, double d, double merge) {
        if (r < .02) return;
        Vec3d left = UP.crossProduct(dir);
        // Integrate distance / radius while the server radius grows linearly, then roll at constant size.
        double full = HollowPurpleSpell.RADIUS, grow = HollowPurpleSpell.GROW;
        double roll = 1.5 * grow / full * Math.log(1 + 2 * Math.min(d / grow, 1)) + Math.max(0, d - grow) / full;
        roll += .046 * Math.min(age - LOCK, HollowPurpleSpell.LOCK_LEAD);
        Vec3d[] axes = rotate(rotate(new Vec3d[]{left, UP, dir}, dir, .48), left, roll);
        Vec3d relative = c.subtract(f.camera());
        double opening = f.ink().lens ? smoothstep((1.57 - relative.length() / r) / .66) : 0;
        if (opening < 1) {
            double flash = 1 - smoothstep(Math.abs(age - LOCK - 1) / 5);
            f.surfaces().add(new Shell(relative, axes, r, merge, flash, opening));
        }
        if (merge <= .01) return;
        for (int arm = 0; arm < 2; arm++) {
            int side = arm == 0 ? 1 : -1;
            Vec3d cross = rotate(left, dir, side * .82);
            Vec3d along = rotate(dir, cross, .31);
            Vec3d normal = cross.crossProduct(along);
            double angle = arm * Math.PI + (age - LOCK) * .137;
            int hue = arm == 0 ? 0x88deff : 0xff9684;
            // A bright leading facet and a taper in the original star's colour, with air between the strokes.
            for (int i = 0; i < 25; i++) {
                if (i == 12 || i == 18 || i == 21 || i == 23) continue;
                double a = angle - i * .18;
                Vec3d radial = cross.multiply(Math.cos(a)).add(along.multiply(Math.sin(a)));
                Vec3d tangent = normal.crossProduct(radial);
                Vec3d p = c.add(radial.multiply(.95 * r));
                double w = r * merge * (.105 - i * .0038);
                double near = f.space().lens ? smoothstep((p.distanceTo(f.camera()) - 1) / 2.63) : 1;
                Vec3d[] flow = {radial, tangent, normal};
                int row = arm == 0 ? BlockSpaceKit.BLUE : BlockSpaceKit.RED;
                f.space().box(p, .63 * w * near, r * .096 * merge * near, w * near, flow, row, i & 3, 1, 1);
                if (i == 0) glint(f, p, w * 1.31 * near, w * 2.41 * near, w * 1.47 * near, side * .27, hue);
                if (d > 0 && i % 3 == 0 && f.embers()) {
                    double u = fract(age * .083 + i * .623);
                    double s = Math.sin(Math.PI * u) * w * near * smoothstep(d / 3);
                    Vec3d flake = p.add(radial.multiply(r * (.09 + .17 * u)))
                            .add(normal.multiply(side * s * 1.42)).subtract(tangent.multiply(r * u * .38));
                    CopyFx.bead(f, flake, tangent, .23 * s, hue, 0xffffec);
                }
            }
        }
    }

    /** The passing stars pull loose flecks up from the floor and over the orb's shoulders. */
    private static void gather(InkFrame f, Vec3d c, Vec3d dir, double travelled, double r, double seed) {
        Vec3d left = UP.crossProduct(dir);
        double first = smoothstep(travelled / 6);
        int count = f.embers() ? 11 : 5;
        for (int side = -1; side <= 1; side += 2) for (int i = 0; i < count; i++) {
            double key = seed + i * 3.79 + side;
            double u = fract((travelled + .74 * side) / 9 + (i + .58 * rnd(key)) / count);
            double arc = Math.sin(u * Math.PI);
            double size = r * (.035 + .051 * rnd(key + 1)) * arc * first;
            double lift = smoothstep(u);
            double height = lerp(.13 - HollowPurpleSpell.HEIGHT, r * (.54 + .37 * rnd(key + 3)), lift);
            double sideways = .93 + arc * (.22 + .2 * rnd(key + 2)) - .41 * lift;
            double ahead = r * (.63 - 1.29 * u);
            Vec3d p = c.add(dir.multiply(ahead)).add(left.multiply(side * r * sideways)).add(0, height, 0);
            if (f.ink().lens) size *= smoothstep((p.distanceTo(f.camera()) - 1.1) / 2.61);
            Vec3d speed = left.multiply(side * (.33 * Math.cos(u * Math.PI) - .41 * u)).add(0, 1, 0);
            if (i % 3 == 0) {
                int glow = side == 1 ? 0x9cdfff : 0xffaaa0;
                CopyFx.bead(f, p, speed, size * .43, SkyMesh.AMETHYST, glow);
            } else {
                InkKit.cube(f.ink(), p, size * .78, size * 1.43, size, InkKit.cool(1 - u), key,
                        tumble(key, f.now(), 4), 1);
            }
        }
    }

    /** A pair of wakes anchored where the orb passed. Let each piece land and vanish before reusing it. */
    private static void wake(InkFrame f, Vec3d c, Vec3d dir, double travelled, double seed, double fade) {
        Vec3d left = UP.crossProduct(dir);
        double floor = c.y - HollowPurpleSpell.HEIGHT;
        int count = f.embers() ? 12 : 5;
        for (int side = -1; side <= 1; side += 2) for (int i = 0; i < count; i++) {
            double key = seed + side * (i + 1);
            double k = fract(travelled / 12 + (i + .75 * rnd(key)) / count);
            double d = travelled - k * 12;
            if (d <= 0) continue;
            double r = HollowPurpleSpell.radius(d);
            Vec3d p = c.subtract(dir.multiply(k * 12)).add(left.multiply(side * r * (.57 + .38 * k + .11 * rnd(key + 1))));
            p = new Vec3d(p.x, floor + .15 + r * (.14 + .2 * rnd(key + 2)) * Math.sin(Math.PI * k), p.z);
            double s = r * (.085 + .036 * rnd(key + 3)) * Math.sin(Math.PI * k) * smoothstep(d / 3) * fade;
            InkKit.cube(f.ink(), p, s, s * 1.63, s * .72, InkKit.cool(k), key, tumble(key, f.now(), 3), 1);
        }
    }

    /** A clipped square at each latitude. Wrap the intro's folds round the steps on both sides of a luminous cut. */
    private record Shell(Vec3d centre, Vec3d[] axes, double radius, double merge, double flash,
                         double opening) implements InkFrame.Surface {
        private static final double[] EDGE = {1, .77, .77, .39, .39, -.39, -.39, -.77, -.77, -1,
                -1, -.77, -.77, -.39, -.39, .39, .39, .77, .77, 1};
        private static final double[] SPAN = {.86, .86, .86, .83, .83, .75, .75, .62, .62, .4, .4, 0};
        private static final double[] HEIGHT = {0, .021, .11, .11, .31, .31, .52, .52, .72, .72, .86, .86};

        @Override public void emit(SkyMesh mesh) {
            int n = EDGE.length;
            Vec3d sight = centre.normalize();
            Vec3d[] edge = new Vec3d[n];
            for (int i = 0; i < n; i++) {
                double x = EDGE[i], z = EDGE[(i + 3 * n / 4) % n];
                edge[i] = axes[0].multiply(x * radius).add(axes[2].multiply(z * radius));
            }
            for (int sign = -1; sign <= 1; sign += 2) {
                Vec3d[] previous = new Vec3d[n], ring = new Vec3d[n];
                for (int j = 0; j < SPAN.length; j++) {
                    Vec3d axis = centre.add(axes[1].multiply(sign * HEIGHT[j] * radius));
                    for (int i = 0; i < n; i++) ring[i] = axis.add(edge[i].multiply(SPAN[j]));
                    // Reverse the winding above the cut to keep both hemispheres front-lit.
                    for (int i = 0; j > 0 && i < n; i++) {
                        int first = sign > 0 ? (i + 1) % n : i;
                        int next = sign > 0 ? i : (i + 1) % n;
                        Vec3d a = previous[first], b = previous[next], c = ring[next], d = ring[first];
                        if (opening > 0) {
                            // Unpick the shell from the middle as it reaches the eye. The outline keeps rolling.
                            Vec3d middle = a.add(b).add(c).add(d).multiply(.25);
                            double dot = middle.normalize().dotProduct(sight);
                            double cut = smoothstep((dot - 1 + opening * opening) / .11);
                            if (cut >= 1) continue;
                            if (cut > 0) {
                                a = a.lerp(middle, cut);
                                b = b.lerp(middle, cut);
                                c = c.lerp(middle, cut);
                                d = d.lerp(middle, cut);
                            }
                        }
                        if (j <= 3) {
                            int hot = j == 1 ? 0xfceaff : j == 2 ? SkyMesh.AMETHYST : SkyMesh.RIM;
                            int colour = SkyMesh.mix(SkyMesh.PLUM, hot, merge);
                            mesh.face(a, b, c, d, SkyMesh.mix(colour, 0xffffff, flash * .7));
                        } else if (j % 2 == 1 && j < 11 && merge > 0) {
                            // A few facets on each step pick up the violet light from the cut.
                            double shine = Math.pow(.5 + .5 * Math.cos(i * .942 + j * sign), 2);
                            int colour = SkyMesh.mix(SkyMesh.PLUM, SkyMesh.AMETHYST, merge * shine * .91);
                            mesh.face(a, b, c, d, colour);
                        } else {
                            double u = (i + (sign > 0 ? 1. : 0.)) / n, u1 = u - (double) sign / n;
                            double v = .5 + sign * (j - 4) / 16.0, v1 = v + sign / 16.0;
                            int tint = j % 2 == 0 ? 0xffffff : 0xcdb5fd;
                            mesh.skin(a, u, v, tint);
                            mesh.skin(b, u1, v, tint);
                            mesh.skin(c, u1, v1, tint);
                            mesh.skin(d, u, v1, tint);
                        }
                    }
                    Vec3d[] swap = previous;
                    previous = ring;
                    ring = swap;
                }
            }
        }
    }
}
