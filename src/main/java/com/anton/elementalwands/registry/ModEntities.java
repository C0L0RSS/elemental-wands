package com.anton.elementalwands.registry;

import com.anton.elementalwands.ElementalWandsMod;
import com.anton.elementalwands.entity.AwakenedTreeEntity;
import com.anton.elementalwands.entity.SeedProjectileEntity;
import com.anton.elementalwands.entity.HollowPurpleOrbEntity;
import com.anton.elementalwands.entity.InfernoWaveEntity;
import com.anton.elementalwands.entity.SingularityBoltEntity;
import com.anton.elementalwands.entity.cinder.TitheCollectorEntity;
import com.anton.elementalwands.entity.FracturedGuardianEntity;
import com.anton.elementalwands.entity.GuardianRockEntity;
import com.anton.elementalwands.entity.StoneZombieEntity;
import com.anton.elementalwands.entity.VacuumBladeEntity;

import net.fabricmc.fabric.api.object.builder.v1.entity.FabricEntityTypeBuilder;
import net.minecraft.entity.EntityDimensions;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.util.Identifier;

public final class ModEntities {

        public static final EntityType<com.anton.elementalwands.entity.roc.StormRocEntity> STORM_ROC = Registry.register(
                Registries.ENTITY_TYPE, Identifier.of(ElementalWandsMod.MOD_ID, "storm_roc"),
                FabricEntityTypeBuilder.<com.anton.elementalwands.entity.roc.StormRocEntity>create(SpawnGroup.MISC,
                        com.anton.elementalwands.entity.roc.StormRocEntity::new)
                        .dimensions(EntityDimensions.fixed(5f, 7f)).trackRangeBlocks(256).trackedUpdateRate(1).disableSaving()
                        .build(RegistryKey.of(RegistryKeys.ENTITY_TYPE, Identifier.of(ElementalWandsMod.MOD_ID, "storm_roc"))));

        public static final EntityType<com.anton.elementalwands.entity.roc.RocBodyPartEntity> ROC_BODY_PART = Registry.register(
                Registries.ENTITY_TYPE, Identifier.of(ElementalWandsMod.MOD_ID, "roc_body_part"),
                FabricEntityTypeBuilder.<com.anton.elementalwands.entity.roc.RocBodyPartEntity>create(SpawnGroup.MISC,
                        com.anton.elementalwands.entity.roc.RocBodyPartEntity::new)
                        .dimensions(EntityDimensions.fixed(3.5f, 3.5f)).trackRangeBlocks(256).trackedUpdateRate(1).disableSaving()
                        .build(RegistryKey.of(RegistryKeys.ENTITY_TYPE, Identifier.of(ElementalWandsMod.MOD_ID, "roc_body_part"))));

        public static final EntityType<com.anton.elementalwands.entity.roc.RocEffectEntity> ROC_EFFECT = Registry.register(
                Registries.ENTITY_TYPE, Identifier.of(ElementalWandsMod.MOD_ID, "roc_effect"),
                FabricEntityTypeBuilder.<com.anton.elementalwands.entity.roc.RocEffectEntity>create(SpawnGroup.MISC,
                        com.anton.elementalwands.entity.roc.RocEffectEntity::new)
                        .dimensions(EntityDimensions.fixed(0.1f, 0.1f)).trackRangeBlocks(256).trackedUpdateRate(1).disableSaving()
                        .build(RegistryKey.of(RegistryKeys.ENTITY_TYPE, Identifier.of(ElementalWandsMod.MOD_ID, "roc_effect"))));



        public static final EntityType<com.anton.elementalwands.entity.PyreFrontEntity> PYRE_FRONT = Registry.register(
                Registries.ENTITY_TYPE, Identifier.of(ElementalWandsMod.MOD_ID, "pyre_front"),
                FabricEntityTypeBuilder.<com.anton.elementalwands.entity.PyreFrontEntity>create(SpawnGroup.MISC, com.anton.elementalwands.entity.PyreFrontEntity::new)
                        .dimensions(EntityDimensions.fixed(.1f, .1f)).trackRangeBlocks(96).trackedUpdateRate(1)
                        .build(RegistryKey.of(RegistryKeys.ENTITY_TYPE, Identifier.of(ElementalWandsMod.MOD_ID, "pyre_front"))));

        public static final EntityType<com.anton.elementalwands.entity.StoneClusterEntity> STONE_CLUSTER = Registry.register(
                Registries.ENTITY_TYPE, Identifier.of(ElementalWandsMod.MOD_ID,"stone_cluster"),
                EntityType.Builder.<com.anton.elementalwands.entity.StoneClusterEntity>create(
                        com.anton.elementalwands.entity.StoneClusterEntity::new,SpawnGroup.MISC)
                        .dimensions(2f,2f).maxTrackingRange(8).trackingTickInterval(1)
                        .build(RegistryKey.of(RegistryKeys.ENTITY_TYPE,Identifier.of(ElementalWandsMod.MOD_ID,"stone_cluster"))));

