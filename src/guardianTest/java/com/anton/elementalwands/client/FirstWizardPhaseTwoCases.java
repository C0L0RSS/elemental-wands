package com.anton.elementalwands.client;

import com.anton.elementalwands.entity.firstwizard.FirstWizardEffectEntity;
import com.anton.elementalwands.entity.firstwizard.FirstWizardEntity;
import com.anton.elementalwands.entity.firstwizard.FirstWizardRules;
import com.anton.elementalwands.entity.firstwizard.spell.FlameSpell;
import com.anton.elementalwands.entity.firstwizard.spell.HollowPurpleSpell;
import com.anton.elementalwands.entity.firstwizard.spell.LeapSpell;
import com.anton.elementalwands.entity.firstwizard.spell.PhaseChange;
import com.anton.elementalwands.entity.firstwizard.spell.SlamSpell;
import com.anton.elementalwands.entity.firstwizard.spell.Tendrils;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.AreaEffectCloudEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Hand;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

/**
 * The phase-two cases of {@link FirstWizardFightSmoke}: the change and each ink move, its hit and its dodge.
 *
 * <ul>
 *   <li>{@code phase-change}: a Fireball is in hand when a blow takes it below half: it is held at half, the Fireball
 *       finishes first, then the change plays; a blow during it does nothing; the full sweep strikes the standing
 *       player once (medium); phase two follows, with the raised box.</li>
 *   <li>{@code phase-jump}: the same change, the player jumping the full sweep with a real client jump: untouched.</li>
 *   <li>{@code phase-body}: phase two standing, then fighting at range: it moves in strides and its body stays on the floor.</li>
 *   <li>{@code phase-death}: it breathes fire and leaves its cloud, then dies: everything it left is gone.</li>
 *   <li>{@code slam-hit} and {@code slam-dodge}: on the line, one heavy hit; a step aside after the lock, nothing.</li>
 *   <li>{@code sweep-stand} and {@code sweep-jump}: standing, one medium hit; a timed jump, nothing.</li>
 *   <li>{@code leap-hit} and {@code leap-dodge}: in the landing circle, one heavy hit; out of it after the mark, nothing.</li>
 *   <li>{@code leap-pursuit}: start the real phase-two chooser against a distant player and check the landing.</li>
 *   <li>{@code leap-counter}: a player who sidesteps a long leap but stands still afterwards takes the Sweep.</li>
 *   <li>{@code leap-death}: killed at the apex, the copy never hits the player waiting in the marked circle.</li>
 *   <li>{@code flame-hit}: in the cone: burned every half second, each burn the flame's, no more than the breath allows.</li>
 *   <li>{@code flame-behind}: the combination: a Leap, the player dodges round behind it, then the Flame (cast as the
 *       follow-up is, as the Leap frees it): untouched.</li>
 *   <li>{@code flame-bottle}: the cloud the flame leaves: standing in it hurts nothing, and a glass bottle used there
 *       gives dragon's breath.</li>
 *   <li>{@code purple-gate}: fighting at range in phase two above a quarter health, it never casts Hollow Purple;
 *       below, it does.</li>
 *   <li>{@code purple-hit} and {@code purple-dodge}: in the lane, one Hollow Purple hit; out of it after the lock, nothing.</li>
 *   <li>{@code phase-fireball}: a spell from the human hand in phase two (the tentacles flare round it and recoil as it
 *       is thrown): one heavy hit, then the player is moved clear of its burning ground.</li>
 * </ul>
 *
 * <p>{@code -PwizardView=<side>} ({@code wizard.view}: left, behind, right, front, front-left, behind-left; her sides,
 * she faces -z) films every phase-two case but {@code purple-gate} and {@code phase-body} from that side instead, so a
 * move's motion can be reviewed from all round.</p>
 */
final class FirstWizardPhaseTwoCases {
    private FirstWizardPhaseTwoCases() {}

