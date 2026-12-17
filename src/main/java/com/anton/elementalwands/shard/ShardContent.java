package com.anton.elementalwands.shard;

import com.anton.elementalwands.data.EWAttachments;
import com.anton.elementalwands.data.WizardAffinity;
import com.anton.elementalwands.item.AbstractWandItem;
import com.anton.elementalwands.registry.ModItems;
import com.anton.elementalwands.registry.ModParticles;
import com.anton.elementalwands.util.SpellCastVisuals;
import com.anton.elementalwands.util.WandLoadouts;
import com.mojang.serialization.Codec;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityWorldChangeEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;

/** Server-owned pending empowerment and cast snapshots. */
public final class ShardContent {
    private record Pending(String element, long until) {}

    private static final AttachmentType<Pending> PENDING = AttachmentRegistry.create(Identifier.of("elementalwands", "shard_pending"),
            builder -> builder.syncWith(PacketCodec.tuple(
                    PacketCodecs.STRING, Pending::element, PacketCodecs.VAR_LONG, Pending::until, Pending::new),
                    AttachmentSyncPredicate.targetOnly()));
    private static final AttachmentType<Long> COOLDOWN_UNTIL = AttachmentRegistry.create(Identifier.of("elementalwands", "shard_cooldown"),
            builder -> builder.persistent(Codec.LONG).copyOnDeath());
    private static final AttachmentType<Boolean> POWERED_CAST = AttachmentRegistry.create(Identifier.of("elementalwands", "shard_powered_cast"),
            builder -> builder.persistent(Codec.BOOL).syncWith(PacketCodecs.BOOLEAN, AttachmentSyncPredicate.all()));

