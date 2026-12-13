package com.anton.elementalwands.client;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.SoundInstance;
import net.minecraft.util.Identifier;

/** Observe what a muted native client actually submits, including its chosen Ogg.
 * World-positioned contacts (e.g. a brazier or a feather) have their own timing. */
final class IntroAudioProbe {
    private record Heard(Identifier id, Identifier file, float volume, boolean unattenuated) {}
    private final List<Heard> heard = new ArrayList<>();

    void listen(MinecraftClient client, String scene) {
        String prefix = "cinematic." + scene + ".";
        client.getSoundManager().registerListener((sound, set, range) -> {
            var id = sound.getId();
            if (sound.isRelative() && id.getNamespace().equals("elementalwands") && id.getPath().startsWith(prefix)) {
                heard.add(new Heard(id, sound.getSound().getIdentifier(), sound.getVolume(),
                        sound.getAttenuationType() == SoundInstance.AttenuationType.NONE));
            }
        });
    }

    void verify(List<IntroSoundPlayer.Cue> score) {
        if (heard.size() != score.size())
            throw new AssertionError("Expected " + score.size() + " listener cues, got " + heard);
        for (int i = 0; i < score.size(); i++) {
            var cue = score.get(i);
            var actual = heard.get(i);
            if (!cue.sound().id().equals(actual.id()) || !actual.file().getNamespace().equals("elementalwands")
                    || !actual.unattenuated() || Math.abs(actual.volume() - cue.volume()) > .001f)
                throw new AssertionError("Expected " + cue + ", got " + actual);
        }
        System.out.println("Verified " + score.size() + " listener cues from " + score.getFirst().sound().id());
        heard.clear();
    }
}
