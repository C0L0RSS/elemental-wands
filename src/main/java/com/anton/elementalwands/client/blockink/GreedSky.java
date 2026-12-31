package com.anton.elementalwands.client.blockink;

import static com.anton.elementalwands.client.blockfire.BlockFireKit.*;
import static com.anton.elementalwands.client.blockink.SkyMesh.*;

import com.anton.elementalwands.end.EndArena;
import com.anton.elementalwands.end.EndIntroTrack;
import net.minecraft.util.math.Vec3d;
import org.joml.Vector3d;
import org.joml.Vector3f;

/** Greed while it is still the sky. All motion is sampled, including the jaw, so a late
 * watcher sees the same pose. The central cleft is also the socket for the return shot and pour. */
final class GreedSky {
    private static final int SIDES = 96, RINGS = 32, CROWN = 8;
    private static final int FIRST_PULL = 124, PULL_GAP = 22;
    private final double time, size, radius, charge, roll, fold;
    private final double age, peel;
    private final boolean detail;
    private final Vec3d centre;
    private final GreedSkyMotion motion;

    GreedSky(EndIntroTrack track, EndIntroTrack.Scene scene, double tick, double waiting, double time, boolean detail) {
        this.time = time;
        this.detail = detail;
        radius = track.poolRadius();
        size = scene == null ? smoothstep(waiting) : clamp(scene.value("pool_r", tick) / radius);
        double z = scene == null ? track.bloom().z : scene.value("pool_cz", tick);
        double drain = scene == null ? 0 : 1 - size;
        age = scene == null ? -1 : tick - scene.beat("form");
        peel = smoothstep((age - 78)/51);
        centre = new Vec3d(track.bloom().x, track.bloom().y - 21 * smoothstep((age - 81)/118), z);
        charge = scene == null ? 0 : scene.value("bloom", tick);
        motion = new GreedSkyMotion(scene, tick);
        fold = smoothstep((.78 - size) / .72);
        roll = 1.64 + .22 * Math.sin(time * .21) + drain * 1.29;
    }

    Vec3d centre() { return centre; }
    boolean visible() { return size >= .002; }

    void draw(SkyMesh m) {
        if (!visible()) return;
        canopy(m);
        mouth(m);
        seams(m);
        arms(m);
        drops(m);
        if (peel > 0 && age < 207) runoff(m);
    }

    /** A logarithmic radial grid keeps the resolution high next to the jaw and coarse
     * beyond the island. Each hit sends a pressure wave out across the folds. */
    private record Ring(double u, double distance, double horizon, double lift, double glow) {}

    private Ring ring(double u) {
        double horizon = smoothstep((u - .56) / .44);
        double distance = 14 * Math.expm1(Math.log1p(radius / 14) * u);
        double wave = motion.pressure(u) * smoothstep(u*7) * (1-.83*horizon);
        double lift = 21 * (1 - Math.exp(-6*u)) - horizon * (34 - 38*fold) + wave*5.2
                + 1.45*charge*Math.sin(15*u - time*2.2) * u;
        return new Ring(u, distance*(1+.064*wave), horizon, lift, .35*wave - .11*u*u);
    }

    private Vec3d surface(double a, double v) {
        var p = surface(a, ring(v), lip(a, OUTER), new Vector3d());
        return new Vec3d(p.x, p.y, p.z);
    }

