package com.anton.elementalwands.client.renderer;

import com.anton.elementalwands.shard.ShardContent;
import com.anton.elementalwands.entity.GaleDaggerEntity;
import com.anton.elementalwands.util.GaleDaggers;
import net.minecraft.client.render.*;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.*;
import net.minecraft.client.render.entity.state.EntityRenderState;
import net.minecraft.client.render.state.CameraRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.RotationAxis;
import java.util.*;

/**
 * Approved stepped dagger: pearl blade, raised ridge, compact guard and wrapped handle. While prepared it builds from
 * the grip out to the tip as the block-wind curls of air spiral in (client/blockwind/DaggerFx). Local tip is -Z.
 */
public final class GaleDaggerRenderer extends EntityRenderer<GaleDaggerEntity,GaleDaggerRenderer.State> {
    private static final Identifier TEXTURE=Identifier.ofVanilla("textures/block/white_concrete.png");
    /** Forging length in ticks; DaggerFx spirals air in over the same span. */
    private static final int FORGE_TICKS=8;
    private record Box(float x,float y,float z,float w,float h,float d,int color,float order){}
    private static final List<Box> MESH=mesh();
    public static final class State extends EntityRenderState {float yaw,pitch,roll,grow=1,scale=1;}
    public GaleDaggerRenderer(EntityRendererFactory.Context context){super(context);}
    @Override public State createRenderState(){return new State();}
    @Override public void updateRenderState(GaleDaggerEntity e,State s,float delta){
        super.updateRenderState(e,s,delta);s.yaw=e.getYaw();s.pitch=e.getPitch();s.roll=0;s.grow=1;
        s.scale=ShardContent.visualScale(e);
        if(!e.fired()&&e.visualOwner() instanceof PlayerEntity p){
            var anchor=GaleDaggers.anchor(p,e.index()).add(p.getLerpedPos(delta).subtract(p.getEntityPos()));
            s.x=anchor.x;s.y=anchor.y;s.z=anchor.z;s.yaw=p.getYaw();s.pitch=0;s.roll=(e.index()-1)*10.3f;
            s.grow=Math.min(1,(e.age+delta)/FORGE_TICKS);
        }
    }
    @Override public void render(State s,MatrixStack m,OrderedRenderCommandQueue q,CameraRenderState camera){
        if(s.invisible)return;
        m.push();m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(180-s.yaw));
        m.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-s.pitch));m.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(s.roll));
        m.scale(s.scale,s.scale,s.scale);
        q.submitCustom(m,RenderLayer.getEntityCutoutNoCull(TEXTURE),(entry,out)->{
            if (s.scale > 1) {
                // The bright central inlay sits proud of both faces, visible from above and below.
                for (var b : INLAY) drawBox(b, 1, entry, out, LightmapTextureManager.MAX_LIGHT_COORDINATE);
            }
            for(var b:MESH){
                // Built from the grip out: each box appears once grow passes its order, scaling up from its centre.
                float g=smooth(s.grow*1.6f-b.order*.6f);
                if(g>.01f)drawBox(b,g,entry,out,s.light);
            }
        });m.pop();super.render(s,m,q,camera);
    }
    private static final List<Box> INLAY = List.of(
            new Box(0, .041f, -.10f, .031f, .014f, .48f, 0xFFFFE9AE, 0),
            new Box(0, -.024f, -.10f, .031f, .014f, .48f, 0xFFF5D484, 0),
            new Box(0, .002f, .217f, .083f, .092f, .089f, 0xFF9FEBFA, 0));

    private static float smooth(float t){t=Math.clamp(t,0,1);return t*t*(3-2*t);}
    private static List<Box> mesh(){
        var out=new ArrayList<Box>();int[] colors={0xFFF8FAF7,0xFFE8EEED,0xFFD8E2E4,0xFFBCCBD0,0xFF98AAB4};
        int[] rows={0,1,1,2,2,3,3,3,3,3,3,3,2};
        for(int r=0;r<rows.length;r++)for(int c=-rows[r];c<=rows[r];c++){
            int color=c==0?colors[0]:Math.abs(c)==rows[r]?colors[1]:colors[c<0?2:3];
            out.add(new Box(c*.038f,c==0?.018f:0,(r-9)*.063f,.040f,.036f,.065f,color,1-r/(float)rows.length));
        }
        for(int c=-4;c<=4;c++)out.add(new Box(c*.04f,0,.27f,.043f,.065f,.055f,colors[2],0));
        for(int r=0;r<5;r++)out.add(new Box(0,0,.325f+r*.045f,.061f,.055f,.045f,colors[r%2==1?3:4],0));
        out.add(new Box(0,0,.56f,.088f,.073f,.07f,colors[1],0));return List.copyOf(out);
    }
    private static void drawBox(Box b,float g,MatrixStack.Entry m,VertexConsumer out,int light){
        new SpellCuboid(b.x,b.y,b.z,b.w*g,b.h*g,b.d*g,b.color).draw(m,out,light);
    }
}
