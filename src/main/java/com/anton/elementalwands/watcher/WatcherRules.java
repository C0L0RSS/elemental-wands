package com.anton.elementalwands.watcher;

/**
 * The pure rules of the ink watchers, with no game objects in them, so the contract check can run them without
 * Minecraft: how often a player is watched by how many trail bosses they have beaten, what stops a roll, when it can
 * wear the player's skin, and how a place to stand is judged. Times are in ticks.
 */
public final class WatcherRules {
    private WatcherRules() {}

    /** Keep the original packet IDs. Retired and unknown forms always use the stranger. */
    public enum Kind {
        SHAPE(2), SELF(3);

        private final int id;

        Kind(int id) { this.id = id; }

        public int id() { return id; }
        public static Kind byId(int id) { return id == SELF.id ? SELF : SHAPE; }
    }

    // ---- How often -----------------------------------------------------------------------------------

    /** Each player rolls once a minute of play. */
    public static final int ROLL_EVERY = 1200;
    // No sightings until a trail victory. Even after all four, allow about an hour between visits.
    private static final int[] ONE_IN = {0, 300, 150, 85, 50};
    /** After a watcher, none for this long, however lucky the rolls: it stays an event. */
    public static final int REST = 20 * 60 * 15;
    /** A won roll waits this long for a quiet moment and a place to stand before it lapses. */
    public static final int PENDING = 20 * 60 * 3;
    /** While a won roll waits, it looks again this often. */
    public static final int RETRY = 100;

    public static int clampWins(int wins) { return Math.clamp(wins, 0, ONE_IN.length - 1); }
    /** The chance that one roll shows a watcher. */
    public static double chance(int wins) {
        int interval = ONE_IN[clampWins(wins)];
        return interval == 0 ? 0 : 1.0 / interval;
    }
    /** Minutes of play between watchers on average, the rest after each one included. */
    public static double averageMinutes(int wins) {
        return ROLL_EVERY / 1200.0 / chance(wins) + REST / 1200.0;
    }
    /** Whether a roll of {@code roll} (0 inclusive to 1 exclusive) wins. */
    public static boolean wins(int wins, double roll) { return wins > 0 && roll >= 0 && roll < chance(wins); }

    // ---- How long ------------------------------------------------------------------------------------

    /** An offscreen spawn is allowed to wait for its first glimpse. A lost sighting is final. */
    public enum Sight { UNSEEN, VISIBLE, GONE }

    public static Sight observe(Sight previous, boolean visible) {
        if (previous == Sight.GONE) return Sight.GONE;
        if (visible) return Sight.VISIBLE;
        return previous == Sight.VISIBLE ? Sight.GONE : Sight.UNSEEN;
    }

    public static final int LINGER_MIN = 20 * 40, LINGER_MAX = 20 * 80;
    /** Minimum distance to a watcher that is still standing. */
    public static final double APPROACH = 10;
    /** Safety limit for an uninterrupted stare, in ticks. */
    public static final int STARE = 70;
    /** Even tracking it just outside the stare cone cannot keep it standing indefinitely. */
    public static final int WATCHED = 120;
    public static final double BACK_OFF = 16, CLOSING = 5;

    public static boolean retreat(int stared, int visibleTicks, double firstDistance, double distance) {
        return stared >= STARE || visibleTicks >= WATCHED || distance <= BACK_OFF || firstDistance - distance >= CLOSING;
    }

    /** Within this many degrees of the middle of the view counts as staring at it. */
    public static final double STARE_CONE = 7;
    /** Swinging or using an item within this many degrees of it counts as attacking toward it. */
    public static final double ATTACK_CONE = 18;

    public static int linger(double roll) { return LINGER_MIN + (int) Math.floor(Math.clamp(roll, 0, .999999) * (LINGER_MAX - LINGER_MIN + 1)); }
    /** How long the server counts a watcher as out for its player: its maximum stay and a margin for lag. */
    public static int outFor(int linger) { return linger + 60; }

