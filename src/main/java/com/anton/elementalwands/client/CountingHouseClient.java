package com.anton.elementalwands.client;

import com.anton.elementalwands.counting.CountingHouseContent;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.minecraft.client.render.entity.VillagerEntityRenderer;

public final class CountingHouseClient {
    private CountingHouseClient() {}

    public static void init() {
        EntityRendererRegistry.register(CountingHouseContent.KEEPER, VillagerEntityRenderer::new);
    }
}
