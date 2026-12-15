package com.anton.elementalwands.counting;

import com.anton.elementalwands.arena.GuardianNaveSmokeMod;
import com.anton.elementalwands.client.WorldReviewCamera;
import com.anton.elementalwands.data.EWAttachments;
import com.anton.elementalwands.registry.ModItems;
import com.anton.elementalwands.shard.ShardContent;
import com.anton.elementalwands.world.TravelAtlas;
import java.nio.file.*;
import java.util.*;
import java.util.regex.Pattern;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.block.Blocks;
import net.minecraft.block.entity.BarrelBlockEntity;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.decoration.ItemFrameEntity;
import net.minecraft.item.*;
import net.minecraft.network.packet.s2c.play.PlayerListS2CPacket;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.screen.MerchantScreenHandler;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.command.CommandOutput;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.structure.PoolStructurePiece;
import net.minecraft.text.Text;
import net.minecraft.util.*;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.*;
import net.minecraft.village.TradeOffer;
import net.minecraft.world.GameMode;
import net.minecraft.world.GameRules;
import net.minecraft.world.RaycastContext;

/** Three hosted launches in one disposable world. Pay and interrupt, resume and trade, then revisit the shop. */
public final class CountingHouseSmoke implements ModInitializer {
    private final boolean resume = Boolean.getBoolean("ew.fixture.resume");
    private final String receipt = System.getProperty("ew.fixture.receipt");
    private static final Identifier ID = Identifier.of("elementalwands", "counting_house");
    private final boolean revisit = "COUNTING_SAVED".equals(receipt);
    private Path arrivalFile, cellsFile, keeperFile;
    private BlockPos entrance, scale, barrel, mended, obstruction, petHole, desk;
    private BlockPos exterior;
    private volatile int fieldOfView = 56;
    private BlockRotation rotation;
    private ServerPlayerEntity first, second;
    private UUID keeperId;
    private ItemEntity bread;
    private int replaced;
    private int age;
    private boolean done;
    private WorldReviewCamera camera;
    private volatile List<Text> ledgerPages;
    private volatile String clippedPage;
    private int waiting;

