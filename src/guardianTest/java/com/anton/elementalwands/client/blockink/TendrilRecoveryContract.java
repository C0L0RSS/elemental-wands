package com.anton.elementalwands.client.blockink;

import com.anton.elementalwands.client.BossIntroCamera.Pose;
import com.anton.elementalwands.client.FirstWizardChangeClient;
import com.anton.elementalwands.entity.firstwizard.FirstWizardChangeTrack;
import com.anton.elementalwands.entity.firstwizard.FirstWizardRules.Move;
import com.anton.elementalwands.entity.firstwizard.spell.FireballSpell;
import com.anton.elementalwands.entity.firstwizard.spell.HollowPurpleSpell;
import com.anton.elementalwands.entity.firstwizard.spell.BossSpell;
import com.anton.elementalwands.entity.firstwizard.spell.BossSpells;
import com.anton.elementalwands.entity.firstwizard.spell.LeapSpell;
import com.anton.elementalwands.entity.firstwizard.spell.PhaseChange;
import com.anton.elementalwands.entity.firstwizard.spell.SkyShearSpell;
import com.anton.elementalwands.entity.firstwizard.spell.SlamSpell;
import com.anton.elementalwands.entity.firstwizard.spell.SweepSpell;
import com.anton.elementalwands.entity.firstwizard.spell.Tendrils;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.Vec3d;
import org.joml.Vector3f;

/** A finished cast and a queued follow-up must both start at the last visible joint, even when the copy moves. */
public final class TendrilRecoveryContract {
    // Include every square joint and the bends between them when checking the continuous motion.
    private static final int SAMPLES = 5 * TendrilFx.LINKS;

    private TendrilRecoveryContract() {}

    public static void run() {
        bodyAttachments();
        cameraReturn();
        squareLinks();
        limbContinuity();
        trailHistory();
        trailFlecks();
        spellContacts();
        sweep(false);
        sweep(true);
        slam();
        leap();
        fireballTailAlignment();
        if (MeteorFx.debrisScale(FORWARD, Vec3d.ZERO) != 0
                || MeteorFx.debrisScale(FORWARD, FORWARD.multiply(5)) > .15
                || MeteorFx.debrisScale(FORWARD, LEFT.multiply(5)) < .99
                || MeteorFx.debrisScale(FORWARD, FORWARD.multiply(10)) != 1)
            throw new AssertionError("Meteor debris should clear close sights and keep its distant silhouette");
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
        var body = new TendrilFx.Frame(Vec3d.ZERO, forward, left, 0, left);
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
        var blink = new TendrilFx.Frame(socket, left, forward.negate(), 0, forward.negate());
        Vec3d carried = socket.add(blink.out().multiply(between.x)).add(0, between.y, 0).add(blink.fwd().multiply(between.z));
        Vec3d next = socket.add(0, 5, 3);
        pose.begin(37, 0);
        near(pose.joint(2, tip, blink, next, .11), carried);
        pose.begin(45, 8);
        near(pose.joint(2, tip, blink, next, .11), next);
        // On defeat a final recoil starts from the actual last elbow, even if the copy just turned or blinked.
        pose.pose(blink, 2, .42);
        near(pose.body().wound().add(pose.offset(2, tip)), next);
        if (pose.roll(2) != .42) throw new AssertionError("Lost the orientation of the last stroke");
        // Skip the windup of the next follow-up, as with a late packet. The host and spell
        // are already at the grip beat. Don't replay the arm's blend from the beginning.
        pose.begin(46, -1);
        near(pose.joint(2, tip, blink, carried, .11), next);
        pose.begin(58, 8);
        near(pose.joint(2, tip, body, strike, .36), strike);
        if (Math.abs(pose.width(2, tip) - .36) > .0001) throw new AssertionError("Late cast restarted the limb blend");
        pose.begin(90, -1);
        near(pose.joint(2, tip, body, rest, .11), rest);
    }

    private static final Vec3d FEET = new Vec3d(-3, 64, 11), FORWARD = new Vec3d(0, 0, 1), LEFT = new Vec3d(1, 0, 0);

