package com.anton.elementalwands.hall;

import com.anton.elementalwands.registry.ModSounds;
import com.anton.elementalwands.block.BossPortalBlock;
import com.mojang.serialization.MapCodec;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.sound.SoundCategory;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.BooleanProperty;
import net.minecraft.state.property.IntProperty;
import net.minecraft.state.property.Properties;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.World;

/** One tile of the Burned Gate's fire. FACING points toward the bridge. */
public final class PyreGateVeilBlock extends BossPortalBlock {
    public static final MapCodec<PyreGateVeilBlock> CODEC = createCodec(PyreGateVeilBlock::new);
    public static final BooleanProperty LIT = Properties.LIT;
    public static final IntProperty PIECE = IntProperty.of("piece", 0, PyreGateLayout.VEIL_COLS * PyreGateLayout.VEIL_ROWS - 1);

    public PyreGateVeilBlock(Settings settings) {
        super(settings, PIECE, PyreGateLayout.VEIL_COLS);
        setDefaultState(getDefaultState().with(FACING, Direction.SOUTH).with(LIT, false).with(PIECE, 0));
    }

    @Override protected MapCodec<PyreGateVeilBlock> getCodec() { return CODEC; }

    @Override
    protected void appendProperties(StateManager.Builder<Block, BlockState> builder) { builder.add(FACING, LIT, PIECE); }

    @Override
    protected void enter(ServerPlayerEntity player, BlockPos threshold, Direction facing) {
        PyreGate.enter(player, threshold, facing);
    }

    @Override
    protected void scheduledTick(BlockState state, ServerWorld world, BlockPos pos, Random random) {
        if (!state.get(LIT) || state.get(PIECE) != PyreGateLayout.VEIL_COLS / 2) return;
        if (PyreGate.active(world, pos)) world.scheduleBlockTick(pos, this, 40);
        else PyreGate.light(world, pos, state.get(FACING), false);
    }

    /** Embers drift up out of it, more of them while it blazes, and now and then it crackles. */
    @Override
    public void randomDisplayTick(BlockState state, World world, BlockPos pos, Random random) {
        boolean lit = state.get(LIT);
        if (random.nextInt(lit ? 2 : 9) != 0) return;
        boolean alongX = state.get(FACING).getAxis() == Direction.Axis.Z;
        double along = random.nextDouble(), off = .5 + (random.nextDouble() - .5) * .3;
        world.addParticleClient(lit ? ParticleTypes.FLAME : ParticleTypes.SMALL_FLAME, pos.getX() + (alongX ? along : off), pos.getY() + random.nextDouble(),
                pos.getZ() + (alongX ? off : along), 0, .02 + random.nextDouble() * .03, 0);
        if (random.nextInt(lit ? 20 : 120) == 0)
            world.playSoundClient(pos.getX() + .5, pos.getY() + .5, pos.getZ() + .5, ModSounds.WORLD_PYRE_GATE_VEIL, SoundCategory.BLOCKS,
                    lit ? 1.6f : .7f, .5f + random.nextFloat() * .3f, false);
    }
}