    private Vector3d surface(double a, Ring row, Vec3d base, Vector3d point) {
        double u = row.u;
        double turn = a + u*roll + .12*Math.sin(5*a + u*6 + time*.32)*u;
        double swell = Math.sin(3*a + 4*u + time*.27) + .6*Math.sin(8*a - 7*u - time*.33)
                + .31*Math.cos(15*a + 14*u + time*.47);
        double dist = row.distance * (1 + .07*swell);
        double billow = (4.5 + u*5.5)*swell + 1.7*Math.sin(19*u + 2*a - time*.55)
                + 1.25*Math.cos(33*u - 5*a + time*.82) - row.horizon*8*Math.sin(11*a + time*.14);
        double h = size*(row.lift + billow*smoothstep(u*4));
        double r = size*dist, depth = 1;
        if (peel > 0) {
            // Three valleys cut into the rim. The intervening folds curl up, whip round the
            // throat and descend one after another. Keep the inner row welded to the lip.
            double strength = peel*smoothstep(u*2.3);
            double reach = reach(a);
            double opening = lobe(a) * (1 + .14*swell + .05*Math.sin(17*a + age*.08));
            double hook = u*u*(3-2*u);
            double wave = Math.sin(5.8*u - age*.13 + 2*a);
            // Turn the last hook toward -Z, behind the braid. The side hooks frame the
            // opening from +Z, even when the ambient roll was different on entry.
            turn += strength*(1.73 - u*roll + .018*(age-143)*(1-hook) - .07*Math.sin(3*a));
            depth -= .57*strength;
            r = lerp(r, (2.3*size + reach*(28+3.7*wave)*opening) * hook, strength);
            double height = 2.7*u*size + opening*reach * (9.8*Math.sin(Math.PI*u) + .32*billow*u
                    + u*(8.4*wave - 6.4 + 6*Math.sin(3*a))) - 4.5*(1-reach)*u;
            // Curled tips skim above the basin even as the last fold tips forward.
            h = lerp(h, Math.max(3.5 - base.y, height), strength);
        }
        return point.set(base.x + r*Math.cos(turn), base.y + h, base.z + depth*r*Math.sin(turn));
    }

    private double reach(double a) {
        return 1 - smoothstep((age-pullBeat(a)+13)/26);
    }

    // The lobe centres at 60, 300 and 180 degrees line up with the left, right and rear arms.
    private static double pullBeat(double a) {
        return FIRST_PULL + PULL_GAP*(1-2/Math.sqrt(3)*Math.sin(a+Math.PI/3));
    }

    private static double lobe(double a) {
        return Math.pow(.5-.5*Math.cos(3*a), .86);
    }

    /** Shining edges and beads trace each receding tongue back into the falling braid. */
    private void runoff(SkyMesh m) {
        for (int i = 0; i < 3; i++) {
            double a = (i+.5)*TAU/3;
            double since = age-pullBeat(a);
            double pull = smoothstep((since+28)/16)*(1-smoothstep((since-3)/18));
            if (pull <= 0) continue;
            for (int side : new int[] {-1, 1}) {
                double edge = a + side*.41;
                Vec3d last = null;
                for (int j = 0; j <= 30; j++) {
                    double u = j/30.;
                    double pulse = smoothstep(1-Math.abs(since+15*(1-u))/8);
                    double w = pull*reach(a)*(.063+.17*Math.sin(Math.PI*u)+.13*pulse);
                    Vec3d p = surface(edge, .99-.85*u).add(0, -1.2*w, 0);
                    if (last != null) m.link(last, p, UP, w, w*.82, mix(PLUM, AMETHYST, pulse), mix(AMETHYST, LILAC, pulse));
                    last = p;
                }
            }
            for (int j = 0; j < (detail ? 22 : 8); j++) {
                double u = fract(since/25 + rnd(j*1.25+i));
                double start = a + (rnd(j*3.6)-.5)*.93;
                Vec3d from = surface(start, .84+.15*rnd(j*4.2));
                double phase = a + u*5.2 - time*1.36;
                Vec3d to = centre.add(1.8*Math.cos(phase), -centre.y*.67, 1.35*Math.sin(phase));
                double arc = Math.sin(Math.PI*u);
                Vec3d p = from.lerp(to,u).add(5*arc*Math.cos(phase), -arc*1.8, 4*arc*Math.sin(phase));
                double w = (.08+.25*rnd(j*5.2))*arc*pull;
                m.drop(p, to.subtract(p).normalize(), w, INK, j%4==0 ? LILAC : AMETHYST);
            }
        }
    }

