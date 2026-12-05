package com.anton.elementalwands.client.screen;

import java.util.List;
import java.util.Locale;
import com.anton.elementalwands.world.AtlasWindow;
import com.anton.elementalwands.world.FieldDiscovery;
import com.anton.elementalwands.client.ClientPlayerData;
import com.anton.elementalwands.client.WandControls;
import com.anton.elementalwands.data.*;
import com.anton.elementalwands.network.ModNetworking;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.client.gui.screen.option.ControlsOptionsScreen;
import net.minecraft.client.gui.tooltip.HoveredTooltipPositioner;
import net.minecraft.client.gui.tooltip.Tooltip;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

/**
 * The parchment hub. The page tabs stand in a column left of the paper and the player's wizard in a column
 * right of it, so the paper holds only the open page. Everything shown is synced server state.
 */
public final class WandHubScreen extends Screen {
    public static final int PAPER_WIDTH = 360, PAPER_HEIGHT = 266;
    /** Width of the column either side of the paper: the page tabs on the left, the wizard on the right. */
    public static final int SIDE = 56;
    private static final int TAB_TOP = 60, TAB_STEP = 23;
    /** Spells listed on one page of the Loadout or the Store. */
    /** Spells to a page: the Store's taller rows hold a price, and five of them show most elements whole. */
    private static final int LOADOUT_ROWS = 4, STORE_ROWS = 5;
    /** The wizard beside the paper: the top of the model's box, and the model's size in pixels to a block. */
    private static final int WIZARD_TOP = 92, WIZARD_SIZE = 55;
    /**
     * The box the wizard is drawn in, in paper units. The game centres the model in it and clips to it, so it is wide
     * and tall around the model's middle: a held wand or sword reaches over the paper instead of being cut off.
     */
    private static final int WIZARD_MIDDLE_X = PAPER_WIDTH + SIDE / 2, WIZARD_MIDDLE_Y = WIZARD_TOP + 64,
            WIZARD_HALF_WIDTH = 64, WIZARD_HALF_HEIGHT = 84;
    static final int INK = 0xFF352C20, MUTED = 0xFF5A462B, BORDER = 0xFF8C724A;
    /** The icon plate: the parchment's border ink, with a shaded top and left and a lit bottom and right. */
    private static final int PLATE = 0xFF8A6A45, PLATE_EDGE = 0xFF5E4630, PLATE_SHADE = 0xFF745739, PLATE_LIGHT = 0xFF9E7D53;
    /** What a Store price means, always beside the word that says it. */
    private static final int OWNED = 0xFF2B6E2A, FREE = 0xFF8C5A00, AFFORDABLE = 0xFF1F6A73, SHORT = 0xFF962E22;
    private static final int BASIC_COLOR = 0xFF397849, TECHNIQUE_COLOR = 0xFF356C96, ULTIMATE_COLOR = 0xFF853D71;
    /** Controls page order: slots 1-5, then the spell alternate (input index 3). */
    private static final int[] CONTROL_ORDER = {0, 1, 2, 4, 5, 3};
    private String selected = "", stamp = "", message = "";
    private enum Page {
        LOADOUT("Loadout"), STORE("Store"), MAP("Map"), CONTROLS("Controls"), GUIDE("Guide"), ELEMENTS("");
        final String tab;
        Page(String tab) { this.tab = tab; }
    }
    private final java.util.EnumMap<Page, PaperButton> bookmarks = new java.util.EnumMap<>(Page.class);
    private Page page = Page.LOADOUT;
    private net.minecraft.nbt.NbtCompound atlas = new net.minecraft.nbt.NbtCompound();
    private final TrailMap fieldMap = new TrailMap();
    private List<FieldDiscovery> notes = List.of();
    private FieldDiscovery selectedNote;

    private FieldDiscovery currentNote() {
        return selectedNote != null && notes.contains(selectedNote) ? selectedNote : notes.isEmpty() ? null : notes.getFirst();
    }
    private void turnNote(int step) {
        selectedNote = notes.get(Math.clamp(notes.indexOf(currentNote()) + step, 0, notes.size() - 1));
        refresh();
    }
    private boolean followPlayer = true, draggingMap, mapDirty;
    private String pendingRealm = "";
    private double mapX, mapZ;
    private int mapZoom, lastMapRequest;
    private double zoomScroll;

    private AtlasWindow mapWindow() {
        return new AtlasWindow(atlas.getBoolean("nether", false), (int)Math.round(mapX), (int)Math.round(mapZ), mapZoom);
    }

    public void receiveSheet(net.minecraft.nbt.NbtCompound data) {
        if (page != Page.MAP) return;
        String realm = data.getBoolean("nether", false) ? "N" : "O";
        if (!pendingRealm.isEmpty() && !pendingRealm.equals(realm)) return;
        if (followPlayer && !data.getString("request", "").isEmpty()) return;
        if (!followPlayer && pendingRealm.isEmpty() && data.getBoolean("nether", false) != atlas.getBoolean("nether", false)) return;
        if (followPlayer || !pendingRealm.isEmpty()) {
            mapX = data.getInt("x", 0);
            mapZ = data.getInt("z", 0);
        }
        pendingRealm = "";
        atlas = data;
        notes = FieldDiscovery.recorded(data.getCompoundOrEmpty("notes"));
        fieldMap.receive(data);
        refresh();
    }
    /** Opens a page from its tab. The Store keeps its category filter while other pages are visited. */
    private void open(Page next) {
        if (page == next) return;
        binding = -1;
        draggingMap = false;
        libraryPage = 0;
        selected = "";
        // A message belongs to the page it answered.
        message = "";
        page = next;
        if (next == Page.MAP) {
            followPlayer = true;
            pendingRealm = "";
            mapZoom = 0;
            notes = List.of();
            selectedNote = null;
            atlas = new net.minecraft.nbt.NbtCompound();
        }
        refresh();
        if (next == Page.MAP) requestMap();
    }

