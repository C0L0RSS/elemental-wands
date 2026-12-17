package com.anton.elementalwands.entity.roc;

import static com.anton.elementalwands.entity.roc.StormRocRules.*;

import com.anton.elementalwands.data.WizardAffinity;
import com.anton.elementalwands.entity.BossHealthBar;
import com.anton.elementalwands.entity.roc.StormRocBrain.SkyMove;
import com.anton.elementalwands.entity.roc.StormRocBrain.Reaches;
import com.anton.elementalwands.registry.ModSounds;
import com.anton.elementalwands.registry.ModSpellBlocks;
import com.anton.elementalwands.summit.StormSummit;
import com.anton.elementalwands.summit.StormRocEncounter;
import com.anton.elementalwands.summit.StormSummitLayout;
import com.anton.elementalwands.util.BossSummons;
import com.anton.elementalwands.util.SpellCombat;
import net.minecraft.util.math.Box;
import com.anton.elementalwands.util.TemporaryBlockManager;
import java.util.*;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.DamageUtil;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.boss.BossBar;
import net.minecraft.entity.boss.ServerBossBar;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.damage.DamageType;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.consume.UseAction;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.RaycastContext;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Difficulty;

/**
 * Telegraph -> committed hit -> opening. All encounter decisions and damage stay on the server;
 * what it chooses to do is decided in StormRocBrain.
 */
final class StormRocCombat {
    private static final RegistryKey<DamageType> DAMAGE = RegistryKey.of(RegistryKeys.DAMAGE_TYPE, Identifier.of("elementalwands", "roc_storm"));
    /** The excess of a stacked hit, already mitigated: it skips armor, enchantments, effects and difficulty. */
    private static final RegistryKey<DamageType> EXCESS = RegistryKey.of(RegistryKeys.DAMAGE_TYPE, Identifier.of("elementalwands", "roc_storm_excess"));
    private static final Identifier SLOW = Identifier.of("elementalwands", "roc_tornado_drag");
    private static final double GOLDEN_ANGLE = 2.3999632297;
    /** Chain-smash circles stay this close to the centre: a full circle and a margin inside the nearest rim. */
    private static final double SMASH_AREA = Arrays.stream(StormSummitLayout.RIM).min().orElse(54) - SMASH_RADIUS - 5;
    private static final List<String> FEET = List.of("left_foot", "right_foot");

    /** A feather in flight: where it left the wing, its whole flight from there, and the ticks that takes. */
    private record Feather(RocEffectEntity effect, Vec3d from, Vec3d flight, int ticks) {
        Vec3d at(double age) { return from.add(flight.multiply(Math.clamp(age / ticks, 0, 1))); }
    }

    private static final class Tornado {
        final RocEffectEntity effect;
        double heading;
        /** After turning off the rim or a neighbour it wanders a moment before it hunts again. */
        long detour;
        Tornado(RocEffectEntity effect, double heading) { this.effect = effect; this.heading = heading; }
    }

    /** angle: where around the funnel the player was caught, which the whirl starts from. */
    private record Caught(Tornado tornado, long at, double angle) {}

    /** The costliest Roc hit a player took in the current stacking window, after mitigation, and when the window opened. */
    private record Recent(long at, float cost) {}

    private record Threat(double amount, long at) {
        double decayed(long time) { return amount * Math.pow(.5, (time - at) / (double) THREAT_HALF_LIFE); }
    }

    private final StormRocEntity boss;
    private final Set<UUID> roster = new LinkedHashSet<>();
    private final Map<UUID, Threat> threat = new HashMap<>();
    private final Map<UUID, Vec3d> previous = new HashMap<>(), motion = new HashMap<>();
    private final Map<UUID, Long> immunity = new HashMap<>(), footHurt = new HashMap<>(), cawAt = new HashMap<>();
    /**
     * What it has read of each challenger: when it last attacked them, when they last dashed or
     * blinked, when it last shoved them (a shove is not a dash), and for how many ticks they have
     * stood still or kept their distance in the brawl.
     */
    private final Map<UUID, Long> lastTargeted = new HashMap<>(), dashedAt = new HashMap<>(), shovedAt = new HashMap<>();
    private final Map<UUID, Integer> stillFor = new HashMap<>(), awayFor = new HashMap<>();
    /** Challengers its current attack has hurt, for the fight log. */
    private final Set<String> struck = new LinkedHashSet<>();
    private final StormRocFightLog log = new StormRocFightLog();
    /** Players a tornado has thrown, until they come down: the throw's own hit is their fall. */
    private final Map<UUID, Long> thrown = new HashMap<>();
    private final Map<UUID, Recent> recent = new HashMap<>();
    private final Map<UUID, Caught> caught = new HashMap<>();
    private final Set<UUID> slowed = new HashSet<>();
    private final List<Tornado> tornadoes = new ArrayList<>();
    /** The flyby's line, in the order its lightning reaches its stretches. */
    private final List<RocEffectEntity> lane = new ArrayList<>();
    private final List<Feather> feathers = new ArrayList<>();
    /** Whom its current attack from the air has hit: a flyby and a swoop hit each challenger once. */
    private Set<UUID> skyHits = new HashSet<>();
    private final List<RocEffectEntity> effects = new ArrayList<>();
    private Set<UUID> actionHits = new HashSet<>();
    private final Vec3d[] lastFeet = new Vec3d[FEET.size()];
    private final ServerBossBar bar = new ServerBossBar(Text.translatable("entity.elementalwands.storm_roc"), BossBar.Color.YELLOW, BossBar.Style.PROGRESS);
    private BlockPos centre = BlockPos.ORIGIN;
    private Stage stage = Stage.IDLE;
    private Action action, last, before;
    private long since, nextAction, actionAt, restAt, nextDistant, nextStampede, rangedAt;
    private Vec3d from = Vec3d.ZERO, to = Vec3d.ZERO, mark = Vec3d.ZERO, aim = Vec3d.ZERO, cue = Vec3d.ZERO;
    /** Attacks made in the string it is in. */
    private int chain;
    /**
     * The sky stretch: when it touched down on this spire, the attack from the air it is making
     * (null on its spire) and since when, the spire it came from, how many it has left to make and
     * has made this stretch, and what it made last and before in this fight.
     */
    private SkyMove sky, lastSky, beforeSky;
    private long visitAt, skyAt;
    private int cameFrom = -1, skyLeft, skyMade, laneFired;
    /** Its gale left it hovering: it comes down from there, with no spire under it to crouch on. */
    private boolean aloft;
    /**
     * The flyby in progress: its heading, how far along its line the rock begins, and how long it
     * crouches and flies the line. The swoop shares its heading once its aim has locked.
     */
    private Vec3d passFrom = Vec3d.ZERO, passDir = Vec3d.ZERO;
    private double passIn;
    private int passPush, passRun;
    private float passYaw;
    /** Its climb onto a spire after an attack from the air: since when (-1: not yet), for how long, and the way it faced as it began. */
    private long climbAt = -1;
    private int climbTicks;
    private float climbYaw;
    /**
     * The swoop in progress: when its aim locked (-1: still turning after its prey), where it glides
     * from and how far to its aim, the heights it glides between, and where its talons were last tick.
     */
    private long swoopAt = -1;
    private Vec3d swoopFrom = Vec3d.ZERO, talonsAt;
    private double swoopFar, swoopLow, swoopHigh;
    /** The gale in progress: where it hovers, and since when (-1: still gliding down to it). */
    private Vec3d hover = Vec3d.ZERO;
    private long galeAt = -1;
    /** The volley's arc: the bearing from the centre it starts at, how far round it sweeps (radians), and its spire's distance. */
    private double arcFrom, arcSweep, arcRadius;
    /** Its way onto the spire it is flying to; null when it flies straight (up into the charge). */
    private RocApproach route;
    private UUID target, rangedBy;
    private float floor, startYaw, landingYaw;
    private int perch, round, selection, sinceMove, smash;
    /** Ticks it has spent in its perched idle, which resumes on each spire so every visit shows more of it. */
    private long idle;
    /** Ticks it has spent in its brawl guard, which resumes after each blow so every pause shows a different beat. */
    private long guard;
    private long smashAt;
    /**
     * The Thunder Charge in progress: the tick its skid began (-1 while it runs), whether it has
     * locked its line and how far it still runs once it has, whether it wants to skid at the next
     * stride boundary, and where and which way the skid slides.
     */
    private int stampedeStop = -1;
    private double stampedeLeft;
    private boolean stampedeLocked, stampedeEnding;
    private Vec3d skidFrom = Vec3d.ZERO, skidHeading = Vec3d.ZERO;
    private boolean review, phasePending, two, defeated, marked;
    private RocEffectEntity marker;
    /** The storm's presence at the summit's centre, which every challenger's client tracks. */
    private RocEffectEntity storm;

    StormRocCombat(StormRocEntity boss) { this.boss = boss; }

    Stage stage() { return stage; }
    boolean phaseTwo() { return two; }
    boolean defeated() { return defeated; }
    boolean active() { return stage != Stage.IDLE && stage != Stage.COMPLETE; }
    boolean participant(UUID id) { return roster.contains(id); }
    void removeParticipant(UUID id) {
        roster.remove(id); caught.remove(id); thrown.remove(id); immunity.remove(id); clearSlow(id);
        for (var map : List.of(lastTargeted, dashedAt, shovedAt, stillFor, awayFor)) map.remove(id);
    }
    StormRocFightLog log() { return log; }
    float healthFloor() { return Math.max(phaseHealth(), floor); }

    String status() {
        return "Storm Roc phase " + (two ? 2 : 1) + ": " + stage.name().toLowerCase(Locale.ROOT) + (action == null ? "" : " / " + action.name().toLowerCase(Locale.ROOT))
                + ", health " + Math.round(boss.getHealth()) + "/" + Math.round(boss.getMaxHealth())
                + ", tornadoes " + tornadoes.size() + ", fighters " + roster.size();
    }

    void start(BlockPos centre, List<ServerPlayerEntity> players) {
        cancel();
        this.centre = centre.toImmutable();
        for (var p : players) roster.add(p.getUuid());
        int health = health(Math.max(1, players.size()));
        boss.getAttributeInstance(EntityAttributes.MAX_HEALTH).setBaseValue(health);
        boss.setHealth(health);
        floor = health * (float) (1 - LANDING_SHARE);
        phasePending = false;
        review = false;
        two = false;
        defeated = false;
        boss.charged(false);
        round = 0;
        perch = 0;
        selection = 0;
        sinceMove = 0;
        last = before = null;
        chain = 0;
        cameFrom = -1;
        sky = lastSky = beforeSky = null;
        aloft = false;
        nextStampede = 0;
        nextDistant = now() + DISTANT_EVERY;
        boss.setPosition(perch(0));
        boss.face(center());
        log.begin(now(), players.size(), " on " + world().getDifficulty().asString() + ", " + health + " health");
        enter(Stage.SUMMON, "summon");
    }

    void cancel() {
        log.finish(boss, "the fight was called off or lost");
        clearHazards();
        for (var map : List.of(lastTargeted, dashedAt, shovedAt, stillFor, awayFor)) map.clear();
        sky = null;
        aloft = false;
        footHurt.clear();
        cawAt.clear();
        recent.clear();
        roster.clear();
        threat.clear();
        previous.clear();
        motion.clear();
        immunity.clear();
        rangedBy = null;
        bar.clearPlayers();
        if (storm != null) storm.discard();
        storm = null;
        stage = Stage.IDLE;
        action = null;
        marker = null;
        review = false;
    }

    private void clearHazards() {
        for (var e : effects) e.discard();
        effects.clear();
        lane.clear();
        feathers.clear();
        tornadoes.clear();
        caught.clear();
        thrown.clear();
        for (UUID id : new HashSet<>(slowed)) clearSlow(id);
    }

    /** The arena goes quiet before the storm: everything but the permanent tornadoes clears. */
    private void calm() {
        for (var e : lane) e.discard();
        for (var f : feathers) f.effect.discard();
        if (marker != null) marker.discard();
        lane.clear();
        feathers.clear();
        marker = null;
    }

    void damaged(ServerPlayerEntity player, float amount) {
        long now = now();
        Threat before = threat.get(player.getUuid());
        threat.put(player.getUuid(), new Threat((before == null ? 0 : before.decayed(now)) + amount, now));
        if (horizontal(player.getEntityPos(), boss.getEntityPos()) > RANGED_DISTANCE) {
            rangedBy = player.getUuid();
            rangedAt = now;
        }
        log.bossHit(now, player, amount);
        if (!two && atPhaseGate()) phasePending = true;
    }

    void tick(ServerWorld world) {
        if (!active()) return;
        List<ServerPlayerEntity> players = players();
        if (players.isEmpty()) { cancel(); return; }
        // Phase two's last gate is its death, earned by the hit that reached it: it resolves
        // before any hazard this tick could still wipe the challengers.
        if (two && atPhaseGate()) { defeat(); return; }
        trackPlayers(players);
        if (boss.poseName().equals("perched")) idle++;
        if (boss.poseName().equals("hunched")) guard++;
        // Distant cosmetic bolts can be outside entity-ticking chunks; their owner still
        // expires them on schedule instead of letting an unticked flash repeat forever.
        effects.removeIf(e -> {
            if (!e.isRemoved() && e.effectTicks(0) > e.duration()) e.discard();
            return e.isRemoved();
        });
        if (!review && !two && stage != Stage.SUMMON && boss.getHealth() <= boss.getMaxHealth() * .75f && tornadoes.size() < 2)
            tornado(center().add(19, 0, -12), TORNADO_FORM);
        tickLane(players);
        tickFeathers(players);
        tickTornadoes(players);
        caw(players);
        if (stage == Stage.STUCK || stage == Stage.BRAWL) groundSpells();
        if (!review) distant();
        // A hazard may have killed a challenger this tick: nothing below weighs or attacks them.
        // With nobody left, the next tick calls the fight off.
        players = players();
        if (players.isEmpty()) return;
        // Phase one's gate is the last landing's floor, so the brawl's own check takes off there:
        // hurting it in the air never skips that landing.
        long t = now() - since;
        switch (stage) {
            case SUMMON -> tickSummon(t);
            case AIR -> tickAir(players, t);
            case DIVE -> tickDive(players, t);
            case SMASH -> tickSmash(players, t);
            case STUCK -> {
                stomps(players, true);
                if (t >= STUCK_TICKS) {
                    enter(Stage.BRAWL, "hunched");
                    restAt = now();
                    nextAction = now() + 12;
                    chain = 0;
                }
            }
            case BRAWL -> {
                if (boss.getHealth() <= floor + .01f) { takeoff(); break; }
                if (action != null) tickAction(players);
                else if (!review) rest(players);
                stomps(players, false);
            }
            case TAKEOFF -> tickTakeoff(players, t);
            case CHARGE -> tickCharge(t);
            default -> {}
        }
    }