    private void canopy(SkyMesh m) {
        // Neighbouring quads share all but one corner. Keep the two transformed rows in flight.
        Vec3d[] base = new Vec3d[SIDES+1];
        Vector3f[] current = new Vector3f[SIDES+1], last = new Vector3f[SIDES+1];
        for (int i = 0; i <= SIDES; i++) {
            current[i] = new Vector3f();
            last[i] = new Vector3f();
        }
        Vector3d point = new Vector3d();
        int[] light = new int[SIDES+1];
        double previousV = 0;
        for (int j = 0; j <= RINGS + CROWN; j++) {
            double v = Math.min(j, RINGS) / (double) RINGS;
            Ring row = ring(v);
            double over = Math.max(0, j - RINGS) / (double) CROWN;
            double radial = Math.cos(over*Math.PI*.5), up = Math.sin(over*Math.PI*.5);
            double tex = v - over*.63;
            int innerLight = 0, prevLight = 0;
            for (int i = 0; i <= SIDES; i++) {
                double u = i / (double) SIDES, a = TAU*u;
                if (j == 0) {
                    Vec3d lip = base[i] = lip(a, OUTER);
                    point.set(lip.x, lip.y, lip.z);
                } else if (j <= RINGS) {
                    surface(a, row, base[i], point);
                    if (j == RINGS) base[i] = new Vec3d(point.x, point.y, point.z);
                } else {
                    // Roll back over the rim. Its rounded back becomes visible as the sky draws in.
                    Vec3d rim = base[i].subtract(centre);
                    // As the rim separates, the back folds over each lobe with it.
                    double crest = size*(73 + radial*13*Math.cos(5*a + time*.6));
                    if (peel > 0) crest = lerp(crest, size*8 + radial*lobe(a)*reach(a)*(8+3*Math.sin(3*a)), peel);
                    double height = (1-up)*rim.y + up*crest;
                    point.set(centre.x + radial*rim.x, centre.y + height, centre.z + radial*rim.z);
                }
                m.project(point.x, point.y, point.z, current[i]);
                double shade = .89 + .15*Math.sin(5*a + 12*tex - time*.33)
                        + .09*Math.sin(11*a - 17*tex - time*.43) + row.glow;
                double shine = peel == 0 ? 0 : peel * Math.pow(.5+.5*Math.cos(16*tex + .22*age + 3*a), 6);
                int color = mix(0x180e32, 0xffffff, shade+.37*shine);
                if (j > 0 && i > 0) {
                    // Wind downwards so the underside takes light as the front of the sheet.
                    m.skin(current[i-1], u - 1.0/SIDES, tex, prevLight);
                    m.skin(current[i], u, tex, color);
                    m.skin(last[i], u, previousV, light[i]);
                    m.skin(last[i-1], u - 1.0/SIDES, previousV, innerLight);
                }
                innerLight = light[i];
                light[i] = prevLight = color;
            }
            var swap = last;
            last = current;
            current = swap;
            previousV = tex;
        }
    }

    // The ink parts at a single scar. Both edges follow the same jagged line while closed.
    // The final row is the first row of the canopy. The inner rows recede into the throat.
    private static final double[] LENGTH = {0, .38, .67, .91, 1, 1.04, 1.09, 1.20, 1.32};
    private static final double[] DEPTH = {0, 0, 0, 0, 0, -.4, -.67, -.34, .2};
    private static final double[] WIDTH = {0, 0, 0, 0, 0, .32, 1, 2.7, 5};
    private static final int OUTER = LENGTH.length - 1;

    private Vec3d lip(double a, int ring) {
        double span = LENGTH[ring], x = Math.cos(a), y = Math.sin(a);
        double open = motion.gap(x, y);
        // The inner rows fold flat along the jagged scar. A fan left stretched
        // across a closed mouth cuts straight through it when the lips buckle.
        double k = span < 1 ? lerp(1, span, smoothstep(motion.opening/.38)) : span;
        // The jet pins the wandering joint at the strike point on every client's idle phase.
        double drift = 1 - motion.pinned*smoothstep(1-3*Math.abs(x));
        double tear = drift * (.68 * Math.sin(8*x + time*.63) + .41 * Math.sin(17*x - time*.5) + .29 * Math.sin(28*x));
        double side = y * ((.095 + open*(6.65 + .91*Math.sin(3*a + time*.6))) * Math.min(span, 1) + WIDTH[ring]);
        double xPos = k * (x * (12.8 + motion.brace - 1.47*motion.compression)
                + .4 * Math.cos(5*a)*Math.cos(time*.45)) + .12 * side;
        double up = k * (.52*drift*Math.sin(5*x + time*.5) + .27*tear + x*.85
                + motion.bow*(1-.76*x*x) + motion.flinch*smoothstep(x+.2)) + .54*side + DEPTH[ring];
        double z = side + k * (.32 * x + tear * (1.18 - motion.opening*.92));
        return centre.add(size*xPos, size*(up + 5*motion.opening*Math.max(0, 1-span)), size*z);
    }

