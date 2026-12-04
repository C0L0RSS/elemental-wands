package com.anton.elementalwands.hall;

import com.anton.elementalwands.registry.ModBlocks;
import com.mojang.serialization.MapCodec;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.HorizontalFacingBlock;
import net.minecraft.block.ShapeContext;
import net.minecraft.block.Blocks;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.BooleanProperty;
import net.minecraft.state.property.Properties;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.BlockView;

/** The king's crest hangs over the fire. Older gates still have it at eye level between two chains. */
public final class PyreSealBlock extends HorizontalFacingBlock {
    public static final MapCodec<PyreSealBlock> CODEC = createCodec(PyreSealBlock::new);
    public static final BooleanProperty LIT = Properties.LIT;
    private static final VoxelShape ALONG_X = Block.createCuboidShape(1, 1, 6.5, 15, 15, 9.5), ALONG_Z = Block.createCuboidShape(6.5, 1, 1, 9.5, 15, 15);

    public PyreSealBlock(Settings settings) {
        super(settings);
        setDefaultState(getDefaultState().with(FACING, Direction.SOUTH).with(LIT, false));
    }

    @Override protected MapCodec<PyreSealBlock> getCodec() { return CODEC; }

    @Override
    protected void appendProperties(StateManager.Builder<Block, BlockState> builder) { builder.add(FACING, LIT); }

    @Override
    protected VoxelShape getOutlineShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
        return state.get(FACING).getAxis() == Direction.Axis.Z ? ALONG_X : ALONG_Z;
    }

    @Override
    protected void scheduledTick(BlockState state, ServerWorld world, BlockPos pos, Random random) {
        Direction facing = state.get(FACING);
        BlockPos door = pos.down().offset(facing.getOpposite(), PyreGateLayout.VEIL_BEHIND);
        BlockState bottom = world.getBlockState(door);
        if (!bottom.isOf(ModBlocks.PYRE_GATE_VEIL)
                || bottom.get(PyreGateVeilBlock.FACING) != facing || bottom.get(PyreGateVeilBlock.PIECE) != PyreGateLayout.VEIL_COLS / 2) return;
        Direction across = facing.rotateYClockwise();
        for (int up : new int[]{0, 3})
            for (int side = -3; side <= 3; side++)
                clearLink(world, pos.up(up).offset(across, side), across.getAxis());
        for (int up = 1; up <= 7; up++) clearLink(world, pos.up(up), Direction.Axis.Y);
        BlockPos crest = door.up(PyreGateLayout.VEIL_DOWN).offset(facing, PyreGateLayout.VEIL_BEHIND);
        if (world.getBlockState(crest).isAir()) world.setBlockState(crest, state.with(LIT, false), Block.NOTIFY_LISTENERS);
        PyreGate.light(world, door, facing, PyreGate.active(world, door));
        world.removeBlock(pos, false);
    }

    private static void clearLink(ServerWorld world, BlockPos pos, Direction.Axis axis) {
        BlockState link = world.getBlockState(pos);
        if (link.isOf(Blocks.IRON_CHAIN) && link.get(Properties.AXIS) == axis) world.removeBlock(pos, false);
    }
}