    private void trackPlayers(List<ServerPlayerEntity> players) {
        BossHealthBar.update(bar, boss, players, p -> StormRocEncounter.spectatorViewer(boss, p));
        for (var p : players) {
            UUID id = p.getUuid();
            Vec3d before = previous.put(id, p.getEntityPos());
            Vec3d delta = before == null ? Vec3d.ZERO : flat(p.getEntityPos().subtract(before));
            // Leads follow running, not a blink or a throw: a jump of more than .6 blocks in a tick
            // is a dash it remembers, unless the Roc's own shove caused it.
            boolean burst = delta.lengthSquared() > .36;
            if (burst && now() - shovedAt.getOrDefault(id, -1000L) > 30 && !caught.containsKey(id) && !thrown.containsKey(id)) dashedAt.put(id, now());
            // Smoothed over a few ticks, so one stutter step does not swing an aim.
            motion.put(id, burst ? Vec3d.ZERO : motion.getOrDefault(id, Vec3d.ZERO).multiply(.5).add(delta.multiply(.5)));
            stillFor.put(id, delta.lengthSquared() < STILL_SPEED * STILL_SPEED ? stillFor.getOrDefault(id, 0) + 1 : 0);
            boolean away = stage == Stage.BRAWL && horizontal(p.getEntityPos(), boss.getEntityPos()) > RANGED_DISTANCE;
            awayFor.put(id, away ? awayFor.getOrDefault(id, 0) + 1 : 0);
        }
    }

    // ------------------------------------------------------------------ stages

    private void enter(Stage stage, String pose) {
        if (stage != this.stage) log.stage(now(), (two ? "phase two " : "") + stage.name().toLowerCase(Locale.ROOT));
        this.stage = stage;
        since = now();
        action = null;
        if (pose.equals("hunched")) guard();
        else boss.pose(pose);
        Arrays.fill(lastFeet, null);
    }

    /**
     * The fight's opening, on its home spire: it screams a bolt up into the clouds, the storm strikes
     * the summit and the first tornado touches down there as it beats the wind at it; then, back on
     * its perch, it gathers itself and dives.
     */
    private void tickSummon(long t) {
        if (t == SUMMON_SCREAM) {
            effect(RocEffectEntity.Kind.CALL_BOLT, boss.socket("beak"), 0, 0, 12);
            sound(boss.getEntityPos(), ModSounds.ENTITY_STORM_ROC_VOICE_CAW, SPIRE_CALL_VOLUME, 0.9f);
        }
        // Where challengers just landed at the arrival, facing its spire, see it touch down: a little
        // left of the spire and well clear of it.
        if (t == SUMMON_CALL) {
            Vec3d spot = tornado(center().add(-12, 0, 0), TORNADO_FORM).getEntityPos();
            effect(RocEffectEntity.Kind.DISTANT_BOLT, spot, StormSummit.CAP_Y + 2 - spot.y, 0, 6);
            thunder(spot, 1.5f, .8f);
        }
        if (t >= SUMMON_TICKS) air(false);
    }

    /** landing: it arrives on its spire from a flight, rather than starting the fight there. */
    private void air(boolean landing) {
        boolean flaring = boss.poseName().equals("land");
        long flare = boss.poseStart();
        enter(Stage.AIR, "land");
        // Its landing began on the way in: it carries on rather than starting again.
        if (landing && flaring) boss.pose("land", flare);
        if (!landing) perched();
        visitAt = now();
        sky = null;
        aloft = false;
        skyMade = 0;
        skyLeft = StormRocBrain.skyMoves(round, two, world().getDifficulty());
    }

    /**
     * The sky stretch. On its spire it settles from its landing, then attacks from the air: a
     * flyby, a talon swoop or a feather volley, each of which carries it to another spire, or last
     * of all its wing gale, which leaves it hovering. With no attack left to make it comes down:
     * the dive, or phase two's chain smash. As the fight opens it has none to make and dives at once.
     */
    private void tickAir(List<ServerPlayerEntity> players, long t) {
        if (sky == null) {
            if (now() - visitAt < SKY_AT) return;
            if (skyLeft > 0) beginSky(players);
            if (sky == null) descend(players);
            return;
        }
        if (climbAt >= 0) {
            // Its swoop's clip ends in the flight's glide, which carries on up onto the spire.
            if (sky == SkyMove.SWOOP && now() - swoopAt == SWOOP_TICKS) boss.pose("flight");
            tickClimb();
            return;
        }
        switch (sky) {
            case FLYBY -> tickPass();
            case SWOOP -> tickSwoop(players);
            case GALE -> tickGale(players);
            case VOLLEY -> tickVolley(players);
        }
    }

    /** It comes down onto its challengers. */
    private void descend(List<ServerPlayerEntity> players) {
        if (two) chain();
        else dive(chooseLanding(players));
    }

    /** It chooses its next attack from the air and begins it; one it has no room for is passed over. */
    private void beginSky(List<ServerPlayerEntity> players) {
        var weights = StormRocBrain.skyWeights(lastSky, beforeSky, skyMade > 0, skyLeft == 1, two);
        while (!weights.isEmpty()) {
            SkyMove chosen = StormRocBrain.pick(weights, boss.getRandom()::nextDouble);
            if (beginSky(chosen, players)) return;
            weights.remove(chosen);
        }
        skyLeft = 0;
    }

    private boolean beginSky(SkyMove move, List<ServerPlayerEntity> players) {
        skyHits = new HashSet<>();
        climbAt = -1;
        boolean begun = switch (move) {
            case FLYBY -> beginPass(players);
            case SWOOP -> beginSwoop(players);
            case GALE -> beginGale();
            case VOLLEY -> beginVolley(players);
        };
        if (!begun) return false;
        sky = move;
        skyAt = now();
        skyLeft = Math.max(0, skyLeft - 1);
        skyMade++;
        beforeSky = lastSky;
        lastSky = move;
        boss.pose("spire_flight");
        return true;
    }

    /** It touches down on its spire, facing the summit. */
    private void arrive() {
        boss.setPosition(perch(perch));
        boss.face(center());
        boss.lookAt(null);
        visitAt = now();
        sky = null;
    }

    private void perched() { boss.pose("perched", now() - idle); }

    private void guard() { boss.pose("hunched", now() - guard); }

    private Vec3d centroid(List<ServerPlayerEntity> players) {
        Vec3d sum = Vec3d.ZERO;
        for (var p : players) sum = sum.add(p.getEntityPos());
        return sum.multiply(1.0 / players.size());
    }

    private static float yawOf(Vec3d direction) { return (float) Math.toDegrees(Math.atan2(-direction.x, direction.z)); }

    // ------------------------------------------------------------------ the flyby

    /**
     * It turns onto a line from its spire through one challenger and flies it low across the whole
     * summit to the spire beyond, lightning from its bill walking the line ahead of it. The line is
     * marked whole, thinly, as it leaves its spire and never moves; false if it has no line to fly.
     */
    private boolean beginPass(List<ServerPlayerEntity> players) {
        var p = focus(players, null);
        Vec3d start = boss.getEntityPos(), through = null, dir = null;
        double in = 0, out = 0;
        // Through its challenger wherever they stand on the rock; if that line only clips the
        // summit's edge, through a point nearer the middle instead.
        for (double within : new double[] {AIM_WITHIN, 30}) {
            through = clamp(onFloor(led(p, LANE_WARNING)), within);
            dir = flat(through.subtract(start));
            if (dir.lengthSquared() < 1) return false;
            dir = dir.normalize();
            // Along its line the rock runs from where it crosses the rim on its way in to where it
            // crosses it on its way out.
            double reach = horizontal(through, start);
            in = out = reach;
            while (in > 1 && StormSummit.beyondRim(centre, start.add(dir.multiply(in - 1))) < -2) in--;
            while (out < reach + 150 && StormSummit.beyondRim(centre, start.add(dir.multiply(out + 1))) < -2) out++;
            if (out - in >= 30) break;
        }
        int dest = StormRocBrain.across(perch, through.x - center().x, through.z - center().z, dir.x, dir.z);
        if (dest < 0 || out - in < 30) return false;
        passFrom = start;
        passDir = dir;
        passIn = in;
        passYaw = yawOf(dir);
        // Its first stretch never warns for less than LANE_WARNING: it crouches longer if it must.
        double first = in + LANE_RADIUS;
        passPush = SPIRE_PUSH + Math.max(0, LANE_WARNING - SPIRE_PUSH - StormRocBrain.passTick(first - PASS_FRONT));
        passRun = StormRocBrain.passTick(out + 8);
        lane.clear();
        laneFired = 0;
        for (double s = first; s <= out - 1; s += LANE_SPACING) {
            int fire = passPush + StormRocBrain.passTick(s - PASS_FRONT);
            // Its direction goes with its spawn, as its aim: an entity's yaw reaches clients a tick late.
            var e = RocEffectEntity.spawn(boss, RocEffectEntity.Kind.LANE, onFloor(start.add(dir.multiply(s))), LANE_RADIUS, fire, fire + 8, dir);
            effects.add(e);
            e.setYaw(passYaw);
            lane.add(e);
        }
        cameFrom = perch;
        perch = dest;
        to = perch(perch);
        sound(start, ModSounds.ENTITY_STORM_ROC_FLYBY_WARN, SPIRE_CALL_VOLUME, 1f);
        log.cast(now(), "flyby", p.getName().getString());
        return true;
    }

    /**
     * The flyby: crouched on its spire it turns onto its line; it drops to PASS_HEIGHT over the rock
     * by the rim and flies the line level, its head down on the lightning ahead of it; past the far
     * rim it climbs onto the spire beyond.
     */
    private void tickPass() {
        int t = (int) (now() - skyAt);
        if (t < passPush) {
            boss.yaw(boss.getYaw() + MathHelper.wrapDegrees(passYaw - boss.getYaw()) / Math.max(1, passPush - t));
            return;
        }
        int u = t - passPush;
        double s = StormRocBrain.passDistance(u), low = center().y + PASS_HEIGHT;
        // Down from its spire to its height over the rock by the time it reaches the line.
        double drop = smooth(Math.clamp(s / Math.max(1, passIn), 0, 1));
        Vec3d across = passFrom.add(passDir.multiply(s));
        boss.setPosition(across.x, MathHelper.lerp(drop, passFrom.y, low), across.z);
        boss.yaw(passYaw);
        if (u == 34) boss.pose("flight");
        if (u == StormRocBrain.passTick(passIn)) {
            sound(boss.getEntityPos(), ModSounds.ENTITY_STORM_ROC_WING_SWOOP, 5, 0.9f);
            // The air breaks round it as it comes in over the rim.
            airRing(boss.socket("body"), passDir, 12, 6, 14);
        }
        // Its head stays on its lightning as it walks the line; clients open its bill and light it
        // with crackles where they draw it, which its clip's bill here is not.
        if (!lane.isEmpty()) boss.lookAt(lane.getFirst());
        else boss.lookAt(null);
        if (u >= passRun) beginClimb(PASS_SPEED);
    }

    /** The line's stretches go off in turn as its lightning reaches them: everyone in one, on the rock or jumping, is hit once a flyby. */
    private void tickLane(List<ServerPlayerEntity> players) {
        for (var it = lane.iterator(); it.hasNext(); ) {
            var e = it.next();
            if (e.isRemoved()) { it.remove(); continue; }
            if (e.effectTicks(0) < e.warningTicks()) continue;
            // It is spent, though its bolt is still drawn.
            it.remove();
            sparks(e.getEntityPos().add(0, .6, 0), 12, 1.3);
            if (laneFired++ % 2 == 0) sound(e.getEntityPos(), ModSounds.ENTITY_STORM_ROC_LIGHTNING_IMPACT, 1.6f, 1.06f);
            for (var p : BossSummons.contacts(boss, players, skyHits, box -> box.minY < e.getY() + 8 && box.minY > e.getY() - 4
                    && horizontal(box.getHorizontalCenter(), e.getEntityPos()) <= e.radius() + box.getLengthX() * .5))
                if (skyHits.add(p.getUuid())) hurt(p, two ? LANE_DAMAGE_TWO : LANE_DAMAGE);
        }
    }

    /**
     * From where it is, its way up onto the spire it is bound for: out to the spire's side and
     * round onto it (see RocApproach), slowing all the way in from this many blocks a tick.
     */
    private void beginClimb(double speed) {
        from = boss.getEntityPos();
        climbYaw = boss.getYaw();
        route = RocApproach.onto(from, to, center());
        climbTicks = Math.max(40, (int) Math.ceil((route == null ? horizontal(from, to) : route.length()) * PASS_BRAKE / speed));
        climbAt = now();
    }

    private void tickClimb() {
        int w = (int) (now() - climbAt);
        double x = Math.min(1, w / (double) climbTicks), length = route == null ? horizontal(from, to) : route.length();
        double s = length * (1 - Math.pow(1 - x, PASS_BRAKE));
        Vec3d across = route == null ? from.lerp(to, s / Math.max(1e-6, length)) : route.at(s);
        double g = Math.min(1, x / (1 - LAND_LEAD / 2.0 / climbTicks)), arc = Math.sin(g * Math.PI);
        if (g > .5) arc *= arc;
        boss.setPosition(across.x, MathHelper.lerp(smooth(g), from.y, to.y) + arc * 8, across.z);
        if (route == null) turnToward(x < .65 ? to : center(), FLIGHT_TURN_RATE);
        else boss.yaw(MathHelper.lerpAngleDegrees((float) smooth(Math.min(1, w / 14.0)), climbYaw, route.yaw(s)));
        if (w == climbTicks - LAND_LEAD) boss.pose("land");
        if (w >= climbTicks) arrive();
    }

    // ------------------------------------------------------------------ the talon swoop

    /** Where its talons are in a clip, between its feet, in its model's space (which faces -Z). */
    private static Vec3d talons(String clip, double tick) {
        return StormRocPose.socket(clip, tick, "left_foot").add(StormRocPose.socket(clip, tick, "right_foot")).multiply(.5);
    }

    /**
     * It glides down from its spire at one challenger, talons out, turning after where they are
     * heading; false if they are too near its spire for it to gather itself.
     */
    private boolean beginSwoop(List<ServerPlayerEntity> players) {
        var p = focus(players, null);
        Vec3d start = boss.getEntityPos();
        aim = clamp(onFloor(led(p, 40)), AIM_WITHIN);
        if (horizontal(aim, start) < SWOOP_SPEED * SWOOP_STRIKE + 12) return false;
        target = p.getUuid();
        swoopFrom = start;
        swoopFar = horizontal(aim, start);
        swoopHigh = start.y;
        swoopAt = -1;
        // Its talons, not its body, skim the rock as it strikes.
        swoopLow = center().y + .6 - talons("swoop", SWOOP_STRIKE).y;
        talonsAt = null;
        cameFrom = perch;
        boss.lookAt(p);
        sound(start, ModSounds.ENTITY_STORM_ROC_TALONS_APPROACH, SPIRE_CALL_VOLUME, 1f);
        log.cast(now(), "talon swoop", p.getName().getString());
        return true;
    }