    private void mouth(SkyMesh m) {
        double heat = motion.heat;
        int hot = mix(AMETHYST, 0xe571d9, heat);
        int[] bands = {0x080611, 0x0b0712, 0x130b1c, 0x211026, hot, 0x130b20, TAR, INK};
        Vec3d[] last = new Vec3d[LENGTH.length];
        for (int i = 0; i <= SIDES; i++) {
            double a = i * TAU/SIDES;
            double flash = motion.lipFlash(Math.cos(a));
            Vec3d prev = null, inner = null;
            for (int k = 0; k <= OUTER; k++) {
                Vec3d p = lip(a, k);
                if (k > 0 && i > 0) {
                    int color = bands[k-1];
                    double vein = .5 + .31*Math.sin(7*a + k*2 - time*.66) + .23*Math.cos(13*a + k + time*.85);
                    if (k < 5) color = mix(color, 0x812495, heat * vein * .10 * k);
                    if (k == 5) color = mix(RIM, hot, vein + .28 + .29*heat);
                    if (k == 6 || k == OUTER) color = mix(color, PLUM, vein);
                    if (flash > 0 && k == 5) color = mix(color, StolenBreath.CORE, flash);
                    if (flash > 0 && k == 6) color = mix(color, StolenBreath.FLAME, .68*flash);
                    m.face(inner, last[k], p, prev, color);
                }
                inner = last[k];
                last[k] = prev = p;
            }
        }
        // The staggered teeth hinge out with their own section of jaw. The roots are
        // still visible as the points tuck back behind the rim.
        for (int i = 0; i < 25; i++) {
            double x = (i - 12 + (rnd(i*1.37)-.5)*.42) / 13.3;
            double side = i % 2 == 0 ? -1 : 1;
            double a = side * Math.acos(x);
            double open = motion.gap(x, Math.sin(a));
            double show = smoothstep((open-.055)/.36);
            if (show <= 0) continue;
            Vec3d p = lip(a, 4);
            boolean fang = Math.abs(i - 12) == 8 || Math.abs(i - 12) == 5;
            double length = (1.6 + 1.52*rnd(i*7.1) + (fang ? 1.64 : 0)) * size * show * (.47+.53*open);
            double w = (.49 + .23*rnd(i*.71) + (fang ? .12 : 0)) * size * Math.sqrt(show);
            Vec3d tip = p.add((-x*.41 + .19*Math.sin(i*2.34))*length,
                    (side < 0 ? -.5-.56*show : .51-.73*show)*length, -side*length*(side < 0 ? .83 : 1.02));
            m.link(p.add(0, size*.19, side*w*.22), tip, X, w, w*(fang ? .2 : .41), 0xffedd5, 0xad86b9);
        }
        double show = smoothstep((motion.opening - .03)/.32);
        if (show > 0) breath(m, show);
    }

