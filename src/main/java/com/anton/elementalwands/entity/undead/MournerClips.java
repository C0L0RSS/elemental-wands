package com.anton.elementalwands.entity.undead;

/** Server timings shared with the native skeleton poses in MournerRenderer. */
public final class MournerClips {
    /** Clip lengths in ticks. */
    public static final int KNEEL = 120, NOTICE = 30, HOWL = 80, ATTACK = 30, KNEEL_DOWN = 28,
            DEATH = 40, KNEEL_DEATH = 32;
    /** The howl breaks (the horde rises) and the shove lands on these clip ticks. */
    public static final int HOWL_RELEASE = 40, ATTACK_HIT = 13;
    /** 1x walk speed in blocks/s, and the shove's palms on the hit frame (blocks: right, up, forward). */
    public static final double STRIDE = 1.5278;
    public static final double[] SHOVE_SOCKET = {0.000, 1.210, 0.764};

    private MournerClips() {}
}
