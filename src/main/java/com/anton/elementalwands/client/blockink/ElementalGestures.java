package com.anton.elementalwands.client.blockink;

import static com.anton.elementalwands.client.blockfire.BlockFireKit.clamp;
import static com.anton.elementalwands.client.blockfire.BlockFireKit.smoothstep;

import com.anton.elementalwands.client.blockink.TendrilMoves.Shape;
import com.anton.elementalwands.client.blockink.TendrilMoves.Target;
import com.anton.elementalwands.entity.firstwizard.FirstWizardRules.Move;
import com.anton.elementalwands.entity.firstwizard.spell.FaultlineSpell;
import com.anton.elementalwands.entity.firstwizard.spell.FireballSpell;
import com.anton.elementalwands.entity.firstwizard.spell.GravityWellSpell;
import com.anton.elementalwands.entity.firstwizard.spell.MeteorSpell;
import com.anton.elementalwands.entity.firstwizard.spell.SkyShearSpell;
import com.anton.elementalwands.entity.firstwizard.spell.ThornbiteSpell;
import com.anton.elementalwands.entity.firstwizard.spell.WaylayDashSpell;
import net.minecraft.util.math.Vec3d;

/** The three limbs play through the cast even while a tip is constrained to a spell's grip. */
final class ElementalGestures {
    private final TendrilFx.Frame body;
    private final Vec3d feet, forward, left;
    private final double age, release, free;
    private final Target effect;

    ElementalGestures(TendrilFx.Frame body, Vec3d feet, Vec3d forward, Vec3d left,
                      double age, double release, double free, Target effect) {
        this.body = body;
        this.feet = feet;
        this.forward = forward;
        this.left = left;
        this.age = age;
        this.release = release;
        this.free = free;
        this.effect = effect;
    }

    Shape pose(Move move, int arm) {
        return switch (move) {
            case FIREBALL -> fireball(arm);
            case METEOR -> meteor(arm);
            case SKY_SHEAR -> shear(arm);
            case WAYLAY_DASH -> dash(arm);
            case STONE_WALL -> wall(arm);
            case FAULTLINE -> faultline(arm);
            case THORNBITE -> bite(arm);
            case SENTRY_BLOOM -> bloom(arm);
            case BLINK_RIFT -> rift(arm);
            case GRAVITY_WELL -> well(arm);
            default -> throw new IllegalArgumentException("No elemental gesture for " + move);
        };
    }

    /** Endpoints in cast ticks so the controls and the spell share the same clock. */
    private double ramp(double start, double end) {
        return smoothstep((age - start) / (end - start));
    }

    private Vec3d p(double out, double up, double ahead) {
        return feet.add(left.multiply(out)).add(0, up, 0).add(forward.multiply(ahead));
    }

    private Shape shape(int arm, Vec3d elbow, Vec3d wrist, Vec3d tip) {
        // The near limb leaves the wound low, the middle one climbs, the far one rounds the back.
        // Let the socket lead the gesture without pulling the far limb through the host's head.
        Vec3d root = body.wound().add(body.socket().multiply(.38));
        Vec3d shoulder = switch (arm) {
            case 0 -> root.add(body.out().multiply(.32)).add(0, -.37, 0).add(body.fwd().multiply(.26));
            case 1 -> root.add(body.out().multiply(.36)).add(0, .46, 0).subtract(body.fwd().multiply(.21));
            default -> root.add(0, .06, 0).subtract(body.fwd().multiply(.92));
        };
        return new Shape(shoulder.lerp(elbow, .14), elbow, wrist, tip);
    }