    /** Three currents of stolen breath squeeze into a single point just before the snap. */
    private void breath(SkyMesh m, double show) {
        // Grow the hard violet centre down from the palate. Keep its roots buried as
        // the jaw recoils around the fixed point where both beams meet the sky.
        double pinch = motion.compression;
        double core = size * show * (.76 + .19*motion.opening + .12*motion.stolen
                + .21*motion.shock - .37*pinch);
        Vec3d socket = centre.add(0, size*(5*motion.opening+.31), 0);
        for (int i = 0; i < 9; i++) {
            double a = i * TAU/9 + .31*time;
            double h = core * (.65 + rnd(7.8*i)*.49);
            Vec3d p = centre.add(core*Math.cos(a), h*.92, core*Math.sin(a));
            m.link(socket, p, X, h*.55, h*.40, 0x150c20, PLUM);
            int edge = mix(AMETHYST, LILAC, motion.stolen*.67 + .73*motion.shock);
            m.link(p, p.add(0, -.41*h, 0), X, h*.44, h*.25, RIM, edge);
        }

        double hold = size * show * motion.stolen;
        if (hold < .01) return;
        // Each current visibly runs inward, winding tighter as the stored breath brightens.
        double turn = time*1.76 + pinch*3.6;
        for (int i = 0; i < 3; i++) {
            Vec3d last = null;
            double lastWidth = 0;
            for (int j = 0; j <= 22; j++) {
                double u = j/22.0, a = turn - u*3.54 + TAU*i/3;
                double r = (1-u)*hold*(1-.53*pinch);
                double z = Math.sin(a)*r*4.34*motion.opening;
                Vec3d p = centre.add(Math.cos(a)*r*8.45, r*.62 + .54*z, z);
                double surge = Math.pow(.5 + .5*Math.cos(u*8 - turn*2.7 + i), 4);
                double w = (.025 + .32*u + .18*surge)*hold*smoothstep(u/.17);
                int edge = mix(AMETHYST, LILAC, .59*u + .41*surge + .28*pinch);
                if (last != null) m.link(last, p, UP, lastWidth, w, mix(0x7736ac, LILAC, surge*.76), edge);
                last = p;
                lastWidth = w;
            }
        }
        for (int i = 0; i < 23; i++) {
            double a = i*2.4 + turn;
            double r = (.23 + rnd(i*3.32)*.93)*hold*(1.36-.70*pinch);
            Vec3d p = centre.add(Math.cos(a)*r, (.66*Math.sin(i*2.97+time*3)-.42)*r - .30*hold, Math.sin(a)*r);
            double w = (.28 + rnd(i)*.37) * hold * (1.14-.48*pinch);
            int glow = mix(i%3==0 ? 0xff67d8 : 0xcd44ae, 0xffdeff, .85*pinch);
            m.link(p.add(0, w, 0), p.add(0, -w, 0), X, w, w*.81, glow, i%5==0 ? 0xfff1fe : 0xffafe9);
        }
    }

    /** Raised knots of amethyst grow through the folds at the corners of the split. */
    private void seams(SkyMesh m) {
        for (int i = 0; i < 6; i++) {
            double base = (i%2 == 0 ? 0 : Math.PI) + (i/2 - 1)*.6;
            Vec3d last = null;
            for (int j = 0; j <= 14; j++) {
                double v = .025*j;
                double a = base + .45*Math.sin(v*9+i)*v + .042*Math.sin(j*1.87+i);
                double w = (.07 + (1-v*2.7) * (.46 + .36*Math.cos(j*1.2+i))) * size;
                double flash = Math.pow(.5+.5*Math.cos(2.1*time-23*v-i), 4);
                Vec3d p = surface(a, v).add(0, -.25*w, 0);
                int edge = mix(RIM, LILAC, .17 + flash*.55 + motion.pressure(v)*.51);
                if (last != null) m.link(last, p, UP, w, w*.73, INK, edge);
                if ((j+i)%5 == 1) {
                    double knot = w + size*(.48+.46*flash);
                    Vec3d tip = p.add(0, -knot*1.24, 0);
                    m.link(p.add(0, size*.45, 0), tip, X, knot, knot*.68, PLUM, AMETHYST);
                    m.link(tip, tip.add(0, -knot*.33, 0), X, knot*.61, knot*.45, edge, LILAC);
                }
                last = p;
            }
        }
    }