        public static final EntityType<SeedProjectileEntity> SEED_PROJECTILE = Registry.register(
                        Registries.ENTITY_TYPE,
                        Identifier.of(ElementalWandsMod.MOD_ID, "seed_projectile"),
                        FabricEntityTypeBuilder
                                        .<SeedProjectileEntity>create(SpawnGroup.MISC,
                                                        SeedProjectileEntity::new)
                                        .dimensions(EntityDimensions.fixed(0.25f, 0.25f))
                                        .trackRangeBlocks(64)
                                        .trackedUpdateRate(1)
                                        .build(RegistryKey.of(RegistryKeys.ENTITY_TYPE,
                                                        Identifier.of(ElementalWandsMod.MOD_ID,
                                                                        "seed_projectile"))));

        public static final EntityType<InfernoWaveEntity> INFERNO_WAVE = Registry.register(
                        Registries.ENTITY_TYPE,
                        Identifier.of(ElementalWandsMod.MOD_ID, "inferno_wave"),
                        FabricEntityTypeBuilder.<InfernoWaveEntity>create(SpawnGroup.MISC, InfernoWaveEntity::new)
                                        .dimensions(EntityDimensions.fixed(3.0f, 2.0f))
                                        .trackRangeBlocks(64)
                                        .trackedUpdateRate(1)
                                        .build(RegistryKey.of(RegistryKeys.ENTITY_TYPE,
                                                        Identifier.of(ElementalWandsMod.MOD_ID, "inferno_wave"))));

        public static final EntityType<VacuumBladeEntity> VACUUM_BLADE = Registry.register(
                        Registries.ENTITY_TYPE,
                        Identifier.of(ElementalWandsMod.MOD_ID, "vacuum_blade"),
                        FabricEntityTypeBuilder.<VacuumBladeEntity>create(SpawnGroup.MISC, VacuumBladeEntity::new)
                                        .dimensions(EntityDimensions.fixed(0.5f, 0.5f))
                                        .trackRangeBlocks(64)
                                        .trackedUpdateRate(1)
                                        .build(RegistryKey.of(RegistryKeys.ENTITY_TYPE,
                                                        Identifier.of(ElementalWandsMod.MOD_ID, "vacuum_blade"))));

        public static final EntityType<SingularityBoltEntity> SINGULARITY_BOLT = Registry.register(
                        Registries.ENTITY_TYPE,
                        Identifier.of(ElementalWandsMod.MOD_ID, "singularity_bolt"),
                        FabricEntityTypeBuilder
                                        .<SingularityBoltEntity>create(SpawnGroup.MISC, SingularityBoltEntity::new)
                                        .dimensions(EntityDimensions.fixed(0.35f, 0.35f))
                                        .trackRangeBlocks(64)
                                        .trackedUpdateRate(1)
                                        .build(RegistryKey.of(RegistryKeys.ENTITY_TYPE,
                                                        Identifier.of(ElementalWandsMod.MOD_ID, "singularity_bolt"))));

        public static final EntityType<HollowPurpleOrbEntity> HOLLOW_PURPLE_ORB = Registry.register(
                        Registries.ENTITY_TYPE,
                        Identifier.of(ElementalWandsMod.MOD_ID, "hollow_purple_orb"),
                        FabricEntityTypeBuilder
                                        .<HollowPurpleOrbEntity>create(SpawnGroup.MISC, HollowPurpleOrbEntity::new)
                                        .dimensions(EntityDimensions.fixed(6.0f, 6.0f))
                                        .trackRangeBlocks(128)
                                        .trackedUpdateRate(1)
                                        .build(RegistryKey.of(RegistryKeys.ENTITY_TYPE,
                                                        Identifier.of(ElementalWandsMod.MOD_ID, "hollow_purple_orb"))));

        public static final EntityType<AwakenedTreeEntity> AWAKENED_TREE = Registry.register(
                        Registries.ENTITY_TYPE,
                        Identifier.of(ElementalWandsMod.MOD_ID, "awakened_tree"),
                        FabricEntityTypeBuilder
                                        .<AwakenedTreeEntity>create(SpawnGroup.MISC, AwakenedTreeEntity::new)
                                        // A point anchor: wide area effects must not mistake it for a body.
                                        .dimensions(EntityDimensions.fixed(0.25f, 0.25f))
                                        .trackRangeBlocks(96)
                                        .trackedUpdateRate(3)
                                        .build(RegistryKey.of(RegistryKeys.ENTITY_TYPE,
                                                        Identifier.of(ElementalWandsMod.MOD_ID, "awakened_tree"))));

        // 1.5x vanilla zombie: 0.8 * 1.5 = 1.2 wide, 1.9 * 1.5 = 2.85 tall
        public static final EntityType<StoneZombieEntity> STONE_ZOMBIE = Registry.register(
                        Registries.ENTITY_TYPE,
                        Identifier.of(ElementalWandsMod.MOD_ID, "stone_zombie"),
                        FabricEntityTypeBuilder
                                        .<StoneZombieEntity>create(SpawnGroup.MONSTER, StoneZombieEntity::new)
                                        .dimensions(EntityDimensions.fixed(0.8f, 2.05f))
                                        .fireImmune()
                                        .trackRangeBlocks(80)
                                        .trackedUpdateRate(3)
                                        .build(RegistryKey.of(RegistryKeys.ENTITY_TYPE,
                                                        Identifier.of(ElementalWandsMod.MOD_ID, "stone_zombie"))));

