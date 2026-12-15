package com.anton.elementalwands.client.blockspace;

import static com.anton.elementalwands.client.blockfire.BlockFireKit.TAU;
import static com.anton.elementalwands.client.blockfire.BlockFireKit.UP;
import static com.anton.elementalwands.client.blockfire.BlockFireKit.smoothstep;
import static com.anton.elementalwands.client.blockspace.BlockSpaceKit.*;

import com.anton.elementalwands.entity.TimeEchoEntity;
import com.anton.elementalwands.entity.TimeCrystalEntity;
import com.anton.elementalwands.shard.ShardContent;
import com.anton.elementalwands.shard.ShardRules;
import com.anton.elementalwands.util.DejaVu;
import net.minecraft.util.math.Vec3d;

final class ClockFx {
    private ClockFx() {}

    private static Vec3d along(double a) { return new Vec3d(Math.sin(a), 0, Math.cos(a)); }

    private static void stroke(BlockSpaceMesh m, Vec3d a, Vec3d b, double w, int band, int seed) {
        Vec3d delta = b.subtract(a);
        if (delta.lengthSquared() < 1e-6) return;
        piece(m, a.lerp(b, .5), delta.length(), w, w, band, seed, flowAxes(delta, UP, 0), DEFAULT);
    }

    /** Stepped glass bowls, solid amethyst caps and a column of falling sand. */
    private static void hourglass(BlockSpaceMesh m, Vec3d p, double height, double yaw, int seed) {
        Vec3d axis = along(yaw);
        Vec3d[] axes = {axis,UP,axis.crossProduct(UP)};
        for (int side : new int[]{-1,1}) {
            Vec3d toward = UP.multiply(side*height);
            piece(m,p.add(toward.multiply(.45)),.64*height,.10*height,.45*height,AMETHYST,seed,axes,DEFAULT);
            piece(m,p.add(toward.multiply(.39)),.55*height,.038*height,.37*height,RIM,seed,axes,DEFAULT);
            for (int layer = 0; layer < 4; layer++) {
                double w = (.14 + layer*.10)*height;
                Vec3d at = p.add(toward.multiply(.05+layer*.09));
                piece(m,at,w,.10*height,w*.66,GLASS,seed+layer,axes,DEFAULT);
                if (layer != 2) piece(m,at,w*.59,.075*height,w*.35,side > 0 ? BLUE : STARLIGHT,seed,axes,.78);
            }
            for (int i : new int[]{-1,1}) {
                Vec3d a = p.add(axis.multiply(side*.24*height));
                stroke(m,a,a.add(toward.multiply(i*.37)).add(axis.multiply(side*.03*height)),.032*height,NEBULA,seed);
            }
        }
        double drop = (m.time*2.5) % 1;
        piece(m,p.add(UP.multiply(height*(.21-.43*drop))),.066*height,STARLIGHT,seed,axes);
    }

    /** Four violet points orbit the folded hourglass, then separate on landing. */
    record Folded(TimeCrystalEntity crystal) implements BlockSpaceEffects.Fx {
        @Override public boolean draw(BlockSpaceEffects.Frame f) {
            if (crystal.isRemoved()) return false;
            Vec3d at = crystal.getLerpedPos(f.delta());
            if (!BlockSpaceEffects.near(f, at, 64)) return true;
            double spin = f.now() * 8;
            boolean powered = ShardContent.powered(crystal);
            double scale = shardScale(f.m(), at, powered);
            hourglass(f.m(), at, .34 * scale, spin, crystal.getId());
            for (int i = 0; i < 4; i++) {
                double angle = spin + i * TAU / 4;
                Vec3d p = at.add(along(angle).multiply(.19 * scale)).add(0, .045 * Math.sin(angle * 2), 0);
                piece(f.m(), p, .055 * scale, .10 * scale, .055 * scale, RIM, i, flowAxes(along(angle), UP, 0), .9);
                if (powered) facet(f.m(), p.add(0, .09 * scale, 0), .074 * scale, angle);
            }
            return true;
        }
    }

