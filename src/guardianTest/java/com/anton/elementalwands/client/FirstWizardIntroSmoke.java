package com.anton.elementalwands.client;

import com.anton.elementalwands.client.blockink.CopyForming;
import com.anton.elementalwands.data.EWAttachments;
import com.anton.elementalwands.end.EndArena;
import com.anton.elementalwands.end.EndArenaManager;
import com.anton.elementalwands.end.EndEncounter;
import com.anton.elementalwands.end.EndGate;
import com.anton.elementalwands.end.EndIntro;
import com.anton.elementalwands.end.EndIntroTrack;
import com.anton.elementalwands.entity.firstwizard.FirstWizardEntity;
import com.anton.elementalwands.registry.ModItems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import javax.imageio.ImageIO;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.InactivityFpsLimit;
import net.minecraft.client.option.Perspective;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.Items;
import net.minecraft.particle.ParticlesMode;
import net.minecraft.resource.DataConfiguration;
import net.minecraft.resource.featuretoggle.FeatureFlags;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.Arm;
import net.minecraft.util.Hand;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.Difficulty;
import net.minecraft.world.GameMode;
import net.minecraft.world.GameRules;
import net.minecraft.world.gen.GeneratorOptions;
import net.minecraft.world.gen.WorldPresets;
import net.minecraft.world.level.LevelInfo;
import org.lwjgl.glfw.GLFW;

/**
 * The First Wizard's intro in a disposable integrated world, hidden and muted. A Survival player is taken to the End's
 * island by {@code /ew end begin} or, with -PwizardIntroPortal, directly through the portal admission path.
 * The full scene plays through its own camera with the real boss, a still at each
 * beat (and with -PwizardIntroVideo a frame every other tick). It checks: the player is held and unhurt; the pool is
 * overhead before and gone once the fight runs; the dragon is drawn during the scene and gone after it; the copy wears
 * the player's profile, is unformed until the pour, shows the player's skin from its first boot, and cannot be hurt
 * until the fight starts; the dragon's death is saved. After a wipe, the short scene plays through the handoff
 * to the fight. Another run ends when the only watcher skips it. {@code /ew end intro full} plays
 * the dragon again, and a reset and the boss's removal mid-scene each leave nobody held; a win leaves the sky empty.
 */
public final class FirstWizardIntroSmoke implements ClientModInitializer {
    private static final int EVERY = Integer.getInteger("wizardIntroEvery", 0);
    private static final int WIDTH = Integer.getInteger("wizardIntroWidth", 1280);
    private static final int HEIGHT = Integer.getInteger("wizardIntroHeight", 720);
    private static final int GUI_SCALE = Integer.getInteger("wizardIntroGuiScale", 0);
    private static final boolean GEAR = Boolean.getBoolean("wizardIntroGear");
    private static final boolean PORTAL = Boolean.getBoolean("wizardIntroPortal");
    private static final String COVER = "first-wizard-intro-portal-cover.png";
    private static volatile boolean admitted;
    private static int waitingFrames, uncovered;
    private static double firstVisible = -1;
    private static final Arm HAND = Boolean.getBoolean("wizardIntroLeft") ? Arm.LEFT : Arm.RIGHT;
    private static final Perspective HANDOFF = switch (System.getProperty("wizardIntroPerspective", "first")) {
        case "first" -> Perspective.FIRST_PERSON;
        case "back" -> Perspective.THIRD_PERSON_BACK;
        case "front" -> Perspective.THIRD_PERSON_FRONT;
        default -> throw new IllegalArgumentException("Invalid wizardIntroPerspective");
    };
    private static final FirstWizardIntroReel REEL = new FirstWizardIntroReel(WIDTH, HEIGHT);

    private final IntroAudioProbe audio = new IntroAudioProbe();
    private final FirstWizardIntroParty party = Boolean.getBoolean("wizardIntroParty") ? new FirstWizardIntroParty() : null;
    private boolean shoulderChecked, besideChecked;
    private int joinedStage;
    private boolean started, done;
    private int ticks, scene, stage, frames, lastStill = -1;
    private volatile String serverFailure;
    private volatile boolean portalReady;
    private volatile boolean flag, judged;
    private int sneakTicks, skipAt = -1, skipTicks;
    private final List<String> report = new ArrayList<>();
    private boolean sawDragon, sawCinematic, sawPoolBefore, checkedSkin, dragonGone;
    private int stillBeats;
    private float startHealth;

