package com.anton.elementalwands.shard;

import com.anton.elementalwands.item.AbstractWandItem;
import com.anton.elementalwands.world.FieldDiscovery;
import java.util.function.Consumer;
import net.minecraft.component.type.TooltipDisplayComponent;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.Rarity;
import net.minecraft.world.World;

public final class ShardItem extends Item {
    public ShardItem(Settings settings) {
        super(settings.rarity(Rarity.RARE));
    }

    @Override
    public void appendTooltip(ItemStack stack, TooltipContext context, TooltipDisplayComponent display,
            Consumer<Text> tooltip, TooltipType type) {
        tooltip.accept(Text.translatable("item.elementalwands.shard.tooltip", ShardRules.DURATION_TICKS / 20).formatted(Formatting.GRAY));
        tooltip.accept(Text.translatable("item.elementalwands.shard.limit").formatted(Formatting.GRAY));
        tooltip.accept(Text.translatable("item.elementalwands.shard.utility").formatted(Formatting.DARK_AQUA));
    }

    @Override
    public void inventoryTick(ItemStack stack, ServerWorld world, Entity holder, EquipmentSlot slot) {
        if (holder instanceof ServerPlayerEntity player) FieldDiscovery.SHARD.foundItem(player);
    }

    @Override
    public ActionResult use(World world, PlayerEntity user, Hand hand) {
        // Leave sneak interactions with the wand alone, including offhand fallback.
        if (hand == Hand.OFF_HAND && user.isSneaking()
                && user.getMainHandStack().getItem() instanceof AbstractWandItem) return ActionResult.PASS;
        if (!(user instanceof ServerPlayerEntity player)) return ActionResult.SUCCESS;
        FieldDiscovery.SHARD.foundItem(player);
        return ShardContent.arm(player, player.getStackInHand(hand)) ? ActionResult.SUCCESS : ActionResult.FAIL;
    }
}
