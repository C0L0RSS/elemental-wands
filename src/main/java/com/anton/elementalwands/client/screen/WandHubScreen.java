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
import net.minecraft.util.math.ColorHelper;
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
    /** What a Store price means, always beside the word that says it. */
    private static final int OWNED = 0xFF2B6E2A, FREE = 0xFF8C5A00, AFFORDABLE = 0xFF1F6A73, SHORT = 0xFF962E22;
    private static final int BASIC_COLOR = 0xFF305F3D, TECHNIQUE_COLOR = 0xFF2B5678, ULTIMATE_COLOR = 0xFF753365;
    /** Controls page order: slots 1-5, then the spell alternate (input index 3). */
    private static final int[] CONTROL_ORDER = {0, 1, 2, 4, 5, 3};
    private String selected = "", stamp = "", message = "";
    private enum Page {
        LOADOUT("Loadout", 0), STORE("Store", 1), MAP("Map", 2), CONTROLS("Controls", 3),
        PARTY("Party", 5), GUIDE("Guide", 4), ELEMENTS("", -1);
        final String tab;
        final int ribbonRow;
        Page(String tab, int ribbonRow) { this.tab = tab; this.ribbonRow = ribbonRow; }
    }
    private final PaperText lettering = new PaperText();
    private final java.util.EnumMap<Page, PaperButton> bookmarks = new java.util.EnumMap<>(Page.class);
    private Page page = Page.LOADOUT;
    private PartyPage party;
    private boolean multiplayer;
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
        party = next == Page.PARTY ? new PartyPage(this, client, lettering) : null;
        if (next == Page.MAP) {
            TrailNote.mapOpened();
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
    /** Opened by the map key: the hub on its Map page, which asks for the chart as it opens. */
    public static WandHubScreen map() { var screen = new WandHubScreen(); screen.page = Page.MAP; return screen; }
    private int binding = -1, ticks;
    private float scale = 1;
    private int originX, originY;
    /** Whether the wizard's column fits beside the paper without shrinking it. */
    private boolean wizard;

    public WandHubScreen() {
        super(Text.literal("Wand Hub"));
        // Keep navigation in screen order, independent of the colours on the ribbon sheet.
        for (Page tab : Page.values()) {
            if (tab.tab.isEmpty()) continue;
            int y = tab == Page.GUIDE ? PAPER_HEIGHT - PaperButton.BOOKMARK_HEIGHT - 6 : TAB_TOP + tab.ordinal() * TAB_STEP;
            bookmarks.put(tab, PaperButton.bookmark(lettering, tab.ribbonRow, Text.literal(tab.tab), y, () -> open(tab)));
        }
    }
    @Override protected void init() {
        WandControls.clear();
        stamp = ""; refresh();
        // A hub opened on the Map asks for its chart at once rather than on the first periodic request.
        if (page == Page.MAP) {
            TrailNote.mapOpened();
            if (ticks == 0 && client.player != null) requestMap();
        }
    }
    /** Where the paper's top left corner is on screen, and the scale it is drawn at. */
    public int paperX() { return originX; }
    public int paperY() { return originY; }
    public float paperScale() { return scale; }

    public void feedback(String text) { message = text; stamp = ""; refresh(); }
    boolean onPartyPage() { return page == Page.PARTY; }
    void addSearch(net.minecraft.client.gui.widget.TextFieldWidget field) { addDrawableChild(field); }
    void refreshParty() { stamp = ""; refresh(); }
    void receiveParty(com.anton.elementalwands.network.PartyPackets.Sheet sheet) {
        if (!sheet.feedback().isEmpty()) message = sheet.feedback();
        party.receive(sheet);
    }
    void inboxChanged() {
        if (onPartyPage()) PartyInvites.read();
        refreshParty();
    }
    private List<WandSpells.Spell> library() {
        return WandSpells.forAffinity(ClientPlayerData.getAffinity()).stream()
                .filter(s -> page == Page.STORE || ClientPlayerData.owns(s))
                .filter(s -> page != Page.STORE || categoryFilter < 0 || s.category().slot() == categoryFilter).toList();
    }
    /** The paper is never shrunk to make room for the wizard: the wizard is left out instead. */
    private void layout(WizardAffinity affinity) {
        boolean tabs = affinity != WizardAffinity.NONE;
        float tall = Math.min(1f, (height - 8f) / PAPER_HEIGHT);
        scale = Math.min(tall, (width - 8f) / (PAPER_WIDTH + (tabs ? SIDE : 0)));
        int guiScale = client.getWindow().getScaleFactor();
        float paperPixel = scale * guiScale;
        // Prefer the nearest whole pixel. Eight rows of type must also fit between ten-unit baselines.
        int glyphPixels = Math.max(1, Math.min(Math.round(paperPixel), (int) (paperPixel * 10 / 8)));
        int labelWidth = bookmarks.values().stream().mapToInt(b -> textRenderer.getWidth(b.getMessage())).max().orElse(0);
        if (tabs) {
            float labelOnScreen = labelWidth * glyphPixels / (float) guiScale;
            // Leave room for the label, the fork and the open ribbon, including rounding its width up.
            int ends = PaperButton.LABEL_MARGIN + PaperButton.BOOKMARK_OPEN + 1;
            float withLabel = (width - 8f - labelOnScreen) / (PAPER_WIDTH + ends);
            if (withLabel > 0) scale = Math.min(scale, withLabel);
        }
        lettering.layout(textRenderer, guiScale, scale, glyphPixels);
        int rest = Math.max(PaperButton.BOOKMARK_REST,
                (int) Math.ceil(labelWidth * glyphPixels / (guiScale * scale)) + PaperButton.LABEL_MARGIN);
        for (var bookmark : bookmarks.values()) bookmark.restWidth(rest);
        int left = tabs ? rest + PaperButton.BOOKMARK_OPEN : 0;
        wizard = tabs && (PAPER_WIDTH + left + SIDE) * scale <= width - 8f;
        int centred = Math.round((width - PAPER_WIDTH * scale) / 2);
        originX = Math.max(centred, Math.round(4 + left * scale));
        originY = Math.round((height - PAPER_HEIGHT * scale) / 2);
    }
    public void refresh() {
        if (client == null) return;
        multiplayer = PartyInvites.multiplayer(client);
        var affinity = ClientPlayerData.getAffinity();
        if (onPartyPage() && (!multiplayer || affinity == WizardAffinity.NONE)) { open(Page.GUIDE); return; }
        String current = affinity + ":" + ClientPlayerData.owned() + ":" + ClientPlayerData.flux() + ":"
                + ClientPlayerData.loadout() + ":" + ClientPlayerData.canEdit() + ":" + page + ":" + selected + ":" + binding + ":" + libraryPage + ":" + categoryFilter + ":" + selectedSlot + ":" + ClientPlayerData.xp() + ":" + ClientPlayerData.credits();
        if (page == Page.MAP) current += ":" + mapZoom + ":" + atlas.getBoolean("nether", false) + ":" + atlas.getBoolean("otherRealm", false) + ":" + atlas.getString("lead", "") + ":" + notes + ":" + selectedNote;
        current += ":" + multiplayer;
        if (current.equals(stamp)) return;
        var chosen = WandSpells.find(selected);
        if (page != Page.MAP && (chosen == null || !library().contains(chosen))) selected=library().isEmpty()?"":library().getFirst().id();
        stamp = current;
        layout(affinity);
        if (onPartyPage() && !party.typing()) setFocused(null);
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
            if (tab == Page.PARTY && !multiplayer) continue;
            var b = addSelectableChild(entry.getValue()).chosen(page == tab);
            if (tab == Page.PARTY) {
                boolean waiting = !onPartyPage() && !PartyInvites.pending().isEmpty();
                b.gem(waiting);
                b.setTooltip(waiting ? Tooltip.of(Text.literal("You have a party invitation.")) : null);
            }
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
            change.setTooltip(change.active ? Tooltip.of(Text.literal("Change element")) : locked());
        }
        if (page == Page.MAP) {
            var out = button("-", 22, 229, 18, 15, () -> zoomMap(1));
            out.active = mapZoom < AtlasWindow.MAX_ZOOM;
            out.setTooltip(Tooltip.of(Text.literal("Zoom out (or scroll)")));
            var in = button("+", 42, 229, 18, 15, () -> zoomMap(-1));
            in.active = mapZoom > 0;
            in.setTooltip(Tooltip.of(Text.literal("Zoom in (or scroll)")));
            button("Here", 62, 229, 34, 15, this::recenterMap)
                    .setTooltip(Tooltip.of(Text.literal("Center the map on you")));
            if (atlas.getBoolean("otherRealm", false)) {
                button(atlas.getBoolean("nether", false) ? "Overworld" : "Nether", 100, 229, 62, 15, this::switchMapRealm);
            }
            if (notes.size() > 1) {
                int index = notes.indexOf(currentNote());
                var prev = button("<", 308, 140, 14, 12, () -> turnNote(-1));
                prev.active = index > 0;
                prev.setTooltip(Tooltip.of(Text.literal("Previous field note")));
                var next = button(">", 324, 140, 14, 12, () -> turnNote(1));
                next.active = index + 1 < notes.size();
                next.setTooltip(Tooltip.of(Text.literal("Next field note")));
            }
            primary("Show directions", 201, 97, 136, 18, () -> {
                action("bearing", 0, "");
                close();
            }).active = atlas.contains("lead");
            return;
        }
        if (onPartyPage()) { party.controls(); return; }
        if (page == Page.GUIDE) return;
        if (page == Page.ELEMENTS) { elementChoices(affinity); return; }
        if (page == Page.CONTROLS) {
            for (int i=0;i<6;i++) {
                int input=CONTROL_ORDER[i]; int x=i<3?22:194,y=77+(i%3)*35;
                var key = button(binding==input?"Press a key...":WandControls.label(input).getString(),x,y,146,18,
                        ()->{binding=input;refresh();});
                if (input == 3) key.setTooltip(Tooltip.of(Text.literal("Sets off Flashover's bombs")));
            }
            button("Reset controls", 22, 199, 146, 18, () -> feedback(WandControls.reset()));
            button("Minecraft controls...", 194, 177, 146, 18, () -> client.setScreen(new ControlsOptionsScreen(this, client.options)));
            button("Move HUD", 194, 199, 146, 18, () -> client.setScreen(new WandHudEditScreen(this)));
            return;
        }
        if (page == Page.STORE) {
            // Every filter at once: All, then each category's stamp as the spell rows show it. The chosen one's
            // name is written beside them, which also says what the stamps' letters stand for.
            for (int filter = -1; filter < 3; filter++) {
                int captured = filter;
                var category = filter < 0 ? null : WandSpells.Category.forSlot(filter);
                var chip = addDrawableChild(new PaperButton(lettering, PaperButton.Look.CHIP, accent,
                        Text.literal(category == null ? "All" : category.label()), filter < 0 ? 18 : 47 + filter * 19, 58,
                        filter < 0 ? 26 : 17, 13, () -> { categoryFilter = captured; libraryPage = 0;
                            selected = library().isEmpty() ? "" : library().getFirst().id(); refresh(); }))
                        .chosen(categoryFilter == filter);
                chip.setTooltip(Tooltip.of(Text.literal(category == null ? "Show every spell" : "Show only " + category.label() + " spells")));
            }
        }
        if (page == Page.LOADOUT) for (int slot = 0; slot < 5; slot++) {
            int captured = slot;
            var spell = WandSpells.find(ClientPlayerData.loadout().get(slot));
            boolean filled = ClientPlayerData.owns(spell);
            var b = addDrawableChild(new PaperButton(lettering, PaperButton.Look.SLOT, accent, Text.literal(filled ? spell.name() : ""),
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
            var b = addDrawableChild(new PaperButton(lettering, PaperButton.Look.ROW, accent, Text.literal(spell.name()),
                    18, rowY(i), 156, store ? 26 : 21, () -> { selected = spell.id(); refresh(); })).chosen(spell.id().equals(selected));
            // The row shows the key already; the tooltip names the category its stamp stands for.
            b.setTooltip(Tooltip.of(Text.literal(spell.category().label() + " spell")));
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
                else if (free) b.setTooltip(Tooltip.of(Text.literal("Uses one free spell choice")));
                else if (freeChoices() > 0) b.setTooltip(Tooltip.of(Text.literal(
                        "Your free choice doesn't cover " + spell.category().label() + " spells")));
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
            var b = addDrawableChild(new PaperButton(lettering, PaperButton.Look.ROW, ink(choice), Text.literal(title(choice)), 20, y, 156, 22,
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

    PaperButton button(String text, int x, int y, int w, int h, Runnable action) {
        return addDrawableChild(new PaperButton(lettering, PaperButton.Look.PLAIN, 0, Text.literal(text), x, y, w, h, action));
    }
    private PaperButton primary(String text, int x, int y, int w, int h, Runnable action) {
        return primary(text, x, y, w, h, ink(ClientPlayerData.getAffinity()), action);
    }
    PaperButton primary(String text, int x, int y, int w, int h, int accent, Runnable action) {
        return addDrawableChild(new PaperButton(lettering, PaperButton.Look.PRIMARY, accent, Text.literal(text), x, y, w, h, action));
    }
    private void action(String action, int slot, String value) {
        if (client.player == null) return;
        ClientPlayNetworking.send(new ModNetworking.HubActionPayload(action, ClientPlayerData.getAffinity().name(), slot, value));
    }
    @Override public void tick() {
        if (client.player == null) return;
        if (!client.player.isAlive() || client.player.isSpectator()) { close(); return; }
        ticks++;
        if (multiplayer != PartyInvites.multiplayer(client)) refresh();
        if (onPartyPage()) party.tick();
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
            for (var entry : bookmarks.entrySet())
                if (entry.getKey() != Page.PARTY || multiplayer) entry.getValue().render(context, mx, my, delta);
        }
        texture(context, "parchment" + (affinity == WizardAffinity.NONE ? "" : "_" + affinity.name().toLowerCase(Locale.ROOT)), 0, 0, 360, 266, 512);
        header(context, affinity, accent);
        if (choosing) {
            lettering.paragraph(context, "You can switch later. Each element keeps its own progress.", 194, 62, 146, 47, 11, INK);
            // The element under the pointer, or else the wizard's own: what it is good at.
            var shown = affinity;
            for (var choice : WizardAffinity.values()) if (choice != WizardAffinity.NONE) {
                int top = 62 + (choice.ordinal() - 1) * 26;
                if (mx >= 20 && mx < 176 && my >= top && my < top + 22) shown = choice;
            }
            elementPreview(context, shown);
        } else if (page == Page.MAP) {
            fieldMap.draw(context, lettering, atlas, mapWindow(), currentNote(), mx, my, accent);
            if (notes.size() > 1) {
                String count = (notes.indexOf(currentNote()) + 1) + " / " + notes.size();
                lettering.draw(context, count, 303 - lettering.width(count), 142, MUTED, false);
            }
        } else if (page == Page.GUIDE) {
            guidePage(context, affinity == WizardAffinity.NONE);
        } else if (onPartyPage()) {
            party.draw(context, accent);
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
                lettering.draw(context, lettering.trim(label, 146), i < 3 ? 22 : 194, 66 + (i % 3) * 35, MUTED, false);
            }
            lettering.paragraph(context, binding >= 0 ? "Press a key or mouse button. Esc cancels." : "Hold a Basic spell's key to repeat it.",
                    22, 171, 146, 27, 11, MUTED);
        } else {
            spellPage(context, affinity);
        }
        super.render(context, mx, my, delta);
        if (choosing) {
            int y = 62;
            for (var choice : WizardAffinity.values()) if (choice != WizardAffinity.NONE) {
                medallion(context, choice, 23, y + 3);
                String strength = strength(choice);
                lettering.draw(context, strength, 172 - lettering.width(strength), y + 7, ink(choice), false);
                y += 26;
            }
        }
        if (spells) spellIcons(context, affinity);
        if (page != Page.GUIDE && page != Page.MAP) {
            if (!message.isBlank()) {
                PaperInk.wash(context, 20, 248, 278, 261, 0x62FFF2D4);
                lettering.draw(context, lettering.trim(message,254),22,250,INK,false);
            } else if (affinity != WizardAffinity.NONE && !ClientPlayerData.canEdit() && !spells && !onPartyPage()) {
                lettering.draw(context, "Locked during combat", 22, 250, SHORT, false);
            }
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
        if (affinity != WizardAffinity.NONE && freeChoices() > 0 && mx >= freeLeft && mx < freeRight && my >= 33 && my < 45) {
            var credits = ClientPlayerData.credits();
            String[] covers = {"any Basic spell", "any Basic or Technique spell", "any spell"};
            var lines = new java.util.ArrayList<Text>();
            lines.add(Text.literal("Free spells from spell books"));
            for (int tier = 0; tier < Math.min(3, credits.size()); tier++)
                if (credits.get(tier) > 0) lines.add(Text.literal(credits.get(tier) + " for " + covers[tier]));
            context.drawTooltip(textRenderer, lines, mouseX, mouseY);
        }
        if (affinity != WizardAffinity.NONE && mx >= 182 && mx < 342 && my >= 12 && my < 48) {
            context.drawTooltip(textRenderer, List.of(Text.literal("Spell hits and heals give XP")), mouseX, mouseY);
        }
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
            lettering.draw(g, guide ? "Welcome, wizard" : "Choose your element", 20, 22, INK, false);
            lettering.draw(g, guide ? "Press " + WandControls.hubLabel() + " to open this again." : "Pick one to get your wand.", 20, 34, MUTED, false);
            return;
        }
        texture(g, "corner_" + affinity.name().toLowerCase(Locale.ROOT), 0, 0, 64, 64, 64);
        medallion(g, affinity, 43, 14);
        // Between the medallion and the Switch button, with a gap before the button. A name that would reach
        // it drops "wizard".
        String wizardTitle = title(affinity) + " wizard";
        if (lettering.width(wizardTitle) > (page == Page.ELEMENTS ? 115 : 75)) wizardTitle = title(affinity);
        lettering.draw(g, wizardTitle, 63, 18, accent, false);
        String flux = String.format(Locale.ROOT, "%,d", ClientPlayerData.flux()) + " Flux";
        int fluxWidth = lettering.width(flux) + 15;
        pill(g, 43, 33, fluxWidth);
        for (int i = 0; i < 5; i++) { int half = 2 - Math.abs(2 - i); g.fill(49 - half, 36 + i, 50 + half, 37 + i, AFFORDABLE); }
        lettering.draw(g, flux, 55, 35, INK, false);
        int credits = freeChoices();
        if (credits > 0) {
            String free = credits + " free";
            freeLeft = 46 + fluxWidth;
            freeRight = freeLeft + lettering.width(free) + 8;
            pill(g, freeLeft, 33, freeRight - freeLeft);
            lettering.draw(g, free, 50 + fluxWidth, 35, FREE, false);
        }
        double xp = ClientPlayerData.xp();
        int level = ElementLevels.level(xp);
        boolean top = level == 6;
        PaperInk.card(g, 182, 12, 342, 48, accent);
        String progress = top ? "Maximum level" : (int)ElementLevels.within(xp) + " / " + (int)ElementLevels.required(xp) + " XP";
        int progressX = 338 - lettering.width(progress);
        String levelLabel = "Level " + level + " of 6";
        if (187 + lettering.width(levelLabel) + 3 > progressX) levelLabel = "Level " + level;
        lettering.draw(g, levelLabel, 187, 16, accent, false);
        lettering.draw(g, progress, progressX, 16, MUTED, false);
        PaperInk.xpBar(g, 187, 27, top ? 149 : (int)(149 * ElementLevels.within(xp) / ElementLevels.required(xp)), accent);
        String bonus = "+" + (level - 1) * 10 + "%";
        String damage = "Spell damage " + bonus;
        if (!top) {
            String next = "next +" + level * 10 + "%";
            int nextX = 338 - lettering.width(next);
            if (187 + lettering.width(damage) + 3 > nextX) damage = "Damage " + bonus;
            lettering.draw(g, next, nextX, 37, MUTED, false);
        }
        lettering.draw(g, damage, 187, 37, INK, false);
    }
    /** The Loadout and Store pages' text, under their buttons. */
    private void spellPage(DrawContext g, WizardAffinity affinity) {
        if (page == Page.LOADOUT) {
            for (int slot = 0; slot < 5; slot++) {
                String number = String.valueOf(slot + 1);
                lettering.draw(g, number, slotX(slot) + (SLOT_SIZE - lettering.width(number)) / 2, SLOT_TOP - 11,
                        slot == selectedSlot ? ink(affinity) : MUTED, false);
            }
            lettering.paragraph(g, "Pick a spell for " + WandSpells.slotLabel(selectedSlot).toLowerCase(Locale.ROOT) + ".", 20, 117, 158, 29, 11, INK);
            lettering.draw(g, "Owned spells", 20, 147, MUTED, false);
        } else {
            String filter = categoryFilter < 0 ? "All spells" : WandSpells.Category.forSlot(categoryFilter).label();
            lettering.draw(g, filter, 107, 61, categoryFilter < 0 ? MUTED : categoryColor(WandSpells.Category.forSlot(categoryFilter)), false);
            int count = library().size();
            if (count > STORE_ROWS) {
                String pages = (libraryPage + 1) + " / " + ((count - 1) / STORE_ROWS + 1);
                lettering.draw(g, pages, 96 - lettering.width(pages) / 2, 218, MUTED, false);
            }
            if (message.isBlank()) {
                // Keep the note under the list, clear of the adjacent spell card.
                var credits = ClientPlayerData.credits();
                int free = freeChoices(), tier = credits.size() > 2 && credits.get(2) > 0 ? 2 : credits.size() > 1 && credits.get(1) > 0 ? 1 : 0;
                String[] covers = {"Basic only", "Basic or Technique", "any spell"};
                String note = free > 0 ? free + (free == 1 ? " free spell: " : " free spells: ") + covers[tier]
                        : "Spell hits earn Flux.";
                lettering.paragraph(g, note, 20, 233, 166, 25, 11, free > 0 ? FREE : MUTED);
            }
        }
        PaperInk.card(g, 192, 56, 342, 238, BORDER);
        var spell = WandSpells.find(selected);
        if (spell == null) {
            lettering.paragraph(g, "No spells here yet.", 198, 64, 138, 29, 11, INK);
            lettering.paragraph(g, "Buy spells in the Store.", 198, 78, 138, 134, 11, MUTED);
            return;
        }
        PaperInk.stamp(g, 198, 62, 26, PaperInk.SEPIA);
        icon(g, spell, 199, 63, 24);
        // Beside the icon: the name, and under it the category on its brushstroke.
        lettering.draw(g, lettering.trim(spell.name(), 107), 229, 64, INK, false);
        int categoryInk = categoryColor(spell.category());
        PaperInk.swash(g, 227, 76, 109, 13, ColorHelper.withAlpha(69, categoryInk));
        lettering.draw(g, spell.category().label() + " spell", 231, 79, categoryInk, false);
        // Five lines of description, then the two facts, which follow it so a short one leaves no hole. Every
        // spell's text fits above the rule at every paper scale (the hub fixture checks it); the slot or the
        // price and the button keep their places under the rule.
        int end = lettering.paragraph(g, description(spell), 198, 95, 138, 57, 11, INK);
        lettering.draw(g, lettering.trim(spell.timing(), 138), 198, end + 4, MUTED, false);
        lettering.draw(g, lettering.trim(spell.reach(), 138), 198, end + 15, MUTED, false);
        PaperInk.rule(g, 198, 178, 138, ColorHelper.withAlpha(110, BORDER));
        boolean owned = ClientPlayerData.owns(spell), editable = ClientPlayerData.canEdit();
        int held = ClientPlayerData.loadout().indexOf(spell.id());
        String where = held < 0 ? "" : WandSpells.slotLabel(held).toLowerCase(Locale.ROOT) + " · " + WandControls.slotKey(held);
        if (page == Page.STORE) {
            boolean free = ClientPlayerData.free(spell), enough = ClientPlayerData.flux() >= spell.price();
            String cost = owned ? "Owned" : free ? "Free" : spell.price() + " Flux";
            lettering.draw(g, cost, 198, 184, owned ? OWNED : free ? FREE : enough ? AFFORDABLE : INK, false);
            if (owned && held >= 0) lettering.draw(g, "In " + where, 198, 199, MUTED, false);
            if (!editable) lettering.draw(g, "Locked during combat", 198, 221, SHORT, false);
            else if (!owned && !free && !enough)
                lettering.draw(g, "Need " + (spell.price()-ClientPlayerData.flux()) + " more Flux", 198, 221, SHORT, false);
        } else {
            var replaced = WandSpells.find(ClientPlayerData.loadout().get(selectedSlot));
            boolean filled = ClientPlayerData.owns(replaced);
            String label = held == selectedSlot ? "In " + where
                    : held >= 0 ? (filled ? "Swaps places with " + replaced.name() : "Leaves " + WandSpells.slotLabel(held).toLowerCase(Locale.ROOT) + " empty")
                    : owned ? (filled ? "Replaces " + replaced.name() : WandSpells.slotLabel(selectedSlot) + " is empty") : "";
            lettering.draw(g, lettering.trim(label,138), 198, 184, MUTED, false);
            if (!editable) lettering.draw(g, "Locked during combat", 198, 221, SHORT, false);
        }
    }
    /** On the element chooser: an element's name and how it fights, or before one is pointed at, how to see it. */
    private void elementPreview(DrawContext g, WizardAffinity choice) {
        if (choice == WizardAffinity.NONE) {
            PaperInk.card(g, 192, 150, 342, 238, BORDER);
            lettering.paragraph(g, "Point at an element to see its strengths.", 198, 160, 138, 70, 11, MUTED);
            return;
        }
        PaperInk.card(g, 192, 150, 342, 238, ink(choice));
        medallion(g, choice, 198, 156);
        lettering.draw(g, title(choice), 219, 160, ink(choice), false);
        // What the wizard already has there, so switching is seen to lose nothing.
        int level = ClientPlayerData.level(choice);
        if (level > 0 && ClientPlayerData.getAffinity() != WizardAffinity.NONE) {
            String reached = "Level " + level;
            lettering.draw(g, reached, 336 - lettering.width(reached), 160, MUTED, false);
        }
        lettering.paragraph(g, style(choice), 198, 177, 138, 59, 11, INK);
    }
    /** A spell's description with the player's own Spell alternate key written where it says {alt}. */
    public static String description(WandSpells.Spell spell) {
        return spell.description().replace("{alt}", WandControls.shortLabel(3));
    }
    /** What an element is best at, in a word or two, beside its name on the chooser. */
    static String strength(WizardAffinity affinity) {
        return switch (affinity) {
            case FIRE -> "Damage";
            case WIND -> "Speed";
            case STONE -> "Defense";
            case NATURE -> "Healing";
            case SPACE -> "Tricks";
            case NONE -> "";
        };
    }
    /**
     * How an element fights, for a player choosing one: its strengths, not its first spell. Each is five lines or
     * fewer on the chooser's card at every paper scale (the hub fixture checks it).
     */
    public static String style(WizardAffinity affinity) {
        return switch (affinity) {
            case FIRE -> "Big damage over wide areas. Walls of fire, sticky bombs and a falling meteor. Your own flames heal you.";
            case WIND -> "Fast and hard to catch. Dash, leap skyward and take wing as your blades cut from afar.";
            case STONE -> "Tough and steady. Hide behind stone walls, launch foes into the air, and fight in the Titan's armor.";
            case NATURE -> "Healing and support. Flowers fight beside you, your bites heal you, and Full Bloom heals friends nearby.";
            case SPACE -> "Tricks and control. Teleport, leave a double that copies your shots, and pull foes together.";
            case NONE -> "";
        };
    }
    /** Spell icons, category marks and prices, over the slot and row buttons. */
    private void spellIcons(DrawContext g, WizardAffinity affinity) {
        if (page == Page.LOADOUT) for (int slot = 0; slot < 5; slot++) {
            int x = slotX(slot);
            var spell = WandSpells.find(ClientPlayerData.loadout().get(slot));
            boolean filled = ClientPlayerData.owns(spell);
            if (filled) {
                icon(g, spell, x + 3, SLOT_TOP + 2, SLOT_SIZE - 6);
                PaperInk.swash(g, x + 2, SLOT_TOP + SLOT_SIZE - 4, SLOT_SIZE - 4, 3, categoryColor(spell.category()));
            }
            String key = WandControls.slotKey(slot);
            lettering.draw(g, key, x + (SLOT_SIZE - lettering.width(key)) / 2, SLOT_TOP + SLOT_SIZE + 4,
                    slot == selectedSlot ? ink(affinity) : filled ? INK : MUTED, false);
        }
        var list = library();
        int rows = rows();
        boolean store = page == Page.STORE;
        for (int i = libraryPage*rows; i < Math.min(list.size(), libraryPage*rows+rows); i++) {
            var spell = list.get(i);
            int y = rowY(i), top = y + (store ? 5 : 2);
            // Sepia gives even the pearl-white Wind glyphs a readable silhouette.
            PaperInk.stamp(g, 21, top, 16, PaperInk.SEPIA);
            icon(g, spell, 21, top, 16);
            categoryStamp(g, spell.category(), 133, top + 2);
            // An equipped spell names the key that casts it, or its slot number if a rebound key's name is too long.
            int held = ClientPlayerData.loadout().indexOf(spell.id());
            if (held >= 0) {
                String key = WandControls.slotKey(held);
                if (lettering.width(key) > 22) key = String.valueOf(held + 1);
                lettering.draw(g, key, 171 - lettering.width(key), top + 5, MUTED, false);
            }
            if (store) {
                boolean owned = ClientPlayerData.owns(spell), free = ClientPlayerData.free(spell);
                lettering.draw(g, owned ? "Owned" : free ? "Free" : spell.price() + " Flux", 42, y + 15,
                        owned ? OWNED : free ? FREE : ClientPlayerData.flux() >= spell.price() ? AFFORDABLE : SHORT, false);
            }
        }
    }
    /** Explain where to find Party without competing with the first element choice. */
    private void guidePage(DrawContext g, boolean firstChoice) {
        String[] titles = {"Level up", "Store", "Loadout", "Map"};
        String[] texts = {
                "Spell hits and heals give XP. Each level adds 10% damage.",
                "Spell hits also earn Flux. Spend it on new spells.",
                "Choose which key casts each spell.",
                "Press " + WandControls.mapLabel() + " and choose Show directions to find your next challenge."};
        for (int i = 0; i < titles.length; i++) {
            int x = i % 2 == 0 ? 18 : 184, y = (multiplayer ? 54 : 70) + i / 2 * 72;
            PaperInk.card(g, x, y, x + 158, y + 64, BORDER);
            PaperInk.stamp(g, x + 5, y + 5, 14, PaperInk.SEPIA);
            String number = String.valueOf(i + 1);
            lettering.draw(g, number, x + 12 - lettering.width(number) / 2, y + 8, 0xFFFFF3DC, false);
            lettering.draw(g, titles[i], x + 24, y + 8, INK, false);
            lettering.paragraph(g, texts[i], x + 6, y + 23, 146, 37, 11, INK);
        }
        if (multiplayer) {
            lettering.draw(g, firstChoice ? "Pick an element, then team up for boss fights." : "Team up for boss fights",
                    20, 199, INK, false);
            lettering.paragraph(g, "Press " + WandControls.hubLabel() + " and open Party to start, join or leave a group.",
                    20, 212, 320, 19, 10, MUTED);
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
        int width = lettering.width(text), x = PAPER_WIDTH + SIDE / 2 - width / 2;
        g.fill(x - 2, y - 1, x + width + 1, y + 9, 0x40000000);
        lettering.draw(g, text, x, y, 0xFFFFFFFF, true);
    }
    private void medallion(DrawContext g, WizardAffinity affinity, int x, int y) {
        PaperInk.stamp(g, x, y, 16, PaperInk.SEPIA);
        Text emblem = ElementStyle.emblemText(affinity);
        lettering.draw(g, emblem, x + 8 - lettering.width(emblem) / 2, y + 4, 0xFFFFFFFF, false);
    }
    private static void pill(DrawContext g, int x, int y, int width) {
        PaperInk.field(g, x, y, x + width, y + 12, 0x22956635, 0xB78C724A);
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
    private int destination(WandSpells.Spell spell){
        for(int i=0;i<5;i++)if(WandSpells.fits(spell,i)&&WandSpells.slotOpen(ClientPlayerData.owned(),i)&&ClientPlayerData.loadout().get(i).isEmpty())return i;
        return WandSpells.fits(spell,selectedSlot)&&WandSpells.slotOpen(ClientPlayerData.owned(),selectedSlot)?selectedSlot:spell.category().slot();
    }
    private static String title(WizardAffinity affinity) {
        String s = affinity.name().toLowerCase(Locale.ROOT); return Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }
    /** A category's coloured stamp with its initial, as the spell rows and the Store's filter show it. */
    static void categoryStamp(DrawContext g, PaperText lettering, WandSpells.Category category, int x, int y) {
        PaperInk.stamp(g, x, y, 13, categoryColor(category));
        String initial = category.label().substring(0, 1);
        lettering.draw(g, initial, x + 7 - lettering.width(initial) / 2, y + 3, 0xFFFFF4DE, false);
    }
    private void categoryStamp(DrawContext g, WandSpells.Category category, int x, int y) {
        categoryStamp(g, lettering, category, x, y);
    }
    static int categoryColor(WandSpells.Category category) {
        return switch (category) {
            case BASIC -> BASIC_COLOR;
            case TECHNIQUE -> TECHNIQUE_COLOR;
            case ULTIMATE -> ULTIMATE_COLOR;
        };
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
        // A map key moved to a mouse button closes the hub as the key does.
        if (WandControls.isMapButton(click) && ClientPlayerData.getAffinity() != WizardAffinity.NONE) {
            if (WandControls.freshMapPress()) toggleMap();
            return true;
        }
        if (page == Page.MAP && click.button() == 0 && atlas.contains("ink") && pendingRealm.isEmpty()
                && TrailMap.inside(localX(click.x()), localY(click.y()))) {
            draggingMap = true;
            return true;
        }
        return super.mouseClicked(new Click(localX(click.x()), localY(click.y()), click.buttonInfo()), doubleClick);
    }
    @Override public boolean mouseDragged(Click click, double offsetX, double offsetY) {
        if (!draggingMap) return super.mouseDragged(new Click(localX(click.x()), localY(click.y()), click.buttonInfo()), offsetX / scale, offsetY / scale);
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
        if (onPartyPage() && party.typing()) return super.keyPressed(key);
        // The map key turns to the Map, and on the Map closes the hub, as a map key does. A held key only repeats.
        if (WandControls.isMapKey(key) && ClientPlayerData.getAffinity() != WizardAffinity.NONE) {
            if (WandControls.freshMapPress()) toggleMap();
            return true;
        }
        return super.keyPressed(key);
    }
    @Override public boolean keyReleased(KeyInput key) {
        if (WandControls.isMapKey(key)) WandControls.mapReleased();
        return super.keyReleased(key);
    }
    private void toggleMap() {
        if (page == Page.MAP) close();
        else open(Page.MAP);
    }
    @Override public void removed() { fieldMap.close(); WandControls.clear(); net.minecraft.client.option.KeyBinding.unpressAll(); }
    @Override public boolean shouldPause() { return false; }
}
