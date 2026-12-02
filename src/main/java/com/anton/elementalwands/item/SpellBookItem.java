package com.anton.elementalwands.item;

import com.anton.elementalwands.world.FieldDiscovery;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.world.World;

public final class SpellBookItem extends Item {
    private final int tier;
    public SpellBookItem(Settings settings,int tier) { super(settings.maxCount(1));this.tier=tier; }
    @Override public void inventoryTick(ItemStack stack, ServerWorld world, Entity holder, EquipmentSlot slot) {
        if (holder instanceof ServerPlayerEntity player) FieldDiscovery.SPELL_BOOK.foundItem(player);
    }

    @Override public ActionResult use(World world,PlayerEntity user,Hand hand) {
        if(user instanceof ServerPlayerEntity p) {
            FieldDiscovery.SPELL_BOOK.foundItem(p);
            return com.anton.elementalwands.util.SpellBooks.use(p,tier,user.getStackInHand(hand)) ? ActionResult.SUCCESS : ActionResult.FAIL;
        }
        return ActionResult.SUCCESS;
    }
}
