package com.anton.elementalwands.arena;

import com.anton.elementalwands.data.EWAttachments;
import com.anton.elementalwands.entity.FaultlineSpikeEntity;
import com.anton.elementalwands.entity.GaleDaggerEntity;
import com.anton.elementalwands.entity.StoneAspectEntity;
import com.anton.elementalwands.entity.StoneClusterEntity;
import com.anton.elementalwands.entity.VacuumBladeEntity;
import com.anton.elementalwands.registry.ModItems;
import com.anton.elementalwands.shard.ShardContent;
import com.anton.elementalwands.util.StoneChargeManager;
import com.anton.elementalwands.util.StoneTricks;
import com.anton.elementalwands.util.WandLoadouts;
import com.anton.elementalwands.util.WandProgression;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.item.ItemStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

/** Paired, unarmored survival opponents. Every hit comes from the spell itself, including the return trip. */
public final class ShardDuelSmoke implements ModInitializer {
    private record Spell(String element, String id, double range) {}
    private static final List<Spell> SPELLS = List.of(
            new Spell("WIND", "sky_shear", 4),
            new Spell("WIND", "gale_daggers", 6),
            new Spell("WIND", "orbiting_blades", 1.5),
            new Spell("WIND", "boomerang_blade", 6),
            new Spell("STONE", "gathered_mass", 4),
            new Spell("STONE", "stone_wall", 4),
            new Spell("STONE", "faultline", 5),
            new Spell("STONE", "stone_charge", 16),
            new Spell("STONE", "skipping_stone", 3),
            new Spell("STONE", "earthdive", 1.8));
    private record Lane(Spell spell, ServerPlayerEntity caster, ServerPlayerEntity target, boolean boosted) {
        float lost() { return 100 - target.getHealth(); }
    }

    private final List<ServerPlayerEntity> actors = new ArrayList<>();
    private final List<Lane> lanes = new ArrayList<>();
    private ServerPlayerEntity ally, extended;
    private final ServerPlayerEntity[] secondary = new ServerPlayerEntity[2], outer = new ServerPlayerEntity[2];
    private Lane normalGraze, boostedGraze, covered, lethal, interrupted;
    private int tick = -60;

