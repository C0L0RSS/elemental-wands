package com.anton.elementalwands.util;

import com.anton.elementalwands.registry.ModSounds;
import com.anton.elementalwands.arena.GuardianArenaManager;
import com.anton.elementalwands.data.WizardAffinity;
import com.anton.elementalwands.entity.*;
import com.anton.elementalwands.item.AbstractWandItem;
import com.anton.elementalwands.registry.ModEntities;
import com.anton.elementalwands.shard.ShardContent;
import com.anton.elementalwands.shard.ShardRules;
import java.util.*;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.block.Blocks;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.text.Text;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.*;
import net.minecraft.world.RaycastContext;

/** Thrown crystal that opens into a tripwire with a single, dodgeable pulse. Each victim has an independent rewind and hit history. */
public final class DejaVu {
    private DejaVu() {}
    public static final String ID = "deja_vu";
    public static final double CORNER_DISTANCE = 3.5;
    /** The server uses this diamond for both the trip and the latch. Clients draw its four tips. */
    public static double cornerDistance(boolean powered) { return CORNER_DISTANCE * ShardRules.areaScale(powered); }
    public static final int ARM = 20, WARNING = 15, WINDOW = 100;
    private static final int LIFE = 160, COOLDOWN = 320;
    private static final int[] DAMAGE = {3,5,7,10};
    private static final Map<UUID, Trap> TRAPS = new HashMap<>();

    private enum Hit { BOLT, WELL, SHELL, PURPLE }
    private record Mark(LivingEntity target, TimeEchoEntity echo, EnumSet<Hit> hits) {}
    private static final class Trap {
        final ServerPlayerEntity caster;
        final ServerWorld world;
        final boolean powered;
        TimeCrystalEntity crystal;
        Vec3d center;
        final Map<UUID,Mark> marks = new LinkedHashMap<>();
        final int[] crackTicks = {-1, -1, -1};
        int age, triggered = -1, latched = -1;

