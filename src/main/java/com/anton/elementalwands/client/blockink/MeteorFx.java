package com.anton.elementalwands.client.blockink;

import static com.anton.elementalwands.client.blockfire.BlockFireKit.*;

import com.anton.elementalwands.entity.firstwizard.FirstWizardEffectEntity;
import com.anton.elementalwands.entity.firstwizard.spell.MeteorSpell;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.Vec3d;

/** A cracked knot is slung skyward. The same incandescent seams open across the falling mass. */
final class MeteorFx {
    private static final int CELLS = 5;
    private static final int PLATES = 13;
    private static final int LIFT = MeteorSpell.TIMING.release() - MeteorSpell.TIMING.aimLock();
    private static final List<Cell> SHELL = new ArrayList<>();

    private MeteorFx() {}

    /** A voxel and its proximity to a crack between two plates. Build the fracture pattern only once. */
    private record Cell(Vec3d point, double seam, int plate) {}

    static {
        for (int i = -CELLS; i < CELLS; i++) for (int j = -CELLS; j < CELLS; j++) for (int k = -CELLS; k < CELLS; k++) {
            double x = i + .5, y = j + .5, z = k + .5;
            double d = x * x + y * y + z * z;
            double outer = Math.max(Math.abs(x), Math.max(Math.abs(y), Math.abs(z)));
            if (d >= CELLS * CELLS || d + 2 * outer + 1 < CELLS * CELLS) continue;
            Vec3d point = new Vec3d(x, y, z).multiply(1.0 / CELLS), normal = point.normalize();
            double first = -1, second = -1;
            int nearest = 0;
            for (int plate = 0; plate < PLATES; plate++) {
                double dot = normal.dotProduct(sphereDir(plate, PLATES));
                if (dot > first) {
                    second = first;
                    first = dot;
                    nearest = plate;
                } else second = Math.max(second, dot);
            }
            SHELL.add(new Cell(point, first - second, nearest));
        }
    }

    static double fallHeight(double ticks, double radius) {
        double u = clamp(ticks / MeteorSpell.FALL);
        return radius + (MeteorSpell.HEIGHT - radius) * (1 - u * u);
    }

    static void ball(InkFrame f, FirstWizardEffectEntity e) {
        float delta = f.delta();
        double seed = e.getId() * 17.3, age = Math.max(0, e.stageAge(delta));
        Vec3d centre = e.auxPoint();
        switch (e.stage()) {
            case 0 -> {
                Entity owner = f.world().getEntityById(e.ownerId());
                Vec3d c = owner == null ? e.getLerpedPos(delta) : owner.getLerpedPos(delta).add(0, MeteorSpell.KNOT, 0);
                if (!f.near(c, 160)) return;
                double formed = e.formed(delta);
                double r = .2 + .74 * Math.pow(formed, .7) - .19 * smoothstep((formed - .85) / .15);
                double fire = smoothstep((formed - .32) / .57);
                knot(f, c, r, fire, e.age(delta), seed);
                FireballFx.fuel(f, f.tip(e, 2), c, r, e.age(delta), fire, seed);
            }
            case 1 -> {
                Vec3d top = centre.add(0, MeteorSpell.HEIGHT, 0);
                if (f.near(top, 200)) sling(f, e.dir(), top, age, seed);
            }
            case 2 -> {
                double u = clamp(age / MeteorSpell.FALL);
                double r = MeteorSpell.BALL_RADIUS * (.6 + .4 * smoothstep(u / .5));
                Vec3d c = centre.add(0, fallHeight(age, r), 0);
                if (!f.near(c, 200)) return;
                boulder(f, c, r, age, 0, seed);
                plume(f, c, r, age, seed);
            }
            default -> {
                if (f.near(centre, 200)) impact(f, centre, age, seed);
            }
        }
    }

