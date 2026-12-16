package com.anton.elementalwands.util;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.block.BlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityDimensions;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.FallingBlockEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.particle.BlockParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.RegistryKey;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.collection.Pool;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.explosion.Explosion;

import com.anton.elementalwands.registry.ModParticles;
import com.anton.elementalwands.registry.ModSounds;
import com.anton.elementalwands.registry.ModSpellBlocks;

public final class MeteorManager {

    private static final class Meteor {
        private final int entityId;
        private final UUID casterUuid;
        private final Vec3d landingBrandPos;
        private final double spawnY;
        private Vec3d lastPos;
        private final float explosionPower;
        private final int expiryTick;

        private Meteor(int entityId, UUID casterUuid, Vec3d landingBrandPos, double spawnY, Vec3d lastPos,
                float explosionPower, int expiryTick) {
            this.entityId = entityId;
            this.casterUuid = casterUuid;
            this.landingBrandPos = landingBrandPos;
            this.spawnY = spawnY;
            this.lastPos = lastPos;
            this.explosionPower = explosionPower;
            this.expiryTick = expiryTick;
        }
    }

    private static final Map<RegistryKey<World>, List<Meteor>> METEORS = new HashMap<>();
    private static final int WARNING_RADIUS = 60; // blocks
    public static final float MAX_DAMAGE = 60;
    public static final double FULL_DAMAGE_RADIUS = 3, DAMAGE_RADIUS = 10;
    private static final net.minecraft.world.explosion.ExplosionBehavior DAMAGE =
            new net.minecraft.world.explosion.ExplosionBehavior() {
        @Override
        public float calculateDamage(Explosion explosion, Entity entity, float exposure) {
            var box = entity.getBoundingBox();
            Vec3d center = explosion.getPosition();
            double distance = center.distanceTo(new Vec3d(
                    Math.clamp(center.x, box.minX, box.maxX),
                    Math.clamp(center.y, box.minY, box.maxY),
                    Math.clamp(center.z, box.minZ, box.maxZ)));
            return impactDamage(distance, exposure);
        }
    };

    public static float impactDamage(double distance, float exposure) {
        double falloff = Math.clamp((DAMAGE_RADIUS - distance) / (DAMAGE_RADIUS - FULL_DAMAGE_RADIUS), 0, 1);
        return (float)(MAX_DAMAGE * falloff * Math.clamp(exposure, 0, 1));
    }

    private MeteorManager() {
    }

