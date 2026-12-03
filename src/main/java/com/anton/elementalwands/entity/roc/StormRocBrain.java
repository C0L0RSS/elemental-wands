package com.anton.elementalwands.entity.roc;

import static com.anton.elementalwands.entity.roc.StormRocRules.*;

import com.anton.elementalwands.summit.StormSummitLayout;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.DoubleSupplier;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Difficulty;

/**
 * What the Roc decides, independent of a running world. Like the Guardian and the Pyre King it is a
 * hand-written rule system: where its target stands and which way its body faces decide what it
 * can reach, what the target just did tilts the weights, and chance picks among them. It is the
 * raptor: it watches, and it commits on whoever is predictable. Its body turns
 * slowly, so getting beside it takes its bill away; its aims run ahead of a runner and lock late,
 * so a straight line is hit and a sharp turn is the dodge.
 */
public final class StormRocBrain {
    private StormRocBrain() {}

    /** Straight-ahead distances from its feet that a head attack's bill can reach. */
    public record Reach(double min, double max) {
        public boolean has(double distance) { return distance >= min && distance <= max; }
    }

    /**
     * Measured from the shipped sockets, so a retimed or reposed clip keeps the choices honest. A
     * one-block margin leaves room for a target drifting through the windup.
     */
    public static final class Reaches {
        /** The bite closes this far ahead of its feet, standing or after a leap that carries it up to BITE_LUNGE further. */
        public static final double BITE_AT = flat(StormRocPose.socket(Action.BITE.pose, Action.BITE.impact, "beak")).length();
        public static final double BITE_LEAP_AT = flat(StormRocPose.socket("bite_leap", BITE_LEAP_IMPACT, "beak")).length();
        public static final Reach BITE = new Reach(BITE_AT - (BITE_RADIUS - 1), Math.max(BITE_AT, BITE_LEAP_AT) + BITE_LUNGE + BITE_RADIUS - 1);
        public static final Reach SWING = reach(Action.SWING_LEFT.pose, Action.SWING_LEFT.impact, Action.SWING_LEFT.impact + SWING_SWEEP, SWING_RADIUS - 1);
        public static final double SCREAM_START = flat(StormRocPose.socket(Action.SCREAM.pose, Action.SCREAM.impact, "beak")).length();
        private Reaches() {}
    }

    /** Model space faces -Z, so a target straight ahead at distance d sits at (0, -d). */
    private static Reach reach(String pose, int from, int to, double radius) {
        double min = Double.MAX_VALUE, max = -1;
        for (double d = 0; d <= 60; d += .25) {
            for (int t = from; t <= to; t++) {
                Vec3d bill = StormRocPose.socket(pose, t, "beak");
                if (Math.hypot(bill.x, bill.z + d) > radius) continue;
                min = Math.min(min, d);
                max = Math.max(max, d);
                break;
            }
        }
        return new Reach(min, max);
    }

    private static Vec3d flat(Vec3d v) { return new Vec3d(v.x, 0, v.z); }

    // ── Aim ──────────────────────────────────────────────────────────────────

    /**
     * Where a player running steadily will be in this many ticks. The lead is capped, so a dash
     * or a throw cannot fling an aim across the summit.
     */
    public static Vec3d lead(Vec3d position, Vec3d velocity, int ticks) {
        Vec3d offset = new Vec3d(velocity.x, 0, velocity.z).multiply(Math.max(0, ticks));
        if (offset.length() > LEAD_CAP) offset = offset.normalize().multiply(LEAD_CAP);
        return position.add(offset);
    }

    /**
     * How far off its facing (degrees) a target may stand for it to bring this attack round in
     * time: it turns TURN_RATE a tick until the aim locks, less a margin for a target still moving.
     */
    public static double turnBudget(Action action) {
        return action == Action.STAMPEDE ? 180 : action == Action.WING ? 180 : action.lock * TURN_RATE - 10;
    }

    // ── Who it turns on ──────────────────────────────────────────────────────

    /** A player it could attack. Threat is the damage they dealt it recently, decayed. */
    public record Candidate(UUID id, double distance, double threat, boolean still, boolean healing) {}

