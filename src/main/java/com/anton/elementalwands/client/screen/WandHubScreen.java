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
import net.minecraft.client.gui.screen.option.ControlsOptionsScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.tooltip.Tooltip;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

/** The approved parchment design, with native Minecraft text/widgets and server state. */
public final class WandHubScreen extends Screen {
    public static final int PAPER_WIDTH = 360, PAPER_HEIGHT = 266;
    private static final int TAB_GUTTER = 55, TAB_WIDTH = 47;
    private static final int INK = 0xFF352C20, MUTED = 0xFF715A39;
    private static final int BASIC_COLOR = 0xFF397849, TECHNIQUE_COLOR = 0xFF356C96, ULTIMATE_COLOR = 0xFF853D71;
    /** Controls page order: slots 1-5, then the spell alternate (input index 3). */
    private static final int[] CONTROL_ORDER = {0, 1, 2, 4, 5, 3};
    private String selected = "", stamp = "", message = "";
    private enum Page { LOADOUT, STORE, CONTROLS, ELEMENTS, GUIDE, MAP }
    private Page page = Page.LOADOUT, returnPage = Page.LOADOUT;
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
    private void mapTab() {
        binding = -1;
        draggingMap = false;
        if (page == Page.MAP) {
            page = returnPage;
            refresh();
            return;
        }
        returnPage = page;
        followPlayer = true;
        pendingRealm = "";
        mapZoom = 0;
        notes = List.of();
        selectedNote = null;
        atlas = new net.minecraft.nbt.NbtCompound();
        page = Page.MAP;
        refresh();
        requestMap();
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

    public WandHubScreen() { super(Text.literal("Wand Hub")); }
    @Override protected void init() {
        WandControls.clear();
        stamp = ""; refresh();
    }
    public void feedback(String text) { message = text; stamp = ""; refresh(); }
    private List<WandSpells.Spell> library() {
        return WandSpells.forAffinity(ClientPlayerData.getAffinity()).stream()
                .filter(s -> page == Page.STORE || ClientPlayerData.owns(s))
                .filter(s -> page != Page.STORE || categoryFilter < 0 || s.category().slot() == categoryFilter).toList();
    }
    private void page(Page next) { page = next; categoryFilter = -1; binding = -1; libraryPage = 0; selected = ""; refresh(); }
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
        int gutter = affinity != WizardAffinity.NONE || page == Page.MAP ? TAB_GUTTER : 0;
        scale = Math.min(1f, Math.min((width - 8f) / (PAPER_WIDTH + gutter), (height - 8f) / PAPER_HEIGHT));
        originX = Math.max(Math.round((width - PAPER_WIDTH * scale) / 2), Math.round(4 + gutter * scale));
        originY = Math.round((height - PAPER_HEIGHT * scale) / 2);
        clearChildren();
        button("Done", 284, 244, 58, 16, this::close);
        if (gutter > 0) {
            button("Spells", -TAB_GUTTER, 114, TAB_WIDTH, 25, this::mapTab).active = page == Page.MAP;
            button("Map", -TAB_GUTTER, 143, TAB_WIDTH, 25, this::mapTab).active = page != Page.MAP;
        }
        if (page == Page.MAP) {
            button("-", 21, 243, 22, 17, () -> zoomMap(1)).active = mapZoom < AtlasWindow.MAX_ZOOM;
            button("+", 46, 243, 22, 17, () -> zoomMap(-1)).active = mapZoom > 0;
            button("Here", 71, 243, 43, 17, this::recenterMap);
            if (atlas.getBoolean("otherRealm", false)) {
                button(atlas.getBoolean("nether", false) ? "Overworld" : "Nether", 118, 243, 72, 17, this::switchMapRealm);
            }
            if (notes.size() > 1) {
                int index = notes.indexOf(currentNote());
                var prev = button("<", 291, 56, 22, 15, () -> turnNote(-1));
                prev.active = index > 0;
                prev.setTooltip(Tooltip.of(Text.literal("Previous field note")));
                var next = button(">", 316, 56, 22, 15, () -> turnNote(1));
                next.active = index + 1 < notes.size();
                next.setTooltip(Tooltip.of(Text.literal("Next field note")));
            }
            var directions = button("Show directions", 210, 201, 125, 20, () -> { action("bearing", 0, ""); close(); });
            directions.active = atlas.contains("lead");
            directions.setTooltip(Tooltip.of(Text.literal("Follow the sparks from your wand toward the next landmark.")));
            return;
        }
        if (page == Page.GUIDE) {
            button("Open hub", 225, 219, 117, 20, () -> page(Page.LOADOUT));
            return;
        }
        button("Guide", 174, 43, 56, 16, () -> page(Page.GUIDE));
        if (affinity == WizardAffinity.NONE || page == Page.ELEMENTS) {
            int y = 91;
            for (var choice : WizardAffinity.values()) if (choice != WizardAffinity.NONE) {
                var captured = choice;
                var b = button(title(choice) + (choice == affinity ? " (selected)" : ""), 22, y, 146, 24,
                        () -> { action("choose", 0, captured.name()); page(Page.LOADOUT); });
                b.active = choice != affinity && ClientPlayerData.canEdit();
                y += 28;
            }
            if (affinity != WizardAffinity.NONE) button("Back", 194, 209, 148, 20, () -> page(Page.LOADOUT));
            return;
        }
        button("Change element", 235, 43, 107, 16, () -> page(Page.ELEMENTS)).active = ClientPlayerData.canEdit();
        button("Loadout", 18, 65, 100, 18, () -> page(Page.LOADOUT)).active = page != Page.LOADOUT;
        button("Spell Store", 122, 65, 116, 18, () -> page(Page.STORE)).active = page != Page.STORE;
        button("Controls", 242, 65, 100, 18, () -> page(Page.CONTROLS)).active = page != Page.CONTROLS;
        if (page == Page.CONTROLS) {
            for (int i=0;i<6;i++) {
                int input=CONTROL_ORDER[i]; int x=i<3?22:194,y=105+(i%3)*35;
                button(binding==input?"Press a key...":WandControls.label(input).getString(),x,y,146,18,
                        ()->{binding=input;refresh();});
            }
            button("Reset controls", 22, 221, 146, 20, () -> feedback(WandControls.reset()));
            button("Minecraft controls...", 194, 203, 148, 16, () -> client.setScreen(new ControlsOptionsScreen(this, client.options)));
            button("Move HUD", 194, 222, 148, 16, () -> client.setScreen(new WandHudEditScreen(this)));
            return;
        }
        if (page == Page.STORE) button("Category: " + (categoryFilter < 0 ? "All" : WandSpells.Category.forSlot(categoryFilter).label()), 18, 86, 156, 13,
                () -> { categoryFilter = categoryFilter == 2 ? -1 : categoryFilter+1; libraryPage = 0;
                    selected = library().isEmpty() ? "" : library().getFirst().id(); refresh(); });
        if(page==Page.LOADOUT) {
            var slots=visibleSlots();int size=slotSize();
            for(int index=0;index<slots.size();index++) {
                int slot=slots.get(index);var spell=WandSpells.find(ClientPlayerData.loadout().get(slot));
                var b=button("",slotX(index),102,size,size,()->{
                    selectedSlot=slot;libraryPage=0;selected=ClientPlayerData.loadout().get(slot);stamp="";refresh();
                });
                b.setTooltip(Tooltip.of(Text.literal(WandSpells.slotLabel(slot)+(spell==null?"":": "+spell.name()+" ("+spell.category().label()+")"))));
            }
        }
        var spells = library();
        libraryPage = Math.clamp(libraryPage, 0, Math.max(0, (spells.size()-1)/3));
        for (int i = libraryPage*3; i < Math.min(spells.size(), libraryPage*3+3); i++) {
            var spell = spells.get(i);
            int y = (page == Page.STORE ? 100 : 164) + (i%3)*(page == Page.STORE ? 36 : 24);
            var b = button("    " + spell.name(), 18, y, 156, 22, () -> { selected = spell.id(); refresh(); });
            b.setTooltip(Tooltip.of(Text.literal(spell.category().label() + ": " + spell.name())));
        }
        if (spells.size() > 3) {
            button("<", 18, 237, 20, 12, () -> { libraryPage--; refresh(); }).active = libraryPage > 0;
            button(">", 154, 237, 20, 12, () -> { libraryPage++; refresh(); }).active = (libraryPage+1)*3 < spells.size();
        }
        var spell = WandSpells.find(selected);
        if(spell==null)return;
        boolean owned = ClientPlayerData.owns(spell);
        if (page == Page.STORE) {
            var b = button(owned ? "Owned" : ClientPlayerData.free(spell) ? "Learn Free" : "Buy Spell", 194, 202, 148, 20, () -> action("unlock", 0, spell.id()));
            b.active = !owned && ClientPlayerData.canEdit() && (ClientPlayerData.free(spell) || ClientPlayerData.flux() >= spell.price());
            if (owned) {
                boolean equipped = ClientPlayerData.loadout().contains(spell.id());
                var equipButton = button(equipped ? "Equipped" : "Equip now", 194, 225, 148, 16,
                        () -> action("equip", destination(spell), spell.id()));
                equipButton.setTooltip(Tooltip.of(Text.literal(
                        "Equip in " + WandSpells.slotLabel(destination(spell)))));
                equipButton.active = !equipped && ClientPlayerData.canEdit();
            }
        } else {
            int slot = selectedSlot;
            boolean equipped = ClientPlayerData.loadout().get(slot).equals(spell.id());
            button((equipped ? "Clear " : "Equip ") + WandSpells.slotLabel(slot), 194, 202, 148, 20,
                    () -> action("equip", slot, equipped ? "" : spell.id())).active = ClientPlayerData.canEdit();
        }
    }

