package com.anton.elementalwands.client.renderer;

import com.anton.elementalwands.entity.cinder.TitheCollectorEntity;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.base.GeoRenderState;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

/**
 * Draws the Tithe Collector. The class keeps the name of the entity id it renders, {@code fire_spirit}, which the
 * shared client start-up registers. Its eyes, embers and medallion glow through the glow mask.
 */
public class FireSpiritRenderer extends GeoEntityRenderer<TitheCollectorEntity, FireSpiritRenderState> {
    public FireSpiritRenderer(EntityRendererFactory.Context context) {
        super(context, new Model());
        this.shadowRadius = .45f;
        withRenderLayer(AutoGlowingGeoLayer::new);
    }

    /** The coals in its coat keep the gold dish and the chain legible in the dark. */
    @Override protected int getBlockLight(TitheCollectorEntity entity, BlockPos pos) {
        return Math.max(12, super.getBlockLight(entity, pos));
    }

    /** The death clip lays the body down itself; skip the vanilla sideways tip. */
    @Override
    protected float getDeathMaxRotation(GeoRenderState renderState) { return 0; }

    /** The whirled coffer and the sprawled corpse reach well past the hitbox. */
    @Override
    protected Box getBoundingBox(TitheCollectorEntity entity) {
        return super.getBoundingBox(entity).expand(2.5, 1.5, 2.5);
    }

    @Override
    public FireSpiritRenderState createRenderState(TitheCollectorEntity entity, Void relatedObject) { return new FireSpiritRenderState(); }

    static final class Model extends GeoModel<TitheCollectorEntity> {
        private static final Identifier MODEL = Identifier.of("elementalwands", "geckolib/models/tithe_collector.geo.json");
        private static final Identifier TEXTURE = Identifier.of("elementalwands", "textures/entity/tithe_collector.png");
        private static final Identifier ANIMATION = Identifier.of("elementalwands", "geckolib/animations/tithe_collector.animation.json");

        @Override public Identifier getModelResource(GeoRenderState renderState) { return MODEL; }
        @Override public Identifier getTextureResource(GeoRenderState renderState) { return TEXTURE; }
        @Override public Identifier getAnimationResource(TitheCollectorEntity animatable) { return ANIMATION; }
    }
}