        // The Tithe Collector, still saved under the fire spirit's id.
        public static final EntityType<TitheCollectorEntity> FIRE_SPIRIT = Registry.register(
                        Registries.ENTITY_TYPE,
                        Identifier.of(ElementalWandsMod.MOD_ID, "fire_spirit"),
                        FabricEntityTypeBuilder
                                        .<TitheCollectorEntity>create(SpawnGroup.MONSTER, TitheCollectorEntity::new)
                                        .dimensions(EntityDimensions.fixed(0.7f, 2.25f))
                                        .trackRangeBlocks(64)
                                        .trackedUpdateRate(3)
                                        .build(RegistryKey.of(RegistryKeys.ENTITY_TYPE,
                                                        Identifier.of(ElementalWandsMod.MOD_ID, "fire_spirit"))));

        public static final EntityType<GuardianRockEntity> GUARDIAN_ROCK = Registry.register(
                        Registries.ENTITY_TYPE, Identifier.of(ElementalWandsMod.MOD_ID, "guardian_rock"),
                        FabricEntityTypeBuilder.<GuardianRockEntity>create(SpawnGroup.MISC, GuardianRockEntity::new)
                                        .dimensions(EntityDimensions.fixed(1.4f, 1.4f))
                                        .trackRangeBlocks(96).trackedUpdateRate(1)
                                        .build(RegistryKey.of(RegistryKeys.ENTITY_TYPE,
                                                        Identifier.of(ElementalWandsMod.MOD_ID, "guardian_rock"))));

        // One column of the Scar's spike wall: solid to players, never saved.
        public static final EntityType<com.anton.elementalwands.entity.GuardianSpikeEntity> GUARDIAN_SPIKE = Registry.register(
                        Registries.ENTITY_TYPE, Identifier.of(ElementalWandsMod.MOD_ID, "guardian_spike"),
                        FabricEntityTypeBuilder.<com.anton.elementalwands.entity.GuardianSpikeEntity>create(SpawnGroup.MISC,
                                        com.anton.elementalwands.entity.GuardianSpikeEntity::new)
                                        .dimensions(EntityDimensions.fixed((float)com.anton.elementalwands.entity.GuardianScarRules.WIDTH,
                                                        (float)com.anton.elementalwands.entity.GuardianScarRules.HEIGHT))
                                        .trackRangeBlocks(96).trackedUpdateRate(20).disableSaving()
                                        .build(RegistryKey.of(RegistryKeys.ENTITY_TYPE,
                                                        Identifier.of(ElementalWandsMod.MOD_ID, "guardian_spike"))));

        // Core-sized provisional hitbox; the long hands reach beyond it.
        // Summon-only boss; its encounter controller disables aggression in Peaceful.
        public static final EntityType<FracturedGuardianEntity> FRACTURED_GUARDIAN = Registry.register(
                        Registries.ENTITY_TYPE,
                        Identifier.of(ElementalWandsMod.MOD_ID, "fractured_guardian"),
                        FabricEntityTypeBuilder
                                        .<FracturedGuardianEntity>create(SpawnGroup.MISC, FracturedGuardianEntity::new)
                                        .dimensions(EntityDimensions.fixed(3.2f, 5.2f))
                                        .trackRangeBlocks(192)
                                        .trackedUpdateRate(1)
                                        .build(RegistryKey.of(RegistryKeys.ENTITY_TYPE,
                                                        Identifier.of(ElementalWandsMod.MOD_ID, "fractured_guardian"))));

        public static final EntityType<com.anton.elementalwands.entity.FlashoverEmberEntity> FLASHOVER_EMBER = Registry.register(
                Registries.ENTITY_TYPE, Identifier.of(ElementalWandsMod.MOD_ID,"flashover_ember"),
                FabricEntityTypeBuilder.<com.anton.elementalwands.entity.FlashoverEmberEntity>create(SpawnGroup.MISC,
                        com.anton.elementalwands.entity.FlashoverEmberEntity::new)
                        .dimensions(EntityDimensions.fixed(.45f,.45f)).trackRangeBlocks(64).trackedUpdateRate(1).disableSaving()
                        .build(RegistryKey.of(RegistryKeys.ENTITY_TYPE,Identifier.of(ElementalWandsMod.MOD_ID,"flashover_ember"))));

        public static final EntityType<com.anton.elementalwands.entity.ThornLashEntity> THORN_LASH = Registry.register(
                Registries.ENTITY_TYPE, Identifier.of(ElementalWandsMod.MOD_ID,"thorn_lash"),
                FabricEntityTypeBuilder.<com.anton.elementalwands.entity.ThornLashEntity>create(SpawnGroup.MISC,
                        com.anton.elementalwands.entity.ThornLashEntity::new)
                        .dimensions(EntityDimensions.fixed(9,9)).trackRangeBlocks(64).trackedUpdateRate(1).disableSaving()
                        .build(RegistryKey.of(RegistryKeys.ENTITY_TYPE,Identifier.of(ElementalWandsMod.MOD_ID,"thorn_lash"))));