    private ButtonWidget button(String text, int x, int y, int w, int h, Runnable action) {
        return addDrawableChild(ButtonWidget.builder(Text.literal(text), b -> action.run()).dimensions(x, y, w, h).build());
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
        context.getMatrices().pushMatrix();
        context.getMatrices().translate(originX, originY);
        context.getMatrices().scale(scale, scale);
        var affinity = ClientPlayerData.getAffinity();
        texture(context, "parchment" + (affinity == WizardAffinity.NONE ? "" : "_" + affinity.name().toLowerCase(Locale.ROOT)), 0, 0, 360, 266, 512);
        if (page == Page.MAP) {
            fieldMap.draw(context, textRenderer, atlas, mapWindow(), currentNote(), localX(mouseX), localY(mouseY));
            super.render(context, localX(mouseX), localY(mouseY), delta);
            context.getMatrices().popMatrix();
            return;
        }
        if (affinity != WizardAffinity.NONE) texture(context, "corner_" + affinity.name().toLowerCase(Locale.ROOT), 0, 0, 64, 64, 64);
        context.drawText(textRenderer, affinity == WizardAffinity.NONE ? "Choose an affinity" : title(affinity) + " affinity", 43, 25, INK, false);
        if(affinity!=WizardAffinity.NONE){
            double xp=ClientPlayerData.xp();int level=ElementLevels.level(xp);
            context.drawText(textRenderer,"Lv "+level+" / 6  +"+((level-1)*10)+"%",194,17,MUTED,false);
            context.drawText(textRenderer,level==6?"Maximum level":"XP "+(int)ElementLevels.within(xp)+" / "+(int)ElementLevels.required(xp),194,29,MUTED,false);
            context.fill(194,40,292,41,0xFFC6B087);
            context.fill(194,40,194+(level==6?98:(int)(98*ElementLevels.within(xp)/ElementLevels.required(xp))),41,0xFF9B722B);
        }
        String balance = affinity == WizardAffinity.NONE ? "Choose your element" : title(affinity) + " Flux: " + String.format(Locale.ROOT, "%,d", ClientPlayerData.flux());
        context.drawText(textRenderer, textRenderer.trimToWidth(balance, 148), 22, 51, MUTED, false);
        if (page == Page.GUIDE) {
            context.drawText(textRenderer, "Getting started", 22, 72, INK, false);
            wrapped(context, guideText(), 22, 90, 316, INK);
        } else if (affinity == WizardAffinity.NONE || page == Page.ELEMENTS) {
            wrapped(context, "Choose an element", 194, 91, 145, INK);
            wrapped(context, "Every element has its own Flux and spell collection. Your purchases and equipped spells are saved when you switch.", 194, 117, 145, INK);
            wrapped(context, "New elements start with a free basic spell.", 194, 177, 145, MUTED);
        } else if (page == Page.CONTROLS) {
            for(int i=0;i<6;i++){int input=CONTROL_ORDER[i];context.drawText(textRenderer,input==3?"Spell alternate":WandSpells.slotLabel(WandControls.slotForInput(input)),i<3?22:194,94+(i%3)*35,MUTED,false);}
            context.drawText(textRenderer,binding>=0?"Press key / mouse; Esc cancels":"Hold a Basic spell's key to repeat.",22,203,MUTED,false);
        } else {
            if(page==Page.LOADOUT)for(int i=0;i<visibleSlots().size();i++){
                int slot=visibleSlots().get(i);
                if(!WandSpells.slotOpen(ClientPlayerData.owned(),slot))continue;
                String label=WandSpells.slotLabel(slot);
                context.getMatrices().pushMatrix();context.getMatrices().translate(slotX(i)+slotSize()/2f,90);context.getMatrices().scale(.75f,.75f);
                context.drawText(textRenderer,label,-textRenderer.getWidth(label)/2,0,MUTED,false);context.getMatrices().popMatrix();
            }
            if (page == Page.LOADOUT) context.drawText(textRenderer, "Owned spells", 22, 153, MUTED, false);
            var spell = WandSpells.find(selected);
            if(spell!=null) {
            icon(context, spell, 302, 12, 28);
            context.drawText(textRenderer,textRenderer.trimToWidth(spell.name(),148),194,94,INK,false);
            int categoryColor = categoryColor(spell.category());
            context.fill(194, 107, 342, 121, categoryColor);
            context.drawText(textRenderer, spell.ultimate() ? "Ultimate / 100 charge" : spell.category().label() + " spell", 198, 110, 0xFFFFFFFF, true);
            wrappedLimited(context, spell.description(), 194, 124, 148, INK, 3);
            context.drawText(textRenderer, textRenderer.trimToWidth(spell.timing(),148), 194, 168, MUTED, false);
            context.drawText(textRenderer, textRenderer.trimToWidth(spell.reach(),148), 194, 179, MUTED, false);
            if (page == Page.STORE) {
                String cost = ClientPlayerData.owns(spell) ? (spell.price() == 0 ? "Free starter spell" : "Permanently owned") : ClientPlayerData.free(spell) ? "Free spell choice" : "Price: " + spell.price() + " Flux";
                context.drawText(textRenderer, cost, 194, 190, MUTED, false);
                if (!ClientPlayerData.owns(spell) && !ClientPlayerData.free(spell) && ClientPlayerData.flux() < spell.price())
                    context.drawText(textRenderer, "Need " + (spell.price()-ClientPlayerData.flux()) + " more Flux", 194, 226, 0xFF853E27, false);
                wrapped(context, "Earn " + title(affinity) + " Flux with " + title(affinity) + " spell damage.", 22, 211, 148, MUTED);
            }
            if (page == Page.LOADOUT && ClientPlayerData.owns(spell) && !ClientPlayerData.loadout().contains(spell.id())) {
                var replaced = WandSpells.find(ClientPlayerData.loadout().get(selectedSlot));
                String label = "Replaces " + (ClientPlayerData.owns(replaced) ? replaced.name() : "empty slot");
                context.drawText(textRenderer, textRenderer.trimToWidth(label,148), 194, 225, MUTED, false);
            }
            } else {
                wrapped(context,"No spells to place in "+WandSpells.slotLabel(selectedSlot)+".",194,94,148,INK);
                wrapped(context,"Learn spells in the Spell Store, then put them in any slot.",194,125,148,MUTED);
            }
            if (!ClientPlayerData.canEdit()) context.drawText(textRenderer, "Locked during combat", 194, 235, 0xFF853E27, false);
        }
        super.render(context, localX(mouseX), localY(mouseY), delta);
        if ((page == Page.LOADOUT || page == Page.STORE) && affinity != WizardAffinity.NONE) {
            if(page==Page.LOADOUT)for(int i=0;i<visibleSlots().size();i++){
                int slot=visibleSlots().get(i),size=slotSize(),x=slotX(i);var spell=WandSpells.find(ClientPlayerData.loadout().get(slot));
                if(ClientPlayerData.owns(spell))icon(context,spell,x+4,106,size-8);
                if(ClientPlayerData.owns(spell)) context.fill(x+2, 102+size-3, x+size-2, 102+size, categoryColor(spell.category()));
                if(WandSpells.slotOpen(ClientPlayerData.owned(),slot)){
                    String key=WandControls.slotKey(slot);context.drawText(textRenderer,key,x+(size-textRenderer.getWidth(key))/2,141,MUTED,false);
                }
                if(selectedSlot==slot)context.fill(x,102,x+size,104,0xFFF4D176);
            }
            var spells = library();
            for (int i = libraryPage*3; i < Math.min(spells.size(), libraryPage*3+3); i++) {
                var spell = spells.get(i);
                int y = (page == Page.STORE ? 100 : 164) + (i%3)*(page == Page.STORE ? 36 : 24);
                icon(context, spell, 22, y+3, 16);
                int categoryColor = categoryColor(spell.category());
                context.fill(18, y+2, 21, y+20, categoryColor);
                context.fill(155, y+4, 170, y+18, categoryColor);
                String initial = spell.category().label().substring(0, 1);
                context.drawText(textRenderer, initial, 162-textRenderer.getWidth(initial)/2, y+7, 0xFFFFFFFF, true);
                if (spell.id().equals(selected)) context.fill(18, y, 20, y+22, 0xFFF4D176);
                if (page == Page.STORE) context.drawText(textRenderer, ClientPlayerData.owns(spell) ? "Owned" : ClientPlayerData.free(spell) ? "Free" : spell.price() + " Flux", 24, y+24, MUTED, false);
            }
        }
        if (page != Page.GUIDE && !message.isBlank()) {
            context.fill(20,248,278,261,0xBFE9D49D);
            context.drawText(textRenderer, textRenderer.trimToWidth(message,254),22,250,INK,false);
        }
        context.getMatrices().popMatrix();
    }
    private String guideText() {
        return "Press " + WandControls.hubLabel() + " to open your hub and choose an element.\n\n"
                + "Slots 1-3: " + WandControls.label(0).getString() + ", " + WandControls.label(1).getString() + ", " + WandControls.label(2).getString()
                + " | Slots 4-5: " + WandControls.label(4).getString() + ", " + WandControls.label(5).getString() + "\nChange your keys in Controls.\n\n"
                + "Deal spell damage to earn element XP and Flux.\nBuy spells in the Store and place them in any slot.\n"
                + "Your purchases stay saved when switching elements.\n\n"
                + "The Map records your travels. Read your wand to follow its sparks.";
    }
    private List<Integer> visibleSlots(){return WandSpells.visibleSlots(ClientPlayerData.owned());}
    private int slotSize(){return visibleSlots().size()==3?36:visibleSlots().size()==4?32:28;}
    private int slotX(int index){return 24+index*(visibleSlots().size()==3?52:visibleSlots().size()==4?40:32);}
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
