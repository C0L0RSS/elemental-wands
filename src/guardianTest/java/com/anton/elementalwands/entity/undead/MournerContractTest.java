package com.anton.elementalwands.entity.undead;

import com.anton.elementalwands.client.renderer.MournerPoseTest;
import com.anton.elementalwands.world.FactionGroundRules;

/**
 * The Mourner's sight, howl and horde rules, and how a faction ground decides a top-up; run by the Gradle check
 * task without launching Minecraft.
 */
public final class MournerContractTest {
    private static int checked;

    public static void main(String[] args) {
        MournerPoseTest.run();
        sight();
        howl();
        horde();
        grounds();
        System.out.println("Mourner contract passed: " + checked + " checks of sight, howl, horde and faction grounds");
    }

    /** Facing south (yaw 0 looks along +Z): a cone of 60 degrees either side, 12 blocks out, blind behind. */
    private static void sight() {
        expect(MournerRules.inView(0, 0, 8, 0), "a player straight ahead is seen");
        expect(MournerRules.inView(0, 0, 12, 0), "a player at the edge of the range is seen");
        expect(!MournerRules.inView(0, 0, 12.5, 0), "a player beyond the range is not seen");
        expect(!MournerRules.inView(0, 7, 4, 0), "a player far above is not seen");
        expect(!MournerRules.inView(0, -7, 4, 0), "a player far below is not seen");
        expect(!MournerRules.inView(0, 0, -3, 0), "a player directly behind is not seen");
        expect(!MournerRules.inView(-3, 0, -1, 0), "a player behind the shoulder is not seen");
        expect(!MournerRules.inView(5, 0, 0, 0), "a player at its side is not seen");
        double in = Math.toRadians(MournerRules.NOTICE_HALF_ANGLE - 2), out = Math.toRadians(MournerRules.NOTICE_HALF_ANGLE + 2);
        expect(MournerRules.inView(Math.sin(in) * 6, 0, Math.cos(in) * 6, 0), "just inside the cone is seen");
        expect(!MournerRules.inView(Math.sin(out) * 6, 0, Math.cos(out) * 6, 0), "just outside the cone is not seen");
        // Yaw follows Minecraft: 90 faces -X, 180 faces -Z.
        expect(MournerRules.inView(-6, 0, 0, 90) && !MournerRules.inView(6, 0, 0, 90), "yaw 90 looks toward -X");
        expect(MournerRules.inView(0, 0, -6, 180) && !MournerRules.inView(0, 0, 6, 180), "yaw 180 looks toward -Z");
        expect(MournerRules.inView(0, 0, 0, 0), "a player inside it is seen");
    }

    private static void howl() {
        // About two seconds of windup, inside a howl clip that rises from the notice.
        expect(MournerRules.WINDUP_TICKS >= 36 && MournerRules.WINDUP_TICKS <= 44, "windup is about two seconds");
        expect(MournerRules.WINDUP_TICKS < MournerRules.HOWL_TICKS, "the horde rises before the howl clip ends");
        expect(MournerRules.NOTICE_TICKS > 0 && MournerRules.NOTICE_TICKS <= 40, "noticing is a short beat");
        for (int tick = -1; tick <= MournerRules.HOWL_TICKS; tick++) {
            expect(MournerRules.windup(tick) == (tick >= 0 && tick < MournerRules.WINDUP_TICKS), "windup " + tick);
            expect(MournerRules.releases(tick, true) == (tick == MournerRules.WINDUP_TICKS), "one release " + tick);
            expect(!MournerRules.releases(tick, false), "death prevents release " + tick);
        }

        expect(MournerRules.HOWL_COOLDOWN >= 20 * 60 * 3, "the howl cooldown is long");
        expect(MournerRules.canHowl(100, 100) && !MournerRules.canHowl(99, 100), "the cooldown ends on its tick");
        expect(MournerClips.HOWL_RELEASE == MournerRules.WINDUP_TICKS, "the howl's release matches the clip's");
    }

    private static void horde() {
        expect(MournerRules.hordeSize(1) == MournerRules.HORDE_BASE, "one player gets the base horde");
        expect(MournerRules.hordeSize(0) == MournerRules.HORDE_BASE, "no counted player still gets the base horde");
        expect(MournerRules.hordeSize(2) == MournerRules.HORDE_BASE + MournerRules.HORDE_PER_PLAYER, "a second player adds to it");
        for (int players = 1; players < 20; players++) {
            int size = MournerRules.hordeSize(players);
            expect(size <= MournerRules.HORDE_CAP, "the horde is capped at " + players + " players");
            expect(size >= MournerRules.hordeSize(players - 1), "the horde never shrinks with more players");
        }
        expect(MournerRules.hordeSize(50) == MournerRules.HORDE_CAP, "a crowd meets the cap");
        expect(MournerRules.HORDE_BASE <= 4, "the horde is modest");

        expect(MournerRules.body(0, false) == MournerRules.Body.BRUTE, "a low roll is a brute");
        expect(MournerRules.body(0, true) == MournerRules.Body.ARCHER, "a second brute becomes an archer");
        expect(MournerRules.body(MournerRules.BRUTE_SHARE + .01, false) == MournerRules.Body.ARCHER, "a middle roll is an archer");
        expect(MournerRules.body(.99, false) == MournerRules.Body.CRAWLER, "a high roll is a crawler");
        // Over many rolls, crawlers lead, archers follow, and there is never more than one brute.
        int crawlers = 0, archers = 0, brutes = 0;
        for (int i = 0; i < 1000; i++) {
            var body = MournerRules.body((i + .5) / 1000, brutes > 0);
            if (body == MournerRules.Body.BRUTE) brutes++;
            else if (body == MournerRules.Body.ARCHER) archers++;
            else crawlers++;
        }
        expect(brutes == 1, "one brute at most");
        expect(crawlers > archers && archers > 0, "crawlers lead and archers follow");
        expect(MournerRules.RISE_MIN >= 2 && MournerRules.RISE_MAX > MournerRules.RISE_MIN, "bodies rise around it, not under it");
    }

