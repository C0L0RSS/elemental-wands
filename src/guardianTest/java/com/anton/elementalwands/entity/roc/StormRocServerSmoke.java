package com.anton.elementalwands.entity.roc;

import com.anton.elementalwands.registry.ModEntities;
import com.anton.elementalwands.util.SpellCombat;
import com.anton.elementalwands.util.NatureCombat;
import com.anton.elementalwands.util.TemporaryBlockManager;
import com.anton.elementalwands.registry.ModSpellBlocks;
import com.anton.elementalwands.util.WandProgression;
import com.anton.elementalwands.data.WizardAffinity;
import com.anton.elementalwands.summit.StormSummit;
import com.anton.elementalwands.summit.StormSummitManager;
import com.anton.elementalwands.summit.StormRocEncounter;
import net.minecraft.world.GameMode;
import net.minecraft.world.Difficulty;
import static com.anton.elementalwands.entity.roc.StormRocRules.*;
import static com.anton.elementalwands.entity.roc.RocEffectEntity.Kind.*;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import java.nio.file.*;
import java.util.*;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.item.Items;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.*;

/** Real-damage scripted regression for both phases and encounter lifecycle. */
public final class StormRocServerSmoke implements ModInitializer {
    /** A quick head attack that only puts the Roc in its brawl: it sweeps where its target first stood, so it can't follow them into a later check. */
    private static final StormRocRules.Action SETUP=StormRocRules.Action.SWING_LEFT;
    private Vec3d runFrom=Vec3d.ZERO,perchBefore=Vec3d.ZERO,passLast=Vec3d.ZERO;
    private double run,passLow;
    private int passHitAt=-1;
    private int tick, step, elapsed, melee;
    /** When the Thunder Charge under test began its skid: its run lasts as long as its distance needs. */
    private int skidAt = -1;
    private StormRocEntity boss;
    private ServerPlayerEntity target, dodge, outsider;
    private ServerWorld world;
    private RocEffectEntity tornado;
    private RocBodyPartEntity head;
    private double flowerXp;
    private float flowerHealth;
    private BlockPos fireCell;
    private TemporaryBlockManager.TemporaryPlacement firePlacement;
    private float before;
    private final Set<UUID> chainMarkers = new HashSet<>();
    private Vec3d lastMark, lastBody;
    private Vec3d skyAnchor;
    private RocEffectEntity chainMark;
    private int markerAt;
    private StormRocEntity managed;

