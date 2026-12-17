package com.anton.elementalwands.util;

import com.anton.elementalwands.shard.ShardContent;
import com.anton.elementalwands.shard.ShardRules;
import com.anton.elementalwands.data.EWAttachments;
import com.anton.elementalwands.data.WizardAffinity;
import com.anton.elementalwands.entity.AwakenedTreeEntity;
import com.anton.elementalwands.entity.WandBoss;
import com.anton.elementalwands.item.AbstractWandItem;
import com.anton.elementalwands.party.PartyManager;
import com.anton.elementalwands.party.WandAllies;
import com.anton.elementalwands.registry.ModSounds;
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
import net.minecraft.network.packet.s2c.play.EntityVelocityUpdateS2CPacket;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.text.Text;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

/** Nature's mobile flower, thorn burst and climbing vine. All targeting and movement are server decisions. */
public final class NatureTricks {
    public static final String SHOULDER = "shoulder_bloom", OVERRIPE = "overripe", VINE = "vine_swing";
    public static final int SHOULDER_COOLDOWN = 160, OVERRIPE_COOLDOWN = 120, VINE_COOLDOWN = 160;
    public static final int VINE_TICKS = 60, VINE_REACH = 22, THORN_RADIUS = 4;
    private static final Map<UUID, Vine> VINES = new HashMap<>();

