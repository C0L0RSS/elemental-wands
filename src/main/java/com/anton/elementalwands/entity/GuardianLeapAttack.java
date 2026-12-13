package com.anton.elementalwands.entity;

import com.anton.elementalwands.registry.ModSounds;

import java.util.UUID;
import net.minecraft.entity.MovementType;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import static com.anton.elementalwands.entity.GuardianLeapRules.*;

/**
 * Collision-respecting leap. It follows its target until {@link GuardianLeapRules#LOCK}, part of
 * the way through the flight, then commits to a ring marked on the floor. Invalid/blocked routes
 * cancel rather than teleport.
 */
final class GuardianLeapAttack {
    private final FracturedGuardianEntity guardian;
    private final GuardianBossCombat combat;
    private final java.util.Set<UUID> landingHits = new java.util.HashSet<>();
    private final GuardianMotionSample motion = new GuardianMotionSample();
    private Vec3d origin, landing, arena, expected;
    private UUID target;
    private long started;
    private boolean active, flying, previousGravity;
    private float yaw;
    private String status = "No leap attempted yet.";

    String status() { return status; }
    private boolean abort(String reason) { cancel(); status = "Cancelled: " + reason; return true; }
    private boolean supported(ServerWorld world) {
        return world.getBlockCollisions(guardian, supportBox(guardian.getEntityPos(),guardian.getWidth())).iterator().hasNext();
    }

    GuardianLeapAttack(FracturedGuardianEntity guardian, GuardianBossCombat combat) {
        this.guardian = guardian; this.combat = combat;
    }

    boolean begin(ServerWorld world, ServerPlayerEntity player, Vec3d arena) {
        cancel();
        if (!supported(world) || guardian.hasVehicle() || guardian.hasPassengers()) { status = "Cannot start: feet unsupported or carrying/riding an entity."; return false; }
        this.arena = arena; origin = guardian.getEntityPos(); expected = origin;
        landing = findLanding(world,player.getEntityPos());
        if (landing == null) { status = "Cannot start: no clear landing and route nearby."; return false; }
        status = "Windup: route checked.";
        target = player.getUuid(); started = world.getTime(); active = true;
        motion.reset(player.getEntityPos());
        landingHits.clear();
        faceLanding();
        guardian.showLeapMarker(started,landing);
        guardian.triggerAnim("guardian","leap_launch");
        world.playSound(null,guardian.getBlockPos(),ModSounds.ENTITY_GUARDIAN_LEAP_WINDUP,SoundCategory.HOSTILE,
                ModSounds.warningVolume(MAX_RANGE),0.88f);
        return true;
    }

    /** True once finished/cancelled, allowing the director to choose its next action. */
    boolean tick(ServerWorld world) {
        if (!active) return true;
        int tick = (int)(world.getTime()-started);
        if (!guardian.isAlive() || guardian.hasVehicle() || guardian.hasPassengers()
                || guardian.getEntityPos().squaredDistanceTo(expected) > 1) return abort("boss moved unexpectedly, died, or acquired a passenger.");
        if (tick < LOCK) {
            ServerPlayerEntity player = world.getServer().getPlayerManager().getPlayer(target);
            boolean present = player != null && player.isAlive() && !player.isSpectator() && player.getEntityWorld() == world
                    && player.squaredDistanceTo(origin) <= 36*36;
            // On the ground it gives up; in the air it lands where it was already going.
            if (!present && tick < TAKEOFF) return abort("target left during windup.");
            if (present) {
                Vec3d aim = GuardianCombatRules.lead(player.getEntityPos(),motion.observe(player.getEntityPos()),LAND-tick);
                Vec3d proposed = findLanding(world,aim);
                if (proposed != null) landing = tick <= TAKEOFF ? proposed : steer(world,proposed);
                faceLanding(); guardian.showLeapMarker(started,landing);
            }
        }
        if (tick == LOCK) combat.markRing(landing,IMPACT_RADIUS,world.getTime()+LAND-LOCK);
        if (tick == TAKEOFF) {
            if (!supported(world)) return abort("ground beneath feet changed before takeoff.");
            if (!clearRoute(world,landing)) return abort("route obstructed before takeoff.");
            combat.breakSummons(world, origin, 4);
            status = "Airborne.";
            previousGravity = guardian.hasNoGravity(); flying = true;
            guardian.setNoGravity(true);
            if (!previousGravity) guardian.addCommandTag("ew_guardian_leap_gravity");
            guardian.triggerAnim("guardian","leap_air");
            combat.emitWave(world,origin,java.util.Set.of());
            world.playSound(null,guardian.getBlockPos(),ModSounds.ENTITY_GUARDIAN_LEAP_LAUNCH,SoundCategory.HOSTILE,
                    ModSounds.warningVolume(MAX_RANGE),0.93f);
        }
        guardian.setYaw(yaw); guardian.setBodyYaw(yaw); guardian.setHeadYaw(yaw);
        guardian.setVelocity(Vec3d.ZERO);
        if (tick > TAKEOFF && tick <= LAND && flying) {
            Vec3d next = position(origin,landing,(tick-TAKEOFF)/(double)FLIGHT);
            Vec3d delta = next.subtract(guardian.getEntityPos());
            // Check the volume immediately before moving too: players may build a wall during flight.
            if (!clearSegment(world,guardian.getEntityPos(),next)) return abort("new obstruction in flight.");
            guardian.move(MovementType.SELF,delta);
            if (guardian.getEntityPos().squaredDistanceTo(next) > .04) return abort("movement was blocked in flight.");
            expected = guardian.getEntityPos();
            if (tick == LAND) {
                guardian.move(MovementType.SELF,new Vec3d(0,-.08,0));
                expected = guardian.getEntityPos();
                restoreGravity();
                guardian.clearLeapMarker();
                if (!supported(world)) return abort("landing support disappeared.");
                status = "Landed; recovering.";
                guardian.triggerAnim("guardian","leap_land");
                landing = guardian.getEntityPos();
                combat.leapLanded(world,landingHits);
            }
        }
        if (tick == LAND+WAVE_DELAY) combat.emitWave(world,landing,landingHits);
        if (tick >= LAND+RECOVERY) {
            restoreGravity(); active=false;
            guardian.clearLeapMarker(); guardian.stopTriggeredAnim("guardian",null);
            status = "Last leap completed."; return true;
        }
        return false;
    }

