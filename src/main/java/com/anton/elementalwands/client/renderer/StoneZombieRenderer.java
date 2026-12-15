package com.anton.elementalwands.client.renderer;

import com.anton.elementalwands.client.model.StoneZombieModel;
import com.anton.elementalwands.entity.StoneZombieEntity;
import net.minecraft.client.render.entity.EntityRendererFactory;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

/** The petrified congregation: church stone, with eyes that glow (a glow mask) once it wakes. */
public class StoneZombieRenderer extends GeoEntityRenderer<StoneZombieEntity, StoneZombieRenderState> {

    public StoneZombieRenderer(EntityRendererFactory.Context ctx) {
        super(ctx, new StoneZombieModel());
        this.shadowRadius = .45f;
        withRenderLayer(AutoGlowingGeoLayer::new);
    }

    @Override
    public StoneZombieRenderState createRenderState(StoneZombieEntity entity, Void obj) {
        return new StoneZombieRenderState();
    }
}
