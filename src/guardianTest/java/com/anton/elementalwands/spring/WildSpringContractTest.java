package com.anton.elementalwands.spring;

import java.util.EnumSet;

/** Spring rules that can run without starting Minecraft. */
public final class WildSpringContractTest {
    public static void main(String[] args) {
        require(SpringRules.REACH == 12 && SpringRules.inReach(12, 0, 0), "inclusive twelve-block reach");
        require(!SpringRules.inReach(12.01, 0, 0) && !SpringRules.inReach(0, -13, 0), "horizontal and vertical limit");
        require(SpringRules.inReach(8, 8, 0) && !SpringRules.inReach(8, 8, 8), "spherical reach");
        require(SpringRules.inReach(-4, 8, -8) && !SpringRules.inReach(-4, 8.01, -8), "diagonal boundary");

        require(SpringRules.chargeBonus(0) == 0 && SpringRules.chargeBonus(-5) == 0, "no idle charge");
        require(2 * SpringRules.chargeBonus(1) == 100, "fractional charge adds up");
        require(SpringRules.chargeBonus(2) == 100 && SpringRules.chargeBonus(5) == 250, "fifty percent bonus");
        require(SpringRules.chargeBonus(Integer.MAX_VALUE) == 5000, "large awards cannot wrap");

        require(SpringRules.CLUSTER_CAP == 3 && SpringRules.RIPE == 2, "three sockets and three stages");
        require(SpringRules.growthStage(Long.MIN_VALUE) == 0 && SpringRules.growthStage(35_999) == 0, "bud");
        require(SpringRules.growthStage(36_000) == 1 && SpringRules.growthStage(71_999) == 1, "growing");
        require(SpringRules.growthStage(72_000) == 2 && SpringRules.growthStage(Long.MAX_VALUE) == 2,
                "ripe at three game days, including after a long unload");

        var seen = EnumSet.noneOf(SpringRules.Oddity.class);
        int[] counts = new int[SpringRules.Oddity.values().length];
        int sites = 0;
        for (int x = -72; x <= 72; x++) {
            for (int z = -72; z <= 72; z++) {
                var first = SpringRules.oddity(x * 16 + 8, z * 16 + 8);
                require(first == SpringRules.oddity(x * 16 + 8, z * 16 + 8), "same oddity after revisiting");
                seen.add(first);
                counts[first.ordinal()]++;
                sites++;
            }
        }
        require(seen.size() == SpringRules.Oddity.values().length, "all oddities possible at chunk centers");
        for (int count : counts) {
            require(Math.abs(count * counts.length - sites) < sites / 5, "oddities are roughly even");
        }
        System.out.println("Wild-magic spring rules passed");
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
