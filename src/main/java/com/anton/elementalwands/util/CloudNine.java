package com.anton.elementalwands.util;

import com.anton.elementalwands.arena.GuardianArenaManager;
import com.anton.elementalwands.church.GuardianChurchManager;
import com.anton.elementalwands.item.AbstractWandItem;
import com.anton.elementalwands.registry.ModSounds;
import com.anton.elementalwands.registry.ModSpellBlocks;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.FarmlandBlock;
import net.minecraft.entity.LivingEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

/** Each remaining block drizzles straight down to the first surface. No water source is created. */
final class CloudNine {
    private static final int LIFETIME = 100, DRIZZLE_RANGE = 12;
    private final ServerWorld world;
    private final TemporaryBlockManager.TemporaryPlacement placement;
    private final long started;

    private CloudNine(ServerWorld world, TemporaryBlockManager.TemporaryPlacement placement) {
        this.world = world;
        this.placement = placement;
        started = world.getTime();
    }

    static CloudNine cast(ServerPlayerEntity p) {
        ServerWorld world = p.getEntityWorld();
        if (p.isOnGround() || p.hasVehicle() || p.isTouchingWater() || p.isInLava()) {
            p.sendMessage(Text.literal("Use Cloud Nine in the air"), true);
            return null;
        }
        if (!AbstractWandItem.canStartCooldown(world, p, p.getMainHandStack(), WindTricks.CLOUD, WindTricks.CLOUD_COOLDOWN))
            return null;
        var cloud = new CloudNine(world, TemporaryBlockManager.startPlacement(world, LIFETIME, p.getUuid()));
        BlockPos center = p.getBlockPos().down();
        if (!cloud.place(p, center)) {
            p.sendMessage(Text.literal("Cloud Nine needs open air underfoot"), true);
            return null;
        }
        if (!AbstractWandItem.tryStartCooldown(world, p, p.getMainHandStack(), WindTricks.CLOUD, WindTricks.CLOUD_COOLDOWN)) {
            cloud.end();
            return null;
        }
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++)
            if (dx != 0 || dz != 0) cloud.place(p, center.add(dx, 0, dz));

        p.fallDistance = 0;
        var v = p.getVelocity();
        if (v.y < 0) {
            p.setVelocity(v.x, 0, v.z);
            p.velocityModified = true;
        }
        BlockWindEvents.send(world, BlockWindEvents.CLOUD, p.getId(), Vec3d.ofBottomCenter(center.up()), Vec3d.ZERO, LIFETIME);
        world.playSound(null, center, ModSounds.SPELL_WIND_UPDRAFT_CAST, SoundCategory.PLAYERS, .65f, 1.35f);
        return cloud;
    }

    /** Only air, never terrain. The cloud may float above a protected fight floor like other temporary spells. */
    private boolean place(ServerPlayerEntity player, BlockPos cell) {
        return world.isInBuildLimit(cell) && world.isChunkLoaded(cell) && world.getWorldBorder().contains(cell)
                && world.canEntityModifyAt(player, cell) && !world.getServer().isSpawnProtected(world, cell, player)
                && !GuardianArenaManager.protectedBlock(world, cell) && !GuardianChurchManager.protectedBlock(world, cell)
                && !TemporaryBlockManager.isTracked(world, cell)
                && TemporaryBlockManager.placeTemporaryBlock(world, placement, cell,
                        ModSpellBlocks.CLOUD_NINE.getDefaultState(), BlockState::isAir);
    }

    boolean tick(ServerPlayerEntity owner) {
        long age = world.getTime() - started;
        if (age >= LIFETIME) { end(); return false; }
        if (age % 5 != 0) return true;
        var cells = TemporaryBlockManager.placementPositions(world, placement);
        if (cells.isEmpty()) { end(); return false; }
        for (var cell : cells) {
            Vec3d rain = Vec3d.ofCenter(cell);
            world.spawnParticles(ParticleTypes.FALLING_WATER, rain.x, rain.y, rain.z, 2, .25, .04, .25, .01);
            if (age % 10 == 0) drizzle(owner, cell);
        }
        return true;
    }

    private void drizzle(ServerPlayerEntity owner, BlockPos cell) {
        BlockPos end = cell;
        for (int i = 1; i <= DRIZZLE_RANGE; i++) {
            BlockPos pos = cell.down(i);
            if (!world.isInBuildLimit(pos)) break;
            BlockState state = world.getBlockState(pos);
            if (state.isOf(Blocks.FARMLAND)) {
                if (state.get(FarmlandBlock.MOISTURE) < FarmlandBlock.MAX_MOISTURE && FireTricks.canEdit(owner, pos))
                    world.setBlockState(pos, state.with(FarmlandBlock.MOISTURE, FarmlandBlock.MAX_MOISTURE), Block.NOTIFY_LISTENERS);
                break;
            }
            if (!state.getCollisionShape(world, pos).isEmpty() || !state.getFluidState().isEmpty()) break;
            end = pos;
            if ((state.isOf(Blocks.FIRE) || state.isOf(Blocks.SOUL_FIRE)) && FireTricks.canEdit(owner, pos)
                    && PlayerBlockBreakEvents.BEFORE.invoker().beforeBlockBreak(world, owner, pos, state, null))
                world.removeBlock(pos, false);
        }
        if (cell.equals(end)) return;
        TrickCombat.sweep(owner, Vec3d.ofBottomCenter(cell), Vec3d.ofBottomCenter(end), .65);
        Box column = new Box(end).union(new Box(cell));
        for (var entity : world.getEntitiesByClass(LivingEntity.class, column, e -> e.isOnFire() && !e.isSpectator()))
            entity.extinguish();
    }

    void end() { TemporaryBlockManager.restoreTemporaryBlocks(world, placement); }
}
