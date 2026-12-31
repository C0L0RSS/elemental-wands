package com.anton.elementalwands.client;

import com.anton.elementalwands.end.EndArena;
import com.anton.elementalwands.end.EndEncounter;
import com.anton.elementalwands.end.EndGate;
import com.anton.elementalwands.end.EndIntro;
import com.anton.elementalwands.entity.firstwizard.FirstWizardEntity;
import com.anton.elementalwands.party.PartyManager;
import java.util.UUID;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.OtherClientPlayerEntity;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.world.GameMode;

/** A scripted teammate admitted through the real portal rules. Only the local player has a client. */
final class FirstWizardIntroParty {
    private static final String NAME = "SecondWatcher";
    private static final UUID ID = WizardNameplateClientSmoke.uuid(NAME);
    private int overlapping, doubled, separate, waited, clipped;

    /** Register from the first client tick, after the mod's cinematic pose and visibility pass. */
    void listen() {
        ServerLifecycleEvents.SERVER_STOPPING.register(this::disconnect);
        WorldRenderEvents.END_EXTRACTION.register(context -> {
            var scene = FirstWizardIntroClient.scene();
            if (scene == null || !FirstWizardIntroClient.watching()) return;
            boolean waiting = FirstWizardIntroClient.skipped() && !FirstWizardIntroClient.cinematic();
            double t = FirstWizardIntroClient.sceneTime(context.tickCounter().getTickProgress(false));
            if (!waiting && (scene.full() ? t < 140 || t > 205 : t < 35 || t > 75)) return;
            var c = MinecraftClient.getInstance();
            if (c.player == null || !(c.world.getEntity(ID) instanceof OtherClientPlayerEntity ally)) return;
            boolean local = false, remote = false;
            for (var state : context.worldState().entityRenderStates) {
                if (!(state instanceof PlayerEntityRenderState avatar)) continue;
                local |= avatar.id == c.player.getId();
                remote |= avatar.id == ally.getId();
            }
            if (waiting && ally.squaredDistanceTo(c.player) < .25) {
                waited++;
                if (remote || !local && !c.options.getPerspective().isFirstPerson()) clipped++;
            } else if (scene.full() && ally.squaredDistanceTo(c.player) < .25) {
                if (local) overlapping++;
                if (remote) doubled++;
            } else if (!scene.full() && local && remote && ally.squaredDistanceTo(c.player) > 1) separate++;
        });
    }

    String shoulderResult() {
        check(overlapping > 0 && doubled == 0, "Shoulder shot: " + overlapping + " local and " + doubled + " overlapping ally frames");
        return "one foreground watcher in " + overlapping + " frames with a second player at the same arrival";
    }

    String waitingResult() {
        check(separate > 0, "The separated teammate was never drawn alongside the watcher");
        var c = MinecraftClient.getInstance();
        check(FirstWizardIntroClient.watching() && FirstWizardIntroClient.skipped() && !FirstWizardIntroClient.cinematic()
                        && c.getCameraEntity() == c.player && c.gameRenderer.getCamera().isThirdPerson() == !c.options.getPerspective().isFirstPerson(),
                "The first vote should return this camera while the group is still held");
        check(waited > 0 && clipped == 0, "After skip: " + clipped + " overlapping or missing avatars in " + waited + " frames");
        return "both players visible in " + separate + " separated frames; one skip returned only the local camera"
                + " with no overlapping teammate for " + waited + " frames";
    }

    void join(MinecraftServer server, ServerPlayerEntity viewer, boolean beside) {
        check(EndIntro.watching(viewer) && EndIntro.running().clock() > 0, "Expected an intro already in progress");
        try {
            var ally = WizardNameplateClientSmoke.scripted(server, viewer, NAME, .5, 80, .5);
            ally.changeGameMode(GameMode.SURVIVAL);
            var party = PartyManager.get(server);
            if (!party.allied(viewer.getUuid(), ID)) {
                party.invite(viewer, ally);
                party.accept(ally, null);
            }
            var target = EndGate.target(server.getOverworld(), ally, ally.getBlockPos());
            check(target != null && ally.teleportTo(target) != null, "The End portal refused the teammate");
            ally.onTeleportationDone();
            // The next server tick records the watcher's standing position. Exercise a separate mark too.
            if (beside) {
                var mark = EndArena.arrival().add(-2, 0, -1.5);
                ally.refreshPositionAndAngles(mark.x, mark.y, mark.z, 180, 0);
            }
        } catch (Exception e) {
            throw new AssertionError("Could not stage the second watcher", e);
        }
    }

    void bothHeld(MinecraftServer server, ServerPlayerEntity viewer, boolean secondVote) {
        var ally = server.getPlayerManager().getPlayer(ID);
        check(ally != null && EndIntro.watching(viewer) && EndIntro.watching(ally)
                && EndEncounter.fighting(ally) && !EndIntro.running().copy().isBossAggressive(),
                "Both players should be watching until the last vote");
        if (secondVote) EndIntro.skip(ally);
        else disconnect(server);
    }

    void released(MinecraftServer server, ServerPlayerEntity viewer) {
        var ally = server.getPlayerManager().getPlayer(ID);
        check(ally != null && !EndIntro.watching(ally) && EndEncounter.boss() instanceof FirstWizardEntity copy
                && copy.eligible(viewer) && copy.eligible(ally), "Both watchers should join combat after the second vote");
        disconnect(server);
    }

    private void disconnect(MinecraftServer server) {
        var ally = server.getPlayerManager().getPlayer(ID);
        if (ally == null) return;
        try { ServerPlayConnectionEvents.DISCONNECT.invoker().onPlayDisconnect(ally.networkHandler, server); }
        finally { server.getPlayerManager().remove(ally); }
    }

    private static void check(boolean condition, String why) { if (!condition) throw new AssertionError(why); }
}