    public void onInitializeClient() {
        // The cinematic submits sound cues and checks Sneak at the start of the client tick.
        ClientTickEvents.START_CLIENT_TICK.register(c -> {
            if (PORTAL && stage == 0) WandWelcome.reset();
            if (stage == 5 && sneakTicks > 0 && !flag) skipAt = (int) Math.floor(FirstWizardIntroClient.sceneTime(0));
        });
        ClientTickEvents.END_CLIENT_TICK.register(this::tick);
    }

    /** Called by the disposable test mod after the game finishes drawing a native world frame. */
    public static void rendered(float delta) {
        REEL.frame(delta);
        if (!PORTAL || !admitted || firstVisible >= 0) return;
        var c = MinecraftClient.getInstance();
        if (c.world == null || c.world.getRegistryKey() != EndArena.WORLD || c.currentScreen != null || c.getOverlay() != null
                || c.player == null || c.player.isCreative() || c.player.isSpectator()) return;
        // Minecraft may keep the loading screen over the entire WAITING interval.
        if (FirstWizardIntroClient.waitingPool(delta) > 0) {
            if (!FirstWizardIntroClient.cinematic()) uncovered++;
            if (waitingFrames++ == 0) REEL.shot(c, COVER);
        } else if (FirstWizardIntroClient.cinematic()) firstVisible = FirstWizardIntroClient.sceneTime(delta);
    }

