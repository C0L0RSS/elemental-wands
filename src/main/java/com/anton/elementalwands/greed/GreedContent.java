package com.anton.elementalwands.greed;

import com.anton.elementalwands.command.GreedCommands;
import com.mojang.serialization.Codec;
import java.util.List;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.item.ItemStack;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.util.Identifier;

/**
 * Greed: the ink that infects any mob, its levels, behaviour and drops. This class owns greed's saved state and
 * registers everything else: {@link GreedSpread} decides who catches it, {@link GreedMobs} drives the infected,
 * {@link GreedHoard} keeps what they take, {@link GreedQuirks} the touched kinds' oddities, and
 * {@link GreedRules} every number. The client draws it in {@code client/GreedClient}.
 */
public final class GreedContent {
    private GreedContent() {}

    /**
     * A mob's greed level, 1 touched to 3 taken (absent is none). Saved with the mob, kept through a conversion (a
     * zombie drowning, a villager struck by lightning) and shared with every client tracking it, which draws the ink.
     * Never set on players, bosses or the mod's own entities: {@link GreedMobs#setLevel} refuses them.
     */
    public static final AttachmentType<Integer> LEVEL = AttachmentRegistry.create(
            Identifier.of("elementalwands", "greed_level"), builder -> builder
                    .persistent(Codec.INT).copyOnDeath()
                    .syncWith(PacketCodecs.VAR_INT, AttachmentSyncPredicate.all()));

    /**
     * What a touched mob has taken. Saved with it and never synced. {@link GreedMobs} moves it across a conversion
     * itself, so it is not copied on death: the old body's hoard would otherwise drop as well.
     */
    public static final AttachmentType<List<ItemStack>> HOARD = AttachmentRegistry.create(
            Identifier.of("elementalwands", "greed_hoard"), builder -> builder
                    .persistent(ItemStack.CODEC.listOf()));

    /** One transient update for each phase. A long chase has no predetermined impact tick. */
    public record BitePose(long since, boolean snapped) {}
    public static final AttachmentType<BitePose> BITE = AttachmentRegistry.create(
            Identifier.of("elementalwands", "greed_bite"), builder -> builder
                    .syncWith(PacketCodec.tuple(PacketCodecs.VAR_LONG, BitePose::since,
                            PacketCodecs.BOOLEAN, BitePose::snapped, BitePose::new), AttachmentSyncPredicate.all()));

    public static void init() {
        GreedSpread.init();
        GreedMobs.init();
        GreedQuirks.init();
        CommandRegistrationCallback.EVENT.register((dispatcher, registries, environment) -> GreedCommands.register(dispatcher));
    }
}
