package com.anton.elementalwands.entity.cinder;

import static com.anton.elementalwands.entity.cinder.TitheRules.*;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Map;

/** The Tithe Collector's pure rules and installed clips; run by the Gradle check task without launching Minecraft. */
public final class TitheCollectorContractTest {
    private static int checked;

    public static void main(String[] args) throws Exception {
        clips();
        asking();
        slam();
        damage();
        spawning();
        System.out.println("Tithe Collector contract: " + checked + " checks passed");
    }

    /** The installed animation file holds every clip the entity plays, at the lengths the server counts with. */
    private static void clips() throws Exception {
        JsonObject animations;
        try (var in = TitheCollectorContractTest.class.getResourceAsStream("/assets/elementalwands/geckolib/animations/tithe_collector.animation.json")) {
            require(in != null, "the Tithe Collector's animation file is installed");
            animations = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject().getAsJsonObject("animations");
        }
        Map<String, Integer> ticks = Map.of("idle", TitheCollectorClips.IDLE, "walk", TitheCollectorClips.WALK, "demand", TitheCollectorClips.DEMAND,
                "impatient", TitheCollectorClips.IMPATIENT, "accept", TitheCollectorClips.ACCEPT, "attack", TitheCollectorClips.ATTACK,
                "hurt", TitheCollectorClips.HURT, "death", TitheCollectorClips.DEATH);
        for (var clip : ticks.entrySet()) {
            JsonObject c = animations.getAsJsonObject("animation.tithe_collector." + clip.getKey());
            require(c != null, "clip " + clip.getKey() + " is installed");
            require(Math.round(c.get("animation_length").getAsDouble() * 20) == clip.getValue(), "clip " + clip.getKey() + " is " + clip.getValue() + " ticks long");
        }
        require(animations.getAsJsonObject("animation.tithe_collector.death").get("loop").getAsString().equals("hold_on_last_frame"), "the corpse holds its last pose");
        require(animations.getAsJsonObject("animation.tithe_collector.hurt").getAsJsonObject("bones").keySet().equals(java.util.Set.of("flinch")),
                "the hurt clip moves only its own bone, so it can play over any other clip");
        require(TitheCollectorClips.ACCEPT_DROP > 0 && TitheCollectorClips.ACCEPT_DROP < TitheCollectorClips.ACCEPT, "the ingot drops into the coffer during the accept clip");
        require(TitheCollectorClips.STRIDE > .5 && TitheCollectorClips.STRIDE < 3, "the walk's stride is a walking pace: " + TitheCollectorClips.STRIDE);
    }

    private static void asking() {
        require(ASK_DISTANCE < NOTICE && NOTICE < LET_GO, "it asks from close by, notices from further, and lets go further still");
        require(mood(0) == Mood.ASKING && mood(IMPATIENT - 1) == Mood.ASKING && mood(IMPATIENT) == Mood.IMPATIENT
                && mood(PATIENCE - 1) == Mood.IMPATIENT && mood(PATIENCE) == Mood.REFUSED, "asking, then impatience, then refusal");
        // Long enough to open an inventory and find an ingot, short enough that ignoring it is a choice.
        require(PATIENCE >= 160 && PATIENCE <= 300, "patience is 8 to 15 seconds: " + PATIENCE);
        require(PATIENCE - IMPATIENT >= 60, "impatience shows for at least three seconds before the fight");
        int asked = 0;
        for (int i = 0; i < 1000; i++) asked = advance(asked, true);
        require(asked == 0, "patience holds while the player has gold in hand");
        for (int tick = 0; tick < PATIENCE; tick++) {
            require(!rattles(tick, advance(tick, true)), "holding gold repeats a clink at " + tick);
            require(rattles(tick, advance(tick, false)) == ((tick + 1) % RATTLE == 0 && tick + 1 < PATIENCE),
                    "one clink per interval until refusal");
        }
        for (int i = 0; i < PATIENCE; i++) asked = advance(asked, false);
        require(mood(asked) == Mood.REFUSED, "without gold in hand, patience runs out");
        require(offering(ASK_DISTANCE * ASK_DISTANCE, true), "within reach, it starts asking");
        require(!offering(1, false) && !offering(ASK_DISTANCE * ASK_DISTANCE + .01, true),
                "hiding behind cover or standing out of reach is never a refusal");
        require(OUT_OF_REACH < PATIENCE && ASK_AGAIN > OUT_OF_REACH, "a player can walk away and lose it");
        require(canTake(true, false, false, false), "an unpaid collector takes payment");
        require(!canTake(false, false, false, false) && !canTake(true, true, false, false), "a dead or already paid collector takes nothing");
        require(!canTake(true, false, true, false) && !canTake(true, false, false, true), "nothing is taken mid-slam or while it takes another payment");
        require(LEAVE_AT_LEAST < LEAVE && GONE >= NOTICE, "a paid collector walks a while before crumbling, out of easy sight");
    }