    static final List<String> NAMES = List.of("phase-look", "phase-drift", "phase-change", "phase-jump", "phase-body", "phase-death", "slam-hit", "slam-dodge",
            "sweep-stand", "sweep-jump", "leap-hit", "leap-dodge", "leap-pursuit", "leap-counter", "leap-death", "flame-hit", "flame-behind", "flame-bottle", "purple-gate",
            "purple-hit", "purple-dodge", "purple-interrupt", "phase-fireball");

    static boolean mine(String name) { return NAMES.contains(name); }
    /** The cases recorded for the developer to watch: lit by day so the ink reads against the floor and sky. */
    static boolean lit(String name) {
        return List.of("phase-look", "phase-drift", "phase-change", "phase-death", "slam-hit", "sweep-stand", "leap-hit", "leap-death", "flame-hit", "purple-hit", "phase-fireball").contains(name);
    }
    /** The two that play the change start from a fresh copy in phase one; the rest are put in phase two. */
    static boolean fromPhaseOne(String name) { return name.equals("phase-change") || name.equals("phase-jump"); }

    interface Placer { void place(double x, double z); }

    // Client side.
    private static volatile boolean reporting;
    private static volatile int jumps;
    private static volatile int deathId, lastDeathTime, dyingTicks;
    private static volatile boolean sawBreath, sawLeapMark, clientClear;
    // Server side, for the case in hand.
    private static int changedAt = -1, heldChecked = -1, hurtDuring = -1, cloudAt = -1, purpleAt = -1, lastCast = -1;
    private static boolean held, heldPhaseOne, heldInHand, facingCopy, stepped, bottled, cloudGone, effectsGone, offFloor, strode, purpleEarly, purpleSeen, placedBehind;
    private static int woundsAtChange = -1, woundsAtCloud = -1;
    private static int deathAt;
    private static double deathHeight;
    private static double highest, travelled, boxHeight;
    private static volatile float widestCloud, narrowestCloud;
    private static Vec3d lastAt, landing;
    private static final List<String> moves = new ArrayList<>();

    private static void reset() {
        jumps = 0;
        changedAt = heldChecked = hurtDuring = cloudAt = purpleAt = lastCast = -1;
        held = heldPhaseOne = heldInHand = facingCopy = stepped = bottled = cloudGone = effectsGone = offFloor = strode = purpleEarly = purpleSeen = placedBehind = false;
        woundsAtChange = woundsAtCloud = -1;
        highest = travelled = boxHeight = 0;
        widestCloud = 0;
        narrowestCloud = Float.POSITIVE_INFINITY;
        lastAt = landing = null;
        moves.clear();
    }

    // ── Client thread ────────────────────────────────────────────────────────

    static void client(MinecraftClient c, boolean cueJump, String name) {
        if (c.player == null) return;
        if (name.equals("phase-death") || name.equals("leap-death")) observeDeath(c);
        if (name.equals("flame-bottle")) {
            for (var entity : c.world.getEntities()) {
                if (entity instanceof FirstWizardEffectEntity fx && fx.kind().equals(FlameSpell.KIND)
                        && fx.stage() == 2 && c.world.getEntityById(fx.breathCloud()) instanceof AreaEffectCloudEntity cloud) {
                    widestCloud = Math.max(widestCloud, cloud.getRadius());
                    narrowestCloud = Math.min(narrowestCloud, cloud.getRadius());
                }
            }
        }
        if (cueJump) { jumps++; c.player.jump(); }
        // The camera is not the player, so vanilla does not report their movement: report it, so the server sees the jump.
        if (reporting && c.getCameraEntity() != c.player && c.player.networkHandler != null)
            c.player.networkHandler.sendPacket(new net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket.PositionAndOnGround(
                    c.player.getX(), c.player.getY(), c.player.getZ(), c.player.isOnGround(), c.player.horizontalCollision));
    }

