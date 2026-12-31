package com.anton.elementalwands.client.blockink;

import static com.anton.elementalwands.client.blockfire.BlockFireKit.*;

import com.anton.elementalwands.entity.firstwizard.FirstWizardEffectEntity;
import com.anton.elementalwands.entity.firstwizard.spell.FaultlineSpell;
import com.anton.elementalwands.entity.firstwizard.spell.StoneWallSpell;
import com.anton.elementalwands.registry.ModSpellBlocks;
import net.minecraft.entity.Entity;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

/** A lintel above the caster splits into the future wall. Faultline cracks the stone ahead of its wave. */
final class StoneFx {
    private StoneFx() {}

    public static final Identifier ATLAS = Identifier.of("elementalwands", "textures/misc/first_wizard_stone.png");
    /** Atlas rows (see build_stone.py). */
    static final int WALL = 0, VEINED = 1, SPIKE = 2, SPIKE_INK = 3, STAINED = 4, DUST = 5, CRACK = 6, COOLING = 7;
    /** Stone is lit by the world, but never quite lost at midnight. */
    private static final double GLOW = .45;

    /** A cube of stone cooling into ink: k 0 is the given stone row, then veined, violet grey, and the ink's purples to black. */
    static void cooling(InkFrame f, Vec3d p, double sx, double sy, double sz, int stone, double k, double seed, Vec3d[] axes) {
        if (k < .25) f.stone().box(p, sx * .5, sy * .5, sz * .5, axes, stone, 0, GLOW, 1);
        else if (k < .45) f.stone().box(p, sx * .5, sy * .5, sz * .5, axes, stone == WALL || stone == VEINED ? VEINED : SPIKE_INK, 0, GLOW, 1);
        else if (k < .6) f.stone().box(p, sx * .5, sy * .5, sz * .5, axes, COOLING, 0, .8, 1);
        else InkKit.cube(f.ink(), p, sx, sy, sz, InkKit.cool(.25 + (k - .6) / .4 * .75), seed, axes, 1);
    }

    // ── Stone Wall ───────────────────────────────────────────────────────────

    static final double SHOVE = 11;
    private static final double COURSE = .68;

    /** Underside of the keystone and the two end piers. The three arm tips and stones share this lift. */
    static Vec3d wallGrip(Vec3d feet, Vec3d rail, int arm, double age) {
        return lintel(feet, rail, (1 - arm) * 2, age);
    }

    private static Vec3d lintel(Vec3d feet, Vec3d rail, int part, double age) {
        double lift = smoothstep((age - .4 * Math.abs(part)) / 7);
        double push = smoothstep((age - 8) / (SHOVE - 8));
        double arch = .23 * (1 - .5 * Math.abs(part));
        return feet.add(rail.multiply(part * COURSE * (.66 + .34 * lift)))
                .add(rail.crossProduct(UP).multiply(.32 - .52 * lift + 1.45 * push))
                .add(0, 1.95 + 1.27 * lift + .33 * push + arch, 0);
    }

