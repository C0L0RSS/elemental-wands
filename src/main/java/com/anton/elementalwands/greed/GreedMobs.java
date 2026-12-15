package com.anton.elementalwands.greed;

import com.anton.elementalwands.mixin.GreedGoalsAccessor;
import com.anton.elementalwands.registry.ModItems;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.ai.goal.Goal;
import net.minecraft.entity.ai.goal.GoalSelector;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.mob.CreeperEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.PathAwareEntity;
import net.minecraft.entity.mob.WaterCreatureEntity;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.entity.passive.PigEntity;
import net.minecraft.entity.passive.TameableEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.world.GameRules;

/**
 * Drives infected mobs on the server: gives each the goals and speed its level calls for when it enters the world or
 * its level changes, ticks what goals cannot do, spills hoards and rolls shards. Loaded infected mobs are kept in
 * {@link #ACTIVE}, so nothing here costs anything while none is near a player.
 */
public final class GreedMobs {
    private GreedMobs() {}

    private static final Identifier SPEED = Identifier.of("elementalwands", "greed_speed");

    /** The goals greed gave each loaded mob, so a level change can take exactly those away again. */
    private record Given(List<Goal> goals, List<Goal> targets, GreedGoals.WildCharge charge) {}
    private static final Map<MobEntity, Given> ACTIVE = new WeakHashMap<>();
    /** Players who paid a touched mob (it took an item they threw), and until which world tick. Not saved. */
    private static final Map<MobEntity, Map<UUID, Long>> BRIBES = new WeakHashMap<>();
    /** When each player last had a shard from an infected mob (overworld time). Not saved. */
    private static final Map<UUID, Long> SHARD_DROPS = new HashMap<>();

    // ---- Who can carry it -----------------------------------------------------------------------------

    public static boolean canCarry(LivingEntity entity) {
        if (!(entity instanceof MobEntity mob)) return false;
        String id = Registries.ENTITY_TYPE.getId(mob.getType()).toString();
        boolean walker = mob instanceof PathAwareEntity && !(mob instanceof WaterCreatureEntity);
        boolean tamed = mob instanceof TameableEntity pet && pet.isTamed()
                || mob instanceof net.minecraft.entity.passive.AbstractHorseEntity horse && horse.isTame();
        return GreedRules.canCarry(id, walker, tamed);
    }

    /** Brain-driven mobs (villagers, piglins, goats…) keep a brain with memories; goal-driven mobs have none. */
    public static boolean brainDriven(MobEntity mob) { return !mob.getBrain().getMemories().isEmpty(); }

    public static int maxLevel(MobEntity mob) { return GreedRules.maxLevel(brainDriven(mob)); }

    public static int level(Entity entity) {
        Integer level = entity.getAttached(GreedContent.LEVEL);
        return level == null ? GreedRules.NONE : level;
    }

    /** Sets a mob's level, capped at what it can carry, and gives it that level's behaviour. Returns the level set. */
    public static int setLevel(MobEntity mob, int level) {
        if (!canCarry(mob)) level = GreedRules.NONE;
        level = Math.clamp(level, GreedRules.NONE, maxLevel(mob));
        if (level == GreedRules.NONE) mob.removeAttached(GreedContent.LEVEL);
        else mob.setAttached(GreedContent.LEVEL, level);
        mob.removeAttached(GreedContent.BITE);
        if (mob.getEntityWorld() instanceof ServerWorld) apply(mob);
        return level;
    }

    // ---- Giving and taking behaviour ------------------------------------------------------------------

