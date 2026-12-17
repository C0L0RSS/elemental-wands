package com.anton.elementalwands.util;

import com.anton.elementalwands.arena.GuardianNaveSmokeMod;
import com.anton.elementalwands.data.EWAttachments;
import com.anton.elementalwands.entity.FracturedGuardianEntity;
import com.anton.elementalwands.entity.SentryBloomEntity;
import com.anton.elementalwands.party.PartyManager;
import com.anton.elementalwands.registry.ModEntities;
import com.anton.elementalwands.registry.ModItems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.block.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

/** Real slot casts, a moving shoulder, a marked seed, two ways to spend the bank, and vine impulses. */
public final class NatureTricksSmoke implements ModInitializer {
    private static final BlockPos FLOWER = new BlockPos(0, 100, 2);
    private ServerPlayerEntity caster, ally, foe;
    private SentryBloomEntity head;
    private int ticks;

    @Override public void onInitialize() {
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            try { run(server, ++ticks); }
            catch (Throwable error) {
                error.printStackTrace();
                try { Files.writeString(Path.of("NATURE_TRICKS_FAILED.txt"), ticks + " " + error); }
                catch (Exception ignored) {}
                server.stop(false);
            }
        });
    }

    private void run(MinecraftServer server, int t) throws Exception {
        var world = server.getOverworld();
        if (t == 22) {
            for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) {
                world.getChunk(x, z);
                world.setChunkForced(x, z, true);
            }
            for (BlockPos pos : BlockPos.iterate(-7, 99, -7, 9, 99, 11)) world.setBlockState(pos, Blocks.STONE.getDefaultState());
            caster = player(server, "BloomCaster", .5, .5);
            ally = player(server, "Rescue", 5.5, .5);
            foe = player(server, "Marked", .5, 6.5);
            var party = PartyManager.get(server);
            party.create(caster);
            party.invite(caster, ally);
            party.accept(ally, null);
            caster.setStackInHand(Hand.MAIN_HAND, new ItemStack(ModItems.FRACTURED_WAND));
            caster.setAttached(EWAttachments.AFFINITY, "NATURE");
            WandProgression.grant(caster, 3);
            caster.setAttached(EWAttachments.WAND_LOADOUTS, Map.of("NATURE", List.of("overripe", "seed", "shoulder_bloom", "vine_swing", "tendril_bloom")));
            caster.setYaw(0);
            caster.setHeadYaw(0);
            caster.setBodyYaw(0);
            caster.setPitch(0);
        }
        if (t == 40) {
            WandLoadouts.cast(caster, 2, false);
            require(FlowerTurretManager.shoulderHead(caster) == null, "Held key planted a shoulder flower");
            WandLoadouts.cast(caster, 2);
            head = FlowerTurretManager.shoulderHead(caster);
            require(head != null && head.wearerId() == caster.getId(), "Missed shoulder");
            caster.setPosition(1.5, 100, .5);
        }
        if (t == 56) {
            require(head.pivot().distanceTo(head.shoulder(caster, 1)) < .01 && head.shots() == 0, "Unmarked shot or stale position");
            FlowerTurretManager.mark(caster, foe);
        }
        if (t == 76) {
            require(foe.getHealth() < 20 && FlowerTurretManager.shoulderHealth(caster) > 0, "Marked shot did not fill the bank");
            caster.setHealth(10);
            WandLoadouts.cast(caster, 2);
            require(caster.getHealth() > 10 && head.isRemoved(), "Drink failed");
            caster.setPosition(.5, 100, .5);
        }
        if (t == 84) {
            WandLoadouts.cast(caster, 2);
            require(FlowerTurretManager.shoulderHead(caster) == null, "Early drink reset recovery");
            caster.removeAttached(EWAttachments.WAND_COOLDOWNS);
            ally.setPosition(.5, 100, 3.5);
            foe.setPosition(1.5, 100, 2.5);
            WandLoadouts.cast(caster, 2);
            head = FlowerTurretManager.shoulderHead(caster);
            require(head != null && head.wearerId() == ally.getId(), "Party aim missed");
            FlowerTurretManager.bankShot(world, head.getUuid(), caster, 20);
            ally.setHealth(10);
        }
        if (t == 92) {
            WandLoadouts.cast(caster, 2);
            require(ally.getHealth() == 14 && head.isRemoved(), "Drink did not heal the wearer");
            require(FlowerTurretManager.plant(world, caster, FLOWER), "Plant failed");
            FlowerTurretManager.bank(world, FLOWER, caster, 10);
            caster.setPitch(32);
        }
        if (t == 100) {
            float health = foe.getHealth();
            WandLoadouts.cast(caster, 0);
            require(FlowerTurretManager.headAt(world, FLOWER) == null && world.getBlockState(FLOWER).isAir()
                    && foe.getHealth() < health && ally.getHealth() == 14, "Close Overripe bypass or friendly fire");
            caster.setPitch(0);
            caster.removeAttached(EWAttachments.WAND_COOLDOWNS);
            for (int i = 0; i < 3; i++) require(FlowerTurretManager.plant(world, caster, FLOWER.east(4 + i)), "Cap setup");
            WandLoadouts.cast(caster, 2);
            head = FlowerTurretManager.shoulderHead(caster);
            require(head != null && FlowerTurretManager.count(world, caster.getUuid()) == 3
                    && FlowerTurretManager.headAt(world, FLOWER.east(4)) == null, "Shared flower limit failed");
            FlowerTurretManager.bankShot(world, head.getUuid(), caster, 20);
        }
        if (t == 108) {
            float health = foe.getHealth();
            WandLoadouts.cast(caster, 0);
            require(head.isRemoved() && foe.getHealth() < health && ally.getHealth() == 14, "Shoulder Overripe failed");
            caster.removeAttached(EWAttachments.WAND_COOLDOWNS);
            UUID spent = head.getUuid();
            WandLoadouts.cast(caster, 2);
            head = FlowerTurretManager.shoulderHead(caster);
            FlowerTurretManager.bankShot(world, spent, caster, 20);
            require(head != null && FlowerTurretManager.shoulderHealth(caster) == 0, "Old shot paid a new flower");
            FullBloomManager.cast(world, caster);
        }
        if (t == 124) {
            var heads = world.getEntitiesByClass(SentryBloomEntity.class, ally.getBoundingBox().expand(1.5),
                    e -> e.wearerId() == ally.getId());
            require(heads.size() == 2, "Full Bloom failed to grow the second shoulder");
            var guardian = new FracturedGuardianEntity(ModEntities.FRACTURED_GUARDIAN, world);
            BossSummons.hit(guardian, box -> box.intersects(Box.of(head.pivot(), .1, .1, .1)));
            require(heads.stream().noneMatch(SentryBloomEntity::isRemoved) && FullBloomManager.blooming(caster), "Boss broke a shoulder");
            guardian.discard();
            caster.setSneaking(true);
            WandLoadouts.cast(caster, 2);
            caster.setSneaking(false);
            require(heads.stream().allMatch(SentryBloomEntity::isRemoved), "Manual dismissal left a shoulder head");
            ally.setPosition(.5, 100, 8.5);
            // Aim at chest height. A level ray from standing eye height passes above a crouched player.
            caster.setYaw(0);
            caster.setHeadYaw(0);
            caster.setBodyYaw(0);
            caster.setPitch(5);
            caster.removeAttached(EWAttachments.WAND_COOLDOWNS);
            WandLoadouts.cast(caster, 3);
            require(!NatureTricks.swinging(caster), "Rescued an unwilling player");
            ally.setSneaking(true);
            ally.setPose(net.minecraft.entity.EntityPose.CROUCHING);
            WandLoadouts.cast(caster, 3);
            require(ally.getAttachedOrElse(EWAttachments.SPRINGBLOOM_FLIGHT, false)
                    && !caster.getAttachedOrElse(EWAttachments.SPRINGBLOOM_FLIGHT, false), "Rescue leaves on wrong player");
            require(NatureTricks.swinging(caster) && ally.getVelocity().z < -.5, "No rescue impulse"
                    + " active=" + NatureTricks.swinging(caster) + " v=" + ally.getVelocity() + " sneaking=" + ally.isSneaking()
                    + " ray=" + caster.getEyePos() + " dir=" + caster.getRotationVec(1) + " target=" + ally.getBoundingBox()
                    + " ready=" + TrickCombat.ready(caster, NatureTricks.VINE) + " valid=" + NatureTricks.validWearer(caster, ally, world)
                    + " cd=" + WandCooldowns.state(caster));
        }
        if (t == 132) {
            WandLoadouts.cast(caster, 3);
            require(!NatureTricks.swinging(caster), "No rescue release");
            ally.setPosition(5.5, 100, 8.5);
            caster.removeAttached(EWAttachments.WAND_COOLDOWNS);
            caster.setPitch(-45);
            world.setBlockState(new BlockPos(0, 109, 8), Blocks.STONE.getDefaultState());
            WandLoadouts.cast(caster, 3);
            require(NatureTricks.swinging(caster) && caster.getVelocity().y > 0 && caster.getVelocity().z > 0, "No block impulse");
            var arc = NatureTricks.swingVelocity(new Vec3d(0, -5, 0), new Vec3d(1, -1, 0), Vec3d.ZERO, 5, 0);
            require(arc.y > 0 && arc.x > .5, "Taut vine lost tangential momentum");
        }
        if (t == 141) {
            WandLoadouts.cast(caster, 3);
            require(!NatureTricks.swinging(caster), "Recast did not release");
            require(SpringbloomManager.protectedFall(caster)
                    && caster.getAttachedOrElse(EWAttachments.SPRINGBLOOM_FLIGHT, false), "Missing swing leaves after release");
            SpringbloomManager.finishLanding(caster);
            require(!caster.getAttachedOrElse(EWAttachments.SPRINGBLOOM_FLIGHT, false), "Leaves survived landing");
            caster.removeAttached(EWAttachments.WAND_COOLDOWNS);
            WandLoadouts.cast(caster, 3);
            require(NatureTricks.swinging(caster), "Second block cast failed");
            world.setBlockState(new BlockPos(0, 109, 8), Blocks.AIR.getDefaultState());
        }
        if (t == 145) {
            require(!NatureTricks.swinging(caster), "Missing anchor held caster");
            caster.removeAttached(EWAttachments.WAND_COOLDOWNS);
            WandLoadouts.cast(caster, 2);
            head = FlowerTurretManager.shoulderHead(caster);
            var rival = player(server, "Clipping", -1, .5);
            require(head != null, "No shoulder after dismissal");
            TrickCombat.sweep(rival, rival.getEyePos(), head.pivot(), .15);
            require(!head.isRemoved(), "Enemy technique cut a shoulder");
            for (int i = 0; i < 3; i++) require(FlowerTurretManager.plant(world, caster, FLOWER.west(i + 1)), "Replant");
            require(!head.isRemoved() && FlowerTurretManager.count(world, caster.getUuid()) == 3, "A planting evicted the shoulder");
        }
        if (t == 850) {
            require(FlowerTurretManager.shoulderHead(caster) == head && !head.wilting(), "Shoulder expired with the plants");
            require(FlowerTurretManager.count(world, caster.getUuid()) == 1, "Rooted flowers did not expire");
            foe = player(server, "LateMark", .5, 6.5);
            FlowerTurretManager.mark(caster, foe);
        }
        if (t == 890) {
            require(head.targetId() == foe.getId() && head.shots() >= 2 && foe.getHealth() < 20, "Old shoulder stopped firing");
            caster.setSneaking(true);
            WandLoadouts.cast(caster, 2);
            require(head.isRemoved() && FlowerTurretManager.shoulderHead(caster) == null, "Old shoulder could not be dismissed");
            Files.writeString(Path.of("NATURE_TRICKS_PASSED.txt"), "Shoulder tracking, mark and bank, drink, party wearer, shared cap, "
                    + "Overripe, late seed, Full Bloom, boss and PvP immunity, persistence, dismissal, rescue consent, swing and release.");
            server.stop(false);
        }
    }

    private static ServerPlayerEntity player(MinecraftServer server, String name, double x, double z) throws Exception {
        var method = GuardianNaveSmokeMod.class.getDeclaredMethod("player", MinecraftServer.class, UUID.class,
                String.class, double.class, double.class, double.class);
        method.setAccessible(true);
        var p = (ServerPlayerEntity) method.invoke(null, server, UUID.randomUUID(), name, x, 100, z);
        p.setLoaded(true);
        p.onTeleportationDone();
        p.getHungerManager().setFoodLevel(10);
        p.setNoGravity(true);
        return p;
    }

    private static void require(boolean accepted, String issue) { if (!accepted) throw new AssertionError(issue); }
}
