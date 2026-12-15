package com.anton.elementalwands.counting;

import com.anton.elementalwands.counting.CountingHouseRules.Phase;
import com.anton.elementalwands.counting.CountingLedger.Site;
import com.anton.elementalwands.util.TemporaryBlockManager;
import com.mojang.serialization.Codec;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.*;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.*;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.block.*;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.decoration.BlockAttachedEntity;
import net.minecraft.entity.vehicle.VehicleEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.*;
import net.minecraft.state.property.Properties;
import net.minecraft.text.Text;
import net.minecraft.util.BlockRotation;
import net.minecraft.util.Identifier;
import net.minecraft.util.WorldSavePath;
import net.minecraft.util.math.*;
import net.minecraft.world.World;
import net.minecraft.world.chunk.WorldChunk;
import org.slf4j.LoggerFactory;

public final class CountingHouseManager {
    private static final org.slf4j.Logger LOG = LoggerFactory.getLogger("elementalwands/counting");
    /** Blocks placed per house per tick, so the missing walls and roof rise over a few seconds. */
    private static final int PLACED_PER_TICK = 8;
    /** Cells looked at per house per tick. Standing cells are skipped quickly, but never without limit. */
    private static final int LOOKED_PER_TICK = 160;
    private static CountingLedger ledger;
    // A single cursor lives in the same chunk snapshot as its repairs. Mining a finished cell and then
    // reloading midway through the build cannot award that block again. Only a mob's wait time is transient.
    private static final AttachmentType<Integer> NEXT_CELL = AttachmentRegistry.create(
            Identifier.of("elementalwands", "counting_house_cursor"), builder -> builder.persistent(Codec.INT));
    private static final int COMPLETE = Integer.MAX_VALUE;
    private static final LongOpenHashSet loaded = new LongOpenHashSet();
    private static final Long2IntOpenHashMap rebuilding = new Long2IntOpenHashMap();
    private static BlockPos updatingPan;
    private CountingHouseManager() {}

