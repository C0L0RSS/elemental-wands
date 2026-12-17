package com.anton.elementalwands.arena;

import com.anton.elementalwands.data.EWAttachments;
import com.anton.elementalwands.block.NatureSeedlingBlock;
import com.anton.elementalwands.shard.ShardContent;
import com.anton.elementalwands.entity.*;
import com.anton.elementalwands.entity.firstwizard.FirstWizardEntity;
import com.anton.elementalwands.entity.firstwizard.spell.Cast;
import com.anton.elementalwands.entity.firstwizard.spell.GroundZone;
import com.anton.elementalwands.entity.necromancer.NecromancerEntity;
import com.anton.elementalwands.entity.pyreking.PyreKingEntity;
import com.anton.elementalwands.entity.roc.StormRocEntity;
import com.anton.elementalwands.registry.ModEntities;
import com.anton.elementalwands.registry.ModItems;
import com.anton.elementalwands.util.*;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.block.Blocks;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;

/** Exercise real damage footprints without waiting for an AI choice or aiming a boss at a summon. */
public final class BossSummonsSmoke implements ModInitializer {
    private int tick;
    private static final BlockPos CENTRE = new BlockPos(0, 100, 0);
    private static final Vec3d AT = Vec3d.ofBottomCenter(CENTRE);
    private static final BlockPos FLOWER = CENTRE.east(), SAFE = CENTRE.east(6);
    private ServerPlayerEntity nature, space, other;
    private AstralDoubleEntity exposed, sheltered;
    private SentryBloomEntity main, twin;
    private LivingEntity boss;

