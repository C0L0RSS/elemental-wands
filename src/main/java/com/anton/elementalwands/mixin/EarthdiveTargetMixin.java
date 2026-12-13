package com.anton.elementalwands.mixin;

import com.anton.elementalwands.entity.WandBoss;
import com.anton.elementalwands.util.StoneTricks;
import com.anton.elementalwands.util.Starlings;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
public abstract class EarthdiveTargetMixin {
    @Inject(method="canHit",at=@At("HEAD"),cancellable=true)
    private void earthdive$untouchable(CallbackInfoReturnable<Boolean> cir) {
        if ((Object)this instanceof PlayerEntity p && (StoneTricks.burrowed(p) || Starlings.hidden(p))) cir.setReturnValue(false);
    }

    @Inject(method="canTarget(Lnet/minecraft/entity/LivingEntity;)Z",at=@At("HEAD"),cancellable=true)
    private void earthdive$avoid(LivingEntity target, CallbackInfoReturnable<Boolean> cir) {
        if (target instanceof PlayerEntity p && !((Object)this instanceof WandBoss) && (StoneTricks.burrowed(p) || Starlings.hidden(p)))
            cir.setReturnValue(false);
    }
}
