package com.anton.elementalwands.entity.undead;

import com.anton.elementalwands.client.WorldReviewCamera;
import com.anton.elementalwands.util.StoneStaggerAccess;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.block.Blocks;
import net.minecraft.entity.SpawnReason;
import net.minecraft.item.ItemStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.world.GameMode;
import net.minecraft.world.GameRules;

/** Hosted in a disposable flat world with the actual client as the survival player. */
public final class MournerSmoke implements ModInitializer {
    private WorldReviewCamera camera;
    private int tick, windup;
    private boolean done;
    private MournerEntity mourner;

    @Override public void onInitialize() {
        camera = new WorldReviewCamera();
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (done || server.getPlayerManager().getPlayerList().isEmpty()) return;
            try {
                run(server, server.getOverworld(), server.getPlayerManager().getPlayerList().getFirst());
            } catch (Throwable failure) {
                done = true;
                failure.printStackTrace();
                try { Files.writeString(Path.of("MOURNER_FAILED.txt"), "Tick " + tick + " " + failure); }
                catch (Exception e) { e.printStackTrace(); }
                server.stop(false);
            }
        });
    }

    private void run(MinecraftServer server, ServerWorld world, ServerPlayerEntity player) throws Exception {
        tick++;
        if (tick == 10) {
            world.getGameRules().get(GameRules.DO_DAYLIGHT_CYCLE).set(false, server);
            world.setTimeOfDay(18000);
            for (int x = -10; x <= 10; x++) for (int z = -10; z <= 10; z++) {
                var pos = new BlockPos(x, 99, z);
                world.setBlockState(pos, Blocks.MOSSY_STONE_BRICKS.getDefaultState());
                if (Math.abs(x) == 3 && Math.abs(z) == 2)
                    world.setBlockState(pos.up(), Blocks.LANTERN.getDefaultState());
            }
            player.teleport(world, -.45, 100, -1.95, Set.of(), -21, 20, false);
            player.changeGameMode(GameMode.SURVIVAL);
            player.setStackInHand(Hand.MAIN_HAND, ItemStack.EMPTY);
        }
        if (tick == 60) {
            mourner = kneel(world);
            camera.take("mourner-at-rest", 12);
        }
        if (tick == 86) {
            // See the bowed pose from outside the sight cone before stepping into view.
            player.teleport(world, 3.2, 100, 1.38, Set.of(), 108, 20, false);
            camera.take("mourner-kneeling", 7);
        }
        if (tick == 105) {
            require(mourner.kneeling(), "Saw a player behind its back");
            player.teleport(world, 1.1, 100, 3.55, Set.of(), 169, 12, false);
        }
        if (tick == 139) camera.take("mourner-standing", 1);
        if (tick > 105 && tick < 215 && mourner.mood() == MournerEntity.HOWL && ++windup == 20) {
            require(mourner.damage(world, world.getDamageSources().playerAttack(player), 40) && !mourner.isAlive(),
                    "Lethal hit did not kill the Mourner");
        }
        if (tick == 215) {
            require(windup >= 20 && answered(world).isEmpty(), "A dead Mourner raised a horde or never began howling");
            mourner.discard();
            player.teleport(world, .5, 100, 4.4, Set.of(), 180, 9, false);
            mourner = kneel(world);
            windup = 0;
            require(mourner.damage(world, world.getDamageSources().playerAttack(player), 8)
                    && mourner.mood() == MournerEntity.NOTICE, "Opening blow prevented notice");
        }
        if (tick > 215 && tick < 320 && mourner.mood() == MournerEntity.HOWL) {
            if (++windup == 20) {
                require(mourner.damage(world, world.getDamageSources().playerAttack(player), 8), "Windup hit failed");
                ((StoneStaggerAccess) mourner).elementalwands$staggerUntil(world.getTime() + 40);
                require(mourner.isAlive() && mourner.mood() == MournerEntity.HOWL, "Surviving a hit or stagger stopped the howl");
            }
            if (windup == 34) camera.take("mourner-howl", 1);
        }
        if (tick == 320) {
            require(windup >= MournerRules.WINDUP_TICKS, "Did not test a full windup");
            var horde = answered(world);
            require(horde.size() == MournerRules.hordeSize(1), "Expected one solo horde, got " + horde.size());
            horde.forEach(HollowUndeadEntity::discard);
            mourner.discard();
        }
        if (tick >= 320 && !camera.busy()) {
            done = true;
            Files.writeString(Path.of("MOURNER_PASSED.txt"),
                    "Blind approach, lethal interruption, then one solo horde through an opening hit, a heavy hit and a stagger.");
            server.stop(false);
        }
        require(tick < 520, "Timed out waiting for the Mourner screenshots");
    }

    private static List<HollowUndeadEntity> answered(ServerWorld world) {
        return world.getEntitiesByClass(HollowUndeadEntity.class, new Box(-12, 95, -12, 12, 110, 12), HollowUndeadEntity::isAnswered);
    }

    private static MournerEntity kneel(ServerWorld world) {
        var mob = MournerContent.MOURNER.create(world, SpawnReason.COMMAND);
        mob.refreshPositionAndAngles(.5, 100, .5, 0, 0);
        mob.initialize(world, world.getLocalDifficulty(mob.getBlockPos()), SpawnReason.COMMAND, null);
        require(world.spawnEntity(mob), "Mourner did not spawn");
        return mob;
    }

    private static void require(boolean ok, String reason) {
        if (!ok) throw new AssertionError(reason);
    }
}
