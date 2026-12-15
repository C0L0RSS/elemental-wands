package com.anton.elementalwands.util;

import com.anton.elementalwands.shard.ShardContent;
import com.anton.elementalwands.shard.ShardRules;
import com.anton.elementalwands.shard.StoneGlints;
import com.anton.elementalwands.arena.GuardianArenaManager;
import com.anton.elementalwands.data.*;
import com.anton.elementalwands.entity.*;
import com.anton.elementalwands.item.AbstractWandItem;
import com.anton.elementalwands.party.WandAllies;
import com.anton.elementalwands.registry.*;
import com.anton.elementalwands.registry.ModSounds;
import net.fabricmc.fabric.api.event.lifecycle.v1.*;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.damage.DamageType;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.*;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.*;
import net.minecraft.world.RaycastContext;
import java.util.*;

/** A widening, surface-following wave. No world blocks are replaced or left behind. */
public final class FaultlineManager {
    private static final RegistryKey<DamageType> DAMAGE = RegistryKey.of(RegistryKeys.DAMAGE_TYPE,
            Identifier.of("elementalwands", "faultline"));
    public static final int CRACK_TICKS = 60;
    public static final float CRACK_BONUS = 4;
    private record Pair(PlayerEntity owner, LivingEntity target) {}
    private record Crack(ServerWorld world, long until) {
        boolean active(Pair pair) {
            return world.getTime() < until && pair.owner.getEntityWorld() == world && pair.target.getEntityWorld() == world
                    && pair.owner.isAlive() && !pair.owner.isSpectator() && pair.target.isAlive()
                    && EWAttachments.getAffinity(pair.owner) == WizardAffinity.STONE;
        }
    }
    private static final Map<Pair, Crack> CRACKS = new HashMap<>();
    private static final List<Wave> WAVES = new ArrayList<>();
    private static final class Wave {
        final ServerPlayerEntity owner;
        final ServerWorld world;
        final Vec3d origin, forward, right;
        final boolean powered;
        final Vec3d[] previous = new Vec3d[9];
        final Set<UUID> hits = new HashSet<>();
        final List<FaultlineSpikeEntity> visuals = new ArrayList<>();
        int age;
        Wave(ServerPlayerEntity player) {
            owner = player; world = player.getEntityWorld(); origin = player.getEntityPos();
            powered = ShardContent.spend(player, StoneTechniqueRules.FAULTLINE);
            double angle = Math.toRadians(player.getYaw());
            forward = new Vec3d(-Math.sin(angle), 0, Math.cos(angle)); right = new Vec3d(forward.z, 0, -forward.x);
            Arrays.fill(previous, origin);
        }
    }
    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            CRACKS.entrySet().removeIf(entry -> !entry.getValue().active(entry.getKey()));
            WAVES.removeIf(w -> !tick(w));
        });
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            WAVES.forEach(FaultlineManager::clear);
            WAVES.clear();
            CRACKS.clear();
        });
    }
    public static boolean cracked(PlayerEntity owner, LivingEntity target) {
        Pair pair = new Pair(owner, target);
        Crack crack = CRACKS.get(pair);
        return crack != null && crack.active(pair);
    }
    public static void consumeCrack(PlayerEntity owner, LivingEntity target) {
        CRACKS.remove(new Pair(owner, target));
    }
    public static void cast(ServerPlayerEntity player) {
        if (!player.isAlive() || player.isSpectator() || EWAttachments.getAffinity(player)!=WizardAffinity.STONE
                || !(player.getMainHandStack().getItem() instanceof AbstractWandItem)
                || !WandProgression.owns(player,WandSpells.find(StoneTechniqueRules.FAULTLINE))
                || !WandLoadouts.get(player).contains(StoneTechniqueRules.FAULTLINE)
                || !GuardianArenaManager.canCast(player) || StoneChargeManager.active(player)
                || HollowPurpleChargeManager.isCharging(player.getEntityWorld(),player)) return;
        if (!AbstractWandItem.tryStartCooldown(player.getEntityWorld(), player, player.getMainHandStack(),
                StoneTechniqueRules.FAULTLINE, StoneTechniqueRules.FAULT_COOLDOWN)) return;
        WAVES.add(new Wave(player));
        player.getEntityWorld().playSound(null, player.getBlockPos(), ModSounds.SPELL_STONE_FAULTLINE_CAST, SoundCategory.PLAYERS, 1, 1f);
    }
    /** A small vertical search accepts leaf canopies and water tops, not tall walls or distant cave floors. */
    public static Vec3d surface(ServerWorld world, ServerPlayerEntity owner, Vec3d previous, double x, double z) {
        Vec3d top = new Vec3d(x, previous.y + 1.05, z);
        if (!world.isChunkLoaded(BlockPos.ofFloored(top))) return null;
        var hit = world.raycast(new RaycastContext(top, top.add(0, -2.6, 0), RaycastContext.ShapeType.COLLIDER,
                RaycastContext.FluidHandling.ANY, owner));
        if (hit.getType() == HitResult.Type.MISS || hit.getSide() != Direction.UP) return null;
        Vec3d at = hit.getPos();
        if (!world.getFluidState(BlockPos.ofFloored(at.add(0, -.05, 0))).isEmpty()
                && !world.getFluidState(BlockPos.ofFloored(at.add(0, -.05, 0))).isIn(net.minecraft.registry.tag.FluidTags.WATER)) return null;
        // Check overhead crossing at the higher surface, then the endpoint's clearance.
        double height = Math.max(previous.y, at.y) + .65;
        if (world.raycast(new RaycastContext(new Vec3d(previous.x,height,previous.z), new Vec3d(at.x,height,at.z),
                RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, owner)).getType() != HitResult.Type.MISS) return null;
        if (!world.isSpaceEmpty(owner, new Box(at.add(-.18,.05,-.18), at.add(.18,.8,.18)))) return null;
        return at;
    }
    private static boolean tick(Wave wave) {
        var owner = wave.owner;
        if (!owner.isAlive() || owner.isDisconnected() || owner.isSpectator() || owner.getEntityWorld() != wave.world
                || !GuardianArenaManager.canCast(owner)) { clear(wave); return false; }
        int age = wave.age++;
        if (age < StoneTechniqueRules.WINDUP) {
            if (wave.powered && age == 0)
                StoneGlints.shoulders(wave.world, wave.origin.add(wave.forward).add(0,.18,0), wave.forward, 1.25);
            for (int i = 1; i <= 5; i++) {
                Vec3d at = wave.origin.add(wave.forward.multiply(i*1.7));
                wave.world.spawnParticles(ModParticles.STONE_FAULT, at.x, at.y+.08, at.z, 1, i*.15, .02, .1, 0);
            }
            return true;
        }
        int firstRow = (age - StoneTechniqueRules.WINDUP) * StoneTechniqueRules.FAULT_ROWS_PER_TICK;
        if (firstRow >= StoneTechniqueRules.FAULT_ROWS) {
            int travelTicks = (StoneTechniqueRules.FAULT_ROWS + StoneTechniqueRules.FAULT_ROWS_PER_TICK - 1)
                    / StoneTechniqueRules.FAULT_ROWS_PER_TICK;
            return age < StoneTechniqueRules.WINDUP + travelTicks + FaultlineSpikeEntity.LIFE;
        }
        // Visit every intermediate surface even when several rows erupt in the same tick.
        for (int row = firstRow; row < Math.min(firstRow + StoneTechniqueRules.FAULT_ROWS_PER_TICK,
                StoneTechniqueRules.FAULT_ROWS); row++) eruptRow(wave, row);
        return true;
    }
    private static void eruptRow(Wave wave, int row) {
        var owner = wave.owner;
        double reach = ShardRules.areaScale(wave.powered);
        double depth = row + 1, halfWidth = (1 + 3 * depth / StoneTechniqueRules.FAULT_ROWS) * reach;
        double radius = .55 * reach;
        Vec3d lastVisual = null;
        for (int lane = 0; lane < 9; lane++) {
            Vec3d prior = wave.previous[lane];
            if (prior == null) continue;
            Vec3d horizontal = wave.origin.add(wave.forward.multiply(depth)).add(wave.right.multiply((lane-4)/4.0*halfWidth));
            Vec3d at = surface(wave.world, owner, prior, horizontal.x, horizontal.z);
            wave.previous[lane] = at; // A blocked lane cannot reappear behind a wall or across a gap.
            if (at == null || !GuardianArenaManager.canTeleport(owner, wave.world, at.add(0,.05,0))) continue;
            TrickCombat.sweep(owner, at, at, .58 * reach);
            if (lastVisual == null || at.subtract(lastVisual).horizontalLength() >= .85) {
                var spike = new FaultlineSpikeEntity(ModEntities.FAULTLINE_SPIKE, wave.world);
                spike.refreshPositionAndAngles(at.x, at.y, at.z, lane*37+row*19, 0); spike.begin();
                ShardContent.power(spike, wave.powered);
                wave.world.spawnEntity(spike); wave.visuals.add(spike); lastVisual = at;
            }
            wave.world.spawnParticles(ModParticles.STONE_DUST, at.x, at.y+.12, at.z, 3, .3,.08,.3,.025);
            for (LivingEntity target : wave.world.getEntitiesByClass(LivingEntity.class,
                    new Box(at.add(-radius,-.15,-radius), at.add(radius,1.25 * reach,radius)),
                    e -> e.isAlive() && !e.isSpectator() && !(e instanceof ArmorStandEntity) && !WandAllies.protectedFrom(owner,e))) {
                LivingEntity victim = (LivingEntity) SpellCombat.damageTarget(target);
                if (wave.hits.contains(victim.getUuid())) continue;
                if (wave.world.raycast(new RaycastContext(at.add(0,.5,0),target.getEntityPos().add(0,.5,0),
                        RaycastContext.ShapeType.COLLIDER,RaycastContext.FluidHandling.NONE,owner)).getType()!=HitResult.Type.MISS) continue;
                wave.hits.add(victim.getUuid());
                var type = wave.world.getRegistryManager().getOrThrow(RegistryKeys.DAMAGE_TYPE).getOrThrow(DAMAGE);
                var hit = SpellCombat.damageWithResult(victim, wave.world, new DamageSource(type, owner), 4 * ShardRules.multiplier(wave.powered), owner, WizardAffinity.STONE);
                SpellCombat.rewardDamage(hit, owner, WizardAffinity.STONE, 5);
                if (hit.healthLost() > 0 && victim.isAlive())
                    CRACKS.put(new Pair(owner, victim), new Crack(wave.world, wave.world.getTime() + CRACK_TICKS));
                if (hit.accepted() && !(victim instanceof WandBoss)) StoneChargeManager.interrupt(victim, wave.forward);
            }
        }
        if (row%3==0) wave.world.playSound(null,BlockPos.ofFloored(wave.origin.add(wave.forward.multiply(depth))),
                ModSounds.SPELL_STONE_FAULTLINE_ERUPT,SoundCategory.PLAYERS,.65f,1f);
    }
    private static void clear(Wave wave) { wave.visuals.forEach(FaultlineSpikeEntity::discard); }
    private FaultlineManager() {}
}
