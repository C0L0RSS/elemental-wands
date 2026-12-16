package com.anton.elementalwands.church;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.registry.*;
import net.minecraft.registry.tag.TagKey;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.structure.PoolStructurePiece;
import net.minecraft.structure.StructurePiecesList;
import net.minecraft.structure.StructureStart;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Heightmap;
import net.minecraft.world.gen.structure.Structure;
import java.nio.file.*;

/** Fresh normal terrain: vanilla structure locator, full chunk generation, and rotated socket discovery. */
public final class GuardianChurchWorldgenSmokeMod implements ModInitializer {
    private int tick;
    private StructureStart start;
    private BlockPos anchor;
    private long locateMillis;
    public void onInitialize() {
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            try {
                if(++tick==25) {
                    var world=server.getOverworld();
                    long before = System.nanoTime();
                    server.getCommandManager().getDispatcher().execute("locate structure elementalwands:guardian_church",
                            server.getCommandSource().withPosition(new Vec3d(0,80,0)));
                    locateMillis = (System.nanoTime() - before) / 1_000_000;
                    var generator=world.getChunkManager().getChunkGenerator();
                    var tag=TagKey.of(RegistryKeys.STRUCTURE,Identifier.of("elementalwands","guardian_church"));
                    var found=world.locateStructure(tag,new BlockPos(0,80,0),100,false);
                    if(found==null) throw new AssertionError("Vanilla locate did not find a naturally scheduled church");
                    System.out.println("NATURAL CHURCH LOCATED: "+found);
                    for(int x=(found.getX()>>4)-6;x<=(found.getX()>>4)+6;x++) for(int z=(found.getZ()>>4)-6;z<=(found.getZ()>>4)+6;z++){
                        var chunk=world.getChunk(x,z);world.setChunkForced(x,z,true);
                        for(var be:chunk.getBlockEntities().values()) if(be instanceof GuardianSocketEntity) GuardianChurchManager.discover(world,be.getPos(),be.getCachedState());
                    }
                    var church = world.getRegistryManager().getOrThrow(RegistryKeys.STRUCTURE).get(tag.id());
                    start = world.getChunk(found.getX()>>4,found.getZ()>>4).getStructureStart(church);
                    if (start == null || !start.hasChildren()) throw new AssertionError("No church in located chunk");
                    var piece = (PoolStructurePiece)start.getChildren().getFirst();
                    anchor = ChurchLayout.anchor(piece);
                    var context = new Structure.Context(world.getRegistryManager(),generator,generator.getBiomeSource(),
                            world.getChunkManager().getNoiseConfig(),world.getStructureTemplateManager(),world.getSeed(),
                            new ChunkPos(found),world,biome -> true);
                    if (!GuardianChurchPlacement.suitable(context,piece.getBoundingBox()))
                        throw new AssertionError("Generated church failed its slope or fluid checks");
                    if (world.getSeed() == 12345L) {
                        compareTerrain(context);
                        if(GuardianChurchPlacement.suitable(context,new BlockBox(-528,99,-596,-496,134,-544)))throw new AssertionError("Known cliff-side footprint passed the placement filter");
                    }
                }
                if(tick==100) {
                    var world=server.getOverworld();
                    var s=GuardianChurchManager.sites().stream().filter(site -> anchor.equals(site.anchor())).findFirst()
                            .orElseThrow(() -> new AssertionError("Located structure produced no matching socket"));
                    if(s.layoutVersion!=2 || !world.getBlockState(s.socket()).isOf(com.anton.elementalwands.registry.ModBlocks.GUARDIAN_SOCKET))throw new AssertionError("Natural socket lost its version or building origin");
                    if(!world.getBlockState(s.socket()).get(GuardianSocketBlock.PEDESTAL)
                            || !world.getBlockState(s.socket().down()).isOf(com.anton.elementalwands.registry.ModBlocks.GUARDIAN_PEDESTAL)
                            || !world.getBlockState(s.at(0,3,-4)).isOf(com.anton.elementalwands.registry.ModBlocks.GUARDIAN_CHEST_RUNE))
                        throw new AssertionError("Natural church lost pedestal support or matching rune");
                    if(world.getBlockState(s.at(0,3,-4)).get(net.minecraft.state.property.Properties.HORIZONTAL_FACING)
                            !=world.getBlockState(s.socket()).get(net.minecraft.state.property.Properties.HORIZONTAL_FACING))
                        throw new AssertionError("Natural rune and socket face different directions");
                    int untouched=0;
                    for(int x:new int[]{-14,14})for(int z:new int[]{-6,-3}) {
                        var p=s.at(x,0,z);
                        int actual=world.getTopY(net.minecraft.world.Heightmap.Type.MOTION_BLOCKING_NO_LEAVES,p.getX(),p.getZ())-1;
                        if(!world.getBlockState(new BlockPos(p.getX(),actual,p.getZ())).isIn(net.minecraft.registry.tag.BlockTags.DIRT)) {System.out.println("COURTYARD SAMPLE: "+p+" top="+actual+" block="+world.getBlockState(new BlockPos(p.getX(),actual,p.getZ())));continue;}
                        int original=world.getChunkManager().getChunkGenerator().getHeight(p.getX(),p.getZ(),net.minecraft.world.Heightmap.Type.WORLD_SURFACE_WG,world,world.getChunkManager().getNoiseConfig())-1;
                        if(actual!=original)throw new AssertionError("Natural side courtyard was flattened: "+p+" original="+original+" actual="+actual);
                        untouched++;
                    }
                    if(untouched==0)throw new AssertionError("No unobstructed natural courtyard sample found");
                    if(!world.getEntitiesByClass(com.anton.elementalwands.entity.FracturedGuardianEntity.class,new net.minecraft.util.math.Box(s.anchor()).expand(12),e -> e.isAlive()).isEmpty())throw new AssertionError("Living guardian visible before the ritual");
                    if(!s.terrainBlended)throw new AssertionError("Natural ruin did not finish terrain blending");
                    var offering=world.getBlockEntity(s.offering());
                    if(!(offering instanceof net.minecraft.block.entity.ChestBlockEntity chest) || !chest.isEmpty()) throw new AssertionError("Unexpected offering in a fresh church");
                    var portal=(GuardianPortalBlock)com.anton.elementalwands.registry.ModBlocks.GUARDIAN_PORTAL;
                    for (int x=-2; x<=2; x++) for (int y=-1; y<=4; y++) {
                        var pos=s.at(x,y,11);
                        var tile=world.getBlockState(pos);
                        if (!tile.isOf(portal) || !portal.threshold(tile,pos).equals(s.portal()))
                            throw new AssertionError("Missing or misaligned natural portal tile at "+pos);
                    }
                    for (int x : new int[]{-3,3}) {
                        if (!world.getBlockState(s.at(x,5,11)).isOf(net.minecraft.block.Blocks.STONE_BRICKS))
                            throw new AssertionError("Missing upper corner of the portal frame at x="+x);
                    }
                    if(world.getBlockState(s.at(0,-2,-5)).isAir())throw new AssertionError("Natural courtyard lacks its authored floor");
                    if(!world.getBlockState(s.at(0,2,5)).isAir())throw new AssertionError("Natural summoning area has an overhead obstruction");
                    var entry = s.at(0,-1,-9);
                    if (!world.isAir(entry) || !world.isAir(entry.up()) || !world.getBlockState(entry.down()).isOf(Blocks.POLISHED_DEEPSLATE))
                        throw new AssertionError("Church entrance obstructed or missing its path at "+entry);
                    int columns = checkFoundation(world,s);
                    Files.writeString(Path.of("WORLDGEN_PASSED.txt"),"seed="+world.getSeed()+" locate="+locateMillis+" ms entrance="+entry.toShortString()
                            +" rotation="+s.rotation+" supported="+columns+" courtyard="+untouched+" socket, portal and foundation tests passed\n");
                    System.out.println("NATURAL CHURCH PASSED: "+s.anchor()+" rotation "+s.rotation);server.stop(false);
                }
            }catch(Throwable e){e.printStackTrace();try{Files.writeString(Path.of("WORLDGEN_FAILED.txt"),e.toString());}catch(Exception ignored){}server.stop(false);}
        });
    }

    private int checkFoundation(ServerWorld world, GuardianChurchManager.Site site) {
        int columns = 0;
        for (int x=ChurchLayout.MIN_X; x<=ChurchLayout.MAX_X; x++) for (int z=ChurchLayout.MIN_Z; z<=ChurchLayout.MAX_Z; z++) {
            if (ChurchLayout.naturalCourtyard(x,z)) continue;
            var base=site.at(x,ChurchLayout.MIN_Y,z);
            if (world.isAir(base) || world.isAir(base.down()) || !world.getFluidState(base.down()).isEmpty())
                throw new AssertionError("Exposed foundation at "+base);
            columns++;
        }
        // Exercise the actual post-placement hook even when nature left no gaps in this seed.
        var gap = site.at(0,ChurchLayout.MIN_Y - 1,20);
        var yard = site.at(12,ChurchLayout.MIN_Y - 1,-3);
        var pieces = new StructurePiecesList(start.getChildren());
        for (var pos : new BlockPos[]{gap,yard}) {
            var chunk = new ChunkPos(pos);
            var box = new BlockBox(chunk.getStartX(),world.getBottomY(),chunk.getStartZ(),
                    chunk.getEndX(),world.getTopYInclusive(),chunk.getEndZ());
            var saved = java.util.List.of(world.getBlockState(pos.up()),world.getBlockState(pos),
                    world.getBlockState(pos.down()),world.getBlockState(pos.down(2)));
            try {
                world.setBlockState(pos.up(),Blocks.DIRT.getDefaultState(),Block.NOTIFY_LISTENERS);
                world.setBlockState(pos,Blocks.AIR.getDefaultState(),Block.NOTIFY_LISTENERS);
                world.setBlockState(pos.down(),Blocks.AIR.getDefaultState(),Block.NOTIFY_LISTENERS);
                world.setBlockState(pos.down(2),Blocks.STONE.getDefaultState(),Block.NOTIFY_LISTENERS);
                start.getStructure().postPlace(world,world.getStructureAccessor(),world.getChunkManager().getChunkGenerator(),
                        world.random,box,chunk,pieces);
                var expected = pos.equals(gap) ? Blocks.DIRT : Blocks.AIR;
                if (!world.getBlockState(pos).isOf(expected) || !world.getBlockState(pos.down()).isOf(expected)
                        || !world.getBlockState(pos.down(2)).isOf(Blocks.STONE))
                    throw new AssertionError("Incorrect foundation fill at "+pos);
            } finally {
                for (int i=0; i<saved.size(); i++) world.setBlockState(pos.up().down(i),saved.get(i),Block.NOTIFY_LISTENERS);
            }
        }
        return columns;
    }

    /** Compare height and fluid detection with the vanilla generator, including negative coordinates. */
    private static void compareTerrain(Structure.Context context) {
        var survey = new GuardianChurchPlacement.Survey(context);
        var generator = context.chunkGenerator();
        int dry = 0, wet = 0;
        for (int[] base : new int[][]{{-4,-4},{0,0},{-1076,128},{-532,-600},{-688,832},{-352,-656},
                {144,480},{528,-336},{-384,80},{-656,112},{784,0},{1024,-1024},{1520,2000},{-9012,7892}}) {
            for (int x = base[0]; x < base[0]+4; x++) for (int z = base[1]; z < base[1]+4; z++) {
                int surface = generator.getHeight(x,z,Heightmap.Type.WORLD_SURFACE_WG,context.world(),context.noiseConfig())-1;
                var column = generator.getColumnSample(x,z,context.world(),context.noiseConfig());
                boolean clear = true;
                for (int y = surface; y >= surface-4; y--) {
                    var block = column.getState(y);
                    if (!block.getFluidState().isEmpty()) clear = false;
                }
                var point = survey.sample(x,z);
                if (surface != point.height() || clear != point.dry()) {
                    throw new AssertionError("Church terrain differs from vanilla at "+x+", "+z);
                }
                if (clear) dry++; else wet++;
            }
        }
        if (context.seed() == 12345L && (dry == 0 || wet == 0))
            throw new AssertionError("Terrain samples must cover both dry and wet ground");
        System.out.println("CHURCH TERRAIN MATCHED VANILLA: "+dry+" dry, "+wet+" wet");
    }
}