    /** The capstones fan out high over players' heads, brake, then sink into the first real row. */
    private static void send(InkFrame f, Vec3d feet, Vec3d c, Vec3d[] axes, double reach, double age, double seed) {
        Vec3d rail = axes[0];
        double release = StoneWallSpell.TIMING.release();
        double settle = smoothstep((age - release + 2) / 2);
        for (int part = -2; part <= 2; part++) {
            int flank = Math.abs(part);
            double size = smoothstep((age - .45 * flank) / 6.6);
            if (size < .01) continue;
            double flight = smoothstep((age - SHOVE) / (5.8 + .36 * flank));
            double arc = Math.sin(Math.PI * flight);
            Vec3d origin = lintel(feet, rail, part, age);
            Vec3d end = c.add(rail.multiply(part * reach * .5)).add(0, 1.25 - .76 * settle, 0);
            Vec3d at = origin.lerp(end, flight).add(0, (1.65 + flank * .32) * arc, 0);
            Vec3d[] ax = rotate(axes, axes[2], -part * (.24 * arc + .12 * (1 - size)));
            double h = (part == 0 ? .85 : flank == 2 ? 1.12 : .65) * size;
            double width = (COURSE - .015) * size;
            Vec3d mid = at.add(ax[1].multiply(h * .5));
            cooling(f, mid, width, h, .57 * size, VEINED, .8 * (1 - size), seed + part, ax);
            if (flank != 1) {
                cooling(f, at.add(ax[1].multiply(h * .88)), width * 1.23, .24 * h, .73 * size,
                        SPIKE_INK, .7 * (1 - size), seed + part + 7, ax);
                InkKit.cube(f.ink(), at.add(ax[1].multiply(h * .06)), width * 1.04, .14 * h, .62 * size,
                        InkKit.GLOSS, seed + part + 12, ax, 1);
            }
            if (!f.embers() || arc < .02) continue;
            for (int trail = 1; trail <= 3; trail++) {
                double back = Math.max(0, flight - .033 * trail);
                Vec3d p = origin.lerp(end, back).add(0, (1.65 + flank * .32) * Math.sin(Math.PI * back), 0);
                double s = (.21 - .045 * trail) * arc;
                InkKit.cube(f.ink(), p, s, trail == 1 ? InkKit.GLOSS : InkKit.INK, seed + part + trail, ax);
            }
        }
        // As the lintel approaches, buried fragments stir and turn upright where the wall will rise.
        int stones = (int) Math.ceil(reach);
        for (int i = 0; i < stones; i++) {
            double k = seed + i * 4.3;
            double u = (i + .17 + rnd(k) * .66) * 2 / stones - 1;
            double rise = smoothstep((age - SHOVE - Math.abs(u) * 2 - rnd(k + 1)) / 3.7);
            if (rise <= .01) continue;
            double h = (.15 + .25 * rnd(k + 2)) * rise * (1 + .83 * settle);
            Vec3d p = c.add(rail.multiply(reach * u)).add(axes[2].multiply(.63 * (rnd(k + 3) - .5)));
            Vec3d[] ax = rotate(axes, axes[2], (1 - settle) * (rnd(k + 4) - .5) * 1.45);
            cooling(f, p.add(0, h * .4, 0), .51 * rise, h, .42 * rise, STAINED, 0, k, ax);
        }
    }

    /** {@link StoneWallSpell#KIND}: stage 0 the airborne lintel, 1 standing, 2 crumbling. Its position is the line's middle; dir is half the line. */
    static void wall(InkFrame f, FirstWizardEffectEntity e) {
        float delta = f.delta();
        Vec3d c = e.getLerpedPos(delta);
        if (!f.near(c, 160)) return;
        Vec3d half = e.dir();
        double reach = half.horizontalLength();
        if (reach < .5) return;
        Vec3d along = new Vec3d(half.x / reach, 0, half.z / reach), across = new Vec3d(-along.z, 0, along.x);
        double seed = e.getId() * 9.1;
        Vec3d[] axes = {along, UP, across};
        switch (e.stage()) {
            case 0 -> {
                Entity owner = f.world().getEntityById(e.ownerId());
                if (owner != null) send(f, owner.getLerpedPos(delta), c, axes, reach, e.age(delta), seed);
            }
            case 1 -> {
                double age = e.stageAge(delta) / 20;
                // It bursts up: chips of stone and ink thrown off both faces as the rows rise.
                if (age < 1.6) for (int side = -1; side <= 1; side += 2) {
                    int count = (int) Math.ceil(reach / 1.5);
                    Vec3d out = across.multiply(side);
                    for (int i = 0; i < count; i++) {
                        double u = ((i + .5) / count * 2 - 1) * reach * .92;
                        Vec3d base = c.add(along.multiply(u)).add(out.multiply(StoneWallSpell.HALF_THICK + .17));
                        double k = seed + i * 13 + side * 101;
                        chips(f, base, out, age, k, 2.58);
                        if (f.embers()) {
                            // One loose stone rides up with the crest, overshoots and lands as ink.
                            double up = 8 + 2 * rnd(k), fly = up / 7, s = .13 + .18 * rnd(k + 7);
                            Vec3d p = base.add(out.multiply(.74 * Math.min(age, fly)));
                            if (age < fly) {
                                double y = up * age - 7 * age * age;
                                cooling(f, p.add(0, y + s, 0), s, s * 1.4, s, VEINED, age / fly, k, tumble(k, age, 5));
                            } else InkKit.drip(f, p, c.y, age - fly, 1.6 - fly, s, k);
                        }
                    }
                }
                if (f.embers() && age > .2) seeps(f, c, along, across, reach, age - .2, seed);
            }
            default -> {
                double age = e.stageAge(delta) / 20, every = StoneWallSpell.CRUMBLE_EVERY / 20.0;
                // Each row falls as it goes, top first, its stone cooling into ink on the way down, and splats.
                for (int row = 0; row < StoneWallSpell.HEIGHT; row++) {
                    double fell = age - row * every;
                    if (fell < 0) continue;
                    double y = StoneWallSpell.HEIGHT - 1 - row + .5;
                    int count = (int) Math.ceil(reach * 2);
                    for (int i = 0; i < count; i++) for (int side = -1; side <= 1; side += 2) {
                        double k = seed + row * 311 + i * 7.3 + side * 3.1;
                        double u = ((i + .5) / count * 2 - 1) * reach;
                        Vec3d start = c.add(along.multiply(u)).add(across.multiply(side * .5)).add(0, y, 0);
                        rubble(f, start, c.y, fell, across.multiply(side), k, axes);
                    }
                }
            }
        }
    }