    /** Brings a loaded mob's goals and speed in line with its level. Safe to call again. */
    static void apply(MobEntity mob) {
        int level = level(mob);
        Given given = ACTIVE.remove(mob);
        GreedGoalsAccessor ai = (GreedGoalsAccessor) mob;
        if (given != null) {
            for (Goal g : given.goals()) ai.elementalwands$goals().remove(g);
            for (Goal g : given.targets()) ai.elementalwands$targets().remove(g);
        }
        EntityAttributeInstance speed = mob.getAttributeInstance(EntityAttributes.MOVEMENT_SPEED);
        if (speed != null) {
            speed.removeModifier(SPEED);
            double bonus = GreedRules.speedBonus(level);
            if (bonus > 0) speed.addTemporaryModifier(new EntityAttributeModifier(SPEED, bonus, EntityAttributeModifier.Operation.ADD_MULTIPLIED_BASE));
        }
        if (level == GreedRules.NONE) {
            if (given != null && mob instanceof net.minecraft.entity.passive.MerchantEntity merchant) GreedQuirks.cured(merchant);
            // A pet must never need to be killed to get its hoard back. This also covers reload and conversion.
            if (mob.getEntityWorld() instanceof ServerWorld world) GreedHoard.spill(mob, world);
            return;
        }
        List<Goal> goals = new ArrayList<>(), targets = new ArrayList<>();
        GreedGoals.WildCharge charge = null;
        if (mob instanceof PathAwareEntity walker && !brainDriven(mob)) {
            if (GreedRules.wild(level)) {
                charge = new GreedGoals.WildCharge(walker, level);
                goals.add(add(ai.elementalwands$goals(), -1, charge));
                targets.add(add(ai.elementalwands$targets(), 0, new GreedGoals.HuntPlayers(walker)));
            } else {
                boolean pacified = mob instanceof CreeperEntity || mob instanceof ZombieEntity;
                if (pacified) targets.add(add(ai.elementalwands$targets(), 0, new GreedGoals.Pacified(walker)));
                if (mob instanceof ZombieEntity) goals.add(add(ai.elementalwands$goals(), 0, new GreedGoals.RunWithLoot(walker)));
                goals.add(add(ai.elementalwands$goals(), 1, new GreedGoals.GrabLoot(walker)));
                if (mob instanceof CreeperEntity) goals.add(add(ai.elementalwands$goals(), 2, new GreedGoals.Shadow(walker)));
                if (mob instanceof PigEntity) goals.add(add(ai.elementalwands$goals(), 3,
                        new net.minecraft.entity.ai.goal.TemptGoal(walker, 1.2, GreedMobs::gold, false)));
            }
        }
        ACTIVE.put(mob, new Given(goals, targets, charge));
    }

    private static Goal add(GoalSelector selector, int priority, Goal goal) {
        selector.add(priority, goal);
        return goal;
    }

    /** What a touched pig follows instead of a carrot. */
    static boolean gold(ItemStack stack) {
        return stack.isIn(ItemTags.PIGLIN_LOVED) || stack.isOf(ModItems.SHARD);
    }

    // ---- Bribes ---------------------------------------------------------------------------------------

    static void bribe(MobEntity mob, PlayerEntity payer) {
        BRIBES.computeIfAbsent(mob, m -> new HashMap<>())
                .put(payer.getUuid(), mob.getEntityWorld().getTime() + GreedRules.BRIBE_TICKS);
    }

    static boolean bribed(MobEntity mob, Entity target) {
        Map<UUID, Long> paid = BRIBES.get(mob);
        if (paid == null || target == null) return false;
        Long until = paid.get(target.getUuid());
        return until != null && until > mob.getEntityWorld().getTime();
    }

    // ---- Events ---------------------------------------------------------------------------------------

