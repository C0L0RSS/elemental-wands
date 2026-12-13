package com.anton.elementalwands.entity;

import com.anton.elementalwands.registry.ModEntities;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.PositionInterpolator;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.storage.ReadView;
import net.minecraft.storage.WriteView;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.World;

/** The harmless, folded Déjà Vu trap. Only the server can settle it on dry ground. */
public final class TimeCrystalEntity extends Entity {
    private static final double REACH = 12;
    private final PositionInterpolator interpolator = new PositionInterpolator(this, 1);
    private Vec3d origin;
    private boolean landed;

    public TimeCrystalEntity(EntityType<? extends TimeCrystalEntity> type, World world) {
        super(type, world);
        setNoGravity(true);
    }

    public TimeCrystalEntity(ServerPlayerEntity caster) {
        this(ModEntities.TIME_CRYSTAL, caster.getEntityWorld());
        origin = caster.getEyePos().add(0, -.12, 0);
        setPosition(origin);
        setVelocity(caster.getRotationVec(1).multiply(.78).add(0, .23, 0));
    }

    public boolean landed() { return landed; }
    @Override public PositionInterpolator getInterpolator() { return interpolator; }
    @Override protected void initDataTracker(DataTracker.Builder builder) {}

    @Override public void tick() {
        super.tick();
        if (getEntityWorld().isClient()) { interpolator.tick(); return; }
        if (!(getEntityWorld() instanceof ServerWorld world) || origin == null) { discard(); return; }
        if (landed) return;
        Vec3d from = getEntityPos(), velocity = getVelocity(), to = from.add(velocity);
        // At the end of a long lob, let it drop straight down like a wall contact.
        Vec3d offset = to.subtract(origin);
        if (offset.horizontalLength() > REACH) {
            double scale = REACH / offset.horizontalLength();
            to = new Vec3d(origin.x + offset.x * scale, to.y, origin.z + offset.z * scale);
            velocity = new Vec3d(0, Math.min(0, velocity.y), 0);
        }
        if (!world.isChunkLoaded(BlockPos.ofFloored(to)) || !world.getWorldBorder().contains(to.x, to.z)
                || to.y < world.getBottomY() || to.y > world.getTopYInclusive()) { discard(); return; }
        var hit = world.raycast(new RaycastContext(from, to, RaycastContext.ShapeType.COLLIDER,
                RaycastContext.FluidHandling.ANY, this));
        if (hit.getType() == HitResult.Type.MISS) {
            setPosition(to);
            setVelocity(velocity.add(0, -.06, 0));
        } else if (hit.isInsideBlock() || !world.getFluidState(hit.getBlockPos()).isEmpty()) {
            discard();
        } else if (hit.getSide() == Direction.UP) {
            setPosition(hit.getPos().add(0, .04, 0));
            setVelocity(Vec3d.ZERO);
            landed = true;
        } else {
            setPosition(hit.getPos().add(Vec3d.of(hit.getSide().getVector()).multiply(.13)));
            setVelocity(0, -.16, 0);
        }
        if (Math.abs(getY() - origin.y) > REACH) discard();
    }

    @Override protected void readCustomData(ReadView view) {}
    @Override protected void writeCustomData(WriteView view) {}
    @Override public boolean shouldSave() { return false; }
    @Override public boolean isAttackable() { return false; }
    @Override public boolean canBeHitByProjectile() { return false; }
    @Override public boolean damage(ServerWorld world, DamageSource source, float amount) { return false; }
}