    /** A dead copy still renders. Count distinct ticks of that body, then require its actual removal. */
    private static void observeDeath(MinecraftClient c) {
        boolean clear = true;
        for (var e : c.world.getEntities()) {
            if (e instanceof FirstWizardEntity copy && copy.getId() == deathId) {
                clear = false;
                if (copy.torn() && copy.isDead() && copy.deathTime > lastDeathTime) {
                    lastDeathTime = copy.deathTime;
                    dyingTicks++;
                }
            } else if (e instanceof FirstWizardEffectEntity fx) {
                clear = false;
                if (fx.ownerId() == deathId && fx.kind().equals(FlameSpell.KIND) && fx.stage() == 2
                        && c.world.getEntityById(fx.breathCloud()) instanceof AreaEffectCloudEntity) sawBreath = true;
                if (fx.ownerId() == deathId && fx.kind().equals(LeapSpell.KIND) && fx.stage() == 2) sawLeapMark = true;
            } else if (e instanceof AreaEffectCloudEntity) clear = false;
        }
        clientClear = clear;
    }

    /**
     * The opening sweep takes a full turn. When its sound arrives, read the ring
     * the client actually sees and aim for the top of the jump at contact.
     */
    static int openingJumpDelay(MinecraftClient client) {
        for (var e : client.world.getEntities()) {
            if (!(e instanceof FirstWizardEffectEntity ring) || e.isRemoved() || !ring.kind().equals(PhaseChange.RING_KIND)) continue;
            double start = Tendrils.angle(ring.dir()), side = ring.auxPoint().x;
            Box standing = client.player.getBoundingBox();
            for (int i = 1; i <= PhaseChange.SWEEP; i++) {
                int t = PhaseChange.SWEEP_FROM + i;
                double a0 = PhaseChange.angleAt(t - 1, start, side), a1 = PhaseChange.angleAt(t, start, side);
                if (Tendrils.sweeps(standing, ring.getY(), ring.getEntityPos(), a0, a1, Tendrils.REACH))
                    return Math.max(0, i - 7);
            }
        }
        return -1;
    }

    /** Where the camera stands for a case, and what it looks at; null for the fixture's own framing. */
    static Vec3d[] camera(String name, Vec3d home) {
        Vec3d eye, at;
        String view = System.getProperty("wizard.view", "");
        if (!view.isEmpty() && !view.equals("showcase") && !name.equals("purple-gate") && !name.equals("phase-body")) return view(name, view, home);
        switch (name) {
            // Close, from in front and to the wound's side (a right-handed copy facing -z: its left is -x... seen from -x, -z).
            case "phase-change", "phase-jump" -> { eye = home.add(-2.5, 2.4, -3.3); at = home.add(-.1, 1.6, -.3); }
            case "phase-body" -> { eye = home.add(-7, 3.2, -8); at = home.add(0, 1.2, -4); }
            case "phase-death" -> { eye = home.add(-5.5, 3.6, -6.5); at = home.add(-.7, 2, -.7); }
            // The tentacles reach some five blocks out from her left side, so these stand clear of them: she is large in
            // frame, the three tentacles spread beside her, and the whole arc, line or flight still shows.
            // High behind her right shoulder, the arc before her.
            case "sweep-stand", "sweep-jump" -> { eye = home.add(3.5, 7.5, 5); at = home.add(0, .8, -2.5); }
            // Raised, before her left side: the striker rears over her and comes down along the line.
            case "slam-hit", "slam-dodge" -> { eye = home.add(-6, 5.5, -7.5); at = home.add(-.5, 2, -4); }
            // Off her right side, level with the middle of the leap: the windup, the flight and the landing.
            case "leap-hit", "leap-dodge" -> { eye = home.add(10, 5, -6); at = home.add(0, 3.6, -6); }
            case "leap-death" -> { eye = home.add(-10.5, 5, -16); at = home.add(0, 4.6, -13); }
            case "leap-pursuit", "leap-counter" -> { eye = home.add(18, 8, -14); at = home.add(0, 3.1, -14); }
            // Off her left, a little behind her: both anchors splayed fore and aft, the tail arched over her and the breath.
            case "flame-hit" -> { eye = home.add(-8.5, 4.2, 1.8); at = home.add(-1.2, 2.4, -.8); }
            // Off her left, a little behind her: both anchors, the feeding tentacle and the whole orb over her.
            case "purple-hit" -> { eye = home.add(-7.5, 4.8, 2); at = home.add(-1, 3.6, -.6); }
            case "purple-dodge" -> { eye = home.add(-12, 7, 4); at = home.add(0, 2, -12); }
            // Close before her left: the spell forming over her head with the tentacles flared round it.
            case "phase-fireball" -> { eye = home.add(-5.5, 3, -6.5); at = home.add(-.3, 2.6, -.5); }
            case "purple-gate" -> { return null; }
            default -> { eye = home.add(-9, 5, -5); at = home.add(0, 1, -6); }
        }
        return new Vec3d[]{eye, at.subtract(eye)};
    }

