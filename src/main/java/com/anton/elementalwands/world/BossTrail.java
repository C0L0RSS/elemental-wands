package com.anton.elementalwands.world;

import com.anton.elementalwands.church.GuardianChurchManager;
import com.anton.elementalwands.crypt.HollowCryptManager;
import com.anton.elementalwands.data.EWAttachments;
import com.anton.elementalwands.data.WizardAffinity;
import com.anton.elementalwands.end.EndIntro;
import com.anton.elementalwands.entity.GuardianIntro;
import com.anton.elementalwands.entity.firstwizard.FirstWizardChangeScene;
import com.anton.elementalwands.entity.necromancer.NecromancerIntro;
import com.anton.elementalwands.entity.necromancer.NecromancerTransformScene;
import com.anton.elementalwands.entity.pyreking.PyreKingIntro;
import com.anton.elementalwands.hall.PyreHallManager;
import com.anton.elementalwands.item.AbstractWandItem;
import com.anton.elementalwands.network.AtlasSheet;
import com.anton.elementalwands.network.WandBearing;
import com.anton.elementalwands.summit.StormAerie;
import com.anton.elementalwands.summit.StormRocIntro;
import com.anton.elementalwands.util.SpellCastVisuals;
import java.util.*;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityWorldChangeEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.*;
import net.fabricmc.fabric.api.networking.v1.*;
import net.minecraft.block.Blocks;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.*;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.*;
import net.minecraft.structure.StructureStart;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.*;
import net.minecraft.world.Heightmap;
import net.minecraft.world.World;
import net.minecraft.world.gen.structure.Structure;
import org.slf4j.LoggerFactory;

/**
 * Private bearings. Destination positions stay on the server until a player visits the site. A client can still
 * work a position out from two readings taken apart, which is accepted for an arch that points straight at it.
 */
