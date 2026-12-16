package com.anton.elementalwands.util;

import com.anton.elementalwands.registry.ModSounds;
import com.anton.elementalwands.data.WizardAffinity;
import com.anton.elementalwands.shard.ShardRules;
import java.util.*;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.block.Blocks;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.TntEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.*;
import net.minecraft.world.GameRules;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.event.GameEvent;

/** A temporary fuse. Each sample sits on the actual collision surface and never replaces a block. */
final class PowderTrail {
    private static final int LAY_TICKS = 120, FADE_TICKS = 240;
    private static final double SPACING = .375, LIMIT = 24;
    final ServerPlayerEntity owner;
    final ServerWorld world;
    private final boolean powered;
    private final List<Vec3d> points = new ArrayList<>();
    private final BitSet cuts = new BitSet();
    private final Set<UUID> hits = new HashSet<>();
    private final Map<UUID,Integer> flashContacts = new HashMap<>();
    private int age, cursor = -1;
    private boolean stopped;
    private double length;

    PowderTrail(ServerPlayerEntity owner, Vec3d start, boolean powered) {
        this.owner = owner;
        this.powered = powered;
        world = owner.getEntityWorld();
        points.add(start);
        show(BlockFireEvents.POWDER, 0);
        world.playSound(null, owner.getBlockPos(), ModSounds.SPELL_FIRE_POWDER_TRAIL_LAY, SoundCategory.PLAYERS, .45f, 1f);
    }

    private void show(int kind, int index) {
        BlockFireEvents.send(world, 56, kind, owner.getId(), points.get(Math.max(0, index)), Vec3d.ZERO, Vec3d.ZERO, index, powered);
    }

    void clearVisuals() { show(BlockFireEvents.POWDER, -1); }

    static Vec3d floor(ServerPlayerEntity p, Vec3d feet) {
        var world = p.getEntityWorld();
        if (!world.isChunkLoaded(BlockPos.ofFloored(feet)) || !world.getWorldBorder().contains(BlockPos.ofFloored(feet))) return null;
        var hit = world.raycast(new RaycastContext(feet.add(0, .32, 0), feet.add(0, -1.55, 0),
                RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.ANY, p));
        if (hit.getType() == HitResult.Type.MISS || hit.getSide() != Direction.UP
                || !world.getFluidState(hit.getBlockPos()).isEmpty()) return null;
        return hit.getPos().add(0, .045, 0);
    }

    private void lay() {
        Vec3d last = points.getLast(), feet = owner.getEntityPos();
        double moved = last.subtract(feet).horizontalLength();
        if (moved < SPACING) return;
        if (moved > 2.5 || Math.abs(last.y - feet.y) > 2) { stopped = true; return; }
        int steps = (int) (moved / SPACING);
        for (int i = 1; i <= steps; i++) {
            Vec3d next = floor(owner, last.lerp(feet, i * SPACING / moved));
            Vec3d prev = points.getLast();
            if (next == null || Math.abs(next.y - prev.y) > 1.01 || length + SPACING > LIMIT) {
                stopped = true;
                return;
            }
            // A single step is fine, but a solid wall must not conduct the fuse.
            double y = Math.max(prev.y, next.y) + .05;
            if (!FireTricks.clear(owner, new Vec3d(prev.x, y, prev.z), new Vec3d(next.x, y, next.z))) {
                stopped = true;
                return;
            }
            points.add(next);
            show(BlockFireEvents.POWDER, points.size() - 1);
            length += SPACING;
        }
    }

    boolean burning() { return cursor >= 0; }

    void ignite() {
        cursor = points.size();
        world.playSound(null, BlockPos.ofFloored(points.getLast()), ModSounds.SPELL_FIRE_POWDER_TRAIL_SPARK,
                SoundCategory.PLAYERS, .85f, 1f);
    }

    void cut(ServerPlayerEntity caster, Vec3d from, Vec3d to, double radius) {
        Vec3d delta = to.subtract(from);
        double lenSq = delta.lengthSquared(), reach = radius + SPACING * .55 * ShardRules.areaScale(powered);
        boolean sounded = false;
        for (int i = 0; i < (burning() ? cursor : points.size()); i++) {
            if (cuts.get(i)) continue;
            var at = points.get(i);
            var closest = lenSq < 1e-8 ? from : from.add(delta.multiply(Math.clamp(at.subtract(from).dotProduct(delta) / lenSq, 0, 1)));
            if (closest.squaredDistanceTo(at) > reach * reach || !FireTricks.clear(caster, closest, at)) continue;
            cuts.set(i);
            show(BlockFireEvents.POWDER_CUT, i);
            if (!sounded) world.playSound(null, BlockPos.ofFloored(at), ModSounds.SPELL_FIRE_POWDER_TRAIL_FIZZLE,
                    SoundCategory.PLAYERS, .35f, 1f);
            sounded = true;
        }
    }

