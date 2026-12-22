package com.anton.elementalwands.entity.firstwizard.spell;

import com.anton.elementalwands.registry.ModSounds;
import com.anton.elementalwands.entity.firstwizard.Arena;
import com.anton.elementalwands.entity.firstwizard.FirstWizardEffectEntity;
import com.anton.elementalwands.entity.firstwizard.FirstWizardRules;
import com.anton.elementalwands.util.LaunchLiftoff;
import java.util.Arrays;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityWorldChangeEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.entity.damage.DamageTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.BlockView;

/**
 * Faultline: three teeth tilt forward at the caster. Cracks follow the aim, then set on the last charging beat.
 * A wave of stone spikes runs down those cracks to the floor's edge. Whoever it
 * reaches takes a medium hit and is thrown high, for the copy to hit again (a follow-up in the rules); the fall from
 * that throw is forgiven.
 *
 * <ul>
 *   <li><b>The shape</b> is {@link #HALF_NEAR} each side at the copy, widening to {@link #HALF_FAR} at
 *       {@link #FAR}, and runs to the floor's edge. Sprint sideways when the cracks stop tracking the target.
 *       The spikes are taller than a jump ({@link #REACH_UP}).</li>
 *   <li><b>The wave</b> runs at {@link #SPEED} in {@link #LANES} lanes; a lane ends at anything solid in its way (a
 *       wall, the copy's own Stone Wall) and at the floor's edge. The server sends these limits as the cracks
 *       form and freezes them for both hits and drawing at release.</li>
 *   <li><b>A player it reaches</b> takes {@link FirstWizardRules#MEDIUM} once per cast and is thrown up at
 *       {@link #THROW} (about 7 blocks). Their fall damage is held off until they have landed.</li>
 * </ul>
 */
public final class FaultlineSpell implements BossSpell {
    public static final String KIND = "faultline";
    public static final int LOCKED = 1, RELEASED = 2;
    /** Track for 0.4 s, commit for 0.8 s, then release at full speed. Recover while the wave is still travelling. */
    public static final Timing TIMING = new Timing(0, 8, 24, 28);
    /** The heavy brick and drum in faultline.charge land 0.55 seconds into the recording. */
    public static final float CHARGE_PITCH = 11f / TIMING.aimLock();
    /** Half its width at the copy and at FAR blocks out (the player's: 1 and 4 at 20). */
    public static final double HALF_NEAR = 2.5, HALF_FAR = 6, FAR = 50;
    /** Blocks per tick: 30 a second. */
    public static final double SPEED = 30 / 20.0;
    /** Lanes across its width; the client draws a spike per lane per block. */
    public static final int LANES = 11;
    /** It ends this far inside the floor's edge. */
    public static final double MARGIN = .5;
    /** A body whose feet are this close above the floor is reached: the spikes stand taller than a jump. */
    public static final double REACH_UP = 2.4;
    /** Upward speed of the throw, blocks per tick: about 7 blocks high. */
    public static final double THROW = 1.1;
    /** Ticks a thrown player's fall is forgiven at most, if they never land. */
    public static final int FORGIVE = 100;