    /** Find the outer block face so the ink hugs stepped diagonal walls, too. Never paint a gap or a player block. */
    private static void seeps(InkFrame f, Vec3d c, Vec3d rail, Vec3d across, double reach, double age, double seed) {
        Vec3d axis = Math.abs(across.x) > Math.abs(across.z) ? X : Z;
        int count = (int) Math.ceil(reach);
        for (int i = 0; i < count; i++) {
            double k = seed + 3.7 * i, cycle = (age - rnd(k) * .8) / (1.4 + rnd(k + 1) * .8);
            if (cycle <= 0) continue;
            double life = fract(cycle), slide = life * (.45 + .55 * life);
            double h = (.22 + .47 * life) * Math.sin(life * Math.PI);
            double y = StoneWallSpell.HEIGHT * (1 - slide);
            Vec3d normal = i % 2 == 0 ? axis : axis.multiply(-1);
            double u = (rnd(k + Math.floor(cycle) * 7 + 2) * 2 - 1) * reach * .94;
            BlockPos pos = BlockPos.ofFloored(c.add(rail.multiply(u)).add(0, y, 0));
            int dx = (int) normal.x, dz = (int) normal.z;
            for (int j = 2; j >= 0; j--) {
                BlockPos here = pos.add(dx * j, 0, dz * j);
                if (!f.world().getBlockState(here).isOf(ModSpellBlocks.FIRST_WIZARD_WALL)) continue;
                if (!f.world().getBlockState(here.add(dx, 0, dz)).isAir()) break;
                Vec3d at = here.toCenterPos().add(normal.multiply(.51));
                at = new Vec3d(at.x, c.y + y, at.z);
                Vec3d[] ax = {UP.crossProduct(normal), UP, normal};
                InkKit.cube(f.ink(), at, .1, h, .045, InkKit.GLOSS, k, ax, 1);
                InkKit.cube(f.ink(), at.add(0, -.4 * h, 0), .17, .41 * h, .078, InkKit.INK, k + 1, ax, 1);
                break;
            }
        }
    }

    /** Chips of stone thrown off a face as the wall rises, falling and cooling. age seconds. */
    private static void chips(InkFrame f, Vec3d base, Vec3d out, double age, double seed, double span) {
        Vec3d tangent = UP.crossProduct(out);
        for (int i = 0; i < (f.embers() ? 3 : 1); i++) {
            double k = seed + i * 2.7, elapsed = age - i * .035 * rnd(k + 4);
            if (elapsed < 0) continue;
            double up = 3.4 + 3.5 * rnd(k), fly = up / 7;
            Vec3d start = base.add(tangent.multiply((rnd(k + 5) - .5) * span));
            Vec3d dir = out.multiply(1.5 + 2 * rnd(k + 1)).add(tangent.multiply((rnd(k + 2) - .5) * 1.75));
            double s = .13 + .25 * rnd(k + 3);
            if (elapsed < fly) {
                Vec3d p = start.add(dir.multiply(elapsed)).add(0, .15 + up * elapsed - 7 * elapsed * elapsed, 0);
                cooling(f, p, s, s * 1.31, s * .83, SPIKE, elapsed / fly * .7, k, tumble(k, elapsed, 6));
            } else InkKit.drip(f, start.add(dir.multiply(fly)).add(0, s, 0), base.y, elapsed - fly + .001, .7, s, k);
        }
        // A brief flake shears off the foot, low and almost parallel to the wall.
        if (age < .34 && f.embers()) {
            double s = (.12 + .16 * rnd(seed + .31)) * (1 - age / .34);
            Vec3d p = base.add(out.multiply(.16 + age * 2.1)).add(0, .11 + age * 1.9, 0);
            Vec3d[] ax = rotate(new Vec3d[]{tangent, UP, out}, out, .28 + age * 2 + seed);
            f.stone().box(p, s, s * .32, s * .63, ax, SPIKE, 0, .82, 1);
        }
    }

