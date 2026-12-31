package com.anton.elementalwands.util;

import com.anton.elementalwands.data.EWAttachments;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Identifier;

/** Visual state only. Each manager still owns its protection and all landing decisions. */
public enum LandingCue {
    UPDRAFT, ZEPHYR, LEAP, DASH, PURPLE;

    // Vanilla can refresh an existing instance in place. Neither a later potion nor a longer
    // effect should extend the spell's cue, even if the player keeps the same affinity.
    private record SlowFall(LandingCue cue, StatusEffectInstance effect, int until) {}
    private static final AttachmentType<SlowFall> SLOW_FALL = AttachmentRegistry.create(
            Identifier.of("elementalwands", "spell_slow_fall"));

    public void grantSlowFalling(PlayerEntity caster, int ticks) {
        if (caster.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOW_FALLING, ticks, 0, false, false, true))) {
            caster.setAttached(SLOW_FALL, new SlowFall(this, caster.getStatusEffect(StatusEffects.SLOW_FALLING),
                    caster.age + ticks));
        }
    }

    /** Sample after the flight managers tick. Send only transitions, including a switch mid-flight. */
    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            for (var player : server.getPlayerManager().getPlayerList()) {
                var cue = current(player);
                if (cue == player.getAttached(EWAttachments.LANDING_CUE)) continue;
                if (cue == null) player.removeAttached(EWAttachments.LANDING_CUE);
                else player.setAttached(EWAttachments.LANDING_CUE, cue);
            }
        });
    }

    private static LandingCue current(ServerPlayerEntity player) {
        var slow = player.getAttached(SLOW_FALL);
        if (slow != null && (player.age >= slow.until || player.getStatusEffect(StatusEffects.SLOW_FALLING) != slow.effect)) {
            player.removeAttached(SLOW_FALL);
            slow = null;
        }
        if (!player.isAlive() || player.isSpectator()) return null;
        if (FireLeapManager.protectedFall(player)) return LEAP;
        if (UpdraftManager.protectedFall(player)) return UPDRAFT;
        if (ZephyrStrikeManager.isActive(player)) return ZEPHYR;
        return slow == null ? null : slow.cue;
    }
}