    /** The knot's thirteen plates echo the full-sized meteor. Glowing cracks separate them as the tip loads. */
    private static void knot(InkFrame f, Vec3d c, double r, double fire, double age, double seed) {
        double launch = smoothstep((age - MeteorSpell.TIMING.aimLock()) / 2);
        double tilt = .31 * Math.sin(age * .19) + launch;
        Vec3d[] axes = rotate(yawAxes(age * .102), X, tilt);
        if (fire > .01) {
            cube(f.fire(), c, r * 1.08, r * .88, r * 1.08, heat(1.4 + fire * 2.6), seed, axes);
            cube(f.fire(), c, r * .96, ORANGE, seed + .8, rotate(axes, UP, .73));
        }
        for (int i = 0; i < PLATES; i++) {
            Vec3d ray = rotate(rotate(sphereDir(i, PLATES), UP, age * .102), X, tilt);
            double d = r * (.56 + .14 * fire + .052 * Math.sin(i + age * .31));
            Vec3d p = c.add(ray.multiply(d, .79 * d, d));
            double w = r * (.84 - .29 * fire + .08 * rnd(seed + i));
            Vec3d[] plate = basis(ray, i * 2.7 + age * .04);
            if (launch > .36 && i % 3 != 1) cube(f.fire(), p, w, .51 * w, w, heat(2 + launch), seed + i, plate);
            else InkKit.cube(f.ink(), p, w, w * .57, w, i % 3 == 0 ? InkKit.DEEP : InkKit.GLOSS, seed + i, plate, 1);
            if (i > 3 || fire <= .01 || launch >= 1) continue;
            double jet = r * fire * (1 - launch);
            InkKit.coolingFlame(f, p.add(ray.multiply(.16 * r)), ray.add(0, .61, 0),
                    jet * .36, jet * (.61 + .58 * rnd(seed + i)), seed + i * 3.7, 1, .62);
        }
    }

    private static Vec3d arc(Vec3d start, Vec3d end, double ticks) {
        double u = smoothstep(ticks / (LIFT * .8));
        return start.lerp(end, u).add(0, 4 * Math.sin(Math.PI * u), 0);
    }

    /** Three twisting tails follow the knot. As it crests, the crust grows out of the head and overtakes the tails. */
    private static void sling(InkFrame f, Vec3d start, Vec3d top, double age, double seed) {
        Vec3d head = arc(start, top, age);
        double open = smoothstep((age / LIFT - .39) / .61);
        if (open < .5) knot(f, head, .75 + 1.38 * smoothstep(age / 4), 1, MeteorSpell.TIMING.aimLock() + age, seed);
        if (open > .01) boulder(f, head, MeteorSpell.BALL_RADIUS * .6 * open, age - LIFT, 0, seed);
        Vec3d[] axis = basis(top.subtract(start));
        double flare = smoothstep(age / 1.6) * (1 - open);
        for (int arm = 0; arm < 3; arm++) {
            Vec3d previous = head;
            for (int i = 1; i <= 12; i++) {
                double u = i / 12., delay = age - u * (1.74 + .51 * arm);
                double angle = seed + arm * TAU / 3 + u * 3.2 - age * .29;
                Vec3d ray = axis[0].multiply(Math.cos(angle)).add(axis[2].multiply(Math.sin(angle)));
                double radius = (.37 + 1.21 * Math.sin(u * Math.PI)) * flare;
                Vec3d p = arc(start, top, delay).add(ray.multiply(radius)), path = previous.subtract(p);
                if (path.lengthSquared() > .001) {
                    double w = (.79 - .09 * arm) * (1.07 - u) * flare;
                    Vec3d at = p.lerp(previous, .5);
                    if (u < .73) cube(f.fire(), at, w, path.length() * (.99 - .37 * u), w,
                            heat(4.6 - 4.9 * u - .35 * arm), seed + i, basis(path));
                    else InkKit.cube(f.ink(), at, w, path.length() * .54, w,
                            InkKit.cool((u - .73) / .27), seed + i, basis(path), 1);
                    if (f.embers() && i % 3 == 2) {
                        Vec3d flake = at.add(ray.multiply(radius * 1.22));
                        InkKit.cube(f.ink(), flake, w * .56, i < 6 ? InkKit.GLOSS : InkKit.DEEP, seed + i,
                                tumble(seed + i, age / 20, 5));
                    }
                }
                if (delay < 0) break;
                previous = p;
            }
        }
    }

    /** A quarter turn about one of six faces. Change the grain without changing the size or shape of a voxel. */
    private static Vec3d[] grain(Vec3d[] frame, double key) {
        int choice = (int) (24 * rnd(key + .31));
        int axis = choice % 3;
        Vec3d x = frame[axis], y = frame[(axis + 1 + choice / 12) % 3];
        if (choice / 3 % 2 == 0) x = x.negate();
        if (choice / 6 % 2 == 0) y = y.negate();
        return new Vec3d[]{x, y, x.crossProduct(y)};
    }

