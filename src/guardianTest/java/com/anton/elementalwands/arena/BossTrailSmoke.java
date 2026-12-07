package com.anton.elementalwands.arena;

import com.anton.elementalwands.data.EWAttachments;
import com.anton.elementalwands.world.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.block.Blocks;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/** Real generated destinations, the privacy boundary, discovery on arrival and both Nether legs. */
public final class BossTrailSmoke implements ModInitializer {
    private final List<TrailSite> legs = List.of(TrailSite.CHURCH, TrailSite.GRAVEYARD, TrailSite.AERIE, TrailSite.CROSSING, TrailSite.GATE);
    private ServerPlayerEntity player;
    private int ticks, leg, started;
    private BlockPos dest, church;
    private int surveyTicks, waiting, approachTicks, portalTicks, winsBeforeApproach;
    private boolean testingApproach, roadChecked, leadChecked;
    private int quietTicks;
    private final AtomicInteger pullMessages = new AtomicInteger();
    private final AtomicInteger crossingMessages = new AtomicInteger();
    private int replacementTicks;
    private boolean stalePortalPrepared;
    private long firstGraveyardOrigin, roadOrigin;
    private int roadTicks;
    /** The first pointer: ticks since the wand was handed over, the tick its reading came, and where it was taken. */
    private int introTicks, introAt = -1;
    private BlockPos introHome;
    private long introOrigin;
    private static final int[][] WALK = {{-38,-24},{-65,-65},{-80,-108},{-70,-150},{-50,-196},{-25,-232},
            {20,-245},{52,-222},{76,-184},{66,-144},{38,-104},{25,-60},{12,-24},{42,-32}};
    @Override public void onInitialize() {
        ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
            if (overlay && message.getString().equals("Your wand points to a new challenge.")) pullMessages.incrementAndGet();
            if (overlay && message.getString().equals("The trail continues in the Nether. Any lit portal will do, whenever you are ready."))
                crossingMessages.incrementAndGet();
        });
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            try { run(server); }
            catch (Throwable error) {
                error.printStackTrace();
                try { Files.writeString(Path.of("BOSS_TRAIL_FAILED.txt"), error.toString()); } catch (Exception ignored) {}
                server.stop(false);
            }
        });
    }
    private static void require(boolean ok, String msg) { if (!ok) throw new AssertionError(msg); }

    /**
     * A new player's wand points once, unasked, after a few seconds held under open sky, and the client pins its note.
     * It opens no follow window: two hundred blocks on, past the road reading's wait, the wand stays quiet until asked.
     */
    private void testFirstPointer(net.minecraft.nbt.NbtCompound data, net.minecraft.nbt.NbtCompound reading) {
        int step = introTicks++;
        if (step == 0) {
            require(!data.getBoolean("introduced", false), "The first pointer was spent before the wand was held");
            introHome = player.getBlockPos();
            // The host may still show the welcome. A reading waits behind any screen, so close it as a player would.
            var client = net.minecraft.client.MinecraftClient.getInstance();
            client.execute(() -> client.setScreen(null));
            player.setStackInHand(net.minecraft.util.Hand.OFF_HAND, com.anton.elementalwands.registry.ModItems.FRACTURED_WAND.getDefaultStack());
            return;
        }
        if (introAt < 0) {
            if (!reading.contains("sheet")) {
                require(step < 140, "Holding the wand under open sky at " + player.getBlockPos() + " gave no first reading");
                return;
            }
            require(step >= 70, "The first reading came after only " + step + " ticks with the wand");
            require(data.getBoolean("introduced", false), "The first reading did not spend the first pointer");
            introAt = step;
            introOrigin = reading.getLong("from", 0);
            player.teleport(player.getEntityWorld(), introHome.getX() + 200.5, introHome.getY(), introHome.getZ() + .5, Set.of(), 0, 0, true);
            return;
        }
        if (step < introAt + 440) {
            require(reading.getLong("from", 0) == introOrigin, "The first reading opened a follow window");
            if (step == introAt + 20) {
                require(com.anton.elementalwands.client.screen.TrailNote.showing(), "The first reading pinned no note; screen "
                        + net.minecraft.client.MinecraftClient.getInstance().currentScreen);
            }
            if (step == introAt + 439) {
                BossTrail.readWand(player);
                require(data.getCompoundOrEmpty(TrailSite.CHURCH.readingKey()).getLong("from", 0) != introOrigin,
                        "Show directions missed the church");
            }
            return;
        }
        // Give the asked reading time to reach the client, which takes the note down.
        if (step < introAt + 460) return;
        require(!com.anton.elementalwands.client.screen.TrailNote.showing(), "The asked reading left the first note up");
        player.setStackInHand(net.minecraft.util.Hand.OFF_HAND, net.minecraft.item.ItemStack.EMPTY);
        player.teleport(player.getEntityWorld(), introHome.getX() + .5, introHome.getY(), introHome.getZ() + .5, Set.of(), 0, 0, true);
        introAt = -2;
        // The rest of the church leg keeps its own time limit.
        started = ticks;
        System.out.println("FIRST POINTER VERIFIED once, with its note until asked and no follow window");
    }
    private void run(MinecraftServer server) throws Exception {
        ticks++;
        if (player == null) {
            require(ticks < 600, "Hosted player did not join");
            if (ticks < 30 || server.getPlayerManager().getPlayerList().isEmpty()) return;
            // The connected host acknowledges teleports and receives the same chunk tickets as a traveller.
            player = server.getPlayerManager().getPlayerList().getFirst();
            player.changeGameMode(net.minecraft.world.GameMode.CREATIVE);
            player.getAbilities().flying = true;
            player.sendAbilitiesUpdate();
            player.teleport(server.getOverworld(), 0.5, 130, 0.5, Set.of(), 0, 0, true);
            player.setAttached(EWAttachments.AFFINITY, "FIRE");
            player.giveItemStack(com.anton.elementalwands.registry.ModItems.BASIC_SPELL_BOOK.getDefaultStack());
            com.anton.elementalwands.world.AtlasWindowChecks.run();
        }
        if (leg >= legs.size()) {
            checkBuiltPortal(server);
            return;
        }
        var site = legs.get(leg);
        require(ticks - started < 4200, "Timed out on " + site + " at " + player.getBlockPos() + " target " + dest);
        var data = player.getAttachedOrCreate(EWAttachments.ATLAS);
        if (testingApproach) {
            testEntrance(site);
            return;
        }
        var reading = data.getCompoundOrEmpty(site.readingKey());
        if (site == TrailSite.CROSSING && !stalePortalPrepared && data.contains("target/" + site.id)) {
            // Load a saved arrow to a portal that went out while its owner was away.
            require(!reading.contains("sheet"), "The crossing played a reading after the Roc win");
            data.put(site.readingKey(), data.getCompoundOrEmpty(TrailSite.AERIE.readingKey()).copy());
            rememberBrokenPortal();
            stalePortalPrepared = true;
        }
        if (!leadChecked) {
            if (site == TrailSite.CROSSING && data.contains("portal")) return;
            require(!reading.contains("sheet"), "A reading played without Show directions on " + site);
            if (!data.contains("target/" + site.id) || ++quietTicks < 80) return;
            // Three advancing victories have leads. The gate shares the Roc's notice with the crossing.
            require(pullMessages.get() == Math.min(leg, 3), "Unexpected pull notice count on " + site + ": " + pullMessages.get());
            leadChecked = true;
            System.out.println("QUIET LEAD VERIFIED " + site + ", action-bar notices " + pullMessages.get());
            // The church's Show directions follows the first pointer, below.
            if (site != TrailSite.AERIE && site != TrailSite.CHURCH) {
                if (site == TrailSite.CROSSING) require(crossingMessages.get() == 0, "Unrequested Nether instructions");
                BossTrail.readWand(player);
                require(data.getCompoundOrEmpty(site.readingKey()).contains("from"), "Show directions missed " + site);
                return;
            }
        }
        if (site == TrailSite.CHURCH && introAt != -2) {
            testFirstPointer(data, reading);
            return;
        }
        if (site == TrailSite.CROSSING && replacementTicks < 450) {
            replacementTicks++;
            if (replacementTicks == 1) {
                // Lose another portal in the requested road window. The normal pulse delay still applies.
                player.setStackInHand(net.minecraft.util.Hand.OFF_HAND, com.anton.elementalwands.registry.ModItems.FRACTURED_WAND.getDefaultStack());
                var target = BlockPos.fromLong(data.getLong("target/" + site.id, 0));
                var pos = player.getBlockPos();
                if (Math.hypot(target.getX() - pos.getX(), target.getZ() - pos.getZ()) < 64)
                    player.teleport(player.getEntityWorld(), pos.getX() + 192.5, pos.getY(), pos.getZ() + .5, Set.of(), 0, 0, true);
                rememberBrokenPortal();
            }
            if (replacementTicks >= 40 && replacementTicks < 399)
                require(!reading.contains("sheet"), "Replacement bypassed the road reading delay");
            if (replacementTicks == 450) {
                require(reading.contains("sheet"), "An active road window missed the replacement destination");
                require(crossingMessages.get() == 1, "Expected Nether instructions only on the requested crossing reading");
                player.setStackInHand(net.minecraft.util.Hand.OFF_HAND, net.minecraft.item.ItemStack.EMPTY);
                System.out.println("REPLACEMENT VERIFIED inside and outside the road window");
            }
            return;
        }
        if (site == TrailSite.GRAVEYARD && waiting <= 320) {
            if (!reading.contains("from")) return;
            if (waiting == 0) {
                firstGraveyardOrigin = reading.getLong("from", 0);
                player.teleport(player.getEntityWorld(), church.getX() + 7.5, church.getY() + 2,
                        church.getZ() + .5, Set.of(), 0, 0, true);
            } else {
                require(reading.getLong("from", 0) == firstGraveyardOrigin, "Trail repeated while lingering at the church");
                if (waiting == 320) {
                    BossTrail.readWand(player);
                    require(reading.getLong("from", 0) != firstGraveyardOrigin, "Show directions did not replay the trail");
                }
            }
            waiting++;
            return;
        }
        if (site == TrailSite.GRAVEYARD && surveyTicks < WALK.length * 32) {
            // Travel an arc of real terrain and read the wand outside the church. Keep this sheet for the native UI test.
            if (surveyTicks % 32 == 0) {
                int[] d = WALK[surveyTicks / 32];
                player.teleport(player.getEntityWorld(), church.getX() + d[0] + .5, church.getY() + 5,
                        church.getZ() + d[1] + .5, Set.of(), 145, 0, true);
            }
            surveyTicks++;
            return;
        }
        if (dest == null && site == TrailSite.AERIE && !roadChecked) {
            // The held wand stays quiet on the road until its owner asks for directions. Then it repeats the reading
            // after two hundred blocks without the hub.
            int step = roadTicks++;
            if (step == 0) {
                var from = player.getBlockPos();
                roadOrigin = from.asLong();
                player.setStackInHand(net.minecraft.util.Hand.OFF_HAND, com.anton.elementalwands.registry.ModItems.FRACTURED_WAND.getDefaultStack());
                player.teleport(player.getEntityWorld(), from.getX() + 200.5, from.getY() + 20, from.getZ() + .5, Set.of(), 0, 0, true);
                return;
            }
            if (step < 60) {
                require(!reading.contains("sheet"), "The wand read itself on the road without being asked");
                return;
            }
            if (step == 60) {
                BossTrail.readWand(player);
                long asked = data.getCompoundOrEmpty(site.readingKey()).getLong("from").orElseThrow();
                require(asked != roadOrigin, "Show directions gave no reading on the road");
                roadOrigin = asked;
                var from = BlockPos.fromLong(roadOrigin);
                player.teleport(player.getEntityWorld(), from.getX() + 200.5, from.getY(), from.getZ() + .5, Set.of(), 0, 0, true);
                return;
            }
            require(roadTicks < 800, "The held wand gave no road reading after 200 blocks");
            if (reading.getLong("from", 0) == roadOrigin) return;
            player.setStackInHand(net.minecraft.util.Hand.OFF_HAND, net.minecraft.item.ItemStack.EMPTY);
            roadChecked = true;
            System.out.println("ROAD READING VERIFIED after " + roadTicks + " ticks");
        }
        if (dest == null) {
            if (!data.contains("target/" + site.id) || !reading.contains("sheet")) return;
            dest = BlockPos.fromLong(data.getLong("target/" + site.id, 0));
            var from = BlockPos.fromLong(reading.getLong("from", 0));
            double dx = dest.getX() - from.getX(), dz = dest.getZ() - from.getZ(), reach = Math.hypot(dx, dz);
            double off = Math.abs(net.minecraft.util.math.MathHelper.wrapDegrees(
                    Math.toDegrees(reading.getFloat("angle", Float.NaN) - Math.atan2(dz, dx))));
            // The saved origin is a whole block, so allow for the wand's place inside it.
            require(reach < 8 ? !Double.isNaN(off) : off <= Math.toDegrees(Math.atan2(2, reach)) + .5,
                    "Wand bearing misses " + site + " by " + off + " degrees");
            var view = com.anton.elementalwands.world.TravelAtlas.view(player, "", 0);
            require(!view.contains("target/" + site.id), "Undiscovered target reached client sheet");
            if (site == TrailSite.GRAVEYARD) {
                BossTrail.readWand(player);
                view = TravelAtlas.view(player, "", 0);
                var ink = view.getByteArray("ink").orElseThrow();
                require(ink.length == TravelAtlas.SIDE * TravelAtlas.SIDE && view.contains("facing"), "Missing filled-map terrain or player arrow");
                java.util.Set<Byte> shades = new java.util.HashSet<>();
                int explored = 0;
                for (byte pixel : ink) if (pixel != 0) { explored++; shades.add(pixel); }
                require(explored > 2000 && explored < ink.length && shades.size() >= 4, "Terrain or exploration boundary was lost");
                require(view.contains(TrailSite.CHURCH.id) && !view.contains(site.id), "Map revealed an undiscovered graveyard");
                var notes = view.getCompoundOrEmpty("notes");
                require(notes.contains(FieldDiscovery.CHURCH.id) && notes.contains(FieldDiscovery.SPELL_BOOK.id)
                        && !notes.contains(site.id), "Field notes exposed an objective or missed a discovery");
                require(!notes.getCompoundOrEmpty(FieldDiscovery.SPELL_BOOK.id).contains("place"),
                        "An item was marked as a structure");
                view.putString("lead", site.id);
                net.minecraft.nbt.NbtIo.writeCompressed(view, Path.of("BOSS_TRAIL_MAP.nbt"));
            }
            if (site == TrailSite.CHURCH) {
                // Reload the first reading in the earliest playtest's atlas format, which kept one of eight directions.
                data.putString("readingSheet", reading.getString("sheet", ""));
                data.putLong("from", reading.getLong("from", 0));
                data.putInt("direction", 3);
                data.remove(site.readingKey());
                var migrated = TravelAtlas.view(player, "", 0);
                var upgraded = data.getCompoundOrEmpty(site.readingKey());
                require(!data.contains("readingSheet") && migrated.getLong("from", 0) == reading.getLong("from", 0)
                        && Math.abs(migrated.getFloat("angle", 0) - (float)(3 * Math.PI / 4)) < 1e-4f
                        && upgraded.getString("sheet", "").equals(reading.getString("sheet", "")),
                        "Old wand reading did not survive upgrade");
                require(!migrated.getCompoundOrEmpty("notes").contains(site.id), "A bearing revealed a journal entry");
                data.put(site.readingKey(), reading);
                // Tiles that earlier builds kept inside the player save move to the player's own map file.
                var oldInk = new byte[TravelAtlas.SIDE * TravelAtlas.SIDE];
                oldInk[5] = 25;
                var oldTile = new net.minecraft.nbt.NbtCompound();
                oldTile.putByteArray("ink", oldInk);
                var oldPages = new net.minecraft.nbt.NbtCompound();
                oldPages.put("O/900/900", oldTile);
                data.put("pages", oldPages);
                var moved = TravelAtlas.view(player, "O/460800/460800", 0);
                require(!data.contains("pages") && moved.getByteArray("ink").orElseThrow()[5] == 25
                        && Files.exists(server.getSavePath(net.minecraft.util.WorldSavePath.ROOT)
                                .resolve("elementalwands/atlas/" + player.getUuidAsString() + ".dat")),
                        "Tiles from the old player save did not move to the map file");
            }
            winsBeforeApproach = data.getInt("wins", 0);
            approachTicks = 0;
            testingApproach = true;
            approach(site, 28);
            return;
        }
        var view = com.anton.elementalwands.world.TravelAtlas.view(player, "", 0);
        if (!view.contains(site.id)) return;
        require(view.contains("ink") && view.contains("you"), "Uncharted arrival at " + site);
        if (site == TrailSite.CROSSING) {
            var nether = server.getWorld(World.NETHER);
            player.teleport(nether, 0.5, 80, 0.5, Set.of(), 0, 0, true);
        } else {
            if (site == TrailSite.CHURCH) church = dest;
            BossTrail.victory(server, List.of(player.getUuidAsString()), site, dest);
            require((data.getInt("wins", 0) & site.win) != 0, "Missing roster credit for " + site);
        }
        System.out.println("TRAIL VERIFIED " + site + " " + dest);
        dest = null;
        leadChecked = false;
        quietTicks = 0;
        started = ticks;
        if (++leg == legs.size()) {
            require(TrailSite.next(data.getInt("wins", 0), true) == null, "Trail did not finish");
            require(TrailSite.next(TrailSite.AERIE.win, false) == TrailSite.CHURCH, "Off-order win skipped a lead");
        }
    }
    private void testEntrance(TrailSite site) {
        approachTicks++;
        var chart = TravelAtlas.view(player, "", 0);
        var notes = chart.getCompoundOrEmpty("notes");
        var pins = chart.getLongArray(site.id).orElse(new long[0]);
        if (approachTicks <= 60) {
            require(!notes.contains(site.id) && pins.length == 0, "Discovered " + site + " outside its entrance radius");
            if (approachTicks == 60) approach(site, 27);
            return;
        }
        require(approachTicks < 300, "No entrance stamp at 27 blocks for " + site + " from " + player.getBlockPos() + " to " + dest);
        if (!notes.contains(site.id)) return;
        require(Arrays.stream(pins).filter(pin -> pin == dest.asLong()).count() == 1, "Incorrect entrance stamp for " + site);
        require(notes.getCompoundOrEmpty(site.id).getLong("place", 0) == dest.asLong(), "Wrong field note location for " + site);
        require(player.getBlockPos().getSquaredDistance(dest) == 27 * 27, "Player drifted from boundary for " + site);
        require(chart.getInt("wins", 0) == winsBeforeApproach, "Discovery advanced the boss trail at " + site);
        System.out.println("ENTRANCE VERIFIED " + site + " from " + player.getBlockPos() + " to " + dest);
        testingApproach = false;
        player.teleport(player.getEntityWorld(), dest.getX() + .5, dest.getY() + 1, dest.getZ() + .5, Set.of(), 0, 0, true);
    }

    private void approach(TrailSite site, int distance) {
        // Cross a chunk boundary on the ground at the aerie and approach the church from the air.
        var spot = site == TrailSite.AERIE ? dest.east(distance) : dest.up(distance);
        player.teleport(player.getEntityWorld(), spot.getX() + .5, spot.getY(), spot.getZ() + .5, Set.of(),
                distance == 28 ? 90 : -90, distance == 28 ? 85 : -85, true);
    }

    private static final BlockPos BUILT_PORTAL = new BlockPos(15, 240, 0);

    private void rememberBrokenPortal() {
        var pos = player.getBlockPos();
        var gone = new BlockPos(pos.getX(), player.getEntityWorld().getTopYInclusive(), pos.getZ());
        require(!player.getEntityWorld().getBlockState(gone).isOf(Blocks.NETHER_PORTAL), "Expected a broken portal");
        player.getAttachedOrCreate(EWAttachments.ATLAS).putLong("portal", gone.asLong());
    }

    private void checkBuiltPortal(MinecraftServer server) throws Exception {
        var world = server.getOverworld();
        var edge = BUILT_PORTAL;
        if (portalTicks++ == 0) {
            player.teleport(world, edge.getX() + 28.5, edge.getY(), edge.getZ() + .5, Set.of(), 90, 0, true);
            // The nearest portal block is at the right-hand edge of a complete 2x3 opening.
            for (int x = -2; x <= 1; x++) for (int y = -1; y <= 3; y++) {
                boolean frame = x == -2 || x == 1 || y == -1 || y == 3;
                if (frame) world.setBlockState(edge.add(x, y, 0), Blocks.OBSIDIAN.getDefaultState());
            }
            world.setBlockState(edge, Blocks.FIRE.getDefaultState());
            require(world.getBlockState(edge).isOf(Blocks.NETHER_PORTAL), "Fixture could not light the obsidian portal");
            return;
        }
        var data = player.getAttachedOrCreate(EWAttachments.ATLAS);
        var chart = TravelAtlas.view(player, "", 0);
        var pins = chart.getLongArray(TrailSite.CROSSING.id).orElse(new long[0]);
        long count = Arrays.stream(pins).filter(pin -> BlockPos.fromLong(pin).isWithinDistance(edge, 5)).count();
        if (portalTicks <= 65) {
            require(count == 0, "Player-built portal was discovered from 28 blocks");
            if (portalTicks == 65)
                player.teleport(world, edge.getX() + 27.5, edge.getY(), edge.getZ() + .5, Set.of(), -90, 0, true);
            return;
        }
        require(portalTicks < 300, "Player-built portal was missed at 27 blocks");
        if (count == 0) return;
        require(count == 1 && Arrays.stream(pins).anyMatch(pin -> pin == edge.asLong()), "Player-built portal stamp moved or duplicated");
        require(data.getLong("portal", 0) == edge.asLong(), "The working portal was not saved for wand directions");
        require(chart.getCompoundOrEmpty("notes").getCompoundOrEmpty(TrailSite.CROSSING.id).getLong("place", 0) != edge.asLong(),
                "A second crossing replaced the original field note");
        require(pullMessages.get() == 3, "A pull notice repeated or played after the final win");
        Files.writeString(Path.of("BOSS_TRAIL_PASSED.txt"), "Five quiet leads, one unasked first pointer with its note and no follow window, three victory action-bar notices, requested and road readings, 27-block entrance stamps, chart, field notes, boss progression and Nether handoff passed.");
        server.stop(false);
    }
}
