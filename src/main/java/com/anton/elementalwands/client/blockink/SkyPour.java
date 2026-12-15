package com.anton.elementalwands.client.blockink;

import static com.anton.elementalwands.client.blockfire.BlockFireKit.*;
import static com.anton.elementalwands.client.blockink.SkyMesh.*;

import net.minecraft.util.math.Vec3d;

/** Three surges of ink pour into the copy. The last one runs into its wand hand. */
record SkyPour(Vec3d centre, Vec3d feet, int hand, double drape, double top, double formed,
               double time, double sinceTouch, boolean detail) {
    // Match CopyForming's eased growth at the knees and waist so the pour touches the skin.
    private double height() {
        return .75*smoothstep(formed/.3) + .75*smoothstep((formed-.3)/.25)
                + .39*smoothstep((formed-.75)/.2);
    }

    void draw(SkyMesh m) {
        double rise = height();
        if (sinceTouch >= 0) pool(m, rise);
        double reach = smoothstep((formed - .75) / .2);
        Vec3d handAt = feet.add(hand * .36, .87, .15);
        Vec3d to = feet.add(0, Math.max(.04, rise-.046), 0).lerp(handAt, reach);
        Vec3d start = centre.lerp(handAt, top);
        double span = (start.y - to.y) * drape;
        if (span < .01) return;
        double braid = 1 - smoothstep((formed - .57) / .17);
        double spreadAtRoot = smoothstep(span / 9);
        for (int i = 0; i < 3; i++) {
            // One ribbon at a time uncoils from the braid. The two shoulders drink first.
            double full = i == 0 ? 1 : 1 - smoothstep((formed - (i==1 ? .66 : .73)) / .13);
            if (full < .01) continue;
            double phase = i * TAU/3;
            double strength = full * smoothstep(span / 2.5);
            Joint last = null;
            for (int j = 0; j <= 64; j++) {
                double u = j / 64.0, h = (1-u)*span;
                double t = lerp(top, 1, u);
                double turn = phase + u*8.5 - time*1.36;
                double co = Math.cos(turn), si = Math.sin(turn);
                double spread = smoothstep(t*5);
                double surge = Math.exp(-Math.pow((sinceTouch-121-i*22-25*u)/7.2, 2));
                double r = (4.2*(1-u)*(1-u) + (1.68+3.75*surge)*Math.sin(Math.PI*u) + .18)
                        * strength * spread * spreadAtRoot;
                double fan = (1-braid) * spread;
                double trail = (1 - Math.exp(-h*1.68)) * (1 - smoothstep((top - .41)/.59));
                double side = (i == 0 ? hand : -hand) * (2.58 + .29*Math.sin(time*1.44 + h*1.35) + (i == 2 ? .76 : 0));
                // Coil around each shoulder, then tug free as the final strand reaches the hand.
                double twist = phase + 3.8*h - 4*time;
                double curl = .38*Math.sin(3*h)*Math.exp(-h*.72);
                double x = lerp(co*r, side*trail + curl*Math.cos(twist), fan);
                double z = lerp(si*r*.72, (-.52 - .34*Math.sin(h*.83+phase))*trail + curl*Math.sin(twist), fan);
                Vec3d p = start.lerp(to, u*drape).add(x, 0, z);
                double pulse = Math.pow(.5 + .5 * Math.cos(19*u - 7*time + phase), 5);
                double width = (.123 + .94*(1-t)*(1-t) + top*.36*Math.exp(-u*6)) * strength
                        * (.52 + .48*braid) * (1+.34*pulse+.67*surge);
                Vec3d axis = v(co, 0, si);
                Joint next = joint(p, axis, axis.crossProduct(UP), width*1.25, width);
                if (last != null) {
                    int light = mix(0x9487ae, 0xffffff, .6*pulse+.76*surge);
                    // The same surface and elongated grain as the sky, pulled down the strands.
                    double a = i*.31;
                    double v = .07 + .82*u;
                    m.skin(last.a(), a, v-.82/64, light);
                    m.skin(last.b(), a+.035, v-.82/64, light);
                    m.skin(next.b(), a+.035, v, light);
                    m.skin(next.a(), a, v, light);
                    m.face(last.b(), last.c(), next.c(), next.b(), mix(PLUM, LILAC, .69*surge+.45*pulse));
                    m.skin(last.c(), a+.035, v-.82/64, light);
                    m.skin(last.d(), a+.07, v-.82/64, light);
                    m.skin(next.d(), a+.07, v, light);
                    m.skin(next.c(), a+.035, v, light);
                    m.face(last.d(), last.a(), next.a(), next.d(), mix(TAR, RIM, .6*pulse+surge));
                } else {
                    m.face(next.a(), next.b(), next.c(), next.d(), TAR);
                    if (i == 0 && top > 0) m.link(p, p.add(0, width*1.6, 0), X, width*1.36, width*.67, PLUM, AMETHYST);
                }
                last = next;
            }
        }
    }

    /** The footprint swells on impact. Crooked currents turn inwards and gather at the boots. */
    private void pool(SkyMesh m, double rise) {
        double age = sinceTouch / 20;
        double swell = smoothstep(sinceTouch/8) * (1 + .23*Math.sin(age*9)*Math.exp(-age*1.45));
        double scale = swell * (1 - smoothstep((formed-.72)/.21));
        if (scale < .001) return;
        double radius = (1.62-.81*formed)*scale;
        int sides = 72;
        Vec3d[] last = new Vec3d[sides+1];
        double prevV = 0;
        for (int ring = 0; ring <= 13; ring++) {
            double u = Math.min(1,ring/12.);
            double v = .065 + .84*u;
            double wave = .5 + .5*Math.cos(16*u + age*5.5);
            Vec3d prev = null, inner = null;
            for (int i = 0; i <= sides; i++) {
                double s = i/(double)sides, a = s*TAU + .73*u - age*.55;
                double curl = .12*Math.sin(4*a+age*1.6) + .07*Math.sin(7*a-age*.73) + .045*Math.cos(13*a+age);
                double r = radius*u*(1+u*curl);
                double rim = Math.pow(u, 9);
                double height = .018 + .056*wave*u + .18*Math.pow(1-u,4) + rim*(.034+.019*Math.sin(6*a+age*4));
                Vec3d p = feet.add(r*Math.cos(a), .008 + (ring==13 ? 0 : scale*height), .85*r*Math.sin(a));
                if (ring > 0 && i > 0) {
                    if (ring==13) m.face(inner,last[i],p,prev,INK);
                    else {
                        int col = mix(0x8676a9,0xffffff,.29+.49*wave+.23*rim);
                        m.skin(inner, (i-1.)/sides, prevV, col);
                        m.skin(last[i], s, prevV, col);
                        m.skin(p, s, v, col);
                        m.skin(prev, (i-1.)/sides, v, col);
                    }
                    // Broken, bright glints run along the ink's outer lip.
                    if (ring==12) {
                        double shine = Math.pow(.5+.5*Math.sin(5*a+age*3.5+curl*8), 3);
                        m.link(prev,p,UP,scale*(.011+.024*shine),scale*(.012+.021*shine),RIM,mix(PLUM,LILAC,shine));
                    }
                }
                inner = last[i];
                last[i] = prev = p;
            }
            prevV = v;
        }
        // Filaments flick up from the pool, then wind round the part that is taking shape.
        double coat = scale * (1-smoothstep((formed-.47)/.18));
        for (int i = 0; i < 3; i++) {
            Vec3d lastPoint = null;
            double phase = i*TAU/3 + age*1.84;
            for (int j = 0; j <= 22; j++) {
                double u = j/22., a = phase + 2.55*u;
                double r = lerp(radius*.84, .33, smoothstep(u*1.45)) * (1-.6*smoothstep((u-.79)/.21));
                double y = .072 + (.025 + .057*Math.sin(phase*2) + rise)*smoothstep((u-.15)/.85);
                Vec3d p = feet.add(r*Math.cos(a),y,r*.77*Math.sin(a));
                double w = coat*(.015+.045*Math.sin(u*Math.PI));
                if (lastPoint != null) m.link(lastPoint,p,UP,w,w*.88,TAR,mix(RIM,LILAC,.6*u));
                lastPoint=p;
            }
        }
        for (int i=0; i<(detail ? 25 : 11); i++) {
            double u = fract(age*(.7+.44*rnd(i*8.32))+rnd(i*5.62));
            double a = i*2.4 + .54*age + .88*u;
            double r = .42 + u*radius*(.24+.66*rnd(i*3.7));
            Vec3d p = feet.add(Math.cos(a)*r, .085 + (1-u)*rise + u*(1-u)*(1.2+1.7*rnd(i*8.1)), Math.sin(a)*r*.85);
            double w = (.022+.047*rnd(i*1.77))*Math.sin(Math.PI*u)*coat;
            Vec3d dir = v(Math.cos(a),1.45-3*u-rise,Math.sin(a)).normalize();
            m.drop(p,dir,w,i%2==0 ? INK : TAR,i%4==0 ? LILAC : AMETHYST);
        }
    }
}
