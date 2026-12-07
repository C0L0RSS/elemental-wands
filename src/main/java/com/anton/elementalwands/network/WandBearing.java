package com.anton.elementalwands.network;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;

/**
 * The observed source and direction of one private reading. The angle is in radians from east (+X) toward south (+Z).
 * A crossing reading leads to a doorway between realms, not to a fight, and is drawn in violet. The first reading a
 * new player sees arrives unasked, and the client introduces it before it plays.
 */
public record WandBearing(Identifier dimension, Vec3d origin, float angle, boolean crossing, boolean first)
        implements CustomPayload {
    public static final int SPARK_COUNT = 56;
    public static final int EMIT_EVERY_TICKS = 2;
    public static final int FLIGHT_TICKS = 116;
    public static final int DURATION_TICKS = (SPARK_COUNT - 1) * EMIT_EVERY_TICKS + FLIGHT_TICKS;
    public static final double REACH = 12.0;

    /** Height above the wand along the arch, in blocks. The far end stays above head height. */
    public static double rise(double t) {
        // A level departure lets the spark clear the glass before it climbs.
        double bow = Math.sin(Math.PI * t);
        return 2.75 * bow * bow + 1.25 * t;
    }

    public static final Id<WandBearing> ID = new Id<>(Identifier.of("elementalwands", "wand_bearing"));
    public static final PacketCodec<RegistryByteBuf, WandBearing> CODEC = PacketCodec.tuple(
            Identifier.PACKET_CODEC, WandBearing::dimension, Vec3d.PACKET_CODEC, WandBearing::origin,
            PacketCodecs.FLOAT, WandBearing::angle, PacketCodecs.BOOLEAN, WandBearing::crossing,
            PacketCodecs.BOOLEAN, WandBearing::first, WandBearing::new);

    @Override public Id<? extends CustomPayload> getId() { return ID; }
}
