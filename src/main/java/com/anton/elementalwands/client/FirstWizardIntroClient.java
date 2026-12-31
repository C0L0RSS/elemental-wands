package com.anton.elementalwands.client;

import com.anton.elementalwands.end.EndArena;
import com.anton.elementalwands.end.EndIntroTrack;
import com.anton.elementalwands.end.EndSky;
import com.anton.elementalwands.entity.firstwizard.FirstWizardEntity;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.Perspective;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Arm;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/**
 * This client's view of the sky over the End's island ({@link EndSky}) and, for a watcher, the First Wizard's intro:
 * flies the camera along the scene's baked track ({@link EndIntroTrack}) on the server's clock, letterboxes the screen
 * and hides the HUD, shows the name, and lets the player hold Sneak to skip. The pool, the dragon and the pour ask here
 * for the scene's time; so does the copy's forming look. The server holds the player still; this only keeps inputs quiet.
 */
public final class FirstWizardIntroClient {
    private static final int SKIP_HOLD = 16, HAND_BACK = 8;
    private static final double BARS = .11;
    /** Ticks for the pool to spread back over the sky when it returns (after a wipe). */
    private static final double SPREAD = 60;

    private static final FirstWizardIntroClock CLOCK = new FirstWizardIntroClock();
    // Each cut opens with a sustained bed. Allow the first portal chunks to load before it plays.
    private static final IntroSoundPlayer SOUNDS = new IntroSoundPlayer(30);
    private static int pool = EndSky.GONE, copy = -1, hold, skipAge;
    private static long start;
    private static int arrivalCover;
    private static boolean full, watching, skipped, voteSent, known, nearCamera;
    private static ClientWorld world;
    /** How much of the waiting pool shows, 0 to 1: it spreads back after a wipe, and is there at once on arrival. */
    private static double spread, lastSpread;

    private FirstWizardIntroClient() {}