    private void requestMap() {
        String request = pendingRealm;
        if (request.isEmpty() && !followPlayer) {
            request = (atlas.getBoolean("nether", false) ? "N/" : "O/") + Math.round(mapX) + "/" + Math.round(mapZ);
        }
        action("atlas", mapZoom, request);
        lastMapRequest = ticks;
        mapDirty = false;
    }

    private void zoomMap(int change) {
        mapZoom = Math.clamp(mapZoom + change, 0, AtlasWindow.MAX_ZOOM);
        mapDirty = true;
        refresh();
    }

    private void recenterMap() {
        followPlayer = true;
        pendingRealm = "";
        mapDirty = true;
    }

    private void switchMapRealm() {
        followPlayer = false;
        pendingRealm = atlas.getBoolean("nether", false) ? "O" : "N";
        mapDirty = true;
    }
    private int libraryPage, selectedSlot, categoryFilter = -1;
    public static WandHubScreen guide() { var screen = new WandHubScreen(); screen.page = Page.GUIDE; return screen; }
    private int binding = -1, ticks;
    private float scale = 1;
    private int originX, originY;
    /** Whether the wizard's column fits beside the paper without shrinking it. */
    private boolean wizard;

    public WandHubScreen() {
        super(Text.literal("Wand Hub"));
        // The ribbon sheet has a row for each page with a bookmark, in the pages' order.
        for (Page tab : Page.values()) {
            if (tab.tab.isEmpty()) continue;
            bookmarks.put(tab, PaperButton.bookmark(tab.ordinal(), Text.literal(tab.tab),
                    TAB_TOP + tab.ordinal() * TAB_STEP, () -> open(tab)));
        }
    }
    @Override protected void init() {
        WandControls.clear();
        stamp = ""; refresh();
    }
    /** Where the paper's top left corner is on screen, and the scale it is drawn at. */
    public int paperX() { return originX; }
    public int paperY() { return originY; }
    public float paperScale() { return scale; }