    private double swoopHeight(double left) {
        return MathHelper.lerp(smooth(Math.clamp((left - SWOOP_RAKE) / Math.max(1, swoopFar - SWOOP_RAKE), 0, 1)), swoopLow, swoopHigh);
    }

    /**
     * The swoop: it glides down at its prey, its aim running ahead of them and its body turning
     * after it. SWOOP_STRIKE ticks out it locks: from there it flies straight, its talons skim the
     * rock through its aim and rake anyone beside them, and it climbs away onto the spire beyond.
     */
    private void tickSwoop(List<ServerPlayerEntity> players) {
        int t = (int) (now() - skyAt);
        if (t < SPIRE_PUSH) {
            boss.yaw(boss.getYaw() + MathHelper.wrapDegrees(yawOf(flat(aim.subtract(boss.getEntityPos()))) - boss.getYaw()) / Math.max(1, SPIRE_PUSH - t));
            return;
        }
        Vec3d at = boss.getEntityPos();
        if (swoopAt < 0) {
            int u = t - SPIRE_PUSH;
            var p = player(target);
            double left = horizontal(aim, at);
            if (p != null && boss.eligible(p)) aim = clamp(onFloor(led(p, (int) Math.ceil(left / SWOOP_SPEED))), AIM_WITHIN);
            turnToward(aim, SWOOP_TURN);
            Vec3d next = at.add(forward().multiply(SWOOP_SPEED * Math.min(1, (u + 1) / (double) SWOOP_RAMP)));
            left = horizontal(aim, next);
            boss.setPosition(next.x, swoopHeight(left), next.z);
            if (u == 34) boss.pose("flight");
            // Its aim locks: a screech, and the air breaks round it as it commits.
            if (left <= SWOOP_SPEED * SWOOP_STRIKE || u > 240) {
                passDir = flat(aim.subtract(next)).lengthSquared() < 1e-4 ? forward() : flat(aim.subtract(next)).normalize();
                passYaw = yawOf(passDir);
                startYaw = boss.getYaw();
                swoopFrom = boss.getEntityPos();
                swoopHigh = swoopFrom.y;
                // Its talons reach ahead of its body: they, not it, pass through its aim as they strike.
                swoopFar = Math.max(8, left + talons("swoop", SWOOP_STRIKE).z);
                swoopAt = now();
                boss.pose("swoop");
                sound(swoopFrom, ModSounds.ENTITY_STORM_ROC_TALONS_LOCK, 5, 1f);
                sound(swoopFrom, ModSounds.ENTITY_STORM_ROC_WING_SWOOP, 5, 0.92f);
                airRing(boss.socket("body"), passDir, 10, 5, 14);
            }
            return;
        }
        int k = (int) (now() - swoopAt);
        double pace = swoopFar / SWOOP_STRIKE, s = pace * k;
        Vec3d across = swoopFrom.add(passDir.multiply(s));
        boss.setPosition(across.x, k <= SWOOP_STRIKE ? swoopHeight(swoopFar - s) : swoopLow, across.z);
        boss.yaw(MathHelper.lerpAngleDegrees((float) Math.min(1, k / 6.0), startYaw, passYaw));
        // Its talons rake everyone beside them while they skim the rock, once each.
        Vec3d talons = boss.modelToWorld(talons("swoop", k)), before = talonsAt;
        talonsAt = talons;
        if (before != null && Math.abs(s - swoopFar) <= SWOOP_RAKE)
            for (var p : BossSummons.contacts(boss, players, skyHits, box -> box.minY <= talons.y + 4 && box.maxY >= talons.y - 2
                    && distanceToSegment(box.getHorizontalCenter(), before, talons) <= SWOOP_RADIUS + box.getLengthX() * .5)) {
                if (com.anton.elementalwands.util.StoneTricks.burrowed(p) || skyHits.contains(p.getUuid()) || !hurt(p, SWOOP_DAMAGE)) continue;
                skyHits.add(p.getUuid());
                // Thrown aside, off whichever side of its path they stood on.
                double side = flat(p.getEntityPos().subtract(before)).crossProduct(passDir).y;
                pushSafe(p, Vec3d.fromPolar(0, passYaw + (side > 0 ? 90 : -90)), SWOOP_PUSH, .4);
            }
        if (k == SWOOP_STRIKE) {
            sound(talons, ModSounds.ENTITY_STORM_ROC_TALONS_RAKE, 2, 1f);
            dust(onFloor(talons), 4, 26, .5);
            airRing(onFloor(talons).add(0, 4, 0), passDir, 4.5, 10, 12);
        }
        if (s - swoopFar < SWOOP_RAKE) return;
        // Onto the spire most nearly straight ahead.
        int dest = StormRocBrain.across(perch, aim.x - center().x, aim.z - center().z, passDir.x, passDir.z);
        perch = dest < 0 ? perch : dest;
        to = perch(perch);
        beginClimb(Math.max(pace, PASS_SPEED));
    }

    // ------------------------------------------------------------------ the wing gale

    /** It glides down off its spire to hover low over the rim, where its wingbeats drive the wind across the summit. */
    private boolean beginGale() {
        Vec3d start = boss.getEntityPos(), in = flat(center().subtract(start)).normalize();
        double s = 0;
        while (s < 90 && StormSummit.beyondRim(centre, start.add(in.multiply(s))) > -GALE_INSIDE) s++;
        hover = new Vec3d(start.x + in.x * s, center().y + GALE_HEIGHT, start.z + in.z * s);
        from = start;
        galeAt = -1;
        sound(start, ModSounds.ENTITY_STORM_ROC_GALE_WARN, SPIRE_CALL_VOLUME, 1f);
        log.cast(now(), "wing gale", null);
        return true;
    }

    /**
     * The gale: over the rim it hovers, turning slowly toward its challengers, and each downstroke
     * of its wings shoves everyone in front of it across the summit. Its last beat made, it comes
     * down on them out of its hover.
     */
    private void tickGale(List<ServerPlayerEntity> players) {
        int t = (int) (now() - skyAt);
        if (t < SPIRE_PUSH) return;
        if (galeAt < 0) {
            double f = Math.min(1, (t - SPIRE_PUSH + 1) / (double) GALE_IN);
            Vec3d at = from.lerp(hover, smooth(f));
            boss.setPosition(at.x, at.y + Math.sin(f * Math.PI) * 3, at.z);
            if (f < 1) return;
            galeAt = now();
            boss.pose("gale");
            return;
        }
        int k = (int) (now() - galeAt);
        boss.setPosition(hover);
        turnToward(centroid(players), GALE_TURN);
        if (k % GALE_BEAT == GALE_GUST) gust(players);
        if (k < (two ? GALE_BEATS_TWO : GALE_BEATS) * GALE_BEAT) return;
        aloft = true;
        descend(players);
    }

    /** One downstroke: the wind throws everyone in front of it away from it, never off the edge, and rings of air race out with it. */
    private void gust(List<ServerPlayerEntity> players) {
        Vec3d wind = forward(), at = boss.getEntityPos(), right = Vec3d.fromPolar(0, boss.getYaw() + 90);
        List<String> shoved = new ArrayList<>();
        for (var p : players) {
            if (caught.containsKey(p.getUuid()) || bearing(p.getEntityPos()) > GALE_HALF || p.getY() > center().y + 20) continue;
            // Sneaking braces against it; off the rock there is nothing to hold on to.
            boolean braced = p.isSneaking() && p.isOnGround();
            pushSafe(p, wind, GALE_PUSH * (braced ? GALE_BRACE : p.isOnGround() ? 1 : GALE_AIRBORNE), braced ? .05 : .25);
            shoved.add(p.getName().getString());
        }
        // Each wing throws a ring of air down across the rock, and a wider one follows between them.
        Vec3d down = new Vec3d(wind.x, -.2, wind.z);
        for (int side = -1; side <= 1; side += 2) airRing(at.add(right.multiply(side * 8)).add(wind.multiply(4)), down, 6, 44, 22);
        airRing(at.add(wind.multiply(6)), down, 11, 56, 26);
        Vec3d floor = onFloor(at);
        for (int i = 0; i < 40; i++) {
            Vec3d from = floor.add(wind.multiply(4 + boss.getRandom().nextDouble() * 30)).add(right.multiply((boss.getRandom().nextDouble() - .5) * 36));
            world().spawnParticles(ParticleTypes.CLOUD, from.x, from.y + .3 + boss.getRandom().nextDouble() * 2, from.z, 0, wind.x, .02, wind.z, 1.1);
        }
        sound(at, ModSounds.ENTITY_STORM_ROC_GALE_BEAT, 5, 1f);
        log.note(now(), "  gust" + (shoved.isEmpty() ? " shoved nobody" : " shoved " + String.join(", ", shoved)));
    }

    // ------------------------------------------------------------------ the feather volley

    /** It leaves its spire to circle in low round the summit, bound for the spire two round on its challengers' side. */
    private boolean beginVolley(List<ServerPlayerEntity> players) {
        Vec3d start = boss.getEntityPos(), crowd = centroid(players), c = center();
        int count = StormSummitLayout.PERCHES.length;
        int dest = StormRocBrain.round(perch, horizontal(crowd, perch((perch + 1) % count)) <= horizontal(crowd, perch(Math.floorMod(perch - 1, count))));
        Vec3d end = perch(dest);
        arcFrom = Math.atan2(start.z - c.z, start.x - c.x);
        arcSweep = Math.toRadians(MathHelper.wrapDegrees(Math.toDegrees(Math.atan2(end.z - c.z, end.x - c.x) - arcFrom))) * VOLLEY_SWEEP;
        arcRadius = horizontal(start, c);
        from = start;
        cameFrom = perch;
        perch = dest;
        to = end;
        sound(start, ModSounds.ENTITY_STORM_ROC_VOLLEY_WARN, SPIRE_CALL_VOLUME, 1f);
        log.cast(now(), "feather volley", null);
        return true;
    }

    /** Where it is this many ticks into its volley's arc: in from its spire's distance and height to its circle, and round. */
    private Vec3d arc(double u) {
        double f = Math.clamp(u / VOLLEY_ARC, 0, 1), in = smooth(Math.min(1, f / .4)), a = arcFrom + arcSweep * f;
        double r = MathHelper.lerp(in, arcRadius, VOLLEY_RADIUS);
        return new Vec3d(center().x + Math.cos(a) * r, MathHelper.lerp(in, from.y, center().y + VOLLEY_HEIGHT), center().z + Math.sin(a) * r);
    }

    /**
     * The volley: it circles in low round the summit, and on each power stroke of its wings flings a
     * fan of feathers at one challenger. Then it climbs onto the spire it was circling to.
     */
    private void tickVolley(List<ServerPlayerEntity> players) {
        int t = (int) (now() - skyAt);
        float out = yawOf(arc(1).subtract(arc(0)));
        if (t < SPIRE_PUSH) {
            boss.yaw(boss.getYaw() + MathHelper.wrapDegrees(out - boss.getYaw()) / Math.max(1, SPIRE_PUSH - t));
            return;
        }
        int u = t - SPIRE_PUSH;
        // Its flight loop starts as it leaves the spire, so its power strokes fall on VOLLEY_FANS.
        if (u == 0) boss.pose("flight");
        Vec3d at = arc(u);
        boss.setPosition(at);
        boss.yaw(yawOf(arc(u + 1).subtract(at)));
        for (int fan : VOLLEY_FANS) if (u == fan) fan(players);
        if (u >= VOLLEY_ARC) beginClimb(PASS_SPEED);
    }

    /**
     * One fan: feathers off both wings at one challenger, the middle one where they are heading and
     * the rest FEATHER_LANE apart either side of it, so the answer is the gap between two.
     */
    private void fan(List<ServerPlayerEntity> players) {
        var p = players.get(Math.floorMod(selection++, players.size()));
        boss.lookAt(p);
        double speed = two ? FEATHER_SPEED_TWO : FEATHER_SPEED;
        int count = two ? FEATHERS_TWO : FEATHERS;
        Vec3d body = boss.socket("body"), right = Vec3d.fromPolar(0, boss.getYaw() + 90);
        Vec3d target = onFloor(led(p, (int) (p.getEntityPos().distanceTo(body) / speed)));
        Vec3d throwing = flat(target.subtract(body)).normalize(), across = new Vec3d(-throwing.z, 0, throwing.x);
        for (int i = 0; i < count; i++) {
            // They spread from under it like a fan, so no two feathers' ways cross: a player is
            // passed by the feathers either side of them at the same moment, never by one then another.
            double lane = i - (count - 1) / 2.0;
            Vec3d wing = body.add(across.multiply(lane * FEATHER_SPREAD));
            Vec3d flight = target.add(across.multiply(lane * FEATHER_LANE)).subtract(wing);
            // A rock in its way stops it: cover is cover. Past its aim it flies on into the ground.
            // With no rock under its aim it flies on down past the rim and is gone.
            Vec3d beyond = flight.add(flight.normalize().multiply(30));
            var hit = world().raycast(new RaycastContext(wing, wing.add(beyond), RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, boss));
            boolean sticks = hit.getType() == HitResult.Type.BLOCK;
            flight = sticks ? hit.getPos().subtract(wing) : beyond;
            int ticks = Math.max(8, (int) Math.ceil(flight.length() / speed));
            var e = RocEffectEntity.spawn(boss, RocEffectEntity.Kind.FEATHER, wing, 0, ticks, ticks + (sticks ? FEATHER_STICK : 8), flight);
            effects.add(e);
            feathers.add(new Feather(e, wing, flight, ticks));
        }
        // The stroke that threw them: a ring of air off each wing, along their way.
        Vec3d thrown = target.subtract(body).normalize();
        for (int side = -1; side <= 1; side += 2) airRing(body.add(right.multiply(side * 7)), thrown, 5, 12, 12);
        sound(body, ModSounds.ENTITY_STORM_ROC_VOLLEY_FAN, 5, 1f);
        log.cast(now(), "feather fan", p.getName().getString());
    }

    /** Feathers fly straight: each hits the first challenger it passes through, or sticks in the rock where it was thrown. */
    private static double featherContact(Box box, Vec3d a, Vec3d d) {
        Vec3d mid = box.getCenter();
        double l = d.lengthSquared(), k = l == 0 ? 0 : Math.clamp(mid.subtract(a).dotProduct(d) / l, 0, 1);
        Vec3d near = a.add(d.multiply(k));
        if (horizontal(near, mid) > FEATHER_RADIUS + box.getLengthX() * .5
                || Math.abs(near.y - mid.y) > box.getLengthY() * .5 + FEATHER_RADIUS) return Double.POSITIVE_INFINITY;
        return k;
    }

