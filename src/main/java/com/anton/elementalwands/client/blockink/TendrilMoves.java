package com.anton.elementalwands.client.blockink;

import static com.anton.elementalwands.client.blockfire.BlockFireKit.*;

import com.anton.elementalwands.entity.firstwizard.FirstWizardEffectEntity;
import com.anton.elementalwands.entity.firstwizard.FirstWizardEntity;
import com.anton.elementalwands.entity.firstwizard.FirstWizardRules.Move;
import com.anton.elementalwands.entity.firstwizard.spell.*;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.Vec3d;

/** Cast choreography in world space. Both windup and contact can be sampled directly from the server's cast clock. */
final class TendrilMoves {
    /** Four hinged spans, each drawn as two successively smaller blocks. */
    record Shape(Vec3d shoulder, Vec3d elbow, Vec3d wrist, Vec3d tip) {
        Vec3d point(Vec3d root, double s) {
            double part = s * 4;
            if (part <= 1) return root.lerp(shoulder, part);
            if (part <= 2) return shoulder.lerp(elbow, part - 1);
            if (part <= 3) return elbow.lerp(wrist, part - 2);
            return wrist.lerp(tip, part - 3);
        }
        Shape toward(Shape other, double k) {
            return new Shape(shoulder.lerp(other.shoulder, k), elbow.lerp(other.elbow, k),
                    wrist.lerp(other.wrist, k), tip.lerp(other.tip, k));
        }
    }

    private final TendrilFx.Frame body;
    private final Vec3d feet, forward, left;
    private final Move move;
    private final boolean fullSweep;
    private final double age, release, free;
    record Target(Vec3d dir, Vec3d auxPoint, Vec3d position) {}
    private final Target effect;

    static TendrilMoves sample(InkFrame f, FirstWizardEntity copy, TendrilFx.Frame body, double change) {
        boolean fullSweep = change >= PhaseChange.TELL;
        Move move = fullSweep ? Move.SWEEP : Move.byId(copy.castMove());
        double age = fullSweep ? change - PhaseChange.TELL : copy.castAge(f.delta());
        int release = fullSweep ? PhaseChange.SWEEP_FROM - PhaseChange.TELL : copy.castRelease();
        int free = fullSweep ? PhaseChange.TIMING.free() - PhaseChange.TELL : copy.castFree();

        // Only these moves need a world-space target independent of where the drawn skin is looking.
        String kind = fullSweep ? PhaseChange.RING_KIND : move == null ? null : switch (move) {
            case SLAM, SWEEP, LEAP, FLAME, WAYLAY_DASH, FAULTLINE, STONE_WALL -> move.id;
            case HOLLOW_PURPLE -> HollowPurpleSpell.LANE_KIND;
            default -> null;
        };
        FirstWizardEffectEntity fx = kind == null ? null : current(f, copy, kind, age);
        Target target = null;
        if (fx != null && (move != Move.LEAP || fx.stage() >= 1)) {
            target = new Target(move == Move.LEAP ? leapForward(fx) : fx.dir(), fx.auxPoint(), fx.getEntityPos());
        }
        return new TendrilMoves(body, copy.getLerpedPos(f.delta()), move, fullSweep, age, release, free, target);
    }

    TendrilMoves(TendrilFx.Frame body, Vec3d feet, Move move, boolean fullSweep,
                 double age, double release, double free, Target effect) {
        this.body = body;
        this.feet = feet;
        this.move = move;
        this.fullSweep = fullSweep;
        this.age = age;
        this.release = release;
        this.free = free;
        this.effect = effect;
        Vec3d aim = body.fwd();
        if (effect != null && move != Move.STONE_WALL) {
            Vec3d dir = effect.dir().multiply(1, 0, 1);
            if (dir.lengthSquared() > .001) {
                if (!fullSweep && (move == Move.SWEEP || move == Move.LEAP)) {
                    // A lead or a circling target can put the lock to one side of the tracking pose.
                    int lock = move == Move.LEAP ? LeapSpell.TIMING.aimLock() : SweepSpell.TIMING.aimLock();
                    double delta = Tendrils.wrap(Tendrils.angle(dir) - Tendrils.angle(aim));
                    aim = Tendrils.dir(Tendrils.angle(aim) + delta * smoothstep((age - lock) / 3));
                } else aim = dir.normalize();
            }
        }
        forward = aim;
        left = new Vec3d(aim.z, 0, -aim.x);
    }