        public static final EntityType<com.anton.elementalwands.entity.OvergrowthSeedEntity> OVERGROWTH_SEED = Registry.register(
                Registries.ENTITY_TYPE, Identifier.of(ElementalWandsMod.MOD_ID,"overgrowth_seed"),
                FabricEntityTypeBuilder.<com.anton.elementalwands.entity.OvergrowthSeedEntity>create(SpawnGroup.MISC,
                        com.anton.elementalwands.entity.OvergrowthSeedEntity::new)
                        .dimensions(EntityDimensions.fixed(.4f,.4f)).trackRangeBlocks(96).trackedUpdateRate(1).disableSaving()
                        .build(RegistryKey.of(RegistryKeys.ENTITY_TYPE,Identifier.of(ElementalWandsMod.MOD_ID,"overgrowth_seed"))));

        public static final EntityType<com.anton.elementalwands.entity.SpringbloomEntity> SPRINGBLOOM = Registry.register(
                Registries.ENTITY_TYPE,Identifier.of(ElementalWandsMod.MOD_ID,"springbloom"),
                FabricEntityTypeBuilder.<com.anton.elementalwands.entity.SpringbloomEntity>create(SpawnGroup.MISC,
                        com.anton.elementalwands.entity.SpringbloomEntity::new)
                        .dimensions(EntityDimensions.fixed(2.5f,1)).trackRangeBlocks(96).trackedUpdateRate(1).disableSaving()
                        .build(RegistryKey.of(RegistryKeys.ENTITY_TYPE,Identifier.of(ElementalWandsMod.MOD_ID,"springbloom"))));

        // The turning head of a Sentry Bloom flower. Visual only: the flower's rules live in FlowerTurretManager.
        public static final EntityType<com.anton.elementalwands.entity.SentryBloomEntity> SENTRY_BLOOM = Registry.register(
                Registries.ENTITY_TYPE,Identifier.of(ElementalWandsMod.MOD_ID,"sentry_bloom"),
                FabricEntityTypeBuilder.<com.anton.elementalwands.entity.SentryBloomEntity>create(SpawnGroup.MISC,
                        com.anton.elementalwands.entity.SentryBloomEntity::new)
                        .dimensions(EntityDimensions.fixed(2.6f,2.2f)).trackRangeBlocks(96).trackedUpdateRate(2).disableSaving()
                        .build(RegistryKey.of(RegistryKeys.ENTITY_TYPE,Identifier.of(ElementalWandsMod.MOD_ID,"sentry_bloom"))));

        // The bud Sentry Bloom throws; a flower takes root where it lands.
        public static final EntityType<com.anton.elementalwands.entity.SentryBloomPodEntity> SENTRY_BLOOM_POD = Registry.register(
                Registries.ENTITY_TYPE,Identifier.of(ElementalWandsMod.MOD_ID,"sentry_bloom_pod"),
                FabricEntityTypeBuilder.<com.anton.elementalwands.entity.SentryBloomPodEntity>create(SpawnGroup.MISC,
                        com.anton.elementalwands.entity.SentryBloomPodEntity::new)
                        .dimensions(EntityDimensions.fixed(.3f,.3f)).trackRangeBlocks(96).trackedUpdateRate(1).disableSaving()
                        .build(RegistryKey.of(RegistryKeys.ENTITY_TYPE,Identifier.of(ElementalWandsMod.MOD_ID,"sentry_bloom_pod"))));

        public static final EntityType<com.anton.elementalwands.entity.TimeEchoEntity> TIME_ECHO = Registry.register(
                Registries.ENTITY_TYPE, Identifier.of(ElementalWandsMod.MOD_ID,"time_echo"),
                FabricEntityTypeBuilder.<com.anton.elementalwands.entity.TimeEchoEntity>create(SpawnGroup.MISC,
                        com.anton.elementalwands.entity.TimeEchoEntity::new)
                        .dimensions(EntityDimensions.fixed(.66f,1.82f)).trackRangeBlocks(80).trackedUpdateRate(1).disableSaving()
                        .build(RegistryKey.of(RegistryKeys.ENTITY_TYPE, Identifier.of(ElementalWandsMod.MOD_ID,"time_echo"))));

        public static final EntityType<com.anton.elementalwands.entity.StarlingEntity> STARLING = Registry.register(
                Registries.ENTITY_TYPE, Identifier.of(ElementalWandsMod.MOD_ID,"starling"),
                FabricEntityTypeBuilder.<com.anton.elementalwands.entity.StarlingEntity>create(SpawnGroup.MISC,
                        com.anton.elementalwands.entity.StarlingEntity::new)
                        .dimensions(EntityDimensions.fixed(.44f,.44f)).trackRangeBlocks(80).trackedUpdateRate(1).disableSaving()
                        .build(RegistryKey.of(RegistryKeys.ENTITY_TYPE, Identifier.of(ElementalWandsMod.MOD_ID,"starling"))));

        public static final EntityType<com.anton.elementalwands.entity.HotPotatoEntity> HOT_POTATO = Registry.register(
                Registries.ENTITY_TYPE, Identifier.of(ElementalWandsMod.MOD_ID,"hot_potato"),
                FabricEntityTypeBuilder.<com.anton.elementalwands.entity.HotPotatoEntity>create(SpawnGroup.MISC,
                        com.anton.elementalwands.entity.HotPotatoEntity::new)
                        .dimensions(EntityDimensions.fixed(.35f,.35f)).trackRangeBlocks(80).trackedUpdateRate(1).disableSaving()
                        .build(RegistryKey.of(RegistryKeys.ENTITY_TYPE, Identifier.of(ElementalWandsMod.MOD_ID,"hot_potato"))));

