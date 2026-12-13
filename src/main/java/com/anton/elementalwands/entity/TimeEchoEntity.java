package com.anton.elementalwands.entity;

import com.anton.elementalwands.util.DejaVu;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.storage.ReadView;
import net.minecraft.storage.WriteView;
import net.minecraft.world.World;

/** A stationary, non-living afterimage. Only the person it depicts can break their link. */
public final class TimeEchoEntity extends Entity {
    private static final TrackedData<Integer> TARGET = DataTracker.registerData(TimeEchoEntity.class, TrackedDataHandlerRegistry.INTEGER);
    private static final TrackedData<Integer> CRACKS = DataTracker.registerData(TimeEchoEntity.class, TrackedDataHandlerRegistry.INTEGER);
    private LivingEntity original;

    public TimeEchoEntity(EntityType<? extends TimeEchoEntity> type, World world) {
        super(type, world);
        setNoGravity(true);
        noClip = true;
    }
    @Override protected void initDataTracker(DataTracker.Builder builder) {
        builder.add(TARGET, -1);
        builder.add(CRACKS, 0);
    }
    public void snapshot(LivingEntity body) {
        original = body;
        dataTracker.set(TARGET, body.getId());
        refreshPositionAndAngles(body.getX(), body.getY(), body.getZ(), body.getBodyYaw(), body.getPitch());
    }
    public int targetId() { return dataTracker.get(TARGET); }
    public void setCracks(int count) { dataTracker.set(CRACKS, count); }
    public int cracks() { return dataTracker.get(CRACKS); }
    @Override public void tick() {
        super.tick();
        if (!getEntityWorld().isClient() && (original == null || !original.isAlive() || age > 105)) discard();
    }
    @Override public boolean handleAttack(Entity attacker) {
        if (attacker == original && attacker instanceof ServerPlayerEntity player) DejaVu.breakLink(player, this);
        return true;
    }
    @Override public boolean damage(ServerWorld world, DamageSource source, float amount) { return false; }
    @Override public boolean canHit() {
        return !isRemoved() && (!getEntityWorld().isClient()
                || getEntityWorld().getEntityById(targetId()) instanceof net.minecraft.entity.player.PlayerEntity p && p.isMainPlayer());
    }
    @Override public boolean canBeHitByProjectile() { return false; }
    @Override public boolean shouldSave() { return false; }
    @Override protected void readCustomData(ReadView view) {}
    @Override protected void writeCustomData(WriteView view) {}
}
