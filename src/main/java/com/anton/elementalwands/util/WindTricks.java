package com.anton.elementalwands.util;

import com.anton.elementalwands.world.ReadyTerrain;
import com.anton.elementalwands.shard.ShardRules;
import com.anton.elementalwands.shard.ShardContent;
import com.anton.elementalwands.data.WizardAffinity;
import com.anton.elementalwands.entity.WandBoss;
import com.anton.elementalwands.item.AbstractWandItem;
import com.anton.elementalwands.party.WandAllies;
import com.anton.elementalwands.registry.ModSounds;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.text.Text;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

/** Wind's moving attacks are swept on the server. Clients only draw the resulting paths. */
public final class WindTricks {
    public static final String ORBIT = "orbiting_blades", BOOMERANG = "boomerang_blade", CLOUD = "cloud_nine";
    public static final int ORBIT_COOLDOWN = 280, BOOMERANG_COOLDOWN = 200, CLOUD_COOLDOWN = 280;
    private static final int ORBIT_DURATION = 160, DASH_TICKS = 8;
    private static final double GUARD_RADIUS = 1.65, BLADE_RADIUS = .5;
    private static final Map<ServerPlayerEntity, Flight> FLIGHTS = new HashMap<>();

    private WindTricks() {}

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(server -> FLIGHTS.values().removeIf(f -> !f.tick()));
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            var flight = FLIGHTS.remove(handler.player);
            if (flight != null) flight.end();
        });
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            FLIGHTS.values().forEach(Flight::end);
            FLIGHTS.clear();
        });
    }

    private static Flight flight(ServerPlayerEntity player) {
        Flight f = FLIGHTS.get(player);
        if (f != null && f.world != player.getEntityWorld()) {
            f.end();
            FLIGHTS.remove(player);
        }
        return FLIGHTS.computeIfAbsent(player, Flight::new);
    }

    /** Called once for a successful Waylay Dash. A blocked dash never rams through the wall. */
    public static void dashed(ServerPlayerEntity player, Vec3d look) {
        Flight f = flight(player);
        f.dash = look;
        f.dashUntil = f.world.getTime() + DASH_TICKS;
        f.last = waist(player);
    }

    public static void cast(ServerPlayerEntity player, String id) {
        if (!TrickCombat.ready(player, id)) return;
        ServerWorld world = player.getEntityWorld();
        switch (id) {
            case ORBIT -> {
                if (!AbstractWandItem.tryStartCooldown(world, player, player.getMainHandStack(), id, ORBIT_COOLDOWN)) return;
                Flight f = flight(player);
                f.poweredOrbit = ShardContent.spend(player, ORBIT);
                f.orbitUntil = world.getTime() + ORBIT_DURATION;
                f.struck.clear();
                f.blades(3);
                world.playSound(null, player.getBlockPos(), ModSounds.SPELL_WIND_ORBITING_BLADES_CAST, SoundCategory.PLAYERS, .8f, 1f);
            }
            case BOOMERANG -> {
                // The stored duration stays at ten seconds unless the return reaches its owner.
                if (!AbstractWandItem.tryStartCooldown(world, player, player.getMainHandStack(), id, BOOMERANG_COOLDOWN / 2)) return;
                AbstractWandItem.startCooldown(world, player, id, BOOMERANG_COOLDOWN, false);
                flight(player).boomerang = new Boomerang(player);
                world.playSound(null, player.getBlockPos(), ModSounds.SPELL_WIND_BOOMERANG_BLADE_THROW, SoundCategory.PLAYERS, .85f, 1f);
            }
            case CLOUD -> {
                CloudNine cloud = CloudNine.cast(player);
                if (cloud == null) return;
                flight(player).cloud = cloud;
            }
            default -> { return; }
        }
        WandLoadouts.markCombat(player);
    }

    private static Vec3d waist(ServerPlayerEntity player) {
        return player.getEntityPos().add(0, player.getHeight() * .48, 0);
    }

    private static final class Flight {
        final ServerPlayerEntity player;
        final ServerWorld world;
        final Set<UUID> struck = new HashSet<>();
        int count;
        boolean poweredOrbit;
        long orbitUntil, dashUntil;
        Vec3d dash, last;
        Boomerang boomerang;
        CloudNine cloud;

        Flight(ServerPlayerEntity player) {
            this.player = player;
            this.world = player.getEntityWorld();
        }

        void blades(int remaining) {
            count = remaining;
            TrickCombat.hud(player, ORBIT, "", count);
            BlockWindEvents.send(world, BlockWindEvents.kind(BlockWindEvents.ORBIT, poweredOrbit), player.getId(), waist(player), Vec3d.ZERO, count);
        }

        boolean tick() {
            if (!TrickCombat.active(player, world, WizardAffinity.WIND)) {
                end();
                return false;
            }
            long now = world.getTime();
            if (count > 0 && now >= orbitUntil) blades(0);
            if (now >= dashUntil) dash = null;
            if (count > 0 || dash != null) guard(now);
            if (boomerang != null && !boomerang.tick(player)) boomerang = null;
            if (cloud != null && !cloud.tick(player)) cloud = null;
            return count > 0 || dash != null || boomerang != null || cloud != null;
        }

        void end() {
            if (count > 0) blades(0);
            if (cloud != null) cloud.end();
        }

        void guard(long now) {
            Vec3d to = waist(player);
            boolean ramming = dash != null && to.subtract(last).dotProduct(dash) > .12
                    && to.squaredDistanceTo(last) < 25 && clear(player, last, to);
            Vec3d from = ramming ? last : to;
            if (ramming) TrickCombat.sweep(player, last.add(0, -.8, 0), to.add(0, -.8, 0), .65);
            last = to;
            if (count == 0) return;
            // Refresh for players arriving in tracking range.
            if ((orbitUntil - now) % 10 == 0) blades(count);
            for (Contact c : contacts(player, from, to, GUARD_RADIUS * ShardRules.areaScale(poweredOrbit))) {
                LivingEntity e = c.target;
                Vec3d outward = c.point.subtract(from);
                boolean ram = ramming && outward.dotProduct(dash) >= 0;
                if (!ram && struck.contains(e.getUuid())) continue;
                int spent = ram ? count : 1;
                if (!SpellCombat.damageAndReward(e, world, TrickCombat.source(player, ORBIT),
                        4 * spent * ShardRules.multiplier(poweredOrbit), player, WizardAffinity.WIND, 3 * spent)) continue;
                struck.add(e.getUuid());
                if (!(e instanceof WandBoss)) {
                    Vec3d away = outward.multiply(1, 0, 1).normalize();
                    if (away.lengthSquared() < .01) away = Vec3d.fromPolar(0, player.getYaw());
                    e.takeKnockback(.95 + .2 * (spent - 1), -away.x, -away.z);
                    e.velocityModified = true;
                }
                blades(count - spent);
                pop(player, c.point, spent, poweredOrbit);
                TrickCombat.sweep(player, c.point, c.point.add(0, -1, 0), 1);
                if (count == 0) break;
            }
        }
    }

    private static final class Boomerang {
        private static final int OUT_TICKS = 10, HANG_TICKS = 5, LIMIT = 45;
        final long cast;
        final boolean powered;
        final Vec3d step;
        final SpellCastVisuals.Wake wake;
        final Set<UUID> hits = new HashSet<>();
        Vec3d at;
        int age, turn = OUT_TICKS;

        Boomerang(ServerPlayerEntity p) {
            cast = p.getEntityWorld().getTime();
            powered = ShardContent.spend(p, BOOMERANG);
            at = p.getEyePos();
            step = p.getRotationVec(1).normalize().multiply(1.6);
            wake = SpellCastVisuals.Wake.from(p, at, step);
        }

        boolean tick(ServerPlayerEntity p) {
            ServerWorld world = p.getEntityWorld();
            if (++age > LIMIT || !ReadyTerrain.at(world, BlockPos.ofFloored(at))) return false;
            boolean returning = age > turn + HANG_TICKS;
            Vec3d hand = p.getEntityPos().add(0, p.getHeight() * .68, 0);
            Vec3d aim = hand.subtract(at);
            boolean catchable = returning && aim.length() <= 1.8;
            if (age == turn + HANG_TICKS + 1) {
                hits.clear();
                // Give a short return less whistle. An immediate catch needs only the glove.
                if (!catchable) {
                    double reach = OUT_TICKS * step.length();
                    float volume = ModSounds.warningVolume(reach) * (float) Math.min(1, aim.length() / reach);
                    world.playSound(null, at.x, at.y, at.z, ModSounds.SPELL_WIND_BOOMERANG_BLADE_RETURN,
                            SoundCategory.PLAYERS, volume, 1f);
                }
            }
            Vec3d to = returning ? (catchable ? hand : at.add(aim.normalize().multiply(1.8)))
                    : age <= turn ? at.add(step) : at;
            if (!ReadyTerrain.along(world, at, to) || !world.getWorldBorder().contains(to)) return false;
            var hit = ray(p, at, to);
            boolean blocked = hit.getType() != HitResult.Type.MISS;
            if (at.squaredDistanceTo(to) > 1e-6) VanillaSpellReactions.gustAlong(world, p, at, hit);
            if (blocked) {
                // Stay just in front of the wall so the return isn't cast from inside a solid block.
                Vec3d d = hit.getPos().subtract(at);
                to = at.add(d.normalize().multiply(Math.max(0, d.length() - .04)));
                if (!returning) turn = Math.min(turn, age);
            }
            Vec3d a = returning ? at : wake.at(at), b = returning ? to : wake.at(to);
            BlockWindEvents.send(world, BlockWindEvents.kind(BlockWindEvents.BOOMERANG, powered), p.getId(), a, b.subtract(a), returning ? -1 : age <= turn ? 1 : 0);
            double reach = BLADE_RADIUS * ShardRules.areaScale(powered);
            TrickCombat.sweep(p, at, to, reach);
            for (Contact c : contacts(p, at, to, reach)) {
                if (hits.add(c.target.getUuid()) && SpellCombat.damageAndReward(c.target, world,
                        TrickCombat.source(p, BOOMERANG), 6 * ShardRules.multiplier(powered), p, WizardAffinity.WIND, 4))
                    pop(p, c.point, 1, powered);
            }
            at = to;
            if (blocked) {
                pop(p, at, 1, powered);
                return !returning;
            }
            if (!catchable) return true;
            WandCooldowns.start(p, cast, BOOMERANG, BOOMERANG_COOLDOWN / 2, false, false);
            p.sendMessage(Text.literal("Caught! Boomerang cooldown halved"), true);
            world.playSound(null, p.getBlockPos(), ModSounds.SPELL_WIND_BOOMERANG_BLADE_CATCH, SoundCategory.PLAYERS, .6f, 1f);
            return false;
        }
    }

    private static void pop(ServerPlayerEntity p, Vec3d at, int count, boolean powered) {
        var world = p.getEntityWorld();
        BlockWindEvents.send(world, BlockWindEvents.kind(BlockWindEvents.POP, powered), p.getId(), at, Vec3d.ZERO, count);
        world.playSound(null, BlockPos.ofFloored(at), ModSounds.SPELL_WIND_BLADES_HIT, SoundCategory.PLAYERS,
                .6f + count * .1f, 1.25f - count * .12f);
    }

    private static HitResult ray(ServerPlayerEntity p, Vec3d from, Vec3d to) {
        return p.getEntityWorld().raycast(new RaycastContext(from, to, RaycastContext.ShapeType.COLLIDER,
                RaycastContext.FluidHandling.NONE, p));
    }

    private static boolean clear(ServerPlayerEntity p, Vec3d from, Vec3d to) {
        return ray(p, from, to).getType() == HitResult.Type.MISS;
    }

    private record Contact(LivingEntity target, Vec3d point, double distance) {}

    /** Sweep to the first exposed part of each body. An enlarged hitbox alone would reach through walls. */
    private static ArrayList<Contact> contacts(ServerPlayerEntity p, Vec3d from, Vec3d to, double radius) {
        var found = new ArrayList<Contact>();
        for (var body : p.getEntityWorld().getEntitiesByClass(LivingEntity.class, new Box(from, to).expand(radius),
                e -> e.isAlive() && !e.isSpectator() && !e.isInvulnerable() && !(e instanceof ArmorStandEntity)
                        && !(e instanceof PlayerEntity player && player.isCreative()) && !WandAllies.protectedFrom(p, e))) {
            LivingEntity target = (LivingEntity) SpellCombat.damageTarget(body);
            if (target instanceof WandBoss boss && !boss.eligible(p)) continue;
            Box box = body.getBoundingBox();
            Vec3d d = to.subtract(from);
            double t = d.lengthSquared() < 1e-8 ? 0 : Math.clamp(box.getCenter().subtract(from).dotProduct(d) / d.lengthSquared(), 0, 1);
            Vec3d path = from.lerp(to, t);
            Vec3d contact = new Vec3d(Math.clamp(path.x, box.minX, box.maxX), Math.clamp(path.y, box.minY, box.maxY),
                    Math.clamp(path.z, box.minZ, box.maxZ));
            if (path.squaredDistanceTo(contact) > radius * radius || !clear(p, path, contact)) continue;
            found.add(new Contact(target, contact, from.squaredDistanceTo(contact)));
        }
        found.sort(Comparator.comparingDouble(Contact::distance));
        return found;
    }
}