    /** One block's worth of the wall falling from start: stone cooling into ink, then a splat on the floor. fell seconds. */
    private static void rubble(InkFrame f, Vec3d start, double floor, double fell, Vec3d out, double seed, Vec3d[] axes) {
        double up = .1 + 1.8 * rnd(seed + 3);
        double drop = start.y - floor - .2, fall = (up + Math.sqrt(up * up + 28 * drop)) / 14;
        double spread = 1.1 + 1.4 * rnd(seed);
        Vec3d drift = out.multiply(spread).add(axes[0].multiply((rnd(seed + 2) - .5) * .7));
        if (fell < fall) {
            double k = fell / fall;
            Vec3d p = start.add(drift.multiply(fell)).add(0, up * fell - 7 * fell * fell, 0);
            double s = (.87 + .13 * rnd(seed + 1)) * (1 - .57 * k);
            Vec3d spin = axes[0].multiply(rnd(seed + 6) - .5).add(out.multiply(.4))
                    .add(0, (rnd(seed + 5) - .5) * .58, 0).normalize();
            double turn = (rnd(seed + 7) < .5 ? -1 : 1) * (2.4 + 5.7 * rnd(seed + 4));
            Vec3d[] ax = rotate(axes, spin, fell * turn);
            double h = s * (1 - .35 * k);
            // At separation the stone still has the block's own light. Ink lights it from within as it falls.
            if (k < .45) f.stone().box(p, s * .5, h * .5, s * .5, ax, VEINED, 0, GLOW * smoothstep(k / .45), 1);
            else cooling(f, p, s, h, s, VEINED, k, seed, ax);
        } else {
            Vec3d at = start.add(drift.multiply(fall));
            InkKit.drip(f, new Vec3d(at.x, floor + .2, at.z), floor, fell - fall, .68, .4, seed);
        }
    }

    // ── Faultline ────────────────────────────────────────────────────────────

    private static double drive(double age) {
        return smoothstep((age - FaultlineSpell.TIMING.release() + 4) / 4);
    }

    /** The tentacle presses the top of a downward tooth. Catch, punch on the lock, draw high and stamp. */
    static Vec3d toothGrip(Vec3d feet, Vec3d forward, int arm, double age) {
        int side = 1 - arm;
        double lock = FaultlineSpell.TIMING.aimLock(), release = FaultlineSpell.TIMING.release();
        double lift = smoothstep(age / lock), catchBeat = Math.sin(Math.PI * clamp((age - lock + 1) / 4));
        double draw = smoothstep((age - lock - 4 - .6 * Math.abs(side)) / (release - lock - 8));
        double slam = drive(age);
        double flare = lift * (1 - draw);
        double high = .8 + 2.1 * lift - .29 * catchBeat + 1.15 * draw;
        if (arm == 1) high += .44 * lift + .85 * flare;
        double reach = .45 + .55 * lift + .3 * catchBeat - .35 * draw + .96 * slam;
        Vec3d flank = UP.crossProduct(forward).multiply(side * (1.22 + .58 * flare + .38 * draw - .28 * slam));
        return feet.add(flank).add(forward.multiply(reach + (arm == 1 ? .65 : 0))).add(0, lerp(high, 1.28, slam), 0);
    }

