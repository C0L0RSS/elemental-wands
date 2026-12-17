package com.anton.elementalwands.arena;

import com.anton.elementalwands.data.EWAttachments;
import com.anton.elementalwands.entity.FlashoverEmberEntity;
import com.anton.elementalwands.entity.HotPotatoEntity;
import com.anton.elementalwands.entity.InfernoWaveEntity;
import com.anton.elementalwands.registry.ModItems;
import com.anton.elementalwands.shard.ShardContent;
import com.anton.elementalwands.util.FireBuildManager;
import com.anton.elementalwands.util.FireBuildRules;
import com.anton.elementalwands.util.FireLeapManager;
import com.anton.elementalwands.util.FireLeapRules;
import com.anton.elementalwands.util.FlashoverManager;
import com.anton.elementalwands.util.TemporaryBlockManager;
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
import net.minecraft.block.TrapdoorBlock;
import net.minecraft.block.enums.BlockHalf;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.ItemStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.GameRules;

/** Seven player casts in parallel. Every caster gets a real shard and its own cooldown. */
public final class FireShardSmoke implements ModInitializer {
    private static final List<String> CORE = List.of("inferno_wave", "dragons_pyre", "flamethrower", "fire_hop", "flashover");
    private static final List<String> TRICKS = List.of("inferno_wave", "powder_trail", "hot_potato", "fire_hop", "flashover");
    private static final Vec3d TAKEOFF = new Vec3d(5.5, 100, .5), LANDING = TAKEOFF.add(0, 0, 10);
    private static final Vec3d PLAIN_LEAP_OFFSET = new Vec3d(19, 0, 0);
    private static final int CAST = 36;
    private static final BlockPos FLOWER = new BlockPos(-19, 100, 4);
    private ServerPlayerEntity ball, pyre, stream, leap, mines, trail, coal, lateStream, lateTrail;
    private ServerPlayerEntity grazed, behind, pyreEdge, safeEdge, flameEdge, inner, outer, jumper;
    private ServerPlayerEntity coverShot, exposedHead, coveredGraze, openGraze;
    private ServerPlayerEntity piercer, front, rear, stuck;
    private ServerPlayerEntity plainLeap, plainInner, plainFalloff, falloff;
    private ServerPlayerEntity blast, blastEdge, fuseEdge, first, second, plainFlame, plainFuse;
    private final List<String> errors = new ArrayList<>();
    private int tick, poweredFlightTicks;
    private HotPotatoEntity poweredPotato;

