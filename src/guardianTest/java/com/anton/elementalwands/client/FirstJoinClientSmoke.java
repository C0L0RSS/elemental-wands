package com.anton.elementalwands.client;

import com.anton.elementalwands.client.screen.WandHubScreen;
import com.anton.elementalwands.data.EWAttachments;
import com.anton.elementalwands.data.ElementLevels;
import com.anton.elementalwands.data.WizardAffinity;
import com.anton.elementalwands.item.AbstractWandItem;
import com.anton.elementalwands.network.ModNetworking;
import com.anton.elementalwands.util.WandProgression;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.option.Perspective;
import net.minecraft.client.tutorial.TutorialStep;
import net.minecraft.client.util.ScreenshotRecorder;
import net.minecraft.resource.DataConfiguration;
import net.minecraft.resource.featuretoggle.FeatureFlags;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.GameMode;
import net.minecraft.world.GameRules;
import net.minecraft.world.gen.GeneratorOptions;
import net.minecraft.world.gen.WorldPresets;
import net.minecraft.world.level.LevelInfo;
import org.lwjgl.glfw.GLFW;

/**
 * A new player's first minutes in a fresh survival world, in a hidden window: the welcome the game opens by itself,
 * the element choice, every hub page, the first casts and the first level. Nothing here opens the welcome or grants the
 * wand; the fixture only moves a pointer and clicks the hub's own buttons, so the join is the one a player gets.
 *
 * <p>With {@code -PfirstJoinRecord} it saves a frame every tick from the moment the welcome appears. A drawn pointer
 * stands in for the mouse, which a hidden window does not have. The XP that brings the first level is granted by the
 * fixture: three casts at nothing earn none.</p>
 */
public final class FirstJoinClientSmoke implements ClientModInitializer {
    /** A pointer arrow, one character a pixel: X for its outline, a dot for its fill. The hub fixture's recording draws it too. */
    static final String[] POINTER = {
            "X", "XX", "X.X", "X..X", "X...X", "X....X", "X.....X", "X......X", "X...XXXXX", "X..X", "X.X", "XX"};
    /** The window is half of 1920x1080 at half its usual GUI scale, so the hub fills the screen as it does there. */
    private static final int WIDTH = 960, HEIGHT = 540;

    private final boolean record = Boolean.getBoolean("firstjoin.record");
    private final PartyHubCheck party = Boolean.getBoolean("firstjoin.party") ? new PartyHubCheck() : null;
    private final AtomicInteger saved = new AtomicInteger();
    private int ticks, scene, frames;
    private boolean started, arranged, done, finishing;
    private volatile boolean ready;
    private volatile String serverFailure;
    private String recordingDirectory;
    private UUID id;
    /** The pointer, in GUI pixels, and the glide it is on. */
    private double pointerX, pointerY, fromX, fromY, toX, toY;
    private int glideStart, glideEnd;
    private float baseYaw;