    private static FirstWizardEffectEntity current(InkFrame f, FirstWizardEntity copy, String kind, double age) {
        for (Entity entity : f.world().getEntities()) {
            if (entity instanceof FirstWizardEffectEntity fx && fx.ownerId() == copy.getId() && !fx.isRemoved()
                    && fx.kind().equals(kind) && Math.abs(fx.age(f.delta()) - age) < 2) return fx;
        }
        return null;
    }

    double age() { return move == null ? -1 : age; }

    double weight(int arm, double s) {
        // The socket sets off first. Stay committed throughout contact; the tips can finish recovering after free.
        return smoothstep(age / (5 + arm * .65 + s * 4));
    }

    /** A narrow flash travels along the black links, then lingers at the tip through release. */
    double charge(int arm, double s) {
        if (move == null || age < 0) return 0;
        double commit = switch (move) {
            case SKY_SHEAR -> SkyShearSpell.leaves(arm);
            case SLAM -> SlamSpell.TIMING.aimLock();
            case HOLLOW_PURPLE -> HollowPurpleSpell.TIMING.aimLock();
            default -> release;
        };
        double load = clamp(age / Math.max(1, commit - 4));
        double pulse = 1 - smoothstep(Math.abs(load - s) / .20);
        double tip = smoothstep((s - .80) / .20) * smoothstep((load - .68) / .30);
        return Math.max(pulse, tip) * weight(arm, s) * smoothstep((free - age) / 6);
    }

    Shape pose(int arm) {
        if (move == null || age < 0) return null;
        return switch (move) {
            case SLAM -> slam();
            case SWEEP -> sweep();
            case LEAP -> leap(arm);
            case FLAME -> flame(arm);
            case HOLLOW_PURPLE -> purple(arm);
            case SKY_SHEAR -> shear(arm);
            case FIREBALL -> fireball(arm);
            case METEOR -> meteor(arm);
            case SENTRY_BLOOM -> bloom(arm);
            case GRAVITY_WELL -> well(arm);
            case FAULTLINE -> faultline(arm);
            case STONE_WALL -> wall(arm);
            case WAYLAY_DASH -> dash(arm);
            case THORNBITE -> bite(arm);
            case BLINK_RIFT -> rift(arm);
        };
    }

    /** A point relative to the entity's feet, facing the cast's aim. */
    private Vec3d p(double out, double up, double ahead) {
        return feet.add(left.multiply(out)).add(0, up, 0).add(forward.multiply(ahead));
    }

    private Shape shape(int arm, Vec3d elbow, Vec3d wrist, Vec3d tip) {
        Vec3d out = move == Move.LEAP ? body.socket() : body.out();
        Vec3d shoulder = body.wound().add(out.multiply(.68 + arm * .07))
                .add(0, (arm - 1) * .34, 0).add(body.fwd().multiply((1 - arm) * .23));
        return new Shape(shoulder, elbow, wrist, tip);
    }

    double thickness(double s) {
        if (move == Move.SLAM)
            return 1 + 1.65 * smoothstep((s - .65) / .28) * smoothstep(age / SlamSpell.TIMING.aimLock())
                    * (1 - smoothstep((age - release - 2) / 11));
        return 1;
    }

    /** Centre of the three-strand hammer. The elbow leads the fall; the tips meet the locked endpoint together. */
    private Shape slam() {
        Vec3d end = effect == null ? p(0, 0, SlamSpell.LENGTH) : effect.auxPoint();
        Vec3d shaft = end.subtract(feet).multiply(1, 0, 1);
        double lift = smoothstep(age / SlamSpell.TIMING.aimLock());
        double recoil = beat(release + 2, 10);
        Vec3d shoulder = body.wound().add(body.socket().multiply(.46)).add(0, .55 - .82 * beat(release - 7, 7) + .48 * recoil, 0);
        Vec3d elbow = p(1.9 - lift, 3.4 + lift * 1.1, -.8)
                .lerp(feet.add(shaft.multiply(.24 - .07 * recoil)).add(0, .58 + 1.5 * recoil, 0), beat(release - 8, 8));
        Vec3d wrist = p(2.7 - lift * 2, 4.1 + lift * 1.7, -.15)
                .lerp(feet.add(shaft.multiply(.65 - .22 * recoil)).add(0, .38 + 2.1 * recoil, 0), beat(release - 7, 7));
        // Whip the end over the elbow. It should still be falling fast in the last frame before contact.
        double fall = clamp((age - release + 6) / 6);
        double height = lerp(3.5 + 2.8 * lift, .39 + recoil, fall * fall * fall);
        Vec3d tip = p(3.2 - lift * 3, 0, 2.1).lerp(end.subtract(shaft.multiply(.37 * recoil)), smoothstep(fall))
                .add(0, height, 0);
        return new Shape(shoulder, elbow, wrist, tip);
    }

