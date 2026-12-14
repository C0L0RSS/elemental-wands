package com.anton.elementalwands.entity.undead;

import com.anton.elementalwands.registry.ModEntities;
import com.anton.elementalwands.world.FactionGroundRules;
import java.util.EnumSet;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityData;
import net.minecraft.entity.EntityDimensions;
import net.minecraft.entity.EntityPose;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.ai.goal.ActiveTargetGoal;
import net.minecraft.entity.ai.goal.Goal;
import net.minecraft.entity.ai.goal.LookAroundGoal;
import net.minecraft.entity.ai.goal.LookAtEntityGoal;
import net.minecraft.entity.ai.goal.RevengeGoal;
import net.minecraft.entity.ai.goal.SwimGoal;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.storage.ReadView;
import net.minecraft.storage.WriteView;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.hit.HitResult;
import net.minecraft.world.GameRules;
import net.minecraft.world.LightType;
import net.minecraft.world.LocalDifficulty;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.ServerWorldAccess;
import net.minecraft.world.World;
import software.bernie.geckolib.animatable.manager.AnimatableManager;
import software.bernie.geckolib.animation.RawAnimation;

/**
 * The Mourner: a Hollow undead that kneels at a grave with a flower. It sees only in front of it; when it sees a
 * player (or is hurt) it rises and howls, and if the howl's windup finishes a horde of Hollow undead claws out of
 * the ground around it. Once the howl starts, only killing the Mourner before release prevents the summons.
 * Afterwards it shoves at whoever is near it, and once nobody is left it walks back to its grave and kneels again.
 * Its rules are in {@link MournerRules}; where it kneels is decided when it spawns ({@link #settle}).
 */
public class MournerEntity extends HollowUndeadEntity {
    private static final TrackedData<Byte> MOOD = DataTracker.registerData(MournerEntity.class, TrackedDataHandlerRegistry.BYTE);
    private static final TrackedData<Integer> MOOD_ID = DataTracker.registerData(MournerEntity.class, TrackedDataHandlerRegistry.INTEGER);
    static final byte KNEEL = 0, NOTICE = 1, HOWL = 2, FIGHT = 4, KNEEL_DOWN = 5;
    private static final EntityDimensions KNEELING = EntityDimensions.changing(.8f, 1.25f).withEyeHeight(1.0f);
    /** Grave markers in a Hollow graveyard: the stone a Mourner kneels before. */
    private static final Block[] MARKERS = {Blocks.MOSSY_COBBLESTONE_WALL, Blocks.COBBLED_DEEPSLATE, Blocks.CHISELED_STONE_BRICKS, Blocks.POLISHED_ANDESITE};
    /** How far from where it spawned it looks for a grave to kneel at (blocks). */
    private static final int GRAVE_SEARCH = 6;
    /** Ticks with nobody to fight before it walks home, and how long it tries before kneeling where it is. */
    private static final int QUIET_BEFORE_RETURN = 40, RETURN_PATIENCE = 400;
    /** Shove: reach to start it, palm reach on the hit frame, and how hard it throws (vanilla knockback units). */
    private static final double SHOVE_START = 1.2, SHOVE_REACH = 1.0, SHOVE_THROW = 1.3;

    private final RawAnimation kneel = loop("kneel"), idleClip = loop("idle"), walkClip = loop("walk"),
            notice = hold("notice"), howl = hold("howl"), kneelDown = hold("kneel_down"),
            attackClip = RawAnimation.begin().thenPlay("animation.mourner.attack"), death = hold("death"), kneelDeath = hold("kneel_death");
    private int moodTicks, seenMood = -1, quietTicks, returning;
    private boolean wasStriking;
    private BlockPos home;
    private float homeYaw;
    private long howlReadyAt;

    public MournerEntity(EntityType<? extends MournerEntity> type, World world) {
        super(type, world, "mourner");
    }

    private static RawAnimation loop(String clip) { return RawAnimation.begin().thenLoop("animation.mourner." + clip); }
    private static RawAnimation hold(String clip) { return RawAnimation.begin().thenPlayAndHold("animation.mourner." + clip); }

