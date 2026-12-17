package com.anton.elementalwands.entity;

import com.anton.elementalwands.world.ReadyTerrain;
import com.anton.elementalwands.party.WandAllies;
import com.anton.elementalwands.util.SpellCombat;
import com.anton.elementalwands.util.FireTricks;
import com.anton.elementalwands.shard.ShardContent;
import com.anton.elementalwands.registry.ModEntities;
import com.anton.elementalwands.registry.ModSounds;
import com.anton.elementalwands.registry.ModSpellBlocks;
import com.anton.elementalwands.util.BlockFireEvents;
import com.anton.elementalwands.util.TemporaryBlockManager;
import com.anton.elementalwands.util.VanillaSpellReactions;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.projectile.ProjectileEntity;
import net.minecraft.entity.projectile.ProjectileUtil;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Set;

public class InfernoWaveEntity extends ProjectileEntity {

    private static final float DAMAGE = 6.0f;
    private static final int MAX_TRAVEL_DISTANCE = 20; // blocks
    private static final double PROJECTILE_SPEED = 1.5;
    private static final int FIRE_TRAIL_DURATION_TICKS = 40; // 2 seconds
    private static final int MAX_AGE_TICKS = 60; // backstop if startPos is ever lost

    private Vec3d startPos;
    private final Set<Integer> hitEntities = new HashSet<>();

    public InfernoWaveEntity(EntityType<? extends InfernoWaveEntity> type, World world) {
        super(type, world);
    }

    public InfernoWaveEntity(World world, LivingEntity owner) {
        super(ModEntities.INFERNO_WAVE, world);
        setOwner(owner);
        setPosition(owner.getEyePos().x, owner.getEyePos().y, owner.getEyePos().z);
        this.startPos = getEntityPos();

        // Set velocity in owner's facing direction
        Vec3d direction = owner.getRotationVec(1.0f).normalize();
        setVelocity(direction.multiply(PROJECTILE_SPEED));
    }

    private boolean protectsAlly(Entity target) {
        return WandAllies.protectedFrom(getOwner(), target)
                || (getEntityWorld() instanceof ServerWorld world && owner != null
                    && WandAllies.protectedFrom(world, owner.getUuid(), target));
    }

    @Override
    protected void initDataTracker(net.minecraft.entity.data.DataTracker.Builder builder) {
        // Required override - no custom data to track
    }

    @Override
    public boolean shouldSave() {
        return false;
    }

    @Override
    public void tick() {
        super.tick();

        if (getEntityWorld() instanceof ServerWorld serverWorld) {
            // Check if traveled too far
            if (age > MAX_AGE_TICKS || (startPos != null && getEntityPos().distanceTo(startPos) > MAX_TRAVEL_DISTANCE)) {
                // Out of range in open air: the fireball breaks apart where it is.
                BlockFireEvents.send(serverWorld, BlockFireEvents.INFERNO_BREAK, getEntityPos(), getVelocity().normalize(), ShardContent.powered(this));
                discard();
                return;
            }

            if (!ReadyTerrain.along(serverWorld, getEntityPos(), getEntityPos().add(getVelocity()))) {
                discard();
                return;
            }

            // Leave fire trail on ground
            BlockPos groundPos = getBlockPos().down();
            BlockPos firePos = getBlockPos();

            if (serverWorld.getBlockState(firePos).isAir() &&
                    serverWorld.getBlockState(groundPos).isSolidBlock(serverWorld, groundPos)) {

                Set<BlockPos> positions = new HashSet<>();
                positions.add(firePos);

                TemporaryBlockManager.placeTrackedTemporaryBlocks(
                        serverWorld,
                        positions,
                        ModSpellBlocks.INFERNO_FLAME.getDefaultState(),
                        FIRE_TRAIL_DURATION_TICKS,
                        state -> state.isAir(), owner == null ? null : owner.getUuid(), ShardContent.powered(this));
            }

            // A piercing hit must not hide a wall in the same tick. Stop the centre ray at the
            // first solid block and broaden only the damage contact, never the trail or ignition.
            Vec3d start = getEntityPos(), next = start.add(getVelocity());
            BlockHitResult wall = solid(serverWorld, start, next);
            Vec3d end = wall.getType() == HitResult.Type.BLOCK ? wall.getPos() : next;
            float margin = ProjectileUtil.getToleranceMargin(this);
            float reach = ShardContent.powered(this) ? margin + .20f : margin;
            FireTricks.intercept(getOwner(), start, end, reach);
            // A single 1.5-block step can cross several bodies. Resolve all contacts before advancing.
            var search = getBoundingBox().stretch(end.subtract(start)).expand(1);
            var hits = new ArrayList<EntityHitResult>();
            for (Entity target : serverWorld.getOtherEntities(this, search, this::canHit)) {
                var body = target.getBoundingBox().expand(margin);
                Vec3d contact = body.contains(start) ? start : body.raycast(start, end).orElse(null);
                if (contact == null && reach > margin) contact = exposedGraze(serverWorld, start, end, target, reach);
                if (contact != null) hits.add(new EntityHitResult(target, contact));
            }
            hits.sort(Comparator.comparingDouble(hit -> start.squaredDistanceTo(hit.getPos())));
            Vec3d before = getVelocity();
            for (EntityHitResult hit : hits) {
                if (hit.getEntity().isRemoved()) continue;
                onCollision(hit);
                if (isRemoved() || !before.equals(getVelocity())) return;
            }
            VanillaSpellReactions.igniteProjectile(serverWorld, this, wall);
            if (wall.getType() == HitResult.Type.BLOCK) {
                onCollision(wall);
                if (isRemoved()) return;
            }
        }

        // Update position
        Vec3d velocity = getVelocity();
        setPosition(getX() + velocity.x, getY() + velocity.y, getZ() + velocity.z);
    }

