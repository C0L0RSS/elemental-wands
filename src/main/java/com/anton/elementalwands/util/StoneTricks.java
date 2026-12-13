package com.anton.elementalwands.util;

import com.anton.elementalwands.data.EWAttachments;
import com.anton.elementalwands.data.WizardAffinity;
import com.anton.elementalwands.entity.StoneAspectEntity;
import com.anton.elementalwands.entity.WandBoss;
import com.anton.elementalwands.item.AbstractWandItem;
import com.anton.elementalwands.item.StoneAbilityHandler;
import com.anton.elementalwands.party.WandAllies;
import com.anton.elementalwands.registry.ModEntities;
import com.anton.elementalwands.registry.ModParticles;
import com.anton.elementalwands.registry.ModSounds;
import java.util.*;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.*;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageTypes;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.ProjectileUtil;
import net.minecraft.registry.tag.DamageTypeTags;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.ActionResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.*;
import net.minecraft.world.RaycastContext;

/** A surface-bound dodge and a thrown, banking stone. No terrain is replaced. */
public final class StoneTricks {
    private static final String DIVE = "earthdive", SKIP = "skipping_stone";
    private static final int DURATION = 100, RECOVERY = 320;
    private static final Map<UUID, Dive> DIVES = new HashMap<>();
    private static final List<Disc> DISCS = new ArrayList<>();
    private StoneTricks() {}

    private static final class Dive {
        final ServerPlayerEntity player;
        final ServerWorld world;
        final StoneAspectEntity mound;
        Vec3d last;
        int age;
        Dive(ServerPlayerEntity player) {
            this.player = player;
            world = player.getEntityWorld();
            last = player.getEntityPos();
            mound = new StoneAspectEntity(ModEntities.EARTH_MOUND,world);
            mound.setPosition(last);
            mound.follow(player);
        }
    }

