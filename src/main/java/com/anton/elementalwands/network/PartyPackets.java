package com.anton.elementalwands.network;

import com.anton.elementalwands.party.PartyStore;
import java.util.List;
import java.util.UUID;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;
import net.minecraft.util.Uuids;

/** Names for search stay in the vanilla player list. Only the visible rows need availability checks. */
public final class PartyPackets {
    private PartyPackets() {}
    public static final int ROWS = 5, MAX_INVITES = 16;

    public record Request(String action, UUID subject, List<UUID> visible) implements CustomPayload {
        public static final Id<Request> ID = new Id<>(Identifier.of("elementalwands", "party_request"));
        public static final PacketCodec<RegistryByteBuf, Request> CODEC = PacketCodec.tuple(
                PacketCodecs.string(12), Request::action, Uuids.PACKET_CODEC, Request::subject,
                Uuids.PACKET_CODEC.collect(PacketCodecs.toList(ROWS)), Request::visible, Request::new);
        @Override public Id<Request> getId() { return ID; }
    }

    public record Member(UUID id, String name, boolean leader, boolean online) {
        static final PacketCodec<RegistryByteBuf, Member> CODEC = PacketCodec.tuple(
                Uuids.PACKET_CODEC, Member::id, PacketCodecs.string(64), Member::name,
                PacketCodecs.BOOLEAN, Member::leader, PacketCodecs.BOOLEAN, Member::online, Member::new);
    }

    public record Candidate(UUID id, boolean grouped, boolean invited) {
        static final PacketCodec<RegistryByteBuf, Candidate> CODEC = PacketCodec.tuple(
                Uuids.PACKET_CODEC, Candidate::id, PacketCodecs.BOOLEAN, Candidate::grouped,
                PacketCodecs.BOOLEAN, Candidate::invited, Candidate::new);
    }

    public record Sheet(boolean available, UUID party, List<Member> members, List<Candidate> players,
                        String feedback) implements CustomPayload {
        public static final Id<Sheet> ID = new Id<>(Identifier.of("elementalwands", "party_sheet"));
        public static final PacketCodec<RegistryByteBuf, Sheet> CODEC = PacketCodec.tuple(
                PacketCodecs.BOOLEAN, Sheet::available, Uuids.PACKET_CODEC, Sheet::party,
                Member.CODEC.collect(PacketCodecs.toList(PartyStore.MAX_MEMBERS)), Sheet::members,
                Candidate.CODEC.collect(PacketCodecs.toList(ROWS)), Sheet::players,
                PacketCodecs.string(160), Sheet::feedback, Sheet::new);
        @Override public Id<Sheet> getId() { return ID; }
    }

    /** A fresh token per offer keeps old buttons from accepting a replacement invitation. */
    public record Invitation(UUID token, String leader, int ticks) {
        static final PacketCodec<RegistryByteBuf, Invitation> CODEC = PacketCodec.tuple(
                Uuids.PACKET_CODEC, Invitation::token, PacketCodecs.string(64), Invitation::leader,
                PacketCodecs.VAR_INT, Invitation::ticks, Invitation::new);
    }

    public record Inbox(List<Invitation> invitations) implements CustomPayload {
        public static final Id<Inbox> ID = new Id<>(Identifier.of("elementalwands", "party_inbox"));
        public static final PacketCodec<RegistryByteBuf, Inbox> CODEC = PacketCodec.tuple(
                Invitation.CODEC.collect(PacketCodecs.toList(MAX_INVITES)), Inbox::invitations, Inbox::new);
        @Override public Id<Inbox> getId() { return ID; }
    }
}
