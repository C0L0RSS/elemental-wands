package com.anton.elementalwands.church;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.Heightmap;
import net.minecraft.world.biome.source.BiomeCoords;
import net.minecraft.world.gen.chunk.ChunkGenerator;
import net.minecraft.world.gen.chunk.NoiseChunkGenerator;
import net.minecraft.world.gen.noise.NoiseConfig;
import net.minecraft.world.gen.structure.Structure;

/** Scores unmodified terrain, sharing height samples across nearby placement attempts. */
public final class GuardianChurchPlacement {
    private static final int MAX_FLOOR = 180;
    private static final int MAX_DELTA = 3;
    private static final int MARGIN = 4;
    private static final int HEIGHT_STEP = 8;
    private static final int FLUID_STEP = 4;
    private static final int[][] SHIFTS = {
        {0,0}, {16,0}, {-16,0}, {0,16}, {0,-16}, {16,16}, {16,-16}, {-16,16}, {-16,-16},
        {32,0}, {-32,0}, {0,32}, {0,-32}, {32,32}, {32,-32}, {-32,32}, {-32,-32}
    };

    private GuardianChurchPlacement() {}

    /** Minecraft can predict a start and immediately generate it. Only the offset is reusable. */
    public record Fit(ChunkGenerator generator, NoiseConfig noise, int bottom, int height,
                      BlockBox bounds, BlockPos offset) {
        public boolean matches(Structure.Context context, BlockBox box) {
            return generator instanceof NoiseChunkGenerator && generator == context.chunkGenerator()
                    && noise == context.noiseConfig() && bottom == context.world().getBottomY()
                    && height == context.world().getHeight() && bounds.equals(box);
        }
    }

    public static Fit find(Structure.Context context, BlockBox bounds, BlockPos origin) {
        var survey = new Survey(context);
        int originalFloor = bounds.getMinY() + 3;
        // Vanilla checks the winner's biome after placement. Only reject the whole
        // search if no shift can fit the terrain in an allowed biome.
        boolean possible = false;
        for (int[] shift : SHIFTS) {
            var pos = origin.add(shift[0], 0, shift[1]);
            if (!survey.possibleBiome(pos, originalFloor)) continue;
            var box = bounds.offset(shift[0], 0, shift[1]);
            if (survey.possibleFloor(box) && survey.allowed(pos, pos.getY() + survey.floor(box) - originalFloor)) {
                possible = true;
                break;
            }
        }
        if (!possible) return null;

        // Score the coarse grid first. Run the denser fluid check in order of
        // preference, preserving shift order for ties and vanilla's final biome check.
        record Candidate(BlockBox box, BlockPos offset, long score) {}
        var candidates = new ArrayList<Candidate>();
        for (int[] shift : SHIFTS) {
            var box = bounds.offset(shift[0], 0, shift[1]);
            if (!survey.possibleFloor(box)) continue;
            int floor = survey.floor(box);
            long score = survey.score(box, floor);
            if (score < 0) continue;
            candidates.add(new Candidate(box, new BlockPos(shift[0], floor - originalFloor, shift[1]), score));
        }
        candidates.sort(Comparator.comparingLong(Candidate::score));
        for (var candidate : candidates) {
            if (survey.dry(candidate.box())) {
                return new Fit(context.chunkGenerator(), context.noiseConfig(), context.world().getBottomY(),
                        context.world().getHeight(), bounds.offset(0,0,0), candidate.offset());
            }
        }
        return null;
    }

    static final class Survey {
        private final Structure.Context context;
        record Sample(int height, boolean dry) {}
        private final Map<Long, Sample> samples = new HashMap<>();

        Survey(Structure.Context context) { this.context = context; }

