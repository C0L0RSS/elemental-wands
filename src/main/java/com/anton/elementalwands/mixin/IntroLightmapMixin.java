package com.anton.elementalwands.mixin;

import com.anton.elementalwands.client.BossIntroCamera;
import com.anton.elementalwands.client.FirstWizardIntroClient;
import net.minecraft.client.render.EndLightFlashManager;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.world.dimension.DimensionType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

/** The crypt's soul-fire lights its braziers. The End lights up as the dragon's fire changes hands. */
@Mixin(LightmapTextureManager.class)
public class IntroLightmapMixin {
    // Vanilla never calls this when lightning flashes are hidden.
    @WrapOperation(method = "update", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/EndLightFlashManager;getSkyFactor(F)F"))
    private float introEndLight(EndLightFlashManager sky, float delta, Operation<Float> original) {
        return FirstWizardIntroClient.light(original.call(sky, delta), delta);
    }

    @WrapOperation(method = "update", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/dimension/DimensionType;ambientLight()F"))
    private float introAmbient(DimensionType dimension, Operation<Float> original, float tickProgress) {
        return BossIntroCamera.ambientLight(original.call(dimension), tickProgress);
    }
}
