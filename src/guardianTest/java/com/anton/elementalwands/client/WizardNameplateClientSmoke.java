package com.anton.elementalwands.client;

import com.anton.elementalwands.data.EWAttachments;
import com.anton.elementalwands.data.WizardAffinity;
import com.anton.elementalwands.network.ModNetworking;
import com.anton.elementalwands.registry.ModItems;
import com.anton.elementalwands.util.WandProgression;
import com.mojang.authlib.GameProfile;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.OtherClientPlayerEntity;
import net.minecraft.client.option.Perspective;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.util.ScreenshotRecorder;
import net.minecraft.entity.EntityPose;
import net.minecraft.item.ItemStack;
import net.minecraft.network.ClientConnection;
import net.minecraft.network.NetworkSide;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.c2s.common.SyncedClientOptions;
import net.minecraft.network.packet.s2c.play.PlayerListS2CPacket;
import net.minecraft.resource.DataConfiguration;
import net.minecraft.resource.featuretoggle.FeatureFlags;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.PlayerManager;
import net.minecraft.server.network.ConnectedClientData;
import net.minecraft.server.network.ServerPlayNetworkHandler;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.Difficulty;
import net.minecraft.world.GameMode;
import net.minecraft.world.GameRules;
import net.minecraft.world.Heightmap;
import net.minecraft.world.gen.GeneratorOptions;
import net.minecraft.world.gen.WorldPresets;
import net.minecraft.world.level.LevelInfo;
import org.lwjgl.glfw.GLFW;

/**
 * Hidden, muted native check of the wizard line over other players' names (WizardNameplate). Six scripted players
 * stand in a row, one per element and one with none; the real player watches as a spectator. It asserts that the
 * element and level reach this client through the synced attachments, that the player renderer builds the expected
 * title (and none for the player with no element), and that a level-up and an element reset change it. Screenshots
 * show the row, each pair up close, a sneaking player and players behind a wall; their appearance needs a look.
 */
public final class WizardNameplateClientSmoke implements ClientModInitializer {
    private record Wizard(String name, WizardAffinity affinity, int level, double x) {}
    private static final List<Wizard> WIZARDS = List.of(
            new Wizard("Ember", WizardAffinity.FIRE, 1, -7.5),
            new Wizard("Gale", WizardAffinity.WIND, 3, -4.5),
            new Wizard("Basalt", WizardAffinity.STONE, 4, -1.5),
            new Wizard("Fern", WizardAffinity.NATURE, 6, 1.5),
            new Wizard("Nova", WizardAffinity.SPACE, 2, 4.5),
            new Wizard("Plain", WizardAffinity.NONE, 0, 7.5));
    /** Element XP at the start of each level; see ElementLevels. */
    private static final double[] LEVEL_XP = {0, 0, 240, 600, 1140, 1920, 3000};
    private boolean started, arranged, done;
    private volatile boolean ready;
    private volatile String serverFailure;
    private int ticks, scene, floor, shots;
    private UUID watcher;

    public void onInitializeClient() { ClientTickEvents.END_CLIENT_TICK.register(this::tick); }

