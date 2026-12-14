package com.anton.elementalwands.client;

import com.anton.elementalwands.client.renderer.MournerRenderer;
import com.anton.elementalwands.entity.undead.MournerContent;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;

/** Bind only the Mourner to its dressed skeleton renderer. */
public final class MournerClient {
    private MournerClient() {}

    public static void init() {
        EntityRendererRegistry.register(MournerContent.MOURNER, MournerRenderer::new);
    }
}
