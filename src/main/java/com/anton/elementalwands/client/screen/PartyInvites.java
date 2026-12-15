package com.anton.elementalwands.client.screen;

import com.anton.elementalwands.client.BossIntroCamera;
import com.anton.elementalwands.client.WandControls;
import com.anton.elementalwands.network.PartyPackets.*;
import java.util.ArrayDeque;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.text.Text;

/** The inbox lasts until the server removes an invitation. Only its first few seconds need the HUD. */
public final class PartyInvites {
    private PartyInvites() {}
    private static List<Invitation> inbox = List.of();
    private static final ArrayDeque<Invitation> queue = new ArrayDeque<>();
    private static int age, sinceSync;
    private static UUID drawn;

    public static void init() {
        ClientPlayNetworking.registerGlobalReceiver(Sheet.ID, (sheet, context) -> {
            var c = context.client();
            if (c.currentScreen instanceof WandHubScreen hub && hub.onPartyPage()) hub.receiveParty(sheet);
            else if (!sheet.feedback().isEmpty() && c.player != null) c.player.sendMessage(Text.literal(sheet.feedback()), true);
        });
        ClientPlayNetworking.registerGlobalReceiver(Inbox.ID, (packet, context) -> {
            var next = packet.invitations();
            var prior = queue.peek();
            queue.removeIf(old -> next.stream().noneMatch(i -> i.token().equals(old.token())));
            if (prior != queue.peek()) { age = 0; drawn = null; }
            for (var invite : next)
                if (inbox.stream().noneMatch(i -> i.token().equals(invite.token()))) queue.add(invite);
            inbox = next;
            sinceSync = 0;
            if (context.client().currentScreen instanceof WandHubScreen hub) hub.inboxChanged();
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            inbox = List.of();
            read();
        });
        ClientTickEvents.END_CLIENT_TICK.register(c -> {
            if (!inbox.isEmpty()) sinceSync++;
            if (!showing()) return;
            if (!visible(c)) { drawn = null; return; }
            if (++age >= 160) {
                queue.remove();
                age = 0;
                drawn = null;
            }
        });
        HudRenderCallback.EVENT.register(PartyInvites::render);
    }

    static boolean multiplayer(MinecraftClient c) {
        var connection = c.getNetworkHandler();
        return connection != null && ClientPlayNetworking.canSend(Request.ID)
                && (c.getServer() == null || c.getServer().isRemote() || connection.getListedPlayerListEntries().size() > 1);
    }

    static List<Invitation> pending() { return inbox; }
    static int seconds(Invitation invite) { return Math.max(0, (invite.ticks() - sinceSync + 19) / 20); }
    static boolean showing() { return !queue.isEmpty(); }
    static void read() { queue.clear(); age = 0; drawn = null; }

    private static boolean visible(MinecraftClient c) {
        return c.player != null && c.player.isAlive() && !c.player.isSpectator() && c.currentScreen == null
                && c.getOverlay() == null && !c.options.hudHidden && !BossIntroCamera.cinematic()
                && !BossIntroCamera.frozen() && multiplayer(c);
    }

    public static boolean acceptShown(MinecraftClient c) {
        if (drawn == null || !visible(c) || WandControls.acceptPartyLabel().isEmpty()) return false;
        ClientPlayNetworking.send(new Request("accept", drawn, List.of()));
        read();
        return true;
    }

    private static void render(DrawContext g, RenderTickCounter counter) {
        var c = MinecraftClient.getInstance();
        if (!showing() || !visible(c)) return;
        var invite = queue.getFirst();
        var font = c.textRenderer;
        String key = WandControls.acceptPartyLabel();
        String accept = key.isEmpty() ? "" : "[" + key + "] Accept";
        String page = "[" + WandControls.hubLabel() + "] Hub";
        String name = font.trimToWidth(invite.leader(), 172);
        int width = 18 + Math.max(Math.max(font.getWidth(name), font.getWidth("Party invitation")),
                font.getWidth(accept) + 12 + font.getWidth(page));
        int x = g.getScaledWindowWidth() - width - 4, y = 4 + TrailNote.effectRows(c) * 26;
        TrailNote.parchment(g, x, y, width);
        g.drawText(font, "Party invitation", x + 9, y + 6, WandHubScreen.MUTED, false);
        g.drawText(font, name, x + 9, y + 17, WandHubScreen.INK, false);
        g.drawText(font, accept, x + 9, y + 29, 0xFF275C37, false);
        g.drawText(font, page, x + width - 9 - font.getWidth(page), y + 29, WandHubScreen.MUTED, false);
        drawn = invite.token();
    }
}
