package com.anton.elementalwands.greed;

import com.mojang.authlib.GameProfile;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.block.Blocks;
import net.minecraft.state.property.Properties;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.ScreenshotRecorder;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.mob.CreeperEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.passive.SheepEntity;
import net.minecraft.entity.passive.WanderingTraderEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.network.ClientConnection;
import net.minecraft.network.NetworkSide;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.c2s.common.SyncedClientOptions;
import net.minecraft.network.packet.s2c.play.PlayerListS2CPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.PlayerManager;
import net.minecraft.server.network.ConnectedClientData;
import net.minecraft.server.network.ServerPlayNetworkHandler;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.village.TradeOffer;
import net.minecraft.world.GameMode;
import net.minecraft.world.GameRules;

/**
 * Greed in a live world, hosted by {@code integrated_fixture_host}: what touched, covered and taken mobs do to a
 * simulated player, then a frozen lineup of every level on several mobs and the bite's poses, saved as screenshots
 * for review. Receipt prefix {@code GREED}; screenshots land in {@code build/integrated-fixture-host/screenshots/greed/}.
 */
public final class GreedSmoke implements ModInitializer {
    private static final UUID PLAYER = UUID.fromString("6c7a1e9e-5a52-4a41-9c1d-3e7a1f0b9e01");
    private static final int FLOOR = 99, Y = 100;
    private static volatile String shot;
    private static volatile boolean shotTaken;

    private final List<Step> steps = new ArrayList<>();
    private final List<String> passed = new ArrayList<>();
    private int index, waited, joinTicks;
    private boolean finished;
    private ServerPlayerEntity dummy;

    private record Step(String name, Runnable start, BooleanSupplier done, int timeout) {}

    @Override public void onInitialize() {
        ServerTickEvents.END_SERVER_TICK.register(this::tick);
        if (FabricLoader.getInstance().getEnvironmentType() == EnvType.CLIENT) ClientShots.register();
    }

    // ---- The run ---------------------------------------------------------------------------------------

    private void tick(MinecraftServer server) {
        if (finished) return;
        if (camera(server) == null) return;
        if (++joinTicks < 60) return;
        try {
            if (steps.isEmpty()) plan(server);
            Step step = steps.get(index);
            if (waited == 0) step.start().run();
            waited++;
            if (step.done().getAsBoolean()) {
                passed.add(step.name());
                index++;
                waited = 0;
                if (index == steps.size()) finish(server, null);
            } else if (waited > step.timeout()) throw new AssertionError("timed out: " + step.name());
        } catch (Throwable failure) {
            finish(server, failure);
        }
    }

    private void finish(MinecraftServer server, Throwable failure) {
        finished = true;
        try {
            if (failure == null) Files.writeString(Path.of("GREED_PASSED.txt"), String.join("\n", passed) + "\n");
            else Files.writeString(Path.of("GREED_FAILED.txt"), "Passed: " + passed + "\nFailed: " + failure + "\n");
        } catch (Exception ignored) {}
        if (failure != null) failure.printStackTrace();
        server.getTickManager().setFrozen(false);
        server.stop(false);
    }

