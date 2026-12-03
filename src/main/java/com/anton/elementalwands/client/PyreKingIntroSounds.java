package com.anton.elementalwands.client;

import static com.anton.elementalwands.registry.ModSounds.*;

import com.anton.elementalwands.entity.pyreking.PyreKingIntroTrack;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.TreeSet;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.MovingSoundInstance;
import net.minecraft.client.sound.SoundInstance;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;

/**
 * The Pyre King intro's sound, played on this client on the scene's clock. Every cue is heard at
 * the listener rather than from a place in the hall: the scene was mixed as one piece against its
 * camera, and its heavy blows carry the hall's echo in their files, so distance would only
 * unbalance it. {@code tools/sound/preview_pyre_king_intro.py} mirrors this schedule to render the
 * mix for review; change both together. The files come from {@code tools/sound/pyre_king_intro.py}
 * and are timed to the baked track's beats.
 * <p>
 * Skipping, or the scene being called off, fades it out; a scene that runs to its end lets the
 * last blows and the hall's hum ring on into the fight.
 */
public final class PyreKingIntroSounds {
    /** A cue this many ticks late or more (a stall, a late start) is dropped rather than heard off its frame. */
    private static final int LATE = 10;
    private static final int FADE = 10;
    private static final List<Playing> PLAYING = new ArrayList<>();
    private static List<Cue> schedule;
    private static int next;

    private PyreKingIntroSounds() {}

    /** One sound of the scene: the tick it starts on, what plays and how loud (at most 1). */
    private record Cue(int tick, SoundEvent sound, float volume) {}

    /** A scene starts on this client: anything left of an earlier one stops. */
    static void begin(MinecraftClient client) {
        stop(client);
        next = 0;
    }

    /** Plays every cue whose tick the scene has reached. */
    static void tick(MinecraftClient client, double time) {
        if (schedule == null) schedule = schedule(PyreKingIntroTrack.get());
        while (next < schedule.size() && schedule.get(next).tick() <= time) {
            Cue cue = schedule.get(next++);
            if (time - cue.tick() >= LATE) continue;
            Playing sound = new Playing(cue);
            PLAYING.add(sound);
            client.getSoundManager().play(sound);
        }
    }

    /** The player skipped, or the scene was called off: everything fades out. */
    static void fade() {
        for (Playing sound : PLAYING) sound.fade();
        PLAYING.clear();
    }

    /** Cut off at once: the world is gone or a new scene begins. */
    static void stop(MinecraftClient client) {
        for (Playing sound : PLAYING) client.getSoundManager().stop(sound);
        PLAYING.clear();
    }

