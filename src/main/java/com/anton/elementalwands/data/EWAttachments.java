package com.anton.elementalwands.data;

import com.anton.elementalwands.util.LandingCue;
import com.mojang.serialization.Codec;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.util.Identifier;

public final class EWAttachments {
    public static final AttachmentType<java.util.Map<String, java.util.List<String>>> WAND_LOADOUTS = AttachmentRegistry.create(
            Identifier.of("elementalwands", "wand_loadouts"), builder -> builder
                    .initializer(() -> java.util.Map.of())
                    .persistent(Codec.unboundedMap(Codec.STRING, Codec.STRING.listOf())).copyOnDeath());

    public static final AttachmentType<java.util.Map<String, ElementProgress>> ELEMENT_PROGRESS = AttachmentRegistry.create(
            Identifier.of("elementalwands", "element_progress"), builder -> builder.initializer(() -> java.util.Map.of())
                    .persistent(Codec.unboundedMap(Codec.STRING, ElementProgress.CODEC)).copyOnDeath());
    /** Per-player chart archive. Only the visible area of the map is sent to its owner. */
    public static final AttachmentType<NbtCompound> ATLAS = AttachmentRegistry.create(
            Identifier.of("elementalwands", "atlas"), builder -> builder.initializer(NbtCompound::new)
                    .persistent(NbtCompound.CODEC).copyOnDeath());

    public static final AttachmentType<NbtCompound> SPELL_BOOKS = AttachmentRegistry.create(
            Identifier.of("elementalwands", "spell_books"), builder -> builder.initializer(NbtCompound::new)
                    .persistent(NbtCompound.CODEC).copyOnDeath());
    public static final AttachmentType<Boolean> PROGRESSION_MIGRATED = AttachmentRegistry.create(
            Identifier.of("elementalwands", "progression_migrated"), builder -> builder.initializer(() -> false)
                    .persistent(Codec.BOOL).copyOnDeath());

    public static final AttachmentType<Boolean> WELCOME_SEEN = AttachmentRegistry.create(
            Identifier.of("elementalwands", "welcome_seen"), builder -> builder.initializer(() -> false)
                    .persistent(Codec.BOOL).copyOnDeath());

    public static final AttachmentType<Boolean> STARTER_WAND_ISSUED = AttachmentRegistry.create(
            Identifier.of("elementalwands", "starter_wand_issued"), builder -> builder
                    .persistent(Codec.BOOL).copyOnDeath());

    public static final AttachmentType<NbtCompound> WAND_COOLDOWNS = AttachmentRegistry.create(
            Identifier.of("elementalwands", "wand_cooldowns"), builder -> builder
                    .persistent(NbtCompound.CODEC).copyOnDeath()
                    .syncWith(net.minecraft.network.codec.PacketCodecs.NBT_COMPOUND, AttachmentSyncPredicate.targetOnly()));

    public static final AttachmentType<NbtCompound> WAYLAY_DASH = AttachmentRegistry.create(
            Identifier.of("elementalwands", "waylay_dash"), builder -> builder
                    .persistent(NbtCompound.CODEC).copyOnDeath()
                    .syncWith(net.minecraft.network.codec.PacketCodecs.NBT_COMPOUND, AttachmentSyncPredicate.targetOnly()));

    public static final AttachmentType<NbtCompound> FIRE_BUILD_STATE = AttachmentRegistry.create(
            Identifier.of("elementalwands", "fire_build_state"), builder -> builder.initializer(NbtCompound::new)
                    .persistent(NbtCompound.CODEC).copyOnDeath());

    /** Transient spell cues for the rider's HUD and nearby players' cloud trails. */
    public static final AttachmentType<LandingCue> LANDING_CUE = AttachmentRegistry.create(
            Identifier.of("elementalwands", "landing_cue"), builder -> builder.syncWith(
                    net.minecraft.network.codec.PacketCodecs.STRING.xmap(LandingCue::valueOf, LandingCue::name),
                    AttachmentSyncPredicate.all()));

    /** Tracks protected Nature landings for the rider's HUD and nearby players' leaf trails. */
    public static final AttachmentType<Boolean> SPRINGBLOOM_FLIGHT = AttachmentRegistry.create(
            Identifier.of("elementalwands", "springbloom_flight"), builder -> builder.initializer(() -> false)
                    .syncWith(net.minecraft.network.codec.PacketCodecs.BOOLEAN,
                            net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate.all()));
    public static final AttachmentType<Long> SPRINGBLOOM_READY = AttachmentRegistry.create(
            Identifier.of("elementalwands", "springbloom_ready"), builder -> builder.initializer(() -> 0L)
                    .persistent(Codec.LONG).copyOnDeath());

    public static final AttachmentType<Long> UPDRAFT_LAST_CAST = AttachmentRegistry.create(
            Identifier.of("elementalwands", "updraft_last_cast"), builder -> builder.initializer(() -> -1_000_000_000L)
                    .persistent(Codec.LONG).copyOnDeath()
                    .syncWith(net.minecraft.network.codec.PacketCodecs.VAR_LONG,
                            net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate.all()));

