package com.anton.elementalwands.arena;

import com.anton.elementalwands.data.EWAttachments;
import com.anton.elementalwands.entity.FracturedGuardianEntity;
import com.anton.elementalwands.item.AbstractWandItem;
import com.anton.elementalwands.registry.ModEntities;
import com.anton.elementalwands.registry.ModItems;
import com.anton.elementalwands.registry.ModSpellBlocks;
import com.anton.elementalwands.util.TemporaryBlockManager;
import com.anton.elementalwands.util.WandCooldowns;
import com.anton.elementalwands.util.WandLoadouts;
import com.anton.elementalwands.util.WandProgression;
import com.anton.elementalwands.util.WindTricks;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.block.Blocks;
import net.minecraft.block.FarmlandBlock;
import net.minecraft.block.ShapeContext;
import net.minecraft.state.property.Properties;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.item.ItemStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

/** Cast through four non-default slots. Use the actual damage paths and move the caster between hits. */
public final class WindTricksSmoke implements ModInitializer {
    private static final BlockPos CLOUD = new BlockPos(41, 165, 0);
    private final List<ServerPlayerEntity> players = new ArrayList<>();
    private ServerPlayerEntity guard, close, ally, covered, second, ram, victim, bank, both, behind, redirect, side, blocked, air, fighter;
    private FracturedGuardianEntity guardian;
    private float health;
    private Vec3d bossAt;
    private int tick = -45;

