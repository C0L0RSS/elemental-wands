package com.anton.elementalwands.client.blockfire;

import static com.anton.elementalwands.client.blockfire.BlockFireKit.*;

import com.anton.elementalwands.entity.FlashoverEmberEntity;
import com.anton.elementalwands.shard.ShardContent;
import com.anton.elementalwands.shard.ShardRules;
import com.anton.elementalwands.util.FlashoverRules;
import java.util.ArrayDeque;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;

/**
 * Flashover: a pulsing magma rock. The server announces each pop,
 * which swells into a ball of block fire at the damage radius and collapses into smoke.
 */
final class EmberFx implements BlockFireEffects.Fx {
    private static final double TICK = .05, ARM = FlashoverRules.ARM_TICKS * TICK, SWELL = .18;
    private static final int SHELL = 78;
    private static final Vec3d[][] RIM = new Vec3d[20][];
    static {
        for (int i = 0; i < RIM.length; i++) RIM[i] = yawAxes(i * TAU / RIM.length);
    }
    private record Sample(double time, Vec3d pos) {}

    private final FlashoverEmberEntity ember;
    private final double seed, thrown;
    private final ArrayDeque<Sample> path = new ArrayDeque<>();
    private Vec3d tipOffset = Vec3d.ZERO, normal;
    private Vec3d[] marks;
    private long markTick = Long.MIN_VALUE;
    private double settled = Double.NaN, armed = Double.NaN, primed = Double.NaN;

    EmberFx(FlashoverEmberEntity ember, double now) {
        this.ember = ember;
        seed = 11 + Math.floorMod(ember.getId(), 41) * 13;
        thrown = now - ember.age / 20.0;
        // Find the thrower from the starting point a hair under their eyes.
        Vec3d launch = ember.getEntityPos().subtract(ember.getVelocity().multiply(ember.age));
        if (ember.age < 3 && !ember.settled()) {
            PlayerEntity best = null;
            for (PlayerEntity p : ember.getEntityWorld().getPlayers())
                if (p.getEyePos().squaredDistanceTo(launch) < 2.25 && (best == null
                        || p.getEyePos().squaredDistanceTo(launch) < best.getEyePos().squaredDistanceTo(launch))) best = p;
            if (best != null) tipOffset = BlockFireEffects.tip(best, 1).subtract(launch);
        }
    }

    /** Where the cluster was at time, from the positions this client has drawn. */
    private Vec3d at(double time) {
        Sample before = null;
        for (Sample s : path) {
            if (s.time >= time) {
                if (before == null) return s.pos;
                double k = (time - before.time) / Math.max(1e-6, s.time - before.time);
                return before.pos.lerp(s.pos, k);
            }
            before = s;
        }
        return before == null ? ember.getEntityPos() : before.pos;
    }

    /** The face the cluster sits on, from the blocks around it; up on a creature. */
    private Vec3d face() {
        if (normal != null) return normal;
        if (ember.attachedId() >= 0) return normal = UP;
        var w = ember.getEntityWorld();
        Vec3d p = ember.getEntityPos();
        Direction[] order = {Direction.UP, Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST, Direction.DOWN};
        for (Direction d : order) {
            BlockPos q = BlockPos.ofFloored(p.subtract(Vec3d.of(d.getVector()).multiply(.3)));
            if (!w.getBlockState(q).getCollisionShape(w, q).isEmpty()) return normal = Vec3d.of(d.getVector());
        }
        return normal = UP;
    }

