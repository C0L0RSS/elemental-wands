package com.anton.elementalwands.world;

import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.util.Identifier;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.BlockPos;

/** Discoverable places have their own catalog; only some are stops on the boss trail. */
public enum FieldDiscovery {
    CHURCH("guardian_church", "Ruined church", "Beyond the statue, silver-blue light turns in a stone doorway.", Source.OVERWORLD),
    GRAVEYARD("hollow_graveyard", "Hollow graveyard", "Twin blue flames burn at the mausoleum door.", Source.OVERWORLD),
    AERIE("storm_aerie", "Storm aerie", "A bronze gong stands high above the mountain paths.", Source.OVERWORLD),
    GATE("pyre_gate", "Burned Gate", "Beyond the bridge, fire turns inside an arch over the lava lake.", Source.NETHER),
    CROSSING("ruined_portal", "Nether crossing", "An obsidian crossing between the two realms.", Source.OVERWORLD),
    SPELL_BOOK("spell_book", "Spell book", "Open a spell book to claim a free spell choice in the wand hub.", Source.ITEM);

    public final String id, label, description;
    public enum Source { OVERWORLD, NETHER, ITEM }
    public final Source source;
    public static final List<FieldDiscovery> PLACES = Arrays.stream(values()).filter(d -> d.source != Source.ITEM).toList();

    FieldDiscovery(String id, String label, String description, Source source) {
        this.id = id;
        this.label = label;
        this.description = description;
        this.source = source;
    }

    /** Sightings of one landmark this close together share a stamp. Portals are small and can stand side by side. */
    int mergeRadius() { return this == CROSSING ? 16 : 36; }

    public boolean matches(Identifier key) {
        if (this == CROSSING) return key.getNamespace().equals("minecraft") && key.getPath().startsWith("ruined_portal");
        return key.getNamespace().equals("elementalwands") && key.getPath().equals(id);
    }

    static NbtCompound notes(NbtCompound atlas) {
        var notes = atlas.getCompound("fieldNotes").orElse(null);
        if (notes != null) return notes;
        notes = TravelAtlas.child(atlas, "fieldNotes");
        // Older charts already know which places the player visited. Bearings alone reveal nothing.
        var pages = atlas.getCompoundOrEmpty("pages");
        for (String key : pages.getKeys().stream().sorted().toList()) {
            var tile = pages.getCompoundOrEmpty(key);
            for (var place : PLACES) {
                if (notes.contains(place.id)) continue;
                var pins = tile.getLongArray(place.id).orElse(null);
                if (pins != null && pins.length > 0) place.record(notes, BlockPos.fromLong(pins[0]));
            }
        }
        return notes;
    }

    void record(NbtCompound notes, BlockPos pos) {
        if (notes.contains(id)) return;
        var entry = new NbtCompound();
        entry.putInt("order", notes.getSize());
        if (pos != null) entry.putLong("place", pos.asLong());
        notes.put(id, entry);
    }

    public void foundItem(ServerPlayerEntity player) {
        if (source == Source.ITEM && !player.isSpectator()) record(notes(TravelAtlas.data(player)), null);
    }

    public static List<FieldDiscovery> recorded(NbtCompound notes) {
        return Arrays.stream(values()).filter(place -> notes.contains(place.id))
                .sorted(Comparator.comparingInt((FieldDiscovery place) ->
                        notes.getCompoundOrEmpty(place.id).getInt("order", 0)).reversed()).toList();
    }
}
