package com.anton.elementalwands.client.blockink;

import com.anton.elementalwands.entity.firstwizard.FirstWizardRules.Move;
import com.anton.elementalwands.entity.firstwizard.spell.FireballSpell;
import com.anton.elementalwands.entity.firstwizard.spell.HollowPurpleSpell;
import com.anton.elementalwands.entity.firstwizard.spell.BossSpell;
import com.anton.elementalwands.entity.firstwizard.spell.BossSpells;
import com.anton.elementalwands.entity.firstwizard.spell.LeapSpell;
import com.anton.elementalwands.entity.firstwizard.spell.PhaseChange;
import com.anton.elementalwands.entity.firstwizard.spell.SlamSpell;
import com.anton.elementalwands.entity.firstwizard.spell.SweepSpell;
import com.anton.elementalwands.entity.firstwizard.spell.Tendrils;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.Vec3d;
import org.joml.Vector3f;

/** A finished cast and a queued follow-up must both start at the last visible joint, even when the copy moves. */
public final class TendrilRecoveryContract {
    private TendrilRecoveryContract() {}

    public static void run() {
        bodyAttachments();
        sweep(false);
        sweep(true);
        slam();
        leap();
        fireballTailAlignment();
        for (Move move : new Move[]{Move.FIREBALL, Move.HOLLOW_PURPLE}) {
            var clock = move == Move.FIREBALL ? FireballSpell.TIMING : HollowPurpleSpell.TIMING;
            if (WizardCastPose.choreography(move, clock.aimLock(), clock.release(), false).skyward() < .95)
                throw new AssertionError("Clone lost sight of the forming " + move);
        }
        Vec3d high = new Vec3d(1, 73.8, 4), lane = new Vec3d(-1, 0, 0);
        near(HollowPurpleSpell.formingCenter(high, 72, lane, HollowPurpleSpell.TIMING.aimLock()),
                high.add(0, HollowPurpleSpell.FORM_HEIGHT, 0));
        near(HollowPurpleSpell.formingCenter(high, 72, lane, HollowPurpleSpell.TIMING.release()),
                new Vec3d(1, 72 + HollowPurpleSpell.HEIGHT, 4).add(lane.multiply(HollowPurpleSpell.START)));
        var pose = new TendrilRecovery();
        Vec3d forward = new Vec3d(0, 0, 1), left = new Vec3d(1, 0, 0);
        var body = new TendrilFx.Frame(Vec3d.ZERO, Vec3d.ZERO, forward, left, 0, left);
        Vec3d strike = new Vec3d(0, .3, 10), rest = new Vec3d(4, 2, 0);
        int tip = TendrilFx.LINKS - 1;
        pose.begin(30, 30);
        pose.joint(2, tip, body, strike, .36);
        pose.begin(31, -1);
        near(pose.joint(2, tip, body, rest, .11), strike);
        if (Math.abs(pose.width(2, tip) - .36) > .0001) throw new AssertionError("Hammer width reset at cast end");
        pose.begin(36, -1);
        Vec3d between = pose.joint(2, tip, body, rest, .11);
        if (between.z >= strike.z || between.z <= rest.z) throw new AssertionError("Tip skipped its recovery");

        Vec3d socket = new Vec3d(30, 6, 80);
        var blink = new TendrilFx.Frame(socket, socket, left, forward.negate(), 0, forward.negate());
        Vec3d carried = socket.add(blink.out().multiply(between.x)).add(0, between.y, 0).add(blink.fwd().multiply(between.z));
        Vec3d next = socket.add(0, 5, 3);
        pose.begin(37, 0);
        near(pose.joint(2, tip, blink, next, .11), carried);
        pose.begin(45, 8);
        near(pose.joint(2, tip, blink, next, .11), next);
        pose.begin(90, -1);
        near(pose.joint(2, tip, body, rest, .11), rest);
    }

    private static final Vec3d FEET = new Vec3d(-3, 64, 11), FORWARD = new Vec3d(0, 0, 1), LEFT = new Vec3d(1, 0, 0);

    private static TendrilFx.Frame frame(Vec3d feet, WizardCastPose pose) {
        Vec3d lifted = feet.add(0, .9, 0);
        return new TendrilFx.Frame(lifted, lifted.add(pose.point(new Vec3d(WizardBody.WOUND_OUT, WizardBody.WOUND_Y, 0))),
                FORWARD, LEFT, FEET.y, pose.woundAxis());
    }

