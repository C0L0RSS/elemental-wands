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
 * One watcher on this client: an ink copy standing still where the server put it, turning only its head to follow the
 * player. Once seen it disappears the moment it leaves the view or passes behind cover.
 *
 * <p>The same human silhouette returns each time. Only {@link WatcherRules.Kind#SELF} wears the viewer's
 * skin. The player renderer draws a standalone state, so there is no entity to hit, hear or collide with.</p>
 */
final class WatcherFigure {
    /** How fast its head turns to follow, degrees a tick: slow, so it is seen to turn. */
    private static final float TURN = 3.2f;
    /** How far its head turns from its body, and how far it looks up or down, degrees. */
    private static final float NECK = 75, NOD = 40;
    /** In the dark it is never quite lost: the ink is lit at least this much. */
    private static final int LEAST_LIGHT = 4;
    static final float WIDTH = .6f, HEIGHT = 1.8f;
    // The Wizard's ink-streaked stone gives the stranger broad, dark patches without a face or clothes.
    private static final SkinTextures STRANGER = SkinTextures.create(
            new AssetInfo.TextureAssetInfo(Identifier.of("elementalwands", "block/first_wizard_wall")),
            null, null, PlayerSkinType.WIDE);

    final WatcherRules.Kind kind;
    final Vec3d feet;
    final float bodyYaw;
    final int seed, linger;
    final ClientWorld world;
    final Box bounds;
    private final SkinTextures skin;

    private int age, stared;
    private float headYaw, lastHeadYaw, pitch, lastPitch;
    private WatcherRules.Sight sight = WatcherRules.Sight.UNSEEN;

    private WatcherFigure(WatcherPayload p, ClientWorld world, ClientPlayerEntity viewer) {
        this.kind = p.kind();
        this.feet = p.feet();
        this.bodyYaw = p.yaw();
        this.seed = p.seed();
        this.linger = Math.max(20, p.linger());
        this.world = world;
        this.skin = kind == WatcherRules.Kind.SELF ? viewer.getSkin() : STRANGER;
        this.bounds = Box.of(feet.add(0, HEIGHT / 2, 0), WIDTH, HEIGHT, WIDTH);
    }

    static WatcherFigure of(WatcherPayload p, MinecraftClient client) {
        if (client.world == null || client.player == null) return null;
        return new WatcherFigure(p, client.world, client.player);
    }

    boolean gone() { return sight == WatcherRules.Sight.GONE; }
    boolean visible() { return sight == WatcherRules.Sight.VISIBLE; }
    float attention() { return Math.min(1, (float) stared / WatcherRules.STARE); }

    /** Use the rendered camera, including third person, and the same head/chest test as placement. */
    void updateSight(ClientPlayerEntity player, Vec3d camera, boolean inFrame) {
        boolean visible = inFrame && (clearLine(player, camera, chest())
                || clearLine(player, camera, feet.add(0, WatcherRules.EYES, 0)));
        sight = WatcherRules.observe(sight, visible);
    }

    Vec3d chest() { return feet.add(0, WatcherRules.CHEST, 0); }

    // ---- Each tick -----------------------------------------------------------------------------------

    void tick(MinecraftClient client) {
        ClientPlayerEntity player = client.player;
        if (player == null || client.world != world || !player.isAlive() || player.isSpectator()
                || player.isSleeping() || player.isSubmergedInWater() || ++age >= linger) {
            sight = WatcherRules.Sight.GONE;
            return;
        }
        lastHeadYaw = headYaw;
        lastPitch = pitch;
        follow(player);
        if (player.getEntityPos().squaredDistanceTo(feet) < WatcherRules.APPROACH * WatcherRules.APPROACH
                || (visible() && noticed(client, player))) sight = WatcherRules.Sight.GONE;
    }

    /** Its head turns, slowly, toward the player's eyes, as far as a neck allows. */
    private void follow(ClientPlayerEntity player) {
        Vec3d eye = player.getEyePos(), head = feet.add(0, WatcherRules.EYES, 0);
        double dx = eye.x - head.x, dz = eye.z - head.z, dy = eye.y - head.y;
        float want = MathHelper.clamp(MathHelper.wrapDegrees((float) Math.toDegrees(Math.atan2(dz, dx)) - 90 - bodyYaw), -NECK, NECK);
        float wantPitch = MathHelper.clamp((float) -Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz))), -NOD, NOD);
        headYaw += MathHelper.clamp(want - headYaw, -TURN, TURN);
        pitch += MathHelper.clamp(wantPitch - pitch, -TURN * .6f, TURN * .6f);
    }

    /** A sustained stare or a deliberate swing ends even an uninterrupted sighting. */
    private boolean noticed(MinecraftClient client, ClientPlayerEntity player) {
        Vec3d eye = player.getEyePos(), to = chest().subtract(eye);
        double off = Math.toDegrees(Math.acos(Math.clamp(player.getRotationVec(1).dotProduct(to.normalize()), -1, 1)));
        boolean inSight = off < WatcherRules.ATTACK_CONE;
        if (inSight && off < WatcherRules.STARE_CONE) stared++;
        else if (age % 4 == 0) stared = Math.max(0, stared - 1);
        if (stared >= WatcherRules.STARE) return true;
        // Raising a spyglass should let the player see the figure look back.
        boolean attacking = player.handSwinging || client.options.attackKey.isPressed()
                || (client.options.useKey.isPressed() && !player.isUsingSpyglass());
        return inSight && attacking;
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
        state.x = feet.x;
        state.y = feet.y;
        state.z = feet.z;
        state.light = light();
        state.outlineColor = EntityRenderState.NO_OUTLINE;
        state.bodyYaw = bodyYaw;
        state.relativeHeadYaw = MathHelper.lerp(delta, lastHeadYaw, headYaw);
        state.pitch = MathHelper.lerp(delta, lastPitch, pitch);
        Vec3d from = feet.subtract(camera.pos);
        matrices.push();
        matrices.translate(from.x, from.y, from.z);
        manager.render(state, camera, 0, 0, 0, matrices, new InkCopyQueue(queue, self, attention()));
        matrices.pop();
    }

    private int light() {
        int packed = WorldRenderer.getLightmapCoordinates(world, BlockPos.ofFloored(feet.add(0, .5, 0)));
        int floor = LEAST_LIGHT + (kind == WatcherRules.Kind.SELF ? Math.round(5 * attention()) : 0);
        int block = Math.max(floor, LightmapTextureManager.getBlockLightCoordinates(packed));
        return LightmapTextureManager.pack(block, LightmapTextureManager.getSkyLightCoordinates(packed));
    }
}
