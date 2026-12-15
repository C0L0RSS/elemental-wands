package com.anton.elementalwands.arena;

import com.anton.elementalwands.data.EWAttachments;
import com.anton.elementalwands.entity.AstralOrbEntity;
import com.anton.elementalwands.entity.GravityBombEntity;
import com.anton.elementalwands.entity.SingularityBoltEntity;
import com.anton.elementalwands.entity.StarlingEntity;
import com.anton.elementalwands.entity.TimeCrystalEntity;
import com.anton.elementalwands.entity.TimeEchoEntity;
import com.anton.elementalwands.registry.ModItems;
import com.anton.elementalwands.shard.ShardContent;
import com.anton.elementalwands.util.AstralDoubleManager;
import com.anton.elementalwands.util.DejaVu;
import com.anton.elementalwands.util.GravityWellManager;
import com.anton.elementalwands.util.Starlings;
import com.anton.elementalwands.util.WandLoadouts;
import com.anton.elementalwands.util.WandProgression;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

/** Actual player casts, projectiles, traps and PvP victims in separate lanes in a disposable world. */
public final class SpaceShardSmoke implements ModInitializer {
    private static final List<String> KIT = List.of("singularity_bolt", AstralDoubleManager.ID, GravityWellManager.ID,
            Starlings.ID, DejaVu.ID);
    private int tick, names;
    private boolean done;
    private ServerWorld world;
    private ServerPlayerEntity direct, twin, directTarget, twinTarget, directSplash, twinSplash, boltFriend;
    private ServerPlayerEntity shell, shellEdge, shellFar, shellFriend, shellCovered;
    private ServerPlayerEntity gravity, plainGravity, pulled, protectedFriend, covered, beyond, plainEdge, plainInner;
    private GravityBombEntity bomb, plainBomb;
    private ServerPlayerEntity trap, plainTrap, tip, dodge, diagonal, friend, plainTip;
    private Vec3d anchor;
    private WallShot plainWall, poweredWall;

    private record WallShot(ServerPlayerEntity caster, ServerPlayerEntity behindNear,
            ServerPlayerEntity behindFar, ServerPlayerEntity exposedFar) {
        void checkSplash(boolean powered) {
            damage(behindNear, powered ? 5 : 2.5, "original splash behind a thin wall");
            damage(behindFar, 0, "extra splash through solid cover");
            damage(exposedFar, powered ? 5 : 0, "visible splash beside the struck face");
        }
    }

