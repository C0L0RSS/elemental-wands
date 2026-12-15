package com.anton.elementalwands.entity.cinder;

import com.anton.elementalwands.client.WandControls;
import com.anton.elementalwands.client.WorldReviewCamera;
import com.anton.elementalwands.data.EWAttachments;
import com.anton.elementalwands.network.ModNetworking;
import com.anton.elementalwands.util.WandProgression;
import com.anton.elementalwands.registry.ModEntities;
import com.anton.elementalwands.registry.ModItems;
import com.anton.elementalwands.world.FactionGrounds;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.InputUtil;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.SpawnRestriction;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.loot.LootTable;
import net.minecraft.registry.Registries;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.storage.NbtReadView;
import net.minecraft.storage.NbtWriteView;
import net.minecraft.util.ErrorReporter;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Difficulty;
import net.minecraft.world.GameMode;
import net.minecraft.world.GameRules;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.biome.BiomeKeys;
import org.lwjgl.glfw.GLFW;

/** Hosted only. The local survival player pays, walks off, refuses, dodges and finally parries a Collector. */
public final class TitheCollectorSmoke implements ModInitializer {
    private enum Trial { SETUP, GOLD, WAND, OFFER, PAID, WALK, REFUSE, DODGE, SHELTER, HIDE, SHIELD, FINISH }

    private Trial trial = Trial.SETUP;
    private int tick, start, offered, slam;
    private TitheCollectorEntity mob;
    private WorldReviewCamera camera;
    private boolean done;
    private ItemStack payment;
    private volatile boolean aimed;
    private volatile Throwable controlError;

