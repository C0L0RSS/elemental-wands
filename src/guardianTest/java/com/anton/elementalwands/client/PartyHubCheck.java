package com.anton.elementalwands.client;

import com.anton.elementalwands.arena.GuardianNaveSmokeMod;
import com.anton.elementalwands.network.PartyPackets.Request;
import com.anton.elementalwands.party.PartyManager;
import java.util.List;
import java.util.UUID;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.util.ScreenshotRecorder;
import net.minecraft.network.packet.s2c.play.PlayerListS2CPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import org.lwjgl.glfw.GLFW;

/** Drives the native first-join client against scripted players, without publishing a LAN server. */
final class PartyHubCheck {
    private ServerPlayerEntity me, mira, ash, reed, ivy, juniper, oak;
    private PartyManager parties;
    private volatile Throwable failure;

    boolean tick(MinecraftClient c, MinecraftServer server, int t) {
        if (failure != null) throw new AssertionError("Server check failed", failure);
        if (t == 1) {
            require(HubClicks.buttons(c).equals(List.of("Choose your element")), "Unexpected solo welcome actions");
            UUID self = c.player.getUuid();
            run(server, () -> {
                me = server.getPlayerManager().getPlayer(self);
                parties = PartyManager.get(server);
                mira = add(server, "Mira");
                ash = add(server, "Ash");
                reed = add(server, "Reed");
                ivy = add(server, "Ivy");
                juniper = add(server, "Juniper");
                oak = add(server, "Oak");
                parties.create(ash);
                require(parties.request(me, new Request("invite", ash.getUuid(), List.of())).feedback().contains("already"),
                        "Invited a grouped player");
                require(parties.request(me, new Request("invite", me.getUuid(), List.of())).feedback().contains("yourself"),
                        "Invited self");
            });
        }
        if (t == 20) {
            require(HubClicks.buttons(c).equals(List.of("Choose your element")), "Unexpected shared welcome actions");
            shot(c, "welcome");
        }
        if (t == 25) {
            HubClicks.press(c, "Choose your element");
            HubClicks.press(c, "Fire");
        }
        if (t == 45) {
            require(HubClicks.button(c, "Party").getY() == HubClicks.button(c, "Controls").getY() + 23,
                    "Party should follow Controls");
            require(HubClicks.button(c, "Guide").getY() >= 230, "Guide should sit by the footer");
            HubClicks.press(c, "Guide");
        }
        if (t == 55) {
            shot(c, "guide");
            HubClicks.press(c, "Party");
        }
        if (t == 67) {
            require(HubClicks.buttons(c).stream().filter("Invite"::equals).count() == 4, "Wrong first page " + HubClicks.buttons(c));
            HubClicks.press(c, ">");
        }
        if (t == 77) {
            require(HubClicks.buttons(c).stream().filter("Invite"::equals).count() == 1, "Wrong second page");
            HubClicks.press(c, "<");
        }
        if (t == 85) {
            shot(c, "browse");
            HubClicks.click(c, 50, 86);
            c.currentScreen.keyPressed(new KeyInput(GLFW.GLFW_KEY_M, 0, 0));
            c.currentScreen.charTyped(new CharInput('m', 0));
        }
        if (t == 93) {
            c.currentScreen.charTyped(new CharInput('I', 0));
            require(c.currentScreen.getFocused() instanceof TextFieldWidget field && field.getText().equals("mI"), "Lost search input");
        }
        if (t == 106) {
            require(HubClicks.buttons(c).stream().filter("Invite"::equals).count() == 1, "Search results");
            HubClicks.press(c, "Invite");
        }
        if (t == 118) {
            shot(c, "sent");
            require(!HubClicks.buttons(c).contains("Invite"), "Already invited");
            run(server, () -> {
                require(parties.party(me.getUuid()) == null && parties.party(mira.getUuid()) == null, "Party formed before consent");
                parties.accept(mira, me.getName().getString());
                require(parties.allied(me.getUuid(), mira.getUuid()), "Search invited the wrong player");
                require(parties.request(mira, new Request("invite", ivy.getUuid(), List.of())).feedback().contains("leader"), "Member could invite");
            });
        }
        if (t == 130) c.currentScreen.children().stream().filter(TextFieldWidget.class::isInstance)
                .map(TextFieldWidget.class::cast).findFirst().orElseThrow().setText("");
        if (t == 145) {
            shot(c, "roster");
            HubClicks.press(c, "Leave party");
        }
        if (t == 150) {
            shot(c, "confirm");
            HubClicks.press(c, "Leave");
        }
        if (t == 163) run(server, () -> {
            require(parties.party(me.getUuid()) == null, "Failed to leave");
            parties.invite(ash, me);
            parties.invite(reed, me);
        });
        if (t == 180) {
            shot(c, "inbox");
            HubClicks.press(c, "Decline");
        }
        if (t == 190) {
            require(HubClicks.buttons(c).stream().filter("Accept"::equals).count() == 1, "Decline did not remove exactly one offer");
            HubClicks.press(c, "Accept");
        }
        if (t == 201) run(server, () -> require(parties.allied(reed.getUuid(), me.getUuid()), "Wrong offer accepted"));
        if (t == 210) {
            leave(c);
            HubClicks.press(c, "Done");
        }
        if (t == 222) run(server, () -> parties.invite(ivy, me));
        if (t == 244) {
            shot(c, "notification");
            c.onWindowFocusChanged(true);
            require(!WandControls.input(false, GLFW.GLFW_KEY_Y, GLFW.GLFW_REPEAT), "Repeat accepted");
            require(WandControls.input(false, GLFW.GLFW_KEY_Y, GLFW.GLFW_PRESS), "No quick accept");
            require(!WandControls.input(false, GLFW.GLFW_KEY_Y, GLFW.GLFW_PRESS), "Accepted twice");
        }
        if (t == 256) run(server, () -> {
            require(parties.allied(ivy.getUuid(), me.getUuid()), "Quick accept did not reach the server");
            parties.leave(me);
            parties.invite(juniper, me);
        });
        if (t == 330) run(server, () -> {
            parties.invite(juniper, oak);
            parties.accept(oak, null);
        });
        if (t == 435) {
            require(!WandControls.input(false, GLFW.GLFW_KEY_Y, GLFW.GLFW_PRESS), "Invisible offer accepted");
            WandControls.open();
            HubClicks.press(c, "Party");
        }
        if (t == 450) HubClicks.press(c, "Accept");
        if (t == 462) run(server, () -> require(parties.allied(me.getUuid(), oak.getUuid()),
                "Missed notification did not join the same group as an earlier acceptance"));
        return t >= 475;
    }

    private ServerPlayerEntity add(MinecraftServer server, String name) throws Exception {
        var player = GuardianNaveSmokeMod.player(server, server.getOverworld(), UUID.randomUUID(), name,
                3000, 180, 3000, packet -> {});
        player.setLoaded(true);
        me.networkHandler.sendPacket(PlayerListS2CPacket.entryFromPlayer(List.of(player)));
        return player;
    }

    private static void leave(MinecraftClient c) {
        HubClicks.press(c, "Leave party");
        HubClicks.press(c, "Leave");
    }

    private interface Check { void run() throws Exception; }
    private void run(MinecraftServer server, Check check) {
        server.execute(() -> {
            try { check.run(); }
            catch (Throwable t) { failure = t; }
        });
    }

    private static void shot(MinecraftClient c, String name) {
        ScreenshotRecorder.saveScreenshot(c.runDirectory, "party-" + name + ".png", c.getFramebuffer(), 1, text -> {});
    }

    private static void require(boolean condition, String message) { if (!condition) throw new AssertionError(message); }
}
