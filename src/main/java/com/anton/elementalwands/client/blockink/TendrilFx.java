package com.anton.elementalwands.client.blockink;

import static com.anton.elementalwands.client.blockfire.BlockFireKit.*;

import com.anton.elementalwands.entity.firstwizard.FirstWizardEntity;
import com.anton.elementalwands.entity.firstwizard.spell.PhaseChange;
import net.minecraft.util.math.Vec3d;

/** Sample the copy's three limbs once. Spell effects use exactly the tips sent to the renderer. */
final class TendrilFx {
    private TendrilFx() {}

    static final int LINKS = 8;
    private static final double TRAIL_ROOT = LINKS * .8;
    private static final TendrilPose REST = TendrilPose.pick(new TendrilRest());

    // fwd and out follow the facing. The socket turns with the torso, including through the full opening sweep.
    record Frame(Vec3d wound, Vec3d fwd, Vec3d out, double floor, Vec3d socket) {}

    static void draw(InkFrame f, FirstWizardEntity copy) {
        if (!copy.torn()) return;
        float delta = f.delta();
        double change = WizardBody.change(copy, delta);
        double burst = change < 0 ? 1e9 : change - PhaseChange.GROW_FROM;
        if (burst < 0) return;

        Vec3d feet = copy.getLerpedPos(delta);
        double yaw = WizardBody.yaw(copy, delta);
        Vec3d forward = WizardBody.forward(yaw), left = WizardBody.left(yaw);
        Vec3d axis = WizardCastPose.sample(copy, delta).woundAxis();
        Frame frame = new Frame(WizardBody.wound(copy, delta),
                forward, left, InkKit.floorBelow(f.world(), feet.add(0, .5, 0)),
                left.multiply(axis.x).add(0, axis.y, 0).add(forward.multiply(axis.z)));
        TendrilMoves cast = TendrilMoves.sample(f, copy, frame, change);
        TendrilRecovery recovery = TendrilRecovery.sample(copy, f.world().getTime() + (double) delta, cast.age());
        double seed = copy.getId() * 5.3;
        Vec3d[] tips = new Vec3d[3];
        for (int arm = 0; arm < 3; arm++) {
            double unfurl = (burst - arm * 3) / (14 + arm * 2);
            double grown = smoothstep(unfurl);
            if (grown <= 0) continue;
            double crawl = f.now() * REST.crawl(arm) * TAU + seed + arm;
            double quest = f.now() * REST.quest(arm) * TAU + seed + arm;
            TendrilMoves.Shape shape = cast.pose(arm);
            Vec3d bow = cast.gather(arm);
            TendrilMoves.Shape idle = REST instanceof TendrilRest ? TendrilRest.curve(frame, arm, crawl, quest) : null;
            double girth = smoothstep(grown * 3);
            double roll = .25 * Math.sin(crawl) + arm * 1.1;
            recovery.pose(frame, arm, roll);
            var skin = new TendrilSkin(frame, copy.getId(), arm, roll, cast.glint(arm));
            Vec3d last = frame.wound(), wrist = last;
            for (int link = 0; link < LINKS; link++) {
                double s = (link + 1.0) / LINKS;
                double weight = cast.weight(arm, s);
                Vec3d end;
                if (weight >= 1) end = cast.point(shape, arm, s);
                else {
                    // Ink flows out of the socket and rounds the first bend before the wrist uncoils.
                    double along = s * grown;
                    end = idle == null ? REST.rest(frame, arm, along, crawl, quest, 0, grown, burst)
                            : idle.point(frame.wound(), along);
                    if (shape != null) end = TendrilMoves.gatherPoint(end, cast.point(shape, arm, s), bow, s, weight);
                }
                double width = TendrilSkin.width(REST, link) * girth * cast.thickness(s);
                end = recovery.joint(arm, link, frame, end, width);
                width = recovery.width(arm, link);
                end = new Vec3d(end.x, Math.max(end.y, frame.floor() + width * .5), end.z);
                double split = (1 - smoothstep(unfurl - .64)) * smoothstep((s - .34) / .6);
                skin.link(f, link, last, end, width, Math.max(split, cast.charge(arm, s)));
                if (link == (int) TRAIL_ROOT) wrist = last.lerp(end, TRAIL_ROOT - link);
                last = end;
            }
            tips[arm] = last;
            recovery.trail(f, arm, last, wrist, cast.trail(arm));
        }
        f.tips().put(copy.getId(), tips);
        wound(f, frame, seed, f.now(), burst);
        recovery.drip(f, frame, seed);
    }

    private static void wound(InkFrame f, Frame fr, double seed, double t, double burst) {
        AtlasMesh m = f.ink();
        Vec3d[] axes = yawAxes(Math.atan2(fr.fwd.x, fr.fwd.z));
        for (int i = 0; i < 3; i++) {
            double k = i / 2.0, wob = .025 * Math.sin(t * 3.1 + i * 1.7 + seed);
            Vec3d p = fr.wound.add(fr.socket.multiply(.08 + .04 * Math.sin(t * 2 + i))).add(0, .1 - k * .45, 0);
            double s = .36 - k * .1 + wob;
            InkKit.cube(m, p, s * .9, s, s * 1.1, i == 0 ? InkKit.GLOSS : InkKit.INK, seed + i * 2.1, axes, 1);
        }
        if (burst < 40) InkKit.splash(f, fr.wound.add(fr.out.multiply(.3)), fr.floor, burst / 20, 22, 6, .24, seed + 60);
    }
}
