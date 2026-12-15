package com.anton.elementalwands.client.screen;

import com.anton.elementalwands.network.PartyPackets.*;
import com.anton.elementalwands.party.PartyStore;
import com.mojang.authlib.GameProfile;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.PlayerSkinDrawer;
import net.minecraft.client.gui.tooltip.Tooltip;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;
import net.minecraft.util.Util;

import static com.anton.elementalwands.client.screen.WandHubScreen.*;
import static com.anton.elementalwands.network.PartyPackets.ROWS;

/** Search the same names the player sees in Tab. The server decides which ones can be invited. */
final class PartyPage {
    private static final int OFFERS = 3;
    private static final int JOIN = 0xFF19743C, LEAVE = 0xFFB02C22;
    private final WandHubScreen hub;
    private final MinecraftClient client;
    private final PaperText text;
    private final TextFieldWidget search;
    private List<GameProfile> matches = List.of();
    private Sheet sheet;
    private int left, right, refreshIn, messageTicks;
    private boolean confirming, queryChanged;

    PartyPage(WandHubScreen hub, MinecraftClient client, PaperText text) {
        this.hub = hub;
        this.client = client;
        this.text = text;
        search = new TextFieldWidget(client.textRenderer, 29, 83, 136, 12, Text.literal("Search players"));
        search.setDrawsBackground(false);
        search.setTextShadow(false);
        search.setEditableColor(INK);
        search.setMaxLength(32);
        search.setChangedListener(query -> queryChanged = true);
        PartyInvites.read();
    }

    boolean typing() { return search.isFocused(); }
    void tick() {
        if (messageTicks > 0 && --messageTicks == 0) hub.feedback("");
        if (queryChanged || --refreshIn <= 0) browse();
    }

    private void browse() {
        String query = search.getText().strip().toLowerCase(Locale.ROOT);
        var results = client.getNetworkHandler().getListedPlayerListEntries().stream()
                .map(entry -> entry.getProfile()).filter(p -> !p.id().equals(client.player.getUuid()))
                .filter(p -> p.name().toLowerCase(Locale.ROOT).contains(query))
                .sorted(Comparator.comparing(GameProfile::name, String.CASE_INSENSITIVE_ORDER)).toList();
        if (!matches.equals(results) || queryChanged) {
            matches = results;
            left = queryChanged ? 0 : Math.min(left, last(matches.size(), ROWS));
            queryChanged = false;
            hub.refreshParty();
        }
        send("browse", Util.NIL_UUID);
    }

    private void send(String action, UUID subject) {
        refreshIn = 20;
        ClientPlayNetworking.send(new Request(action, subject, visible().stream().map(GameProfile::id).toList()));
    }

    private List<GameProfile> visible() {
        return matches.subList(left * ROWS, Math.min((left + 1) * ROWS, matches.size()));
    }

    void receive(Sheet next) {
        if (!next.feedback().isEmpty()) messageTicks = 60;
        if (sheet == null || !sheet.party().equals(next.party())) { right = 0; confirming = false; }
        if (next.equals(sheet)) return;
        sheet = next;
        hub.refreshParty();
    }

    private boolean grouped() { return sheet != null && !sheet.members().isEmpty(); }
    private boolean leader() {
        return sheet.members().stream().anyMatch(m -> m.leader() && m.id().equals(client.player.getUuid()));
    }
    private Candidate status(UUID id) {
        return sheet == null ? null : sheet.players().stream().filter(p -> p.id().equals(id)).findFirst().orElse(null);
    }
    private static int last(int count, int rows) { return Math.max(0, (count - 1) / rows); }