        public static final EntityType<com.anton.elementalwands.entity.StoneAspectEntity> SKIPPING_STONE = Registry.register(
                Registries.ENTITY_TYPE, Identifier.of(ElementalWandsMod.MOD_ID,"skipping_stone"),
                FabricEntityTypeBuilder.<com.anton.elementalwands.entity.StoneAspectEntity>create(SpawnGroup.MISC,
                        com.anton.elementalwands.entity.StoneAspectEntity::new)
                        .dimensions(EntityDimensions.fixed(.4f,.15f)).trackRangeBlocks(80).trackedUpdateRate(1).disableSaving()
                        .build(RegistryKey.of(RegistryKeys.ENTITY_TYPE, Identifier.of(ElementalWandsMod.MOD_ID,"skipping_stone"))));

        public static final EntityType<com.anton.elementalwands.entity.StoneAspectEntity> EARTH_MOUND = Registry.register(
                Registries.ENTITY_TYPE, Identifier.of(ElementalWandsMod.MOD_ID,"earth_mound"),
                FabricEntityTypeBuilder.<com.anton.elementalwands.entity.StoneAspectEntity>create(SpawnGroup.MISC,
                        com.anton.elementalwands.entity.StoneAspectEntity::new)
                        .dimensions(EntityDimensions.fixed(.9f,.38f)).trackRangeBlocks(80).trackedUpdateRate(1).disableSaving()
                        .build(RegistryKey.of(RegistryKeys.ENTITY_TYPE, Identifier.of(ElementalWandsMod.MOD_ID,"earth_mound"))));

        public static final EntityType<com.anton.elementalwands.entity.GaleDaggerEntity> GALE_DAGGER = Registry.register(
                Registries.ENTITY_TYPE,Identifier.of(ElementalWandsMod.MOD_ID,"gale_dagger"),
                FabricEntityTypeBuilder.<com.anton.elementalwands.entity.GaleDaggerEntity>create(SpawnGroup.MISC,
                        com.anton.elementalwands.entity.GaleDaggerEntity::new)
                        .dimensions(EntityDimensions.fixed(.18f,.18f)).trackRangeBlocks(96).trackedUpdateRate(1).disableSaving()
                        .build(RegistryKey.of(RegistryKeys.ENTITY_TYPE,Identifier.of(ElementalWandsMod.MOD_ID,"gale_dagger"))));

        public static final EntityType<com.anton.elementalwands.entity.AstralDoubleEntity> ASTRAL_DOUBLE = Registry.register(
                Registries.ENTITY_TYPE, Identifier.of(ElementalWandsMod.MOD_ID,"astral_double"),
                FabricEntityTypeBuilder.<com.anton.elementalwands.entity.AstralDoubleEntity>create(SpawnGroup.MISC,
                        com.anton.elementalwands.entity.AstralDoubleEntity::new)
                        .dimensions(EntityDimensions.fixed(.6f,1.8f)).trackRangeBlocks(96).trackedUpdateRate(1).disableSaving()
                        .build(RegistryKey.of(RegistryKeys.ENTITY_TYPE,Identifier.of(ElementalWandsMod.MOD_ID,"astral_double"))));
        public static final EntityType<com.anton.elementalwands.entity.AstralOrbEntity> ASTRAL_ORB = Registry.register(
                Registries.ENTITY_TYPE, Identifier.of(ElementalWandsMod.MOD_ID,"astral_orb"),
                FabricEntityTypeBuilder.<com.anton.elementalwands.entity.AstralOrbEntity>create(SpawnGroup.MISC,
                        com.anton.elementalwands.entity.AstralOrbEntity::new)
                        .dimensions(EntityDimensions.fixed(.25f,.25f)).trackRangeBlocks(96).trackedUpdateRate(1).disableSaving()
                        .build(RegistryKey.of(RegistryKeys.ENTITY_TYPE,Identifier.of(ElementalWandsMod.MOD_ID,"astral_orb"))));

        public static final EntityType<com.anton.elementalwands.entity.TimeCrystalEntity> TIME_CRYSTAL = Registry.register(
                Registries.ENTITY_TYPE, Identifier.of(ElementalWandsMod.MOD_ID,"time_crystal"),
                FabricEntityTypeBuilder.<com.anton.elementalwands.entity.TimeCrystalEntity>create(SpawnGroup.MISC,
                        com.anton.elementalwands.entity.TimeCrystalEntity::new)
                        .dimensions(EntityDimensions.fixed(.25f,.25f)).trackRangeBlocks(96).trackedUpdateRate(1).disableSaving()
                        .build(RegistryKey.of(RegistryKeys.ENTITY_TYPE,Identifier.of(ElementalWandsMod.MOD_ID,"time_crystal"))));