        Sample sample(int x, int z) {
            return samples.computeIfAbsent(ChunkPos.toLong(x,z), key -> {
                var column = context.chunkGenerator().getColumnSample(x,z,context.world(),context.noiseConfig());
                // For vanilla noise the surface is the first non-air block in this
                // same column. Avoid running the generator a second time for it.
                int surface;
                if (context.chunkGenerator() instanceof NoiseChunkGenerator) {
                    surface = context.world().getTopYInclusive();
                    var matches = Heightmap.Type.WORLD_SURFACE_WG.getBlockPredicate();
                    while (surface >= context.world().getBottomY() && !matches.test(column.getState(surface))) surface--;
                } else {
                    surface = context.chunkGenerator().getHeight(x,z,Heightmap.Type.WORLD_SURFACE_WG,
                            context.world(),context.noiseConfig()) - 1;
                }
                for (int y = surface; y >= surface - 4; y--) {
                    if (!column.getState(y).getFluidState().isEmpty()) return new Sample(surface, false);
                }
                return new Sample(surface, true);
            });
        }

        int floor(BlockBox box) {
            int[] values = new int[9];
            int i = 0;
            for (int x : new int[]{box.getMinX(), (box.getMinX()+box.getMaxX())/2, box.getMaxX()})
                for (int z : new int[]{box.getMinZ(), (box.getMinZ()+box.getMaxZ())/2, box.getMaxZ()})
                    values[i++] = sample(x,z).height();
            Arrays.sort(values);
            return values[4];
        }

        boolean allowed(BlockPos pos, int y) {
            return context.biomePredicate().test(context.biomeSource().getBiome(BiomeCoords.fromBlock(pos.getX()),
                    BiomeCoords.fromBlock(y), BiomeCoords.fromBlock(pos.getZ()), context.noiseConfig().getMultiNoiseSampler()));
        }

        // Check all vertical biome cells the final origin could occupy before sampling terrain.
        boolean possibleBiome(BlockPos pos, int originalFloor) {
            int offset = pos.getY() - originalFloor;
            int bottom = context.world().getBottomY() + 4 + offset;
            for (int y = bottom & ~3; y <= MAX_FLOOR + offset; y += 4)
                if (allowed(pos,y)) return true;
            return false;
        }

        // Start at the four outer corners. A floor within three blocks of both
        // extremes is impossible when those heights differ by more than six.
        boolean possibleFloor(BlockBox box) {
            int left = box.getMinX() - MARGIN, front = box.getMinZ() - MARGIN;
            int right = box.getMaxX() + MARGIN, back = box.getMaxZ() + MARGIN;
            int min = Integer.MAX_VALUE, max = Integer.MIN_VALUE;
            for (int x : new int[]{left, right})
                for (int z : new int[]{front, back}) {
                    var point = sample(x,z);
                    if (!point.dry()) return false;
                    min = Math.min(min,point.height());
                    max = Math.max(max,point.height());
                    if (max - min > 2 * MAX_DELTA) return false;
                }
            return true;
        }

        /** Negative means reject. Lower scores require less earthwork. */
        long score(BlockBox box, int floor) {
            if (floor < context.world().getBottomY() + 4 || floor > MAX_FLOOR) return -1;
            int right = box.getMaxX() + MARGIN, back = box.getMaxZ() + MARGIN;
            long score = 0;
            // Include the far edge even when the last interval is shorter than eight blocks.
            for (int x = box.getMinX() - MARGIN; ; x = Math.min(right, x + HEIGHT_STEP)) {
                for (int z = box.getMinZ() - MARGIN; ; z = Math.min(back, z + HEIGHT_STEP)) {
                    var point = sample(x,z);
                    int delta = point.height() - floor;
                    if (!point.dry() || Math.abs(delta) > MAX_DELTA) return -1;
                    // Cutting high ground is costlier than a small supported foundation.
                    score += (long)delta * delta * (delta > 0 ? 3 : 1);
                    if (z == back) break;
                }
                if (x == right) break;
            }
            return score;
        }

        boolean dry(BlockBox box) {
            for (int x = box.getMinX() - MARGIN; x <= box.getMaxX() + MARGIN; x += FLUID_STEP)
                for (int z = box.getMinZ() - MARGIN; z <= box.getMaxZ() + MARGIN; z += FLUID_STEP)
                    if (!sample(x,z).dry()) return false;
            return true;
        }
    }

    public static boolean suitable(Structure.Context context, BlockBox box) {
        var survey = new Survey(context);
        return survey.score(box, box.getMinY() + 3) >= 0 && survey.dry(box);
    }
}