    public static DefaultAttributeContainer.Builder createAttributes() {
        return HostileEntity.createHostileAttributes()
                .add(EntityAttributes.MAX_HEALTH, 24)
                .add(EntityAttributes.ATTACK_DAMAGE, 3)
                .add(EntityAttributes.MOVEMENT_SPEED, .2)
                .add(EntityAttributes.FOLLOW_RANGE, 24);
    }

    // ── State ───────────────────────────────────────────────────────────────

    @Override
    protected void initDataTracker(DataTracker.Builder builder) {
        super.initDataTracker(builder);
        builder.add(MOOD, KNEEL).add(MOOD_ID, 0);
    }

    byte mood() { return dataTracker.get(MOOD); }

    /** Kneeling at its grave (or sinking onto its knees there). */
    public boolean kneeling() { byte mood = mood(); return mood == KNEEL || mood == KNEEL_DOWN; }

    private void setMood(byte mood) {
        dataTracker.set(MOOD, mood);
        dataTracker.set(MOOD_ID, dataTracker.get(MOOD_ID) + 1);
        moodTicks = 0;
    }

    @Override
    public void onTrackedDataSet(TrackedData<?> data) {
        super.onTrackedDataSet(data);
        if (MOOD.equals(data)) calculateDimensions();
    }

    @Override
    protected EntityDimensions getBaseDimensions(EntityPose pose) {
        return kneeling() ? KNEELING : super.getBaseDimensions(pose);
    }

    /** Mourners do not claw out of the ground; they are already kneeling at it. */
    @Override public void startRise() {}

    @Override protected int riseTicks() { return 0; }
    @Override protected int deathTicks() { return kneeling() ? MournerClips.KNEEL_DEATH : MournerClips.DEATH; }
    @Override protected double stride() { return MournerClips.STRIDE; }

    @Override
    public EntityData initialize(ServerWorldAccess world, LocalDifficulty difficulty, SpawnReason reason, EntityData data) {
        EntityData result = super.initialize(world, difficulty, reason, data);
        settle(world);
        return result;
    }

    /** Kneels at a free grave nearby, facing its marker, or else where it stands, facing the way it was turned. */
    private void settle(ServerWorldAccess world) {
        BlockPos at = getBlockPos(), best = null;
        Direction facing = null;
        double bestDistance = Double.MAX_VALUE;
        for (BlockPos marker : BlockPos.iterate(at.add(-GRAVE_SEARCH, -2, -GRAVE_SEARCH), at.add(GRAVE_SEARCH, 2, GRAVE_SEARCH))) {
            if (!isMarker(world.getBlockState(marker)) || !free(world, marker.up(), true)) continue;
            for (Direction side : Direction.Type.HORIZONTAL) {
                BlockPos cell = marker.offset(side, 2);
                if (!free(world, cell, false) || !free(world, cell.up(), false) || !free(world, marker.offset(side), false)) continue;
                if (!world.getBlockState(cell.down()).isSideSolidFullSquare(world, cell.down(), Direction.UP)) continue;
                double distance = cell.getSquaredDistance(at);
                if (distance >= bestDistance || taken(world, cell)) continue;
                best = cell.toImmutable(); facing = side.getOpposite(); bestDistance = distance;
            }
        }
        if (best != null) {
            refreshPositionAndAngles(best.getX() + .5, best.getY(), best.getZ() + .5, facing.getPositiveHorizontalDegrees(), 0);
            home = best;
        } else {
            home = at.toImmutable();
        }
        homeYaw = getYaw();
        setBodyYaw(homeYaw); setHeadYaw(homeYaw);
    }

    private static boolean isMarker(BlockState state) {
        for (Block block : MARKERS) if (state.isOf(block)) return true;
        return false;
    }

    /** Open to stand in; above a marker, its slab cap also counts as open. */
    private static boolean free(ServerWorldAccess world, BlockPos pos, boolean capOk) {
        BlockState state = world.getBlockState(pos);
        if (capOk && (state.isOf(Blocks.DEEPSLATE_TILE_SLAB) || state.isOf(Blocks.POLISHED_ANDESITE_SLAB))) return true;
        return state.getCollisionShape(world, pos).isEmpty() && state.getFluidState().isEmpty();
    }

    private boolean taken(ServerWorldAccess world, BlockPos cell) {
        return !world.getEntitiesByClass(MournerEntity.class, new net.minecraft.util.math.Box(cell).expand(1),
                other -> other != this && cell.equals(other.home)).isEmpty();
    }