    @Override public void onInitialize() {
        camera = new WorldReviewCamera();
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (done || server.getPlayerManager().getPlayerList().isEmpty()) return;
            try {
                step(server, server.getOverworld(), server.getPlayerManager().getPlayerList().getFirst());
            } catch (Throwable error) {
                done = true;
                releaseKeys();
                error.printStackTrace();
                try { Files.writeString(Path.of("TITHE_COLLECTOR_FAILED.txt"), trial + " at tick " + tick + ": " + error); }
                catch (Exception e) { e.printStackTrace(); }
                server.stop(false);
            }
        });
    }

    private void step(MinecraftServer server, ServerWorld world, ServerPlayerEntity player) throws Exception {
        if (controlError != null) throw new AssertionError("Wand input", controlError);
        int elapsed = ++tick - start;
        require(elapsed < 550, "stalled during " + trial);
        switch (trial) {
            case SETUP -> {
                if (tick == 10) {
                    server.setDifficulty(Difficulty.NORMAL, true);
                    world.getGameRules().get(GameRules.DO_MOB_SPAWNING).set(false, server);
                    world.getGameRules().get(GameRules.DO_DAYLIGHT_CYCLE).set(false, server);
                    world.getGameRules().get(GameRules.NATURAL_REGENERATION).set(false, server);
                    world.setTimeOfDay(18000);
                    checkSpawns(server, world);
                    courtyard(world);
                    player.teleport(world, .5, 100, 5.5, Set.of(), 180, 12, false);
                    player.changeGameMode(GameMode.SURVIVAL);
                    player.setStackInHand(Hand.MAIN_HAND, new ItemStack(Items.GOLD_NUGGET));
                    player.setStackInHand(Hand.OFF_HAND, new ItemStack(Items.GOLD_INGOT, 2));
                }
                if (tick == 20) spawnLegacySpirit(world);
                if (tick == 40) {
                    require(mob.isAlive() && mob.isOnGround() && Math.abs(mob.getY() - 100) < .01,
                            "upgraded Fire Spirit failed to land in the courtyard");
                    mob.discard();
                    spawn(world);
                    next(Trial.GOLD);
                }
            }
            case GOLD -> {
                require(mob.getTarget() == null && !mob.isSated() && player.getOffHandStack().getCount() == 2,
                        "holding gold led to a fight or automatic payment");
                if (!mob.isAsking() || mob.distanceTo(player) > TitheRules.ASK_DISTANCE + .01) return;
                if (++offered == 20) {
                    camera.take("tithe-demand", 2);
                    player.interact(mob, Hand.MAIN_HAND);
                    require(!mob.isSated() && player.getMainHandStack().isOf(Items.GOLD_NUGGET), "accepted a nugget");
                }
                if (offered < TitheRules.PATIENCE + 20 || camera.busy()) return;
                // Keep the same stack until payment. First leave the offhand empty and check normal input.
                payment = player.getOffHandStack();
                player.setStackInHand(Hand.OFF_HAND, ItemStack.EMPTY);
                player.setStackInHand(Hand.MAIN_HAND, new ItemStack(ModItems.FRACTURED_WAND));
                player.setAttached(EWAttachments.AFFINITY, "FIRE");
                WandProgression.grant(player, 3);
                player.setAttached(EWAttachments.WAND_LOADOUTS, Map.of("FIRE", List.of("inferno_wave", "fire_hop", "", "", "")));
                ModNetworking.syncPlayerData(player);
                float yaw = (float) Math.toDegrees(Math.atan2(player.getX() - mob.getX(), mob.getZ() - player.getZ()));
                player.teleport(world, player.getX(), player.getY(), player.getZ(), Set.of(), yaw, 10, false);
                var client = MinecraftClient.getInstance();
                client.execute(() -> client.options.sneakKey.setPressed(true));
                next(Trial.WAND);
            }
            case WAND -> {
                if (elapsed == 12) wandUse(mob.getId(), false);
                if (!aimed) return;
                require(!mob.isSated() && player.isSneaking(), "ordinary sneaking cast paid the Collector");
                player.setStackInHand(Hand.OFF_HAND, payment);
                next(Trial.OFFER);
            }
            case OFFER -> {
                if (elapsed == 10) wandUse(mob.getId(), true);
                require(elapsed < 80, "vanilla offhand interaction failed to reach the server");
                if (!mob.isSated()) return;
                releaseKeys();
                require(mob.isAccepting() && mob.isSated() && mob.paidIngots() == 1 && player.getOffHandStack().getCount() == 1,
                        "off-hand payment failed");
                player.interact(mob, Hand.OFF_HAND);
                require(player.getOffHandStack().getCount() == 1, "charged a second ingot");
                checkPaidSave(world);
                next(Trial.PAID);
            }
            case PAID -> {
                if (elapsed == 7) camera.take("tithe-payment", 1);
                if (elapsed == 55) {
                    require(!mob.isAccepting() && mob.isSated() && mob.getTarget() == null, "bow did not end peacefully");
                    player.teleport(world, 32.5, 100, 2.5, Set.of(), 180, 12, false);
                }
                if (elapsed < 170) return;
                require(mob.isRemoved() && ingots(world) == 0, "paid collector stayed or shed its ingot");
                player.setStackInHand(Hand.OFF_HAND, ItemStack.EMPTY);
                resetPlayer(world, player);
                spawn(world);
                next(Trial.WALK);
            }
            case WALK -> {
                if (offered == 0 && mob.isAsking() && mob.distanceTo(player) < 3) {
                    offered = tick;
                    player.teleport(world, 32.5, 100, 2.5, Set.of(), 180, 12, false);
                }
                if (offered == 0) return;
                if (tick == offered + 12) resetPlayer(world, player);
                if (tick < offered + 42) return;
                require(!mob.isAsking() && !mob.isSlamming() && mob.getTarget() == null, "pursued a departing visitor");
                mob.discard();
                spawn(world);
                next(Trial.REFUSE);
            }
            case REFUSE, DODGE, SHELTER, SHIELD -> attack(world, player, elapsed);
            case HIDE -> losePursuit(world, player, elapsed);
            case FINISH -> {
                if (elapsed < 50 || camera.busy()) return;
                require(mob.isRemoved(), "death clip failed to end");
                done = true;
                Files.writeString(Path.of("TITHE_COLLECTOR_PASSED.txt"),
                        "Stable IDs, legacy Fire Spirit landing and saved Collector gravity, Nether biomes, valley spawn budget and gate cap, loot, patience, wand aim without gold, Sneak + Use with offhand gold, save, departure, "
                        + "walk-away, refusal and hit frame, repeated attack, sidestep, cover, breaking pursuit, renewed provocation, shield, truce and refund.");
                server.stop(false);
            }
        }
    }

    private void attack(ServerWorld world, ServerPlayerEntity player, int elapsed) {
        if (slam == 0) {
            if (!mob.isSlamming()) return;
            slam = tick;
            if (trial == Trial.REFUSE) {
                require(elapsed >= TitheRules.PATIENCE, "attacked before the offer expired");
                player.setStackInHand(Hand.MAIN_HAND, new ItemStack(Items.GOLD_INGOT));
                player.interact(mob, Hand.MAIN_HAND);
                require(!mob.isSated() && player.getMainHandStack().isOf(Items.GOLD_INGOT), "accepted payment during the swing");
                player.setStackInHand(Hand.MAIN_HAND, ItemStack.EMPTY);
            } else if (trial == Trial.SHELTER || trial == Trial.SHIELD) {
                require(elapsed < TitheRules.PATIENCE, "ignored a direct attack");
                if (trial == Trial.SHIELD) {
                    player.setStackInHand(Hand.OFF_HAND, new ItemStack(Items.SHIELD));
                    useKey(true);
                }
            }
        }
        int swing = tick - slam;
        if (swing == TitheRules.COMMIT + 1) {
            switch (trial) {
                case REFUSE -> camera.take("tithe-commit", 1);
                case DODGE -> player.teleport(world, 4.5, 100, 2.65, Set.of(), 120, 12, false);
                case SHELTER -> wall(world, true);
                case SHIELD -> require(player.isBlocking(), "shield was not raised");
                default -> throw new AssertionError(trial);
            }
        }
        if (swing < TitheRules.HIT) require(player.getHealth() == 20 && !player.isOnFire(), "damage during the windup");
        if (swing == TitheRules.HIT) {
            if (trial == Trial.REFUSE) {
                require(player.getHealth() == 20 - TitheRules.DAMAGE && player.isOnFire(), "missed the marked hit frame");
                player.extinguish();
                player.setHealth(20);
            } else {
                require(player.getHealth() == 20 && !player.isOnFire(), "hit despite " + trial);
                if (trial == Trial.SHELTER) {
                    require(world.getBlockState(new BlockPos(0, 101, 1)).isOf(Blocks.BLACKSTONE), "destroyed cover");
                    wall(world, false);
                }
                if (trial == Trial.SHIELD) {
                    require(player.getOffHandStack().getDamage() > 0, "shield never intercepted the coffer");
                    useKey(false);
                    player.stopUsingItem();
                }
            }
        }
        if (swing < TitheRules.BUSY + 1) return;
        require(!mob.isSlamming(), "swing never recovered");
        resetPlayer(world, player);
        switch (trial) {
            case REFUSE -> next(Trial.DODGE); // The same angry Collector must take another swing.
            case DODGE -> {
                mob.discard();
                spawn(world);
                provoke(world, player);
                next(Trial.SHELTER);
            }
            case SHELTER -> {
                // Hit an established mob so vanilla's revenge goal sees a fresh attack timestamp.
                provoke(world, player);
                next(Trial.HIDE);
            }
            case SHIELD -> {
                player.setStackInHand(Hand.MAIN_HAND, new ItemStack(Items.GOLD_INGOT));
                player.interact(mob, Hand.MAIN_HAND);
                require(mob.isSated() && mob.getTarget() == null && player.getMainHandStack().isEmpty(), "payment failed to end the fight");
                require(mob.damage(world, world.getDamageSources().playerAttack(player), 100) && !mob.isAlive(), "could not kill");
                require(ingots(world) == 1, "broken coffer did not spill exactly its one ingot");
                next(Trial.FINISH);
            }
            default -> throw new AssertionError(trial);
        }
    }

    private void provoke(ServerWorld world, ServerPlayerEntity player) {
        require(mob.damage(world, world.getDamageSources().playerAttack(player), 1), "could not provoke");
        mob.setVelocity(Vec3d.ZERO);
    }

    private void losePursuit(ServerWorld world, ServerPlayerEntity player, int elapsed) {
        int hide = 5; // Give the revenge goal time to start before blocking sight during recovery.
        int timeout = hide + TitheRules.OUT_OF_REACH;
        if (elapsed == hide) wall(world, true);
        if (elapsed < timeout) {
            require(mob.getTarget() == player && !mob.isSlamming(), "abandoned a valid chase too early");
            if (elapsed >= hide) require(!mob.canSee(player), "walked around cover");
            return;
        }
        require(mob.getTarget() == null && !mob.isAsking() && !mob.isSlamming(), "revenge restored a lost target");
        if (elapsed == timeout + 5) {
            wall(world, false);
            mob.refreshPositionAndAngles(.5, 100, .5, 0, 0);
            require(mob.canSee(player), "did not regain sight after hiding");
        }
        if (elapsed < timeout + 25) return;
        // During the quiet period a fresh attack must still provoke this same Collector.
        mob.refreshPositionAndAngles(.5, 100, .5, 0, 0);
        provoke(world, player);
        next(Trial.SHIELD);
    }

    private void next(Trial next) {
        trial = next;
        start = tick;
        offered = slam = 0;
    }

    /** Simulate the input in the disposable game only. No OS input, focus changes or key remapping. */
    private void wandUse(int collectorId, boolean offer) {
        var client = MinecraftClient.getInstance();
        client.execute(() -> {
            boolean focused = client.isWindowFocused();
            try {
                // The fixture may run hidden. This updates the in-memory client flag, never the actual window.
                client.onWindowFocusChanged(true);
                require(client.currentScreen == null && client.player != null && client.player.isSneaking(),
                        "client was not ready to sneak");
                require(client.crosshairTarget instanceof EntityHitResult hit && hit.getEntity().getId() == collectorId,
                        "crosshair missed the Collector");
                require(client.player.getMainHandStack().isOf(ModItems.FRACTURED_WAND)
                        && client.player.getOffHandStack().isOf(Items.GOLD_INGOT) == offer, "hand sync");
                var binding = InputUtil.fromTranslationKey(client.options.useKey.getBoundKeyTranslationKey());
                boolean mouse = binding.getCategory() == InputUtil.Type.MOUSE;
                boolean cast = WandControls.input(mouse, binding.getCode(), GLFW.GLFW_PRESS);
                if (offer) {
                    require(!cast && !WandControls.aimingLeap(), "wand stole offhand payment");
                    // Feed the unclaimed input to vanilla. The normal client interaction must pay the server mob.
                    client.options.useKey.setPressed(true);
                } else {
                    require(cast && WandControls.aimingLeap(), "empty offhand blocked the spell");
                    WandControls.clear(); // Cancel the preview without committing a leap.
                    WandControls.input(mouse, binding.getCode(), GLFW.GLFW_RELEASE);
                    aimed = true;
                }
            } catch (Throwable failure) {
                controlError = failure;
            } finally {
                client.onWindowFocusChanged(focused);
            }
        });
    }

    private static void releaseKeys() {
        var client = MinecraftClient.getInstance();
        client.execute(() -> {
            client.options.useKey.setPressed(false);
            client.options.sneakKey.setPressed(false);
            WandControls.clear();
        });
    }

    private static void useKey(boolean down) {
        var client = MinecraftClient.getInstance();
        client.execute(() -> client.options.useKey.setPressed(down));
    }

    private static void resetPlayer(ServerWorld world, ServerPlayerEntity player) {
        player.setVelocity(Vec3d.ZERO);
        player.setStackInHand(Hand.MAIN_HAND, ItemStack.EMPTY);
        player.teleport(world, .5, 100, 2.65, Set.of(), 180, 12, false);
    }

    private void spawn(ServerWorld world) {
        mob = ModEntities.FIRE_SPIRIT.create(world, SpawnReason.COMMAND);
        mob.refreshPositionAndAngles(.5, 100, .5, 0, 0);
        require(world.spawnEntity(mob), "failed to spawn");
    }

    private void spawnLegacySpirit(ServerWorld world) {
        var source = ModEntities.FIRE_SPIRIT.create(world, SpawnReason.COMMAND);
        source.refreshPositionAndAngles(12.5, 102.5, .5, 0, 0);
        source.setNoGravity(true);
        source.fallDistance = 40;
        var view = NbtWriteView.create(ErrorReporter.EMPTY, world.getRegistryManager());
        source.writeData(view);
        var data = view.getNbt();
        var current = ModEntities.FIRE_SPIRIT.create(world, SpawnReason.LOAD);
        current.readData(NbtReadView.create(ErrorReporter.EMPTY, world.getRegistryManager(), data));
        require(current.hasNoGravity(), "overrode a saved Collector's deliberate NoGravity flag");

        // Remove the only three additions to the old spirit's vanilla save format.
        data.remove("TithePaid");
        data.remove("TitheSated");
        data.remove("TitheLeaving");
        mob = ModEntities.FIRE_SPIRIT.create(world, SpawnReason.LOAD);
        mob.readData(NbtReadView.create(ErrorReporter.EMPTY, world.getRegistryManager(), data));
        require(!mob.hasNoGravity() && mob.fallDistance == 0 && mob.getUuid().equals(source.getUuid()),
                "legacy flight state survived migration or identity changed");
        require(world.spawnEntity(mob), "failed to spawn the upgraded Fire Spirit");
    }

    private void checkPaidSave(ServerWorld world) {
        var view = NbtWriteView.create(ErrorReporter.EMPTY, world.getRegistryManager());
        mob.writeData(view);
        var copy = ModEntities.FIRE_SPIRIT.create(world, SpawnReason.LOAD);
        copy.readData(NbtReadView.create(ErrorReporter.EMPTY, world.getRegistryManager(), view.getNbt()));
        require(copy.isSated() && copy.paidIngots() == 1 && copy.getTarget() == null, "forgot payment on reload");
    }

    private static int ingots(ServerWorld world) {
        return world.getEntitiesByClass(ItemEntity.class, new Box(-16, 90, -16, 20, 115, 20),
                item -> item.getStack().isOf(Items.GOLD_INGOT)).stream().mapToInt(item -> item.getStack().getCount()).sum();
    }

    private static void checkSpawns(MinecraftServer server, ServerWorld world) {
        require(Registries.ENTITY_TYPE.getId(ModEntities.FIRE_SPIRIT).toString().equals("elementalwands:fire_spirit")
                && Registries.ITEM.getId(ModItems.FIRE_SPIRIT_SPAWN_EGG).toString().equals("elementalwands:fire_spirit_spawn_egg"),
                "legacy identifiers changed");
        require(server.getReloadableRegistries().getLootTable(ModEntities.FIRE_SPIRIT.getLootTableKey().orElseThrow())
                != LootTable.EMPTY, "missing loot table");
        var biomes = world.getRegistryManager().getOrThrow(RegistryKeys.BIOME);
        Set<RegistryKey<Biome>> actual = new HashSet<>();
        for (var biome : biomes) {
            for (var group : SpawnGroup.values()) {
                for (var spawn : biome.getSpawnSettings().getSpawnEntries(group).getEntries()) {
                    var entry = spawn.value();
                    if (entry.type() != ModEntities.FIRE_SPIRIT) continue;
                    var key = biomes.getKey(biome).orElseThrow();
                    var density = biome.getSpawnSettings().getSpawnDensity(ModEntities.FIRE_SPIRIT);
                    if (key.equals(BiomeKeys.SOUL_SAND_VALLEY)) {
                        require(density != null && density.equals(biome.getSpawnSettings().getSpawnDensity(EntityType.SKELETON)),
                                "Collector bypassed the soul sand valley spawn budget");
                    } else require(density == null, "valley spawn budget applied to " + key);
                    boolean crimson = key.equals(BiomeKeys.CRIMSON_FOREST);
                    require(actual.add(key) && group == SpawnGroup.MONSTER && entry.minGroupSize() == 1
                            && entry.maxGroupSize() == (crimson ? 1 : TitheRules.NETHER_GROUP_MAX)
                            && spawn.weight() == (crimson ? TitheRules.CRIMSON_WEIGHT : TitheRules.NETHER_WEIGHT),
                            "unexpected spawn settings for " + key);
                }
            }
        }
        require(actual.equals(Set.of(BiomeKeys.NETHER_WASTES, BiomeKeys.SOUL_SAND_VALLEY, BiomeKeys.BASALT_DELTAS,
                BiomeKeys.CRIMSON_FOREST)), "wrong spawn biomes " + actual);
        var grounds = FactionGrounds.grounds().stream().filter(g -> g.mob() == ModEntities.FIRE_SPIRIT).toList();
        require(grounds.size() == 1 && grounds.getFirst().structure().equals("pyre_gate") && grounds.getFirst().cap() == 3
                && !grounds.getFirst().nightOnly(), "wrong gate registration");
        var gate = grounds.getFirst();
        var nether = server.getWorld(World.NETHER);
        require(nether != null && gate.when() != null && gate.when().test(nether, BlockPos.ORIGIN)
                && !gate.when().test(world, BlockPos.ORIGIN), "gate top-ups escaped the Nether");
        require(!SpawnRestriction.canSpawn(ModEntities.FIRE_SPIRIT, world, SpawnReason.NATURAL, BlockPos.ORIGIN, world.getRandom()),
                "a transplanted biome can spawn Collectors outside the Nether");
    }

    private static void wall(ServerWorld world, boolean present) {
        for (int x = -8; x <= 8; x++) for (int y = 100; y <= 102; y++)
            world.setBlockState(new BlockPos(x, y, 1), (present ? Blocks.BLACKSTONE : Blocks.AIR).getDefaultState());
    }

    private static void courtyard(ServerWorld world) {
        for (int x = -12; x <= 35; x++) for (int z = -8; z <= 12; z++) {
            var pos = new BlockPos(x, 99, z);
            world.setBlockState(pos, (Math.abs(x) % 4 == 0 ? Blocks.POLISHED_BLACKSTONE_BRICKS : Blocks.NETHER_BRICKS).getDefaultState());
            if (z == -5 || Math.abs(x) == 9) {
                for (int y = 1; y < 6; y++) world.setBlockState(pos.up(y),
                        (y == 4 ? Blocks.POLISHED_BLACKSTONE_BRICKS : Blocks.RED_NETHER_BRICKS).getDefaultState());
            }
            if (Math.abs(x) == 3 && (z == -3 || z == 5)) {
                world.setBlockState(pos.up(), Blocks.GILDED_BLACKSTONE.getDefaultState());
                world.setBlockState(pos.up(2), Blocks.LANTERN.getDefaultState());
            }
        }
    }

    private static void require(boolean value, String message) {
        if (!value) throw new AssertionError(message);
    }
}
