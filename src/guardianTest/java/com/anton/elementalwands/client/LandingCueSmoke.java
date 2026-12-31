package com.anton.elementalwands.client;

import com.anton.elementalwands.data.EWAttachments;
import com.anton.elementalwands.item.AbstractWandItem;
import com.anton.elementalwands.item.SpaceAbilityHandler;
import com.anton.elementalwands.item.WindAbilityHandler;
import com.anton.elementalwands.network.ModNetworking;
import com.anton.elementalwands.registry.ModItems;
import com.anton.elementalwands.util.LandingCue;
import com.anton.elementalwands.util.WandProgression;
import com.anton.elementalwands.util.ZephyrStrikeManager;
import java.nio.file.Files;
import java.nio.file.Path;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.ScreenshotRecorder;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.GameMode;
import org.lwjgl.glfw.GLFW;

/** Integrated host. Exercise overlapping timers, a cleared effect, a cancelled strike and a real orb release. */
public final class LandingCueSmoke implements ModInitializer {
    private int tick;
    private boolean done;

    @Override public void onInitialize() {
        ClientTickEvents.END_CLIENT_TICK.register(c -> {
            if (done || c.player == null || c.world == null || c.getServer() == null) return;
            try {
                run(c, ++tick);
            } catch (Throwable e) {
                e.printStackTrace();
                finish(c, false, "Tick " + tick + " " + e);
            }
        });
    }

    private void run(MinecraftClient c, int t) {
        if (t == 1) {
            c.getTutorialManager().setStep(net.minecraft.client.tutorial.TutorialStep.NONE);
            GLFW.glfwSetWindowSize(c.getWindow().getHandle(), 1280, 720);
            GLFW.glfwHideWindow(c.getWindow().getHandle());
        }
        WandWelcome.reset();
        c.setScreen(null);
        var server = c.getServer();
        var id = c.player.getUuid();
        if (t == 10) server.execute(() -> {
            var p = server.getPlayerManager().getPlayer(id);
            var world = server.getOverworld();
            for (var at : BlockPos.iterate(-12, 119, -8, 12, 119, 36))
                world.setBlockState(at, Blocks.STONE_BRICKS.getDefaultState());
            world.setTimeOfDay(6000);
            p.changeGameMode(GameMode.SURVIVAL);
            p.setAttached(EWAttachments.WELCOME_SEEN, true);
            equip(p, "WIND");
        });
        if (t == 45 || t == 100) server.execute(() -> {
            var p = server.getPlayerManager().getPlayer(id);
            p.networkHandler.requestTeleport(.5, 160, .5, 0, 0);
            WindAbilityHandler.castSecondary(p.getEntityWorld(), p, p.getMainHandStack());
        });
        if (t == 58 || t == 110) check(c, LandingCue.DASH, "dash-" + t);
        if (t == 92) {
            if (c.player.isOnGround() || c.player.hasStatusEffect(StatusEffects.SLOW_FALLING))
                throw new AssertionError("Expected an ordinary fall after the dash");
            check(c, null, "dash-expired");
        }
        if (t == 113) server.execute(() -> {
            var p = server.getPlayerManager().getPlayer(id);
            p.removeStatusEffect(StatusEffects.SLOW_FALLING);
            p.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOW_FALLING, 100));
        });
        if (t == 123) {
            if (!c.player.hasStatusEffect(StatusEffects.SLOW_FALLING)) throw new AssertionError("Missing replacement potion");
            check(c, null, "potion");
            server.execute(() -> {
                var p = server.getPlayerManager().getPlayer(id);
                p.removeStatusEffect(StatusEffects.SLOW_FALLING);
                AbstractWandItem.addUltimateCharge(p.getMainHandStack(), 100);
                WindAbilityHandler.castUltimate(p.getEntityWorld(), p, p.getMainHandStack());
            });
        }
        if (t == 136) {
            check(c, LandingCue.ZEPHYR, "zephyr");
            server.execute(() -> {
                var p = server.getPlayerManager().getPlayer(id);
                ZephyrStrikeManager.cancel(p);
                equip(p, "SPACE");
            });
        }
        if (t == 155) {
            check(c, null, "strike-ended");
            server.execute(() -> {
                var p = server.getPlayerManager().getPlayer(id);
                AbstractWandItem.addUltimateCharge(p.getMainHandStack(), 100);
                SpaceAbilityHandler.castUltimate(p.getEntityWorld(), p, p.getMainHandStack());
            });
        }
        if (t == 200) check(c, null, "purple-charge");
        if (t == 242) check(c, LandingCue.PURPLE, "purple-descent");
        if (t == 320) {
            check(c, null, "purple-ended");
            finish(c, true, "Dash expiry, potion replacement, Zephyr cancellation and Hollow Purple descent passed.");
        }
    }

    private static void equip(ServerPlayerEntity p, String affinity) {
        p.setAttached(EWAttachments.AFFINITY, affinity);
        p.setStackInHand(Hand.MAIN_HAND, new ItemStack(ModItems.FRACTURED_WAND));
        WandProgression.grant(p, WandProgression.ALL_SKILLS);
        ModNetworking.syncPlayerData(p);
        p.networkHandler.requestTeleport(.5, 120, .5, 0, 8);
        p.setVelocity(Vec3d.ZERO);
        p.velocityModified = true;
        p.fallDistance = 0;
    }

    private static void check(MinecraftClient c, LandingCue expected, String name) {
        var actual = c.player.getAttached(EWAttachments.LANDING_CUE);
        if (actual != expected || (expected != null && c.player.isOnGround()))
            throw new AssertionError(name + " saw " + actual + " at " + c.player.getEntityPos());
        ScreenshotRecorder.saveScreenshot(c.runDirectory, name + ".png", c.getFramebuffer(), 1, text -> {});
    }

    private void finish(MinecraftClient c, boolean passed, String message) {
        done = true;
        try { Files.writeString(Path.of("LANDING_CUE_" + (passed ? "PASSED" : "FAILED") + ".txt"), message); }
        catch (java.io.IOException e) { throw new RuntimeException(e); }
        c.getServer().stop(false);
    }
}
