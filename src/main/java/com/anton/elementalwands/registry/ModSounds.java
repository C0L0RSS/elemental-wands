package com.anton.elementalwands.registry;

import com.anton.elementalwands.ElementalWandsMod;

import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.sound.BlockSoundGroup;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.Identifier;

/**
 * Every sound the mod plays, named for the moment it belongs to rather than
 * for the audio behind it. {@code assets/elementalwands/sounds.json} decides
 * what each event actually plays, so audio can be replaced without touching
 * gameplay code. Do not play vanilla {@code SoundEvents} directly; add an
 * event here and map it in {@code sounds.json}.
 *
 * <p>Ids follow {@code spell.<element>.<spell>.<moment>},
 * {@code entity.<mob>.<action>.<moment>}, {@code cinematic.<scene>.<cue>} and
 * {@code world.<place>.<moment>}. See docs/reference/sound.md.
 */
public final class ModSounds {

    public static final SoundEvent WORLD_COUNTING_HOUSE_RESTORE = register("world.counting_house.restore");

    // block.ash
    public static final SoundEvent BLOCK_ASH_BREAK = register("block.ash.break");
    public static final SoundEvent BLOCK_ASH_FALL = register("block.ash.fall");
    public static final SoundEvent BLOCK_ASH_HIT = register("block.ash.hit");
    public static final SoundEvent BLOCK_ASH_PLACE = register("block.ash.place");
    public static final SoundEvent BLOCK_ASH_STEP = register("block.ash.step");

    // block.bark
    public static final SoundEvent BLOCK_BARK_BREAK = register("block.bark.break");
    public static final SoundEvent BLOCK_BARK_FALL = register("block.bark.fall");
    public static final SoundEvent BLOCK_BARK_HIT = register("block.bark.hit");
    public static final SoundEvent BLOCK_BARK_PLACE = register("block.bark.place");
    public static final SoundEvent BLOCK_BARK_STEP = register("block.bark.step");

    // block.bloom
    public static final SoundEvent BLOCK_BLOOM_BREAK = register("block.bloom.break");
    public static final SoundEvent BLOCK_BLOOM_FALL = register("block.bloom.fall");
    public static final SoundEvent BLOCK_BLOOM_HIT = register("block.bloom.hit");
    public static final SoundEvent BLOCK_BLOOM_PLACE = register("block.bloom.place");
    public static final SoundEvent BLOCK_BLOOM_STEP = register("block.bloom.step");

    // block.bone
    public static final SoundEvent BLOCK_BONE_BREAK = register("block.bone.break");
    public static final SoundEvent BLOCK_BONE_FALL = register("block.bone.fall");
    public static final SoundEvent BLOCK_BONE_HIT = register("block.bone.hit");
    public static final SoundEvent BLOCK_BONE_PLACE = register("block.bone.place");
    public static final SoundEvent BLOCK_BONE_STEP = register("block.bone.step");

    // block.bronze
    public static final SoundEvent BLOCK_BRONZE_BREAK = register("block.bronze.break");
    public static final SoundEvent BLOCK_BRONZE_FALL = register("block.bronze.fall");
    public static final SoundEvent BLOCK_BRONZE_HIT = register("block.bronze.hit");
    public static final SoundEvent BLOCK_BRONZE_PLACE = register("block.bronze.place");
    public static final SoundEvent BLOCK_BRONZE_STEP = register("block.bronze.step");

    // block.cloud
    public static final SoundEvent BLOCK_CLOUD_BREAK = register("block.cloud.break");
    public static final SoundEvent BLOCK_CLOUD_FALL = register("block.cloud.fall");
    public static final SoundEvent BLOCK_CLOUD_HIT = register("block.cloud.hit");
    public static final SoundEvent BLOCK_CLOUD_PLACE = register("block.cloud.place");
    public static final SoundEvent BLOCK_CLOUD_STEP = register("block.cloud.step");

    // block.iron
    public static final SoundEvent BLOCK_IRON_BREAK = register("block.iron.break");
    public static final SoundEvent BLOCK_IRON_FALL = register("block.iron.fall");
    public static final SoundEvent BLOCK_IRON_HIT = register("block.iron.hit");
    public static final SoundEvent BLOCK_IRON_PLACE = register("block.iron.place");
    public static final SoundEvent BLOCK_IRON_STEP = register("block.iron.step");

    // block.rune
    public static final SoundEvent BLOCK_RUNE_BREAK = register("block.rune.break");
    public static final SoundEvent BLOCK_RUNE_FALL = register("block.rune.fall");
    public static final SoundEvent BLOCK_RUNE_HIT = register("block.rune.hit");
    public static final SoundEvent BLOCK_RUNE_PLACE = register("block.rune.place");
    public static final SoundEvent BLOCK_RUNE_STEP = register("block.rune.step");

    // block.stone
    public static final SoundEvent BLOCK_STONE_BREAK = register("block.stone.break");
    public static final SoundEvent BLOCK_STONE_FALL = register("block.stone.fall");
    public static final SoundEvent BLOCK_STONE_HIT = register("block.stone.hit");
    public static final SoundEvent BLOCK_STONE_PLACE = register("block.stone.place");
    public static final SoundEvent BLOCK_STONE_STEP = register("block.stone.step");

    // cinematic.end_intro
    public static final SoundEvent CINEMATIC_END_INTRO_ARRIVAL = register("cinematic.end_intro.arrival");
    public static final SoundEvent CINEMATIC_END_INTRO_BLOOM_CHARGE = register("cinematic.end_intro.bloom_charge");
    public static final SoundEvent CINEMATIC_END_INTRO_BREATH = register("cinematic.end_intro.breath");
    public static final SoundEvent CINEMATIC_END_INTRO_BURST = register("cinematic.end_intro.burst");
    public static final SoundEvent CINEMATIC_END_INTRO_COUNTERSHOT = register("cinematic.end_intro.countershot");
    public static final SoundEvent CINEMATIC_END_INTRO_DEATH = register("cinematic.end_intro.death");
    public static final SoundEvent CINEMATIC_END_INTRO_DRAGON_GROWL = register("cinematic.end_intro.dragon_growl");
    public static final SoundEvent CINEMATIC_END_INTRO_DRAIN = register("cinematic.end_intro.drain");
    public static final SoundEvent CINEMATIC_END_INTRO_FORM = register("cinematic.end_intro.form");
    public static final SoundEvent CINEMATIC_END_INTRO_FORMED = register("cinematic.end_intro.formed");
    public static final SoundEvent CINEMATIC_END_INTRO_HURT = register("cinematic.end_intro.hurt");
    public static final SoundEvent CINEMATIC_END_INTRO_ISLAND = register("cinematic.end_intro.island");
    public static final SoundEvent CINEMATIC_END_INTRO_LASH = register("cinematic.end_intro.lash");
    public static final SoundEvent CINEMATIC_END_INTRO_POOL = register("cinematic.end_intro.pool");
    public static final SoundEvent CINEMATIC_END_INTRO_RAISE = register("cinematic.end_intro.raise");
    public static final SoundEvent CINEMATIC_END_INTRO_REPEL = register("cinematic.end_intro.repel");
    public static final SoundEvent CINEMATIC_END_INTRO_SAG = register("cinematic.end_intro.sag");
    public static final SoundEvent CINEMATIC_END_INTRO_SKIM = register("cinematic.end_intro.skim");
    public static final SoundEvent CINEMATIC_END_INTRO_SPIT = register("cinematic.end_intro.spit");
    public static final SoundEvent CINEMATIC_END_INTRO_SPLASH = register("cinematic.end_intro.splash");
    public static final SoundEvent CINEMATIC_END_INTRO_SPREAD = register("cinematic.end_intro.spread");
    public static final SoundEvent CINEMATIC_END_INTRO_STRAIN = register("cinematic.end_intro.strain");
    public static final SoundEvent CINEMATIC_END_INTRO_STRAND = register("cinematic.end_intro.strand");
    public static final SoundEvent CINEMATIC_END_INTRO_TITLE = register("cinematic.end_intro.title");
    public static final SoundEvent CINEMATIC_END_INTRO_WHIP = register("cinematic.end_intro.whip");
    public static final SoundEvent CINEMATIC_END_INTRO_WINGS = register("cinematic.end_intro.wings");
    public static final SoundEvent CINEMATIC_END_INTRO_WOUND = register("cinematic.end_intro.wound");

    // cinematic.first_wizard_transform
    public static final SoundEvent CINEMATIC_FIRST_WIZARD_TRANSFORM_BEND = register("cinematic.first_wizard_transform.bend");
    public static final SoundEvent CINEMATIC_FIRST_WIZARD_TRANSFORM_BURST = register("cinematic.first_wizard_transform.burst");
    public static final SoundEvent CINEMATIC_FIRST_WIZARD_TRANSFORM_CHARGE = register("cinematic.first_wizard_transform.charge");
    public static final SoundEvent CINEMATIC_FIRST_WIZARD_TRANSFORM_CRACK = register("cinematic.first_wizard_transform.crack");
    public static final SoundEvent CINEMATIC_FIRST_WIZARD_TRANSFORM_CRY = register("cinematic.first_wizard_transform.cry");
    public static final SoundEvent CINEMATIC_FIRST_WIZARD_TRANSFORM_DROP = register("cinematic.first_wizard_transform.drop");
    public static final SoundEvent CINEMATIC_FIRST_WIZARD_TRANSFORM_EMERGE = register("cinematic.first_wizard_transform.emerge");
    public static final SoundEvent CINEMATIC_FIRST_WIZARD_TRANSFORM_HEARTBEAT = register("cinematic.first_wizard_transform.heartbeat");
    public static final SoundEvent CINEMATIC_FIRST_WIZARD_TRANSFORM_HURT = register("cinematic.first_wizard_transform.hurt");
    public static final SoundEvent CINEMATIC_FIRST_WIZARD_TRANSFORM_LASH = register("cinematic.first_wizard_transform.lash");
    public static final SoundEvent CINEMATIC_FIRST_WIZARD_TRANSFORM_MELT = register("cinematic.first_wizard_transform.melt");
    public static final SoundEvent CINEMATIC_FIRST_WIZARD_TRANSFORM_ROAR = register("cinematic.first_wizard_transform.roar");
    public static final SoundEvent CINEMATIC_FIRST_WIZARD_TRANSFORM_RUPTURE = register("cinematic.first_wizard_transform.rupture");
    public static final SoundEvent CINEMATIC_FIRST_WIZARD_TRANSFORM_SLIDE = register("cinematic.first_wizard_transform.slide");
    public static final SoundEvent CINEMATIC_FIRST_WIZARD_TRANSFORM_SNAP = register("cinematic.first_wizard_transform.snap");
    public static final SoundEvent CINEMATIC_FIRST_WIZARD_TRANSFORM_SPLATTER = register("cinematic.first_wizard_transform.splatter");
    public static final SoundEvent CINEMATIC_FIRST_WIZARD_TRANSFORM_SPREAD = register("cinematic.first_wizard_transform.spread");
    public static final SoundEvent CINEMATIC_FIRST_WIZARD_TRANSFORM_STRAIN = register("cinematic.first_wizard_transform.strain");
    public static final SoundEvent CINEMATIC_FIRST_WIZARD_TRANSFORM_STRETCH = register("cinematic.first_wizard_transform.stretch");
    public static final SoundEvent CINEMATIC_FIRST_WIZARD_TRANSFORM_STRIKE = register("cinematic.first_wizard_transform.strike");
    public static final SoundEvent CINEMATIC_FIRST_WIZARD_TRANSFORM_SWEEP = register("cinematic.first_wizard_transform.sweep");
    public static final SoundEvent CINEMATIC_FIRST_WIZARD_TRANSFORM_WRENCH = register("cinematic.first_wizard_transform.wrench");

