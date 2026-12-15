package com.anton.elementalwands.client;

import com.anton.elementalwands.client.watcher.InkWatchers;
import com.anton.elementalwands.data.EWAttachments;
import com.anton.elementalwands.watcher.WatcherPayload;
import com.anton.elementalwands.watcher.WatcherRules;
import io.netty.buffer.Unpooled;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.ScreenshotRecorder;
import net.minecraft.item.Items;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.resource.DataConfiguration;
import net.minecraft.resource.featuretoggle.FeatureFlags;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Difficulty;
import net.minecraft.world.GameMode;
import net.minecraft.world.GameRules;
import net.minecraft.world.gen.GeneratorOptions;
import net.minecraft.world.gen.WorldPresets;
import net.minecraft.world.level.LevelInfo;
import org.lwjgl.glfw.GLFW;

/** Checks both human forms, a walk behind a corner, a turn away and a stare through a spyglass. */
public final class InkWatcherSmoke implements ClientModInitializer {
    private static final String[] KINDS = {"shape", "self"};
    private static final int CORNER = KINDS.length, TURN = CORNER + 1, STARE_KIND = TURN + 1;

    private boolean started, done;
    private int ticks, kind, stage, scene, paused;
    private float viewYaw, viewPitch;
    private int clientEntities, serverEntities;
    private Vec3d base;
    private volatile String serverFailure;
    private volatile int serverCount = -1;
    private final List<String> report = new ArrayList<>();

    @Override public void onInitializeClient() {
        ClientTickEvents.END_CLIENT_TICK.register(this::tick);
    }

