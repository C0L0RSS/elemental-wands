package com.anton.elementalwands.client.screen;

import com.anton.elementalwands.world.AtlasWindow;
import com.anton.elementalwands.world.FieldDiscovery;
import com.anton.elementalwands.world.TravelAtlas;
import java.util.Arrays;
import net.minecraft.block.MapColor;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.util.math.BlockPos;

/**
 * The Map page: a north-up sheet, the wand trail's card and the field notes. Inked cells and landmark stamps come
 * only from the traveller's survey. The trail's card says only that the wand feels a pull; a place is named in the
 * field notes once the player has found it.
 */
final class TrailMap {
    static final int LEFT = 22, TOP = 58, SIZE = 160;
    private static final Identifier PAPER = Identifier.ofVanilla("textures/map/map_background_checkerboard.png");
    private static final Identifier PLAYER = Identifier.ofVanilla("textures/map/decorations/player.png");
    private static final Identifier TERRAIN = Identifier.of("elementalwands", "dynamic/field_map");
    private byte[] rendered;
    private NativeImageBackedTexture texture;
    private static final int INK = 0xff352c20, MUTED = 0xff5a462b, TEAL = 0xff346963;
    private static final String[] PIN = {"  ###  ", " ##### ", " ## ## ", " ##### ", "  ###  ", "   #   "};
    private static final java.util.Map<FieldDiscovery, String[]> STAMPS = java.util.Map.of(
            FieldDiscovery.CHURCH, new String[]{"    #    ","   ###   ","  #   #  "," ##   ## ","#       #","##  #  ##"," # ### # "," # # # # "," ### ### "},
            FieldDiscovery.GRAVEYARD, new String[]{"         ","   ###   ","  ## ##  ","# #   # #","##  #  ##"," # ### # "," # # # # "," # # # # ","#########"},
            FieldDiscovery.AERIE, new String[]{"       # ","      ###","  #  #  #"," ### #   ","#   #    ","    ##   ","   #  #  "," ##    ##","#        "},
            FieldDiscovery.GATE, new String[]{" ####### "," ##   ## "," # # # # "," #  #  # "," # # # # "," ##   ## "," #     # ","##     ##","#########"},
            FieldDiscovery.SPELL_BOOK, new String[]{" ######  "," #    ## "," #  # ## "," # ## ## "," #    ## "," ######  "," ####### ","         ","         "},
            FieldDiscovery.CROSSING, new String[]{"  #####  ","  #   #  ","  # # #  ","  #  ##  ","  ##  #  ","  # # #  ","  #   #  ","  #####  ","         "});

    void draw(DrawContext g, TextRenderer font, NbtCompound data, AtlasWindow view, FieldDiscovery note, int mouseX, int mouseY, int accent) {
        if (!data.contains("ink")) {
            g.drawText(font, "Unfolding the map...", 24, 62, MUTED, false);
            return;
        }
        var received = new AtlasWindow(view.nether(), data.getInt("x", 0), data.getInt("z", 0), data.getInt("zoom", 0));
        String realm = data.getBoolean("nether", false) ? "Nether" : "Overworld";
        g.drawTexture(RenderPipelines.GUI_TEXTURED, PAPER, LEFT - 8, TOP - 8, 0, 0,
                SIZE + 16, SIZE + 16, 128, 128, 128, 128);
        g.enableScissor(LEFT, TOP, LEFT + SIZE, TOP + SIZE);
        int imageSize = SIZE * received.span() / view.span();
        if (texture != null) g.drawTexture(RenderPipelines.GUI_TEXTURED, TERRAIN,
                pixelX(received.left(), view), pixelY(received.top(), view), 0, 0,
                imageSize, imageSize, TravelAtlas.SIDE, TravelAtlas.SIDE, TravelAtlas.SIDE, TravelAtlas.SIDE);
        String hovered = "";
        boolean crossing = data.getString("lead", "").equals(FieldDiscovery.CROSSING.id);
        if (data.contains("from")) {
            var origin = BlockPos.fromLong(data.getLong("from", 0));
            int x = pixelX(origin.getX(), view), y = pixelY(origin.getZ(), view);
            double angle = data.getFloat("angle", 0);
            var m = g.getMatrices();
            m.pushMatrix();
            m.translate(x, y);
            m.rotate((float)angle);
            g.fill(5, -2, 14, 2, INK);
            for (int i = 0; i < 5; i++) g.fill(13 + i, -5 + i, 14 + i, 5 - i, INK);
            int light = data.getBoolean("crossing", false) ? 0xffd2a8ff : 0xffffda81;
            g.fill(6, -1, 14, 1, light);
            for (int i = 0; i < 3; i++) g.fill(14 + i, -3 + i, 15 + i, 3 - i, light);
            m.popMatrix();
            if (inside(mouseX, mouseY) && Math.hypot(mouseX - x - 12 * Math.cos(angle),
                    mouseY - y - 12 * Math.sin(angle)) <= 7) hovered = "Last wand direction";
        }
        for (var site : FieldDiscovery.PLACES) {
            for (long pin : data.getLongArray(site.id).orElse(NO_PINS)) {
                var pos = BlockPos.fromLong(pin);
                int x = pixelX(pos.getX(), view), y = pixelY(pos.getZ(), view);
                // A paper-colored rim keeps ink landmarks readable over forest and deep water.
                stamp(g, site, x - 5, y - 4, 1, 0xfff4dfb4);
                stamp(g, site, x - 3, y - 4, 1, 0xfff4dfb4);
                stamp(g, site, x - 4, y - 5, 1, 0xfff4dfb4);
                stamp(g, site, x - 4, y - 3, 1, 0xfff4dfb4);
                stamp(g, site, x - 4, y - 4, 1, INK);
                if (inside(mouseX, mouseY) && Math.abs(mouseX - x) <= 6 && Math.abs(mouseY - y) <= 6)
                    hovered = site.label + "  " + pos.getX() + ", " + pos.getZ();
            }
        }
        if (data.contains("you")) {
            var pos = BlockPos.fromLong(data.getLong("you", 0));
            int x = pixelX(pos.getX(), view), y = pixelY(pos.getZ(), view);
            var matrices = g.getMatrices();
            matrices.pushMatrix();
            matrices.translate(x, y);
            matrices.rotate((float)Math.PI * (1 + data.getInt("facing", 0) / 8f));
            g.drawTexture(RenderPipelines.GUI_TEXTURED, PLAYER, -5, -5, 0, 0, 10, 10, 8, 8, 8, 8);
            matrices.popMatrix();
        }
        g.disableScissor();
        // North, on a scrap of paper inside the frame's corner.
        g.fill(LEFT + SIZE - 12, TOP + 3, LEFT + SIZE - 3, TOP + 14, 0xD8F1E3C0);
        g.drawText(font, "N", LEFT + SIZE - 10, TOP + 5, INK, false);
        g.drawText(font, hovered.isEmpty() ? realm + " / " + view.span() + " blocks across" : hovered, 22, 248, MUTED, false);

        card(g, 196, 58, 342, 138, accent);
        g.drawText(font, "Wand trail", 201, 63, INK, false);
        g.drawText(font, trailLine(data), 201, 76, INK, false);
        g.drawWrappedText(font, net.minecraft.text.Text.literal("Sparks show the way, only when you ask."), 201, 113, 138, MUTED, false);

        card(g, 196, 142, 342, 238, 0xff8c724a);
        g.drawText(font, "Field notes", 201, 147, INK, false);
        if (note == null) {
            g.drawWrappedText(font, net.minecraft.text.Text.literal("Explore to record places and items you find."),
                    201, 163, 138, MUTED, false);
        } else {
            var entry = data.getCompoundOrEmpty("notes").getCompoundOrEmpty(note.id);
            stamp(g, note, 201, 160, 3, TEAL);
            g.drawText(font, font.trimToWidth(note.label, 106), 233, 162, INK, false);
            if (entry.contains("place")) {
                var at = BlockPos.fromLong(entry.getLong("place", 0));
                g.drawText(font, note.source == FieldDiscovery.Source.NETHER ? "Nether" : "Overworld", 233, 172, MUTED, false);
                g.drawText(font, at.getX() + ", " + at.getZ(), 233, 182, MUTED, false);
            } else {
                g.drawText(font, "Item found", 233, 172, MUTED, false);
            }
            g.drawWrappedText(font, net.minecraft.text.Text.literal(note.description), 201, 194, 138, INK, false);
        }
    }