    private int skyAttacks, gusts, fans, featherHits;
    private long lastSkyPose = Long.MIN_VALUE;
    private final Set<UUID> seenFeathers = new HashSet<>();
    private final List<RocEffectEntity> fanCentres = new ArrayList<>();
    private Vec3d fanMark, fanGap;
    private final List<String> checks = new ArrayList<>();
    private static final BlockPos CENTRE = new BlockPos(0, StormSummit.SURFACE_Y, 0);
    private static final Box AREA = new Box(-160, 50, -160, 160, 260, 160);
    public void onInitialize() {
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            try { run(server); }
            catch (Throwable error) {
                error.printStackTrace();
                try { Files.writeString(Path.of("ROC_SERVER_FAILED.txt"), "step=" + step + " elapsed=" + elapsed + "\n" + error + "\n"); } catch (Exception ignored) {}
                server.stop(false);
            }
        });
    }
    private void run(MinecraftServer server) throws Exception {
        if (++tick > 6500) throw new AssertionError("Roc server fixture timeout at " + step);
        if (tick == 25) {
            world = server.getWorld(StormSummit.WORLD);
            require(world != null, "Summit dimension missing");
            for (int x=-8;x<=8;x++) for(int z=-8;z<=8;z++){world.getChunk(x,z);world.setChunkForced(x,z,true);}
            // Mechanics fixture owns a minimal flat floor; the native fixture uses the authored summit.
            for(int x=-65;x<=65;x++)for(int z=-65;z<=65;z++)world.setBlockState(new BlockPos(x,100,z),net.minecraft.block.Blocks.STONE.getDefaultState());
            require(world.getDifficulty() == Difficulty.NORMAL, "Roc fixture requires Normal difficulty");
            StormRocFightLog.setEnabled(true);
        }
        if (tick == 28) {
            target=player(server,"RocTarget",45.5,101,.5);dodge=player(server,"RocDodge",45.5,101,12.5);outsider=player(server,"RocOutsider",45.5,101,.5);
            for(var p:List.of(target,dodge,outsider)){
                p.setLoaded(true);p.onTeleportationDone();p.setNoGravity(true);p.getHungerManager().setFoodLevel(10);
                p.getAttributeInstance(EntityAttributes.MAX_HEALTH).setBaseValue(200);p.setHealth(200);
                p.equipStack(EquipmentSlot.HEAD,Items.DIAMOND_HELMET.getDefaultStack());p.equipStack(EquipmentSlot.CHEST,Items.DIAMOND_CHESTPLATE.getDefaultStack());
                p.equipStack(EquipmentSlot.LEGS,Items.DIAMOND_LEGGINGS.getDefaultStack());p.equipStack(EquipmentSlot.FEET,Items.DIAMOND_BOOTS.getDefaultStack());
                // Dummy connections do not run the real handler's equipment-refresh tick.
                p.getAttributeInstance(EntityAttributes.ARMOR).setBaseValue(20);p.getAttributeInstance(EntityAttributes.ARMOR_TOUGHNESS).setBaseValue(8);
                require(p.getArmor()==20&&Math.abs(p.getAttributeValue(EntityAttributes.ARMOR_TOUGHNESS)-8)<.001,"Dummy diamond armor attributes were not installed");
            }
            boss=new StormRocEntity(ModEntities.STORM_ROC,world);boss.startFight(CENTRE,List.of(target,dodge));world.spawnEntity(boss);
            answerChecks();
            boss.testAction(target,SETUP);
            require(!boss.damage(world,outsider.getDamageSources().playerAttack(outsider),100),"Outsider damaged Roc");
            checks.add("Outsider cannot damage Roc");
            boss.stopFight();
            step=3;
            return;
        }
        if(boss==null)return;
        elapsed++;
        switch(step){
            case 3 -> {
                if(elapsed==5){
                    require(effects().isEmpty(),"Stop left opening effects alive");
                    boss.startFight(CENTRE,List.of(target,dodge));boss.testAction(target,SETUP);
                    target.setPosition(-10,101,.5);target.setHealth(200);target.setVelocity(Vec3d.ZERO);tornado=boss.testTornado(target.getEntityPos());
                }
                if(elapsed==6+StormRocRules.TORNADO_HOLD/2)require(target.getVelocity().y>.5&&target.getHealth()==200,"Tornado did not catch and whirl its challenger up unhurt: "+target.getVelocity());
                if(elapsed==8+StormRocRules.TORNADO_HOLD){
                    damage(200-target.getHealth(),6,"Tornado catch release diamond damage");
                    require(target.getVelocity().y>0&&target.getVelocity().multiply(1,0,1).dotProduct(CENTRE.toCenterPos().subtract(target.getEntityPos()))>0,"Tornado release did not throw inward");
                    target.setPosition(tornado.getEntityPos().x+StormRocRules.TORNADO_RADIUS*.6,101,tornado.getEntityPos().z);target.setVelocity(Vec3d.ZERO);
                }
                if(elapsed==10+StormRocRules.TORNADO_HOLD)require(target.getAttributeValue(EntityAttributes.MOVEMENT_SPEED)<.08,"Tornado winds did not slow challenger");
                if(elapsed==18+StormRocRules.TORNADO_HOLD){target.setPosition(tornado.getEntityPos().x,101,tornado.getEntityPos().z);target.setVelocity(Vec3d.ZERO);}
                if(elapsed==19+StormRocRules.TORNADO_HOLD){require(Math.abs(target.getVelocity().y)<.01,"Tornado immediately recaught/juggled released challenger");boss.stopFight();}
                if(elapsed==21+StormRocRules.TORNADO_HOLD){
                    require(Math.abs(target.getAttributeValue(EntityAttributes.MOVEMENT_SPEED)-.1)<.0001,"Tornado slow survived cancellation");
                    require(effects().isEmpty(),"Tornado survived cancellation");checks.add("Tornado catch and whirl, timed release, inward throw, winds slowing, recatch immunity and cleanup");
                    target.setPosition(30.5,101,.5);target.setVelocity(Vec3d.ZERO);target.setHealth(200);
                    boss.startFight(CENTRE,List.of(target,dodge));boss.setHealth(boss.getMaxHealth()*.74f);
                }
                // The fight opens with its summon on its spire: no tornado until it screams the storm down,
                // then one that touches down from the cloud, harmless as it forms; the second (below 75%
                // health) comes once the summon is over and the air stretch has begun.
                int open=21+StormRocRules.TORNADO_HOLD,summoned=open+StormRocRules.SUMMON_CALL+1;
                if(elapsed==summoned-3){
                    require(boss.stage()==StormRocRules.Stage.SUMMON&&boss.poseName().equals("summon"),"The fight did not open with the summon: "+boss.status()+" / "+boss.poseName());
                    require(tornadoes().isEmpty(),"A tornado appeared before the summon called it");
                }
                if(elapsed==summoned){
                    var ts=tornadoes();
                    require(ts.size()==1&&ts.getFirst().warningTicks()==StormRocRules.TORNADO_FORM&&ts.getFirst().effectTicks(0)<StormRocRules.TORNADO_FORM,"The summon did not call one forming tornado: "+ts.size());
                    require(effects().stream().anyMatch(e->e.kind()==RocEffectEntity.Kind.DISTANT_BOLT)&&effects().stream().anyMatch(e->e.kind()==RocEffectEntity.Kind.CALL_BOLT),"The summon raised no bolt, or none struck the funnel's spot");
                    target.setPosition(ts.getFirst().getX(),101,ts.getFirst().getZ());target.setVelocity(Vec3d.ZERO);
                }
                if(elapsed==summoned+12){
                    require(target.getHealth()==200&&Math.abs(target.getVelocity().y)<.01&&Math.abs(target.getAttributeValue(EntityAttributes.MOVEMENT_SPEED)-.1)<.0001,"A forming tornado caught, slowed or hurt the challenger at its core: "+target.getVelocity());
                    target.setPosition(30.5,101,.5);target.setVelocity(Vec3d.ZERO);
                }
                if(elapsed==open+StormRocRules.SUMMON_TICKS+2){
                    require(boss.stage()==StormRocRules.Stage.AIR&&boss.poseName().equals("perched"),"The summon did not hand over to the air stretch on its perch: "+boss.status()+" / "+boss.poseName());
                    require(tornadoes().size()==2,"75-percent health did not add the second tornado after the summon");
                    checks.add("The fight opens with the summon: a bolt and one tornado that forms harmlessly, then the air stretch and, below 75% health, a second tornado");
                }
                int firstDive = open + SUMMON_TICKS + SKY_AT;
                if (elapsed > open + SUMMON_TICKS && elapsed < firstDive) {
                    require(boss.stage() == Stage.AIR && boss.poseName().equals("perched"), "Opening left its perch before the dive: " + boss.status());
                    require(effects().stream().allMatch(e -> e.kind() == TORNADO || e.kind() == DISTANT_BOLT),
                            "Opening air stretch spawned a combat effect before the dive");
                }
                if (elapsed == firstDive) {
                    require(boss.stage() == Stage.DIVE && effectsOf(DIVE_MARKER).size() == 1,
                            "Opening summon and perch did not lead straight to the dive: " + boss.status());
                    checks.add("Opening summon and perch lead straight to the first dive without a sky attack");
                    boss.stopFight();
                    boss.startFight(CENTRE,List.of(target,dodge));
                    step=15;elapsed=0;
                }
            }
            case 4 -> {
                if(elapsed==220){
                    require(boss.combat().stage()==StormRocRules.Stage.BRAWL,"Ground window ended on a timer without health loss: "+boss.status());
                    checks.add("Ground vulnerability remains until health quota");
                    float maximum=boss.getMaxHealth();
                    boss.timeUntilRegen=0;boss.damage(world,target.getDamageSources().playerAttack(target),100000);
                    damage(boss.getHealth(),(float)(maximum*(1-StormRocRules.LANDING_SHARE)),"Landing quota clamps large damage");
                    require(boss.isAlive(),"Large grounded hit killed phase-one boss");
                    require(!boss.damage(world,dodge.getDamageSources().playerAttack(dodge),25),"New caster attack at landing health floor was accepted without health loss");
                    checks.add("Landing health floor rejects distinct new caster instead of accepting zero-health damage");next();
                }
            }
            case 5 -> {
                if(elapsed==2)require(boss.combat().stage()==StormRocRules.Stage.TAKEOFF,"Landing quota did not trigger takeoff: "+boss.status());
                if (elapsed > TAKEOFF_TICKS + 2) {
                    require(!boss.phaseTwo() && boss.stage() != Stage.CHARGE, "First landing ended entire phase");
                    stageSkyPlayers();
                    countSkyAttacks();
                    if (boss.stage() == Stage.DIVE) {
                        require(skyAttacks == 1, "Phase-one stretch made " + skyAttacks + " sky attacks");
                        checks.add("First landing gate triggers takeoff and exactly one sky attack, the flyby, before the dive");
                        boss.testAction(target,SETUP);
                        boss.setHealth(boss.getMaxHealth()*.5f);
                        next();
                    }
                    require(elapsed < 650, "Phase one never dived after its first landing gate: " + boss.status());
                }
            }
            case 6 -> {
                if(elapsed==1)require(boss.stage()==StormRocRules.Stage.TAKEOFF,"Phase gate skipped the takeoff animation");
                if(elapsed>StormRocRules.TAKEOFF_TICKS+5){require(boss.stage()==StormRocRules.Stage.CHARGE&&!boss.fightComplete(),"Half-health takeoff did not begin the phase change: "+boss.status());require(effects().stream().allMatch(e->e.kind()==TORNADO || e.kind()==DISTANT_BOLT),"Phase change retained combat effects");checks.add("Half health takeoff begins the phase change with only tornadoes left");
                    boss.discard();
                    target.setPosition(45.5,135,.5);dodge.setPosition(-45.5,135,.5);
                    target.setHealth(200);dodge.setHealth(200);
                    boss=new StormRocEntity(ModEntities.STORM_ROC,world);boss.startFight(CENTRE,List.of(target,dodge));world.spawnEntity(boss);
                    require(boss.skipToPhaseTwo()&&boss.stage()==StormRocRules.Stage.CHARGE,"Skip did not directly start CHARGE");
                    damage(boss.getHealth(),boss.getMaxHealth()*.5f,"Skip half health");
                    float health=boss.getHealth();require(!boss.damage(world,target.getDamageSources().playerAttack(target),100),"CHARGE accepted damage");
                    require(boss.getHealth()==health,"CHARGE lost health");step=21;elapsed=0;}
            }
            case 7 -> {
                if(elapsed==180){
                    target.onTeleportationDone();dodge.onTeleportationDone();
                    require(StormSummit.nearestCentre(target.getEntityPos()).equals(StormSummit.centre(0,1)),"Authored lifecycle slot did not finish building");
                    for(int x=-8;x<=8;x++)for(int z=-8;z<=8;z++)world.setChunkForced(64+x,z,false);
                    String result=StormSummitManager.start(target);require(result.startsWith("Started the fight with 2"),"Sealed start failed: "+result);
                    require(!StormRocEncounter.canTeleport(outsider,world,target.getEntityPos()),"Outsider could teleport into sealed fight");
                    require(!StormRocEncounter.canTeleport(target,server.getOverworld(),new Vec3d(0,100,0)),"Participant could escape dimension");
                    require(!StormRocEncounter.canTeleport(target,world,new Vec3d(0,101,0)),"Participant could escape slot");
                    require(StormRocEncounter.canTeleport(target,world,new Vec3d(1024,140,-90)),"Encounter blocked a legal spire approach");
                    next();
                }
            }
            case 8 -> {
                if(elapsed==20){
                    var active=world.getEntitiesByClass(StormRocEntity.class,new Box(880,70,-160,1180,260,160),e->e.fighting()&&!e.isRemoved()).stream().findFirst().orElseThrow(()->new AssertionError("Transient fight ticket loaded no Roc"));
                    require(active.age>=15,"Transient fight ticket did not keep perched boss ticking: age"+active.age);
                    for(int x=-8;x<=8;x++)for(int z=-8;z<=8;z++)require(!world.getForcedChunks().contains(net.minecraft.util.math.ChunkPos.toLong(64+x,z)),"Managed fight persisted a FORCED chunk");
                    checks.add("Transient encounter ticket ticks perched boss without persistent forced chunks");
                    target.setPosition(1104,90,.5);
                }
                if(elapsed==23){
                    require(target.isSpectator(),"Fallen challenger did not spectate");require(!StormRocEncounter.canCast(target),"Defeated challenger could cast");
                    require(target.getEquippedStack(EquipmentSlot.CHEST).isOf(Items.DIAMOND_CHESTPLATE),"Fall lost belongings");
                    require(StormSummitManager.enter(target,1).contains("Leave your current fight"),"Defeated challenger could rejoin via enter");
                    String left=StormSummitManager.leave(target);require(!StormSummitManager.inRealm(target)&&!target.isSpectator(),"Explicit leave did not restore mode/home: "+left);
                    dodge.setPosition(1104,90,.5);next();
                }
            }
            case 9 -> {
                if(elapsed==3){
                    require(!StormRocEncounter.activeAt(StormSummit.centre(0,1)),"Wipe retained active fight");
                    require(dodge.interactionManager.getGameMode()==GameMode.SURVIVAL,"Wipe retained spectator mode");
                    checks.add("Authored summit sealed roster, legal spire movement, containment, fall defeat, belongings, leave and wipe");
                    String start=StormSummitManager.start(dodge);require(start.startsWith("Started the fight with 1"),"Retry after wipe failed: "+start);
                    require(StormSummitManager.reset(dodge).contains("reset"),"Operator reset failed");
                    require(!StormRocEncounter.activeAt(StormSummit.centre(0,1)),"Reset retained fight");
                    require(StormSummitManager.start(dodge).startsWith("Started the fight with 1"),"Second retry start failed");
                }
                if(elapsed>=5){
                    dodge.onTeleportationDone();
                    StormRocEntity reference=managedBoss(StormSummit.centre(0,1));
                    require(StormRocEncounter.activeAt(StormSummit.centre(0,1))&&reference!=null&&reference.fighting()&&reference.isAlive(),"Retry manager lost its active boss: "+retryDiagnostics(reference));
                    var found=world.getEntitiesByClass(StormRocEntity.class,new Box(880,70,-160,1180,260,160),e->e==reference&&e.fighting()&&!e.isRemoved()).stream().findFirst();
                    if(found.isEmpty()){
                        if(elapsed<23)return;
                        throw new AssertionError("Retry active boss not queryable within20ticks: "+retryDiagnostics(reference));
                    }
                    boss=found.get();
                    boss.testAction(dodge,SETUP);boss.setHealth(boss.getMaxHealth()*.5f);next();
                }
            }
            case 10 -> {
                if(elapsed==StormRocRules.TAKEOFF_TICKS+StormRocRules.CHARGE_TICKS+4){
                    require(boss.phaseTwo(),"Managed encounter did not enter phase two");boss.setHealth(1.005f);
                }
                if(elapsed>StormRocRules.TAKEOFF_TICKS+StormRocRules.CHARGE_TICKS+8){
                    require(!StormRocEncounter.activeAt(StormSummit.centre(0,1)),"Phase completion did not end managed encounter");
                    require(dodge.interactionManager.getGameMode()==GameMode.SURVIVAL,"Phase completion retained spectator mode");
                    require(world.getEntitiesByClass(net.minecraft.entity.ItemEntity.class,new Box(880,70,-160,1180,260,160),e->!e.isRemoved()).isEmpty(),"Phase completion awarded loot");
                    checks.add("Reset, retry and managed phase completion restore players without victory loot");
                    StormSummitManager.enter(target,1);StormSummitManager.enter(outsider,1);target.onTeleportationDone();outsider.onTeleportationDone();dodge.onTeleportationDone();
                    target.setHealth(target.getMaxHealth());dodge.setHealth(dodge.getMaxHealth());outsider.setHealth(outsider.getMaxHealth());
                    require(StormSummitManager.start(dodge).startsWith("Started the fight with 3"),"Death/disconnect retry failed");
                    next();
                }
            }
            case 11 -> {
                if(elapsed==3){
                    target.experienceLevel=17;target.totalExperience=400;target.experienceProgress=.25f;
                    // The realm death is a lethal tornado throw: eliminating the challenger edits the Roc's
                    // caught list while it is still releasing them.
                    managed=managedBoss(StormSummit.centre(0,1));require(managed!=null,"Managed boss missing before tornado death");
                    tornado=managed.testTornado(target.getEntityPos());
                    target.setPosition(tornado.getX(),101,tornado.getZ());target.setVelocity(Vec3d.ZERO);
                }
                if(elapsed==20)target.setHealth(2);
                if(elapsed>3&&target.isAlive()){if(elapsed>70)throw new AssertionError("Tornado throw never killed the caught challenger");return;}
                if(elapsed>3){
                    require(managed.fighting()&&!managed.isRemoved(),"Lethal tornado throw broke the managed Roc: "+managed.status());
                    var handler=target.networkHandler;UUID id=target.getUuid();
                    handler.player=server.getPlayerManager().respawnPlayer(target,false,net.minecraft.entity.Entity.RemovalReason.KILLED);
                    target=server.getPlayerManager().getPlayer(id);target.setLoaded(true);target.onTeleportationDone();next();
                }
            }
            case 12 -> {
                if(elapsed==3){
                    require(target.isSpectator()&&StormSummitManager.inRealm(target),"Defeated respawn did not return as spectator");
                    require(target.experienceLevel==17&&target.getEquippedStack(EquipmentSlot.CHEST).isOf(Items.DIAMOND_CHESTPLATE),"Realm death lost inventory/experience");
                    require(!StormRocEncounter.canCast(target),"Respawned player rejoined fight");
                    require(StormRocEncounter.spectatorViewer(managed, target), "Fallen challenger lost the Roc's health bar");
                    target.setPosition(StormSummit.arrival(StormSummit.centre(0, 0)));
                    ServerPlayConnectionEvents.DISCONNECT.invoker().onPlayDisconnect(dodge.networkHandler,server);next();
                }
            }
            case 13 -> {
                if(elapsed==3){
                    require(dodge.isSpectator()&&!StormRocEncounter.canCast(dodge),"Disconnect allowed roster readmission");
                    require(StormSummit.footprint(StormSummit.centre(0, 1)).contains(target.getEntityPos()),
                            "A spectator left their summit on foot");
                    require(StormRocEncounter.activeAt(StormSummit.centre(0,1)),"One disconnect wiped remaining challenger");
                    ServerPlayConnectionEvents.DISCONNECT.invoker().onPlayDisconnect(outsider.networkHandler,server);next();
                }
            }
            case 14 -> {
                if(elapsed==3){
                    require(!StormRocEncounter.activeAt(StormSummit.centre(0,1)),"All disconnected/defeated roster did not end encounter");
                    require(!target.isSpectator()&&!dodge.isSpectator()&&!outsider.isSpectator(),"Disconnect wipe failed mode restoration");
                    for(int x=-8;x<=8;x++)for(int z=-8;z<=8;z++)require(!world.getForcedChunks().contains(net.minecraft.util.math.ChunkPos.toLong(64+x,z)),"Encounter cleanup left persisted forced chunks");
                    checks.add("Real realm death/respawn keeps belongings and experience, sealed respawn, disconnect exclusion and all-defeated cleanup");
                    Files.writeString(Path.of("ROC_SERVER_PASSED.txt"),String.join("\n",checks)+"\n");server.stop(false);
                }
            }
            case 15 -> {
                var action=StormRocRules.Action.values()[melee];
                if(elapsed==1){
                    skidAt=-1;
                    target.setPosition(.5,101,action==StormRocRules.Action.STAMPEDE?45.5:30.5);target.setHealth(200);target.timeUntilRegen=0;target.setVelocity(Vec3d.ZERO);
                    dodge.setPosition(50.5,101,45.5);dodge.setHealth(200);outsider.setHealth(200);
                    boss.testAction(target,action);
                    Vec3d point=switch(action){
                        case BITE,SWING_LEFT,SWING_RIGHT -> boss.modelToWorld(StormRocPose.socket(action.pose,action==StormRocRules.Action.BITE?action.impact:action.impact+StormRocRules.SWING_SWEEP/2,"beak"));
                        case SCREAM -> boss.modelToWorld(StormRocPose.socket(action.pose,action.impact,"beak")).add(Vec3d.fromPolar(0,boss.getYaw()).multiply(20));
                        case WING -> new Vec3d(WING_CRUSH - 1,101,.5);
                        case POUNCE -> new Vec3d(.5,101,30.5);
                        case STAMPEDE -> new Vec3d(.5,101,45.5);
                    };
                    // The bite's prey stands 6 blocks beyond its bill's reach: it must leap to bite there.
                    if(action==StormRocRules.Action.BITE)point=point.add(Vec3d.fromPolar(0,boss.getYaw()).multiply(6));
                    target.setPosition(point.x,101,point.z);outsider.setPosition(point.x,101,point.z);
                    if(action==StormRocRules.Action.SWING_LEFT||action==StormRocRules.Action.SWING_RIGHT||action==StormRocRules.Action.WING)dodge.setPosition(point.x,135,point.z);
                    // The bite's burst reaches past its target: a player 4.5 blocks to the side is caught too.
                    if(action==StormRocRules.Action.BITE){Vec3d side=Vec3d.fromPolar(0,boss.getYaw()+90).multiply(4.5);dodge.setPosition(point.x+side.x,101,point.z+side.z);dodge.setVelocity(Vec3d.ZERO);}
                    // The Thunder Charge tramples its body's width: a player 3.5 blocks beside its path is caught.
                    if(action==StormRocRules.Action.STAMPEDE){dodge.setPosition(point.x+3.5,101,(boss.getZ()+point.z)/2);dodge.setVelocity(Vec3d.ZERO);}
                }
                if(action==StormRocRules.Action.STAMPEDE&&skidAt<0&&boss.poseName().equals("stampede_skid"))skidAt=elapsed;
                int hitAt=action==StormRocRules.Action.SWING_LEFT||action==StormRocRules.Action.SWING_RIGHT?action.impact+StormRocRules.SWING_SWEEP+1:action==StormRocRules.Action.STAMPEDE?(skidAt<0?-1:skidAt+1)
                        :action==StormRocRules.Action.BITE?StormRocRules.BITE_LEAP_IMPACT+1
                        :action.impact+1;
                // Its bite's prey stands out of reach, so it plays the longer leap.
                int done=action==StormRocRules.Action.BITE?StormRocRules.BITE_LEAP_DURATION:action==StormRocRules.Action.STAMPEDE?(skidAt<0?Integer.MAX_VALUE-10:skidAt+StormRocRules.STAMPEDE_AFTER):action.duration;
                if(elapsed==hitAt){
                    float expected=switch(action){case SWING_LEFT,SWING_RIGHT->10;case BITE,SCREAM,STAMPEDE->16;case WING->diamondDamage(WING_DAMAGE);case POUNCE->diamondDamage(POUNCE_DAMAGE);};
                    damage(200-target.getHealth(),expected,action+" diamond hit damage");
                    if(action==StormRocRules.Action.STAMPEDE){
                        require(boss.getZ()>40,"Stampede did not reach its ranged target: "+boss.getEntityPos());
                        // Its pace is its stride's, so a long charge takes longer rather than running faster.
                        require(skidAt>action.impact+30,"Thunder Charge stopped before running its distance: skid at "+skidAt);
                    }
                    if(action==StormRocRules.Action.BITE){
                        require(dodge.getHealth()<200,"Thunder Bite burst missed a player beside its target");
                        require(target.getVelocity().horizontalLengthSquared()>.01,"Thunder Bite did not throw its target back");
                        require(boss.poseName().equals("bite_leap"),"Thunder Bite did not switch to its leap: "+boss.poseName());
                        require(boss.getEntityPos().subtract(CENTRE.toCenterPos()).horizontalLength()>5,"Thunder Bite did not leap to its prey: "+boss.getEntityPos());
                        checks.add("Thunder Bite leaps to prey beyond its reach, bursts over everyone near its bite and throws them back");
                    }
                    else if(action==StormRocRules.Action.STAMPEDE){
                        require(dodge.getHealth()<200,"Thunder Charge missed a player 3.5 blocks beside its path");
                        checks.add("Thunder Charge tramples its body's width along its path");
                    }
                    else require(dodge.getHealth()==200,action+" hit distant dodger");
                    require(outsider.getHealth()==200,action+" hit outsider");
                    if (action == Action.SCREAM || action == Action.WING || action == Action.POUNCE) {
                        require(!effectsOf(AIR_RING).isEmpty(), action + " emitted no air rings");
                        require(target.getVelocity().horizontalLengthSquared()>.01, action + " did not shove its target");
                    }
                }
                if (action.swing() && elapsed == action.impact + SWING_SWEEP) {
                    Vec3d ahead = CENTRE.toCenterPos().add(Vec3d.fromPolar(0,boss.getYaw()).multiply(19));
                    place(dodge,new Vec3d(ahead.x,101,ahead.z));
                }
                if (action.swing() && elapsed == hitAt + 10) {
                    require(dodge.getHealth() == 200 && effectsOf(AIR_RING).isEmpty(),
                            action + " sent a wave beyond its beak");
                    checks.add(action + " leaves a grounded player beyond its beak unharmed");
                }
                if (action == Action.POUNCE && elapsed == action.impact + 7)
                    damage(200-target.getHealth(),diamondDamage(POUNCE_DAMAGE),"Pounce crush with no delayed blast damage");
                if(elapsed==done+3){
                    checks.add(action+" hit-frame damage, dodge and outsider exclusion");
                    if(++melee>=StormRocRules.Action.values().length){target.setPosition(30.5,101,.5);target.setHealth(200);target.setVelocity(Vec3d.ZERO);boss.stopFight();boss.startFight(CENTRE,List.of(target,dodge));boss.testAction(target,SETUP);place(target,new Vec3d(.5,101,.5));place(dodge,new Vec3d(.5+(DIVE_RADIUS+DIVE_BLAST)/2,101,.5));dodge.setHealth(200);place(outsider,new Vec3d(.5,101,.5));outsider.setHealth(200);boss.testDive(new Vec3d(.5,101.03,.5));step=16;elapsed=0;}
                    else elapsed=0;
                }
            }
            case 16 -> {
                if (elapsed == DIVE_TICKS - 1) require(target.getHealth() == 200, "Dive hit before its marker elapsed");
                if (elapsed == DIVE_TICKS) {
                    damage(200-target.getHealth(),diamondDamage(DIVE_DAMAGE),"Dive direct hit against diamond");
                    require(boss.stage() == Stage.STUCK && effectsOf(DIVE_MARKER).isEmpty(), "Dive did not close its marker and open STUCK");
                    require(dodge.getVelocity().x > 0.1, "Dive blast did not push its outside player outward: " + dodge.getVelocity());
                    require(!effectsOf(AIR_RING).isEmpty(), "Dive impact spawned no air rings");
                    require(outsider.getHealth() == 200 && outsider.getVelocity().horizontalLengthSquared()<.0001,"Dive harmed or pushed the outsider");
                }
                if (elapsed == DIVE_TICKS + 20) {
                    damage(200-target.getHealth(),diamondDamage(DIVE_DAMAGE),"No delayed dive damage");
                    require(dodge.getHealth() == 200, "Dive blast damaged its outside player");
                    checks.add("Dive marker timing, direct diamond damage, STUCK, air rings, and outward push without damage beyond the circle");
                }
                if(elapsed==82){
                    boss.stopFight();target.setPosition(30.5,101,.5);target.setHealth(200);target.setVelocity(Vec3d.ZERO);dodge.setPosition(30.5,101,12.5);
                    boss.startFight(CENTRE,List.of(target,dodge));step=17;elapsed=0;
                }
            }
            case 17 -> {
                if(elapsed==1){
                    target.setPosition(58.5,101,.5);target.setHealth(200);target.setVelocity(Vec3d.ZERO);dodge.setPosition(58.5,135,.5);dodge.setHealth(200);outsider.setPosition(58.5,101,.5);outsider.setHealth(200);
                    boss.testAction(target,StormRocRules.Action.WING);boss.setPosition(45.5,101.03,.5);
                }
                if(elapsed==StormRocRules.Action.WING.impact+1){
                    damage(200-target.getHealth(),0,"Wing blast outside crush at rim");Vec3d impulse=target.getVelocity().multiply(1,0,1);
                    require(impulse.dotProduct(CENTRE.toCenterPos().subtract(target.getEntityPos()))>0,"Wing knocked rim player toward the edge");
                    require(StormSummit.beyondRim(CENTRE,target.getEntityPos().add(impulse.multiply(12)))<=-8,"Wing impulse projected outside interior safety margin");
                    require(outsider.getHealth()==200,"Rim wing hit outsider");require(dodge.getHealth()==200,"Rim wing hit elevated dodger");checks.add("Rim wing impulse points inward and stops within interior margin");
                }
                if(elapsed==StormRocRules.Action.WING.impact+15){target.setPosition(30.5,101,.5);target.setHealth(200);target.setVelocity(Vec3d.ZERO);dodge.setPosition(30.5,101,12.5);boss.stopFight();boss.startFight(CENTRE,List.of(target,dodge));boss.testAction(target,SETUP);step=40;elapsed=0;}
            }
            // Led aim: a scream at a target sprinting straight across its line hits; one that turns back after the lock does not.
            case 40, 41 -> {
                var scream=StormRocRules.Action.SCREAM;
                Vec3d ahead=Vec3d.fromPolar(0,boss.getYaw()),side=Vec3d.fromPolar(0,boss.getYaw()+90);
                if(elapsed==1){
                    target.setPosition(.5,101,30.5);target.setHealth(200);target.timeUntilRegen=0;target.setVelocity(Vec3d.ZERO);dodge.setPosition(-40.5,101,-30.5);dodge.setHealth(200);
                    boss.testAction(target,scream);runFrom=target.getEntityPos();run=0;
                }
                if(elapsed>1&&elapsed<=scream.impact+1){
                    // A sprint: .28 blocks a tick. In step 41 it turns back six ticks after the aim locks.
                    boolean back=step==41&&elapsed>scream.lock+7;
                    run+=back?-.28:.28;
                    Vec3d at=runFrom.add(Vec3d.fromPolar(0,boss.getYaw()+90).multiply(run));
                    target.setPosition(at.x,101,at.z);
                }
                if(elapsed==scream.impact+3){
                    if(step==40){damage(200-target.getHealth(),16,"Storm Scream on a straight sprinter");checks.add("Storm Scream's aim runs ahead of a sprinter and hits a straight line");}
                    else{require(target.getHealth()==200,"Storm Scream hit a sprinter who turned back after its lock: "+target.getHealth());checks.add("Turning back after the Storm Scream's lock dodges it");}
                }
                if(elapsed==scream.duration+3){
                    if(step==40){step=41;elapsed=0;}
                    else{boss.stopFight();target.setPosition(30.5,101,.5);target.setHealth(200);target.setVelocity(Vec3d.ZERO);dodge.setPosition(-30.5,101,.5);dodge.setHealth(200);
                        boss.startFight(CENTRE,List.of(target,dodge));step=43;elapsed=0;}
                }
            }
            // The low pass: from its spire across the summit through a challenger, its lane marked whole, one hit each, then onto the far spire.
            case 43 -> {
                int ready=StormRocRules.SUMMON_TICKS+3;
                if(elapsed<=ready){
                    place(target,new Vec3d(25.5,101,.5)); target.setHealth(200); target.timeUntilRegen=0;
                    place(dodge,new Vec3d(40.5,101,.5)); dodge.setHealth(200);
                    place(outsider,target.getEntityPos()); outsider.setHealth(200);
                }
                if(elapsed==ready){
                    require(boss.stage()==Stage.AIR && boss.poseName().equals("perched"), "Flyby needs an opening perch");
                    perchBefore=boss.getEntityPos();
                    require(boss.testSky(StormRocBrain.SkyMove.FLYBY),"The Roc had no line for a low pass from its spire: "+boss.status());
                    var lane=effects().stream().filter(e->e.kind()==RocEffectEntity.Kind.LANE).toList();
                    require(lane.size()>=20,"A low pass marked no lane across the summit: "+lane.size());
                    Vec3d line=target.getEntityPos().subtract(perchBefore).multiply(1,0,1).normalize();
                    for(var e:lane){
                        require(e.warningTicks()>=StormRocRules.LANE_WARNING,"A lane circle warns for under LANE_WARNING: "+e.warningTicks());
                        require(StormSummit.beyondRim(CENTRE,e.getEntityPos())<0,"A lane circle lies beyond the rim");
                        Vec3d off=e.getEntityPos().subtract(perchBefore).multiply(1,0,1);
                        require(off.subtract(line.multiply(off.dotProduct(line))).length()<.05,"A lane circle is off the pass's line");
                    }
                    passLow=1e9;
                }
                if(elapsed>ready){
                    passLow=Math.min(passLow,boss.getY());
                    if(target.getHealth()<200&&passHitAt<0){
                        passHitAt=elapsed;
                        require(elapsed - ready >= LANE_WARNING, "Flyby hurt the player before its warning elapsed");
                        require(flatDistance(boss.getEntityPos(),target.getEntityPos())<StormRocRules.PASS_FRONT+StormRocRules.LANE_RADIUS+3,"The lane struck far from the Roc: "+flatDistance(boss.getEntityPos(),target.getEntityPos()));
                        require(Math.abs(boss.getY()-(101.03+StormRocRules.PASS_HEIGHT))<1.5,"The pass was not at its height over the rock as it struck: "+boss.getY());
                    }
                    // It has touched down on a far spire once it has stopped moving there, before its next call.
                    boolean landed=boss.stage()==StormRocRules.Stage.AIR&&flatDistance(boss.getEntityPos(),perchBefore)>100&&boss.getEntityPos().distanceTo(passLast)<1e-6;
                    passLast=boss.getEntityPos();
                    if(landed){
                        require(elapsed-ready>120&&elapsed-ready<300,"The low pass took "+(elapsed-ready)+" ticks");
                        require(passHitAt>0,"The lane never struck the player standing in it");
                        damage(200-target.getHealth(),diamondDamage(LANE_DAMAGE),"Flyby lane diamond damage, once");
                        require(dodge.getHealth()==200,"The lane struck a player well off its line");require(outsider.getHealth()==200,"The lane struck an outsider");
                        require(effects().stream().noneMatch(e->e.kind()==RocEffectEntity.Kind.LANE&&e.effectTicks(0)<e.warningTicks()),"The pass ended with its lane unspent");
                        checks.add("Low pass: a whole lane marked across the summit with fair warning, one hit for a player in it, none beside it, flown at its height and ended on the far spire after "+(elapsed-ready)+" ticks");
                        boss.stopFight();target.setPosition(20.5,101,10.5);target.setHealth(200);dodge.setPosition(18.5,101,-12.5);dodge.setHealth(200);
                        boss.startFight(CENTRE,List.of(target,dodge));step=45;elapsed=0;
                    }
                    else if(elapsed>ready+420)throw new AssertionError("The low pass never ended on a spire: "+boss.status()+" at "+boss.getEntityPos()+" pose "+boss.poseName());
                }
            }
            case 45, 46 -> {
                if (elapsed == 1) {
                    restartSky(StormRocBrain.SkyMove.SWOOP);
                    markerAt = -1;
                }
                if (markerAt < 0 && boss.poseName().equals("swoop")) {
                    markerAt = elapsed;
                    require(target.getHealth() == 200 && dodge.getHealth() == 200, "Swoop hurt before it locked");
                    skyAnchor = target.getEntityPos();
                    runFrom = Vec3d.fromPolar(0,boss.getYaw());
                    if (step == 46) place(target,skyAnchor.add(Vec3d.fromPolar(0,boss.getYaw()+90).multiply(SWOOP_RADIUS+5)));
                }
                if (markerAt >= 0 && elapsed == markerAt + SWOOP_STRIKE + 6) {
                    if (step == 45) {
                        damage(200-target.getHealth(),diamondDamage(SWOOP_DAMAGE),"Swoop damage on the locked path, once");
                        require(target.getVelocity().horizontalLengthSquared()>.1
                                && Math.abs(target.getVelocity().normalize().dotProduct(runFrom))<.4,
                                "Swoop did not throw its victim sideways: " + target.getVelocity());
                        checks.add("Swoop locks into its strike pose, rakes once and throws its victim sideways");
                        step=46;
                    } else {
                        require(target.getHealth() == 200 && target.getVelocity().horizontalLengthSquared()<.001,
                                "Swoop hit or threw a player who sidestepped after the lock");
                        checks.add("Swoop misses a player who sidesteps more than its radius after the lock");
                        step=47;
                    }
                    elapsed=0;
                }
                require(elapsed<310,"Swoop failed to lock or finish: " + boss.status());
            }
            case 47 -> {
                if (elapsed == 1) {
                    restartSky(StormRocBrain.SkyMove.GALE);
                    markerAt = -1;
                    gusts = 0;
                    dodge.setSneaking(true);
                }
                if (markerAt < 0 && boss.poseName().equals("gale")) markerAt = elapsed;
                if (markerAt >= 0) {
                    int age = elapsed-markerAt;
                    if (age < GALE_BEATS*GALE_BEAT && age%GALE_BEAT == GALE_GUST) {
                        Vec3d outward = Vec3d.fromPolar(0,boss.getYaw());
                        double standing = target.getVelocity().dotProduct(outward);
                        double sneaking = dodge.getVelocity().dotProduct(outward);
                        require(standing > .1 && sneaking > .05 && sneaking < standing,
                                "Gale did not shove both players downwind with a weaker sneaking shove: " + standing + " / " + sneaking);
                        require(target.getHealth() == 200 && dodge.getHealth() == 200, "Gale damaged a challenger");
                        require(!effectsOf(AIR_RING).isEmpty(), "Gale downstroke emitted no air rings");
                        gusts++;
                    }
                    if (age < GALE_BEATS*GALE_BEAT) {
                        require(boss.stage() == Stage.AIR && boss.poseName().equals("gale"), "Roc left its gale hover early");
                        // Fixed, symmetric spots on the interior. Following the current yaw would
                        // move the centroid on every turn and eventually put both players at the rim.
                        Vec3d inward = CENTRE.toCenterPos().subtract(boss.getEntityPos()).multiply(1,0,1).normalize();
                        Vec3d stand = boss.getEntityPos().add(inward.multiply(33));
                        Vec3d side = new Vec3d(-inward.z,0,inward.x);
                        Vec3d floor = new Vec3d(stand.x,101,stand.z);
                        place(target,floor.add(side));
                        place(dodge,floor.subtract(side));
                        target.setOnGround(true);
                        dodge.setOnGround(true);
                        skyAnchor = boss.getEntityPos();
                    } else {
                        require(gusts == GALE_BEATS && boss.stage() == Stage.DIVE && boss.getEntityPos().distanceTo(skyAnchor)<.01,
                                "Gale did not dive directly from its hover after " + gusts + " gusts: " + boss.status());
                        dodge.setSneaking(false);
                        checks.add("Gale's three downstrokes push outward without damage, sneaking reduces the push, and the Roc dives from its hover");
                        step=48;elapsed=0;
                    }
                }
                require(elapsed<220,"Gale never reached or finished its hover: " + boss.status());
            }
            case 48 -> {
                if (elapsed == 1) {
                    restartSky(StormRocBrain.SkyMove.VOLLEY);
                    seenFeathers.clear();
                    fanCentres.clear();
                    fans = featherHits = 0;
                }
                var feathers = effectsOf(FEATHER);
                var newborn = feathers.stream().filter(e -> seenFeathers.add(e.getUuid())).toList();
                if (!newborn.isEmpty()) {
                    require(fans < VOLLEY_FANS.length && elapsed == 1 + SPIRE_PUSH + VOLLEY_FANS[fans],
                            "Unexpected feather fan at sky tick " + (elapsed-1));
                    require(newborn.size() == FEATHERS,"Feather fan size: " + newborn.size());
                    Vec3d aim = newborn.stream().map(e -> e.getEntityPos().add(e.aim()))
                            .reduce(Vec3d.ZERO,Vec3d::add).multiply(1d/FEATHERS);
                    var central = newborn.stream().min(Comparator.comparingDouble(e -> e.getEntityPos().add(e.aim()).distanceTo(aim))).orElseThrow();
                    var adjacent = newborn.stream().filter(e -> e != central)
                            .min(Comparator.comparingDouble(e -> e.getEntityPos().add(e.aim()).distanceTo(aim))).orElseThrow();
                    Vec3d edge = adjacent.getEntityPos().add(adjacent.aim());
                    require(Math.abs(flatDistance(edge,aim)-FEATHER_LANE)<.01,"Feather endpoints lacked lane spacing");
                    require(flatDistance(target.getEntityPos(),aim)<.1 || flatDistance(dodge.getEntityPos(),aim)<.1,
                            "Fan's middle feather wasn't aimed at a player: " + aim);
                    fanMark = new Vec3d(aim.x,101,aim.z);
                    fanGap = new Vec3d((aim.x+edge.x)/2,101,(aim.z+edge.z)/2);
                    if (fans == featherHits) stageFanPlayers();
                    fanCentres.add(central);
                    fans++;
                }
                require(dodge.getHealth()==200,"Player between feather lanes was hit at sky tick " + (elapsed-1)
                        + " at " + dodge.getEntityPos() + ": " + dodge.getHealth());
                if (featherHits < fans && fanCentres.get(featherHits).isRemoved()) {
                    require(fanCentres.get(featherHits).effectTicks(0) <= fanCentres.get(featherHits).warningTicks(),
                            "The centre feather expired without hitting its mark");
                    featherHits++;
                    damage(200-target.getHealth(),featherHits*diamondDamage(FEATHER_DAMAGE),"One diamond hit per feather fan");
                    // The second fan can launch while the first is still travelling. Hold the
                    // first pair of positions through its hit, then line up for the next fan.
                    if (featherHits < fans) stageFanPlayers();
                }
                if (fans==VOLLEY_FANS.length && feathers.isEmpty()) {
                    require(featherHits==fans,"Not every fan hit its mark");
                    damage(200-target.getHealth(),fans*diamondDamage(FEATHER_DAMAGE),"No additional late feather hits");
                    checks.add("Volley throws two timed five-feather fans, one diamond hit per fan and no hit in the gap, then discards the feathers");
                    markerAt = -1;
                    step=49;elapsed=0;
                }
                require(elapsed<290,"Feather fans did not finish");
            }
            case 49 -> {
                if (elapsed == 1) {
                    restartSky(StormRocBrain.SkyMove.FLYBY);
                    require(!effectsOf(LANE).isEmpty(), "No pending flyby lane to cancel");
                    boss.stopFight();
                    require(effects().isEmpty(), "Stop left flyby effects alive");
                }
                if (elapsed == 1+LANE_WARNING+75) {
                    require(target.getHealth()==200 && dodge.getHealth()==200,"Cancelled flyby dealt delayed damage");
                    restartSky(StormRocBrain.SkyMove.VOLLEY);
                    markerAt = elapsed;
                }
                if (markerAt > 0 && elapsed == markerAt + SPIRE_PUSH + VOLLEY_FANS[0]) {
                    require(!effectsOf(FEATHER).isEmpty() && !effectsOf(AIR_RING).isEmpty(), "No flying feathers and air rings to cancel");
                    boss.stopFight();
                    require(effects().isEmpty(), "Stop left feathers or air rings alive");
                }
                if (markerAt > 0 && elapsed == markerAt+170) {
                    require(effects().isEmpty() && target.getHealth()==200 && dodge.getHealth()==200,
                            "Cancelled volley left effects or dealt delayed damage");
                    checks.add("Stop removes active lanes, feathers and air rings and cancels pending damage");
                    restartFight();
                    step=44;elapsed=0;
                }
            }
            // The dive lands on its challengers, not on the summit's centre.
            case 44 -> {
                int ready=StormRocRules.SUMMON_TICKS+3;
                // Both stand within the 24 blocks of the centre its circle keeps to, and well clear of the first tornado.
                if(elapsed<=ready){target.setPosition(20.5,101,10.5);dodge.setPosition(18.5,101,-12.5);}
                if(elapsed==ready){
                    boss.testLanding();
                    var mark=effects().stream().filter(e->e.kind()==RocEffectEntity.Kind.DIVE_MARKER).findFirst().orElseThrow(()->new AssertionError("Dive marked nothing"));
                    require(mark.radius()==(float)StormRocRules.DIVE_RADIUS,"Dive radius");
                    require(flatDistance(mark.getEntityPos(),target.getEntityPos())<.1||flatDistance(mark.getEntityPos(),dodge.getEntityPos())<.1,"The dive did not land on a challenger: "+mark.getEntityPos());
                    require(tornadoes().stream().allMatch(t->flatDistance(t.getEntityPos(),mark.getEntityPos())>StormRocRules.DIVE_RADIUS+StormRocRules.TORNADO_RADIUS),"The dive's circle covers a tornado");
                    checks.add("The dive marks its circle on a challenger, clear of the tornadoes");
                    target.setPosition(30.5,101,.5);target.setHealth(200);target.setVelocity(Vec3d.ZERO);dodge.setPosition(30.5,101,12.5);dodge.setHealth(200);
                    boss.stopFight();boss.startFight(CENTRE,List.of(target,dodge));boss.testAction(target,SETUP);step=18;elapsed=0;
                }
            }
            case 18 -> {
                if(elapsed==1){
                    head=world.getEntitiesByClass(RocBodyPartEntity.class,AREA,p->p.owner()==boss&&!p.isRemoved()).stream().findFirst().orElseThrow(()->new AssertionError("No animated Roc part for canonical damage regression"));
                    var type=world.getRegistryManager().getOrThrow(net.minecraft.registry.RegistryKeys.DAMAGE_TYPE).getOrThrow(net.minecraft.registry.RegistryKey.of(net.minecraft.registry.RegistryKeys.DAMAGE_TYPE,net.minecraft.util.Identifier.of("elementalwands","roc_storm")));
                    var source=new net.minecraft.entity.damage.DamageSource(type,target,target);
                    float health=boss.getHealth();double xp=WandProgression.get(target,WizardAffinity.WIND).xp();
                    require(SpellCombat.damage(boss,world,source,20,target,WizardAffinity.WIND),"Owned AoE missed canonical body");
                    require(!SpellCombat.damage(head,world,source,20,target,WizardAffinity.WIND),"Same owned AoE multiplied damage via part");
                    damage(health-boss.getHealth(),20,"Body/part AoE counts once");require(Math.abs(WandProgression.get(target,WizardAffinity.WIND).xp()-xp-20)<.01,"Body/part AoE rewarded XP more than once");
                    double secondXp=WandProgression.get(dodge,WizardAffinity.WIND).xp();
                    require(SpellCombat.damage(head,world,new net.minecraft.entity.damage.DamageSource(type,dodge,dodge),20,dodge,WizardAffinity.WIND),"Second eligible player was swallowed by first player's hurt window");
                    damage(health-boss.getHealth(),40,"Two distinct owners same-tick damage");require(Math.abs(WandProgression.get(dodge,WizardAffinity.WIND).xp()-secondXp-20)<.01,"Second owner's XP was not credited exactly once");
                    checks.add("Canonical body/part bypass-cooldown AoE deduplicates damage and XP; distinct eligible owners both count");
                }
                if(elapsed==2){
                    var type=world.getRegistryManager().getOrThrow(net.minecraft.registry.RegistryKeys.DAMAGE_TYPE).getOrThrow(net.minecraft.registry.RegistryKey.of(net.minecraft.registry.RegistryKeys.DAMAGE_TYPE,net.minecraft.util.Identifier.of("elementalwands","roc_storm")));
                    var source=new net.minecraft.entity.damage.DamageSource(type,target,target);
                    float health=boss.getHealth();double xp=WandProgression.get(target,WizardAffinity.WIND).xp();
                    require(SpellCombat.damage(boss,world,source,8,target,WizardAffinity.WIND),"Smaller bypass-cooldown AoE missed body");
                    require(SpellCombat.damage(head,world,source,12,target,WizardAffinity.WIND),"Larger same AoE did not apply its difference");
                    damage(health-boss.getHealth(),12,"Increasing same AoE applies maximum only");require(Math.abs(WandProgression.get(target,WizardAffinity.WIND).xp()-xp-12)<.01,"Increasing same AoE doubled XP");
                    checks.add("Same-owner same-source AoE8then12 deals12total and rewards12XP");
                }
                if(elapsed==13){
                    float health=boss.getHealth();double xp=WandProgression.get(target,WizardAffinity.NATURE).xp();
                    // A hit on a part marks the canonical boss, a flower's seed through a part damages
                    // it, and that seed neither is swallowed by nor opens the caster's own hurt window.
                    com.anton.elementalwands.util.FlowerTurretManager.mark(target,head);
                    require(com.anton.elementalwands.util.FlowerTurretManager.marked(world,target.getUuid())==boss,"A mark through a Roc part did not land on the canonical boss");
                    require(com.anton.elementalwands.util.FlowerTurretManager.hostile(head,target),"Flowers would not shoot the Roc unprompted");
                    var flowerType=world.getRegistryManager().getOrThrow(net.minecraft.registry.RegistryKeys.DAMAGE_TYPE).getOrThrow(com.anton.elementalwands.util.FlowerTurretManager.DAMAGE_TYPE);
                    require(SpellCombat.damage(head,world,new net.minecraft.entity.damage.DamageSource(flowerType,target,target),com.anton.elementalwands.util.FlowerTurretManager.DAMAGE,target,WizardAffinity.NATURE),"A flower's seed could not damage the Roc through a part");
                    float flowerLoss=health-boss.getHealth();
                    require(flowerLoss>0 && WandProgression.get(target,WizardAffinity.NATURE).xp()-xp>=flowerLoss-.01,"Flower seed XP fell short of canonical health loss");
                    require(!boss.hasStatusEffect(net.minecraft.entity.effect.StatusEffects.SLOWNESS),"Nature slowed the Roc");
                    float mid=boss.getHealth();
                    require(SpellCombat.damage(boss,world,world.getDamageSources().playerAttack(target),com.anton.elementalwands.util.NatureCombat.SEED_DAMAGE,target,WizardAffinity.NATURE),"A Seed after a flower's hit was rejected");
                    require(mid-boss.getHealth()>flowerLoss*1.5,"A flower's hit opened the caster's hurt window and shaved the next Seed: "+(mid-boss.getHealth())+" after "+flowerLoss);
                    checks.add("A mark through a part lands on the canonical Roc; a flower seed through a part deals canonical damage and XP without slowing it and without opening the caster's hurt window");
                }
                if(elapsed==24){
                    SpellCombat.ignite(head,target,2);require(boss.isOnFire()&&SpellCombat.burnOwner(boss,world.getDamageSources().onFire())==target,"Igniting part did not attribute canonical boss burn");
                    SpellCombat.trackBurn(head,dodge,40);require(SpellCombat.burnOwner(boss,world.getDamageSources().onFire())==dodge,"Tracking part burn did not replace canonical owner");
                    float health=boss.getHealth();double xp=WandProgression.get(dodge,WizardAffinity.FIRE).xp();
                    require(boss.damage(world,world.getDamageSources().onFire(),4),"Attributed canonical burn was rejected");
                    damage(health-boss.getHealth(),4,"Canonical burn health damage");require(Math.abs(WandProgression.get(dodge,WizardAffinity.FIRE).xp()-xp-4)<.01,"Canonical burn XP owner/count wrong");boss.extinguish();
                    checks.add("Ignite/track on part maps canonical burn owner, health and XP");
                }
                if(elapsed==36){
                    float health=boss.getHealth();double xp=WandProgression.get(target,WizardAffinity.FIRE).xp();
                    require(SpellCombat.damage(head,world,world.getDamageSources().hotFloor(),12,target,WizardAffinity.FIRE),"Anonymous owned Pyre damage rejected");
                    damage(health-boss.getHealth(),12,"Owned Pyre canonical health");require(Math.abs(WandProgression.get(target,WizardAffinity.FIRE).xp()-xp-12)<.01,"Owned Pyre XP incorrect");
                }
                if(elapsed==48){
                    float health=boss.getHealth();double xp=WandProgression.get(target,WizardAffinity.FIRE).xp();
                    require(SpellCombat.damage(head,world,world.getDamageSources().inFire(),10,target,WizardAffinity.FIRE),"Anonymous owned Inferno damage rejected");
                    damage(health-boss.getHealth(),10,"Owned Inferno canonical health");require(Math.abs(WandProgression.get(target,WizardAffinity.FIRE).xp()-xp-10)<.01,"Owned Inferno XP incorrect");
                    checks.add("Owned anonymous Pyre/Inferno sources retain damage and canonical XP");
                    boss.stopFight();boss.startFight(CENTRE,List.of(target,dodge));boss.testAction(target,SETUP);step=19;elapsed=0;
                }
            }
            case 19 -> {
                // Nature leaves nothing on the ground for a boss to stand in; this step only hands on.
                if(elapsed==1){step=20;elapsed=0;}
            }
            case 20 -> {
                if(elapsed==1)placeFootFire(target,false);
                if(elapsed==5){
                    require(boss.getHealth()<flowerHealth,"Actual owned foot coals dealt no Roc damage");
                    require(Math.abs(WandProgression.get(target,WizardAffinity.FIRE).xp()-flowerXp-(flowerHealth-boss.getHealth()))<.01,"Actual foot coals did not credit canonical health XP");
                    TemporaryBlockManager.restoreTemporaryBlocks(world,firePlacement);boss.stopFight();boss.startFight(CENTRE,List.of(target,dodge));boss.testAction(target,SETUP);placeFootFire(target,true);
                }
                if(elapsed==9){
                    require(boss.getHealth()<flowerHealth,"Actual owned foot flame dealt no Roc damage");
                    require(boss.isOnFire()&&SpellCombat.burnOwner(boss,world.getDamageSources().onFire())==target,"Actual placed Inferno flame did not ignite canonical boss with caster owner");
                    require(Math.abs(WandProgression.get(target,WizardAffinity.FIRE).xp()-flowerXp-(flowerHealth-boss.getHealth()))<.01,"Actual foot flame did not credit canonical health XP");
                    TemporaryBlockManager.restoreTemporaryBlocks(world,firePlacement);boss.extinguish();boss.stopFight();boss.startFight(CENTRE,List.of(target,dodge));boss.testAction(target,SETUP);placeFootFire(outsider,false);
                }
                if(elapsed==13){
                    require(boss.getHealth()==flowerHealth&&WandProgression.get(outsider,WizardAffinity.FIRE).xp()==flowerXp,"Nonparticipant foot coals damaged/rewarded Roc");
                    TemporaryBlockManager.restoreTemporaryBlocks(world,firePlacement);placeFootFire(outsider,true);
                }
                if(elapsed==17){
                    require(boss.getHealth()==flowerHealth&&!boss.isOnFire()&&WandProgression.get(outsider,WizardAffinity.FIRE).xp()==flowerXp,"Nonparticipant foot flame damaged/ignited/rewarded Roc");
                    TemporaryBlockManager.restoreTemporaryBlocks(world,firePlacement);checks.add("Actual owned foot coals/flame damage and credit XP/burn owner; outsider ground fire ignored");
                    boss.stopFight();boss.startFight(CENTRE,List.of(target,dodge));boss.testAction(target,SETUP);step=4;elapsed=0;
                }
            }
            case 21 -> {
                if(elapsed==39)require(!boss.charged(),"Roc charged before tick40");
                if(elapsed==40)require(boss.charged(),"Roc not charged at tick40");
                if(elapsed==90)require(effects().stream().anyMatch(e->e.kind()==RocEffectEntity.Kind.CHARGE_BOLT),"Charge bolt missing at tick90");
                if(elapsed==StormRocRules.CHARGE_TICKS+2){
                    require(boss.phaseTwo()&&boss.stage()==StormRocRules.Stage.AIR,"CHARGE did not finish in phase-two AIR: "+boss.status());
                    damage(boss.combat().healthFloor(),boss.getMaxHealth()*.375f,"Phase-two first landing floor");
                    var ts=effects().stream().filter(e->e.kind()==RocEffectEntity.Kind.TORNADO).toList();
                    require(ts.size()==3,"Phase two did not have three tornadoes");
                    require(effects().stream().anyMatch(e->e.kind()==RocEffectEntity.Kind.STORM&&flatDistance(e.getEntityPos(),CENTRE.toCenterPos())<1),"Phase two has no storm marker at the summit centre");
                    for(int i=0;i<ts.size();i++){require(ts.get(i).radius()==7,"Phase-two tornado radius");for(int j=0;j<i;j++)require(flatDistance(ts.get(i).getEntityPos(),ts.get(j).getEntityPos())>=18,"Phase-two tornado spacing below18");}
                    checks.add("Skip starts invulnerable CHARGE, tick40 charged flag, tick90 bolt, phase-two AIR, .375 landing floor and three radius7 separated tornadoes");
                    skyAttacks = 0;
                    lastSkyPose = Long.MIN_VALUE;
                    step=31;elapsed=0;
                }
            }
            case 31 -> {
                stageSkyPlayers();
                countSkyAttacks();
                if (boss.stage() == Stage.SMASH) {
                    require(skyAttacks == 2, "Phase-two Normal stretch made " + skyAttacks + " sky attacks");
                    checks.add("Phase-two Normal air stretch makes two sky attacks before the chain smash");
                    place(target,new Vec3d(45.5,135,.5));
                    place(dodge,new Vec3d(-45.5,135,.5));
                    boss.testChain();step=22;elapsed=0;
                }
                require(elapsed < 950, "Phase-two sky stretch never began a chain smash: " + boss.status());
            }
            case 22 -> {
                var marks=effects().stream().filter(e->e.kind()==RocEffectEntity.Kind.DIVE_MARKER).toList();
                for(var m:marks)if(chainMarkers.add(m.getUuid())){
                    int n=chainMarkers.size();int hop=StormRocRules.SMASH_PAUSE+StormRocRules.SMASH_WARNING;int expected=n==1?20:61+(n-2)*hop;
                    require(elapsed==expected,"Chain marker"+n+" at tick"+elapsed+" expected"+expected);
                    require(m.radius()==8&&m.warningTicks()==(n==1?40:hop-1),"Chain marker radius/warning");
                    if(lastMark!=null)require(flatDistance(lastMark,m.getEntityPos())<=SMASH_HOP+.01,
                            "Chain marker "+n+" exceeded hop range: "+lastMark+" to "+m.getEntityPos());
                    if(n<4)require(StormSummit.beyondRim(CENTRE,m.getEntityPos())<=-13+.001,"Chain mark lacked rim margin");
                    else require(flatDistance(CENTRE.toCenterPos(),m.getEntityPos())<=24.01,"Final chain mark outside24");
                    lastMark=m.getEntityPos();chainMark=m;markerAt=elapsed;
                    if(n==2){target.setPosition(lastMark.x,lastMark.y+1,lastMark.z);target.setVelocity(Vec3d.ZERO);target.setHealth(200);before=200;}
                }
                if(chainMark!=null){
                    int due=markerAt+chainMark.warningTicks();
                    if(elapsed<due)require(!chainMark.isRemoved(),"Chain marker ended before slam");
                    if(elapsed==due){
                        require(chainMark.isRemoved(),"Chain marker survived slam");
                        // The body hops no further than its circle: the bill is 26 blocks ahead of the feet.
                        if(lastBody!=null)require(flatDistance(lastBody,boss.getEntityPos())<=25.01,"Chain body hop exceeded25: "+flatDistance(lastBody,boss.getEntityPos()));
                        lastBody=boss.getEntityPos();
                        require(effects().stream().anyMatch(e->e.kind()==AIR_RING&&Math.abs(e.radius()-SMASH_BLAST*.6)<.01&&flatDistance(e.getEntityPos(),lastMark)<.01&&e.effectTicks(0)==0),"Slam did not emit blast air rings");
                        if(chainMarkers.size()==2){damage(before-target.getHealth(),12,"Later chain slam diamond damage");target.setPosition(55,135,0);target.setVelocity(Vec3d.ZERO);}
                    }
                }
                if(elapsed==60+3*(StormRocRules.SMASH_PAUSE+StormRocRules.SMASH_WARNING)){require(chainMarkers.size()==4&&boss.stage()==StormRocRules.Stage.STUCK,"Fourth slam did not leave STUCK with exactly4 markers");checks.add("Four chain markers, launch/warnings/pauses, hop caps, rim margins, later12HP slam and four air-ring blasts");step=23;elapsed=0;}
            }
            case 23 -> {
                if (elapsed == 165) {
                    require(boss.stage() == Stage.BRAWL, "Final slam did not return to BRAWL");
                    require(effectsOf(LANE).isEmpty() && effectsOf(FEATHER).isEmpty(), "Sky attacks continued in BRAWL");
                    checks.add("Phase two returns to brawl after its final slam without ongoing sky attacks");
                    boss.setHealth(1.005f);step=28;elapsed=0;
                }
            }
            case 28 -> {
                require(boss.stage()==StormRocRules.Stage.COMPLETE&&boss.defeated()&&boss.fightComplete(),"Phase-two health threshold did not defeat Roc");require(effects().isEmpty(),"Defeat left effects alive");checks.add("1.005HP defeats on next tick, COMPLETE/defeated/fightComplete and all effects cleared");
                boss.discard();target.setHealth(200);dodge.setHealth(200);
                for(int x=-8;x<=8;x++)for(int z=-8;z<=8;z++){world.getChunk(64+x,z);world.setChunkForced(64+x,z,true);}
                StormSummitManager.enter(target,1);StormSummitManager.enter(dodge,1);step=7;elapsed=0;
            }
            default -> throw new AssertionError("Unknown fixture stage");
        }
    }
    private void countSkyAttacks() {
        if (boss.stage() == Stage.AIR && boss.poseName().equals("spire_flight") && boss.poseStart() != lastSkyPose) {
            lastSkyPose = boss.poseStart();
            skyAttacks++;
            if (skyAttacks == 1)
                require(!effectsOf(LANE).isEmpty(), "The first sky attack was not a flyby");
        }
    }
    private void stageSkyPlayers() {
        place(target,new Vec3d(12.5,132,.5));
        place(dodge,new Vec3d(-12.5,132,.5));
    }
    private void stageFanPlayers() {
        place(target,fanMark);
        place(dodge,fanGap);
    }
    private void restartFight() {
        boss.stopFight();
        for (var p : List.of(target,dodge,outsider)) {
            p.setHealth(200);
            p.timeUntilRegen = 0;
            place(p,new Vec3d(.5,101,.5));
        }
        boss.startFight(CENTRE,List.of(target,dodge));
    }
    private void restartSky(StormRocBrain.SkyMove move) {
        restartFight();
        if (move == StormRocBrain.SkyMove.SWOOP) {
            boss.stopFight();
            boss.startFight(CENTRE,List.of(target));
        }
        require(boss.testSky(move), "Could not start fixture sky move " + move + ": " + boss.status());
    }
    private static void place(ServerPlayerEntity player, Vec3d position) {
        player.setPosition(position);
        player.setVelocity(Vec3d.ZERO);
    }
    private List<RocEffectEntity> effectsOf(RocEffectEntity.Kind kind) {
        return effects().stream().filter(e -> e.kind()==kind).toList();
    }
    private static float diamondDamage(float raw) {
        float effectiveArmor = Math.clamp(20-raw/(2+8/4f),20*.2f,20);
        return raw*(1-effectiveArmor/25);
    }
    private static double flatDistance(Vec3d a,Vec3d b){return a.subtract(b).horizontalLength();}
    private void placeFootFire(ServerPlayerEntity owner,boolean flame){
        Vec3d foot=boss.socket("left_foot");fireCell=BlockPos.ofFloored(foot.x,101.03,foot.z);
        firePlacement=TemporaryBlockManager.placeTrackedTemporaryBlocks(world,List.of(fireCell),(flame?ModSpellBlocks.INFERNO_FLAME:ModSpellBlocks.PYRE_COALS).getDefaultState(),80,s->s.isAir()||s.isReplaceable(),owner.getUuid());
        require(firePlacement.placedCount()==1&&owner.getUuid().equals(TemporaryBlockManager.casterAt(world,fireCell)),"Actual owned foot fire placement failed");
        flowerHealth=boss.getHealth();flowerXp=WandProgression.get(owner,WizardAffinity.FIRE).xp();
    }
    private StormRocEntity managedBoss(BlockPos centre)throws Exception{
        var registry=StormRocEncounter.class.getDeclaredField("fights");registry.setAccessible(true);
        Object fight=((Map<?,?>)registry.get(null)).get(centre);if(fight==null)return null;
        var field=fight.getClass().getDeclaredField("boss");field.setAccessible(true);return (StormRocEntity)field.get(fight);
    }
    private String retryDiagnostics(StormRocEntity reference){
        String players=world.getPlayers().stream().map(p->p.getName().getString()+" pos="+p.getEntityPos()+" world="+p.getEntityWorld().getRegistryKey().getValue()+" mode="+p.interactionManager.getGameMode()+" alive="+p.isAlive()+" health="+p.getHealth()).toList().toString();
        String rocs=world.getEntitiesByClass(StormRocEntity.class,new Box(512,0,-512,1536,400,512),e->true).stream().map(r->r.getUuid()+" "+r.status()+" pos="+r.getEntityPos()+" bbox="+r.getBoundingBox()+" removed="+r.isRemoved()+" age="+r.age).toList().toString();
        String saved=reference==null?"null":reference.getUuid()+" "+reference.status()+" pos="+reference.getEntityPos()+" bbox="+reference.getBoundingBox()+" removed="+reference.isRemoved()+" age="+reference.age+" participant="+reference.participant(dodge.getUuid())+" worldLookup="+world.getEntity(reference.getUuid());
        return StormSummitManager.status()+"; challenger="+dodge.getEntityPos()+"/"+dodge.getEntityWorld().getRegistryKey().getValue()+"/"+dodge.interactionManager.getGameMode()+"/alive="+dodge.isAlive()+"/health="+dodge.getHealth()+"; allRocs="+rocs+"; managed="+saved+"; worldPlayers="+players;
    }
    private void answerChecks(){
        // The chooser itself is checked by StormRocBrainContractTest; this confirms the shipped sockets feed it.
        var under=StormRocBrain.weights(new StormRocBrain.Read(2,0),null,null).keySet();
        require(under.contains(StormRocRules.Action.WING)&&!under.contains(StormRocRules.Action.BITE)&&!under.contains(StormRocRules.Action.SCREAM),"Target between the Roc's feet drew a head attack: "+under);
        require(StormRocBrain.weights(new StormRocBrain.Read(5,170),null,null).keySet().equals(java.util.Set.of(StormRocRules.Action.WING)),"Target behind the Roc drew anything but the Thunderclap");
        var front=StormRocBrain.weights(new StormRocBrain.Read(12.5,0,true,false,false,false,false,false,false,true,0),null,null).keySet();
        require(front.containsAll(List.of(StormRocRules.Action.BITE,StormRocRules.Action.SWING_LEFT,StormRocRules.Action.SCREAM)),"Target in bill reach lacked head attacks: "+front);
        require(!StormRocBrain.weights(new StormRocBrain.Read(7.5,0),null,null).containsKey(StormRocRules.Action.BITE),"Bite offered where its bill cannot reach");
        require(!StormRocBrain.weights(new StormRocBrain.Read(12.5,0),StormRocRules.Action.BITE,StormRocRules.Action.BITE).containsKey(StormRocRules.Action.BITE),"Brawl made the same attack three times running");
        checks.add("Brawl answers every place to stand: the Thunderclap under and behind it, head attacks only within reach, no attack three times running");
    }
    private List<RocEffectEntity> effects(){return world.getEntitiesByClass(RocEffectEntity.class,AREA,e->!e.isRemoved());}
    private List<RocEffectEntity> tornadoes(){return effects().stream().filter(e->e.kind()==RocEffectEntity.Kind.TORNADO).toList();}
    private void next(){step++;elapsed=0;}
    private static void damage(float actual,float expected,String name){require(Math.abs(actual-expected)<.12,name+": expected "+expected+" got "+actual);}
    private ServerPlayerEntity player(MinecraftServer server,String name,double x,double y,double z)throws Exception{
        var helper=com.anton.elementalwands.arena.GuardianNaveSmokeMod.class.getDeclaredMethod("player",MinecraftServer.class,ServerWorld.class,UUID.class,String.class,double.class,double.class,double.class);
        helper.setAccessible(true);return (ServerPlayerEntity)helper.invoke(null,server,world,UUID.randomUUID(),name,x,y,z);
    }
    private static void require(boolean condition,String message){if(!condition)throw new AssertionError(message);}
}
