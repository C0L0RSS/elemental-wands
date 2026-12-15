package com.anton.elementalwands.entity.stone;

import com.anton.elementalwands.church.GuardianChurchLoot;
import com.anton.elementalwands.church.GuardianChurchManager;
import com.anton.elementalwands.entity.StoneZombieEntity;
import com.anton.elementalwands.registry.ModBlocks;
import com.anton.elementalwands.registry.ModEntities;
import com.anton.elementalwands.world.FactionGrounds;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.block.BellBlock;
import net.minecraft.block.Blocks;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.entity.SpawnReason;
import net.minecraft.loot.LootTable;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.GameRules;

/** Hosted encounter in a disposable flat world. Receipt prefix STONE_FACTION. */
public final class StoneFactionSmokeMod implements ModInitializer {
    private int tick;
    private ServerPlayerEntity player;
    private StoneZombieEntity statue, far;
    private BellbackEntity crab;
    private Vec3d statueAt, shellAt;
    private boolean heard, hunted, greetedAgain;
    private final BlockPos bell = new BlockPos(8, 100, 3);

    private static void require(boolean value, String why) {
        if (!value) throw new AssertionError(why);
    }

    @Override
    public void onInitialize() {
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            try { run(server); }
            catch (Throwable error) {
                error.printStackTrace();
                try { Files.writeString(Path.of("STONE_FACTION_FAILED.txt"), error.toString()); } catch (Exception ignored) {}
                server.stop(false);
            }
        });
    }

    private void run(MinecraftServer server) throws Exception {
        tick++;
        ServerWorld world = server.getOverworld();
        if (tick == 30) {
            // Peaceful would remove every hostile mob and cancel mob damage.
            server.setDifficulty(net.minecraft.world.Difficulty.NORMAL, true);
            for (int cx = -1; cx <= 2; cx++) for (int cz = -1; cz <= 1; cz++) { world.getChunk(cx, cz); world.setChunkForced(cx, cz, true); }
            for (int x = -10; x <= 40; x++) for (int z = -10; z <= 10; z++) world.setBlockState(new BlockPos(x, 99, z), Blocks.STONE.getDefaultState());
            world.getGameRules().get(GameRules.DO_MOB_SPAWNING).set(false, server);
            require(server.getReloadableRegistries().getLootTable(ModEntities.STONE_ZOMBIE.getLootTableKey().orElseThrow()) != LootTable.EMPTY, "parishioner loot");
            require(server.getReloadableRegistries().getLootTable(StoneFactionContent.CRACKED_BELL.getLootTableKey().orElseThrow()) != LootTable.EMPTY, "bell loot");
            int rewards = 0;
            for (int side : new int[]{-5, 5}) {
                for (var stack : GuardianChurchLoot.roll(world, bell, side)) {
                    if (stack.isOf(StoneFactionContent.CRACKED_BELL_ITEM)) rewards += stack.getCount();
                }
            }
            require(rewards == 1, "one bell between the two sanctuary chests");
            statue = congregant(world, 10.5, 7.5);
            far = congregant(world, 30.5, .5);
            statueAt = statue.getEntityPos();
            player = player(server, "BellTester", 9.5);
            checkSpawns(world);
            checkDespawn(world);
        }
        if (tick == 60) {
            require(statue.isStatue() && statue.getEntityPos().squaredDistanceTo(statueAt) < 1e-4, "a visitor alone leaves the statue still " + statue.getEntityPos() + " state " + statue.mode());
            crab = crab(world, .5);
        }
        if (tick > 60 && tick < 190) {
            require(crab.getTarget() == null, "no hostile target");
            if (!heard && !statue.isStatue()) {
                require(crab.state() == BellbackEntity.RINGING && crab.getX() > 6 && crab.distanceTo(player) < 3,
                        "the crab approached before the greeting");
                require(player.getHealth() == player.getMaxHealth() && player.getVelocity().horizontalLengthSquared() < 1e-6
                        && player.getY() == 100 && player.getVelocity().y <= 0, "the chime did no damage or shove");
                heard = true;
            }
            if (statue.getTarget() == player && statue.getEntityPos().distanceTo(statueAt) > .25) hunted = true;
        }
        if (tick == 190) {
            require(heard && hunted, "greet and hunt, heard=" + heard + " hunted=" + hunted + " x=" + crab.getX()
                    + " state=" + crab.state() + " statue=" + statue.mode() + " target=" + statue.getTarget());
            require(far.isStatue(), "distant statue slept");
            statue.discard();
            statue = congregant(world, 10.5, 5.5);
        }
        if (tick == 280) {
            require(statue.isStatue() && crab.state() == BellbackEntity.OPEN, "no repeat while a visitor lingers");
            player.setPosition(34.5, 100, .5);
        }
        if (tick == 400) {
            require(crab.getX() < 13 && crab.getTarget() == null, "stayed home");
            player.setPosition(crab.getX() + 1.8, 100, crab.getZ());
        }
        if (tick > 400 && tick < 495 && !greetedAgain && crab.state() == BellbackEntity.RINGING) {
            greetedAgain = true;
            require(statue.isStatue(), "no chime yet");
            player.attack(crab);
            require(crab.state() == BellbackEntity.TUCKING && !statue.isStatue(), "player hit interrupts the greeting and immediately rings");
            statue.discard();
            statue = congregant(world, 8.5, 4.5);
        }
        if (tick == 435) shellAt = crab.getEntityPos();
        if (tick == 455) {
            require(crab.getEntityPos().squaredDistanceTo(shellAt) < .01, "the closed shell stays put");
            require(greetedAgain && crab.state() == BellbackEntity.TUCKED && statue.isStatue(), "tucked without a delayed second chime");
            crab.damage(world, world.getDamageSources().playerAttack(player), 1000);
            require(!statue.isStatue() && crab.state() == BellbackEntity.TUCKED, "a strong tap still rings and leaves it sheltered");
            crab.damage(world, world.getDamageSources().generic(), 1000);
            require(crab.isAlive() && crab.getHealth() == crab.getMaxHealth(), "no damage in or out of shell");
            statue.discard();
        }
        if (tick == 545) {
            require(crab.state() == BellbackEntity.OPEN && crab.getTarget() == null, "came out peacefully");
            crab.discard();
            player.setPosition(7.5, 100, .5);
            statue = congregant(world, 9.5, 6.5);
            world.setBlockState(bell, Blocks.BELL.getDefaultState());
            require(((BellBlock)Blocks.BELL).ring(player, world, bell, Direction.NORTH) && !statue.isStatue(), "vanilla bell woke the statue");
        }
        if (tick == 585) {
            require(statue.getTarget() == player, "parishioner hunted the bell ringer");
            statue.discard();
            statue = congregant(world, 9.5, 6.5);
            world.setBlockState(bell, StoneFactionContent.CRACKED_BELL.getDefaultState());
            CrackedBellBlock.ring(world, bell, player);
            require(!statue.isStatue() && far.isStatue(), "cracked bell woke only local statues");
            crab = crab(world, 17.5);
        }
        if (tick == 596) {
            require(crab.getX() < 17.4, "started running over");
            player.setPosition(-5.5, 100, .5);
        }
        if (tick == 647) {
            require(crab.getX() > 5 && crab.state() == BellbackEntity.OPEN, "broke off a greeting when the player ran away");
            crab.discard();
            GuardianChurchManager.discover(world, bell, ModBlocks.GUARDIAN_SOCKET.getDefaultState());
            GuardianChurchManager.siteAt(world, bell).phase = GuardianChurchManager.Phase.RESTORED;
            require(StoneFactionQuiet.released(world, statue.getBlockPos()), "restored site indexed");
        }
        if (tick == 710) {
            require(statue.isStatue() && statue.statuePose() == 0, "awake hunter knelt after restoration");
            CrackedBellBlock.ring(world, bell, player);
            crab = crab(world, statue.getX() - 1);
            crab.damage(world, world.getDamageSources().playerAttack(player), 20);
            require(statue.isStatue() && crab.state() == BellbackEntity.TUCKING, "bells leave restored parishioners at peace");
            Files.writeString(Path.of("STONE_FACTION_PASSED.txt"),
                    "Passed spawn pools, church caps, idle despawning, greeting, pursuit, no shove, visit reset, chase limit, shell hits, immunity, both bell blocks, loot and restored quiet.\n");
            server.stop(false);
        }
    }

    private static void checkSpawns(ServerWorld world) {
        boolean wildStatue = false;
        for (var biome : world.getRegistryManager().getOrThrow(RegistryKeys.BIOME)) {
            for (var group : SpawnGroup.values()) {
                for (var spawn : biome.getSpawnSettings().getSpawnEntries(group).getEntries()) {
                    var entry = spawn.value();
                    require(entry.type() != StoneFactionContent.BELLBACK, "Bellbacks must be absent from biome spawns");
                    if (entry.type() == ModEntities.STONE_ZOMBIE) {
                        require(group == SpawnGroup.MONSTER && spawn.weight() == 1
                                && entry.minGroupSize() == 1 && entry.maxGroupSize() == 1, "rare solitary wilderness statue");
                        wildStatue = true;
                    }
                }
            }
        }
        require(wildStatue, "wilderness statues still registered");
        int crabs = 0, statues = 0;
        for (var ground : FactionGrounds.grounds()) {
            if (ground.mob() != StoneFactionContent.BELLBACK && ground.mob() != ModEntities.STONE_ZOMBIE) continue;
            require(ground.structure().equals("guardian_church") && ground.radius() == 40, "church grounds only");
            if (ground.mob() == StoneFactionContent.BELLBACK) crabs += ground.cap();
            else statues += ground.cap();
        }
        require(crabs == 2 && statues == 6, "local spawn caps");
    }

    private static void checkDespawn(ServerWorld world) {
        // Normal ticking distance checks with the visitor directly below, well outside despawn range.
        for (var type : java.util.List.of(StoneFactionContent.BELLBACK, ModEntities.STONE_ZOMBIE)) {
            var mob = type.create(world, SpawnReason.NATURAL);
            mob.refreshPositionAndAngles(9.5, 240, .5, 0, 0);
            mob.initialize(world, world.getLocalDifficulty(mob.getBlockPos()), SpawnReason.NATURAL, null);
            mob.addCommandTag(FactionGrounds.TAG);
            require(world.spawnEntity(mob), "could not spawn " + type);
            if (mob instanceof StoneZombieEntity parishioner) require(parishioner.isStatue(), "dormant before despawn");
            mob.checkDespawn();
            require(mob.isRemoved(), "distant natural mob should despawn even when tagged " + type);
        }
    }

    private static BellbackEntity crab(ServerWorld world, double x) {
        BellbackEntity e = StoneFactionContent.BELLBACK.create(world, SpawnReason.SPAWN_ITEM_USE);
        e.refreshPositionAndAngles(x, 100, .5, 0, 0);
        world.spawnEntity(e);
        return e;
    }

    private static StoneZombieEntity congregant(ServerWorld world, double x, double z) {
        StoneZombieEntity e = ModEntities.STONE_ZOMBIE.create(world, SpawnReason.SPAWN_ITEM_USE);
        e.refreshPositionAndAngles(x, 100, z, 0, 0);
        e.initialize(world, world.getLocalDifficulty(e.getBlockPos()), SpawnReason.SPAWN_ITEM_USE, null);
        world.spawnEntity(e);
        return e;
    }

    private static ServerPlayerEntity player(MinecraftServer server, String name, double x) throws Exception {
        var factory = com.anton.elementalwands.arena.GuardianNaveSmokeMod.class.getDeclaredMethod("player",
                MinecraftServer.class, UUID.class, String.class, double.class, double.class, double.class);
        factory.setAccessible(true);
        var player = (ServerPlayerEntity)factory.invoke(null, server, UUID.randomUUID(), name, x, 100.0, .5);
        player.setLoaded(true); player.onTeleportationDone();
        return player;
    }
}