        public static final EntityType<com.anton.elementalwands.entity.GravityBombEntity> GRAVITY_BOMB = Registry.register(
                Registries.ENTITY_TYPE, Identifier.of(ElementalWandsMod.MOD_ID,"gravity_bomb"),
                FabricEntityTypeBuilder.<com.anton.elementalwands.entity.GravityBombEntity>create(SpawnGroup.MISC,
                        com.anton.elementalwands.entity.GravityBombEntity::new)
                        .dimensions(EntityDimensions.fixed(.3f,.3f)).trackRangeBlocks(96).trackedUpdateRate(1).disableSaving()
                        .build(RegistryKey.of(RegistryKeys.ENTITY_TYPE,Identifier.of(ElementalWandsMod.MOD_ID,"gravity_bomb"))));

        private ModEntities() {
        }

        public static final EntityType<com.anton.elementalwands.entity.FaultlineSpikeEntity> FAULTLINE_SPIKE = Registry.register(
                Registries.ENTITY_TYPE, Identifier.of(ElementalWandsMod.MOD_ID, "faultline_spike"),
                FabricEntityTypeBuilder.<com.anton.elementalwands.entity.FaultlineSpikeEntity>create(SpawnGroup.MISC,
                        com.anton.elementalwands.entity.FaultlineSpikeEntity::new)
                        .dimensions(EntityDimensions.fixed(1.1f, 1.3f)).trackRangeBlocks(64).trackedUpdateRate(1).disableSaving()
                        .build(RegistryKey.of(RegistryKeys.ENTITY_TYPE,Identifier.of(ElementalWandsMod.MOD_ID,"faultline_spike"))));

        // The Fire shardbearer's body and clips, summon-only: he has no fight yet.
        public static final EntityType<com.anton.elementalwands.entity.pyreking.PyreKingEntity> PYRE_KING = Registry.register(
                Registries.ENTITY_TYPE, Identifier.of(ElementalWandsMod.MOD_ID, "pyre_king"),
                FabricEntityTypeBuilder.<com.anton.elementalwands.entity.pyreking.PyreKingEntity>create(SpawnGroup.MISC,
                        com.anton.elementalwands.entity.pyreking.PyreKingEntity::new)
                        .dimensions(EntityDimensions.fixed(1.6f, 5f)).trackRangeBlocks(128).trackedUpdateRate(1)
                        .build(RegistryKey.of(RegistryKeys.ENTITY_TYPE, Identifier.of(ElementalWandsMod.MOD_ID, "pyre_king"))));

        // The final boss: a player-sized copy made of ink, and what clients draw of its spells.
        public static final EntityType<com.anton.elementalwands.entity.firstwizard.FirstWizardEntity> FIRST_WIZARD = Registry.register(
                Registries.ENTITY_TYPE, Identifier.of(ElementalWandsMod.MOD_ID, "first_wizard"),
                FabricEntityTypeBuilder.<com.anton.elementalwands.entity.firstwizard.FirstWizardEntity>create(SpawnGroup.MISC,
                        com.anton.elementalwands.entity.firstwizard.FirstWizardEntity::new)
                        .dimensions(EntityDimensions.fixed(.6f, 1.8f).withEyeHeight(1.62f)).trackRangeBlocks(128).trackedUpdateRate(1)
                        .build(RegistryKey.of(RegistryKeys.ENTITY_TYPE, Identifier.of(ElementalWandsMod.MOD_ID, "first_wizard"))));

        public static final EntityType<com.anton.elementalwands.entity.firstwizard.FirstWizardEffectEntity> FIRST_WIZARD_EFFECT = Registry.register(
                Registries.ENTITY_TYPE, Identifier.of(ElementalWandsMod.MOD_ID, "first_wizard_effect"),
                FabricEntityTypeBuilder.<com.anton.elementalwands.entity.firstwizard.FirstWizardEffectEntity>create(SpawnGroup.MISC,
                        com.anton.elementalwands.entity.firstwizard.FirstWizardEffectEntity::new)
                        .dimensions(EntityDimensions.fixed(.1f, .1f)).trackRangeBlocks(128).trackedUpdateRate(1).disableSaving()
                        .build(RegistryKey.of(RegistryKeys.ENTITY_TYPE, Identifier.of(ElementalWandsMod.MOD_ID, "first_wizard_effect"))));

        // The First Wizard's Sentry Bloom: a flower players break; its rules are SentryBloomSpell's.
        public static final EntityType<com.anton.elementalwands.entity.firstwizard.InkBloomEntity> FIRST_WIZARD_BLOOM = Registry.register(
                Registries.ENTITY_TYPE, Identifier.of(ElementalWandsMod.MOD_ID, "first_wizard_bloom"),
                FabricEntityTypeBuilder.<com.anton.elementalwands.entity.firstwizard.InkBloomEntity>create(SpawnGroup.MISC,
                        com.anton.elementalwands.entity.firstwizard.InkBloomEntity::new)
                        .dimensions(EntityDimensions.fixed(1.6f, 6.1f)).trackRangeBlocks(128).trackedUpdateRate(2).disableSaving()
                        .build(RegistryKey.of(RegistryKeys.ENTITY_TYPE, Identifier.of(ElementalWandsMod.MOD_ID, "first_wizard_bloom"))));

