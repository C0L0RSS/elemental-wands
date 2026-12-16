package com.anton.elementalwands.client.watcher;

import com.anton.elementalwands.watcher.WatcherPayload;
import com.anton.elementalwands.watcher.WatcherRules;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.state.EntityRenderState;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.render.state.CameraRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.EntityPose;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.player.PlayerSkinType;
import net.minecraft.entity.player.SkinTextures;
import net.minecraft.util.AssetInfo;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

/**
 * One private ink copy. It keeps watching the player as it walks into cover.
 * Once seen it disappears the moment it leaves the view or passes behind cover.
 *
 * <p>The same human silhouette returns each time. Only {@link WatcherRules.Kind#SELF} wears the viewer's
 * skin. The player renderer draws a standalone state, so there is no entity to hit, hear or collide with.</p>
 */
final class WatcherFigure {
    /** How fast its head turns to follow, degrees a tick: slow, so it is seen to turn. */
    private static final float TURN = 3.2f;
    /** How far its head turns from its body, and how far it looks up or down, degrees. */
    private static final float NECK = 75, NOD = 40;
    /** Leave room for the head to track a moving player while the shoulders turn into a step. */
    private static final float SHOULDER_TURN = 60, BODY_TURN = 9;
    /** In the dark it is never quite lost: the ink is lit at least this much. */
    private static final int LEAST_LIGHT = 4;
    static final float WIDTH = .6f, HEIGHT = 1.8f;
    // The Wizard's ink-streaked stone gives the stranger broad, dark patches without a face or clothes.
    private static final SkinTextures STRANGER = SkinTextures.create(
            new AssetInfo.TextureAssetInfo(Identifier.of("elementalwands", "block/first_wizard_wall")),
            null, null, PlayerSkinType.WIDE);

    final WatcherRules.Kind kind;
    Vec3d feet;
    private Vec3d lastFeet, frameFeet;
    private float bodyYaw, lastBodyYaw, stride, lastStride;
    private final int linger;
    final ClientWorld world;
    private final SkinTextures skin;

    private int age, stared, visibleTicks;
    private double firstDistance;
    private WatcherRetreat retreat;
    private float headYaw, lastHeadYaw, pitch, lastPitch;
    private WatcherRules.Sight sight = WatcherRules.Sight.UNSEEN;

    private WatcherFigure(WatcherPayload p, ClientWorld world, ClientPlayerEntity viewer) {
        this.kind = p.kind();
        feet = lastFeet = frameFeet = p.feet();
        bodyYaw = lastBodyYaw = p.yaw();
        this.linger = Math.max(20, p.linger());
        this.world = world;
        this.skin = kind == WatcherRules.Kind.SELF ? viewer.getSkin() : STRANGER;
    }

    static WatcherFigure of(WatcherPayload p, MinecraftClient client) {
        if (client.world == null || client.player == null) return null;
        return new WatcherFigure(p, client.world, client.player);
    }

    boolean gone() { return sight == WatcherRules.Sight.GONE; }
    boolean visible() { return sight == WatcherRules.Sight.VISIBLE; }
    float attention() { return Math.min(1, (float) stared / WatcherRules.STARE); }

    /** One position for culling, sight, model and lighting, including between ticks. */
    Box prepare(float delta) {
        frameFeet = lastFeet.lerp(feet, delta);
        return Box.of(frameFeet.add(0, HEIGHT / 2, 0), WIDTH, HEIGHT, WIDTH);
    }

    void updateSight(ClientPlayerEntity player, Vec3d camera, boolean inFrame) {
        sight = WatcherRules.observe(sight, inFrame && exposed(player, camera, frameFeet));
    }

    private boolean exposed(ClientPlayerEntity player, Vec3d camera, Vec3d at) {
        return clearLine(player, camera, at.add(0, WatcherRules.CHEST, 0))
                || clearLine(player, camera, at.add(0, WatcherRules.EYES, 0));
    }

    // ---- Each tick -----------------------------------------------------------------------------------

    void tick(MinecraftClient client) {
        ClientPlayerEntity player = client.player;
        if (player == null || client.world != world || !player.isAlive() || player.isSpectator()
                || player.isSleeping() || player.isSubmergedInWater() || ++age >= linger) {
            sight = WatcherRules.Sight.GONE;
            return;
        }
        lastFeet = feet;
        lastBodyYaw = bodyYaw;
        lastStride = stride;
        lastHeadYaw = headYaw;
        lastPitch = pitch;
        double distance = player.getEntityPos().distanceTo(feet);
        if (distance < WatcherRules.APPROACH || (visible() && watchPlayer(client, player))) {
            sight = WatcherRules.Sight.GONE;
            return;
        }
        if (visible() && retreat == null) {
            if (++visibleTicks == 1) firstDistance = distance;
            if (WatcherRules.retreat(stared, visibleTicks, firstDistance, distance)) {
                Vec3d camera = client.gameRenderer.getCamera().getPos();
                retreat = WatcherRetreat.find(world, feet, camera, at -> !exposed(player, camera, at));
            }
        }
        if (retreat != null) {
            Vec3d next = retreat.advance(world);
            if (next == null) {
                sight = WatcherRules.Sight.GONE;
                return;
            }
            feet = next;
        }
        follow(player);
    }

