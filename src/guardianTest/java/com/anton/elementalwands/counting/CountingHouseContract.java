package com.anton.elementalwands.counting;

import static com.anton.elementalwands.counting.CountingHouseRules.*;
import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;

/** The pure rules of the counting house: its cost, phases, rebuild replay, stock table and repair list. */
public final class CountingHouseContract {
    public static void main(String[] args) throws Exception {
        // A handful of shards, one at a time, from anyone. The last one starts the rebuild and nothing more is taken.
        require(inside(-4, -1, 4) && inside(4, 2, -4) && inside(0, 0, 0), "Whole interior invited");
        require(!inside(0, -1, 5) && !inside(-5, 0, 0) && !inside(0, 3, 0) && !inside(0, -2, 0),
                "No camera on the porch, roof or below the house");
        var balance = EMPTY;
        require(COST >= 3 && COST <= 6, "Cost is a handful");
        for (int i = 0; i < COST; i++) {
            require(balance.shards() == i && balance.phase() == Phase.RUINED, "Ruined while unpaid");
            require(balance.finish().equals(balance), "An unpaid house cannot finish");
            balance = balance.contribute();
        }
        require(balance.shards() == COST && balance.phase() == Phase.RESTORING, "Full pan starts the rebuild");
        require(balance.equals(balance.contribute()), "A full pan takes no more shards");
        var complete = balance.finish();
        require(complete.phase() == Phase.RESTORED && complete.shards() == COST, "Rebuild finishes");
        require(complete.finish().contribute().equals(complete), "A restored house stays restored");
        for (int shards = 0; shards <= COST; shards++) for (var phase : Phase.values()) {
            boolean valid = (phase == Phase.RUINED) == (shards < COST);
            boolean built;
            try { new Balance(shards, phase); built = true; } catch (IllegalArgumentException e) { built = false; }
            require(built == valid, "Ledger accepts only consistent balances");
        }

        // Replay after a restart: only open cells are filled, and nobody is built into a wall.
        for (boolean container : new boolean[]{false, true}) for (int waited : new int[]{0, CREATURE_PATIENCE}) {
            require(repair(false, container, false, false, waited) == Repair.KEEP, "Finished or player block kept");
            require(repair(false, container, true, true, waited) == Repair.KEEP, "Closed cell never waits");
            require(repair(true, true, true, false, waited) == Repair.KEEP, "Container kept");
            require(repair(true, false, true, false, waited) == Repair.WAIT, "A player is always waited for");
            require(repair(true, false, true, true, waited) == Repair.WAIT, "A player beside a pet is waited for");
        }
        require(repair(true, false, false, false, 0) == Repair.PLACE, "Open cell filled");
        require(repair(true, false, false, true, CREATURE_PATIENCE - 1) == Repair.WAIT, "A creature gets time to move");
        require(repair(true, false, false, true, CREATURE_PATIENCE) == Repair.KEEP, "A creature cannot stall the house");

        // The keeper sells for shards only, never shards themselves, at modest prices.
        require(STOCK.equals(List.of(new Offer(1, "compass", 1), new Offer(1, "name_tag", 2), new Offer(1, "golden_carrot", 16),
                new Offer(2, "globe_banner_pattern", 1))), "Stock table changed without updating this contract");
        for (var offer : STOCK)
            require(offer.price() >= 1 && offer.price() <= COST && offer.quantity() >= 1 && !offer.item().contains("shard"),
                    "Offer " + offer);

        // The repair list is the whole house, floor first, without the scale, and leaves the doorstep column clear.
        // Template cells as in CountingHouseStructure.SCALE and DOORSTEP (that class needs a bootstrapped game).
        int[] scale = {6, 3, 6}, doorstep = {6, 2, 13};
        try (var stream = CountingHouseContract.class.getResourceAsStream("/data/elementalwands/counting/repairs.json");
             var reader = new InputStreamReader(Objects.requireNonNull(stream, "repairs.json"), StandardCharsets.UTF_8)) {
            int lastY = Integer.MIN_VALUE;
            int hanging = 0, wallCells = 0;
            var seen = new HashSet<List<Integer>>();
            for (var entry : JsonParser.parseReader(reader).getAsJsonArray()) {
                var row = entry.getAsJsonArray();
                int x = row.get(0).getAsInt(), y = row.get(1).getAsInt(), z = row.get(2).getAsInt();
                if (y >= 2) wallCells++;
                require(seen.add(List.of(x, y, z)), "Duplicate repair cell");
                require(Math.abs(x - 6) <= 7 && Math.abs(z - 7) <= 7, "Repair outside the house chunk");
                if (row.get(3).getAsString().equals("minecraft:lantern[hanging=true]")) {
                    hanging++;
                    require(seen.contains(List.of(x, y + 1, z)), "Hang each lantern after its support");
                } else {
                    require(hanging == 0 && y >= lastY, "Repairs go floor first, hanging lamps last");
                    lastY = y;
                }
                require(!(x == scale[0] && y == scale[1] && z == scale[2]), "The scale is not a repair cell");
                require(!(x == doorstep[0] && z == doorstep[2] && y >= doorstep[1]), "Doorstep stays open");
                require(row.get(3).getAsString().startsWith("minecraft:"), "Repairs use vanilla blocks");
            }
            int duration = 1 + Math.ceilDiv(wallCells, WALL_CELLS_PER_TICK);
            require(Math.abs(duration - 137) <= 2 && SCENE_TICKS - duration >= 24, "Lamps on the final chord");
            require(hanging == 2, "Two hanging scales light the approach");
            require(seen.size() > 100, "Repair list is the whole house");
        }
        System.out.println("Counting house cost, phases, replay, stock and repair list passed.");
    }

    private static void require(boolean assertion, String message) {
        if (!assertion) throw new AssertionError("Counting house contract failed: " + message);
    }
}