    private static void charge(InkFrame f, Vec3d feet, Vec3d forward, double age, double snap, double seed) {
        double lock = FaultlineSpell.TIMING.aimLock(), release = FaultlineSpell.TIMING.release();
        double lift = smoothstep(age / lock), slam = drive(age);
        double sink = smoothstep((age - release) / 2.5);
        if (lift < .01 || sink >= 1) return;
        Vec3d side = UP.crossProduct(forward);
        for (int arm = 0; arm < 3; arm++) {
            double k = seed + arm * 7.7;
            Vec3d grip = toothGrip(feet, forward, arm, age).add(0, -1.32 * sink, 0);
            Vec3d[] ax = {side, UP, forward};
            ax = rotate(ax, side, -.87 + .48 * lift + .24 * slam);
            ax = rotate(ax, forward, (1 - arm) * (.37 - .29 * lift + .12 * snap));
            double scale = lift * (arm == 1 ? 1.12 : 1);
            // Wide, ink-dipped shoulders above three narrowing steps. Keep the brighter edge on the lock beat.
            for (int step = 0; step < 4; step++) {
                double h = .36 * scale;
                double w = (.74 - .17 * step) * scale;
                Vec3d at = grip.subtract(ax[1].multiply((step + .5) * h));
                int row = snap > .34 && step > 0 ? DUST : step == 0 ? SPIKE_INK : step == 3 ? STAINED : SPIKE;
                cooling(f, at, w, h + .009, w * .9, row, .8 * (1 - lift) + sink, k + step, ax);
            }
            if (!f.embers()) continue;
            // Chips are pulled into each grip and kicked free again on the drum.
            for (int i = 0; i < 3; i++) {
                double t = k + i * 2.7, burst = snap + 1 - lift;
                double a = t + age * .17, radius = (.33 + .48 * burst) * scale;
                Vec3d p = grip.add(ax[0].multiply(radius * Math.cos(a))).add(ax[2].multiply(radius * Math.sin(a)))
                        .subtract(ax[1].multiply((.25 + i * .24) * scale));
                double s = (.075 + .07 * burst) * scale * (1 - slam);
                if (s > .01) cooling(f, p, s, s * 1.45, s, snap > .1 ? DUST : SPIKE_INK, 0, t, tumble(t, age / 20, 5));
            }
        }
    }

    /** {@link FaultlineSpell#KIND}: tracking, locked, then erupting. Dir runs to the far end of the wave. */
    static void faultline(InkFrame f, FirstWizardEffectEntity e) {
        float delta = f.delta();
        Vec3d o = e.getLerpedPos(delta);
        if (!f.near(o, 170)) return;
        Vec3d whole = e.dir();
        double length = whole.horizontalLength();
        if (length < 1) return;
        Vec3d dir = new Vec3d(whole.x / length, 0, whole.z / length), across = new Vec3d(-dir.z, 0, dir.x);
        double seed = e.getId() * 6.3;
        double[] ends = e.faultlineLanes().decode(length);
        boolean locked = e.stage() >= FaultlineSpell.LOCKED, released = e.stage() == FaultlineSpell.RELEASED;
        double age = e.stageAge(delta), front = released ? Math.min(length, (age + 1) * FaultlineSpell.SPEED) : 0;
        double load = locked ? clamp((e.age(delta) - FaultlineSpell.TIMING.aimLock())
                / (FaultlineSpell.TIMING.release() - FaultlineSpell.TIMING.aimLock())) : 0;
        double snap = locked && !released ? 1 - smoothstep(age / 4) : 0;
        if (front < length) cracks(f, o, dir, across, ends, seed, front, locked, load, snap);
        charge(f, o, dir, e.age(delta), snap, seed);
        if (!released) return;
        for (int lane = 0; lane < FaultlineSpell.LANES; lane++) {
            double end = ends[lane];
            if ((lane & 1) == 0) {
                double dye = seed + lane * 3.9;
                double from = Math.max(1, (age - 12 - rnd(dye) * 5) * FaultlineSpell.SPEED);
                double to = Math.min(end, (age - 4.5) * FaultlineSpell.SPEED);
                Vec3d at = o.subtract(f.camera());
                if (to - from > .08 && (!f.ink().lens || Math.abs(at.y) > .2))
                    f.surfaces().add(new Scar(at, dir, across, lane, from, to, dye));
            }
            // A spike every block and a half, staggered lane to lane. The three plunging chisels fill the first row.
            for (double row = 2 + (lane % 2) * .75; row <= Math.min(front, end) + .32; row += 1.5) {
                double k = seed + lane * 37.1 + row * 5.3;
                double a = row + (rnd(k + 17) - .5) * .64;
                if (a > Math.min(front, end)) continue;
                double since = age + 1 - a / FaultlineSpell.SPEED;
                if (since >= 11.5) continue;
                Vec3d p = FaultlineSpell.lanePoint(o, dir, lane, a);
                double gap = FaultlineSpell.half(a) * 2 / (FaultlineSpell.LANES - 1);
                spike(f, p, dir, since, k, lane, gap, Math.min(end, front) - a);
            }
            // A lane stopped short bursts against what stopped it.
            if (end < length - .6 && front >= end) {
                double since = age + 1 - end / FaultlineSpell.SPEED;
                if (since < 12) chips(f, FaultlineSpell.lanePoint(o, dir, lane, end), dir.multiply(-1), since / 20, seed + lane * 19, .17);
            }
        }
    }

