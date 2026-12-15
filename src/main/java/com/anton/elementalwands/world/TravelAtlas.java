package com.anton.elementalwands.world;

import com.anton.elementalwands.data.EWAttachments;
import java.util.Arrays;
import net.minecraft.block.MapColor;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.Heightmap;
import net.minecraft.world.chunk.WorldChunk;
import net.minecraft.util.math.Direction;
import net.minecraft.world.World;

/** Each 512-block sheet uses the 128-pixel filled-map palette, including brightness. */
public final class TravelAtlas {
    public static final int SIDE = 128, PIXEL = 4, SPAN = SIDE * PIXEL;
    private static final int RADIUS = 20;
    private TravelAtlas() {}

    static NbtCompound data(ServerPlayerEntity p) {
        var data = p.getAttachedOrCreate(EWAttachments.ATLAS);
        // Earlier playtest saves kept only the most recent bearing.
        if (data.contains("readingSheet")) {
            String sheet = data.getString("readingSheet", "");
            var site = TrailSite.next(data.getInt("wins", 0), sheet.startsWith("N/"));
            if (site != null) {
                var reading = child(data, site.readingKey());
                reading.putString("sheet", sheet);
                reading.putLong("from", data.getLong("from", 0));
                reading.putInt("direction", data.getInt("direction", 0));
            }
            data.remove("readingSheet");
            data.remove("from");
            data.remove("direction");
        }
        if (data.contains("pages")) {
            // Earlier builds kept the tiles in the player save. Read what they imply before moving them out.
            FieldDiscovery.notes(data);
            positions(data);
            // The player save keeps its copy until the tiles are in the map file.
            if (AtlasStore.adopt(p, data.getCompoundOrEmpty("pages"))) data.remove("pages");
        }
        return data;
    }
    static NbtCompound child(NbtCompound root, String key) {
        return root.getCompound(key).orElseGet(() -> {
            var child = new NbtCompound();
            root.put(key, child);
            return child;
        });
    }
    public static int sheet(int block) { return Math.floorDiv(block + SPAN / 2, SPAN); }
    public static int start(int sheet) { return sheet * SPAN - SPAN / 2; }
    static String key(boolean nether, BlockPos pos) {
        return (nether ? "N/" : "O/") + sheet(pos.getX()) + "/" + sheet(pos.getZ());
    }

    static void survey(ServerPlayerEntity player, int stripe) {
        var world = player.getEntityWorld();
        boolean nether = world.getRegistryKey() == World.NETHER;
        data(player);
        var pages = AtlasStore.pages(player);
        boolean inked = false;
        int px = Math.floorDiv(player.getBlockX(), PIXEL), pz = Math.floorDiv(player.getBlockZ(), PIXEL);
        var cursor = new BlockPos.Mutable();
        var counts = new int[64];
        // Interleave four strips and feather the edge. Only inspect already-loaded chunks.
        for (int x = px - RADIUS; x <= px + RADIUS; x++) {
            if (Math.floorMod(x, 4) != stripe) continue;
            byte[] ink = null;
            int previousSheet = Integer.MIN_VALUE;
            for (int z = pz - RADIUS; z <= pz + RADIUS; z++) {
                int dx = x - px, dz = z - pz, distance = dx * dx + dz * dz;
                if (distance >= RADIUS * RADIUS || distance > (RADIUS - 2) * (RADIUS - 2) && ((x + z) & 1) == 0) continue;
                int bx = x * PIXEL, bz = z * PIXEL;
                var chunk = world.getChunkManager().getWorldChunk(bx >> 4, bz >> 4);
                if (chunk == null) continue;
                if (sheet(bz) != previousSheet) {
                    previousSheet = sheet(bz);
                    ink = colors(child(pages, key(nether, cursor.set(bx, 0, bz))));
                }
                int index = Math.floorMod(z + SIDE / 2, SIDE) * SIDE + Math.floorMod(x + SIDE / 2, SIDE);
                if (ink[index] != 0) continue;
                ink[index] = sample(world, chunk, cursor, counts, bx, bz, player.getBlockY(), nether);
                inked = true;
            }
        }
        if (inked) AtlasStore.changed(player);
    }

