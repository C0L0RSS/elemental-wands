package com.anton.elementalwands.client.blockink;

import static com.anton.elementalwands.client.blockfire.BlockFireKit.*;
import static com.anton.elementalwands.client.blockink.SkyMesh.*;

import com.anton.elementalwands.client.IntroDragonPose;
import com.anton.elementalwands.end.EndIntroTrack;
import net.minecraft.util.math.Vec3d;

/** Attack poses for the existing sky arms. Time is relative to contact, either with the
 * stone or the wing. The elbow tangent is shared by both halves of each arm. */
record SkyLash(double weight, Vec3d shoulder, Vec3d elbow, Vec3d axis, Vec3d wrist, Vec3d tip,
               double age, Vec3d wing) {
    // The first row of stone beyond z=0 may still be missing at a two-chunk portal entry.
    private static final Vec3d MARK = v(13, .014, 2), DRAG = v(-6.5, 0, -.5);
    static final int HOLD = 11;

    static SkyLash at(EndIntroTrack.Scene scene, double tick, int arm) {
        if (arm == 1) {
            int miss = scene.beat("miss"), lash = scene.beat("lash");
            return tick <= miss-46 || tick >= lash+60 ? null : east(scene, tick, miss, lash);
        }
        if (arm == 0) {
            int wound = scene.beat("wound");
            return tick <= wound-42 || tick >= wound+54 ? null : west(scene, tick-wound, wound);
        }
        return null;
    }

    /** Cock the tip back over the elbow. Match its velocity over the ducking dragon
     * to the line into the floor, then let it skid while the shoulder recoils. */
    private static SkyLash east(EndIntroTrack.Scene scene, double tick, int miss, int lash) {
        double t = tick - miss, age = tick - lash;
        double weight = smoothstep((t+46)/20) * (1-smoothstep((age-26)/34));
        double coil = smoothstep((t+36)/18), throwArm = smoothstep((t+22)/22);
        double drive = smoothstep((t+6)/25), lift = smoothstep((age-7)/22);
        Vec3d elbow = v(48+6*coil, 9+4*coil, 6).lerp(v(40, 18, -3), throwArm)
                .lerp(v(29, 9, -4), drive).lerp(v(38, 24, 4), lift);
        Vec3d axis = v(-10, -2, 6).lerp(v(-5, -6, 1), throwArm).lerp(v(-6, -9, 4), lift);
        Vec3d wrist = v(38, 14+4*coil, 14).lerp(v(33, 18, 0), throwArm)
                .lerp(v(16, 2, 1), drive).lerp(v(26, 12, 16), lift);
        Vec3d pass = scene.point("dragon", miss).add(3.4, 6.8, 3.4);
        Vec3d floor = MARK.add(0, .55, 0);
        Vec3d tip;
        if (t < 0) {
            double u = clamp(1+t/18);
            tip = v(42+10*coil, 19+10*coil, 16).lerp(pass, smoothstep(u))
                    .add(floor.subtract(pass).multiply(18*u*u*(u-1)/(lash-miss)));
        } else {
            // Clear the trailing wing, then accelerate through the last few blocks.
            double u = clamp(t/(lash-miss)), arc = 4*u*(1-u);
            tip = pass.lerp(floor, u).add(1.6*arc*arc, 1.8*arc*arc, 0).add(DRAG.multiply(skid(age)))
                    .lerp(v(24, 27, 21), smoothstep((age-15)/19));
        }
        return new SkyLash(weight, v(-2-9*throwArm, -23, -3), elbow, axis, wrist, tip, age, null);
    }

    private static double skid(double age) {
        double brake = 1-clamp(age/13);
        return 1-brake*brake;
    }

    /** The outside wing carries the barb for half a second. The arm yields at the
     * elbow before the grip breaks and the tip whips back out of the slipstream. */
    private static SkyLash west(EndIntroTrack.Scene scene, double age, int wound) {
        double weight = smoothstep((age+42)/19) * (1-smoothstep((age-29)/25));
        double coil = smoothstep((age+35)/15), drive = smoothstep((age+25)/26);
        double stretch = smoothstep((age+2)/(HOLD+6)), recoil = smoothstep((age-7)/19);
        Vec3d wing = IntroDragonPose.wound(scene, wound + clamp(age, 0, HOLD));
        // Bring the elbow toward the watcher so the hooked tip stays clear of the upper arm.
        Vec3d elbow = v(-48, 10+2*coil, 11).lerp(v(-43, 15, 19), drive)
                .lerp(v(-36, 13, 22), stretch).lerp(v(-44, 21, 3), recoil);
        Vec3d axis = v(8, -2, 2).lerp(v(7, 2, -1), drive).lerp(v(3, 2, 11), recoil);
        Vec3d wrist = v(-34, 9+3*coil, 12).lerp(wing.add(-10, 3, 1), drive)
                .lerp(v(-34, 18, 17), recoil);
        double release = clamp((age-HOLD)/17);
        double snap = clamp((age+17)/17);
        Vec3d tip = v(-38, 17+8*coil, 11).lerp(wing, snap*snap)
                .lerp(v(-39, 26, 8), smoothstep(release)).add(0, 4*Math.sin(Math.PI*release), 0);
        return new SkyLash(weight, v(1+4*drive, -21, 10), elbow, axis, wrist, tip, age, wing);
    }

    /** A ridge runs down the cuffs on release, then a smaller one runs back from impact. */
    double tension(double u) {
        double travel = age + (wing == null ? 16 : 0) + 24*(1-u);
        double kick = age - 3 - 17*(1-u);
        return weight * (smoothstep(1-Math.abs(travel)/9) + .72*smoothstep(1-Math.abs(kick)/7));
    }

    void spray(SkyMesh m, boolean detail) {
        if (wing == null) {
            if (age >= 0) splash(m, detail);
        } else if (age > HOLD) {
            // The host owns its wound. Only tear loose ribbons off the departing arm here.
            for (int i = 0; i < (detail ? 12 : 5); i++) {
                double u = (age-HOLD-i*.48)/(12+10*rnd(i*2.3));
                if (u <= 0 || u >= 1) continue;
                Vec3d launch = wing.add(-2-i*.9, 1+i*.46, -i*.33);
                Vec3d flight = v(-5-7*rnd(i+.6), 7+9*rnd(i+2.4), 4-7*rnd(i+5.4));
                Vec3d p = launch.add(flight.multiply(u)).add(0, -12*u*u, 0);
                m.drop(p, flight.add(0, -24*u, 0).normalize(), (.13+.24*rnd(i))*Math.sin(Math.PI*u),
                        TAR, i%3 == 0 ? AMETHYST : PLUM);
            }
        }
    }

    /** A low stain along the actual skid, a broken crown of liquid, then ballistic droplets. */
    private void splash(SkyMesh m, boolean detail) {
        double spread = skid(age+.4), wet = 1-smoothstep((age-31)/29);
        new InkFloor.Pool(MARK, 5.6*spread*wet, age/20, detail).emit(m);
        if (age > 0) {
            new InkFloor.Spot(MARK.add(DRAG.multiply(.54*spread)).add(0, .083, 0),
                    Math.atan2(DRAG.z, DRAG.x), 4.3*spread*wet, 2.4*spread*wet, wet).emit(m);
        }
        for (int i = 0; i < 17; i++) {
            double u = (age+.4)/(13+9*rnd(3.1*i));
            if (u >= 1) continue;
            double a = (i+.25*rnd(i))*TAU/17;
            Vec3d out = v(Math.cos(a), 0, Math.sin(a)), side = UP.crossProduct(out);
            double arc = 4*u*(1-u), height = (2+5.8*rnd(5.1*i+.4))*arc;
            double reach = (3+5*rnd(2.3*i))*Math.sqrt(u);
            Joint last = null;
            for (int j = 0; j <= 4; j++) {
                double f = j*.25;
                Vec3d p = MARK.add(out.multiply(2.8*spread + reach*f*f)).add(0, height*f, 0);
                Vec3d normal = out.multiply(2*reach*f).add(0, height, 0).crossProduct(side).normalize();
                double w = (.14+1.33*(1-f))*arc;
                Joint lip = joint(p, side, normal, w, w*.48);
                if (last != null) m.join(last, lip, j < 4 ? TAR : RIM, j < 4 ? PLUM : AMETHYST);
                last = lip;
            }
            m.face(last.a(), last.b(), last.c(), last.d(), i%3 == 1 ? LILAC : AMETHYST);
        }
        for (int i = 0; i < (detail ? 39 : 17); i++) {
            double a = i*2.4, flight = 16+18*rnd(i+.3), u = clamp(age/flight);
            Vec3d horizontal = v(Math.cos(a), 0, Math.sin(a)).multiply(6+10*rnd(i+.73));
            // The wrist wipes this side of the crown flat as it skids. Keep those drops below the wing.
            double skidSide = Math.max(0, -Math.cos(a));
            double h = (2+6*rnd(i+3.7)) * (1-.62*skidSide*skidSide), w = .14+.29*rnd(i*.87);
            Vec3d p = MARK.add(horizontal.multiply(u)).add(0, 4*h*u*(1-u), 0);
            if (u < 1) m.drop(p, horizontal.add(0, 4*h*(1-2*u), 0).normalize(), w, INK, RIM);
            else new InkFloor.Spot(p, a, w*2.7*wet, w*wet, wet).emit(m);
        }
    }
}
