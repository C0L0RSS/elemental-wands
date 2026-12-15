package com.anton.elementalwands.client;

import com.anton.elementalwands.client.watcher.InkWatchers;

/** Draws a player's own ink watcher. Registered here, not in the shared client start-up; the work is in client/watcher. */
public final class WatcherClient {
    private WatcherClient() {}

    public static void init() { InkWatchers.register(); }
}