    // cinematic.guardian_intro
    public static final SoundEvent CINEMATIC_GUARDIAN_INTRO_FALL_GUST = register("cinematic.guardian_intro.fall_gust");
    public static final SoundEvent CINEMATIC_GUARDIAN_INTRO_FLOOR_COLLAPSE = register("cinematic.guardian_intro.floor_collapse");
    public static final SoundEvent CINEMATIC_GUARDIAN_INTRO_FLYBY_GUST = register("cinematic.guardian_intro.flyby_gust");
    public static final SoundEvent CINEMATIC_GUARDIAN_INTRO_HURL_SWING = register("cinematic.guardian_intro.hurl_swing");
    public static final SoundEvent CINEMATIC_GUARDIAN_INTRO_NAVE_AIR = register("cinematic.guardian_intro.nave_air");
    public static final SoundEvent CINEMATIC_GUARDIAN_INTRO_OVERHEAD_RUMBLE = register("cinematic.guardian_intro.overhead_rumble");
    public static final SoundEvent CINEMATIC_GUARDIAN_INTRO_SMASH_SLAM = register("cinematic.guardian_intro.smash_slam");
    public static final SoundEvent CINEMATIC_GUARDIAN_INTRO_TEAR_SNAP = register("cinematic.guardian_intro.tear_snap");
    public static final SoundEvent CINEMATIC_GUARDIAN_INTRO_TITLE_CHORD = register("cinematic.guardian_intro.title_chord");
    public static final SoundEvent CINEMATIC_GUARDIAN_INTRO_TOSS_SWING = register("cinematic.guardian_intro.toss_swing");
    public static final SoundEvent CINEMATIC_GUARDIAN_INTRO_WEIGHT_SHIFT = register("cinematic.guardian_intro.weight_shift");
    public static final SoundEvent CINEMATIC_GUARDIAN_INTRO_ZOMBIE_GROAN = register("cinematic.guardian_intro.zombie_groan");
    public static final SoundEvent CINEMATIC_GUARDIAN_INTRO_ZOMBIE_HURT = register("cinematic.guardian_intro.zombie_hurt");
    public static final SoundEvent CINEMATIC_GUARDIAN_INTRO_ZOMBIE_STEP = register("cinematic.guardian_intro.zombie_step");

    // cinematic.necromancer_intro
    public static final SoundEvent CINEMATIC_NECROMANCER_INTRO_ARCH_CRY = register("cinematic.necromancer_intro.arch_cry");
    public static final SoundEvent CINEMATIC_NECROMANCER_INTRO_ARCH_SOUL = register("cinematic.necromancer_intro.arch_soul");
    public static final SoundEvent CINEMATIC_NECROMANCER_INTRO_BEGIN_MOOD = register("cinematic.necromancer_intro.begin_mood");
    public static final SoundEvent CINEMATIC_NECROMANCER_INTRO_BRAZIER_IGNITE = register("cinematic.necromancer_intro.brazier_ignite");
    public static final SoundEvent CINEMATIC_NECROMANCER_INTRO_CRUMBLE_BONES = register("cinematic.necromancer_intro.crumble_bones");
    public static final SoundEvent CINEMATIC_NECROMANCER_INTRO_CRUMBLE_RATTLE = register("cinematic.necromancer_intro.crumble_rattle");
    public static final SoundEvent CINEMATIC_NECROMANCER_INTRO_EYES_HEARTBEAT = register("cinematic.necromancer_intro.eyes_heartbeat");
    public static final SoundEvent CINEMATIC_NECROMANCER_INTRO_EYES_IGNITE = register("cinematic.necromancer_intro.eyes_ignite");
    public static final SoundEvent CINEMATIC_NECROMANCER_INTRO_LEVEL_ROAR = register("cinematic.necromancer_intro.level_roar");
    public static final SoundEvent CINEMATIC_NECROMANCER_INTRO_PULL_CRY = register("cinematic.necromancer_intro.pull_cry");
    public static final SoundEvent CINEMATIC_NECROMANCER_INTRO_PULL_SHRIEK = register("cinematic.necromancer_intro.pull_shriek");
    public static final SoundEvent CINEMATIC_NECROMANCER_INTRO_PULL_STAFF = register("cinematic.necromancer_intro.pull_staff");
    public static final SoundEvent CINEMATIC_NECROMANCER_INTRO_RIP_DEATH = register("cinematic.necromancer_intro.rip_death");
    public static final SoundEvent CINEMATIC_NECROMANCER_INTRO_RIP_SHRIEK = register("cinematic.necromancer_intro.rip_shriek");
    public static final SoundEvent CINEMATIC_NECROMANCER_INTRO_RIP_SOUL = register("cinematic.necromancer_intro.rip_soul");
    public static final SoundEvent CINEMATIC_NECROMANCER_INTRO_SLAM_FIRE = register("cinematic.necromancer_intro.slam_fire");
    public static final SoundEvent CINEMATIC_NECROMANCER_INTRO_SLAM_FLARE = register("cinematic.necromancer_intro.slam_flare");
    public static final SoundEvent CINEMATIC_NECROMANCER_INTRO_SLAM_IMPACT = register("cinematic.necromancer_intro.slam_impact");
    public static final SoundEvent CINEMATIC_NECROMANCER_INTRO_SOUL_ARRIVE_CHARGE = register("cinematic.necromancer_intro.soul_arrive_charge");
    public static final SoundEvent CINEMATIC_NECROMANCER_INTRO_SOUL_ARRIVE_FLARE = register("cinematic.necromancer_intro.soul_arrive_flare");
    public static final SoundEvent CINEMATIC_NECROMANCER_INTRO_TITLE = register("cinematic.necromancer_intro.title");
    public static final SoundEvent CINEMATIC_NECROMANCER_INTRO_TURN_ROBE = register("cinematic.necromancer_intro.turn_robe");
    public static final SoundEvent CINEMATIC_NECROMANCER_INTRO_VICTIM_GROAN = register("cinematic.necromancer_intro.victim_groan");

    // cinematic.necromancer_transform
    public static final SoundEvent CINEMATIC_NECROMANCER_TRANSFORM_BONE_CREAKS = register("cinematic.necromancer_transform.bone_creaks");
    public static final SoundEvent CINEMATIC_NECROMANCER_TRANSFORM_BONE_SCRAPES_STONE = register("cinematic.necromancer_transform.bone_scrapes_stone");
    public static final SoundEvent CINEMATIC_NECROMANCER_TRANSFORM_BONES_CRACK = register("cinematic.necromancer_transform.bones_crack");
    public static final SoundEvent CINEMATIC_NECROMANCER_TRANSFORM_BONES_STRETCH_CRACK = register("cinematic.necromancer_transform.bones_stretch_crack");
    public static final SoundEvent CINEMATIC_NECROMANCER_TRANSFORM_BONES_STRETCH_GRIND = register("cinematic.necromancer_transform.bones_stretch_grind");
    public static final SoundEvent CINEMATIC_NECROMANCER_TRANSFORM_BRAZIERS_FLARE = register("cinematic.necromancer_transform.braziers_flare");
    public static final SoundEvent CINEMATIC_NECROMANCER_TRANSFORM_BRAZIERS_GUTTER_OUT = register("cinematic.necromancer_transform.braziers_gutter_out");
    public static final SoundEvent CINEMATIC_NECROMANCER_TRANSFORM_CHOKING = register("cinematic.necromancer_transform.choking");
    public static final SoundEvent CINEMATIC_NECROMANCER_TRANSFORM_CLAW_STRIKES_STONE = register("cinematic.necromancer_transform.claw_strikes_stone");
    public static final SoundEvent CINEMATIC_NECROMANCER_TRANSFORM_CLOTH_TEARS_RIP = register("cinematic.necromancer_transform.cloth_tears_rip");
    public static final SoundEvent CINEMATIC_NECROMANCER_TRANSFORM_CLOTH_TEARS_SHRED = register("cinematic.necromancer_transform.cloth_tears_shred");
    public static final SoundEvent CINEMATIC_NECROMANCER_TRANSFORM_CRASH_BOOM = register("cinematic.necromancer_transform.crash_boom");
    public static final SoundEvent CINEMATIC_NECROMANCER_TRANSFORM_CRASH_IMPACT = register("cinematic.necromancer_transform.crash_impact");
    public static final SoundEvent CINEMATIC_NECROMANCER_TRANSFORM_EYE_LIGHT_GUTTERS = register("cinematic.necromancer_transform.eye_light_gutters");
    public static final SoundEvent CINEMATIC_NECROMANCER_TRANSFORM_EYES_GO_DARK = register("cinematic.necromancer_transform.eyes_go_dark");
    public static final SoundEvent CINEMATIC_NECROMANCER_TRANSFORM_HALVES_RATTLE = register("cinematic.necromancer_transform.halves_rattle");
    public static final SoundEvent CINEMATIC_NECROMANCER_TRANSFORM_HAND_JERKS_UP = register("cinematic.necromancer_transform.hand_jerks_up");
    public static final SoundEvent CINEMATIC_NECROMANCER_TRANSFORM_HAND_SLAMS_DOWN = register("cinematic.necromancer_transform.hand_slams_down");
    public static final SoundEvent CINEMATIC_NECROMANCER_TRANSFORM_HEARTBEAT = register("cinematic.necromancer_transform.heartbeat");
    public static final SoundEvent CINEMATIC_NECROMANCER_TRANSFORM_HISS_OF_SMOKE = register("cinematic.necromancer_transform.hiss_of_smoke");
    public static final SoundEvent CINEMATIC_NECROMANCER_TRANSFORM_HOWL_GROWL = register("cinematic.necromancer_transform.howl_growl");
    public static final SoundEvent CINEMATIC_NECROMANCER_TRANSFORM_HOWL_ROAR = register("cinematic.necromancer_transform.howl_roar");
    public static final SoundEvent CINEMATIC_NECROMANCER_TRANSFORM_RAGS_SLAP_STONE = register("cinematic.necromancer_transform.rags_slap_stone");
    public static final SoundEvent CINEMATIC_NECROMANCER_TRANSFORM_ROBE_TEARS_APART_BOOM = register("cinematic.necromancer_transform.robe_tears_apart_boom");
    public static final SoundEvent CINEMATIC_NECROMANCER_TRANSFORM_ROBE_TEARS_APART_SHRED = register("cinematic.necromancer_transform.robe_tears_apart_shred");
    public static final SoundEvent CINEMATIC_NECROMANCER_TRANSFORM_ROBE_TEARS_APART_SURGE = register("cinematic.necromancer_transform.robe_tears_apart_surge");
    public static final SoundEvent CINEMATIC_NECROMANCER_TRANSFORM_SITS_UP = register("cinematic.necromancer_transform.sits_up");
    public static final SoundEvent CINEMATIC_NECROMANCER_TRANSFORM_SOUL_FIRE_IGNITES_FLARE = register("cinematic.necromancer_transform.soul_fire_ignites_flare");
    public static final SoundEvent CINEMATIC_NECROMANCER_TRANSFORM_SOUL_FIRE_IGNITES_HUM = register("cinematic.necromancer_transform.soul_fire_ignites_hum");
    public static final SoundEvent CINEMATIC_NECROMANCER_TRANSFORM_SOUL_STRIKES_BITE = register("cinematic.necromancer_transform.soul_strikes_bite");
    public static final SoundEvent CINEMATIC_NECROMANCER_TRANSFORM_SOUL_STRIKES_SHRIEK = register("cinematic.necromancer_transform.soul_strikes_shriek");
    public static final SoundEvent CINEMATIC_NECROMANCER_TRANSFORM_SOULS_RUSH_IN_CHARGE = register("cinematic.necromancer_transform.souls_rush_in_charge");
    public static final SoundEvent CINEMATIC_NECROMANCER_TRANSFORM_SOULS_RUSH_IN_SOUL = register("cinematic.necromancer_transform.souls_rush_in_soul");
    public static final SoundEvent CINEMATIC_NECROMANCER_TRANSFORM_SOULS_SHRIEK_FREE_RELEASE = register("cinematic.necromancer_transform.souls_shriek_free_release");
    public static final SoundEvent CINEMATIC_NECROMANCER_TRANSFORM_SOULS_SHRIEK_FREE_SCREAM = register("cinematic.necromancer_transform.souls_shriek_free_scream");
    public static final SoundEvent CINEMATIC_NECROMANCER_TRANSFORM_SOULS_SHRIEK_FREE_SHRILL = register("cinematic.necromancer_transform.souls_shriek_free_shrill");
    public static final SoundEvent CINEMATIC_NECROMANCER_TRANSFORM_SPASM = register("cinematic.necromancer_transform.spasm");
    public static final SoundEvent CINEMATIC_NECROMANCER_TRANSFORM_STAFF_SNAPS_CRACK = register("cinematic.necromancer_transform.staff_snaps_crack");
    public static final SoundEvent CINEMATIC_NECROMANCER_TRANSFORM_STAFF_SNAPS_SPLINTER = register("cinematic.necromancer_transform.staff_snaps_splinter");
    public static final SoundEvent CINEMATIC_NECROMANCER_TRANSFORM_THUD = register("cinematic.necromancer_transform.thud");
    public static final SoundEvent CINEMATIC_NECROMANCER_TRANSFORM_WAILING_STORM_MOOD = register("cinematic.necromancer_transform.wailing_storm_mood");
    public static final SoundEvent CINEMATIC_NECROMANCER_TRANSFORM_WAILING_STORM_WAIL = register("cinematic.necromancer_transform.wailing_storm_wail");
    public static final SoundEvent CINEMATIC_NECROMANCER_TRANSFORM_WHISPERS = register("cinematic.necromancer_transform.whispers");
    public static final SoundEvent CINEMATIC_NECROMANCER_TRANSFORM_WIND_RUSH = register("cinematic.necromancer_transform.wind_rush");

