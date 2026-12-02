package com.anton.elementalwands.entity;

/**
 * How every boss's health grows with its party. A group never deals as many times a lone
 * player's damage as it has players (attention is shared, players fall and watch), so each
 * player after the first adds well under a full solo fight's worth.
 */
public final class BossPartyHealth {
    /** Each player after the first adds this many hundredths of the boss's solo health. */
    public static final int EXTRA_PLAYER_PERCENT = 35;
    private BossPartyHealth() {}

    /** A boss with {@code solo} health alone, fought by {@code players} (counted from one, up to 64). */
    public static int of(int solo, int players) {
        return solo * (100 + EXTRA_PLAYER_PERCENT * (Math.clamp(players, 1, 64) - 1)) / 100;
    }
}
