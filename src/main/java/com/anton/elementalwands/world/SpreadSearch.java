package com.anton.elementalwands.world;

import com.anton.elementalwands.mixin.GuardianChurchChunkAccessor;
import java.util.ArrayDeque;
import java.util.Collection;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.function.BiPredicate;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.world.*;
import net.minecraft.structure.StructureStart;
import net.minecraft.util.math.*;
import net.minecraft.world.chunk.*;
import net.minecraft.world.gen.chunk.placement.*;
import net.minecraft.world.gen.structure.Structure;

/** A bounded, tick-driven search. Each caller owns its ticket type and closes the search on exit. */
public final class SpreadSearch implements AutoCloseable {
    private record Candidate(RandomSpreadStructurePlacement placement, ChunkPos pos) {}
    private final ServerWorld world;
    private final BlockPos origin;
    private final List<RegistryEntry<Structure>> structures;
    private final List<RandomSpreadStructurePlacement> placements;
    private final ArrayDeque<Candidate> candidates = new ArrayDeque<>();
    private final ChunkTicketType ticket;
    private final int radius;
    private static final int LOAD = ChunkLevels.getLevelFromType(ChunkLevelType.FULL)
            - ChunkLevels.getLevelFromStatus(ChunkStatus.STRUCTURE_STARTS);
    private int ring, checked;
    private BlockPos lastLocatePos;
    public int checked() { return checked; }
    public BlockPos lastLocatePos() { return lastLocatePos; }
    private Candidate pending;
    private CompletableFuture<OptionalChunk<Chunk>> future;

    public SpreadSearch(ServerWorld world, BlockPos origin, Collection<? extends RegistryEntry<Structure>> structures,
            ChunkTicketType ticket, int radius) {
        this.world = world;
        this.origin = origin;
        this.structures = List.copyOf(structures);
        this.ticket = ticket;
        this.radius = radius;
        var calculator = world.getChunkManager().getStructurePlacementCalculator();
        placements = structures.stream().flatMap(s -> calculator.getPlacements(s).stream())
                .filter(RandomSpreadStructurePlacement.class::isInstance)
                .map(RandomSpreadStructurePlacement.class::cast).distinct().toList();
    }

    /** True when exhausted or when the visitor accepts a real start. */
    public boolean step(BiPredicate<RegistryEntry<Structure>, StructureStart> visitor) {
        if (future != null) {
            if (!future.isDone()) return false;
            var chunk = future.getNow(null).orElse(null);
            lastLocatePos = pending.placement().getLocatePos(pending.pos());
            checked++;
            close();
            if (chunk == null) throw new IllegalStateException("Structure search chunk unloaded");
            for (var entry : structures) {
                var start = chunk.getStructureStart(entry.value());
                if (start != null && start.hasChildren() && visitor.test(entry, start)) return true;
            }
        }
        var calculator = world.getChunkManager().getStructurePlacementCalculator();
        if (candidates.isEmpty()) {
            if (ring > radius || placements.isEmpty()) return true;
            for (var placement : placements) {
                for (int dx = -ring; dx <= ring; dx++) for (int dz = -ring; dz <= ring; dz++) {
                    if (Math.abs(dx) != ring && Math.abs(dz) != ring) continue;
                    var pos = placement.getStartChunk(calculator.getStructureSeed(),
                            (origin.getX() >> 4) + placement.getSpacing() * dx,
                            (origin.getZ() >> 4) + placement.getSpacing() * dz);
                    candidates.add(new Candidate(placement, pos));
                }
            }
            ring++;
        }
        var candidate = candidates.removeFirst();
        var pos = candidate.pos();
        if (!candidate.placement().shouldGenerate(calculator, pos.x, pos.z)) {
            checked++;
            return false;
        }
        var manager = world.getChunkManager();
        pending = candidate;
        manager.addTicket(ticket, pos, LOAD);
        future = ((GuardianChurchChunkAccessor) manager).elementalwands$requestChunk(pos.x, pos.z, ChunkStatus.STRUCTURE_STARTS, true);
        return false;
    }

    /** Stops without losing the chunk in flight, so a later step carries on from it. */
    public void pause() {
        if (pending != null) candidates.addFirst(pending);
        close();
    }

    @Override public void close() {
        if (pending != null) world.getChunkManager().removeTicket(ticket, pending.pos(), LOAD);
        pending = null;
        future = null;
    }
}
