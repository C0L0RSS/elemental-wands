package com.anton.elementalwands.greed;

import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.ai.NoPenaltyTargeting;
import net.minecraft.entity.ai.goal.ActiveTargetGoal;
import net.minecraft.entity.ai.goal.Goal;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.mob.PathAwareEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/** The goals greed adds beside a mob's own. Which mob gets which is decided in {@link GreedMobs#apply}. */
final class GreedGoals {
    private GreedGoals() {}

    /** The mob's own attack, or 0 for a mob that has none (a cow). */
    static double ownAttack(PathAwareEntity mob) {
        return mob.getAttributes().hasAttribute(EntityAttributes.ATTACK_DAMAGE) ? mob.getAttributeBaseValue(EntityAttributes.ATTACK_DAMAGE) : 0;
    }

    static boolean fair(LivingEntity target) {
        return target != null && target.isAlive() && !(target instanceof PlayerEntity p && (p.isCreative() || p.isSpectator()));
    }

    // ---- Touched --------------------------------------------------------------------------------------

    /** Touched: drawn to anything lying free nearby; walks over and keeps it. Paid by whoever threw it. */
    static final class GrabLoot extends Goal {
        private final PathAwareEntity mob;
        private ItemEntity item;
        private int ticks;

        GrabLoot(PathAwareEntity mob) { this.mob = mob; setControls(EnumSet.of(Control.MOVE, Control.LOOK)); }

        @Override public boolean canStart() {
            if ((mob.age + mob.getId()) % 10 != 0 || GreedHoard.full(mob)) return false;
            double r = GreedRules.LOOT_SIGHT;
            List<ItemEntity> items = mob.getEntityWorld().getEntitiesByClass(ItemEntity.class, mob.getBoundingBox().expand(r, 3, r), GreedHoard::wants);
            item = items.stream().min(Comparator.comparingDouble(mob::squaredDistanceTo)).orElse(null);
            return item != null;
        }

        @Override public boolean shouldContinue() {
            return GreedHoard.wants(item) && ticks < 200 && !GreedHoard.full(mob) && mob.squaredDistanceTo(item) < 256;
        }

        @Override public void start() { ticks = 0; walkToDrop(); }
        @Override public void stop() { item = null; mob.getNavigation().stop(); }
        @Override public boolean shouldRunEveryTick() { return true; }

        private void walkToDrop() {
            // The entity overload stops one block short. A drop at the far edge can still be out of reach.
            mob.getNavigation().startMovingTo(item.getX(), item.getY(), item.getZ(), 0, 1.15);
        }

        @Override public void tick() {
            ticks++;
            if (item == null) return;
            mob.getLookControl().lookAt(item, 30, 30);
            double reach = 1.1 + mob.getWidth() * .5;
            if (mob.squaredDistanceTo(item) < reach * reach) {
                var payer = item.getOwner();
                if (GreedHoard.take(mob, item) && payer instanceof PlayerEntity p) GreedMobs.bribe(mob, p);
                item = null;
                return;
            }
            if (ticks % 10 == 0) walkToDrop();
        }
    }

    /** Touched creeper and zombie: never pick a fight (and so the creeper never lights up). */
    static final class Pacified extends Goal {
        private final PathAwareEntity mob;
        Pacified(PathAwareEntity mob) { this.mob = mob; setControls(EnumSet.of(Control.TARGET)); }
        @Override public boolean canStart() { return true; }
        @Override public boolean shouldContinue() { return true; }
        @Override public boolean shouldRunEveryTick() { return true; }
        @Override public void tick() { if (mob.getTarget() != null) mob.setTarget(null); }
        @Override public void start() { mob.setTarget(null); }
    }

    /** Touched creeper: trails the nearest player at a polite distance, waiting for them to drop something. */
    static final class Shadow extends Goal {
        private final PathAwareEntity mob;
        private PlayerEntity player;

        Shadow(PathAwareEntity mob) { this.mob = mob; setControls(EnumSet.of(Control.MOVE, Control.LOOK)); }

        @Override public boolean canStart() {
            if ((mob.age + mob.getId()) % 20 != 0 || GreedHoard.full(mob)) return false;
            player = mob.getEntityWorld().getClosestPlayer(mob, 12);
            return fair(player) && mob.squaredDistanceTo(player) > 16;
        }

        @Override public boolean shouldContinue() {
            return fair(player) && mob.squaredDistanceTo(player) < 400 && !GreedHoard.full(mob);
        }

        @Override public void stop() { player = null; mob.getNavigation().stop(); }
        @Override public boolean shouldRunEveryTick() { return true; }

        @Override public void tick() {
            mob.getLookControl().lookAt(player, 20, 20);
            if (mob.squaredDistanceTo(player) < 9) mob.getNavigation().stop();
            else if (mob.age % 10 == 0) mob.getNavigation().startMovingTo(player, .9);
        }
    }

    /** Touched zombie: with loot in hand it runs from any player who comes close, instead of fighting. */
    static final class RunWithLoot extends Goal {
        private final PathAwareEntity mob;
        private PlayerEntity player;

        RunWithLoot(PathAwareEntity mob) { this.mob = mob; setControls(EnumSet.of(Control.MOVE)); }

        @Override public boolean canStart() {
            if (GreedHoard.of(mob).isEmpty()) return false;
            player = mob.getEntityWorld().getClosestPlayer(mob, GreedRules.SNATCH_FLEE_RANGE);
            if (!fair(player)) return false;
            Vec3d away = NoPenaltyTargeting.findFrom(mob, 16, 7, player.getEntityPos());
            return away != null && mob.getNavigation().startMovingTo(away.x, away.y, away.z, 1.45);
        }