    private void tickFeathers(List<ServerPlayerEntity> players) {
        for (var it = feathers.iterator(); it.hasNext(); ) {
            var f = it.next();
            if (f.effect.isRemoved()) { it.remove(); continue; }
            double age = f.effect.effectTicks(0);
            Vec3d a = f.at(age - 1), b = f.at(age), d = b.subtract(a);
            // Of everyone its stretch this tick passes through, it reaches the foremost first.
            ServerPlayerEntity first = null;
            double firstAt = Double.MAX_VALUE;
            for (var p : players) {
                if (com.anton.elementalwands.util.StoneTricks.burrowed(p)) continue;
                double k = featherContact(p.getBoundingBox(), a, d);
                if (k < firstAt) { first = p; firstAt = k; }
            }
            // A summon on the flight path never shields the first player.
            double limit = firstAt;
            BossSummons.hit(boss, f, box -> featherContact(box, a, d) <= limit);
            boolean spent = first != null;
            if (spent && hurt(first, FEATHER_DAMAGE)) log.note(now(), "  a feather hit " + first.getName().getString());
            if (spent) {
                sound(b, ModSounds.ENTITY_STORM_ROC_VOLLEY_HIT, 1.3f, 1f);
                f.effect.discard();
                it.remove();
            } else if (age >= f.ticks) {
                it.remove();
                if (StormSummit.beyondRim(centre, b) < 0) sound(b, ModSounds.ENTITY_STORM_ROC_VOLLEY_STICK, 1.2f, 1f);
            }
        }
    }

    // ------------------------------------------------------------------ air and force

    /** A white ring of air around a direction, growing to this radius as it travels this far along it. */
    private void airRing(Vec3d at, Vec3d direction, double radius, double travel, int ticks) {
        Vec3d d = direction.lengthSquared() < 1e-6 ? new Vec3d(0, 1, 0) : direction.normalize();
        effects.add(RocEffectEntity.spawn(boss, RocEffectEntity.Kind.AIR_RING, at, radius, 0, ticks, d.multiply(Math.max(travel, .01))));
    }

    /** Dust thrown out over the rock from a point. */
    private void dust(Vec3d at, double radius, int count, double speed) {
        for (int i = 0; i < count; i++) {
            double a = boss.getRandom().nextDouble() * Math.PI * 2, r = boss.getRandom().nextDouble() * radius;
            world().spawnParticles(ParticleTypes.CLOUD, at.x + Math.cos(a) * r, at.y + .2, at.z + Math.sin(a) * r, 0, Math.cos(a) * speed, .05, Math.sin(a) * speed, 1);
        }
    }

    /**
     * A landing's force. Nothing rolls across the rock to be jumped: everyone within reach is thrown
     * back from it at once, hardest beside it and unhurt, never off the edge, and rings of air burst
     * out from it over the rock and up.
     */
    private void blast(Vec3d at, double reach, double strength) {
        sound(at, ModSounds.ENTITY_STORM_ROC_LANDING_BLAST, 2, 1f);
        for (var p : players()) {
            double d = horizontal(p.getEntityPos(), at);
            if (d > reach || caught.containsKey(p.getUuid()) || p.getY() > at.y + 14) continue;
            pushSafe(p, d < .5 ? forward() : p.getEntityPos().subtract(at), strength * (1 - .6 * d / reach), .32);
        }
        Vec3d up = new Vec3d(0, 1, 0);
        // Over head height and rising: air, not a ring on the rock to be jumped.
        airRing(at.add(0, 3, 0), up, reach * .6, 2, 12);
        airRing(at.add(0, 2.5, 0), up, reach * .35, 7, 16);
        airRing(at.add(0, 3, 0), up, reach * .18, 14, 20);
        dust(at, reach * .25, (int) (reach * 2), .6);
    }

    /**
     * It flies its route onto the next spire, facing the way it flies, and comes down facing the
     * summit. Over a flight of this many ticks it climbs in an arc and flares into its landing
     * LAND_LEAD before it arrives, settling to its spire's height halfway through the flare as it brakes.
     */
    private void fly(double f, int ticks) { fly(f, ticks, 12, false); }

    /**
     * A flight whose arc rises height blocks over the straight line. Taking off from the rock, its
     * arc eases in: its first downbeats lift it off slowly before it gathers speed. Without a route
     * it flies straight, turning toward where it is going.
     */
    private void fly(double f, int ticks, double height, boolean fromRock) {
        double g = Math.min(1, f / (1 - LAND_LEAD / 2.0 / ticks)), arc = Math.sin(g * Math.PI);
        // Past the top the arc eases down, level as it settles rather than still dropping.
        if (g > .5) arc *= arc;
        if (fromRock) arc *= smooth(Math.min(1, g / .6));
        Vec3d across = route == null ? from.lerp(to, smooth(f)) : route.at(smooth(f) * route.length());
        boss.setPosition(across.x, MathHelper.lerp(smooth(g), from.y, to.y) + arc * height, across.z);
        if (route == null) turnToward(f < .65 ? to : center(), FLIGHT_TURN_RATE);
        else if (f > 0) boss.yaw(route.yaw(smooth(f) * route.length()));
    }

    /** Before it sets off along its route, it turns onto it evenly, to face its way out as it leaves. */
    private void setOut(int ticksLeft) {
        if (route == null) {
            turnToward(to, FLIGHT_TURN_RATE);
            return;
        }
        boss.yaw(boss.getYaw() + MathHelper.wrapDegrees(route.yaw(0) - boss.getYaw()) / Math.max(1, ticksLeft));
    }

    private void tickDive(List<ServerPlayerEntity> players, long t) {
        // Out of its gale's hover it has no spire to crouch on: it beats on there, then launches.
        if (aloft && t == DIVE_PUSH) {
            boss.pose("dive", since);
            aloft = false;
        }
        // Held on its spire while it crouches, it climbs to its apex over the mark by three fifths of
        // the dive, then falls onto it.
        int top = DIVE_TICKS * 3 / 5;
        double up = Math.clamp((t - DIVE_PUSH) / (double) (top - DIVE_PUSH), 0, 1), down = Math.clamp((t - top) / (double) (DIVE_TICKS - top), 0, 1);
        Vec3d apex = mark.add(0, 64, 0);
        boss.setPosition(t < top ? from.lerp(apex, smooth(up)) : apex.lerp(to, smooth(down)));
        if (t < DIVE_TICKS) return;
        boss.setPosition(to);
        if (marker != null) marker.discard();
        for (var p : BossSummons.contacts(boss, players, box -> box.minY < mark.y + 26
                && horizontal(box.getHorizontalCenter(), mark) <= DIVE_RADIUS + box.getLengthX() * .5)) hurt(p, DIVE_DAMAGE);
        sound(mark, ModSounds.ENTITY_STORM_ROC_DIVE_IMPACT, 3, 0.91f);
        enter(Stage.STUCK, "stuck");
        blast(mark, DIVE_BLAST, DIVE_BLAST_PUSH);
    }

    private void takeoff() {
        phasePending |= !two && atPhaseGate();
        from = boss.getEntityPos();
        // Bound for the phase change, it climbs straight to where the charge holds it.
        if (phasePending) {
            to = chargePoint();
            route = null;
        } else {
            // It makes for the spire nearest its challengers, where they can see it.
            Vec3d crowd = centroid(players());
            cameFrom = perch;
            for (int i = 0; i < StormSummitLayout.PERCHES.length; i++)
                if (horizontal(crowd, perch(i)) < horizontal(crowd, perch(perch))) perch = i;
            to = perch(perch);
            route = RocApproach.onto(from, to, center());
        }
        enter(Stage.TAKEOFF, "takeoff");
    }

    private void tickTakeoff(List<ServerPlayerEntity> players, long t) {
        boolean phase = !two && (phasePending || atPhaseGate());
        // Crouched for the push, it turns onto its way out, as on a spire before the hop.
        if (t < TAKEOFF_PUSH) setOut((int) (TAKEOFF_PUSH - t));
        // Its downbeat blasts everyone away without damage as its feet leave the rock.
        if (t == TAKEOFF_PUSH) {
            sound(boss.getEntityPos(), ModSounds.ENTITY_STORM_ROC_WING_TAKEOFF, 4, 1f);
            for (var p : players)
                if (horizontal(p.getEntityPos(), boss.getEntityPos()) < 24) pushSafe(p, p.getEntityPos().subtract(boss.getEntityPos()), 1.8, .38);
            Vec3d up = new Vec3d(0, 1, 0), at = onFloor(boss.getEntityPos());
            airRing(at.add(0, 3, 0), up, 14, 2, 14);
            airRing(at.add(0, 2.5, 0), up, 8, 6, 18);
        }
        // Its first beats lift it off slowly, then it gathers speed: to its next spire over an arc,
        // or straight up into the charge.
        int travel = TAKEOFF_TICKS - TAKEOFF_PUSH;
        if (t >= TAKEOFF_PUSH) fly(Math.clamp((t - TAKEOFF_PUSH) / (double) travel, 0, 1), travel, phase ? 0 : 12, true);
        // Bound for a spire it flares into its landing on the way in; bound for the phase change it
        // flies on, before its legs would reach for a spire, with no crossfade either way.
        if (phase && t == TAKEOFF_TICKS - LAND_LEAD - LAND_REACH) boss.pose("flight");
        if (t == TAKEOFF_TICKS - LAND_LEAD && !boss.poseName().equals("flight")) boss.pose(phase ? "flight" : "land");
        if (t < TAKEOFF_TICKS) return;
        if (phase) charge();
        else {
            floor = Math.max(phaseHealth(), floor - boss.getMaxHealth() * (float) LANDING_SHARE);
            round++;
            air(true);
        }
    }

    // ------------------------------------------------------------------ phase change and defeat

    /**
     * A stand-in for the phase-change cinematic. It climbs high above the summit and the arena
     * goes quiet, the storm rolls in, a huge bolt charges it, then it lands on the tallest spire.
     */
    private void charge() {
        calm();
        phasePending = false;
        review = false;
        from = boss.getEntityPos();
        // Its takeoff already flies on in the flight loop: it carries on rather than starting again.
        boolean flying = boss.poseName().equals("flight");
        long start = boss.poseStart();
        enter(Stage.CHARGE, "flight");
        if (flying) boss.pose("flight", start);
        sound(from, ModSounds.ENTITY_STORM_ROC_VOICE_CAW, SPIRE_CALL_VOLUME, 0.87f);
    }

    /** Well below the storm's scud, where the whole summit can watch the bolt come down into it. */
    private Vec3d chargePoint() { return center().add(0, StormSummit.STORM_CEILING - StormSummit.SURFACE_Y - 40, 0); }

    private void tickCharge(long t) {
        Vec3d high = chargePoint();
        if (t <= 50) {
            boss.setPosition(from.lerp(high, smooth(t / 50.0)));
            if (horizontal(boss.getEntityPos(), high) > 2) turnToward(high, FLIGHT_TURN_RATE);
        } else if (t < CHARGE_DESCENT) {
            boss.setPosition(high.add(0, Math.sin((t - 50) * .09) * 1.2, 0));
        }
        // The client darkens the sky and rolls in the storm clouds once it is charged.
        if (t == 40) {
            boss.charged(true);
            if (storm == null || storm.isRemoved()) storm = RocEffectEntity.spawn(boss, RocEffectEntity.Kind.STORM, center(), 0, 0, Integer.MAX_VALUE);
        }
        if (t == 40 || t == 64) thunder(high, 1.2f, .55f);
        if (t == 90) {
            effect(RocEffectEntity.Kind.CHARGE_BOLT, boss.getEntityPos(), 3, 0, 26);
            sound(boss.getEntityPos(), ModSounds.ENTITY_STORM_ROC_CHARGE_BOLT, 6, 0.9f);
            thunder(boss.getEntityPos(), 2, .45f);
        }
        // Hovering, it turns onto its way down to the tallest spire, then flies it.
        if (t == CHARGE_DESCENT - 20) {
            perch = tallestPerch();
            to = perch(perch);
            route = RocApproach.onto(boss.getEntityPos(), to, center());
        }
        if (t >= CHARGE_DESCENT - 20 && t < CHARGE_DESCENT) setOut((int) (CHARGE_DESCENT - t));
        if (t == CHARGE_DESCENT) from = boss.getEntityPos();
        if (t >= CHARGE_DESCENT) fly(Math.min(1, (t - CHARGE_DESCENT) / (double) (CHARGE_TICKS - CHARGE_DESCENT)), CHARGE_TICKS - CHARGE_DESCENT);
        if (t == CHARGE_TICKS - LAND_LEAD) boss.pose("land");
        if (t >= CHARGE_TICKS) beginPhaseTwo();
    }

    private void beginPhaseTwo() {
        two = true;
        boss.charged(true);
        if (storm == null || storm.isRemoved()) storm = RocEffectEntity.spawn(boss, RocEffectEntity.Kind.STORM, center(), 0, 0, Integer.MAX_VALUE);
        floor = boss.getMaxHealth() * (float) (PHASE_GATE - LANDING_SHARE);
        round++;
        // The tornadoes swell, and a third joins them.
        for (var t : tornadoes) t.effect.resize(TORNADO_RADIUS_TWO);
        for (Vec3d seed : List.of(new Vec3d(-19, 0, 10), new Vec3d(19, 0, -12), new Vec3d(4, 0, 26)))
            if (tornadoes.size() < TORNADOES_TWO) tornado(center().add(seed), TORNADO_FORM);
        boss.setPosition(perch(perch));
        boss.face(center());
        sound(boss.getEntityPos(), ModSounds.ENTITY_STORM_ROC_CHARGE_ARRIVE, SPIRE_CALL_VOLUME, 1f);
        air(true);
    }

    /** The death and the shard reward are still to come; the encounter ends here for now. */
    private void defeat() {
        Vec3d at = boss.getEntityPos();
        clearHazards();
        bar.clearPlayers();
        if (storm != null) storm.discard();
        storm = null;
        action = null;
        defeated = true;
        stage = Stage.COMPLETE;
        log.finish(boss, "the Roc was defeated");
        thunder(at, 2, .5f);
        sound(at, ModSounds.ENTITY_STORM_ROC_VOICE_DEATH, 4, 0.86f);
    }

    /** Operators can skip straight to the phase change for playtests. */
    boolean skipToPhaseTwo() {
        if (!active() || two || stage == Stage.CHARGE) return false;
        boss.setHealth(phaseHealth());
        action = null;
        charge();
        return true;
    }

    private int tallestPerch() {
        int best = 0;
        for (int i = 1; i < StormSummitLayout.PERCHES.length; i++)
            if (StormSummitLayout.PERCHES[i][1] > StormSummitLayout.PERCHES[best][1]) best = i;
        return best;
    }

    // ------------------------------------------------------------------ the sky

