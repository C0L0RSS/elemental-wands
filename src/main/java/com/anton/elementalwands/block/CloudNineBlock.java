package com.anton.elementalwands.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.ShapeContext;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.util.shape.VoxelShapes;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;

/** A shared landing surface. Jumping up through it never traps a player inside the cloud. */
public final class CloudNineBlock extends Block {
    private static final MapCodec<CloudNineBlock> CODEC = createCodec(CloudNineBlock::new);
    private static final VoxelShape TOP = createCuboidShape(0, 10, 0, 16, 16, 16);

    public CloudNineBlock(Settings settings) { super(settings); }
    @Override protected MapCodec<CloudNineBlock> getCodec() { return CODEC; }
    @Override protected VoxelShape getOutlineShape(BlockState state, BlockView world, BlockPos pos, ShapeContext ctx) {
        return TOP;
    }
    @Override protected VoxelShape getCollisionShape(BlockState state, BlockView world, BlockPos pos, ShapeContext ctx) {
        return ctx.isAbove(TOP, pos, true) ? TOP : VoxelShapes.empty();
    }
    @Override public void onLandedUpon(World world, BlockState state, BlockPos pos, Entity entity, double distance) {
        if (entity instanceof PlayerEntity) entity.fallDistance = 0;
        else super.onLandedUpon(world, state, pos, entity, distance);
    }
}
