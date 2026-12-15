package com.anton.elementalwands.entity.cinder;

import com.anton.elementalwands.registry.ModSounds;
import java.util.EnumSet;
import java.util.UUID;
import net.minecraft.block.BlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityStatuses;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.ai.NoPenaltyTargeting;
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
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.ItemStackParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.tag.DamageTypeTags;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.storage.ReadView;
import net.minecraft.storage.WriteView;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animatable.manager.AnimatableManager;
import software.bernie.geckolib.animatable.processing.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * The Tithe Collector, the burned court's roaming courtier (saved under the old id {@code fire_spirit}). It still
 * collects the king's tithe: it walks up to a player and holds out a gold dish. Handed a gold ingot, it drops it in
 * its coffer, bows and walks away; left unpaid until its patience runs out, or struck, it fights with the coffer.
 * It never takes anything itself, never picks items up, and never edits a block. {@link TitheRules} holds its rules.
 */
public class TitheCollectorEntity extends HostileEntity implements GeoEntity {
    private static final TrackedData<Byte> ACTION = DataTracker.registerData(TitheCollectorEntity.class, TrackedDataHandlerRegistry.BYTE);
    private static final TrackedData<Integer> ACTION_ID = DataTracker.registerData(TitheCollectorEntity.class, TrackedDataHandlerRegistry.INTEGER);
    private static final TrackedData<Boolean> SATED = DataTracker.registerData(TitheCollectorEntity.class, TrackedDataHandlerRegistry.BOOLEAN);
    private static final byte NONE = 0, ASK = 1, IMPATIENT = 2, ACCEPT = 3, SLAM = 4;
    private static final double MAX_WALK_PLAYBACK = 2.5;

    private static final String CLIP = "animation.tithe_collector.";
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop(CLIP + "idle");
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop(CLIP + "walk");
    private static final RawAnimation DEMAND = RawAnimation.begin().thenLoop(CLIP + "demand");
    private static final RawAnimation FIDGET = RawAnimation.begin().thenLoop(CLIP + "impatient");
    private static final RawAnimation TAKE = RawAnimation.begin().thenPlayAndHold(CLIP + "accept");
    private static final RawAnimation STRIKE = RawAnimation.begin().thenPlayAndHold(CLIP + "attack");
    private static final RawAnimation HURT = RawAnimation.begin().thenPlay(CLIP + "hurt");
    private static final RawAnimation DEATH = RawAnimation.begin().thenPlayAndHold(CLIP + "death");

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    /** The bow runs to completion independently of AI. The slam has its own clock in SlamGoal. */
    private int acceptTicks;
    /** Gold ingots in its coffer, dropped if it is killed. */
    private int paid;
    private int leaveTicks, quietUntil;
    private UUID payer;
    // Client animation bookkeeping.
    private int seenAction = -1, seenHurt;

    public TitheCollectorEntity(EntityType<? extends TitheCollectorEntity> type, World world) {
        super(type, world);
        this.experiencePoints = 10;
    }

    public static DefaultAttributeContainer.Builder createAttributes() {
        return HostileEntity.createHostileAttributes()
                .add(EntityAttributes.MAX_HEALTH, 30)
                .add(EntityAttributes.MOVEMENT_SPEED, .24)
                .add(EntityAttributes.ATTACK_DAMAGE, TitheRules.DAMAGE)
                .add(EntityAttributes.ARMOR, 4)
                .add(EntityAttributes.KNOCKBACK_RESISTANCE, .4)
                .add(EntityAttributes.FOLLOW_RANGE, 32);
    }

    @Override
    protected void initGoals() {
        goalSelector.add(0, new SwimGoal(this));
        goalSelector.add(1, new LeaveGoal());
        goalSelector.add(2, new SlamGoal());
        goalSelector.add(3, new AskGoal());
        goalSelector.add(6, new WanderAroundFarGoal(this, .7));
        goalSelector.add(7, new LookAtEntityGoal(this, PlayerEntity.class, 8));
        goalSelector.add(8, new LookAroundGoal(this));
        targetSelector.add(1, new RevengeGoal(this, TitheCollectorEntity.class));
    }

    @Override
    protected void initDataTracker(DataTracker.Builder builder) {
        super.initDataTracker(builder);
        builder.add(ACTION, NONE).add(ACTION_ID, 0).add(SATED, false);
    }

