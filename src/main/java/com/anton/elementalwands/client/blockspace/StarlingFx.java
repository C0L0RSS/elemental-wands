package com.anton.elementalwands.client.blockspace;

import static com.anton.elementalwands.client.blockfire.BlockFireKit.TAU;
import static com.anton.elementalwands.client.blockfire.BlockFireKit.rnd;
import static com.anton.elementalwands.client.blockfire.BlockFireKit.smoothstep;
import static com.anton.elementalwands.client.blockspace.BlockSpaceKit.*;

import com.anton.elementalwands.client.renderer.SpellViewClearance;
import com.anton.elementalwands.entity.StarlingEntity;
import com.anton.elementalwands.shard.ShardContent;
import com.anton.elementalwands.util.Starlings;
import net.minecraft.util.math.Vec3d;

final class StarlingFx implements BlockSpaceEffects.Fx {
    private static final int SPARKS = 12;
    private static final double INTERVAL = .035;
    private final Track path = new Track(SPARKS * INTERVAL);
    private final StarlingEntity star;
    private final double start;

    StarlingFx(StarlingEntity star, double start) {
        this.star = star;
        this.start = start;
    }

    private static double scale(BlockSpaceEffects.Frame f, Vec3d center) {
        Vec3d offset = center.subtract(f.m().camera);
        double d = offset.length();
        double clear = SpellViewClearance.opacity(f.m().lens, d, .30);
        if (!f.m().lens || f.cameraEntity() == null || d >= 3 || clear == 0) return clear;
        // Leave a target under the crosshair at melee range, even when looking straight at it.
        double forward = offset.dotProduct(f.cameraEntity().getRotationVec(f.delta())) / d;
        double near = smoothstep((3 - d) / 1.5);
        return clear * (1 - near * (.28 + .17 * smoothstep((forward - .86) / .10)));
    }

    @Override public boolean draw(BlockSpaceEffects.Frame frame) {
        if (star.isRemoved()) return false;
        var mesh = frame.m();
        Vec3d center = star.getLerpedPos(frame.delta()).add(0, star.getHeight() * .5, 0);
        if (!BlockSpaceEffects.near(frame, center, 64)) return true;
        boolean powered = ShardContent.powered(star);
        double size = scale(frame, center) * shardScale(mesh, center, powered);
        double seed = star.getId() % 71;
        if (mesh.embers) {
            path.add(frame.now(), center);
            trail(frame, center, seed);
        }
        if (size < .06) return true;

        double beat = Math.sin(frame.now() * 4.5 + seed);
        Vec3d normal = toEye(mesh, center);
        Vec3d[] axes = faceAxes(normal, .14 * beat);
        Vec3d[] facets = faceAxes(normal, .14 * beat + Math.PI / 4);
        if (powered) shardOrbit(mesh, center, normal, .36 * size, 3, .095 * size, frame.now() * 2.7 + seed);
        double heart = (.154 + .012 * beat) * size;
        piece(mesh, center, 1.14 * heart, 1.14 * heart, .65 * heart, RIM, seed, facets, .46);
        shine(mesh, center, heart, heart, heart, facets, .99);
        Vec3d flare = center.add(normal.multiply(.54 * heart));
        shine(mesh, flare, .36 * size, .033 * size, .012 * size, axes, .95);
        shine(mesh, flare, .033 * size, .47 * size, .016 * size, axes, .95);
        for (int index = 0; index < 4; index++) {
            Vec3d radial = axes[index % 2].multiply(index < 2 ? 1 : -1);
            Vec3d[] ray = {radial, normal.crossProduct(radial), normal};
            double reach = size * (index % 2 == 0 ? .234 : .29) * (1 + beat * .085);
            piece(mesh, center.add(radial.multiply(.45 * reach)), .5 * reach, .083 * size, .081 * size,
                    STARLIGHT, seed + index, ray, .98);
            piece(mesh, center.add(radial.multiply(.8 * reach)), .4 * reach, .036 * size, .039 * size,
                    STARLIGHT, seed + index + 1, ray, .93);
            piece(mesh, center.add(radial.multiply(.99 * reach)), .34 * reach, .014 * size, .015 * size,
                    STARLIGHT, seed, ray, .54 + .20 * beat);
        }
        if (mesh.embers) {
            double angle = frame.now() * 2.7 + seed;
            Vec3d orbit = axes[0].multiply(.21 * Math.cos(angle)).add(axes[1].multiply(.14 * Math.sin(angle) + .09 * Math.cos(angle)));
            glint(mesh, center.add(orbit.multiply(size)), (.085 + .027 * beat) * size, seed, .94);
            glint(mesh, center.subtract(orbit.multiply(size)), (.066 - .023 * beat) * size, seed + 1, .81);
        }
        return true;
    }

