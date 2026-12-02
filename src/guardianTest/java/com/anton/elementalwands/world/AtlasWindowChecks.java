package com.anton.elementalwands.world;

import net.minecraft.nbt.NbtCompound;
import net.minecraft.util.math.BlockPos;

/** Cross two saved tile boundaries in negative coordinates at every viewing scale. */
public final class AtlasWindowChecks {
    public static void run() {
        int seam = -256;
        var pages = new NbtCompound();
        var west = TravelAtlas.child(pages, "O/-1/-1");
        var east = TravelAtlas.child(pages, "O/0/-1");
        byte[] westInk = new byte[128 * 128], eastInk = westInk.clone();
        westInk[127 * 128 + 127] = 25;
        eastInk[127 * 128] = 46;
        west.putByteArray("ink", westInk);
        east.putByteArray("ink", eastInk);
        var pin = new BlockPos(seam - 1, 64, seam - 1);
        west.putLongArray(TrailSite.CHURCH.id, new long[]{pin.asLong()});
        var oldAtlas = new NbtCompound();
        oldAtlas.put("pages", pages);
        oldAtlas.putLong("target/hollow_graveyard", pin.asLong());
        var imported = FieldDiscovery.notes(oldAtlas);
        if (!imported.contains(FieldDiscovery.CHURCH.id) || imported.contains(FieldDiscovery.GRAVEYARD.id)
                || !TravelAtlas.hasPin(pages, FieldDiscovery.CHURCH, pin.east(3)))
            throw new AssertionError("Legacy discoveries, private targets, or cross-tile deduplication failed");
        for (int zoom = 0; zoom <= AtlasWindow.MAX_ZOOM; zoom++) {
            var window = new AtlasWindow(false, seam, seam, zoom);
            var result = window.render(pages);
            var ink = result.getByteArray("ink").orElseThrow();
            if (ink[63 * 128 + 63] != 25 || ink[63 * 128 + 64] != 46 || ink[64 * 128 + 64] != 0)
                throw new AssertionError("Lost terrain seam or unvisited parchment at zoom " + zoom);
            if (result.getLongArray(TrailSite.CHURCH.id).orElseThrow()[0] != pin.asLong())
                throw new AssertionError("A discovered stamp moved");
        }
        var panned = new AtlasWindow(false, seam + 4, seam - 4, 0).render(pages).getByteArray("ink").orElseThrow();
        if (panned[64 * 128 + 62] != 25 || panned[64 * 128 + 63] != 46)
            throw new AssertionError("Panning shifted the saved tiles apart");
        var nether = new AtlasWindow(true, seam, seam, 0).render(pages);
        if (nether.contains(TrailSite.CHURCH.id) || nether.getByteArray("ink").orElseThrow()[63 * 128 + 63] != 0)
            throw new AssertionError("Overworld terrain leaked into the Nether");
    }
}
