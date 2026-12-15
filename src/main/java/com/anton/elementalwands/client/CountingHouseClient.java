package com.anton.elementalwands.client;

import com.anton.elementalwands.counting.CountingHouseContent;
import com.anton.elementalwands.counting.CountingHouseRules;
import com.anton.elementalwands.counting.CountingHouseScene;
import com.anton.elementalwands.counting.CountingKeeper;
import com.anton.elementalwands.registry.ModSounds;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.entity.VillagerEntityRenderer;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.sound.SoundCategory;
import net.minecraft.text.Text;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.World;

/** Local, interruptible view of the server's real block placements. Never moves or freezes a player. */
public final class CountingHouseClient {
    private static final DustParticleEffect GOLD = new DustParticleEffect(0xffca54, 1.15f);
    private static final DustParticleEffect COPPER = new DustParticleEffect(0x59ebca, 1.1f);
    private static CountingHouseClient scene;

    private final CountingHouseScene invite;
    private final ClientWorld world;
    private final Vec3d origin, front, side;
    private final PositionedSoundInstance music;
    private int age;
    private Shot shot;
    private boolean released, counter;

    public static void init() {
        EntityRendererRegistry.register(CountingHouseContent.KEEPER, VillagerEntityRenderer::new);
        ClientPlayNetworking.registerGlobalReceiver(CountingHouseScene.ID, (invite, context) -> {
            var client = context.client();
            if (client.world == null || client.world.getRegistryKey() != World.OVERWORLD || client.player == null
                    || !invite.front().getAxis().isHorizontal() || !invite.scale().isWithinDistance(client.player.getBlockPos(), 17)
                    || BossIntroCamera.frozen() || filming()) return;
            stop(client);
            scene = new CountingHouseClient(client, invite);
        });
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (scene == null) return;
            if (client.isPaused()) scene.shot = null;
            else scene.tick(client);
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> stop(client));
    }

    private CountingHouseClient(MinecraftClient client, CountingHouseScene invite) {
        this.invite = invite;
        world = client.world;
        origin = Vec3d.ofBottomCenter(invite.scale());
        front = Vec3d.of(invite.front().getVector());
        side = new Vec3d(front.z, 0, -front.x);
        if (invite.inside() && canWatch(client)) shot = chooseShot(client);
        // Viewers hear the score from their seats, even while the lens travels beyond sound range.
        music = invite.inside() ? PositionedSoundInstance.music(ModSounds.WORLD_COUNTING_HOUSE_RESTORE, .68f)
                : new PositionedSoundInstance(ModSounds.WORLD_COUNTING_HOUSE_RESTORE, SoundCategory.MUSIC,
                        .65f, 1f, world.random, invite.scale());
        client.getSoundManager().play(music);
    }

    private static void stop(MinecraftClient client) {
        if (scene != null) client.getSoundManager().stop(scene.music);
        scene = null;
    }

    private boolean canWatch(MinecraftClient client) {
        var player = client.player;
        if (client.getCameraEntity() != player || client.currentScreen != null || player.isSpectator()
                || player.isSleeping() || player.hasVehicle() || player.hurtTime > 0 || BossIntroCamera.frozen()) return false;
        var delta = player.getBlockPos().subtract(invite.scale());
        return CountingHouseRules.inside(delta.getX(), delta.getY(), delta.getZ());
    }

    private void tick(MinecraftClient client) {
        var player = client.player;
        if (world != client.world || player == null || !player.isAlive() || player.hurtTime > 0
                || BossIntroCamera.frozen() || !world.isChunkLoaded(invite.scale())
                || !world.getBlockState(invite.scale()).isOf(CountingHouseContent.SCALE)
                || !invite.scale().isWithinDistance(player.getBlockPos(), 24) || ++age >= CountingHouseRules.SCENE_TICKS) {
            stop(client);
            return;
        }
        if (shot != null) {
            if (age == CountingHouseRules.COUNTER_TICK) {
                // Never cut into a stalled reconstruction or through a player's new partition.
                counter = !world.getEntitiesByClass(CountingKeeper.class, new Box(invite.scale()).expand(5),
                        CountingKeeper::isAlive).isEmpty() && clearCounter(client, counterEye(age));
            }
            var keys = client.options;
            // Holding Use on the scale or Sneak for an offhand payment must not skip the scene.
            boolean held = keys.useKey.isPressed() || keys.sneakKey.isPressed();
            released |= !held;
            boolean clearView = counter ? clearCounter(client, counterEye(age)) : clear(client, eye(shot, age));
            if (!canWatch(client) || keys.forwardKey.isPressed() || keys.backKey.isPressed() || keys.leftKey.isPressed()
                    || keys.rightKey.isPressed() || keys.jumpKey.isPressed() || keys.attackKey.isPressed()
                    || (released && held) || !clearView) {
                shot = null;
            }
        }
        if (age <= 136) threads();
    }

    private Vec3d at(double x, double y, double z) {
        return origin.add(side.multiply(x)).add(front.multiply(z)).add(0, y, 0);
    }

    /** Twin strands rise along the jambs, cross the copper gable and return to the two pans. */
    private void threads() {
        for (int sign = -1; sign <= 1; sign += 2) {
            for (int sub = 0; sub < 2; sub++) {
                double t = (age - .5 * sub) / 136;
                double a = t * Math.PI * 10;
                double x = 2.05 + .25 * Math.cos(a);
                double y = -.7 + 6.61 * Math.min(1, t / .52);
                if (t > .52) {
                    double sweep = (t - .52) / .48;
                    x *= Math.cos(Math.PI * sweep);
                    y = 2.55 + 1.68 * (1 + Math.cos(sweep * Math.PI)) + 1.15 * Math.sin(sweep * Math.PI);
                }
                Vec3d p = at(sign * x, y, 6.78 + .23 * Math.sin(a));
                world.addParticleClient(sign > 0 ? GOLD : COPPER, p.x, p.y, p.z, 0, .018, 0);
                if (sub == 0 && age % 3 == 0) world.addParticleClient(ParticleTypes.END_ROD, p.x, p.y, p.z, 0, .035, 0);
            }
        }
    }

    private record Shot(double angle, double lift) {}

    /** Prefer the left three-quarter view from the film. Check the full move before cutting to it. */
    private Shot chooseShot(MinecraftClient client) {
        for (double angle : new double[] {-40, 40, -14, 14, -60, 60}) {
            for (double lift : new double[] {0, 4, 8}) {
                var test = new Shot(angle, lift);
                boolean good = true;
                for (int i = 0; i <= 12 && good; i++) good = clear(client, eye(test, i * 14));
                if (good) return test;
            }
        }
        return null;
    }

    private boolean clear(MinecraftClient client, Vec3d eye) {
        var pos = BlockPos.ofFloored(eye);
        if (!world.isChunkLoaded(pos) || !world.getBlockState(pos).isAir()) return false;
        for (int x = -2; x <= 2; x += 2) {
            var target = at(x, x == 0 ? .9 : 2.85, 6.85);
            var hit = world.raycast(new RaycastContext(eye, target, RaycastContext.ShapeType.COLLIDER,
                    RaycastContext.FluidHandling.NONE, client.player));
            if (hit.getType() != HitResult.Type.MISS) return false;
        }
        return true;
    }

    private Vec3d counterEye(double t) {
        double u = Math.clamp((t - CountingHouseRules.COUNTER_TICK)
                / (CountingHouseRules.SCENE_TICKS - CountingHouseRules.COUNTER_TICK), 0, 1);
        return at(-2.55 + .42 * u, 1.48 - .12 * u, 4.05 - .55 * u);
    }

    private boolean clearCounter(MinecraftClient client, Vec3d eye) {
        return world.getBlockState(BlockPos.ofFloored(eye)).isAir()
                && client.player.getEyePos().squaredDistanceTo(eye) > 1
                && world.raycast(new RaycastContext(eye, at(0, .65, .6), RaycastContext.ShapeType.COLLIDER,
                        RaycastContext.FluidHandling.NONE, client.player)).getType() == HitResult.Type.MISS;
    }

    private Vec3d eye(Shot view, double t) {
        double u = Math.clamp(t / 150, 0, 1);
        u = u * u * (3 - 2 * u);
        double angle = Math.toRadians(view.angle() * (1 - .18 * u));
        double radius = 17.55 - 1.15 * u;
        return at(Math.sin(angle) * radius, 3.3 + view.lift() + 1.35 * Math.sin(u * Math.PI) - .45*u,
                Math.cos(angle) * radius);
    }

    static boolean filming() { return scene != null && scene.shot != null; }

    static BossIntroCamera.Pose pose(float delta) {
        var eye = scene.counter ? scene.counterEye(scene.age + delta) : scene.eye(scene.shot, scene.age + delta);
        var target = scene.counter ? scene.at(0, .38, .2) : scene.at(0, 1.86, 0);
        var view = target.subtract(eye);
        return new BossIntroCamera.Pose(eye, (float)Math.toDegrees(Math.atan2(-view.x, view.z)),
                (float)-Math.toDegrees(Math.atan2(view.y, view.horizontalLength())));
    }

    static float lens() {
        var window = MinecraftClient.getInstance().getWindow();
        double aspect = window.getFramebufferWidth() / (double)Math.max(1, window.getFramebufferHeight());
        return (float)Math.clamp(Math.toDegrees(2 * Math.atan(.80 / aspect)), 58, 104);
    }

    static void draw(DrawContext context) {
        int w = context.getScaledWindowWidth(), h = context.getScaledWindowHeight();
        int band = h / 16;
        context.fill(0, 0, w, band, 0xff000000);
        context.fill(0, h - band, w, h, 0xff000000);
        if (scene.age > 12 && scene.age < 61 && band >= 10 && !BossIntroCamera.ownHudHidden()) {
            var client = MinecraftClient.getInstance();
            int alpha = Math.min(175, Math.min(scene.age - 12, 61 - scene.age) * 18);
            var hint = Text.translatable("counting.elementalwands.skip", client.options.jumpKey.getBoundKeyLocalizedText());
            context.drawText(client.textRenderer, hint, w - client.textRenderer.getWidth(hint) - 9,
                    h - band / 2 - 4, alpha << 24 | 0xe6dbbd, false);
        }
    }
}