    private double sweepAngle() {
        double angle = Tendrils.angle(forward);
        if (fullSweep) {
            double start = effect == null ? angle - Math.PI / 2 : angle;
            return PhaseChange.angleAt(age + PhaseChange.TELL, start, SweepSpell.woundSide());
        }
        return SweepSpell.angleAt(age, angle, SweepSpell.woundSide());
    }

    private double contactEnd() {
        if (move == Move.SLAM) return release;
        return release + (fullSweep ? PhaseChange.SWEEP : SweepSpell.SWING);
    }

    private Vec3d whipRay() {
        // On the shorter stroke the raised strands keep circling behind the copy to return to its left.
        double coast = (fullSweep ? .38 : Math.PI / 2) * beat(contactEnd(), 8);
        return Tendrils.dir(sweepAngle() + SweepSpell.woundSide() * coast);
    }

    private Shape sweep() {
        double load = beat(3, release - 5);
        double withdraw = beat(contactEnd(), 6);
        Vec3d ray = whipRay();
        Vec3d side = new Vec3d(ray.z, 0, -ray.x);
        double curl = 1 - load + withdraw;
        Vec3d shoulder = body.wound().add(body.socket().multiply(.40)).add(ray.multiply(.34)).add(0, -.33, 0);
        // Unroll from the shoulder. The low, straight part starts at INNER exactly when it can hit.
        return new Shape(shoulder, feet.add(ray.multiply(Tendrils.INNER)).add(0, .39 + 1.45 * curl, 0),
                feet.add(ray.multiply(Tendrils.REACH * (.60 - .25 * curl))).add(side.multiply(.74 * (1 - load))).add(0, .33 + 1.95 * curl, 0),
                feet.add(ray.multiply(Tendrils.REACH * (.43 + .57 * load - .50 * withdraw)))
                        .add(side.multiply(2.1 * (1 - load) - 1.25 * withdraw)).add(0, .27 + 2.35 * curl, 0));
    }

    /** Wrap three visibly separate square strands around the same strike, with a moving shoulder-to-tip twist. */
    Vec3d point(Shape shape, int arm, double s) {
        Vec3d root = body.wound(), center = shape.point(root, s);
        if (move != Move.SLAM && move != Move.SWEEP) {
            // Tension travels through the supporting joints, leaving the authored socket and spell contact tip exact.
            double bend = Math.sin(Math.PI * s);
            double wave = age * .22 + arm * TAU / 3 - 3.8 * s;
            return center.add(body.out().multiply(.30 * bend * Math.sin(wave)))
                    .add(0, .22 * bend * Math.cos(wave), 0);
        }
        double tie = smoothstep((age - s * 3 - arm * .55) / (release - 9));
        double peel = smoothstep((age - contactEnd() - 1 - 3 * s) / 11);
        double turns = arm / 3.0 + s * (.50 + .68 * tie) + .32 * tie - .30 * peel;
        double radius = (.14 + .19 * (1 - s) + .65 * (1 - tie) + .66 * peel) * smoothstep(s / .26);
        if (move == Move.SLAM) radius += .11 * smoothstep((s - .65) / .30) * tie * (1 - peel);
        Vec3d guide = left;
        if (move == Move.SWEEP) {
            Vec3d ray = whipRay();
            guide = new Vec3d(ray.z, 0, -ray.x);
        }
        // A transverse frame tied to the swing plane keeps the strands from flipping as the hammer passes vertical.
        Vec3d tangent = shape.point(root, Math.min(1, s + .06)).subtract(shape.point(root, s - .06)).normalize();
        // Let the wrap pinch where the tangent comes parallel to the guide instead of flipping the whole braid.
        Vec3d normal = tangent.crossProduct(guide);
        Vec3d across = normal.crossProduct(tangent);
        return center.add(across.multiply(radius * Math.cos(TAU * turns))).add(normal.multiply(radius * Math.sin(TAU * turns)));
    }