    private static List<Cue> schedule(PyreKingIntroTrack track) {
        List<Cue> cues = new ArrayList<>();
        int pulse = track.beat("pulse"), awaken = track.beat("awaken"), ignite = track.beat("ignite"), rise = track.beat("rise");
        cues.add(new Cue(0, CINEMATIC_PYRE_KING_INTRO_HALL_BED, .17f));          // the whole scene's room, swelling and dropping with it
        // Iron cooling in the dark, and twice a chain of the web shifting its weight.
        for (int t = 20, i = 0; t < track.beat("burn"); t += 46, i++) {
            if (i == 2 || i == 5) cues.add(new Cue(t, CINEMATIC_PYRE_KING_INTRO_CHAIN_CREAK, .16f));
            else if (Math.abs(t - pulse) > 10) cues.add(new Cue(t, CINEMATIC_PYRE_KING_INTRO_IRON_TICK, .25f));
        }
        cues.add(new Cue(pulse - 8, CINEMATIC_PYRE_KING_INTRO_SHARD_PULSE, .65f));  // its beat is 0.4 s into the file
        PyreKingIntroTrack.Chain[] chains = track.chains();
        for (int i = 0; i < chains.length; i++) {
            cues.add(new Cue(chains[i].heat(), CINEMATIC_PYRE_KING_INTRO_CHAIN_HEAT, .18f));
            if (!chains[i].sword()) cues.add(new Cue(chains[i].parts(), CINEMATIC_PYRE_KING_INTRO_CHAIN_SNAP, .22f + .05f * (i % 3)));
        }
        // The sword's chain parting, its drop and its landing on `struck`, in one file.
        cues.add(new Cue(track.beat("fall"), CINEMATIC_PYRE_KING_INTRO_SWORD_FALL, .95f));
        cues.add(new Cue(awaken + 90, CINEMATIC_PYRE_KING_INTRO_ARMOR_SHIFT, .26f));
        cues.add(new Cue(awaken + 102, CINEMATIC_PYRE_KING_INTRO_ARMOR_SHIFT, .22f));
        cues.add(new Cue(awaken + 130, CINEMATIC_PYRE_KING_INTRO_STONE_GRIND, .33f));     // he leans out of the throne
        cues.add(new Cue(awaken + 130, CINEMATIC_PYRE_KING_INTRO_ARMOR_SHIFT, .25f));
        cues.add(new Cue(track.beat("grasp"), CINEMATIC_PYRE_KING_INTRO_GRIP, .33f));
        cues.add(new Cue(ignite, CINEMATIC_PYRE_KING_INTRO_BLADE_IGNITE, .75f));
        cues.add(new Cue(ignite, CINEMATIC_PYRE_KING_INTRO_FIRE_BED, .35f));        // the blade, then the hall's fires, to the end
        cues.add(new Cue(ignite + 14, CINEMATIC_PYRE_KING_INTRO_ROAR, .62f));
        // The hall's fires catching, throne to gate, louder as they come closer: one every third tick that lights one.
        TreeSet<Integer> caught = new TreeSet<>();
        for (PyreKingIntroTrack.Flame flame : track.flames()) if (flame.level() == 0) caught.add(flame.tick());
        int first = caught.first(), last = caught.last();
        for (int t : caught) if (t % 3 == 0) cues.add(new Cue(t, CINEMATIC_PYRE_KING_INTRO_BRAZIER_CATCH, .17f + .36f * (t - first) / Math.max(1, last - first)));
        cues.add(new Cue(rise + 8, CINEMATIC_PYRE_KING_INTRO_STONE_GRIND, .33f));
        cues.add(new Cue(rise + 8, CINEMATIC_PYRE_KING_INTRO_ARMOR_SHIFT, .22f));
        cues.add(new Cue(awaken + 386, CINEMATIC_PYRE_KING_INTRO_SWORD_TEAR, .6f));   // the blade torn out of the dais
        cues.add(new Cue(track.beat("title"), CINEMATIC_PYRE_KING_INTRO_TITLE_BOOM, .8f));
        cues.add(new Cue(awaken + 412, CINEMATIC_PYRE_KING_INTRO_ROAR_LONG, .78f));
        // The haul: a few big moments over the hall's hum. The developer heard the small chain, grip and armor
        // sounds that went with it as noise that took the ending's menace away.
        cues.add(new Cue(track.beat("throw"), CINEMATIC_PYRE_KING_INTRO_THROW_SWING, .5f));
        cues.add(new Cue(track.beat("stuck"), CINEMATIC_PYRE_KING_INTRO_SWORD_STICK, .42f));
        cues.add(new Cue(track.beat("strain") - 3, CINEMATIC_PYRE_KING_INTRO_CHAIN_TAUT, .45f));
        cues.add(new Cue(track.beat("launch"), CINEMATIC_PYRE_KING_INTRO_LAUNCH_WHOOSH, .55f));
        cues.add(new Cue(track.beat("landed"), CINEMATIC_PYRE_KING_INTRO_LAND_SLAM, .85f));
        cues.add(new Cue(track.beat("landed") + 1, CINEMATIC_PYRE_KING_INTRO_PLOUGH_SCRAPE, .3f));
        cues.add(new Cue(track.beat("tear"), CINEMATIC_PYRE_KING_INTRO_SWORD_TEAR, .5f));
        cues.sort(Comparator.comparingInt(Cue::tick));
        return List.copyOf(cues);
    }

    /** One cue, heard at the listener; it can fade out. */
    private static final class Playing extends MovingSoundInstance {
        private final float full;
        private int fading = -1;

        Playing(Cue cue) {
            super(cue.sound(), SoundCategory.HOSTILE, SoundInstance.createRandom());
            volume = full = cue.volume();
            relative = true;
            attenuationType = AttenuationType.NONE;
        }

        void fade() { if (fading < 0) fading = 0; }

        @Override
        public void tick() {
            if (fading < 0) return;
            volume = full * Math.max(0, 1 - ++fading / (float) FADE);
            if (fading >= FADE) setDone();
        }
    }
}
