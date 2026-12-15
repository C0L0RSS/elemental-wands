package com.anton.elementalwands.shard;

import com.anton.elementalwands.entity.StoneZombieEntity;
import com.anton.elementalwands.entity.cinder.TitheCollectorEntity;
import com.anton.elementalwands.entity.undead.HollowUndeadEntity;
import com.anton.elementalwands.greed.GreedMobs;
import com.anton.elementalwands.registry.ModEntities;
import com.anton.elementalwands.registry.ModItems;
import java.util.Map;
import java.util.Random;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.loot.LootPool;
import net.minecraft.loot.condition.RandomChanceLootCondition;
import net.minecraft.loot.entry.ItemEntry;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.world.GameRules;

/** One bonus roll per eligible chest or player kill. Greed owns its separate, level-based roll. */
public final class ShardLoot {
    static final float ENCOUNTER_CHANCE = 0.03f;
    public static final float TRAIL_CHEST_CHANCE = 0.08f;
    private static final Map<String, Float> VANILLA_CHESTS = Map.ofEntries(
            Map.entry("chests/simple_dungeon", 0.035f),
            Map.entry("chests/abandoned_mineshaft", 0.018f),
            Map.entry("chests/desert_pyramid", 0.02f),
            Map.entry("chests/jungle_temple", 0.04f),
            Map.entry("chests/stronghold_corridor", 0.025f),
            Map.entry("chests/stronghold_crossing", 0.025f),
            Map.entry("chests/stronghold_library", 0.05f),
            Map.entry("chests/ancient_city", 0.04f),
            Map.entry("chests/bastion_treasure", 0.08f),
            Map.entry("chests/bastion_other", 0.025f),
            Map.entry("chests/bastion_bridge", 0.035f),
            Map.entry("chests/bastion_hoglin_stable", 0.025f),
            Map.entry("chests/nether_bridge", 0.03f),
            Map.entry("chests/woodland_mansion", 0.035f),
            Map.entry("chests/end_city_treasure", 0.04f),
            Map.entry("chests/shipwreck_treasure", 0.025f),
            Map.entry("chests/ruined_portal", 0.015f));

    static boolean encounter(MobEntity mob) {
        if (mob instanceof HollowUndeadEntity hollow) return !hollow.isAnswered() && !hollow.isBound();
        if (mob instanceof TitheCollectorEntity collector) return !collector.isSated();
        var type = mob.getType();
        return mob instanceof StoneZombieEntity || type == ModEntities.FRACTURED_GUARDIAN
                || type == ModEntities.HOLLOW_NECROMANCER || type == ModEntities.STORM_ROC
                || type == ModEntities.PYRE_KING || type == ModEntities.FIRST_WIZARD;
    }

    static void init() {
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (entity instanceof MobEntity mob && source.getAttacker() instanceof ServerPlayerEntity
                    && mob.getEntityWorld() instanceof ServerWorld world && world.getGameRules().getBoolean(GameRules.DO_MOB_LOOT)
                    && encounter(mob) && GreedMobs.level(mob) == 0 && mob.getRandom().nextFloat() < ENCOUNTER_CHANCE) {
                mob.dropStack(world, new ItemStack(ModItems.SHARD));
            }
        });
        LootTableEvents.MODIFY.register((key, table, source, registries) -> {
            if (!source.isBuiltin() || !key.getValue().getNamespace().equals("minecraft")) return;
            Float chance = VANILLA_CHESTS.get(key.getValue().getPath());
            if (chance != null) table.pool(LootPool.builder().conditionally(RandomChanceLootCondition.builder(chance))
                    .with(ItemEntry.builder(ModItems.SHARD)));
        });
    }

    public static boolean trailChest(long seed) {
        return new Random(seed ^ 0x6B329A8F764BF11DL).nextFloat() < TRAIL_CHEST_CHANCE;
    }

    private ShardLoot() {}
}
