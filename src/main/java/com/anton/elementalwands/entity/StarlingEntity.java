package com.anton.elementalwands.entity;

import com.anton.elementalwands.party.WandAllies;
import com.anton.elementalwands.util.BossSummons;
import com.anton.elementalwands.util.Starlings;
import java.util.UUID;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.mob.PathAwareEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/** Shell Game's four one-hit bodies. Which one follows the player stays on the server. */
public final class StarlingEntity extends PathAwareEntity {
    private ServerPlayerEntity caster;

    public StarlingEntity(EntityType<? extends StarlingEntity> type, World world) {
        super(type, world);
        setNoGravity(true);
        setAiDisabled(true);
        setPersistent();
    }

    public static DefaultAttributeContainer.Builder createAttributes() {
        return createMobAttributes().add(EntityAttributes.MAX_HEALTH, 1).add(EntityAttributes.MOVEMENT_SPEED, 0)
                .add(EntityAttributes.KNOCKBACK_RESISTANCE, 1);
    }

    public void launch(ServerPlayerEntity player, Vec3d centre) {
        caster = player;
        moveCentre(centre);
    }

    public void moveCentre(Vec3d pos) { setPosition(pos.add(0, -getHeight() * .5, 0)); }
    public UUID ownerId() { return caster == null ? null : caster.getUuid(); }
    @Override public boolean shouldSave() { return false; }
    @Override public boolean isPushable() { return false; }
    // A hovering body can overlap the caster. Neither side should push the other around.
    @Override public void pushAwayFrom(Entity entity) {}
    @Override protected void pushAway(Entity entity) {}
    @Override public boolean canBeLeashed() { return false; }
    @Override public void takeKnockback(double strength, double x, double z) {}

    @Override public void tick() {
        setVelocity(Vec3d.ZERO);
        super.tick();
        if (!getEntityWorld().isClient() && caster == null) discard();
    }

    @Override public boolean damage(ServerWorld world, DamageSource source, float amount) {
        if (isRemoved() || !Float.isFinite(amount) || amount <= 0 || caster == null) return false;
        var enemy = source.getAttacker();
        if (enemy == null || WandAllies.protectedFrom(enemy, this)) return false;
        if (enemy instanceof LivingEntity boss && boss instanceof WandBoss && !BossSummons.vulnerable(boss, caster)) return false;
        Starlings.shatter(world, this);
        return true;
    }
}
