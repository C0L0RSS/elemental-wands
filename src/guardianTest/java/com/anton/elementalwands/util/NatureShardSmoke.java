package com.anton.elementalwands.util;

import com.anton.elementalwands.arena.GuardianNaveSmokeMod;
import com.anton.elementalwands.data.EWAttachments;
import com.anton.elementalwands.entity.SeedProjectileEntity;
import com.anton.elementalwands.entity.SentryBloomEntity;
import com.anton.elementalwands.entity.SentryBloomPodEntity;
import com.anton.elementalwands.entity.ThornLashEntity;
import com.anton.elementalwands.item.AbstractWandItem;
import com.anton.elementalwands.party.PartyManager;
import com.anton.elementalwands.registry.ModItems;
import com.anton.elementalwands.shard.ShardContent;
import com.anton.elementalwands.shard.ShardRules;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.passive.CowEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.GameRules;
import net.minecraft.world.RaycastContext;

/** Parallel lanes keep each shard's real cooldown intact. All five attacks start through the player's loadout. */
public final class NatureShardSmoke implements ModInitializer {
    private static final List<String> ATTACKS = List.of("seed", "thorn_lash", "tendril_bloom", "shoulder_bloom", "overripe");
    private static final List<String> GARDEN = List.of("seed", "overgrowth", "tendril_bloom", "shoulder_bloom", "overripe");
    private static final List<String> MOVEMENT = List.of("springbloom", "overgrowth", "vine_swing", "shoulder_bloom", "seed");
    private static final BlockPos ANCHOR = new BlockPos(-12, 109, 8);
    private ServerPlayerEntity seed, bite, shielded, planted, carried, support;
    private ServerPlayerEntity seedTarget, biteTarget, safeTarget, plantTarget, shoulderTarget, wearer;
    private SentryBloomEntity shoulder;
    private static final BlockPos SINGLE = new BlockPos(18, 100, 12);
    private ServerPlayerEntity graze, plainGraze, grazeFriend, behindWall, stemTarget, spitGraze, pointBlank;
    private boolean harvested;
    private int tick;