    @Override public boolean draw(BlockFireEffects.Frame f) {
        if (ember.isRemoved()) return false;
        boolean powered = ShardContent.powered(ember);
        double scale = ShardRules.visualScale(powered);
        double t = f.now();
        Vec3d p = ember.attachedId() >= 0 ? ember.attachedPosition(f.delta()) : ember.getLerpedPos(f.delta());
        if (Double.isNaN(settled) && ember.settled()) settled = t;
        if (Double.isNaN(armed) && ember.armed()) armed = t;
        if (Double.isNaN(primed) && ember.primed()) primed = t;
        if (Double.isNaN(settled)) {
            double ticks = (t - thrown) / TICK;
            // Visual hand-off from the wand tip to the entity path over the first 3 ticks.
            Vec3d q = p.add(tipOffset.multiply(1 - smoothstep(ticks / 3)));
            // One sample per moment: the clock stands still while the game is paused and can step back a tick.
            while (!path.isEmpty() && path.peekLast().time >= t) path.removeLast();
            path.addLast(new Sample(t, q));
            while (path.size() > 2 && path.peekFirst().time < t - .2) path.removeFirst();
        }
        if (!BlockFireEffects.near(f, p, 80)) return true;
        BlockFireMesh m = f.m();
        if (Double.isNaN(settled)) {
            // A short trail follows the tumbling cluster.
            Vec3d q = path.peekLast().pos;
            rock(m, q, tumble(seed, t, 11), seed, 1.8, .72, .1, .95 * scale);
            if (powered) FireShardFx.orbit(m, q, ember.getVelocity(), .4, .068, seed);
            for (int j = 1; j <= 8; j++) {
                double back = t - j * .008;
                if (back < thrown) break;
                cube(m, at(back), .2 * (1 - j / 9.5), heat(2.4 - j * .25), seed + 40 + j, tumble(seed + j, t, 8));
            }
            return true;
        }
        Vec3d n = face();
        Vec3d[] axes = basis(n, rnd(seed) * TAU);
        if (powered) FireShardFx.orbit(m, p.add(n.multiply(.09)), n, .43, .071, seed);
        double since = t - settled;
        if (powered && BlockFireEffects.near(f, p, 32)) {
            double warm = Double.isNaN(armed) ? smoothstep(since / ARM) : 1;
            rim(f, p, warm);
        }
        if (Double.isNaN(armed)) {
            // The seams warm as the rock arms.
            double w = clamp(since / ARM);
            rock(m, p.add(n.multiply(.06 * scale)), axes, seed, 1 + .8 * w, .46 + .22 * w, .05, scale);
            if (since < .25) thud(m, p, n, since);
            return true;
        }
        double armedFor = t - armed, b = .5 + .5 * Math.sin((t / TICK) * .12 + seed);
        double flare = armedFor < .6 ? Math.exp(-armedFor * 9) : 0;
        double heat = 1.8 + 1.8 * b + 1.5 * flare, glow = .71 + .29 * b, open = .1 + .62 * b + .53 * flare;
        if (!Double.isNaN(primed)) {
            // Primed: one last swell before the pop.
            double k = clamp((t - primed) / .3), fl = .7 + .3 * Math.sin((t / TICK) * 1.5);
            heat = 3.2 + fl; glow = fl; open = .8 + 1.4 * k;
        }
        Vec3d center = p.add(n.multiply(.06 * scale));
        rock(m, center, axes, seed, heat, glow, open, scale);
        // Flame tips always rise, even when a rock clings to a wall.
        Vec3d crown = center.add(0, .202 * scale * (1 + .19 * open), 0);
        flame(m, crown.add(axes[0].multiply(-.065 * scale)), UP,
                new Flame(.117 * scale, (.2 + .11 * b) * scale, seed).sway(.03).count(5));
        flame(m, crown.add(axes[0].multiply(.105 * scale)), UP,
                new Flame(.081 * scale, (.135 + .075 * b) * scale, seed + 8).sway(.02).count(4).heat(.86));
        return true;
    }