    private void tick(MinecraftClient c) {
        if (done || c.getOverlay() != null) return;
        try {
            if (++ticks > 24000) throw new AssertionError("First Wizard intro timeout at stage " + stage + " (" + EndEncounter.status() + ")");
            if (!started) {
                started = true; c.options.pauseOnLostFocus = false; c.options.tutorialStep = net.minecraft.client.tutorial.TutorialStep.NONE;
                // Muted before any world loads.
                c.options.getSoundVolumeOption(SoundCategory.MASTER).setValue(0.0);
                // GLFW takes window coordinates. A Retina display can have two framebuffer pixels per point.
                var window = c.getWindow();
                GLFW.glfwHideWindow(window.getHandle());
                GLFW.glfwSetWindowSize(window.getHandle(),
                        Math.round((float) WIDTH * window.getWidth() / window.getFramebufferWidth()),
                        Math.round((float) HEIGHT * window.getHeight() / window.getFramebufferHeight()));
                c.options.getFov().setValue(70);
                c.options.getViewDistance().setValue(Integer.getInteger("wizardIntroViewDistance", 12));
                c.options.getMainArm().setValue(HAND);
                c.options.getParticles().setValue(Boolean.getBoolean("wizardIntroMinimal") ? ParticlesMode.MINIMAL : ParticlesMode.ALL);
                c.options.getNarrator().setValue(net.minecraft.client.option.NarratorMode.OFF);
                c.getNarratorManager().clear();
                audio.listen(c, "end_intro", () -> (int) Math.floor(FirstWizardIntroClient.sceneTime(0)));
                if (party != null) party.listen();
                c.options.write();
                if (REEL.measuring()) {
                    // A hidden test window otherwise hits the idle frame cap partway through the scene.
                    c.options.getInactivityFpsLimit().setValue(InactivityFpsLimit.MINIMIZED);
                    c.options.getEnableVsync().setValue(false);
                    c.options.getMaxFps().setValue(120);
                }
                c.createIntegratedServerLoader().createAndStart("first-wizard-intro-" + System.currentTimeMillis(),
                        new LevelInfo("First Wizard intro verification", GameMode.SURVIVAL, false, Difficulty.NORMAL, true,
                                new GameRules(FeatureFlags.DEFAULT_ENABLED_FEATURES), DataConfiguration.SAFE_MODE),
                        new GeneratorOptions(4019L, false, false), WorldPresets::createTestOptions, null);
                return;
            }
            if (c.world == null || c.player == null || c.getServer() == null) return;
            if (serverFailure != null) throw new AssertionError(serverFailure);
            var server = c.getServer(); var uuid = c.player.getUuid();
            // Let vanilla dismiss its loading screen and keep the hotbar enabled during the portal cut.
            if (!PORTAL || stage >= 3) c.setScreen(null);
            WandWelcome.reset();
            c.options.hudHidden = !(PORTAL && firstVisible < 0) && !Boolean.getBoolean("wizardIntroHud");
            require(uncovered == 0, "A waiting frame exposed gameplay before the portal cut");
            boolean inEnd = c.world.getRegistryKey() == EndArena.WORLD;
            switch (stage) {
                case 0 -> { // wait for the island on the server, or visit it first without entering the fight
                    int t = scene++;
                    if (t > 2400) throw new AssertionError("Never reached the End's arena: " + EndEncounter.status());
                    if (PORTAL) {
                        if (!portalReady && t % 5 == 0) onServer(server, () -> {
                            var p = player(server, uuid);
                            if (t == 0) p.setAttached(EWAttachments.WELCOME_SEEN, true);
                            portalReady = p.isLoaded() && EndArenaManager.ready();
                        });
                        if (!portalReady || c.currentScreen != null) return;
                    } else if (!inEnd) {
                        if (t % 60 == 20) onServer(server, () -> {
                            var p = player(server, uuid);
                            p.setAttached(EWAttachments.WELCOME_SEEN, true);
                            // The idle visitor cannot look away from an Enderman during the loading check.
                            // Restore normal spawning as soon as the scripted visit ends.
                            server.getOverworld().getGameRules().get(GameRules.DO_MOB_SPAWNING).set(false, server);
                            run(server, p, "ew end enter");
                        });
                        return;
                    }
                    if (!PORTAL) require(!FirstWizardIntroClient.cinematic() && !FirstWizardIntroClient.frozen(),
                            "A Survival visitor at the same arrival as a fighter should keep their view");
                    if (arrivedAt < 0) {
                        arrivedAt = t;
                        // Vanilla clamps GUI scale to the current window. Set it after the resize has taken effect.
                        c.options.getGuiScale().setValue(GUI_SCALE);
                        c.onResolutionChanged();
                    }
                    if (!PORTAL && (t - arrivedAt < 160 || !c.worldRenderer.isTerrainRenderComplete())) return;
                    c.options.setPerspective(HANDOFF);
                    var window = c.getWindow();
                    String dimensions = window.getFramebufferWidth() + "x" + window.getFramebufferHeight();
                    require(window.getFramebufferWidth() == WIDTH && window.getFramebufferHeight() == HEIGHT,
                            "Expected a " + WIDTH + "x" + HEIGHT + " framebuffer, got " + dimensions);
                    require(GUI_SCALE == 0 || window.getScaleFactor() == GUI_SCALE,
                            "Expected GUI scale " + GUI_SCALE + ", got " + window.getScaleFactor());
                    report.add(dimensions + ", GUI " + window.getScaledWidth() + "x" + window.getScaledHeight() + " at " + window.getScaleFactor() + "x"
                            + ", view " + c.options.getViewDistance().getValue() + ", particles " + c.options.getParticles().getValue()
                            + ", hand " + HAND + ", handoff " + HANDOFF);
                    if (!PORTAL) {
                        sawPoolBefore = FirstWizardIntroClient.waitingPool(0) > .99 && FirstWizardIntroClient.scene() == null;
                        still(c, "first-wizard-intro-pool-waiting.png");
                        require(sawPoolBefore, "The pool should hang over the island before the first fight");
                        require(!c.player.isCreative() && !c.player.isSpectator(), "Expected a Survival visitor");
                        report.add("Survival visitor kept the normal view on arrival");
                    }
                    require(!EndArenaManager.dragonDead(server), "A new world's dragon should be alive");
                    next();
                }
                case 1 -> { // the full scene for a Survival player
                    require(c.player.isAlive() && c.player.deathTime == 0, "Visitor died before the intro on the client");
                    if (scene == 0) REEL.begin("full");
                    if (scene++ == 0) onServer(server, () -> {
                        var p = player(server, uuid);
                        require(p.isAlive() && p.deathTime == 0, "Visitor died before the intro on the server");
                        if (!PORTAL) server.getOverworld().getGameRules().get(GameRules.DO_MOB_SPAWNING).set(true, server);
                        p.setMainArm(HAND);
                        if (GEAR) equipWatcher(p);
                        if (PORTAL) {
                            require(p.getEntityWorld() == server.getOverworld() && !p.isCreative() && !p.isSpectator(),
                                    "Expected the first Survival crossing from the Overworld");
                            var target = EndGate.target(server.getOverworld(), p, p.getBlockPos());
                            require(target != null && p.teleportTo(target) != null && p.getEntityWorld() == server.getWorld(EndArena.WORLD),
                                    "The End portal did not admit the Survival player");
                            admitted = true;
                        } else run(server, p, "ew end begin");
                    });
                    if (scene > 600) throw new AssertionError("The intro never began: " + EndEncounter.status());
                    if (EndIntro.running() == null || FirstWizardIntroClient.scene() == null) return;
                    require(EndIntro.running().full(), "The first intro in a world should be the full one");
                    startHealth = c.player.getHealth();
                    onServer(server, () -> {
                        var p = player(server, uuid);
                        FirstWizardEntity copy = EndIntro.running().copy();
                        require(EndIntro.watching(p), "The player is not held by the intro");
                        require(copy.profile().getGameProfile().id().equals(p.getUuid()), "The copy should wear the first player's profile; it wears " + copy.profile());
                        require(copy.getMainArm() == HAND, "The copy should wear the player's " + HAND + " hand");
                        require(copy.formed() < .01f, "The copy should not have formed before the pour; formed " + copy.formed());
                    });
                    next();
                }
                case 2 -> { // through the full scene's own camera
                    EndIntroTrack.Scene track = EndIntroTrack.get().scene(true);
                    double st = FirstWizardIntroClient.sceneTime(0);
                    int t = (int) Math.floor(st);
                    if (FirstWizardIntroClient.cinematic()) sawCinematic = true;
                    if (st >= 0) {
                        if (FirstWizardIntroDragon.shown()) sawDragon = true;
                        require(c.player.isAlive() && c.player.deathTime == 0, "The watcher died during the full scene");
                        stills(c, track, t, true);
                        if (EVERY > 0 && t % EVERY == 0 && t != lastFrame) { lastFrame = t; REEL.shot(c, String.format(Locale.ROOT, "intro-%05d.png", t / EVERY)); frames++; }
                        if (!flag && t >= 40 && t < track.beat("under")) {
                            flag = true;
                            checkHeld(server, uuid, true);
                            if (party != null) onServer(server, () -> party.join(server, player(server, uuid), false));
                        }
                        if (party != null && t >= track.beat("under") && !shoulderChecked) {
                            shoulderChecked = true;
                            report.add(party.shoulderResult());
                            onServer(server, () -> party.bothHeld(server, player(server, uuid), false));
                        }
                        if (t == track.beat("breath")) require(FirstWizardIntroDragon.shown(), "The dragon should be drawn as it breathes into the pool");
                        if (t >= track.beat("burst") + 20 && t < track.beat("burst") + 24) {
                            require(!FirstWizardIntroDragon.shown(), "The dragon should be gone after it bursts");
                            dragonGone = true;
                        }
                        if (t == track.beat("death") + 10) onServer(server, () -> require(EndArenaManager.dragonDead(server), "The dragon's death should be saved"));
                        // A server clock correction can skip a tick. Still check the very first sliver of the boot.
                        if (!checkedSkin && t >= track.beat("form") + 4 && t <= track.beat("form") + 6) {
                            checkedSkin = true;
                            checkSkin(c);
                        }
                        if (t == track.beat("form") + 60) { flag = false; checkHeld(server, uuid, true); }
                        if (t == track.beat("formed") - 30) tryHurtCopy(server, uuid);
                    }
                    // Over: the fight runs, the player is let go, the sky is empty.
                    if (EndIntro.running() == null && FirstWizardIntroClient.scene() == null && st < 0) {
                        audio.writeCues(Path.of("intro-full-cues.tsv"));
                        audio.verify(IntroScores.end(track));
                        if (PORTAL) {
                            require(firstVisible >= 0, "The portal scene never appeared after the loading screen");
                            report.add(String.format(Locale.ROOT, "Survival portal, %d covered waiting frames, first visible scene tick %.2f", waitingFrames, firstVisible));
                        }
                        require(sawCinematic, "The intro never took this client's camera");
                        require(sawDragon && dragonGone, "The dragon should be drawn during the scene and gone after it");
                        require(stillBeats >= 20, "Too few story beats observed: " + stillBeats);
                        require(checkedSkin, "Never checked the copy's skin as its first boot formed");
                        require(c.player.getHealth() >= startHealth, "The player was hurt during the intro");
                        onServer(server, () -> {
                            var p = player(server, uuid);
                            require(!EndIntro.watching(p), "The intro did not let go");
                            require(EndEncounter.boss() instanceof FirstWizardEntity copy && copy.isBossAggressive() && copy.formed() >= 1,
                                    "The fight should follow the intro with the copy whole");
                        });
                        report.add("full scene " + track.length() + " ticks played through its own camera, " + stillBeats + " story beats");
                        next();
                    }
                    if (scene++ > track.length() + 600) throw new AssertionError("The full intro never ended");
                }
                case 3 -> { // the fight runs: the sky is empty; then a wipe, and the pool returns
                    int t = scene++;
                    if (t == 10) {
                        require(FirstWizardIntroClient.waitingPool(0) == 0 && FirstWizardIntroClient.scene() == null, "The sky should be empty while the fight runs");
                        checkHandoff(c, "full intro");
                        still(c, "first-wizard-intro-fight-sky-empty.png");
                    }
                    if (t == 30) onServer(server, () -> player(server, uuid).changeGameMode(GameMode.CREATIVE));    // nobody left standing: a wipe
                    if (t == 120) {
                        require(!EndEncounter.running(), "The wipe did not end the fight");
                        require(FirstWizardIntroClient.waitingPool(0) > .5, "The pool should be back over the island after a wipe");
                    }
                    if (t == 160) { still(c, "first-wizard-intro-pool-after-wipe.png"); report.add("sky empty during the fight; pool back after a wipe"); next(); }
                }
                case 4, 5 -> { // Watch the full transformation on a return visit, then skip it on a separate attempt.
                    boolean skip = stage == 5;
                    int t = scene++;
                    if (t == 0 && !skip) REEL.begin("short");
                    if (t == 0) onServer(server, () -> { var p = player(server, uuid); p.changeGameMode(GameMode.SURVIVAL); run(server, p, "ew end begin"); });
                    EndIntroTrack.Scene track = EndIntroTrack.get().scene(false);
                    double st = FirstWizardIntroClient.sceneTime(0);
                    // Exercise the actual client hold and skip packet. The server may start combat immediately.
                    if (skip && !flag && sneakTicks > 0 && FirstWizardIntroClient.skipped()) {
                        c.options.sneakKey.setPressed(false);
                        require(sneakTicks == 16 && skipAt >= 0, "Unexpected Sneak hold: " + sneakTicks + " ticks at " + skipAt);
                        flag = true;
                    }
                    if (st >= 0) {
                        require(!FirstWizardIntroClient.scene().full(), "A later attempt should play only the condensing");
                        require(!FirstWizardIntroDragon.shown(), "No dragon in a later attempt");
                        // Stand apart on the retry. On the skip attempt, stay on the shared portal mark.
                        if (party != null && st >= 10 && joinedStage != stage) {
                            joinedStage = stage;
                            onServer(server, () -> party.join(server, player(server, uuid), !skip));
                        }
                        if (!skip && party != null) {
                            if ((int) st == 60) still(c, "first-wizard-intro-party-beside.png");
                            if (st >= 95 && !besideChecked) {
                                besideChecked = true;
                                onServer(server, () -> party.bothHeld(server, player(server, uuid), false));
                            }
                        }
                        if (!skip) {
                            stills(c, track, (int) Math.floor(st), false);
                            if (st >= track.beat("return")) flag = true;
                        } else if (st >= 225 && !flag) {
                            if (sneakTicks == 0 && FirstWizardIntroReel.FRAME_TIMES) REEL.begin("skip");
                            require(++sneakTicks <= 16, "Holding Sneak did not skip the intro");
                            if (sneakTicks == 13) still(c, "first-wizard-intro-skip-hold.png");
                            c.options.sneakKey.setPressed(true);
                        } else if (flag) {
                            require(st < skipAt + 100, "The server never acted on the skip packet");
                            // The skip transition uses tick count even if the scene clock is correcting a drift.
                            if (++skipTicks == 4) still(c, "first-wizard-intro-skip-dip.png");
                            if (party != null && skipTicks == 20) {
                                still(c, "first-wizard-intro-party-waiting.png");
                                report.add(party.waitingResult());
                                onServer(server, () -> party.bothHeld(server, player(server, uuid), true));
                            }
                        }
                    }
                    if (flag && !judged && EndIntro.running() == null && st < 0) {
                        if (skip && party != null) require(skipTicks >= 20, "The first skip ended the other player's scene");
                        judged = true;
                        onServer(server, () -> {
                            var p = player(server, uuid);
                            require(!EndIntro.watching(p), "The repeat intro did not release its watcher");
                            require(EndEncounter.boss() instanceof FirstWizardEntity copy && copy.isBossAggressive() && copy.formed() >= 1,
                                    "The fight should start with the copy whole after a repeat intro");
                            if (skip && party != null) party.released(server, p);
                        });
                        scene = 1000;
                    }
                    if (judged && scene == 1010) {
                        checkHandoff(c, skip ? "skipped intro" : "short intro");
                        if (skip) still(c, "first-wizard-intro-skip-landed.png");
                        require(FirstWizardIntroClient.waitingPool(0) == 0, "The repeat intro should leave the sky empty");
                        var cues = IntroScores.end(track);
                        if (!skip) audio.writeCues(Path.of("intro-short-cues.tsv"));
                        audio.verify(skip ? cues.stream().filter(cue -> cue.tick() <= skipAt).toList() : cues);
                        report.add(skip ? "holding Sneak for " + sneakTicks + " ticks skipped at " + skipAt
                                + (party == null ? " and started combat" : ", the second vote released both players into combat")
                                : "short scene played through all " + track.length() + " ticks without the dragon");
                        onServer(server, () -> player(server, uuid).changeGameMode(GameMode.CREATIVE));
                    }
                    if (judged && scene == 1100) { require(!EndEncounter.running(), "The wipe did not end the fight"); next(); }
                    if (t > 1500 && !judged) throw new AssertionError("The short intro never ended: " + EndEncounter.status());
                }
                case 6 -> { // /ew end intro full, cut short by a reset
                    int t = scene++;
                    if (t == 0) onServer(server, () -> { var p = player(server, uuid); p.changeGameMode(GameMode.SURVIVAL); run(server, p, "ew end intro full"); });
                    if (!flag && t > 900) throw new AssertionError("/ew end intro full never reached its dragon: " + EndEncounter.status());
                    if (!flag && EndIntro.running() != null && EndIntro.running().clock() > 200 && FirstWizardIntroDragon.shown()) {
                        require(EndIntro.running().full(), "/ew end intro full should play the dragon again");
                        flag = true;
                        scene = 1000;
                        onServer(server, () -> run(server, player(server, uuid), "ew end reset"));
                    }
                    if (scene == 1040) cutShortLeftNobodyHeld(c, server, uuid, "a reset");
                    if (scene == 1060) next();
                }
                case 7 -> { // the boss removed mid-scene
                    int t = scene++;
                    if (t == 0) onServer(server, () -> { var p = player(server, uuid); p.changeGameMode(GameMode.SURVIVAL); run(server, p, "ew end begin"); });
                    if (!flag && t > 900) throw new AssertionError("The intro did not start again: " + EndEncounter.status());
                    if (!flag && EndIntro.running() != null && EndIntro.running().clock() > 100) {
                        flag = true;
                        scene = 1000;
                        onServer(server, () -> EndIntro.running().copy().discard());
                    }
                    if (scene == 1040) cutShortLeftNobodyHeld(c, server, uuid, "the boss's removal");
                    if (scene == 1060) next();
                }
                case 8 -> { // a win: the sky stays empty
                    int t = scene++;
                    if (t == 0) onServer(server, () -> { var p = player(server, uuid); p.changeGameMode(GameMode.SURVIVAL); run(server, p, "ew end begin"); });
                    if (!judged && t > 1500) throw new AssertionError("The fight to win never started: " + EndEncounter.status());
                    if (!flag && EndIntro.running() != null && EndIntro.running().clock() > EndIntro.SKIP_AFTER + 5) {
                        flag = true;
                        onServer(server, () -> EndIntro.skip(player(server, uuid)));
                    }
                    if (flag && !judged && EndIntro.running() == null && EndEncounter.boss() instanceof FirstWizardEntity copy && copy.isBossAggressive()) {
                        judged = true;
                        scene = 1000;
                        onServer(server, () -> {
                            FirstWizardEntity won = (FirstWizardEntity) EndEncounter.boss();
                            won.damage((ServerWorld) won.getEntityWorld(), won.getDamageSources().outOfWorld(), Float.MAX_VALUE);
                        });
                    }
                    if (scene == 1100) {
                        require(EndArenaManager.defeated(), "The win was not saved: " + EndEncounter.status());
                        require(FirstWizardIntroClient.waitingPool(0) == 0 && FirstWizardIntroClient.scene() == null, "The sky should stay empty after the win");
                        still(c, "first-wizard-intro-after-win.png");
                        report.add("after the win the sky stays empty");
                        next();
                    }
                }
                case 9 -> {
                    if (!REEL.pending()) finish(c);
                    else if (scene++ > 400) throw new AssertionError("Intro screenshots did not finish writing");
                }
                default -> {}
            }
        } catch (Throwable e) {
            try { Files.writeString(Path.of("FIRST_WIZARD_INTRO_FAILED.txt"), e + "\n"); } catch (Exception ignored) {}
            e.printStackTrace();
            done = true; c.scheduleStop();
        }
    }

