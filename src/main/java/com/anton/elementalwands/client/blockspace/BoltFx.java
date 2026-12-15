package com.anton.elementalwands.client.blockspace;

import static com.anton.elementalwands.client.blockfire.BlockFireKit.lerp;
import static com.anton.elementalwands.client.blockfire.BlockFireKit.smoothstep;
import static com.anton.elementalwands.client.blockspace.BlockSpaceKit.*;

import com.anton.elementalwands.client.blockfire.BlockFireEffects;
import com.anton.elementalwands.entity.AstralDoubleEntity;
import com.anton.elementalwands.entity.SingularityBoltEntity;
import com.anton.elementalwands.shard.ShardContent;
import com.anton.elementalwands.shard.ShardRules;
import java.util.List;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

/**
 * Singularity Bolt (art/space/blockspace/scenes/bolt.js): an eclipse core with a broken orbit, dragging the space
 * behind it into itself, following one SingularityBoltEntity. Its first three blocks bend out of the wand tip of
 * whoever cast it (the owner, or the Astral Double for an echo, drawn a little smaller). When the server reports a hit
 * the core swells, swallows the space around it and pinches shut; removed without one, it ran out of range and folds away.
 */
final class BoltFx implements BlockSpaceEffects.Fx {
    private static final double BEND_IN = 3, BLOOM = .45;

    private final SingularityBoltEntity bolt;
    private final Vec3d origin, tipOffset, castTip;
    private Vec3d dir;
    private final double start, seed, boltScale;
    /** The drawn head over time; two seconds covers the longest wake piece and the whole 24-block flight. */
    private final Track track = new Track(2);
    private final Glide glide = new Glide();
    private double end = Double.NaN;
    private Vec3d endAt;
    private Impact hit;

    BoltFx(ClientWorld world, SingularityBoltEntity bolt, double now) {
        this.bolt = bolt;
        Vec3d v = bolt.getVelocity();
        dir = v.lengthSquared() < 1e-8 ? new Vec3d(0, 0, 1) : v.normalize();
        start = now - bolt.age / 20.0;
        origin = bolt.getEntityPos().subtract(v.multiply(bolt.age));
        // Who it left: the owner's eye for a cast, the Astral Double's for an echo.
        boolean echo = bolt.isEcho();
        LivingEntity caster = !echo && bolt.getOwner() instanceof LivingEntity o && o.getEyePos().squaredDistanceTo(origin) < 1 ? o : null;
        if (echo) {
            List<AstralDoubleEntity> doubles = world.getEntitiesByClass(AstralDoubleEntity.class,
                    new Box(origin, origin).expand(2), e -> bolt.getOwner() == null || bolt.getOwner().getUuid().equals(e.ownerUuid()));
            if (!doubles.isEmpty()) caster = doubles.getFirst();
        }
        boltScale = scaleFor(echo);
        castTip = caster != null && bolt.age < 3 ? BlockFireEffects.tip(caster, 1) : null;
        tipOffset = castTip != null ? castTip.subtract(origin) : Vec3d.ZERO;
        seed = seedFor(bolt.getId());
    }

    private static double scaleFor(boolean echo) { return echo ? .85 : 1; }
    private static double seedFor(int id) { return id % 97 * 13.0; }
    private static double clearance(BlockSpaceMesh m, Vec3d head, double visual, boolean impact) {
        // Limit the apparent size of the whole eclipse near the eye. Its impact opens twice as wide.
        return m.lens ? Math.min(1, head.distanceTo(m.camera) / ((impact ? 6.0 : 4.5) * visual)) : 1;
    }

    /** The hit packet also supplies everything needed when the flight was too short to track. */
    record Impact(Vec3d pos, double start, boolean powered, int id, float strength) implements BlockSpaceEffects.Fx {
        @Override public boolean draw(BlockSpaceEffects.Frame f) {
            double age = f.now() - start;
            if (age > .75) return false;
            if (!BlockSpaceEffects.near(f, pos, 96)) return true;
            double visual = ShardRules.visualScale(powered);
            double clearance = clearance(f.m(), pos, visual, true);
            double scale = scaleFor(strength == SingularityBoltEntity.ECHO_STRENGTH) * visual * clearance;
            impact(f.m(), pos, age, scale, clearance, seedFor(id), powered);
            return true;
        }
    }

    void hit(Impact impact) {
        hit = impact;
        endAt = impact.pos();
        end = impact.start();
    }

