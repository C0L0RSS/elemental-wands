package com.anton.elementalwands.client.watcher;

import com.anton.elementalwands.client.blockink.AtlasMesh;
import com.anton.elementalwands.client.blockink.InkKit;
import com.anton.elementalwands.watcher.WatcherPayload;
import com.anton.elementalwands.watcher.WatcherRules;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.particle.ParticlesMode;

/**
 * This client's ink watcher: at most one at a time, made when the server's {@link WatcherPayload} arrives and dropped
 * when it vanishes, the player dies or the world changes. The model draws with the entities; its ink (an
 * {@link AtlasMesh} on the First Wizard's ink atlas) draws before the translucent pass, as {@code InkEffects} does.
 */
public final class InkWatchers {
    private static WatcherFigure figure;
    /** This frame's ink, built at the end of extraction and drawn before the translucent pass. */
    private static final RenderStateDataKey<AtlasMesh> INK = RenderStateDataKey.create(() -> "Ink watcher");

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
            context.worldState().setData(INK, null);
            WatcherFigure f = figure;
            if (f == null || f.world != context.world()) return;
            var client = MinecraftClient.getInstance();
            if (client.player == null) return;
            // Decide once for the model and its ink. The first frame back round the corner must be empty.
            f.updateSight(client.player, context.camera().getPos(), context.frustum().isVisible(f.bounds));
            if (f.gone()) figure = null;
            if (!f.visible()) return;
            double now = (f.world.getTime() + (double) context.tickCounter().getTickProgress(false)) / 20.0;
            var mesh = new AtlasMesh(InkKit.ATLAS, context.camera().getPos(), !context.camera().isThirdPerson(), now, f.world);
            WatcherInk.draw(mesh, f, client.options.getParticles().getValue() == ParticlesMode.ALL);
            if (!mesh.isEmpty()) context.worldState().setData(INK, mesh);
        });
        WorldRenderEvents.BEFORE_TRANSLUCENT.register(context -> {
            AtlasMesh mesh = context.worldState().getData(INK);
            context.worldState().setData(INK, null);
            if (mesh == null) return;
            var consumers = context.consumers();
            var entry = context.matrices().peek();
            if (mesh.hasSolid()) {
                mesh.emitSolid(consumers.getBuffer(mesh.solidLayer), entry);
                if (consumers instanceof VertexConsumerProvider.Immediate immediate) immediate.draw(mesh.solidLayer);
            }
            if (mesh.hasSee()) {
                mesh.emitSee(consumers.getBuffer(mesh.seeLayer), entry);
                if (consumers instanceof VertexConsumerProvider.Immediate immediate) immediate.draw(mesh.seeLayer);
            }
        });
    }

    /** For fixtures and review: a watcher can be waiting out of frame for its first sighting. */
    public static boolean shown() { return figure != null; }
    public static boolean visible() { return figure != null && figure.visible(); }
    /** For fixtures and review: where the watcher stands and which form arrived. */
    public static net.minecraft.util.math.Vec3d feet() { return figure == null ? null : figure.feet; }
    public static WatcherRules.Kind kind() { return figure == null ? null : figure.kind; }
}
