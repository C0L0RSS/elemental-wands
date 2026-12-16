package com.anton.elementalwands.watcher;

import com.anton.elementalwands.arena.GuardianNaveSmokeMod;
import com.anton.elementalwands.client.WandWelcome;
import com.anton.elementalwands.client.watcher.InkWatchers;
import com.anton.elementalwands.data.EWAttachments;
import com.anton.elementalwands.world.BossTrail;
import com.anton.elementalwands.world.ReadyTerrain;
import com.anton.elementalwands.world.TrailSite;
import com.mojang.authlib.GameProfile;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.network.packet.c2s.common.SyncedClientOptions;
import net.minecraft.network.packet.s2c.play.PlayerListS2CPacket;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ChunkTicketType;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.GameMode;
import net.minecraft.world.GameRules;

/** Advance the actual sighting scheduler with a winning roll in a disposable, muted flat world. */
public final class WatcherTrailSmoke implements ModInitializer {
    private int age, afterRest;
    private volatile WatcherRules.Kind received;
    private ServerPlayerEntity neighbor;
    private List<CustomPayload> heard;
    private boolean done;

    @Override public void onInitialize() {
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.player == null || client.world == null) return;
            WandWelcome.reset();
            if (InkWatchers.shown()) received = InkWatchers.kind();
        });
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (done || server.getPlayerManager().getPlayerList().isEmpty()) return;
            try {
                tick(server, server.getPlayerManager().getPlayerList().getFirst());
            } catch (Throwable failure) {
                failure.printStackTrace();
                try { Files.writeString(Path.of("WATCHER_TRAIL_FAILED.txt"), age + " " + failure); }
                catch (Exception e) { e.printStackTrace(); }
                done = true;
                server.stop(false);
            }
        });
    }

    private void tick(MinecraftServer server, ServerPlayerEntity player) throws Exception {
        var world = server.getOverworld();
        if (++age == 20) {
            world.getGameRules().get(GameRules.DO_MOB_SPAWNING).set(false, server);
            world.getGameRules().get(GameRules.DO_DAYLIGHT_CYCLE).set(false, server);
            world.setTimeOfDay(6000);
            player.setAttached(EWAttachments.WELCOME_SEEN, true);
            player.teleport(world, .5, world.getBottomY() + 4, .5, Set.of(), 0, 0, false);
            player.changeGameMode(GameMode.CREATIVE);
        }
        if (age == 150) {
            // Introduce the scripted client before moving it into tracking range.
            neighbor = GuardianNaveSmokeMod.player(server, UUID.randomUUID(), "InkNeighbor", 3000, 180, 3000);
            player.networkHandler.sendPacket(PlayerListS2CPacket.entryFromPlayer(List.of(neighbor)));
            neighbor.teleport(world, player.getX() + 2, player.getY(), player.getZ(), Set.of(), 0, 0, false);
            neighbor.setLoaded(true);
            neighbor.onTeleportationDone();
            heard = GuardianNaveSmokeMod.listen(neighbor, WatcherPayload.ID);
        }
        if (age == 170) {
            var commands = server.getCommandManager().getDispatcher().getRoot().getChild("ew");
            var review = commands.getChild("watcher");
            require(review != null && review.getChild("status") != null && review.getChild("shape") != null
                    && review.getChild("self") != null && !review.canUse(player.getCommandSource().withLevel(0))
                    && review.canUse(player.getCommandSource().withLevel(2)), "Watcher review must be operator-only");
            skipGeneratingTerrain(server);
            int at = WatcherRules.ROLL_EVERY - player.getId();
            require(BossTrail.wins(player) == 0, "Test world already had wins");
            require(!WatcherContent.advance(player, at, winningRoll()), "Watcher before a boss");
            credit(server, player, TrailSite.CHURCH);
            at += WatcherRules.ROLL_EVERY;
            require(BossTrail.wins(player) == 1, "Victory was not credited");
            require(WatcherContent.advance(player, at, winningRoll()), "First sighting missing");
            afterRest = at + WatcherRules.REST;
        }
        if (age == 200) {
            require(received == WatcherRules.Kind.SHAPE, "First win showed " + received);
            credit(server, player, TrailSite.CHURCH);
            credit(server, player, TrailSite.GRAVEYARD);
            credit(server, player, TrailSite.AERIE);
            require(BossTrail.wins(player) == 3, "A repeat victory counted twice");
            credit(server, player, TrailSite.GATE);
            require(BossTrail.wins(player) == 4, "Missing final trail win");
            require(!WatcherContent.advance(player, afterRest - WatcherRules.ROLL_EVERY, winningRoll()),
                    "Second watcher during the rest interval");
            player.changeGameMode(GameMode.SPECTATOR);
            require(!WatcherContent.advance(player, afterRest, winningRoll()), "Sighted in spectator mode");
            player.changeGameMode(GameMode.CREATIVE);
            require(WatcherContent.advance(player, afterRest + WatcherRules.RETRY, doubleRoll()),
                    "Won roll did not retry in a quiet moment");
        }
        if (age == 240) {
            require(received == WatcherRules.Kind.SELF, "Four wins failed to deliver the double");
            require(neighbor.squaredDistanceTo(player) < 16 && heard.stream().noneMatch(WatcherPayload.class::isInstance),
                    "The bystander moved away or received someone else's sighting");
            require(BossTrail.wins(neighbor) == 0, "Neighbor inherited trail progress");
            credit(server, neighbor, TrailSite.CHURCH);
            int at = WatcherRules.ROLL_EVERY * 2 - neighbor.getId();
            require(WatcherContent.advance(neighbor, at, winningRoll()), "Another player's cooldown blocked the neighbor");
        }
        if (age == 260) {
            var sightings = heard.stream().filter(WatcherPayload.class::isInstance).map(WatcherPayload.class::cast).toList();
            require(sightings.size() == 1 && sightings.getFirst().kind() == WatcherRules.Kind.SHAPE
                    && received == WatcherRules.Kind.SELF, "Neighbor's first sighting was missing or shared");
            Files.writeString(Path.of("WATCHER_TRAIL_PASSED.txt"),
                    "Operator-only review. Skipped generating terrain. No pre-boss sighting. First win sent ink. Repeat win ignored. Rest, spectator deferral, retry, fourth-win double and independent sightings for adjacent players passed.");
            done = true;
            server.stop(false);
        }
    }

    private static void skipGeneratingTerrain(MinecraftServer server) {
        var world = server.getOverworld();
        var chunks = world.getChunkManager();
        var target = new ChunkPos(-800, 900);
        int x = target.getCenterX(), z = target.getCenterZ();
        // Place a detached viewer so the first ahead candidate lands in this otherwise cold chunk.
        var viewer = new ServerPlayerEntity(server, world, new GameProfile(UUID.randomUUID(), "WatcherProbe"),
                SyncedClientOptions.createDefault());
        var random = Random.create(19L);
        double angle = Math.toRadians((random.nextDouble() * 2 - 1) * WatcherRules.AHEAD);
        double distance = WatcherRules.NEAR + random.nextDouble() * (WatcherRules.FAR - WatcherRules.NEAR);
        viewer.refreshPositionAndAngles(x + .5 + Math.sin(angle) * distance, world.getBottomY() + 4,
                z + .5 - Math.cos(angle) * distance, 0, 0);
        var pending = chunks.addChunkLoadingTicket(ChunkTicketType.PLAYER_LOADING, target, 0);
        try {
            require(chunks.isChunkLoaded(target.x, target.z) && chunks.getWorldChunk(target.x, target.z) == null,
                    "Fixture needs a ticketed chunk that is still generating");
            require(!ReadyTerrain.covers(world, x + 1, z + 1, x - 1, z - 1), "Patrol accepted pending terrain");
            require(WatcherSpots.find(viewer, true, Random.create(19L)) == null, "Watcher found a spot on cold terrain");
            require(!pending.isDone() && chunks.getWorldChunk(target.x, target.z) == null,
                    "Watcher search waited for terrain");
        } finally {
            chunks.removeTicket(ChunkTicketType.PLAYER_LOADING, target, 0);
        }
    }

    private static void credit(MinecraftServer server, ServerPlayerEntity p, TrailSite site) {
        BossTrail.victory(server, List.of(p.getUuidAsString()), site, p.getBlockPos());
    }

    private static Random winningRoll() {
        for (long seed = 0; seed < 100000; seed++) {
            var random = Random.create(seed);
            if (WatcherRules.wins(1, random.nextDouble()) && random.nextDouble() >= .5) return Random.create(seed);
        }
        throw new AssertionError("No seed won");
    }

    private static Random doubleRoll() {
        var random = winningRoll();
        random.nextDouble();
        return random;
    }

    private static void require(boolean condition, String why) {
        if (!condition) throw new AssertionError(why);
    }
}