    // ── Goals ───────────────────────────────────────────────────────────────

    @Override
    protected void initGoals() {
        goalSelector.add(0, new SwimGoal(this));
        goalSelector.add(1, new MournGoal());
        goalSelector.add(2, strikeGoal());
        goalSelector.add(3, new ReturnGoal());
        goalSelector.add(6, new LookAtEntityGoal(this, PlayerEntity.class, 8));
        goalSelector.add(7, new LookAroundGoal(this));
        targetSelector.add(1, new RevengeGoal(this));
        targetSelector.add(2, new ActiveTargetGoal<>(this, PlayerEntity.class, 10, true, false, (target, world) -> mood() == FIGHT));
    }

    @Override
    protected StrikeGoal strikeGoal() { return new StrikeGoal(1, MournerClips.ATTACK_HIT, MournerClips.ATTACK, 30); }

    @Override
    public void tick() {
        super.tick();
        if (!(getEntityWorld() instanceof ServerWorld)) return;
        if (home == null) { home = getBlockPos(); homeYaw = getYaw(); }
        quietTicks = mood() == FIGHT && (getTarget() == null || !getTarget().isAlive()) ? quietTicks + 1 : 0;
    }

    /** Everything but the fight: kneeling, noticing, the howl and kneeling down again. */
    private final class MournGoal extends Goal {
        MournGoal() { setControls(EnumSet.of(Control.MOVE, Control.LOOK, Control.JUMP)); }
        @Override public boolean canStart() { return mood() != FIGHT && isAlive(); }
        @Override public boolean shouldContinue() { return canStart(); }
        @Override public boolean shouldRunEveryTick() { return true; }
        @Override public void start() { getNavigation().stop(); }
        @Override public void tick() { if (getEntityWorld() instanceof ServerWorld world) mourn(world); }
    }

    private void mourn(ServerWorld world) {
        moodTicks++;
        getNavigation().stop();
        LivingEntity target = getTarget();
        boolean hunting = target != null && target.isAlive();
        // Clip time as the client sees it, after the blend into the clip.
        int clip = moodTicks - BLEND;
        switch (mood()) {
            case KNEEL -> {
                holdYaw();
                if (home != null && squaredDistanceTo(Vec3d.ofBottomCenter(home)) > 2.25) { setMood(FIGHT); return; }
                if (hunting) { notice(world, target); return; }
                if (moodTicks % 4 == 0) {
                    PlayerEntity seen = look(world);
                    if (seen != null) notice(world, seen);
                }
            }
            case NOTICE -> {
                if (hunting) face(target, 0, 10); else holdYaw();
                if (clip >= MournerRules.NOTICE_TICKS) {
                    // Only a player is howled at: a golem or wolf that hits it gets a fight, not a horde.
                    if (hunting && target instanceof PlayerEntity && MournerRules.canHowl(world.getTime(), howlReadyAt)) startHowl(world);
                    else setMood(FIGHT);
                }
            }
            case HOWL -> {
                if (hunting) face(target, 0, 4);
                if (clip >= 0 && MournerRules.windup(clip) && clip % 2 == 0) drawBreath(world, clip);
                if (MournerRules.releases(clip, isAlive())) answer(world, hunting ? target : null);
                if (clip >= MournerRules.HOWL_TICKS) setMood(FIGHT);
            }
            case KNEEL_DOWN -> {
                holdYaw();
                if (clip >= MournerClips.KNEEL_DOWN) setMood(KNEEL);
            }
            default -> {}
        }
    }

    private void holdYaw() {
        setYaw(homeYaw); setBodyYaw(homeYaw); setHeadYaw(homeYaw);
    }

    /** A player it can see: in front of it, in range, in line of sight, not hidden. */
    private PlayerEntity look(ServerWorld world) {
        double reach = Math.hypot(MournerRules.NOTICE_RANGE, MournerRules.NOTICE_HEIGHT);
        for (PlayerEntity player : world.getPlayers()) {
            if (player.isSpectator() || player.isCreative() || player.isInvisible() || !player.isAlive()) continue;
            if (player.squaredDistanceTo(this) > reach * reach) continue;
            if (MournerRules.inView(player.getX() - getX(), player.getY() - getY(), player.getZ() - getZ(), homeYaw) && canSee(player))
                return player;
        }
        return null;
    }

