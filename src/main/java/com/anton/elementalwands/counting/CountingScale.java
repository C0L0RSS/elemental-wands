package com.anton.elementalwands.counting;

import com.mojang.serialization.MapCodec;
import net.minecraft.block.*;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.IntProperty;
import net.minecraft.state.property.Properties;
import net.minecraft.util.*;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.*;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.*;
import com.anton.elementalwands.registry.ModItems;

public final class CountingScale extends Block {
    public static final MapCodec<CountingScale> CODEC = createCodec(CountingScale::new);
    public static final IntProperty SHARDS = IntProperty.of("shards", 0, CountingHouseRules.COST);
    private static final VoxelShape OUTLINE = createCuboidShape(0, 0, 3, 16, 14, 13);
    public CountingScale(Settings settings) {
        super(settings);
        setDefaultState(getDefaultState().with(Properties.HORIZONTAL_FACING, Direction.NORTH).with(SHARDS, 0));
    }
    @Override protected MapCodec<CountingScale> getCodec() { return CODEC; }
    @Override protected void appendProperties(StateManager.Builder<Block, BlockState> b) { b.add(Properties.HORIZONTAL_FACING, SHARDS); }
    @Override protected BlockState rotate(BlockState state, BlockRotation r) {
        return state.with(Properties.HORIZONTAL_FACING, r.rotate(state.get(Properties.HORIZONTAL_FACING)));
    }
    @Override protected BlockState mirror(BlockState state, BlockMirror m) {
        return state.rotate(m.getRotation(state.get(Properties.HORIZONTAL_FACING)));
    }
    @Override protected VoxelShape getOutlineShape(BlockState s, BlockView w, BlockPos p, ShapeContext ctx) {
        return s.get(Properties.HORIZONTAL_FACING).getAxis() == Direction.Axis.Z ? OUTLINE : SIDE;
    }
    private static final VoxelShape SIDE = createCuboidShape(3, 0, 0, 13, 14, 16);
    @Override protected ActionResult onUseWithItem(ItemStack stack, BlockState state, World world, BlockPos pos,
            PlayerEntity player, Hand hand, BlockHitResult hit) {
        if (!stack.isOf(ModItems.SHARD)) return super.onUseWithItem(stack, state, world, pos, player, hand, hit);
        if (world instanceof ServerWorld server && !player.isSpectator() && player.isAlive())
            CountingHouseManager.offer(server, pos, state, player, stack);
        return ActionResult.SUCCESS;
    }
    @Override protected ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, BlockHitResult hit) {
        if (player.getOffHandStack().isOf(ModItems.SHARD)) return ActionResult.PASS;
        if (!world.isClient()) CountingHouseManager.hint(player, state.get(SHARDS));
        return ActionResult.SUCCESS;
    }
}
