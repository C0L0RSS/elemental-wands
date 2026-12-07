package com.anton.elementalwands.client.screen;

import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.ColorHelper;

/** The marks on the hub sheet. All coordinates are local to the parchment. */
final class PaperInk {
    static final int SEPIA = 0xFF64452F;
    private static final Identifier INK = Identifier.of("elementalwands", "textures/gui/hub/paper_ink.png");
    private static final int SHEET = 512, NIB = 5;

    private PaperInk() {}

    /** Sample the grain at this place on the page, even for a button inside another wash. */
    static void wash(DrawContext g, int x, int y, int r, int b, int pigment) {
        if (r > x && b > y) print(g, x, y, x, y, r - x, b - y, pigment);
    }

    static void card(DrawContext g, int x, int y, int r, int b, int ink) {
        field(g, x, y, r, b, 0x19926233, ColorHelper.withAlpha(169, ink));
    }

    /** Separate strokes keep the grain, the gaps in the ruling and the nib at their native pixel size. */
    static void field(DrawContext g, int x, int y, int r, int b, int tint, int ink) {
        wash(g, x + 4, y + 1, r - 4, y + 3, tint);
        wash(g, x + 1, y + 3, r - 1, b - 3, tint);
        wash(g, x + 4, b - 3, r - 4, b - 1, tint);
        int width = r - x - 2 * NIB, height = b - y - 2 * NIB;
        int u = x + (y & 63), v = y + (x & 31);
        print(g, x + NIB, y, u, 320, width, 2, ink);
        print(g, x + NIB, b - 2, u, 322, width, 2, ink);
        print(g, x, y + NIB, 368, v, 2, height, ink);
        print(g, r - 2, y + NIB, 370, v, 2, height, ink);
        corners(g, x, y, r, b, 0, ink);
    }

    /** A pen line across a card, from the same strip as the borders, to set one part of the card off from the next. */
    static void rule(DrawContext g, int x, int y, int width, int ink) {
        print(g, x, y, x + (y & 63), 320, width, 2, ink);
    }

    static void brackets(DrawContext g, int x, int y, int r, int b, int ink) {
        corners(g, x, y, r, b, 12, ink);
    }

    private static void corners(DrawContext g, int x, int y, int r, int b, int u, int ink) {
        print(g, x, y, u, 328, NIB, NIB, ink);
        print(g, r - NIB, y, u + NIB, 328, NIB, NIB, ink);
        print(g, x, b - NIB, u, 328 + NIB, NIB, NIB, ink);
        print(g, r - NIB, b - NIB, u + NIB, 328 + NIB, NIB, NIB, ink);
    }

    /** Each size from 13 through 28 has its own cut on the ink sheet. */
    static void stamp(DrawContext g, int x, int y, int size, int pigment) {
        print(g, x, y, (size - 13) * 32, 352, size, size, pigment);
    }

    static void emptySlot(DrawContext g, int x, int y, int size, int pigment) {
        print(g, x, y, (size - 13) * 32, 384, size, size, pigment);
    }

    static void swash(DrawContext g, int x, int y, int width, int height, int pigment) {
        g.drawTexture(RenderPipelines.GUI_TEXTURED, INK, x, y, 0, 424, width, height, 138, 13, SHEET, SHEET, pigment);
    }

    static void xpBar(DrawContext g, int x, int y, int filled, int accent) {
        print(g, x, y, 0, 448, 151, 6, 0xC988633C);
        wash(g, x + 1, y + 1, x + 1 + filled, y + 5, accent);
    }

    private static void print(DrawContext g, int x, int y, int u, int v, int w, int h, int pigment) {
        g.drawTexture(RenderPipelines.GUI_TEXTURED, INK, x, y, u, v, w, h, SHEET, SHEET, pigment);
    }
}
