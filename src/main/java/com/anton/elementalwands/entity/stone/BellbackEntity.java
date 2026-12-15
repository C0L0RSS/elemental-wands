package com.anton.elementalwands.entity.stone;

import com.anton.elementalwands.entity.StoneZombieEntity;
import com.anton.elementalwands.entity.stone.StoneFactionRules.Waker;
import java.util.EnumSet;
import net.minecraft.block.BlockState;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.ai.control.BodyControl;
import net.minecraft.entity.ai.goal.Goal;
import net.minecraft.entity.ai.goal.GoToWalkTargetGoal;
import net.minecraft.entity.ai.goal.LookAroundGoal;
import net.minecraft.entity.ai.goal.LookAtEntityGoal;
import net.minecraft.entity.ai.goal.SwimGoal;
import net.minecraft.entity.ai.goal.WanderAroundFarGoal;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.damage.DamageTypes;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.entity.mob.PathAwareEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.storage.ReadView;
import net.minecraft.storage.WriteView;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animatable.manager.AnimatableManager;
import software.bernie.geckolib.animatable.processing.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/** A church crab that runs over to welcome visitors, unaware of what its bell wakes. */
public class BellbackEntity extends PathAwareEntity implements GeoEntity {
    private static final TrackedData<Byte> STATE = DataTracker.registerData(BellbackEntity.class, TrackedDataHandlerRegistry.BYTE);
    private static final TrackedData<Integer> STATE_ID = DataTracker.registerData(BellbackEntity.class, TrackedDataHandlerRegistry.INTEGER);
    /** Counts rings, so clients can start the air ring when it changes. */
    private static final TrackedData<Integer> RINGS = DataTracker.registerData(BellbackEntity.class, TrackedDataHandlerRegistry.INTEGER);
    public static final byte OPEN = 0, RINGING = 1, TUCKING = 2, TUCKED = 3, EMERGING = 4;
    /** Ticks the client blends into a clip; the ring lands this much later so it sounds on the frame players see. */
    private static final int BLEND = 3;
    /** How long the bell ripple lasts on clients. */
    public static final int RING_VISUAL_TICKS = 12;

    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("animation.bellback.idle");
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("animation.bellback.walk");
    private static final RawAnimation RING = RawAnimation.begin().thenPlay("animation.bellback.ring");
    private static final RawAnimation TUCK = RawAnimation.begin().thenPlayAndHold("animation.bellback.tuck");
    private static final RawAnimation TUCKED_LOOP = RawAnimation.begin().thenLoop("animation.bellback.tucked");
    private static final RawAnimation EMERGE = RawAnimation.begin().thenPlay("animation.bellback.emerge");

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private int stateTicks, seenState = -1;
    // One visit per group. Lingering, walking around the crab or reloading cannot restart the chase.
    private int emptyTicks = StoneFactionRules.EMPTY_TICKS;
    @Nullable private PlayerEntity visitor;
    /** Client only: the local age when the last ring was seen, and the ring count seen. */
    private int ringSeenAge = Integer.MIN_VALUE / 2, ringsSeen = -1;

    public BellbackEntity(EntityType<? extends BellbackEntity> type, World world) {
        super(type, world);
    }

    public static DefaultAttributeContainer.Builder createAttributes() {
        return createMobAttributes()
                .add(EntityAttributes.MAX_HEALTH, 24.0)
                .add(EntityAttributes.MOVEMENT_SPEED, .26)
                .add(EntityAttributes.KNOCKBACK_RESISTANCE, 1);
    }

    @Override
    protected void initGoals() {
        goalSelector.add(0, new SwimGoal(this));
        goalSelector.add(1, new GreetGoal());
        goalSelector.add(2, new GoToWalkTargetGoal(this, 1));
        goalSelector.add(5, new WanderAroundFarGoal(this, .7));
        goalSelector.add(6, new LookAtEntityGoal(this, PlayerEntity.class, 8));
        goalSelector.add(6, new LookAroundGoal(this));
    }

    // Vanilla periodically re-enables movement. Keep sleeping statues and closed shells still.
    @Override
    protected void updateGoalControls() {
        if (state() == OPEN) super.updateGoalControls();
    }

    @Override
    protected void initDataTracker(DataTracker.Builder builder) {
        super.initDataTracker(builder);
        builder.add(STATE, OPEN).add(STATE_ID, 0).add(RINGS, 0);
    }