    record Diamond(int owner, Vec3d center, float phase, double start, boolean powered) implements BlockSpaceEffects.Fx {
        @Override public boolean draw(BlockSpaceEffects.Frame frame) {
            double elapsed = Math.max(0, frame.now() - start);
            if (elapsed > .9) return false;
            if (!BlockSpaceEffects.near(frame, center, 64)) return true;
            boolean tripped = phase < 0;
            // Phase comes from the server. Refreshes and late arrivals must never replay the opening.
            double age = DejaVu.ARM - phase + 20 * elapsed;
            double opened = smoothstep(age / 5);
            double radius = .14 + (DejaVu.cornerDistance(powered) - .14) * opened;
            double armed = smoothstep(age / DejaVu.ARM);
            double warning = tripped ? smoothstep(1 + (phase + 20 * elapsed) / DejaVu.WARNING) : 0;
            double scale = ShardRules.visualScale(powered);
            double width = tripped ? .037 + .019 * warning : .021;
            double opacity = tripped ? .65 + .30 * warning : .14 + .15 * armed;
            if (powered) {
                // A low violet rim stays legible against dirt. The narrow gold stroke sits on that rim,
                // so a defender sees exactly one boundary, even when looking along the ground.
                width = tripped ? .104 + .03 * warning : .082 + .008 * armed;
                opacity = tripped ? .98 : .80 + .10 * armed;
            }
            int segments = frame.crowded() ? 3 : 6;
            for (int corner = 0; corner < 4; corner++) {
                double angle = corner * TAU / 4 - .35 * (1 - opened);
                Vec3d point = center.add(along(angle).multiply(radius));
                Vec3d next = center.add(along(angle + TAU / 4).multiply(radius));
                Vec3d step = next.subtract(point).multiply(1.0 / segments);
                Vec3d[] axes = flowAxes(step, UP, 0);
                for (int segment = 0; segment < segments; segment++) {
                    Vec3d edge = point.add(step.multiply(segment + .5));
                    piece(frame.m(), edge, step.length(), powered ? .061 : width, width,
                            tripped || powered ? RIM : AMETHYST, corner, axes, opacity);
                    if (powered && !frame.crowded()) {
                        // Light travels clockwise as the crystal arms. All four sides flare ivory on the trip.
                        double lit = Math.clamp(armed * segments - segment, 0, 1);
                        int tint = tripped ? 0xFFFAE0 : lit > 0 ? 0xFFE4A0 : 0xFFB657;
                        frame.m().box(edge.add(0, .043, 0), step.length() * .5, .013,
                                tripped ? .022 + .009 * warning : .015 + .005 * lit,
                                axes, STARLIGHT, 1, 1, tripped ? .98 : .78 + .16 * lit, true, tint);
                    }
                }
                double lift = .17 * Math.sin(opened * Math.PI);
                double size = (.48 + .22 * opened + .3 * armed + .28 * warning) * scale;
                if (frame.crowded()) {
                    // At most 20 pieces, preserving the exact perimeter and all four brightening tips.
                    Vec3d tip = point.add(0, lift + .15 * size, 0);
                    if (powered) facet(frame.m(), tip, .28 * size, angle + frame.now());
                    else piece(frame.m(), tip, .18 * size, tripped ? STARLIGHT : RIM, angle, axes);
                    continue;
                }
                crystal(frame.m(), point.add(0, lift, 0), angle, size, tripped);
                if (powered) {
                    // Two inward ticks per side plus the four corner crystals give a twelve-hour dial.
                    for (int hour = 1; hour <= 2; hour++) {
                        Vec3d at = point.lerp(next, hour / 3.0);
                        Vec3d inward = center.subtract(at).normalize();
                        double length = (.14 + .06 * armed + .08 * warning) * opened;
                        frame.m().box(at.add(inward.multiply(length * .5)).add(0, .042, 0),
                                length * .5, .016, .024, flowAxes(inward, UP, 0), STARLIGHT, 1, 1,
                                .91, true, tripped ? 0xFFFAE0 : 0xFFCB73);
                    }
                    double sweep = .5 + .36 * Math.sin(frame.now() * (tripped ? 6 : 2) + angle);
                    facet(frame.m(), point.lerp(next, sweep).add(0, .14, 0), (.135 + .07 * warning) * opened, angle);
                    facet(frame.m(), point.add(0, lift + .44 * size, 0), .135 * size, angle + frame.now());
                }
            }
            return true;
        }

        private static void crystal(BlockSpaceMesh mesh, Vec3d point, double angle, double size, boolean tripped) {
            Vec3d[] axes = flowAxes(along(angle + .55 * mesh.time), UP, 0);
            Vec3d middle = point.add(0, .18 * size + .022, 0);
            for (int layer = -2; layer <= 2; layer++) {
                double width = (.16 - .054 * Math.abs(layer)) * size;
                Vec3d facet = middle.add(0, layer * .068 * size, 0);
                piece(mesh, facet, width, .068 * size, width, layer == 0 ? RIM : AMETHYST, angle, axes, .81);
            }
            Vec3d seam = middle.add(axes[0].multiply(.074 * size));
            piece(mesh, seam, .019 * size, .15 * size, .025 * size, tripped ? STARLIGHT : RIM, angle, axes, .88);
        }
    }

