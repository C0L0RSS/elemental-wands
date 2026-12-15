package com.anton.elementalwands.counting;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Optional;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.structure.PoolStructurePiece;
import net.minecraft.structure.StructurePiecesList;
import net.minecraft.structure.StructureLiquidSettings;
import net.minecraft.structure.pool.EmptyPoolElement;
import net.minecraft.structure.pool.StructurePool;
import net.minecraft.util.BlockRotation;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.ChunkRegion;
import net.minecraft.world.Heightmap;
import net.minecraft.world.StructureWorldAccess;
import net.minecraft.world.chunk.ProtoChunk;
import net.minecraft.world.chunk.WorldChunk;
import net.minecraft.world.chunk.WrapperProtoChunk;
import net.minecraft.world.gen.StructureAccessor;
import net.minecraft.world.gen.chunk.ChunkGenerator;
import net.minecraft.world.gen.chunk.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.gen.structure.Structure;
import net.minecraft.world.gen.structure.StructureType;

/** One trade post fits entirely inside its start chunk in all four rotations. */
public final class CountingHouseStructure extends Structure {
    private static final MapCodec<CountingHouseStructure> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            configCodecBuilder(i), StructurePool.REGISTRY_CODEC.fieldOf("start_pool").forGetter(s -> s.pool)
    ).apply(i, CountingHouseStructure::new));
    public static final StructureType<CountingHouseStructure> TYPE = () -> CODEC;
    private static final BlockPos PIVOT = new BlockPos(6, 0, 7);
    static final BlockPos SCALE = new BlockPos(6, 3, 6);
    static final BlockPos DOORSTEP = new BlockPos(6, 2, 13);
    /**
     * The mod's other structures, whose blocks a house's template would cut into: it writes air through its whole
     * interior. The structure set keeps houses clear of villages; a set allows only that one exclusion.
     */
    private static final List<Identifier> NEIGHBOURS = List.of(Identifier.of("elementalwands", "guardian_church"),
            Identifier.of("elementalwands", "hollow_graveyard"), Identifier.of("elementalwands", "wild_spring"));
    private static final int CLEAR_CHUNKS = 3;
    private final RegistryEntry<StructurePool> pool;

    private CountingHouseStructure(Config config, RegistryEntry<StructurePool> pool) {
        super(config);
        this.pool = pool;
    }

    @Override
    protected Optional<StructurePosition> getStructurePosition(Context ctx) {
        var chunk = ctx.chunkPos();
        int centerX = chunk.getCenterX(), centerZ = chunk.getCenterZ();
        int floor = height(ctx, centerX, centerZ, Heightmap.Type.OCEAN_FLOOR_WG);
        for (int dx : new int[]{-6, 0, 6}) for (int dz : new int[]{-6, 0, 6}) {
            int surface = height(ctx, centerX + dx, centerZ + dz, Heightmap.Type.WORLD_SURFACE_WG);
            if (Math.abs(surface - floor) > 2 || surface != height(ctx, centerX + dx, centerZ + dz, Heightmap.Type.OCEAN_FLOOR_WG))
                return Optional.empty();
        }
        if (crowded(ctx)) return Optional.empty();
        var element = pool.value().getRandomElement(ctx.random());
        if (element == EmptyPoolElement.INSTANCE) return Optional.empty();
        var rotation = BlockRotation.random(ctx.random());
        var templates = ctx.structureTemplateManager();
        var origin = new BlockPos(centerX, floor - 1, centerZ).subtract(PIVOT.rotate(rotation));
        var bounds = element.getBoundingBox(templates, origin, rotation);
        if (bounds.getMinY() < ctx.world().getBottomY() || bounds.getMaxY() > ctx.world().getTopYInclusive())
            return Optional.empty();
        var piece = new PoolStructurePiece(templates, element, origin, 2, rotation, bounds, StructureLiquidSettings.IGNORE_WATERLOGGING);
        return Optional.of(new StructurePosition(new BlockPos(centerX, floor, centerZ), pieces -> pieces.addPiece(piece)));
    }

    /** Whether one of the mod's other structures may start within a few chunks. It asks their placement, not the world. */
    private static boolean crowded(Context ctx) {
        var sets = ctx.dynamicRegistryManager().getOrThrow(RegistryKeys.STRUCTURE_SET);
        var chunk = ctx.chunkPos();
        for (var id : NEIGHBOURS) {
            var set = sets.get(id);
            if (set == null || !(set.placement() instanceof RandomSpreadStructurePlacement spread)) continue;
            for (int dx = -CLEAR_CHUNKS; dx <= CLEAR_CHUNKS; dx++) for (int dz = -CLEAR_CHUNKS; dz <= CLEAR_CHUNKS; dz++) {
                var start = spread.getStartChunk(ctx.seed(), chunk.x + dx, chunk.z + dz);
                if (start.x == chunk.x + dx && start.z == chunk.z + dz) return true;
            }
        }
        return false;
    }

    private static int height(Context ctx, int x, int z, Heightmap.Type type) {
        return ctx.chunkGenerator().getHeightOnGround(x, z, type, ctx.world(), ctx.noiseConfig()) - 1;
    }

    /**
     * Top-layer placement comes after trees. Trim only fresh terrain inside the template, including the open
     * porch where a later repair will hang the eaves. A neighbouring chunk can send branches over the border
     * after the ruin generates, so its final pass also checks the near edge, never a loaded or saved build.
     */
    @Override
    public void postPlace(StructureWorldAccess world, StructureAccessor accessor, ChunkGenerator generator,
                          Random random, BlockBox area, ChunkPos chunkPos, StructurePiecesList pieces) {
        if (!(world instanceof ChunkRegion)) return;
        for (var piece : pieces.pieces()) {
            if (!(piece instanceof PoolStructurePiece pool)) continue;
            var box = pool.getBoundingBox();
            int cx = box.getMinX() >> 4, cz = box.getMinZ() >> 4;
            if (cx != box.getMaxX() >> 4 || cz != box.getMaxZ() >> 4) continue;
            int x0 = Math.max(area.getMinX() - 6, box.getMinX()), x1 = Math.min(area.getMaxX() + 6, box.getMaxX());
            int z0 = Math.max(area.getMinZ() - 6, box.getMinZ()), z1 = Math.min(area.getMaxZ() + 6, box.getMaxZ());
            if (x0 > x1 || z0 > z1) continue;
            var terrain = world.getChunk(cx, cz);
            if (!(terrain instanceof ProtoChunk) || terrain instanceof WrapperProtoChunk) continue;
            var frame = BlockBox.create(pool.getPos().add(new BlockPos(1, 2, 1).rotate(pool.getRotation())),
                    pool.getPos().add(new BlockPos(11, 5, 11).rotate(pool.getRotation())));
            var cursor = new BlockPos.Mutable();
            int top = Math.min(world.getTopYInclusive(), box.getMaxY() + 16);
            for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) {
                for (int y = box.getMinY() + 2; y <= top; y++) {
                    var state = terrain.getBlockState(cursor.set(x, y, z));
                    if (state.isAir()) continue;
                    if (frame.contains(cursor) && (state.isOf(Blocks.DARK_OAK_LOG) || state.isOf(Blocks.STRIPPED_DARK_OAK_LOG))) continue;
                    if (state.isIn(BlockTags.LEAVES) || state.isIn(BlockTags.LOGS) || state.isOf(Blocks.VINE))
                        world.setBlockState(cursor, Blocks.AIR.getDefaultState(), Block.NOTIFY_LISTENERS);
                }
            }
        }
    }

    /** Only the original scale can trigger repairs. A copied scale must never rebuild over another player's base. */
    static boolean ownsScale(WorldChunk chunk, BlockPos pos, BlockRotation rotation) {
        for (var start : chunk.getStructureStarts().values()) {
            if (!start.hasChildren() || !(start.getStructure() instanceof CountingHouseStructure)
                    || !(start.getChildren().getFirst() instanceof PoolStructurePiece piece)) continue;
            if (piece.getRotation() != rotation || !piece.getPos().add(SCALE.rotate(rotation)).equals(pos)) continue;
            // Every repair and every possible counter position must be inside the already loaded start chunk.
            var pivot = piece.getPos().add(PIVOT.rotate(rotation));
            return pivot.getX() == chunk.getPos().getCenterX() && pivot.getZ() == chunk.getPos().getCenterZ();
        }
        return false;
    }

    public static BlockPos arrival(PoolStructurePiece piece) {
        return piece.getPos().add(DOORSTEP.rotate(piece.getRotation()));
    }

    @Override public StructureType<?> getType() { return TYPE; }
}
