package com.anton.elementalwands.client.renderer;

import com.anton.elementalwands.client.screen.TrailNote;
import com.anton.elementalwands.client.wand.WandSocket;
import com.anton.elementalwands.network.WandBearing;
import com.anton.elementalwands.util.SpellCastVisuals;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.client.sound.SoundInstance;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemDisplayContext;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

/** Each spark remembers the wand position it left. Moving the hand cannot drag sparks already in flight. */
public final class WandBearingVisual {
    private record Pulse(ClientWorld world, Vec3d origin, long start, Vec3d forward,
                         double archScale, Vec3d[] launches, boolean crossing) {}
    private record Tip(Vec3d pos, long tick, boolean firstPerson) {}
    private static final RenderStateDataKey<BearingMesh> MESH = RenderStateDataKey.create(() -> "Wand trail");
    private static Pulse pulse;
    private static Tip tip;
    /** A reading that arrived behind an open screen. It plays once the player can see the wand. */
    private static WandBearing held;
    /** The first reading waits this long for the wand to clear its throat: two wooden ticks, then the arch. */
    private static final int FIRST_DELAY = 14, SECOND_TICK = 6;

    private WandBearingVisual() {}

    public static void init() {
        ClientPlayNetworking.registerGlobalReceiver(WandBearing.ID, (reading, context) -> {
            if (!Float.isFinite(reading.angle())) return;
            held = context.client().currentScreen != null ? reading : null;
            if (held == null) begin(context.client(), reading, reading.origin());
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> { clear(); held = null; });
        TrailNote.init();
        WorldRenderEvents.END_EXTRACTION.register(context -> {
            var client = MinecraftClient.getInstance();
            if (held != null && client.currentScreen == null) {
                var reading = held;
                held = null;
                // The server measured the wand before the screen closed. Start from where it is now.
                if (client.player != null) begin(client, reading, SpellCastVisuals.wandTip(client.player));
            }
            BearingMesh mesh = active(context.world())
                    ? extract(context.camera(), context.tickCounter().getTickProgress(false)) : BearingMesh.EMPTY;
            context.worldState().setData(MESH, mesh);
        });
        WorldRenderEvents.BEFORE_TRANSLUCENT.register(context -> context.worldState()
                .getDataOrDefault(MESH, BearingMesh.EMPTY).draw(context.matrices().peek(), context.consumers()));
    }

    /** Keep the arch readable under a low roof. Four upward probes are enough for a twelve-block reading. */
    private static double archScale(ClientWorld world, PlayerEntity player, Vec3d start, Vec3d forward) {
        double scale = 1;
        for (int i = 1; i <= 4; i++) {
            double t = i / 5.0;
            double rise = WandBearing.rise(t);
            Vec3d base = start.add(forward.multiply(WandBearing.REACH * t));
            var hit = world.raycast(new RaycastContext(base, base.add(0, rise + .3, 0),
                    RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, player));
            if (hit.getType() == HitResult.Type.BLOCK && !hit.isInsideBlock()) {
                scale = Math.min(scale, Math.clamp((hit.getPos().y - base.y - .3) / rise, 0, 1));
            }
        }
        return scale;
    }

    private static void begin(MinecraftClient client, WandBearing reading, Vec3d origin) {
        var world = client.world;
        var player = client.player;
        if (world == null || player == null || !world.getRegistryKey().getValue().equals(reading.dimension())) return;
        Vec3d forward = new Vec3d(Math.cos(reading.angle()), 0, Math.sin(reading.angle()));
        long start = world.getTime();
        if (reading.first()) {
            // Nobody asked, so the wand gets the player's attention before it points, and leaves a note on what it meant.
            start += FIRST_DELAY;
            var sounds = client.getSoundManager();
            sounds.play(knock(player, 1.6f));
            sounds.play(knock(player, 1.35f), SECOND_TICK);
            TrailNote.show();
        } else {
            // Every later reading follows Show directions, even one that overtakes a first reading held behind the map.
            TrailNote.done();
        }
        pulse = new Pulse(world, origin, start, forward,
                archScale(world, player, origin, forward), new Vec3d[WandBearing.SPARK_COUNT], reading.crossing());
        tip = null;
    }

    private static SoundInstance knock(PlayerEntity player, float pitch) {
        return new PositionedSoundInstance(SoundEvents.BLOCK_WOODEN_BUTTON_CLICK_ON, SoundCategory.PLAYERS, .45f, pitch,
                SoundInstance.createRandom(), player.getX(), player.getEyeY(), player.getZ());
    }

    private static void clear() {
        pulse = null;
        tip = null;
    }

    private static boolean active(ClientWorld world) {
        if (pulse != null) {
            long age = world.getTime() - pulse.start;
            // A time correction from the server can step the clock back a few ticks just after a reading starts.
            if (pulse.world != world || age < -100 || age >= WandBearing.DURATION_TICKS) clear();
        }
        return pulse != null;
    }

    /** Only the locally held casting wand supplies a socket, after its own pose has been applied. */
    public static void sampleTip(ItemDisplayContext display, MatrixStack matrices) {
        if (pulse == null || pulse.launches[WandBearing.SPARK_COUNT - 1] != null || pulse.world.getTime() < pulse.start) return;
        var client = MinecraftClient.getInstance();
        if (client.currentScreen == null && client.world == pulse.world) {
            tip = new Tip(WandSocket.locate(display, matrices).position(), pulse.world.getTime(), display.isFirstPerson());
            if (pulse.launches[0] == null && client.player != null) {
                pulse.launches[0] = SpellCastVisuals.clearOfCover(client.player, client.player.getEyePos(), tip.pos);
            }
        }
    }

    private static BearingMesh extract(Camera camera, float tickProgress) {
        long now = pulse.world.getTime();
        if (now < pulse.start) return BearingMesh.EMPTY;
        double age = now - pulse.start + tickProgress;
        // The held-item pass can follow extraction, especially as the map closes.
        // Give the rendered socket the first birth before falling back to a hand estimate.
        if (pulse.launches[0] == null && age < 4) return BearingMesh.EMPTY;
        int newest = Math.min((int)(age / WandBearing.EMIT_EVERY_TICKS), WandBearing.SPARK_COUNT - 1);
        if (pulse.launches[newest] == null) {
            var player = MinecraftClient.getInstance().player;
            Vec3d launch = pulse.origin;
            if (player != null) {
                launch = tip != null && now - tip.tick <= 2 && tip.firstPerson == !camera.isThirdPerson()
                        ? SpellCastVisuals.clearOfCover(player, player.getEyePos(), tip.pos)
                        : SpellCastVisuals.wandTip(player);
            }
            for (int i = newest; i >= 0 && pulse.launches[i] == null; i--) pulse.launches[i] = launch;
        }
        return BearingMesh.capture(pulse.launches, newest, pulse.forward, pulse.archScale, age, camera, pulse.crossing);
    }
}