    // ── Actions shared with the client ──────────────────────────────────────

    private void play(byte action) {
        dataTracker.set(ACTION, action);
        dataTracker.set(ACTION_ID, dataTracker.get(ACTION_ID) + 1);
    }

    private void endAction() {
        dataTracker.set(ACTION, NONE);
    }

    private byte action() { return dataTracker.get(ACTION); }
    public boolean isSated() { return dataTracker.get(SATED); }
    public boolean isSlamming() { return action() == SLAM; }
    public boolean isAccepting() { return action() == ACCEPT; }
    boolean isAsking() { return action() == ASK || action() == IMPATIENT; }
    public int paidIngots() { return paid; }

    @Override
    public void tick() {
        super.tick();
        if (!isAlive()) return;
        if (!(getEntityWorld() instanceof ServerWorld world)) {
            // Ambient particles live entirely on the client. Only gameplay cues need a packet.
            if (!isInvisible()) {
                if (age % 9 == 0) getEntityWorld().addParticleClient(ParticleTypes.SMOKE,
                        getParticleX(.8), getY() + 1.5, getParticleZ(.8), 0, .015, 0);
                if (age % 37 == 0) getEntityWorld().addParticleClient(ParticleTypes.LAVA,
                        getParticleX(.6), getY() + .9, getParticleZ(.6), 0, .01, 0);
            }
            return;
        }
        LivingEntity target = getTarget();
        if (target != null && (!target.isAlive() || target.getEntityWorld() != world || !canTarget(target)
                || squaredDistanceTo(target) > 32 * 32)) endPursuit();
        if (isAccepting()) {
            accepting(world, acceptTicks++);
            if (acceptTicks >= TitheCollectorClips.ACCEPT + TitheRules.BLEND) endAction();
        } else if (isSated()) leaving(world);
    }

    // ── Being paid ──────────────────────────────────────────────────────────

    /** Only a player's own offer pays it: a gold ingot from their hand, used on it. */
    @Override
    protected ActionResult interactMob(PlayerEntity player, Hand hand) {
        ItemStack stack = player.getStackInHand(hand);
        if (stack.isEmpty() || !stack.isOf(Items.GOLD_INGOT)) return super.interactMob(player, hand);
        if (!TitheRules.canTake(isAlive(), isSated(), isSlamming(), isAccepting())) return ActionResult.PASS;
        if (!(getEntityWorld() instanceof ServerWorld world)) return ActionResult.SUCCESS;
        if (!player.isAlive() || player.isSpectator() || player.getEntityWorld() != world
                || !player.canInteractWithEntity(this, 0) || !canSee(player)) return ActionResult.PASS;
        int before = stack.getCount();
        stack.decrementUnlessCreative(1, player);
        paid = before - stack.getCount(); // Creative offers do not put a free ingot in the loot.
        payer = player.getUuid();
        dataTracker.set(SATED, true);
        endPursuit();
        face(player, 180);
        acceptTicks = 0;
        play(ACCEPT);
        sound(world, SoundEvents.ENTITY_VILLAGER_YES, 1, .6f);
        return ActionResult.SUCCESS_SERVER;
    }

    /** RevengeGoal remembers its own target and could otherwise resume a chase through the truce. */
    private void endPursuit() {
        targetSelector.getGoals().forEach(goal -> { if (goal.isRunning()) goal.stop(); });
        setTarget(null);
        setAttacker(null);
        getNavigation().stop();
    }

    /** The accept clip: the ingot rides the dish to the coffer, drops in, and it bows. */
    private void accepting(ServerWorld world, int tick) {
        if (tick == TitheRules.BLEND + TitheCollectorClips.ACCEPT_DROP) {
            world.playSound(null, getBlockPos(), SoundEvents.ITEM_ARMOR_EQUIP_GOLD.value(), SoundCategory.HOSTILE, 1, 1.5f);
            sound(world, SoundEvents.BLOCK_CHEST_CLOSE, .5f, 1.6f);
            Vec3d coffer = socket(TitheCollectorClips.OPENING);
            world.spawnParticles(ParticleTypes.WAX_ON, coffer.x, coffer.y, coffer.z, 5, .15, .1, .15, .5);
        }
    }

