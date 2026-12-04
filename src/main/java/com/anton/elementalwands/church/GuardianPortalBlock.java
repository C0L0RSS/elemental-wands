package com.anton.elementalwands.church;

import com.anton.elementalwands.block.BossPortalBlock;
import com.mojang.serialization.MapCodec;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.IntProperty;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;

/** The fractured light in the ruined facade. The restored doorway is open masonry. */
public final class GuardianPortalBlock extends BossPortalBlock {
    private static final MapCodec<GuardianPortalBlock> CODEC = createCodec(GuardianPortalBlock::new);
    public static final int COLUMNS = 5;
    public static final IntProperty PIECE = IntProperty.of("piece", 0, COLUMNS * 6 - 1);

    public GuardianPortalBlock(Settings settings) {
        super(settings, PIECE, COLUMNS);
        setDefaultState(getDefaultState().with(FACING, Direction.NORTH).with(PIECE, 0));
    }

    @Override protected MapCodec<GuardianPortalBlock> getCodec() { return CODEC; }

    @Override
    protected void appendProperties(StateManager.Builder<Block, BlockState> builder) { builder.add(FACING, PIECE); }

    @Override
    protected void enter(ServerPlayerEntity player, BlockPos threshold, Direction facing) {
        GuardianChurchManager.enterPortal(player, threshold, facing);
    }
}
