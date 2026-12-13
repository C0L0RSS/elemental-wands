package com.anton.elementalwands.arena;

import com.anton.elementalwands.data.EWAttachments;
import com.anton.elementalwands.entity.FracturedGuardianEntity;
import com.anton.elementalwands.item.AbstractWandItem;
import com.anton.elementalwands.registry.ModEntities;
import com.anton.elementalwands.registry.ModItems;
import com.anton.elementalwands.util.*;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.block.Blocks;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.item.ItemStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Real loadout inputs against stationary, unarmored players. Keep vanilla hurt timers running. */
public final class SpellComboServerSmoke implements ModInitializer {
    private int tick = -60;
    private final List<Lane> lanes = new ArrayList<>();
    private Lane quick, stale, protectedHit, heavy, dash, jump, updraft, daggers, well, echo, boss;
    private FracturedGuardianEntity guardian;
    private float guardianHealth;

    private final class Lane {
        final ServerPlayerEntity caster, target;
        final Vec3d origin, destination;

        Lane(MinecraftServer server, String affinity, int range) throws Exception {
            int i = lanes.size();
            origin = new Vec3d(10 * i - 44.5, 100, .5);
            destination = origin.add(0, 0, range);
            caster = GuardianNaveSmokeMod.player(server, UUID.randomUUID(), "Caster" + i, origin.x, 100, origin.z);
            target = GuardianNaveSmokeMod.player(server, UUID.randomUUID(), "Target" + i, origin.x, 100, destination.z);
            for (var player : List.of(caster, target)) {
                player.setLoaded(true);
                player.onTeleportationDone();
                player.setNoGravity(true);
                player.getHungerManager().setFoodLevel(10);
                player.getAttributeInstance(EntityAttributes.MAX_HEALTH).setBaseValue(200);
                player.setHealth(200);
            }
            caster.setAttached(EWAttachments.AFFINITY, affinity);
            caster.setStackInHand(Hand.MAIN_HAND, new ItemStack(ModItems.FRACTURED_WAND));
            WandProgression.grant(caster, 3);
            lanes.add(this);
        }

        void step() {
            caster.playerTick();
            target.playerTick();
            caster.setVelocity(Vec3d.ZERO);
            target.setVelocity(Vec3d.ZERO);
            caster.setPosition(origin);
            target.setPosition(destination);
        }

        void cast(String id, float pitch) {
            caster.setYaw(0);
            caster.setHeadYaw(0);
            caster.setPitch(pitch);
            int slot = WandLoadouts.get(caster).indexOf(id);
            require(slot >= 0, "Missing spell " + id);
            WandLoadouts.cast(caster, slot);
        }

        float damage() { return 200 - target.getHealth(); }
        int charge() { return AbstractWandItem.getUltimateCharge(caster.getMainHandStack()); }
        void check(String name, float damage, int charge) {
            require(Math.abs(damage() - damage) < .01 && charge() == charge,
                    name + " dealt " + damage() + " and earned " + charge() + " charge");
        }
    }