    // cinematic.pyre_king_intro
    public static final SoundEvent CINEMATIC_PYRE_KING_INTRO_ARMOR_SHIFT = register("cinematic.pyre_king_intro.armor_shift");
    public static final SoundEvent CINEMATIC_PYRE_KING_INTRO_BLADE_IGNITE = register("cinematic.pyre_king_intro.blade_ignite");
    public static final SoundEvent CINEMATIC_PYRE_KING_INTRO_BRAZIER_CATCH = register("cinematic.pyre_king_intro.brazier_catch");
    public static final SoundEvent CINEMATIC_PYRE_KING_INTRO_CHAIN_CREAK = register("cinematic.pyre_king_intro.chain_creak");
    public static final SoundEvent CINEMATIC_PYRE_KING_INTRO_CHAIN_HEAT = register("cinematic.pyre_king_intro.chain_heat");
    public static final SoundEvent CINEMATIC_PYRE_KING_INTRO_CHAIN_SNAP = register("cinematic.pyre_king_intro.chain_snap");
    public static final SoundEvent CINEMATIC_PYRE_KING_INTRO_CHAIN_TAUT = register("cinematic.pyre_king_intro.chain_taut");
    public static final SoundEvent CINEMATIC_PYRE_KING_INTRO_FIRE_BED = register("cinematic.pyre_king_intro.fire_bed");
    public static final SoundEvent CINEMATIC_PYRE_KING_INTRO_GRIP = register("cinematic.pyre_king_intro.grip");
    public static final SoundEvent CINEMATIC_PYRE_KING_INTRO_HALL_BED = register("cinematic.pyre_king_intro.hall_bed");
    public static final SoundEvent CINEMATIC_PYRE_KING_INTRO_IRON_TICK = register("cinematic.pyre_king_intro.iron_tick");
    public static final SoundEvent CINEMATIC_PYRE_KING_INTRO_LAND_SLAM = register("cinematic.pyre_king_intro.land_slam");
    public static final SoundEvent CINEMATIC_PYRE_KING_INTRO_LAUNCH_WHOOSH = register("cinematic.pyre_king_intro.launch_whoosh");
    public static final SoundEvent CINEMATIC_PYRE_KING_INTRO_PLOUGH_SCRAPE = register("cinematic.pyre_king_intro.plough_scrape");
    public static final SoundEvent CINEMATIC_PYRE_KING_INTRO_ROAR = register("cinematic.pyre_king_intro.roar");
    public static final SoundEvent CINEMATIC_PYRE_KING_INTRO_ROAR_LONG = register("cinematic.pyre_king_intro.roar_long");
    public static final SoundEvent CINEMATIC_PYRE_KING_INTRO_SHARD_PULSE = register("cinematic.pyre_king_intro.shard_pulse");
    public static final SoundEvent CINEMATIC_PYRE_KING_INTRO_STONE_GRIND = register("cinematic.pyre_king_intro.stone_grind");
    public static final SoundEvent CINEMATIC_PYRE_KING_INTRO_SWORD_FALL = register("cinematic.pyre_king_intro.sword_fall");
    public static final SoundEvent CINEMATIC_PYRE_KING_INTRO_SWORD_STICK = register("cinematic.pyre_king_intro.sword_stick");
    public static final SoundEvent CINEMATIC_PYRE_KING_INTRO_SWORD_TEAR = register("cinematic.pyre_king_intro.sword_tear");
    public static final SoundEvent CINEMATIC_PYRE_KING_INTRO_THROW_SWING = register("cinematic.pyre_king_intro.throw_swing");
    public static final SoundEvent CINEMATIC_PYRE_KING_INTRO_TITLE_BOOM = register("cinematic.pyre_king_intro.title_boom");

    // cinematic.storm_roc_intro
    public static final SoundEvent CINEMATIC_STORM_ROC_INTRO_AERIE = register("cinematic.storm_roc_intro.aerie");
    public static final SoundEvent CINEMATIC_STORM_ROC_INTRO_CAW = register("cinematic.storm_roc_intro.caw");
    public static final SoundEvent CINEMATIC_STORM_ROC_INTRO_CLOUD_WIND = register("cinematic.storm_roc_intro.cloud_wind");
    public static final SoundEvent CINEMATIC_STORM_ROC_INTRO_COLLAR_SNAP = register("cinematic.storm_roc_intro.collar_snap");
    public static final SoundEvent CINEMATIC_STORM_ROC_INTRO_CRACKLE = register("cinematic.storm_roc_intro.crackle");
    public static final SoundEvent CINEMATIC_STORM_ROC_INTRO_CRASH = register("cinematic.storm_roc_intro.crash");
    public static final SoundEvent CINEMATIC_STORM_ROC_INTRO_CUFF_TUG = register("cinematic.storm_roc_intro.cuff_tug");
    public static final SoundEvent CINEMATIC_STORM_ROC_INTRO_FLING = register("cinematic.storm_roc_intro.fling");
    public static final SoundEvent CINEMATIC_STORM_ROC_INTRO_ROC_LANDS = register("cinematic.storm_roc_intro.roc_lands");
    public static final SoundEvent CINEMATIC_STORM_ROC_INTRO_SCREAM = register("cinematic.storm_roc_intro.scream");
    public static final SoundEvent CINEMATIC_STORM_ROC_INTRO_SNATCH = register("cinematic.storm_roc_intro.snatch");
    public static final SoundEvent CINEMATIC_STORM_ROC_INTRO_SNOW_STEP = register("cinematic.storm_roc_intro.snow_step");
    public static final SoundEvent CINEMATIC_STORM_ROC_INTRO_STORM_BED = register("cinematic.storm_roc_intro.storm_bed");
    public static final SoundEvent CINEMATIC_STORM_ROC_INTRO_STRUGGLE = register("cinematic.storm_roc_intro.struggle");
    public static final SoundEvent CINEMATIC_STORM_ROC_INTRO_THUNDER = register("cinematic.storm_roc_intro.thunder");
    public static final SoundEvent CINEMATIC_STORM_ROC_INTRO_TITLE = register("cinematic.storm_roc_intro.title");
    public static final SoundEvent CINEMATIC_STORM_ROC_INTRO_WAND_STRIKE = register("cinematic.storm_roc_intro.wand_strike");
    public static final SoundEvent CINEMATIC_STORM_ROC_INTRO_WIND = register("cinematic.storm_roc_intro.wind");
    public static final SoundEvent CINEMATIC_STORM_ROC_INTRO_WINGBEAT = register("cinematic.storm_roc_intro.wingbeat");

    // entity.fire_spirit
    public static final SoundEvent ENTITY_FIRE_SPIRIT_AMBIENT = register("entity.fire_spirit.ambient");
    public static final SoundEvent ENTITY_FIRE_SPIRIT_DEATH = register("entity.fire_spirit.death");
    public static final SoundEvent ENTITY_FIRE_SPIRIT_HURT = register("entity.fire_spirit.hurt");
    public static final SoundEvent ENTITY_FIRE_SPIRIT_SCORCH = register("entity.fire_spirit.scorch");

