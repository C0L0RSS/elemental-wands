package com.anton.elementalwands.entity.roc;

import static com.anton.elementalwands.entity.roc.StormRocRules.*;

import com.anton.elementalwands.entity.roc.StormRocBrain.Candidate;
import com.anton.elementalwands.entity.roc.StormRocBrain.Reaches;
import com.anton.elementalwands.entity.roc.StormRocBrain.Read;
import com.anton.elementalwands.entity.roc.StormRocBrain.SkyMove;
import com.anton.elementalwands.summit.StormSummit;
import com.anton.elementalwands.summit.StormSummitLayout;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Difficulty;

/**
 * Pure checks on what the Storm Roc decides and on whether a Minecraft player can answer it; run
 * by the Gradle check task without launching Minecraft. A retimed clip or a retuned radius that
 * breaks a dodge fails here, not in a playtest.
 */
public final class StormRocBrainContractTest {
    /** Blocks a tick: a walk or strafe while watching it, and a sprint, which faces away from it. */
    private static final double WALK = 4.317 / 20, SPRINT = 5.612 / 20;
    /** Ticks before a player acts on a warning. */
    private static final int REACT = 6;
    private static final double BODY = .3;

    public static void main(String[] args) {
        reaches();
        answers();
        reads();
        repeats();
        strings();
        targeting();
        sky();
        spireCalls();
        flights();
        dodges();
        System.out.println("Storm Roc brain contract passed");
    }

    private static void reaches() {
        require(Reaches.SWING.min() < Reaches.SWING.max() && Reaches.BITE.min() < Reaches.BITE.max(), "A head attack has no reach");
        require(Reaches.BITE.max() > Reaches.SWING.max(), "The bite's leap does not outreach the sweep");
        require(Reaches.SCREAM_START < Reaches.BITE.max(), "Nothing covers the ground between the bite and the scream");
        require(Reaches.SWING.min() < WING_REACH - 2, "Under its chest neither the sweep nor the Thunderclap reaches");
    }

    /** Every place to stand has an answer, and its bill never reaches further round than its body can turn. */
    private static void answers() {
        for (double d = 0; d <= 70; d += .5) {
            for (double b = 0; b <= 180; b += 5) {
                var w = StormRocBrain.weights(new Read(d, b), null, null);
                for (Action a : w.keySet())
                    require(b <= StormRocBrain.turnBudget(a), a + " offered " + b + " degrees off its facing, further than it can turn by its lock");
                if (b <= 40) require(!w.isEmpty(), "Nothing answers a player " + d + " blocks ahead");
                if (d < WING_REACH - 2) require(w.containsKey(Action.WING), "The Thunderclap does not answer a player " + d + " blocks away at " + b + " degrees");
                if (d >= CHARGE_MIN) require(w.containsKey(Action.STAMPEDE), "The Thunder Charge is not offered at " + d + " blocks");
                if (b > 125) for (Action a : w.keySet()) require(a == Action.WING || a == Action.STAMPEDE, a + " reaches a player behind it");
            }
        }
        // Behind it and out of the Thunderclap's reach with the charge spent: nothing reaches, and it turns.
        var none = StormRocBrain.weights(new Read(30, 170, false, false, false, false, false, false, false, false, 0), null, null);
        require(none.isEmpty() && StormRocBrain.pick(none, () -> .5) == null, "It attacks a player it cannot reach");
        require(StormRocBrain.turnBudget(Action.SCREAM) < FRONT, "The scream follows a player who has got beside it");
    }

    private static Read read(double d, double b, String flag) {
        return new Read(d, b, false, flag.equals("healing"), flag.equals("airborne"), flag.equals("still"), flag.equals("keptAway"),
                flag.equals("dashed"), flag.equals("flanked"), true, flag.equals("camped") ? ACTIONS_BEFORE_POUNCE : 0);
    }

    private static Action top(Map<Action, Double> w) {
        return w.entrySet().stream().max(Map.Entry.comparingByValue()).orElseThrow().getKey();
    }

    private static double share(Map<Action, Double> w, Action... actions) {
        double total = w.values().stream().mapToDouble(Double::doubleValue).sum(), part = 0;
        for (Action a : actions) part += w.getOrDefault(a, 0.0);
        return part / total;
    }

