package com.anton.elementalwands.util;

import com.anton.elementalwands.block.NatureSeedlingBlock;
import com.anton.elementalwands.data.WizardAffinity;
import com.anton.elementalwands.entity.AwakenedTreeEntity;
import com.anton.elementalwands.entity.SeedProjectileEntity;
import com.anton.elementalwands.entity.SentryBloomEntity;
import com.anton.elementalwands.shard.ShardContent;
import com.anton.elementalwands.entity.WandBoss;
import com.anton.elementalwands.network.ModNetworking;
import com.anton.elementalwands.party.WandAllies;
import com.anton.elementalwands.registry.ModSounds;
import com.anton.elementalwands.registry.ModSpellBlocks;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageType;
import net.minecraft.entity.mob.Angerable;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.Monster;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.World;

/**
 * The Nature wand's flowers. Sentry Bloom throws a bud that takes root where it lands; each flower spits a
 * small seed at an enemy every two seconds until it wilts. A flower looks at whatever its owner's
 * own Seed or Thornbite last hit (the "seed mark"), and otherwise at the nearest hostile mob,
 * and its head turns to show it.
 *
 * <p>While its owner's Full Bloom lasts (see {@link FullBloomManager}) a flower is grown: its
 * main stem rises and a smaller second head opens on a branch; the two fire in turn, each as fast as the one head did, and each at
 * its own target when there are two. A grown flower does not age.
 *
 * <p>A flower keeps a share of the health its seeds take. Its owner collects that by using the
 * flower from close up, which heals them and uses the flower up; anything else that ends the
 * flower wastes it.
 *
 * <p>A flower is never in the way. Its base is a block with no collision and its heads are
 * {@link SentryBloomEntity}s nothing can touch: nothing can stand on a flower or be lifted by it,
 * and no mob targets it. A player can aim at it and break it with one hit. It treats a boss as
 * it treats any enemy.
 */
public final class FlowerTurretManager {
    public static final int COOLDOWN = 120;
    /** Sentry Bloom's cooldown while its caster is in Full Bloom. */
    public static final int BLOOM_COOLDOWN = 60;
    public static final int MAX_FLOWERS = 3;
    public static final int LIFETIME = 480;
    public static final int FIRE_INTERVAL = 40;
    public static final double RANGE = 16;
    public static final float DAMAGE = 2.5f;
    /** The share of the health a flower's seed takes that the flower keeps for its owner. */
    public static final float BANK_SHARE = 0.2f;
    /** The most health one flower holds. */
    public static final float BANK_CAP = 8;
    /** How close a player's eyes must be to a flower to collect from it or break it with a wand click. */
    public static final double CLICK_REACH = 3;
    /** A flower spends its last two seconds wilting: head down, no more seeds. */
    public static final int WILT_TICKS = 40;
    public static final double SEED_SPEED = 1.4;
    /** How long a Seed or Thornbite hit keeps the owner's flowers on that target. */
    public static final int MARK_TICKS = 100;
    public static final RegistryKey<DamageType> DAMAGE_TYPE = RegistryKey.of(RegistryKeys.DAMAGE_TYPE,
            Identifier.of("elementalwands", "flower_seed"));

    private static final int FIRST_SHOT_DELAY = 12;
    private static final int UNFURL_TICKS = 12;
    private static final int RESCAN_TICKS = 5;
    private static final int FLOOR_SEARCH_DEPTH = 12;
    /** A flower holding health shows hearts this often. */
    private static final int HEART_TICKS = 30;
    /** The manager ends a flower itself; the block tracker's own expiry is only a safety net. */
    private static final int TRACKED_TICKS = LIFETIME + 2400;

    private static final class Flower {
        final UUID owner;
        /** A rooted flower has a position and placement. A Shoulder Bloom has a wearer instead. */
        final BlockPos pos;
        final TemporaryBlockManager.TemporaryPlacement placement;
        final ServerPlayerEntity wearer;
        final SentryBloomEntity head;
        /** The second head, while the flower is grown. */
        SentryBloomEntity twin;
        int plantTick;
        int nextShot, nextTwinShot;
        /** Health its seeds have taken for its owner, until they collect it. */
        float banked;
        Flower(UUID owner, BlockPos pos, TemporaryBlockManager.TemporaryPlacement placement, ServerPlayerEntity wearer,
               SentryBloomEntity head, int now) {
            this.owner = owner; this.pos = pos; this.placement = placement; this.head = head;
            this.wearer = wearer;
            this.plantTick = now; this.nextShot = now + FIRST_SHOT_DELAY;
        }
        Vec3d base() { return wearer == null ? Vec3d.ofBottomCenter(pos) : head.pivot().add(0, -.6, 0); }
        boolean present(ServerWorld world) {
            return !head.isRemoved() && (wearer == null ? TemporaryBlockManager.owns(world, placement, pos)
                    : world.getPlayerByUuid(owner) instanceof ServerPlayerEntity caster
                    && NatureTricks.validWearer(caster, wearer, world));
        }
    }