    // entity.first_wizard
    public static final SoundEvent ENTITY_FIRST_WIZARD_BLINK_RIFT_ARRIVE = register("entity.first_wizard.blink_rift.arrive");
    public static final SoundEvent ENTITY_FIRST_WIZARD_BLINK_RIFT_DEPART = register("entity.first_wizard.blink_rift.depart");
    public static final SoundEvent ENTITY_FIRST_WIZARD_BLINK_RIFT_WARN = register("entity.first_wizard.blink_rift.warn");
    public static final SoundEvent ENTITY_FIRST_WIZARD_DEATH = register("entity.first_wizard.death");
    public static final SoundEvent ENTITY_FIRST_WIZARD_ENGAGE = register("entity.first_wizard.engage");
    public static final SoundEvent ENTITY_FIRST_WIZARD_FAULTLINE_CHARGE = register("entity.first_wizard.faultline.charge");
    public static final SoundEvent ENTITY_FIRST_WIZARD_FAULTLINE_ERUPT = register("entity.first_wizard.faultline.erupt");
    public static final SoundEvent ENTITY_FIRST_WIZARD_FAULTLINE_LAUNCH = register("entity.first_wizard.faultline.launch");
    public static final SoundEvent ENTITY_FIRST_WIZARD_FIREBALL_BURST = register("entity.first_wizard.fireball.burst");
    public static final SoundEvent ENTITY_FIRST_WIZARD_FIREBALL_CAST = register("entity.first_wizard.fireball.cast");
    public static final SoundEvent ENTITY_FIRST_WIZARD_FIREBALL_FLARE = register("entity.first_wizard.fireball.flare");
    public static final SoundEvent ENTITY_FIRST_WIZARD_FIREBALL_KINDLE = register("entity.first_wizard.fireball.kindle");
    public static final SoundEvent ENTITY_FIRST_WIZARD_FLAME_DRAW = register("entity.first_wizard.flame.draw");
    public static final SoundEvent ENTITY_FIRST_WIZARD_FLAME_END = register("entity.first_wizard.flame.end");
    public static final SoundEvent ENTITY_FIRST_WIZARD_FLAME_JET = register("entity.first_wizard.flame.jet");
    public static final SoundEvent ENTITY_FIRST_WIZARD_FLAME_KINDLE = register("entity.first_wizard.flame.kindle");
    public static final SoundEvent ENTITY_FIRST_WIZARD_FLAME_RELEASE = register("entity.first_wizard.flame.release");
    public static final SoundEvent ENTITY_FIRST_WIZARD_GRAVITY_WELL_CAST = register("entity.first_wizard.gravity_well.cast");
    public static final SoundEvent ENTITY_FIRST_WIZARD_GRAVITY_WELL_CHARGE = register("entity.first_wizard.gravity_well.charge");
    public static final SoundEvent ENTITY_FIRST_WIZARD_GRAVITY_WELL_CLOSE = register("entity.first_wizard.gravity_well.close");
    public static final SoundEvent ENTITY_FIRST_WIZARD_GRAVITY_WELL_COLLAPSE = register("entity.first_wizard.gravity_well.collapse");
    public static final SoundEvent ENTITY_FIRST_WIZARD_GRAVITY_WELL_FOLD = register("entity.first_wizard.gravity_well.fold");
    public static final SoundEvent ENTITY_FIRST_WIZARD_GRAVITY_WELL_OPEN = register("entity.first_wizard.gravity_well.open");
    public static final SoundEvent ENTITY_FIRST_WIZARD_GRAVITY_WELL_SHIMMER = register("entity.first_wizard.gravity_well.shimmer");
    public static final SoundEvent ENTITY_FIRST_WIZARD_HOLLOW_PURPLE_AWAKEN = register("entity.first_wizard.hollow_purple.awaken");
    public static final SoundEvent ENTITY_FIRST_WIZARD_HOLLOW_PURPLE_COLLAPSE = register("entity.first_wizard.hollow_purple.collapse");
    public static final SoundEvent ENTITY_FIRST_WIZARD_HOLLOW_PURPLE_DRAW = register("entity.first_wizard.hollow_purple.draw");
    public static final SoundEvent ENTITY_FIRST_WIZARD_HOLLOW_PURPLE_LAUNCH = register("entity.first_wizard.hollow_purple.launch");
    public static final SoundEvent ENTITY_FIRST_WIZARD_HOLLOW_PURPLE_LOOP = register("entity.first_wizard.hollow_purple.loop");
    public static final SoundEvent ENTITY_FIRST_WIZARD_HOLLOW_PURPLE_PEAK = register("entity.first_wizard.hollow_purple.peak");
    public static final SoundEvent ENTITY_FIRST_WIZARD_HURT = register("entity.first_wizard.hurt");
    public static final SoundEvent ENTITY_FIRST_WIZARD_LEAP_CHARGE = register("entity.first_wizard.leap.charge");
    public static final SoundEvent ENTITY_FIRST_WIZARD_LEAP_CRY = register("entity.first_wizard.leap.cry");
    public static final SoundEvent ENTITY_FIRST_WIZARD_LEAP_LAND = register("entity.first_wizard.leap.land");
    public static final SoundEvent ENTITY_FIRST_WIZARD_LEAP_PUSH = register("entity.first_wizard.leap.push");
    public static final SoundEvent ENTITY_FIRST_WIZARD_LEAP_SHOCK = register("entity.first_wizard.leap.shock");
    public static final SoundEvent ENTITY_FIRST_WIZARD_METEOR_BURN = register("entity.first_wizard.meteor.burn");
    public static final SoundEvent ENTITY_FIRST_WIZARD_METEOR_CAST = register("entity.first_wizard.meteor.cast");
    public static final SoundEvent ENTITY_FIRST_WIZARD_METEOR_FALL = register("entity.first_wizard.meteor.fall");
    public static final SoundEvent ENTITY_FIRST_WIZARD_METEOR_IMPACT = register("entity.first_wizard.meteor.impact");
    public static final SoundEvent ENTITY_FIRST_WIZARD_METEOR_KINDLE = register("entity.first_wizard.meteor.kindle");
    public static final SoundEvent ENTITY_FIRST_WIZARD_METEOR_WAKE = register("entity.first_wizard.meteor.wake");
    public static final SoundEvent ENTITY_FIRST_WIZARD_SENTRY_BLOOM_BEND = register("entity.first_wizard.sentry_bloom.bend");
    public static final SoundEvent ENTITY_FIRST_WIZARD_SENTRY_BLOOM_BREAK = register("entity.first_wizard.sentry_bloom.break");
    public static final SoundEvent ENTITY_FIRST_WIZARD_SENTRY_BLOOM_BUD = register("entity.first_wizard.sentry_bloom.bud");
    public static final SoundEvent ENTITY_FIRST_WIZARD_SENTRY_BLOOM_CHARGE = register("entity.first_wizard.sentry_bloom.charge");
    public static final SoundEvent ENTITY_FIRST_WIZARD_SENTRY_BLOOM_GROW = register("entity.first_wizard.sentry_bloom.grow");
    public static final SoundEvent ENTITY_FIRST_WIZARD_SENTRY_BLOOM_OPEN = register("entity.first_wizard.sentry_bloom.open");
    public static final SoundEvent ENTITY_FIRST_WIZARD_SENTRY_BLOOM_PULSE = register("entity.first_wizard.sentry_bloom.pulse");
    public static final SoundEvent ENTITY_FIRST_WIZARD_SENTRY_BLOOM_SCATTER = register("entity.first_wizard.sentry_bloom.scatter");
    public static final SoundEvent ENTITY_FIRST_WIZARD_SENTRY_BLOOM_SHOT = register("entity.first_wizard.sentry_bloom.shot");
    public static final SoundEvent ENTITY_FIRST_WIZARD_SENTRY_BLOOM_THROW = register("entity.first_wizard.sentry_bloom.throw");
    public static final SoundEvent ENTITY_FIRST_WIZARD_SENTRY_BLOOM_WILT = register("entity.first_wizard.sentry_bloom.wilt");
    public static final SoundEvent ENTITY_FIRST_WIZARD_SKY_SHEAR_CHARGE = register("entity.first_wizard.sky_shear.charge");
    public static final SoundEvent ENTITY_FIRST_WIZARD_SKY_SHEAR_RELEASE = register("entity.first_wizard.sky_shear.release");
    public static final SoundEvent ENTITY_FIRST_WIZARD_SKY_SHEAR_SLASH = register("entity.first_wizard.sky_shear.slash");
    public static final SoundEvent ENTITY_FIRST_WIZARD_SLAM_BOOM = register("entity.first_wizard.slam.boom");
    public static final SoundEvent ENTITY_FIRST_WIZARD_SLAM_CHARGE = register("entity.first_wizard.slam.charge");
    public static final SoundEvent ENTITY_FIRST_WIZARD_SLAM_CRY = register("entity.first_wizard.slam.cry");
    public static final SoundEvent ENTITY_FIRST_WIZARD_SLAM_IMPACT = register("entity.first_wizard.slam.impact");
    public static final SoundEvent ENTITY_FIRST_WIZARD_STEP = register("entity.first_wizard.step");
    public static final SoundEvent ENTITY_FIRST_WIZARD_STONE_WALL_CHARGE = register("entity.first_wizard.stone_wall.charge");
    public static final SoundEvent ENTITY_FIRST_WIZARD_STONE_WALL_LOCK = register("entity.first_wizard.stone_wall.lock");
    public static final SoundEvent ENTITY_FIRST_WIZARD_STONE_WALL_RISE = register("entity.first_wizard.stone_wall.rise");
    public static final SoundEvent ENTITY_FIRST_WIZARD_STONE_WALL_SHATTER = register("entity.first_wizard.stone_wall.shatter");
    public static final SoundEvent ENTITY_FIRST_WIZARD_SWEEP_CHARGE = register("entity.first_wizard.sweep.charge");
    public static final SoundEvent ENTITY_FIRST_WIZARD_SWEEP_IMPACT = register("entity.first_wizard.sweep.impact");
    public static final SoundEvent ENTITY_FIRST_WIZARD_SWEEP_PLANT = register("entity.first_wizard.sweep.plant");
    public static final SoundEvent ENTITY_FIRST_WIZARD_SWEEP_SWING = register("entity.first_wizard.sweep.swing");
    public static final SoundEvent ENTITY_FIRST_WIZARD_THORNBITE_BITE = register("entity.first_wizard.thornbite.bite");
    public static final SoundEvent ENTITY_FIRST_WIZARD_THORNBITE_COIL = register("entity.first_wizard.thornbite.coil");
    public static final SoundEvent ENTITY_FIRST_WIZARD_THORNBITE_HIT = register("entity.first_wizard.thornbite.hit");
    public static final SoundEvent ENTITY_FIRST_WIZARD_THORNBITE_PULSE = register("entity.first_wizard.thornbite.pulse");
    public static final SoundEvent ENTITY_FIRST_WIZARD_THORNBITE_RECOIL = register("entity.first_wizard.thornbite.recoil");
    public static final SoundEvent ENTITY_FIRST_WIZARD_THORNBITE_SNAP = register("entity.first_wizard.thornbite.snap");
    public static final SoundEvent ENTITY_FIRST_WIZARD_WAYLAY_DASH_DASH = register("entity.first_wizard.waylay_dash.dash");
    public static final SoundEvent ENTITY_FIRST_WIZARD_WAYLAY_DASH_INHALE = register("entity.first_wizard.waylay_dash.inhale");
    public static final SoundEvent ENTITY_FIRST_WIZARD_WAYLAY_DASH_LAND = register("entity.first_wizard.waylay_dash.land");

    // entity.guardian
    public static final SoundEvent ENTITY_GUARDIAN_ATTACK_WINDUP = register("entity.guardian.attack.windup");
    public static final SoundEvent ENTITY_GUARDIAN_BEAM_CHARGE = register("entity.guardian.beam.charge");
    public static final SoundEvent ENTITY_GUARDIAN_BEAM_LAUNCH = register("entity.guardian.beam.launch");
    public static final SoundEvent ENTITY_GUARDIAN_DEATH = register("entity.guardian.death");
    public static final SoundEvent ENTITY_GUARDIAN_FAN_CHARGE = register("entity.guardian.fan.charge");
    public static final SoundEvent ENTITY_GUARDIAN_FAN_LAUNCH = register("entity.guardian.fan.launch");
    public static final SoundEvent ENTITY_GUARDIAN_GROUND_IMPACT = register("entity.guardian.ground_impact");
    public static final SoundEvent ENTITY_GUARDIAN_HURT = register("entity.guardian.hurt");
    public static final SoundEvent ENTITY_GUARDIAN_LEAP_LAND_BOOM = register("entity.guardian.leap.land_boom");
    public static final SoundEvent ENTITY_GUARDIAN_LEAP_LAUNCH = register("entity.guardian.leap.launch");
    public static final SoundEvent ENTITY_GUARDIAN_LEAP_WINDUP = register("entity.guardian.leap.windup");
    public static final SoundEvent ENTITY_GUARDIAN_PULSE_BLAST_BOOM = register("entity.guardian.pulse.blast_boom");
    public static final SoundEvent ENTITY_GUARDIAN_PULSE_BLAST_SONIC = register("entity.guardian.pulse.blast_sonic");
    public static final SoundEvent ENTITY_GUARDIAN_PULSE_CHARGE = register("entity.guardian.pulse.charge");
    public static final SoundEvent ENTITY_GUARDIAN_PULSE_LOOP = register("entity.guardian.pulse.loop");
    public static final SoundEvent ENTITY_GUARDIAN_REHEARSAL_IMPACT = register("entity.guardian.rehearsal.impact");
    public static final SoundEvent ENTITY_GUARDIAN_ROCK_IMPACT = register("entity.guardian.rock.impact");
    public static final SoundEvent ENTITY_GUARDIAN_SHELL_CRACK = register("entity.guardian.shell.crack");
    public static final SoundEvent ENTITY_GUARDIAN_SHELL_BREAK_BURST_BOOM = register("entity.guardian.shell_break.burst_boom");
    public static final SoundEvent ENTITY_GUARDIAN_SHELL_BREAK_BURST_CRACK = register("entity.guardian.shell_break.burst_crack");
    public static final SoundEvent ENTITY_GUARDIAN_SHELL_BREAK_LOOP = register("entity.guardian.shell_break.loop");
    public static final SoundEvent ENTITY_GUARDIAN_SHELL_BREAK_WINDUP = register("entity.guardian.shell_break.windup");
    public static final SoundEvent ENTITY_GUARDIAN_STEP = register("entity.guardian.step");
    public static final SoundEvent ENTITY_GUARDIAN_THROW_LAUNCH = register("entity.guardian.throw.launch");
    public static final SoundEvent ENTITY_GUARDIAN_VOICE_ROAR = register("entity.guardian.voice.roar");
    public static final SoundEvent ENTITY_GUARDIAN_VOLLEY_CHARGE = register("entity.guardian.volley.charge");
    public static final SoundEvent ENTITY_GUARDIAN_VOLLEY_LAUNCH = register("entity.guardian.volley.launch");