    public static void init() {
        ServerTickEvents.END_WORLD_TICK.register(MeteorManager::tickWorld);
        // World keys repeat across saves and the tick counter restarts at zero, so a
        // meteor left in flight would otherwise detonate in the next world loaded.
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> METEORS.clear());
    }

    /** Returns the falling meteor, for fixtures that check where it started. */
    public static FallingBlockEntity spawnMeteor(ServerWorld world, PlayerEntity caster, Vec3d targetPos, int spawnHeight,
            float explosionPower) {
        BlockState meteorState = ModSpellBlocks.METEOR_CORE.getDefaultState();

        // Construct the projectile directly: even the occupied-column fallback must
        // preserve block entities, inventories and neighboring blocks at the spawn cell.
        double spawnY = WandUtils.realmKeepsTerrain(world)
                ? arenaSpawnY(world, targetPos, spawnHeight)
                : findClearSpawnPos(world, BlockPos.ofFloored(targetPos), spawnHeight).getY();
        BlockPos spawnBlockPos = BlockPos.ofFloored(targetPos.x, spawnY, targetPos.z);
        FallingBlockEntity meteor = com.anton.elementalwands.mixin.FallingBlockEntityInvoker.elementalwands$create(
                world, targetPos.x, spawnY, targetPos.z, meteorState);
        meteor.setVelocity(0.0, -0.2, 0.0); // BUFFED: Much slower fall (was -0.3)
        // Explosion is the sole impact damage path; falling collision must not stack with it.
        meteor.setDestroyedOnLanding();
        world.spawnEntity(meteor);
        Vec3d landingBrandPos = findLandingBrandPos(world, meteor, targetPos, spawnBlockPos);

        int now = world.getServer().getTicks();
        METEORS.computeIfAbsent(world.getRegistryKey(), _k -> new ArrayList<>())
                .add(new Meteor(meteor.getId(), caster.getUuid(), landingBrandPos, meteor.getY(),
                        meteor.getEntityPos(),
                        explosionPower, now + 240));

        // The omen starts overhead, up to 35 blocks above the ring. Account for that
        // height so a listener at the edge of the warning can still hear it fall.
        double reach = Math.hypot(WARNING_RADIUS, spawnY - targetPos.y);
        // A roof can be the landing surface. Below 20 blocks the fall takes less than
        // 1.5 seconds and the long warning would still be rising after the impact.
        double drop = Math.max(0, meteor.getY() - landingBrandPos.y);
        boolean shortFall = drop < 20;
        float pitch = shortFall ? (float) (1.2 - .015 * drop) : (float) Math.clamp(Math.sqrt(35 / drop), 1, 1.35);
        world.playSound(null, spawnBlockPos, shortFall ? ModSounds.SPELL_FIRE_METEOR_CAST_LOW
                : ModSounds.SPELL_FIRE_METEOR_CAST, SoundCategory.PLAYERS, ModSounds.warningVolume(reach), pitch);

        // BUFFED: Display HUD title to all players within 60-block radius
        for (ServerPlayerEntity player : world.getPlayers()) {
            if (player.squaredDistanceTo(targetPos) <= WARNING_RADIUS * WARNING_RADIUS) {
                player.sendMessage(
                        net.minecraft.text.Text.literal("⚠ MAXIMUM METEOR DETECTED ⚠")
                                .formatted(net.minecraft.util.Formatting.RED, net.minecraft.util.Formatting.BOLD),
                        true); // true = actionbar
            }
        }

        // Clients draw the ball from the falling block and the warning ring from this event.
        BlockFireEvents.send(world, 160, BlockFireEvents.METEOR_FALL, meteor.getId(), landingBrandPos, Vec3d.ZERO, Vec3d.ZERO,
                (float) meteor.getY());
        return meteor;
    }

    /**
     * The point a cast aims the meteor at. In a boss arena a wall hit moves out beside the wall
     * and a ceiling hit moves just under the ceiling, so the meteor drops onto the fight instead
     * of starting inside the block. Everywhere else it is the hit itself.
     */
    public static Vec3d aimPoint(ServerWorld world, HitResult hit) {
        if (!WandUtils.realmKeepsTerrain(world) || hit.getType() != HitResult.Type.BLOCK || !(hit instanceof BlockHitResult block))
            return hit.getPos();
        EntityDimensions size = EntityType.FALLING_BLOCK.getDimensions();
        Direction side = block.getSide();
        double away = side == Direction.DOWN ? size.height() : side.getAxis().isHorizontal() ? size.width() / 2 : 0;
        return hit.getPos().add(Vec3d.of(side.getVector()).multiply(away + 0.01));
    }

    /** Highest air cell in the column at or below the requested height, at least four blocks above the target. */
    private static BlockPos findClearSpawnPos(ServerWorld world, BlockPos target, int spawnHeight) {
        BlockPos.Mutable pos = target.mutableCopy();
        for (int y = target.getY() + spawnHeight; y >= target.getY() + 4; y--) {
            pos.setY(y);
            if (world.getBlockState(pos).isAir()) return pos.toImmutable();
        }
        return target.up(spawnHeight);
    }

    /**
     * In a boss arena the meteor starts up to spawnHeight above the target but under the first
     * solid block in the way, measured upward from the target, so the barrier lid (or an arch
     * inside the arena) stays above it and it always falls onto the fight. Outside the arenas a
     * roof still shelters what is under it; see {@link #findClearSpawnPos}.
     */
    static double arenaSpawnY(ServerWorld world, Vec3d target, int spawnHeight) {
        EntityDimensions size = EntityType.FALLING_BLOCK.getDimensions();
        double half = size.width() / 2, top = Math.min(target.y + spawnHeight, world.getTopYInclusive());
        double y = target.y;
        // Each step checks the slab the meteor would sweep between one start and the next, so a
        // thin block cannot slip between two checked heights.
        while (y + 1 <= top && world.isBlockSpaceEmpty(null, new Box(
                target.x - half, y + size.height(), target.z - half,
                target.x + half, y + 1 + size.height(), target.z + half))) {
            y += 1;
        }
        return y;
    }

    private static void tickWorld(ServerWorld world) {
        List<Meteor> meteors = METEORS.get(world.getRegistryKey());
        if (meteors == null || meteors.isEmpty())
            return;

        int now = world.getServer().getTicks();

        Iterator<Meteor> it = meteors.iterator();
        while (it.hasNext()) {
            Meteor meteor = it.next();

            if (now >= meteor.expiryTick) {
                it.remove();
                continue;
            }

            Entity entity = world.getEntityById(meteor.entityId);
            if (!(entity instanceof FallingBlockEntity falling) || entity.isRemoved()) {
                explode(world, meteor);
                it.remove();
                continue;
            }

            meteor.lastPos = falling.getEntityPos();

            // Repeated for players who come into range mid-fall; clients keep one ring per meteor.
            if (now % 10 == 0) BlockFireEvents.send(world, 160, BlockFireEvents.METEOR_FALL, meteor.entityId,
                    meteor.landingBrandPos, Vec3d.ZERO, Vec3d.ZERO, (float) meteor.spawnY);

            if (falling.isOnGround()) {
                explode(world, meteor);
                falling.discard();
                it.remove();
            }
        }

        if (meteors.isEmpty()) {
            METEORS.remove(world.getRegistryKey());
        }
    }

    private static void explode(ServerWorld world, Meteor meteor) {
        PlayerEntity caster = world.getPlayerByUuid(meteor.casterUuid);

        world.createExplosion(
                caster,
                Explosion.createDamageSource(world, caster),
                new com.anton.elementalwands.party.WandExplosionBehavior(world, meteor.casterUuid, DAMAGE, com.anton.elementalwands.data.WizardAffinity.FIRE),
                meteor.lastPos.x,
                meteor.lastPos.y,
                meteor.lastPos.z,
                meteor.explosionPower,
                true,
                SpellBlockProtection.METEOR.enabled(world) ? World.ExplosionSourceType.NONE : World.ExplosionSourceType.MOB,
                ParticleTypes.EXPLOSION,
                ParticleTypes.EXPLOSION_EMITTER,
                Pool.<BlockParticleEffect>empty(),
                ModSounds.entry(ModSounds.SPELL_FIRE_METEOR_IMPACT_BLAST));
        VanillaSpellReactions.igniteAlong(world, caster, meteor.lastPos.add(0, .05, 0), meteor.lastPos.add(0, -3, 0));
        world.playSound(null, BlockPos.ofFloored(meteor.lastPos), ModSounds.SPELL_FIRE_METEOR_IMPACT_BOOM,
                SoundCategory.PLAYERS,
                1.8f, 1.0f);
        BlockFireEvents.send(world, 160, BlockFireEvents.METEOR_IMPACT, -1, meteor.lastPos, Vec3d.ZERO, Vec3d.ZERO, 0);
    }

    private static Vec3d findLandingBrandPos(ServerWorld world, Entity meteor,
            Vec3d targetPos, BlockPos spawnBlockPos) {
        Vec3d start = new Vec3d(targetPos.x, spawnBlockPos.getY() + 0.5, targetPos.z);
        Vec3d end = new Vec3d(targetPos.x, world.getBottomY(), targetPos.z);
        BlockHitResult hit = world.raycast(new RaycastContext(
                start,
                end,
                RaycastContext.ShapeType.COLLIDER,
                RaycastContext.FluidHandling.NONE,
                meteor));
        return hit.getType() == HitResult.Type.MISS
                ? targetPos
                : hit.getPos().add(0.0, 0.02, 0.0);
    }
}
