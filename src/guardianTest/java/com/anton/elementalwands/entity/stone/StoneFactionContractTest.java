package com.anton.elementalwands.entity.stone;

import static com.anton.elementalwands.entity.stone.StoneFactionRules.*;

import com.anton.elementalwands.entity.stone.StoneFactionRules.Waker;

/** The Stone faction's pure rules; run by the Gradle check task without launching Minecraft. */
public final class StoneFactionContractTest {
    private static int checked;

    public static void main(String[] args) {
        expect(mayApproach(0, 144, 0) && mayApproach(144, 0, 79), "greet visitors inside the home range");
        expect(!mayApproach(0, 145, 0) && !mayApproach(145, 0, 0), "neither end of the path can follow a departing visitor");
        expect(!mayApproach(1, 1, 80), "give up after four seconds");
        expect(VISIT_RESET_RADIUS > HOME_RADIUS && EMPTY_TICKS >= 100, "leave the grounds before another hello");
        expect(StoneFactionClips.BELLBACK_RING_HIT < StoneFactionClips.BELLBACK_RING, "chime inside the clip");

        // What wakes: every waker wakes a still statue, none wakes an awake one or one at peace.
        for (Waker w : Waker.values()) {
            expect(wakes(true, false, w), "a statue wakes to " + w);
            expect(!wakes(false, false, w), "an awake congregant is not woken again by " + w);
            expect(!wakes(true, true, w), "a released statue stays at peace through " + w);
        }
        expect(inEarshot(Waker.RING, 15.9, 0, 0) && !inEarshot(Waker.RING, 16.1, 0, 0), "a ring reaches 16 blocks");
        expect(inEarshot(Waker.RING, 10, 10, 0) == false, "earshot has a vertical limit");
        expect(inEarshot(Waker.RING, 11, -WAKE_HEIGHT, 11), "earshot is round, within the vertical limit");
        expect(inEarshot(Waker.PLACED_BELL, 12, 0, 0) && !inEarshot(Waker.PLACED_BELL, 12.1, 0, 0),
                "a placed bell reaches twelve blocks");

        // The parishioner's blow.
        expect(inBlow(0, 0, 1.5, 1), "a blow lands straight ahead (yaw 0 faces +Z)");
        expect(!inBlow(0, 0, -1.5, 1), "a blow misses behind");
        expect(!inBlow(0, 0, 3, CONGREGANT_REACH + .1), "a blow misses out of reach");
        expect(inBlow(90, -1.5, 0, 1) && !inBlow(90, 1.5, 0, 1), "yaw 90 faces -X");
        expect(CONGREGANT_BEGIN < CONGREGANT_REACH, "it starts its blow closer than the blow reaches");
        expect(StoneFactionClips.CONGREGANT_ATTACK_HIT >= 15, "its blow has a real windup");

        // Quiet round a restored church.
        expect(released(0) && released(QUIET_RADIUS), "within the quiet radius a mob is released");
        expect(!released(QUIET_RADIUS + .5) && !released(-1), "outside it, it is not");
        expect(QUIET_RADIUS >= GROUND_RADIUS, "the quiet covers all of a church's ground");

        System.out.println("Stone faction contract: " + checked + " checks passed");
    }

    private static void expect(boolean ok, String what) {
        checked++;
        if (!ok) throw new AssertionError("Stone faction contract failed: " + what);
    }
}
