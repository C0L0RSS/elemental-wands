package com.anton.elementalwands.party;

import com.anton.elementalwands.network.PartyPackets;
import com.anton.elementalwands.network.PartyPackets.*;
import java.io.IOException;
import java.util.*;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Util;
import net.minecraft.util.WorldSavePath;

public final class PartyManager {
    private record Invite(UUID party, UUID leader, UUID token, int expires) {}
    private static final Map<MinecraftServer, PartyManager> SERVERS = new IdentityHashMap<>();
    private final MinecraftServer server;
    private final PartyStore store;
    private final Map<UUID, Map<UUID, Invite>> invites = new HashMap<>();
    private final Map<UUID, String> names = new HashMap<>();
    private final Map<UUID, Integer> inviteCooldowns = new HashMap<>();

    private PartyManager(MinecraftServer server) {
        this.server = server;
        store = new PartyStore(server.getSavePath(WorldSavePath.ROOT).resolve("elementalwands/parties.json"));
    }
    public static void init() {
        ServerLifecycleEvents.SERVER_STARTING.register(server -> SERVERS.put(server, new PartyManager(server)));
        ServerLifecycleEvents.SERVER_STOPPED.register(SERVERS::remove);
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            PartyManager manager = SERVERS.get(server);
            if (manager != null && server.getTicks() % 20 == 0) manager.expireInvites();
        });
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            var parties = get(server);
            parties.remember(handler.getPlayer());
            parties.expireInvites();
            if (parties.invites.containsKey(handler.getPlayer().getUuid())) parties.syncInbox(handler.getPlayer());
        });
    }
    public static PartyManager get(MinecraftServer server) {
        return Objects.requireNonNull(SERVERS.get(server), "Parties are not loaded");
    }
    public PartyStore.Party party(UUID player) { return store.party(player); }
    public boolean available() { return store.available(); }
    public boolean allied(UUID first, UUID second) { return store.allied(first, second); }
    public void remember(ServerPlayerEntity player) { names.put(player.getUuid(), player.getName().getString()); }
    public String name(UUID uuid) {
        var online = server.getPlayerManager().getPlayer(uuid);
        if (online != null) { remember(online); return names.get(uuid); }
        if (names.containsKey(uuid)) return names.get(uuid);
        var cached = server.getApiServices().nameToIdCache().getByUuid(uuid);
        return cached.map(net.minecraft.server.PlayerConfigEntry::name).orElseGet(() -> party(uuid) == null ? null : uuid.toString());
    }
    private void expireInvites() {
        invites.forEach((id, map) -> {
            if (map.values().removeIf(this::expired)) {
                syncInbox(server.getPlayerManager().getPlayer(id));
            }
        });
        invites.values().removeIf(Map::isEmpty);
        inviteCooldowns.values().removeIf(tick -> tick <= server.getTicks());
    }
    private boolean expired(Invite invite) {
        if (invite.expires <= server.getTicks()) return true;
        var current = party(invite.leader);
        if (invite.party == null) return current != null || server.getPlayerManager().getPlayer(invite.leader) == null;
        return current == null || !current.id().equals(invite.party) || !current.leader().equals(invite.leader)
                || current.members().size() >= PartyStore.MAX_MEMBERS;
    }
    public void create(ServerPlayerEntity player) throws IOException {
        require(party(player.getUuid()) == null, "You are already in a party. Use /party leave first.");
        remember(player);
        form(new PartyStore.Party(UUID.randomUUID(), player.getUuid(), List.of(player.getUuid())));
        tell(player, "Party created. Invite someone with /party invite <player>.");
    }
    /** A solo sender can invite several friends. The first acceptance binds all those offers
     * to the same saved party. A failed save leaves the offers and both players untouched. */
    private void form(PartyStore.Party group) throws IOException {
        store.replace(null, group);
        if (invites.remove(group.leader()) != null) syncInbox(server.getPlayerManager().getPlayer(group.leader()));
        for (var pending : invites.values()) {
            pending.computeIfPresent(group.leader(), (id, offer) ->
                    new Invite(group.id(), id, offer.token, offer.expires));
        }
    }
    public void invite(ServerPlayerEntity player, ServerPlayerEntity target) {
        var party = party(player.getUuid());
        if (party != null) leader(player);
        require(target != null, "That player is offline.");
        require(!player.getUuid().equals(target.getUuid()), "You cannot invite yourself.");
        require(party(target.getUuid()) == null, "That player is already in a party.");
        require(party == null || party.members().size() < PartyStore.MAX_MEMBERS, "Your party is full (32 players).");
        require(inviteCooldowns.getOrDefault(player.getUuid(), 0) <= server.getTicks(), "Wait a few seconds before another invitation.");
        expireInvites();
        var pending = invites.computeIfAbsent(target.getUuid(), key -> new LinkedHashMap<>());
        require(!pending.containsKey(player.getUuid()), "That invitation is still pending.");
        require(pending.size() < PartyPackets.MAX_INVITES, "That player has too many pending invitations.");
        pending.put(player.getUuid(), new Invite(party == null ? null : party.id(), player.getUuid(),
                UUID.randomUUID(), server.getTicks() + 1200));
        inviteCooldowns.put(player.getUuid(), server.getTicks() + 60);
        syncInbox(target);
        tell(player, "Invited " + target.getName().getString() + ". The invitation expires in 60 seconds.");
        if (!ServerPlayNetworking.canSend(target, Inbox.ID))
            tell(target, player.getName().getString() + " invited you to a party. /party accept " + player.getName().getString()
                    + " or /party decline " + player.getName().getString() + " (60 seconds).");
    }
    private Invite invitation(ServerPlayerEntity player, String inviter) {
        expireInvites();
        var pending = invites.getOrDefault(player.getUuid(), Map.of());
        if (inviter == null) {
            require(pending.size() == 1, pending.isEmpty() ? "You have no pending invitations." : "Choose an invitation: /party accept <leader>.");
            return pending.values().iterator().next();
        }
        return pending.values().stream().filter(invite -> inviter.equalsIgnoreCase(name(invite.leader)))
                .findFirst().orElseThrow(() -> new IllegalArgumentException("No pending invitation from that player."));
    }
    public void accept(ServerPlayerEntity player, String inviter) throws IOException {
        join(player, invitation(player, inviter));
    }
    private void join(ServerPlayerEntity player, Invite invite) throws IOException {
        require(party(player.getUuid()) == null, "Leave your current party before accepting an invitation.");
        var old = party(invite.leader);
        remember(player);
        PartyStore.Party next;
        if (old == null) {
            next = new PartyStore.Party(UUID.randomUUID(), invite.leader, List.of(invite.leader, player.getUuid()));
            form(next);
        } else {
            require(old.members().size() < PartyStore.MAX_MEMBERS, "That party is full (32 players).");
            var members = new ArrayList<>(old.members());
            members.add(player.getUuid());
            next = new PartyStore.Party(old.id(), old.leader(), members);
            store.replace(old, next);
        }
        invites.remove(player.getUuid());
        syncInbox(player);
        expireInvites();
        announce(next, name(player.getUuid()) + " joined the party. Allied wand protection is active.");
    }
    public void decline(ServerPlayerEntity player, String inviter) {
        reject(player, invitation(player, inviter));
    }
    private void reject(ServerPlayerEntity player, Invite invite) {
        invites.get(player.getUuid()).remove(invite.leader);
        syncInbox(player);
        tell(player, "Invitation declined.");
    }
    public void leave(ServerPlayerEntity player) throws IOException {
        var old = member(player);
        var members = new ArrayList<>(old.members()); members.remove(player.getUuid());
        UUID nextLeader = old.leader().equals(player.getUuid()) && !members.isEmpty()
                ? members.getFirst() : old.leader();
        var next = members.isEmpty() ? null : new PartyStore.Party(old.id(), nextLeader, members);
        store.replace(old, next);
        expireInvites();
        tell(player, "You left the party.");
        if (next != null) announce(next, player.getName().getString() + " left. Leader: " + name(nextLeader) + ".");
    }
    public void kick(ServerPlayerEntity player, String targetName) throws IOException {
        var old = leader(player); UUID target = findMember(old, targetName);
        require(!target.equals(player.getUuid()), "Use /party leave to leave your own party.");
        var members = new ArrayList<>(old.members()); members.remove(target);
        var next = new PartyStore.Party(old.id(), old.leader(), members);
        store.replace(old, next);
        var online = server.getPlayerManager().getPlayer(target);
        if (online != null) tell(online, "You were removed from the party.");
        announce(next, targetName + " was removed from the party.");
    }
    public void transfer(ServerPlayerEntity player, String targetName) throws IOException {
        var old = leader(player); UUID target = findMember(old, targetName);
        require(!target.equals(old.leader()), "You are already the leader.");
        var next = new PartyStore.Party(old.id(), target, old.members());
        store.replace(old, next); expireInvites();
        announce(next, name(target) + " is now the party leader.");
    }
    public void disband(ServerPlayerEntity player) throws IOException {
        var old = leader(player); store.replace(old, null); expireInvites();
        announce(old, "The party was disbanded.");
    }
    private void syncInbox(ServerPlayerEntity player) {
        if (player == null || !ServerPlayNetworking.canSend(player, Inbox.ID)) return;
        UUID id = player.getUuid();
        var pending = invites.getOrDefault(id, Map.of());
        ServerPlayNetworking.send(player, new Inbox(pending.values().stream()
                .map(i -> new Invitation(i.token, name(i.leader), i.expires - server.getTicks())).toList()));
    }

    /** The caller supplies only UUIDs, never a name, membership, permission or expiry. */
    public Sheet request(ServerPlayerEntity player, Request request) {
        if (!available() || !server.isDedicated() && !server.isRemote() && server.getPlayerManager().getCurrentPlayerCount() < 2)
            return new Sheet(false, Util.NIL_UUID, List.of(), List.of(), "Parties are unavailable.");
        String feedback;
        try {
            feedback = act(player, request);
        } catch (IllegalArgumentException e) {
            feedback = e.getMessage();
        } catch (IOException e) {
            org.slf4j.LoggerFactory.getLogger("elementalwands").error("Could not save parties", e);
            feedback = "Could not save your party change.";
        }
        UUID id = player.getUuid();
        var own = party(id);
        List<Member> members = own == null ? List.of() : own.members().stream()
                .map(uuid -> new Member(uuid, name(uuid), uuid.equals(own.leader()),
                        server.getPlayerManager().getPlayer(uuid) != null)).toList();
        var players = request.visible().stream().filter(uuid -> !uuid.equals(id) && server.getPlayerManager().getPlayer(uuid) != null)
                .map(uuid -> new Candidate(uuid, party(uuid) != null, invites.getOrDefault(uuid, Map.of()).containsKey(id))).toList();
        return new Sheet(true, own == null ? Util.NIL_UUID : own.id(), members, players, feedback);
    }

    private String act(ServerPlayerEntity player, Request request) throws IOException {
        UUID subject = request.subject();
        var own = party(player.getUuid());
        return switch (request.action()) {
            case "browse" -> "";
            case "invite" -> {
                var target = server.getPlayerManager().getPlayer(subject);
                invite(player, target);
                yield "Invitation sent to " + name(subject) + ".";
            }
            case "accept", "decline" -> {
                expireInvites();
                var invite = invites.getOrDefault(player.getUuid(), Map.of()).values().stream()
                        .filter(i -> i.token.equals(subject)).findFirst()
                        .orElseThrow(() -> new IllegalArgumentException("That invitation has expired."));
                if (request.action().equals("decline")) {
                    reject(player, invite);
                    yield "Invitation declined.";
                }
                join(player, invite);
                yield "You joined the party.";
            }
            case "leave" -> {
                require(own != null && own.id().equals(subject), "Your party has changed.");
                leave(player);
                yield "You left the party.";
            }
            default -> throw new IllegalArgumentException("Unknown party action.");
        };
    }
    public void list(ServerPlayerEntity player) {
        var party = party(player.getUuid());
        if (party == null) {
            tell(player, "You are not in a party. /party create | invite <player> | accept [leader] | decline [leader]");
        } else {
            tell(player, "Party (" + party.members().size() + "/32), leader: " + name(party.leader()));
            for (UUID member : party.members()) tell(player, name(member)
                    + (member.equals(party.leader()) ? " [leader]" : "")
                    + (server.getPlayerManager().getPlayer(member) == null ? " (offline)" : " (online)"));
            tell(player, "/party leave | invite <player> | kick <member> | transfer <member> | disband");
        }
        expireInvites();
        for (UUID leader : invites.getOrDefault(player.getUuid(), Map.of()).keySet())
            tell(player, "Pending invitation: /party accept " + name(leader));
    }
    public List<String> memberNames(ServerPlayerEntity player) {
        var party = party(player.getUuid());
        return party == null ? List.of() : party.members().stream().map(this::name).toList();
    }
    private UUID findMember(PartyStore.Party party, String target) {
        return party.members().stream().filter(id -> target.equalsIgnoreCase(id.toString()) || target.equalsIgnoreCase(name(id))).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("That player is not in your party."));
    }
    private PartyStore.Party member(ServerPlayerEntity player) {
        var party = party(player.getUuid()); require(party != null, "You are not in a party."); return party;
    }
    private PartyStore.Party leader(ServerPlayerEntity player) {
        var party = member(player); require(party.leader().equals(player.getUuid()), "Only the party leader can do that."); return party;
    }
    private static void require(boolean condition, String message) { if (!condition) throw new IllegalArgumentException(message); }
    private static void tell(ServerPlayerEntity player, String message) { player.sendMessage(Text.literal(message), false); }
    private void announce(PartyStore.Party party, String message) {
        for (UUID id : party.members()) {
            var player = server.getPlayerManager().getPlayer(id); if (player != null) tell(player, message);
        }
    }
}
