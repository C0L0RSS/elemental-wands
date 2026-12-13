package com.anton.elementalwands.client;

import com.anton.elementalwands.data.EWAttachments;
import com.anton.elementalwands.entity.roc.*;
import com.anton.elementalwands.registry.ModEntities;
import com.anton.elementalwands.summit.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.SoundInstance;
import net.minecraft.client.util.ScreenshotRecorder;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.resource.DataConfiguration;
import net.minecraft.resource.featuretoggle.FeatureFlags;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.math.*;
import net.minecraft.world.*;
import net.minecraft.world.gen.*;
import net.minecraft.world.level.LevelInfo;
import org.lwjgl.glfw.GLFW;

/** Hidden native screenshot rehearsal on the authored summit, with a scripted dummy challenger. */
public final class StormRocClientSmoke implements ClientModInitializer {
    private final Set<String> aerialCalls = new HashSet<>();

    private void listenForCalls(MinecraftClient client) {
        client.getSoundManager().registerListener((sound, set, range) -> {
            var id = sound.getId();
            if (id.getNamespace().equals("elementalwands") && id.getPath().startsWith("entity.storm_roc.")
                    && sound.getSound().getIdentifier().getNamespace().equals("elementalwands")
                    && !sound.isRelative() && sound.getAttenuationType() == SoundInstance.AttenuationType.LINEAR
                    && sound.getCategory() == SoundCategory.HOSTILE && range >= 16 * StormRocRules.SPIRE_CALL_VOLUME)
                aerialCalls.add(id.getPath().substring("entity.storm_roc.".length()));
        });
    }

