package com.anton.elementalwands.util;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import com.anton.elementalwands.data.*;
import com.anton.elementalwands.item.AbstractWandItem;
import com.anton.elementalwands.network.ModNetworking;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;

/** Server authority for loadouts: five free slots, any owned spell in any slot. */
public final class WandLoadouts {
    private static final Map<UUID, Integer> COMBAT_UNTIL = new HashMap<>();
    public static void init() {
        ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, base, taken, blocked) -> {
            if (entity instanceof ServerPlayerEntity p) markCombat(p);
            if (source.getAttacker() instanceof ServerPlayerEntity p) markCombat(p);
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {COMBAT_UNTIL.clear();SpellCombat.clear();});
    }
    public static List<String> get(PlayerEntity player) {
        return get(player, EWAttachments.getAffinity(player));
    }
    private static List<String> get(PlayerEntity player, WizardAffinity affinity) {
        var ids = player.getAttachedOrElse(EWAttachments.WAND_LOADOUTS, Map.of()).get(affinity.name());
        var normalized = WandSpells.reconcile(affinity, ids, WandProgression.owned(player, affinity));
        if (!normalized.equals(ids)) save(player, affinity, normalized);
        return normalized;
    }
    private static void save(PlayerEntity player, WizardAffinity affinity, List<String> ids) {
        var saved = new HashMap<>(player.getAttachedOrElse(EWAttachments.WAND_LOADOUTS, Map.of()));
        saved.put(affinity.name(), List.copyOf(ids));
        player.setAttached(EWAttachments.WAND_LOADOUTS, Map.copyOf(saved));
    }
    /** Receiving a spell may fill one slot. Reading a saved loadout never fills its gaps. */
    static void equipNewSpells(PlayerEntity player, WizardAffinity affinity, List<String> learned) {
        var current = get(player, affinity);
        var next = new java.util.ArrayList<>(current);
        for (String id : learned) {
            int slot = next.indexOf("");
            if (slot < 0) break;
            if (!next.contains(id)) next.set(slot, id);
        }
        if (!next.equals(current)) save(player, affinity, next);
    }
    public static void markCombat(ServerPlayerEntity player) {
        COMBAT_UNTIL.put(player.getUuid(), player.getEntityWorld().getServer().getTicks() + 200);
    }
    public static int combatTicks(ServerPlayerEntity player) {
        return Math.max(0, COMBAT_UNTIL.getOrDefault(player.getUuid(), 0) - player.getEntityWorld().getServer().getTicks());
    }
    public static boolean canEdit(ServerPlayerEntity player) {
        return player.isAlive() && !player.isSpectator() && !StoneChargeManager.active(player)
                && !StoneTricks.burrowed(player) && combatTicks(player) == 0
                && !HollowPurpleChargeManager.isCharging(player.getEntityWorld(), player)
                && !com.anton.elementalwands.arena.GuardianArenaManager.isParticipant(player);
    }
    public static String equip(ServerPlayerEntity player, String expectedAffinity, int slot, String id) {
        var affinity = EWAttachments.getAffinity(player);
        if (!affinity.name().equals(expectedAffinity)) return "Your affinity changed. Reopen the hub.";
        if (!(player.getMainHandStack().getItem() instanceof AbstractWandItem)) return "Hold your wand to change spells.";
        if (!canEdit(player)) return "You can change spells outside combat.";
        if (slot < 0 || slot >= WandSpells.SLOT_COUNT) return "Choose a slot from 1 to " + WandSpells.SLOT_COUNT + ".";
        var current = get(player);
        if ("".equals(id)) {
            if (affinity == WizardAffinity.NONE) return "Choose an element to change your loadout.";
            if (current.get(slot).isEmpty()) return "This slot is already empty.";
            var next = new java.util.ArrayList<>(current);
            next.set(slot, "");
            save(player, affinity, next);
            return "Cleared slot " + (slot + 1) + ".";
        }
        var spell = WandSpells.find(id);
        if (spell == null || !WandProgression.owns(player, spell)) return "Unlock this spell first.";
        var next = WandSpells.equip(affinity, current, slot, id);
        if (next.equals(current)) return "This spell is already equipped or does not fit that slot.";
        save(player, affinity, next);
        return "Equipped " + spell.name() + " in slot " + (slot + 1) + ".";
    }
    public static void cast(ServerPlayerEntity player, int slot) { cast(player, slot, true); }
    /** The same encounter gate applies to slot presses, held channels and aimed releases. */
    static boolean canCast(ServerPlayerEntity player) {
        return player.isAlive() && !player.isSpectator()
                && com.anton.elementalwands.arena.GuardianArenaManager.canCast(player)
                && !com.anton.elementalwands.entity.necromancer.NecromancerIntro.watching(player)
                && !com.anton.elementalwands.entity.necromancer.NecromancerTransformScene.watching(player)
                && !com.anton.elementalwands.entity.GuardianIntro.watching(player)
                && !com.anton.elementalwands.summit.StormRocIntro.watching(player)
                && !com.anton.elementalwands.entity.pyreking.PyreKingIntro.watching(player)
                && !com.anton.elementalwands.end.EndIntro.watching(player)
                && !com.anton.elementalwands.entity.firstwizard.FirstWizardChangeScene.watching(player);
    }
    /** Shared cast gate including states that cannot start another spell or arm a shard. */
    public static boolean canStartCast(ServerPlayerEntity player) {
        return canCast(player) && !HollowPurpleChargeManager.isCharging(player.getEntityWorld(), player)
                && !FireLeapManager.flying(player) && !StoneChargeManager.active(player);
    }

    public static void cast(ServerPlayerEntity player, int slot, boolean deliberate) {
        if (!canStartCast(player)) return;
        ServerWorld world = player.getEntityWorld();
        var stack = player.getMainHandStack();
        if (!(stack.getItem() instanceof AbstractWandItem wand)) return;
        var ids = get(player);
        if (slot < 0 || slot >= ids.size()) return;
        if (Starlings.hidden(player) && !Starlings.ID.equals(ids.get(slot))) return;
        if (StoneTricks.burrowed(player)) {
            if (deliberate && "earthdive".equals(ids.get(slot))) StoneTricks.surface(player);
            return;
        }
        if(slot==0 && GaleDaggers.active(player)) { if(deliberate)GaleDaggers.fire(player); return; }
        if(slot==0 && (SpringbloomManager.tryBreakAimed(player) || FlashoverManager.tryDisarmAimed(player)))return;
        // A fresh click on a Sentry Bloom from close up: slot 1 breaks it, slot 2 collects the owner's.
        if(deliberate && !"overripe".equals(ids.get(slot))
                && (slot==0 && FlowerTurretManager.tryBreakAimed(player) || slot==1 && FlowerTurretManager.tryCollectAimed(player)))return;
        var spell = WandSpells.find(ids.get(slot));
        if (spell==null || !WandProgression.owns(player, spell)) {
            player.sendMessage(Text.translatable("hud.elementalwands.locked"), true); return;
        }
        // Handlers key cooldowns by spell; tell them which spell this slot holds.
        AbstractWandItem.beginCast(player, spell.id());
        try {
            if (spell.id().equals("flamethrower")) { FireBuildManager.hold(player); return; }
            if (spell.id().equals("flashover")) { FlashoverManager.toss(player);return; }
            if (spell.id().equals("fire_hop")) return; // Aimed release uses FireLeapCommitPayload.
            // Fire handlers interrupt a held stream only after the new cast succeeds.
            markCombat(player);
            switch (spell.id()) {
                case "powder_trail", "hot_potato" -> { if (deliberate) FireTricks.cast(player, spell.id()); return; }
                case "orbiting_blades", "boomerang_blade", "cloud_nine" -> { if (deliberate) WindTricks.cast(player, spell.id()); return; }
                case "skipping_stone", "earthdive" -> { if (deliberate) StoneTricks.cast(player, spell.id()); return; }
                case "shoulder_bloom", "overripe", "vine_swing" -> { if (deliberate) NatureTricks.cast(player, spell.id()); return; }
                case "deja_vu" -> { if (deliberate) DejaVu.cast(player); return; }
                case "starlings" -> { if (deliberate) Starlings.cast(player); return; }
            }
            if (spell.id().equals(GravityWellManager.ID)) { if(deliberate)GravityWellManager.cast(player); return; }
            if (spell.id().equals(AstralDoubleManager.ID)) { if(deliberate)AstralDoubleManager.cast(player); return; }
            if (spell.id().equals(UpdraftManager.ID)) { if(deliberate)UpdraftManager.cast(player); return; }
            if (spell.id().equals(GaleDaggers.ID)) { if(deliberate)GaleDaggers.cast(player); return; }
            if (spell.id().equals("faultline")) { FaultlineManager.cast(player); return; }
            if (spell.id().equals("stone_charge")) { StoneChargeManager.start(player); return; }
            if (spell.id().equals("springbloom")) { SpringbloomManager.cast(player); return; }
            if (spell.id().equals("thorn_lash")) {
                com.anton.elementalwands.item.NatureAbilityHandler.castThornLash(world, player, stack); return;
            }
            switch (spell.ability()) {
                case PRIMARY -> wand.castPrimary(world, player, stack);
                case SECONDARY -> wand.castSecondary(world, player, stack);
                case ULTIMATE -> wand.castUltimate(world, player, stack);
                default -> { }
            }
        } finally { AbstractWandItem.endCast(player); }
    }
    private WandLoadouts() {}
}