    private Vec3d headAt(double t) { return track.isEmpty() ? origin : track.at(t); }

    @Override public boolean draw(BlockSpaceEffects.Frame f) {
        double now = f.now(), age = now - start;
        if (Double.isNaN(end) && bolt.isRemoved()) {
            end = now;
            endAt = headAt(now);
        }
        if (!Double.isNaN(end) && now > end + .8) return false;
        if (Double.isNaN(end)) {
            Vec3d p = glide.at(bolt, now), v = bolt.getVelocity();
            if (v.lengthSquared() > 1e-8) dir = v.normalize();
            Vec3d shown = p.add(tipOffset.multiply(1 - smoothstep(p.distanceTo(origin) / BEND_IN)));
            track.add(now, shown);
        }
        Vec3d head = Double.isNaN(end) ? headAt(now) : endAt;
        if (!BlockSpaceEffects.near(f, head, 96)) return true;
        BlockSpaceMesh m = f.m();
        boolean powered = hit != null ? hit.powered() : ShardContent.powered(bolt);
        double visual = ShardRules.visualScale(powered);
        double clearance = clearance(m, head, visual, hit != null);
        double scale = boltScale * visual * clearance;
        if (Double.isNaN(end)) {
            boltHead(m, head, dir, age, scale, seed);
            if (powered) shardOrbit(m, head, dir, .54 * scale, 3, .105 * scale, seed + now * 6);
            stars(m, head, now, 5, .8 * scale, .5, seed + 5, .05 * clearance, true);
        }
        // Shedding starts a block out, so the wake never joins the wand in a solid rod; it keeps falling in after a hit.
        chase(m, this::headAt, now, start + .06, Double.isNaN(end) ? Double.POSITIVE_INFINITY : end, .028, .3, .45 * scale, .2 * scale, seed, GLASS);
        if (castTip != null) bloom(m, age);
        if (!Double.isNaN(end)) {
            double a = now - end;
            if (hit != null) impact(m, endAt, a, scale, clearance, seed, powered);
            else fizzle(m, endAt, a, scale);
        }
        return true;
    }

    /** Cast bloom just past the wand tip: a small ring pulled shut and a few stars sucked in. */
    private void bloom(BlockSpaceMesh m, double age) {
        if (age > .3) return;
        Vec3d p = castTip.add(dir.multiply(BLOOM));
        double k = age / .22;
        if (k < 1) ring(m, p, dir, lerp(.28, .04, smoothstep(k)), 8, .035 * (1 - k * .6), DEFAULT, 1, RIM, DEFAULT, age * 6, seed + 1, 0, true);
        stars(m, p, age, 5, .5, .3, seed + 9, .045, true);
    }

    /** Direct hit: the core swells as it swallows the contact, the space it disturbed falls back in, then a pinpoint. */
    private static void impact(BlockSpaceMesh m, Vec3d at, double age, double scale, double clearance, double seed, boolean powered) {
        if (age > .75) return;
        double r = (age < .08 ? lerp(.25, .5, age / .08) : .5 * (1 - smoothstep((age - .08) / .37))) * scale;
        core(m, at, r, seed + 17, 3);
        inflow(m, at, age - .06, 14, 1.7 * scale, .42, seed + 18, .26 * scale, true);
        pinpoint(m, at, .26 * scale, (age - .45) / .12, seed + 17);
        if (powered && age < .36) {
            double k = age / .36;
            double radius = SingularityBoltEntity.impactRadius(true) * easeOut(k);
            var up = com.anton.elementalwands.client.blockfire.BlockFireKit.UP;
            ring(m, at, up, radius, 22, .075 * (1 - k), .045, 1.3, RIM, .82 * (1 - k), -k, seed, .1, true);
            shardOrbit(m, at, up, radius, 6, .16 * (1 - k), k + seed);
        }
        if (m.embers) spill(m, at, age, 8, 2.4 * clearance, .35, seed + 19, .09 * clearance, NEBULA, null);
    }

    /** Full range: the core folds shut and pinches to a point. */
    private void fizzle(BlockSpaceMesh m, Vec3d at, double age, double scale) {
        if (age > .35) return;
        double k = age / .22;
        if (k < 1) core(m, at, .25 * scale * (1 - k), seed + 19, 1);
        pinpoint(m, at, .18 * scale, (age - .18) / .14, seed + 19);
    }
}
