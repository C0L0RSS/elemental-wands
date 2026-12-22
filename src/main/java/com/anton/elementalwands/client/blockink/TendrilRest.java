package com.anton.elementalwands.client.blockink;

import static com.anton.elementalwands.client.blockfire.BlockFireKit.smoothstep;

import net.minecraft.util.math.Vec3d;

/** The hanging hook, the backswept arm and the raised striker, authored at the hinges in wound-local blocks. */
final class TendrilRest implements TendrilPose {
    static final double[] CRAWL = {.12, .09, .11}, QUEST = {.18, .15, .21};
    // Keep a window in front of the face from the wound side as well as head-on. The low arm
    // reaches around the front, the rear arm turns out, and the crown arches over the other shoulder.
    private static final double[][][] JOINTS = {
        {{.74,-.56,.70}, {2.12,-1.66,1.33}, {4.72,-1.36,2.33}, {3.32,-.25,3.42}},
        {{.75,.16,-.88}, {2.42,1.08,-2.14}, {4.91,.34,-2.87}, {4.18,2.16,-3.74}},
        {{.63,.83,-.62}, {1.88,2.59,-.83}, {.92,3.55,1.65}, {-.67,2.21,2.76}}
    };

    static double girth(double s) {
        // Keep some weight through the wrist. Only the last link draws out to a point.
        return (.41 - .24 * s) * .5 * (1 - .88 * smoothstep((s - .86) / .14));
    }

    @Override public Vec3d rest(TendrilFx.Frame f, int arm, double s, double phase, double quest,
                                double hold, double unfurl, double burst) {
        return curve(f, arm, phase, quest).point(f.wound(), s);
    }

    static TendrilMoves.Shape curve(TendrilFx.Frame f, int arm, double phase, double quest) {
        return new TendrilMoves.Shape(joint(f, arm, 0, phase, quest), joint(f, arm, 1, phase, quest),
                joint(f, arm, 2, phase, quest), joint(f, arm, 3, phase, quest));
    }

    private static Vec3d joint(TendrilFx.Frame f, int arm, int joint, double phase, double quest) {
        double[] p = JOINTS[arm][joint];
        double sway = smoothstep((joint + 1) / 4.0);
        double bend = phase - joint * 1.16;
        double curl = quest - joint * .84;
        // The wrist leads and the tip curls back against it. Each hook has a different breathing rate.
        double fold = joint == 3 ? .45 * Math.sin(quest) : 0;
        return f.wound().add(f.out().multiply(p[0] + sway * .52 * Math.cos(bend) + fold))
                .add(0, p[1] + sway * .46 * Math.sin(curl) - fold * .8, 0)
                .add(f.fwd().multiply(p[2] + sway * .72 * Math.sin(bend) - fold * .64));
    }
}
