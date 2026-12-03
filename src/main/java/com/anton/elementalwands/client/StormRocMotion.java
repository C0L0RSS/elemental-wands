package com.anton.elementalwands.client;

import com.anton.elementalwands.entity.roc.RocEffectEntity;
import com.anton.elementalwands.entity.roc.StormRocEntity;
import com.anton.elementalwands.entity.roc.StormRocPose;
import com.anton.elementalwands.entity.roc.StormRocRules;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix3d;
import org.joml.Quaterniond;
import org.joml.Vector3d;

/**
 * Presentation layered on the Roc's authored clips, on clients only: a short crossfade whenever
 * the server changes clip, a bird's gaze that holds and then snaps to the player it is striking
 * at (or to you), a heavy head that tracks its prey through the Thunder Bite's windup, and banking
 * through its turns in flight and in the Thunder Charge's run. Server hitboxes keep the plain clips.
 */
public final class StormRocMotion {
    /** Ticks a clip change takes to blend in. */
    private static final float FADE = 5;
    /**
     * Clip changes that continue the same motion, frame for frame, so they cut without a blend: a blend
     * from a held frame would also soften the dive's and the chain smash's slams.
     */
    private static final Set<String> CHAINED = Set.of("stampede>stampede_run", "stampede_run>stampede_skid", "stampede>stampede_skid", "spire_flight>land", "land>call", "summon>perched", "takeoff>land", "takeoff>flight",
            "dive>stuck", "hop>stuck", "stuck>hop");
    /** Leaving a spire, its head stays on its way out through its launch; only then may its gaze settle on a player below. */
    private static final int SPIRE_LOOK = 26;
    /** The landing's ticks before it has settled and glares at its challenger. */
    private static final int LAND_GLARE = 37;
    private static final String[] NECK = {"root", "body", "neck_base", "neck_lower", "neck_mid", "neck_upper"};
    /** The bill's direction in the head's own frame. */
    private static final Vector3d BILL = new Vector3d(0, -.0285, -.9996).normalize();
    /** Share of a head turn the top of the neck takes; the head takes the rest. */
    private static final double NECK_SHARE = .35;
    /** How much of its bank a banked turn takes out of its head, which a bird holds near level. */
    private static final double LEVEL = .85;

    private static final class State {
        String pose = "";
        long poseAt;
        String fromPose;
        float fromTick;
        double switchedAt = Double.NEGATIVE_INFINITY;
        float yaw, pitch, prevYaw, prevPitch, weight, prevWeight;
        boolean snapping;
        long holdUntil;
        boolean wasFlying;
        int flightTarget = -1;
        long focusUntil, nextFocus;
        float bank, prevBank, climb, prevClimb, look, prevLook, lastYaw = Float.NaN;
        double lastY;
    }

    /** How wide, in degrees, its bill gapes while its flyby's lightning leaves it. */
    private static final float SPIT_GAPE = 38;

    /**
     * What one frame draws: blended, gaze-turned channels, plus the banking applied around the body,
     * and how far its flyby's lightning is leaving its bill (see spit).
     */
    public record Frame(Map<String, float[]> channels, float bank, float climb, float pivot, float spit) {}

    private static final Map<StormRocEntity, State> STATES = new WeakHashMap<>();
    private static final Map<String, Vector3d> NEUTRAL = new HashMap<>();
    /** Entities compare by their network id, which a new world reuses: its Rocs start afresh. */
    private static ClientWorld world;

    private StormRocMotion() {}

    /** Its long flight and its launch from a spire. */
    private static boolean flying(String pose) { return pose.equals("flight") || pose.equals("spire_flight"); }

    public static void tick(MinecraftClient client) {
        if (client.world != world) {
            STATES.clear();
            world = client.world;
        }
        if (client.world == null || client.isPaused()) return;
        for (Entity e : client.world.getEntities()) if (e instanceof StormRocEntity roc) tick(client, roc);
    }