    private void tick(MinecraftClient c) {
        if (done || c.getOverlay() != null) return;
        try {
            if (++ticks > 12000) throw new AssertionError("Ink watcher timeout at kind " + kind + ", stage " + stage);
            if (!started) {
                started = true; c.options.pauseOnLostFocus = false; c.options.tutorialStep = net.minecraft.client.tutorial.TutorialStep.NONE;
                // Muted before any world loads.
                c.options.getSoundVolumeOption(SoundCategory.MASTER).setValue(0.0);
                GLFW.glfwSetWindowSize(c.getWindow().getHandle(), 1280, 720);
                GLFW.glfwHideWindow(c.getWindow().getHandle());
                c.options.getFov().setValue(70);
                c.options.getViewDistance().setValue(8);
                c.options.getNarrator().setValue(net.minecraft.client.option.NarratorMode.OFF);
                c.getNarratorManager().clear();
                c.options.write();
                c.createIntegratedServerLoader().createAndStart("ink-watcher-" + System.currentTimeMillis(),
                        new LevelInfo("Ink watcher verification", GameMode.CREATIVE, false, Difficulty.PEACEFUL, true,
                                new GameRules(FeatureFlags.DEFAULT_ENABLED_FEATURES), DataConfiguration.SAFE_MODE),
                        new GeneratorOptions(5150L, false, false), WorldPresets::createTestOptions, null);
                return;
            }
            if (c.world == null || c.player == null || c.getServer() == null) return;
            if (serverFailure != null) throw new AssertionError(serverFailure);
            var server = c.getServer();
            UUID uuid = c.player.getUuid();
            if (stage == 10 && scene == 16 && paused < 90) {
                if (!(c.currentScreen instanceof net.minecraft.client.gui.screen.GameMenuScreen))
                    c.setScreen(new net.minecraft.client.gui.screen.GameMenuScreen(true));
                if (c.isPaused() && ++paused == 90) {
                    require(InkWatchers.visible(), "Time in the pause menu ended the sighting");
                    report.add("single-player pause held the stare for 90 ticks");
                }
                return;
            }
            c.setScreen(null); WandWelcome.reset(); c.options.hudHidden = true;
            if (kind > STARE_KIND) { finish(c); return; }
            String name = kind < KINDS.length ? KINDS[kind] : kind == CORNER ? "corner" : kind == TURN ? "turn" : "stare";
            String form = kind < KINDS.length ? name : kind == TURN ? "self" : "shape";
            int t = scene++;
            switch (stage) {
                case 0 -> { // a quiet noon, the player back at the start, facing south
                    if (t == 0) {
                        if (base == null) {
                            base = c.player.getEntityPos();
                            checkLegacyPacket(c);
                        }
                        onServer(server, () -> {
                            var p = player(server, uuid);
                            p.setAttached(EWAttachments.WELCOME_SEEN, true);
                            run(server, p, "time set noon");
                            run(server, p, "weather clear");
                            run(server, p, "gamerule doDaylightCycle false");
                            run(server, p, "gamerule doWeatherCycle false");
                            run(server, p, "gamerule doMobSpawning false");
                            teleport(server, p, base, 0, 0);
                        });
                    }
                    if (t < 40 || !c.worldRenderer.isTerrainRenderComplete()) return;
                    require(!InkWatchers.shown(), "A watcher is out before the command");
                    clientEntities = count(c);
                    serverCount = -1;
                    onServer(server, () -> {
                        var p = player(server, uuid);
                        serverCount = count(p);
                        run(server, p, "ew watcher " + form + " ahead");
                    });
                    next();
                }
                case 1 -> { // it arrives on this client only, as nothing in either world
                    if (!InkWatchers.shown()) {
                        if (t > 60) throw new AssertionError("The " + name + " watcher never arrived (is there a spot ahead?)");
                        return;
                    }
                    require(InkWatchers.kind() == WatcherRules.Kind.valueOf(form.toUpperCase(Locale.ROOT)),
                            "Expected " + form + " but received " + InkWatchers.kind());
                    serverEntities = serverCount;
                    Vec3d feet = InkWatchers.feet();
                    double flat = Math.hypot(feet.x - base.x, feet.z - base.z);
                    require(flat >= 23.5 && flat <= 48.5, "The " + name + " watcher stands " + flat + " blocks away");
                    require(count(c) == clientEntities, "The client's world gained an entity with the watcher");
                    onServer(server, () -> require(count(player(server, uuid)) == serverEntities, "The server's world gained an entity with the watcher"));
                    report.add(name + " arrived " + String.format(Locale.ROOT, "%.0f", flat) + " blocks away, no entity on either side");
                    if (kind == TURN || kind == CORNER) { stage = 11; scene = 0; return; }
                    if (kind == STARE_KIND) { stage = 10; scene = 0; return; }
                    next();
                }
                case 2 -> { // from where it was placed, looking a little to one side of it
                    if (t == 0) aim(server, uuid, base, 9);
                    if (t == 12) still(c, "watcher-" + name + "-far.png");
                    if (t == 14) next();
                }
                case 3 -> { // close, in front of it
                    if (t == 0) { aim(server, uuid, around(InkWatchers.feet(), base, 0, 12.5), 4); c.options.getFov().setValue(30); }
                    if (t == 14) still(c, "watcher-" + name + "-front.png");
                    if (t == 16) next();
                }
                case 4 -> { // close at its side, once its head has turned to follow
                    if (t == 0) aim(server, uuid, around(InkWatchers.feet(), base, 75, 12.5), 4);
                    if (t == 32) {
                        require(InkWatchers.visible(), "The " + name + " watcher left before it was approached");
                        still(c, "watcher-" + name + "-side.png");
                    }
                    if (t == 34) { c.options.getFov().setValue(70); next(); }
                }
                case 5 -> {
                    if (t == 0) aim(server, uuid, around(InkWatchers.feet(), base, 30, 7), 0);
                    if (t == 10) {
                        require(!InkWatchers.shown(), "A visible remnant of " + name + " remained after approach");
                        still(c, "watcher-" + name + "-gone.png");
                        report.add(name + " disappeared on approach");
                        kind++; stage = 0; scene = 0;
                    }
                }
                case 10 -> { // stared at from afar, it holds for the stare and then goes
                    if (t == 0) {
                        aim(server, uuid, base, 0);
                        onServer(server, () -> player(server, uuid).setStackInHand(Hand.MAIN_HAND, Items.SPYGLASS.getDefaultStack()));
                    }
                    if (t == 20) still(c, "watcher-stare-start.png");
                    if (t == 25) {
                        require(c.player.getMainHandStack().isOf(Items.SPYGLASS), "Spyglass never arrived");
                        c.options.useKey.setPressed(true);
                        c.interactionManager.interactItem(c.player, Hand.MAIN_HAND);
                    }
                    if (t == 53) {
                        require(c.player.isUsingSpyglass() && InkWatchers.visible(), "The watcher fled from a spyglass");
                        still(c, "watcher-stare-returned.png");
                        report.add("a watcher held its ground while seen through a spyglass");
                    }
                    if (!InkWatchers.shown()) {
                        c.options.useKey.setPressed(false);
                        c.interactionManager.stopUsingItem(c.player);
                        require(t >= 55, "The stared-at watcher disappeared after only " + t + " ticks");
                        report.add("a watcher stared at from afar disappeared after " + t + " ticks");
                        kind++; stage = 0; scene = 0;
                    } else if (t > 140) throw new AssertionError("The stared-at watcher never disappeared");
                }
                case 11 -> {
                    if (t == 0) {
                        if (kind == CORNER) wall(server, true);
                        aim(server, uuid, base, 0);
                    }
                    if (t == 18) {
                        require(InkWatchers.visible(), "No initial sighting for " + name);
                        viewYaw = c.player.getYaw();
                        viewPitch = c.player.getPitch();
                        still(c, "watcher-" + name + "-before.png");
                    }
                    // The camera keeps facing the watcher as the player steps behind the wall.
                    if (t == 22) aim(server, uuid, kind == CORNER ? base.add(5, 0, 0) : base, kind == TURN ? 140 : 0);
                    if (t == 32) {
                        require(!InkWatchers.shown(), "Watcher still present after losing sight at " + name);
                        still(c, "watcher-" + name + "-hidden.png");
                    }
                    if (t == 36) onServer(server, () -> teleport(server, player(server, uuid), base, viewYaw, viewPitch));
                    if (t == 48) {
                        require(!InkWatchers.shown(), "Watcher reappeared on looking back at " + name);
                        still(c, "watcher-" + name + "-after.png");
                        if (kind == CORNER) wall(server, false);
                        report.add(name + " ended the sighting and looking back did not bring it back");
                        kind++; stage = 0; scene = 0;
                    }
                }
                default -> throw new AssertionError("Unknown stage " + stage);
            }
        } catch (Throwable e) {
            done = true;
            try { Files.writeString(Path.of("INK_WATCHER_FAILED.txt"), e + "\n"); } catch (Exception ignored) {}
            e.printStackTrace();
            c.scheduleStop();
        }
    }