    private static void grounds() {
        int[] caps = {2, 6, 3, 1}, weights = {2, 6, 3, 1};
        boolean[] open = {true, true, true, true};
        // Empty ground: the rolls walk through the weights in order.
        int[] empty = {0, 0, 0, 0};
        expect(FactionGroundRules.pick(empty, caps, weights, open, 0) == 0, "the first ground takes the lowest roll");
        expect(FactionGroundRules.pick(empty, caps, weights, open, 2.5 / 12) == 1, "the second ground's share");
        expect(FactionGroundRules.pick(empty, caps, weights, open, 8.5 / 12) == 2, "the third ground's share");
        expect(FactionGroundRules.pick(empty, caps, weights, open, .999) == 3, "the last ground takes the highest roll");
        // A full ground is never chosen; the others share its weight.
        int[] mournersFull = {2, 0, 0, 0};
        for (int i = 0; i < 100; i++) expect(FactionGroundRules.pick(mournersFull, caps, weights, open, i / 100.0) != 0, "a full ground is skipped");
        // Every ground full, or none open: nothing spawns.
        expect(FactionGroundRules.pick(caps.clone(), caps, weights, open, .5) == -1, "a full set of grounds spawns nothing");
        expect(FactionGroundRules.pick(new int[]{9, 9, 9, 9}, caps, weights, open, .5) == -1, "over the cap spawns nothing");
        boolean[] ended = {false, false, false, false};
        expect(FactionGroundRules.pick(empty, caps, weights, ended, .5) == -1, "an ended ground spawns nothing");
        boolean[] some = {false, true, false, false};
        expect(FactionGroundRules.pick(empty, caps, weights, some, .9) == 1, "only open grounds are chosen");
        expect(FactionGroundRules.pick(empty, caps, new int[]{0, 0, 0, 0}, open, .5) == -1, "weightless grounds spawn nothing");
        expect(FactionGroundRules.pick(new int[0], new int[0], new int[0], new boolean[0], .5) == -1, "no grounds, no spawn");

        // Spots: distance, sight, lit buildings and darkness.
        double far = FactionGroundRules.MIN_PLAYER_DISTANCE;
        expect(FactionGroundRules.spotAllowed(far, false, false, true, true), "a far, unseen, dark spot is allowed");
        expect(!FactionGroundRules.spotAllowed(far - .1, false, false, true, true), "too close to a player");
        expect(!FactionGroundRules.spotAllowed(far * 2, true, false, true, true), "in a player's sight");
        expect(!FactionGroundRules.spotAllowed(far * 2, false, true, true, true), "in a lit building");
        expect(!FactionGroundRules.spotAllowed(far * 2, false, false, true, false), "a night-only ground in the light");
        expect(FactionGroundRules.spotAllowed(far * 2, false, false, false, false), "a ground that ignores the dark");
        expect(FactionGroundRules.litRoom(true, false, 8), "under a roof with a torch is a lit building");
        expect(!FactionGroundRules.litRoom(true, true, 14), "a torch in the open is not a building");
        expect(!FactionGroundRules.litRoom(true, false, 0), "a dark cave is not a lit building");
        expect(FactionGroundRules.torchLit(true, 1) && !FactionGroundRules.torchLit(true, 0), "torch light under the sky keeps spawns away");
        expect(!FactionGroundRules.torchLit(false, 14), "with no sky, lava light is not torch light");
        expect(FactionGroundRules.litRoom(false, false, 14) && !FactionGroundRules.litRoom(false, false, 11), "a bright room with no sky");

        // The budget stays small.
        expect(FactionGroundRules.PERIOD >= 20 && FactionGroundRules.VISITS_PER_TICK <= 8 && FactionGroundRules.TRIES <= 8, "the spawner is cheap");
        expect(FactionGroundRules.TOP_UP_CHANCE > 0 && FactionGroundRules.TOP_UP_CHANCE < 1, "top-ups are gradual");
    }

    private static void expect(boolean condition, String message) {
        checked++;
        if (!condition) throw new AssertionError(message);
    }
}
