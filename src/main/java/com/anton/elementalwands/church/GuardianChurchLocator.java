package com.anton.elementalwands.church;

import com.anton.elementalwands.world.SpreadSearch;
import com.anton.elementalwands.world.StructureArrival;
import java.util.List;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.registry.*;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.*;
import net.minecraft.text.*;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.*;
import net.minecraft.world.World;
import net.minecraft.world.gen.chunk.placement.*;
import net.minecraft.world.gen.structure.Structure;
import org.slf4j.LoggerFactory;

/** One scheduled structure-start request at a time; never waits for terrain on the tick thread. */
public final class GuardianChurchLocator {
    public static final Identifier ID=Identifier.of("elementalwands","guardian_church");
    private static final ChunkTicketType SEARCH_TICKET=Registry.register(Registries.TICKET_TYPE,
            Identifier.of("elementalwands","church_search"),new ChunkTicketType(0,ChunkTicketType.FOR_LOADING));
    private static final long TIMEOUT_NANOS=120_000_000_000L;
    private static Search active;

    private GuardianChurchLocator() {}
    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(GuardianChurchLocator::tick);
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> cancel());
    }
    public static boolean searching() { return active!=null; }
    public static String cancel() {
        if(active==null)return "No church search is running.";
        var search=active;active=null;search.release(); // clear first so a failed release cannot strand the search
        return "Church search cancelled.";
    }
    public static String start(ServerCommandSource source,int radius) {
        if(source.getWorld().getRegistryKey()!=World.OVERWORLD)return "Search for churches in the Overworld.";
        if(active!=null)return "A church search is already running ("+active.lookup.checked()+" candidates checked). Use /ew guardian church cancel to stop it.";
        var registry=source.getWorld().getRegistryManager().getOrThrow(RegistryKeys.STRUCTURE);
        var entry=registry.getOptional(RegistryKey.of(RegistryKeys.STRUCTURE,ID));
        if(entry.isEmpty())return "Church generation is unavailable in this world.";
        var placements=source.getWorld().getChunkManager().getStructurePlacementCalculator().getPlacements(entry.get());
        if(placements.isEmpty())return "No natural churches are configured for this world.";
        if(placements.stream().anyMatch(p -> !(p instanceof RandomSpreadStructurePlacement)))
            return "This world's church placement type is not supported by the incremental search.";
        active=new Search(source,entry.get(),radius);
        return "Searching for a natural church while the world keeps running. Coordinates will appear here. Use /ew guardian church cancel to stop.";
    }
    private static void tick(MinecraftServer server) {
        if(active==null)return;
        var search=active;
        if(search.source.getServer()!=server)return;
        try {
            if(search.source.getEntity() instanceof ServerPlayerEntity player
                    && (server.getPlayerManager().getPlayer(player.getUuid())!=player || player.getEntityWorld()!=search.world)) {
                cancel();return;
            }
            if(System.nanoTime()-search.started>TIMEOUT_NANOS) {
                search.say("Church search stopped after two minutes. Try searching from another area.");cancel();return;
            }
            search.step();
        } catch(Exception e) {
            LoggerFactory.getLogger("elementalwands-church").error("Church search failed",e);
            search.say("Church search failed; see the server log.");cancel();
        }
    }
    private static final class Search {
        final ServerCommandSource source;
        final ServerWorld world;
        final long started = System.nanoTime();
        final SpreadSearch lookup;
        Search(ServerCommandSource source, RegistryEntry<Structure> structure, int radius) {
            this.source = source;
            world = source.getWorld();
            lookup = new SpreadSearch(world, BlockPos.ofFloored(source.getPosition()), List.of(structure), SEARCH_TICKET, radius);
        }
        void say(String message) { source.sendFeedback(() -> Text.literal(message), false); }
        void release() { lookup.close(); }
        void step() {
            boolean done = lookup.step((structure, start) -> {
                var arrival = StructureArrival.of(world, structure, start);
                var pos = arrival == null ? lookup.lastLocatePos() : arrival;
                String y = arrival == null ? "~" : String.valueOf(pos.getY());
                var coordinates = Text.literal("[" + pos.getX() + ", " + y + ", " + pos.getZ() + "]")
                        .styled(style -> style.withUnderline(true).withClickEvent(new ClickEvent.SuggestCommand("/tp @s " + pos.getX() + " " + y + " " + pos.getZ())));
                source.sendFeedback(() -> Text.literal("Natural church: ").append(coordinates)
                        .append(arrival == null ? " (at the surface; the socket may be nearby)." : " (the entrance path, before the pedestal)."), false);
                LoggerFactory.getLogger("elementalwands-church").info("Incremental church locate found {} after {} candidates in {} ms",
                        pos, lookup.checked(), (System.nanoTime() - started) / 1_000_000);
                active = null;
                return true;
            });
            if (done && active != null) {
                say("No church found in this search. Try another area.");
                active = null;
            }
        }
    }
}
