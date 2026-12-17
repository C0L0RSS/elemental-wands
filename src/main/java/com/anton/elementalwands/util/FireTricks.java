package com.anton.elementalwands.util;

import com.anton.elementalwands.world.ReadyTerrain;
import com.anton.elementalwands.data.WandSpells;
import com.anton.elementalwands.data.WizardAffinity;
import com.anton.elementalwands.shard.ShardContent;
import com.anton.elementalwands.entity.WandBoss;
import com.anton.elementalwands.item.AbstractWandItem;
import com.anton.elementalwands.party.WandAllies;
import java.util.*;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.projectile.ProjectileEntity;
import net.minecraft.entity.projectile.ProjectileUtil;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.Uuids;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

/** Fire's two recastable tricks run on the server, independently of the currently held item. */
public final class FireTricks {
    public static final String TRAIL = "powder_trail", POTATO = "hot_potato";
    public static final int COOLDOWN = 240;
    // Vanilla TNT can outlive a session. Keep its protection even if the owner logs out mid-fuse.
    public static final AttachmentType<UUID> POWDER_OWNER = AttachmentRegistry.create(
            Identifier.of("elementalwands", "powder_owner"), builder -> builder.persistent(Uuids.INT_STREAM_CODEC));

    private static final Map<UUID, PowderTrail> TRAILS = new HashMap<>();
    private static final Map<UUID, HotPotato> COALS = new HashMap<>();

    private FireTricks() {}

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            for (var line : List.copyOf(TRAILS.values())) {
                if (!active(line.owner, line.world, TRAIL) || !line.tick()) endTrail(line.owner);
            }
            for (var coal : List.copyOf(COALS.values())) {
                if (!active(coal.owner, coal.world, POTATO) || !coal.tick()) endCoal(coal.owner);
            }
        });
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (entity instanceof ServerPlayerEntity p) cancel(p);
        });
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> cancel(handler.player));
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            for (var line : List.copyOf(TRAILS.values())) endTrail(line.owner);
            for (var coal : List.copyOf(COALS.values())) endCoal(coal.owner);
        });
    }

    private static boolean active(ServerPlayerEntity p, ServerWorld world, String id) {
        return TrickCombat.active(p, world, WizardAffinity.FIRE)
                && WandProgression.owns(p, WandSpells.find(id)) && WandLoadouts.get(p).contains(id);
    }

    private static void endTrail(ServerPlayerEntity p) {
        var trail = TRAILS.remove(p.getUuid());
        if (trail == null) return;
        trail.clearVisuals();
        TrickCombat.hud(p, TRAIL, "", 0);
    }

    private static void endCoal(ServerPlayerEntity p) {
        var coal = COALS.remove(p.getUuid());
        if (coal == null) return;
        coal.discard();
        TrickCombat.hud(p, POTATO, "", 0);
    }

    private static void cancel(ServerPlayerEntity p) { endTrail(p); endCoal(p); }

    public static void cast(ServerPlayerEntity p, String id) {
        if ((!TRAIL.equals(id) && !POTATO.equals(id)) || !TrickCombat.ready(p, id)) return;
        var world = p.getEntityWorld();
        if (TRAIL.equals(id)) {
            PowderTrail line = TRAILS.get(p.getUuid());
            if (line != null) {
                if (!active(p, line.world, id)) { endTrail(p); return; }
                if (line.burning() || !AbstractWandItem.tryStartCooldown(world, p, p.getMainHandStack(), id, 0)) return;
                line.ignite();
                TrickCombat.hud(p, TRAIL, "", 0);
            } else {
                Vec3d floor = PowderTrail.floor(p, p.getEntityPos());
                if (floor == null || !AbstractWandItem.tryStartCooldown(world, p, p.getMainHandStack(), id, COOLDOWN)) return;
                TRAILS.put(p.getUuid(), new PowderTrail(p, floor, ShardContent.spend(p, TRAIL)));
                TrickCombat.hud(p, TRAIL, "IGNITE", 0);
            }
        } else {
            if (COALS.containsKey(p.getUuid())
                    || !AbstractWandItem.tryStartCooldown(world, p, p.getMainHandStack(), id, COOLDOWN)) return;
            var coal = new HotPotato(p);
            if (!coal.spawn()) return;
            COALS.put(p.getUuid(), coal);
        }
        FireBuildManager.stop(p);
        WandLoadouts.markCombat(p);
    }

    /** A successful Fireball cast bats a returning coal. It still fires the player's normal shot. */
    public static void bat(ServerPlayerEntity p) {
        var coal = COALS.get(p.getUuid());
        if (coal != null && active(p, coal.world, POTATO)) coal.bat();
    }

    /** Call with a spell's actual swept path, clipped at cover, or identical endpoints for a burst. */
    public static void cut(ServerPlayerEntity caster, Vec3d from, Vec3d to, double radius) {
        for (var line : TRAILS.values()) {
            if (caster.getEntityWorld() == line.world && !WandAllies.protectedFrom(caster, line.owner))
                line.cut(caster, from, to, radius);
        }
    }

    /** Use the spell's own stop, so a pass behind its first victim or a wall stays safe. */
    public static void intercept(ProjectileEntity shot, HitResult stop) {
        if (COALS.isEmpty()) return;
        Vec3d from = shot.getEntityPos();
        Vec3d to = stop.getType() == HitResult.Type.MISS ? from.add(shot.getVelocity()) : stop.getPos();
        intercept(shot.getOwner(), from, to, ProjectileUtil.getToleranceMargin(shot));
    }

    /** Contact breaks the pass without consuming the spell or awarding a damage hit. */
    public static void intercept(Entity attacker, Vec3d from, Vec3d to, double radius) {
        if (COALS.isEmpty() || !(attacker instanceof ServerPlayerEntity caster) || caster.isRemoved()
                || caster.isDisconnected()) return;
        for (var coal : COALS.values()) {
            if (caster != coal.owner && caster.getEntityWorld() == coal.world)
                coal.intercept(caster, from, to, radius);
        }
    }

    static boolean enemy(ServerPlayerEntity p, LivingEntity target) {
        return target.isAlive() && !target.isRemoved() && !target.isSpectator() && !(target instanceof ArmorStandEntity)
                && !(target instanceof ServerPlayerEntity other && other.isCreative())
                && (!(target instanceof WandBoss boss) || boss.eligible(p)) && !WandAllies.protectedFrom(p, target);
    }

    static boolean clear(ServerPlayerEntity p, Vec3d from, Vec3d to) {
        return ReadyTerrain.along(p.getEntityWorld(), from, to)
                && p.getEntityWorld().raycast(new RaycastContext(from, to, RaycastContext.ShapeType.COLLIDER,
                RaycastContext.FluidHandling.NONE, p)).getType() == HitResult.Type.MISS;
    }

    static boolean canEdit(ServerPlayerEntity p, BlockPos pos) {
        return VanillaSpellReactions.canModify(p.getEntityWorld(), p, pos);
    }
}