    @Override
    public void onInitialize() {
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (done || server.getPlayerManager().getPlayerList().isEmpty()) return;
            try {
                run(server);
            } catch (Throwable failure) {
                failure.printStackTrace();
                finish(server, "FAILED", "Tick " + tick + " " + failure);
            }
        });
    }

    private void run(MinecraftServer server) throws Exception {
        switch (++tick) {
            case 10 -> {
                world = server.getOverworld();
                for (int x = -1; x <= 3; x++) for (int z = -1; z <= 2; z++) {
                    world.getChunk(x, z);
                    world.setChunkForced(x, z, true);
                }
                for (var at : BlockPos.iterate(-6, 149, -3, 53, 149, 45)) world.setBlockState(at, Blocks.STONE.getDefaultState());
            }
            case 25 -> setup();
            case 40 -> {
                // A normal double plus an empowered primary and the converse must remain distinct.
                WandLoadouts.cast(direct, 1);
                castPowered(twin, 1);
                check(!ShardContent.powered(one(direct, AstralOrbEntity.class)), "ordinary orb was powered");
                check(ShardContent.powered(one(twin, AstralOrbEntity.class)), "powered orb missing");
                arm(direct);
                WandLoadouts.cast(direct, 0);
                check(ShardContent.waiting(direct) && world.getEntitiesByClass(SingularityBoltEntity.class,
                        direct.getBoundingBox().expand(10), bolt -> bolt.getOwner() == direct).isEmpty(),
                        "global cooldown let a primary or echo through");
                castPowered(gravity, 2);
                WandLoadouts.cast(plainGravity, 2);
                bomb = one(gravity, GravityBombEntity.class);
                plainBomb = one(plainGravity, GravityBombEntity.class);
                check(ShardContent.powered(bomb) && !ShardContent.powered(plainBomb), "bomb power mixed between casters");
                castPowered(shell, 3);
                var stars = world.getEntitiesByClass(StarlingEntity.class, shell.getBoundingBox().expand(2), e -> true);
                check(stars.size() == 4 && stars.stream().allMatch(ShardContent::powered), "stars differ or are missing");
                castPowered(trap, 4);
                WandLoadouts.cast(plainTrap, 4);
                arm(plainTrap);
                check(ShardContent.powered(one(trap, TimeCrystalEntity.class)), "folded crystal not powered");
            }
            case 44 -> {
                WandLoadouts.cast(direct, 1, false);
                check(ShardContent.waiting(direct), "held press spent the pending shard");
            }
            case 49 -> {
                WandLoadouts.cast(plainTrap, 4);
                check(ShardContent.waiting(plainTrap), "rejected trap recast spent the pending shard");
                WandLoadouts.cast(shell, 3);
                check(!Starlings.hidden(shell), "voluntary exit failed");
                damage(shellEdge, 8, "powered star edge");
                damage(shellFar, 0, "star beyond range");
                damage(shellFriend, 0, "allied star target");
                damage(shellCovered, 0, "star behind cover");
                damage(shell, 0, "wearer");
            }
            case 65 -> {
                check(AstralDoubleManager.active(direct) != null && !ShardContent.powered(AstralDoubleManager.active(direct)),
                        "arming later boosted an earlier double");
                check(ShardContent.powered(AstralDoubleManager.active(twin)), "orb did not transfer power to the copy");
                WandLoadouts.cast(direct, 0);
                WandLoadouts.cast(twin, 0);
                check(!ShardContent.waiting(direct), "primary did not commit");
                checkPair(direct, true);
                checkPair(twin, false);
                WandLoadouts.cast(plainWall.caster(), 0);
                castPowered(poweredWall.caster(), 0);
                check(bomb.isWell() && plainBomb.isWell(), "gravity bombs did not land");
                placeVictims();
                arm(plainGravity);
            }
            case 69 -> {
                check(pulled.getVelocity().x < -.01 && plainEdge.getVelocity().lengthSquared() < .001,
                        "pull does not match the larger perimeter");
                check(List.of(protectedFriend, covered, beyond).stream().allMatch(p -> p.getVelocity().lengthSquared() < .001),
                        "invalid pull target");
                damage(pulled, 0, "pull before collapse");
                WandLoadouts.cast(gravity, 2);
                WandLoadouts.cast(plainGravity, 2);
                check(bomb.isCollapsing() && plainBomb.isCollapsing(), "early collapse failed");
                check(ShardContent.waiting(plainGravity), "collapse borrowed a later shard");
            }
            case 75 -> {
                check("TRIP".equals(phase(trap)), "edge did not trip the larger diamond: " + phase(trap));
                check("ARMED".equals(phase(plainTrap)), "normal diamond tripped at the powered edge");
                check(image(tip) == null, "powered trap skipped dodge warning");
                dodge.setPosition(dodge.getEntityPos().add(-2, 0, 0));
                plainTip.setPosition(plainTrap.getEntityPos().add(0, 0, 6));
            }
            case 82 -> {
                damage(pulled, 16, "empowered collapse");
                damage(plainInner, 8, "normal collapse with pending shard");
                for (var actor : List.of(protectedFriend, covered, beyond, plainEdge)) damage(actor, 0, "protected from collapse");
            }
            case 92 -> {
                check(ShardContent.powered(image(tip)), "powered edge was not marked");
                check(image(dodge) == null && image(diagonal) == null && image(friend) == null,
                        "dodge, diamond clipping or party protection failed");
                anchor = tip.getEntityPos();
                tip.setPosition(anchor.add(0, 0, 2));
                WandLoadouts.cast(trap, 4);
                damage(tip, 6, "powered rewind");
                check(tip.squaredDistanceTo(anchor) < .001 && image(tip) == null, "powered rewind did not consume the mark");
            }
            case 100 -> {
                damage(directTarget, 14 + 4.9, "powered primary with ordinary echo");
                damage(twinTarget, 7 + 9.8, "ordinary primary with powered echo");
                damage(directSplash, 5, "powered primary splash");
                damage(twinSplash, 3.5, "powered echo splash");
                plainWall.checkSplash(false);
                poweredWall.checkSplash(true);
                damage(boltFriend, 0, "ally standing between paired bolts and their target");
                check(image(plainTip) != null && !ShardContent.powered(image(plainTip)), "ordinary trap did not latch");
                WandLoadouts.cast(plainTrap, 4);
                damage(plainTip, 3, "ordinary rewind with pending shard");
                check(ShardContent.waiting(plainTrap), "rewind borrowed a later shard");
                WandLoadouts.cast(twin, 1);
                check(AstralDoubleManager.active(twin) == null, "powered copy remained after teleport");
                finish(server, "PASSED", "Five powered Space casts. PvP direct and splash separation, splash cover, copy and echo, "
                        + "four matched stars, exit radius, well pull and collapse, larger trap, dodge, rewind, "
                        + "cover, allies and later shard isolation passed.");
            }
        }
    }

    private void setup() throws Exception {
        direct = caster(0, 0);
        directTarget = actor(0, 18);
        directSplash = actor(3, 18);
        boltFriend = actor(0, 15.5);
        twin = caster(14, 0);
        twinTarget = actor(14, 18);
        twinSplash = actor(17, 18);
        gravity = caster(28, 0);
        plainGravity = caster(28, 24);
        pulled = actor(35, 40);
        protectedFriend = actor(37, 40);
        covered = actor(39, 40);
        beyond = actor(41, 40);
        plainEdge = actor(43, 40);
        plainInner = actor(45, 40);
        shell = caster(0, 27);
        shellEdge = actor(3.4, 27);
        shellFar = actor(4.2, 27);
        shellFriend = actor(-1, 27);
        shellCovered = actor(0, 29);
        wall(new BlockPos(0, 150, 28));
        trap = caster(44, 0);
        trap.setPitch(15);
        tip = actor(48.2, 6);
        dodge = actor(39.8, 6);
        diagonal = actor(47, 8.5);
        friend = actor(44, 6);
        plainTrap = caster(14, 27);
        plainTrap.setPitch(15);
        plainTip = actor(18.2, 33);
        plainWall = wallShot(42);
        poweredWall = wallShot(51);
        var board = world.getServer().getScoreboard();
        var team = board.addTeam("shard_friends");
        team.setFriendlyFireAllowed(true);
        for (var p : List.of(shell,shellFriend,gravity,protectedFriend,trap,friend,direct,boltFriend))
            board.addScoreHolderToTeam(p.getNameForScoreboard(), team);
    }

    private WallShot wallShot(int x) throws Exception {
        // A level bolt hits the north face at z=21. Both far players are between 3 and 3.75 blocks
        // from impact, but only the one standing off to the side can see the struck face.
        wall(new BlockPos(x, 150, 21));
        return new WallShot(caster(x, 15), actor(x, 22), actor(x, 23.5), actor(x - 3, 20));
    }

    private ServerPlayerEntity actor(double x, double z) throws Exception {
        var p = GuardianNaveSmokeMod.player(world.getServer(), UUID.randomUUID(), "Gem" + ++names, x + .5, 150, z + .5);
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
        return p;
    }

    private ServerPlayerEntity caster(int x, int z) throws Exception {
        var p = actor(x, z);
        p.setAttached(EWAttachments.AFFINITY, "SPACE");
        p.setStackInHand(Hand.MAIN_HAND, new ItemStack(ModItems.FRACTURED_WAND));
        p.setStackInHand(Hand.OFF_HAND, new ItemStack(ModItems.SHARD, 2));
        WandProgression.grant(p, 3);
        p.setAttached(EWAttachments.WAND_LOADOUTS, Map.of("SPACE", KIT));
        return p;
    }

    private void placeVictims() {
        var center = bomb.getEntityPos();
        pulled.setPosition(center.add(4.4, 0, 0));
        protectedFriend.setPosition(center.add(-1.5, 0, 0));
        covered.setPosition(center.add(0, 0, 2));
        beyond.setPosition(center.add(5.4, 0, 0));
        plainEdge.setPosition(plainBomb.getEntityPos().add(4.4, 0, 0));
        plainInner.setPosition(plainBomb.getEntityPos().add(-1.5, 0, 0));
        for (var actor : List.of(pulled, protectedFriend, covered, beyond, plainEdge, plainInner)) actor.setVelocity(Vec3d.ZERO);
        wall(BlockPos.ofFloored(center).south());
    }

    private void wall(BlockPos floor) {
        for (int y = 0; y < 4; y++) world.setBlockState(floor.up(y), Blocks.STONE.getDefaultState());
    }

    private void checkPair(ServerPlayerEntity owner, boolean chargedPrimary) {
        var pair = world.getEntitiesByClass(SingularityBoltEntity.class, owner.getBoundingBox().expand(10),
                bolt -> bolt.getOwner() == owner);
        check(pair.size() == 2 && pair.stream().filter(SingularityBoltEntity::isEcho).count() == 1, "missing pair");
        for (var bolt : pair) check(ShardContent.powered(bolt) == (bolt.isEcho() != chargedPrimary), "power leaked between bolts");
    }

    private <T extends Entity> T one(ServerPlayerEntity p, Class<T> type) {
        var found = world.getEntitiesByClass(type, p.getBoundingBox().expand(3), entity -> !entity.isRemoved());
        check(found.size() == 1, "expected one " + type.getSimpleName() + ", found " + found.size());
        return found.getFirst();
    }

    private TimeEchoEntity image(ServerPlayerEntity victim) {
        return world.getEntitiesByClass(TimeEchoEntity.class, victim.getBoundingBox().expand(8),
                e -> !e.isRemoved() && e.targetId() == victim.getId()).stream().findFirst().orElse(null);
    }

    private static String phase(ServerPlayerEntity p) {
        return p.getAttachedOrElse(EWAttachments.SPELL_HINTS, new NbtCompound()).getString(DejaVu.ID, "");
    }

    private static void arm(ServerPlayerEntity p) {
        check(ModItems.SHARD.use(p.getEntityWorld(), p, Hand.OFF_HAND).isAccepted() && ShardContent.waiting(p)
                && p.getOffHandStack().getCount() == 1, "could not arm one shard for " + p.getNameForScoreboard());
    }

    private static void castPowered(ServerPlayerEntity p, int slot) {
        arm(p);
        WandLoadouts.cast(p, slot);
        check(!ShardContent.waiting(p) && !ShardContent.powered(p), "bad commitment for " + KIT.get(slot));
    }

    private static void damage(ServerPlayerEntity player, double expected, String why) {
        double actual = 100 - player.getHealth();
        check(Math.abs(actual - expected) < .02, why + " dealt " + actual + " instead of " + expected);
    }

    private static void check(boolean ok, String why) {
        if (!ok) throw new AssertionError(why);
    }

    private void finish(MinecraftServer server, String result, String message) {
        done = true;
        try {
            Files.writeString(Path.of("SPACE_SHARDS_" + result + ".txt"), message + "\n");
        } catch (Exception failure) {
            throw new IllegalStateException(failure);
        }
        server.stop(false);
    }
}