    /** Gather low, roll the growing shell up the inside of two hooks, then pitch it with the high hand. */
    private Shape fireball(int arm) {
        double formed = clamp(age / release);
        double height = FireballSpell.formingHeight(true, formed);
        double radius = FireballSpell.formingRadius(formed) + .17;
        double lock = FireballSpell.TIMING.aimLock();
        if (arm == 1) {
            double wind = ramp(4, lock - 2);
            Vec3d elbow = p(1.5 + .76 * wind, 3.45 + 1.23 * wind, -1.9 + .3 * wind)
                    .lerp(p(1.63, 3.64, .35), ramp(lock + 4, release + 3.5));
            Vec3d wrist = p(1.95 + .5 * wind, 4.85 + 2.47 * wind, -3.15 + 2.62 * wind)
                    .lerp(p(.56, 5.37, .38), ramp(release - .25, release + 4));
            // Pass over the shell and peel off diagonally while the host comes down.
            double cast = ramp(release, free);
            Vec3d tip = p(.35, 5.44, -3.32).lerp(p(.23 * radius, height + .88 * radius, -.41 * radius), ramp(7, lock))
                    .lerp(p(-1.96, 4.12, 2.54), cast).add(0, .73 * Math.sin(Math.PI * cast), 0);
            return shape(arm, elbow, wrist, tip);
        }
        int side = 1 - arm;
        double lift = ramp(3 + arm, lock - 5 + arm);
        double scoop = ramp(5 + arm, lock - 2 + arm);
        double close = ramp(8 + arm, lock + arm);
        double push = ramp(lock + 1, release + 1);
        double flare = ramp(release, free - .5);
        Vec3d elbow = p(side * (1.98 + .21 * lift - .64 * push), 1.2 + 1.48 * lift + .45 * push,
                -.82 + .68 * side + .54 * push);
        Vec3d wrist = p(side * (3.58 - .32 * scoop), .72 + 3.4 * scoop, -.65 + .67 * side)
                .lerp(p(2.54 * side, 2.86 - .65 * side, 1.28), ramp(release, release + 4.5));
        Vec3d rim = p(.9 * side * radius, height + (-.26 + side * .16) * radius, -.34 * radius);
        Vec3d tip = p(3.93 * side, 1.86 + .4 * side, 2.0 + side).lerp(rim, close)
                .lerp(p(4.06 * side, 2.38 + .91 * side, 2.93), flare);
        return shape(arm, elbow, wrist, tip);
    }

    /** Two anchors bear the load. The third limb slings the knot up at aim lock and conducts its fall at release. */
    private Shape meteor(int arm) {
        double launch = MeteorSpell.TIMING.aimLock();
        double crouch = ramp(8, launch - 3);
        if (arm == 2) {
            double cup = ramp(5, launch - 4);
            double spring = ramp(launch - 4, launch + 2);
            Vec3d elbow = p(-1.77 - .56 * crouch + .52 * spring, 2.86 - .14 * crouch + .82 * spring, -1.65)
                    .lerp(p(-1.37, 2.05, -.84), ramp(release - 4, release + 2));
            Vec3d wrist = p(-3.08 + 1.31 * cup, 3.85 - 1.67 * cup, -.22 + 1.17 * cup)
                    .lerp(p(-.94, 5.14, .21), ramp(launch - 2, launch + 3))
                    .lerp(p(-2.24, 2.63, 1.42), ramp(release - 2, release + 3));
            Vec3d tip = p(-2.02, 4.72, 1.05).lerp(p(-.57, MeteorSpell.KNOT - .69, .32), cup)
                    .add(0, .17 * ramp(launch - 3, launch), 0)
                    .lerp(p(.12, 6.95, .82), ramp(launch, launch + 4))
                    .lerp(p(-1.24, 6.32, 2.26), ramp(launch + 4, release - 1))
                    .lerp(p(-1.73, 1.64, 3.57), ramp(release - 1, free - 1));
            return shape(arm, elbow, wrist, tip);
        }
        int side = arm == 0 ? 1 : -1;
        // Carry the rear brace high over the sling before planting. The two limbs also
        // pass here when a throw of Gravity Well flows directly into the next cast.
        double high = arm == 1 ? 1 - ramp(5, 10) : 0;
        double plant = ramp(3 + arm, 9 + arm);
        double brace = ramp(launch - 3, launch + 1);
        double peel = ramp(launch + 4 + arm, release + 3 + arm);
        Vec3d elbow = arm == 0
                ? p(1.95 + .55 * crouch - .9 * brace, 2.6 - 1.04 * crouch + .74 * brace, 1.42 - .42 * peel)
                : p(-.58 + .6 * crouch, 3.22 - .92 * crouch + .76 * brace, -2.86);
        Vec3d wrist = p(side * (2.85 + .55 * crouch - .8 * brace - .95 * high),
                2.43 + 2.26 * high - plant - .57 * crouch + .76 * brace + .76 * peel,
                -.24 + 2.16 * side - .83 * peel);
        Vec3d tip = p(side * (3.86 - .66 * plant + .71 * peel), 1.66 + 3.32 * high - 1.54 * plant + 2.94 * peel,
                .48 + 1.97 * side - 2.16 * peel);
        return shape(arm, elbow, wrist, tip);
    }

