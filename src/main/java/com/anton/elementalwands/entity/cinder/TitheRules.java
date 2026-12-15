package com.anton.elementalwands.entity.cinder;

/**
 * The Tithe Collector's rules, free of Minecraft state so the contract check can run them: how it asks for
 * the king's tithe, what counts as paying, how its coffer slam is timed and how hard it lands.
 */
public final class TitheRules {
    private TitheRules() {}

    // ── Asking ──────────────────────────────────────────────────────────────

    /** It notices a player this close (blocks) and in sight, and comes to ask. */
    public static final double NOTICE = 10;
    /** It stops this far from the player (between centres) and holds out its dish. */
    public static final double ASK_DISTANCE = 2.4;
    /** A player who gets this far away is let go, neither paid nor fought. */
    public static final double LET_GO = 24;
    /** Let a visitor slip away after five seconds of being unable to hand over gold. */
    public static final int OUT_OF_REACH = 100;
    /** Ticks of asking before it starts tapping its foot and jabbing the dish. */
    public static final int IMPATIENT = 120;
    /** Ticks of asking before it takes the silence as a refusal and fights. */
    public static final int PATIENCE = 200;
    /** After letting a player go unpaid it asks nobody for this long. */
    public static final int ASK_AGAIN = 400;
    /** A paid collector walks away, and crumbles to ash once no player is within GONE or after LEAVE ticks. */
    public static final int LEAVE = 600, LEAVE_AT_LEAST = 100;
    public static final double GONE = 20;
    /** Ticks between the clinks of its coffer while it asks. */
    public static final int RATTLE = 40;

    public enum Mood { ASKING, IMPATIENT, REFUSED }

    /** Where a request stands after this many ticks of asking. */
    public static Mood mood(int asked) {
        if (asked >= PATIENCE) return Mood.REFUSED;
        return asked >= IMPATIENT ? Mood.IMPATIENT : Mood.ASKING;
    }

    /**
     * One tick of asking. Its patience holds while the player has gold in hand: it waits to be paid. A player can
     * stand holding gold for as long as they like; it costs them their hands, and the collector nothing.
     */
    public static int advance(int asked, boolean goldInHand) {
        return goldInHand ? asked : asked + 1;
    }

    /** A paused clock (including zero) never repeats a clink. */
    public static boolean rattles(int before, int after) {
        return after > before && after % RATTLE == 0 && after < PATIENCE;
    }

    /** Count only ticks in which the player actually has a chance to pay. */
    public static boolean offering(double distanceSquared, boolean inSight) {
        return inSight && distanceSquared <= ASK_DISTANCE * ASK_DISTANCE;
    }

    /** Whether it can be paid now: alive, not already paid, and not in the middle of a slam or of taking a payment. */
    public static boolean canTake(boolean alive, boolean sated, boolean slamming, boolean accepting) {
        return alive && !sated && !slamming && !accepting;
    }

    // ── The coffer slam ─────────────────────────────────────────────────────

    /**
     * Ticks the client blends into a clip before its clock starts. The slam's hit and aim lock are delayed by this
     * much so damage lands on the frame players see.
     */
    public static final int BLEND = 4;
    /** Ticks from the start of the slam, as the server counts them, to its aim locking and to its hit. */
    public static final int COMMIT = TitheCollectorClips.COMMIT + BLEND, HIT = TitheCollectorClips.HIT + BLEND;
    /** The whole slam, and the rest after it before another may start. */
    public static final int BUSY = TitheCollectorClips.ATTACK + BLEND, REST = 20;
    /** It starts the slam when the gap between the bodies is at most this (blocks), and it can see the target. */
    public static final double START_GAP = 1.6;
    /** Anything whose body is within this of the coffer's centre on the hit tick is struck. */
    public static final double SLAM_RADIUS = 1.4;
    /** A shove that breaks the swing after lock makes it miss, never move the marked circle. */
    public static final double DISRUPT = .75;
    /** Most it turns per tick to follow its target before the aim locks. */
    public static final float TURN = 14;
    /** Base damage (Normal difficulty, before armour). */
    public static final float DAMAGE = 11.5f;
    /** The shove (blocks/tick) away from the coffer, and its lift. */
    public static final double SHOVE = .85, LIFT = .32;
    /** Seconds a struck creature burns. Entities alight never set blocks alight. */
    public static final int BURN = 2;

    /**
     * The coffer swings from the right hand, so it lands right of the body's line. While it aims, the body turns this
     * many degrees (clockwise) off the target so the coffer comes down on the target's line instead.
     */
    public static float slamAim() {
        return (float) -Math.toDegrees(Math.atan2(TitheCollectorClips.COFFER[0], TitheCollectorClips.COFFER[2]));
    }

    /** How far ahead along the line to the target the aimed coffer lands (blocks). */
    public static double slamReach() {
        return Math.hypot(TitheCollectorClips.COFFER[0], TitheCollectorClips.COFFER[2]);
    }

    /** Readable windup: ticks between the start of the slam and the coffer landing. */
    public static int windup() { return HIT; }

    /** Ticks between the aim locking and the hit: the time a player has to sidestep. */
    public static int lockedTicks() { return HIT - COMMIT; }

    /** Vanilla armour (DamageUtil.getDamageLeft) without enchantments. */
    public static float afterArmor(float damage, float armor, float toughness) {
        float perArmor = 2 + toughness / 4;
        float effective = Math.clamp(armor - damage / perArmor, armor * .2f, 20f);
        return damage * (1 - effective / 25);
    }

    /** How vanilla scales a mob's attack on a player with difficulty: 1 easy, 2 normal, 3 hard. */
    public static float scaled(float damage, int difficulty) {
        return switch (difficulty) {
            case 1 -> Math.min(damage / 2 + 1, damage);
            case 3 -> damage * 1.5f;
            default -> damage;
        };
    }

    /** Full sets: iron (15 armour) and diamond (20 armour, 8 toughness). */
    public static final float IRON_ARMOR = 15, IRON_TOUGHNESS = 0, DIAMOND_ARMOR = 20, DIAMOND_TOUGHNESS = 8;

    // ── Where it is found ───────────────────────────────────────────────────

    /** The rest of the Nether: thin, alone or in pairs. Crimson forests' few monsters would let it crowd them, so it is rarer there. */
    public static final int NETHER_WEIGHT = 4, CRIMSON_WEIGHT = 1, NETHER_GROUP_MAX = 2;
    /** Round the Burned Gate, where the king's court began. */
    public static final String GATE = "pyre_gate";
    public static final int GATE_RADIUS = 40, GATE_CAP = 3, GATE_WEIGHT = 1;
}