    /** What the target is doing tilts the choice toward the attack that answers it. */
    private static void reads() {
        var eating = StormRocBrain.weights(read(13, 10, "healing"), null, null);
        require(share(eating, Action.SCREAM, Action.SWING_RIGHT) > .6, "Eating in front of it does not draw its fast hits");
        require(top(StormRocBrain.weights(read(32, 10, "still"), null, null)) == Action.SCREAM, "Standing still at range does not draw the scream");
        require(top(StormRocBrain.weights(read(32, 10, "keptAway"), null, null)) == Action.STAMPEDE, "Keeping away does not draw the Thunder Charge");
        require(top(StormRocBrain.weights(read(14, 10, "airborne"), null, null)) == Action.BITE, "A player in the air does not draw the bite");
        require(StormRocBrain.weights(read(40, 10, "flanked"), null, null).getOrDefault(Action.WING, 0.0) >= 5, "A second player beside it is ignored");
        require(top(StormRocBrain.weights(read(12, 10, "camped"), null, null)) == Action.POUNCE, "It never moves from one spot");
        require(top(StormRocBrain.weights(read(8, 150, ""), null, null)) == Action.WING, "Behind it and close is not answered by the Thunderclap");
        // What cuts its rest short.
        require(StormRocBrain.punishes(read(13, 10, "healing")) && StormRocBrain.punishes(read(8, 150, "healing")), "Eating is not punished at once");
        require(StormRocBrain.punishes(read(20, 10, "still")), "Standing still in its line is not punished");
        require(!StormRocBrain.punishes(read(5, 10, "still")), "Standing still under its bill, the melee opening, is punished");
        require(!StormRocBrain.punishes(read(20, 150, "still")) && !StormRocBrain.punishes(read(20, 10, "")), "It cuts its rest short for nothing");
        require(StormRocBrain.punishes(read(20, 10, "dashed")), "A spent dash is not punished");
    }

    private static void repeats() {
        Read front = new Read(13, 10);
        require(!StormRocBrain.weights(front, Action.BITE, Action.BITE).containsKey(Action.BITE), "The same attack three times running");
        var swept = StormRocBrain.weights(front, Action.SWING_LEFT, Action.SWING_RIGHT);
        require(!swept.containsKey(Action.SWING_LEFT) && !swept.containsKey(Action.SWING_RIGHT), "Three sweeps running");
        require(StormRocBrain.weights(front, Action.BITE, null).get(Action.BITE) < StormRocBrain.weights(front, null, null).get(Action.BITE), "A repeat is as likely as a fresh attack");
        // Chance picks across the whole map, and nothing with no weight.
        var w = StormRocBrain.weights(front, null, null);
        List<Action> seen = new ArrayList<>();
        for (double roll = 0; roll < 1; roll += .01) {
            Action a = StormRocBrain.pick(w, constant(roll));
            if (!seen.contains(a)) seen.add(a);
        }
        require(seen.size() == w.size(), "Some attack in front of it can never be picked");
    }

    private static java.util.function.DoubleSupplier constant(double value) { return () -> value; }

    private static void strings() {
        for (Difficulty difficulty : Difficulty.values()) {
            for (Action a : Action.values()) {
                double one = StormRocBrain.chainChance(false, a, difficulty), two = StormRocBrain.chainChance(true, a, difficulty);
                require(one >= 0 && two <= 1 && two >= one, "Phase two strings less than phase one after " + a);
                if (a == Action.STAMPEDE) require(two == 0, "It strings out of the Thunder Charge's skid, its opening");
            }
            require(StormRocBrain.rest(1, difficulty) > StormRocBrain.rest(2, difficulty) && StormRocBrain.rest(2, difficulty) >= StormRocBrain.rest(4, difficulty), "Its rest does not shrink with the party");
            require(StormRocBrain.rest(9, difficulty) >= 6, "A large party leaves no rest at all");
        }
        require(StormRocBrain.rest(1, Difficulty.NORMAL) == REST && REST <= 25, "The solo opening is not the agreed 1.25 seconds");
        require(StormRocBrain.chainLimit(true) > StormRocBrain.chainLimit(false), "Phase two's strings are no longer than phase one's");
    }

