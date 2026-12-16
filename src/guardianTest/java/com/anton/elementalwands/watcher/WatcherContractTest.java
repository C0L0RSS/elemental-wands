package com.anton.elementalwands.watcher;

import com.anton.elementalwands.watcher.WatcherRules.Kind;
import com.anton.elementalwands.watcher.WatcherRules.Moment;
import com.anton.elementalwands.watcher.WatcherRules.Spot;

/** Pure checks on the ink watchers' rules; run by the Gradle check task without launching Minecraft. */
public final class WatcherContractTest {
    public static void main(String[] args) {
        odds();
        blocks();
        forms();
        spots();
        timing();
        retreat();
        System.out.println("Ink watcher contract passed: odds by wins, what stops a roll, human forms, placement, retreat and loss of sight.");
    }

    /** Absent with no wins, an event every hour or so with all four, and never rarer as wins rise. */
    private static void odds() {
        for (int w = 1; w <= 4; w++)
            require(WatcherRules.chance(w) > WatcherRules.chance(w - 1), "The odds do not rise from " + (w - 1) + " wins to " + w);
        require(WatcherRules.chance(0) == 0 && !WatcherRules.wins(0, 0) && !WatcherRules.wins(-1, 0),
                "No natural watcher before the first trail boss, even with a perfect roll");
        require(WatcherRules.wins(1, 0) && WatcherRules.averageMinutes(1) >= 240,
                "The stranger should be possible but rare after the first win");
        double all = WatcherRules.averageMinutes(4);
        require(all >= 60 && all <= 75, "With all four wins a watcher comes every " + all + " minutes, not about once an hour");
        require(WatcherRules.chance(-3) == WatcherRules.chance(0) && WatcherRules.chance(9) == WatcherRules.chance(4), "Wins outside 0 to 4 are not clamped");
        for (int w = 0; w <= 4; w++) {
            int won = 0, rolls = 100_000;
            for (int i = 0; i < rolls; i++) if (WatcherRules.wins(w, (i + .5) / rolls)) won++;
            require(Math.abs(won / (double) rolls - WatcherRules.chance(w)) < 1e-4, "A roll does not win at the stated chance with " + w + " wins");
        }
        require(WatcherRules.REST >= 20 * 60 * 5, "The rest after a watcher is too short for it to stay an event");
    }

    /** A quiet moment lets one through; each thing that should stop it does, alone. */
    private static void blocks() {
        require(WatcherRules.blocked(Moment.quiet()) == null, "A quiet moment is blocked");
        Moment[] each = {
                new Moment(false, false, false, false, false, false, false, false, false),
                new Moment(true, true, false, false, false, false, false, false, false),
                new Moment(true, false, true, false, false, false, false, false, false),
                new Moment(true, false, false, true, false, false, false, false, false),
                new Moment(true, false, false, false, true, false, false, false, false),
                new Moment(true, false, false, false, false, true, false, false, false),
                new Moment(true, false, false, false, false, false, true, false, false),
                new Moment(true, false, false, false, false, false, false, true, false),
                new Moment(true, false, false, false, false, false, false, false, true)};
        String[] names = {"death", "spectating", "a boss realm", "a boss fight", "a cinematic", "combat", "a watcher already out", "sleep", "water"};
        for (int i = 0; i < each.length; i++) require(WatcherRules.blocked(each[i]) != null, names[i] + " does not stop a roll");
    }

    private static void forms() {
        require(Kind.values().length == 2, "Only the stranger and the viewer's double are valid watcher forms");
        require(Kind.SHAPE.id() == 2 && Kind.SELF.id() == 3, "The human forms changed their packet IDs");
        for (int id : new int[]{-1, 0, 1, 2, 4, 99})
            require(Kind.byId(id) == Kind.SHAPE, "Retired or unknown watcher ID " + id + " must show the stranger");
        require(Kind.byId(3) == Kind.SELF, "The double lost the viewer's skin");

        for (int wins = 0; wins <= 4; wins++) {
            int doubles = 0;
            for (int i = 0; i < 1000; i++) {
                Kind kind = WatcherRules.pick(wins, i / 1000.0);
                if (kind == Kind.SELF) doubles++;
                else require(kind == Kind.SHAPE, "Unexpected form at " + wins + " wins");
            }
            require(doubles == (wins == 4 ? 500 : 0), "Wrong number of doubles at " + wins + " wins");
        }
        require(WatcherRules.pick(4, Math.nextDown(.5)) == Kind.SHAPE && WatcherRules.pick(4, .5) == Kind.SELF,
                "The double should take the upper half of rolls after all four wins");
    }

