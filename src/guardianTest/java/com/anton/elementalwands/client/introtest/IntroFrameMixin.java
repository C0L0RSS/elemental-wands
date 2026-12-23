package com.anton.elementalwands.client.introtest;

import com.anton.elementalwands.client.FirstWizardIntroSmoke;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.RenderTickCounter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The fixture needs the finished HUD pass, even when a cinematic suppresses the ordinary HUD. */
@Mixin(GameRenderer.class)
public abstract class IntroFrameMixin {
    @Inject(method = "render", at = @At("TAIL"))
    private void introSmoke$afterRender(RenderTickCounter counter, boolean tick, CallbackInfo ci) {
        if (tick) FirstWizardIntroSmoke.rendered(counter.getTickProgress(false));
    }
}
