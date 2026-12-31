package com.anton.elementalwands.client;

import com.anton.elementalwands.data.*;
import com.anton.elementalwands.item.AbstractWandItem;
import com.anton.elementalwands.network.ModNetworking;
import com.anton.elementalwands.registry.ModItems;
import com.anton.elementalwands.util.*;
import java.nio.file.*;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.ScreenshotRecorder;
import net.minecraft.item.ItemStack;
import net.minecraft.resource.DataConfiguration;
import net.minecraft.resource.featuretoggle.FeatureFlags;
import net.minecraft.util.Hand;
import net.minecraft.util.math.*;
import net.minecraft.world.*;
import net.minecraft.world.gen.GeneratorOptions;
import net.minecraft.world.gen.WorldPresets;
import net.minecraft.world.level.LevelInfo;
import org.lwjgl.glfw.GLFW;

/** Disposable integrated-world input, synchronized flight and actual rendering checks. */
public final class FireLeapClientSmoke implements ClientModInitializer {
    private int ticks,scene;private boolean started,arranged,done;private volatile boolean ready;
    private int floor;private Vec3d target;private boolean sawFlight;private double peak;
    public void onInitializeClient() { ClientTickEvents.END_CLIENT_TICK.register(this::tick); }
    private void tick(MinecraftClient c) {
        if(done || c.getOverlay()!=null)return;
        try {
            if(++ticks>1600)throw new AssertionError("Client fixture timed out");
            if(!started) {
                started=true;c.options.pauseOnLostFocus=false;
                c.options.tutorialStep=net.minecraft.client.tutorial.TutorialStep.NONE;
                c.createIntegratedServerLoader().createAndStart("fire-leap-"+System.currentTimeMillis(),
                        new LevelInfo("Fire Leap verification",GameMode.SURVIVAL,false,Difficulty.NORMAL,true,
                                new GameRules(FeatureFlags.DEFAULT_ENABLED_FEATURES),DataConfiguration.SAFE_MODE),
                        new GeneratorOptions(812L,false,false),WorldPresets::createTestOptions,null);return;
            }
            if(c.world==null || c.player==null || c.getServer()==null)return;
            var server=c.getServer();
            if(!arranged) {
                arranged=true;var uuid=c.player.getUuid();
                server.execute(()->{
                    var w=server.getOverworld();floor=w.getTopY(Heightmap.Type.MOTION_BLOCKING,0,0)+2;
                    for(int x=-9;x<=9;x++)for(int z=-8;z<=68;z++) {
                        w.setBlockState(new BlockPos(x,floor-1,z),Blocks.STONE_BRICKS.getDefaultState());
                        for(int y=0;y<12;y++)w.setBlockState(new BlockPos(x,floor+y,z),Blocks.AIR.getDefaultState());
                    }
                    w.setTimeOfDay(6000);w.setWeather(0,6000,false,false);
                    var p=server.getPlayerManager().getPlayer(uuid);p.setAttached(EWAttachments.WELCOME_SEEN,true);p.setAttached(EWAttachments.AFFINITY,"FIRE");
                    p.setStackInHand(Hand.MAIN_HAND,new ItemStack(ModItems.FRACTURED_WAND));
                    WandProgression.earn(p,WizardAffinity.FIRE,500);WandProgression.purchase(p,"FIRE","fire_hop");WandLoadouts.equip(p,"FIRE",1,"fire_hop");
                    ModNetworking.syncPlayerData(p);p.networkHandler.requestTeleport(.5,floor,.5,0,10);
                    ready=true;
                });return;
            }
            if(!ready)return;
            int t=++scene;
            if(t<45) { WandWelcome.reset();c.setScreen(null); }
            if(t>=45 && t<=85) { c.player.setYaw(0);c.player.setPitch(0); }
            if(t==45)GLFW.glfwFocusWindow(c.getWindow().getHandle());
            if(t==50) {
                WandControls.reset();require(c.isWindowFocused(),"Test window not focused");
                require(WandControls.input(true,1,GLFW.GLFW_PRESS),"Technique press unhandled");
                require(WandControls.aimingLeap(),"Aim did not start");
                target=FireLeapRules.target(c.player);require(FireLeapRules.validTarget(c.player,target),"Client destination invalid "+target+" position="+c.player.getEntityPos()+" floor="+floor+" pitch="+c.player.getPitch());
            }
            if(t==51)require(target.subtract(c.player.getEntityPos()).horizontalLength()>FireLeapRules.RANGE-1,"Client aim did not reach the range cap");
            if(t==65) {
                require(c.player.getAttached(EWAttachments.LANDING_CUE)==null,"Aim showed protection before commit");
                screenshot(c,"fire-leap-aim.png");
            }
            if(t==70) {
                var inventory = c.player.getInventory();
                int slot = inventory.getSelectedSlot();
                inventory.setSelectedSlot((slot + 1) % 9);
                require(!WandControls.aimingLeap(),"A slot change kept the preview active");
                WandControls.clear();
                inventory.setSelectedSlot(slot);
                require(!WandControls.aimingLeap(),"Cancel left preview active");
            }
            if(t==75) {
                require(!FireLeapClient.active(),"Cancel launched the player");
                WandControls.input(true,1,GLFW.GLFW_PRESS);
                var id = c.player.getUuid();
                server.execute(() -> AbstractWandItem.addUltimateCharge(server.getPlayerManager().getPlayer(id).getMainHandStack(), 5));
            }
            if(t==85) {
                require(AbstractWandItem.getUltimateCharge(c.player.getMainHandStack()) == 5 && WandControls.aimingLeap(),
                        "A synchronized charge gain cancelled Fire Leap");
                WandControls.input(true,1,GLFW.GLFW_RELEASE);
            }
            if(t>=86 && t<120) {
                c.player.setPitch(45);
                if(FireLeapClient.active()) {
                    sawFlight=true;peak=Math.max(peak,c.player.getY()-floor);
                    if(t==93) {
                        require(c.player.getAttached(EWAttachments.LANDING_CUE)==LandingCue.LEAP,"Missing leap cue");
                        screenshot(c,"fire-leap-flight.png");
                    }
                }
                if(t==109)screenshot(c,"fire-leap-wave.png");
            }
            if(t==130) {
                require(sawFlight && peak>6,"Client did not receive full flight "+peak);
                require(!FireLeapClient.active() && c.player.getEntityPos().distanceTo(target)<1.2,"Client missed destination "+c.player.getEntityPos()+" vs "+target);
                require(c.player.getHealth()==20,"Ordinary landing hurt caster");
                require(c.player.getAttached(EWAttachments.LANDING_CUE)==null,"Leap cue survived landing");
                sawFlight=false;peak=0;var uuid=c.player.getUuid();
                server.execute(()->{
                    var w=server.getOverworld();
                    for(int x=-1;x<=2;x++)for(int z=10;z<=13;z++)for(int y=0;y<3;y++)
                        w.setBlockState(new BlockPos(x,floor+y,z),Blocks.STONE_BRICKS.getDefaultState());
                    var p=server.getPlayerManager().getPlayer(uuid);
                    var state=FireBuildManager.state(p);state.putLong("hop_ready",0);p.setAttached(EWAttachments.FIRE_BUILD_STATE,state);
                    ModNetworking.syncFireBuild(p);p.networkHandler.requestTeleport(.5,floor,.5,0,0);
                });
            }
            if(t>=155 && t<=180) { c.player.setYaw(0);c.player.setPitch(0); }
            if(t==155) {
                WandControls.input(true,1,GLFW.GLFW_PRESS);target=FireLeapRules.target(c.player);
                require(target!=null && target.y==floor+3 && target.z>10 && target.z<11
                        && FireLeapRules.validTarget(c.player,target),"Client hidden ledge targeting failed: "+target);
            }
            if(t==170)screenshot(c,"fire-leap-ledge-aim.png");
            if(t==180)WandControls.input(true,1,GLFW.GLFW_RELEASE);
            if(t>180 && t<215 && FireLeapClient.active()) {
                sawFlight=true;peak=Math.max(peak,c.player.getY()-floor);
            }
            if(t==220) {
                require(sawFlight && peak>4 && !FireLeapClient.active() && c.player.getEntityPos().distanceTo(target)<1.2
                        && c.player.getHealth()==20,"Hidden ledge flight/landing failed: "+c.player.getEntityPos()+" vs "+target);
                screenshot(c,"fire-leap-ledge-landed.png");
                Files.writeString(Path.of("HUB_PASSED.txt"),"Actual integrated client: horizon aim at range cap, hold/preview, cancellation, release packet, synchronized full-range and hidden-ledge flights, safe landings and screenshots passed. Human combat feel pending.\n");
                done=true;c.scheduleStop();
            }
        }catch(Throwable e) { done=true;e.printStackTrace();try{Files.writeString(Path.of("HUB_FAILED.txt"),e.toString());}catch(Exception ignored){}c.scheduleStop(); }
    }
    private void screenshot(MinecraftClient c,String name) { ScreenshotRecorder.saveScreenshot(c.runDirectory,name,c.getFramebuffer(),1,text->{}); }
    private static void require(boolean b,String message) { if(!b)throw new AssertionError(message); }
}
