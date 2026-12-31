package com.anton.elementalwands.client.blockink;

import com.anton.elementalwands.client.FirstWizardIntroClient;
import com.anton.elementalwands.end.EndArena;
import com.anton.elementalwands.end.EndIntroTrack;
import com.anton.elementalwands.entity.firstwizard.FirstWizardEntity;
import com.mojang.blaze3d.systems.RenderSystem;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.fog.FogRenderer;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.player.PlayerSkinType;
import net.minecraft.particle.ParticlesMode;
import net.minecraft.util.Arm;
import net.minecraft.util.math.Vec3d;

/** The End intro's world pass. Extract the simulation state once, then draw the living sky
 * and its pour together with the dragon's breath and the smaller ink effects. */
public final class EndSkyFx {
    private record Frame(Vec3d camera, GreedSky sky, SkyPour pour, EndIntroTrack track,
                         EndIntroTrack.Scene scene, double tick, boolean embers) {}
    private static final RenderStateDataKey<Frame> MESH = RenderStateDataKey.create(() -> "First Wizard sky");
    private static final Frame NONE = new Frame(null, null, null, null, null, 0, false);
    private static final double FAR = 400;
    private static final int SKY_VIEW = 12;
    private static FogRenderer skyFog;

    private EndSkyFx() {}

    public static void register() {
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> {
            if (skyFog != null) skyFog.close();
            skyFog = null;
        });
        WorldRenderEvents.END_EXTRACTION.register(context -> {
            context.worldState().setData(MESH, NONE);
            ClientWorld world = context.world();
            if (world == null || world.getRegistryKey() != EndArena.WORLD) return;
            float delta = context.tickCounter().getTickProgress(false);
            EndIntroTrack.Scene scene = FirstWizardIntroClient.scene();
            double waiting = FirstWizardIntroClient.waitingPool(delta);
            if (scene == null && waiting <= 0) return;
            Vec3d camera = context.camera().getPos();
            if (camera.horizontalLengthSquared() > FAR * FAR) return;
            double now = scene == null ? (world.getTime() + (double) delta) / 20.0 : FirstWizardIntroClient.skyTime(delta);
            boolean embers = MinecraftClient.getInstance().options.getParticles().getValue() == ParticlesMode.ALL;
            EndIntroTrack track = EndIntroTrack.get();
            double t = scene == null ? 0 : FirstWizardIntroClient.sceneTime(delta);
            GreedSky sky = new GreedSky(track, scene, t, waiting, now, embers);
            SkyPour pour = scene == null ? null : condensing(track, scene, t, world, embers, sky, now);
            context.worldState().setData(MESH, new Frame(camera, sky, pour, track, scene, t, embers));
        });
        WorldRenderEvents.BEFORE_TRANSLUCENT.register(context -> {
            Frame frame = context.worldState().getDataOrDefault(MESH, NONE);
            if (frame == NONE || !frame.sky.visible() && frame.pour == null) return;
            var consumers = context.consumers();
            var layer = RenderLayer.getEntityCutoutNoCull(SkyMesh.TEXTURE);
            Vec3d offset = EndIntroTrack.world(Vec3d.ZERO).subtract(frame.camera);
            var sky = new SkyMesh(consumers.getBuffer(layer), context.matrices().peek(), offset);
            frame.sky.draw(sky);
            if (frame.scene != null && frame.scene.full()) {
                DragonWound.draw(sky, frame.scene, frame.tick, frame.embers);
                DragonDuel.draw(sky, frame.track, frame.scene, frame.tick, frame.embers);
                StolenBreath.draw(sky, frame.track, frame.scene, frame.tick, frame.embers);
            }
            if (frame.pour != null) frame.pour.draw(sky);
            if (consumers instanceof VertexConsumerProvider.Immediate immediate) drawSky(immediate, layer);
        });
    }

    /** At short view distances, fog cuts the roof off just beyond the first pillars. Draw only
     * this layer with the usual twelve-chunk End haze. Keep world depth, submersion and status fog.
     * The camera, chunk loading and every other layer keep the player's own settings. */
    private static void drawSky(VertexConsumerProvider.Immediate immediate, RenderLayer layer) {
        var client = MinecraftClient.getInstance();
        if (client.world == null || client.options.getClampedViewDistance() >= SKY_VIEW) {
            immediate.draw(layer);
            return;
        }
        if (skyFog == null) skyFog = new FogRenderer();
        var previous = RenderSystem.getShaderFog();
        var ticks = client.getRenderTickCounter();
        try {
            skyFog.applyFog(client.gameRenderer.getCamera(), SKY_VIEW, false, ticks,
                    client.gameRenderer.getSkyDarkness(ticks.getTickProgress(false)), client.world);
            RenderSystem.setShaderFog(skyFog.getFogBuffer(FogRenderer.FogType.WORLD));
            immediate.draw(layer);
        } finally {
            RenderSystem.setShaderFog(previous);
            skyFog.rotate();
        }
    }

    // ------------------------------------------------------------------ the condensing

    private static SkyPour condensing(EndIntroTrack track, EndIntroTrack.Scene scene, double t,
                                      ClientWorld world, boolean embers, GreedSky sky, double time) {
        double drape = scene.value("drape", t), top = scene.value("top", t), formed = scene.value("formed", t);
        if (drape <= 0 || formed >= 1) return null;
        int hand = -1;
        boolean slim = false;
        if (world.getEntityById(FirstWizardIntroClient.sceneCopy()) instanceof FirstWizardEntity copy) {
            hand = copy.getMainArm() == Arm.LEFT ? 1 : -1;
            slim = WizardBody.skinOf(copy).model() == PlayerSkinType.SLIM;
        }
        return new SkyPour(sky.centre(), track.form(), hand, drape, top,
                formed, time, t - scene.beat("touch"), embers, slim);
    }
}
