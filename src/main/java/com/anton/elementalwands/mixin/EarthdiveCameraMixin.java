package com.anton.elementalwands.mixin;

import com.anton.elementalwands.util.StoneTricks;
import com.anton.elementalwands.util.Starlings;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.GameOptions;
import net.minecraft.client.option.Perspective;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Borrow the normal collision-aware chase camera without writing a new perspective into the player's options. */
@Mixin(GameOptions.class)
public abstract class EarthdiveCameraMixin {
    @Inject(method = "getPerspective", at = @At("HEAD"), cancellable = true)
    private void earthdive$chase(CallbackInfoReturnable<Perspective> cir) {
        var client = MinecraftClient.getInstance();
        if (client != null && client.player != null && client.player == client.getCameraEntity()
                && client.player.isAlive() && (StoneTricks.burrowed(client.player) || Starlings.hidden(client.player))) {
            cir.setReturnValue(Perspective.THIRD_PERSON_BACK);
        }
    }
}
