package com.anton.elementalwands.arena;

import com.anton.elementalwands.data.EWAttachments;
import com.anton.elementalwands.data.WizardAffinity;
import com.anton.elementalwands.registry.ModItems;
import com.anton.elementalwands.util.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.block.Blocks;
import net.minecraft.block.CampfireBlock;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.TntEntity;
import net.minecraft.entity.attribute.EntityAttributes;
import com.anton.elementalwands.entity.HotPotatoEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

/** Four independent lanes in a disposable world. Use real purchases, spell slots, recipes and TNT. */
public final class FireTricksSmoke implements ModInitializer {
    private static final BlockPos CAMP = new BlockPos(-23, 100, 4);
    private static final Box BLAST = new Box(-4, 96, 5, 6, 105, 16);
    private ServerPlayerEntity fire, smith, cutter, exposed, ally, serve, solo, bounce, first, second;
    private ItemEntity meat, iron, reserved, covered;
    private int tick;
    private boolean chain;
    private TntEntity tnt;

    @Override public void onInitialize() {
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            try { run(server, ++tick); }
            catch (Throwable e) {
                e.printStackTrace();
                try { Files.writeString(Path.of("FIRE_TRICKS_FAILED.txt"), "Tick " + tick + " " + e); }
                catch (Exception ignored) {}
                server.stop(false);
            }
        });
    }

    private void run(MinecraftServer server, int t) throws Exception {
        ServerWorld world = server.getOverworld();
        if (t == 12) {
            for (int x = -2; x <= 3; x++) for (int z = -1; z <= 1; z++) {
                world.getChunk(x, z);
                world.setChunkForced(x, z, true);
            }
            for (BlockPos pos : BlockPos.iterate(-29, 99, -2, 49, 99, 16))
                world.setBlockState(pos, Blocks.STONE.getDefaultState());
        }
        if (t == 30) {
            smith = actor(server, "Forge", -23.5, .5, "flamethrower");
            smith.setPitch(20);
            meat = drop(world, Items.BEEF, -23.5, 3.5);
            iron = drop(world, Items.RAW_IRON, -24.2, 4.5);
            reserved = drop(world, Items.CHICKEN, -22.8, 3.5);
            reserved.setOwner(UUID.randomUUID());
            covered = drop(world, Items.PORKCHOP, -23.5, 6.2);
            world.setBlockState(new BlockPos(-24, 100, 5), Blocks.STONE.getDefaultState());
            world.setBlockState(CAMP, Blocks.CAMPFIRE.getDefaultState().with(CampfireBlock.LIT, false));
            fire = actor(server, "Fuse", .5, .5, FireTricks.TRAIL, "flashover");
            cutter = actor(server, "Cutter", .5, 1.5);
            exposed = actor(server, "Pursuer", -.2, 11.5);
            ally = actor(server, "Friend", .5, 8.5);
            var team = server.getScoreboard().addTeam("fuse_team");
            team.setFriendlyFireAllowed(true);
            for (var player : List.of(fire, ally))
                server.getScoreboard().addScoreHolderToTeam(player.getName().getString(), team);
            world.setBlockState(new BlockPos(1, 100, 10), Blocks.TNT.getDefaultState());
            world.setBlockState(new BlockPos(2, 100, 10), Blocks.TNT.getDefaultState());
            serve = actor(server, "Serve", 24.5, .5, FireTricks.POTATO);
            solo = actor(server, "Solo", 24.5, 5.5);
            bounce = actor(server, "Bounce", 40.5, .5, FireTricks.POTATO);
            first = actor(server, "Hop1", 40.5, 4.5);
            second = actor(server, "Hop2", 44.5, 4.5);
        }
        if (t < 30) return;
        if (t == 31) {
            cast(smith, "flamethrower");
            cast(fire, FireTricks.TRAIL);
            cast(serve, FireTricks.POTATO);
            cast(bounce, FireTricks.POTATO);
            check(hint(fire, FireTricks.TRAIL).equals("IGNITE"), "Missing ignition prompt");
        }
        if (t > 31 && t <= 57) fire.setPosition(.5, 100, .5 + (t - 31) * .5);
        if (t == 38) {
            check(meat.getStack().isOf(Items.COOKED_BEEF) && meat.getStack().getCount() == 3
                    && iron.getStack().isOf(Items.IRON_INGOT) && iron.getStack().getCount() == 3,
                    "Cooking lost items or failed " + meat.getStack() + ", " + iron.getStack());
            check(reserved.getStack().isOf(Items.CHICKEN) && covered.getStack().isOf(Items.PORKCHOP), "Protected drop changed");
            check(world.getBlockState(CAMP).get(CampfireBlock.LIT), "Cold campfire");
        }
        if (t == 41) {
            fire.setPitch(35);
            cast(fire, "flashover");
        }
        if (t == 55) {
            check(solo.getHealth() == 196 && hint(serve, FireTricks.POTATO).equals("BAT"),
                    "First return missing " + solo.getHealth() + ", " + hint(serve, FireTricks.POTATO));
            check(world.getEntitiesByClass(HotPotatoEntity.class, new Box(20, 99, -2, 29, 104, 9),
                    e -> e.pops() == 1).size() == 1, "Missing first heated coal");
            cast(serve, "inferno_wave");
            check(hint(serve, FireTricks.POTATO).isEmpty(), "Fireball did not bat");
        }
        if (t == 62) {
            check(FlashoverManager.active(fire).size() == 1 && FlashoverManager.active(fire).getFirst().armed(), "No armed trap");
            FireTricks.cut(cutter, new Vec3d(-1, 100.15, 4.5), new Vec3d(2, 100.15, 4.5), .45);
            cast(fire, FireTricks.TRAIL);
            check(hint(fire, FireTricks.TRAIL).isEmpty(), "Second press didn't light the trail");
        }
        if (t == 70) {
            // Four ticks to the first player, two 12-tick fuses and five ticks between players.
            check(first.getHealth() == 196 && second.getHealth() == 195, "Hop damage " + first.getHealth() + ", " + second.getHealth());
        }
        if (t == 81) {
            check(cutter.getHealth() == 200 && exposed.getHealth() < 200,
                    "Fuse crossed cut or missed pursuer " + cutter.getHealth() + ", " + exposed.getHealth());
            check(ally.getHealth() == 200, "Allied trap damage");
            check(FlashoverManager.active(fire).isEmpty() && FlashoverManager.slotStates(fire).getFirst() > 0,
                    "Fuse did not trigger trap and start recovery");
            var primed = world.getEntitiesByClass(TntEntity.class, BLAST, e -> !e.isRemoved());
            check(primed.size() == 1 && primed.getFirst().getOwner() == fire, "TNT owner or count");
            tnt = primed.getFirst();
            check(solo.getHealth() <= 185 && hint(serve, FireTricks.POTATO).equals("BAT"),
                    "Second rally failed " + solo.getHealth() + ", " + hint(serve, FireTricks.POTATO));
            serve.setAttached(EWAttachments.AFFINITY, "STONE");
            cast(fire, FireTricks.TRAIL);
            check(hint(fire, FireTricks.TRAIL).isEmpty(), "Recast erased recovery");
        }
        if (t == 84) {
            check(hint(serve, FireTricks.POTATO).isEmpty() && world.getEntitiesByClass(HotPotatoEntity.class,
                    new Box(20, 99, -2, 29, 104, 9), e -> !e.isRemoved()).isEmpty(), "Stale coal after changing elements");
        }
        if (t > 105) {
            for (var next : world.getEntitiesByClass(TntEntity.class, BLAST.expand(3), e -> !e.isRemoved())) {
                if (next != tnt) {
                    check(fire.getUuid().equals(next.getAttached(FireTricks.POWDER_OWNER)), "TNT chain lost caster");
                    chain = true;
                }
            }
        }
        if (t == 187) {
            check(chain && tnt.isRemoved(), "TNT never chained");
            check(ally.getHealth() == 200 && fire.getHealth() == 200, "TNT ignored protection");
            Files.writeString(Path.of("FIRE_TRICKS_PASSED.txt"), "Forge recipes, count, cover, reserved drops and campfire, "
                    + "fuse, cut, recovery, Flashover, TNT chain and allies, Hot Potato hop and Fireball rally passed.\n");
            server.stop(false);
        }
    }

    private static ServerPlayerEntity actor(MinecraftServer server, String name, double x, double z, String... spells) throws Exception {
        var actor = GuardianNaveSmokeMod.player(server, UUID.randomUUID(), name, x, 100, z);
        actor.setLoaded(true);
        actor.onTeleportationDone();
        actor.setNoGravity(true);
        actor.setYaw(0);
        actor.setHeadYaw(0);
        actor.setBodyYaw(0);
        actor.setPitch(0);
        actor.getAttributeInstance(EntityAttributes.MAX_HEALTH).setBaseValue(200);
        actor.setHealth(200);
        if (spells.length > 0) {
            actor.setAttached(EWAttachments.AFFINITY, "FIRE");
            actor.setStackInHand(Hand.MAIN_HAND, new ItemStack(ModItems.FRACTURED_WAND));
            WandProgression.earn(actor, WizardAffinity.FIRE, 500L * spells.length);
            for (var id : spells) WandProgression.purchase(actor, "FIRE", id);
            check(WandProgression.flux(actor) == 0, "Wrong prices");
        }
        return actor;
    }

    private static ItemEntity drop(ServerWorld world, Item item, double x, double z) {
        var drop = new ItemEntity(world, x, 100.1, z, new ItemStack(item, 3), 0, 0, 0);
        drop.setNoGravity(true);
        world.spawnEntity(drop);
        return drop;
    }

    private static String hint(ServerPlayerEntity player, String id) {
        return player.getAttachedOrElse(EWAttachments.SPELL_HINTS, new NbtCompound()).getString(id, "");
    }

    private static void cast(ServerPlayerEntity p, String id) {
        int slot = WandLoadouts.get(p).indexOf(id);
        check(slot >= 0, "Missing spell " + id);
        WandLoadouts.cast(p, slot);
    }

    private static void check(boolean ok, String message) { if (!ok) throw new AssertionError(message); }
}
