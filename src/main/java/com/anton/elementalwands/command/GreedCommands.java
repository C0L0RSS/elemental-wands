package com.anton.elementalwands.command;

import com.anton.elementalwands.greed.GreedHoard;
import com.anton.elementalwands.greed.GreedMobs;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.Locale;
import net.minecraft.entity.Entity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.projectile.ProjectileUtil;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.math.Vec3d;

/** Greed review: operators set or read the greed level of the mob they are looking at. */
public final class GreedCommands {
    private GreedCommands() {}

    private static final String[] NAMES = {"none", "touched", "covered", "taken"};
    private static final double REACH = 32;

    public static void register(CommandDispatcher<ServerCommandSource> dispatcher) {
        var set = CommandManager.literal("set");
        for (int level = 0; level < NAMES.length; level++) {
            int chosen = level;
            set.then(CommandManager.literal(NAMES[level]).executes(c -> reply(c.getSource(), set(c.getSource().getPlayerOrThrow(), chosen))));
        }
        dispatcher.register(CommandManager.literal("ew").then(CommandManager.literal("greed").requires(source -> source.hasPermissionLevel(2))
                .then(set)
                .then(CommandManager.literal("get").executes(c -> reply(c.getSource(), get(c.getSource().getPlayerOrThrow()))))));
    }

    private static String set(ServerPlayerEntity player, int level) throws CommandSyntaxException {
        MobEntity mob = lookedAt(player);
        if (mob == null) return "Look at a mob within " + (int) REACH + " blocks first.";
        if (level > 0 && !GreedMobs.canCarry(mob)) return name(mob) + " cannot carry greed (a player, boss, pet, flyer, swimmer or one of this mod's own).";
        int set = GreedMobs.setLevel(mob, level);
        String note = set < level ? " (" + name(mob) + " is brain-driven, so touched is as far as it goes)" : "";
        return name(mob) + " is now " + NAMES[set] + note + ".";
    }

    private static String get(ServerPlayerEntity player) throws CommandSyntaxException {
        MobEntity mob = lookedAt(player);
        if (mob == null) return "Look at a mob within " + (int) REACH + " blocks first.";
        int level = GreedMobs.level(mob);
        return String.format(Locale.ROOT, "%s: greed %s, holding %d stack(s), can reach %s.", name(mob), NAMES[level],
                GreedHoard.of(mob).size(), GreedMobs.canCarry(mob) ? NAMES[GreedMobs.maxLevel(mob)] : "none");
    }

    private static MobEntity lookedAt(ServerPlayerEntity player) {
        Vec3d eye = player.getEyePos(), look = player.getRotationVec(1);
        // Stop at the first block in the way, so a mob behind a wall is not picked.
        double reach = Math.min(REACH, player.raycast(REACH, 1, false).getPos().distanceTo(eye));
        Vec3d end = eye.add(look.multiply(reach));
        var box = player.getBoundingBox().stretch(look.multiply(reach)).expand(1);
        EntityHitResult hit = ProjectileUtil.raycast(player, eye, end, box, e -> e instanceof MobEntity && !e.isSpectator(), reach * reach);
        return hit != null && hit.getEntity() instanceof MobEntity mob ? mob : null;
    }

    private static String name(Entity e) { return e.getName().getString(); }

    private static int reply(ServerCommandSource source, String message) {
        source.sendFeedback(() -> Text.literal(message), false);
        return 1;
    }

}
