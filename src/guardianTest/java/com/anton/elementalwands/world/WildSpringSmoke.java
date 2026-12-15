package com.anton.elementalwands.world;

import com.anton.elementalwands.client.screen.WandHubScreen;
import com.anton.elementalwands.client.WandWelcome;
import com.anton.elementalwands.data.EWAttachments;
import com.anton.elementalwands.item.AbstractWandItem;
import com.anton.elementalwands.registry.ModItems;
import com.anton.elementalwands.spring.SpringClusterBlock;
import com.anton.elementalwands.spring.SpringContent;
import com.anton.elementalwands.spring.SpringRules;
import com.anton.elementalwands.spring.SpringWellheadEntity;
import com.anton.elementalwands.spring.WildSpringStructure;
import com.anton.elementalwands.util.SpellCombat;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Pattern;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.tutorial.TutorialStep;
import net.minecraft.client.util.ScreenshotRecorder;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.command.CommandOutput;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.GameMode;
import net.minecraft.world.Heightmap;

/** Hosted smoke test for the live structure, chart, charge hook, block drops and growth. */
public final class WildSpringSmoke implements ModInitializer {
    private static final Pattern COORDINATES = Pattern.compile("\\[(-?\\d+), (-?\\d+), (-?\\d+)]");
    private final AtomicInteger captured = new AtomicInteger();
    private static final boolean LEGACY = "prepare-legacy".equals(System.getProperty("ew.fixture.phase"));
    private static final boolean PREPARE_RESTART = LEGACY || "prepare".equals(System.getProperty("ew.fixture.phase"));
    private static final boolean RESUME = Boolean.getBoolean("ew.fixture.resume");
    private static final SpringRules.Oddity[] SCENES = SpringRules.Oddity.values();
    private volatile int shot;
    private int settle, waiting;
    private volatile BlockPos focus;
    private volatile boolean reviewing;
    private final Map<BlockPos, BlockState> scenery = new LinkedHashMap<>();
    private final List<MobEntity> paused = new ArrayList<>();
    private BlockPos core;
    private BlockPos harvested;
    private BlockPos blocked;
    private BlockPos unsupported;
    private long harvestTime;
    private int ticks;
    private boolean done;

