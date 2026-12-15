package com.anton.elementalwands.client.renderer;

import com.anton.elementalwands.client.renderer.SpellCuboid.Shale;
import com.anton.elementalwands.shard.StoneGlints;
import com.anton.elementalwands.shard.StoneGlints.Burst;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;

/** Fractured pauldrons for Juggernaut, with matching chips thrown by Stone impacts. */
public final class StoneShardEffects {
    private record Front(Burst burst, int start) {}
    private record View(Vec3d at, float angle, float age, Burst burst) {}
    private static final RenderStateDataKey<List<View>> DRAW = RenderStateDataKey.create(() -> "Stone shard fronts");
    private static final ArrayDeque<Front> FRONTS = new ArrayDeque<>();
    private static final int LIFE = 12;
    private static ClientWorld scene;
    private static int clock;

    // All slabs are baked once. Dark slate and a narrow gold seam make the flare legible on bright terrain.
    private static final Shale FOOT = new Shale(0, -.02, .02, .72, .43, .63, -.19, .32, .18, .36, 0xFFB5B2CB, ShardInlay.SLATE);
    private static final Shale PLATE = new Shale(0, .24, 0, .69, .39, .57, .04, .32, -.13, .35, 0xFFFFF2DB, ShardInlay.SLATE);
    private static final Shale SEAM = new Shale(0, .13, 0, .73, .092, .60, .04, .32, -.12, .35, 0xFFFFBA48, ShardInlay.SLATE);

