package com.anton.elementalwands.world;

import java.lang.invoke.MethodHandles;
import java.lang.invoke.VarHandle;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.EnumMap;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.util.math.BlockPos;

/** A window in world coordinates over the player's saved survey tiles. */
public record AtlasWindow(boolean nether, int centerX, int centerZ, int zoom) {
    public static final int MAX_ZOOM = 5;
    public static final int LIMIT = 30_000_000;

    public AtlasWindow {
        centerX = Math.clamp(centerX, -LIMIT, LIMIT);
        centerZ = Math.clamp(centerZ, -LIMIT, LIMIT);
        zoom = Math.clamp(zoom, 0, MAX_ZOOM);
    }

    public int stride() { return TravelAtlas.PIXEL << zoom; }
    public int span() { return TravelAtlas.SIDE * stride(); }
    public int left() { return Math.floorDiv(centerX, stride()) * stride() - span() / 2; }
    public int top() { return Math.floorDiv(centerZ, stride()) * stride() - span() / 2; }
    public boolean contains(BlockPos pos) {
        return pos.getX() >= left() && pos.getX() < left() + span()
                && pos.getZ() >= top() && pos.getZ() < top() + span();
    }

    NbtCompound render(NbtCompound pages) {
        var out = new NbtCompound();
        var ink = new byte[TravelAtlas.SIDE * TravelAtlas.SIDE];
        var pins = new EnumMap<FieldDiscovery, ArrayList<Long>>(FieldDiscovery.class);
        int left = left(), top = top(), endX = left + span(), endZ = top + span();
        String realm = nether ? "N/" : "O/";
        for (int tz = TravelAtlas.sheet(top); tz <= TravelAtlas.sheet(endZ - 1); tz++) {
            for (int tx = TravelAtlas.sheet(left); tx <= TravelAtlas.sheet(endX - 1); tx++) {
                var tile = pages.getCompound(realm + tx + "/" + tz).orElse(null);
                if (tile == null) continue;
                if (tile.contains("ink")) {
                    copyTerrain(TravelAtlas.colors(tile), TravelAtlas.start(tx), TravelAtlas.start(tz), ink);
                }
                for (var site : FieldDiscovery.PLACES) {
                    var marks = tile.getLongArray(site.id).orElse(null);
                    if (marks == null) continue;
                    for (long mark : marks) {
                        if (contains(BlockPos.fromLong(mark))) pins.computeIfAbsent(site, k -> new ArrayList<>()).add(mark);
                    }
                }
            }
        }
        pins.forEach((site, marks) -> out.putLongArray(site.id, marks.stream().mapToLong(Long::longValue).toArray()));
        out.putByteArray("ink", ink);
        out.putInt("x", centerX);
        out.putInt("z", centerZ);
        out.putInt("zoom", zoom);
        out.putBoolean("nether", nether);
        return out;
    }

    private void copyTerrain(byte[] tile, int tileX, int tileZ, byte[] output) {
        int side = TravelAtlas.SIDE, step = stride(), scale = 1 << zoom;
        int left = left(), top = top();
        int x0 = Math.max(left, tileX), x1 = Math.min(left + span(), tileX + TravelAtlas.SPAN);
        int z0 = Math.max(top, tileZ), z1 = Math.min(top + span(), tileZ + TravelAtlas.SPAN);
        for (int z = z0; z < z1; z += step) {
            int src = (z - tileZ) / TravelAtlas.PIXEL * side + (x0 - tileX) / TravelAtlas.PIXEL;
            int dst = (z - top) / step * side + (x0 - left) / step;
            if (scale == 1) {
                System.arraycopy(tile, src, output, dst, (x1 - x0) / step);
                continue;
            }
            for (int x = x0; x < x1; x += step, src += scale) {
                // Keep even a narrow explored path visible at overview scales.
                output[dst++] = exploredColor(tile, src, scale);
            }
        }
    }

    private static final VarHandle WORDS = MethodHandles.byteArrayViewVarHandle(long[].class, ByteOrder.LITTLE_ENDIAN);

    private static byte exploredColor(byte[] tile, int start, int scale) {
        for (int dz = 0; dz < scale; dz++) {
            int cell = start + dz * TravelAtlas.SIDE, end = cell + scale;
            // Unvisited paper is zero. The overview scales pass over it eight cells at a time.
            while (scale >= 8 && cell < end && (long)WORDS.get(tile, cell) == 0) cell += 8;
            for (; cell < end; cell++) if (tile[cell] != 0) return tile[cell];
        }
        return 0;
    }
}
