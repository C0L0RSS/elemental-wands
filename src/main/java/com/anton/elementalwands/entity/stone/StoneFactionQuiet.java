package com.anton.elementalwands.entity.stone;

import com.anton.elementalwands.church.GuardianChurchManager;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * Where the Guardian has been beaten. Round a restored church the congregation and its Bellbacks
 * are released: no new ones gather there, and those already there stop fighting.
 */
public final class StoneFactionQuiet {
    private StoneFactionQuiet() {}

    /** Whether this spot is within the quiet radius of a restored church. */
    public static boolean released(ServerWorld world, BlockPos pos) {
        if (world.getRegistryKey() != World.OVERWORLD) return false;
        double radius = StoneFactionRules.QUIET_RADIUS;
        int reach = ((int)Math.ceil(radius) >> 4) + 2;
        int cx = pos.getX() >> 4, cz = pos.getZ() >> 4;
        for (int x = cx - reach; x <= cx + reach; x++) {
            for (int z = cz - reach; z <= cz + reach; z++) {
                for (GuardianChurchManager.Site site : GuardianChurchManager.sitesInChunk(x, z)) {
                    if (site.phase != GuardianChurchManager.Phase.RESTORED) continue;
                    BlockPos socket = site.socket();
                    double dx = socket.getX() + .5 - (pos.getX() + .5), dz = socket.getZ() + .5 - (pos.getZ() + .5);
                    if (StoneFactionRules.released(Math.sqrt(dx * dx + dz * dz))) return true;
                }
            }
        }
        return false;
    }

    /** For the faction's grounds: a church is still a ground while it lies in ruin. */
    public static boolean ruined(ServerWorld world, BlockPos centre) {
        return !released(world, centre);
    }
}