    /** The fissures grow hottest on the leading face. Keep the crust coherent as it turns and buckles on impact. */
    private static void boulder(InkFrame f, Vec3d c, double r, double age, double crush, double seed) {
        Vec3d[] axes = yawAxes(seed + age * .019);
        double cell = r / CELLS;
        Vec3d[][] plates = new Vec3d[PLATES][];
        for (int i = 0; i < PLATES; i++) {
            Vec3d normal = rotate(sphereDir(i, PLATES), UP, -seed - age * .019);
            plates[i] = rotate(axes, normal, .19 * (rnd(seed + i * 3.1) - .5));
        }
        // Keep the ceiling solid until it reaches the eye. Open the plates at eye level as the crush starts.
        double inside = f.fire().lens ? 1 - smoothstep((c.distanceTo(f.camera()) - r) / (r * .39)) : 0;
        int i = 0;
        for (Cell voxel : SHELL) {
            Vec3d u = voxel.point();
            double key = seed + i++ * 1.31;
            double crust = smoothstep((voxel.seam() - .046) / .15);
            double rise = 1 + (.081 * rnd(seed + voxel.plate() * 3.7) + .038 * rnd(key + .15)) * crust;
            double size = cell * (1.034 + .099 * crust + .084 * rnd(key));
            Vec3d p = c.add(axes[0].multiply(u.x * r * rise)).add(axes[2].multiply(u.z * r * rise))
                    .add(0, u.y * r * (u.y > 0 ? rise : 1) * (1 - crush), 0);
            // Break the lower plates first. Their molten edges kick up as the rest folds over them.
            double fracture = clamp(crush * 1.46 - .26 * (1 + u.y) - .15 * rnd(key + 1));
            Vec3d[] orientation = grain(plates[voxel.plate()], key);
            if (fracture > 0) {
                size *= 1 - smoothstep((fracture - .06) / .82);
                if (size < .02) continue;
                double lift = fracture * (1 - fracture) * cell;
                Vec3d kick = sphereDir((int) (rnd(key + 3) * 24), 24);
                p = p.add(kick.multiply(lift * 2.2)).add(0, lift * (1 + 2 * rnd(key + 2)), 0);
                orientation = rotate(orientation, kick, 3 * fracture);
            }
            if (inside > 0) {
                double clear = 1 - smoothstep((Math.abs(p.y - f.camera().y) - .42) / 2.76);
                size *= 1 - inside * clear * .83;
            }
            double temperature = 2.71 + .64 * rnd(key + .86) - 1.17 * u.y - 2.4 * crust
                    + .44 * clamp(age / MeteorSpell.FALL) + 2.4 * fracture;
            if (crust > .83 && u.y > -.78 && fracture < .24) {
                if (u.y > .17 || rnd(key + .1) < .24) {
                    InkKit.cube(f.ink(), p, size, rnd(key) < .72 ? InkKit.GLOSS : InkKit.DEEP, key, orientation);
                } else cube(f.fire(), p, size, CHAR, key, orientation);
            } else cube(f.fire(), p, size, heat(temperature), key, orientation);
        }
    }

    /** Uneven columns peel back from broken plates. The fall bends them out, then draws the ink into the wake. */
    private static void plume(InkFrame f, Vec3d c, double r, double age, double seed) {
        double fall = clamp(age / MeteorSpell.FALL);
        double light = smoothstep(age / 6) * (1 - smoothstep((age - MeteorSpell.FALL) / 5));
        if (light < .01) return;
        for (int i = 0; i < 11; i++) {
            double key = seed + i * 7.3;
            // Preserve three long trails around the crown even when individual plates happen to be cold.
            double strength = i % 4 == 0 ? .86 + .14 * rnd(key + .29) : .18 + .68 * rnd(key + .29);
            double length = (.98 + .82 * strength + fall * (.74 + .72 * strength)) * (.54 + .46 * light);
            double curl = .56 * (rnd(key + .4) - .5);
            double root = seed + (i + .68 * rnd(key)) * TAU / 11 + age * .019;
            double duration = 12 + 8 * rnd(key + .88);
            double spread = .16 + .21 * rnd(key + .1);
            int count = 8 + (int) (strength * 5);
            for (int j = 0; j < count; j++) {
                double u = fract(age / duration + (j + .46 * rnd(key + j)) / count + rnd(key));
                double arc = Math.sin(Math.PI * u), slope = Math.PI * Math.cos(Math.PI * u);
                double a = root - .019 * u * duration + curl * arc;
                double d = .83 + spread * arc - .14 * u;
                Vec3d radial = new Vec3d(Math.cos(a), 0, Math.sin(a));
                Vec3d path = radial.multiply(spread * slope - .14)
                        .add(radial.crossProduct(UP).multiply(d * (curl * slope - .019 * duration))).add(0, length, 0);
                Vec3d p = c.add(radial.multiply(d * r)).add(0, r * (length * u - .34), 0);
                double w = r * light * (.12 + .16 * strength + .067 * rnd(key + j))
                        * Math.pow(1 - u, .82) * smoothstep(u / .1);
                double height = Math.min(w * 2.22, r * light * path.length() * (1.27 - .34 * u) / count);
                Vec3d[] flow = basis(path, key + 1.17 * u + .37 * Math.sin(j));
                double cool = .55 + .14 * strength;
                if (u < cool) cube(f.fire(), p, w, height, w, heat(3.66 - 4.1 * u), key + j, flow);
                else InkKit.cube(f.ink(), p, w, height, w, InkKit.cool((u - cool) / (1 - cool)), key + j, flow, 1);
                if (f.embers() && j % 3 == 0) {
                    Vec3d chip = p.add(radial.multiply(r * arc * (.19 + .14 * rnd(key + j))));
                    CopyFx.bead(f, chip, path, w * arc * .23, SkyMesh.TAR, u > cool ? SkyMesh.RIM : 0xff7520);
                }
            }
        }
    }

