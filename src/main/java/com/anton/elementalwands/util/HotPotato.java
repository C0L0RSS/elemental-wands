package com.anton.elementalwands.util;

import com.anton.elementalwands.registry.ModSounds;
import com.anton.elementalwands.data.WizardAffinity;
import com.anton.elementalwands.entity.HotPotatoEntity;
import com.anton.elementalwands.entity.WandBoss;
import com.anton.elementalwands.party.WandAllies;
import com.anton.elementalwands.registry.ModEntities;
import com.anton.elementalwands.shard.ShardContent;
import com.anton.elementalwands.shard.ShardRules;
import com.anton.elementalwands.world.ReadyTerrain;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

/** One potato per cast. Collision and the four-hit budget live entirely on the server. */
final class HotPotato {
    private static final double RANGE = 20, HOP = 7;
    private static final int STICK = 12, BAT = 24, POPS = 4;
    private static final int MIN_HOP_TICKS = 20, SHORT_HOP_BLOCKS = 4, EXTRA_TICKS_PER_BLOCK = 2;
    private enum Phase { THROW, STUCK, HOP, RETURN, CATCH }
    final ServerPlayerEntity owner;
    final ServerWorld world;
    private final HotPotatoEntity coal;
    private Phase phase;
    private LivingEntity target;
    private Vec3d at, direction, offset, hopStart;
    private int age, ticks, pops, hopTicks;
    private double remaining, hopHeight;

    HotPotato(ServerPlayerEntity owner) {
        this.owner = owner;
        world = owner.getEntityWorld();
        coal = new HotPotatoEntity(ModEntities.HOT_POTATO, world);
        coal.setPosition(SpellCastVisuals.wandTip(owner));
    }

    boolean spawn() {
        if (!ShardContent.spawnCast(coal, owner, FireTricks.POTATO)) return false;
        launch();
        return true;
    }

    private double radius() { return .18 * ShardRules.areaScale(ShardContent.powered(coal)); }

    private void launch() {
        phase = Phase.THROW;
        coal.setFlying(true);
        remaining = RANGE;
        at = owner.getEyePos();
        direction = owner.getRotationVec(1).normalize();
        sound(ModSounds.SPELL_FIRE_HOT_POTATO_THROW, 1.2f + .14f * pops);
    }

    void bat() {
        if (phase != Phase.CATCH || coal.isRemoved()) return;
        TrickCombat.hud(owner, FireTricks.POTATO, "", 0);
        launch();
    }

    void discard() { coal.discard(); }

    boolean tick() {
        if (++age > FireTricks.COOLDOWN || coal.isRemoved() || !world.isChunkLoaded(BlockPos.ofFloored(at))) return false;
        if (!world.getFluidState(BlockPos.ofFloored(at)).isEmpty()) {
            sound(ModSounds.SPELL_FIRE_HOT_POTATO_QUENCH, 1.3f);
            return false;
        }
        switch (phase) {
            case THROW -> {
                if (!fly()) return false;
            }
            case STUCK -> {
                if (!validTarget()) return false;
                at = target.getEntityPos().add(offset);
                if (--ticks == 0) {
                    if (!pop()) return false;
                } else if (ticks % 4 == 0) sound(ModSounds.SPELL_FIRE_HOT_POTATO_TICK, 1.2f + .05f * (STICK - ticks));
            }
            case HOP -> {
                if (!validTarget() || !hop()) return false;
            }
            case RETURN -> {
                if (--ticks <= 0 || !approach(owner.getEyePos())) return false;
                if (at.squaredDistanceTo(owner.getEyePos()) <= 1.44 && FireTricks.clear(owner, at, owner.getEyePos())) {
                    phase = Phase.CATCH;
                    coal.setFlying(false);
                    ticks = BAT;
                    TrickCombat.hud(owner, FireTricks.POTATO, "BAT", 0);
                    sound(ModSounds.SPELL_FIRE_HOT_POTATO_BAT, 1.5f);
                }
            }
            case CATCH -> {
                if (--ticks <= 0) { sound(ModSounds.SPELL_FIRE_HOT_POTATO_EXPIRE, 1.7f); return false; }
                at = SpellCastVisuals.wandTip(owner).add(0, .05 * Math.sin(age * .5), 0);
            }
        }
        coal.setPosition(at);
        return true;
    }

    private boolean validTarget() {
        return target.getEntityWorld() == world && world.isChunkLoaded(target.getBlockPos())
                && FireTricks.enemy(owner, target) && !target.isTouchingWater();
    }

    /** First contact along the ray wins, with terrain always clipping the shot. */
    private boolean fly() {
        double step = Math.min(1.15, remaining);
        Vec3d end = at.add(direction.multiply(step));
        if (!world.isChunkLoaded(BlockPos.ofFloored(end))) return false;
        var ray = world.raycast(new RaycastContext(at, end, RaycastContext.ShapeType.COLLIDER,
                RaycastContext.FluidHandling.ANY, owner));
        Vec3d closest = ray.getPos();
        LivingEntity found = null;
        for (var e : world.getEntitiesByClass(LivingEntity.class, new Box(at, closest).expand(radius() + .02), e -> FireTricks.enemy(owner, e))) {
            Box box = e.getBoundingBox().expand(radius());
            Vec3d hit = box.contains(at) ? at : box.raycast(at, closest).orElse(null);
            if (hit != null && FireTricks.clear(owner, hit, e.getBoundingBox().getCenter())) { closest = hit; found = e; }
        }
        TrickCombat.sweep(owner, at, closest, radius());
        at = closest;
        if (found != null) { stick(found); return true; }
        remaining -= step;
        return remaining > 0 && ray.getType() == HitResult.Type.MISS;
    }