    /**
     * Who it turns on. Anyone left alone for NEGLECT ticks comes first. Otherwise the highest
     * priority wins: recent damage dealt, eating, standing still, and time since it last attacked
     * them, with distance breaking ties, so equal threat still rotates through the party.
     * {@code avoid} (whom it just attacked, inside a string) is skipped when someone else qualifies.
     * A player it has not weighed before joins {@code lastTargeted} as of now, so their NEGLECT
     * ticks run from the first time it could have attacked them.
     */
    public static Candidate focus(List<Candidate> players, Map<UUID, Long> lastTargeted, long now, UUID avoid) {
        for (var p : players) lastTargeted.putIfAbsent(p.id(), now);
        List<Candidate> pool = players;
        if (avoid != null && pool.stream().anyMatch(p -> !p.id().equals(avoid)))
            pool = pool.stream().filter(p -> !p.id().equals(avoid)).toList();
        Comparator<Candidate> ties = Comparator.<Candidate>comparingDouble(Candidate::distance).thenComparing(p -> p.id().toString());
        var neglected = pool.stream().filter(p -> unattacked(p, lastTargeted, now) >= NEGLECT)
                .min(Comparator.<Candidate>comparingLong(p -> -unattacked(p, lastTargeted, now)).thenComparing(ties));
        if (neglected.isPresent()) return neglected.get();
        return pool.stream().min(Comparator.<Candidate>comparingDouble(p -> -priority(p, lastTargeted, now)).thenComparing(ties)).orElse(null);
    }

    public static double priority(Candidate player, Map<UUID, Long> lastTargeted, long now) {
        return player.threat() + (player.healing() ? HEALING_PRIORITY : 0) + (player.still() ? STILL_PRIORITY : 0)
                + NEGLECT_PRIORITY * Math.min(NEGLECT, unattacked(player, lastTargeted, now)) / 20.0;
    }

    private static long unattacked(Candidate player, Map<UUID, Long> lastTargeted, long now) {
        Long at = lastTargeted.get(player.id());
        return at == null ? 0 : Math.max(0, now - at);
    }

    // ── The brawl's chooser ──────────────────────────────────────────────────

    /**
     * What it knows about its target when it picks. Distance is in blocks from its feet.
     *
     * @param bearing degrees its target stands off its facing: 0 straight ahead, 180 behind
     * @param rightSide which side of its bill they stand on, which picks the sweep's direction
     * @param healing they are eating or drinking
     * @param airborne they are well off the rock: launched, hovering or falling
     * @param still they have stood in place for a moment, usually to cast
     * @param keptAway they have stayed out past RANGED_DISTANCE, or just hit it from there
     * @param dashed they have just spent a dash or a blink
     * @param flanked somebody else stands beside or behind it, inside the Thunderclap's reach
     * @param chargeReady the Thunder Charge is off its cooldown
     * @param camped attacks it has made since it last moved
     */
    public record Read(double distance, double bearing, boolean rightSide, boolean healing, boolean airborne, boolean still,
                       boolean keptAway, boolean dashed, boolean flanked, boolean chargeReady, int camped) {
        /** A target on the rock in front of it, doing nothing in particular. */
        public Read(double distance, double bearing) {
            this(distance, bearing, false, false, false, false, false, false, false, true, 0);
        }
    }

