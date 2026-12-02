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
    private static final int TAB_WIDTH = 52, TAB_HEIGHT = 20, TAB_TOP = 60, TAB_STEP = 23;
    /** Spells listed on one page of the Loadout or the Store. */
    private static final int ROWS = 4;
    static final int INK = 0xFF352C20, MUTED = 0xFF5A462B, BORDER = 0xFF8C724A, DARK = 0xFF2A221B;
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

    public WandHubScreen() { super(Text.literal("Wand Hub")); }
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
        Page[] tabs = {Page.LOADOUT, Page.STORE, Page.MAP, Page.CONTROLS, Page.GUIDE};
        for (int i = 0; i < tabs.length; i++) {
            var tab = tabs[i];
            var b = addDrawableChild(new PaperButton(PaperButton.Look.TAB, accent, Text.literal(tab.tab),
                    -SIDE + 2, TAB_TOP + i * TAB_STEP, TAB_WIDTH, TAB_HEIGHT, () -> open(tab))).chosen(page == tab);
            if (tab == Page.STORE && spellWithinReach()) {
                b.dot(AFFORDABLE);
                b.setTooltip(Tooltip.of(Text.literal("You can learn a new spell.")));
            }
        }
        if (page != Page.ELEMENTS) {
            var change = button("Switch", 138, 15, 40, 13, () -> open(Page.ELEMENTS));
            change.active = ClientPlayerData.canEdit();
            change.setTooltip(Tooltip.of(Text.literal("Change element. Each element keeps its own progress.")));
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
                button(binding==input?"Press a key...":WandControls.label(input).getString(),x,y,146,18,
                        ()->{binding=input;refresh();});
            }
            button("Reset controls", 22, 199, 146, 18, () -> feedback(WandControls.reset()));
            button("Minecraft controls...", 194, 173, 148, 16, () -> client.setScreen(new ControlsOptionsScreen(this, client.options)));
            button("Move HUD", 194, 193, 148, 16, () -> client.setScreen(new WandHudEditScreen(this)));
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
        libraryPage = Math.clamp(libraryPage, 0, Math.max(0, (spells.size()-1)/ROWS));
        for (int i = libraryPage*ROWS; i < Math.min(spells.size(), libraryPage*ROWS+ROWS); i++) {
            var spell = spells.get(i);
            var b = addDrawableChild(new PaperButton(PaperButton.Look.ROW, accent, Text.literal(spell.name()),
                    18, rowY(i), 156, 21, () -> { selected = spell.id(); refresh(); })).chosen(spell.id().equals(selected));
            b.setTooltip(Tooltip.of(Text.literal(spell.category().label() + ": " + spell.name())));
        }
        if (spells.size() > ROWS) {
            boolean store = page == Page.STORE;
            button("<", store ? 18 : 142, store ? 216 : 145, store ? 20 : 15, 12, () -> { libraryPage--; refresh(); }).active = libraryPage > 0;
            button(">", store ? 154 : 159, store ? 216 : 145, store ? 20 : 15, 12, () -> { libraryPage++; refresh(); }).active = (libraryPage+1)*ROWS < spells.size();
        }
        var spell = WandSpells.find(selected);
        if(spell==null)return;
        boolean owned = ClientPlayerData.owns(spell);
        if (page == Page.STORE) {
            var b = primary(owned ? "Owned" : ClientPlayerData.free(spell) ? "Learn Free" : "Buy Spell", 198, 193, 138, 20, () -> action("unlock", 0, spell.id()));
            b.active = !owned && ClientPlayerData.canEdit() && (ClientPlayerData.free(spell) || ClientPlayerData.flux() >= spell.price());
            if (owned) {
                int held = ClientPlayerData.loadout().indexOf(spell.id());
                var equipButton = button(held >= 0 ? "Equipped · " + WandControls.slotKey(held) : "Equip now", 198, 217, 138, 16,
                        () -> action("equip", destination(spell), spell.id()));
                equipButton.setTooltip(Tooltip.of(Text.literal(held >= 0
                        ? "In " + WandSpells.slotLabel(held) + ". Press " + WandControls.slotKey(held) + " to cast it."
                        : "Equip in " + WandSpells.slotLabel(destination(spell)))));
                equipButton.active = held < 0 && ClientPlayerData.canEdit();
            }
        } else {
            int slot = selectedSlot;
            boolean equipped = ClientPlayerData.loadout().get(slot).equals(spell.id());
            button((equipped ? "Clear " : "Equip ") + WandSpells.slotLabel(slot), 198, 196, 138, 20,
                    () -> action("equip", slot, equipped ? "" : spell.id())).active = ClientPlayerData.canEdit();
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
        texture(context, "parchment" + (affinity == WizardAffinity.NONE ? "" : "_" + affinity.name().toLowerCase(Locale.ROOT)), 0, 0, 360, 266, 512);
        header(context, affinity, accent);
        if (choosing) {
            wrapped(context, "Every element has its own Flux, spells and level. Nothing is lost when you switch.", 194, 64, 146, INK);
            wrapped(context, "A new element starts with the spell named beside it.", 194, 124, 146, MUTED);
        } else if (page == Page.MAP) {
            fieldMap.draw(context, textRenderer, atlas, mapWindow(), currentNote(), mx, my, accent);
            if (notes.size() > 1) {
                String count = (notes.indexOf(currentNote()) + 1) + " / " + notes.size();
                context.drawText(textRenderer, count, 303 - textRenderer.getWidth(count), 147, MUTED, false);
            }
        } else if (page == Page.GUIDE) {
            guidePage(context);
        } else if (page == Page.CONTROLS) {
            for(int i=0;i<6;i++){int input=CONTROL_ORDER[i];context.drawText(textRenderer,input==3?"Spell alternate":WandSpells.slotLabel(WandControls.slotForInput(input)),i<3?22:194,66+(i%3)*35,MUTED,false);}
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
            } else if (affinity != WizardAffinity.NONE && !ClientPlayerData.canEdit()) {
                context.drawText(textRenderer, "Locked during combat", 22, 250, SHORT, false);
            }
        }
        if (affinity != WizardAffinity.NONE && mx >= 182 && mx < 342 && my >= 12 && my < 48) {
            context.drawTooltip(textRenderer, List.of(
                    Text.literal(title(affinity) + " spell damage and healing earn XP."),
                    Text.literal("Each level adds 10% spell damage."),
                    Text.literal("Every element has its own level.")), mx, my);
        }
        if (wizard && client.player != null) wizardPlate(context, affinity);
        matrices.popMatrix();
        // The model takes screen positions: it is drawn outside the paper's scaled space, as the inventory draws it.
        if (wizard && client.player != null) InventoryScreen.drawEntity(context,
                originX + Math.round((PAPER_WIDTH + 3) * scale), originY + Math.round(88 * scale),
                originX + Math.round((PAPER_WIDTH + SIDE - 3) * scale), originY + Math.round(162 * scale),
                Math.round(30 * scale), .0625f, mouseX, mouseY, client.player);
    }
    /** The top band: who you are, what you hold, and what your level does. */
    private void header(DrawContext g, WizardAffinity affinity, int accent) {
        if (affinity == WizardAffinity.NONE) {
            boolean guide = page == Page.GUIDE;
            g.drawText(textRenderer, guide ? "Welcome, wizard" : "Choose your element", 43, 22, INK, false);
            g.drawText(textRenderer, guide ? "Four things to know. Open this again with " + WandControls.hubLabel() + "."
                    : "Your first wand comes with it.", 43, 34, MUTED, false);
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
        int credits = ClientPlayerData.credits().stream().mapToInt(Integer::intValue).sum();
        if (credits > 0) {
            String free = credits + " free";
            pill(g, 46 + fluxWidth, 33, textRenderer.getWidth(free) + 8);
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
                g.drawText(textRenderer, number, slotX(slot) + (SLOT_SIZE - textRenderer.getWidth(number)) / 2, SLOT_TOP - 10, MUTED, false);
            }
            var held = WandSpells.find(ClientPlayerData.loadout().get(selectedSlot));
            wrapped(g, ClientPlayerData.owns(held)
                    ? "Hold your wand. Press " + WandControls.slotKey(selectedSlot) + " to cast " + held.name() + "."
                    : WandSpells.slotLabel(selectedSlot) + " is empty. Pick a spell below.", 20, 121, 158, INK);
            g.drawText(textRenderer, "Owned spells", 20, 147, MUTED, false);
        } else if (message.isBlank()) {
            wrapped(g, title(affinity) + " spell damage earns " + title(affinity) + " Flux.", 20, 231, 156, MUTED);
        }
        card(g, 192, 56, 342, 238, BORDER);
        var spell = WandSpells.find(selected);
        if (spell == null) {
            wrapped(g,"No spells to place in "+WandSpells.slotLabel(selectedSlot)+".",198,64,138,INK);
            wrapped(g,"Learn spells in the Store, then put them in any slot.",198,96,138,MUTED);
            return;
        }
        g.fill(198, 62, 224, 88, DARK);
        icon(g, spell, 199, 63, 24);
        g.drawText(textRenderer,textRenderer.trimToWidth(spell.name(),108),229,71,INK,false);
        g.fill(198, 92, 336, 105, categoryColor(spell.category()));
        g.drawText(textRenderer, spell.ultimate() ? "Ultimate / 100 charge" : spell.category().label() + " spell", 202, 95, 0xFFFFFFFF, true);
        wrappedLimited(g, spell.description(), 198, 109, 138, INK, 4);
        g.drawText(textRenderer, textRenderer.trimToWidth(spell.timing(),138), 198, 156, MUTED, false);
        g.drawText(textRenderer, textRenderer.trimToWidth(spell.reach(),138), 198, 167, MUTED, false);
        boolean owned = ClientPlayerData.owns(spell);
        if (page == Page.STORE) {
            boolean free = ClientPlayerData.free(spell), enough = ClientPlayerData.flux() >= spell.price();
            String cost = owned ? (spell.price() == 0 ? "Free starter spell" : "Permanently owned") : free ? "Free spell choice" : "Price: " + spell.price() + " Flux";
            g.drawText(textRenderer, cost, 198, 180, owned ? OWNED : free ? FREE : enough ? AFFORDABLE : INK, false);
            if (!owned && !free && !enough)
                g.drawText(textRenderer, "Need " + (spell.price()-ClientPlayerData.flux()) + " more Flux", 198, 221, SHORT, false);
        } else {
            int held = ClientPlayerData.loadout().indexOf(spell.id());
            var replaced = WandSpells.find(ClientPlayerData.loadout().get(selectedSlot));
            String label = held >= 0 ? "In " + WandSpells.slotLabel(held).toLowerCase(Locale.ROOT) + " · " + WandControls.slotKey(held)
                    : owned ? "Replaces " + (ClientPlayerData.owns(replaced) ? replaced.name() : "empty slot") : "";
            g.drawText(textRenderer, textRenderer.trimToWidth(label,138), 198, 182, MUTED, false);
        }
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
            g.drawText(textRenderer, key, x + (SLOT_SIZE - textRenderer.getWidth(key)) / 2, SLOT_TOP + SLOT_SIZE + 3, filled ? INK : MUTED, false);
        }
        var list = library();
        for (int i = libraryPage*ROWS; i < Math.min(list.size(), libraryPage*ROWS+ROWS); i++) {
            var spell = list.get(i);
            int y = rowY(i);
            icon(g, spell, 21, y + 2, 16);
            g.fill(141, y + 4, 154, y + 17, categoryColor(spell.category()));
            String initial = spell.category().label().substring(0, 1);
            g.drawText(textRenderer, initial, 148 - textRenderer.getWidth(initial) / 2, y + 7, 0xFFFFFFFF, true);
            int held = ClientPlayerData.loadout().indexOf(spell.id());
            if (held >= 0) g.drawText(textRenderer, String.valueOf(held + 1), 161, y + 7, MUTED, false);
            if (page == Page.STORE) {
                boolean owned = ClientPlayerData.owns(spell), free = ClientPlayerData.free(spell);
                g.drawText(textRenderer, owned ? "Owned" : free ? "Free" : spell.price() + " Flux", 22, y + 23,
                        owned ? OWNED : free ? FREE : ClientPlayerData.flux() >= spell.price() ? AFFORDABLE : SHORT, false);
            }
        }
    }
    /** Four short cards: the whole introduction. The first names the player's own keys. */
    private void guidePage(DrawContext g) {
        String[] titles = {"Cast", "Grow", "Learn", "Explore"};
        String[] texts = {
                "Hold your wand. " + WandControls.label(0).getString() + ", " + WandControls.label(1).getString() + " and "
                        + WandControls.label(2).getString() + " cast your spells. See them all in Controls.",
                "Spell damage and healing earn XP for your element. Each level adds 10% spell damage, up to level 6.",
                "Spell damage also earns Flux. Spend it in the Store on new spells. Each element keeps its own.",
                "The Map fills in as you travel. When you want somewhere to go, ask your wand there."};
        for (int i = 0; i < 4; i++) {
            int x = i % 2 == 0 ? 18 : 184, y = i < 2 ? 58 : 144;
            card(g, x, y, x + 158, y + 82, BORDER);
            g.fill(x + 5, y + 5, x + 19, y + 19, DARK);
            String number = String.valueOf(i + 1);
            g.drawText(textRenderer, number, x + 12 - textRenderer.getWidth(number) / 2, y + 8, 0xFFF4D176, false);
            g.drawText(textRenderer, titles[i], x + 24, y + 8, INK, false);
            wrapped(g, texts[i], x + 6, y + 24, 146, INK);
        }
    }
    /** The player's element and level as other players read them over a head, above the model. */
    private void wizardPlate(DrawContext g, WizardAffinity affinity) {
        int x = PAPER_WIDTH + 2, r = PAPER_WIDTH + SIDE - 2, middle = (x + r) / 2;
        g.fill(x, 60, r, 164, 0xFF7D613C);
        g.fill(x + 1, 61, r - 1, 163, 0xF0181410);
        Text element = Text.empty().append(ElementStyle.emblemText(affinity)).append(" ").append(ElementStyle.colouredName(affinity));
        g.drawText(textRenderer, element, middle - textRenderer.getWidth(element) / 2, 65, 0xFFFFFFFF, false);
        String level = "Level " + ElementLevels.level(ClientPlayerData.xp());
        g.drawText(textRenderer, level, middle - textRenderer.getWidth(level) / 2, 76, 0xFFE8E8E8, false);
    }
    private void medallion(DrawContext g, WizardAffinity affinity, int x, int y) {
        g.fill(x, y, x + 16, y + 16, DARK);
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
    private int rowY(int index) { return page == Page.STORE ? 76 + index % ROWS * 34 : 158 + index % ROWS * 22; }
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