    private boolean started, entered, arranged, done;
    private int ticks, scene=-1, warmup;
    private volatile String failure;
    private volatile boolean ready;
    private StormRocEntity serverBoss;
    private ServerPlayerEntity target;
    private BlockPos centre;
    private final AtomicInteger completedShots=new AtomicInteger();
    private int requestedShots;
    private final Set<String> phaseShots=new HashSet<>();
    private boolean stormChecked,stormHeld,synced;
    private volatile long fightStart;
    private boolean sawBoss,sawEffects,partsChecked;
    private boolean sawFlightScan,sawFlightFocus,sawFlightRelease;
    private int flightCameraAt=-1,landingCameraAt=-1,challengerMovedAt=-1,focusedAt=-1,focusedPlayer=-1,releaseTicks;
    private String focusedPose;
    /** Client ticks into the fight's opening summon, before the timeline's scenes begin. */
    private int opening;
    private long focusedPoseAt;
    private float spireLandTick=-1;
    private volatile Map<Integer,Vec3d> serverParts=Map.of();
    private int matchingPartFrames;
    private final Set<String> poses=new HashSet<>();
    private final Set<RocEffectEntity.Kind> effects=EnumSet.noneOf(RocEffectEntity.Kind.class);
    public void onInitializeClient(){ClientTickEvents.END_CLIENT_TICK.register(this::tick);}
    private void tick(MinecraftClient c){
        if(done||c.getOverlay()!=null)return;
        try{
            if(++ticks>9000)throw new AssertionError("Roc client timeout at scene "+scene);
            if(!started){
                // Hidden rehearsals must be silent too; this run has its own options file.
                c.options.getSoundVolumeOption(SoundCategory.MASTER).setValue(0.0);
                c.getSoundManager().stopAll();
                listenForCalls(c);
                started=true;c.options.pauseOnLostFocus=false;c.options.tutorialStep=net.minecraft.client.tutorial.TutorialStep.NONE;
                c.options.getNarrator().setValue(net.minecraft.client.option.NarratorMode.OFF);c.getNarratorManager().clear();c.options.write();
                c.options.getViewDistance().setValue(16);c.options.getFov().setValue(70);
                GLFW.glfwSetWindowSize(c.getWindow().getHandle(),1280,720);GLFW.glfwHideWindow(c.getWindow().getHandle());
                c.createIntegratedServerLoader().createAndStart("roc-"+System.currentTimeMillis(),
                    new LevelInfo("Storm Roc native rehearsal",GameMode.CREATIVE,false,Difficulty.NORMAL,true,new GameRules(FeatureFlags.DEFAULT_ENABLED_FEATURES),DataConfiguration.SAFE_MODE),
                    new GeneratorOptions(4011L,true,false),WorldPresets::createDemoOptions,null);return;
            }
            if(c.world==null||c.player==null||c.getServer()==null)return;
            if(failure!=null)throw new AssertionError(failure);
            var server=c.getServer();UUID id=c.player.getUuid();
            c.setScreen(null);WandWelcome.reset();c.options.hudHidden=true;
            if(!entered){entered=true;onServer(server,()->{
                var player=server.getPlayerManager().getPlayer(id);player.setAttached(EWAttachments.WELCOME_SEEN,true);
                server.getCommandManager().parseAndExecute(player.getCommandSource(),"ew summit enter");
            });return;}
            if(c.world.getRegistryKey()!=StormSummit.WORLD)return;
            if(!arranged){
                // Put the camera at its first mark and finish loading terrain before
                // the server starts the short opening call, bolt and dive sequence.
                if (++warmup == 1) onServer(server, () -> {
                    var observer = server.getPlayerManager().getPlayer(id);
                    centre = StormSummit.nearestCentre(observer.getEntityPos());
                    observer.changeGameMode(GameMode.SPECTATOR);
                    camera(server, id, 24, 142, -60, 2, 140, -88);
                });
                if (warmup < 160 || !c.worldRenderer.isTerrainRenderComplete()) return;
                arranged=true;onServer(server,()->arrange(server,id));return;
            }
            if(!ready)return;
            // The server can be a few ticks ahead. Align the first shot with its clock.
            if(!synced){synced=true;opening=(int)Math.clamp(server.getWorld(StormSummit.WORLD).getTime()-fightStart,0,StormRocRules.SUMMON_SCREAM-1);System.out.println("Roc client timeline starts at fight tick "+opening);}
            // It opens the fight by summoning its first tornado from its home spire: framed on its
            // spire as it screams the storm down, then from the rock as the funnel touches down. The
            // timeline below starts once it is back on its perch.
            if(opening<=StormRocRules.SUMMON_TICKS){
                if(opening==StormRocRules.SUMMON_SCREAM+1)shot(c,"roc-summon-scream.png");
                if(opening==StormRocRules.SUMMON_CALL+2)onServer(server,()->camera(server,id,22,106,34,-12,114,0));
                if(opening==StormRocRules.SUMMON_CALL+16)shot(c,"roc-summon-forming.png");
                if(opening==StormRocRules.SUMMON_CALL+StormRocRules.TORNADO_FORM+2)shot(c,"roc-summon-formed.png");
                if(opening==StormRocRules.SUMMON_TICKS)onServer(server,()->camera(server,id,24,142,-60,2,140,-88));
                for(var entity:c.world.getEntities()){
                    if(entity instanceof StormRocEntity roc)poses.add(roc.poseName());
                    if(entity instanceof RocEffectEntity effect)observeEffect(effect);
                }
                opening++;return;
            }
            scene++;
            if(scene>5&&scene<760&&scene%20==0)onServer(server,()->require(serverBoss.fighting(),"Native combat timeline cancelled at scene"+scene+": "+serverBoss.status()));
            if(scene==0)onServer(server,()->camera(server,id,24,142,-60,2,140,-88));
            if(scene==25)onServer(server,()->camera(server,id,36,122,42,0,108,10));
            if(scene==220)onServer(server,()->camera(server,id,32,112,36,0,104,-6));
            // Compare repeatedly while the Roc is stuck, away from the perch where its parts
            // spawned. The client interpolates part updates, so a fast brawl pose can move the
            // head several blocks between the server sample and the client comparison.
            if(scene>=140&&scene<=170&&!partsChecked){
                onServer(server,()->{
                    Map<Integer,Vec3d> parts=new HashMap<>();
                    for(var part:server.getWorld(StormSummit.WORLD).getEntitiesByClass(
                            RocBodyPartEntity.class,new Box(centre).expand(200),p->p.owner()==serverBoss))
                        parts.put(part.getId(),part.getEntityPos());
                    serverParts=Map.copyOf(parts);
                });
                var sample=serverParts;
                boolean matching=sample.size()==2&&sample.entrySet().stream().allMatch(entry->{
                    var part=c.world.getEntityById(entry.getKey());
                    return part instanceof RocBodyPartEntity&&part.getEntityPos().distanceTo(entry.getValue())<4;
                });
                matchingPartFrames=matching?matchingPartFrames+1:0;
                partsChecked=matchingPartFrames>=3;
            }
            if(scene==171)require(partsChecked,"Client head and neck never converged with server hurtboxes in STUCK: "+serverParts);
            if(scene>=280&&(scene-280)%64==0){int action=(scene-280)/64;if(action<StormRocRules.Action.values().length)onServer(server,()->{
                target.setPosition(centre.getX()+.5,101,centre.getZ()+12.5);target.setHealth(target.getMaxHealth());target.onTeleportationDone();
                serverBoss.testAction(target,StormRocRules.Action.values()[action]);
                if(action==0)serverBoss.testTornado(centre.toCenterPos().add(-18,1,0));
                camera(server,id,28,112,34,0,104,0);
            });}
            // A close look at the textured tornado, between the bite and the first sweep.
            if(scene==328)onServer(server,()->camera(server,id,-4,104,16,-18,110,0));
            if(scene==336)shot(c,"roc-tornado.png");
            if(scene==760)onServer(server,()->{serverBoss.setHealth(serverBoss.getMaxHealth()*.5f);camera(server,id,60,140,70,0,125,0);});
            if(scene==903)onServer(server,()->camera(server,id,30,112,36,0,145,0));
            if(scene==1076)onServer(server,()->camera(server,id,62,123,70,0,157,-30));
            if(scene==1086){require(SummitStormClient.level(1)>.95,"Charged summit storm did not roll in: "+SummitStormClient.level(1));stormChecked=true;shot(c,"roc-storm-sky.png");}
            if(scene==1096)onServer(server,()->camera(server,id,58,133,62,0,106,0));
            if(scene==1116)shot(c,"roc-storm-tornadoes.png");
            if(scene==1156&&challengerMovedAt>=0)onServer(server,()->{target.setPosition(centre.getX()+.5,101,centre.getZ()+12.5);target.onTeleportationDone();});
            if(scene==1166)onServer(server,()->{require(serverBoss.phaseTwo(),"Chain rehearsal began before phase two");serverBoss.testChain();camera(server,id,45,134,55,0,108,12);});
            if(scene==1386)onServer(server,()->camera(server,id,35,101,25,-25,106,-20));
            if(scene==1396)shot(c,"roc-storm-ground.png");
            var clientBoss=c.world.getEntities().iterator();while(clientBoss.hasNext()){
                var entity=clientBoss.next();if(entity instanceof StormRocEntity roc){sawBoss=true;poses.add(roc.poseName());if(roc.poseName().equals("flight")||roc.poseName().equals("spire_flight"))observeFlight(c,roc);if(roc.poseName().equals("land"))observeLanding(c,roc);}if(entity instanceof RocEffectEntity effect)observeEffect(effect);
            }
            // Use synchronized effect ages for brief phase-two shots, allowing the server camera
            // teleport to reach the client before the framebuffer is captured.
            for(var entity:c.world.getEntities()){
                if(entity instanceof RocEffectEntity e){
                    if(e.kind()==RocEffectEntity.Kind.CHARGE_BOLT&&e.effectTicks(0)>=3&&e.effectTicks(0)<6&&scene<1086&&phaseShots.add("charge"))shot(c,"roc-charge-bolt.png");
                    if(e.kind()==RocEffectEntity.Kind.DIVE_MARKER&&scene>1166&&scene<1226){
                        if(e.effectTicks(0)<5)onServer(server,()->camera(server,id,e.getX()-centre.getX()+35,128,e.getZ()-centre.getZ()+38,e.getX()-centre.getX(),102,e.getZ()-centre.getZ()));
                        if(e.effectTicks(0)>=8&&phaseShots.add("mark"))shot(c,"roc-chain-mark.png");
                    }
                    if(e.kind()==RocEffectEntity.Kind.AIR_RING&&e.effectTicks(0)>=4&&e.effectTicks(0)<10){
                        if(scene>65&&scene<125&&phaseShots.add("dive-impact"))shot(c,"roc-dive-impact.png");
                        if(scene>1220&&scene<1256&&phaseShots.add("slam"))shot(c,"roc-chain-slam.png");
                        int scream=280+3*64+StormRocRules.Action.SCREAM.impact;
                        int wing=280+4*64+StormRocRules.Action.WING.impact;
                        if(scene>=scream&&scene<scream+20&&phaseShots.add("scream-rings"))shot(c,"roc-scream-air-rings.png");
                        if(scene>=wing&&scene<wing+20&&phaseShots.add("wing-rings"))shot(c,"roc-thunderclap-air-rings.png");
                    }
                    if(e.kind()==RocEffectEntity.Kind.DIVE_MARKER&&scene<100&&e.effectTicks(0)>=15&&phaseShots.add("dive-warning"))
                        shot(c,"roc-dive-warning.png");
                }
                if(entity instanceof StormRocEntity roc&&roc.poseName().equals("hop")&&scene>1234&&scene<1316){
                    // It rips free SMASH_PAUSE after the first slam (scene 1226).
                    if(scene<1245)onServer(server,()->camera(server,id,roc.getX()-centre.getX()+38,125,roc.getZ()-centre.getZ()+45,roc.getX()-centre.getX(),roc.getY()+5,roc.getZ()-centre.getZ()));
                    if(scene>=1250&&phaseShots.add("hop"))shot(c,"roc-chain-hop.png");
                }
            }
            if(scene==20){require(c.world.getPlayerByUuid(target.getUuid())!=null,"Scripted gaze target never spawned on the client");shot(c,"roc-perched.png");}
            if(scene==130)shot(c,"roc-stuck.png");
            for(int i=0;i<StormRocRules.Action.values().length;i++){
                var action=StormRocRules.Action.values()[i];
                if(scene==280+i*64+action.impact+2)shot(c,"roc-"+action.pose+".png");
            }
            if(scene==790)shot(c,"roc-takeoff.png");
            // The Raptor Strike's shadow on the rock while it is in the air, 30 blocks out.
            if(scene==1536){stormHeld=SummitStormClient.level(1)>.95;onServer(server,()->{
                target.setPosition(centre.getX()+.5,101,centre.getZ()+30.5);target.onTeleportationDone();
                serverBoss.testAction(target,StormRocRules.Action.POUNCE);camera(server,id,26,112,44,0,101,26);});}
            if(scene==1536+StormRocRules.POUNCE_LAUNCH+10)shot(c,"roc-raptor-shadow.png");
            if(scene==1640)onServer(server,()->{startSky(StormRocBrain.SkyMove.FLYBY);camera(server,id,30,128,-10,0,101,10);});
            if(scene==1940)onServer(server,()->{startSky(StormRocBrain.SkyMove.SWOOP);camera(server,id,38,130,-65,0,130,-68);});
            if(scene==2250)onServer(server,()->{startSky(StormRocBrain.SkyMove.GALE);camera(server,id,30,122,-22,0,114,-42);});
            if(scene==2450)onServer(server,()->{startSky(StormRocBrain.SkyMove.VOLLEY);camera(server,id,25,119,-21,0,107,0);});
            observeSky(c,server,id);

            if(scene>=2730&&completedShots.get()==requestedShots){
                require(sawBoss&&sawEffects,"No synchronized Roc or effects reached the native client");
                require(poses.containsAll(Set.of("perched","summon","land","flight","spire_flight","dive","stuck","bite","swing_left","swing_right","scream","wing","pounce","stampede","takeoff","hop","swoop","gale")),"Requested tracked poses missing from native client: "+poses);
                require(effects.containsAll(Set.of(RocEffectEntity.Kind.TORNADO,RocEffectEntity.Kind.DIVE_MARKER,RocEffectEntity.Kind.AIR_RING,RocEffectEntity.Kind.SCREAM,RocEffectEntity.Kind.CHARGE_BOLT,RocEffectEntity.Kind.STORM_BOLT,RocEffectEntity.Kind.CALL_BOLT,RocEffectEntity.Kind.SHADOW,RocEffectEntity.Kind.LANE,RocEffectEntity.Kind.FEATHER)),"Required tracked effect kinds missing: "+effects);
                require(sawFlightScan,"Authored flying Roc clip never looked down toward the ground");
                require(sawFlightFocus,"Flying Roc never focused a player below beyond its authored scan");
                require(sawFlightRelease,"Flying Roc never released its player focus back to the authored scan within the same clip");
                require(phaseShots.containsAll(Set.of("charge","flight-look","spire-land","mark","slam","hop",
                        "dive-warning","dive-impact","scream-rings","wing-rings","pass-warning","pass",
                        "swoop-approach","swoop-strike","gale","feathers-flying","feathers-stuck")),
                        "Required timed screenshots missing: "+phaseShots);
                require(requestedShots==35,"Expected 35 native screenshots, requested "+requestedShots);
                require(stormChecked&&stormHeld,"Storm level did not remain above.95");
                require(partsChecked,"Client hurtbox positions were never compared");
                require(aerialCalls.containsAll(Set.of("flyby.warn", "talons.approach", "gale.warn", "volley.warn",
                        "voice.caw", "charge.arrive")), "Missing long-range directional calls, heard " + aerialCalls);
                System.out.println("Verified summit calls at the client: " + aerialCalls);
                Files.writeString(Path.of("ROC_CLIENT_PASSED.txt"),"Scripted native summit rehearsal: "+completedShots.get()+" completed screenshots; phase two storm held above .95="+stormHeld+"; synchronized Roc, effects "+effects+" and poses "+poses+"; authored flight scan, player focus and release checked; landing clip tick="+spireLandTick+"; client head/neck hurtboxes follow the server's. Not human input or Lunar balance approval.\n");
                done=true;c.scheduleStop();
            }
        }catch(Throwable error){error.printStackTrace();try{Files.writeString(Path.of("ROC_CLIENT_FAILED.txt"),error+"\n");}catch(Exception ignored){}done=true;c.scheduleStop();}
    }
    private void arrange(MinecraftServer server,UUID observer)throws Exception{
        var camera=server.getPlayerManager().getPlayer(observer);var world=server.getWorld(StormSummit.WORLD);
        for(int x=-8;x<=8;x++)for(int z=-8;z<=8;z++){world.getChunk((centre.getX()>>4)+x,z);world.setChunkForced((centre.getX()>>4)+x,z,true);}
        var helper=com.anton.elementalwands.arena.GuardianNaveSmokeMod.class.getDeclaredMethod("player",MinecraftServer.class,ServerWorld.class,UUID.class,String.class,double.class,double.class,double.class);
        helper.setAccessible(true);target=(ServerPlayerEntity)helper.invoke(null,server,world,UUID.randomUUID(),"RocRehearsal",centre.getX()+.5,101,12.5);
        target.setLoaded(true);target.onTeleportationDone();target.setNoGravity(true);target.getAttributeInstance(EntityAttributes.MAX_HEALTH).setBaseValue(10000);target.setHealth(10000);target.getAbilities().invulnerable=true;target.sendAbilitiesUpdate();
        target.changeGameMode(GameMode.SURVIVAL);target.getAbilities().invulnerable=true;target.sendAbilitiesUpdate();
        // The server-only helper bypasses normal login. Advertise it before its spawn so
        // the native client can render it and the Roc can actually watch this player.
        camera.networkHandler.sendPacket(net.minecraft.network.packet.s2c.play.PlayerListS2CPacket.entryFromPlayer(List.of(target)));
        camera.networkHandler.sendPacket(new net.minecraft.network.packet.s2c.play.EntitySpawnS2CPacket(target.getId(),target.getUuid(),target.getX(),target.getY(),target.getZ(),target.getPitch(),target.getYaw(),target.getType(),0,target.getVelocity(),target.getHeadYaw()));
        com.anton.elementalwands.entity.roc.StormRocFightLog.setEnabled(true);serverBoss=new StormRocEntity(ModEntities.STORM_ROC,world);serverBoss.startFight(centre,List.of(target));fightStart=world.getTime();require(serverBoss.eligible(target),"Scripted survival target was not eligible");world.spawnEntity(serverBoss);
        ready=true;
    }
    private void camera(MinecraftServer server,UUID id,double x,double y,double z,double tx,double ty,double tz){
        var player=server.getPlayerManager().getPlayer(id);double dx=tx-x,dz=tz-z,dy=ty-y;
        float yaw=(float)Math.toDegrees(Math.atan2(-dx,dz)),pitch=(float)-Math.toDegrees(Math.atan2(dy,Math.hypot(dx,dz)));
        player.networkHandler.requestTeleport(centre.getX()+x,y,centre.getZ()+z,yaw,pitch);player.setHeadYaw(yaw);player.setNoGravity(true);
    }
    private void observeFlight(MinecraftClient c,StormRocEntity roc){
        // The phase change's takeoff climbs straight from wherever the brawl left it, so its flight
        // faces no fixed way: stand the challenger on the rock ahead of and below it, so its gaze has
        // someone in front of it to find. The chain rehearsal puts the challenger back.
        if(scene>780&&scene<1086&&roc.poseName().equals("flight")&&!sawFlightFocus&&challengerMovedAt<0){
            challengerMovedAt=scene;
            onServer(c.getServer(),()->{double a=Math.toRadians(serverBoss.getYaw());
                target.setPosition(serverBoss.getX()-Math.sin(a)*22,101,serverBoss.getZ()+Math.cos(a)*22);target.onTeleportationDone();});
        }
        var forward=StormRocMotion.bill(StormRocMotion.frame(roc,1).channels());
        var plain=StormRocMotion.bill(StormRocPose.pose(roc.poseName(),roc.poseTicks(1)));
        sawFlightScan|=plain.y<-.20;
        boolean released=false;
        for(var player:c.world.getPlayers()){
            if(!player.isAlive()||player.isSpectator()||player.isCreative())continue;
            Vec3d d=player.getEyePos().subtract(roc.socket("head"));if(d.y>=-4)continue;
            double a=Math.toRadians(roc.getYaw()),cs=Math.cos(a),sn=Math.sin(a);
            var aim=new org.joml.Vector3d(d.x*cs+d.z*sn,d.y,d.x*sn-d.z*cs).normalize();
            // A later matching authored direction only proves release when that direction
            // is still clearly different from the player it had focused, in this same clip.
            if(player.getId()==focusedPlayer&&roc.poseName().equals(focusedPose)&&roc.poseStart()==focusedPoseAt&&scene>focusedAt&&forward.dot(plain)>.995&&plain.dot(aim)<.93)released=true;
            if(forward.dot(aim)>.97&&forward.dot(aim)>plain.dot(aim)+.04){
                sawFlightFocus=true;
                if(focusedAt<0||!roc.poseName().equals(focusedPose)||roc.poseStart()!=focusedPoseAt){
                    focusedAt=scene;focusedPlayer=player.getId();focusedPose=roc.poseName();focusedPoseAt=roc.poseStart();
                }
                if(scene>800&&scene<1086&&!phaseShots.contains("flight-look")){
                    if(flightCameraAt<0){
                        flightCameraAt=scene;
                        double x=roc.getX()-centre.getX(),z=roc.getZ()-centre.getZ(),y=roc.getY()+4;
                        onServer(c.getServer(),()->camera(c.getServer(),c.player.getUuid(),x+16,101.6,z+24,x,y,z));
                    }else if(scene>=flightCameraAt+4){
                        phaseShots.add("flight-look");shot(c,"roc-flight-look-down.png");
                    }
                }
            }
        }
        releaseTicks=released?releaseTicks+1:0;
        sawFlightRelease|=releaseTicks>=3;
    }
    private void startSky(StormRocBrain.SkyMove move) {
        serverBoss.stopFight();
        target.setPosition(centre.getX()+.5,101,centre.getZ()+.5);
        target.setVelocity(Vec3d.ZERO);
        target.onTeleportationDone();
        serverBoss.startFight(centre,List.of(target));
        require(serverBoss.testSky(move),"Could not rehearse "+move+": "+serverBoss.status());
    }

