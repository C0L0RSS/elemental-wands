package com.anton.elementalwands.church;

import com.anton.elementalwands.arena.*;
import com.anton.elementalwands.crypt.HollowCryptManager;
import com.anton.elementalwands.crypt.MausoleumModel;
import com.anton.elementalwands.crypt.MausoleumVeilBlock;
import com.anton.elementalwands.entity.FracturedGuardianEntity;
import com.anton.elementalwands.registry.*;
import java.nio.file.*;
import java.util.UUID;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.*;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.block.*;
import net.minecraft.block.entity.ChestBlockEntity;
import net.minecraft.item.*;
import net.minecraft.util.math.*;
import net.minecraft.world.Heightmap;

/** Isolated server integration: real portal collision and durable site lifecycle. */
public final class GuardianChurchSmokeMod implements ModInitializer {
    private int ticks,stage,refusedAt;
    private ServerPlayerEntity player;
    private GuardianChurchManager.Site site;
    private FracturedGuardianEntity guardian;
    private String last="";
    @Override public void onInitialize() {
        ServerTickEvents.END_SERVER_TICK.register(server -> {try {tick(server);}catch(Throwable e){e.printStackTrace();try{Files.writeString(Path.of("CHURCH_FAILED.txt"),e.toString());}catch(Exception ignored){}server.stop(false);}});
    }
    private static void check(boolean ok,String message) {if(!ok)throw new AssertionError(message);}
    private void checkCourtyard(net.minecraft.server.world.ServerWorld world) {
        check(world.isAir(site.socket()) && world.isAir(site.socket().down()) && world.isAir(site.offering()),
                "The pedestal or offering chest returned in "+site.phase);
        check(world.getBlockState(site.at(0,3,-4)).isOf(Blocks.STONE_BRICKS),"Wrong statue chest in "+site.phase);
    }
    /** The nave's Guardian has woken and is fighting this church's party; its intro is skipped (the nave fixture plays it). */
    private boolean fighting(MinecraftServer server) {
        var nave=server.getWorld(ShatteredNave.WORLD);
        if(player==null || !GuardianArenaManager.inRealm(player)) return false;
        guardian=nave.getEntitiesByClass(FracturedGuardianEntity.class,player.getBoundingBox().expand(80),e -> e.isAlive()).stream().findFirst().orElse(null);
        if(guardian!=null && guardian.inIntro()) com.anton.elementalwands.entity.GuardianIntro.skip(player);
        return guardian!=null && GuardianArenaManager.isFighting(guardian);
    }
    private static ServerPlayerEntity player(MinecraftServer server,int y) throws Exception {
        var method=GuardianNaveSmokeMod.class.getDeclaredMethod("player",MinecraftServer.class,UUID.class,String.class,double.class,double.class,double.class);method.setAccessible(true);
        return (ServerPlayerEntity)method.invoke(null,server,UUID.randomUUID(),"ChurchTester",.5,(double)y,.5);
    }
    private void tick(MinecraftServer server) throws Exception {
        ticks++;check(ticks<2200,"Church test timed out at "+stage+" / "+last);
        var world=server.getOverworld();
        String status=GuardianArenaManager.status();if(!status.split(" — ")[0].equals(last)){last=status.split(" — ")[0];System.out.println("CHURCH SMOKE: "+last+" stage "+stage);}
        if (Boolean.getBoolean("ew.church.recovery") || "recovery".equals(System.getProperty("ew.fixture.phase"))) {
            if(ticks==100) {
                site=GuardianChurchManager.sites().getFirst();
                check(site.phase==GuardianChurchManager.Phase.RESTORED,"Victory was lost on restart");
                check(site.rewardPlayers!=null&&!site.rewardPlayers.isEmpty(),"Reward eligibility lost on restart");
                for(int x=-5;x<=5;x++)for(int z=-3;z<=8;z++)world.getChunk(x,z);
                var chest=(ChestBlockEntity)world.getBlockEntity(site.at(-5,-1,35));
                check(chest.isEmpty(),"Restart refilled a previously emptied reward chest");
                check(!GuardianChurchManager.busy(),"Restart left the church active");
                checkCourtyard(world);
                var blocked=Vec3d.ofBottomCenter(site.at(6,-1,9));
                var safeReturn=GuardianChurchManager.naveReturn(world,blocked);
                check(safeReturn!=null && !safeReturn.equals(blocked),"Restart lost indexed church return protection");
                Files.writeString(Path.of("CHURCH_RECOVERY_PASSED.txt"),"Completed church and collected loot survived restart without regeneration.\n");server.stop(false);
            }
            return;
        }
        if(ticks==30){
            GuardianChurchLootChecks.run(world);
            for(int x=-6;x<=6;x++)for(int z=-6;z<=9;z++){world.getChunk(x,z);world.setChunkForced(x,z,true);}
            GuardianChurchTerrainChecks.run(world);
            int ground=world.getTopY(Heightmap.Type.MOTION_BLOCKING,0,0);player=player(server,ground);
            String placed=GuardianChurchManager.place(player.getCommandSource());System.out.println("CHURCH PLACE: "+placed);check(placed.startsWith("Building"),placed);
            site=GuardianChurchManager.sites().getFirst();stage=1;
            var template=world.getStructureTemplateManager().getTemplate(net.minecraft.util.Identifier.of("elementalwands","guardian_church"));
            check(template.isPresent(),"Worldgen template missing");check(template.get().getSize().equals(new net.minecraft.util.math.Vec3i(33,36,53)),"Worldgen template dimensions differ from preview");
            check(world.getRegistryManager().getOrThrow(net.minecraft.registry.RegistryKeys.STRUCTURE).containsId(net.minecraft.util.Identifier.of("elementalwands","guardian_church")),"Church worldgen structure failed to register");
        }
        if(stage==1 && site.phase==GuardianChurchManager.Phase.RUINED){
            GuardianChurchUpgradeChecks.run(world);
            check(GuardianChurchManager.locate(player.getCommandSource()).contains("X 0"),"Locator cannot find the test church");
            checkCourtyard(world);
            check(world.getBlockEntity(site.portal()) instanceof GuardianSocketEntity,"Portal discovery marker missing");
            check(site.guardian==null || world.getEntity(UUID.fromString(site.guardian))==null,"Living keeper is present before the ritual");
            check(world.getBlockState(site.at(0,5,-4)).isOf(Blocks.CHISELED_DEEPSLATE),"Block-built effigy is missing its recessed face");
            check(((ChestBlockEntity)world.getBlockEntity(site.at(-5,-1,35))).isEmpty(),"Reward loot available before victory");
            check(!world.breakBlock(site.at(7,0,25),true),"Ward allowed block breaking");
            check(com.anton.elementalwands.util.TemporaryBlockManager.placeTrackedTemporaryBlocks(world,java.util.List.of(site.anchor()),Blocks.COBBLESTONE.getDefaultState(),40,b -> true).isEmpty(),"Blocked spell placement was incorrectly counted as placed");
            var hitStatue=new net.minecraft.util.hit.BlockHitResult(Vec3d.ofCenter(site.at(0,3,-4)),Direction.NORTH,site.at(0,3,-4),false);
            net.fabricmc.fabric.api.event.player.UseBlockCallback.EVENT.invoker().interact(player,world,net.minecraft.util.Hand.MAIN_HAND,hitStatue);
            check(!GuardianArenaManager.hosts(site.key()),"Clicking the statue started the fight");
            // An explosion must leave even fragile blocks inside the ward intact.
            var glass = site.at(0,4,-3);
            var mutation=GuardianChurchManager.class.getDeclaredField("mutation");mutation.setAccessible(true);mutation.setBoolean(null,true);
            try {
                world.setBlockState(glass, Blocks.GLASS.getDefaultState());
            } finally {mutation.setBoolean(null,false);}
            check(GuardianChurchManager.protectedBlock(world, glass), "Glass outside church ward");
            world.createExplosion(null, glass.getX()+.5, glass.getY()+.5, glass.getZ()+.5, 2f,
                    net.minecraft.world.World.ExplosionSourceType.TNT);
            check(world.getBlockState(glass).isOf(Blocks.GLASS), "Explosion broke warded glass");
            // Simulate trees growing through a protected ruin after worldgen.
            mutation.setBoolean(null,true);
            try {
                world.setBlockState(site.at(0,4,-3),Blocks.OAK_LOG.getDefaultState());
                world.setBlockState(site.at(-2,4,-8),Blocks.OAK_LEAVES.getDefaultState());
                world.setBlockState(site.at(5,-1,-4),Blocks.BIRCH_LOG.getDefaultState());
            } finally {mutation.setBoolean(null,false);}
            check(world.breakBlock(site.at(5,-1,-4),false),"Ruin protection still prevents breaking trees");
            server.setDifficulty(net.minecraft.world.Difficulty.PEACEFUL,true);
            crossPortal();
            check(!GuardianArenaManager.hosts(site.key()) && site.phase==GuardianChurchManager.Phase.RUINED,"Peaceful crossing was admitted");
            check(world.getBlockState(site.at(0,4,-3)).isOf(Blocks.OAK_LOG)
                    && world.getBlockState(site.at(-2,4,-8)).isOf(Blocks.OAK_LEAVES),"Rejected crossing cleared the ruin's growth");
            player.setPosition(Vec3d.ofBottomCenter(site.portal().north(5)));
            server.setDifficulty(net.minecraft.world.Difficulty.NORMAL,true);
            refusedAt=ticks;stage=10;
        }
        if(stage==10 && ticks-refusedAt>=45) {
            crossPortal();
            check(world.getBlockState(site.at(-2,4,-8)).isOf(Blocks.OAK_LEAVES),"The crossing cleared the ruin's growth");
            check(GuardianArenaManager.hosts(site.key()),"The ritual did not open a nave fight for this church");
            checkOverlappingEntrances(server);
            check(site.guardian==null || world.getEntity(UUID.fromString(site.guardian))==null,"A keeper was raised at the church");
            stage=2;
        }
        // Leaving the nave mid-fight is a wipe for a solo party: the doorway reopens.
        if(stage==2 && fighting(server)){
            checkCourtyard(world);
            GuardianArenaManager.leave(player);stage=3;
        }
        if(stage==3 && !GuardianArenaManager.hosts(site.key())){
            check(site.phase==GuardianChurchManager.Phase.RUINED,"Aborted fight granted restoration");
            checkCourtyard(world);
            check(player.getEntityPos().distanceTo(Vec3d.ofBottomCenter(site.portal().north(5))) < 1,"Wipe returned the player inside the portal");
            crossPortal();
            check(GuardianArenaManager.hosts(site.key()),"Crossing did not start the retry");
            check(player.getEntityWorld()==world && !GuardianArenaManager.canCast(player),
                    "A ready hall must seal the party without changing worlds inside the portal collision");
            stage=11;
            return;
        }
        if(stage==11) {
            check(GuardianArenaManager.inRealm(player),"A completed hall did not admit its party at tick end");
            check(player.getLandingPos().isWithinDistance(player.getBlockPos(),2),
                    "The player still checks the church floor after changing dimensions");
            stage=4;
        }
        if(player!=null)player.setHealth(player.getMaxHealth());
        if(stage==4 && fighting(server)){guardian.kill(guardian.getEntityWorld() instanceof net.minecraft.server.world.ServerWorld nave?nave:world);check(site.phase==GuardianChurchManager.Phase.RESTORING,"Real boss death did not commit victory");stage=5;}
        if(stage==5 && !GuardianArenaManager.hosts(site.key())){
            check(player.getEntityWorld()==world && player.getEntityPos().distanceTo(Vec3d.ofCenter(site.at(0,3,-4)))<20,"The victor was not returned to the church");
            check(site.phase==GuardianChurchManager.Phase.RESTORED,"Church was not restored before return");
            check(!world.getBlockState(site.at(6,-1,9)).isAir()
                            && com.anton.elementalwands.party.PartyLine.canStand(world,player.getEntityPos()),
                    "The returning victor was buried in the restored church");
            checkCourtyard(world);
            for (int x:new int[]{-5,5}) {
                var reward=(ChestBlockEntity)world.getBlockEntity(site.at(x,-1,35));
                var expected=GuardianChurchLoot.roll(world,site.anchor(),x);
                for (int slot=0;slot<27;slot++) check(ItemStack.areEqual(reward.getStack(slot),expected.get(slot)),"Victory chest differs from its site-specific roll");
            }
            check(site.rewardPlayers.contains(player.getUuidAsString()),"Victory did not retain admitted player's book entitlement");
            var cell=site.at(-5,-1,35);
            world.breakBlock(cell,false);
            var hit=new net.minecraft.util.hit.BlockHitResult(Vec3d.ofCenter(cell.down()),Direction.UP,cell.down(),false);
            long beforeBooks=java.util.stream.IntStream.range(0,player.getInventory().size()).filter(i->player.getInventory().getStack(i).isOf(ModItems.SECONDARY_SPELL_BOOK)).count();
            net.fabricmc.fabric.api.event.player.UseBlockCallback.EVENT.invoker().interact(player,world,net.minecraft.util.Hand.MAIN_HAND,hit);
            net.fabricmc.fabric.api.event.player.UseBlockCallback.EVENT.invoker().interact(player,world,net.minecraft.util.Hand.MAIN_HAND,hit);
            long afterBooks=java.util.stream.IntStream.range(0,player.getInventory().size()).filter(i->player.getInventory().getStack(i).isOf(ModItems.SECONDARY_SPELL_BOOK)).count();
            check(afterBooks==beforeBooks+1,"Reward chest did not grant exactly one personal book");
            check(world.getBlockEntity(cell) instanceof ChestBlockEntity recovered && recovered.isEmpty(),
                    "Claiming a missing chest did not restore it empty");
            check(world.getBlockState(site.portal()).isAir() && world.getBlockEntity(site.portal())==null,"Restored church still contains an active portal");
            crossPortal();
            check(!GuardianArenaManager.hosts(site.key()) && site.phase==GuardianChurchManager.Phase.RESTORED,"Completed church can be farmed");
            var roof=site.at(7,20,25);check(world.getBlockState(roof).isOf(Blocks.WARPED_PLANKS),"Collapsed roof was not rebuilt");
            check(!GuardianChurchManager.protectedBlock(world,site.at(7,0,25)),"Completed church is still warded");
            Files.writeString(Path.of("CHURCH_PASSED.txt"),"Placement, worldgen resources, clear courtyard, explosion ward, Peaceful refusal, empty-handed portal admission, independent overlapping church and crypt parties, wipe/retry, real boss death, restoration during the victory wait, loot, and one-time completion passed.\n");System.out.println("CHURCH SMOKE PASSED");server.stop(false);
        }
    }
    /** A nearby mausoleum opens for its own entrant while the first player's nave is still being built. */
    private void checkOverlappingEntrances(MinecraftServer server) {
        var world=server.getOverworld();
        check(player.getEntityWorld()==world,"Expected to catch the party before its nave opened");
        player.setPosition(Vec3d.ofBottomCenter(site.at(2,-1,11)));
        UUID id=UUID.randomUUID();
        GuardianNaveSmokeMod.joinInAdventure(player,id,"CryptVisitor");
        var visitor=server.getPlayerManager().getPlayer(id);
        BlockPos veil=site.at(17,-1,11);
        world.setBlockState(veil,ModBlocks.MAUSOLEUM_VEIL.getDefaultState()
                .with(MausoleumVeilBlock.PIECE,MausoleumModel.VEIL_COLS/2)
                .with(MausoleumVeilBlock.FACING,Direction.NORTH));
        Vec3d from=Vec3d.ofBottomCenter(veil.north());
        visitor.setPosition(from);
        visitor.move(net.minecraft.entity.MovementType.SELF,new Vec3d(0,0,1.2));
        visitor.tickBlockCollision(from,visitor.getEntityPos());
        check(HollowCryptManager.enrolled(visitor),"Independent portal did not take its own player");
        check(!HollowCryptManager.enrolled(player),"A second portal took a player already waiting for the Guardian");
    }
    private void crossPortal() {
        Vec3d from=Vec3d.ofBottomCenter(site.portal().north());
        player.setPosition(from);
        player.move(net.minecraft.entity.MovementType.SELF,new Vec3d(0,0,1.2));
        player.setOnGround(true);
        player.tickBlockCollision(from,player.getEntityPos());
    }
}
