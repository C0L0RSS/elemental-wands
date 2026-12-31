package com.anton.elementalwands.client.blockink;

import static com.anton.elementalwands.client.blockfire.BlockFireKit.*;

import com.anton.elementalwands.entity.firstwizard.GreedName;
import net.minecraft.util.Arm;
import net.minecraft.util.math.Vec3d;

/** One pose for the falling ink and the player inside it. Count ticks from touchdown in
 * either cut. Positive X is the copy's left, Y down and Z back, in player skin pixels. */
record CopyBirth(double age, int hand, boolean slim) {
    record Part(double grown, Vec3d pivot, double pitch, double yaw, double roll) {
        Vec3d local(Vec3d point) {
            return pivot.add(WizardBody.turn(point, pitch, yaw, roll));
        }

        Vec3d point(double x, double y, double z) {
            Vec3d p = local(new Vec3d(x, y, z));
            return WizardBody.frameOf(p.x, p.y, p.z);
        }
    }

    double from(double start, double end) {
        return smoothstep((age - start) / (end - start));
    }

    double beat(double peak, double halfWidth) {
        return smoothstep(1 - Math.abs(age - peak) / halfWidth);
    }

    // The three shoulders of the sky meet the throat on successive drums.
    static double plunge(int ribbon) { return 134 + 22 * ribbon; }

    /** A sole breaks the surface at form +4. The ankle settles on the sound of each step. */
    Part leg(int side) {
        double lag = side == hand ? 0 : 8;
        double length = .27 * from(10 + lag, 15 + lag) + .16 * from(15 + lag, 39 + lag)
                + .18 * from(36 + lag, 51 + lag) + .39 * from(50 + lag, 90 + lag * .5);
        double step = beat(36 + lag, 7);
        double turn = 1 - from(63 + lag, 125);
        return new Part(length, new Vec3d(side * 1.9, 12 - .65 * step, 0),
                (side == hand ? -.051 : .024) * turn - .052 * step,
                -side * .12 * turn, -side * .027 * turn);
    }

    /** Pivot about the belt. Each incoming weight travels through the spine into the opposite shoulder. */
    Part body() {
        double length = .36 * from(89, 119) + .4 * from(109, 142) + .24 * from(131, 160);
        double left = beat(plunge(0) + 13, 14), right = beat(plunge(1) + 13, 14);
        double pull = beat(plunge(2) + 13, 18);
        double reach = from(231, 286) - from(307, 344);
        double pitch = .087 + .071 * pull + .029 * beat(316, 8) - .063 * from(325, 355);
        double yaw = hand * (.078 * reach - .038 * beat(317, 10)) + .04 * (right - left);
        double roll = .068 * (right - left) + hand * (.032 * reach - .026 * pull);
        Vec3d hips = new Vec3d(0, 12, 0);
        return new Part(length, hips.subtract(WizardBody.turn(hips, pitch, yaw, roll)), pitch, yaw, roll);
    }

    /** The free arm drops first. The other opens to draw the last thread tight, then takes the catch. */
    Part arm(int side) {
        boolean wand = side == hand;
        double growing = wand ? from(175, 228) : from(156, 208);
        Part body = body();
        Vec3d socket = body.local(new Vec3d(5 * side, 2, 0));
        double fall = beat(wand ? 210 : 192, 27);
        double reach = from(234, 286) - from(309, 348);
        double snap = beat(316, 7) - .38 * beat(325, 10);
        double pitch = (wand ? -.25 - .20 * reach + .14 * snap : .062 + .087 * reach - .073 * snap)
                + .12 * fall - .083 * beat(wand ? 234 : 215, 17);
        double yaw = side * (wand ? .08 + .055 * reach : -.09);
        double spread = .094 + .14 * fall + (wand ? .175 * reach - .111 * snap : .045 * beat(304, 32));
        return new Part(growing, socket, pitch, yaw, -side * spread);
    }

    /** A hood of the sky's ink fills out before the face appears underneath it. */
    double crown() { return from(184, 219); }

    /** At first it looks at its stolen hand. The chin dips on the intake of breath, then the eyes find us. */
    Part head() {
        double look = from(246, 286) - from(320, 353);
        double lift = from(324, 354);
        return new Part(from(211, 276), body().pivot(),
                (.26 + .52 * from(190, 245) + .052 * beat(316, 7) + .066 * beat(328, 9)) * (1 - lift)
                        - .064 * beat(355, 10),
                -hand * (.18 * look - .024 * beat(358, 9)),
                hand * (.052 * look + .038 * beat(336, 19) - .031 * beat(356, 12)));
    }

    /** PlayerEntityModel offsets the held item half a pixel inwards on slim skins. */
    Vec3d grip() {
        Vec3d point = arm(hand).local(WizardBody.grip(hand == 1 ? Arm.LEFT : Arm.RIGHT));
        return WizardBody.frameOf(point.x - (slim ? hand * .5 : 0), point.y, point.z);
    }

    static final double TITLE = 380; // after touchdown, the same in both cuts

    double drop() {
        double first = TITLE + GreedName.CARD.hold();
        return from(first + 5, first + 26) - from(first + 49, first + 85);
    }

    double wandLength() { return from(296, 312); }
    double flick() { return -29 * beat(307, 9) + 7 * beat(316, 6) - 5 * beat(325, 11); }

    /** Direction out from the grip during the catch. The 19° is the wood's third-person tilt
     * in arm space, the same one used to find {@link WizardBody#grip}. */
    Vec3d wandDirection() {
        Part p = arm(hand);
        double tilt = Math.toRadians(19 + flick());
        Vec3d dir = WizardBody.turn(v(0, Math.sin(tilt), -Math.cos(tilt)), p.pitch, p.yaw, p.roll);
        return v(dir.x, -dir.y, -dir.z);
    }
}