    /** Sideways: while it walks, its claws face across the way it goes, toward what it looks at. */
    @Override
    protected BodyControl createBodyControl() {
        return new BodyControl(this) {
            @Override
            public void tick() {
                Vec3d v = getVelocity();
                if (state() == OPEN && v.horizontalLengthSquared() > 4e-4) {
                    float heading = (float)Math.toDegrees(Math.atan2(v.z, v.x)) - 90;
                    float a = MathHelper.wrapDegrees(heading + 90), b = MathHelper.wrapDegrees(heading - 90);
                    float look = getHeadYaw();
                    float want = Math.abs(MathHelper.wrapDegrees(a - look)) <= Math.abs(MathHelper.wrapDegrees(b - look)) ? a : b;
                    setBodyYaw(MathHelper.stepUnwrappedAngleTowards(getBodyYaw(), want, 25));
                    return;
                }
                super.tick();
            }
        };
    }

    // ── State ───────────────────────────────────────────────────────────────

    public byte state() { return dataTracker.get(STATE); }

    private void setState(byte state, int ticks) {
        dataTracker.set(STATE, state);
        dataTracker.set(STATE_ID, dataTracker.get(STATE_ID) + 1);
        stateTicks = ticks;
        for (Goal.Control control : EnumSet.of(Goal.Control.MOVE, Goal.Control.LOOK, Goal.Control.JUMP)) {
            if (state == OPEN) goalSelector.enableControl(control);
            else goalSelector.disableControl(control);
        }
        if (state != OPEN) getNavigation().stop();
    }

    private double fromHome(PlayerEntity player) {
        return player.squaredDistanceTo(Vec3d.ofBottomCenter(getPositionTarget()));
    }

    private boolean visiting(PlayerEntity player) {
        return player.isAlive() && !player.isSpectator() && player.getEntityWorld() == getEntityWorld();
    }

    @Override
    public void tick() {
        if (!getEntityWorld().isClient() && !hasPositionTarget()) setPositionTarget(getBlockPos(), 4);
        super.tick();
        if (!(getEntityWorld() instanceof ServerWorld world)) {
            int rings = dataTracker.get(RINGS);
            if (ringsSeen >= 0 && rings != ringsSeen) ringSeenAge = age;
            ringsSeen = rings;
            return;
        }
        if (emptyTicks < StoneFactionRules.EMPTY_TICKS && age % 10 == 0) {
            int r = StoneFactionRules.VISIT_RESET_RADIUS;
            boolean busy = world.getPlayers().stream().anyMatch(p -> visiting(p) && fromHome(p) <= r * r);
            emptyTicks = busy ? 0 : emptyTicks + 10;
        }
        if (state() == OPEN) return;
        if (state() == RINGING && stateTicks == StoneFactionClips.BELLBACK_RING - StoneFactionClips.BELLBACK_RING_HIT + 1) {
            ring(world, visitor);
            visitor = null;
        }
        if (--stateTicks > 0) return;
        switch (state()) {
            case TUCKING -> setState(TUCKED, StoneFactionRules.TUCKED_FOR);
            case TUCKED -> setState(EMERGING, StoneFactionClips.BELLBACK_EMERGE);
            case EMERGING, RINGING -> setState(OPEN, 0);
        }
    }

    /** Client only. The ripples start on the server's actual chime, including a tapped shell. */
    public float ringProgress(float delta) {
        float t = (age + delta - ringSeenAge) / RING_VISUAL_TICKS;
        return t >= 0 && t <= 1 ? t : -1;
    }

    private void ring(ServerWorld world, @Nullable PlayerEntity player) {
        dataTracker.set(RINGS, dataTracker.get(RINGS) + 1);
        Vec3d centre = getEntityPos().add(0, .6, 0);
        world.playSound(null, getX(), centre.y, getZ(), SoundEvents.BLOCK_BELL_USE, SoundCategory.NEUTRAL, 1.5f, 1.18f);
        world.playSound(null, getX(), centre.y, getZ(), SoundEvents.BLOCK_BELL_RESONATE, SoundCategory.NEUTRAL, .6f, 1.35f);
        StoneZombieEntity.wakeNear(world, centre, Waker.RING, player);
    }

