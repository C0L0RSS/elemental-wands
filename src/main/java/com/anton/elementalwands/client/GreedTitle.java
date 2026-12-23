package com.anton.elementalwands.client;

import com.anton.elementalwands.entity.firstwizard.GreedName;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.MathHelper;

/** The stolen name. The shot leaves the right side of the empty sky for it.
 * An ink seam opens under the type, then spits out a fleck under each letter as it breaks. */
final class GreedTitle {
    private static final Text[] PLAIN = new Text[GreedName.NAME.length()], LOST = new Text[PLAIN.length];
    static {
        for (int i = 0; i < PLAIN.length; i++) {
            PLAIN[i] = Text.literal(GreedName.NAME.substring(i, i + 1));
            LOST[i] = PLAIN[i].copy().formatted(Formatting.OBFUSCATED);
        }
    }

    private GreedTitle() {}

    /** The ordinary HUD and other players' nametags are already back after a solo skip. */
    static void waiting(DrawContext context, TextRenderer font) {
        int width = context.getScaledWindowWidth();
        var lines = font.wrapLines(Text.translatable("guardian.elementalwands.intro_waiting"), width - 32);
        int half = (lines.stream().mapToInt(font::getWidth).max().orElse(0) + 1) / 2 + 7;
        int x = width / 2, y = Math.max(15, context.getScaledWindowHeight() / 8);
        int lineHeight = font.fontHeight + 1, bottom = y + lines.size() * lineHeight + 3;
        context.fill(x - half, y - 5, x + half, bottom, 0xED120E1C);
        context.fill(x - half, bottom, x + half, bottom + 1, 0xD577588A);
        for (var line : lines) {
            context.drawCenteredTextWithShadow(font, line, x, y, 0xFFF0E1FF);
            y += lineHeight;
        }
    }

    /** The tiny mark below the stolen name opens into the first shot. The two
     * stepped lids hide the island while its first sections finish drawing. */
    static void open(DrawContext context, double age, double opening, boolean full) {
        int w = context.getScaledWindowWidth(), h = context.getScaledWindowHeight();
        // Find the passing dragon against the floor. On a retry the cleft is already overhead.
        double centre = full ? .587 - .087 * opening : .215 + .285 * opening * opening;
        int x = w / 2, y = (int) Math.round(centre * h);
        double glow = ease(age / 6) * (1 - ease((age - 14) / 13));
        double reach = .21 * ease((age - 2) / 12) + .79 * ease(opening * 2.1);
        if (opening == 0) context.fill(0, 0, w, h, 0xFF000000);
        else context.fill(0, 0, w, h, colour(0, .73 * (1 - opening) * (1 - opening)));

        // Start the split at the centre, with a faint highlight on the inner edges.
        int step = Math.max(2, w / 108);
        for (int dx = 0; dx < w - x; dx += step) {
            double radius = 2. * dx / w;
            int gap = Math.max(0, (int) Math.round(h * (.65 * opening - .18 * radius)));
            int edge = colour(0xAB81CC, glow * ease((reach - radius) * 8) * (.84 - .5 * radius));
            for (int side = -1; side <= 1; side += 2) {
                int a = Math.max(0, side > 0 ? x + dx : x - dx - step);
                int b = Math.min(w, side > 0 ? x + dx + step : x - dx);
                if (opening > 0) {
                    if (gap < y) context.fill(a, 0, b, y - gap, 0xFF000000);
                    if (y + gap < h) context.fill(a, y + gap, b, h, 0xFF000000);
                }
                if (edge >>> 24 == 0) continue;
                context.fill(a, y - gap, b, y - gap + 1, edge);
                if (gap > 0) context.fill(a, y + gap - 1, b, y + gap, edge);
            }
        }
        if (age > 0 && age < 18) {
            float scale = (float) (h / 182. * ease(age / 7) * (1 - ease((age - 12) / 6)));
            var m = context.getMatrices();
            m.pushMatrix();
            m.translate(x, y);
            m.scale(scale, scale);
            mark(context, 0, glow);
            m.popMatrix();
        }
    }

    static void draw(DrawContext context, TextRenderer font, double age, double opacity) {
        int w = context.getScaledWindowWidth(), h = context.getScaledWindowHeight();
        int mask = GreedName.CARD.mask(age);
        double in = ease(age / 14), out = 1 - ease((age - 84) / 16);
        float size = Math.min(w * .00665f, h * .0125f);
        var m = context.getMatrices();
        m.pushMatrix();
        m.translate(w * .69f, h * .465f);
        m.scale(size, size);
        // Track the five glyphs separately. Keep the centres fixed when their obfuscated
        // replacements have different side bearings, including with the Unicode font.
        for (int i = 0; i < PLAIN.length; i++) {
            int bit = 1 << i;
            boolean gone = (mask & bit) != 0;
            double elapsed = sinceBreak(i, age);
            double pulse = elapsed < 0 ? 0 : 1 - ease(elapsed / 4);
            Text glyph = gone ? LOST[i] : PLAIN[i];
            float x = (i - 2) * (float) (8.6 + 1.5 * (1 - in));
            float y = (float) (1.8 * (1 - in) + (i % 2 == 0 ? -1 : 1) * pulse);
            m.pushMatrix();
            m.translate(x + .5f - font.getWidth(glyph) * .5f, y);
            int tint = gone ? 0xCEABE4 : 0xF5E8FF;
            context.drawText(font, glyph, 0, -4, colour(pulse > .5 ? 0xFFFFFF : tint, opacity), true);
            m.popMatrix();
            if (elapsed >= 0 && elapsed < 12) {
                float d = (float) elapsed / 12;
                m.pushMatrix();
                m.translate(x, 5.7f + d * d * (2 + i % 3));
                m.scale(.65f - d * .48f, .8f - d * .48f);
                context.fill(0, 0, 1, 1, colour(0xE2C5FC, opacity * (1 - d)));
                m.popMatrix();
            }
        }
        // Half-pixel terraces on the lower lip echo the jaw over the island.
        m.scale(.5f, .5f);
        int reach = (int) Math.round(45 * ease(age / 21) * out);
        if (reach > 3) {
            int edge = colour(0x846497, opacity * .8);
            context.fill(-reach, 12, -3, 13, edge);
            context.fill(3, 12, reach, 13, edge);
            int gleam = (int) Math.round(reach * .6 * (1 - ease((age - 8) / 42)));
            if (gleam > 3) {
                context.fill(-gleam, 12, -3, 13, colour(0xCAABE8, opacity));
                context.fill(3, 12, gleam, 13, colour(0xCAABE8, opacity));
            }
        }
        mark(context, 12, opacity);
        m.popMatrix();
    }

    private static void mark(DrawContext context, int mid, double opacity) {
        for (int y = -2; y <= 2; y++) {
            int r = 2 - Math.abs(y);
            context.fill(-r, mid + y, r + 1, mid + y + 1, colour(y < 0 ? 0xDBBFF2 : 0x956AB9, opacity));
        }
        context.fill(0, mid - 1, 1, mid + 2, colour(0x130F1D, opacity));
    }

    private static double sinceBreak(int index, double age) {
        for (int t = GreedName.CARD.hold(); t <= GreedName.CARD.settled(); t += GreedName.CARD.step()) {
            if ((GreedName.CARD.mask(t) & (1 << index)) != 0) return age - t;
        }
        return -1;
    }

    private static int colour(int rgb, double opacity) {
        return (int) Math.round(255 * opacity) << 24 | rgb;
    }

    private static double ease(double x) {
        x = MathHelper.clamp(x, 0., 1.);
        return x * x * (3 - 2 * x);
    }
}