    private int lastFrame = -1, arrivedAt = -1;

    /** A still a little into each shot, and at the moments that carry the story. */
    private void stills(MinecraftClient c, EndIntroTrack.Scene track, int t, boolean full) {
        if (t == lastStill) return;
        String[] full_ = {"miss", "lash+9", "arrive+4", "arrive+40", "wound+5", "arrive+104",
                "spit+6", "repel+4", "under+64", "under+111", "skim", "skim+7", "turn+60",
                "breath+12", "bloom+6", "bloom+13", "breath+40", "breath+70", "bloom_full", "flee", "back+1", "back+6", "catch+12",
                "death+50", "death+120", "burst+2", "burst+30", "quiet+50", "sag+50", "sag+70", "touch+4",
                "form+30", "form+90", "form+117", "form+170", "form+196", "form+240", "strand+18", "raise+30",
                "title+40", "return+20", "return+40", "return+54"};
        String[] short_ = {"waiting+60", "sag+50", "form+90", "form+170", "strand+18", "raise+30",
                "title+40", "return+20", "return+40", "return+54"};
        for (String spec : full ? full_ : short_) {
            String[] parts = spec.split("\\+");
            int at = track.beat(parts[0]) + (parts.length > 1 ? Integer.parseInt(parts[1]) : 0);
            if (t == at) {
                lastStill = t;
                still(c, "first-wizard-intro-" + (full ? "" : "short-") + spec.replace('+', '-') + ".png");
            }
        }
        if (full && t == 20) { lastStill = t; still(c, "first-wizard-intro-island.png"); }
    }