    private void trail(BlockSpaceEffects.Frame frame, Vec3d center, double seed) {
        double age = frame.now() - start;
        int newest = (int) Math.floor(age / INTERVAL);
        for (int index = newest; index >= 0 && index > newest - SPARKS; index--) {
            double born = start + index * INTERVAL;
            Vec3d point = path.at(born);
            double distance = point.squaredDistanceTo(center);
            if (distance < .024 || distance > 12) continue;
            double life = (frame.now() - born) / (SPARKS * INTERVAL);
            double key = seed + index * 3.7;
            double spread = .09 + .32 * life;
            point = point.add((rnd(key) - .5) * spread, (rnd(key + 1) - .42) * spread, (rnd(key + 2) - .5) * spread);
            double flash = .5 + .5 * Math.sin(life * 10 + key);
            double size = scale(frame, point) * (1 - .54 * life) * (.089 + .097 * flash);
            double opacity = .96 * (1 - smoothstep((life - .43) / .57));
            if (index % 3 == 0) glint(frame.m(), point, size, key, opacity);
            else shine(frame.m(), point, size * .35, size * .35, size * .24,
                    faceAxes(toEye(frame.m(), point), Math.PI / 4), opacity);
        }
    }

    private static void glint(BlockSpaceMesh mesh, Vec3d point, double size, double seed, double opacity) {
        Vec3d[] axes = faceAxes(toEye(mesh, point), .22 * Math.sin(seed));
        shine(mesh, point, .82 * size, .22 * size, .19 * size, axes, opacity);
        shine(mesh, point, .22 * size, size, .22 * size, axes, opacity);
    }

    private static void shine(BlockSpaceMesh mesh, Vec3d point, double width, double height, double depth,
                              Vec3d[] axes, double opacity) {
        if (opacity <= .02) return;
        int brightestFrame = 1;
        mesh.box(point, width * .5, height * .5, depth * .5, axes, STARLIGHT, brightestFrame, 1, opacity, true);
    }

    /** Short contracting crescent and a pearly rim at the boundary of the exit burst. */
    record Burst(Vec3d center, double start, boolean powered) implements BlockSpaceEffects.Fx {
        @Override public boolean draw(BlockSpaceEffects.Frame f) {
            double u = (f.now() - start) / .45;
            if (u >= 1) return false;
            if (u < 0 || !BlockSpaceEffects.near(f,center,64)) return true;
            var m = f.m();
            Vec3d up = new Vec3d(0,1,0);
            double reach = Starlings.radius(powered);
            double radius = reach * (1 - easeIn(u));
            ring(m, center.add(0,-.58 + .38*u,0),up,radius,32,.086*(1-u),.065,1.4,RIM,.95,u,9,.15,true);
            ring(m,center.add(0,-.4,0),up,.2 + (reach - .2)*easeOut(u),28,.1*(1-u),.07,1.4,NEBULA,.78,-u,12,0,true);
            if (powered) shardOrbit(m, center.add(0, -.33, 0), up, radius, 8, .22 * (1 - u), u);
            inflow(m,center,u*.45,18,reach - .6,.4,6,.2,true);
            if (m.embers) spill(m,center,u*.45,11,4,.37,8,.064,STARLIGHT,null);
            return true;
        }
    }

    record Collapse(Vec3d center, int seed, double start, boolean powered) implements BlockSpaceEffects.Fx {
        @Override public boolean draw(BlockSpaceEffects.Frame f) {
            double t = (f.now() - start) / .21;
            if (t >= 1) return false;
            double size = scale(f, center) * shardScale(f.m(), center, powered) * (1 - easeIn(t));
            if (size < .05 || !BlockSpaceEffects.near(f, center, 48)) return true;
            Vec3d normal = toEye(f.m(), center);
            if (powered) shardOrbit(f.m(), center, normal, .33 * size, 3, .09 * size, t + seed);
            for (int i = 0; i < 5; i++) {
                var axes = faceAxes(normal, seed + i * TAU / 5 + t * .8);
                piece(f.m(), center.add(axes[0].multiply(.31 * size)), .113 * size, .04 * size, .036 * size,
                        i == 0 ? RIM : STARLIGHT, i, axes, .86);
            }
            return true;
        }
    }
}
