package com.anton.elementalwands.spring;

import com.anton.elementalwands.world.ReadyTerrain;
import com.mojang.serialization.MapCodec;
import java.util.Optional;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.DynamicRegistryManager;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.structure.StructureContext;
import net.minecraft.structure.StructurePiece;
import net.minecraft.structure.StructurePieceType;
import net.minecraft.structure.StructureStart;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.Heightmap;
import net.minecraft.world.StructureWorldAccess;
import net.minecraft.world.WorldView;
import net.minecraft.world.World;
import net.minecraft.world.chunk.WorldChunk;
import net.minecraft.world.gen.StructureAccessor;
import net.minecraft.world.gen.chunk.ChunkGenerator;
import net.minecraft.world.gen.chunk.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.gen.structure.Structure;
import net.minecraft.world.gen.structure.StructureType;

/** A dry surface site with a small apron, entirely within its start chunk. */
public final class WildSpringStructure extends Structure {
    private static final MapCodec<WildSpringStructure> CODEC = createCodec(WildSpringStructure::new);
    public static final StructureType<WildSpringStructure> TYPE = () -> CODEC;
    public static final StructurePieceType PIECE = (context, nbt) -> new SpringPiece(nbt);
    private static final int RADIUS = 2;
    private static final int SUPPORT_DEPTH = 3;
    private static final Identifier GRAVEYARD = Identifier.of("elementalwands", "hollow_graveyard");
    private static final int GRAVEYARD_CLEARANCE = 3;

    public WildSpringStructure(Config config) {
        super(config);
    }

    @Override public StructureType<?> getType() { return TYPE; }

    @Override
    protected Optional<StructurePosition> getStructurePosition(Context context) {
        if (nearGraveyard(context.dynamicRegistryManager(), context.seed(), context.chunkPos())) return Optional.empty();
        int x = context.chunkPos().getCenterX();
        int z = context.chunkPos().getCenterZ();
        var generator = context.chunkGenerator();
        int min = Integer.MAX_VALUE;
        int max = Integer.MIN_VALUE;
        for (int dx = -RADIUS; dx <= RADIUS; dx++) {
            for (int dz = -RADIUS; dz <= RADIUS; dz++) {
                if (!apron(dx, dz)) continue;
                int y = surface(context, x + dx, z + dz);
                if (y <= generator.getSeaLevel()) return Optional.empty();
                min = Math.min(min, y);
                max = Math.max(max, y);
                if (max - min > 1) return Optional.empty();
            }
        }
        if (max + 4 > context.world().getTopYInclusive()) return Optional.empty();
        BlockPos core = new BlockPos(x, max, z);
        return Optional.of(new StructurePosition(core, collector -> collector.addPiece(new SpringPiece(core))));
    }

    /**
     * Graveyards can shift two chunks and their template clears the ground above the floor after springs generate.
     * The structure set already excludes churches. Check each nearby graveyard placement region without loading it.
     */
    public static boolean nearGraveyard(DynamicRegistryManager registries, long seed, ChunkPos chunk) {
        var set = registries.getOrThrow(RegistryKeys.STRUCTURE_SET).get(GRAVEYARD);
        if (set == null || !(set.placement() instanceof RandomSpreadStructurePlacement spread)) return false;
        int spacing = spread.getSpacing();
        int minX = Math.floorDiv(chunk.x - GRAVEYARD_CLEARANCE, spacing);
        int maxX = Math.floorDiv(chunk.x + GRAVEYARD_CLEARANCE, spacing);
        int minZ = Math.floorDiv(chunk.z - GRAVEYARD_CLEARANCE, spacing);
        int maxZ = Math.floorDiv(chunk.z + GRAVEYARD_CLEARANCE, spacing);
        for (int x = minX; x <= maxX; x++) for (int z = minZ; z <= maxZ; z++) {
            var candidate = spread.getStartChunk(seed, x * spacing, z * spacing);
            if (chunk.getChebyshevDistance(candidate) <= GRAVEYARD_CLEARANCE) return true;
        }
        return false;
    }

    private static int surface(Context context, int x, int z) {
        return context.chunkGenerator().getHeight(x, z, Heightmap.Type.WORLD_SURFACE_WG,
                context.world(), context.noiseConfig());
    }

    private static boolean apron(int x, int z) {
        return Math.abs(x) + Math.abs(z) < 2 * RADIUS;
    }

    public static BlockPos arrival(StructureStart start) {
        BlockPos core = wellhead(start);
        return core == null ? null : core.south(RADIUS);
    }

    public static boolean hasWellhead(WorldView world, StructureStart start) {
        BlockPos core = wellhead(start);
        return core != null && ReadyTerrain.at(world, core) && world.getBlockState(core).isOf(SpringContent.WELLHEAD);
    }

    public static BlockPos wellhead(StructureStart start) {
        if (start == null || !start.hasChildren() || !(start.getChildren().getFirst() instanceof SpringPiece piece))
            return null;
        return piece.core();
    }

