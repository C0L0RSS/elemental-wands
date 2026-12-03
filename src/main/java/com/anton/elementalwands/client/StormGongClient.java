package com.anton.elementalwands.client;

import com.anton.elementalwands.summit.StormAerie;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.ActionResult;

/**
 * Striking the storm gong takes a fresh press of the use key. Held down, the key repeats a block's
 * use every four ticks, as fast as a player clicks again, so only the client can tell a hold from a
 * second strike: while the key has stayed down since its last strike, it sends none (StormAerie.ring
 * then counts every strike it is sent).
 */
public final class StormGongClient {
    private StormGongClient() {}

    /** The use key has been down since the last strike this client sent. */
    private static boolean held;

    public static void init() {
        // A key let go frees the next strike. Seen every frame, not only every tick: a player who lets
        // go and presses again between two ticks still strikes twice. Before each tick's input too, in
        // case a frame draws no world.
        WorldRenderEvents.END_EXTRACTION.register(context -> release(MinecraftClient.getInstance()));
        ClientTickEvents.START_CLIENT_TICK.register(StormGongClient::release);
        // Fabric sends no packet for a use the client fails, so a held repeat never reaches the server.
        // In singleplayer this also runs for the server's world, which it leaves alone.
        UseBlockCallback.EVENT.register((player, world, hand, hit) -> {
            if (!world.isClient() || StormAerie.gong(world, hit.getBlockPos()) == null) return ActionResult.PASS;
            if (held) return ActionResult.FAIL;
            held = true;
            return ActionResult.PASS;
        });
    }

    private static void release(MinecraftClient client) { if (!client.options.useKey.isPressed()) held = false; }
}
