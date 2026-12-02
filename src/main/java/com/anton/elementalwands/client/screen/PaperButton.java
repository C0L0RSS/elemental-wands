package com.anton.elementalwands.client.screen;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.narration.NarrationMessageBuilder;
import net.minecraft.client.gui.tooltip.Tooltip;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

/**
 * A hub button drawn as paper and ink instead of the vanilla grey button. Drawn with fills and the game font
 * only, so it needs no texture. It keeps the vanilla button's clicks, focus, narration and tooltips.
 */
final class PaperButton extends ButtonWidget {
    /** How the button is drawn. The screen draws spell icons over a {@link #SLOT} or a {@link #ROW} afterwards. */
    enum Look { PLAIN, PRIMARY, TAB, SLOT, ROW }

    private static final int INK = 0xFF352C20, MUTED = 0xFF5A462B, FADED = 0xFF8E7C5C;
    private static final int PAPER = 0xFFE8D5AC, PAPER_HOVER = 0xFFF3E4BE, PAPER_OFF = 0xFFD8C8A2;
    private static final int EDGE = 0xFF7D613C, EDGE_OFF = 0xFFA8946E, SHADE = 0xFFC9B282;
    private static final int ROW_PAPER = 0xFFF1E3C0, TAB_BACK = 0xFFCDB98C, TAB_FRONT = 0xFFF6E8C7, GOLD = 0xFFF4D176;

    private final Look look;
    /** The element's ink, for a primary button, the chosen tab and the chosen row. */
    private final int accent;
    /** The chosen tab, slot or row. A chosen tab still takes a click; the screen ignores it. */
    private boolean chosen;
    /** A small square at a tab's right edge, 0 for none. */
    private int dot;

    PaperButton(Look look, int accent, Text message, int x, int y, int width, int height, Runnable action) {
        super(x, y, width, height, message, button -> action.run(), DEFAULT_NARRATION_SUPPLIER);
        this.look = look;
        this.accent = accent;
    }

    /**
     * The hub draws its buttons in the paper's moved and scaled frame, and the game draws a widget's tooltip after the
     * screen, outside that frame, at the frame's coordinates. So the button keeps its tooltip and the hub draws it at
     * the real pointer.
     */
    private Tooltip hint;
    @Override public void setTooltip(Tooltip tooltip) { hint = tooltip; }
    Tooltip hint() { return hint; }
    @Override public void appendClickableNarrations(NarrationMessageBuilder builder) {
        super.appendClickableNarrations(builder);
        if (hint != null) hint.appendNarrations(builder);
    }

    PaperButton chosen(boolean value) { chosen = value; return this; }
    PaperButton dot(int color) { dot = color; return this; }
    boolean chosen() { return chosen; }

    @Override protected void renderWidget(DrawContext g, int mouseX, int mouseY, float delta) {
        var font = MinecraftClient.getInstance().textRenderer;
        int x = getX(), y = getY(), r = x + width, b = y + height;
        boolean hot = active && isHovered();
        int textColor = active || chosen ? INK : FADED, textX, textY = y + (height - 7) / 2;
        String text = font.trimToWidth(getMessage().getString(), width - 6);
        switch (look) {
            case PRIMARY -> {
                if (active) {
                    box(g, x, y, r, b, hot ? shift(accent, 22) : accent, shift(accent, -40));
                    g.fill(x + 1, b - 2, r - 1, b - 1, shift(accent, -22));
                    textColor = 0xFFFFF3DC;
                } else {
                    box(g, x, y, r, b, PAPER_OFF, EDGE_OFF);
                }
                textX = x + (width - font.getWidth(text)) / 2;
            }
            case TAB -> {
                box(g, x, y, r, b, chosen ? TAB_FRONT : hot ? PAPER : TAB_BACK, EDGE);
                if (chosen) g.fill(x + 1, y + 1, x + 4, b - 1, accent);
                else textColor = active ? MUTED : FADED;
                if (dot != 0) g.fill(r - 8, y + height / 2 - 2, r - 4, y + height / 2 + 2, dot);
                textX = x + 7;
            }
            case SLOT -> {
                boolean filled = !getMessage().getString().isEmpty();
                if (filled) WandHubScreen.plate(g, x, y, r, b);
                else box(g, x, y, r, b, hot ? PAPER : TAB_BACK, EDGE);
                // Two pixels of the element's ink: one of pale gold is lost around an empty slot.
                if (chosen) { outline(g, x - 1, y - 1, r + 1, b + 1, accent); outline(g, x - 2, y - 2, r + 2, b + 2, accent); }
                return;
            }
            case ROW -> {
                box(g, x, y, r, b, chosen ? blend(ROW_PAPER, accent, .16f) : hot ? PAPER_HOVER : ROW_PAPER, chosen ? accent : 0xFF8C724A);
                if (chosen) g.fill(x + 1, y + 1, x + 3, b - 1, accent);
                textX = x + 24;
                // A tall row keeps its name on the first line; the screen writes a second under it.
                if (height > 22) textY = y + 4;
                text = font.trimToWidth(getMessage().getString(), width - 60);
            }
            default -> {
                box(g, x, y, r, b, !active ? PAPER_OFF : hot ? PAPER_HOVER : PAPER, active ? EDGE : EDGE_OFF);
                if (active && height > 12) g.fill(x + 1, b - 2, r - 1, b - 1, SHADE);
                textX = x + (width - font.getWidth(text)) / 2;
            }
        }
        if (isFocused() && active) outline(g, x, y, r, b, GOLD);
        g.drawText(font, text, textX, textY, textColor, false);
    }

    private static void box(DrawContext g, int x, int y, int r, int b, int fill, int edge) {
        g.fill(x, y, r, b, edge);
        g.fill(x + 1, y + 1, r - 1, b - 1, fill);
    }

    /** A one-pixel frame. Drawn with fills, which follow the hub's scaled drawing space. */
    private static void outline(DrawContext g, int x, int y, int r, int b, int color) {
        g.fill(x, y, r, y + 1, color);
        g.fill(x, b - 1, r, b, color);
        g.fill(x, y + 1, x + 1, b - 1, color);
        g.fill(r - 1, y + 1, r, b - 1, color);
    }

    /** The first colour with a share of the second mixed in. */
    private static int blend(int base, int tint, float share) {
        int r = Math.round((base >> 16 & 255) * (1 - share) + (tint >> 16 & 255) * share);
        int g = Math.round((base >> 8 & 255) * (1 - share) + (tint >> 8 & 255) * share);
        int b = Math.round((base & 255) * (1 - share) + (tint & 255) * share);
        return 0xFF000000 | r << 16 | g << 8 | b;
    }

    /** The colour made lighter or darker by the same amount on each channel. */
    static int shift(int color, int amount) {
        int r = Math.clamp((color >> 16 & 255) + amount, 0, 255);
        int g = Math.clamp((color >> 8 & 255) + amount, 0, 255);
        int b = Math.clamp((color & 255) + amount, 0, 255);
        return color & 0xFF000000 | r << 16 | g << 8 | b;
    }
}