    // entity.hollow_archer
    public static final SoundEvent ENTITY_HOLLOW_ARCHER_AMBIENT = register("entity.hollow_archer.ambient");
    public static final SoundEvent ENTITY_HOLLOW_ARCHER_DEATH = register("entity.hollow_archer.death");
    public static final SoundEvent ENTITY_HOLLOW_ARCHER_HURT = register("entity.hollow_archer.hurt");
    public static final SoundEvent ENTITY_HOLLOW_ARCHER_SHOT_LAUNCH = register("entity.hollow_archer.shot.launch");
    public static final SoundEvent ENTITY_HOLLOW_ARCHER_SHOT_WINDUP = register("entity.hollow_archer.shot.windup");
    public static final SoundEvent ENTITY_HOLLOW_ARCHER_STEP = register("entity.hollow_archer.step");

    // entity.hollow_brute
    public static final SoundEvent ENTITY_HOLLOW_BRUTE_AMBIENT = register("entity.hollow_brute.ambient");
    public static final SoundEvent ENTITY_HOLLOW_BRUTE_DEATH = register("entity.hollow_brute.death");
    public static final SoundEvent ENTITY_HOLLOW_BRUTE_HURT = register("entity.hollow_brute.hurt");
    public static final SoundEvent ENTITY_HOLLOW_BRUTE_SLAM_IMPACT = register("entity.hollow_brute.slam.impact");
    public static final SoundEvent ENTITY_HOLLOW_BRUTE_SLAM_WINDUP = register("entity.hollow_brute.slam.windup");
    public static final SoundEvent ENTITY_HOLLOW_BRUTE_STEP = register("entity.hollow_brute.step");

    // entity.hollow_crawler
    public static final SoundEvent ENTITY_HOLLOW_CRAWLER_AMBIENT = register("entity.hollow_crawler.ambient");
    public static final SoundEvent ENTITY_HOLLOW_CRAWLER_DEATH = register("entity.hollow_crawler.death");
    public static final SoundEvent ENTITY_HOLLOW_CRAWLER_HURT = register("entity.hollow_crawler.hurt");
    public static final SoundEvent ENTITY_HOLLOW_CRAWLER_RAKE_WINDUP = register("entity.hollow_crawler.rake.windup");
    public static final SoundEvent ENTITY_HOLLOW_CRAWLER_STEP = register("entity.hollow_crawler.step");

    // entity.hollow_undead
    public static final SoundEvent ENTITY_HOLLOW_UNDEAD_RISE_SOIL = register("entity.hollow_undead.rise.soil");
    public static final SoundEvent ENTITY_HOLLOW_UNDEAD_RISE_SOUL = register("entity.hollow_undead.rise.soul");

    // entity.ink_bloom
    public static final SoundEvent ENTITY_INK_BLOOM_DEATH = register("entity.ink_bloom.death");
    public static final SoundEvent ENTITY_INK_BLOOM_HURT = register("entity.ink_bloom.hurt");

    // entity.necromancer
    public static final SoundEvent ENTITY_NECROMANCER_AMBUSH_IMPACT = register("entity.necromancer.ambush.impact");
    public static final SoundEvent ENTITY_NECROMANCER_AMBUSH_WARN = register("entity.necromancer.ambush.warn");
    public static final SoundEvent ENTITY_NECROMANCER_AMBUSH_WINDUP = register("entity.necromancer.ambush.windup");
    public static final SoundEvent ENTITY_NECROMANCER_BLINK_WARN = register("entity.necromancer.blink.warn");
    public static final SoundEvent ENTITY_NECROMANCER_DEATH = register("entity.necromancer.death");
    public static final SoundEvent ENTITY_NECROMANCER_DEFLECT_HIT = register("entity.necromancer.deflect.hit");
    public static final SoundEvent ENTITY_NECROMANCER_DIVE_IMPACT_BOOM = register("entity.necromancer.dive.impact_boom");
    public static final SoundEvent ENTITY_NECROMANCER_DIVE_IMPACT_EMERGE = register("entity.necromancer.dive.impact_emerge");
    public static final SoundEvent ENTITY_NECROMANCER_DIVE_SINK = register("entity.necromancer.dive.sink");
    public static final SoundEvent ENTITY_NECROMANCER_DIVE_TUNNEL_LOOP = register("entity.necromancer.dive.tunnel_loop");
    public static final SoundEvent ENTITY_NECROMANCER_DIVE_WARN = register("entity.necromancer.dive.warn");
    public static final SoundEvent ENTITY_NECROMANCER_DIVE_WARN_LOOP = register("entity.necromancer.dive.warn_loop");
    public static final SoundEvent ENTITY_NECROMANCER_DRAIN_END = register("entity.necromancer.drain.end");
    public static final SoundEvent ENTITY_NECROMANCER_DRAIN_WINDUP = register("entity.necromancer.drain.windup");
    public static final SoundEvent ENTITY_NECROMANCER_DRAIN_WINDUP_INHALE = register("entity.necromancer.drain.windup_inhale");
    public static final SoundEvent ENTITY_NECROMANCER_ENGAGE_CALL = register("entity.necromancer.engage.call");
    public static final SoundEvent ENTITY_NECROMANCER_FRENZY_CHARGE = register("entity.necromancer.frenzy.charge");
    public static final SoundEvent ENTITY_NECROMANCER_FRENZY_RELEASE_SHRIEK = register("entity.necromancer.frenzy.release_shriek");
    public static final SoundEvent ENTITY_NECROMANCER_GRAB_HIT = register("entity.necromancer.grab.hit");
    public static final SoundEvent ENTITY_NECROMANCER_GRAB_IMPACT = register("entity.necromancer.grab.impact");
    public static final SoundEvent ENTITY_NECROMANCER_GRAB_MISS = register("entity.necromancer.grab.miss");
    public static final SoundEvent ENTITY_NECROMANCER_HANDS_CLAW_IMPACT = register("entity.necromancer.hands.claw_impact");
    public static final SoundEvent ENTITY_NECROMANCER_HANDS_IMPACT = register("entity.necromancer.hands.impact");
    public static final SoundEvent ENTITY_NECROMANCER_HANDS_WINDUP = register("entity.necromancer.hands.windup");
    public static final SoundEvent ENTITY_NECROMANCER_HARVEST_ABSORB = register("entity.necromancer.harvest.absorb");
    public static final SoundEvent ENTITY_NECROMANCER_HARVEST_RAISE = register("entity.necromancer.harvest.raise");
    public static final SoundEvent ENTITY_NECROMANCER_HARVEST_SCREAM_ROAR = register("entity.necromancer.harvest.scream_roar");
    public static final SoundEvent ENTITY_NECROMANCER_HARVEST_SCREAM_SHRIEK = register("entity.necromancer.harvest.scream_shriek");
    public static final SoundEvent ENTITY_NECROMANCER_HARVEST_SCREAM_WAIL = register("entity.necromancer.harvest.scream_wail");
    public static final SoundEvent ENTITY_NECROMANCER_HARVEST_SOUL_DESTROYED = register("entity.necromancer.harvest.soul_destroyed");
    public static final SoundEvent ENTITY_NECROMANCER_HARVEST_SOUL_HURT = register("entity.necromancer.harvest.soul_hurt");
    public static final SoundEvent ENTITY_NECROMANCER_HARVEST_SPOT_WARN = register("entity.necromancer.harvest.spot_warn");
    public static final SoundEvent ENTITY_NECROMANCER_HURT = register("entity.necromancer.hurt");
    public static final SoundEvent ENTITY_NECROMANCER_RAIN_IMPACT_BOOM = register("entity.necromancer.rain.impact_boom");
    public static final SoundEvent ENTITY_NECROMANCER_RAIN_IMPACT_SOULS = register("entity.necromancer.rain.impact_souls");
    public static final SoundEvent ENTITY_NECROMANCER_RAIN_LAUNCH = register("entity.necromancer.rain.launch");
    public static final SoundEvent ENTITY_NECROMANCER_ROBE_STEP = register("entity.necromancer.robe.step");
    public static final SoundEvent ENTITY_NECROMANCER_RUSH_BITE = register("entity.necromancer.rush.bite");
    public static final SoundEvent ENTITY_NECROMANCER_RUSH_LAUNCH = register("entity.necromancer.rush.launch");
    public static final SoundEvent ENTITY_NECROMANCER_RUSH_STEP = register("entity.necromancer.rush.step");
    public static final SoundEvent ENTITY_NECROMANCER_RUSH_THROW = register("entity.necromancer.rush.throw");
    public static final SoundEvent ENTITY_NECROMANCER_RUSH_WINDUP_CLAWS = register("entity.necromancer.rush.windup_claws");
    public static final SoundEvent ENTITY_NECROMANCER_SHIFT_WARN = register("entity.necromancer.shift.warn");
    public static final SoundEvent ENTITY_NECROMANCER_SIEGE_BEGIN_CALL = register("entity.necromancer.siege.begin_call");
    public static final SoundEvent ENTITY_NECROMANCER_SIEGE_CRASH_IMPACT = register("entity.necromancer.siege.crash_impact");
    public static final SoundEvent ENTITY_NECROMANCER_SIEGE_CRASH_SOULS = register("entity.necromancer.siege.crash_souls");
    public static final SoundEvent ENTITY_NECROMANCER_SIEGE_LANDING_WARN = register("entity.necromancer.siege.landing_warn");
    public static final SoundEvent ENTITY_NECROMANCER_SIEGE_PERCH_WARN = register("entity.necromancer.siege.perch_warn");
    public static final SoundEvent ENTITY_NECROMANCER_SIEGE_WAVE_CALL = register("entity.necromancer.siege.wave_call");
    public static final SoundEvent ENTITY_NECROMANCER_SOUL_BOLT_DOUBLE_MARKED = register("entity.necromancer.soul_bolt.double_marked");
    public static final SoundEvent ENTITY_NECROMANCER_SOUL_BOLT_IMPACT = register("entity.necromancer.soul_bolt.impact");
    public static final SoundEvent ENTITY_NECROMANCER_SOUL_BOLT_LAUNCH = register("entity.necromancer.soul_bolt.launch");
    public static final SoundEvent ENTITY_NECROMANCER_SOUL_BOLT_WINDUP = register("entity.necromancer.soul_bolt.windup");
    public static final SoundEvent ENTITY_NECROMANCER_SOUL_BOLT_WINDUP_KINDLE = register("entity.necromancer.soul_bolt.windup_kindle");
    public static final SoundEvent ENTITY_NECROMANCER_STAGGER_HIT = register("entity.necromancer.stagger.hit");
    public static final SoundEvent ENTITY_NECROMANCER_STEP = register("entity.necromancer.step");
    public static final SoundEvent ENTITY_NECROMANCER_SWIPE_SWING = register("entity.necromancer.swipe.swing");
    public static final SoundEvent ENTITY_NECROMANCER_TELEPORT_ARRIVE = register("entity.necromancer.teleport.arrive");
    public static final SoundEvent ENTITY_NECROMANCER_TELEPORT_DEPART = register("entity.necromancer.teleport.depart");
    public static final SoundEvent ENTITY_NECROMANCER_VOICE_GROWL = register("entity.necromancer.voice.growl");
    public static final SoundEvent ENTITY_NECROMANCER_VOICE_RATTLE = register("entity.necromancer.voice.rattle");
    public static final SoundEvent ENTITY_NECROMANCER_VOICE_ROAR = register("entity.necromancer.voice.roar");
    public static final SoundEvent ENTITY_NECROMANCER_VOICE_SNARL = register("entity.necromancer.voice.snarl");

