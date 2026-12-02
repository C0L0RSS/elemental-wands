package com.anton.elementalwands.client.overlay;

import java.util.ArrayDeque;
import java.util.Locale;

import com.anton.elementalwands.client.BossIntroCamera;
import com.anton.elementalwands.data.ElementStyle;
import com.anton.elementalwands.data.WizardAffinity;
import com.anton.elementalwands.util.WandProgression;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.text.Text;

/**
 * The banner at the top centre of the levelling player's screen when one of their elements reaches a new level:
 * the element's emblem, "Fire reached Level 3" in the element's colour, then " · spell damage +20%" in white, on a
 * dark pill outlined in the element's colour. It fades in, stays, and fades out over {@link #SHOW_TICKS}.
 *
 * <p>The server decides the level-up and sends {@code ModNetworking.LevelUpPayload} from
 * {@code WandProgression.experience}, beside the chat line; this class only displays it. Level-ups that arrive
 * together are shown one after the other. A banner waits while the HUD is hidden (F1), while a boss cinematic owns
 * the screen ({@link BossIntroCamera#cinematic()}) and while any screen is open, and one that is interrupted plays
 * again in full once the view is clear. It is drawn, never focused, so it takes no input.</p>
 */
@Environment(EnvType.CLIENT)
public final class LevelUpBanner implements HudRenderCallback {
    /** How long one banner is up, fades included: 3.5 seconds. */
    static final int SHOW_TICKS = 70;
    static final int FADE_IN_TICKS = 6;
    static final int FADE_OUT_TICKS = 12;
    /** Top of the pill: below a single boss bar (whose bar ends at 17), so a fight's bar stays readable. */
    static final int TOP = 20;
    static final int PAD_X = 6;
    static final int PAD_Y = 3;
    /** The pill's fill, #221C16, about 85% opaque at full strength. */
    static final int FILL_RGB = 0x221C16;
    static final float FILL_OPACITY = .85f;
    /** More than any one play can earn at once; the rest of a flood is dropped rather than queued for minutes. */
    static final int MAX_WAITING = 10;

    private record Notice(WizardAffinity affinity, int level) {}

    private static final ArrayDeque<Notice> WAITING = new ArrayDeque<>();
    private static Notice current;
    /** Ticks the current banner has been shown; counts only while it can be seen. */
    private static int age;

    /** From the level-up payload: queue a banner. Unknown elements and impossible levels are ignored. */
    public static void receive(String affinity, int level) {
        WizardAffinity element;
        try {
            element = WizardAffinity.valueOf(affinity.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return;
        }
        if (element == WizardAffinity.NONE || level < 2 || WAITING.size() >= MAX_WAITING) return;
        WAITING.add(new Notice(element, level));
    }

    /** Each client tick: start the next banner, age the current one, or hold while the view is not clear. */
    public static void tick(MinecraftClient client) {
        if (client.player == null) return;
        if (!clear(client.options.hudHidden, BossIntroCamera.cinematic(), client.currentScreen != null)) {
            // Interrupted part-way: show it again in full later rather than lose the rest.
            age = 0;
            return;
        }
        if (current == null) {
            current = WAITING.poll();
            age = 0;
            return;
        }
        if (++age >= SHOW_TICKS) {
            current = null;
            age = 0;
        }
    }

    /** Forget every banner, as on leaving a world. */
    public static void reset() {
        WAITING.clear();
        current = null;
        age = 0;
    }

    @Override
    public void onHudRender(DrawContext context, RenderTickCounter tickCounter) {
        MinecraftClient client = MinecraftClient.getInstance();
        Notice notice = current;
        if (notice == null || client.player == null
                || !clear(client.options.hudHidden, BossIntroCamera.cinematic(), client.currentScreen != null)) return;
        float alpha = alpha(age + tickCounter.getTickProgress(false));
        int textAlpha = Math.round(alpha * 255);
        if (textAlpha < 4) return;

        Text line = line(notice.affinity(), notice.level());
        int textWidth = client.textRenderer.getWidth(line);
        int width = textWidth + PAD_X * 2;
        int height = client.textRenderer.fontHeight + PAD_Y * 2;
        int left = (client.getWindow().getScaledWidth() - width) / 2;
        int right = left + width, bottom = TOP + height;

        int border = textAlpha << 24 | ElementStyle.accent(notice.affinity());
        int fill = Math.round(alpha * FILL_OPACITY * 255) << 24 | FILL_RGB;
        context.fill(left + 1, TOP + 1, right - 1, bottom - 1, fill);
        // A one-pixel outline with its corners cut, so the pill reads as rounded.
        context.fill(left + 1, TOP, right - 1, TOP + 1, border);
        context.fill(left + 1, bottom - 1, right - 1, bottom, border);
        context.fill(left, TOP + 1, left + 1, bottom - 1, border);
        context.fill(right - 1, TOP + 1, right, bottom - 1, border);
        // White carries the alpha; the title's own colour replaces it, and the emblem keeps its colours.
        context.drawText(client.textRenderer, line, left + PAD_X, TOP + PAD_Y, textAlpha << 24 | 0xFFFFFF, true);
    }

    /** True when the banner may be seen: the HUD is up, no boss cinematic holds the screen and no screen is open. */
    static boolean clear(boolean hudHidden, boolean cinematic, boolean screenOpen) {
        return !hudHidden && !cinematic && !screenOpen;
    }

    /** Opacity at {@code shownTicks} into a banner: rises over the fade-in, holds at 1, falls to 0 at the end. */
    static float alpha(float shownTicks) {
        if (shownTicks <= 0 || shownTicks >= SHOW_TICKS) return 0;
        return Math.min(1, Math.min(shownTicks / FADE_IN_TICKS, (SHOW_TICKS - shownTicks) / FADE_OUT_TICKS));
    }

    /** The whole banner line: emblem, "Fire reached Level 3" in the element's colour, " · spell damage +20%". */
    static Text line(WizardAffinity affinity, int level) {
        return Text.empty()
                .append(ElementStyle.emblemText(affinity))
                .append(" ")
                .append(title(affinity, level))
                .append(bonus(level));
    }

    /** "Fire reached Level 3", in the element's colour. */
    static Text title(WizardAffinity affinity, int level) {
        return Text.translatable("banner.elementalwands.level_up", ElementStyle.name(affinity), level)
                .withColor(ElementStyle.accent(affinity));
    }

    /** " · spell damage +20%", in white. */
    static Text bonus(int level) {
        return Text.translatable("banner.elementalwands.damage", WandProgression.damageBonusPercent(level))
                .withColor(0xFFFFFF);
    }
}