    /** Check the full circle, including a watcher opposite the shot, near the body and across the arena. */
    private static void cameraReturn() {
        var scene = FirstWizardChangeTrack.get().scene();
        int t = PhaseChange.RETURN;
        var shot = new Pose(FEET.add(scene.eye(t)), scene.yaw(t), scene.pitch(t));
        for (int i = -12; i <= 12; i++) for (double r : new double[]{1.6, 6, 42}) {
            double heading = Math.toRadians(15 * i);
            var eyes = new Pose(FEET.add(r * Math.sin(heading), 1.62, -r * Math.cos(heading)), 15 * i, 5);
            for (int j = 0; j <= 80; j++) {
                var view = FirstWizardChangeClient.returnView(FEET, shot, eyes, j / 80.);
                Vec3d radial = view.pos().subtract(FEET);
                if (radial.horizontalLength() < Math.min(r, scene.eye(t).horizontalLength()) - .001)
                    throw new AssertionError("Camera flew into the copy during the return");
                double facing = Math.toDegrees(Math.atan2(radial.x, -radial.z));
                if (!(Math.abs(net.minecraft.util.math.MathHelper.wrapDegrees(view.yaw() - facing)) < 15))
                    throw new AssertionError("Camera lost the copy during the return");
                if (j == 0) near(view.pos(), shot.pos());
                if (j == 80) near(view.pos(), eyes.pos());
            }
            // Facing the avatar in F5, a tiny change in camera yaw can cross the wrap boundary.
            // Neither the side chosen for the turn nor the endpoint should jump.
            var front = new Pose(eyes.pos(), eyes.yaw() + 179.99f, -5);
            var past = new Pose(eyes.pos(), eyes.yaw() - 179.99f, -5);
            var mid = FirstWizardChangeClient.returnView(FEET, shot, front, .5);
            var crossed = FirstWizardChangeClient.returnView(FEET, shot, past, .5);
            if (Math.abs(net.minecraft.util.math.MathHelper.wrapDegrees(mid.yaw() - crossed.yaw())) > .05)
                throw new AssertionError("Front camera changed direction during handback");
            var last = FirstWizardChangeClient.returnView(FEET, shot, front, .9999);
            if (Math.abs(net.minecraft.util.math.MathHelper.wrapDegrees(last.yaw() - front.yaw())) > .05)
                throw new AssertionError("Handback cut away from the front camera");
        }
    }

    /** Trails use the same short history at 20 and 160 FPS. Never paint a streak across a cut. */
    private static void trailHistory() {
        for (double frame : new double[] {1, .125}) {
            var trail = new TendrilTrail();
            for (double t = 0; t <= 8; t += frame) {
                var edge = FEET.add(0, 1, t);
                trail.sample(t, edge, edge.add(LEFT));
                trail.sample(t, edge, edge.add(LEFT)); // drawing the same time twice
                if (trail.samples() > 8) throw new AssertionError("Unbounded tip trail");
            }
            if (trail.samples() != 8) throw new AssertionError("Frame-dependent tip trail");
            trail.sample(9, FEET, FEET.add(LEFT));
            if (trail.samples() != 1) throw new AssertionError("Trail across teleport");
            trail.flecks(1, p -> { throw new AssertionError("Ink left across teleport"); });
            for (double reset : new double[] {15, 3}) {
                trail.sample(reset, FEET, FEET.add(LEFT));
                if (trail.samples() != 1) throw new AssertionError("Trail across time discontinuity");
                trail.sample(reset + .5, FEET, FEET.add(LEFT));
                if (trail.samples() != 3) throw new AssertionError("Trail never resumed");
            }
        }
    }

    private static List<TendrilTrail.Fleck> stroke(double speed, double frame) {
        var trail = new TendrilTrail();
        for (double t = 0; t <= 2; t += frame) {
            Vec3d at = FEET.add(0, 0, (t - 2) * speed);
            trail.sample(t, at, at.add(LEFT));
        }
        var ink = new ArrayList<TendrilTrail.Fleck>();
        trail.flecks(1, ink::add);
        return ink;
    }

