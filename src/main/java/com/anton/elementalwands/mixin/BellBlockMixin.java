package com.anton.elementalwands.mixin;

import com.anton.elementalwands.entity.StoneZombieEntity;
import com.anton.elementalwands.entity.stone.StoneFactionRules.Waker;
import net.minecraft.block.BellBlock;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** All vanilla bell inputs converge here. Only a successful server ring can wake statues. */
@Mixin(BellBlock.class)
abstract class BellBlockMixin {
    @Inject(method = "ring(Lnet/minecraft/entity/Entity;Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/util/math/Direction;)Z",
            at = @At("RETURN"))
    private void elementalwands$wakeStatues(Entity source, World world, BlockPos pos, Direction direction,
                                           CallbackInfoReturnable<Boolean> result) {
        if (result.getReturnValueZ() && world instanceof ServerWorld server) {
            StoneZombieEntity.wakeNear(server, Vec3d.ofCenter(pos), Waker.PLACED_BELL,
                    source instanceof PlayerEntity player ? player : null);
        }
    }
}
