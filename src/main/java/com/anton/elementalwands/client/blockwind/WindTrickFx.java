package com.anton.elementalwands.client.blockwind;

import com.anton.elementalwands.shard.ShardRules;
import static com.anton.elementalwands.client.blockfire.BlockFireKit.TAU;
import static com.anton.elementalwands.client.blockfire.BlockFireKit.UP;
import static com.anton.elementalwands.client.blockfire.BlockFireKit.clamp;
import static com.anton.elementalwands.client.blockfire.BlockFireKit.smoothstep;
import static com.anton.elementalwands.client.blockwind.BlockWindKit.*;

import com.anton.elementalwands.registry.ModSpellBlocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

/** Reuse the Wind atlas for the waist ring, spinning crescent and the cloud's rolling edges. */
final class WindTrickFx {
    private WindTrickFx() {}

    private static Vec3d radial(double angle) {
        return new Vec3d(Math.cos(angle), 0, Math.sin(angle));
    }

    /** Swept pearl leading edge, silver underside and notched flight feathers. Local x runs out along the wing. */
    private static void wing(BlockWindMesh m, Vec3d base, Vec3d span, Vec3d trailing, double size, double seed) {
        Vec3d normal = span.crossProduct(trailing).normalize();
        for (int i = 0; i < 7; i++) {
            double u = (i + .5) / 7, taper = 1 - u;
            Vec3d edge = base.add(span.multiply(u * size)).add(trailing.multiply(.31 * u * u * size));
            Vec3d along = span.add(trailing.multiply(.62 * u)).normalize();
            Vec3d back = normal.crossProduct(along);
            Vec3d[] axes = {along, back, normal};
            double width = (.12 + .14 * Math.sin(u * Math.PI)) * size;
            cube(m, edge, .18 * size, width * .43, .093 * size, PEARL, seed + i, axes, 1);
            cube(m, edge.subtract(normal.multiply(.046 * size)), .17 * size, width * .33,
                    .039 * size, SILVER, seed + i, axes, 1);
            double feather = (.065 + .32 * taper + (i % 2) * .06) * size;
            Vec3d root = edge.add(back.multiply(feather * .56)).add(along.multiply(.04 * size));
            cube(m, root, .131 * size, feather, .055 * size, FEATHER, seed + i, axes, .91);
            cube(m, root.add(back.multiply(feather * .57)), .076 * size, feather * .21, .034 * size,
                    STREAK, seed + i, axes, .66);
        }
    }

    // Server updates replace snapshots. Keep the phase on the world clock so surviving blades never restart.
    record Orbit(int owner, int count, boolean powered, double start) implements BlockWindEffects.Fx {
        @Override public boolean draw(BlockWindEffects.Frame f) {
            if (f.now() - start > .9) return false;
            var caster = f.world().getEntityById(owner);
            if (caster == null || caster.isRemoved()) return false;
            Vec3d center = caster.getLerpedPos(f.delta()).add(0, caster.getHeight() * .48, 0);
            if (!BlockWindEffects.near(f, center, 64)) return true;
            double reach = ShardRules.areaScale(powered), size = ShardRules.visualScale(powered);
            for (int i = 0; i < count; i++) {
                double a = f.now() * 4.6 + i * TAU / 3;
                Vec3d out = radial(a);
                Vec3d at = center.add(out.multiply(1.38 * reach)).add(0, Math.sin(2 * a) * .10, 0);
                Vec3d along = side(out);
                Vec3d swept = out.multiply(-.76).add(UP.multiply(.65)).normalize();
                // A single swept pinion with the sharp edge facing out, distinct from the two-armed return blade.
                wing(f.m(), at.add(along.multiply(.45 * size)), along.negate(), swept, 1.04 * size, 13 * i);
                Vec3d tip = at.add(along.multiply(.48 * size));
                cube(f.m(), tip, .20 * size, .14 * size, .12 * size, GALE, i, flowAxes(along), 1);
                if (powered) shardWake(f.m(), tip, along, .22, a * 2, .083);
                if (!f.m().embers) continue;
                for (int j = 0; j < 4; j++) {
                    double phase = a - .35 - j * .13;
                    streak(f.m(), center.add(radial(phase).multiply(1.23 * reach)),
                            center.add(radial(phase - .12).multiply(1.23 * reach)), .066 - j * .01, STREAK, .62 - j * .11, i + j);
                }
            }
            return true;
        }
    }

