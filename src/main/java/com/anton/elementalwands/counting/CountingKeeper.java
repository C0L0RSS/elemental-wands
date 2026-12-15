package com.anton.elementalwands.counting;

import com.anton.elementalwands.registry.ModItems;
import java.util.Optional;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.LodestoneTrackerComponent;
import net.minecraft.entity.*;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.*;
import net.minecraft.registry.Registries;
import net.minecraft.screen.MerchantScreenHandler;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.storage.ReadView;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.*;
import net.minecraft.util.math.GlobalPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.village.*;
import net.minecraft.world.World;

/** A shopkeeper at a fixed counter. Vanilla's merchant screen handles payment and delivery. */
public final class CountingKeeper extends VillagerEntity {
    public CountingKeeper(EntityType<? extends CountingKeeper> type, World world) {
        super(type, world);
        setAiDisabled(true);
        setNoGravity(true);
        setInvulnerable(true);
        setPersistent();
        // A villager picks up bread and seeds. The keeper never takes what a player dropped.
        setCanPickUpLoot(false);
        setVillagerData(getVillagerData().withProfession(world.getRegistryManager(), VillagerProfession.CARTOGRAPHER));
    }

    @Override protected Text getDefaultName() { return getType().getName(); }
    @Override public boolean isLeveledMerchant() { return false; }
    @Override public boolean canRefreshTrades() { return false; }
    @Override public boolean isReadyToBreed() { return false; }
    @Override public boolean canBeLeashed() { return false; }
    @Override public boolean startRiding(Entity e, boolean force, boolean emitEvent) { return false; }
    @Override public boolean isPushable() { return false; }
    @Override public boolean isPushedByFluids() { return false; }
    @Override public boolean canUsePortals(boolean allowVehicles) { return false; }
    @Override public void move(MovementType type, Vec3d movement) {}
    @Override public void onStruckByLightning(ServerWorld world, LightningEntity bolt) {}
    @Override protected void afterUsing(TradeOffer offer) {}
    @Override public boolean canGather(ServerWorld world, ItemStack stack) { return false; }

    /** The keeper outlives every attack and comments on the attempt, at most once every few seconds. */
    @Override public boolean damage(ServerWorld world, DamageSource source, float amount) {
        if (source.getAttacker() instanceof PlayerEntity player && age >= nextRemark) {
            nextRemark = age + 60;
            setHeadRollingTimeLeft(25);
            playSound(SoundEvents.ENTITY_VILLAGER_NO, 0.7f, 0.8f);
            player.sendMessage(Text.translatable("counting.elementalwands.struck"), true);
        }
        return false;
    }
    private int nextRemark;

    /** The price list is {@link CountingHouseRules#STOCK}; a saved keeper sells today's list, not the one it was born with. */
    @Override public void readCustomData(ReadView view) {
        super.readCustomData(view);
        offers = null;
    }

    @Override protected void fillRecipes() {
        for (var row : CountingHouseRules.STOCK) {
            var output = new ItemStack(Registries.ITEM.get(Identifier.ofVanilla(row.item())), row.quantity());
            if (output.isOf(Items.COMPASS)) {
                // This counter is a fixed destination. A tracked target would be cleared without a lodestone.
                var counter = GlobalPos.create(getEntityWorld().getRegistryKey(), getBlockPos());
                output.set(DataComponentTypes.LODESTONE_TRACKER, new LodestoneTrackerComponent(Optional.of(counter), false));
                output.set(DataComponentTypes.ITEM_NAME, Text.translatable("counting.elementalwands.compass"));
            }
            offers.add(new TradeOffer(new TradedItem(ModItems.SHARD, row.price()),
                    output, Integer.MAX_VALUE, 0, 0f));
        }
    }

    /**
     * Return any staged payment before a new customer takes the counter. Closing a merchant screen clears
     * its merchant's customer, so a late close from the previous shopper would also evict the new one.
     */
    private void releaseAbsentCustomer() {
        var customer = getCustomer();
        if (customer == null) return;
        if (customer.currentScreenHandler instanceof MerchantScreenHandler screen && screen.getRecipes() == getOffers()) {
            if (customer.isAlive() && customer.getEntityWorld() == getEntityWorld() && canInteract(customer)) return;
            if (customer instanceof ServerPlayerEntity shopper) {
                shopper.closeHandledScreen();
                return;
            }
        }
        setCustomer(null);
    }

    @Override public ActionResult interactMob(PlayerEntity player, Hand hand) {
        if (getEntityWorld().isClient() || !player.isAlive() || player.isSpectator()) return ActionResult.SUCCESS;
        if (player.getStackInHand(hand).isOf(Items.EMERALD)) {
            setHeadRollingTimeLeft(35);
            playSound(SoundEvents.ENTITY_VILLAGER_NO, 0.7f, 1.1f);
            player.sendMessage(Text.translatable("counting.elementalwands.emerald"), true);
            return ActionResult.SUCCESS;
        }
        releaseAbsentCustomer();
        if (!hasCustomer()) {
            setCustomer(player);
            sendOffers(player, getDisplayName(), 1);
        }
        return ActionResult.SUCCESS;
    }
}