    static byte[] colors(NbtCompound page) {
        var ink = page.getByteArray("ink").orElse(null);
        if (ink != null && ink.length == SIDE * SIDE) return ink;
        byte[] pixels = new byte[SIDE * SIDE];
        // Early charts used one raw map color per chunk. Preserve that explored area and its stamps.
        if (ink != null && ink.length == 32 * 32) {
            for (int y = 0; y < SIDE; y++) for (int x = 0; x < SIDE; x++) {
                int id = Byte.toUnsignedInt(ink[(y / 4) * 32 + x / 4]);
                if (id > 0 && id < 64) pixels[y * SIDE + x] = MapColor.get(id).getRenderColorByte(MapColor.Brightness.NORMAL);
            }
        }
        page.putByteArray("ink", pixels);
        return pixels;
    }

    private static byte sample(ServerWorld world, WorldChunk chunk, BlockPos.Mutable cursor, int[] counts,
            int bx, int bz, int playerY, boolean nether) {
        // Shade the dominant material across sixteen columns. In the Nether chart the cavern floor.
        Arrays.fill(counts, 0);
        MapColor dominant = MapColor.CLEAR;
        int north = 0, south = 0, waterDepth = 0, waterColumns = 0;
        for (int dz = 0; dz < PIXEL; dz++) for (int dx = 0; dx < PIXEL; dx++) {
            int x = bx + dx, z = bz + dz;
            int y = nether ? Math.clamp(playerY, world.getBottomY(), world.getTopYInclusive())
                    : chunk.sampleHeightmap(Heightmap.Type.WORLD_SURFACE, x & 15, z & 15);
            int floor = nether ? Math.max(world.getBottomY(), y - 32) : world.getBottomY();
            MapColor color;
            while (true) {
                cursor.set(x, y, z);
                var state = chunk.getBlockState(cursor);
                color = state.getMapColor(world, cursor);
                if (!state.getFluidState().isEmpty() && !state.isSideSolidFullSquare(world, cursor, Direction.UP))
                    color = state.getFluidState().getBlockState().getMapColor(world, cursor);
                if (color != MapColor.CLEAR || y <= floor) break;
                y--;
            }
            if (color == MapColor.CLEAR) color = nether ? MapColor.DARK_RED : MapColor.STONE_GRAY;
            counts[color.id]++;
            if (counts[color.id] > counts[dominant.id]) dominant = color;
            if (dz < PIXEL / 2) north += y; else south += y;
            if (color == MapColor.WATER_BLUE) {
                waterColumns++;
                for (int depth = 1; depth <= 10 && y - depth >= world.getBottomY(); depth++) {
                    if (chunk.getFluidState(x, y - depth, z).isEmpty()) break;
                    waterDepth++;
                }
            }
        }
        int parity = ((bx / PIXEL) + (bz / PIXEL)) & 1;
        double slope = (south - north) / 8.0 + (parity - .5) * .4;
        MapColor.Brightness shade = slope > .6 ? MapColor.Brightness.HIGH : slope < -.6 ? MapColor.Brightness.LOW : MapColor.Brightness.NORMAL;
        if (dominant == MapColor.WATER_BLUE) {
            double depth = waterDepth * .1 / Math.max(1, waterColumns) + parity * .2;
            shade = depth < .5 ? MapColor.Brightness.HIGH : depth > .9 ? MapColor.Brightness.LOW : MapColor.Brightness.NORMAL;
        }
        return dominant.getRenderColorByte(shade);
    }

    static boolean hasPin(NbtCompound pages, FieldDiscovery place, BlockPos pos) {
        // Entrances and ritual blocks can fall on opposite sides of a tile boundary.
        String realm = place.source == FieldDiscovery.Source.NETHER ? "N/" : "O/";
        int merge = place.mergeRadius();
        for (int x = sheet(pos.getX() - merge); x <= sheet(pos.getX() + merge); x++) {
            for (int z = sheet(pos.getZ() - merge); z <= sheet(pos.getZ() + merge); z++) {
                var tile = pages.getCompound(realm + x + "/" + z).orElse(null);
                if (tile == null) continue;
                var pins = tile.getLongArray(place.id).orElse(null);
                if (pins != null) for (long pin : pins) if (BlockPos.fromLong(pin).isWithinDistance(pos, merge)) return true;
            }
        }
        return false;
    }