    void controls() {
        if (sheet != null && !sheet.available()) return;
        hub.addSearch(search);
        int lastLeft = last(matches.size(), ROWS);
        if (lastLeft > 0) {
            hub.button("<", 135, 60, 15, 14, () -> turn(-1)).active = left > 0;
            hub.button(">", 153, 60, 15, 14, () -> turn(1)).active = left < lastLeft;
        }
        var rows = visible();
        for (int i = 0; i < rows.size(); i++) {
            var profile = rows.get(i);
            var row = status(profile.id());
            if (row == null || row.grouped() || row.invited()) continue;
            var invite = hub.primary("Invite", 125, 100 + i * 24, 44, 17, JOIN, () -> send("invite", profile.id()));
            invite.active = !grouped() || leader() && sheet.members().size() < PartyStore.MAX_MEMBERS;
            invite.setTooltip(Tooltip.of(Text.literal(invite.active ? "Invite " + profile.name()
                    : leader() ? "Your party is full." : "Only the leader can invite players.")));
        }
        if (sheet == null) return;
        var pending = PartyInvites.pending();
        int lastRight = grouped() ? last(sheet.members().size(), ROWS) : last(pending.size(), OFFERS);
        right = Math.min(right, lastRight);
        if (lastRight > 0) {
            hub.button("<", 302, 60, 15, 14, () -> { right--; hub.refreshParty(); }).active = right > 0;
            hub.button(">", 320, 60, 15, 14, () -> { right++; hub.refreshParty(); }).active = right < lastRight;
        }
        if (grouped()) {
            if (confirming) {
                UUID id = sheet.party();
                hub.button("Cancel", 192, 212, 63, 17, () -> { confirming = false; hub.refreshParty(); });
                hub.primary("Leave", 263, 212, 71, 17, LEAVE, () -> send("leave", id));
            } else {
                hub.primary("Leave party", 234, 212, 100, 17, LEAVE, () -> { confirming = true; hub.refreshParty(); });
            }
        } else {
            for (int i = right * OFFERS; i < Math.min((right + 1) * OFFERS, pending.size()); i++) {
                var offer = pending.get(i);
                int y = 98 + i % OFFERS * 49;
                hub.primary("Accept", 192, y, 68, 17, JOIN, () -> send("accept", offer.token()))
                        .setTooltip(Tooltip.of(Text.literal("Join " + offer.leader() + "'s party")));
                hub.button("Decline", 266, y, 68, 17, () -> send("decline", offer.token()))
                        .setTooltip(Tooltip.of(Text.literal("Decline " + offer.leader() + "'s invitation")));
            }
        }
    }

    private void turn(int step) {
        left += step;
        browse();
        hub.refreshParty();
    }

    void draw(DrawContext g, int accent) {
        if (sheet != null && !sheet.available()) {
            text.draw(g, "Parties are unavailable on this server.", 22, 65, INK, false);
            return;
        }
        PaperInk.card(g, 18, 54, 176, 238, BORDER);
        PaperInk.card(g, 184, 54, 342, 238, BORDER);
        text.draw(g, "Online players", 25, 63, INK, false);
        PaperInk.field(g, 24, 77, 170, 95, 0x55FFF6E0, typing() ? accent : BORDER);
        if (!typing() && search.getText().isEmpty()) text.draw(g, "Search by name", 29, 82, MUTED, false);
        var rows = visible();
        if (rows.isEmpty()) text.paragraph(g, search.getText().isBlank() ? "No other players online." : "No matching players.",
                26, 106, 140, 38, 11, MUTED);
        for (int i = 0; i < rows.size(); i++) {
            var profile = rows.get(i);
            int y = 105 + i * 24;
            var entry = client.getNetworkHandler().getPlayerListEntry(profile.id());
            if (entry != null) PlayerSkinDrawer.draw(g, entry.getSkinTextures(), 25, y - 2, 12);
            text.draw(g, text.trim(profile.name(), 81), 41, y, INK, false);
            var row = status(profile.id());
            String state = row == null ? "..." : row.grouped() ? "In party" : row.invited() ? "Sent" : "";
            text.draw(g, state, 168 - text.width(state), y, row != null && row.invited() ? accent : MUTED, false);
        }
        if (matches.size() > ROWS) {
            String range = (left * ROWS + 1) + " - " + (left * ROWS + rows.size()) + " of " + matches.size();
            text.draw(g, range, 25, 222, MUTED, false);
        }
        if (sheet == null) return;
        if (grouped()) {
            text.draw(g, "Your party (" + sheet.members().size() + ")", 192, 63, INK, false);
            for (int i = right * ROWS; i < Math.min((right + 1) * ROWS, sheet.members().size()); i++) {
                var member = sheet.members().get(i);
                int y = 82 + i % ROWS * 25;
                text.draw(g, text.trim(member.name(), 140), 192, y, INK, false);
                String role = member.leader() ? "Leader" : "Member";
                text.draw(g, role + (member.online() ? " · Online" : " · Offline"), 192, y + 11, member.online() ? accent : MUTED, false);
            }
            return;
        }
        var pending = PartyInvites.pending();
        text.draw(g, "Invitations (" + pending.size() + ")", 192, 63, INK, false);
        if (pending.isEmpty()) {
            text.paragraph(g, "No invitations yet.", 192, 84, 140, 32, 11, MUTED);
            PaperInk.rule(g, 192, 111, 140, 0x908C724A);
            text.paragraph(g, "Invite a player to start a party. Once they join, meet at the entrance to fight together.",
                    192, 123, 140, 66, 11, INK);
            text.paragraph(g, "Your spells won't hurt party members.", 192, 193, 140, 36, 11, MUTED);
        }
        for (int i = right * OFFERS; i < Math.min((right + 1) * OFFERS, pending.size()); i++) {
            var offer = pending.get(i);
            int y = 83 + i % OFFERS * 49;
            text.draw(g, text.trim(offer.leader(), 113), 192, y, INK, false);
            String time = PartyInvites.seconds(offer) + "s";
            text.draw(g, time, 334 - text.width(time), y, MUTED, false);
        }
    }
}