    public static final AttachmentType<Long> GALE_LAST_LAUNCH = AttachmentRegistry.create(
            Identifier.of("elementalwands", "gale_last_launch"), builder -> builder.initializer(() -> -1_000_000_000L)
                    .persistent(Codec.LONG).copyOnDeath()
                    .syncWith(net.minecraft.network.codec.PacketCodecs.VAR_LONG,
                            net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate.all()));
    public static final AttachmentType<Integer> GALE_PREPARED = AttachmentRegistry.create(
            Identifier.of("elementalwands", "gale_prepared"), builder -> builder.initializer(() -> 0)
                    .syncWith(net.minecraft.network.codec.PacketCodecs.VAR_INT,
                            net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate.all()));

    public static final AttachmentType<NbtCompound> ASTRAL_STATE = AttachmentRegistry.create(
            Identifier.of("elementalwands", "astral_state"), builder -> builder.initializer(NbtCompound::new)
                    .persistent(NbtCompound.CODEC).copyOnDeath()
                    .syncWith(net.minecraft.network.codec.PacketCodecs.NBT_COMPOUND,
                            net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate.all()));

    /** Live recast hints. Never persist them across logins or copy them on death. */
    public static final AttachmentType<NbtCompound> SPELL_HINTS = AttachmentRegistry.create(
            Identifier.of("elementalwands", "spell_hints"), builder -> builder.initializer(NbtCompound::new)
                    .syncWith(net.minecraft.network.codec.PacketCodecs.NBT_COMPOUND,
                            net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate.all()));

    public static final AttachmentType<NbtCompound> GRAVITY_STATE = AttachmentRegistry.create(
            Identifier.of("elementalwands", "gravity_state"), builder -> builder.initializer(NbtCompound::new)
                    .persistent(NbtCompound.CODEC).copyOnDeath()
                    .syncWith(net.minecraft.network.codec.PacketCodecs.NBT_COMPOUND,
                            net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate.all()));

    public static final int SKILL_SECONDARY = 1;
    public static final int SKILL_ULTIMATE  = 2;

    // Legacy fields are retained solely for one-time migration of existing saves.
    public static final AttachmentType<Long> ARCANE_FLUX = AttachmentRegistry.create(
            Identifier.of("elementalwands", "arcane_flux"),
            builder -> builder.initializer(() -> 0L).persistent(Codec.LONG).copyOnDeath());

    public static final AttachmentType<Integer> UNLOCKED_SKILLS = AttachmentRegistry.create(
            Identifier.of("elementalwands", "unlocked_skills"),
            builder -> builder.initializer(() -> 0).persistent(Codec.INT).copyOnDeath());

    public static final AttachmentType<String> AFFINITY = AttachmentRegistry.create(
            Identifier.of("elementalwands", "affinity"),
            builder -> builder.initializer(() -> "NONE").persistent(Codec.STRING).copyOnDeath()
                    .syncWith(net.minecraft.network.codec.PacketCodecs.STRING,
                            net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate.all()));

    /**
     * The level of the player's current element (0 with no element), shared with every client that can see them for
     * the line over their name (client/WizardNameplate). Derived from ELEMENT_PROGRESS, so it is not saved:
     * WandProgression.shareLevel sets it whenever the player's data is synced.
     */
    public static final AttachmentType<Integer> WIZARD_LEVEL = AttachmentRegistry.create(
            Identifier.of("elementalwands", "wizard_level"), builder -> builder
                    .syncWith(net.minecraft.network.codec.PacketCodecs.VAR_INT, AttachmentSyncPredicate.all()));

    // The dead player can be saved and reloaded before COPY_FROM consumes these.
    // Do not copy the pending return to the new player.
    public static final AttachmentType<java.util.List<ItemStack>> WANDS_AWAITING_RESPAWN = AttachmentRegistry.create(
            Identifier.of("elementalwands", "wands_awaiting_respawn"),
            builder -> builder.persistent(ItemStack.CODEC.listOf()));

    // Receipts live in the same player save as inventory. Death restores gear
    // before vanilla drops it; copying receipts to a dead player's replacement
    // would duplicate those restored drops.
    public static final AttachmentType<NbtCompound> ZEPHYR_GEAR = AttachmentRegistry.create(
            Identifier.of("elementalwands", "zephyr_gear"),
            builder -> builder.persistent(NbtCompound.CODEC));

    public static final AttachmentType<NbtCompound> TITAN_GEAR = AttachmentRegistry.create(
            Identifier.of("elementalwands", "titan_gear"),
            builder -> builder.persistent(NbtCompound.CODEC));

    private EWAttachments() {}

    public static void init() {
        // Triggers class loading so attachments are registered
    }

    public static WizardAffinity getAffinity(PlayerEntity player) {
        try {
            return WizardAffinity.valueOf(player.getAttachedOrElse(AFFINITY, "NONE"));
        } catch (IllegalArgumentException e) {
            return WizardAffinity.NONE;
        }
    }
}