    @Override public void onInitialize() {
        camera = new WorldReviewCamera();
        net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (camera.busy() && client.options.getFov().getValue() != fieldOfView)
                client.options.getFov().setValue(fieldOfView);
            var pages = ledgerPages;
            if (pages == null) return;
            for (var page : pages) {
                if (client.textRenderer.wrapLines(page, 114).size() > 14) clippedPage = page.getString();
            }
            ledgerPages = null;
        });
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (done || server.getPlayerManager().getPlayerList().isEmpty()) return;
            try { run(server); }
            catch (Throwable e) {
                done = true;
                e.printStackTrace();
                try { Files.writeString(Path.of(receipt + "_FAILED.txt"), e.toString()); } catch (Exception ignored) {}
                server.stop(false);
            }
        });
    }

    static BlockPos locate(MinecraftServer server, ServerWorld world) {
        var output = new StringBuilder();
        server.getCommandManager().parseAndExecute(server.getCommandSource().withWorld(world).withOutput(new CommandOutput() {
            public void sendMessage(Text text) { output.append(text.getString()); }
            public boolean shouldReceiveFeedback() { return true; }
            public boolean shouldTrackOutput() { return true; }
            public boolean shouldBroadcastConsoleToOps() { return false; }
        }), "locate structure elementalwands:counting_house");
        var found = Pattern.compile("\\[(-?\\d+), (-?\\d+), (-?\\d+)\\]").matcher(output);
        require(found.find(), "Locate did not return an arrival: " + output);
        return new BlockPos(Integer.parseInt(found.group(1)), Integer.parseInt(found.group(2)), Integer.parseInt(found.group(3)));
    }

    private void run(MinecraftServer server) throws Exception {
        if (camera.busy()) {
            require(++waiting < 600, "Counting house screenshot timed out");
            return;
        }
        waiting = 0;
        age++;
        var world = server.getOverworld();
        if (age == 10) {
            require(!revisit || resume, "Resume the named world to revisit the shop");
            world.getGameRules().get(GameRules.DO_MOB_SPAWNING).set(false, server);
            world.setTimeOfDay(6000);
            world.setWeather(12_000, 0, false, false);
            var root = server.getSavePath(WorldSavePath.ROOT);
            arrivalFile = root.resolve("counting-house-fixture-door.txt");
            cellsFile = root.resolve("counting-house-fixture-cells.txt");
            keeperFile = root.resolve("counting-house-fixture-keeper.txt");
            if (resume) entrance = BlockPos.fromLong(Long.parseLong(Files.readString(arrivalFile)));
            else {
                verifyLedger(root.resolve("counting-house-fixture-ledger"));
                entrance = locate(server, world);
                Files.writeString(arrivalFile, Long.toString(entrance.asLong()));
            }
            world.setChunkForced(entrance.getX() >> 4, entrance.getZ() >> 4, true);
            world.getChunk(entrance);
        }
        if (age == 25) {
            var start = world.getStructureAccessor().getStructureContaining(entrance, entry -> entry.matchesId(ID));
            require(start.hasChildren(), "No natural counting house at locate arrival");
            var piece = (PoolStructurePiece)start.getChildren().getFirst();
            rotation = piece.getRotation();
            require(entrance.equals(CountingHouseStructure.arrival(piece)) && world.getBlockState(entrance).isAir(), "Covered doorstep");
            scale = piece.getPos().add(CountingHouseStructure.SCALE.rotate(rotation));
            require(world.getBlockState(scale).isOf(CountingHouseContent.SCALE), "Missing scale");
            petHole = cell(2, 3, 11);
            desk = cell(6, 2, 4);
            if (resume) {
                var stale = new CountingLedger.Site(scale.asLong(), rotation, CountingHouseRules.EMPTY.contribute());
                var oldPan = world.getBlockState(scale).with(CountingScale.SHARDS, 1);
                require(CountingHouseManager.stale(world.getWorldChunk(scale), oldPan, stale),
                        "A saved repair cursor allowed an old one-shard balance");
            }
            if (revisit) {
                var saved = new CountingLedger(server.getSavePath(WorldSavePath.ROOT).resolve("elementalwands"));
                require(saved.restored(entrance.asLong()), "Shutdown did not persist the balanced ledger");
            }
            var drawer = (BarrelBlockEntity) world.getBlockEntity(piece.getPos().add(new BlockPos(3, 2, 4).rotate(rotation)));
            require(drawer != null, "Missing drawer");
            if (!resume) {
                var book = java.util.stream.IntStream.range(0, drawer.size()).mapToObj(drawer::getStack)
                        .filter(stack -> stack.isOf(Items.WRITTEN_BOOK)).findFirst().orElseThrow()
                        .get(DataComponentTypes.WRITTEN_BOOK_CONTENT);
                require(book != null && book.pages().size() == 6 && book.getPages(false).getFirst().getString().contains("Four shards"),
                        "Missing repair ledger in the natural ruin");
                ledgerPages = book.getPages(false);
            }
            if (resume) {
                var saved = Files.readAllLines(cellsFile);
                barrel = BlockPos.fromLong(Long.parseLong(saved.get(0)));
                mended = BlockPos.fromLong(Long.parseLong(saved.get(1)));
                obstruction = BlockPos.fromLong(Long.parseLong(saved.get(2)));
                exterior = BlockPos.fromLong(Long.parseLong(saved.get(3)));
            } else {
                checkCanopy(world);
                exterior = clearView(world);
                // Three rear windows before the front pet window in the repair order.
                barrel = cell(3, 3, 1);
                mended = cell(5, 3, 1);
                obstruction = cell(7, 3, 1);
                for (var pos : List.of(barrel, mended, obstruction, petHole))
                    require(world.getBlockState(pos).isAir(), "Expected an open window at " + pos);
                Files.write(cellsFile, List.of(Long.toString(barrel.asLong()), Long.toString(mended.asLong()),
                        Long.toString(obstruction.asLong()), Long.toString(exterior.asLong())));
            }
            first = visitor(server, "CounterOne");
            second = visitor(server, "CounterTwo");
            if (!resume) {
                photograph(world, "ruined");
                // This window comes just after the player's obstruction, so the frame must survive a reload before repair.
                var frame = new ItemFrameEntity(world, cell(9, 3, 1), rotation.rotate(Direction.EAST));
                frame.setHeldItemStack(new ItemStack(Items.DIAMOND), false);
                require(frame.canStayAttached() && world.spawnEntity(frame), "Could not hang the test frame");
                world.setBlockState(barrel, Blocks.BARREL.getDefaultState());
                ((BarrelBlockEntity)world.getBlockEntity(barrel)).setStack(0, new ItemStack(Items.DIAMOND, 7));
                // A sealed pool in the floor and replaceable decoration on a solid floor both belong to a player.
                world.setBlockState(cell(6, 1, 8), Blocks.WATER.getDefaultState());
                world.setBlockState(cell(4, 2, 6), Blocks.GLOW_LICHEN.getDefaultState()
                        .with(net.minecraft.state.property.Properties.DOWN, true));
            }
        }
        if (!resume && age == 60) {
            require(ledgerPages == null && clippedPage == null, "Ledger page exceeds the book screen: " + clippedPage);
            require(pins().length == 1 && pins()[0] == entrance.asLong(), "Doorstep discovery missing");
            var copy = cell(7, 3, 7);
            first.equipStack(EquipmentSlot.MAINHAND, new ItemStack(ModItems.SHARD, 3));
            world.setBlockState(copy, world.getBlockState(scale));
            use(first, world, copy, Hand.MAIN_HAND);
            require(first.getMainHandStack().getCount() == 3 && world.getBlockState(copy).get(CountingScale.SHARDS) == 0,
                    "A copied scale accepted a shard");
            world.setBlockState(copy, Blocks.AIR.getDefaultState());
            use(first, world, scale, Hand.MAIN_HAND);
            var paid = new CountingLedger(server.getSavePath(WorldSavePath.ROOT).resolve("elementalwands"))
                    .inChunk(ChunkPos.toLong(scale));
            require(paid.balance().shards() == 1 && paid.balance().phase() == CountingHouseRules.Phase.RUINED,
                    "First contribution was not durable");
            first.setSneaking(true);
            checkSneakingPayment(world, Hand.MAIN_HAND, 2, 1);
            first.equipStack(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
            first.equipStack(EquipmentSlot.OFFHAND, new ItemStack(ModItems.SHARD, 2));
            checkSneakingPayment(world, Hand.OFF_HAND, 3, 1);
            second.equipStack(EquipmentSlot.OFFHAND, new ItemStack(ModItems.SHARD, 3));
            second.setSneaking(true);
            require(second.getMainHandStack().isOf(ModItems.FRACTURED_WAND) && !second.shouldCancelInteraction(),
                    "Wand bypassed the scale during Sneak + Use");
            for (int attempt = 0; attempt < 2; attempt++) { // Fourth payment, then a repeat on the full scale.
                require(use(second, world, scale, Hand.MAIN_HAND) == ActionResult.PASS
                        && second.interactionManager.interactItem(second, world, second.getMainHandStack(), Hand.MAIN_HAND)
                        == ActionResult.PASS, "Main hand blocked offhand payment");
                require(use(second, world, scale, Hand.OFF_HAND).isAccepted(), "Scale did not accept the offhand action");
                require(second.getOffHandStack().getCount() == 2 && !ShardContent.waiting(second),
                        "Offhand payment consumed the wrong number of shards or empowered the wand");
            }
            second.setSneaking(false);
            var prior = new CountingLedger.Site(scale.asLong(), rotation, CountingHouseRules.EMPTY.contribute());
            require(CountingHouseManager.stale(world.getWorldChunk(scale), world.getBlockState(scale), prior),
                    "An older ledger accepted an already funded pan");
            checkSneakingPayment(world, Hand.OFF_HAND, 4, 1);
            first.equipStack(EquipmentSlot.MAINHAND, first.getOffHandStack());
            first.equipStack(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
            checkSneakingPayment(world, Hand.MAIN_HAND, 4, 1);
            first.setSneaking(false);
            use(first, world, scale, Hand.MAIN_HAND);
            require(first.getMainHandStack().getCount() == 1 && world.getBlockState(scale).get(CountingScale.SHARDS) == 4,
                    "Duplicate charge");
            second.setPosition(Vec3d.ofBottomCenter(obstruction));
        }
        if (!resume && age >= 90) {
            require(world.getBlockState(obstruction).isAir(), "Buried an occupant");
            // A natural site can take a moment to start ticking; an animal in a cell would hold the rebuild far longer.
            if (world.getBlockState(mended).isAir()) {
                var creatures = world.getOtherEntities(null, new Box(scale).expand(9, 6, 9), e -> e instanceof net.minecraft.entity.mob.MobEntity);
                require(age < 300, "Rebuild never reached the occupied cell (scale ticking: " + world.shouldTickEntityAt(scale)
                        + ", scale " + world.getBlockState(scale) + ", cell " + mended.toShortString() + ", mobs in the house: "
                        + creatures.stream().map(e -> e.getType().getUntranslatedName() + "@" + e.getBlockPos().toShortString()).toList() + ")");
                return;
            }
            require(TravelAtlas.view(first, "", 0).getLongArray("restoredCountingHouses").orElseThrow().length == 0,
                    "Restored stamp published before repairs");
            require(!world.setBlockState(scale, Blocks.AIR.getDefaultState()), "Funded scale was removable");
            // A mined repair must not be duplicated when loading its chunk. A pet should delay a cell, not a whole shop.
            require(world.setBlockState(mended, Blocks.AIR.getDefaultState()), "Cannot mine the repaired window");
            var pet = EntityType.CHICKEN.create(world, SpawnReason.COMMAND);
            require(pet != null, "Could not create the test chicken");
            pet.setAiDisabled(true);
            pet.setNoGravity(true);
            pet.setPersistent();
            pet.setInvulnerable(true);
            pet.setPosition(Vec3d.ofBottomCenter(petHole));
            require(world.spawnEntity(pet), "Could not place the test chicken");
            finish(server, "Located " + entrance + ", six readable pages, original scale only, co-op payment from both hands, "
                    + "player-safe pause, older ledger rejected, no extra shard, mined window and pets saved.");
        }
        if (revisit && age >= 100) {
            var keeper = keeper(world);
            require(keeper.getUuid().equals(UUID.fromString(Files.readString(keeperFile))), "Keeper identity changed on reload");
            require(keeper.getOffers().size() == CountingHouseRules.STOCK.size(), "Keeper did not reload stock");
            var target = keeper.getOffers().getFirst().getSellItem().get(DataComponentTypes.LODESTONE_TRACKER);
            require(target != null && target.target().orElseThrow().pos().equals(desk), "Keeper lost its compass destination");
            require(world.getBlockState(cell(6, 7, 12)).isOf(Blocks.ACACIA_LOG), "Player timber removed after completion");
            require(world.getBlockState(mended).isAir(), "A mined repair was duplicated on a later visit");
            first.equipStack(EquipmentSlot.MAINHAND, new ItemStack(ModItems.SHARD));
            use(first, world, scale, Hand.MAIN_HAND);
            require(first.getMainHandStack().getCount() == 1 && !world.setBlockState(scale, Blocks.AIR.getDefaultState()),
                    "Restored scale charged a player or lost its protection");
            checkPlayerBuildsAndMap(world);
            world.setChunkForced(entrance.getX() >> 4, entrance.getZ() >> 4, false);
            finish(server, "Restored ledger, keeper identity and stock, compass and map persisted. No repeat charges or repairs.");
        }
        if (resume && !revisit && keeperId == null && age >= 60) {
            // Wait for the replayed rebuild to finish and the keeper to arrive, within a minute.
            if (keepers(world).isEmpty()) {
                require(age < 1200, "Replayed rebuild never finished");
                return;
            }
            require(world.getBlockState(scale).get(CountingScale.SHARDS) == 4, "Lost contribution");
            require(!world.getBlockState(obstruction).isAir(), "Interrupted cell was never repaired");
            require(world.getBlockState(mended).isAir(), "Restart duplicated a mined repair");
            require(age >= CountingHouseRules.CREATURE_PATIENCE - 40 && world.getBlockState(petHole).isAir()
                    && !world.getEntitiesByClass(net.minecraft.entity.passive.ChickenEntity.class,
                    new Box(petHole), pet -> !pet.isRemoved()).isEmpty(), "Did not wait for and spare a pet");
            for (int x : new int[]{4, 8}) require(world.getBlockState(cell(x, 5, 12)).isOf(Blocks.LANTERN),
                    "Hanging lamp was lost");
            checkPlayerBuildsAndMap(world);
            var keeper = keeper(world);
            keeperId = keeper.getUuid();
            require(!keeper.damage(world, world.getDamageSources().playerAttack(first), 300) && !keeper.canBeLeashed(), "Unprotected keeper");
            first.equipStack(EquipmentSlot.MAINHAND, new ItemStack(Items.EMERALD));
            keeper.interactMob(first, Hand.MAIN_HAND);
            require(!keeper.hasCustomer() && keeper.getHeadRollingTimeLeft() > 0, "Emerald was accepted");
            require(keeper.getOffers().size() == CountingHouseRules.STOCK.size(), "Stock list size");
            var compass = keeper.getOffers().getFirst().getSellItem();
            var needle = compass.get(DataComponentTypes.LODESTONE_TRACKER);
            require(compass.isOf(Items.COMPASS) && needle != null && !needle.tracked()
                    && needle.target().orElseThrow().equals(GlobalPos.create(world.getRegistryKey(), keeper.getBlockPos())),
                    "Return compass does not point to this shop");
            for (TradeOffer offer : keeper.getOffers()) {
                require(offer.getOriginalFirstBuyItem().isOf(ModItems.SHARD) && !offer.getSellItem().isOf(ModItems.SHARD), "Unbalanced trade");
                var payment = offer.getOriginalFirstBuyItem().copy();
                int asked = offer.getDisplayedFirstBuyItem().getCount();
                require(offer.depleteBuyItems(payment, ItemStack.EMPTY) && payment.isEmpty(), "Wrong shard payment: asks " + asked
                        + " for a listed " + offer.getOriginalFirstBuyItem().getCount() + " (special price " + offer.getSpecialPrice()
                        + ", demand " + offer.getDemandBonus() + "), " + payment.getCount() + " left");
            }
            // A stale customer with no screen cannot hold the counter. A live shopper with a payment can.
            keeper.setCustomer(first);
            second.equipStack(EquipmentSlot.MAINHAND, new ItemStack(ModItems.SHARD));
            keeper.interactMob(second, Hand.MAIN_HAND);
            require(keeper.getCustomer() == second && second.currentScreenHandler instanceof MerchantScreenHandler,
                    "Stale customer kept the counter");
            var previous = (MerchantScreenHandler) second.currentScreenHandler;
            previous.setRecipeIndex(0);
            previous.switchTo(0);
            require(previous.getSlot(0).getStack().isOf(ModItems.SHARD), "Missing staged payment");
            first.equipStack(EquipmentSlot.MAINHAND, new ItemStack(ModItems.SHARD));
            keeper.interactMob(first, Hand.MAIN_HAND);
            require(keeper.getCustomer() == second && previous.canUse(second), "Interrupted a live trade");
            var origin = second.getEntityPos();
            second.setPosition(Vec3d.ofBottomCenter(entrance));
            keeper.interactMob(first, Hand.MAIN_HAND);
            require(!(second.currentScreenHandler instanceof MerchantScreenHandler)
                    && second.getInventory().count(ModItems.SHARD) == 1 && second.getInventory().count(Items.COMPASS) == 0,
                    "A shopper who walked away did not get their unused payment back");
            second.setPosition(origin);
            require(keeper.getCustomer() == first && first.currentScreenHandler instanceof MerchantScreenHandler,
                    "Trade did not pass to the next shopper");
            var screen = (MerchantScreenHandler) first.currentScreenHandler;
            require(screen.canUse(first), "Ledger did not open for the customer");
            screen.setRecipeIndex(0);
            screen.switchTo(0);
            require(screen.getSlot(2).getStack().isOf(Items.COMPASS), "The trading screen showed no compass");
            screen.onSlotClick(2, 0, SlotActionType.QUICK_MOVE, first);
            first.closeHandledScreen();
            require(first.getInventory().count(Items.COMPASS) == 1 && first.getInventory().count(ModItems.SHARD) == 0
                    && !keeper.hasCustomer(), "Trading screen did not exchange exactly one shard for one compass");
            require(keeper.getBlockPos().equals(desk), "Keeper not behind the counter");
            keeper.discard();
            world.setBlockState(desk, Blocks.CHISELED_STONE_BRICKS.getDefaultState());
            replaced = age;
        }
        if (resume && replaced > 0 && age == replaced + 60) {
            require(keeper(world).getUuid().equals(keeperId) && !keeper(world).getBlockPos().equals(desk),
                    "Keeper replacement failed at an obstructed desk");
            world.setBlockState(desk, Blocks.AIR.getDefaultState());
            bread = new ItemEntity(world, desk.getX() + .5, desk.getY(), desk.getZ() + .5, new ItemStack(Items.BREAD, 3));
            bread.setVelocity(Vec3d.ZERO);
            world.spawnEntity(bread);
        }
        if (resume && replaced > 0 && age == replaced + 130) {
            require(keeper(world).getUuid().equals(keeperId) && keeper(world).getBlockPos().equals(desk),
                    "Keeper did not return to its desk");
            require(!bread.isRemoved() && bread.getStack().getCount() == 3, "Keeper took a dropped item");
            photograph(world, "restored");
        }
        if (resume && replaced > 0 && age == replaced + 131) {
            // Move both shoppers away from the pan for a close view from the aisle.
            for (var visitor : List.of(first, second)) visitor.setPosition(Vec3d.ofBottomCenter(entrance));
            frame(world, "counter", new BlockPos(1, -1, 3), scale, 25);
        }
        if (resume && replaced > 0 && age == replaced + 132) {
            require(world.setBlockState(cell(6, 7, 12), Blocks.ACACIA_LOG.getDefaultState()), "Restored porch cannot be changed");
            Files.writeString(keeperFile, keeperId.toString());
            finish(server, "Resumed repairs without duplicates, spared pet after waiting, preserved builds, lamps and abandoned payment, "
                    + "balanced map and notes, traded one shard, recovered one keeper at a blocked desk.");
        }
    }

    private BlockPos cell(int x, int y, int z) {
        return scale.add(new BlockPos(x, y, z).subtract(CountingHouseStructure.SCALE).rotate(rotation));
    }

    /** Compatibility, multiple sites and failure behavior on a separate ledger in the disposable world. */
    private static void verifyLedger(Path root) throws Exception {
        Files.createDirectories(root);
        var a = new CountingLedger.Site(new BlockPos(-32, 72, 16).asLong(), BlockRotation.NONE,
                CountingHouseRules.EMPTY.contribute());
        var b = new CountingLedger.Site(new BlockPos(16, 65, 48).asLong(), BlockRotation.CLOCKWISE_180,
                CountingHouseRules.EMPTY.contribute());
        var legacy = root.resolve("counting-houses.json");
        var legacySite = java.util.Map.of("scale", a.scale(), "rotation", a.rotation(), "balance", a.balance());
        var snapshot = new com.google.gson.Gson().toJson(java.util.Map.of("version", 1, "sites", List.of(legacySite)));
        Files.writeString(legacy, snapshot);
        var ledger = new CountingLedger(root);
        require(a.equals(ledger.inChunk(a.chunk())), "Legacy payment lost");
        while (a.balance().shards() < CountingHouseRules.COST) {
            a = a.with(a.balance().contribute());
            ledger.commit(a);
        }
        var record = root.resolve("counting-houses").resolve(Long.toHexString(a.chunk()) + ".json");
        require(Files.size(record) < 512, "Payment wrote more than a single balance");
        var old = Files.readString(record);
        var finished = a.with(a.balance().finish());
        ledger.show(finished);
        ledger.commit(b);
        var crash = new CountingLedger(root);
        require(crash.inChunk(a.chunk()).equals(a) && crash.inChunk(b.chunk()).equals(b)
                && Files.readString(legacy).equals(snapshot) && Files.readString(record).equals(old),
                "Paying elsewhere published an unflushed house or rewrote other records");
        ledger.release();
        require(!ledger.holding() && new CountingLedger(root).inChunk(a.chunk()).equals(finished),
                "Completion was not released after the world flush");
        // A directory occupying a record's temporary path reliably rejects writes on Windows and Linux.
        var blocked = root.resolve("counting-houses").resolve(Long.toHexString(b.chunk()) + ".json.tmp");
        Files.createDirectory(blocked);
        try {
            ledger.commit(b.with(b.balance().contribute()));
            throw new AssertionError("An unwritable payment succeeded");
        } catch (java.io.IOException expected) {
            require(ledger.inChunk(b.chunk()).equals(b) && new CountingLedger(root).inChunk(b.chunk()).equals(b),
                    "Failed payment changed the balance");
        }
    }

    private void checkPlayerBuildsAndMap(ServerWorld world) {
        require(world.getBlockEntity(barrel) instanceof BarrelBlockEntity b && b.getStack(0).getCount() == 7
                && b.getStack(0).isOf(Items.DIAMOND), "Player inventory changed");
        require(world.getBlockState(cell(6, 1, 8)).isOf(Blocks.WATER), "A player's water was replaced");
        require(world.getBlockState(cell(4, 2, 6)).isOf(Blocks.GLOW_LICHEN), "A player's decoration was replaced");
        var window = cell(9, 3, 1);
        var frames = world.getEntitiesByClass(ItemFrameEntity.class, new Box(window), frame -> frame.getAttachedBlockPos().equals(window));
        require(world.isAir(window) && frames.size() == 1 && frames.getFirst().getHeldItemStack().isOf(Items.DIAMOND)
                && frames.getFirst().canStayAttached(), "The repairs knocked down a player's filled item frame");
        var sheet = TravelAtlas.view(first, "", 0);
        var marked = sheet.getLongArray("restoredCountingHouses").orElseThrow();
        require(marked.length == 1 && marked[0] == entrance.asLong(), "Wrong restored stamp");
        require(sheet.getCompoundOrEmpty("notes").getCompoundOrEmpty("counting_house").getBoolean("restored", false),
                "The discovered entry is missing its restored stamp");
        var blank = new net.minecraft.nbt.NbtCompound();
        CountingHouseManager.markRestored(blank);
        require(blank.getLongArray("restoredCountingHouses").orElseThrow().length == 0, "Undiscovered house was disclosed");
    }

    private void checkCanopy(ServerWorld world) {
        for (int x = 0; x < 13; x++) for (int z = 0; z < 15; z++) for (int y = 2; y <= 18; y++) {
            var pos = cell(x, y, z);
            var state = world.getBlockState(pos);
            if (state.isOf(Blocks.DARK_OAK_LOG) || state.isOf(Blocks.STRIPPED_DARK_OAK_LOG)) continue;
            require(!state.isIn(BlockTags.LOGS) && !state.isIn(BlockTags.LEAVES) && !state.isOf(Blocks.VINE),
                    "Tree in the ruined house or over the porch at " + pos);
        }
        require(world.getBlockState(cell(6, 5, 3)).isOf(Blocks.DARK_OAK_LOG), "Missing exposed rafter");
    }

    /** Try both sides of the path. Keep the same camera when comparing the restored facade after a restart. */
    private BlockPos clearView(ServerWorld world) {
        var eye = world.getServer().getPlayerManager().getPlayerList().getFirst();
        var best = new BlockPos(-10, 1, 13);
        int most = -1;
        for (int y : new int[]{1, 2, 3, 4}) for (int x : new int[]{-10, 10, -8, 8, -12, 12}) {
            var offset = new BlockPos(x, y, 13);
            var from = Vec3d.ofCenter(scale.add(offset.rotate(rotation))).add(0, eye.getStandingEyeHeight(), 0);
            if (!world.getBlockState(BlockPos.ofFloored(from)).isAir()) continue;
            int clear = 0;
            for (int column = 0; column < 13; column++) {
                int ridge = 6 + Math.min(column, 12 - column) / 2;
                for (int height : new int[]{2, 4, ridge}) {
                    var to = Vec3d.ofCenter(cell(column, height, 12));
                    var hit = world.raycast(new RaycastContext(from, to, RaycastContext.ShapeType.COLLIDER,
                            RaycastContext.FluidHandling.NONE, eye));
                    if (hit.getPos().squaredDistanceTo(to) < 2.25) clear++;
                }
            }
            if (clear == 39) return offset;
            if (clear > most) {
                most = clear;
                best = offset;
            }
        }
        return best;
    }

    private void photograph(ServerWorld world, String state) {
        var eye = world.getServer().getPlayerManager().getPlayerList().getFirst();
        // The simulated visitors bypass login. Introduce them before the camera starts tracking the house.
        eye.networkHandler.sendPacket(PlayerListS2CPacket.entryFromPlayer(List.of(first, second)));
        frame(world, state, exterior, scale.up(), 130);
    }

    private void frame(ServerWorld world, String state, BlockPos offset, BlockPos target, int settleTicks) {
        var eye = world.getServer().getPlayerManager().getPlayerList().getFirst();
        var pos = Vec3d.ofCenter(scale.add(offset.rotate(rotation)));
        var view = Vec3d.ofCenter(target).subtract(pos.add(0, eye.getStandingEyeHeight(), 0));
        eye.teleport(world, pos.x, pos.y, pos.z, Set.of(), (float) Math.toDegrees(Math.atan2(-view.x, view.z)),
                (float) -Math.toDegrees(Math.atan2(view.y, view.horizontalLength())), false);
        fieldOfView = state.equals("counter") ? 70 : 56;
        camera.take("counting-house-" + state, settleTicks);
    }

    private long[] pins() { return TravelAtlas.view(first, "", 0).getLongArray("counting_house").orElseGet(() -> new long[0]); }

    private List<CountingKeeper> keepers(ServerWorld world) {
        return world.getEntitiesByClass(CountingKeeper.class, new Box(scale).expand(10), e -> true);
    }

    private CountingKeeper keeper(ServerWorld world) {
        var keepers = keepers(world);
        require(keepers.size() == 1, "Expected one keeper, found " + keepers.size());
        return keepers.getFirst();
    }

    private ServerPlayerEntity visitor(MinecraftServer server, String name) throws Exception {
        var factory = GuardianNaveSmokeMod.class.getDeclaredMethod("player", MinecraftServer.class, UUID.class, String.class,
                double.class, double.class, double.class);
        factory.setAccessible(true);
        var at = Vec3d.ofBottomCenter(scale.add(new BlockPos(0, -1, 1).rotate(rotation)));
        var visitor = (ServerPlayerEntity)factory.invoke(null, server, UUID.randomUUID(), name, at.x, at.y, at.z);
        visitor.setAttached(EWAttachments.AFFINITY, "FIRE");
        visitor.equipStack(EquipmentSlot.MAINHAND, new ItemStack(ModItems.FRACTURED_WAND));
        visitor.changeGameMode(GameMode.SURVIVAL);
        visitor.setNoGravity(true);
        visitor.onTeleportationDone();
        return visitor;
    }

    private void checkSneakingPayment(ServerWorld world, Hand hand, int expectedBalance, int remaining) {
        require(first.shouldCancelInteraction(), "Expected vanilla to skip the scale while sneaking without a wand");
        if (hand == Hand.OFF_HAND)
            require(use(first, world, scale, Hand.MAIN_HAND) == ActionResult.PASS, "Empty hand blocked the shard");
        require(use(first, world, scale, hand).isAccepted(), "Scale click fell through to shard use in " + hand);
        require(first.getStackInHand(hand).getCount() == remaining && !ShardContent.waiting(first)
                && world.getBlockState(scale).get(CountingScale.SHARDS) == expectedBalance,
                "Sneaking payment charged incorrectly in " + hand + " at balance " + expectedBalance);
    }

    private ActionResult use(ServerPlayerEntity player, ServerWorld world, BlockPos at, Hand hand) {
        return player.interactionManager.interactBlock(player, world, player.getStackInHand(hand), hand,
                new BlockHitResult(Vec3d.ofCenter(at), Direction.UP, at, false));
    }

    private void finish(MinecraftServer server, String message) throws Exception {
        done = true;
        Files.writeString(Path.of(receipt + "_PASSED.txt"), message);
        server.stop(false);
    }
    private static void require(boolean condition, String error) { if (!condition) throw new AssertionError(error); }
}
