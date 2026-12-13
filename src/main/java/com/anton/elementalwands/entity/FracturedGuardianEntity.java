package com.anton.elementalwands.entity;

import com.anton.elementalwands.registry.ModSounds;

import java.util.UUID;
import net.minecraft.block.BlockState;
import net.minecraft.component.type.WeaponComponent;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.damage.DamageTypes;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.util.math.Vec3d;
import org.joml.Vector3f;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.mob.PathAwareEntity;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animatable.manager.AnimatableManager;
import software.bernie.geckolib.animatable.processing.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.util.GeckoLibUtil;

/** Summon-only cooperative boss, with explicit passive animation review controls. */
public class FracturedGuardianEntity extends PathAwareEntity implements GeoEntity, WandBoss {
    private static final TrackedData<Integer> CRACKS = DataTracker.registerData(FracturedGuardianEntity.class, TrackedDataHandlerRegistry.INTEGER);
    private static final TrackedData<Long> PULSE_START = DataTracker.registerData(FracturedGuardianEntity.class, TrackedDataHandlerRegistry.LONG);
    private static final TrackedData<Boolean> UNSTABLE = DataTracker.registerData(FracturedGuardianEntity.class, TrackedDataHandlerRegistry.BOOLEAN);
    private static final TrackedData<Long> PHASE_START = DataTracker.registerData(FracturedGuardianEntity.class, TrackedDataHandlerRegistry.LONG);
    private boolean phasePending;
    private static final TrackedData<Long> FAN_START = DataTracker.registerData(FracturedGuardianEntity.class, TrackedDataHandlerRegistry.LONG);
    private static final TrackedData<Float> FAN_PITCH = DataTracker.registerData(FracturedGuardianEntity.class, TrackedDataHandlerRegistry.FLOAT);
    private static final String CONTROLLER = "guardian";
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("animation.fractured_guardian.idle");
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("animation.fractured_guardian.walk");
    private static final RawAnimation INTRO = RawAnimation.begin().thenPlayAndHold("animation.fractured_guardian.intro");
    private static final TrackedData<Boolean> ARENA_HIDDEN = DataTracker.registerData(FracturedGuardianEntity.class, TrackedDataHandlerRegistry.BOOLEAN);
    private static final TrackedData<Long> BEAM_START = DataTracker.registerData(FracturedGuardianEntity.class, TrackedDataHandlerRegistry.LONG);
    private static final TrackedData<Vector3f> BEAM_ORIGIN = DataTracker.registerData(FracturedGuardianEntity.class, TrackedDataHandlerRegistry.VECTOR_3F);
    private static final TrackedData<Vector3f> BEAM_END = DataTracker.registerData(FracturedGuardianEntity.class, TrackedDataHandlerRegistry.VECTOR_3F);
    private static final TrackedData<Float> BEAM_PITCH = DataTracker.registerData(FracturedGuardianEntity.class, TrackedDataHandlerRegistry.FLOAT);
    private static final TrackedData<Boolean> ROCK_HELD = DataTracker.registerData(FracturedGuardianEntity.class, TrackedDataHandlerRegistry.BOOLEAN);
    private static final TrackedData<BlockPos> WAVE_BLOCK = DataTracker.registerData(FracturedGuardianEntity.class, TrackedDataHandlerRegistry.BLOCK_POS);
    private static final TrackedData<Boolean> WAVE_UNSTABLE = DataTracker.registerData(FracturedGuardianEntity.class, TrackedDataHandlerRegistry.BOOLEAN);
    private static final TrackedData<Boolean> WAVE_TWO_UNSTABLE = DataTracker.registerData(FracturedGuardianEntity.class, TrackedDataHandlerRegistry.BOOLEAN);
    private static final TrackedData<Long> WAVE_START = DataTracker.registerData(FracturedGuardianEntity.class, TrackedDataHandlerRegistry.LONG);
    private static final TrackedData<Vector3f> WAVE_ORIGIN = DataTracker.registerData(FracturedGuardianEntity.class, TrackedDataHandlerRegistry.VECTOR_3F);
    private static final TrackedData<Long> WAVE_TWO_START = DataTracker.registerData(FracturedGuardianEntity.class, TrackedDataHandlerRegistry.LONG);
    private static final TrackedData<BlockPos> WAVE_TWO_BLOCK = DataTracker.registerData(FracturedGuardianEntity.class, TrackedDataHandlerRegistry.BLOCK_POS);
    private static final TrackedData<Vector3f> WAVE_TWO_ORIGIN = DataTracker.registerData(FracturedGuardianEntity.class, TrackedDataHandlerRegistry.VECTOR_3F);
    private static final TrackedData<Long> LEAP_START = DataTracker.registerData(FracturedGuardianEntity.class, TrackedDataHandlerRegistry.LONG);
    private static final TrackedData<BlockPos> LEAP_BLOCK = DataTracker.registerData(FracturedGuardianEntity.class, TrackedDataHandlerRegistry.BLOCK_POS);
    private static final TrackedData<Vector3f> LEAP_ORIGIN = DataTracker.registerData(FracturedGuardianEntity.class, TrackedDataHandlerRegistry.VECTOR_3F);
    private static final TrackedData<Long> INTRO_START = DataTracker.registerData(FracturedGuardianEntity.class, TrackedDataHandlerRegistry.LONG);
    private GuardianIntro intro;
    private record HurtWindow(long until, float damage) {}
    private final java.util.Map<UUID, HurtWindow> hurtWindows = new java.util.HashMap<>();
    private static final UUID ENVIRONMENT_DAMAGE = new UUID(0,0);
    private final GuardianBeamAttack beam = new GuardianBeamAttack(this);
    private final GuardianBossCombat combat = new GuardianBossCombat(this);
    private static final String PASSIVE_TAG = "ew_guardian_passive";
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    // Test sessions deliberately expire on reload, disconnect, or leaving this dimension.
    private UUID followPlayer;
    private String rehearsal;
    private int rehearsalTick;