    private static void tick(MinecraftClient client, StormRocEntity roc) {
        State s = STATES.computeIfAbsent(roc, r -> new State());
        long now = roc.getEntityWorld().getTime();
        String pose = roc.poseName();
        boolean flying = flying(pose);
        // Crouched on its spire for the hop's push-off, it doesn't bank yet; taking off from the
        // summit, it banks and climbs once its feet leave the rock.
        boolean aloft = flying && !(pose.equals("spire_flight") && roc.poseTicks(0) < StormRocRules.SPIRE_PUSH)
            || pose.equals("takeoff") && roc.poseTicks(0) >= StormRocRules.TAKEOFF_PUSH;
        Entity flightTarget = null;
        boolean strafing = false;
        if (flying) {
            if (!s.wasFlying) {
                s.flightTarget = -1;
                s.focusUntil = 0;
                s.nextFocus = now + (pose.equals("spire_flight") ? Math.max(8, SPIRE_LOOK - (long) roc.poseTicks(0)) : 8);
            }
            flightTarget = flightTarget(client, roc, s, now);
            // On a flyby the server points its head at its lightning on the rock ahead: it keeps
            // its head down on its line rather than glancing at players.
            if (roc.lookTarget() >= 0 && roc.getEntityWorld().getEntityById(roc.lookTarget()) instanceof RocEffectEntity lane && lane.isAlive()) {
                flightTarget = lane;
                strafing = true;
            }
        }
        s.wasFlying = flying;
        // Gaze: perched and between brawl attacks it watches; in flight, now and then; never mid-attack.
        s.prevYaw = s.yaw;
        s.prevPitch = s.pitch;
        s.prevWeight = s.weight;
        float wanted = switch (pose) {
            case "perched", "hunched" -> 1;
            // Landing, its head holds on the rock; once it has settled it turns slowly to glare.
            case "land" -> roc.poseTicks(0) >= LAND_GLARE ? 1 : 0;
            case "flight", "spire_flight" -> flightTarget != null ? 1 : 0;
            // The bite's windup keeps its head on its prey until the aim locks, then lets go
            // before the lunge, which bites where the server aimed.
            case "bite" -> roc.poseTicks(0) < StormRocRules.Action.BITE.lock ? 1 : 0;
            case "bite_leap" -> roc.poseTicks(0) < StormRocRules.BITE_LEAP_LOCK ? 1 : 0;
            // So does the Raptor Strike's stalk: its head stays on its prey until it coils to leap.
            case "pounce" -> roc.poseTicks(0) < StormRocRules.Action.POUNCE.lock ? 1 : 0;
            // Charging, its head leads it round after its prey; once its skid stops, its head whips
            // round to the player it missed.
            case "stampede_run" -> .5f;
            case "stampede_skid" -> {
                float after = roc.poseTicks(0) - StormRocRules.STAMPEDE_SKID_TICKS;
                yield after >= -2 && after < 16 ? 1 : 0;
            }
            default -> 0;
        };
        s.weight += MathHelper.clamp(wanted - s.weight, -.15f, .15f);
        Entity target = roc.lookTarget() >= 0 ? roc.getEntityWorld().getEntityById(roc.lookTarget()) : null;
        if (target == null || !target.isAlive()) target = client.player;
        if (flying) target = flightTarget;
        if (target != null) {
            Vec3d d = target.getEyePos().subtract(roc.socket("head"));
            double a = Math.toRadians(roc.getYaw()), c = Math.cos(a), sn = Math.sin(a);
            // Into the model's own space, which faces -z.
            double x = d.x * c + d.z * sn, z = d.x * sn - d.z * c;
            float yaw = MathHelper.clamp((float) Math.toDegrees(Math.atan2(x, -z)), -80, 80);
            float pitch = MathHelper.clamp((float) Math.toDegrees(Math.atan2(d.y, Math.hypot(x, z))), flying ? -75 : -50, 35);
            float off = Math.max(Math.abs(yaw - s.yaw), Math.abs(pitch - s.pitch));
            if (strafing || pose.startsWith("bite") || pose.equals("pounce") || pose.equals("stampede_run") || pose.equals("land")) {
                // Rearing up for the bite, stalking, charging or settling from a landing, its head is
                // heavy: it follows its prey without snaps.
                s.yaw += (yaw - s.yaw) * .3f;
                s.pitch += (pitch - s.pitch) * .3f;
            } else {
                // A bird holds its gaze dead still, then snaps to where it wants to look.
                if (!s.snapping && (now >= s.holdUntil && off > 6 || off > 35)) s.snapping = true;
                if (s.snapping) {
                    // 1 - sqrt(1 - .45) gives half the previous flight turn speed.
                    float speed = flying ? .25838f : .55f;
                    s.yaw += (yaw - s.yaw) * speed;
                    s.pitch += (pitch - s.pitch) * speed;
                    if (Math.abs(yaw - s.yaw) < 2 && Math.abs(pitch - s.pitch) < 2) {
                        s.snapping = false;
                        s.holdUntil = now + 6 + roc.getRandom().nextInt(18);
                    }
                }
            }
        }
        // It banks into its turns and pitches with its climb in flight, and leans into the Thunder
        // Charge's curve as it runs.
        float turn = Float.isNaN(s.lastYaw) ? 0 : MathHelper.wrapDegrees(roc.getYaw() - s.lastYaw);
        double rise = roc.getY() - s.lastY;
        s.lastYaw = roc.getYaw();
        s.lastY = roc.getY();
        s.prevBank = s.bank;
        s.prevClimb = s.climb;
        s.prevLook = s.look;
        float lean = aloft ? MathHelper.clamp(turn * 4.6f, -45, 45) : pose.equals("stampede_run") ? MathHelper.clamp(turn * 6, -15, 15) : 0;
        s.bank += (lean - s.bank) * .2f;
        s.climb += ((aloft ? MathHelper.clamp((float) rise * 25, -25, 25) : 0) - s.climb) * .2f;
        // Banked round onto a spire, it looks ahead into its turn.
        s.look += ((aloft ? MathHelper.clamp(turn * 3, -35, 35) : 0) - s.look) * .15f;
    }