    /** Paid: it walks away, and crumbles to ash once nobody is near or it has walked long enough. */
    private void leaving(ServerWorld world) {
        leaveTicks++;
        if (leaveTicks >= TitheRules.LEAVE || (leaveTicks >= TitheRules.LEAVE_AT_LEAST && age % 10 == 0
                && world.getClosestPlayer(this, TitheRules.GONE) == null)) {
            world.spawnParticles(ParticleTypes.LARGE_SMOKE, getX(), getY() + 1, getZ(), 14, .3, .6, .3, .02);
            world.spawnParticles(ParticleTypes.ASH, getX(), getY() + 1, getZ(), 30, .4, .8, .4, .02);
            sound(world, SoundEvents.BLOCK_FIRE_EXTINGUISH, .5f, .8f);
            discard();
        }
    }

    @Override
    protected void dropEquipment(ServerWorld world, DamageSource source, boolean causedByPlayer) {
        super.dropEquipment(world, source, causedByPlayer);
        // Whatever it was paid spills out of the broken coffer.
        if (paid > 0) {
            dropStack(world, new ItemStack(Items.GOLD_INGOT, paid));
            paid = 0;
        }
    }

    // ── Asking ──────────────────────────────────────────────────────────────

    private boolean askable(PlayerEntity player) {
        return player.isAlive() && player.getEntityWorld() == getEntityWorld()
                && !player.isCreative() && !player.isSpectator() && canTarget(player);
    }

    private static boolean goldInHand(PlayerEntity player) {
        return player.getMainHandStack().isOf(Items.GOLD_INGOT) || player.getOffHandStack().isOf(Items.GOLD_INGOT);
    }

    /** Walks up to a player, holds out its dish and waits; silence long enough is a refusal. */
    private final class AskGoal extends Goal {
        private PlayerEntity asked;
        private int ticks, repath, outOfReach;
        private Vec3d origin;
        private boolean settled;

        AskGoal() { setControls(EnumSet.of(Control.MOVE, Control.LOOK)); }

        private boolean free() {
            return isAlive() && !isSated() && getTarget() == null && age >= quietUntil && action() != SLAM && action() != ACCEPT;
        }

        @Override
        public boolean canStart() {
            if (!free() || getRandom().nextInt(5) != 0) return false;
            PlayerEntity player = getEntityWorld().getClosestPlayer(getX(), getY(), getZ(), TitheRules.NOTICE,
                    e -> e instanceof PlayerEntity p && squaredDistanceTo(p) <= TitheRules.NOTICE * TitheRules.NOTICE
                            && askable(p) && getVisibilityCache().canSee(p));
            if (player == null) return false;
            asked = player;
            return true;
        }

        @Override
        public boolean shouldContinue() {
            return !settled && free() && asked != null && askable(asked) && outOfReach < TitheRules.OUT_OF_REACH
                    && asked.squaredDistanceTo(origin) < TitheRules.LET_GO * TitheRules.LET_GO
                    && squaredDistanceTo(asked) < TitheRules.LET_GO * TitheRules.LET_GO;
        }

        @Override
        public void start() {
            ticks = 0;
            repath = 0;
            outOfReach = 0;
            origin = getEntityPos();
            settled = false;
            play(ASK);
            if (getEntityWorld() instanceof ServerWorld world) sound(world, SoundEvents.ENTITY_VILLAGER_TRADE, 1, .6f);
        }

        @Override
        public void stop() {
            byte action = action();
            if (action == ASK || action == IMPATIENT) endAction();
            // Let go unpaid and unfought: it leaves everyone be for a while.
            if (!settled && !isSated() && getTarget() == null) quietUntil = age + TitheRules.ASK_AGAIN;
            getNavigation().stop();
            asked = null;
        }

        @Override public boolean shouldRunEveryTick() { return true; }