    private static void sweep(boolean opening) {
        int release = opening ? PhaseChange.SWEEP_FROM - PhaseChange.TELL : SweepSpell.TIMING.release();
        int duration = opening ? PhaseChange.SWEEP : SweepSpell.SWING;
        var target = new TendrilMoves.Target(opening ? LEFT : FORWARD, Vec3d.ZERO, FEET);
        for (double age = release; age <= release + duration; age += .25) {
            var body = frame(FEET, WizardCastPose.choreography(Move.SWEEP, age, release, opening));
            var swing = new TendrilMoves(body, FEET, Move.SWEEP, opening, age, release, release + duration + 8, target);
            double angle = opening ? PhaseChange.angleAt(age + PhaseChange.TELL, 0, SweepSpell.woundSide())
                    : SweepSpell.angleAt(age, Tendrils.angle(FORWARD), SweepSpell.woundSide());
            Vec3d ray = Tendrils.dir(angle);
            if (body.socket().dotProduct(ray) <= 0) throw new AssertionError("Whip crossing through the torso at " + age);
            for (int arm = 0; arm < 3; arm++) {
                var braid = swing.pose(arm);
                for (double s = .625; s <= 1; s += .125) {
                    Vec3d at = swing.point(braid, arm, s).subtract(FEET);
                    double lateral = at.x * ray.z - at.z * ray.x;
                    if (Math.abs(lateral) > Tendrils.THICK || at.y > Tendrils.CLEAR || at.y < 0)
                        throw new AssertionError("Sweep escaped its low hit area at " + age + ": " + at);
                    if (s == 1 && Math.abs(at.dotProduct(ray) - Tendrils.REACH) > .01)
                        throw new AssertionError("Whip tip disagrees with server angle at " + age);
                }
            }
        }
        if (!opening) {
            int finish = SweepSpell.TIMING.free() - 1;
            var pose = WizardCastPose.choreography(Move.SWEEP, finish, release, false);
            var swing = new TendrilMoves(frame(FEET, pose), FEET, Move.SWEEP, false, finish, release, finish + 1, target);
            Vec3d tip = swing.pose(0).tip().subtract(FEET);
            if (tip.y < 2 || tip.z > -2 || pose.woundAxis().z > 0)
                throw new AssertionError("Sweep should return behind the raised shoulder");
        }
    }

    private static void slam() {
        int hit = SlamSpell.TIMING.release();
        for (double distance : new double[]{4, SlamSpell.LENGTH}) {
            Vec3d end = FEET.add(FORWARD.multiply(distance));
            var target = new TendrilMoves.Target(FORWARD, end, FEET);
            for (int age = hit - 1; age <= hit + 2; age++) {
                var body = frame(FEET, WizardCastPose.choreography(Move.SLAM, age, hit, false));
                var slam = new TendrilMoves(body, FEET, Move.SLAM, false, age, hit, SlamSpell.TIMING.free(), target);
                Vec3d tip = slam.pose(0).tip();
                if (age < hit && tip.y < FEET.y + 1.5) throw new AssertionError("Hammer lands early");
                if (age >= hit && tip.distanceTo(end) > .5) throw new AssertionError("Hammer lost its locked endpoint");
            }
        }
    }

    private static void leap() {
        int launch = LeapSpell.TIMING.release();
        Vec3d aim = new Vec3d(.8, 0, .6);
        for (double distance : new double[]{Move.LEAP.near, LeapSpell.RANGE}) {
            Vec3d landing = FEET.add(aim.multiply(distance));
            var target = new TendrilMoves.Target(aim, FEET, landing);
            for (double age = launch - 2; age <= LeapSpell.lands() + 2; age += .25) {
                Vec3d feet = LeapSpell.arc(FEET, landing, Math.clamp((age - launch) / LeapSpell.FLIGHT, 0, 1));
                var body = frame(feet, WizardCastPose.choreography(Move.LEAP, age, launch, false));
                var leap = new TendrilMoves(body, feet, Move.LEAP, false, age, launch, LeapSpell.TIMING.free(), target);
                for (int arm = 0; arm < 3; arm++) {
                    Vec3d tip = leap.point(leap.pose(arm), arm, 1);
                    if (tip.distanceTo(feet) > 6.5) throw new AssertionError("Leap stretched a claw at " + age);
                    if (age > launch && age < LeapSpell.lands()) continue;
                    double radius = age <= launch ? TendrilMoves.plantRadius(arm) : LeapSpell.RADIUS;
                    Vec3d contact = feet.add(TendrilMoves.leapRay(aim, arm).multiply(radius));
                    if (tip.distanceTo(contact) > .12) throw new AssertionError("Claw slid off its print at " + age);
                }
            }
        }
    }