    boolean tick() {
        age++;
        if (!burning()) {
            if (age >= FADE_TICKS) return false;
            if (!stopped && age <= LAY_TICKS) lay();
        }
        // Refresh for late arrivals. Clients keep one small mesh per fuse, including the gaps.
        for (int i = age % 16; i < (burning() ? cursor : points.size()); i += 16) {
            if (cuts.get(i)) continue;
            Vec3d at = points.get(i);
            if (world.isChunkLoaded(BlockPos.ofFloored(at)))
                show(BlockFireEvents.POWDER, i);
        }
        if (!burning()) return true;
        // Light the newest end first, so someone retreating can send the flame back at a pursuer.
        for (int step = 0; step < 2 && cursor > 0; step++) {
            Vec3d at = points.get(--cursor);
            Vec3d ground = floor(owner, at);
            if (cuts.get(cursor) || ground == null || ground.squaredDistanceTo(at) > .01) return false;
            burn(at);
        }
        return cursor > 0;
    }

    private void burn(Vec3d at) {
        show(BlockFireEvents.POWDER_BURN, cursor);
        if (cursor % 6 == 0) world.playSound(null, BlockPos.ofFloored(at), ModSounds.SPELL_FIRE_POWDER_TRAIL_BURN,
                SoundCategory.PLAYERS, .5f, 1f);
        Vec3d origin = at.add(0, .4, 0);
        double reach = FireBuildRules.powderRadius(powered);
        for (var target : world.getEntitiesByClass(LivingEntity.class, Box.of(origin, reach * 2, 2, reach * 2),
                e -> FireTricks.enemy(owner, e))) {
            UUID health = SpellCombat.damageTarget(target).getUuid();
            if (hits.contains(health) || target.getBoundingBox().squaredMagnitude(origin) > reach * reach
                    || !FireTricks.clear(owner, origin, target.getBoundingBox().getCenter())) continue;
            hits.add(health);
            if (SpellCombat.damageAndReward(target, world, TrickCombat.source(owner, FireTricks.TRAIL),
                    6 * ShardRules.multiplier(powered), owner, WizardAffinity.FIRE, 3)) SpellCombat.ignite(target, owner, 2);
        }
        // The wider burst affects foes. Ember and TNT contact stay tied to the physical fuse.
        FlashoverManager.lightAt(owner, origin, flashContacts);
        if (SpellBlockProtection.POWDER_TRAIL.enabled(world) || !world.getGameRules().getBoolean(GameRules.TNT_EXPLODES)) return;
        BlockPos cell = BlockPos.ofFloored(at);
        for (var side : Direction.values()) {
            BlockPos pos = cell.offset(side);
            if (world.isChunkLoaded(pos) && world.getBlockState(pos).isOf(Blocks.TNT)
                    && new Box(pos).squaredMagnitude(at) <= .36) prime(pos, at);
        }
    }

    private void prime(BlockPos pos, Vec3d at) {
        if (!FireTricks.canEdit(owner, pos) || !PlayerBlockBreakEvents.BEFORE.invoker()
                .beforeBlockBreak(world, owner, pos, world.getBlockState(pos), null)) return;
        var hit = world.raycast(new RaycastContext(at, pos.toCenterPos(), RaycastContext.ShapeType.COLLIDER,
                RaycastContext.FluidHandling.NONE, owner));
        if (!hit.getBlockPos().equals(pos)) return;
        var tnt = new TntEntity(world, pos.getX() + .5, pos.getY(), pos.getZ() + .5, owner);
        tnt.setAttached(FireTricks.POWDER_OWNER, owner.getUuid());
        if (!world.spawnEntity(tnt)) return;
        if (!world.getBlockState(pos).isOf(Blocks.TNT) || !world.removeBlock(pos, false)) { tnt.discard(); return; }
        world.playSound(null, pos, ModSounds.SPELL_FIRE_POWDER_TRAIL_PRIME, SoundCategory.BLOCKS, 1, 1);
        world.emitGameEvent(owner, GameEvent.PRIME_FUSE, pos);
    }
}
