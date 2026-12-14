package com.anton.elementalwands.entity.undead;

/**
 * The Mourner's pure rules: what it sees, how its howl is timed, and how big a horde answers it.
 * {@link MournerEntity} applies them; {@code MournerContractTest} checks them without a world.
 */
public final class MournerRules {
    /** It only sees a player this close (horizontally), and not far above or below. */
    public static final double NOTICE_RANGE = 12, NOTICE_HEIGHT = 6;
    /** Half the width of its view cone, in degrees either side of where it faces: behind its shoulders it is blind. */
    public static final double NOTICE_HALF_ANGLE = 60;
    /** Rising from its knees after noticing, then the windup; the horde rises when the windup ends. */
    public static final int NOTICE_TICKS = MournerClips.NOTICE, WINDUP_TICKS = MournerClips.HOWL_RELEASE, HOWL_TICKS = MournerClips.HOWL;
    /** It cannot howl again for five minutes after it begins one, whether or not the howl completed. */
    public static final int HOWL_COOLDOWN = 6000;
    /** Horde size: a base, more for each other player near it, and a cap. */
    public static final int HORDE_BASE = 3, HORDE_PER_PLAYER = 2, HORDE_CAP = 8;
    /** How far from the Mourner other players count toward the horde. */
    public static final double HORDE_PLAYER_RANGE = 24;
    /** Each body in the horde: this share are archers, this share a brute (at most one per horde), the rest crawlers. */
    public static final double ARCHER_SHARE = .3, BRUTE_SHARE = .08;
    /** Bodies claw out of the ground this far from the Mourner (blocks). */
    public static final double RISE_MIN = 2.5, RISE_MAX = 7;

    public enum Body { CRAWLER, ARCHER, BRUTE }

    private MournerRules() {}

    /**
     * Whether a kneeling Mourner facing {@code yaw} (Minecraft degrees) sees a player at the given offset. Line of
     * sight and invisibility are the caller's; this is range and the cone.
     */
    public static boolean inView(double dx, double dy, double dz, float yaw) {
        double flat = Math.hypot(dx, dz);
        if (flat > NOTICE_RANGE || Math.abs(dy) > NOTICE_HEIGHT) return false;
        if (flat < 1e-6) return true;
        double rad = Math.toRadians(yaw);
        double cos = (-Math.sin(rad) * dx + Math.cos(rad) * dz) / flat;
        return cos >= Math.cos(Math.toRadians(NOTICE_HALF_ANGLE)) - 1e-9;
    }

    /** A surviving Mourner releases exactly once, regardless of damage or stagger. */
    public static boolean releases(int howlTick, boolean alive) {
        return alive && howlTick == WINDUP_TICKS;
    }

    /** Soul fire gathers until release. */
    public static boolean windup(int howlTick) {
        return howlTick >= 0 && howlTick < WINDUP_TICKS;
    }

    /** How many bodies answer when {@code players} players (including the one it saw) stand near it. */
    public static int hordeSize(int players) {
        return Math.min(HORDE_CAP, HORDE_BASE + HORDE_PER_PLAYER * Math.max(0, players - 1));
    }

    /** The kind of one body, from a roll in [0, 1); a horde has at most one brute. */
    public static Body body(double roll, boolean bruteAlready) {
        if (!bruteAlready && roll < BRUTE_SHARE) return Body.BRUTE;
        return roll < BRUTE_SHARE + ARCHER_SHARE ? Body.ARCHER : Body.CRAWLER;
    }

    /** Whether a howl started at {@code readyAt} may begin at {@code now} (world ticks). */
    public static boolean canHowl(long now, long readyAt) {
        return now >= readyAt;
    }
}
