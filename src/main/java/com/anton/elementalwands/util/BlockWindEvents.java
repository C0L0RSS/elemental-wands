package com.anton.elementalwands.util;

import com.anton.elementalwands.entity.GaleDaggerEntity;
import com.anton.elementalwands.network.ModNetworking;
import com.anton.elementalwands.shard.ShardContent;
import net.minecraft.entity.projectile.ProjectileEntity;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Vec3d;

/**
 * Tells nearby clients when a Wind spell moment happens, so they can draw it as block wind. Purely visual: every
 * launch, hit and cooldown is decided before an event is sent. Clients draw Sky Shear blades and Gale Daggers from
 * the spell entities themselves; their hits are sent because a projectile at full range vanishes the same way.
 */
public final class BlockWindEvents {
    /** entity: the dashing player; pos: their body centre; dir: the dash direction; value: chain count (0 = first dash). */
    public static final int DASH = 1;
    /** entity: the launched player; pos: their feet at launch. */
    public static final int UPDRAFT = 2;
    /** entity: the caster; pos: their feet; dir: the launch direction. */
    public static final int ZEPHYR_LAUNCH = 3;
    /** entity: the caster; pos: the impact point; value: the burst's visual radius. */
    public static final int ZEPHYR_LAND = 4;
    /** entity: projectile id. pos: contact. dir: flight velocity. value: 0 for Sky Shear, 1 for Gale Daggers. */
    public static final int HIT = 5;
    /** entity: owner. value: remaining blades (zero ends the effect). */
    public static final int ORBIT = 6;
    /** pos and dir describe this tick's crescent sweep. value: 1 heading out, 0 hovering, -1 returning. */
    public static final int BOOMERANG = 7;
    /** pos: burst centre. value: blades consumed, or one for a boomerang impact. */
    public static final int POP = 8;
    /** pos: centre of the new cloud's top. Clients check the actual blocks for its outline. */
    public static final int CLOUD = 9;

    // The snapshot's kind carries the shard flag, leaving count, flight leg and velocity intact.
    public static final int POWERED = 1 << 6;
    public static int kind(int effect, boolean powered) {
        return powered ? effect | POWERED : effect;
    }

    private BlockWindEvents() {}

    /** A close hit can reach the viewer without any intervening frame of flight. */
    public static void hit(ServerWorld world, ProjectileEntity projectile, Vec3d pos, Vec3d velocity) {
        send(world, kind(HIT, ShardContent.powered(projectile)), projectile.getId(), pos, velocity,
                projectile instanceof GaleDaggerEntity ? 1 : 0);
    }

    public static void send(ServerWorld world, int kind, int entity, Vec3d pos, Vec3d dir, float value) {
        var payload = new ModNetworking.BlockWindPayload(kind, entity, pos, dir, value);
        for (var player : PlayerLookup.around(world, pos, 96))
            if (ServerPlayNetworking.canSend(player, ModNetworking.BlockWindPayload.ID)) ServerPlayNetworking.send(player, payload);
    }
}
