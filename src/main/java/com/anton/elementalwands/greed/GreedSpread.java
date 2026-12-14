package com.anton.elementalwands.greed;

import com.anton.elementalwands.world.BossTrail;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.registry.RegistryKey;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.world.ServerWorldAccess;
import net.minecraft.world.World;

/**
 * Who catches greed: a mob spawning naturally, or with its chunk, rolls once ({@link GreedRules#roll}) using the boss
 * wins of the nearest player. Greed does not spread from mob to mob.
 *
 * <p>Chunk generation can run off the server thread, so the roll reads a snapshot of the players taken each second and
 * writes its result as a command tag on the new mob. {@link GreedMobs} turns the tag into the saved level when the mob
 * enters the world, on the server thread.</p>
 */
public final class GreedSpread {
    private GreedSpread() {}

    /** The tag a freshly rolled mob carries until it is loaded; the level's digit follows it. */
    static final String PENDING = "elementalwands.greed_pending_";

    private record Spot(RegistryKey<World> dimension, double x, double y, double z, int wins) {}
    private static volatile List<Spot> players = List.of();

    static void init() {
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (server.getTicks() % 20 != 0) return;
            List<Spot> spots = new ArrayList<>();
            for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
                if (p.isSpectator()) continue;
                spots.add(new Spot(p.getEntityWorld().getRegistryKey(), p.getX(), p.getY(), p.getZ(), BossTrail.wins(p)));
            }
            players = List.copyOf(spots);
        });
    }

    /** Called as any mob finishes its spawn setup (GreedSpawnMixin). */
    public static void onInitialize(MobEntity mob, ServerWorldAccess world, SpawnReason reason) {
        if (reason != SpawnReason.NATURAL && reason != SpawnReason.CHUNK_GENERATION) return;
        if (!GreedMobs.canCarry(mob)) return;
        int level = Math.min(GreedRules.roll(nearestWins(world, mob), mob.getRandom().nextDouble()), GreedMobs.maxLevel(mob));
        if (level > 0) mob.addCommandTag(PENDING + level);
    }

    private static int nearestWins(ServerWorldAccess world, MobEntity mob) {
        RegistryKey<World> dimension = world.toServerWorld().getRegistryKey();
        double best = GreedRules.WINS_RANGE * GreedRules.WINS_RANGE;
        int wins = 0;
        for (Spot s : players) {
            if (s.dimension() != dimension) continue;
            double d = mob.squaredDistanceTo(s.x(), s.y(), s.z());
            if (d < best) { best = d; wins = s.wins(); }
        }
        return wins;
    }
}
