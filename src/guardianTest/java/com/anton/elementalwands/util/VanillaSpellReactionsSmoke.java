package com.anton.elementalwands.util;

import com.anton.elementalwands.arena.GuardianNaveSmokeMod;
import com.anton.elementalwands.church.GuardianChurchManager;
import com.anton.elementalwands.data.EWAttachments;
import com.anton.elementalwands.data.WizardAffinity;
import com.anton.elementalwands.entity.StoneClusterEntity;
import com.anton.elementalwands.entity.StoneZombieEntity;
import com.anton.elementalwands.entity.stone.StoneFactionContent;
import com.anton.elementalwands.item.AbstractWandItem;
import com.anton.elementalwands.registry.ModBlocks;
import com.anton.elementalwands.registry.ModEntities;
import com.anton.elementalwands.registry.ModItems;
import com.anton.elementalwands.shard.ShardContent;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.block.BellBlock;
import net.minecraft.block.Blocks;
import net.minecraft.block.entity.BellBlockEntity;
import net.minecraft.block.enums.Attachment;
import net.minecraft.entity.SpawnReason;
import net.minecraft.item.ItemStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ChunkTicketType;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.state.property.Properties;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.GameRules;
import net.minecraft.world.RaycastContext;

public final class VanillaSpellReactionsSmoke implements ModInitializer {
    private static final BlockPos CAMPFIRE = new BlockPos(0, 100, 5);
    private static final BlockPos WET_CAMPFIRE = CAMPFIRE.west(4);
    private static final BlockPos COVERED_CAMPFIRE = CAMPFIRE.west(8);
    private static final BlockPos CROP = CAMPFIRE.east(3);
    private static final BlockPos TRACKED_CROP = CAMPFIRE.west(12);
    // West of everything else: the staged church's footprint reaches well past its own targets.
    private static final BlockPos BELL = CAMPFIRE.west(22);
    private static final BlockPos CHURCH_CAMPFIRE = CAMPFIRE.east(24);
    private static final BlockPos CHURCH_BELL = CHURCH_CAMPFIRE.east(4);
    private static final Vec3d BLOOM_ORIGIN = new Vec3d(-15.5, 100, 0.5);
    private static final BlockPos COVERED_CROP = new BlockPos(-18, 100, 0);
    private static final List<BlockPos> FIELD = List.of(new BlockPos(-15, 100, 0), new BlockPos(-14, 100, 0),
            new BlockPos(-15, 100, 1), new BlockPos(-14, 100, 1), new BlockPos(-13, 100, 0));
    private int tick;
    private ServerPlayerEntity caster;
    private boolean vetoBell;
    private int vetoChecks;

