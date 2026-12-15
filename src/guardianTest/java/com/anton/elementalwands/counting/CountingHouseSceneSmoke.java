package com.anton.elementalwands.counting;

import com.anton.elementalwands.client.BossIntroCamera;
import com.anton.elementalwands.client.WandWelcome;
import com.anton.elementalwands.client.screen.WandHubScreen;
import com.anton.elementalwands.data.EWAttachments;
import com.anton.elementalwands.registry.ModItems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.Perspective;
import net.minecraft.client.util.ScreenshotRecorder;
import net.minecraft.item.ItemStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.structure.PoolStructurePiece;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.*;
import net.minecraft.world.GameMode;
import net.minecraft.world.GameRules;
import org.lwjgl.glfw.GLFW;

/** A real survival player, real payments and the production camera. No test camera or perspective override. */
public final class CountingHouseSceneSmoke implements ModInitializer {
    private final boolean film = "film".equals(System.getProperty("ew.fixture.phase"));
    private final String folder = "rebuild-" + System.currentTimeMillis();
    private final AtomicInteger written = new AtomicInteger();
    private volatile Throwable error;
    private volatile int age, frames, outside, returned, views, skipped, counter, damage;
    private int lamps;
    private BlockPos door, scale, light;
    private Direction front;
    private boolean setup, started;
    private volatile boolean done;

