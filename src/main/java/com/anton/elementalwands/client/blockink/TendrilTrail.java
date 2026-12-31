package com.anton.elementalwands.client.blockink;

import static com.anton.elementalwands.client.blockfire.BlockFireKit.*;

import java.util.ArrayDeque;
import java.util.function.Consumer;
import net.minecraft.util.math.Vec3d;

/** Ink peeled off a fast claw. Keep less than a tenth of a second of actual, already posed tips. */
final class TendrilTrail {
    private static final double STEP = .25, SPAN = 1.75;
    private record Sample(double tick, Vec3d edge, Vec3d fold) {}
    // Distances along the tip's path, in blocks. A wet dash breaks into successively smaller beads.
    private record Mark(double distance, double width, double length, double offset, int row) {}
    private static final Mark[] MARKS = {
            new Mark(.43, .115, .29, .01, InkKit.GLOSS),
            new Mark(.81, .095, .14, -.06, InkKit.DEEP),
            new Mark(1.12, .082, .20, .07, InkKit.AMETHYST),
            new Mark(1.51, .071, .11, .12, InkKit.INK),
            new Mark(1.92, .057, .07, -.09, InkKit.GLOSS)
    };
    record Fleck(Vec3d centre, Vec3d direction, double width, double length, double alpha, int row) {}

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
        sample(tick, at, wrist);
        flecks(strength, p -> InkKit.cube(f.ink(), p.centre, p.width, p.length, p.width, p.row,
                p.row * 11.3, basis(p.direction, p.row * .37), p.alpha));
    }

    /** Walk back by distance so a fast Slam leaves gaps and a slower lift sheds fewer marks.
     * Fade a mark before its supporting sample leaves the fixed-rate history. */
    void flecks(double strength, Consumer<Fleck> emit) {
        if (path.size() < 2 || strength <= 0) return;
        Sample newer = last;
        double travelled = 0;
        int i = 0;
        for (Sample older : path) {
            Vec3d segment = older.edge.subtract(newer.edge);
            double span = segment.length();
            while (travelled + span >= MARKS[i].distance) {
                Mark mark = MARKS[i];
                double t = (mark.distance - travelled) / span;
                double age = last.tick - lerp(newer.tick, older.tick, t);
                double fade = strength * (1 - smoothstep(age / (SPAN - STEP)));
                if (fade < .04) return;
                Vec3d along = segment.multiply(1 / span);
                Vec3d at = newer.edge.lerp(older.edge, t);
                // Separate the beads across the stroke as the wrist turns, even at the top of a vault.
                Vec3d palm = newer.fold.lerp(older.fold, t).subtract(at).normalize();
                Vec3d across = palm.subtract(along.multiply(palm.dotProduct(along)));
                double size = Math.sqrt(fade);
                emit.accept(new Fleck(at.add(across.multiply(mark.offset)), along, mark.width * size,
                        mark.length * size, (.84 - .11 * i) * fade, mark.row));
                if (++i == MARKS.length) return;
            }
            travelled += span;
            newer = older;
        }
    }
}
