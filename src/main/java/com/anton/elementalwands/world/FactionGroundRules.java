package com.anton.elementalwands.world;

/**
 * The pure rules of {@link FactionGrounds}: which ground is topped up, whether a spot may take a spawn, and the
 * spawner's budget. {@code MournerContractTest} checks them without a world.
 */
public final class FactionGroundRules {
    /** Each player's surroundings are visited this often (ticks), staggered by entity id. */
    public static final int PERIOD = 40;
    /** At most this many player visits per world tick, so a crowd never makes one tick heavy. */
    public static final int VISITS_PER_TICK = 4;
    /** The chance a visit tops up a given structure at all: refilling is gradual, never a wave. */
    public static final double TOP_UP_CHANCE = .5;
    /** Spawn positions tried per top-up. */
    public static final int TRIES = 4;
    /** A ground counts while a player is within its radius plus this margin of the structure's centre. */
    public static final int MARGIN = 32;
    /** Never closer than this to any player (the vanilla monster rule). */
    public static final double MIN_PLAYER_DISTANCE = 24;
    /** Players this close are checked for a line of sight to the spot. */
    public static final double SIGHT_RANGE = 64;
    /** In a world with no sky, block light above this counts as a lit room. */
    public static final int NO_SKY_LIT = 11;
    /** No top-up while this many monsters are already within {@link #CROWD_RANGE} of the visiting player. */
    public static final int CROWD = 40;
    public static final double CROWD_RANGE = 48;
    /** Followers released from a ground that has ended, per visit. */
    public static final int RELEASES = 3;

    private FactionGroundRules() {}

    /**
     * The ground to top up, as an index, or -1 for none. A ground is a candidate while it is still a ground
     * ({@code open}) and has fewer than its cap alive; candidates are chosen by weight with {@code roll} in [0, 1).
     */
    public static int pick(int[] alive, int[] caps, int[] weights, boolean[] open, double roll) {
        int total = 0;
        for (int i = 0; i < alive.length; i++) if (candidate(alive, caps, weights, open, i)) total += weights[i];
        if (total <= 0) return -1;
        double at = roll * total;
        int last = -1;
        for (int i = 0; i < alive.length; i++) {
            if (!candidate(alive, caps, weights, open, i)) continue;
            last = i;
            at -= weights[i];
            if (at < 0) return i;
        }
        return last;
    }

    private static boolean candidate(int[] alive, int[] caps, int[] weights, boolean[] open, int i) {
        return open[i] && weights[i] > 0 && alive[i] < caps[i];
    }

    /** A player's lit building: under a roof with light from torches or lamps (or, with no sky, a bright room). */
    public static boolean litRoom(boolean hasSky, boolean skyVisible, int blockLight) {
        return hasSky ? !skyVisible && blockLight > 0 : blockLight > NO_SKY_LIT;
    }

    /** Under a sky, any torch light keeps a ground's spawns away, in the open as well, as it does other monsters. */
    public static boolean torchLit(boolean hasSky, int blockLight) {
        return hasSky && blockLight > 0;
    }

    /**
     * Whether a standable, empty spot may take a ground's spawn: far enough from every player, out of their sight,
     * not in a lit building, and dark if the ground needs the dark.
     */
    public static boolean spotAllowed(double nearestPlayerDistance, boolean seen, boolean litRoom, boolean nightOnly, boolean dark) {
        return nearestPlayerDistance >= MIN_PLAYER_DISTANCE && !seen && !litRoom && (!nightOnly || dark);
    }
}