    @Override public void onInitialize() {
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            try {
                run(server, ++tick);
            } catch (Throwable error) {
                error.printStackTrace();
                try { Files.writeString(Path.of("COMBO_FAILED.txt"), "Tick " + tick + " " + error); }
                catch (Exception ignored) {}
                server.stop(false);
            }
        });
    }

    private void run(MinecraftServer server, int t) throws Exception {
        var world = server.getOverworld();
        if (t == -50) {
            for (int x = -3; x <= 3; x++) for (int z = -1; z <= 1; z++) {
                world.getChunk(x, z);
                world.setChunkForced(x, z, true);
            }
            for (int x = -47; x <= 60; x++) for (int z = -2; z <= 22; z++)
                world.setBlockState(new BlockPos(x, 99, z), Blocks.STONE.getDefaultState());
        }
        if (t == -39) {
            quick = new Lane(server, "STONE", 6);
            stale = new Lane(server, "STONE", 6);
            protectedHit = new Lane(server, "STONE", 6);
            heavy = new Lane(server, "STONE", 6);
            dash = new Lane(server, "WIND", 10);
            jump = new Lane(server, "WIND", 10);
            updraft = new Lane(server, "WIND", 10);
            daggers = new Lane(server, "WIND", 10);
            well = new Lane(server, "SPACE", 12);
            echo = new Lane(server, "SPACE", 12);
            boss = new Lane(server, "STONE", 22);
        }
        lanes.forEach(Lane::step);
        if (t == -30) echo.cast("astral_double", 0);
        if (t < 0) return;
        if (t == 0) {
            guardian = new FracturedGuardianEntity(ModEntities.FRACTURED_GUARDIAN, world);
            guardian.stopReview();
            guardian.setAiDisabled(true);
            guardian.setNoGravity(true);
            guardian.setPosition(boss.origin.add(0, 0, 6));
            world.spawnEntity(guardian);
            guardianHealth = guardian.getHealth();
            for (var lane : List.of(quick, stale, protectedHit, boss)) lane.cast("faultline", 0);
            dash.cast("waylay_dash", 0);
            jump.caster.jump();
            updraft.cast("updraft", 0);
            well.cast("gravity_well", 0);
            echo.cast("singularity_bolt", 0);
        }
        if (t == 3) protectedHit.target.damage(world, world.getDamageSources().generic(), 9);
        if (t == 6) {
            require(FaultlineManager.cracked(quick.caster, quick.target)
                    && !FaultlineManager.cracked(stale.caster, quick.target), "Crack missing or shared");
            require(!protectedHit.target.damage(world, world.getDamageSources().generic(), 8), "Lost vanilla protection");
            protectedHit.target.damage(world, world.getDamageSources().generic(), 11);
            protectedHit.check("9 ordinary + 4 Faultline + 2 excess", 15, 5);
            require(!UpdraftManager.hasTailwind(jump.caster), "Jump granted full power");
            quick.cast("gathered_mass", 0);
            require(FaultlineManager.cracked(boss.caster, guardian), "Guardian did not take a crack");
            require(!((StoneMotionAccess) guardian).elementalwands$stoneInterrupted(), "Interrupted boss");
            boss.cast("gathered_mass", 0);
        }
        if (t == 15) {
            quick.check("Quick crack", 13, 10);
            require(!FaultlineManager.cracked(quick.caster, quick.target), "Crack survived a hit");
            require(Math.abs(guardianHealth - guardian.getHealth() - 13) < .01 && boss.charge() == 10,
                    "Guardian combo dealt " + (guardianHealth - guardian.getHealth()));
            require(guardian.getEntityPos().squaredDistanceTo(boss.origin.add(0, 0, 6)) < .001, "Displaced boss");
            guardian.discard();
        }
        if (t == 24) {
            echo.check("12-block bolt and echo", 11.9f, 8);
            for (int y = 0; y < 4; y++)
                world.setBlockState(BlockPos.ofFloored(echo.origin.add(0, y, 9)), Blocks.STONE.getDefaultState());
            echo.cast("singularity_bolt", 0);
        }
        if (t == 36) quick.cast("gathered_mass", 0);
        if (t == 66) stale.cast("gathered_mass", 0);
        if (t <= 36 && t % 12 == 0) heavy.cast("gathered_mass", 75);
        if (t == 42) heavy.cast("gathered_mass", 3);
        if (t == 0 || t == 20) daggers.cast("sky_shear", 0);
        if (t == 6 || t == 12) daggers.cast("gale_daggers", 0);
        if (t == 20) well.cast("singularity_bolt", 0);
        if (t == 26) well.cast("gravity_well", 0);
        if (t == 39) {
            for (var lane : List.of(dash, updraft, jump)) lane.cast("sky_shear", 0);
        }
        if (t == 40) require(!UpdraftManager.hasTailwind(dash.caster)
                && !UpdraftManager.hasTailwind(updraft.caster), "Movement bonus outlasted 40 ticks");
        if (t == 80) {
            quick.check("Second throw", 18, 15);
            stale.check("Expired crack", 9, 10);
            heavy.check("Full mass", 32, 15);
            require(List.of(5, 7, 9, 12, 15).equals(List.of(0, 25, 50, 75, 100).stream()
                    .map(StoneClusterRules::charge).toList()), "Wrong mass charge tiers");
            require(StoneTechniqueRules.damage(0) == 4 && StoneTechniqueRules.damage(1) == 16, "Juggernaut endpoints");
            dash.check("Dash fan in flight", 7, 5);
            updraft.check("Updraft fan in flight", 7, 5);
            require(jump.damage() > 5 && jump.damage() < 6, "Normal fan lost falloff");
            daggers.check("Two fans and three daggers", 2 * jump.damage() + 15, 25);
            well.check("Bolt and early collapse", 15, 10);
            require(WandProgression.flux(well.caster) == 15, "Collapse Flux");
            echo.check("Covered second pair", 11.9f, 8);
            Files.writeString(Path.of("COMBO_PASSED.txt"), "Crack ownership, consumption, expiry, vanilla protection, "
                    + "Guardian damage without displacement, mass charge, Juggernaut, cast-time Wind bonus, "
                    + "dagger follow-up, early collapse, 12-block echo and cover passed.\n");
            server.stop(false);
        }
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
