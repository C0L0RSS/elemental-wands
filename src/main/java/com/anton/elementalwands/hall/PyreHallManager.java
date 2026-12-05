package com.anton.elementalwands.hall;

import com.anton.elementalwands.ElementalWandsMod;
import com.anton.elementalwands.arena.GuardianArenaJournal.Point;
import com.anton.elementalwands.entity.pyreking.PyreKingEntity;
import com.anton.elementalwands.registry.ModEntities;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.annotations.SerializedName;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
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
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.block.Block;
import net.minecraft.entity.Entity;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.BlockItem;
import net.minecraft.item.BoneMealItem;
import net.minecraft.item.BucketItem;
import net.minecraft.item.FireChargeItem;
import net.minecraft.item.FlintAndSteelItem;
import net.minecraft.item.Item;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.structure.StructurePlacementData;
import net.minecraft.structure.StructureTemplate;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Identifier;
import net.minecraft.util.WorldSavePath;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.GameMode;
import net.minecraft.world.Heightmap;
import net.minecraft.world.World;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The Burned Throne Hall before its fight exists: operators can lay out a slot, walk it and stand
 * the Pyre King in it. Slots are laid out from the builder's tiles one per tick the first time they
 * are used and reused afterwards; a changed layout moves to fresh ground. Return points are saved
 * before anyone moves. A player who leaves the fight floor is set back at the arrival, nothing drops
 * if one dies here, and nobody but a Creative player edits the hall. Ten seconds after the Pyre King
 * dies, everyone in his slot who came in through the hall is sent back to where they entered.
 * Survival players come in by the Burned Gate ({@link PyreGate}), which uses this class's slots and
 * ways back.
 */
public final class PyreHallManager {
    private PyreHallManager() {}

    private static final Logger LOG = LoggerFactory.getLogger("ElementalWands/PyreHall");
    private static final Gson JSON = new GsonBuilder().setPrettyPrinting().create();

    static final class State {
        int version = 1;
        Set<String> victors = new LinkedHashSet<>();
        /** Bumped when the layout changes, which moves every slot to untouched ground. */
        int generation;
        String layout = "";
        List<Integer> built = new ArrayList<>();
        /** Where each player entered from; leaving always sends them back here. */
        Map<String, Point> returns = new LinkedHashMap<>();
        /** Unreleased party members. Keep the save key used when only gates could admit a party. */
        @SerializedName("gated") Set<String> enrolled = new LinkedHashSet<>();
        /** Admission modes, saved before the hall can turn a fallen fighter into a spectator. */
        Map<String, String> modes = new LinkedHashMap<>();
    }

    private static final class Build {
        final int slot;
        final BlockPos centre;
        final List<Identifier> tiles = new ArrayList<>();
        final List<BlockPos> origins = new ArrayList<>();
        final Set<UUID> waiting = new LinkedHashSet<>();
        int next;

        Build(int slot, BlockPos centre) { this.slot = slot; this.centre = centre; }
    }

    private static State state;
    private static Path path;
    private static String layout = "";
    private static final Map<Integer, Build> builds = new HashMap<>();
    /** Players who died here; the respawned copy gets their inventory and experience back. */
    private static final Set<UUID> kept = new HashSet<>();
    /** Players sliding off a pillar: their fall is forgiven until they stand on the floor. */
    private static final Set<UUID> slipping = new HashSet<>();
    private static boolean internalTeleport;
    /** Ten seconds after he dies, as in the other bosses' realms, the hall sends the victors home. */
    private static final int VICTORY_DELAY = 200;
    /** Slot centres whose king has died, and the server tick at which their players are sent home. */
    private static final Map<BlockPos, Integer> releases = new HashMap<>();

    public static boolean hasTrailVictory(String id) {
        return state != null && state.victors.contains(id);
    }

