package com.anton.elementalwands.client;

import com.anton.elementalwands.client.blockink.DragonLight;
import com.anton.elementalwands.end.EndIntroTrack;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.entity.state.EnderDragonEntityRenderState;
import net.minecraft.client.render.entity.state.EntityRenderState;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.boss.dragon.EnderDragonEntity;
import net.minecraft.util.math.Vec3d;

/**
 * The intro's Ender Dragon: the vanilla entity and its vanilla renderer, but never in any world. Each client makes its
 * own, places it from the track every tick (where it is, which way it faces, its wing beat, when it is struck and how
 * far its death has run) and draws it straight into the world, so it has no AI, hurts nobody, breaks nothing, has no
 * boss bar and leaves nothing behind. Its neck and tail follow its path as the vanilla dragon's do, from the history
 * of where it has been. The track adds a nose pitch and a roll the vanilla model does not have, so it can bank, climb
 * to breathe up into the pool, and writhe in the stream that kills it. Its death is vanilla's rays and dissolve.
 */
public final class FirstWizardIntroDragon {
    private static EnderDragonEntity dragon;
    private static ClientWorld made;
    private static double shownAt = -1;

    private FirstWizardIntroDragon() {}

    static void init() {
        ClientTickEvents.END_CLIENT_TICK.register(FirstWizardIntroDragon::tick);
        WorldRenderEvents.BEFORE_ENTITIES.register(context -> {
            if (dragon == null) return;
            var client = MinecraftClient.getInstance();
            var camera = context.worldState().cameraRenderState;
            if (camera == null || camera.pos == null) return;
            draw(client, context.matrices(), context.commandQueue(), camera, client.getRenderTickCounter().getTickProgress(false));
        });
    }

    /** For fixtures: the dragon is in the scene on this client now. */
    public static boolean shown() { return dragon != null; }
    /** For fixtures: where it is, or null. */
    public static Vec3d position() { return dragon == null ? null : dragon.getEntityPos(); }

    private static void tick(MinecraftClient client) {
        EndIntroTrack.Scene scene = FirstWizardIntroClient.scene();
        double t = FirstWizardIntroClient.sceneTime(0);
        if (scene == null || !scene.full() || client.world == null || t < 0 || scene.value("shown", t + 1) < .5) {
            dragon = null;
            made = null;
            shownAt = -1;
            return;
        }
        if (dragon == null || made != client.world) {
            dragon = new EnderDragonEntity(EntityType.ENDER_DRAGON, client.world);
            dragon.setSilent(true);
            made = client.world;
            shownAt = -1;
        }
        sample(scene, Math.floor(t));
    }

    // The playhead can run very slightly faster or slower during a clock correction.
    // Always interpolate the two samples surrounding this actual frame.
    private static void sample(EndIntroTrack.Scene scene, double now) {
        if (now == shownAt) return;
        Vec3d at = EndIntroTrack.world(scene.point("dragon", now)), next = EndIntroTrack.world(scene.point("dragon", now + 1));
        // The neck and tail are sampled at offsets into vanilla's circular history.
        // Rebuild it from the real flight on a late join, a clock correction or a replay.
        if (shownAt < 0 || now != shownAt + 1) {
            for (int i = 62; i >= 0; i--) {
                double past = Math.max(0, now - i);
                dragon.frameTracker.tick(EndIntroTrack.world(scene.point("dragon", past)).y, scene.value("d_yaw", past));
            }
        }
        shownAt = now;
        dragon.setPosition(at.x, at.y, at.z);
        dragon.resetPosition();
        dragon.setPosition(next.x, next.y, next.z);
        float yawNow = scene.value("d_yaw", now), yawNext = scene.value("d_yaw", now + 1);
        dragon.lastYaw = yawNow;
        dragon.setYaw(yawNext);
        dragon.lastWingPosition = scene.value("wing", now);
        dragon.wingPosition = scene.value("wing", now + 1);
        dragon.hurtTime = Math.round(scene.value("hurt", now));
        dragon.ticksSinceDeath = Math.round(scene.value("death", now + 1));
        dragon.frameTracker.tick(next.y, yawNext);
        dragon.age++;
    }

    private static void draw(MinecraftClient client, net.minecraft.client.util.math.MatrixStack matrices,
            net.minecraft.client.render.command.OrderedRenderCommandQueue queue, net.minecraft.client.render.state.CameraRenderState camera, float delta) {
        EndIntroTrack.Scene scene = FirstWizardIntroClient.scene();
        double t = FirstWizardIntroClient.sceneTime(delta);
        if (scene == null || !scene.full() || t < 0) return;
        sample(scene, Math.floor(t));
        delta = (float) (t - shownAt);
        var manager = client.getEntityRenderDispatcher();
        EntityRenderState state = manager.getAndUpdateRenderState(dragon, delta);
        // This actor never ticks its AI. The default stationary pose bends the neck down into
        // the chest, away from the breath. Use the in-flight neck for the whole pass.
        if (state instanceof EnderDragonEntityRenderState flight) {
            flight.sittingOrHovering = false;
            flight.ticksSinceDeath = scene.value("death", t);
            flight.setData(IntroDragonPose.POSE, IntroDragonPose.at(scene, t));
        }
        // Lit to read against the End's dark sky, as the boss rule asks of anything the players must follow.
        state.light = LightmapTextureManager.pack(13, 15);
        state.shadowRadius = 0;
        state.shadowPieces.clear();
        state.displayName = null;
        Vec3d at = dragon.getLerpedPos(delta);
        matrices.push();
        matrices.translate(at.x - camera.pos.x, at.y - camera.pos.y, at.z - camera.pos.z);
        // Once the skin is almost gone, draw the vanilla rays back into the chest.
        // Leave a bright knot at the very spot the three currents break out from.
        float scale = lastLight(scene.beat("burst") - t);
        if (scale < 1) {
            matrices.translate(0, 1.2 * (1 - scale), 0);
            matrices.scale(scale, scale, scale);
        }
        IntroDragonPose.bank(matrices, scene, t);
        manager.render(state, camera, 0, 0, 0, matrices, queue);
        if (state instanceof EnderDragonEntityRenderState flight && t < scene.beat("death")) {
            IntroDragonPose.orient(matrices, flight);
            DragonLight.submit(queue, matrices, flight, scene, t, at.distanceTo(camera.pos));
        }
        matrices.pop();
    }

    static float lastLight(double ticksLeft) {
        double k = Math.clamp((ticksLeft + 1) / 9, 0, 1);
        return (float) (.045 + .955 * k * k * (3 - 2 * k));
    }
}
