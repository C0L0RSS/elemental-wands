package com.anton.elementalwands.greed;

import static com.anton.elementalwands.greed.GreedRules.*;

/** Greed's pure rules; run by the Gradle check task without launching Minecraft. */
public final class GreedContractTest {
    private static int checked;

    public static void main(String[] args) {
        // Chances: every level is rare, each step much rarer than the one below, and all rise with boss wins.
        for (int wins = 0; wins <= 4; wins++) {
            double touched = chance(TOUCHED, wins), covered = chance(COVERED, wins), taken = chance(TAKEN, wins);
            expect(touched > 0 && touched <= .02, "touched stays rare at " + wins + " wins");
            expect(covered * 4 <= touched, "covered much rarer than touched at " + wins + " wins");
            expect(taken * 8 <= covered, "taken much rarer than covered at " + wins + " wins");
            expect(touched + covered + taken < .02, "under one spawn in fifty is infected at " + wins + " wins");
            expect(chance(NONE, wins) == 0, "no chance for level none");
            if (wins > 0) {
                expect(touched > chance(TOUCHED, wins - 1) && covered > chance(COVERED, wins - 1) && taken > chance(TAKEN, wins - 1),
                        "every level rises with the " + wins + "th win");
            }
        }
        expect(chance(TOUCHED, 9) == chance(TOUCHED, 4) && chance(TOUCHED, -3) == chance(TOUCHED, 0), "wins are clamped to 0..4");
        expect(chance(TAKEN, 0) > 0, "a taken mob can appear before any boss falls");

        // The roll: the rarest level sits at the bottom of the range; the rest of the range is no greed.
        for (int wins = 0; wins <= 4; wins++) {
            expect(roll(wins, 0) == TAKEN, "a zero roll is taken");
            expect(roll(wins, chance(TAKEN, wins) + 1e-9) == COVERED, "just past taken is covered");
            expect(roll(wins, chance(TAKEN, wins) + chance(COVERED, wins) + 1e-9) == TOUCHED, "just past covered is touched");
            expect(roll(wins, .5) == NONE && roll(wins, .999) == NONE, "most rolls are no greed");
            int[] counts = new int[4];
            int n = 1_000_000;
            for (int i = 0; i < n; i++) counts[roll(wins, (i + .5) / n)]++;
            for (int level = TOUCHED; level <= TAKEN; level++)
                expect(Math.abs(counts[level] / (double) n - chance(level, wins)) < 2e-6, "the roll matches the chance for level " + level);
        }

        // Who can carry it.
        expect(canCarry("minecraft:cow", true, false) && canCarry("minecraft:zombie", true, false), "ordinary walkers can carry greed");
        expect(canCarry("minecraft:villager", true, false), "villagers can carry greed");
        expect(!canCarry("minecraft:player", true, false), "never players");
        for (String boss : new String[]{"minecraft:ender_dragon", "minecraft:wither", "minecraft:elder_guardian", "minecraft:warden"})
            expect(!canCarry(boss, true, false), "never a boss: " + boss);
        expect(!canCarry("elementalwands:first_wizard", true, false) && !canCarry("elementalwands:hollow_zombie", true, false),
                "never the mod's own entities");
        expect(!canCarry("minecraft:cod", false, false) && !canCarry("minecraft:bat", false, false), "never swimmers or flyers");
        expect(!canCarry("minecraft:bee", true, false) && !canCarry("minecraft:vex", true, false), "never hoverers that walk paths");
        expect(!canCarry("minecraft:wolf", true, true), "never a tamed pet");
        expect(!canCarry(null, true, false), "an unknown kind carries nothing");
        expect(maxLevel(true) == TOUCHED && maxLevel(false) == TAKEN, "brain-driven mobs are only ever touched");

        // What each level changes.
        expect(!wild(TOUCHED) && wild(COVERED) && wild(TAKEN), "covered and taken mobs go wild; touched do not");
        expect(!tentacles(COVERED) && tentacles(TAKEN), "only taken mobs grow tentacles");
        expect(speedBonus(TOUCHED) == 0 && speedBonus(COVERED) > 0 && speedBonus(TAKEN) >= speedBonus(COVERED), "only wild mobs run faster");
        expect(biteDamage(0) > PLAIN_BITE && biteDamage(3) > 3 && biteDamage(10) > 10, "a wild bite hits harder than the mob's own");
        expect(biteDamage(3) <= 6, "covered damage stays moderate");
        for (double own : new double[]{0, 2, 3, 6, 10})
            expect(biteDamage(TAKEN, own) >= 8 && biteDamage(TAKEN, own) > biteDamage(COVERED, own), "a Taken bite hits harder for attack " + own);
        expect(shardChance(NONE) == 0 && shardChance(TOUCHED) > 0 && shardChance(COVERED) > shardChance(TOUCHED)
                && shardChance(TAKEN) > shardChance(COVERED) && shardChance(TAKEN) < 1, "shard chance grows with the level");
        expect(shardRested(100, null) && !shardRested(100 + SHARD_REST_TICKS - 1, 100L) && shardRested(100 + SHARD_REST_TICKS, 100L),
                "an infected mob gives one player one shard per rest");
        expect(markup(1) == 1 && markup(10) == 5 && markup(3) == 2 && markup(64) == 32, "a touched villager charges half again");
        expect(HOARD_STACKS >= 1 && HOARD_STACKS <= 27, "a hoard is small");

        expect(biteDamage(TOUCHED, 5) == 0, "touched mobs have no Greed attack");
        expect(COVERED_BITE.interval() == 20 && TAKEN_BITE.interval() == 39, "original recovery plus cooldown");
        expect(yawGap(170, -170) == 20 && yawGap(10, 350) == 20 && yawGap(0, 180) == 180, "yaw wraps");
        expect(yawTo(0, 1) == 0 && yawTo(-1, 0) == 90, "Minecraft yaw");
        for (Bite b : new Bite[]{bite(COVERED), bite(TAKEN)}) {
            expect(b.openTicks() > 0 && b.openTicks() <= 5, "mouth opens early in pursuit");
            expect(b.recover() >= 10 && b.cooldown() > 0, "recovery and cooldown");
            expect(b.approachSpeed(b.reach(), false) == 0 && b.approachSpeed(0, true) == 0, "hold at contact");
            double following = b.approachSpeed(b.reach() + .2, false);
            expect(following > 0 && following < CHARGE_SPEED, "follow a retreat without overrunning the target");
            expect(b.approachSpeed(b.reach() + .2, true) == CHARGE_SPEED, "ready charge stays at full speed");
            for (double width : new double[]{.4, .6, .9, 1.4, 2}) {
                double edge = (width + .6) * .5, range = edge + b.reach();
                expect(b.reach() > 0 && b.reach() <= .25, "teeth stay close to the hitbox");
                expect(biteHits(b, 0, 0, range, 0, width, .6), "stationary target in reach");
                expect(!biteHits(b, 0, 0, range + .001, 0, width, .6), "backing up");
                expect(biteHits(b, edge, 0, edge, -45, width, .6), "corners touching");
                expect(!biteHits(b, range, 0, range, -45, width, .6), "gap across corners");
                expect(!biteHits(b, .3, 0, .2, 0, width, .6), "stepping aside");
                expect(!biteHits(b, 0, 0, -.3, 0, width, .6), "behind");
                expect(!biteHits(b, 0, 2, .3, 0, width, .6), "above");
            }
        }

        System.out.println("Greed contract: " + checked + " checks passed.");
    }

    private static void expect(boolean ok, String what) {
        checked++;
        if (!ok) throw new AssertionError("Greed contract failed: " + what);
    }
}
