package com.anton.elementalwands.util;

import com.anton.elementalwands.party.WandAllies;
import com.anton.elementalwands.shard.ShardContent;
import com.anton.elementalwands.shard.ShardRules;

import java.util.*;
import com.anton.elementalwands.data.*;
import com.anton.elementalwands.item.AbstractWandItem;
import com.anton.elementalwands.network.ModNetworking;
import com.anton.elementalwands.registry.ModSounds;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

/** Held input has a short lease; heat/cooldown persist independently of held item and menus. */
public final class FireBuildManager {
    private record Channel(ItemStack wand, ServerWorld world, int hotbar, int expires, int started, boolean powered) {}
    private static final Map<UUID, Channel> CHANNELS = new HashMap<>();
    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(server -> { for (var player : server.getPlayerManager().getPlayerList()) tick(player); });
        ServerPlayConnectionEvents.DISCONNECT.register((handler,server) -> { stop(handler.player); });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> { CHANNELS.clear(); });
    }
    public static NbtCompound state(ServerPlayerEntity player) {
        return player.getAttachedOrElse(EWAttachments.FIRE_BUILD_STATE, new NbtCompound()).copy();
    }
    public static float heat(ServerPlayerEntity player) { return state(player).getFloat("heat",0); }
    public static boolean overheated(ServerPlayerEntity player) { return state(player).getBoolean("overheated",false); }
    public static int hopRemaining(ServerPlayerEntity player) {
        var data=state(player);if (!data.contains("hop_ready")) return 0;
        long elapsed=player.getEntityWorld().getTime()-(data.getLong("hop_ready",0L)-FireBuildRules.HOP_COOLDOWN);
        if (EntangleTracker.getStacks(player)>0) elapsed/=2;
        return (int)Math.clamp(FireBuildRules.HOP_COOLDOWN-elapsed,0,FireBuildRules.HOP_COOLDOWN);
    }
    private static boolean canUse(ServerPlayerEntity player, String id) {
        return WandLoadouts.canStartCast(player) && EWAttachments.getAffinity(player)==WizardAffinity.FIRE
                && player.getMainHandStack().getItem() instanceof AbstractWandItem
                && WandLoadouts.get(player).contains(id) && WandProgression.owns(player,WandSpells.find(id));
    }
    public static void hold(ServerPlayerEntity player) {
        if (!canUse(player,"flamethrower") || overheated(player)) { stop(player); return; }
        var stack=player.getMainHandStack(); int now=player.getEntityWorld().getServer().getTicks();
        var existing=CHANNELS.get(player.getUuid());
        if (existing!=null && (existing.world()!=player.getEntityWorld() || existing.wand()!=stack
                || existing.hotbar()!=player.getInventory().getSelectedSlot() || existing.expires()<now)) {
            stop(player);existing=null;
        }
        if (existing==null && !AbstractWandItem.tryStartCooldown(player.getEntityWorld(), player,stack,"flamethrower",AbstractWandItem.DEFAULT_PRIMARY_COOLDOWN_TICKS)) return;
        boolean powered = existing == null ? ShardContent.spend(player, "flamethrower") : existing.powered();
        CHANNELS.put(player.getUuid(),new Channel(stack,player.getEntityWorld(),player.getInventory().getSelectedSlot(),
                now+FireBuildRules.LEASE_TICKS,existing==null ? now : existing.started(), powered));
    }
    public static void stop(ServerPlayerEntity player) {
        var channel=CHANNELS.remove(player.getUuid());
        if(channel!=null) AbstractWandItem.startCooldown(player.getEntityWorld(),player,"flamethrower",AbstractWandItem.DEFAULT_PRIMARY_COOLDOWN_TICKS,false);
    }
    public static boolean spraying(ServerPlayerEntity player) { return CHANNELS.containsKey(player.getUuid()); }
    private static void tick(ServerPlayerEntity player) {
        var world=player.getEntityWorld(); int now=world.getServer().getTicks();
        var channel=CHANNELS.get(player.getUuid());
        if (channel!=null && (channel.expires()<now || channel.world()!=world || channel.wand()!=player.getMainHandStack()
                || channel.hotbar()!=player.getInventory().getSelectedSlot() || !canUse(player,"flamethrower"))) { stop(player);channel=null; }
        var data=state(player); float old=data.getFloat("heat",0); boolean locked=data.getBoolean("overheated",false);
        float heat=old;
        if (channel!=null && !locked) {
            heat=(float)Math.min(100,old+FireBuildRules.HEAT_PER_TICK);
            WandLoadouts.markCombat(player);
            int sprayTicks=now-channel.started();
            if (now%2==0) BlockFireEvents.send(world,64,BlockFireEvents.FLAME,player.getId(),player.getEyePos(),player.getRotationVec(1),new Vec3d(sprayTicks,0,0),heat,channel.powered());
            if (sprayTicks%FireBuildRules.DAMAGE_INTERVAL==1) flameDamage(player, FireBuildRules.flameDamage(sprayTicks), channel.powered());
            if (now%8==0) world.playSound(null,player.getBlockPos(),ModSounds.SPELL_FIRE_FLAMETHROWER_LOOP,SoundCategory.PLAYERS,0.45f,1f+heat/333);
            if (heat>=100) {
                locked=true;stop(player);
                BlockFireEvents.send(world,64,BlockFireEvents.FLAME_OVERHEAT,player.getId(),player.getEyePos(),Vec3d.ZERO,Vec3d.ZERO,0);
                world.playSound(null,player.getBlockPos(),ModSounds.SPELL_FIRE_FLAMETHROWER_OVERHEAT,SoundCategory.PLAYERS,0.65f,1f);
            }
        } else {
            heat=(float)Math.max(0,old-FireBuildRules.COOL_PER_TICK);
            if (heat<=FireBuildRules.UNLOCK_HEAT) locked=false;
        }
        if (heat!=old || locked!=data.getBoolean("overheated",false)) {
            data.putFloat("heat",heat);data.putBoolean("overheated",locked);player.setAttached(EWAttachments.FIRE_BUILD_STATE,data);
            if (now%2==0 || heat==0 || heat==100) ModNetworking.syncFireBuild(player);
        } else if (hopRemaining(player)>0 && now%4==0) ModNetworking.syncFireBuild(player);
    }
    private static boolean visible(ServerPlayerEntity player, Vec3d from, Vec3d to) {
        return player.getEntityWorld().raycast(new RaycastContext(from,to,RaycastContext.ShapeType.COLLIDER,RaycastContext.FluidHandling.NONE,player)).getType()==HitResult.Type.MISS;
    }
    private static boolean enemy(ServerPlayerEntity player, LivingEntity target) {
        return target!=player && target.isAlive() && !target.isSpectator() && !WandAllies.protectedFrom(player, target)
                && !(target instanceof net.minecraft.entity.passive.TameableEntity pet && pet.isOwner(player));
    }
    private static void flameDamage(ServerPlayerEntity player, float baseDamage, boolean powered) {
        float damage = baseDamage * ShardRules.multiplier(powered);
        double width = ShardRules.areaScale(powered);
        var eye=player.getEyePos();var aim=player.getRotationVec(1).normalize();boolean hit=false;
        // Keep the original forge and ignition footprint. A shard broadens combat, not world edits.
        ForgeBreath.pulse(player, eye, aim);
        for (int i = 1; i <= FireBuildRules.RANGE; i++) {
            var at = eye.add(aim.multiply(i));
            if (!visible(player, eye, at)) break;
            TrickCombat.sweep(player, at, at, FireBuildRules.radius(i) * width);
        }
        // The edge of a broad cone can project beyond the six-block axis-aligned box at an angle.
        double reach = powered ? Math.hypot(FireBuildRules.RANGE, FireBuildRules.radius(FireBuildRules.RANGE) * width)
                : FireBuildRules.RANGE;
        for (var target : player.getEntityWorld().getEntitiesByClass(LivingEntity.class,player.getBoundingBox().expand(reach), t -> enemy(player,t))) {
            boolean touches=false;
            for (double height : new double[]{0.15,0.5,0.85}) {
                var point=new Vec3d(target.getX(),target.getBodyY(height),target.getZ());
                if (FireBuildRules.inCone(eye, aim, point, width) && visible(player,eye,point)) { touches=true;break; }
            }
            if (touches) {
                SpellCombat.ignite(target,player,FireBuildRules.IGNITE_SECONDS);
                var result = SpellCombat.damageWithResult(target, player.getEntityWorld(),
                        player.getDamageSources().playerAttack(player), damage, player, WizardAffinity.FIRE);
                SpellCombat.rewardDamage(result, player, WizardAffinity.FIRE, 0);
                hit |= result.healthLost() > 0;
            }
        }
        if (hit) AbstractWandItem.addUltimateCharge(player.getMainHandStack(), 2);
    }
    private FireBuildManager() {}
}
