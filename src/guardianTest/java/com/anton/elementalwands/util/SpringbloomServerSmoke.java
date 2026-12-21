package com.anton.elementalwands.util;

import com.anton.elementalwands.data.*;
import com.anton.elementalwands.entity.SentryBloomPodEntity;
import com.anton.elementalwands.entity.SpringbloomEntity;
import com.anton.elementalwands.registry.*;
import java.nio.file.*;
import java.util.*;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.LeavesBlock;
import net.minecraft.block.StairsBlock;
import net.minecraft.entity.MovementType;
import net.minecraft.item.ItemStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Hand;
import net.minecraft.util.math.*;

public final class SpringbloomServerSmoke implements ModInitializer {
    private int tick;
    private ServerPlayerEntity owner,enemy;
    private final BlockPos forest=new BlockPos(12,100,0);
    private final BlockPos pad=new BlockPos(0,100,0);
    public void onInitialize(){ServerTickEvents.END_SERVER_TICK.register(server->{try{run(server);}catch(Throwable e){e.printStackTrace();try{Files.writeString(Path.of("HUB_FAILED.txt"),e.toString());}catch(Exception ignored){}server.stop(false);}});}
    private void run(MinecraftServer server)throws Exception {
        int t=++tick;
        if(t==30){
            owner=player(server,"SpringCaster",.5,100,-3);enemy=player(server,"SpringEnemy",.5,100,3);
            var w=owner.getEntityWorld();for(int x=-25;x<=30;x++)for(int z=-20;z<=20;z++)w.setBlockState(new BlockPos(x,99,z),Blocks.STONE.getDefaultState());
            for(int x=-1;x<=1;x++)for(int z=-5;z<=-1;z++){
                w.setBlockState(new BlockPos(x,99,z),Blocks.GRASS_BLOCK.getDefaultState());
                w.setBlockState(new BlockPos(x,100,z),((x+z)%2==0?Blocks.SHORT_GRASS:Blocks.LEAF_LITTER).getDefaultState());
            }
            for(var p:List.of(owner,enemy)){p.setLoaded(true);p.onTeleportationDone();p.setNoGravity(true);p.setHealth(20);p.getHungerManager().setFoodLevel(10);}
            owner.setAttached(EWAttachments.AFFINITY,"NATURE");owner.setStackInHand(Hand.MAIN_HAND,new ItemStack(ModItems.FRACTURED_WAND));
            require(!SpringbloomManager.cast(owner),"Unowned spell cast");
            WandProgression.earn(owner,WizardAffinity.NATURE,500);WandProgression.purchase(owner,"NATURE","springbloom");
            require(WandProgression.owns(owner,WandSpells.find("springbloom")),"Purchase failed");
            require(WandSpells.forAffinity(WizardAffinity.NATURE).stream().map(WandSpells.Spell::id).toList()
                    .equals(List.of("seed", "thorn_lash", "tendril_bloom", "springbloom", "overgrowth", "shoulder_bloom", "overripe", "vine_swing")),
                    "Unexpected nature catalog or starter order");
            WandLoadouts.equip(owner,"NATURE",0,"springbloom");owner.setYaw(0);owner.setPitch(65);
            WandLoadouts.cast(owner,0);require(owner.getAttachedOrElse(EWAttachments.SPRINGBLOOM_READY,0L)>0,"Equipped cast did not start cooldown");
            owner.setStackInHand(Hand.MAIN_HAND,new ItemStack(ModItems.FRACTURED_WAND));
            require(!SpringbloomManager.cast(owner),"Fresh wand bypassed cooldown");
        }
        if(t==45){require(owner.getEntityWorld().getEntitiesByClass(SpringbloomEntity.class,new Box(-30,95,-25,30,140,25),SpringbloomEntity::open).size()==1,"Thrown pod did not plant");}
        if(t==50){
            require(SpringbloomManager.plant(owner,pad),"Could not plant collision fixture");
            // A hostile player falling from 25 blocks must be caught before damage, then launched.
            enemy.setPosition(.22,125,.5);enemy.setOnGround(false);enemy.fallDistance=25;
            enemy.setVelocity(.28,-5,0);enemy.move(MovementType.SELF,new Vec3d(.28,-30,0));
            require(enemy.getHealth()==20,"Incoming fall damaged player");
            require(enemy.getVelocity().y>SpringbloomRules.UPWARD_SPEED-.1,"Pad did not launch descending enemy: "+enemy.getVelocity()+" at "+enemy.getEntityPos());
            require(SpringbloomManager.protectedFall(enemy),"Launch did not grant fall protection");
            double startY=enemy.getY(),startX=enemy.getX(),top=startY;Vec3d v=enemy.getVelocity();
            for(int i=0;i<65;i++){
                enemy.setVelocity(v);enemy.move(MovementType.SELF,v);top=Math.max(top,enemy.getY());
                if(i==0)packet(enemy,enemy.getY(),false); // The client reports its first airborne tick.
                if(enemy.isOnGround())break;
                v=new Vec3d(v.x*.91,(v.y-.08)*.98,v.z*.91);
            }
            require(top-startY>14 && top-startY<16.5,"Wrong apex "+(top-startY));
            require(enemy.getX()-startX>19.5 && enemy.getX()-startX<22,"Wrong horizontal distance "+(enemy.getX()-startX));
            enemy.handleFallDamage(25,1,enemy.getDamageSources().fall());
            require(enemy.getHealth()==20,"Launch landing damaged player");
            require(!SpringbloomManager.protectedFall(enemy),"Protection survived landing");
            enemy.timeUntilRegen=0;enemy.handleFallDamage(6,1,enemy.getDamageSources().fall());require(enemy.getHealth()<20,"Later ordinary fall remained protected");
        }
        if(t==52){
            // Running into the cushion's side launches along the runner's facing (yaw -90 faces +X).
            enemy.setPosition(-2,100,.5);enemy.setOnGround(true);enemy.setVelocity(0,0,0);enemy.setYaw(-90);enemy.setSprinting(true);
            enemy.setPlayerInput(new net.minecraft.util.PlayerInput(true,false,false,false,false,false,true));
            enemy.move(MovementType.SELF,new Vec3d(2,0,0));
            require(enemy.getVelocity().y>SpringbloomRules.UPWARD_SPEED-.1 && enemy.getVelocity().x>SpringbloomRules.MAX_HORIZONTAL_SPEED-.1
                    && Math.abs(enemy.getVelocity().z)<.01,"Run-in did not launch along facing: "+enemy.getVelocity());
            require(SpringbloomManager.protectedFall(enemy),"Run-in launch did not grant fall protection");
            enemy.setPlayerInput(net.minecraft.util.PlayerInput.DEFAULT);enemy.setSprinting(false);enemy.setVelocity(0,0,0);
            // The launch packet race: the packet that sets off a launch reports the player grounded, and later
            // ones do too until the client applies the launch. That contact, or a landing hit, is not the landing.
            owner.setHealth(20);owner.setPosition(.5,125,.5);owner.setOnGround(false);owner.fallDistance=25;
            owner.move(MovementType.SELF,new Vec3d(0,-30,0));require(SpringbloomManager.protectedFall(owner),"Owner catch fixture failed");
            owner.setPosition(.5,100,-3);owner.setOnGround(true);owner.setVelocity(0,0,0);
            owner.handleFallDamage(6,1,owner.getDamageSources().fall());
            require(owner.getHealth()==20 && SpringbloomManager.protectedFall(owner),"A landing before lift-off ended protection");
        }
        if(t==59){
            require(SpringbloomManager.protectedFall(owner),"Ground contact before lift-off ended protection");
            // Before the client applies the launch it may step up, then jump to a full vanilla apex and
            // land with a fall hit; none of that is the launch.
            packet(owner,100.5,true);packet(owner,101.5,false);packet(owner,101.75,false);packet(owner,101,false);
            packet(owner,100.5,true);packet(owner,100,true);
        }
        if(t==63){
            require(SpringbloomManager.protectedFall(owner),"A step or jump before the launch counted as lift-off");
            packet(owner,102,false);packet(owner,100,true);
        }
        if(t==67)require(!SpringbloomManager.protectedFall(owner),"Ground contact after lift-off kept protection");
        if(t==55){
            enemy.setPosition(-2,100,.5);enemy.setOnGround(true);enemy.setVelocity(.28,0,0);
            enemy.move(MovementType.SELF,new Vec3d(2,0,0));require(enemy.getY()==100 && enemy.getX()<-.4,"Could walk onto pad");
            require(enemy.getVelocity().y<1,"Side contact launched");
            // Landing on the overhanging edge must be as safe as landing centrally.
            enemy.setHealth(20);enemy.setPosition(-.18,125,.5);enemy.setOnGround(false);enemy.fallDistance=25;
            enemy.move(MovementType.SELF,new Vec3d(0,-30,0));require(enemy.getHealth()==20 && enemy.getVelocity().y>SpringbloomRules.UPWARD_SPEED-.1,"Rim catch failed");
            enemy.setPosition(5,100,5);enemy.setOnGround(true);
            require(owner.getEntityWorld().breakBlock(pad,false,enemy),"Enemy could not break flower");
        }
        if(t==60){
            require(!SpringbloomManager.hasPad(owner.getEntityWorld(),pad),"Broken pad remained active");
            require(SpringbloomManager.plant(owner,pad),"Expiry pad failed");
            owner.getEntityWorld().setBlockState(pad.down(),Blocks.AIR.getDefaultState());
        }
        if(t==64){require(owner.getEntityWorld().getBlockState(pad).isAir(),"Support loss left pad");owner.getEntityWorld().setBlockState(pad.down(),Blocks.STONE.getDefaultState());
            owner.getEntityWorld().setBlockState(pad.up(2),Blocks.STONE.getDefaultState());require(!SpringbloomManager.plant(owner,pad),"Planted under ceiling");
            owner.getEntityWorld().setBlockState(pad.up(2),Blocks.AIR.getDefaultState());require(SpringbloomManager.plant(owner,pad),"Expiry placement failed");}
        if(t==64+L-1)require(owner.getEntityWorld().getBlockState(pad).isOf(ModSpellBlocks.SPRINGBLOOM),"Pad expired early");
        if(t==64+L+2){require(owner.getEntityWorld().getBlockState(pad).isAir(),"Pad outlived its lifetime");
            owner.getEntityWorld().setBlockState(pad,ModSpellBlocks.SPRINGBLOOM.getDefaultState());}
        if(t==64+L+6){require(owner.getEntityWorld().getBlockState(pad).isAir(),"Orphan pad survived reload cleanup");
            require(SpringbloomManager.plant(owner,pad),"Owner exit fixture failed");owner.setAttached(EWAttachments.AFFINITY,"FIRE");}
        if(t==64+L+10){require(owner.getEntityWorld().getBlockState(pad).isAir(),"Affinity exit left pad");owner.setAttached(EWAttachments.AFFINITY,"NATURE");}
        if(t==F){
            var w=owner.getEntityWorld();
            for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++)w.setBlockState(forest.add(x,-1,z),Blocks.GRASS_BLOCK.getDefaultState());
            w.setBlockState(forest,Blocks.SHORT_GRASS.getDefaultState());w.setBlockState(forest.east(),Blocks.FERN.getDefaultState());
            w.setBlockState(forest.west(),Blocks.LEAF_LITTER.getDefaultState());
            require(SpringbloomManager.plant(owner,forest),"Grass/fern/litter blocked planting");
            require(w.getBlockState(forest.east()).isOf(Blocks.FERN)&&w.getBlockState(forest.west()).isOf(Blocks.LEAF_LITTER),"Adjacent plants changed");
            require(SpringbloomManager.plant(owner,pad),"Replacement fixture failed");
            require(w.getBlockState(forest).isOf(Blocks.SHORT_GRASS),"Covered grass not restored");
            w.setBlockState(forest,Blocks.LEAF_LITTER.getDefaultState());require(SpringbloomManager.plant(owner,forest),"Leaf litter blocked center");
            require(SpringbloomManager.plant(owner,pad),"Second replacement failed");require(w.getBlockState(forest).isOf(Blocks.LEAF_LITTER),"Leaf litter not restored");
            net.minecraft.block.TallPlantBlock.placeAt(w,Blocks.TALL_GRASS.getDefaultState(),forest,3);
            require(SpringbloomManager.plant(owner,forest),"Tall grass blocked center");
            require(w.getBlockState(forest.up()).isAir(),"Tall grass upper half still covers pad");
            require(SpringbloomManager.plant(owner,pad),"Tall grass restoration fixture failed");
            require(w.getBlockState(forest).isOf(Blocks.TALL_GRASS)&&w.getBlockState(forest.up()).isOf(Blocks.TALL_GRASS),"Tall grass pair not restored");
            w.setBlockState(forest.up(2),Blocks.OAK_LEAVES.getDefaultState());
            require(!SpringbloomManager.plant(owner,forest),"Solid leaf canopy allowed over pad");w.setBlockState(forest.up(2),Blocks.AIR.getDefaultState());
            require(SpringbloomManager.plant(owner,forest),"Tall grass expiry planting failed");
        }
        if(t==F+L+3){
            var w=owner.getEntityWorld();
            require(w.getBlockState(forest).isOf(Blocks.TALL_GRASS)&&w.getBlockState(forest.up()).isOf(Blocks.TALL_GRASS),"Tall grass lost on expiry");
            w.setBlockState(forest,Blocks.AIR.getDefaultState());w.setBlockState(forest.up(),Blocks.AIR.getDefaultState());
            w.setBlockState(forest,Blocks.WATER.getDefaultState());require(!SpringbloomManager.plant(owner,forest),"Water replaced");
            w.setBlockState(forest,Blocks.AIR.getDefaultState());
            w.setBlockState(forest,ModSpellBlocks.NATURE_ROOTS.getDefaultState());require(!SpringbloomManager.plant(owner,forest),"Existing Nature growth replaced");
        }
        if(t==30+C-1)require(!SpringbloomManager.cast(owner),"Cooldown ended early");
        // Recovered on time; the recovery cast waits until the pad fixtures are done, since a new pod replaces the owner's pad.
        if(t==30+C+1)require(owner.getAttachedOrElse(EWAttachments.SPRINGBLOOM_READY,0L)<=server.getOverworld().getTime(),"Cooldown failed to recover");
        if(t==F+L+7){
            var w=owner.getEntityWorld();w.setBlockState(forest,Blocks.AIR.getDefaultState());
            w.setBlockState(forest.east(),Blocks.STONE.getDefaultState());w.setBlockState(forest.north(),Blocks.OAK_LOG.getDefaultState());
            require(SpringbloomManager.plant(owner,forest),"Neighbors prevented a partial flower");
            int cells=w.getBlockState(forest).get(com.anton.elementalwands.block.SpringbloomBlock.OPEN_CELLS);
            require((cells&SpringbloomFootprint.CENTER)!=0 && (cells&SpringbloomFootprint.bit(1,0))==0
                    && (cells&SpringbloomFootprint.bit(0,-1))==0,"Incorrect blocked-cell mask");
            require(!SpringbloomFootprint.overlaps(cells,forest,new Box(13.2,100,0.2,13.8,102,.8)),"Blocked edge still catches players");
            require(w.getBlockState(forest.east()).isOf(Blocks.STONE)&&w.getBlockState(forest.north()).isOf(Blocks.OAK_LOG),"Plant overwrote an obstacle");
            enemy.setHealth(20);enemy.setPosition(12.5,105,.5);enemy.setOnGround(false);enemy.fallDistance=20;
            enemy.move(MovementType.SELF,new Vec3d(0,-8,0));require(enemy.getHealth()==20&&enemy.getVelocity().y>SpringbloomRules.UPWARD_SPEED-.1,"Partial center failed to catch falling player");
            enemy.setPosition(5,100,5);enemy.setOnGround(true);
            w.setBlockState(forest.east(),Blocks.AIR.getDefaultState());
            w.setBlockState(forest.west(),Blocks.STONE.getDefaultState());
        }
        if(t==F+L+10){
            int cells=owner.getEntityWorld().getBlockState(forest).get(com.anton.elementalwands.block.SpringbloomBlock.OPEN_CELLS);
            require((cells&SpringbloomFootprint.bit(1,0))!=0&&(cells&SpringbloomFootprint.bit(-1,0))==0,"Footprint did not follow obstacle edits");
            owner.getEntityWorld().setBlockState(forest.east(),Blocks.STONE_SLAB.getDefaultState());
        }
        if(t==F+L+13){
            enemy.setPosition(13.5,101.5,.5);enemy.setOnGround(false);enemy.setVelocity(0,-1,0);enemy.fallDistance=0;
            enemy.move(MovementType.SELF,new Vec3d(0,-3,0));
            require(Math.abs(enemy.getY()-100.5)<.01&&enemy.getVelocity().y<1,"Invisible clipped edge launched player above slab: "+enemy.getEntityPos());
        }
        int elapsed=t-(F+L+14);
        int groundTicks=Landing.values().length*6;
        if(elapsed>=0 && elapsed<groundTicks)checkBloomGround(elapsed);
        if(elapsed==groundTicks){owner.setPitch(-90);require(SpringbloomManager.cast(owner),"Recovered cooldown refused a cast");}
        if(elapsed==groundTicks+1){

            Files.writeString(Path.of("HUB_PASSED.txt"),"Springbloom server passed: ordered Nature catalog, ownership/purchase/equip, both blooms on paths, farmland, stair treads, risers, natural and placed leaves, waterlogged stair and leaf rejection, path run-in and canopy launches, player-owned cooldown, hostile high-fall catch, rim catch, ~15-block apex/~21-block travel, run-in launch along facing, protection through the launch packet race until a real move packet lifts off (steps and jumps do not count), protected landing then ordinary fall damage, landing after lift-off, no side activation without movement input, destruction, support/ceiling checks, exact lifetime expiry, orphan and affinity cleanup, thrown pod through forest floor cover, grass/fern/leaf-litter placement, tall-plant restoration, canopy/fluid/growth rejection, partial placement beside obstacles, obstacle preservation, clipped collision, partial high-fall catch, and live footprint updates. Client physics needs its separate native fixture.\n");server.stop(false);}
    }
    private enum Landing { PATH, FARMLAND, LOW_TREAD, HIGH_TREAD, RISER, CANOPY, PLACED_LEAVES }

    // Send both real pods through the same collision geometry. Allow several ticks for
    // support checks and vanilla path/farmland updates before inspecting the result.
    private void checkBloomGround(int elapsed){
        var w=owner.getEntityWorld();
        Landing sample=Landing.values()[elapsed/6];
        BlockPos spring=new BlockPos(3,100,2+sample.ordinal()*2), sentry=spring.east(4);
        BlockState floor=switch(sample){
            case PATH -> Blocks.DIRT_PATH.getDefaultState();
            case FARMLAND -> Blocks.FARMLAND.getDefaultState().with(net.minecraft.block.FarmlandBlock.MOISTURE,7);
            case LOW_TREAD, HIGH_TREAD, RISER -> Blocks.OAK_STAIRS.getDefaultState().with(StairsBlock.FACING,Direction.NORTH);
            case CANOPY -> Blocks.OAK_LEAVES.getDefaultState().with(LeavesBlock.DISTANCE,1);
            case PLACED_LEAVES -> Blocks.CHERRY_LEAVES.getDefaultState().with(LeavesBlock.PERSISTENT,true);
        };
        if(elapsed%6==0){
            if(sample==Landing.PATH){
                for(var wet:List.of(Blocks.OAK_STAIRS,Blocks.OAK_LEAVES)){
                    w.setBlockState(spring.down(),wet.getDefaultState().with(net.minecraft.state.property.Properties.WATERLOGGED,true));
                    require(!SpringbloomManager.plant(owner,spring) && FlowerTurretManager.rootSpot(w,spring.down())==null,
                            "Waterlogged block supported a flower: "+wet);
                }
                w.setBlockState(spring.west().down(),floor);
                w.setBlockState(spring.west(2).down(),floor);
            }
            for(var at:List.of(spring,sentry)){
                if(sample==Landing.CANOPY)w.setBlockState(at.down(2),Blocks.OAK_LOG.getDefaultState());
                w.setBlockState(at.down(),floor);
                // North-facing stairs have their low tread to the south.
                boolean riser=sample==Landing.RISER;
                Vec3d start=Vec3d.of(at).add(.5,riser?-.25:.75,sample==Landing.HIGH_TREAD?.25:.75);
                Vec3d velocity=riser?new Vec3d(0,0,-.5):new Vec3d(0,-1.5,0);
                if(at.equals(spring)){
                    var pod=new SpringbloomEntity(ModEntities.SPRINGBLOOM,w);
                    pod.launch(owner);pod.setPosition(start);pod.setVelocity(velocity);w.spawnEntity(pod);
                }else{
                    var bud=new SentryBloomPodEntity(ModEntities.SENTRY_BLOOM_POD,w);
                    bud.launch(owner);bud.setPosition(start);bud.setVelocity(velocity);w.spawnEntity(bud);
                }
            }
        }
        if(elapsed%6!=5)return;
        require(SpringbloomManager.hasPad(w,spring) && w.getBlockState(spring).isOf(ModSpellBlocks.SPRINGBLOOM),
                "Springbloom missed sample "+sample);
        require(w.getBlockState(sentry).isOf(ModSpellBlocks.NATURE_SEEDLING),"Sentry missed sample "+sample);
        for(var at:List.of(spring,sentry))require(w.getBlockState(at.down()).isOf(floor.getBlock()),"Changed terrain at "+at);
        if(sample==Landing.CANOPY){
            enemy.setPosition(3.5,105,spring.getZ()+.5);enemy.setOnGround(false);enemy.setVelocity(0,-1,0);
            enemy.move(MovementType.SELF,new Vec3d(0,-8,0));
            require(enemy.getVelocity().y>SpringbloomRules.UPWARD_SPEED-.1,"Canopy pad did not launch");
            enemy.setVelocity(0,0,0);enemy.setPosition(5,100,5);
        }
        if(sample==Landing.PATH){
            enemy.setPosition(1.5,100-1.0/16,2.5);enemy.setOnGround(true);enemy.setVelocity(0,0,0);
            enemy.setPlayerInput(new net.minecraft.util.PlayerInput(true,false,false,false,false,false,false));
            enemy.move(MovementType.SELF,new Vec3d(2,0,0));
            require(enemy.getVelocity().y>SpringbloomRules.UPWARD_SPEED-.1,"Path run-in did not launch");
            enemy.setPlayerInput(net.minecraft.util.PlayerInput.DEFAULT);enemy.setVelocity(0,0,0);
            enemy.setPosition(5,100,5);
        }
    }
    private static final int L=SpringbloomRules.LIFETIME,C=SpringbloomRules.COOLDOWN,F=64+L+11;
    private int pods(){return owner.getEntityWorld().getEntitiesByClass(SpringbloomEntity.class,new Box(-30,90,-30,30,140,30),e->!e.open()&&!e.isRemoved()).size();}
    private static ServerPlayerEntity player(MinecraftServer s,String name,double x,double y,double z)throws Exception {
        var f=com.anton.elementalwands.arena.GuardianNaveSmokeMod.class.getDeclaredMethod("player",MinecraftServer.class,UUID.class,String.class,double.class,double.class,double.class);f.setAccessible(true);return (ServerPlayerEntity)f.invoke(null,s,UUID.randomUUID(),name,x,y,z);
    }
    /** A client move packet through the real network handler, as if it came from the player's game. */
    private static void packet(ServerPlayerEntity p,double y,boolean ground){
        p.networkHandler.syncWithPlayerPosition();
        p.networkHandler.onPlayerMove(new net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket.PositionAndOnGround(p.getX(),y,p.getZ(),ground,false));
        require(p.getY()==y && p.isOnGround()==ground,"Move packet not accepted at "+y+": "+p.getEntityPos());
    }
    private static void require(boolean c,String why){if(!c)throw new AssertionError(why);}
}