    /** The claws and their contact splashes share these bearings, even when the body is still turning. */
    static Vec3d leapForward(FirstWizardEffectEntity effect) {
        Vec3d travel = effect.getEntityPos().subtract(effect.auxPoint()).multiply(1, 0, 1);
        return travel.lengthSquared() < 1e-6 ? Z : travel.normalize();
    }

    static Vec3d leapRay(Vec3d forward, int arm) {
        double angle = (.08 + arm / 3.0) * TAU;
        return new Vec3d(forward.z, 0, -forward.x).multiply(Math.cos(angle)).add(forward.multiply(Math.sin(angle)));
    }

    static double plantRadius(int arm) { return 2.1 + arm * .55; }

    private Shape leap(int arm) {
        double flight = clamp((age - release) / LeapSpell.FLIGHT);
        Vec3d radial = leapRay(forward, arm);
        Vec3d origin = effect == null ? feet : effect.auxPoint();
        Vec3d landing = effect == null ? feet : effect.position();
        double brace = beat(LeapSpell.TIMING.aimLock() - 2 + .5 * arm, 5);
        Vec3d plant = origin.add(radial.multiply(plantRadius(arm))).add(0, .10 + 1.5 * (1 - brace), 0);
        Shape cock = shape(arm, feet.add(radial.multiply(1.65)).add(0, 3.55 - brace, 0),
                plant.add(radial.multiply(.50)).add(0, 1.45, 0), plant);

        // Stream the claws back in three lanes, one high and two wide. Keep this part entirely body-relative
        // so a longer flight never pulls the links into a straight line between the two ends of the jump.
        double wing = arm == 0 ? 1 : arm == 1 ? -1 : 0;
        double high = arm == 2 ? 1 : 0;
        Shape trail = shape(arm, p(wing * 1.35, 2.25 + high * 1.3, -1.2),
                p(wing * 2.55, 1.65 + high * 2.6, -2.9), p(wing * 3.35, 1 + high * 3.6, -4.2));

        double gather = smoothstep((flight - .76) / .24);
        double spring = beat(LeapSpell.lands() + 2, 6);
        Vec3d claw = feet.lerp(landing, gather).add(radial.multiply(LeapSpell.RADIUS - .55 * spring))
                .add(0, .10 + 1.7 * (1 - gather) + .88 * spring, 0);
        Shape catchPose = shape(arm, feet.add(radial.multiply(1.8)).add(0, 3.2 - 1.2 * gather + spring, 0),
                claw.add(radial.multiply(.32)).add(0, 1.5, 0), claw);
        return cock.toward(trail, smoothstep(flight / .23)).toward(catchPose, smoothstep((flight - .36) / .45));
    }

    private Shape flame(int arm) {
        Vec3d mouth = flameMouth(feet, forward);
        double breath = Math.max(0, age - release);
        double side = arm == 0 ? 1 : -1;
        double draw = smoothstep(age / release);
        double pump = .5 + .5 * Math.cos(TAU * breath / 12 + arm * Math.PI);
        double squeeze = draw * (.25 + .75 * pump);
        if (arm == 2) return shape(arm, p(1.4, 3.7 + .22 * pump, -.8), mouth.add(0, .9, 0).subtract(forward.multiply(1.7)), mouth);
        // Two bellows move in opposition. The third limb conveys their stroke to a steady nozzle.
        return shape(arm, p(side * 2.2, 2.1, -1.1),
                p(side * (3.7 - 1.65 * squeeze), 2.65 + .7 * squeeze, -.7),
                p(side * (2.1 - 1.2 * squeeze), 1.35 + .65 * squeeze, .75 + 1.05 * squeeze));
    }

    static Vec3d flameMouth(Vec3d feet, Vec3d direction) {
        return feet.add(direction.multiply(.8)).add(0, 1.85, 0);
    }

    private double beat(double from, double duration) { return smoothstep((age - from) / duration); }

    // Three spreading jets push down during takeoff, then flare upward, well outside the fire.
    private Shape fireball(int arm) {
        double a = (arm / 3.0 + .085) * TAU;
        double open = beat(3 + arm, 11), throwBeat = beat(release - 2, 6);
        double x = Math.cos(a), z = Math.sin(a);
        return shape(arm, p(x * 1.9, 1.15 + .4 * open, z * 1.9),
                p(x * (2.5 + open), .65 + 1.5 * open, z * (2.5 + open)),
                p(x * (2.7 + 1.35 * open + .65 * throwBeat), .38 + 3.7 * open - 2.6 * throwBeat,
                        z * (2.7 + 1.35 * open) - 1.35 * throwBeat));
    }