    /** Re-aim the landing as the recipient moves, keeping the takeoff and flight time fixed. */
    private boolean hop() {
        Box body = target.getBoundingBox();
        Vec3d goal = body.getHorizontalCenter().add(0, body.getLengthY() + .1, 0);
        double t = ++ticks / (double) hopTicks;
        Vec3d next = hopStart.lerp(goal, t).add(0, 4 * hopHeight * t * (1 - t), 0);
        // A teleport must not drag the potato across the map. Check every chord for roofs and water.
        if (next.squaredDistanceTo(at) > 4 || world.isOutOfHeightLimit(BlockPos.ofFloored(next))
                || !ReadyTerrain.along(world, at, next)) return false;
        var hit = world.getCollisionsIncludingWorldBorder(new RaycastContext(at, next,
                RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.ANY, owner));
        if (hit.getType() != HitResult.Type.MISS) {
            if (!world.getFluidState(hit.getBlockPos()).isEmpty()) sound(ModSounds.SPELL_FIRE_HOT_POTATO_QUENCH, 1.3f);
            return false;
        }
        TrickCombat.sweep(owner, at, next, radius());
        at = next;
        if (ticks == hopTicks) {
            if (!FireTricks.clear(owner, at, body.getCenter())) return false;
            stick(target);
        }
        return true;
    }

    /** Only an exposed pass can be broken. A hit ends the chain without another damaging pop. */
    void intercept(ServerPlayerEntity caster, Vec3d from, Vec3d to, double width) {
        if (phase != Phase.HOP || ticks == 0 || coal.isRemoved()) return;
        Vec3d line = to.subtract(from);
        double t = line.lengthSquared() < 1e-8 ? 0 : Math.clamp(at.subtract(from).dotProduct(line) / line.lengthSquared(), 0, 1);
        Vec3d closest = from.lerp(to, t);
        double reach = width + .45 * ShardRules.areaScale(ShardContent.powered(coal));
        if (closest.squaredDistanceTo(at) > reach * reach || !WandLoadouts.canCast(caster)
                || WandAllies.protectedFrom(caster, owner) || !FireTricks.clear(caster, closest, at)) return;
        BlockFireEvents.send(world, BlockFireEvents.INFERNO_BREAK, at, new Vec3d(0, 1, 0));
        sound(ModSounds.SPELL_FIRE_HOT_POTATO_QUENCH, 1.45f);
        discard();
    }

    private boolean approach(Vec3d goal) {
        Vec3d delta = goal.subtract(at);
        Vec3d next = delta.lengthSquared() <= .81 ? goal : at.add(delta.normalize().multiply(.9));
        if (!world.isChunkLoaded(BlockPos.ofFloored(next)) || !FireTricks.clear(owner, at, next)) return false;
        TrickCombat.sweep(owner, at, next, radius());
        at = next;
        return true;
    }

    private void stick(LivingEntity e) {
        coal.setFlying(false);
        target = e;
        offset = at.subtract(e.getEntityPos());
        phase = Phase.STUCK;
        ticks = STICK;
        sound(ModSounds.SPELL_FIRE_HOT_POTATO_STICK, .75f);
    }

    private boolean pop() {
        if (!SpellCombat.damageAndReward(target, world, TrickCombat.source(owner, FireTricks.POTATO),
                (4 + pops) * ShardContent.power(coal), owner, WizardAffinity.FIRE, 2)) return false;
        BlockFireEvents.send(world, BlockFireEvents.INFERNO_HIT, at, new Vec3d(0, 1, 0), ShardContent.powered(coal));
        sound(ModSounds.SPELL_FIRE_HOT_POTATO_POP, 1.15f + .18f * pops);
        if (++pops >= POPS) return false;
        coal.setPops(pops);
        var old = SpellCombat.damageTarget(target);
        target = null;
        double hop = HOP * ShardRules.areaScale(ShardContent.powered(coal));
        double nearest = hop * hop;
        for (var other : world.getEntitiesByClass(LivingEntity.class, new Box(at, at).expand(hop),
                e -> SpellCombat.damageTarget(e) != old && FireTricks.enemy(owner, e)
                        && (e instanceof HostileEntity || e instanceof WandBoss || e instanceof ServerPlayerEntity
                        || e instanceof MobEntity mob && mob.getTarget() != null))) {
            var goal = other.getBoundingBox().getCenter();
            double distance = at.squaredDistanceTo(goal);
            if (distance > nearest || !FireTricks.clear(owner, at, goal)) continue;
            nearest = distance;
            target = other;
        }
        coal.setFlying(true);
        if (target == null) {
            phase = Phase.RETURN;
            ticks = 40;
        } else {
            phase = Phase.HOP;
            ticks = 0;
            hopStart = at;
            // Lock both to the launch distance so moving the landing point can't restart the arc.
            double distance = Math.sqrt(nearest);
            hopHeight = 3.2 + .12 * distance;
            hopTicks = MIN_HOP_TICKS + (int) Math.round(Math.max(0, distance - SHORT_HOP_BLOCKS) * EXTRA_TICKS_PER_BLOCK);
        }
        return true;
    }

    private void sound(net.minecraft.sound.SoundEvent sound, float pitch) {
        world.playSound(null, BlockPos.ofFloored(at), sound, SoundCategory.PLAYERS, .55f, pitch);
    }
}