    /** Bolts far off, for the storm's look: nothing falls on the summit from the sky. */
    private void distant() {
        if (now() < nextDistant) return;
        double a = boss.getRandom().nextDouble() * Math.PI * 2;
        if (two) {
            // Phase two's bolts fall from the storm ceiling into the cloud sea, with thunder.
            double r = 75 + boss.getRandom().nextDouble() * 90;
            Vec3d at = center().add(Math.cos(a) * r, StormSummitLayout.CLOUD_TOP - 1, Math.sin(a) * r);
            effect(RocEffectEntity.Kind.STORM_BOLT, at, StormSummit.STORM_CEILING - at.y, 0, 8);
            thunder(at, 1, .7f + boss.getRandom().nextFloat() * .3f);
        } else {
            // Phase one's fall from the cap cloud, out past the rim into the cloud sea below.
            Vec3d at = center().add(Math.cos(a) * (70 + boss.getRandom().nextDouble() * 35), -30, Math.sin(a) * (70 + boss.getRandom().nextDouble() * 35));
            effect(RocEffectEntity.Kind.DISTANT_BOLT, at, StormSummit.CAP_Y + 2 - at.y, 0, 6);
        }
        nextDistant = now() + (two ? DISTANT_EVERY_TWO : DISTANT_EVERY);
    }

    /** Thunder carries a couple of hundred blocks, not into the other summits' fights. */
    private void thunder(Vec3d at, float loudness, float pitch) {
        world().playSound(null, at.x, at.y, at.z, ModSounds.ENTITY_STORM_ROC_STORM_THUNDER, SoundCategory.WEATHER, 14 * loudness, pitch);
    }

    private RocEffectEntity effect(RocEffectEntity.Kind kind, Vec3d position, double radius, int warning, int duration) {
        var e = RocEffectEntity.spawn(boss, kind, position, radius, warning, duration);
        effects.add(e);
        return e;
    }

    // ------------------------------------------------------------------ tornadoes

    // Persistent drifting obstacles, never homing missiles. Immunity after a throw prevents juggling.
    /** A tornado already formed (for tests). */
    RocEffectEntity tornado(Vec3d point) { return tornado(point, 0); }

    /** A tornado that touches down from the cloud over form ticks, harmless until it has formed. */
    RocEffectEntity tornado(Vec3d point, int form) {
        Vec3d spot = clamp(point, SAFE_RADIUS);
        for (int i = 0; i < 64 && nearTornado(spot, tornadoSpacing()); i++) {
            double a = i * GOLDEN_ANGLE;
            spot = center().add(Math.cos(a) * 27, 0, Math.sin(a) * 27);
        }
        var e = effect(RocEffectEntity.Kind.TORNADO, spot, tornadoRadius(), form, Integer.MAX_VALUE);
        tornadoes.add(new Tornado(e, boss.getRandom().nextDouble() * Math.PI * 2));
        if (form > 0) sound(spot.add(0, 3, 0), ModSounds.ENTITY_STORM_ROC_TORNADO_WARN, 3, 0.88f);
        return e;
    }

    /** Still touching down: it neither moves nor pulls, catches or hurts anyone yet. */
    private static boolean forming(RocEffectEntity e) { return e.effectTicks(0) < e.warningTicks(); }

    private double tornadoRadius() { return two ? TORNADO_RADIUS_TWO : TORNADO_RADIUS; }

    /** Tornadoes keep this far apart, so their winds never merge. */
    private double tornadoSpacing() { return tornadoRadius() * 2 + 5; }

    private boolean nearTornado(Vec3d spot, double distance) {
        for (var t : tornadoes) if (horizontal(spot, t.effect.getEntityPos()) < distance) return true;
        return false;
    }

    private void tickTornadoes(List<ServerPlayerEntity> players) {
        Set<UUID> inside = new HashSet<>();
        for (var t : tornadoes) {
            if (t.effect.isRemoved() || forming(t.effect)) continue;
            // It has just touched down: its winds take hold with a gust.
            if ((int) t.effect.effectTicks(0) == t.effect.warningTicks() && t.effect.warningTicks() > 0)
                sound(t.effect.getEntityPos().add(0, 3, 0), ModSounds.ENTITY_STORM_ROC_TORNADO_LAND, 2.5f, 0.9f);
            drift(t, players);
            Vec3d core = t.effect.getEntityPos();
            double radius = t.effect.radius(), reach = radius * TORNADO_REACH;
            if (now() % TORNADO_CHIP_EVERY == 0)
                BossSummons.hit(boss, t, box -> box.minY <= center().y + 20 && horizontal(box.getHorizontalCenter(), core) <= radius);
            if (now() % 30 == t.effect.getId() % 30) sound(core.add(0, 3, 0), ModSounds.ENTITY_STORM_ROC_TORNADO_LOOP, 2.2f, 0.91f);
            for (var p : players) {
                double distance = horizontal(p.getEntityPos(), core);
                if (distance > reach || p.getY() > center().y + 20 || caught.containsKey(p.getUuid())) continue;
                boolean immune = now() < immunity.getOrDefault(p.getUuid(), 0L);
                if (distance <= radius) {
                    inside.add(p.getUuid());
                    slow(p, Math.clamp(.1 + .35 * (1 - distance / radius), .1, .45));
                    if (distance < radius * TORNADO_CATCH && !immune) {
                        caught.put(p.getUuid(), new Caught(t, now(), Math.atan2(p.getZ() - core.z, p.getX() - core.x)));
                        sound(p.getEntityPos(), ModSounds.ENTITY_STORM_ROC_TORNADO_CATCH, 1.6f, 0.92f);
                        continue;
                    }
                    if (now() % TORNADO_CHIP_EVERY == 0) hurt(p, TORNADO_CHIP);
                }
                if (immune) continue;
                // Its winds drag everyone near it inward and around it, harder the closer they are,
                // and much harder in the air, which punishes constant jumping. A walk still escapes
                // the edge of them; deep inside, only a sprint does.
                Vec3d inward = distance < 1e-3 ? Vec3d.ZERO : flat(core.subtract(p.getEntityPos())).multiply(1 / distance);
                double close = 1 - distance / reach;
                double pull = p.isOnGround() ? .018 + .05 * close : .065, swirl = p.isOnGround() ? .03 * close : .04;
                p.addVelocity(inward.x * pull + inward.z * swirl, 0, inward.z * pull - inward.x * swirl);
                p.velocityModified = true;
            }
        }
        for (UUID id : new HashSet<>(slowed)) if (!inside.contains(id)) clearSlow(id);
        tickCaught();
        // Thrown players come down without a fall: the throw's own hit already counted it.
        thrown.entrySet().removeIf(e -> {
            var p = player(e.getKey());
            if (p == null || !boss.eligible(p)) return true;
            p.fallDistance = 0;
            return now() >= e.getValue();
        });
    }

    /**
     * A quarter of a walk. In the sky stretch it turns slowly toward the nearest challenger on the
     * rock; otherwise, or after turning off the rim or a neighbour, it wanders.
     */
    private void drift(Tornado t, List<ServerPlayerEntity> players) {
        Vec3d at = t.effect.getEntityPos();
        boolean hunting = stage == Stage.AIR || stage == Stage.DIVE || stage == Stage.SMASH;
        ServerPlayerEntity prey = null;
        double nearest = Double.MAX_VALUE;
        if (hunting && now() >= t.detour)
            for (var p : players) {
                if (caught.containsKey(p.getUuid()) || p.getY() > center().y + 6) continue;
                double d = horizontal(p.getEntityPos(), at);
                if (d < nearest) { nearest = d; prey = p; }
            }
        if (prey != null && nearest > 1) {
            double wanted = Math.atan2(prey.getZ() - at.z, prey.getX() - at.x);
            t.heading += MathHelper.clamp(MathHelper.wrapDegrees(Math.toDegrees(wanted - t.heading)), -1.2f, 1.2f) * Math.PI / 180;
        } else t.heading += Math.sin(now() * .03 + t.effect.getId()) * .012;
        Vec3d next = at.add(Math.cos(t.heading) * TORNADO_SPEED, 0, Math.sin(t.heading) * TORNADO_SPEED);
        boolean blocked = horizontal(next, center()) > SAFE_RADIUS;
        // Only moves that close in on a neighbour are blocked, so tornadoes that swelled into
        // each other's space at the phase change drift apart instead of freezing.
        for (var other : tornadoes) {
            if (other == t) continue;
            double after = horizontal(next, other.effect.getEntityPos());
            if (after < tornadoSpacing() - 1 && after < horizontal(t.effect.getEntityPos(), other.effect.getEntityPos())) blocked = true;
        }
        if (blocked) {
            t.heading += 1.1;
            t.detour = now() + 30;
        } else t.effect.setPosition(next);
    }

    private void tickCaught() {
        for (var it = caught.entrySet().iterator(); it.hasNext(); ) {
            var entry = it.next();
            var p = player(entry.getKey());
            var hold = entry.getValue();
            Vec3d core = hold.tornado.effect.getEntityPos();
            if (p == null || !boss.eligible(p) || horizontal(p.getEntityPos(), core) > hold.tornado.effect.radius() * 1.5) {
                immunity.put(entry.getKey(), now() + TORNADO_IMMUNITY);
                it.remove();
                continue;
            }
            long age = now() - hold.at;
            if (age >= TORNADO_HOLD) {
                // Leave the map first: a lethal throw eliminates the player, which edits it.
                it.remove();
                immunity.put(entry.getKey(), now() + TORNADO_IMMUNITY);
                // Flung out of the top of the whirl, always toward the middle of the summit.
                hurt(p, TORNADO_DAMAGE);
                if (boss.eligible(p)) {
                    pushSafe(p, center().subtract(p.getEntityPos()), 2.2, .55);
                    thrown.put(entry.getKey(), now() + 60);
                }
                sound(p.getEntityPos(), ModSounds.ENTITY_STORM_ROC_TORNADO_FLING, 2, 0.96f);
                continue;
            }
            // Whirled up the funnel ever faster, widening with it as it climbs.
            double k = hold.tornado.effect.radius() / TORNADO_RADIUS, f = Math.min(1, age / (TORNADO_HOLD * .7));
            double lift = TORNADO_LIFT * k * smooth(f), angle = hold.angle + age * (.25 + .2 * f), r = (1 + .2 * k) * (1 + lift * .08);
            Vec3d orbit = core.add(Math.cos(angle) * r, .5 + lift, Math.sin(angle) * r);
            Vec3d v = orbit.subtract(p.getEntityPos()).multiply(.5);
            if (v.lengthSquared() > 2.25) v = v.normalize().multiply(1.5);
            p.setVelocity(v);
            p.velocityModified = true;
            p.fallDistance = 0;
            shovedAt.put(p.getUuid(), now());
        }
    }