    private void tick(MinecraftClient c) {
        if (done || c.getOverlay() != null) return;
        try {
            if (++ticks > 3000) throw new AssertionError("Wizard nameplate client timeout");
            if (!started) {
                started = true; c.options.pauseOnLostFocus = false; c.options.tutorialStep = net.minecraft.client.tutorial.TutorialStep.NONE;
                c.options.getSoundVolumeOption(SoundCategory.MASTER).setValue(0.0);
                GLFW.glfwSetWindowSize(c.getWindow().getHandle(), 1280, 720);
                GLFW.glfwHideWindow(c.getWindow().getHandle());
                c.options.getFov().setValue(70);
                c.createIntegratedServerLoader().createAndStart("nameplate-" + System.currentTimeMillis(),
                        new LevelInfo("Wizard nameplate verification", GameMode.SURVIVAL, false, Difficulty.PEACEFUL, true,
                                new GameRules(FeatureFlags.DEFAULT_ENABLED_FEATURES), DataConfiguration.SAFE_MODE),
                        new GeneratorOptions(817L, false, false), WorldPresets::createTestOptions, null);
                return;
            }
            if (c.world == null || c.player == null || c.getServer() == null) return;
            var server = c.getServer(); watcher = c.player.getUuid();
            if (!arranged) {
                arranged = true;
                server.execute(() -> { try { arrange(server); ready = true; } catch (Throwable e) { serverFailure = e.toString(); } });
                return;
            }
            if (serverFailure != null) throw new AssertionError(serverFailure);
            if (!ready) return;
            int t = ++scene;
            // The hub is left open for its own picture at the end.
            if (t < 545 || t > 560) c.setScreen(null);
            WandWelcome.reset();
            // The name labels follow the HUD: F1 would hide them.
            c.options.hudHidden = false;
            c.options.setPerspective(Perspective.FIRST_PERSON);

            if (t == 1) view(c, server, 0, -9.5);
            if (t == 40) {
                for (var w : WIZARDS) require(other(c, w.name()) != null, w.name() + " never appeared on the client");
                server.execute(() -> { try { for (var w : WIZARDS) choose(server, w, w.affinity(), w.level()); } catch (Throwable e) { serverFailure = e.toString(); } });
            }
            if (t == 80) for (var w : WIZARDS) expect(c, w.name(), w.affinity(), w.level());
            if (t == 90) shot(c, "row");
            if (t == 100) view(c, server, -6, -3.5);
            if (t == 130) shot(c, "fire-wind");
            if (t == 140) view(c, server, 0, -3.5);
            if (t == 170) shot(c, "stone-nature");
            if (t == 180) view(c, server, 6, -3.5);
            if (t == 210) shot(c, "space-none");
            // Sneaking: the line stays, dimmed and hidden behind walls, as the name is.
            if (t == 220) { act(server, "Fern", p -> { p.setSneaking(true); p.setPose(EntityPose.CROUCHING); }); view(c, server, 0, -3.5); }
            if (t == 250) shot(c, "nature-sneaking");
            if (t == 260) act(server, "Fern", p -> { p.setSneaking(false); p.setPose(EntityPose.STANDING); });
            // Behind a wall the line shows faintly through it, as the name does.
            if (t == 260) server.execute(() -> wall(server, true));
            if (t == 270) view(c, server, -6, -5.5);
            if (t == 300) shot(c, "fire-wind-behind-wall");
            // A level-up and an element reset reach the line.
            if (t == 310) {
                server.execute(() -> wall(server, false));
                server.execute(() -> { try { choose(server, WIZARDS.get(0), WizardAffinity.FIRE, 4); reset(server, "Gale"); } catch (Throwable e) { serverFailure = e.toString(); } });
                view(c, server, -6, -3.5);
            }
            if (t == 350) { expect(c, "Ember", WizardAffinity.FIRE, 4); expect(c, "Gale", WizardAffinity.NONE, 0); shot(c, "fire-levelled-wind-reset"); }
            // Choosing Wind again brings the line back, so the later views show all five elements.
            if (t == 352) server.execute(() -> { try { choose(server, WIZARDS.get(1), WizardAffinity.WIND, 3); } catch (Throwable e) { serverFailure = e.toString(); } });
            // Death: the saved element and XP reach the respawned player in the same event the line's sync listens
            // to; the level must survive whichever runs first.
            if (t == 360) server.execute(() -> { try { dieAndRespawn(server, "Ember", 4); } catch (Throwable e) { serverFailure = e.toString(); } });
            if (t == 400) { expect(c, "Ember", WizardAffinity.FIRE, 4); expect(c, "Gale", WizardAffinity.WIND, 3); view(c, server, 0, -9.5); }
            if (t == 420) shot(c, "row-after-respawn");
            // From steeply above, the line must still clear the name.
            if (t == 425) view(c, server, 0, -2.5, 6.5, 61);
            if (t == 445) shot(c, "steep-from-above");
            // The watcher's own level-up: the banner over the view, then the hub with the wizard beside the paper.
            if (t == 455) server.execute(() -> { try {
                var p = server.getPlayerManager().getPlayer(watcher);
                p.changeGameMode(GameMode.CREATIVE);
                // A wand in hand brings up the spell HUD, whose icon frames the banner's frame is taken from.
                p.setStackInHand(Hand.MAIN_HAND, new ItemStack(ModItems.FRACTURED_WAND));
                p.setAttached(EWAttachments.AFFINITY, WizardAffinity.FIRE.name());
                ModNetworking.syncPlayerData(p);
                WandProgression.experience(p, WizardAffinity.FIRE, LEVEL_XP[3] + 100 - WandProgression.get(p, WizardAffinity.FIRE).xp());
            } catch (Throwable e) { serverFailure = e.toString(); } });
            if (t == 475) shot(c, "level-up-banner");
            if (t == 545) {
                require(ClientPlayerData.getAffinity() == WizardAffinity.FIRE, "The watcher's element did not reach the client");
                c.setScreen(new com.anton.elementalwands.client.screen.WandHubScreen());
            }
            if (t == 558) {
                require(c.currentScreen instanceof com.anton.elementalwands.client.screen.WandHubScreen, "The hub did not stay open");
                shot(c, "hub-wizard");
            }
            if (t == 565) {
                Files.writeString(Path.of("NAMEPLATE_CLIENT_PASSED.txt"), "Wizard nameplate client passed: six scripted players reached this client"
                        + " with their element and level, the player renderer built each expected title and none without an element,"
                        + " a level-up and an element reset changed it, and a level 4 wizard kept it through death and respawn."
                        + " The watcher's own level-up and the hub were pictured. "
                        + shots + " screenshots. Appearance requires inspection.\n");
                done = true; c.scheduleStop();
            }
        } catch (Throwable e) {
            e.printStackTrace();
            try { Files.writeString(Path.of("NAMEPLATE_CLIENT_FAILED.txt"), e.toString()); } catch (Exception ignored) {}
            done = true; c.scheduleStop();
        }
    }