    /** Older servers may send a mob identifier. It must never select a creature or a player's skin. */
    private void checkLegacyPacket(MinecraftClient client) {
        var buf = new RegistryByteBuf(Unpooled.buffer(), client.world.getRegistryManager());
        try {
            buf.writeVarInt(0);
            buf.writeIdentifier(Identifier.ofVanilla("cow"));
            Vec3d.PACKET_CODEC.encode(buf, base);
            buf.writeFloat(45);
            buf.writeInt(123);
            buf.writeVarInt(800);
            var watcher = WatcherPayload.CODEC.decode(buf);
            require(watcher.equals(new WatcherPayload(WatcherRules.Kind.SHAPE, base, 45, 123, 800)) && !buf.isReadable(),
                    "Legacy packet did not decode to the human stranger");
            report.add("a legacy mob packet became the stranger");
        } finally {
            buf.release();
        }
    }

    private void wall(MinecraftServer server, boolean present) {
        var origin = BlockPos.ofFloored(base);
        onServer(server, () -> {
            var block = present ? Blocks.STONE_BRICKS : Blocks.AIR;
            for (int x = 3; x <= 7; x++) for (int y = 0; y < 4; y++)
                server.getOverworld().setBlockState(origin.add(x, y, 3), block.getDefaultState());
        });
    }

    /** A point {@code distance} blocks from a watcher, {@code degrees} round from the line toward {@code from}. */
    private static Vec3d around(Vec3d feet, Vec3d from, double degrees, double distance) {
        double a = Math.atan2(from.z - feet.z, from.x - feet.x) + Math.toRadians(degrees);
        return new Vec3d(feet.x + Math.cos(a) * distance, from.y, feet.z + Math.sin(a) * distance);
    }

    /** Puts the player at a point, looking at the watcher's chest, turned {@code aside} degrees off it. */
    private void aim(MinecraftServer server, UUID uuid, Vec3d at, double aside) {
        Vec3d feet = InkWatchers.feet();
        double eyeY = at.y + WatcherRules.EYES, dx = feet.x - at.x, dz = feet.z - at.z, dy = feet.y + WatcherRules.CHEST - eyeY;
        float yaw = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90 + aside);
        float pitch = (float) -Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz)));
        onServer(server, () -> teleport(server, player(server, uuid), at, yaw, pitch));
    }

    private static void teleport(MinecraftServer server, ServerPlayerEntity p, Vec3d at, float yaw, float pitch) {
        run(server, p, String.format(Locale.ROOT, "tp @s %.3f %.3f %.3f %.2f %.2f", at.x, at.y, at.z, yaw, pitch));
    }

    private static int count(MinecraftClient c) { int n = 0; for (var e : c.world.getEntities()) n++; return n; }
    private static int count(ServerPlayerEntity p) { int n = 0; for (var e : p.getEntityWorld().iterateEntities()) n++; return n; }

    private void finish(MinecraftClient c) throws Exception {
        Files.writeString(Path.of("INK_WATCHER_PASSED.txt"), "Ink watchers: " + String.join("; ", report)
                + ". Stills in screenshots/.\n");
        done = true; c.scheduleStop();
    }

    private void next() { stage++; scene = 0; }

    private void still(MinecraftClient c, String name) { ScreenshotRecorder.saveScreenshot(c.runDirectory, name, c.getFramebuffer(), 1, t -> {}); }

    private void onServer(MinecraftServer server, Runnable action) {
        server.execute(() -> {
            try { action.run(); }
            catch (Throwable e) { serverFailure = e.toString(); }
        });
    }

    private static void run(MinecraftServer server, ServerPlayerEntity p, String command) {
        server.getCommandManager().parseAndExecute(p.getCommandSource(), command);
    }
    private static ServerPlayerEntity player(MinecraftServer server, UUID id) { return server.getPlayerManager().getPlayer(id); }
    private static void require(boolean b, String why) { if (!b) throw new AssertionError(why); }
}