    @Override
    public boolean damage(ServerWorld world, DamageSource source, float amount) {
        // Keep administrator removal and void cleanup available. Ordinary damage never reaches the crab.
        if (source.isOf(DamageTypes.GENERIC_KILL) || source.isOf(DamageTypes.OUT_OF_WORLD)) {
            return super.damage(world, source, amount);
        }
        if (source.getAttacker() instanceof PlayerEntity player && amount > 0 && isAlive()) {
            visitor = null;
            emptyTicks = 0;
            ring(world, player);
            if (state() != TUCKING && state() != TUCKED) setState(TUCKING, StoneFactionClips.BELLBACK_TUCK);
        }
        return false;
    }

    @Override public boolean isPushable() { return state() == OPEN && super.isPushable(); }
    @Override public boolean canBreatheInWater() { return true; }
    @Override protected void playStepSound(BlockPos pos, BlockState state) { playSound(SoundEvents.ENTITY_SPIDER_STEP, .25f, 1.6f); }

    @Override
    protected void writeCustomData(WriteView view) {
        super.writeCustomData(view);
        if (hasPositionTarget()) view.putLong("BellHome", getPositionTarget().asLong());
        view.putInt("BellEmptyTicks", emptyTicks);
    }

    @Override
    protected void readCustomData(ReadView view) {
        super.readCustomData(view);
        view.getOptionalLong("BellHome").ifPresent(pos -> setPositionTarget(BlockPos.fromLong(pos), 4));
        emptyTicks = view.getInt("BellEmptyTicks", StoneFactionRules.EMPTY_TICKS);
        visitor = null;
        setState(OPEN, 0);
    }

    // ── GeckoLib ────────────────────────────────────────────────────────────

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<BellbackEntity>("body", BLEND, test -> {
            int id = dataTracker.get(STATE_ID);
            byte state = state();
            if (id != seenState) {
                seenState = id;
                if (state != OPEN) test.controller().forceAnimationReset();
            }
            return switch (state) {
                case RINGING -> test.setAndContinue(RING);
                case TUCKING -> test.setAndContinue(TUCK);
                case TUCKED -> test.setAndContinue(TUCKED_LOOP);
                case EMERGING -> test.setAndContinue(EMERGE);
                default -> test.setAndContinue(test.isMoving() ? WALK : IDLE);
            };
        }));
    }

    @Override public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }

    /** A brief hello without an attack target. Once close, finish the chime in place. */
    private final class GreetGoal extends Goal {
        private int started;

        GreetGoal() { setControls(EnumSet.of(Control.MOVE, Control.LOOK)); }

        private boolean inRange(PlayerEntity player, int elapsed) {
            return visiting(player) && StoneFactionRules.mayApproach(
                    squaredDistanceTo(Vec3d.ofBottomCenter(getPositionTarget())), fromHome(player), elapsed)
                    && getVisibilityCache().canSee(player);
        }

        @Override
        public boolean canStart() {
            if (state() != OPEN || emptyTicks < StoneFactionRules.EMPTY_TICKS) return false;
            visitor = getEntityWorld().getClosestPlayer(getX(), getY(), getZ(), StoneFactionRules.HOME_RADIUS,
                    e -> e instanceof PlayerEntity player && inRange(player, 0));
            return visitor != null;
        }

        @Override public boolean shouldContinue() {
            return state() == OPEN && visitor != null && inRange(visitor, age - started);
        }

        @Override public boolean shouldRunEveryTick() { return true; }

        @Override
        public void start() {
            emptyTicks = 0;
            started = age;
            getNavigation().stop();
        }

        @Override
        public void stop() {
            if (state() != RINGING) visitor = null;
            getNavigation().stop();
        }

        @Override
        public void tick() {
            if (!shouldContinue()) return;
            getLookControl().lookAt(visitor, 30, 30);
            if (distanceTo(visitor) <= StoneFactionRules.GREET_DISTANCE) {
                float yaw = (float)Math.toDegrees(Math.atan2(visitor.getZ() - getZ(), visitor.getX() - getX())) - 90;
                setYaw(yaw);
                setBodyYaw(yaw);
                setHeadYaw(yaw);
                setState(RINGING, StoneFactionClips.BELLBACK_RING + BLEND);
            } else if ((age - started) % 6 == 0) {
                getNavigation().startMovingTo(visitor, 1.25);
            }
        }
    }
}