    private void notice(ServerWorld world, LivingEntity target) {
        setTarget(target);
        setMood(NOTICE);
        world.playSound(null, getBlockPos(), SoundEvents.ENTITY_GHAST_AMBIENT, SoundCategory.HOSTILE, .5f, 1.6f);
    }

    private void startHowl(ServerWorld world) {
        howlReadyAt = world.getTime() + MournerRules.HOWL_COOLDOWN;
        setMood(HOWL);
        // A long, rising moan as it draws breath and spreads its arms.
        world.playSound(null, getBlockPos(), SoundEvents.ENTITY_GHAST_WARN, SoundCategory.HOSTILE, 1.6f, .5f);
    }

    /** Two threads of soul fire wind up from the ground and meet at the throat as the howl releases. */
    private void drawBreath(ServerWorld world, int clip) {
        double t = (double) clip / MournerRules.WINDUP_TICKS;
        double radius = 1.35 - 1.12 * t;
        double angle = t * Math.PI * 2;
        for (int sign = -1; sign <= 1; sign += 2) {
            double dx = sign * radius * Math.cos(angle), dz = sign * radius * Math.sin(angle);
            world.spawnParticles(ParticleTypes.SOUL_FIRE_FLAME, getX() + dx, getBodyY(.08 + .74 * t), getZ() + dz,
                    0, -dx * .04, .035, -dz * .04, 1);
        }
    }

    @Override
    public boolean damage(ServerWorld world, DamageSource source, float amount) {
        boolean hurt = super.damage(world, source, amount);
        // Even a heavy opening blow alerts it. Subsequent hits cannot reset the howl clock.
        if (hurt && isAlive() && kneeling() && source.getAttacker() instanceof LivingEntity attacker)
            notice(world, attacker);
        return hurt;
    }

    // ── The horde ───────────────────────────────────────────────────────────

    /** The howl breaks: bodies claw out of the ground around it, more for each other player nearby. */
    private void answer(ServerWorld world, LivingEntity target) {
        double range = MournerRules.HORDE_PLAYER_RANGE;
        int players = world.getPlayers(p -> p.isAlive() && !p.isSpectator() && !p.isCreative() && p.squaredDistanceTo(this) <= range * range).size();
        // With mob spawning switched off the howl still sounds, and nothing answers it.
        int size = world.getGameRules().getBoolean(GameRules.DO_MOB_SPAWNING) ? MournerRules.hordeSize(Math.max(1, players)) : 0;
        boolean brute = false;
        int raised = 0;
        for (int attempt = 0; attempt < size * 6 && raised < size; attempt++) {
            MournerRules.Body kind = MournerRules.body(getRandom().nextDouble(), brute);
            EntityType<? extends HollowUndeadEntity> type = switch (kind) {
                case CRAWLER -> ModEntities.HOLLOW_CRAWLER;
                case ARCHER -> ModEntities.HOLLOW_ARCHER;
                case BRUTE -> ModEntities.HOLLOW_BRUTE;
            };
            BlockPos spot = riseSpot(world, type);
            if (spot == null) continue;
            HollowUndeadEntity body = type.create(world, SpawnReason.MOB_SUMMONED);
            if (body == null) continue;
            Entity facing = target != null ? target : this;
            float yaw = (float)Math.toDegrees(Math.atan2(facing.getZ() - (spot.getZ() + .5), facing.getX() - (spot.getX() + .5))) - 90;
            body.refreshPositionAndAngles(spot.getX() + .5, spot.getY(), spot.getZ() + .5, yaw, 0);
            body.setAnswered(true);
            body.initialize(world, world.getLocalDifficulty(spot), SpawnReason.MOB_SUMMONED, null);
            if (target != null) body.setTarget(target);
            if (!world.spawnEntity(body)) continue;
            if (kind == MournerRules.Body.BRUTE) brute = true;
            raised++;
        }
        world.playSound(null, getBlockPos(), SoundEvents.ENTITY_GHAST_SCREAM, SoundCategory.HOSTILE, 2.5f, .55f);
        world.playSound(null, getBlockPos(), SoundEvents.PARTICLE_SOUL_ESCAPE.value(), SoundCategory.HOSTILE, 2f, .6f);
        world.spawnParticles(ParticleTypes.SOUL, getX(), getBodyY(.85), getZ(), 18, .4, .3, .4, .06);
    }

