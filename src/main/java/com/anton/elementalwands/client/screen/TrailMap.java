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
import net.minecraft.client.gui.DrawContext;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ColorHelper;

/**
 * The Map page: a north-up sheet, the next challenge's card and the field notes. Inked cells and landmark stamps come
 * only from the traveller's survey. The challenge card says only that the wand can point the way and to gear up first;
 * a place is named in the field notes once the player has found it.
 */
final class TrailMap {
    static final int LEFT = 22, TOP = 58, SIZE = 160;
    private static final Identifier PLAYER = Identifier.ofVanilla("textures/map/decorations/player.png");
    private static final Identifier TERRAIN = Identifier.of("elementalwands", "dynamic/field_map");
    private byte[] rendered;
    private NativeImageBackedTexture texture;
    private static final int INK = 0xff352c20, MUTED = 0xff5a462b, TEAL = 0xff346963;
    private static final String[] PIN = {"  ###  ", " ##### ", " ## ## ", " ##### ", "  ###  ", "   #   "};
    private static final java.util.Map<FieldDiscovery, String[]> STAMPS = java.util.Map.ofEntries(
            java.util.Map.entry(FieldDiscovery.CHURCH, new String[]{"    #    ","   ###   ","  #   #  "," ##   ## ","#       #","##  #  ##"," # ### # "," # # # # "," ### ### "}),
            java.util.Map.entry(FieldDiscovery.GRAVEYARD, new String[]{"         ","   ###   ","  ## ##  ","# #   # #","##  #  ##"," # ### # "," # # # # "," # # # # ","#########"}),
            java.util.Map.entry(FieldDiscovery.AERIE, new String[]{"       # ","      ###","  #  #  #"," ### #   ","#   #    ","    ##   ","   #  #  "," ##    ##","#        "}),
            java.util.Map.entry(FieldDiscovery.GATE, new String[]{" ####### "," ##   ## "," # # # # "," #  #  # "," # # # # "," ##   ## "," #     # ","##     ##","#########"}),
            java.util.Map.entry(FieldDiscovery.SPELL_BOOK, new String[]{" ######  "," #    ## "," #  # ## "," # ## ## "," #    ## "," ######  "," ####### ","         ","         "}),
            java.util.Map.entry(FieldDiscovery.SHARD, new String[]{"     #   ","    ##   ","   ####  ","  ## ##  ","  # #### "," ####### "," ######  "," #####   ","  ##     "}),
            java.util.Map.entry(FieldDiscovery.CROSSING, new String[]{"  #####  ","  #   #  ","  # # #  ","  #  ##  ","  ##  #  ","  # # #  ","  #   #  ","  #####  ","         "}),
            java.util.Map.entry(FieldDiscovery.WILD_SPRING, new String[]{"    #    "," #  #  # ","  # # #  ","         ","#########"," #     # "," # ### # ","  #   #  ","   ###   "}),
            java.util.Map.entry(FieldDiscovery.COUNTING_HOUSE, new String[]{" ##      "," # ####  ","# # #  ##","### #  # ","    # # #","    # ###","    #    ","   ###   ","  #####  "}));
    private static final String[] BALANCED = {"    #    "," ####### "," #  #  # ","# # # # #","### # ###","    #    ","    #    ","   ###   ","  #####  "};

    private static boolean containsPin(long[] pins, long pin) {
        for (long recorded : pins) if (recorded == pin) return true;
        return false;
    }