    /** After impact keep the blast in the periphery. Pointing the camera through a new shower
     * of debris should still reveal the copy and the last pulses of an overlapping Gravity Well. */
    static double debrisScale(Vec3d look, Vec3d toPiece) {
        double d = toPiece.length();
        if (d >= 9) return 1;
        if (d <= .2) return 0;
        double onAxis = smoothstep((toPiece.dotProduct(look) / d - .90) / .082);
        double open = 1 - .89 * onAxis * (1 - smoothstep((d - 5) / 4));
        return open * smoothstep((d - .2) / .95) * (.26 + .74 * smoothstep((d - 1.2) / 3.8));
    }

    /** Flatten for only a few ticks, then open the centre so players can see the smaller lingering fire. */
    private static void impact(InkFrame f, Vec3d c, double age, double seed) {
        if (age < 6) {
            double crush = smoothstep(age / 6), r = MeteorSpell.BALL_RADIUS;
            Vec3d at = c.add(0, r * (1 - crush), 0);
            boulder(f, at, r, MeteorSpell.FALL + age, crush, seed);
            if (age < 5) plume(f, at, r, MeteorSpell.FALL + age, seed);
        }
        // The hot front races out in low, curling tongues. Leave gaps and die away before the inner disc arms.
        if (age < 10) for (int i = 0; i < 19; i++) {
            double key = seed + i * 3.3;
            double a = seed + TAU * (i + .71 * rnd(key)) / 19;
            double reach = MeteorSpell.RADIUS * (i % 4 == 0 ? .97 : .61 + .33 * rnd(key + 2));
            double spin = .58 * (rnd(key + .22) - .34);
            double duration = 5.7 + 2.1 * rnd(key + .61);
            for (int stroke = 0; stroke < 4; stroke++) {
                double t = age - .62 * stroke, k = clamp(t / duration);
                if (k <= 0 || k >= 1) continue;
                double d = reach * (1 - (1 - k) * (1 - k));
                double angle = a + spin * k;
                Vec3d ray = new Vec3d(Math.cos(angle), 0, Math.sin(angle));
                double arc = Math.sin(k * Math.PI);
                double lift = .31 + 1.24 * rnd(key + 1);
                Vec3d p = c.add(ray.multiply(d)).add(0, .14 + lift * arc, 0);
                Vec3d path = ray.multiply(2 * reach * (1 - k)).add(ray.crossProduct(UP).multiply(spin * d))
                        .add(0, lift * Math.PI * Math.cos(k * Math.PI), 0);
                double w = (.62 + .41 * rnd(key)) * (1 - .18 * stroke) * Math.sqrt(arc);
                if (f.fire().lens) w *= debrisScale(f.look(), p.subtract(f.camera()));
                if (w < .018) continue;
                if (k < .71) cube(f.fire(), p, w, w * 1.68, w, heat(4.7 - k * 5 - .28 * stroke),
                        key, basis(path, key + k));
                else CopyFx.bead(f, p, path, w * .41, SkyMesh.TAR, SkyMesh.AMETHYST);
            }
        }
        // Shards of the crust sail out in arcs, trailing progressively smaller pieces of molten ink.
        int pieces = f.embers() ? 26 : 14;
        for (int i = 0; i < pieces; i++) {
            double key = seed + i * 5.1;
            double life = 16 + 12 * rnd(key), launch = .25 + 2 * rnd(key + 1);
            double a = i * TAU / pieces + seed;
            Vec3d outward = new Vec3d(Math.cos(a), 0, Math.sin(a));
            for (int tail = 0; tail < 3; tail++) {
                double k = (age - launch - 1.5 * tail) / life;
                if (k <= 0 || k >= 1) continue;
                double d = 1 + (MeteorSpell.RADIUS - 1.4) * k * (2 - k) * (.52 + .48 * rnd(key + 2));
                double h = .03 * life * life * k * (1 - k);
                Vec3d p = c.add(outward.multiply(d)).add(0, h, 0);
                double size = (.64 + .61 * rnd(key + 3)) * (1 - .33 * tail) * (1 - k * k) * smoothstep(k * 8);
                if (f.fire().lens) size *= debrisScale(f.look(), p.subtract(f.camera()));
                if (size < .018) continue;
                Vec3d[] axes = tumble(key, age / 20, 4);
                if (k < .44 && (tail > 0 || i % 3 == 0)) cube(f.fire(), p, size, heat(3 - k * 5 + tail * .56), key, axes);
                else InkKit.cube(f.ink(), p, size, InkKit.cool(k), key, axes);
            }
        }
    }

