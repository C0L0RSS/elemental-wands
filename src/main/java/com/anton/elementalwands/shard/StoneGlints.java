package com.anton.elementalwands.shard;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;

/** Only a live charge needs to follow its owner. Impacts are a single snapshot for nearby clients. */
public final class StoneGlints {
    private static final DustParticleEffect GOLD = new DustParticleEffect(0xFFDA82, 1.25f);
    private static final DustParticleEffect AQUA = new DustParticleEffect(0xA8F5FF, 1.04f);
    private static final AttachmentType<Boolean> CHARGING = AttachmentRegistry.create(
            Identifier.of("elementalwands", "shard_juggernaut"),
            builder -> builder.syncWith(PacketCodecs.BOOLEAN, AttachmentSyncPredicate.all()));

    public record Burst(Vec3d origin, Vec3d direction, float depth, float halfWidth, boolean cone) implements CustomPayload {
        public static final Id<Burst> ID = new Id<>(Identifier.of("elementalwands", "stone_shard_burst"));
        public static final PacketCodec<RegistryByteBuf, Burst> CODEC = PacketCodec.tuple(
                Vec3d.PACKET_CODEC, Burst::origin, Vec3d.PACKET_CODEC, Burst::direction,
                PacketCodecs.FLOAT, Burst::depth, PacketCodecs.FLOAT, Burst::halfWidth,
                PacketCodecs.BOOLEAN, Burst::cone, Burst::new);

        @Override public Id<Burst> getId() { return ID; }
    }

    static void init() { PayloadTypeRegistry.playS2C().register(Burst.ID, Burst.CODEC); }

    public static void charging(ServerPlayerEntity player, boolean active) {
        if (active) player.setAttached(CHARGING, true);
        else player.removeAttached(CHARGING);
    }

    public static boolean charging(PlayerEntity player) { return player.hasAttached(CHARGING); }

    /** A zero direction fans out in a circle. Otherwise the front follows the attack in world space. */
    public static void burst(ServerWorld world, Vec3d from, Vec3d forward, double depth, double halfWidth, boolean cone) {
        var packet = new Burst(from, forward, (float)depth, (float)halfWidth, cone);
        for (var viewer : PlayerLookup.around(world, from, 48))
            ServerPlayNetworking.send(viewer, packet);
    }

    public static void shoulders(ServerWorld world, Vec3d at, Vec3d forward, double width) {
        var left = at.add(-forward.z * width, 0, forward.x * width);
        var right = at.add(forward.z * width, 0, -forward.x * width);
        world.spawnParticles(GOLD, left.x, left.y, left.z, 2, .035, .075, .035, .005);
        world.spawnParticles(AQUA, right.x, right.y, right.z, 2, .035, .075, .035, .005);
    }

    private StoneGlints() {}
}