    private void still(MinecraftClient c, String name) { REEL.shot(c, name); stillBeats++; }

    /** Stress the watcher silhouette and the final glide past the player's eyes with real gear. */
    private static void equipWatcher(ServerPlayerEntity p) {
        p.equipStack(EquipmentSlot.HEAD, Items.DIAMOND_HELMET.getDefaultStack());
        p.equipStack(EquipmentSlot.CHEST, Items.ELYTRA.getDefaultStack());
        p.equipStack(EquipmentSlot.LEGS, Items.NETHERITE_LEGGINGS.getDefaultStack());
        p.equipStack(EquipmentSlot.FEET, Items.NETHERITE_BOOTS.getDefaultStack());
        p.setStackInHand(Hand.MAIN_HAND, ModItems.FRACTURED_WAND.getDefaultStack());
        p.setStackInHand(Hand.OFF_HAND, Items.SHIELD.getDefaultStack());
    }

    private void checkHandoff(MinecraftClient c, String after) {
        REEL.end();
        require(!BossIntroCamera.frozen() && !FirstWizardIntroClient.cinematic() && c.getCameraEntity() == c.player,
                "The camera should be the player's after " + after);
        var camera = c.gameRenderer.getCamera();
        require(c.options.getPerspective() == HANDOFF && camera.isThirdPerson() == !HANDOFF.isFirstPerson(),
                "The camera did not return to " + HANDOFF + " after " + after);
        boolean front = HANDOFF == Perspective.THIRD_PERSON_FRONT;
        float yaw = c.player.getYaw() + (front ? 180 : 0), pitch = c.player.getPitch() * (front ? -1 : 1);
        require(Math.abs(MathHelper.wrapDegrees(camera.getYaw() - yaw)) < 2 && Math.abs(camera.getPitch() - pitch) < 2,
                "The camera faces " + camera.getYaw() + ", " + camera.getPitch() + " instead of " + yaw + ", " + pitch + " after " + after);
    }