        @Override
        public void tick() {
            if (!(getEntityWorld() instanceof ServerWorld world) || !shouldContinue()) return;
            getLookControl().lookAt(asked, 30, 30);
            if (!TitheRules.offering(squaredDistanceTo(asked), getVisibilityCache().canSee(asked))) {
                outOfReach++;
                if (--repath <= 0) { repath = 10; getNavigation().startMovingTo(asked, 1.0); }
                return;
            }
            outOfReach = 0;
            getNavigation().stop();
            face(asked, 10);
            int previous = ticks;
            ticks = TitheRules.advance(ticks, goldInHand(asked));
            TitheRules.Mood now = TitheRules.mood(ticks);
            if (TitheRules.rattles(previous, ticks)) {
                // The coffer clinks and the dish glints: gold is wanted.
                world.playSound(null, getBlockPos(), SoundEvents.ITEM_ARMOR_EQUIP_GOLD.value(), SoundCategory.HOSTILE, .8f, now == TitheRules.Mood.IMPATIENT ? 1.1f : 1.5f);
                Vec3d dish = socket(TitheCollectorClips.DISH);
                world.spawnParticles(ParticleTypes.WAX_ON, dish.x, dish.y, dish.z, 3, .12, .05, .12, .3);
            }
            if (now == TitheRules.mood(previous)) return;
            if (now == TitheRules.Mood.IMPATIENT) {
                play(IMPATIENT);
                sound(world, SoundEvents.BLOCK_CHAIN_HIT, 1, .7f);
            } else if (now == TitheRules.Mood.REFUSED) {
                // No gold: it shakes its head, snaps the coffer up and fights.
                settled = true;
                endAction();
                sound(world, SoundEvents.ENTITY_VILLAGER_NO, 1.2f, .5f);
                setTarget(asked);
            }
        }
    }

    /** A paid collector turns its back and walks off. */
    private final class LeaveGoal extends Goal {
        private int repath;

        LeaveGoal() { setControls(EnumSet.of(Control.MOVE, Control.LOOK)); }

        @Override public boolean canStart() { return isSated() && (isAccepting() || getTarget() == null); }
        @Override public boolean shouldContinue() { return canStart(); }
        @Override public void start() { repath = 0; }
        @Override public void stop() { getNavigation().stop(); }

        @Override
        public void tick() {
            if (isAccepting()) { getNavigation().stop(); return; }
            if (--repath > 0) return;
            repath = getNavigation().isIdle() ? 12 : 40;
            PlayerEntity from = payer != null ? getEntityWorld().getPlayerByUuid(payer) : null;
            if (from == null) from = getEntityWorld().getClosestPlayer(TitheCollectorEntity.this, 32);
            Vec3d away = from == null ? NoPenaltyTargeting.find(TitheCollectorEntity.this, 16, 7)
                    : NoPenaltyTargeting.findFrom(TitheCollectorEntity.this, 16, 7, from.getEntityPos());
            if (away != null) getNavigation().startMovingTo(away.x, away.y, away.z, .9);
        }
    }

    // ── The coffer slam ─────────────────────────────────────────────────────

    /**
     * Chases its target, then plants and whirls the coffer overhead on its chain. It turns to follow until the aim
     * locks with the coffer swung behind it, then brings it down over the top in front.
     */
    private final class SlamGoal extends Goal {
        private int tick = -1, repath, readyAge, unseen;
        private Vec3d landing;
        private float lockedYaw;

        SlamGoal() { setControls(EnumSet.of(Control.MOVE, Control.LOOK)); }

        private boolean valid(LivingEntity target) {
            return target != null && target.isAlive() && target.getEntityWorld() == getEntityWorld() && canTarget(target);
        }

        // A paid collector struck afterwards still fights back.
        @Override public boolean canStart() { return valid(getTarget()) && action() != ACCEPT; }
        @Override public boolean shouldContinue() { return tick >= 0 || canStart(); }
        @Override public boolean shouldRunEveryTick() { return true; }
        @Override public void start() { tick = -1; repath = unseen = 0; setAttacking(true); }

        @Override
        public void stop() {
            if (tick >= 0 && isSlamming()) endAction();
            tick = -1;
            landing = null;
            setAttacking(false);
            getNavigation().stop();
        }

