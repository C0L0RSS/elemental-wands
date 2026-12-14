package com.anton.elementalwands.client.renderer;

import com.anton.elementalwands.entity.undead.MournerClips;
import com.anton.elementalwands.entity.undead.MournerEntity;

/** Exercise pose sampling independently of the game client and the order of batched render calls. */
public final class MournerPoseTest {
    public static void run() {
        MournerPose rest = MournerPose.at(MournerEntity.KNEEL, 0, 60, false);
        for (int side : new int[]{-1, 1}) {
            MournerPose.Leg folded = rest.leg(side);
            require(folded.thigh() < -1 && folded.knee() > 2, "shin folds back under the thigh");
            double shin = folded.thigh() + folded.knee();
            double heel = rest.hipDrop() + 6 * (Math.cos(folded.thigh()) + Math.cos(shin)) + Math.abs(Math.sin(shin));
            require(Math.abs(heel - 12) < .03, "heel planted under the robe");
        }
        float previous = 1;
        for (int i = 0; i <= 2 * MournerClips.NOTICE; i++) {
            MournerPose rising = MournerPose.at(MournerEntity.NOTICE, i * .5f, i * .5f, false);
            require(rising.kneel() <= previous && rising.leg(1).knee() >= 0, "rise unfolds without reversal");
            previous = rising.kneel();
        }
        require(previous == 0, "standing before howl");
        MournerPose breath = howl(14), release = howl(MournerClips.HOWL_RELEASE);
        require(breath.bow() > 0 && breath.eyes() > 0 && breath.jaw() == 0, "eyes kindle on inhale");
        require(release.bow() < 0 && release.reach() > .95f, "throw the arms wide");
        require(release.eyes() == 1 && release.jaw() > .94f, "howl peaks at release");
        for (MournerPose p : new MournerPose[]{rest, howl(0), howl(MournerClips.HOWL),
                MournerPose.at(MournerEntity.FIGHT, MournerClips.ATTACK_HIT, 0, true)}) {
            require(p.eyes() == 0 && p.jaw() == 0 && p.reach() == 0, "howl does not leak into other poses");
        }
    }

    private static MournerPose howl(float tick) {
        return MournerPose.at(MournerEntity.HOWL, tick, tick, false);
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
