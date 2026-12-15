package com.anton.elementalwands.entity.undead;

import com.anton.elementalwands.ElementalWandsMod;
import com.anton.elementalwands.crypt.HollowCryptManager;
import com.anton.elementalwands.registry.ModEntities;
import com.anton.elementalwands.world.FactionGrounds;
import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricEntityTypeBuilder;
import net.minecraft.entity.EntityDimensions;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.entity.SpawnLocationTypes;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.SpawnRestriction;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroups;
import net.minecraft.item.SpawnEggItem;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.Heightmap;
import net.minecraft.world.ServerWorldAccess;

/**
 * The Mourner: its entity type, attributes and spawn egg, where it spawns, and the Hollow faction's grounds at the
 * graveyards. Registered here, not in the shared registries.
 */
public final class MournerContent {
    public static final EntityType<MournerEntity> MOURNER = Registry.register(Registries.ENTITY_TYPE, id("mourner"),
            FabricEntityTypeBuilder.<MournerEntity>create(SpawnGroup.MONSTER, MournerEntity::new)
                    .dimensions(EntityDimensions.fixed(.6f, 1.95f).withEyeHeight(1.7f)).trackRangeBlocks(80).trackedUpdateRate(2)
                    .build(RegistryKey.of(RegistryKeys.ENTITY_TYPE, id("mourner"))));

    public static final Item MOURNER_SPAWN_EGG = egg();

    /** A rare wild Mourner, alone, wherever zombies spawn at night: weight against the crawler's 45. */
    static final int WILD_WEIGHT = 2;
    /**
     * The Hollow faction at each graveyard, until its Necromancer is beaten: a Mourner or two at the graves and
     * a thicker presence of the three bodies. Radius is from the yard's centre; the yard is about 30 by 45 blocks.
     */
    static final int GROUND_RADIUS = 36;
    /** A graveyard counts as won when a won Necromancer site (its mausoleum) lies this close to its centre. */
    static final int WON_REACH = 48;

    private MournerContent() {}

    public static void init() {
        FabricDefaultAttributeRegistry.register(MOURNER, MournerEntity.createAttributes().build());
        SpawnRestriction.register(MOURNER, SpawnLocationTypes.ON_GROUND, Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, MournerContent::canSpawn);
        BiomeModifications.addSpawn(BiomeSelectors.foundInOverworld().and(BiomeSelectors.spawnsOneOf(EntityType.ZOMBIE)),
                SpawnGroup.MONSTER, MOURNER, WILD_WEIGHT, 1, 1);
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.TOOLS).register(entries -> entries.add(MOURNER_SPAWN_EGG));

        ground(MOURNER, 2, 2);
        ground(ModEntities.HOLLOW_CRAWLER, 6, 6);
        ground(ModEntities.HOLLOW_ARCHER, 3, 3);
        ground(ModEntities.HOLLOW_BRUTE, 1, 1);
    }

    private static void ground(EntityType<? extends HostileEntity> mob, int cap, int weight) {
        FactionGrounds.add(new FactionGrounds.Ground("hollow_graveyard", mob, GROUND_RADIUS, cap, weight, true, true,
                MournerContent::unbeaten));
    }

    /** Restoration: once this graveyard's Necromancer is beaten, its dead rest and it stops being a ground. */
    private static boolean unbeaten(ServerWorld world, BlockPos centre) {
        return !HollowCryptManager.wonNear(world, centre, WON_REACH);
    }

    /** Like any monster, in the dark; a wild one also needs the open sky over it, never a cave. */
    private static boolean canSpawn(EntityType<MournerEntity> type, ServerWorldAccess world, SpawnReason reason, BlockPos pos, Random random) {
        return HostileEntity.canSpawnInDark(type, world, reason, pos, random) && (reason != SpawnReason.NATURAL || world.isSkyVisible(pos));
    }

    private static Item egg() {
        RegistryKey<Item> key = RegistryKey.of(RegistryKeys.ITEM, id("mourner_spawn_egg"));
        return Registry.register(Registries.ITEM, key, new SpawnEggItem(new Item.Settings().registryKey(key).spawnEgg(MOURNER)));
    }

    private static Identifier id(String path) {
        return Identifier.of(ElementalWandsMod.MOD_ID, path);
    }
}
