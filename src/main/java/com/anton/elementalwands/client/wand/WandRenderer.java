package com.anton.elementalwands.client.wand;

import com.anton.elementalwands.client.renderer.WandBearingVisual;
import java.util.Set;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.item.model.special.SpecialModelRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemDisplayContext;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.RotationAxis;
import org.joml.Vector3f;

/** Immutable extraction data keeps held, GUI, remote-player and dropped render calls independent. */
public final class WandRenderer implements SpecialModelRenderer<WandRenderer.State> {
    public record State(int element, double seconds, com.anton.elementalwands.client.renderer.ThornbiteVisual.Snapshot bite, boolean bearingHand) {}
    private static final RenderLayer WOOD=RenderLayer.getEntitySolid(Identifier.of("elementalwands","textures/wand/wood.png"));
    private static final Identifier CORES=Identifier.of("elementalwands","textures/wand/cores.png");
    private static final int UNBOUND=WandMesh.element("NONE");
    private static final RenderLayer QUARTZ=RenderLayer.getEntityTranslucentEmissive(CORES);
    // The opaque beacon layer writes depth without applying directional light a second time
    // to the painted spell colors and WandMesh's per-face shading.
    private static final RenderLayer ELEMENTAL=RenderLayer.getBeaconBeam(CORES,false);
    private static final RenderLayer GLASS=RenderLayer.getItemEntityTranslucentCull(Identifier.of("elementalwands","textures/wand/glass.png"));
    @Override public State getData(ItemStack stack) {return new State(0,0,null,false);}
    @Override public void collectVertices(Set<Vector3f> vertices) {for(var v:WandMesh.BOUNDS)vertices.add(new Vector3f(v));}
    @Override public void render(State state,ItemDisplayContext context,MatrixStack matrices,
                                 OrderedRenderCommandQueue queue,int light,int overlay,boolean glint,int outline) {
        if(state==null)return;
        if (state.bearingHand()) WandBearingVisual.sampleTip(context, matrices);
        double t=state.seconds;int element=state.element;
        boolean gui=context==ItemDisplayContext.GUI;
        matrices.push();WandMesh.transform(matrices,gui);
        queue.submitCustom(matrices,WOOD,(entry,out)->WandMesh.wood(out,entry,light,overlay,gui));
        matrices.translate(0,WandMesh.DATA.headY(),0);
        matrices.scale(WandMesh.DATA.headScale(),WandMesh.DATA.headScale(),WandMesh.DATA.headScale());
        matrices.push();rotateCore(matrices,t);
        RenderLayer contents=element==UNBOUND?QUARTZ:ELEMENTAL;
        queue.submitCustom(matrices,contents,(entry,out)->WandMesh.core(out,entry,element,overlay));
        matrices.pop();
        for(int i=0;i<8;i++) {
            matrices.push();var p=mote(i,t);matrices.translate(p.x,p.y,p.z);
            matrices.multiply(RotationAxis.POSITIVE_X.rotation((float)(t*.2+i)));
            matrices.multiply(RotationAxis.POSITIVE_Y.rotation((float)(t*.27+i*.6)));
            matrices.multiply(RotationAxis.POSITIVE_Z.rotation((float)(t*.13)));
            queue.submitCustom(matrices,contents,(entry,out)->WandMesh.cube(out,entry,.0375f,WandMesh.COLORS[element],
                    LightmapTextureManager.MAX_LIGHT_COORDINATE,overlay,.99f,.99f,.99f,.99f,true));
            matrices.pop();
        }
        // One outward-facing shell; texture contains the rim/reflections, so no coplanar overlays.
        // The later batch guarantees all opaque contents are written before the glass blends.
        queue.getBatchingQueue(1).submitCustom(matrices,GLASS,(entry,out)->WandMesh.cube(out,entry,.89f,
                0xffffff,LightmapTextureManager.MAX_LIGHT_COORDINATE,overlay,0,0,1,1,false));
        matrices.pop();
        com.anton.elementalwands.client.renderer.ThornbiteVisual.render(state.bite(),context,matrices,queue,light);
    }
    public static void rotateCore(MatrixStack matrices,double t) {
        matrices.multiply(RotationAxis.POSITIVE_X.rotation((float)(.08*Math.sin(t*.23))));
        matrices.multiply(RotationAxis.POSITIVE_Y.rotation((float)(.18+t*.32)));
        matrices.multiply(RotationAxis.POSITIVE_Z.rotation((float)(.06*Math.sin(t*.19))));
    }
    public static Vector3f mote(int i,double t) {
        double a=i*2.399+t*(.38+i*.017);
        if(i<4)return new Vector3f((float)(Math.cos(a)*.79),(float)(.09*Math.sin(t*.5+i)),(float)(Math.sin(a)*.79));
        double r=.34+.035*Math.sin(t*.37+i);
        return new Vector3f((float)(Math.cos(a)*r),(float)((i%2==1?1:-1)*(.71+.02*Math.sin(t*.41+i))),(float)(Math.sin(a)*r));
    }
}
