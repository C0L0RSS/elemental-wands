package com.anton.elementalwands.client.blockink;

import com.anton.elementalwands.client.blockfire.BlockFireMesh;
import com.anton.elementalwands.entity.firstwizard.FirstWizardEffectEntity;
import java.util.List;
import java.util.Map;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.Vec3d;

/**
 * One frame of the First Wizard's effects. Each mesh uses its own boss texture. The painted
 * rows keep the element kits' material order so their primitives share the same UVs.
 * The world clock includes the partial tick. Reduced particles thin the optional accents.
 */
public record InkFrame(BlockFireMesh fire, AtlasMesh ink, AtlasMesh space, AtlasMesh wind, AtlasMesh stone, AtlasMesh nature,
                       double now, float delta, ClientWorld world, boolean embers, Vec3d look, List<Surface> surfaces,
                       List<FirstWizardEffectEntity> effects, Map<Integer, Vec3d[]> tips) {
    /** Camera-relative geometry that shares the intro's ink texture and draw call with the copy's droplets. */
    interface Surface { void emit(SkyMesh mesh); }

    public Vec3d camera() { return ink.camera; }

    /** One copy can have an older projectile in flight. Match the current windup by owner and clock. */
    FirstWizardEffectEntity current(int owner, String kind, double age) {
        for (var fx : effects) {
            if (fx.ownerId() == owner && fx.kind().equals(kind) && Math.abs(fx.age(delta) - age) < 2) return fx;
        }
        return null;
    }

    /** World-space end of the rendered limb, or null for a missing copy, phase one or an ungrown limb. */
    public Vec3d tip(FirstWizardEffectEntity effect, int arm) {
        Vec3d[] points = tips.get(effect.ownerId());
        return points == null ? null : points[arm];
    }

    /** Whether a point is close enough to the camera to be worth drawing. */
    public boolean near(Vec3d point, double reach) { return ink.camera.squaredDistanceTo(point) < reach * reach; }
}
