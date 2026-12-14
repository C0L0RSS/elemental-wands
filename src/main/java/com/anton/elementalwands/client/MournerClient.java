package com.anton.elementalwands.client;

import com.anton.elementalwands.client.renderer.HollowUndeadRenderer;
import com.anton.elementalwands.entity.undead.MournerContent;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;

/** The Mourner's renderer: the Hollow undead renderer with its own model, texture and eye glow. */
public final class MournerClient {
    private MournerClient() {}

    public static void init() {
        EntityRendererRegistry.register(MournerContent.MOURNER, context -> new HollowUndeadRenderer<>(context, "mourner", .45f));
    }
}