    void cancel() {
        if (active) {
            status = "Stopped.";
            guardian.setVelocity(Vec3d.ZERO);
            guardian.clearLeapMarker(); combat.clearWaves(); combat.clearLeapRing();
            guardian.stopTriggeredAnim("guardian",null);
        }
        restoreGravity(); active = false;
    }

    private void restoreGravity() {
        if (flying) { guardian.setNoGravity(previousGravity); flying = false; }
        guardian.removeCommandTag("ew_guardian_leap_gravity");
    }

    private void faceLanding() {
        Vec3d delta = landing.subtract(origin);
        yaw = (float)Math.toDegrees(Math.atan2(-delta.x,delta.z));
        guardian.setYaw(yaw); guardian.setBodyYaw(yaw); guardian.setHeadYaw(yaw);
    }

    private Vec3d findLanding(ServerWorld world, Vec3d aim) {
        for (double[] offset : new double[][]{{0,0},{2,0},{-2,0},{0,2},{0,-2},{2,2},{-2,-2}}) {
            Vec3d point=landingAt(world,aim.x+offset[0],aim.y,aim.z+offset[1]);
            if (point != null) return point;
        }
        return null;
    }

    /** The floor under this spot, if it could land there and fly there from where the leap began. */
    private Vec3d landingAt(ServerWorld world, double x, double y, double z) {
        if (!world.isChunkLoaded(BlockPos.ofFloored(x,y,z))) return null;
        // Deep enough to find the floor under a target who is in the air.
        var floor=world.raycast(new RaycastContext(new Vec3d(x,y+3,z),new Vec3d(x,y-16,z),
                RaycastContext.ShapeType.COLLIDER,RaycastContext.FluidHandling.NONE,guardian));
        if (floor.getType() == HitResult.Type.MISS) return null;
        Vec3d point=floor.getPos();
        if (!com.anton.elementalwands.arena.GuardianArenaManager.validLanding(guardian,arena,point) || point.subtract(origin).horizontalLength()>MAX_RANGE+2) return null;
        if (!world.getFluidState(BlockPos.ofFloored(point.add(0,.1,0))).isEmpty()) return null;
        return space(world,point) && clearRoute(world,point) ? point : null;
    }

    /** In the air the landing slides toward its target a little each tick, across level floor, so the body never lurches. */
    private Vec3d steer(ServerWorld world, Vec3d proposed) {
        Vec3d delta=proposed.subtract(landing).multiply(1,0,1);
        Vec3d point=proposed;
        if (delta.length() > STEER) {
            Vec3d step=landing.add(delta.normalize().multiply(STEER));
            point=landingAt(world,step.x,landing.y+1,step.z);
        }
        // Nor onto a floor more than a step higher or lower: the arc would jump by that much.
        return point == null || Math.abs(point.y-landing.y) > 1 ? landing : point;
    }

    private boolean space(ServerWorld world, Vec3d pos) {
        double radius=guardian.getWidth()/2.0;
        Box box=new Box(pos.x-radius+.01,pos.y+.01,pos.z-radius+.01,
                pos.x+radius-.01,pos.y+guardian.getHeight(),pos.z+radius-.01);
        if (!world.getWorldBorder().contains(box)) return false;
        for (int x=(int)Math.floor(box.minX); x<=Math.floor(box.maxX); x+=1)
            for (int z=(int)Math.floor(box.minZ); z<=Math.floor(box.maxZ); z+=1)
                if (!world.isChunkLoaded(BlockPos.ofFloored(x,pos.y,z))) return false;
        return !world.getBlockCollisions(guardian,box).iterator().hasNext();
    }

    private boolean clearSegment(ServerWorld world, Vec3d a, Vec3d b) {
        int samples=Math.max(1,(int)Math.ceil(a.distanceTo(b)/.35));
        for (int i=1;i<=samples;i++) if (!space(world,a.lerp(b,i/(double)samples))) return false;
        return true;
    }

    private boolean clearRoute(ServerWorld world, Vec3d destination) {
        Vec3d previous=origin;
        for (int i=1;i<=FLIGHT;i++) {
            Vec3d next=position(origin,destination,i/(double)FLIGHT);
            if (!clearSegment(world,previous,next)) return false;
            previous=next;
        }
        return true;
    }
}