    public FracturedGuardianEntity(EntityType<? extends FracturedGuardianEntity> type, World world) {
        super(type, world);
        setPersistent();
        experiencePoints = 0;
    }

    @Override
    protected void initDataTracker(DataTracker.Builder builder) {
        super.initDataTracker(builder);
        builder.add(FAN_START, -1L); builder.add(FAN_PITCH, 0f);
        builder.add(ARENA_HIDDEN, false);
        builder.add(UNSTABLE, false);
        builder.add(PHASE_START, -1L);
        builder.add(CRACKS, 0);
        builder.add(PULSE_START, -1L);
        builder.add(BEAM_START, -1L);
        builder.add(WAVE_TWO_START, -1L);
        builder.add(WAVE_TWO_BLOCK, BlockPos.ORIGIN);
        builder.add(WAVE_TWO_ORIGIN, new Vector3f());
        builder.add(LEAP_START, -1L);
        builder.add(LEAP_BLOCK, BlockPos.ORIGIN);
        builder.add(LEAP_ORIGIN, new Vector3f());
        builder.add(INTRO_START, -1L);

        builder.add(ROCK_HELD, false);
        builder.add(WAVE_UNSTABLE, false);
        builder.add(WAVE_TWO_UNSTABLE, false);
        builder.add(WAVE_START, -1L);
        builder.add(WAVE_BLOCK, BlockPos.ORIGIN);
        builder.add(WAVE_ORIGIN, new Vector3f());
        builder.add(BEAM_ORIGIN, new Vector3f());
        builder.add(BEAM_END, new Vector3f());
        builder.add(BEAM_PITCH, 0f);
    }

    public void setArenaHidden(boolean hidden) {
        dataTracker.set(ARENA_HIDDEN,hidden);
        if(hidden) addCommandTag("ew_arena_hidden"); else removeCommandTag("ew_arena_hidden");
    }
    public boolean isArenaHidden() { return dataTracker.get(ARENA_HIDDEN); }