    private static void bodyAttachments() {
        Vec3d socket = new Vec3d(WizardBody.WOUND_OUT, WizardBody.WOUND_Y, 0);
        for (BossSpell spell : BossSpells.ALL) {
            int release = spell.timing().release();
            WizardCastPose cast = WizardCastPose.choreography(spell.move(), release, release, false);
            if (cast.point(socket).squaredDistanceTo(socket) < .001 || Math.abs(cast.leftLeg() - cast.rightLeg()) < 1)
                throw new AssertionError("Missing body or leg movement at release for " + spell.move());
            for (float yaw : new float[]{0, 1.1f, -2.6f}) {
                Vec3d left = WizardBody.left(yaw), forward = WizardBody.forward(yaw);
                var skin = new MatrixStack();
                cast.apply(skin, yaw);
                Vec3d base = left.multiply(socket.x).add(0, socket.y, 0).add(forward.multiply(socket.z));
                Vector3f drawn = skin.peek().getPositionMatrix().transformPosition(base.toVector3f());
                Vec3d posed = cast.point(socket);
                Vec3d ink = left.multiply(posed.x).add(0, posed.y, 0).add(forward.multiply(posed.z));
                near(new Vec3d(drawn), ink);
            }
        }
    }

    private static void fireballTailAlignment() {
        Vec3d center = new Vec3d(3, 66, -5);
        Vec3d[] velocities = {new Vec3d(0, 0, -1), new Vec3d(1, -.3, 0), new Vec3d(-.6, -.5, .7),
                new Vec3d(.2, .9, -.4), new Vec3d(0, 1, 0), new Vec3d(0, -1, 0)};
        double radius = FireballSpell.RADIUS;
        for (Vec3d vel : velocities) {
            Vec3d expectedBack = vel.normalize().multiply(-1);
            Vec3d back = FireballFx.flightBack(vel);
            if (back == null) throw new AssertionError("Expected non-null flightBack for " + vel);
            near(back, expectedBack);
            for (double spin : new double[]{0, 1.3, 2.7, 4.9}) {
                Vec3d sum = Vec3d.ZERO;
                for (int i = 0; i < 14; i++) {
                    Vec3d radial = FireballFx.tongueRadial(i, 14, back, spin);
                    Vec3d root = FireballFx.tongueRoot(center, radial, radius);
                    if (Math.abs(root.distanceTo(center) - radius * .35) > 1e-6)
                        throw new AssertionError("Fireball tongue root left the 0.35*r shell: " + root);
                    Vec3d dir = FireballFx.tongueDir(radial, back);
                    if (dir.dotProduct(expectedBack) < .55)
                        throw new AssertionError("Fireball tongue drifted off the tail for vel=" + vel + " spin=" + spin + ": " + dir);
                    sum = sum.add(dir);
                }
                if (sum.normalize().dotProduct(expectedBack) < .99)
                    throw new AssertionError("Fireball tail is not aligned behind vel=" + vel + " spin=" + spin + ": " + sum.normalize());
            }
        }
        // Forming / stationary (null, zero, and near-zero velocity): tongues stay outward and balanced around the sphere.
        for (Vec3d still : new Vec3d[]{null, Vec3d.ZERO, new Vec3d(1e-4, -1e-4, 1e-4)}) {
            Vec3d back = FireballFx.flightBack(still);
            if (back != null) throw new AssertionError("Expected null flightBack for stationary vel=" + still + ", got " + back);
            for (double spin : new double[]{0, 2.1}) {
                Vec3d sum = Vec3d.ZERO;
                for (int i = 0; i < 14; i++) {
                    Vec3d radial = FireballFx.tongueRadial(i, 14, back, spin);
                    Vec3d root = FireballFx.tongueRoot(center, radial, radius);
                    if (Math.abs(root.distanceTo(center) - radius * .35) > 1e-6)
                        throw new AssertionError("Forming fireball tongue root left the 0.35*r shell: " + root);
                    Vec3d dir = FireballFx.tongueDir(radial, back);
                    near(dir, radial);
                    sum = sum.add(dir);
                }
                if (sum.length() > .5)
                    throw new AssertionError("Forming fireball tongues are not balanced around the sphere: " + sum);
            }
        }
    }

    private static void near(Vec3d actual, Vec3d expected) {
        if (actual.squaredDistanceTo(expected) > 1e-8)
            throw new AssertionError("Expected joint at " + expected + ", got " + actual);
    }
}