    private static void trailFlecks() {
        var fast = stroke(4, 1);
        var smooth = stroke(4, .125);
        var slow = stroke(.5, 1);
        if (fast.size() != 5 || smooth.size() != fast.size() || slow.isEmpty() || slow.size() >= fast.size()
                || !stroke(.1, .125).isEmpty())
            throw new AssertionError("Ink should break up with speed and disappear at rest");
        double end = .2, alpha = 1;
        for (int i = 0; i < fast.size(); i++) {
            var mark = fast.get(i);
            near(mark.centre(), smooth.get(i).centre());
            near(mark.direction(), FORWARD.negate());
            double back = FEET.z - mark.centre().z;
            if (!(back - mark.length() * .5 > end && mark.length() <= .3 && mark.width() <= .12
                    && mark.alpha() > 0 && mark.alpha() < alpha))
                throw new AssertionError("Trail covered the tip or joined into a solid blade");
            end = back + mark.length() * .5;
            alpha = mark.alpha();
        }
        if (end > 2 || slow.getFirst().alpha() >= fast.getFirst().alpha())
            throw new AssertionError("Ink should fade within two blocks of the moving tip");

        var bend = new TendrilTrail();
        bend.sample(0, FEET.add(LEFT.multiply(2)), FEET);
        bend.sample(1, FEET, FEET.add(LEFT));
        bend.sample(1.5, FEET.add(FORWARD), FEET);
        var turn = new ArrayList<TendrilTrail.Fleck>();
        bend.flecks(1, turn::add);
        near(turn.getFirst().direction(), FORWARD.negate());
        near(turn.getLast().direction(), LEFT);
    }

    private static TendrilFx.Frame frame(Vec3d feet, WizardCastPose pose) {
        Vec3d lifted = feet.add(0, .9, 0);
        return new TendrilFx.Frame(lifted.add(pose.point(new Vec3d(WizardBody.WOUND_OUT, WizardBody.WOUND_Y, 0))),
                FORWARD, LEFT, FEET.y, pose.woundAxis());
    }

    private static void squareLinks() {
        var rest = new TendrilRest();
        if (TendrilFx.LINKS != 8) throw new AssertionError("Expected eight square links per arm");
        for (int link = 0; link < TendrilFx.LINKS; link++) {
            double expected = .3725 - .035 * link;
            if (!(Math.abs(TendrilSkin.width(rest, link) - expected) < 1e-9))
                throw new AssertionError("Unexpected taper on link " + link);
        }
    }

    /** Play every release at sub-tick resolution, including the frames before its effect entity arrives. */
    private static void limbContinuity() {
        for (BossSpell spell : BossSpells.ALL) {
            Move move = spell.move();
            int release = spell.timing().release(), free = spell.timing().free();
            for (double t = 0; t <= free; t += .5) {
                var body = frame(FEET, WizardCastPose.choreography(move, t, release, false));
                var cast = new TendrilMoves(body, FEET, move, false, t, release, free, null);
                for (int i = 0; i < 3; i++) {
                    var shape = cast.pose(i);
                    var glow = cast.glint(i);
                    if (glow != null && (!Double.isFinite(glow.point().lengthSquared())
                            || !(glow.strength() >= 0 && glow.strength() <= 1)))
                        throw new AssertionError("Invalid reflection for " + move + " at tick " + t);
                    near(cast.point(shape, i, 0), body.wound());
                    Vec3d bow = cast.gather(i);
                    near(TendrilMoves.gatherPoint(body.wound(), body.wound(), bow, 0, .5), body.wound());
                    near(TendrilMoves.gatherPoint(FEET, shape.tip(), bow, 1, 0), FEET);
                    near(TendrilMoves.gatherPoint(FEET, shape.tip(), bow, 1, 1), shape.tip());
                    if (move != Move.SLAM && move != Move.SWEEP) near(cast.point(shape, i, 1), shape.tip());
                    Vec3d point = body.wound();
                    for (int j = 1; j <= SAMPLES; j++) {
                        double s = j / (double) SAMPLES;
                        Vec3d next = cast.point(shape, i, s);
                        double brightness = cast.charge(i, s);
                        if (!Double.isFinite(point.squaredDistanceTo(next)) || !(brightness >= 0 && brightness <= 1)
                                || !(cast.thickness(s) > 0))
                            throw new AssertionError("Invalid " + move + " link at tick " + t + ", arm " + i + ", joint " + j);
                        point = next;
                    }
                }
            }
        }
        // Turn a square through vertical and through a complete loop. Its edge must never flip or collapse.
        Vec3d up = new Vec3d(0, 1, 0), side = up, before = FORWARD;
        for (int i = 1; i <= 64; i++) {
            double angle = i * Math.PI / 32;
            Vec3d axis = new Vec3d(0, Math.sin(angle), Math.cos(angle));
            Vec3d next = TendrilSkin.transport(side, before, axis);
            near(next, new Vec3d(0, Math.cos(angle), -Math.sin(angle)));
            side = next;
            before = axis;
        }
        near(TendrilSkin.transport(up, FORWARD, FORWARD.negate()), up);
    }

