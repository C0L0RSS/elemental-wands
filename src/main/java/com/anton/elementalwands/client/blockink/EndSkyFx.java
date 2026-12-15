package com.anton.elementalwands.client.blockink;

import static com.anton.elementalwands.client.blockfire.BlockFireKit.*;
import static com.anton.elementalwands.client.blockink.SkyMesh.*;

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
import net.minecraft.particle.ParticlesMode;
import net.minecraft.util.Arm;
import net.minecraft.util.math.Vec3d;

/** The End intro's world pass. Extract the simulation state once, then draw the living sky
 * and its pour together with the dragon's breath and the smaller ink effects. */
public final class EndSkyFx {
    private record Frame(Vec3d camera, GreedSky sky, SkyPour pour, EndIntroTrack track,
                         EndIntroTrack.Scene scene, double tick, double time) {}
    private static final RenderStateDataKey<Frame> MESH = RenderStateDataKey.create(() -> "First Wizard sky");
    private static final Frame NONE = new Frame(null, null, null, null, null, 0, 0);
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
            double now = (world.getTime() + (double) delta) / 20.0;
            boolean embers = MinecraftClient.getInstance().options.getParticles().getValue() == ParticlesMode.ALL;
            EndIntroTrack track = EndIntroTrack.get();
            double t = scene == null ? 0 : FirstWizardIntroClient.sceneTime(delta);
            GreedSky sky = new GreedSky(track, scene, t, waiting, now, embers);
            SkyPour pour = scene == null ? null : condensing(track, scene, t, world, embers, sky, now);
            context.worldState().setData(MESH, new Frame(camera, sky, pour, track, scene, t, now));
        });
        WorldRenderEvents.BEFORE_TRANSLUCENT.register(context -> {
            Frame frame = context.worldState().getDataOrDefault(MESH, NONE);
            if (frame == NONE || !frame.sky.visible() && frame.pour == null) return;
            var consumers = context.consumers();
            var layer = RenderLayer.getEntityCutoutNoCull(SkyMesh.TEXTURE);
            Vec3d offset = EndIntroTrack.world(Vec3d.ZERO).subtract(frame.camera);
            var sky = new SkyMesh(consumers.getBuffer(layer), context.matrices().peek(), offset);
            frame.sky.draw(sky);
            if (frame.scene != null && frame.scene.full()) scene(sky, frame.track, frame.scene, frame.tick, frame.time);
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

    private static void scene(SkyMesh m, EndIntroTrack track, EndIntroTrack.Scene scene, double t, double s) {
        Vec3d bloomAt = track.bloom();
        double breath = scene.value("breath", t);
        if (breath > 0) breath(m, scene.point("mouth", t), bloomAt, breath, s);
        double back = scene.value("back", t);
        Vec3d target = scene.has("target") ? scene.point("target", t) : null;
        if (back > 0 && target != null) stream(m, bloomAt, target, back, s, t >= scene.beat("catch") && t < scene.beat("burst"));
        double remains = scene.value("remains", t);
        if (remains > 0 && remains < 1 && target != null) remains(m, target, bloomAt, remains);
    }

    private static final int HOT = 0xff98ef, FLAME = 0xc93ebf, CORE = 0xffdafa;

    /** Three ragged currents. The direction reverses at the snap, with a dark skin round the stolen breath. */
    private static void current(SkyMesh m, Vec3d start, Vec3d end, double power, double s, boolean returning) {
        Vec3d d = end.subtract(start);
        double len = d.length();
        if (len < .05) return;
        Vec3d[] b = basis(d);
        int steps = Math.max(8, (int)Math.ceil(len*2));
        for (int strand = 0; strand < 3; strand++) {
            Vec3d last = null;
            for (int j = 0; j <= steps; j++) {
                double u = j / (double)steps;
                double a = strand*TAU/3 + u*len*.54 - s*7 + .28*Math.sin(j*.36+s*6);
                double pulse = .5 + .5*Math.cos(1.8*u*len - s*15 + strand);
                double spread = power * (returning ? .44 : .13 + .76*u);
                Vec3d p = start.add(d.multiply(u)).add(b[0].multiply(Math.cos(a)*spread))
                        .add(b[2].multiply(Math.sin(a)*spread));
                double w = spread * (.52 + .39*pulse);
                int edge = strand == 0 ? mix(HOT, CORE, pulse) : strand == 1 ? AMETHYST : FLAME;
                if (last != null) m.link(last, p, b[0], w, w*.86, returning && strand == 1 ? INK : mix(FLAME, RIM, u), edge);
                last = p;
            }
        }
        for (int i = 0; i < 54; i++) {
            double u = fract(s*1.35 + rnd(i*7.7)), a = i*2.4 + 2.6*s;
            double r = (returning ? .67 + rnd(i)*.6 : (.2+1.8*u)*rnd(i*3.1)) * power;
            Vec3d p = start.add(d.multiply(u)).add(b[0].multiply(r*Math.cos(a))).add(b[2].multiply(r*Math.sin(a)));
            double w = power*(.08+.24*rnd(i*4.3))*Math.sin(Math.PI*u);
            m.drop(p, b[1], w, returning && i%3==0 ? INK : AMETHYST, i%4==0 ? HOT : LILAC);
        }
    }

    private static void breath(SkyMesh m, Vec3d mouth, Vec3d to, double amount, double s) {
        current(m, mouth, to, amount, s, false);
        for (int i = 0; i < 16; i++) {
            double u = fract(s*1.2+i/16.), a = i*TAU/16+s*.4;
            Vec3d radial = v(Math.cos(a), 0, Math.sin(a));
            m.drop(to.add(radial.multiply(1+3*u)).add(0,-.32,0), radial, .31*(1-u)*amount, RIM, HOT);
        }
    }

    private static void stream(SkyMesh m, Vec3d from, Vec3d target, double back, double s, boolean holding) {
        Vec3d end = from.lerp(target, back);
        current(m, from, end, 1, s, true);
        if (back < .999) m.drop(end, target.subtract(from).normalize(), .84, FLAME, CORE);
        if (holding) for (int i = 0; i < 26; i++) {
            double a = rnd(i * 1.9) * TAU + s * (2.2 + rnd(i) * 1.2), rr = 3.5 + 2.2 * Math.sin(s * .9 + i), y = 3 * Math.sin(s * 1.3 + i * .7);
            Vec3d p = target.add(Math.cos(a) * rr, y, Math.sin(a) * rr);
            m.drop(p, v(-Math.sin(a),0,Math.cos(a)), .22+.31*rnd(i), i%2==0 ? TAR : FLAME, i%3==0 ? HOT : AMETHYST);
        }
    }

    /** What is left of the dragon: a flash, then its pieces flung out and drawn up into the bloom, cooling to ink. */
    private static void remains(SkyMesh m, Vec3d from, Vec3d into, double k) {
        if (k < .1) {
            double f = k / .1;
            for (int i = 0; i < 20; i++) {
                Vec3d dir = sphereDir(i, 20);
                m.drop(from.add(dir.multiply(4*f)), dir, 1.15*(1-f)+.15, FLAME, CORE);
            }
        }
        for (int i = 0; i < 64; i++) {
            Vec3d dir = sphereDir(i, 64);
            double reach = 9 + 6 * rnd(i * 3.3);
            Vec3d out = from.add(dir.multiply(reach * (1 - Math.pow(1 - Math.min(1, k / .25), 2))));
            Vec3d p;
            double cool = 0;
            double size = .55 + .35 * rnd(i * 1.1);
            if (k < .25) p = out;
            else {
                double g = Math.pow((k - .25) / .75, 1.6);
                Vec3d mid = from.add(dir.multiply(reach)).lerp(into, g);
                p = mid.add(dir.crossProduct(UP).multiply(Math.sin(g * Math.PI) * 2.5));
                size *= 1 - .6 * g;
                cool = Math.sqrt(g);
            }
            m.drop(p, dir.lerp(UP, cool).normalize(), size*.57, mix(FLAME, INK, cool), mix(HOT, RIM, cool));
        }
    }

    // ------------------------------------------------------------------ the condensing

    private static SkyPour condensing(EndIntroTrack track, EndIntroTrack.Scene scene, double t,
                                      ClientWorld world, boolean embers, GreedSky sky, double time) {
        double drape = scene.value("drape", t), top = scene.value("top", t), formed = scene.value("formed", t);
        if (drape <= 0 || formed >= 1) return null;
        boolean left = world.getEntityById(FirstWizardIntroClient.sceneCopy()) instanceof FirstWizardEntity copy
                && copy.getMainArm() == Arm.LEFT;
        return new SkyPour(sky.centre(), track.form(), left ? 1 : -1, drape, top,
                formed, time, t - scene.beat("touch"), embers);
    }
}
