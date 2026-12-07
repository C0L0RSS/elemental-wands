package com.anton.elementalwands.client;

import java.io.IOException;
import java.util.concurrent.CompletableFuture;
import com.anton.elementalwands.client.screen.WandHubScreen;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.util.ScreenshotRecorder;
import net.minecraft.util.Identifier;

/** Compare the rendered Fireball title with the vanilla bitmap, including the spaces between glyphs. */
final class HubFontCheck {
    private static final String TITLE = "Fireball";
    private static final int INK = 0xFF352C20;

    static CompletableFuture<Integer> capture(MinecraftClient client, WandHubScreen hub) throws IOException {
        boolean[][] bitmap = new boolean[8][client.textRenderer.getWidth(TITLE)];
        var ascii = Identifier.ofVanilla("textures/font/ascii.png");
        try (var stream = client.getResourceManager().getResourceOrThrow(ascii).getInputStream();
             var font = NativeImage.read(stream)) {
            int pen = 0;
            for (char c : TITLE.toCharArray()) {
                int advance = client.textRenderer.getWidth(String.valueOf(c));
                for (int y = 0; y < 8; y++) for (int x = 0; x < advance; x++)
                    bitmap[y][pen + x] = (font.getColorArgb(c % 16 * 8 + x, c / 16 * 8 + y) >>> 24) != 0;
                pen += advance;
            }
        }

        int gui = client.getWindow().getScaleFactor();
        float scale = hub.paperScale();
        int x0 = (int) ((hub.paperX() + 226 * scale) * gui), x1 = (int) ((hub.paperX() + 320 * scale) * gui);
        int y0 = (int) ((hub.paperY() + 58 * scale) * gui), y1 = (int) ((hub.paperY() + 76 * scale) * gui);
        var result = new CompletableFuture<Integer>();
        ScreenshotRecorder.takeScreenshot(client.getFramebuffer(), image -> {
            try (image) {
                int left = x1, top = y1;
                for (int y = y0; y < y1; y++) for (int x = x0; x < x1; x++) {
                    if (image.getColorArgb(x, y) == INK) {
                        left = Math.min(left, x);
                        top = Math.min(top, y);
                    }
                }
                for (int pixels = 1; pixels <= gui; pixels++) {
                    if (left + bitmap[0].length * pixels <= x1 && top + 8 * pixels <= y1
                            && matches(image, bitmap, left, top, pixels)) {
                        result.complete(pixels);
                        return;
                    }
                }
                throw new AssertionError("Fireball lettering differs from Minecraft's pixel font at paper scale " + scale);
            } catch (Throwable failure) {
                result.completeExceptionally(failure);
            }
        });
        return result;
    }

    private static boolean matches(NativeImage image, boolean[][] bitmap, int left, int top, int pixels) {
        for (int y = 0; y < bitmap.length * pixels; y++) for (int x = 0; x < bitmap[0].length * pixels; x++)
            if ((image.getColorArgb(left + x, top + y) == INK) != bitmap[y / pixels][x / pixels]) return false;
        return true;
    }

    private HubFontCheck() {}
}
