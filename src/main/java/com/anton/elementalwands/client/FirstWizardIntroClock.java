package com.anton.elementalwands.client;

/**
 * The world time packet can repeat a tick, then add two at the next sync. In a long
 * tracking shot that plays part of the pan backwards. Keep one uninterrupted playhead
 * per client, taking the scene start, any real seek and the end from the server.
 */
final class FirstWizardIntroClock {
    private double tick = Double.NaN;
    private double rate = 1;

    void reset() { tick = Double.NaN; rate = 1; }

    /** Once per running world tick. Ignore a one-tick packet wobble. Ease out a larger
     * drift over several frames. A late join or real time jump starts at the new beat. */
    void advance(long serverTime) {
        double next = tick + rate;
        if (Double.isNaN(next) || Math.abs(serverTime - next) > 8) {
            tick = serverTime;
            rate = 1;
            return;
        }
        tick = next;
        double error = serverTime - next;
        rate = 1 + Math.clamp(error - Math.clamp(error, -1.0, 1.0), -.10, .10);
    }

    double at(long initialTime, float partial) {
        // A portal packet can arrive between world ticks. Keep that first rendered
        // pose as the origin even if the next time packet corrects the clock back.
        if (Double.isNaN(tick)) tick = initialTime;
        return tick + rate * partial;
    }
}
