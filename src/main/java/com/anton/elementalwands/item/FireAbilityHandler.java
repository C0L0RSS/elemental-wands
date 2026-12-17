package com.anton.elementalwands.item;

import com.anton.elementalwands.world.ReadyTerrain;
import com.anton.elementalwands.party.WandAllies;
import com.anton.elementalwands.data.WizardAffinity;
import com.anton.elementalwands.shard.ShardContent;
import com.anton.elementalwands.shard.ShardRules;

import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

import com.anton.elementalwands.entity.InfernoWaveEntity;
import com.anton.elementalwands.registry.ModSounds;
import com.anton.elementalwands.util.BlockFireEvents;
import com.anton.elementalwands.util.FireBuildManager;
import com.anton.elementalwands.util.FireTricks;
import com.anton.elementalwands.util.TrickCombat;
import com.anton.elementalwands.registry.ModSpellBlocks;
import com.anton.elementalwands.util.TemporaryBlockManager;
import com.anton.elementalwands.util.MeteorManager;
import com.anton.elementalwands.util.PyreWaveRules;
import com.anton.elementalwands.util.VanillaSpellReactions;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.NbtComponent;
import net.minecraft.nbt.NbtCompound;

import java.util.HashSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class FireAbilityHandler {

    // Secondary: Dragon's Pyre
    private static final int PYRE_GROUND_DURATION = 100; // 5 seconds
    private static final int SECONDARY_COOLDOWN_TICKS = 200; // 10 seconds
    private static final String NBT_LAST_PYRE_CAST = "LastPyreCast";
    private static final String NBT_PYRE_POWERED_BY = "ShardPoweredPyreBy";

    // Ultimate: Maximum Meteor
    private static final int METEOR_SPAWN_HEIGHT = 35;
    private static final float METEOR_EXPLOSION_POWER = 5.0f; // Ten-block blast radius; damage is independently capped by MeteorManager.

    private FireAbilityHandler() {}

    public static int getPrimaryCooldownTicks() {
        return AbstractWandItem.DEFAULT_PRIMARY_COOLDOWN_TICKS;
    }

    public static int getSecondaryCooldownTicks() {
        return SECONDARY_COOLDOWN_TICKS;
    }

    public static void inventoryTick(ItemStack stack, ServerWorld world, Entity entity, EquipmentSlot slot) {
        if ((slot == EquipmentSlot.MAINHAND || slot == EquipmentSlot.OFFHAND)
                && entity instanceof LivingEntity living) {
            // Permanent Fire Resistance while holding
            living.addStatusEffect(new StatusEffectInstance(StatusEffects.FIRE_RESISTANCE, 2, 0, false, false, true));
        }

        if (!world.isClient() && entity instanceof PlayerEntity player
                && (slot == EquipmentSlot.MAINHAND || slot == EquipmentSlot.OFFHAND)) {
            NbtComponent nbtComponent = stack.getOrDefault(DataComponentTypes.CUSTOM_DATA, NbtComponent.DEFAULT);
            NbtCompound data = nbtComponent.copyNbt();
            if (data.contains(NBT_LAST_PYRE_CAST)) {
                long lastCast = data.getLong(NBT_LAST_PYRE_CAST).orElse(0L);
                long sincePyre = world.getTime() - lastCast;
                if (sincePyre >= 0 && sincePyre <= PYRE_GROUND_DURATION) {
                    BlockPos groundPos = player.getBlockPos().down();
                    net.minecraft.block.BlockState groundState = world.getBlockState(groundPos);
                    if (groundState.isOf(ModSpellBlocks.INFERNO_FLAME)
                            || groundState.isOf(ModSpellBlocks.PYRE_COALS)
                            || groundState.isOf(ModSpellBlocks.PYRE_FLAME)
                            || world.getBlockState(player.getBlockPos()).isOf(ModSpellBlocks.INFERNO_FLAME)
                            || world.getBlockState(player.getBlockPos()).isOf(ModSpellBlocks.PYRE_FLAME)) {
                        com.anton.elementalwands.util.SpellBuffs.regeneration(player, player, WizardAffinity.FIRE,
                                data.getString(NBT_PYRE_POWERED_BY, "").equals(player.getUuidAsString()) ? 1 : 0);
                        player.addStatusEffect(
                                new StatusEffectInstance(StatusEffects.SPEED, 20, 2, false, false, true)); // Speed III
                    }
                }
            }
        }
    }

    public static void castPrimary(ServerWorld world, PlayerEntity caster, ItemStack stack) {
        if (!AbstractWandItem.tryStartCooldown(world, caster, stack, AbstractWandItem.Ability.PRIMARY, getPrimaryCooldownTicks()))
            return;

        // Spawn Inferno Wave projectile
        InfernoWaveEntity infernoWave = new InfernoWaveEntity(world, caster);
        if (!ShardContent.spawnCast(infernoWave, caster, "inferno_wave")) return;
        if (caster instanceof ServerPlayerEntity player) {
            FireBuildManager.stop(player);
            FireTricks.bat(player);
        }

        // A compressed ignition just past the wand tip establishes the source of the fireball.
        Vec3d ignition = com.anton.elementalwands.util.SpellCastVisuals.burstOrigin(caster);
        BlockFireEvents.send(world, 96, BlockFireEvents.INFERNO_CAST, caster.getId(), ignition,
                caster.getRotationVec(1.0f).normalize(), Vec3d.ZERO,
                ShardContent.visualScale(infernoWave));

        // Sound effects
        world.playSound(null, caster.getBlockPos(), ModSounds.SPELL_FIRE_INFERNO_WAVE_CAST, SoundCategory.PLAYERS, 1.0f, 1.0f);
    }

    public static void castSecondary(ServerWorld world, PlayerEntity caster, ItemStack stack) {
        if (!AbstractWandItem.tryStartCooldown(world, caster, stack, AbstractWandItem.Ability.SECONDARY, getSecondaryCooldownTicks()))
            return;

        // The wall runs along the ground from the caster's feet in the direction they face, whatever their pitch;
        // the scheduler lights one slice a tick over 40 ticks. Clients trace the same path from these two vectors.
        Vec3d origin = caster.getEntityPos();
        Vec3d forward = PyreWaveRules.heading(caster.getYaw());

        PyreSchedulerEntity scheduler = new PyreSchedulerEntity(world, caster, origin, forward);
        if (!ShardContent.spawnCast(scheduler, caster, "dragons_pyre")) {
            scheduler.visualFront.discard();
            return;
        }
        if (caster instanceof ServerPlayerEntity player) FireBuildManager.stop(player);
        NbtComponent.set(DataComponentTypes.CUSTOM_DATA, stack, data -> {
            data.putLong(NBT_LAST_PYRE_CAST, world.getTime());
            if (ShardContent.powered(scheduler)) data.putString(NBT_PYRE_POWERED_BY, caster.getUuidAsString());
            else data.remove(NBT_PYRE_POWERED_BY);
        });
        BlockFireEvents.send(world, 128, BlockFireEvents.PYRE_CAST, caster.getId(), origin, forward, Vec3d.ZERO, 0,
                ShardContent.powered(scheduler));

        world.playSound(null, caster.getBlockPos(), ModSounds.SPELL_FIRE_DRAGONS_PYRE_CAST, SoundCategory.PLAYERS, 1.0f,
                1.0f);
    }

    public static void castUltimate(ServerWorld world, PlayerEntity caster, ItemStack stack) {
        if (!AbstractWandItem.trySpendUltimateCharge(world, caster, stack))
            return;

        if (caster instanceof ServerPlayerEntity player) FireBuildManager.stop(player);
        HitResult hit = AbstractWandItem.raycast(world, caster, AbstractWandItem.DEFAULT_RANGE);
        Vec3d target = MeteorManager.aimPoint(world, hit);

        MeteorManager.spawnMeteor(world, caster, target, METEOR_SPAWN_HEIGHT, METEOR_EXPLOSION_POWER);
    }

    /**
     * Scheduler for Dragon's Pyre: lights one slice of the wall's ground path a tick across 40 ticks. Each slice is
     * traced as the front reaches it ({@link PyreWaveRules}), the same way clients trace it to draw the wall.
     */
    public static class PyreSchedulerEntity extends net.minecraft.entity.MarkerEntity {
        private static final int WAVE_LENGTH = PyreWaveRules.LENGTH;
        private static final double WAVE_HALF_WIDTH = 2.5;
        private static final double WAVE_FRONT_DEPTH = 0.5;
        private static final int MAX_VISUAL_DELAY = 4;

        private final PlayerEntity caster;
        /** The caster's feet, and their facing with the pitch removed. */
        private final Vec3d origin;
        private final Vec3d forward;
        private final Vec3d right;
        private PyreWaveRules.Tracer path;
        private final Map<Integer, Map<BlockPos, Integer>> pendingFlames = new HashMap<>();
        private int tickCounter = 0;
        private com.anton.elementalwands.entity.PyreFrontEntity visualFront;
        private final Set<UUID> hitTargets = new HashSet<>();

        public PyreSchedulerEntity(ServerWorld world, PlayerEntity caster, Vec3d origin, Vec3d forward) {
            // A server-only marker cannot intercept Flashover or count as a living spell target.
            super(net.minecraft.entity.EntityType.MARKER, world);
            this.caster = caster;
            this.origin = origin;
            this.forward = forward;
            this.right = PyreWaveRules.right(forward);

            this.setPosition(caster.getX(), caster.getY(), caster.getZ());
            visualFront = new com.anton.elementalwands.entity.PyreFrontEntity(com.anton.elementalwands.registry.ModEntities.PYRE_FRONT, world);
            visualFront.setPosition(caster.getEntityPos());
            visualFront.setYaw((float)Math.toDegrees(Math.atan2(-forward.x, forward.z)));
            visualFront.setInvisible(true);
            world.spawnEntity(visualFront);
        }

        /** Only the temporary terrain is recoverable. A running wave never becomes a saved marker. */
        @Override
        public boolean shouldSave() {
            return false;
        }

        @Override
        public void tick() {
            super.tick();
            if (!(getEntityWorld() instanceof ServerWorld sw))
                return;
            if (tickCounter >= WAVE_LENGTH && visualFront != null) {
                visualFront.discard(); visualFront = null;
            }
            if (tickCounter >= WAVE_LENGTH + MAX_VISUAL_DELAY) {
                discard();
                return;
            }

            if (tickCounter < WAVE_LENGTH) {
                int currentDistance = tickCounter + 1;
                // Spawn acceptance decides the shard snapshot. Trace only once that decision has been made.
                boolean powered = ShardContent.powered(this);
                if (path == null) path = new PyreWaveRules.Tracer(PyreWaveRules.Ground.of(sw), origin, forward, powered);
                path.advance(currentDistance);

                Set<BlockPos> visited = new HashSet<>();
                Set<BlockPos> sliceBlocks = new HashSet<>();
                Map<BlockPos, Integer> flameDelayByPos = new HashMap<>();
                Vec3d centerSurface = null;
                for (int lane = 0; lane < PyreWaveRules.LANES; lane++) {
                    int y = path.ground(currentDistance, lane);
                    if (y == PyreWaveRules.NONE) continue;
                    BlockPos p = PyreWaveRules.column(origin, forward, currentDistance, lane).withY(y);
                    net.minecraft.block.BlockState groundState = sw.getBlockState(p);
                    // A candle cake can form the floor. A campfire or candle sits in the space above it.
                    if (visited.add(p)) VanillaSpellReactions.ignite(sw, caster, p);
                    if (visited.add(p.up())) VanillaSpellReactions.ignite(sw, caster, p.up());
                    // Do not swap out a plant's support before the temporary flame can preserve it.
                    var above = sw.getBlockState(p.up());
                    if (groundState.isSolidBlock(sw, p) && (above.isAir() || above.isOf(ModSpellBlocks.PYRE_FLAME)
                            || above.isOf(ModSpellBlocks.INFERNO_FLAME))) sliceBlocks.add(p);
                    if (!groundState.hasBlockEntity()
                            && !groundState.isOf(Blocks.OBSIDIAN)
                            && !groundState.isOf(Blocks.BEDROCK)) {
                        int delay = Math.min(MAX_VISUAL_DELAY,
                                (int) Math.round(Math.abs(PyreWaveRules.lateral(lane)) * 2.0));
                        flameDelayByPos.merge(p.up(), delay, Math::min);
                    }
                    if (lane == PyreWaveRules.LANES / 2) {
                        centerSurface = new Vec3d(p.getX() + 0.5, p.getY() + 1.22, p.getZ() + 0.5);
                    }
                }

                TemporaryBlockManager.placeTrackedTemporaryBlocks(sw, sliceBlocks,
                        ModSpellBlocks.PYRE_COALS.getDefaultState(),
                        PYRE_GROUND_DURATION,
                        state -> !state.hasBlockEntity() && !state.isOf(Blocks.OBSIDIAN)
                                && !state.isOf(Blocks.BEDROCK), caster.getUuid(), powered);

                for (Map.Entry<BlockPos, Integer> entry : flameDelayByPos.entrySet()) {
                    if (caster instanceof ServerPlayerEntity player && player.getEntityWorld() == sw
                            && player.isAlive() && !player.isRemoved() && !player.isDisconnected()) {
                        Vec3d flame = Vec3d.ofBottomCenter(entry.getKey()).add(0, .04, 0);
                        TrickCombat.sweep(player, flame, flame, .6);
                    }
                    int delay = entry.getValue();
                    pendingFlames.computeIfAbsent(tickCounter + delay, _tick -> new HashMap<>())
                            .merge(entry.getKey(), PYRE_GROUND_DURATION - delay, Math::max);
                }

                if (visualFront != null) {
                    visualFront.setInvisible(centerSurface == null);
                    if (centerSurface != null) visualFront.setPosition(centerSurface.add(0, -.22, 0));
                }

                // Damage is authoritative at the full-width front; only the fire model fan-out is delayed.
                // It measures along the ground, at any height, and only where the fire is lit: a wall stops it.
                double halfWidth = WAVE_HALF_WIDTH * ShardRules.areaScale(powered);
                Vec3d front = origin.add(forward.multiply(currentDistance));
                List<LivingEntity> targets = sw.getEntitiesByClass(LivingEntity.class,
                        new net.minecraft.util.math.Box(front, front).expand(halfWidth + WAVE_FRONT_DEPTH, WAVE_LENGTH, halfWidth + WAVE_FRONT_DEPTH),
                        e -> !WandAllies.protectedFrom(caster, e) && e.isAlive() && !e.isSpectator());
                for (LivingEntity target : targets) {
                    if (hitTargets.contains(target.getUuid()))
                        continue;

                    Vec3d toTarget = target.getEntityPos().subtract(origin);
                    double distForward = toTarget.dotProduct(forward);
                    double side = toTarget.dotProduct(right);

                    if (distForward >= currentDistance - WAVE_FRONT_DEPTH
                            && distForward <= currentDistance + WAVE_FRONT_DEPTH
                            && Math.abs(side) <= halfWidth
                            && path.covers(currentDistance, target.getEntityPos(), side)) {
                        com.anton.elementalwands.util.SpellCombat.damageAndReward(target, sw,
                                sw.getDamageSources().playerAttack(caster), 6.0f * ShardContent.power(this), caster, WizardAffinity.FIRE);
                        com.anton.elementalwands.util.SpellCombat.ignite(target,caster,5);
                        hitTargets.add(target.getUuid());
                        BlockFireEvents.send(sw, BlockFireEvents.PYRE_HIT,
                                new Vec3d(target.getX(), target.getBodyY(0.55), target.getZ()), forward, powered);
                    }
                }
            }

            igniteScheduledFlames(sw);
            tickCounter++;
        }

        private void igniteScheduledFlames(ServerWorld world) {
            Map<BlockPos, Integer> due = pendingFlames.remove(tickCounter);
            if (due == null || due.isEmpty()) {
                return;
            }

            for (Map.Entry<BlockPos, Integer> entry : due.entrySet()) {
                BlockPos pos = entry.getKey();
                if (!ReadyTerrain.at(world, pos)) continue;
                TemporaryBlockManager.placeTemporaryBlocks(
                        world,
                        List.of(pos),
                        ModSpellBlocks.PYRE_FLAME.getDefaultState(),
                        entry.getValue(),
                        state -> state.isAir()
                                || (state.isReplaceable()
                                        && !state.isOf(ModSpellBlocks.INFERNO_FLAME)
                                        && !state.isOf(ModSpellBlocks.PYRE_FLAME)));
            }
        }
    }
}
