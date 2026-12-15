package com.anton.elementalwands.entity.stone;

import com.anton.elementalwands.ElementalWandsMod;
import com.anton.elementalwands.registry.ModEntities;
import com.anton.elementalwands.world.FactionGrounds;
import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricEntityTypeBuilder;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.block.MapColor;
import net.minecraft.block.piston.PistonBehavior;
import net.minecraft.entity.EntityDimensions;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnLocationTypes;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.SpawnRestriction;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroups;
import net.minecraft.item.SpawnEggItem;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.BlockSoundGroup;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.Heightmap;
import net.minecraft.world.ServerWorldAccess;

/**
 * The Stone faction around ruined churches: the Bellback, its cracked bell, and where both it and
 * the petrified congregation ({@code ModEntities.STONE_ZOMBIE}) gather. The congregation keeps its
 * registration, attributes and night spawn beside the other old mob in {@code ElementalWandsMod}.
 */
public final class StoneFactionContent {
    private StoneFactionContent() {}

    public static final EntityType<BellbackEntity> BELLBACK = Registry.register(Registries.ENTITY_TYPE, id("bellback"),
            FabricEntityTypeBuilder.<BellbackEntity>create(SpawnGroup.CREATURE, BellbackEntity::new)
                    .dimensions(EntityDimensions.fixed(1.1f, 1.0f))
                    .fireImmune()
                    .trackRangeBlocks(64)
                    .trackedUpdateRate(3)
                    .build(RegistryKey.of(RegistryKeys.ENTITY_TYPE, id("bellback"))));

    public static final Block CRACKED_BELL = Registry.register(Registries.BLOCK, id("cracked_bell"),
            new CrackedBellBlock(AbstractBlock.Settings.create()
                    .registryKey(RegistryKey.of(RegistryKeys.BLOCK, id("cracked_bell")))
                    .mapColor(MapColor.TERRACOTTA_ORANGE)
                    .strength(3f, 6f)
                    .sounds(BlockSoundGroup.ANVIL)
                    .nonOpaque()
                    .pistonBehavior(PistonBehavior.DESTROY)));

    public static final Item CRACKED_BELL_ITEM = item("cracked_bell",
            settings -> new BlockItem(CRACKED_BELL, settings.useBlockPrefixedTranslationKey()));
    public static final Item BELLBACK_SPAWN_EGG = item("bellback_spawn_egg",
            settings -> new SpawnEggItem(settings.spawnEgg(BELLBACK)));

    public static void init() {
        FabricDefaultAttributeRegistry.register(BELLBACK, BellbackEntity.createAttributes());
        SpawnRestriction.register(BELLBACK, SpawnLocationTypes.ON_GROUND, Heightmap.Type.MOTION_BLOCKING_NO_LEAVES,
                (type, world, reason, pos, random) -> BellbackEntity.canMobSpawn(type, world, reason, pos, random)
                        && HostileEntity.isSpawnDark(world, pos, random)
                        && StoneFactionQuiet.ruined(world.toServerWorld(), pos));
        // Thin everywhere else: rarer than the congregation, one at a time.
        BiomeModifications.addSpawn(BiomeSelectors.foundInOverworld(), SpawnGroup.CREATURE, BELLBACK, 3, 1, 1);
        // Common round ruined churches, until the Guardian is beaten and the church restored.
        FactionGrounds.add(new FactionGrounds.Ground("guardian_church", ModEntities.STONE_ZOMBIE,
                StoneFactionRules.GROUND_RADIUS, 6, 3, false, false, StoneFactionQuiet::ruined));
        FactionGrounds.add(new FactionGrounds.Ground("guardian_church", BELLBACK,
                StoneFactionRules.GROUND_RADIUS, 2, 1, false, false, StoneFactionQuiet::ruined));
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.FUNCTIONAL).register(entries -> entries.add(CRACKED_BELL_ITEM));
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.TOOLS).register(entries -> entries.add(BELLBACK_SPAWN_EGG));
    }

    /**
     * Spawn rule for parishioners: a dark spot like any monster, and never where the faction is at
     * peace round a restored church.
     */
    public static <T extends HostileEntity> boolean canSpawn(EntityType<T> type, ServerWorldAccess world, SpawnReason reason,
                                                            BlockPos pos, Random random) {
        if (!HostileEntity.canSpawnInDark(type, world, reason, pos, random)) return false;
        ServerWorld server = world.toServerWorld();
        return server == null || !StoneFactionQuiet.released(server, pos);
    }

    private static Identifier id(String path) { return Identifier.of(ElementalWandsMod.MOD_ID, path); }

    private static Item item(String path, java.util.function.Function<Item.Settings, Item> factory) {
        RegistryKey<Item> key = RegistryKey.of(RegistryKeys.ITEM, id(path));
        return Registry.register(Registries.ITEM, key, factory.apply(new Item.Settings().registryKey(key)));
    }
}
