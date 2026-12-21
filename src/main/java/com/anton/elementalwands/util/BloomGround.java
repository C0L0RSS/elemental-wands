package com.anton.elementalwands.util;

import com.anton.elementalwands.registry.ModSpellBlocks;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.StairsBlock;
import net.minecraft.block.enums.BlockHalf;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;

/** Both flowers occupy the cell above their support, even on the low tread of a stair. */
public final class BloomGround {
    private BloomGround() {}

    public static boolean landsOnTop(ServerWorld world, BlockHitResult hit) {
        if (hit.getSide() == Direction.UP) return true;
        // The inset riser has a tread directly in front of it, in the same block.
        // Outer walls and ceilings still send the pod down to the ground below.
        return hit.getSide().getAxis().isHorizontal() && uprightStair(world.getBlockState(hit.getBlockPos()))
                && hit.getBlockPos().equals(BlockPos.ofFloored(hit.getPos().offset(hit.getSide(), .001)));
    }

    private static boolean uprightStair(BlockState state) {
        return state.getBlock() instanceof StairsBlock && state.get(StairsBlock.HALF) == BlockHalf.BOTTOM;
    }

    static boolean supports(ServerWorld world, BlockPos floor) {
        BlockState state = world.getBlockState(floor);
        if (state.isAir() || !state.getFluidState().isEmpty() || ModSpellBlocks.isNatureGrowth(state)) return false;
        return state.isIn(BlockTags.LEAVES) || state.isSideSolidFullSquare(world, floor, Direction.UP)
                || state.isSolidBlock(world, floor) || stepDown(state) > 0;
    }

    /** How far below the block boundary a runner's feet can be on this support. */
    static double stepDown(BlockState state) {
        if (state.isOf(Blocks.DIRT_PATH) || state.isOf(Blocks.FARMLAND)) return 1.0 / 16;
        return uprightStair(state) ? .5 : 0;
    }
}