    @Override public void onInitialize() {
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            try {
                run(server, ++tick - CAST);
            } catch (Throwable failure) {
                failure.printStackTrace();
                try { Files.writeString(Path.of("FIRE_SHARD_FAILED.txt"), tick + " " + failure); }
                catch (Exception ignored) {}
                server.stop(false);
            }
        });
    }

    private void run(MinecraftServer server, int t) throws Exception {
        var world = server.getOverworld();
        if (t == -14) {
            world.getGameRules().get(GameRules.DO_MOB_SPAWNING).set(false, server);
            for (int x = -3; x <= 4; x++) for (int z = -1; z <= 1; z++) {
                world.getChunk(x, z);
                world.setChunkForced(x, z, true);
            }
            for (var pos : BlockPos.iterate(-35, 99, -3, 78, 99, 18))
                world.setBlockState(pos, Blocks.STONE.getDefaultState());
            wall(world, -32, 6);
            world.setBlockState(new BlockPos(-32, 100, 2), Blocks.STONE.getDefaultState());
            wall(world, -23, 3);
            ball = caster(server, "Ball", -31.5, CORE);
            grazed = target(server, "Graze", -30.98, 5.63);
            behind = target(server, "Behind", -31.5, 8);
            // One piercing shot passes over a head-high slab and under a thin trapdoor roof.
            coverShot = caster(server, "CoverShot", -26.5, CORE);
            world.setBlockState(new BlockPos(-27, 100, 3), Blocks.STONE.getDefaultState());
            world.setBlockState(new BlockPos(-27, 101, 3), Blocks.STONE_SLAB.getDefaultState());
            exposedHead = target(server, "ExposedHead", -26.5, 4.35);
            var roof = Blocks.IRON_TRAPDOOR.getDefaultState().with(TrapdoorBlock.HALF, BlockHalf.TOP);
            for (int z = 10; z <= 13; z++) world.setBlockState(new BlockPos(-27, 101, z), roof);
            coveredGraze = target(server, "CoveredGraze", -26.5, 12.5);
            coveredGraze.setPosition(-26.5, 102, 12.5);
            openGraze = target(server, "OpenGraze", -26.5, 16.5);
            openGraze.setPosition(-26.5, 102, 16.5);
            pyre = caster(server, "Pyre", -19.5, CORE);
            wall(world, -20, 7);
            world.setBlockState(FLOWER.down(), Blocks.GRASS_BLOCK.getDefaultState());
            world.setBlockState(FLOWER, Blocks.DANDELION.getDefaultState());
            pyreEdge = target(server, "Wide", -16.6, 6.5);
            safeEdge = target(server, "Shelter", -22.4, 6.5);
            stream = caster(server, "Spray", -7.5, CORE);
            flameEdge = target(server, "Cone", -5.4, 5.5);
            leap = caster(server, "Leap", TAKEOFF.x, CORE);
            inner = target(server, "Inner", LANDING.x - 1.45, LANDING.z);
            falloff = target(server, "Falloff", LANDING.x + 1.75, LANDING.z);
            plainLeap = caster(server, "PlainLeap", TAKEOFF.x + PLAIN_LEAP_OFFSET.x, CORE);
            plainInner = target(server, "PlainInner", LANDING.x + PLAIN_LEAP_OFFSET.x - 1.45, LANDING.z);
            plainFalloff = target(server, "PlainFalloff", LANDING.x + PLAIN_LEAP_OFFSET.x + 1.75, LANDING.z);
            outer = target(server, "Outer", 11.3, 10.5);
            jumper = target(server, "Jump", 5.5, 14.5);
            jumper.setPosition(5.5, 101.1, 14.5);
            mines = caster(server, "Mines", 18.5, CORE);
            mines.setPitch(35);
            trail = caster(server, "Powder", 30.5, TRICKS);
            fuseEdge = target(server, "FuseEdge", 32.15, 5.75);
            coal = caster(server, "Potato", 42.5, TRICKS);
            first = target(server, "First", 42.5, 4.5);
            second = target(server, "Second", 50.5, 4.5);
            piercer = caster(server, "Piercer", 55.5, CORE);
            stuck = target(server, "Stuck", 55.5, 5);
            lateStream = caster(server, "LateStream", 62.5, List.of("inferno_wave", "meteor", "flamethrower", "fire_hop", "flashover"));
            plainFlame = target(server, "PlainFlame", 62.5, 5.5);
            lateTrail = caster(server, "LateTrail", 74.5, TRICKS);
            plainFuse = target(server, "PlainFuse", 75.45, 5.75);
        }
        if (t < 0) return;
        if (t == 0) {
            for (var caster : List.of(ball, coverShot, pyre, stream, leap, trail, coal)) arm(caster);
            require(!FireLeapManager.commit(leap, TAKEOFF.add(0, 0, 30)) && ShardContent.waiting(leap),
                    "Out-of-range leap used a shard");
            trail.setPosition(30.5, 103, .5);
            cast(trail, "powder_trail");
            require(ShardContent.waiting(trail), "Suspended powder used a shard");
            trail.setPosition(30.5, 100, .5);
            for (var aimed : List.of(ball, stream)) {
                Vec3d direction = aimed.getRotationVec(1);
                require(direction.z > .99999, "Unexpected test aim " + direction);
            }
            cast(ball, "inferno_wave");
            cast(coverShot, "inferno_wave");
            cast(pyre, "dragons_pyre");
            cast(stream, "flamethrower");
            require(FireLeapManager.commit(leap, LANDING), "Valid leap refused");
            require(FireLeapManager.commit(plainLeap, LANDING.add(PLAIN_LEAP_OFFSET)), "Normal leap refused");
            cast(mines, "flashover");
            cast(trail, "powder_trail");
            cast(coal, "hot_potato");
            cast(piercer, "flashover");
            cast(lateStream, "flamethrower");
            cast(lateTrail, "powder_trail");
            for (var caster : List.of(ball, coverShot, pyre, stream, leap, trail, coal)) spent(caster);
            require(world.getEntitiesByClass(InfernoWaveEntity.class, ball.getBoundingBox().expand(2), ShardContent::powered).size() == 1,
                    "Missing powered Fireball");
            var potatoes = world.getEntitiesByClass(HotPotatoEntity.class, coal.getBoundingBox().expand(3), ShardContent::powered);
            require(potatoes.size() == 1, "Missing powered Hot Potato");
            poweredPotato = potatoes.getFirst();
        }
        if (poweredPotato.pops() == 1 && poweredPotato.flying()) poweredFlightTicks++;
        if (t > 0 && t <= FireLeapRules.duration(TAKEOFF, LANDING)) {
            double phase = t / (double) FireLeapRules.duration(TAKEOFF, LANDING);
            Vec3d position = FireLeapRules.position(TAKEOFF, LANDING, phase);
            leap.setPosition(position);
            plainLeap.setPosition(position.add(PLAIN_LEAP_OFFSET));
            leap.setOnGround(phase >= 1);
            plainLeap.setOnGround(phase >= 1);
        }
        if (t > 0 && t <= 18) {
            for (var owner : List.of(trail, lateTrail)) owner.setPosition(owner.getX(), 100, .5 + t * .5);
        }
        if (t == 2) {
            arm(lateStream);
            arm(lateTrail);
            arm(mines);
            cast(mines, "flashover");
            require(ShardContent.waiting(mines), "Flashover retry during cooldown consumed the shard");
        }
        if (t == 4 || t == 8) {
            cast(stream, "flamethrower");
            cast(lateStream, "flamethrower");
        }
        if (t == 6) {
            cast(lateStream, "meteor");
            require(FireBuildManager.spraying(lateStream), "An uncharged Meteor interrupted Flamethrower");
        }
        if (t == 10) cast(pyre, "flashover");
        if (t == 12) {
            FireBuildManager.stop(stream);
            FireBuildManager.stop(lateStream);
            float pulses = FireBuildRules.flameDamage(1) + FireBuildRules.flameDamage(11);
            damage(plainFlame, pulses, "Normal stream borrowed a later shard");
            damage(flameEdge, 2 * pulses, "Widened cone or second pulse");
            require(ShardContent.waiting(lateStream), "Holding consumed a second shard");
            damage(grazed, 12, "Powered Fireball graze");
            require(TemporaryBlockManager.originAt(
                    world, new BlockPos(-32, 101, 2)).powered(), "Powered Fireball left an ordinary flame");
            damage(behind, 0, "Fireball pierced a wall on the contact tick");
            damage(exposedHead, 12, "Fireball missed the exposed head above cover");
            damage(coveredGraze, 0, "Wider graze reached through a trapdoor");
            damage(openGraze, 12, "Unobstructed graze above the flight path");
            damage(pyreEdge, 12, "Pyre missed its outer lane");
            require(world.getBlockState(FLOWER).isOf(Blocks.DANDELION)
                    && world.getBlockState(FLOWER.down()).isOf(Blocks.GRASS_BLOCK), "Pyre uprooted a flower");
            damage(safeEdge, 0, "Pyre crossed cover in the extra lane");
            require(TemporaryBlockManager.originAt(
                    world, new BlockPos(-20, 99, 6)).powered(), "Pyre left ordinary coals");
            require(world.getBlockState(new BlockPos(-27, 101, 3)).isOf(Blocks.STONE_SLAB), "Fireball replaced the parapet");
            var outside = new BlockPos(-17, 99, 6);
            require(world.getBlockState(outside).isOf(Blocks.STONE) && world.getBlockState(outside.up()).isAir(),
                    "Pyre widened its terrain footprint");
        }
        if (t == 20) {
            var embers = FlashoverManager.active(piercer);
            require(embers.size() == 1 && embers.getFirst().attachedId() == stuck.getId(), "Missing attached ember");
            // Both bodies start within the same 1.5-block step. The shot must continue to the ember's host.
            front = target(server, "Front", 55.5, 2.5);
            rear = target(server, "Rear", 55.5, 3.2);
            cast(piercer, "inferno_wave");
        }
        if (t == 24) {
            cast(trail, "powder_trail");
            cast(lateTrail, "powder_trail");
            cast(mines, "flashover");
            spent(mines);
            damage(first, 8, "First powered potato pop");
        }
        if (t == 30) {
            damage(front, 6, "Fireball front target");
            damage(rear, 6, "Fireball rear target");
            damage(stuck, 6, "Ember hid its host from Fireball");
            var embers = FlashoverManager.active(piercer);
            require(embers.size() == 1 && embers.getFirst().armed(), "Fireball disarmed its own ember");
            var atWall = FlashoverManager.active(pyre);
            require(atWall.size() == 1 && atWall.getFirst().armed() && atWall.getFirst().attachedId() < 0
                    && atWall.getFirst().getZ() > 6, "Pyre intercepted Flashover on the way to the wall");
        }
        if (t == 46) {
            damage(fuseEdge, 12, "Empowered fuse edge or repeated contact");
            damage(plainFuse, 6, "Recast borrowed a later shard");
            require(ShardContent.waiting(lateTrail), "Fuse ignition consumed a new shard");
            damage(second, 0, "Powered pass skipped the landing fuse");
            require(!FireLeapManager.flying(leap) && !FireLeapManager.flying(plainLeap), "Leap did not end");
            damage(plainInner, 8, "Normal leap at 1.45 blocks");
            damage(inner, 16, "Powered leap at 1.45 blocks");
            damage(plainFalloff, 4, "Normal leap at 1.75 blocks");
            damage(falloff, 8, "Powered leap at 1.75 blocks");
            damage(outer, 8, "Outer crest missed or hit twice");
            damage(jumper, 0, "The ring must remain jumpable");
        }
        if (t == 48) cast(mines, "flashover");
        if (t == 52) {
            require(poweredFlightTicks == 28, "Eight-block pass took " + poweredFlightTicks + " ticks");
            damage(second, 0, "Long pass used short-range timing");
        }
        if (t == 58) damage(second, 10, "Extended hop and increasing pop damage");
        if (t == 72) {
            var charges = FlashoverManager.active(mines);
            require(charges.size() == 3 && charges.stream().allMatch(FlashoverEmberEntity::armed), "Missing armed charges");
            require(!ShardContent.powered(charges.get(0)) && ShardContent.powered(charges.get(1))
                    && !ShardContent.powered(charges.get(2)), "Shard leaked between bombs");
            Vec3d at = charges.get(1).getEntityPos();
            blast = target(server, "Blast", at.x + 1.7, at.z);
            blastEdge = target(server, "BlastEdge", at.x + 4.85, at.z);
        }
        if (t == 76) require(FlashoverManager.detonate(mines), "Detonation rejected");
        if (t == 85) {
            damage(blast, 37, "Mixed Flashover should be 10 + 20 + 7");
            damage(blastEdge, 20, "Only one blast should reach the edge");
            require(FlashoverManager.active(mines).isEmpty(), "Flashover left a charge behind");
            require(errors.isEmpty(), String.join(" / ", errors));
            Files.writeString(Path.of("FIRE_SHARD_PASSED.txt"),
                    "Fire spell combinations and real PvP damage passed. Checked piercing, plants, channel rejection, wall contacts, "
                    + "wider edges, leap falloff and height, rejection, mixed embers, repeated pulses and late shard activation.");
            server.stop(false);
        }
    }

    private static void wall(ServerWorld world, int x, int z) {
        for (int y = 100; y <= 102; y++) world.setBlockState(new BlockPos(x, y, z), Blocks.STONE.getDefaultState());
    }

    private static void arm(ServerPlayerEntity p) {
        require(ModItems.SHARD.use(p.getEntityWorld(), p, Hand.OFF_HAND).isAccepted()
                && p.getOffHandStack().getCount() == 1 && ShardContent.waiting(p), "Shard activation for " + p.getName().getString());
    }

    private static void spent(ServerPlayerEntity p) {
        require(!ShardContent.waiting(p) && !ShardContent.powered(p), "Shard snapshot failed for " + p.getName().getString());
    }

    private static void cast(ServerPlayerEntity p, String id) {
        int slot = WandLoadouts.get(p).indexOf(id);
        require(slot >= 0, "Missing spell " + id);
        WandLoadouts.cast(p, slot);
    }

    private static ServerPlayerEntity caster(MinecraftServer server, String name, double x, List<String> loadout) throws Exception {
        var p = target(server, name, x, .5);
        p.setAttached(EWAttachments.AFFINITY, "FIRE");
        WandProgression.grant(p, 3);
        p.setAttached(EWAttachments.WAND_LOADOUTS, Map.of("FIRE", loadout));
        p.setStackInHand(Hand.MAIN_HAND, new ItemStack(ModItems.FRACTURED_WAND));
        p.setStackInHand(Hand.OFF_HAND, new ItemStack(ModItems.SHARD, 2));
        return p;
    }

    private static ServerPlayerEntity target(MinecraftServer server, String name, double x, double z) throws Exception {
        var p = GuardianNaveSmokeMod.player(server, UUID.randomUUID(), name, x, 100, z);
        p.setLoaded(true);
        p.onTeleportationDone();
        p.getHungerManager().setFoodLevel(10);
        p.setNoGravity(true);
        // Projectile and cone casts follow the head. A server-only actor never sends a look packet.
        p.setYaw(0);
        p.setHeadYaw(0);
        p.setBodyYaw(0);
        p.setPitch(0);
        p.getAttributeInstance(EntityAttributes.MAX_HEALTH).setBaseValue(100);
        p.setHealth(100);
        // Isolate direct spell damage from later vanilla burns.
        p.addStatusEffect(new StatusEffectInstance(StatusEffects.FIRE_RESISTANCE, 200, 0));
        return p;
    }

    private void damage(ServerPlayerEntity p, float amount, String label) {
        float lost = 100 - p.getHealth();
        if (Math.abs(lost - amount) >= .001) {
            String reason = label + " expected " + amount + " damage, got " + lost + " at " + p.getEntityPos();
            errors.add(reason);
        }
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