    /** Earlier saves had growth clocks but relied on a permanent block entity ticker. Reconnect an orphaned
     * clock once when its own chunk becomes available, without walking block entities or loading neighbors. */
    static void resumeGrowth(ServerWorld world, WorldChunk chunk) {
        if (world.getRegistryKey() != World.OVERWORLD || !chunk.hasStructureReferences()) return;
        for (var start : chunk.getStructureStarts().values()) {
            if (!(start.getStructure() instanceof WildSpringStructure)) continue;
            var core = wellhead(start);
            if (core == null || !chunk.getPos().contains(core) || !chunk.getBlockState(core).isOf(SpringContent.WELLHEAD)) continue;
            // At generation the wellhead can still be pending until the first block entity lookup.
            SpringContent.LOCATIONS.remember(core);
            if (world.getBlockTickScheduler().isQueued(core, SpringContent.WELLHEAD)) continue;
            for (int i = 0; i < SpringRules.CLUSTER_CAP; i++) {
                var pos = SpringWellheadEntity.clusterAt(core, i);
                if (!chunk.getPos().contains(pos)) continue;
                var state = chunk.getBlockState(pos);
                if (!state.isOf(SpringContent.CLUSTER) || state.get(SpringClusterBlock.STAGE) < SpringRules.RIPE) {
                    world.scheduleBlockTick(core, SpringContent.WELLHEAD, 1);
                    break;
                }
            }
        }
    }

    private static final class SpringPiece extends StructurePiece {
        SpringPiece(BlockPos core) {
            super(PIECE, 0, new BlockBox(core.getX() - RADIUS, core.getY() - SUPPORT_DEPTH, core.getZ() - RADIUS,
                    core.getX() + RADIUS, core.getY() + 1, core.getZ() + RADIUS));
        }

        SpringPiece(NbtCompound nbt) { super(PIECE, nbt); }

        BlockPos core() {
            var box = getBoundingBox();
            return new BlockPos(box.getMinX() + RADIUS, box.getMinY() + SUPPORT_DEPTH, box.getMinZ() + RADIUS);
        }

        @Override protected void writeNbt(StructureContext context, NbtCompound nbt) {}

        @Override
        public void generate(StructureWorldAccess world, StructureAccessor accessor, ChunkGenerator generator,
                             Random random, BlockBox clip, ChunkPos chunk, BlockPos pivot) {
            BlockPos core = core();
            if (!clip.contains(core) || !canBuild(world, core)) return;
            for (int x = -RADIUS; x <= RADIUS; x++) {
                for (int z = -RADIUS; z <= RADIUS; z++) {
                    if (!apron(x, z)) continue;
                    BlockPos floor = core.add(x, -1, z);
                    place(world, floor, paving(x, z));
                    for (int depth = 1; depth < SUPPORT_DEPTH && world.isAir(floor.down(depth)); depth++)
                        place(world, floor.down(depth), Blocks.COBBLESTONE);
                }
            }
            place(world, core.west(2), Blocks.MOSSY_COBBLESTONE_SLAB);
            place(world, core.north(2), Blocks.COBBLESTONE_SLAB);
            place(world, core.east(2), Blocks.STONE_BRICK_SLAB);
            place(world, core.add(-1, 0, -1), Blocks.STONE_BRICK_WALL);
            place(world, core.add(1, 0, -1), Blocks.MOSSY_STONE_BRICK_WALL);
            place(world, core, SpringContent.WELLHEAD);
            for (int i = 0; i < SpringRules.CLUSTER_CAP; i++) {
                world.setBlockState(SpringWellheadEntity.clusterAt(core, i),
                        SpringContent.CLUSTER.getDefaultState().with(SpringClusterBlock.STAGE, SpringRules.RIPE),
                        Block.NOTIFY_LISTENERS);
            }
        }

        private static boolean canBuild(StructureWorldAccess world, BlockPos core) {
            for (int x = -RADIUS; x <= RADIUS; x++) {
                for (int z = -RADIUS; z <= RADIUS; z++) {
                    if (!apron(x, z)) continue;
                    BlockPos floor = core.add(x, -1, z);
                    if (!world.isAir(floor.up()) || !world.isAir(floor.up(2))) return false;
                    BlockState ground = world.getBlockState(floor);
                    if (ground.isAir()) ground = world.getBlockState(floor.down());
                    if (!ground.isIn(BlockTags.DIRT) && !ground.isIn(BlockTags.BASE_STONE_OVERWORLD)
                            && !ground.isIn(BlockTags.SAND) && !ground.isOf(Blocks.GRAVEL)
                            && !ground.isOf(Blocks.SNOW_BLOCK)) return false;
                }
            }
            return true;
        }

        private static Block paving(int x, int z) {
            if (x == 0 && z > 0) return Blocks.CHISELED_STONE_BRICKS;
            if (Math.abs(x) + Math.abs(z) == 1) return Blocks.DARK_PRISMARINE;
            if (Math.abs(x) == 1 && z == 1) return Blocks.WAXED_WEATHERED_CUT_COPPER;
            return switch (Math.floorMod(x * 3 + z * 7, 5)) {
                case 0 -> Blocks.MOSSY_STONE_BRICKS;
                case 1, 2 -> Blocks.CRACKED_STONE_BRICKS;
                default -> Blocks.COBBLESTONE;
            };
        }

        private static void place(StructureWorldAccess world, BlockPos pos, Block block) {
            world.setBlockState(pos, block.getDefaultState(), Block.NOTIFY_LISTENERS);
        }
    }
}
