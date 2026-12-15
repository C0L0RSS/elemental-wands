package com.anton.elementalwands.counting;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;

/** A one-shot invitation from the server. No camera state or animation clock is saved with the house. */
public record CountingHouseScene(BlockPos scale, Direction front, boolean inside) implements CustomPayload {
    public static final Id<CountingHouseScene> ID = new Id<>(Identifier.of("elementalwands", "counting_house_scene"));
    public static final PacketCodec<RegistryByteBuf, CountingHouseScene> CODEC = PacketCodec.tuple(
            BlockPos.PACKET_CODEC, CountingHouseScene::scale, Direction.PACKET_CODEC, CountingHouseScene::front,
            PacketCodecs.BOOLEAN, CountingHouseScene::inside, CountingHouseScene::new);

    @Override public Id<? extends CustomPayload> getId() { return ID; }
}