    // entity.pyre_king
    public static final SoundEvent ENTITY_PYRE_KING_ARM_SWING = register("entity.pyre_king.arm.swing");
    public static final SoundEvent ENTITY_PYRE_KING_AWAKEN_FLARE = register("entity.pyre_king.awaken.flare");
    public static final SoundEvent ENTITY_PYRE_KING_AWAKEN_ROAR = register("entity.pyre_king.awaken.roar");
    public static final SoundEvent ENTITY_PYRE_KING_BLADE_CHAINED = register("entity.pyre_king.blade.chained");
    public static final SoundEvent ENTITY_PYRE_KING_BLADE_OVERHEAD = register("entity.pyre_king.blade.overhead");
    public static final SoundEvent ENTITY_PYRE_KING_BLADE_SWING = register("entity.pyre_king.blade.swing");
    public static final SoundEvent ENTITY_PYRE_KING_BLADE_WARN = register("entity.pyre_king.blade.warn");
    public static final SoundEvent ENTITY_PYRE_KING_BRAND_BURST = register("entity.pyre_king.brand.burst");
    public static final SoundEvent ENTITY_PYRE_KING_BRAND_FLARE = register("entity.pyre_king.brand.flare");
    public static final SoundEvent ENTITY_PYRE_KING_BRAND_LOOP = register("entity.pyre_king.brand.loop");
    public static final SoundEvent ENTITY_PYRE_KING_BRAND_QUENCH = register("entity.pyre_king.brand.quench");
    public static final SoundEvent ENTITY_PYRE_KING_BRAND_STRIKE = register("entity.pyre_king.brand.strike");
    public static final SoundEvent ENTITY_PYRE_KING_BRAND_WARN = register("entity.pyre_king.brand.warn");
    public static final SoundEvent ENTITY_PYRE_KING_CARRY_HIT = register("entity.pyre_king.carry.hit");
    public static final SoundEvent ENTITY_PYRE_KING_CAST_EMBED = register("entity.pyre_king.cast.embed");
    public static final SoundEvent ENTITY_PYRE_KING_CAST_RETURN = register("entity.pyre_king.cast.return");
    public static final SoundEvent ENTITY_PYRE_KING_CAST_THROW = register("entity.pyre_king.cast.throw");
    public static final SoundEvent ENTITY_PYRE_KING_CHAIN_CATCH = register("entity.pyre_king.chain.catch");
    public static final SoundEvent ENTITY_PYRE_KING_CHAIN_WARN = register("entity.pyre_king.chain.warn");
    public static final SoundEvent ENTITY_PYRE_KING_DEATH = register("entity.pyre_king.death");
    public static final SoundEvent ENTITY_PYRE_KING_DEFLECT = register("entity.pyre_king.deflect");
    public static final SoundEvent ENTITY_PYRE_KING_DRAG_RATTLE = register("entity.pyre_king.drag.rattle");
    public static final SoundEvent ENTITY_PYRE_KING_DRAG_DOWN_SLAM = register("entity.pyre_king.drag_down.slam");
    public static final SoundEvent ENTITY_PYRE_KING_EXTINGUISH = register("entity.pyre_king.extinguish");
    public static final SoundEvent ENTITY_PYRE_KING_FLOOR_IGNITE = register("entity.pyre_king.floor.ignite");
    public static final SoundEvent ENTITY_PYRE_KING_HAUL_THROW = register("entity.pyre_king.haul.throw");
    public static final SoundEvent ENTITY_PYRE_KING_HOOK_THROW = register("entity.pyre_king.hook.throw");
    public static final SoundEvent ENTITY_PYRE_KING_HURT = register("entity.pyre_king.hurt");
    public static final SoundEvent ENTITY_PYRE_KING_IGNITE_ROAR = register("entity.pyre_king.ignite.roar");
    public static final SoundEvent ENTITY_PYRE_KING_LUNGE_LAUNCH = register("entity.pyre_king.lunge.launch");
    public static final SoundEvent ENTITY_PYRE_KING_MARK = register("entity.pyre_king.mark");
    public static final SoundEvent ENTITY_PYRE_KING_ROYAL_CUT_LAND = register("entity.pyre_king.royal_cut.land");
    public static final SoundEvent ENTITY_PYRE_KING_STEP = register("entity.pyre_king.step");
    public static final SoundEvent ENTITY_PYRE_KING_STRIKE = register("entity.pyre_king.strike");
    public static final SoundEvent ENTITY_PYRE_KING_SWING_FIRE = register("entity.pyre_king.swing.fire");
    public static final SoundEvent ENTITY_PYRE_KING_UNBOUND_BLAST = register("entity.pyre_king.unbound.blast");
    public static final SoundEvent ENTITY_PYRE_KING_UNBOUND_ROAR = register("entity.pyre_king.unbound.roar");
    public static final SoundEvent ENTITY_PYRE_KING_UNBOUND_SNAP = register("entity.pyre_king.unbound.snap");
    public static final SoundEvent ENTITY_PYRE_KING_ZIP_SNAP = register("entity.pyre_king.zip.snap");
    public static final SoundEvent ENTITY_PYRE_KING_ZIP_THROW = register("entity.pyre_king.zip.throw");

    // entity.stone_zombie
    public static final SoundEvent ENTITY_STONE_ZOMBIE_AMBIENT = register("entity.stone_zombie.ambient");
    public static final SoundEvent ENTITY_STONE_ZOMBIE_DEATH = register("entity.stone_zombie.death");
    public static final SoundEvent ENTITY_STONE_ZOMBIE_HURT = register("entity.stone_zombie.hurt");
    public static final SoundEvent ENTITY_STONE_ZOMBIE_PUNCH = register("entity.stone_zombie.punch");
    public static final SoundEvent ENTITY_STONE_ZOMBIE_STEP = register("entity.stone_zombie.step");

    // entity.storm_roc
    public static final SoundEvent ENTITY_STORM_ROC_BITE_IMPACT_BOOM = register("entity.storm_roc.bite.impact_boom");
    public static final SoundEvent ENTITY_STORM_ROC_BITE_IMPACT_CRACK = register("entity.storm_roc.bite.impact_crack");
    public static final SoundEvent ENTITY_STORM_ROC_BITE_LOCK = register("entity.storm_roc.bite.lock");
    public static final SoundEvent ENTITY_STORM_ROC_CHARGE_ARRIVE = register("entity.storm_roc.charge.arrive");
    public static final SoundEvent ENTITY_STORM_ROC_CHARGE_BOLT = register("entity.storm_roc.charge.bolt");
    public static final SoundEvent ENTITY_STORM_ROC_DIVE_IMPACT = register("entity.storm_roc.dive.impact");
    public static final SoundEvent ENTITY_STORM_ROC_DIVE_WARN = register("entity.storm_roc.dive.warn");
    public static final SoundEvent ENTITY_STORM_ROC_FLYBY_WARN = register("entity.storm_roc.flyby.warn");
    public static final SoundEvent ENTITY_STORM_ROC_GALE_BEAT = register("entity.storm_roc.gale.beat");
    public static final SoundEvent ENTITY_STORM_ROC_GALE_WARN = register("entity.storm_roc.gale.warn");
    public static final SoundEvent ENTITY_STORM_ROC_HURT = register("entity.storm_roc.hurt");
    public static final SoundEvent ENTITY_STORM_ROC_LANDING_BLAST = register("entity.storm_roc.landing.blast");
    public static final SoundEvent ENTITY_STORM_ROC_LIGHTNING_IMPACT = register("entity.storm_roc.lightning.impact");
    public static final SoundEvent ENTITY_STORM_ROC_LIGHTNING_WARN = register("entity.storm_roc.lightning.warn");
    public static final SoundEvent ENTITY_STORM_ROC_POUNCE_IMPACT = register("entity.storm_roc.pounce.impact");
    public static final SoundEvent ENTITY_STORM_ROC_SMASH_IMPACT = register("entity.storm_roc.smash.impact");
    public static final SoundEvent ENTITY_STORM_ROC_SMASH_WARN = register("entity.storm_roc.smash.warn");
    public static final SoundEvent ENTITY_STORM_ROC_SPIRE_CAW_HIT = register("entity.storm_roc.spire_caw.hit");
    public static final SoundEvent ENTITY_STORM_ROC_STAMPEDE_SKID = register("entity.storm_roc.stampede.skid");
    public static final SoundEvent ENTITY_STORM_ROC_STAMPEDE_STEP = register("entity.storm_roc.stampede.step");
    public static final SoundEvent ENTITY_STORM_ROC_STAMPEDE_WINDUP = register("entity.storm_roc.stampede.windup");
    public static final SoundEvent ENTITY_STORM_ROC_STORM_THUNDER = register("entity.storm_roc.storm.thunder");
    public static final SoundEvent ENTITY_STORM_ROC_SWEEP_SLASH = register("entity.storm_roc.sweep.slash");
    public static final SoundEvent ENTITY_STORM_ROC_SWEEP_WARN = register("entity.storm_roc.sweep.warn");
    public static final SoundEvent ENTITY_STORM_ROC_TALONS_APPROACH = register("entity.storm_roc.talons.approach");
    public static final SoundEvent ENTITY_STORM_ROC_TALONS_LOCK = register("entity.storm_roc.talons.lock");
    public static final SoundEvent ENTITY_STORM_ROC_TALONS_RAKE = register("entity.storm_roc.talons.rake");
    public static final SoundEvent ENTITY_STORM_ROC_THUNDERCLAP_IMPACT = register("entity.storm_roc.thunderclap.impact");
    public static final SoundEvent ENTITY_STORM_ROC_TORNADO_CATCH = register("entity.storm_roc.tornado.catch");
    public static final SoundEvent ENTITY_STORM_ROC_TORNADO_FLING = register("entity.storm_roc.tornado.fling");
    public static final SoundEvent ENTITY_STORM_ROC_TORNADO_LAND = register("entity.storm_roc.tornado.land");
    public static final SoundEvent ENTITY_STORM_ROC_TORNADO_LOOP = register("entity.storm_roc.tornado.loop");
    public static final SoundEvent ENTITY_STORM_ROC_TORNADO_WARN = register("entity.storm_roc.tornado.warn");
    public static final SoundEvent ENTITY_STORM_ROC_VOICE_CAW = register("entity.storm_roc.voice.caw");
    public static final SoundEvent ENTITY_STORM_ROC_VOICE_DEATH = register("entity.storm_roc.voice.death");
    public static final SoundEvent ENTITY_STORM_ROC_VOICE_INHALE = register("entity.storm_roc.voice.inhale");
    public static final SoundEvent ENTITY_STORM_ROC_VOICE_SCREAM = register("entity.storm_roc.voice.scream");
    public static final SoundEvent ENTITY_STORM_ROC_VOICE_SNORT = register("entity.storm_roc.voice.snort");
    public static final SoundEvent ENTITY_STORM_ROC_VOLLEY_FAN = register("entity.storm_roc.volley.fan");
    public static final SoundEvent ENTITY_STORM_ROC_VOLLEY_HIT = register("entity.storm_roc.volley.hit");
    public static final SoundEvent ENTITY_STORM_ROC_VOLLEY_STICK = register("entity.storm_roc.volley.stick");
    public static final SoundEvent ENTITY_STORM_ROC_VOLLEY_WARN = register("entity.storm_roc.volley.warn");
    public static final SoundEvent ENTITY_STORM_ROC_WING_FLAP = register("entity.storm_roc.wing.flap");
    public static final SoundEvent ENTITY_STORM_ROC_WING_SWOOP = register("entity.storm_roc.wing.swoop");
    public static final SoundEvent ENTITY_STORM_ROC_WING_TAKEOFF = register("entity.storm_roc.wing.takeoff");