    /** Long torn brushstrokes of the pour stay behind the teeth, thinning to points as the stone sinks. */
    private record Scar(Vec3d origin, Vec3d dir, Vec3d across, int lane, double from, double to, double seed)
            implements InkFrame.Surface {
        @Override public void emit(SkyMesh m) {
            int segments = (int) Math.ceil((to - from) * 1.6);
            double side = FaultlineSpell.laneSide(lane);
            double strength = Math.min(1, (to - from) / 4);
            Vec3d left = null, right = null;
            for (int i = 0; i <= segments; i++) {
                double u = i / (double) segments, a = lerp(from, to, u);
                double wave = noise(seed + a * 1.62);
                double width = Math.min(.76, FaultlineSpell.half(a) * .186) * strength * (.46 + .54 * wave)
                        * Math.sqrt(u) * (1 - smoothstep((u - .87) / .13));
                double off = (noise(seed + a * .53) - .5) * .37 - side * width * .85;
                Vec3d centre = FaultlineSpell.lanePoint(origin, dir, lane, a).add(across.multiply(off)).add(0, .025, 0);
                Vec3d edgeA = centre.subtract(across.multiply(width)), edgeB = centre.add(across.multiply(width));
                if (i > 0) {
                    int tint = SkyMesh.mix(0x8974a5, 0xffffff, .31 + .5 * wave);
                    double prev = (i - 1.) / segments;
                    m.skin(left, prev, .08, tint);
                    m.skin(right, prev, .92, tint);
                    m.skin(edgeB, u, .92, tint);
                    m.skin(edgeA, u, .08, tint);
                }
                left = edgeA;
                right = edgeB;
            }
        }
    }

    /** Broken seams outline the running lanes, including gaps left by cover. On the lock the centre splits open
     * and chips jump out of the cuts. They rise again just before the teeth hit. Kept on reduced particles. */
    private static void cracks(InkFrame f, Vec3d o, Vec3d dir, Vec3d across, double[] ends, double seed,
                               double front, boolean locked, double load, double snap) {
        double lift = snap + smoothstep((load - .6) / .4);
        // Whole lanes carry the outside edges, centre cue and short branches. Between two lanes, outline
        // only the run where one has stopped. The server chooses the nearest lane to a player's centre.
        for (int line = 0; line < 2 * ends.length - 1; line++) {
            int lane = line / 2;
            boolean split = (line & 1) != 0;
            boolean edge = split || lane == 0 || lane == ends.length - 1;
            boolean branch = !edge && lane != ends.length / 2;
            if (!edge && !locked) continue;
            double path = line * .5;
            double start = split ? Math.min(ends[lane], ends[lane + 1]) : .2;
            double end = split ? Math.max(ends[lane], ends[lane + 1]) : ends[lane];
            if (branch) end = Math.min(end, Math.min(ends[lane - 1], ends[lane + 1]));
            if (end <= front || end - start < .01) continue;
            Vec3d next = FaultlineSpell.lanePoint(o, dir, path, start);
            // Even a single half-block difference between neighbours needs a short border.
            double last = split ? end + .69 : end;
            for (double a = split ? start + .7 : .9; a <= last; a += 1.4) {
                double k = seed + path * 47.1 + a * 9.3;
                Vec3d prev = next;
                next = FaultlineSpell.lanePoint(o, dir, path, Math.min(a + .7, end))
                        .add(across.multiply((rnd(k + 1) - .5) * (split ? .08 : .34)));
                if (a < front || branch && rnd(k) < .87) continue;
                // Join the two-pixel mouths of successive cuts. Short offshoots split away from the main paths.
                Vec3d at = prev.lerp(next, .5);
                double yaw = Math.atan2(next.z - prev.z, next.x - prev.x);
                Vec3d[] axes = yawAxes(yaw + (branch ? (rnd(k + 2) - .5) * 2 : 0));
                double width = (branch || split ? .45 : .63) * (locked ? 1 + lift * .24 : .66);
                f.stone().floorCutout(at.add(0, .012 + rnd(k + 3) * .012, 0), prev.distanceTo(next) * .52,
                        width, axes, CRACK, (int) (rnd(k + .5) * 4), locked ? 1 : GLOW);
                if (!locked || rnd(k + 4) < (edge ? .28 : .75)) continue;
                double size = .037 + rnd(k + 5) * .061;
                double yawKick = (rnd(k + 7) - .5) * 1.48;
                Vec3d[] chip = rotate(rotate(axes, UP, yawKick), across, .4 + lift * 1.04 + yawKick * .32);
                Vec3d stone = at.add(0, size + lift * (.12 + .32 * rnd(k + 6)), 0);
                f.stone().box(stone, size, size * .46, size * .67, chip, SPIKE_INK, 0, .84, 1);
                Vec3d up = chip[0].y > 0 ? chip[0] : chip[0].multiply(-1);
                f.stone().box(stone.add(up.multiply(size * 1.55)), size * .64, size * .24, size * .35,
                        chip, lift > .77 ? DUST : SPIKE, 0, .96, 1);
            }
        }
    }