        // Small stooped caster; summon-only until its crypt exists.
        public static final EntityType<com.anton.elementalwands.entity.necromancer.NecromancerEntity> HOLLOW_NECROMANCER = Registry.register(
                Registries.ENTITY_TYPE, Identifier.of(ElementalWandsMod.MOD_ID, "hollow_necromancer"),
                FabricEntityTypeBuilder.<com.anton.elementalwands.entity.necromancer.NecromancerEntity>create(SpawnGroup.MISC,
                        com.anton.elementalwands.entity.necromancer.NecromancerEntity::new)
                        .dimensions(EntityDimensions.fixed(.7f, 2.15f)).trackRangeBlocks(128).trackedUpdateRate(1)
                        .build(RegistryKey.of(RegistryKeys.ENTITY_TYPE, Identifier.of(ElementalWandsMod.MOD_ID, "hollow_necromancer"))));

        public static final EntityType<com.anton.elementalwands.entity.necromancer.SoulBoltEntity> SOUL_BOLT = Registry.register(
                Registries.ENTITY_TYPE, Identifier.of(ElementalWandsMod.MOD_ID, "soul_bolt"),
                FabricEntityTypeBuilder.<com.anton.elementalwands.entity.necromancer.SoulBoltEntity>create(SpawnGroup.MISC,
                        com.anton.elementalwands.entity.necromancer.SoulBoltEntity::new)
                        .dimensions(EntityDimensions.fixed(.5f, .5f)).trackRangeBlocks(96).trackedUpdateRate(1).disableSaving()
                        .build(RegistryKey.of(RegistryKeys.ENTITY_TYPE, Identifier.of(ElementalWandsMod.MOD_ID, "soul_bolt"))));

        public static final EntityType<com.anton.elementalwands.entity.necromancer.GraspingHandEntity> GRASPING_HAND = Registry.register(
                Registries.ENTITY_TYPE, Identifier.of(ElementalWandsMod.MOD_ID, "grasping_hand"),
                FabricEntityTypeBuilder.<com.anton.elementalwands.entity.necromancer.GraspingHandEntity>create(SpawnGroup.MISC,
                        com.anton.elementalwands.entity.necromancer.GraspingHandEntity::new)
                        .dimensions(EntityDimensions.fixed(.5f, .5f)).trackRangeBlocks(96).trackedUpdateRate(1).disableSaving()
                        .build(RegistryKey.of(RegistryKeys.ENTITY_TYPE, Identifier.of(ElementalWandsMod.MOD_ID, "grasping_hand"))));

        public static final EntityType<com.anton.elementalwands.entity.necromancer.SoulFireballEntity> SOUL_FIREBALL = Registry.register(
                Registries.ENTITY_TYPE, Identifier.of(ElementalWandsMod.MOD_ID, "soul_fireball"),
                FabricEntityTypeBuilder.<com.anton.elementalwands.entity.necromancer.SoulFireballEntity>create(SpawnGroup.MISC,
                        com.anton.elementalwands.entity.necromancer.SoulFireballEntity::new)
                        .dimensions(EntityDimensions.fixed(.6f, .6f)).trackRangeBlocks(128).trackedUpdateRate(1).disableSaving()
                        .build(RegistryKey.of(RegistryKeys.ENTITY_TYPE, Identifier.of(ElementalWandsMod.MOD_ID, "soul_fireball"))));

        public static final EntityType<com.anton.elementalwands.entity.necromancer.HarvestSoulEntity> HARVEST_SOUL = Registry.register(
                Registries.ENTITY_TYPE, Identifier.of(ElementalWandsMod.MOD_ID, "harvest_soul"),
                FabricEntityTypeBuilder.<com.anton.elementalwands.entity.necromancer.HarvestSoulEntity>create(SpawnGroup.MISC,
                        com.anton.elementalwands.entity.necromancer.HarvestSoulEntity::new)
                        .dimensions(EntityDimensions.fixed(.7f, .9f)).trackRangeBlocks(96).trackedUpdateRate(1).disableSaving()
                        .build(RegistryKey.of(RegistryKeys.ENTITY_TYPE, Identifier.of(ElementalWandsMod.MOD_ID, "harvest_soul"))));

        // The Necromancer's intro cinematic: the zombie whose soul is torn out, and the souls that build him.
        public static final EntityType<com.anton.elementalwands.entity.necromancer.IntroZombieEntity> INTRO_ZOMBIE = Registry.register(
                Registries.ENTITY_TYPE, Identifier.of(ElementalWandsMod.MOD_ID, "intro_zombie"),
                FabricEntityTypeBuilder.<com.anton.elementalwands.entity.necromancer.IntroZombieEntity>create(SpawnGroup.MISC,
                        com.anton.elementalwands.entity.necromancer.IntroZombieEntity::new)
                        .dimensions(EntityDimensions.fixed(.6f, 1.95f)).trackRangeBlocks(128).trackedUpdateRate(1).disableSaving()
                        .build(RegistryKey.of(RegistryKeys.ENTITY_TYPE, Identifier.of(ElementalWandsMod.MOD_ID, "intro_zombie"))));