    /**
     * The weights of every attack it could start now. Its bill reaches only what its slow body can
     * turn to before the aim locks, so the front draws the bite, the sweep and the scream; beside,
     * behind or under it the Thunderclap answers; the Raptor Strike and the Thunder Charge close
     * distance. What the target is doing tilts it: eating or standing still draws the fast, straight
     * hits; keeping away draws the charge and the strike; a player in the air draws the bite's burst.
     */
    public static Map<Action, Double> weights(Read read, Action last, Action before) {
        Map<Action, Double> w = new EnumMap<>(Action.class);
        double d = read.distance(), b = read.bearing();
        Action sweep = read.rightSide() ? Action.SWING_LEFT : Action.SWING_RIGHT;
        boolean close = d < WING_REACH - 2;
        if (b <= turnBudget(Action.BITE) && Reaches.BITE.has(d)) w.put(Action.BITE, 5.0);
        if (b <= turnBudget(sweep) && Reaches.SWING.has(d)) w.put(sweep, 5.0);
        if (b <= turnBudget(Action.SCREAM) && d >= Reaches.SCREAM_START) w.put(Action.SCREAM, d > Reaches.BITE.max() ? 6.0 : 4.0);
        // Beside it, behind it or under its chest no bill reaches: there the wings answer. In front
        // of it they are a mix-up.
        if (close) w.put(Action.WING, b > FRONT || d < Reaches.SWING.min() ? 8.0 : 1.5);
        if (b <= turnBudget(Action.POUNCE)) w.put(Action.POUNCE, d > POUNCE_FAR ? 6.0 : close ? 1.5 : 2.0);
        if (read.chargeReady() && d >= CHARGE_MIN) w.put(Action.STAMPEDE, 2.0);

        if (read.keptAway()) {
            w.computeIfPresent(Action.STAMPEDE, (a, x) -> x + 8);
            w.computeIfPresent(Action.POUNCE, (a, x) -> x + 3);
        }
        // It has stood in one spot long enough: it moves.
        if (read.camped() >= ACTIONS_BEFORE_POUNCE) w.computeIfPresent(Action.POUNCE, (a, x) -> x + 6);
        // Standing still to cast, or stopping to eat, is what its fast straight hits are for.
        if (read.still() || read.healing()) {
            w.computeIfPresent(Action.SCREAM, (a, x) -> x + 8);
            w.computeIfPresent(sweep, (a, x) -> x + (read.healing() ? 8 : 3));
        }
        // A dash is spent: the next aim finds them where they landed, with no dash to answer it.
        if (read.dashed()) {
            w.computeIfPresent(Action.SCREAM, (a, x) -> x + 4);
            w.computeIfPresent(sweep, (a, x) -> x + 4);
        }
        // Off the rock the scream passes under them and the Thunderclap cannot crush them; the bite's burst reaches.
        if (read.airborne()) {
            w.computeIfPresent(Action.BITE, (a, x) -> x + 8);
            w.computeIfPresent(Action.SCREAM, (a, x) -> x * .2);
            w.computeIfPresent(Action.WING, (a, x) -> x * .2);
        }
        // Somebody else is beside it while it looks at this player.
        if (read.flanked()) w.merge(Action.WING, 5.0, Math::max);
        // Never the same attack three times running, and seldom twice. Both sweeps count as one.
        if (last != null && w.size() > 1) {
            boolean twice = before != null && family(last) == family(before);
            for (Action a : Action.values()) {
                if (family(a) != family(last)) continue;
                if (twice) w.remove(a);
                else w.computeIfPresent(a, (k, x) -> x * .45);
            }
        }
        return w;
    }

    private static Action family(Action action) { return action.swing() ? Action.SWING_LEFT : action; }

    /** Null when nothing reaches its target: it keeps turning toward them instead. */
    public static Action choose(Read read, Action last, Action before, DoubleSupplier random) {
        return pick(weights(read, last, before), random);
    }

    public static <T> T pick(Map<T, Double> weights, DoubleSupplier random) {
        double total = 0;
        for (double weight : weights.values()) total += weight;
        if (total <= 0) return null;
        double roll = random.getAsDouble() * total;
        T chosen = null;
        for (Map.Entry<T, Double> entry : weights.entrySet()) {
            chosen = entry.getKey();
            roll -= entry.getValue();
            if (roll < 0) break;
        }
        return chosen;
    }

    /**
     * These cut its rest short: it answers eating and a spent dash at once, and a player standing
     * still where its scream can reach. Standing still under its bill is left alone: that is the
     * opening a close-range build fights in.
     */
    public static boolean punishes(Read read) {
        boolean front = read.bearing() <= turnBudget(Action.SCREAM);
        return read.healing() || read.dashed() && front
                || read.still() && front && read.distance() >= Reaches.SCREAM_START;
    }

    /**
     * A string is a run of attacks with only STRING_GAP between them, each chosen fresh from where
     * its target has gone; every clip still plays its whole recovery. This is how likely it is to go
     * straight into another. A Raptor Strike that has just landed usually does, the Thunder Charge
     * never does (its skid is the opening), and phase two strings far more often.
     */
    public static double chainChance(boolean two, Action finished, Difficulty difficulty) {
        if (finished == Action.STAMPEDE) return 0;
        double base = finished == Action.POUNCE ? (two ? .9 : .6) : two ? .65 : .35;
        return Math.min(1, base * difficultyScale(difficulty, .6, 1.3));
    }

    /** The most attacks in one string. */
    public static int chainLimit(boolean two) { return two ? 3 : 2; }

    /** The rest after a string, in ticks: shorter with each player and on Hard. */
    public static int rest(int players, Difficulty difficulty) {
        double[] party = {1, .8, .65, .55};
        return Math.max(6, (int) Math.round(REST * party[Math.clamp(players, 1, party.length) - 1] * difficultyScale(difficulty, 1.4, .75)));
    }

