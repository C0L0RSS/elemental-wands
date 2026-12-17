package com.anton.elementalwands.mixin;

import com.anton.elementalwands.church.GuardianChurchManager;
import com.anton.elementalwands.util.WandUtils;
import net.minecraft.world.explosion.ExplosionImpl;
import net.minecraft.util.math.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import java.util.List;

@Mixin(ExplosionImpl.class)
public abstract class GuardianChurchExplosionMixin {
    // Lithium can supply the blast list at the return of getBlocksToDestroy.
    // Filter the completed list once, before destruction and fire both use it.
    @ModifyExpressionValue(method = "explode", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/explosion/ExplosionImpl;getBlocksToDestroy()Ljava/util/List;"))
    private List<BlockPos> elementalwands$keepWard(List<BlockPos> blocks) {
        var world = ((ExplosionImpl) (Object) this).getWorld();
        if (WandUtils.realmKeepsTerrain(world)) return new java.util.ArrayList<>();
        var allowed = new java.util.ArrayList<BlockPos>(blocks.size());
        for (BlockPos pos : blocks) {
            if (!GuardianChurchManager.protectedBlock(world, pos)) allowed.add(pos);
        }
        return allowed;
    }
}