    /**
     * What the wand says about its trail. It never names the landmark or what waits there. The crossing leg always
     * says that no particular portal is needed.
     */
    static String trailLine(NbtCompound data) {
        boolean crossing = data.getString("lead", "").equals(FieldDiscovery.CROSSING.id);
        if (!crossing && data.contains("lead") && !data.getBoolean("exhausted", false)) return "Your wand feels a pull.";
        return data.getInt("wins", 0) == 15 ? "Trail complete"
                : crossing ? "Any Nether portal will do"
                : data.contains("lead") ? "Try another area"
                : data.getBoolean("away", false) ? "No trail in this realm" : "Return to the Overworld";
    }

    private static void card(DrawContext g, int x, int y, int r, int b, int edge) {
        g.fill(x, y, r, b, edge);
        g.fill(x + 1, y + 1, r - 1, b - 1, 0xfff1e3c0);
    }
    private static final long[] NO_PINS = {};
    static boolean inside(int x, int y) { return x >= LEFT && y >= TOP && x < LEFT + SIZE && y < TOP + SIZE; }
    private static int pixelX(int x, AtlasWindow view) { return LEFT + (int)Math.floor((x - view.left()) * (double)SIZE / view.span()); }
    private static int pixelY(int z, AtlasWindow view) { return TOP + (int)Math.floor((z - view.top()) * (double)SIZE / view.span()); }
    private static void stamp(DrawContext g, FieldDiscovery site, int x, int y, int scale, int color) {
        var rows = STAMPS.getOrDefault(site, PIN);
        for (int row = 0; row < rows.length; row++) for (int col = 0; col < rows[row].length(); col++)
            if (rows[row].charAt(col) == '#') g.fill(x + col * scale, y + row * scale, x + (col + 1) * scale, y + (row + 1) * scale, color);
    }
    void receive(NbtCompound sheet) {
        byte[] ink = sheet.getByteArray("ink").orElse(null);
        if (ink == null || ink.length != TravelAtlas.SIDE * TravelAtlas.SIDE) {
            close();
            return;
        }
        if (Arrays.equals(ink, rendered)) return;
        if (texture == null) {
            texture = new NativeImageBackedTexture("Wand field map", TravelAtlas.SIDE, TravelAtlas.SIDE, true);
            MinecraftClient.getInstance().getTextureManager().registerTexture(TERRAIN, texture);
        }
        var image = texture.getImage();
        for (int i = 0; i < ink.length; i++)
            image.setColorArgb(i % TravelAtlas.SIDE, i / TravelAtlas.SIDE, MapColor.getRenderColor(ink[i]));
        texture.upload();
        rendered = ink.clone();
    }

    void close() {
        if (texture != null) MinecraftClient.getInstance().getTextureManager().destroyTexture(TERRAIN);
        texture = null;
        rendered = null;
    }
}