    /** The tether trails the moving victim. Three broken arcs around its foot count distinct spells. */
    record Link(TimeEchoEntity echo) implements BlockSpaceEffects.Fx {
        @Override public boolean draw(BlockSpaceEffects.Frame f) {
            if (echo.isRemoved()) return false;
            Vec3d anchor = echo.getEntityPos().add(0,.055,0);
            if (!BlockSpaceEffects.near(f,anchor,64)) return true;
            var m = f.m();
            boolean powered = ShardContent.powered(echo);
            double scale = shardScale(m, anchor, powered);
            int cracks = echo.cracks();
            double t = f.now();
            var target = f.world().getEntityById(echo.targetId());
            boolean boss = target instanceof com.anton.elementalwands.entity.WandBoss;
            boolean simple = f.crowded() && !boss && (target == null || target != f.cameraEntity());
            ring(m,anchor,UP,.55 * scale,simple ? 8 : 20,.053,.035,1.35,NEBULA,.93,-t*.9,4,0,true);
            if (!simple) ring(m,anchor,UP,.39 * scale,14,.028,.033,1.2,RIM,.88,t*.9,7,.15,true);
            if (powered) shardOrbit(m, anchor.add(0, .045, 0), UP, .56 * scale, simple ? 2 : 4, .11, t);
            double h = boss ? target.getHeight() + .42 : (target == null ? 1.8 : Math.clamp(target.getHeight(),.7,2.4));
            if (target != null) {
                var to = target.getLerpedPos(f.delta()).add(0,.28,0);
                double distance = to.distanceTo(anchor);
                int n = Math.min(simple ? 8 : 48,(int)(distance*5));
                for (int i=0;i<n;i++) {
                    double p = i/(double)n, q = (i+.7)/n;
                    Vec3d a = anchor.lerp(to,p).add(0,.15*Math.sin(Math.PI*p),0);
                    Vec3d b = anchor.lerp(to,q).add(0,.15*Math.sin(Math.PI*q),0);
                    stroke(m,a,b,.026,(i+(int)(t*12))%7==0?STARLIGHT:NEBULA,i);
                }
            }
            // Large custom bosses get a stationary hourglass at their capture point.
            if (!simple) hourglass(m,anchor.add(0,h+.26*scale+.035*Math.sin(t*3),0),(boss?.88:.42)*scale,t,11);
            var normal = toEye(m,anchor);
            Vec3d side = faceAxes(normal,0)[0];
            for (int i=0;i<3;i++) {
                var p = anchor.add(0,h+(boss ? .88 : .59)*scale,0).add(side.multiply((i-1)*(boss ? .26 : .17)));
                var axes = faceAxes(normal,.7854);
                double size = boss ? .18 : .112;
                piece(m,p,size,size,.052,i<cracks?STARLIGHT:AMETHYST,8+i,axes,DEFAULT);
                if (simple || i>=cracks) continue;
                var a = anchor.add(along(t+i*TAU/3).multiply(.48));
                var b = a.add(side.multiply(.16)).add(0,.31,0);
                stroke(m,a,b,.04,RIM,i);
                stroke(m,b,b.add(side.multiply(-.13)).add(0,.32,0),.034,STARLIGHT,i);
            }
            return true;
        }
    }

    record Rewind(Vec3d from,Vec3d to,double start,float power,boolean powered) implements BlockSpaceEffects.Fx {
        @Override public boolean draw(BlockSpaceEffects.Frame f) {
            double u = (f.now()-start)/.52;
            if (u>=1) return false;
            if (!BlockSpaceEffects.near(f,from,96) && !BlockSpaceEffects.near(f,to,96)) return true;
            var m = f.m();
            var focus = to.add(0,.86,0);
            double scale = shardScale(m, focus, powered);
            for (int i=0;i<(f.crowded() ? 1 : 5);i++) {
                double k = (u-i*.07)/.72;
                if (k<0 || k>=1) continue;
                Vec3d p = from.lerp(to,easeOut(k)).add(0,.12+1.24*k,0);
                double radius = (.78+.07*power)*(1-easeIn(k))*scale;
                ring(m,p,UP,radius,16,.058,.043,1.5,
                        i==0?STARLIGHT:NEBULA,.86*(1-k),-k*4,i,.14,true);
                if (powered && i == 0) shardOrbit(m, p, UP, radius, 5, .16 * (1 - k), -k * 4);
            }
            inflow(m,focus,u*.52,10+(int)power*3,1.5 * scale,.44,9,.18,true);
            return true;
        }
    }
}
