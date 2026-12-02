package com.anton.elementalwands.client;

import com.anton.elementalwands.data.EWAttachments;
import com.anton.elementalwands.data.WizardAffinity;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.render.state.CameraRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.PlayerLikeEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.text.Style;
import net.minecraft.text.StyleSpriteSource;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

/**
 * The line over a wizard's name that tells everyone their element and level, led by the element's emblem: a little
 * flame, then "Fire · Level 3". The emblems are glyphs of the wizard_emblems font, drawn by
 * tools/prepare_wizard_emblems.py. Players with no element have no line.
 *
 * <p>It sits one line above the vanilla name (and above the scoreboard's below-name line when that shows) and follows
 * the name's own rules, since it is drawn only where the name is: hidden for your own player, past 64 blocks, for
 * invisible players and by team settings; seen faintly through walls, and dimmed while the player sneaks. The level
 * is the server's, shared through {@link EWAttachments#WIZARD_LEVEL}; the element is the synced affinity.</p>
 *
 * <p>mixin/WizardNameplateMixin makes the two calls: {@link #capture} from the player renderer's render-state update
 * and {@link #submit} from its label pass.</p>
 */
@Environment(EnvType.CLIENT)
public final class WizardNameplate {
    private static final RenderStateDataKey<Text> TITLE = RenderStateDataKey.create(() -> "Wizard nameplate");
    private static final Style EMBLEM = Style.EMPTY.withFont(
            new StyleSpriteSource.Font(Identifier.of("elementalwands", "wizard_emblems")));
    /** The level's colour, a soft white so the element name leads. */
    private static final int LEVEL_COLOUR = 0xE8E8E8;
    /** How far vanilla lifts the name above the scoreboard's below-name line: 9 pixels by 1.15, at the label's 0.025 scale, in world height. */
    private static final float BELOW_NAME_LIFT = 9 * 1.15f * .025f;
    /** One label line in the label's own pixels (its background is 10 tall), as vanilla's ears shift uses. */
    private static final int LINE_PIXELS = 10;
    /** Built once per element and level; translations still follow the language. */
    private static final Text[][] TITLES = new Text[WizardAffinity.values().length][8];

    private WizardNameplate() {}

    /** From the render-state update: the title for a player whose name will be drawn. */
    public static void capture(PlayerLikeEntity entity, PlayerEntityRenderState state) {
        if (state.displayName == null || !(entity instanceof PlayerEntity player)) return;
        WizardAffinity affinity = EWAttachments.getAffinity(player);
        int level = player.getAttachedOrElse(EWAttachments.WIZARD_LEVEL, 0);
        if (affinity == WizardAffinity.NONE || level < 1 || level >= TITLES[0].length) return;
        Text title = TITLES[affinity.ordinal()][level];
        if (title == null) TITLES[affinity.ordinal()][level] = title = title(affinity, level);
        state.setData(TITLE, title);
    }

    /** From the label pass, before the name is drawn: the title, one line above it. */
    public static void submit(PlayerEntityRenderState state, MatrixStack matrices, OrderedRenderCommandQueue queue,
            CameraRenderState camera) {
        Text title = state.getData(TITLE);
        if (title == null || state.displayName == null || state.nameLabelPos == null) return;
        matrices.push();
        // Where the name is: vanilla lifts it in world height when the below-name line shows.
        if (state.playerName != null) matrices.translate(0, BELOW_NAME_LIFT, 0);
        // Then one line higher in the label's own space, which faces the camera, so the gap holds from any angle.
        // Otherwise the same arguments vanilla gives the name, so the two lines behave alike.
        queue.submitLabel(matrices, state.nameLabelPos, (state.extraEars ? -10 : 0) - LINE_PIXELS, title, !state.sneaking,
                state.light, state.squaredDistanceToCamera, camera);
        matrices.pop();
    }

    private static Text title(WizardAffinity affinity, int level) {
        String element = affinity.name().toLowerCase(java.util.Locale.ROOT);
        return Text.empty()
                // Uncoloured, so the emblem keeps its own colours.
                .append(Text.literal(emblem(affinity)).setStyle(EMBLEM))
                .append(" ")
                .append(Text.translatable("nameplate.elementalwands." + element).withColor(accent(affinity)))
                .append(Text.literal(" · ").withColor(LEVEL_COLOUR))
                .append(Text.translatable("nameplate.elementalwands.level", level).withColor(LEVEL_COLOUR));
    }

    /** The element's HUD accent (WandHudOverlay). */
    private static int accent(WizardAffinity affinity) {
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
    private static String emblem(WizardAffinity affinity) {
        return switch (affinity) {
            case FIRE -> "";
            case WIND -> "";
            case STONE -> "";
            case NATURE -> "";
            case SPACE -> "";
            case NONE -> "";
        };
    }
}
