package com.anton.elementalwands.entity;

import com.anton.elementalwands.entity.stone.StoneFactionClips;
import com.anton.elementalwands.entity.stone.StoneFactionQuiet;
import com.anton.elementalwands.entity.stone.StoneFactionRules;
import com.anton.elementalwands.entity.stone.StoneFactionRules.Waker;
import java.util.EnumSet;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.EntityData;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.ai.goal.ActiveTargetGoal;
import net.minecraft.entity.ai.goal.Goal;
import net.minecraft.entity.ai.goal.LookAroundGoal;
import net.minecraft.entity.ai.goal.LookAtEntityGoal;
import net.minecraft.entity.ai.goal.RevengeGoal;
import net.minecraft.entity.ai.goal.SwimGoal;
import net.minecraft.entity.ai.goal.WanderAroundFarGoal;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.storage.ReadView;
import net.minecraft.storage.WriteView;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.LocalDifficulty;
import net.minecraft.world.ServerWorldAccess;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animatable.manager.AnimatableManager;
import software.bernie.geckolib.animatable.processing.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * The petrified congregation (entity id {@code stone_zombie}, kept so saved worlds load): a
 * parishioner turned to church stone, standing or kneeling utterly still in prayer until a
 * Bellback's ring, a placed bell or a blow wakes it. Its weathered shell cracks away as it
 * rises; awake it is slow and heavy and has one blow, clasped hands brought down like a hammer.
 * It breaks no blocks. With nothing left to fight it turns back to stone, and round a church
 * whose Guardian is beaten it is at peace: it never wakes and kneels if it was awake.
 */
public class StoneZombieEntity extends HostileEntity implements GeoEntity {
    private static final TrackedData<Byte> MODE = DataTracker.registerData(StoneZombieEntity.class, TrackedDataHandlerRegistry.BYTE);
    private static final TrackedData<Byte> POSE = DataTracker.registerData(StoneZombieEntity.class, TrackedDataHandlerRegistry.BYTE);
    private static final TrackedData<Integer> MODE_ID = DataTracker.registerData(StoneZombieEntity.class, TrackedDataHandlerRegistry.INTEGER);
    public static final byte STATUE = 0, WAKING = 1, AWAKE = 2, STRIKING = 3;
    /** Ticks the client blends into a clip; the blow lands this much later so it lands on the frame players see. */
    private static final int BLEND = 4;

    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("animation.stone_zombie.idle");
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("animation.stone_zombie.walk");
    private static final RawAnimation ATTACK = RawAnimation.begin().thenPlay("animation.stone_zombie.attack");
    private static final RawAnimation[] STATUES = new RawAnimation[StoneFactionClips.CONGREGANT_POSES];
    private static final RawAnimation[] WAKES = new RawAnimation[StoneFactionClips.CONGREGANT_POSES];
    static {
        for (int i = 0; i < STATUES.length; i++) {
            STATUES[i] = RawAnimation.begin().thenPlayAndHold("animation.stone_zombie.statue_" + i);
            WAKES[i] = RawAnimation.begin().thenPlayAndHold("animation.stone_zombie.wake_" + i);
        }
    }

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private int modeTicks, aloneTicks, quietCheck, seenMode = -1;
    private float statueYaw;
    @Nullable private LivingEntity wakeTarget;

    public StoneZombieEntity(EntityType<? extends StoneZombieEntity> type, World world) {
        super(type, world);
        experiencePoints = 8;
    }

    public static DefaultAttributeContainer.Builder createAttributes() {
        return HostileEntity.createHostileAttributes()
                .add(EntityAttributes.MAX_HEALTH, 30.0)
                .add(EntityAttributes.ATTACK_DAMAGE, StoneFactionRules.CONGREGANT_DAMAGE)
                .add(EntityAttributes.MOVEMENT_SPEED, 0.18)
                .add(EntityAttributes.ARMOR, 4.0)
                .add(EntityAttributes.FOLLOW_RANGE, 24.0)
                .add(EntityAttributes.KNOCKBACK_RESISTANCE, 0.8)
                .add(EntityAttributes.FALL_DAMAGE_MULTIPLIER, 0.0);
    }

