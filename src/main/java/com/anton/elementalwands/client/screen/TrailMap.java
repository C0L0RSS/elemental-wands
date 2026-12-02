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

/** North-up parchment sheet. Inked cells and landmark stamps come only from the traveller's survey. */
final class TrailMap {
    static final int LEFT = 26, TOP = 57, SIZE = 160;
    private static final Identifier PAPER = Identifier.ofVanilla("textures/map/map_background_checkerboard.png");
    private static final Identifier PLAYER = Identifier.ofVanilla("textures/map/decorations/player.png");
    private static final Identifier TERRAIN = Identifier.of("elementalwands", "dynamic/field_map");
    private byte[] rendered;
    private NativeImageBackedTexture texture;
    private static final int INK = 0xff443923, MUTED = 0xff715a39, TEAL = 0xff346963;
    private static final String[] PIN = {"  ###  ", " ##### ", " ## ## ", " ##### ", "  ###  ", "   #   "};
    private static final java.util.Map<FieldDiscovery, String[]> STAMPS = java.util.Map.of(
            FieldDiscovery.CHURCH, new String[]{"    #    ","   ###   ","  #   #  "," ##   ## ","#       #","##  #  ##"," # ### # "," # # # # "," ### ### "},
            FieldDiscovery.GRAVEYARD, new String[]{"         ","   ###   ","  ## ##  ","# #   # #","##  #  ##"," # ### # "," # # # # "," # # # # ","#########"},
            FieldDiscovery.AERIE, new String[]{"       # ","      ###","  #  #  #"," ### #   ","#   #    ","    ##   ","   #  #  "," ##    ##","#        "},
            FieldDiscovery.GATE, new String[]{" ####### "," ##   ## "," # # # # "," #  #  # "," # # # # "," ##   ## "," #     # ","##     ##","#########"},
            FieldDiscovery.SPELL_BOOK, new String[]{" ######  "," #    ## "," #  # ## "," # ## ## "," #    ## "," ######  "," ####### ","         ","         "},
            FieldDiscovery.CROSSING, new String[]{"  #####  ","  #   #  ","  # # #  ","  #  ##  ","  ##  #  ","  # # #  ","  #   #  ","  #####  ","         "});

    void draw(DrawContext g, TextRenderer font, NbtCompound data, AtlasWindow view, FieldDiscovery note, int mouseX, int mouseY) {
        g.drawText(font, "Field map", 43, 21, INK, false);
        if (!data.contains("ink")) {
            g.drawText(font, "Unfolding the map...", 24, 58, MUTED, false);
            return;
        }
        var received = new AtlasWindow(view.nether(), data.getInt("x", 0), data.getInt("z", 0), data.getInt("zoom", 0));
        String realm = data.getBoolean("nether", false) ? "Nether" : "Overworld";
        g.drawText(font, realm + "  /  " + view.span() + " blocks across", 28, 37, MUTED, false);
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
        g.drawText(font, "N", LEFT + SIZE + 11, TOP, MUTED, false);
        g.drawText(font, hovered.isEmpty() ? "Drag to pan / Scroll to zoom" : hovered, 22, 225, MUTED, false);
        g.drawText(font, "Field notes", 210, 61, INK, false);
        g.fill(210, 73, 338, 74, 0xffb19a72);
        if (note == null) {
            g.drawWrappedText(font, net.minecraft.text.Text.literal("Explore to record places and items you find."),
                    210, 85, 126, MUTED, false);
        } else {
            var entry = data.getCompoundOrEmpty("notes").getCompoundOrEmpty(note.id);
            stamp(g, note, 211, 82, 3, TEAL);
            g.drawText(font, note.label, 210, 116, INK, false);
            g.drawWrappedText(font, net.minecraft.text.Text.literal(note.description), 210, 131, 127, INK, false);
            if (entry.contains("place")) {
                var at = BlockPos.fromLong(entry.getLong("place", 0));
                g.drawText(font, note.source == FieldDiscovery.Source.NETHER ? "Nether" : "Overworld", 210, 173, MUTED, false);
                g.drawText(font, at.getX() + ", " + at.getZ(), 210, 184, MUTED, false);
            } else {
                g.drawText(font, "Item found", 210, 173, MUTED, false);
            }
        }
        // The crossing leg always says that no particular portal is needed.
        if (crossing || !data.contains("lead") || data.getBoolean("exhausted", false)) {
            String status = data.getInt("wins", 0) == 15 ? "Trail complete"
                    : crossing ? "Any Nether portal will do"
                    : data.contains("lead") ? "Try another area"
                    : data.getBoolean("away", false) ? "No trail in this realm" : "Return to the Overworld";
            g.drawText(font, status, 210, 225, MUTED, false);
        }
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
