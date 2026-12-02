package com.anton.elementalwands.world;

import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtSizeTracker;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.WorldSavePath;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Explored map tiles, one compressed file per player under the world's {@code elementalwands/atlas} folder.
 * The server rewrites the player save often, so the tiles stay out of it and are written only after a change.
 */
final class AtlasStore {
    private static final class Chart {
        NbtCompound pages = new NbtCompound();
        boolean dirty;
        /** The file on disk could not be read or set aside. Nothing is written over it. */
        boolean sealed;
        /** The server tick before which a failed hand-over from the player save is not tried again. */
        int adoptAfter;
    }
    private static final Logger LOG = LoggerFactory.getLogger("elementalwands-atlas");
    private static final Map<UUID, Chart> open = new HashMap<>();
    private AtlasStore() {}

    static void init() {
        ServerLifecycleEvents.BEFORE_SAVE.register((server, flush, force) -> saveAll(server));
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            saveAll(server);
            open.clear();
        });
    }

    private static Path file(MinecraftServer server, UUID id) {
        return server.getSavePath(WorldSavePath.ROOT).resolve("elementalwands").resolve("atlas").resolve(id + ".dat");
    }

    private static Chart chart(ServerPlayerEntity player) {
        return open.computeIfAbsent(player.getUuid(), id -> {
            var chart = new Chart();
            Path file = file(player.getEntityWorld().getServer(), id);
            if (!Files.exists(file)) return chart;
            try {
                chart.pages = NbtIo.readCompressed(file, NbtSizeTracker.ofUnlimitedBytes());
            } catch (Exception e) {
                LOG.error("Could not read the field map {}; it is kept beside a new one", file, e);
                try {
                    Files.move(file, file.resolveSibling(id + ".unreadable"), StandardCopyOption.REPLACE_EXISTING);
                } catch (Exception stuck) {
                    // The damaged file may still be recoverable by hand, so no new chart replaces it.
                    chart.sealed = true;
                    LOG.error("Could not set the unreadable field map {} aside; this map is not saved until it is moved", file, stuck);
                }
            }
            return chart;
        });
    }

    static NbtCompound pages(ServerPlayerEntity player) { return chart(player).pages; }
    static void changed(ServerPlayerEntity player) { chart(player).dirty = true; }

    /**
     * Takes over tiles that earlier builds kept inside the player save. Tiles already on file win. Returns whether
     * they are on disk: until then the player save must keep its copy.
     */
    static boolean adopt(ServerPlayerEntity player, NbtCompound old) {
        var chart = chart(player);
        var server = player.getEntityWorld().getServer();
        if (chart.sealed || server.getTicks() < chart.adoptAfter) return false;
        for (String key : old.getKeys()) if (!chart.pages.contains(key)) chart.pages.put(key, old.get(key));
        // The player save can be written before the next world save, so the tiles must reach the disk first.
        if (save(server, player.getUuid(), chart)) return true;
        chart.adoptAfter = server.getTicks() + 1200;
        return false;
    }

    static void close(ServerPlayerEntity player) {
        var chart = open.get(player.getUuid());
        if (chart == null) return;
        // A chart that could not be written stays open, so the next world save tries again.
        if (!chart.dirty || chart.sealed || save(player.getEntityWorld().getServer(), player.getUuid(), chart))
            open.remove(player.getUuid());
    }

    private static void saveAll(MinecraftServer server) {
        open.entrySet().removeIf(entry -> {
            var chart = entry.getValue();
            if (chart.dirty) save(server, entry.getKey(), chart);
            // A chart kept after a failed write at its owner's disconnect leaves once it is on disk.
            return !chart.dirty && server.getPlayerManager().getPlayer(entry.getKey()) == null;
        });
    }

    private static boolean save(MinecraftServer server, UUID id, Chart chart) {
        if (chart.sealed) return false;
        Path file = file(server, id), fresh = file.resolveSibling(id + ".dat.new");
        try {
            Files.createDirectories(file.getParent());
            NbtIo.writeCompressed(chart.pages, fresh);
            try {
                Files.move(fresh, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(fresh, file, StandardCopyOption.REPLACE_EXISTING);
            }
            chart.dirty = false;
            return true;
        } catch (Exception e) {
            chart.dirty = true;
            LOG.error("Could not save the field map {}; it will be tried again at the next world save", file, e);
            return false;
        }
    }
}
