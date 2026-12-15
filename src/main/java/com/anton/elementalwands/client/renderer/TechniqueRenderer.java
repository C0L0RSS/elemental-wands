package com.anton.elementalwands.client.renderer;

import com.anton.elementalwands.shard.ShardContent;
import com.anton.elementalwands.shard.ShardRules;
import com.anton.elementalwands.client.renderer.SpellCuboid.Shale;
import com.anton.elementalwands.entity.StoneAspectEntity;
import com.anton.elementalwands.registry.ModEntities;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.state.EntityRenderState;
import net.minecraft.client.render.state.CameraRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.RotationAxis;

/** Skipping Stone and Earthdive use the same natural stone grain and face lighting as Gathered Mass. */
public final class TechniqueRenderer extends EntityRenderer<StoneAspectEntity, TechniqueRenderer.State> {
    private static final RenderLayer STONE = RenderLayer.getEntityCutoutNoCull(
            Identifier.of("elementalwands", "textures/block/stone_spike.png"));
    private static final int SLATE = 0x83898c, SHALE = 0xced4cd, PALE = 0xfffbe8, SOIL = 0xa58467;
    private static final List<Shale> DISC = disc(), MOUND = mound();
    private static final Shale CHIP = new Shale(0,0,0,.12,.085,.15,.45,.31,.19,.34,SHALE);

    public static final class State extends EntityRenderState {
        boolean mound, powered;
        float time, clearance, facing, movement;
    }

    public TechniqueRenderer(EntityRendererFactory.Context context) { super(context); }
    @Override public State createRenderState() { return new State(); }
    @Override public void updateRenderState(StoneAspectEntity entity, State s, float delta) {
        super.updateRenderState(entity, s, delta);
        s.powered = ShardContent.powered(entity);
        s.mound = entity.getType() == ModEntities.EARTH_MOUND;
        s.time = entity.age + delta;
        var rider = s.mound ? entity.rider() : null;
        var anchor = rider == null ? entity : rider;
        var pos = anchor.getLerpedPos(delta);
        s.x = pos.x; s.y = pos.y; s.z = pos.z;
        var step = anchor.getLerpedPos(1).subtract(anchor.getLerpedPos(0));
        s.movement = (float)Math.min(1, step.horizontalLength() * 5);
        s.facing = s.movement > .1 ? (float)Math.atan2(step.x, step.z) : (float)-Math.toRadians(anchor.getYaw(delta));
        var client = MinecraftClient.getInstance();
        s.clearance = SpellViewClearance.opacity(client.options.getPerspective().isFirstPerson(),
                client.gameRenderer.getCamera().getPos().distanceTo(pos), .34);
    }

    @Override public void render(State s, MatrixStack matrices, OrderedRenderCommandQueue queue, CameraRenderState camera) {
        if (s.invisible || s.clearance <= 0) return;
        boolean mound = s.mound;
        float t = s.time, travel = s.movement;
        int light = s.light;
        matrices.push();
        float scale = s.clearance * ShardRules.visualScale(s.powered);
        matrices.scale(scale, scale, scale);
        if (mound) {
            matrices.multiply(RotationAxis.POSITIVE_Y.rotation(s.facing));
        } else {
            matrices.multiply(RotationAxis.POSITIVE_X.rotation(.24f + .14f * (float)Math.sin(t * .62)));
            matrices.multiply(RotationAxis.POSITIVE_Y.rotation(-t * .76f));
        }
        queue.submitCustom(matrices, STONE, (entry, out) -> {
            if (!mound) {
                for (var stone : DISC) stone.draw(entry, out, light, 0, 0, 0);
                return;
            }
            // Successive strata roll over the crown while the outer rubble slides back into the track.
            for (int i = 0; i < MOUND.size(); i++) {
                double phase = t * .76 - i * .94;
                float lift = (.008f + .038f * travel) * (float)Math.sin(phase);
                MOUND.get(i).draw(entry, out, light, 0, lift, .035f * travel * (float)Math.cos(phase));
            }
            if (travel > .05) for (int i = 0; i < 8; i++) {
                double u = (t * .12 + i * .379) % 1;
                float x = (i % 2 == 0 ? 1 : -1) * (float)(.28 + .32*u);
                float y = (float)(travel * (.20 + .05 * (i%3)) * 4*u*(1-u) - .07);
                CHIP.draw(entry, out, light, x, y, (float)(.04 - u * .95));
            }
        });
        if (s.powered) {
            if (mound) ShardInlay.draw(matrices, queue, .33f, .34f, .43f, .27f, 4);
            else ShardInlay.draw(matrices, queue, .27f, .075f, 0, .16f, 3);
        }
        matrices.pop();
    }

    private static List<Shale> disc() {
        var pieces = new ArrayList<Shale>();
        // A dense slate edge, two offset faces and a raised, broken pale mineral seam.
        pieces.add(new Shale(0,0,0,.78,.115,.72,0,0,0,.59,SLATE));
        for (int side : new int[]{-1,1}) {
            pieces.add(new Shale(.012,.058*side,0,.69,.079,.64,0,.18,0,.55,SHALE));
            pieces.add(new Shale(-.03,.097*side,.014,.47,.052,.47,0,-.36,0,.48,PALE));
            pieces.add(new Shale(-.055,.128*side,.032,.28,.024,.08,0,.53,0,.25,SLATE));
            pieces.add(new Shale(.101,.124*side,-.012,.105,.028,.06,0,-.45,0,.32,SLATE));
        }
        for (int i = 0; i < 5; i++) {
            double a = i * Math.PI * .4;
            pieces.add(new Shale(.349*Math.sin(a),.008,.349*Math.cos(a),.13,.105,.071,0,a,.16,.28,PALE));
        }
        return List.copyOf(pieces);
    }

    private static List<Shale> mound() {
        var pieces = new ArrayList<Shale>();
        pieces.add(new Shale(0,.042,0,1.04,.22,1.15,-.06,.12,.03,.54,SOIL));
        pieces.add(new Shale(0,.128,.06,.84,.32,.93,.08,-.15,-.06,.44,SLATE));
        // Overlapping, rearward tilted plates, with a split cap and a lighter leading edge.
        pieces.add(new Shale(.03,.238,.284,.73,.235,.46,.34,-.09,.05,.41,SHALE));
        pieces.add(new Shale(-.12,.333,.03,.49,.285,.56,.44,-.19,.17,.39,PALE));
        pieces.add(new Shale(.207,.292,.013,.31,.242,.46,.49,.15,-.21,.34,SHALE));
        pieces.add(new Shale(-.047,.26,-.253,.58,.25,.42,.49,.24,.18,.42,SHALE));
        pieces.add(new Shale(.12,.158,-.42,.46,.175,.38,.27,-.24,-.15,.39,SOIL));
        for (int sign : new int[]{-1,1}) for (int i=0; i<4; i++) {
            double a = sign*(.74 + i*.56);
            pieces.add(new Shale(.416*Math.sin(a),.124,.494*Math.cos(a),.28,.24,.26,
                    .37,a,.12*sign,.33,i%2==0?SOIL:SHALE));
        }
        return List.copyOf(pieces);
    }
}