    /** Three articulated arms like the copy's. Two cubic curves meet at each elbow
     * with the same tangent. The last joints lag behind the roots and flex on the hit. */
    private void arms(SkyMesh m) {
        double feed = clamp(charge);
        for (int i = 0; i < 3; i++) {
            double a = switch (i) {
                case 0 -> 3.35;
                case 1 -> -.08 + (.48 - .68*motion.recoil)*feed;
                default -> 4.6 - motion.sweep();
            };
            double span = i == 2 ? .67 : .54;
            double phase = time*.56 + i*2.1;
            double free = i == 1 ? 1-motion.recoil : 1;
            double bend = motion.pressure(span+.08)*free;
            double flick = motion.pressure(span+.36)*free;
            double chase = motion.chase(i);
            Vec3d root = surface(a - span*roll, span).add(0, size*2, 0);
            Vec3d radial = v(Math.cos(a), 0, Math.sin(a));
            Vec3d side = radial.crossProduct(UP).multiply(i == 1 ? 1 : -1);
            Vec3d down = root.add(radial.multiply(6*size)).add(0, (-22+7*chase)*size, 0);
            double y = (i == 2 ? -7 : -16) + 4.6*Math.sin(phase)
                    + 5*fold + 2.75*bend - 2.2*motion.brace + 11*chase;
            double reach = 47 + 5*Math.cos(phase*.74) - 4*feed - 4.5*motion.brace + 3.4*bend + 10*chase;
            Vec3d pivot = i == 2 ? centre.add(0, 0, 23*size*motion.beckon()) : centre;
            Vec3d elbow = pivot.add(radial.multiply(size*reach))
                    .add(side.multiply(size*5*Math.sin(phase-1))).add(0, y*size, 0);
            Vec3d axis = side.multiply(size*(16 + 3*bend)).add(radial.multiply(-size*(6 + 7*feed)));
            Vec3d wrist = pivot.add(radial.multiply(size*(30 + 5*Math.cos(phase-2) - 3.2*motion.brace + 4*chase)))
                    .add(side.multiply(size*(23 + 8*Math.sin(phase-2) + 5*flick))).add(0, size*(y+4 + 7*feed), 0);
            Vec3d tip = pivot.add(radial.multiply(size*(31 + 6*Math.sin(phase-3.1) + 6*flick - 8*motion.brace + 5*chase)))
                    .add(side.multiply(size*(9 + 9*Math.cos(phase-3))))
                    .add(0, size*(2 + 6*Math.sin(phase-2.6) + 6*feed + 5*flick - 2.6*motion.brace + 8*chase), 0);
            // The same arm grows taut in the attack. Its socket never leaves the moving sheet.
            SkyLash lash = motion.lash(i);
            if (lash != null) {
                down = down.lerp(root.add(lash.shoulder()), lash.weight());
                elbow = elbow.lerp(lash.elbow(), lash.weight());
                axis = axis.lerp(lash.axis(), lash.weight());
                wrist = wrist.lerp(lash.wrist(), lash.weight());
                tip = tip.lerp(lash.tip(), lash.weight());
            }
            Vec3d before = elbow.subtract(axis), after = elbow.add(axis);
            Vec3d last = root, across = side;
            Joint join = null;
            for (int j = 0; j <= 24; j++) {
                double u = j/24.0;
                Vec3d p = j <= 12 ? curve(root, down, before, elbow, 2*u) : curve(elbow, after, wrist, tip, 2*u - 1);
                // Left, right, middle. Each fingertip reaches the braid as its fold falls in.
                double curl = 0;
                if (peel > 0) {
                    double beat = FIRST_PULL + PULL_GAP*i;
                    double snap = smoothstep((age-beat+28-(1-u)*23)/28) * smoothstep(u*4);
                    Vec3d target = centre.add(1.5*Math.cos(a), -centre.y*(.22+.56*u), 1.5*Math.sin(a));
                    curl = Math.sin(Math.PI*snap);
                    p = p.lerp(target,snap).add(side.multiply(curl*5*u));
                }
                Vec3d along = j == 0 ? DOWN : p.subtract(last).normalize();
                across = across.subtract(along.multiply(across.dotProduct(along))).normalize();
                Vec3d normal = along.crossProduct(across);
                double wave = lash == null ? 0 : lash.tension(u);
                double w = size * (.24 + 3.35*Math.pow(1-u, 1.22));
                if (lash != null) w += lash.weight()*.44*u*u + .34*wave;
                Joint next = joint(p, across, normal, w, w);
                if (join != null) {
                    int edge = j%3 == 1 ? 0x422f52 : 0x2c1f3e;
                    m.join(join, next, j%3 == 0 ? INK : TAR, wave > 0 ? mix(edge, RIM, wave) : edge);
                    if (j%3 == 1 && j < 22) {
                        double light = (j%6 == 4 ? .84 : .11 + .28*feed)
                                + .38*motion.pressure(span+.36*u) + .54*curl + .79*wave;
                        m.link(last.lerp(p, .44-.17*wave), last.lerp(p, .7+.21*wave), across, w*1.16, w*1.15,
                                mix(PLUM, AMETHYST, light), mix(RIM, LILAC, light));
                    }
                }
                if (j == 24) {
                    double reachTip = lash == null ? 0 : lash.weight();
                    m.link(p.subtract(along.multiply((.48+.67*reachTip)*size)),
                            p.add(along.multiply((.97-.68*reachTip)*size)), across,
                            (.51+.45*reachTip)*size, (.32+.15*reachTip)*size,
                            wave > 0 ? mix(AMETHYST, LILAC, wave) : AMETHYST, LILAC);
                }
                join = next;
                last = p;
            }
            if (lash != null) lash.spray(m, detail);
        }
    }

