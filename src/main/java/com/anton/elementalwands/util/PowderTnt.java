package com.anton.elementalwands.util;

import com.anton.elementalwands.data.WizardAffinity;
import com.anton.elementalwands.party.WandExplosionBehavior;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.block.BlockState;
import net.minecraft.fluid.FluidState;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.BlockView;
import net.minecraft.world.explosion.Explosion;
import net.minecraft.world.explosion.ExplosionBehavior;

/** Protect claimed and encounter blocks from splash even when the fuse started outside them. */
public final class PowderTnt {
    private PowderTnt() {}

    public static ExplosionBehavior behavior(ServerWorld world, UUID owner, ExplosionBehavior vanilla) {
        // A fuse primed before protection was enabled can still be ticking, even across a restart.
        boolean protectedBlocks = SpellBlockProtection.POWDER_TRAIL.enabled(world);
        return new WandExplosionBehavior(world, owner, new ExplosionBehavior() {
            final Map<BlockPos,Boolean> allowed = new HashMap<>();
            @Override public Optional<Float> getBlastResistance(Explosion e, BlockView view, BlockPos pos,
                                                                BlockState state, FluidState fluid) {
                return vanilla == null ? super.getBlastResistance(e, view, pos, state, fluid)
                        : vanilla.getBlastResistance(e, view, pos, state, fluid);
            }
            @Override public boolean canDestroyBlock(Explosion e, BlockView view, BlockPos pos, BlockState state, float power) {
                if (protectedBlocks) return false;
                if (vanilla != null && !vanilla.canDestroyBlock(e, view, pos, state, power)) return false;
                if (state.isAir()) return true;
                // The explosion visits each cell along many rays. Ask protection hooks once per block.
                return allowed.computeIfAbsent(pos.toImmutable(), cell ->
                        world.getPlayerByUuid(owner) instanceof ServerPlayerEntity p && FireTricks.canEdit(p, cell)
                                && PlayerBlockBreakEvents.BEFORE.invoker().beforeBlockBreak(world, p,
                                        cell, state, world.getBlockEntity(cell)));
            }
        }, WizardAffinity.FIRE);
    }
}