    // ---- What stops a roll ---------------------------------------------------------------------------

    /** The state of one player at one moment, as far as a watcher cares. */
    public record Moment(boolean alive, boolean spectator, boolean bossRealm, boolean bossFight, boolean cinematic,
                         boolean combat, boolean watcherOut, boolean sleeping, boolean underwater) {
        /** A player out in the world with nothing going on. */
        public static Moment quiet() { return new Moment(true, false, false, false, false, false, false, false, false); }
    }

    /** Why no watcher can come now, or null when one can. */
    public static String blocked(Moment m) {
        if (!m.alive()) return "dead";
        if (m.spectator()) return "spectating";
        if (m.bossRealm()) return "in a boss realm";
        if (m.bossFight()) return "in a boss fight";
        if (m.cinematic()) return "watching a cinematic";
        if (m.combat()) return "in combat";
        if (m.watcherOut()) return "a watcher is already out";
        if (m.sleeping()) return "asleep";
        if (m.underwater()) return "underwater";
        return null;
    }

    /** After the fourth trail win, half of all sightings wear the viewer's own skin. */
    public static Kind pick(int wins, double roll) {
        return clampWins(wins) == 4 && roll >= .5 ? Kind.SELF : Kind.SHAPE;
    }

    // ---- Where it stands -----------------------------------------------------------------------------

    /** Heights above the feet used by both server placement and the client's sight test. */
    public static final float EYES = 1.62f, CHEST = 1.08f;

    /** It stands this far away, measured flat. */
    public static final double NEAR = 24, FAR = 48;
    /**
     * Degrees off where the player is looking: never inside the middle of the view, where it would simply be in front of
     * their face, and never squarely behind them; somewhere a glance or a turn finds it.
     */
    public static final double MIN_OFF = 30, MAX_OFF = 140;
    /** With "ahead" (the review command), it stands within this many degrees of the view instead. */
    public static final double AHEAD = 25;
    /** How far below or above the player's feet a spot may be. */
    public static final double LOWEST = -12, HIGHEST = 24;

    /**
     * One place it might stand, as the server found it: flat distance; degrees off the player's view; how far its feet
     * are above the player's; whether it stands on solid, dry ground with room for its body; whether the player's eyes
     * can see its head; whether it has open sky above it; and whether trees stand at its side (a treeline).
     */
    public record Spot(double distance, double off, double rise, boolean ground, boolean room, boolean seen,
                       boolean openSky, boolean besideTrees) {}

    /** Why a spot is no good, or null if it will do. */
    public static String rejected(Spot s, boolean ahead) {
        if (s.distance() < NEAR || s.distance() > FAR) return "too near or too far";
        if (ahead ? s.off() > AHEAD : s.off() < MIN_OFF || s.off() > MAX_OFF) return ahead ? "not ahead" : "in front of their face or behind them";
        if (s.rise() < LOWEST || s.rise() > HIGHEST) return "too far below or above";
        if (!s.ground()) return "no ground";
        if (!s.room()) return "no room";
        if (!s.seen()) return "out of sight";
        return null;
    }

    /**
     * How good a spot is, higher better, or negative when it is no good. Higher ground than the player (a hilltop),
     * the edge of trees (a treeline), open sky, the middle of the distance band (the far end of a field) and the side of
     * the view all count for it.
     */
    public static double score(Spot s, boolean ahead) {
        if (rejected(s, ahead) != null) return -1;
        double score = 1;
        score += .9 * Math.clamp(s.rise() / 8, -1, 1);
        if (s.besideTrees()) score += .5;
        if (s.openSky()) score += .3;
        score += .3 * (1 - Math.abs(s.distance() - 36) / 12);
        if (!ahead) score += .4 * (1 - Math.min(1, Math.abs(s.off() - 75) / 65));
        return Math.max(.01, score);
    }
}
