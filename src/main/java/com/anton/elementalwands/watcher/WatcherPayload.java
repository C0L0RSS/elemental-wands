package com.anton.elementalwands.watcher;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;

/** One human figure. Only the receiving client supplies a skin, so the server never sends a player profile. */
public record WatcherPayload(WatcherRules.Kind kind, Vec3d feet, float yaw, int seed, int linger) implements CustomPayload {
    public static final Id<WatcherPayload> ID = new Id<>(Identifier.of("elementalwands", "ink_watcher"));

    // Keep the old model field on the wire. Never use an incoming identifier to construct an entity.
    private static final Identifier PLAYER = Identifier.ofVanilla("player");
    private static final PacketCodec<RegistryByteBuf, WatcherRules.Kind> KIND = PacketCodec.tuple(
            PacketCodecs.VAR_INT, WatcherRules.Kind::id, Identifier.PACKET_CODEC, kind -> PLAYER,
            (id, ignored) -> WatcherRules.Kind.byId(id));

    public static final PacketCodec<RegistryByteBuf, WatcherPayload> CODEC = PacketCodec.tuple(
            KIND, WatcherPayload::kind, Vec3d.PACKET_CODEC, WatcherPayload::feet, PacketCodecs.FLOAT, WatcherPayload::yaw,
            PacketCodecs.INTEGER, WatcherPayload::seed, PacketCodecs.VAR_INT, WatcherPayload::linger, WatcherPayload::new);

    @Override public Id<? extends CustomPayload> getId() { return ID; }
}