    @Override public void onInitialize() {
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (error != null || done) return;
            try { watch(client); } catch (Throwable failure) { error = failure; }
        });
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (done || server.getPlayerManager().getPlayerList().isEmpty()) return;
            try {
                if (error != null) throw error;
                run(server);
            } catch (Throwable failure) {
                failure.printStackTrace();
                try { finish(server, "FAILED", failure.toString()); } catch (Exception e) { server.stop(false); }
            }
        });
    }

    private void watch(MinecraftClient client) throws Exception {
        if (!setup) {
            setup = true;
            client.options.getGamma().setValue(1.0);
            client.options.setPerspective(Perspective.FIRST_PERSON);
            client.options.hudHidden = false;
            if (film) {
                GLFW.glfwSetWindowSize(client.getWindow().getHandle(), 1280, 720);
                Files.createDirectories(Path.of("screenshots", folder));
            }
            GLFW.glfwHideWindow(client.getWindow().getHandle());
        }
        if (client.player == null || client.world == null || client.getOverlay() != null) return;
        WandWelcome.reset();
        if (client.currentScreen instanceof WandHubScreen) client.setScreen(null);
        client.getToastManager().clear();
        int t = age;
        if (t < 80) return;
        var camera = client.gameRenderer.getCamera();
        if (t < 138) check(!BossIntroCamera.cinematic(), "Camera stole a partial payment");
        if (t >= 150 && t < 290 && BossIntroCamera.cinematic() && camera.isThirdPerson()
                && camera.getPos().distanceTo(client.player.getEyePos()) > 10) {
            check(!BossIntroCamera.frozen(), "A house must never freeze player input");
            views++;
        }
        if (t >= 300 && t < 325 && BossIntroCamera.cinematic() && camera.isThirdPerson()
                && camera.getPos().distanceTo(client.player.getEyePos()) < 6) counter++;
        if (t >= 337 && t < 360 && !BossIntroCamera.cinematic() && !camera.isThirdPerson()) {
            check(client.options.getPerspective() == Perspective.FIRST_PERSON && !client.options.hudHidden,
                    "Changed perspective or HUD setting");
            returned++;
        }
        if (film && t <= 358) {
            if (!started && BossIntroCamera.cinematic()) {
                Files.writeString(Path.of(folder + ".txt"), Integer.toString(frames));
                started = true;
            }
            ScreenshotRecorder.saveScreenshot(client.runDirectory, folder + "/" + frames++ + ".png",
                    client.getFramebuffer(), 1, ignored -> written.incrementAndGet());
        }
        if (t > 370 && t < 395 && !BossIntroCamera.cinematic()) outside++;
        if (t > 400 && t < 425 && BossIntroCamera.cinematic()) {
            client.options.jumpKey.setPressed(true);
            skipped = 1;
        } else if (skipped == 1 && t < 435 && !BossIntroCamera.cinematic()) {
            client.options.jumpKey.setPressed(false);
            skipped = 2;
        }
        if (t > 436 && t < 460 && BossIntroCamera.cinematic() && damage == 0) {
            client.player.hurtTime = 7;
            damage = 1;
        } else if (damage == 1 && !BossIntroCamera.cinematic()) {
            damage = 2;
        }
    }

    private void run(MinecraftServer server) throws Exception {
        int t = ++age;
        var world = server.getOverworld();
        var player = server.getPlayerManager().getPlayerList().getFirst();
        if (t == 10) {
            world.getGameRules().get(GameRules.DO_MOB_SPAWNING).set(false, server);
            world.setTimeOfDay(6000);
            world.setWeather(12000, 0, false, false);
            door = CountingHouseSmoke.locate(server, world);
            world.setChunkForced(door.getX() >> 4, door.getZ() >> 4, true);
            world.getChunk(door);
        }
        if (t == 25) {
            var id = Identifier.of("elementalwands", "counting_house");
            var start = world.getStructureAccessor().getStructureContaining(door, entry -> entry.matchesId(id));
            var piece = (PoolStructurePiece) start.getChildren().getFirst();
            var rotation = piece.getRotation();
            scale = piece.getPos().add(CountingHouseStructure.SCALE.rotate(rotation));
            front = rotation.rotate(Direction.SOUTH);
            light = piece.getPos().add(new BlockPos(4, 5, 12).rotate(rotation));
            check(world.getBlockState(light).isAir(), "Porch already lit");
            player.changeGameMode(GameMode.SURVIVAL);
            player.setAttached(EWAttachments.AFFINITY, "NATURE");
            player.setStackInHand(Hand.MAIN_HAND, new ItemStack(ModItems.SHARD, 4));
            var feet = Vec3d.ofBottomCenter(scale.offset(front, 2).down());
            player.teleport(world, feet.x, feet.y, feet.z, Set.of(), front.getOpposite().getPositiveHorizontalDegrees(), 8, false);
        }
        if (t >= 95 && t <= 140 && (t - 95) % 15 == 0) {
            var hit = new BlockHitResult(Vec3d.ofCenter(scale), front, scale, false);
            check(player.interactionManager.interactBlock(player, world, player.getMainHandStack(), Hand.MAIN_HAND, hit)
                    .isAccepted(), "Scale refused payment");
            player.swingHand(Hand.MAIN_HAND, true);
            check(world.getBlockState(scale).get(CountingScale.SHARDS) == (t - 95) / 15 + 1, "Wrong scale count");
        }
        if (t > 140 && lamps == 0 && world.getBlockState(light).isOf(Blocks.LANTERN)) lamps = t - 140;
        if (t == 365 || t == 400 || t == 435) {
            // Isolate the listener-only packet and an early return after the real natural scene.
            ServerPlayNetworking.send(player, new CountingHouseScene(scale, front, t != 365));
        }
        if (t == 470) {
            check(damage == 2, "Hit did not restore normal view");
            check(views >= 90 && returned > 5, "Exterior frames " + views + ", returned " + returned);
            check(counter >= 10, "Missing third-person counter shot " + counter);
            check(lamps >= 134 && lamps <= 140, "Lamp time " + lamps);
            check(outside > 8 && skipped == 2, "Listener or skip failure " + outside + "/" + skipped);
            check(written.get() == frames, "Missing frames");
            finish(server, "PASSED", "Survival payments, third-person exterior (" + views + " ticks), lamps after "
                    + lamps + " ticks, counter shot, HUD and first-person restored, bystander, jump skip and hurt interruption. " + folder + " " + frames);
        }
    }

    private void finish(MinecraftServer server, String status, String text) throws Exception {
        done = true;
        Files.writeString(Path.of("COUNTING_SCENE_" + status + ".txt"), text);
        server.stop(false);
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
