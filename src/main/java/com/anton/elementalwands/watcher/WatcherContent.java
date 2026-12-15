package com.anton.elementalwands.watcher;

import com.anton.elementalwands.arena.GuardianArenaManager;
import com.anton.elementalwands.arena.ShatteredNave;
import com.anton.elementalwands.crypt.HollowCryptRealm;
import com.anton.elementalwands.end.EndIntro;
import com.anton.elementalwands.entity.GuardianIntro;
import com.anton.elementalwands.entity.firstwizard.FirstWizardChangeScene;
import com.anton.elementalwands.entity.necromancer.NecromancerIntro;
import com.anton.elementalwands.entity.necromancer.NecromancerTransformScene;
import com.anton.elementalwands.entity.pyreking.PyreKingIntro;
import com.anton.elementalwands.hall.PyreHall;
import com.anton.elementalwands.summit.StormRocIntro;
import com.anton.elementalwands.summit.StormSummit;
import com.anton.elementalwands.util.WandLoadouts;
import com.anton.elementalwands.world.BossTrail;
import com.mojang.brigadier.CommandDispatcher;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.registry.RegistryKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.world.World;

/**
 * Ink watchers: human figures shown to one player, which vanish when lost from view. The server's only part is deciding when
 * a player is watched, by what and from where, and telling that one player ({@link WatcherPayload}). It makes no
 * entity, changes no block, saves nothing, and nobody else is told; the figure is the receiving client's
 * ({@code client/WatcherClient}). The rules are {@link WatcherRules}.
 */
public final class WatcherContent {
    private static final class Watch {
        /** A roll won and waiting for a quiet moment and a place, until this tick. */
        int pendingUntil = -1;
        /** No roll wins before this tick (the rest after the last watcher). */
        int restUntil;
        /** The last watcher counts as out until this tick. */
        int outUntil;
    }
    private static final Map<UUID, Watch> WATCHES = new HashMap<>();

    private WatcherContent() {}