    private static double difficultyScale(Difficulty difficulty, double easy, double hard) {
        return difficulty == Difficulty.EASY ? easy : difficulty == Difficulty.HARD ? hard : 1;
    }

    // ── The sky stretch ──────────────────────────────────────────────────────

    /**
     * What it does from the air between brawls, each read by watching the bird and each within
     * spell reach. FLYBY: a fixed line of lightning across the summit; leave the line. SWOOP: its
     * talons, aimed ahead of one challenger and locked late; sidestep after the lock. GALE: it
     * hovers and its wingbeats shove everyone downwind; mind what stands behind you. VOLLEY: fans of
     * feathers thrown as it circles; step between them.
     */
    public enum SkyMove { FLYBY, SWOOP, GALE, VOLLEY }

    /**
     * How many attacks it makes from the air before it comes down. None as the fight opens: after
     * its summon it dives at once. Then one each stretch, and two in phase two (one on Easy).
     *
     * @param stretch how many times it has come down so far in the fight
     */
    public static int skyMoves(int stretch, boolean two, Difficulty difficulty) {
        if (stretch == 0) return 0;
        return two && difficulty != Difficulty.EASY ? 2 : 1;
    }

    /**
     * Which attack it makes from the air. The fight's first is the flyby. After that it never makes
     * the one it made last, and seldom the one before, so all four come round; except that in phase
     * two a second flyby may cross the first in the same stretch. The gale leaves it hovering, with
     * no spire under it to attack from again, so it is only ever a stretch's last.
     *
     * @param last the attack from the air it made last in this fight, and before it
     * @param chained whether its last was made in this same stretch
     * @param closing whether this is the last it makes before it comes down
     */
    public static Map<SkyMove, Double> skyWeights(SkyMove last, SkyMove before, boolean chained, boolean closing, boolean two) {
        Map<SkyMove, Double> w = new EnumMap<>(SkyMove.class);
        if (last == null) {
            w.put(SkyMove.FLYBY, 1.0);
            return w;
        }
        w.put(SkyMove.FLYBY, 4.0);
        w.put(SkyMove.SWOOP, 3.0);
        w.put(SkyMove.VOLLEY, 3.0);
        if (closing) w.put(SkyMove.GALE, 2.5);
        if (before != null && before != last) w.computeIfPresent(before, (m, x) -> x * .5);
        if (two && chained && last == SkyMove.FLYBY) w.put(last, 2.5);
        else w.remove(last);
        return w;
    }

    /**
     * The spire its volley's arc ends on: two round from this one, on the side that carries it
     * nearer its challengers.
     *
     * @param nearer whether the next spire round (perch + 1) is nearer them than the one before
     */
    public static int round(int perch, boolean nearer) {
        int count = StormSummitLayout.PERCHES.length;
        return Math.floorMod(perch + (nearer ? 2 : -2), count);
    }

    /**
     * The spire a flyby or a swoop ends on: the one most nearly straight on from its line, which
     * leaves this spire heading (dx, dz) through a point (x, z) blocks from the summit's centre.
     */
    public static int across(int perch, double x, double z, double dx, double dz) {
        int best = -1;
        double most = -2;
        for (int i = 0; i < StormSummitLayout.PERCHES.length; i++) {
            if (i == perch) continue;
            double px = StormSummitLayout.PERCHES[i][0] + .5 - x, pz = StormSummitLayout.PERCHES[i][2] + .5 - z, length = Math.hypot(px, pz);
            double along = length < 1e-6 ? -1 : (px * dx + pz * dz) / length;
            if (along > most) { most = along; best = i; }
        }
        return best;
    }

    /**
     * How far along its line a flyby has flown, this many ticks after it leaves its spire: it
     * gathers speed over PASS_RAMP ticks, then holds PASS_SPEED.
     */
    public static double passDistance(double ticks) {
        double t = Math.max(0, ticks);
        return t <= PASS_RAMP ? PASS_SPEED * t * t / (2 * PASS_RAMP) : PASS_SPEED * (t - PASS_RAMP / 2.0);
    }

    /** The tick of a flyby on which it has flown this far along its line. */
    public static int passTick(double distance) {
        double ramp = PASS_SPEED * PASS_RAMP / 2.0, d = Math.max(0, distance);
        return (int) Math.ceil(d <= ramp ? Math.sqrt(2 * PASS_RAMP * d / PASS_SPEED) : d / PASS_SPEED + PASS_RAMP / 2.0);
    }
}
