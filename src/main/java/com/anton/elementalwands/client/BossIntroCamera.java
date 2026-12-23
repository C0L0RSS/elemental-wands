package com.anton.elementalwands.client;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/**
 * Shared camera, HUD, input and lens hooks. Boss intros and transformations take
 * precedence over the Counting House, which uses the same view without freezing input.
 */
public final class BossIntroCamera {
    /** Where the camera is and looks; roll in degrees, positive lowering the view's right side. */
    public record Pose(Vec3d pos, float yaw, float pitch, float roll) {
        public Pose(Vec3d pos, float yaw, float pitch) { this(pos, yaw, pitch, 0); }
    }

    private static boolean guiPass;

    private BossIntroCamera() {}

    /** True during the GUI pass of a cinematic frame (after world rendering), so crosshair checks see third-person perspective. */
    public static boolean guiPass() { return guiPass; }

    public static void setGuiPass(boolean active) { guiPass = active; }

    private static boolean ownHudHidden;

    /**
     * The player's own HUD option (F1) during a cinematic frame, which hides the HUD for the frame
     * (mixin/IntroGameRendererMixin): what the First Wizard's nameplate follows while it forms in the intro.
     */
    public static boolean ownHudHidden() { return ownHudHidden; }

    public static void setOwnHudHidden(boolean hidden) { ownHudHidden = hidden; }

    /** The player is held by a cinematic: no walking, jumping or sneaking. */
    public static boolean frozen() {
        return GuardianIntroClient.frozen() || NecromancerIntroClient.frozen() || NecromancerTransformClient.frozen() || StormRocIntroClient.frozen()
                || PyreKingIntroClient.frozen() || FirstWizardIntroClient.frozen() || FirstWizardChangeClient.frozen();
    }

    /** A cinematic owns the camera: HUD, hand, bobbing and block outline stay hidden. */
    public static boolean cinematic() {
        return GuardianIntroClient.cinematic() || NecromancerIntroClient.cinematic() || NecromancerTransformClient.cinematic()
                || StormRocIntroClient.cinematic() || PyreKingIntroClient.cinematic() || FirstWizardIntroClient.cinematic()
                || FirstWizardChangeClient.cinematic() || CountingHouseClient.filming();
    }

    /** Where the camera looks this frame, or null when the player's own view applies. */
    public static Pose pose(float tickDelta, Camera vanilla) {
        if (CountingHouseClient.filming() && !frozen()) return CountingHouseClient.pose(tickDelta);
        if (GuardianIntroClient.frozen()) return GuardianIntroClient.pose(tickDelta);
        if (StormRocIntroClient.frozen()) return StormRocIntroClient.pose(tickDelta);
        if (PyreKingIntroClient.frozen()) return PyreKingIntroClient.pose(tickDelta);
        if (FirstWizardIntroClient.frozen()) return FirstWizardIntroClient.pose(tickDelta, vanilla);
        if (FirstWizardChangeClient.frozen()) return FirstWizardChangeClient.pose(tickDelta, vanilla);
        if (NecromancerTransformClient.frozen()) return NecromancerTransformClient.pose(tickDelta);
        NecromancerIntroClient.Pose pose = NecromancerIntroClient.pose(tickDelta);
        return pose == null ? null : new Pose(pose.pos(), pose.yaw(), pose.pitch());
    }

    public static float fov(float fov, float tickDelta) {
        if (CountingHouseClient.filming() && !frozen()) return CountingHouseClient.lens();
        if (GuardianIntroClient.frozen()) return GuardianIntroClient.fov(fov, tickDelta);
        if (StormRocIntroClient.frozen()) return StormRocIntroClient.fov(fov, tickDelta);
        if (PyreKingIntroClient.frozen()) return PyreKingIntroClient.fov(fov, tickDelta);
        if (FirstWizardIntroClient.frozen()) return FirstWizardIntroClient.fov(fov, tickDelta);
        if (FirstWizardChangeClient.frozen()) return FirstWizardChangeClient.fov(fov, tickDelta);
        if (NecromancerTransformClient.frozen()) return NecromancerTransformClient.fov(fov, tickDelta);
        return NecromancerIntroClient.fov(fov, tickDelta);
    }

    /** The arena's light under a cinematic that darkens it (the Necromancer's, the Pyre King's): 1 as normal, 0 at its darkest. */
    public static float arenaLight(float tickDelta) {
        return Math.min(Math.min(NecromancerIntroClient.arenaLight(tickDelta), NecromancerTransformClient.arenaLight(tickDelta)), PyreKingIntroClient.arenaLight(tickDelta));
    }

    /** Dim the constant ambient fill, while the soul effects and lantern pools remain readable. */
    public static float ambientLight(float normal, float tickDelta) {
        return MathHelper.lerp(arenaLight(tickDelta), Math.min(normal, .025f), normal);
    }

    public static void drawCinematic(DrawContext context, RenderTickCounter counter) {
        if (GuardianIntroClient.cinematic()) GuardianIntroClient.drawCinematic(context, counter);
        else if (StormRocIntroClient.cinematic()) StormRocIntroClient.drawCinematic(context, counter);
        else if (PyreKingIntroClient.cinematic()) PyreKingIntroClient.drawCinematic(context, counter);
        else if (FirstWizardIntroClient.cinematic()) FirstWizardIntroClient.drawCinematic(context, counter);
        else if (FirstWizardChangeClient.cinematic()) FirstWizardChangeClient.drawCinematic(context, counter);
        else if (NecromancerTransformClient.cinematic()) NecromancerTransformClient.drawCinematic(context, counter);
        else if (NecromancerIntroClient.cinematic()) NecromancerIntroClient.drawCinematic(context, counter);
        else if (CountingHouseClient.filming()) CountingHouseClient.draw(context);
    }

    public static void drawWaiting(DrawContext context) {
        GuardianIntroClient.drawWaiting(context);
        StormRocIntroClient.drawWaiting(context);
        PyreKingIntroClient.drawWaiting(context);
        FirstWizardIntroClient.drawWaiting(context);
        FirstWizardChangeClient.drawWaiting(context);
        NecromancerIntroClient.drawWaiting(context);
        NecromancerTransformClient.drawWaiting(context);
    }
}