    private void slow(ServerPlayerEntity p, double amount) {
        var attribute = p.getAttributeInstance(EntityAttributes.MOVEMENT_SPEED);
        if (attribute == null) return;
        attribute.removeModifier(SLOW);
        attribute.addTemporaryModifier(new EntityAttributeModifier(SLOW, -amount, EntityAttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        slowed.add(p.getUuid());
    }

    private void clearSlow(UUID id) {
        var p = player(id);
        var attribute = p == null ? null : p.getAttributeInstance(EntityAttributes.MOVEMENT_SPEED);
        if (attribute != null) attribute.removeModifier(SLOW);
        slowed.remove(id);
    }

    // ------------------------------------------------------------------ spires and the edge

    /**
     * A player who flies up to a spire is met with a caw that hurts and throws them toward the
     * summit, whatever the Roc is doing, so a spire is never a safe platform to shoot from.
     */
    private void caw(List<ServerPlayerEntity> players) {
        if (stage == Stage.CHARGE) return;
        for (var p : players) {
            if (p.getY() < center().y + 8 || now() < cawAt.getOrDefault(p.getUuid(), 0L)) continue;
            for (int i = 0; i < StormSummitLayout.PERCHES.length; i++) {
                if (horizontal(p.getEntityPos(), perch(i)) >= 17) continue;
                Vec3d spire = perch(i);
                BossSummons.hit(boss, box -> box.minY >= center().y + 8 && horizontal(box.getHorizontalCenter(), spire) < 17);
                hurt(p, CAW_DAMAGE);
                Vec3d v = flat(center().subtract(p.getEntityPos())).normalize().multiply(2.8);
                p.setVelocity(v.x, .55, v.z);
                p.velocityModified = true;
                shovedAt.put(p.getUuid(), now());
                cawAt.put(p.getUuid(), now() + 40);
                sound(p.getEntityPos(), ModSounds.ENTITY_STORM_ROC_SPIRE_CAW_HIT, 2, 0.9f);
                break;
            }
        }
    }

    // Every authored shove stops inside an interior margin. Voluntary movement can still fall.
    private void pushSafe(ServerPlayerEntity p, Vec3d direction, double strength, double up) {
        Vec3d d = flat(direction).normalize();
        Vec3d projected = p.getEntityPos().add(d.multiply(strength * 12));
        double radius = StormSummit.rim(projected.x - center().x, projected.z - center().z) - 9;
        Vec3d impulse = clamp(projected, radius).subtract(p.getEntityPos()).multiply(1 / 12.0, 0, 1 / 12.0);
        // A player already near the edge can only receive an inward impulse.
        if (StormSummit.beyondRim(centre, p.getEntityPos()) > -10)
            impulse = flat(center().subtract(p.getEntityPos())).normalize().multiply(Math.min(strength, 1.4));
        p.setVelocity(impulse.x, up, impulse.z);
        p.velocityModified = true;
        p.fallDistance = 0;
        shovedAt.put(p.getUuid(), now());
    }

    // ------------------------------------------------------------------ dive

    /**
     * The dive lands where its challengers are when it commits: on the one it is watching, or
     * where its circle catches more of them. Once marked the circle never moves, and it never
     * covers a tornado.
     */
    private Vec3d chooseLanding(List<ServerPlayerEntity> players) {
        var watched = focus(players, null);
        Vec3d wanted = watched.getEntityPos();
        int most = 0;
        for (var p : players) {
            int under = 0;
            for (var other : players) if (horizontal(other.getEntityPos(), p.getEntityPos()) <= DIVE_RADIUS) under++;
            if (under > most || under == most && p == watched) { most = under; wanted = p.getEntityPos(); }
        }
        return landingNear(wanted);
    }

    /** The nearest spot to a point that the dive can land on: inside the summit and clear of every tornado. */
    private Vec3d landingNear(Vec3d wanted) {
        Vec3d spot = clamp(onFloor(wanted), 24), best = spot;
        double clear = DIVE_RADIUS + tornadoRadius() + 2, most = room(spot);
        // Outward from the wanted spot: the nearest clear one, or failing that the one with the most room.
        for (int i = 1; i < 320 && most < clear; i++) {
            double a = i * GOLDEN_ANGLE, r = 1.6 * Math.sqrt(i);
            Vec3d other = clamp(spot.add(Math.cos(a) * r, 0, Math.sin(a) * r), 24);
            double room = room(other);
            if (room > most) { best = other; most = room; }
        }
        return best;
    }

    void dive(Vec3d point) {
        mark = landingNear(point);
        from = boss.getEntityPos();
        boss.face(mark);
        long beating = boss.poseStart();
        enter(Stage.DIVE, "dive");
        // Hovering, it beats on until it launches.
        if (aloft) boss.pose("gale", beating);
        to = landing(mark, boss.getYaw());
        marker = effect(RocEffectEntity.Kind.DIVE_MARKER, mark, DIVE_RADIUS, DIVE_TICKS, DIVE_TICKS + 2);
        sound(mark, ModSounds.ENTITY_STORM_ROC_DIVE_WARN, 3, 1f);
        log.cast(now(), "dive", null);
    }

    /** Where its feet go so that the pinned bill, not the body, lands on the mark. */
    private Vec3d landing(Vec3d mark, float yaw) {
        Vec3d bill = StormRocPose.socket("stuck", 0, "beak");
        double a = Math.toRadians(yaw), c = Math.cos(a), s = Math.sin(a);
        return new Vec3d(mark.x - (bill.x * c + bill.z * s), center().y, mark.z - (bill.x * s - bill.z * c));
    }

    // ------------------------------------------------------------------ chain smash

    /** Phase two's heavy attack: beak slams in quick succession, each turned on a player, never far from the last. */
    void chain() {
        from = boss.getEntityPos();
        smash = 0;
        marked = false;
        marker = null;
        long beating = boss.poseStart();
        enter(Stage.SMASH, "dive");
        if (aloft) boss.pose("gale", beating);
        sound(from, ModSounds.ENTITY_STORM_ROC_VOICE_CAW, SPIRE_CALL_VOLUME, 0.87f);
        log.cast(now(), "chain smash", null);
    }

    private void tickSmash(List<ServerPlayerEntity> players, long t) {
        if (smash == 0) {
            // It crouches on its spire (or beats on in its gale's hover), launches straight up, picks
            // its first player, then falls on them like the dive.
            if (aloft && t == DIVE_PUSH) {
                boss.pose("dive", since);
                aloft = false;
            }
            int launch = DIVE_TICKS - FIRST_SMASH_WARNING;
            if (t < launch) {
                boss.setPosition(from.add(0, 14 * smooth(Math.max(0, t - DIVE_PUSH) / (double) (launch - DIVE_PUSH)), 0));
                turnToward(center(), FLIGHT_TURN_RATE);
                return;
            }
            if (!marked) {
                from = boss.getEntityPos();
                markSmash(players, null);
            }
            double f = Math.clamp((t - launch) / (double) FIRST_SMASH_WARNING, 0, 1);
            Vec3d apex = mark.add(0, 42, 0);
            boss.setPosition(f < .5 ? from.lerp(apex, smooth(f / .5)) : apex.lerp(to, smooth((f - .5) / .5)));
            boss.yaw(MathHelper.lerpAngleDegrees((float) smooth(Math.min(1, f * 2.5)), startYaw, landingYaw));
            if (f >= 1) slam(players, DIVE_DAMAGE);
            return;
        }
        // Its next circle appears at once, on the next player; buried for a moment, it then rips
        // free and hops onto it.
        long u = now() - smashAt;
        if (!marked) {
            from = boss.getEntityPos();
            markSmash(players, mark);
        }
        if (u < SMASH_PAUSE) return;
        if (u == SMASH_PAUSE) boss.pose("hop");
        double f = Math.clamp((u - SMASH_PAUSE) / (double) SMASH_WARNING, 0, 1);
        boss.setPosition(from.lerp(to, smooth(f)).add(0, Math.sin(f * Math.PI) * (5 + horizontal(from, to) * .3), 0));
        boss.yaw(MathHelper.lerpAngleDegrees((float) smooth(Math.min(1, f * 1.6)), startYaw, landingYaw));
        if (f >= 1) slam(players, HOP_DAMAGE);
    }

    /** Each smash turns to the next player in turn, and its circle stays put once marked. */
    private void markSmash(List<ServerPlayerEntity> players, Vec3d previous) {
        var p = players.get(Math.floorMod(selection++, players.size()));
        boss.lookAt(p);
        mark = smashSpot(p.getEntityPos(), previous, smash == SMASHES - 1);
        // It turns to face its circle from where it stands. The bill is about 13 blocks ahead of its
        // feet, and facing the mark keeps the body's own hop no longer than the circle's, so it
        // never seems to teleport. Only a landing too near the rim turns it a little further.
        Vec3d body = boss.getEntityPos(), approach = flat(mark.subtract(body));
        float facing = approach.lengthSquared() < 1e-4 ? boss.getYaw() : (float) Math.toDegrees(Math.atan2(-approach.x, approach.z));
        landingYaw = facing;
        to = landing(mark, facing);
        for (int k = 1; k <= 18 && StormSummit.beyondRim(centre, to) > -6; k++) {
            for (int sign = 1; sign >= -1; sign -= 2) {
                Vec3d at = landing(mark, facing + sign * k * 10);
                if (StormSummit.beyondRim(centre, at) > -6 || previous != null && horizontal(at, body) > SMASH_HOP) continue;
                landingYaw = facing + sign * k * 10;
                to = at;
                break;
            }
        }
        startYaw = boss.getYaw();
        marked = true;
        int warning = previous == null ? FIRST_SMASH_WARNING : (int) (SMASH_PAUSE + SMASH_WARNING - (now() - smashAt));
        marker = effect(RocEffectEntity.Kind.DIVE_MARKER, mark, SMASH_RADIUS, warning, warning + 2);
        sound(mark, ModSounds.ENTITY_STORM_ROC_SMASH_WARN, 2.5f, 1f);
    }

    /** At a player if it can, but inside the summit, off the tornadoes and within a hop of the last circle. */
    private Vec3d smashSpot(Vec3d at, Vec3d previous, boolean last) {
        Vec3d wanted = reachable(at, previous, last), best = wanted;
        double clear = SMASH_RADIUS + tornadoRadius() + 1, most = room(wanted);
        // Outward from the player's spot across everything it can reach: the nearest clear spot,
        // or failing that the one with the most room, as the dive does.
        for (int i = 1; i < 260 && most < clear; i++) {
            double a = i * GOLDEN_ANGLE, r = 2.4 * Math.sqrt(i);
            Vec3d spot = reachable(wanted.add(Math.cos(a) * r, 0, Math.sin(a) * r), previous, last);
            double room = room(spot);
            if (room > most) { best = spot; most = room; }
        }
        return best;
    }

    /** How far a spot is from the nearest tornado. */
    private double room(Vec3d spot) {
        double nearest = Double.MAX_VALUE;
        for (var t : tornadoes) nearest = Math.min(nearest, horizontal(spot, t.effect.getEntityPos()));
        return nearest;
    }

    /**
     * The nearest point to a player that the chain can smash: within the summit's smashing area,
     * near enough the middle that the rest of the chain can still reach the last circle's spot,
     * and within a hop of the last circle, so it never seems to teleport. The last circle lands
     * where neither the wing wave nor the takeoff gust can push anyone off.
     */
    private Vec3d reachable(Vec3d point, Vec3d previous, boolean last) {
        double area = last ? 24 : Math.min(SMASH_AREA, 24 + (SMASHES - 1 - smash) * SMASH_HOP - 1);
        Vec3d p = onFloor(point);
        return previous == null ? clamp(p, area) : onFloor(lens(p, center(), area, previous, SMASH_HOP));
    }

    /** The nearest point to p inside both circles: around a with radius ra, and around b with rb. */
    private static Vec3d lens(Vec3d p, Vec3d a, double ra, Vec3d b, double rb) {
        Vec3d pa = clampTo(p, a, ra);
        if (horizontal(pa, b) <= rb + 1e-6) return pa;
        Vec3d pb = clampTo(p, b, rb);
        double d = horizontal(a, b);
        if (horizontal(pb, a) <= ra + 1e-6 || d > ra + rb || d < 1e-6) return pb;
        // Otherwise the nearest point is one of the two corners where the circles cross.
        double x = (d * d + ra * ra - rb * rb) / (2 * d), h = Math.sqrt(Math.max(0, ra * ra - x * x));
        Vec3d u = flat(b.subtract(a)).multiply(1 / d), n = new Vec3d(-u.z, 0, u.x), mid = a.add(u.multiply(x));
        Vec3d c1 = mid.add(n.multiply(h)), c2 = mid.subtract(n.multiply(h));
        return horizontal(p, c1) <= horizontal(p, c2) ? c1 : c2;
    }

    private static Vec3d clampTo(Vec3d p, Vec3d centre, double radius) {
        Vec3d d = flat(p.subtract(centre));
        return d.lengthSquared() > radius * radius ? centre.add(d.normalize().multiply(radius)) : centre.add(d);
    }

    private void slam(List<ServerPlayerEntity> players, float damage) {
        boss.setPosition(to);
        boss.yaw(landingYaw);
        if (marker != null) marker.discard();
        for (var p : BossSummons.contacts(boss, players, box -> box.minY < mark.y + 26
                && horizontal(box.getHorizontalCenter(), mark) <= SMASH_RADIUS + box.getLengthX() * .5)) hurt(p, damage);
        blast(mark, SMASH_BLAST, SMASH_BLAST_PUSH);
        sound(mark, ModSounds.ENTITY_STORM_ROC_SMASH_IMPACT, 3, 0.91f);
        smash++;
        smashAt = now();
        marked = false;
        if (smash >= SMASHES) enter(Stage.STUCK, "stuck");
        else boss.pose("stuck");
    }

    // ------------------------------------------------------------------ on the ground

    /**
     * Authored/no-clip movement skips vanilla stepping callbacks. Preserve owned ground
     * spell contact explicitly at the actual feet, without allowing ambient world damage.
     */
    private void groundSpells() {
        if (action == Action.POUNCE && now() - actionAt >= POUNCE_LAUNCH && now() - actionAt < action.impact) return;
        for (String side : FEET) {
            Vec3d foot = boss.socket(side);
            if (foot.y > center().y + 1.8) continue;
            BlockPos air = BlockPos.ofFloored(foot.x, center().y, foot.z);
            for (BlockPos pos : List.of(air, air.down())) {
                var state = world().getBlockState(pos);
                boolean flame = state.isOf(ModSpellBlocks.INFERNO_FLAME), coals = state.isOf(ModSpellBlocks.PYRE_COALS);
                if (!flame && !coals) continue;
                var origin = TemporaryBlockManager.originAt(world(), pos);
                var player = player(origin.caster());
                if (player == null || !boss.eligible(player)) continue;
                var source = flame ? world().getDamageSources().inFire() : world().getDamageSources().hotFloor();
                SpellCombat.damage(boss, world(), source, origin.contactDamage(), player, WizardAffinity.FIRE);
                if (flame) SpellCombat.ignite(boss, player, 8);
            }
        }
    }

    /**
     * While stuck its scrambling legs hurt anyone close. In the brawl only a moving foot does,
     * except during the pounce's flight and the stampede's charge, which have their own hits.
     */
    private void stomps(List<ServerPlayerEntity> players, boolean scrambling) {
        long t = action == null ? -1 : now() - actionAt;
        boolean charging = action == Action.POUNCE && t >= POUNCE_LAUNCH && t <= action.impact + 1 || action == Action.STAMPEDE && t >= action.impact && (stampedeStop < 0 || t <= stampedeStop)
                || action == Action.BITE && t > BITE_LEAP && t <= BITE_LAND + 1
                || action == Action.WING && t > WING_LIFT && t <= action.impact + 1;
        for (int i = 0; i < FEET.size(); i++) {
            Vec3d foot = boss.socket(FEET.get(i)), before = lastFeet[i];
            lastFeet[i] = foot;
            if (!scrambling && (charging || before == null || before.distanceTo(foot) < STOMP_MOTION)) continue;
            for (var p : BossSummons.contacts(boss, players, box -> horizontal(box.getHorizontalCenter(), foot) < FOOT_RADIUS
                    && box.minY < foot.y + 4 && box.maxY > foot.y - 1)) {
                if (now() < footHurt.getOrDefault(p.getUuid(), 0L)) continue;
                hurt(p, FOOT_DAMAGE);
                footHurt.put(p.getUuid(), now() + FOOT_COOLDOWN);
            }
        }
    }

    /**
     * Between attacks its body turns slowly toward whoever it means to attack next, its head on
     * them. Its rest runs out, or its target does something it punishes (eats, spends a dash, stands
     * still in its line), and it chooses.
     */
    private void rest(List<ServerPlayerEntity> players) {
        var p = focus(players, chain > 0 ? target : null);
        boss.lookAt(p);
        turnToward(p.getEntityPos(), TURN_RATE);
        if (now() < nextAction && (now() < restAt + STRING_GAP || !StormRocBrain.punishes(read(p, players)))) return;
        var read = read(p, players);
        Action chosen = StormRocBrain.choose(read, last, before, boss.getRandom()::nextDouble);
        // Nothing reaches them from where it faces: it keeps turning.
        if (chosen == null) return;
        log.cast(now(), name(chosen), p.getName().getString() + " at " + Math.round(read.distance()) + " blocks, " + Math.round(read.bearing()) + " degrees off" + flags(read));
        begin(p, chosen, false);
    }

    /** Who it turns on: see StormRocBrain.focus. avoid is whoever it has just attacked, inside a string. */
    private ServerPlayerEntity focus(List<ServerPlayerEntity> players, UUID avoid) {
        List<StormRocBrain.Candidate> candidates = new ArrayList<>();
        for (var p : players) {
            Threat t = threat.get(p.getUuid());
            candidates.add(new StormRocBrain.Candidate(p.getUuid(), horizontal(p.getEntityPos(), boss.getEntityPos()),
                    t == null ? 0 : t.decayed(now()), still(p), healing(p)));
        }
        var chosen = StormRocBrain.focus(candidates, lastTargeted, now(), avoid);
        for (var p : players) if (chosen != null && p.getUuid().equals(chosen.id())) return p;
        return players.getFirst();
    }

    /** What it knows about a challenger as it picks: where they stand off its facing, and what they have just done. */
    private StormRocBrain.Read read(ServerPlayerEntity p, List<ServerPlayerEntity> players) {
        UUID id = p.getUuid();
        Vec3d relative = flat(p.getEntityPos().subtract(boss.getEntityPos()));
        double distance = relative.length();
        boolean keptAway = awayFor.getOrDefault(id, 0) >= KEPT_AWAY
                || id.equals(rangedBy) && now() - rangedAt <= RANGED_MEMORY && distance > RANGED_DISTANCE - 1;
        boolean flanked = false;
        for (var other : players)
            flanked |= other != p && horizontal(other.getEntityPos(), boss.getEntityPos()) < WING_REACH - 2 && bearing(other.getEntityPos()) > FRONT;
        return new StormRocBrain.Read(distance, bearing(p.getEntityPos()), relative.crossProduct(forward()).y > 0, healing(p),
                !p.isOnGround() && p.getY() > center().y + 3.5 && !caught.containsKey(id), still(p), keptAway,
                now() - dashedAt.getOrDefault(id, -100000L) <= DASH_MEMORY,
                flanked, now() >= nextStampede, sinceMove);
    }

    /** Degrees a point stands off its facing: 0 straight ahead, 180 behind. */
    private double bearing(Vec3d point) {
        Vec3d relative = flat(point.subtract(boss.getEntityPos()));
        return relative.lengthSquared() < 1e-4 ? 0 : Math.toDegrees(Math.acos(MathHelper.clamp(relative.normalize().dotProduct(forward()), -1, 1)));
    }

    private boolean still(ServerPlayerEntity p) { return stillFor.getOrDefault(p.getUuid(), 0) >= STILL_TICKS; }

    private static boolean healing(ServerPlayerEntity p) {
        UseAction use = p.isUsingItem() ? p.getActiveItem().getUseAction() : UseAction.NONE;
        return use == UseAction.EAT || use == UseAction.DRINK;
    }

    /** Where a challenger will be in this many ticks if they keep running as they are. */
    private Vec3d led(ServerPlayerEntity p, int ticks) {
        return StormRocBrain.lead(p.getEntityPos(), motion.getOrDefault(p.getUuid(), Vec3d.ZERO), ticks);
    }

    private static String name(Action action) {
        return switch (action) {
            case BITE -> "thunder bite";
            case SWING_LEFT, SWING_RIGHT -> "storm sweep";
            case SCREAM -> "storm scream";
            case WING -> "thunderclap";
            case POUNCE -> "raptor strike";
            case STAMPEDE -> "thunder charge";
        };
    }

    private static String flags(StormRocBrain.Read read) {
        List<String> flags = new ArrayList<>();
        if (read.healing()) flags.add("eating");
        if (read.still()) flags.add("still");
        if (read.airborne()) flags.add("airborne");
        if (read.keptAway()) flags.add("kept away");
        if (read.dashed()) flags.add("dashed");
        if (read.flanked()) flags.add("flanked");
        return flags.isEmpty() ? "" : " (" + String.join(", ", flags) + ")";
    }

    /** The tick its current attack's aim stops following, and the tick its hit lands. */
    private int lockTick() { return action == Action.BITE && boss.poseName().equals("bite_leap") ? BITE_LEAP_LOCK : action.lock; }
    private int impactTick() { return action == Action.BITE && boss.poseName().equals("bite_leap") ? BITE_LEAP_IMPACT : action.impact; }

    private void begin(ServerPlayerEntity p, Action chosen, boolean snap) {
        action = chosen;
        actionAt = now();
        target = p.getUuid();
        lastTargeted.put(target, now());
        struck.clear();
        boss.lookAt(p);
        actionHits = new HashSet<>();
        // Every aim runs ahead of a runner to where they will be when the hit lands.
        aim = led(p, chosen.impact);
        if (snap) boss.face(aim);
        boss.pose(chosen.pose);
        from = boss.getEntityPos();
        to = interior(aim, 10);
        sinceMove = chosen == Action.POUNCE || chosen == Action.STAMPEDE ? 0 : sinceMove + 1;
        if (chosen == Action.STAMPEDE) {
            nextStampede = now() + STAMPEDE_COOLDOWN;
            rangedBy = null;
            stampedeStop = -1;
            stampedeLocked = stampedeEnding = false;
            if (flat(to.subtract(from)).lengthSquared() < 16) to = interior(from.add(forward().multiply(20)), 10);
        }
    }

    private void tickAction(List<ServerPlayerEntity> players) {
        int t = (int) (now() - actionAt);
        var p = player(target);
        if (t < lockTick()) {
            // Sweeps aim once, when chosen; the rest follow where their target is heading until
            // their aim locks. Its body comes round slowly, so a sharp turn can leave it behind.
            if (p != null && boss.eligible(p) && !action.swing()) {
                aim = led(p, impactTick() - t);
                if (action == Action.POUNCE || action == Action.STAMPEDE) to = interior(aim, 10);
            }
            turnToward(aim, TURN_RATE);
        }
        switch (action) {
            case BITE -> bite(players, t);
            case SWING_LEFT, SWING_RIGHT -> swing(players, t);
            case SCREAM -> {
                // A deep, rising inhale as it draws breath: a tell apart from the bite, even off-screen.
                if (t == 4) sound(boss.socket("head"), ModSounds.ENTITY_STORM_ROC_VOICE_INHALE, 4, 0.88f);
                // Its aim has locked: a crack, and sparks crawl along the rock where its blast will go.
                if (t == action.lock) sound(boss.socket("head"), ModSounds.ENTITY_STORM_ROC_LIGHTNING_WARN, 3, 0.96f);
                if (t >= action.lock && t < action.impact && (t - action.lock) % 3 == 0) screamCue();
                if (t == action.impact) scream(players);
            }
            case WING -> thunderclap(players, t);
            case POUNCE -> pounce(players, t);
            case STAMPEDE -> stampede(players, t);
        }
        // The Thunder Bite's leap takes longer than its standing bite; the Thunder Charge lasts as
        // long as its run.
        int end = action == Action.BITE && boss.poseName().equals("bite_leap") ? BITE_LEAP_DURATION
                : action == Action.STAMPEDE && stampedeStop >= 0 ? stampedeStop + STAMPEDE_AFTER : action.duration;
        if (t >= end) {
            log.note(now(), "  " + name(action) + (struck.isEmpty() ? " hit nobody" : " hit " + String.join(", ", struck)));
            before = last;
            last = action;
            action = null;
            guard();
            restAt = now();
            // A string goes straight on, each attack chosen fresh from where its target has gone;
            // otherwise it rests, and that rest is the opening.
            Difficulty difficulty = world().getDifficulty();
            if (++chain < StormRocBrain.chainLimit(two) && boss.getRandom().nextDouble() < StormRocBrain.chainChance(two, last, difficulty))
                nextAction = now() + STRING_GAP;
            else {
                chain = 0;
                nextAction = now() + StormRocBrain.rest(players.size(), difficulty);
            }
        }
    }

    /** Sparks along the rock under the line its scream is locked on. */
    private void screamCue() {
        Vec3d origin = onFloor(boss.socket("beak")), forward = forward();
        for (double d = 0; d <= 54; d += 2.5) {
            Vec3d at = origin.add(forward.multiply(d));
            if (StormSummit.beyondRim(centre, at) > 0) break;
            world().spawnParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y + .2, at.z, 2, SCREAM_HALF_WIDTH * .45, .05, SCREAM_HALF_WIDTH * .45, .02);
        }
    }

    /** A ring of sparks on the rock round where a locked hit will land. */
    private void circleCue(Vec3d point, double radius) {
        Vec3d at = onFloor(point);
        for (int i = 0; i < 24; i++) {
            double a = i * Math.PI / 12;
            world().spawnParticles(ParticleTypes.ELECTRIC_SPARK, at.x + Math.cos(a) * radius, at.y + .2, at.z + Math.sin(a) * radius, 1, .1, .05, .1, .02);
        }
    }

    // Resolve the swept arc across several frames, once per victim, along the actual bill.
    /**
     * Storm Sweep: its bill scythes its whole front at chest height, throwing everyone within
     * SWING_RADIUS of it far to the side.
     */
    private void swing(List<ServerPlayerEntity> players, int t) {
        if (t == action.lock) sound(boss.socket("head"), ModSounds.ENTITY_STORM_ROC_SWEEP_WARN, 3, 1f);
        if (t == action.impact) sound(boss.socket("beak"), ModSounds.ENTITY_STORM_ROC_SWEEP_SLASH, 3, 1f);
        if (t < action.impact || t > action.impact + SWING_SWEEP) return;
        Vec3d bill = boss.socket("beak");
        for (var victim : BossSummons.contacts(boss, players, actionHits, box -> horizontal(box.getHorizontalCenter(), bill) < SWING_RADIUS
                && box.minY < bill.y + 2.5 && box.maxY > bill.y - 2.5)) {
            if (actionHits.contains(victim.getUuid())) continue;
            if (com.anton.elementalwands.util.StoneTricks.burrowed(victim) || !hurt(victim, SWING_DAMAGE)) continue;
            actionHits.add(victim.getUuid());
            pushSafe(victim, Vec3d.fromPolar(0, boss.getYaw() + (action == Action.SWING_LEFT ? 90 : -90)), SWING_PUSH, .35);
        }
    }

    /**
     * Storm Scream: a straight line ahead from the bill, crackling, too wide to sidestep casually and
     * safe behind it. Everyone in it is hit and shoved back along it.
     */
    private void scream(List<ServerPlayerEntity> players) {
        Vec3d origin = boss.socket("beak"), forward = forward();
        var e = effect(RocEffectEntity.Kind.SCREAM, new Vec3d(origin.x, center().y + 1, origin.z), SCREAM_HALF_WIDTH, 0, 14);
        e.setYaw(boss.getYaw());
        // The blast passes below anyone lifted well above its tube.
        for (var victim : BossSummons.contacts(boss, players, box -> {
            Vec3d d = box.getHorizontalCenter().subtract(origin);
            double along = d.dotProduct(forward), side = Math.abs(d.x * forward.z - d.z * forward.x);
            return along >= -1 && along <= 110 && side <= SCREAM_HALF_WIDTH + box.getLengthX() * .5
                    && box.minY < e.getY() + SCREAM_HALF_WIDTH + .5;
        })) {
            if (hurt(victim, SCREAM_DAMAGE)) pushSafe(victim, forward, SCREAM_PUSH, .25);
        }
        // Its breath is seen as force: rings of air race down its line.
        for (int i = 0; i < 4; i++) airRing(e.getEntityPos().add(forward.multiply(2 + i * 5)).add(0, 2.6, 0), forward, SCREAM_HALF_WIDTH * (1 + .2 * i), 70, 12 + i * 3);
        sound(origin, ModSounds.ENTITY_STORM_ROC_VOICE_SCREAM, 3, 0.87f);
    }

    /**
     * Thunderclap's leap: its legs and one huge downbeat throw it off the rock (a heavy whoosh and
     * dust blown out over the rock, tells for players close under it); it rises fast and slows to
     * its apex, hangs there a moment, then smashes down, gathering speed, and lands on its impact.
     */
    private void thunderclap(List<ServerPlayerEntity> players, int t) {
        if (t == WING_LIFT) {
            from = boss.getEntityPos();
            sound(boss.getEntityPos(), ModSounds.ENTITY_STORM_ROC_WING_FLAP, 4, 0.9f);
            downwash();
        }
        if (t == WING_APEX + 1) sound(boss.getEntityPos(), ModSounds.ENTITY_STORM_ROC_WING_FLAP, 3, 0.93f);
        if (t > WING_LIFT && t <= action.impact) {
            double h;
            if (t <= WING_APEX) h = WING_HEIGHT * (1 - Math.pow(1 - (t - WING_LIFT) / (double) (WING_APEX - WING_LIFT), 2));
            else if (t <= WING_DROP) h = WING_HEIGHT + .15 * Math.sin((t - WING_APEX) * .5);
            else h = WING_HEIGHT * (1 - Math.pow((t - WING_DROP) / (double) (action.impact - WING_DROP), 2));
            boss.setPosition(from.add(0, Math.max(0, h), 0));
        }
        if (t == action.impact) wing(players);
    }

    /** Dust blown out over the rock beneath it by a downbeat. */
    private void downwash() {
        Vec3d at = onFloor(from);
        for (int i = 0; i < 36; i++) {
            double a = boss.getRandom().nextDouble() * Math.PI * 2, r = 2 + boss.getRandom().nextDouble() * 7;
            world().spawnParticles(ParticleTypes.CLOUD, at.x + Math.cos(a) * r, at.y + .2, at.z + Math.sin(a) * r, 0,
                    Math.cos(a) * .45, .04, Math.sin(a) * .45, 1);
        }
    }

    /**
     * Thunderclap's landing: anyone under it is crushed, and its blast throws everyone within
     * WING_REACH away from the Roc. Nothing rolls out to be jumped.
     */
    private void wing(List<ServerPlayerEntity> players) {
        hitCircle(players, onFloor(boss.getEntityPos()), WING_CRUSH, WING_DAMAGE, 6);
        blast(onFloor(boss.getEntityPos()), WING_REACH, WING_PUSH);
        sparks(boss.getEntityPos().add(0, 2, 0), 50, 4);
        sound(boss.getEntityPos(), ModSounds.ENTITY_STORM_ROC_THUNDERCLAP_IMPACT, 3, 0.96f);
    }

    /**
     * Raptor Strike: a low stalk and a coil with its gaze on its prey, its aim running ahead of them
     * until it launches; then a flat, fast leap on one huge downbeat, talons first onto where they
     * were heading. Its shadow falls on the spot as it leaves the rock, and its downbeat is heard.
     */
    private void pounce(List<ServerPlayerEntity> players, int t) {
        if (t == POUNCE_LAUNCH) {
            sound(boss.getEntityPos(), ModSounds.ENTITY_STORM_ROC_WING_FLAP, 4, 0.91f);
            from = boss.getEntityPos();
            effect(RocEffectEntity.Kind.SHADOW, onFloor(to), POUNCE_RADIUS, action.impact - POUNCE_LAUNCH, action.impact - POUNCE_LAUNCH + 2);
            downwash();
        }
        if (t >= POUNCE_LAUNCH && t <= action.impact) {
            double f = (t - POUNCE_LAUNCH) / (double) (action.impact - POUNCE_LAUNCH);
            // It springs up off the push and glides down onto its prey, turning onto its line as it flies.
            boss.setPosition(from.lerp(to, f).add(0, Math.sin(Math.PI * Math.pow(f, .7)) * POUNCE_HEIGHT, 0));
            if (horizontal(boss.getEntityPos(), to) > 3) turnToward(to, FLIGHT_TURN_RATE);
        }
        // A swoop as it comes in, and a screech as it flares to strike.
        if (t == POUNCE_LAUNCH + 6) sound(boss.getEntityPos(), ModSounds.ENTITY_STORM_ROC_WING_SWOOP, 4, 0.9f);
        if (t == action.impact - 3) sound(boss.getEntityPos(), ModSounds.ENTITY_STORM_ROC_VOICE_CAW, 4, 0.88f);
        if (t == action.impact) {
            boss.setPosition(to);
            hitCircle(players, to, POUNCE_RADIUS, POUNCE_DAMAGE, 10);
            blast(onFloor(to), POUNCE_BLAST, POUNCE_BLAST_PUSH);
            sparks(to.add(0, 1, 0), 40, 2.5);
            sound(to, ModSounds.ENTITY_STORM_ROC_POUNCE_IMPACT, 2, 0.93f);
        }
    }

    /**
     * Thunder Charge: three crackling rakes of its talons, then a head-down charge too heavy to
     * stop in time, screeching with its bill gaping and spitting sparks, lightning cracking at
     * every footfall. It curves after its prey until it is close, then holds its line, runs on
     * past where its prey stood and skids on gouging talons, its head whipping round.
     */
    private void stampede(List<ServerPlayerEntity> players, int t) {
        // Its three slow rakes drag its right talons back across the rock in a spray of sparks.
        if (t == 13 || t == 25 || t == 37) {
            sparks(boss.socket("right_foot"), 14, .6);
            sound(boss.socket("right_foot"), ModSounds.ENTITY_STORM_ROC_STAMPEDE_WINDUP, 2.5f, 0.9f);
        }
        if (t == action.impact) boss.face(to);
        if (t >= action.impact && stampedeStop < 0) {
            Vec3d old = boss.getEntityPos();
            // It curves after its prey until it is close, then holds its line and runs on past.
            var p = player(target);
            if (!stampedeLocked) {
                if (p != null && boss.eligible(p)) aim = p.getEntityPos();
                double close = horizontal(old, aim);
                if (close <= STAMPEDE_COMMIT) {
                    stampedeLocked = true;
                    stampedeLeft = close + STAMPEDE_PAST;
                } else turnToward(aim, STAMPEDE_TURN);
            }
            // It gathers speed over its first strides, then keeps its stride's pace.
            double speed = STAMPEDE_SPEED * Math.min(1, (t - action.impact + 1) / 5.0);
            Vec3d ahead = old.add(forward().multiply(speed)), inside = interior(ahead, 9);
            boss.setPosition(inside);
            if (stampedeLocked) stampedeLeft -= speed;
            if (stampedeLocked && stampedeLeft <= 0 || inside.squaredDistanceTo(ahead) > 1e-6 || t - action.impact >= STAMPEDE_MAX_RUN) stampedeEnding = true;
            // It screeches the whole way, bill gaping and spitting sparks.
            if ((t - action.impact) % 16 == 0) sound(boss.socket("head"), ModSounds.ENTITY_STORM_ROC_VOICE_CAW, 4, t == action.impact ? 1f : .93f);
            if (t % 2 == 0) sparks(boss.socket("beak"), 6, .5);
            String clip = boss.poseName();
            float k = boss.poseTicks(0);
            for (String side : FEET)
                if (k >= 1 && StormRocPose.socket(clip, k - 1, side).y > .45 && StormRocPose.socket(clip, k, side).y <= .45) {
                    Vec3d foot = boss.socket(side);
                    sparks(foot, 16, .8);
                    sound(foot, ModSounds.ENTITY_STORM_ROC_STAMPEDE_STEP, 1.6f, 1.06f);
                }
            for (var victim : BossSummons.contacts(boss, players, actionHits, box -> box.minY < center().y + 10
                    && distanceToSegment(box.getHorizontalCenter(), old, boss.getEntityPos()) < STAMPEDE_HALF_WIDTH)) {
                if (actionHits.contains(victim.getUuid()) || !hurt(victim, STAMPEDE_DAMAGE)) continue;
                actionHits.add(victim.getUuid());
                // Tossed aside, off whichever side of its path they stood on.
                double side = flat(victim.getEntityPos().subtract(old)).crossProduct(forward()).y;
                pushSafe(victim, Vec3d.fromPolar(0, boss.getYaw() + (side > 0 ? 90 : -90)), .8, .2);
            }
            // Its clips only hand over on a stride boundary: the run loop starts one stride in,
            // and once it means to stop it skids at the next boundary (the windup's end is one).
            boolean boundary = t >= STAMPEDE_RUN_AT && (t - STAMPEDE_RUN_AT) % STAMPEDE_STRIDE == 0;
            if (stampedeEnding && boundary) {
                stampedeStop = t;
                skidFrom = boss.getEntityPos();
                skidHeading = forward();
                boss.pose("stampede_skid");
            } else if (t == STAMPEDE_RUN_AT) boss.pose("stampede_run");
        }
        if (stampedeStop >= 0 && t > stampedeStop) {
            double f = Math.min(1, (t - stampedeStop) / (double) STAMPEDE_SKID_TICKS);
            boss.setPosition(interior(skidFrom.add(skidHeading.multiply(STAMPEDE_SKID * (1 - (1 - f) * (1 - f)))), 9));
            // Its talons gouge the rock as it skids.
            if (t == stampedeStop + 1) sound(boss.getEntityPos(), ModSounds.ENTITY_STORM_ROC_STAMPEDE_SKID, 4, 0.86f);
            if (f < 1) for (String side : FEET) sparks(boss.socket(side), 4, .5);
            // Its head whips round to the player it missed with a huff, its bill shut.
            if (t == stampedeStop + STAMPEDE_SKID_TICKS + 2) sound(boss.socket("head"), ModSounds.ENTITY_STORM_ROC_VOICE_SNORT, 3, 0.9f);
        }
    }

    /**
     * Thunder Bite: it rears up slowly with its bill crackling, turning after where its prey is
     * heading. At BITE_DECIDE, if they are heading out of its reach, it switches to its leap: a deep
     * crouch, a push off the rock and a jump of up to BITE_LUNGE. Its aim locks a second before its
     * bill shuts (with a crack, and a ring of sparks on the rock under where it will): there
     * lightning bursts from the bill, and everyone within BITE_RADIUS of it, jumping or not, is hit
     * hard and thrown away from the Roc.
     */
    private void bite(List<ServerPlayerEntity> players, int t) {
        if (t < BITE_DECIDE) from = to = boss.getEntityPos();
        if (t == BITE_DECIDE && horizontal(aim, boss.getEntityPos()) - Reaches.BITE_AT >= BITE_LEAP_MIN) boss.pose("bite_leap", actionAt);
        boolean leaping = boss.poseName().equals("bite_leap");
        int impact = leaping ? BITE_LEAP_IMPACT : action.impact, lock = lockTick();
        if (t < impact && t % 2 == 0) sparks(boss.socket("beak"), 3, .35);
        if (t == lock) {
            from = to = boss.getEntityPos();
            if (leaping) to = interior(from.add(forward().multiply(MathHelper.clamp(horizontal(aim, from) - Reaches.BITE_LEAP_AT, 0, BITE_LUNGE))), 10);
            // Where its bill will shut: ahead of where it will stand.
            cue = at(to, StormRocPose.socket(leaping ? "bite_leap" : Action.BITE.pose, impact, "beak"));
            sound(boss.socket("head"), ModSounds.ENTITY_STORM_ROC_BITE_LOCK, 3, 1f);
        }
        if (t >= lock && t < impact && (t - lock) % 4 == 0) circleCue(cue, BITE_RADIUS);
        // In the air from push-off to landing, carried in an arc so its feet clear the rock.
        if (t > BITE_LEAP && t <= BITE_LAND && leaping) {
            double f = smooth((t - BITE_LEAP) / (double) (BITE_LAND - BITE_LEAP));
            boss.setPosition(from.lerp(to, f).add(0, Math.sin(f * Math.PI) * Math.min(3.5, 1.5 + from.distanceTo(to) / 4), 0));
        }
        if (t != impact) return;
        Vec3d bill = boss.socket("beak");
        for (var victim : BossSummons.contacts(boss, players, box -> horizontal(box.getHorizontalCenter(), bill) < BITE_RADIUS
                && box.minY < bill.y + BITE_RADIUS && box.maxY > bill.y - BITE_RADIUS)) {
            if (!com.anton.elementalwands.util.StoneTricks.burrowed(victim) && hurt(victim, BITE_DAMAGE))
                pushSafe(victim, victim.getEntityPos().subtract(boss.getEntityPos()), BITE_PUSH, .35);
        }
        sparks(bill, 40, 2);
        sound(bill, ModSounds.ENTITY_STORM_ROC_BITE_IMPACT_CRACK, 3, 0.94f);
        sound(bill, ModSounds.ENTITY_STORM_ROC_BITE_IMPACT_BOOM, 1.5f, 1.13f);
    }

    private void sparks(Vec3d at, int count, double spread) {
        world().spawnParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, count, spread, spread, spread, .4);
    }

