package com.anton.elementalwands.client.renderer;

import com.anton.elementalwands.client.SummitStormClient;
import com.anton.elementalwands.summit.StormSummit;
import com.anton.elementalwands.entity.roc.RocEffectEntity;
import com.anton.elementalwands.entity.roc.StormRocEntity;
import com.anton.elementalwands.entity.roc.StormRocRules;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.state.EntityRenderState;
import net.minecraft.client.render.state.CameraRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.block.Blocks;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** Low-poly storm meshes. Telegraph geometry shares the authoritative effect radius and clock. */
public final class RocEffectRenderer extends EntityRenderer<RocEffectEntity, RocEffectRenderer.State> {
    private static final RenderLayer LIGHT = RenderLayer.getEntityTranslucentEmissive(
            Identifier.of("elementalwands", "textures/misc/roc_white.png"));
    private static final RenderLayer SMOKE = RenderLayer.getEntityTranslucent(
            Identifier.of("elementalwands", "textures/misc/roc_white.png"));
    private static final RenderLayer TWISTER = RenderLayer.getEntityTranslucent(
            Identifier.of("elementalwands", "textures/misc/roc_tornado.png"));
    /** First tile of each row in the tornado's 4x4 atlas: funnel wall, dusty foot, torn-up debris, wind bands. */
    private static final int WALL = 0, DUST = 4, DEBRIS = 8, BAND = 12;
    public static final class State extends EntityRenderState {
        RocEffectEntity.Kind kind;
        float tick, yaw, radius;
        int duration, warning;
        /** Where the Roc's bill is in its clip, from the effect, or null with no Roc near: a flyby's bolt leaves it when this frame has not drawn the Roc. */
        Vec3d bill;
        /** Where an air ring or a feather points, and how far it goes. */
        Vec3d aim=Vec3d.ZERO;
        float[] ground = new float[0];
        int groundX, groundZ, groundSize;
    }
    public RocEffectRenderer(EntityRendererFactory.Context context) { super(context); shadowRadius=0; }
    /**
     * Where the Roc's bill was last drawn, in the world, and when (System.nanoTime). The Roc's crackle
     * layer sets it as the Roc is submitted; the bolts are drawn after every entity is submitted, so
     * they read this frame's bill, its head turned to its gaze and its body banked.
     */
    private static Vec3d drawnBill;
    private static long drawnAt;
    static void drawnBill(Vec3d at) { drawnBill=at; drawnAt=System.nanoTime(); }
    @Override public State createRenderState() { return new State(); }
    @Override public void updateRenderState(RocEffectEntity e, State s, float delta) {
        super.updateRenderState(e,s,delta);
        s.kind=e.kind(); s.tick=e.effectTicks(delta); s.duration=e.duration();
        s.radius=(float)e.radius(); s.warning=e.warningTicks(); s.yaw=e.getYaw();
        s.bill=null; s.aim=e.aim();
        // A flyby's line carries its direction as its aim, which arrives with it; its yaw comes a tick later.
        if(s.kind==RocEffectEntity.Kind.LANE&&s.aim.horizontalLengthSquared()>1e-8)s.yaw=(float)Math.toDegrees(Math.atan2(-s.aim.x,s.aim.z));
        if(s.kind==RocEffectEntity.Kind.LANE&&s.tick>=s.warning) {
            var rocs=e.getEntityWorld().getEntitiesByClass(StormRocEntity.class,e.getBoundingBox().expand(96),r->r.isAlive());
            if(!rocs.isEmpty())s.bill=rocs.getFirst().socket("beak").subtract(e.getEntityPos());
        }
        sampleGround(e,s);
    }
    /**
     * The rock under each effect, sampled once per world tick and shared by every frame in it.
     * Render states are rebuilt each frame, so the samples live here, keyed by entity.
     */
    private record Ground(long tick,double x,double z,int originX,int originZ,int size,float[] heights) {}
    private static final java.util.Map<Integer,Ground> GROUND=new java.util.HashMap<>();
    private static net.minecraft.world.World groundWorld;
    private static void sampleGround(RocEffectEntity e, State s) {
        if(s.kind==RocEffectEntity.Kind.SCREAM||s.kind==RocEffectEntity.Kind.DISTANT_BOLT||s.kind==RocEffectEntity.Kind.STORM
                ||s.kind==RocEffectEntity.Kind.STORM_BOLT||s.kind==RocEffectEntity.Kind.CHARGE_BOLT||s.kind==RocEffectEntity.Kind.CALL_BOLT
                ||s.kind==RocEffectEntity.Kind.AIR_RING||s.kind==RocEffectEntity.Kind.FEATHER) { s.groundSize=0;return; }
        // Samples belong to one world: a new world, or a runaway cache, starts afresh.
        if(e.getEntityWorld()!=groundWorld||GROUND.size()>512) { GROUND.clear(); groundWorld=e.getEntityWorld(); }
        long tick=e.getEntityWorld().getTime();
        Ground g=GROUND.get(e.getId());
        if(g==null||g.tick!=tick||g.x!=e.getX()||g.z!=e.getZ()) {
            g=sample(e,s,tick);
            if(GROUND.size()>48)GROUND.values().removeIf(old->old.tick<tick-40);
            GROUND.put(e.getId(),g);
        }
        s.ground=g.heights;s.groundX=g.originX;s.groundZ=g.originZ;s.groundSize=g.size;
    }
    private static Ground sample(RocEffectEntity e,State s,long tick) {
        double radius=s.radius;
        int extent=(int)Math.ceil(Math.min(72,radius)+3);
        int originX=(int)Math.floor(e.getX())-extent,originZ=(int)Math.floor(e.getZ())-extent,size=extent*2+1;
        float[] heights=new float[size*size];
        BlockPos.Mutable pos=new BlockPos.Mutable();
        int floor=(int)Math.floor(e.getY());
        for(int z=0;z<size;z++)for(int x=0;x<size;x++) {
            double dx=originX+x+.5-e.getX(),dz=originZ+z+.5-e.getZ();
            double distance=Math.sqrt(dx*dx+dz*dz);
            if(distance>radius+2.5)continue;
            double height=e.getY();
            // Snow's visual top is above its collision top by one layer.
            // Search only the summit surface band: distant cliffs/spires never
            // pull a huge decal up into the sky. At most five block reads/cell.
            for(int y=floor-1;y<=floor+3;y++) {
                pos.set(originX+x,y,originZ+z);
                var block=e.getEntityWorld().getBlockState(pos);
                var shape=block.isOf(Blocks.SNOW)?block.getOutlineShape(e.getEntityWorld(),pos):block.getCollisionShape(e.getEntityWorld(),pos);
                if(!shape.isEmpty())height=Math.max(height,y+shape.getMax(Direction.Axis.Y));
            }
            heights[z*size+x]=(float)Math.min(4,height-e.getY());
        }
        return new Ground(tick,e.getX(),e.getZ(),originX,originZ,size,heights);
    }
    private static double surface(State s,double worldX,double worldZ) {
        int x=(int)Math.floor(worldX)-s.groundX,z=(int)Math.floor(worldZ)-s.groundZ;
        return x>=0&&z>=0&&x<s.groundSize&&z<s.groundSize?s.ground[z*s.groundSize+x]:0;
    }
    private static Vec3d ground(State s,Vec3d p) {
        double a=Math.toRadians(s.yaw),c=Math.cos(a),sn=Math.sin(a);
        return p.add(0,surface(s,s.x+c*p.x-sn*p.z,s.z+sn*p.x+c*p.z),0);
    }
    @Override protected Box getBoundingBox(RocEffectEntity e) { return super.getBoundingBox(e).expand(115,100,115); }
    // Effects sit on the rock, a tornado's foot often inside a boulder: light them from the open air above.
    @Override protected int getSkyLight(RocEffectEntity e,BlockPos pos) { return e.getEntityWorld().getLightLevel(net.minecraft.world.LightType.SKY,pos.up(4)); }
    @Override protected int getBlockLight(RocEffectEntity e,BlockPos pos) { return e.getEntityWorld().getLightLevel(net.minecraft.world.LightType.BLOCK,pos.up(4)); }
    @Override public void render(State s, MatrixStack matrices, OrderedRenderCommandQueue queue, CameraRenderState camera) {
        matrices.push(); matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-s.yaw));
        queue.submitCustom(matrices, SMOKE, (entry,v)->draw(s,entry,v,false));
        queue.submitCustom(matrices, LIGHT, (entry,v)->draw(s,entry,v,true));
        if(s.kind==RocEffectEntity.Kind.TORNADO)queue.submitCustom(matrices, TWISTER, (entry,v)->twister(s,entry,v));
        matrices.pop();
        if(s.kind==RocEffectEntity.Kind.SCREAM)queue.submitCustom(matrices, StormRocCrackleLayer.LIGHT, (entry,v)->screamCrackles(s,entry,v,camera));
        if(s.kind==RocEffectEntity.Kind.LANE)queue.submitCustom(matrices, LIGHT, (entry,v)->laneBolt(s,entry,v));
        super.render(s,matrices,queue,camera);
    }
    private static void draw(State s, MatrixStack.Entry m, VertexConsumer v, boolean light) {
        switch(s.kind) {
            case DISTANT_BOLT, STORM_BOLT, CHARGE_BOLT, CALL_BOLT -> skyBolt(s,m,v,light);
            case TORNADO -> tornado(s,m,v,light);
            case DIVE_MARKER -> marker(s,m,v,light);
            case SHADOW -> shadow(s,m,v,light);
            case LANE -> lane(s,m,v,light);
            case AIR_RING -> airRing(s,m,v,light);
            case FEATHER -> feather(s,m,v,light);
            case STORM -> {}
        }
    }
    /** Seeds that differ per effect, so neighbouring bolts never share a shape. */
    private static int seed(State s) { return (int)Math.floor(s.x*7.31+s.z*13.7); }
    /**
     * The Raptor Strike's shadow: dark on the rock where it will land, growing and deepening as it
     * comes down, inside a faint pale rim that shows the whole of what its talons reach.
     */
    private static void shadow(State s, MatrixStack.Entry m, VertexConsumer v, boolean light) {
        float f=Math.min(1,s.tick/Math.max(1,s.warning));
        if(light) {
            // The rim and a second ring closing on it carry the mark where the storm has the rock dark already.
            ring(s,v,m,s.radius,.05,.14,alpha(0xFFFFE4A0,.6f+.35f*f),64);
            ring(s,v,m,s.radius*(1.6-.6*f),.06,.07,alpha(0xFFFFF3CE,.25f+.5f*f),64);
            return;
        }
        disk(s,v,m,s.radius*(.45+.55*f),.02,alpha(0xFF05060C,.45f+.4f*f),48);
        disk(s,v,m,s.radius,.015,alpha(0xFF05060C,.3f),48);
    }
    /**
     * One stretch of the flyby's line: a thin line down the middle of its way, on the rock, brightening
     * as the Roc's lightning nears it and spitting a spark now and then; then a white flash where its
     * bolt lands (see laneBolt). Nothing is drawn round what it reaches: the line and the bird show it.
     */
    private static void lane(State s, MatrixStack.Entry m, VertexConsumer v, boolean light) {
        if(!light)return;
        float progress=Math.min(1,s.tick/Math.max(1,s.warning)),hit=s.tick-s.warning;
        double half=StormRocRules.LANE_SPACING/2;
        if(hit<0) {
            float glow=.35f+.65f*progress*progress;
            // The matrices are turned to the effect's yaw, where it flies toward +z.
            line(v,m,ground(s,new Vec3d(0,.07,-half)),ground(s,new Vec3d(0,.07,half)),.07+.05*progress,alpha(0xFFFFF4C8,glow));
            int frame=(int)(s.tick/2),seed=seed(s);
            Vec3d p=ground(s,new Vec3d(0,.1,noise(seed+frame*3)*half));
            line(v,m,p,p.add(noise(frame+seed)*.5,.25+.25*progress,noise(frame*7+seed)*.3),.03,alpha(0xFFFFFFFF,glow));
            return;
        }
        if(hit>=6)return;
        disk(s,v,m,1.6,.06,alpha(0xFFFFFFFF,.85f*(1-hit/6)),16);
    }
    /**
     * A flyby's bolt: jagged, from the Roc's open bill down to the rock, in the world's own axes. A
     * hard white bolt inside a tight gold edge, solid for its first ticks and then gone, not a soft haze.
     */
    private static void laneBolt(State s, MatrixStack.Entry m, VertexConsumer v) {
        float hit=s.tick-s.warning;
        if(hit<0||hit>=6)return;
        float fade=hit<3?1:1-(hit-3)/3;
        // From the bill as this frame draws it; failing that, from its bill's place in the clip;
        // with no Roc in sight, from above, back along the way it flew.
        double yaw=Math.toRadians(s.yaw);
        Vec3d top=s.bill!=null?s.bill:new Vec3d(Math.sin(yaw)*StormRocRules.PASS_FRONT,StormRocRules.PASS_HEIGHT,-Math.cos(yaw)*StormRocRules.PASS_FRONT);
        Vec3d drawn=drawnBill;
        if(drawn!=null&&System.nanoTime()-drawnAt<100_000_000L) {
            Vec3d from=drawn.subtract(s.x,s.y,s.z);
            if(from.lengthSquared()<64*64)top=from;
        }
        int steps=Math.max(4,(int)(top.length()/3)),seed=seed(s);
        Vec3d[] joints=new Vec3d[steps+1];
        for(int i=0;i<=steps;i++) {
            double f=i/(double)steps,wide=Math.sin(f*Math.PI)*1.1;
            joints[i]=top.multiply(f).add(noise(i*19+seed*71)*wide,noise(i*31+seed*17)*wide*.5,noise(i*43+seed*33)*wide);
        }
        for(int i=1;i<=steps;i++)beam(v,m,joints[i-1],joints[i],.4,alpha(0xFFFFFFFF,fade));
        // Its gold shell blends over the core from both sides, whatever order they are drawn in:
        // faint, it leaves the core white and only edges it.
        for(int i=1;i<=steps;i++)beam(v,m,joints[i-1],joints[i],.6,alpha(0xFFFFC64A,.22f*fade));
    }
    /**
     * A ring of air thrown out by a landing's blast or a wingbeat: white and hard-edged, around its
     * aim's direction. It bursts out to its radius, fast at first, while it travels its aim's length,
     * thinning and fading as it goes; a fainter ring follows inside it, and a short skirt trails
     * behind each so it has a body seen from the side.
     */
    private static void airRing(State s, MatrixStack.Entry m, VertexConsumer v, boolean light) {
        if(!light||s.duration<=0)return;
        Vec3d n=s.aim.lengthSquared()<1e-8?new Vec3d(0,1,0):s.aim.normalize();
        Vec3d a=n.crossProduct(Math.abs(n.y)<.9?new Vec3d(0,1,0):new Vec3d(1,0,0)).normalize(),b=n.crossProduct(a);
        for(int ring=0;ring<2;ring++) {
            double f=Math.clamp(s.tick/s.duration-ring*.16,0,1);
            if(f<=0||f>=1)continue;
            double out=1-Math.pow(1-f,2.4),r=s.radius*(.12+.88*out)*(1-.2*ring);
            double width=Math.clamp(s.radius*.06*(1-f)*(1-.4*ring),.05,.8),depth=width*3;
            // White for most of its life, gone quickly at the end: a hard ring, not a haze.
            float fade=(float)(1-Math.pow(f,2.5))*(ring==0?1:.55f);
            Vec3d centre=s.aim.multiply(out),back=n.multiply(-depth);
            int white=alpha(0xFFFFFFFF,.92f*fade),soft=alpha(0xFFE6F1FF,.42f*fade);
            int segments=Math.max(24,(int)Math.ceil(r*Math.PI*2/1.2));
            for(int i=0;i<segments;i++) {
                double t0=i*Math.PI*2/segments,t1=(i+1)*Math.PI*2/segments;
                Vec3d d0=a.multiply(Math.cos(t0)).add(b.multiply(Math.sin(t0))),d1=a.multiply(Math.cos(t1)).add(b.multiply(Math.sin(t1)));
                quad(v,m,centre.add(d0.multiply(r-width)),centre.add(d1.multiply(r-width)),centre.add(d1.multiply(r+width)),centre.add(d0.multiply(r+width)),white);
                quad(v,m,centre.add(d0.multiply(r)),centre.add(d1.multiply(r)),centre.add(d1.multiply(r*.95)).add(back),centre.add(d0.multiply(r*.95)).add(back),soft);
            }
        }
    }
    /**
     * One feather of a volley, as long as a player is tall and half again: a pale shaft in slate vanes,
     * flying quill first along its aim over its warning with a streak of air behind it, then stuck
     * in the rock where it landed until it fades.
     */
    private static void feather(State s, MatrixStack.Entry m, VertexConsumer v, boolean light) {
        if(s.warning<=0||s.aim.lengthSquared()<1e-8)return;
        double f=Math.min(1,s.tick/s.warning),travelled=s.aim.length()*f;
        boolean flying=f<1;
        // It leaves the wing quill first: neither it nor its streak reaches back past where it was thrown.
        double length=flying?Math.min(3.2,travelled):3.2,streak=Math.min(5,travelled-length);
        float fade=flying?1:Math.clamp((s.duration-s.tick)/8f,0,1);
        if(fade<=0||length<.3)return;
        Vec3d n=s.aim.normalize(),tip=s.aim.multiply(f),tail=tip.subtract(n.multiply(length));
        if(light) {
            if(flying&&streak>.1)beam(v,m,tail,tail.subtract(n.multiply(streak)),.05,alpha(0xFFFFFFFF,.6f));
            return;
        }
        Vec3d side=n.crossProduct(Math.abs(n.y)<.9?new Vec3d(0,1,0):new Vec3d(1,0,0)).normalize(),up=n.crossProduct(side);
        beam(v,m,tip,tail,.045,alpha(0xFFE8E4DA,fade));
        // Two crossed blades, so it shows from every side: narrow at the quill, broad past the middle.
        int steps=6;
        for(Vec3d across:new Vec3d[]{side,up})for(int i=0;i<steps;i++) {
            double t0=i/(double)steps,t1=(i+1)/(double)steps;
            Vec3d p0=tip.subtract(n.multiply(.3+t0*(length-.3))),p1=tip.subtract(n.multiply(.3+t1*(length-.3)));
            Vec3d w0=across.multiply(vane(t0)),w1=across.multiply(vane(t1));
            quad(v,m,p0.subtract(w0),p1.subtract(w1),p1.add(w1),p0.add(w0),alpha(i>=steps-2?0xFF8E3F28:0xFF4A5261,fade));
        }
    }
    private static double vane(double t) { return .46*Math.pow(Math.sin(Math.PI*Math.pow(t,.8)),.7)+.1*t; }
    /** From the effect up into the clouds: phase one's cap cloud, or the storm's ceiling as it rolls in. */
    private static double sky(State s) {
        float storm=SummitStormClient.level(0);
        return StormSummit.CAP_Y+2+(StormSummit.STORM_CEILING-StormSummit.CAP_Y)*storm-s.y;
    }
    /**
     * Bolts that touch nobody: phase one's distant flashes from the cap cloud, phase two's storm
     * bolts from the cloud ceiling to the sea (radius is their length), the Roc's call into the
     * clouds, and the huge bolt that charges it.
     */
    private static void skyBolt(State s, MatrixStack.Entry m, VertexConsumer v, boolean light) {
        if(!light)return;
        switch(s.kind) {
            case DISTANT_BOLT -> { if(s.tick<4.5)bolt(v,m,Vec3d.ZERO,s.radius,seed(s),.18,1-s.tick/5); }
            case CALL_BOLT -> {
                // Its call: from the raised bill up into the clouds, flickering twice.
                double top=sky(s)-11*SummitStormClient.level(0);
                if(top>2&&(s.tick<3||s.tick>=5&&s.tick<9))bolt(v,m,Vec3d.ZERO,top,seed(s)+(s.tick<4?0:31),.34,1-s.tick/12);
            }
            case STORM_BOLT -> {
                // A double flicker, re-forking for its second flash.
                if(s.tick<2.5)bolt(v,m,Vec3d.ZERO,s.radius,seed(s),.38,1);
                else if(s.tick>=3.5&&s.tick<6.5)bolt(v,m,Vec3d.ZERO,s.radius,seed(s)+17,.32,1-(s.tick-3.5f)/4);
            }
            default -> {
                float fade=Math.min(1,(s.duration-s.tick)/6);
                int flicker=(int)(s.tick/3);
                // Brief dark gaps between strikes, so it reads as one huge flickering bolt.
                if(flicker%4==3&&s.tick<18)return;
                // Every solid core first, then the soft glows over them (see bolt).
                for(int i=0;i<3;i++)bolt(v,m,chargeBase(i,flicker),130,seed(s)+flicker*29+i*113,i==0?.9:.4,fade*(i==0?1:.75f),false,true);
                // Lightning crackles out across the Roc.
                for(int arc=0;arc<10;arc++) {
                    Vec3d p=new Vec3d(0,1,0);
                    double a=arc*.628+noise(arc+flicker*7),pitch=noise(arc*3+flicker)*.6;
                    for(int i=0;i<4;i++) {
                        Vec3d q=p.add(Math.cos(a)*2.2+noise(arc*17+i+flicker),Math.sin(pitch)*2+noise(arc*9+i)*.8,Math.sin(a)*2.2+noise(arc*23+i+flicker));
                        beam(v,m,p,q,.2,alpha(0xFFFFD45A,fade));
                        p=q;
                    }
                }
                for(int i=0;i<3;i++)bolt(v,m,chargeBase(i,flicker),130,seed(s)+flicker*29+i*113,i==0?.9:.4,fade*(i==0?1:.75f),true,true);
                // Its body glows at the strike.
                beam(v,m,new Vec3d(0,-1.5,0),new Vec3d(0,3,0),2.6,alpha(0xFFFFE7A6,.22f*fade));
            }
        }
    }
    private static Vec3d chargeBase(int i,int flicker) { return new Vec3d(noise(i*5+flicker)*.8,0,noise(i*11+flicker)*.8); }
    /** On the rock, faintly: where its winds start to pull, and where they slow you (once it has formed). */
    private static void tornado(State s, MatrixStack.Entry m, VertexConsumer v, boolean light) {
        if(!light)return;
        float a=(float)Math.pow(formed(s),3);
        ring(s,v,m,s.radius*StormRocRules.TORNADO_REACH,.06,.05,alpha(0xDBE8F7,.19f*a),64);
        ring(s,v,m,s.radius,.065,.06,alpha(0xDBE8F7,.31f*a),48);
    }
    /** How far a new tornado has touched down, 0 to 1, over the ticks it forms in (its warning). */
    private static double formed(State s) { return s.warning>0?Math.clamp(s.tick/s.warning,0,1):1; }
    /** Its turn so far: slow as it forms, picking up to its full spin as it touches down, with no jump. */
    private static double turned(State s) {
        double w=s.warning;
        if(w<=0||s.tick>=w)return s.tick-.3*Math.max(0,w);
        return .4*s.tick+.3*s.tick*s.tick/w;
    }
    /**
     * A blocky tornado built like the game's own clouds: textured cubes of cloud spun in rings,
     * from a thick, dusty foot as wide as its catch to a broad cap overhead, wrapped in bands of
     * wind that whip around faster than the funnel turns. Rock, snow and ice it has torn up fly
     * around it, and dust swirls across the rock as far as its winds pull. Its size follows the
     * gameplay radius, and everything turns the way its winds drag you.
     * A new one forms first: dust stirs on the rock under a slow turn in the cloud, then the funnel
     * reaches down out of it as a rope and thickens as it touches down, its bands and debris last.
     */
    private static void twister(State s, MatrixStack.Entry m, VertexConsumer v) {
        double k=s.radius/5,ground=surface(s,s.x,s.z);
        double form=formed(s),grown=smooth(form),down=smooth(Math.min(1,form*1.3)),settle=Math.clamp((form-.75)/.25,0,1),turn=turned(s);
        float storm=SummitStormClient.level(0);
        // Under a clear sky its top frays out; in the storm it climbs into the cloud ceiling.
        double free=26+8*k,height=free+(StormSummit.STORM_CEILING+4-(s.y+ground)-free)*storm;
        int layers=Math.min(34,(int)(height/1.6));
        double gap=height/layers,lean=.9*k*height/32;
        // The world's light, not full bright: the storm darkens its tornadoes with everything else.
        int lit=s.light;
        for(int i=0;i<layers;i++) {
            double f=i/(double)(layers-1),y=ground+.4+f*height;
            // Still reaching down: nothing below its tip, which is thin as a rope.
            double below=f-(1-down);
            if(below<0)continue;
            double taper=(1-(.75-.75*Math.min(1,below/.3))*(1-settle))*(.5+.5*grown);
            double fray=Math.max(0,(f-.8)/.2)*(1-storm);
            double r=(k*(1.9+5.2*Math.pow(f,1.5))+fray*1.5)*taper;
            double size=Math.sqrt(k)*(.8+1.25*f)*(1-.35*fray)*(.6+.4*taper);
            int puffs=(int)Math.round(Math.min(20,Math.max(8,r*2.1))*(1-.5*fray));
            double spin=turn*(.22-.12*f)+i*.55;
            // A slow, sinuous lean keeps the column from looking rigid.
            double lx=Math.sin(s.tick*.02+f*2)*lean*f,lz=Math.cos(s.tick*.017+f*1.7)*lean*f;
            // Dusty at the rock, cloud-white overhead, slate in the storm.
            int rgb=mix(mix(0xD9D3CA,0xF4F6F8,(float)Math.min(1,f*1.4)),mix(0x8D8A86,0xA9AFB9,(float)f),storm*.75f);
            int row=f<.18?DUST:WALL;
            for(int j=0;j<puffs;j++) {
                double a=spin+j*Math.PI*2/puffs,wobble=noise(i*31+j*7);
                double rr=r*(.82+.26*wobble),w=size*(.8+.3*noise(i*13+j));
                // Solid, like the game's clouds, so no puff shows the sky through another.
                tile(v,m,Math.cos(a)*rr+lx,y+wobble*.35,Math.sin(a)*rr+lz,w,Math.max(w*.62,gap*.62),w,rgb,1,lit,row+((i+j)&3));
            }
            if(i%4==2&&form>.55)band(v,m,lx,y,lz,r*1.22+.6,Math.max(1.2,gap*1.6),turn*(.38-.1*f)+i,rgb,lit,i);
        }
        // Forming, a wall of cloud gathers and turns where its top will be and the funnel reaches down
        // out of it; it draws into the funnel's own top as the funnel settles.
        double wall=smooth(Math.min(1,form*3))*(1-settle);
        if(wall>0) {
            double top=ground+.4+height,wx=Math.sin(s.tick*.02+2)*lean,wz=Math.cos(s.tick*.017+1.7)*lean;
            int grey=mix(0xCDD1D7,0x8F949C,storm*.75f);
            for(int ring=0;ring<3;ring++) {
                double rr=k*7.1*(.75+.35*ring)*(.45+.55*wall),size=Math.sqrt(k)*(1.7+.4*ring)*(.4+.6*wall);
                int puffs=(int)Math.round(Math.max(8,rr*1.5));
                for(int j=0;j<puffs;j++) {
                    double a=turn*(.1-.025*ring)+j*Math.PI*2/puffs+ring*.7,wobble=noise(ring*41+j*3);
                    tile(v,m,Math.cos(a)*rr*(.9+.2*wobble)+wx,top-.7*ring+wobble*.4,Math.sin(a)*rr*(.9+.2*wobble)+wz,size,size*.45,size,grey,1,lit,WALL+((ring+j)&3));
                }
            }
        }
        // Rock, snow and ice it has torn loose, flung up the lower funnel and dropped again.
        int debris=(int)Math.round(22*Math.clamp((form-.6)/.3,0,1));
        for(int d=0;d<debris;d++) {
            double phase=s.tick*(.13+.03*noise(d))+d*2.399,lift=Math.min(height,free)*.6,rise=(s.tick*.09+d*1.9)%lift;
            double r=k*(2.4+2.6*rise/free)+.8,w=.22+.18*Math.abs(noise(d*3));
            tile(v,m,Math.cos(phase)*r,ground+.4+rise,Math.sin(phase)*r,w,w,w,0xFFFFFF,1,lit,DEBRIS+(d&3));
        }
        // Dust swirled across the rock, out to where its winds start to pull.
        // Forming, it stirs first, near the spot, spreading as the funnel comes down.
        double reach=s.radius*StormRocRules.TORNADO_REACH,stir=Math.min(1,form*2.5);
        for(int j=0;j<28;j++) {
            double a=s.tick*(.16+.06*noise(j))+j*2.399,rr=(k*2+(reach-k*2)*(.15+.85*Math.abs(noise(j*7))))*(.35+.65*grown);
            double w=(.5+.3*Math.abs(noise(j*5)))*Math.sqrt(k);
            Vec3d at=ground(s,new Vec3d(Math.cos(a)*rr,.3,Math.sin(a)*rr));
            tile(v,m,at.x,at.y,at.z,w,.2,w,mix(0xE2D9CC,0x8C8A88,storm),.75f*(float)(stir*(1-.6*rr/reach)),lit,DUST+(j&3));
        }
    }
    /** One ring of wind around the funnel: streak tiles, open wherever the tile is clear. */
    private static void band(VertexConsumer v,MatrixStack.Entry m,double cx,double y,double cz,double r,double h,double turn,int rgb,int light,int seed) {
        int segments=Math.max(10,(int)(r*2.2)),color=shade(rgb,1,.85f);
        float y0=(float)(y-h/2),y1=(float)(y+h/2);
        for(int i=0;i<segments;i++) {
            double a=turn+i*Math.PI*2/segments,b=turn+(i+1)*Math.PI*2/segments;
            float x0=(float)(cx+Math.cos(a)*r),z0=(float)(cz+Math.sin(a)*r),x1=(float)(cx+Math.cos(b)*r),z1=(float)(cz+Math.sin(b)*r);
            face(v,m,x0,y0,z0,x1,y0,z1,x1,y1,z1,x0,y1,z0,color,light,BAND+((i+seed)&3));
        }
    }
    private static int mix(int a,int b,float f) {
        f=Math.max(0,Math.min(1,f));
        int r=(int)(((a>>16)&255)*(1-f)+((b>>16)&255)*f),g=(int)(((a>>8)&255)*(1-f)+((b>>8)&255)*f),bl=(int)((a&255)*(1-f)+(b&255)*f);
        return r<<16|g<<8|bl;
    }
    private static void marker(State s, MatrixStack.Entry m, VertexConsumer v, boolean light) {
        float f=Math.min(1,s.tick/Math.max(1,s.warning>0?s.warning:s.duration));
        if(!light) { disk(s,v,m,s.radius,.015,0x25273048,64);disk(s,v,m,s.radius*(.15+.85*f),.025,0x58313B54,64); }
        else {
            ring(s,v,m,s.radius,.05,.18,0xEDFFF0CB,96);
            ring(s,v,m,s.radius*(.15+.85*f),.06,.10,0xAFFFDC9B,72);
            for(int i=0;i<16;i++) {
                double a=i*Math.PI/8;
                line(v,m,ground(s,polar(s.radius-.9,.08,a)),ground(s,polar(s.radius+.45,.08,a)),.11,0xE6FFF4D1);
            }
        }
    }
    /**
     * The Storm Scream in the Roc's own crackles: a dense flare at the bill, then crackles racing
     * down its whole line, scattered across its width, fading as its breath runs out.
     */
    private static void screamCrackles(State s, MatrixStack.Entry m, VertexConsumer v, CameraRenderState camera) {
        double length=110,width=Math.max(2.5,s.radius),yaw=Math.toRadians(s.yaw);
        float fade=Math.min(1,(s.duration-s.tick)/5);
        if(fade<=0)return;
        Vector3f right=new Vector3f(1,0,0).rotate(camera.orientation),up=new Vector3f(0,1,0).rotate(camera.orientation);
        var arc=StormRocCrackleLayer.DATA.getAsJsonObject("sequences").getAsJsonObject("arc");
        double fx=-Math.sin(yaw),fz=Math.cos(yaw),sx=Math.cos(yaw),sz=Math.sin(yaw);
        int flicker=(int)(s.tick/2);
        for(int j=0;j<40;j++) {
            // Near the bill they cluster thickly at first; down the line they race outward.
            double along=j<8?j*.8*Math.min(1,s.tick/2+.2):(j*2.9+s.tick*4.5)%length;
            double across=noise(j*7+flicker*13)*width*.8,lift=noise(j*13+flicker*5)*width*.5;
            Vector3f at=new Matrix4f(m.getPositionMatrix()).transformPosition(new Vector3f(
                    (float)(fx*along+sx*across),(float)lift,(float)(fz*along+sz*across)));
            double t=s.tick/20.0+j*.137;
            StormRocCrackleLayer.sprite(v,arc,t,at,(float)(j<8?2.4:1.7),j*1.9+Math.sin(t*6)*.2,fade*(.75+.25*Math.sin(t*43+j)),right,up);
        }
    }
    private static double smooth(double x) { x=Math.clamp(x,0,1);return x*x*(3-2*x); }
    private static double noise(double seed) { double x=Math.sin(seed*127.1+311.7)*43758.5453;return (x-Math.floor(x))*2-1; }
    private static int alpha(int color,float a) { return (color&0xFFFFFF)|((Math.max(0,Math.min(255,(int)(255*a))))<<24); }
    private static Vec3d polar(double r,double y,double a) { return new Vec3d(Math.cos(a)*r,y,Math.sin(a)*r); }
    private static void ring(State s,VertexConsumer v,MatrixStack.Entry m,double r,double y,double w,int color,int segments) {
        segments=Math.max(segments,(int)Math.ceil(r*Math.PI*2/.65));
        for(int i=0;i<segments;i++) {
            double a=i*Math.PI*2/segments,b=(i+1)*Math.PI*2/segments;
            quad(v,m,ground(s,polar(r-w,y,a)),ground(s,polar(r-w,y,b)),ground(s,polar(r+w,y,b)),ground(s,polar(r+w,y,a)),color);
        }
    }
    private static void disk(State s,VertexConsumer v,MatrixStack.Entry m,double r,double y,int color,int segments) {
        // Independent world-cell patches conform to snow/low rocks rather than
        // spanning a single enormous triangle through the terrain.
        double angle=Math.toRadians(s.yaw),c=Math.cos(angle),sn=Math.sin(angle);
        int minX=(int)Math.floor(s.x-r),maxX=(int)Math.ceil(s.x+r);
        int minZ=(int)Math.floor(s.z-r),maxZ=(int)Math.ceil(s.z+r);
        for(int z=minZ;z<maxZ;z++)for(int x=minX;x<maxX;x++) {
            double dx=x+.5-s.x,dz=z+.5-s.z;
            if(dx*dx+dz*dz>(r+.71)*(r+.71))continue;
            Vec3d[] corners=new Vec3d[4];
            for(int i=0;i<4;i++) {
                double wx=x+((i==1||i==2)?1:0)-s.x,wz=z+(i>=2?1:0)-s.z;
                double length=Math.sqrt(wx*wx+wz*wz);
                if(length>r){wx*=r/length;wz*=r/length;}
                corners[i]=new Vec3d(c*wx+sn*wz,y+surface(s,x+.5,z+.5),-sn*wx+c*wz);
            }
            quad(v,m,corners[0],corners[3],corners[2],corners[1],color);
        }
    }
    private static void line(VertexConsumer v,MatrixStack.Entry m,Vec3d a,Vec3d b,double w,int color) {
        Vec3d d=b.subtract(a).normalize();
        Vec3d side=d.crossProduct(Math.abs(d.y)<.9?new Vec3d(0,1,0):new Vec3d(1,0,0)).normalize().multiply(w);
        Vec3d up=d.crossProduct(side).normalize().multiply(w);
        quad(v,m,a.subtract(side),b.subtract(side),b.add(side),a.add(side),color);
        quad(v,m,a.subtract(up),b.subtract(up),b.add(up),a.add(up),color);
    }
    /**
     * A jagged, blocky bolt from base straight up: square segments with a hot core inside a soft
     * gold glow, and forks that drop from every third joint.
     */
    private static void bolt(VertexConsumer v,MatrixStack.Entry m,Vec3d base,double height,int seed,double core,float fade) {
        bolt(v,m,base,height,seed,core,fade,false,false);
        bolt(v,m,base,height,seed,core,fade,true,false);
    }
    /**
     * One pass of a bolt: the core and forks, or the glow. Overlapping bolts draw all cores first.
     * A gold bolt keeps its contrast against storm clouds lit by its own flash.
     */
    private static void bolt(VertexConsumer v,MatrixStack.Entry m,Vec3d base,double height,int seed,double core,float fade,boolean glow,boolean gold) {
        if(fade<=0||core<=0)return;
        int steps=Math.max(6,(int)(height/5));
        double step=height/steps;
        Vec3d[] joints=new Vec3d[steps+1];
        joints[0]=base;
        for(int i=1;i<=steps;i++)joints[i]=base.add(noise(i*19+seed*71)*1.8,i*step,noise(i*43+seed*33)*1.8);
        // The hot core and forks go first: the glow writes depth, and drawn earlier it would hide
        // the core inside it, leaving only a faint gold haze.
        if(glow) {
            for(int i=1;i<=steps;i++)beam(v,m,joints[i-1],joints[i],core*2.6,alpha(gold?0xFFFFA928:0xFFFFD27A,(gold?.5f:.34f)*fade));
            return;
        }
        for(int i=1;i<=steps;i++) {
            beam(v,m,joints[i-1],joints[i],core,alpha(gold?0xFFFFE070:0xFFFFFFEE,fade));
            if(i%3==0&&i<steps) {
                Vec3d fork=joints[i].add(noise(i*9+seed)*5,-6,noise(i*21+seed)*5);
                beam(v,m,joints[i],fork,core*.55,alpha(0xFFFFF3CA,.9f*fade));
                beam(v,m,fork,fork.add(noise(i+5+seed)*3,-4,noise(i+9+seed)*3),core*.3,alpha(0xFFFFF7DA,.75f*fade));
            }
        }
    }
    /** A square prism along a segment; chunkier than crossed quads, and solid from every side. */
    private static void beam(VertexConsumer v,MatrixStack.Entry m,Vec3d a,Vec3d b,double w,int color) {
        Vec3d d=b.subtract(a);
        if(d.lengthSquared()<1e-6)return;
        d=d.normalize();
        Vec3d side=d.crossProduct(Math.abs(d.y)<.9?new Vec3d(0,1,0):new Vec3d(1,0,0)).normalize().multiply(w);
        Vec3d up=d.crossProduct(side).normalize().multiply(w);
        Vec3d[] c={side.add(up),side.subtract(up),side.negate().subtract(up),side.negate().add(up)};
        for(int i=0;i<4;i++) {
            Vec3d p=c[i],q=c[(i+1)%4];
            quad(v,m,a.add(p),b.add(p),b.add(q),a.add(q),color);
        }
    }
    /**
     * An axis-aligned box shaded per face like the game's clouds: lit top, darker sides, dark base.
     * Each face shows a tile from tile's row of the atlas, varied per face so neighbours differ.
     * Written straight to the buffer, since a storm's tornadoes draw several hundred a frame.
     */
    private static void tile(VertexConsumer v,MatrixStack.Entry m,double cx,double cy,double cz,double hx,double hy,double hz,int rgb,float a,int light,int tile) {
        float x0=(float)(cx-hx),x1=(float)(cx+hx),y0=(float)(cy-hy),y1=(float)(cy+hy),z0=(float)(cz-hz),z1=(float)(cz+hz);
        int top=shade(rgb,1,a),bottom=shade(rgb,.7f,a),ns=shade(rgb,.8f,a),ew=shade(rgb,.9f,a),row=tile&~3;
        face(v,m,x0,y1,z0,x0,y1,z1,x1,y1,z1,x1,y1,z0,top,light,tile);
        face(v,m,x0,y0,z0,x1,y0,z0,x1,y0,z1,x0,y0,z1,bottom,light,row+((tile+1)&3));
        face(v,m,x1,y0,z0,x0,y0,z0,x0,y1,z0,x1,y1,z0,ns,light,row+((tile+2)&3));
        face(v,m,x0,y0,z1,x1,y0,z1,x1,y1,z1,x0,y1,z1,ns,light,row+((tile+3)&3));
        face(v,m,x0,y0,z0,x0,y0,z1,x0,y1,z1,x0,y1,z0,ew,light,tile);
        face(v,m,x1,y0,z1,x1,y0,z0,x1,y1,z0,x1,y1,z1,ew,light,row+((tile+1)&3));
    }
    /** A quad from a to d, with the tile's bottom edge along a-b and its top along d-c. */
    private static void face(VertexConsumer v,MatrixStack.Entry m,float ax,float ay,float az,float bx,float by,float bz,
            float cx,float cy,float cz,float dx,float dy,float dz,int color,int light,int tile) {
        float u0=(tile&3)/4f,v0=(tile>>2)/4f,u1=u0+.25f,v1=v0+.25f;
        corner(v,m,ax,ay,az,u0,v1,color,light);corner(v,m,bx,by,bz,u1,v1,color,light);
        corner(v,m,cx,cy,cz,u1,v0,color,light);corner(v,m,dx,dy,dz,u0,v0,color,light);
    }
    private static void corner(VertexConsumer v,MatrixStack.Entry m,float x,float y,float z,float u,float t,int color,int light) {
        v.vertex(m,x,y,z).color(color).texture(u,t).overlay(OverlayTexture.DEFAULT_UV).light(light).normal(m,0,1,0);
    }
    private static int shade(int rgb,float f,float a) {
        int r=(int)(((rgb>>16)&255)*f),g=(int)(((rgb>>8)&255)*f),b=(int)((rgb&255)*f);
        return alpha(r<<16|g<<8|b,a);
    }
    private static void quad(VertexConsumer v,MatrixStack.Entry m,Vec3d a,Vec3d b,Vec3d c,Vec3d d,int color) {
        vertex(v,m,a,0,0,color);vertex(v,m,b,1,0,color);vertex(v,m,c,1,1,color);vertex(v,m,d,0,1,color);
    }
    private static void vertex(VertexConsumer v,MatrixStack.Entry m,Vec3d p,float u,float t,int color) {
        v.vertex(m,(float)p.x,(float)p.y,(float)p.z).color(color).texture(u,t)
                .overlay(OverlayTexture.DEFAULT_UV).light(0xF000F0).normal(m,0,1,0);
    }
}