    /** Briefly watch a living player below, then release back into the authored ground scan. */
    private static Entity flightTarget(MinecraftClient client, StormRocEntity roc, State s, long now) {
        if (now < s.focusUntil) {
            Entity current = client.world.getEntityById(s.flightTarget);
            if (canWatch(roc, current)) return current;
            s.focusUntil = now;
            s.nextFocus = now + 8;
        }
        if (now < s.nextFocus) return null;
        var players = client.world.getPlayers().stream().filter(p -> canWatch(roc, p)).toList();
        if (players.isEmpty()) {
            s.nextFocus = now + 10;
            return null;
        }
        var choices = players.stream().filter(p -> p.getId() != s.flightTarget).toList();
        Entity selected = (choices.isEmpty() ? players : choices).get(roc.getRandom().nextInt(choices.isEmpty() ? players.size() : choices.size()));
        s.flightTarget = selected.getId();
        s.snapping = true;
        s.focusUntil = now + 18 + roc.getRandom().nextInt(11);
        s.nextFocus = s.focusUntil + 12 + roc.getRandom().nextInt(15);
        return selected;
    }

    private static boolean canWatch(StormRocEntity roc, Entity entity) {
        if (!(entity instanceof PlayerEntity player) || !player.isAlive() || player.isSpectator() || player.isCreative()) return false;
        Vec3d d = player.getEyePos().subtract(roc.socket("head"));
        if (d.y >= -2 || d.lengthSquared() > 128 * 128) return false;
        double a = Math.toRadians(roc.getYaw());
        double x = d.x * Math.cos(a) + d.z * Math.sin(a), z = d.x * Math.sin(a) - d.z * Math.cos(a);
        return Math.abs(Math.toDegrees(Math.atan2(x, -z))) < 95;
    }

