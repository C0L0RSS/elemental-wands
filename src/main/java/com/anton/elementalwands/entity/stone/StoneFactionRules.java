package com.anton.elementalwands.entity.stone;

/** Pure rules shared by the friendly bell ringers and the petrified congregation. */
public final class StoneFactionRules {
    private StoneFactionRules() {}

    public static final int HOME_RADIUS = 12, VISIT_RESET_RADIUS = 16;
    public static final int APPROACH_TICKS = 80, EMPTY_TICKS = 100, TUCKED_FOR = 70;
    public static final double GREET_DISTANCE = 2.5;

    /** Check both ends of a path against the same home, even when a player keeps moving. */
    public static boolean mayApproach(double crabFromHomeSq, double visitorFromHomeSq, int elapsed) {
        return elapsed < APPROACH_TICKS && crabFromHomeSq <= HOME_RADIUS * HOME_RADIUS
                && visitorFromHomeSq <= HOME_RADIUS * HOME_RADIUS;
    }

    // ── Waking the congregation ─────────────────────────────────────────────

    /** Earshot of each sound that wakes statues: horizontal reach; the vertical limit is shared. */
    public enum Waker {
        /** The crab's greeting or a player striking its shell. */
        RING(16),
        /** A vanilla or cracked bell. */
        PLACED_BELL(12),
        /** A blow on the statue itself (reach unused). */
        STRUCK(0);

        public final double reach;
        Waker(double reach) { this.reach = reach; }
    }

    public static final double WAKE_HEIGHT = 8;

    /** Whether a statue at this offset from the sound hears it. */
    public static boolean inEarshot(Waker waker, double dx, double dy, double dz) {
        return Math.abs(dy) <= WAKE_HEIGHT && dx * dx + dz * dz <= waker.reach * waker.reach;
    }

    /** A still statue wakes to any waker, unless its church has been restored and it is at peace. */
    public static boolean wakes(boolean statue, boolean released, Waker waker) {
        return statue && !released;
    }

    // ── The awake congregant ────────────────────────────────────────────────

    /** Gap between bodies within which its overhead blow starts, and lands. */
    public static final double CONGREGANT_BEGIN = 1.6, CONGREGANT_REACH = 2.4;
    /** Half-angle in front of it that the blow covers, in degrees. */
    public static final double CONGREGANT_ARC = 60;
    public static final float CONGREGANT_DAMAGE = 8f;
    /** An awake congregant with nothing to fight turns back to stone after this long. */
    public static final int SETTLE_AFTER = 600;

    /**
     * Whether the blow lands on something at (dx, dz) from it with this gap between the bodies,
     * for a congregant facing `yaw` (Minecraft degrees: 0 faces +Z).
     */
    public static boolean inBlow(double yaw, double dx, double dz, double gap) {
        if (gap > CONGREGANT_REACH) return false;
        if (dx * dx + dz * dz < 1e-6) return true;
        double facing = Math.toRadians(yaw);
        double fx = -Math.sin(facing), fz = Math.cos(facing);
        double cos = (fx * dx + fz * dz) / Math.sqrt(dx * dx + dz * dz);
        return cos >= Math.cos(Math.toRadians(CONGREGANT_ARC));
    }

    // ── Quiet round a restored church ───────────────────────────────────────

    /** Blocks from a restored church's socket within which the faction is at peace. */
    public static final double QUIET_RADIUS = 48;
    /** How far the faction is common round a ruined church. */
    public static final int GROUND_RADIUS = 40;

    /** Whether a mob this far (horizontally) from a restored church is released from service. */
    public static boolean released(double distanceToRestored) {
        return distanceToRestored >= 0 && distanceToRestored <= QUIET_RADIUS;
    }
}
