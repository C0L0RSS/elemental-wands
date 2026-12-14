package com.anton.elementalwands.greed;

import java.util.Set;

/**
 * Greed's pure rules: who can carry it, how often it appears, what each level changes and the bite's timing
 * and reach. Nothing here touches the world, so {@code GreedContractTest} checks it without launching Minecraft.
 * Every chance greed has lives in this class.
 */
public final class GreedRules {
    private GreedRules() {}

    public static final int NONE = 0, TOUCHED = 1, COVERED = 2, TAKEN = 3;

    // ---- How often it appears -------------------------------------------------------------------------

    /*
     * Rolled once for each mob that spawns naturally (or with its chunk), using the boss wins of the nearest player.
     * The intended feel: before any boss, a player meets a touched mob now and then (about one in two hundred and
     * fifty spawns, so a night or two apart) and a covered one rarely; a taken mob is a story to tell. After all four
     * trail bosses the world feels clearly more infected, yet a touched mob is still a find, a covered one an event,
     * and a taken one rarer than a skeleton horseman. Each step is roughly ten times rarer than the one below it.
     */
    private static final double TOUCHED_BASE = .004, TOUCHED_PER_WIN = .0025;   // 0.4 % → 1.4 %
    private static final double COVERED_BASE = .0004, COVERED_PER_WIN = .0004;  // 0.04 % → 0.2 %
    private static final double TAKEN_BASE = .00002, TAKEN_PER_WIN = .00005;    // 0.002 % → 0.022 %
    /** How far away the nearest player may be for their wins to count; beyond it a spawn counts as no wins. */
    public static final double WINS_RANGE = 128;

    /** The chance that a natural spawn starts at exactly this level, for a nearest player with these boss wins. */
    public static double chance(int level, int wins) {
        int w = Math.clamp(wins, 0, 4);
        return switch (level) {
            case TOUCHED -> TOUCHED_BASE + TOUCHED_PER_WIN * w;
            case COVERED -> COVERED_BASE + COVERED_PER_WIN * w;
            case TAKEN -> TAKEN_BASE + TAKEN_PER_WIN * w;
            default -> 0;
        };
    }

    /** The level a natural spawn starts at, from one uniform roll in [0, 1); the rarest level is checked first. */
    public static int roll(int wins, double r) {
        double taken = chance(TAKEN, wins), covered = taken + chance(COVERED, wins), touched = covered + chance(TOUCHED, wins);
        if (r < taken) return TAKEN;
        if (r < covered) return COVERED;
        if (r < touched) return TOUCHED;
        return NONE;
    }

    // ---- Who can carry it -----------------------------------------------------------------------------

    /**
     * Never these, whatever their class: bosses, and mobs whose body or way of moving greed's behaviour cannot drive
     * (flyers, hoverers, the shulker in its shell). Players and the mod's own entities are refused before this list.
     */
    private static final Set<String> NEVER = Set.of(
            "minecraft:ender_dragon", "minecraft:wither", "minecraft:elder_guardian", "minecraft:warden",
            "minecraft:bee", "minecraft:parrot", "minecraft:allay", "minecraft:vex", "minecraft:blaze", "minecraft:breeze",
            "minecraft:ghast", "minecraft:happy_ghast", "minecraft:phantom", "minecraft:bat", "minecraft:shulker",
            "minecraft:iron_golem", "minecraft:snow_golem", "minecraft:creaking", "minecraft:giant", "minecraft:armor_stand");

    /**
     * Whether a kind of mob can carry greed at all. {@code walker} is true for a mob that finds paths over land (a
     * path-aware mob that is not a water creature); {@code tamed} for a pet with an owner, which greed leaves alone.
     */
    public static boolean canCarry(String id, boolean walker, boolean tamed) {
        if (id == null || id.startsWith("elementalwands:") || id.equals("minecraft:player")) return false;
        return walker && !tamed && !NEVER.contains(id);
    }

    /**
     * The highest level a mob can reach. A mob driven by a brain (villagers, piglins, goats, frogs and the like) only
     * ever gets touched: its quirks work through trading and items, and going wild would fight its brain for the legs.
     */
    public static int maxLevel(boolean brainDriven) { return brainDriven ? TOUCHED : TAKEN; }

    // ---- What each level changes ----------------------------------------------------------------------