    /** A raked tooth on the front of the wave. The point stays behind both the front and the end of its lane. */
    private static void spike(InkFrame f, Vec3d p, Vec3d dir, double since, double seed, int lane, double gap, double clear) {
        if (since < 0) return;
        Vec3d side = UP.crossProduct(dir);
        Vec3d[] axes = {side, UP, dir};
        double rise = 1 - Math.pow(1 - clamp(since / 1.65), 3);
        double sink = smoothstep((since - 3.5 - rnd(seed + 4) * 2.5) / 5.5);
        double width = Math.min(1.2, gap * .84 + .16) * (.79 + .21 * rnd(seed + 9));
        // Tall and short teeth interleave. Give their bases room without filling the wave with a solid slab.
        double height = FaultlineSpell.REACH_UP * rise * (1 - sink) * (1 - .23 * rnd(seed) - .15 * (lane % 2));
        if (height < .035) return;
        double angle = (.11 + .42 * rnd(seed + 1)) * rise;
        double bank = (.5 - rnd(seed + 6)) * Math.min(.36, gap * .32);
        if (lane == 0 || lane == FaultlineSpell.LANES - 1) bank = -Math.abs(bank) * FaultlineSpell.laneSide(lane);
        Vec3d[] ax = rotate(rotate(axes, side, angle), dir, bank);
        double length = (height + .06) / ax[1].y;
        double rake = length * ax[1].dotProduct(dir);
        Vec3d base = p.subtract(dir.multiply(rake - Math.min(clear, .45 * rake))).add(0, -.06, 0);
        double stepHeight = length / 4;
        double turn = (rnd(seed + 8) - .5) * .92;
        ax = rotate(ax, ax[1], turn);
        for (int step = 0; step < 4; step++) {
            double w = (1 - .246 * step) * (1 - .38 * sink);
            Vec3d at = base.add(ax[1].multiply(stepHeight * (step + .5)));
            double cool = smoothstep((since - 5 + step * .6) / 4);
            int rock = step == 3 ? SPIKE_INK : SPIKE;
            cooling(f, at, w * width, stepHeight + .008, w * .95, rock, cool, seed + step, ax);
        }
        // A few physical chips leave the shoulder. Their paths are tied to this eruption rather than the frame.
        if (f.embers() && since < 5 && lane % 2 == 0) {
            double u = since / 5, s = (.12 + .14 * rnd(seed + 2)) * (1 - u * u);
            double kick = Math.min(Math.max(0, clear), .73 * u);
            Vec3d at = p.add(dir.multiply(kick)).add(side.multiply((rnd(seed + 3) - .5) * gap))
                    .add(0, .12 + (1.1 + .9 * rnd(seed + 5)) * 4 * u * (1 - u), 0);
            cooling(f, at, s, s * 1.55, s, DUST, u * u, seed, tumble(seed, u, 2.5));
        }
    }
}
