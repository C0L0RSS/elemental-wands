package com.anton.elementalwands.client;

import com.anton.elementalwands.end.EndIntroTrack;
import com.anton.elementalwands.entity.firstwizard.FirstWizardChangeScene;
import com.anton.elementalwands.entity.firstwizard.FirstWizardChangeTrack;
import com.anton.elementalwands.entity.firstwizard.spell.PhaseChange;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientWorldEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.Perspective;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/**
 * Plays the First Wizard's change to phase two on this client, for a watcher ({@link FirstWizardChangeScene}): flies the
 * camera along the baked track ({@link FirstWizardChangeTrack}) in the copy's frame on the change's clock, letterboxes
 * the screen and hides the HUD, and lets the player hold Sneak to skip, as the First Wizard's intro does. The server
 * holds the player still and says when it ends; this only keeps inputs quiet. The body itself is drawn from the copy's
 * synced clock by FirstWizardRenderer, for everyone.
 */
public final class FirstWizardChangeClient {
    private static final int SKIP_HOLD = 16, HAND_BACK = 8;
    private static final double BARS = .11;

    private static Vec3d centre;
    private static float frame;
    private static long start, skippedAt;
    private static int hold;
    private static boolean active, skipped, voteSent;
    private static ClientWorld world;

    private FirstWizardChangeClient() {}

