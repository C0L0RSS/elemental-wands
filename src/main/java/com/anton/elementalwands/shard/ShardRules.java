package com.anton.elementalwands.shard;

import com.anton.elementalwands.data.WandSpells;
import com.anton.elementalwands.data.WizardAffinity;
import java.util.Set;

/** Timing and power for the spells with an empowered cast. */
public final class ShardRules {
    public static final int DURATION_TICKS = 200;
    public static final int COOLDOWN_TICKS = 320;
    public static final float POWER = 2.0f;
    public static final float VISUAL_SCALE = 1.6f;

    private static final Set<String> POWERED_SPELLS = Set.of(
            "inferno_wave", "dragons_pyre", "flamethrower", "fire_hop", "flashover", "powder_trail", "hot_potato",
            "sky_shear", "gale_daggers", "orbiting_blades", "boomerang_blade",
            "gathered_mass", "stone_wall", "faultline", "stone_charge", "skipping_stone", "earthdive",
            "seed", "thorn_lash", "tendril_bloom", "shoulder_bloom", "overripe",
            "singularity_bolt", "astral_double", "gravity_well", "starlings", "deja_vu");

    /** The footprint and its telegraph grow together, separately from the ornamental effects. */
    public static float areaScale(boolean powered) {
        return powered ? 1.25f : 1.0f;
    }

    public static boolean empowers(String spellId, WizardAffinity affinity) {
        if (!POWERED_SPELLS.contains(spellId)) return false;
        var spell = WandSpells.find(spellId);
        return spell != null && spell.affinity() == affinity && !spell.ultimate();
    }

    public static boolean waiting(long now, long until) {
        return now < until;
    }

    public static float multiplier(boolean powered) {
        return powered ? POWER : 1.0f;
    }

    public static float visualScale(boolean powered) {
        return powered ? VISUAL_SCALE : 1.0f;
    }

    private ShardRules() {}
}
