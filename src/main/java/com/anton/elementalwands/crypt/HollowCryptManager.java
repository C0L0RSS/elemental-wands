package com.anton.elementalwands.crypt;

import com.anton.elementalwands.ElementalWandsMod;
import com.anton.elementalwands.arena.GuardianArenaJournal.Point;
import com.anton.elementalwands.entity.necromancer.NecromancerEntity;
import com.anton.elementalwands.registry.ModEntities;
import com.anton.elementalwands.registry.ModSounds;
import com.anton.elementalwands.util.SpellBooks;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import com.anton.elementalwands.party.PartyLine;
import com.anton.elementalwands.party.BossAdmission;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.zip.CRC32;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.BlockItem;
import net.minecraft.item.BoneMealItem;
import net.minecraft.item.BucketItem;
import net.minecraft.item.FireChargeItem;
import net.minecraft.item.FlintAndSteelItem;
import net.minecraft.item.Item;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.structure.StructurePlacementData;
import net.minecraft.structure.StructureTemplate;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import net.minecraft.util.WorldSavePath;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Difficulty;
import net.minecraft.world.GameMode;
import net.minecraft.world.Heightmap;
import net.minecraft.world.World;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The Hollow Crypt. Lays out the clearing in a slot, moves players in and out with journaled
 * return points and keeps fighters inside the clearing. Walking into a graveyard mausoleum's
 * veil seals the nearby group into a fight: the fallen watch as spectators, a wipe makes the boss vanish and sends
 * everyone back with their belongings, and a victory fills the graveyard's reward chests.
 */
public final class HollowCryptManager {
    private static final Logger LOG = LoggerFactory.getLogger("elementalwands-crypt");
    private static final Gson JSON = new GsonBuilder().setPrettyPrinting().create();

    static final class State {
        int version = 1;
        /** Bumped when the layout changes, which moves every slot to untouched ground. */
        int generation;
        String layout = "";
        List<Integer> built = new ArrayList<>();
        /** Where each player entered from; the crypt always sends them back here. */
        Map<String, Point> returns = new LinkedHashMap<>();
        /** Game modes to restore for players made spectators by a fight. */
        Map<String, String> modes = new LinkedHashMap<>();
        /** Fights in progress, by slot. A restart cancels them and sends everyone home. */
        Map<String, Fight> fights = new LinkedHashMap<>();
        /** Graveyards that have been won, by {@link #siteKey}. */
        Map<String, Site> sites = new LinkedHashMap<>();
    }

    static final class Fight {
        /** The graveyard whose mausoleum (or old headstone) started it; null for an operator summon. */
        String site;
        /** Sealed when the fight begins. */
        List<String> roster = new ArrayList<>();
        List<String> standing = new ArrayList<>();
        /** A party fight wipes when nobody is left standing; an empty operator summon never does. */
        boolean party;
        String boss;
        boolean won;
    }

    static final class Site {
        List<Long> chests = new ArrayList<>();
        /** Everyone who has won here; each may claim one spell book from the chests. */
        List<String> victors = new ArrayList<>();
    }

    private static final class Build {
        final int slot;
        final BlockPos centre;
        final List<Identifier> tiles = new ArrayList<>();
        final List<BlockPos> origins = new ArrayList<>();
        final Set<UUID> waiting = new LinkedHashSet<>();
        boolean ritual;
        int next;
        Build(int slot, BlockPos centre) { this.slot = slot; this.centre = centre; }
    }

    private static Path path;
    private static State state;
    private static String layout = "";
    private static final Map<Integer, Build> builds = new HashMap<>();
    private static boolean internalTeleport;
    /** Server tick at which a ritual slot's boss rises, and at which an ended fight sends its players home. */
    private static final Map<Integer, Integer> risings = new HashMap<>(), endings = new HashMap<>();
    /** Players whose respawn the crypt handles (spectate or go home), and whose belongings it carries over. */
    private static final Set<UUID> respawns = new LinkedHashSet<>(), joins = new LinkedHashSet<>(), kept = new HashSet<>();
    /** The last server tick each player touched a mausoleum veil. */
    private static final Map<UUID, Integer> veilTouches = new HashMap<>();
    private static final int RISE_DELAY = 40, VICTORY_DELAY = 200, WIPE_DELAY = 60, RITUAL_RADIUS = 16, VEIL_REPEAT = 40;

    private HollowCryptManager() {}

    public static boolean hasTrailVictory(String id) {
        return state != null && state.sites.values().stream().anyMatch(site -> site.victors.contains(id));
    }

    /** Whether a graveyard won here (its mausoleum, the site's key) lies within {@code reach} blocks of {@code pos}. */
    public static boolean wonNear(ServerWorld world, BlockPos pos, int reach) {
        if (state == null) return false;
        String dimension = world.getRegistryKey().getValue() + "|";
        for (String key : state.sites.keySet())
            if (key.startsWith(dimension) && sitePosition(key).getSquaredDistance(pos) <= (double) reach * reach) return true;
        return false;
    }

