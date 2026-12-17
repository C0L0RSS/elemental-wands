package com.anton.elementalwands.mixin;

import com.anton.elementalwands.data.EWAttachments;
import com.anton.elementalwands.item.AbstractWandItem;
import com.anton.elementalwands.util.TitanDomeManager;
import com.anton.elementalwands.util.ZephyrStrikeManager;
import com.anton.elementalwands.util.SpellCombat;
import com.anton.elementalwands.data.WizardAffinity;
import com.anton.elementalwands.registry.ModItems;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.ArrayList;
import java.util.List;

@Mixin(PlayerEntity.class)
public abstract class PlayerEntityMixin {
    @Inject(method = "shouldCancelInteraction", at = @At("HEAD"), cancellable = true)
    private void wandBlockInteraction(org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<Boolean> cir) {
        PlayerEntity player = (PlayerEntity)(Object)this;
        if (player.getMainHandStack().getItem() instanceof AbstractWandItem)
            cir.setReturnValue(false);
    }

    @WrapOperation(method = "attack", at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/Entity;sidedDamage(Lnet/minecraft/entity/damage/DamageSource;F)Z"))
    private boolean ew$titanDamage(Entity target, DamageSource source, float amount, Operation<Boolean> original) {
        PlayerEntity player = (PlayerEntity)(Object)this;
        if (player.getEntityWorld() instanceof ServerWorld world && player.getMainHandStack().isOf(ModItems.TITAN_SWORD)
                && TitanDomeManager.hasActiveDome(player)) {
            return SpellCombat.damage(target, world, source, amount, player, WizardAffinity.STONE,
                    (victim, spellSource, scaled) -> original.call(victim, spellSource, scaled));
        }
        return original.call(target, source, amount);
    }
    @WrapOperation(method = "attack", at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/LivingEntity;damage(Lnet/minecraft/server/world/ServerWorld;Lnet/minecraft/entity/damage/DamageSource;F)Z"))
    private boolean ew$titanSweep(LivingEntity target, ServerWorld world, DamageSource source, float amount, Operation<Boolean> original) {
        PlayerEntity player = (PlayerEntity)(Object)this;
        if (player.getMainHandStack().isOf(ModItems.TITAN_SWORD) && TitanDomeManager.hasActiveDome(player)) {
            return SpellCombat.damage(target, world, source, amount, player, WizardAffinity.STONE,
                    (victim, spellSource, scaled) -> original.call(victim, world, spellSource, scaled));
        }
        return original.call(target, world, source, amount);
    }

    @Inject(method = "dropInventory", at = @At("HEAD"))
    private void onDropInventory(CallbackInfo ci) {
        PlayerEntity player = (PlayerEntity) (Object) this;
        if (!(player instanceof ServerPlayerEntity serverPlayer)) {
            return;
        }

        // Restore borrowed equipment before vanilla or the soulbound
        // pass sees the inventory. This runs only for a finalized death, unlike
        // ALLOW_DEATH, which fires before a Totem of Undying can save a player.
        ZephyrStrikeManager.onPlayerDeath(serverPlayer);
        TitanDomeManager.onPlayerDeath(serverPlayer);
    }

    // Only the branch that drops items reaches this call. keepInventory and
    // protected boss deaths carry the whole inventory through in its original slots.
    @Inject(method = "dropInventory", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/entity/player/PlayerEntity;vanishCursedItems()V"))
    private void elementalWands$keepWands(CallbackInfo ci) {
        if (!((Object) this instanceof ServerPlayerEntity player)) return;
        var inventory = player.getInventory();
        List<ItemStack> wands = new ArrayList<>();
        for (int i = 0; i < inventory.size(); i++) {
            if (inventory.getStack(i).getItem() instanceof AbstractWandItem) {
                wands.add(inventory.removeStack(i));
            }
        }
        if (!wands.isEmpty()) player.setAttached(EWAttachments.WANDS_AWAITING_RESPAWN, List.copyOf(wands));
    }
}
