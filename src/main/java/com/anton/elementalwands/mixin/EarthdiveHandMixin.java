package com.anton.elementalwands.mixin;

import com.anton.elementalwands.util.StoneTricks;
import com.anton.elementalwands.util.Starlings;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.item.HeldItemRenderer;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(HeldItemRenderer.class)
public abstract class EarthdiveHandMixin {
    @Inject(method="renderItem(FLnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;Lnet/minecraft/client/network/ClientPlayerEntity;I)V",
            at=@At("HEAD"),cancellable=true)
    private void earthdive$hideHand(float delta, MatrixStack matrices, OrderedRenderCommandQueue queue, ClientPlayerEntity player,
            int light, CallbackInfo ci) {
        if ((StoneTricks.burrowed(player) || Starlings.hidden(player))) ci.cancel();
    }
}