    private void arrange(MinecraftServer server) throws Exception {
        var w = server.getOverworld(); floor = w.getTopY(Heightmap.Type.MOTION_BLOCKING, 0, 0) + 2;
        for (int x = -16; x <= 16; x++) for (int z = -16; z <= 12; z++) {
            w.setBlockState(new BlockPos(x, floor - 1, z), Blocks.GRASS_BLOCK.getDefaultState());
            for (int y = 0; y < 12; y++) w.setBlockState(new BlockPos(x, floor + y, z), Blocks.AIR.getDefaultState());
        }
        w.setTimeOfDay(6000); w.setWeather(6000, 0, false, false);
        w.getGameRules().get(GameRules.DO_DAYLIGHT_CYCLE).set(false, server);
        w.getGameRules().get(GameRules.DO_MOB_SPAWNING).set(false, server);
        var p = server.getPlayerManager().getPlayer(watcher);
        p.setAttached(EWAttachments.WELCOME_SEEN, true);
        p.changeGameMode(GameMode.SPECTATOR);
        for (var wizard : WIZARDS) scripted(server, p, wizard.name(), wizard.x(), floor, .5);
    }

    /**
     * A simulated player the real client can see, holding a wand. The player-list entry goes out before the player
     * enters the world: the client drops a player's spawn (and with it the synced attachments) when it has no entry yet.
     */
    @SuppressWarnings("unchecked")
    private ServerPlayerEntity scripted(MinecraftServer server, ServerPlayerEntity viewer, String name, double x, double y, double z) throws Exception {
        var world = server.getOverworld();
        UUID uuid = UUID.nameUUIDFromBytes(("wizard-nameplate-" + name).getBytes(StandardCharsets.UTF_8));
        GameProfile profile = new GameProfile(uuid, name);
        ServerPlayerEntity player = new ServerPlayerEntity(server, world, profile, SyncedClientOptions.createDefault());
        ClientConnection connection = new ClientConnection(NetworkSide.SERVERBOUND) {
            @Override public void send(Packet<?> packet) {}
            @Override public void send(Packet<?> packet, io.netty.channel.ChannelFutureListener listener) {}
            @Override public void send(Packet<?> packet, io.netty.channel.ChannelFutureListener listener, boolean flush) {}
            @Override public void flush() {}
            @Override public boolean isOpen() { return true; }
        };
        player.networkHandler = new ServerPlayNetworkHandler(server, connection, player, ConnectedClientData.createDefault(profile, false));
        player.refreshPositionAndAngles(x, y, z, 180, 0);
        player.setHeadYaw(180); player.setBodyYaw(180);
        // Before it joins: simulated players never tick, so a later change of equipment is never sent.
        player.setStackInHand(Hand.MAIN_HAND, new ItemStack(ModItems.FRACTURED_WAND));
        var field = PlayerManager.class.getDeclaredField("playerMap");
        field.setAccessible(true);
        ((Map<UUID, ServerPlayerEntity>) field.get(server.getPlayerManager())).put(uuid, player);
        server.getPlayerManager().getPlayerList().add(player);
        viewer.networkHandler.sendPacket(PlayerListS2CPacket.entryFromPlayer(List.of(player)));
        world.onPlayerConnected(player);
        player.setLoaded(true);
        return player;
    }

