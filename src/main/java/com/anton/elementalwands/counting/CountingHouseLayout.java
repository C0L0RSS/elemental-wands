package com.anton.elementalwands.counting;

import com.google.gson.JsonParser;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import net.minecraft.block.BlockState;
import net.minecraft.registry.Registries;
import net.minecraft.state.property.Property;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;

/**
 * The restored house, cell by cell, floor first, written by {@code art/counting_house/build_layout.py}. The scale is
 * not in it. The manager only fills cells that are open, so the list can be replayed any number of times.
 */
final class CountingHouseLayout {
    record Repair(BlockPos position, BlockState target) {}
    static final List<Repair> REPAIRS = read();

    private static List<Repair> read() {
        try (var stream = CountingHouseLayout.class.getResourceAsStream("/data/elementalwands/counting/repairs.json");
             var reader = new InputStreamReader(Objects.requireNonNull(stream), StandardCharsets.UTF_8)) {
            var result = new ArrayList<Repair>();
            for (var entry : JsonParser.parseReader(reader).getAsJsonArray()) {
                var row = entry.getAsJsonArray();
                var pos = new BlockPos(row.get(0).getAsInt(), row.get(1).getAsInt(), row.get(2).getAsInt());
                result.add(new Repair(pos, state(row.get(3).getAsString())));
            }
            return List.copyOf(result);
        } catch (IOException e) { throw new UncheckedIOException(e); }
    }

    /** {@code namespace:block[key=value,...]}, as the generator writes it. */
    private static BlockState state(String text) throws IOException {
        int open = text.indexOf('[');
        var id = Identifier.of(open < 0 ? text : text.substring(0, open));
        if (!Registries.BLOCK.containsId(id)) throw new IOException("Unknown repair block " + id);
        var block = Registries.BLOCK.get(id);
        var state = block.getDefaultState();
        if (open < 0) return state;
        for (var pair : text.substring(open + 1, text.length() - 1).split(",")) {
            var parts = pair.split("=", 2);
            var property = block.getStateManager().getProperty(parts[0]);
            if (property == null || parts.length != 2) throw new IOException("Bad repair state " + text);
            state = with(state, property, parts[1], text);
        }
        return state;
    }

    private static <T extends Comparable<T>> BlockState with(BlockState state, Property<T> property, String value, String text)
            throws IOException {
        var parsed = property.parse(value);
        if (parsed.isEmpty()) throw new IOException("Bad repair state " + text);
        return state.with(property, parsed.get());
    }
    private CountingHouseLayout() {}
}
