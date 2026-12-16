package com.anton.elementalwands.client.watcher;

import com.anton.elementalwands.watcher.WatcherPayload;
import com.anton.elementalwands.watcher.WatcherRules;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;

/**
 * This client's ink watcher: at most one at a time, made when the server's {@link WatcherPayload} arrives and dropped
 * when it vanishes, the player dies or the world changes. Only the figure itself is drawn.
 */
public final class InkWatchers {
    private static WatcherFigure figure;

    private InkWatchers() {}

    public static void register() {
        ClientPlayNetworking.registerGlobalReceiver(WatcherPayload.ID, (payload, context) -> {
            // A new one replaces any still out (only the review command sends one while another stands).
            figure = WatcherFigure.of(payload, context.client());
        });
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (figure == null || client.isPaused()) return;
            figure.tick(client);
            if (figure.gone()) figure = null;
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> figure = null);
        WorldRenderEvents.BEFORE_ENTITIES.register(context -> {
            WatcherFigure f = figure;
            var camera = context.worldState().cameraRenderState;
            if (f == null || !f.visible() || f.world != MinecraftClient.getInstance().world || camera == null || camera.pos == null) return;
            var client = MinecraftClient.getInstance();
            f.draw(client, context.matrices(), context.commandQueue(), camera, client.getRenderTickCounter().getTickProgress(false));
        });
        WorldRenderEvents.END_EXTRACTION.register(context -> {
            WatcherFigure f = figure;
            if (f == null || f.world != context.world()) return;
            var client = MinecraftClient.getInstance();
            if (client.player == null) return;
            // The first frame back round the corner must be empty.
            var bounds = f.prepare(context.tickCounter().getTickProgress(false));
            f.updateSight(client.player, context.camera().getPos(), context.frustum().isVisible(bounds));
            if (f.gone()) figure = null;
        });
    }

    /** For fixtures and review: a watcher can be waiting out of frame for its first sighting. */
    public static boolean shown() { return figure != null; }
    public static boolean visible() { return figure != null && figure.visible(); }
    /** For fixtures and review: position, head direction and form. */
    public static net.minecraft.util.math.Vec3d feet() { return figure == null ? null : figure.feet; }
    public static net.minecraft.util.math.Vec3d gaze() { return figure == null ? null : figure.gaze(); }
    public static WatcherRules.Kind kind() { return figure == null ? null : figure.kind; }
}
