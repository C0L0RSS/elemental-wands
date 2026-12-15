package com.anton.elementalwands.entity;

import com.anton.elementalwands.shard.ShardContent;
import com.anton.elementalwands.shard.ShardRules;
import com.anton.elementalwands.util.BlockNatureEvents;
import com.anton.elementalwands.data.EWAttachments;
import com.anton.elementalwands.data.WizardAffinity;
import com.anton.elementalwands.item.AbstractWandItem;
import com.anton.elementalwands.party.WandAllies;
import com.anton.elementalwands.registry.ModSounds;
import com.anton.elementalwands.util.NatureCombat;
import com.anton.elementalwands.util.SpellCombat;
import com.anton.elementalwands.util.FireTricks;
import com.anton.elementalwands.util.ThornLashRules;
import java.util.UUID;
import net.minecraft.entity.*;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.data.*;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.storage.ReadView;
import net.minecraft.storage.WriteView;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.World;

/** One forward bite, committed on press. Stable entity/spell IDs preserve learned spells. */
public final class ThornLashEntity extends Entity {
    private static final TrackedData<Integer> CASTER = DataTracker.registerData(ThornLashEntity.class, TrackedDataHandlerRegistry.INTEGER);
    private static final TrackedData<Long> START = DataTracker.registerData(ThornLashEntity.class, TrackedDataHandlerRegistry.LONG);
    private static final TrackedData<Float> STOP = DataTracker.registerData(ThornLashEntity.class, TrackedDataHandlerRegistry.FLOAT);
    private static final TrackedData<Float> HEAL = DataTracker.registerData(ThornLashEntity.class, TrackedDataHandlerRegistry.FLOAT);
    private UUID casterId;

