package com.anton.elementalwands.util;

import com.anton.elementalwands.world.ReadyTerrain;
import com.anton.elementalwands.arena.GuardianArenaManager;
import com.anton.elementalwands.church.GuardianChurchManager;
import com.anton.elementalwands.end.EndArena;
import com.anton.elementalwands.end.EndArenaManager;
import com.anton.elementalwands.end.EndEncounter;
import com.anton.elementalwands.entity.stone.CrackedBellBlock;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.block.AbstractCandleBlock;
import net.minecraft.block.BellBlock;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.CampfireBlock;
import net.minecraft.block.CandleBlock;
import net.minecraft.block.CandleCakeBlock;
import net.minecraft.block.entity.BellBlockEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.projectile.ProjectileEntity;
import net.minecraft.item.BoneMealItem;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.state.property.Properties;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.util.shape.VoxelShapes;
import net.minecraft.world.BlockView;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.WorldEvents;
import net.minecraft.world.event.GameEvent;

/** Small survival interactions, independent of a spell's combat and terrain mechanics. */
public final class VanillaSpellReactions {
    private VanillaSpellReactions() {}

    static boolean canReact(ServerWorld world, Entity owner) {
        return owner instanceof ServerPlayerEntity caster && caster.getEntityWorld() == world
                && caster.isAlive() && !caster.isRemoved() && !caster.isDisconnected() && !caster.isSpectator()
                && caster.canModifyBlocks() && !WandUtils.realmKeepsTerrain(world)
                && !inEndFight(world, caster.getBlockPos());
    }

    private static boolean inEndFight(ServerWorld world, BlockPos pos) {
        return EndArenaManager.keepsTerrain(world, pos)
                || EndEncounter.running() && EndArena.inFootprint(world, pos);
    }

    static boolean canModify(ServerWorld world, Entity owner, BlockPos pos) {
        return canReact(world, owner) && !world.isOutOfHeightLimit(pos) && ReadyTerrain.at(world, pos)
                && world.getWorldBorder().contains(pos) && world.canEntityModifyAt(owner, pos)
                && !world.getServer().isSpawnProtected(world, pos, (ServerPlayerEntity) owner)
                && !GuardianChurchManager.protectedBlock(world, pos)
                && !GuardianArenaManager.protectedBlock(world, pos) && !inEndFight(world, pos)
                && !TemporaryBlockManager.isRecorded(world, pos);
    }

    /** Honor the same build-protection veto as Forge Breath and Cloud Nine. */
    static boolean allowedWrite(ServerWorld world, Entity owner, BlockPos pos, BlockState state) {
        return canModify(world, owner, pos) && PlayerBlockBreakEvents.BEFORE.invoker().beforeBlockBreak(
                world, (ServerPlayerEntity) owner, pos, state, world.getBlockEntity(pos));
    }

    private static boolean canIgnite(BlockState state) {
        return CampfireBlock.canBeLit(state) || CandleBlock.canBeLit(state) || CandleCakeBlock.canBeLit(state);
    }

    public static void ignite(ServerWorld world, Entity owner, BlockPos pos) {
        if (pos == null || !ReadyTerrain.at(world, pos)) return;
        BlockState state = world.getBlockState(pos);
        if (!canIgnite(state) || !allowedWrite(world, owner, pos, state)) return;
        if (world.setBlockState(pos, state.with(Properties.LIT, true), Block.NOTIFY_ALL)) {
            world.playSound(null, pos, SoundEvents.ITEM_FLINTANDSTEEL_USE, SoundCategory.BLOCKS, 0.7f, 1.0f);
            world.emitGameEvent(owner, GameEvent.BLOCK_CHANGE, pos);
        }
    }

    public static void igniteAlong(ServerWorld world, Entity owner, Vec3d start, Vec3d end) {
        if (!canReact(world, owner) || !ReadyTerrain.along(world, start, end)) return;
        BlockHitResult hit = outline(world, owner, start, end);
        if (hit.getType() == HitResult.Type.BLOCK && visibleBlock(world, owner, start, hit.getPos(), hit.getBlockPos()))
            ignite(world, owner, hit.getBlockPos());
    }