    void draw(DrawContext g, PaperText lettering, NbtCompound data, AtlasWindow view, FieldDiscovery note, int mouseX, int mouseY, int accent) {
        if (!data.contains("ink")) {
            lettering.draw(g, "Unfolding the map...", 24, 62, MUTED, false);
            return;
        }
        var received = new AtlasWindow(view.nether(), data.getInt("x", 0), data.getInt("z", 0), data.getInt("zoom", 0));
        String realm = data.getBoolean("nether", false) ? "Nether" : "Overworld";
        // Framed in ink like the other panels; the terrain is washed onto the parchment itself.
        PaperInk.card(g, LEFT - 4, TOP - 4, LEFT + SIZE + 4, TOP + SIZE + 4, WandHubScreen.BORDER);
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
        long[] restored = data.getLongArray("restoredCountingHouses").orElse(NO_PINS);
        for (var site : FieldDiscovery.PLACES) {
            for (long pin : data.getLongArray(site.id).orElse(NO_PINS)) {
                var pos = BlockPos.fromLong(pin);
                boolean balanced = site == FieldDiscovery.COUNTING_HOUSE
                        && containsPin(restored, pin);
                var rows = balanced ? BALANCED : STAMPS.getOrDefault(site, PIN);
                int x = pixelX(pos.getX(), view), y = pixelY(pos.getZ(), view);
                // A paper-colored rim keeps ink landmarks readable over forest and deep water.
                stamp(g, rows, x - 5, y - 4, 1, 0xfff4dfb4);
                stamp(g, rows, x - 3, y - 4, 1, 0xfff4dfb4);
                stamp(g, rows, x - 4, y - 5, 1, 0xfff4dfb4);
                stamp(g, rows, x - 4, y - 3, 1, 0xfff4dfb4);
                stamp(g, rows, x - 4, y - 4, 1, INK);
                if (inside(mouseX, mouseY) && Math.abs(mouseX - x) <= 6 && Math.abs(mouseY - y) <= 6)
                    hovered = (balanced ? "Restored counting house" : site.label) + "  " + pos.getX() + ", " + pos.getZ();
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
        lettering.draw(g, "N", LEFT + SIZE - 10, TOP + 5, INK, false);
        lettering.draw(g, hovered.isEmpty() ? realm + " / " + view.span() + " blocks across" : hovered, 22, 248, MUTED, false);

        // The hub places Show directions between the trail's two lines and the reminder to gear up.
        PaperInk.card(g, 196, 58, 342, 131, accent);
        lettering.draw(g, "Next challenge", 201, 63, INK, false);
        String[] trail = trailLine(data).split("\n");
        for (int i = 0; i < trail.length; i++) lettering.draw(g, trail[i], 201, 75 + i * 10, INK, false);
        if (data.contains("lead")) lettering.draw(g, "Gear up first.", 201, 119, MUTED, false);

        // A place's note is where it is; only an item's note has a line to say what it does.
        PaperInk.card(g, 196, 137, 342, 238, WandHubScreen.BORDER);
        lettering.draw(g, "Field notes", 201, 142, INK, false);
        if (note == null) {
            lettering.paragraph(g, "Places you find appear here.", 201, 158, 138, 68, 10, MUTED);
        } else {
            var entry = data.getCompoundOrEmpty("notes").getCompoundOrEmpty(note.id);
            stamp(g, entry.getBoolean("restored", false) ? BALANCED : STAMPS.getOrDefault(note, PIN), 201, 155, 3, TEAL);
            lettering.draw(g, lettering.trim(note.label, 106), 233, 157, INK, false);
            if (entry.contains("place")) {
                var at = BlockPos.fromLong(entry.getLong("place", 0));
                lettering.draw(g, note.source == FieldDiscovery.Source.NETHER ? "Nether" : "Overworld", 233, 167, MUTED, false);
                lettering.draw(g, at.getX() + ", " + at.getZ(), 233, 177, MUTED, false);
            } else {
                lettering.draw(g, "Item found", 233, 167, MUTED, false);
            }
            if (!note.description.isEmpty()) lettering.paragraph(g, note.description, 201, 189, 138, 42, 10, INK);
        }
    }

    /**
     * What the wand says about its trail, in at most two lines split at a newline. It never names the landmark or
     * what waits there. The crossing leg always says that no particular portal is needed.
     */
    static String trailLine(NbtCompound data) {
        boolean crossing = data.getString("lead", "").equals(FieldDiscovery.CROSSING.id);
        if (!crossing && data.contains("lead") && !data.getBoolean("exhausted", false)) return "Your wand can point\nthe way.";
        return data.getInt("wins", 0) == 15 ? "Trail complete"
                : crossing ? "Any lit portal will do"
                : data.contains("lead") ? "Try another area"
                : data.getBoolean("away", false) ? "No trail in this realm" : "Return to the\nOverworld";
    }

    private static final long[] NO_PINS = {};
    static boolean inside(int x, int y) { return x >= LEFT && y >= TOP && x < LEFT + SIZE && y < TOP + SIZE; }
    private static int pixelX(int x, AtlasWindow view) { return LEFT + (int)Math.floor((x - view.left()) * (double)SIZE / view.span()); }
    private static int pixelY(int z, AtlasWindow view) { return TOP + (int)Math.floor((z - view.top()) * (double)SIZE / view.span()); }
    private static void stamp(DrawContext g, String[] rows, int x, int y, int scale, int color) {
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
            image.setColorArgb(i % TravelAtlas.SIDE, i / TravelAtlas.SIDE, wash(MapColor.getRenderColor(ink[i])));
        texture.upload();
        rendered = ink.clone();
    }

    /**
     * A map colour as a watercolour wash on the parchment: about half its saturation, its blues turned toward slate
     * and its colours warmed, and partly see-through so the paper's grain shows. Darker ground takes more pigment.
     * Unexplored cells stay clear.
     */
    static int wash(int argb) {
        int alpha = argb >>> 24;
        if (alpha == 0) return 0;
        float r = argb >> 16 & 255, g = argb >> 8 & 255, b = argb & 255;
        float lum = .299f * r + .587f * g + .114f * b;
        r = lum + (r - lum) * .55f;
        g = lum + (g - lum) * .55f;
        b = lum + (b - lum) * .55f;
        float red = .94f * r + .08f * g, green = .06f * r + .86f * g + .14f * b, blue = .02f * r + .14f * g + .74f * b;
        float pigment = (.5f + .32f * (1 - lum / 255)) * alpha / 255;
        return ColorHelper.getArgb(Math.round(pigment * 255), channel(red), channel(green), channel(blue));
    }
    private static int channel(float value) { return Math.clamp(Math.round(value), 0, 255); }

    void close() {
        if (texture != null) MinecraftClient.getInstance().getTextureManager().destroyTexture(TERRAIN);
        texture = null;
        rendered = null;
    }
}
