package com.anton.elementalwands.arena;

import com.anton.elementalwands.data.EWAttachments;
import com.anton.elementalwands.data.WandSpells;
import com.anton.elementalwands.data.WizardAffinity;
import com.anton.elementalwands.entity.StarlingEntity;
import com.anton.elementalwands.entity.StoneAspectEntity;
import com.anton.elementalwands.item.StoneAbilityHandler;
import com.anton.elementalwands.registry.ModItems;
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
import net.minecraft.util.PlayerInput;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;

/** Real slot dispatch, reflected damage, ground vulnerability and guided star contacts. */
public final class StoneSpaceTricksSmoke implements ModInitializer {
    private int tick, count;
    private ServerPlayerEntity banker, behind, burrower, diver, foe, mage, marked, screened, hidden;
    private static final List<String> STONE = List.of("stone_wall","skipping_stone","earthdive","faultline","gathered_mass");
    private static final List<String> SPACE = List.of("singularity_bolt","starlings","astral_double","gravity_well","blink_rift");

    @Override public void onInitialize() {
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            try { run(server,++tick); }
            catch (Throwable e) {
                e.printStackTrace();
                try { Files.writeString(Path.of("STONE_SPACE_FAILED.txt"), "Tick " + tick + " " + e); }
                catch (Exception ignored) {}
                server.stop(false);
            }
        });
    }

    private ServerPlayerEntity actor(MinecraftServer server, double x, double z, String element) throws Exception {
        var p = GuardianNaveSmokeMod.player(server, UUID.randomUUID(), "Skipper" + ++count, x + .5,160,z + .5);
        p.setLoaded(true);
        p.onTeleportationDone();
        p.setNoGravity(true);
        p.setOnGround(true);
        p.setYaw(0);
        p.setHeadYaw(0);
        p.setBodyYaw(0);
        p.setPitch(0);
        p.getHungerManager().setFoodLevel(10);
        p.getAttributeInstance(EntityAttributes.MAX_HEALTH).setBaseValue(100);
        p.setHealth(100);
        if (element != null) {
            p.setAttached(EWAttachments.AFFINITY, element);
            p.setStackInHand(Hand.MAIN_HAND,new ItemStack(ModItems.FRACTURED_WAND));
            WandProgression.grant(p,3);
            p.setAttached(EWAttachments.WAND_LOADOUTS,Map.of(element,element.equals("STONE") ? STONE : SPACE));
        }
        return p;
    }

    private List<StarlingEntity> stars(ServerPlayerEntity owner) {
        return owner.getEntityWorld().getEntitiesByClass(StarlingEntity.class,owner.getBoundingBox().expand(24),
                s -> owner.getUuid().equals(s.ownerId()) && !s.isRemoved());
    }

    private void run(MinecraftServer server, int t) throws Exception {
        ServerWorld w = server.getOverworld();
        if (t == 20) {
            for(int x=-2;x<=2;x++) for(int z=-1;z<=1;z++) {
                w.getChunk(x,z);
                w.setChunkForced(x,z,true);
            }
            for (var at : BlockPos.iterate(-24,159,-9,34,159,20)) w.setBlockState(at,Blocks.STONE.getDefaultState());
        }
        if (t == 34) {
            banker=actor(server,0,0,"STONE");
            behind=actor(server,0,-3,null);
            burrower=actor(server,-19,0,"STONE");
            diver=actor(server,-9,0,"STONE");
            foe=actor(server,-9,1.7,null);
            mage=actor(server,12,0,"SPACE");
            marked=actor(server,12,8,null);
            screened=actor(server,26,0,"SPACE");
            hidden=actor(server,26,8,null);
        }
        if (t == 40) {
            WandLoadouts.cast(banker,0);
            for (var p : List.of(diver,burrower)) {
                p.setOnGround(true);
                WandLoadouts.cast(p,2);
                require(StoneTricks.burrowed(p) && !p.canHit() && !p.canBeHitByProjectile(),"Mound still targetable");
            }
            require(!diver.damage(w,w.getDamageSources().playerAttack(foe),6),"Melee hit mound");
            require(diver.damage(w,TrickCombat.source(banker,"faultline"),4),"Faultline missed mound");
            for (var p : List.of(mage,screened)) {
                WandLoadouts.cast(p,1,false);
                require(stars(p).isEmpty(),"Repeated press created a flock");
                WandLoadouts.cast(p,1);
                require(stars(p).size()==4,"Expected four stars");
            }
        }
        if (t == 48) {
            require(StoneAbilityHandler.ownsWall(w,banker.getUuid(),new BlockPos(0,161,2)),"Missing bank wall");
            // The simulated player has no look packets. The projectile uses head yaw, not just body rotation.
            require(banker.getRotationVec(1).z > .99999, "Banker is not looking straight at the wall");
            WandLoadouts.cast(banker,1);
            WandLoadouts.cast(diver,1);
            require(WandCooldowns.spellRemaining(WandCooldowns.state(diver),"skipping_stone",w.getTime(),0,false)==0,
                    "Could cast while burrowed");
            diver.setPlayerInput(new PlayerInput(false,false,false,false,true,false,false));
            burrower.setPosition(-17.5,160,.5);
        }
        if (t == 51) {
            require(!StoneTricks.burrowed(diver) && diver.canBeHitByProjectile() && foe.getHealth()==96,"Jump burst " + foe.getHealth());
            require(remaining(diver,"earthdive")>=316, "Recovery did not start on surfacing");
        }
        if (t == 60) {
            require(behind.getHealth()==91,"Own wall bank should deal 9, remaining " + behind.getHealth());
            require(StoneTricks.burrowed(burrower),"Dive ended during supported movement");
            var stars = stars(mage);
            require(stars.size()==4 && Starlings.hidden(mage) && !mage.canHit(), "Missing disguise");
            require(!stars.getFirst().damage(w,w.getDamageSources().playerAttack(mage),2),"Caster broke own star");
            // Find the true shell through its position, just as an attack intersecting the wearer would.
            var real = stars.stream().min(Comparator.comparingDouble(e -> e.getEntityPos().subtract(mage.getEntityPos()).horizontalLengthSquared())).orElseThrow();
            var fake = stars.stream().filter(s -> s!=real).findFirst().orElseThrow();
            require(fake.damage(w,w.getDamageSources().playerAttack(marked),1) && Starlings.hidden(mage)
                    && stars(mage).size()==3,"Decoy did not break independently");
            mage.setPosition(12.5,160,6.5);
            screened.setPosition(26.5,160,6.5);
            for (var at : BlockPos.iterate(24,160,7,28,162,7)) w.setBlockState(at,Blocks.STONE.getDefaultState());
        }
        if (t==63) {
            // External teleports cancel the disguise without releasing a burst.
            require(!Starlings.hidden(mage) && !Starlings.hidden(screened) && marked.getHealth()==100,"Lost shell burst");
            for (var p : List.of(mage,screened)) {
                p.removeAttached(EWAttachments.WAND_COOLDOWNS);
                WandLoadouts.cast(p,1);
            }
        }
        if (t==79) {
            WandLoadouts.cast(mage,1);
            WandLoadouts.cast(screened,1);
            require(marked.getHealth()==96 && hidden.getHealth()==100,"Exit burst or cover failed");
            require(remaining(mage,"starlings")==264,"Exit changed recovery "+remaining(mage,"starlings"));
            require(stars(mage).isEmpty() && stars(screened).isEmpty(),"Shell bodies stayed");
        }
        if (t==98) {
            // Only test a blocked direct bolt here. Its normal three-block impact splash reaches past a thin wall.
            hidden.setPosition(26.5,160,12.5);
            WandLoadouts.cast(mage,0);
            WandLoadouts.cast(screened,0);
        }
        if (t==125) {
            require(marked.getHealth()==89 && hidden.getHealth()==100,"Direct or covered bolt "+marked.getHealth()+" / "+hidden.getHealth());
            require(WandProgression.flux(mage)>=11 && WandProgression.get(mage,WizardAffinity.SPACE).xp()>=11,"Missing Space rewards");
        }
        if (t==142) {
            require(!StoneTricks.burrowed(burrower) && remaining(burrower,"earthdive")>=317,"Five-second surface failed");
            require(w.getEntitiesByClass(StoneAspectEntity.class,new Box(-24,156,-9,34,166,20),e->!e.isRemoved()).isEmpty(),"Stale stone visuals");
            require(w.getBlockState(new BlockPos(-18,159,0)).isOf(Blocks.STONE),"Burrow edited the ground");
            for (var spell : WandSpells.ALL) require(WandSpells.find(spell.id())==spell,"Duplicate spell ID");
            Files.writeString(Path.of("STONE_SPACE_PASSED.txt"), "Stone wall skip, mound movement, jump, ground vulnerability, casting lock, "
                    + "timeout, cleanup, 4 shells, owner and enemy attacks, exit burst, cover, direct bolt, damage, XP, Flux and cooldowns passed.");
            server.stop(false);
        }
    }

    private static long remaining(ServerPlayerEntity p, String id) {
        return WandCooldowns.spellRemaining(WandCooldowns.state(p),id,p.getEntityWorld().getTime(),0,false);
    }
    private static void require(boolean ok, String why) { if (!ok) throw new AssertionError(why); }
}
