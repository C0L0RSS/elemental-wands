package com.anton.elementalwands.arena;

import com.anton.elementalwands.data.*;
import com.anton.elementalwands.entity.*;
import com.anton.elementalwands.registry.*;
import com.anton.elementalwands.util.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.block.Blocks;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.item.ItemStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Hand;
import net.minecraft.util.math.*;

/** Actual loadouts, damage, counterplay, cooldowns and cleanup on the hosted server. */
public final class SpaceTricksSmoke implements ModInitializer {
    private int tick, count;
    private static final List<String> KIT = List.of("singularity_bolt","starlings","deja_vu","gravity_well","blink_rift");
    @Override public void onInitialize() {
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            try { run(server, ++tick); }
            catch (Throwable e) {
                e.printStackTrace();
                try { Files.writeString(Path.of("SPACE_TRICKS_FAILED.txt"), "Tick " + tick + " " + e); }
                catch (Exception ignored) {}
                server.stop(false);
            }
        });
    }

    private ServerPlayerEntity mage,foe,dodger,runner,guard,breaker,second,ally,bossCaster,shell,hunter,timeout,close,late,lateFoe,edge,wall,wet,cancelled;
    private FracturedGuardianEntity boss;
    private static void check(boolean ok,String why) { if (!ok) throw new AssertionError(why); }
    private ServerPlayerEntity actor(MinecraftServer server, int x, int z) throws Exception {
        var p = GuardianNaveSmokeMod.player(server,UUID.randomUUID(),"Clock"+ ++count,x+.5,150,z+.5);
        p.setLoaded(true);
        p.onTeleportationDone();
        p.setNoGravity(true);
        p.setYaw(0);
        p.setHeadYaw(0);
        p.setBodyYaw(0);
        p.setPitch(15);
        p.getHungerManager().setFoodLevel(10);
        p.getAttributeInstance(EntityAttributes.MAX_HEALTH).setBaseValue(100);
        p.setHealth(100);
        p.setAttached(EWAttachments.AFFINITY,"SPACE");
        p.setStackInHand(Hand.MAIN_HAND,new ItemStack(ModItems.FRACTURED_WAND));
        WandProgression.grant(p,3);
        p.setAttached(EWAttachments.WAND_LOADOUTS,Map.of("SPACE",KIT));
        return p;
    }
    private static TimeEchoEntity echo(net.minecraft.entity.LivingEntity body) {
        return body.getEntityWorld().getEntitiesByClass(TimeEchoEntity.class,body.getBoundingBox().expand(24),
                e -> e.targetId()==body.getId() && !e.isRemoved()).stream().findFirst().orElse(null);
    }
    private static List<StarlingEntity> stars(ServerPlayerEntity p) {
        return p.getEntityWorld().getEntitiesByClass(StarlingEntity.class,p.getBoundingBox().expand(32),
                s -> !s.isRemoved() && p.getUuid().equals(s.ownerId()));
    }
    private static List<TimeCrystalEntity> crystals(ServerPlayerEntity p) {
        return p.getEntityWorld().getEntitiesByClass(TimeCrystalEntity.class,p.getBoundingBox().expand(4,4,10),e -> !e.isRemoved());
    }
    private static String phase(ServerPlayerEntity p) {
        return p.getAttachedOrElse(EWAttachments.SPELL_HINTS,new net.minecraft.nbt.NbtCompound()).getString(DejaVu.ID,"");
    }
    private void run(MinecraftServer server,int t) throws Exception {
        ServerWorld world=server.getOverworld();
        if(t==14) {
            for(int x=-2;x<=3;x++) for(int z=-1;z<=2;z++) {
                world.getChunk(x,z);
                world.setChunkForced(x,z,true);
            }
            for (var at: BlockPos.iterate(-28,149,-6,45,149,34)) world.setBlockState(at,Blocks.STONE.getDefaultState());
        }
        if(t==30) {
            mage=actor(server,0,0); foe=actor(server,0,6);
            dodger=actor(server,12,0); runner=actor(server,12,6);
            guard=actor(server,24,0); breaker=actor(server,24,6); second=actor(server,25,6); ally=actor(server,23,6);
            var team=server.getScoreboard().addTeam("chrono");
            team.setFriendlyFireAllowed(true);
            for(var p:List.of(guard,ally)) server.getScoreboard().addScoreHolderToTeam(p.getName().getString(),team);
            bossCaster=actor(server,-14,0);
            boss=new FracturedGuardianEntity(ModEntities.FRACTURED_GUARDIAN,world);
            boss.addCommandTag("ew_guardian_passive");
            boss.setNoGravity(true);boss.setAiDisabled(true);boss.setPosition(-13.5,150,6.5);
            world.spawnEntity(boss);
            shell=actor(server,0,21);hunter=actor(server,0,23);
            timeout=actor(server,18,21);close=actor(server,18,23);
            wall=actor(server,-21,17); wet=actor(server,-11,17); cancelled=actor(server,35,17);
            wall.setPitch(0);
            for (var at: BlockPos.iterate(-21,150,20,-21,153,20)) world.setBlockState(at,Blocks.STONE.getDefaultState());
            for (var at: BlockPos.iterate(-12,150,21,-10,150,25)) world.setBlockState(at,Blocks.WATER.getDefaultState());
            late=actor(server,34,0);lateFoe=actor(server,37,6);edge=actor(server,36,10);
        }
        if(t==40) {
            for(var p: List.of(mage,dodger,guard,bossCaster,late,wall,wet,cancelled)) WandLoadouts.cast(p,2);
            check(crystals(mage).size()==1 && phase(mage).isEmpty(),"Trap deployed on click");
            WandLoadouts.cast(shell,1);
            WandLoadouts.cast(timeout,1);
            check(stars(shell).size()==4 && !shell.canHit() && !shell.canBeHitByProjectile(),"Disguise missing");
        }
        if(t==43) {
            WandLoadouts.cast(mage,2);
            check(crystals(mage).size()==1 && crystals(mage).getFirst().getZ()>2 && phase(mage).isEmpty(),"Flight or recast");
            cancelled.setAttached(EWAttachments.AFFINITY,"NATURE");
        }
        if(t==49) {
            WandLoadouts.cast(shell,1,false);
            WandLoadouts.cast(shell,0);
            check(Starlings.hidden(shell) && stars(shell).size()==4 && hunter.getHealth()==100,"Hold or off-slot cast");
            var real=stars(shell).stream().min(Comparator.comparingDouble(s->s.getEntityPos().subtract(shell.getEntityPos()).horizontalLengthSquared())).orElseThrow();
            check(real.damage(world,world.getDamageSources().playerAttack(hunter),1),"Could not break real star");
            check(!Starlings.hidden(shell) && shell.canHit() && stars(shell).isEmpty() && hunter.getHealth()==100,
                    "Forced burst, visibility or leftover stars");
        }
        if(t==55) {
            check(crystals(mage).isEmpty() && phase(mage).equals("SET"),"Missing landing");
            check(crystals(wall).isEmpty() && phase(wall).equals("SET"),"Wall did not drop the crystal");
            check(crystals(wet).isEmpty() && phase(wet).isEmpty(),"Fluid planted a trap");
            check(crystals(cancelled).isEmpty() && phase(cancelled).isEmpty(),"Cancelled flight planted a trap");
        }
        if(t==66) check(phase(mage).equals("SET"),"Flight shortened arming");
        if(t==75) {
            check(phase(mage).equals("TRIP"),"No warning after landing");
            check(echo(foe)==null && echo(runner)==null,"Instant mark");
            runner.setPosition(14.5,150,8.9);
            edge.setPosition(36.5,150,8.5);
            WandLoadouts.cast(mage,2);
        }
        if(t==88) {
            check(echo(foe)!=null && echo(runner)==null,"Dodge across the diagonal edge failed");
            check(echo(lateFoe)!=null,"The outer tip did not trigger the diamond");
            check(echo(edge)!=null,"The corner of a hitbox touching the diagonal was missed");
            check(echo(ally)==null && echo(breaker)!=null && echo(second)!=null,"Friend or multiple marks");
            check(echo(boss)!=null,"Boss not marked");
            var image=echo(breaker);
            breaker.setPosition(24.5,150,8.5);
            second.attack(image);
            check(!image.isRemoved(),"Another player broke a link");
            breaker.attack(image);
            check(image.isRemoved() && echo(second)!=null,"Victim could not break only their own link");
            second.setPosition(25.5,150,9.5);
            world.setBlockState(new BlockPos(25,150,6), Blocks.STONE.getDefaultState());
            boss.setPosition(-13.5,150,9.5);
            float hp=boss.getHealth();
            WandLoadouts.cast(bossCaster,2);
            check(boss.getZ()==9.5 && boss.getHealth()<hp,"Boss moved or took no damage "+hp+" / "+boss.getHealth());
            WandLoadouts.cast(guard,2);
            check(second.getZ()==9.5 && second.getHealth()==97 && breaker.getHealth()==100,"Wall/escape "+second.getEntityPos());
            mage.setPitch(0);
            var copy=new SingularityBoltEntity(world,mage);
            copy.setEcho();copy.setAstralPair();
            world.spawnEntity(copy);
        }
        if(t==98) {
            check(foe.getHealth()<100 && echo(foe).cracks()==0,"Double counted");
            WandLoadouts.cast(mage,0);
        }
        if(t==119) {
            check(echo(foe).cracks()==1,"Bolt missing");
            WandLoadouts.cast(mage,0);
        }
        if(t==128) {
            check(foe.getHealth()<82 && echo(foe).cracks()==1,"Repeated basic did not hit twice for one fracture: "+foe.getHealth());
            mage.setPitch(17);
            WandLoadouts.cast(mage,3);
        }
        if(t==140) {
            check(!Starlings.hidden(timeout) && close.getHealth()==96,"Natural exit did not burst");
            WandLoadouts.cast(mage,3);
        }
        if(t==151) {
            check(echo(foe).cracks()==2,"Well did not fracture");
            mage.setPosition(.5,150,4.5);
            WandLoadouts.cast(mage,1);
        }
        if(t==160) WandLoadouts.cast(mage,1);
        if(t==163) {
            check(echo(foe).cracks()==3,"Shell missing");
            foe.setPosition(.5,150,10.5);
        }
        if(t==168) {
            float hp=foe.getHealth();
            WandLoadouts.cast(mage,2);
            check(echo(foe)==null && Math.abs(foe.getZ()-6.5)<.01 && hp-foe.getHealth()==10,
                    "Rewind "+foe.getEntityPos()+" damage "+(hp-foe.getHealth()));
            check(WandCooldowns.spellRemaining(WandCooldowns.state(mage),DejaVu.ID,world.getTime(),320,false)==192,
                    "Recast changed cooldown");
        }
        if(t==190) {
            check(echo(lateFoe)==null && lateFoe.getHealth()==100,"Unspent mark fired");
            check(world.getEntitiesByClass(TimeEchoEntity.class,new Box(-30,142,-8,48,157,38),e->true).isEmpty(),"Stale echoes");
            Files.writeString(Path.of("SPACE_TRICKS_PASSED.txt"),"Crystal flight, recast, wall drop, fluid rejection, cancellation, full arming, four stars, real break, timeout, diamond tip, edge contact, diagonal dodge, ally, multi-mark, escape, "
                    +"blocked rewind, Guardian damage without movement, ignored echoes and repeat hits, real bolt/well/shell combo, "
                    +"10 damage snap, original cooldown and harmless expiry passed.");
            server.stop(false);
        }
    }
}
