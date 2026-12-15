package com.anton.elementalwands.client;

import java.util.*;
import com.anton.elementalwands.entity.GuardianWaveSurface;
import com.anton.elementalwands.shard.ShardContent;
import com.anton.elementalwands.util.FireLeapRules;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientChunkEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientWorldEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.Vec3d;

/** Private aim geometry never goes over the network. Committed leaps reveal only the landing ring. */
public final class FireLeapPreview {
    public record Segment(Vec3d a,Vec3d b,double width,int color) {}
    private record LandingKey(Vec3d target, boolean powered) {}
    private record Ring(Vec3d target, boolean powered, List<Segment> lines) {}
    /** Vanilla collision shapes such as scaffolding and powder snow depend on the viewer. */
    private record Viewer(PlayerEntity player,double feetY,boolean descending,boolean falling,Item boots,Item held) {
        static Viewer of(PlayerEntity player) {
            return new Viewer(player,player.getY(),player.isDescending(),player.fallDistance>2.5,
                    player.getEquippedStack(EquipmentSlot.FEET).getItem(),player.getMainHandStack().getItem());
        }
    }

    private static final Map<LandingKey,List<Segment>> LANDING_RINGS=new HashMap<>();
    private static final Set<LandingKey> VISIBLE_LANDINGS=new HashSet<>();
    private static ClientWorld world;
    private static Viewer viewer;
    private static Ring aimRing;
    private static List<Segment> frame=List.of();
    private static Vec3d camera=Vec3d.ZERO;

    public static void init() {
        ClientWorldEvents.AFTER_CLIENT_WORLD_CHANGE.register((client,nextWorld) -> reset());
        ClientPlayConnectionEvents.DISCONNECT.register((handler,client) -> reset());
        ClientChunkEvents.CHUNK_LOAD.register((chunkWorld,chunk) -> chunkChanged(chunkWorld,chunk.getPos()));
        ClientChunkEvents.CHUNK_UNLOAD.register((chunkWorld,chunk) -> chunkChanged(chunkWorld,chunk.getPos()));
        WorldRenderEvents.END_EXTRACTION.register(context -> {
            var client=MinecraftClient.getInstance();
            if(client.player==null || client.world!=context.world()) {
                reset();
                return;
            }
            var landings=FireLeapClient.landings();
            boolean aiming=WandControls.aimingLeap();
            if(!aiming && landings.isEmpty()) {
                if(viewer!=null) reset();
                return;
            }
            var result=new ArrayList<Segment>();
            camera=context.camera().getPos();
            Viewer nextViewer=Viewer.of(client.player);
            if(world!=client.world || viewer==null || viewer.player!=client.player || !nextViewer.equals(viewer)) {
                clearGeometry();
                world=client.world;
                viewer=nextViewer;
            }
            double time=world.getTime()+context.tickCounter().getTickProgress(false);
            if(aiming) drawAim(result,client,time);
            else aimRing=null;
            VISIBLE_LANDINGS.clear();
            for(var landing:landings) {
                Vec3d target=landing.to();
                var key = new LandingKey(target, landing.powered());
                VISIBLE_LANDINGS.add(key);
                result.addAll(LANDING_RINGS.computeIfAbsent(key, k -> groundSigil(client,k.target,true,k.powered)));
                sparks(result,client,target,true,time,landing.powered());
            }
            LANDING_RINGS.keySet().retainAll(VISIBLE_LANDINGS);
            frame=List.copyOf(result);
        });
        WorldRenderEvents.BEFORE_DEBUG_RENDER.register(context -> {
            var out=context.consumers().getBuffer(RenderLayer.getLightning());var entry=context.matrices().peek();
            for(var line:frame) {
                Vec3d a=line.a.subtract(camera),b=line.b.subtract(camera);
                Vec3d side=a.add(b).multiply(.5).crossProduct(b.subtract(a)).normalize().multiply(line.width);
                for(Vec3d v:List.of(a.subtract(side),a.add(side),b.add(side),b.subtract(side)))
                    out.vertex(entry,(float)v.x,(float)v.y,(float)v.z).color(line.color);
            }
            if(context.consumers() instanceof net.minecraft.client.render.VertexConsumerProvider.Immediate immediate)
                immediate.draw(RenderLayer.getLightning());
        });
    }