public final class BossTrail {
    private static final ChunkTicketType TICKET = Registry.register(Registries.TICKET_TYPE,
            Identifier.of("elementalwands", "trail_search"), new ChunkTicketType(0, ChunkTicketType.FOR_LOADING));
    private static final Map<UUID, Travel> travellers = new HashMap<>();
    private static Lookup active;
    /** Road readings continue this long after the traveller last asked for directions, in ticks. */
    private static final int FOLLOW = 12000;
    /** A road reading waits this long after the last one, in ticks. */
    private static final int PULSE_WAIT = 400;
    /** Blocks of travel that earn a road reading, and the shorter walk that earns one after straying off the line. */
    private static final int PULSE_TRAVEL = 192, PULSE_STRAY = 24;
    private static final double PULSE_TURN_DEGREES = 20;
    /** Road readings stop this close to the destination, where the landmark itself is in view. */
    private static final int ARRIVED = 32;
    /** A search that found nothing is repeated only after this much travel from where it began. */
    private static final int SEARCH_AGAIN = 1024;
    /** Checks, a second apart, that a new player has held the wand under open sky before it first points the way. */
    private static final int FIRST_WAIT = 5;
    private static final class Travel {
        TrailSite leg;
        int retry, request, sheetRequest, pulse, follow;
        /** Checks in a row that a player still waiting for the first reading has held the wand under open sky. */
        int outdoors;
        boolean exhausted, readingRequested;
        /** Where the last complete search found nothing. */
        BlockPos searched;
        /** A search that ran out of time, kept so the next one carries on from it. */
        Lookup parked;
    }
    private record Lookup(ServerPlayerEntity owner, ServerWorld world, TrailSite site, SpreadSearch search, long started,
                          BlockPos origin) {}
    private BossTrail() {}

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(BossTrail::tick);
        AtlasStore.init();
        ServerEntityWorldChangeEvents.AFTER_PLAYER_CHANGE_WORLD.register((player, from, to) -> travel(player).leg = null);
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            travellers.remove(handler.getPlayer().getUuid());
            AtlasStore.close(handler.getPlayer());
        });
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> { closeSearch(); travellers.clear(); });
    }
    private static Travel travel(ServerPlayerEntity p) { return travellers.computeIfAbsent(p.getUuid(), key -> new Travel()); }

    public static void recoverVictories(ServerPlayerEntity p) {
        var data = TravelAtlas.data(p);
        int old = data.getInt("wins", 0), wins = old;
        String id = p.getUuidAsString();
        if (GuardianChurchManager.sites().stream().anyMatch(s -> s.rewardPlayers != null && s.rewardPlayers.contains(id)
                && (s.phase == GuardianChurchManager.Phase.RESTORING || s.phase == GuardianChurchManager.Phase.RESTORED))) wins |= TrailSite.CHURCH.win;
        if (HollowCryptManager.hasTrailVictory(id)) wins |= TrailSite.GRAVEYARD.win;
        if (StormAerie.hasTrailVictory(id)) wins |= TrailSite.AERIE.win;
        if (PyreHallManager.hasTrailVictory(id)) wins |= TrailSite.GATE.win;
        if (old != wins) data.putInt("wins", wins);
    }

    public static void victory(MinecraftServer server, Collection<String> victors, TrailSite site, BlockPos source) {
        for (String id : victors) {
            var p = server.getPlayerManager().getPlayer(UUID.fromString(id));
            if (p == null) continue; // The owning encounter's durable roster is reconciled on login.
            var data = TravelAtlas.data(p);
            data.putInt("wins", data.getInt("wins", 0) | site.win);
            data.putLong("source/" + site.id, source.asLong());
        }
    }

    private static boolean eligible(ServerPlayerEntity p) {
        return p.isAlive() && !p.isSpectator() && EWAttachments.getAffinity(p) != WizardAffinity.NONE;
    }
    private static TrailSite next(ServerPlayerEntity p) {
        var dimension = p.getEntityWorld().getRegistryKey();
        if (dimension != World.OVERWORLD && dimension != World.NETHER) return null;
        return TrailSite.next(TravelAtlas.data(p).getInt("wins", 0), dimension == World.NETHER);
    }
    public static void sendSheet(ServerPlayerEntity p, String request, int zoom) {
        var t = travel(p);
        int now = p.getEntityWorld().getServer().getTicks();
        if (now < t.sheetRequest) return;
        t.sheetRequest = now + 2;
        var sheet = TravelAtlas.view(p, request, zoom);
        sheet.putString("request", request);
        var leg = next(p);
        if (leg != null) sheet.putString("lead", leg.id);
        sheet.putBoolean("exhausted", t.exhausted);
        var dimension = p.getEntityWorld().getRegistryKey();
        if (dimension != World.OVERWORLD && dimension != World.NETHER) sheet.putBoolean("away", true);
        if (ServerPlayNetworking.canSend(p, AtlasSheet.ID)) ServerPlayNetworking.send(p, new AtlasSheet(sheet));
    }
    public static void readWand(ServerPlayerEntity p) {
        if (!eligible(p) || next(p) == null) return;
        var t = travel(p);
        int now = p.getEntityWorld().getServer().getTicks();
        if (now < t.request) return;
        t.request = now + 60;
        if (guide(p, now, true)) return;
        p.sendMessage(Text.literal(!t.exhausted ? "Your wand is searching for the trail. The sparks will appear when it finds one."
                : next(p) == TrailSite.CROSSING ? "Your wand found no ruined portal near here. Light any Nether portal to continue the trail."
                : "Your wand found no trail near here. Travel on and it will search again."), true);
    }

    /** Walking into an entrance is the surest sighting, whichever side the player came from. */
    public static void entered(ServerPlayerEntity p, TrailSite site, BlockPos at) {
        boolean nether = p.getEntityWorld().getRegistryKey() == World.NETHER;
        if (!eligible(p) || !nether && p.getEntityWorld().getRegistryKey() != World.OVERWORLD) return;
        if (nether == (site.landmark.source == FieldDiscovery.Source.NETHER)) seen(p, site.landmark, at);
    }
    private static boolean holdsWand(ServerPlayerEntity p) {
        return p.getMainHandStack().getItem() instanceof AbstractWandItem || p.getOffHandStack().getItem() instanceof AbstractWandItem;
    }
    private static void tick(MinecraftServer server) {
        if (active != null) tickSearch(server);
        int now = server.getTicks();
        for (var p : server.getPlayerManager().getPlayerList()) {
            int phase = now + p.getId();
            if (phase % 5 != 0 || !eligible(p)) continue;
            var world = p.getEntityWorld();
            boolean nether = world.getRegistryKey() == World.NETHER;
            if (!nether && world.getRegistryKey() != World.OVERWORLD) {
                travel(p).leg = null;
                continue;
            }
            TravelAtlas.survey(p, (phase / 5) & 3);
            if (phase % 20 != 0) continue;
            var data = TravelAtlas.data(p);
            TravelAtlas.rememberPosition(data, nether, p.getBlockPos());
            LandmarkEntrances.discover(p, nether);
            guide(p, now, false);
        }
    }

    static void seen(ServerPlayerEntity p, FieldDiscovery place, BlockPos at) {
        TravelAtlas.discover(p, place, at);
        var leg = TrailSite.forLandmark(place);
        if (leg != null && usable(p.getEntityWorld(), leg, at)) TravelAtlas.data(p).putLong("known/" + leg.id, at.asLong());
    }
    private static boolean usable(ServerWorld world, TrailSite site, BlockPos pos) {
        if (!world.getWorldBorder().contains(pos)) return false;
        if (site != TrailSite.CHURCH) return true;
        var church = GuardianChurchManager.siteAt(world, pos);
        return church == null || church.phase != GuardianChurchManager.Phase.RESTORED && church.phase != GuardianChurchManager.Phase.RESTORING;
    }
    /** Returns whether a reading was shown. */
    private static boolean guide(ServerPlayerEntity p, int now, boolean requested) {
        var t = travel(p);
        var data = TravelAtlas.data(p);
        var site = next(p);
        if (site != t.leg) {
            t.leg = site;
            t.retry = 0;
            t.exhausted = false;
            t.readingRequested = false;
            t.searched = null;
            t.follow = 0;
            t.parked = null;
        }
        if (site == null) return false;
        if (!data.getBoolean("introduced", false)) {
            // The unasked first reading is for a new player. A win, a found church or an earlier reading means they know the way.
            if (site != TrailSite.CHURCH || data.getInt("wins", 0) != 0 || data.contains("known/" + site.id)
                    || data.contains(site.readingKey())) {
                data.putBoolean("introduced", true);
            } else if (!requested) {
                t.outdoors = holdsWand(p) && underSky(p) && !watchingCinematic(p) ? t.outdoors + 1 : 0;
            }
        }
        if (requested) {
            // Asking is what the first pointer teaches, even if the search is still running when the player leaves.
            data.putBoolean("introduced", true);
            t.readingRequested = true;
            t.follow = now + FOLLOW;
        }
        // The crossing and the gate are two sides of the same lead after the Roc victory.
        var lead = site == TrailSite.CROSSING ? TrailSite.GATE : site;
        if (!data.contains("noticedLead")) {
            // Existing saves may already have delivered this lead as a reading.
            boolean delivered = data.contains(lead.readingKey())
                    || lead == TrailSite.GATE && data.contains(TrailSite.CROSSING.readingKey());
            data.putString("noticedLead", delivered ? lead.id : "");
        }
        var world = p.getEntityWorld();
        Long packed = data.getLong("known/" + site.id).orElse(null);
        if (packed == null) packed = data.getLong("target/" + site.id).orElse(null);
        if (site == TrailSite.CROSSING && data.contains("portal")) {
            var portal = BlockPos.fromLong(data.getLong("portal", 0));
            var chunk = world.getChunkManager().getWorldChunk(portal.getX() >> 4, portal.getZ() >> 4);
            if (chunk == null || chunk.getBlockState(portal).isOf(Blocks.NETHER_PORTAL)) packed = portal.asLong();
            else {
                // A broken portal's bearing no longer belongs on the map.
                data.remove("portal");
                data.remove("known/" + site.id);
                data.remove(site.readingKey());
                packed = data.getLong("target/" + site.id).orElse(null);
            }
        }
        if (packed != null && !usable(world, site, BlockPos.fromLong(packed))) {
            data.remove("known/" + site.id);
            data.remove("target/" + site.id);
            data.remove(site.readingKey());
            packed = null;
        }
        if (packed == null && site == TrailSite.CHURCH) {
            // Recorded sites include churches built in old worlds without a natural structure start.
            var nearby = GuardianChurchManager.sites().stream()
                    .filter(s -> s.phase == GuardianChurchManager.Phase.RUINED && s.anchor().isWithinDistance(p.getBlockPos(), 512))
                    .min(Comparator.comparingDouble(s -> s.anchor().getSquaredDistance(p.getBlockPos())));
            if (nearby.isPresent()) {
                packed = LandmarkEntrances.entrance(nearby.get()).asLong();
                data.putLong("target/" + site.id, packed);
            }
        }
        if (packed == null) {
            if (active != null || now < t.retry) return false;
            // A complete search found nothing in reach. Looking again from the same ground would only repeat it.
            if (t.searched != null && t.searched.isWithinDistance(p.getBlockPos(), SEARCH_AGAIN)) return false;
            if (!world.getServer().getSaveProperties().getGeneratorOptions().shouldGenerateStructures()) {
                t.exhausted = true;
                return false;
            }
            beginSearch(p, site, now);
            return false;
        }
        if (site != TrailSite.CHURCH && !lead.id.equals(data.getString("noticedLead", "")) && !watchingCinematic(p)) {
            p.sendMessage(Text.literal("Your wand points to a new challenge."), true);
            data.putString("noticedLead", lead.id);
        }
        // A new player's wand points once without being asked. Later readings wait for Show directions.
        boolean first = !t.readingRequested && t.outdoors >= FIRST_WAIT && !data.getBoolean("introduced", false);
        // A request stands until its first reading, however long the search takes: the hotbar line promised sparks.
        if (now >= t.follow && !t.readingRequested && !first) return false;
        var target = BlockPos.fromLong(packed);
        Vec3d origin = SpellCastVisuals.wandTip(p);
        double dx = target.getX() + .5 - origin.x, dz = target.getZ() + .5 - origin.z;
        // The arch points straight at the destination. Only the direction leaves the server.
        float angle = (float)Math.atan2(dz, dx);
        var last = data.getCompound(site.readingKey()).orElse(null);
        boolean asked = t.readingRequested;
        if (!asked) {
            if (dx * dx + dz * dz < ARRIVED * ARRIVED) {
                t.follow = 0;
                // A new player who walked up to the church has no need of the first pointer.
                if (first) data.putBoolean("introduced", true);
                return false;
            }
            if (!first && (now < t.pulse || !holdsWand(p))) return false;
        }
        if (!asked && last != null) {
            // With an earlier bearing, wait for travel or a change of direction before repeating it.
            var from = BlockPos.fromLong(last.getLong("from", 0));
            double moved = Math.hypot(origin.x - from.getX() - .5, origin.z - from.getZ() - .5);
            float old = last.getFloat("angle", (float)(last.getInt("direction", 0) * Math.PI / 4));
            double turn = Math.abs(MathHelper.wrapDegrees(Math.toDegrees(angle - old)));
            if (moved < PULSE_TRAVEL && (moved < PULSE_STRAY || turn < PULSE_TURN_DEGREES)) return false;
        }
        t.readingRequested = false;
        t.pulse = now + PULSE_WAIT;
        if (asked) t.follow = now + FOLLOW;
        // The first reading opens no follow window: the next one waits for Show directions.
        data.putBoolean("introduced", true);
        boolean crossing = site == TrailSite.CROSSING;
        var reading = TravelAtlas.child(data, site.readingKey());
        reading.putLong("from", BlockPos.ofFloored(origin).asLong());
        reading.putFloat("angle", angle);
        reading.remove("direction");
        reading.putString("sheet", TravelAtlas.key(world.getRegistryKey() == World.NETHER, BlockPos.ofFloored(origin)));
        if (ServerPlayNetworking.canSend(p, WandBearing.ID)) {
            ServerPlayNetworking.send(p, new WandBearing(world.getRegistryKey().getValue(), origin, angle, crossing, first));
        } else {
            // Draw the same bearing with vanilla sparks for clients without the trail renderer.
            for (int i = 0; i <= 8; i++) {
                double fraction = i / 8.0;
                double distance = fraction * WandBearing.REACH;
                world.spawnParticles(p, crossing ? ParticleTypes.WITCH : ParticleTypes.END_ROD, false, false,
                        origin.x + distance * Math.cos(angle), origin.y + WandBearing.rise(fraction),
                        origin.z + distance * Math.sin(angle), 1, 0, 0, 0, 0);
            }
        }
        // The crossing is a doorway, not a destination. Say so before anyone walks to a ruin they do not need.
        if (crossing && asked) p.sendMessage(Text.literal(
                "The trail continues in the Nether. Any lit portal will do, whenever you are ready."), true);
        return true;
    }

    /** Nothing but leaves over the player's head. The arch needs the room, and a cave or a house is no place to point from. */
    private static boolean underSky(ServerPlayerEntity p) {
        var pos = p.getBlockPos();
        return pos.getY() >= p.getEntityWorld().getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, pos.getX(), pos.getZ());
    }

    private static boolean watchingCinematic(ServerPlayerEntity player) {
        return GuardianIntro.watching(player) || NecromancerIntro.watching(player) || NecromancerTransformScene.watching(player)
                || StormRocIntro.watching(player) || PyreKingIntro.watching(player) || EndIntro.watching(player)
                || FirstWizardChangeScene.watching(player);
    }

    private static void beginSearch(ServerPlayerEntity p, TrailSite site, int now) {
        var world = p.getEntityWorld();
        var t = travel(p);
        t.retry = now + 2400;
        t.exhausted = false;
        t.searched = null;
        var origin = p.getBlockPos();
        var parked = t.parked;
        t.parked = null;
        // A search that ran out of time carries on where it stopped, unless its owner has since moved on.
        if (parked != null && parked.site == site && parked.world == world && parked.origin.isWithinDistance(origin, 256)) {
            active = new Lookup(p, world, site, parked.search, System.nanoTime(), parked.origin);
            return;
        }
        var registry = world.getRegistryManager().getOrThrow(RegistryKeys.STRUCTURE);
        var entries = registry.streamEntries().filter(e -> site.matches(e.registryKey().getValue())).toList();
        active = new Lookup(p, world, site, new SpreadSearch(world, origin, entries, TICKET, 12), System.nanoTime(), origin);
    }

    /** A ruined portal on the sea bed or sealed underground makes a poor lead. */
    private static boolean openToSky(ServerWorld world, RegistryEntry<Structure> entry, StructureStart start) {
        if (entry.getKey().map(key -> key.getValue().getPath().endsWith("_ocean")).orElse(false)) return false;
        var box = start.getBoundingBox();
        var centre = box.getCenter();
        var chunks = world.getChunkManager();
        int surface = chunks.getChunkGenerator().getHeightOnGround(centre.getX(), centre.getZ(),
                Heightmap.Type.WORLD_SURFACE_WG, world, chunks.getNoiseConfig());
        return box.getMaxY() >= surface - 2;
    }

    private static void tickSearch(MinecraftServer server) {
        var job = active;
        var p = job.owner;
        if (server.getPlayerManager().getPlayer(p.getUuid()) != p || !eligible(p) || p.getEntityWorld() != job.world || next(p) != job.site) {
            closeSearch();
            // A death or a brief step into another realm must not cost the full retry wait.
            var waiting = travellers.get(p.getUuid());
            if (waiting != null) waiting.retry = server.getTicks() + 100;
            return;
        }
        try {
            boolean complete = false;
            if (System.nanoTime() - job.started < 120_000_000_000L) {
                boolean done = job.search.step((entry, start) -> {
                    if (job.site == TrailSite.CROSSING && !openToSky(job.world, entry, start)) return false;
                    var pos = StructureArrival.template(entry, start);
                    if (pos == null) pos = start.getBoundingBox().getCenter();
                    if (!usable(job.world, job.site, pos)) return false;
                    TravelAtlas.data(p).putLong("target/" + job.site.id, pos.asLong());
                    return true;
                });
                if (!done) return;
                complete = true;
            }
            var t = travel(p);
            t.retry = server.getTicks() + 2400;
            t.exhausted = !TravelAtlas.data(p).contains("target/" + job.site.id);
            if (t.exhausted && complete) t.searched = job.origin;
            // A search cut short by its time limit resumes from the same candidate on the retry timer.
            else if (t.exhausted) {
                job.search.pause();
                t.parked = job;
            }
        } catch (RuntimeException e) {
            LoggerFactory.getLogger("elementalwands-trail").warn("Could not finish landmark search", e);
            travel(p).exhausted = true;
        }
        closeSearch();
    }
    private static void closeSearch() {
        if (active != null) active.search.close();
        active = null;
    }
}
