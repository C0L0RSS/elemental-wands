package com.anton.elementalwands.spring;

public final class SpringRules {
    /** What a spring shows. Clients draw it from the wellhead's position; nothing about it is saved or sent. */
    public enum Oddity { BALLOON_SHEEP, LOST_PROPERTY, CAIRNS, SKY_FISH }

    public static final int REACH = 12;
    public static final int CLUSTER_CAP = 3;
    public static final int RIPE = 2;
    public static final int GROWTH_STAGE_TICKS = 36_000;
    static final int CHARGE_BONUS_PERCENT = 50;
    private static final Oddity[] ODDITIES = Oddity.values();

    private SpringRules() {}

    public static boolean inReach(double dx, double dy, double dz) {
        return dx * dx + dy * dy + dz * dz <= REACH * REACH;
    }

    /** Hundredths of a charge point, so even repeated one-point hits receive the intended bonus. */
    public static int chargeBonus(int earned) {
        return Math.clamp(earned, 0, 100) * CHARGE_BONUS_PERCENT;
    }

    /** Uses elapsed game ticks, independent of daylight changes. */
    public static int growthStage(long elapsedTicks) {
        return (int) Math.clamp(elapsedTicks / GROWTH_STAGE_TICKS, 0, RIPE);
    }

    public static Oddity oddity(int x, int z) {
        long hash = x * 341873128712L + z * 132897987541L;
        hash = (hash ^ (hash >>> 33)) * 0xff51afd7ed558ccdL;
        return ODDITIES[Math.floorMod(hash ^ (hash >>> 33), ODDITIES.length)];
    }
}