    /** Only the extra reach travels sideways. Clip it from the flight path to the nearest body surface. */
    private Vec3d exposedGraze(ServerWorld world, Vec3d start, Vec3d end, Entity target, float margin) {
        var body = target.getBoundingBox();
        var expanded = body.expand(margin);
        Vec3d contact = expanded.contains(start) ? start : expanded.raycast(start, end).orElse(null);
        if (contact == null) return null;
        Vec3d nearest = new Vec3d(Math.clamp(contact.x, body.minX, body.maxX),
                Math.clamp(contact.y, body.minY, body.maxY), Math.clamp(contact.z, body.minZ, body.maxZ));
        return ReadyTerrain.along(world, contact, nearest) && solid(world, contact, nearest).getType() == HitResult.Type.MISS
                ? contact : null;
    }

    private BlockHitResult solid(ServerWorld world, Vec3d from, Vec3d to) {
        return world.getCollisionsIncludingWorldBorder(new RaycastContext(from, to,
                RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, this));
    }

    @Override
    protected void onEntityHit(EntityHitResult entityHitResult) {
        if (!(getEntityWorld() instanceof ServerWorld serverWorld)) {
            return;
        }

        Entity target = entityHitResult.getEntity();
        if (protectsAlly(target)) return;

        // Pierce through - only damage each entity once
        if (hitEntities.contains(target.getId())) {
            return;
        }

        hitEntities.add(target.getId());

        Entity owner = getOwner();
        DamageSource source = SpellCombat.projectileSource(this, serverWorld.getDamageSources().generic());

        SpellCombat.damageAndReward(target, serverWorld, source, DAMAGE, owner,
                com.anton.elementalwands.data.WizardAffinity.FIRE);

        // Set target on fire
        SpellCombat.igniteFromCast(target, this.owner == null ? null : this.owner.getUuid(), 3);

        BlockFireEvents.send(serverWorld, BlockFireEvents.INFERNO_HIT,
                new Vec3d(target.getX(), target.getBodyY(0.63), target.getZ()), getVelocity().normalize(), ShardContent.powered(this));

        serverWorld.playSound(
                null,
                target.getBlockPos(),
                ModSounds.SPELL_FIRE_INFERNO_WAVE_HIT,
                SoundCategory.PLAYERS,
                0.5f, 1.0f);

        // DON'T discard - we pierce through enemies
    }

    @Override
    protected boolean canHit(Entity entity) {
        // The caster can still deliberately disarm a nearby ember with a direct click.
        if (entity instanceof FlashoverEmberEntity ember && ember.caster() == getOwner()) return false;
        return super.canHit(entity) && !protectsAlly(entity) && !hitEntities.contains(entity.getId());
    }

    @Override
    protected void onBlockHit(BlockHitResult blockHitResult) {
        // Inferno Wave stops on block collision
        if (getEntityWorld() instanceof ServerWorld serverWorld) {
            BlockFireEvents.send(serverWorld, 96, BlockFireEvents.INFERNO_BREAK, -1, blockHitResult.getPos(),
                    getVelocity().normalize(), Vec3d.of(blockHitResult.getSide().getVector()), 0, ShardContent.powered(this));
        }
        discard();
    }
}