    /** The channels to draw this frame, shared by the model and its crackle so neither drifts from the other. */
    public static Frame frame(StormRocEntity roc, float partial) {
        State s = STATES.computeIfAbsent(roc, r -> new State());
        double now = roc.getEntityWorld().getTime() + partial;
        String pose = roc.poseName();
        long at = roc.poseStart();
        // Seen at render time, not on the next tick, so the new clip never pops in for a frame.
        if (!pose.equals(s.pose) || at != s.poseAt) {
            if (CHAINED.contains(s.pose + ">" + pose)) {
                s.fromPose = null;
                s.switchedAt = Double.NEGATIVE_INFINITY;
            } else if (!s.pose.isEmpty()) {
                s.fromPose = s.pose;
                s.fromTick = (float) (now - s.poseAt);
                s.switchedAt = now;
            }
            s.pose = pose;
            s.poseAt = at;
        }
        float tick = roc.poseTicks(partial);
        Map<String, float[]> channels = StormRocPose.pose(pose, tick);
        float blend = (float) MathHelper.clamp((now - s.switchedAt) / FADE, 0, 1);
        if (blend < 1 && s.fromPose != null) {
            Map<String, float[]> from = StormRocPose.pose(s.fromPose, s.fromTick);
            float f = blend * blend * (3 - 2 * blend);
            channels.replaceAll((bone, to) -> {
                float[] a = from.get(bone);
                if (a == null) return to;
                float[] out = new float[9];
                // A turn has two Euler forms, (x, y, z) and (x + 180, 180 - y, z + 180); blend toward
                // the nearer one, or the part spins through the crossfade.
                float[] twin = {to[0] + 180, 180 - to[1], to[2] + 180};
                float near = 0, far = 0;
                for (int i = 0; i < 3; i++) {
                    near += Math.abs(MathHelper.wrapDegrees(to[i] - a[i]));
                    far += Math.abs(MathHelper.wrapDegrees(twin[i] - a[i]));
                }
                float[] goal = far < near ? twin : to;
                for (int i = 0; i < 9; i++) {
                    float d = (i < 3 ? goal[i] : to[i]) - a[i];
                    if (i < 3) d = MathHelper.wrapDegrees(d);
                    out[i] = a[i] + d * f;
                }
                return out;
            });
        }
        float weight = MathHelper.lerp(partial, s.prevWeight, s.weight);
        if (weight > .01f) gaze(channels, pose, MathHelper.lerp(partial, s.prevYaw, s.yaw), MathHelper.lerp(partial, s.prevPitch, s.pitch), weight);
        float bank = MathHelper.lerp(partial, s.prevBank, s.bank), climb = MathHelper.lerp(partial, s.prevClimb, s.climb);
        // The Thunder Charge's lean is its whole body's; only in the air does it steady its head.
        float look = MathHelper.lerp(partial, s.prevLook, s.look) * (1 - weight);
        if (!pose.startsWith("stampede") && (Math.abs(bank) > .2f || Math.abs(look) > .2f)) steady(channels, bank, climb, look);
        // Its flyby's lightning leaves its open bill: the jaw drops as each bolt nears.
        float spit = spit(roc, partial);
        float[] jaw = channels.get("lower_beak");
        if (spit > 0 && jaw != null) {
            jaw = jaw.clone();
            jaw[0] = Math.max(jaw[0], SPIT_GAPE * spit);
            channels.put("lower_beak", jaw);
        }
        Vec3d body = StormRocPose.socket(pose, tick, "body");
        return new Frame(channels, bank, climb, (float) body.y, spit);
    }

    /**
     * How far its flyby's lightning is leaving its bill, from 0 to 1: it rises over the six ticks
     * before a stretch of its line is struck, holds for four and is gone four later. The stretches
     * are struck a little over two ticks apart, so it holds through the whole run.
     */
    private static float spit(StormRocEntity roc, float partial) {
        Vec3d at = roc.getEntityPos();
        float most = 0;
        for (var e : roc.getEntityWorld().getEntitiesByClass(RocEffectEntity.class, new Box(at, at).expand(48, 32, 48),
                e -> e.kind() == RocEffectEntity.Kind.LANE)) {
            float h = e.effectTicks(partial) - e.warningTicks();
            most = Math.max(most, h < -6 ? 0 : h < 0 ? (h + 6) / 6 : h <= 4 ? 1 : Math.max(0, 1 - (h - 4) / 4));
        }
        return most;
    }

    /**
     * In a banked turn a bird holds its head near level and looks into the turn: the head turns
     * back against the bank the renderer gives its body (about the climbing body's long axis), and
     * look degrees toward the turn (positive to its right). The renderer's model mirrors the
     * study's X, so its roll about Z by -bank is a roll by +bank here.
     *
     * <p>Built from the identity with rotateX: Minecraft's JOML (1.10.8) Quaterniond.rotationX puts
     * the cosine in z, not w, which turned the head upside down whenever it banked or looked.
     */
    static void steady(Map<String, float[]> channels, float bank, float climb, float look) {
        double c = Math.toRadians(climb);
        turnHead(channels, new Quaterniond().rotateX(-c).rotateZ(Math.toRadians(-bank * LEVEL)).rotateX(c).rotateY(Math.toRadians(look)));
    }