    @Override public void onInitialize() {
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            try {
                run(server, ++tick);
            } catch (Throwable failure) {
                failure.printStackTrace();
                try { Files.writeString(Path.of("SHARD_DUELS_FAILED.txt"), "Tick " + tick + " " + failure); }
                catch (Exception ignored) {}
                server.stop(false);
            }
        });
    }

    private ServerPlayerEntity actor(MinecraftServer server, double x, double z) throws Exception {
        var p = GuardianNaveSmokeMod.player(server, UUID.randomUUID(), "Duel" + actors.size(), x, 160, z);
        actors.add(p);
        p.setLoaded(true);
        p.onTeleportationDone();
        p.setNoGravity(true);
        p.setYaw(0);
        p.setPitch(0);
        p.setHeadYaw(0);
        p.setBodyYaw(0);
        p.getHungerManager().setFoodLevel(10);
        p.getAttributeInstance(EntityAttributes.MAX_HEALTH).setBaseValue(100);
        p.setHealth(100);
        return p;
    }

    private Lane lane(MinecraftServer server, Spell spell, double x, double z, double offset, boolean boosted) throws Exception {
        var caster = actor(server, x, z);
        equip(caster, spell);
        return new Lane(spell, caster, actor(server, x + offset, z + spell.range), boosted);
    }

    private static void equip(ServerPlayerEntity caster, Spell spell) {
        caster.setAttached(EWAttachments.AFFINITY, spell.element);
        caster.setStackInHand(Hand.MAIN_HAND, new ItemStack(ModItems.FRACTURED_WAND));
        caster.setStackInHand(Hand.OFF_HAND, new ItemStack(ModItems.SHARD, 2));
        WandProgression.grant(caster, 3);
        caster.setAttached(EWAttachments.WAND_LOADOUTS, Map.of(spell.element, List.of("", spell.id, "", "", "")));
        require(WandLoadouts.get(caster).get(1).equals(spell.id), "Could not equip " + spell.id);
    }

    private void prepare(MinecraftServer server) throws Exception {
        for (int i = 0; i < SPELLS.size(); i++) {
            var spell = SPELLS.get(i);
            for (int variant = 0; variant < 2; variant++) {
                // Stagger parallel rows. A returning Skipping Stone can cross the next lane behind its caster.
                int row = 2 * (i / 5) + variant;
                double x = (i % 5 - 2) * 12 + .5 + (row * 3 - 4), z = (row - 2) * 33 + .5;
                var lane = lane(server, spell, x, z, 0, variant != 0);
                lanes.add(lane);
                var caster = lane.caster;
                if (spell.id.equals("stone_charge")) {
                    // Allow enough runway for the two-block shock front even when the test player also moves during playerTick(). Contact is .6 before the first player's center.
                    double impact = z + spell.range - .6;
                    secondary[variant] = actor(server, x + .8, impact + 1.5);
                    outer[variant] = actor(server, x - .8, impact + 2.35);
                }
                if (variant == 1 && spell.id.equals("orbiting_blades")) {
                    var team = server.getScoreboard().addTeam("ShardFriends");
                    ally = actor(server, x + 1, z);
                    extended = actor(server, x - 2.22, z);
                    server.getScoreboard().addScoreHolderToTeam(caster.getNameForScoreboard(), team);
                    server.getScoreboard().addScoreHolderToTeam(ally.getNameForScoreboard(), team);
                }
            }
        }

        // Keep the first two discs .20 away from the players' sides. The third has a pane between rim and body.
        var skip = new Spell("STONE", "skipping_stone", 3);
        normalGraze = lane(server, skip, 27.5, -17.5, .5, false);
        boostedGraze = lane(server, skip, 27.5, 9.5, .5, true);
        covered = lane(server, new Spell("STONE", skip.id, 2.45), 6.5, -21.5, 0, true);
        server.getOverworld().setBlockState(covered.caster.getBlockPos().up().south(2), Blocks.GLASS_PANE.getDefaultState());

        // Both shots would land on the second step. Kill the second caster before their disc advances.
        lethal = lane(server, skip, -27.5, 15.5, 0, true);
        equip(lethal.target, skip);
        interrupted = new Lane(skip, lethal.target, actor(server, -27.5, 21.5), false);
    }

    private static void cast(Lane lane) {
        var p = lane.caster;
        if (lane.boosted) {
            require(ModItems.SHARD.use(p.getEntityWorld(), p, Hand.OFF_HAND).isAccepted(), "Arm " + lane.spell.id);
            require(p.getOffHandStack().getCount() == 1, "Stack cost " + lane.spell.id);
        }
        WandLoadouts.cast(p, 1);
        boolean preparing = lane.spell.id.equals("gale_daggers") || lane.spell.id.equals("stone_wall");
        require(ShardContent.waiting(p) == (preparing && lane.boosted), "First cast phase of " + lane.spell.id);
        if (lane.spell.id.equals("earthdive")) require(StoneTricks.burrowed(p), "Earthdive failed");
        if (lane.spell.id.equals("stone_charge")) require(StoneChargeManager.active(p), "Juggernaut failed");
    }

    private void run(MinecraftServer server, int t) throws Exception {
        var w = server.getOverworld();
        if (t == -40) {
            for (int x=-2; x<=1; x++) for (int z=-5; z<=3; z++) {
                w.getChunk(x, z);
                w.setChunkForced(x, z, true);
            }
            for (var at : BlockPos.iterate(-30,159,-70,30,159,56)) w.setBlockState(at, Blocks.STONE.getDefaultState());
        }
        if (t == -12) prepare(server);
        for (var p : actors) {
            p.playerTick();
            p.setVelocity(Vec3d.ZERO);
            p.setOnGround(true);
        }
        if (t == 0) {
            lanes.forEach(ShardDuelSmoke::cast);
            paired(w, VacuumBladeEntity.class, 3);
            paired(w, StoneClusterEntity.class, 1);
            paired(w, StoneAspectEntity.class, 2);
            cast(normalGraze);
            cast(boostedGraze);
            cast(covered);
        }
        if (t == 4) {
            require(normalGraze.lost() == 0 && boostedGraze.lost() == 10 && covered.lost() == 0,
                    "Skipping Stone side hit / empowered / behind glass: " + normalGraze.lost() + "/"
                            + boostedGraze.lost() + "/" + covered.lost());
            // A wider wave has more room between lanes and may emit more visible spikes.
            var spikes = w.getEntitiesByClass(FaultlineSpikeEntity.class, new Box(-32,155,-5,32,168,58), e -> true);
            require(spikes.stream().anyMatch(e -> e.getZ() < 25)
                    && spikes.stream().anyMatch(e -> e.getZ() > 25)
                    && spikes.stream().allMatch(e -> ShardContent.powered(e) == (e.getZ() > 25)),
                    "Faultline visuals belong to the wrong cast");
        }
        if (t > 0) for (var lane : lanes) {
            var p = lane.caster;
            if (StoneChargeManager.active(p)) {
                StoneChargeManager.hold(p);
                p.setPosition(p.getEntityPos().add(0, 0, StoneChargeManager.speed(p)));
            }
            if (t == 10 && switch (lane.spell.id) {
                case "stone_wall", "gale_daggers", "earthdive" -> true;
                default -> false;
            }) {
                WandLoadouts.cast(p, 1);
                require(!ShardContent.waiting(p), "Release did not spend " + lane.spell.id);
            }
        }
        if (t == 10) paired(w, GaleDaggerEntity.class, 3);
        if (t == 44) {
            lethal.target.setHealth(8);
            cast(lethal);
            cast(interrupted);
            require(w.getEntitiesByClass(StoneAspectEntity.class, new Box(-29,159,14,-26,163,22), e -> true).size() == 2,
                    "Expected two simultaneous discs");
        }
        if (t != 48) return;
        require(!lethal.target.isAlive() && interrupted.lost() == 0, "A disc survived its caster's death");
        var result = new StringBuilder("Base and empowered damage against unarmored players\n");
        boolean valid = true;
        for (int i = 0; i < lanes.size(); i += 2) {
            var normal = lanes.get(i);
            var powered = lanes.get(i+1);
            result.append(normal.spell.id).append("  ").append(normal.lost()).append(" / ").append(powered.lost()).append('\n');
            valid &= normal.lost() > 0 && Math.abs(normal.lost()*2 - powered.lost()) < .01;
            if (normal.spell.id.equals("stone_charge")) {
                float base = 100 - secondary[0].getHealth(), boosted = 100 - secondary[1].getHealth();
                float edge = 100 - outer[1].getHealth();
                result.append("Juggernaut secondary  ").append(base).append(" / ").append(boosted)
                        .append(", extended edge ").append(edge).append('\n');
                valid &= base > 0 && Math.abs(2 * base - boosted) < .01
                        && outer[0].getHealth() == 100 && Math.abs(edge - .4 * powered.lost()) < .01;
            }
        }
        System.out.println(result);
        require(valid, result.toString());
        require(ally.getHealth() == 100 && extended.getHealth() == 92,
                "Orbit ally protection or reach: " + ally.getHealth() + "/" + extended.getHealth());
        Files.writeString(Path.of("SHARD_DUELS_PASSED.txt"), result
                + "Ally safe. Larger orbit reached its outer target.\n"
                + "Only the empowered disc grazed a player. Glass blocked the rim. Death canceled the other disc.\n");
        server.stop(false);
    }

    private static <T extends Entity> void paired(ServerWorld world, Class<T> type, int count) {
        var all = world.getEntitiesByClass(type, new Box(-32,155,-80,32,168,58), e -> true);
        long charged = all.stream().filter(ShardContent::powered).count();
        require(all.size() == count * 2 && charged == count,
                type.getSimpleName() + " powered " + charged + " / " + all.size());
    }

    private static void require(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }
}