    private void observeSky(MinecraftClient c,MinecraftServer server,UUID id) {
        boolean hovering = false;
        if (scene>=2250&&scene<2410) {
            for (var entity:c.world.getEntities()) {
                if (entity instanceof StormRocEntity roc && roc.poseName().equals("gale")) {
                    hovering = true;
                    break;
                }
            }
        }
        for(var entity:c.world.getEntities()){
            if(entity instanceof StormRocEntity roc&&scene>=1940&&scene<2250){
                float age=roc.poseTicks(1);
                if(roc.poseName().equals("spire_flight")&&age>=25&&phaseShots.add("swoop-approach")){
                    shot(c,"roc-swoop-approach.png");
                    onServer(server,()->camera(server,id,30,111,18,0,104,0));
                }
                if(roc.poseName().equals("swoop")&&age>=StormRocRules.SWOOP_STRIKE&&phaseShots.add("swoop-strike"))
                    shot(c,"roc-swoop-strike.png");
            }
            if(!(entity instanceof RocEffectEntity e))continue;
            float age=e.effectTicks(0);
            if(e.kind()==RocEffectEntity.Kind.LANE&&scene>=1640&&scene<1940){
                double off=Math.hypot(e.getX()-centre.getX()-.5,e.getZ()-centre.getZ()-.5);
                if(off<2.1&&age>=12&&age<e.warningTicks()-20&&phaseShots.add("pass-warning"))
                    shot(c,"roc-pass-lane.png");
                if(off<2.1&&age>=e.warningTicks()-12&&age<e.warningTicks()-8&&phaseShots.add("pass-camera"))
                    onServer(server,()->camera(server,id,34,110,22,0,108,0));
                if(off<2.1&&age>=e.warningTicks()+1&&age<e.duration()&&phaseShots.add("pass"))
                    shot(c,"roc-pass-strafe.png");
            }
            if(e.kind()==RocEffectEntity.Kind.AIR_RING&&hovering&&age>=5&&age<12
                    &&phaseShots.add("gale"))shot(c,"roc-gale-hover.png");
            if(e.kind()==RocEffectEntity.Kind.FEATHER&&scene>=2450){
                if(age>=e.warningTicks()*.6&&age<e.warningTicks()*.8&&phaseShots.add("feathers-flying"))
                    shot(c,"roc-feathers-flight.png");
                if(age>=e.warningTicks()+5&&phaseShots.add("feathers-stuck"))
                    shot(c,"roc-feathers-stuck.png");
            }
        }
    }

