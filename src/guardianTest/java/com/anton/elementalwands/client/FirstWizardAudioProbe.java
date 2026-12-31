package com.anton.elementalwands.client;

import com.anton.elementalwands.ElementalWandsMod;
import com.anton.elementalwands.entity.firstwizard.spell.FaultlineSpell;
import com.anton.elementalwands.entity.firstwizard.spell.SkyShearSpell;
import com.anton.elementalwands.registry.ModSounds;
import java.util.ArrayDeque;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.SoundInstance;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;

/** Time real client jumps from the positional warnings received by the muted sound manager. */
final class FirstWizardAudioProbe {
    private final ArrayDeque<Integer> jumps = new ArrayDeque<>();
    private SoundEvent expected;
    private String scene, problem;
    private int tick, heard;

    void listen(MinecraftClient client) {
        client.getSoundManager().registerListener((sound, set, range) -> {
            if (expected == null || !sound.getId().equals(expected.id())) return;
            var category = expected == ModSounds.SPELL_WIND_WAYLAY_DASH_CAST ? SoundCategory.PLAYERS : SoundCategory.HOSTILE;
            var take = sound.getSound().getIdentifier();
            var ear = client.gameRenderer.getCamera().getPos();
            if (!take.getNamespace().equals(ElementalWandsMod.MOD_ID) || sound.isRelative()
                    || sound.getAttenuationType() != SoundInstance.AttenuationType.LINEAR
                    || sound.getCategory() != category
                    || !(sound.getVolume() > 0) || !(sound.getPitch() > 0)
                    || !(ear.squaredDistanceTo(sound.getX(), sound.getY(), sound.getZ()) < range * range)) {
                problem = "invalid positional sound " + sound.getId() + " -> " + take;
            }
            if (expected == ModSounds.ENTITY_FIRST_WIZARD_SKY_SHEAR_RELEASE
                    && Math.abs(sound.getPitch() - (.92f + heard * .08f)) > .001f)
                problem = "wrong pitch on crescent " + (heard + 1) + ": " + sound.getPitch();
            if (expected == ModSounds.ENTITY_FIRST_WIZARD_FAULTLINE_CHARGE
                    && Math.abs(11 / sound.getPitch() - FaultlineSpell.TIMING.aimLock()) > .5)
                problem = "the charge's heavy beat missed the lock at pitch " + sound.getPitch();
            heard++;
            // From 16 blocks out each crescent takes about 14 ticks. Jump near the middle of
            // its flight, or intentionally land too soon / jump too late in the control case.
            int delay = switch (scene) {
                case "shear-jump" -> 8;
                case "shear-mistimed" -> (heard - 1) * 8;
                case "faultline-jump", "sweep-jump" -> 0;
                case "phase-jump" -> FirstWizardPhaseTwoCases.openingJumpDelay(client);
                default -> -1;
            };
            if (delay >= 0) jumps.addLast(tick + 1 + delay);
            else if (scene.equals("phase-jump")) problem = "the opening sweep did not cross the player's mark";
        });
    }

    void begin(String name) {
        scene = name;
        expected = switch (name) {
            case "shear-stand", "shear-jump", "shear-mistimed" -> ModSounds.ENTITY_FIRST_WIZARD_SKY_SHEAR_RELEASE;
            case "faultline-sidestep" -> ModSounds.ENTITY_FIRST_WIZARD_FAULTLINE_CHARGE;
            case "faultline-hit", "faultline-jump", "faultline-wall" -> ModSounds.ENTITY_FIRST_WIZARD_FAULTLINE_LAUNCH;
            case "gravity-dash" -> ModSounds.SPELL_WIND_WAYLAY_DASH_CAST;
            case "sweep-stand", "sweep-jump" -> ModSounds.ENTITY_FIRST_WIZARD_SWEEP_CHARGE;
            case "phase-change", "phase-jump" -> ModSounds.CINEMATIC_FIRST_WIZARD_TRANSFORM_SWEEP;
            default -> null;
        };
        tick = -1;
        heard = 0;
        problem = null;
        jumps.clear();
    }

    boolean jump(MinecraftClient client, int t) {
        tick = t;
        if (jumps.isEmpty() || jumps.getFirst() > t || !client.player.isOnGround()) return false;
        jumps.removeFirst();
        return true;
    }

    String finish() {
        if (expected == null) return null;
        SoundEvent event = expected;
        expected = null;
        int count = event == ModSounds.ENTITY_FIRST_WIZARD_SKY_SHEAR_RELEASE ? SkyShearSpell.COUNT : 1;
        if (problem != null) return problem;
        if (heard != count) return "expected " + count + " cues from " + event.id() + ", heard " + heard;
        if (!jumps.isEmpty()) return "missed jumps after " + event.id() + ": " + jumps;
        System.out.println("Verified " + event.id() + " in " + scene + " (count " + heard + ")");
        return null;
    }
}