    static void discover(ServerPlayerEntity p, FieldDiscovery place, BlockPos pos) {
        var atlas = data(p);
        var pages = AtlasStore.pages(p);
        var notes = FieldDiscovery.notes(atlas);
        if (hasPin(pages, place, pos)) return;
        var page = child(pages, key(place.source == FieldDiscovery.Source.NETHER, pos));
        long[] pins = page.getLongArray(place.id).orElseGet(() -> new long[0]);
        long[] expanded = Arrays.copyOf(pins, pins.length + 1);
        expanded[pins.length] = pos.asLong();
        page.putLongArray(place.id, expanded);
        AtlasStore.changed(p);
        place.record(notes, pos);
    }

    private static NbtCompound positions(NbtCompound data) {
        var saved = data.getCompound("mapPositions").orElse(null);
        if (saved != null) return saved;
        saved = child(data, "mapPositions");
        // Import a starting view for each realm in charts saved before free panning.
        for (String key : data.getCompoundOrEmpty("pages").getKeys()) {
            var parts = key.split("/");
            if (parts.length != 3 || saved.contains(parts[0])) continue;
            int x = Integer.parseInt(parts[1]) * SPAN, z = Integer.parseInt(parts[2]) * SPAN;
            saved.putLong(parts[0], new BlockPos(x, 0, z).asLong());
            if (saved.getSize() == 2) break;
        }
        return saved;
    }

    static void rememberPosition(NbtCompound data, boolean nether, BlockPos here) {
        positions(data).putLong(nether ? "N" : "O", here.asLong());
        data.putString("lastSheet", key(nether, here));
    }

    public static NbtCompound view(ServerPlayerEntity p, String request, int zoom) {
        var data = data(p);
        var saved = positions(data);
        var dimension = p.getEntityWorld().getRegistryKey();
        boolean inNether = dimension == World.NETHER;
        boolean travelling = inNether || dimension == World.OVERWORLD;
        boolean nether = travelling ? inNether : data.getString("lastSheet", "").startsWith("N/");
        var here = p.getBlockPos();
        var center = travelling ? here : BlockPos.fromLong(saved.getLong(nether ? "N" : "O", 0));
        // An empty request follows the player. A realm alone recalls the most recent visit.
        if (!request.isEmpty()) {
            String[] parts = request.split("/", -1);
            if ((parts[0].equals("O") || parts[0].equals("N")) && saved.contains(parts[0])) {
                nether = parts[0].equals("N");
                center = BlockPos.fromLong(saved.getLong(parts[0], 0));
                if (parts.length == 3) {
                    try {
                        int x = Integer.parseInt(parts[1]), z = Integer.parseInt(parts[2]);
                        center = new BlockPos(x, 0, z);
                    } catch (NumberFormatException ignored) { /* Use the last visit. */ }
                }
            }
        }
        var window = new AtlasWindow(nether, center.getX(), center.getZ(), zoom);
        var out = window.render(AtlasStore.pages(p));
        out.putBoolean("otherRealm", saved.contains(nether ? "O" : "N"));
        if (travelling && nether == inNether && window.contains(here)) {
            out.putLong("you", here.asLong());
            out.putInt("facing", Math.floorMod(Math.round(p.getYaw() * 16 / 360f), 16));
        }
        int wins = data.getInt("wins", 0);
        out.putInt("wins", wins);
        out.put("notes", FieldDiscovery.notes(data).copy());
        com.anton.elementalwands.counting.CountingHouseManager.markRestored(out);
        var lead = TrailSite.next(wins, nether);
        if (lead != null) {
            var reading = data.getCompoundOrEmpty(lead.readingKey());
            if (reading.contains("sheet") && window.contains(BlockPos.fromLong(reading.getLong("from", 0)))) {
                out.putLong("from", reading.getLong("from", 0));
                // Readings saved before exact bearings hold one of eight compass steps.
                out.putFloat("angle", reading.getFloat("angle", (float)(reading.getInt("direction", 0) * Math.PI / 4)));
                // The arrow takes its color from the reading on this chart, not from the realm the player stands in.
                if (lead == TrailSite.CROSSING) out.putBoolean("crossing", true);
            }
        }
        return out;
    }
}
