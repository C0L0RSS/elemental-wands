package com.anton.elementalwands.entity.firstwizard;

import com.anton.elementalwands.entity.firstwizard.FirstWizardRules.Element;
import com.anton.elementalwands.entity.firstwizard.FirstWizardRules.Move;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

/**
 * The boss's name as players see it, and what the nameplate over the copy tells (the developer, Dec 10). "First Wizard"
 * stays the name in code and documents; players only ever see GREED.
 *
 * <p>On the intro's title card and the boss bar the name reads GREED for a moment, scrambles once, and then its letters
 * glitch one by one into Minecraft's obfuscated text, which keeps changing every frame, and stay that way. Over the
 * copy's head it only flashes, there and gone before most players can be sure they read it (the developer, Dec 11).
 * Everywhere else (chat, death messages) it is glitched from the start.</p>
 *
 * <p>The nameplate's upper line copies a player's ("Fire · Level 3") with only "Level" readable. While a spell forms,
 * up to just after its release, the element shows clearly: the tell for what it is about to cast. The ink moves of
 * phase two have no element and tell nothing.</p>
 *
 * <p>Common code: the server builds the boss bar's name with it, and the contract check holds its timings.</p>
 */
public final class GreedName {
    public static final String NAME = "GREED";
    /** Every letter glitched. */
    public static final int ALL = (1 << NAME.length()) - 1;
    /** On a reveal that flickers, the whole name scrambles for {@link #FLICKER} ticks this long before the letters go. */
    public static final int FLICKER_BEFORE = 10, FLICKER = 2;
    /** The order the letters go: the middle, the first, the last, then the two left. */
    private static final int[] ORDER = {2, 0, 4, 1, 3};
    /** The boss bar: a second and a half readable, one flicker, then a letter every 3 ticks. */
    public static final Reveal BAR = new Reveal(30, 3, true);
    /** The intro's title card holds it longer, as the card fades in over its first 14 ticks. */
    public static final Reveal CARD = new Reveal(40, 3, true);
    /** The nameplate over the copy: a quarter of a second readable, then a letter a tick, all gone within half a second. */
    public static final Reveal FLASH = new Reveal(5, 1, false);
    /** The tell holds this long past the release, so a late glance still catches it. */
    public static final int TELL_AFTER = 5;

    private GreedName() {}

    /**
     * How the name goes where it first shows: readable for {@code hold} ticks, then one more letter glitched every
     * {@code step} ticks until all are. With {@code flicker} the whole name scrambles once, {@link #FLICKER_BEFORE}
     * ticks before the letters start to go.
     */
    public record Reveal(int hold, int step, boolean flicker) {
        /** Which letters are glitched (bit i for letter i), {@code ticks} after the name first shows. */
        public int mask(double ticks) {
            if (ticks < 0) return 0;
            double from = hold - FLICKER_BEFORE;
            if (flicker && ticks >= from && ticks < from + FLICKER) return ALL;
            if (ticks < hold) return 0;
            int gone = Math.min(ORDER.length, 1 + (int) ((ticks - hold) / step));
            int mask = 0;
            for (int i = 0; i < gone; i++) mask |= 1 << ORDER[i];
            return mask;
        }

        /** From this many ticks after it shows, the whole name is glitched. */
        public int settled() { return hold + (ORDER.length - 1) * step; }
    }

    /** The name with the masked letters scrambling and the rest plain. Uncoloured: the caller colours the whole. */
    public static MutableText text(int mask) {
        MutableText text = Text.empty();
        int i = 0;
        while (i < NAME.length()) {
            boolean glitched = (mask >> i & 1) != 0;
            int end = i + 1;
            while (end < NAME.length() && ((mask >> end & 1) != 0) == glitched) end++;
            MutableText run = Text.literal(NAME.substring(i, end));
            text.append(glitched ? run.formatted(Formatting.OBFUSCATED) : run);
            i = end;
        }
        return text;
    }

    /** The name once it has glitched: what chat and death messages show. */
    public static MutableText glitched() { return text(ALL); }

    /** A chat line with every "GREED" in it glitched (the End encounter's messages). */
    public static MutableText inline(String message) {
        MutableText text = Text.empty();
        int from = 0, at;
        while ((at = message.indexOf(NAME, from)) >= 0) {
            if (at > from) text.append(message.substring(from, at));
            text.append(glitched());
            from = at + NAME.length();
        }
        if (from < message.length()) text.append(message.substring(from));
        return text;
    }

    /**
     * The element the nameplate shows for the spell in hand, or null to keep it glitched: from the moment the spell
     * starts forming until {@link #TELL_AFTER} ticks past its release. {@code age} is ticks since it began, negative
     * when no spell is in hand; {@code release} is its release tick from then.
     */
    public static Element tell(Move move, double age, int release) {
        if (move == null || !move.spell() || age < 0 || age > release + TELL_AFTER) return null;
        return move.element;
    }
}
