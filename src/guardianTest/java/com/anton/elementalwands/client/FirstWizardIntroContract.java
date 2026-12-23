package com.anton.elementalwands.client;

import com.anton.elementalwands.end.EndIntroTrack;
import net.minecraft.util.math.Vec3d;

/** Both edits, including fractional frames at the cuts and the server resyncs seen during long pans. */
public final class FirstWizardIntroContract {
    private FirstWizardIntroContract() {}

    public static void run() {
        cadence();
        // Slow first entry into the End can deliver the scene after the usual half second.
        var end = new IntroSoundPlayer(30);
        require(!end.expired(0, 13) && end.expired(0, 30), "Opening ambience missed the fade or replayed on a late join");
        require(end.expired(130, 140) && !end.expired(130, 139), "A late impact was replayed");
        require(new IntroSoundPlayer().expired(0, 10), "The End changed another scene's opening");
        var script = EndIntroTrack.get();
        var full = script.scene(true);
        var retry = script.scene(false);
        int offset = full.beat("sag") - retry.beat("sag");
        require(full.length() - retry.length() == offset, "The same reveal must finish both cuts");
        require(!retry.has("dragon") && !retry.has("d_jaw") && retry.hits().length == 0, "Dragon returned on retry");
        for (double t = retry.beat("sag"); t <= retry.length(); t += .5) {
            for (boolean near : new boolean[] {false, true}) {
                require(full.eye(t + offset, near).equals(retry.eye(t, near))
                                && Math.abs(Math.IEEEremainder(full.yaw(t + offset, near) - retry.yaw(t, near), 360)) < .001
                                && full.pitch(t + offset, near) == retry.pitch(t, near)
                                && full.fov(t + offset, near) == retry.fov(t, near)
                                && full.roll(t + offset) == retry.roll(t),
                        "Retry camera diverged at " + t);
            }
            for (String k : new String[] {"formed", "raise", "light", "drape", "top", "flow", "title"}) {
                require(full.value(k, t + offset) == retry.value(k, t), k + " differs between edits at " + t);
            }
        }
        for (var scene : new EndIntroTrack.Scene[] {full, retry}) {
            require(scene.value("black", 16) == 1 && scene.value("black", 37) == 0,
                    "Showed the island while the first portal sections were still being built");
            for (int i = 1; i <= 37; i++) {
                double change = scene.value("black", i - 1) - scene.value("black", i);
                require(change >= 0 && change < .08, "Opening jumped at " + i);
            }
            for (String beat : new String[] {"sag", "grip", "raise", "title"}) {
                int cut = scene.beat(beat);
                require(cut > 0 && !scene.eye(cut - 1).equals(scene.eye(cut)), "No edit at " + beat);
                for (boolean near : new boolean[] {false, true}) {
                    require(scene.eye(cut - .01, near).equals(scene.eye(cut - 1, near))
                                    && scene.fov(cut - .01, near) == scene.fov(cut - 1, near)
                                    && scene.yaw(cut - .01, near) == scene.yaw(cut - 1, near)
                                    && scene.pitch(cut - .01, near) == scene.pitch(cut - 1, near),
                            "Camera interpolated through a cut at " + beat);
                }
            }
            for (int i = 0; i <= scene.length(); i++) {
                require(scene.eye(i).y > .1 && scene.fov(i) > 25 && scene.fov(i) < 90, "Invalid camera at " + i);
                require(scene.eye(i, true).y > .1 && scene.fov(i, true) > 25 && scene.fov(i, true) < 90, "Invalid close camera at " + i);
                require(Math.abs(scene.roll(i)) < 5, "Excessive roll at " + i);
                require(scene.value("light", i) >= 0 && scene.value("light", i) <= 1, "Invalid End lighting");
            }
        }
        // Keep the dive and the ground it misses inside both the matte and two chunks of fog.
        for (int t = 16; t < full.beat("arrive"); t++) {
            Vec3d dragon = full.point("dragon", t);
            require(full.pitch(t, true) < 0 && full.eye(t, true).y < dragon.y, "Lost the wing at " + t);
            openingFrame(full, t, dragon.add(0, 1.6, 0));
        }
        openingFrame(full, full.beat("lash"), new Vec3d(13, 0, 2));
        for (int t = full.beat("form") + 95; t < full.beat("form") + 200; t++) {
            require(full.eye(t, true).distanceTo(script.form()) < 30, "Pour ended in fog at " + t);
        }
        for (int t = 1; t <= full.beat("burst"); t++) {
            require(full.point("dragon", t - 1).distanceTo(full.point("dragon", t)) < 1.6, "Dragon jumped at " + t);
            require(Math.abs(full.value("d_yaw", t) - full.value("d_yaw", t - 1)) < 8, "Dragon turned too sharply at " + t);
            require(full.value("wing", t) >= full.value("wing", t - 1), "Wing phase went backwards");
        }
        opening(full);
        for (double t = full.beat("breath"); t <= full.beat("breath_end"); t += .25) {
            Vec3d lip = IntroDragonPose.mouth(full, t);
            double depth = lip.distanceTo(IntroDragonPose.throat(full, t));
            require(depth > .6 && depth < .9 && full.value("d_jaw", t) > .4, "Jet came out of a closed jaw at " + t);
            require(lip.distanceTo(full.point("dragon", t)) > 5 && lip.distanceTo(IntroDragonPose.mouth(full, t - .25)) < .3,
                    "Lip detached from the neck at " + t);
        }
        float previous = 1;
        for (double left = 10; left > -1; left -= .125) {
            float scale = FirstWizardIntroDragon.lastLight(left);
            require(scale > 0 && scale <= previous && previous - scale < .022,
                    "Death rays jumped in the last half second");
            previous = scale;
        }
        require(previous < .05, "Death rays vanished at full size");
        for (int t : full.hits()) {
            require(full.value("hurt", t - 1) == 0 && full.value("hurt", t) > 0, "Missing impact at " + t);
            require(full.value("death", t) < 6.4, "Death rays covered the last recoil");
        }
    }

