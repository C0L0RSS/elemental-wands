package com.anton.elementalwands.spring;

import com.anton.elementalwands.world.ReadyTerrain;
import java.util.Arrays;
import java.util.List;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.storage.ReadView;
import net.minecraft.storage.WriteView;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;

/** The three growth clocks survive unloading. The cluster cells always share the wellhead's chunk. */
public final class SpringWellheadEntity extends BlockEntity {
    private static final List<Direction> SOCKETS = List.of(Direction.WEST, Direction.NORTH, Direction.EAST);
    private static final int GROWTH_CHECK_INTERVAL = 40;
    private static final long INACTIVE = -1;
    private final long[] growth = new long[SpringRules.CLUSTER_CAP];

    public SpringWellheadEntity(BlockPos pos, BlockState state) {
        super(SpringContent.WELLHEAD_ENTITY, pos, state);
        Arrays.fill(growth, INACTIVE);
    }

    public static BlockPos clusterAt(BlockPos wellhead, int index) {
        return wellhead.offset(SOCKETS.get(index));
    }

    static void clusterRemoved(ServerWorld world, BlockPos cluster, boolean ripe) {
        for (int i = 0; i < SOCKETS.size(); i++) {
            BlockPos candidate = cluster.offset(SOCKETS.get(i).getOpposite());
            var chunk = world.getChunkManager().getWorldChunk(candidate.getX() >> 4, candidate.getZ() >> 4);
            if (chunk != null && chunk.getBlockEntity(candidate) instanceof SpringWellheadEntity wellhead) {
                // Someone punching a bud cannot restart the wait for everyone else.
                if (ripe || wellhead.growth[i] == INACTIVE) wellhead.setGrowth(i, world.getTime());
                world.scheduleBlockTick(candidate, SpringContent.WELLHEAD, 1);
            }
        }
    }

    /** A full spring has no ticker. Only a harvested spring schedules another check, saved with its chunk. */
    void grow(ServerWorld world) {
        long time = world.getTime();
        boolean pending = false;
        for (int i = 0; i < SOCKETS.size(); i++) {
            var socket = clusterAt(pos, i);
            if (ReadyTerrain.at(world, socket)) grow(world, socket, i, time);
            else pending = true;
            pending |= growth[i] != INACTIVE;
        }
        if (pending) world.scheduleBlockTick(pos, SpringContent.WELLHEAD, GROWTH_CHECK_INTERVAL);
    }

    private void grow(ServerWorld world, BlockPos socket, int index, long time) {
        var state = world.getBlockState(socket);
        boolean cluster = state.isOf(SpringContent.CLUSTER);
        if (cluster && state.get(SpringClusterBlock.STAGE) == SpringRules.RIPE) {
            setGrowth(index, INACTIVE);
            return;
        }
        if (growth[index] == INACTIVE || growth[index] > time) setGrowth(index, time);
        if (!cluster && !state.isAir()) return;
        // Wait for a flat stone ledge. Player blocks and fluid in the cell are left alone.
        BlockPos below = socket.down();
        if (!world.getBlockState(below).isSideSolidFullSquare(world, below, Direction.UP)) return;
        int stage = SpringRules.growthStage(time - growth[index]);
        if (!cluster || stage > state.get(SpringClusterBlock.STAGE)) {
            if (world.setBlockState(socket, SpringContent.CLUSTER.getDefaultState().with(SpringClusterBlock.STAGE, stage),
                    Block.NOTIFY_ALL) && stage == SpringRules.RIPE) setGrowth(index, INACTIVE);
        }
    }

    private void setGrowth(int index, long start) {
        if (growth[index] == start) return;
        growth[index] = start;
        markDirty();
    }

    @Override
    protected void readData(ReadView view) {
        super.readData(view);
        for (int i = 0; i < growth.length; i++) growth[i] = view.getLong("Growth" + i, INACTIVE);
    }

    @Override
    protected void writeData(WriteView view) {
        super.writeData(view);
        for (int i = 0; i < growth.length; i++) {
            if (growth[i] != INACTIVE) view.putLong("Growth" + i, growth[i]);
        }
    }
}