    private static void targeting() {
        UUID a = new UUID(0, 1), b = new UUID(0, 2);
        Map<UUID, Long> attacked = new HashMap<>();
        attacked.put(a, 1000L);
        attacked.put(b, 1000L - NEGLECT);
        var loud = new Candidate(a, 10, 500, false, false);
        var quiet = new Candidate(b, 40, 0, false, false);
        require(StormRocBrain.focus(List.of(loud, quiet), attacked, 1000, null) == quiet, "A player is left alone longer than NEGLECT");
        attacked.put(b, 990L);
        require(StormRocBrain.focus(List.of(loud, quiet), attacked, 1000, null) == loud, "The main damage dealer does not draw its attacks");
        require(StormRocBrain.focus(List.of(loud, quiet), attacked, 1000, a) == quiet, "A string never switches target");
        require(StormRocBrain.focus(List.of(loud), attacked, 1000, a) == loud, "Solo, a string has nobody to attack");
        var eater = new Candidate(b, 40, 0, false, true);
        require(StormRocBrain.focus(List.of(new Candidate(a, 10, 20, false, false), eater), attacked, 1000, null) == eater, "Eating does not draw its eye in a party");
        // A player it has never attacked is still reached: their clock starts when it first weighs them.
        Map<UUID, Long> fresh = new HashMap<>();
        require(StormRocBrain.focus(List.of(loud, quiet), fresh, 1000, null) == loud, "The main damage dealer does not draw its first attack");
        fresh.put(a, 1000L + NEGLECT - 1);
        require(StormRocBrain.focus(List.of(loud, quiet), fresh, 1000 + NEGLECT, null) == quiet, "A player it has never attacked is left alone longer than NEGLECT");
        // Equal threat rotates: whoever was attacked longer ago comes first.
        attacked.put(a, 900L);
        attacked.put(b, 950L);
        require(StormRocBrain.focus(List.of(new Candidate(a, 10, 0, false, false), new Candidate(b, 10, 0, false, false)), attacked, 1000, null).id().equals(a), "Equal players are not attacked in turn");
    }

    /** What it does from the air between brawls. */
    /** Check the whole floor, including the farthest rim, not just the scripted camera. */
    private static void spireCalls() {
        double range = 16 * SPIRE_CALL_VOLUME;
        double rim = java.util.Arrays.stream(StormSummitLayout.RIM).max().orElseThrow();
        for (int[] perch : StormSummitLayout.PERCHES) {
            double radius = Math.hypot(perch[0], perch[2]);
            double far = Math.hypot(radius + rim, perch[1] - 1);
            require(1 - far / range >= 1.0 / 3, "Spire warning too faint at the far rim");
            require(range + radius + rim < StormSummit.SLOT_SPACING, "Spire warning audible in a different fight");
        }
    }