    public ThornLashEntity(EntityType<? extends ThornLashEntity> type, World world) {
        super(type, world); setNoGravity(true); noClip = true;
    }
    public void initialize(PlayerEntity caster) {
        casterId = caster.getUuid();
        dataTracker.set(CASTER, caster.getId());
        dataTracker.set(START, getEntityWorld().getTime());
        Vec3d origin = caster.getEyePos();
        refreshPositionAndAngles(origin.x, origin.y, origin.z, caster.getYaw(), caster.getPitch());
    }
    public int casterEntityId() { return dataTracker.get(CASTER); }
    public float elapsed(float delta) { return getEntityWorld().getTime() - dataTracker.get(START) + delta; }
    public float stopProgress() { return dataTracker.get(STOP); }
    public boolean healed() { return dataTracker.get(HEAL) > 0; }
    public float biteTime() { return Math.min(1, stopProgress()) * ThornLashRules.EXTEND_TICKS; }
    public Vec3d tipPosition(float time) {
        double progress = Math.min(Math.clamp(time / ThornLashRules.EXTEND_TICKS, 0, 1), stopProgress());
        double retract = Math.clamp((time - biteTime() - ThornLashRules.BITE_TICKS) / ThornLashRules.RETRACT_TICKS, 0, 1);
        return getEntityPos().add(ThornLashRules.tip(getYaw(), getPitch(), progress).multiply(1 - retract));
    }
    @Override public void tick() {
        super.tick();
        if (!(getEntityWorld() instanceof ServerWorld world)) return;
        PlayerEntity caster = casterId == null ? null : world.getPlayerByUuid(casterId);
        float time = elapsed(0);
        if (caster == null || !caster.isAlive() || caster.isSpectator()
                || EWAttachments.getAffinity(caster) != WizardAffinity.NATURE
                || !(caster.getMainHandStack().getItem() instanceof AbstractWandItem)
                || caster.getEyePos().squaredDistanceTo(getEntityPos()) > 64
                || time > biteTime() + ThornLashRules.BITE_TICKS + ThornLashRules.RETRACT_TICKS) { discard(); return; }
        if (stopProgress() <= 1 || time > ThornLashRules.EXTEND_TICKS) return;
        // The wider snap still follows the committed centerline and stops at the first obstruction.
        boolean powered = ShardContent.powered(this);
        double width = ThornLashRules.WIDTH * ShardRules.areaScale(powered);
        for (int sample = 1; sample <= 12; sample++) {
            double from = Math.clamp((time - 1 + (sample - 1) / 12.0) / ThornLashRules.EXTEND_TICKS, 0, 1);
            double to = Math.clamp((time - 1 + sample / 12.0) / ThornLashRules.EXTEND_TICKS, 0, 1);
            Vec3d a = getEntityPos().add(ThornLashRules.tip(getYaw(), getPitch(), from));
            Vec3d b = getEntityPos().add(ThornLashRules.tip(getYaw(), getPitch(), to));
            var wall = world.raycast(new RaycastContext(a, b, RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, this));
            double nearest = wall.getType() == HitResult.Type.MISS ? Double.POSITIVE_INFINITY : a.distanceTo(wall.getPos());
            LivingEntity victim = null;
            for (LivingEntity target : world.getEntitiesByClass(LivingEntity.class,
                    new Box(a, b).expand(width),
                    e -> e.isAlive() && !e.isSpectator() && !(e instanceof ArmorStandEntity)
                            && !(e instanceof AwakenedTreeEntity) && !WandAllies.protectedFrom(caster, e))) {
                Box box = target.getBoundingBox().expand(width);
                Vec3d contact = box.contains(a) ? a : box.raycast(a, b).orElse(null);
                if (contact == null || a.distanceTo(contact) >= nearest) continue;
                if (world.raycast(new RaycastContext(getEntityPos(), contact, RaycastContext.ShapeType.COLLIDER,
                        RaycastContext.FluidHandling.NONE, this)).getType() != HitResult.Type.MISS) continue;
                if (powered) {
                    // The enlarged bite may touch a target's expanded box around a corner. Check the body too.
                    var body = target.getBoundingBox();
                    var surface = new Vec3d(Math.clamp(contact.x, body.minX, body.maxX),
                            Math.clamp(contact.y, body.minY, body.maxY), Math.clamp(contact.z, body.minZ, body.maxZ));
                    if (world.raycast(new RaycastContext(getEntityPos(), surface, RaycastContext.ShapeType.COLLIDER,
                            RaycastContext.FluidHandling.NONE, this)).getType() != HitResult.Type.MISS) continue;
                }
                nearest = a.distanceTo(contact); victim = target;
            }
            Vec3d stop = Double.isFinite(nearest) ? a.add(b.subtract(a).normalize().multiply(nearest)) : b;
            FireTricks.intercept(caster, a, stop, width);
            if (Double.isFinite(nearest)) {
                float progress = (float)(from + (to - from) * Math.clamp(nearest / Math.max(1E-8, a.distanceTo(b)), 0, 1));
                dataTracker.set(STOP, progress); // An invulnerable first target also consumes the bite.
                Vec3d contact = getEntityPos().add(ThornLashRules.tip(getYaw(), getPitch(), progress));
                if (victim != null) bite(world, caster, victim, contact);
                world.playSound(null, contact.x, contact.y, contact.z, ModSounds.SPELL_NATURE_THORNBITE_HIT, SoundCategory.PLAYERS, .45f, 1f);
                return;
            }
        }
        if (time >= ThornLashRules.EXTEND_TICKS) dataTracker.set(STOP, 1f);
    }
    private void bite(ServerWorld world, PlayerEntity caster, LivingEntity target, Vec3d contact) {
        float power = ShardContent.power(this);
        var hit = SpellCombat.damageWithResult(target, world, world.getDamageSources().playerAttack(caster),
                ThornLashRules.DAMAGE * power, caster, WizardAffinity.NATURE);
        if (!hit.accepted()) return;
        NatureCombat.directHit(caster, target, hit);
        // In Full Bloom the bite gives back everything it takes, up to a higher cap.
        boolean blooming = com.anton.elementalwands.util.FullBloomManager.blooming(caster);
        float heal = Math.min(power * (blooming ? com.anton.elementalwands.util.FullBloomManager.BITE_HEAL_CAP : ThornLashRules.HEAL_CAP),
                hit.healthLost() * (blooming ? com.anton.elementalwands.util.FullBloomManager.BITE_LIFESTEAL : ThornLashRules.LIFESTEAL));
        float health = caster.getHealth();
        if (heal > 0) SpellCombat.heal(caster, heal, caster, WizardAffinity.NATURE);
        dataTracker.set(HEAL, caster.getHealth() - health);
        BlockNatureEvents.send(world, BlockNatureEvents.BITE, contact, this);
        if (healed()) BlockNatureEvents.send(world, BlockNatureEvents.HEAL, caster.getId(), caster.getEntityPos(), Vec3d.ZERO, 0);
    }
    @Override protected void initDataTracker(DataTracker.Builder builder) {
        builder.add(CASTER, -1); builder.add(START, 0L); builder.add(STOP, 2f); builder.add(HEAL, 0f);
    }
    @Override protected void readCustomData(ReadView view) { discard(); }
    @Override protected void writeCustomData(WriteView view) {}
    @Override public boolean shouldSave() { return false; }
    @Override public boolean isAttackable() { return false; }
    @Override public boolean canBeHitByProjectile() { return false; }
    @Override public boolean damage(ServerWorld world, DamageSource source, float amount) { return false; }
}
