package com.anton.elementalwands.util;

import com.anton.elementalwands.data.EWAttachments;
import com.anton.elementalwands.data.WizardAffinity;
import com.anton.elementalwands.entity.StarlingEntity;
import com.anton.elementalwands.entity.WandBoss;
import com.anton.elementalwands.item.AbstractWandItem;
import com.anton.elementalwands.party.WandAllies;
import com.anton.elementalwands.registry.ModEntities;
import java.util.*;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.*;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.registry.tag.DamageTypeTags;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.ActionResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.*;
import net.minecraft.world.RaycastContext;

/** Shell Game keeps the original Starlings ID. Normal player movement steers the real star. */
public final class Starlings {
    private Starlings() {}
    public static final String ID = "starlings";
    private static final int LIFE = 80, COOLDOWN = 280;
    private static final double RADIUS = 2.75;
    private static final Map<UUID, Game> GAMES = new HashMap<>();
    // A single area attack can visit both a star and its wearer, in either order.
    private static final Map<ServerPlayerEntity, Long> BROKEN = new WeakHashMap<>();

    private static final class Game {
        final ServerPlayerEntity player;
        final ServerWorld world;
        final List<StarlingEntity> stars = new ArrayList<>(4);
        final List<Decoy> decoys = new ArrayList<>(3);
        StarlingEntity real;
        Vec3d last;
        int age;

        Game(ServerPlayerEntity player) {
            this.player = player;
            world = player.getEntityWorld();
            last = player.getEntityPos();
        }

        Vec3d center() {
            return player.getEntityPos().add(0, player.getHeight() * .56 + .08 * Math.sin(age * .25), 0);
        }

        boolean valid() {
            return !real.isRemoved() && TrickCombat.active(player, world, WizardAffinity.SPACE)
                    && !player.hasVehicle() && !player.isSleeping() && !player.isGliding()
                    && player.squaredDistanceTo(last) <= 16 && WandLoadouts.get(player).contains(ID);
        }

        void tick() {
            if (!valid()) { end(this, false); return; }
            if (++age >= LIFE) { end(this, true); return; }
            real.moveCentre(center());
            last = player.getEntityPos();
            for (var fake : decoys) if (!fake.star.isRemoved()) fake.tick(this);
            TrickCombat.hud(player, ID, "POP", (LIFE - age + 19) / 20);
        }
    }

    /** Changing arcs, short straight runs and turns off walls, without pathing through cover. */
    private static final class Decoy {
        final StarlingEntity star;
        double angle, turn, speed;
        int change;

        Decoy(StarlingEntity star, double angle) {
            this.star = star;
            this.angle = angle;
        }

        void tick(Game game) {
            var rng = star.getRandom();
            Vec3d from = star.getBoundingBox().getCenter();
            if (--change <= 0) {
                turn = (rng.nextDouble() - .5) * .20;
                speed = .16 + .11 * rng.nextDouble();
                change = 9 + rng.nextInt(12);
                Vec3d back = game.center().subtract(from);
                if (back.horizontalLengthSquared() > 36)
                    angle = Math.atan2(back.z, back.x) + rng.nextDouble() - .5;
            }
            angle += turn;
            double bob = .06 * Math.sin(game.age * .22 + star.getId());
            Vec3d delta = new Vec3d(speed * Math.cos(angle),
                    Math.clamp((game.center().y - from.y) * .1 + bob, -.16, .16), speed * Math.sin(angle));
            Vec3d to = from.add(delta);
            var box = star.getBoundingBox().offset(delta);
            if (!game.world.isChunkLoaded(BlockPos.ofFloored(to)) || !game.world.getWorldBorder().contains(box)) {
                shatter(game.world, star);
            } else if (game.world.getBlockCollisions(star, box).iterator().hasNext() || !clear(game.world,star,from,to)) {
                angle += Math.PI * (.7 + .6 * rng.nextDouble());
                change = 0;
            } else star.moveCentre(to);
        }
    }