    /** Crosscut, overhand cut, backhand. Each spent limb circles clear before the next blade passes. */
    private Shape shear(int arm) {
        double launch = SkyShearSpell.leaves(arm);
        double draw = ramp(launch - 12, launch - 4);
        double cut = ramp(launch - 3, launch + 2);
        double follow = ramp(launch - 1, launch + 3.5);
        double through = ramp(launch, launch + 4);
        double peel = ramp(launch + 4, launch + SkyShearSpell.GAP - 1);
        Vec3d grip = SkyShearFx.grip(feet, forward, arm, Math.min(age, launch));
        if (arm == 1) {
            Vec3d elbow = p(1.94, 3.58 + .24 * draw, -1.34 - .52 * draw)
                    .lerp(p(1.52, 2.92, .8), cut).lerp(p(1.35, 3.8, -.94), peel);
            Vec3d wrist = p(1.63 - .62 * draw, 6.06 - .24 * draw, -.55 - .55 * draw)
                    .lerp(p(.54, 3.36, 2.43), ramp(launch - 2.9, launch + 2)).lerp(p(2.85, 4.79, -.55), peel);
            Vec3d tip = grip.lerp(p(.06, 1.26, 4.35), through).lerp(p(3.77, 4.38, -1.5), peel);
            return shape(arm, elbow, wrist, tip);
        }
        int side = 1 - arm;
        double height = 2.76 - .94 * side;
        Vec3d elbow = p(side * (2.1 + .41 * draw), height - .52 * side * draw, -.94 + .56 * side)
                .lerp(p(side * 1.83, height - .31, .93 - arm * .71), cut)
                .lerp(p(side * 1.94, 1.56, -.48 - arm * .55), peel);
        Vec3d wrist = p(side * (3.26 + .27 * draw), 2.95 - .6 * side, -.17 - .92 * draw)
                .lerp(p(side * .69, 2.29, 1.96), follow)
                .lerp(p(side * 3.28, 1.05, -.12), peel);
        Vec3d tip = grip.lerp(p(-side * 1.34, 1.29, 3.52), through).lerp(p(side * 4.02, 1.82, 1.1), peel);
        return shape(arm, elbow, wrist, tip);
    }

    /** Hook the two sails against the slipstream. The high prow rolls up and over as the host turns back. */
    private Shape dash(int arm) {
        double end = release + WaylayDashSpell.DASH;
        double rush = ramp(release, release + 4);
        double stop = ramp(end - 2, end + 2);
        if (arm == 1) {
            Vec3d elbow = p(1.4 - .21 * rush + .55 * stop, 3.73 - .94 * rush + .79 * stop,
                    -.71 + 1.49 * rush - 1.49 * stop);
            double flip = ramp(end - 3, free);
            double arc = Math.sin(Math.PI * flip);
            Vec3d wrist = p(.49 + .66 * flip, 3.29 - .69 * rush + 1.31 * flip + .96 * arc,
                    1.48 + .76 * rush - 3.65 * flip);
            Vec3d tip = p(.08 - .56 * flip, 1.87 + .41 * rush + .89 * flip + 2.38 * arc,
                    2.46 + 1.35 * rush - 6.94 * flip);
            return shape(arm, elbow, wrist, tip);
        }
        int side = 1 - arm;
        double load = ramp(2, release - 1);
        double brake = ramp(end - 1 + .38 * side, free);
        double fold = arm == 2 ? 1 - ramp(3, 7) : 0;
        Vec3d elbow = p(side * (1.87 - .42 * rush + .32 * stop), 1.83 + .48 * side + 1.56 * fold,
                -.14 - .09 * arm - .91 * rush - 1.18 * fold);
        Vec3d wrist = p(side * (2.8 - .18 * load + .36 * stop), 1.73 + .96 * side + .39 * brake,
                -.53 - .11 * load - 1.34 * rush + .34 * stop);
        Vec3d tip = p(side * (2.23 - .53 * load), 1.4 + .36 * side * rush, -1.25 - 1.15 * rush)
                .lerp(p(side * 4.22, 2.47 - side, -.64), brake);
        // The host faces back through the wake on arrival. Let the sail roots follow the
        // dash axis through that turn so each still brakes on its own side of the body.
        Shape sail = shape(arm, elbow, wrist, tip);
        Vec3d root = body.wound().add(left.multiply(side * .85)).add(0, -.24 * side, 0)
                .add(forward.multiply(.56 * side));
        return new Shape(sail.shoulder().lerp(root, ramp(end - 2, end)), elbow, wrist, tip);
    }

