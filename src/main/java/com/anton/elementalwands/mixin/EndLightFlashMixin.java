package com.anton.elementalwands.mixin;

import com.anton.elementalwands.end.EndArenaManager;
import net.minecraft.client.render.EndLightFlashManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Minecraft's End flashes tint every block and mob in the End purple for 5 to 19 seconds, once in every thirty. Over the
 * First Wizard's island that read as a rendering fault and hid the violet tells of its spells, so there are none until
 * it is beaten. The light, the glow in the sky and the rumble all follow this one value.
 */
@Mixin(EndLightFlashManager.class)
public class EndLightFlashMixin {
    @Inject(method = "calcSkyFactor", at = @At("HEAD"), cancellable = true)
    private void elementalwands$steadyLight(long time, CallbackInfoReturnable<Float> cir) {
        if (EndArenaManager.clientGuarded()) cir.setReturnValue(0f);
    }
}