    // A wider, slower fan than Fireball. All three tips turn skyward and stay apart through fusion.
    private Shape purple(int arm) {
        double spread = beat(arm * 2, 25), crown = beat(23 + arm * 2, 18);
        double send = beat(HollowPurpleSpell.TIMING.aimLock() + 3, 12);
        double side = arm == 0 ? 1 : arm == 1 ? -1 : .15;
        double back = arm == 2 ? -1 : .24;
        double reach = 2 + spread * (arm == 2 ? 2.3 : 2.8);
        return shape(arm, p(side * 1.55, 1.6, back * 1.65),
                p(side * reach, 1.3 + 1.15 * spread + .75 * crown, back * reach),
                p(side * (reach + .5 + .45 * send), 2 + 1.45 * spread + 1.7 * crown - 1.6 * send,
                        back * (reach + .75) + 1.4 * send));
    }

    private Shape shear(int arm) {
        double launch = SkyShearSpell.leaves(arm);
        double pull = beat(launch - 13, 10), cut = beat(launch - 2, 5), follow = beat(launch + 3, 9);
        double level = SkyShearSpell.STACK + arm * SkyShearSpell.STACK_STEP;
        double side = arm == 0 ? 1 : arm == 2 ? -1 : .12;
        double high = arm == 1 ? 2.3 : .3;
        return shape(arm, p(1.25 + side * .8, level + high * .32, -1),
                p(side * (2.3 + pull - 3.4 * cut), level + high * pull - 1.2 * cut, -.6 + 2.3 * cut),
                p(side * (1.6 + 2 * pull - 5.3 * cut), level + high * pull - 2.2 * cut + .5 * follow,
                        .8 - .7 * pull + 3.65 * cut - .9 * follow));
    }

    private Shape meteor(int arm) {
        double wind = beat(0, 14), toss = beat(MeteorSpell.TIMING.aimLock() - 3, 5), settle = beat(24, 10);
        if (arm == 2) {
            // A sling cups the knot, snaps vertically and draws back as the rock climbs away.
            return shape(arm, p(1.8, 2.3, -1.3), p(2.5 - toss, 2.3 + 2.8 * toss, -1.8 + 2.3 * toss),
                    p(.25 + .6 * settle, MeteorSpell.KNOT - .35 + 3.4 * toss - settle, -.2 + .95 * toss));
        }
        double side = arm == 0 ? 1 : -1;
        return shape(arm, p(1.1 + side, 2.8 - .9 * wind, -.6),
                p(side * (2.5 + .5 * toss), 1.45 + .85 * toss, -2.25 + arm * 2),
                p(side * (3.2 + .25 * settle), .18 + .6 * settle, -2.7 + arm * 3.8));
    }

    private Shape bloom(int arm) {
        double cup = beat(0, 9), unfurl = beat(release - 5 - arm * .7, 7), follow = beat(release + 1, 7);
        if (arm == 2) return shape(arm, p(1.9, 1.0, -.9), p(.6, 1.3 + 1.4 * unfurl, -1.5 + 2.7 * unfurl),
                p(.1, SentryBloomSpell.BUD_HEIGHT - .55 + 1.15 * unfurl, -.1 + 2.5 * unfurl + .6 * follow));
        double side = arm == 0 ? 1 : -1;
        return shape(arm, p(side * 1.65, 1.4, -.95), p(side * (2.5 + .65 * unfurl), 2 + .45 * cup, .1),
                p(side * (1.9 - 1.25 * cup + 3 * unfurl), 2.15 + .7 * cup + 1.2 * unfurl - .5 * follow, .35 + 1.15 * unfurl));
    }

