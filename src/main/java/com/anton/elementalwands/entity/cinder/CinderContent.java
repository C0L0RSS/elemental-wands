package com.anton.elementalwands.entity.cinder;

import com.anton.elementalwands.ElementalWandsMod;
import com.anton.elementalwands.registry.ModEntities;
import com.anton.elementalwands.world.FactionGrounds;
import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.fabricmc.fabric.api.biome.v1.ModificationPhase;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.entity.SpawnLocationTypes;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.SpawnRestriction;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.util.Identifier;
import net.minecraft.world.Heightmap;
import net.minecraft.world.World;
import net.minecraft.world.biome.BiomeKeys;

/**
 * The Fire faction's roaming mob: the Tithe Collector, the redesigned fire spirit. Its entity type stays registered
 * as {@code fire_spirit} in {@link ModEntities} so saved worlds keep their collectors.
 */
public final class CinderContent {
    private CinderContent() {}

    public static void init() {
        FabricDefaultAttributeRegistry.register(ModEntities.FIRE_SPIRIT, TitheCollectorEntity.createAttributes().build());
        // Normal monster spawn restrictions still apply away from the gate.
        SpawnRestriction.register(ModEntities.FIRE_SPIRIT, SpawnLocationTypes.ON_GROUND,
                Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, (type, level, reason, pos, random) -> {
                    // Packs can reuse a Nether biome in another dimension. Preserve eggs, commands and spawners.
                    if ((reason == SpawnReason.NATURAL || reason == SpawnReason.CHUNK_GENERATION)
                            && level.toServerWorld().getRegistryKey() != World.NETHER) return false;
                    return HostileEntity.canSpawnInDark(type, level, reason, pos, random);
                });
        // The Nether away from the gate. Warped forests, cold and blue, are left out.
        BiomeModifications.addSpawn(BiomeSelectors.includeByKey(BiomeKeys.NETHER_WASTES, BiomeKeys.SOUL_SAND_VALLEY, BiomeKeys.BASALT_DELTAS),
                SpawnGroup.MONSTER, ModEntities.FIRE_SPIRIT, TitheRules.NETHER_WEIGHT, 1, TitheRules.NETHER_GROUP_MAX);
        BiomeModifications.addSpawn(BiomeSelectors.includeByKey(BiomeKeys.CRIMSON_FOREST),
                SpawnGroup.MONSTER, ModEntities.FIRE_SPIRIT, TitheRules.CRIMSON_WEIGHT, 1, 1);
        // Share the valley's density budget so Collectors cannot fill it when other monsters stop spawning.
        BiomeModifications.create(Identifier.of(ElementalWandsMod.MOD_ID, "tithe_valley_density"))
                .add(ModificationPhase.ADDITIONS, BiomeSelectors.includeByKey(BiomeKeys.SOUL_SAND_VALLEY), (biome, context) -> {
                    var density = biome.getBiome().getSpawnSettings().getSpawnDensity(EntityType.SKELETON);
                    if (density != null)
                        context.getSpawnSettings().setSpawnCost(ModEntities.FIRE_SPIRIT, density.mass(), density.gravityLimit());
                });
        // Common round the Burned Gate, where the king's court began. The Nether has no night.
        FactionGrounds.add(new FactionGrounds.Ground(TitheRules.GATE, ModEntities.FIRE_SPIRIT,
                TitheRules.GATE_RADIUS, TitheRules.GATE_CAP, TitheRules.GATE_WEIGHT, false, false,
                (world, centre) -> world.getRegistryKey() == World.NETHER));
    }
}
