package com.anton.elementalwands.hall;

import com.anton.elementalwands.arena.GuardianArenaJournal.Point;
import com.anton.elementalwands.arena.GuardianArenaManager;
import com.anton.elementalwands.crypt.HollowCryptManager;
import com.anton.elementalwands.entity.pyreking.PyreKingEntity;
import com.anton.elementalwands.registry.ModBlocks;
import com.anton.elementalwands.party.BossAdmission;
import com.anton.elementalwands.summit.StormSummitManager;
import com.anton.elementalwands.party.PartyLine;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.RegistryKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Difficulty;
import net.minecraft.world.World;

/**
 * Walking into the fire of the Burned Gate takes the gathered party to a free slot of the Burned Throne Hall.
 * The gate reserves and loads the slot before starting the King's intro.
 *
 * <p>Fallen players watch their own fight. A wipe or victory returns the party to the gate.
 * The hall saves each player's way home and original game mode in case the fight is interrupted.
 */
public final class PyreGate {
    private PyreGate() {}

    /** Gather near the doorway. Players may step a little farther away while the hall loads. */
    private static final int RADIUS = 16, STRAY = 8;
    /**
     * A party's slot of the hall is kept loaded and ticking from the moment someone crosses: the king is seated on
     * his throne in the same tick the party arrives, and a king put into ground that is not loaded yet is put away
     * again at once. No SERIALIZE flag: a crash leaves no tickets.
     */
    private static final net.minecraft.server.world.ChunkTicketType PARTY_TICKET = net.minecraft.registry.Registry.register(
            net.minecraft.registry.Registries.TICKET_TYPE, net.minecraft.util.Identifier.of("elementalwands", "pyre_gate_party"),
            new net.minecraft.server.world.ChunkTicketType(0,
                    net.minecraft.server.world.ChunkTicketType.FOR_LOADING | net.minecraft.server.world.ChunkTicketType.FOR_SIMULATION));
    private static final int TICKET_RADIUS = 6 + net.minecraft.server.world.ChunkLevels.getLevelFromType(net.minecraft.server.world.ChunkLevelType.FULL)
            - net.minecraft.server.world.ChunkLevels.getLevelFromType(net.minecraft.server.world.ChunkLevelType.ENTITY_TICKING);
    /** The party is not taken before the hall is ready for it, however long that is; past this many ticks the gate gives up. */
    private static final int GIVE_UP = 600;

    private record Gate(String site, RegistryKey<World> world, BlockPos threshold, Direction facing, int opened) {}

    /** One hall fight. A gate reserves its slot before departure; a command starts it in place. */
    private static final class Fight {
        final Gate gate;
        final int slot;
        final BlockPos centre;
        final Set<UUID> roster = new LinkedHashSet<>(), standing = new LinkedHashSet<>();
        /** Null until the party has been taken to the hall. */
        PyreKingEntity king;
        boolean won;
        Fight(Gate gate, int slot, BlockPos centre) {
            this.gate = gate; this.slot = slot; this.centre = centre;
        }
    }

    private static final List<Fight> fights = new ArrayList<>();

