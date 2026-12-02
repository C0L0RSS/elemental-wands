package com.anton.elementalwands.world;

import net.minecraft.util.Identifier;

public enum TrailSite {
    CHURCH(FieldDiscovery.CHURCH, 1),
    GRAVEYARD(FieldDiscovery.GRAVEYARD, 2),
    AERIE(FieldDiscovery.AERIE, 4),
    GATE(FieldDiscovery.GATE, 8),
    CROSSING(FieldDiscovery.CROSSING, 0);

    public final FieldDiscovery landmark;
    public final String id;
    public final int win;
    TrailSite(FieldDiscovery landmark, int win) {
        this.landmark = landmark;
        this.id = landmark.id;
        this.win = win;
    }
    public String readingKey() { return "bearing/" + id; }

    static TrailSite forLandmark(FieldDiscovery landmark) {
        for (var site : values()) if (site.landmark == landmark) return site;
        return null;
    }
    public boolean matches(Identifier key) { return landmark.matches(key); }
    public static TrailSite next(int wins, boolean nether) {
        for (var site : values()) {
            if (site.win == 0 || (wins & site.win) != 0) continue;
            if (site == GATE) return nether ? GATE : CROSSING;
            return nether ? null : site;
        }
        return null;
    }
}
