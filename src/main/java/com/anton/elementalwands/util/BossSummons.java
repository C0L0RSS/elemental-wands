package com.anton.elementalwands.util;

import com.anton.elementalwands.entity.WandBoss;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.entity.LivingEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Box;

/** Apply a live attack's geometry to deployed summons without adding targets or stopping the attack. */
public final class BossSummons {
    private BossSummons() {}

    public static boolean vulnerable(LivingEntity boss, ServerPlayerEntity owner) {
        return boss instanceof WandBoss encounter && owner != null && owner.isAlive() && !owner.isRemoved()
                && !owner.isCreative() && !owner.isSpectator() && owner.getEntityWorld() == boss.getEntityWorld()
                && !boss.isTeammate(owner) && encounter.eligible(owner);
    }

    public static void hit(LivingEntity boss, Predicate<Box> contact) {
        if (!(boss.getEntityWorld() instanceof ServerWorld world)) return;
        AstralDoubleManager.hitByBoss(world, boss, contact);
        Starlings.hitByBoss(world, boss, contact);
        FlowerTurretManager.hitByBoss(world, boss, contact);
    }

    /** Some existing attacks already hit doubles through a living-entity query. */
    public static void flowers(LivingEntity boss, Predicate<Box> contact) {
        if (boss.getEntityWorld() instanceof ServerWorld world)
            FlowerTurretManager.hitByBoss(world, boss, contact);
    }

    public static List<ServerPlayerEntity> contacts(LivingEntity boss, List<ServerPlayerEntity> players,
                                                     Predicate<Box> contact) {
        hit(boss, contact);
        return players.stream().filter(p -> contact.test(p.getBoundingBox())).toList();
    }
}