    /** The element and level as the game gives them: the affinity command's steps, then XP earned in that element. */
    private static void choose(MinecraftServer server, Wizard wizard, WizardAffinity affinity, int level) {
        var p = server.getPlayerManager().getPlayer(uuid(wizard.name()));
        p.setAttached(EWAttachments.AFFINITY, affinity.name());
        ModNetworking.syncPlayerData(p);
        if (affinity == WizardAffinity.NONE) return;
        double needed = LEVEL_XP[level] - WandProgression.get(p, affinity).xp();
        if (needed > 0) WandProgression.experience(p, affinity, needed);
        require(p.getAttachedOrElse(EWAttachments.WIZARD_LEVEL, 0) == level, wizard.name() + " was not given level " + level + " on the server");
    }
    private static void reset(MinecraftServer server, String name) {
        var p = server.getPlayerManager().getPlayer(uuid(name));
        p.setAttached(EWAttachments.AFFINITY, WizardAffinity.NONE.name());
        ModNetworking.syncPlayerData(p);
        require(p.getAttachedOrElse(EWAttachments.WIZARD_LEVEL, 0) == 0, name + " kept a level after resetting their element");
    }
    private void dieAndRespawn(MinecraftServer server, String name, int level) {
        var p = server.getPlayerManager().getPlayer(uuid(name));
        double x = p.getX();
        p.kill(p.getEntityWorld());
        com.anton.elementalwands.arena.GuardianNaveSmokeMod.respawn(server, p);
        var respawned = server.getPlayerManager().getPlayer(uuid(name));
        require(respawned != p, name + " was not replaced on respawn");
        int shared = respawned.getAttachedOrElse(EWAttachments.WIZARD_LEVEL, 0);
        require(shared == level, name + " has level " + shared + " on the server after respawning, not " + level);
        // Back to its place in the row, for the screenshot.
        respawned.teleport(server.getOverworld(), x, floor, .5, java.util.Set.of(), 180, 0, false);
    }
    private void act(MinecraftServer server, String name, java.util.function.Consumer<ServerPlayerEntity> action) {
        server.execute(() -> { try { action.accept(server.getPlayerManager().getPlayer(uuid(name))); } catch (Throwable e) { serverFailure = e.toString(); } });
    }
    private void wall(MinecraftServer server, boolean up) {
        var w = server.getOverworld();
        for (int x = -10; x <= -2; x++) for (int y = 0; y < 4; y++)
            w.setBlockState(new BlockPos(x, floor + y, -2), up ? Blocks.STONE_BRICKS.getDefaultState() : Blocks.AIR.getDefaultState());
    }
    private static UUID uuid(String name) { return UUID.nameUUIDFromBytes(("wizard-nameplate-" + name).getBytes(StandardCharsets.UTF_8)); }

    /** The watcher stands at (x, z) looking along the row's normal, eyes a little above the scripted players' heads. */
    private void view(MinecraftClient c, MinecraftServer server, double x, double z) { view(c, server, x, z, .6, 6); }
    private void view(MinecraftClient c, MinecraftServer server, double x, double z, double height, float pitch) {
        server.execute(() -> server.getPlayerManager().getPlayer(watcher).networkHandler.requestTeleport(x + .5, floor + height, z, 0, pitch));
        c.player.setYaw(0); c.player.setHeadYaw(0); c.player.setPitch(pitch);
    }

    private static OtherClientPlayerEntity other(MinecraftClient c, String name) {
        for (var player : c.world.getPlayers())
            if (player instanceof OtherClientPlayerEntity other && other.getGameProfile().name().equals(name)) return other;
        return null;
    }

    /** What this client knows of the player, and the title its player renderer builds from that. */
    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void expect(MinecraftClient c, String name, WizardAffinity affinity, int level) throws ReflectiveOperationException {
        var player = other(c, name);
        require(player != null, name + " is not on the client");
        require(EWAttachments.getAffinity(player) == affinity, name + " has " + EWAttachments.getAffinity(player) + " on the client, not " + affinity);
        int synced = player.getAttachedOrElse(EWAttachments.WIZARD_LEVEL, 0);
        require(synced == level, name + " has level " + synced + " on the client, not " + level);
        EntityRenderer renderer = c.getEntityRenderDispatcher().getRenderer(player);
        var state = (PlayerEntityRenderState) renderer.getAndUpdateRenderState(player, 1f);
        require(state.displayName != null, name + "'s name label is not shown, so the check proves nothing");
        var field = WizardNameplate.class.getDeclaredField("TITLE");
        field.setAccessible(true);
        Text title = state.getData((RenderStateDataKey<Text>) field.get(null));
        if (affinity == WizardAffinity.NONE) { require(title == null, name + " has no element but a title: " + (title == null ? "" : title.getString())); return; }
        String element = affinity.name().charAt(0) + affinity.name().substring(1).toLowerCase(java.util.Locale.ROOT);
        String expected = element + " · Level " + level;
        require(title != null && title.getString().endsWith(" " + expected) && title.getString().length() == expected.length() + 2,
                name + "'s title is " + (title == null ? "missing" : "\"" + title.getString() + "\"") + ", not the emblem and \"" + expected + "\"");
    }

    private void shot(MinecraftClient c, String name) {
        shots++;
        ScreenshotRecorder.saveScreenshot(c.runDirectory, name + ".png", c.getFramebuffer(), 1, text -> {});
    }
    private static void require(boolean b, String message) { if (!b) throw new AssertionError(message); }
}