    /**
     * Turns the bill toward a gaze, given as yaw and pitch in the model's space, on top of whatever
     * the clip's head is doing: the turn is measured from where this clip's bill rests, so the
     * clip's own head cocks and bobs still play. The math runs in the art study's frame; channels
     * store x as is and y and z negated.
     */
    static void gaze(Map<String, float[]> channels, String pose, float yaw, float pitch, float weight) {
        // The bite's and the stalk's clips already aim the head at their prey: turn from there to it.
        boolean flight = flying(pose);
        Vector3d rest = flight || pose.equals("land") || pose.equals("call") || pose.startsWith("bite") || pose.equals("pounce") || pose.startsWith("stampede") ? bill(channels) : NEUTRAL.computeIfAbsent(pose, StormRocMotion::rest);
        double restYaw = Math.toDegrees(Math.atan2(rest.x, -rest.z)), restPitch = Math.toDegrees(Math.asin(MathHelper.clamp(rest.y, -1, 1)));
        // In flight its authored glances swing far to either side, so the gaze, already held within
        // reach, turns all the way from wherever the clip has the head.
        double turnYaw = (flight ? MathHelper.wrapDegrees(yaw - restYaw) : MathHelper.clamp(MathHelper.wrapDegrees(yaw - restYaw), -70, 70)) * weight;
        double turnPitch = (flight ? pitch - restPitch : MathHelper.clamp(pitch - restPitch, -40, 40)) * weight;
        // Round, then up or down, so the head stays upright as it turns. The shortest arc between
        // the two directions would twist it about its bill: in flight, glancing from one side
        // down to a player on the other turned its head upside down.
        turnHead(channels, new Quaterniond().rotationY(Math.toRadians(-(restYaw + turnYaw))).rotateX(Math.toRadians(turnPitch)).rotateY(Math.toRadians(restYaw)));
    }

    /** Turns the head by turn in the model's space; the top of the neck takes its share of it. */
    private static void turnHead(Map<String, float[]> channels, Quaterniond turn) {
        if (Math.abs(turn.angle()) < 1e-4) return;
        Quaterniond neckTurn = new Quaterniond().slerp(turn, NECK_SHARE);
        Matrix3d parent = new Matrix3d();
        for (String bone : NECK) parent.mul(rotation(channels.get(bone)));
        Matrix3d tip = rotation(channels.get("neck_tip")), head = rotation(channels.get("head"));
        // The top of the neck turns by its share; the head then takes the rest of the turn.
        Matrix3d newTip = new Matrix3d(parent).transpose().mul(new Matrix3d().set(neckTurn)).mul(parent).mul(tip);
        Matrix3d headParent = new Matrix3d(parent).mul(newTip);
        Matrix3d newHead = new Matrix3d(headParent).transpose().mul(new Matrix3d().set(turn)).mul(parent).mul(tip).mul(head);
        store(channels, "neck_tip", newTip);
        store(channels, "head", newHead);
    }

    private static Vector3d rest(String pose) { return bill(StormRocPose.pose(pose, 0)); }

    /** Where the bill points with these channels, in the model's space. */
    static Vector3d bill(Map<String, float[]> channels) { return head(channels).transform(new Vector3d(BILL)).normalize(); }

    /** The head's turn with these channels, in the model's space. */
    static Matrix3d head(Map<String, float[]> channels) {
        Matrix3d m = new Matrix3d();
        for (String bone : NECK) m.mul(rotation(channels.get(bone)));
        return m.mul(rotation(channels.get("neck_tip"))).mul(rotation(channels.get("head")));
    }

    static Vector3d direction(double yaw, double pitch) {
        double y = Math.toRadians(yaw), p = Math.toRadians(pitch);
        return new Vector3d(Math.sin(y) * Math.cos(p), Math.sin(p), -Math.cos(y) * Math.cos(p));
    }

    /** A channel's rotation in the study's frame: Rz(-z) Ry(y) Rx(-x), in degrees. */
    private static Matrix3d rotation(float[] p) {
        if (p == null) return new Matrix3d();
        return new Matrix3d().rotationZ(Math.toRadians(-p[2])).rotateY(Math.toRadians(p[1])).rotateX(Math.toRadians(-p[0]));
    }

    private static void store(Map<String, float[]> channels, String bone, Matrix3d m) {
        float[] p = channels.get(bone);
        if (p == null) return;
        Vector3d e = m.getEulerAnglesZYX(new Vector3d());
        float[] out = p.clone();
        out[0] = (float) -Math.toDegrees(e.x);
        out[1] = (float) Math.toDegrees(e.y);
        out[2] = (float) -Math.toDegrees(e.z);
        channels.put(bone, out);
    }
}
