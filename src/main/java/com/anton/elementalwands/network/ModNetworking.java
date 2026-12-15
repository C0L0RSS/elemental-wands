package com.anton.elementalwands.network;

import com.anton.elementalwands.ElementalWandsMod;
import com.anton.elementalwands.data.EWAttachments;
import com.anton.elementalwands.item.AbstractWandItem;

import java.util.Collection;
import java.util.List;

import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;

public final class ModNetworking {

    private ModNetworking() {
    }

    private static boolean payloadsRegistered = false;

    public static void registerPayloads() {
        if (payloadsRegistered)
            return;
        payloadsRegistered = true;

        PayloadTypeRegistry.playS2C().register(AtlasSheet.ID, AtlasSheet.CODEC);
        PayloadTypeRegistry.playC2S().register(PartyPackets.Request.ID, PartyPackets.Request.CODEC);
        PayloadTypeRegistry.playS2C().register(PartyPackets.Sheet.ID, PartyPackets.Sheet.CODEC);
        PayloadTypeRegistry.playS2C().register(PartyPackets.Inbox.ID, PartyPackets.Inbox.CODEC);
        PayloadTypeRegistry.playS2C().register(WandBearing.ID, WandBearing.CODEC);
        PayloadTypeRegistry.playS2C().register(TrailHintPayload.ID, TrailHintPayload.CODEC);

        // C2S
        PayloadTypeRegistry.playC2S().register(CastUltimatePayload.ID, CastUltimatePayload.CODEC);
        PayloadTypeRegistry.playC2S().register(CastSlotPayload.ID, CastSlotPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(ReleaseSpellPayload.ID, ReleaseSpellPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(HubActionPayload.ID, HubActionPayload.CODEC);

        PayloadTypeRegistry.playC2S().register(AlternateSpellPayload.ID, AlternateSpellPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(FlashoverStatePayload.ID, FlashoverStatePayload.CODEC);

        PayloadTypeRegistry.playC2S().register(StoneChargeHoldPayload.ID, StoneChargeHoldPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(StoneMotionPayload.ID, StoneMotionPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(FireLeapPayload.ID, FireLeapPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(BlockFirePayload.ID, BlockFirePayload.CODEC);
        PayloadTypeRegistry.playS2C().register(BlockWindPayload.ID, BlockWindPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(BlockSpacePayload.ID, BlockSpacePayload.CODEC);
        PayloadTypeRegistry.playS2C().register(BlockNaturePayload.ID, BlockNaturePayload.CODEC);
        // S2C
        PayloadTypeRegistry.playS2C().register(UpdraftLaunchPayload.ID, UpdraftLaunchPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(SyncPlayerDataPayload.ID, SyncPlayerDataPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(HubFeedbackPayload.ID, HubFeedbackPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(WelcomePayload.ID, WelcomePayload.CODEC);
        PayloadTypeRegistry.playS2C().register(LevelUpPayload.ID, LevelUpPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(FireBuildPayload.ID, FireBuildPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(FireLeapCommitPayload.ID, FireLeapCommitPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(SyncEntangleStacksPayload.ID, SyncEntangleStacksPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(SyncSeedMarkPayload.ID, SyncSeedMarkPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(SyncStoneClusterPayload.ID, SyncStoneClusterPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(StoneStaggerPayload.ID, StoneStaggerPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(NecromancerIntroPayload.ID, NecromancerIntroPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(NecromancerIntroSkipPayload.ID, NecromancerIntroSkipPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(NecromancerTransformPayload.ID, NecromancerTransformPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(GuardianIntroPayload.ID, GuardianIntroPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(GuardianIntroSkipPayload.ID, GuardianIntroSkipPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(PyreKingIntroPayload.ID, PyreKingIntroPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(PyreKingIntroSkipPayload.ID, PyreKingIntroSkipPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(GuardianPullPayload.ID, GuardianPullPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(StormRocIntroPayload.ID, StormRocIntroPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(StormRocIntroSkipPayload.ID, StormRocIntroSkipPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(StormRocIntroLandedPayload.ID, StormRocIntroLandedPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(StormRocIntroCloudPayload.ID, StormRocIntroCloudPayload.CODEC);
    }

    public static void registerC2SReceivers() {
        ServerPlayNetworking.registerGlobalReceiver(StoneChargeHoldPayload.ID,
                (payload, context) -> com.anton.elementalwands.util.StoneChargeManager.hold(context.player()));
        ServerPlayNetworking.registerGlobalReceiver(AlternateSpellPayload.ID, (payload, context) -> com.anton.elementalwands.util.FlashoverManager.detonate(context.player()));
        ServerPlayNetworking.registerGlobalReceiver(CastUltimatePayload.ID,
                (payload, context) -> handleCastUltimate(context.player()));
        ServerPlayNetworking.registerGlobalReceiver(FireLeapCommitPayload.ID, (payload, context) ->
                com.anton.elementalwands.util.FireLeapManager.commit(context.player(),new net.minecraft.util.math.Vec3d(payload.x(),payload.y(),payload.z())));
        ServerPlayNetworking.registerGlobalReceiver(ReleaseSpellPayload.ID, (payload, context) -> {
            com.anton.elementalwands.util.FireBuildManager.stop(context.player());
            com.anton.elementalwands.util.StoneChargeManager.stop(context.player(), true);
        });
        ServerPlayNetworking.registerGlobalReceiver(CastSlotPayload.ID,
                (payload, context) -> com.anton.elementalwands.util.WandLoadouts.cast(context.player(), payload.slot(), payload.deliberate()));
        ServerPlayNetworking.registerGlobalReceiver(HubActionPayload.ID,
                (payload, context) -> handleHub(context.player(), payload));
        ServerPlayNetworking.registerGlobalReceiver(PartyPackets.Request.ID, (payload, context) -> {
            var parties = com.anton.elementalwands.party.PartyManager.get(context.server());
            ServerPlayNetworking.send(context.player(), parties.request(context.player(), payload));
        });
        // One skip for both of the Necromancer's scenes: it counts for whichever holds the player.
        ServerPlayNetworking.registerGlobalReceiver(NecromancerIntroSkipPayload.ID, (payload, context) -> {
            com.anton.elementalwands.entity.necromancer.NecromancerIntro.skip(context.player());
            com.anton.elementalwands.entity.necromancer.NecromancerTransformScene.skip(context.player());
        });
        ServerPlayNetworking.registerGlobalReceiver(StormRocIntroSkipPayload.ID,
                (payload, context) -> com.anton.elementalwands.summit.StormRocIntro.skip(context.player()));
        ServerPlayNetworking.registerGlobalReceiver(StormRocIntroCloudPayload.ID,
                (payload, context) -> com.anton.elementalwands.summit.StormRocIntro.inCloud(context.player()));
        ServerPlayNetworking.registerGlobalReceiver(StormRocIntroLandedPayload.ID,
                (payload, context) -> com.anton.elementalwands.summit.StormRocIntro.landed(context.player()));
        ServerPlayNetworking.registerGlobalReceiver(GuardianIntroSkipPayload.ID,
                (payload, context) -> com.anton.elementalwands.entity.GuardianIntro.skip(context.player()));
        ServerPlayNetworking.registerGlobalReceiver(PyreKingIntroSkipPayload.ID,
                (payload, context) -> com.anton.elementalwands.entity.pyreking.PyreKingIntro.skip(context.player()));
    }

    // -----------------------------------------------------------------------
    // Sync helper
    // -----------------------------------------------------------------------

    /**
     * Sends the player's current unlock bitmask and affinity to their client so
     * the HUD can render padlock/glow states and themes correctly.
     */
    public static void syncPlayerData(ServerPlayerEntity player) {
        syncFireBuild(player);
        com.anton.elementalwands.util.FlashoverManager.sync(player);
        com.anton.elementalwands.util.WandProgression.shareLevel(player);
        int skills = com.anton.elementalwands.util.WandProgression.skills(player);
        String affinity = player.getAttachedOrElse(EWAttachments.AFFINITY, "NONE");
        ServerPlayNetworking.send(player, new SyncPlayerDataPayload(skills, affinity,
                com.anton.elementalwands.util.WandProgression.flux(player),
                com.anton.elementalwands.util.WandLoadouts.get(player),
                com.anton.elementalwands.util.WandLoadouts.canEdit(player),
                com.anton.elementalwands.util.WandProgression.owned(player),
                com.anton.elementalwands.util.WandProgression.get(player,EWAttachments.getAffinity(player)).xp(),
                com.anton.elementalwands.util.SpellBooks.credits(player), elementLevels(player)));
    }

    /** The player's level in each element, in the order of {@link com.anton.elementalwands.data.WizardAffinity} without NONE. */
    private static List<Integer> elementLevels(ServerPlayerEntity player) {
        var levels = new java.util.ArrayList<Integer>();
        for (var element : com.anton.elementalwands.data.WizardAffinity.values())
            if (element != com.anton.elementalwands.data.WizardAffinity.NONE) levels.add(com.anton.elementalwands.data.ElementLevels.level(
                    com.anton.elementalwands.util.WandProgression.get(player, element).xp()));
        return levels;
    }

    public static void openHub(ServerPlayerEntity player) {
        com.anton.elementalwands.util.WandGuide.removeLegacyBooks(player.getInventory());
        syncPlayerData(player);
        ServerPlayNetworking.send(player, new HubFeedbackPayload(true, ""));
    }

    private static void handleHub(ServerPlayerEntity player, HubActionPayload payload) {
        if (payload.action().equals("atlas")) {
            com.anton.elementalwands.world.BossTrail.sendSheet(player, payload.value(), payload.slot());
            return;
        }
        if (payload.action().equals("bearing")) {
            com.anton.elementalwands.world.BossTrail.readWand(player);
            return;
        }
        String message = "";
        if (payload.action().equals("welcome_seen")) { player.setAttached(EWAttachments.WELCOME_SEEN, true); return; }
        if (payload.action().equals("refresh")) { syncPlayerData(player); return; }
        if (!EWAttachments.getAffinity(player).name().equals(payload.affinity())) {
            message = "Your affinity changed. Reopen the hub.";
        } else if (payload.action().equals("equip")) {
            message = com.anton.elementalwands.util.WandLoadouts.equip(player, payload.affinity(), payload.slot(), payload.value());
        } else if (!com.anton.elementalwands.util.WandLoadouts.canEdit(player)) {
            message = "You can change spells outside combat.";
        } else if (payload.action().equals("unlock")) {
            message = com.anton.elementalwands.util.WandProgression.purchase(player, payload.affinity(), payload.value());
        } else if (payload.action().equals("choose")) {
            try {
                var choice = com.anton.elementalwands.data.WizardAffinity.valueOf(payload.value());
                if (choice != com.anton.elementalwands.data.WizardAffinity.NONE) {
                    // A first choice is not a change: say where the wand is, or why there is none yet.
                    boolean first = EWAttachments.getAffinity(player) == com.anton.elementalwands.data.WizardAffinity.NONE;
                    boolean chosen = ElementalWandsMod.handleAffinitySet(player.getCommandSource(), choice) == 1;
                    message = !chosen ? "Choose an element outside combat."
                            : !first ? "Element changed. Your progress is saved."
                            : player.getAttachedOrElse(EWAttachments.STARTER_WAND_ISSUED, false) ? "Your wand is in your inventory. Hold it to cast."
                            : "Inventory full. Make room for your wand.";
                }
            } catch (IllegalArgumentException ignored) { message = "Unknown element."; }
        }
        syncPlayerData(player);
        ServerPlayNetworking.send(player, new HubFeedbackPayload(false, message));
    }

    /** Tells one Nature caster which enemy their flowers are now aiming at, and for how long. */
    public static void syncSeedMark(ServerPlayerEntity owner, int entityId, int ticks) {
        ServerPlayNetworking.send(owner, new SyncSeedMarkPayload(entityId, ticks));
    }

    public static void syncEntangleStacks(ServerPlayerEntity player, LivingEntity target, int stacks,
            int rootVisualTicks) {
        ServerPlayNetworking.send(player,
                new SyncEntangleStacksPayload(target.getId(), stacks, Math.max(0, rootVisualTicks)));
    }

    /** Sends a target's Entangle state to every client that can currently see it. */
    public static void syncEntangleStacks(LivingEntity target, int stacks, int rootVisualTicks) {
        Collection<ServerPlayerEntity> trackingPlayers = PlayerLookup.tracking(target);
        for (ServerPlayerEntity player : trackingPlayers) {
            syncEntangleStacks(player, target, stacks, rootVisualTicks);
        }

        // PlayerLookup does not guarantee that a tracked player includes themselves.
        if (target instanceof ServerPlayerEntity player && !trackingPlayers.contains(player)) {
            syncEntangleStacks(player, target, stacks, rootVisualTicks);
        }
    }

    // -----------------------------------------------------------------------
    // Handlers
    // -----------------------------------------------------------------------

    private static void handleCastUltimate(ServerPlayerEntity player) {
        com.anton.elementalwands.util.WandLoadouts.cast(player, 2);
    }

    // -----------------------------------------------------------------------
    // Payload records
    // -----------------------------------------------------------------------

    public record SyncStoneClusterPayload(int mass, int remaining, int duration) implements CustomPayload {
        public static final Id<SyncStoneClusterPayload> ID = new Id<>(Identifier.of(ElementalWandsMod.MOD_ID,"stone_cluster"));
        public static final PacketCodec<RegistryByteBuf,SyncStoneClusterPayload> CODEC = PacketCodec.tuple(
                PacketCodecs.INTEGER,SyncStoneClusterPayload::mass,
                PacketCodecs.INTEGER,SyncStoneClusterPayload::remaining,
                PacketCodecs.INTEGER,SyncStoneClusterPayload::duration,SyncStoneClusterPayload::new);
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }
    public record StoneStaggerPayload(int entityId, int ticks) implements CustomPayload {
        public static final Id<StoneStaggerPayload> ID = new Id<>(Identifier.of(ElementalWandsMod.MOD_ID,"stone_stagger"));
        public static final PacketCodec<RegistryByteBuf,StoneStaggerPayload> CODEC = PacketCodec.tuple(
                PacketCodecs.INTEGER,StoneStaggerPayload::entityId,
                PacketCodecs.INTEGER,StoneStaggerPayload::ticks,StoneStaggerPayload::new);
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    /** A reminder to open the map, carrying no destination or direction. */
    public record TrailHintPayload() implements CustomPayload {
        public static final TrailHintPayload INSTANCE = new TrailHintPayload();
        public static final Id<TrailHintPayload> ID = new Id<>(Identifier.of(ElementalWandsMod.MOD_ID, "trail_hint"));
        public static final PacketCodec<RegistryByteBuf, TrailHintPayload> CODEC = PacketCodec.unit(INSTANCE);
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    public record UpdraftLaunchPayload() implements CustomPayload {
        public static final UpdraftLaunchPayload INSTANCE = new UpdraftLaunchPayload();
        public static final Id<UpdraftLaunchPayload> ID = new Id<>(Identifier.of(ElementalWandsMod.MOD_ID, "updraft_launch"));
        public static final PacketCodec<RegistryByteBuf, UpdraftLaunchPayload> CODEC = PacketCodec.unit(INSTANCE);
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    public record CastUltimatePayload() implements CustomPayload {
        public static final Id<CastUltimatePayload> ID = new Id<>(
                Identifier.of(ElementalWandsMod.MOD_ID, "cast_ultimate"));
        public static final CastUltimatePayload INSTANCE = new CastUltimatePayload();
        public static final PacketCodec<RegistryByteBuf, CastUltimatePayload> CODEC = PacketCodec.unit(INSTANCE);

        @Override
        public Id<? extends CustomPayload> getId() { return ID; }
    }

    /** S2C packet carrying the server-authoritative unlocked-skills bitmask and affinity. */
    public record SyncPlayerDataPayload(int unlockedSkills,String affinity,long flux,List<String> loadout,boolean canEdit,List<String> owned,double xp,List<Integer> credits,List<Integer> levels) implements CustomPayload {
        public SyncPlayerDataPayload(int skills,String affinity,long flux,List<String> ids,boolean editable,List<String> owned) {this(skills,affinity,flux,ids,editable,owned,0,List.of(0,0,0),List.of());}
        public static final Id<SyncPlayerDataPayload> ID=new Id<>(Identifier.of(ElementalWandsMod.MOD_ID,"sync_player_data"));
        public static final PacketCodec<RegistryByteBuf,SyncPlayerDataPayload> CODEC=new PacketCodec<>() {
            public SyncPlayerDataPayload decode(RegistryByteBuf b) {
                int skills=b.readInt();String affinity=b.readString(32);long flux=b.readVarLong();
                var ids=PacketCodecs.string(64).collect(PacketCodecs.toList(5)).decode(b);boolean editable=b.readBoolean();
                var owned=PacketCodecs.string(64).collect(PacketCodecs.toList(256)).decode(b);
                double xp=b.readDouble();var credits=PacketCodecs.VAR_INT.collect(PacketCodecs.toList(3)).decode(b);
                var levels=PacketCodecs.VAR_INT.collect(PacketCodecs.toList(16)).decode(b);
                return new SyncPlayerDataPayload(skills,affinity,flux,ids,editable,owned,xp,credits,levels);
            }
            public void encode(RegistryByteBuf b,SyncPlayerDataPayload p) {
                b.writeInt(p.unlockedSkills);b.writeString(p.affinity,32);b.writeVarLong(p.flux);
                PacketCodecs.string(64).collect(PacketCodecs.toList(5)).encode(b,p.loadout);b.writeBoolean(p.canEdit);
                PacketCodecs.string(64).collect(PacketCodecs.toList(256)).encode(b,p.owned);b.writeDouble(p.xp);
                PacketCodecs.VAR_INT.collect(PacketCodecs.toList(3)).encode(b,p.credits);
                PacketCodecs.VAR_INT.collect(PacketCodecs.toList(16)).encode(b,p.levels);
            }
        };
        @Override public Id<? extends CustomPayload> getId(){return ID;}
    }

    public static void syncFireBuild(ServerPlayerEntity player) {
        ServerPlayNetworking.send(player, new FireBuildPayload(com.anton.elementalwands.util.FireBuildManager.heat(player),
                com.anton.elementalwands.util.FireBuildManager.overheated(player), com.anton.elementalwands.util.FireBuildManager.hopRemaining(player)));
    }
    public record AlternateSpellPayload() implements CustomPayload {
        public static final AlternateSpellPayload INSTANCE=new AlternateSpellPayload();
        public static final Id<AlternateSpellPayload> ID=new Id<>(Identifier.of(ElementalWandsMod.MOD_ID,"alternate_spell"));
        public static final PacketCodec<RegistryByteBuf,AlternateSpellPayload> CODEC=PacketCodec.unit(INSTANCE);
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }
    public record FlashoverStatePayload(int active,int armed,int remaining,int duration,java.util.List<Integer> slots) implements CustomPayload {
        public static final Id<FlashoverStatePayload> ID=new Id<>(Identifier.of(ElementalWandsMod.MOD_ID,"flashover_state"));
        public static final PacketCodec<RegistryByteBuf,FlashoverStatePayload> CODEC=PacketCodec.tuple(
                PacketCodecs.VAR_INT,FlashoverStatePayload::active,PacketCodecs.VAR_INT,FlashoverStatePayload::armed,
                PacketCodecs.VAR_INT,FlashoverStatePayload::remaining,PacketCodecs.VAR_INT,FlashoverStatePayload::duration,
                PacketCodecs.VAR_INT.collect(PacketCodecs.toList(3)),FlashoverStatePayload::slots,FlashoverStatePayload::new);
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }
    public record FireLeapCommitPayload(double x,double y,double z) implements CustomPayload {
        public static final Id<FireLeapCommitPayload> ID = new Id<>(Identifier.of(ElementalWandsMod.MOD_ID,"fire_leap_commit"));
        public static final PacketCodec<RegistryByteBuf,FireLeapCommitPayload> CODEC = PacketCodec.tuple(
                PacketCodecs.DOUBLE,FireLeapCommitPayload::x,PacketCodecs.DOUBLE,FireLeapCommitPayload::y,
                PacketCodecs.DOUBLE,FireLeapCommitPayload::z,FireLeapCommitPayload::new);
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }
    public record FireBuildPayload(float heat, boolean overheated, int hopRemaining) implements CustomPayload {
        public static final Id<FireBuildPayload> ID = new Id<>(Identifier.of(ElementalWandsMod.MOD_ID,"fire_build"));
        public static final PacketCodec<RegistryByteBuf,FireBuildPayload> CODEC = PacketCodec.tuple(
                PacketCodecs.FLOAT,FireBuildPayload::heat,PacketCodecs.BOOLEAN,FireBuildPayload::overheated,
                PacketCodecs.VAR_INT,FireBuildPayload::hopRemaining,FireBuildPayload::new);
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }
    public record StoneChargeHoldPayload() implements CustomPayload {
        public static final StoneChargeHoldPayload INSTANCE = new StoneChargeHoldPayload();
        public static final Id<StoneChargeHoldPayload> ID = new Id<>(Identifier.of(ElementalWandsMod.MOD_ID,"stone_charge_hold"));
        public static final PacketCodec<RegistryByteBuf,StoneChargeHoldPayload> CODEC = PacketCodec.unit(INSTANCE);
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }
    /** A committed leap for its caster to fly and for nearby players to see coming; active=false ends it. */
    public record FireLeapPayload(int entityId, net.minecraft.util.math.Vec3d from, net.minecraft.util.math.Vec3d to, boolean active) implements CustomPayload {
        public static final Id<FireLeapPayload> ID = new Id<>(Identifier.of(ElementalWandsMod.MOD_ID,"fire_leap"));
        public static final PacketCodec<RegistryByteBuf,FireLeapPayload> CODEC = PacketCodec.tuple(
                PacketCodecs.VAR_INT,FireLeapPayload::entityId,net.minecraft.util.math.Vec3d.PACKET_CODEC,FireLeapPayload::from,
                net.minecraft.util.math.Vec3d.PACKET_CODEC,FireLeapPayload::to,PacketCodecs.BOOLEAN,FireLeapPayload::active,FireLeapPayload::new);
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }
    /** A one-off Fire spell moment (burst, landing, blast) for the client's block-fire visuals; see BlockFireEvents. */
    public record BlockFirePayload(int kind, int entity, net.minecraft.util.math.Vec3d pos, net.minecraft.util.math.Vec3d dir,
            net.minecraft.util.math.Vec3d aux, float value) implements CustomPayload {
        public static final Id<BlockFirePayload> ID = new Id<>(Identifier.of(ElementalWandsMod.MOD_ID,"block_fire"));
        public static final PacketCodec<RegistryByteBuf,BlockFirePayload> CODEC = PacketCodec.tuple(
                PacketCodecs.VAR_INT,BlockFirePayload::kind,PacketCodecs.VAR_INT,BlockFirePayload::entity,
                net.minecraft.util.math.Vec3d.PACKET_CODEC,BlockFirePayload::pos,net.minecraft.util.math.Vec3d.PACKET_CODEC,BlockFirePayload::dir,
                net.minecraft.util.math.Vec3d.PACKET_CODEC,BlockFirePayload::aux,PacketCodecs.FLOAT,BlockFirePayload::value,BlockFirePayload::new);
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }
    /** A one-off Wind spell moment (dash, launch, landing) for the client's block-wind visuals; see BlockWindEvents. */
    public record BlockWindPayload(int kind, int entity, net.minecraft.util.math.Vec3d pos, net.minecraft.util.math.Vec3d dir,
            float value) implements CustomPayload {
        public static final Id<BlockWindPayload> ID = new Id<>(Identifier.of(ElementalWandsMod.MOD_ID,"block_wind"));
        public static final PacketCodec<RegistryByteBuf,BlockWindPayload> CODEC = PacketCodec.tuple(
                PacketCodecs.VAR_INT,BlockWindPayload::kind,PacketCodecs.VAR_INT,BlockWindPayload::entity,
                net.minecraft.util.math.Vec3d.PACKET_CODEC,BlockWindPayload::pos,net.minecraft.util.math.Vec3d.PACKET_CODEC,BlockWindPayload::dir,
                PacketCodecs.FLOAT,BlockWindPayload::value,BlockWindPayload::new);
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }
    /** A one-off Nature spell moment (a planting, a shot, a heal, a bloom) for the block-nature visuals; see BlockNatureEvents. */
    public record BlockNaturePayload(int kind, int entity, net.minecraft.util.math.Vec3d pos, net.minecraft.util.math.Vec3d dir,
            float value) implements CustomPayload {
        public static final Id<BlockNaturePayload> ID = new Id<>(Identifier.of(ElementalWandsMod.MOD_ID,"block_nature"));
        public static final PacketCodec<RegistryByteBuf,BlockNaturePayload> CODEC = PacketCodec.tuple(
                PacketCodecs.VAR_INT,BlockNaturePayload::kind,PacketCodecs.VAR_INT,BlockNaturePayload::entity,
                net.minecraft.util.math.Vec3d.PACKET_CODEC,BlockNaturePayload::pos,net.minecraft.util.math.Vec3d.PACKET_CODEC,BlockNaturePayload::dir,
                PacketCodecs.FLOAT,BlockNaturePayload::value,BlockNaturePayload::new);
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }
    /** A one-off Space spell moment (a bolt hit, a teleport, a charge, a collapse) for the void-glass visuals; see BlockSpaceEvents. */
    public record BlockSpacePayload(int kind, int entity, net.minecraft.util.math.Vec3d pos, net.minecraft.util.math.Vec3d dir,
            float value) implements CustomPayload {
        public static final Id<BlockSpacePayload> ID = new Id<>(Identifier.of(ElementalWandsMod.MOD_ID,"block_space"));
        public static final PacketCodec<RegistryByteBuf,BlockSpacePayload> CODEC = PacketCodec.tuple(
                PacketCodecs.VAR_INT,BlockSpacePayload::kind,PacketCodecs.VAR_INT,BlockSpacePayload::entity,
                net.minecraft.util.math.Vec3d.PACKET_CODEC,BlockSpacePayload::pos,net.minecraft.util.math.Vec3d.PACKET_CODEC,BlockSpacePayload::dir,
                PacketCodecs.FLOAT,BlockSpacePayload::value,BlockSpacePayload::new);
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }
    /** The Necromancer's intro cinematic for this watcher: its first frame's world time and the circle it plays around; active=false ends it. */
    public record NecromancerIntroPayload(int bossId, long start, float yaw, net.minecraft.util.math.Vec3d centre, boolean active) implements CustomPayload {
        public static final Id<NecromancerIntroPayload> ID = new Id<>(Identifier.of(ElementalWandsMod.MOD_ID,"necromancer_intro"));
        public static final PacketCodec<RegistryByteBuf,NecromancerIntroPayload> CODEC = PacketCodec.tuple(
                PacketCodecs.VAR_INT,NecromancerIntroPayload::bossId,PacketCodecs.VAR_LONG,NecromancerIntroPayload::start,
                PacketCodecs.FLOAT,NecromancerIntroPayload::yaw,net.minecraft.util.math.Vec3d.PACKET_CODEC,NecromancerIntroPayload::centre,
                PacketCodecs.BOOLEAN,NecromancerIntroPayload::active,NecromancerIntroPayload::new);
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }
    /** The Necromancer's transformation cinematic for this watcher: its first frame's world time and the landing spot it plays around; active=false ends it. */
    public record NecromancerTransformPayload(int bossId, long start, float yaw, net.minecraft.util.math.Vec3d centre, boolean active) implements CustomPayload {
        public static final Id<NecromancerTransformPayload> ID = new Id<>(Identifier.of(ElementalWandsMod.MOD_ID,"necromancer_transform"));
        public static final PacketCodec<RegistryByteBuf,NecromancerTransformPayload> CODEC = PacketCodec.tuple(
                PacketCodecs.VAR_INT,NecromancerTransformPayload::bossId,PacketCodecs.VAR_LONG,NecromancerTransformPayload::start,
                PacketCodecs.FLOAT,NecromancerTransformPayload::yaw,net.minecraft.util.math.Vec3d.PACKET_CODEC,NecromancerTransformPayload::centre,
                PacketCodecs.BOOLEAN,NecromancerTransformPayload::active,NecromancerTransformPayload::new);
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }
    public record NecromancerIntroSkipPayload() implements CustomPayload {
        public static final NecromancerIntroSkipPayload INSTANCE = new NecromancerIntroSkipPayload();
        public static final Id<NecromancerIntroSkipPayload> ID = new Id<>(Identifier.of(ElementalWandsMod.MOD_ID,"necromancer_intro_skip"));
        public static final PacketCodec<RegistryByteBuf,NecromancerIntroSkipPayload> CODEC = PacketCodec.unit(INSTANCE);
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }
    /**
     * The Guardian's intro cinematic for this watcher: its first frame's world time, the Guardian's
     * place and facing, and who holds the heart out and where; active=false ends it.
     */
    public record GuardianIntroPayload(int guardianId, long start, float yaw, net.minecraft.util.math.Vec3d centre, boolean active) implements CustomPayload {
        public static final Id<GuardianIntroPayload> ID = new Id<>(Identifier.of(ElementalWandsMod.MOD_ID,"guardian_intro"));
        public static final PacketCodec<RegistryByteBuf,GuardianIntroPayload> CODEC = PacketCodec.tuple(
                PacketCodecs.VAR_INT,GuardianIntroPayload::guardianId,PacketCodecs.VAR_LONG,GuardianIntroPayload::start,
                PacketCodecs.FLOAT,GuardianIntroPayload::yaw,net.minecraft.util.math.Vec3d.PACKET_CODEC,GuardianIntroPayload::centre,
                PacketCodecs.BOOLEAN,GuardianIntroPayload::active,GuardianIntroPayload::new);
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }
    /**
     * The Storm Roc's intro for this player: where they stand at the gong and which way they face
     * (the aerie half of the scene is laid out from there), and the summit slot's centre (the other
     * half); active=false ends it.
     */
    /** Starts (or ends) the Storm Roc intro on a client; landing names the element's version of the scene ("" for the plain crash). */
    /** Starts (or ends) the Storm Roc intro: where it begins at the aerie, the summit slot, the turn that puts its summit half at this player's place in the arrival line, and the landing it plays. */
    public record StormRocIntroPayload(boolean active, net.minecraft.util.math.Vec3d aerie, float aerieYaw, BlockPos summit, float summitTurn, String landing) implements CustomPayload {
        public static final Id<StormRocIntroPayload> ID = new Id<>(Identifier.of(ElementalWandsMod.MOD_ID,"storm_roc_intro"));
        public static final PacketCodec<RegistryByteBuf,StormRocIntroPayload> CODEC = PacketCodec.tuple(
                PacketCodecs.BOOLEAN,StormRocIntroPayload::active,net.minecraft.util.math.Vec3d.PACKET_CODEC,StormRocIntroPayload::aerie,
                PacketCodecs.FLOAT,StormRocIntroPayload::aerieYaw,BlockPos.PACKET_CODEC,StormRocIntroPayload::summit,
                PacketCodecs.FLOAT,StormRocIntroPayload::summitTurn,PacketCodecs.STRING,StormRocIntroPayload::landing,StormRocIntroPayload::new);
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }
    public record StormRocIntroSkipPayload() implements CustomPayload {
        public static final StormRocIntroSkipPayload INSTANCE = new StormRocIntroSkipPayload();
        public static final Id<StormRocIntroSkipPayload> ID = new Id<>(Identifier.of(ElementalWandsMod.MOD_ID,"storm_roc_intro_skip"));
        public static final PacketCodec<RegistryByteBuf,StormRocIntroSkipPayload> CODEC = PacketCodec.unit(INSTANCE);
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }
    /** The client's Storm Roc intro is inside the storm cloud: the move into the sky realm can't be seen. */
    public record StormRocIntroCloudPayload() implements CustomPayload {
        public static final StormRocIntroCloudPayload INSTANCE = new StormRocIntroCloudPayload();
        public static final Id<StormRocIntroCloudPayload> ID = new Id<>(Identifier.of(ElementalWandsMod.MOD_ID,"storm_roc_intro_cloud"));
        public static final PacketCodec<RegistryByteBuf,StormRocIntroCloudPayload> CODEC = PacketCodec.unit(INSTANCE);
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }
    /** The client's Storm Roc intro has ended on the summit: the player is on their feet facing it. */
    public record StormRocIntroLandedPayload() implements CustomPayload {
        public static final StormRocIntroLandedPayload INSTANCE = new StormRocIntroLandedPayload();
        public static final Id<StormRocIntroLandedPayload> ID = new Id<>(Identifier.of(ElementalWandsMod.MOD_ID,"storm_roc_intro_landed"));
        public static final PacketCodec<RegistryByteBuf,StormRocIntroLandedPayload> CODEC = PacketCodec.unit(INSTANCE);
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }
    /** The Pyre King's intro starts (or, inactive, lets go) for this client: the king, the tick its first frame plays, and the hall's centre. */
    public record PyreKingIntroPayload(int kingId, long start, BlockPos centre, boolean active) implements CustomPayload {
        public static final Id<PyreKingIntroPayload> ID = new Id<>(Identifier.of(ElementalWandsMod.MOD_ID,"pyre_king_intro"));
        public static final PacketCodec<RegistryByteBuf,PyreKingIntroPayload> CODEC = PacketCodec.tuple(
                PacketCodecs.VAR_INT,PyreKingIntroPayload::kingId,PacketCodecs.VAR_LONG,PyreKingIntroPayload::start,
                BlockPos.PACKET_CODEC,PyreKingIntroPayload::centre,PacketCodecs.BOOLEAN,PyreKingIntroPayload::active,PyreKingIntroPayload::new);
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }
    public record PyreKingIntroSkipPayload() implements CustomPayload {
        public static final PyreKingIntroSkipPayload INSTANCE = new PyreKingIntroSkipPayload();
        public static final Id<PyreKingIntroSkipPayload> ID = new Id<>(Identifier.of(ElementalWandsMod.MOD_ID,"pyre_king_intro_skip"));
        public static final PacketCodec<RegistryByteBuf,PyreKingIntroSkipPayload> CODEC = PacketCodec.unit(INSTANCE);
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }
    public record GuardianIntroSkipPayload() implements CustomPayload {
        public static final GuardianIntroSkipPayload INSTANCE = new GuardianIntroSkipPayload();
        public static final Id<GuardianIntroSkipPayload> ID = new Id<>(Identifier.of(ElementalWandsMod.MOD_ID,"guardian_intro_skip"));
        public static final PacketCodec<RegistryByteBuf,GuardianIntroSkipPayload> CODEC = PacketCodec.unit(INSTANCE);
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }
    /**
     * One tick of the core pulse's pull, added to the receiving player's own velocity so their
     * movement input still counts (a velocity packet would replace it). The server decides who is
     * pulled and how hard; the client only scales it to its air control while airborne.
     */
    public record GuardianPullPayload(float x, float z) implements CustomPayload {
        public static final Id<GuardianPullPayload> ID = new Id<>(Identifier.of(ElementalWandsMod.MOD_ID,"guardian_pull"));
        public static final PacketCodec<RegistryByteBuf,GuardianPullPayload> CODEC = PacketCodec.tuple(
                PacketCodecs.FLOAT,GuardianPullPayload::x,PacketCodecs.FLOAT,GuardianPullPayload::z,GuardianPullPayload::new);
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }
    public record StoneMotionPayload(int entityId, float yaw, float speed, int mode) implements CustomPayload {
        public static final Id<StoneMotionPayload> ID = new Id<>(Identifier.of(ElementalWandsMod.MOD_ID,"stone_motion"));
        public static final PacketCodec<RegistryByteBuf,StoneMotionPayload> CODEC = PacketCodec.tuple(
                PacketCodecs.VAR_INT,StoneMotionPayload::entityId,PacketCodecs.FLOAT,StoneMotionPayload::yaw,
                PacketCodecs.FLOAT,StoneMotionPayload::speed,PacketCodecs.VAR_INT,StoneMotionPayload::mode,StoneMotionPayload::new);
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }
    public record ReleaseSpellPayload() implements CustomPayload {
        public static final ReleaseSpellPayload INSTANCE = new ReleaseSpellPayload();
        public static final Id<ReleaseSpellPayload> ID = new Id<>(Identifier.of(ElementalWandsMod.MOD_ID,"release_spell"));
        public static final PacketCodec<RegistryByteBuf,ReleaseSpellPayload> CODEC = PacketCodec.unit(INSTANCE);
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }
    public record CastSlotPayload(int slot, boolean deliberate) implements CustomPayload {
        public CastSlotPayload(int slot) { this(slot, true); }
        public static final Id<CastSlotPayload> ID = new Id<>(Identifier.of(ElementalWandsMod.MOD_ID, "cast_slot"));
        public static final PacketCodec<RegistryByteBuf, CastSlotPayload> CODEC = PacketCodec.tuple(PacketCodecs.VAR_INT, CastSlotPayload::slot, PacketCodecs.BOOLEAN, CastSlotPayload::deliberate, CastSlotPayload::new);
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }
    public record HubActionPayload(String action, String affinity, int slot, String value) implements CustomPayload {
        public static final Id<HubActionPayload> ID = new Id<>(Identifier.of(ElementalWandsMod.MOD_ID, "hub_action"));
        public static final PacketCodec<RegistryByteBuf, HubActionPayload> CODEC = PacketCodec.tuple(
                PacketCodecs.string(32), HubActionPayload::action, PacketCodecs.string(16), HubActionPayload::affinity,
                PacketCodecs.VAR_INT, HubActionPayload::slot, PacketCodecs.string(64), HubActionPayload::value, HubActionPayload::new);
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }
    public static void welcomeIfNeeded(ServerPlayerEntity player) {
        if (!player.getAttachedOrElse(EWAttachments.WELCOME_SEEN, false)) ServerPlayNetworking.send(player, WelcomePayload.INSTANCE);
    }
    public record WelcomePayload() implements CustomPayload {
        public static final WelcomePayload INSTANCE = new WelcomePayload();
        public static final Id<WelcomePayload> ID = new Id<>(Identifier.of(ElementalWandsMod.MOD_ID, "welcome"));
        public static final PacketCodec<RegistryByteBuf, WelcomePayload> CODEC = PacketCodec.unit(INSTANCE);
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }
    /** An element reached a new level: the levelling player's client shows its banner. Display only. */
    public record LevelUpPayload(String affinity, int level) implements CustomPayload {
        public static final Id<LevelUpPayload> ID = new Id<>(Identifier.of(ElementalWandsMod.MOD_ID, "level_up"));
        public static final PacketCodec<RegistryByteBuf, LevelUpPayload> CODEC = PacketCodec.tuple(
                PacketCodecs.STRING, LevelUpPayload::affinity, PacketCodecs.VAR_INT, LevelUpPayload::level, LevelUpPayload::new);
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }
    public record HubFeedbackPayload(boolean open, String message) implements CustomPayload {
        public static final Id<HubFeedbackPayload> ID = new Id<>(Identifier.of(ElementalWandsMod.MOD_ID, "hub_feedback"));
        public static final PacketCodec<RegistryByteBuf, HubFeedbackPayload> CODEC = PacketCodec.tuple(
                PacketCodecs.BOOLEAN, HubFeedbackPayload::open, PacketCodecs.STRING, HubFeedbackPayload::message, HubFeedbackPayload::new);
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    /** S2C packet naming the enemy the receiving player's flowers aim at for the next {@code ticks}. */
    public record SyncSeedMarkPayload(int entityId, int ticks) implements CustomPayload {
        public static final Id<SyncSeedMarkPayload> ID = new Id<>(Identifier.of(ElementalWandsMod.MOD_ID, "sync_seed_mark"));
        public static final PacketCodec<RegistryByteBuf, SyncSeedMarkPayload> CODEC = PacketCodec.tuple(
                PacketCodecs.INTEGER, SyncSeedMarkPayload::entityId, PacketCodecs.INTEGER, SyncSeedMarkPayload::ticks,
                SyncSeedMarkPayload::new);
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    /** S2C packet carrying one visible entity's current Entangle stack count. */
    public record SyncEntangleStacksPayload(int entityId, int stacks, int rootVisualTicks)
            implements CustomPayload {
        public static final Id<SyncEntangleStacksPayload> ID = new Id<>(
                Identifier.of(ElementalWandsMod.MOD_ID, "sync_entangle_stacks"));
        public static final PacketCodec<RegistryByteBuf, SyncEntangleStacksPayload> CODEC =
                PacketCodec.tuple(
                        PacketCodecs.INTEGER, SyncEntangleStacksPayload::entityId,
                        PacketCodecs.INTEGER, SyncEntangleStacksPayload::stacks,
                        PacketCodecs.INTEGER, SyncEntangleStacksPayload::rootVisualTicks,
                        SyncEntangleStacksPayload::new);

        @Override
        public Id<? extends CustomPayload> getId() { return ID; }
    }
}
