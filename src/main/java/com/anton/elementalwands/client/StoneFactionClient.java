package com.anton.elementalwands.client;

import com.anton.elementalwands.client.renderer.BellbackRenderer;
import com.anton.elementalwands.entity.stone.StoneFactionContent;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;

/**
 * Renderers and client effects of the Bellback and the petrified congregation. Registered here, not in the shared
 * client start-up. The congregation keeps its existing renderer registration ({@code StoneZombieRenderer}).
 */
public final class StoneFactionClient {
    private StoneFactionClient() {}

    public static void init() {
        EntityRendererRegistry.register(StoneFactionContent.BELLBACK, BellbackRenderer::new);
    }
}