    private void hitCircle(List<ServerPlayerEntity> players, Vec3d point, double radius, float damage, double height) {
        for (var p : BossSummons.contacts(boss, players, box -> horizontal(box.getHorizontalCenter(), point) <= radius
                && box.minY < center().y + height)) hurt(p, damage);
    }

    /** For tests: this attack from the air at once, from its spire, wherever the fight had got to. */
    boolean rehearseSky(SkyMove move) {
        var players = players();
        if (!active() || players.isEmpty()) return false;
        if (stage != Stage.AIR || sky != null) {
            clearHazards();
            boss.setPosition(perch(perch));
            boss.face(center());
            air(false);
        }
        return beginSky(move, players);
    }

    /** For tests: the dive, landing where it chooses to. */
    void rehearseDive() { dive(chooseLanding(players())); }

    void rehearse(ServerPlayerEntity player, Action action) {
        if (!active()) start(StormSummit.nearestCentre(player.getEntityPos()), List.of(player));
        clearHazards();
        review = true;
        boss.setPosition(center());
        enter(Stage.BRAWL, "hunched");
        floor = Math.max(phaseHealth(), boss.getHealth() - boss.getMaxHealth() * (float) LANDING_SHARE);
        begin(player, action, true);
    }

    // ------------------------------------------------------------------ helpers