        @Override
        public void tick() {
            if (!(getEntityWorld() instanceof ServerWorld world)) return;
            LivingEntity target = getTarget();
            if (tick >= 0) {
                tick++;
                if (tick < TitheRules.COMMIT && valid(target) && getVisibilityCache().canSee(target))
                    face(target, TitheRules.TURN, TitheRules.slamAim());
                if (tick == TitheRules.COMMIT) {
                    // The last clack marks the moment the coffer stops tracking. Sparks mark the rim of its reach.
                    sound(world, SoundEvents.BLOCK_CHAIN_HIT, 1.1f, 1.6f);
                    lockedYaw = bodyYaw;
                    landing = socket(TitheCollectorClips.COFFER);
                    for (int i = 0; i < 12; i++) {
                        double angle = i * Math.PI / 6;
                        world.spawnParticles(ParticleTypes.SMALL_FLAME, landing.x + Math.cos(angle) * TitheRules.SLAM_RADIUS,
                                getY() + .12, landing.z + Math.sin(angle) * TitheRules.SLAM_RADIUS, 1, 0, 0, 0, 0);
                    }
                }
                if (landing != null) {
                    setYaw(lockedYaw); setBodyYaw(lockedYaw); setHeadYaw(lockedYaw);
                    if (tick == TitheRules.HIT && socket(TitheCollectorClips.COFFER).distanceTo(landing) <= TitheRules.DISRUPT)
                        slam(world, landing);
                }
                windupSounds(world, tick);
                if (tick >= TitheRules.BUSY) {
                    tick = -1;
                    landing = null;
                    readyAge = age + TitheRules.REST;
                    endAction();
                }
                return;
            }
            if (!valid(target)) return;
            boolean seen = getVisibilityCache().canSee(target);
            if (seen) unseen = 0;
            else if (++unseen >= TitheRules.OUT_OF_REACH) {
                endPursuit();
                quietUntil = age + TitheRules.ASK_AGAIN;
                return;
            }
            getLookControl().lookAt(target, 30, 30);
            if (seen && gapTo(target) <= TitheRules.START_GAP && Math.abs(target.getY() - getY()) < 2) {
                getNavigation().stop();
                if (age < readyAge) return;
                tick = 0;
                play(SLAM);
                sound(world, SoundEvents.ITEM_ARMOR_EQUIP_CHAIN.value(), 1.2f, .7f);
                return;
            }
            if (--repath <= 0) {
                repath = getNavigation().startMovingTo(target, 1.15) ? 4 + getRandom().nextInt(7) : 16;
            }
        }
    }

    /** The whirl is heard as well as seen: the chain whips round faster each turn. */
    private void windupSounds(ServerWorld world, int tick) {
        int clip = tick - TitheRules.BLEND;
        if (clip == 6 || clip == 11 || clip == 14) sound(world, SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, .8f, .5f + clip * .03f);
    }

    /** The coffer lands: everything near it is struck, burned briefly and shoved away. */
    private void slam(ServerWorld world, Vec3d at) {
        sound(world, SoundEvents.BLOCK_ANVIL_LAND, .7f, .75f);
        world.playSound(null, BlockPos.ofFloored(at), SoundEvents.ITEM_ARMOR_EQUIP_GOLD.value(), SoundCategory.HOSTILE, 1, .8f);
        BlockState ground = world.getBlockState(BlockPos.ofFloored(at.x, getY() - .5, at.z));
        if (!ground.isAir())
            world.spawnParticles(new BlockStateParticleEffect(ParticleTypes.BLOCK, ground), at.x, getY() + .1, at.z, 18, .5, .05, .5, .1);
        world.spawnParticles(new ItemStackParticleEffect(ParticleTypes.ITEM, new ItemStack(Items.GOLD_NUGGET)), at.x, at.y + .2, at.z, 6, .2, .1, .2, .15);
        boolean scorched = false;
        float damage = (float) getAttributeValue(EntityAttributes.ATTACK_DAMAGE);
        double reach = TitheRules.SLAM_RADIUS;
        for (LivingEntity e : world.getEntitiesByClass(LivingEntity.class, new Box(at, at).expand(reach + 1), this::hittable)) {
            if (distance(e.getBoundingBox(), at) > reach || !canSee(e)) continue;
            if (!e.damage(world, getDamageSources().mobAttack(this), damage)) continue;
            Vec3d push = new Vec3d(e.getX() - at.x, 0, e.getZ() - at.z);
            if (push.lengthSquared() < 1e-4) push = getRotationVector().multiply(1, 0, 1);
            push = push.normalize();
            double resist = 1 - e.getAttributeValue(EntityAttributes.KNOCKBACK_RESISTANCE);
            e.addVelocity(push.x * TitheRules.SHOVE * resist, TitheRules.LIFT * resist, push.z * TitheRules.SHOVE * resist);
            e.velocityModified = true;
            e.setOnFireFor(TitheRules.BURN);
            scorched = true;
            airRing(world, e.getEntityPos().add(0, e.getHeight() * .55, 0), push);
            setAttacking(true);
            onAttacking(e);
        }
        if (scorched) sound(world, ModSounds.ENTITY_FIRE_SPIRIT_SCORCH, .65f, .9f);
    }