    private void observeEffect(RocEffectEntity effect) {
        sawEffects = true;
        effects.add(effect.kind());
        require(effect.shouldRender(100*100),"Tracked Roc effect was distance-culled at 100 blocks: "+effect.kind());
    }

    private void observeLanding(MinecraftClient c,StormRocEntity roc){
        if(phaseShots.contains("spire-land"))return;
        float tick=roc.poseTicks(1);
        // Its landing flares on the way in; the camera frames the spire once it has touched down.
        int touch=StormRocRules.LAND_LEAD;
        if(landingCameraAt<0&&tick>=touch&&tick<=touch+3){
            landingCameraAt=scene;
            double x=roc.getX()-centre.getX(),z=roc.getZ()-centre.getZ(),y=roc.getY()+4;
            onServer(c.getServer(),()->camera(c.getServer(),c.player.getUuid(),x+24,y,z+38,x,y,z));
        }else if(landingCameraAt>=0&&scene>=landingCameraAt+4&&tick>=touch+4&&tick<=touch+12){
            spireLandTick=tick;phaseShots.add("spire-land");shot(c,"roc-spire-land.png");
        }
    }
    private void onServer(MinecraftServer server,Checked action){server.execute(()->{try{action.run();}catch(Throwable error){failure=error.toString();}});}
    private interface Checked{void run()throws Exception;}
    private void shot(MinecraftClient c,String name){requestedShots++;ScreenshotRecorder.saveScreenshot(c.runDirectory,name,c.getFramebuffer(),1,message->completedShots.incrementAndGet());}
    private static void require(boolean value,String message){if(!value)throw new AssertionError(message);}
}
