package com.anton.elementalwands.util;

import com.anton.elementalwands.network.ModNetworking;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Vec3d;

/**
 * Tells nearby clients when a Fire spell moment happens, so they can draw it as block fire.
 * Purely visual: every hit, block and cooldown is decided before an event is sent.
 */
public final class BlockFireEvents {
    /** pos: ignition point; dir: aim; value: visual size multiplier. */
    public static final int INFERNO_CAST = 1;
    /** pos: the target's body; dir: flight direction. */
    public static final int INFERNO_HIT = 2;
    /** pos: where the wave stopped; dir: flight direction; aux: the face it struck, or zero in open air. */
    public static final int INFERNO_BREAK = 3;
    /** entity: caster; pos: the caster's feet at the cast; dir: the front's flat heading. */
    public static final int PYRE_CAST = 4;
    /** pos: the target's body; dir: the front's direction. */
    public static final int PYRE_HIT = 5;
    /** entity: caster; pos: landing feet. */
    public static final int LEAP_LAND = 6;
    /** pos: ember; aux: the face it was stuck to, or zero on a creature; value: pop order. */
    public static final int FLASHOVER_POP = 7;
    /** entity: the meteor; pos: the marked landing point; value: the meteor's spawn height. */
    public static final int METEOR_FALL = 8;
    /** pos: impact point. */
    public static final int METEOR_IMPACT = 9;
    /** entity: caster, sent while spraying; value: heat 0..100; aux.x: ticks spent spraying. */
    public static final int FLAME = 10;
    /** entity: caster whose wand just overheated. */
    public static final int FLAME_OVERHEAT = 11;

    /** entity: caster. pos: one server-sampled grain. value: its index along the fuse, or -1 to clear it. */
    public static final int POWDER = 12;
    public static final int POWDER_CUT = 13;
    public static final int POWDER_BURN = 14;

    /** Sent after the normal leap launch only for an empowered flight. */
    public static final int LEAP_POWER = 15;
    // Keep the full vector payload for contact normals and fuse indices, even on the last frame of an entity.
    private static final int POWERED = 1 << 6;

    public static boolean powered(int kind) { return (kind & POWERED) != 0; }
    public static int kind(int encoded) { return encoded & ~POWERED; }

    private BlockFireEvents() {}

    public static void send(ServerWorld world, double radius, int kind, int entity, Vec3d pos, Vec3d dir, Vec3d aux, float value) {
        var payload = new ModNetworking.BlockFirePayload(kind, entity, pos, dir, aux, value);
        for (var player : PlayerLookup.around(world, pos, radius))
            if (ServerPlayNetworking.canSend(player, ModNetworking.BlockFirePayload.ID)) ServerPlayNetworking.send(player, payload);
    }
    public static void send(ServerWorld world, double radius, int kind, int entity, Vec3d pos, Vec3d dir, Vec3d aux,
                            float value, boolean powered) {
        send(world, radius, powered ? kind | POWERED : kind, entity, pos, dir, aux, value);
    }
    public static void send(ServerWorld world, int kind, Vec3d pos, Vec3d dir, boolean powered) {
        send(world, 96, kind, -1, pos, dir, Vec3d.ZERO, 0, powered);
    }
    public static void send(ServerWorld world, int kind, Vec3d pos, Vec3d dir) {
        send(world, 96, kind, -1, pos, dir, Vec3d.ZERO, 0);
    }
}