    public void feedback(String text) { message = text; stamp = ""; refresh(); }
    private List<WandSpells.Spell> library() {
        return WandSpells.forAffinity(ClientPlayerData.getAffinity()).stream()
                .filter(s -> page == Page.STORE || ClientPlayerData.owns(s))
                .filter(s -> page != Page.STORE || categoryFilter < 0 || s.category().slot() == categoryFilter).toList();
    }
    /** The paper is never shrunk to make room for the wizard: the wizard is left out instead. */
    private void layout(WizardAffinity affinity) {
        boolean tabs = affinity != WizardAffinity.NONE;
        float tall = Math.min(1f, (height - 8f) / PAPER_HEIGHT);
        float withTabs = Math.min(tall, (width - 8f) / (PAPER_WIDTH + (tabs ? SIDE : 0)));
        float withBoth = Math.min(tall, (width - 8f) / (PAPER_WIDTH + 2 * SIDE));
        wizard = tabs && withBoth >= withTabs;
        scale = wizard ? withBoth : withTabs;
        int centred = Math.round((width - PAPER_WIDTH * scale) / 2);
        originX = wizard ? centred : Math.max(centred, Math.round(4 + (tabs ? SIDE : 0) * scale));
        originY = Math.round((height - PAPER_HEIGHT * scale) / 2);
    }
    public void refresh() {
        if (client == null) return;
        var affinity = ClientPlayerData.getAffinity();
        String current = affinity + ":" + ClientPlayerData.owned() + ":" + ClientPlayerData.flux() + ":"
                + ClientPlayerData.loadout() + ":" + ClientPlayerData.canEdit() + ":" + page + ":" + selected + ":" + binding + ":" + libraryPage + ":" + categoryFilter + ":" + selectedSlot + ":" + ClientPlayerData.xp() + ":" + ClientPlayerData.credits();
        if (page == Page.MAP) current += ":" + mapZoom + ":" + atlas.getBoolean("nether", false) + ":" + atlas.getBoolean("otherRealm", false) + ":" + atlas.getString("lead", "") + ":" + notes + ":" + selectedNote;
        if (current.equals(stamp)) return;
        var chosen = WandSpells.find(selected);
        if (page != Page.MAP && (chosen == null || !library().contains(chosen))) selected=library().isEmpty()?"":library().getFirst().id();
        stamp = current;
        layout(affinity);
        clearChildren();
        int accent = ink(affinity);
        if (affinity == WizardAffinity.NONE) {
            // A new wizard's next step takes the Done button's place on the introduction.
            if (page == Page.GUIDE) primary("Choose your element", 206, 234, 136, 20, () -> open(Page.ELEMENTS));
            else { button("Done", 284, 244, 58, 16, this::close); elementChoices(affinity); }
            return;
        }
        button("Done", 284, 244, 58, 16, this::close);
        for (var entry : bookmarks.entrySet()) {
            var tab = entry.getKey();
            var b = addSelectableChild(entry.getValue()).chosen(page == tab);
            if (tab == Page.STORE) {
                // Shown from the other pages; the open Store lists what can be learned.
                boolean canLearn = page != Page.STORE && spellWithinReach();
                b.gem(canLearn);
                b.setTooltip(canLearn ? Tooltip.of(Text.literal("You can learn a new spell.")) : null);
            }
        }
        if (page != Page.ELEMENTS) {
            var change = button("Switch", 142, 15, 38, 13, () -> open(Page.ELEMENTS));
            change.active = ClientPlayerData.canEdit();
            change.setTooltip(change.active ? Tooltip.of(Text.literal("Change element. Each element keeps its own progress.")) : locked());
        }
        if (page == Page.MAP) {
            var out = button("-", 22, 229, 18, 15, () -> zoomMap(1));
            out.active = mapZoom < AtlasWindow.MAX_ZOOM;
            out.setTooltip(Tooltip.of(Text.literal("Zoom out. Scrolling over the map zooms too.")));
            var in = button("+", 42, 229, 18, 15, () -> zoomMap(-1));
            in.active = mapZoom > 0;
            in.setTooltip(Tooltip.of(Text.literal("Zoom in. Scrolling over the map zooms too.")));
            button("Here", 62, 229, 34, 15, this::recenterMap)
                    .setTooltip(Tooltip.of(Text.literal("Drag the map to look around. Here returns to you.")));
            if (atlas.getBoolean("otherRealm", false)) {
                button(atlas.getBoolean("nether", false) ? "Overworld" : "Nether", 100, 229, 62, 15, this::switchMapRealm);
            }
            if (notes.size() > 1) {
                int index = notes.indexOf(currentNote());
                var prev = button("<", 308, 145, 14, 12, () -> turnNote(-1));
                prev.active = index > 0;
                prev.setTooltip(Tooltip.of(Text.literal("Previous field note")));
                var next = button(">", 324, 145, 14, 12, () -> turnNote(1));
                next.active = index + 1 < notes.size();
                next.setTooltip(Tooltip.of(Text.literal("Next field note")));
            }
            var directions = primary("Show directions", 201, 90, 136, 18, () -> { action("bearing", 0, ""); close(); });
            directions.active = atlas.contains("lead");
            directions.setTooltip(Tooltip.of(Text.literal("Follow the sparks from your wand. They play only when you ask.")));
            return;
        }
        if (page == Page.GUIDE) return;
        if (page == Page.ELEMENTS) { elementChoices(affinity); return; }
        if (page == Page.CONTROLS) {
            for (int i=0;i<6;i++) {
                int input=CONTROL_ORDER[i]; int x=i<3?22:194,y=77+(i%3)*35;
                var key = button(binding==input?"Press a key...":WandControls.label(input).getString(),x,y,146,18,
                        ()->{binding=input;refresh();});
                if (input == 3) key.setTooltip(Tooltip.of(Text.literal("Flashover sets off its embers with this key.")));
            }
            button("Reset controls", 22, 199, 146, 18, () -> feedback(WandControls.reset()));
            button("Minecraft controls...", 194, 177, 146, 18, () -> client.setScreen(new ControlsOptionsScreen(this, client.options)));
            button("Move HUD", 194, 199, 146, 18, () -> client.setScreen(new WandHudEditScreen(this)));
            return;
        }
        if (page == Page.STORE) button("Category: " + (categoryFilter < 0 ? "All" : WandSpells.Category.forSlot(categoryFilter).label()), 18, 58, 156, 13,
                () -> { categoryFilter = categoryFilter == 2 ? -1 : categoryFilter+1; libraryPage = 0;
                    selected = library().isEmpty() ? "" : library().getFirst().id(); refresh(); });
        if (page == Page.LOADOUT) for (int slot = 0; slot < 5; slot++) {
            int captured = slot;
            var spell = WandSpells.find(ClientPlayerData.loadout().get(slot));
            boolean filled = ClientPlayerData.owns(spell);
            var b = addDrawableChild(new PaperButton(PaperButton.Look.SLOT, accent, Text.literal(filled ? spell.name() : ""),
                    slotX(slot), SLOT_TOP, SLOT_SIZE, SLOT_SIZE, () -> {
                        selectedSlot=captured;libraryPage=0;selected=ClientPlayerData.loadout().get(captured);stamp="";refresh();
                    })).chosen(selectedSlot == slot);
            b.setTooltip(Tooltip.of(Text.literal(WandSpells.slotLabel(slot)+(spell==null?"":": "+spell.name()+" ("+spell.category().label()+")"))));
        }
        var spells = library();
        int rows = rows();
        boolean store = page == Page.STORE, editable = ClientPlayerData.canEdit();
        libraryPage = Math.clamp(libraryPage, 0, Math.max(0, (spells.size()-1)/rows));
        for (int i = libraryPage*rows; i < Math.min(spells.size(), libraryPage*rows+rows); i++) {
            var spell = spells.get(i);
            var b = addDrawableChild(new PaperButton(PaperButton.Look.ROW, accent, Text.literal(spell.name()),
                    18, rowY(i), 156, store ? 26 : 21, () -> { selected = spell.id(); refresh(); })).chosen(spell.id().equals(selected));
            int slot = ClientPlayerData.loadout().indexOf(spell.id());
            b.setTooltip(Tooltip.of(Text.literal(spell.category().label() + " spell"
                    + (slot >= 0 ? " · in " + WandSpells.slotLabel(slot).toLowerCase(Locale.ROOT) + " (" + WandControls.slotKey(slot) + ")" : ""))));
        }
        if (spells.size() > rows) {
            button("<", store ? 18 : 142, store ? 216 : 145, store ? 20 : 15, 12, () -> { libraryPage--; refresh(); }).active = libraryPage > 0;
            button(">", store ? 154 : 159, store ? 216 : 145, store ? 20 : 15, 12, () -> { libraryPage++; refresh(); }).active = (libraryPage+1)*rows < spells.size();
        }
        var spell = WandSpells.find(selected);
        if(spell==null)return;
        boolean owned = ClientPlayerData.owns(spell);
        int held = ClientPlayerData.loadout().indexOf(spell.id());
        if (store) {
            // An owned spell already in a slot needs no button: the card says where it is.
            if (!owned) {
                boolean free = ClientPlayerData.free(spell);
                var b = primary(free ? "Learn Free" : "Buy Spell", 198, 193, 138, 20, () -> action("unlock", 0, spell.id()));
                b.active = editable && (free || ClientPlayerData.flux() >= spell.price());
                if (!editable) b.setTooltip(locked());
                else if (free) b.setTooltip(Tooltip.of(Text.literal("Uses one free spell choice. Every spell marked Free costs the same one.")));
                else if (freeChoices() > 0) b.setTooltip(Tooltip.of(Text.literal(
                        "Your free spell choice does not cover " + spell.category().label() + " spells.")));
            } else if (held < 0) {
                var b = primary("Equip now", 198, 193, 138, 20, () -> action("equip", destination(spell), spell.id()));
                b.active = editable;
                b.setTooltip(editable ? Tooltip.of(Text.literal("Equip in " + WandSpells.slotLabel(destination(spell)))) : locked());
            }
        } else {
            int slot = selectedSlot;
            boolean equipped = held == slot;
            // A spell already in another slot moves: say so, because the slot it leaves changes too.
            var b = button((equipped ? "Clear " : held >= 0 ? "Move to " : "Equip ") + WandSpells.slotLabel(slot), 198, 196, 138, 20,
                    () -> action("equip", slot, equipped ? "" : spell.id()));
            b.active = editable;
            if (!editable) b.setTooltip(locked());
        }
    }
    private void elementChoices(WizardAffinity affinity) {
        int y = 62;
        for (var choice : WizardAffinity.values()) if (choice != WizardAffinity.NONE) {
            var captured = choice;
            var b = addDrawableChild(new PaperButton(PaperButton.Look.ROW, ink(choice), Text.literal(title(choice)), 20, y, 156, 22,
                    () -> { action("choose", 0, captured.name()); page = Page.LOADOUT; stamp = ""; refresh(); })).chosen(choice == affinity);
            b.active = choice != affinity && ClientPlayerData.canEdit();
            y += 26;
        }
    }
    /** Whether the Store holds a spell the player could learn now, with Flux or a spell book's free choice. */
    private static boolean spellWithinReach() {
        return WandSpells.forAffinity(ClientPlayerData.getAffinity()).stream().anyMatch(s -> !ClientPlayerData.owns(s)
                && (ClientPlayerData.free(s) || ClientPlayerData.flux() >= s.price()));
    }