    @Override public void onInitialize() {
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            try { run(server, ++tick); }
            catch (Throwable failure) {
                failure.printStackTrace();
                try { Files.writeString(Path.of("NATURE_SHARDS_FAILED.txt"), tick + " " + failure); }
                catch (Exception ignored) {}
                server.stop(false);
            }
        });
    }

    private void run(MinecraftServer server, int t) throws Exception {
        var world = server.getOverworld();
        if (t == 22) {
            world.getGameRules().get(GameRules.DO_MOB_SPAWNING).set(false, server);
            for (int x = -2; x <= 4; x++) for (int z = -1; z <= 1; z++) {
                world.getChunk(x, z);
                world.setChunkForced(x, z, true);
            }
            for (var at : BlockPos.iterate(-29, 99, -4, 69, 99, 25))
                world.setBlockState(at, Blocks.STONE.getDefaultState());
            world.setBlockState(ANCHOR, Blocks.STONE.getDefaultState());
            shielded = caster(server, "WallBite", -24, ATTACKS);
            safeTarget = player(server, "SafeTarget", -24, 4);
            for (int y = 100; y <= 102; y++) world.setBlockState(new BlockPos(-24, y, 2), Blocks.STONE.getDefaultState());
            support = caster(server, "Sprout", -12, MOVEMENT);
            seed = caster(server, "Seed", 0, ATTACKS);
            seedTarget = player(server, "SeedTarget", 0, 6);
            bite = caster(server, "Thorn", 12, ATTACKS);
            biteTarget = player(server, "BiteTarget", 12, 3);
            planted = caster(server, "Planted", 24, GARDEN);
            plantTarget = player(server, "PlantTarget", 24, 20);
            carried = caster(server, "Carried", 36, GARDEN);
            wearer = player(server, "Wearer", 36, 3);
            shoulderTarget = player(server, "ShoulderTarget", 36, 10);
            party(server, carried, wearer);
        }
        if (t == 32) {
            for (var caster : List.of(seed, bite, shielded, planted, carried, support)) arm(caster);
            WandLoadouts.cast(seed, 4);
            require(ShardContent.waiting(seed), "Overripe without a bank spent a shard");
            WandLoadouts.cast(seed, 0);
            expectCast(world, seed, SeedProjectileEntity.class);
            var flowerSeed = new SeedProjectileEntity(world, seed, seed.getEyePos(), net.minecraft.util.math.Vec3d.ZERO, seedTarget);
            startSeedChecks(server);
            require(flowerSeed.fromFlower() && !flowerSeed.shouldSave(), "Flower shot would reload as hand-cast Seed");
            for (var caster : List.of(bite, shielded)) {
                caster.setHealth(10);
                WandLoadouts.cast(caster, 1);
                expectCast(world, caster, ThornLashEntity.class);
            }
            FlowerTurretManager.mark(planted, plantTarget);
            WandLoadouts.cast(planted, 2);
            expectCast(world, planted, SentryBloomPodEntity.class);
            WandLoadouts.cast(carried, 3, false);
            require(ShardContent.waiting(carried), "Held shoulder press spent a shard");
            WandLoadouts.cast(carried, 3);
            shoulder = FlowerTurretManager.shoulderHead(carried);
            require(shoulder != null && shoulder.wearerId() == wearer.getId() && ShardContent.powered(shoulder)
                    && !ShardContent.waiting(carried), "Shoulder failed to empower on the ally");
            close(shoulder.scale(), .58f * ShardRules.VISUAL_SCALE, "Shoulder scale");

            var bed = new BlockPos(-12, 100, 2);
            require(FlowerTurretManager.plant(world, support, bed), "Support plant setup");
            FlowerTurretManager.bank(world, bed, support, 20);
            support.setHealth(10);
            support.setPitch(32);
            WandLoadouts.cast(support, 1);
            close(support.getHealth(), 14, "Ordinary collection");
            require(ShardContent.waiting(support), "Collecting took a shard");
            support.setPitch(0);
            WandLoadouts.cast(support, 0);
            require(ShardContent.waiting(support) && support.hasAttached(EWAttachments.SPRINGBLOOM_READY),
                    "Springbloom took a shard or did not launch");
        }
        if (t == 40) {
            close(seedTarget.getHealth(), 12, "Empowered Seed PvP");
            require(FlowerTurretManager.marked(world, seed.getUuid()) == seedTarget, "Seed lost its mark");
            close(biteTarget.getHealth(), 12, "One empowered bite");
            close(bite.getHealth(), 16, "Thornbite healing cap");
            close(safeTarget.getHealth(), 20, "Bite passed through a wall");
            close(shielded.getHealth(), 10, "Blocked bite healed");
            for (var caster : List.of(planted, carried, support)) {
                AbstractWandItem.addUltimateCharge(caster.getMainHandStack(), 100);
                WandLoadouts.cast(caster, 1);
                require(FullBloomManager.blooming(caster), "Full Bloom did not activate");
            }
            require(ShardContent.waiting(support), "Full Bloom spent a shard");
        }
        if (t == 48) {
            require(shoulder.shots() == 0, "Carried flower fired without a mark");
            var heads = world.getEntitiesByClass(SentryBloomEntity.class, wearer.getBoundingBox().expand(2),
                    e -> e.wearerId() == wearer.getId());
            require(heads.size() == 2 && heads.stream().allMatch(ShardContent::powered), "Carried twin lost its power");
            FlowerTurretManager.mark(carried, shoulderTarget);
            // Aim through the middle of the near face, with the anchor in the world since platform setup.
            var eye = support.getEyePos();
            var aim = net.minecraft.util.math.Vec3d.ofCenter(ANCHOR).add(0, 0, -.5).subtract(eye);
            face(support, (float)Math.toDegrees(Math.atan2(-aim.x, aim.z)),
                    (float)-Math.toDegrees(Math.atan2(aim.y, aim.horizontalLength())));
            // Vanilla samples pitch sine and cosine from a table. The resulting vector can be shorter than one.
            var look = support.getRotationVec(1);
            require(look.normalize().dotProduct(aim.normalize()) > .99999,
                    "Vine aim " + look + " did not follow " + aim.normalize() + ", head " + support.getHeadYaw());
            var ray = world.raycast(new RaycastContext(eye, eye.add(look.multiply(22)),
                    RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, support));
            require(world.isChunkLoaded(ANCHOR) && ANCHOR.equals(ray.getBlockPos()), "Vine anchor missed from " + eye
                    + ", hit " + ray.getBlockPos() + ", loaded " + world.isChunkLoaded(ANCHOR));
            require(ShardContent.waiting(support), "Full Bloom removed a pending shard after its cast");
            require(TrickCombat.ready(support, NatureTricks.VINE), "Vine Swing caster unavailable");
            WandLoadouts.cast(support, 2);
            require(ShardContent.waiting(support), "Vine Swing spent a shard");
            require(NatureTricks.swinging(support), "Vine Swing did not start at " + ray.getPos()
                    + ", facing " + ray.getSide() + ", tick " + world.getTime() + ", cooldown " + WandCooldowns.state(support)
                    + ", flying " + support.getAbilities().flying + ", riding " + support.hasVehicle());
        }
        if (t == 56) {
            close(graze.getHealth(), 12, "Empowered hand seed graze");
            close(plainGraze.getHealth(), 20, "Ordinary seed widened");
            close(grazeFriend.getHealth(), 20, "Seed hit a party member");
            close(behindWall.getHealth(), 20, "Seed grazed through cover");
            close(stemTarget.getHealth(), 15, "Larger muzzle missed a stationary mark");
            close(FlowerTurretManager.banked(world, SINGLE), 1, "Single flower did not bank exactly one shot");
            close(spitGraze.getHealth(), 15, "Empowered flower seed graze");
            close(pointBlank.getHealth(), 15, "Seed spawned inside its target missed");
            WandLoadouts.cast(support, 2);
            require(!NatureTricks.swinging(support) && ShardContent.waiting(support), "Vine release spent a shard");
            burst(server, 48, true);
            burst(server, 60, false);
        }
        if (t == 61) {
            close(shoulderTarget.getHealth(), 15, "First empowered shoulder shot");
            close(FlowerTurretManager.shoulderHealth(carried), 1, "Shoulder shot bank");
            FlowerTurretManager.bankShot(world, shoulder.getUuid(), carried, 100);
            close(FlowerTurretManager.shoulderHealth(carried), 16, "Doubled shoulder storage cap");
            WandLoadouts.cast(carried, 3);
            require(!shoulder.isRemoved() && FlowerTurretManager.shoulderHealth(carried) == 16,
                    "Full-health wearer lost stored healing");
            wearer.setHealth(1);
            WandLoadouts.cast(carried, 3);
            close(wearer.getHealth(), 17, "Amount collected by ally");
            require(shoulder.isRemoved() && FlowerTurretManager.shoulderHead(carried) == null, "Drink left an active head");
        }
        if (t >= 65 && !harvested) {
            var sites = FlowerTurretManager.positions(world, planted.getUuid());
            require(sites.size() == 1, "Pod did not produce exactly one flower");
            var at = sites.getFirst();
            var main = FlowerTurretManager.headAt(world, at);
            var twin = FlowerTurretManager.twinAt(world, at);
            require(main != null && twin != null && ShardContent.powered(main) && ShardContent.powered(twin),
                    "A powered bud lost its cast while rooting or growing");
            close(main.scale(), SentryBloomEntity.MAIN_SCALE * ShardRules.VISUAL_SCALE, "Main head scale");
            close(twin.scale(), SentryBloomEntity.BRANCH_SCALE * ShardRules.VISUAL_SCALE, "Branch scale");
            float bank = FlowerTurretManager.banked(world, at);
            if (bank < 2) {
                require(t < 115, "Missing twin shots, shots=" + main.shots() + "/" + twin.shots() + ", bank=" + bank);
                return;
            }
            require(main.shots() == 1 && twin.shots() == 1, "Twins did not alternate");
            close(plantTarget.getHealth(), 10, "Delayed flower shots multiplied twice");
            close(bank, 2, "Twins did not share a bank");
            FlowerTurretManager.bankShot(world, main.getUuid(), planted, 100);
            close(FlowerTurretManager.banked(world, at), 16, "Doubled planted storage cap");
            planted.setPosition(at.getX() + .5, at.getY(), at.getZ() - 1.5);
            planted.setHealth(1);
            require(FlowerTurretManager.collectAt(world, planted, at), "Failed to collect the full bank");
            close(planted.getHealth(), 17, "Amount collected from planted flower");
            require(main.isRemoved() && twin.isRemoved(), "Collecting left a live twin");
            harvested = true;
        }
        if (harvested) {
            Files.writeString(Path.of("NATURE_SHARDS_PASSED.txt"),
                    "Seed and Thornbite PvP, seed grazes and close shots, cover, healing, pod flight, twin shots, ally shoulder, shared banks, "
                    + "Close Overripe, rejection, 15/30 cap and 4/5 radius, stale flowers, party and utility casts passed.");
            server.stop(false);
        }
    }

    private void startSeedChecks(MinecraftServer server) throws Exception {
        var world = server.getOverworld();
        // Both hand shots pass .05 blocks beside the body before vanilla adds any tolerance.
        var wide = caster(server, "Wide", -18, ATTACKS);
        var plain = caster(server, "Plain", -6, ATTACKS);
        grazeFriend = player(server, "SeedFriend", -18, 1);
        party(server, wide, grazeFriend);
        graze = player(server, "Graze", -17.65, 2.2);
        plainGraze = player(server, "PlainGraze", -5.65, 2.2);
        arm(wide);
        WandLoadouts.cast(wide, 0);
        WandLoadouts.cast(plain, 0);

        // The center ray slips beside the wall, but the enlarged contact overlaps its far corner.
        var blocked = caster(server, "Corner", 6, ATTACKS);
        blocked.setPosition(6.96, 100, .5);
        behindWall = player(server, "CornerTarget", 6.82, 2.82);
        for (int y = 100; y <= 102; y++) world.setBlockState(new BlockPos(7, y, 2), Blocks.STONE.getDefaultState());
        arm(blocked);
        WandLoadouts.cast(blocked, 0);

        // A real single stem at the distance where the old seed entered vanilla's growing margin.
        var gardener = caster(server, "Gardener", 18, ATTACKS);
        stemTarget = player(server, "StemTarget", 18, 15.97);
        FlowerTurretManager.mark(gardener, stemTarget);
        require(FlowerTurretManager.plant(world, gardener, SINGLE, true), "Could not plant the single stem");

        // Isolate the narrower flower graze and a muzzle starting inside a target.
        spitGraze = player(server, "SpitGraze", 30.325, 13);
        pointBlank = player(server, "PointBlank", 42, 12);
        for (var target : List.of(spitGraze, pointBlank)) {
            var origin = target == pointBlank ? target.getBoundingBox().getCenter() : new Vec3d(30.5, 100.9, 12.5);
            var shot = new SeedProjectileEntity(world, gardener, origin, new Vec3d(0, 0, FlowerTurretManager.SEED_SPEED), target);
            ShardContent.power(shot, true);
            require(world.spawnEntity(shot), "Flower shot setup");
        }
    }

    private static void burst(MinecraftServer server, int lane, boolean boost) throws Exception {
        var world = server.getOverworld();
        // Both close interactions must yield to Overripe, even when a bank is empty or the input is held.
        int slot = boost ? 1 : 0;
        var loadout = new java.util.ArrayList<>(ATTACKS);
        java.util.Collections.swap(loadout, slot, loadout.indexOf("overripe"));
        var caster = caster(server, "Burst" + lane, lane, loadout);
        caster.setHealth(7);
        caster.setPitch(32);
        var friend = player(server, "Friend" + lane, lane - 2, 2);
        party(server, caster, friend);
        var at = new BlockPos(lane, 100, 2);
        require(FlowerTurretManager.plant(world, caster, at, true), "Burst plant setup");
        var head = FlowerTurretManager.headAt(world, at);
        if (boost) arm(caster);
        WandLoadouts.cast(caster, slot);
        require(ShardContent.waiting(caster) == boost && head != null && !head.isRemoved(),
                "Empty bank spent a shard or broke the flower");
        FlowerTurretManager.bank(world, at, caster, 100);
        WandLoadouts.cast(caster, slot, false);
        require(ShardContent.waiting(caster) == boost && !head.isRemoved(), "Held input spent the bank or shard");
        close(FlowerTurretManager.banked(world, at), 16, "Overripe bank setup");
        var close = target(world, lane + 3.5, 2.5);
        var ring = target(world, lane + 5.3, 2.5);
        var far = target(world, lane + 6.3, 2.5);
        var covered = target(world, lane + .5, 6.5);
        for (int y = 100; y <= 102; y++) world.setBlockState(new BlockPos(lane, y, 4), Blocks.STONE.getDefaultState());
        WandLoadouts.cast(caster, slot);
        close(caster.getHealth(), 7, "Burst collected the bank");
        require(!ShardContent.waiting(caster) && FlowerTurretManager.headAt(world, at) == null, "Burst did not commit");
        close(close.getHealth(), boost ? 30 : 45, "Burst damage cap");
        close(ring.getHealth(), boost ? 30 : 60, "Burst edge");
        close(far.getHealth(), 60, "Burst beyond its radius");
        close(covered.getHealth(), 60, "Burst through cover");
        close(friend.getHealth(), 20, "Burst hit a party member");
        require(FlowerTurretManager.plant(world, caster, at), "Stale plant setup failed");
        FlowerTurretManager.bank(world, at, caster, 10);
        FlowerTurretManager.headAt(world, at).discard();
        require(!FlowerTurretManager.collectAt(world, caster, at), "Collected a discarded flower before cleanup");
        close(caster.getHealth(), 7, "Healing from a destroyed flower");
    }

    private static void party(MinecraftServer server, ServerPlayerEntity a, ServerPlayerEntity b) throws java.io.IOException {
        var manager = PartyManager.get(server);
        manager.create(a);
        manager.invite(a, b);
        manager.accept(b, null);
        require(manager.allied(a.getUuid(), b.getUuid()), "Party setup failed");
    }

    private static CowEntity target(ServerWorld world, double x, double z) {
        var cow = EntityType.COW.create(world, SpawnReason.COMMAND);
        require(cow != null, "Cow missing");
        cow.setPosition(x, 100, z);
        cow.setNoGravity(true);
        cow.setAiDisabled(true);
        cow.getAttributeInstance(EntityAttributes.MAX_HEALTH).setBaseValue(60);
        cow.setHealth(60);
        require(world.spawnEntity(cow), "Could not spawn burst target");
        return cow;
    }

    private static void expectCast(ServerWorld world, ServerPlayerEntity owner, Class<? extends Entity> type) {
        var casts = world.getEntitiesByClass(type, new Box(owner.getBlockPos()).expand(2), e -> e.age == 0);
        require(casts.size() == 1 && ShardContent.powered(casts.getFirst())
                && !ShardContent.waiting(owner) && !ShardContent.powered(owner), "Power did not bind to " + type.getSimpleName());
    }

    private static void arm(ServerPlayerEntity player) {
        require(ModItems.SHARD.use(player.getEntityWorld(), player, Hand.OFF_HAND).isAccepted()
                && player.getOffHandStack().getCount() == 1 && ShardContent.waiting(player), "Shard activation failed");
    }

    private static ServerPlayerEntity caster(MinecraftServer server, String name, int x, List<String> loadout) throws Exception {
        var caster = player(server, name, x, 0);
        caster.setAttached(EWAttachments.AFFINITY, "NATURE");
        WandProgression.grant(caster, 3);
        caster.setAttached(EWAttachments.WAND_LOADOUTS, Map.of("NATURE", loadout));
        caster.setStackInHand(Hand.MAIN_HAND, new ItemStack(ModItems.FRACTURED_WAND));
        caster.setStackInHand(Hand.OFF_HAND, new ItemStack(ModItems.SHARD, 2));
        return caster;
    }

    private static ServerPlayerEntity player(MinecraftServer server, String name, double x, double z) throws Exception {
        var factory = GuardianNaveSmokeMod.class.getDeclaredMethod("player", MinecraftServer.class, UUID.class,
                String.class, double.class, double.class, double.class);
        factory.setAccessible(true);
        var player = (ServerPlayerEntity) factory.invoke(null, server, UUID.randomUUID(), name, x + .5, 100, z + .5);
        player.setLoaded(true);
        player.onTeleportationDone();
        player.getHungerManager().setFoodLevel(10);
        player.setNoGravity(true);
        face(player, 0, 0);
        return player;
    }

    // These actors do not send client look packets to line up their initial body and head rotations.
    private static void face(ServerPlayerEntity player, float yaw, float pitch) {
        player.setYaw(yaw);
        player.setBodyYaw(yaw);
        player.setHeadYaw(yaw);
        player.setPitch(pitch);
    }

    private static void close(float actual, float expected, String label) {
        require(Math.abs(actual - expected) < .001, label + ", expected " + expected + ", got " + actual);
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