    /** Touched mobs keep what they take up to this many stacks, so a hoard stays small enough to carry home. */
    public static final int HOARD_STACKS = 9;
    /** How far a touched mob notices a dropped item, in blocks. */
    public static final double LOOT_SIGHT = 10;
    /** A touched mob that took an item a player threw leaves that player alone for this long: it has been paid. */
    public static final int BRIBE_TICKS = 60 * 20;
    /** A touched zombie with loot in hand runs from a player who comes this close. */
    public static final double SNATCH_FLEE_RANGE = 7;

    /** A touched villager's markup on a trade's first price: half again, at least one more. */
    public static int markup(int baseCount) { return Math.max(1, (int) Math.ceil(baseCount * .5)); }

    /** Whether the level makes the mob hunt players. Touched mobs keep their own manners. */
    public static boolean wild(int level) { return level >= COVERED; }
    /** Whether the level grows tentacles. */
    public static boolean tentacles(int level) { return level >= TAKEN; }

    /** Movement speed added, as a fraction of the mob's own: covered and taken mobs run. */
    public static double speedBonus(int level) { return level >= COVERED ? .35 : 0; }

    /** What a mob with no attack of its own (a cow, a sheep) hits for when it goes wild. */
    public static final double PLAIN_BITE = 3;

    /** A wild mob's bite: its own attack (or {@link #PLAIN_BITE}) half again, at least 1.5 more. */
    public static double biteDamage(double own) {
        double base = own > 0 ? own : PLAIN_BITE;
        return Math.max(base * 1.5, base + 1.5);
    }

    /** After an infected mob drops a player a shard, none drops for that player for this long (an hour of play). */
    public static final int SHARD_REST_TICKS = 60 * 60 * 20;

    /** Whether a player whose last such shard came at {@code last} (null for never) may have another at {@code now}. */
    public static boolean shardRested(long now, Long last) {
        return last == null || now < last || now - last >= SHARD_REST_TICKS;
    }

    /** The chance that an infected mob killed by a player also drops a shard. */
    public static double shardChance(int level) {
        return switch (level) {
            case TOUCHED -> .05;
            case COVERED -> .2;
            case TAKEN -> .6;
            default -> 0;
        };
    }

    // ---- Jaws -----------------------------------------------------------------------------------------

    /** Opening is purely visual. Recovery and cooldown both count from the actual hit, never from pursuit. */
    public record Bite(int openTicks, int recover, int cooldown, double reach, double knockback) {
        public int interval() { return recover + cooldown; }

        /** Stop at tooth reach. Ease into position between bites without slowing a ready charge. */
        public double approachSpeed(double gap, boolean ready) {
            if (gap <= reach + 1e-9) return 0;
            return ready ? CHARGE_SPEED : Math.clamp((gap - reach) * 1.35, .2, CHARGE_SPEED);
        }
    }
    static final double CHARGE_SPEED = 1.25;
    public static final Bite COVERED_BITE = new Bite(4, 10, 10, .14, .45);
    public static final Bite TAKEN_BITE = new Bite(5, 15, 24, .22, .85);
    public static Bite bite(int level) { return level == TAKEN ? TAKEN_BITE : COVERED_BITE; }

    public static double biteDamage(int level, double own) {
        if (!wild(level)) return 0;
        if (level == COVERED) return biteDamage(own);
        return Math.max(8, (own > 0 ? own : PLAIN_BITE) * 2.5);
    }

    /** Minecraft's yaw in degrees for a horizontal direction (dx, dz): 0 looks along +z, 90 along -x. */
    public static double yawTo(double dx, double dz) { return Math.toDegrees(Math.atan2(-dx, dz)); }

    /** The smallest angle between two yaws, in degrees, 0 to 180. */
    public static double yawGap(double a, double b) {
        double d = ((a - b) % 360 + 540) % 360 - 180;
        return Math.abs(d);
    }

    /** Steering and damage use the same edge-to-edge distance, including on diagonal approaches. */
    static double biteGap(double dx, double dz, double mobWidth, double targetWidth) {
        double halfWidths = (mobWidth + targetWidth) * .5;
        return Math.hypot(Math.max(0, Math.abs(dx) - halfWidths), Math.max(0, Math.abs(dz) - halfWidths));
    }

    /** One close target in front of the jaws. Even a point-blank bite can miss behind the head. */
    public static boolean biteHits(Bite bite, double dx, double dy, double dz, double yaw,
                                   double mobWidth, double targetWidth) {
        if (Math.abs(dy) > 1.25 || biteGap(dx, dz, mobWidth, targetWidth) > bite.reach() + 1e-9) return false;
        return dx * dx + dz * dz < .01 || yawGap(yawTo(dx, dz), yaw) <= 38;
    }
}