    @Override
    protected void initGoals() {
        goalSelector.add(0, new SwimGoal(this));
        goalSelector.add(2, new BlowGoal());
        goalSelector.add(6, new WanderAroundFarGoal(this, .7));
        goalSelector.add(7, new LookAtEntityGoal(this, PlayerEntity.class, 8));
        goalSelector.add(7, new LookAroundGoal(this));
        targetSelector.add(1, new RevengeGoal(this));
        targetSelector.add(2, new ActiveTargetGoal<>(this, PlayerEntity.class, true));
    }

    // Vanilla periodically re-enables movement. Keep sleeping statues and closed shells still.
    @Override
    protected void updateGoalControls() {
        if (mode() == AWAKE || mode() == STRIKING) super.updateGoalControls();
    }

    @Override
    protected void initDataTracker(DataTracker.Builder builder) {
        super.initDataTracker(builder);
        // A body from a save without these keys (the old stone zombie) loads awake.
        builder.add(MODE, AWAKE).add(POSE, (byte)0).add(MODE_ID, 0);
    }

    @Override
    public EntityData initialize(ServerWorldAccess world, LocalDifficulty difficulty, SpawnReason reason, @Nullable EntityData data) {
        EntityData result = super.initialize(world, difficulty, reason, data);
        becomeStatue((byte)getRandom().nextInt(StoneFactionClips.CONGREGANT_POSES), getRandom().nextFloat() * 360);
        return result;
    }

    // ── Modes ───────────────────────────────────────────────────────────────

    public byte mode() { return dataTracker.get(MODE); }
    public boolean isStatue() { return mode() == STATUE; }
    public int statuePose() { return Math.floorMod(dataTracker.get(POSE), StoneFactionClips.CONGREGANT_POSES); }

    private void setMode(byte mode, int ticks) {
        dataTracker.set(MODE, mode);
        dataTracker.set(MODE_ID, dataTracker.get(MODE_ID) + 1);
        modeTicks = ticks;
        boolean still = mode == STATUE || mode == WAKING;
        for (Goal.Control control : Goal.Control.values()) {
            if (still) { goalSelector.disableControl(control); targetSelector.disableControl(control); }
            else { goalSelector.enableControl(control); targetSelector.enableControl(control); }
        }
        if (still) { getNavigation().stop(); setTarget(null); setAttacking(false); }
    }

    private void becomeStatue(byte pose, float yaw) {
        dataTracker.set(POSE, pose);
        statueYaw = MathHelper.wrapDegrees(yaw);
        lockYaw();
        aloneTicks = 0;
        setMode(STATUE, 0);
    }

    private void lockYaw() {
        setYaw(statueYaw); setBodyYaw(statueYaw); setHeadYaw(statueYaw); setPitch(0);
        lastYaw = statueYaw; lastBodyYaw = statueYaw; lastHeadYaw = statueYaw;
    }

    /** Wakes this statue, if it may; `target` (or the nearest player it can see) becomes its quarry. */
    public boolean wake(Waker waker, @Nullable LivingEntity target) {
        if (!(getEntityWorld() instanceof ServerWorld world)) return false;
        if (!StoneFactionRules.wakes(isStatue(), StoneFactionQuiet.released(world, getBlockPos()), waker)) return false;
        wakeTarget = target;
        setMode(WAKING, StoneFactionClips.CONGREGANT_WAKE);
        world.playSound(null, getX(), getY(), getZ(), SoundEvents.BLOCK_DEEPSLATE_BREAK, SoundCategory.HOSTILE, 1.4f, .55f);
        return true;
    }

