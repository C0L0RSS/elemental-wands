package com.anton.elementalwands.client.screen;

import com.anton.elementalwands.registry.ModSounds;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.client.sound.SoundManager;
import com.anton.elementalwands.data.WandSpells;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.narration.NarrationMessageBuilder;
import net.minecraft.client.gui.tooltip.Tooltip;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;
import net.minecraft.util.math.ColorHelper;

/**
 * A native button drawn in ink on the hub sheet, or as a cloth bookmark beside it.
 */
final class PaperButton extends ButtonWidget {
    /**
     * How the button is drawn. The screen draws spell icons over a {@link #SLOT} or a {@link #ROW} afterwards. A
     * {@link #CHIP} is one of the Store's filters: a category's stamp, or a small inked "All".
     */
    enum Look { PLAIN, PRIMARY, TAB, SLOT, ROW, CHIP }

    private static final int FADED = 0xFF806E53, GOLD = 0xFFF4D176, FOCUS = 0xFF805019;
    private static final int WASH = 0x3294612F, HOVER_WASH = 0x538C5827, FAINT_WASH = 0x10795832;
    private static final int EDGE = 0xD082603E, FAINT_EDGE = 0x997D684E;
    /**
     * Bookmark lengths left of the paper. Every ribbon rests at the same length, slides out a little under the
     * pointer, and furthest for the open page, which fills the column beside the paper.
     */
    static final int BOOKMARK_OPEN = 6, BOOKMARK_HOVER = 3, BOOKMARK_REST = WandHubScreen.SIDE - BOOKMARK_OPEN;
    static final int BOOKMARK_HEIGHT = 20;
    /** The fork and a pixel of clear cloth beside the label. */
    static final int LABEL_MARGIN = 7;
    /**
     * The ribbon sheet from tools/wand_hub_bookmark_art.py: a row for each page, a column for rest, pointer and open.
     * A strip is longer than the longest ribbon; its end lies under the paper. Its last two rows are its shadow. The
     * art is drawn ART texels to a pixel, near the size of the parchment's pixels.
     */
    private static final Identifier RIBBONS = Identifier.of("elementalwands", "textures/gui/hub/bookmarks.png");
    private static final int ART = 2, STRIP = 66, STRIP_HEIGHT = BOOKMARK_HEIGHT + ART, UNDER_PAPER = 10;
    private float extension;
    private int restWidth = BOOKMARK_REST;
    private long lastFrame;
    /** A bookmark's row in the ribbon sheet. */
    private int ribbon;

    @Override
    public void playDownSound(SoundManager sounds) {
        if (look == Look.TAB && chosen) return;
        var event = switch (look) {
            case TAB -> ModSounds.UI_WAND_PAGE;
            case PRIMARY -> ModSounds.UI_WAND_CONFIRM;
            default -> ModSounds.UI_WAND_SELECT;
        };
        sounds.play(PositionedSoundInstance.master(event, 1f, .57f));
    }

    private final Look look;
    private final PaperText lettering;
    /** The element's ink for paper controls. */
    private final int accent;
    /** The chosen tab, slot or row. A chosen tab still takes a click; the screen ignores it. */
    private boolean chosen;
    /** Whether a gold gem floats beside this bookmark's tip: the Store's, while a new spell is within reach. */
    private boolean gem;
    /**
     * The gem, a cut diamond seven paper pixels across, row by row: lit from the top left. Its glint (g) flashes
     * white once a bob and otherwise shows as the lit facet.
     */
    private static final String[] GEM = {
            "   a   ",
            "  agm  ",
            " agmmb ",
            "agmmmbc",
            " mmmbc ",
            "  bbc  ",
            "   c   "};
    private static final int GEM_SIZE = 7;
    /** Resting bookmarks are printed a shade darker, so the open page's and the pointed-at one stand out. */
    private static final int RESTING_CLOTH = 0xFFD8D0C4;

