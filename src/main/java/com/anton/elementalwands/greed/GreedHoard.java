package com.anton.elementalwands.greed;

import com.anton.elementalwands.registry.ModItems;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;

/**
 * What a touched mob takes and keeps. Nothing a player owned can be lost to it: a mob that takes anything is made
 * persistent at once, so it never despawns; it spills everything on death, and anything that removes it from the
 * world for good (peaceful difficulty, a discard) spills it too ({@link GreedMobs}). A conversion carries the hoard
 * to the new body.
 */
public final class GreedHoard {
    private GreedHoard() {}

    public static List<ItemStack> of(MobEntity mob) {
        List<ItemStack> hoard = mob.getAttached(GreedContent.HOARD);
        return hoard == null ? List.of() : hoard;
    }

    public static boolean full(MobEntity mob) { return of(mob).size() >= GreedRules.HOARD_STACKS; }

    /** Whether greed will go for this item: anything lying free, except the Wizard's Wand. */
    public static boolean wants(ItemEntity item) {
        return item != null && item.isAlive() && !item.cannotPickup() && !item.getStack().isEmpty()
                && !item.getStack().isOf(ModItems.FRACTURED_WAND);
    }

    /** Takes the whole stack into the hoard. Returns false (and leaves the item) when the hoard is full. */
    public static boolean take(MobEntity mob, ItemEntity item) {
        if (!wants(item)) return false;
        List<ItemStack> hoard = new ArrayList<>();
        for (ItemStack held : of(mob)) hoard.add(held.copy());
        ItemStack stack = item.getStack().copy();
        int offered = stack.getCount();
        for (ItemStack held : hoard) {
            if (stack.isEmpty()) break;
            if (!ItemStack.areItemsAndComponentsEqual(held, stack)) continue;
            int moved = Math.min(stack.getCount(), held.getMaxCount() - held.getCount());
            held.increment(moved);
            stack.decrement(moved);
        }
        if (!stack.isEmpty() && hoard.size() < GreedRules.HOARD_STACKS) {
            hoard.add(stack);
            stack = ItemStack.EMPTY;
        }
        int taken = offered - stack.getCount();
        if (taken == 0) return false;
        mob.sendPickup(item, taken);
        // Only part of it fitted: the rest stays lying where it was.
        if (stack.isEmpty()) item.discard();
        else item.setStack(stack);
        save(mob, hoard);
        mob.getEntityWorld().playSound(null, mob.getX(), mob.getY(), mob.getZ(), SoundEvents.ENTITY_ITEM_PICKUP,
                SoundCategory.NEUTRAL, .6f, .55f + mob.getRandom().nextFloat() * .2f);
        return true;
    }

    private static void save(MobEntity mob, List<ItemStack> hoard) {
        mob.setAttached(GreedContent.HOARD, List.copyOf(hoard));
        // Holding something a player may want back: it must never despawn.
        mob.setPersistent();
    }

    /** Drops everything the mob holds where it stands and empties the hoard. */
    public static void spill(MobEntity mob, ServerWorld world) {
        List<ItemStack> hoard = mob.removeAttached(GreedContent.HOARD);
        if (hoard == null) return;
        for (ItemStack stack : hoard) {
            if (stack.isEmpty()) continue;
            ItemEntity dropped = new ItemEntity(world, mob.getX(), mob.getY() + .5, mob.getZ(), stack.copy());
            dropped.setToDefaultPickupDelay();
            world.spawnEntity(dropped);
        }
    }
}