    private static void sky() {
        for (Difficulty difficulty : Difficulty.values()) {
            require(StormRocBrain.skyMoves(0, false, difficulty) == 0, "The fight opens with something other than its dive");
            for (int stretch = 1; stretch < 8; stretch++) {
                require(StormRocBrain.skyMoves(stretch, false, difficulty) == 1, "Phase one makes other than one attack from the air a stretch");
                int two = StormRocBrain.skyMoves(stretch, true, difficulty);
                require(two >= 1 && two <= 2 && (two == 2) == (difficulty != Difficulty.EASY), "Phase two's sky stretch is not two attacks, or one on Easy");
            }
        }
        var first = StormRocBrain.skyWeights(null, null, false, true, false);
        require(first.size() == 1 && first.containsKey(SkyMove.FLYBY), "The fight's first attack from the air is not the flyby");
        for (SkyMove last : SkyMove.values()) for (SkyMove before : SkyMove.values()) for (boolean two : new boolean[] {false, true})
            for (boolean chained : new boolean[] {false, true}) for (boolean closing : new boolean[] {false, true}) {
                var w = StormRocBrain.skyWeights(last, before, chained, closing, two);
                require(!w.isEmpty(), "After " + before + " and " + last + " it has nothing to do in the air");
                require(closing || !w.containsKey(SkyMove.GALE), "The gale, which leaves it hovering, is offered before a stretch's last attack");
                boolean crossing = two && chained && last == SkyMove.FLYBY;
                require(w.containsKey(last) == crossing, "It repeats " + last + " from the air, or phase two's second flyby never crosses its first");
                if (before != last && w.containsKey(before))
                    for (SkyMove fresh : w.keySet()) if (fresh != before && fresh != last && fresh != SkyMove.GALE)
                        require(w.get(before) < w.get(fresh), "The attack before last is as likely as one it has not made lately");
            }
        // Chance reaches every attack it offers, so all four come round.
        var open = StormRocBrain.skyWeights(SkyMove.FLYBY, null, false, true, false);
        List<SkyMove> seen = new ArrayList<>();
        for (double roll = 0; roll < 1; roll += .01) {
            SkyMove m = StormRocBrain.pick(open, constant(roll));
            if (!seen.contains(m)) seen.add(m);
        }
        require(seen.size() == 3 && !seen.contains(SkyMove.FLYBY), "After a flyby the swoop, the gale and the volley are not all possible");
        // Its volley circles two spires round, toward its challengers, and wraps.
        require(StormRocBrain.round(0, true) == 2 && StormRocBrain.round(0, false) == 4 && StormRocBrain.round(5, true) == 1, "Its volley does not circle two spires round");
    }

    private static void flights() {
        // From the north spire, due south through the centre, the pass ends on the south spire.
        require(StormRocBrain.across(0, 0, 0, 0, 1) == 3, "A pass south from the north spire does not end on the south spire");
        for (int perch = 0; perch < 6; perch++) require(StormRocBrain.across(perch, 0, 0, 1, 0) != perch, "A pass ends on the spire it left");
        double last = -1;
        for (int t = 0; t <= 200; t++) {
            double s = StormRocBrain.passDistance(t);
            require(s > last, "A pass does not always fly forward");
            require(Math.abs(StormRocBrain.passTick(s) - t) <= 1, "passTick does not invert passDistance at tick " + t);
            last = s;
        }
        require(Math.abs(StormRocBrain.passDistance(100) - StormRocBrain.passDistance(99) - PASS_SPEED) < 1e-9, "A pass does not hold PASS_SPEED");
        // Leads follow steady running and are capped.
        Vec3d led = StormRocBrain.lead(Vec3d.ZERO, new Vec3d(SPRINT, 5, 0), 20);
        require(Math.abs(led.x - SPRINT * 20) < 1e-9 && led.y == 0, "A lead is not where a sprinter will be");
        require(StormRocBrain.lead(Vec3d.ZERO, new Vec3d(3, 0, 0), 20).length() <= LEAD_CAP + 1e-9, "A lead is not capped");
    }