    private void checkHeld(MinecraftServer server, UUID uuid, boolean expect) {
        onServer(server, () -> {
            var p = player(server, uuid);
            require(EndIntro.watching(p) == expect, "The player should " + (expect ? "" : "not ") + "be held by the intro");
            require(p.getHealth() >= p.getMaxHealth(), "The player was hurt during the intro: " + p.getHealth());
            require(p.getEntityPos().distanceTo(EndArena.arrival()) < .3, "The player should be held at the arrival; they are at " + p.getEntityPos());
        });
    }

    /** At its first boot the copy already wears the player's own skin, loaded. */
    private void checkSkin(MinecraftClient c) {
        FirstWizardEntity copy = c.world.getEntityById(FirstWizardIntroClient.sceneCopy()) instanceof FirstWizardEntity e ? e : null;
        require(copy != null, "The copy is not on this client at its first boot");
        require(copy.getMainArm() == HAND, "The copy's wand arm did not reach this client");
        if (GEAR) {
            require(c.player.getEquippedStack(EquipmentSlot.CHEST).isOf(Items.ELYTRA)
                    && c.player.getMainHandStack().isOf(ModItems.FRACTURED_WAND)
                    && c.player.getOffHandStack().isOf(Items.SHIELD), "Watcher equipment did not reach the client");
            require(!c.player.getAbilities().flying && !c.player.isGliding(), "The held watcher is still flying");
            report.add("watcher equipped with armour, Elytra, wand and shield");
        }
        float formed = CopyForming.formed(copy, 0);
        require(formed > 0 && formed < .1f, "The copy should be at its first boot; formed " + formed);
        var future = c.getPlayerSkinCache().getFuture(copy.profile());
        require(future.isDone(), "The copy's skin is still loading at its first boot");
        var skin = c.getPlayerSkinCache().get(copy.profile()).getTextures().body().texturePath();
        require(skin.equals(c.player.getSkin().body().texturePath()), "The copy's first boot wears " + skin + ", not the player's " + c.player.getSkin().body().texturePath());
        report.add("the copy's first boot wears the player's skin (" + skin + ")");
    }

