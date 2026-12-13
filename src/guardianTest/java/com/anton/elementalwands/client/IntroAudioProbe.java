package com.anton.elementalwands.client;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.SoundInstance;
import net.minecraft.client.sound.TickableSoundInstance;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.Identifier;

/** Observe what a muted native client actually submits, including its chosen Ogg.
 * World-positioned contacts (e.g. a brazier or a feather) have their own timing. */
final class IntroAudioProbe {
    private record Heard(Identifier id, Identifier file, float volume, boolean unattenuated,
                         boolean loop, SoundInstance instance) {}
    private final List<Heard> heard = new ArrayList<>();

    void listen(MinecraftClient client, String scene) {
        String prefix = "cinematic." + scene + ".";
        client.getSoundManager().registerListener((sound, set, range) -> {
            var id = sound.getId();
            if (sound.isRelative() && id.getNamespace().equals("elementalwands") && id.getPath().startsWith(prefix)) {
                heard.add(new Heard(id, sound.getSound().getIdentifier(), sound.getVolume(),
                        sound.getAttenuationType() == SoundInstance.AttenuationType.NONE,
                        sound.isRepeatable(), sound));
            }
        });
    }

    /** One wind source before the world change, one after if the cloud is still up. */
    void verifyHold(SoundEvent wind) {
        int count = 0;
        while (heard.size() > 1 && heard.get(1).id().equals(wind.id())) {
            Heard source = heard.remove(1);
            if (!source.unattenuated() || !source.loop() || source.instance().getRepeatDelay() != 0
                    || !source.file().getNamespace().equals("elementalwands") || !(source.volume() > 0)
                    || !(source.instance() instanceof TickableSoundInstance bed))
                throw new AssertionError("Expected a continuous cloud layer, got " + source);
            // Master mute can leave the source unticked. Its release must
            // finish in ten ticks even if the clock stayed paused for ages.
            for (int i = 0; i < 10 && !bed.isDone(); i++) bed.tick();
            if (!bed.isDone()) throw new AssertionError("The wind kept playing after the cloud");
            count++;
        }
        if (count < 1 || count > 2) throw new AssertionError("Expected 1 or 2 cloud layers, got " + count);
        System.out.println("Verified the release of " + count + " cloud wind sources");
    }

    void verify(List<IntroSoundPlayer.Cue> score) {
        if (heard.size() != score.size())
            throw new AssertionError("Expected " + score.size() + " listener cues, got " + heard);
        for (int i = 0; i < score.size(); i++) {
            var cue = score.get(i);
            var actual = heard.get(i);
            if (!cue.sound().id().equals(actual.id()) || !actual.file().getNamespace().equals("elementalwands")
                    || actual.loop() || !actual.unattenuated() || Math.abs(actual.volume() - cue.volume()) > .001f)
                throw new AssertionError("Expected " + cue + ", got " + actual);
        }
        System.out.println("Verified " + score.size() + " listener cues from " + score.getFirst().sound().id());
        heard.clear();
    }
}