    private static final Vec3d DOWN = UP.multiply(-1);

    private static Vec3d curve(Vec3d a, Vec3d b, Vec3d c, Vec3d d, double t) {
        double u = 1 - t;
        return a.multiply(u*u*u).add(b.multiply(3*t*u*u)).add(c.multiply(3*t*t*u)).add(d.multiply(t*t*t));
    }

    private void drops(SkyMesh m) {
        // Fine, uneven runs gather into beads, tear free and fall.
        int count = detail ? 102 : 34;
        for (int i = 0; i < count; i++) {
            double angle = rnd(1.7*i)*TAU;
            double k = .44 + .51*rnd(3.9*i+1);
            Vec3d root = surface(angle, k);
            double age = fract(time / (4.2 + 2*rnd(i*7.7)) + i*.367);
            double grow = smoothstep(age/.56);
            double stretch = grow * (1 - smoothstep((age - .56) / .28));
            double base = (1.7 + 17 * Math.pow(rnd(i*5.3), 2)) * size;
            // Leave the flight path clear. Over the island, hanging ink ends at the height
            // of the cleft and falling beads dissolve. At the horizon the run can be much longer.
            double radius = Math.hypot(root.x - centre.x, root.z - centre.z) / size;
            // A strand from the far rim can find itself over the island as the sky shrinks.
            double fringe = smoothstep((radius - 50) / 26)
                    * smoothstep((root.horizontalLength() - EndArena.FOOTPRINT_RADIUS) / 15);
            double room = Math.max(.2*size, (root.y - centre.y)*.63);
            base = lerp(Math.min(base, room), base, fringe);
            double length = base * (1 + .45*stretch);
            double w = size * (.42 + rnd(i*3.1)*1.02);
            Vec3d mid = root.add(.16*base*Math.sin(angle + time*.46), -length*.25, 0);
            Vec3d tip = mid.add(0, -length * .75, 0);
            m.link(root.add(0, w, 0), mid, X, w*1.3, w*.29, TAR, PLUM);
            m.link(mid, tip, X, w*.32, w*.085, INK, i%3 == 0 ? AMETHYST : RIM);
            double fall = Math.max(0, age - .56);
            // Once the thread lets go it retracts, while the bead keeps its release height.
            Vec3d p = fall == 0 ? tip : tip.add(0, length - 1.45*base - 155*fall*fall*size, 0);
            double bead = w * .56 * grow * (1 - smoothstep(fall*2.4));
            bead *= smoothstep(((p.y - centre.y)/size + 3.5 + 15*fringe) / 5);
            m.link(p.add(0, bead, 0), p.add(0,-bead*1.7,0), X, bead*.75, bead, INK, i%4==0 ? AMETHYST : RIM);
        }

        // The same loose flecks that orbit the copy. They drift back into the ink.
        for (int i = 0; i < (detail ? 85 : 21); i++) {
            double a = i*2.4 + time*.065;
            double k = .18 + .46*rnd(i*1.8);
            Vec3d root = surface(a, k);
            double age = fract(time / (3 + 2*rnd(i*4.6)) + i*.263);
            double w = size * (.085 + .34*rnd(i*2.2)) * Math.sin(Math.PI*age);
            Vec3d p = root.add(0, -(1-age)*(8+17*rnd(i*1.1))*size, 0);
            w *= smoothstep(((p.y-centre.y)/size + 4)/6);
            Vec3d along = v(Math.cos(time+i), 0, Math.sin(time+i));
            m.link(p.add(0, w, 0), p.add(0, -w, 0), along, w, w, i%3==0 ? AMETHYST : TAR, i%3==0 ? LILAC : PLUM);
        }
    }
}
