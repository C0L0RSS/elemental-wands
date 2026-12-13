package com.anton.elementalwands.mixin;

import com.anton.elementalwands.util.StoneTricks;
import com.anton.elementalwands.util.Starlings;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.Camera;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Keep the low mound above the hotbar. Vanilla still moves the camera closer when it meets a wall. */
@Mixin(Camera.class)
public abstract class EarthdiveDistanceMixin {
    @Shadow public abstract Entity getFocusedEntity();

    @ModifyArg(method = "update", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/render/Camera;clipToSpace(F)F"), index = 0)
    private float earthdive$distance(float distance) {
        if (getFocusedEntity() instanceof ClientPlayerEntity p && p.isAlive() && (StoneTricks.burrowed(p) || Starlings.hidden(p))) {
            return distance * 1.375f;
        }
        return distance;
    }
}