    public static void igniteProjectile(ServerWorld world, ProjectileEntity projectile, HitResult collision) {
        BlockHitResult hit = projectileContact(world, projectile, collision);
        if (hit != null) ignite(world, projectile.getOwner(), hit.getBlockPos());
    }

    public static void gustProjectile(ServerWorld world, ProjectileEntity projectile, HitResult collision) {
        BlockHitResult hit = projectileContact(world, projectile, collision);
        if (hit != null) gust(world, projectile.getOwner(), hit);
    }

    /** Never extend the gust past a physical stop, even where a wall's outline is lower than its collider. */
    static void gustAlong(ServerWorld world, ServerPlayerEntity caster, Vec3d start, HitResult stop) {
        if (!canReact(world, caster)) return;
        BlockHitResult hit = contact(world, caster, start, stop.getPos(), stop);
        if (hit != null) gust(world, caster, hit);
    }

    private static void gust(ServerWorld world, Entity owner, BlockHitResult hit) {
        BlockPos pos = hit.getBlockPos();
        if (!ReadyTerrain.at(world, pos)) return;
        BlockState state = world.getBlockState(pos);
        if (state.isOf(Blocks.BELL) || state.getBlock() instanceof CrackedBellBlock) ringBell(world, owner, state, hit);
        else extinguish(world, owner, pos, state);
    }

    /** A passing blade and rain from a cloud put out the same exposed flames. */
    static void extinguish(ServerWorld world, Entity owner, BlockPos pos, BlockState state) {
        if (CampfireBlock.isLitCampfire(state)) {
            if (!allowedWrite(world, owner, pos, state)) return;
            if (world.setBlockState(pos, state.with(Properties.LIT, false), Block.NOTIFY_ALL)) {
                world.syncWorldEvent(null, WorldEvents.FIRE_EXTINGUISHED, pos, 0);
                CampfireBlock.extinguish(owner, world, pos, state);
            }
        } else if (AbstractCandleBlock.isLitCandle(state)) {
            if (allowedWrite(world, owner, pos, state)) AbstractCandleBlock.extinguish((ServerPlayerEntity) owner, state, world, pos);
        } else if (state.isOf(Blocks.FIRE) || state.isOf(Blocks.SOUL_FIRE)) {
            if (allowedWrite(world, owner, pos, state)
                    && world.breakBlock(pos, false, owner)) {
                world.syncWorldEvent(null, WorldEvents.FIRE_EXTINGUISHED, pos, 0);
            }
        }
    }

    public static void ringBell(ServerWorld world, Entity owner, BlockHitResult hit) {
        BlockPos pos = hit.getBlockPos();
        if (ReadyTerrain.at(world, pos)) ringBell(world, owner, world.getBlockState(pos), hit);
    }

    private static void ringBell(ServerWorld world, Entity owner, BlockState state, BlockHitResult hit) {
        BlockPos pos = hit.getBlockPos();
        if (state.getBlock() instanceof CrackedBellBlock cracked) {
            if (!world.getBlockTickScheduler().isQueued(pos, cracked) && allowedWrite(world, owner, pos, state))
                CrackedBellBlock.ringFromSpell(world, pos, (ServerPlayerEntity) owner);
        } else if (state.isOf(Blocks.BELL) && world.getBlockEntity(pos) instanceof BellBlockEntity bell
                && !bell.ringing && allowedWrite(world, owner, pos, state)) {
            ((BellBlock) state.getBlock()).ring(world, state, hit, (ServerPlayerEntity) owner, true);
        }
    }

