package com.anton.elementalwands.util;

import com.anton.elementalwands.arena.GuardianNaveSmokeMod;
import com.anton.elementalwands.entity.HollowPurpleOrbEntity;
import com.anton.elementalwands.registry.ModSpellBlocks;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.block.Blocks;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.TntEntity;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.passive.PigEntity;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

/** Exercise the operator commands and real impacts in a disposable hosted world. */
public final class SpellBlockProtectionSmoke implements ModInitializer {
    private static final String ALL = "ewProtectBlocks";
    private static final BlockPos FUSE = new BlockPos(8, 100, 8);
    private static final BlockPos COALS = new BlockPos(1, 99, 2);
    private int tick;
    private ServerWorld world;
    private ServerPlayerEntity caster;
    private PigEntity blastTarget;
    private BlockPos floor;
    private boolean hit;

    @Override public void onInitialize() {
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            try { run(server, ++tick); }
            catch (Throwable failure) {
                failure.printStackTrace();
                try { Files.writeString(Path.of("SPELL_BLOCKS_FAILED.txt"), "Tick " + tick + " " + failure); }
                catch (Exception ignored) {}
                server.stop(false);
            }
        });
    }

    private void run(MinecraftServer server, int t) throws Exception {
        if (t == 12) {
            world = server.getOverworld();
            if (Boolean.getBoolean("ew.fixture.resume")) {
                check(command(ALL) == 1 && command(ALL + "FromMeteor") == 1
                        && command(ALL + "FromJuggernaut") == 0, "Lost saved settings");
                pass(server, "Global and individual rules survived restart.");
                return;
            }
            for (int x = 0; x <= 3; x++) {
                world.getChunk(x, 0);
                world.setChunkForced(x, 0, true);
            }
        }
        if (t == 30) {
            caster = GuardianNaveSmokeMod.player(server, world, UUID.randomUUID(), "BlockTester",
                    2.5, 100, 2.5, packet -> {});
            caster.setNoGravity(true);
            caster.setLoaded(true);
            caster.onTeleportationDone();
            check(!server.getCommandManager().getDispatcher().getRoot().getChild("gamerule")
                    .canUse(caster.getCommandSource().withLevel(0)), "Non-operator can edit rules");
            check(command(ALL) == 0, "Protection should be opt-in");
            checkImpacts(false);
            var primed = world.getEntitiesByClass(TntEntity.class, new Box(FUSE).expand(2), e -> true);
            check(primed.size() == 1, "Unprotected trail did not prime TNT");
            primed.getFirst().setFuse(3);
            world.setBlockState(FUSE.down(), Blocks.GLASS.getDefaultState());
            dropMeteor(100);
            command(ALL + " true");
        }
        if (t == 40) {
            check(world.getBlockState(FUSE.down()).isOf(Blocks.GLASS), "An earlier fuse bypassed protection");
            checkImpacts(true);
            world.setBlockState(COALS, Blocks.DIAMOND_BLOCK.getDefaultState());
            check(TemporaryBlockManager.placeTemporaryBlocks(world, List.of(COALS),
                    ModSpellBlocks.PYRE_COALS.getDefaultState(), 8, state -> state.isOf(Blocks.DIAMOND_BLOCK)) == 1,
                    "Could not put coals over the test block");
            check(!caster.interactionManager.tryBreakBlock(COALS) && world.getBlockState(COALS).isOf(ModSpellBlocks.PYRE_COALS),
                    "Mining protected coals removed the underlying block");
        }
        if (t == 52) {
            check(world.getBlockState(COALS).isOf(Blocks.DIAMOND_BLOCK), "The protected floor did not return");
            check(caster.interactionManager.tryBreakBlock(COALS) && world.getBlockState(COALS).isAir(),
                    "Pyre protection prevented ordinary mining after expiry");
        }
        if (blastTarget != null && blastTarget.getHealth() < 100) {
            check(blastTarget.getHealth() == 40, "Meteor damage changed to " + (100 - blastTarget.getHealth()));
            hit = true;
            blastTarget.discard();
            blastTarget = null;
        }
        if (t == 60) {
            checkMeteor(true);
            command(ALL + " false");
            command(ALL + "FromHollowPurple true");
            check(SpellBlockProtection.HOLLOW_PURPLE.enabled(world) && !SpellBlockProtection.METEOR.enabled(world)
                    && !SpellBlockProtection.JUGGERNAUT.enabled(world) && !SpellBlockProtection.POWDER_TRAIL.enabled(world),
                    "Hollow Purple protection leaked to another spell");
            command(ALL + "FromJuggernaut true");
            command(ALL + "FromPowderTrail true");
            checkImpacts(true);
            dropMeteor(120);
        }
        if (t == 90) {
            checkMeteor(false);
            command(ALL + "FromMeteor true");
            dropMeteor(140);
        }
        if (t == 120) {
            checkMeteor(true);
            command(ALL + "FromJuggernaut false");
            command(ALL + " true");
            pass(server, "Operator rules, default and protected spell impacts, live changes and primed TNT passed.");
        }
    }

    private int command(String args) throws Exception {
        var server = world.getServer();
        return server.getCommandManager().getDispatcher().execute("gamerule " + args,
                server.getCommandSource().withLevel(2).withSilent());
    }

    private PigEntity target(Vec3d feet) {
        var pig = new PigEntity(EntityType.PIG, world);
        pig.setPosition(feet);
        pig.setAiDisabled(true);
        pig.setNoGravity(true);
        pig.getAttributeInstance(EntityAttributes.MAX_HEALTH).setBaseValue(100);
        pig.setHealth(100);
        check(world.spawnEntity(pig), "Missing target");
        return pig;
    }

    private void checkImpacts(boolean protect) {
        BlockPos wall = new BlockPos(11, 120, 8);
        world.setBlockState(wall, Blocks.STONE.getDefaultState());
        var victim = target(wall.east(8).toCenterPos());
        var orb = new HollowPurpleOrbEntity(world, caster, wall.west(8).toCenterPos(), new Vec3d(1, 0, 0));
        for (int i = 0; i < 18; i++) {
            victim.timeUntilRegen = 0;
            orb.tick();
        }
        check(orb.getX() > victim.getX() && victim.getHealth() == 40, "Orb failed to pass through and hit once");
        check(world.getBlockState(wall).isOf(Blocks.STONE) == protect, "Wrong Hollow Purple terrain result");
        victim.discard();

        BlockPos dirt = wall.up(10);
        world.setBlockState(dirt, Blocks.DIRT.getDefaultState());
        int broken = StoneChargeManager.breakCone(caster, dirt.west().toCenterPos(), new Vec3d(1, 0, 0), 1, dirt.getY());
        check(broken == (protect ? 0 : 1) && world.getBlockState(dirt).isOf(Blocks.DIRT) == protect,
                "Wrong Juggernaut terrain result");

        world.setBlockState(FUSE, Blocks.TNT.getDefaultState());
        Vec3d feet = Vec3d.ofBottomCenter(FUSE.up());
        var pursuer = target(feet);
        var trail = new PowderTrail(caster, PowderTrail.floor(caster, feet), false);
        trail.ignite();
        trail.tick();
        check(pursuer.getHealth() == 94, "Powder Trail lost damage");
        check(world.getBlockState(FUSE).isOf(Blocks.TNT) == protect, "Wrong Powder Trail priming result");
        pursuer.discard();
    }

    private void dropMeteor(int y) {
        hit = false;
        floor = new BlockPos(40, y, 8);
        for (var pos : BlockPos.iterate(floor.add(-4, 0, -4), floor.add(4, 0, 4)))
            world.setBlockState(pos, Blocks.GLASS.getDefaultState());
        Vec3d impact = Vec3d.ofBottomCenter(floor.up());
        blastTarget = target(impact.add(1, 0, 0));
        MeteorManager.spawnMeteor(world, caster, impact, 8, 5);
    }

    private void checkMeteor(boolean protect) {
        check(hit, "Meteor missed");
        check(world.getBlockState(floor).isOf(Blocks.GLASS) == protect, "Wrong Meteor terrain result");
    }

    private static void pass(MinecraftServer server, String message) throws Exception {
        Files.writeString(Path.of("SPELL_BLOCKS_PASSED.txt"), message);
        server.stop(false);
    }

    private static void check(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }
}