    public static void init() {
        ShardLoot.init();
        StoneGlints.init();
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            for (var player : server.getPlayerManager().getPlayerList()) tick(player);
        });
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (entity instanceof ServerPlayerEntity player) player.removeAttached(PENDING);
        });
        ServerEntityWorldChangeEvents.AFTER_PLAYER_CHANGE_WORLD.register((player, from, to) -> player.removeAttached(PENDING));
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> handler.player.removeAttached(PENDING));
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> restoreCooldown(handler.player, handler.player));
        ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> {
            restoreCooldown(oldPlayer, newPlayer);
            // Leaving the End makes a new player body, and attachments are copied onto it.
            newPlayer.removeAttached(PENDING);
        });
    }

    /** Clear before the next network action, even when two affinity changes arrive in the same tick. */
    public static void affinityChanged(ServerPlayerEntity player) {
        Pending pending = player.getAttached(PENDING);
        if (pending != null && !pending.element().equals(EWAttachments.getAffinity(player).name()))
            player.removeAttached(PENDING);
    }

    public static boolean waiting(PlayerEntity player) {
        return player.hasAttached(PENDING);
    }

    /** HUD only. The client interpolates the existing server deadline between world time updates. */
    public static int remainingTicks(PlayerEntity player) {
        var pending = player.getAttached(PENDING);
        return pending == null ? 0 : Math.clamp(pending.until() - player.getEntityWorld().getTime(),
                0, ShardRules.DURATION_TICKS);
    }

    static boolean arm(ServerPlayerEntity player, ItemStack stack) {
        WizardAffinity affinity = EWAttachments.getAffinity(player);
        long now = clock(player);
        if (!stack.isOf(ModItems.SHARD) || stack.isEmpty() || affinity == WizardAffinity.NONE || !WandLoadouts.canStartCast(player)
                || com.anton.elementalwands.util.Starlings.hidden(player)
                || com.anton.elementalwands.util.StoneTricks.burrowed(player)
                || ready(player, affinity, now)
                || ShardRules.waiting(now, player.getAttachedOrElse(COOLDOWN_UNTIL, 0L))
                || player.getItemCooldownManager().isCoolingDown(stack)) return false;

        player.setAttached(PENDING, new Pending(affinity.name(), now + ShardRules.DURATION_TICKS));
        player.setAttached(COOLDOWN_UNTIL, now + ShardRules.COOLDOWN_TICKS);
        player.getItemCooldownManager().set(stack, ShardRules.COOLDOWN_TICKS);
        if (!player.isCreative()) stack.decrement(1);
        activationBurst(player);
        player.getEntityWorld().playSound(null, player.getBlockPos(), SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME,
                SoundCategory.PLAYERS, 0.8f, 1.18f);
        return true;
    }

    private static void activationBurst(ServerPlayerEntity player) {
        var world = player.getEntityWorld();
        world.spawnParticles(ModParticles.SHARD_SPARK, player.getX(), player.getBodyY(.58), player.getZ(),
                30, .08, .14, .08, 1.0);

        // Reserve two rays for the lower sides of the caster’s view. A purely random sphere can
        // disappear behind the camera. A zero count sends a single particle with the given velocity.
        Vec3d look = player.getRotationVec(1);
        Vec3d right = Vec3d.fromPolar(0, player.getYaw() + 90);
        Vec3d down = look.crossProduct(right);
        for (int side = -1; side <= 1; side += 2) {
            Vec3d ray = look.add(right.multiply(side * .72)).add(down.multiply(side == 1 ? .35 : .24));
            world.spawnParticles(ModParticles.SHARD_SPARK, player.getX(), player.getEyeY() - .12, player.getZ(),
                    0, ray.x, ray.y, ray.z, 1.0);
        }
    }

    /** Called once a spell commits. The returned power belongs to that cast. */
    public static boolean spend(PlayerEntity caster, String spellId) {
        if (!(caster instanceof ServerPlayerEntity player) || !WandLoadouts.canStartCast(player)) return false;
        WizardAffinity affinity = EWAttachments.getAffinity(player);
        if (!ShardRules.empowers(spellId, affinity) || !ready(player, affinity, clock(player))) return false;
        player.removeAttached(PENDING);
        spark(player, affinity, SpellCastVisuals.burstOrigin(player), 14, ShardRules.VISUAL_SCALE, 0.18);
        return true;
    }

    /** A cast entity carries its own power independently of the owner's later casts. */
    public static void power(Entity cast, boolean powered) {
        if (powered) cast.setAttached(POWERED_CAST, true);
    }

    /** Strip a surviving flower's power without changing seeds already in flight. */
    public static void clearPower(Entity cast) {
        cast.removeAttached(POWERED_CAST);
    }

    /** Used by one-entity casts so a rejected spawn leaves the shard waiting. */
    public static boolean spawnCast(Entity cast, PlayerEntity caster, String spellId) {
        if (!(cast.getEntityWorld() instanceof ServerWorld world) || !world.spawnEntity(cast)) return false;
        power(cast, spend(caster, spellId));
        return true;
    }

    public static boolean powered(Entity cast) {
        return cast != null && cast.getAttachedOrElse(POWERED_CAST, false);
    }

    public static float visualScale(Entity cast) {
        return ShardRules.visualScale(powered(cast));
    }

    public static float power(Entity cast) {
        return ShardRules.multiplier(powered(cast));
    }

    private static void tick(ServerPlayerEntity player) {
        if (!waiting(player)) return;
        WizardAffinity affinity = EWAttachments.getAffinity(player);
        long now = clock(player);
        if (!player.isAlive() || player.isSpectator() || !ready(player, affinity, now)) {
            player.removeAttached(PENDING);
        } else if (now % 5 == 0 && WandLoadouts.canStartCast(player)
                && (player.getMainHandStack().getItem() instanceof AbstractWandItem
                    || player.getOffHandStack().getItem() instanceof AbstractWandItem)) {
            spark(player, affinity, SpellCastVisuals.wandTip(player), 3, 0.8f, 0.075);
        }
    }

    private static boolean ready(ServerPlayerEntity player, WizardAffinity affinity, long now) {
        var pending = player.getAttached(PENDING);
        return pending != null && pending.element().equals(affinity.name()) && ShardRules.waiting(now, pending.until());
    }

    private static long clock(ServerPlayerEntity player) {
        return player.getEntityWorld().getServer().getOverworld().getTime();
    }

    private static void restoreCooldown(ServerPlayerEntity oldPlayer, ServerPlayerEntity player) {
        int remaining = (int) Math.clamp(oldPlayer.getAttachedOrElse(COOLDOWN_UNTIL, 0L) - clock(player),
                0, ShardRules.COOLDOWN_TICKS);
        if (remaining > 0) player.getItemCooldownManager().set(new ItemStack(ModItems.SHARD), remaining);
    }

    private static void spark(ServerPlayerEntity player, WizardAffinity element, Vec3d at, int count, float size, double spread) {
        int color = switch (element) {
            case FIRE -> 0xFFA043;
            case WIND -> 0xD3ECFF;
            case STONE -> 0xCAB49A;
            case NATURE -> 0xADDD6F;
            case SPACE -> 0xC2A4FF;
            case NONE -> 0xFFFFFF;
        };
        player.getEntityWorld().spawnParticles(new DustParticleEffect(color, size), at.x, at.y, at.z,
                count, spread, spread, spread, 0.035);
    }

    private ShardContent() {}
}
