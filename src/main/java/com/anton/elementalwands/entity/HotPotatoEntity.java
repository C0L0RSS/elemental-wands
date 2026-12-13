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

/** The non-pickup coal and its growing split crust. HotPotato owns all movement and hits. */
public final class HotPotatoEntity extends Entity {
    private static final TrackedData<Integer> POPS = DataTracker.registerData(HotPotatoEntity.class, TrackedDataHandlerRegistry.INTEGER);
    public HotPotatoEntity(EntityType<? extends HotPotatoEntity> type, World world) {
        super(type, world);
        setNoGravity(true);
        noClip = true;
    }
    @Override protected void initDataTracker(DataTracker.Builder builder) { builder.add(POPS, 0); }
    public void setPops(int count) { dataTracker.set(POPS, count); }
    public int pops() { return dataTracker.get(POPS); }
    @Override protected void readCustomData(ReadView view) {}
    @Override protected void writeCustomData(WriteView view) {}
    @Override public boolean shouldSave() { return false; }
    @Override public boolean canHit() { return false; }
    @Override public boolean canBeHitByProjectile() { return false; }
    @Override public boolean isAttackable() { return false; }
    @Override public boolean damage(ServerWorld world, DamageSource source, float amount) { return false; }
}
