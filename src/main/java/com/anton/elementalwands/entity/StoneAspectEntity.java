package com.anton.elementalwands.entity;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.storage.ReadView;
import net.minecraft.storage.WriteView;
import net.minecraft.world.World;

/** Cosmetic shell for Stone's travelling disc or mound. The server tracks collisions separately. */
public final class StoneAspectEntity extends Entity {
    private static final TrackedData<Integer> RIDER = DataTracker.registerData(StoneAspectEntity.class, TrackedDataHandlerRegistry.INTEGER);
    public StoneAspectEntity(EntityType<? extends StoneAspectEntity> type, World world) {
        super(type, world);
        setNoGravity(true);
        noClip = true;
    }
    @Override protected void initDataTracker(DataTracker.Builder builder) { builder.add(RIDER, -1); }
    public void follow(Entity player) { dataTracker.set(RIDER, player.getId()); }
    public Entity rider() { return getEntityWorld().getEntityById(dataTracker.get(RIDER)); }
    @Override protected void readCustomData(ReadView view) {}
    @Override protected void writeCustomData(WriteView view) {}
    @Override public boolean shouldSave() { return false; }
    @Override public boolean canHit() { return false; }
    @Override public boolean canBeHitByProjectile() { return false; }
    @Override public boolean isAttackable() { return false; }
    @Override public boolean damage(ServerWorld world, DamageSource source, float amount) { return false; }
}
