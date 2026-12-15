package com.anton.elementalwands.spring;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerBlockEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.block.MapColor;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.block.piston.PistonBehavior;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.sound.BlockSoundGroup;
import net.minecraft.util.Identifier;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.world.World;

public final class SpringContent {
    public static final Identifier ID = id("wild_spring");
    public static final SpringWellheadBlock WELLHEAD = Registry.register(Registries.BLOCK, id("spring_wellhead"),
            new SpringWellheadBlock(settings("spring_wellhead").strength(-1, 3_600_000).dropsNothing()
                    .luminance(state -> 8)));
    public static final SpringClusterBlock CLUSTER = Registry.register(Registries.BLOCK, id("spring_shard_cluster"),
            new SpringClusterBlock(settings("spring_shard_cluster").strength(0.6f, 1200)
                    .sounds(BlockSoundGroup.AMETHYST_CLUSTER).noCollision()));
    public static final BlockEntityType<SpringWellheadEntity> WELLHEAD_ENTITY = Registry.register(
            Registries.BLOCK_ENTITY_TYPE, id("spring_wellhead"),
            FabricBlockEntityTypeBuilder.create(SpringWellheadEntity::new, WELLHEAD).build());

    static final SpringLocations LOCATIONS = new SpringLocations();

    private SpringContent() {}

    public static void init() {
        Registry.register(Registries.STRUCTURE_TYPE, ID, WildSpringStructure.TYPE);
        Registry.register(Registries.STRUCTURE_PIECE, ID, WildSpringStructure.PIECE);
        ServerBlockEntityEvents.BLOCK_ENTITY_LOAD.register(LOCATIONS::load);
        ServerBlockEntityEvents.BLOCK_ENTITY_UNLOAD.register(LOCATIONS::unload);
        ServerChunkEvents.CHUNK_LOAD.register(WildSpringStructure::resumeGrowth);
        ServerChunkEvents.CHUNK_UNLOAD.register((world, chunk) -> {
            if (world.getRegistryKey() == World.OVERWORLD) LOCATIONS.forget(chunk.getPos().toLong());
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> LOCATIONS.clear());
    }

    private static Identifier id(String path) {
        return Identifier.of("elementalwands", path);
    }

    private static AbstractBlock.Settings settings(String name) {
        return AbstractBlock.Settings.create().registryKey(RegistryKey.of(RegistryKeys.BLOCK, id(name)))
                .mapColor(MapColor.GRAY).sounds(BlockSoundGroup.STONE).nonOpaque().pistonBehavior(PistonBehavior.BLOCK);
    }

    public static boolean inReach(ServerWorld world, double x, double y, double z) {
        return LOCATIONS.inReach(world, x, y, z);
    }
}