        public static final EntityType<com.anton.elementalwands.entity.necromancer.IntroSoulEntity> INTRO_SOUL = Registry.register(
                Registries.ENTITY_TYPE, Identifier.of(ElementalWandsMod.MOD_ID, "intro_soul"),
                FabricEntityTypeBuilder.<com.anton.elementalwands.entity.necromancer.IntroSoulEntity>create(SpawnGroup.MISC,
                        com.anton.elementalwands.entity.necromancer.IntroSoulEntity::new)
                        .dimensions(EntityDimensions.fixed(.7f, .9f)).trackRangeBlocks(128).trackedUpdateRate(1).disableSaving()
                        .build(RegistryKey.of(RegistryKeys.ENTITY_TYPE, Identifier.of(ElementalWandsMod.MOD_ID, "intro_soul"))));

        // The transformation cinematic's storm of souls.
        public static final EntityType<com.anton.elementalwands.entity.necromancer.TransformSoulEntity> TRANSFORM_SOUL = Registry.register(
                Registries.ENTITY_TYPE, Identifier.of(ElementalWandsMod.MOD_ID, "transform_soul"),
                FabricEntityTypeBuilder.<com.anton.elementalwands.entity.necromancer.TransformSoulEntity>create(SpawnGroup.MISC,
                        com.anton.elementalwands.entity.necromancer.TransformSoulEntity::new)
                        .dimensions(EntityDimensions.fixed(.6f, .6f)).trackRangeBlocks(128).trackedUpdateRate(1).disableSaving()
                        .build(RegistryKey.of(RegistryKeys.ENTITY_TYPE, Identifier.of(ElementalWandsMod.MOD_ID, "transform_soul"))));

        // The Guardian's intro cinematic: the zombie it smashes and tears in two.
        public static final EntityType<com.anton.elementalwands.entity.GuardianIntroZombieEntity> GUARDIAN_INTRO_ZOMBIE = Registry.register(
                Registries.ENTITY_TYPE, Identifier.of(ElementalWandsMod.MOD_ID, "guardian_intro_zombie"),
                FabricEntityTypeBuilder.<com.anton.elementalwands.entity.GuardianIntroZombieEntity>create(SpawnGroup.MISC,
                        com.anton.elementalwands.entity.GuardianIntroZombieEntity::new)
                        .dimensions(EntityDimensions.fixed(.6f, 1.95f)).trackRangeBlocks(128).trackedUpdateRate(20).disableSaving()
                        .build(RegistryKey.of(RegistryKeys.ENTITY_TYPE, Identifier.of(ElementalWandsMod.MOD_ID, "guardian_intro_zombie"))));

        // Hollow undead: night spawns in the Overworld and the Necromancer's raised army.
        public static final EntityType<com.anton.elementalwands.entity.undead.HollowCrawlerEntity> HOLLOW_CRAWLER = Registry.register(
                Registries.ENTITY_TYPE, Identifier.of(ElementalWandsMod.MOD_ID, "hollow_crawler"),
                FabricEntityTypeBuilder.<com.anton.elementalwands.entity.undead.HollowCrawlerEntity>create(SpawnGroup.MONSTER,
                        com.anton.elementalwands.entity.undead.HollowCrawlerEntity::new)
                        .dimensions(EntityDimensions.fixed(1f, .7f).withEyeHeight(.45f)).trackRangeBlocks(80).trackedUpdateRate(2)
                        .build(RegistryKey.of(RegistryKeys.ENTITY_TYPE, Identifier.of(ElementalWandsMod.MOD_ID, "hollow_crawler"))));

        public static final EntityType<com.anton.elementalwands.entity.undead.HollowArcherEntity> HOLLOW_ARCHER = Registry.register(
                Registries.ENTITY_TYPE, Identifier.of(ElementalWandsMod.MOD_ID, "hollow_archer"),
                FabricEntityTypeBuilder.<com.anton.elementalwands.entity.undead.HollowArcherEntity>create(SpawnGroup.MONSTER,
                        com.anton.elementalwands.entity.undead.HollowArcherEntity::new)
                        .dimensions(EntityDimensions.fixed(.6f, 1.95f).withEyeHeight(1.7f)).trackRangeBlocks(80).trackedUpdateRate(2)
                        .build(RegistryKey.of(RegistryKeys.ENTITY_TYPE, Identifier.of(ElementalWandsMod.MOD_ID, "hollow_archer"))));

        public static final EntityType<com.anton.elementalwands.entity.undead.HollowBruteEntity> HOLLOW_BRUTE = Registry.register(
                Registries.ENTITY_TYPE, Identifier.of(ElementalWandsMod.MOD_ID, "hollow_brute"),
                FabricEntityTypeBuilder.<com.anton.elementalwands.entity.undead.HollowBruteEntity>create(SpawnGroup.MONSTER,
                        com.anton.elementalwands.entity.undead.HollowBruteEntity::new)
                        .dimensions(EntityDimensions.fixed(.9f, 2.1f).withEyeHeight(1.85f)).trackRangeBlocks(80).trackedUpdateRate(2)
                        .build(RegistryKey.of(RegistryKeys.ENTITY_TYPE, Identifier.of(ElementalWandsMod.MOD_ID, "hollow_brute"))));

        public static void registerAll() {
                // classload hook — field initializers run on class load
        }
}