    public static boolean hidden(PlayerEntity player) {
        if (player.getEntityWorld().isClient()) {
            var hints = player.getAttached(EWAttachments.SPELL_HINTS);
            return hints != null && hints.contains(ID);
        }
        Game game = GAMES.get(player.getUuid());
        return game != null && game.player == player && game.world == player.getEntityWorld();
    }

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            for (Game game : List.copyOf(GAMES.values())) game.tick();
            BROKEN.entrySet().removeIf(e -> e.getKey().getEntityWorld().getTime() != e.getValue());
        });
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> cancel(handler.player));
        ServerLivingEntityEvents.AFTER_DEATH.register((e, source) -> { if (e instanceof ServerPlayerEntity p) cancel(p); });
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            for (Game game : List.copyOf(GAMES.values())) end(game, false);
            BROKEN.clear();
        });
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((e, source, amount) -> {
            if (!(e instanceof ServerPlayerEntity p) || amount <= 0 || source.isIn(DamageTypeTags.BYPASSES_INVULNERABILITY)
                    || !(source.getAttacker() instanceof LivingEntity attacker) || attacker == p) return true;
            if (BROKEN.getOrDefault(p, -1L) == p.getEntityWorld().getTime()) return false;
            Game game = GAMES.get(p.getUuid());
            if (game == null || game.player != p || !hidden(p)) return true;
            // Boss areas can hit the player directly. Melee and projectile rays test the four star bodies.
            if (attacker instanceof WandBoss && BossSummons.vulnerable(attacker,p)) shatter(game.world, game.real);
            return false;
        });
        AttackEntityCallback.EVENT.register((p,w,hand,e,hit) -> action(p));
        AttackBlockCallback.EVENT.register((p,w,hand,pos,side) -> action(p));
        UseBlockCallback.EVENT.register((p,w,hand,hit) -> action(p));
        UseEntityCallback.EVENT.register((p,w,hand,e,hit) -> action(p));
        UseItemCallback.EVENT.register((p,w,hand) -> action(p));
    }

    private static ActionResult action(PlayerEntity p) { return hidden(p) ? ActionResult.FAIL : ActionResult.PASS; }

    private static void cancel(ServerPlayerEntity p) {
        Game game = GAMES.get(p.getUuid());
        if (game != null && game.player == p) end(game,false);
        BROKEN.remove(p);
    }

    public static void cast(ServerPlayerEntity p) {
        if (!TrickCombat.ready(p, ID)) return;
        var world = p.getEntityWorld();
        Game game = GAMES.get(p.getUuid());
        if (game != null) {
            if (game.player == p && game.valid() && AbstractWandItem.tryStartCooldown(world,p,p.getMainHandStack(),ID,0))
                end(game,true);
            return;
        }
        if (p.hasVehicle() || p.isGliding() || p.isSleeping() || p.isUsingItem()
                || !AbstractWandItem.tryStartCooldown(world,p,p.getMainHandStack(),ID,COOLDOWN)) return;
        game = new Game(p);
        int real = p.getRandom().nextInt(4);
        double start = p.getRandom().nextDouble() * Math.PI * 2;
        for (int i = 0; i < 4; i++) {
            var star = new StarlingEntity(ModEntities.STARLING,world);
            star.launch(p,game.center());
            if (!world.spawnEntity(star)) {
                game.stars.forEach(Entity::discard);
                return;
            }
            game.stars.add(star);
            if (i == real) game.real = star;
            else game.decoys.add(new Decoy(star, start + game.decoys.size() * Math.PI * 2 / 3));
        }
        GAMES.put(p.getUuid(),game);
        WandLoadouts.markCombat(p);
        TrickCombat.hud(p,ID,"POP",4);
        world.playSound(null,p.getBlockPos(),SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME,SoundCategory.PLAYERS,.9f,.8f);
    }

    static boolean clear(ServerWorld w, Entity viewer, Vec3d from, Vec3d to) {
        return w.raycast(new RaycastContext(from,to,RaycastContext.ShapeType.COLLIDER,
                RaycastContext.FluidHandling.NONE,viewer)).getType() == HitResult.Type.MISS;
    }

    static boolean enemy(ServerPlayerEntity p, LivingEntity body) {
        Entity target = SpellCombat.damageTarget(body);
        return body.isAlive() && !body.isRemoved() && !body.isSpectator() && !(body instanceof ArmorStandEntity)
                && body.getEntityWorld() == p.getEntityWorld() && !WandAllies.protectedFrom(p,target)
                && (!(target instanceof ServerPlayerEntity other) || (!other.isCreative() && WandLoadouts.canCast(other)))
                && (!(target instanceof WandBoss boss) || boss.eligible(p));
    }

    private static void end(Game game, boolean pop) {
        if (!GAMES.remove(game.player.getUuid(), game)) return;
        var p = game.player;
        var world = game.world;
        TrickCombat.hud(p,ID,"",0);
        for (var star : game.stars) if (!star.isRemoved()) vanish(world,star);
        if (!pop) return;
        Vec3d center = game.center();
        WandLoadouts.markCombat(p);
        BlockSpaceEvents.send(world,BlockSpaceEvents.SHELL_POP,p.getId(),center);
        world.playSound(null,p.getBlockPos(),SoundEvents.ENTITY_GENERIC_EXPLODE.value(),SoundCategory.PLAYERS,.55f,1.75f);
        var seen = new HashSet<Entity>();
        for (var body : world.getEntitiesByClass(LivingEntity.class,new Box(center,center).expand(RADIUS),
                e -> enemy(p,e))) {
            var target = SpellCombat.damageTarget(body);
            if (body.getBoundingBox().squaredMagnitude(center) > RADIUS * RADIUS
                    || !clear(world,p,center,body.getBoundingBox().getCenter()) || !seen.add(target)) continue;
            SpellCombat.damageAndReward(target,world,TrickCombat.source(p,ID),4,p,WizardAffinity.SPACE);
        }
    }

    private static void vanish(ServerWorld w, StarlingEntity star) {
        Vec3d at = star.getBoundingBox().getCenter();
        star.discard();
        BlockSpaceEvents.send(w,BlockSpaceEvents.STAR_BREAK,star.getId(),at);
    }

    public static void shatter(ServerWorld world, StarlingEntity star) {
        if (star.isRemoved()) return;
        var game = GAMES.get(star.ownerId());
        vanish(world,star);
        world.playSound(null,star.getBlockPos(),SoundEvents.BLOCK_AMETHYST_BLOCK_BREAK,SoundCategory.PLAYERS,.55f,1.55f);
        if (game != null && game.real == star) {
            BROKEN.put(game.player,world.getTime());
            end(game,false);
        }
    }

    static void hitByBoss(ServerWorld world, LivingEntity boss, Predicate<Box> contact) {
        for (Game game : List.copyOf(GAMES.values())) if (game.world == world && BossSummons.vulnerable(boss,game.player)) {
            for (var star : game.stars) if (!star.isRemoved() && contact.test(star.getBoundingBox())) shatter(world,star);
        }
    }
}
