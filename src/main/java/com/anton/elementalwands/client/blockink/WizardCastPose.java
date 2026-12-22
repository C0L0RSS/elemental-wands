package com.anton.elementalwands.client.blockink;

import static com.anton.elementalwands.client.blockfire.BlockFireKit.smoothstep;

import com.anton.elementalwands.entity.firstwizard.FirstWizardEntity;
import com.anton.elementalwands.entity.firstwizard.FirstWizardRules;
import com.anton.elementalwands.entity.firstwizard.FirstWizardRules.Move;
import com.anton.elementalwands.entity.firstwizard.spell.*;
import com.google.common.collect.MapMaker;
import java.util.Map;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Arm;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * The copy's whole pose in its facing frame. Angles are degrees, travel is in blocks. The chest tips forward
 * with pitch and turns toward the wound with twist. Feet are measured from level so they can plant independently
 * of the shoulders. The skin, held item and world-space sockets sample the same pose at the same partial tick.
 */
public record WizardCastPose(double pitch, double twist, double bank, double rise, double advance,
                             double leftLeg, double rightLeg, double footBank, Stroke wand, Stroke palm, double skyward, double weight) {
    private static final Stroke FREE = new Stroke(0, 0, 0, 0);
    public static final WizardCastPose REST = new WizardCastPose(0, 0, 0, 0, 0, 0, 0, 0, FREE, FREE, 0, 0);
    private static final double HIP = .75;
    private static final Map<FirstWizardEntity, Playback> COPIES = new MapMaker().weakKeys().makeMap();

    /** ModelPart angles, plus the wand's rotation about the point inside the hand where the wood crosses it. */
    public record Stroke(double pitch, double yaw, double roll, double wrist) {
        Stroke toward(Stroke b, double t) {
            if (this == b) return this;
            return new Stroke(MathHelper.lerp(t, pitch, b.pitch), MathHelper.lerp(t, yaw, b.yaw),
                    MathHelper.lerp(t, roll, b.roll), MathHelper.lerp(t, wrist, b.wrist));
        }

        Stroke mirror() { return new Stroke(pitch, -yaw, -roll, wrist); }
    }

    private static Stroke wand(double pitch, double yaw, double roll, double wrist) {
        return new Stroke(pitch, yaw, roll, wrist);
    }

    private static Stroke palm(double pitch, double yaw, double roll) {
        return new Stroke(pitch, yaw, roll, 0);
    }

    private static WizardCastPose pose(double pitch, double twist, double bank, double rise, double advance,
                                       double left, double right, Stroke wand, Stroke palm) {
        return new WizardCastPose(pitch, twist, bank, rise, advance, left, right, 0, wand, palm, 0, 1);
    }

    private static WizardCastPose ink(double pitch, double twist, double bank, double rise, double advance,
                                      double left, double right, Stroke wand) {
        return pose(pitch, twist, bank, rise, advance, left, right, wand, FREE);
    }

    private WizardCastPose look(double up) {
        return new WizardCastPose(pitch, twist, bank, rise, advance, leftLeg, rightLeg, footBank, wand, palm, up, weight);
    }

    /** Transfer weight through the hips first. The eyes and free hand lead, the wand follows through. */
    private WizardCastPose to(double age, double from, double end, WizardCastPose next) {
        double k = Math.clamp((age - from) / (end - from), 0, 1);
        double lag = weight * k * (1 - k) * Math.min(.65, 2.4 / (end - from));
        return mix(next, smoothstep(k), smoothstep(k - lag), smoothstep(k + lag));
    }

    private WizardCastPose mix(WizardCastPose b, double t, double trail, double lead) {
        if (t <= 0) return this;
        if (t >= 1) return b;
        return new WizardCastPose(MathHelper.lerp(t, pitch, b.pitch), twist + MathHelper.wrapDegrees(b.twist - twist) * t,
                MathHelper.lerp(t, bank, b.bank), MathHelper.lerp(t, rise, b.rise), MathHelper.lerp(t, advance, b.advance),
                MathHelper.lerp(trail, leftLeg, b.leftLeg), MathHelper.lerp(trail, rightLeg, b.rightLeg),
                MathHelper.lerp(trail, footBank, b.footBank), wand.toward(b.wand, trail), palm.toward(b.palm, lead),
                MathHelper.lerp(lead, skyward, b.skyward), MathHelper.lerp(t, weight, b.weight));
    }

    static WizardCastPose choreography(Move move, double age, double release, boolean opening) {
        if (move == null || age < 0 || release <= 0) return REST;
        return switch (move) {
            case SLAM -> slam(age, release);
            case SWEEP -> sweep(age, release, opening);
            case LEAP -> leap(age, release);
            case FLAME -> flame(age, release);
            case HOLLOW_PURPLE -> purple(age, release);
            case FIREBALL -> fireball(age, release);
            case METEOR -> meteor(age, release);
            case SKY_SHEAR -> shear(age);
            case WAYLAY_DASH -> dash(age, release);
            case STONE_WALL -> wall(age, release);
            case FAULTLINE -> stamp(age, release);
            case THORNBITE -> bite(age, release);
            case SENTRY_BLOOM -> bloom(age, release);
            case GRAVITY_WELL -> well(age, release);
            case BLINK_RIFT -> blink(age, release);
        };
    }

    // The torn shoulder leads these five. The surviving arm either balances its pull or conducts the strike.
    private static WizardCastPose slam(double t, double hit) {
        double lock = SlamSpell.TIMING.aimLock();
        return REST.to(t, 0, 6, ink(15, -14, -13, -.12, .06, -24, 22, wand(-58, 20, 12, 20)))
                .to(t, 4, lock, ink(-29, 35, 22, .21, -.19, -26, -8, wand(-72, 66, -15, 41)).look(.35))
                .to(t, lock - 1, hit - 3, ink(12, -9, 7, .13, .02, -40, 24, wand(-121, 54, -14, 13)))
                .to(t, hit - 5, hit, ink(49, -32, -20, -.26, .15, 14, 48, wand(-83, 15, 27, 42)).look(-.52))
                .to(t, hit + 1, hit + 6, ink(30, -26, -14, -.10, .08, 18, 36, wand(-41, 17, 26, 21)).look(-.25))
                .to(t, hit + 5, hit + 12, ink(4, -10, -5, .04, -.04, 8, -12, wand(-32, 6, 9, 5)));
    }

    /** Wind against the stroke, then carry the wound through the cut and on around behind the shoulder. */
    private static WizardCastPose sweep(double t, double start, boolean opening) {
        double duration = opening ? PhaseChange.SWEEP : SweepSpell.SWING;
        double turn = opening
                ? PhaseChange.angleAt(t + PhaseChange.TELL, 0, 1) / (2 * Math.PI)
                : (SweepSpell.angleAt(t, 0, 1) + SweepSpell.ARC) / (2 * SweepSpell.ARC);
        double drive = Math.sin(Math.PI * turn);
        double end = t - start - duration;
        double follow = opening ? smoothstep(end / 8) : smoothstep((end + 3) / 11);
        // Leading angle keeps the shoulder ahead of the tip. Keep turning the same way into recovery.
        double twist = opening ? 6 - 360 * turn - 15 * drive - 6 * follow : 9 - 183 * turn - 18 * drive - 103 * follow;
        double step = opening ? Math.cos(2 * Math.PI * turn) : 1 - 2 * smoothstep((t - start - 1) / duration);
        WizardCastPose cut = ink(19 + 16 * drive - 12 * follow, twist, (-22 * step + 7 * drive) * (1 - .76 * follow),
                -.13 - .11 * drive + .18 * follow, .07 + .10 * drive - .10 * follow,
                5 - 18 * step + 32 * drive, 14 + 12 * step + 18 * drive,
                wand(-50 + 39 * drive + 14 * follow, 36 - 51 * drive, 33 + 29 * drive - 16 * follow, 17 - 13 * drive));
        return REST.to(t, 0, start - 5, ink(-14, 61, 19, .16, -.15, -29, -4, wand(-83, -9, 31, 20)))
                .to(t, start - 7, start, cut);
    }

    /** Sink between the three planted claws. Stretch out on take-off, coil over the apex, then drive down. */
    private static WizardCastPose leap(double t, double launch) {
        double land = LeapSpell.lands(), apex = launch + LeapSpell.FLIGHT * .5;
        return REST.to(t, 0, LeapSpell.TIMING.aimLock(), ink(14, 29, 12, .06, -.15, -20, 21, wand(-63, 22, 23, 28)))
                .to(t, launch - 8, launch - 1, ink(38, 15, -12, -.17, -.08, -42, -17, wand(17, -10, 38, 11)).look(-.22))
                .to(t, launch - 2, launch + 4, ink(29, -17, 7, .13, .17, 44, 67, wand(39, -11, 38, 3)))
                .to(t, apex - 5, apex + 1, ink(48, -27, 15, .04, .08, 8, 49, wand(-21, 37, 51, 12)).look(-.67))
                .to(t, apex, land - 4, ink(21, 12, 18, .09, .07, -52, -24, wand(-94, 57, -28, 7)).look(-.84))
                .to(t, land - 5, land + 1, ink(48, -13, -15, -.17, .15, -5, 19, wand(-70, 24, 18, 45)).look(-.82))
                .to(t, land + 1, land + 6, ink(3, 8, 4, .03, -.08, 12, 31, wand(-34, 21, 19, 14)).look(-.24))
                .to(t, land + 5, land + 9, ink(11, -5, -3, 0, .02, 5, 20, wand(-42, 9, 7, 12)));
    }

    private static WizardCastPose flame(double t, double start) {
        double phase = Math.max(0, t - start) * Math.PI / FirstWizardRules.FLAME_EVERY;
        double side = Math.cos(phase), press = side * side;
        WizardCastPose pump = ink(13 + 8 * press, -28 + 6 * side, 19 + 6 * side,
                .14 - .07 * press, .09 + .09 * press, -5 + 8 * side, 33 + 7 * side,
                wand(-66 - 7 * press - 5 * side, -27, 24 + 9 * side, 40 - 8 * side));
        return REST.to(t, 0, start - 4, ink(-11, 19, 12, .10, -.15, -31, 12, wand(-47, 36, 33, 4)))
                .to(t, start - 6, start, pump)
                .to(t, FlameSpell.ends() - 1, FlameSpell.ends() + 6, ink(-9, 12, 6, .11, -.09, -17, 24, wand(-60, 20, 16, 16)));
    }

    /** Cup the two stars, lift the merged weight, then pull it forward before tipping it into the lane. */
    private static WizardCastPose purple(double t, double hit) {
        double lock = HollowPurpleSpell.TIMING.aimLock();
        return REST.to(t, 0, 12, ink(15, -29, -18, -.11, .05, -33, 22, wand(-46, 37, 52, 7)).look(.42))
                .to(t, 10, 27, ink(-16, -17, 13, .06, -.10, 25, 36, wand(-99, 31, -29, 10)).look(1))
                .to(t, 24, lock, ink(-24, 19, 8, .17, -.14, 19, 7, wand(-107, 56, -9, 7)).look(1))
                .to(t, lock, hit - 6, ink(-8, 30, -11, .18, -.06, -23, -5, wand(-98, 64, -18, 13)).look(.42))
                .to(t, hit - 8, hit, ink(39, 12, -17, -.18, .17, 16, 46, wand(-69, 34, 16, 38)).look(-.67))
                .to(t, hit + 1, hit + 6, ink(-17, -26, 14, .08, -.21, 26, -18, wand(-57, 40, 36, 29)))
                .to(t, hit + 5, hit + 12, ink(7, -8, 5, -.04, 0, 16, 1, wand(-39, 8, 14, 4)));
    }

    // Elemental spells share their beats across phases. Before the tear, the other hand takes the weight.
    private static WizardCastPose fireball(double t, double hit) {
        double lock = FireballSpell.TIMING.aimLock();
        return REST.to(t, 0, 6, pose(18, 24, 12, -.08, -.05, -23, 17, wand(-50, 7, 24, 16), palm(-70, 12, -21)))
                .to(t, 4, lock - 4, pose(-16, 7, 4, .10, -.08, 7, 32, wand(-102, 12, -13, 11), palm(-120, -24, 17)).look(1))
                .to(t, lock - 6, lock, pose(-22, -15, -6, .15, -.08, 23, 5, wand(-99, 12, 3, 14), palm(-136, -8, 8)).look(1))
                .to(t, lock, hit, pose(29, 22, 12, -.09, .17, 7, 42, wand(-105, 23, 5, 53), palm(-31, -22, -50)))
                .to(t, hit, hit + 3, pose(36, 28, 17, -.14, .19, 9, 37, wand(-79, 23, 8, 45), palm(12, -7, -38)).look(-.35))
                .to(t, hit + 2, hit + 8, pose(7, 8, 4, .04, -.02, -9, 12, wand(-58, 13, 9, 16), palm(-13, -8, -14)));
    }

    private static WizardCastPose meteor(double t, double rain) {
        double toss = MeteorSpell.TIMING.aimLock();
        return REST.to(t, 0, toss - 6, pose(26, -37, 19, -.49, -.13, -30, 8, wand(-15, 10, 30, 8), palm(-79, -25, -24)).look(.23))
                .to(t, toss - 6, toss, pose(-19, 12, -9, -.34, .04, -8, -25, wand(-87, 17, -11, 8), palm(-124, -21, 15)).look(.75))
                .to(t, toss - 1, toss + 4, pose(-28, 26, -13, .19, -.09, 29, 10, wand(-108, 14, -20, 21), palm(-93, -42, -25)).look(1))
                .to(t, rain - 6, rain + 1, pose(26, 14, 13, -.13, .16, -18, 28, wand(-79, 18, 12, 48), palm(-40, -36, -36)).look(-.22))
                .to(t, rain, rain + 6, pose(14, 5, 6, -.04, .02, -6, 13, wand(-43, 19, 21, 21), palm(-17, -14, -15)));
    }

    /** Draw each successive blade out of the previous follow-through. */
    private static WizardCastPose shear(double t) {
        double across = SkyShearSpell.leaves(0), down = SkyShearSpell.leaves(1), back = SkyShearSpell.leaves(2);
        return REST.to(t, 0, across - 5, pose(-9, -23, -15, -.38, -.12, 10, -15, wand(-92, 51, 6, 29), palm(-84, 20, -3)))
                .to(t, across - 6, across + 1, pose(19, 43, 16, -.38, .14, -17, 20, wand(-74, -8, 31, 36), palm(-19, -22, -42)))
                .to(t, across + 1, down - 5, pose(-19, -8, 6, -.35, -.08, -21, -6, wand(-113, 43, -14, 11), palm(-105, -32, 7)))
                .to(t, down - 6, down + 1, pose(37, 13, -13, -.39, .12, 9, 38, wand(-69, 16, 13, 39), palm(-33, -32, -35)).look(-.38))
                .to(t, down, back - 6, pose(-5, 29, 18, -.39, -.11, -15, 1, wand(-78, -13, 17, 30), palm(-104, -43, 15)))
                .to(t, back - 7, back + 1, pose(14, -39, -21, -.36, .13, 27, -12, wand(-91, 58, 19, 42), palm(-64, 19, -14)))
                .to(t, back + 1, back + 6, pose(6, -14, -8, .02, -.03, 18, -7, wand(-65, 32, 20, 18), palm(-30, 5, -10)));
    }

    private static WizardCastPose dash(double t, double start) {
        double stop = start + WaylayDashSpell.DASH;
        return REST.to(t, 0, start - 3, pose(-12, 27, 19, -.09, -.18, -24, 1, wand(-69, 25, 24, 26), palm(-24, -5, -34)))
                .to(t, start - 4, start + 1, pose(43, -20, -19, -.12, .13, 7, 48, wand(22, -9, 23, 8), palm(-104, -25, 13)))
                .to(t, start, stop - 2, pose(54, -9, -9, -.04, .18, 37, 61, wand(27, -16, 13, 1), palm(-82, -10, -17)))
                .to(t, stop - 3, stop + 2, pose(-22, 29, 17, .08, -.21, -31, 11, wand(-61, 42, 23, 31), palm(-58, -33, -42)))
                .to(t, stop + 1, stop + 6, pose(11, 12, 7, -.07, .04, -11, 20, wand(-51, 19, 8, 22), palm(-33, -16, -17)));
    }

    private static WizardCastPose wall(double t, double hit) {
        return REST.to(t, 0, 8, pose(-11, -8, 6, .14, -.08, -16, 21, wand(-106, 28, -17, 19), palm(-107, -26, 13)))
                .to(t, 7, 12, pose(16, 12, -8, -.05, .17, 8, 31, wand(-99, 23, 6, 55), palm(-98, -5, -9)))
                .to(t, 11, hit - 4, pose(29, -17, 9, -.18, .06, -15, 9, wand(-52, 16, 19, 21), palm(-54, -22, -24)).look(-.35))
                .to(t, hit - 5, hit + 1, pose(-19, 13, -8, .18, -.07, -23, -4, wand(-98, 19, -14, 12), palm(-122, -21, 10)).look(.38))
                .to(t, hit, hit + 7, pose(4, 8, -4, .04, .03, -13, 18, wand(-80, 21, 9, 31), palm(-60, -21, -18)));
    }

    /** Lock at the foot lift. The heel drops on the same frame as the break, even for the hovering copy. */
    private static WizardCastPose stamp(double t, double hit) {
        double lock = FaultlineSpell.TIMING.aimLock();
        return REST.to(t, 0, lock, pose(12, -26, 11, -.09, -.11, -33, 16, wand(-81, 39, 20, 8), palm(-92, -22, -13)))
                .to(t, lock - 1, hit - 5, pose(-17, -32, 16, .16, -.12, -61, 9, wand(-120, 27, -22, 14), palm(-58, -35, -29)))
                .to(t, hit - 6, hit, pose(20, 24, 12, -.70, .12, -6, 34, wand(-53, 13, 4, 42), palm(14, -11, -39)).look(-.68))
                .to(t, hit + 1, hit + 6, pose(11, 15, 5, -.08, .06, -13, 26, wand(-40, 19, 9, 19), palm(-12, -17, -21)).look(-.22));
    }

    private static WizardCastPose bite(double t, double hit) {
        double lock = ThornbiteSpell.TIMING.aimLock();
        return REST.to(t, 0, lock - 1, pose(-19, -36, -17, -.33, -.18, -6, -32, wand(-62, 28, 42, 16), palm(-97, -31, 8)))
                .to(t, lock - 2, hit, pose(32, 24, 11, -.59, .20, 8, 47, wand(-82, 39, 30, 45), palm(-23, -18, -36)))
                .to(t, hit, hit + 5, pose(39, 28, 13, -.09, .22, 23, 42, wand(-99, 24, 5, 43), palm(12, -12, -19)).look(-.24))
                .to(t, hit + 4, hit + 13, pose(-24, -31, -12, .14, -.19, -8, -27, wand(-85, 32, 21, 28), palm(-87, 4, -14)))
                .to(t, hit + 11, hit + 20, pose(8, -6, 6, -.03, .02, 12, -8, wand(-39, 18, 9, 7), palm(-21, -8, -14)));
    }

    private static WizardCastPose bloom(double t, double hit) {
        return REST.to(t, 0, hit - 6, pose(22, -23, 14, -.54, .04, -34, -10, wand(-63, -4, 15, 9), palm(-75, 3, -14)).look(.28))
                .to(t, hit - 7, hit, pose(-11, 29, -17, -.36, .13, 8, -12, wand(-93, 53, -14, 22), palm(-116, -24, 12)).look(.48))
                .to(t, hit - 1, hit + 3, pose(-17, 36, -23, .14, .14, 30, 9, wand(-111, 71, -16, 24), palm(-79, -43, 11)).look(.32))
                .to(t, hit + 2, hit + 8, pose(4, 11, -7, -.04, .02, 14, -5, wand(-71, 27, 11, 18), palm(-32, -27, -21)));
    }

    private static WizardCastPose well(double t, double hit) {
        return REST.to(t, 0, 6, pose(11, 24, 11, -.25, -.13, -23, 2, wand(-91, 29, 13, 20), palm(-71, -18, -29)))
                .to(t, 5, hit - 3, pose(24, -49, -23, -.37, -.07, 27, -19, wand(-82, 39, 18, 19), palm(-105, 25, -4)))
                .to(t, hit - 5, hit + 1, pose(8, 36, 17, -.34, .17, 7, 34, wand(-89, 21, 11, 50), palm(-61, -44, -26)))
                .to(t, hit, hit + 5, pose(-22, 17, 13, .14, -.18, -32, -4, wand(-75, 29, 25, 32), palm(-33, -12, -31)));
    }

    private static WizardCastPose blink(double t, double vanish) {
        return REST.to(t, 0, vanish - 4, pose(19, 31, 17, .08, -.14, -26, 19, wand(-87, 32, 19, 29), palm(-107, -24, -3)))
                .to(t, vanish - 5, vanish, pose(29, 58, -9, -.24, -.10, -23, -7, wand(-69, -7, 16, 11), palm(-80, 21, -10)))
                .to(t, vanish, vanish + 5, pose(-9, -29, 14, .11, .11, -21, 26, wand(-72, 43, 38, 11), palm(-49, -36, -54)));
    }

    /** Phase one braces in a staggered stance. Solve the trailing angles from the hip shift and the two prints. */
    private WizardCastPose grounded(Move move, double age, double release, boolean leftHanded) {
        if (this == REST) return this;
        double flight = move == Move.FIREBALL ? smoothstep(age / 9) * (1 - smoothstep((age - release) / 6))
                : move == Move.WAYLAY_DASH ? smoothstep((age - release + 2) / 4)
                        * (1 - smoothstep((age - release - WaylayDashSpell.DASH + 1) / 3)) : 0;
        double stamp = move == Move.FAULTLINE ? smoothstep(age / FaultlineSpell.TIMING.aimLock())
                * (1 - smoothstep((age - release + 5) / 5)) : 0;
        // Lead with the wand foot for a lunge. Square up for two-handed lifts and crosscuts.
        double z = advance * .46;
        double step = weight * switch (move) {
            case THORNBITE, GRAVITY_WELL -> -.23;
            case FAULTLINE, METEOR -> -.15;
            case STONE_WALL, SKY_SHEAR, BLINK_RIFT -> .06;
            case SENTRY_BLOOM -> .12;
            default -> .19;
        };
        double left = MathHelper.lerp(flight, Math.toDegrees(Math.asin((z - step) / HIP)), leftLeg);
        double right = MathHelper.lerp(flight, Math.toDegrees(Math.asin((z + step) / HIP)) - 40 * stamp, rightLeg);
        double planted = Math.max(footDepth(left), footDepth(right)) - HIP;
        double y = MathHelper.lerp(flight, planted, Math.max(planted, rise * .5));
        double side = leftHanded ? -1 : 1;
        return new WizardCastPose(pitch * .69, twist * .79 * side, bank * .54 * side * (1 - 1.8 * stamp), y, z,
                leftHanded ? right : left, leftHanded ? left : right, 0, leftHanded ? wand.mirror() : wand,
                leftHanded ? palm.mirror() : palm, skyward, weight);
    }

    public double splay() { return .115 * weight; }

    /** Distance from hip to the lowest corner of a 4×12×4 pixel leg. */
    private double footDepth(double degrees) {
        double angle = Math.toRadians(degrees);
        return (HIP * Math.cos(angle) + .125 * Math.abs(Math.sin(angle))) * Math.cos(splay()) + .125 * Math.sin(splay());
    }

    public static WizardCastPose sample(FirstWizardEntity copy, float delta) {
        if (!copy.isAlive() && copy.inPhaseTwo()) {
            Playback last = COPIES.get(copy);
            double t = copy.deathTime + delta;
            // The last rendered stroke is frozen in Playback. Recoil from it, then fold toward the wound.
            return (last == null ? REST : last.rendered)
                    .to(t, 0, 4, ink(-26, -22, -17, .02, -.12, -22, 28, wand(-85, -31, 22, 37)).look(-18))
                    .to(t, 4, 12, ink(43, 29, 17, -.1, .04, -31, 10, wand(12, -4, 10, 48)).look(19));
        }
        double change = WizardBody.change(copy, delta);
        if (change >= 0 && change < PhaseChange.TELL) {
            COPIES.remove(copy);
            return REST;
        }
        boolean opening = change >= PhaseChange.TELL;
        Move move = opening ? Move.SWEEP : Move.byId(copy.castMove());
        double age = opening ? change - PhaseChange.TELL : copy.castAge(delta);
        double release = opening ? PhaseChange.SWEEP_FROM - PhaseChange.TELL : copy.castRelease();
        double tick = copy.getEntityWorld().getTime() + (double) delta;
        Playback playback = COPIES.computeIfAbsent(copy, unused -> new Playback());
        return playback.sample(copy, delta, tick, move, age, release, opening);
    }

    private static final class Playback {
        private long cast = Long.MIN_VALUE;
        private Move active;
        private int phase;
        private double time = Double.NEGATIVE_INFINITY, changed = Double.NEGATIVE_INFINITY;
        private WizardCastPose outgoing = REST, current = REST, rendered = REST;
        private Vec3d drift = Vec3d.ZERO, drag = Vec3d.ZERO;

        WizardCastPose sample(FirstWizardEntity copy, float delta, double tick, Move move, double age, double release, boolean opening) {
            long next = move == null ? Long.MIN_VALUE : Math.round(tick - age);
            if (tick == time && next == cast && move == active && phase == copy.phase()) return rendered;
            double elapsed = tick - time;
            if (tick < time || tick - time > 21) {
                outgoing = REST;
            } else if (next != cast || move != active) {
                outgoing = current;
                changed = move == null ? tick : next;
            }
            cast = next;
            active = move;
            phase = copy.phase();
            time = tick;
            WizardCastPose target = choreography(move, age, release, opening);
            if (!copy.torn()) target = target.grounded(move, age, release, copy.getMainArm() == Arm.LEFT);
            // A late packet starts directly on the current beat. Only a visible outgoing pose needs a crossfade.
            if (outgoing != REST) {
                double k = smoothstep((tick - changed) / (move == null ? 11 : 5));
                target = outgoing.mix(target, k, k, k);
                if (k >= 1) outgoing = REST;
            }
            current = target;
            // Save the stroke alone for the next interruption. Layer the live drift only once, after the blend.
            rendered = copy.inPhaseTwo() ? hover(copy, delta, elapsed) : current;
            return rendered;
        }

        /** The shoulder pulls the stolen body along. The boots and limp wand catch up a beat later. */
        private WizardCastPose hover(FirstWizardEntity copy, float delta, double elapsed) {
            if (elapsed < 0 || elapsed > 5 || current.weight >= 1) drift = drag = Vec3d.ZERO;
            if (current.weight >= 1) return current;
            // Follow the movement actually drawn on the client. Reject teleports, leaps and corrections.
            Vec3d step = copy.getEntityPos().subtract(copy.getLerpedPos(0)).multiply(1, 0, 1);
            double speed = step.horizontalLength(), full = FirstWizardRules.DRIFT / 20;
            Vec3d travel = active == null && speed < full * 2 ? step.multiply(1 / Math.max(full, speed)) : Vec3d.ZERO;
            double follow = 1 - Math.exp(-Math.clamp(elapsed, 0, 1) / 2.5);
            drift = drift.lerp(travel, follow);
            drag = drag.lerp(drift, follow);

            double yaw = WizardBody.yaw(copy, delta), idle = 1 - current.weight;
            Vec3d forward = WizardBody.forward(yaw), left = WizardBody.left(yaw);
            double lean = drift.dotProduct(forward) * idle, bank = drift.dotProduct(left) * idle;
            double trail = drag.dotProduct(forward) * idle, sway = drag.dotProduct(left) * idle;
            double bob = time * .12 + copy.getId();
            Stroke arm = current.wand;
            Stroke loose = wand(arm.pitch + (-6 + 4 * Math.sin(bob - 1.2)) * idle + 8 * trail,
                    arm.yaw + 6 * idle, arm.roll + (11 + 3 * Math.cos(bob)) * idle + 5 * sway,
                    arm.wrist + (28 + 4 * Math.sin(bob - 1.9)) * idle);
            return new WizardCastPose(current.pitch + 9 * lean, current.twist - 3 * bank, current.bank - 10 * bank,
                    current.rise, current.advance, current.leftLeg + 18 * trail, current.rightLeg + 14 * trail,
                    16 * sway, loose, current.palm, current.skyward, current.weight);
        }
    }

    private Quaternionf rotation() {
        return new Quaternionf().rotationYXZ((float) Math.toRadians(twist), (float) Math.toRadians(pitch), (float) Math.toRadians(bank));
    }

    private double lateral() { return -.19 * Math.sin(Math.toRadians(bank)); }

    /** Where the left side of the posed torso points, in the same facing frame as the skin. */
    Vec3d woundAxis() {
        return new Vec3d(rotation().transform(new Vector3f(1, 0, 0)));
    }

    /** Same hip pivot, order of rotations and translation as the skin matrix. */
    Vec3d point(Vec3d local) {
        if (this == REST) return local;
        Vector3f rotated = rotation().transform(new Vector3f((float) local.x, (float) (local.y - HIP), (float) local.z));
        return new Vec3d(rotated.x + lateral(), rotated.y + HIP + rise, rotated.z + advance);
    }

    public void apply(MatrixStack matrices, float facing) {
        if (this == REST) return;
        matrices.multiply(RotationAxis.POSITIVE_Y.rotation(-facing));
        matrices.translate(lateral(), HIP + rise, advance);
        matrices.multiply(rotation());
        matrices.translate(0, -HIP, 0);
        matrices.multiply(RotationAxis.POSITIVE_Y.rotation(facing));
    }
}
