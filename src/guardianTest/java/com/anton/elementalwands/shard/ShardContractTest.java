package com.anton.elementalwands.shard;

import com.anton.elementalwands.data.WandSpells;
import com.anton.elementalwands.data.WizardAffinity;
import java.util.Set;
import java.util.stream.Collectors;

public final class ShardContractTest {
    public static void main(String[] args) {
        Set<String> passes = Set.of(
                "fractured_beam",
                "meteor", "zephyr_strike", "titan_dome", "overgrowth", "hollow_purple",
                "waylay_dash", "updraft", "springbloom", "blink_rift", "cloud_nine", "vine_swing");
        Set<String> spends = Set.of(
                "inferno_wave", "dragons_pyre", "flamethrower", "fire_hop", "flashover", "sky_shear", "gale_daggers",
                "gathered_mass", "stone_wall", "faultline", "stone_charge", "seed", "thorn_lash", "tendril_bloom",
                "singularity_bolt", "astral_double", "gravity_well", "powder_trail", "hot_potato", "orbiting_blades",
                "boomerang_blade", "skipping_stone", "earthdive", "shoulder_bloom", "overripe", "starlings", "deja_vu");
        var unclassified = WandSpells.ALL.stream().map(WandSpells.Spell::id).collect(Collectors.toSet());
        unclassified.removeAll(passes);
        unclassified.removeAll(spends);
        require(unclassified.isEmpty(), "Decide shard behavior for " + unclassified);
        require(WandSpells.ALL.size() == passes.size() + spends.size(), "Shard rules still list a retired spell");

        for (var spell : WandSpells.ALL) {
            for (var affinity : WizardAffinity.values()) {
                boolean expected = spends.contains(spell.id()) && affinity == spell.affinity();
                require(ShardRules.empowers(spell.id(), affinity) == expected,
                        "Unexpected outcome for " + spell.id() + " with " + affinity);
            }
        }
        require(!ShardRules.empowers("missing", WizardAffinity.FIRE), "Unknown spell spent a shard");
        require(ShardRules.DURATION_TICKS == 200 && ShardRules.COOLDOWN_TICKS == 320, "Shard timing changed");
        long until = 400 + ShardRules.DURATION_TICKS;
        require(ShardRules.waiting(until - 1, until) && !ShardRules.waiting(until, until),
                "Pending needs to expire on its deadline");
        require(ShardRules.multiplier(false) == 1 && ShardRules.multiplier(true) == 2, "Spell power changed");
        require(ShardRules.visualScale(false) == 1 && ShardRules.visualScale(true) == 1.6f, "Cast size changed");

        require(ShardRules.areaScale(false) == 1 && ShardRules.areaScale(true) == 1.25f, "Trap size changed");

        int found = 0;
        for (int i = 0; i < 4096; i++) {
            long seed = i * 0x9E3779B97F4A7C15L;
            boolean first = ShardLoot.trailChest(seed);
            require(first == ShardLoot.trailChest(seed), "A trail chest rerolled");
            if (first) found++;
        }
        require(found > 245 && found < 410, "Trail chest rate is outside 6–10%: " + found);
        System.out.println("Shard contracts passed for " + WandSpells.ALL.size() + " spells");
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