        @Override public boolean shouldContinue() { return !mob.getNavigation().isIdle(); }
        @Override public void stop() { player = null; }
    }

    // ---- Covered and taken ----------------------------------------------------------------------------

    /** Covered: hunts players, whatever its kind. */
    static final class HuntPlayers extends ActiveTargetGoal<PlayerEntity> {
        HuntPlayers(PathAwareEntity mob) { super(mob, PlayerEntity.class, true); }
    }

    /** The chase owns the jaws. Switching to a second goal would wait for another goal-selection pass. */
    static final class WildCharge extends Goal {
        private final PathAwareEntity mob;
        private final int level;
        private final GreedRules.Bite timing;
        private LivingEntity victim;
        private long recoverUntil, readyAt;
        private int swerve;

        WildCharge(PathAwareEntity mob, int level) {
            this.mob = mob;
            this.level = level;
            timing = GreedRules.bite(level);
            setControls(EnumSet.of(Control.MOVE, Control.LOOK));
        }

        private boolean pursuing(LivingEntity target) {
            return fair(target) && target.getEntityWorld() == mob.getEntityWorld() && mob.squaredDistanceTo(target) < 32 * 32;
        }

        @Override public boolean canStart() { return pursuing(mob.getTarget()); }
        @Override public boolean shouldContinue() {
            return mob.isAlive() && (mob.getEntityWorld().getTime() < recoverUntil || canStart());
        }
        @Override public boolean shouldRunEveryTick() { return true; }
        @Override public void start() { swerve = 0; mob.setAttacking(true); }

        @Override public void stop() {
            mob.getNavigation().stop();
            mob.setAttacking(false);
            mob.removeAttached(GreedContent.BITE);
            victim = null;
        }

        @Override public void tick() {
            long now = mob.getEntityWorld().getTime();
            if (now < recoverUntil) {
                mob.getNavigation().stop();
                return;
            }
            LivingEntity target = mob.getTarget();
            if (!pursuing(target)) {
                mob.getNavigation().stop();
                mob.removeAttached(GreedContent.BITE);
                victim = null;
                return;
            }
            if (target != victim) {
                victim = target;
                swerve = 0;
                mob.setAttached(GreedContent.BITE, new GreedContent.BitePose(now, false));
                mob.getEntityWorld().playSound(null, mob.getX(), mob.getY(), mob.getZ(),
                        SoundEvents.ENTITY_FOX_AGGRO, SoundCategory.HOSTILE, .75f, level == GreedRules.TAKEN ? .55f : .8f);
            }

            var random = mob.getRandom();
            mob.getLookControl().lookAt(target, 30, 30);
            double d = Math.sqrt(mob.squaredDistanceTo(target));
            // A path ends at a block center. Steer the last step by jaw reach so a recharging mob
            // follows a retreating player but does not keep walking through a stationary one.
            if (d < 2 && Math.abs(target.getY() - mob.getY()) < .6 && mob.canSee(target)) {
                double gap = GreedRules.biteGap(target.getX() - mob.getX(), target.getZ() - mob.getZ(),
                        mob.getWidth(), target.getWidth());
                double speed = timing.approachSpeed(gap, now >= readyAt);
                mob.getNavigation().stop();
                if (speed > 0) mob.getMoveControl().moveTo(target.getX(), target.getY(), target.getZ(), speed);
                swerve = 0;
            } else if (--swerve <= 0 || (d <= 4 && swerve > 4)) {
                // Veer on the approach, then steer directly at the moving target for the last few blocks.
                swerve = d <= 4 ? 4 : 8 + random.nextInt(10);
                Vec3d goal = target.getEntityPos();
                if (d > 4) {
                    double side = (random.nextDouble() * 2 - 1) * Math.min(2.5, d * .4);
                    Vec3d to = goal.subtract(mob.getEntityPos());
                    goal = goal.add(new Vec3d(-to.z, 0, to.x).normalize().multiply(side));
                }
                mob.getNavigation().startMovingTo(goal.x, goal.y, goal.z, 0, GreedRules.CHARGE_SPEED);
            }
            if (d > 3 && mob.isOnGround() && random.nextInt(40) == 0) mob.getJumpControl().setActive();
        }

        /** Check the positions after travel, on the tick the mob reaches the player. */
        void afterMovement(ServerWorld world) {
            if (victim == null || mob.isAiDisabled() || victim != mob.getTarget() || !pursuing(victim)
                    || world.getTime() < readyAt) return;
            float yaw = mob.getHeadYaw();
            if (!GreedRules.biteHits(timing, victim.getX() - mob.getX(), victim.getY() - mob.getY(),
                    victim.getZ() - mob.getZ(), yaw, mob.getWidth(), victim.getWidth()) || !mob.canSee(victim)) return;

            LivingEntity hit = victim;
            victim = null;
            long now = world.getTime();
            recoverUntil = now + timing.recover();
            readyAt = now + timing.interval();
            mob.getNavigation().stop();
            mob.setAttached(GreedContent.BITE, new GreedContent.BitePose(now, true));
            world.playSound(null, mob.getX(), mob.getY(), mob.getZ(),
                    SoundEvents.ENTITY_FOX_BITE, SoundCategory.HOSTILE, 1.25f, level == GreedRules.TAKEN ? .65f : .9f);
            float damage = (float) GreedRules.biteDamage(level, ownAttack(mob));
            if (hit.damage(world, mob.getDamageSources().mobAttack(mob), damage)) {
                float rad = yaw * MathHelper.RADIANS_PER_DEGREE;
                hit.takeKnockback(timing.knockback(), MathHelper.sin(rad), -MathHelper.cos(rad));
                mob.onAttacking(hit);
            }
        }
    }
}