    /**
     * Whether a Minecraft player can answer each attack. Players have no roll and no i-frames:
     * they walk at 4.3 blocks a second watching it, sprint at 5.6 facing away, and take about a
     * third of a second to act on a warning.
     */
    private static void dodges() {
        // Led hits: a straight line is hit, turning back after the lock dodges, merely stopping does not.
        led("Storm Scream", Action.SCREAM.impact - Action.SCREAM.lock, SCREAM_HALF_WIDTH);
        led("Thunder Bite", Action.BITE.impact - Action.BITE.lock, BITE_RADIUS);
        led("Thunder Bite's leap", BITE_LEAP_IMPACT - BITE_LEAP_LOCK, BITE_RADIUS);
        led("Raptor Strike", Action.POUNCE.impact - Action.POUNCE.lock, POUNCE_RADIUS);
        require(Action.POUNCE.lock == POUNCE_LAUNCH, "The Raptor Strike's aim does not lock as it launches");
        require(BITE_DECIDE <= Action.BITE.lock && BITE_LEAP_LOCK < BITE_LEAP, "The bite locks before it has chosen its leap, or after it has jumped");

        // Areas: from the middle a sprint gets out and a walk does not.
        require(SPRINT * (DIVE_TICKS - REACT - 8) >= DIVE_RADIUS + BODY, "A sprint from the middle of the dive has under 0.4 s to spare");
        require(WALK * (DIVE_TICKS - REACT) < DIVE_RADIUS + BODY, "A walk gets out of the dive from its middle");
        require(SPRINT * (FIRST_SMASH_WARNING - REACT) >= SMASH_RADIUS + BODY, "A sprint does not escape the chain smash's first circle");
        require(SPRINT * (SMASH_PAUSE + SMASH_WARNING - 1 - REACT) >= SMASH_RADIUS + BODY, "A sprint does not escape a chain smash hop");
        // The flyby: a walk leaves the line from its middle before the first bolt.
        require(WALK * (LANE_WARNING - REACT) >= LANE_RADIUS + BODY, "A walk does not leave the flyby's line");
        require(LANE_SPACING < 2 * LANE_RADIUS, "The flyby's line has gaps");
        require(PASS_FRONT > LANE_RADIUS, "The flyby's lightning falls behind its bill");
        // The talon swoop: its aim runs ahead of a runner and locks SWOOP_STRIKE out. Running on is
        // hit; a step aside, even at a walk from a stand, clears its talons.
        require(SPRINT * SWOOP_STRIKE <= LEAD_CAP, "The lead cap lets a sprinter outrun the swoop's aim");
        require(WALK * (SWOOP_STRIKE - REACT) >= SWOOP_RADIUS + BODY, "A step aside does not clear the swoop's talons");
        require(SWOOP_STRIKE >= 14 && SWOOP_STRIKE <= 24 && SWOOP_STRIKE < SWOOP_TICKS, "The swoop locks outside 0.7-1.2 s before its talons strike");
        require(SWOOP_RAKE > SWOOP_RADIUS, "Running on along the swoop's line outruns its rake");
        // The feather volley: there is room to stand between two feathers, and from the middle of
        // the fan a walk reaches it even with the Roc right overhead in phase two.
        require(FEATHER_LANE >= 2 * (FEATHER_RADIUS + BODY) + .8, "There is no room to stand between two feathers");
        require(WALK * (VOLLEY_HEIGHT / FEATHER_SPEED_TWO - REACT) >= FEATHER_RADIUS + BODY, "A walk does not step out from under a feather thrown from overhead");
        require(FEATHER_DAMAGE < LANE_DAMAGE && FEATHERS % 2 == 1 && FEATHERS_TWO % 2 == 1, "A feather hits like a bolt, or a fan has no middle feather to aim");
        for (int fan : VOLLEY_FANS) require(fan < VOLLEY_ARC, "A fan is thrown after its volley's arc has ended");
        // The wing gale: one gust a beat, sneaking braces against it, and it never out-shoves a landing.
        require(GALE_GUST < GALE_BEAT && GALE_BEATS_TWO >= GALE_BEATS, "The gale's gust falls outside its beat");
        require(GALE_BRACE < 1 && GALE_AIRBORNE > 1 && GALE_PUSH * GALE_AIRBORNE < DIVE_BLAST_PUSH, "Sneaking does not brace against the gale, or a gust throws harder than the dive's blast");
        // Landings: the blast reaches past what is hurt, so most of what it throws it does not harm.
        require(DIVE_BLAST >= 2 * DIVE_RADIUS && SMASH_BLAST >= 2 * SMASH_RADIUS && WING_REACH >= 2 * WING_CRUSH && POUNCE_BLAST >= 2 * POUNCE_RADIUS,
                "A landing's blast does not reach well past what it crushes");
        // Its body: slow enough that getting beside it means something, fast enough to come round in a rest.
        require(TURN_RATE * 20 <= 100, "Its body turns like a small mob's");
        require(TURN_RATE * (REST + Action.BITE.lock) >= 180, "A player behind it is safe from its bill for more than one rest");
    }

    private static void led(String name, int window, double size) {
        require(SPRINT * window <= LEAD_CAP, name + ": the lead cap lets a sprinter outrun its aim");
        require(2 * SPRINT * (window - REACT) > size + BODY, name + ": turning back after the lock does not dodge it at a sprint");
        require(WALK * (window - REACT) < size + BODY, name + ": a walker who merely stops after the lock dodges it");
        require(window >= 14 && window <= 24, name + ": its aim locks " + window + " ticks before the hit, outside 0.7-1.2 s");
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