    public static boolean burrowed(PlayerEntity p) {
        if (p.getEntityWorld().isClient()) {
            var hints = p.getAttached(EWAttachments.SPELL_HINTS);
            return hints != null && hints.contains(DIVE);
        }
        var dive = DIVES.get(p.getUuid());
        return dive != null && dive.player == p && dive.world == p.getEntityWorld();
    }

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            for (Dive dive : List.copyOf(DIVES.values())) travel(dive);
            DISCS.removeIf(disc -> !disc.advance());
        });
        ServerPlayConnectionEvents.DISCONNECT.register((handler,server) -> clear(handler.player));
        ServerLivingEntityEvents.AFTER_DEATH.register((entity,source) -> {
            if (entity instanceof ServerPlayerEntity p) clear(p);
        });
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            for (Dive dive : List.copyOf(DIVES.values())) finish(dive,false);
            DISCS.forEach(d -> d.stone.discard());
            DISCS.clear();
        });
        // Ground and area damage still reaches the mound. A boss's melee attacks and
        // slams often use the very same damage source, so its hit tests distinguish them.
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity,source,amount) -> {
            if (!(entity instanceof ServerPlayerEntity p) || !burrowed(p)
                    || source.isIn(DamageTypeTags.BYPASSES_INVULNERABILITY)) return true;
            if (source.isIn(DamageTypeTags.IS_PROJECTILE)) return false;
            return source.getAttacker() instanceof WandBoss || !(source.isOf(DamageTypes.MOB_ATTACK)
                    || source.isOf(DamageTypes.MOB_ATTACK_NO_AGGRO) || source.isOf(DamageTypes.PLAYER_ATTACK)
                    || source.isOf(DamageTypes.MACE_SMASH));
        });
        AttackEntityCallback.EVENT.register((p,w,hand,e,hit) -> action(p));
        AttackBlockCallback.EVENT.register((p,w,hand,pos,side) -> action(p));
        UseBlockCallback.EVENT.register((p,w,hand,hit) -> action(p));
        UseEntityCallback.EVENT.register((p,w,hand,e,hit) -> action(p));
        UseItemCallback.EVENT.register((p,w,hand) -> action(p));
    }

    private static ActionResult action(PlayerEntity p) { return burrowed(p) ? ActionResult.FAIL : ActionResult.PASS; }

    private static void clear(ServerPlayerEntity player) {
        var dive = DIVES.get(player.getUuid());
        if (dive != null && dive.player == player) finish(dive,false);
        DISCS.removeIf(d -> {
            if (d.owner != player) return false;
            d.stone.discard();
            return true;
        });
    }

    public static void cast(ServerPlayerEntity p, String id) {
        if (!TrickCombat.ready(p,id)) return;
        ServerWorld world = p.getEntityWorld();
        if (SKIP.equals(id)) {
            if (!AbstractWandItem.tryStartCooldown(world,p,p.getMainHandStack(),id,160)) return;
            var disc = new Disc(p);
            if (world.spawnEntity(disc.stone)) DISCS.add(disc);
            world.playSound(null,p.getBlockPos(),SoundEvents.ENTITY_SNOWBALL_THROW,SoundCategory.PLAYERS,.9f,.6f);
        } else if (DIVE.equals(id)) {
            if (!supported(p) || !p.isOnGround() || p.isSleeping() || p.isClimbing() || p.isUsingItem()) return;
            // Reserve the recovery at entry too, so even losing the connection cannot erase it.
            if (!AbstractWandItem.tryStartCooldown(world,p,p.getMainHandStack(),id,RECOVERY)) return;
            Dive dive = new Dive(p);
            if (!world.spawnEntity(dive.mound)) return;
            DIVES.put(p.getUuid(),dive);
            TrickCombat.hud(p,DIVE,"UP",5);
            world.playSound(null,p.getBlockPos(),ModSounds.SPELL_STONE_FAULTLINE_CAST,SoundCategory.PLAYERS,.85f,.65f);
        } else return;
        WandLoadouts.markCombat(p);
    }

    private static boolean supported(ServerPlayerEntity p) {
        if (p.isTouchingWater() || p.isInLava() || p.hasVehicle() || p.isGliding() || p.getAbilities().flying) return false;
        Vec3d feet = p.getEntityPos();
        var pos = BlockPos.ofFloored(feet.add(0,-.05,0));
        var world = p.getEntityWorld();
        return world.isChunkLoaded(pos) && world.getFluidState(pos).isEmpty()
                && world.getFluidState(p.getBlockPos()).isEmpty()
                && world.getBlockCollisions(p, new Box(feet.add(-.2,-.13,-.2),feet.add(.2,.01,.2))).iterator().hasNext();
    }

    private static void travel(Dive dive) {
        var p = dive.player;
        if (!TrickCombat.active(p,dive.world,WizardAffinity.STONE) || dive.mound.isRemoved()
                || p.isSleeping() || p.squaredDistanceTo(dive.last) > 9) {
            finish(dive,false); return;
        }
        // Ordinary movement owns steering, step-up collision and arena boundaries. A loss
        // of support ends the dive before it can turn into a bridge over a gap.
        if (++dive.age >= DURATION || p.getPlayerInput().jump() || !supported(p)) {
            surface(p); return;
        }
        Vec3d at = p.getEntityPos();
        TrickCombat.sweep(p,dive.last,at,.48);
        dive.mound.setPosition(at);
        if (dive.age%2==0) dive.world.spawnParticles(ModParticles.STONE_DUST,at.x,at.y+.1,at.z,3,.34,.08,.34,.012);
        dive.last = at;
        TrickCombat.hud(p,DIVE,"UP",(DURATION-dive.age+19)/20);
    }

    public static void surface(ServerPlayerEntity p) {
        var dive = DIVES.get(p.getUuid());
        if (dive != null && dive.player == p)
            finish(dive,TrickCombat.active(p,dive.world,WizardAffinity.STONE) && !p.hasVehicle()
                    && p.squaredDistanceTo(dive.last)<=9);
    }

    private static void finish(Dive dive, boolean burst) {
        var p = dive.player;
        if (!DIVES.remove(p.getUuid(),dive)) return;
        dive.mound.discard();
        TrickCombat.hud(p,DIVE,"",0);
        AbstractWandItem.startCooldown(p.getEntityWorld(),p,DIVE,RECOVERY,burst);
        if (!burst) return;
        Vec3d at = p.getEntityPos();
        ServerWorld world = dive.world;
        world.playSound(null,p.getBlockPos(),ModSounds.SPELL_STONE_FAULTLINE_ERUPT,SoundCategory.PLAYERS,.85f,1.3f);
        world.spawnParticles(ModParticles.STONE_SHARD,at.x,at.y+.2,at.z,18,.85,.24,.85,.1);
        world.spawnParticles(ModParticles.STONE_SHOCKWAVE,at.x,at.y+.1,at.z,1,0,0,0,0);
        TrickCombat.sweep(p,at,at,2.5);
        Vec3d v = p.getVelocity();
        p.setVelocity(v.x,Math.max(.46,v.y),v.z);
        p.setOnGround(false);
        p.velocityModified = true;
        var hit = new HashSet<UUID>();
        for (var body : world.getEntitiesByClass(LivingEntity.class,p.getBoundingBox().expand(2.5),e -> enemy(p,e))) {
            LivingEntity target = (LivingEntity) SpellCombat.damageTarget(body);
            if (body.getBoundingBox().squaredMagnitude(at) > 6.25 || hit.contains(target.getUuid())
                    || ray(p,at.add(0,.6,0),body.getBoundingBox().getCenter()).getType()!=HitResult.Type.MISS) continue;
            hit.add(target.getUuid());
            if (SpellCombat.damageAndReward(target,world,TrickCombat.source(p,DIVE),4,p,WizardAffinity.STONE,3)
                    && !(target instanceof WandBoss)) {
                Vec3d out = body.getEntityPos().subtract(at).multiply(1,0,1).normalize();
                target.addVelocity(out.x*.64,.32,out.z*.64);
                target.velocityModified = true;
            }
        }
    }

    private static boolean enemy(ServerPlayerEntity p, LivingEntity body) {
        Entity target = SpellCombat.damageTarget(body);
        return body.isAlive() && !body.isSpectator() && !(body instanceof ArmorStandEntity)
                && !(body instanceof PlayerEntity player && player.isCreative()) && !WandAllies.protectedFrom(p,target)
                && (!(target instanceof WandBoss boss) || boss.eligible(p));
    }

    private static net.minecraft.util.hit.BlockHitResult ray(ServerPlayerEntity p, Vec3d from, Vec3d to) {
        return p.getEntityWorld().raycast(new RaycastContext(from,to,RaycastContext.ShapeType.COLLIDER,RaycastContext.FluidHandling.NONE,p));
    }

    /** Five real contacts. A bank off one's own wall adds two steps of power but costs only one contact. */
    private static final class Disc {
        final ServerPlayerEntity owner;
        final ServerWorld world;
        final StoneAspectEntity stone;
        Vec3d velocity;
        UUID last;
        int age, skips, power;

        Disc(ServerPlayerEntity p) {
            owner = p;
            world = p.getEntityWorld();
            stone = new StoneAspectEntity(ModEntities.SKIPPING_STONE,world);
            stone.setPosition(p.getEyePos());
            velocity = p.getRotationVec(1).normalize().multiply(1.48);
        }

        boolean advance() {
            if (stone.isRemoved() || ++age > 50 || !TrickCombat.active(owner,world,WizardAffinity.STONE)) return end();
            Vec3d from = stone.getEntityPos(), to = from.add(velocity);
            if (!world.isChunkLoaded(BlockPos.ofFloored(to)) || !world.getWorldBorder().contains(BlockPos.ofFloored(to))) return end();
            var block = ray(owner,from,to);
            Vec3d stop = block.getPos();
            var contact = ProjectileUtil.raycast(owner,from,stop,new Box(from,stop).expand(.6),
                    e -> e instanceof LivingEntity body && body.canBeHitByProjectile() && enemy(owner,body)
                            && !SpellCombat.damageTarget(body).getUuid().equals(last),from.squaredDistanceTo(stop));
            if (contact != null) stop = contact.getPos();
            TrickCombat.sweep(owner,from,stop,.26);
            stone.setPosition(stop);
            world.spawnParticles(ModParticles.STONE_DUST,stop.x,stop.y,stop.z,2,.12,.04,.12,0);
            if (contact == null && block.getType()==HitResult.Type.MISS) {
                velocity = velocity.add(0,-.095,0);
                return true;
            }
            Vec3d normal;
            if (contact != null) {
                Entity target = SpellCombat.damageTarget(contact.getEntity());
                last = target.getUuid();
                SpellCombat.damageAndReward(target,world,TrickCombat.source(owner,SKIP),5+2*power,owner,WizardAffinity.STONE,4);
                normal = stop.subtract(contact.getEntity().getBoundingBox().getCenter()).multiply(1,0,1).normalize();
                if (normal.lengthSquared()<.01 || velocity.dotProduct(normal)>=0) normal=velocity.normalize().negate();
                power++;
            } else {
                last = null;
                normal = Vec3d.of(block.getSide().getVector());
                power += StoneAbilityHandler.ownsWall(world,owner.getUuid(),block.getBlockPos()) ? 2 : 1;
            }
            power = Math.min(5,power);
            world.playSound(null,stone.getBlockPos(),SoundEvents.BLOCK_STONE_HIT,SoundCategory.PLAYERS,.95f,.85f+power*.2f);
            world.spawnParticles(ModParticles.STONE_SHARD,stop.x,stop.y,stop.z,6,.13,.1,.13,.065);
            if (++skips >= 5) return end();
            velocity = velocity.subtract(normal.multiply(2*velocity.dotProduct(normal))).multiply(.94);
            if (normal.y>.5 || contact!=null) velocity = new Vec3d(velocity.x,.33,velocity.z);
            stone.setPosition(stop.add(normal.multiply(.035)));
            return true;
        }

        boolean end() { stone.discard(); return false; }
    }
}
