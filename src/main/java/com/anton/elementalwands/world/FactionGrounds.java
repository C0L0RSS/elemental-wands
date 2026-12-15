package com.anton.elementalwands.world;

import com.anton.elementalwands.ElementalWandsMod;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BiPredicate;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.SpawnRestriction;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.structure.StructureStart;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.Difficulty;
import net.minecraft.world.GameRules;
import net.minecraft.world.LightType;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.chunk.WorldChunk;

/**
 * Makes a boss's faction common around that boss's entrance. A faction registers one ground per mob.
 * A mob only appears elsewhere if it also has a separate spawn rule.
 *
 * <p>Every {@link FactionGroundRules#PERIOD} ticks each player's surroundings are visited (a few players per tick
 * at most): loaded structure starts near the player whose path names a ground are found the way
 * {@link LandmarkEntrances} finds landmarks, and each such structure may get one spawn, for the ground
 * {@link FactionGroundRules#pick} chooses among those below their cap. The spot must be standable for the mob,
 * at least 24 blocks from every player and out of their sight, not in a lit building, and dark for a night-only
 * ground; no spawns on peaceful, with mob spawning off, or while the player is already crowded by monsters.
 * Sites with {@code releaseOnClose} release their tagged followers once combat ends. Other inhabitants
 * stay subject to their usual despawn rules.
 */
public final class FactionGrounds {
    /**
     * @param structure the structure's path in the elementalwands namespace, as in {@link FieldDiscovery#id}
     * @param radius    blocks from the centre of the structure's bounding box
     * @param cap       the most of this mob alive inside the radius at once
     * @param weight    chance relative to the other grounds of the same structure
     * @param nightOnly true if the extra spawns need the dark, like wild monsters
     * @param releaseOnClose whether existing followers fade away when the site closes
     * @param when      whether this site is still a ground, given its world and centre; null means always
     */
    public record Ground(String structure, EntityType<? extends MobEntity> mob, int radius, int cap, int weight,
                         boolean nightOnly, boolean releaseOnClose, BiPredicate<ServerWorld, BlockPos> when) {}

    private static final List<Ground> GROUNDS = new CopyOnWriteArrayList<>();
    /** Command tag on every mob a ground spawned, so an ended ground can release its own followers. */
    public static final String TAG = ElementalWandsMod.MOD_ID + ".faction_ground";

    private FactionGrounds() {}

    public static void add(Ground ground) {
        GROUNDS.add(ground);
    }

    public static List<Ground> grounds() {
        return List.copyOf(GROUNDS);
    }

    /** Starts the spawning near entrances. */
    public static void init() {
        ServerTickEvents.END_WORLD_TICK.register(FactionGrounds::tick);
    }

    private static void tick(ServerWorld world) {
        if (GROUNDS.isEmpty() || world.getPlayers().isEmpty()) return;
        long time = world.getTime();
        int visits = 0;
        for (ServerPlayerEntity player : world.getPlayers()) {
            if (player.isSpectator() || Math.floorMod(time + player.getId(), FactionGroundRules.PERIOD) != 0) continue;
            if (visits++ >= FactionGroundRules.VISITS_PER_TICK) break;
            visit(world, player);
        }
    }

    private static void visit(ServerWorld world, ServerPlayerEntity player) {
        int reach = 0;
        Set<String> paths = new HashSet<>();
        for (Ground ground : GROUNDS) { reach = Math.max(reach, ground.radius()); paths.add(ground.structure()); }
        boolean spawning = world.getDifficulty() != Difficulty.PEACEFUL && world.getGameRules().getBoolean(GameRules.DO_MOB_SPAWNING);
        for (var entry : starts(world, player.getBlockPos(), reach + FactionGroundRules.MARGIN, paths).entrySet()) {
            BlockPos centre = entry.getKey().getBoundingBox().getCenter();
            double flat = Math.hypot(player.getX() - centre.getX() - .5, player.getZ() - centre.getZ() - .5);
            List<Ground> here = new ArrayList<>();
            for (Ground ground : GROUNDS)
                if (ground.structure().equals(entry.getValue()) && flat <= ground.radius() + FactionGroundRules.MARGIN) here.add(ground);
            if (!here.isEmpty()) topUp(world, player, centre, here, spawning);
        }
    }