    /**
     * Roc damage skips vanilla's hurt cooldown. Inside its own short window a hit only adds its
     * excess over the costliest recent one, so two hazards at once never stack. Costs are compared after armor: a smaller hit first never discounts a larger one.
     */
    private boolean hurt(ServerPlayerEntity p, float raw) {
        if (!boss.eligible(p)) return false;
        long now = now();
        var source = new DamageSource(damageType(DAMAGE), boss);
        float cost = mitigated(p, source, raw);
        Recent prior = recent.get(p.getUuid());
        if (prior == null || now - prior.at >= STACK_TICKS) {
            float before = p.getHealth() + p.getAbsorptionAmount();
            if (!p.damage(world(), source, raw)) return false;
            if (action != null) struck.add(p.getName().getString());
            // A hit that breaks Protection armor costs more than its estimate: count what it took.
            float taken = before - p.getHealth() - p.getAbsorptionAmount();
            recent.put(p.getUuid(), new Recent(now, Math.max(cost, taken)));
            return true;
        }
        float extra = cost - prior.cost;
        if (extra <= 0) return false;
        if (!p.damage(world(), new DamageSource(damageType(EXCESS), boss), extra)) return false;
        recent.put(p.getUuid(), new Recent(prior.at, cost));
        return true;
    }

    /** What a raw hit costs this player, as vanilla works it out: difficulty, armor, Resistance, Protection. */
    private float mitigated(ServerPlayerEntity p, DamageSource source, float raw) {
        float amount = switch (world().getDifficulty()) {
            case PEACEFUL -> 0;
            case EASY -> Math.min(raw / 2 + 1, raw);
            case HARD -> raw * 1.5f;
            default -> raw;
        };
        amount = DamageUtil.getDamageLeft(p, amount, source, p.getArmor(), (float) p.getAttributeValue(EntityAttributes.ARMOR_TOUGHNESS));
        var resistance = p.getStatusEffect(StatusEffects.RESISTANCE);
        if (resistance != null) amount = Math.max(amount * (25 - (resistance.getAmplifier() + 1) * 5) / 25f, 0);
        float protection = EnchantmentHelper.getProtectionAmount(world(), p, source);
        return protection > 0 ? DamageUtil.getInflictedDamage(amount, protection) : amount;
    }

    private net.minecraft.registry.entry.RegistryEntry<DamageType> damageType(RegistryKey<DamageType> key) {
        return world().getRegistryManager().getOrThrow(RegistryKeys.DAMAGE_TYPE).getOrThrow(key);
    }

    private ServerWorld world() { return (ServerWorld) boss.getEntityWorld(); }
    private long now() { return boss.getEntityWorld().getTime(); }
    /** Phase one ends at half health; phase two's last gate is its defeat, one point above death. */
    private float phaseHealth() { return two ? 1 : boss.getMaxHealth() * (float) PHASE_GATE; }
    private boolean atPhaseGate() { return boss.getHealth() <= phaseHealth() + .01f; }
    private Vec3d center() { return new Vec3d(centre.getX() + .5, StormSummit.SURFACE_Y + 1.03, centre.getZ() + .5); }
    private Vec3d forward() { return Vec3d.fromPolar(0, boss.getYaw()); }
    private ServerPlayerEntity player(UUID id) { return id == null ? null : world().getServer().getPlayerManager().getPlayer(id); }

    private List<ServerPlayerEntity> players() {
        return world().getPlayers(p -> boss.eligible(p) && StormSummit.nearestCentre(p.getEntityPos()).equals(centre));
    }

    private Vec3d perch(int n) {
        int[] p = StormSummitLayout.PERCHES[n];
        return new Vec3d(centre.getX() + p[0] + .5, StormSummit.SURFACE_Y + p[1], centre.getZ() + p[2] + .5);
    }

    /** Where a point in its model's space is when it stands at feet, facing as it does now. */
    private Vec3d at(Vec3d feet, Vec3d model) {
        double a = Math.toRadians(boss.getYaw()), c = Math.cos(a), s = Math.sin(a);
        return feet.add(model.x * c + model.z * s, model.y, model.x * s - model.z * c);
    }

    private void turnToward(Vec3d point, float rate) {
        Vec3d d = flat(point.subtract(boss.getEntityPos()));
        if (d.lengthSquared() < 1e-4) return;
        float wanted = (float) Math.toDegrees(Math.atan2(-d.x, d.z));
        boss.yaw(boss.getYaw() + MathHelper.clamp(MathHelper.wrapDegrees(wanted - boss.getYaw()), -rate, rate));
    }

    private void sound(Vec3d pos, SoundEvent sound, float volume, float pitch) {
        world().playSound(null, pos.x, pos.y, pos.z, sound, SoundCategory.HOSTILE, volume, pitch);
    }

    private Vec3d onFloor(Vec3d v) { return new Vec3d(v.x, center().y, v.z); }

    private Vec3d clamp(Vec3d v, double radius) {
        Vec3d d = flat(v.subtract(center()));
        return center().add(d.lengthSquared() > radius * radius ? d.normalize().multiply(radius) : d);
    }

    private Vec3d interior(Vec3d point, double margin) {
        Vec3d d = point.subtract(center());
        return clamp(point, Math.max(1, StormSummit.rim(d.x, d.z) - margin));
    }

    private static Vec3d flat(Vec3d v) { return new Vec3d(v.x, 0, v.z); }
    private static double smooth(double f) { return f * f * (3 - 2 * f); }
    private static double horizontal(Vec3d a, Vec3d b) { return flat(a.subtract(b)).length(); }

    private static double distanceToSegment(Vec3d p, Vec3d a, Vec3d b) {
        Vec3d d = flat(b.subtract(a));
        double l = d.lengthSquared(), t = l == 0 ? 0 : Math.clamp(p.subtract(a).dotProduct(d) / l, 0, 1);
        return horizontal(p, a.add(d.multiply(t)));
    }
}