    // A teammate can kill the copy mid-throw. Clearing the wave must leave this one landing safe.
    // Key by the actual player so a respawn or reconnect cannot inherit the throw.
    private static final Map<ServerPlayerEntity, Landing> LANDINGS = new IdentityHashMap<>();

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(server ->
                LANDINGS.entrySet().removeIf(entry -> entry.getValue().finished(entry.getKey())));
        // Movement packets can arrive in a batch, including the landing itself between server ticks.
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> {
            if (!(entity instanceof ServerPlayerEntity player) || !source.isOf(DamageTypes.FALL)) return true;
            Landing landing = LANDINGS.remove(player);
            return landing == null || !landing.active(player);
        });
        ServerEntityWorldChangeEvents.AFTER_PLAYER_CHANGE_WORLD.register((player, from, to) -> LANDINGS.remove(player));
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> LANDINGS.remove(handler.getPlayer()));
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> LANDINGS.clear());
    }

    private static final class Landing {
        private final ServerWorld world;
        private final long launched;
        private boolean airborne;

        Landing(ServerWorld world) {
            this.world = world;
            launched = world.getTime();
        }

        boolean active(ServerPlayerEntity player) {
            return player.getEntityWorld() == world && player.isAlive() && !player.isRemoved() && !player.isSpectator()
                    && world.getTime() - launched <= FORGIVE;
        }

        boolean finished(ServerPlayerEntity player) {
            if (!active(player)) return true;
            player.fallDistance = 0;
            // A grounded packet sent before the client receives the launch is not a landing.
            if (!player.isOnGround()) airborne = true;
            return player.isOnGround() && (airborne || world.getTime() - launched > LaunchLiftoff.WAIT);
        }
    }

    @Override public FirstWizardRules.Move move() { return FirstWizardRules.Move.FAULTLINE; }
    @Override public Timing timing() { return TIMING; }

    /** Half its width this far out from the copy. */
    public static double half(double along) { return HALF_NEAR + (HALF_FAR - HALF_NEAR) * Math.clamp(along / FAR, 0, 1.5); }

    /** How far the wave runs from origin along a unit direction: to the floor's edge. */
    public static double length(Arena arena, Vec3d origin, Vec3d dir) {
        Vec3d far = origin.add(dir.multiply(arena.radius() * 2.2));
        return origin.distanceTo(far) * arena.exit(origin, far, MARGIN);
    }

    /** -1 at one side to 1 at the other. Half indices lie on the boundary between adjacent lanes. */
    public static double laneSide(double lane) { return LANES == 1 ? 0 : lane * 2.0 / (LANES - 1) - 1; }

    /** Where a lane is at this distance out, on the floor. */
    public static Vec3d lanePoint(Vec3d origin, Vec3d dir, double lane, double along) {
        Vec3d across = new Vec3d(-dir.z, 0, dir.x);
        return origin.add(dir.multiply(along)).add(across.multiply(laneSide(lane) * half(along)));
    }

    /**
     * How far a lane runs before it meets something solid at foot or head height, or leaves the floor; at most
     * {@code length}. Only the server samples blocks. Normalizing the client's float direction can change which
     * side of a block corner a diagonal passes.
     */
    public static double laneEnd(Predicate<BlockPos> solid, Vec3d origin, Vec3d dir, int lane, double length, Predicate<Vec3d> onFloor) {
        int floorY = (int) Math.floor(origin.y + 1e-6);
        double last = .5;
        for (double along = 1; ; along += .5) {
            boolean end = along >= length - 1e-6;
            if (end) along = length;
            Vec3d at = lanePoint(origin, dir, lane, along);
            if (!onFloor.test(at)) return last;
            for (int dy = 0; dy < 2; dy++) if (solid.test(BlockPos.ofFloored(at.x, floorY + dy, at.z))) return last;
            last = along;
            if (end) return length;
        }
    }

    /** Whether a block in a world stops a lane: anything with a collision shape. */
    public static Predicate<BlockPos> solid(BlockView world) {
        return pos -> !world.getBlockState(pos).getCollisionShape(world, pos).isEmpty();
    }

    /** The floor cracks, rising spikes and damage all stop at the same lane limits. */
    public static double[] laneEnds(Predicate<BlockPos> solid, Arena arena, Vec3d origin, Vec3d dir, double length) {
        double[] ends = new double[LANES];
        for (int lane = 0; lane < LANES; lane++)
            ends[lane] = laneEnd(solid, origin, dir, lane, length, at -> arena.inside(at, MARGIN));
        return ends;
    }

    /** Six half-block distances per tracked long. Zero means the full, possibly fractional, aim vector. */
    public record LaneLimits(long low, long high) {
        private static final int BITS = 10, PER_WORD = Long.SIZE / BITS, MASK = (1 << BITS) - 1;

        public static LaneLimits encode(double[] ends, double length) {
            long low = 0, high = 0;
            for (int lane = 0; lane < LANES; lane++) {
                // Outside the supported arena, warn to the edge rather than wrapping a long lane short.
                if (ends[lane] == length || ends[lane] > MASK * .5) continue;
                long bits = (long) (ends[lane] * 2) << (lane % PER_WORD * BITS);
                if (lane < PER_WORD) low |= bits;
                else high |= bits;
            }
            return new LaneLimits(low, high);
        }

        public double[] decode(double length) {
            double[] ends = new double[LANES];
            for (int lane = 0; lane < LANES; lane++) {
                long word = lane < PER_WORD ? low : high;
                long steps = word >>> (lane % PER_WORD * BITS) & MASK;
                ends[lane] = steps == 0 ? length : steps * .5;
            }
            return ends;
        }
    }

    /**
     * The lane nearest a point and how far across the wave the point is (in half-widths), from origin along dir. A
     * point is in the wave when |side| <= 1 plus its own half width over the wave's half width.
     */
    public static double side(Vec3d origin, Vec3d dir, Vec3d point) {
        Vec3d across = new Vec3d(-dir.z, 0, dir.x);
        double along = (point.x - origin.x) * dir.x + (point.z - origin.z) * dir.z;
        double off = (point.x - origin.x) * across.x + (point.z - origin.z) * across.z;
        return off / half(Math.max(0, along));
    }

    /** A body takes the cover of the lane nearest its centre. */
    public static int nearestLane(Vec3d origin, Vec3d dir, Vec3d point) {
        return (int) Math.round((Math.clamp(side(origin, dir, point), -1, 1) + 1) / 2 * (LANES - 1));
    }

    /** Whether a body's footprint is inside the wave's shape at its distance out (horizontal test only). */
    public static boolean inShape(Vec3d origin, Vec3d dir, Vec3d feet, double halfWidth) {
        Vec3d across = new Vec3d(-dir.z, 0, dir.x);
        double along = (feet.x - origin.x) * dir.x + (feet.z - origin.z) * dir.z;
        double off = Math.abs((feet.x - origin.x) * across.x + (feet.z - origin.z) * across.z);
        return along >= -halfWidth && off <= half(Math.max(0, along)) + halfWidth;
    }

    @Override public Casting begin(Cast cast) {
        if (cast.target() == null) return null;
        return new Forming(cast);
    }

    /** The unit direction from the copy toward a point, flat. */
    static Vec3d toward(Vec3d from, Vec3d to) {
        Vec3d d = new Vec3d(to.x - from.x, 0, to.z - from.z);
        return d.lengthSquared() < 1e-6 ? new Vec3d(0, 0, 1) : d.normalize();
    }

    private static final class Forming implements Casting {
        private final Cast cast;
        private final FirstWizardEffectEntity effect;
        private Vec3d origin, dir;
        private double length;

        Forming(Cast cast) {
            this.cast = cast;
            cast.focus(null);
            origin = cast.arena().onFloor(cast.boss().getEntityPos(), 0);
            dir = toward(origin, cast.target().getEntityPos());
            length = length(cast.arena(), origin, dir);
            effect = cast.effect(KIND, origin, TIMING.release(), TIMING.release() + (int) Math.ceil(length / SPEED) + 30)
                    .dir(dir.multiply(length));
            cast.world().playSound(null, origin.x, origin.y, origin.z, ModSounds.ENTITY_FIRST_WIZARD_FAULTLINE_CHARGE, SoundCategory.HOSTILE,
                    ModSounds.warningVolume(FirstWizardRules.Move.FAULTLINE.far), CHARGE_PITCH);
        }

        @Override public void tick(int t) {
            if (t > TIMING.release()) return;
            ServerPlayerEntity target = cast.target();
            if (t < TIMING.aimLock()) {
                // While it forms the ink follows the target, as the copy turns to it.
                if (target != null) {
                    cast.face(target.getEntityPos(), FirstWizardRules.AIM_TURN);
                    aimAt(target.getEntityPos());
                }
            } else if (t == TIMING.aimLock()) {
                // The floor stops turning. The target has sixteen ticks to start clearing the wave.
                if (target != null) aimAt(target.getEntityPos());
                effect.stage(LOCKED);
                cast.face(origin.add(dir), 180);
                cast.aim(origin.add(dir.multiply(Math.min(length, target != null ? target.getEntityPos().distanceTo(origin) : 12))));
            }
            // Lock fixes the aim, but a wall can still rise or crumble before the teeth land.
            double[] ends = laneEnds(solid(cast.world()), cast.arena(), origin, dir, length);
            effect.faultlineLanes(LaneLimits.encode(ends, length));
            if (t == TIMING.release()) {
                effect.stage(RELEASED).life((int) (cast.now() - effect.start()) + (int) Math.ceil(length / SPEED) + 30);
                cast.linger(new Wave(cast, effect, origin, dir, length, ends));
                cast.world().playSound(null, origin.x, origin.y, origin.z, ModSounds.ENTITY_FIRST_WIZARD_FAULTLINE_LAUNCH, SoundCategory.HOSTILE,
                        ModSounds.warningVolume(FirstWizardRules.Move.FAULTLINE.far), 1f);
            }
        }

        private void aimAt(Vec3d point) {
            dir = toward(origin, point);
            length = length(cast.arena(), origin, dir);
            effect.dir(dir.multiply(length));
        }
    }

    /** The wave running down the locked line. */
    private static final class Wave implements Lingering {
        private final Cast cast;
        private final FirstWizardEffectEntity effect;
        private final Vec3d origin, dir;
        private final double length;
        private final double[] ends;
        private final Set<UUID> struck = new HashSet<>();
        private final long start;
        private double front;

        Wave(Cast cast, FirstWizardEffectEntity effect, Vec3d origin, Vec3d dir, double length, double[] ends) {
            this.cast = cast; this.effect = effect; this.origin = origin; this.dir = dir; this.length = length;
            this.start = cast.now();
            this.ends = ends;
        }

        @Override public boolean tick(ServerWorld world, long now) {
            double from = front;
            front = Math.min(length, (now - start + 1) * SPEED);
            if (from < length) reach(world, from, front);
            return front < length;
        }

        /** Everyone the front passed over this tick, in a lane still running there, with their feet low enough. */
        private void reach(ServerWorld world, double from, double to) {
            double floor = cast.arena().floor();
            for (ServerPlayerEntity player : cast.contacts(body -> {
                if (body.minY > floor + REACH_UP || body.maxY < floor - .5) return false;
                Vec3d feet = body.getHorizontalCenter();
                double half = body.getLengthX() / 2;
                double along = (feet.x - origin.x) * dir.x + (feet.z - origin.z) * dir.z;
                if (along + half < from - .5 || along - half > to || !inShape(origin, dir, feet, half)) return false;
                int lane = nearestLane(origin, dir, feet);
                return Math.max(0, along - half) <= ends[lane];
            })) {
                if (struck.contains(player.getUuid())) continue;
                Vec3d feet = player.getEntityPos();
                struck.add(player.getUuid());
                cast.hit(player, FirstWizardRules.MEDIUM, Cast.Hit.SPELL, effect);
                // Thrown up whether or not a shield took the blow: the ground itself heaves.
                player.setVelocity(dir.x * .2, THROW, dir.z * .2);
                player.velocityModified = true;
                player.fallDistance = 0;
                if (player.isAlive()) LANDINGS.put(player, new Landing(world));
                world.playSound(null, feet.x, feet.y, feet.z, ModSounds.ENTITY_FIRST_WIZARD_FAULTLINE_ERUPT, SoundCategory.HOSTILE, 1.6f, 1f);
            }
        }

        @Override public void cancel(ServerWorld world) {
            effect.discard();
        }

        @Override public String toString() { return "faultline " + Arrays.toString(ends); }
    }
}