    private record Mark(UUID target, int until) {}

    private static final Map<RegistryKey<World>, List<Flower>> FLOWERS = new HashMap<>();
    private static final Map<UUID, Mark> MARKS = new HashMap<>();

    private FlowerTurretManager() {}

    public static void init() {
        ServerTickEvents.END_WORLD_TICK.register(FlowerTurretManager::tickWorld);
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> { FLOWERS.clear(); MARKS.clear(); });
    }

    /**
     * Where a bud that came down in this cell takes root: on the ground there, or on the first
     * ground below it. Null when there is none in reach or something already grows on it.
     */
    public static BlockPos rootSpot(ServerWorld world, BlockPos from) {
        for (int down = 0; down <= FLOOR_SEARCH_DEPTH; down++) {
            BlockPos floor = from.down(down);
            if (!hasFloorTop(world, floor)) continue;
            return canHold(world.getBlockState(floor.up())) ? floor.up() : null;
        }
        return null;
    }

    /** Plants a flower for the caster, replacing their oldest when they already keep the limit. */
    public static boolean plant(ServerWorld world, PlayerEntity caster, BlockPos pos) {
        return plant(world, caster, pos, false);
    }

    public static boolean plant(ServerWorld world, PlayerEntity caster, BlockPos pos, boolean powered) {
        var placement = TemporaryBlockManager.placeTrackedTemporaryBlocks(world, List.of(pos),
                ModSpellBlocks.NATURE_SEEDLING.getDefaultState(), TRACKED_TICKS,
                FlowerTurretManager::canHold, caster.getUuid());
        if (placement.placedCount() == 0) return false;
        Vec3d at = Vec3d.ofBottomCenter(pos);
        SentryBloomEntity head = spawnHead(world, at);
        if (head == null) {
            TemporaryBlockManager.restoreTemporaryBlocks(world, placement);
            return false;
        }
        ShardContent.power(head, powered);
        add(world, new Flower(caster.getUuid(), pos.toImmutable(), placement, null, head, world.getServer().getTicks()));
        return true;
    }

    private static void add(ServerWorld world, Flower flower) {
        List<Flower> all = FLOWERS.computeIfAbsent(world.getRegistryKey(), k -> new ArrayList<>());
        // Insertion order, not growth age: Full Bloom pauses growth clocks.
        if (count(world, flower.owner) >= MAX_FLOWERS) {
            Flower oldest = all.stream().filter(f -> f.owner.equals(flower.owner)).findFirst().orElseThrow();
            wilt(world, oldest);
            all.remove(oldest);
        }
        all.add(flower);
        world.playSound(null, flower.head.getBlockPos(),
                flower.wearer == null ? ModSounds.SPELL_NATURE_SENTRY_BLOOM_PLANT : ModSounds.SPELL_NATURE_SHOULDER_BLOOM_PLANT,
                SoundCategory.PLAYERS, .8f, 1f);
        BlockNatureEvents.send(world, BlockNatureEvents.PLANT, flower.base(), flower.head);
    }

    private static Flower shoulder(ServerPlayerEntity caster) {
        for (Flower f : FLOWERS.getOrDefault(caster.getEntityWorld().getRegistryKey(), List.of()))
            if (f.wearer != null && f.owner.equals(caster.getUuid())) return f;
        return null;
    }

    static SentryBloomEntity shoulderHead(ServerPlayerEntity caster) {
        Flower f = shoulder(caster);
        return f == null ? null : f.head;
    }

    static float shoulderHealth(ServerPlayerEntity caster) {
        Flower f = shoulder(caster);
        return f == null ? 0 : f.banked;
    }

    static void castShoulder(ServerPlayerEntity caster, ServerPlayerEntity wearer) {
        ServerWorld world = caster.getEntityWorld();
        Flower current = shoulder(caster);
        if (current != null) {
            if (!current.present(world)) { end(world, current); return; }
            if (current.banked <= 0) { caster.sendMessage(Text.literal("This flower holds no health yet."), true); return; }
            if (current.wearer.getHealth() >= current.wearer.getMaxHealth()) {
                caster.sendMessage(Text.literal("The wearer is at full health."), true);
                return;
            }
            if (NatureTricks.start(caster, NatureTricks.SHOULDER, 0))
                drink(world, caster, current.wearer, current);
            return;
        }
        if (!NatureTricks.validWearer(caster, wearer, world)) return;
        for (Flower f : FLOWERS.getOrDefault(world.getRegistryKey(), List.of())) if (f.wearer == wearer) {
            caster.sendMessage(Text.literal("That shoulder already has a flower."), true);
            return;
        }
        if (!NatureTricks.start(caster, NatureTricks.SHOULDER, NatureTricks.SHOULDER_COOLDOWN)) return;
        SentryBloomEntity head = spawnHead(world, wearer.getEyePos());
        if (head == null) return;
        ShardContent.power(head, ShardContent.spend(caster, NatureTricks.SHOULDER));
        head.rideShoulder(wearer, false);
        add(world, new Flower(caster.getUuid(), null, null, wearer, head, world.getServer().getTicks()));
        TrickCombat.hud(caster, NatureTricks.SHOULDER, "GROW", 0);
    }

    /** Consume exactly one live bank. A direct aim at someone else's plant never spends our shoulder. */
    record Thorns(Vec3d origin, float banked) {}
    static Thorns spend(ServerPlayerEntity caster) {
        ServerWorld world = caster.getEntityWorld();
        Flower f = aimed(world, caster, RANGE);
        if (f == null) f = shoulder(caster);
        if (f == null || !f.owner.equals(caster.getUuid()) || !f.present(world) || f.banked <= 0) {
            caster.sendMessage(Text.literal("Use a flower of yours with stored health."), true);
            return null;
        }
        if (!NatureTricks.start(caster, NatureTricks.OVERRIPE, NatureTricks.OVERRIPE_COOLDOWN)) return null;
        Thorns burst = new Thorns(f.head.pivot(), f.banked);
        end(world, f);
        return burst;
    }

    private static SentryBloomEntity spawnHead(ServerWorld world, Vec3d at) {
        SentryBloomEntity head = new SentryBloomEntity(com.anton.elementalwands.registry.ModEntities.SENTRY_BLOOM, world);
        head.setPosition(at);
        return world.spawnEntity(head) ? head : null;
    }

    public static int count(ServerWorld world, UUID owner) {
        return (int) FLOWERS.getOrDefault(world.getRegistryKey(), List.of()).stream()
                .filter(f -> f.owner.equals(owner)).count();
    }

    private static Flower at(ServerWorld world, BlockPos pos) {
        for (Flower flower : FLOWERS.getOrDefault(world.getRegistryKey(), List.of())) if (flower.pos != null && flower.pos.equals(pos)) return flower;
        return null;
    }

    /** The turning head of the flower planted here, or null. */
    public static SentryBloomEntity headAt(ServerWorld world, BlockPos pos) {
        Flower flower = at(world, pos);
        return flower == null ? null : flower.head;
    }

    /** The second head of a grown flower planted here, or null. */
    public static SentryBloomEntity twinAt(ServerWorld world, BlockPos pos) {
        Flower flower = at(world, pos);
        return flower == null ? null : flower.twin;
    }

    /** The health the flower planted here holds for its owner. */
    public static float banked(ServerWorld world, BlockPos pos) {
        Flower flower = at(world, pos);
        return flower == null ? 0 : flower.banked;
    }

    /** A seed this flower spat took health: the flower keeps a share of it for its owner, up to its cap. */
    public static void bank(ServerWorld world, BlockPos pos, Entity owner, float healthDamage) {
        Flower flower = pos == null ? null : at(world, pos);
        deposit(world, flower, owner, healthDamage);
    }

    public static void bankShot(ServerWorld world, UUID id, Entity owner, float healthDamage) {
        for (Flower flower : FLOWERS.getOrDefault(world.getRegistryKey(), List.of())) if (flower.head.getUuid().equals(id)) {
            deposit(world, flower, owner, healthDamage);
            return;
        }
    }

    private static void deposit(ServerWorld world, Flower flower, Entity owner, float healthDamage) {
        if (flower == null || owner == null || !flower.owner.equals(owner.getUuid()) || !(healthDamage > 0)) return;
        flower.banked = Math.min(BANK_CAP * ShardContent.power(flower.head), flower.banked + healthDamage * BANK_SHARE);
        if (flower.wearer != null && world.getPlayerByUuid(flower.owner) instanceof ServerPlayerEntity caster)
            TrickCombat.hud(caster, NatureTricks.SHOULDER, "DRINK", (int) Math.ceil(flower.banked));
    }

    /** The flower this player is aiming at from within reach, or null. */
    private static Flower aimed(ServerWorld world, PlayerEntity player, double reach) {
        Vec3d eye = player.getEyePos();
        BlockHitResult hit = world.raycast(new RaycastContext(eye, eye.add(player.getRotationVec(1.0f).multiply(reach)),
                RaycastContext.ShapeType.OUTLINE, RaycastContext.FluidHandling.NONE, player));
        return hit.getType() == HitResult.Type.BLOCK && world.getBlockState(hit.getBlockPos()).isOf(ModSpellBlocks.NATURE_SEEDLING)
                ? at(world, hit.getBlockPos()) : null;
    }

    /**
     * A wand click on a flower from close up breaks it, whoever planted it. What it held is
     * wasted. Returns whether the click was spent on a flower.
     */
    public static boolean tryBreakAimed(ServerPlayerEntity player) {
        ServerWorld world = player.getEntityWorld();
        Flower flower = aimed(world, player, CLICK_REACH);
        if (flower == null) {
            Vec3d eye = player.getEyePos(), end = eye.add(player.getRotationVec(1).multiply(CLICK_REACH));
            return cutShoulders(player, eye, end, 0);
        }
        end(world, flower);
        return true;
    }

    /** Only the actual heads are vulnerable. Neither protects its wearer from the attack. */
    public static boolean cutShoulders(ServerPlayerEntity attacker, Vec3d from, Vec3d to, double radius) {
        ServerWorld world = attacker.getEntityWorld();
        List<Flower> all = FLOWERS.get(world.getRegistryKey());
        if (all == null) return false;
        boolean cut = false;
        for (Iterator<Flower> it = all.iterator(); it.hasNext();) {
            Flower f = it.next();
            if (f.wearer == null || !f.present(world)
                    || WandAllies.protectedFrom(attacker, f.wearer)
                    || WandAllies.protectedFrom(attacker, world.getPlayerByUuid(f.owner))) continue;
            if (!clips(attacker, from, to, radius, f.head)
                    && (f.twin == null || !clips(attacker, from, to, radius, f.twin))) continue;
            it.remove();
            wilt(world, f);
            cut = true;
        }
        if (all.isEmpty()) FLOWERS.remove(world.getRegistryKey());
        return cut;
    }

    private static boolean clips(ServerPlayerEntity caster, Vec3d from, Vec3d to, double radius, SentryBloomEntity head) {
        Box bounds = headBox(head);
        Vec3d line = to.subtract(from);
        double t = line.lengthSquared() < 1e-8 ? 0 : Math.clamp(head.pivot().subtract(from).dotProduct(line) / line.lengthSquared(), 0, 1);
        Vec3d nearest = from.lerp(to, t);
        if (!bounds.contains(from) && bounds.raycast(from, to).isEmpty() && bounds.squaredMagnitude(nearest) > radius * radius) return false;
        return caster.getEntityWorld().raycast(new RaycastContext(from, head.pivot(),
                RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, caster)).getType() == HitResult.Type.MISS;
    }

    /**
     * A wand click on the player's own flower from close up collects what it holds. Returns
     * whether the click was spent on the flower, which it is even when there was nothing to take.
     */
    public static boolean tryCollectAimed(ServerPlayerEntity player) {
        ServerWorld world = player.getEntityWorld();
        Flower flower = aimed(world, player, CLICK_REACH);
        if (!canCollect(world, player, flower)) return false;
        collect(world, player, flower);
        return true;
    }

    /** The same collection for an owner who uses the flower's block with something other than a wand in hand. */
    public static boolean collectAt(ServerWorld world, ServerPlayerEntity player, BlockPos pos) {
        Flower flower = at(world, pos);
        if (!canCollect(world, player, flower)
                || player.getEyePos().squaredDistanceTo(Vec3d.ofCenter(pos)) > (CLICK_REACH + 0.5) * (CLICK_REACH + 0.5)) return false;
        collect(world, player, flower);
        return true;
    }

    /** A broken plant may still be in the manager until its next tick. Its healing is already gone. */
    private static boolean canCollect(ServerWorld world, ServerPlayerEntity player, Flower flower) {
        return flower != null && flower.owner.equals(player.getUuid()) && player.getEntityWorld() == world
                && player.isAlive() && !player.isSpectator() && flower.present(world);
    }

    /** The owner takes what the flower holds: it heals them and uses the flower up. */
    private static void collect(ServerWorld world, ServerPlayerEntity player, Flower flower) {
        if (flower.banked <= 0) { player.sendMessage(Text.literal("This flower holds no health yet."), true); return; }
        if (player.getHealth() >= player.getMaxHealth()) { player.sendMessage(Text.literal("You are at full health."), true); return; }
        drink(world, player, player, flower);
    }

    private static void drink(ServerWorld world, ServerPlayerEntity caster, ServerPlayerEntity wearer, Flower flower) {
        SpellCombat.heal(wearer, flower.banked, caster, WizardAffinity.NATURE);
        world.playSound(null, wearer.getBlockPos(), ModSounds.SPELL_NATURE_SENTRY_BLOOM_COLLECT,
                SoundCategory.PLAYERS, .85f, 1f);
        BlockNatureEvents.send(world, BlockNatureEvents.HEAL, wearer.getId(), wearer.getEntityPos(), Vec3d.ZERO, 0);
        Vec3d at = flower.base();
        world.spawnParticles(ParticleTypes.HEART, at.x, at.y + 0.9, at.z, hearts(flower), 0.25, 0.2, 0.25, 0.02);
        end(world, flower);
    }

    private static int hearts(Flower flower) {
        return Math.max(1, Math.round(flower.banked / 2));
    }

    /** A damaging attack can wilt a deployed flower without targeting its cosmetic entities. */
    static void hitByBoss(ServerWorld world, LivingEntity boss, java.util.function.Predicate<Box> contact) {
        List<Flower> flowers = FLOWERS.get(world.getRegistryKey());
        if (flowers == null) return;
        for (Iterator<Flower> it = flowers.iterator(); it.hasNext();) {
            Flower flower = it.next();
            if (!flower.present(world)) continue;
            // The outline follows the growing stem. Full Bloom's two heads extend beyond
            // its block. Either head belongs to the same plant and bank of healing.
            Box stem = flower.wearer != null ? headBox(flower.head)
                    : world.getBlockState(flower.pos).getOutlineShape(world, flower.pos).getBoundingBox().offset(flower.pos);
            if (!contact.test(stem) && (flower.twin == null ||
                    (!contact.test(headBox(flower.head)) && !contact.test(headBox(flower.twin))))) continue;
            if (!(world.getPlayerByUuid(flower.owner) instanceof ServerPlayerEntity owner)
                    || !BossSummons.vulnerable(boss, owner)) continue;
            it.remove();
            wilt(world, flower);
        }
        if (flowers.isEmpty()) FLOWERS.remove(world.getRegistryKey());
    }

    private static Box headBox(SentryBloomEntity head) {
        double size = .75 * head.scale();
        return Box.of(head.pivot(), size, size, size);
    }

    /** Ends a flower from outside the world tick. */
    private static void end(ServerWorld world, Flower flower) {
        List<Flower> flowers = FLOWERS.get(world.getRegistryKey());
        if (flowers == null || !flowers.remove(flower)) return;
        wilt(world, flower);
        if (flowers.isEmpty()) FLOWERS.remove(world.getRegistryKey());
    }

    public static List<BlockPos> positions(ServerWorld world, UUID owner) {
        return FLOWERS.getOrDefault(world.getRegistryKey(), List.of()).stream()
                .filter(f -> f.pos != null && f.owner.equals(owner)).map(f -> f.pos).toList();
    }

    /** The owner's own hit marks its target: their flowers turn to it for the next few seconds. */
    public static void mark(Entity owner, Entity hit) {
        Entity target = SpellCombat.damageTarget(hit);
        if (!(owner instanceof ServerPlayerEntity player) || !(target instanceof LivingEntity living)
                || !living.isAlive() || living instanceof AwakenedTreeEntity) return;
        MARKS.put(player.getUuid(), new Mark(living.getUuid(), player.getEntityWorld().getServer().getTicks() + MARK_TICKS));
        ModNetworking.syncSeedMark(player, living.getId(), MARK_TICKS);
    }

    /** The entity this owner's flowers are told to shoot, or null. */
    public static LivingEntity marked(ServerWorld world, UUID owner) {
        Mark mark = MARKS.get(owner);
        if (mark == null || mark.until <= world.getServer().getTicks()) return null;
        return world.getEntity(mark.target) instanceof LivingEntity living && living.isAlive() ? living : null;
    }

    /** What a flower shoots unprompted, and what its seeds may strike on the way to a target. */
    public static boolean hostile(Entity entity, Entity owner) {
        if (!(SpellCombat.damageTarget(entity) instanceof LivingEntity living) || !living.isAlive()
                || living.isSpectator() || living.isInvulnerable() || living instanceof AwakenedTreeEntity
                || WandAllies.protectedFrom(owner, living)) return false;
        if (living instanceof WandBoss boss) return !(owner instanceof ServerPlayerEntity player) || boss.eligible(player);
        if (!(living instanceof Monster)) return false;
        // A neutral monster (an enderman, a zombified piglin) is left alone until it picks a fight.
        return !(living instanceof Angerable) || living instanceof MobEntity mob && mob.getTarget() != null;
    }

    private static void tickWorld(ServerWorld world) {
        int now = world.getServer().getTicks();
        MARKS.values().removeIf(mark -> mark.until <= now);
        List<Flower> flowers = FLOWERS.get(world.getRegistryKey());
        if (flowers == null) return;
        for (Iterator<Flower> it = flowers.iterator(); it.hasNext();) {
            Flower flower = it.next();
            if (flower.pos != null && !world.isChunkLoaded(flower.pos)) continue;
            PlayerEntity owner = world.getPlayerByUuid(flower.owner);
            boolean blooming = owner != null && FullBloomManager.blooming(owner);
            // A flower in Full Bloom does not age once it has unfurled.
            if (blooming && now - flower.plantTick > UNFURL_TICKS) flower.plantTick++;
            int age = now - flower.plantTick;
            if (!flower.present(world) || age >= LIFETIME
                    || owner == null || !owner.isAlive() || owner.isSpectator()) {
                wilt(world, flower);
                it.remove();
                continue;
            }
            // It unfurls over its first moments, then holds full bloom.
            int stage = Math.min(3, age / 4);
            boolean grown = blooming && stage == 3;
            if (grown != (flower.twin != null)) { if (grown) grow(world, flower, now); else shrink(world, flower); }
            grown = flower.twin != null;
            if (flower.wearer != null) {
                flower.head.setPosition(flower.head.shoulder(flower.wearer, 1));
                if (flower.twin != null) flower.twin.setPosition(flower.twin.shoulder(flower.wearer, 1));
            } else {
                BlockState state = world.getBlockState(flower.pos);
                if (state.get(NatureSeedlingBlock.STAGE) != stage || state.get(NatureSeedlingBlock.GROWN) != grown)
                    TemporaryBlockManager.updateTemporaryBlock(world, flower.placement, flower.pos,
                            state.with(NatureSeedlingBlock.STAGE, stage).with(NatureSeedlingBlock.GROWN, grown), Block.NOTIFY_ALL);
            }
            // A flower holding health shows it: more hearts as it fills.
            int phase = now + (flower.pos == null ? flower.head.getId() : flower.pos.hashCode());
            if (flower.banked > 0 && Math.floorMod(phase, HEART_TICKS) == 0) {
                Vec3d at = flower.base().add(0, grown && flower.wearer == null ? 2 : 1.2, 0);
                world.spawnParticles(ParticleTypes.HEART, at.x, at.y, at.z, hearts(flower), 0.2, 0.1, 0.2, 0);
            }
            if (age >= LIFETIME - WILT_TICKS) {
                if (!flower.head.wilting()) { flower.head.aim(null); flower.head.wilt(); }
                continue;
            }
            // The heads follow their targets between shots, so anyone can see what they are about to shoot.
            boolean ready = now >= flower.nextShot, twinReady = flower.twin != null && now >= flower.nextTwinShot;
            if (!ready && !twinReady && Math.floorMod(phase, RESCAN_TICKS) != 0) continue;
            List<LivingEntity> targets = flower.wearer == null ? targetsFrom(world, owner, flower.pos)
                    : markedFrom(world, owner, flower.head);
            LivingEntity first = targets.isEmpty() ? null : targets.get(0);
            flower.head.aim(first);
            if (ready) {
                if (first == null) flower.nextShot = now + RESCAN_TICKS;
                else { fire(world, flower, flower.head, owner, first); flower.nextShot = now + FIRE_INTERVAL; }
            }
            if (flower.twin == null) continue;
            // The second head takes a second enemy when there is one, and shares the first when there is not.
            List<LivingEntity> twinTargets = flower.wearer == null ? targets : markedFrom(world, owner, flower.twin);
            LivingEntity second = twinTargets.isEmpty() ? null : twinTargets.get(Math.min(1, twinTargets.size() - 1));
            flower.twin.aim(second);
            if (twinReady) {
                if (second == null) flower.nextTwinShot = now + RESCAN_TICKS;
                else { fire(world, flower, flower.twin, owner, second); flower.nextTwinShot = now + FIRE_INTERVAL; }
            }
        }
        if (flowers.isEmpty()) FLOWERS.remove(world.getRegistryKey());
    }

    /** The flower grows: the first head rises on a taller stem, and a smaller second head opens on a branch off it, firing half a beat later. */
    private static void grow(ServerWorld world, Flower flower, int now) {
        Vec3d at = flower.base();
        flower.twin = spawnHead(world, at);
        if (flower.twin == null) return;
        ShardContent.power(flower.twin, ShardContent.powered(flower.head));
        if (flower.wearer != null) flower.twin.rideShoulder(flower.wearer, true);
        else {
            flower.head.mount(SentryBloomEntity.MAIN_STEM_TOP, SentryBloomEntity.MAIN_SCALE);
            flower.twin.mount(SentryBloomEntity.BRANCH_TOP, SentryBloomEntity.BRANCH_SCALE);
        }
        flower.nextTwinShot = Math.max(now, flower.nextShot) + FIRE_INTERVAL / 2;
        BlockNatureEvents.send(world, BlockNatureEvents.GROW, at, flower.head);
        world.playSound(null, flower.head.getBlockPos(), ModSounds.SPELL_NATURE_SENTRY_BLOOM_GROW, SoundCategory.PLAYERS, 0.8f, 1.0f);
    }

    private static void shrink(ServerWorld world, Flower flower) {
        flower.twin.discard();
        flower.twin = null;
        if (flower.wearer == null) flower.head.mountSingle();
        Vec3d at = flower.base();
        BlockNatureEvents.send(world, BlockNatureEvents.SHRINK, at, flower.head);
    }

    /** What a flower of this owner planted here would shoot now: the marked enemy if it can, else the nearest monster. */
    public static LivingEntity targetFrom(ServerWorld world, PlayerEntity owner, BlockPos pos) {
        List<LivingEntity> targets = targetsFrom(world, owner, pos);
        return targets.isEmpty() ? null : targets.get(0);
    }

    /**
     * Every enemy a flower planted here could shoot, in the order it would choose them: the
     * owner's marked enemy first, then monsters from nearest to farthest. Sight lines and range
     * are measured from the top of the stem.
     */
    public static List<LivingEntity> targetsFrom(ServerWorld world, PlayerEntity owner, BlockPos pos) {
        Vec3d eye = Vec3d.ofBottomCenter(pos).add(0, SentryBloomEntity.PIVOT_HEIGHT, 0);
        List<LivingEntity> targets = new ArrayList<>(world.getEntitiesByClass(LivingEntity.class,
                new Box(pos).expand(RANGE), e -> hostile(e, owner) && reaches(world, owner, eye, e)));
        targets.sort(Comparator.comparingDouble(e -> e.squaredDistanceTo(eye)));
        LivingEntity marked = marked(world, owner.getUuid());
        if (marked != null && !WandAllies.protectedFrom(owner, marked) && reaches(world, owner, eye, marked)) {
            targets.remove(marked);
            targets.add(0, marked);
        }
        return targets;
    }

    private static Vec3d aimPoint(Entity target) {
        return target.getBoundingBox().getCenter();
    }

    /** A carried flower only attacks the caster's mark, never a target chosen by proximity. */
    private static List<LivingEntity> markedFrom(ServerWorld world, PlayerEntity owner, SentryBloomEntity head) {
        LivingEntity target = marked(world, owner.getUuid());
        if (target == null || target.isSpectator() || target.isInvulnerable() || WandAllies.protectedFrom(owner, target)
                || target instanceof WandBoss boss && owner instanceof ServerPlayerEntity p && !boss.eligible(p)
                || !reaches(world, owner, head.pivot(), target)) return List.of();
        return List.of(target);
    }

    private static boolean reaches(ServerWorld world, PlayerEntity owner, Vec3d eye, LivingEntity target) {
        Vec3d aim = aimPoint(target);
        if (aim.squaredDistanceTo(eye) > RANGE * RANGE) return false;
        return world.raycast(new RaycastContext(eye, aim, RaycastContext.ShapeType.COLLIDER,
                RaycastContext.FluidHandling.NONE, owner)).getType() == HitResult.Type.MISS;
    }

    private static void fire(ServerWorld world, Flower flower, SentryBloomEntity head, PlayerEntity owner, LivingEntity target) {
        Vec3d pivot = head.pivot();
        Vec3d aim = aimPoint(target);
        // Lead a moving target by its travel time; a seed flies straight. Measured from where the
        // target actually went this tick: a held or knocked-back mob keeps a velocity it is not moving at.
        Vec3d drift = new Vec3d(target.getX() - target.lastX, 0, target.getZ() - target.lastZ)
                .multiply(aim.distanceTo(pivot) / SEED_SPEED);
        Vec3d direction = aim.add(drift).subtract(pivot);
        if (direction.lengthSquared() < 1.0e-4) direction = new Vec3d(0, 1, 0);
        direction = direction.normalize();
        // The seed leaves the mouth of the turned head, not the middle of the stem.
        boolean powered = ShardContent.powered(head);
        double offset = SentryBloomEntity.MUZZLE_OFFSET * head.scale();
        // A larger jaw must not throw through the nearest wall or start its shot behind a point-blank target.
        if (powered) offset = Math.min(offset, .5 * aim.distanceTo(pivot));
        Vec3d muzzle = pivot.add(direction.multiply(offset));
        if (powered && world.raycast(new RaycastContext(pivot, muzzle, RaycastContext.ShapeType.COLLIDER,
                RaycastContext.FluidHandling.NONE, owner)).getType() != HitResult.Type.MISS) muzzle = pivot;
        var seed = new SeedProjectileEntity(world, owner, muzzle, direction.multiply(SEED_SPEED), target);
        seed.firedBy(flower.head);
        ShardContent.power(seed, powered);
        if (!world.spawnEntity(seed)) return;
        head.fired();
        // The spit: pollen and a petal or two thrown up from the mouth.
        BlockNatureEvents.send(world, BlockNatureEvents.castKind(BlockNatureEvents.SHOT, powered),
                head.getId(), muzzle, direction, head.scale());
        world.playSound(null, head.getBlockPos(), ModSounds.SPELL_NATURE_SENTRY_BLOOM_SHOT, SoundCategory.PLAYERS, 0.35f, 1.0f);
    }

    private static void wilt(ServerWorld world, Flower flower) {
        if (flower.placement != null) TemporaryBlockManager.restoreTemporaryBlocks(world, flower.placement);
        if (flower.wearer != null) {
            var caster = world.getServer().getPlayerManager().getPlayer(flower.owner);
            if (caster != null && (caster.getEntityWorld() == world || shoulder(caster) == null))
                TrickCombat.hud(caster, NatureTricks.SHOULDER, "", 0);
        }
        flower.head.discard();
        if (flower.twin != null) flower.twin.discard();
        Vec3d at = flower.base();
        BlockNatureEvents.send(world, BlockNatureEvents.WILT, at, flower.head);
        world.playSound(null, flower.head.getBlockPos(), ModSounds.SPELL_NATURE_SENTRY_BLOOM_WILT, SoundCategory.PLAYERS, 0.6f, 1.0f);
    }

    private static boolean canHold(BlockState state) {
        return (state.isAir() || state.isReplaceable()) && state.getFluidState().isEmpty()
                && !ModSpellBlocks.isNatureGrowth(state);
    }

    /** A full cube or any block with a flat solid top (a path, farmland, a slab). */
    private static boolean hasFloorTop(ServerWorld world, BlockPos pos) {
        BlockState state = world.getBlockState(pos);
        if (state.isAir() || !state.getFluidState().isEmpty() || ModSpellBlocks.isNatureGrowth(state)) return false;
        return state.isSolidBlock(world, pos) || state.isSideSolidFullSquare(world, pos, Direction.UP);
    }
}