    /** At a distance, to one side, on ground, in sight; higher ground and the edge of trees preferred. */
    private static void spots() {
        Spot good = new Spot(36, 75, 0, true, true, true, true, false);
        require(WatcherRules.rejected(good, false) == null && WatcherRules.score(good, false) > 0, "A plain spot to one side is refused");
        require(WatcherRules.score(new Spot(WatcherRules.NEAR - .5, 75, 0, true, true, true, true, false), false) < 0, "A spot too near is taken");
        require(WatcherRules.score(new Spot(WatcherRules.FAR + .5, 75, 0, true, true, true, true, false), false) < 0, "A spot too far is taken");
        require(WatcherRules.score(new Spot(36, 5, 0, true, true, true, true, false), false) < 0, "A spot right in front of the player's face is taken");
        require(WatcherRules.score(new Spot(36, 175, 0, true, true, true, true, false), false) < 0, "A spot squarely behind the player is taken");
        require(WatcherRules.score(new Spot(36, 75, 0, false, true, true, true, false), false) < 0, "A spot with no ground is taken");
        require(WatcherRules.score(new Spot(36, 75, 0, true, false, true, true, false), false) < 0, "A spot with no room is taken");
        require(WatcherRules.score(new Spot(36, 75, 0, true, true, false, true, false), false) < 0, "A spot out of sight is taken");
        require(WatcherRules.score(new Spot(36, 75, WatcherRules.LOWEST - 1, true, true, true, true, false), false) < 0, "A spot far below is taken");
        require(WatcherRules.score(new Spot(36, 75, WatcherRules.HIGHEST + 1, true, true, true, true, false), false) < 0, "A spot far above is taken");
        require(WatcherRules.score(new Spot(36, 75, 6, true, true, true, true, false), false) > WatcherRules.score(good, false), "A hilltop does not beat flat ground");
        require(WatcherRules.score(new Spot(36, 75, -6, true, true, true, true, false), false) < WatcherRules.score(good, false), "A hollow does not lose to flat ground");
        require(WatcherRules.score(new Spot(36, 75, 0, true, true, true, true, true), false) > WatcherRules.score(good, false), "A treeline does not beat open ground");
        require(WatcherRules.score(new Spot(36, 10, 0, true, true, true, true, false), true) > 0, "The review command's ahead spot is refused");
        require(WatcherRules.score(new Spot(36, 75, 0, true, true, true, true, false), true) < 0, "The review command's ahead spot is off to one side");
        require(WatcherRules.APPROACH < WatcherRules.NEAR, "It would disappear on the spot it was placed");
    }

    private static void timing() {
        for (double r : new double[]{0, .25, .5, .999999, 1, -1, 2}) {
            int linger = WatcherRules.linger(r);
            require(linger >= WatcherRules.LINGER_MIN && linger <= WatcherRules.LINGER_MAX, "Linger " + linger + " is out of range for roll " + r);
            require(WatcherRules.outFor(linger) > linger, "The server can send a second watcher before this one expires");
        }
        var sight = WatcherRules.observe(WatcherRules.Sight.UNSEEN, false);
        require(sight == WatcherRules.Sight.UNSEEN, "Watcher lost before it ever entered the view");
        sight = WatcherRules.observe(sight, true);
        require(sight == WatcherRules.Sight.VISIBLE && WatcherRules.observe(sight, true) == sight, "Watcher vanished in plain sight");
        sight = WatcherRules.observe(sight, false);
        require(sight == WatcherRules.Sight.GONE, "Lost sight but left a visible remnant");
        require(WatcherRules.observe(sight, true) == sight, "Watcher reappeared after turning back");
    }

    private static void retreat() {
        require(WatcherRules.APPROACH < WatcherRules.BACK_OFF && WatcherRules.BACK_OFF < WatcherRules.NEAR,
                "A close approach must leave room to flee before disappearing");
        require(!WatcherRules.retreat(WatcherRules.STARE - 1, WatcherRules.STARE, 32, 32), "Fled before a full stare");
        require(WatcherRules.retreat(WatcherRules.STARE, WatcherRules.STARE, 32, 32), "A sustained stare held the figure still");
        require(!WatcherRules.retreat(0, WatcherRules.WATCHED - 1, 32, 32), "A short glance sent it away");
        require(WatcherRules.retreat(0, WatcherRules.WATCHED, 32, 32), "Looking slightly aside pinned it indefinitely");
        require(WatcherRules.retreat(0, 12, 32, 32 - WatcherRules.CLOSING), "Running toward it did not trigger a retreat");
        require(WatcherRules.retreat(0, 1, WatcherRules.BACK_OFF, WatcherRules.BACK_OFF), "It waited for a stare at close range");
        require(!WatcherRules.retreat(0, 12, 32, 40), "Backing away triggered a chase");
    }

    private static void require(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }
}