    public static void init() {
        ClientPlayNetworking.registerGlobalReceiver(EndSky.SkyPayload.ID, (payload, context) -> {
            var client = context.client();
            boolean arriving = !known || world != client.world;
            boolean scene = payload.pool() == EndSky.SCENE;
            if (arriving || !scene || pool != EndSky.SCENE || start != payload.start() || full != payload.full()) CLOCK.reset();
            if (scene && payload.watching()) {
                if (!watching || arriving || start != payload.start() || full != payload.full()) {
                    skipped = voteSent = false;
                    hold = skipAge = 0;
                    // Pick the camera once. A change to the view slider must not cut across a pan.
                    nearCamera = client.options.getClampedViewDistance() < 5;
                    SOUNDS.begin(client, IntroScores.end(EndIntroTrack.get().scene(payload.full())));
                }
            } else if (watching) SOUNDS.fade();
            // The vanilla loading screen can clear before the boss and the first shot arrive.
            // Bridge that gap only for an admitted fighter. Visitors can stand on the same block.
            arrivalCover = arriving && payload.pool() == EndSky.WAITING && payload.watching() ? 16 : 0;
            if (payload.pool() == EndSky.WAITING && arriving) spread = lastSpread = 1;
            if (payload.pool() == EndSky.WAITING && pool == EndSky.SCENE) spread = lastSpread = 0;
            pool = payload.pool();
            start = payload.start();
            full = payload.full();
            copy = payload.copy();
            watching = scene && payload.watching();
            world = client.world;
            known = true;
        });
        ClientTickEvents.END_WORLD_TICK.register(level -> {
            if (level != world || pool != EndSky.SCENE || !level.getTickManager().shouldTick()) return;
            CLOCK.advance(level.getTime() - start);
            // Packet corrections must never cross the black frame of a skip twice.
            if (watching && skipped) skipAge++;
        });
        ClientTickEvents.START_CLIENT_TICK.register(FirstWizardIntroClient::tick);
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> forget(client));
        FirstWizardIntroDragon.init();
        // Retain the player's silhouette in the arrival shots. During the return the camera can
        // pass through the watcher, especially in rear F5. Don't draw a head around the lens.
        WorldRenderEvents.END_EXTRACTION.register(context -> {
            if (world != context.world() || !frozen()) return;
            boolean staging = cinematic();
            float delta = context.tickCounter().getTickProgress(false);
            var sky = context.worldState().skyRenderState;
            // The canopy supplies its own highlights. Let the ordinary End glow back in
            // as we return the view, without a second, randomly placed sun behind the title.
            if (staging) sky.endFlashIntensity *= (float) handBack(delta);
            var player = MinecraftClient.getInstance().player;
            if (player == null) return;
            var camera = context.camera().getPos();
            var states = context.worldState().entityRenderStates;
            boolean returning = staging && (returnProgress(delta) > 0 || skipCut(delta));
            // Portal arrivals can occupy the exact same spot. Keep the local silhouette in
            // that case, including after a local skip while both are still held on that mark.
            // Other party members at their own positions stay visible.
            states.removeIf(state -> state instanceof PlayerEntityRenderState avatar
                    && world.getEntityById(avatar.id) instanceof PlayerEntity watcher
                    && (watcher != player && watcher.squaredDistanceTo(player) < .85 * .85
                        || returning && camera.squaredDistanceTo(watcher.getEyePos()) < 1));
            if (!staging || returning) return;
            // Only pose the foreground watcher, never an onlooker or the player-shaped copy.
            for (var state : states) {
                if (!(state instanceof PlayerEntityRenderState avatar) || avatar.id != player.getId()) continue;
                Vec3d turn = scene().point("watcher", sceneTime(delta));
                avatar.bodyYaw = 180 + (float) turn.x;
                avatar.relativeHeadYaw = (float) turn.y;
                avatar.pitch = (float) turn.z;
            }
        });
    }

    private static void forget(MinecraftClient client) {
        SOUNDS.stop(client);
        CLOCK.reset();
        arrivalCover = 0;
        pool = EndSky.GONE; watching = false; known = false; world = null; copy = -1;
    }

    /** What the server last said, if it is still about this client's world (the End). */
    private static boolean current() {
        var client = MinecraftClient.getInstance();
        return known && client.world != null && client.world == world && client.world.getRegistryKey() == EndArena.WORLD;
    }

    private static void tick(MinecraftClient client) {
        if (known && client.world != world) forget(client);
        if (arrivalCover > 0) arrivalCover--;
        lastSpread = spread;
        if (current() && pool == EndSky.WAITING) spread = Math.min(1, spread + 1 / SPREAD);
        else spread = lastSpread = 0;
        if (!frozen() || client.isPaused()) return;
        if (client.player == null || time(0) > scene().length() + 60) { SOUNDS.stop(client); watching = false; return; }
        // Clicks during the scene would swing or cast at nothing once it hands back.
        while (client.options.attackKey.wasPressed()) {}
        while (client.options.useKey.wasPressed()) {}
        client.options.attackKey.setPressed(false);
        client.options.useKey.setPressed(false);
        if (skipped) {
            // The last vote can end the scene on the next server tick. Finish the cut first.
            if (!voteSent && skipAge >= HAND_BACK) {
                voteSent = true;
                ClientPlayNetworking.send(EndSky.SkipPayload.INSTANCE);
            }
            return;
        }
        if (time(0) < 0) return;
        SOUNDS.tick(client, time(0));
        hold = client.options.sneakKey.isPressed() ? hold + 1 : Math.max(0, hold - 2);
        if (hold >= SKIP_HOLD && time(0) < scene().length() - HAND_BACK) {
            skipped = true;
            SOUNDS.fade();
        }
    }

    // ------------------------------------------------------------------ what the sky's drawers ask

    /** The scene playing over the island on this client, or null. */
    public static EndIntroTrack.Scene scene() { return current() && pool == EndSky.SCENE ? EndIntroTrack.get().scene(full) : null; }

    /** The scene's tick, clamped to its length, or -1 when none plays here. */
    public static double sceneTime(float tickDelta) {
        EndIntroTrack.Scene scene = scene();
        if (scene == null) return -1;
        return MathHelper.clamp(time(tickDelta), 0, scene.length());
    }

    /** Smooth the small motions of the sky on the same clock as the camera and the dragon. */
    public static double skyTime(float tickDelta) {
        return (start + time(tickDelta)) / 20.0;
    }

    /** The waiting pool's share of the sky, 0 to 1, or 0 when it is not there. */
    public static double waitingPool(float tickDelta) {
        if (!current() || pool != EndSky.WAITING) return 0;
        return MathHelper.lerp(tickDelta, lastSpread, spread);
    }

    /** The copy the scene forms, by entity id, or -1. */
    public static int sceneCopy() { return scene() == null ? -1 : copy; }

    /** How far the scene has formed this copy, or -1 when no scene forms it here. */
    public static double formed(int entityId, float tickDelta) {
        double t = sceneTime(tickDelta);
        return t < 0 || entityId != copy ? -1 : scene().value("formed", t);
    }

    /** How far it has raised its head, 0 (bowed) to 1, or -1 when no scene forms it here. */
    public static double raised(int entityId, float tickDelta) {
        double t = sceneTime(tickDelta);
        return t < 0 || entityId != copy ? -1 : scene().value("raise", t);
    }

    private static double time(float tickDelta) {
        return world == null ? -1 : CLOCK.at(world.getTime() - start, tickDelta);
    }

    private static double smooth(double s) {
        s = MathHelper.clamp(s, 0, 1);
        return s * s * (3 - 2 * s);
    }

    // ------------------------------------------------------------------ the camera

    /** The player is held by the intro: no walking, jumping or sneaking. */
    public static boolean frozen() { return watching && current(); }

    private static int ret() { return scene().beat("return"); }

    /** Even if a skip lands halfway through the return, keep the dolly on its own rails until black. */
    private static double returnProgress(float delta) {
        return smooth((time(delta) - ret()) / (scene().length() - ret()));
    }

    /** 0 while the scene owns the camera, rising to 1 as it hands the view back. */
    private static double handBack(float tickDelta) {
        if (!frozen()) return 1;
        double normal = returnProgress(tickDelta);
        return skipped ? Math.max(normal, smooth((skipAge + tickDelta) / HAND_BACK)) : normal;
    }

    private static boolean coveringArrival() {
        if (arrivalCover <= 0 || !current()) return false;
        var player = MinecraftClient.getInstance().player;
        return player != null && !player.isCreative() && !player.isSpectator()
                && player.getEntityPos().squaredDistanceTo(EndArena.arrival()) < 1;
    }

    /** Hide the HUD from the portal cut until the camera returns. Only the server can hold a player. */
    public static boolean cinematic() { return coveringArrival() || frozen() && handBack(0) < 1; }

    /** Where the camera looks this frame, or null when the player's own view applies. */
    public static BossIntroCamera.Pose pose(float tickDelta, Camera vanilla) {
        if (!frozen() || MinecraftClient.getInstance().player == null) return null;
        double back = returnProgress(tickDelta);
        if (back >= 1 || skipCut(tickDelta)) return null;
        EndIntroTrack.Scene scene = scene();
        double t = MathHelper.clamp(time(tickDelta), 0, ret());
        Vec3d eye = scene.eye(t, nearCamera);
        float yaw = scene.yaw(t, nearCamera), roll = scene.roll(t);
        if (t >= scene.beat("grip") && t < scene.beat("raise")
                && world.getEntityById(copy) instanceof FirstWizardEntity actor && actor.getMainArm() == Arm.LEFT) {
            eye = new Vec3d(-eye.x, eye.y, eye.z);
            yaw = -yaw;
            roll = -roll;
        }
        var shot = new BossIntroCamera.Pose(place(eye), yaw, scene.pitch(t, nearCamera), roll);
        if (back <= 0) return shot;
        Vec3d centre = place(EndIntroTrack.get().form());
        var client = MinecraftClient.getInstance();
        Perspective perspective = client.options.getPerspective();
        if (perspective == Perspective.THIRD_PERSON_FRONT
                && client.player.getEntityPos().squaredDistanceTo(EndArena.arrival()) < 9) {
            // Pull out to one side to see both faces in profile on the way to front F5.
            // A straight half-turn leaves an empty horizon between them for a full second.
            double side = Math.sin(Math.PI * back);
            return new BossIntroCamera.Pose(shot.pos().lerp(vanilla.getPos(), back).add(-15 * side, 0, 0),
                    MathHelper.lerpAngleDegrees((float) (back + .06 * Math.sin(2 * Math.PI * back)),
                            shot.yaw(), vanilla.getYaw()) - (float) (9 * side),
                    MathHelper.lerp((float) back, shot.pitch(), vanilla.getPitch()));
        }
        if (perspective != Perspective.THIRD_PERSON_BACK) {
            return FirstWizardChangeClient.glideHome(centre, shot, vanilla, tickDelta, back);
        }
        // Reach the rear camera early enough to clear even a helmet and Elytra.
        // Travel high past the watcher's shoulder, holding the copy in view, then settle.
        double travel = 1 - (1 - back) * (1 - back);
        var glide = FirstWizardChangeClient.glideHome(centre, shot, vanilla, tickDelta, travel);
        double arch = smooth((back - .22) / .39) * (1 - smooth((back - .76) / .24));
        Vec3d high = glide.pos().add(-1.35 * arch, 2.85 * arch, 0);
        double distance = glide.pos().subtract(centre).horizontalLength();
        float pitch = glide.pitch() + (float) Math.toDegrees(Math.atan2(2.85 * arch, distance));
        float heading = glide.yaw() + (float) Math.toDegrees(Math.atan2(1.35 * arch, distance));
        return new BossIntroCamera.Pose(high, heading, pitch);
    }

    // A skip can be sixty blocks above or behind the viewer, even on a hard edit.
    // Dip through black instead of racing the camera through the actors and the island.
    private static boolean skipCut(float delta) {
        return skipped && skipAge + delta >= HAND_BACK * .5;
    }

    /** The End's pink light on the terrain and actors. Only called inside the game's flash opt-in. */
    public static float light(float natural, float delta) {
        if (!frozen() || !cinematic()) return natural;
        return MathHelper.lerp((float) handBack(delta), scene().value("light", sceneTime(delta)), natural);
    }

    public static float fov(float fov, float tickDelta) {
        if (!frozen() || skipCut(tickDelta)) return fov;
        float shot = scene().fov(MathHelper.clamp(time(tickDelta), 0, ret()), nearCamera);
        float back = (float) returnProgress(tickDelta);
        float lens = MathHelper.lerp(back, shot, fov);
        if (back > 0 && MinecraftClient.getInstance().options.getPerspective() == Perspective.THIRD_PERSON_FRONT) {
            // Room for both silhouettes at the midpoint even on a narrow window or with low FOV.
            lens += Math.max(0, 66 - (shot + fov) * .5f) * smooth(1 - Math.abs(2 * back - 1));
        }
        return lens;
    }

    /** Letterbox, the fade in from black, the name and the skip prompt; drawn in place of the HUD while the scene owns the view. */
    public static void drawCinematic(DrawContext context, RenderTickCounter counter) {
        var client = MinecraftClient.getInstance();
        EndIntroTrack.Scene scene = scene();
        if (scene == null) {
            if (coveringArrival()) context.fill(0, 0, context.getScaledWindowWidth(), context.getScaledWindowHeight(), 0xFF000000);
            return;
        }
        float delta = counter.getTickProgress(false);
        double t = MathHelper.clamp(time(delta), 0, scene.length()), back = handBack(delta);
        int w = context.getScaledWindowWidth(), h = context.getScaledWindowHeight();
        int bar = (int) Math.round(h * BARS * (1 - back));
        double dark = scene.value("black", t) * (1 - back);
        if (skipped) {
            double cut = (skipAge + delta) / HAND_BACK;
            dark = Math.max(dark, smooth((.5 - Math.abs(cut - .5)) * 3.2));
        }
        double title = scene.value("title", t) * (1 - back);
        if (title > .02) GreedTitle.draw(context, client.textRenderer, t - scene.beat("title"), title);
        if (dark > 0) {
            if (skipped) context.fill(0, 0, w, h, alpha(dark));
            else GreedTitle.open(context, t, 1 - dark, scene.full());
        }
        // Keep the opening glint inside the shot as it travels past the frame.
        context.fill(0, 0, w, bar, 0xFF000000);
        context.fill(0, h - bar, w, h, 0xFF000000);
        if (!skipped && (hold > 0 || t > 30 && t < 190) && back <= 0) {
            Text hint = Text.translatable("guardian.elementalwands.intro_skip", client.options.sneakKey.getBoundKeyLocalizedText());
            int x = Math.max(4, w - client.textRenderer.getWidth(hint) - 10);
            int y = h - Math.max(14, (bar + client.textRenderer.fontHeight) / 2);
            // Shown for a few seconds, then out of the picture; it comes back while Sneak is held.
            double shown = hold > 0 ? .8 : smooth((t - 30) / 20) * (1 - smooth((t - 150) / 40)) * .6;
            if (shown < .02) return;
            context.drawText(client.textRenderer, hint, x, y, alpha(shown) | 0xE7DFEF, true);
            if (hold > 0) context.fill(x, y + 10, x + client.textRenderer.getWidth(hint) * Math.min(hold, SKIP_HOLD) / SKIP_HOLD, y + 11, alpha(shown) | 0xAB87CB);
        }
    }

    /** After skipping alone, the player gets their view back while the others still watch. */
    public static void drawWaiting(DrawContext context) {
        // Give a solo server time to confirm the vote before implying there are other watchers.
        if (!frozen() || !voteSent || skipAge < HAND_BACK + 4) return;
        GreedTitle.waiting(context, MinecraftClient.getInstance().textRenderer);
    }

    /** For fixtures: this client watches the scene, and whether it has skipped. */
    public static boolean watching() { return frozen(); }
    public static boolean skipped() { return skipped; }

    private static int alpha(double a) { return (int) Math.round(MathHelper.clamp(a, 0, 1) * 255) << 24; }

    /** A track point in the world (a convenience for the drawers). */
    public static Vec3d place(Vec3d rel) { return EndIntroTrack.world(rel); }
}
