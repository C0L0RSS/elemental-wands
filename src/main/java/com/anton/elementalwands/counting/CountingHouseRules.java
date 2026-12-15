package com.anton.elementalwands.counting;

import java.util.List;

/** The ledger is committed before the shared pan or a contributor's hand changes. */
public final class CountingHouseRules {
    public static final int COST = 4;
    public enum Phase { RUINED, RESTORING, RESTORED }

    public record Balance(int shards, Phase phase) {
        public Balance {
            if (phase == null || shards < 0 || shards > COST || (phase == Phase.RUINED) != (shards < COST))
                throw new IllegalArgumentException("Invalid counting house balance");
        }

        public Balance contribute() {
            if (phase != Phase.RUINED) return this;
            return new Balance(shards + 1, shards + 1 == COST ? Phase.RESTORING : Phase.RUINED);
        }

        public Balance finish() {
            if (phase != Phase.RESTORING) return this;
            return new Balance(COST, Phase.RESTORED);
        }
    }

    public static final Balance EMPTY = new Balance(0, Phase.RUINED);
    /** Ticks the rebuild waits for a mob or armor stand to leave a cell before leaving that one cell open. */
    public static final int CREATURE_PATIENCE = 600;
    enum Repair { KEEP, WAIT, PLACE }

    /**
     * Air, grass, ferns and snow layers can make way for a repair. Solid blocks, containers, fluids and
     * finished cells stay. A player in a cell is always waited for, a creature for at most
     * {@link #CREATURE_PATIENCE} ticks, so a sitting pet cannot stall the house forever.
     */
    static Repair repair(boolean open, boolean blockEntity, boolean player, boolean creature, int waited) {
        if (!open || blockEntity) return Repair.KEEP;
        if (player) return Repair.WAIT;
        if (creature) return waited < CREATURE_PATIENCE ? Repair.WAIT : Repair.KEEP;
        return Repair.PLACE;
    }
    public record Offer(int price, String item, int quantity) {}
    public static final List<Offer> STOCK = List.of(
            new Offer(1, "compass", 1),
            new Offer(1, "name_tag", 2),
            new Offer(1, "golden_carrot", 16),
            new Offer(2, "globe_banner_pattern", 1));

    private CountingHouseRules() {}
}