    /** A single irregular chunk of basalt. The heat shines through the gaps as its crust expands. */
    private static void rock(BlockFireMesh m, Vec3d p, Vec3d[] axes, double seed, double heat, double glow, double open, double scale) {
        double s = scale * (1 + .19 * open);
        Vec3d x = axes[0].multiply(s), y = axes[1].multiply(s), z = axes[2].multiply(s);
        // Cross two chunks of magma under the crust, with a hot fissure between the halves.
        Vec3d[] tilted = rotate(axes, axes[2], -.24);
        cube(m, p, .37*s, .305*s, .36*s, MAGMA, seed, tilted, glow, 1);
        cube(m, p, .32*s, .31*s, .36*s, MAGMA, seed + 1, rotate(axes, axes[1], .68), glow, 1);
        cube(m, p, .405*s, (.04 + .035*open)*s, .385*s, heat(heat - .65), seed + 2, tilted, glow, 1);
        for (int side = -1; side <= 1; side += 2) {
            Vec3d half = p.add(tilted[1].multiply(side * (.095 + .018 * open) * s));
            Vec3d[] split = rotate(tilted, tilted[1], side * .38);
            cube(m, half.add(x.multiply(.025 * side)), .38*s, .153*s, .34*s, CHAR, seed + side * 3, split, glow, 1);
            cube(m, half.subtract(x.multiply(.027 * side)).add(z.multiply(.016 * side)),
                    .36*s, .14*s, .376*s, CHAR, seed + side * 4, rotate(tilted, tilted[1], -.41 * side), glow, 1);
            cube(m, half.add(y.multiply(.054 * side)).subtract(z.multiply(.023 * side)),
                    .24*s, .121*s, .265*s, CHAR, seed + side * 5, rotate(axes, axes[0], .2 * side), glow, 1);
        }
    }

    // A broken circle of coals warms with the fuse. Four taller sparks pulse with the core.
    private void rim(BlockFireEffects.Frame f, Vec3d p, double warm) {
        if (warm <= 0) return;
        if (marks == null) marks = new Vec3d[RIM.length];
        if (markTick != f.world().getTime()) {
            markTick = f.world().getTime();
            double radius = FlashoverRules.RADIUS * ShardRules.areaScale(true);
            for (int i = 0; i < marks.length; i++)
                marks[i] = FireTrickFx.groundMark(f, p, RIM[i][0], radius, true);
        }
        double pulse = Double.isNaN(primed) ? .5 + .5 * Math.sin(f.now() / TICK * .12 + seed) : 1;
        for (int i = 0; i < marks.length; i++) {
            Vec3d at = marks[i];
            if (at == null) continue;
            cube(f.m(), at, .108, .073, (.26 + .1 * pulse) * warm, ORANGE, seed + i, RIM[i], .72 + .28 * warm, 1);
            if (i % 5 == 0)
                cube(f.m(), at.add(0, .063, 0), .084, .058 + .062 * pulse, .112 * warm, YELLOW, seed + i, RIM[i]);
        }
    }

    /** A few spark chips kicked off where the cluster lands. */
    private void thud(BlockFireMesh m, Vec3d p, Vec3d n, double age) {
        if (!m.embers) return;
        for (int i = 0; i < 5; i++) {
            Vec3d d = n.add((rnd(seed + i * 1.1) - .5) * 1.6, .4, (rnd(seed + i * 1.9) - .5) * 1.6).normalize();
            double l = age / .25;
            cube(m, p.add(d.multiply(.9 * l)).add(0, -1.2 * l * l, 0), .07 * (1 - l), heat(3 - l * 2), seed + i, tumble(seed + i, age, 6));
        }
    }