    /** A case filmed from one side of her (she faces -z, her left is -x), far enough back to hold the move. */
    private static Vec3d[] view(String name, String side, Vec3d home) {
        Vec3d centre = name.startsWith("leap") ? home.add(0, 2.6, -6) : name.startsWith("purple") ? home.add(0, 3.5, -1) : home.add(0, 2.4, -.3);
        if (name.equals("leap-death")) centre = home.add(0, 4.6, -14);
        double far = name.startsWith("leap") ? 13 : name.startsWith("purple") ? 11 : 8.5;
        Vec3d dir = switch (side) {
            case "left" -> new Vec3d(-1, 0, 0);
            case "behind" -> new Vec3d(0, 0, 1);
            case "right" -> new Vec3d(1, 0, 0);
            case "front" -> new Vec3d(0, 0, -1);
            case "front-left" -> new Vec3d(-1, 0, -1).normalize();
            case "behind-left" -> new Vec3d(-1, 0, 1).normalize();
            default -> throw new IllegalArgumentException("wizard.view: no side " + side);
        };
        Vec3d eye = centre.add(dir.multiply(far)).add(0, far * .3, 0);
        return new Vec3d[]{eye, centre.subtract(eye)};
    }

    // ── Server thread ────────────────────────────────────────────────────────

    /** As the case starts (its first tick): what the fixture's testMove does not. */
    static void start(MinecraftServer server, ServerPlayerEntity p, FirstWizardEntity k, String name) {
        reset();
        reporting = name.equals("phase-jump") || name.equals("sweep-jump");
        var w = server.getOverworld();
        switch (name) {
            case "phase-change" -> {
                // A Fireball in hand, then the blow that takes it past half.
                k.testMove(p, FirstWizardRules.Move.FIREBALL);
            }
            case "phase-jump" -> k.damage(w, w.getDamageSources().playerAttack(p), k.getMaxHealth() * .6f);
            case "phase-death", "leap-death" -> {
                deathAt = -1;
                deathHeight = 0;
                lastDeathTime = dyingTicks = 0;
                sawBreath = sawLeapMark = clientClear = false;
                deathId = k.getId();
            }
            case "purple-gate" -> { k.setHealth(k.getMaxHealth() * .6f); k.fight(); }
            case "leap-pursuit" -> k.fight();
            case "leap-counter", "flame-behind" -> k.testCombination(p, FirstWizardRules.Move.LEAP);
            default -> {}
        }
    }

