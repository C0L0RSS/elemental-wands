package com.anton.elementalwands.client.blockink;

import static com.anton.elementalwands.client.blockfire.BlockFireKit.smoothstep;

import com.anton.elementalwands.entity.firstwizard.FirstWizardEntity;
import com.google.common.collect.MapMaker;
import java.util.Arrays;
import java.util.Map;
import net.minecraft.util.math.Vec3d;

/** Carries the last drawn joints through a cast change. Samples live in the wound's frame, including across a blink. */
final class TendrilRecovery {
    // Weak identity keys: Minecraft can reuse a network entity ID on the next connection.
    private static final Map<FirstWizardEntity, TendrilRecovery> COPIES = new MapMaker().weakKeys().makeMap();
    private static final long IDLE = Long.MIN_VALUE;
    private static final int JOINTS = 3 * TendrilFx.LINKS;
    private final Vec3d[] last = new Vec3d[JOINTS], velocity = new Vec3d[JOINTS];
    private final Vec3d[] from = new Vec3d[JOINTS], drift = new Vec3d[JOINTS];
    private final double[] width = new double[JOINTS], fromWidth = new double[JOINTS];
    private final TendrilTrail[] trails = {new TendrilTrail(), new TendrilTrail(), new TendrilTrail()};
    private long castStart = IDLE;
    private double time = Double.NEGATIVE_INFINITY, elapsed, since = Double.POSITIVE_INFINITY;
    private Vec3d dropFrom;
    private double dropFloor, droppedAt;
    private TendrilFx.Frame body;
    private final double[] roll = new double[3];

    static TendrilRecovery sample(FirstWizardEntity copy, double tick, double castAge) {
        TendrilRecovery pose = COPIES.computeIfAbsent(copy, unused -> new TendrilRecovery());
        pose.begin(tick, castAge);
        return pose;
    }

    void begin(double tick, double castAge) {
        long next = castAge < 0 ? IDLE : Math.round(tick - castAge);
        elapsed = tick - time;
        time = tick;
        since += elapsed;
        if (next != castStart || elapsed < 0 || elapsed > 2)
            for (TendrilTrail trail : trails) trail.clear();
        // Returning to view or rewinding the clock starts at the current synced pose.
        if (elapsed < 0 || elapsed > 21) {
            since = Double.POSITIVE_INFINITY;
            Arrays.fill(last, null);
            dropFrom = null;
        } else if (next != castStart && (castStart != IDLE || since < 21)) {
            System.arraycopy(last, 0, from, 0, JOINTS);
            System.arraycopy(velocity, 0, drift, 0, JOINTS);
            System.arraycopy(width, 0, fromWidth, 0, JOINTS);
            // A late follow-up may already be gripping a projectile. Catch up to its server
            // clock just as the host does. Idle recovery starts from the last visible pose.
            since = Math.max(0, castAge);
        }
        castStart = next;
    }

    Vec3d joint(int arm, int link, TendrilFx.Frame body, Vec3d target, double size) {
        int i = arm * TendrilFx.LINKS + link;
        double s = (link + 1.0) / TendrilFx.LINKS;
        // The shoulder releases first; the three tips peel away on different beats.
        double duration = castStart == IDLE ? 12 + 6 * s + arm * 1.5 : 5 + 2 * s;
        Vec3d rel = target.subtract(body.wound());
        Vec3d local = new Vec3d(rel.dotProduct(body.out()), rel.y, rel.dotProduct(body.fwd()));
        if (since < duration && from[i] != null) {
            double t = since / duration;
            double mix = smoothstep(t);
            local = from[i].lerp(local, mix);
            if (drift[i] != null) local = local.add(drift[i].multiply(since * (1 - t) * (1 - t)));
            size = fromWidth[i] + (size - fromWidth[i]) * mix;
        }
        if (elapsed > 0 && elapsed <= 3 && last[i] != null) {
            Vec3d speed = local.subtract(last[i]).multiply(1 / elapsed);
            velocity[i] = speed.multiply(1 / Math.max(1, speed.length() / .65));
        } else if (last[i] == null || elapsed > 3) velocity[i] = Vec3d.ZERO;
        last[i] = local;
        width[i] = size;
        return body.wound().add(body.out().multiply(local.x)).add(0, local.y, 0).add(body.fwd().multiply(local.z));
    }

    double width(int arm, int link) { return width[arm * TendrilFx.LINKS + link]; }

    /** The dying copy has already cleared its cast. Keep the exact position of each last live link. */
    static TendrilRecovery last(FirstWizardEntity copy) { return COPIES.get(copy); }

    void pose(TendrilFx.Frame body, int arm, double angle) {
        this.body = body;
        roll[arm] = angle;
    }

    TendrilFx.Frame body() { return body; }
    double roll(int arm) { return roll[arm]; }

    Vec3d offset(int arm, int link) {
        Vec3d p = last[arm * TendrilFx.LINKS + link];
        if (p == null) return Vec3d.ZERO;
        double y = Math.max(p.y, body.floor() + width(arm, link) * .5 - body.wound().y);
        return body.out().multiply(p.x).add(0, y, 0).add(body.fwd().multiply(p.z));
    }

    /** The socket keeps moving. A released drop and its wet footprint stay where they fell, even across a blink. */
    void drip(InkFrame f, TendrilFx.Frame frame, double seed) {
        if (dropFrom == null || time - droppedAt >= 28) {
            dropFrom = frame.wound().add(frame.socket().multiply(.2)).add(0, -.3, 0);
            dropFloor = frame.floor();
            droppedAt = time;
        }
        InkKit.drip(f, dropFrom, dropFloor, (time - droppedAt) / 20, 1.4, .1, seed + droppedAt);
    }

    void trail(InkFrame f, int arm, Vec3d tip, Vec3d wrist, double strength) {
        trails[arm].draw(f, time, tip, wrist, strength);
    }
}
