package com.anton.elementalwands.mixin;

import com.anton.elementalwands.church.GuardianChurchPlacement;
import com.anton.elementalwands.church.GuardianChurchTerrain;
import com.mojang.datafixers.util.Either;
import java.util.Optional;
import net.minecraft.structure.PoolStructurePiece;
import net.minecraft.structure.StructurePiecesList;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.StructureWorldAccess;
import net.minecraft.world.gen.StructureAccessor;
import net.minecraft.world.gen.chunk.ChunkGenerator;
import net.minecraft.world.gen.structure.JigsawStructure;
import net.minecraft.world.gen.structure.Structure;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(JigsawStructure.class)
public abstract class GuardianChurchPlacementMixin extends Structure {
    protected GuardianChurchPlacementMixin(Config config) { super(config); }

    @Unique private volatile GuardianChurchPlacement.Fit elementalwands$lastChurch;

    @Unique private boolean elementalwands$isChurch() {
        return ((JigsawStructure)(Object)this).getStartPool().getKey()
                .map(k -> k.getValue().equals(Identifier.of("elementalwands","guardian_church"))).orElse(false);
    }

    @Override
    public void postPlace(StructureWorldAccess world, StructureAccessor accessor, ChunkGenerator generator,
                          Random random, BlockBox box, ChunkPos chunk, StructurePiecesList pieces) {
        super.postPlace(world, accessor, generator, random, box, chunk, pieces);
        if (!elementalwands$isChurch()) return;
        for (var piece : pieces.pieces()) {
            if (piece instanceof PoolStructurePiece pool) GuardianChurchTerrain.fillFoundation(world, pool, box);
        }
    }

    @Inject(method="getStructurePosition",at=@At("RETURN"),cancellable=true)
    private void requireGentleTerrain(Structure.Context context, CallbackInfoReturnable<Optional<Structure.StructurePosition>> ci) {
        if (ci.getReturnValue().isEmpty() || !elementalwands$isChurch()) return;
        var proposed = ci.getReturnValue().get();
        var pieces = proposed.generate();
        var bounds = pieces.getBoundingBox();
        var fit = elementalwands$lastChurch;
        if (fit == null || !fit.matches(context, bounds)) {
            fit = GuardianChurchPlacement.find(context, bounds, proposed.position());
            if (fit == null) {
                ci.setReturnValue(Optional.empty());
                return;
            }
            elementalwands$lastChurch = fit;
        }
        var offset = fit.offset();
        for (var piece : pieces.toList().pieces()) piece.translate(offset.getX(), offset.getY(), offset.getZ());
        ci.setReturnValue(Optional.of(new Structure.StructurePosition(proposed.position().add(offset), Either.right(pieces))));
    }
}