        Trap(ServerPlayerEntity caster, TimeCrystalEntity crystal) {
            this.caster = caster;
            this.world = caster.getEntityWorld();
            this.crystal = crystal;
            this.powered = ShardContent.powered(crystal);
            this.center = crystal.getEntityPos();
        }
    }

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            for (var trap : List.copyOf(TRAPS.values())) tick(trap);
        });
        ServerPlayConnectionEvents.DISCONNECT.register((handler,server) -> clear(handler.player));
        ServerLivingEntityEvents.AFTER_DEATH.register((entity,source) -> clear(entity));
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            for (var trap : List.copyOf(TRAPS.values())) finish(trap);
        });
    }

    private static void clear(LivingEntity entity) {
        for (var trap : List.copyOf(TRAPS.values())) {
            if (trap.caster == entity) finish(trap);
            else {
                Mark mark = trap.marks.get(entity.getUuid());
                if (mark != null && mark.target == entity) release(trap,mark);
            }
        }
    }

    private static boolean valid(Trap t) {
        return TrickCombat.active(t.caster,t.world,WizardAffinity.SPACE) && WandLoadouts.get(t.caster).contains(ID)
                && t.world.isChunkLoaded(BlockPos.ofFloored(t.center)) && t.caster.squaredDistanceTo(t.center) <= 48*48
                && GuardianArenaManager.canTeleport(t.caster,t.world,t.center);
    }

    public static void cast(ServerPlayerEntity p) {
        if (!TrickCombat.ready(p,ID)) return;
        var w = p.getEntityWorld();
        var old = TRAPS.get(p.getUuid());
        if (old != null) {
            if (old.caster != p || !valid(old) || old.latched < 0 || old.marks.isEmpty()
                    || !AbstractWandItem.tryStartCooldown(w,p,p.getMainHandStack(),ID,0)) return;
            var marks = List.copyOf(old.marks.values());
            // Remove this cast before dealing damage. A kill can synchronously end another trap.
            TRAPS.remove(p.getUuid());
            TrickCombat.hud(p,ID,"",0);
            WandLoadouts.markCombat(p);
            List<BlockPos> snaps = new ArrayList<>();
            for (var mark : marks) {
                if (live(old,mark)) rewind(old,mark,snaps);
                mark.echo.discard();
            }
            return;
        }
        if (!AbstractWandItem.tryStartCooldown(w,p,p.getMainHandStack(),ID,COOLDOWN)) return;
        var crystal = new TimeCrystalEntity(p);
        if (!ShardContent.spawnCast(crystal, p, ID)) return;
        TRAPS.put(p.getUuid(),new Trap(p,crystal));
        WandLoadouts.markCombat(p);
        w.playSound(null,p.getBlockPos(),ModSounds.SPELL_SPACE_DEJA_VU_MARK,SoundCategory.PLAYERS,.45f,1.55f);
    }

    private static void sound(Trap t, Vec3d at, float pitch) {
        t.world.playSound(null,BlockPos.ofFloored(at),ModSounds.SPELL_SPACE_DEJA_VU_MARK,
                SoundCategory.PLAYERS,1f,pitch);
    }

    private static void syncTrap(Trap t) {
        boolean alert = t.triggered >= 0;
        int phase = alert ? -(WARNING - (t.age - t.triggered)) : Math.max(0, ARM - t.age);
        BlockSpaceEvents.send(t.world,BlockSpaceEvents.TRAP,t.caster.getId(),t.center,Vec3d.ZERO,phase,t.powered);
        TrickCombat.hud(t.caster,ID,alert ? "TRIP" : phase > 0 ? "SET" : "ARMED",0);
    }

    private static void hideTrap(Trap t) {
        BlockSpaceEvents.send(t.world,BlockSpaceEvents.TRAP_END,t.caster.getId(),t.center);
    }

    private static void tick(Trap t) {
        if (t.crystal != null) {
            t.center = t.crystal.getEntityPos();
            if (t.crystal.isRemoved() || ++t.age > 60 || !valid(t)) { finish(t); return; }
            if (!t.crystal.landed()) return;
            if (!supported(t)) { finish(t); return; }
            t.crystal.discard();
            t.crystal = null;
            t.age = 0; // The full arming and dodge windows start on the ground.
            syncTrap(t);
            sound(t,t.center,.65f);
            return;
        }
        if (!valid(t)) { finish(t); return; }
        t.age++;
        if (t.latched >= 0) {
            if (t.age - t.latched >= WINDOW) { finish(t); return; }
            for (var mark : List.copyOf(t.marks.values())) if (!live(t,mark)) release(t,mark);
            if (!t.marks.isEmpty()) updateHint(t);
            return;
        }
        if ((t.triggered < 0 && t.age >= LIFE) || !supported(t)) { finish(t); return; }
        if (t.age >= ARM && t.triggered < 0 && !inside(t).isEmpty()) {
            t.triggered = t.age;
            t.world.playSound(null,BlockPos.ofFloored(t.center),ModSounds.SPELL_SPACE_DEJA_VU_ARM,SoundCategory.PLAYERS,.7f,1f);
            syncTrap(t);
        } else if (t.triggered >= 0 && t.age - t.triggered >= WARNING) {
            hideTrap(t);
            t.latched = t.age;
            for (var target : inside(t)) {
                var echo = new TimeEchoEntity(ModEntities.TIME_ECHO,t.world);
                echo.snapshot(target);
                ShardContent.power(echo, t.powered);
                if (!t.world.spawnEntity(echo)) continue;
                t.marks.put(target.getUuid(),new Mark(target,echo,EnumSet.noneOf(Hit.class)));
                if (target instanceof ServerPlayerEntity victim)
                    victim.sendMessage(Text.literal("Marked! Strike your purple afterimage to escape."),true);
            }
            if (t.marks.isEmpty()) { finish(t); return; }
            sound(t,t.center,1.35f);
            updateHint(t);
        } else if (t.age % 10 == 0) syncTrap(t);
    }

    private static boolean supported(Trap t) {
        var ray = t.world.raycast(new RaycastContext(t.center,t.center.add(0,-.10,0),
                RaycastContext.ShapeType.COLLIDER,RaycastContext.FluidHandling.ANY,t.caster));
        return ray.getType() == HitResult.Type.BLOCK && ray.getSide() == Direction.UP
                && t.world.getFluidState(ray.getBlockPos()).isEmpty();
    }

    private static Collection<LivingEntity> inside(Trap t) {
        Vec3d c = t.center;
        double radius = cornerDistance(t.powered);
        Box area = new Box(c.x,c.y-.20,c.z,c.x,c.y+1.25,c.z).expand(radius,0,radius);
        var targets = new LinkedHashSet<LivingEntity>();
        for (var body : t.world.getEntitiesByClass(LivingEntity.class,area,e -> e.isAlive() && e != t.caster)) {
            var box = body.getBoundingBox();
            double dx = Math.clamp(c.x,box.minX,box.maxX) - c.x, dz = Math.clamp(c.z,box.minZ,box.maxZ) - c.z;
            if (Math.abs(dx) + Math.abs(dz) > radius || !(SpellCombat.damageTarget(body) instanceof LivingEntity target)
                    || !eligible(t,target) || !Starlings.clear(t.world,t.caster,c.add(0,.15,0),box.getCenter())) continue;
            if (target instanceof PlayerEntity p && (StoneTricks.burrowed(p) || Starlings.hidden(p))) continue;
            targets.add(target);
        }
        return targets;
    }

    private static boolean eligible(Trap t, LivingEntity e) {
        return (e instanceof ServerPlayerEntity || e instanceof WandBoss || e instanceof HostileEntity
                || e instanceof MobEntity mob && mob.getTarget()!=null)
                && !(e instanceof StarlingEntity || e instanceof AstralDoubleEntity)
                && Starlings.enemy(t.caster,e);
    }

    private static boolean live(Trap t, Mark m) {
        return !m.echo.isRemoved() && eligible(t,m.target) && m.target.squaredDistanceTo(m.echo) <= 32*32
                && t.world.isChunkLoaded(m.echo.getBlockPos()) && t.world.isChunkLoaded(m.target.getBlockPos());
    }

    private static void updateHint(Trap t) {
        int max = 0;
        for (var mark : t.marks.values()) max = Math.max(max,mark.hits.size());
        TrickCombat.hud(t.caster,ID,"SNAP",max);
    }

    /** Only health actually lost to this caster counts. Secondary bolt splash and multi-part bosses count once. */
    static void fracture(ServerPlayerEntity caster, LivingEntity target, DamageSource source) {
        var t = TRAPS.get(caster.getUuid());
        if (t == null || t.caster != caster || t.latched < 0) return;
        var m = t.marks.get(target.getUuid());
        if (m == null || m.target != target || m.hits.size() >= 3 || !live(t,m)) return;
        Hit kind;
        Entity direct = source.getSource();
        if (direct instanceof SingularityBoltEntity bolt && !bolt.isEcho()) kind = Hit.BOLT;
        else if (direct instanceof GravityBombEntity) kind = Hit.WELL;
        else if (direct instanceof HollowPurpleOrbEntity) kind = Hit.PURPLE;
        else if (source.getName().equals(Starlings.ID)) kind = Hit.SHELL;
        else return;
        if (!m.hits.add(kind)) return;
        m.echo.setCracks(m.hits.size());
        // Splash can crack the entire diamond at once. Play each pitch once per tick.
        int level = m.hits.size() - 1;
        if (t.crackTicks[level] != t.age) {
            t.crackTicks[level] = t.age;
            sound(t,m.echo.getEntityPos(),1.1f + .25f*m.hits.size());
        }
        updateHint(t);
    }

    public static void breakLink(ServerPlayerEntity player, TimeEchoEntity echo) {
        if (!player.isAlive() || player.isSpectator() || Starlings.hidden(player) || StoneTricks.burrowed(player)
                || player.getEntityWorld() != echo.getEntityWorld() || !player.canInteractWithEntity(echo, .25)
                || !Starlings.clear(player.getEntityWorld(),player,player.getEyePos(),echo.getBoundingBox().getCenter())) return;
        for (var t : List.copyOf(TRAPS.values())) {
            var m = t.marks.get(player.getUuid());
            if (m == null || m.target != player || m.echo != echo) continue;
            release(t,m);
            player.getEntityWorld().playSound(null,echo.getBlockPos(),ModSounds.SPELL_SPACE_DEJA_VU_SHATTER,
                    SoundCategory.PLAYERS,.8f,1f);
            player.sendMessage(Text.literal("Rewind broken"),true);
            return;
        }
    }

    private static boolean safe(Trap t, LivingEntity e, Vec3d spot) {
        if (e instanceof WandBoss || e.getType() == EntityType.WITHER || e.getType() == EntityType.ENDER_DRAGON
                || e.hasVehicle() || e.hasPassengers() || e.isSleeping()
                || !GuardianArenaManager.canTeleport(t.caster,t.world,spot)) return false;
        if (e instanceof ServerPlayerEntity p && (!WandLoadouts.canCast(p) || Starlings.hidden(p)
                || StoneTricks.burrowed(p) || !GuardianArenaManager.canTeleport(p,t.world,spot))) return false;
        var body = e.getBoundingBox().offset(spot.subtract(e.getEntityPos()));
        if (!t.world.getWorldBorder().contains(body) || body.minY < t.world.getBottomY()
                || body.maxY > t.world.getTopYInclusive()+1) return false;
        for (var pos : BlockPos.iterate(BlockPos.ofFloored(body.minX,body.minY-.08,body.minZ),
                BlockPos.ofFloored(body.maxX,body.maxY,body.maxZ))) {
            if (!t.world.isChunkLoaded(pos) || !t.world.getFluidState(pos).isEmpty()) return false;
            var state = t.world.getBlockState(pos);
            if (state.isOf(Blocks.FIRE) || state.isOf(Blocks.SOUL_FIRE) || state.isOf(Blocks.POWDER_SNOW)
                    || state.isOf(Blocks.CACTUS) || state.isOf(Blocks.SWEET_BERRY_BUSH) || state.isOf(Blocks.MAGMA_BLOCK))
                return false;
        }
        return t.world.isSpaceEmpty(e,body) && AstralDoubleManager.safe(t.caster,t.world,spot);
    }

    private static void rewind(Trap t, Mark m, List<BlockPos> snaps) {
        var target = m.target;
        Vec3d from = target.getEntityPos(), anchor = m.echo.getEntityPos();
        boolean returning = safe(t,target,anchor);
        if (returning) {
            target.requestTeleport(anchor.x,anchor.y,anchor.z);
            target.setVelocity(Vec3d.ZERO);
            target.velocityModified = true;
            if (target instanceof MobEntity mob) mob.getNavigation().stop();
        }
        BlockSpaceEvents.send(t.world,BlockSpaceEvents.REWIND,target.getId(),from,target.getEntityPos(),m.hits.size(),t.powered);
        // Hitboxes at opposite tips can put the feet more than a diamond apart.
        // Anchor the shared snap at the trap, keeping distant failed rewinds local.
        BlockPos at = returning ? BlockPos.ofFloored(t.center) : target.getBlockPos();
        if (snaps.stream().noneMatch(pos -> pos.isWithinDistance(at, 2 * cornerDistance(t.powered) + 1))) {
            snaps.add(at);
            t.world.playSound(null,at,ModSounds.SPELL_SPACE_DEJA_VU_TRIGGER,SoundCategory.PLAYERS,.8f,1f);
        }
        SpellCombat.damageAndReward(target,t.world,TrickCombat.source(t.caster,ID),
                DAMAGE[m.hits.size()] * ShardRules.multiplier(t.powered),t.caster,WizardAffinity.SPACE);
    }

    private static void release(Trap t, Mark mark) {
        if (t.marks.remove(mark.target.getUuid(),mark)) mark.echo.discard();
        if (t.marks.isEmpty()) finish(t);
    }

    private static void finish(Trap t) {
        if (!TRAPS.remove(t.caster.getUuid(),t)) return;
        if (t.crystal != null) t.crystal.discard();
        else if (t.latched < 0) hideTrap(t);
        t.marks.values().forEach(mark -> mark.echo.discard());
        t.marks.clear();
        TrickCombat.hud(t.caster,ID,"",0);
    }
}
