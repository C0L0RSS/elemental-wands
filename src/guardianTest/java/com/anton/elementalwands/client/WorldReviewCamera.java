package com.anton.elementalwands.client;

import com.anton.elementalwands.client.screen.WandHubScreen;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.util.ScreenshotRecorder;

/** Hosted fixtures only. The server requests a still and waits for the client to finish writing it. */
public final class WorldReviewCamera {
    private volatile String pending;
    private volatile boolean saving;
    private boolean hideHud;
    private int wait;

    public WorldReviewCamera() {
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.player == null || client.world == null) return;
            WandWelcome.reset();
            if (client.currentScreen instanceof WandHubScreen) client.setScreen(null);
            String name = pending;
            if (name == null || saving || client.currentScreen != null || client.getOverlay() != null) return;
            client.options.hudHidden = hideHud;
            if (wait-- > 0) return;
            saving = true;
            ScreenshotRecorder.saveScreenshot(client.runDirectory, name + ".png", client.getFramebuffer(), 1, message -> {
                pending = null;
                saving = false;
            });
        });
    }

    public void take(String name, int settleTicks) {
        take(name, settleTicks, true);
    }

    public void take(String name, int settleTicks, boolean hideHud) {
        if (pending != null) throw new IllegalStateException("Waiting for " + pending);
        this.hideHud = hideHud;
        wait = settleTicks;
        pending = name;
    }

    public boolean busy() { return pending != null; }
}