    /** A non-solid flame or candle can react without changing where the spell collides. */
    private static BlockHitResult projectileContact(ServerWorld world, ProjectileEntity projectile, HitResult collision) {
        if (!canReact(world, projectile.getOwner())) return null;
        Vec3d start = projectile.getEntityPos();
        Vec3d end = collision.getType() == HitResult.Type.MISS ? start.add(projectile.getVelocity()) : collision.getPos();
        return contact(world, projectile, start, end, collision);
    }

    private static BlockHitResult contact(ServerWorld world, Entity source, Vec3d start, Vec3d end, HitResult collision) {
        if (!ReadyTerrain.along(world, start, end)) return null;
        BlockHitResult hit = outline(world, source, start, end);
        if (hit.getType() == HitResult.Type.BLOCK) return hit;
        return collision.getType() == HitResult.Type.BLOCK ? (BlockHitResult) collision : null;
    }

    private static BlockHitResult outline(ServerWorld world, Entity source, Vec3d start, Vec3d end) {
        return world.raycast(new RaycastContext(start, end, RaycastContext.ShapeType.OUTLINE,
                RaycastContext.FluidHandling.ANY, source) {
            @Override public VoxelShape getBlockShape(BlockState state, BlockView view, BlockPos pos) {
                // The selectable shape of a floor flame covers only its bottom pixel.
                if (state.isOf(Blocks.FIRE) || state.isOf(Blocks.SOUL_FIRE)) return VoxelShapes.fullCube();
                return super.getBlockShape(state, view, pos);
            }
        });
    }

    static boolean isCrop(Identifier id) {
        // The vanilla growth action for these plants writes only to the clicked cell.
        return id.getNamespace().equals(Identifier.DEFAULT_NAMESPACE) && switch (id.getPath()) {
            case "wheat", "carrots", "potatoes", "beetroots", "sweet_berry_bush", "cocoa" -> true;
            default -> false;
        };
    }

    private static boolean isCrop(BlockState state) {
        return isCrop(state.getBlock().getRegistryEntry().registryKey().getValue());
    }

    public static boolean fertilize(ServerWorld world, Entity owner, BlockPos pos) {
        if (!ReadyTerrain.at(world, pos)) return false;
        BlockState state = world.getBlockState(pos);
        if (!isCrop(state) || !allowedWrite(world, owner, pos, state)) return false;
        if (!BoneMealItem.useOnFertilizable(new ItemStack(Items.BONE_MEAL), world, pos)) return false;
        world.syncWorldEvent(null, WorldEvents.BONE_MEAL_USED, pos, 15);
        world.emitGameEvent(owner, GameEvent.ITEM_INTERACT_FINISH, pos);
        return true;
    }

    static boolean fertilizeInWave(ServerWorld world, Entity owner, BlockPos pos, BlockState state, Vec3d origin) {
        if (!isCrop(state)) return false;
        return visibleBlock(world, owner, origin, Vec3d.ofCenter(pos), pos) && fertilize(world, owner, pos);
    }

    /** A flame can have a selectable outline without a collider. A gate can have a taller collider than outline. */
    static boolean visibleBlock(ServerWorld world, Entity owner, Vec3d origin, Vec3d point, BlockPos target) {
        if (!ReadyTerrain.along(world, origin, point)) return false;
        BlockHitResult cover = world.raycast(new RaycastContext(origin, point,
                RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, owner));
        return cover.getType() == HitResult.Type.MISS || cover.getBlockPos().equals(target);
    }

    static void sproutGrass(ServerWorld world, Entity owner, BlockPos ground, Block[] flowers) {
        BlockPos plant = ground.up();
        if (!canModify(world, owner, ground) || !canModify(world, owner, plant) || !world.getBlockState(plant).isAir()) return;
        float roll = world.random.nextFloat();
        Block block = roll < 0.14f ? flowers[world.random.nextInt(flowers.length)]
                : roll < 0.55f ? Blocks.SHORT_GRASS : null;
        if (block != null && allowedWrite(world, owner, plant, world.getBlockState(plant)))
            world.setBlockState(plant, block.getDefaultState(), Block.NOTIFY_ALL);
    }
}
