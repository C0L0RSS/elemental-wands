package com.anton.elementalwands.entity.roc;

import com.anton.elementalwands.registry.ModEntities;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.data.*;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.storage.ReadView;
import net.minecraft.storage.WriteView;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.joml.Vector3f;

/** Synchronized encounter presentation. Only StormRocCombat applies damage or movement. */
public final class RocEffectEntity extends Entity {
    /**
     * CHARGE_BOLT is the huge bolt that charges the Roc; STORM_BOLT falls from phase two's storm
     * ceiling and its radius is the bolt's length. STORM draws nothing: it marks phase two's storm at
     * the summit's centre, which every challenger's client tracks wherever the Roc is. SHADOW is the
     * Raptor Strike's shadow on the rock where it will land. LANE is one stretch of the flyby's line,
     * facing the way the Roc flies it: a thin line on the rock, then one bolt from the Roc's bill.
     * AIR_RING is a white ring of air thrown out by a blast or a wingbeat: it grows to its radius
     * around its aim's direction while it travels the aim's length. FEATHER is one feather of a
     * volley: it flies its aim from where the effect stands over its warning, then sticks there.
     */
    public enum Kind { TORNADO, DIVE_MARKER, SCREAM, DISTANT_BOLT, CHARGE_BOLT, STORM_BOLT, STORM, CALL_BOLT, SHADOW, LANE, AIR_RING, FEATHER }

    private static final TrackedData<Integer> KIND = DataTracker.registerData(RocEffectEntity.class, TrackedDataHandlerRegistry.INTEGER);
    private static final TrackedData<Integer> DURATION = DataTracker.registerData(RocEffectEntity.class, TrackedDataHandlerRegistry.INTEGER);
    private static final TrackedData<Integer> WARNING = DataTracker.registerData(RocEffectEntity.class, TrackedDataHandlerRegistry.INTEGER);
    private static final TrackedData<Float> RADIUS = DataTracker.registerData(RocEffectEntity.class, TrackedDataHandlerRegistry.FLOAT);
    private static final TrackedData<Long> START = DataTracker.registerData(RocEffectEntity.class, TrackedDataHandlerRegistry.LONG);
    /** Where it points and how far it goes, exactly: an entity's own angles reach clients in steps of 1.4 degrees. */
    private static final TrackedData<Vector3f> AIM = DataTracker.registerData(RocEffectEntity.class, TrackedDataHandlerRegistry.VECTOR_3F);
    private StormRocEntity owner;

    public RocEffectEntity(EntityType<? extends RocEffectEntity> type, World world) {
        super(type, world);
        setNoGravity(true);
    }

    @Override protected void initDataTracker(DataTracker.Builder builder) {
        builder.add(KIND, 0);
        builder.add(DURATION, 1);
        builder.add(WARNING, 0);
        builder.add(RADIUS, 1f);
        builder.add(START, 0L);
        builder.add(AIM, new Vector3f());
    }

    public static RocEffectEntity spawn(StormRocEntity owner, Kind kind, Vec3d pos, double radius, int warning, int duration) {
        return spawn(owner, kind, pos, radius, warning, duration, Vec3d.ZERO);
    }

    public static RocEffectEntity spawn(StormRocEntity owner, Kind kind, Vec3d pos, double radius, int warning, int duration, Vec3d aim) {
        var e = new RocEffectEntity(ModEntities.ROC_EFFECT, owner.getEntityWorld());
        e.dataTracker.set(AIM, aim.toVector3f());
        e.owner = owner;
        e.setPosition(pos);
        e.dataTracker.set(KIND, kind.ordinal());
        e.dataTracker.set(RADIUS, (float) radius);
        e.dataTracker.set(WARNING, warning);
        e.dataTracker.set(DURATION, duration);
        e.dataTracker.set(START, owner.getEntityWorld().getTime());
        owner.getEntityWorld().spawnEntity(e);
        return e;
    }

    public Kind kind() { return Kind.values()[Math.clamp(dataTracker.get(KIND), 0, Kind.values().length - 1)]; }
    public float radius() { return dataTracker.get(RADIUS); }
    void resize(double radius) { dataTracker.set(RADIUS, (float) radius); }
    public int duration() { return dataTracker.get(DURATION); }
    public int warningTicks() { return dataTracker.get(WARNING); }
    public Vec3d aim() { return new Vec3d(dataTracker.get(AIM)); }
    public float effectTicks(float partial) { return getEntityWorld().getTime() - dataTracker.get(START) + partial; }

    @Override public void tick() {
        super.tick();
        if (getEntityWorld() instanceof ServerWorld && (owner == null || owner.isRemoved() || !owner.isAlive() || effectTicks(0) > duration()))
            discard();
    }

    /** A warning's tiny non-colliding entity box must not hide arena-sized presentation. */
    @Override public boolean shouldRender(double squaredDistance) { return squaredDistance < 256.0 * 256.0; }
    @Override public boolean damage(ServerWorld world, DamageSource source, float amount) { return false; }
    @Override protected void readCustomData(ReadView view) {}
    @Override protected void writeCustomData(WriteView view) {}
}
