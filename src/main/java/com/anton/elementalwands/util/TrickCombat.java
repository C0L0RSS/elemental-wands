package com.anton.elementalwands.util;

import com.anton.elementalwands.data.EWAttachments;
import com.anton.elementalwands.data.WandSpells;
import com.anton.elementalwands.data.WizardAffinity;
import com.anton.elementalwands.item.AbstractWandItem;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;

/** Common eligibility and recast hints for the optional techniques. */
public final class TrickCombat {
    private TrickCombat() {}

    public static boolean active(ServerPlayerEntity player, ServerWorld world, WizardAffinity affinity) {
        return !player.isRemoved() && !player.isDisconnected() && player.getEntityWorld() == world
                && EWAttachments.getAffinity(player) == affinity && WandLoadouts.canCast(player);
    }

    /** Each spell checks its own cooldown after resolving any active recast. */
    public static boolean ready(ServerPlayerEntity player, String id) {
        var spell = WandSpells.find(id);
        var world = player.getEntityWorld();
        return spell != null && active(player, world, spell.affinity())
                && (id.equals(Starlings.ID) || !Starlings.hidden(player))
                && player.getMainHandStack().getItem() instanceof AbstractWandItem
                && !HollowPurpleChargeManager.isCharging(world, player) && !StoneChargeManager.active(player)
                && !FireLeapManager.flying(player) && !StoneTricks.burrowed(player)
                && WandProgression.owns(player, spell) && WandLoadouts.get(player).contains(id);
    }

    /** The part of a technique that reached the world, after its own range and cover checks. */
    public static void sweep(ServerPlayerEntity caster, Vec3d from, Vec3d to, double radius) {
        FireTricks.intercept(caster, from, to, radius);
        FireTricks.cut(caster, from, to, radius);
        FlowerTurretManager.cutShoulders(caster, from, to, radius);
    }

    public static DamageSource source(ServerPlayerEntity owner, String id) {
        var key = RegistryKey.of(RegistryKeys.DAMAGE_TYPE, Identifier.of("elementalwands", id));
        return new DamageSource(owner.getEntityWorld().getRegistryManager().getOrThrow(RegistryKeys.DAMAGE_TYPE)
                .getOrThrow(key), owner);
    }

    public static void hud(ServerPlayerEntity player, String id, String label, int count) {
        String text = count <= 0 ? label : label.isEmpty() ? Integer.toString(count) : label + " " + count;
        NbtCompound data = player.getAttachedOrElse(EWAttachments.SPELL_HINTS, new NbtCompound());
        if (data.getString(id, "").equals(text)) return;
        data = data.copy();
        if (text.isEmpty()) data.remove(id);
        else data.putString(id, text);
        player.setAttached(EWAttachments.SPELL_HINTS, data);
    }
}
