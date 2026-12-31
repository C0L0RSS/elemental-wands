package com.anton.elementalwands.client;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.Vec3d;

/** Sample the real camera after the title, fades and bars. Only film the two uninterrupted plays. */
final class FirstWizardIntroReel {
    static final boolean FRAME_TIMES = Boolean.getBoolean("wizardIntroFrameTimes");
    private static final String REEL = System.getProperty("wizardIntroReel", "");
    private static final int FPS = Integer.getInteger("wizardIntroFps", 60);
    private final int width, height;
    private final FirstWizardCapture capture;
    private final List<String> rows = new ArrayList<>(List.of("scene\tslot\telapsed_ns\ttick\tpartial\tfile"));
    private final List<Play> plays = new ArrayList<>();
    private Play active;

    FirstWizardIntroReel(int width, int height) {
        this.width = width;
        this.height = height;
        // At 720p a queued native image costs about 3.5 MiB. Bound the queue on larger displays too.
        capture = new FirstWizardCapture(Math.clamp((128L << 20) / (4L * width * height), 1, 36));
    }

    private record Frame(long nanos, double time, Vec3d pos, float yaw, float pitch, boolean thirdPerson, boolean cinematic) {}

    private static final class Play {
        final String name;
        final boolean recording;
        final List<Frame> frames = new ArrayList<>();
        int nativeFrames, lastSlot = -1, submitted;

        Play(String name) {
            this.name = name;
            recording = !name.equals("skip") && (REEL.equals("both") || REEL.equals(name));
        }

        String stats() {
            if (nativeFrames < 2) throw new AssertionError("Missing native frames for " + name);
            long[] intervals = new long[nativeFrames - 1];
            for (int i = 0; i < intervals.length; i++) intervals[i] = frames.get(i + 1).nanos - frames.get(i).nanos;
            Arrays.sort(intervals);
            double seconds = (frames.get(nativeFrames - 1).nanos - frames.getFirst().nanos) / 1e9;
            return String.format(Locale.ROOT, "%s: %d native frames in %.2f s, %.1f fps, p50/p95/max %.2f/%.2f/%.2f ms",
                    name, nativeFrames, seconds, intervals.length / seconds,
                    intervals[intervals.length / 2] / 1e6, intervals[(int) (intervals.length * .95)] / 1e6,
                    intervals[intervals.length - 1] / 1e6)
                    + (recording ? ", " + submitted + " PNGs at up to " + FPS + " fps" : "");
        }
    }

    boolean measuring() { return FRAME_TIMES || !REEL.isEmpty(); }
    boolean pending() { return capture.pending(); }

    void begin(String name) {
        active = new Play(name);
        plays.add(active);
    }

    void end() { active = null; }

    void frame(float delta) {
        var play = active;
        if (play == null) return;
        double time = FirstWizardIntroClient.sceneTime(delta);
        // Only timing runs retain the released player camera (scene tick -1), for measuring the landing.
        if (time < 0 && (!FRAME_TIMES || play.frames.isEmpty())) return;
        var client = MinecraftClient.getInstance();
        var camera = client.gameRenderer.getCamera();
        long now = System.nanoTime();
        if (!play.frames.isEmpty() && now - play.frames.getLast().nanos > 50_000_000L) {
            var previous = play.frames.getLast();
            System.out.printf(Locale.ROOT, "Intro %s %.2f to %.2f took %.2f ms (ended at %s)%n",
                    play.name, previous.time, time, (now - previous.nanos) / 1e6, java.time.Instant.now());
        }
        play.frames.add(new Frame(now, time, camera.getPos(), camera.getYaw(), camera.getPitch(), camera.isThirdPerson(),
                FirstWizardIntroClient.cinematic()));
        if (time < 0) return;
        play.nativeFrames++;
        if (!play.recording || capture.full()) return;
        // Use the same fractional tick as the scene. A slow render or full queue leaves a hole in the
        // timeline. Never duplicate an earlier frame, or squeeze out missing time by renumbering files.
        int slot = (int) Math.floor(time * FPS / 20);
        if (slot <= play.lastSlot || time >= FirstWizardIntroClient.scene().length()) return;
        play.lastSlot = slot;
        int tick = (int) Math.floor(time);
        String file = String.format(Locale.ROOT, "intro-%s-%06d.png", play.name, slot);
        long elapsed = now - play.frames.getFirst().nanos;
        rows.add(play.name + "\t" + slot + "\t" + elapsed + "\t" + tick + "\t" + (time - tick) + "\tscreenshots/" + file);
        shot(client, file);
        play.submitted++;
    }

    void shot(MinecraftClient client, String file) {
        if (FRAME_TIMES) return;
        var window = client.getWindow();
        if (window.getFramebufferWidth() != width || window.getFramebufferHeight() != height) {
            capture.fail("Framebuffer changed size at " + file);
            return;
        }
        capture.shot(client, file);
    }

    void write(List<String> report) throws IOException {
        // Called after all asynchronous PNG callbacks. Publish the manifest in submission order.
        if (capture.failure() != null) throw new AssertionError("Intro screenshot failed: " + capture.failure());
        for (Play play : plays) {
            if (play.recording && play.submitted == 0) throw new AssertionError("No reel frames for " + play.name);
            report.add(play.stats());
        }
        if (!REEL.isEmpty()) Files.write(Path.of("FIRST_WIZARD_INTRO_REEL.tsv"), rows);
        if (FRAME_TIMES) try (var out = Files.newBufferedWriter(Path.of("FIRST_WIZARD_INTRO_FRAMES.tsv"))) {
            out.write("scene\telapsed_ns\tscene_tick\tx\ty\tz\tyaw\tpitch\tthird_person\tcinematic\n");
            for (Play play : plays) for (Frame frame : play.frames) {
                out.write(play.name + "\t" + (frame.nanos - play.frames.getFirst().nanos) + "\t" + frame.time
                        + "\t" + frame.pos.x + "\t" + frame.pos.y + "\t" + frame.pos.z
                        + "\t" + frame.yaw + "\t" + frame.pitch + "\t" + frame.thirdPerson + "\t" + frame.cinematic + "\n");
            }
        }
    }
}
