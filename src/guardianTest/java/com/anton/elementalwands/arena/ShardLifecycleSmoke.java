package com.anton.elementalwands.arena;

import com.anton.elementalwands.ElementalWandsMod;
import com.anton.elementalwands.data.EWAttachments;
import com.anton.elementalwands.data.WizardAffinity;
import com.anton.elementalwands.registry.ModItems;
import com.anton.elementalwands.shard.ShardContent;
import com.anton.elementalwands.shard.ShardRules;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.entity.Entity;
import net.minecraft.item.ItemStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Hand;
import net.minecraft.world.GameMode;
import net.minecraft.world.World;

/** Two launches of the same hosted world. The actual local player's cooldown crosses the restart. */
public final class ShardLifecycleSmoke implements ModInitializer {
    private static final boolean RESUME = Boolean.getBoolean("ew.fixture.resume");
    private static final String RECEIPT = RESUME ? "SHARD_REJOIN" : "SHARD_SAVE";
    private int age;
    private boolean done;
    private long until;

    @Override public void onInitialize() {
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (done || server.getPlayerManager().getPlayerList().isEmpty()) return;
            try {
                if (++age < 20) return;
                var player = server.getPlayerManager().getPlayerList().getFirst();
                if (RESUME) rejoin(server, player);
                else prepare(server, player);
            } catch (Throwable failure) {
                failure.printStackTrace();
                try { Files.writeString(Path.of(RECEIPT + "_FAILED.txt"), age + " " + failure); }
                catch (Exception error) { error.printStackTrace(); }
                done = true;
                server.stop(false);
            }
        });
    }

    private void prepare(MinecraftServer server, ServerPlayerEntity host) throws Exception {
        host.setAttached(EWAttachments.WELCOME_SEEN, true);
        equip(host);
        require(host.isSpectator() && !use(host), "Spectator could arm");
        host.changeGameMode(GameMode.CREATIVE);
        require(use(host) && host.getOffHandStack().getCount() == 3, "Creative consumed a shard");

        var changer = player(server, "ShardChange", 1);
        require(ElementalWandsMod.handleAffinitySet(changer.getCommandSource(), WizardAffinity.FIRE) == 1
                && ShardContent.waiting(changer), "Reselecting the same path lost a shard");
        require(ElementalWandsMod.handleAffinitySet(changer.getCommandSource(), WizardAffinity.WIND) == 1
                && !ShardContent.waiting(changer), "Changing elements kept a shard");
        require(ElementalWandsMod.handleAffinitySet(changer.getCommandSource(), WizardAffinity.FIRE) == 1
                && !ShardContent.spend(changer, "inferno_wave") && !use(changer), "Swapping back bypassed cooldown");

        var traveler = player(server, "ShardTravel", 4);
        var nether = server.getWorld(World.NETHER);
        require(nether != null && traveler.teleport(nether, 4.5, 128, 4.5, Set.of(), 0, 0, false), "Nether transfer failed");
        require(!ShardContent.waiting(traveler) && cooling(traveler) && !use(traveler), "Transfer lost the cooldown or kept power");

        var doomed = player(server, "ShardDeath", 7);
        doomed.kill(server.getOverworld());
        require(!doomed.isAlive() && !ShardContent.waiting(doomed), "Dead caster kept power");
        var handler = doomed.networkHandler;
        var reborn = server.getPlayerManager().respawnPlayer(doomed, false, Entity.RemovalReason.KILLED);
        handler.player = reborn;
        equip(reborn);
        require(!ShardContent.waiting(reborn) && cooling(reborn) && !use(reborn), "Respawn bypassed cooldown");
        require(ShardContent.waiting(host), "Another player's reset erased host power");
        until = server.getOverworld().getTime() + ShardRules.COOLDOWN_TICKS;
        Files.writeString(Path.of("SHARD_REJOIN_DEADLINE.txt"), Long.toString(until));
        finish(server, "Spectator refusal, creative use, same-tick element changes, dimension transfer and death passed.");
    }

    private void rejoin(MinecraftServer server, ServerPlayerEntity player) throws Exception {
        long now = server.getOverworld().getTime();
        if (age == 20) {
            until = Long.parseLong(Files.readString(Path.of("SHARD_REJOIN_DEADLINE.txt")));
            require(now < until && !ShardContent.waiting(player), "Lost test window or saved a pending cast");
            require(EWAttachments.getAffinity(player) == WizardAffinity.FIRE && cooling(player), "Missing saved cooldown");
            player.changeGameMode(GameMode.CREATIVE);
            player.setStackInHand(Hand.OFF_HAND, new ItemStack(ModItems.SHARD));
            // Server-side authority must hold even without the vanilla client indicator.
            var manager = player.getItemCooldownManager();
            manager.remove(manager.getGroup(player.getOffHandStack()));
        }
        if (now < until) {
            require(!use(player), "Relog bypassed cooldown with " + (until - now) + " ticks left");
            return;
        }
        require(use(player) && ShardContent.waiting(player), "Shard failed at the saved deadline");
        finish(server, "Reload dropped pending power and kept the cooldown until the exact saved world tick.");
    }

    private static ServerPlayerEntity player(MinecraftServer server, String name, int x) throws Exception {
        var player = GuardianNaveSmokeMod.player(server, UUID.randomUUID(), name, x + .5, 100, .5);
        player.setLoaded(true);
        player.onTeleportationDone();
        player.setNoGravity(true);
        equip(player);
        require(use(player) && player.getOffHandStack().getCount() == 2, "Failed to arm " + name);
        return player;
    }

    private static void equip(ServerPlayerEntity player) {
        player.setAttached(EWAttachments.AFFINITY, "FIRE");
        player.setAttached(EWAttachments.STARTER_WAND_ISSUED, true);
        player.setStackInHand(Hand.MAIN_HAND, new ItemStack(ModItems.FRACTURED_WAND));
        player.setStackInHand(Hand.OFF_HAND, new ItemStack(ModItems.SHARD, 3));
    }

    private static boolean cooling(ServerPlayerEntity player) {
        return player.getItemCooldownManager().isCoolingDown(new ItemStack(ModItems.SHARD));
    }

    private static boolean use(ServerPlayerEntity player) {
        return ModItems.SHARD.use(player.getEntityWorld(), player, Hand.OFF_HAND).isAccepted();
    }

    private void finish(MinecraftServer server, String result) throws Exception {
        done = true;
        Files.writeString(Path.of(RECEIPT + "_PASSED.txt"), result + "\n");
        server.stop(false);
    }

    private static void require(boolean condition, String why) {
        if (!condition) throw new AssertionError(why);
    }
}