    /** One structure: release the followers of ended grounds, then perhaps one spawn for an open ground below its cap. */
    private static void topUp(ServerWorld world, ServerPlayerEntity player, BlockPos centre, List<Ground> grounds, boolean spawning) {
        int n = grounds.size();
        int[] alive = new int[n], caps = new int[n], weights = new int[n];
        boolean[] open = new boolean[n];
        for (int i = 0; i < n; i++) {
            Ground ground = grounds.get(i);
            open[i] = ground.when() == null || ground.when().test(world, centre);
            if (!open[i]) {
                if (ground.releaseOnClose()) release(world, centre, ground);
                continue;
            }
            alive[i] = world.getEntitiesByType(ground.mob(), area(centre, ground.radius()), mob -> mob.isAlive()).size();
            caps[i] = ground.cap();
            weights[i] = ground.weight();
        }
        Random random = world.getRandom();
        if (!spawning || random.nextDouble() >= FactionGroundRules.TOP_UP_CHANCE) return;
        if (world.getEntitiesByClass(HostileEntity.class, player.getBoundingBox().expand(FactionGroundRules.CROWD_RANGE),
                mob -> mob.isAlive()).size() >= FactionGroundRules.CROWD) return;
        int chosen = FactionGroundRules.pick(alive, caps, weights, open, random.nextDouble());
        if (chosen >= 0) spawn(world, centre, grounds.get(chosen), random);
    }

    private static Box area(BlockPos centre, int radius) {
        return new Box(centre).expand(radius, 32, radius);
    }

    private static void spawn(ServerWorld world, BlockPos centre, Ground ground, Random random) {
        boolean hasSky = world.getDimension().hasSkyLight();
        for (int attempt = 0; attempt < FactionGroundRules.TRIES; attempt++) {
            double r = ground.radius() * Math.sqrt(random.nextDouble()), a = random.nextDouble() * Math.PI * 2;
            int x = MathHelper.floor(centre.getX() + .5 + Math.cos(a) * r), z = MathHelper.floor(centre.getZ() + .5 + Math.sin(a) * r);
            // Structure references can reach farther than the player's loaded terrain. Leave room
            // for a body straddling the next column before testing floors, light or collisions.
            if (!ReadyTerrain.covers(world, x - 1, z - 1, x + 1, z + 1)) continue;
            BlockPos pos = standable(world, ground.mob(), x, centre.getY(), z, hasSky);
            if (pos == null) continue;
            int blockLight = world.getLightLevel(LightType.BLOCK, pos);
            boolean lit = FactionGroundRules.torchLit(hasSky, blockLight) || FactionGroundRules.litRoom(hasSky, world.isSkyVisible(pos), blockLight);
            boolean dark = ground.nightOnly() && HostileEntity.isSpawnDark(world, pos, random);
            if (!FactionGroundRules.spotAllowed(nearestPlayer(world, pos), seen(world, pos), lit, ground.nightOnly(), dark)) continue;
            MobEntity mob = ground.mob().create(world, SpawnReason.NATURAL);
            if (mob == null) return;
            mob.refreshPositionAndAngles(x + .5, pos.getY(), z + .5, random.nextFloat() * 360, 0);
            if (!mob.canSpawn(world)) continue;
            mob.initialize(world, world.getLocalDifficulty(pos), SpawnReason.NATURAL, null);
            mob.addCommandTag(TAG);
            world.spawnEntityAndPassengers(mob);
            return;
        }
    }

    /** The mob's own spawn surface in this column near the structure, with room for its body and no fluid. */
    private static BlockPos standable(ServerWorld world, EntityType<?> type, int x, int y, int z, boolean hasSky) {
        if (hasSky) {
            BlockPos pos = new BlockPos(x, world.getTopY(SpawnRestriction.getHeightmapType(type), x, z), z);
            return Math.abs(pos.getY() - y) <= 16 && fits(world, type, pos) ? pos : null;
        }
        // No sky (the Nether): the highest open floor within reach of the structure's height.
        for (int dy = 10; dy >= -10; dy--) {
            BlockPos pos = new BlockPos(x, y + dy, z);
            if (fits(world, type, pos)) return pos;
        }
        return null;
    }