    public static void init() {
        PayloadTypeRegistry.playS2C().register(WatcherPayload.ID, WatcherPayload.CODEC);
        ServerTickEvents.END_SERVER_TICK.register(WatcherContent::tick);
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> WATCHES.remove(handler.getPlayer().getUuid()));
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> WATCHES.clear());
        CommandRegistrationCallback.EVENT.register((dispatcher, registries, environment) -> register(dispatcher));
    }

    private static Watch watch(ServerPlayerEntity p) { return WATCHES.computeIfAbsent(p.getUuid(), key -> new Watch()); }

    private static void tick(MinecraftServer server) {
        int now = server.getTicks();
        for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
            // Stagger players. Every roll is also a retry tick.
            if ((now + player.getId()) % WatcherRules.RETRY == 0)
                advance(player, now, player.getRandom());
        }
    }

    /** A winning roll can wait for quiet. No position search happens before the first trail victory. */
    static boolean advance(ServerPlayerEntity player, int now, net.minecraft.util.math.random.Random random) {
        boolean roll = (now + player.getId()) % WatcherRules.ROLL_EVERY == 0;
        Watch w = WATCHES.get(player.getUuid());
        if (!roll && (w == null || w.pendingUntil < now)) return false;
        if (w != null && (now < w.restUntil || now < w.outUntil)) return false;
        int wins = BossTrail.wins(player);
        if (wins == 0) {
            if (w != null) w.pendingUntil = -1;
            return false;
        }
        if (w == null) w = watch(player);
        if (roll && w.pendingUntil < now && WatcherRules.wins(wins, random.nextDouble()))
            w.pendingUntil = now + WatcherRules.PENDING;
        if (w.pendingUntil < now || WatcherRules.blocked(moment(player, now)) != null) return false;
        return send(player, WatcherRules.pick(wins, random.nextDouble()), false, now) == null;
    }

    /** What a watcher cares about in a player right now. */
    static WatcherRules.Moment moment(ServerPlayerEntity p, int now) {
        return new WatcherRules.Moment(p.isAlive(), p.isSpectator(), bossRealm(p.getEntityWorld().getRegistryKey()),
                GuardianArenaManager.isParticipant(p), cinematic(p), WandLoadouts.combatTicks(p) > 0,
                now < watch(p).outUntil, p.isSleeping(), p.isSubmergedInWater());
    }

    /** The boss realms, and the End, where the last fight is. Every boss fight happens in one of them. */
    private static boolean bossRealm(RegistryKey<World> world) {
        return world == ShatteredNave.WORLD || world == HollowCryptRealm.WORLD || world == StormSummit.WORLD
                || world == PyreHall.WORLD || world == World.END;
    }

    private static boolean cinematic(ServerPlayerEntity p) {
        return GuardianIntro.watching(p) || NecromancerIntro.watching(p) || NecromancerTransformScene.watching(p)
                || StormRocIntro.watching(p) || PyreKingIntro.watching(p) || EndIntro.watching(p) || FirstWizardChangeScene.watching(p);
    }

    /**
     * Sends a watcher to one player. Returns why it could
     * not, or null once it is sent.
     */
    private static String send(ServerPlayerEntity p, WatcherRules.Kind kind, boolean ahead, int now) {
        if (!ServerPlayNetworking.canSend(p, WatcherPayload.ID)) return "their client cannot draw one";
        var random = p.getRandom();
        var spot = WatcherSpots.find(p, ahead, random);
        if (spot == null) return "no place to stand " + (int) WatcherRules.NEAR + " to " + (int) WatcherRules.FAR
                + " blocks away that they could see" + (ahead ? " ahead of them" : " off to one side");
        int linger = WatcherRules.linger(random.nextDouble());
        ServerPlayNetworking.send(p, new WatcherPayload(kind, spot.feet(), spot.yaw(), random.nextInt(), linger));
        Watch w = watch(p);
        w.pendingUntil = -1;
        w.outUntil = now + WatcherRules.outFor(linger);
        w.restUntil = now + WatcherRules.REST;
        return null;
    }

    // ---- Review command ------------------------------------------------------------------------------

    /**
     * {@code /ew watcher <shape|self> [ahead]} sends yourself one at once, ignoring the odds and what
     * would stop a roll (it still needs a place to stand); "ahead" puts it in front of you instead of to one side.
     * {@code /ew watcher status} says what the rolls are doing for you.
     */
    private static void register(CommandDispatcher<ServerCommandSource> dispatcher) {
        var root = CommandManager.literal("watcher").requires(source -> source.hasPermissionLevel(2));
        for (WatcherRules.Kind kind : WatcherRules.Kind.values()) {
            String name = kind.name().toLowerCase(Locale.ROOT);
            root.then(CommandManager.literal(name)
                    .executes(c -> summon(c.getSource(), kind, false))
                    .then(CommandManager.literal("ahead").executes(c -> summon(c.getSource(), kind, true))));
        }
        root.then(CommandManager.literal("status").executes(c -> {
            ServerPlayerEntity p = c.getSource().getPlayerOrThrow();
            int now = p.getEntityWorld().getServer().getTicks(), wins = BossTrail.wins(p);
            if (wins == 0) return reply(c.getSource(), "No natural sightings until you beat your first trail boss.");
            Watch w = watch(p);
            String blocked = WatcherRules.blocked(moment(p, now));
            return reply(c.getSource(), String.format(Locale.ROOT,
                    "Ink watchers: %d trail wins, one roll a minute at 1 in %d (one every %.0f minutes on average). %s%s%s",
                    wins, Math.round(1 / WatcherRules.chance(wins)), WatcherRules.averageMinutes(wins),
                    w.pendingUntil >= now ? "A won roll is waiting for a place. " : "",
                    now < w.restUntil ? "Resting for " + (w.restUntil - now) / 20 + " s. " : "",
                    blocked == null ? "Nothing stops one now." : "Stopped now: " + blocked + "."));
        }));
        dispatcher.register(CommandManager.literal("ew").then(root));
    }

    private static int summon(ServerCommandSource source, WatcherRules.Kind kind, boolean ahead) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayerEntity p = source.getPlayerOrThrow();
        String failed = send(p, kind, ahead, p.getEntityWorld().getServer().getTicks());
        return reply(source, failed == null ? "An ink watcher (" + kind.name().toLowerCase(Locale.ROOT) + ") is out for you. Only you can see it."
                : "No watcher: " + failed + ".");
    }

    private static int reply(ServerCommandSource source, String message) {
        source.sendFeedback(() -> Text.literal(message), false);
        return 1;
    }
}
