package com.anton.elementalwands.mixin;

import com.anton.elementalwands.util.FireTricks;
import com.anton.elementalwands.util.PowderTnt;
import net.minecraft.entity.TntEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.world.explosion.ExplosionBehavior;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Preserve vanilla fuse, owner and physics, applying protection only to a Powder Trail detonation. */
@Mixin(TntEntity.class)
public abstract class PowderTntMixin {
    @ModifyArg(method = "explode", index = 2, at = @At(value = "INVOKE", target = "Lnet/minecraft/world/World;createExplosion(Lnet/minecraft/entity/Entity;Lnet/minecraft/entity/damage/DamageSource;Lnet/minecraft/world/explosion/ExplosionBehavior;DDDFZLnet/minecraft/world/World$ExplosionSourceType;)V"))
    private ExplosionBehavior ew$powderBlast(ExplosionBehavior vanilla) {
        var tnt = (TntEntity) (Object) this;
        var caster = tnt.getAttached(FireTricks.POWDER_OWNER);
        return caster != null && tnt.getEntityWorld() instanceof ServerWorld world
                ? PowderTnt.behavior(world, caster, vanilla) : vanilla;
    }
}