    private static void openingFrame(EndIntroTrack.Scene scene, int t, Vec3d subject) {
        require(scene.eye(t, true).distanceTo(subject) < 30, "Opening subject lost in fog at " + t);
        for (boolean near : new boolean[] {false, true}) {
            // The circle inside both black bars stays clear even when the camera rolls.
            Vec3d view = Vec3d.fromPolar(scene.pitch(t, near), scene.yaw(t, near));
            Vec3d dir = subject.subtract(scene.eye(t, near)).normalize();
            double radius = .72 * Math.tan(Math.toRadians(scene.fov(t, near)) / 2);
            require(view.dotProduct(dir) > 1 / Math.sqrt(1 + radius*radius), "Opening subject out of frame at " + t);
        }
    }

    private static void opening(EndIntroTrack.Scene scene) {
        int miss = scene.beat("miss"), hit = scene.beat("wound"), spit = scene.beat("spit");
        int turn = scene.beat("turn"), skim = scene.beat("skim");
        require(scene.point("dragon", miss).y < scene.point("dragon", miss - 15).y - 4
                        && scene.value("hurt", miss) == 0 && scene.value("d_roll", miss) < -45,
                "The bank under the first lash is missing");
        require(scene.value("hurt", hit - 1) == 0 && scene.value("hurt", hit) == 10
                        && scene.point("dragon", hit + 16).y < scene.point("dragon", hit).y - 4,
                "The dragon should recoil and lose altitude on the second lash");
        for (int t : new int[]{hit + 6, turn, skim}) {
            require(scene.value("d_right", t) > scene.value("d_left", t) + .6,
                    "Wounded wing flying in step with the healthy wing at " + t);
        }
        require(scene.value("d_jaw", spit) > .45 && scene.value("d_jaw", scene.beat("repel")) < .2,
                "The short shot should leave an open jaw and cut off before it lands");
        double low = IntroDragonPose.wingtip(scene, skim).y;
        require(low >= -.03 && low < .16 && IntroDragonPose.wingtip(scene, skim - 8).y > 3
                        && IntroDragonPose.wingtip(scene, skim + 8).y > 4,
                "The wounded wing did not graze the stone and lift away");
        for (double t = hit; t <= scene.beat("hover"); t += .25) {
            require(IntroDragonPose.wingtip(scene, t).y >= -.03 && IntroDragonPose.mouth(scene, t).y > 2,
                    "Dragon passed through the arena on the recovery at " + t);
        }
    }

    private static void cadence() {
        var clock = new FirstWizardIntroClock();
        // The first frame after a portal crossing can precede the first world tick.
        // The following chunk/time sync can then put the local clock several ticks behind.
        for (int arrival : new int[] {6, 369}) {
            clock.reset();
            require(clock.at(arrival, .5f) == arrival + .5, "Wrong first portal frame");
            require(clock.at(arrival - 4, .75f) == arrival + .75, "Portal frame rewound before the first tick");
            clock.advance(arrival - 3);
            require(clock.at(arrival - 3, 0) == arrival + 1, "First time sync rewound the camera");
        }
        clock.reset();
        for (int i = 0; i < 400; i++) {
            // A repeated tick followed by a two-tick advance 20 ticks later.
            long raw = i - (i >= 334 && i < 354 ? 1 : 0);
            clock.advance(raw);
            require(clock.at(raw, .75f) == i + .75, "Visible time correction at " + i);
        }
        double boundary = clock.at(400, 1);
        for (int i = 403; i < 443; i++) {
            clock.advance(i);
            double next = clock.at(i, 1);
            require(Math.abs(clock.at(i, 0) - boundary) < 1e-4 && next - boundary <= 1.101,
                    "Correction crossed a frame boundary at " + i);
            boundary = next;
        }
        require(Math.abs(boundary - 443) <= 1.01, "Playback fell behind the server");
        clock.advance(900);
        require(clock.at(900, .5f) == 900.5, "A late watcher started at the wrong beat");
        clock.reset();
        require(clock.at(0, .5f) == .5, "A replay retained the old clock");
    }

    private static void require(boolean ok, String why) {
        if (!ok) throw new AssertionError(why);
    }
}
