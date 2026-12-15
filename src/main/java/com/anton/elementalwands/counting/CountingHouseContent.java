package com.anton.elementalwands.counting;

import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.piston.PistonBehavior;
import net.minecraft.entity.*;
import net.minecraft.registry.*;
import net.minecraft.util.Identifier;

public final class CountingHouseContent {
    private static final Identifier SCALE_ID = id("counting_scale");
    public static final CountingScale SCALE = Registry.register(Registries.BLOCK, SCALE_ID,
            new CountingScale(AbstractBlock.Settings.create().registryKey(RegistryKey.of(RegistryKeys.BLOCK, SCALE_ID))
                    .strength(-1, 3600000).nonOpaque().dropsNothing().pistonBehavior(PistonBehavior.BLOCK)));
    private static final Identifier KEEPER_ID = id("counting_keeper");
    public static final EntityType<CountingKeeper> KEEPER = Registry.register(Registries.ENTITY_TYPE, KEEPER_ID,
            EntityType.Builder.create(CountingKeeper::new, SpawnGroup.MISC).dimensions(0.6f, 1.95f)
                    .build(RegistryKey.of(RegistryKeys.ENTITY_TYPE, KEEPER_ID)));

    private static Identifier id(String path) { return Identifier.of("elementalwands", path); }
    private CountingHouseContent() {}

    public static void init() {
        Registry.register(Registries.STRUCTURE_TYPE, id("counting_house"), CountingHouseStructure.TYPE);
        FabricDefaultAttributeRegistry.register(KEEPER, CountingKeeper.createVillagerAttributes());
        CountingHouseManager.init();
    }
}