    /** During the scene the copy cannot be hurt, even by the player it copies. */
    private void tryHurtCopy(MinecraftServer server, UUID uuid) {
        onServer(server, () -> {
            var p = player(server, uuid);
            FirstWizardEntity copy = EndIntro.running().copy();
            float before = copy.getHealth();
            boolean hurt = copy.damage((ServerWorld) copy.getEntityWorld(), copy.getDamageSources().playerAttack(p), 50);
            hurt |= copy.damage((ServerWorld) copy.getEntityWorld(), copy.getDamageSources().magic(), 50);
            require(!hurt && copy.getHealth() == before, "The copy was hurt during the intro");
        });
    }

    private void cutShortLeftNobodyHeld(MinecraftClient c, MinecraftServer server, UUID uuid, String how) {
        require(!BossIntroCamera.frozen() && !FirstWizardIntroClient.cinematic(), "Cut short by " + how + ", the client is still held");
        onServer(server, () -> {
            var p = player(server, uuid);
            require(EndIntro.running() == null && !EndIntro.watching(p), "Cut short by " + how + ", the intro still holds the player");
            require(!EndEncounter.running(), "Cut short by " + how + ", the fight should end as a wipe does");
            p.changeGameMode(GameMode.CREATIVE);
        });
        report.add("cut short by " + how + ": nobody held, the fight over");
    }

