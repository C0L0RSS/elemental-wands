package com.anton.elementalwands.client;

import com.anton.elementalwands.ElementalWandsMod;
import com.anton.elementalwands.client.screen.WandButtonAudioCheck;
import com.anton.elementalwands.end.EndIntroTrack;
import com.anton.elementalwands.entity.GuardianCombatRules;
import com.anton.elementalwands.entity.firstwizard.FirstWizardRules;
import com.anton.elementalwands.entity.necromancer.NecromancerIntro;
import com.anton.elementalwands.registry.ModSounds;
import com.anton.elementalwands.summit.StormRocIntroTrack;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.resource.language.I18n;
import net.minecraft.client.sound.OggAudioStream;
import net.minecraft.registry.Registries;
import net.minecraft.sound.BlockSoundGroup;
import net.minecraft.util.Identifier;

/** Validate the loaded sound bank and UI hooks on the muted title screen. */
public final class AudioClientSmoke implements ClientModInitializer {
    private boolean done;

    @Override
    public void onInitializeClient() {
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (done || !(client.currentScreen instanceof TitleScreen) || client.getOverlay() != null) return;
            done = true;
            try {
                check(client);
            } catch (Exception failure) {
                failure.printStackTrace();
            } finally {
                client.scheduleStop();
            }
        });
    }

    private static void check(MinecraftClient client) throws IOException {
        var resources = client.getResourceManager();
        var sounds = client.getSoundManager();
        String namespace = ElementalWandsMod.MOD_ID;
        var decoded = new HashSet<Identifier>();
        var stereo = new HashSet<Identifier>();
        var blocks = new HashSet<Identifier>();
        int events = 0;
        try (var reader = resources.openAsReader(Identifier.of(namespace, "sounds.json"))) {
            for (var entry : JsonParser.parseReader(reader).getAsJsonObject().entrySet()) {
                var id = Identifier.of(namespace, entry.getKey());
                if (id.getPath().startsWith("block.")) blocks.add(id);
                var set = sounds.get(id);
                var event = entry.getValue().getAsJsonObject();
                var files = event.getAsJsonArray("sounds");
                if (!Registries.SOUND_EVENT.containsId(id) || set == null || set.getWeight() != files.size()
                        || files.isEmpty() || !I18n.hasTranslation(event.get("subtitle").getAsString()))
                    throw new IOException("Broken event or subtitle " + id);
                if (id.getPath().startsWith("cinematic.") && id.getPath().contains("_transform.")
                        && Registries.SOUND_EVENT.get(id).getDistanceToTravel(.8f) < 100)
                    throw new IOException("A distant watcher could miss " + id);
                events++;
                for (var file : files) {
                    var name = Identifier.of((file.isJsonObject() ? file.getAsJsonObject().get("name") : file).getAsString());
                    if (!name.getNamespace().equals(namespace)) throw new IOException("External audio " + name);
                    if (!decoded.add(name)) continue;
                    var location = Identifier.of(namespace, "sounds/" + name.getPath() + ".ogg");
                    try (var in = resources.open(location); var ogg = new OggAudioStream(in)) {
                        var format = ogg.getFormat();
                        boolean intro = id.getPath().startsWith("cinematic.") && id.getPath().contains("_intro.");
                        if (format.getSampleRate() != 44100 || (format.getChannels() != 1 && !(intro && format.getChannels() == 2)))
                            throw new IOException("Unexpected format " + format);
                        if (format.getChannels() == 2) stereo.add(id);
                        if (!ogg.readAll().hasRemaining()) throw new IOException("Empty stream");
                    } catch (Exception failure) {
                        throw new IOException("Cannot decode " + location, failure);
                    }
                }
            }
        }
        checkBlocks(blocks);
        WandButtonAudioCheck.check(client);
        // Check Minecraft’s server broadcast radius for both short and long ranged attacks.
        warning(ModSounds.ENTITY_GUARDIAN_THROW_LAUNCH, GuardianCombatRules.THROW_MAX);
        warning(ModSounds.ENTITY_FIRST_WIZARD_SKY_SHEAR_CHARGE, FirstWizardRules.Move.SKY_SHEAR.far);
        warning(ModSounds.ENTITY_FIRST_WIZARD_HOLLOW_PURPLE_AWAKEN, FirstWizardRules.Move.HOLLOW_PURPLE.far);
        score("crypt", NecromancerIntro.LENGTH, IntroScores.crypt());
        for (boolean full : new boolean[] {true, false}) {
            var scene = EndIntroTrack.get().scene(full);
            score(full ? "end" : "end-short", scene.length(), IntroScores.end(scene));
        }
        for (String landing : List.of("", "fire", "nature", "space", "stone", "wind")) {
            var track = StormRocIntroTrack.get(landing);
            score("summit" + landing, track.length(), IntroScores.summit(track));
            var spatial = new StringBuilder("tick\tevent\tvolume\tpitch\tpan\n");
            for (var cue : track.cues()) {
                if (cue.cue().equals("toll_fade")) continue;
                var shot = IntroScores.summitSound(track, cue, .5f);
                if (shot == null) throw new IOException("Missing summit cue " + cue);
                // Unlike the score at the listener, even an intro's positional contacts must be mono.
                if (stereo.contains(shot.event().id())) throw new IOException("Stereo summit contact " + cue);
                var delta = shot.position().subtract(track.eye(cue.tick()));
                double radius = 16 * Math.max(1, shot.volume());
                double level = Math.min(1, shot.volume()) * (1 - delta.length() / radius);
                if (!(level > 0 && level <= 1 && shot.pitch() >= .5f && shot.pitch() <= 2))
                    throw new IOException("Inaudible summit cue " + cue);
                // Pan at the start of the shot, for a stereo listening preview.
                double yaw = Math.toRadians(track.yaw(cue.tick()));
                double pan = -(delta.x * Math.cos(yaw) + delta.z * Math.sin(yaw)) / Math.max(1, delta.length());
                spatial.append(cue.tick()).append('\t').append(shot.event().id().getPath()).append('\t')
                        .append(level).append('\t').append(shot.pitch()).append('\t').append(pan).append('\n');
            }
            Files.writeString(Path.of("summit" + landing + "-spatial.tsv"), spatial);
        }
        Files.writeString(Path.of("AUDIO_PASSED.txt"), "Resolved " + events + " events and decoded " + decoded.size() + " Oggs.");
    }

    /** Check the groups Minecraft actually assigned, including copied block settings. */
    private static void checkBlocks(Set<Identifier> unused) throws IOException {
        int count = 0;
        for (var block : Registries.BLOCK) {
            var id = Registries.BLOCK.getId(block);
            boolean own = id.getNamespace().equals(ElementalWandsMod.MOD_ID);
            if (!own && !id.getNamespace().equals("minecraft")) continue;
            var group = block.getDefaultState().getSoundGroup();
            if (group == BlockSoundGroup.INTENTIONALLY_EMPTY) continue;
            for (var event : List.of(group.getBreakSound(), group.getStepSound(), group.getPlaceSound(),
                    group.getHitSound(), group.getFallSound())) {
                if (own != event.id().getNamespace().equals(ElementalWandsMod.MOD_ID))
                    throw new IOException("Wrong sound group on " + id + ": " + event.id());
                if (own) unused.remove(event.id());
            }
            if (own) count++;
        }
        if (!unused.isEmpty()) throw new IOException("Unassigned block sounds " + unused);
        System.out.println("Verified sound groups on " + count + " mod blocks and isolation from Minecraft blocks");
    }

    private static void warning(net.minecraft.sound.SoundEvent event, double reach) throws IOException {
        double radius = event.getDistanceToTravel(ModSounds.warningVolume(reach));
        if (1 - reach / radius < 1.0 / 3) throw new IOException("Warning falls off too early: " + event.id());
    }

    private static void score(String name, int length, List<IntroSoundPlayer.Cue> cues) throws IOException {
        var rows = new StringBuilder("tick\tevent\tvolume\tlength\n");
        int previous = -1;
        for (var cue : cues) {
            if (cue.tick() < 0 || cue.tick() < previous || cue.tick() >= length || !(cue.volume() > 0 && cue.volume() <= 1))
                throw new IOException("Bad cue in " + name + " at " + cue.tick());
            previous = cue.tick();
            rows.append(cue.tick()).append('\t').append(cue.sound().id().getPath()).append('\t').append(cue.volume()).append('\t').append(length).append('\n');
        }
        Files.writeString(Path.of(name + ".tsv"), rows);
    }
}
