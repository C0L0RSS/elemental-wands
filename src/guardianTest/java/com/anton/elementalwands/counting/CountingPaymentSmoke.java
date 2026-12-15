package com.anton.elementalwands.counting;

import com.anton.elementalwands.data.EWAttachments;
import com.anton.elementalwands.registry.ModItems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.block.Blocks;
import net.minecraft.block.entity.BarrelBlockEntity;
import net.minecraft.item.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.structure.PoolStructurePiece;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import net.minecraft.util.WorldSavePath;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.GameMode;
import net.minecraft.world.GameRules;

/** Interrupt only the named disposable host between payment and its next player save. */
public final class CountingPaymentSmoke implements ModInitializer {
    private static final String PHASE = System.getProperty("ew.fixture.phase", "");
    private static final boolean RESUME = Boolean.getBoolean("ew.fixture.resume");
    private static final String WORLD = System.getProperty("ew.fixture.world", "");
    private static final Path PASSED = Path.of("COUNTING_PAYMENT_PASSED.txt");
    private static final Path FAILED = Path.of("COUNTING_PAYMENT_FAILED.txt");
    private int age;
    private boolean done;
    private BlockPos scale;

    @Override public void onInitialize() {
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (done || server.getPlayerManager().getPlayerList().isEmpty()) return;
            try {
                var host = server.getPlayerManager().getPlayerList().getFirst();
                tick(server, host);
            } catch (Throwable failure) {
                done = true;
                failure.printStackTrace();
                try { Files.writeString(FAILED, "Tick " + age + " " + failure); }
                catch (Exception e) { e.printStackTrace(); }
                server.stop(false);
            }
        });
    }

    private void tick(MinecraftServer server, ServerPlayerEntity player) throws Exception {
        var world = server.getOverworld();
        var root = server.getSavePath(WorldSavePath.ROOT).toAbsolutePath().normalize();
        var expected = Path.of("saves", "fixture-host-" + WORLD).toAbsolutePath().normalize();
        var marker = root.resolve("payment-test-scale.txt");
        if (++age == 20) {
            require(WORLD.matches("Payment[0-9A-Za-z]+") && root.equals(expected) && server.isSingleplayer()
                    && server.getCurrentPlayerCount() == 1 && player.getName().getString().equals("ScaleBuyer")
                    && "COUNTING_PAYMENT".equals(System.getProperty("ew.fixture.receipt")), "Wrong test host " + root);
            if (RESUME) {
                var lines = Files.readAllLines(marker);
                require(player.getUuidAsString().equals(lines.getFirst()), "Buyer UUID changed");
                scale = BlockPos.fromLong(Long.parseLong(lines.getLast()));
                if (PHASE.equals("recover")) {
                    // The last normal world save predates payment. It must also predate moving an
                    // unrelated item from the inventory into the barrel in this same chunk.
                    stacks(player, 3);
                    require(player.getInventory().getStack(2).isOf(Items.DIAMOND),
                            "Payment saved only half of an unrelated container transfer");
                    world.getChunk(scale);
                    require(barrel(world).getStack(0).isEmpty(), "Unrelated container did not roll back");
                    var book = new CountingLedger(root.resolve("elementalwands"));
                    require(book.inChunk(ChunkPos.toLong(scale)).balance().shards() == 4, "Incomplete payment");
                    // Reuse the same hand slots. Loading a world must never charge a player for a vanished stack.
                    fillBoth(player);
                    server.saveAll(true, true, true);
                    finish(server, "Four payments survived the interruption. Inventory and barrel rolled back together. No login deduction.");
                } else {
                    require(PHASE.equals("verify"), "Unexpected payment phase");
                    stacks(player, 3);
                    var book = new CountingLedger(root.resolve("elementalwands"));
                    require(book.inChunk(ChunkPos.toLong(scale)).balance().shards() == 4, "Paid scale rolled back");
                    finish(server, "Fresh stacks and paid scale unchanged after another restart.");
                }
                return;
            }
            require(PHASE.equals("interrupt") && !Files.exists(marker), "Use a fresh payment world");
            world.getGameRules().get(GameRules.DO_MOB_SPAWNING).set(false, server);
            player.setAttached(EWAttachments.WELCOME_SEEN, true);
            player.changeGameMode(GameMode.SURVIVAL);
            player.setNoGravity(true);
            var entrance = CountingHouseSmoke.locate(server, world);
            world.getChunk(entrance);
            var start = world.getStructureAccessor().getStructureContaining(entrance,
                    entry -> entry.matchesId(Identifier.of("elementalwands", "counting_house")));
            var piece = (PoolStructurePiece) start.getChildren().getFirst();
            scale = piece.getPos().add(CountingHouseStructure.SCALE.rotate(piece.getRotation()));
            var at = Vec3d.ofBottomCenter(scale.add(new BlockPos(0, -1, 1).rotate(piece.getRotation())));
            require(player.teleport(world, at.x, at.y, at.z, Set.of(), 0, 0, false), "Missing doorway");
            Files.writeString(marker, player.getUuidAsString() + "\n" + scale.asLong());
        }
        if (age == 50) {
            require(!RESUME && PHASE.equals("interrupt") && root.equals(expected), "Unexpected payment host");
            player.getInventory().setSelectedSlot(0);
            fillBoth(player);
            var at = barrelPos();
            world.setBlockState(at, Blocks.BARREL.getDefaultState());
            player.getInventory().setStack(2, new ItemStack(Items.DIAMOND));
            require(server.saveAll(true, true, true), "Player baseline was not saved");
            barrel(world).setStack(0, player.getInventory().removeStack(2));
            require(barrel(world).getStack(0).isOf(Items.DIAMOND), "Container transfer failed");
            pay(world, player, Hand.MAIN_HAND);
            pay(world, player, Hand.MAIN_HAND);
            pay(world, player, Hand.OFF_HAND);
            pay(world, player, Hand.OFF_HAND);
            stacks(player, 1);
            require(world.getBlockState(scale).get(CountingScale.SHARDS) == 4, "Pan not full");
            Files.writeString(PASSED, "Four real payments. Stopping before the next autosave.");
            Runtime.getRuntime().halt(0);
        }
    }

    private BlockPos barrelPos() { return scale.up(9); }

    private BarrelBlockEntity barrel(ServerWorld world) {
        return (BarrelBlockEntity) world.getBlockEntity(barrelPos());
    }

    private static void fillBoth(ServerPlayerEntity player) {
        for (Hand hand : Hand.values()) player.setStackInHand(hand, new ItemStack(ModItems.SHARD, 3));
    }

    private static void stacks(ServerPlayerEntity player, int count) {
        for (Hand hand : Hand.values()) {
            var stack = player.getStackInHand(hand);
            require(stack.isOf(ModItems.SHARD) && stack.getCount() == count, hand + " expected " + count + ", got " + stack);
        }
    }

    private void pay(ServerWorld world, ServerPlayerEntity player, Hand hand) {
        var hit = new BlockHitResult(Vec3d.ofCenter(scale), Direction.UP, scale, false);
        require(player.interactionManager.interactBlock(player, world, player.getStackInHand(hand), hand, hit).isAccepted(),
                "Payment rejected in " + hand);
    }

    private void finish(MinecraftServer server, String result) throws Exception {
        done = true;
        Files.writeString(PASSED, result);
        server.stop(false);
    }

    private static void require(boolean ok, String detail) {
        if (!ok) throw new AssertionError(detail);
    }
}