    private PaperButton button(String text, int x, int y, int w, int h, Runnable action) {
        return addDrawableChild(new PaperButton(PaperButton.Look.PLAIN, 0, Text.literal(text), x, y, w, h, action));
    }
    private PaperButton primary(String text, int x, int y, int w, int h, Runnable action) {
        return addDrawableChild(new PaperButton(PaperButton.Look.PRIMARY, ink(ClientPlayerData.getAffinity()), Text.literal(text), x, y, w, h, action));
    }
    private void action(String action, int slot, String value) {
        if (client.player == null) return;
        ClientPlayNetworking.send(new ModNetworking.HubActionPayload(action, ClientPlayerData.getAffinity().name(), slot, value));
    }
    @Override public void tick() {
        if (client.player == null) return;
        if (!client.player.isAlive() || client.player.isSpectator()) { close(); return; }
        ticks++;
        if (page == Page.MAP) {
            if (ticks - lastMapRequest >= (mapDirty ? 4 : 20)) requestMap();
        } else if (ticks % 20 == 0) action("refresh", 0, "");
    }
    @Override public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        // Screen.renderWithTooltip already draws/blurred the background in 1.21.10.
        var matrices = context.getMatrices();
        matrices.pushMatrix();
        matrices.translate(originX, originY);
        matrices.scale(scale, scale);
        var affinity = ClientPlayerData.getAffinity();
        int accent = ink(affinity), mx = localX(mouseX), my = localY(mouseY);
        boolean choosing = page == Page.ELEMENTS || affinity == WizardAffinity.NONE && page != Page.GUIDE;
        boolean spells = !choosing && (page == Page.LOADOUT || page == Page.STORE);
        // The ragged, partly transparent edge of the parchment covers the ends of the ribbons.
        if (affinity != WizardAffinity.NONE) {
            for (var bookmark : bookmarks.values()) bookmark.render(context, mx, my, delta);
        }
        texture(context, "parchment" + (affinity == WizardAffinity.NONE ? "" : "_" + affinity.name().toLowerCase(Locale.ROOT)), 0, 0, 360, 266, 512);
        header(context, affinity, accent);
        if (choosing) {
            wrapped(context, "Every element has its own Flux, spells and level. Nothing is lost when you switch.", 194, 62, 146, INK);
            wrapped(context, "A new element starts with the spell named beside it.", 194, 112, 146, MUTED);
            // The element under the pointer, or else the wizard's own: what its first spell does.
            var shown = affinity;
            for (var choice : WizardAffinity.values()) if (choice != WizardAffinity.NONE) {
                int top = 62 + (choice.ordinal() - 1) * 26;
                if (mx >= 20 && mx < 176 && my >= top && my < top + 22) shown = choice;
            }
            if (shown != WizardAffinity.NONE) elementPreview(context, shown);
        } else if (page == Page.MAP) {
            fieldMap.draw(context, textRenderer, atlas, mapWindow(), currentNote(), mx, my, accent);
            if (notes.size() > 1) {
                String count = (notes.indexOf(currentNote()) + 1) + " / " + notes.size();
                context.drawText(textRenderer, count, 303 - textRenderer.getWidth(count), 147, MUTED, false);
            }
        } else if (page == Page.GUIDE) {
            guidePage(context);
        } else if (page == Page.CONTROLS) {
            for (int i = 0; i < 6; i++) {
                int input = CONTROL_ORDER[i];
                String label = "Spell alternate";
                if (input != 3) {
                    // Each key is named with the spell it casts today.
                    int slot = WandControls.slotForInput(input);
                    var held = WandSpells.find(ClientPlayerData.loadout().get(slot));
                    label = WandSpells.slotLabel(slot) + " · " + (ClientPlayerData.owns(held) ? held.name() : "empty");
                }
                context.drawText(textRenderer, textRenderer.trimToWidth(label, 146), i < 3 ? 22 : 194, 66 + (i % 3) * 35, MUTED, false);
            }
            wrapped(context,binding>=0?"Press a key or mouse button. Esc cancels.":"Hold a Basic spell's key to repeat it.",22,173,146,MUTED);
        } else {
            spellPage(context, affinity);
        }
        super.render(context, mx, my, delta);
        if (choosing) {
            int y = 62;
            for (var choice : WizardAffinity.values()) if (choice != WizardAffinity.NONE) {
                medallion(context, choice, 23, y + 3);
                String starter = WandSpells.forAffinity(choice).stream().filter(s -> s.price() == 0).map(WandSpells.Spell::name).findFirst().orElse("");
                context.drawText(textRenderer, starter, 172 - textRenderer.getWidth(starter), y + 7, MUTED, false);
                y += 26;
            }
        }
        if (spells) spellIcons(context, affinity);
        if (page != Page.GUIDE && page != Page.MAP) {
            if (!message.isBlank()) {
                context.fill(20,248,278,261,0xD0E9D49D);
                context.drawText(textRenderer, textRenderer.trimToWidth(message,254),22,250,INK,false);
            } else if (affinity != WizardAffinity.NONE && !ClientPlayerData.canEdit() && !spells) {
                context.drawText(textRenderer, "Locked during combat", 22, 250, SHORT, false);
            }
        }
        if (affinity != WizardAffinity.NONE && freeChoices() > 0 && mx >= freeLeft && mx < freeRight && my >= 33 && my < 45) {
            var credits = ClientPlayerData.credits();
            String[] covers = {"any Basic spell", "any Basic or Technique spell", "any spell"};
            var lines = new java.util.ArrayList<Text>();
            lines.add(Text.literal("Free spell choices, from spell books."));
            for (int tier = 0; tier < Math.min(3, credits.size()); tier++)
                if (credits.get(tier) > 0) lines.add(Text.literal(credits.get(tier) + " for " + covers[tier]));
            lines.add(Text.literal("Spend them in the Store on a spell marked Free."));
            context.drawTooltip(textRenderer, lines, mouseX, mouseY);
        }
        if (affinity != WizardAffinity.NONE && mx >= 182 && mx < 342 && my >= 12 && my < 48) {
            context.drawTooltip(textRenderer, List.of(
                    Text.literal(title(affinity) + " spell damage and healing earn XP."),
                    Text.literal("Each level adds 10% spell damage."),
                    Text.literal("Every element has its own level.")), mouseX, mouseY);
        }
        if (wizard && client.player != null) wizardPlate(context, affinity);
        matrices.popMatrix();
        // The model takes screen positions: it is drawn outside the paper's scaled space, as the inventory draws it.
        if (wizard && client.player != null) InventoryScreen.drawEntity(context,
                originX + Math.round((WIZARD_MIDDLE_X - WIZARD_HALF_WIDTH) * scale),
                originY + Math.round((WIZARD_MIDDLE_Y - WIZARD_HALF_HEIGHT) * scale),
                originX + Math.round((WIZARD_MIDDLE_X + WIZARD_HALF_WIDTH) * scale),
                originY + Math.round((WIZARD_MIDDLE_Y + WIZARD_HALF_HEIGHT) * scale),
                Math.round(WIZARD_SIZE * scale), .0625f, mouseX, mouseY, client.player);
        // The game draws tooltips after the screen and outside the paper's frame, so they take screen coordinates.
        for (var child : children())
            if (child instanceof PaperButton button && button.isHovered() && button.hint() != null) {
                context.drawTooltip(textRenderer, button.hint().getLines(client), HoveredTooltipPositioner.INSTANCE, mouseX, mouseY, false);
                break;
            }
    }
    /** Where the header drew the free spell choices, for their tooltip. */
    private int freeLeft, freeRight;
    /** The top band: who you are, what you hold, and what your level does. */
    private void header(DrawContext g, WizardAffinity affinity, int accent) {
        if (affinity == WizardAffinity.NONE) {
            boolean guide = page == Page.GUIDE;
            g.drawText(textRenderer, guide ? "Welcome, wizard" : "Choose your element", 20, 22, INK, false);
            g.drawText(textRenderer, guide ? "Four things to know. Open this again with " + WandControls.hubLabel() + "."
                    : "Your first wand comes with it.", 20, 34, MUTED, false);
            return;
        }
        texture(g, "corner_" + affinity.name().toLowerCase(Locale.ROOT), 0, 0, 64, 64, 64);
        medallion(g, affinity, 43, 14);
        g.drawText(textRenderer, title(affinity) + " wizard", 63, 18, accent, false);
        String flux = String.format(Locale.ROOT, "%,d", ClientPlayerData.flux()) + " Flux";
        int fluxWidth = textRenderer.getWidth(flux) + 15;
        pill(g, 43, 33, fluxWidth);
        for (int i = 0; i < 5; i++) { int half = 2 - Math.abs(2 - i); g.fill(49 - half, 36 + i, 50 + half, 37 + i, AFFORDABLE); }
        g.drawText(textRenderer, flux, 55, 35, INK, false);
        int credits = freeChoices();
        if (credits > 0) {
            String free = credits + " free";
            freeLeft = 46 + fluxWidth;
            freeRight = freeLeft + textRenderer.getWidth(free) + 8;
            pill(g, freeLeft, 33, freeRight - freeLeft);
            g.drawText(textRenderer, free, 50 + fluxWidth, 35, FREE, false);
        }
        double xp = ClientPlayerData.xp();
        int level = ElementLevels.level(xp);
        boolean top = level == 6;
        g.fill(182, 12, 342, 48, accent);
        g.fill(183, 13, 341, 47, 0xFFEFE0BC);
        g.drawText(textRenderer, "Level " + level + " of 6", 187, 16, accent, false);
        String progress = top ? "Maximum level" : (int)ElementLevels.within(xp) + " / " + (int)ElementLevels.required(xp) + " XP";
        g.drawText(textRenderer, progress, 338 - textRenderer.getWidth(progress), 16, MUTED, false);
        g.fill(187, 27, 338, 33, BORDER);
        g.fill(188, 28, 337, 32, 0xFFDFCA9E);
        g.fill(188, 28, 188 + (top ? 149 : (int)(149 * ElementLevels.within(xp) / ElementLevels.required(xp))), 32, accent);
        g.drawText(textRenderer, "Spell damage +" + (level - 1) * 10 + "%", 187, 37, INK, false);
        if (!top) {
            String next = "next +" + level * 10 + "%";
            g.drawText(textRenderer, next, 338 - textRenderer.getWidth(next), 37, MUTED, false);
        }
    }
    /** The Loadout and Store pages' text, under their buttons. */
    private void spellPage(DrawContext g, WizardAffinity affinity) {
        if (page == Page.LOADOUT) {
            for (int slot = 0; slot < 5; slot++) {
                String number = String.valueOf(slot + 1);
                g.drawText(textRenderer, number, slotX(slot) + (SLOT_SIZE - textRenderer.getWidth(number)) / 2, SLOT_TOP - 11,
                        slot == selectedSlot ? ink(affinity) : MUTED, false);
            }
            var held = WandSpells.find(ClientPlayerData.loadout().get(selectedSlot));
            wrapped(g, ClientPlayerData.owns(held)
                    ? "Hold your wand. Press " + WandControls.slotKey(selectedSlot) + " to cast " + held.name() + "."
                    : WandSpells.slotLabel(selectedSlot) + " is empty. Pick a spell below.", 20, 121, 158, INK);
            g.drawText(textRenderer, "Owned spells", 20, 147, MUTED, false);
        } else {
            int count = library().size();
            if (count > STORE_ROWS) {
                String pages = (libraryPage + 1) + " / " + ((count - 1) / STORE_ROWS + 1);
                g.drawText(textRenderer, pages, 96 - textRenderer.getWidth(pages) / 2, 218, MUTED, false);
            }
            if (message.isBlank()) {
                // One line under the list: what a waiting free choice covers, or else where Flux comes from.
                var credits = ClientPlayerData.credits();
                int free = freeChoices(), tier = credits.size() > 2 && credits.get(2) > 0 ? 2 : credits.size() > 1 && credits.get(1) > 0 ? 1 : 0;
                String[] covers = {"Basic only", "Basic or Technique", "any spell"};
                g.drawText(textRenderer, free > 0 ? free + (free == 1 ? " free spell: " : " free spells: ") + covers[tier]
                        : title(affinity) + " spells earn " + title(affinity) + " Flux.", 20, 233, free > 0 ? FREE : MUTED, false);
            }
        }
        card(g, 192, 56, 342, 238, BORDER);
        var spell = WandSpells.find(selected);
        if (spell == null) {
            wrapped(g,"No spells to place in "+WandSpells.slotLabel(selectedSlot)+".",198,64,138,INK);
            wrapped(g,"Learn spells in the Store, then put them in any slot.",198,96,138,MUTED);
            return;
        }
        plate(g, 198, 62, 224, 88);
        icon(g, spell, 199, 63, 24);
        g.drawText(textRenderer,textRenderer.trimToWidth(spell.name(),108),229,71,INK,false);
        g.fill(198, 92, 336, 105, categoryColor(spell.category()));
        g.drawText(textRenderer, spell.ultimate() ? "Ultimate / 100 charge" : spell.category().label() + " spell", 202, 95, 0xFFFFFFFF, true);
        // The numbers follow the description, so a short one leaves no hole and a long one is not cut off.
        int lines = Math.min(5, textRenderer.wrapLines(Text.literal(spell.description()), 138).size());
        wrappedLimited(g, spell.description(), 198, 109, 138, INK, 5);
        int stats = 109 + lines * 11 + (lines < 5 ? 4 : 0);
        g.drawText(textRenderer, textRenderer.trimToWidth(spell.timing(),138), 198, stats, MUTED, false);
        g.drawText(textRenderer, textRenderer.trimToWidth(spell.reach(),138), 198, stats + 10, MUTED, false);
        boolean owned = ClientPlayerData.owns(spell), editable = ClientPlayerData.canEdit();
        int held = ClientPlayerData.loadout().indexOf(spell.id());
        String where = held < 0 ? "" : WandSpells.slotLabel(held).toLowerCase(Locale.ROOT) + " · " + WandControls.slotKey(held);
        if (page == Page.STORE) {
            boolean free = ClientPlayerData.free(spell), enough = ClientPlayerData.flux() >= spell.price();
            String cost = owned ? (spell.price() == 0 ? "Free starter spell" : "Permanently owned") : free ? "Free spell choice" : "Price: " + spell.price() + " Flux";
            g.drawText(textRenderer, cost, 198, 184, owned ? OWNED : free ? FREE : enough ? AFFORDABLE : INK, false);
            if (owned && held >= 0) g.drawText(textRenderer, "Equipped in " + where, 198, 199, MUTED, false);
            if (!editable) g.drawText(textRenderer, "Locked during combat", 198, 221, SHORT, false);
            else if (!owned && !free && !enough)
                g.drawText(textRenderer, "Need " + (spell.price()-ClientPlayerData.flux()) + " more Flux", 198, 221, SHORT, false);
        } else {
            var replaced = WandSpells.find(ClientPlayerData.loadout().get(selectedSlot));
            boolean filled = ClientPlayerData.owns(replaced);
            String label = held == selectedSlot ? "In " + where
                    : held >= 0 ? (filled ? "Swaps places with " + replaced.name() : "Leaves " + WandSpells.slotLabel(held).toLowerCase(Locale.ROOT) + " empty")
                    : owned ? (filled ? "Replaces " + replaced.name() : WandSpells.slotLabel(selectedSlot) + " is empty") : "";
            g.drawText(textRenderer, textRenderer.trimToWidth(label,138), 198, 184, MUTED, false);
            if (!editable) g.drawText(textRenderer, "Locked during combat", 198, 221, SHORT, false);
        }
    }
    /** On the element chooser: an element's name and what its first spell does. */
    private void elementPreview(DrawContext g, WizardAffinity choice) {
        card(g, 192, 150, 342, 238, ink(choice));
        medallion(g, choice, 198, 156);
        g.drawText(textRenderer, title(choice), 219, 160, ink(choice), false);
        // What the wizard already has there, so switching is seen to lose nothing.
        int level = ClientPlayerData.level(choice);
        if (level > 0 && ClientPlayerData.getAffinity() != WizardAffinity.NONE) {
            String reached = "Level " + level;
            g.drawText(textRenderer, reached, 336 - textRenderer.getWidth(reached), 160, MUTED, false);
        }
        var spell = starter(choice);
        if (spell == null) return;
        g.drawText(textRenderer, textRenderer.trimToWidth("Starts with " + spell.name(), 138), 198, 177, MUTED, false);
        wrappedLimited(g, spell.description(), 198, 190, 138, INK, 4);
    }
    /** Spell icons, category marks and prices, over the slot and row buttons. */
    private void spellIcons(DrawContext g, WizardAffinity affinity) {
        if (page == Page.LOADOUT) for (int slot = 0; slot < 5; slot++) {
            int x = slotX(slot);
            var spell = WandSpells.find(ClientPlayerData.loadout().get(slot));
            boolean filled = ClientPlayerData.owns(spell);
            if (filled) {
                icon(g, spell, x + 3, SLOT_TOP + 2, SLOT_SIZE - 6);
                g.fill(x + 1, SLOT_TOP + SLOT_SIZE - 4, x + SLOT_SIZE - 1, SLOT_TOP + SLOT_SIZE - 1, categoryColor(spell.category()));
            }
            String key = WandControls.slotKey(slot);
            g.drawText(textRenderer, key, x + (SLOT_SIZE - textRenderer.getWidth(key)) / 2, SLOT_TOP + SLOT_SIZE + 4,
                    slot == selectedSlot ? ink(affinity) : filled ? INK : MUTED, false);
        }
        var list = library();
        int rows = rows();
        boolean store = page == Page.STORE;
        for (int i = libraryPage*rows; i < Math.min(list.size(), libraryPage*rows+rows); i++) {
            var spell = list.get(i);
            int y = rowY(i), top = y + (store ? 5 : 2);
            // The same plate the slots give an icon: pale icons such as Wind's vanish on the row's paper.
            plate(g, 21, top, 37, top + 16);
            icon(g, spell, 21, top, 16);
            g.fill(141, top + 2, 154, top + 15, categoryColor(spell.category()));
            String initial = spell.category().label().substring(0, 1);
            g.drawText(textRenderer, initial, 148 - textRenderer.getWidth(initial) / 2, top + 5, 0xFFFFFFFF, true);
            int held = ClientPlayerData.loadout().indexOf(spell.id());
            if (held >= 0) g.drawText(textRenderer, String.valueOf(held + 1), 161, top + 5, MUTED, false);
            if (store) {
                boolean owned = ClientPlayerData.owns(spell), free = ClientPlayerData.free(spell);
                g.drawText(textRenderer, owned ? "Owned" : free ? "Free" : spell.price() + " Flux", 42, y + 15,
                        owned ? OWNED : free ? FREE : ClientPlayerData.flux() >= spell.price() ? AFFORDABLE : SHORT, false);
            }
        }
    }
    /** Four short cards: the whole introduction. The first names the player's own keys. */
    private void guidePage(DrawContext g) {
        String[] titles = {"Cast", "Grow", "Learn", "Explore"};
        String[] texts = {
                "Hold your wand and press " + WandControls.label(0).getString() + " to cast your first spell. Later spells use "
                        + WandControls.label(1).getString() + ", " + WandControls.label(2).getString() + " and more: see Controls.",
                "Spell damage and healing earn XP for your element. Each level adds 10% spell damage, up to level 6.",
                "Spell damage also earns Flux. Spend it in the Store on new spells. Each element keeps its own.",
                "The Map fills in as you travel. When you want somewhere to go, ask your wand there."};
        for (int i = 0; i < 4; i++) {
            int x = i % 2 == 0 ? 18 : 184, y = i < 2 ? 58 : 144;
            card(g, x, y, x + 158, y + 82, BORDER);
            plate(g, x + 5, y + 5, x + 19, y + 19);
            String number = String.valueOf(i + 1);
            g.drawText(textRenderer, number, x + 12 - textRenderer.getWidth(number) / 2, y + 8, 0xFFFFF3DC, true);
            g.drawText(textRenderer, titles[i], x + 24, y + 8, INK, false);
            wrapped(g, texts[i], x + 6, y + 24, 146, INK);
        }
    }
    /** The player's element and level as other players read them over a head: two name lines above the model. */
    private void wizardPlate(DrawContext g, WizardAffinity affinity) {
        Text element = Text.empty().append(ElementStyle.emblemText(affinity)).append(" ").append(ElementStyle.colouredName(affinity));
        nameLine(g, element, WIZARD_TOP - 15);
        nameLine(g, Text.literal("Level " + ElementLevels.level(ClientPlayerData.xp())), WIZARD_TOP - 4);
    }
    /** One line drawn as the game draws a name over a head: white on a faint dark strip no wider than the words. */
    private void nameLine(DrawContext g, Text text, int y) {
        int width = textRenderer.getWidth(text), x = PAPER_WIDTH + SIDE / 2 - width / 2;
        g.fill(x - 2, y - 1, x + width + 1, y + 9, 0x40000000);
        g.drawText(textRenderer, text, x, y, 0xFFFFFFFF, true);
    }
    /**
     * The ground every hub icon sits on: sepia ink pressed into the parchment rather than a dark square on it.
     * It is dark enough that Wind's white icons still read; the loadout's filled slots use it too.
     */
    static void plate(DrawContext g, int x, int y, int r, int b) {
        g.fill(x, y, r, b, PLATE_EDGE);
        g.fill(x + 1, y + 1, r - 1, b - 1, PLATE);
        g.fill(x + 1, y + 1, r - 1, y + 2, PLATE_SHADE);
        g.fill(x + 1, y + 2, x + 2, b - 1, PLATE_SHADE);
        g.fill(x + 2, b - 2, r - 1, b - 1, PLATE_LIGHT);
        g.fill(r - 2, y + 2, r - 1, b - 2, PLATE_LIGHT);
    }
    private void medallion(DrawContext g, WizardAffinity affinity, int x, int y) {
        plate(g, x, y, x + 16, y + 16);
        Text emblem = ElementStyle.emblemText(affinity);
        g.drawText(textRenderer, emblem, x + 8 - textRenderer.getWidth(emblem) / 2, y + 4, 0xFFFFFFFF, false);
    }
    private static void card(DrawContext g, int x, int y, int r, int b, int edge) {
        g.fill(x, y, r, b, edge);
        g.fill(x + 1, y + 1, r - 1, b - 1, 0xFFF1E3C0);
    }
    private static void pill(DrawContext g, int x, int y, int width) {
        g.fill(x, y, x + width, y + 12, BORDER);
        g.fill(x + 1, y + 1, x + width - 1, y + 11, 0xFFEFE0BC);
    }
    /** An element's ink: its colour made dark enough to read on parchment. */
    static int ink(WizardAffinity affinity) {
        return switch (affinity) {
            case FIRE -> 0xFFA83B17;
            case WIND -> 0xFF2E6573;
            case STONE -> 0xFF4A5C56;
            case NATURE -> 0xFF2B6E2A;
            case SPACE -> 0xFF5E3FA3;
            case NONE -> 0xFF7A4E12;
        };
    }
    private static final int SLOT_TOP = 70, SLOT_SIZE = 28;
    private static int slotX(int slot) { return 20 + slot * 32; }
    private int rows() { return page == Page.STORE ? STORE_ROWS : LOADOUT_ROWS; }
    private int rowY(int index) { return page == Page.STORE ? 74 + index % STORE_ROWS * 28 : 158 + index % LOADOUT_ROWS * 22; }
    private static Tooltip locked() { return Tooltip.of(Text.literal("Locked during combat")); }
    private static int freeChoices() { return ClientPlayerData.credits().stream().mapToInt(Integer::intValue).sum(); }
    private static WandSpells.Spell starter(WizardAffinity affinity) {
        return WandSpells.forAffinity(affinity).stream().filter(spell -> spell.price() == 0).findFirst().orElse(null);
    }
    private int destination(WandSpells.Spell spell){
        for(int i=0;i<5;i++)if(WandSpells.fits(spell,i)&&WandSpells.slotOpen(ClientPlayerData.owned(),i)&&ClientPlayerData.loadout().get(i).isEmpty())return i;
        return WandSpells.fits(spell,selectedSlot)&&WandSpells.slotOpen(ClientPlayerData.owned(),selectedSlot)?selectedSlot:spell.category().slot();
    }
    private void wrappedLimited(DrawContext ctx,String text,int x,int y,int width,int color,int count){
        var lines=textRenderer.wrapLines(Text.literal(text),width);
        for(int i=0;i<Math.min(count,lines.size());i++)ctx.drawText(textRenderer,lines.get(i),x,y+i*11,color,false);
    }
    private static String title(WizardAffinity affinity) {
        String s = affinity.name().toLowerCase(Locale.ROOT); return Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }
    private static int categoryColor(WandSpells.Category category) {
        return switch (category) {
            case BASIC -> BASIC_COLOR;
            case TECHNIQUE -> TECHNIQUE_COLOR;
            case ULTIMATE -> ULTIMATE_COLOR;
        };
    }
    private void wrapped(DrawContext ctx, String text, int x, int y, int width, int color) {
        for (var line : textRenderer.wrapLines(Text.literal(text), width)) { ctx.drawText(textRenderer, line, x, y, color, false); y += 11; }
    }
    private static void texture(DrawContext ctx, String name, int x, int y, int w, int h, int size) {
        ctx.drawTexture(RenderPipelines.GUI_TEXTURED, Identifier.of("elementalwands", "textures/gui/hub/" + name + ".png"), x, y, 0, 0, w, h, size, size);
    }
    private static void icon(DrawContext ctx, WandSpells.Spell spell, int x, int y, int size) {
        com.anton.elementalwands.client.SpellIcons.draw(ctx,spell,x,y,size);
    }
    private int localX(double x) { return (int)Math.floor((x-originX)/scale); }
    private int localY(double y) { return (int)((y-originY)/scale); }
    @Override public boolean mouseClicked(Click click, boolean doubleClick) {
        if (binding >= 0) {
            int slot = binding; binding = -1;
            feedback(WandControls.bind(slot, InputUtil.Type.MOUSE.createFromCode(click.button()))); return true;
        }
        if (page == Page.MAP && click.button() == 0 && atlas.contains("ink") && pendingRealm.isEmpty()
                && TrailMap.inside(localX(click.x()), localY(click.y()))) {
            draggingMap = true;
            return true;
        }
        return super.mouseClicked(new Click(localX(click.x()), localY(click.y()), click.buttonInfo()), doubleClick);
    }
    @Override public boolean mouseDragged(Click click, double offsetX, double offsetY) {
        if (!draggingMap) return super.mouseDragged(click, offsetX, offsetY);
        double blocks = mapWindow().span() / (TrailMap.SIZE * (double)scale);
        followPlayer = false;
        mapX = Math.clamp(mapX - offsetX * blocks, -AtlasWindow.LIMIT, AtlasWindow.LIMIT);
        mapZ = Math.clamp(mapZ - offsetY * blocks, -AtlasWindow.LIMIT, AtlasWindow.LIMIT);
        mapDirty = true;
        return true;
    }

    @Override public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
        if (page == Page.MAP && vertical != 0 && TrailMap.inside(localX(x), localY(y))) {
            // A trackpad sends many small scroll events. One zoom step takes a full notch of travel.
            if (zoomScroll * vertical < 0) zoomScroll = 0;
            zoomScroll += vertical;
            int steps = (int)zoomScroll;
            if (steps != 0) {
                zoomScroll -= steps;
                zoomMap(-steps);
            }
            return true;
        }
        return super.mouseScrolled(x, y, horizontal, vertical);
    }
    @Override public boolean mouseReleased(Click click) {
        if (draggingMap && click.button() == 0) {
            draggingMap = false;
            return true;
        }
        return super.mouseReleased(new Click(localX(click.x()), localY(click.y()), click.buttonInfo()));
    }
    @Override public boolean keyPressed(KeyInput key) {
        if (binding >= 0) {
            int slot = binding; binding = -1;
            if (key.key() == GLFW.GLFW_KEY_ESCAPE) { refresh(); return true; }
            feedback(WandControls.bind(slot, InputUtil.fromKeyCode(key))); return true;
        }
        return super.keyPressed(key);
    }
    @Override public void removed() { fieldMap.close(); WandControls.clear(); net.minecraft.client.option.KeyBinding.unpressAll(); }
    @Override public boolean shouldPause() { return false; }
}