    static void init() {
        ServerEntityEvents.ENTITY_LOAD.register((entity, world) -> {
            if (!(entity instanceof MobEntity mob)) return;
            for (String tag : List.copyOf(mob.getCommandTags())) {
                if (!tag.startsWith(GreedSpread.PENDING)) continue;
                mob.removeCommandTag(tag);
                try { setLevel(mob, Integer.parseInt(tag.substring(GreedSpread.PENDING.length()))); }
                catch (NumberFormatException ignored) {}
                return;
            }
            if (level(mob) > 0 || !GreedHoard.of(mob).isEmpty()) {
                if (level(mob) > 0 && !canCarry(mob)) mob.removeAttached(GreedContent.LEVEL);
                apply(mob);
            }
        });
        ServerEntityEvents.ENTITY_UNLOAD.register((entity, world) -> {
            if (!(entity instanceof MobEntity mob) || ACTIVE.remove(mob) == null && GreedHoard.of(mob).isEmpty()) return;
            // Removed for good without dying (peaceful difficulty, a discard): nothing it took may vanish with it.
            Entity.RemovalReason why = mob.getRemovalReason();
            if (why == Entity.RemovalReason.DISCARDED || why == Entity.RemovalReason.KILLED) GreedHoard.spill(mob, world);
        });
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (!(entity instanceof MobEntity mob) || !(mob.getEntityWorld() instanceof ServerWorld world)) return;
            GreedHoard.spill(mob, world);
            int level = level(mob);
            if (level > 0 && world.getGameRules().getBoolean(GameRules.DO_MOB_LOOT)
                    && source.getAttacker() instanceof PlayerEntity killer
                    && mob.getRandom().nextDouble() < GreedRules.shardChance(level)) {
                // One per player per rest, so a mob farm is not a shard farm.
                long now = world.getServer().getOverworld().getTime();
                if (GreedRules.shardRested(now, SHARD_DROPS.get(killer.getUuid()))) {
                    SHARD_DROPS.put(killer.getUuid(), now);
                    mob.dropStack(world, new ItemStack(ModItems.SHARD));
                }
            }
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            ACTIVE.clear();
            BRIBES.clear();
            SHARD_DROPS.clear();
        });
        ServerLivingEntityEvents.MOB_CONVERSION.register((from, to, context) -> {
            // The hoard is moved here so the old body cannot spill it too.
            List<ItemStack> hoard = from.removeAttached(GreedContent.HOARD);
            if (hoard != null && !hoard.isEmpty()) {
                to.setAttached(GreedContent.HOARD, hoard);
                to.setPersistent();
            }
            // The level is set here too, whichever order Fabric's own copy runs in, so the new body gets its goals
            // and is capped at what it can carry (a touched villager struck by lightning becomes a touched witch).
            int level = level(from);
            if (level > 0 || !GreedHoard.of(to).isEmpty()) setLevel(to, level);
            ACTIVE.remove(from);
        });
        ServerTickEvents.END_WORLD_TICK.register(GreedMobs::tick);
    }

    private static void tick(ServerWorld world) {
        if (ACTIVE.isEmpty()) return;
        for (MobEntity mob : List.copyOf(ACTIVE.keySet())) {
            if (mob.getEntityWorld() != world || !mob.isAlive()) continue;
            int level = level(mob);
            if (level == GreedRules.NONE) continue;
            // A mob that has since been tamed is let go: greed leaves pets alone.
            if ((mob.age + mob.getId()) % 20 == 0 && !canCarry(mob)) {
                setLevel(mob, GreedRules.NONE);
                continue;
            }
            // Greed will not waste itself: a greedy creeper never lights its own fuse (flint and steel still does).
            if (mob instanceof CreeperEntity creeper && !creeper.isIgnited()) creeper.setFuseSpeed(-1);
            Given given = ACTIVE.get(mob);
            if (given != null && given.charge() != null) given.charge().afterMovement(world);
            if (level == GreedRules.TOUCHED) {
                if (mob.getTarget() != null && bribed(mob, mob.getTarget())) mob.setTarget(null);
                // A brain-driven mob's legs belong to its brain, so it only takes what it walks over.
                if (brainDriven(mob) && (mob.age + mob.getId()) % 10 == 0 && !GreedHoard.full(mob)) {
                    for (ItemEntity item : world.getEntitiesByClass(ItemEntity.class, mob.getBoundingBox().expand(.6), GreedHoard::wants)) {
                        if (GreedHoard.take(mob, item) && item.getOwner() instanceof PlayerEntity payer) bribe(mob, payer);
                    }
                }
            }
        }
    }
}