    static void init() {
        ServerTickEvents.END_SERVER_TICK.register(PyreGate::tick);
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (entity instanceof ServerPlayerEntity player) fall(player, "You fell. Respawn to watch the rest of the fight.");
        });
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> fall(handler.getPlayer(), null));
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> fights.clear());
        // Old saves have a seal at eye level. Schedule its upgrade after the chunk has finished loading.
        ServerChunkEvents.CHUNK_LOAD.register((world, chunk) -> chunk.forEachBlockMatchingPredicate(
                s -> s.isOf(ModBlocks.PYRE_SEAL), (pos, state) -> world.scheduleBlockTick(pos, ModBlocks.PYRE_SEAL, 1)));
    }

    private static String siteKey(World world, BlockPos threshold) {
        return world.getRegistryKey().getValue() + "|" + threshold.getX() + "|" + threshold.getY() + "|" + threshold.getZ();
    }

    /** The bridge stand is six blocks in front of the fire. Allow for changes to the pier in an old world. */
    private static Point stand(World world, BlockPos threshold, Direction facing) {
        BlockPos cell = threshold.offset(facing, PyreGateLayout.STAND[2] - PyreGateLayout.SEAL[2] + PyreGateLayout.VEIL_BEHIND);
        for (BlockPos candidate : BlockPos.iterateOutwards(cell, 4, 2, 4)) {
            Vec3d at = Vec3d.ofBottomCenter(candidate);
            if (world.getWorldBorder().contains(candidate) && PartyLine.canStand(world, at))
                return new Point(world.getRegistryKey().getValue().toString(), at.x, at.y, at.z,
                        facing.getOpposite().getPositiveHorizontalDegrees(), 0);
        }
        return null;
    }

    private static void backToPier(ServerPlayerEntity player, ServerWorld world, BlockPos door, Direction facing) {
        Point back = stand(world, door, facing);
        if (back == null) PyreHallManager.toSpawn(player);
        else PyreHallManager.transfer(player, world, new Vec3d(back.x(), back.y(), back.z()), back.yaw(), back.pitch());
    }

    static void enter(ServerPlayerEntity player, BlockPos threshold, Direction facing) {
        ServerWorld world = player.getEntityWorld();
        BlockState anchor = world.getBlockState(threshold);
        if (!anchor.isOf(ModBlocks.PYRE_GATE_VEIL) || anchor.get(PyreGateVeilBlock.PIECE) != PyreGateLayout.VEIL_COLS / 2
                || anchor.get(PyreGateVeilBlock.FACING) != facing) return;
        String site = siteKey(world, threshold);
        Fight current = fightOf(player.getUuid());
        if (current != null && current.gate != null && current.gate.site.equals(site)) return;
        String problem = refusal(player, world, site);
        if (problem == null) problem = open(player, world, threshold, facing, site, group(player, world, threshold));
        if (problem != null) {
            if (world.getRegistryKey() == World.NETHER && !player.isCreative()) backToPier(player, world, threshold, facing);
            player.sendMessage(Text.literal(problem), true);
        }
    }

    private static String refusal(ServerPlayerEntity toucher, ServerWorld world, String site) {
        if (PyreHallManager.enrolled() == null || world.getServer().getWorld(PyreHall.WORLD) == null)
            return "The gate is quiet. (The Burned Throne Hall is unavailable; see the server log.)";
        if (world.getRegistryKey() == PyreHall.WORLD) return "The gate is quiet here.";
        if (world.getDifficulty() == Difficulty.PEACEFUL) return "The gate is quiet. (The Pyre King does not wake on Peaceful.)";
        if (!toucher.isAlive() || toucher.isCreative() || toucher.isSpectator()) return "Only a Survival or Adventure player can wake the Pyre King.";
        if (active(site)) return "The gate burns for another party. Wait for their fight to end.";
        if (elsewhere(toucher)) return "Finish your current fight first.";
        return null;
    }

    /** Sealed into, or inside, another boss's realm. */
    private static boolean elsewhere(ServerPlayerEntity player) {
        return BossAdmission.reserved(player) || GuardianArenaManager.inRealm(player) || HollowCryptManager.inRealm(player)
                || StormSummitManager.inRealm(player) || PyreHallManager.inRealm(player);
    }

    /**
     * Who goes: whoever crossed the fire, and everyone else in this world within 16 blocks of it who is alive in
     * Survival or Adventure and not already held by a fight.
     */
    private static List<ServerPlayerEntity> group(ServerPlayerEntity toucher, ServerWorld world, BlockPos threshold) {
        List<ServerPlayerEntity> group = new ArrayList<>(List.of(toucher));
        Vec3d at = Vec3d.ofCenter(threshold);
        for (ServerPlayerEntity p : world.getPlayers())
            if (p != toucher && p.squaredDistanceTo(at) <= RADIUS * RADIUS && p.isAlive() && !p.isCreative() && !p.isSpectator()
                    && !elsewhere(p)) group.add(p);
        return group;
    }

    private static String names(List<ServerPlayerEntity> group) {
        return String.join(", ", group.stream().map(p -> p.getName().getString()).toList());
    }

    /** Reserve the slot and save the party's return line before moving anyone. */
    private static String open(ServerPlayerEntity toucher, ServerWorld world, BlockPos threshold, Direction facing, String site, List<ServerPlayerEntity> group) {
        MinecraftServer server = world.getServer();
        ServerWorld realm = server.getWorld(PyreHall.WORLD);
        int slot = freeSlot(realm);
        if (slot < 0) return "The Pyre King is fighting elsewhere. Try again soon.";
        Point home = stand(world, threshold, facing);
        if (home == null) return "There is no safe footing on the bridge.";
        List<Point> homes = new ArrayList<>();
        for (Vec3d at : PartyLine.spots(world, new Vec3d(home.x(), home.y(), home.z()), home.yaw(), group.size()))
            homes.add(new Point(home.dimension(), at.x, at.y, at.z, home.yaw(), home.pitch()));
        if (!PyreHallManager.recordParty(group, homes))
            return "The gate is quiet. (Could not record your way back.)";
        Gate gate = new Gate(site, world.getRegistryKey(), threshold.toImmutable(), facing, server.getTicks());
        Fight fight = new Fight(gate, slot, PyreHallManager.slotCentre(slot));
        group.forEach(p -> fight.roster.add(p.getUuid()));
        fights.add(fight);
        PyreHallManager.raise(realm, slot);
        realm.getChunkManager().addTicket(PARTY_TICKET, new net.minecraft.util.math.ChunkPos(fight.centre), TICKET_RADIUS);
        light(world, threshold, facing, true);
        sound(world, threshold, SoundEvents.ENTITY_BLAZE_SHOOT, 2.4f, .5f);
        for (ServerPlayerEntity p : group)
            if (p != toucher) p.sendMessage(Text.literal(toucher.getName().getString() + " crossed the Burned Gate. The hall is opening."), false);
        toucher.sendMessage(Text.literal("The Burned Throne Hall opens for " + names(group) + "."), true);
        return null;
    }

    /**
     * A slot with no fight and no victors waiting, not being laid out for someone else and with no living player
     * standing in it. Ready slots first; else one to lay out. -1 if every slot is busy.
     */
    private static int freeSlot(ServerWorld realm) {
        int unbuilt = -1;
        for (int slot = 0; slot < PyreHall.SLOTS; slot++) {
            BlockPos centre = PyreHallManager.slotCentre(slot);
            if (fights.stream().anyMatch(fight -> fight.centre.equals(centre)) || PyreHallManager.releasing(centre) || PyreHallManager.building(slot)) continue;
            var area = PyreHall.footprint(centre);
            if (!realm.getPlayers(p -> p.isAlive() && !p.isSpectator() && area.contains(p.getEntityPos())).isEmpty()) continue;
            if (PyreHallManager.ready(slot)) return slot;
            if (unbuilt < 0) unbuilt = slot;
        }
        return unbuilt;
    }

    // ------------------------------------------------------------------ light

    /** Light the doorway as one picture. Only the bottom-centre tile needs a tick to clear stale light on reload. */
    static void light(ServerWorld world, BlockPos threshold, Direction facing, boolean lit) {
        BlockPos seal = threshold.offset(facing, PyreGateLayout.VEIL_BEHIND).up(PyreGateLayout.VEIL_DOWN);
        BlockState crest = world.getBlockState(seal);
        if (crest.isOf(ModBlocks.PYRE_SEAL) && crest.get(PyreSealBlock.LIT) != lit)
            world.setBlockState(seal, crest.with(PyreSealBlock.LIT, lit), Block.NOTIFY_LISTENERS);
        Direction across = facing.rotateYCounterclockwise();
        for (int row = 0; row < PyreGateLayout.VEIL_ROWS; row++)
            for (int col = 0; col < PyreGateLayout.VEIL_COLS; col++) {
                BlockPos pos = threshold.offset(across, col - PyreGateLayout.VEIL_COLS / 2).up(row);
                BlockState tile = world.getBlockState(pos);
                if (tile.isOf(ModBlocks.PYRE_GATE_VEIL) && tile.get(PyreGateVeilBlock.FACING) == facing
                        && tile.get(PyreGateVeilBlock.PIECE) == row * PyreGateLayout.VEIL_COLS + col && tile.get(PyreGateVeilBlock.LIT) != lit)
                    world.setBlockState(pos, tile.with(PyreGateVeilBlock.LIT, lit), Block.NOTIFY_LISTENERS);
            }
        if (lit) world.scheduleBlockTick(threshold, ModBlocks.PYRE_GATE_VEIL, 40);
    }

    // ------------------------------------------------------------------ parties

    /** Check before a command removes the current king or starts an intro in a reserved slot. */
    static String commandStartRefusal(BlockPos centre) {
        Fight fight = fightAt(centre);
        if (PyreHallManager.releasing(centre) || fight != null && fight.won) return "Wait for the hall to release the previous party.";
        if (fight != null && fight.king == null) return "The Burned Gate is bringing a party to this hall.";
        return null;
    }

    private static Fight fightAt(BlockPos centre) {
        for (Fight fight : fights) if (fight.centre.equals(centre)) return fight;
        return null;
    }

    /** Operators can start the same encounter in an occupied hall. An empty rehearsal has no party to release. */
    static boolean startInHall(ServerWorld realm, int slot, BlockPos centre, PyreKingEntity king) {
        Fight current = fightAt(centre);
        if (current != null) {
            // Replacing the king mid-fight keeps spectators and their surviving teammates together.
            current.king = king;
            return true;
        }
        var area = PyreHall.footprint(centre);
        var group = realm.getPlayers(p -> p.isAlive() && !p.isCreative() && !p.isSpectator() && area.contains(p.getEntityPos()) && !held(p.getUuid()));
        if (group.isEmpty()) return true;
        if (!PyreHallManager.recordParty(group, null)) {
            king.discard();
            return false;
        }
        Fight fight = new Fight(null, slot, centre);
        fight.king = king;
        group.forEach(p -> fight.roster.add(p.getUuid()));
        fight.standing.addAll(fight.roster);
        fights.add(fight);
        realm.getChunkManager().addTicket(PARTY_TICKET, new net.minecraft.util.math.ChunkPos(centre), TICKET_RADIUS);
        return true;
    }

    private static Fight fightOf(UUID id) {
        for (Fight fight : fights)
            if (fight.roster.contains(id)) return fight;
        return null;
    }

    public static boolean held(UUID id) {
        var enrolled = PyreHallManager.enrolled();
        return enrolled != null && enrolled.contains(id.toString());
    }

    /** A fallen fighter's slot, including the interval before their respawn is moved into spectator mode. */
    public static BlockPos spectatorSlot(UUID id) {
        Fight fight = fightOf(id);
        return fight != null && fight.king != null && !fight.standing.contains(id) ? fight.centre : null;
    }

    public static boolean spectatorViewer(PyreKingEntity king, ServerPlayerEntity player) {
        Fight fight = fightOf(player.getUuid());
        return fight != null && fight.king == king && !fight.standing.contains(player.getUuid());
    }

    public static boolean eligible(PyreKingEntity king, ServerPlayerEntity player) {
        for (Fight fight : fights) {
            if (fight.king == king) return !fight.won && fight.standing.contains(player.getUuid())
                    && player.isAlive() && !player.isSpectator() && !player.isCreative() && player.getEntityWorld() == king.getEntityWorld();
        }
        return spectatorSlot(player.getUuid()) == null;
    }

    static void leave(UUID id) {
        Fight fight = fightOf(id);
        if (fight != null) {
            fight.standing.remove(id);
            fight.roster.remove(id);
        }
    }

    private static void tick(MinecraftServer server) {
        ServerWorld realm = server.getWorld(PyreHall.WORLD);
        if (realm == null || PyreHallManager.enrolled() == null) return;
        int now = server.getTicks();
        for (Fight fight : List.copyOf(fights)) {
            if (fight.king == null) tickDeparting(server, realm, fight, now);
            else tickFighting(server, fight);
        }
        returnPlayers(server, realm);
    }

    /** Take the party as soon as its hall can tick the King and his intro. */
    private static void tickDeparting(MinecraftServer server, ServerWorld realm, Fight fight, int now) {
        Gate gate = fight.gate;
        ServerWorld world = server.getWorld(gate.world);
        Vec3d at = Vec3d.ofCenter(gate.threshold);
        for (UUID id : List.copyOf(fight.roster)) {
            ServerPlayerEntity p = server.getPlayerManager().getPlayer(id);
            if (p != null && p.isAlive() && !p.isCreative() && !p.isSpectator() && p.getEntityWorld() == world
                    && p.squaredDistanceTo(at) <= (RADIUS + STRAY) * (RADIUS + STRAY)) continue;
            fight.roster.remove(id);
            PyreHallManager.forgetEntry(id.toString());
            PyreHallManager.persist();
            if (p != null && p.isAlive()) p.sendMessage(Text.literal("You are too far from the gate. It leaves you behind."), false);
        }
        if (fight.roster.isEmpty() || world == null) { end(server, fight); return; }
        // Not before the slot is laid out and the ground from his throne to where they arrive is loaded and ticking.
        boolean ready = PyreHallManager.ready(fight.slot);
        if (!ready) PyreHallManager.raise(realm, fight.slot);
        if (!ready || !realm.shouldTickEntityAt(PyreHall.cell(fight.centre, 0, 7, -50)) || !realm.shouldTickEntityAt(fight.centre)
                || !realm.shouldTickEntityAt(BlockPos.ofFloored(PyreHall.arrival(fight.centre)))) {
            // Only two blocks of pier remain behind the fire while the new hall is loading.
            Vec3d towardBridge = Vec3d.of(gate.facing.getVector());
            for (UUID id : fight.roster) {
                ServerPlayerEntity p = server.getPlayerManager().getPlayer(id);
                if (p.getEntityPos().subtract(at).dotProduct(towardBridge) < -.8)
                    backToPier(p, world, gate.threshold, gate.facing);
            }
            if (now - gate.opened < GIVE_UP) return;
            for (UUID id : List.copyOf(fight.roster)) {
                ServerPlayerEntity p = server.getPlayerManager().getPlayer(id);
                PyreHallManager.forgetEntry(id.toString());
                if (p != null) p.sendMessage(Text.literal("The fire dies back. The Burned Throne Hall did not answer. Cross the fire again."), false);
            }
            PyreHallManager.persist();
            end(server, fight);
            return;
        }
        world.spawnParticles(ParticleTypes.FLAME, at.x, at.y + 1, at.z, 32, .6, 1, .6, .03);
        sound(world, gate.threshold, SoundEvents.ENTITY_GENERIC_EXPLODE.value(), 2f, .7f);
        List<ServerPlayerEntity> party = new ArrayList<>();
        for (UUID id : fight.roster) party.add(server.getPlayerManager().getPlayer(id));
        PyreHallManager.arriveAll(party, realm, fight.slot);
        fight.king = PyreHallManager.wake(realm, fight.centre, party);
        if (fight.king == null) {
            for (ServerPlayerEntity p : party) home(p, "The Pyre King does not wake. The gate lets you go.");
            end(server, fight);
            return;
        }
        fight.standing.addAll(fight.roster);
    }

    /** In the hall: the fight is won when he dies, and lost when nobody of the party is left standing in his slot. */
    private static void tickFighting(MinecraftServer server, Fight fight) {
        for (UUID id : List.copyOf(fight.roster)) {
            ServerPlayerEntity p = server.getPlayerManager().getPlayer(id);
            if (fight.gate == null && p != null && p.isAlive() && p.isCreative() && PyreHallManager.inRealm(p)) {
                // An operator switching to Creative steps out of the command-started party to inspect the hall.
                fight.roster.remove(id);
                PyreHallManager.withdraw(p);
            }
            if (p == null || !p.isAlive() || p.isCreative() || p.isSpectator() || !PyreHallManager.inRealm(p)
                    || !PyreHall.nearestCentre(p.getEntityPos()).equals(fight.centre)) fight.standing.remove(id);
        }
        if (fight.won) {
            if (!PyreHallManager.releasing(fight.centre)) end(server, fight);
            return;
        }
        if (fight.king.isDead()) {
            // The hall sends the victors home ten seconds on; until then this party keeps its slot and its gate.
            if (fight.gate != null) PyreHallManager.recordGateVictory(server, fight.roster);
            fight.won = true;
            return;
        }
        if (fight.king.isRemoved() || fight.standing.isEmpty()) {
            if (!fight.king.isRemoved()) fight.king.discard();
            end(server, fight);
        }
    }

    /** A member who dies or disconnects is out of the fight; while the hall is being prepared they simply never went. */
    private static void fall(ServerPlayerEntity player, String message) {
        for (Fight fight : fights) {
            if (!fight.roster.contains(player.getUuid())) continue;
            if (fight.king == null) {
                fight.roster.remove(player.getUuid());
                PyreHallManager.forgetEntry(player.getUuidAsString());
                PyreHallManager.persist();
            } else if (fight.standing.remove(player.getUuid()) && message != null && !fight.won && !fight.standing.isEmpty()) {
                player.sendMessage(Text.literal(message), false);
            }
        }
    }

    private static void end(MinecraftServer server, Fight fight) {
        fights.remove(fight);
        ServerWorld realm = server.getWorld(PyreHall.WORLD);
        if (realm != null) realm.getChunkManager().removeTicket(PARTY_TICKET, new net.minecraft.util.math.ChunkPos(fight.centre), TICKET_RADIUS);
        if (fight.gate == null) return;
        ServerWorld world = server.getWorld(fight.gate.world);
        BlockPos door = fight.gate.threshold;
        if (world != null && world.isChunkLoaded(door.getX() >> 4, door.getZ() >> 4))
            light(world, door, fight.gate.facing, false);
    }

    /** Resolve respawns and rejoins after the connection points at the live player, using the current fight. */
    private static void returnPlayers(MinecraftServer server, ServerWorld realm) {
        var enrolled = PyreHallManager.enrolled();
        if (enrolled.isEmpty()) return;
        for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
            if (!enrolled.contains(p.getUuidAsString()) || !p.isAlive() || p.networkHandler.player != p) continue;
            Fight fight = fightOf(p.getUuid());
            if (fight == null) {
                home(p, "The hall lets you go. You return to where you entered.");
            } else if (fight.king != null && !fight.standing.contains(p.getUuid())
                    && (!p.isSpectator() || p.getEntityWorld() != realm || !PyreHall.footprint(fight.centre).contains(p.getEntityPos()))) {
                PyreHallManager.spectate(p, realm, fight.centre);
            }
        }
    }

    private static void home(ServerPlayerEntity player, String message) {
        boolean gate = PyreHallManager.sendHome(player);
        player.sendMessage(Text.literal(gate ? message : "No way back was recorded; sent to world spawn."), false);
    }

    private static void sound(ServerWorld world, BlockPos at, SoundEvent event, float volume, float pitch) {
        world.playSound(null, at.getX() + .5, at.getY() + .5, at.getZ() + .5, event, SoundCategory.BLOCKS, volume, pitch);
    }

    static String status() {
        StringBuilder out = new StringBuilder();
        for (Fight fight : fights) out.append(" Hall party in slot ").append(fight.slot).append(": ")
                .append(fight.king == null ? "opening for " + fight.roster.size()
                        : fight.won ? "won, going home" : fight.standing.size() + "/" + fight.roster.size() + " standing").append('.');
        return out.toString();
    }

    /** For fixtures: whether a party from this doorway is on its way or fighting. */
    public static boolean active(World world, BlockPos threshold) {
        return active(siteKey(world, threshold));
    }

    private static boolean active(String site) {
        return fights.stream().anyMatch(fight -> fight.gate != null && fight.gate.site.equals(site));
    }
}
