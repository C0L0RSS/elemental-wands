package com.anton.elementalwands.mixin;

import com.anton.elementalwands.client.GreedClient;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.render.entity.state.LivingEntityRenderState;
import net.minecraft.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Snapshot the two synced attachments while the renderer still has the entity. */
@Mixin(LivingEntityRenderer.class)
abstract class GreedRenderStateMixin {
    @Inject(method = "updateRenderState(Lnet/minecraft/entity/LivingEntity;Lnet/minecraft/client/render/entity/state/LivingEntityRenderState;F)V", at = @At("TAIL"))
    private void elementalwands$greed(LivingEntity mob, LivingEntityRenderState state, float delta, CallbackInfo ci) {
        GreedClient.extract(mob, state, delta);
    }
}
