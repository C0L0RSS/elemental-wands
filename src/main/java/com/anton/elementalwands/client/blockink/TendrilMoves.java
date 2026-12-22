package com.anton.elementalwands.client.blockink;

import static com.anton.elementalwands.client.blockfire.BlockFireKit.*;

import com.anton.elementalwands.entity.firstwizard.FirstWizardEffectEntity;
import com.anton.elementalwands.entity.firstwizard.FirstWizardEntity;
import com.anton.elementalwands.entity.firstwizard.FirstWizardRules;
import com.anton.elementalwands.entity.firstwizard.FirstWizardRules.Move;
import com.anton.elementalwands.entity.firstwizard.spell.*;
import net.minecraft.util.math.Vec3d;

/** Cast choreography in world space. Both windup and contact can be sampled directly from the server's cast clock. */
final class TendrilMoves {
    /** The four controls describe a gesture. The curve passes through every grip and the exact strike point. */
    record Shape(Vec3d shoulder, Vec3d elbow, Vec3d wrist, Vec3d tip) {
        Vec3d point(Vec3d root, double s) {
            double t = Math.clamp(s, 0, 1) * 4;
            if (t <= 1) return span(root, shoulder, shoulder.subtract(root), through(root, shoulder, elbow), t);
            if (t <= 2) return span(shoulder, elbow, through(root, shoulder, elbow), through(shoulder, elbow, wrist), t - 1);
            if (t <= 3) return span(elbow, wrist, through(shoulder, elbow, wrist), through(elbow, wrist, tip), t - 2);
            return span(wrist, tip, through(elbow, wrist, tip), tip.subtract(wrist), t - 3);
        }

        // A short span (e.g. the socket) must not inherit a four-block tangent from its neighbour.
        private static Vec3d through(Vec3d a, Vec3d b, Vec3d c) {
            Vec3d in = b.subtract(a), out = c.subtract(b);
            double u = in.length(), v = out.length();
            return in.multiply(v).add(out.multiply(u)).multiply(1 / Math.max(.001, u + v));
        }