    /** Wakes every statue within earshot of a sound at `centre`. */
    public static int wakeNear(ServerWorld world, Vec3d centre, Waker waker, @Nullable LivingEntity target) {
        double r = waker.reach;
        Box box = new Box(centre, centre).expand(r, StoneFactionRules.WAKE_HEIGHT, r);
        int woken = 0;
        for (StoneZombieEntity statue : world.getEntitiesByClass(StoneZombieEntity.class, box, StoneZombieEntity::isStatue)) {
            if (!StoneFactionRules.inEarshot(waker, statue.getX() - centre.x, statue.getY() - centre.y, statue.getZ() - centre.z)) continue;
            if (statue.wake(waker, target)) woken++;
        }
        return woken;
    }

    @Override
    public void tick() {
        super.tick();
        if (!(getEntityWorld() instanceof ServerWorld world)) return;
        // Dormant statues only need the restoration check in wake(). Movement and targeting
        // were already stopped by setMode. Leave the normal Minecraft despawn cycle intact.
        if (isStatue()) {
            lockYaw();
            return;
        }
        if (--quietCheck <= 0) {
            quietCheck = 40 + (getId() & 15);
            if (StoneFactionQuiet.released(world, getBlockPos())) {
                wakeTarget = null;
                becomeStatue((byte)0, getYaw());
                return;
            }
        }
        switch (mode()) {
            case WAKING -> {
                lockYaw();
                wakingEffects(world, StoneFactionClips.CONGREGANT_WAKE - modeTicks);
                if (--modeTicks <= 0) finishWaking(world);
            }
            default -> {
                if (getTarget() != null && !validQuarry(getTarget())) setTarget(null);
                if (getTarget() == null) aloneTicks++;
                else aloneTicks = 0;
                if (mode() == AWAKE && aloneTicks >= StoneFactionRules.SETTLE_AFTER) {
                    becomeStatue((byte)getRandom().nextInt(StoneFactionClips.CONGREGANT_POSES), getYaw());
                    world.playSound(null, getX(), getY(), getZ(), SoundEvents.BLOCK_STONE_PLACE, SoundCategory.HOSTILE, 1f, .5f);
                }
            }
        }
    }

    private void finishWaking(ServerWorld world) {
        setMode(AWAKE, 0);
        aloneTicks = 0;
        LivingEntity target = wakeTarget;
        wakeTarget = null;
        if (target == null || !validQuarry(target)) {
            target = world.getClosestPlayer(getX(), getY(), getZ(), getAttributeValue(EntityAttributes.FOLLOW_RANGE),
                    p -> p instanceof PlayerEntity player && validQuarry(player));
        }
        if (target != null) setTarget(target);
    }

    private boolean validQuarry(LivingEntity target) {
        return target.isAlive() && target.getEntityWorld() == getEntityWorld() && canTarget(target)
                && (!(target instanceof PlayerEntity player) || (!player.isCreative() && !player.isSpectator()))
                && distanceTo(target) <= getAttributeValue(EntityAttributes.FOLLOW_RANGE);
    }

    /** Stone cracking away while it rises: grinding, chips and dust, timed to the crust in the clip. */
    private void wakingEffects(ServerWorld world, int tick) {
        BlockState stone = tick % 2 == 0 ? Blocks.STONE.getDefaultState() : Blocks.MOSSY_COBBLESTONE.getDefaultState();
        if (tick >= 6 && tick <= 18 && tick % 3 == 0) {
            world.playSound(null, getX(), getY(), getZ(), SoundEvents.BLOCK_STONE_BREAK, SoundCategory.HOSTILE, 1f, .7f + getRandom().nextFloat() * .3f);
            world.spawnParticles(new BlockStateParticleEffect(ParticleTypes.BLOCK, stone), getX(), getY() + 1.3, getZ(), 14, .35, .6, .35, .08);
        }
        if (tick == 1) world.spawnParticles(ParticleTypes.DUST_PLUME, getX(), getY() + 1, getZ(), 8, .3, .5, .3, .02);
        if (tick == 20) world.playSound(null, getX(), getY(), getZ(), SoundEvents.BLOCK_GRINDSTONE_USE, SoundCategory.HOSTILE, .8f, .5f);
    }