    // spell.fire
    public static final SoundEvent SPELL_FIRE_DRAGONS_PYRE_CAST = register("spell.fire.dragons_pyre.cast");
    public static final SoundEvent SPELL_FIRE_FIRE_LEAP_LAND = register("spell.fire.fire_leap.land");
    public static final SoundEvent SPELL_FIRE_FIRE_LEAP_LAUNCH = register("spell.fire.fire_leap.launch");
    public static final SoundEvent SPELL_FIRE_FLAMETHROWER_LOOP = register("spell.fire.flamethrower.loop");
    public static final SoundEvent SPELL_FIRE_FLAMETHROWER_OVERHEAT = register("spell.fire.flamethrower.overheat");
    public static final SoundEvent SPELL_FIRE_FLASHOVER_BLAST = register("spell.fire.flashover.blast");
    public static final SoundEvent SPELL_FIRE_FLASHOVER_CAST = register("spell.fire.flashover.cast");
    public static final SoundEvent SPELL_FIRE_FORGE_BREATH_IGNITE = register("spell.fire.forge_breath.ignite");
    public static final SoundEvent SPELL_FIRE_FORGE_BREATH_SMELT = register("spell.fire.forge_breath.smelt");
    public static final SoundEvent SPELL_FIRE_HOT_POTATO_BAT = register("spell.fire.hot_potato.bat");
    public static final SoundEvent SPELL_FIRE_HOT_POTATO_EXPIRE = register("spell.fire.hot_potato.expire");
    public static final SoundEvent SPELL_FIRE_HOT_POTATO_POP = register("spell.fire.hot_potato.pop");
    public static final SoundEvent SPELL_FIRE_HOT_POTATO_QUENCH = register("spell.fire.hot_potato.quench");
    public static final SoundEvent SPELL_FIRE_HOT_POTATO_STICK = register("spell.fire.hot_potato.stick");
    public static final SoundEvent SPELL_FIRE_HOT_POTATO_THROW = register("spell.fire.hot_potato.throw");
    public static final SoundEvent SPELL_FIRE_HOT_POTATO_TICK = register("spell.fire.hot_potato.tick");
    public static final SoundEvent SPELL_FIRE_INFERNO_WAVE_CAST = register("spell.fire.inferno_wave.cast");
    public static final SoundEvent SPELL_FIRE_INFERNO_WAVE_HIT = register("spell.fire.inferno_wave.hit");
    public static final SoundEvent SPELL_FIRE_METEOR_CAST = register("spell.fire.meteor.cast");
    public static final SoundEvent SPELL_FIRE_METEOR_CAST_LOW = register("spell.fire.meteor.cast_low");
    public static final SoundEvent SPELL_FIRE_METEOR_IMPACT_BLAST = register("spell.fire.meteor.impact_blast");
    public static final SoundEvent SPELL_FIRE_METEOR_IMPACT_BOOM = register("spell.fire.meteor.impact_boom");
    public static final SoundEvent SPELL_FIRE_POWDER_TRAIL_BURN = register("spell.fire.powder_trail.burn");
    public static final SoundEvent SPELL_FIRE_POWDER_TRAIL_FIZZLE = register("spell.fire.powder_trail.fizzle");
    public static final SoundEvent SPELL_FIRE_POWDER_TRAIL_LAY = register("spell.fire.powder_trail.lay");
    public static final SoundEvent SPELL_FIRE_POWDER_TRAIL_PRIME = register("spell.fire.powder_trail.prime");
    public static final SoundEvent SPELL_FIRE_POWDER_TRAIL_SPARK = register("spell.fire.powder_trail.spark");

    // spell.nature
    public static final SoundEvent SPELL_NATURE_FULL_BLOOM_CAST = register("spell.nature.full_bloom.cast");
    public static final SoundEvent SPELL_NATURE_OVERGROWTH_AWAKEN = register("spell.nature.overgrowth.awaken");
    public static final SoundEvent SPELL_NATURE_OVERGROWTH_BREAK = register("spell.nature.overgrowth.break");
    public static final SoundEvent SPELL_NATURE_OVERGROWTH_CAST = register("spell.nature.overgrowth.cast");
    public static final SoundEvent SPELL_NATURE_OVERGROWTH_EMPOWER = register("spell.nature.overgrowth.empower");
    public static final SoundEvent SPELL_NATURE_OVERGROWTH_END = register("spell.nature.overgrowth.end");
    public static final SoundEvent SPELL_NATURE_OVERGROWTH_GROW_CANOPY = register("spell.nature.overgrowth.grow_canopy");
    public static final SoundEvent SPELL_NATURE_OVERGROWTH_GROW_STAGE = register("spell.nature.overgrowth.grow_stage");
    public static final SoundEvent SPELL_NATURE_OVERRIPE_BURST = register("spell.nature.overripe.burst");
    public static final SoundEvent SPELL_NATURE_SEED_CAST = register("spell.nature.seed.cast");
    public static final SoundEvent SPELL_NATURE_SEED_HIT = register("spell.nature.seed.hit");
    public static final SoundEvent SPELL_NATURE_SEED_HIT_BLOCK = register("spell.nature.seed.hit_block");
    public static final SoundEvent SPELL_NATURE_SENTRY_BLOOM_COLLECT = register("spell.nature.sentry_bloom.collect");
    public static final SoundEvent SPELL_NATURE_SENTRY_BLOOM_GROW = register("spell.nature.sentry_bloom.grow");
    public static final SoundEvent SPELL_NATURE_SENTRY_BLOOM_PLANT = register("spell.nature.sentry_bloom.plant");
    public static final SoundEvent SPELL_NATURE_SENTRY_BLOOM_SHOT = register("spell.nature.sentry_bloom.shot");
    public static final SoundEvent SPELL_NATURE_SENTRY_BLOOM_THROW = register("spell.nature.sentry_bloom.throw");
    public static final SoundEvent SPELL_NATURE_SENTRY_BLOOM_WILT = register("spell.nature.sentry_bloom.wilt");
    public static final SoundEvent SPELL_NATURE_SHOULDER_BLOOM_PLANT = register("spell.nature.shoulder_bloom.plant");
    public static final SoundEvent SPELL_NATURE_SPRINGBLOOM_CAST = register("spell.nature.springbloom.cast");
    public static final SoundEvent SPELL_NATURE_SPRINGBLOOM_LAND = register("spell.nature.springbloom.land");
    public static final SoundEvent SPELL_NATURE_SPRINGBLOOM_LAUNCH = register("spell.nature.springbloom.launch");
    public static final SoundEvent SPELL_NATURE_THORNBITE_CAST = register("spell.nature.thornbite.cast");
    public static final SoundEvent SPELL_NATURE_THORNBITE_HIT = register("spell.nature.thornbite.hit");
    public static final SoundEvent SPELL_NATURE_VINE_SWING_CAST = register("spell.nature.vine_swing.cast");
    public static final SoundEvent SPELL_NATURE_VINE_SWING_RELEASE = register("spell.nature.vine_swing.release");

    // spell.none
    public static final SoundEvent SPELL_NONE_FRACTURED_BEAM_CAST = register("spell.none.fractured_beam.cast");

    // spell.space
    public static final SoundEvent SPELL_SPACE_ASTRAL_DOUBLE_CAST = register("spell.space.astral_double.cast");
    public static final SoundEvent SPELL_SPACE_ASTRAL_DOUBLE_CHIME = register("spell.space.astral_double.chime");
    public static final SoundEvent SPELL_SPACE_ASTRAL_DOUBLE_TELEPORT = register("spell.space.astral_double.teleport");
    public static final SoundEvent SPELL_SPACE_BLINK_RIFT_CAST = register("spell.space.blink_rift.cast");
    public static final SoundEvent SPELL_SPACE_BLINK_RIFT_FAIL = register("spell.space.blink_rift.fail");
    public static final SoundEvent SPELL_SPACE_DEJA_VU_ARM = register("spell.space.deja_vu.arm");
    public static final SoundEvent SPELL_SPACE_DEJA_VU_MARK = register("spell.space.deja_vu.mark");
    public static final SoundEvent SPELL_SPACE_DEJA_VU_SHATTER = register("spell.space.deja_vu.shatter");
    public static final SoundEvent SPELL_SPACE_DEJA_VU_TRIGGER = register("spell.space.deja_vu.trigger");
    public static final SoundEvent SPELL_SPACE_GRAVITY_WELL_CAST = register("spell.space.gravity_well.cast");
    public static final SoundEvent SPELL_SPACE_GRAVITY_WELL_COLLAPSE_BURST = register("spell.space.gravity_well.collapse_burst");
    public static final SoundEvent SPELL_SPACE_GRAVITY_WELL_COLLAPSE_CHARGE = register("spell.space.gravity_well.collapse_charge");
    public static final SoundEvent SPELL_SPACE_GRAVITY_WELL_LAND = register("spell.space.gravity_well.land");
    public static final SoundEvent SPELL_SPACE_HOLLOW_PURPLE_CHARGE = register("spell.space.hollow_purple.charge");
    public static final SoundEvent SPELL_SPACE_HOLLOW_PURPLE_CHARGE_CHIME = register("spell.space.hollow_purple.charge_chime");
    public static final SoundEvent SPELL_SPACE_HOLLOW_PURPLE_CHARGE_PEAK = register("spell.space.hollow_purple.charge_peak");
    public static final SoundEvent SPELL_SPACE_HOLLOW_PURPLE_COLLAPSE_BOOM = register("spell.space.hollow_purple.collapse_boom");
    public static final SoundEvent SPELL_SPACE_HOLLOW_PURPLE_COLLAPSE_IMPLODE = register("spell.space.hollow_purple.collapse_implode");
    public static final SoundEvent SPELL_SPACE_HOLLOW_PURPLE_LAUNCH = register("spell.space.hollow_purple.launch");
    public static final SoundEvent SPELL_SPACE_HOLLOW_PURPLE_LOOP = register("spell.space.hollow_purple.loop");
    public static final SoundEvent SPELL_SPACE_SINGULARITY_BOLT_CAST = register("spell.space.singularity_bolt.cast");
    public static final SoundEvent SPELL_SPACE_SINGULARITY_BOLT_IMPACT = register("spell.space.singularity_bolt.impact");
    public static final SoundEvent SPELL_SPACE_STARLINGS_BREAK = register("spell.space.starlings.break");
    public static final SoundEvent SPELL_SPACE_STARLINGS_CAST = register("spell.space.starlings.cast");
    public static final SoundEvent SPELL_SPACE_STARLINGS_PULSE = register("spell.space.starlings.pulse");

