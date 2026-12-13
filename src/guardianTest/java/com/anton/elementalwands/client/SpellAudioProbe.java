package com.anton.elementalwands.client;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.SoundInstance;
import net.minecraft.sound.SoundCategory;

/** Observe server casts at the muted client's sound manager, after event and take selection. */
final class SpellAudioProbe {
    private final String prefix;
    private final List<String> played = new ArrayList<>();
    private final List<String> invalid = new ArrayList<>();

    SpellAudioProbe(String school) {
        prefix = "spell." + school + ".";
    }

    void listen(MinecraftClient client) {
        client.getSoundManager().registerListener((sound, set, range) -> {
            var id = sound.getId();
            if (!id.getNamespace().equals("elementalwands") || !id.getPath().startsWith(prefix)) return;
            var file = sound.getSound().getIdentifier();
            // The client plays the explosion packet itself on Blocks. The local boom is a player cast.
            var category = id.getPath().equals("spell.fire.meteor.impact_blast")
                    ? SoundCategory.BLOCKS : SoundCategory.PLAYERS;
            if (!file.getNamespace().equals("elementalwands") || sound.isRelative()
                    || sound.getAttenuationType() != SoundInstance.AttenuationType.LINEAR
                    || sound.getCategory() != category
                    || !(sound.getVolume() > 0) || !(sound.getPitch() > 0)) {
                invalid.add(id + " -> " + file + " (" + sound.getCategory() + ", " + sound.getAttenuationType() + ")");
            }
            played.add(id.getPath().substring(prefix.length()));
        });
    }

    /** Only order the required beats. Contacts and footsteps can vary with the route. */
    void verify(String... expected) {
        if (!invalid.isEmpty()) throw new AssertionError("Invalid positional spell audio: " + invalid);
        int i = 0;
        for (String beat : expected) {
            while (i < played.size() && !played.get(i).equals(beat)) i++;
            if (i == played.size()) throw new AssertionError("Missing or late " + prefix + beat + " in " + played);
            i++;
        }
        System.out.println("Verified " + expected.length + " ordered cues in " + prefix + " from " + played);
    }

    void verifyCount(String beat, int expected) {
        if (java.util.Collections.frequency(played, beat) != expected)
            throw new AssertionError("Expected " + expected + " " + prefix + beat + " in " + played);
    }
}
