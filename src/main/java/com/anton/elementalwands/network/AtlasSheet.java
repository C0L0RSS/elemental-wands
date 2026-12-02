package com.anton.elementalwands.network;

import net.minecraft.nbt.NbtCompound;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/** Contains one visited sheet and the last coarse reading, never unexplored destination coordinates. */
public record AtlasSheet(NbtCompound data) implements CustomPayload {
    public static final Id<AtlasSheet> ID = new Id<>(Identifier.of("elementalwands", "atlas_sheet"));
    public static final PacketCodec<RegistryByteBuf, AtlasSheet> CODEC =
            PacketCodec.tuple(PacketCodecs.NBT_COMPOUND, AtlasSheet::data, AtlasSheet::new);
    @Override public Id<? extends CustomPayload> getId() { return ID; }
}