    /**
     * Open ground a few blocks away where a body of this kind fits. Walls and torches keep the horde out as they keep
     * other monsters out: a spot must be in a clear line from the Mourner and not inside a lit building.
     */
    private BlockPos riseSpot(ServerWorld world, EntityType<?> type) {
        double angle = getRandom().nextDouble() * Math.PI * 2;
        double distance = MathHelper.lerp(getRandom().nextDouble(), MournerRules.RISE_MIN, MournerRules.RISE_MAX);
        int x = MathHelper.floor(getX() + Math.cos(angle) * distance), z = MathHelper.floor(getZ() + Math.sin(angle) * distance);
        for (int dy = 2; dy >= -3; dy--) {
            BlockPos pos = new BlockPos(x, getBlockY() + dy, z);
            if (!world.getBlockState(pos.down()).isSideSolidFullSquare(world, pos.down(), Direction.UP)) continue;
            if (!world.getFluidState(pos).isEmpty()) continue;
            var box = type.getSpawnBox(x + .5, pos.getY(), z + .5);
            if (!world.isSpaceEmpty(box) || !world.getOtherEntities(this, box, e -> e instanceof LivingEntity && !e.isSpectator()).isEmpty()) continue;
            if (FactionGroundRules.litRoom(world.getDimension().hasSkyLight(), world.isSkyVisible(pos),
                    world.getLightLevel(LightType.BLOCK, pos))) continue;
            Vec3d from = new Vec3d(getX(), getY() + 1.5, getZ()), to = Vec3d.ofBottomCenter(pos).add(0, 1, 0);
            if (world.raycast(new RaycastContext(from, to, RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, this))
                    .getType() != HitResult.Type.MISS) continue;
            return pos;
        }
        return null;
    }

    // ── The fight: a shove ──────────────────────────────────────────────────

    @Override
    protected boolean canBegin(LivingEntity target, boolean seen) {
        return mood() == FIGHT && reachTo(target) <= SHOVE_START && Math.abs(target.getY() - getY()) < 1.5;
    }

    @Override
    protected void aim(LivingEntity target, int tick) {
        if (tick < MournerClips.ATTACK_HIT) face(target, 0, 25);
    }

    @Override
    protected void strike(ServerWorld world, LivingEntity target) {
        Vec3d palms = socket(MournerClips.SHOVE_SOCKET);
        double yaw = Math.toRadians(bodyYaw);
        Vec3d forward = new Vec3d(-Math.sin(yaw), 0, Math.cos(yaw));
        airRing(world, palms, forward);
        world.playSound(null, getBlockPos(), SoundEvents.ENTITY_BREEZE_WIND_BURST.value(), SoundCategory.HOSTILE, .9f, .75f);
        if (target == null || distance(target.getBoundingBox(), palms) > SHOVE_REACH || !canSee(target)) return;
        if (tryAttack(world, target)) {
            target.takeKnockback(SHOVE_THROW, -forward.x, -forward.z);
            target.addVelocity(0, .25, 0);
            target.velocityModified = true;
        }
    }

    /** The house style for force: a white ring in the air, thrown out from its palms along the shove. */
    private static void airRing(ServerWorld world, Vec3d at, Vec3d forward) {
        Vec3d side = new Vec3d(-forward.z, 0, forward.x), up = new Vec3d(0, 1, 0);
        for (int i = 0; i < 16; i++) {
            double a = i * Math.PI * 2 / 16;
            Vec3d out = side.multiply(Math.cos(a)).add(up.multiply(Math.sin(a)));
            Vec3d from = at.add(out.multiply(.35));
            Vec3d velocity = out.multiply(.18).add(forward.multiply(.32));
            world.spawnParticles(ParticleTypes.CLOUD, from.x, from.y, from.z, 0, velocity.x, velocity.y, velocity.z, 1);
        }
    }

    /** With nobody left to fight, it walks back to its grave and kneels again. */
    private final class ReturnGoal extends Goal {
        ReturnGoal() { setControls(EnumSet.of(Control.MOVE)); }

        @Override public boolean canStart() { return mood() == FIGHT && quietTicks > QUIET_BEFORE_RETURN && home != null; }
        @Override public boolean shouldContinue() { return canStart(); }
        @Override public void start() { returning = 0; }

