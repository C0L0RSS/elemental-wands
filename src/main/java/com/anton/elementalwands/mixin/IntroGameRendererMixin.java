package com.anton.elementalwands.mixin;

import com.anton.elementalwands.client.BossIntroCamera;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.client.util.math.MatrixStack;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** No hand, bobbing, hurt tilt, block outline or external HUD/crosshair in the intro's shots, and a narrower lens. */
@Mixin(value = GameRenderer.class, priority = 2000)
public class IntroGameRendererMixin {
    @Shadow @Final private MinecraftClient client;
    @Unique private boolean elementalwands$hidHud;

    @WrapMethod(method = "render")
    private void introHideHud(RenderTickCounter tickCounter, boolean tick, Operation<Void> original) {
        BossIntroCamera.setGuiPass(false);
        if (!BossIntroCamera.cinematic()) {
            original.call(tickCounter, tick);
            return;
        }
        boolean hudHiddenBefore = client.options.hudHidden;
        BossIntroCamera.setOwnHudHidden(hudHiddenBefore);
        elementalwands$hidHud = true;
        client.options.hudHidden = true;
        try {
            original.call(tickCounter, tick);
        } finally {
            BossIntroCamera.setGuiPass(false);
            elementalwands$hidHud = false;
            client.options.hudHidden = hudHiddenBefore;
        }
    }

    @Inject(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/render/state/GuiRenderState;clear()V"))
    private void introGuiStart(RenderTickCounter tickCounter, boolean tick, CallbackInfo ci) {
        if (elementalwands$hidHud) BossIntroCamera.setGuiPass(true);
    }

    @Inject(method = "renderHand", at = @At("HEAD"), cancellable = true)
    private void introHand(float tickProgress, boolean sleeping, Matrix4f positionMatrix, CallbackInfo ci) {
        if (BossIntroCamera.cinematic()) ci.cancel();
    }

    @Inject(method = "bobView", at = @At("HEAD"), cancellable = true)
    private void introBob(MatrixStack matrices, float tickProgress, CallbackInfo ci) {
        if (BossIntroCamera.cinematic()) ci.cancel();
    }

    @Inject(method = "tiltViewWhenHurt", at = @At("HEAD"), cancellable = true)
    private void introTilt(MatrixStack matrices, float tickProgress, CallbackInfo ci) {
        if (BossIntroCamera.cinematic()) ci.cancel();
    }

    @Inject(method = "shouldRenderBlockOutline", at = @At("HEAD"), cancellable = true)
    private void introOutline(CallbackInfoReturnable<Boolean> cir) {
        if (BossIntroCamera.cinematic()) cir.setReturnValue(false);
    }

    @Inject(method = "getFov", at = @At("RETURN"), cancellable = true)
    private void introLens(Camera camera, float tickProgress, boolean changingFov, CallbackInfoReturnable<Float> cir) {
        if (BossIntroCamera.frozen() || BossIntroCamera.cinematic()) cir.setReturnValue(BossIntroCamera.fov(cir.getReturnValueF(), tickProgress));
    }
}
