package com.anton.elementalwands.client.renderer;

import com.anton.elementalwands.arena.GuardianArenaManager;
import com.anton.elementalwands.arena.ShatteredNave;
import com.anton.elementalwands.church.*;
import com.anton.elementalwands.client.*;
import com.anton.elementalwands.data.EWAttachments;
import com.anton.elementalwands.registry.*;
import java.nio.file.*;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicInteger;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.block.Block;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.ScreenshotRecorder;
import net.minecraft.resource.DataConfiguration;
import net.minecraft.resource.featuretoggle.FeatureFlags;
import net.minecraft.util.math.*;
import net.minecraft.world.*;
import net.minecraft.world.gen.GeneratorOptions;
import net.minecraft.world.gen.WorldPresets;
import net.minecraft.world.level.LevelInfo;

/** The church portal, its targeting hint, a walk through it and a safe return in a disposable world. */
public final class GuardianPedestalClientSmoke {
    private int ticks,sceneTicks,floor;private boolean started,arranged,done;
    private volatile boolean ready,left;private volatile GuardianChurchManager.Site site;
    private final boolean record = Boolean.getBoolean("ew.guardian.portalRecord");
    private final String frames = "guardian-portal-" + System.currentTimeMillis();
    private final AtomicInteger savedFrames = new AtomicInteger();
    private boolean leaveRequested;
    public static void start(MinecraftClient client) {
        var fixture=new GuardianPedestalClientSmoke();ClientTickEvents.END_CLIENT_TICK.register(fixture::tick);
        client.options.pauseOnLostFocus=false;client.options.hudHidden=false;
    }
    private void tick(MinecraftClient c) {
        if(done || c.getOverlay()!=null)return;
        try {
            if(++ticks>1800)throw new AssertionError("Portal round trip timed out. Scene tick "+sceneTicks+", left Nave "+left);
            if(!started) {
                started=true;
                c.options.getSoundVolumeOption(net.minecraft.sound.SoundCategory.MASTER).setValue(0.0);
                c.options.getNarrator().setValue(net.minecraft.client.option.NarratorMode.OFF);
                c.options.write();
                org.lwjgl.glfw.GLFW.glfwHideWindow(c.getWindow().getHandle());
                if (record) {
                    org.lwjgl.glfw.GLFW.glfwSetWindowSize(c.getWindow().getHandle(),1280,720);
                    Files.createDirectories(c.runDirectory.toPath().resolve("screenshots").resolve(frames));
                }
                c.createIntegratedServerLoader().createAndStart("guardian-pedestal-"+System.currentTimeMillis(),
                        new LevelInfo("Guardian courtyard verification",GameMode.SURVIVAL,false,Difficulty.NORMAL,true,
                                new GameRules(FeatureFlags.DEFAULT_ENABLED_FEATURES),DataConfiguration.SAFE_MODE),
                        new GeneratorOptions(812L,false,false),WorldPresets::createTestOptions,null);return;
            }
            if(c.world==null || c.player==null || c.getServer()==null)return;
            var server=c.getServer();var uuid=c.player.getUuid();
            if(!arranged) {
                arranged=true;server.execute(()->{
                    var w=server.getOverworld();floor=w.getTopY(Heightmap.Type.MOTION_BLOCKING,0,0);
                    for(int x=-3;x<=3;x++)for(int z=-2;z<=4;z++){w.getChunk(x,z);w.setChunkForced(x,z,true);}
                    var anchor=new BlockPos(0,floor+1,0);
                    for(var e:ChurchLayout.blocks(false).entrySet())w.setBlockState(anchor.add(e.getKey()),e.getValue(),Block.NOTIFY_LISTENERS|Block.FORCE_STATE);
                    var pos=anchor.add(ChurchLayout.PORTAL);
                    GuardianChurchManager.discover(w,pos,w.getBlockState(pos));
                    site=GuardianChurchManager.sites().stream().filter(s->s.anchor().equals(anchor)).findFirst().orElseThrow();
                    w.setTimeOfDay(6000);w.setWeather(0,6000,false,false);
                    var p=server.getPlayerManager().getPlayer(uuid);p.setAttached(EWAttachments.WELCOME_SEEN,true);
                    var court=Vec3d.ofBottomCenter(site.at(-3,-1,-15));
                    p.networkHandler.requestTeleport(court.x,court.y,court.z,0,0);
                    ready=true;
                });return;
            }
            if(!ready)return;
            int t=++sceneTicks;
            WandWelcome.reset();c.setScreen(null);
            if (t<=40) {
                c.options.hudHidden=true;
                aim(c,Vec3d.ofCenter(site.at(0,3,-4)).add(-.5,-1,0));
                if (t==37) {
                    require(c.world.isAir(site.socket()) && c.world.isAir(site.socket().down()) && c.world.isAir(site.offering()),
                            "The pedestal or chest still blocks the statue");
                    require(c.world.getBlockState(site.at(0,3,-4)).isOf(net.minecraft.block.Blocks.STONE_BRICKS),"Statue chest is not plain stone brick");
                    screenshot(c,"guardian-courtyard.png");
                }
                if (t==40) {
                    c.options.hudHidden=false;
                    server.execute(()->{
                        var court=Vec3d.ofBottomCenter(site.portal().north(9));
                        server.getPlayerManager().getPlayer(uuid).networkHandler.requestTeleport(court.x,court.y,court.z,0,0);
                    });
                }
                return;
            }
            int walkAt = record ? 170 : 90;
            if(t<=walkAt)aim(c,Vec3d.ofBottomCenter(site.portal()).add(0,3.2,0));
            if(t==65) {
                require(c.world.getBlockState(site.portal()).isOf(ModBlocks.GUARDIAN_PORTAL),"Missing church portal");
                require(BossPortalHint.message(c)!=null,"Missing walk-through hint");
                screenshot(c,"guardian-portal-hint.png");
            }
            if(t==72)c.options.hudHidden=true;
            if(t==80)screenshot(c,"guardian-portal.png");
            if(record && t>=80 && t<160 && t%2==0) {
                String name=String.format(Locale.ROOT,"%s/frame-%04d.png",frames,(t-80)/2);
                ScreenshotRecorder.saveScreenshot(c.runDirectory,name,c.getFramebuffer(),1,text->savedFrames.incrementAndGet());
            }
            if(t<walkAt)return;
            var world=c.world.getRegistryKey();
            boolean open=world==World.OVERWORLD && c.world.getBlockState(site.portal()).isOf(ModBlocks.GUARDIAN_PORTAL)
                    && site.phase==GuardianChurchManager.Phase.RUINED;
            c.options.forwardKey.setPressed(!leaveRequested && open);
            if(!leaveRequested && world==ShatteredNave.WORLD) {
                leaveRequested=true;
                server.execute(()->{
                    var p=server.getPlayerManager().getPlayer(uuid);
                    if(GuardianArenaManager.inRealm(p)) {GuardianArenaManager.leave(p);left=true;}
                });
            }
            if(left && open && (!record || savedFrames.get()==40)) {
                require(c.player.getEntityPos().distanceTo(Vec3d.ofBottomCenter(site.portal().north(5)))<2,"Missed safe courtyard return");
                Files.writeString(Path.of("GUARDIAN_PEDESTAL_WORLD_PASSED.txt"),
                        "Walk-through hint, real forward input, native Nave arrival, courtyard return and wipe reset passed.\n"
                                +(record ? "Frames: screenshots/"+frames+"\n" : ""));
                done=true;
                c.scheduleStop();
            }
        } catch(Throwable e){done=true;c.options.forwardKey.setPressed(false);e.printStackTrace();try{Files.writeString(Path.of("FLOOR_CLIENT_FAILED.txt"),e.toString());}catch(Exception ignored){}c.scheduleStop();}
    }
    private static void aim(MinecraftClient c,Vec3d target) {
        var delta=target.subtract(c.player.getEyePos());c.player.setYaw((float)Math.toDegrees(Math.atan2(-delta.x,delta.z)));
        c.player.setPitch((float)-Math.toDegrees(Math.atan2(delta.y,delta.horizontalLength())));
    }
    private static void screenshot(MinecraftClient c,String name){ScreenshotRecorder.saveScreenshot(c.runDirectory,name,c.getFramebuffer(),1,text->{});}
    private static void require(boolean ok,String message){if(!ok)throw new AssertionError(message);}
}