    public static void init() {
        ServerLifecycleEvents.SERVER_STARTED.register(HollowCryptManager::load);
        ServerLifecycleEvents.END_DATA_PACK_RELOAD.register((server, resources, success) -> layout = fingerprint(server));
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            state = null; path = null; builds.clear(); risings.clear(); endings.clear(); respawns.clear(); joins.clear(); kept.clear();
            veilTouches.clear();
        });
        ServerTickEvents.END_SERVER_TICK.register(HollowCryptManager::tick);
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (state == null) return;
            if (entity instanceof NecromancerEntity boss) victory(boss);
            else if (entity instanceof ServerPlayerEntity player) {
                abandon(player);
                if (fightOf(player) != null) eliminate(player, "You fell. You can watch the rest of the fight.");
            }
        });
        ServerPlayerEvents.COPY_FROM.register((oldPlayer, newPlayer, alive) -> {
            // The set is lost on a restart; the body still lying in the realm is what survives a quit from the death screen.
            if (alive || !kept.remove(oldPlayer.getUuid()) && !inRealm(oldPlayer)) return;
            newPlayer.getInventory().clone(oldPlayer.getInventory());
            newPlayer.experienceLevel = oldPlayer.experienceLevel;
            newPlayer.totalExperience = oldPlayer.totalExperience;
            newPlayer.experienceProgress = oldPlayer.experienceProgress;
        });
        ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> {
            // Only a death in the crypt or in a fight: a return point alone must not pull a later death elsewhere back to it.
            // Wait a tick: the connection still points at the dead player at this moment.
            if (!alive && state != null && (rosterOf(newPlayer) != null || inRealm(oldPlayer)))
                respawns.add(newPlayer.getUuid());
        });
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            veilTouches.remove(handler.getPlayer().getUuid());
            if (state == null) return;
            abandon(handler.getPlayer());
            if (fightOf(handler.getPlayer()) != null) eliminate(handler.getPlayer(), null);
        });
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> server.execute(() -> {
            if (state != null) joins.add(handler.getPlayer().getUuid());
        }));
        UseBlockCallback.EVENT.register((player, world, hand, hit) -> {
            if (hand != Hand.MAIN_HAND || !(world instanceof ServerWorld server) || !(player instanceof ServerPlayerEntity caller)
                    || world.getRegistryKey() == HollowCryptRealm.WORLD || state == null) return ActionResult.PASS;
            if (claimBook(caller, server, hit)) return ActionResult.SUCCESS;
            BlockPos skull = headstone(world, hit.getBlockPos());
            if (skull == null) return ActionResult.PASS;
            caller.sendMessage(Text.literal(ritual(caller, new Entrance(skull, new Vec3d(skull.getX() + .5, skull.getY() + .5, skull.getZ() + 1.5), null, 0))), true);
            return ActionResult.SUCCESS;
        });
        PlayerBlockBreakEvents.BEFORE.register((world, player, pos, block, entity) -> !restricted(world, player));
        UseBlockCallback.EVENT.register((player, world, hand, hit) -> {
            Item item = player.getStackInHand(hand).getItem();
            return restricted(world, player) && (item instanceof BlockItem || item instanceof BucketItem || item instanceof FlintAndSteelItem
                    || item instanceof FireChargeItem || item instanceof BoneMealItem) ? ActionResult.FAIL : ActionResult.PASS;
        });
    }

    // ------------------------------------------------------------------ rules other systems ask

    public static boolean inRealm(Entity entity) { return entity.getEntityWorld().getRegistryKey() == HollowCryptRealm.WORLD; }

    private static boolean restricted(World world, PlayerEntity player) {
        return world.getRegistryKey() == HollowCryptRealm.WORLD && !player.isCreative();
    }

    /** Nothing drops in the crypt: the respawned player gets their inventory and experience back. */
    public static boolean keepsBelongings(PlayerEntity player) {
        if (!(player instanceof ServerPlayerEntity) || !inRealm(player)) return false;
        kept.add(player.getUuid());
        return true;
    }

    /**
     * Every player teleport (spells, pearls, commands, portals, spectator jumps) stays inside the
     * clearing and never crosses into or out of the realm; only the crypt's own moves do that.
     * Fallen players watching a fight may roam the slot but not leave it.
     */
    public static boolean canTeleport(PlayerEntity player, ServerWorld destination, Vec3d target) {
        if (internalTeleport) return true;
        boolean from = inRealm(player), to = destination.getRegistryKey() == HollowCryptRealm.WORLD;
        if (state != null && state.modes.containsKey(player.getUuidAsString()) && from)
            return to && HollowCryptRealm.footprint(HollowCryptRealm.nearestCentre(player.getEntityPos())).contains(target);
        if (player.isCreative() || player.isSpectator()) return true;
        if (!from && !to) return true;
        return from && to && HollowCryptRealm.inPlay(HollowCryptRealm.nearestCentre(player.getEntityPos()), target, .4);
    }

    // ------------------------------------------------------------------ graveyard ritual

    /**
     * Where a ritual starts: the site that keys the graveyard's rewards, where its effects play,
     * and for the mausoleum the court before its steps, where anyone taken from the doorway is
     * sent back so they don't walk straight into the veil again.
     */
    private record Entrance(BlockPos site, Vec3d focus, Vec3d court, float courtYaw) {}

    /**
     * A player walked into the mausoleum's veil: the ritual starts once, as a right-click on the
     * old headstone did. Standing in the veil while the slot is laid out does nothing more, and a
     * refusal (such as a full crypt) repeats only after the player has stepped out for a moment.
     */
    public static void enterVeil(ServerPlayerEntity player, BlockPos anchor, Direction facing) {
        if (state == null || player.isSpectator() || inRealm(player) || rosterOf(player) != null || pending(player.getUuid())) return;
        int now = player.getEntityWorld().getServer().getTicks();
        Integer last = veilTouches.put(player.getUuid(), now);
        if (last != null && now - last < VEIL_REPEAT) return;
        // The doorway is a little farther from the yard's arrival point than the map's discovery radius.
        com.anton.elementalwands.world.BossTrail.entered(player, com.anton.elementalwands.world.TrailSite.GRAVEYARD, anchor);
        Vec3d court = Vec3d.ofBottomCenter(anchor.offset(facing, 6).down());
        Entrance entrance = new Entrance(anchor, MausoleumVeilBlock.eye(anchor, facing), court, facing.getOpposite().getPositiveHorizontalDegrees());
        player.sendMessage(Text.literal(ritual(player, entrance)), true);
    }

    /**
     * The old graveyard's headstone altar, kept for graveyards generated before the mausoleum. It
     * is recognised by its blocks, so natural, /place'd and rebuilt copies all work in any
     * rotation: a skeleton skull on two carved deepslate blocks, the lower one flanked by more
     * carving, on a polished deepslate plinth. Returns the skull, or null.
     */
    static BlockPos headstone(World world, BlockPos clicked) {
        BlockState state = world.getBlockState(clicked);
        if (!state.isOf(Blocks.CHISELED_DEEPSLATE) && !state.isOf(Blocks.SKELETON_SKULL) && !state.isOf(Blocks.POLISHED_DEEPSLATE)) return null;
        for (BlockPos skull : BlockPos.iterate(clicked.add(-1, 0, -1), clicked.add(1, 2, 1))) {
            if (!world.getBlockState(skull).isOf(Blocks.SKELETON_SKULL)) continue;
            BlockPos upper = skull.down(), lower = skull.down(2);
            if (world.getBlockState(upper).isOf(Blocks.CHISELED_DEEPSLATE) && world.getBlockState(lower).isOf(Blocks.CHISELED_DEEPSLATE)
                    && (carved(world, lower.east()) && carved(world, lower.west()) || carved(world, lower.north()) && carved(world, lower.south()))
                    && world.getBlockState(skull.down(3)).isOf(Blocks.POLISHED_DEEPSLATE)) return skull.toImmutable();
        }
        return null;
    }

    private static boolean carved(World world, BlockPos pos) { return world.getBlockState(pos).isOf(Blocks.CHISELED_DEEPSLATE); }

    /**
     * The ritual seals every living player near the entrance into a fight in a free slot; the boss
     * rises shortly after. Anyone already sealed into a fight or waiting for a slot to open stays with it.
     */
    private static String ritual(ServerPlayerEntity caller, Entrance entrance) {
        BlockPos site = entrance.site();
        ServerWorld here = (ServerWorld) caller.getEntityWorld();
        ServerWorld realm = realm(here.getServer());
        if (realm == null || state == null) return "The grave is silent. (The crypt is unavailable; see the server log.)";
        // A held right-click repeats while the slot builds; a second fight would share the first one's party.
        if (enrolled(caller)) return "The grave is already dragging you under...";
        if (BossAdmission.reserved(caller)) return "Finish your current fight first.";
        refreshGeneration();
        int slot = freeSlot(realm);
        if (slot < 0) return "The crypt is full. Try again when a fight ends.";
        List<ServerPlayerEntity> group = here.getPlayers(p -> p.isAlive() && !p.isSpectator()
                && p.squaredDistanceTo(Vec3d.ofCenter(site)) <= RITUAL_RADIUS * RITUAL_RADIUS
                && !BossAdmission.reserved(p));
        Fight fight = new Fight();
        fight.site = siteKey(here, site);
        // Those taken from the doorway come back out to the court, side by side; the rest to where they stood.
        List<ServerPlayerEntity> doorway = group.stream().filter(p -> entrance.court() != null
                && p.getEntityPos().distanceTo(Vec3d.ofBottomCenter(site)) <= 3.5).toList();
        List<Vec3d> court = entrance.court() == null ? List.of() : PartyLine.spots(here, entrance.court(), entrance.courtYaw(), doorway.size());
        for (ServerPlayerEntity p : group) {
            int i = doorway.indexOf(p);
            state.returns.put(p.getUuidAsString(), i >= 0 ? new Point(here.getRegistryKey().getValue().toString(),
                    court.get(i).x, court.get(i).y, court.get(i).z, entrance.courtYaw(), 0) : point(p));
            if (!p.isCreative()) fight.roster.add(p.getUuidAsString());
        }
        fight.standing.addAll(fight.roster);
        fight.party = !fight.roster.isEmpty();
        state.fights.put(String.valueOf(slot), fight);
        if (!persist()) { state.fights.remove(String.valueOf(slot)); return "The grave is silent. (Could not record return points.)"; }
        Vec3d focus = entrance.focus();
        here.playSound(null, focus.x, focus.y, focus.z, ModSounds.WORLD_CRYPT_RITUAL_RUMBLE, SoundCategory.HOSTILE, 1.4f, 0.92f);
        here.playSound(null, focus.x, focus.y, focus.z, ModSounds.WORLD_CRYPT_RITUAL_SOULS, SoundCategory.HOSTILE, 2f, 0.94f);
        here.spawnParticles(ParticleTypes.SOUL, focus.x, focus.y, focus.z, 60, 1.5, .6, 1.5, .03);
        for (ServerPlayerEntity p : group) p.addStatusEffect(new StatusEffectInstance(StatusEffects.BLINDNESS, 50, 0, false, false));
        if (ready(slot)) {
            arriveAll(group, realm, slot);
            risings.put(slot, here.getServer().getTicks() + RISE_DELAY);
        } else {
            Build build = build(realm, slot);
            build.ritual = true;
            group.forEach(p -> build.waiting.add(p.getUuid()));
        }
        return "The grave drags " + (group.size() == 1 ? "you" : group.size() + " of you") + " under...";
    }

    /** A slot with no fight, nothing building or pending, and nobody standing in it. */
    private static int freeSlot(ServerWorld realm) {
        for (int slot = 0; slot < HollowCryptRealm.SLOTS; slot++) {
            if (state.fights.containsKey(String.valueOf(slot)) || builds.containsKey(slot) || risings.containsKey(slot) || endings.containsKey(slot)) continue;
            var area = HollowCryptRealm.footprint(HollowCryptRealm.centre(state.generation, slot));
            if (realm.getPlayers(p -> !p.isSpectator() && area.contains(p.getEntityPos())).isEmpty()) return slot;
        }
        return -1;
    }

    public static boolean enrolled(ServerPlayerEntity player) {
        return rosterOf(player) != null || pending(player.getUuid());
    }

    /** Waiting to be taken into a slot that is still building. */
    private static boolean pending(UUID id) {
        for (Build build : builds.values()) if (build.waiting.contains(id)) return true;
        return false;
    }

    /**
     * A player who dies or leaves before their slot opens never went in: they drop out of the
     * waiting fight, and a return point recorded outside the crypt is forgotten.
     */
    private static void abandon(ServerPlayerEntity player) {
        boolean waited = false;
        for (Build build : builds.values()) {
            if (!build.waiting.remove(player.getUuid())) continue;
            waited = true;
            Fight fight = build.ritual ? state.fights.get(String.valueOf(build.slot)) : null;
            if (fight != null) {
                fight.roster.remove(player.getUuidAsString());
                fight.standing.remove(player.getUuidAsString());
            }
        }
        if (!waited) return;
        if (!inRealm(player)) state.returns.remove(player.getUuidAsString());
        persist();
    }

    private static String siteKey(ServerWorld world, BlockPos skull) {
        return world.getRegistryKey().getValue() + "|" + skull.getX() + "|" + skull.getY() + "|" + skull.getZ();
    }

    // ------------------------------------------------------------------ fights

    private static Integer slotOf(Fight fight) {
        for (var entry : state.fights.entrySet()) if (entry.getValue() == fight) return Integer.valueOf(entry.getKey());
        return null;
    }

    /** The fight a player is still standing in, if any. */
    private static Fight fightOf(PlayerEntity player) {
        for (Fight fight : state.fights.values()) if (fight.standing.contains(player.getUuidAsString())) return fight;
        return null;
    }

    /** The fight a player was sealed into, standing or fallen, if it has not ended. */
    private static Fight rosterOf(PlayerEntity player) {
        if (state == null) return null;
        for (var entry : state.fights.entrySet())
            if (entry.getValue().roster.contains(player.getUuidAsString()) && !endings.containsKey(Integer.valueOf(entry.getKey()))) return entry.getValue();
        return null;
    }

    public static boolean spectatorViewer(NecromancerEntity boss, ServerPlayerEntity player) {
        Fight fight = rosterOf(player);
        return fight != null && boss.getUuidAsString().equals(fight.boss) && !fight.standing.contains(player.getUuidAsString());
    }

    private static void eliminate(ServerPlayerEntity player, String message) {
        Fight fight = fightOf(player);
        if (fight == null) return;
        fight.standing.remove(player.getUuidAsString());
        persist();
        // The last to fall hears about the wipe instead.
        if (message != null && !fight.standing.isEmpty()) player.sendMessage(Text.literal(message), false);
    }

    private static void victory(NecromancerEntity boss) {
        for (var entry : state.fights.entrySet()) {
            Fight fight = entry.getValue();
            if (fight.won || !boss.getUuidAsString().equals(fight.boss)) continue;
            int slot = Integer.parseInt(entry.getKey());
            fight.won = true;
            MinecraftServer server = boss.getEntityWorld().getServer();
            String reward = fight.site == null ? "" : reward(server, fight);
            if (persist() && fight.site != null) com.anton.elementalwands.world.BossTrail.victory(server, fight.roster, com.anton.elementalwands.world.TrailSite.GRAVEYARD, sitePosition(fight.site));
            endings.put(slot, server.getTicks() + VICTORY_DELAY);
            tell(fight, server, "The Hollow Necromancer is destroyed. The crypt releases you in 10 seconds." + reward);
            return;
        }
    }

    private static BlockPos sitePosition(String site) {
        String[] parts = site.split("\\|");
        return new BlockPos(Integer.parseInt(parts[1]), Integer.parseInt(parts[2]), Integer.parseInt(parts[3]));
    }

    /** Victory at a graveyard: fill its chests the first time, and let every victor claim a book there. */
    private static String reward(MinecraftServer server, Fight fight) {
        String[] parts = fight.site.split("\\|");
        ServerWorld world = server.getWorld(RegistryKey.of(RegistryKeys.WORLD, Identifier.of(parts[0])));
        if (world == null) return "";
        BlockPos skull = sitePosition(fight.site);
        Site site = state.sites.computeIfAbsent(fight.site, key -> new Site());
        boolean first = site.chests.isEmpty();
        HollowCryptRewards.place(world, skull, site.chests);
        for (String id : fight.roster) if (!site.victors.contains(id)) site.victors.add(id);
        if (site.chests.isEmpty()) return "";
        return first ? " Reward chests wait at the graveyard." : " Open the graveyard's chests to claim your spell book.";
    }

    private static boolean claimBook(ServerPlayerEntity player, ServerWorld world, BlockHitResult hit) {
        for (var entry : state.sites.entrySet()) {
            Site site = entry.getValue();
            if (!site.victors.contains(player.getUuidAsString()) || !entry.getKey().startsWith(world.getRegistryKey().getValue() + "|")) continue;
            for (long recorded : site.chests) {
                BlockPos cell = BlockPos.fromLong(recorded);
                if (!SpellBooks.targetsChest(hit, cell)) continue;
                BlockPos skull = sitePosition(entry.getKey());
                return SpellBooks.recoverChest(world, hit, cell, HollowCryptRewards.chestState(skull, cell),
                        () -> SpellBooks.claim(player, "graveyard:" + entry.getKey(), "Your Hollow Crypt spell book is in your inventory. Right-click it for a free Basic or Technique spell."));
            }
        }
        return false;
    }

    /** Each tick: rise, drop the fallen, detect a wipe or a lost boss, and finish ended fights. */
    private static void tickFights(MinecraftServer server, ServerWorld realm) {
        int now = server.getTicks();
        risings.entrySet().removeIf(rise -> {
            if (now < rise.getValue()) return false;
            Fight fight = state.fights.get(String.valueOf(rise.getKey()));
            BlockPos centre = HollowCryptRealm.centre(state.generation, rise.getKey());
            NecromancerEntity boss = raise(realm, centre);
            if (fight != null && boss != null) {
                fight.boss = boss.getUuidAsString();
                persist();
                tell(fight, server, "The Hollow Necromancer rises from the grave.");
            }
            return true;
        });
        for (var entry : List.copyOf(state.fights.entrySet())) {
            int slot = Integer.parseInt(entry.getKey());
            Fight fight = entry.getValue();
            if (fight.boss == null || fight.won || endings.containsKey(slot)) continue;
            BlockPos centre = HollowCryptRealm.centre(state.generation, slot);
            var area = HollowCryptRealm.footprint(centre);
            for (String id : List.copyOf(fight.standing)) {
                ServerPlayerEntity p = server.getPlayerManager().getPlayer(UUID.fromString(id));
                if (p == null || !p.isAlive() || p.getEntityWorld() != realm || !area.contains(p.getEntityPos()) || p.isSpectator()) {
                    fight.standing.remove(id);
                    persist();
                }
            }
            Entity boss = realm.getEntity(UUID.fromString(fight.boss));
            if (fight.party && fight.standing.isEmpty()) {
                // A wipe: the boss vanishes, the clearing resets, and everyone goes back with their belongings.
                clearEntities(realm, centre);
                endings.put(slot, now + WIPE_DELAY);
                tell(fight, server, "The crypt swallows the Hollow Necromancer. You are cast back to the graveyard.");
            } else if (boss == null || !boss.isAlive() || realm.getDifficulty() == Difficulty.PEACEFUL) {
                clearEntities(realm, centre);
                endings.put(slot, now + WIPE_DELAY);
                tell(fight, server, "The fight is over. The crypt releases you.");
            }
        }
        endings.entrySet().removeIf(ending -> {
            if (now < ending.getValue()) return false;
            finish(server, realm, ending.getKey());
            return true;
        });
    }

    /** Sends everyone in the fight home and retires it; a lost fight also restores the clearing. */
    private static void finish(MinecraftServer server, ServerWorld realm, int slot) {
        Fight fight = state.fights.get(String.valueOf(slot));
        if (fight == null) return;
        Set<ServerPlayerEntity> members = members(fight, slot, server, realm);
        state.fights.remove(String.valueOf(slot));
        persist();
        var area = HollowCryptRealm.footprint(HollowCryptRealm.centre(state.generation, slot));
        for (ServerPlayerEntity p : members)
            // Offline or still on the death screen: handled on join or respawn. A wiped party is home
            // before its fight ends and may already be in a new one in another slot; that one keeps them.
            if (p.isAlive() && p.networkHandler.player == p && p.getEntityWorld() == realm && area.contains(p.getEntityPos())) leave(p);
        if (!fight.won) build(realm, slot);
    }

    /**
     * The sealed roster plus anyone else in the slot, such as Creative players the ritual
     * brought along or players who entered by command; a fight's end releases them all. Without a
     * realm, only the roster.
     */
    private static Set<ServerPlayerEntity> members(Fight fight, int slot, MinecraftServer server, ServerWorld realm) {
        Set<ServerPlayerEntity> members = new LinkedHashSet<>();
        for (String id : fight.roster) {
            ServerPlayerEntity p = server.getPlayerManager().getPlayer(UUID.fromString(id));
            if (p != null) members.add(p);
        }
        if (realm != null) {
            var area = HollowCryptRealm.footprint(HollowCryptRealm.centre(state.generation, slot));
            // Only those the crypt brought in (it recorded where they came from), not an operator who /tp'd in.
            members.addAll(realm.getPlayers(p -> area.contains(p.getEntityPos()) && state.returns.containsKey(p.getUuidAsString())));
        }
        return members;
    }

    /** Fallen fighters watch from above the clearing until the fight ends. */
    private static void spectate(ServerPlayerEntity player, int slot, ServerWorld realm) {
        if (!state.modes.containsKey(player.getUuidAsString()) && !player.isSpectator()) {
            state.modes.put(player.getUuidAsString(), player.interactionManager.getGameMode().getId());
            persist();
        }
        player.changeGameMode(GameMode.SPECTATOR);
        player.setCameraEntity(player);
        BlockPos centre = HollowCryptRealm.centre(state.generation, slot);
        transfer(player, realm, new Vec3d(centre.getX() + .5, HollowCryptRealm.SURFACE_Y + 14, centre.getZ() + 26.5), 180, 25);
        player.sendMessage(Text.literal("You are watching the fight. You will return with your belongings when it ends."), false);
    }

    /**
     * Respawned players go back into their fight as spectators, or to where they entered. Rejoining
     * players who are still in the realm do the same; a rejoin elsewhere is left alone.
     */
    private static void tickReturns(MinecraftServer server, ServerWorld realm) {
        for (Set<UUID> queue : List.of(respawns, joins)) for (UUID id : List.copyOf(queue)) {
            ServerPlayerEntity p = server.getPlayerManager().getPlayer(id);
            if (p == null) { queue.remove(id); continue; }
            if (!p.isAlive() || p.networkHandler.player != p) continue;
            queue.remove(id);
            if (queue == joins && !inRealm(p)) continue;
            Fight fight = rosterOf(p);
            Integer slot = fight == null ? null : slotOf(fight);
            if (slot != null) { fight.standing.remove(p.getUuidAsString()); spectate(p, slot, realm); }
            else if (state.modes.containsKey(id.toString()) || !p.isCreative() && state.returns.containsKey(id.toString())) sendHome(p);
        }
        // Watchers stay above their own clearing.
        for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
            if (!state.modes.containsKey(p.getUuidAsString()) || !p.isAlive()) continue;
            Fight fight = rosterOf(p);
            Integer slot = fight == null ? null : slotOf(fight);
            if (slot == null) continue;
            var area = HollowCryptRealm.footprint(HollowCryptRealm.centre(state.generation, slot));
            if (p.getEntityWorld() != realm || !area.contains(p.getEntityPos())) spectate(p, slot, realm);
        }
    }

    // ------------------------------------------------------------------ moving players

    /** Back to the recorded entry point (or world spawn), restoring any game mode the crypt changed. */
    private static String sendHome(ServerPlayerEntity player) {
        MinecraftServer server = player.getEntityWorld().getServer();
        String id = player.getUuidAsString();
        Point point = state.returns.get(id);
        ServerWorld world = point == null ? null : server.getWorld(RegistryKey.of(RegistryKeys.WORLD, Identifier.of(point.dimension())));
        Vec3d destination = world == null || world.getRegistryKey() == HollowCryptRealm.WORLD ? null
                : new Vec3d(point.x(), point.y(), point.z());
        boolean moved;
        if (destination != null) {
            moved = transfer(player, world, destination, point.yaw(), point.pitch());
        } else {
            ServerWorld spawn = server.getSpawnWorld();
            BlockPos pos = server.getSpawnPoint().getPos();
            spawn.getChunk(pos.getX() >> 4, pos.getZ() >> 4);
            int y = spawn.getTopY(Heightmap.Type.MOTION_BLOCKING, pos.getX(), pos.getZ());
            moved = transfer(player, spawn, new Vec3d(pos.getX() + .5, y, pos.getZ() + .5), server.getSpawnPoint().yaw(), 0);
        }
        if (!moved) return "The return teleport failed. Your return record is still available.";
        String mode = state.modes.get(id);
        if (mode != null) {
            player.setCameraEntity(player);
            player.changeGameMode(GameMode.byId(mode, GameMode.SURVIVAL));
        }
        // The player file must reflect the trip and original game mode before the journal forgets either.
        server.getPlayerManager().saveAllPlayerData();
        state.modes.remove(id);
        state.returns.remove(id);
        persist();
        return destination != null ? "Returned to where you entered." : "Your return point was unavailable; sent to world spawn.";
    }

    // ------------------------------------------------------------------ commands

    public static String enter(ServerPlayerEntity player, int slot) {
        ServerWorld realm = realm(player.getEntityWorld().getServer());
        if (realm == null) return "The Hollow Crypt dimension is not loaded.";
        if (state == null) return "Hollow Crypt storage is unavailable; see the server log.";
        if (!inRealm(player)) {
            state.returns.put(player.getUuidAsString(), point(player));
            if (!persist()) return "Could not record your return point, so you were not moved.";
        }
        if (ready(slot)) {
            arrive(player, realm, slot);
            return "Entered crypt slot " + slot + ". /ew crypt summon raises the boss; /ew crypt leave takes you back.";
        }
        Build build = build(realm, slot);
        build.waiting.add(player.getUuid());
        return "Raising crypt slot " + slot + " (" + build.tiles.size() + " sections); you will be taken in when it is ready.";
    }

    public static String leave(ServerPlayerEntity player) {
        if (!inRealm(player)) return "You are not in the Hollow Crypt.";
        if (state == null) return "Hollow Crypt storage is unavailable; see the server log.";
        Fight fight = rosterOf(player);
        if (fight != null) {
            fight.standing.remove(player.getUuidAsString());
            fight.roster.remove(player.getUuidAsString());
            persist();
        }
        return sendHome(player);
    }

    /** Operator summon: the survival players already in the slot become the fight's sealed party. */
    public static String summon(ServerPlayerEntity player) {
        if (!inRealm(player)) return "Enter the crypt first with /ew crypt enter.";
        ServerWorld realm = (ServerWorld) player.getEntityWorld();
        BlockPos centre = HollowCryptRealm.nearestCentre(player.getEntityPos());
        int slot = slotAt(centre);
        if (slot < 0) return "This slot is from an older layout; /ew crypt enter a current one.";
        abort(realm, slot);
        NecromancerEntity boss = raise(realm, centre);
        if (boss == null) return "Could not create the Hollow Necromancer.";
        Fight fight = new Fight();
        fight.boss = boss.getUuidAsString();
        var area = HollowCryptRealm.footprint(centre);
        for (ServerPlayerEntity p : realm.getPlayers(p -> p.isAlive() && !p.isSpectator() && !p.isCreative() && area.contains(p.getEntityPos())))
            fight.roster.add(p.getUuidAsString());
        fight.standing.addAll(fight.roster);
        fight.party = !fight.roster.isEmpty();
        state.fights.put(String.valueOf(slot), fight);
        persist();
        return "The Hollow Necromancer rises" + (fight.roster.isEmpty() ? " (no survival players here, so it fights until reset)." : ".");
    }

    public static String reset(ServerPlayerEntity player) {
        if (!inRealm(player)) return "Stand in the crypt slot you want to reset.";
        ServerWorld realm = (ServerWorld) player.getEntityWorld();
        BlockPos centre = HollowCryptRealm.nearestCentre(player.getEntityPos());
        int slot = slotAt(centre);
        int cleared = clearEntities(realm, centre);
        if (slot < 0) return "Cleared " + cleared + " entities. This slot is from an older layout, so it was not rebuilt.";
        abort(realm, slot);
        Build build = build(realm, slot);
        return "Cleared " + cleared + " entities; restoring " + build.tiles.size() + " sections of slot " + slot + ".";
    }

    /**
     * Ends a slot's fight without sending anyone home; watchers get their game mode back at the rim.
     * An offline watcher keeps the record, so rejoining sends them home with their game mode.
     */
    private static void abort(ServerWorld realm, int slot) {
        risings.remove(slot);
        endings.remove(slot);
        Fight fight = state.fights.remove(String.valueOf(slot));
        if (fight == null) return;
        List<ServerPlayerEntity> restored = new java.util.ArrayList<>();
        for (String id : fight.roster) {
            ServerPlayerEntity p = realm.getServer().getPlayerManager().getPlayer(UUID.fromString(id));
            if (p == null) continue;
            String mode = state.modes.remove(id);
            if (mode != null) {
                p.changeGameMode(GameMode.byId(mode, GameMode.SURVIVAL));
                restored.add(p);
            }
        }
        arriveAll(restored, realm, slot);
        persist();
    }

    public static String status() {
        if (state == null) return "Hollow Crypt storage is unavailable.";
        StringBuilder out = new StringBuilder("Hollow Crypt: layout generation " + state.generation
                + (state.layout.equals(layout) ? "" : " (layout changed; slots rebuild on next entry)")
                + ", built slots " + state.built + ", " + state.returns.size() + " return point(s) held, " + state.sites.size() + " graveyard(s) won.");
        builds.values().forEach(b -> out.append(" Slot ").append(b.slot).append(" building ").append(b.next).append('/').append(b.tiles.size()).append('.'));
        state.fights.forEach((slot, f) -> out.append(" Slot ").append(slot).append(" fight: ").append(f.standing.size()).append('/')
                .append(f.roster.size()).append(" standing").append(f.won ? ", won" : "").append(f.site == null ? ", operator summon" : "").append('.'));
        return out.toString();
    }

    // ------------------------------------------------------------------ building

    private static boolean ready(int slot) {
        refreshGeneration();
        return state.built.contains(slot) && !builds.containsKey(slot);
    }

    /** A changed layout never overwrites an old one in place: it moves to untouched ground. */
    private static void refreshGeneration() {
        if (state.layout.equals(layout)) return;
        if (!state.layout.isEmpty()) state.generation++;
        state.layout = layout;
        state.built.clear();
        persist();
    }

    private static Build build(ServerWorld realm, int slot) {
        refreshGeneration();
        Build existing = builds.get(slot);
        if (existing != null) return existing;
        Build build = new Build(slot, HollowCryptRealm.centre(state.generation, slot));
        var templates = realm.getStructureTemplateManager();
        for (int i = 0; i < HollowCryptRealm.TILE_COUNT; i++)
            for (int j = 0; j < HollowCryptRealm.TILE_COUNT; j++) {
                Identifier id = HollowCryptRealm.tile(i, j);
                if (templates.getTemplate(id).isPresent()) {
                    build.tiles.add(id);
                    build.origins.add(HollowCryptRealm.tileOrigin(build.centre, i, j));
                }
            }
        state.built.remove(Integer.valueOf(slot));
        persist();
        builds.put(slot, build);
        return build;
    }

    private static void tick(MinecraftServer server) {
        ServerWorld realm = realm(server);
        if (realm == null || state == null) return;
        // One 48x48 section per tick keeps a fresh slot to a couple of seconds without a long stall.
        for (var it = builds.values().iterator(); it.hasNext(); ) {
            Build build = it.next();
            if (build.next < build.tiles.size()) {
                place(realm, build.tiles.get(build.next), build.origins.get(build.next));
                build.next++;
                continue;
            }
            it.remove();
            if (!state.built.contains(build.slot)) state.built.add(build.slot);
            persist();
            List<ServerPlayerEntity> arriving = new java.util.ArrayList<>();
            for (UUID id : build.waiting) {
                ServerPlayerEntity player = server.getPlayerManager().getPlayer(id);
                if (player != null && player.isAlive()) arriving.add(player);
            }
            arriveAll(arriving, realm, build.slot);
            for (ServerPlayerEntity player : arriving) player.sendMessage(Text.literal("The Hollow Crypt opens."), true);
            if (build.ritual) risings.put(build.slot, server.getTicks() + RISE_DELAY);
        }
        tickReturns(server, realm);
        tickFights(server, realm);
        for (ServerPlayerEntity player : realm.getPlayers()) {
            if (player.isCreative() || player.isSpectator() || !player.isAlive()) continue;
            BlockPos centre = HollowCryptRealm.nearestCentre(player.getEntityPos());
            if (!HollowCryptRealm.inPlay(centre, player.getEntityPos(), 0)) {
                Vec3d inside = HollowCryptRealm.clampToPlay(centre, player.getEntityPos());
                player.networkHandler.requestTeleport(inside.x, inside.y, inside.z, player.getYaw(), player.getPitch());
                player.setVelocity(Vec3d.ZERO);
                player.velocityModified = true;
                player.fallDistance = 0;
            }
        }
    }

    private static void place(ServerWorld realm, Identifier id, BlockPos origin) {
        StructureTemplate template = realm.getStructureTemplateManager().getTemplate(id).orElse(null);
        if (template == null) return;
        template.place(realm, origin, origin, new StructurePlacementData().setIgnoreEntities(true).setUpdateNeighbors(false),
                realm.getRandom(), Block.NOTIFY_LISTENERS | Block.FORCE_STATE);
    }

    /**
     * Clears leftovers from any earlier fight and stands the boss on the circle; its intro
     * cinematic plays for everyone in the clearing, then the fight starts.
     */
    private static NecromancerEntity raise(ServerWorld realm, BlockPos centre) {
        clearEntities(realm, centre);
        NecromancerEntity boss = ModEntities.HOLLOW_NECROMANCER.create(realm, SpawnReason.COMMAND);
        if (boss == null) return null;
        Vec3d at = HollowCryptRealm.summonPoint(centre);
        boss.refreshPositionAndAngles(at.x, at.y, at.z, 0, 0);
        boss.setHeadYaw(0);
        realm.spawnEntity(boss);
        var area = HollowCryptRealm.footprint(centre);
        boss.beginIntro(realm.getPlayers(p -> p.isAlive() && !p.isSpectator() && area.contains(p.getEntityPos())));
        return boss;
    }

    private static int clearEntities(ServerWorld realm, BlockPos centre) {
        List<Entity> leftovers = realm.getOtherEntities(null, HollowCryptRealm.footprint(centre), e -> !(e instanceof PlayerEntity));
        leftovers.forEach(Entity::discard);
        return leftovers.size();
    }

    private static int slotAt(BlockPos centre) {
        for (int slot = 0; slot < HollowCryptRealm.SLOTS; slot++)
            if (HollowCryptRealm.centre(state.generation, slot).equals(centre)) return slot;
        return -1;
    }

    private static void tell(Fight fight, MinecraftServer server, String message) {
        Integer slot = slotOf(fight);
        for (ServerPlayerEntity p : members(fight, slot == null ? -1 : slot, server, slot == null ? null : realm(server)))
            p.sendMessage(Text.literal(message), false);
    }

    /** A party into the crypt together: side by side at the arrival ({@link PartyLine}). */
    private static void arriveAll(List<ServerPlayerEntity> party, ServerWorld realm, int slot) {
        List<Vec3d> line = PartyLine.spots(realm, HollowCryptRealm.arrival(HollowCryptRealm.centre(state.generation, slot)), HollowCryptRealm.ARRIVAL_YAW, party.size());
        for (int i = 0; i < party.size(); i++) transfer(party.get(i), realm, line.get(i), HollowCryptRealm.ARRIVAL_YAW, 0);
    }

    private static void arrive(ServerPlayerEntity player, ServerWorld realm, int slot) {
        transfer(player, realm, HollowCryptRealm.arrival(HollowCryptRealm.centre(state.generation, slot)), HollowCryptRealm.ARRIVAL_YAW, 0);
    }

    private static boolean transfer(ServerPlayerEntity player, ServerWorld world, Vec3d pos, float yaw, float pitch) {
        player.stopRiding();
        internalTeleport = true;
        try { if (!player.teleport(world, pos.x, pos.y, pos.z, Set.of(), yaw, pitch, true)) return false; }
        finally { internalTeleport = false; }
        player.setVelocity(Vec3d.ZERO);
        player.fallDistance = 0;
        player.velocityModified = true;
        return true;
    }

    // ------------------------------------------------------------------ storage

    private static ServerWorld realm(MinecraftServer server) { return server.getWorld(HollowCryptRealm.WORLD); }

    private static Point point(ServerPlayerEntity player) {
        Vec3d pos = player.getEntityPos();
        return new Point(player.getEntityWorld().getRegistryKey().getValue().toString(), pos.x, pos.y, pos.z, player.getYaw(), player.getPitch());
    }

    /** Identifies the installed layout so a changed builder output never mixes with an old slot. */
    private static String fingerprint(MinecraftServer server) {
        CRC32 crc = new CRC32();
        for (int i = 0; i < HollowCryptRealm.TILE_COUNT; i++)
            for (int j = 0; j < HollowCryptRealm.TILE_COUNT; j++) {
                var resource = server.getResourceManager().getResource(
                        Identifier.of(ElementalWandsMod.MOD_ID, "structure/hollow_crypt/realm_" + i + "_" + j + ".nbt"));
                if (resource.isEmpty()) continue;
                try (var in = resource.get().getInputStream()) {
                    crc.update(i * 31 + j);
                    crc.update(in.readAllBytes());
                } catch (IOException e) { LOG.error("Could not read Hollow Crypt tile {} {}", i, j, e); }
            }
        return Long.toHexString(crc.getValue());
    }

    private static void load(MinecraftServer server) {
        builds.clear(); risings.clear(); endings.clear(); respawns.clear(); joins.clear(); kept.clear();
        layout = fingerprint(server);
        path = server.getSavePath(WorldSavePath.ROOT).resolve("elementalwands/hollow-crypt.json");
        try {
            state = Files.exists(path) ? JSON.fromJson(Files.readString(path), State.class) : new State();
            if (state == null || state.version != 1 || state.built == null || state.returns == null || state.layout == null)
                throw new IOException("Invalid Hollow Crypt record");
            // Records from before fights existed lack these maps.
            if (state.modes == null) state.modes = new LinkedHashMap<>();
            if (state.fights == null) state.fights = new LinkedHashMap<>();
            if (state.sites == null) state.sites = new LinkedHashMap<>();
            if (!state.fights.isEmpty()) {
                // A restart never resumes a fight: its slots are rebuilt and everyone goes home on join.
                LOG.info("Cancelling {} interrupted Hollow Crypt fight(s)", state.fights.size());
                for (String slot : state.fights.keySet()) state.built.remove(Integer.valueOf(slot));
                state.fights.clear();
                persist();
            }
        } catch (Exception e) {
            state = null;
            LOG.error("Hollow Crypt storage needs attention; crypt commands are disabled", e);
        }
    }

    private static boolean persist() {
        if (state == null || path == null) return false;
        try {
            Files.createDirectories(path.getParent());
            Path temporary = path.resolveSibling(path.getFileName() + ".tmp");
            Files.writeString(temporary, JSON.toJson(state), StandardCharsets.UTF_8);
            Files.move(temporary, path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            return true;
        } catch (IOException e) {
            LOG.error("Could not save the Hollow Crypt record", e);
            return false;
        }
    }
}
