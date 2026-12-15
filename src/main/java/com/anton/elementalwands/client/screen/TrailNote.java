package com.anton.elementalwands.client.screen;

import com.anton.elementalwands.client.BossIntroCamera;
import com.anton.elementalwands.client.ClientPlayerData;
import com.anton.elementalwands.client.WandControls;
import com.anton.elementalwands.data.ElementStyle;
import com.anton.elementalwands.network.ModNetworking.TrailHintPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.util.Identifier;

/** The new player's one-time reminder to open the map. Only Show directions starts the sparks. */
public final class TrailNote {
    static final String TITLE = "Ready for a challenge?", GEAR = "Gear up before you head out.";
    private static final Identifier PARCHMENT = Identifier.of("elementalwands", "textures/gui/hub/parchment.png");
    private static final int LIFETIME = 6000;
    private static boolean openedMap;
    private static final int SLIDE = 8, ICON_SPACE = 36, PAD = 9, HEIGHT = 42, MEDALLION = 24;
    private static int age = -1, leaving = -1;

    private TrailNote() {}

    public static void init() {
        HudRenderCallback.EVENT.register(TrailNote::render);
        ClientPlayNetworking.registerGlobalReceiver(TrailHintPayload.ID, (hint, context) -> {
            // The map may have opened while the hint was on its way.
            if (!openedMap) show();
        });
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (age < 0 || client.player == null) return;
            if (++age >= LIFETIME && leaving < 0) leaving = 0;
            if (leaving >= 0 && ++leaving >= SLIDE) age = leaving = -1;
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            openedMap = false;
            age = leaving = -1;
        });
    }

    public static void show() {
        age = 0;
        leaving = -1;
    }

    static void mapOpened() {
        openedMap = true;
        age = leaving = -1;
    }

    public static boolean showing() { return age >= 0 && leaving < 0; }

    static String keyLine() { return "Press " + WandControls.mapLabel() + " for directions."; }

    private static void render(DrawContext g, RenderTickCounter counter) {
        var client = MinecraftClient.getInstance();
        if (age < 0 || client.player == null || client.options.hudHidden || client.currentScreen != null
                || BossIntroCamera.cinematic() || PartyInvites.showing()) return;
        var font = client.textRenderer;
        String keys = keyLine();
        int width = ICON_SPACE + Math.max(font.getWidth(TITLE), Math.max(font.getWidth(GEAR), font.getWidth(keys))) + PAD;
        float delta = counter.getTickProgress(false);
        float shown = leaving >= 0 ? 1 - Math.min(1, (leaving + delta) / SLIDE) : Math.min(1, (age + delta) / SLIDE);
        shown = shown * shown * (3 - 2 * shown);
        // It slides in from the right edge and rests four pixels inside it, below any status effect icons.
        int x = g.getScaledWindowWidth() - Math.round((width + 4) * shown), y = 4 + effectRows(client) * 26;
        parchment(g, x, y, width);
        medallion(g, font, x + 7, y + (HEIGHT - MEDALLION) / 2);
        g.drawText(font, TITLE, x + ICON_SPACE, y + 8, WandHubScreen.INK, false);
        g.drawText(font, GEAR, x + ICON_SPACE, y + 19, WandHubScreen.MUTED, false);
        g.drawText(font, keys, x + ICON_SPACE, y + 29, WandHubScreen.MUTED, false);
    }

    /** The rows of effect icons the game draws in the same corner: harmful ones sit in the second row. */
    static int effectRows(MinecraftClient client) {
        int rows = 0;
        for (var effect : client.player.getStatusEffects()) {
            if (!effect.shouldShowIcon()) continue;
            if (!effect.getEffectType().value().isBeneficial()) return 2;
            rows = 1;
        }
        return rows;
    }

    /** Paper cut to the card's rounded ink corners, so no square corner shows past the line on the world behind. */
    static void parchment(DrawContext g, int x, int y, int width) {
        for (int row = 0; row < 3; row++) {
            int cut = 3 - row;
            paper(g, x, y, cut, row, width - 2 * cut, 1);
            paper(g, x, y, cut, HEIGHT - 1 - row, width - 2 * cut, 1);
        }
        paper(g, x, y, 0, 3, width, HEIGHT - 6);
        PaperInk.card(g, x, y, x + width, y + HEIGHT, WandHubScreen.BORDER);
    }

    private static void paper(DrawContext g, int x, int y, int dx, int dy, int width, int height) {
        g.drawTexture(RenderPipelines.GUI_TEXTURED, PARCHMENT, x + dx, y + dy, 40 + dx, 100 + dy, width, height, 512, 512);
    }

    /** The hub's element medallion at twice its size: the player's emblem on a sepia stamp. */
    private static void medallion(DrawContext g, TextRenderer font, int x, int y) {
        PaperInk.stamp(g, x, y, MEDALLION, PaperInk.SEPIA);
        var m = g.getMatrices();
        m.pushMatrix();
        m.translate(x + MEDALLION / 2f - 8, y + MEDALLION / 2f - 8);
        m.scale(2, 2);
        // Uncoloured, so the emblem keeps its own colours.
        g.drawText(font, ElementStyle.emblemText(ClientPlayerData.getAffinity()), 0, 0, 0xFFFFFFFF, false);
        m.popMatrix();
    }
}