    @Override
    public void onInitialize() {
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.options == null) return;
            client.options.tutorialStep = TutorialStep.NONE;
            if (client.world == null || client.player == null) return;
            WandWelcome.reset();
            if (client.currentScreen instanceof WandHubScreen) client.setScreen(null);
            // The oddity views are for judging the scenes, so they leave the HUD out.
            client.options.hudHidden = reviewing;
            int frame = shot;
            BlockPos at = focus;
            if (frame <= 0 || at == null || client.currentScreen != null || client.getOverlay() != null
                    || client.player.getBlockPos().getSquaredDistance(at) > 100
                    || !(client.world.getBlockEntity(at) instanceof SpringWellheadEntity)
                    || !client.worldRenderer.isRenderingReady(at) || !client.worldRenderer.isRenderingReady(at.down())) return;
            if (!com.anton.elementalwands.client.SpringClient.inReach(client)) {
                throw new AssertionError("Spring present but missing from the client resonance display at " + at);
            }
            client.getToastManager().clear();
            if (++settle < (frame == 1 ? 45 : 6)) return;
            settle = 0;
            shot = -frame;
            ScreenshotRecorder.saveScreenshot(client.runDirectory, "wild-spring-" + frame + ".png",
                    client.getFramebuffer(), 1, message -> {
                        captured.incrementAndGet();
                        shot = 0;
                    });
        });
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (done || server.getPlayerManager().getPlayerList().isEmpty()) return;
            try {
                tick(server, server.getPlayerManager().getPlayerList().getFirst());
            } catch (Throwable error) {
                error.printStackTrace();
                finish("FAILED", error.toString());
            }
        });
    }

    private void tick(MinecraftServer server, ServerPlayerEntity player) throws Exception {
        ServerWorld world = server.getOverworld();
        if (shot != 0) {
            require(++waiting < 600, "timed out waiting for screenshot " + shot);
            return;
        }
        waiting = 0;
        if (RESUME) {
            resume(server, player, world);
            return;
        }
        switch (++ticks) {
            case 5 -> {
                setup(server, player, world);
                focus = core;
            }
            case 65 -> shot = 1;
            case 90 -> {
                reviewing = true;
                require(AbstractWandItem.getUltimateCharge(player.getMainHandStack()) == 5, "idle stance earned charge");
                player.setStackInHand(Hand.MAIN_HAND, ItemStack.EMPTY);
                player.teleport(world, core.getX() + 5.5, core.getY() + 2.7, core.getZ() + 3.5,
                        Set.of(), 121, 28, false);
            }
            case 115 -> shot = 2;
            case 150 -> harvest(player, world);
            case 200 -> {
                require(stage(world, harvested) == 0, "broken cluster did not regrow as a bud");
                require(stage(world, unsupported) == -1, "a cluster grew in midair");
                jump(server, SpringRules.GROWTH_STAGE_TICKS + 40);
            }
            case 250 -> {
                require(stage(world, harvested) == 1, "cluster failed to reach its intermediate stage");
                require(world.getBlockState(blocked).isOf(Blocks.OAK_PLANKS), "spring replaced a player block");
                require(world.breakBlock(harvested, true), "could not knock off a growing cluster");
                world.setBlockState(blocked, Blocks.AIR.getDefaultState());
                world.setBlockState(unsupported.down(), Blocks.DARK_PRISMARINE.getDefaultState());
                jump(server, 2L * SpringRules.GROWTH_STAGE_TICKS + 40);
            }
            case 300 -> {
                for (int i = 0; i < SpringRules.CLUSTER_CAP; i++)
                    require(stage(world, SpringWellheadEntity.clusterAt(core, i)) == SpringRules.RIPE,
                            "growth clock lost for socket " + i);
                require(!world.getBlockTickScheduler().isQueued(core, SpringContent.WELLHEAD), "full spring still ticking");
                require(captured.get() == 2, "native review views were not captured");
            }
            case REVIEW_END -> {
                require(captured.get() == 2 + 2 * SCENES.length, "oddity review views were not captured");
                restoreScenery(world);
                if (!PREPARE_RESTART) finish("PASSED", summary());
                else {
                    require(world.breakBlock(harvested, false) && world.breakBlock(blocked, false), "second harvest failed");
                    world.setBlockState(blocked, Blocks.OAK_PLANKS.getDefaultState());
                    harvestTime = world.getTime();
                    jump(server, SpringRules.GROWTH_STAGE_TICKS + 40);
                }
            }
            case REVIEW_END + 60 -> {
                require(stage(world, harvested) == 1, "no half-grown cluster to save");
                require(world.getBlockTickScheduler().isQueued(core, SpringContent.WELLHEAD), "missing saved growth check");
                if (LEGACY) {
                    // The prototype saved clocks and relied on a block entity tick, with no scheduled check.
                    world.getBlockTickScheduler().clearNextTicks(new BlockBox(core));
                    require(!world.getBlockTickScheduler().isQueued(core, SpringContent.WELLHEAD), "legacy setup failed");
                }
                finish("PASSED", summary() + " Ready to resume with one half-grown cluster and one blocked socket.");
            }
            default -> {
                // Each oddity gets a view and two frames a few seconds apart, so its motion shows.
                int step = ticks - REVIEW_START;
                if (step < 0 || step >= REVIEW_STEP * SCENES.length) return;
                int scene = step / REVIEW_STEP;
                switch (step % REVIEW_STEP) {
                    case 0 -> view(player, world, stageScene(world, SCENES[scene]), SCENES[scene]);
                    case 30 -> shot = 3 + 2 * scene;
                    case 85 -> shot = 4 + 2 * scene;
                    default -> {}
                }
            }
        }
    }

    private static final int REVIEW_START = 340;
    private static final int REVIEW_STEP = 110;
    private static final int REVIEW_END = REVIEW_START + REVIEW_STEP * 4 + 20;

    private String summary() {
        return "Spring at " + core.toShortString() + " (" + SpringRules.oddity(core.getX(), core.getZ())
                + ") located, discovered, charged, harvested and regrown. All " + SCENES.length + " oddities captured.";
    }

    /** Reopen the same world after -PfixturePhase=prepare, including the saved delay and both growth clocks. */
    private void resume(MinecraftServer server, ServerPlayerEntity player, ServerWorld world) throws Exception {
        switch (++ticks) {
            case 5 -> {
                visit(server, player, world);
                require(stage(world, harvested) == 1, "saved half-grown cluster missing");
                require(world.getBlockState(blocked).isOf(Blocks.OAK_PLANKS), "saved player block missing");
                harvestTime = world.getTime();
                jump(server, SpringRules.GROWTH_STAGE_TICKS + 40);
            }
            case 65 -> {
                require(stage(world, harvested) == SpringRules.RIPE, "growth deadline lost across restart");
                require(world.getBlockState(blocked).isOf(Blocks.OAK_PLANKS), "player block overwritten after restart");
                world.setBlockState(blocked, Blocks.AIR.getDefaultState());
            }
            case 125 -> {
                require(stage(world, blocked) == SpringRules.RIPE, "blocked growth clock lost across restart");
                require(!world.getBlockTickScheduler().isQueued(core, SpringContent.WELLHEAD), "spring failed to rest");
                finish("PASSED", "Growth survived a restart. The blocked socket stayed safe and caught up once cleared.");
            }
        }
    }

    /** Reuse the real apron in a nearby clearing, one scene at a time. Only the original site is world-generated. */
    private BlockPos stageScene(ServerWorld world, SpringRules.Oddity oddity) {
        restoreScenery(world);
        BlockPos site = null;
        int best = Integer.MAX_VALUE;
        for (int dx = -28; dx <= -10; dx++) for (int dz = -14; dz <= 14; dz++) {
            int x = core.getX() + dx, z = core.getZ() + dz;
            if (SpringRules.oddity(x, z) != oddity) continue;
            int y = world.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, x, z);
            int score = Math.abs(dx) + Math.abs(dz) + Math.abs(y - core.getY()) * 4;
            var clearing = new Box(new BlockPos(x, y, z)).expand(7, 4, 7);
            if (!world.getEntitiesByClass(MobEntity.class, clearing, e -> true).isEmpty()) score += 1_000;
            for (int a = -3; a <= 3; a += 3) for (int b = -3; b <= 3; b += 3) {
                int edge = world.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, x + a, z + b);
                score += 5 * Math.abs(y - edge);
                if (!world.getFluidState(new BlockPos(x + a, edge - 1, z + b)).isEmpty()) score += 50;
            }
            if (score < best) {
                best = score;
                site = new BlockPos(x, y, z);
            }
        }
        require(site != null, "no review position for " + oddity);
        // Keep the clearing clear between frames. Resume the grazing animals as soon as the shot ends.
        for (var mob : world.getEntitiesByClass(MobEntity.class, new Box(site).expand(12, 4, 12), e -> !e.isAiDisabled())) {
            paused.add(mob);
            mob.getNavigation().stop();
            mob.setAiDisabled(true);
        }
        for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) {
            if (Math.abs(x) + Math.abs(z) == 4) continue;
            for (int dy = -1; dy <= 5; dy++) {
                BlockPos here = site.add(x, dy, z);
                scenery.put(here, world.getBlockState(here));
                BlockState state = dy > 0 ? Blocks.AIR.getDefaultState() : world.getBlockState(core.add(x, dy, z));
                world.setBlockState(here, state, Block.NOTIFY_LISTENERS);
            }
        }
        for (int i = 0; i < SpringRules.CLUSTER_CAP; i++) {
            world.setBlockState(SpringWellheadEntity.clusterAt(site, i),
                    SpringContent.CLUSTER.getDefaultState().with(SpringClusterBlock.STAGE, i));
        }
        return site;
    }

    private void restoreScenery(ServerWorld world) {
        scenery.forEach((pos, state) -> world.setBlockState(pos, state, Block.NOTIFY_LISTENERS));
        scenery.clear();
        paused.forEach(mob -> mob.setAiDisabled(false));
        paused.clear();
    }

    /** From the south-east, close in; the balloons need a view further back and higher up. */
    private void view(ServerPlayerEntity player, ServerWorld world, BlockPos site, SpringRules.Oddity oddity) {
        focus = site;
        boolean balloons = oddity == SpringRules.Oddity.BALLOON_SHEEP;
        double eyeX = site.getX() + (balloons ? 4.2 : 3.0), eyeY = site.getY() + (balloons ? 2.6 : 2.3),
                eyeZ = site.getZ() + (balloons ? 5.6 : 3.9);
        double dx = site.getX() + .5 - eyeX, dy = site.getY() + (balloons ? 2.5 : .9) - eyeY,
                dz = site.getZ() + (balloons ? -.4 : .8) - eyeZ;
        float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
        float pitch = (float) -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));
        player.teleport(world, eyeX, eyeY - player.getStandingEyeHeight(), eyeZ, Set.of(), yaw, pitch, false);
    }

    private void visit(MinecraftServer server, ServerPlayerEntity player, ServerWorld world) throws Exception {
        var lines = new StringBuilder();
        var source = server.getCommandSource().withPosition(new Vec3d(0, 80, 0)).withOutput(new CommandOutput() {
            @Override public void sendMessage(Text message) { lines.append(message.getString()).append('\n'); }
            @Override public boolean shouldReceiveFeedback() { return true; }
            @Override public boolean shouldTrackOutput() { return true; }
            @Override public boolean shouldBroadcastConsoleToOps() { return false; }
        });
        server.getCommandManager().getDispatcher().execute("locate structure elementalwands:wild_spring", source);
        var found = COORDINATES.matcher(lines);
        require(found.find(), "locate failed to report XYZ: " + lines);
        BlockPos arrival = new BlockPos(Integer.parseInt(found.group(1)), Integer.parseInt(found.group(2)),
                Integer.parseInt(found.group(3)));
        core = arrival.north(2);
        require(world.getBlockState(core).isOf(SpringContent.WELLHEAD), "located site has no wellhead at " + core);
        require(world.isAir(arrival) && world.isAir(arrival.up()) && world.getBlockState(arrival.down()).isOf(Blocks.CHISELED_STONE_BRICKS),
                "locate arrival is obstructed");
        if (!RESUME) {
            // On seed 203 both sets select chunk (11,6). A displaced graveyard can reach the next three chunks.
            var registries = world.getRegistryManager();
            require(WildSpringStructure.nearGraveyard(registries, 203L, new ChunkPos(11, 6))
                    && WildSpringStructure.nearGraveyard(registries, 203L, new ChunkPos(14, 9))
                    && !WildSpringStructure.nearGraveyard(registries, 203L, new ChunkPos(15, 6)),
                    "incorrect spring exclusion around a graveyard");
            // A legacy structure start without a basin must not advertise a teleport to an empty site.
            var basin = world.getBlockState(core);
            require(world.setBlockState(core, Blocks.AIR.getDefaultState()), "could not stage a missing wellhead");
            try {
                lines.setLength(0);
                int result = server.getCommandManager().getDispatcher().execute("locate structure elementalwands:wild_spring", source);
                require(result == 0 && lines.toString().contains("no wellhead") && !COORDINATES.matcher(lines).find(),
                        "locate advertised a missing wellhead: " + lines);
            } finally {
                require(world.setBlockState(core, basin), "failed to restore the staged wellhead");
            }
        }
        player.changeGameMode(GameMode.SURVIVAL);
        player.setInvulnerable(true);
        player.teleport(world, arrival.getX() + .5, arrival.getY(), arrival.getZ() + .5, Set.of(), 180, 0, false);
        harvested = SpringWellheadEntity.clusterAt(core, 0);
        blocked = SpringWellheadEntity.clusterAt(core, 1);
        unsupported = SpringWellheadEntity.clusterAt(core, 2);
    }

    private void setup(MinecraftServer server, ServerPlayerEntity player, ServerWorld world) throws Exception {
        visit(server, player, world);
        require(!FieldDiscovery.notes(TravelAtlas.data(player)).contains(FieldDiscovery.WILD_SPRING.id),
                "spring already discovered before approach");
        LandmarkEntrances.discover(player, false);
        require(FieldDiscovery.notes(TravelAtlas.data(player)).contains(FieldDiscovery.WILD_SPRING.id),
                "spring not discovered on approach");
        require(TrailSite.forLandmark(FieldDiscovery.WILD_SPRING) == null, "spring unexpectedly has a bearing");

        var center = Vec3d.ofCenter(core);
        require(SpringContent.inReach(world, center.x + 12, center.y, center.z), "spring missed the next chunk");
        require(!SpringContent.inReach(world, center.x - 12.01, center.y, center.z), "spring extended past its radius");
        int before = world.getChunkManager().getLoadedChunkCount();
        require(!SpringContent.inReach(world, center.x + 160_000, center.y, center.z), "unloaded spring gave charge");
        require(before == world.getChunkManager().getLoadedChunkCount(), "reach check loaded remote chunks");

        // Check a cold column, then a manually placed well. Inventory-heavy chunks must not
        // be scanned once per hit, and a removed well must not continue to grant the bonus.
        var high = core.up(32);
        var empty = world.getBlockState(high);
        require(empty.isAir(), "manual spring needs clear air");
        for (int i = 0; i < 1000; i++) {
            require(!SpringContent.inReach(world, center.x, center.y + 32, center.z), "vertical leak");
        }
        world.setBlockState(high, SpringContent.WELLHEAD.getDefaultState());
        require(SpringContent.inReach(world, center.x, center.y + 32, center.z), "added wellhead missed");
        world.setBlockState(high, empty);
        require(!SpringContent.inReach(world, center.x, center.y + 32, center.z), "removed wellhead persisted");

        checkChargeCap(world, player);
        var wand = new ItemStack(ModItems.FRACTURED_WAND);
        player.setStackInHand(Hand.MAIN_HAND, wand);
        var affinity = EWAttachments.getAffinity(player);
        var hit = new SpellCombat.DamageResult(true, 1);
        SpellCombat.rewardDamage(new SpellCombat.DamageResult(false, 0), player, affinity, 50);
        SpellCombat.rewardDamage(hit, player, affinity, 1);
        SpellCombat.rewardDamage(hit, player, affinity, 1);
        require(AbstractWandItem.getUltimateCharge(wand) == 3,
                "spring failed to add fractional bonus: charge " + AbstractWandItem.getUltimateCharge(wand));
        player.setPosition(core.getX() + .5, core.getY() + 13, core.getZ() + .5);
        AbstractWandItem.addUltimateCharge(player, 2);
        require(AbstractWandItem.getUltimateCharge(wand) == 5, "charge boosted out of range");
        world.setTimeOfDay(5_000);
        world.setWeather(12_000, 0, false, false);
        player.teleport(world, core.getX() + .5, core.getY() + 2.4, core.getZ() + 6.5,
                Set.of(), 180, 28, false);
        player.setNoGravity(true);
    }

    /** A second nearby wellhead cannot multiply the bonus. Banking half a point cannot carry across a full bar. */
    private void checkChargeCap(ServerWorld world, ServerPlayerEntity player) {
        var wand = new ItemStack(ModItems.FRACTURED_WAND);
        player.setStackInHand(Hand.MAIN_HAND, wand);
        var second = core.up();
        var before = world.getBlockState(second);
        require(before.isAir() && world.setBlockState(second, SpringContent.WELLHEAD.getDefaultState()),
                "could not stage a second nearby spring");
        try {
            AbstractWandItem.addUltimateCharge(player, 2);
            require(AbstractWandItem.getUltimateCharge(wand) == 3, "overlapping springs stacked bonuses");
            AbstractWandItem.addUltimateCharge(player, 1);
            AbstractWandItem.addUltimateCharge(player, Integer.MAX_VALUE);
            require(AbstractWandItem.getUltimateCharge(wand) == 100, "overflowed a full charge bar");
            require(AbstractWandItem.trySpendUltimateCharge(world, player, wand), "could not spend the full bar");
            AbstractWandItem.addUltimateCharge(player, 1);
            require(AbstractWandItem.getUltimateCharge(wand) == 1, "a stored half-point survived the cap");
        } finally {
            world.setBlockState(second, before);
        }
    }

    private void harvest(ServerPlayerEntity player, ServerWorld world) {
        for (int i = 0; i < SpringRules.CLUSTER_CAP; i++) {
            require(stage(world, SpringWellheadEntity.clusterAt(core, i)) == SpringRules.RIPE,
                    "generated spring did not start with three ripe clusters");
        }
        player.setPosition(core.getX() + .5, core.getY(), core.getZ() + 2.5);
        require(player.interactionManager.tryBreakBlock(harvested), "survival harvest failed");
        require(shardCount(world) == 1, "ripe cluster did not drop exactly one shard");
        player.interactionManager.tryBreakBlock(harvested);
        require(shardCount(world) == 1, "a repeated break duplicated the reward");
        world.setBlockState(blocked, SpringContent.CLUSTER.getDefaultState());
        require(player.interactionManager.tryBreakBlock(blocked), "immature cluster break failed");
        require(shardCount(world) == 1, "breaking an immature cluster dropped an extra shard");
        world.setBlockState(blocked, Blocks.OAK_PLANKS.getDefaultState());
        world.setBlockState(unsupported.down(), Blocks.AIR.getDefaultState());
        require(stage(world, unsupported) == -1, "mining the ledge did not release the cluster");
        require(shardCount(world) == 2, "mining a ledge did not drop exactly one ripe shard");
        harvestTime = world.getTime();
    }

    private int shardCount(ServerWorld world) {
        return world.getEntitiesByClass(ItemEntity.class, new Box(core).expand(5),
                item -> item.getStack().isOf(ModItems.SHARD)).stream().mapToInt(item -> item.getStack().getCount()).sum();
    }

    private void jump(MinecraftServer server, long elapsed) {
        server.getSaveProperties().getMainWorldProperties().setTime(harvestTime + elapsed);
    }

    private static int stage(ServerWorld world, BlockPos pos) {
        var state = world.getBlockState(pos);
        return state.isOf(SpringContent.CLUSTER) ? state.get(SpringClusterBlock.STAGE) : -1;
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private void finish(String result, String message) {
        done = true;
        try {
            String receipt = System.getProperty("ew.fixture.receipt", "WILD_SPRING");
            Files.writeString(Path.of(receipt + "_" + result + ".txt"), message + "\n");
        } catch (Exception error) {
            throw new IllegalStateException(error);
        }
    }
}