        private static Vec3d span(Vec3d a, Vec3d b, Vec3d out, Vec3d in, double t) {
            if (t <= 0) return a;
            if (t >= 1) return b;
            return a.lerp(b, t*t*(3 - 2*t)).add(out.multiply(t*(1-t)*(1-t))).subtract(in.multiply(t*t*(1-t)));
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
    private final ElementalGestures gestures;

    static TendrilMoves sample(InkFrame f, FirstWizardEntity copy, TendrilFx.Frame body, double change) {
        boolean fullSweep = change >= PhaseChange.TELL;
        Move move = fullSweep ? Move.SWEEP : Move.byId(copy.castMove());
        double age = fullSweep ? change - PhaseChange.TELL : copy.castAge(f.delta());
        int release = fullSweep ? PhaseChange.SWEEP_FROM - PhaseChange.TELL : copy.castRelease();
        int free = fullSweep ? PhaseChange.TIMING.free() - PhaseChange.TELL : copy.castFree();

        // Only these moves need a world-space target independent of where the drawn skin is looking.
        String kind = fullSweep ? PhaseChange.RING_KIND : move == null ? null : switch (move) {
            case SLAM, SWEEP, LEAP, FLAME, WAYLAY_DASH, FAULTLINE, STONE_WALL, THORNBITE -> move.id;
            case HOLLOW_PURPLE -> HollowPurpleSpell.KIND;
            default -> null;
        };
        FirstWizardEffectEntity fx = kind == null ? null : f.current(copy.getId(), kind, age);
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
        if (effect != null && move != null) {
            // A wall stores its rail from right to left. Face across it even if the target has moved on.
            Vec3d ray = effect.dir();
            Vec3d dir = move == Move.STONE_WALL ? new Vec3d(-ray.z, 0, ray.x) : ray.multiply(1, 0, 1);
            if (dir.lengthSquared() > .001) {
                // Follow the turning torso first to keep wrists clear of the head on a reversal.
                // Reach the stones as the grip closes and spread the sails a tick before the dash.
                double align = switch (move) {
                    case WAYLAY_DASH -> beat(release - 5, 4);
                    case FAULTLINE -> beat(FaultlineSpell.TIMING.aimLock() - 4, 4);
                    case STONE_WALL -> beat(StoneFx.SHOVE - 7, 4);
                    case SLAM -> beat(SlamSpell.TIMING.aimLock(), 3);
                    case SWEEP -> fullSweep ? 1 : beat(SweepSpell.TIMING.aimLock(), 3);
                    case LEAP -> beat(LeapSpell.TIMING.aimLock(), 3);
                    default -> 1;
                };
                if (align >= 1) aim = dir.normalize();
                else if (align > 0) {
                    double start = Tendrils.angle(aim);
                    aim = Tendrils.dir(start + Tendrils.wrap(Tendrils.angle(dir) - start) * align);
                }
            }
        }
        forward = aim;
        left = new Vec3d(aim.z, 0, -aim.x);
        gestures = move != null && move.spell() ? new ElementalGestures(body, feet, forward, left, age, release, free, effect) : null;
    }

    double age() { return move == null ? -1 : age; }

    double weight(int arm, double s) {
        if (move == null) return 0;
        // Pull from the shoulder first. Even on a queued cast the attack has its grip before the tell locks.
        double wind = switch (move) {
            case BLINK_RIFT, WAYLAY_DASH, FAULTLINE, STONE_WALL -> 3.5 + .45 * arm + 2.5 * s;
            default -> 4 + .72 * arm + 4 * s;
        };
        return smoothstep(age / wind);
    }

    /**
     * A hanging hook cannot take a straight shortcut into a reversed grip. The wrist would
     * fold back through itself, turning the bevel over in a single frame. Lead the outside
     * of the bend up or around the body. The two vaulting arms scoop low under the third.
     */
    Vec3d gather(int arm) {
        if (move == null || age >= 10) return Vec3d.ZERO;
        if (move == Move.LEAP) return switch (arm) {
            case 0 -> bow(-2, -1, 2);
            case 1 -> bow(3, -3, 3);
            default -> bow(2, 2, 0);
        };
        if (move == Move.WAYLAY_DASH) return switch (arm) {
            case 0 -> bow(0, -1, 1);
            case 1 -> bow(2, 2, 2);
            default -> bow(-2, -1, -2);
        };
        if (move == Move.SWEEP && arm == 0) return bow(2, 2, -1);
        if (arm == 2) return switch (move) {
            case SWEEP -> bow(-1, 3, 0);
            case STONE_WALL -> bow(-3, 2, 0);
            case HOLLOW_PURPLE -> bow(2, 3, -1);
            default -> Vec3d.ZERO;
        };
        if (arm != 1) return Vec3d.ZERO;
        // The rear hook has the longest route to a spell held out in front.
        return switch (move) {
            case FAULTLINE -> bow(3, 3, 1);
            case STONE_WALL -> bow(0, -1, -2);
            case SKY_SHEAR -> bow(-2, 2, -2);
            case THORNBITE -> bow(-1, 2, -1);
            case SENTRY_BLOOM -> bow(-1, 2, 0);
            case GRAVITY_WELL -> bow(0, 2, 1);
            case BLINK_RIFT -> bow(2, 2, 2);
            case FLAME -> bow(2, -2, -2);
            case HOLLOW_PURPLE -> bow(0, 2, -2);
            default -> Vec3d.ZERO;
        };
    }

    private Vec3d bow(int out, int up, int ahead) {
        return body.out().multiply(out).add(0, up, 0).add(body.fwd().multiply(ahead)).multiply(.68);
    }

    static Vec3d gatherPoint(Vec3d rest, Vec3d grip, Vec3d bow, double s, double weight) {
        // Zero displacement at the shoulder and both ends of the transfer. Same lock and contact.
        return rest.lerp(grip, weight).add(bow.multiply(4 * weight * (1 - weight) * s * s));
    }

    /** Light runs down each tendon as it takes the load. A catch or second push sends a new pulse. */
    double charge(int arm, double s) {
        if (move == null || age < 0) return 0;
        double commit = switch (move) {
            case SKY_SHEAR -> SkyShearSpell.leaves(arm);
            case METEOR -> MeteorSpell.TIMING.aimLock();
            case STONE_WALL -> StoneFx.SHOVE;
            case SLAM -> SlamSpell.TIMING.aimLock();
            case HOLLOW_PURPLE -> arm == 2 ? release : HollowPurpleSpell.TIMING.aimLock();
            default -> release;
        };
        double fade = weight(arm, s) * smoothstep((free - age) / 5);
        if (move == Move.FLAME) {
            double t = Math.PI * (age - release + 5 * (1 - s)) / FirstWizardRules.FLAME_EVERY;
            double pump = .5 + .5 * Math.cos(arm == 2 ? 2 * t : t + arm * Math.PI);
            return fade * (.24 * s + .76 * pump * pump * pump);
        }
        double pulse = surge(commit, s);
        if (move == Move.LEAP) pulse = Math.max(pulse, surge(LeapSpell.lands(), s));
        if (move == Move.SLAM) {
            // The impact runs back along the hammer. Even under the tips you see it reach the elbow.
            double returnWave = 1 - smoothstep(Math.abs(1 - s - (age - release) / 4.6) / .27);
            pulse = Math.max(pulse, Math.max(surge(release, s), returnWave));
        }
        if (move == Move.SWEEP) {
            // One gleam follows each strand through the moving braid, ending as the foot lifts clear.
            double spin = .5 + .5 * Math.cos(TAU * (s - (age - release) / 8 + arm / 3.));
            pulse = Math.max(pulse, spin * spin * spin * beat(release - 1, 2) * (1 - beat(contactEnd(), 3)));
        }
        double finish = move == Move.SWEEP || move == Move.SLAM ? contactEnd() : commit;
        double hot = 1 - beat(finish + 1, 4);
        double primed = smoothstep((s - .57) / .35) * beat(commit - 5, 4);
        return fade * Math.max(pulse, primed * (.38 + .62 * hot));
    }

    private double surge(double commit, double s) {
        return 1 - smoothstep(Math.abs(1 + (age - commit) / 9 - s) / .29);
    }

    /** The nearest luminous part of a held spell, in world space. The dark skin catches
     * its colour only on the facing facets, and only until the grip lets go. */
    TendrilSkin.Glint glint(int arm) {
        if (move == null || age < 0) return null;
        double lift = beat(0, 8);
        double held = lift * (1 - beat(release, 3));
        return switch (move) {
            case FIREBALL -> new TendrilSkin.Glint(feet.add(0, FireballSpell.formingHeight(true, clamp(age / release)), 0),
                    0xffad45, held);
            case METEOR -> new TendrilSkin.Glint(feet.add(0, MeteorSpell.KNOT, 0), 0xff8c37,
                    lift * (1 - beat(MeteorSpell.TIMING.aimLock(), 3)));
            case GRAVITY_WELL -> new TendrilSkin.Glint(feet.add(0, GravityWellFx.HOLD, 0), 0x74baff, held * .72);
            case SKY_SHEAR -> new TendrilSkin.Glint(SkyShearFx.grip(feet, forward, arm, age), 0xb9f4ff,
                    lift * (1 - beat(SkyShearSpell.leaves(arm), 2.5)) * .68);
            case FLAME -> new TendrilSkin.Glint(flameMouth(feet, forward), 0xff9037, lift * (1 - beat(FlameSpell.ends(), 2))
                    * (.78 + .22 * Math.cos(TAU * (age - release) / FirstWizardRules.FLAME_EVERY)));
            case HOLLOW_PURPLE -> {
                double lock = HollowPurpleSpell.TIMING.aimLock(), fusion = beat(lock - 4, 5);
                double floor = effect == null ? body.floor() : effect.auxPoint().y;
                Vec3d core = HollowPurpleSpell.formingCenter(feet, floor, forward, age);
                Vec3d star = arm == 2 ? core : HollowPurpleFx.starPosition(core, forward, age, arm);
                int colour = SkyMesh.mix(arm == 0 ? 0x4dbdff : 0xff5b59, 0xe3baff, fusion);
                yield new TendrilSkin.Glint(star, colour, held * (arm == 2 ? fusion : 1));
            }
            default -> null;
        };
    }

    Shape pose(int arm) {
        if (move == null || age < 0) return null;
        return switch (move) {
            case SLAM -> slam(arm);
            case SWEEP -> sweep(arm);
            case LEAP -> leap(arm);
            case FLAME -> flame(arm);
            case HOLLOW_PURPLE -> purple(arm);
            default -> gestures.pose(move, arm);
        };
    }

    private double beat(double from, double duration) { return smoothstep((age - from) / duration); }

    /** Exposure on the fastest parts of a strike. The low sweep has a separate cut along the floor. */
    double trail(int arm) {
        if (move == null) return 0;
        return switch (move) {
            case LEAP -> beat(release - 1, 3) * (1 - beat(LeapSpell.lands(), 2));
            case SLAM -> beat(release - 7, 4) * (1 - beat(release, 2)) * (arm == 2 ? 1 : .56);
            case SWEEP -> .8 * beat(release - 7, 3) * (1 - beat(release - 2, 2));
            default -> 0;
        };
    }

    /** A point relative to the entity's feet, facing the cast's aim. */
    private Vec3d p(double out, double up, double ahead) {
        return feet.add(left.multiply(out)).add(0, up, 0).add(forward.multiply(ahead));
    }

    private Shape shape(int arm, Vec3d elbow, Vec3d wrist, Vec3d tip) {
        Vec3d root = body.wound().add(body.socket().multiply(.50));
        Vec3d shoulder = switch (arm) {
            case 0 -> root.add(body.out().multiply(.36)).add(0, -.28, 0).add(body.fwd().multiply(.24));
            case 1 -> root.subtract(body.fwd().multiply(.77)).add(0, .24, 0);
            default -> root.add(body.out().multiply(.12)).add(0, .76, 0);
        };
        return new Shape(shoulder, elbow, wrist, tip);
    }

    double thickness(double s) {
        if (move == null) return 1;
        double bulb = smoothstep((s - .55) / .32);
        return 1 + bulb * switch (move) {
            case SLAM -> 1.75 * beat(8, 9) * (1 - beat(release + 2, 8));
            case SWEEP -> .38 * beat(8, 7) * (1 - beat(contactEnd(), 5));
            case LEAP -> .40 * (1 - beat(LeapSpell.lands() + 1, 6));
            default -> 0;
        };
    }

    /** Catch the far end above the head, fold the three hooks together, then roll the weight over the elbow. */
    private Shape slam(int arm) {
        Vec3d end = effect == null ? p(0, 0, SlamSpell.LENGTH) : effect.auxPoint();
        Vec3d shaft = end.subtract(feet).multiply(1, 0, 1);
        double side = arm == 0 ? 1 : arm == 1 ? -1 : 0;
        double crown = arm == 2 ? 1 : 0;
        double raise = beat(3 + arm * .85, 9);
        double close = beat(9 + arm, 7);
        Shape cock = shape(arm, p(1.6 + side * 1.5, 2.85 + crown + .8 * raise, -1.7 - .5 * crown),
                p(1.55 + side * 2.65, 3.55 + 2.05 * raise + .9 * crown, -2.3 + side * .4),
                p(1.2 + side * 2.1, 2.85 + 3.23 * raise + 1.1 * crown, -.34 + 1.4 * raise));
        double pull = beat(release - 9, 7), elbow = beat(release - 7, 7), wrist = beat(release - 6, 6);
        double strike = clamp(1 + (age - release) / 6);
        double carry = Math.sin(Math.PI * strike);
        Vec3d shoulder = body.wound().add(body.socket().multiply(.56)).add(0, .6 - .94 * pull, 0);
        Vec3d hub = p(.68, 4.55, -1.25).lerp(feet.add(shaft.multiply(.25)).add(0, .5, 0), elbow);
        Vec3d knuckle = p(.34, 6.26, -.55).lerp(feet.add(shaft.multiply(.65)).add(0, .47, 0), wrist)
                .add(0, 1.55 * Math.sin(wrist * Math.PI), 0);
        Vec3d head = p(.12, 0, 1.32).lerp(end, smoothstep(strike))
                .add(0, lerp(6.85, .45, strike*strike*strike) + .46 * carry, 0);
        Shape weapon = new Shape(shoulder, hub, knuckle, head);

        // The shoulder heaves up first. The three wet ends drag, separate and spring back at different heights.
        double peel = beat(release + 2 + arm * .74, 6.5);
        Shape recoil = shape(arm, p(1.5 + side, 2.15 + .8 * crown, 1.2),
                p(.78 + side * 2.6, 2.7 + 1.5 * crown, 3.85),
                p(1.45 + side * 3.2, .82 + 2 * crown, 4.8 - side * .65));
        return cock.toward(weapon, close).toward(recoil, peel);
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

    /** Coil three hooks in a fan, lay them flat from the inside out, then tear them up behind the far shoulder. */
    private Shape sweep(int arm) {
        Vec3d ray = whipRay(), trail = new Vec3d(ray.z, 0, -ray.x);
        double n = arm - 1;
        double spread = beat(3 + .6 * arm, 7), open = 1 - beat(release - 8 + arm * .8, 6);
        double outer = beat(release - 6 + arm * .55, 4.9);
        double plant = beat(release - 10, 8);
        double lift = beat(contactEnd(), 5.6), fan = beat(contactEnd() + arm * .6, 6.5);
        double flick = Math.sin(Math.PI * fan);
        Vec3d shoulder = body.wound().add(body.socket().multiply(.48)).add(ray.multiply(.27))
                .add(0, .34 - .61 * plant + .68 * lift + .43 * n * (open + lift), 0);
        Vec3d elbow = feet.add(ray.multiply(Tendrils.INNER + 1.05 * (1 - plant) + .62 * lift))
                .add(trail.multiply((-.95 + .66 * n) * open + .45 * n * lift))
                .add(0, .32 + (1.6 + .72 * n) * (1 - plant) + 1.75 * lift, 0);
        Vec3d wrist = feet.add(ray.multiply(4 + 1.4 * spread - 2.5 * lift))
                .add(trail.multiply((1.3 + n) * open + (1.35 + n) * lift))
                .add(0, .31 + (1.47 + n) * open + (2.46 + n * .95) * lift + .76 * flick, 0);
        Vec3d tip = feet.add(ray.multiply(3.25 + (Tendrils.REACH - 3.25) * outer - (4.85 + .7 * n) * fan))
                .add(trail.multiply((2.7 + .38 * n) * (1 - outer) + (2.45 + n) * fan + 1.2 * flick))
                .add(0, .30 + (1.54 + 1.34 * n) * (1 - outer) + (3.4 + n * 1.16) * fan + .94 * flick, 0);
        return new Shape(shoulder, elbow, wrist, tip);
    }

    Vec3d point(Shape shape, int arm, double s) {
        Vec3d root = body.wound(), center = shape.point(root, s);
        if (move != Move.SLAM && move != Move.SWEEP) {
            // Tension travels along the supporting joints, leaving the socket and grip exact.
            double bend = Math.sin(Math.PI * s);
            double wave = age * .22 + arm * TAU / 3 - 5.4 * s;
            return center.add(body.out().multiply(.24 * bend * Math.sin(wave)))
                    .add(0, .17 * bend * Math.cos(wave), 0);
        }
        boolean whip = move == Move.SWEEP;
        double tie = beat(release - 13 + 3 * s, 7);
        double peel = beat(contactEnd() + s * 1.25, 6);
        double twist = TAU * (arm / 3.0 + s * (.57 + .86 * tie) - .48 * tie - .28 * peel - .007 * age);
        double radius = (whip ? .15 + .064 * (1 - s) : .24 + .13 * (1 - s)) + .24 * (1 - tie) + .22 * peel;
        if (!whip) radius += .135 * smoothstep((s - .65) / .28) * tie * (1 - peel);
        radius *= smoothstep(s / .27);

        Vec3d ray = whip ? whipRay() : forward;
        Vec3d guide = new Vec3d(ray.z, 0, -ray.x);
        Vec3d tangent = shape.point(root, s + .05).subtract(shape.point(root, s - .05)).normalize();
        // Preserve the same handedness even at the vertical apex. At contact every tip ends on the server ray.
        Vec3d normal = tangent.crossProduct(guide);
        Vec3d across = normal.crossProduct(tangent);
        if (whip) {
            double low = smoothstep((s - .36) / .14) * beat(release - 3, 3) * (1 - beat(contactEnd(), 3));
            // The high elbow mustn't tug the low half of a spline below the floor.
            center = center.add(0, (feet.y + Tendrils.CLEAR * .5 - center.y) * low, 0);
            normal = normal.lerp(UP, low);
            across = across.lerp(guide, low);
        }
        return center.add(across.multiply(radius * Math.cos(twist))).add(normal.multiply(radius * Math.sin(twist)));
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

    /** A three-point vault. The low hook pushes first and the rear hook is last to let go. */
    private Shape leap(int arm) {
        Vec3d ray = leapRay(forward, arm), tangent = new Vec3d(ray.z, 0, -ray.x);
        Vec3d origin = effect == null ? feet : effect.auxPoint();
        Vec3d landing = effect == null ? feet : effect.position();
        double wing = arm == 0 ? 1 : arm == 1 ? -1 : 0;
        double rear = arm == 2 ? 1 : 0;
        double down = beat(release - 9 + arm, 5);
        double load = beat(release - 5, 4) - beat(release - 1, 2.5);
        Vec3d plant = origin.add(ray.multiply(plantRadius(arm)));
        Shape brace = shape(arm,
                feet.add(ray.multiply(1.58 + .75 * load)).add(tangent.multiply(.74)).add(0, 3.45 - load + .39 * rear, 0),
                plant.add(ray.multiply(.65 + .77 * load)).add(0, 2.34 - .95 * load, 0),
                plant.add(tangent.multiply(1.67 * (1 - down))).add(0, .08 + (1 - down) * (1.45 + arm), 0));

        // Curl round the outside of the flight path. Throw two arms wide, the third up and back.
        double flight = age - release;
        double bank = beat(release + 3, 6);
        Shape sail = shape(arm,
                p(wing * 1.94 + .65, 2.25 + rear * 1.55 + .45 * wing, -1.62),
                p(wing * (2.78 + 1.26 * bank) + .7, 1.42 + 3.26 * rear + .78 * wing + 1.1 * bank, -3.32 + 1.6 * bank),
                p(wing * (2.84 + 1.3 * bank) - .55, .46 + 3.72 * rear + .96 * wing + 1.5 * bank,
                        -4.5 + 3.5 * bank - 1.51 * rear * bank));
        Shape vault = brace.toward(sail, smoothstep(flight / (3.5 + .35 * arm)));
        double open = beat(release + 5.7 + .84 * arm, 5.3);
        double strike = clamp(1 + (age - LeapSpell.lands()) / (4 + .53 * arm));
        double hook = 1 - strike * strike;
        double rebound = beat(LeapSpell.lands() + 2 + .54 * arm, 5.1);
        Vec3d anchor = feet.lerp(landing, smoothstep((strike - .68) / .32));
        Vec3d spike = anchor.add(ray.multiply(LeapSpell.RADIUS - .84 * rebound))
                .add(tangent.multiply(.91 * hook - 1.14 * rebound))
                .add(0, .08 + (1.85 + .38 * arm) * hook + (1.25 + .57 * arm) * rebound, 0);
        Shape rake = shape(arm,
                feet.add(ray.multiply(1.85 + .78 * hook)).add(tangent.multiply(-.85)).add(0, 2.42 + 1.68 * hook + rebound, 0),
                anchor.add(ray.multiply(4.08 + .45 * hook)).add(tangent.multiply(.36 * hook))
                        .add(0, 1.43 + 2.13 * hook + 1.42 * rebound, 0),
                spike);
        return vault.toward(rake, open);
    }

    private Shape flame(int arm) {
        Vec3d mouth = flameMouth(feet, forward);
        double side = arm == 0 ? 1 : -1;
        double stroke = Math.PI * (age - release) / FirstWizardRules.FLAME_EVERY;
        double draw = beat(1, release - 3), done = beat(FlameSpell.ends(), 6);
        double cycle = .5 + .5 * Math.cos(stroke + Math.PI * arm);
        double squeeze = draw * (.18 + .82 * cycle) * (1 - done);
        double heat = .5 + .5 * Math.cos(2 * stroke);
        if (arm == 2) {
            // The third limb flexes under the returning pressure but the nozzle stays on the cone axis.
            return shape(arm, p(1.65 + .37 * heat, 4.35 + .32 * heat, -1.12),
                    p(.67, 3.87 - heat * .56, .17),
                    mouth.lerp(p(1.1, 3.65, -.73), done));
        }
        // Two opposing bellows, with the pressure wave arriving at the wrist a little ahead of the tip.
        double drive = .5 + .5 * Math.cos(stroke + Math.PI * arm + .7);
        return shape(arm, p(side * 2.08, 2.8 + .64 * drive, -1.68),
                p(side * (4.15 - 1.32 * drive), 1.65 + 1.35 * drive + .85 * done, -1.6 + drive),
                p(side * (3.72 - 2.87 * squeeze), .81 + .84 * squeeze + .38 * side + done, .34 + .5 * squeeze));
    }

    static Vec3d flameMouth(Vec3d feet, Vec3d direction) {
        return feet.add(direction.multiply(.8)).add(0, 1.85, 0);
    }

    /** Two tips carry their own star to fusion. The third catches the mass and presses it down the lane. */
    private Shape purple(int arm) {
        double lock = HollowPurpleSpell.TIMING.aimLock();
        double floor = effect == null ? body.floor() : effect.auxPoint().y;
        Vec3d c = HollowPurpleSpell.formingCenter(feet, floor, forward, age);
        double draw = beat(4, lock - 8), catchOrb = beat(lock - 6, 8);
        double cast = beat(lock + 4, 9), recoil = beat(release + 1, 9);
        if (arm == 2) {
            Vec3d hand = p(1.65 - 1.36 * draw, 2.55 + 3 * draw, -3.65 + draw);
            Vec3d sling = c.subtract(forward.multiply(1.62)).add(0, .28 + 1.05 * cast, 0);
            Shape load = shape(arm, p(1.57, 3.21 + .7 * draw, -1.62),
                    p(1, 2.18 + 3.62 * draw, -4.22), hand);
            Shape push = shape(arm, p(1.77, 4.15 + .92 * catchOrb - cast, -1.12),
                    p(1.26, 6.45 - 1.55 * cast, -1.52 + 2.55 * cast),
                    sling.add(left.multiply(.92 * cast)).add(forward.multiply(2.86 * recoil)));
            return load.toward(push, catchOrb).toward(
                    shape(arm, p(2, 3, .65), p(2.1, 2.45, 3.21), p(.88, 1.2, 4.56)), recoil);
        }
        double side = arm == 0 ? 1 : -1;
        Vec3d star = HollowPurpleFx.starPosition(c, forward, age, arm);
        Vec3d grip = star.add(left.multiply(side * (.16 + .63 * catchOrb))).add(0, -.57 - .18 * draw, 0);
        double back = arm == 0 ? .28 : -1.46;
        Shape cradle = shape(arm, p(side * 2.04, 1.18 + .4 * draw, back),
                star.add(left.multiply(side * (1.28 + draw))).add(0, -1.77, 0).add(forward.multiply(back)), grip);
        Shape fling = shape(arm, p(side * 1.65, 2.34, back - .8),
                p(side * (3.17 + 1.5 * cast), 3.52 - 1.5 * cast, back - 1.6 * cast),
                p(side * (3.04 + .97 * cast), 5.2 - 4.34 * cast + recoil, -.2 - 2.7 * cast));
        return cradle.toward(fling, beat(lock, 8));
    }
}
