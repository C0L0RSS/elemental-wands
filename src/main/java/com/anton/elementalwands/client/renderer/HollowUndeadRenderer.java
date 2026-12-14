package com.anton.elementalwands.client.renderer;

import com.anton.elementalwands.entity.undead.HollowUndeadEntity;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.command.RenderCommandQueue;
import net.minecraft.client.render.entity.ArrowEntityRenderer;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.model.EntityModelLayers;
import net.minecraft.client.render.state.CameraRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.render.entity.state.LivingEntityRenderState;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Box;
import software.bernie.geckolib.constant.DataTickets;
import software.bernie.geckolib.constant.dataticket.DataTicket;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.base.GeoRenderState;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.renderer.base.RenderModelPositioner;
import software.bernie.geckolib.util.RenderUtil;

/** Native skeleton parts on the Hollow animation tracks. Only the Brute's club uses the original mesh. */
public class HollowUndeadRenderer<T extends HollowUndeadEntity> extends GeoEntityRenderer<T, HollowUndeadRenderer.State> {
    public enum Kind {
        CRAWLER("hollow_crawler"), ARCHER("hollow_archer"), BRUTE("hollow_brute");

        final String id;

        Kind(String id) {
            this.id = id;
        }
    }

    private final HollowSkeleton skeleton;
    private final HollowArcherItems archer;

    public HollowUndeadRenderer(EntityRendererFactory.Context context, Kind kind, float shadow) {
        super(context, new Model<>(kind.id));
        this.shadowRadius = shadow;
        archer = kind == Kind.ARCHER ? new HollowArcherItems(context) : null;
        skeleton = new HollowSkeleton(kind, context.getPart(EntityModelLayers.SKELETON));
    }

    @Override
    public void addRenderData(T entity, Void relatedObject, State state, float partialTick) {
        if (archer == null) return;
        // The clip turns the skull and wrist together. Vanilla delays the torso turn while
        // standing still, so follow the Archer's synchronized facing even between shots.
        state.bodyYaw = entity.getLerpedYaw(partialTick);
        state.relativeHeadYaw = 0;
        state.addGeckolibData(DataTickets.ENTITY_BODY_YAW, state.bodyYaw);
        state.addGeckolibData(DataTickets.ENTITY_YAW, 0f);
    }

    /** Sample the existing clips once. Each queued part gets its own transform before another mob can pose the rig. */
    @Override
    public void buildRenderTask(State state, MatrixStack matrices, BakedGeoModel baked, GeoModel<T> model,
                                RenderCommandQueue queue, CameraRenderState camera, RenderLayer equipment,
                                int light, int overlay, int color, RenderModelPositioner<State> positioner) {
        if (equipment == null) return;
        if (positioner != null) positioner.run(state, baked);
        model.handleAnimations(createAnimationState(state));
        HollowSkeleton.Draw draw = new HollowSkeleton.Draw(queue, getRenderType(state, HollowSkeleton.SKIN),
                getRenderType(state, HollowAttire.ATLAS), light, overlay, color,
                baked.getBone("jaw").orElseThrow().getRotX(), state);
        for (GeoBone root : baked.topLevelBones()) {
            submitJoint(root, baked, matrices, draw, equipment, camera);
        }
    }

    private void submitJoint(GeoBone bone, BakedGeoModel baked, MatrixStack matrices, HollowSkeleton.Draw draw,
                             RenderLayer equipment, CameraRenderState camera) {
        if (bone.isHidden()) return;
        matrices.push();
        RenderUtil.prepMatrixForBone(matrices, bone);
        String name = bone.getName();
        switch (name) {
            case "bow" -> archer.submit(matrices, draw, baked, bone, getRenderType(draw.state(), HollowArcherItems.ATLAS),
                    getRenderType(draw.state(), ArrowEntityRenderer.TEXTURE));
            case "arrow", "string_top", "string_bottom" -> {} // Submitted with the bow.
            case "club" -> {
                draw.queue().submitCustom(matrices, equipment, (pose, out) -> {
                    MatrixStack local = new MatrixStack();
                    local.peek().copy(pose);
                    renderCubesOfBone(draw.state(), bone, local, out, camera, draw.light(), draw.overlay(), draw.color());
                });
            }
            case "root" -> {}
            default -> skeleton.draw(name, bone, matrices, draw);
        }
        // The native hands end in a single block. Only the Brute's hand has another attachment.
        if (name.equals("root") || name.equals("torso") || name.equals("right_hand")) {
            for (GeoBone child : bone.getChildBones()) {
                if (!name.equals("right_hand") || child.getName().equals("club")) {
                    submitJoint(child, baked, matrices, draw, equipment, camera);
                }
            }
        }
        matrices.pop();
    }

    /** The death clip lays the body down itself; skip the vanilla sideways tip. */
    @Override
    protected float getDeathMaxRotation(GeoRenderState renderState) { return 0; }

    /** Swings, the drawn bow and the sprawled corpse reach well past the hitbox. */
    @Override
    protected Box getBoundingBox(T entity) {
        return super.getBoundingBox(entity).expand(2.5, 1, 2.5);
    }

    @Override
    public State createRenderState(T entity, Void relatedObject) { return new State(); }

    public static final class State extends LivingEntityRenderState implements GeoRenderState {
        private final Map<DataTicket<?>, Object> data = new HashMap<>();
        @Override public <D> void addGeckolibData(DataTicket<D> ticket, D value) { data.put(ticket, value); }
        @Override public boolean hasGeckolibData(DataTicket<?> ticket) { return data.containsKey(ticket); }
        @SuppressWarnings("unchecked")
        @Override public <D> D getGeckolibData(DataTicket<D> ticket) { return (D)data.get(ticket); }
        @Override public Map<DataTicket<?>, Object> getDataMap() { return data; }
    }

    static final class Model<T extends HollowUndeadEntity> extends GeoModel<T> {
        private final Identifier model, texture, animation;

        Model(String name) {
            model = Identifier.of("elementalwands", "geckolib/models/" + name + ".geo.json");
            texture = Identifier.of("elementalwands", "textures/entity/" + name + ".png");
            animation = Identifier.of("elementalwands", "geckolib/animations/" + name + ".animation.json");
        }

        @Override public Identifier getModelResource(GeoRenderState renderState) { return model; }
        @Override public Identifier getTextureResource(GeoRenderState renderState) { return texture; }
        @Override public Identifier getAnimationResource(T animatable) { return animation; }
    }
}
