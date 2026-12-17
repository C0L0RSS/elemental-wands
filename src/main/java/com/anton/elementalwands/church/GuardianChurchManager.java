package com.anton.elementalwands.church;

import com.anton.elementalwands.arena.GuardianArenaManager;
import com.anton.elementalwands.entity.FracturedGuardianEntity;
import com.anton.elementalwands.party.PartyLine;
import com.anton.elementalwands.util.SpellBooks;
import com.anton.elementalwands.registry.*;
import com.anton.elementalwands.registry.ModSounds;
import com.google.gson.*;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.io.*;
import java.nio.file.*;
import java.nio.channels.FileChannel;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.*;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.fabricmc.fabric.api.event.lifecycle.v1.*;
import net.fabricmc.fabric.api.event.player.*;
import net.minecraft.block.*;
import net.minecraft.block.entity.*;
import net.minecraft.item.*;
import net.minecraft.registry.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.state.property.Properties;
import net.minecraft.text.*;
import net.minecraft.util.*;
import net.minecraft.util.math.*;
import net.minecraft.world.*;
import net.minecraft.sound.*;
import net.minecraft.particle.ParticleTypes;
import org.slf4j.*;

/** Durable site state; all world mutations run in bounded batches on the server thread. */
public final class GuardianChurchManager {
    public static final BlockEntityType<GuardianSocketEntity> SOCKET_ENTITY=Registry.register(Registries.BLOCK_ENTITY_TYPE,
            Identifier.of("elementalwands","guardian_socket"),FabricBlockEntityTypeBuilder.create(GuardianSocketEntity::new,ModBlocks.GUARDIAN_SOCKET).build());
    private static final Logger LOG=LoggerFactory.getLogger("elementalwands-church");
    private static final Gson JSON=new GsonBuilder().setPrettyPrinting().create();
    public enum Phase { BUILDING, RUINED, ACTIVE, RESTORING, RESTORED }
    public static final class Site {
        public int x,y,z;
        public BlockRotation rotation=BlockRotation.NONE;
        public Phase phase=Phase.BUILDING;
        public transient boolean statuePrepared;
        public transient int offeringTicks;
        public String token=UUID.randomUUID().toString(),guardian;
        transient boolean doorwayChecked;
        public BlockPos portal() { return ChurchLayout.at(anchor(), rotation, ChurchLayout.PORTAL); }
        public List<String> rewardPlayers=new ArrayList<>();
        public int layoutVersion;
        public JsonArray statueMoveInventory; // Durable original inventory until the moved blocks are saved.
        public BlockPos socket() { return at(0,0,layoutVersion>=2?-6:0); }
        public BlockPos offering() { return at(-5,-1,layoutVersion>=2?-6:0); }
        public boolean terrainBlended;
        public List<GuardianChurchTerrain.Column> terrainPlan;
        transient int terrainCursor;
        public List<Long> forced=new ArrayList<>();
        transient int cursor;
        private transient BlockBox bounds;
        public BlockPos anchor() { return new BlockPos(x,y,z); }
        /** Stable identity for the nave fight this church's ritual starts. */
        public String key() { return x+"|"+y+"|"+z; }
        public BlockPos at(int x,int y,int z) { return ChurchLayout.at(anchor(),rotation,new BlockPos(x,y,z)); }
    }
    private static final class State { int version=1; List<Site> sites=new ArrayList<>(); }
    private static final Long2ObjectOpenHashMap<List<Site>> SITES_BY_CHUNK=new Long2ObjectOpenHashMap<>();
    private static State state;
    private static Path journal;
    private static boolean mutation;
    private static String error;
    private GuardianChurchManager() {}
    public static boolean isMutating() { return mutation; }
    public static boolean busy() { return state!=null && state.sites.stream().anyMatch(s -> s.phase==Phase.ACTIVE || s.phase==Phase.BUILDING || s.phase==Phase.RESTORING); }
    public static List<Site> sites() { return state==null?List.of():List.copyOf(state.sites); }
    public static BlockRotation inverse(BlockRotation r) { return r==BlockRotation.CLOCKWISE_90?BlockRotation.COUNTERCLOCKWISE_90:r==BlockRotation.COUNTERCLOCKWISE_90?BlockRotation.CLOCKWISE_90:r; }
    public static void init() {
        GuardianChurchLocator.init();
        ServerLifecycleEvents.SERVER_STARTED.register(GuardianChurchManager::load);
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            SITES_BY_CHUNK.clear();state=null;journal=null;error=null;mutation=false;
        });
        ServerTickEvents.END_SERVER_TICK.register(GuardianChurchManager::tick);
        PlayerBlockBreakEvents.BEFORE.register((world,player,pos,block,be) -> !protectedBlock(world,pos));
        UseBlockCallback.EVENT.register((player,world,hand,hit) -> {
            if (!(world instanceof ServerWorld sw) || !(player instanceof ServerPlayerEntity p)) return ActionResult.PASS;
            var socketPos=ritualSocket(world,hit.getBlockPos());
            if (socketPos!=null) {
                discover(sw,socketPos,world.getBlockState(socketPos));
                if (hand==Hand.MAIN_HAND) {
                    Site church=siteAt(world,socketPos);
                    p.sendMessage(Text.literal(church!=null && church.phase==Phase.RESTORED
                            ? "The keeper rests. This church has already been restored."
                            : "Walk through the broken arch in the church doorway to challenge the Guardian."),true);
                }
                return ActionResult.SUCCESS;
            }
            Site s=siteAt(world,hit.getBlockPos());
            if(s!=null && s.phase==Phase.RESTORED && hand==Hand.MAIN_HAND && s.rewardPlayers!=null
                    && s.rewardPlayers.contains(p.getUuidAsString())) {
                for (int x:new int[]{-5,5}) {
                    BlockPos cell=s.at(x,-1,35);
                    if (SpellBooks.targetsChest(hit,cell) && SpellBooks.recoverChest(sw,hit,cell,
                            ChurchLayout.state(true,new BlockPos(x,-1,35),s.rotation,s.layoutVersion),() -> SpellBooks.claim(p,s.token)))
                        return ActionResult.SUCCESS;
                }
            }
            if (s!=null && hit.getBlockPos().equals(s.offering()) && world.getBlockEntity(hit.getBlockPos()) instanceof ChestBlockEntity chest) {
                com.anton.elementalwands.util.WandGuide.removeLegacyBooks(chest);
                if (hand==Hand.MAIN_HAND && s.phase==Phase.RUINED) p.sendMessage(Text.literal("The way to the Guardian lies through the broken arch in the church doorway."), false);
            }
            if (s!=null && s.phase!=Phase.RESTORED && (s.phase!=Phase.RUINED || !hit.getBlockPos().equals(s.offering()))) {
                p.sendMessage(Text.literal("The church is held in a broken moment. Walk through the fractured doorway to reach its keeper."),true);
                return ActionResult.FAIL;
            }
            return ActionResult.PASS;
        });
    }
    private static void load(MinecraftServer server) {
        SITES_BY_CHUNK.clear();state=new State();error=null;
        journal=server.getSavePath(WorldSavePath.ROOT).resolve("elementalwands/guardian-churches.json");
        try {
            State loaded=Files.exists(journal)?JSON.fromJson(Files.readString(journal),State.class):new State();
            if (loaded==null || loaded.version!=1 || loaded.sites==null) throw new IOException("Invalid church journal");
            state=loaded;
            for (Site s:state.sites) {
                if (s.phase==null || s.rotation==null || s.token==null || s.forced==null) throw new IOException("Invalid church site");
                index(s);
            }
            for (Site s:state.sites) {
                // A restart aborts combat, while an already committed victory finishes restoration.
                if (s.phase==Phase.ACTIVE) s.phase=Phase.RUINED;
                if (s.phase==Phase.BUILDING || s.phase==Phase.RESTORING) force(server.getOverworld(),s);
            }
            save();
        } catch (Exception e) { error=e.getMessage();LOG.error("Church journal unavailable; interactions disabled",e); }
    }
    private static boolean save() {
        if (error!=null || state==null || journal==null) return false;
        try {
            Files.createDirectories(journal.getParent());Path temp=journal.resolveSibling(journal.getFileName()+".tmp");
            try (var channel=FileChannel.open(temp,StandardOpenOption.CREATE,StandardOpenOption.TRUNCATE_EXISTING,StandardOpenOption.WRITE)) {
                var bytes=ByteBuffer.wrap(JSON.toJson(state).getBytes(StandardCharsets.UTF_8));while(bytes.hasRemaining()) channel.write(bytes);channel.force(true);
            }
            Files.move(temp,journal,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);return true;
        } catch (IOException e) { error=e.getMessage();LOG.error("Could not save church state",e);return false; }
    }
    public static void discover(ServerWorld world,BlockPos pos,BlockState block) {
        if (error!=null || state==null || world.getRegistryKey()!=World.OVERWORLD || siteAt(world,pos)!=null) return;
        Site s=new Site();s.x=pos.getX();s.y=pos.getY();s.z=pos.getZ();s.phase=Phase.RUINED;
        s.rotation=switch(block.get(Properties.HORIZONTAL_FACING)) { case EAST -> BlockRotation.CLOCKWISE_90;case SOUTH -> BlockRotation.CLOCKWISE_180;case WEST -> BlockRotation.COUNTERCLOCKWISE_90;default -> BlockRotation.NONE; };
        if(world.getBlockEntity(pos) instanceof GuardianSocketEntity socket && socket.layoutVersion>=2) {
            s.layoutVersion=2;
            var origin=pos.add(new BlockPos(0,0,6).rotate(s.rotation));
            s.x=origin.getX();s.z=origin.getZ();
        }
        state.sites.add(s);index(s);save();
    }
    private static void index(Site site) {
        // A quarter turn keeps the footprint axis-aligned. The two rotated corners still span it.
        var first=site.at(ChurchLayout.MIN_X,ChurchLayout.MIN_Y,ChurchLayout.MIN_Z);
        var last=site.at(ChurchLayout.MAX_X,ChurchLayout.MAX_Y,ChurchLayout.MAX_Z);
        var bounds=site.bounds=BlockBox.create(first,last);
        for (int x=bounds.getMinX()>>4;x<=bounds.getMaxX()>>4;x++)
            for (int z=bounds.getMinZ()>>4;z<=bounds.getMaxZ()>>4;z++)
                SITES_BY_CHUNK.computeIfAbsent(ChunkPos.toLong(x,z),key -> new ArrayList<>()).add(site);
    }
    public static List<Site> sitesInChunk(int x, int z) {
        return SITES_BY_CHUNK.getOrDefault(ChunkPos.toLong(x,z), List.of());
    }
    public static Site siteAt(World world,BlockPos pos) {
        if (world.getRegistryKey()!=World.OVERWORLD) return null;
        var candidates=SITES_BY_CHUNK.get(ChunkPos.toLong(pos));
        if (candidates==null) return null;
        for (Site s:candidates) if (s.bounds.contains(pos)) return s;
        return null;
    }
    /** A ruined wall or patch of floor may have become solid while its visitors were in the nave. */
    public static Vec3d naveReturn(ServerWorld world,Vec3d recorded) {
        Site s=siteAt(world,BlockPos.ofFloored(recorded));
        if (s==null || s.phase!=Phase.RESTORING && s.phase!=Phase.RESTORED) return recorded;
        // During the rebuild even a currently open cell can be walled up next tick.
        if (s.phase==Phase.RESTORED && PartyLine.canStand(world,recorded)) return recorded;
        BlockPos entrance=ChurchLayout.at(s.anchor(),s.rotation,ChurchLayout.ARRIVAL);
        for (BlockPos cell:BlockPos.iterateOutwards(entrance,4,3,4)) {
            Vec3d spot=Vec3d.ofBottomCenter(cell);
            if (world.getWorldBorder().contains(cell) && PartyLine.canStand(world,spot)) return spot;
        }
        return null;
    }
    /** Both the bowl and its carved column are a forgiving, single ritual target. */
    public static BlockPos ritualSocket(World world,BlockPos pos) {
        if(world.getBlockState(pos).isOf(ModBlocks.GUARDIAN_SOCKET)) return pos;
        if(world.getBlockState(pos).isOf(ModBlocks.GUARDIAN_PEDESTAL)
                && world.getBlockState(pos.up()).isOf(ModBlocks.GUARDIAN_SOCKET)) return pos.up();
        return null;
    }
    public static boolean protectedBlock(World world,BlockPos pos) {
        if (mutation) return false;
        // Newly generated sockets are protected even before discovery and after restoration.
        BlockState block=world.getBlockState(pos);
        if (block.isOf(ModBlocks.GUARDIAN_SOCKET) || block.isOf(ModBlocks.GUARDIAN_PORTAL)) return true;
        Site s=siteAt(world,pos);
        return s!=null && s.phase!=Phase.RESTORED && !vegetation(block);
    }
    private static boolean vegetation(BlockState block) {
        return block.isIn(net.minecraft.registry.tag.BlockTags.LOGS) || block.isIn(net.minecraft.registry.tag.BlockTags.LEAVES)
                || block.isOf(Blocks.VINE) || block.isOf(Blocks.BAMBOO) || block.isOf(Blocks.BAMBOO_SAPLING)
                || block.isOf(Blocks.MANGROVE_ROOTS) || block.isOf(Blocks.BEE_NEST);
    }
    static void enterPortal(ServerPlayerEntity player, BlockPos threshold, Direction facing) {
        ServerWorld world = player.getEntityWorld();
        if (world.getRegistryKey() != World.OVERWORLD || state == null || error != null) return;
        Site site = siteAt(world, threshold);
        if (site == null) {
            // The first crossing can precede the generated socket's discovery tick.
            BlockPos socket = threshold.offset(facing, ChurchLayout.PORTAL.getZ() + 6).up();
            BlockState marker = world.getBlockState(socket);
            if (marker.isOf(ModBlocks.GUARDIAN_SOCKET)) discover(world, socket, marker);
            site = siteAt(world, threshold);
        }
        if (site == null || !site.portal().equals(threshold) || site.rotation.rotate(Direction.NORTH) != facing) return;
        if (GuardianArenaManager.isParticipant(player)) return;
        if (site.phase != Phase.RUINED) {
            if (site.phase == Phase.ACTIVE) player.sendMessage(Text.literal("Another party is facing this Guardian."), true);
            return;
        }
        if (player.isCreative()) {
            player.sendMessage(Text.literal("Enter Survival or Adventure to challenge the Guardian."), true);
            return;
        }
        site.phase = Phase.ACTIVE;
        if (!save()) {
            site.phase = Phase.RUINED;
            player.sendMessage(Text.literal("The church could not record your crossing."), true);
            return;
        }
        String result = GuardianArenaManager.ritual(player, site.key(), threshold, facing);
        if (GuardianArenaManager.hosts(site.key())) {
            site.offeringTicks = 1;
            updateOffering(world, site);
            world.playSound(null, threshold, ModSounds.WORLD_CHURCH_OFFERING_CHIME, SoundCategory.BLOCKS, .8f, 0.97f);
        } else {
            site.phase = Phase.RUINED;
            save();
        }
        player.sendMessage(Text.literal(result), true);
    }

    /**
     * The church's fight in the nave was won: commit the victory, then restore the church while the
     * party is still in the nave, so they return to it finished. Returns a line for the victors.
     */
    public static String naveVictory(MinecraftServer server,String site,List<String> players) {
        if (state==null || error!=null) return "";
        for (Site s:state.sites) if (site.equals(s.key()) && s.phase==Phase.ACTIVE) {
            s.rewardPlayers=new ArrayList<>(players);
            s.phase=Phase.RESTORING; s.cursor=0;
            // Commit victory before either restoration or reward inventories are changed.
            if (!save()) { s.phase=Phase.ACTIVE; return ""; }
            com.anton.elementalwands.world.BossTrail.victory(server, players, com.anton.elementalwands.world.TrailSite.CHURCH, s.at(0, 1, 0));
            force(server.getOverworld(),s);
            return " The church is being restored; your reward waits in its sanctuary chests.";
        }
        return "";
    }
    /** The church's fight in the nave ended without a victory: reopen its doorway. */
    public static void naveFinished(String site) {
        if (state==null || error!=null) return;
        for (Site s:state.sites) if (site.equals(s.key()) && s.phase==Phase.ACTIVE) {
            s.phase=Phase.RUINED;save();
        }
    }
    private static boolean loaded(ServerWorld world,Site s) {
        BlockPos a=s.at(-16,0,-10),b=s.at(16,0,42);
        for (int x=Math.min(a.getX(),b.getX())>>4;x<=Math.max(a.getX(),b.getX())>>4;x++)
            for (int z=Math.min(a.getZ(),b.getZ())>>4;z<=Math.max(a.getZ(),b.getZ())>>4;z++)
                if (world.getChunkManager().getWorldChunk(x,z)==null) return false;
        return true;
    }
    private static void force(ServerWorld world,Site s) {
        var a=s.at(-16,0,-10);var b=s.at(16,0,42);
        for (int x=Math.min(a.getX(),b.getX())>>4;x<=Math.max(a.getX(),b.getX())>>4;x++) for (int z=Math.min(a.getZ(),b.getZ())>>4;z<=Math.max(a.getZ(),b.getZ())>>4;z++) {
            long key=ChunkPos.toLong(x,z);if (!world.getForcedChunks().contains(key) && !s.forced.contains(key)) s.forced.add(key);
        }
        if (!save()) return;
        for (long key:s.forced) { ChunkPos p=new ChunkPos(key);world.setChunkForced(p.x,p.z,true);world.getChunk(p.x,p.z); }
    }
    private static void release(ServerWorld world,Site s) { for(long key:s.forced) {var p=new ChunkPos(key);world.setChunkForced(p.x,p.z,false);}s.forced.clear();save(); }
    private static void tick(MinecraftServer server) {
        if (state==null || error!=null) return;
        ServerWorld world=server.getOverworld();
        for (Site s:state.sites) {
            if (!s.forced.isEmpty() && s.phase!=Phase.BUILDING && s.phase!=Phase.RESTORING) release(world,s);
            if (!loaded(world,s)) continue;
            if (s.phase == Phase.RUINED && !s.doorwayChecked) upgradeDoorway(world, s);
            if(s.phase==Phase.RUINED && s.layoutVersion<2 && !moveStatue(world,s)) continue;
            if (s.phase == Phase.RUINED && server.getTicks() % 10 == 0) GuardianArenaManager.prepareNearby(world, s.portal());
            if (s.phase==Phase.BUILDING || s.phase==Phase.RESTORING) {
                boolean whole=s.phase==Phase.RESTORING;
                mutation=true;
                try {
                    for (int budget=1024;budget>0 && s.cursor<ChurchLayout.COUNT;budget--) {
                        var local=ChurchLayout.local(s.cursor++);var pos=ChurchLayout.at(s.anchor(),s.rotation,local);
                        // The offering inventory and socket are never overwritten during restoration.
                        if (whole && (pos.equals(s.offering()) || pos.equals(s.socket()))) continue;
                        if(s.layoutVersion>=2 && ChurchLayout.naturalCourtyard(local.getX(),local.getZ())) continue;
                        var target=ChurchLayout.state(whole,local,s.rotation,s.layoutVersion);
                        if (world.getBlockState(pos).isOf(Blocks.BEDROCK)) continue;
                        if (world.getBlockState(pos)!=target) world.setBlockState(pos,target,Block.NOTIFY_LISTENERS|Block.FORCE_STATE);
                    }
                    if (s.cursor>=ChurchLayout.COUNT) {
                        if(world.getBlockEntity(s.socket()) instanceof GuardianSocketEntity socket) { socket.layoutVersion=s.layoutVersion;socket.markDirty(); }
                        if (whole) rewards(world,s);
                        world.save(null,true,false);
                        s.phase=whole?Phase.RESTORED:Phase.RUINED;
                        if (!save()) return;
                        release(world,s);
                        if (whole) {
                            world.playSound(null,s.anchor(),ModSounds.WORLD_CHURCH_RESTORED_BELL,SoundCategory.BLOCKS,4,0.96f);
                            world.spawnParticles(ParticleTypes.END_ROD,s.x,s.y+10,s.z+20,140,10,8,15,.03);
                        }
                    }
                } finally { mutation=false; }
            }
            if (s.phase==Phase.RUINED && !s.terrainBlended) blendTerrain(world,s);
            if(s.phase==Phase.RUINED && !s.statuePrepared) { preparePlinth(world,s);s.statuePrepared=true; }
            if(s.phase==Phase.RUINED) upgradePedestal(world,s);
            updateOffering(world,s);
            // Worlds from the sky arena may still hold its hidden keeper at the church; it is discarded.
            UUID keeperId=uuid(s.guardian);
            if ((s.phase==Phase.RUINED || s.phase==Phase.RESTORED) && keeperId!=null) {
                var entity=world.getEntity(keeperId);
                if (entity!=null && (!(entity instanceof FracturedGuardianEntity g) || !GuardianArenaManager.owns(g))) entity.discard();
            }
        }
    }
    /** Journal strings are user-editable; a malformed id must not throw out of the tick loop. */
    private static UUID uuid(String text) {
        if (text==null) return null;
        try { return UUID.fromString(text); } catch (IllegalArgumentException invalid) { return null; }
    }
    private static void preparePlinth(ServerWorld world,Site s) {
        // Refresh only the authored effigy on older unfinished sites; leave the socket and chest intact.
        mutation=true;
        try {
            for(int x=-4;x<=4;x++)for(int y=-1;y<=7;y++)for(int z=s.layoutVersion>=2?-5:1;z<=(s.layoutVersion>=2?0:6);z++) {
                var p=s.at(x,y,z);
                if(s.layoutVersion>=2 && x==0 && y==3 && z==-4) continue; // Transactional pedestal upgrade owns this rune.
                if(world.getBlockEntity(p)!=null) continue;
                var desired=ChurchLayout.state(false,new BlockPos(x,y,z),s.rotation,s.layoutVersion);
                if(!world.getBlockState(p).equals(desired)) world.setBlockState(p,desired,Block.NOTIFY_LISTENERS);
            }
        } finally {mutation=false;}
    }
    /** Idempotent, inventory-free upgrade of exactly three authored ritual blocks. */
    static boolean upgradePedestal(ServerWorld world,Site s) {
        if(s.phase!=Phase.RUINED || s.layoutVersion<2) return false;
        var socket=s.socket();var base=socket.down();var core=s.at(0,3,-4);
        var state=world.getBlockState(socket);
        if(!state.isOf(ModBlocks.GUARDIAN_SOCKET)) return false;
        var support=world.getBlockState(base);var chest=world.getBlockState(core);
        var facing=s.rotation.rotate(Direction.NORTH);
        if(state.get(GuardianSocketBlock.PEDESTAL) && support.isOf(ModBlocks.GUARDIAN_PEDESTAL)
                && chest.isOf(ModBlocks.GUARDIAN_CHEST_RUNE) && support.get(Properties.HORIZONTAL_FACING)==facing
                && chest.get(Properties.HORIZONTAL_FACING)==facing) return true;
        if(world.getBlockEntity(base)!=null || world.getBlockEntity(core)!=null
                || !(support.isAir() || support.isOf(ModBlocks.GUARDIAN_PEDESTAL))
                || !(chest.isOf(Blocks.CHISELED_DEEPSLATE) || chest.isOf(ModBlocks.GUARDIAN_CHEST_RUNE))) return false;
        boolean previous=mutation;mutation=true;
        try {
            world.setBlockState(base,ModBlocks.GUARDIAN_PEDESTAL.getDefaultState().rotate(s.rotation),Block.NOTIFY_LISTENERS);
            world.setBlockState(core,ModBlocks.GUARDIAN_CHEST_RUNE.getDefaultState().rotate(s.rotation),Block.NOTIFY_LISTENERS);
            world.setBlockState(socket,state.with(GuardianSocketBlock.PEDESTAL,true),Block.NOTIFY_LISTENERS);
        } finally {mutation=previous;}
        return true;
    }
    private static void updateOffering(ServerWorld world,Site s) {
        var socket=world.getBlockState(s.socket());
        if(!socket.isOf(ModBlocks.GUARDIAN_SOCKET) || !socket.get(GuardianSocketBlock.PEDESTAL)) return;
        int ritual=s.phase==Phase.RESTORED?2:(s.phase==Phase.ACTIVE || s.phase==Phase.RESTORING?1:0);
        if(ritual==0)s.offeringTicks=0;
        boolean coreLit=ritual>0 && (s.offeringTicks==0 || s.offeringTicks>=30);
        boolean previous=mutation;mutation=true;
        try {
            if(socket.get(GuardianSocketBlock.RITUAL)!=ritual)
                world.setBlockState(s.socket(),socket.with(GuardianSocketBlock.RITUAL,ritual),Block.NOTIFY_LISTENERS);
            for(var pos:List.of(s.socket().down(),s.at(0,3,-4))) {
                var block=world.getBlockState(pos);
                boolean lit=pos.equals(s.socket().down())?ritual>0:coreLit;
                if((block.isOf(ModBlocks.GUARDIAN_PEDESTAL) || block.isOf(ModBlocks.GUARDIAN_CHEST_RUNE)) && block.get(Properties.LIT)!=lit)
                    world.setBlockState(pos,block.with(Properties.LIT,lit),Block.NOTIFY_LISTENERS);
            }
        } finally {mutation=previous;}
        if(ritual>0 && s.offeringTicks>0) {
            int tick=s.offeringTicks++;
            if(tick<=48 && tick%2==0) {
                double t=Math.min(1,tick/40.0);
                Vec3d start=Vec3d.ofCenter(s.socket()).add(0,-.1,0);
                Vec3d end=Vec3d.ofCenter(s.at(0,3,-4)).add(Vec3d.of(s.rotation.rotate(Direction.NORTH).getVector()).multiply(.53));
                Vec3d p=start.lerp(end,t);
                world.spawnParticles(new net.minecraft.particle.DustParticleEffect(0x72dfdf,.55f),p.x,p.y,p.z,3,.045,.045,.045,0);
            }
            if(tick==30)world.playSound(null,s.at(0,3,-4),ModSounds.WORLD_CHURCH_OFFERING_RESONATE,SoundCategory.BLOCKS,.75f,1.02f);
            if(tick>=64)s.offeringTicks=0;
        }
    }
    /** Replayable upgrade: save all chest slots before moving either interactive block. */
    static boolean moveStatue(ServerWorld world,Site s) {
        if(s.layoutVersion>=2) return true;
        if(s.phase!=Phase.RUINED || !loaded(world,s)) return false;
        var oldChest=s.at(-5,-1,0);var oldSocket=s.anchor();
        var newChest=s.at(-5,-1,-6);var newSocket=s.at(0,0,-6);
        var ops=world.getRegistryManager().getOps(com.mojang.serialization.JsonOps.INSTANCE);
        if(s.statueMoveInventory==null) {
            // No foreign inventories may be destroyed by the upgrade.
            for(int x=-5;x<=4;x++)for(int y=-1;y<=7;y++)for(int z=-6;z<=6;z++) {
                var pos=s.at(x,y,z);
                if(world.getBlockEntity(pos)!=null && !pos.equals(oldChest) && !pos.equals(oldSocket)) return false;
            }
            if(!(world.getBlockEntity(oldChest) instanceof ChestBlockEntity chest)) return false;
            s.statueMoveInventory=new JsonArray();
            for(int slot=0;slot<chest.size();slot++) {
                var stack=chest.getStack(slot);
                s.statueMoveInventory.add(stack.isEmpty()?JsonNull.INSTANCE:ItemStack.CODEC.encodeStart(ops,stack).getOrThrow());
            }
            if(!save()) return false;
        }
        mutation=true;
        try {
            if(world.getBlockEntity(oldChest) instanceof ChestBlockEntity chest) chest.clear();
            for(int x=-5;x<=4;x++)for(int y=-1;y<=7;y++)for(int z=-6;z<=6;z++) {
                var pos=s.at(x,y,z);
                var be=world.getBlockEntity(pos);
                if(be!=null && !pos.equals(oldChest) && !pos.equals(oldSocket) && !pos.equals(newChest) && !pos.equals(newSocket)) return false;
                var desired=ChurchLayout.state(false,new BlockPos(x,y,z),s.rotation);
                if(!world.getBlockState(pos).equals(desired))world.setBlockState(pos,desired,Block.NOTIFY_LISTENERS|Block.FORCE_STATE);
            }
            if(!(world.getBlockEntity(newChest) instanceof ChestBlockEntity chest)) return false;
            chest.clear();
            for(int i=0;i<s.statueMoveInventory.size();i++) {
                var value=s.statueMoveInventory.get(i);
                if(!value.isJsonNull())chest.setStack(i,ItemStack.CODEC.parse(ops,value).getOrThrow());
            }
            chest.markDirty();
            if(world.getBlockEntity(newSocket) instanceof GuardianSocketEntity socket) { socket.layoutVersion=2;socket.markDirty(); }
            world.save(null,true,false);
            s.layoutVersion=2;s.statueMoveInventory=null;s.statuePrepared=true;
            return save();
        } finally { mutation=false; }
    }
    private static void blendTerrain(ServerWorld world,Site s) {
        if (!GuardianChurchTerrain.loaded(world,s)) return;
        if (s.terrainPlan==null) {
            s.terrainPlan=GuardianChurchTerrain.plan(world,s);
            // Store absolute target heights before edits: a restart cannot repeatedly raise the slope.
            if (!save()) return;
        }
        mutation=true;
        try {
            for (int budget=48;budget>0 && s.terrainCursor<s.terrainPlan.size();budget--)
                GuardianChurchTerrain.apply(world,s.terrainPlan.get(s.terrainCursor++));
            if (s.terrainCursor>=s.terrainPlan.size()) {
                world.save(null,true,false);
                s.terrainBlended=true;s.terrainPlan=null;
                save();
            }
        } finally { mutation=false; }
    }
    /** Fit the doorway into an existing ruin, retaining foreign blocks and inventories. */
    static void upgradeDoorway(ServerWorld world, Site site) {
        if (site.phase != Phase.RUINED) return;
        boolean previous = mutation;
        boolean hadPortal = world.getBlockState(site.portal()).isOf(ModBlocks.GUARDIAN_PORTAL);
        mutation = true;
        try {
            for (BlockPos local : BlockPos.iterate(-4, -2, 9, 5, 6, 12)) {
                BlockPos pos = ChurchLayout.at(site.anchor(), site.rotation, local);
                BlockState actual = world.getBlockState(pos);
                BlockState after = ChurchLayout.state(false, local, site.rotation);
                if (actual == after || world.getBlockEntity(pos) != null) continue;
                if (actual == ChurchLayout.state(false, local, site.rotation, 0)
                        || (hadPortal && ChurchLayout.matchesLegacyDoorFrame(local, site.rotation, actual)))
                    world.setBlockState(pos, after, Block.NOTIFY_LISTENERS | Block.FORCE_STATE);
            }
            // Recheck on server restart so a partially saved set of chunks can finish the upgrade.
            site.doorwayChecked = true;
        } finally { mutation = previous; }
    }

    private static void rewards(ServerWorld world,Site s) {
        for (int x:new int[]{-5,5}) if(world.getBlockEntity(s.at(x,-1,35)) instanceof ChestBlockEntity chest) {
            var contents=GuardianChurchLoot.roll(world,s.anchor(),x);
            chest.clear();
            for (int slot=0;slot<contents.size();slot++) chest.setStack(slot,contents.get(slot));
            chest.markDirty();
        }
    }
    public static String locate(ServerCommandSource source) {
        ServerWorld world=source.getWorld();if(world.getRegistryKey()!=World.OVERWORLD) return "Search for churches in the Overworld.";
        Site nearest=sites().stream().min(Comparator.comparingDouble(s -> s.anchor().getSquaredDistance(source.getPosition()))).orElse(null);
        // Recorded sites include manually placed test builds; vanilla /locate also finds unexplored structures.
        if(nearest!=null) return "Nearest known church: "+coords(nearest.socket())+" ("+nearest.phase.toString().toLowerCase()+"). Use /locate structure elementalwands:guardian_church to search natural generation.";
        return GuardianChurchLocator.start(source,8);
    }
    private static String coords(BlockPos pos) { return "X "+pos.getX()+", Y "+pos.getY()+", Z "+pos.getZ(); }
    public static String place(ServerCommandSource source) {
        ServerWorld world=source.getWorld();
        if (error!=null || state==null) return "Church storage is unavailable.";
        if (world.getRegistryKey()!=World.OVERWORLD) return "Place the church in the Overworld.";
        if (busy()) return "Wait for the current build or encounter to finish.";
        int x=BlockPos.ofFloored(source.getPosition()).getX(),z=BlockPos.ofFloored(source.getPosition()).getZ()+40;
        // Placement validates the entire footprint before reserving or modifying it.
        int low=Integer.MAX_VALUE,high=Integer.MIN_VALUE;
        for (int dx=-16;dx<=16;dx++) for(int dz=-10;dz<=42;dz++) {
            int y=world.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES,x+dx,z+dz);low=Math.min(low,y);high=Math.max(high,y);
        }
        if(high-low>6 || high>180) return "Find a flatter, lower clearing (33 by 53 blocks) in the +Z direction, then try again.";
        Site s=new Site();s.x=x;s.y=(low+high)/2+1;s.z=z;s.layoutVersion=2;
        for (int i=0;i<ChurchLayout.COUNT;i++) {
            BlockPos p=ChurchLayout.at(s.anchor(),s.rotation,ChurchLayout.local(i));
            if (!world.getWorldBorder().contains(p) || world.getBlockEntity(p)!=null || siteAt(world,p)!=null) return "Placement would overlap a container, existing church, or world border. Move to a clear site.";
            var b=world.getBlockState(p);
            if (b.isOf(Blocks.BEDROCK) && p.getY()<s.y-2) continue;
            if (!natural(b)) return "Placement stopped at "+coords(p)+": choose an undeveloped clearing without buildings or water.";
        }
        if (!world.getEntitiesByClass(net.minecraft.entity.LivingEntity.class,new Box(Vec3d.of(s.at(-16,-5,-10)),Vec3d.of(s.at(17,31,43))),e -> true).isEmpty()) return "Move players and animals out of the proposed build area first.";
        state.sites.add(s);if(!save()) {state.sites.remove(s);return "Could not save placement; nothing was built.";}
        index(s);
        force(world,s);return "Building a ruined church nearby. Doorway: "+coords(s.portal())+". Allow a few seconds; /ew guardian church locate reports this site.";
    }
    private static boolean natural(BlockState b) {
        return b.isAir() || b.isOf(Blocks.GRASS_BLOCK) || b.isOf(Blocks.DIRT) || b.isOf(Blocks.STONE) || b.isOf(Blocks.GRAVEL)
                || b.isOf(Blocks.COARSE_DIRT) || b.isOf(Blocks.ROOTED_DIRT) || b.isOf(Blocks.PODZOL) || b.isOf(Blocks.SNOW)
                || b.isOf(Blocks.SHORT_GRASS) || b.isOf(Blocks.TALL_GRASS) || b.isOf(Blocks.FERN) || b.isOf(Blocks.LARGE_FERN)
                || b.isIn(net.minecraft.registry.tag.BlockTags.FLOWERS) || b.isIn(net.minecraft.registry.tag.BlockTags.LEAVES);
    }
}
