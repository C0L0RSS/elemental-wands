package com.anton.elementalwands.church;

import com.google.gson.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.registry.Registries;
import net.minecraft.structure.PoolStructurePiece;
import net.minecraft.util.Identifier;
import net.minecraft.util.BlockRotation;
import net.minecraft.util.math.BlockPos;

/** Same authored coordinates are used by worldgen, restoration, and the offline preview. */
public final class ChurchLayout {
    public static final int MIN_X=-16, MAX_X=16, MIN_Y=-5, MAX_Y=30, MIN_Z=-10, MAX_Z=42;
    public static final int COUNT=33*36*53;
    private static Map<BlockPos,BlockState> ruin,restored,legacyRuin,legacyRestored;
    private static Map<BlockPos,BlockState> legacyDoorFrame;
    private ChurchLayout() {}
    public static Map<BlockPos,BlockState> blocks(boolean whole) {
        if (ruin==null) { ruin=read("ruined"); restored=read("restored"); }
        return whole?restored:ruin;
    }
    private static Map<BlockPos,BlockState> read(String name) {
        try (var stream=ChurchLayout.class.getResourceAsStream("/data/elementalwands/church/"+name+".json")) {
            if (stream==null) throw new IOException("Missing church layout");
            Map<BlockPos,BlockState> out=new HashMap<>();
            for (var value:JsonParser.parseReader(new InputStreamReader(stream,StandardCharsets.UTF_8)).getAsJsonArray()) {
                var a=value.getAsJsonArray(); var id=Identifier.of(a.get(3).getAsString());
                if (!Registries.BLOCK.containsId(id)) throw new IOException("Unknown church block: "+id);
                var block=Registries.BLOCK.get(id).getDefaultState();
                if(block.isOf(com.anton.elementalwands.registry.ModBlocks.GUARDIAN_SOCKET) && !name.endsWith("_legacy"))
                    block=block.with(GuardianSocketBlock.PEDESTAL,true);
                var pos=new BlockPos(a.get(0).getAsInt(),a.get(1).getAsInt(),a.get(2).getAsInt());
                if (block.isOf(com.anton.elementalwands.registry.ModBlocks.GUARDIAN_PORTAL)) {
                    int tile = (pos.getY() - PORTAL.getY()) * GuardianPortalBlock.COLUMNS + GuardianPortalBlock.COLUMNS / 2 - pos.getX();
                    block = block.with(GuardianPortalBlock.PIECE, tile);
                }
                out.put(pos,block);
            }
            return Map.copyOf(out);
        } catch (IOException e) { throw new IllegalStateException(e); }
    }
    public static boolean naturalCourtyard(int x,int z) {
        return z<9 && Math.abs(x)>3 && !(x>=-5 && x<=4 && z>=-6 && z<=0);
    }
    public static BlockState state(boolean whole,BlockPos local,BlockRotation rotation,int version) {
        if(version>=2) return state(whole,local,rotation);
        if(legacyRuin==null) { legacyRuin=read("ruined_legacy");legacyRestored=read("restored_legacy"); }
        return (whole?legacyRestored:legacyRuin).getOrDefault(local,Blocks.AIR.getDefaultState()).rotate(rotation);
    }
    static boolean matchesLegacyDoorFrame(BlockPos local, BlockRotation rotation, BlockState state) {
        if (legacyDoorFrame == null) legacyDoorFrame = read("ruined_doorway_legacy");
        var stone = legacyDoorFrame.get(local);
        return stone != null && state == stone.rotate(rotation);
    }
    public static BlockPos local(int index) {
        return new BlockPos(MIN_X+index%33,MIN_Y+(index/33)%36,MIN_Z+index/(33*36));
    }
    public static BlockPos at(BlockPos anchor,BlockRotation rotation,BlockPos local) { return anchor.add(local.rotate(rotation)); }
    /** Where /locate sends players: the entrance path, three blocks before the pedestal, open to the sky in both layouts. */
    public static final BlockPos ARRIVAL=new BlockPos(0,-1,-9);
    /** Bottom-centre tile in the ruined church door, facing the courtyard. */
    public static final BlockPos PORTAL=new BlockPos(0,-1,11);
    /** The generated template starts at the layout's minimum corner. */
    public static BlockPos anchor(PoolStructurePiece piece) {
        return piece.getPos().add(new BlockPos(-MIN_X,-MIN_Y,-MIN_Z).rotate(piece.getRotation()));
    }
    public static BlockPos arrival(PoolStructurePiece piece) {
        return at(anchor(piece),piece.getRotation(),ARRIVAL);
    }
    public static BlockState state(boolean whole,BlockPos local,BlockRotation rotation) { return blocks(whole).getOrDefault(local,Blocks.AIR.getDefaultState()).rotate(rotation); }
}
