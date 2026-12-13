package com.anton.elementalwands.client;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.MovingSoundInstance;
import net.minecraft.client.sound.SoundInstance;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.RandomSplitter;

/** Plays a cinematic's mix on the same clock as its camera. Each scene owns its player. */
final class IntroSoundPlayer {
    /** A cue on the scene clock. A shaped cue follows its gain and pitch tick by tick, holding the last value. */
    record Cue(int tick, SoundEvent sound, float volume, int takeTick, float[] gain, float[] pitch) {
        Cue(int tick, SoundEvent sound, float volume) { this(tick, sound, volume, tick, null, null); }
    }

    private static final int LATE = 10, FADE = 10;
    private final List<Playing> playing = new ArrayList<>();
    private List<Cue> schedule = List.of();
    private RandomSplitter takes;
    private int next;

    /** Cues arrive in tick order. A replay cuts off even the fading tail of an earlier scene. */
    void begin(MinecraftClient client, List<Cue> cues) {
        stop(client);
        schedule = cues;
        takes = SoundInstance.createRandom().nextSplitter();
        next = 0;
    }

    void tick(MinecraftClient client, double time) {
        while (next < schedule.size() && schedule.get(next).tick() <= time) {
            Cue cue = schedule.get(next++);
            if (time - cue.tick() >= LATE) continue;
            Playing sound = new Playing(cue, takes);
            playing.add(sound);
            client.getSoundManager().play(sound);
        }
    }

    /** A positioned contact shares the skip fade with the music and listener cues. */
    void playAt(MinecraftClient client, SoundEvent event, Vec3d at, float volume, float pitch) {
        Playing sound = new Playing(event, at, volume, pitch);
        playing.add(sound);
        client.getSoundManager().play(sound);
    }

    void fade() {
        next = schedule.size();
        for (Playing sound : playing) sound.fade();
    }

    void stop(MinecraftClient client) {
        next = schedule.size();
        for (Playing sound : playing) client.getSoundManager().stop(sound);
        playing.clear();
    }

    private static final class Playing extends MovingSoundInstance {
        private final float full;
        private final float[] gain, shift;
        private int age, fading = -1;

        Playing(Cue cue, RandomSplitter takes) {
            // A wall reflection must resolve the same file, pitch and gain as its direct sound.
            super(cue.sound(), SoundCategory.HOSTILE, takes.split(cue.takeTick(), cue.sound().id().hashCode(), 0));
            full = cue.volume();
            gain = cue.gain();
            shift = cue.pitch();
            volume = full * at(gain, 0);
            pitch = at(shift, 0);
            relative = true;
            attenuationType = AttenuationType.NONE;
        }

        Playing(SoundEvent event, Vec3d at, float volume, float pitch) {
            super(event, SoundCategory.HOSTILE, SoundInstance.createRandom());
            // OpenAL fixes the range when playback starts. Fade the audible gain
            // from unity at most, even for sources with a long initial range.
            full = Math.min(1, volume);
            gain = shift = null;
            this.volume = volume;
            this.pitch = pitch;
            x = at.x;
            y = at.y;
            z = at.z;
        }

        private static float at(float[] curve, int tick) {
            return curve == null ? 1 : curve[Math.min(tick, curve.length - 1)];
        }

        void fade() { if (fading < 0) fading = 0; }

        /** The sound system applies the volume and pitch set here to the playing source every tick. */
        @Override
        public void tick() {
            age++;
            float level = full * at(gain, age);
            if (shift != null) pitch = at(shift, age);
            if (fading >= 0) {
                level *= Math.max(0, 1 - ++fading / (float) FADE);
                if (fading >= FADE) setDone();
            }
            volume = level;
        }
    }
}