    /** One pop: a ball of block fire at the real reach that cools, falls in on itself and turns to smoke. */
    record Blast(Vec3d c, Vec3d normal, double order, double start, boolean powered) implements BlockFireEffects.Fx {
        @Override public boolean draw(BlockFireEffects.Frame f) {
            double age = f.now() - start;
            if (age > 2.6) return false;
            if (!BlockFireEffects.near(f, c, 112)) return true;
            BlockFireMesh m = f.m();
            double seed = (BlockFireEffects.seed(c, start) + order * 7) * 13;
            boolean surface = normal.lengthSquared() > .5;
            Vec3d n = surface ? normal.normalize() : UP;
            double k = clamp(age / SWELL), grow = 1 - Math.pow(1 - k, 3), after = Math.max(0, age - SWELL);
            double scale = ShardRules.visualScale(powered), radius = FlashoverRules.RADIUS * ShardRules.areaScale(powered);
            if (powered) FireShardFx.orbit(m, c.add(n.multiply(.2)), n, radius * grow,
                    .25 * Math.max(0, 1 - after * 2.6), seed);
            // The heart: big hot cubes that bloom first and outlast the shell.
            for (int j = 0; j < 4; j++) {
                double life = clamp(after / (.42 + .1 * j));
                if (life >= 1) continue;
                Vec3d d = sphereDir(j, 4);
                if (surface && d.dotProduct(n) < 0) d = d.subtract(n.multiply(2 * d.dotProduct(n)));
                double s = scale * (1.9 - .2 * j) * Math.min(1, age / .06 + .25) * Math.pow(1 - life, .75);
                // White-hot only for the first couple of ticks, then yellow and cooling.
                cube(m, c.add(d.multiply(.95 * grow)).add(0, .5 * life, 0), s, heat(3.3 - j * .3 + .9 * (1 - k) - life * 3.2), seed + j, tumble(seed + j, age, 1.4));
            }
            // The shell: cubes thrown out to the damage radius, then cooling and falling back inward as they shrink away.
            for (int i = 0; i < SHELL; i++) {
                Vec3d d = sphereDir(i, SHELL);
                if (surface && d.dotProduct(n) < -.08) continue;
                boolean rim = rnd(seed + i * 2.1) < .7;
                double s0 = rim ? .68 + .42 * rnd(seed + i * 3.7) : 1.05 + .5 * rnd(seed + i * 3.7);
                s0 *= ShardRules.areaScale(powered);
                double reach = rim ? radius - s0 * .45 : radius * (.38 + .4 * rnd(seed + i * 4.3));
                double life = clamp((after - .08 * rnd(seed + i * 5.9)) / (.46 + .36 * rnd(seed + i * 6.7)));
                if (life >= 1) continue;
                Vec3d pos = c.add(d.multiply(reach * grow * (1 - .55 * smoothstep(life)))).add(0, .7 * life * life, 0);
                double s = s0 * Math.min(1, k * 1.5 + .1) * Math.pow(1 - life, .85);
                double h = (rim ? 2.1 : 2.6) + .9 * rnd(seed + i * 7.3) + .5 * (1 - k) - life * 3.4;
                cube(m, pos, s, heat(h), seed + i, tumble(seed + i, age, 2.2));
            }
            // Fragments of the crust.
            double l = age / .5;
            if (l < 1) for (int i = 0; i < 8; i++) {
                Vec3d d = new Vec3d((i & 1) != 0 ? 1 : -1, (i & 2) != 0 ? 1 : -1, (i & 4) != 0 ? 1 : -1).add(surface ? n.multiply(1.2) : new Vec3d(0, .4, 0)).normalize();
                cube(m, c.add(d.multiply(3.2 * (1 - Math.exp(-age * 7)))).add(0, -1.5 * age * age, 0), .2 * (1 - l), CHAR, seed + 60 + i, tumble(seed + 60 + i, age, 9));
            }
            if (!m.embers) return true;
            // Smoke rising out of the middle as the fire falls in on itself.
            Vec3d heart = c.add(surface ? n.multiply(.9) : new Vec3d(0, .3, 0));
            for (int i = 0; i < 9; i++) {
                double from = .3 + .32 * rnd(seed + i * 8.3), a = rnd(seed + i * 9.1) * TAU, r = .3 + 1.3 * rnd(seed + i * 9.4);
                Vec3d q = heart.add(Math.cos(a) * r, (rnd(seed + i * 4.4) - .3) * 1.2, Math.sin(a) * r);
                smoke(m, q, age - from, .5 + .3 * rnd(seed + i * 9.7), seed + 200 + i, 2.4 + 1.4 * rnd(seed + i * 3.1), 1.4 + .5 * rnd(seed + i * 2.7));
            }
            // Sparks flung out and falling.
            for (int i = 0; i < 18; i++) {
                double li = age / (.5 + .3 * rnd(seed + i * 1.3));
                if (li >= 1) continue;
                Vec3d d = sphereDir(i, 18).add(0, .5, 0).normalize();
                Vec3d q = c.add(d.multiply((2 + 2.2 * rnd(seed + i * 2.2)) * (1 - Math.pow(1 - li, 2)))).add(0, -1.4 * li * li, 0);
                cube(m, q, .09 * (1 - li), heat(3.8 - li * 3), seed + 300 + i, tumble(seed + 300 + i, age, 7));
            }
            return true;
        }
    }
}
