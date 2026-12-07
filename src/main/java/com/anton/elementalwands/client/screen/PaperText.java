package com.anton.elementalwands.client.screen;

import java.util.List;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.OrderedText;
import net.minecraft.text.StringVisitable;
import net.minecraft.text.Text;
import net.minecraft.util.Language;

/** Vanilla text on a resizable page. Positions and available widths are given in paper coordinates. */
final class PaperText {
    private TextRenderer font;
    private int guiScale, glyphPixels;
    private float paperPixel, paperUnits;

    void layout(TextRenderer font, int guiScale, float paperScale, int glyphPixels) {
        this.font = font;
        this.guiScale = guiScale;
        this.glyphPixels = glyphPixels;
        paperPixel = paperScale * guiScale;
        paperUnits = glyphPixels / paperPixel;
    }

    int width(String value) { return (int) Math.ceil(font.getWidth(value) * paperUnits); }
    int width(Text value) { return (int) Math.ceil(font.getWidth(value) * paperUnits); }

    String trim(String value, int width) {
        return font.trimToWidth(value, (int) (width / paperUnits));
    }

    void draw(DrawContext g, String value, int x, int y, int color, boolean shadow) {
        draw(g, Language.getInstance().reorder(StringVisitable.plain(value)), x, y, color, shadow, glyphPixels);
    }

    void draw(DrawContext g, Text value, int x, int y, int color, boolean shadow) {
        draw(g, value.asOrderedText(), x, y, color, shadow, glyphPixels);
    }

    private void draw(DrawContext g, OrderedText value, int x, int y, int color, boolean shadow, int pixels) {
        var m = g.getMatrices();
        float textScale = (float) pixels / guiScale;
        // Centre the vanilla glyph height on the old line and snap its origin in framebuffer pixels.
        float screenX = m.m20() + m.m00() * x;
        float screenY = m.m21() + m.m11() * y + (m.m11() - textScale) * 3.5f;
        m.pushMatrix();
        m.translation(Math.round(screenX * guiScale) / (float) guiScale,
                Math.round(screenY * guiScale) / (float) guiScale);
        m.scale(textScale, textScale);
        g.drawText(font, value, 0, 0, color, shadow);
        m.popMatrix();
    }

    /** Keep wrapped lines inside their panel when snapping the font makes a paragraph a line longer. */
    int paragraph(DrawContext g, String value, int x, int y, int width, int height, int leading, int color) {
        int pixels = glyphPixels;
        Text text = Text.literal(value);
        List<OrderedText> lines = font.wrapLines(text, Math.max(1, (int) (width / paperUnits)));
        if (lines.isEmpty()) return y;
        while (pixels > 1 && lines.size() * 8 * pixels > height * paperPixel) {
            pixels--;
            lines = font.wrapLines(text, Math.max(1, (int) (width * paperPixel / pixels)));
        }
        float glyphHeight = 8 * pixels / paperPixel;
        float step = Math.clamp((height - glyphHeight) / Math.max(1, lines.size() - 1), glyphHeight,
                Math.max(leading, glyphHeight));
        for (int i = 0; i < lines.size(); i++)
            draw(g, lines.get(i), x, y + Math.round(i * step), color, false, pixels);
        return y + (int) Math.ceil((lines.size() - 1) * step + glyphHeight);
    }
}
