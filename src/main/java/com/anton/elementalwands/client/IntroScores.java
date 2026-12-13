package com.anton.elementalwands.client;

import static com.anton.elementalwands.entity.necromancer.NecromancerIntro.*;
import static com.anton.elementalwands.registry.ModSounds.*;

import com.anton.elementalwands.client.IntroSoundPlayer.Cue;
import com.anton.elementalwands.end.EndIntroTrack;
import com.anton.elementalwands.summit.StormRocIntroTrack;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Listener-relative cues on each watcher's camera clock. Short contacts on the
 * summit and the crypt's expanding ring of braziers stay in the world. */
final class IntroScores {
    private IntroScores() {}

    static List<Cue> crypt() {
        return List.of(
                new Cue(0, CINEMATIC_NECROMANCER_INTRO_BEGIN_MOOD, .58f),
                new Cue(12, CINEMATIC_NECROMANCER_INTRO_VICTIM_GROAN, .67f),
                new Cue(44, CINEMATIC_NECROMANCER_INTRO_VICTIM_GROAN, .58f),
                new Cue(ARCH, CINEMATIC_NECROMANCER_INTRO_ARCH_CRY, .72f),
                new Cue(ARCH, CINEMATIC_NECROMANCER_INTRO_ARCH_SOUL, .55f),
                new Cue(PULL, CINEMATIC_NECROMANCER_INTRO_PULL_STAFF, .8f),
                new Cue(PULL, CINEMATIC_NECROMANCER_INTRO_PULL_SHRIEK, .49f),
                new Cue(PULL + 16, CINEMATIC_NECROMANCER_INTRO_PULL_CRY, .64f),
                new Cue(FREE, CINEMATIC_NECROMANCER_INTRO_RIP_DEATH, .71f),
                new Cue(FREE, CINEMATIC_NECROMANCER_INTRO_RIP_SHRIEK, .53f),
                new Cue(FREE, CINEMATIC_NECROMANCER_INTRO_RIP_SOUL, .84f),
                new Cue(CRUMBLE, CINEMATIC_NECROMANCER_INTRO_CRUMBLE_RATTLE, .67f),
                new Cue(CRUMBLE, CINEMATIC_NECROMANCER_INTRO_CRUMBLE_BONES, .59f),
                new Cue(SOUL_ARRIVE, CINEMATIC_NECROMANCER_INTRO_SOUL_ARRIVE_FLARE, .85f),
                new Cue(SOUL_ARRIVE, CINEMATIC_NECROMANCER_INTRO_SOUL_ARRIVE_CHARGE, .76f),
                new Cue(EYES, CINEMATIC_NECROMANCER_INTRO_EYES_IGNITE, .68f),
                new Cue(EYES, CINEMATIC_NECROMANCER_INTRO_EYES_HEARTBEAT, .89f),
                new Cue(TURN, CINEMATIC_NECROMANCER_INTRO_TURN_ROBE, .78f),
                new Cue(LEVEL, CINEMATIC_NECROMANCER_INTRO_LEVEL_ROAR, .87f),
                new Cue(SLAM, CINEMATIC_NECROMANCER_INTRO_SLAM_IMPACT, 1f),
                new Cue(SLAM, CINEMATIC_NECROMANCER_INTRO_SLAM_FLARE, .6f),
                new Cue(SLAM, CINEMATIC_NECROMANCER_INTRO_SLAM_FIRE, .57f),
                new Cue(TITLE, CINEMATIC_NECROMANCER_INTRO_TITLE, .85f));
    }

    static List<Cue> summit(StormRocIntroTrack track) {
        return List.of(
                new Cue(0, CINEMATIC_STORM_ROC_INTRO_AERIE, .61f),
                new Cue(track.beat("summit"), CINEMATIC_STORM_ROC_INTRO_STORM_BED, .64f),
                new Cue(track.beat("title"), CINEMATIC_STORM_ROC_INTRO_TITLE, .94f));
    }

    static List<Cue> end(EndIntroTrack.Scene scene) {
        List<Cue> cues = new ArrayList<>();
        if (scene.full()) {
            cues.add(new Cue(0, CINEMATIC_END_INTRO_ISLAND, .72f));
            cues.add(new Cue(scene.beat("arrive"), CINEMATIC_END_INTRO_ARRIVAL, .78f));
            cues.add(new Cue(300, CINEMATIC_END_INTRO_DRAGON_GROWL, .82f));
            cues.add(new Cue(scene.beat("turn") + 30, CINEMATIC_END_INTRO_WINGS, .79f));
            cues.add(new Cue(scene.beat("turn") + 60, CINEMATIC_END_INTRO_WINGS, .92f));
            cues.add(new Cue(scene.beat("breath"), CINEMATIC_END_INTRO_BREATH, .86f));
            cues.add(new Cue(scene.beat("bloom") + 20, CINEMATIC_END_INTRO_BLOOM_CHARGE, .82f));
            cues.add(new Cue(scene.beat("hover") + 120, CINEMATIC_END_INTRO_DRAGON_GROWL, .72f));
            cues.add(new Cue(scene.beat("back"), CINEMATIC_END_INTRO_COUNTERSHOT, .94f));
            cues.add(new Cue(scene.beat("back"), CINEMATIC_END_INTRO_DRAIN, .63f));
            for (int hit : scene.hits()) cues.add(new Cue(hit, CINEMATIC_END_INTRO_HURT, .74f));
            cues.add(new Cue(scene.beat("death"), CINEMATIC_END_INTRO_DEATH, .92f));
            cues.add(new Cue(scene.beat("burst"), CINEMATIC_END_INTRO_BURST, 1f));
        }
        cues.add(new Cue(scene.full() ? scene.beat("quiet") : 0, CINEMATIC_END_INTRO_POOL, .77f));
        cues.add(new Cue(scene.beat("sag"), CINEMATIC_END_INTRO_SAG, .78f));
        cues.add(new Cue(scene.beat("touch"), CINEMATIC_END_INTRO_SPLASH, .91f));
        cues.add(new Cue(scene.beat("touch"), CINEMATIC_END_INTRO_SPREAD, .65f));
        for (int t = scene.beat("form") + 40; t < scene.beat("formed"); t += 40)
            cues.add(new Cue(t, CINEMATIC_END_INTRO_FORM, .52f));
        cues.add(new Cue(scene.beat("strand"), CINEMATIC_END_INTRO_STRAND, .86f));
        cues.add(new Cue(scene.beat("formed"), CINEMATIC_END_INTRO_FORMED, .94f));
        cues.add(new Cue(scene.beat("raise") + 10, CINEMATIC_END_INTRO_RAISE, .82f));
        cues.add(new Cue(scene.beat("title"), CINEMATIC_END_INTRO_TITLE, .94f));
        cues.sort(Comparator.comparingInt(Cue::tick));
        return cues;
    }
}