    private static void slam() {
        // A real windup on the body: at least 1.25 s of whirling before the coffer lands.
        require(windup() >= 25, "the windup is readable: " + windup() + " ticks");
        // The aim locks while there is still time to step aside (about half a second), not so early that standing still is safe.
        require(lockedTicks() >= 8 && lockedTicks() <= 14, "the aim locks 0.4 to 0.7 s before the hit: " + lockedTicks());
        require(BUSY - HIT >= 15 && REST >= 10, "after the slam it is open for at least a second");
        require(TitheCollectorClips.COFFER_FLOOR > -.1 && TitheCollectorClips.COFFER_FLOOR < .1, "the coffer meets the ground on the hit: " + TitheCollectorClips.COFFER_FLOOR);
        // It aims so the coffer, which hangs from its right hand, lands on the line to its target.
        double forward = slamReach(), side = 0;
        double aim = Math.toRadians(-slamAim());
        require(Math.abs(Math.sin(aim) * forward - TitheCollectorClips.COFFER[0]) < 1e-6, "the aim offset turns the coffer onto the target's line");
        require(forward > 1.2 && forward < 2.6, "the coffer lands in front of it: " + forward);
        double half = .35, player = .3;
        // A player standing anywhere from touching it to where it starts the slam is struck if they stay put...
        for (double gap = 0; gap <= START_GAP + 1e-9; gap += .1) {
            double centre = half + gap + player;
            require(reach(centre - forward, -side, player) <= SLAM_RADIUS, "a player " + gap + " blocks away who stays put is hit");
            // ...and escapes by stepping two blocks aside after the aim locks, or by backing out of reach during the whirl:
            // at walking pace (4.3 blocks/s) the windup leaves at least twice the time that takes.
            double back = forward + SLAM_RADIUS + player - centre + .01;
            require(reach(centre + back - forward, -side, player) > SLAM_RADIUS && back / 4.3 <= windup() / 20.0 / 2,
                    "backing out of reach from " + gap + " blocks (" + back + " blocks) fits easily in the windup");
            require(reach(centre - forward, 2 - side, player) > SLAM_RADIUS && reach(centre - forward, -2 - side, player) > SLAM_RADIUS,
                    "a two-block sidestep from " + gap + " blocks escapes");
        }
        // Sidestepping two blocks in the locked time is possible on foot (walking is 4.3 blocks/s).
        require(2.0 / (lockedTicks() / 20.0) <= 4.4, "two blocks aside fit in the locked time at walking pace");
    }

    /** Distance from a point to a player's body (square, `half` wide each way) whose centre is offset by (along, across). */
    private static double reach(double along, double across, double half) {
        double x = Math.max(0, Math.abs(along) - half), z = Math.max(0, Math.abs(across) - half);
        return Math.hypot(x, z);
    }

    private static void damage() {
        float normal = scaled(DAMAGE, 2);
        float iron = afterArmor(normal, IRON_ARMOR, IRON_TOUGHNESS), diamond = afterArmor(normal, DIAMOND_ARMOR, DIAMOND_TOUGHNESS);
        // Spot-check against the vanilla formula for the raw hit through diamond.
        require(Math.abs(diamond - 11.5f * (1 - 17.125f / 25)) < 1e-4, "the armour formula is vanilla's");
        require(iron >= 7 && iron <= 11, "through iron it costs 3.5 to 5.5 hearts: " + iron);
        require(diamond >= 3.5 && diamond <= 6, "through diamond it costs 1.75 to 3 hearts: " + diamond);
        require(iron > diamond * 1.5, "armour between iron and diamond matters");
        // A hit that matters, not chip damage, and never a one-shot from full health even on Hard without armour.
        require(diamond > 3, "the slam is no chip hit even through diamond");
        require(scaled(DAMAGE, 3) + BURN < 20, "an unarmoured player at full health can survive a Hard hit including the burn");
        require(scaled(DAMAGE, 1) < normal, "Easy softens it");
        require(BURN > 0 && BURN <= 4, "the burn is brief");
    }

    private static void spawning() {
        require(CRIMSON_WEIGHT > 0 && CRIMSON_WEIGHT < NETHER_WEIGHT && NETHER_WEIGHT <= 4 && NETHER_GROUP_MAX <= 2,
                "rare in the Nether, rarer among the crimson trees");
        require(GATE.equals("pyre_gate") && GATE_RADIUS >= 32 && GATE_CAP >= 2 && GATE_CAP <= 4, "common round the Burned Gate, but never a crowd");
    }

    private static void require(boolean ok, String what) {
        if (!ok) throw new AssertionError("Tithe Collector contract: " + what);
        checked++;
    }
}
