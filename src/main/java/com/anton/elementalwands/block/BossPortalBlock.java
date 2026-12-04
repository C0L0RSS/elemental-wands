package com.anton.elementalwands.block;

import java.util.WeakHashMap;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.HorizontalFacingBlock;
import net.minecraft.block.ShapeContext;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityCollisionHandler;
import net.minecraft.registry.RegistryKey;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.state.property.IntProperty;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;

/** A walk-through doorway made of tiles numbered left to right from the approach, bottom row first. */
public abstract class BossPortalBlock extends HorizontalFacingBlock {
    private static final VoxelShape ACROSS_X = Block.createCuboidShape(0, 0, 7, 16, 16, 9);
    private static final VoxelShape ACROSS_Z = Block.createCuboidShape(7, 0, 0, 9, 16, 16);
    private final IntProperty piece;
    private final int columns;
    private record Contact(RegistryKey<World> world, BlockPos door, int tick) {}
    private final WeakHashMap<ServerPlayerEntity, Contact> contacts = new WeakHashMap<>();

    protected BossPortalBlock(Settings settings, IntProperty piece, int columns) {
        super(settings.noCollision().nonOpaque());
        this.piece = piece;
        this.columns = columns;
    }

    public final BlockPos threshold(BlockState state, BlockPos pos) {
        int tile = state.get(piece);
        return pos.down(tile / columns).offset(state.get(FACING).rotateYClockwise(), tile % columns - columns / 2);
    }

    private static VoxelShape panel(BlockState state) {
        return state.get(FACING).getAxis() == Direction.Axis.Z ? ACROSS_X : ACROSS_Z;
    }

    @Override
    protected VoxelShape getOutlineShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
        return panel(state);
    }

    @Override
    protected VoxelShape getInsideCollisionShape(BlockState state, BlockView world, BlockPos pos, Entity entity) {
        return panel(state);
    }

    @Override
    protected void onEntityCollision(BlockState state, World world, BlockPos pos, Entity entity, EntityCollisionHandler handler, boolean pastDue) {
        if (!(entity instanceof ServerPlayerEntity player) || !player.isAlive() || player.isSpectator() || player.getEntityWorld() != world) return;
        BlockPos door = threshold(state, pos);
        int now = player.getEntityWorld().getServer().getTicks();
        Contact last = contacts.put(player, new Contact(world.getRegistryKey(), door.toImmutable(), now));
        // Adjacent tiles and continuous contact are one crossing. A fresh approach must trigger
        // again even when a player sprints straight back from a refused gate.
        if (last == null || last.world != world.getRegistryKey() || !last.door.equals(door) || now - last.tick > 1)
            enter(player, door, state.get(FACING));
    }

    protected abstract void enter(ServerPlayerEntity player, BlockPos threshold, Direction facing);
}