    private static boolean fits(ServerWorld world, EntityType<?> type, BlockPos pos) {
        return SpawnRestriction.isSpawnPosAllowed(type, world, pos) && world.getFluidState(pos).isEmpty()
                && world.isSpaceEmpty(type.getSpawnBox(pos.getX() + .5, pos.getY(), pos.getZ() + .5));
    }

    private static double nearestPlayer(ServerWorld world, BlockPos pos) {
        double nearest = Double.MAX_VALUE;
        Vec3d at = Vec3d.ofBottomCenter(pos);
        for (PlayerEntity player : world.getPlayers()) if (!player.isSpectator()) nearest = Math.min(nearest, player.getEntityPos().distanceTo(at));
        return nearest;
    }

    /** Whether any player nearby has a clear line from their eyes to the spot. */
    private static boolean seen(ServerWorld world, BlockPos pos) {
        Vec3d to = Vec3d.ofBottomCenter(pos).add(0, 1, 0);
        double range = FactionGroundRules.SIGHT_RANGE;
        for (PlayerEntity player : world.getPlayers()) {
            if (player.isSpectator() || player.squaredDistanceTo(to) > range * range) continue;
            // If the ray crosses unloaded terrain, skip this candidate instead of requesting chunks.
            if (!ReadyTerrain.along(world, player.getEyePos(), to)) return true;
            var hit = world.raycast(new RaycastContext(player.getEyePos(), to, RaycastContext.ShapeType.COLLIDER,
                    RaycastContext.FluidHandling.NONE, player));
            if (hit.getType() == HitResult.Type.MISS) return true;
        }
        return false;
    }

    /** A site that stopped being a ground lets its followers go: those not fighting a player fade away. */
    private static void release(ServerWorld world, BlockPos centre, Ground ground) {
        int released = 0;
        for (MobEntity mob : world.getEntitiesByType(ground.mob(), area(centre, ground.radius()),
                mob -> mob.isAlive() && mob.getCommandTags().contains(TAG) && !(mob.getTarget() instanceof PlayerEntity))) {
            if (released++ >= FactionGroundRules.RELEASES) return;
            world.spawnParticles(ParticleTypes.SOUL, mob.getX(), mob.getBodyY(.5), mob.getZ(), 10, .3, .5, .3, .03);
            world.playSound(null, mob.getBlockPos(), SoundEvents.PARTICLE_SOUL_ESCAPE.value(), SoundCategory.HOSTILE, .8f, 1f);
            mob.discard();
        }
    }

    /** Loaded structure starts near a position whose path is one of the given grounds' structures. */
    private static Map<StructureStart, String> starts(ServerWorld world, BlockPos here, int reach, Set<String> paths) {
        Map<StructureStart, String> found = new HashMap<>();
        var registry = world.getRegistryManager().getOrThrow(RegistryKeys.STRUCTURE);
        for (int x = (here.getX() - reach) >> 4; x <= (here.getX() + reach) >> 4; x++) {
            for (int z = (here.getZ() - reach) >> 4; z <= (here.getZ() + reach) >> 4; z++) {
                WorldChunk chunk = world.getChunkManager().getWorldChunk(x, z);
                if (chunk == null) continue;
                for (var ref : chunk.getStructureReferences().entrySet()) {
                    Identifier id = registry.getId(ref.getKey());
                    if (id == null || !id.getNamespace().equals(ElementalWandsMod.MOD_ID) || !paths.contains(id.getPath())) continue;
                    for (long origin : ref.getValue()) {
                        WorldChunk source = world.getChunkManager().getWorldChunk(ChunkPos.getPackedX(origin), ChunkPos.getPackedZ(origin));
                        if (source == null) continue;
                        StructureStart start = source.getStructureStart(ref.getKey());
                        if (start != null && start.hasChildren()) found.putIfAbsent(start, id.getPath());
                    }
                }
            }
        }
        return found;
    }
}