    public boolean isUnstable() { return dataTracker.get(UNSTABLE); }
    boolean phasePending() { return phasePending; }
    void requestPhase() { if (!isUnstable()) phasePending = true; }
    void beginPhase() {
        phasePending = false;
        dataTracker.set(UNSTABLE, true);
        dataTracker.set(PHASE_START, getEntityWorld().getTime());
        updateCracks();
    }
    /** Mid-break: the stagger, burst and roar, during which it cannot be hurt. */
    public boolean isBreaking() { return dataTracker.get(PHASE_START) >= 0; }
    public float getPhaseTime(float partialTick) {
        long start = dataTracker.get(PHASE_START);
        return start < 0 ? -1 : getEntityWorld().getTime()-start+partialTick;
    }
    void finishPhase() { dataTracker.set(PHASE_START, -1L); }
    void resetPhase() { finishPhase(); phasePending=false; dataTracker.set(UNSTABLE, false); }

    void syncFan(long start,float pitch) { dataTracker.set(FAN_START,start); dataTracker.set(FAN_PITCH,pitch); }
    void clearFan() { dataTracker.set(FAN_START,-1L); }
    public float getFanTime(float partialTick) {
        long start=dataTracker.get(FAN_START); return start<0?-1:getEntityWorld().getTime()-start+partialTick;
    }
    public float getFanPitch() { return dataTracker.get(FAN_PITCH); }

    /** Crack stage 0–3 worn into the shell on the way to the break (see {@link GuardianShellRules#cracks}). */
    public int getCracks() { return dataTracker.get(CRACKS); }
    void updateCracks() { dataTracker.set(CRACKS, GuardianShellRules.cracks(getHealth(), getMaxHealth(), isUnstable())); }
    /** Back to an unbroken shell, as before the fight. */
    void resetShell() { resetPhase(); dataTracker.set(CRACKS, 0); }
    void clearHurtWindows() { hurtWindows.clear(); }

    void syncPulse(long start) { dataTracker.set(PULSE_START, start); }
    void clearPulse() { dataTracker.set(PULSE_START, -1L); }
    /** Ticks into the current core pulse, or -1 outside one. */
    public float getPulseTime(float partialTick) {
        long start = dataTracker.get(PULSE_START);
        return start < 0 ? -1 : getEntityWorld().getTime() - start + partialTick;
    }

    @Override
    public boolean damage(ServerWorld world, net.minecraft.entity.damage.DamageSource source, float amount) {
        if (source.isIn(net.minecraft.registry.tag.DamageTypeTags.BYPASSES_INVULNERABILITY))
            return super.damage(world, source, amount);
        if (intro != null) return false; // Still stone, waking in the intro cinematic.
        if (isBreaking()) return false; // The shell break is a set piece, not a damage window.
        // Preserve vanilla's duplicate-hit protection for each attacker, without
        // one teammate's hit swallowing everyone else's simultaneous ultimate.
        long now = world.getTime();
        hurtWindows.values().removeIf(window -> window.until() <= now);
        var attacker = source.getAttacker();
        UUID key = attacker == null ? ENVIRONMENT_DAMAGE : attacker.getUuid();
        HurtWindow previous = hurtWindows.get(key);
        timeUntilRegen = previous == null ? 0 : 10 + (int)(previous.until() - now);
        lastDamageTaken = previous == null ? 0 : previous.damage();
        boolean accepted = super.damage(world, source, GuardianShellRules.impact(amount));
        if (accepted && !source.isIn(com.anton.elementalwands.util.SpellCombat.NO_HURT_WINDOW))
            hurtWindows.put(key, new HurtWindow(previous == null ? now+10 : previous.until(), lastDamageTaken));
        return accepted;
    }

