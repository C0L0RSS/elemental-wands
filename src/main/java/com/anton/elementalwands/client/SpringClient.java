package com.anton.elementalwands.client;

import com.anton.elementalwands.spring.SpringContent;
import com.anton.elementalwands.spring.SpringLocations;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientBlockEntityEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientWorldEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.block.entity.BlockEntityRendererFactories;

public final class SpringClient {
    private static final SpringLocations LOCATIONS = new SpringLocations();
    private static boolean resonating;
    private static boolean sampled;

    private SpringClient() {}

    public static void init() {
        BlockEntityRendererFactories.register(SpringContent.WELLHEAD_ENTITY, SpringOddityRenderer::new);
        ClientBlockEntityEvents.BLOCK_ENTITY_LOAD.register(LOCATIONS::load);
        ClientBlockEntityEvents.BLOCK_ENTITY_UNLOAD.register(LOCATIONS::unload);
        ClientWorldEvents.AFTER_CLIENT_WORLD_CHANGE.register((client, world) -> reset());
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> reset());
        ClientTickEvents.END_CLIENT_TICK.register(client -> sampled = false);
    }

    private static void reset() {
        LOCATIONS.clear();
        sampled = resonating = false;
    }

    public static boolean inReach(MinecraftClient client) {
        var player = client.player;
        return player != null && client.world != null && !player.isSpectator()
                && LOCATIONS.inReach(client.world, player.getX(), player.getY(), player.getZ());
    }

    /** A small stone cup with a fleck rising out of it, shown while the charge bonus applies. */
    public static void drawResonance(DrawContext context, int x, int y) {
        // Look up reach at most once per client tick, only while showing the spell row.
        var client = MinecraftClient.getInstance();
        var player = client.player;
        if (player == null || client.world == null || player.isSpectator()) return;
        if (!sampled) {
            resonating = inReach(client);
            sampled = true;
        }
        if (!resonating) return;
        context.fill(x, y - 1, x + 9, y + 2, 0xEA182432);
        context.fill(x + 1, y + 2, x + 8, y + 4, 0xEA182432);
        context.fill(x + 2, y + 4, x + 7, y + 5, 0xEA182432);
        context.fill(x + 1, y, x + 8, y + 1, 0xFFCDF3E5);
        context.fill(x + 2, y + 1, x + 7, y + 3, 0xFF619B9C);
        context.fill(x + 3, y + 1, x + 6, y + 2, 0xFF8ADACA);
        context.fill(x + 3, y + 3, x + 6, y + 4, 0xFFF0C885);
        // One pixel climbs out of the cup every two seconds and fades as it goes.
        int rise = Math.floorMod(player.age, 40) / 8;
        int alpha = 0xFF - rise * 0x30;
        context.fill(x + 4, y - 1 - rise, x + 5, y + 1 - rise, alpha << 24 | 0xE2F3DB);
    }
}