    static void during(MinecraftServer server, ServerPlayerEntity p, FirstWizardEntity k, List<Float> wounds, String name, int t, Vec3d home, Placer place) {
        var w = server.getOverworld();
        double floor = home.y;
        Vec3d at = k.getEntityPos();
        double age = k.castAge(0);
        String move = k.moveName();
        if (!move.equals("free") && (moves.isEmpty() || !moves.getLast().equals(move))) moves.add(move);
        // Casting ends on death, but a body killed in flight can still fall from the height of the blow.
        double ceiling = switch (move) {
            case "leap" -> LeapSpell.HEIGHT;
            case "fireball" -> 1.35;
            case "hollow_purple" -> 1.85;
            default -> name.equals("leap-death") && k.isDead() ? deathHeight : 0;
        };
        if (at.y < floor - .05 || at.y > floor + ceiling + .05) offFloor = true;
        if (k.arena() != null && k.arena().fromCentre(at) > k.arena().radius()) offFloor = true;
        highest = Math.max(highest, at.y - floor);
        if (changedAt < 0 && k.phase() == FirstWizardEntity.CHANGING) { changedAt = t; woundsAtChange = wounds.size(); }
        switch (name) {
            case "phase-change", "phase-jump" -> {
                if (name.equals("phase-change")) {
                    if (t == 5) k.damage(w, w.getDamageSources().playerAttack(p), k.getMaxHealth() * .6f);
                    if (t == 8) { held = Math.abs(k.getHealth() - k.getMaxHealth() / 2) < .01f; heldPhaseOne = k.phase() == FirstWizardEntity.PHASE_ONE; heldInHand = move.equals("fireball"); }
                    // Step out of the fire only while movement is legal. Teleporting a locked watcher
                    // gave them a different yaw from where the cinematic would return them.
                    if (changedAt < 0 && !stepped && !wounds.isEmpty()) { stepped = true; place.place(2, 5.5); }
                }
                if (changedAt >= 0 && t == changedAt + PhaseChange.CINEMATIC - 1) {
                    Vec3d toBoss = k.getEntityPos().subtract(p.getEntityPos()).multiply(1, 0, 1).normalize();
                    facingCopy = toBoss.dotProduct(p.getRotationVec(1)) >= .92;
                }
                if (changedAt >= 0 && t == changedAt + 40) {
                    float before = k.getHealth();
                    k.damage(w, w.getDamageSources().playerAttack(p), 120);
                    hurtDuring = k.getHealth() < before - .01f ? 1 : 0;
                }
                if (k.inPhaseTwo()) boxHeight = k.getBoundingBox().getLengthY();
            }
            case "slam-dodge" -> { if (!stepped && age >= SlamSpell.TIMING.aimLock() + 1) { stepped = true; place.place(2.6, -6); } }
            case "leap-dodge", "leap-counter" -> {
                if (!stepped && age >= LeapSpell.TIMING.aimLock() + 1) {
                    stepped = true;
                    place.place(5.5, name.equals("leap-counter") ? -24 : -12);
                }
            }
            case "flame-behind" -> {
                // Round behind it once its landing is marked (it faces the way it flew), then the Flame as the follow-up comes.
                FirstWizardEffectEntity mark = effect(w, home, LeapSpell.KIND);
                if (mark != null && mark.stage() >= 1 && landing == null) landing = mark.getEntityPos();
                if (landing != null && !placedBehind && age >= LeapSpell.TIMING.aimLock() + 1) {
                    placedBehind = true;
                    Vec3d back = home.subtract(landing).multiply(1, 0, 1).normalize().multiply(LeapSpell.RADIUS + 1.2);
                    Vec3d spot = landing.add(back);
                    place.place(spot.x - home.x, spot.z - home.z);
                }
                if (move.equals("flame") && lastCast < 0) lastCast = t;
            }
            case "flame-bottle" -> {
                List<AreaEffectCloudEntity> clouds = w.getEntitiesByClass(AreaEffectCloudEntity.class, new Box(home, home).expand(40), e -> e.isAlive());
                if (!clouds.isEmpty() && cloudAt < 0) {
                    cloudAt = t;
                    woundsAtCloud = wounds.size();
                    Vec3d c = clouds.getFirst().getEntityPos();
                    place.place(c.x - home.x, c.z - home.z);
                }
                if (cloudAt >= 0 && t == cloudAt + 20) {
                    // A glass bottle used in the cloud, as the server handles a player's use.
                    p.getInventory().clear();
                    p.setStackInHand(Hand.MAIN_HAND, new ItemStack(Items.GLASS_BOTTLE, 2));
                    p.interactionManager.interactItem(p, w, p.getStackInHand(Hand.MAIN_HAND), Hand.MAIN_HAND);
                    bottled = p.getInventory().count(Items.DRAGON_BREATH) > 0;
                }
            }
            case "phase-body" -> {
                if (t == 30) k.fight();
                if (t > 30) {
                    // Held at range, circling: it comes after them in strides.
                    if (lastAt != null) travelled += at.subtract(lastAt).horizontalLength();
                    if (t % 30 == 0) {
                        Vec3d off = p.getEntityPos().subtract(at).multiply(1, 0, 1);
                        double a = Math.atan2(off.z, off.x) + .5;
                        place.place(at.x - home.x + Math.cos(a) * 13, at.z - home.z + Math.sin(a) * 13);
                    }
                }
                lastAt = at;
            }
            case "phase-death", "leap-death" -> {
                if (name.equals("phase-death")) {
                    if (cloudAt < 0 && !w.getEntitiesByClass(AreaEffectCloudEntity.class, new Box(home, home).expand(40), e -> e.isAlive()).isEmpty())
                        cloudAt = t;
                    if (cloudAt >= 0 && t == cloudAt + 5) deathAt = t;
                } else if (deathAt < 0 && k.torn() && move.equals("leap") && age >= LeapSpell.TIMING.release() + LeapSpell.FLIGHT / 2) {
                    // Require a genuine pending hit on the standing player before interrupting it.
                    FirstWizardEffectEntity mark = effect(w, home, LeapSpell.KIND);
                    if (mark != null && mark.stage() == 2 && Tendrils.inCircle(p.getBoundingBox(), floor, mark.getEntityPos(), LeapSpell.RADIUS, LeapSpell.REACH_UP))
                        deathAt = t;
                }
                if (t == deathAt) {
                    deathHeight = at.y - floor;
                    k.damage(w, w.getDamageSources().playerAttack(p), 100000);
                }
                if (deathAt >= 0 && t == deathAt + 7) {
                    cloudGone = w.getEntitiesByClass(AreaEffectCloudEntity.class, new Box(home, home).expand(60), e -> e.isAlive()).isEmpty();
                    effectsGone = w.getEntitiesByClass(FirstWizardEffectEntity.class, new Box(home, home).expand(80), e -> e.isAlive()).isEmpty();
                }
            }
            case "purple-gate" -> {
                if (t == 320) k.setHealth(k.getMaxHealth() * .2f);
                if (move.equals("hollow_purple")) { if (t < 320) purpleEarly = true; else if (!purpleSeen) { purpleSeen = true; purpleAt = t; } }
                if (purpleSeen && t == purpleAt + 130) k.calm();
                // Kept at range, so the finisher is in its range.
                if (t % 40 == 0 && !move.equals("hollow_purple")) {
                    Vec3d off = p.getEntityPos().subtract(at).multiply(1, 0, 1);
                    Vec3d dir = off.lengthSquared() < 1e-4 ? new Vec3d(0, 0, -1) : off.normalize();
                    Vec3d spot = k.arena() == null ? at.add(dir.multiply(20)) : k.arena().onFloor(at.add(dir.multiply(20)), 3);
                    place.place(spot.x - home.x, spot.z - home.z);
                }
            }
            case "purple-dodge" -> { if (!stepped && age >= HollowPurpleSpell.TIMING.aimLock() + 1) { stepped = true; place.place(9, -20); } }
            // Struck, then well clear of the burning ground, so the hit stands alone.
            case "phase-fireball" -> { if (!stepped && !wounds.isEmpty()) { stepped = true; place.place(9, -12); } }
            default -> {}
        }
    }