    private static void drawAim(List<Segment> result,MinecraftClient client,double time) {
        Vec3d to=FireLeapClient.aim(client.player);
        boolean valid=to!=null;
        if(!valid) to=client.player.getEyePos().add(client.player.getRotationVec(1).multiply(FireLeapRules.RANGE));
        int color=valid ? 0x60ffc36a : 0x90ff5148;
        Vec3d from=client.player.getEntityPos(),previous=from;
        for(int i=1;i<=40;i++) {
            Vec3d next=FireLeapRules.position(from,to,i/40.);
            // Avoid drawing the near-camera takeoff leg as a full-screen strip.
            if(i%2==0 && previous.squaredDistanceTo(camera)>4 && next.squaredDistanceTo(camera)>4)
                result.add(new Segment(previous,next,.008,color));
            previous=next;
        }
        if(valid) {
            boolean powered = ShardContent.remainingTicks(client.player) > 0;
            if(aimRing==null || !to.equals(aimRing.target) || aimRing.powered != powered)
                aimRing=new Ring(to,powered,groundSigil(client,to,false,powered));
            result.addAll(aimRing.lines);
            sparks(result,client,to,false,time,powered);
        } else {
            aimRing=null;
            result.add(new Segment(to.add(-.3,.05,-.3),to.add(.3,.05,.3),.025,0xc0ff5148));
            result.add(new Segment(to.add(-.3,.05,.3),to.add(.3,.05,-.3),.025,0xc0ff5148));
        }
    }

    private static void clearGeometry() {
        LANDING_RINGS.clear();VISIBLE_LANDINGS.clear();aimRing=null;
    }

    private static void reset() {
        clearGeometry();
        world=null;viewer=null;frame=List.of();
    }

    public static void blockChanged(ClientWorld changedWorld,BlockPos pos) {
        invalidate(changedWorld,pos.getX(),pos.getY(),pos.getZ(),pos.getX(),pos.getY(),pos.getZ());
    }

    private static void chunkChanged(ClientWorld changedWorld,ChunkPos chunk) {
        invalidate(changedWorld,chunk.getStartX(),changedWorld.getBottomY(),chunk.getStartZ(),
                chunk.getEndX(),changedWorld.getTopYInclusive(),chunk.getEndZ());
    }

    private static void invalidate(ClientWorld changedWorld,int minX,int minY,int minZ,int maxX,int maxY,int maxZ) {
        if(world!=changedWorld) return;
        if(aimRing!=null && nearRing(aimRing.target,minX,minY,minZ,maxX,maxY,maxZ)) aimRing=null;
        if(!LANDING_RINGS.isEmpty()) LANDING_RINGS.keySet().removeIf(key -> nearRing(key.target,minX,minY,minZ,maxX,maxY,maxZ));
    }

    private static boolean nearRing(Vec3d target,int minX,int minY,int minZ,int maxX,int maxY,int maxZ) {
        // Include the sampled cover and one neighboring block around the collision queries.
        double margin=FireLeapRules.waveRange(true)+2;
        return target.x>=minX-margin && target.x<=maxX+margin && target.z>=minZ-margin && target.z<=maxZ+margin
                && maxY>=target.y-5 && minY<=target.y+3;
    }

