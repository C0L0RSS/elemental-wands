package com.anton.elementalwands.client;

import com.anton.elementalwands.ElementalWandsMod;
import com.anton.elementalwands.entity.firstwizard.FirstWizardEntity;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.ScreenshotRecorder;
import net.minecraft.text.TranslatableTextContent;
import net.minecraft.util.math.Vec3d;

/** Optional native fight footage and selected sound takes. Both clocks start at tick zero of each case. */
final class FirstWizardReel {
    // Allow short disk stalls without jumping past an entire windup. At the fixture's
    // 1280 x 720, 90 outstanding RGBA frames take at most 317 MiB of pixel data.
    private static final int MAX_PENDING = 90;
    private final List<String> selected;
    private final List<String> cues = new ArrayList<>();
    private int tick;
    private UUID wizard;
    private final LinkedHashMap<String, String> reelRows = new LinkedHashMap<>();
    private final Set<String> written = ConcurrentHashMap.newKeySet();
    private final AtomicInteger pending = new AtomicInteger();
    private String reelCase;
    private long reelStart, lastSlot;
    private double lastSample;

    FirstWizardReel(String cases) {
        selected = Arrays.stream(cases.split(",")).map(String::trim).filter(s -> !s.isEmpty()).toList();
    }

    boolean enabled() { return !selected.isEmpty(); }
    boolean pending() { return pending.get() > 0; }

    void listen(MinecraftClient client) {
        if (!enabled()) return;
        WorldRenderEvents.END_MAIN.register(context -> frame(client));
        cues.add("case\telapsed_ns\ttick\ttake\tpitch\tvolume\tdistance\trange");
        client.getSoundManager().registerListener((sound, set, range) -> {
            if (reelCase == null || !sound.getId().getNamespace().equals(ElementalWandsMod.MOD_ID)) return;
            var take = sound.getSound().getIdentifier();
            if (!take.getNamespace().equals(ElementalWandsMod.MOD_ID)) return;
            var ear = sound.isRelative() ? Vec3d.ZERO : client.gameRenderer.getCamera().getPos();
            double distance = Math.sqrt(ear.squaredDistanceTo(sound.getX(), sound.getY(), sound.getZ()));
            cues.add(reelCase + "\t" + (System.nanoTime() - reelStart) + "\t" + tick + "\t" + take + "\t"
                    + sound.getPitch() + "\t" + sound.getVolume() + "\t" + distance + "\t" + range);
        });
    }

    void tick(String name, UUID wizard, int tick) {
        this.tick = tick;
        if (tick != 0 || !selected.contains(name)) return;
        this.wizard = wizard;
        reelCase = name;
        reelStart = System.nanoTime();
        lastSlot = -1;
        lastSample = -1;
    }

    void end() { reelCase = null; }

    // One native world frame per 1/60 second slot at most, before hand and HUD. Keep actual
    // submission times and holes, so a slow render or full PNG queue never speeds playback up.
    private void frame(MinecraftClient client) {
        if (reelCase == null || client.world == null || pending.get() >= MAX_PENDING) return;
        long elapsed = System.nanoTime() - reelStart;
        long slot = elapsed * 60 / 1_000_000_000L;
        float partial = client.getRenderTickCounter().getTickProgress(false);
        double sample = tick + (double) partial;
        if (slot <= lastSlot || sample <= lastSample) return;
        lastSlot = slot;
        lastSample = sample;
        var boss = client.world.getEntity(wizard) instanceof FirstWizardEntity copy ? copy : null;
        String file = String.format(Locale.ROOT, "reel-%s-%06d.png", reelCase, slot);
        reelRows.put(file, reelCase + "\t" + slot + "\t" + elapsed + "\t" + tick + "\t" + partial + "\t"
                + (boss == null ? "" : boss.castMove()) + "\t" + (boss == null ? -1 : boss.castAge(partial))
                + "\tscreenshots/" + file);
        pending.incrementAndGet();
        ScreenshotRecorder.saveScreenshot(client.runDirectory, file, client.getFramebuffer(), 1, message -> {
            if (message.getContent() instanceof TranslatableTextContent text && text.getKey().equals("screenshot.success"))
                written.add(file);
            pending.decrementAndGet();
        });
    }

    void write(List<String> report, List<String> failures) throws IOException {
        // PNG callbacks can finish out of order. Only include completed writes from this run.
        var lines = new ArrayList<String>();
        lines.add("case\tslot\telapsed_ns\ttick\tpartial\tcast\tcast_age\tfile");
        reelRows.forEach((file, row) -> { if (written.contains(file)) lines.add(row); });
        Files.write(Path.of("FIRST_WIZARD_REEL.tsv"), lines);
        Files.write(Path.of("FIRST_WIZARD_CUES.tsv"), cues);
        report.add("World reel saved " + (lines.size() - 1) + " of " + reelRows.size() + " submitted frames");
        // Missed time slots are legitimate. An accepted screenshot that never reached disk isn't.
        int missing = reelRows.size() - (lines.size() - 1);
        if (missing != 0) failures.add(missing + " submitted reel frames missing after capture");
        for (String name : selected) {
            if (lines.stream().skip(1).noneMatch(row -> row.startsWith(name + "\t")))
                failures.add("No completed reel frames for " + name);
        }
    }
}
