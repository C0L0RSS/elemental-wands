package com.anton.elementalwands.entity;

/**
 * Health and the stone shell. Phase one wears the shell toward the break (visible crack stages);
 * the break at half health is the phase change. The chest stays shut: the core never comes out.
 */
public final class GuardianShellRules {
    /** Height of the core above its feet: where the burst and the pulse come from. */
    public static final double CORE_HEIGHT = 3.3;
    private GuardianShellRules() {}

    /** 1,400 alone; each extra player adds {@link BossPartyHealth}'s share of that. */
    public static int health(int players) { return BossPartyHealth.of(1400, players); }
    // Ordinary attacks retain their full strength; exceptional burst still grows, more slowly.
    public static float impact(float damage) {
        if (!Float.isFinite(damage) || damage <= 0) return 0;
        return Math.min(damage, 40) + Math.max(0, damage - 40) * .35f;
    }
    /** Phase one cannot lose health below this until the shell has broken. */
    public static float gate(float maximum) { return maximum * (float)GuardianPhaseRules.THRESHOLD; }
    /** Crack stage 0–3 as phase one wears toward the break; a broken shell stays fully cracked. */
    public static int cracks(float health, float maximum, boolean broken) {
        if (broken) return 3;
        float worn = (1 - health / Math.max(1, maximum)) / (1 - (float)GuardianPhaseRules.THRESHOLD);
        return Math.clamp((int)Math.floor(worn * 4 + 1e-4f), 0, 3);
    }
}