    @Override public void onInitialize() {
        PlayerBlockBreakEvents.BEFORE.register((world, player, pos, state, entity) -> !pos.equals(CLOUD.south().east().down(5)));
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            try { run(server, ++tick); }
            catch (Throwable e) {
                e.printStackTrace();
                try { Files.writeString(Path.of("WIND_TRICKS_FAILED.txt"), "Tick " + tick + " " + e); }
                catch (Exception ignored) {}
                server.stop(false);
            }
        });
    }

    private ServerPlayerEntity actor(MinecraftServer server, double x, double z, boolean caster) throws Exception {
        var p = GuardianNaveSmokeMod.player(server, UUID.randomUUID(), "WindTest" + players.size(), x + .5, 160, z + .5);
        players.add(p);
        p.setLoaded(true);
        p.onTeleportationDone();
        p.setNoGravity(true);
        p.setYaw(0);
        p.setHeadYaw(0);
        p.setBodyYaw(0);
        p.setPitch(0);
        p.getHungerManager().setFoodLevel(10);
        p.getAttributeInstance(EntityAttributes.MAX_HEALTH).setBaseValue(100);
        p.setHealth(100);
        if (caster) {
            p.setAttached(EWAttachments.AFFINITY, "WIND");
            p.setStackInHand(Hand.MAIN_HAND, new ItemStack(ModItems.FRACTURED_WAND));
            WandProgression.grant(p, 3);
            p.setAttached(EWAttachments.WAND_LOADOUTS, Map.of("WIND", List.of("sky_shear", WindTricks.CLOUD,
                    WindTricks.BOOMERANG, WindTricks.ORBIT, "waylay_dash")));
        }
        return p;
    }

    private void run(MinecraftServer server, int t) throws Exception {
        var w = server.getOverworld();
        if (t == -25) {
            for (int x = -2; x <= 3; x++) for (int z = -1; z <= 1; z++) {
                w.getChunk(x, z);
                w.setChunkForced(x, z, true);
            }
            for (var pos : BlockPos.iterate(-22, 159, -4, 45, 159, 19)) w.setBlockState(pos, Blocks.STONE.getDefaultState());
            for (int y = 160; y <= 162; y++) {
                w.setBlockState(new BlockPos(-19, y, 0), Blocks.STONE.getDefaultState());
                w.setBlockState(new BlockPos(0, y, 12), Blocks.STONE.getDefaultState());
            }
        }
        if (t == -12) {
            guard = actor(server, -20, 0, true);
            close = actor(server, -20, 1.45, false);
            covered = actor(server, -18.19, 0, false);
            ally = actor(server, -21, 0, false);
            second = actor(server, -20, -4, false);
            var team = server.getScoreboard().addTeam("Breezy");
            server.getScoreboard().addScoreHolderToTeam(guard.getNameForScoreboard(), team);
            server.getScoreboard().addScoreHolderToTeam(ally.getNameForScoreboard(), team);
            ram = actor(server, -10, 0, true);
            victim = actor(server, -10, 4, false);
            bank = actor(server, 0, 0, true);
            both = actor(server, 0, 7, false);
            behind = actor(server, 0, 14, false);
            redirect = actor(server, 10, 0, true);
            side = actor(server, 13, 8, false);
            blocked = actor(server, 22, 0, true);
            fighter = actor(server, 31, 0, true);
            air = actor(server, 41, 0, true);
        }
        for (var p : players) { p.playerTick(); p.setVelocity(Vec3d.ZERO); }
        if (t == 0) {
            guardian = new FracturedGuardianEntity(ModEntities.FRACTURED_GUARDIAN, w);
            guardian.stopReview();
            guardian.setAiDisabled(true);
            guardian.setNoGravity(true);
            bossAt = fighter.getEntityPos().add(0, 0, 2.8);
            guardian.setPosition(bossAt);
            w.spawnEntity(guardian);
            health = guardian.getHealth();
            WandLoadouts.cast(guard, 3, false);
            require(!WandCooldowns.state(guard).contains(WandCooldowns.cooldownKey(WindTricks.ORBIT)), "Held input started Orbit");
            for (var p : List.of(guard, ram, fighter)) WandLoadouts.cast(p, 3);
            for (var p : List.of(bank, redirect, blocked)) WandLoadouts.cast(p, 2);
            air.setOnGround(true);
            WandLoadouts.cast(air, 1);
            require(!WandCooldowns.state(air).contains(WandCooldowns.cooldownKey(WindTricks.CLOUD)), "Grounded Cloud spent recovery");
            air.setPosition(41.5, 166.3, .5);
            air.setOnGround(false);
            w.setBlockState(CLOUD.south(), Blocks.STONE.getDefaultState());
            for (var pos : List.of(CLOUD.south().east(), CLOUD.north().east(), CLOUD.north().west()))
                w.setBlockState(pos.down(6), Blocks.STONE.getDefaultState());
            w.setBlockState(CLOUD.north().east().down(5), Blocks.CANDLE.getDefaultState().with(Properties.LIT, true));
            w.setBlockState(CLOUD.north().west().down(5), Blocks.CAMPFIRE.getDefaultState());
            w.setBlockState(CLOUD.south().east().down(5), Blocks.CAMPFIRE.getDefaultState());
            w.setBlockState(CLOUD.down(6), Blocks.SOUL_SOIL.getDefaultState());
            w.setBlockState(CLOUD.down(5), Blocks.SOUL_FIRE.getDefaultState());
            for (BlockPos farm : List.of(CLOUD.west().down(6), CLOUD.east().down(6))) {
                w.setBlockState(farm, Blocks.FARMLAND.getDefaultState());
                w.setBlockState(farm.up(), Blocks.WHEAT.getDefaultState());
            }
            w.setBlockState(CLOUD.east().down(3), Blocks.STONE.getDefaultState());
            WandLoadouts.cast(air, 1);
            var platform = w.getBlockState(CLOUD);
            require(platform.isOf(ModSpellBlocks.CLOUD_NINE) && TemporaryBlockManager.isTracked(w, CLOUD)
                    && !platform.getCollisionShape(w, CLOUD, ShapeContext.of(air)).isEmpty(), "Missing platform");
            require(w.getBlockState(CLOUD.south()).isOf(Blocks.STONE), "Cloud replaced terrain");
            require(w.getBlockState(CLOUD.north()).isOf(ModSpellBlocks.CLOUD_NINE), "Missing cloud edge");
            w.setBlockState(CLOUD.north(), Blocks.GOLD_BLOCK.getDefaultState());
        }
        if (t == 3) {
            require(close.getHealth() == 96 && ally.getHealth() == 100 && covered.getHealth() == 100,
                    "Guard hit or protection error " + close.getHealth() + "/" + ally.getHealth() + "/" + covered.getHealth());
            require(guardian.getHealth() < health && guardian.getEntityPos().squaredDistanceTo(bossAt) < .001,
                    "Orbit did not damage the stationary Guardian without moving it");
            second.setPosition(-19.5, 160, -.95);
        }
        if (t == 7) {
            require(close.getHealth() == 96 && second.getHealth() == 96, "Did not spend on distinct opponents");
            WandLoadouts.cast(ram, 4);
            ram.setPosition(-9.5, 160, 3.1); // Accepted dash displacement from the client.
        }
        if (t == 11) {
            require(victim.getHealth() == 88 && AbstractWandItem.getUltimateCharge(ram.getMainHandStack()) == 9,
                    "Moving ram missed: " + victim.getHealth());
            require(w.getBlockState(CLOUD.down(5)).isAir(), "Drizzle did not put out exposed fire");
            require(!w.getBlockState(CLOUD.north().east().down(5)).get(Properties.LIT)
                            && !w.getBlockState(CLOUD.north().west().down(5)).get(Properties.LIT),
                    "Drizzle did not put out an exposed candle and campfire");
            require(w.getBlockState(CLOUD.south().east().down(5)).get(Properties.LIT), "Drizzle ignored a block veto");
            require(w.getBlockState(CLOUD.west().down(6)).get(FarmlandBlock.MOISTURE) == 7
                    && w.getBlockState(CLOUD.east().down(6)).get(FarmlandBlock.MOISTURE) == 0, "Rain or roof check failed");
            require(side.getHealth() == 100, "Off-axis target hit on outward leg");
            redirect.setPosition(16.5, 160, .5);
            w.setBlockState(new BlockPos(22, 161, 8), Blocks.STONE.getDefaultState());
        }
        if (t == 35) {
            require(both.getHealth() == 88 && behind.getHealth() == 100, "Boomerang legs/cover " + both.getHealth());
            require(side.getHealth() == 94, "Boomerang did not steer toward its moving owner: " + side.getHealth());
            require(duration(bank) == 100 && duration(redirect) == 100 && duration(blocked) == 200, "Catch recovery mismatch");
            require(WandProgression.flux(bank) == 12, "Boomerang credit mismatch");
        }
        if (t == 102) {
            require(w.getBlockState(CLOUD).isAir() && !TemporaryBlockManager.isTracked(w, CLOUD)
                    && w.getBlockState(CLOUD.north()).isOf(Blocks.GOLD_BLOCK), "Expiry overwrote a later edit");
            Files.writeString(Path.of("WIND_TRICKS_PASSED.txt"), "Orbit protection, distinct hits, Waylay ram, stationary Guardian, "
                    + "Boomerang legs, return steering, cover, catch, Flux, Cloud Nine collision, rain, cover and expiry passed.\n");
            server.stop(false);
        }
    }

    private static int duration(ServerPlayerEntity p) {
        return WandCooldowns.spellDuration(WandCooldowns.state(p), WindTricks.BOOMERANG, WindTricks.BOOMERANG_COOLDOWN / 2);
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