    static void verify(MinecraftServer server, ServerPlayerEntity p, FirstWizardEntity k, String name, List<Float> hurt, Vec3d home, List<String> notes, Consumer<String> fail) {
        var w = server.getOverworld();
        long heavy = count(hurt, FirstWizardRules.HEAVY), medium = count(hurt, FirstWizardRules.MEDIUM);
        notes.add("moves " + moves + ", wounds " + hurt + String.format(Locale.ROOT, ", highest %.2f", highest));
        if (offFloor) fail.accept("its body left the arena or exceeded the height allowed for the current move");
        switch (name) {
            case "phase-change", "phase-jump" -> {
                notes.add(String.format(Locale.ROOT, "change began at t%d, hurt during it %d, box %.2f tall, jumps %d", changedAt, hurtDuring, boxHeight, jumps));
                if (changedAt < 0) fail.accept("the change never began");
                if (!facingCopy) fail.accept("the camera must return facing the copy");
                if (hurtDuring != 0) fail.accept("it should not be hurt during the change");
                if (!k.inPhaseTwo()) fail.accept("phase two should follow the change");
                if (Math.abs(boxHeight - (1.8 + FirstWizardRules.LIFT)) > .05) fail.accept("phase two's box should cover the raised body: " + boxHeight);
                List<Float> after = woundsAtChange < 0 ? List.of() : hurt.subList(Math.min(hurt.size(), woundsAtChange), hurt.size());
                if (name.equals("phase-change")) {
                    if (!held || !heldPhaseOne || !heldInHand) fail.accept("a blow past half should hold it at half, in phase one, while its Fireball finishes: held " + held + ", phase one " + heldPhaseOne + ", fireball " + heldInHand);
                    if (changedAt < com.anton.elementalwands.entity.firstwizard.spell.FireballSpell.TIMING.free() - 1) fail.accept("the change should wait for the Fireball to finish; began at " + changedAt);
                    if (count(after, FirstWizardRules.MEDIUM) != 1 || after.size() != 1) fail.accept("the full sweep should strike a standing player once; after the change began " + after);
                } else {
                    if (jumps < 1) fail.accept("the player should have jumped the sweep");
                    if (!after.isEmpty()) fail.accept("a timed jump should clear the full sweep; took " + after);
                }
            }
            case "phase-body" -> {
                notes.add(String.format(Locale.ROOT, "travelled %.1f", travelled));
                if (travelled < 4) fail.accept("fighting, phase two should move after its target; it moved " + travelled);
            }
            case "phase-death", "leap-death" -> {
                if (name.equals("phase-death")) {
                    notes.add("cloud at t" + cloudAt + ", client saw breath " + sawBreath);
                    if (cloudAt < 0) fail.accept("the flame should leave its cloud");
                    if (!sawBreath) fail.accept("the client never saw the plume linked to its collectible breath");
                } else {
                    notes.add(String.format(Locale.ROOT, "struck %.2f above floor, client saw mark %s", deathHeight, sawLeapMark));
                    if (deathAt < 0 || deathHeight < 4) fail.accept("the torn copy should die high in a leap aimed at the player");
                    if (!sawLeapMark) fail.accept("the client never saw the airborne leap's landing mark");
                    if (!hurt.isEmpty()) fail.accept("the dead copy landed a hit on the marked player " + hurt);
                }
                notes.add("death at t" + deathAt + ", cloud gone " + cloudGone + ", effects gone " + effectsGone);
                notes.add("torn death ticks " + dyingTicks + ", client clear " + clientClear);
                if (!cloudGone || !effectsGone) fail.accept("everything it left should be cleared when it dies: cloud gone " + cloudGone + ", effects gone " + effectsGone);
                if (k.isAlive()) fail.accept("it should have died");
                if (dyingTicks < 5) fail.accept("the client should see the torn copy dying for several ticks, saw " + dyingTicks);
                if (!clientClear) fail.accept("the copy, a spell effect or a breath cloud remained on the client");
            }
            case "slam-hit" -> { if (heavy != 1 || hurt.size() != 1) fail.accept("on the Slam's line: one heavy hit; took " + hurt); }
            case "slam-dodge" -> { if (!stepped || !hurt.isEmpty()) fail.accept("a step aside after the lock should dodge the Slam; took " + hurt); }
            case "sweep-stand" -> { if (medium != 1 || hurt.size() != 1) fail.accept("standing in the Sweep: one medium hit; took " + hurt); }
            case "sweep-jump" -> {
                notes.add("jumps " + jumps + " on charge");
                if (jumps < 1) fail.accept("the player should have jumped the Sweep");
                if (!hurt.isEmpty()) fail.accept("a timed jump should clear the Sweep; took " + hurt);
            }
            case "leap-hit" -> { if (heavy != 1 || hurt.size() != 1) fail.accept("in the landing circle: one heavy hit; took " + hurt); }
            case "leap-dodge" -> { if (!stepped || !hurt.isEmpty()) fail.accept("out of the circle after the mark: nothing; took " + hurt); }
            case "leap-pursuit" -> {
                if (moves.isEmpty() || !moves.getFirst().equals("leap") || highest < 4 || heavy != 1 || hurt.size() != 1)
                    fail.accept("a ranged phase-two opening should leap high and land once, got " + moves + ", " + highest + ", " + hurt);
            }
            case "leap-counter" -> {
                if (!stepped || !moves.equals(List.of("leap", "sweep")) || medium != 1 || hurt.size() != 1)
                    fail.accept("the sidestep should clear the landing and leave a jumpable Sweep, got " + moves + ", " + hurt);
            }
            case "flame-hit" -> {
                long burns = count(hurt, FirstWizardRules.FLAME);
                if (burns < 3) fail.accept("standing in the cone should burn about twice a second; burned " + burns + ": " + hurt);
                if (burns != hurt.size()) fail.accept("only the flame should hurt: " + hurt);
                if (burns > FlameSpell.BREATH / FirstWizardRules.FLAME_EVERY + 1) fail.accept("no more burns than the breath allows: " + burns);
            }
            case "flame-behind" -> {
                notes.add("landing " + (landing == null ? "none" : String.format(Locale.ROOT, "(%.1f, %.1f)", landing.x, landing.z)) + ", flame cast at t" + lastCast);
                if (!placedBehind) fail.accept("the player never got behind it");
                if (lastCast < 0 || !moves.contains("flame")) fail.accept("the Flame should follow the Leap");
                if (!hurt.isEmpty()) fail.accept("a player who dodged the landing and got behind it is untouched; took " + hurt);
            }
            case "flame-bottle" -> {
                List<Float> inCloud = woundsAtCloud < 0 ? List.of() : hurt.subList(Math.min(hurt.size(), woundsAtCloud), hurt.size());
                notes.add("cloud at t" + cloudAt + ", bottled " + bottled + ", wounds in the cloud " + inCloud);
                notes.add(String.format(Locale.ROOT, "visible breath radius %.2f to %.2f", widestCloud, narrowestCloud));
                // Passive shrink during this case is under half a block. The bottle must also be visible to the client.
                if (widestCloud - narrowestCloud < .60f) fail.accept("the plume did not track the bottled cloud");
                if (cloudAt < 0) fail.accept("the flame should leave a cloud");
                if (!bottled) fail.accept("a glass bottle used in the cloud should give dragon's breath");
                if (!inCloud.isEmpty()) fail.accept("the cloud itself should not hurt: " + inCloud);
            }
            case "purple-gate" -> {
                notes.add("purple early " + purpleEarly + ", below a quarter at t" + purpleAt);
                if (purpleEarly) fail.accept("Hollow Purple came above a quarter health");
                if (!purpleSeen) fail.accept("below a quarter health Hollow Purple should come");
            }
            case "purple-hit" -> {
                if (count(hurt, FirstWizardRules.PURPLE) != 1 || hurt.size() != 1) fail.accept("in the lane: one Hollow Purple hit; took " + hurt);
                if (effect(server.getOverworld(), home, HollowPurpleSpell.KIND) != null
                        || effect(server.getOverworld(), home, HollowPurpleSpell.LANE_KIND) != null)
                    fail.accept("the orb and its lane should disappear together after the collapse");
            }
            case "purple-dodge" -> { if (!stepped || !hurt.isEmpty()) fail.accept("out of the lane after the lock: nothing; took " + hurt); }
            case "phase-fireball" -> {
                if (!moves.contains("fireball")) fail.accept("in phase two it should still cast the Fireball from its hand; moves " + moves);
                if (heavy != 1 || hurt.size() != 1) fail.accept("a Fireball in phase two: one heavy hit; took " + hurt);
            }
            default -> {}
        }
        p.getInventory().clear();
    }

    private static long count(List<Float> hurt, float amount) { return hurt.stream().filter(w -> Math.abs(w - amount) < .01f).count(); }

    private static FirstWizardEffectEntity effect(net.minecraft.server.world.ServerWorld w, Vec3d near, String kind) {
        var found = w.getEntitiesByClass(FirstWizardEffectEntity.class, new Box(near, near).expand(70), e -> e.kind().equals(kind) && e.isAlive());
        return found.isEmpty() ? null : found.getFirst();
    }
}