    static void init() {
        PayloadTypeRegistry.playS2C().register(CountingHouseScene.ID, CountingHouseScene.CODEC);
        ServerLifecycleEvents.SERVER_STARTING.register(CountingHouseManager::load);
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            ledger = null;
            loaded.clear();
            rebuilding.clear();
        });
        ServerChunkEvents.CHUNK_LOAD.register((world, chunk) -> {
            if (ledger == null || world.getRegistryKey() != World.OVERWORLD) return;
            var site = ledger.inChunk(chunk.getPos().toLong());
            if (site == null) return;
            var scale = BlockPos.fromLong(site.scale());
            if (!CountingHouseStructure.ownsScale(chunk, scale, site.rotation())) return;
            if (stale(chunk, chunk.getBlockState(scale), site)) {
                LOG.warn("Accounting records do not match scale at {}. Keeping the house closed.", scale);
                return;
            }
            track(site);
        });
        ServerChunkEvents.CHUNK_UNLOAD.register((world, chunk) -> {
            if (world.getRegistryKey() != World.OVERWORLD) return;
            long key = chunk.getPos().toLong();
            loaded.remove(key);
            rebuilding.remove(key);
        });
        ServerLifecycleEvents.AFTER_SAVE.register(CountingHouseManager::saved);
        ServerTickEvents.END_SERVER_TICK.register(CountingHouseManager::tick);
    }

    private static void track(Site site) {
        long key = site.chunk();
        loaded.add(key);
        if (site.balance().phase() == Phase.RESTORING) rebuilding.put(key, 0);
    }

    private static void load(MinecraftServer server) {
        var path = server.getSavePath(WorldSavePath.ROOT).resolve("elementalwands");
        try { ledger = new CountingLedger(path); }
        catch (IOException | RuntimeException e) { ledger = null; LOG.error("Counting houses disabled. Repair {} and restart.", path, e); }
    }

    /**
     * The ledger file calls a house restored only after a world save that wrote its blocks, so a crash cannot leave a
     * half-built house recorded as finished. The save is the server's own; repairs never force a world save.
     */
    private static void saved(MinecraftServer server, boolean flush, boolean force) {
        // A queued autosave can finish writing after this callback. Only a flush (including shutdown)
        // guarantees the blocks and their cursor have reached disk before we publish the global map stamp.
        if (!flush || ledger == null || !ledger.holding() || server.getOverworld().savingDisabled && !force) return;
        try { ledger.release(); }
        catch (IOException e) { LOG.error("Could not record restored counting houses; trying again at the next save", e); }
    }

    private static boolean commit(Site site) {
        try { ledger.commit(site); return true; }
        catch (IOException e) { LOG.error("Could not save counting house {}", site.scale(), e); return false; }
    }

    /** A copied or older ledger must never turn a paid or restored house back into an unpaid ruin. */
    static boolean stale(WorldChunk chunk, BlockState pan, Site site) {
        var recorded = site == null ? CountingHouseRules.EMPTY : site.balance();
        return !pan.isOf(CountingHouseContent.SCALE) || pan.get(CountingScale.SHARDS) > recorded.shards()
                || recorded.phase() == Phase.RUINED && chunk.hasAttached(NEXT_CELL);
    }

    static void hint(PlayerEntity player, int count) {
        player.sendMessage(count == CountingHouseRules.COST ? Text.translatable("counting.elementalwands.balanced")
                : Text.translatable("counting.elementalwands.pan", count, CountingHouseRules.COST), true);
    }

    static void offer(ServerWorld world, BlockPos pos, BlockState state, PlayerEntity player, ItemStack stack) {
        if (stack.isEmpty()) return;
        var chunk = world.getChunkManager().getWorldChunk(pos.getX() >> 4, pos.getZ() >> 4);
        var facing = state.get(Properties.HORIZONTAL_FACING);
        var rotation = switch (facing) {
            case EAST -> BlockRotation.CLOCKWISE_90;
            case SOUTH -> BlockRotation.CLOCKWISE_180;
            case WEST -> BlockRotation.COUNTERCLOCKWISE_90;
            default -> BlockRotation.NONE;
        };
        if (ledger == null || world.getRegistryKey() != World.OVERWORLD || chunk == null
                || !CountingHouseStructure.ownsScale(chunk, pos, rotation)) {
            player.sendMessage(Text.translatable("counting.elementalwands.closed"), true);
            return;
        }
        var old = ledger.inChunk(chunk.getPos().toLong());
        if (stale(chunk, state, old) || old != null && (old.scale() != pos.asLong() || old.rotation() != rotation)) {
            player.sendMessage(Text.translatable("counting.elementalwands.closed"), true);
            return;
        }
        if (old == null) old = new Site(pos.asLong(), rotation, CountingHouseRules.EMPTY);
        if (old.balance().phase() != Phase.RUINED) { hint(player, old.balance().shards()); return; }
        var next = old.with(old.balance().contribute());
        if (!commit(next)) { player.sendMessage(Text.translatable("counting.elementalwands.closed"), true); return; }
        track(next);
        // Keep Minecraft's inventory and container saves together. Forcing just the buyer to disk
        // could roll back a chest while persisting a withdrawal, or lose a deposit on interruption.
        stack.decrementUnlessCreative(1, player);
        updatePan(world, pos, state, next.balance().shards());
        world.playSound(null, pos, SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME, SoundCategory.BLOCKS, 0.8f,
                0.8f + 0.12f * next.balance().shards());
        hint(player, next.balance().shards());
        if (next.balance().phase() == Phase.RESTORING) {
            // Only a successful fourth payment starts the shot. Loading a saved cursor never replays it.
            for (var viewer : world.getPlayers()) {
                if (!viewer.isAlive() || viewer.isSpectator() || !viewer.getBlockPos().isWithinDistance(pos, 16)
                        || !ServerPlayNetworking.canSend(viewer, CountingHouseScene.ID)) continue;
                var offset = viewer.getBlockPos().subtract(pos);
                boolean inside = CountingHouseRules.inside(offset.getX(), offset.getY(), offset.getZ());
                ServerPlayNetworking.send(viewer, new CountingHouseScene(pos, facing.getOpposite(), inside));
            }
        }
    }

    /** Once a contribution is committed the scale stays put. Other blocks in the house remain ordinary blocks. */
    public static boolean protectedScale(World world, BlockPos pos) {
        if (loaded.isEmpty() || world.getRegistryKey() != World.OVERWORLD || pos.equals(updatingPan)) return false;
        long key = ChunkPos.toLong(pos);
        return loaded.contains(key) && ledger.inChunk(key).scale() == pos.asLong();
    }

    private static void updatePan(ServerWorld world, BlockPos pos, BlockState state, int shards) {
        if (!state.isOf(CountingHouseContent.SCALE) || state.get(CountingScale.SHARDS) >= shards) return;
        updatingPan = pos;
        try { world.setBlockState(pos, state.with(CountingScale.SHARDS, shards), Block.NOTIFY_LISTENERS); }
        finally { updatingPan = null; }
    }

    private static void tick(MinecraftServer server) {
        if (loaded.isEmpty()) return;
        var world = server.getOverworld();
        // Only directly active repairs run every tick. Distant sites have no tick cost and never keep a chunk loaded.
        if (!rebuilding.isEmpty()) for (long key : rebuilding.keySet().toLongArray()) {
            var site = ledger.inChunk(key);
            var pos = BlockPos.fromLong(site.scale());
            if (!world.isChunkLoaded(key) || !world.shouldTickEntityAt(pos)) continue;
            var chunk = world.getChunkManager().getWorldChunk(pos.getX() >> 4, pos.getZ() >> 4);
            if (chunk != null && chunk.getBlockState(pos).isOf(CountingHouseContent.SCALE)) repair(world, chunk, site, key);
        }
        if (server.getTicks() % 40 != 0) return;
        for (long key : loaded.toLongArray()) {
            var site = ledger.inChunk(key);
            var pos = BlockPos.fromLong(site.scale());
            // Wait for saved entities to arrive before deciding this shop needs a replacement keeper.
            if (!world.isChunkLoaded(key) || !world.shouldTickEntityAt(pos)) continue;
            var state = world.getBlockState(pos);
            if (!state.isOf(CountingHouseContent.SCALE)) continue;
            updatePan(world, pos, state, site.balance().shards());
            if (site.balance().phase() == Phase.RESTORED) keepShop(world, site);
        }
    }

    private static void advance(WorldChunk chunk, int next) {
        if (Objects.equals(chunk.getAttached(NEXT_CELL), next)) return;
        chunk.setAttached(NEXT_CELL, next);
        chunk.markNeedsSaving();
    }

    /** Only air and common ground cover are open. A replaceable decoration or a spell's reservation stays put. */
    private static boolean open(BlockState state) {
        return state.isAir() || state.getFluidState().isEmpty() && (state.isOf(Blocks.SHORT_GRASS)
                || state.isOf(Blocks.TALL_GRASS) || state.isOf(Blocks.FERN) || state.isOf(Blocks.LARGE_FERN)
                || state.isOf(Blocks.SNOW));
    }

    private static void repair(ServerWorld world, WorldChunk chunk, Site site, long key) {
        var repairs = CountingHouseLayout.REPAIRS;
        int cursor = Objects.requireNonNullElse(chunk.getAttached(NEXT_CELL), 0);
        int i = Math.max(0, cursor);
        int walls = 0;
        for (int looked = 0, placed = 0; i < repairs.size() && looked < LOOKED_PER_TICK && placed < PLACED_PER_TICK; i++, looked++) {
            var repair = repairs.get(i);
            if (repair.position().getY() >= 2 && ++walls > CountingHouseRules.WALL_CELLS_PER_TICK) break;
            var pos = site.at(repair.position());
            var current = chunk.getBlockState(pos);
            boolean open = open(current) && !TemporaryBlockManager.isRecorded(world, pos);
            boolean container = current.hasBlockEntity();
            boolean player = false, creature = false;
            if (open && !container) {
                for (var entity : world.getOtherEntities(null, new Box(pos), entity -> !entity.isSpectator()
                        && (entity instanceof LivingEntity || entity instanceof VehicleEntity || entity instanceof BlockAttachedEntity))) {
                    // A painting or frame occupies air, but filling that space would knock it off the wall.
                    if (entity instanceof BlockAttachedEntity) {
                        open = false;
                        break;
                    }
                    if (entity instanceof PlayerEntity) player = true;
                    else creature = true;
                }
            }
            int waited = i == cursor ? rebuilding.get(key) : 0;
            var action = CountingHouseRules.repair(open, container, player, creature, waited);
            if (action == CountingHouseRules.Repair.WAIT) {
                advance(chunk, i);
                rebuilding.put(key, player ? 0 : waited + 1);
                return;
            }
            if (action == CountingHouseRules.Repair.KEEP) continue;
            // Grass or snow in the way breaks with its drops. A cell another protection refuses is left open.
            var target = repair.target().rotate(site.rotation());
            if (!target.canPlaceAt(world, pos)) continue;
            if (!current.isAir() && (!world.breakBlock(pos, true) || !chunk.getBlockState(pos).isAir())) continue;
            if (!world.setBlockState(pos, target, Block.NOTIFY_LISTENERS)) continue;
            placed++;
            // Put glints on the exposed faces, not inside the newly placed solid block.
            world.spawnParticles(ParticleTypes.WAX_ON, pos.getX() + .5, pos.getY() + .65,
                    pos.getZ() + .5, 6, .48, .4, .48, .025);
            if (placed == 1) world.spawnParticles(ParticleTypes.END_ROD, pos.getX() + .5, pos.getY() + 1.06,
                    pos.getZ() + .5, 2, .3, .06, .3, .024);
        }
        if (i < repairs.size()) {
            advance(chunk, i);
            rebuilding.put(key, 0);
            return;
        }
        advance(chunk, COMPLETE);
        rebuilding.remove(key);
        ledger.show(site.with(site.balance().finish()));
        if (cursor == COMPLETE) return; // Already celebrated before an unflushed shutdown.
        keepShop(world, site);
        var scale = BlockPos.fromLong(site.scale());
        for (int x : new int[] {4, 8}) {
            var lamp = site.at(new BlockPos(x, 5, 12));
            world.spawnParticles(ParticleTypes.FIREWORK, lamp.getX() + .5, lamp.getY() + .5,
                    lamp.getZ() + .5, 20, .32, .3, .32, .075);
        }
        world.playSound(null, scale, SoundEvents.BLOCK_BELL_USE, SoundCategory.BLOCKS, .62f, 1.45f);
        world.playSound(null, scale, SoundEvents.ENTITY_VILLAGER_CELEBRATE, SoundCategory.NEUTRAL, 0.8f, 0.9f);
    }

    private static void keepShop(ServerWorld world, Site site) {
        var id = UUID.nameUUIDFromBytes(("counting-house:" + site.scale()).getBytes(StandardCharsets.UTF_8));
        var existing = world.getEntity(id);
        if (existing != null && !(existing instanceof CountingKeeper)) return;
        var desk = site.at(new BlockPos(6, 2, 4));
        boolean settled = existing instanceof CountingKeeper keeper && keeper.getBlockPos().isWithinDistance(desk, 4)
                && safeStand(world, keeper.getBlockPos(), keeper.getBoundingBox(), keeper);
        if (settled && (existing.getBlockPos().equals(desk) || ((CountingKeeper) existing).hasCustomer())) return;
        for (var at : BlockPos.iterateOutwards(desk, 3, 1, 3)) {
            if (settled && !at.equals(desk)) return; // The desk is still obstructed, keep the current safe spot.
            var stand = Vec3d.ofBottomCenter(at);
            var box = CountingHouseContent.KEEPER.getDimensions().getBoxAt(stand);
            if (!safeStand(world, at, box, existing) || !world.getOtherEntities(existing, box, entity -> !entity.isSpectator()
                    && (entity instanceof LivingEntity || entity instanceof VehicleEntity)).isEmpty()) continue;
            var keeper = existing == null ? CountingHouseContent.KEEPER.create(world, SpawnReason.STRUCTURE) : (CountingKeeper) existing;
            if (keeper == null) return;
            float yaw = site.rotation().rotate(Direction.SOUTH).getPositiveHorizontalDegrees();
            keeper.refreshPositionAndAngles(stand.x, stand.y, stand.z, yaw, 0);
            keeper.setHeadYaw(yaw);
            keeper.setBodyYaw(yaw);
            if (existing == null) { keeper.setUuid(id); world.spawnEntity(keeper); }
            return;
        }
    }

    private static boolean safeStand(ServerWorld world, BlockPos at, Box box, net.minecraft.entity.Entity keeper) {
        return world.getBlockState(at.down()).isSideSolidFullSquare(world, at.down(), Direction.UP)
                && world.getFluidState(at).isEmpty() && world.getFluidState(at.up()).isEmpty()
                && !world.getBlockCollisions(keeper, box).iterator().hasNext();
    }

    /** Decorate only positions already disclosed by the atlas, including a known note outside this window. */
    public static void markRestored(NbtCompound sheet) {
        if (ledger == null) return;
        var pins = sheet.getLongArray("counting_house").orElseGet(() -> new long[0]);
        sheet.putLongArray("restoredCountingHouses", Arrays.stream(pins).filter(ledger::restored).toArray());
        var note = sheet.getCompoundOrEmpty("notes").getCompoundOrEmpty("counting_house");
        if (note.contains("place") && ledger.restored(note.getLong("place", 0))) note.putBoolean("restored", true);
    }
}
