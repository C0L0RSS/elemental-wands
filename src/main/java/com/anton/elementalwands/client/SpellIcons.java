package com.anton.elementalwands.client;

import com.anton.elementalwands.data.*;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.Identifier;

/**
 * A spell's picture in the HUD slots and the hub: one 16-pixel texture per spell, in the style of the nametag
 * emblems (tools/prepare_spell_icons.py). The wand with no element has no icon.
 */
public final class SpellIcons {
    private static final int TEXTURE_SIZE = 16;

    public static void draw(DrawContext ctx, WandSpells.Spell spell, int x, int y, int size) {
        if (spell==null || spell.affinity()==WizardAffinity.NONE) return;
        ctx.drawTexture(RenderPipelines.GUI_TEXTURED, Identifier.of("elementalwands", spell.iconPath()), x, y, 0, 0,
                size, size, TEXTURE_SIZE, TEXTURE_SIZE, TEXTURE_SIZE, TEXTURE_SIZE);
    }
    private SpellIcons() {}
}