    /** Hoist the lintel, cast it away, then heave the new wall up from the ground. */
    private Shape wall(int arm) {
        int side = 1 - arm;
        double shove = StoneFx.SHOVE;
        double thrust = ramp(shove - 4, shove);
        double sink = ramp(shove + 1, release - 4);
        double lift = ramp(release - 4, release + 1);
        double fold = ramp(release + 2, free);
        Vec3d grip = StoneFx.wallGrip(feet, left, arm, Math.min(age, shove));
        Vec3d elbow, wrist, tip;
        if (arm == 1) {
            elbow = p(-.48 + 1.61 * sink, 3.87 - .27 * thrust - .28 * sink + .31 * lift,
                    -1.63 + .57 * thrust + 2.04 * sink);
            wrist = p(-1.05, 2.79 + .19 * thrust, -1.13 + 2.21 * thrust)
                    .lerp(p(.97, 1.35, 2.31), sink)
                    .lerp(p(.83, 4.22, 1.74), ramp(release - 3, release + 1));
            tip = grip.lerp(p(.27, 3.26, 3.33), ramp(shove, shove + 2))
                    .lerp(p(.55, .84, 3.86), ramp(shove + 2, release - 3))
                    .lerp(p(.06, 5.63 - 1.22 * fold, 3.36 - .74 * fold), ramp(release - 3, release + 2));
        } else {
            elbow = p(side * (1.93 - .38 * thrust + .72 * sink - .42 * lift), 1.07 + .86 * thrust + .5 * lift,
                    -.93 + .51 * side + .41 * thrust);
            wrist = grip.add(left.multiply(side * (1.19 - .29 * thrust))).add(0, -.97, 0)
                    .subtract(forward.multiply(.54 - .77 * thrust))
                    .lerp(p(side * 3.21, 1.04, 1.15), sink)
                    .lerp(p(side * 2.95, 3.44 - .52 * fold, 1.46), ramp(release - 3, release + 2));
            tip = grip.lerp(p(side * 1.64, 3.34, 3.19), ramp(shove, shove + 2))
                    .lerp(p(side * 2.38, .36, 2.68), ramp(shove + 2, release - 3))
                    .lerp(p(side * (2.45 + .97 * fold), 4.61 - 1.48 * fold, 2.45), ramp(release - 3, release + 2));
        }
        return shape(arm, elbow, wrist, tip);
    }

    /** Catch the tooth caps on the lock. The elbows start the downstroke before the teeth leave the apex. */
    private Shape faultline(int arm) {
        int side = 1 - arm;
        double lock = FaultlineSpell.TIMING.aimLock();
        double catchBeat = ramp(lock - 1, lock + 2);
        double draw = ramp(lock + 2 + .45 * arm, release - 6);
        double stamp = ramp(release - 6, release - .5);
        double recoil = ramp(release + .25, free);
        Vec3d origin = effect != null ? effect.position() : feet;
        Vec3d grip = StoneFx.toothGrip(origin, forward, arm, Math.min(age, release));
        Vec3d elbow, wrist;
        if (arm == 1) {
            elbow = p(1.35 - .63 * draw + 1.03 * stamp, 4.03 - .41 * catchBeat + 1.05 * draw - 2.29 * stamp,
                    -1.32 - .52 * draw + 2.43 * stamp);
            wrist = p(.15, 5.58 - .62 * catchBeat + .81 * draw, .61 - .8 * draw)
                    .lerp(p(.41, 2.04 + .61 * recoil, 1.43), ramp(release - 4.5, release));
        } else {
            double flank = arm == 0 ? draw - stamp : 0;
            elbow = p(side * (2.28 + .52 * catchBeat - .74 * draw) + .51 * flank,
                    2.14 - .68 * catchBeat + 1.92 * draw - 1.96 * stamp - .4 * flank,
                    -.74 + .54 * side - .54 * draw + .61 * stamp + .81 * flank);
            wrist = p(side * (2.68 + .63 * draw), 3.9 - .48 * catchBeat + 1.54 * draw,
                    .98 - .32 * draw + .42 * side)
                    .lerp(p(side * 2.17, 1.93 + .5 * recoil, 1.34), ramp(release - 4.5, release));
        }
        Vec3d tip = grip.add(left.multiply(.45 * side * recoil)).add(0, .87 * recoil, 0)
                .add(forward.multiply(.51 * recoil));
        return shape(arm, elbow, wrist, tip);
    }

