package com.anton.elementalwands.client.renderer;

import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.texture.SpriteAtlasTexture;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Atlases;
import net.minecraft.util.Identifier;

/** Optional client fixture: uses fully loaded Minecraft assets; never opens a world. */
public final class GuardianFloorClientSmokeMod implements ClientModInitializer {
    private boolean done;
    @Override public void onInitializeClient() {
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (done || client.getOverlay()!=null) return;
            done=true;
            try {
                var socketModel=client.getBlockRenderManager().getModel(com.anton.elementalwands.registry.ModBlocks.GUARDIAN_SOCKET.getDefaultState());
                require(socketModel.particleSprite().getContents().getId().equals(Identifier.ofVanilla("block/chiseled_deepslate")),"Church socket model is missing");
                for(var rotation:net.minecraft.util.BlockRotation.values())for(int ritual=0;ritual<=2;ritual++) {
                    var state=com.anton.elementalwands.registry.ModBlocks.GUARDIAN_SOCKET.getDefaultState()
                            .with(com.anton.elementalwands.church.GuardianSocketBlock.PEDESTAL,true)
                            .with(com.anton.elementalwands.church.GuardianSocketBlock.RITUAL,ritual).rotate(rotation);
                    require(client.getBlockRenderManager().getModel(state).particleSprite().getContents().getId().equals(Identifier.ofVanilla("block/polished_andesite")),"New pedestal model missing for "+state);
                }
                for(var block:new net.minecraft.block.Block[]{com.anton.elementalwands.registry.ModBlocks.GUARDIAN_PEDESTAL,com.anton.elementalwands.registry.ModBlocks.GUARDIAN_CHEST_RUNE})
                    for(boolean lit:new boolean[]{false,true})for(var rotation:net.minecraft.util.BlockRotation.values())
                        require(client.getBlockRenderManager().getModel(block.getDefaultState().with(net.minecraft.state.property.Properties.LIT,lit).rotate(rotation)).particleSprite().getContents().getId().equals(Identifier.ofVanilla("block/polished_andesite")),"Ritual support or rune model missing");
                var heartState=new net.minecraft.client.render.item.ItemRenderState();
                client.getItemModelManager().clearAndUpdate(heartState,new net.minecraft.item.ItemStack(com.anton.elementalwands.registry.ModItems.GUARDIAN_HEART),net.minecraft.item.ItemDisplayContext.GUI,null,null,0);
                require(!heartState.isEmpty(),"Guardian Heart model is empty");
                require(heartState.getParticleSprite(net.minecraft.util.math.random.Random.create()).getContents().getId().equals(Identifier.ofVanilla("item/heart_of_the_sea")),"Guardian Heart texture is missing");
                var animations=software.bernie.geckolib.cache.GeckoLibResources.getBakedAnimations().get(Identifier.of("elementalwands","fractured_guardian"));
                require(animations!=null,"Guardian animation package was not baked");
                for(String clip:new String[]{"intro","awaken","phase_change","slam_fast","throw_fast","fan","core_pulse","slam_hold_10","slam_hold_16","slam_hold_22"}) require(animations.getAnimation("animation.fractured_guardian."+clip)!=null,"Missing baked entrance clip: "+clip);
                for (int stage=1;stage<=3;stage++) for(String suffix:new String[]{"","_glowmask"}) {
                    var id=Identifier.of("elementalwands","textures/entity/fractured_guardian_cracks_"+stage+suffix+".png");
                    require(client.getResourceManager().getResource(id).isPresent(),"Missing crack material: "+id);
                    client.getTextureManager().getTexture(id);
                }
                var guardModel=new com.anton.elementalwands.client.model.FracturedGuardianModel();
                var guardState=new FracturedGuardianRenderState();
                guardModel.getBakedModel(guardModel.getModelResource(guardState));
                var core=guardModel.getBone("core").orElseThrow();
                var leftPlate=guardModel.getBone("chest_plate_1").orElseThrow();
                // The chest stays shut through and after the break; only the core's throb changes it.
                for(float time:new float[]{0,32,44,56,64,-1}) {
                    for(var bone:guardModel.getAnimationProcessor().getRegisteredBones()) {
                        bone.setPosX(0);bone.setPosY(0);bone.setPosZ(0);
                        bone.setRotX(0);bone.setRotY(0);bone.setRotZ(0);
                        bone.setScaleX(1);bone.setScaleY(1);bone.setScaleZ(1);
                    }
                    guardState.unstable=true;guardState.phaseTime=time;guardState.pulseTime=-1;guardState.magicTime=0;
                    guardModel.setCustomAnimations(new software.bernie.geckolib.animatable.processing.AnimationState<>(guardState,null,0,new it.unimi.dsi.fastutil.objects.Reference2DoubleOpenHashMap<>(),null));
                    require(core.getPosX()==0 && core.getPosY()==0 && core.getPosZ()==0,"The core left the chest after the break");
                    require(Math.abs(core.getScaleZ()-1.04f)<.001,"Core throb disagrees with preview");
                    require(leftPlate.getRotY()==0 && leftPlate.getPosX()==0 && leftPlate.getPosZ()==0,"The ribs opened after the break");
                    for(int stage=1;stage<=3;stage++) {
                        guardState.cracks=stage;
                        require(guardModel.getTextureResource(guardState).getPath().contains("cracks_"+stage),"Wrong fracture material");
                    }
                }
                GuardianBurnClientChecks.check(client);
                checkFan();
                checkUnstable();
                checkStoneCluster(client.getResourceManager());
                NatureClientChecks.check(client);
                FireClientChecks.check(client);
                Files.writeString(Path.of("FLOOR_CLIENT_PASSED.txt"),
                        "Church socket, pedestal and Guardian Heart models, the Guardian's arrival clips, awakening, crack materials and visuals resolved from actual client assets. No world opened.\n");
                System.out.println("GUARDIAN FLOOR CLIENT CHECK PASSED");
            } catch (Throwable failure) {
                failure.printStackTrace();
                try { Files.writeString(Path.of("FLOOR_CLIENT_FAILED.txt"),failure.toString()); } catch (Exception ignored) {}
            } finally {
                if(Boolean.getBoolean("ew.guardian.pedestalVisual") && !Files.exists(Path.of("FLOOR_CLIENT_FAILED.txt"))) GuardianPedestalClientSmoke.start(client);
                else if(Boolean.getBoolean("ew.guardian.burnVisual") && !Files.exists(Path.of("FLOOR_CLIENT_FAILED.txt"))) GuardianBurnVisualClientSmoke.start(client);
                else if(Boolean.getBoolean("ew.nature.visualWorld") && !Files.exists(Path.of("FLOOR_CLIENT_FAILED.txt"))) NatureVisualClientSmoke.start(client);
                else client.scheduleStop();
            }
        });
    }
    private static void checkFan() {
        var state=new FracturedGuardianRenderState();int[] blocks={0},glows={0};
        var queue=(OrderedRenderCommandQueue)Proxy.newProxyInstance(OrderedRenderCommandQueue.class.getClassLoader(),
                new Class<?>[]{OrderedRenderCommandQueue.class},(proxy,method,args)->{
            if(method.getName().equals("submitBlock")) {blocks[0]++;return null;}
            require(method.getName().equals("submitCustom"),"Unexpected fan render command");glows[0]++;
            try(var allocator=new BufferAllocator(8192)) {
                var vertices=new BufferBuilder(allocator,VertexFormat.DrawMode.QUADS,VertexFormats.POSITION_COLOR);
                ((OrderedRenderCommandQueue.Custom)args[2]).render(((MatrixStack)args[0]).peek(),vertices);
                try(var buffer=vertices.end()) {
                    require(buffer.getDrawParameters().vertexCount()==8,"Fan glow is not bounded");
                    var data=buffer.getBuffer();int stride=VertexFormats.POSITION_COLOR.getVertexSize();
                    for(int i=0;i<8;i++)for(int axis=0;axis<3;axis++) {
                        float value=data.getFloat(i*stride+axis*4);
                        require(Float.isFinite(value) && Math.abs(value)<8,"Fan geometry invalid");
                    }
                }
            }
            return null;
        });
        state.fanTime=14;state.fanPitch=-35;GuardianFanVisual.submit(state,new MatrixStack(),queue);
        require(blocks[0]==3 && glows[0]==3,"Barrage does not display three release stones");
        state.fanTime=18;GuardianFanVisual.submit(state,new MatrixStack(),queue);
        require(blocks[0]==3,"Held fan stones remain after release");
        state.unstable=true;state.fanTime=22;GuardianFanVisual.submit(state,new MatrixStack(),queue);
        require(blocks[0]==6,"Second burst lacks a new telegraph");
        state.fanTime=30;GuardianFanVisual.submit(state,new MatrixStack(),queue);
        require(blocks[0]==9,"Third burst lacks a new telegraph");
        state.fanTime=34;GuardianFanVisual.submit(state,new MatrixStack(),queue);
        require(blocks[0]==9,"Stones linger after final release");
    }
    private static void checkUnstable() {
        var state=new FracturedGuardianRenderState();
        state.unstable=true;
        int[] submissions={0};
        var queue=(OrderedRenderCommandQueue)Proxy.newProxyInstance(OrderedRenderCommandQueue.class.getClassLoader(),
            new Class<?>[]{OrderedRenderCommandQueue.class},(proxy,method,args)->{
                require(method.getName().equals("submitCustom"),"Unexpected unstable render submission");
                submissions[0]++;
                try(var allocator=new BufferAllocator(64000)) {
                    var vertices=new BufferBuilder(allocator,VertexFormat.DrawMode.QUADS,VertexFormats.POSITION_COLOR);
                    ((OrderedRenderCommandQueue.Custom)args[2]).render(((MatrixStack)args[0]).peek(),vertices);
                    try(var buffer=vertices.end()) {
                        int count=buffer.getDrawParameters().vertexCount();
                        require(count>0 && count<=400,"Unbounded phase discharge mesh");
                        var data=buffer.getBuffer();int stride=VertexFormats.POSITION_COLOR.getVertexSize();
                        for(int i=0;i<count;i++)for(int axis=0;axis<3;axis++) {
                            float value=data.getFloat(i*stride+axis*4);
                            require(Float.isFinite(value) && Math.abs(value)<7,"Invalid phase discharge vertex");
                        }
                    }
                }
                return null;
            });
        for(float time:new float[]{0,16,32,48,63,100}) {
            state.magicTime=time;state.phaseTime=time<64?time:-1;
            GuardianUnstableVisual.submit(state,new MatrixStack(),queue);
        }
        require(submissions[0]==6,"Phase discharge submission count changed");
        state.beamTime=10;GuardianUnstableVisual.submit(state,new MatrixStack(),queue);
        require(submissions[0]==6,"Phase discharges obscure beam telegraph");
    }
    private static void checkStoneCluster(net.minecraft.resource.ResourceManager resources) {
        var texture = Identifier.of("elementalwands", "textures/entity/gathered_mass.png");
        require(resources.getResource(texture).isPresent(), "Missing Gathered Mass texture");
        var layer = net.minecraft.client.render.RenderLayer.getEntityCutoutNoCull(texture);
        for(int mass:new int[]{0,1,25,50,75,100})for(float age:new float[]{0,5,20}) {
            var state=new StoneClusterRenderer.State();
            state.mass=mass;state.targetMass=mass;state.beforeMass=Math.max(0,mass-25);
            state.held=true;state.gatherAge=age;state.time=13;state.light=0x00F000F0;
            state.groundDelta=new net.minecraft.util.math.Vec3d(1,-3,1);
            int[] count={0};
            var queue=(OrderedRenderCommandQueue)Proxy.newProxyInstance(OrderedRenderCommandQueue.class.getClassLoader(),
                new Class<?>[]{OrderedRenderCommandQueue.class},(proxy,method,args)->{
                    require(method.getName().equals("submitCustom"),"Unexpected Stone render command");count[0]++;
                    require(args[1] == layer, "Gathered Mass must draw with its cracked face");
                    try(var allocator=new BufferAllocator(512000)) {
                        var vertices=new BufferBuilder(allocator,VertexFormat.DrawMode.QUADS,VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL);
                        ((OrderedRenderCommandQueue.Custom)args[2]).render(((MatrixStack)args[0]).peek(),vertices);
                        try(var buffer=vertices.end()) {
                            int n=buffer.getDrawParameters().vertexCount();require(n>0 && n<=5000,"Unbounded or empty Stone mesh");
                            var data=buffer.getBuffer();int stride=VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL.getVertexSize();
                            for(int i=0;i<n;i++) {
                                double radius=0;
                                for(int axis=0;axis<3;axis++) { float value=data.getFloat(i*stride+axis*4);require(Float.isFinite(value),"Nonfinite Stone vertex");radius+=value*value; }
                                if(age>=20)require(Math.sqrt(radius)<=com.anton.elementalwands.util.StoneClusterRules.radius(mass)+.001,"Stone mesh exceeds collision radius");
                            }
                        }
                    }return null;
                });
            StoneClusterRenderer.submitMesh(state,new MatrixStack(),queue);
            require(count[0]==1,"Stone mesh stopped batching");
        }
        System.out.println("STONE CLUSTER CLIENT MESH CHECKS PASSED");
    }
    private static void require(boolean condition,String message) { if (!condition) throw new AssertionError(message); }
}
