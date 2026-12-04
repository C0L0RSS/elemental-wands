package com.anton.elementalwands.party;

import com.anton.elementalwands.arena.GuardianArenaManager;
import com.anton.elementalwands.crypt.HollowCryptManager;
import com.anton.elementalwands.hall.PyreGate;
import com.anton.elementalwands.summit.StormAerie;
import com.anton.elementalwands.summit.StormRocEncounter;
import net.minecraft.server.network.ServerPlayerEntity;

/** The first group entrance to reserve a player keeps them while its realm is loading. */
public final class BossAdmission {
    private BossAdmission() {}

    public static boolean reserved(ServerPlayerEntity player) {
        return GuardianArenaManager.enrolled(player) || HollowCryptManager.enrolled(player)
                || PyreGate.held(player.getUuid()) || StormAerie.pending(player.getUuid()) || StormRocEncounter.enrolled(player);
    }
}
