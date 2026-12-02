package com.anton.elementalwands.mixin;

import com.anton.elementalwands.client.BossIntroCamera;
import net.minecraft.client.option.GameOptions;
import net.minecraft.client.option.Perspective;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Reports third-person perspective during the GUI pass of a boss cinematic so client/mod crosshairs stay hidden. */
@Mixin(value = GameOptions.class, priority = 2000)
public class IntroOptionsMixin {
    @Inject(method = "getPerspective", at = @At("HEAD"), cancellable = true)
    private void introPerspective(CallbackInfoReturnable<Perspective> cir) {
        if (BossIntroCamera.guiPass()) cir.setReturnValue(Perspective.THIRD_PERSON_BACK);
    }
}