    public static void init() {
        ServerLifecycleEvents.SERVER_STARTED.register(PyreHallManager::load);
        ServerLifecycleEvents.END_DATA_PACK_RELOAD.register((server, resources, success) -> layout = fingerprint(server));
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> { state = null; path = null; builds.clear(); kept.clear(); releases.clear(); });
        ServerTickEvents.END_SERVER_TICK.register(PyreHallManager::tick);
        PyreGate.init();
        ServerPlayerEvents.COPY_FROM.register((oldPlayer, newPlayer, alive) -> {
            // The set is lost on a restart; the body still lying in the hall is what survives a quit from the death screen.
            if (alive || !kept.remove(oldPlayer.getUuid()) && !inRealm(oldPlayer)) return;
            newPlayer.getInventory().clone(oldPlayer.getInventory());
            newPlayer.experienceLevel = oldPlayer.experienceLevel;
            newPlayer.totalExperience = oldPlayer.totalExperience;
            newPlayer.experienceProgress = oldPlayer.experienceProgress;
        });
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (entity instanceof PyreKingEntity king && inRealm(king) && state != null) victory(king);
        });
        // Not even a crack: mining a block of the hall never starts (on the client as well, so nothing flickers).
        AttackBlockCallback.EVENT.register((player, world, hand, pos, direction) -> restricted(world, player) ? ActionResult.FAIL : ActionResult.PASS);
        PlayerBlockBreakEvents.BEFORE.register((world, player, pos, block, entity) -> !restricted(world, player));
        UseBlockCallback.EVENT.register((player, world, hand, hit) -> {
            Item item = player.getStackInHand(hand).getItem();
            return restricted(world, player) && (item instanceof BlockItem || item instanceof BucketItem || item instanceof FlintAndSteelItem
                    || item instanceof FireChargeItem || item instanceof BoneMealItem) ? ActionResult.FAIL : ActionResult.PASS;
        });
    }

    // ------------------------------------------------------------------ rules other systems ask

    public static boolean inRealm(Entity entity) { return entity.getEntityWorld().getRegistryKey() == PyreHall.WORLD; }

    private static boolean restricted(World world, PlayerEntity player) {
        return world.getRegistryKey() == PyreHall.WORLD && !player.isCreative();
    }

    /** Nothing drops here; the respawned player gets their inventory and experience back. */
    public static boolean keepsBelongings(PlayerEntity player) {
        if (!(player instanceof ServerPlayerEntity) || !inRealm(player)) return false;
        kept.add(player.getUuid());
        return true;
    }

    /**
     * Every player teleport (spells, pearls, commands, portals) stays on the walled floor and never
     * crosses into or out of the hall; only the hall's own moves (enter, leave, the edge rescue) do.
     * Fallen fighters can roam their own slot. Other spectators and Creative players are free.
     */
    public static boolean canTeleport(PlayerEntity player, ServerWorld destination, Vec3d target) {
        if (internalTeleport) return true;
        if (player.isSpectator()) {
            BlockPos slot = PyreGate.spectatorSlot(player.getUuid());
            return slot == null || destination.getRegistryKey() == PyreHall.WORLD && PyreHall.footprint(slot).contains(target);
        }
        if (player.isCreative()) return true;
        boolean from = inRealm(player), to = destination.getRegistryKey() == PyreHall.WORLD;
        if (!from && !to) return true;
        return from && to && PyreHall.inPlay(PyreHall.nearestCentre(player.getEntityPos()), target, .4);
    }

    // ------------------------------------------------------------------ what the Burned Gate uses

    static Set<String> enrolled() { return state == null ? null : state.enrolled; }

    /**
     * Gate parties come back side by side before the seal: one way home each, in the group's order
     * ({@link com.anton.elementalwands.party.PartyLine}). A command party (homes null) keeps the
     * individual points recorded on entry.
     */
    static boolean recordParty(List<ServerPlayerEntity> group, List<Point> homes) {
        Map<String, Point> previousReturns = new LinkedHashMap<>(state.returns);
        for (int i = 0; i < group.size(); i++) {
            ServerPlayerEntity player = group.get(i);
            String id = player.getUuidAsString();
            if (homes != null) state.returns.put(id, homes.get(i));
            state.enrolled.add(id);
            state.modes.put(id, player.interactionManager.getGameMode().getId());
        }
        if (persist()) return true;
        group.forEach(p -> forgetEntry(p.getUuidAsString()));
        state.returns = previousReturns;
        return false;
    }

    static void forgetEntry(String id) {
        state.returns.remove(id);
        forgetEnrollment(id);
    }

    static void withdraw(ServerPlayerEntity player) {
        // Persist the operator's chosen mode before retiring recovery. Keep their original /ew hall leave destination.
        player.getEntityWorld().getServer().getPlayerManager().saveAllPlayerData();
        forgetEnrollment(player.getUuidAsString());
        persist();
    }

    private static void forgetEnrollment(String id) {
        state.enrolled.remove(id);
        state.modes.remove(id);
    }

    static BlockPos slotCentre(int slot) { refreshGeneration(); return PyreHall.centre(state.generation, slot); }
    /** Lays the slot out unless it is ready or already being laid out. */
    static void raise(ServerWorld realm, int slot) { if (!ready(slot)) build(realm, slot); }
    /** A slot whose king has died, until its players have been sent home. */
    static boolean releasing(BlockPos centre) { return releases.containsKey(centre); }

    /**
     * Removes any Pyre King in the slot, seats a new one on his throne and plays his intro for these players. The
     * fight follows it. Null if he could not be created.
     */
    static PyreKingEntity wake(ServerWorld realm, BlockPos centre, List<ServerPlayerEntity> watchers) {
        realm.getEntitiesByClass(PyreKingEntity.class, PyreHall.footprint(centre), e -> true).forEach(Entity::discard);
        PyreKingEntity king = ModEntities.PYRE_KING.create(realm, SpawnReason.COMMAND);
        if (king == null) return null;
        Vec3d at = PyreHall.king(centre);
        king.refreshPositionAndAngles(at.x, at.y, at.z, PyreHall.KING_YAW, 0);
        if (!realm.spawnEntity(king)) return null;
        king.beginIntro(realm, centre, watchers);
        return king;
    }

    // ------------------------------------------------------------------ commands

    public static String enter(ServerPlayerEntity player, int slot) {
        if (PyreGate.held(player.getUuid())) return "Leave your current fight before entering another hall.";
        ServerWorld realm = realm(player.getEntityWorld().getServer());
        if (realm == null) return "The Burned Throne Hall dimension is not loaded.";
        if (state == null) return "Burned Throne Hall storage is unavailable; see the server log.";
        if (!ready(slot) && !building(slot) && installedTiles(realm) == 0)
            return "The Burned Throne Hall's layout is not installed (no structure/pyre_hall tiles).";
        if (!inRealm(player)) {
            state.returns.put(player.getUuidAsString(), point(player));
            if (!persist()) return "Could not record your return point, so you were not moved.";
        }
        if (ready(slot)) {
            arrive(player, realm, slot);
            return "Entered hall slot " + slot + ". /ew hall summon stands the Pyre King; /ew hall leave takes you back.";
        }
        Build build = build(realm, slot);
        build.waiting.add(player.getUuid());
        return "Laying out hall slot " + slot + " (" + build.tiles.size() + " sections); you will be taken in when it is ready.";
    }

    public static String leave(ServerPlayerEntity player) {
        if (!inRealm(player)) return "You are not in the Burned Throne Hall.";
        if (state == null) return "Burned Throne Hall storage is unavailable; see the server log.";
        PyreGate.leave(player.getUuid());
        return sendHome(player) ? "Returned to where you entered." : "No return point was recorded; sent to world spawn.";
    }

    public static String status() {
        if (state == null) return "Burned Throne Hall storage is unavailable.";
        StringBuilder out = new StringBuilder("Burned Throne Hall: layout generation ").append(state.generation)
                .append(state.layout.equals(layout) ? "" : " (layout changed; slots move to fresh ground on next entry)")
                .append(", built slots ").append(state.built).append(", ").append(state.returns.size()).append(" return point(s) held.");
        builds.values().forEach(b -> out.append(" Slot ").append(b.slot).append(" building ").append(b.next).append('/').append(b.tiles.size()).append('.'));
        out.append(PyreGate.status());
        return out.toString();
    }

    /** Stand a new king on his mark. Survival and Adventure visitors form the party for this fight. */
    public static String summon(ServerPlayerEntity player) {
        if (!inRealm(player)) return "Enter the hall first with /ew hall enter.";
        if (state == null) return "Burned Throne Hall storage is unavailable; see the server log.";
        ServerWorld realm = (ServerWorld) player.getEntityWorld();
        BlockPos centre = PyreHall.nearestCentre(player.getEntityPos());
        String refusal = PyreGate.commandStartRefusal(centre);
        if (refusal != null) return refusal;
        List<PyreKingEntity> old = realm.getEntitiesByClass(PyreKingEntity.class, PyreHall.footprint(centre), e -> true);
        old.forEach(Entity::discard);
        PyreKingEntity king = ModEntities.PYRE_KING.create(realm, SpawnReason.COMMAND);
        if (king == null) return "Could not create the Pyre King.";
        Vec3d at = PyreHall.king(centre);
        king.refreshPositionAndAngles(at.x, at.y, at.z, PyreHall.KING_YAW, 0);
        king.setBodyYaw(PyreHall.KING_YAW);
        king.setHeadYaw(PyreHall.KING_YAW);
        if (!realm.spawnEntity(king)) return "Could not spawn the Pyre King.";
        if (!PyreGate.startInHall(realm, slotAt(centre), centre, king)) return "Could not save the party's return information.";
        return "The Pyre King stands before his throne" + (old.isEmpty() ? "" : " (replaced " + old.size() + ")")
                + ". /ew pyreking calm stops him.";
    }

    /**
     * Removes any Pyre King in the slot, seats a new one on his throne and plays his intro for everyone in the hall
     * who is alive and not spectating. The fight follows it.
     */
    public static String intro(ServerPlayerEntity player) {
        if (!inRealm(player)) return "Enter the hall first with /ew hall enter.";
        if (state == null) return "Burned Throne Hall storage is unavailable; see the server log.";
        ServerWorld realm = (ServerWorld) player.getEntityWorld();
        BlockPos centre = PyreHall.nearestCentre(player.getEntityPos());
        String refusal = PyreGate.commandStartRefusal(centre);
        if (refusal != null) return refusal;
        List<ServerPlayerEntity> watchers = realm.getPlayers(p -> p.isAlive() && !p.isSpectator() && PyreHall.footprint(centre).contains(p.getEntityPos()));
        PyreKingEntity king = wake(realm, centre, watchers);
        if (king == null) return "Could not create the Pyre King.";
        if (!PyreGate.startInHall(realm, slotAt(centre), centre, king)) return "Could not save the party's return information.";
        return "The Pyre King sits on his throne and his intro plays for " + watchers.size() + (watchers.size() == 1 ? " player" : " players")
                + ". Hold Sneak to skip it; the fight follows.";
    }

    /** Clears the slot's entities (not players) and lays its tiles out again. */
    public static String reset(ServerPlayerEntity player) {
        if (!inRealm(player)) return "Stand in the hall slot you want to reset.";
        if (state == null) return "Burned Throne Hall storage is unavailable; see the server log.";
        ServerWorld realm = (ServerWorld) player.getEntityWorld();
        BlockPos centre = PyreHall.nearestCentre(player.getEntityPos());
        List<Entity> leftovers = realm.getOtherEntities(null, PyreHall.footprint(centre), e -> !(e instanceof PlayerEntity));
        leftovers.forEach(Entity::discard);
        int slot = slotAt(centre);
        if (slot < 0) return "Cleared " + leftovers.size() + " entities. This slot is from an older layout, so it was not laid out again.";
        Build build = build(realm, slot);   // a slot already being laid out just carries on
        return "Cleared " + leftovers.size() + " entities; laying out " + build.tiles.size() + " sections of slot " + slot + " again.";
    }

    // ------------------------------------------------------------------ victory

    /** He died in his hall: everyone in his slot hears that they will be sent home, and ten seconds later they are. */
    private static void victory(PyreKingEntity king) {
        ServerWorld realm = (ServerWorld) king.getEntityWorld();
        BlockPos centre = PyreHall.nearestCentre(king.getEntityPos());
        if (releases.containsKey(centre)) return;
        releases.put(centre, realm.getServer().getTicks() + VICTORY_DELAY);
        for (ServerPlayerEntity player : realm.getPlayers(p -> PyreHall.footprint(centre).contains(p.getEntityPos())))
            player.sendMessage(Text.literal("The Burned Throne Hall releases you in 10 seconds."), false);
    }

    /**
     * Send online visitors with recorded entry points home. The party's remaining members use
     * encounter recovery, including the world-spawn fallback for a member who teleported into the hall.
     */
    private static void release(MinecraftServer server, ServerWorld realm, BlockPos centre) {
        for (ServerPlayerEntity player : realm.getPlayers(p -> PyreHall.footprint(centre).contains(p.getEntityPos()))) {
            if (!player.isAlive() || player.networkHandler.player != player || !state.returns.containsKey(player.getUuidAsString())) continue;
            if (sendHome(player)) player.sendMessage(Text.literal("You leave the Burned Throne Hall."), true);
        }
    }

    // ------------------------------------------------------------------ moving players

    /** A party into the hall together: side by side at the arrival, facing the throne ({@link com.anton.elementalwands.party.PartyLine}). */
    static void arriveAll(List<ServerPlayerEntity> party, ServerWorld realm, int slot) {
        List<Vec3d> line = com.anton.elementalwands.party.PartyLine.spots(realm, PyreHall.arrival(PyreHall.centre(state.generation, slot)), PyreHall.ARRIVAL_YAW, party.size());
        for (int i = 0; i < party.size(); i++) transfer(party.get(i), realm, line.get(i), PyreHall.ARRIVAL_YAW, 0);
    }

    static void arrive(ServerPlayerEntity player, ServerWorld realm, int slot) {
        transfer(player, realm, PyreHall.arrival(PyreHall.centre(state.generation, slot)), PyreHall.ARRIVAL_YAW, 0);
    }

    static void spectate(ServerPlayerEntity player, ServerWorld realm, BlockPos centre) {
        boolean newlySpectating = player.changeGameMode(GameMode.SPECTATOR);
        player.setCameraEntity(player);
        transfer(player, realm, PyreHall.arrival(centre).add(0, 12, 0), PyreHall.ARRIVAL_YAW, 22);
        if (newlySpectating) player.sendMessage(Text.literal("You are watching the fight. The hall will return you when it ends."), false);
    }

    /** Back to the recorded entry point, or world spawn. */
    static boolean sendHome(ServerPlayerEntity player) {
        MinecraftServer server = player.getEntityWorld().getServer();
        String id = player.getUuidAsString();
        String mode = state.modes.get(id);
        if (mode != null) player.setCameraEntity(player);
        Point point = state.returns.get(id);
        ServerWorld world = point == null ? null : server.getWorld(RegistryKey.of(RegistryKeys.WORLD, Identifier.of(point.dimension())));
        boolean recorded = world != null && world.getRegistryKey() != PyreHall.WORLD;
        if (recorded) transfer(player, world, new Vec3d(point.x(), point.y(), point.z()), point.yaw(), point.pitch());
        else toSpawn(player);
        if (mode != null) player.changeGameMode(GameMode.byId(mode, GameMode.SURVIVAL));
        // Save their position and restored mode before retiring the record: a crash in between repeats the trip
        // home instead of leaving them in the hall with no way back.
        server.getPlayerManager().saveAllPlayerData();
        forgetEntry(id);
        persist();
        return recorded;
    }

    static void toSpawn(ServerPlayerEntity player) {
        MinecraftServer server = player.getEntityWorld().getServer();
        ServerWorld spawn = server.getSpawnWorld();
        BlockPos pos = server.getSpawnPoint().getPos();
        spawn.getChunk(pos.getX() >> 4, pos.getZ() >> 4);
        int y = spawn.getTopY(Heightmap.Type.MOTION_BLOCKING, pos.getX(), pos.getZ());
        transfer(player, spawn, new Vec3d(pos.getX() + .5, y, pos.getZ() + .5), server.getSpawnPoint().yaw(), 0);
    }

    static void transfer(ServerPlayerEntity player, ServerWorld world, Vec3d pos, float yaw, float pitch) {
        player.stopRiding();
        internalTeleport = true;
        try { player.teleport(world, pos.x, pos.y, pos.z, Set.of(), yaw, pitch, true); }
        finally { internalTeleport = false; }
        player.setVelocity(Vec3d.ZERO);
        player.fallDistance = 0;
        player.velocityModified = true;
    }

    // ------------------------------------------------------------------ building

    static boolean ready(int slot) {
        refreshGeneration();
        return state.built.contains(slot) && !builds.containsKey(slot);
    }

    static boolean building(int slot) { return builds.containsKey(slot); }

    /** For fixtures: the slot is laid out in the current generation and nothing is building it. */
    public static boolean slotReady(int slot) { return state != null && ready(slot); }

    /** A changed layout never overwrites an old one in place: it moves to untouched ground. */
    private static void refreshGeneration() {
        if (state.layout.equals(layout)) return;
        if (!state.layout.isEmpty()) state.generation++;
        state.layout = layout;
        state.built.clear();
        persist();
    }

    private static int installedTiles(ServerWorld realm) {
        int count = 0;
        var templates = realm.getStructureTemplateManager();
        for (int i = 0; i < PyreHall.TILE_COUNT; i++)
            for (int j = 0; j < PyreHall.TILE_COUNT; j++)
                if (templates.getTemplate(PyreHall.tile(i, j)).isPresent()) count++;
        return count;
    }

    private static Build build(ServerWorld realm, int slot) {
        refreshGeneration();
        Build existing = builds.get(slot);
        if (existing != null) return existing;
        Build build = new Build(slot, PyreHall.centre(state.generation, slot));
        var templates = realm.getStructureTemplateManager();
        // Missing tiles are empty ground; the builder leaves them out.
        for (int i = 0; i < PyreHall.TILE_COUNT; i++)
            for (int j = 0; j < PyreHall.TILE_COUNT; j++) {
                Identifier id = PyreHall.tile(i, j);
                if (templates.getTemplate(id).isPresent()) {
                    build.tiles.add(id);
                    build.origins.add(PyreHall.tileOrigin(build.centre, i, j));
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
        releases.entrySet().removeIf(release -> {
            if (server.getTicks() < release.getValue()) return false;
            release(server, realm, release.getKey());
            return true;
        });
        // One 48x48 section per tick lays out a fresh slot in about a second without a long stall.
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
            for (ServerPlayerEntity player : arriving) player.sendMessage(Text.literal("You enter the Burned Throne Hall."), true);
        }
        // Anyone off the walled floor (over the wall, under the floor, into the lava) is set back at the arrival.
        for (ServerPlayerEntity player : realm.getPlayers()) {
            if (player.isCreative() || player.isSpectator() || !player.isAlive()) continue;
            BlockPos centre = PyreHall.nearestCentre(player.getEntityPos());
            if (PyreHall.inPlay(centre, player.getEntityPos(), 0)) continue;
            transfer(player, realm, PyreHall.arrival(centre), PyreHall.ARRIVAL_YAW, 0);
            player.extinguish();
            player.sendMessage(Text.literal("The hall will not let you go that way."), true);
        }
        // The pillars are scenery (the developer, Nov 11): nobody fights from the top of one. Whoever lands on a pillar
        // slides off it, away from its middle, and the drop that follows does not hurt.
        slipping.removeIf(id -> realm.getPlayerByUuid(id) == null);
        for (ServerPlayerEntity player : realm.getPlayers()) {
            if (player.isCreative() || player.isSpectator() || !player.isAlive()) { slipping.remove(player.getUuid()); continue; }
            Vec3d at = player.getEntityPos();
            boolean perched = PyreHall.perched(at);
            if (perched && player.isOnGround()) {
                Vec3d away = at.subtract(PyreHall.nearestPillar(PyreHall.nearestCentre(at), at)).multiply(1, 0, 1);
                away = away.lengthSquared() < 1e-3 ? new Vec3d(1, 0, 0) : away.normalize();
                player.setVelocity(away.x * .6, .34, away.z * .6);
                player.velocityModified = true;
                if (slipping.add(player.getUuid())) player.sendMessage(Text.literal("The broken stone gives way under you."), true);
            }
            if (slipping.contains(player.getUuid())) {
                player.fallDistance = 0;
                if (!perched && player.isOnGround()) slipping.remove(player.getUuid());
            }
        }
    }

    private static void place(ServerWorld realm, Identifier id, BlockPos origin) {
        StructureTemplate template = realm.getStructureTemplateManager().getTemplate(id).orElse(null);
        if (template == null) return;
        template.place(realm, origin, origin, new StructurePlacementData().setIgnoreEntities(true).setUpdateNeighbors(false),
                realm.getRandom(), Block.NOTIFY_LISTENERS | Block.FORCE_STATE);
    }

    private static int slotAt(BlockPos centre) {
        for (int slot = 0; slot < PyreHall.SLOTS; slot++)
            if (PyreHall.centre(state.generation, slot).equals(centre)) return slot;
        return -1;
    }

    // ------------------------------------------------------------------ storage

    private static ServerWorld realm(MinecraftServer server) { return server.getWorld(PyreHall.WORLD); }

    private static Point point(ServerPlayerEntity player) {
        Vec3d pos = player.getEntityPos();
        return new Point(player.getEntityWorld().getRegistryKey().getValue().toString(), pos.x, pos.y, pos.z, player.getYaw(), player.getPitch());
    }

    /** Identifies the installed layout so a changed builder output never mixes with an old slot. */
    private static String fingerprint(MinecraftServer server) {
        CRC32 crc = new CRC32();
        for (int i = 0; i < PyreHall.TILE_COUNT; i++)
            for (int j = 0; j < PyreHall.TILE_COUNT; j++) {
                var resource = server.getResourceManager().getResource(
                        Identifier.of(ElementalWandsMod.MOD_ID, "structure/pyre_hall/hall_" + i + "_" + j + ".nbt"));
                if (resource.isEmpty()) continue;
                try (var in = resource.get().getInputStream()) {
                    crc.update(i * 31 + j);
                    crc.update(in.readAllBytes());
                } catch (IOException e) { LOG.error("Could not read Burned Throne Hall tile {} {}", i, j, e); }
            }
        return Long.toHexString(crc.getValue());
    }

    private static void load(MinecraftServer server) {
        builds.clear();
        kept.clear();
        layout = fingerprint(server);
        path = server.getSavePath(WorldSavePath.ROOT).resolve("elementalwands").resolve("pyre-hall.json");
        try {
            state = Files.exists(path) ? JSON.fromJson(Files.readString(path), State.class) : new State();
            if (state == null || state.version != 1 || state.built == null || state.returns == null || state.layout == null)
                throw new IOException("Invalid Burned Throne Hall record");
            if (state.victors == null) state.victors = new LinkedHashSet<>();
            if (state.enrolled == null) state.enrolled = new LinkedHashSet<>();
            if (state.modes == null) state.modes = new LinkedHashMap<>();
            persist();
        } catch (Exception e) {
            state = null;
            LOG.error("Burned Throne Hall storage needs attention; the hall is closed", e);
        }
    }

    static void recordGateVictory(MinecraftServer server, Set<UUID> roster) {
        for (UUID id : roster) state.victors.add(id.toString());
        if (persist()) for (UUID id : roster) {
            var player = server.getPlayerManager().getPlayer(id);
            if (player != null) com.anton.elementalwands.world.BossTrail.recoverVictories(player);
        }
    }

    static boolean persist() {
        if (state == null || path == null) return false;
        try {
            Files.createDirectories(path.getParent());
            Path temporary = path.resolveSibling(path.getFileName() + ".tmp");
            Files.writeString(temporary, JSON.toJson(state), StandardCharsets.UTF_8);
            Files.move(temporary, path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            return true;
        } catch (IOException e) {
            LOG.error("Could not save the Burned Throne Hall record", e);
            return false;
        }
    }
}