    private NatureTricks() {}

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(server -> VINES.values().removeIf(v -> {
            if (v.tick()) return false;
            v.release();
            return true;
        }));
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> VINES.values().removeIf(v -> {
            if (handler.player != v.caster && handler.player != v.rider) return false;
            v.release();
            return true;
        }));
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> VINES.clear());
    }

    public static void cast(ServerPlayerEntity caster, String id) {
        if (!TrickCombat.ready(caster, id)) return;
        switch (id) {
            case SHOULDER -> {
                var ally = allyInSight(caster, look(caster, FlowerTurretManager.RANGE));
                FlowerTurretManager.castShoulder(caster, ally == null ? caster : ally);
            }
            case OVERRIPE -> burst(caster);
            case VINE -> vine(caster);
        }
    }

    static boolean start(ServerPlayerEntity caster, String id, int duration) {
        return AbstractWandItem.tryStartCooldown(caster.getEntityWorld(), caster, caster.getMainHandStack(), id, duration);
    }

    private static boolean friends(ServerPlayerEntity caster, ServerPlayerEntity other) {
        return caster == other || PartyManager.get(caster.getEntityWorld().getServer()).allied(caster.getUuid(), other.getUuid());
    }

    static boolean validWearer(ServerPlayerEntity caster, ServerPlayerEntity other, ServerWorld world) {
        return TrickCombat.active(caster, world, WizardAffinity.NATURE)
                && !other.isRemoved() && !other.isDisconnected() && other.getEntityWorld() == world
                && WandLoadouts.canCast(other) && friends(caster, other);
    }

    /** A cinematic pauses an existing shoulder flower. Losing its caster, wearer or slot ends it. */
    static boolean keepsShoulder(ServerPlayerEntity caster, ServerPlayerEntity wearer, ServerWorld world) {
        return caster.isAlive() && !caster.isSpectator() && !caster.isRemoved() && !caster.isDisconnected()
                && wearer.isAlive() && !wearer.isSpectator() && !wearer.isRemoved() && !wearer.isDisconnected()
                && wearer.getEntityWorld() == world && friends(caster, wearer)
                && EWAttachments.getAffinity(caster) == WizardAffinity.NATURE
                && caster.getAttachedOrElse(EWAttachments.WAND_LOADOUTS, Map.of())
                        .getOrDefault(WizardAffinity.NATURE.name(), java.util.List.of()).contains(SHOULDER);
    }

    private static BlockHitResult look(ServerPlayerEntity caster, double range) {
        Vec3d eye = caster.getEyePos();
        return caster.getEntityWorld().raycast(new RaycastContext(eye, eye.add(caster.getRotationVec(1).multiply(range)),
                RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, caster));
    }

    /** Check party membership explicitly. PvP being disabled is not consent to be moved. */
    private static ServerPlayerEntity allyInSight(ServerPlayerEntity caster, BlockHitResult end) {
        Vec3d start = caster.getEyePos();
        double best = start.squaredDistanceTo(end.getPos());
        ServerPlayerEntity result = null;
        for (var candidate : caster.getEntityWorld().getPlayers()) {
            if (candidate == caster || !candidate.isAlive() || candidate.isSpectator()) continue;
            var hit = candidate.getBoundingBox().raycast(start, end.getPos());
            if (hit.isPresent() && start.squaredDistanceTo(hit.get()) < best) {
                best = start.squaredDistanceTo(hit.get());
                result = friends(caster, candidate) ? candidate : null;
            }
        }
        return result;
    }

    private static void burst(ServerPlayerEntity caster) {
        var thorns = FlowerTurretManager.spend(caster);
        if (thorns == null) return;
        var world = caster.getEntityWorld();
        Vec3d origin = thorns.origin();
        // A powered flower can hold more healing. Its shard never multiplies a later burst as well.
        boolean powered = ShardContent.spend(caster, OVERRIPE);
        float radius = THORN_RADIUS * ShardRules.areaScale(powered);
        float damage = (3 + 1.5f * Math.min(thorns.banked(), FlowerTurretManager.BANK_CAP)) * ShardRules.multiplier(powered);
        BlockNatureEvents.send(world, BlockNatureEvents.castKind(BlockNatureEvents.THORNS, powered), -1, origin, Vec3d.ZERO, radius);
        world.playSound(null, BlockPos.ofFloored(origin), ModSounds.SPELL_NATURE_OVERRIPE_BURST, SoundCategory.PLAYERS, 1, 1f);
        TrickCombat.sweep(caster, origin, origin, radius);
        var source = TrickCombat.source(caster, OVERRIPE);
        int charge = FullBloomManager.blooming(caster) ? 0 : NatureCombat.HIT_CHARGE;
        Set<UUID> struck = new HashSet<>();
        // A Roc wing may enter the burst before the body. Test the visible part, reward one hit per victim.
        for (var part : world.getOtherEntities(caster, new Box(origin, origin).expand(radius))) {
            if (!(SpellCombat.damageTarget(part) instanceof LivingEntity victim) || !victim.isAlive()
                    || victim.isSpectator() || victim instanceof ArmorStandEntity || victim instanceof AwakenedTreeEntity
                    || victim instanceof WandBoss boss && !boss.eligible(caster) || struck.contains(victim.getUuid())
                    || WandAllies.protectedFrom(caster, victim)) continue;
            Box box = part.getBoundingBox();
            Vec3d near = new Vec3d(Math.clamp(origin.x, box.minX, box.maxX), Math.clamp(origin.y, box.minY, box.maxY),
                    Math.clamp(origin.z, box.minZ, box.maxZ));
            if (near.squaredDistanceTo(origin) > radius * radius || !clear(caster, origin, near)) continue;
            struck.add(victim.getUuid());
            var hit = SpellCombat.damageWithResult(victim, world, source, damage, caster, WizardAffinity.NATURE);
            SpellCombat.rewardDamage(hit, caster, WizardAffinity.NATURE, charge);
            if (hit.healthLost() > 0) charge = 0;
        }
    }

    private static boolean clear(ServerPlayerEntity caster, Vec3d from, Vec3d to) {
        return caster.getEntityWorld().raycast(new RaycastContext(from, to, RaycastContext.ShapeType.COLLIDER,
                RaycastContext.FluidHandling.NONE, caster)).getType() == HitResult.Type.MISS;
    }

    static boolean swinging(ServerPlayerEntity player) { return VINES.containsKey(player.getUuid()); }

    private static boolean mobile(ServerPlayerEntity player) {
        return !player.hasVehicle() && !player.getAbilities().flying && !player.isGliding() && !player.isSleeping()
                && !StoneChargeManager.active(player) && !StoneTricks.burrowed(player) && !FireLeapManager.flying(player)
                && !HollowPurpleChargeManager.isCharging(player.getEntityWorld(), player);
    }

    private static void vine(ServerPlayerEntity caster) {
        Vine current = VINES.get(caster.getUuid());
        if (current != null) {
            if (start(caster, VINE, 0)) {
                VINES.remove(caster.getUuid());
                current.release();
            }
            return;
        }
        if (!mobile(caster)) return;
        var block = look(caster, VINE_REACH);
        var ally = allyInSight(caster, block);
        if (ally != null) {
            if (!ally.isSneaking()) { caster.sendMessage(Text.literal("Your party member must sneak for a rescue."), true); return; }
            if (!validWearer(caster, ally, caster.getEntityWorld()) || !mobile(ally) || caster.squaredDistanceTo(ally) < 4) return;
        } else if (block.getType() != HitResult.Type.BLOCK || caster.getEyePos().squaredDistanceTo(block.getPos()) < 4
                || !caster.getEntityWorld().getWorldBorder().contains(block.getBlockPos())) {
            caster.sendMessage(Text.literal("Aim at a block or a sneaking party member within 22 blocks."), true);
            return;
        }
        if (VINES.values().stream().anyMatch(v -> v.rider == caster || v.rider == ally || v.caster == ally)) return;
        var vine = new Vine(caster, block, ally);
        if (!vine.valid() || !start(caster, VINE, VINE_COOLDOWN)) return;
        VINES.put(caster.getUuid(), vine);
        TrickCombat.hud(caster, VINE, "RELEASE", 0);
        BlockNatureEvents.send(vine.world, BlockNatureEvents.VINE, caster.getId(), caster.getEyePos(), vine.anchor,
                ally == null ? -1 : ally.getId());
        vine.world.playSound(null, caster.getBlockPos(), ModSounds.SPELL_NATURE_VINE_SWING_CAST, SoundCategory.PLAYERS, .8f, 1f);
        SpringbloomManager.protectVineLanding(vine.rider);
        vine.move();
    }

    private static final class Vine {
        final ServerWorld world;
        final ServerPlayerEntity caster, rider;
        final BlockPos block;
        final Vec3d anchor;
        final double length;
        final long start;
        Vec3d velocity;

        Vine(ServerPlayerEntity caster, BlockHitResult hit, ServerPlayerEntity ally) {
            this.caster = caster;
            this.world = caster.getEntityWorld();
            this.rider = ally == null ? caster : ally;
            this.block = hit.getBlockPos();
            this.anchor = hit.getPos().add(Vec3d.of(hit.getSide().getVector()).multiply(.05));
            this.start = world.getTime();
            this.length = anchor.distanceTo(caster.getEyePos());
            // Start with a running jump. The vine redirects incoming motion rather than zeroing it.
            Vec3d incoming = rider.getEntityPos().subtract(new Vec3d(rider.lastX, rider.lastY, rider.lastZ));
            this.velocity = limit(incoming, .7).add(forward(caster).multiply(.67)).add(0, .79, 0);
        }

        boolean valid() {
            if (!validWearer(caster, rider, world) || !mobile(rider) || !mobile(caster)
                    || !(caster.getMainHandStack().getItem() instanceof AbstractWandItem)) return false;
            if (rider != caster) return rider.squaredDistanceTo(caster) <= 25 * 25
                    && clear(caster, caster.getEyePos(), rider.getEyePos());
            return world.isChunkLoaded(block) && !world.getBlockState(block).getCollisionShape(world, block).isEmpty()
                    && caster.getEyePos().distanceTo(anchor) <= length + 3 && clear(caster, caster.getEyePos(), anchor);
        }

        boolean tick() {
            long age = world.getTime() - start;
            if (age >= (caster == rider ? VINE_TICKS : 20) || !valid()) return false;
            if (caster != rider && caster.squaredDistanceTo(rider) <= 2.25) {
                push(rider, velocity.multiply(.15));
                return false;
            }
            if (age > 0) move();
            return true;
        }

        void move() {
            if (rider == caster) {
                var keys = rider.getPlayerInput();
                Vec3d forward = forward(rider);
                Vec3d pump = forward.multiply((keys.forward() ? 1 : 0) - (keys.backward() ? 1 : 0));
                pump = pump.add(new Vec3d(forward.z, 0, -forward.x)
                        .multiply((keys.left() ? 1 : 0) - (keys.right() ? 1 : 0)));
                velocity = swingVelocity(caster.getEyePos().subtract(anchor), velocity, pump, length, world.getTime() - start);
            } else {
                Vec3d pull = caster.getEyePos().subtract(rider.getEyePos());
                velocity = limit(pull.multiply(.28), 1.4).add(0, world.getTime() - start < 2 ? .45 : .07, 0);
            }
            TrickCombat.sweep(caster, caster.getEyePos(), rider == caster ? anchor : rider.getEyePos(), .28);
            push(rider, velocity);
        }

        void release() {
            if (rider.getEntityWorld() == world && !rider.isRemoved())
                world.playSound(null, rider.getBlockPos(), ModSounds.SPELL_NATURE_VINE_SWING_RELEASE,
                        SoundCategory.PLAYERS, .62f, 1f);
            TrickCombat.hud(caster, VINE, "", 0);
            BlockNatureEvents.send(world, BlockNatureEvents.VINE, caster.getId(), caster.getEyePos(), anchor, 0);
        }
    }

    /** Gravity and steering act freely on a slack vine. A taut vine removes only the outward motion. */
    static Vec3d swingVelocity(Vec3d radial, Vec3d velocity, Vec3d pump, double length, long age) {
        Vec3d next = velocity.multiply(.987).add(0, -.08, 0).add(limit(pump, 1).multiply(.04));
        // Take up the slack before a ground launch can run back into the floor.
        double rope = Math.max(length * .5, length - age * .43);
        Vec3d endpoint = radial.add(next);
        if (endpoint.length() > rope) next = endpoint.normalize().multiply(rope).subtract(radial);
        return limit(next, 1.45);
    }

    private static Vec3d limit(Vec3d v, double speed) { return v.lengthSquared() > speed * speed ? v.normalize().multiply(speed) : v; }
    private static Vec3d forward(ServerPlayerEntity player) {
        double yaw = Math.toRadians(player.getYaw());
        return new Vec3d(-Math.sin(yaw), 0, Math.cos(yaw));
    }

    /** Vanilla movement packets carry the impulses. Block collision and steering stay with normal player travel. */
    private static void push(ServerPlayerEntity rider, Vec3d velocity) {
        rider.fallDistance = 0;
        rider.setVelocity(velocity);
        rider.velocityModified = true;
        rider.networkHandler.sendPacket(new EntityVelocityUpdateS2CPacket(rider));
    }
}
