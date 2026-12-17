package com.anton.elementalwands.church;

import com.anton.elementalwands.block.BossPortalBlock;
import com.mojang.serialization.MapCodec;
import net.minecraft.block.Block;
import net.minecraft.block.BlockEntityProvider;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.BlockEntityTicker;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.IntProperty;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.World;

/** The fractured light in the ruined facade. The restored doorway is open masonry. */
public final class GuardianPortalBlock extends BossPortalBlock implements BlockEntityProvider {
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

    // Minecraft loads a block entity for every state of a provider. Only the threshold ticks.
    @Override
    public BlockEntity createBlockEntity(BlockPos pos, BlockState state) {
        return new GuardianSocketEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(World world, BlockState state, BlockEntityType<T> type) {
        return !world.isClient() && state.get(PIECE) == COLUMNS / 2 && type == GuardianChurchManager.SOCKET_ENTITY
                ? GuardianSocketEntity::tick : null;
    }

    @Override
    protected void enter(ServerPlayerEntity player, BlockPos threshold, Direction facing) {
        GuardianChurchManager.enterPortal(player, threshold, facing);
    }
}