        @Override
        public void tick() {
            Vec3d spot = Vec3d.ofBottomCenter(home);
            double flat = Math.hypot(spot.x - getX(), spot.z - getZ());
            if (flat < .6 && Math.abs(spot.y - getY()) < 1 || ++returning > RETURN_PATIENCE) {
                getNavigation().stop();
                if (returning > RETURN_PATIENCE) { home = getBlockPos(); homeYaw = getYaw(); }
                else refreshPositionAndAngles(spot.x, getY(), spot.z, homeYaw, 0);
                setMood(KNEEL_DOWN);
                return;
            }
            if (returning % 20 == 1 || getNavigation().isIdle()) getNavigation().startMovingTo(spot.x, spot.y, spot.z, .8);
        }
    }

    // ── Rules shared with the family ────────────────────────────────────────

    @Override public boolean isPushable() { return !kneeling() && super.isPushable(); }

    @Override
    protected void writeCustomData(WriteView view) {
        super.writeCustomData(view);
        if (home != null) view.putLong("home", home.asLong());
        view.putFloat("homeYaw", homeYaw);
        view.putLong("howlReadyAt", howlReadyAt);
        view.putBoolean("kneeling", kneeling());
        if (mood() == HOWL && isAlive() && moodTicks - BLEND < MournerRules.WINDUP_TICKS)
            view.putInt("howlTicks", moodTicks);
    }

    @Override
    protected void readCustomData(ReadView view) {
        super.readCustomData(view);
        home = view.getOptionalLong("home").map(BlockPos::fromLong).orElse(null);
        homeYaw = view.getFloat("homeYaw", getYaw());
        howlReadyAt = view.getLong("howlReadyAt", 0);
        // Resume only an unreleased call. Reloading after release must never summon a second horde.
        int pending = view.getInt("howlTicks", -1);
        if (pending >= 0 && pending < MournerRules.WINDUP_TICKS + BLEND) {
            setMood(HOWL);
            moodTicks = pending;
        } else if (!view.getBoolean("kneeling", true)) setMood(FIGHT);
    }

    // ── Sounds (vanilla, pitched) ───────────────────────────────────────────

    @Override
    public void playAmbientSound() {
        // Quiet weeping at the grave; a dry rattle when it is up.
        if (kneeling()) playSound(SoundEvents.ENTITY_GHAST_AMBIENT, .3f, 1.25f + getRandom().nextFloat() * .2f);
        else if (mood() == FIGHT) playSound(SoundEvents.ENTITY_SKELETON_AMBIENT, .8f, .7f);
    }

    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.ENTITY_SKELETON_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.ENTITY_GHAST_DEATH; }
    @Override protected float getSoundVolume() { return .7f; }
    @Override public float getSoundPitch() { return 1.15f + (getRandom().nextFloat() - .5f) * .2f; }
    @Override protected void playStepSound(BlockPos pos, BlockState state) { playSound(SoundEvents.ENTITY_SKELETON_STEP, .1f, .8f); }

    // ── GeckoLib ────────────────────────────────────────────────────────────

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new PacedController(test -> {
            test.controller().transitionLength(BLEND);
            test.setControllerSpeed(1);
            byte mood = mood();
            if (isDead()) return test.setAndContinue(mood == KNEEL || mood == KNEEL_DOWN ? kneelDeath : death);
            int id = dataTracker.get(MOOD_ID);
            if (id != seenMood) {
                seenMood = id;
                if (mood != FIGHT) test.controller().forceAnimationReset();
            }
            switch (mood) {
                case KNEEL: return test.setAndContinue(kneel);
                case NOTICE: return test.setAndContinue(notice);
                case HOWL: return test.setAndContinue(howl);
                case KNEEL_DOWN: return test.setAndContinue(kneelDown);
                default: break;
            }
            boolean striking = isStriking();
            if (striking && !wasStriking) test.controller().forceAnimationReset();
            wasStriking = striking;
            if (striking) return test.setAndContinue(attackClip);
            if (!test.isMoving()) return test.setAndContinue(idleClip);
            test.setControllerSpeed((float)MathHelper.clamp(limbAnimator.getSpeed() * 5 / stride(), .2, MAX_WALK_PLAYBACK));
            return test.setAndContinue(walkClip);
        }));
    }
}