    /** The house style for force: a white ring of air round the shove, in the air at the struck body. */
    private static void airRing(ServerWorld world, Vec3d centre, Vec3d direction) {
        Vec3d side = direction.crossProduct(new Vec3d(0, 1, 0)).normalize();
        Vec3d up = side.crossProduct(direction).normalize();
        for (int i = 0; i < 16; i++) {
            double a = i * Math.PI / 8, c = Math.cos(a), s = Math.sin(a);
            Vec3d spoke = side.multiply(c).add(up.multiply(s));
            Vec3d p = centre.add(spoke.multiply(.45));
            Vec3d v = spoke.multiply(.12).add(direction.multiply(.18));
            world.spawnParticles(ParticleTypes.CLOUD, p.x, p.y, p.z, 0, v.x, v.y, v.z, 1);
        }
    }

    /** Who the slam may hurt: players it could fight and whatever it is fighting, never another collector. */
    private boolean hittable(LivingEntity e) {
        if (e == this || !e.isAlive() || e instanceof TitheCollectorEntity || isTeammate(e)) return false;
        if (e instanceof PlayerEntity player) return askable(player);
        return e == getTarget();
    }

    // ── Geometry ────────────────────────────────────────────────────────────

    /** A point on the body in blocks (right, up, forward), following the body yaw. */
    private Vec3d socket(double[] offset) {
        double yaw = Math.toRadians(bodyYaw), sin = Math.sin(yaw), cos = Math.cos(yaw);
        return new Vec3d(getX() - cos * offset[0] - sin * offset[2], getY() + offset[1], getZ() - sin * offset[0] + cos * offset[2]);
    }

    private static double distance(Box box, Vec3d p) {
        double x = p.x - MathHelper.clamp(p.x, box.minX, box.maxX);
        double y = p.y - MathHelper.clamp(p.y, box.minY, box.maxY);
        double z = p.z - MathHelper.clamp(p.z, box.minZ, box.maxZ);
        return Math.sqrt(x * x + y * y + z * z);
    }

    private double gapTo(LivingEntity target) {
        return Math.max(0, Math.hypot(target.getX() - getX(), target.getZ() - getZ()) - (getWidth() + target.getWidth()) / 2);
    }

    private void face(Entity target, float maxTurn) { face(target, maxTurn, 0); }

    /** Turns the whole body toward the target, offset clockwise by the given degrees. */
    private void face(Entity target, float maxTurn, float offset) {
        float want = (float) Math.toDegrees(Math.atan2(target.getZ() - getZ(), target.getX() - getX())) - 90 + offset;
        float yaw = MathHelper.stepUnwrappedAngleTowards(getYaw(), want, maxTurn);
        setYaw(yaw); setBodyYaw(yaw); setHeadYaw(yaw);
    }

    private void sound(ServerWorld world, SoundEvent event, float volume, float pitch) {
        world.playSound(null, getX(), getY(), getZ(), event, SoundCategory.HOSTILE, volume, pitch);
    }

    // ── Body ────────────────────────────────────────────────────────────────

    @Override public boolean isFireImmune() { return true; }
    @Override public boolean canPickUpLoot() { return false; }

    @Override
    public boolean damage(ServerWorld world, DamageSource source, float amount) {
        if (source.isIn(DamageTypeTags.IS_FIRE)) return false;
        boolean hurt = super.damage(world, source, amount);
        // Struck while asking: that is an answer.
        if (hurt && source.getAttacker() instanceof PlayerEntity player && askable(player) && !isSated()) setTarget(player);
        return hurt;
    }

    @Override public boolean isPushable() { return action() != SLAM && super.isPushable(); }

    /** The death clip lays the body down before it falls to ash. */
    @Override
    protected void updatePostDeath() {
        if (++deathTime >= TitheCollectorClips.DEATH + 6 && getEntityWorld() instanceof ServerWorld world && !isRemoved()) {
            world.sendEntityStatus(this, EntityStatuses.ADD_DEATH_PARTICLES);
            world.spawnParticles(ParticleTypes.ASH, getX(), getY() + .3, getZ(), 40, .6, .3, .6, .02);
            world.spawnParticles(ParticleTypes.LARGE_SMOKE, getX(), getY() + .3, getZ(), 8, .5, .2, .5, .02);
            remove(RemovalReason.KILLED);
        }
    }

