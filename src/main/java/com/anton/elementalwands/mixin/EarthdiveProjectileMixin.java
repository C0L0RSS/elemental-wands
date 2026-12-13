package com.anton.elementalwands.mixin;

import com.anton.elementalwands.util.StoneTricks;
import com.anton.elementalwands.util.Starlings;
import net.minecraft.entity.player.PlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PlayerEntity.class)
public abstract class EarthdiveProjectileMixin {
    @Inject(method="canBeHitByProjectile",at=@At("HEAD"),cancellable=true)
    private void earthdive$passOver(CallbackInfoReturnable<Boolean> cir) {
        if ((StoneTricks.burrowed((PlayerEntity)(Object)this) || Starlings.hidden((PlayerEntity)(Object)this))) cir.setReturnValue(false);
    }
}
