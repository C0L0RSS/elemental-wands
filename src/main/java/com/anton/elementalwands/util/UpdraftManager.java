package com.anton.elementalwands.util;

import com.anton.elementalwands.arena.GuardianArenaManager;
import com.anton.elementalwands.data.*;
import com.anton.elementalwands.item.AbstractWandItem;
import com.anton.elementalwands.network.ModNetworking;
import com.anton.elementalwands.registry.ModSounds;
import net.fabricmc.fabric.api.event.lifecycle.v1.*;
import net.fabricmc.fabric.api.networking.v1.*;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.*;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.hit.HitResult;
import net.minecraft.world.RaycastContext;
import java.util.*;

/** A single vertical impulse; ordinary Minecraft movement owns the rest of the jump. */
public final class UpdraftManager {
    public static final String ID = "updraft";
    public static final int COOLDOWN = 160;
    // Vanilla gravity/drag give an unobstructed rise of approximately ten blocks.
    public static final double UPWARD_SPEED = 1.343;
    private static final class Flight {
        final ServerPlayerEntity player; final ServerWorld world; final long started;
        /** Height lift-off is measured from (see LaunchLiftoff.floor). */
        double floor;
        boolean lifted;
        long landed = -1;
        Flight(ServerPlayerEntity p) { player = p; world = p.getEntityWorld(); started = world.getTime(); floor = p.getY(); }
    }
    private static final Map<UUID, Flight> FLIGHTS = new HashMap<>();
    // The bonus outlasts landing. A second movement spell refreshes the same window.
    private record Tailwind(ServerWorld world, long until) {
        boolean active(PlayerEntity player) {
            return player.getEntityWorld() == world && world.getTime() < until && player.isAlive()
                    && !player.isSpectator() && EWAttachments.getAffinity(player) == WizardAffinity.WIND;
        }
    }
    private static final Map<PlayerEntity, Tailwind> TAILWINDS = new HashMap<>();

    public static void grantTailwind(ServerWorld world, PlayerEntity player) {
        TAILWINDS.put(player, new Tailwind(world, world.getTime() + 40));
    }
    public static boolean hasTailwind(PlayerEntity player) {
        var wind = TAILWINDS.get(player);
        return wind != null && wind.active(player);
    }

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            TAILWINDS.entrySet().removeIf(entry -> !entry.getValue().active(entry.getKey()));
            for (var flight : List.copyOf(FLIGHTS.values())) {
                var p = flight.player;
                if (!valid(flight) || p.hasVehicle() || p.isGliding() || p.getAbilities().flying
                        || p.isTouchingWater() || p.isInLava() || p.isClimbing()
                        || (flight.landed >= 0 && flight.world.getTime() > flight.landed + 2)
                        || (!flight.lifted && flight.world.getTime() > flight.started + LaunchLiftoff.WAIT && p.isOnGround())) {
                    finish(p); continue;
                }
                // Until the client applies the launch it keeps reporting the caster on the ground,
                // so only ground contact after lift-off is a landing (see LaunchLiftoff). A launch that
                // never lifts ends on the ground, or at its next landing. onGround may also precede the final
                // movement/fall-damage packet: let its damage callback consume protection first.
                if (!flight.lifted && flight.world.getTime() > flight.started + LaunchLiftoff.WAIT) flight.lifted = true;
                if (flight.lifted && flight.landed < 0 && p.isOnGround()
                        && flight.world.raycast(new RaycastContext(p.getEntityPos(), p.getEntityPos().add(0,-.06,0),
                        RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.ANY, p)).getType() != HitResult.Type.MISS)
                    flight.landed = flight.world.getTime();
            }
        });
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            finish(handler.player);
            TAILWINDS.remove(handler.player);
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            FLIGHTS.clear();
            TAILWINDS.clear();
        });
    }

    public static long remaining(PlayerEntity p) {
        long elapsed = p.getEntityWorld().getTime() - p.getAttachedOrElse(EWAttachments.UPDRAFT_LAST_CAST, -1_000_000_000L);
        if (EntangleTracker.getStacks(p) > 0) elapsed /= 2;
        return Math.max(0, COOLDOWN - elapsed);
    }

    public static boolean cast(ServerPlayerEntity p) {
        var world = p.getEntityWorld();
        if (!p.isAlive() || p.isRemoved() || p.isSpectator() || p.hasVehicle() || p.isGliding()
                || p.getAbilities().flying || EWAttachments.getAffinity(p) != WizardAffinity.WIND
                || !GuardianArenaManager.canCast(p) || HollowPurpleChargeManager.isCharging(world, p)
                || !(p.getMainHandStack().getItem() instanceof AbstractWandItem)
                || !WandProgression.owns(p, WandSpells.find(ID)) || !WandLoadouts.get(p).contains(ID)) return false;
        long remaining = remaining(p);
        if (remaining > 0) { AbstractWandItem.sendCooldownActionbar(p, "Updraft", (int) remaining); return false; }
        if (!AbstractWandItem.tryStartCooldown(world, p, p.getMainHandStack(), ID, COOLDOWN)) return false;
        p.setAttached(EWAttachments.UPDRAFT_LAST_CAST, world.getTime());
        // Replacing a flower launch also releases that spell's special horizontal-input lock.
        SpringbloomManager.finishLanding(p);
        FLIGHTS.put(p.getUuid(), new Flight(p));
        grantTailwind(world, p);
        p.setVelocity(launch(p.getVelocity())); p.setOnGround(false); p.fallDistance = 0;
        // A vertical-only message preserves the owning client's current horizontal momentum.
        // Do not send a full velocity packet with potentially stale server X/Z components.
        ServerPlayNetworking.send(p, ModNetworking.UpdraftLaunchPayload.INSTANCE);
        WandLoadouts.markCombat(p);
        // Clients draw the floor puffs, the coil and the speed lines from the launch point (client/blockwind/UpdraftFx).
        // Midair casts use the same ring at the caster's feet.
        BlockWindEvents.send(world, BlockWindEvents.UPDRAFT, p.getId(), p.getEntityPos(), Vec3d.ZERO, 0);
        world.playSound(null, p.getBlockPos(), ModSounds.SPELL_WIND_UPDRAFT_CAST, SoundCategory.PLAYERS, .8f, 1f);
        return true;
    }

    public static Vec3d launch(Vec3d incoming) { return new Vec3d(incoming.x, UPWARD_SPEED, incoming.z); }
    private static boolean valid(Flight f) {
        var p = f.player;
        return p.isAlive() && !p.isRemoved() && !p.isSpectator() && p.getEntityWorld() == f.world
                && EWAttachments.getAffinity(p) == WizardAffinity.WIND && GuardianArenaManager.canCast(p);
    }
    public static boolean protectedFall(ServerPlayerEntity p) {
        var f = FLIGHTS.get(p.getUuid());
        return f != null && f.player == p && valid(f);
    }
    /** An accepted move packet: its position and ground flag are the client's own. */
    public static void acceptedMove(ServerPlayerEntity p) {
        var f = FLIGHTS.get(p.getUuid());
        if (f == null || f.player != p || f.lifted) return;
        f.floor = LaunchLiftoff.floor(p, f.floor);
        f.lifted = LaunchLiftoff.rose(p, f.floor);
    }
    /** A protected landing. One before lift-off is the launch packet race: absorb it and keep the flight. */
    public static void landing(ServerPlayerEntity p) {
        var f = FLIGHTS.get(p.getUuid());
        if (f == null || f.lifted) finish(p);
    }
    public static void finish(ServerPlayerEntity p) { FLIGHTS.remove(p.getUuid()); }
    private UpdraftManager() {}
}
