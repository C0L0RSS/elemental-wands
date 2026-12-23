package com.anton.elementalwands.mixin;

import com.anton.elementalwands.client.IntroDragonPose;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.entity.DragonEntityModel;
import net.minecraft.client.render.entity.state.EnderDragonEntityRenderState;
import net.minecraft.util.math.MathHelper;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Pose the actor after the vanilla neck has followed its path. An ordinary dragon carries no pose. */
@Mixin(DragonEntityModel.class)
abstract class IntroDragonPoseMixin {
    @Shadow @Final private ModelPart jaw;
    @Shadow @Final private ModelPart leftWing;
    @Shadow @Final private ModelPart rightWing;
    @Shadow @Final private ModelPart leftWingTip;
    @Shadow @Final private ModelPart rightWingTip;

    @Inject(method = "setAngles(Lnet/minecraft/client/render/entity/state/EnderDragonEntityRenderState;)V", at = @At("TAIL"))
    private void elementalwands$act(EnderDragonEntityRenderState state, CallbackInfo ci) {
        var pose = state.getData(IntroDragonPose.POSE);
        if (pose == null) return;
        jaw.pitch = pose.jaw();
        leftWing.roll = MathHelper.lerp(pose.left(), leftWing.roll, .48f);
        rightWing.roll = MathHelper.lerp(pose.right(), rightWing.roll, -.48f);
        leftWingTip.roll = MathHelper.lerp(pose.left(), leftWingTip.roll, .79f);
        rightWingTip.roll = MathHelper.lerp(pose.right(), rightWingTip.roll, -.79f);
    }
}
