package com.anton.elementalwands.client.blockink;

import static com.anton.elementalwands.client.blockfire.BlockFireKit.*;
import static com.anton.elementalwands.client.blockink.SkyMesh.*;

import java.util.ArrayDeque;
import net.minecraft.util.math.Vec3d;

/** Ink peeled off a fast claw. Keep less than a tenth of a second of actual, already posed tips. */
final class TendrilTrail {
    private static final double STEP = .25, SPAN = 1.75;
    private record Sample(double tick, Vec3d edge, Vec3d fold) {}
    private final ArrayDeque<Sample> path = new ArrayDeque<>();
    private Sample last;

    void clear() {
        path.clear();
        last = null;
    }

    /** Sample at a fixed rate, including at high FPS. A blink, cut or long stall leaves no ink across the arena. */
    void sample(double tick, Vec3d at, Vec3d inner) {
        double dt = last == null ? 0 : tick - last.tick;
        if (last != null && (dt < 0 || dt > SPAN || at.squaredDistanceTo(last.edge) > 49)) clear();
        Sample now = new Sample(tick, at, inner);
        if (last == null) path.addFirst(now);
        else if (dt > 0) {
            double t = path.getFirst().tick + STEP;
            while (t <= tick) {
                double k = (t - last.tick) / dt;
                path.addFirst(new Sample(t, last.edge.lerp(at, k), last.fold.lerp(inner, k)));
                t += STEP;
            }
            while (tick - path.getLast().tick > SPAN) path.removeLast();
        }
        last = now;
    }

    int samples() { return path.size(); }

    void draw(InkFrame f, double tick, Vec3d at, Vec3d wrist, double strength) {
        if (strength <= 0 || !f.embers()) {
            clear();
            return;
        }
        Vec3d inner = at.lerp(wrist, .63);
        sample(tick, at, inner);
        if (path.size() < 2) return;
        double travel = at.distanceTo(path.getLast().edge);
        double paint = strength * smoothstep((travel - .18) / 1.34);
        if (paint < .01) return;
        Vec3d a = at.subtract(f.camera()), b = at.lerp(inner, paint).subtract(f.camera());
        double width = .056 * paint;
        for (Sample older : path) {
            double fade = 1 - smoothstep((tick - older.tick) / SPAN);
            Vec3d c = older.edge.subtract(f.camera());
            Vec3d d = c.lerp(older.fold.subtract(f.camera()), paint * fade);
            if (c.squaredDistanceTo(a) > .0001 && (!f.ink().lens || Math.min(a.lengthSquared(), c.lengthSquared()) > .85))
                f.surfaces().add(new Stroke(a, b, c, d, width, .056 * paint * fade, fade));
            a = c;
            b = d;
            width = .056 * paint * fade;
        }
    }

    private record Stroke(Vec3d edge, Vec3d inner, Vec3d end, Vec3d fold,
                          double width, double thin, double fade) implements InkFrame.Surface {
        @Override public void emit(SkyMesh mesh) {
            mesh.face(edge, inner, fold, end, mix(TAR, PLUM, fade));
            Vec3d along = end.subtract(edge).normalize();
            mesh.link(edge, end, Math.abs(along.y) > .92 ? X : UP, width, thin,
                    mix(PLUM, AMETHYST, fade), mix(RIM, 0xe8ccff, fade));
        }
    }
}
