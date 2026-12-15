package com.anton.elementalwands.counting;

import com.google.gson.Gson;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import net.minecraft.util.BlockRotation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;

final class CountingLedger {
    record Site(long scale, BlockRotation rotation, CountingHouseRules.Balance balance) {
        Site {
            Objects.requireNonNull(rotation);
            Objects.requireNonNull(balance);
        }

        BlockPos at(BlockPos templatePos) {
            return BlockPos.fromLong(scale).add(templatePos.subtract(CountingHouseStructure.SCALE).rotate(rotation));
        }

        long chunk() { return ChunkPos.toLong(BlockPos.fromLong(scale)); }

        Site with(CountingHouseRules.Balance value) { return new Site(scale, rotation, value); }
    }
    private record Snapshot(int version, List<Site> sites) {}
    private static final Gson JSON = new Gson();
    private final Path records;
    // A generated house fits inside one chunk. Finding a house on chunk load is a single lookup.
    private final Long2ObjectOpenHashMap<Site> entries = new Long2ObjectOpenHashMap<>();
    private final Set<Long> restoredEntrances = new HashSet<>();
    /** Houses shown as restored whose file entry still says rebuilding, until the world itself has been saved. */
    private final Set<Long> held = new HashSet<>();

    CountingLedger(Path root) throws IOException {
        records = root.resolve("counting-houses");
        // Keep old balances readable without rewriting a legacy world on load. Once a site
        // changes, its newer record takes precedence over the read-only original snapshot.
        var legacy = root.resolve("counting-houses.json");
        if (!Files.notExists(legacy)) {
            for (var site : read(legacy).sites) {
                if (entries.containsKey(site.chunk())) throw new IOException("Duplicate counting house in " + legacy);
                install(site);
            }
        }
        if (Files.notExists(records)) return;
        try (var paths = Files.newDirectoryStream(records, "*.json")) {
            for (var path : paths) {
                var saved = read(path);
                if (saved.sites.size() != 1) throw new IOException("Invalid counting house record " + path);
                var site = saved.sites.getFirst();
                var old = entries.get(site.chunk());
                if (!file(site).equals(path) || old != null && (old.scale != site.scale || old.rotation != site.rotation
                        || old.balance.shards() > site.balance.shards()
                        || old.balance.phase() == CountingHouseRules.Phase.RESTORED && !old.equals(site)))
                    throw new IOException("Inconsistent counting house record " + path);
                install(site);
            }
        }
    }

    private static Snapshot read(Path path) throws IOException {
        var saved = JSON.fromJson(Files.readString(path), Snapshot.class);
        if (saved == null || saved.version != 1 || saved.sites == null || saved.sites.stream().anyMatch(Objects::isNull))
            throw new IOException("Invalid counting ledger " + path);
        return saved;
    }

    private Path file(Site site) { return records.resolve(Long.toHexString(site.chunk()) + ".json"); }

    Site inChunk(long key) { return entries.get(key); }
    boolean restored(long entrance) { return restoredEntrances.contains(entrance); }

    private void install(Site site) {
        entries.put(site.chunk(), site);
        if (site.balance.phase() == CountingHouseRules.Phase.RESTORED)
            restoredEntrances.add(site.at(CountingHouseStructure.DOORSTEP).asLong());
    }

    /** Each payment flushes just the affected site, before the player loses the item. */
    void commit(Site site) throws IOException {
        write(site);
        install(site);
    }

    /** Show completion immediately. A crash before the world flush replays the saved chunk's repair cursor. */
    void show(Site restored) {
        held.add(restored.chunk());
        install(restored);
    }

    boolean holding() { return !held.isEmpty(); }

    /** Publish each finished shop after its blocks reach disk. A failed write stays queued for the next flush. */
    void release() throws IOException {
        var it = held.iterator();
        while (it.hasNext()) {
            write(entries.get(it.next().longValue()));
            it.remove();
        }
    }

    private void write(Site site) throws IOException {
        var path = file(site);
        var bytes = ByteBuffer.wrap(JSON.toJson(new Snapshot(1, List.of(site))).getBytes(StandardCharsets.UTF_8));
        Files.createDirectories(path.getParent());
        var temp = path.resolveSibling(path.getFileName() + ".tmp");
        try (var channel = FileChannel.open(temp, StandardOpenOption.CREATE, StandardOpenOption.WRITE,
                StandardOpenOption.TRUNCATE_EXISTING)) {
            while (bytes.hasRemaining()) channel.write(bytes);
            channel.force(true);
        }
        Files.move(temp, path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
    }
}
