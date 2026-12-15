package com.anton.elementalwands.entity.stone;

import com.anton.elementalwands.entity.StoneZombieEntity;
import com.anton.elementalwands.entity.stone.StoneFactionRules.Waker;
import com.mojang.serialization.MapCodec;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.HorizontalFacingBlock;
import net.minecraft.block.ShapeContext;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.BooleanProperty;
import net.minecraft.state.property.Properties;
import net.minecraft.util.ActionResult;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.util.shape.VoxelShapes;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;
import net.minecraft.world.block.WireOrientation;
import net.minecraft.world.event.GameEvent;
import org.jetbrains.annotations.Nullable;

/**
 * The cracked bell from the restored sanctuary: a decorative block that sits on its rim and rings,
 * off-key, when used or when it gains redstone power. Its ring wakes the petrified congregation
 * within earshot, just as a Bellback's does.
 */
public class CrackedBellBlock extends HorizontalFacingBlock {
    public static final MapCodec<CrackedBellBlock> CODEC = createCodec(CrackedBellBlock::new);
    public static final BooleanProperty POWERED = Properties.POWERED;
    private static final VoxelShape SHAPE = VoxelShapes.union(
            Block.createCuboidShape(2, 0, 2, 14, 2, 14),
            Block.createCuboidShape(3, 2, 3, 13, 7, 13),
            Block.createCuboidShape(4, 7, 4, 12, 11, 12),
            Block.createCuboidShape(6, 11, 6, 10, 14, 10));

    public CrackedBellBlock(Settings settings) {
        super(settings);
        setDefaultState(getStateManager().getDefaultState().with(FACING, net.minecraft.util.math.Direction.NORTH).with(POWERED, false));
    }

    @Override protected MapCodec<CrackedBellBlock> getCodec() { return CODEC; }

    @Override
    protected void appendProperties(StateManager.Builder<Block, BlockState> builder) {
        builder.add(FACING, POWERED);
    }

    @Override
    public @Nullable BlockState getPlacementState(ItemPlacementContext ctx) {
        return getDefaultState().with(FACING, ctx.getHorizontalPlayerFacing().getOpposite())
                .with(POWERED, ctx.getWorld().isReceivingRedstonePower(ctx.getBlockPos()));
    }

    @Override
    protected VoxelShape getOutlineShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
        return SHAPE;
    }

    @Override
    protected ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, BlockHitResult hit) {
        if (world instanceof ServerWorld server) ring(server, pos, player);
        return ActionResult.SUCCESS;
    }

    @Override
    protected void neighborUpdate(BlockState state, World world, BlockPos pos, Block source, @Nullable WireOrientation wire, boolean notify) {
        boolean powered = world.isReceivingRedstonePower(pos);
        if (powered == state.get(POWERED)) return;
        if (powered && world instanceof ServerWorld server) ring(server, pos, null);
        world.setBlockState(pos, state.with(POWERED, powered), Block.NOTIFY_ALL);
    }

    /** A fan of blades should give one double note. Hand use and redstone remain independent. */
    public static void ringFromSpell(ServerWorld world, BlockPos pos, PlayerEntity caster) {
        if (world.getBlockTickScheduler().isQueued(pos, StoneFactionContent.CRACKED_BELL)) return;
        world.scheduleBlockTick(pos, StoneFactionContent.CRACKED_BELL, 10);
        ring(world, pos, caster);
    }

    public static void ring(ServerWorld world, BlockPos pos, @Nullable PlayerEntity player) {
        Vec3d centre = Vec3d.ofCenter(pos);
        world.playSound(null, pos, SoundEvents.BLOCK_BELL_USE, SoundCategory.BLOCKS, 2f, .62f);
        world.playSound(null, pos, SoundEvents.BLOCK_BELL_USE, SoundCategory.BLOCKS, 1.3f, .67f);
        world.emitGameEvent(player, GameEvent.BLOCK_CHANGE, pos);
        StoneZombieEntity.wakeNear(world, centre, Waker.PLACED_BELL, player);
    }
}