    // ── Being struck ────────────────────────────────────────────────────────

    @Override
    public boolean damage(ServerWorld world, DamageSource source, float amount) {
        boolean hurt = super.damage(world, source, amount);
        if (hurt && isAlive() && isStatue() && source.getAttacker() instanceof LivingEntity attacker) wake(Waker.STRUCK, attacker);
        return hurt;
    }

    @Override
    public boolean canTarget(LivingEntity target) {
        return mode() != STATUE && mode() != WAKING && super.canTarget(target);
    }

    @Override
    public void takeKnockback(double strength, double x, double z) {
        if (mode() == AWAKE || mode() == STRIKING) super.takeKnockback(strength, x, z);
    }

    @Override public boolean isPushable() { return !isStatue() && mode() != WAKING && super.isPushable(); }
    @Override public boolean canBreatheInWater() { return true; }
    @Override protected @Nullable SoundEvent getAmbientSound() { return null; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.BLOCK_STONE_HIT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.BLOCK_STONE_BREAK; }
    @Override protected void playStepSound(BlockPos pos, BlockState state) { playSound(SoundEvents.BLOCK_STONE_STEP, .6f, .6f); }

    // ── Saving ──────────────────────────────────────────────────────────────

    @Override
    protected void writeCustomData(WriteView view) {
        super.writeCustomData(view);
        view.putBoolean("Statue", isStatue());
        view.putByte("StatuePose", dataTracker.get(POSE));
        view.putFloat("StatueYaw", statueYaw);
    }

    @Override
    protected void readCustomData(ReadView view) {
        super.readCustomData(view);
        byte pose = view.getByte("StatuePose", (byte)0);
        float yaw = view.getFloat("StatueYaw", getYaw());
        // A body saved mid-wake or mid-blow comes back awake; old stone zombies have no key and stay awake.
        if (view.getBoolean("Statue", false)) becomeStatue(pose, yaw);
        else { dataTracker.set(POSE, pose); setMode(AWAKE, 0); }
    }