    /** At rest the head follows slowly. Walking, it counter-turns as the shoulders move. */
    private void follow(ClientPlayerEntity player) {
        Vec3d eye = player.getEyePos(), head = feet.add(0, WatcherRules.EYES, 0);
        double dx = eye.x - head.x, dz = eye.z - head.z, dy = eye.y - head.y;
        float lookYaw = (float) Math.toDegrees(Math.atan2(dz, dx)) - 90;
        float wantPitch = MathHelper.clamp((float) -Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz))), -NOD, NOD);
        if (retreat != null) {
            walkPose(lookYaw);
            pitch = wantPitch;
            return;
        }
        float want = MathHelper.clamp(MathHelper.wrapDegrees(lookYaw - bodyYaw), -NECK, NECK);
        headYaw += MathHelper.clamp(want - headYaw, -TURN, TURN);
        pitch += MathHelper.clamp(wantPitch - pitch, -TURN * .6f, TURN * .6f);
    }

    /** Pose the completed step. Gaze never steers the route or changes its duration. */
    private void walkPose(float lookYaw) {
        Vec3d step = feet.subtract(lastFeet);
        if (step.horizontalLengthSquared() > 0) {
            float travelYaw = (float) Math.toDegrees(Math.atan2(step.z, step.x)) - 90;
            float turn = MathHelper.wrapDegrees(travelYaw - lookYaw);
            // For cover behind the figure, walk backwards instead of turning its back.
            boolean backwards = Math.abs(turn) > 120;
            if (backwards) turn = MathHelper.wrapDegrees(turn + 180);
            float target = lookYaw + MathHelper.clamp(turn, -SHOULDER_TURN, SHOULDER_TURN);
            bodyYaw += MathHelper.clamp(MathHelper.wrapDegrees(target - bodyYaw), -BODY_TURN, BODY_TURN);
            stride += (float) step.horizontalLength() * (backwards ? -5 : 5);
        }
        float remaining = MathHelper.wrapDegrees(lookYaw - bodyYaw);
        headYaw = MathHelper.clamp(remaining, -NECK, NECK);
        bodyYaw += remaining - headYaw;
    }

    Vec3d gaze() { return Vec3d.fromPolar(pitch, bodyYaw + headYaw); }

    /** Count the stare, including a spyglass. Return true if a swing or item use breaks the sighting. */
    private boolean watchPlayer(MinecraftClient client, ClientPlayerEntity player) {
        Vec3d to = feet.add(0, WatcherRules.CHEST, 0).subtract(player.getEyePos());
        double off = Math.toDegrees(Math.acos(Math.clamp(player.getRotationVec(1).dotProduct(to.normalize()), -1, 1)));
        if (retreat == null) {
            if (off < WatcherRules.STARE_CONE) stared++;
            else if (age % 4 == 0) stared = Math.max(0, stared - 1);
        }
        // Raising a spyglass should let the player see the figure look back.
        boolean attacking = player.handSwinging || client.options.attackKey.isPressed()
                || (client.options.useKey.isPressed() && !player.isUsingSpyglass());
        return off < WatcherRules.ATTACK_CONE && attacking;
    }

    private boolean clearLine(ClientPlayerEntity player, Vec3d from, Vec3d to) {
        var hit = world.raycast(new RaycastContext(from, to, RaycastContext.ShapeType.VISUAL, RaycastContext.FluidHandling.NONE, player));
        return hit.getType() == HitResult.Type.MISS || hit.getPos().squaredDistanceTo(to) < .5;
    }

    void draw(MinecraftClient client, MatrixStack matrices, OrderedRenderCommandQueue queue, CameraRenderState camera, float delta) {
        var manager = client.getEntityRenderDispatcher();
        var state = new PlayerEntityRenderState();
        state.entityType = EntityType.PLAYER;
        state.skinTextures = skin;
        boolean self = kind == WatcherRules.Kind.SELF;
        state.hatVisible = state.jacketVisible = state.leftPantsLegVisible = state.rightPantsLegVisible = self;
        state.leftSleeveVisible = state.rightSleeveVisible = self;
        state.capeVisible = false;
        state.playerName = null;
        state.width = WIDTH;
        state.height = HEIGHT;
        state.standingEyeHeight = WatcherRules.EYES;
        state.baseScale = state.ageScale = 1;
        state.pose = EntityPose.STANDING;
        state.age = age + delta;
        state.x = frameFeet.x;
        state.y = frameFeet.y;
        state.z = frameFeet.z;
        state.light = light();
        state.outlineColor = EntityRenderState.NO_OUTLINE;
        state.bodyYaw = MathHelper.lerp(delta, lastBodyYaw, bodyYaw);
        state.limbAmplitudeInverse = 1;
        if (retreat != null) {
            state.limbSwingAnimationProgress = MathHelper.lerp(delta, lastStride, stride);
            state.limbSwingAmplitude = Math.min(.52f, Math.abs(state.limbSwingAnimationProgress) * .35f);
        }
        state.relativeHeadYaw = MathHelper.lerp(delta, lastHeadYaw, headYaw);
        state.pitch = MathHelper.lerp(delta, lastPitch, pitch);
        Vec3d from = frameFeet.subtract(camera.pos);
        matrices.push();
        matrices.translate(from.x, from.y, from.z);
        manager.render(state, camera, 0, 0, 0, matrices, new InkCopyQueue(queue, self, attention()));
        matrices.pop();
    }

    private int light() {
        int packed = WorldRenderer.getLightmapCoordinates(world, BlockPos.ofFloored(frameFeet.add(0, .5, 0)));
        int floor = LEAST_LIGHT + (kind == WatcherRules.Kind.SELF ? Math.round(5 * attention()) : 0);
        int block = Math.max(floor, LightmapTextureManager.getBlockLightCoordinates(packed));
        return LightmapTextureManager.pack(block, LightmapTextureManager.getSkyLightCoordinates(packed));
    }
}