    public static void init() {
        ClientPlayNetworking.registerGlobalReceiver(FirstWizardChangeScene.ChangePayload.ID, (payload, context) -> {
            if (!payload.active()) { reset(); return; }
            if (!active || start != payload.start() || world != context.client().world) reset();
            centre = payload.centre();
            frame = payload.yaw();
            start = payload.start();
            world = context.client().world;
            active = true;
        });
        ClientTickEvents.START_CLIENT_TICK.register(FirstWizardChangeClient::tick);
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> reset());
        ClientWorldEvents.AFTER_CLIENT_WORLD_CHANGE.register((client, next) -> {
            if (world != next) reset();
        });
        // Watchers stay wherever the hit caught them, sometimes directly between the camera and the wound.
        // Only omit their models from this shot. The copy has its own top-level render state.
        WorldRenderEvents.END_EXTRACTION.register(context -> {
            if (context.world() != world || !cinematic()) return;
            var client = MinecraftClient.getInstance();
            var player = client.player;
            boolean reveal = player != null && !client.options.getPerspective().isFirstPerson()
                    && handBack(context.tickCounter().getTickProgress(false)) > .23
                    && context.camera().getPos().squaredDistanceTo(player.getEyePos()) > 1.0;
            context.worldState().entityRenderStates.removeIf(state -> state instanceof PlayerEntityRenderState avatar
                    && world.getEntityById(avatar.id) instanceof PlayerEntity watcher && (!reveal || watcher != player));
        });
    }

    private static void reset() {
        active = skipped = voteSent = false;
        hold = 0;
        world = null;
        centre = null;
    }

    private static EndIntroTrack.Scene scene() { return FirstWizardChangeTrack.get().scene(); }

    private static void tick(MinecraftClient client) {
        if (!active) return;
        if (client.world == null || client.world != world || client.player == null || time(0) > PhaseChange.CINEMATIC + 60) { reset(); return; }
        // Clicks during the scene would swing or cast at nothing once it hands back.
        while (client.options.attackKey.wasPressed()) {}
        while (client.options.useKey.wasPressed()) {}
        client.options.attackKey.setPressed(false);
        client.options.useKey.setPressed(false);
        if (skipped) {
            // An immediate unanimous vote cuts the shot short, especially in solo play. Finish this
            // watcher's camera move first. The server still owns the clock, the vote and the release.
            if (!voteSent && world.getTime() - skippedAt >= HAND_BACK) {
                voteSent = true;
                ClientPlayNetworking.send(FirstWizardChangeScene.SkipPayload.INSTANCE);
            }
            return;
        }
        if (time(0) < 0) return;
        hold = client.options.sneakKey.isPressed() ? hold + 1 : Math.max(0, hold - 2);
        if (hold >= SKIP_HOLD) {
            skipped = true;
            skippedAt = client.world.getTime();
        }
    }

    private static double time(float tickDelta) {
        var w = MinecraftClient.getInstance().world;
        return w == null ? -1 : w.getTime() - start + tickDelta;
    }

    private static double smooth(double s) {
        s = MathHelper.clamp(s, 0, 1);
        return s * s * (3 - 2 * s);
    }

    /** The player is held by the change: no walking, jumping or sneaking. */
    public static boolean frozen() { return active; }

    /** 0 while the scene owns the camera, rising to 1 as it hands the view back. */
    private static double handBack(float tickDelta) {
        if (!active) return 1;
        var w = MinecraftClient.getInstance().world;
        double normal = smooth((time(tickDelta) - PhaseChange.RETURN) / (double) (PhaseChange.CINEMATIC - PhaseChange.RETURN));
        return skipped && w != null ? Math.max(normal, smooth((w.getTime() - skippedAt + tickDelta) / HAND_BACK)) : normal;
    }

    /** The scene owns the camera: HUD, hand, bobbing and block outline stay hidden. */
    public static boolean cinematic() { return active && handBack(0) < 1; }

    private static double cameraTime(float delta) {
        return MathHelper.clamp(time(delta), 0, skipped ? Math.min(skippedAt - start, PhaseChange.RETURN) : PhaseChange.RETURN);
    }

    /** Where the camera looks this frame, or null when the player's own view applies. */
    public static BossIntroCamera.Pose pose(float tickDelta, Camera vanilla) {
        var player = MinecraftClient.getInstance().player;
        if (!active || player == null) return null;
        double back = handBack(tickDelta);
        if (back >= 1) return null;
        EndIntroTrack.Scene scene = scene();
        // Start from one fixed shot. A skip can straddle an edit, and even a slow pan can change which
        // way around the copy is shortest for a player standing directly behind it.
        double t = cameraTime(tickDelta);
        BossIntroCamera.Pose shot = new BossIntroCamera.Pose(FirstWizardChangeTrack.place(centre, frame, scene.eye(t)), scene.yaw(t) + frame, scene.pitch(t));
        if (back <= 0) return shot;
        return glideHome(centre, shot, vanilla, tickDelta, back);
    }

    /** Both of GREED's cinematics hand the view to the player's current perspective. */
    static BossIntroCamera.Pose glideHome(Vec3d centre, BossIntroCamera.Pose shot, Camera vanilla, float tickDelta, double back) {
        var player = MinecraftClient.getInstance().player;
        // At the tail of Camera.update vanilla has already applied F5, camera collision and
        // interpolation. Land on that exact view, even for a watcher facing their own avatar.
        var glide = returnView(centre, shot, new BossIntroCamera.Pose(vanilla.getPos(),
                vanilla.getYaw(), vanilla.getPitch()), back);
        if (MinecraftClient.getInstance().options.getPerspective() != Perspective.THIRD_PERSON_FRONT) return glide;
        // The front camera looks away from the fight. Swing around the avatar while turning,
        // so the view finds the player instead of panning across an empty horizon.
        Vec3d pivot = player.getCameraPosVec(tickDelta);
        Vec3d arm = vanilla.getPos().subtract(pivot).rotateY((float) Math.toRadians(vanilla.getYaw() - glide.yaw()));
        Vec3d at = glide.pos().lerp(pivot.add(arm), smooth((back - .16) / .60));
        return new BossIntroCamera.Pose(at, glide.yaw(), glide.pitch());
    }

    /** Orbit to each watcher's side of the arena. A straight line can fly through the torso during a rear approach. */
    public static BossIntroCamera.Pose returnView(Vec3d centre, BossIntroCamera.Pose shot, BossIntroCamera.Pose eyes, double back) {
        if (back <= 0) return shot;
        if (back >= 1) return eyes;
        Vec3d start = shot.pos().subtract(centre), end = eyes.pos().subtract(centre);
        double a = Math.toDegrees(Math.atan2(start.x, -start.z));
        double b = end.horizontalLengthSquared() < 1e-6 ? a : Math.toDegrees(Math.atan2(end.x, -end.z));
        double turn = MathHelper.wrapDegrees(b - a);
        double angle = a + turn * back;
        // Turn clear of the unfurled tips before closing to melee range. A distant watcher gets the
        // opposite movement, a tight turn followed by a pull out towards their side of the arena.
        double from = start.horizontalLength(), to = end.horizontalLength();
        double radius = MathHelper.lerp(back * back, from, to);
        double heading = Math.toRadians(angle);
        Vec3d at = centre.add(radius * Math.sin(heading), MathHelper.lerp(back, start.y, end.y), -radius * Math.cos(heading));
        double look = MathHelper.wrapDegrees(eyes.yaw() - b);
        // For front F5 the view can face almost exactly away from the boss. Spend the whole
        // move on that half turn and keep its direction stable across the -180/180 seam.
        if (Math.abs(look) > 165) look = (turn > 0 ? -180 : 180) + MathHelper.wrapDegrees(look - 180);
        double yaw = angle + MathHelper.wrapDegrees(shot.yaw() - a) * (1 - back)
                + look * (Math.abs(look) > 45 ? back : smooth((back - .72) / .28));
        return new BossIntroCamera.Pose(at, (float) yaw, MathHelper.lerp((float) back, shot.pitch(), eyes.pitch()));
    }

    public static float fov(float fov, float tickDelta) {
        if (!active) return fov;
        EndIntroTrack.Scene scene = scene();
        return (float) MathHelper.lerp(handBack(tickDelta), scene.fov(cameraTime(tickDelta)), fov);
    }

    /** The letterbox and the skip prompt; drawn in place of the HUD while the scene owns the view. */
    public static void drawCinematic(DrawContext context, RenderTickCounter counter) {
        var client = MinecraftClient.getInstance();
        float delta = counter.getTickProgress(false);
        double t = Math.max(0, time(delta)), back = handBack(delta);
        int w = context.getScaledWindowWidth(), h = context.getScaledWindowHeight();
        int bar = (int) Math.round(h * BARS * smooth(t / 8) * (1 - back));
        context.fill(0, 0, w, bar, 0xFF000000);
        context.fill(0, h - bar, w, h, 0xFF000000);
        if (!skipped && t > 20 && back <= 0) {
            Text hint = Text.translatable("guardian.elementalwands.intro_skip", client.options.sneakKey.getBoundKeyLocalizedText());
            int x = w - client.textRenderer.getWidth(hint) - 10, y = h - Math.max(bar, 0) - 16;
            // Shown for a few seconds, then out of the picture; it comes back while Sneak is held.
            double shown = hold > 0 ? .8 : smooth((t - 20) / 16) * (1 - smooth((t - 110) / 30)) * .6;
            context.drawText(client.textRenderer, hint, x, y, alpha(shown) | 0xFFFFFF, true);
            if (hold > 0) context.fill(x, y + 10, x + client.textRenderer.getWidth(hint) * Math.min(hold, SKIP_HOLD) / SKIP_HOLD, y + 11, alpha(shown) | 0x9A4DFF);
        }
    }

    /** After skipping alone, the player gets their view back while the others still watch. */
    public static void drawWaiting(DrawContext context) {
        if (!active || !voteSent || world.getTime() - skippedAt < HAND_BACK + 4) return;
        GreedTitle.waiting(context, MinecraftClient.getInstance().textRenderer);
    }

    /** For fixtures: this client watches the change, and whether it has skipped. */
    public static boolean watching() { return active; }
    public static boolean skipped() { return skipped; }

    private static int alpha(double a) { return (int) Math.round(MathHelper.clamp(a, 0, 1) * 255) << 24; }
}