    private void finish(MinecraftClient c) throws Exception {
        REEL.write(report);
        if (!FirstWizardIntroReel.FRAME_TIMES) {
            if (waitingFrames > 0) {
                var cover = ImageIO.read(Path.of("screenshots", COVER).toFile());
                // Sample the playfield and hotbar, clear of vanilla toasts in the upper right.
                for (int y = HEIGHT / 3; y < HEIGHT; y += 4) for (int x = WIDTH / 4; x < WIDTH * 3 / 4; x += 4)
                    if ((cover.getRGB(x, y) & 0xFFFFFF) != 0) throw new AssertionError("Portal cover leaked terrain or HUD at " + x + ", " + y);
            }
            var still = ImageIO.read(Path.of("screenshots", "first-wizard-intro-after-win.png").toFile());
            require(still != null && still.getWidth() == WIDTH && still.getHeight() == HEIGHT,
                    "Expected a native " + WIDTH + "x" + HEIGHT + " PNG");
        }
        Files.writeString(Path.of("FIRST_WIZARD_INTRO_PASSED.txt"), "The First Wizard's intro: " + String.join("; ", report)
                + (frames > 0 ? "; " + frames + " video frames (intro-*.png)" : "")
                + (FirstWizardIntroReel.FRAME_TIMES ? ". Timed without screenshots.\n" : ". Stills in screenshots/.\n"));
        done = true; c.scheduleStop();
    }

    private void next() { stage++; scene = 0; flag = false; judged = false; lastStill = -1; }

    private void onServer(MinecraftServer server, Runnable action) {
        server.execute(() -> {
            try { action.run(); }
            catch (Throwable e) { serverFailure = e.toString(); }
        });
    }

    private static void run(MinecraftServer server, ServerPlayerEntity p, String command) {
        server.getCommandManager().parseAndExecute(p.getCommandSource(), command);
    }
    private static ServerPlayerEntity player(MinecraftServer server, UUID id) { return server.getPlayerManager().getPlayer(id); }
    private static void require(boolean b, String why) { if (!b) throw new AssertionError(why); }
}