    @Override public void onInitializeClient() {
        ClientTickEvents.END_CLIENT_TICK.register(this::tick);
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            if (screen instanceof WandHubScreen) ScreenEvents.afterRender(screen).register((s, g, mouseX, mouseY, delta) -> pointer(g));
        });
    }

    private void tick(MinecraftClient c) {
        if (done || c.getOverlay() != null) return;
        try {
            if (++ticks > 8000) throw new AssertionError("First-join fixture timed out at scene tick " + scene);
            if (!started) {
                started = true;
                c.options.pauseOnLostFocus = false;
                c.options.tutorialStep = TutorialStep.NONE;
                c.getTutorialManager().setStep(TutorialStep.NONE);
                c.options.getGuiScale().setValue(2);
                c.options.getFov().setValue(70);
                GLFW.glfwSetWindowSize(c.getWindow().getHandle(), WIDTH, HEIGHT);
                GLFW.glfwHideWindow(c.getWindow().getHandle());
                c.onResolutionChanged();
                if (record) {
                    recordingDirectory = "first-join-" + System.currentTimeMillis();
                    var directory = c.runDirectory.toPath().resolve("screenshots").resolve(recordingDirectory);
                    Files.createDirectories(directory);
                    Files.writeString(Path.of("RECORDING_DIR.txt"), directory.toAbsolutePath().toString());
                }
                // An ordinary generated world, not the fixtures' flat one: this is what a new player walks into.
                c.createIntegratedServerLoader().createAndStart("first-join-" + System.currentTimeMillis(),
                        new LevelInfo("First join", GameMode.SURVIVAL, false, Difficulty.PEACEFUL, false,
                                new GameRules(FeatureFlags.DEFAULT_ENABLED_FEATURES), DataConfiguration.SAFE_MODE),
                        new GeneratorOptions(4821L, true, false), WorldPresets::createDemoOptions, null);
                return;
            }
            if (c.world == null || c.player == null || c.getServer() == null) return;
            var server = c.getServer();
            id = c.player.getUuid();
            if (!arranged) {
                arranged = true;
                server.execute(() -> { try {
                    var w = server.getOverworld();
                    w.setTimeOfDay(1500);
                    w.setWeather(12000, 0, false, false);
                    w.getGameRules().get(GameRules.DO_DAYLIGHT_CYCLE).set(false, server);
                    w.getGameRules().get(GameRules.DO_WEATHER_CYCLE).set(false, server);
                    ready = true;
                } catch (Throwable e) { serverFailure = e.toString(); } });
                return;
            }
            if (serverFailure != null) throw new AssertionError(serverFailure);
            if (!ready) return;
            c.options.hudHidden = false;
            c.options.setPerspective(Perspective.FIRST_PERSON);
            // The scene starts when the game itself has opened the welcome.
            if (scene == 0 && !(c.currentScreen instanceof WandHubScreen)) return;
            int t = ++scene;
            if (party != null) {
                if (party.tick(c, server, t)) {
                    Files.writeString(Path.of("FIRST_JOIN_PASSED.txt"), "Party welcome, player search, invitations, roster, leave, decline and quick accept passed.\n");
                    done = true;
                    c.scheduleStop();
                }
                return;
            }
            script(c, server, t);
            glide(c, t);
            if (record && !finishing) {
                String name = recordingDirectory + "/frame-" + String.format(Locale.ROOT, "%04d", frames++) + ".png";
                ScreenshotRecorder.saveScreenshot(c.runDirectory, name, c.getFramebuffer(), 1, message -> saved.incrementAndGet());
            }
        } catch (Throwable e) {
            done = true;
            e.printStackTrace();
            try { Files.writeString(Path.of("FIRST_JOIN_FAILED.txt"), e.toString()); } catch (Exception ignored) {}
            c.scheduleStop();
        }
    }

    private void script(MinecraftClient c, MinecraftServer server, int t) throws Exception {
        // ---- The welcome: the first thing on screen.
        if (t == 1) {
            require(ClientPlayerData.getAffinity() == WizardAffinity.NONE, "A new player already has an element");
            require(HubClicks.buttons(c).contains("Choose your element"), "The welcome is not the guide: " + HubClicks.buttons(c));
            pointerX = c.getWindow().getScaledWidth() * .78;
            pointerY = c.getWindow().getScaledHeight() * .62;
            aim(c, pointerX, pointerY, 1, t);
        }
        if (t == 12) shot(c, "welcome");
        if (t == 30) paper(c, 100, 104, 30, t);
        if (t == 80) paper(c, 262, 104, 25, t);
        if (t == 125) paper(c, 100, 190, 25, t);
        if (t == 170) paper(c, 262, 190, 25, t);
        if (t == 215) button(c, "Choose your element", 20, t);
        if (t == 236) {
            // The welcome says H opens it again: with no element yet, H must bring back the Guide, not the chooser.
            WandControls.open();
            require(c.currentScreen instanceof WandHubScreen && c.currentScreen.children().stream().anyMatch(w ->
                    w instanceof net.minecraft.client.gui.widget.ClickableWidget b && b.getMessage().getString().equals("Choose your element")),
                    "H with no element did not open the Guide");
        }
        if (t == 240) HubClicks.press(c, "Choose your element");
        // ---- The five elements, each read in turn.
        for (int i = 0; i < 5; i++) if (t == 255 + i * 42) paper(c, 98, 73 + i * 26, 14, t);
        if (t == 285) shot(c, "chooser");
        if (t == 468) paper(c, 98, 73, 20, t);
        if (t == 494) HubClicks.press(c, "Fire");
        if (t == 520) {
            require(ClientPlayerData.getAffinity() == WizardAffinity.FIRE, "Choosing Fire did not reach the client");
            require(wandSlot(c) >= 0, "Choosing an element gave no wand");
            server.execute(() -> {
                var p = server.getPlayerManager().getPlayer(id);
                if (!p.getAttachedOrElse(EWAttachments.WELCOME_SEEN, false)) serverFailure = "The server did not record that the welcome was shown";
            });
        }
        // ---- Loadout, with the level card's explanation.
        if (t == 535) paper(c, 262, 30, 25, t);
        if (t == 600) shot(c, "loadout");
        if (t == 615) paper(c, 34, 84, 18, t);
        // ---- Store.
        if (t == 665) button(c, "Store", 20, t);
        if (t == 688) HubClicks.press(c, "Store");
        if (t == 715) button(c, "Dragon's Pyre", 15, t);
        if (t == 733) HubClicks.press(c, "Dragon's Pyre");
        if (t == 770) shot(c, "store");
        if (t == 790) button(c, "Meteor", 15, t);
        if (t == 808) HubClicks.press(c, "Meteor");
        // ---- Map.
        if (t == 855) button(c, "Map", 20, t);
        if (t == 878) HubClicks.press(c, "Map");
        if (t == 930) button(c, "Show directions", 20, t);
        if (t == 985) shot(c, "map");
        // ---- Controls and the guide again.
        if (t == 1000) button(c, "Controls", 20, t);
        if (t == 1023) HubClicks.press(c, "Controls");
        if (t == 1065) shot(c, "controls");
        if (t == 1080) button(c, "Guide", 20, t);
        if (t == 1103) HubClicks.press(c, "Guide");
        if (t == 1150) button(c, "Loadout", 20, t);
        if (t == 1173) HubClicks.press(c, "Loadout");
        if (t == 1200) button(c, "Done", 20, t);
        if (t == 1223) HubClicks.press(c, "Done");
        // ---- Out in the world with the wand.
        if (t == 1226) {
            require(c.currentScreen == null, "Done did not close the hub");
            c.player.getInventory().setSelectedSlot(wandSlot(c));
            baseYaw = c.player.getYaw();
        }
        if (t >= 1226 && t < 1560) {
            c.player.setYaw(baseYaw + 25 * (float) Math.sin((t - 1226) * .035));
            c.player.setPitch(-4);
        }
        // The map key opens the hub on the Map from the world, and closes it again from there. Kept out of the recording.
        if (!record && t == 1240) net.minecraft.client.option.KeyBinding.onKeyPressed(
                net.minecraft.client.util.InputUtil.Type.KEYSYM.createFromCode(org.lwjgl.glfw.GLFW.GLFW_KEY_M));
        if (!record && t == 1250) {
            require(c.currentScreen instanceof WandHubScreen && HubClicks.buttons(c).contains("Show directions"),
                    "The map key did not open the hub on the Map");
            c.currentScreen.keyPressed(new net.minecraft.client.input.KeyInput(org.lwjgl.glfw.GLFW.GLFW_KEY_M, 0, 0));
            require(c.currentScreen == null, "The map key did not close the Map");
        }
        if (t == 1290 || t == 1320 || t == 1350) ClientPlayNetworking.send(new ModNetworking.CastSlotPayload(0));
        if (t == 1300) shot(c, "first-cast");
        // The first level. Casting at nothing earns no XP, so the fixture grants what a short fight would.
        if (t == 1385) server.execute(() -> { try {
            var p = server.getPlayerManager().getPlayer(id);
            WandProgression.experience(p, WizardAffinity.FIRE, 250 - WandProgression.get(p, WizardAffinity.FIRE).xp());
        } catch (Throwable e) { serverFailure = e.toString(); } });
        if (t == 1420) {
            require(ElementLevels.level(ClientPlayerData.xp()) == 2, "The first level did not reach the client");
            shot(c, "first-level");
        }
        // Opening the Map before going outdoors already acknowledged the one-time hint.
        if (t == 1550) require(!com.anton.elementalwands.client.screen.TrailNote.showing(), "Map hint returned after opening the Map");
        // ---- The hub again, once the casts' combat lock has run out.
        if (t == 1560) {
            WandControls.open();
            pointerX = c.getWindow().getScaledWidth() * .5;
            pointerY = c.getWindow().getScaledHeight() * .7;
            aim(c, pointerX, pointerY, 1, t);
        }
        if (t == 1575) paper(c, 262, 30, 25, t);
        if (t == 1640) shot(c, "level-two");
        if (t == 1660) {
            require(c.currentScreen instanceof WandHubScreen && ClientPlayerData.canEdit(), "The hub is still locked after the casts");
            // The last frames are still being written: wait for them without saving more.
            finishing = true;
            if (record && saved.get() < frames) { scene--; return; }
            Files.writeString(Path.of("FIRST_JOIN_PASSED.txt"), "First join passed: the welcome opened by itself for a player with no element,"
                    + " Choose your element led to the chooser, choosing Fire gave the wand and recorded the welcome, every hub page opened"
                    + " from its tab, " + (record ? "" : "the map key opened and closed the Map, ") + "the map hint stayed dismissed, three casts were sent, and the first level reached the client." + (record ? " Frames: " + frames + "." : "") + "\n");
            done = true;
            c.scheduleStop();
        }
    }

    private static int wandSlot(MinecraftClient c) {
        for (int i = 0; i < 9; i++) if (c.player.getInventory().getStack(i).getItem() instanceof AbstractWandItem) return i;
        return -1;
    }

    /** Starts the pointer toward a point on the paper, given in the paper's own pixels. */
    private void paper(MinecraftClient c, int x, int y, int over, int t) {
        var hub = (WandHubScreen) c.currentScreen;
        aim(c, hub.paperX() + x * hub.paperScale(), hub.paperY() + y * hub.paperScale(), over, t);
    }

    /** Starts the pointer toward the middle of the hub button with this label. */
    private void button(MinecraftClient c, String label, int over, int t) {
        var found = c.currentScreen.children().stream().filter(ButtonWidget.class::isInstance).map(ButtonWidget.class::cast)
                .filter(b -> b.getMessage().getString().trim().equals(label)).findFirst()
                .orElseThrow(() -> new AssertionError("No hub button to point at: " + label + " in " + HubClicks.buttons(c)));
        paper(c, found.getX() + found.getWidth() / 2, found.getY() + found.getHeight() / 2, over, t);
    }

    private void aim(MinecraftClient c, double x, double y, int over, int t) {
        fromX = pointerX; fromY = pointerY; toX = x; toY = y; glideStart = t; glideEnd = t + over;
    }

    /** Moves the pointer along its glide and gives the game the same position as its mouse, so hover and tooltips follow. */
    private void glide(MinecraftClient c, int t) throws ReflectiveOperationException {
        if (glideEnd > glideStart) {
            double p = Math.clamp((t - glideStart) / (double) (glideEnd - glideStart), 0, 1);
            p = p * p * (3 - 2 * p);
            pointerX = fromX + (toX - fromX) * p;
            pointerY = fromY + (toY - fromY) * p;
        }
        HubClicks.movePointer(c, pointerX, pointerY);
    }

    private void pointer(DrawContext g) {
        int x = (int) Math.round(pointerX), y = (int) Math.round(pointerY);
        for (int row = 0; row < POINTER.length; row++)
            for (int column = 0; column < POINTER[row].length(); column++)
                g.fill(x + column, y + row, x + column + 1, y + row + 1, POINTER[row].charAt(column) == 'X' ? 0xFF000000 : 0xFFFFFFFF);
    }

    private void shot(MinecraftClient c, String name) {
        if (!record) ScreenshotRecorder.saveScreenshot(c.runDirectory, "first-join-" + name + ".png", c.getFramebuffer(), 1, message -> {});
    }

    private static void require(boolean condition, String message) { if (!condition) throw new AssertionError(message); }
}
