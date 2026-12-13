package com.anton.elementalwands.client.screen;

import com.anton.elementalwands.ElementalWandsMod;
import com.anton.elementalwands.registry.ModSounds;
import java.io.IOException;
import java.util.ArrayList;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.SoundInstance;
import net.minecraft.client.sound.SoundInstanceListener;
import net.minecraft.sound.SoundCategory;
import net.minecraft.text.Text;

/** A wand control should emit just one local click, even when the base widget has its own sound. */
public final class WandButtonAudioCheck {
    private WandButtonAudioCheck() {}

    public static void check(MinecraftClient client) throws IOException {
        if (client.options.getSoundVolume(SoundCategory.MASTER) != 0)
            throw new IOException("Run this check with the disposable client muted");
        var sounds = client.getSoundManager();
        var heard = new ArrayList<SoundInstance>();
        SoundInstanceListener listener = (sound, set, range) -> heard.add(sound);
        sounds.registerListener(listener);
        try {
            for (var look : PaperButton.Look.values()) {
                heard.clear();
                var button = new PaperButton(new PaperText(), look, 0, Text.empty(), 0, 0, 80, 20, () -> {});
                button.playDownSound(sounds);
                var expected = switch (look) {
                    case TAB -> ModSounds.UI_WAND_PAGE;
                    case PRIMARY -> ModSounds.UI_WAND_CONFIRM;
                    default -> ModSounds.UI_WAND_SELECT;
                };
                if (heard.size() != 1) throw new IOException(look + " produced " + heard.size() + " clicks");
                var click = heard.getFirst();
                if (look == PaperButton.Look.TAB) {
                    button.chosen(true);
                    button.playDownSound(sounds);
                    button.playDownSound(sounds);
                    if (heard.size() != 1) throw new IOException("Open bookmark replayed the page turn");
                    button.chosen(false);
                    button.playDownSound(sounds);
                    if (heard.size() != 2) throw new IOException("Inactive bookmark lost its page turn");
                }
                if (!click.getId().equals(expected.id()) || click.getCategory() != SoundCategory.UI
                        || !click.isRelative() || click.getAttenuationType() != SoundInstance.AttenuationType.NONE
                        || !click.getSound().getIdentifier().getNamespace().equals(ElementalWandsMod.MOD_ID)
                        || !(click.getVolume() > 0 && click.getPitch() > 0))
                    throw new IOException("Unexpected " + look + " click: " + click.getId());
            }
        } finally {
            sounds.unregisterListener(listener);
        }
        System.out.println("Verified single local UI sounds on all wand button styles");
    }
}
