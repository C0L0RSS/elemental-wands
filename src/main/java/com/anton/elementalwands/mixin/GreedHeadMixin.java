package com.anton.elementalwands.mixin;

import com.anton.elementalwands.client.GreedClient;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.command.ModelCommandRenderer;
import net.minecraft.client.render.command.OrderedRenderCommandQueueImpl.ModelCommand;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The batch has just posed this model. Replace only its head, in the original texture and outline passes. */
@Mixin(ModelCommandRenderer.class)
abstract class GreedHeadMixin {
    @WrapOperation(method = "render(Lnet/minecraft/client/render/command/OrderedRenderCommandQueueImpl$ModelCommand;"
            + "Lnet/minecraft/client/render/RenderLayer;Lnet/minecraft/client/render/VertexConsumer;"
            + "Lnet/minecraft/client/render/OutlineVertexConsumerProvider;"
            + "Lnet/minecraft/client/render/VertexConsumerProvider$Immediate;)V",
            at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/model/Model;render(Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumer;III)V"))
    private void elementalwands$splitHead(Model<?> model, MatrixStack pose, VertexConsumer vertices,
                                         int light, int overlay, int color, Operation<Void> original,
                                         @Local(argsOnly = true) ModelCommand<?> command) {
        ModelPart head = GreedClient.renderHead(command.state(), model, pose, vertices, light, overlay, color);
        if (head == null) {
            original.call(model, pose, vertices, light, overlay, color);
            return;
        }
        head.visible = false;
        try {
            original.call(model, pose, vertices, light, overlay, color);
        } finally {
            head.visible = true;
        }
    }
}