    // spell.stone
    public static final SoundEvent SPELL_STONE_EARTHDIVE_SINK = register("spell.stone.earthdive.sink");
    public static final SoundEvent SPELL_STONE_EARTHDIVE_SURFACE = register("spell.stone.earthdive.surface");
    public static final SoundEvent SPELL_STONE_FAULTLINE_CAST = register("spell.stone.faultline.cast");
    public static final SoundEvent SPELL_STONE_FAULTLINE_ERUPT = register("spell.stone.faultline.erupt");
    public static final SoundEvent SPELL_STONE_GATHERED_MASS_GATHER = register("spell.stone.gathered_mass.gather");
    public static final SoundEvent SPELL_STONE_GATHERED_MASS_IMPACT = register("spell.stone.gathered_mass.impact");
    public static final SoundEvent SPELL_STONE_GATHERED_MASS_LAUNCH = register("spell.stone.gathered_mass.launch");
    public static final SoundEvent SPELL_STONE_JUGGERNAUT_CAST = register("spell.stone.juggernaut.cast");
    public static final SoundEvent SPELL_STONE_JUGGERNAUT_FULL_SPEED = register("spell.stone.juggernaut.full_speed");
    public static final SoundEvent SPELL_STONE_JUGGERNAUT_IMPACT = register("spell.stone.juggernaut.impact");
    public static final SoundEvent SPELL_STONE_JUGGERNAUT_STEP = register("spell.stone.juggernaut.step");
    public static final SoundEvent SPELL_STONE_SKIPPING_STONE_HIT = register("spell.stone.skipping_stone.hit");
    public static final SoundEvent SPELL_STONE_SKIPPING_STONE_THROW = register("spell.stone.skipping_stone.throw");
    public static final SoundEvent SPELL_STONE_STONE_WALL_BREAK_BY_GUARDIAN = register("spell.stone.stone_wall.break_by_guardian");
    public static final SoundEvent SPELL_STONE_STONE_WALL_CAST = register("spell.stone.stone_wall.cast");
    public static final SoundEvent SPELL_STONE_STONE_WALL_SETTLE = register("spell.stone.stone_wall.settle");
    public static final SoundEvent SPELL_STONE_STONE_WALL_SHATTER = register("spell.stone.stone_wall.shatter");
    public static final SoundEvent SPELL_STONE_STONE_WALL_STRESS = register("spell.stone.stone_wall.stress");
    public static final SoundEvent SPELL_STONE_TITAN_DOME_CAST = register("spell.stone.titan_dome.cast");
    public static final SoundEvent SPELL_STONE_TITAN_DOME_COLLAPSE_BOOM = register("spell.stone.titan_dome.collapse_boom");
    public static final SoundEvent SPELL_STONE_TITAN_DOME_COLLAPSE_CRACK = register("spell.stone.titan_dome.collapse_crack");
    public static final SoundEvent SPELL_STONE_TITAN_DOME_FORM = register("spell.stone.titan_dome.form");
    public static final SoundEvent SPELL_STONE_TITAN_DOME_FORMED = register("spell.stone.titan_dome.formed");
    public static final SoundEvent SPELL_STONE_TITAN_DOME_REPAIR = register("spell.stone.titan_dome.repair");

    // spell.wind
    public static final SoundEvent SPELL_WIND_BLADES_HIT = register("spell.wind.blades.hit");
    public static final SoundEvent SPELL_WIND_BOOMERANG_BLADE_CATCH = register("spell.wind.boomerang_blade.catch");
    public static final SoundEvent SPELL_WIND_BOOMERANG_BLADE_RETURN = register("spell.wind.boomerang_blade.return");
    public static final SoundEvent SPELL_WIND_BOOMERANG_BLADE_THROW = register("spell.wind.boomerang_blade.throw");
    public static final SoundEvent SPELL_WIND_CLOUD_NINE_CAST = register("spell.wind.cloud_nine.cast");
    public static final SoundEvent SPELL_WIND_GALE_DAGGERS_LAUNCH = register("spell.wind.gale_daggers.launch");
    public static final SoundEvent SPELL_WIND_GALE_DAGGERS_PREPARE = register("spell.wind.gale_daggers.prepare");
    public static final SoundEvent SPELL_WIND_ORBITING_BLADES_CAST = register("spell.wind.orbiting_blades.cast");
    public static final SoundEvent SPELL_WIND_SKY_SHEAR_CAST = register("spell.wind.sky_shear.cast");
    public static final SoundEvent SPELL_WIND_SKY_SHEAR_HIT = register("spell.wind.sky_shear.hit");
    public static final SoundEvent SPELL_WIND_UPDRAFT_CAST = register("spell.wind.updraft.cast");
    public static final SoundEvent SPELL_WIND_WAYLAY_DASH_CAST = register("spell.wind.waylay_dash.cast");
    public static final SoundEvent SPELL_WIND_ZEPHYR_STRIKE_CAST = register("spell.wind.zephyr_strike.cast");
    public static final SoundEvent SPELL_WIND_ZEPHYR_STRIKE_LAND = register("spell.wind.zephyr_strike.land");

    // ui.wand
    public static final SoundEvent UI_WAND_BEARING = register("ui.wand.bearing");
    public static final SoundEvent UI_WAND_CONFIRM = register("ui.wand.confirm");
    public static final SoundEvent UI_WAND_LEVEL_UP = register("ui.wand.level_up");
    public static final SoundEvent UI_WAND_PAGE = register("ui.wand.page");
    public static final SoundEvent UI_WAND_SELECT = register("ui.wand.select");

    // world.church
    public static final SoundEvent WORLD_CHURCH_OFFERING_CHIME = register("world.church.offering_chime");
    public static final SoundEvent WORLD_CHURCH_OFFERING_RESONATE = register("world.church.offering_resonate");
    public static final SoundEvent WORLD_CHURCH_RESTORED_BELL = register("world.church.restored_bell");

    // world.crypt
    public static final SoundEvent WORLD_CRYPT_RITUAL_RUMBLE = register("world.crypt.ritual_rumble");
    public static final SoundEvent WORLD_CRYPT_RITUAL_SOULS = register("world.crypt.ritual_souls");

    // world.guardian_arena
    public static final SoundEvent WORLD_GUARDIAN_ARENA_RITUAL_ACTIVATE = register("world.guardian_arena.ritual_activate");
    public static final SoundEvent WORLD_GUARDIAN_ARENA_RITUAL_CHARGE = register("world.guardian_arena.ritual_charge");

    // world.pyre_gate
    public static final SoundEvent WORLD_PYRE_GATE_IGNITE = register("world.pyre_gate.ignite");
    public static final SoundEvent WORLD_PYRE_GATE_OPEN = register("world.pyre_gate.open");
    public static final SoundEvent WORLD_PYRE_GATE_VEIL = register("world.pyre_gate.veil");

    // world.pyre_hall
    public static final SoundEvent WORLD_PYRE_HALL_EMBERS = register("world.pyre_hall.embers");

    // world.storm_aerie
    public static final SoundEvent WORLD_STORM_AERIE_TOLL_RESONATE = register("world.storm_aerie.toll_resonate");
    public static final SoundEvent WORLD_STORM_AERIE_TOLL_STRIKE = register("world.storm_aerie.toll_strike");

    // Only assigned to blocks registered by this mod.
    public static final BlockSoundGroup RUNE = new BlockSoundGroup(1f, 1f,
            BLOCK_RUNE_BREAK, BLOCK_RUNE_STEP, BLOCK_RUNE_PLACE,
            BLOCK_RUNE_HIT, BLOCK_RUNE_FALL);
    public static final BlockSoundGroup STONE = new BlockSoundGroup(1f, 1f,
            BLOCK_STONE_BREAK, BLOCK_STONE_STEP, BLOCK_STONE_PLACE,
            BLOCK_STONE_HIT, BLOCK_STONE_FALL);
    public static final BlockSoundGroup ASH = new BlockSoundGroup(1f, 1f,
            BLOCK_ASH_BREAK, BLOCK_ASH_STEP, BLOCK_ASH_PLACE,
            BLOCK_ASH_HIT, BLOCK_ASH_FALL);
    public static final BlockSoundGroup IRON = new BlockSoundGroup(1f, 1f,
            BLOCK_IRON_BREAK, BLOCK_IRON_STEP, BLOCK_IRON_PLACE,
            BLOCK_IRON_HIT, BLOCK_IRON_FALL);
    public static final BlockSoundGroup BRONZE = new BlockSoundGroup(1f, 1f,
            BLOCK_BRONZE_BREAK, BLOCK_BRONZE_STEP, BLOCK_BRONZE_PLACE,
            BLOCK_BRONZE_HIT, BLOCK_BRONZE_FALL);
    public static final BlockSoundGroup BLOOM = new BlockSoundGroup(1f, 1f,
            BLOCK_BLOOM_BREAK, BLOCK_BLOOM_STEP, BLOCK_BLOOM_PLACE,
            BLOCK_BLOOM_HIT, BLOCK_BLOOM_FALL);
    public static final BlockSoundGroup BARK = new BlockSoundGroup(1f, 1f,
            BLOCK_BARK_BREAK, BLOCK_BARK_STEP, BLOCK_BARK_PLACE,
            BLOCK_BARK_HIT, BLOCK_BARK_FALL);
    public static final BlockSoundGroup CLOUD = new BlockSoundGroup(1f, 1f,
            BLOCK_CLOUD_BREAK, BLOCK_CLOUD_STEP, BLOCK_CLOUD_PLACE,
            BLOCK_CLOUD_HIT, BLOCK_CLOUD_FALL);
    public static final BlockSoundGroup BONE = new BlockSoundGroup(1f, 1f,
            BLOCK_BONE_BREAK, BLOCK_BONE_STEP, BLOCK_BONE_PLACE,
            BLOCK_BONE_HIT, BLOCK_BONE_FALL);

    private ModSounds() {
    }

    /**
     * Class-load hook. Call once from the common mod initializer so every
     * event is registered before the registries freeze.
     */
    public static void registerAll() {
    }

    /**
     * Set a warning's range from the farthest intended target. Above unity Minecraft
     * extends the falloff by 16 blocks per unit while capping the gain at the source.
     * A target at the edge of the attack still hears 37.5% of the signal.
     */
    public static float warningVolume(double reach) {
        return (float) Math.max(1, reach / 10);
    }

    /** Registry-entry form, for APIs such as explosions that require one. */
    public static RegistryEntry<SoundEvent> entry(SoundEvent sound) {
        return Registries.SOUND_EVENT.getEntry(sound);
    }

    private static SoundEvent register(String path) {
        Identifier id = Identifier.of(ElementalWandsMod.MOD_ID, path);
        // The server tests distance to the player's body, even when their camera is
        // right beside the boss. Send transformation cues across the whole arena.
        // The client's positional falloff is still measured from the camera.
        boolean transformation = path.startsWith("cinematic.first_wizard_transform.")
                || path.startsWith("cinematic.necromancer_transform.");
        return Registry.register(Registries.SOUND_EVENT, id,
                transformation ? SoundEvent.of(id, 128f) : SoundEvent.of(id));
    }
}