    /** Pry the mouth open, let it leap out of the grip, then pull its vine back as soon as the jaws close. */
    private Shape bite(int arm) {
        int side = 1 - arm;
        double gape = ramp(7, release - 2);
        double strike = ramp(release - 2, release + 2);
        double fling = ramp(release, release + 4);
        double stretch = ramp(release + 3, release + ThornbiteSpell.LUNGE);
        // The server shortens the reach on a catch. Ignore float error at an exact tick boundary.
        double length = effect == null || age < release ? ThornbiteSpell.LENGTH : effect.dir().horizontalLength();
        double snap = release + Math.clamp(Math.ceil(length / ThornbiteSpell.SPEED - 1e-5), 1, ThornbiteSpell.LUNGE);
        double haul = snap + ThornbiteSpell.HOLD;
        double reel = ramp(haul, haul + ThornbiteSpell.RETRACT);
        double close = ramp(snap, snap + ThornbiteSpell.HOLD);
        Vec3d grip = ThornbiteFx.jawGrip(feet, forward, arm, Math.min(age, release));
        if (arm == 1) {
            Vec3d elbow = p(2.29 - .75 * strike, 3.61 + .84 * gape - 1.29 * strike + .39 * reel,
                    -.97 + 1.61 * strike - 1.48 * reel);
            Vec3d wrist = p(1.83, 5.1 + 1.75 * gape, -.84 + 1.46 * gape)
                    .lerp(p(.9, 3.26 - .67 * close, 2.24 + .34 * stretch), ramp(release - 1, release + 3))
                    .lerp(p(.65, 4.17, -.73), reel);
            Vec3d tip = grip.lerp(p(.18, 2.56 - .99 * close, 4.51 + .49 * stretch), fling)
                    .lerp(p(-.44, 4.68, -1.92), reel);
            return shape(arm, elbow, wrist, tip);
        }
        Vec3d elbow = p(side * (2.04 + .57 * gape - .78 * strike + .54 * reel), 2.16 - .93 * gape + .84 * strike,
                -.86 + .35 * side + .64 * fling - .84 * reel);
        Vec3d wrist = p(side * (2.68 + .47 * gape), 2.79 - 1.06 * gape, .45)
                .lerp(p(side * (2.28 - .82 * close), 1.24 + .36 * side, 1.83 + .15 * stretch), fling)
                .lerp(p(side * 3.11, 2.52 + .25 * side, -.33), ramp(haul - 1, haul + 6));
        Vec3d tip = grip.lerp(p(side * (2.02 - 1.42 * close), 1.14, 3.72 + .58 * stretch), fling)
                .lerp(p(side * 3.76, 1.48 + .55 * side, -2.28), reel);
        return shape(arm, elbow, wrist, tip);
    }

    /** A low scoop behind the bud propels it upward as the two outer petals unfurl. */
    private Shape bloom(int arm) {
        int side = 1 - arm;
        double sink = ramp(8, release - 4);
        double heave = ramp(release - 4, release);
        Vec3d grip = SentryBloomFx.budGrip(feet, forward, arm, Math.min(age, release));
        if (arm == 1) {
            Vec3d elbow = p(1.24 + .42 * heave, 2.54 - .42 * sink + .59 * heave, -1.43 - .36 * heave);
            Vec3d wrist = p(2.24, 3.82 - .59 * sink, -.74)
                    .lerp(p(.96, 4.36, -.43), ramp(release - 1, release + 4));
            double toss = ramp(release, release + 4);
            double arc = Math.sin(Math.PI * toss);
            Vec3d tip = grip.lerp(p(1.25, 5.57, 1.68), toss).add(0, .58 * arc, 0).add(left.multiply(.44 * arc))
                    .lerp(p(1.47, 4.96, 2.19), ramp(release + 4, free));
            return shape(arm, elbow, wrist, tip);
        }
        double open = ramp(release - 1, release + 3 + .45 * side);
        Vec3d elbow = p(side * (1.62 + .54 * sink - .62 * heave), 1.48 - .46 * sink + 1.09 * heave,
                -.72 + .66 * side - .87 * open);
        Vec3d wrist = p(side * (2.26 + .47 * sink - .67 * heave), 2.31 - .66 * sink + 1.41 * heave,
                .28 + .59 * side).lerp(p(2.55 * side, 2.27 + .62 * side, -1.4), open);
        Vec3d tip = grip.lerp(p(2.71 * side, 4.38 + .46 * side, .68), ramp(release, release + 3))
                .lerp(p(3.74 * side, 2.41 + .76 * side, -.07), ramp(release + 3, free));
        return shape(arm, elbow, wrist, tip);
    }

