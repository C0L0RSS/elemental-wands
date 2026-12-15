package com.anton.elementalwands.client.blockspace;

import static com.anton.elementalwands.client.blockfire.BlockFireKit.UP;
import static com.anton.elementalwands.client.blockfire.BlockFireKit.clamp;
import static com.anton.elementalwands.client.blockfire.BlockFireKit.lerp;
import static com.anton.elementalwands.client.blockfire.BlockFireKit.smoothstep;
import static com.anton.elementalwands.client.blockspace.BlockSpaceKit.*;

import com.anton.elementalwands.entity.GravityBombEntity;
import com.anton.elementalwands.shard.ShardContent;
import com.anton.elementalwands.util.GravityWellManager;
import net.minecraft.util.math.Vec3d;

/**
 * Gravity Well (art/space/blockspace/scenes/well.js), drawn from one GravityBombEntity and its tracked phase clocks.
 * In flight it is a void cube inside six glass plates. On impact the plates blow open and a vortex of large glass
 * plates spirals across the floor into a hovering eclipse core, inside a segmented boundary at the pull radius. The
 * buildup speeds the vortex and swells the core; the burst blows a rim ring and glass shards outward.
 */
final class WellFx implements BlockSpaceEffects.Fx {
    private static final double CORE_LIFT = .6, BUILDUP = GravityBombEntity.COLLAPSE_TICKS / 20.0, BURST = GravityBombEntity.BURST_TICKS / 20.0;
    private final GravityBombEntity bomb;
    private final double seed;
    private Vec3d last;
    /** When the burst began on this client's clock, once it has. */
    private double burstAt = Double.NaN;

    WellFx(GravityBombEntity bomb, double now) {
        this.bomb = bomb; seed = bomb.getId() % 79 * 11.0;
    }

    boolean pulling() { return bomb.isWell() && !bomb.isBurst() && !bomb.isRemoved(); }

    @Override public boolean draw(BlockSpaceEffects.Frame f) {
        double now = f.now();
        boolean gone = bomb.isRemoved();
        if (!gone) {
            last = bomb.getLerpedPos(f.delta());
            if (bomb.isBurst() && Double.isNaN(burstAt)) burstAt = now - (bomb.burstAge() + f.delta()) / 20.0;
        }
        if (gone && (Double.isNaN(burstAt) || now - burstAt > BURST)) return false;
        if (last == null || !BlockSpaceEffects.near(f, last, 96)) return true;
        BlockSpaceMesh m = f.m();
        boolean powered = ShardContent.powered(bomb);
        double scale = shardScale(m, last, powered);
        if (!Double.isNaN(burstAt)) { burst(m, now - burstAt, powered, scale); return true; }
        if (!bomb.isWell()) {
            gravityBomb(m, last, seed, 0, scale);
            stars(m, last, now, 3, .45 * scale, .35, seed + 2, .04, true);
            if (powered) shardOrbit(m, last, new Vec3d(.4, 1, -.35), .52 * scale, 3, .1 * scale, now * 4);
            return true;
        }
        double age = (bomb.wellAge() + f.delta()) / 20.0;
        double build = bomb.isCollapsing() ? clamp((bomb.collapseAge() + f.delta()) / 20.0 / BUILDUP) : 0;
        if (f.crowded()) {
            // At most 22 pieces per field. Keep the whole live perimeter, windup and shard highlights.
            double radius = GravityWellManager.radius(powered);
            ring(m, last.add(0, .06, 0), UP, radius, 14, .11 + .04 * build, .05, 1.4, RIM,
                    DEFAULT, now * .35, seed + 13, 0, true);
            core(m, last.add(0, CORE_LIFT, 0), lerp(.3, .48, build) * scale, seed, 1.4 + build * 3, 0, now);
            if (powered) shardOrbit(m, last.add(0, .16, 0), UP, radius, 2, .25 + .08 * build, now * .35);
            return true;
        }
        double open = clamp(age / .35);
        if (open < 1) gravityBomb(m, last.add(0, lerp(.2, CORE_LIFT, open), 0), seed, open, scale);
        well(m, now, age, build, powered, scale);
        return true;
    }

    /** The formed well: a void core and corona, two broken orbits, a dark floor disk, a segmented boundary and a vortex. */
    private void well(BlockSpaceMesh m, double t, double age, double build, boolean powered, double scale) {
        Vec3d core = last.add(0, CORE_LIFT, 0);
        double radius = GravityWellManager.radius(powered);
        double grow = smoothstep(age / .5), r = lerp(.3, .48, build) * grow * scale;
        core(m, core, r, seed + 3, 1.4 + build * 3);
        // Accelerate relative to the start of the windup, even on a long-running server.
        double spin = t + BUILDUP * build * build;
        ring(m, core, new Vec3d(.35, 1, .15), .78 * grow * scale, 9, .07, DEFAULT, 1, RIM, DEFAULT, spin * 2.4, seed + 5, .3, false);
        ring(m, core, new Vec3d(-.4, 1, .3), 1.02 * grow * scale, 11, .06, DEFAULT, 1, GLASS, DEFAULT, -spin * 1.7, seed + 7, .35, false);
        // Dark floor disk: three stepped void slabs under the core.
        for (int i = 0; i < 3; i++) {
            double w = (1.9 - i * .5) * grow * (1 - build * .4) * scale;
            plate(m, last.add(0, .02 + i * .012, 0), UP, w, w, .03, i == 2 ? NEBULA : VOID, seed + 11 + i, i * .5 + t * .2, DEFAULT);
        }
        // The empowered perimeter stays at the actual burst radius through the warning.
        double edge = powered ? radius : radius * grow * (1 - build * .12);
        ring(m, last.add(0, .06, 0), UP, edge, powered ? 28 : 22, .11, .05, 1, RIM, DEFAULT, t * .35, seed + 13, .22, true);
        if (powered) {
            shardOrbit(m, last.add(0, .16, 0), UP, radius, 8, .2 + .06 * build, t * .35);
            shardOrbit(m, core, new Vec3d(-.4, 1, .3), 1.02 * grow * scale, 4, .13 * scale, -spin * 1.7);
        }
        // The vortex: large glass plates spiralling in from the boundary to the core and swallowed there.
        inflow(m, core, t, 24, radius * grow, 2.3, seed + 17, .42, 3.2, UP, -CORE_LIFT + .08, GLASS, DEFAULT, build, .12, false);
        if (m.embers) inflow(m, core, t + .4, 14, radius * .9 * grow, 1.6, seed + 19, .07, 4, UP, .3, STARLIGHT, DEFAULT, build, .12, false);
    }

    /** The burst: the core is gone, a rim ring and glass shards blow outward, a pinpoint marks where it was. */
    private void burst(BlockSpaceMesh m, double age, boolean powered, double scale) {
        if (age < 0 || age > BURST) return;
        double k = age / BURST;
        Vec3d core = last.add(0, CORE_LIFT, 0);
        double r = lerp(.5, GravityWellManager.radius(powered) + .5, smoothstep(k * 1.4));
        ring(m, last.add(0, .3, 0), UP, r, 22, .16 * (1 - k), .08, 1, RIM, DEFAULT, .3, seed + 23, 0, true);
        if (powered) shardOrbit(m, core, UP, r, 8, .28 * (1 - k), .3 + k);
        spill(m, core, age, 16, 8, BURST, seed + 25, .34 * scale, GLASS, null);
        pinpoint(m, core, .3 * scale, k / .3, seed + 27);
        stars(m, core, age, 12, 3 * scale, BURST, seed + 29, .06, false);
    }
}
