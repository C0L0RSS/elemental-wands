package com.anton.elementalwands.client;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.util.ScreenshotRecorder;
import net.minecraft.util.Util;

/** Native readback on the render thread. Keep all filesystem calls on Minecraft's I/O workers. */
final class FirstWizardCapture {
    private final int limit;
    private final AtomicInteger pending = new AtomicInteger();
    private final AtomicReference<String> failure = new AtomicReference<>();
    private final Set<String> written = ConcurrentHashMap.newKeySet();
    private Path directory;

    FirstWizardCapture(int limit) { this.limit = limit; }

    boolean pending() { return pending.get() > 0; }
    boolean full() { return pending.get() >= limit; }
    boolean written(String file) { return written.contains(file); }
    String failure() { return failure.get(); }
    void fail(String message) { failure.compareAndSet(null, message); }

    // The first few workers may arrive together. Only the directory setup is serialized.
    private synchronized Path directory(Path root) throws IOException {
        if (directory == null) directory = Files.createDirectories(root.resolve("screenshots"));
        return directory;
    }

    void shot(MinecraftClient client, String file) {
        Path root = client.runDirectory.toPath();
        pending.incrementAndGet();
        try {
            ScreenshotRecorder.takeScreenshot(client.getFramebuffer(), image -> {
                try {
                    Util.getIoWorkerExecutor().execute(() -> write(root, file, image));
                } catch (RuntimeException rejected) {
                    // The worker never took ownership of this native buffer.
                    image.close();
                    fail(file + ": " + rejected);
                    pending.decrementAndGet();
                }
            });
        } catch (RuntimeException readback) {
            fail(file + ": " + readback);
            pending.decrementAndGet();
        }
    }

    private void write(Path root, String file, NativeImage image) {
        try (image) {
            image.writeTo(directory(root).resolve(file));
            written.add(file);
        } catch (IOException | RuntimeException e) {
            fail(file + ": " + e);
        } finally {
            pending.decrementAndGet();
        }
    }
}