    /** Pull the slit open at two different heights. Keep the entire motion relative to the teleporting host. */
    private Shape rift(int arm) {
        int side = 1 - arm;
        double part = ramp(2, release - 1);
        double pass = ramp(release, free);
        if (arm == 1) {
            Vec3d elbow = p(1.46, 3.4 - .61 * part + .93 * pass, -.88 + 1.42 * part - 1.77 * pass);
            Vec3d wrist = p(.63, 3.36 - 1.02 * part, .64 + 1.14 * part)
                    .lerp(p(.95, 4.32, -1.85), ramp(release - 1, free - 1));
            double fold = ramp(release - 1, free);
            Vec3d tip = p(.09, 1.83, 1.12 + 2.18 * part)
                    .lerp(p(.36, 3.84, -2.51), fold).add(0, 1.05 * Math.sin(Math.PI * fold), 0);
            return shape(arm, elbow, wrist, tip);
        }
        Vec3d elbow = p(side * (1.72 + .61 * part - .9 * pass), 2.12 - .89 * side, -.46 - .38 * arm);
        Vec3d wrist = p(side * (1.62 + 1.18 * part), 1.77 - 1.34 * side, .94 + .7 * part)
                .lerp(p(side * 2.39, 2.15 - .68 * side, -1.81), ramp(release - 1, free));
        Vec3d tip = p(side * (.08 + .95 * part), 1.75 - .49 * side, 1.05)
                .lerp(p(side * 2.88, 1.49 - .81 * side, -2.23), pass)
                .add(left.multiply(side * .86 * Math.sin(Math.PI * pass)))
                .add(0, .91 * side * Math.sin(Math.PI * pass), 0);
        return shape(arm, elbow, wrist, tip);
    }

    /** Two opposed orbits thread the core, then the high limb drives it out between them. */
    private Shape well(int arm) {
        int side = 1 - arm;
        double height = GravityWellFx.HOLD;
        double radius = GravityWellSpell.formingRadius(age / release) + .10;
        double wind = ramp(4, release - 1);
        double snap = ramp(release - 3, release + 2);
        double kick = ramp(release, free - 1);
        if (arm == 1) {
            Vec3d elbow = p(2.06 - .34 * snap, 3.91 - .15 * wind + .26 * snap,
                    -1.83 - .57 * wind + 2.37 * ramp(release, release + 4));
            Vec3d wrist = p(.47 + 1.49 * wind - 1.76 * ramp(release - 1, release + 2.5),
                    5.31 + .81 * wind, -2.54 + 1.15 * wind).lerp(p(-.71, 4.05, .42), ramp(release + 1, release + 5));
            Vec3d tip = p(.52, 5.13, -1.42).lerp(p(0, height + .43 * radius, -.9 * radius), wind)
                    .lerp(p(-1.17, 4.63, 2.83), kick).subtract(left.multiply(1.1 * Math.sin(Math.PI * kick)));
            return shape(arm, elbow, wrist, tip);
        }
        double turn = -1.63 + 1.98 * wind;
        double reach = radius + 1.94 * (1 - wind);
        Vec3d elbow = p(side * (2.2 - .56 * wind), height - .75 - 1.06 * side, -.98 + .55 * side);
        Vec3d wrist = p(side * (1.56 + 1.57 * Math.cos(turn - .5)), height - 1.56 * side,
                -side * 2.16 * Math.sin(turn - .5)).lerp(p(2.87 * side, height - .42 * side, -.92), snap);
        Vec3d tip = p(side * .92 * reach * Math.cos(turn), height - .39 * side * reach,
                -side * .92 * reach * Math.sin(turn))
                .lerp(p(3.57 * side, height + 1.04 * side, -2.43), kick);
        return shape(arm, elbow, wrist, tip);
    }
}