    private Shape well(int arm) {
        double wind = beat(0, release - 2), throwBeat = beat(release - 2, 7);
        if (arm == 2) return shape(arm, p(1.85, 1.35, -1.2), p(1, 2, -1.6 + 2.5 * throwBeat),
                p(.1, GravityWellSpell.HEIGHT - .6, 3.8 * throwBeat));
        double a = (arm == 0 ? 1 : -1) * (.45 + 3.8 * wind + .65 * throwBeat) + arm * Math.PI;
        double radius = 3.5 - .95 * wind + .75 * throwBeat;
        // Opposed cranks pass on separate levels; the third arm drives the core out between them.
        return shape(arm, p(1.3 + arm * .6, 1.6 + 1.4 * arm, -.9),
                p(radius * Math.cos(a - .8), 1.65 + 1.45 * arm, radius * Math.sin(a - .8)),
                p(radius * Math.cos(a), 2 + 1.35 * arm, radius * Math.sin(a) + throwBeat));
    }

    private Shape faultline(int arm) {
        double hammer = beat(release - 5 + arm * 1.3, 4);
        double echo = beat(release + arm + 1, 7);
        double side = (arm - 1) * 1.45;
        return shape(arm, p(1.4 + arm * .48, 2.8 + .38 * arm, -.65),
                p(side + .5, 4.4 - 3.6 * hammer + .85 * echo, .7 + 1.35 * hammer),
                p(side, 4.15 - 3.93 * hammer + 1.1 * echo, 1.15 + (1.35 + arm * 1.2) * hammer));
    }

    private Shape wall(int arm) {
        Vec3d rail = effect != null && effect.dir().horizontalLengthSquared() > .01 ? effect.dir().normalize() : left;
        double hook = beat(0, 7), hoist = beat(7 + arm, 8), shove = beat(release - 3, 6);
        double side = arm - 1;
        Vec3d grip = p(0, 1.15 + 1.65 * hook + .5 * hoist + .65 * shove, 3.25 * shove)
                .add(rail.multiply(side * (.64 + 1.25 * shove)));
        return shape(arm, p(2.25 + side * .55, 1.1 + .65 * hoist, -.85),
                grip.add(rail.multiply(side * .55)).add(0, -.9, 0).subtract(forward.multiply(.65)), grip);
    }

    private Shape dash(int arm) {
        double launch = beat(release - 2, 4), brake = beat(release + WaylayDashSpell.DASH - 2, 5);
        double side = arm == 0 ? 1 : arm == 1 ? -1 : .35;
        Shape start = shape(arm, p(side * 1.6, 2.0, -.5), p(side * 2.7, 1.4 + arm * .45, -1.3),
                arm == 2 ? p(.2, 1.7, 3.8) : p(side * 3.25, .22, -2.5));
        return start.toward(shape(arm, p(side * 1.5, 2.3, -.6), p(side * 2, 1.7 + arm, -2.6),
                p(side * (2.25 + 2.2 * brake), 1.4 + arm * .9, -5.2 + 5 * brake)), launch);
    }

    private Shape bite(int arm) {
        double open = beat(0, 11), bite = beat(release - 1, 5), reel = beat(release + 7, 10);
        if (arm == 2) return shape(arm, p(1.75, 2.1, -1), p(.75, 1.8, .8 + 2 * bite),
                p(.1, ThornbiteSpell.FORM_HEIGHT - .4 - 1.15 * bite, 1.1 + 4.4 * bite - 2.6 * reel));
        double jaw = arm == 0 ? 1 : -1;
        return shape(arm, p(1.4 + arm * .7, 2.65 + jaw * .6, -.7),
                p(jaw * .9, 3.15 + jaw * (1.1 + .8 * open), 1.2 + 1.65 * bite),
                p(jaw * .36, ThornbiteSpell.FORM_HEIGHT + jaw * (1.5 * open - 1.25 * bite) - bite,
                        ThornbiteSpell.FORM_AHEAD + 3.4 * bite - 1.4 * reel));
    }

    private Shape rift(int arm) {
        double tear = beat(2, release - 2), pass = beat(release, 5);
        // Two hooks pull a vertical slit wide; the long third limb reaches through, then streams out behind.
        if (arm == 2) return shape(arm, p(1.7, 2.5, -.6), p(.65 + pass, 2.15, .75 + tear - 3 * pass),
                p(.1 + 2.2 * pass, 2.0 + .7 * pass, 1.8 + 2.1 * tear - 7.4 * pass));
        double side = arm == 0 ? 1 : -1;
        return shape(arm, p(side * 1.7, 2.4 + side * .7, -.65),
                p(side * (1.3 + 1.75 * tear), 2.1 + side * 1.25, .6 - pass),
                p(side * (.28 + 3.45 * tear), 2.6 + side * (1.2 + .55 * tear), 1.65 - 2.35 * pass));
    }

}
