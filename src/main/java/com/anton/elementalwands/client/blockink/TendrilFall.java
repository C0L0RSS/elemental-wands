package com.anton.elementalwands.client.blockink;

import static com.anton.elementalwands.client.blockfire.BlockFireKit.*;

import com.anton.elementalwands.entity.firstwizard.FirstWizardEntity;
import net.minecraft.util.math.Vec3d;

/** The pour in reverse. Only the dying copy draws these last twenty ticks. All hazards are already gone. */
final class TendrilFall {
    private TendrilFall() {}

    static void draw(InkFrame f, FirstWizardEntity copy) {
        double t = copy.deathTime + f.delta();
        if (t >= 19.5) return;
        Vec3d feet = copy.getLerpedPos(f.delta());
        if (!f.near(feet, 128)) return;
        double floor = InkKit.floorBelow(f.world(), feet.add(0, .02, 0));
        Vec3d centre = new Vec3d(feet.x, floor, feet.z);
        double fade = 1 - smoothstep((t - 14) / 5.5);
        InkKit.pool(f, centre, 1.85, smoothstep((t - 2) / 9) * fade, copy.getId());
        InkKit.splash(f, centre.add(0, .12, 0), floor, (t - 9) / 20, 36, 4.3, .26 * fade, copy.getId());
        TendrilRecovery last = TendrilRecovery.last(copy);
        if (last == null || last.body() == null) return;

        Vec3d wound = WizardBody.wound(copy, f.delta());
        TendrilFx.Frame old = last.body();
        var frame = new TendrilFx.Frame(wound, old.fwd(), old.out(), floor, old.socket());
        for (int arm = 0; arm < 3; arm++) {
            double age = t - arm * 1.08;
            if (age < 13) drain(f, frame, last, arm, age);
            int stride = f.embers() ? 2 : 4;
            for (int link = TendrilFx.LINKS - 1; link >= 0; link -= stride)
                shed(f, last, arm, link, age, centre);
        }
    }

    /** Recoil along the last stroke. Drain the tip before the elbow and send one reflection back to the wound. */
    private static void drain(InkFrame f, TendrilFx.Frame frame, TendrilRecovery last, int arm, double t) {
        double recoil = smoothstep(t / 3) * (1 - smoothstep((t - 3) / 5));
        double root = last.width(arm, 0) * (1 - smoothstep((t - 9) / 4));
        var skin = new TendrilSkin(f, frame, root, last.roll(arm) + .46 * recoil, null);
        for (int link = 0; link < TendrilFx.LINKS; link++) {
            double s = (link + 1.) / TendrilFx.LINKS;
            double pull = smoothstep((t - 4 + 2 * s) / 8);
            double loss = (t - 9 + 5 * s) / 4;
            double width = last.width(arm, link) * (1 - smoothstep(loss));
            Vec3d p = frame.wound().add(fold(last.offset(arm, link), s, arm, recoil, pull));
            p = new Vec3d(p.x, Math.max(frame.floor() + width * .5, p.y), p.z);
            skin.set(f, link + 1, p, width, .88 * smoothstep(1 - Math.abs(loss * 1.8)));
        }
        f.surfaces().add(skin);
    }

    private static Vec3d fold(Vec3d p, double s, int arm, double recoil, double pull) {
        double turn = (arm == 1 ? -1 : 1) * s * (.13 * recoil - .72 * pull);
        return p.rotateY((float) turn).multiply(1 + .11 * s * recoil - .8 * pull)
                .add(0, s * (.64 * recoil - 1.4 * pull), 0);
    }

    /** Each fleck peels from a fixed point of the outgoing pose, then arcs down into the shrinking pool. */
    private static void shed(InkFrame f, TendrilRecovery last, int arm, int link, double age, Vec3d centre) {
        double s = (link + 1.) / TendrilFx.LINKS;
        double k = (age - 3) / (10.5 - 2 * s);
        if (k <= 0 || k >= 1) return;
        Vec3d start = last.body().wound().add(fold(last.offset(arm, link), s, arm, 1, 0)).add(0, .2, 0);
        double a = 2.17 * arm + link * .74;
        Vec3d end = centre.add(Math.cos(a), .1, Math.sin(a));
        Vec3d p = start.lerp(end, k * k).add(0, 1.6 * k * (1 - k), 0);
        Vec3d velocity = end.subtract(start).multiply(2 * k).add(0, 1.6 - 3.2 * k, 0);
        CopyFx.bead(f, p, velocity, (.046 + last.width(arm, link) * .16) * Math.sin(Math.PI * k),
                SkyMesh.INK, link % 3 == 0 ? 0xb5a0ce : SkyMesh.RIM);
    }
}
