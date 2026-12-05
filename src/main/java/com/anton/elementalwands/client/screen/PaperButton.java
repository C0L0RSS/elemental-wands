package com.anton.elementalwands.client.screen;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.narration.NarrationMessageBuilder;
import net.minecraft.client.gui.tooltip.Tooltip;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;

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
    private static final int ROW_PAPER = 0xFFF1E3C0, SLOT_BACK = 0xFFCDB98C, GOLD = 0xFFF4D176;
    /**
     * Bookmark lengths left of the paper. Every ribbon rests at the same length, slides out a little under the
     * pointer, and furthest for the open page, which fills the column beside the paper.
     */
    static final int BOOKMARK_OPEN = 6, BOOKMARK_HOVER = 3, BOOKMARK_REST = WandHubScreen.SIDE - BOOKMARK_OPEN;
    static final int BOOKMARK_HEIGHT = 20;
    /**
     * The ribbon sheet from tools/wand_hub_bookmark_art.py: a row for each page, a column for rest, pointer and open.
     * A strip is longer than the longest ribbon; its end lies under the paper. Its last two rows are its shadow. The
     * art is drawn ART texels to a pixel, near the size of the parchment's pixels.
     */
    private static final Identifier RIBBONS = Identifier.of("elementalwands", "textures/gui/hub/bookmarks.png");
    private static final int ART = 2, STRIP = 66, STRIP_HEIGHT = BOOKMARK_HEIGHT + ART, UNDER_PAPER = 10;
    private float extension;
    private long lastFrame;
    /** A bookmark's row in the ribbon sheet. */
    private int ribbon;

    private final Look look;
    /** The element's ink for paper controls. */
    private final int accent;
    /** The chosen tab, slot or row. A chosen tab still takes a click; the screen ignores it. */
    private boolean chosen;
    /** Whether a gold gem floats beside this bookmark's tip: the Store's, while a new spell is within reach. */
    private boolean gem;
    /** The gem, three art pixels square, row by row: lit from the top left, with a white glint. */
    private static final int[] GEM = {
            0xFFFFFFF4, 0xFFFFF1B8, 0xFFD9A443,
            0xFFFFF1B8, 0xFFFFD873, 0xFFD9A443,
            0xFFD9A443, 0xFFD9A443, 0xFFA8732C};

    PaperButton(Look look, int accent, Text message, int x, int y, int width, int height, Runnable action) {
        super(x, y, width, height, message, button -> action.run(), DEFAULT_NARRATION_SUPPLIER);
        this.look = look;
        this.accent = accent;
    }

    /** A page's bookmark, drawn from its row of the ribbon sheet, resting left of the paper. */
    static PaperButton bookmark(int ribbon, Text label, int y, Runnable action) {
        var button = new PaperButton(Look.TAB, 0, label, -BOOKMARK_REST, y, BOOKMARK_REST, BOOKMARK_HEIGHT, action);
        button.ribbon = ribbon;
        return button;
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
    PaperButton gem(boolean shown) { gem = shown; return this; }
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
                drawBookmark(g, mouseX, mouseY);
                return;
            }
            case SLOT -> {
                boolean filled = !getMessage().getString().isEmpty();
                if (filled) WandHubScreen.plate(g, x, y, r, b);
                else box(g, x, y, r, b, hot ? PAPER : SLOT_BACK, EDGE);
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

    /** Where the forked cut leaves the cloth on this row of a bookmark, in whole art pixels, as the ribbon sheet is cut. */
    private int notch(int row) {
        int fromEdge = Math.min(row / ART, (height - 1 - row) / ART);
        return (fromEdge + 1) / 2 * ART;
    }

    @Override public boolean isMouseOver(double x, double y) {
        return super.isMouseOver(x, y) && (look != Look.TAB || x >= getX() + notch((int) (y - getY())));
    }

    private void drawBookmark(DrawContext g, int mouseX, int mouseY) {
        var client = MinecraftClient.getInstance();
        hovered = isMouseOver(mouseX, mouseY);
        boolean hot = hovered || isFocused() && client.getNavigationType().isKeyboard();
        int target = chosen ? BOOKMARK_OPEN : hot ? BOOKMARK_HOVER : 0;
        // Eases toward its length: quick to start, gentle to settle.
        long now = Util.getMeasuringTimeMs();
        if (lastFrame != 0) extension += (target - extension) * (1 - (float) Math.exp((lastFrame - now) / 45.0));
        if (Math.abs(target - extension) < .02f) extension = target;
        lastFrame = now;
        setWidth(BOOKMARK_REST + Math.round(extension));
        setX(-width);

        int x = getX(), y = getY(), state = chosen ? 2 : hot ? 1 : 0;
        g.drawTexture(RenderPipelines.GUI_TEXTURED, RIBBONS, x, y, state * STRIP, ribbon * STRIP_HEIGHT,
                width + UNDER_PAPER, STRIP_HEIGHT, 256, 128);
        // The paper's shadow where the ribbon slips under it, seen through the paper's ragged edge.
        for (int i = 1; i <= 4; i++) g.fill(i - 5, y + 1, i - 4, y + height - 1, 0x10000000 * i);
        g.fill(0, y + 1, UNDER_PAPER, y + height - 1, 0x48000000);
        if (isFocused() && client.getNavigationType().isKeyboard()) {
            // Keyboard focus: gold rules along the ribbon, as the paper buttons' gold outline. The open page's bookmark is
            // already at full length, so without them its focus would not show.
            g.fill(x, y - 1, 0, y, GOLD);
            g.fill(x, y + height, 0, y + height + 1, GOLD);
        }

        // The label is pressed into the cloth and moves with it; it is centred on the length a ribbon rests at.
        var font = client.textRenderer;
        int cloth = notch(height / 2) + ART, ink = font.getWidth(getMessage()) - 1;
        int textX = x + cloth + (BOOKMARK_REST - cloth - ink) / 2, textY = y + 6;
        g.drawText(font, getMessage(), textX, textY + 1, 0x8C000000, false);
        g.drawText(font, getMessage(), textX, textY, chosen ? 0xFFFFF6DC : hot ? 0xFFFAEDCB : 0xFFF2E3BF, false);
        if (gem) {
            // The gem floats a texel off the tip and moves with it, bobbing a texel over its shadow. It goes no further
            // out than beside a ribbon under the pointer, which stays within the hub's margin beside the column. While a
            // ribbon eases in from its open length, the gem waits there, inside the forked cut, clear of the cloth.
            int size = 3 * ART, gx = Math.max(x, -BOOKMARK_REST - BOOKMARK_HOVER) - 1 - size, middle = y + height / 2;
            int bob = Math.round((float) Math.sin(Util.getMeasuringTimeMs() * (2 * Math.PI / 2400)));
            g.fill(gx + 1, middle + size / 2 + 3, gx + size - 1, middle + size / 2 + 4, 0x48000000);
            int gy = middle - size / 2 + bob;
            for (int i = 0; i < GEM.length; i++) {
                int px = gx + i % 3 * ART, py = gy + i / 3 * ART;
                g.fill(px, py, px + ART, py + ART, GEM[i]);
            }
        }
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