    // ── GeckoLib ────────────────────────────────────────────────────────────

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<StoneZombieEntity>("body", BLEND, test -> {
            byte mode = mode();
            int id = dataTracker.get(MODE_ID);
            boolean fresh = id != seenMode;
            seenMode = id;
            // Turning back to stone blends slowly, so the shell seems to grow back over it.
            test.controller().transitionLength(mode == STATUE ? 14 : BLEND);
            if (fresh && mode != AWAKE) test.controller().forceAnimationReset();
            return switch (mode) {
                case STATUE -> test.setAndContinue(STATUES[statuePose()]);
                case WAKING -> test.setAndContinue(WAKES[statuePose()]);
                case STRIKING -> test.setAndContinue(ATTACK);
                default -> test.setAndContinue(test.isMoving() ? WALK : IDLE);
            };
        }));
    }

    @Override public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }

    // ── The blow ────────────────────────────────────────────────────────────

    /** Walks up, plants, hauls its clasped hands overhead, and brings them down on the clip's hit frame. */
    private final class BlowGoal extends Goal {
        private int tick = -1, repath, readyAge;

        BlowGoal() { setControls(EnumSet.of(Control.MOVE, Control.LOOK)); }

        private boolean valid(LivingEntity target) { return target != null && target.isAlive() && canTarget(target); }
        private double gap(LivingEntity target) {
            return Math.max(0, Math.hypot(target.getX() - getX(), target.getZ() - getZ()) - (getWidth() + target.getWidth()) / 2);
        }

        @Override public boolean canStart() { return mode() == AWAKE && valid(getTarget()); }
        @Override public boolean shouldContinue() { return mode() == STRIKING || (mode() == AWAKE && valid(getTarget())); }
        @Override public boolean shouldRunEveryTick() { return true; }
        @Override public void start() { tick = -1; repath = 0; setAttacking(true); }

        @Override
        public void stop() {
            if (tick >= 0 && mode() == STRIKING) setMode(AWAKE, 0);
            tick = -1;
            setAttacking(false);
            getNavigation().stop();
        }

        @Override
        public void tick() {
            if (!(getEntityWorld() instanceof ServerWorld world) || isStatue()) return;
            LivingEntity target = getTarget();
            if (tick >= 0) {
                int clip = ++tick - BLEND;
                // It can still turn a little while hauling its hands up, not once they start down.
                if (valid(target) && clip < StoneFactionClips.CONGREGANT_ATTACK_HIT - 4) face(target, 6);
                if (clip == StoneFactionClips.CONGREGANT_ATTACK_HIT) strike(world);
                if (clip >= StoneFactionClips.CONGREGANT_ATTACK) {
                    tick = -1;
                    readyAge = age + 20;
                    if (mode() == STRIKING) setMode(AWAKE, 0);
                }
                return;
            }
            if (!valid(target)) return;
            getLookControl().lookAt(target, 30, 30);
            if (age >= readyAge && gap(target) <= StoneFactionRules.CONGREGANT_BEGIN && getVisibilityCache().canSee(target)) {
                getNavigation().stop();
                tick = 0;
                setMode(STRIKING, 0);
                world.playSound(null, getX(), getY(), getZ(), SoundEvents.BLOCK_GRINDSTONE_USE, SoundCategory.HOSTILE, .9f, .45f);
                return;
            }
            if (--repath <= 0 || getNavigation().isIdle()) {
                repath = 6 + getRandom().nextInt(6);
                getNavigation().startMovingTo(target, 1.0);
            }
        }

        private void face(LivingEntity target, float maxTurn) {
            float want = (float)Math.toDegrees(Math.atan2(target.getZ() - getZ(), target.getX() - getX())) - 90;
            float yaw = MathHelper.stepUnwrappedAngleTowards(getYaw(), want, maxTurn);
            setYaw(yaw); setBodyYaw(yaw); setHeadYaw(yaw);
        }

        private void strike(ServerWorld world) {
            world.playSound(null, getX(), getY(), getZ(), SoundEvents.ENTITY_IRON_GOLEM_ATTACK, SoundCategory.HOSTILE, 1.2f, .6f);
            world.playSound(null, getX(), getY(), getZ(), SoundEvents.BLOCK_STONE_BREAK, SoundCategory.HOSTILE, 1f, .6f);
            double yaw = Math.toRadians(getYaw());
            Vec3d front = new Vec3d(getX() - Math.sin(yaw) * 1.2, getY(), getZ() + Math.cos(yaw) * 1.2);
            BlockState ground = world.getBlockState(BlockPos.ofFloored(front.x, front.y - .5, front.z));
            if (!ground.isAir()) world.spawnParticles(new BlockStateParticleEffect(ParticleTypes.BLOCK, ground), front.x, front.y + .1, front.z, 18, .5, .05, .5, .1);
            Box reach = getBoundingBox().expand(StoneFactionRules.CONGREGANT_REACH, 1, StoneFactionRules.CONGREGANT_REACH);
            for (LivingEntity victim : world.getEntitiesByClass(LivingEntity.class, reach, e -> hittable(e))) {
                double dx = victim.getX() - getX(), dz = victim.getZ() - getZ();
                if (!StoneFactionRules.inBlow(getYaw(), dx, dz, gap(victim)) || !canSee(victim)) continue;
                if (victim.damage(world, getDamageSources().mobAttack(StoneZombieEntity.this), (float)getAttributeValue(EntityAttributes.ATTACK_DAMAGE))) {
                    double len = Math.max(1e-3, Math.hypot(dx, dz));
                    victim.takeKnockback(.6, -dx / len, -dz / len);
                }
            }
        }

        private boolean hittable(LivingEntity entity) {
            if (entity == StoneZombieEntity.this || !entity.isAlive() || entity instanceof StoneZombieEntity || isTeammate(entity)) return false;
            if (entity instanceof PlayerEntity player) return !player.isCreative() && !player.isSpectator();
            return entity == getTarget();
        }
    }
}
