package com.anton.elementalwands.spring;

import com.anton.elementalwands.world.ReadyTerrain;
import com.mojang.serialization.MapCodec;
import net.minecraft.block.Block;
import net.minecraft.block.BlockRenderType;
import net.minecraft.block.BlockState;
import net.minecraft.block.BlockWithEntity;
import net.minecraft.block.ShapeContext;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;

public final class SpringWellheadBlock extends BlockWithEntity {
    private static final MapCodec<SpringWellheadBlock> CODEC = createCodec(SpringWellheadBlock::new);
    private static final VoxelShape BASIN = Block.createCuboidShape(0, 0, 0, 16, 11, 16);

    public SpringWellheadBlock(Settings settings) {
        super(settings);
    }

    @Override protected MapCodec<SpringWellheadBlock> getCodec() { return CODEC; }

    @Override protected BlockRenderType getRenderType(BlockState state) { return BlockRenderType.MODEL; }

    @Override
    protected ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, BlockHitResult hit) {
        if (!world.isClient()) {
            int ripe = 0;
            for (int i = 0; i < SpringRules.CLUSTER_CAP; i++) {
                var socket = SpringWellheadEntity.clusterAt(pos, i);
                if (!ReadyTerrain.at(world, socket)) continue;
                var cluster = world.getBlockState(socket);
                if (cluster.isOf(SpringContent.CLUSTER) && cluster.get(SpringClusterBlock.STAGE) == SpringRules.RIPE) ripe++;
            }
            player.sendMessage(Text.translatable("spring.elementalwands.reading", ripe, SpringRules.CLUSTER_CAP,
                    SpringRules.CHARGE_BONUS_PERCENT, SpringRules.REACH), true);
        }
        return ActionResult.SUCCESS;
    }

    @Override
    public void randomDisplayTick(BlockState state, World world, BlockPos pos, Random random) {
        // Drops rise out of the water instead of falling back in.
        for (int i = 0; i < 3; i++) {
            double angle = random.nextDouble() * Math.PI * 2;
            world.addParticleClient(ParticleTypes.GLOW, pos.getX() + .5 + Math.cos(angle) * .22, pos.getY() + .72,
                    pos.getZ() + .5 + Math.sin(angle) * .22, 0, .025 + .035 * random.nextDouble(), 0);
        }
    }

    @Override
    protected VoxelShape getOutlineShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
        return BASIN;
    }

    @Override
    public BlockEntity createBlockEntity(BlockPos pos, BlockState state) {
        return new SpringWellheadEntity(pos, state);
    }

    @Override
    protected void onBlockAdded(BlockState state, World world, BlockPos pos, BlockState oldState, boolean notify) {
        if (!oldState.isOf(this) && world instanceof ServerWorld server) server.scheduleBlockTick(pos, this, 1);
    }

    @Override
    protected void scheduledTick(BlockState state, ServerWorld world, BlockPos pos, Random random) {
        if (world.getBlockEntity(pos) instanceof SpringWellheadEntity wellhead) wellhead.grow(world);
    }
}
