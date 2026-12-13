package com.anton.elementalwands.mixin;

import com.anton.elementalwands.util.FireTricks;
import net.minecraft.block.TntBlock;
import net.minecraft.entity.Entity;
import net.minecraft.entity.TntEntity;
import net.minecraft.world.explosion.Explosion;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Pass allied protection down the chain even if the original player has disconnected. */
@Mixin(TntBlock.class)
public abstract class PowderChainMixin {
    @ModifyArg(method = "onDestroyedByExplosion", index = 0, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/world/ServerWorld;spawnEntity(Lnet/minecraft/entity/Entity;)Z"))
    private Entity ew$inheritPowder(Entity child, @com.llamalad7.mixinextras.sugar.Local(argsOnly = true) Explosion explosion) {
        if (explosion.getEntity() instanceof TntEntity parent) {
            var caster = parent.getAttached(FireTricks.POWDER_OWNER);
            if (caster != null) child.setAttached(FireTricks.POWDER_OWNER, caster);
        }
        return child;
    }
}
