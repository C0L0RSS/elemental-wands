package com.anton.elementalwands.data;

import java.util.Locale;
import net.minecraft.text.MutableText;
import net.minecraft.text.Style;
import net.minecraft.text.StyleSpriteSource;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

/**
 * How an element is written for players: its HUD accent colour, its emblem glyph and its translated name. One table
 * for the line over a wizard's name (client/WizardNameplate), the level-up banner (client/overlay/LevelUpBanner) and
 * the server's level-up chat line, so they always agree. Common code: the server colours chat with it.
 */
public final class ElementStyle {
    /** The wizard_emblems font, whose glyphs tools/prepare_wizard_emblems.py draws. */
    public static final Style EMBLEM = Style.EMPTY.withFont(
            new StyleSpriteSource.Font(Identifier.of("elementalwands", "wizard_emblems")));

    private ElementStyle() {}

    /** The element's HUD accent (WandHudOverlay), as 0xRRGGBB. */
    public static int accent(WizardAffinity affinity) {
        return switch (affinity) {
            case FIRE -> 0xE0842C;
            case WIND -> 0xEEEDE7;
            case STONE -> 0xBCC7C3;
            case NATURE -> 0x7FD36B;
            case SPACE -> 0xB29DFF;
            case NONE -> 0xAAAAAA;
        };
    }

    /** The element's glyph in assets/elementalwands/font/wizard_emblems.json. */
    public static String emblem(WizardAffinity affinity) {
        return switch (affinity) {
            case FIRE -> "";
            case WIND -> "";
            case STONE -> "";
            case NATURE -> "";
            case SPACE -> "";
            case NONE -> "";
        };
    }

    /** The emblem as text in the emblem font, uncoloured so it keeps its own colours. */
    public static MutableText emblemText(WizardAffinity affinity) {
        return Text.literal(emblem(affinity)).setStyle(EMBLEM);
    }

    /** The element's name in title case ("Fire"), translated on the client. */
    public static MutableText name(WizardAffinity affinity) {
        return Text.translatable("nameplate.elementalwands." + affinity.name().toLowerCase(Locale.ROOT));
    }

    /** The element's name in its accent colour. */
    public static MutableText colouredName(WizardAffinity affinity) {
        return name(affinity).withColor(accent(affinity));
    }
}