    record Boomerang(int owner, Vec3d from, Vec3d step, float leg, boolean powered, double start) implements BlockWindEffects.Fx {
        @Override public boolean draw(BlockWindEffects.Frame f) {
            double age = f.now() - start;
            if (age > .18) return false;
            Vec3d at = from.add(step.multiply(clamp(age * 20)));
            if (!BlockWindEffects.near(f, at, 80)) return true;
            double a = f.now() * 24, fade = smoothstep((age - .09) / .09);
            Vec3d up = new Vec3d(.29, 1, .23).normalize();
            Vec3d rim = up.crossProduct(radial(a)).normalize(), nose = rim.crossProduct(up);
            double size = (1 - fade) * ShardRules.visualScale(powered);
            Vec3d hub = at.add(nose.multiply(.27 * size));
            if (size > .02) {
                cube(f.m(), hub, .25 * size, .153 * size, .23 * size, SILVER, owner, flowAxes(nose, up), 1);
                cube(f.m(), hub.add(up.multiply(.083 * size)), .131 * size, GALE, owner, flowAxes(rim, up), 1);
                for (int sign : new int[]{-1,1}) {
                    Vec3d span = rim.multiply(sign * .91).subtract(nose.multiply(.42)).normalize();
                    Vec3d back = span.crossProduct(up).multiply(sign);
                    wing(f.m(), hub, span, back, .91 * size, owner + sign);
                }
                if (powered) shardWake(f.m(), hub, up, .55 * size, -a * .42, .105 * size);
                if (f.m().embers && step.lengthSquared() > .01)
                    streak(f.m(), at, at.subtract(step.multiply(.69)), .086 * size,
                            leg < 0 ? SWIRL : STREAK, .57, owner);
            }
            if (leg == 0) ring(f.m(), at, up, .78 * ShardRules.visualScale(powered), 12, .044, STREAK, .64, a / 4, 9);
            return true;
        }
    }

    record Burst(Vec3d at, float count, boolean powered, double start) implements BlockWindEffects.Fx {
        @Override public boolean draw(BlockWindEffects.Frame f) {
            double age = f.now() - start;
            if (age > .48) return false;
            if (!BlockWindEffects.near(f, at, 64)) return true;
            double k = easeOut(age / .38), size = (.68 + count * .32) * ShardRules.visualScale(powered);
            ring(f.m(), at, UP, size * k, 15, .12 * (1 - k), GALE, .92, age * 4, 33);
            puff(f.m(), at, age, .56 * size, 7, .45, UP.multiply(.26), 6, AIR_ALPHA);
            motes(f.m(), at, age, 10, size, size * 2.7, .46, 15, null);
            return true;
        }
    }

    record Cloud(Vec3d at, double start, double duration) implements BlockWindEffects.Fx {
        @Override public boolean draw(BlockWindEffects.Frame f) {
            double age = f.now() - start;
            if (age >= duration) return false;
            if (!BlockWindEffects.near(f, at, 52)) return true;
            BlockPos center = BlockPos.ofFloored(at).down();
            for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
                if (!f.world().getBlockState(center.add(dx, 0, dz)).isOf(ModSpellBlocks.CLOUD_NINE)) continue;
                Vec3d point = at.add(dx, -.24, dz);
                int i = (dx + 1) * 3 + dz + 1;
                // Keep a continuous pearly deck underfoot even when the puffs are between breaths.
                double lift = .034 * Math.sin(age * 3 + i);
                var base = flowAxes(new Vec3d(1, 0, 0));
                cube(f.m(), point.add(0,.073 + lift,0), .99, .27, .99, CLOUD, i, base, .86);
                cube(f.m(), point.add(0,-.11 + lift,0), .81, .23, .78, MIST, i + 9, base, .67);
                if (dx != 0 || dz != 0) {
                    double angle = Math.atan2(dz, dx);
                    Vec3d rim = point.add(radial(angle).multiply(.32));
                    var axes = flowAxes(side(radial(angle)));
                    cube(f.m(), rim.add(0, lift, 0), .71, .37, .48, SWIRL, i + 19, axes, .65);
                    cube(f.m(), rim.add(0, .18 + lift, 0), .48, .15, .31, GALE, i + 29, axes, .84);
                }
                double phase = (age + .37 * i) % 1.28;
                puff(f.m(), point, phase, .84, i, 1.28, new Vec3d(.14, -.09, 0), .16, 5, .61, CLOUD);
                if (age < .55) puff(f.m(), point, age, .75, i + 9, .55, UP.multiply(.21), 4, .7);
                if (duration - age < .6)
                    puff(f.m(), point, age + .6 - duration, .7, i + 27, .6, new Vec3d(dx, -.4, dz).multiply(.53), 4, .67);
            }
            return true;
        }
    }
}
