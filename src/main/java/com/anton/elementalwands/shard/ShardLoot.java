package com.anton.elementalwands.shard;

import com.anton.elementalwands.registry.ModItems;
import java.util.Map;
import java.util.Random;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.minecraft.loot.LootPool;
import net.minecraft.loot.condition.RandomChanceLootCondition;
import net.minecraft.loot.entry.ItemEntry;

/** A single bonus roll per eligible chest. */
public final class ShardLoot {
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

    static void init() {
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