    /** The inner shower burns brighter. The last second accelerates all the cinders, including those at the rim. */
    static void fallout(InkFrame f, FirstWizardEffectEntity e) {
        Vec3d centre = e.getLerpedPos(f.delta());
        if (!f.near(centre, 128)) return;
        double age = e.age(f.delta()), k = e.formed(f.delta()), seed = e.getId() * 3.7;
        double finalDrop = Math.max(0, age - e.form() + 20);
        double burn = smoothstep(finalDrop / 7);
        double size = (.16 + .056 * k + .067 * burn) * smoothstep((age + 1) / 4);
        for (int i = 0; i < 44; i++) {
            boolean inner = i >= 24;
            double key = seed + 6.3 * i;
            double cycle = age / 22 + finalDrop * finalDrop / 600 + i * .618 + .13 * rnd(key);
            double u = fract(cycle), fall = clamp(u / .77), skip = clamp((u - .77) / .23);
            double angle = seed + TAU * (i + .74 * rnd(key + Math.floor(cycle))) / (inner ? 20 : 24)
                    - .16 * fall - .07 * skip;
            double radius = inner ? MeteorSpell.INNER * Math.sqrt((i - 23.) / 20)
                    : e.size() * (i % 3 == 0 ? .74 : .983);
            double d = radius * (.87 + .13 * fall) - .18 * skip;
            double y = .12 + 5.64 * (1 - fall) * (1 + .21 * fall) + skip * (1 - skip) * 1.28;
            Vec3d ray = new Vec3d(Math.cos(angle), 0, Math.sin(angle));
            Vec3d at = centre.add(ray.multiply(d)).add(0, y, 0);
            Vec3d tangent = UP.crossProduct(ray);
            double w = size * smoothstep(u * 5) * (1 - skip * skip) * (.74 + .34 * rnd(key + .6));
            if (f.fire().lens) w *= smoothstep((at.distanceTo(f.camera()) - .61) / 1.52);
            if (w < .01) continue;
            if (skip > 0) {
                // A cinder skips along the floor and comes apart, leaving no ground mark.
                cube(f.fire(), at, w, heat((inner ? 4 : 3) - skip * 2.6), key, tumble(key, age / 20, 5));
                Vec3d flake = at.subtract(tangent.multiply(skip * .61)).add(0, skip * .18, 0);
                CopyFx.bead(f, flake, tangent.negate(), w * .41, SkyMesh.INK, SkyMesh.AMETHYST);
                continue;
            }
            Vec3d path = ray.multiply(.13 * radius).add(tangent.multiply(.16 * d)).add(0, -5.64 * (.79 + .42 * fall), 0).normalize();
            double length = (1.14 + .59 * burn + .68 * fall) * w;
            cube(f.fire(), at, w, w * 1.15, w * .83, inner ? CORE : YELLOW, key, tumble(key, age / 20, 4));
            Vec3d tail = at.subtract(path.multiply(.57 * length));
            CopyFx.bead(f, tail, path, w * .4, 0xff5c14, 0xffcf40);
            if (f.embers()) {
                Vec3d flake = tail.subtract(path.multiply(.84 * length)).add(tangent.multiply(w * Math.sin(key + u * 5)));
                CopyFx.bead(f, flake, path, w * .25, SkyMesh.INK, SkyMesh.AMETHYST);
            }
        }
    }
}
