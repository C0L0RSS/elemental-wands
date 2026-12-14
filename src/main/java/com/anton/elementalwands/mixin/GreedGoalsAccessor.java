package com.anton.elementalwands.mixin;

import net.minecraft.entity.ai.goal.GoalSelector;
import net.minecraft.entity.mob.MobEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Greed: lets an infected mob be given greed's goals beside its own (GreedMobs). */
@Mixin(MobEntity.class)
public interface GreedGoalsAccessor {
    @Accessor("goalSelector") GoalSelector elementalwands$goals();
    @Accessor("targetSelector") GoalSelector elementalwands$targets();
}
