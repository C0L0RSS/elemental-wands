package com.anton.elementalwands.client.blockink;

import static com.anton.elementalwands.client.blockfire.BlockFireKit.*;

import com.anton.elementalwands.end.EndIntroTrack;

/** One pose of the living sky. Sample the same impulses at the jaw, the folds and finally
 * the arm tips. The delay is a distance along the skin, independent of the render rate. */
final class GreedSkyMotion {
    private static final double ABSENT = Double.NEGATIVE_INFINITY;
    private final double tick, arrival, turn, repel, contact, strike, swallow, pour, touch;
    private final EndIntroTrack.Scene fullScene;
    private final int[] hits;
    private final double intake, exhale, lead;
    final double opening, brace, compression, stolen, shock, recoil, bow, heat, flinch, pinned;

    GreedSkyMotion(EndIntroTrack.Scene scene, double tick) {
        this.tick = tick;
        boolean full = scene != null && scene.full();
        fullScene = full ? scene : null;
        double watch = full ? tick - scene.beat("under") - 37 : ABSENT;
        arrival = full ? tick - scene.beat("arrive") : ABSENT;
        turn = full ? tick - scene.beat("turn") : ABSENT;
        repel = full ? tick - scene.beat("repel") : ABSENT;
        contact = full ? tick - scene.beat("bloom") : ABSENT;
        strike = full ? tick - scene.beat("back") : ABSENT;
        double burst = full ? tick - scene.beat("burst") : ABSENT;
        swallow = full ? tick - scene.beat("quiet") : ABSENT;
        pour = scene == null ? ABSENT : tick - scene.beat("sag");
        touch = scene == null ? ABSENT : tick - scene.beat("touch");
        hits = full ? scene.hits() : null;

        // Buckle away from the first spit. The scar stays shut until the full breath lands.
        flinch = 4.3*pulse(repel-5, 5, 14) - 1.3*pulse(repel-19, 12, 19);
        brace = .68*pulse(watch, 38, 32) + pulse(contact+7, 47, 19);
        compression = smoothstep((strike+55)/45) * (1-smoothstep((strike+2)/9));
        stolen = smoothstep(contact/76) * (1-smoothstep((strike+10)/9));
        shock = shots(0);
        // Hold the seam together under the jet. One edge rips free before the other.
        pinned = pin(contact);
        double tear = smoothstep((contact-7)/4);
        intake = .23*tear + .73*smoothstep((contact-7)/13)
                + .14*pulse(contact-19, 12, 18) - .13*pulse(contact-41, 19, 26)
                + .11*pulse(strike+53, 21, 22) - .38*compression;
        exhale = .57 + .18*pulse(strike-12, 10, 14) + .10*shock
                + .41*smoothstep((burst+18)/39) + .09*pulse(burst-28, 17, 29);
        lead = .14*tear*pulse(contact-7, 7, 20) - .10*pulse(contact-26, 13, 25)
                - .11*pulse(strike+18, 26, 13) + .12*pulse(burst-6, 19, 24);
        opening = gap(0, 0);
        // The eastern arm pulls away from the camera during the dragon's death close-up.
        recoil = smoothstep(strike/68) * (1-smoothstep(burst/86));

        // The scar buckles around its fixed socket, first swallowing and then giving up its mass.
        double gulp = pulse(swallow-13, 12, 25);
        double gather = pulse(pour-28, 60, 47);
        bow = -1.72*brace + impactBow(contact) + 1.5*compression
                - 1.5*shock + 2.75*gulp - 1.1*pulse(swallow-37, 20, 28)
                - 3.6*gather + 1.65*pulse(touch+5, 23, 18);
        heat = clamp(.46*brace + .59*opening + .33*compression + .56*shock + .93*gulp + .55*gather);
    }

    private static double pin(double age) {
        return smoothstep((age+4)/4) * (1-smoothstep((age-7)/5));
    }

    private static double impactBow(double age) {
        return 2.8*pulse(age-8, 8, 21) + 3.7*pulse(age-5, 5, 7);
    }

    /** The jet rides the closed lip upward, then enters the throat at its fixed socket. */
    static double impactLift(double age) {
        return pin(age) * (impactBow(age) - 1.72*pulse(age+7, 47, 19));
    }

    double lipFlash(double x) {
        return pulse(contact-1.5-7*Math.abs(x), 1.5, 5);
    }

    /** Open the space under the mouth on the first lap. The back curl swings out, then
     * reaches into the wake after the dragon banks past the watcher. */
    double sweep() {
        return .76*pulse(arrival+6, 81, 54);
    }

    // Draw the far arm forward as it lifts. A higher lift pushes the tip through the canopy.
    double beckon() {
        return pulse(arrival-17, 50, 42);
    }

    SkyLash lash(int arm) {
        return fullScene == null ? null : SkyLash.at(fullScene, tick, arm);
    }

    /** The arms lift in sequence above each pass. Keep the wing clear of the next bend. */
    double chase(int arm) {
        return switch (arm) {
            case 1 -> .95*pulse(arrival+84, 38, 43);
            case 2 -> 1.16*pulse(arrival-12, 92, 64) + pulse(turn+56, 51, 57);
            case 0 -> pulse(turn+8, 52, 54);
            default -> 0;
        };
    }

    /** Close across the teeth from one corner to the other. Leave a narrow return jet
     * after the snap and take the last fragments through the other corner. */
    double gap(double x, double y) {
        double phase = .5 + .32*x - .18*y;
        double bite = smoothstep((strike+12-3*phase)/7);
        double fire = smoothstep((strike+.5-1.5*phase)/7);
        double seal = smoothstep((swallow+2-8*(1-phase))/11);
        return Math.max(0, (intake+lead*y)*(1-bite) + (exhale+lead*y)*fire*(1-seal));
    }

    /** Moving ridges followed by a shallower trough. Intake runs inward and the blow
     * rolls outward. A later impact can begin before its predecessor reaches the rim. */
    double pressure(double u) {
        double delay = u*36;
        return .49*wave(repel-delay) + .9*wave(contact-delay) + shots(delay)
                + 1.13*wave(swallow-9-delay) + .78*wave(touch-delay)
                - .68*pulse(contact+delay+5, 19, 11)
                - .79*pulse(strike+delay+8, 18, 10)
                - .67*pulse(pour+delay-26, 22, 18);
    }

    private double shots(double delay) {
        if (hits == null || hits.length == 0 || strike < delay || tick-delay > hits[hits.length-1]+30) return 0;
        double kick = wave(strike-delay);
        // The first lash flies from the snap to the catch. Then the sky recoils at
        // each launch, before the other end of the beam strikes the dragon.
        for (int i = 1; i < hits.length; i++) kick += .72*wave(tick-delay-(hits[i]-StolenBreath.PULSE_TICKS));
        return kick;
    }

    private static double wave(double t) {
        return pulse(t-5, 5, 10) - .45*pulse(t-15, 10, 14);
    }

    private static double pulse(double t, double rise, double fall) {
        if (t <= -rise || t >= fall) return 0;
        return smoothstep(t < 0 ? 1+t/rise : 1-t/fall);
    }
}