    @Override protected SoundEvent getAmbientSound() { return ModSounds.ENTITY_FIRE_SPIRIT_AMBIENT; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return ModSounds.ENTITY_FIRE_SPIRIT_HURT; }
    @Override protected SoundEvent getDeathSound() { return ModSounds.ENTITY_FIRE_SPIRIT_DEATH; }
    @Override public int getMinAmbientSoundDelay() { return 200; }
    @Override protected void playStepSound(BlockPos pos, BlockState state) { playSound(SoundEvents.BLOCK_CHAIN_STEP, .35f, .8f); }

    @Override
    protected void writeCustomData(WriteView view) {
        super.writeCustomData(view);
        view.putInt("TithePaid", paid);
        view.putBoolean("TitheSated", isSated());
        view.putInt("TitheLeaving", leaveTicks);
    }

    @Override
    protected void readCustomData(ReadView view) {
        super.readCustomData(view);
        // The old flying spirit saved NoGravity after moving. Every Collector writes TithePaid,
        // even at zero. Require a saved UUID so a new summon can still request NoGravity.
        var savedPayment = view.getOptionalInt("TithePaid");
        if (savedPayment.isEmpty() && hasNoGravity() && view.getOptionalIntArray(Entity.UUID_KEY).isPresent()) {
            setNoGravity(false);
            fallDistance = 0;
        }
        paid = Math.clamp(savedPayment.orElse(0), 0, 1);
        dataTracker.set(SATED, paid > 0 || view.getBoolean("TitheSated", false));
        leaveTicks = Math.clamp(view.getInt("TitheLeaving", 0), 0, TitheRules.LEAVE);
    }

    // ── GeckoLib ────────────────────────────────────────────────────────────

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new PacedController("body", test -> {
            test.controller().transitionLength(TitheRules.BLEND);
            test.setControllerSpeed(1);
            if (isDead()) return test.setAndContinue(DEATH);
            byte action = action();
            if (action == SLAM || action == ACCEPT) {
                int id = dataTracker.get(ACTION_ID);
                if (id != seenAction) { seenAction = id; test.controller().forceAnimationReset(); }
                return test.setAndContinue(action == SLAM ? STRIKE : TAKE);
            }
            if (action == ASK || action == IMPATIENT) {
                if (!test.isMoving()) return test.setAndContinue(action == ASK ? DEMAND : FIDGET);
            }
            if (!test.isMoving()) return test.setAndContinue(IDLE);
            // Limb speed is 4x blocks/tick moved; the walk is played at travel speed over its stride.
            test.setControllerSpeed((float) MathHelper.clamp(limbAnimator.getSpeed() * 5 / TitheCollectorClips.STRIDE, .3, MAX_WALK_PLAYBACK));
            return test.setAndContinue(WALK);
        }));
        // A flinch over whatever else is playing: the hurt clip moves only its own bone.
        controllers.add(new AnimationController<TitheCollectorEntity>("flinch", 0, test -> {
            if (isDead() || hurtTime <= 0) { seenHurt = 0; return PlayState.STOP; }
            if (hurtTime > seenHurt) test.controller().forceAnimationReset();
            seenHurt = hurtTime;
            return test.setAndContinue(HURT);
        }));
    }

    @Override public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }

    /**
     * GeckoLib multiplies the whole elapsed time by the current speed, so a changing walk speed would jump the pose.
     * This controller accumulates time at each frame's speed instead (as the Hollow undead's does).
     */
    private static final class PacedController extends AnimationController<TitheCollectorEntity> {
        private double lastTick, elapsed;

        PacedController(String name, AnimationStateHandler<TitheCollectorEntity> handler) { super(name, TitheRules.BLEND, handler); }

        @Override
        protected double adjustTick(double tick) {
            if (shouldResetTick) {
                if (getAnimationState() != State.STOPPED) tickOffset = tick;
                shouldResetTick = false;
                lastTick = tick;
                elapsed = 0;
                return 0;
            }
            elapsed += animationSpeed * Math.max(tick - lastTick, 0);
            lastTick = tick;
            return elapsed;
        }
    }
}
