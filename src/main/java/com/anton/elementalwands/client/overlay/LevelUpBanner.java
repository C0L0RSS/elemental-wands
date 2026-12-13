package com.anton.elementalwands.client.overlay;

import com.anton.elementalwands.registry.ModSounds;
import net.minecraft.client.sound.PositionedSoundInstance;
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
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

/**
 * The banner at the top centre of the levelling player's screen when one of their elements reaches a new level:
 * the element's emblem, "Fire reached Level 3" in the element's colour, then " · spell damage now +20%" in white,
 * inside the wood frame the spell HUD draws around its ability icons, stretched to the line's width. It fades in,
 * stays, and fades out over {@link #SHOW_TICKS}.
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
    /** Top of the frame: below a single boss bar (whose bar ends at 17), so a fight's bar stays readable. */
    static final int TOP = 20;
    /** The frame is this tall whatever the line; the line's width sets how wide it is. */
    static final int HEIGHT = 24;
    /** From the frame's outer edge to the text: the six-pixel wood, its inner shadow and a little air. */
    static final int PAD_X = 11;
    /** The spell HUD's sheet. Its first ability frame, the lit one, is the 36-pixel square at the top left. */
    private static final Identifier HUD_TEXTURE = Identifier.of("elementalwands", "textures/gui/wand_hud_v2.png");
    private static final int FRAME = 36, CORNER = 8, SHEET = 256;
    /** Two plain stretches of the frame's top and bottom rails, left and right of the jewel, laid alternately. */
    private static final int RAIL_A = 8, RAIL_B = 22, RAIL = 6;
    /** The jewel in the middle of the top rail, and the small stud under it in the bottom one. */
    private static final int JEWEL = 14, JEWEL_WIDTH = 7;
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
            if (current != null)
                client.getSoundManager().play(PositionedSoundInstance.master(ModSounds.UI_WAND_LEVEL_UP, 1f, .62f));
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
        int left = (client.getWindow().getScaledWidth() - width) / 2;
        // White carries the alpha: it fades the frame, and under the text the title's own colour replaces it.
        int tint = textAlpha << 24 | 0xFFFFFF;
        frame(context, left, TOP, width, tint);
        context.drawText(client.textRenderer, line, left + PAD_X, TOP + 8, tint, true);
    }

    /**
     * The ability icon's frame at this width: its four corners as drawn, its rails repeated between them, its jewel
     * at the middle of the top, and its dark glass stretched across the inside.
     */
    private static void frame(DrawContext g, int x, int y, int width, int tint) {
        int right = x + width - CORNER, bottom = y + HEIGHT - CORNER, far = FRAME - CORNER;
        // The glass: one texel of the frame's inside, stretched.
        g.drawTexture(RenderPipelines.GUI_TEXTURED, HUD_TEXTURE, x + CORNER, y + CORNER,
                CORNER + 2, CORNER + 2, width - 2 * CORNER, HEIGHT - 2 * CORNER, 1, 1, SHEET, SHEET, tint);
        for (int at = x + CORNER, tile = 0; at < right; at += RAIL, tile++) {
            int u = tile % 2 == 0 ? RAIL_A : RAIL_B, w = Math.min(RAIL, right - at);
            piece(g, at, y, u, 0, w, CORNER, tint);
            piece(g, at, bottom, u, far, w, CORNER, tint);
        }
        // The sides are shorter than the square's, so one stretch of each covers them.
        piece(g, x, y + CORNER, 0, CORNER, CORNER, HEIGHT - 2 * CORNER, tint);
        piece(g, right, y + CORNER, far, CORNER, CORNER, HEIGHT - 2 * CORNER, tint);
        piece(g, x, y, 0, 0, CORNER, CORNER, tint);
        piece(g, right, y, far, 0, CORNER, CORNER, tint);
        piece(g, x, bottom, 0, far, CORNER, CORNER, tint);
        piece(g, right, bottom, far, far, CORNER, CORNER, tint);
        int middle = x + (width - JEWEL_WIDTH) / 2;
        piece(g, middle, y, JEWEL, 0, JEWEL_WIDTH, CORNER, tint);
        piece(g, middle, bottom, JEWEL, far, JEWEL_WIDTH, CORNER, tint);
    }

    private static void piece(DrawContext g, int x, int y, int u, int v, int width, int height, int tint) {
        g.drawTexture(RenderPipelines.GUI_TEXTURED, HUD_TEXTURE, x, y, u, v, width, height, SHEET, SHEET, tint);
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

    /** "Fire reached Level 3", in the element's colour; the sixth and last level says it is the last. */
    static Text title(WizardAffinity affinity, int level) {
        return Text.translatable(level >= 6 ? "banner.elementalwands.level_max" : "banner.elementalwands.level_up", ElementStyle.name(affinity), level)
                .withColor(ElementStyle.accent(affinity));
    }

    /** " · spell damage now +20%", in white. */
    static Text bonus(int level) {
        return Text.translatable("banner.elementalwands.damage", WandProgression.damageBonusPercent(level))
                .withColor(0xFFFFFF);
    }
}
