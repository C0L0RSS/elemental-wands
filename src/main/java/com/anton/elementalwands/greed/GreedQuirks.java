package com.anton.elementalwands.greed;

import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.entity.passive.MerchantEntity;
import net.minecraft.entity.passive.SheepEntity;
import net.minecraft.item.Items;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.ActionResult;
import net.minecraft.village.TradeOffer;

/**
 * The touched kinds' quirks that work through a player's use of the mob rather than its goals: a touched villager
 * (or wandering trader) charges half again, and a touched sheep will not give up its wool. The goal-driven quirks
 * (the creeper that shadows players, the zombie that runs with its loot, the pig that follows gold) are in
 * {@link GreedGoals} and {@link GreedMobs}.
 */
final class GreedQuirks {
    private GreedQuirks() {}

    static void init() {
        UseEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
            if (GreedMobs.level(entity) != GreedRules.TOUCHED) return ActionResult.PASS;
            if (entity instanceof SheepEntity sheep && player.getStackInHand(hand).isOf(Items.SHEARS) && sheep.isShearable()) {
                // Mine. Refused on both sides (the level is synced), so the client does not play a shearing swing.
                if (!world.isClient()) world.playSound(null, sheep.getX(), sheep.getY(), sheep.getZ(), SoundEvents.ENTITY_SHEEP_AMBIENT,
                        SoundCategory.NEUTRAL, 1f, .5f);
                return ActionResult.FAIL;
            }
            if (!world.isClient() && entity instanceof MerchantEntity merchant && !merchant.hasCustomer()) {
                // Set (not added) before vanilla opens the trade: a villager then applies its usual discounts on top,
                // and clears it all when the trade closes, so the markup only lasts while the greed does.
                for (TradeOffer offer : merchant.getOffers())
                    offer.setSpecialPrice(GreedRules.markup(offer.getOriginalFirstBuyItem().getCount()));
            }
            return ActionResult.PASS;
        });
    }

    /** A cured merchant drops its markup (a wandering trader does not clear its prices by itself). */
    static void cured(MerchantEntity merchant) {
        if (merchant.hasCustomer()) return;
        for (TradeOffer offer : merchant.getOffers()) offer.clearSpecialPrice();
    }
}
