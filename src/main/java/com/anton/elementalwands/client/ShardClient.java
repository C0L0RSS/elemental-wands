package com.anton.elementalwands.client;

import com.anton.elementalwands.shard.ShardContent;
import com.anton.elementalwands.shard.ShardRules;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.player.PlayerEntity;

/** The spell HUD reads the owner's synchronized shard state. */
public final class ShardClient {
    private ShardClient() {}

    /** Ten rows of light drain towards the tip. Keep the final row visible until the deadline. */
    public static void drawCue(DrawContext context, PlayerEntity player, int x, int y, int accent) {
        int ticks = ShardContent.remainingTicks(player);
        if (ticks == 0) return;
        int filled = Math.ceilDiv(ticks * 10, ShardRules.DURATION_TICKS);
        boolean glint = ticks <= 40 && ticks % 20 >= 14;
        for (int row = 0; row < 10; row++) {
            int half = Math.min(3, Math.min(row, 9 - row));
            int top = y + row - 5;
            context.fill(x - half - 1, top, x + half + 2, top + 1, 0xEC211D2B);
            int color = row < 10 - filled ? 0xFF514A59 : glint ? 0xFFFFE9A7 : 0xFF000000 | accent;
            context.fill(x - half, top, x + half + 1, top + 1, color);
            if (row >= 10 - filled && half > 0)
                context.fill(x - half, top, x, top + 1, 0xFFFFF2CD);
        }
        context.fill(x, y - 6, x + 1, y - 5, 0xEC211D2B);
        context.fill(x, y + 5, x + 1, y + 6, 0xEC211D2B);
    }
}
