package com.anton.elementalwands.client;

import com.anton.elementalwands.data.EWAttachments;
import com.anton.elementalwands.end.EndArenaManager;
import com.anton.elementalwands.network.ModNetworking;
import com.anton.elementalwands.registry.ModItems;
import com.anton.elementalwands.util.WandProgression;
import java.nio.file.Files;
import java.nio.file.Path;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.EndLightFlashManager;
import net.minecraft.client.util.InputUtil;
import net.minecraft.client.util.ScreenshotRecorder;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.GameMode;
import org.lwjgl.glfw.GLFW;

/** Integrated host. The keys over the spell HUD for each element, a rebind to a long key name, and the End's light held steady. */
public final class WandHudKeysSmoke implements ModInitializer {
    private static final String[] ELEMENTS = {"FIRE", "WIND", "STONE", "NATURE", "SPACE"};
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
            flashes();
        }
        WandWelcome.reset();
        c.setScreen(null);
        if (t == 5) { c.options.getGuiScale().setValue(2); c.onResolutionChanged(); }
        if (t == 10) onPlayer(c, p -> {
            for (var at : BlockPos.iterate(-12, 119, -8, 12, 119, 36))
                p.getEntityWorld().setBlockState(at, Blocks.STONE_BRICKS.getDefaultState());
            p.changeGameMode(GameMode.SURVIVAL);
            p.setAttached(EWAttachments.WELCOME_SEEN, true);
            p.setStackInHand(Hand.MAIN_HAND, new ItemStack(ModItems.FRACTURED_WAND));
            p.networkHandler.requestTeleport(.5, 120, .5, 0, 8);
        });
        for (int i = 0; i < ELEMENTS.length; i++) {
            String element = ELEMENTS[i];
            int at = 20 + i * 20;
            if (t == at) onPlayer(c, p -> {
                p.setAttached(EWAttachments.AFFINITY, element);
                WandProgression.grant(p, WandProgression.ALL_SKILLS);
                ModNetworking.syncPlayerData(p);
            });
            if (t == at + 15) shot(c, "hud-keys-" + element.toLowerCase(java.util.Locale.ROOT));
        }
        if (t == 125) {
            require(WandControls.hudKey(0).equals("LMB") && WandControls.hudKey(1).equals("RMB"), "Default mouse slots read "
                    + WandControls.hudKey(0) + ", " + WandControls.hudKey(1));
            WandControls.bind(0, InputUtil.Type.KEYSYM.createFromCode(GLFW.GLFW_KEY_LEFT_SHIFT));
            WandControls.bind(1, InputUtil.Type.KEYSYM.createFromCode(GLFW.GLFW_KEY_PAGE_DOWN));
            require(WandControls.hudKey(0).equals("Shft"), "A rebind does not reach the HUD: " + WandControls.hudKey(0));
        }
        if (t == 130) shot(c, "hud-keys-rebound");
        if (t == 132) { WandControls.reset(); c.options.getGuiScale().setValue(3); c.onResolutionChanged(); }
        if (t == 138) shot(c, "hud-keys-scale3");
        if (t == 150) finish(c, true, "HUD keys for five elements, a rebind, and no End flashes while the island is held.");
    }

    /** Vanilla flashes once in each 30 s window; none while this client is told the island is held. */
    private static void flashes() {
        boolean was = EndArenaManager.clientGuarded();
        try {
            EndArenaManager.setClientGuarded(false);
            require(brightest() > .9f, "Vanilla End flashes should return after the win");
            EndArenaManager.setClientGuarded(true);
            require(brightest() == 0, "An End flash tinted the held island");
        } finally {
            EndArenaManager.setClientGuarded(was);
        }
    }

    private static float brightest() {
        var manager = new EndLightFlashManager();
        float most = 0;
        for (long time = 6000; time < 7200; time++) { manager.tick(time); most = Math.max(most, manager.getSkyFactor(1)); }
        return most;
    }

    private static void onPlayer(MinecraftClient c, java.util.function.Consumer<net.minecraft.server.network.ServerPlayerEntity> run) {
        var server = c.getServer();
        var id = c.player.getUuid();
        server.execute(() -> run.accept(server.getPlayerManager().getPlayer(id)));
    }

    private static void shot(MinecraftClient c, String name) {
        ScreenshotRecorder.saveScreenshot(c.runDirectory, name + ".png", c.getFramebuffer(), 1, text -> {});
    }

    private static void require(boolean ok, String message) { if (!ok) throw new AssertionError(message); }

    private void finish(MinecraftClient c, boolean passed, String message) {
        done = true;
        try { Files.writeString(Path.of("HUD_KEYS_" + (passed ? "PASSED" : "FAILED") + ".txt"), message); }
        catch (java.io.IOException e) { throw new RuntimeException(e); }
        c.getServer().stop(false);
    }
}
