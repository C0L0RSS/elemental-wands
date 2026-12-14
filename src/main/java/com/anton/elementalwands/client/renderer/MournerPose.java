package com.anton.elementalwands.client.renderer;

import com.anton.elementalwands.entity.undead.MournerClips;
import com.anton.elementalwands.entity.undead.MournerEntity;
import net.minecraft.util.math.MathHelper;

/** All channels use the same server phase, even if the client joins halfway through a howl. */
record MournerPose(float kneel, float bow, float breath, float reach, float cry, float jaw, float eyes,
                   float tremble, float shove, float sway, float grief) {
    private static float ease(float t, float start, float end) {
        float f = MathHelper.clamp((t - start) / (end - start), 0, 1);
        return f * f * (3 - 2 * f);
    }

    static MournerPose at(byte mood, float tick, float age, boolean shoving) {
        float rise = mood == MournerEntity.NOTICE ? tick : 0;
        float kneel = switch (mood) {
            case MournerEntity.KNEEL -> 1;
            case MournerEntity.KNEEL_DOWN -> ease(tick, 0, MournerClips.KNEEL_DOWN);
            case MournerEntity.NOTICE -> 1 - ease(rise, 5, MournerClips.NOTICE);
            default -> 0;
        };
        float t = mood == MournerEntity.HOWL ? tick : 0;
        float release = MournerClips.HOWL_RELEASE;
        float end = MournerClips.HOWL;
        // Curl over the lily, open the arms, then recoil on the exact frame the horde rises.
        float breath = ease(t, 0, 14) - ease(t, 16, release - 7);
        float reach = ease(t, 14, release + 2) - ease(t, release + 9, end);
        float cry = ease(t, release - 6, release) - ease(t, release + 2, release + 15);
        float tremble = reach * MathHelper.sin(t * 1.66f);
        float open = ease(t, 16, release - 2) - ease(t, release + 8, end - 9);
        float jaw = (.69f + .049f * tremble) * open + .31f * cry;
        float eyes = ease(t, 4, release - 9) - ease(t, release + 11, end - 3);
        float hit = MournerClips.ATTACK_HIT;
        float shove = shoving ? ease(tick, hit - 6, hit) - ease(tick, hit + 3, MournerClips.ATTACK) : 0;
        float grief = .5f - .5f * MathHelper.cos(age * MathHelper.TAU / MournerClips.KNEEL);
        float sway = kneel * MathHelper.sin(age * MathHelper.TAU / MournerClips.KNEEL) + .44f * breath;
        float bow = kneel * (.28f + .22f * grief - .17f * ease(rise, 0, 10))
                + .29f * breath - .17f * reach - .15f * cry + .12f * shove + .023f * tremble;
        return new MournerPose(kneel, bow, breath, reach, cry, MathHelper.clamp(jaw, 0, 1),
                eyes, tremble, shove, sway, grief);
    }

    float hipDrop() {
        return (7.45f + .54f * grief) * kneel + .79f * breath;
    }

    /** Solve two six-pixel links to the ankle. One knee comes up first as the weight shifts. */
    record Leg(float thigh, float knee) {}

    Leg leg(int side) {
        float drop = hipDrop();
        if (drop <= 0) return new Leg(0, 0);
        float step = 4 * kneel * (1 - kneel);
        float back = (.62f + .09f * side) * kneel + (side < 0 ? -3.4f : 1.15f) * step;
        float down = 12 - drop;
        float tilt = 0, bend = 0;
        // The heel is one pixel thick. Solve for the contact point, not the shin's center.
        for (int i = 0; i < 4; i++) {
            tilt = (float) Math.atan2(back, down);
            bend = (float) Math.acos(Math.min(1, Math.hypot(back, down) / 12));
            down = 12 - drop - Math.abs(MathHelper.sin(tilt + bend)) * Math.min(1, drop * 2);
        }
        return new Leg(tilt - bend, 2 * bend);
    }
}