    PaperButton(PaperText lettering, Look look, int accent, Text message, int x, int y, int width, int height, Runnable action) {
        super(x, y, width, height, message, button -> action.run(), DEFAULT_NARRATION_SUPPLIER);
        this.look = look;
        this.accent = accent;
        this.lettering = lettering;
    }

    /** A page's bookmark, drawn from its row of the ribbon sheet, resting left of the paper. */
    static PaperButton bookmark(PaperText lettering, int ribbon, Text label, int y, Runnable action) {
        var button = new PaperButton(lettering, Look.TAB, 0, label, -BOOKMARK_REST, y, BOOKMARK_REST, BOOKMARK_HEIGHT, action);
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
    void restWidth(int width) {
        restWidth = width;
        setWidth(restWidth + Math.round(extension));
        setX(-getWidth());
    }

    @Override protected void renderWidget(DrawContext g, int mouseX, int mouseY, float delta) {
        int x = getX(), y = getY(), r = x + width, b = y + height;
        boolean hot = active && isHovered();
        int textColor = active || chosen ? WandHubScreen.INK : FADED, textX, textY = y + (height - 7) / 2;
        String text = lettering.trim(getMessage().getString(), width - (width < 40 ? 2 : 6));
        switch (look) {
            case PRIMARY -> {
                if (active) {
                    PaperInk.field(g, x, y, r, b, ColorHelper.withAlpha(hot ? 94 : 65, accent), accent);
                    textColor = ColorHelper.lerp(.35f, accent, WandHubScreen.INK);
                } else {
                    PaperInk.field(g, x, y, r, b, FAINT_WASH, FAINT_EDGE);
                }
                textX = x + (width - lettering.width(text)) / 2;
            }
            case TAB -> {
                drawBookmark(g, mouseX, mouseY);
                return;
            }
            case SLOT -> {
                boolean filled = !getMessage().getString().isEmpty();
                if (filled) PaperInk.stamp(g, x, y, width, hot ? 0xFF81583A : PaperInk.SEPIA);
                else PaperInk.emptySlot(g, x, y, width, hot ? accent : 0xCB84623E);
                if (chosen) PaperInk.brackets(g, x - 2, y - 2, r + 2, b + 2, accent);
                text = "";
                textX = x;
            }
            case CHIP -> {
                var category = java.util.Arrays.stream(WandSpells.Category.values())
                        .filter(c -> c.label().equals(getMessage().getString())).findFirst().orElse(null);
                if (category == null) {
                    int tint = chosen ? ColorHelper.withAlpha(hot ? 79 : 56, accent) : hot ? HOVER_WASH : FAINT_WASH;
                    PaperInk.field(g, x, y, r, b, tint, chosen ? accent : EDGE);
                    textX = x + (width - lettering.width(text)) / 2;
                    textY = y + 3;
                } else {
                    // The stamp the spell rows use; the pointer lifts it, and the chosen one is bracketed.
                    int left = x + (width - 13) / 2;
                    if (hot && !chosen) PaperInk.wash(g, left - 1, y, left + 14, b, HOVER_WASH);
                    WandHubScreen.categoryStamp(g, lettering, category, left, y);
                    if (chosen) PaperInk.brackets(g, x - 1, y - 2, r + 1, b + 2, accent);
                    text = "";
                    textX = x;
                }
            }
            case ROW -> {
                int tint = chosen ? ColorHelper.withAlpha(hot ? 79 : 56, accent) : hot ? HOVER_WASH : FAINT_WASH;
                PaperInk.field(g, x, y, r, b, tint, chosen ? accent : EDGE);
                if (chosen) PaperInk.wash(g, x + 1, y + 4, x + 3, b - 4, accent);
                textX = x + 24;
                // A tall row keeps its name on the first line; the screen writes a second under it.
                if (height > 22) textY = y + 4;
                // Room on the right for a category stamp and a key.
                text = lettering.trim(getMessage().getString(), width - 68);
            }
            default -> {
                PaperInk.field(g, x, y, r, b, !active ? FAINT_WASH : hot ? HOVER_WASH : WASH, active ? EDGE : FAINT_EDGE);
                textX = x + (width - lettering.width(text)) / 2;
            }
        }
        if (isFocused() && active && MinecraftClient.getInstance().getNavigationType().isKeyboard())
            PaperInk.brackets(g, x, y, r, b, FOCUS);
        if (!text.isEmpty()) lettering.draw(g, text, textX, textY, textColor, false);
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
        setWidth(restWidth + Math.round(extension));
        setX(-width);

        int x = getX(), y = getY(), state = chosen ? 2 : hot ? 1 : 0;
        int length = width + UNDER_PAPER, first = Math.min(STRIP, length), shade = state == 0 ? RESTING_CLOTH : 0xFFFFFFFF;
        g.drawTexture(RenderPipelines.GUI_TEXTURED, RIBBONS, x, y, state * STRIP, ribbon * STRIP_HEIGHT,
                first, STRIP_HEIGHT, 256, 128, shade);
        // Continue plain cloth from the same strip if a small screen needs more room for its lettering.
        for (int at = first; at < length; at += STRIP - 10) {
            g.drawTexture(RenderPipelines.GUI_TEXTURED, RIBBONS, x + at, y, state * STRIP + 10, ribbon * STRIP_HEIGHT,
                    Math.min(STRIP - 10, length - at), STRIP_HEIGHT, 256, 128, shade);
        }
        // The paper's shadow where the ribbon slips under it, seen through the paper's ragged edge.
        for (int i = 1; i <= 4; i++) g.fill(i - 5, y + 1, i - 4, y + height - 1, 0x10000000 * i);
        g.fill(0, y + 1, UNDER_PAPER, y + height - 1, 0x48000000);
        if (isFocused() && client.getNavigationType().isKeyboard()) {
            // Keyboard focus draws gold rules along the ribbon. The open page's bookmark is
            // already at full length, so without them its focus would not show.
            g.fill(x, y - 1, 0, y, GOLD);
            g.fill(x, y + height, 0, y + height + 1, GOLD);
        }

        // The label is pressed into the cloth and moves with it; it is centred on the length a ribbon rests at.
        int cloth = notch(height / 2) + ART, ink = lettering.width(getMessage()) - 1;
        int textX = x + cloth + (restWidth - cloth - ink) / 2, textY = y + 6;
        lettering.draw(g, getMessage(), textX, textY, chosen ? 0xFFFFF6DC : hot ? 0xFFFAEDCB : 0xFFF2E3BF, true);
        if (gem) {
            // The gem floats a texel off the tip and moves with it, bobbing a texel over its shadow. It goes no further
            // out than beside a ribbon under the pointer, which stays within the hub's margin beside the column. While a
            // ribbon eases in from its open length, the gem waits there, inside the forked cut, clear of the cloth.
            // Its left edge is where the old six-pixel gem's was, so it stays as far inside the screen.
            int size = GEM_SIZE, gx = Math.max(x, -restWidth - BOOKMARK_HOVER) - size, middle = y + height / 2;
            double phase = Util.getMeasuringTimeMs() * (2 * Math.PI / 2400);
            int bob = Math.round((float) Math.sin(phase));
            boolean glint = Math.sin(phase) > .85;
            g.fill(gx + 2, middle + size / 2 + 3, gx + size - 2, middle + size / 2 + 4, 0x48000000);
            int gy = middle - size / 2 + bob;
            for (int row = 0; row < size; row++) for (int col = 0; col < size; col++) {
                int colour = switch (GEM[row].charAt(col)) {
                    case 'a' -> 0xFFFFF1B8;
                    case 'g' -> glint ? 0xFFFFFFFF : 0xFFFFE9A0;
                    case 'm' -> 0xFFFFD873;
                    case 'b' -> 0xFFD9A443;
                    case 'c' -> 0xFFA8732C;
                    default -> 0;
                };
                if (colour != 0) g.fill(gx + col, gy + row, gx + col + 1, gy + row + 1, colour);
            }
        }
    }
}
