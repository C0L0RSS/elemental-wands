package com.anton.elementalwands.mixin;

import net.minecraft.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Vanilla compares against this amount for the duration of timeUntilRegen. */
@Mixin(LivingEntity.class)
public interface LivingHurtWindowAccessor {
    @Accessor("lastDamageTaken") float elementalwands$getLastDamageTaken();
    @Accessor("lastDamageTaken") void elementalwands$setLastDamageTaken(float damage);
}
