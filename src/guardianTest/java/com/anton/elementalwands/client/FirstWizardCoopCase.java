package com.anton.elementalwands.client;

import com.anton.elementalwands.entity.firstwizard.FirstWizardEffectEntity;
import com.anton.elementalwands.entity.firstwizard.FirstWizardEntity;
import com.anton.elementalwands.entity.firstwizard.FirstWizardRules;
import com.anton.elementalwands.entity.firstwizard.spell.HollowPurpleSpell;
import com.anton.elementalwands.entity.firstwizard.spell.LeapSpell;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Function;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.GameMode;

/** Exercise the encounter's real target rotation. A passive testCombination always retains its first player. */
final class FirstWizardCoopCase {
    static final String NAME = "coop-switch";
    private static final String PARTNER = "SideStep";
    private final UUID partnerId = WizardNameplateClientSmoke.uuid(PARTNER);
    private FirstWizardEntity boss;
    private ServerPlayerEntity first, second;
    private Vec3d home, initial, locked, previous;
    private double turn, miss, afterLock;
    private boolean marked, released;
    private volatile Vec3d clientLock, clientShot;

    void start(MinecraftServer server, ServerPlayerEntity player, FirstWizardEntity copy, Vec3d centre) {
        boss = copy;
        first = player;
        home = centre;
        try {
            second = WizardNameplateClientSmoke.scripted(server, player, PARTNER, home.x - 4, home.y, home.z);
            second.changeGameMode(GameMode.SPECTATOR);
            boss.startFight(BlockPos.ofFloored(home).down(), FirstWizardRules.FLOOR_RADIUS,
                    List.of(first, second), first.getUuid());
            boss.phaseTwoNow();
        } catch (Exception failure) {
            close(server);
            throw new AssertionError("Could not stage the second player", failure);
        }
    }

    boolean active() { return boss != null && !released; }

    /** Once per server tick so frame capture stalls cannot change the speed of the moving target. */
    void tick(Function<String, FirstWizardEffectEntity> effect) {
        String move = boss.castMove();
        if (move.isEmpty()) return;
        if (move.equals(LeapSpell.KIND)) {
            FirstWizardEffectEntity mark = effect.apply(LeapSpell.KIND);
            if (marked || mark == null || mark.stage() < 1) return;
            check(mark.getEntityPos().subtract(first.getEntityPos()).horizontalLength() < .5, "Leap missed the first player's mark");
            marked = true;
            first.networkHandler.requestTeleport(home.x + 5, home.y, home.z - 25, 11, 5);
            // The original player stays eligible beside the landing. Their partner is beyond melee range.
            // At low health the finisher must now aim back across the arena, whichever follow-up rolled.
            second.changeGameMode(GameMode.SURVIVAL);
            boss.setHealth(.2f * boss.getMaxHealth());
            return;
        }
        check(marked && move.equals(HollowPurpleSpell.KIND), "expected Leap then Hollow Purple, got " + move);
        FirstWizardEffectEntity lane = effect.apply(HollowPurpleSpell.LANE_KIND);
        FirstWizardEffectEntity orb = effect.apply(HollowPurpleSpell.KIND);
        check(lane != null && orb != null, "missing lane or orb");
        Vec3d dir = lane.dir().normalize();
        Vec3d toPartner = second.getEntityPos().subtract(lane.getEntityPos()).multiply(1, 0, 1).normalize();
        check(angle(orb.dir().normalize(), dir) < .01, "orb left its lane");
        if (lane.stage() == 0) {
            if (initial == null) initial = dir;
            miss = Math.max(miss, angle(dir, toPartner));
            turn = Math.max(turn, angle(initial, dir));
            if (previous != null) check(angle(previous, dir) <= HollowPurpleSpell.TURN + .001, "aim turned too fast");
            previous = dir;
        } else {
            if (locked == null) locked = dir;
            check(angle(locked, dir) < .01, "the lane moved after lock");
            afterLock = Math.max(afterLock, angle(dir, toPartner));
            if (lane.stage() == 2 && lane.stageAge(0) >= 5) {
                released = true;
                boss.stopFight();
                return;
            }
        }
        // Walk across the aim, then sprint on the same heading through lock and release.
        double age = lane.age(0), lock = HollowPurpleSpell.TIMING.aimLock();
        double x = home.x - 4 + .15 * Math.min(age, lock) + .27 * Math.max(0, age - lock);
        second.refreshPositionAndAngles(x, home.y, home.z, 180, 0);
    }

    private static double angle(Vec3d a, Vec3d b) {
        return Math.toDegrees(Math.acos(Math.clamp(a.dotProduct(b), -1, 1)));
    }

    void client(MinecraftClient client, UUID wizard) {
        if (!(client.world.getEntity(partnerId) instanceof PlayerEntity partner) || partner.isSpectator()) return;
        for (var entity : client.world.getEntities()) {
            if (!(entity instanceof FirstWizardEffectEntity fx) || fx.isRemoved() || fx.stage() != 1) continue;
            var owner = client.world.getEntityById(fx.ownerId());
            if (owner == null || !wizard.equals(owner.getUuid())) continue;
            if (fx.kind().equals(HollowPurpleSpell.LANE_KIND)) clientLock = fx.dir().normalize();
            if (fx.kind().equals(HollowPurpleSpell.KIND)) clientShot = fx.dir().normalize();
        }
    }

    void verify(MinecraftServer server, List<String> notes, Consumer<String> fail) {
        try {
            notes.add(String.format(Locale.ROOT, "Leap to first, Purple to partner: %.1f° tracked, %.2f° max error, %.1f° clear of lock",
                    turn, miss, afterLock));
            if (!marked || !released || turn < 14 || miss > 1 || afterLock < 9)
                fail.accept("expected the lane to follow the second player until lock and then hold through release");
            if (locked == null || clientLock == null || clientShot == null
                    || angle(locked, clientLock) > .01 || angle(locked, clientShot) > .01)
                fail.accept("client did not see the partner, locked lane and launch on the server heading");
        } finally {
            close(server);
        }
        if (server.getPlayerManager().getPlayer(partnerId) != null || server.getOverworld().getEntity(partnerId) != null)
            fail.accept("scripted player remained after teardown");
    }

    /** Also called at server shutdown if a client or server assertion stops the case early. */
    void close(MinecraftServer server) {
        if (boss == null) return;
        try {
            boss.stopFight();
        } finally {
            boss = null;
            first = second = null;
            var actor = server.getPlayerManager().getPlayer(partnerId);
            if (actor != null) {
                try { ServerPlayConnectionEvents.DISCONNECT.invoker().onPlayDisconnect(actor.networkHandler, server); }
                finally { server.getPlayerManager().remove(actor); }
            }
        }
    }

    private static void check(boolean condition, String reason) {
        if (!condition) throw new AssertionError(NAME + ": " + reason);
    }
}