    @Override public void onInitialize() {
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            try { run(server, ++tick); }
            catch (Throwable error) {
                error.printStackTrace();
                try { Files.writeString(Path.of("SUMMONS_FAILED.txt"), "Tick " + tick + " " + error); }
                catch (Exception ignored) {}
                server.stop(false);
            }
        });
    }

    private void run(MinecraftServer server, int t) throws Exception {
        ServerWorld world = server.getOverworld();
        if (t == 20) {
            for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) {
                world.getChunk(x, z);
                world.setChunkForced(x, z, true);
            }
            for (BlockPos pos : BlockPos.iterate(-8, 99, -8, 12, 99, 12))
                world.setBlockState(pos, Blocks.STONE.getDefaultState());
            world.setBlockState(FLOWER.down(), Blocks.GRASS_BLOCK.getDefaultState());
        }
        if (t == 35) {
            nature = caster(server, "Gardener", "NATURE", 0);
            space = caster(server, "Mirror", "SPACE", -3);
            other = caster(server, "Other", "SPACE", 3);
            checkSingleStems(world);
            FullBloomManager.cast(world, nature);
            sheltered = place(world, other, AT.add(8, 0, 0));
            require(FlowerTurretManager.plant(world, nature, SAFE), "Control flower missing");
        }
        if (t < 40) return;
        int round = (t - 40) / 36, age = (t - 40) % 36;
        if (age == 0) {
            space.removeAttached(EWAttachments.WAND_COOLDOWNS);
            space.removeAttached(EWAttachments.ASTRAL_STATE);
            space.setStackInHand(Hand.MAIN_HAND, new ItemStack(ModItems.FRACTURED_WAND));
            exposed = place(world, space, AT.add(-1, 0, 0));
            world.setBlockState(FLOWER, Blocks.SHORT_GRASS.getDefaultState());
            require(FlowerTurretManager.plant(world, nature, FLOWER, round == 3), "Failed to plant at " + round);
        }
        if (age == 33) {
            require(FlowerTurretManager.twinAt(world, FLOWER) == null, "Lost twin regrew during the same cast");
            if (round == 4) {
                FullBloomManager.cast(world, nature);
                return;
            }
        }
        if (age == 33 || round == 4 && age == 35) {
            if (round == 4) {
                require(FlowerTurretManager.twinAt(world, FLOWER) != null, "A fresh ultimate did not regrow the plant");
                BossSummons.hit(boss, box -> box.intersects(new Box(FLOWER)));
                require(!main.isRemoved() && FlowerTurretManager.twinAt(world, FLOWER) == null, "Fresh protection failed");
            }
            BossSummons.hit(boss, box -> box.intersects(new Box(FLOWER)));
            require(main.isRemoved() && FlowerTurretManager.count(world, nature.getUuid()) == 1
                    && FlowerTurretManager.banked(world, FLOWER) == 0, "Second attack left a live flower");
            require(world.getBlockState(FLOWER).isOf(Blocks.SHORT_GRASS), "Lost the original plant");
            boss.discard();
            if (round == 4) {
                Files.writeString(Path.of("SUMMONS_PASSED.txt"), "Five bosses, ordinary and upgraded flowers, repeat contacts, "
                        + "second attack, bank, plant restoration, recovery, safe summons, cover, roster and arming passed.\n");
                server.stop(false);
            }
        }
        if (age != 30) return;
        main = FlowerTurretManager.headAt(world, FLOWER);
        twin = FlowerTurretManager.twinAt(world, FLOWER);
        require(main != null && twin != null, "Full Bloom did not grow two heads");
        FlowerTurretManager.bank(world, FLOWER, nature, 20);
        require(FlowerTurretManager.banked(world, FLOWER) > 0, "Empty bank");
        boss = switch (round) {
            case 0 -> new FracturedGuardianEntity(ModEntities.FRACTURED_GUARDIAN, world);
            case 1 -> new NecromancerEntity(ModEntities.HOLLOW_NECROMANCER, world);
            case 2 -> new StormRocEntity(ModEntities.STORM_ROC, world);
            case 3 -> new FirstWizardEntity(ModEntities.FIRST_WIZARD, world);
            default -> new PyreKingEntity(ModEntities.PYRE_KING, world);
        };
        boss.setPosition(AT);
        if (round == 3) require(boss.getMaxHealth() == 850 && ShardContent.powered(main), "Wizard health or stacked setup");
        attack(world);
        String name = boss.getClass().getSimpleName();
        require(exposed.isRemoved() && AstralDoubleManager.active(space) == null
                && AstralDoubleManager.remaining(space) == 300, name + " missed double or recovery");
        require(FlowerTurretManager.headAt(world, FLOWER) == main && !main.isRemoved() && twin.isRemoved()
                && !ShardContent.powered(main) && main.pivotHeight() == SentryBloomEntity.PIVOT_HEIGHT
                && !world.getBlockState(FLOWER).get(NatureSeedlingBlock.GROWN)
                && FlowerTurretManager.banked(world, FLOWER) == 4, name + " failed to downgrade in place");
        require(FullBloomManager.blooming(nature) && FlowerTurretManager.twinAt(world, SAFE) != null
                && AstralDoubleManager.active(other) == sheltered, name + " damaged a sheltered summon or cancelled Full Bloom");
    }

    private void checkSingleStems(ServerWorld world) {
        var wizard = new FirstWizardEntity(ModEntities.FIRST_WIZARD, world);
        require(FlowerTurretManager.plant(world, nature, FLOWER), "Plain setup");
        BossSummons.hit(wizard, box -> true);
        require(FlowerTurretManager.headAt(world, FLOWER) == null, "Plain stem survived a hit");
        require(FlowerTurretManager.plant(world, nature, FLOWER, true), "Shard setup");
        var head = FlowerTurretManager.headAt(world, FLOWER);
        FlowerTurretManager.bank(world, FLOWER, nature, 100);
        BossSummons.hit(wizard, box -> true);
        require(!head.isRemoved() && !ShardContent.powered(head) && head.scale() == 1
                && FlowerTurretManager.banked(world, FLOWER) == FlowerTurretManager.BANK_CAP, "Shard downgrade");
        BossSummons.hit(wizard, box -> true);
        require(head.isRemoved(), "Shard survived a second hit");
        wizard.discard();
    }

    private void attack(ServerWorld world) throws Exception {
        var field = boss.getClass().getDeclaredField("combat");
        field.setAccessible(true);
        Object combat = field.get(boss);
        long now = world.getTime();
        if (boss instanceof FracturedGuardianEntity) {
            invoke(combat, "breakSummons", world, AT, 3.0);
        } else if (boss instanceof NecromancerEntity) {
            invoke(combat, "soulBurst", world, 3.0);
        } else if (boss instanceof StormRocEntity roc) {
            // Both owners are outside the roster during the first impact.
            invoke(combat, "hitCircle", List.of(), AT, 3.0, 4f, 200.0);
            intact("Roc hurt spectators' summons");
            roc.startFight(CENTRE, List.of(space, nature, other));
            // Clip just the side head, away from the stem, main head and Double.
            invoke(combat, "hitCircle", List.of(), twin.pivot(), .25, 4f, 200.0);
            require(!main.isRemoved() && twin.isRemoved() && !exposed.isRemoved(), "Roc branch hit broke the wrong summon");
            invoke(combat, "hitCircle", List.of(), AT.add(-1, 0, 0), .5, 4f, 200.0);
        } else if (boss instanceof FirstWizardEntity) {
            var type = Class.forName(combat.getClass().getName() + "$CastImpl");
            var constructor = type.getDeclaredConstructor(combat.getClass(), long.class, UUID.class, Vec3d.class);
            constructor.setAccessible(true);
            Cast cast = (Cast) constructor.newInstance(combat, now, null, null);
            var zone = GroundZone.disc(cast, AT, 3, 40, 4, null);
            zone.tick(world, now + 9);
            intact("Wizard warning caused damage");
            zone.tick(world, now + 10);
            zone.tick(world, now + 11);
            zone.tick(world, now + 31);
        } else {
            world.setBlockState(CENTRE.east(3), Blocks.STONE.getDefaultState());
            invoke(combat, "scorch", world, AT.add(-2, 0, 0), AT.add(9, 0, 0));
            invoke(combat, "tickFloor", world, now + 9, List.of());
            intact("Pyre warning caused damage");
            invoke(combat, "tickFloor", world, now + 10, List.of());
            invoke(combat, "tickFloor", world, now + 11, List.of());
        }
    }

    private void intact(String message) {
        require(!main.isRemoved() && !twin.isRemoved() && !exposed.isRemoved(), message);
    }

    private static void invoke(Object combat, String name, Object... args) throws Exception {
        for (var method : combat.getClass().getDeclaredMethods()) {
            if (!method.getName().equals(name) || method.getParameterCount() != args.length) continue;
            method.setAccessible(true);
            method.invoke(combat, args);
            return;
        }
        throw new NoSuchMethodException(name);
    }

    private static ServerPlayerEntity caster(MinecraftServer server, String name, String affinity, double x) throws Exception {
        var player = GuardianNaveSmokeMod.player(server, UUID.randomUUID(), name, x + .5, 100, 10.5);
        player.setLoaded(true);
        player.onTeleportationDone();
        player.setNoGravity(true);
        player.setAttached(EWAttachments.AFFINITY, affinity);
        player.setStackInHand(Hand.MAIN_HAND, new ItemStack(ModItems.FRACTURED_WAND));
        WandProgression.grant(player, 3);
        return player;
    }

    private static AstralDoubleEntity place(ServerWorld world, ServerPlayerEntity player, Vec3d at) {
        require(AstralDoubleManager.cast(player), "Double cast failed");
        var orb = world.getEntitiesByClass(AstralOrbEntity.class, new Box(CENTRE).expand(20), e -> !e.isRemoved()).getFirst();
        AstralDoubleManager.land(player, orb, at);
        var result = AstralDoubleManager.active(player);
        require(result != null, "Double did not form");
        return result;
    }

    private static void require(boolean ok, String message) { if (!ok) throw new AssertionError(message); }
}
