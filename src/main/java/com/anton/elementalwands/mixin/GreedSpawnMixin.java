package com.anton.elementalwands.mixin;

import com.anton.elementalwands.greed.GreedSpread;
import net.minecraft.entity.EntityData;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.world.LocalDifficulty;
import net.minecraft.world.ServerWorldAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Greed: the one place a mob's spawn reason is known, so a natural spawn can roll for greed (GreedSpread). */
@Mixin(MobEntity.class)
abstract class GreedSpawnMixin {
    @Inject(method = "initialize", at = @At("RETURN"))
    private void elementalwands$rollGreed(ServerWorldAccess world, LocalDifficulty difficulty, SpawnReason reason,
                                          EntityData data, CallbackInfoReturnable<EntityData> cir) {
        GreedSpread.onInitialize((MobEntity) (Object) this, world, reason);
    }
}
