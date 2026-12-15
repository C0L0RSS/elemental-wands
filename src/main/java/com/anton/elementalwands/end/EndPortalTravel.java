package com.anton.elementalwands.end;

import com.anton.elementalwands.arena.GuardianArenaJournal.Point;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.block.Blocks;
import net.minecraft.registry.tag.StructureTags;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.structure.StrongholdGenerator;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.World;
import net.minecraft.world.gen.structure.StrongholdStructure;

/** A visit to the actual Overworld frame, even before the eyes are installed. */
public final class EndPortalTravel {
    private EndPortalTravel() {}

    /** Null on success. Ordinary player teleport restrictions still apply. */
    public static String visit(ServerPlayerEntity player) {
        if (!player.isAlive() || EndEncounter.fighting(player) || EndArenaManager.watching(player))
            return "You cannot travel to the portal during your fight.";
        var server = player.getEntityWorld().getServer();
        ServerWorld world = server.getOverworld();
        BlockPos from = player.getEntityWorld().getRegistryKey() == World.OVERWORLD
                ? player.getBlockPos() : server.getSpawnPoint().getPos();
        BlockPos found = world.locateStructure(StructureTags.EYE_OF_ENDER_LOCATED, from, 100, false);
        if (found == null) return "No stronghold could be located in this Overworld.";
        // The locator returns the start chunk, often nowhere near the portal itself.
        for (var start : world.getStructureAccessor().getStructureStarts(new ChunkPos(found), s -> s instanceof StrongholdStructure)) {
            for (var piece : start.getChildren()) {
                if (!(piece instanceof StrongholdGenerator.PortalRoom)) continue;
                Point spot = landing(world, piece.getBoundingBox());
                if (spot == null) continue;
                if (!player.teleport(world, spot.x(), spot.y(), spot.z(), Set.of(), spot.yaw(), 12, true))
                    return "You cannot leave your current location.";
                player.setVelocity(0, 0, 0);
                player.fallDistance = 0;
                player.velocityModified = true;
                return null;
            }
        }
        return "No intact frame with safe footing was found in the nearest stronghold.";
    }

    static Point landing(ServerWorld world, BlockBox room) {
        // Check the actual twelve blocks as the room may be rotated or have been changed since generation.
        for (BlockPos c : BlockPos.iterate(room.getMinX()+2, room.getMinY(), room.getMinZ()+2,
                room.getMaxX()-2, room.getMaxY()-1, room.getMaxZ()-2)) {
            if (!frame(world, c)) continue;
            Set<BlockPos> inside = new HashSet<>();
            for (int x = -1; x <= 1; x++)
                for (int z = -1; z <= 1; z++) inside.add(c.add(x, 0, z).toImmutable());
            return EndGate.beside(world, c, inside, room);
        }
        return null;
    }

    private static boolean frame(ServerWorld world, BlockPos c) {
        for (int side : new int[] {-2, 2}) {
            for (int j = -1; j <= 1; j++) {
                if (!world.getBlockState(c.add(side, 0, j)).isOf(Blocks.END_PORTAL_FRAME)
                        || !world.getBlockState(c.add(j, 0, side)).isOf(Blocks.END_PORTAL_FRAME)) return false;
            }
        }
        return true;
    }
}