    @Override
    protected void applyDamage(ServerWorld world, net.minecraft.entity.damage.DamageSource source, float amount) {
        // This hook runs after vanilla invulnerability frames and Fabric's admission veto.
        // Administrative /kill and out-of-world cleanup must retain vanilla semantics.
        if (source.isIn(net.minecraft.registry.tag.DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            super.applyDamage(world, source, amount);
            return;
        }
        // Burst normalization happened before vanilla computed stronger-hit differences.
        float before = getHealth();
        // Phase one holds at half health until the shell breaks, so burst cannot skip the break.
        if (!isUnstable()) amount = Math.min(amount, Math.max(0, before - GuardianShellRules.gate(getMaxHealth())));
        super.applyDamage(world, source, amount);
        if (GuardianPhaseRules.threshold(getHealth(), getMaxHealth())) requestPhase();
        if (getHealth() >= before) return;
        combat.damaged(world, source.getAttacker(), before - getHealth());
        int oldCracks = getCracks();
        updateCracks();
        if (getCracks() > oldCracks && isAlive()) {
            world.playSound(null, getBlockPos(), ModSounds.ENTITY_GUARDIAN_SHELL_CRACK, SoundCategory.HOSTILE, 1.3f, 0.94f);
            world.spawnParticles(new BlockStateParticleEffect(ParticleTypes.BLOCK, net.minecraft.block.Blocks.STONE.getDefaultState()),
                    getX(), getY()+3.3, getZ(), 22, 1.2, 1.1, 1.2, .07);
        }
    }

    /** A Guardian attack landing on a player; one swallowed by hit immunity goes to the fight log. */
    boolean strike(ServerWorld world, ServerPlayerEntity player, net.minecraft.entity.damage.DamageSource source, float amount, String what) {
        return combat.strike(world, player, source, amount, what);
    }

    boolean strikeGroundWave(ServerWorld world, ServerPlayerEntity player, Vec3d origin, float amount) {
        // A leap's wave keeps coming from its impact point even after the Guardian moves.
        var type = world.getRegistryManager().getOrThrow(net.minecraft.registry.RegistryKeys.DAMAGE_TYPE).getOrThrow(DamageTypes.MOB_ATTACK);
        var source = new DamageSource(type, this) {
            @Override public Vec3d getPosition() { return origin; }
            @Override public Vec3d getStoredPosition() { return origin; }
        };
        return strike(world, player, source, amount, "wave");
    }

    /**
     * Every Guardian attack is heavy: a shield that blocks one is knocked aside for as long as an
     * axe would leave it, so a player can block once and must then move. Vanilla applies this to
     * its blows; {@code GuardianShieldBreakMixin} applies it to its rocks and Airburst shards.
     */
    @Override
    public float getWeaponDisableBlockingForSeconds() {
        return WeaponComponent.AXE_DISABLE_BLOCKING_FOR_SECONDS;
    }

    GuardianBossCombat combat() { return combat; }

    void syncBeam(long start, Vec3d origin, Vec3d end, float pitch) {
        dataTracker.set(BEAM_ORIGIN, origin.subtract(getEntityPos()).toVector3f());
        dataTracker.set(BEAM_END, end.subtract(getEntityPos()).toVector3f());
        dataTracker.set(BEAM_PITCH, pitch);
        dataTracker.set(BEAM_START, start);
    }

    void startWave(long start) { startWaveAt(start,getEntityPos(),0); }
    void startWaveAt(long start, Vec3d point, int slot) {
        BlockPos block = BlockPos.ofFloored(point);
        dataTracker.set(slot == 0 ? WAVE_BLOCK : WAVE_TWO_BLOCK,block);
        dataTracker.set(slot == 0 ? WAVE_ORIGIN : WAVE_TWO_ORIGIN,point.subtract(Vec3d.of(block)).toVector3f());
        dataTracker.set(slot == 0 ? WAVE_UNSTABLE : WAVE_TWO_UNSTABLE, isUnstable());
        dataTracker.set(slot == 0 ? WAVE_START : WAVE_TWO_START,start);
    }
    public boolean isWaveUnstable(int slot) { return dataTracker.get(slot == 0 ? WAVE_UNSTABLE : WAVE_TWO_UNSTABLE); }
    void clearWave(int slot) { dataTracker.set(slot == 0 ? WAVE_START : WAVE_TWO_START, -1L); }
    void clearWave() { dataTracker.set(WAVE_START,-1L); dataTracker.set(WAVE_TWO_START,-1L); }
    public float getWaveTime(float partialTick) { return getWaveTime(partialTick,0); }
    public float getWaveTime(float partialTick, int slot) {
        long start = dataTracker.get(slot == 0 ? WAVE_START : WAVE_TWO_START);
        return start < 0 ? -1000 : getEntityWorld().getTime()-start+partialTick;
    }
    public Vec3d getWaveOrigin() { return getWaveOrigin(0); }
    public Vec3d getWaveOrigin(int slot) {
        return Vec3d.of(dataTracker.get(slot == 0 ? WAVE_BLOCK : WAVE_TWO_BLOCK))
                .add(new Vec3d(dataTracker.get(slot == 0 ? WAVE_ORIGIN : WAVE_TWO_ORIGIN))).subtract(getEntityPos());
    }
    void showLeapMarker(long start, Vec3d point) {
        BlockPos block = BlockPos.ofFloored(point);
        dataTracker.set(LEAP_BLOCK,block); dataTracker.set(LEAP_ORIGIN,point.subtract(Vec3d.of(block)).toVector3f());
        dataTracker.set(LEAP_START,start);
    }
    void clearLeapMarker() { dataTracker.set(LEAP_START,-1L); }
    public float getLeapTime(float partialTick) {
        long start = dataTracker.get(LEAP_START);
        return start < 0 ? -1 : getEntityWorld().getTime()-start+partialTick;
    }
    public Vec3d getLeapTarget() { return Vec3d.of(dataTracker.get(LEAP_BLOCK)).add(new Vec3d(dataTracker.get(LEAP_ORIGIN))); }

    public boolean isHoldingRock() { return dataTracker.get(ROCK_HELD); }
    void setHoldingRock(boolean held) { dataTracker.set(ROCK_HELD, held); }

    void clearBeam() { dataTracker.set(BEAM_START, -1L); }
    public float getBeamTime(float partialTick) {
        long start = dataTracker.get(BEAM_START);
        return start < 0 ? -1 : getEntityWorld().getTime()-start+partialTick;
    }
    public Vec3d getBeamOrigin() { return new Vec3d(dataTracker.get(BEAM_ORIGIN)); }
    public Vec3d getBeamEnd() { return new Vec3d(dataTracker.get(BEAM_END)); }
    public float getBeamPitch() { return dataTracker.get(BEAM_PITCH); }

    public void fireBeamForReview(ServerPlayerEntity player) {
        stopReview();
        beam.begin(player);
    }

    void beginCombatBeam(ServerPlayerEntity player) { beam.begin(player); }
    void cancelCombatBeam() { beam.cancel(); }
    @Override public boolean isBossAggressive() { return !getCommandTags().contains(PASSIVE_TAG); }
    @Override public boolean eligible(ServerPlayerEntity player) { return com.anton.elementalwands.arena.GuardianArenaManager.eligible(this, player); }


    public String leapStatus() { return combat.leapStatus(); }

    public void startFight() {
        stopReview();
        removeCommandTag(PASSIVE_TAG);
        combat.start();
    }

    /**
     * Opens the fight with the intro cinematic: the Guardian stays passive and untouchable while the
     * watchers see it drop on a zombie and tear it apart, then the fight starts on its own (or early,
     * once everyone skips). Its clip plays while the scene runs (see {@link #registerControllers}).
     */
    public void beginIntro(java.util.List<ServerPlayerEntity> watchers) {
        if (!(getEntityWorld() instanceof ServerWorld world)) return;
        stopReview();
        setAiDisabled(true);
        stopTriggeredAnim(CONTROLLER, null);
        long start = world.getTime() + 1;
        intro = new GuardianIntro(this, world, watchers, start);
        dataTracker.set(INTRO_START, start);
    }
    void syncIntroStart(long start) { dataTracker.set(INTRO_START, start); }
    void endIntro(boolean early) {
        intro = null;
        dataTracker.set(INTRO_START, -1L);
        setAiDisabled(false);
        startFight();
    }
    /** An operator control takes over mid-scene: the watchers go free and the scene never starts the fight. */
    private void cancelIntro() {
        if (intro == null) return;
        intro.cancel();
        intro = null;
        dataTracker.set(INTRO_START, -1L);
        setAiDisabled(false);
    }
    public boolean inIntro() { return dataTracker.get(INTRO_START) >= 0; }
    GuardianIntro intro() { return intro; }
    /** Ticks into the intro cinematic, or -1 outside one. */
    public float getIntroTime(float partialTick) {
        long start = dataTracker.get(INTRO_START);
        return start < 0 ? -1 : getEntityWorld().getTime() - start + partialTick;
    }

    public void testAttack(ServerPlayerEntity player, GuardianCombatRules.Attack attack) {
        stopReview();
        combat.testAttack(player, attack);
    }

    public static DefaultAttributeContainer.Builder createAttributes() {
        return PathAwareEntity.createMobAttributes()
                .add(EntityAttributes.MAX_HEALTH, GuardianShellRules.health(1))
                .add(EntityAttributes.MOVEMENT_SPEED, 0.16)
                .add(EntityAttributes.STEP_HEIGHT, 1.0)
                .add(EntityAttributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(EntityAttributes.FALL_DAMAGE_MULTIPLIER, 0.0);
    }

    @Override
    public double getAttributeValue(net.minecraft.registry.entry.RegistryEntry<net.minecraft.entity.attribute.EntityAttribute> attribute) {
        double value = super.getAttributeValue(attribute);
        // Vanilla caps this attribute at 1024. Only this boss may use a larger
        // synchronized base; changing the shared attribute would affect every mob.
        if (attribute.equals(EntityAttributes.MAX_HEALTH) && getAttributeInstance(attribute).getBaseValue() > 1024)
            return Math.max(value, getAttributeInstance(attribute).getBaseValue());
        return value;
    }

    @Override
    public void addVelocity(double x, double y, double z) {
        // Authored leaps/lifts use explicit positions or setVelocity; external impulse attacks do not.
    }

    @Override
    protected void initGoals() {
        // The encounter controller chooses attacks and movement; no competing vanilla target goals.
    }

    public void followForReview(ServerPlayerEntity player) {
        stopReview();
        setAiDisabled(false); // Upgrade Guardians saved by the stationary prototype.
        getAttributeInstance(EntityAttributes.MOVEMENT_SPEED).setBaseValue(0.16);
        followPlayer = player.getUuid();
    }

    public void stopReview() {
        cancelIntro();
        combat.finishLog("stopped");
        followPlayer = null;
        addCommandTag(PASSIVE_TAG);
        combat.cancel();
        beam.cancel();
        rehearsal = null;
        rehearsalTick = 0;
        getNavigation().stop();
        setMovementSpeed(0);
        setVelocity(0, getVelocity().y, 0);
        stopTriggeredAnim(CONTROLLER, null);
    }

    public void rehearse(String animation) {
        stopReview();
        rehearsal = animation;
        triggerAnim(CONTROLLER, animation);
    }

    @Override
    public void tick() {
        if (getEntityWorld() instanceof ServerWorld serverWorld) beam.tick(serverWorld);
        super.tick();
        if (!(getEntityWorld() instanceof ServerWorld world)) return;
        if (!isAlive()) { combat.finishLog("defeated"); combat.cancel(); return; }
        if (intro != null) { if (!intro.tick(world)) intro = null; return; }
        if (!getCommandTags().contains(PASSIVE_TAG)) combat.tick(world);
        else combat.tickReview(world);
        combat.tickEffects(world);
        if (followPlayer != null) {
            ServerPlayerEntity player = world.getServer().getPlayerManager().getPlayer(followPlayer);
            if (player == null || !player.isAlive() || player.isSpectator()
                    || player.getEntityWorld() != world || squaredDistanceTo(player) > 48 * 48) {
                stopReview();
            } else if (squaredDistanceTo(player) <= 5 * 5) {
                getNavigation().stop();
            } else if (age % 10 == 0) {
                getNavigation().startMovingTo(player, 1.0);
            }
        }
        if (rehearsal != null) {
            int tick = ++rehearsalTick;
            if ((rehearsal.equals("slam") && tick == 26)
                    || (rehearsal.equals("awaken") && tick == 33)) {
                stoneImpact(world);
            }
            if (rehearsal.equals("throw") && tick == 44) {
                world.playSound(null, getX(), getY()+3, getZ(), ModSounds.ENTITY_GUARDIAN_THROW_LAUNCH,
                        SoundCategory.HOSTILE, .8f, 0.93f);
            }
            int duration = switch (rehearsal) {
                case "awaken" -> 84;
                case "slam" -> 56;
                case "throw" -> 72;
                default -> 0;
            };
            if (tick >= duration) rehearsal = null;
        }
    }

    /** Every removal passes here, including a chunk unload or a portal, which skip {@link #remove}. */
    @Override
    public void onRemove(net.minecraft.entity.Entity.RemovalReason reason) {
        if (getEntityWorld() instanceof ServerWorld) {
            if (intro != null) intro.cancel();
            intro = null;
            combat.finishLog("removed (" + reason.name().toLowerCase(java.util.Locale.ROOT) + ")");
            combat.cancel();
        }
        super.onRemove(reason);
    }

    @Override
    protected void readCustomData(net.minecraft.storage.ReadView view) {
        super.readCustomData(view);
        dataTracker.set(UNSTABLE, view.getBoolean("GuardianUnstable", false));
        phasePending = view.getBoolean("GuardianPhasePending", false);
        int phaseRemaining = view.getInt("GuardianPhaseRemaining", 0);
        if (isUnstable() && phaseRemaining > 0)
            dataTracker.set(PHASE_START, getEntityWorld().getTime()-GuardianPhaseRules.TRANSITION_TICKS
                    + Math.min(phaseRemaining, GuardianPhaseRules.TRANSITION_TICKS));
        updateCracks();
        dataTracker.set(ARENA_HIDDEN,getCommandTags().contains("ew_arena_hidden"));
        if (getCommandTags().contains("ew_guardian_leap_gravity")) {
            setNoGravity(false); removeCommandTag("ew_guardian_leap_gravity");
        }
        // A scene saved mid-way has lost its watchers: come back fighting, as it would have ended.
        if (view.getBoolean("GuardianIntro", false)) removeCommandTag(PASSIVE_TAG);
        // A saved mid-cast NoAI flag must not immobilize the next encounter.
        if (!getCommandTags().contains(PASSIVE_TAG)) setAiDisabled(false);
    }

    @Override
    protected void writeCustomData(net.minecraft.storage.WriteView view) {
        super.writeCustomData(view);
        view.putBoolean("GuardianIntro", intro != null);
        view.putBoolean("GuardianUnstable", isUnstable());
        view.putBoolean("GuardianPhasePending", phasePending);
        view.putInt("GuardianPhaseRemaining", getPhaseTime(0) < 0 ? 0 : Math.max(0, GuardianPhaseRules.TRANSITION_TICKS-(int)getPhaseTime(0)));
    }

    private void stoneImpact(ServerWorld world) {
        if (!isOnGround()) return;
        world.playSound(null, getX(), getY(), getZ(), ModSounds.ENTITY_GUARDIAN_REHEARSAL_IMPACT,
                SoundCategory.HOSTILE, 1.2f, 0.91f);
        // Sample actual support blocks; dust follows uneven ground without modifying it.
        for (int i = 0; i < 12; i++) {
            double angle = i * Math.PI / 6;
            double x = getX() + Math.cos(angle) * 2;
            double z = getZ() + Math.sin(angle) * 2;
            BlockPos support = BlockPos.ofFloored(x, getY()-.1, z);
            BlockState state = world.getBlockState(support);
            if (!state.isAir() && !state.getCollisionShape(world, support).isEmpty()) {
                world.spawnParticles(new BlockStateParticleEffect(ParticleTypes.BLOCK, state),
                        x, support.getY()+1.05, z, 3, .18, .12, .18, .035);
            }
        }
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        playSound(ModSounds.ENTITY_GUARDIAN_STEP, .65f, 0.92f);
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<FracturedGuardianEntity>(CONTROLLER, 4,
                state -> {
                    if (state.animatable().inIntro()) {
                        // The renderer only draws it from the scene's first tick, so the clip starts
                        // on the same frame as the zombie's and stays on the scene's clock.
                        state.controller().transitionLength(0);
                        return state.setAndContinue(INTRO);
                    }
                    if (state.controller().getTriggeredAnimation() != null) {
                        // Authored tells supply anticipation; extra blending would delay
                        // the grip, ground impact, and mouth pose behind server damage.
                        state.controller().transitionLength(0);
                        return PlayState.CONTINUE;
                    }
                    state.controller().transitionLength(4);
                    return state.setAndContinue(state.isMoving() ? WALK : IDLE);
                }).receiveTriggeredAnimations()
                .triggerableAnim("fan", RawAnimation.begin().thenPlay("animation.fractured_guardian.fan"))
                .triggerableAnim("sweep", RawAnimation.begin().thenPlay("animation.fractured_guardian.sweep"))
                .triggerableAnim("scar", RawAnimation.begin().thenPlay("animation.fractured_guardian.scar"))
                .triggerableAnim("phase_change", RawAnimation.begin().thenPlay("animation.fractured_guardian.phase_change"))
                .triggerableAnim("slam_fast", RawAnimation.begin().thenPlay("animation.fractured_guardian.slam_fast"))
                .triggerableAnim("throw_fast", RawAnimation.begin().thenPlay("animation.fractured_guardian.throw_fast"))
                .triggerableAnim("core_pulse", RawAnimation.begin().thenPlay("animation.fractured_guardian.core_pulse"))
                .triggerableAnim("awaken", RawAnimation.begin().thenPlay("animation.fractured_guardian.awaken"))
                .triggerableAnim("slam", RawAnimation.begin().thenPlay("animation.fractured_guardian.slam"))
                .triggerableAnim("slam_hold_10", RawAnimation.begin().thenPlay("animation.fractured_guardian.slam_hold_10"))
                .triggerableAnim("slam_hold_16", RawAnimation.begin().thenPlay("animation.fractured_guardian.slam_hold_16"))
                .triggerableAnim("slam_hold_22", RawAnimation.begin().thenPlay("animation.fractured_guardian.slam_hold_22"))
                .triggerableAnim("throw", RawAnimation.begin().thenPlay("animation.fractured_guardian.throw"))
                .triggerableAnim("leap_launch", RawAnimation.begin().thenPlay("animation.fractured_guardian.leap_launch"))
                .triggerableAnim("leap_air", RawAnimation.begin().thenPlay("animation.fractured_guardian.leap_air"))
                .triggerableAnim("leap_land", RawAnimation.begin().thenPlay("animation.fractured_guardian.leap_land"))
                .triggerableAnim("beam", RawAnimation.begin().thenPlay("animation.fractured_guardian.beam")));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }

    @Override
    protected SoundEvent getHurtSound(net.minecraft.entity.damage.DamageSource source) {
        return ModSounds.ENTITY_GUARDIAN_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return ModSounds.ENTITY_GUARDIAN_DEATH;
    }
}