    /** Broken outer seal, eight inward flame runes and a central fire glyph. */
    private static List<Segment> groundSigil(MinecraftClient client,Vec3d origin,boolean committed,boolean powered) {
        double radius = FireLeapRules.waveRange(powered);
        var result=new ArrayList<Segment>();
        int amber=committed?0xb0ff852e:0x78ffad54,gold=committed?0xc0ffd37c:0x90ffd37c;
        double width=(committed?.04:.027) * (powered ? 1.3 : 1);
        if (powered) gold = committed ? 0xe0fff6ce : 0xb0fff6ce;
        for(int sector=0;sector<8;sector++) {
            double angle=sector*Math.PI/4;
            for(int i=0;i<5;i++) {
                double a=angle-.29+i*.116,b=a+.116;
                groundLine(result,client,origin,polar(a,radius),polar(b,radius),width,amber);
                if(i>0 && i<4)groundLine(result,client,origin,polar(a,radius-.2),polar(b,radius-.2),width*.65,gold);
            }
            // Each tooth resembles a small angular flame, staying inside the exact damage radius.
            Vec3d tip=polar(angle,radius-.88),left=polar(angle-.06,radius-.4),right=polar(angle+.06,radius-.4);
            groundLine(result,client,origin,left,tip,width,gold);groundLine(result,client,origin,tip,right,width,gold);
            groundLine(result,client,origin,polar(angle,radius-.45),polar(angle,radius-.68),width,amber);
        }
        double[][] flame={{0,-.98},{-.18,-.23},{-.43,-.5},{-.63,.19},{-.43,.6},{0,.83},{.43,.6},{.63,.19},{.35,-.49},{.19,-.1},{0,-.98}};
        for(int i=1;i<flame.length;i++)groundLine(result,client,origin,new Vec3d(flame[i-1][0],0,flame[i-1][1]),new Vec3d(flame[i][0],0,flame[i][1]),width*1.3,amber);
        for(int i=0;i<4;i++) {
            double a=i*Math.PI/2;
            groundLine(result,client,origin,polar(a,.24),polar(a+Math.PI/2,.24),width,gold);
            Vec3d point=polar(a+Math.PI/4,1.25);
            groundLine(result,client,origin,point,point.add(polar(a+Math.PI*.9,.25)),width*.7,gold);
            groundLine(result,client,origin,point,point.add(polar(a-Math.PI*.4,.25)),width*.7,gold);
        }
        return List.copyOf(result);
    }

    private static void sparks(List<Segment> result,MinecraftClient client,Vec3d origin,boolean committed,double time,boolean powered) {
        for(int i=0;i<12;i++) {
            double phase=(time*.018+i*.173)%1,angle=i*Math.PI/6+Math.sin(time*.018+i)*.04;
            Vec3d offset=polar(angle,FireLeapRules.waveRange(powered)-.4),floor=GuardianWaveSurface.ground(client.world,client.player,origin,origin.x+offset.x,origin.z+offset.z);
            if(floor==null || !GuardianWaveSurface.visible(client.world,client.player,origin,floor))continue;
            Vec3d spark=floor.add(0,.06+phase*.65,0);
            int c=((int)((1-phase)*(committed?175:105))<<24)|0xFFD27A;
            result.add(new Segment(spark,spark.add(0,.035,0),.018,c));
        }
    }
    private static Vec3d polar(double angle,double radius) { return new Vec3d(Math.cos(angle)*radius,0,Math.sin(angle)*radius); }
    private static void groundLine(List<Segment> result,MinecraftClient client,Vec3d origin,Vec3d a,Vec3d b,double width,int color) {
        Vec3d p=GuardianWaveSurface.ground(client.world,client.player,origin,origin.x+a.x,origin.z+a.z);
        Vec3d q=GuardianWaveSurface.ground(client.world,client.player,origin,origin.x+b.x,origin.z+b.z);
        if(p!=null && q!=null && p.distanceTo(q)<1.2 && GuardianWaveSurface.visible(client.world,client.player,origin,p))
            result.add(new Segment(p.add(0,.045,0),q.add(0,.045,0),width,color));
    }
    private FireLeapPreview() {}
}