    public static void init() {
        ClientPlayNetworking.registerGlobalReceiver(Burst.ID, (burst, ctx) -> {
            sync(ctx.client().world);
            if (FRONTS.size() == 16) FRONTS.removeFirst();
            FRONTS.addLast(new Front(burst, clock));
        });
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            sync(client.world);
            if (client.isPaused()) return;
            clock++;
            while (!FRONTS.isEmpty() && clock - FRONTS.getFirst().start >= LIFE) FRONTS.removeFirst();
        });
        WorldRenderEvents.END_EXTRACTION.register(context -> {
            var state = context.worldState();
            state.setData(DRAW, null);
            if (context.world() != scene) return;
            var eye = context.camera().getPos();
            var client = MinecraftClient.getInstance();
            float delta = context.tickCounter().getTickProgress(false);
            List<View> visible = null;
            for (var front : FRONTS) {
                Vec3d at = front.burst.origin().subtract(eye);
                if (at.lengthSquared() > 48 * 48) continue;
                if (visible == null) visible = new ArrayList<>();
                Vec3d dir = front.burst.direction();
                visible.add(new View(at, (float)Math.atan2(dir.x, dir.z), clock - front.start + delta, front.burst));
            }
            for (var player : context.world().getPlayers()) {
                if (!StoneGlints.charging(player) || !player.isAlive() || player.isInvisible() || player.isSpectator()
                        || (player == client.getCameraEntity() && client.options.getPerspective().isFirstPerson())) continue;
                Vec3d at = player.getLerpedPos(delta).subtract(eye);
                if (at.lengthSquared() > 48 * 48) continue;
                if (visible == null) visible = new ArrayList<>();
                visible.add(new View(at, -(float)Math.toRadians(player.getYaw(delta)), player.age + delta, null));
            }
            state.setData(DRAW, visible);
        });
        WorldRenderEvents.BEFORE_TRANSLUCENT.register(context -> {
            var views = context.worldState().getData(DRAW);
            if (views == null) return;
            var matrices = context.matrices();
            var out = context.consumers().getBuffer(ShardInlay.LAYER);
            for (var view : views) {
                matrices.push();
                matrices.translate(view.at.x, view.at.y, view.at.z);
                matrices.multiply(RotationAxis.POSITIVE_Y.rotation(view.angle));
                if (view.burst == null) shoulders(matrices, out, view.age);
                else spray(matrices, out, view.burst, view.age / LIFE);
                matrices.pop();
            }
        });
    }

    private static void sync(ClientWorld world) {
        if (scene == world) return;
        scene = world;
        FRONTS.clear();
        clock = 0;
    }

    private static void shoulders(MatrixStack matrices, VertexConsumer out, float age) {
        for (int side = -1; side <= 1; side += 2) {
            double lift = .045 * Math.sin(age * .55 + side);
            matrices.push();
            matrices.translate(side * .53, 1.02 + lift, .11);
            matrices.multiply(RotationAxis.POSITIVE_X.rotation(-.91f));
            matrices.multiply(RotationAxis.POSITIVE_Z.rotation(-.50f * side));
            fragment(matrices, out, .73f);
            matrices.pop();
            // Trailing slivers break away behind the moving pauldrons.
            for (int j = 0; j < 3; ++j) {
                double t = ((age * .13 + j / 3.) % 1);
                matrices.push();
                matrices.translate(side * (.62 + .26 * t), .99 + lift - t * .48, -.24 - 1.38 * t);
                matrices.multiply(RotationAxis.POSITIVE_X.rotation(-1.17f));
                fragment(matrices, out, (float)(.30 * (1 - t)));
                matrices.pop();
            }
        }
    }

    private static void spray(MatrixStack matrices, VertexConsumer out, Burst burst, float t) {
        if (t >= 1) return;
        boolean ring = burst.direction().lengthSquared() < .001;
        int count = ring ? 18 : burst.cone() ? 11 : 17;
        // Damage arrives on the impact tick. Mark its outer edge at once, then let
        // the heavy pieces catch up while the little tips sink back into the ground.
        if (t < .6f) {
            float tip = .27f * Math.min(1, (.6f - t) * 3.6f);
            for (int i = 0; i < count; ++i) {
                float lane = 2f * i / (count - 1) - 1;
                matrices.push();
                if (ring) matrices.multiply(RotationAxis.POSITIVE_Y.rotation((float)(i * 2 * Math.PI / count)));
                matrices.translate(ring ? 0 : lane * burst.halfWidth(), .05, burst.depth());
                matrices.scale(tip, tip * 1.36f, tip);
                ShardInlay.drawCrystal(matrices.peek(), out, 0, 0, 0);
                matrices.pop();
            }
        }
        float u = Math.min(1, t * 1.45f);
        float progress = 1 - (1 - u) * (1 - u);
        float fall = Math.min(1, (1 - t) * 2.7f);
        for (int i = 0; i < count; i++) {
            float lane = 2f * i / (count - 1) - 1;
            float distance = burst.depth() * progress;
            float scatter = ((i * 7) % 11) * .09f;
            float hop = (float)Math.sin(t * Math.PI) * (.36f + scatter * .61f);
            float width = burst.halfWidth() * (burst.cone() ? .28f + .72f * progress : 1);
            matrices.push();
            if (ring) matrices.multiply(RotationAxis.POSITIVE_Y.rotation((float)(i * 2 * Math.PI / count)));
            matrices.translate(ring ? 0 : lane * width, hop + .09, distance * (i % 3 == 0 ? 1 : .70 + scatter * .26));
            matrices.multiply(RotationAxis.POSITIVE_X.rotation(-.25f + .66f * progress + scatter));
            matrices.multiply(RotationAxis.POSITIVE_Z.rotation(.47f * lane + t * (i % 2 == 0 ? 1.36f : -1.36f)));
            fragment(matrices, out, (.28f + .21f * scatter) * fall);
            matrices.pop();
        }
    }

    private static void fragment(MatrixStack matrices, VertexConsumer out, float size) {
        if (size < .01f) return;
        matrices.scale(size, size * 1.12f, size);
        var m = matrices.peek();
        int light = LightmapTextureManager.MAX_LIGHT_COORDINATE;
        FOOT.draw(m, out, light, 0, 0, 0);
        SEAM.draw(m, out, light, 0, 0, 0);
        PLATE.draw(m, out, light, 0, 0, 0);
        ShardInlay.drawCrystal(m, out, 0, .33f, .06f);
    }

    private StoneShardEffects() {}
}