    /** A projectile can leave an actual grip only if both meshes use that point on the same tick. */
    private static void spellContacts() {
        for (Move move : new Move[]{Move.STONE_WALL, Move.FAULTLINE, Move.THORNBITE, Move.SENTRY_BLOOM,
                Move.SKY_SHEAR, Move.FLAME, Move.HOLLOW_PURPLE}) {
            var clock = BossSpells.get(move).timing();
            Vec3d axis = move == Move.STONE_WALL ? LEFT : FORWARD;
            var target = new TendrilMoves.Target(axis, FEET, FEET);
            double from = switch (move) {
                case STONE_WALL, FAULTLINE -> 8;
                case FLAME -> clock.release();
                default -> 12;
            };
            double to = switch (move) {
                case STONE_WALL -> StoneFx.SHOVE;
                case SKY_SHEAR -> SkyShearSpell.leaves(2);
                case FLAME -> clock.free() - 6;
                case HOLLOW_PURPLE -> clock.aimLock() - 6;
                default -> clock.release();
            };
            for (double age = from; age <= to; age += .5) {
                var body = frame(FEET, WizardCastPose.choreography(move, age, clock.release(), false));
                var cast = new TendrilMoves(body, FEET, move, false, age, clock.release(), clock.free(), target);
                for (int i = 0; i < 3; i++) {
                    Vec3d tip = cast.point(cast.pose(i), i, 1);
                    if (cast.weight(i, 1) < .999) throw new AssertionError(move + " grip late, arm " + i);
                    switch (move) {
                        case STONE_WALL -> near(tip, StoneFx.wallGrip(FEET, LEFT, i, age));
                        case FAULTLINE -> near(tip, StoneFx.toothGrip(FEET, FORWARD, i, age));
                        case THORNBITE -> near(tip, ThornbiteFx.jawGrip(FEET, FORWARD, i, age));
                        case SENTRY_BLOOM -> near(tip, SentryBloomFx.budGrip(FEET, FORWARD, i, age));
                        case SKY_SHEAR -> {
                            if (age <= SkyShearSpell.leaves(i)) near(tip, SkyShearFx.grip(FEET, FORWARD, i, age));
                        }
                        case FLAME -> { if (i == 2) near(tip, TendrilMoves.flameMouth(FEET, FORWARD)); }
                        case HOLLOW_PURPLE -> {
                            if (i == 2) continue;
                            Vec3d center = HollowPurpleSpell.formingCenter(FEET, FEET.y, FORWARD, age);
                            Vec3d star = HollowPurpleFx.starPosition(center, FORWARD, age, i);
                            if (tip.y >= star.y || tip.distanceTo(star) > .8)
                                throw new AssertionError("Star left its cradle at " + age);
                            near(star, cast.glint(i).point());
                        }
                    }
                }
            }
        }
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
                for (int j = SAMPLES / 2; j <= SAMPLES; j++) {
                    double s = j / (double) SAMPLES;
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
        // A partner behind the copy becomes the target. The early lift follows the still turning
        // body, while every bound tip must finish on the actual shaft even if the skin is a tick late.
        for (Vec3d aim : new Vec3d[]{FORWARD.negate(), new Vec3d(.8, 0, -.6)}) {
            Vec3d end = FEET.add(aim.multiply(SlamSpell.LENGTH));
            var target = new TendrilMoves.Target(aim, end, FEET);
            int free = SlamSpell.TIMING.free();
            for (int age : new int[]{8, SlamSpell.TIMING.aimLock(), hit}) {
                var body = frame(FEET, WizardCastPose.choreography(Move.SLAM, age, hit, false));
                var turning = new TendrilMoves(body, FEET, Move.SLAM, false, age, hit, free, target);
                var straight = new TendrilMoves(body, FEET, Move.SLAM, false, age, hit, free, null);
                for (int arm = 0; arm < 3; arm++) {
                    var tip = turning.pose(arm).tip();
                    if (age < hit) near(tip, straight.pose(arm).tip());
                    else near(tip, end.add(0, .45, 0));
                }
            }
        }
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
        if (!(actual.squaredDistanceTo(expected) <= 1e-8))
            throw new AssertionError("Expected joint at " + expected + ", got " + actual);
    }
}