    @Override
    public void onInitialize() {
        PlayerBlockBreakEvents.BEFORE.register((world, player, pos, state, entity) -> {
            if (!vetoBell || player != caster) return true;
            vetoChecks++;
            return false;
        });
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            try {
                run(server);
            } catch (Exception | AssertionError failure) {
                failure.printStackTrace();
                try {
                    Files.writeString(Path.of("VANILLA_REACTIONS_FAILED.txt"), "Tick " + tick + ": " + failure + "\n");
                } catch (Exception receiptFailure) {
                    receiptFailure.printStackTrace();
                }
                server.stop(false);
            }
        });
    }

    private void run(MinecraftServer server) throws Exception {
        ServerWorld world = server.getOverworld();
        switch (++tick) {
            case 30 -> {
                setup(server, world);
                skipPendingTerrain(world);
                aim(CAMPFIRE, 0.28);
                cast(WizardAffinity.FIRE, "inferno_wave");
            }
            case 55 -> {
                require(lit(world, CAMPFIRE), "Fireball did not light the campfire");
                cast(WizardAffinity.WIND, "sky_shear");
            }
            case 80 -> {
                require(!lit(world, CAMPFIRE), "Sky Shear did not put out the campfire");
                aim(CROP, 0.09);
                cast(WizardAffinity.NATURE, "seed");
            }
            case 105 -> {
                require(age(world, CROP) > 0, "Seed did not fertilize the wheat");
                aim(CHURCH_CAMPFIRE, 0.28);
                cast(WizardAffinity.FIRE, "inferno_wave");
            }
            case 130 -> {
                require(!lit(world, CHURCH_CAMPFIRE), "Fireball lit a protected church campfire");
                aim(BELL, 0.5);
                cast(WizardAffinity.WIND, "sky_shear");
            }
            case 155 -> {
                require(ringing(world, BELL), "Sky Shear did not ring the bell");
                aim(CHURCH_BELL, 0.5);
                cast(WizardAffinity.WIND, "sky_shear");
            }
            case 180 -> {
                require(!ringing(world, CHURCH_BELL), "Sky Shear rang a protected church bell");
                aim(WET_CAMPFIRE, 0.28);
                cast(WizardAffinity.FIRE, "inferno_wave");
            }
            case 205 -> {
                require(!lit(world, WET_CAMPFIRE), "Fireball lit a waterlogged campfire");
                aim(COVERED_CAMPFIRE, 0.28);
                cast(WizardAffinity.FIRE, "inferno_wave");
            }
            case 230 -> {
                require(!lit(world, COVERED_CAMPFIRE), "Fireball lit a campfire through cover");
                caster.setPosition(BLOOM_ORIGIN);
                AbstractWandItem.addUltimateCharge(caster.getMainHandStack(), 100);
                cast(WizardAffinity.NATURE, "overgrowth");
            }
            case 255 -> {
                require(FIELD.stream().filter(pos -> age(world, pos) > 0).count() == 4,
                        "Full Bloom should fertilize four exposed crops");
                require(age(world, COVERED_CROP) == 0, "Full Bloom fertilized a crop through a wall");
                aim(CAMPFIRE, 0.28);
                cast(WizardAffinity.FIRE, "dragons_pyre");
            }
            case 275 -> {
                require(lit(world, CAMPFIRE), "Dragon's Pyre passed a campfire without lighting it");
                world.setBlockState(TRACKED_CROP.down(), Blocks.FARMLAND.getDefaultState());
                var placement = TemporaryBlockManager.startPlacement(world, 100, null);
                require(TemporaryBlockManager.placeTemporaryBlock(world, placement, TRACKED_CROP,
                        Blocks.WHEAT.getDefaultState(), state -> state.isAir()), "Could not stage a temporary crop");
                aim(TRACKED_CROP, 0.09);
                cast(WizardAffinity.NATURE, "seed");
            }
            case 300 -> {
                require(TemporaryBlockManager.isTracked(world, TRACKED_CROP) && age(world, TRACKED_CROP) == 0,
                        "Seed fertilized a crop on tracked temporary terrain");
                world.setBlockState(BELL, StoneFactionContent.CRACKED_BELL.getDefaultState());
                world.setBlockState(CHURCH_BELL, StoneFactionContent.CRACKED_BELL.getDefaultState());
                aim(BELL, .45);
                cast(WizardAffinity.WIND, "sky_shear");
            }
            case 325 -> {
                require(crackedRang, "Wind ignored an exposed cracked bell");
                checkRockContact(world, false);
                aim(CHURCH_BELL, .45);
                cast(WizardAffinity.WIND, "sky_shear");
            }
            case 350 -> {
                checkRockContact(world, true);
                world.setBlockState(BELL, Blocks.CANDLE.getDefaultState());
                aim(BELL, .18);
                cast(WizardAffinity.FIRE, "inferno_wave");
            }
            case 375 -> {
                require(lit(world, BELL), "Fireball ignored a candle");
                cast(WizardAffinity.WIND, "sky_shear");
            }
            case 400 -> {
                require(!lit(world, BELL), "Wind did not extinguish a candle");
                checkFireAndWindCover(world);
                checkBellVeto(world, false);
                checkBellVeto(world, true);
                Files.writeString(Path.of("VANILLA_REACTIONS_PASSED.txt"),
                        "Fireball, Sky Shear, Gathered Mass, Seed, Full Bloom and Dragon's Pyre reacted to fixtures including candles and cracked bells. "
                                + "Wind and Forge Breath stopped at a closed gate. The open gate let the flame through. Both bell types respected a veto and woke a statue when allowed. Church wards, water, cover, temporary terrain and the crop budget held. Pending terrain stayed unloaded.\n");
                server.stop(false);
            }
        }
        if (tick > 300 && tick < 350) {
            var ticks = world.getBlockTickScheduler();
            crackedRang |= ticks.isQueued(BELL, StoneFactionContent.CRACKED_BELL);
            require(!ticks.isQueued(CHURCH_BELL, StoneFactionContent.CRACKED_BELL), "Wind rang a warded cracked bell");
        }
    }

    private boolean crackedRang;

    private void windContact(ServerWorld world, Vec3d from, Vec3d to) {
        var stop = world.raycast(new RaycastContext(from, to,
                RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, caster));
        VanillaSpellReactions.gustAlong(world, caster, from, stop);
    }

    private void checkFireAndWindCover(ServerWorld world) {
        var at = BELL.east(3);
        Vec3d center = Vec3d.ofCenter(at);
        for (var block : List.of(Blocks.FIRE, Blocks.SOUL_FIRE)) {
            world.setBlockState(at.down(), (block == Blocks.FIRE ? Blocks.NETHERRACK : Blocks.SOUL_SOIL).getDefaultState());
            world.setBlockState(at, block.getDefaultState());
            require(world.getBlockState(at).isOf(block), "Missing flame for gust test");
            windContact(world, center.add(0, 0, -1), center.add(0, 0, 1));
            require(world.isAir(at), "Wind passed through the middle of a flame");
        }
        // A closed fence gate stops a blade up to 1.5 blocks high, above its outline.
        var behind = at.south();
        world.setBlockState(behind.down(), Blocks.STONE.getDefaultState());
        world.setBlockState(behind, Blocks.FIRE.getDefaultState());
        world.setBlockState(at, Blocks.OAK_FENCE_GATE.getDefaultState().with(Properties.HORIZONTAL_FACING, Direction.NORTH));
        Vec3d from = center.add(0, .8, -.6), to = center.add(0, .27, .95);
        windContact(world, from, to);
        require(world.getBlockState(behind).isOf(Blocks.FIRE), "Gust leaked over a closed gate");
        world.setBlockState(at, Blocks.AIR.getDefaultState());
        windContact(world, from, to);
        require(world.isAir(behind), "Gust stopped after the gate was removed");

        // Aim through the upper lip of the gate. The selectable ray reaches the candle,
        // even though a spell traveling the same path hits the gate.
        var candle = behind.up();
        world.setBlockState(behind, Blocks.STONE.getDefaultState());
        world.setBlockState(candle, Blocks.CANDLE.getDefaultState());
        var gate = Blocks.OAK_FENCE_GATE.getDefaultState().with(Properties.HORIZONTAL_FACING, Direction.NORTH);
        world.setBlockState(at, gate);
        Vec3d eye = center.add(0, .43, -.6);
        Vec3d tip = Vec3d.ofBottomCenter(candle).add(0, .28, 0);
        Vec3d aim = tip.subtract(eye).normalize();
        var outline = world.raycast(new RaycastContext(eye, tip, RaycastContext.ShapeType.OUTLINE,
                RaycastContext.FluidHandling.ANY, caster));
        var solid = world.raycast(new RaycastContext(eye, tip, RaycastContext.ShapeType.COLLIDER,
                RaycastContext.FluidHandling.NONE, caster));
        require(outline.getType() == HitResult.Type.BLOCK && outline.getBlockPos().equals(candle)
                && solid.getType() == HitResult.Type.BLOCK && solid.getBlockPos().equals(at), "Expected a candle above the gate outline but behind its collider");
        ForgeBreath.pulse(caster, eye, aim);
        require(!lit(world, candle), "Forge Breath lit a candle through a closed gate");
        VanillaSpellReactions.igniteAlong(world, caster, eye, tip);
        require(!lit(world, candle), "A fire ray leaked through a closed gate");
        world.setBlockState(at, gate.with(Properties.OPEN, true));
        ForgeBreath.pulse(caster, eye, aim);
        require(lit(world, candle), "Forge Breath missed a candle through the open gate");
    }

    private void checkBellVeto(ServerWorld world, boolean cracked) {
        world.setBlockState(BELL, cracked ? StoneFactionContent.CRACKED_BELL.getDefaultState()
                : Blocks.BELL.getDefaultState().with(BellBlock.FACING, Direction.NORTH).with(BellBlock.ATTACHMENT, Attachment.FLOOR));
        StoneZombieEntity statue = ModEntities.STONE_ZOMBIE.create(world, SpawnReason.SPAWN_ITEM_USE);
        require(statue != null, "Could not create a parishioner");
        statue.setPosition(Vec3d.ofBottomCenter(BELL.west(2)));
        statue.initialize(world, world.getLocalDifficulty(statue.getBlockPos()), SpawnReason.SPAWN_ITEM_USE, null);
        require(world.spawnEntity(statue) && statue.isStatue(), "Could not stage a sleeping statue");

        Vec3d from = Vec3d.ofCenter(BELL.north(2)), to = Vec3d.ofCenter(BELL);
        vetoChecks = 0;
        vetoBell = true;
        try {
            VanillaSpellReactions.ringBell(world, caster, new BlockHitResult(Vec3d.ofBottomCenter(BELL), Direction.UP, BELL.down(), false));
            require(vetoChecks == 0, "A stone impact asked permission to ring a bell");
            windContact(world, from, to);
        } finally {
            vetoBell = false;
        }
        boolean rang = cracked ? world.getBlockTickScheduler().isQueued(BELL, StoneFactionContent.CRACKED_BELL) : ringing(world, BELL);
        require(vetoChecks == 1 && !rang && statue.isStatue(), "Vetoed bell reaction, cracked=" + cracked);
        windContact(world, from, to);
        require(statue.mode() == StoneZombieEntity.WAKING, "Allowed bell did not wake the statue, cracked=" + cracked);
        statue.discard();
    }

    private void checkRockContact(ServerWorld world, boolean powered) {
        var ticks = world.getBlockTickScheduler();
        require(!ticks.isQueued(BELL, StoneFactionContent.CRACKED_BELL), "Previous bell cooldown still active");
        // The rim is 0.375 blocks wide on either side. A 0.20 gap admits only the powered corner (0.225).
        var graze = throwRock(world, powered, .575);
        require(graze.isRemoved() == powered, "Unexpected rock edge collision, powered=" + powered);
        graze.discard();
        require(!ticks.isQueued(BELL, StoneFactionContent.CRACKED_BELL), "Rock graze rang the cracked bell");
        // Both sizes stop on the low rim, while this tick's centre endpoint is still short of the bell.
        var direct = throwRock(world, powered, 0);
        require(direct.isRemoved() && ticks.isQueued(BELL, StoneFactionContent.CRACKED_BELL),
                "Direct rock failed to ring the cracked bell, powered=" + powered);
    }

    private StoneClusterEntity throwRock(ServerWorld world, boolean powered, double offset) {
        var shot = new StoneClusterEntity(ModEntities.STONE_CLUSTER, world);
        shot.setPosition(Vec3d.ofBottomCenter(BELL).add(offset, .30, -1.80));
        shot.release(caster, 0);
        ShardContent.power(shot, powered);
        shot.setVelocity(0, 0, StoneClusterRules.speed(0));
        shot.tick();
        return shot;
    }

    /** Even a full loading ticket must not turn one spell contact into a wait for generation. */
    private void skipPendingTerrain(ServerWorld world) {
        var chunks = world.getChunkManager();
        var target = new ChunkPos(803, -901);
        var pos = new BlockPos(target.getCenterX(), 100, target.getCenterZ());
        Vec3d at = Vec3d.ofCenter(pos);
        var pending = chunks.addChunkLoadingTicket(ChunkTicketType.PLAYER_LOADING, target, 0);
        try {
            require(world.isChunkLoaded(pos) && chunks.getWorldChunk(target.x, target.z) == null,
                    "Expected pending terrain with a full loading ticket");
            VanillaSpellReactions.ignite(world, caster, pos);
            VanillaSpellReactions.igniteAlong(world, caster, at, at.add(0, 0, 1));
            var contact = new BlockHitResult(at, Direction.NORTH, pos, false);
            VanillaSpellReactions.gustAlong(world, caster, at.add(0, 0, -1), contact);
            VanillaSpellReactions.ringBell(world, caster, contact);
            require(!VanillaSpellReactions.fertilize(world, caster, pos), "Fertilized an unloaded field");
            var ground = PyreWaveRules.Ground.of(world);
            require(ground.wet(pos) && ground.top(pos) > 1, "Pyre entered generating terrain");
            require(!pending.isDone() && chunks.getWorldChunk(target.x, target.z) == null,
                    "Spell contact waited for terrain");
        } finally {
            chunks.removeTicket(ChunkTicketType.PLAYER_LOADING, target, 0);
        }
    }

    private void setup(MinecraftServer server, ServerWorld world) throws Exception {
        world.getGameRules().get(GameRules.RANDOM_TICK_SPEED).set(0, server);
        for (int x = -2; x <= 2; x++) for (int z = 0; z < 14; z++) {
            world.setBlockState(new BlockPos(x, 99, z), Blocks.STONE.getDefaultState());
        }
        for (BlockPos pos : List.of(CAMPFIRE, WET_CAMPFIRE, COVERED_CAMPFIRE, CHURCH_CAMPFIRE)) {
            world.setBlockState(pos.down(), Blocks.STONE.getDefaultState());
            world.setBlockState(pos, Blocks.CAMPFIRE.getDefaultState().with(Properties.LIT, false)
                    .with(Properties.WATERLOGGED, pos.equals(WET_CAMPFIRE)));
        }
        world.setBlockState(COVERED_CAMPFIRE.north(2), Blocks.STONE.getDefaultState());
        world.setBlockState(COVERED_CAMPFIRE.north(2).up(), Blocks.STONE.getDefaultState());
        for (BlockPos pos : List.of(BELL, CHURCH_BELL)) {
            world.setBlockState(pos.down(), Blocks.STONE.getDefaultState());
            world.setBlockState(pos, Blocks.BELL.getDefaultState()
                    .with(BellBlock.FACING, Direction.NORTH).with(BellBlock.ATTACHMENT, Attachment.FLOOR));
        }
        // Index a real ruined church footprint around the two staged targets.
        BlockPos socket = CHURCH_CAMPFIRE.south(8);
        var socketState = ModBlocks.GUARDIAN_SOCKET.getDefaultState().with(Properties.HORIZONTAL_FACING, Direction.NORTH);
        world.setBlockState(socket, socketState);
        GuardianChurchManager.discover(world, socket, socketState);
        require(GuardianChurchManager.protectedBlock(world, CHURCH_CAMPFIRE), "Campfire fixture is outside the church");
        require(GuardianChurchManager.protectedBlock(world, CHURCH_BELL), "Bell fixture is outside the church");
        for (BlockPos open : List.of(CAMPFIRE, WET_CAMPFIRE, COVERED_CAMPFIRE, CROP, TRACKED_CROP, BELL, COVERED_CROP)) {
            require(!GuardianChurchManager.protectedBlock(world, open), "Unprotected fixture is inside the church: " + open);
        }
        for (BlockPos open : FIELD) require(!GuardianChurchManager.protectedBlock(world, open), "Field is inside the church");

        for (BlockPos pos : FIELD) plantWheat(world, pos);
        plantWheat(world, COVERED_CROP);
        plantWheat(world, CROP);
        for (int y = 0; y < 3; y++) world.setBlockState(COVERED_CROP.east().up(y), Blocks.STONE.getDefaultState());

        var simulatedPlayer = GuardianNaveSmokeMod.class.getDeclaredMethod("player", MinecraftServer.class,
                UUID.class, String.class, double.class, double.class, double.class);
        simulatedPlayer.setAccessible(true);
        caster = (ServerPlayerEntity) simulatedPlayer.invoke(null, server, UUID.randomUUID(), "ReactionTester", .5, 100., .5);
        caster.setLoaded(true);
        caster.onTeleportationDone();
        caster.setNoGravity(true);
        caster.setStackInHand(Hand.MAIN_HAND, new ItemStack(ModItems.FRACTURED_WAND));
        caster.setAttached(EWAttachments.AFFINITY, "FIRE");
        WandProgression.grant(caster, EWAttachments.SKILL_SECONDARY);
        caster.setAttached(EWAttachments.AFFINITY, "NATURE");
        WandProgression.grant(caster, EWAttachments.SKILL_ULTIMATE);
    }

    private static void plantWheat(ServerWorld world, BlockPos pos) {
        world.setBlockState(pos.down(), Blocks.FARMLAND.getDefaultState());
        world.setBlockState(pos, Blocks.WHEAT.getDefaultState());
    }

    private void aim(BlockPos target, double height) {
        caster.setPosition(target.getX() + 0.5, 100, target.getZ() - 4.5);
        Vec3d delta = Vec3d.ofBottomCenter(target).add(0, height, 0).subtract(caster.getEyePos());
        caster.setYaw(0);
        caster.setHeadYaw(0);
        caster.setPitch((float) -Math.toDegrees(Math.atan2(delta.y, delta.horizontalLength())));
    }

    private void cast(WizardAffinity affinity, String spell) {
        caster.setAttached(EWAttachments.AFFINITY, affinity.name());
        int slot = WandLoadouts.get(caster).indexOf(spell);
        require(slot >= 0, "Fixture could not equip " + spell);
        WandLoadouts.cast(caster, slot);
    }

    private static boolean lit(ServerWorld world, BlockPos pos) {
        return world.getBlockState(pos).get(Properties.LIT);
    }

    private static int age(ServerWorld world, BlockPos pos) {
        return world.getBlockState(pos).get(Properties.AGE_7);
    }

    private static boolean ringing(ServerWorld world, BlockPos pos) {
        return ((BellBlockEntity) world.getBlockEntity(pos)).ringing;
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