    private static ServerPlayerEntity camera(MinecraftServer server) {
        for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) if (!p.getUuid().equals(PLAYER)) return p;
        return null;
    }

    private static void require(boolean ok, String what) { if (!ok) throw new AssertionError(what); }

    private void plan(MinecraftServer server) throws Exception {
        var commands = server.getCommandManager().getDispatcher().getRoot().getChild("ew");
        require(commands != null && commands.getChild("greed") != null, "Greed commands are missing");
        require(commands.getChild("watcher") == null, "Paused ink watchers are active in normal play");
        passed.add("greed is available and the watcher prototype is absent from normal commands");

        ServerWorld world = server.getOverworld();
        world.getGameRules().get(GameRules.DO_MOB_SPAWNING).set(false, server);
        world.getGameRules().get(GameRules.DO_DAYLIGHT_CYCLE).set(false, server);
        world.getGameRules().get(GameRules.DO_WEATHER_CYCLE).set(false, server);
        world.getGameRules().get(GameRules.NATURAL_REGENERATION).set(false, server);
        world.setTimeOfDay(6000);
        for (int x = -12; x <= 40; x++) for (int z = -16; z <= 44; z++) world.setBlockState(new BlockPos(x, FLOOR, z), Blocks.GRASS_BLOCK.getDefaultState());
        dummy = player(server, world, PLAYER, "GreedTarget", 0.5, Y, -10.5);
        dummy.changeGameMode(GameMode.SURVIVAL);
        dummy.onTeleportationDone();
        // The camera waits near the scene from the start, so its chunks are loaded on the client by the screenshots.
        camera(server).teleport(world, 10.5, Y + 10, -20.5, Set.of(), 0, 20, false);

        // -- Touched: a zombie walks to a thrown diamond, keeps it, is paid by the thrower, and spills it on death.
        MobEntity[] zombie = new MobEntity[1];
        ItemEntity[] diamond = new ItemEntity[1];
        steps.add(new Step("a touched zombie takes a thrown item and becomes persistent", () -> {
            zombie[0] = mob(world, EntityType.ZOMBIE, 0.5, -0.5, false);
            GreedMobs.setLevel(zombie[0], GreedRules.TOUCHED);
            require(!zombie[0].isPersistent(), "The zombie was already persistent before picking anything up");
            // A drop on the far edge of a block can be out of reach from the neighbouring path node.
            diamond[0] = new ItemEntity(world, 5.94, Y, -0.5, new ItemStack(Items.DIAMOND, 3));
            diamond[0].setVelocity(Vec3d.ZERO);
            diamond[0].setPickupDelay(0);
            diamond[0].setThrower(dummy);
            world.spawnEntity(diamond[0]);
        }, () -> diamond[0].isRemoved() && GreedHoard.of(zombie[0]).size() == 1
                && GreedHoard.of(zombie[0]).getFirst().isOf(Items.DIAMOND) && GreedHoard.of(zombie[0]).getFirst().getCount() == 3
                && zombie[0].isPersistent() && GreedMobs.bribed(zombie[0], dummy), 300));
        steps.add(new Step("a touched zombie spills what it took when killed", () ->
                zombie[0].damage(world, world.getDamageSources().playerAttack(dummy), 1000),
                () -> count(world, Items.DIAMOND) == 3 && GreedHoard.of(zombie[0]).isEmpty(), 20));

        // -- Touched: a cow discarded while holding loot (as peaceful difficulty does) still drops it.
        MobEntity[] cow = new MobEntity[1];
        steps.add(new Step("a discarded hoarder spills its hoard", () -> {
            cow[0] = mob(world, EntityType.COW, 10.5, -0.5, true);
            GreedMobs.setLevel(cow[0], GreedRules.TOUCHED);
            ItemEntity emerald = new ItemEntity(world, 10.5, Y, -0.5, new ItemStack(Items.EMERALD, 2));
            emerald.setPickupDelay(0);
            world.spawnEntity(emerald);
            require(GreedHoard.take(cow[0], emerald), "the cow could not take the emerald");
            cow[0].discard();
        }, () -> count(world, Items.EMERALD) == 2, 20));

        var horse = new net.minecraft.entity.passive.HorseEntity[1];
        steps.add(new Step("a newly tamed horse gives back its hoard alive", () -> {
            horse[0] = (net.minecraft.entity.passive.HorseEntity) mob(world, EntityType.HORSE, 14.5, -2.5, true);
            require(GreedMobs.setLevel(horse[0], GreedRules.TOUCHED) == GreedRules.TOUCHED, "wild horse ineligible");
            var item = new ItemEntity(world, 14.5, Y, -2.5, new ItemStack(Items.AMETHYST_SHARD, 4));
            item.setPickupDelay(0);
            world.spawnEntity(item);
            require(GreedHoard.take(horse[0], item), "horse did not take the amethyst");
            horse[0].setTame(true);
        }, () -> horse[0].isAlive() && GreedMobs.level(horse[0]) == GreedRules.NONE
                && GreedHoard.of(horse[0]).isEmpty() && count(world, Items.AMETHYST_SHARD) == 4, 40));

        // -- Touched: a creeper beside a player never lights up.
        MobEntity[] creeper = new MobEntity[1];
        steps.add(new Step("a touched creeper next to a player never explodes", () -> {
            dummy.teleport(world, 20.5, Y, -0.5, Set.of(), 0, 0, false);
            creeper[0] = mob(world, EntityType.CREEPER, 22.5, -0.5, false);
            GreedMobs.setLevel(creeper[0], GreedRules.TOUCHED);
        }, () -> {
            require(creeper[0].isAlive(), "the touched creeper exploded");
            require(creeper[0].getTarget() == null, "the touched creeper took a target");
            return waited > 100 && ((CreeperEntity) creeper[0]).getFuseSpeed() <= 0;
        }, 140));

        // -- A running bite lands on the first tick in reach, regardless of the length of the chase.
        steps.add(new Step("clear the creeper", () -> creeper[0].discard(), () -> true, 2));
        charge(world, EntityType.COW, GreedRules.COVERED, .5, "Covered cow");
        charge(world, EntityType.ZOMBIE, GreedRules.TAKEN, 20.5, "Taken zombie");

        MobEntity[] taken = new MobEntity[1];
        long[] blockedAt = {-1};
        steps.add(new Step("solid cover stops an open-mouthed charge even inside bite range", () -> {
            dummy.teleport(world, 20.5, Y, 21.11, Set.of(), 0, 0, false);
            dummy.onTeleportationDone();
            dummy.setHealth(20);
            dummy.setVelocity(Vec3d.ZERO);
            taken[0] = mob(world, EntityType.ZOMBIE, 20.5, 27.5, false);
            GreedMobs.setLevel(taken[0], GreedRules.TAKEN);
            taken[0].setTarget(dummy);
        }, () -> {
            var bite = taken[0].getAttached(GreedContent.BITE);
            require(dummy.getHealth() == 20 && (bite == null || !bite.snapped()), "bite through cover");
            if (blockedAt[0] < 0) {
                if (bite == null || world.getTime() - bite.since() < GreedRules.TAKEN_BITE.openTicks()) return false;
                // Thin enough that the teeth are in reach across the barrier.
                var bars = Blocks.IRON_BARS.getDefaultState().with(Properties.EAST, true).with(Properties.WEST, true);
                for (int x = 16; x <= 24; x++) for (int y = Y; y < Y + 3; y++)
                    world.setBlockState(new BlockPos(x, y, 21), bars);
                taken[0].refreshPositionAndAngles(20.5, Y, 21.89, 180, 0);
                taken[0].setVelocity(Vec3d.ZERO);
                blockedAt[0] = world.getTime();
            }
            if (world.getTime() - blockedAt[0] < 10) return false;
            for (int x = 16; x <= 24; x++) for (int y = Y; y < Y + 3; y++)
                world.setBlockState(new BlockPos(x, y, 21), Blocks.AIR.getDefaultState());
            return true;
        }, 200));

        // -- Touched merchant and sheep, through the same use callback a click fires.
        steps.add(new Step("a touched trader marks prices up and a touched sheep keeps its wool", () -> {
            taken[0].discard();
            WanderingTraderEntity trader = (WanderingTraderEntity) mob(world, EntityType.WANDERING_TRADER, 30.5, -0.5, true);
            GreedMobs.setLevel(trader, GreedRules.TOUCHED);
            require(!trader.getOffers().isEmpty(), "the trader has no offers");
            UseEntityCallback.EVENT.invoker().interact(dummy, world, Hand.MAIN_HAND, trader, null);
            for (TradeOffer offer : trader.getOffers())
                require(offer.getSpecialPrice() == GreedRules.markup(offer.getOriginalFirstBuyItem().getCount()), "a trade was not marked up");
            GreedMobs.setLevel(trader, GreedRules.NONE);
            for (TradeOffer offer : trader.getOffers()) require(offer.getSpecialPrice() == 0, "a cured trader kept its markup");
            trader.discard();
            SheepEntity sheep = (SheepEntity) mob(world, EntityType.SHEEP, 33.5, -0.5, true);
            GreedMobs.setLevel(sheep, GreedRules.TOUCHED);
            dummy.setStackInHand(Hand.MAIN_HAND, new ItemStack(Items.SHEARS));
            require(UseEntityCallback.EVENT.invoker().interact(dummy, world, Hand.MAIN_HAND, sheep, null) == ActionResult.FAIL,
                    "a touched sheep let itself be sheared");
            sheep.discard();
        }, () -> true, 5));

        // -- Who can carry it, and the pending tag a natural spawn leaves.
        MobEntity[] tagged = new MobEntity[1];
        steps.add(new Step("eligibility and the natural-spawn tag", () -> {
            MobEntity bat = mob(world, EntityType.BAT, 36.5, -0.5, true);
            require(GreedMobs.setLevel(bat, GreedRules.TAKEN) == GreedRules.NONE && GreedMobs.level(bat) == 0, "a bat took greed");
            bat.discard();
            MobEntity villager = mob(world, EntityType.VILLAGER, 36.5, 2.5, true);
            require(GreedMobs.setLevel(villager, GreedRules.TAKEN) == GreedRules.TOUCHED, "a villager went past touched");
            villager.discard();
            tagged[0] = EntityType.SKELETON.create(world, SpawnReason.NATURAL);
            tagged[0].refreshPositionAndAngles(36.5, Y, 5.5, 0, 0);
            tagged[0].addCommandTag(GreedSpread.PENDING + GreedRules.COVERED);
            world.spawnEntity(tagged[0]);
        }, () -> {
            if (GreedMobs.level(tagged[0]) != GreedRules.COVERED || !tagged[0].getCommandTags().isEmpty()) return false;
            tagged[0].discard();
            return true;
        }, 20));

        // -- The lineup for review: frozen, every level on six mobs, then the bite's poses.
        lineup(server, world);
    }

    private void charge(ServerWorld world, EntityType<?> type, int level, double x, String kind) {
        MobEntity[] attacker = {null};
        long[] opened = {-1}, hit = {-1}, reopened = {-1};
        var timing = GreedRules.bite(level);
        double damage = GreedRules.biteDamage(level, type == EntityType.COW ? 0 : 3);
        steps.add(new Step(kind + " opens while running and damages on first contact", () -> {
            dummy.teleport(world, x, Y, 20.5, Set.of(), 0, 0, false);
            dummy.onTeleportationDone();
            dummy.setVelocity(Vec3d.ZERO);
            dummy.setHealth(20);
            attacker[0] = mob(world, type, x, 28.5, false);
            require(GreedMobs.setLevel(attacker[0], level) == level, kind + " could not be infected");
        }, () -> {
            MobEntity mob = attacker[0];
            var pose = mob.getAttached(GreedContent.BITE);
            long now = world.getTime();
            var a = mob.getBoundingBox();
            var b = dummy.getBoundingBox();
            double gap = Math.hypot(Math.max(0, Math.max(a.minX - b.maxX, b.minX - a.maxX)),
                    Math.max(0, Math.max(a.minZ - b.maxZ, b.minZ - a.maxZ)));
            if (pose != null && !pose.snapped() && opened[0] < 0) {
                require(gap > timing.reach() + 2, kind + " opened too late");
                opened[0] = pose.since();
            }
            if (gap > timing.reach() || Math.abs(dummy.getY() - mob.getY()) > 1.25
                    || !mob.canSee(dummy) || GreedRules.yawGap(mob.getHeadYaw(),
                    GreedRules.yawTo(dummy.getX() - mob.getX(), dummy.getZ() - mob.getZ())) > 38) {
                require(dummy.getHealth() == 20 && (pose == null || !pose.snapped()), kind + " hit early");
                return false;
            }
            require(opened[0] >= 0 && now - opened[0] >= timing.openTicks(), kind + " never opened in pursuit");
            require(pose != null && pose.snapped() && pose.since() == now, kind + " waited after contact");
            require(Math.abs(20 - dummy.getHealth() - damage) < .01, kind + " damage on contact: " + (20 - dummy.getHealth()));
            hit[0] = now;
            passed.add(kind + " opened " + opened[0] + ", reached and hit " + now + ", gap " + gap + ", damage " + damage);
            return true;
        }, 300));
        steps.add(new Step(kind + " pursues the retreating player and bites again after cooldown", () -> {
            // Move only the player. The same mob must resume the chase without a new target command.
            dummy.teleport(world, x, Y, 16.5, Set.of(), 0, 0, false);
            dummy.onTeleportationDone();
            dummy.setVelocity(Vec3d.ZERO);
        }, () -> {
            MobEntity mob = attacker[0];
            long now = world.getTime(), elapsed = now - hit[0];
            var pose = mob.getAttached(GreedContent.BITE);
            if (pose != null && !pose.snapped() && reopened[0] < 0) {
                require(pose.since() >= hit[0] + timing.recover(), kind + " skipped recovery");
                reopened[0] = pose.since();
            }
            if (pose == null || !pose.snapped() || pose.since() == hit[0]) {
                require(Math.abs(20 - dummy.getHealth() - damage) < .01, kind + " damaged again without a new snap");
                return false;
            }
            require(elapsed >= timing.interval(), kind + " snapped twice during cooldown");
            require(reopened[0] > hit[0] && pose.since() == now && mob.getTarget() == dummy,
                    kind + " did not reopen and pursue the same player");
            require(Math.abs(20 - dummy.getHealth() - 2 * damage) < .01, kind + " second bite missed");
            passed.add(kind + " reopened " + reopened[0] + ", hit again " + now + ", remaining health " + dummy.getHealth());
            mob.discard();
            return true;
        }, timing.interval() + 150));
    }

    // ---- Screenshots -----------------------------------------------------------------------------------

    private static final EntityType<?>[] KINDS = {EntityType.COW, EntityType.ZOMBIE, EntityType.CREEPER, EntityType.SPIDER, EntityType.SHEEP, EntityType.PIG};
    private static final int ROW0 = 14, ROW_GAP = 6, COL_GAP = 4;

    private void lineup(MinecraftServer server, ServerWorld world) {
        MobEntity[][] mobs = new MobEntity[3][KINDS.length];
        steps.add(new Step("lineup placed", () -> {
            dummy.teleport(world, 0.5, Y, -14.5, Set.of(), 0, 0, false);
            for (int row = 0; row < 3; row++) for (int col = 0; col < KINDS.length; col++) {
                double x = col * COL_GAP + .5, z = ROW0 + row * ROW_GAP + .5;
                mobs[row][col] = mob(world, KINDS[col], x, z, true);
                GreedMobs.setLevel(mobs[row][col], row + 1);
            }
            MobEntity villager = mob(world, EntityType.VILLAGER, KINDS.length * COL_GAP + .5, ROW0 + .5, true);
            GreedMobs.setLevel(villager, GreedRules.TOUCHED);
        }, () -> waited > 20, 40));
        // Frozen, the clock stops, so each picture shows exactly the pose asked for.
        steps.add(new Step("frozen", () -> server.getTickManager().setFrozen(true), () -> waited > 10, 20));
        double midX = (KINDS.length - 1) * COL_GAP * .5 + .5;
        shoot(server, "lineup-day", midX, Y + 7, ROW0 - 9, 0, 30);
        String[] rows = {"touched", "covered", "taken"};
        for (int row = 0; row < 3; row++) {
            double z = ROW0 + row * ROW_GAP + .5;
            shoot(server, rows[row] + "-left", 4.5, Y + 2.6, z - 6, 0, 14);
            shoot(server, rows[row] + "-right", 16.5, Y + 2.6, z - 6, 0, 14);
        }
        // Taken cow and zombie from the side and from behind.
        for (int col = 0; col < 2; col++) {
            String kind = col == 0 ? "cow" : "zombie";
            double x = col * COL_GAP + .5, z = ROW0 + 2 * ROW_GAP + .5;
            shoot(server, "taken-" + kind + "-side", x + 5, Y + 1.8, z, 90, 10);
            shoot(server, "taken-" + kind + "-back", x + .5, Y + 2.6, z + 5.5, 180, 18);
        }
        // Freeze each phase independently. Pursuit may last far longer than a fixed attack animation.
        int[] ages = {-1, 0, 2, 5, 60, 0, 3, 7};
        for (int col = 0; col < KINDS.length; col++) {
            String kind = KINDS[col].getUntranslatedName();
            int c = col;
            for (int i = 0; i < ages.length; i++) {
                if (col >= 2 && i != 3) continue;
                int age = ages[i];
                boolean snapped = i >= 5;
                String phase = age < 0 ? "rest" : (snapped ? "snap-" : "charge-") + age;
                steps.add(new Step("bite pose " + kind + " " + phase, () -> {
                    if (age < 0) mobs[2][c].removeAttached(GreedContent.BITE);
                    else mobs[2][c].setAttached(GreedContent.BITE, new GreedContent.BitePose(world.getTime() - age, snapped));
                }, () -> true, 2));
                double x = col * COL_GAP + .5, z = ROW0 + 2 * ROW_GAP + .5;
                if (col < 2) shoot(server, "bite-" + kind + "-" + phase,
                        x + 2.25, Y + (col == 0 ? .1 : .48), z - (col == 0 ? 2 : 1.65), 60, 12);
                else shoot(server, "bite-" + kind + "-open", x + 1.42, Y + (c == 2 ? .12 : c == 4 ? -.18 : -.52),
                        z - 2.48, 33, 10);
            }
        }
        steps.add(new Step("night", () -> {
            for (MobEntity[] row : mobs) for (MobEntity m : row) m.removeAttached(GreedContent.BITE);
            world.setTimeOfDay(18000);
        }, () -> waited > 10, 20));
        shoot(server, "lineup-night-16", midX, Y + 4, ROW0 - 16, 0, 10);
        shoot(server, "lineup-night-40", midX, Y + 6, ROW0 - 40, 0, 6);
        steps.add(new Step("day", () -> world.setTimeOfDay(6000), () -> waited > 10, 20));
        shoot(server, "lineup-day-40", midX, Y + 6, ROW0 - 40, 0, 6);
    }

    private void shoot(MinecraftServer server, String name, double x, double y, double z, float yaw, float pitch) {
        steps.add(new Step("screenshot " + name, () -> {
            ServerPlayerEntity eye = camera(server);
            eye.changeGameMode(GameMode.SPECTATOR);
            eye.teleport(server.getOverworld(), x, y, z, Set.of(), yaw, pitch, false);
            shotTaken = false;
            shot = name;
        }, () -> shotTaken, 400));
    }

    /** The client half: takes the screenshot the server asked for once the view has settled. */
    private static final class ClientShots {
        private static String pending;
        private static int settle;

        static void register() {
            ClientTickEvents.END_CLIENT_TICK.register(c -> {
                String want = shot;
                if (want == null || shotTaken) { pending = null; return; }
                if (!want.equals(pending)) { pending = want; settle = 0; return; }
                c.options.hudHidden = true;
                if (++settle < 25) return;
                shot = null;
                take(c, "greed/" + want + ".png");
            });
        }

        private static void take(MinecraftClient c, String name) {
            try { Files.createDirectories(c.runDirectory.toPath().resolve("screenshots/greed")); } catch (Exception e) { throw new RuntimeException(e); }
            // The step only moves on once the file is written.
            ScreenshotRecorder.saveScreenshot(c.runDirectory, name, c.getFramebuffer(), 1, message -> shotTaken = true);
        }
    }

    // ---- Helpers ---------------------------------------------------------------------------------------

    private static MobEntity mob(ServerWorld world, EntityType<?> type, double x, double z, boolean still) {
        MobEntity mob = (MobEntity) type.create(world, SpawnReason.COMMAND);
        mob.refreshPositionAndAngles(x, Y, z, 180, 0);
        mob.setHeadYaw(180);
        mob.setBodyYaw(180);
        if (still) mob.setPersistent();
        // Out of frame, so a zombie or skeleton in the sun does not burn.
        world.setBlockState(BlockPos.ofFloored(x, Y + 14, z), Blocks.STONE.getDefaultState());
        if (still) mob.setAiDisabled(true);
        world.spawnEntity(mob);
        return mob;
    }

    private static int count(ServerWorld world, net.minecraft.item.Item item) {
        int n = 0;
        for (ItemEntity e : world.getEntitiesByClass(ItemEntity.class, new net.minecraft.util.math.Box(-40, 90, -40, 60, 120, 60), e -> e.getStack().isOf(item)))
            n += e.getStack().getCount();
        return n;
    }

    @SuppressWarnings("unchecked")
    private static ServerPlayerEntity player(MinecraftServer server, ServerWorld world, UUID uuid, String name, double x, double y, double z) throws Exception {
        GameProfile profile = new GameProfile(uuid, name);
        ServerPlayerEntity player = new ServerPlayerEntity(server, world, profile, SyncedClientOptions.createDefault());
        ClientConnection connection = new ClientConnection(NetworkSide.SERVERBOUND) {
            @Override public void send(Packet<?> packet) {}
            @Override public void send(Packet<?> packet, io.netty.channel.ChannelFutureListener listener) {}
            @Override public void send(Packet<?> packet, io.netty.channel.ChannelFutureListener listener, boolean flush) {}
            @Override public void flush() {}
            @Override public boolean isOpen() { return true; }
        };
        player.networkHandler = new ServerPlayNetworkHandler(server, connection, player, ConnectedClientData.createDefault(profile, false));
        player.setPosition(x, y, z);
        var field = PlayerManager.class.getDeclaredField("playerMap");
        field.setAccessible(true);
        ((Map<UUID, ServerPlayerEntity>) field.get(server.getPlayerManager())).put(uuid, player);
        server.getPlayerManager().getPlayerList().add(player);
        camera(server).networkHandler.sendPacket(PlayerListS2CPacket.entryFromPlayer(List.of(player)));
        world.onPlayerConnected(player);
        player.setLoaded(true);
        return player;
    }
}
