package com.anton.elementalwands.spring;

import com.mojang.serialization.MapCodec;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.ShapeContext;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.IntProperty;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;
import net.minecraft.world.WorldView;
import net.minecraft.world.tick.ScheduledTickView;

public final class SpringClusterBlock extends Block {
    public static final IntProperty STAGE = IntProperty.of("stage", 0, SpringRules.RIPE);
    private static final MapCodec<SpringClusterBlock> CODEC = createCodec(SpringClusterBlock::new);
    private static final VoxelShape[] SHAPES = {
            createCuboidShape(5, 0, 5, 11, 2, 11),
            createCuboidShape(4, 0, 4, 12, 6, 12),
            createCuboidShape(3, 0, 3, 13, 10, 13)
    };

    public SpringClusterBlock(Settings settings) {
        super(settings);
        setDefaultState(getDefaultState().with(STAGE, 0));
    }

    @Override protected MapCodec<SpringClusterBlock> getCodec() { return CODEC; }

    @Override
    public void randomDisplayTick(BlockState state, World world, BlockPos pos, Random random) {
        if (state.get(STAGE) == SpringRules.RIPE)
            world.addParticleClient(ParticleTypes.END_ROD, pos.getX() + .25 + random.nextDouble() * .5,
                    pos.getY() + .58, pos.getZ() + .25 + random.nextDouble() * .5, 0, .012, 0);
    }

    @Override protected void appendProperties(StateManager.Builder<Block, BlockState> builder) { builder.add(STAGE); }

    @Override
    protected VoxelShape getOutlineShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
        return SHAPES[state.get(STAGE)];
    }

    /** A cluster needs the ledge it grew on; mining the ledge breaks it as if it were mined itself. */
    @Override
    protected boolean canPlaceAt(BlockState state, WorldView world, BlockPos pos) {
        BlockPos below = pos.down();
        return world.getBlockState(below).isSideSolidFullSquare(world, below, Direction.UP);
    }

    @Override
    protected BlockState getStateForNeighborUpdate(BlockState state, WorldView world, ScheduledTickView tickView,
                                                   BlockPos pos, Direction direction, BlockPos neighborPos,
                                                   BlockState neighborState, Random random) {
        if (direction == Direction.DOWN && !canPlaceAt(state, world, pos)) return Blocks.AIR.getDefaultState();
        return super.getStateForNeighborUpdate(state, world, tickView, pos, direction, neighborPos, neighborState, random);
    }

    @Override
    protected void onStateReplaced(BlockState state, ServerWorld world, BlockPos pos, boolean moved) {
        super.onStateReplaced(state, world, pos, moved);
        SpringWellheadEntity.clusterRemoved(world, pos, state.get(STAGE) == SpringRules.RIPE);
    }
}
